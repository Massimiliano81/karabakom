// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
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
  String? origin, head, notice;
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
    widget.authentication.addListener(_session);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _load();
    });
  }

  void _session() {
    if (!widget.authentication.canReadRegistry) {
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
    search.dispose();
    super.dispose();
  }

  Map<String, String> _pins(_Row item) => {
    'qualificationRevision': item['qualificationRevision'] as String,
    'associationDigest': item['associationDigest'] as String,
  };

  Future<void> _load({String? message, bool reset = false}) async {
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
    final range = dates;
    try {
      final response = await widget.authentication.approvalRequest('pending', {
        'pageSize': size,
        if (head != null) 'head': head,
        if (item == null) ...{
          'query': query,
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
          'section': section,
          'offset': '$offset',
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
        selected = null;
        head = null;
        cursors.clear();
        return;
      }
      final result = jsonDecode(utf8.decode(response.bodyBytes)) as _Row;
      if (result['head'] is! String ||
          head != null && result['head'] != head ||
          item != null &&
              section == 'validation' &&
              result['checks'] is! _Row) {
        throw const FormatException();
      }
      if (item != null &&
          (result['registration'] != item['registration'] ||
              _pins(item).entries.any((pin) => result[pin.key] != pin.value))) {
        throw const FormatException();
      }
      head = result['head'] as String?;
      data = result;
    } catch (_) {
      if (mounted && active == token) {
        selected = null;
        notice = s.approvalFailed;
      }
    } finally {
      if (mounted && active == token) {
        setState(() {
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

  String _title(_Row row) {
    final origin = switch (row['origin']) {
      'OPENAPI' => s.originOpenApi,
      'MCP' => s.originMcp,
      'A2A' => s.originA2a,
      _ => s.originNative,
    };
    return [
      row['provider'],
      origin,
      if (row['revision'] != null) row['revision'],
    ].join(' · ');
  }

  String _operation(_Row item) {
    final contract = item['contract'];
    return item['operation'] != null
        ? _name(item['operation'])
        : contract['category'] == 'CAPABILITY'
        ? item['label'] ?? contract['description'] ?? s.approvalMeaning
        : _name((contract['selector'] as List).last);
  }

  String _itemTitle(_Row item) {
    final contract = item['contract'];
    if (contract['category'] == 'CAPABILITY') return _operation(item);
    final field = _name((contract['selector'] as List).last);
    return '${contract["direction"] == "OUTPUT" ? s.contractOutput : s.contractInput} · $field';
  }

  String _date(_Row row) => DateFormat.yMMMd(
    s.localeName,
  ).add_jm().format(DateTime.parse(row['received']).toLocal());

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
            title: Text(action),
            scrollable: true,
            content: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  _title(proposal),
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                Text(_date(proposal)),
                const SizedBox(height: 12),
                Text(s.approvalScope),
                Text(reject ? s.approvalWarning : _effect(proposal)),
                if (proposal['predecessorPublication'] != null)
                  SelectableText(proposal['predecessorPublication']),
                if (reject)
                  TextField(
                    autofocus: true,
                    maxLength: 512,
                    decoration: InputDecoration(labelText: s.approvalReason),
                    onChanged: (value) => update(() {
                      reason = value.trim();
                    }),
                  ),
              ],
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(dialog, false),
                child: Text(s.idpCancel),
              ),
              FilledButton(
                onPressed: reject && reason.isEmpty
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
    if (!mounted || accepted != true || proposal != data || busy) return;
    setState(() {
      busy = true;
    });
    String message = s.approvalUnknown;
    try {
      final response = await widget.authentication.approvalRequest(
        '${proposal["registration"]}/${reject ? "reject" : "confirm"}',
        {
          ..._pins(proposal),
          if (reject) 'reason': reason,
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
          message = reject ? s.approvalRejected : s.approvalPublished;
        }
      } else if (response.statusCode == 403) {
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
          OutlinedButton.icon(
            icon: const Icon(Icons.date_range),
            label: Text(
              dates == null
                  ? '${s.approvalFrom} – ${s.approvalUntil}'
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
      for (final row in rows)
        Card.outlined(
          child: ListTile(
            title: Text(_title(row)),
            subtitle: Text('${_date(row)} · ${_effect(row)}'),
            trailing: const Icon(Icons.chevron_right),
            onTap: () {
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

  Widget _meaning(_Row item) {
    final row = item['contract'] as _Row;
    final position = row['position'];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(_operation(item), style: Theme.of(context).textTheme.titleSmall),
        if (row['description'] != null) Text(row['description']),
        if (position != null)
          Text(
            '${row["direction"] == "OUTPUT" ? s.contractOutput : s.contractInput} · ${position["dataType"]} · ${position["required"] == true ? s.approvalRequired : s.approvalOptional}',
          ),
        Text(
          '${s.approvalMeaning} · ${item["label"] ?? _name(row["canonical"])}',
          style: Theme.of(context).textTheme.titleSmall,
        ),
        if (item['definition'] != null) Text(item['definition']),
        ExpansionTile(
          title: Text(s.detailShowTechnicalDetails),
          children: [
            SelectableText(const JsonEncoder.withIndent('  ').convert(row)),
          ],
        ),
      ],
    );
  }

  Widget _review(_Row proposal, List<_Row> rows) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(_title(proposal), style: Theme.of(context).textTheme.titleLarge),
      Text(_date(proposal)),
      const SizedBox(height: 12),
      Text(s.approvalEffect, style: Theme.of(context).textTheme.titleMedium),
      Text(_effect(proposal)),
      if (proposal['predecessorRevision'] != null)
        Text('${s.approvalBaseline} · ${proposal["predecessorRevision"]}'),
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
            ('evidence', s.detailShowTechnicalDetails),
          ])
            ChoiceChip(
              label: Text(label),
              selected: section == key,
              onSelected: (_) {
                section = key;
                offset = 0;
                _load();
              },
            ),
        ],
      ),
      if (section == 'validation') ValidationResults(proposal['checks']),
      if (section == 'evidence')
        SelectableText(const JsonEncoder.withIndent('  ').convert(proposal)),
      for (final row in rows)
        Card.outlined(
          child: ExpansionTile(
            title: Text(_itemTitle(row['current'] ?? row['previous'])),
            subtitle: Text(switch (row['change']) {
              'ADDED' => s.approvalAdded,
              'REMOVED' => s.approvalRemoved,
              'MODIFIED' => s.approvalModified,
              'ASSOCIATION' => s.approvalMapping,
              'UNCHANGED' => s.approvalUnchanged,
              _ =>
                row['current']['label'] ??
                    _name(row['current']['contract']['canonical']),
            }),
            childrenPadding: const EdgeInsets.all(StudioLayout.section),
            expandedCrossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (row['previous'] != null) ...[
                Text(s.approvalBefore),
                _meaning(row['previous']),
              ],
              if (row['current'] != null) _meaning(row['current']),
            ],
          ),
        ),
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
      if (proposal['canApprove'] == true || proposal['canReject'] == true) ...[
        Text(s.approvalScope),
        const SizedBox(height: 8),
        Wrap(
          spacing: 12,
          runSpacing: 8,
          children: [
            if (proposal['canApprove'] == true)
              FilledButton(
                onPressed: busy ? null : () => _decide(false),
                child: Text(s.approvalConfirm),
              ),
            if (proposal['canReject'] == true)
              OutlinedButton(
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
    return Column(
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
    );
  }
}
