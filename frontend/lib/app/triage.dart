// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import 'package:intl/intl.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'validation_results.dart';
import 'offering_triage.dart';

typedef _Row = Map<String, dynamic>;

/// Revision-bound private issues and qualification evidence.
class Triage extends StatefulWidget {
  const Triage({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<Triage> createState() => _TriageState();
}

class _TriageState extends State<Triage> {
  AppLocalizations get s => AppLocalizations.of(context)!;
  final search = TextEditingController();
  final cursors = <String>[];
  final filters = <String, String>{};
  List<_Row> rows = [];
  _Row? selected, detail;
  String? head, error;
  String query = '';
  DateTimeRange? dates;
  int offset = 0;
  static const size = 6;
  bool more = false;
  bool validation = false;
  Completer<void>? active;
  late int generation;

  @override
  void initState() {
    super.initState();
    generation = widget.authentication.sessionGeneration;
    widget.authentication.addListener(session);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) load();
    });
  }

  void clear() {
    rows = [];
    selected = null;
    detail = null;
    head = null;
    more = false;
    cursors.clear();
  }

  void cancel() {
    final token = active;
    if (token != null && !token.isCompleted) token.complete();
    active = null;
  }

  void session() {
    if (!widget.authentication.canReadRegistry ||
        generation != widget.authentication.sessionGeneration) {
      generation = widget.authentication.sessionGeneration;
      search.clear();
      query = '';
      cancel();
      setState(() {
        clear();
        error = s.registryUnauthorized;
      });
    }
  }

  @override
  void dispose() {
    widget.authentication.removeListener(session);
    cancel();
    search.dispose();
    super.dispose();
  }

  Future<void> load({_Row? item, bool reset = false}) async {
    cancel();
    final token = active = Completer<void>();
    setState(() {
      if (reset) {
        clear();
        query = search.text.trim();
      }
      if (item == null) {
        rows = [];
        more = false;
      }
      selected = item;
      detail = null;
      error = null;
    });
    final range = dates;
    try {
      final response = await widget.authentication.approvalRequest('triage', {
        'pageSize': size,
        if (head != null) 'head': head,
        if (item == null) ...{
          'query': query,
          ...filters,
          if (cursors.isNotEmpty) 'after': cursors.last,
          if (range != null) ...{
            'from': range.start.toUtc().toIso8601String(),
            'until': DateTime(
              range.end.year,
              range.end.month,
              range.end.day + 1,
            ).toUtc().toIso8601String(),
          },
        } else ...{
          'registration': item['registration'],
          'qualificationRevision': item['qualificationRevision'],
          'section': validation ? 'validation' : 'issues',
          'offset': '$offset',
        },
      }, cancellation: token);
      if (!mounted) return;
      if (response.statusCode == 401 || response.statusCode == 403) {
        cancel();
        setState(() {
          clear();
          error = s.registryUnauthorized;
        });
        return;
      }
      if (token != active) return;
      if (response.statusCode != 200) {
        clear();
        error = switch (response.statusCode) {
          404 || 409 => s.approvalChanged,
          429 => s.registryBusy,
          504 => s.registryTimeout,
          413 => s.registryResourceLimit,
          _ => s.approvalFailed,
        };
        return;
      }
      final data = jsonDecode(utf8.decode(response.bodyBytes)) as _Row;
      if (head != null && head != data['head']) throw const FormatException();
      head = data['head'] as String;
      if (item == null) {
        rows = (data['items'] as List).cast<_Row>();
        more = data['more'] == true;
      } else {
        for (final key in ['registration', 'qualificationRevision']) {
          if (item[key] != data[key]) throw const FormatException();
        }
        if (validation && data['checks'] is! _Row) {
          throw const FormatException();
        }
        detail = data;
      }
    } catch (_) {
      if (mounted && token == active) {
        clear();
        error = s.approvalFailed;
      }
    } finally {
      if (mounted && token == active) setState(() => active = null);
    }
  }

  Map<String, String> get codes => {
    'OFFERING_TRIAGE': s.offReview,
    'LOW_CONFIDENCE': s.reviewLowConfidence,
    'CONFIDENCE_UNAVAILABLE': s.reviewMissingConfidence,
    'AMBIGUOUS': s.triageAmbiguous,
    'CONTRADICTORY': s.triageConflict,
    'UNMATCHED': s.triageUnmatched,
    'MISSING_OUTPUT_SCHEMA': s.triageSchema,
    'UNSUPPORTED_OUTPUT_SCHEMA': s.triageUnsupported,
    'INCOMPLETE_TECHNICAL_CONTRACT': s.triageIncomplete,
    'MISSING_STRUCTURED_CONTRACT': s.triageIncomplete,
    'UNRESOLVED_SEMANTIC_TARGET': s.triageExplain,
    'INCOMPLETE_TARGET_COVERAGE': s.triageCoverageFailed,
    'CANONICAL_CAPABILITY_UNAVAILABLE': s.triageCanonical,
    'STEWARDSHIP_REQUIRED': s.triageIdentity,
    'PUBLICATION_VALIDATION_FAILED': s.triageGraph,
    'EVIDENCE_LIMIT': s.triageLimit,
    'QUALIFICATION_FAILED': s.triageFailed,
  };
  Map<String, String> get origins => {
    'NATIVE': s.originNative,
    'MCP': s.originMcp,
    'A2A': s.originA2a,
    'OPENAPI': s.originOpenApi,
  };
  String source(_Row row) =>
      [origins[row['origin']], row['revision']].whereType<String>().join(' · ');
  Widget filter(String key, String label, Map<String, String> options) =>
      PopupMenuButton<String>(
        tooltip: label,
        onSelected: (value) {
          if (value.isEmpty) {
            filters.remove(key);
          } else {
            filters[key] = value;
          }
          load(reset: true);
        },
        itemBuilder: (_) => [
          for (final choice in {'': s.triageAll, ...options}.entries)
            PopupMenuItem(value: choice.key, child: Text(choice.value)),
        ],
        child: Chip(
          materialTapTargetSize: MaterialTapTargetSize.padded,
          visualDensity: VisualDensity.standard,
          label: Text(options[filters[key]] ?? label),
          avatar: const Icon(Icons.expand_more, size: 17),
        ),
      );
  Widget pages(bool issues) {
    final back = issues ? offset > 0 : cursors.isNotEmpty;
    final forward = issues ? (detail?['more'] == true) : more;
    void move(bool next) {
      if (issues) {
        offset += next ? size : -size;
        load(item: selected);
      } else {
        if (next) {
          cursors.add(rows.last['registration'] as String);
        } else {
          cursors.removeLast();
        }
        load();
      }
    }

    return Wrap(
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        IconButton(
          tooltip: s.usersPrevious,
          onPressed: back && active == null ? () => move(false) : null,
          icon: const Icon(Icons.chevron_left),
        ),
        Text('${1 + (issues ? offset ~/ size : cursors.length)}'),
        IconButton(
          tooltip: s.usersNext,
          onPressed: forward && active == null ? () => move(true) : null,
          icon: const Icon(Icons.chevron_right),
        ),
      ],
    );
  }

  final collapsed = <String>{};
  Map<String, String> get groups => {
    'PROGRESS': s.triageProgress,
    'BUSINESS': s.triageBusiness,
    'SERVICE': s.triageService,
  };
  String? status(_Row row) => switch (row['assistanceStatus']) {
    'QUEUED' => s.triagePending,
    'DISPATCHED' => s.triageRunning,
    'AWAITING_REPLAY' => s.triageInterrupted,
    'AUTHORIZATION_REQUIRED' => s.triageAuthorization,
    'DELIVERY_UNKNOWN' => s.triageUncertain,
    'METADATA_RESTRICTED' => s.triageRestricted,
    'INFRASTRUCTURE_FAILURE' => s.triageUnavailable,
    _ => null,
  };
  String group(_Row row) => switch (row['assistanceStatus']) {
    'QUEUED' || 'DISPATCHED' => 'PROGRESS',
    _ => status(row) != null ? 'SERVICE' : 'BUSINESS',
  };
  Widget groupTile(String key) {
    final members = rows.where((r) => group(r) == key);
    final progress = key == 'PROGRESS';
    return ExpansionTile(
      key: ValueKey(key),
      dense: true,
      initiallyExpanded: !collapsed.contains(key),
      onExpansionChanged: (open) {
        if (open) {
          collapsed.remove(key);
        } else {
          collapsed.add(key);
        }
      },
      tilePadding: const EdgeInsets.symmetric(horizontal: 10),
      title: Text(
        more || cursors.isNotEmpty
            ? groups[key]!
            : '${groups[key]} (${members.length})',
      ),
      children: [
        for (final row in members)
          Material(
            color: row == selected ? const Color(0xffe6f5f3) : Colors.white,
            child: InkWell(
              onTap: () {
                if (row == selected) return;
                offset = 0;
                validation = false;
                load(item: row);
              },
              child: Container(
                decoration: BoxDecoration(
                  border: Border(
                    left: BorderSide(
                      width: 4,
                      color: row == selected ? Colors.teal : Colors.transparent,
                    ),
                    bottom: const BorderSide(color: Color(0xffeeeeee)),
                  ),
                ),
                padding: const EdgeInsets.all(StudioLayout.section),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Icon(
                      progress ? Icons.schedule : Icons.warning_amber_rounded,
                      color: progress
                          ? Colors.teal.shade800
                          : Colors.orange.shade800,
                      semanticLabel: progress
                          ? s.triageProgress
                          : s.triageBlocking,
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            row['provider'],
                            style: Theme.of(context).textTheme.titleSmall
                                ?.copyWith(fontWeight: FontWeight.w700),
                          ),
                          Text(source(row)),
                          Text(
                            DateFormat.yMMMd().format(
                              DateTime.parse(row['received']).toLocal(),
                            ),
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                          Text(
                            [
                              status(row) ??
                                  codes[row['category']] ??
                                  s.triageFailed,
                              if (status(row) == null && row['count'] != null)
                                '(${row['count']})',
                            ].join(' '),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
      ],
    );
  }

  Widget list() => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      Padding(
        padding: const EdgeInsets.all(12),
        child: TextField(
          controller: search,
          onSubmitted: (_) => load(reset: true),
          decoration: InputDecoration(
            hintText: s.triageSearch,
            prefixIcon: IconButton(
              tooltip: s.triageSearch,
              onPressed: () => load(reset: true),
              icon: const Icon(Icons.search),
            ),
          ),
        ),
      ),
      if (rows.isEmpty && active == null && error == null)
        Padding(
          padding: const EdgeInsets.all(StudioLayout.section),
          child: Text(s.triageEmpty),
        ),
      for (final key in groups.keys)
        if (rows.any((r) => group(r) == key))
          Material(color: Colors.white, child: groupTile(key)),
      if (rows.isNotEmpty) Center(child: pages(false)),
    ],
  );

  Widget issue(_Row issue) {
    final confidence = issue['assistance']?['confidence'];
    final threshold = issue['assistance']?['threshold'];
    final code = switch (issue['assistance']?['outcome']) {
      'NO_MATCH' => 'UNMATCHED',
      'AMBIGUOUS' => 'AMBIGUOUS',
      'CONFLICT' => 'CONTRADICTORY',
      'INSUFFICIENT_EVIDENCE' => 'INSUFFICIENT_EVIDENCE',
      _ => issue['code'],
    };
    final path = (issue['path'] as List).cast<String>();
    final operation = issue['operation'] as String?;
    final direction = switch (issue['category']) {
      'INPUT' || 'PARAMETER' => s.contractInput,
      'OUTPUT' => s.contractOutput,
      _ => null,
    };
    final targets = [
      if (operation != null && operation.isNotEmpty) operation,
      ?direction,
      if (path.isNotEmpty && (path.length != 2 || path.first != 'operations'))
        path.last,
    ].join(' / ');
    final meanings = issue['meanings'] as List;
    final semantic = [
      'AMBIGUOUS',
      'UNMATCHED',
      'CONTRADICTORY',
      'UNRESOLVED_SEMANTIC_TARGET',
    ].contains(code);
    final steward = [
      'AMBIGUOUS',
      'CONTRADICTORY',
      'CANONICAL_CAPABILITY_UNAVAILABLE',
      'STEWARDSHIP_REQUIRED',
    ].contains(code);
    final advice = switch (code) {
      'MISSING_OUTPUT_SCHEMA' => s.triageMcp,
      'AMBIGUOUS' || 'CONTRADICTORY' => s.triageCompare,
      'LOW_CONFIDENCE' ||
      'CONFIDENCE_UNAVAILABLE' ||
      'INSUFFICIENT_EVIDENCE' => s.triageClarify,
      'UNMATCHED' ||
      'UNRESOLVED_SEMANTIC_TARGET' => '${s.triageClarify} ${s.triageCatalog}',
      'CANONICAL_CAPABILITY_UNAVAILABLE' => s.triageCatalog,
      'INCOMPLETE_TECHNICAL_CONTRACT' ||
      'UNSUPPORTED_OUTPUT_SCHEMA' => s.triageCorrect,
      'MISSING_STRUCTURED_CONTRACT' => s.triageSkill,
      _ => s.triageReview,
    };
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: StudioLayout.section),
        Row(
          children: [
            const Icon(Icons.warning_amber_rounded, color: Colors.orange),
            const SizedBox(width: 8),
            Expanded(
              child: Text(switch (code) {
                'INSUFFICIENT_EVIDENCE' => s.triageInsufficient,
                _ => codes[code] ?? s.triageFailed,
              }, style: Theme.of(context).textTheme.titleMedium),
            ),
          ],
        ),
        if (confidence is num)
          Text(
            '${s.reviewModelConfidence} · ≈${NumberFormat.decimalPercentPattern(locale: s.localeName, decimalDigits: 2).format(confidence)}',
          ),
        if (threshold is num) Text('${s.reviewThreshold} · $threshold'),
        if (issue['description'] case final String description
            when description.isNotEmpty)
          SelectableText(description),
        if (targets.isNotEmpty)
          Padding(
            padding: const EdgeInsets.only(top: 6, bottom: 8),
            child: SelectableText(targets),
          ),
        if (issue['contract'] != '' || path.length > 1)
          Material(
            color: Colors.white,
            child: ExpansionTile(
              tilePadding: EdgeInsets.zero,
              dense: true,
              title: Text(s.detailShowTechnicalDetails),
              children: [
                if (issue['contract'] != '')
                  SelectableText("${s.detailContract} · ${issue['contract']}"),
                if (path.isNotEmpty) SelectableText(path.join(' / ')),
              ],
            ),
          ),
        if (code == 'INCOMPLETE_TECHNICAL_CONTRACT') Text(s.triageStructure),
        if (semantic && code != 'UNRESOLVED_SEMANTIC_TARGET')
          Text(s.triageExplain),
        if (meanings.isNotEmpty)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: StudioLayout.gap),
            child: Table(
              border: TableBorder.all(color: Colors.black12),
              columnWidths: const {0: FlexColumnWidth(0.7)},
              children: [
                for (final pair in [
                  [s.triageMeaning, s.triageDefinition],
                  ...meanings,
                ])
                  TableRow(
                    decoration: BoxDecoration(
                      color: pair[0] == s.triageMeaning
                          ? Colors.grey.shade100
                          : Colors.white,
                    ),
                    children: [
                      for (final value in pair)
                        Padding(
                          padding: const EdgeInsets.all(8),
                          child: Text(value == "" ? s.triageUnknown : value),
                        ),
                    ],
                  ),
              ],
            ),
          ),
        Container(
          margin: const EdgeInsets.symmetric(vertical: StudioLayout.gap),
          padding: const EdgeInsets.all(StudioLayout.section),
          decoration: BoxDecoration(
            color: const Color(0xffeaf7f5),
            borderRadius: BorderRadius.circular(8),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Wrap(
                spacing: 18,
                children: [
                  Text(
                    s.triageResolve,
                    style: Theme.of(context).textTheme.titleMedium?.copyWith(
                      color: Colors.teal.shade800,
                    ),
                  ),
                  Text(steward ? s.triageSteward : s.triageOwner),
                ],
              ),
              Text(advice),
            ],
          ),
        ),
        const Divider(),
      ],
    );
  }

  Widget panel(_Row row) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      Wrap(
        spacing: 12,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          Text(
            row['provider'],
            style: Theme.of(
              context,
            ).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w700),
          ),
          Chip(label: Text(s.triagePrivate)),
        ],
      ),
      Text(
        '${source(row)} · ${DateFormat.yMMMd().add_jm().format(DateTime.parse(row['received']).toLocal())}',
      ),
      if (detail?['triageCount'] != null) ...[
        Text(
          '${s.offReceipt} · ${detail!["acceptanceCount"]} ${s.offReady} · ${detail!["triageCount"]} ${s.triage}',
        ),
        SelectableText('${s.detailRegistrationId} · ${row["registration"]}'),
        if (detail?['canManageOfferings'] == true)
          OfferingTriage(
            key: ValueKey(('offerings', row['registration'])),
            auth: widget.authentication,
            registration: row['registration'],
            changed: () => load(reset: true),
          ),
      ],
      DefaultTabController(
        key: ValueKey(row['registration']),
        length: 2,
        initialIndex: validation ? 1 : 0,
        child: TabBar(
          isScrollable: true,
          tabAlignment: TabAlignment.start,
          onTap: (i) {
            validation = i == 1;
            offset = 0;
            load(item: row);
          },
          tabs: [
            Tab(
              height: StudioLayout.tabHeight(context),
              text: status(row) != null || row['count'] == null
                  ? s.triageIssues
                  : '${s.triageIssues} (${row['count']})',
            ),
            Tab(height: StudioLayout.tabHeight(context), text: s.triageResults),
          ],
        ),
      ),
      if (detail != null)
        if (validation)
          ValidationResults(detail!['checks'])
        else if (status(row) != null) ...[
          Text(status(row)!, style: Theme.of(context).textTheme.titleMedium),
          if (group(row) == 'PROGRESS')
            Text(s.triageWait)
          else ...[
            Text(
              '${s.triageResolve} · ${s.loginAdministrator}',
              style: Theme.of(context).textTheme.titleSmall,
            ),
            Text(
              row['assistanceStatus'] == 'DELIVERY_UNKNOWN'
                  ? s.triageUncertainAdvice
                  : s.triageServiceAdvice,
            ),
          ],
        ] else ...[
          for (final data in detail!['items']) issue(data),
          if (offset > 0 || detail!['more'] == true) pages(true),
        ],
    ],
  );
  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(s.triageTitle, style: Theme.of(context).textTheme.headlineSmall),
      const SizedBox(height: 4),
      if (selected == null) Text(s.triageIntro),
      if (selected == null &&
          widget.authentication.effectivePermissions.contains(
            'registry:approve',
          ))
        ReceiptLookup(
          auth: widget.authentication,
          changed: () => load(reset: true),
        ),
      if (head != null &&
          widget.authentication.effectivePermissions.contains(
            'registry:declaration',
          ))
        SynonymEditor(
          key: ValueKey(head),
          auth: widget.authentication,
          head: head!,
          changed: () => load(reset: true),
        ),
      const SizedBox(height: 12),
      if (selected == null || MediaQuery.sizeOf(context).width >= 820)
        Wrap(
          spacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            filter('group', s.triageGroup, groups),
            filter('origin', s.columnOrigin, origins),
            filter('category', s.triageCategory, codes),
            filter('severity', s.triageSeverity, {
              'BLOCKING': s.triageBlocking,
            }),
            TextButton.icon(
              icon: const Icon(Icons.date_range),
              label: Text(
                dates == null
                    ? s.triageDate
                    : '${DateFormat.yMd().format(dates!.start)} – ${DateFormat.yMd().format(dates!.end)}',
              ),
              onPressed: () async {
                final range = await showDateRangePicker(
                  context: context,
                  firstDate: DateTime(1970),
                  lastDate: DateTime.now(),
                  initialDateRange: dates,
                );
                if (mounted && range != null) {
                  dates = range;
                  load(reset: true);
                }
              },
            ),
            if (dates != null)
              IconButton(
                tooltip: s.clearSearch,
                onPressed: () {
                  dates = null;
                  load(reset: true);
                },
                icon: const Icon(Icons.clear),
              ),
            IconButton(
              tooltip: s.refresh,
              onPressed: () => load(reset: true),
              icon: const Icon(Icons.refresh),
            ),
          ],
        ),
      const SizedBox(height: 10),
      if (active != null) const LinearProgressIndicator(),
      if (error != null) Text(error!),
      Container(
        decoration: BoxDecoration(
          border: Border.all(color: Colors.black12),
          borderRadius: BorderRadius.circular(10),
        ),
        child: LayoutBuilder(
          builder: (_, constraints) {
            final right = Padding(
              padding: const EdgeInsets.all(StudioLayout.section),
              child: selected == null ? Text(s.triageSelect) : panel(selected!),
            );
            if (constraints.maxWidth < 780) {
              if (selected == null) return list();
              return Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Wrap(
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      TextButton.icon(
                        icon: const Icon(Icons.arrow_back),
                        label: Text(s.triageBack),
                        onPressed: () {
                          cancel();
                          setState(() {
                            selected = detail = null;
                            validation = false;
                            offset = 0;
                          });
                        },
                      ),
                      if (MediaQuery.sizeOf(context).width < 820)
                        IconButton(
                          tooltip: s.refresh,
                          onPressed: () => load(reset: true),
                          icon: const Icon(Icons.refresh),
                        ),
                    ],
                  ),
                  right,
                ],
              );
            }
            return Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Expanded(child: list()),
                Expanded(
                  flex: 2,
                  child: Container(
                    decoration: const BoxDecoration(
                      border: Border(left: BorderSide(color: Colors.black12)),
                    ),
                    child: right,
                  ),
                ),
              ],
            );
          },
        ),
      ),
    ],
  );
}
