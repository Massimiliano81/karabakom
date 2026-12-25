// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'validation_results.dart';

typedef _Row = Map<String, dynamic>;

_Row _decode(http.Response response, AppLocalizations s) {
  if (response.statusCode != 200) {
    throw switch (response.statusCode) {
      401 || 403 => s.registryUnauthorized,
      404 || 409 => s.offChanged,
      _ => s.offFailed,
    };
  }
  return jsonDecode(utf8.decode(response.bodyBytes)) as _Row;
}

Map<String, String> triageIssueLabels(AppLocalizations s) => {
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

class OfferingTriage extends StatefulWidget {
  const OfferingTriage({
    super.key,
    required this.auth,
    required this.registration,
    required this.changed,
  });
  final AuthenticationService auth;
  final String registration;
  final VoidCallback changed;
  @override
  State<OfferingTriage> createState() => _OfferingTriageState();
}

class _OfferingTriageState extends State<OfferingTriage> {
  AppLocalizations get s => AppLocalizations.of(context)!;
  final reason = TextEditingController();
  final query = TextEditingController();
  _Row? choice, matches;
  final pages = <int>[];
  _Row? page, selected, targets, target;
  int offset = 0;
  bool busy = false;
  String? error;
  late final int session;

  @override
  void initState() {
    super.initState();
    session = widget.auth.sessionGeneration;
  }

  @override
  void dispose() {
    reason.dispose();
    query.dispose();
    super.dispose();
  }

  void clearSelection() {
    selected = targets = target = null;
    reason.clear();
    resetSearch();
  }

  void resetSearch() {
    query.clear();
    choice = matches = null;
  }

  Future<void> run(String action, {int? start, _Row? row}) async {
    if (busy || session != widget.auth.sessionGeneration) return;
    final listing = action == 'LIST';
    final loading = action == 'TARGETS';
    final searching = action == 'SEARCH';
    final item = row ?? selected;
    final previous = page;
    final index = start ?? offset;
    final selector = target?['selector'];
    final body = <String, String>{
      'action': action,
      'offset': '$index',
      if (!listing || index != 0) 'generation': previous!['generation'],
      if (!listing) ...{
        'offering': item!['offeringId'],
        'revision': item['revisionId'],
        if (item['assessmentId'] != null) 'assessment': item['assessmentId'],
        if (searching) ...{'selector': selector, 'query': query.text.trim()},
        if (!loading && !searching) 'reason': reason.text.trim(),
      },
      if (action == 'SET_OVERRIDE' || action == 'RETIRE_OVERRIDE') ...{
        'selector': selector,
        'version': targets!['versions'][selector] ?? 'NONE',
        if (action == 'SET_OVERRIDE') ...{
          'concept': choice!['concept'],
          'edition': choice!['edition'],
        },
      },
    };
    setState(() {
      busy = true;
      error = null;
      if (listing || loading) clearSelection();
    });
    try {
      final result = await widget.auth.approvalRequest(
        '${widget.registration}/triage',
        body,
      );
      if (!mounted || session != widget.auth.sessionGeneration) return;
      final data = _decode(result, s);
      if (listing) {
        final items = data['items'] as List;
        if (data['registrationId'] != widget.registration ||
            data['generation'] is! String ||
            data['total'] is! int ||
            index != 0 &&
                (data['generation'] != previous!['generation'] ||
                    data['total'] != previous['total']) ||
            items.isEmpty ||
            items.length > 25 ||
            data['nextOffset'] !=
                (index + items.length < data['total']
                    ? index + items.length
                    : null) ||
            data['total'] < index + items.length) {
          throw const FormatException();
        }
        if (index == 0) {
          pages.clear();
        } else if (index > offset) {
          pages.add(offset);
        } else {
          pages.removeLast();
        }
        page = data;
        offset = index;
      } else if (searching) {
        final items = data['items'] as List;
        if (items.length > 20 || data['more'] is! bool ||
            items.any((item) => item is! _Row ||
                ['label', 'concept', 'edition'].any((k) =>
                    item[k] is! String || (item[k] as String).isEmpty) ||
                item['description'] is! String)) {
          throw const FormatException();
        }
        choice = null;
        matches = data;
      } else if (loading) {
        if (data['targets'] is! List ||
            data['versions'] is! Map ||
            data['corrections'] is! Map) {
          throw const FormatException();
        }
        selected = row;
        targets = data;
      } else {
        clearSelection();
        page = null;
        widget.changed();
      }
    } catch (failure) {
      if (!mounted) return;
      clearSelection();
      page = null;
      error = failure is String ? failure : s.offFailed;
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Widget action(String label, String operation, {bool valid = true}) =>
      OutlinedButton(
        onPressed: busy || !valid ? null : () => run(operation),
        child: Text(label),
      );

  String category(_Row entry) => switch (entry['category']) {
    'CAPABILITY' => s.uxCapability,
    'PARAMETER' || 'INPUT' || 'OUTPUT' => mappingDirection(
      s,
      entry['category'],
      (entry['path'] as List).cast<String>(),
    ),
    _ => s.uxField,
  };

  String correctionStatus(_Row entry) {
    final correction = targets!['corrections'][entry['selector']];
    if (correction == null) return s.uxNoCorrection;
    if (correction['retired'] == true) return s.offRetired;
    return '${s.uxCurrent} · ${readableConcept(correction["concept"])}';
  }

  String name(_Row entry) {
    final path = (entry['path'] as List).cast<String>();
    for (final value in [
      if (entry['category'] == 'CAPABILITY') entry['summary'],
      entry['name'],
      ...path.reversed.where((p) => p != 'schema' && p != 'operations'),
    ].whereType<String>()) {
      if (value.trim().isNotEmpty && !value.startsWith('op-')) return value;
    }
    return category(entry);
  }

  String offering(_Row row) {
    final selector = row['selector'] as String;
    if (!selector.startsWith('op-')) return selector;
    final position = offset + (page!['items'] as List).indexOf(row) + 1;
    return '${page!["providerId"] ?? s.uxItem} · ${s.uxItem} $position';
  }

  Widget details(String text) => ExpansionTile(
    title: Text(s.detailTechnicalReferencesAndProvenance),
    children: [SelectableText(text)],
  );

  String readableConcept(String iri) => iri.split(RegExp(r'[:/#]')).last
      .replaceAllMapped(RegExp(r'([a-z])([A-Z])'), (m) => '${m[1]} ${m[2]}');

  Widget search() {
    final valid = query.text.trim().length >= 2 && query.text.length <= 100;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        TextField(
          controller: query,
          enabled: !busy,
          maxLength: 100,
          onChanged: (_) => setState(() => choice = matches = null),
          onSubmitted: (_) { if (valid) run('SEARCH'); },
          decoration: InputDecoration(
            labelText: s.uxFind,
            helperText: valid ? null : s.uxTwo,
            suffixIcon: IconButton(
              tooltip: s.uxSearch,
              onPressed: busy || !valid ? null : () => run('SEARCH'),
              icon: const Icon(Icons.search),
            ),
          ),
        ),
        if (matches != null) ...[
          if (matches!['more']) Text(s.uxMore),
          if ((matches!['items'] as List).isEmpty) Text(s.uxEmpty),
          for (final item in matches!['items'])
            ListTile(
              selected: item == choice,
              leading: Icon(item == choice ? Icons.check_circle : Icons.circle_outlined),
              title: Text(item['label']),
              subtitle: Text(item['description']),
              onTap: busy ? null : () => setState(() => choice = item),
            ),
        ],
        if (choice != null) ...[
          Text('${s.uxProposed} · ${choice!["label"]}'),
          details('${choice!["concept"]}\n${choice!["edition"]}'),
        ] else
          Text(s.uxSelect),
      ],
    );
  }

  String issue(_Row item) => item['reason'] == 'OVERRIDE_CONFLICT'
      ? s.offConflict
      : triageIssueLabels(s)[item['reason']] ?? s.triageExplain;

  Widget editor() {
    final current = targets!['corrections'][target?['selector']];
    final request = targets!['remediation'];
    final ready = reason.text.trim().isNotEmpty;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text([
          offering(selected!),
          for (final entry in targets!['targets'])
            if (entry['category'] == 'CAPABILITY') name(entry),
        ].join(' · '), style: Theme.of(context).textTheme.titleMedium),
        if (selected!['outcome'] == 'TRIAGE') ...[
          Text(issue(selected!)),
          Text(s.uxGuide),
        ],
        details([
          selected!['selector'],
          '${s.reviewRevision} · ${selected!["revisionId"]}',
          if (selected!['reviewId'] != null) '${s.detailRegistrationId} · ${selected!["reviewId"]}',
          if (selected!['reason'] != null) selected!['reason'],
        ].join('\n')),
        if (request != null) Text('${request["state"]} · ${request["reason"]}'),
        TextField(
          controller: reason,
          enabled: !busy,
          maxLength: 512,
          onChanged: (_) => setState(() {}),
          decoration: InputDecoration(labelText: s.offReason, helperText: ready ? null : s.uxReason),
        ),
        Wrap(
          spacing: 8,
          children: [
            if (request == null && selected!['outcome'] == 'TRIAGE')
              action(s.offRequest, 'REQUEST_RESUBMISSION', valid: ready),
            action(s.offReassess, 'REASSESS', valid: ready),
          ],
        ),
        for (final entry in targets!['targets'])
          if (selected!['outcome'] == 'TRIAGE' ||
              targets!['corrections'][entry['selector']]?['retired'] == false)
            ListTile(
              selected: entry == target,
              title: Text(name(entry)),
              subtitle: Text('${category(entry)} · ${correctionStatus(entry)}'),
              trailing: Tooltip(
                message: s.uxReadDetails,
                child: const Icon(Icons.chevron_right),
              ),
              onTap: busy
                  ? null
                  : () => setState(() {
                      if (target != entry) resetSearch();
                      target = entry;
                    }),
            ),
        if (target != null) ...[
          Text('${category(target!)} · ${name(target!)}',
              style: Theme.of(context).textTheme.titleMedium),
          details((target!['path'] as List).join(' › ')),
          Text(s.offIndependent),
          if (current != null && current['retired'] == false)
            Text('${s.uxCurrent} · ${readableConcept(current["concept"])}'),
          if (current != null)
            ExpansionTile(
              title: Text(current['retired'] ? s.offRetired : s.detailTechnicalReferencesAndProvenance),
              children: [
                SelectableText(
                  [
                    'concept',
                    'edition',
                    'reason',
                    'time',
                    'id',
                    'previous',
                  ].map((key) => current[key]).whereType<String>().join('\n'),
                ),
              ],
            ),
          search(),
          if (!ready) Text(s.uxReason),
          Wrap(
            spacing: 8,
            children: [
              action(
                s.offOverride,
                'SET_OVERRIDE',
                valid: ready && choice != null,
              ),
              if (current != null && current['retired'] == false)
                action(s.offRetire, 'RETIRE_OVERRIDE', valid: ready),
            ],
          ),
        ],
        TextButton(
          onPressed: busy ? null : () => setState(clearSelection),
          child: Text(s.triageBack),
        ),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    if (session != widget.auth.sessionGeneration) {
      return const SizedBox.shrink();
    }
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (busy) const LinearProgressIndicator(),
        if (error != null) Text(error!),
        if (page == null)
          OutlinedButton.icon(
            icon: const Icon(Icons.list_alt),
            onPressed: busy ? null : () => run('LIST', start: 0),
            label: Text(s.offReview),
          )
        else if (selected != null)
          editor()
        else ...[
          Text(s.offEvidence),
          Wrap(
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              IconButton(
                tooltip: s.usersPrevious,
                icon: const Icon(Icons.chevron_left),
                onPressed: busy || pages.isEmpty
                    ? null
                    : () => run('LIST', start: pages.last),
              ),
              Text(
                '${offset + 1}–${offset + (page!["items"] as List).length} / ${page!["total"]}',
              ),
              IconButton(
                tooltip: s.usersNext,
                icon: const Icon(Icons.chevron_right),
                onPressed: busy || page!['nextOffset'] == null
                    ? null
                    : () => run('LIST', start: page!['nextOffset']),
              ),
            ],
          ),
          for (final row in page!['items'])
            ListTile(
              title: Text(offering(row)),
              subtitle: Text(
                [
                  if (row['outcome'] == 'ACCEPTANCE')
                    s.offReady
                  else if (row['outcome'] == 'TRIAGE')
                    s.triage
                  else
                    s.reviewUnavailable,
                  if (row['reused'] == true) s.offReused,
                  if (row['reason'] != null)
                    issue(row),
                ].join(' · '),
              ),
              trailing: const ['TRIAGE', 'ACCEPTANCE'].contains(row['outcome'])
                  ? const Icon(Icons.chevron_right)
                  : null,
              onTap:
                  busy ||
                      !const ['TRIAGE', 'ACCEPTANCE'].contains(row['outcome'])
                  ? null
                  : () => run('TARGETS', row: row),
            ),
        ],
      ],
    );
  }
}

