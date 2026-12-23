// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';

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
  final concept = TextEditingController();
  final edition = TextEditingController();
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
    concept.dispose();
    edition.dispose();
    super.dispose();
  }

  void clearSelection() {
    selected = targets = target = null;
    reason.clear();
    concept.clear();
    edition.clear();
  }

  Future<void> run(String action, {int? start, _Row? row}) async {
    if (busy || session != widget.auth.sessionGeneration) return;
    final listing = action == 'LIST';
    final loading = action == 'TARGETS';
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
        if (!loading) 'reason': reason.text.trim(),
      },
      if (action == 'SET_OVERRIDE' || action == 'RETIRE_OVERRIDE') ...{
        'selector': selector,
        'version': targets!['versions'][selector] ?? 'NONE',
        if (action == 'SET_OVERRIDE') ...{
          'concept': concept.text.trim(),
          'edition': edition.text.trim(),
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

  Widget editor() {
    final current = targets!['corrections'][target?['selector']];
    final request = targets!['remediation'];
    final ready = reason.text.trim().isNotEmpty;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          selected!['selector'],
          style: Theme.of(context).textTheme.titleMedium,
        ),
        SelectableText('${s.reviewRevision} · ${selected!["revisionId"]}'),
        if (selected!['reviewId'] != null)
          SelectableText(
            '${s.detailRegistrationId} · ${selected!["reviewId"]}',
          ),
        if (request != null) Text('${request["state"]} · ${request["reason"]}'),
        TextField(
          controller: reason,
          enabled: !busy,
          maxLength: 512,
          onChanged: (_) => setState(() {}),
          decoration: InputDecoration(labelText: s.offReason),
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
              title: Text((entry['path'] as List).join(' › ')),
              subtitle: Text(entry['category']),
              onTap: busy
                  ? null
                  : () => setState(() {
                      target = entry;
                      concept.clear();
                      edition.clear();
                    }),
            ),
        if (target != null) ...[
          Text(s.offIndependent),
          if (current != null)
            ExpansionTile(
              title: Text(current['retired'] ? s.offRetired : s.offManual),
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
          for (final field in [
            (concept, s.offConcept),
            (edition, s.offEdition),
          ])
            TextField(
              controller: field.$1,
              enabled: !busy,
              decoration: InputDecoration(labelText: field.$2),
              onChanged: (_) => setState(() {}),
            ),
          Wrap(
            spacing: 8,
            children: [
              action(
                s.offOverride,
                'SET_OVERRIDE',
                valid:
                    ready &&
                    concept.text.trim().isNotEmpty &&
                    edition.text.trim().isNotEmpty,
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
              title: Text(row['selector']),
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
                    row['reason'] == 'OVERRIDE_CONFLICT'
                        ? s.offConflict
                        : row['reason'],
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
