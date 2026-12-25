// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/foundation.dart' show listEquals;
import 'package:flutter/material.dart';
import 'studio_theme.dart';
import 'package:intl/intl.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'validation_results.dart';

typedef _Row = Map<String, dynamic>;

/// Private Registry workspace. Every section keeps the selected qualification pins.
class Approvals extends StatefulWidget {
  const Approvals({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<Approvals> createState() => _ApprovalsState();
}

class _ApprovalsState extends State<Approvals> {
  final search = TextEditingController();
  final cursors = <String>[];
  String? origin, head, notice, matchSource, inspection;
  int inspected = 0, assistedSeen = 0, manualSeen = 0;

  int _total(_Row row) =>
      row['assistedCount'] +
      row['deterministicCount'] +
      (row['manualCount'] ?? 0);
  late int generation;
  Timer? expiry;
  _Row? evidence;
  List<Object?>? baseline;

  void _forget() {
    expiry?.cancel();
    inspection = null;
    inspected = assistedSeen = manualSeen = 0;
    evidence = null;
    baseline = null;
  }

  bool _eligible(_Row row) => _aggregate(row) == null
      ? false
      : row['assistedCount'] is int && row['assistedCount'] > 0
      ? row['canConfirmAssisted'] == true
      : row['canApprove'] == true;

  bool _canConfirm(_Row row) =>
      _eligible(row) &&
      (row['effect'] != 'REPLACE' ||
          (row['predecessorRegistration'] is String &&
              row['predecessorPublication'] is String)) &&
      inspected > 0 &&
      (row['assistedCount'] == 0 || inspection != null);

  void _inspect(_Row row) {
    if (!_eligible(row)) {
      _forget();
      return;
    }
    if (section != 'proposal' || offset != inspected) return;
    final items = (row['items'] as List).cast<_Row>();
    final ai = row['assistedCount'] as int;
    final total = _total(row);
    final next = offset + items.length;
    final receipt = row['inspection'];
    if (items.isEmpty ||
        next > total ||
        row['more'] != (next < total) ||
        (next < total && items.length != size) ||
        (ai > 0 && (receipt is! String || receipt.isEmpty))) {
      throw const FormatException();
    }
    for (final item in items) {
      final current = item['current'];
      final contract = current['contract'];
      if (contract['canonical'] is! String ||
          contract['edition'] is! String ||
          !const [
            'ENGLISH_3',
            'AI',
            'MANUAL',
          ].contains(current['matchingSource']) ||
          (current['matchingSource'] == 'MANUAL') !=
              (contract['overrideVersion'] is String) ||
          (current['matchingSource'] == 'AI') !=
              (contract['assistance'] != null)) {
        throw const FormatException();
      }
      if (current['matchingSource'] == 'AI') assistedSeen++;
      if (current['matchingSource'] == 'MANUAL') manualSeen++;
    }
    // Validate the pages received, without requiring the reviewer to fetch more.
    if (assistedSeen > ai ||
        manualSeen > (row['manualCount'] ?? 0) ||
        next - assistedSeen - manualSeen > row['deterministicCount']) {
      throw const FormatException();
    }
    inspected = next;
    if (ai > 0) {
      inspection = receipt as String;
      expiry?.cancel();
      expiry = Timer(const Duration(minutes: 15), () {
        _forget();
        final dialog = decisionDialog;
        if (dialog != null && dialog.mounted) Navigator.pop(dialog, false);
        _load(reset: true, message: s.reviewExpired);
      });
    }
  }

  DateTimeRange? dates;
  String query = '', section = 'proposal';
  int offset = 0;
  bool busy = false;
  _Row? selected, data;
  BuildContext? decisionDialog;
  Completer<void>? active;
  AppLocalizations get s => AppLocalizations.of(context)!;
  static const size = 8;

  @override
  void initState() {
    super.initState();
    generation = widget.authentication.sessionGeneration;
    widget.authentication.addListener(_session);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _load();
    });
  }