class SynonymEditor extends StatefulWidget {
  const SynonymEditor({
    super.key,
    required this.auth,
    required this.head,
    required this.changed,
  });
  final AuthenticationService auth;
  final String head;
  final VoidCallback changed;
  @override
  State<SynonymEditor> createState() => _SynonymEditorState();
}

class _SynonymEditorState extends State<SynonymEditor> {
  final fields = <String, String>{};
  _Row? preview;
  String? failure;
  bool busy = false;
  late final int session;

  @override
  void initState() {
    super.initState();
    session = widget.auth.sessionGeneration;
  }

  Future<void> submit() async {
    if (busy || session != widget.auth.sessionGeneration) return;
    final s = AppLocalizations.of(context)!;
    final applying = preview != null;
    setState(() {
      busy = true;
      failure = null;
    });
    try {
      final result = await widget.auth.synonymRequest({
        ...fields,
        'head': widget.head,
        if (applying) 'preview': preview!['preview'],
      });
      if (!mounted || session != widget.auth.sessionGeneration) return;
      final data = _decode(result, s);
      if (applying) {
        preview = null;
        widget.changed();
      } else {
        if (data['head'] != widget.head ||
            data['preview'] is! String ||
            data['impacted'] is! List) {
          throw const FormatException();
        }
        preview = data;
      }
    } catch (e) {
      preview = null;
      failure = e is String ? e : s.offFailed;
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    if (session != widget.auth.sessionGeneration) {
      return const SizedBox.shrink();
    }
    return ExpansionTile(
      title: Text(s.offSynonyms),
      maintainState: true,
      expandedCrossAxisAlignment: CrossAxisAlignment.start,
      children: [
        for (final entry in [
          ('concept', s.offConcept),
          ('add', s.offAdd),
          ('remove', s.offRemove),
        ])
          TextFormField(
            enabled: !busy,
            decoration: InputDecoration(labelText: entry.$2),
            onChanged: (value) => setState(() {
              preview = null;
              if (value.trim().isEmpty) {
                fields.remove(entry.$1);
              } else {
                fields[entry.$1] = value.trim();
              }
            }),
          ),
        if (failure != null) Text(failure!),
        if (preview != null) ...[
          Text(s.offImpact),
          Text(
            [
              '${s.offExamined} ${preview!["examined"]}',
              '${s.offUnmatched} ${preview!["previouslyUnmatched"]}',
              '${s.offResolved} ${preview!["resolved"]}',
              '${s.triageAmbiguous} ${preview!["ambiguous"]}',
            ].join(' · '),
          ),
          if (preview!['impacted'].isNotEmpty)
            SizedBox(
              height: 110,
              child: ListView.builder(
                itemCount: preview!['impacted'].length,
                itemBuilder: (_, i) => SelectableText(preview!['impacted'][i]),
              ),
            ),
        ],
        FilledButton(
          onPressed: busy || !fields.containsKey('concept') || fields.length < 2
              ? null
              : submit,
          child: Text(preview == null ? s.offPreview : s.offApply),
        ),
      ],
    );
  }
}

class ReceiptLookup extends StatefulWidget {
  const ReceiptLookup({super.key, required this.auth, required this.changed});
  final AuthenticationService auth;
  final VoidCallback changed;
  @override
  State<ReceiptLookup> createState() => _ReceiptLookupState();
}

class _ReceiptLookupState extends State<ReceiptLookup> {
  String receipt = '';

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    return ExpansionTile(
      title: Text(s.offReceipt),
      onExpansionChanged: (open) {
        if (!open) setState(() => receipt = '');
      },
      children: [
        TextField(
          maxLength: 36,
          decoration: InputDecoration(labelText: s.detailRegistrationId),
          onChanged: (value) => setState(() => receipt = value.trim()),
        ),
        if (RegExp(
          r'^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$',
        ).hasMatch(receipt))
          OfferingTriage(
            key: ValueKey(receipt),
            auth: widget.auth,
            registration: receipt,
            changed: widget.changed,
          ),
      ],
    );
  }
}