  void _session() {
    if (!widget.authentication.canReadRegistry ||
        generation != widget.authentication.sessionGeneration) {
      generation = widget.authentication.sessionGeneration;
      _forget();
      head = null;
      cursors.clear();
      final dialog = decisionDialog;
      if (dialog != null && dialog.mounted) Navigator.of(dialog).pop(false);
      _cancel();
      setState(() {
        selected = data = null;
        busy = false;
        notice = s.registryUnauthorized;
      });
    }
  }

  void _cancel() {
    if (active != null && !active!.isCompleted) active!.complete();
    active = null;
  }

  @override
  void dispose() {
    widget.authentication.removeListener(_session);
    _cancel();
    _forget();
    search.dispose();
    super.dispose();
  }

  Map<String, String> _pins(_Row item) => {
    'qualificationRevision': item['qualificationRevision'] as String,
    'associationDigest': item['associationDigest'] as String,
  };

  Future<void> _load({
    String? message,
    bool reset = false,
    bool fetchEvidence = false,
  }) async {
    final prior = data;
    _cancel();
    final token = active = Completer<void>();
    if (reset) {
      query = search.text.trim();
      head = null;
      cursors.clear();
      selected = null;
    }
    setState(() {
      busy = true;
      notice = message;
      data = null;
    });
    final item = selected;
    if (item == null) _forget();
    final range = dates;
    try {
      final response = await widget.authentication.approvalRequest('pending', {
        'pageSize': size,
        if (head != null) 'head': head,
        if (item == null) ...{
          'query': query,
          if (matchSource != null) 'matchSource': matchSource,
          if (origin != null) 'origin': origin,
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
          ..._pins(item),
          'section': fetchEvidence ? 'evidence' : section,
          'offset': '$offset',
          if (section == 'proposal' &&
              offset > 0 &&
              offset == inspected &&
              inspection != null)
            'inspection': inspection,
        },
      }, cancellation: token);
      if (!mounted || active != token) return;
      if (response.statusCode != 200) {
        notice = switch (response.statusCode) {
          401 || 403 => s.registryUnauthorized,
          404 || 409 => s.approvalChanged,
          413 => s.registryResourceLimit,
          429 => s.registryBusy,
          504 => s.registryTimeout,
          _ => s.approvalFailed,
        };
        if (message != null &&
            response.statusCode != 401 &&
            response.statusCode != 403) {
          notice = '$message\n$notice';
        }
        selected = null;
        head = null;
        cursors.clear();
        return;
      }
      final result = jsonDecode(utf8.decode(response.bodyBytes)) as _Row;
      if (result['head'] is! String ||
          head != null && result['head'] != head ||
          item != null &&
              !fetchEvidence &&
              section == 'validation' &&
              result['checks'] is! _Row) {
        throw const FormatException();
      }
      if (item != null &&
          (result['registration'] != item['registration'] ||
              _pins(item).entries.any((pin) => result[pin.key] != pin.value))) {
        throw const FormatException();
      }
      if (item != null) {
        for (final key in [
          'assistedCount',
          'deterministicCount',
          'manualCount',
          'effect',
          'offeringSelector',
        ]) {
          if (result[key] != item[key]) throw const FormatException();
        }
        final comparison = [
          for (final key in [
            'predecessorRegistration',
            'predecessorPublication',
            'comparison',
            'previousQualification',
          ])
            result[key],
        ];
        baseline ??= comparison;
        if (!listEquals(baseline, comparison)) throw const FormatException();
        if (!fetchEvidence) _inspect(result);
        result.remove('inspection');
        if (fetchEvidence) {
          evidence = result;
          data = {...prior!, ...result};
          return;
        }
      }
      head = result['head'] as String?;
      data = result;
    } catch (_) {
      if (mounted && active == token) {
        selected = null;
        head = null;
        cursors.clear();
        notice = message == null
            ? s.approvalFailed
            : '$message\n${s.approvalFailed}';
      }
    } finally {
      if (mounted && active == token) {
        setState(() {
          if (selected == null) _forget();
          busy = false;
          active = null;
        });
      }
    }
  }

  String _effect(_Row row) => switch (row['effect']) {
    'REPLACE' => s.approvalReplace,
    'COEXIST' => s.approvalCoexist,
    _ => s.approvalFirst,
  };

  int selectedPosition = 0;

  String _title(_Row row, {int? position}) {
    final selector = row['offeringSelector'] as String?;
    final origin = switch (row['origin']) {
      'OPENAPI' => s.originOpenApi,
      'MCP' => s.originMcp,
      'A2A' => s.originA2a,
      _ => s.originNative,
    };
    return [
      row['provider'],
      if (selector != null)
        if (selector.startsWith('op-') && position != null)
          '${s.uxItem} $position'
        else
          selector,
      origin,
      if (row['revision'] != null) row['revision'],
    ].join(' · ');
  }

  String _date(_Row row) => studioTimeText(
    DateFormat.yMMMd(s.localeName)
        .add_jms()
        .format(DateTime.parse(row['received']).toLocal()),
  );

  ButtonStyle _decisionStyle({required bool reject}) {
    final colors = Theme.of(context).colorScheme;
    return FilledButton.styleFrom(
      visualDensity: VisualDensity.standard,
      tapTargetSize: MaterialTapTargetSize.padded,
      backgroundColor: reject ? colors.error : null,
      foregroundColor: reject ? colors.onError : null,
    );
  }

  Future<void> _decide(bool reject) async {
    final proposal = data!;
    final action = reject ? s.approvalReject : s.approvalConfirm;
    String reason = '';
    final accepted = await showDialog<bool>(
      context: context,
      builder: (dialog) {
        decisionDialog = dialog;
        return StatefulBuilder(
          builder: (context, update) => AlertDialog(
            title: Text(reject ? s.reviewReject : s.reviewConfirm),
            scrollable: true,
            content: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  _title(proposal),
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                Text('${s.reviewDate} · ${_date(proposal)}'),
                const SizedBox(height: 12),
                Text(reject ? s.rejectScope : s.approvalScope),
                if ((proposal['assistedCount'] ?? 0) > 0)
                  Text(
                    reject
                        ? s.rejectAi(proposal["assistedCount"])
                        : s.reviewNotice(proposal["assistedCount"]),
                  ),
                if (!reject) Text(_effect(proposal)),
                if (!reject && proposal['predecessorRevision'] != null)
                  Text(
                    '${s.approvalBaseline} · ${proposal["predecessorRevision"]}',
                  ),
                if (reject) ...[
                  Text(s.rejectVisible),
                  const SizedBox(height: 12),
                  TextField(
                    autofocus: true,
                    maxLength: 512,
                    decoration: InputDecoration(labelText: s.approvalReason),
                    onChanged: (value) => update(() {
                      reason = value.trim();
                    }),
                  ),
                ],
              ],
            ),
            actions: [
              TextButton(
                style: TextButton.styleFrom(
                  visualDensity: VisualDensity.standard,
                  tapTargetSize: MaterialTapTargetSize.padded,
                ),
                onPressed: () => Navigator.pop(dialog, false),
                child: Text(s.idpCancel),
              ),
              FilledButton(
                style: _decisionStyle(reject: reject),
                onPressed:
                    reject &&
                        (reason.isEmpty ||
                            reason.length > 512 ||
                            reason.contains(RegExp(r'[\r\n]')))
                    ? null
                    : () => Navigator.pop(dialog, true),
                child: Text(action),
              ),
            ],
          ),
        );
      },
    );
    decisionDialog = null;
    if (!mounted ||
        accepted != true ||
        proposal != data ||
        busy ||
        (!reject && !_canConfirm(proposal))) {
      return;
    }
    setState(() {
      busy = true;
    });
    expiry?.cancel();
    String message = s.approvalUnknown;
    try {
      final response = await widget.authentication.approvalRequest(
        '${proposal["registration"]}/${reject ? "reject" : "confirm"}',
        {
          ..._pins(proposal),
          if (reject) 'reason': reason,
          if (!reject && inspection != null) 'inspection': inspection,
          if (!reject && proposal['effect'] == 'REPLACE') ...{
            'predecessorRegistration': proposal['predecessorRegistration'],
            'predecessorPublication': proposal['predecessorPublication'],
          },
        },
      );
      if (!mounted || proposal != data) return;
      if (response.statusCode == 200) {
        final decision = jsonDecode(response.body) as _Row;
        if (decision['registration'] == proposal['registration'] &&
            decision['state'] == (reject ? 'REJECTED' : 'PUBLISHED')) {
          message =
              '${_title(proposal)} · ${reject ? s.approvalRejected : s.approvalPublished}';
        }
      } else if (response.statusCode == 403 || response.statusCode == 401) {
        message = s.registryUnauthorized;
      } else if (response.statusCode == 409) {
        message = s.approvalChanged;
      }
    } catch (_) {
      // The publisher can fail after confirmation. Never retry a write automatically.
    }
    if (mounted && proposal == data) await _load(reset: true, message: message);
  }

  Widget _queue(List<_Row> rows) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(s.approvalPending, style: Theme.of(context).textTheme.titleLarge),
      const SizedBox(height: 12),
      Wrap(
        spacing: 12,
        runSpacing: 10,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          SizedBox(
            width: 260,
            child: TextField(
              controller: search,
              onSubmitted: (_) => _load(reset: true),
              decoration: InputDecoration(
                labelText: s.searchProviders,
                suffixIcon: IconButton(
                  tooltip: s.searchProviders,
                  onPressed: () => _load(reset: true),
                  icon: const Icon(Icons.search),
                ),
              ),
            ),
          ),
          DropdownButton<String>(
            value: origin ?? '',
            items: [
              for (final (key, label) in [
                ('', s.allOrigins),
                ('NATIVE', s.originNative),
                ('OPENAPI', s.originOpenApi),
                ('MCP', s.originMcp),
                ('A2A', s.originA2a),
              ])
                DropdownMenuItem(value: key, child: Text(label)),
            ],
            onChanged: (v) {
              origin = v == '' ? null : v;
              _load(reset: true);
            },
          ),
          DropdownButton<String>(
            value: matchSource ?? '',
            items: [
              for (final (key, label) in [
                ('', s.reviewAll),
                ('AUTOMATIC', s.reviewAutomatic),
                ('MANUAL', s.offManual),
                ('ASSISTED', s.reviewAssisted),
                ('MIXED', s.reviewMixed),
              ])
                DropdownMenuItem(value: key, child: Text(label)),
            ],
            onChanged: (v) {
              matchSource = v == '' ? null : v;
              _load(reset: true);
            },
          ),
          OutlinedButton.icon(
            icon: const Icon(Icons.date_range),
            label: Text(
              dates == null
                  ? s.triageDate
                  : '${DateFormat.yMd().format(dates!.start)} – ${DateFormat.yMd().format(dates!.end)}',
            ),
            onPressed: () async {
              final choice = await showDateRangePicker(
                context: context,
                firstDate: DateTime(1970),
                lastDate: DateTime.now(),
                initialDateRange: dates,
              );
              if (mounted && choice != null) {
                dates = choice;
                _load(reset: true);
              }
            },
          ),
          if (dates != null)
            IconButton(
              tooltip: MaterialLocalizations.of(context).deleteButtonTooltip,
              onPressed: () {
                dates = null;
                _load(reset: true);
              },
              icon: const Icon(Icons.close),
            ),
          TextButton.icon(
            icon: const Icon(Icons.refresh),
            label: Text(s.refresh),
            onPressed: () => _load(reset: true),
          ),
        ],
      ),
      const SizedBox(height: StudioLayout.section),
      if (data != null && rows.isEmpty) Text(s.approvalEmpty),
      for (final (index, row) in rows.indexed)
        Card.outlined(
          child: ListTile(
            title: _columns([
              Text(
                _title(row, position: cursors.length * size + index + 1),
                style: Theme.of(context).textTheme.titleSmall,
              ),
              _source(_aggregate(row)),
              Text(_date(row)),
              Text(_effect(row)),
            ], minimum: 760),
            trailing: const Icon(Icons.chevron_right),
            onTap: () {
              selectedPosition = cursors.length * size + index + 1;
              selected = row;
              section = 'proposal';
              offset = 0;
              _load();
            },
          ),
        ),
      if (cursors.isNotEmpty || data?['more'] == true)
        _pages(
          cursors.length,
          () {
            cursors.removeLast();
            _load();
          },
          () {
            cursors.add(rows.last['registration']);
            _load();
          },
        ),
    ],
  );

  Widget _pages(int index, VoidCallback previous, VoidCallback next) => Wrap(
    crossAxisAlignment: WrapCrossAlignment.center,
    children: [
      TextButton(
        onPressed: index > 0 ? previous : null,
        child: Text(s.usersPrevious),
      ),
      Text(s.pageNumber(index + 1)),
      TextButton(
        onPressed: data?['more'] == true ? next : null,
        child: Text(s.usersNext),
      ),
    ],
  );

  String _name(String value) => value
      .split(RegExp('[/#:]'))
      .last
      .replaceAllMapped(RegExp('([a-z])([A-Z])'), (m) => '${m[1]} ${m[2]}')
      .replaceAll('_', ' ');

  String? _aggregate(_Row row) {
    final ai = row['assistedCount'], auto = row['deterministicCount'];
    final manual = row['manualCount'] ?? 0;
    if (manual is! int ||
        manual < 0 ||
        ai is! int ||
        auto is! int ||
        ai < 0 ||
        auto < 0 ||
        ai + auto + manual == 0 ||
        (row.containsKey('assisted') && row['assisted'] != (ai > 0))) {
      return null;
    }
    if (manual > 0) return 'MANUAL';
    return ai == 0
        ? 'ENGLISH_3'
        : auto == 0
        ? 'AI'
        : 'MIXED';
  }

  Widget _source(String? value) => Text(
    switch (value) {
      'MANUAL' => s.offManual,
      'ENGLISH_3' => s.reviewAutomatic,
      'AI' => s.reviewAssisted,
      'MIXED' => s.reviewMixed,
      _ => s.reviewUnavailable,
    },
    style: TextStyle(
      color: switch (value) {
        'ENGLISH_3' => const Color(0xff12665f),
        'AI' || 'MIXED' => const Color(0xff634286),
        _ => null,
      },
    ),
  );

  Widget _columns(
    List<Widget> children, {
    double minimum = 600,
    List<String>? labels,
  }) => LayoutBuilder(
    builder: (context, box) => box.maxWidth < minimum
        ? Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              for (final (i, child) in children.indexed) ...[
                if (labels != null)
                  Text(
                    labels[i],
                    style: Theme.of(context).textTheme.labelSmall,
                  ),
                child,
                const SizedBox(height: 4),
              ],
            ],
          )
        : Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              for (final child in children)
                Expanded(
                  child: Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: child,
                  ),
                ),
            ],
          ),
  );

  String _declaration(_Row item) {
    final c = item['contract'];
    if (c['category'] == 'CAPABILITY') {
      return c['attributes']?['name'] ??
          c['attributes']?['operationId'] ??
          c['description'] ??
          s.reviewCapability;
    }
    final selector = c['selector'] as List;
    final field = selector.last;
    return field == r'$' || field == '' ? s.reviewResult : field;
  }

  String _kind(_Row c) {
    final p = c['position'];
    if (p == null) return s.reviewCapability;
    final type = p['dataType'];
    return [
      mappingDirection(
        s,
        c['direction'] ?? c['category'],
        (c['selector'] as List).cast<String>(),
      ),
      if (type != null)
        type.toString().toLowerCase() == 'number'
            ? s.reviewNumber
            : _name(type),
      if (p['required'] != null)
        p['required'] == true ? s.approvalRequired : s.approvalOptional,
    ].join(' · ');
  }

  String? _description(_Row c) =>
      c['position'] == null ? c['description'] : c['providerDescription'];

  Widget _block(String title, String value) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 4),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(title, style: Theme.of(context).textTheme.titleSmall),
        Text(value),
      ],
    ),
  );

  // Compare only for display. Keep the original suggestion in technical details.
  bool _restates(String explanation, Iterable<String?> values) {
    String words(String text) => text
        .toLowerCase()
        .replaceAll(RegExp(r'[.,!?;:\s]+'), ' ')
        .trim()
        .replaceAllMapped(RegExp(r'\b([a-z]{4,})s\b'), (word) => word[1]!);
    final normalized = words(explanation);
    return normalized.isEmpty ||
        values.whereType<String>().any((value) => words(value) == normalized);
  }

  Widget _meaning(_Row item) {
    final c = item['contract'] as _Row;
    final ai = c['assistance'];
    final confidence = ai?["confidence"];
    final explanation = ai?['explanation'] as String?;
    final alternatives = (ai?['alternatives'] as List? ?? [])
        .cast<_Row>()
        .where(
          (alt) =>
              alt['iri'] != c['canonical'] || alt['edition'] != c['edition'],
        );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _columns([
          _block(s.reviewDescription, _description(c) ?? s.reviewUnavailable),
          _block(s.reviewDefinition, item['definition'] ?? s.reviewUnavailable),
          if (confidence is num)
            _block(
              s.reviewModelConfidence,
              NumberFormat.decimalPercentPattern(
                locale: s.localeName,
                decimalDigits: 2,
              ).format(confidence),
            ),
        ]),
        if (explanation != null &&
            !_restates(explanation, [
              _description(c),
              item['definition'],
              item['label'],
              _declaration(item),
            ]))
          _block(s.reviewWhy, '${s.reviewSuggestion} · ${ai["explanation"]}')
        else
          _block(
            s.reviewWhy,
            item['matchingSource'] == 'ENGLISH_3'
                ? s.reviewAutomaticWhy
                : item['matchingSource'] == 'MANUAL'
                ? s.offIndependent
                : s.reviewNoEvidence,
          ),
        if (alternatives.isNotEmpty)
          _block(
            s.reviewOther,
            alternatives
                .map((a) => [a['label'], a['definition']].nonNulls.join(' · '))
                .join('\n'),
          ),
        ExpansionTile(
          title: Text(s.detailShowTechnicalDetails),
          expandedCrossAxisAlignment: CrossAxisAlignment.start,
          children: [
            for (final (label, value) in [
              (s.reviewSuggestion, explanation),
              (s.reviewEdition, c['edition']),
              (s.reviewIdentity, c['canonical']),
              (s.offManual, c['overrideVersion']),
              (s.reviewSource, item['matchingSource']),
              (s.reviewRequested, ai?['provider']?['model']),
              (s.reviewModel, ai?['returnedModel']),
              (s.reviewPass, ai?['pass']),
            ])
              if (value != null) SelectableText('$label · $value'),
          ],
        ),
      ],
    );
  }

  Widget _comparison(_Row? item) => item == null
      ? Text(s.reviewNone)
      : Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(item['label'] ?? s.reviewUnavailable),
            _source(item['matchingSource']),
            if (_description(item['contract']) != null)
              Text(_description(item['contract'])!),
          ],
        );

  String _contextLabel(_Row item) {
    final contract = item['contract'];
    final path = contract['selector'] as List?;
    final parent =
        item['operation'] ??
        (path != null && path.length > 2 && path.first == 'operations'
            ? path[1]
            : null);
    return [
      if (parent != null && parent != _declaration(item)) parent,
      _kind(contract),
    ].join(' · ');
  }

  Widget _changes(_Row row) {
    final before = row['previous'], after = row['current'];
    final a = before?['contract'], b = after?['contract'];
    final differences = <String>[
      if (a == null)
        s.approvalAdded
      else if (b == null)
        s.approvalRemoved
      else ...[
        if (a['canonical'] != b['canonical']) s.approvalMapping,
        if (a['edition'] != b['edition']) s.reviewEditionChanged,
        if (a['overrideVersion'] != b['overrideVersion']) s.offManual,
        if (_description(a) != _description(b)) s.reviewDescriptionChanged,
        if (before['matchingSource'] != null &&
            after['matchingSource'] != null &&
            before['matchingSource'] != after['matchingSource'])
          s.reviewSourceChanged,
      ],
    ];
    if (differences.isEmpty && row['change'] == 'MODIFIED') {
      differences.add(s.approvalModified);
    }
    final (label, color) = a == null
        ? (s.approvalAdded, Colors.teal.shade800)
        : b == null
        ? (s.approvalRemoved, Colors.red.shade800)
        : differences.isEmpty
        ? (s.approvalUnchanged, Colors.blueGrey.shade800)
        : (s.reviewChanged, Colors.brown.shade800);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          _declaration(after ?? before),
          style: Theme.of(context).textTheme.titleSmall,
        ),
        if ((b ?? a)['position'] != null) Text(_contextLabel(after ?? before)),
        Text(label, style: TextStyle(color: color)),
        if (a != null && b != null && differences.isNotEmpty)
          Text(
            [
              ...differences,
              if (a['canonical'] == b['canonical'] &&
                  a['edition'] == b['edition'])
                s.reviewSame,
            ].join(' · '),
          ),
      ],
    );
  }

  List<String> _labels(_Row proposal) => section == 'changes'
      ? [
          s.reviewDeclaration,
          proposal['comparison'] != null &&
                  proposal['comparison'] == proposal['predecessorRegistration']
              ? s.reviewPublished
              : s.approvalBefore,
          s.approvalMeaning,
        ]
      : [s.reviewDeclaration, s.approvalMeaning, s.reviewSource];

  Widget _association(_Row row, List<String> labels) {
    final current = row['current'], previous = row['previous'];
    return Card.outlined(
      margin: const EdgeInsets.symmetric(vertical: 1),
      child: ExpansionTile(
        key: ValueKey((section, offset, row)),
        backgroundColor: const Color(0xfff2f8f8),
        title: _columns(
          section == 'changes'
              ? [_changes(row), _comparison(previous), _comparison(current)]
              : [
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        _declaration(current),
                        style: Theme.of(context).textTheme.titleSmall,
                      ),
                      Text(
                        _contextLabel(current),
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    ],
                  ),
                  Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(current['label'] ?? s.uxNoEvidence),
                      if (current['label'] != null)
                        Text(
                          s.uxProposal,
                          style: Theme.of(context).textTheme.labelSmall,
                        ),
                    ],
                  ),
                  _source(current['matchingSource']),
                ],
          labels: labels,
        ),
        childrenPadding: const EdgeInsets.symmetric(horizontal: 16),
        expandedCrossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (previous != null) ...[Text(labels[1]), _meaning(previous)],
          if (current != null) ...[
            if (previous != null) Text(labels[2]),
            _meaning(current),
          ],
        ],
      ),
    );
  }

  void _selectSection(String key) {
    if (section == key) return;
    section = key;
    offset = 0;
    _load();
  }

  Widget _review(_Row proposal, List<_Row> rows) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(
        _title(proposal, position: selectedPosition),
        style: Theme.of(context).textTheme.titleLarge,
      ),
      Text('${s.reviewDate} · ${_date(proposal)}'),
      const SizedBox(height: 12),
      Text(s.approvalEffect, style: Theme.of(context).textTheme.titleMedium),
      Text(_effect(proposal)),
      if (proposal['predecessorRevision'] != null)
        Text('${s.approvalBaseline} · ${proposal["predecessorRevision"]}'),
      Container(
        width: double.infinity,
        color: const Color(0xfff2f8f8),
        padding: const EdgeInsets.all(10),
        child: Wrap(
          spacing: 18,
          runSpacing: 4,
          children: [
            if (_aggregate(proposal) != null) ...[
              Text(
                [
                  s.reviewTotal(_total(proposal)),
                  if (proposal['deterministicCount'] > 0)
                    s.reviewAutoCount(proposal['deterministicCount']),
                  if ((proposal['manualCount'] ?? 0) > 0)
                    '${s.offManual} · ${proposal["manualCount"]}',
                  if (proposal['assistedCount'] > 0)
                    s.reviewAiCount(proposal['assistedCount']),
                ].join(' · '),
              ),
            ] else
              Text('${s.reviewSource} · ${s.reviewUnavailable}'),
            Text(s.reviewStatus),
          ],
        ),
      ),
      if (proposal['reason'] != null)
        Text(
          [
            s.approvalPrevious,
            if (proposal['comparisonRevision'] != null)
              proposal['comparisonRevision'],
            proposal['reason'],
          ].join(' · '),
        ),
      const SizedBox(height: StudioLayout.section),
      Wrap(
        spacing: 8,
        children: [
          for (final (key, label) in [
            ('proposal', s.approvalProposal),
            if (proposal['comparison'] != null) ('changes', s.approvalChanges),
            ('validation', s.triageResults),
          ])
            ChoiceChip(
              materialTapTargetSize: MaterialTapTargetSize.padded,
              visualDensity: VisualDensity.standard,
              label: Text(label),
              selected: section == key,
              onSelected: (_) => _selectSection(key),
            ),
        ],
      ),
      if (section == 'validation') ...[
        Text(s.reviewScope),
        ValidationResults(
          proposal['checks'],
          publication: s.uxPending,
          review: (s.uxReviewProposal, () => _selectSection('proposal')),
        ),
      ],
      if (section == 'proposal' && rows.isNotEmpty) Text(s.uxProposalHint),
      if (rows.isNotEmpty)
        LayoutBuilder(
          builder: (context, box) => box.maxWidth < 700
              ? const SizedBox.shrink()
              : Container(
                  color: const Color(0xffedf4f4),
                  padding: const EdgeInsets.fromLTRB(16, 7, 56, 7),
                  child: _columns([
                    for (final label in _labels(proposal))
                      Text(
                        label,
                        style: Theme.of(context).textTheme.titleSmall,
                      ),
                  ]),
                ),
        ),
      for (final row in rows) _association(row, _labels(proposal)),
      if (offset > 0 || data?['more'] == true)
        _pages(
          offset ~/ size,
          () {
            offset -= size;
            _load();
          },
          () {
            offset += size;
            _load();
          },
        ),
      const SizedBox(height: StudioLayout.section),
      ExpansionTile(
        initiallyExpanded: evidence != null,
        title: Text(s.reviewEvidence),
        onExpansionChanged: (open) {
          if (open && evidence == null && !busy) _load(fetchEvidence: true);
        },
        expandedCrossAxisAlignment: CrossAxisAlignment.start,
        children: [
          for (final (label, value) in [
            (s.uxItem, proposal['offeringSelector']),
            (s.reviewRevision, proposal['qualificationRevision']),
            (s.reviewDigest, proposal['associationDigest']),
            (s.reviewPolicy, evidence?['matchingPolicy']),
          ])
            if (value != null) SelectableText('$label · $value'),
        ],
      ),
      if ((proposal['assistedCount'] ?? 0) > 0 && !_eligible(proposal))
        Text(s.reviewLocked),
      if (_eligible(proposal) || proposal['canReject'] == true) ...[
        Text(s.approvalScope),
        const SizedBox(height: 8),
        Wrap(
          spacing: 12,
          runSpacing: 8,
          children: [
            if (_eligible(proposal))
              FilledButton(
                style: _decisionStyle(reject: false),
                onPressed: busy || !_canConfirm(proposal)
                    ? null
                    : () => _decide(false),
                child: Text(s.approvalConfirm),
              ),
            if (proposal['canReject'] == true)
              OutlinedButton(
                style: OutlinedButton.styleFrom(
                  visualDensity: VisualDensity.standard,
                  tapTargetSize: MaterialTapTargetSize.padded,
                  foregroundColor: Theme.of(context).colorScheme.error,
                  side: BorderSide(color: Theme.of(context).colorScheme.error),
                ),
                onPressed: busy ? null : () => _decide(true),
                child: Text(s.approvalReject),
              ),
          ],
        ),
      ] else
        Text(s.approvalReadOnly),
    ],
  );

  @override
  Widget build(BuildContext context) {
    final rows = (data?['items'] as List? ?? []).cast<_Row>();
    return Material(
      type: MaterialType.transparency,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (notice != null) Semantics(liveRegion: true, child: Text(notice!)),
          if (busy) const LinearProgressIndicator(),
          if (selected == null)
            _queue(rows)
          else ...[
            TextButton.icon(
              icon: const Icon(Icons.arrow_back),
              label: Text(s.approvalBack),
              onPressed: busy && active == null
                  ? null
                  : () {
                      selected = null;
                      _load();
                    },
            ),
            if (data != null) _review(data!, rows),
          ],
        ],
      ),
    );
  }
}
