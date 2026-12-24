// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:file_selector/file_selector.dart';
import 'package:flutter/material.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'api.dart';

part 'dialogs.dart';

String _caption(AppLocalizations s, String code) => switch (code) {
  'ACTIVE' => s.ontActiveOne,
  'INSTALLED' => s.ontInstalledOne,
  'AVAILABLE' => s.ontAvailableOne,
  'RETIRED' => s.ontRetiredOne,
  'ACTIVATE' => s.ontActivate,
  'DEACTIVATE' => s.ontDeactivate,
  'UPGRADE' => s.ontUpgrade,
  'RETIRE' => s.ontRetire,
  'PENDING_RESTART' => s.ontPending,
  'APPLIED' => s.ontApplied,
  'CANCELLED' => s.ontCancelled,
  'REJECTED' => s.ontRejected,
  'AMBIGUOUS' => s.ontAmbiguous,
  'STRONG_EVIDENCE' => s.ontStrong,
  'UNMATCHED' => s.ontUnmatched,
  'LOCAL_ADMINISTRATOR' => s.localAdministrator,
  _ => code,
};

// Different entry points can share a publisher and artifact version.
String _name(Json row) {
  final entry = row['entry'];
  return entry == null || entry == 'default'
      ? row['name']
      : "${row['name']} · $entry";
}

String _edition(Json row) => "${_name(row)} · ${row['version']}";
String _when(String raw) => DateTime.parse(
  raw,
).toLocal().toIso8601String().substring(0, 16).replaceFirst('T', ' ');
bool _customer(Json row) =>
    (row['distribution'] as String).startsWith('external-');
String _key(Json row) => "${row['distribution']}/${row['entry']}";
const _gap = SizedBox(height: 12);
const _ink = Color(0xff103f4b);
const _border = Color(0xffd9e3e7);

Widget _panel(Widget child) => Container(
  width: double.infinity,
  decoration: BoxDecoration(
    border: Border.all(color: _border),
    borderRadius: BorderRadius.circular(10),
  ),
  clipBehavior: Clip.antiAlias,
  child: child,
);
Widget _line(String name, Object? value) {
  final label = value is List ? value.join('\n') : value?.toString() ?? '';
  if (label.isEmpty) return const SizedBox.shrink();
  return Padding(
    padding: const EdgeInsets.symmetric(vertical: 5),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          name,
          style: const TextStyle(color: Color(0xff486470), fontSize: 12),
        ),
        SelectableText(
          label,
          style: const TextStyle(fontWeight: FontWeight.w500),
        ),
      ],
    ),
  );
}

Widget _notice(String text, {bool alert = false}) => Container(
  padding: const EdgeInsets.all(12),
  margin: const EdgeInsets.only(bottom: 10),
  decoration: BoxDecoration(
    color: alert ? const Color(0xffffefeb) : const Color(0xffeaf4f6),
    borderRadius: BorderRadius.circular(8),
  ),
  child: Row(
    children: [
      Icon(
        alert ? Icons.error_outline : Icons.info_outline,
        size: 19,
        color: alert ? Colors.red.shade800 : _ink,
      ),
      const SizedBox(width: 8),
      Expanded(
        child: Text(text, style: const TextStyle(color: _ink)),
      ),
    ],
  ),
);
Widget _badge(AppLocalizations s, String state) {
  final (bg, fg) = switch (state) {
    'ACTIVE' => (const Color(0xffdcf4ea), const Color(0xff14654a)),
    'INSTALLED' => (const Color(0xffe0edff), const Color(0xff245486)),
    'RETIRED' => (const Color(0xfff7e9de), const Color(0xff834415)),
    _ => (const Color(0xffedf1f4), const Color(0xff405761)),
  };
  return Container(
    padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
    decoration: BoxDecoration(
      color: bg,
      borderRadius: BorderRadius.circular(20),
    ),
    child: Text(
      _caption(s, state),
      style: TextStyle(color: fg, fontWeight: FontWeight.w600, fontSize: 12),
    ),
  );
}

Widget _pager(
  AppLocalizations s,
  int offset,
  Json data,
  int step,
  void Function(int) go,
) {
  final n = (data['items'] as List).length;
  final total = data['total'];
  return Row(
    mainAxisAlignment: MainAxisAlignment.end,
    children: [
      Flexible(
        child: Text(
          "${n == 0 ? 0 : offset + 1}–${offset + n}${total == null ? '' : ' / $total'}",
        ),
      ),
      IconButton(
        tooltip: s.ontPrevious,
        onPressed: offset == 0 ? null : () => go(offset - step),
        icon: const Icon(Icons.chevron_left),
      ),
      IconButton(
        tooltip: s.ontNext,
        onPressed: data['nextOffset'] == null
            ? null
            : () => go(data['nextOffset']),
        icon: const Icon(Icons.chevron_right),
      ),
    ],
  );
}

class OntologyScreen extends StatefulWidget {
  const OntologyScreen({
    super.key,
    required this.authentication,
    this.chooseFile,
  });
  final Future<XFile?> Function()? chooseFile;
  final AuthenticationService authentication;
  @override
  State<OntologyScreen> createState() => _OntologyScreenState();
}

class _OntologyScreenState extends State<OntologyScreen> {
  late final api = OntologyApi(widget.authentication);
  final search = TextEditingController();
  Json? data, selected, detail;
  int offset = 0;
  bool busy = false;
  String kind = 'ALL', status = 'ALL', query = '';
  Object? error;
  AppLocalizations get s => AppLocalizations.of(context)!;
  String get revision => data!['revision'];
  @override
  void initState() {
    super.initState();
    _run(() => _load(refresh: true));
  }

  @override
  void dispose() {
    search.dispose();
    super.dispose();
  }

  Future<void> _run(Future<void> Function() operation) async {
    if (busy) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      await operation();
    } catch (e) {
      if (mounted) {
        setState(() {
          error = e;
          if (e is AuthenticationException) {
            data = null;
            selected = null;
            detail = null;
          }
        });
      }
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Future<void> _load({bool refresh = false, int start = 0}) async {
    var page = refresh ? await api.read('') : data!;
    if (!refresh || kind != 'ALL' || status != 'ALL' || query.isNotEmpty) {
      page = await api.read('page', {
        'revision': page['revision'],
        'offset': start,
        if (query.isNotEmpty) 'query': query,
        'kind': kind,
        'state': status,
      });
    }
    if (!mounted) return;
    final rows = (page['items'] as List).cast<Json>();
    final prior = selected;
    final row = prior == null
        ? null
        : rows.where((r) => _key(r) == _key(prior)).firstOrNull;
    setState(() {
      data = page;
      offset = start;
      detail = null;
      selected = null;
    });
    if (row != null) await _select(row);
  }

  void _filters({String? type, String? state, bool clear = false}) {
    if (busy) return;
    if (clear) search.clear();
    kind = clear ? 'ALL' : type ?? kind;
    status = clear ? 'ALL' : state ?? status;
    query = search.text.trim();
    _run(() => _load());
  }

  Json _target(Json row) => {
    'revision': revision,
    'distribution': row['distribution'],
    'entry': row['entry'],
  };
  Future<void> _select(Json row) async {
    final info = await api.read('detail', _target(row));
    if (mounted) {
      setState(() {
        selected = row;
        detail = info;
      });
    }
  }

  Future<void> _changed() async {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(s.ontSaved)));
    search.clear();
    query = '';
    status = kind = 'ALL';
    setState(() {
      data = null;
      selected = null;
      detail = null;
    });
    await _load(refresh: true);
  }

  Future<void> _review(String action) async {
    final row = selected!;
    final install = action == 'INSTALL';
    final reason = install
        ? ''
        : await _reason(context, _caption(s, action), _edition(row));
    if (!mounted || reason == null) return;
    final body = install
        ? _target(row)
        : <String, dynamic>{
            'revision': revision,
            'receipt': row['receipt'],
            'action': action,
            'reason': reason,
          };
    final result = await api.read(install ? 'preview' : 'plan', body);
    if (!mounted) return;
    if (!await _confirm(context, action, row, result, detail!)) return;
    if (!mounted) return;
    await api.read(install ? 'install' : 'apply', {
      ...body,
      'accept': result[install ? 'digest' : 'accept'],
      if (!install) 'confirmDependencies': true,
    });
    await _changed();
  }

  String _pending(Json page) =>
      "${s.ontPending} · ${_caption(s, page['pendingAction'])} · ${page['pendingEdition']}";
  Future<void> _cancel() async {
    final accepted = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.ontCancelPending),
        content: Text(_pending(data!)),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: Text(s.ontKeep),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.ontCancelPending),
          ),
        ],
      ),
    );
    if (accepted != true || !mounted) return;
    await api.read('cancel', {
      'revision': revision,
      'accept': data!['pendingRestart'],
    });
    await _changed();
  }

  void _inspect({bool semantic = false}) {
    showDialog<void>(
      context: context,
      builder: (_) => _Inspection(
        api: api,
        revision: revision,
        row: semantic ? selected : null,
      ),
    );
  }

  Future<void> _import() async {
    final ok = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (_) =>
          _Import(api: api, revision: revision, choose: widget.chooseFile),
    );
    if (ok == true) await _changed();
  }

  @override
  Widget build(BuildContext context) {
    final page = data;
    final pending = page?['pendingRestart'] != null;
    return Material(
      color: Colors.white,
      child: LayoutBuilder(
        builder: (context, box) {
          final narrow =
              box.maxWidth < 850 ||
              MediaQuery.textScalerOf(context).scale(14) > 19;
          final only = narrow && detail != null;
          return Column(
            children: [
              SizedBox(
                height: 3,
                child: busy && ModalRoute.isCurrentOf(context) == true
                    ? const LinearProgressIndicator()
                    : null,
              ),
              Expanded(
                child: AbsorbPointer(
                  absorbing: busy,
                  child: ListView(
                    key: ValueKey(only),
                    padding: const EdgeInsets.all(16),
                    children: [
                      Row(
                        children: [
                          if (only)
                            BackButton(
                              onPressed: () => setState(() {
                                detail = null;
                                selected = null;
                              }),
                            ),
                          Expanded(
                            child: Text(
                              only ? s.ontDetails : s.ontTitle,
                              style: const TextStyle(
                                fontWeight: FontWeight.w700,
                                fontSize: 22,
                                color: _ink,
                              ),
                            ),
                          ),
                          IconButton(
                            tooltip: s.ontRefresh,
                            onPressed: () => _run(() => _load(refresh: true)),
                            icon: const Icon(Icons.refresh),
                          ),
                        ],
                      ),
                      if (!only) ...[
                        Wrap(
                          alignment: WrapAlignment.spaceBetween,
                          crossAxisAlignment: WrapCrossAlignment.center,
                          runSpacing: 8,
                          children: [
                            Text(s.ontIntro),
                            Wrap(
                              spacing: 8,
                              runSpacing: 6,
                              children: [
                                OutlinedButton.icon(
                                  onPressed: page == null
                                      ? null
                                      : () => _inspect(),
                                  icon: const Icon(Icons.history),
                                  label: Text(s.ontHistory),
                                ),
                                FilledButton.icon(
                                  onPressed: page == null || pending
                                      ? null
                                      : () => _run(_import),
                                  icon: const Icon(Icons.add),
                                  label: Text(s.ontImport),
                                ),
                              ],
                            ),
                          ],
                        ),
                        _gap,
                      ],
                      if (error != null)
                        _notice(message(s, error!), alert: true),
                      if (pending) ...[
                        _notice('${_pending(page!)}. ${s.ontRestart}'),
                        Align(
                          alignment: Alignment.centerLeft,
                          child: TextButton.icon(
                            onPressed: () => _run(_cancel),
                            icon: const Icon(Icons.undo),
                            label: Text(s.ontCancelPending),
                          ),
                        ),
                        _gap,
                      ],
                      if (page != null && !only) ...[_filtersBar(page), _gap],
                      if (page != null)
                        if (only)
                          _details(pending)
                        else if (narrow)
                          _inventory(page)
                        else
                          Row(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Expanded(flex: 6, child: _inventory(page)),
                              const SizedBox(width: 12),
                              Expanded(
                                flex: 4,
                                child: detail == null
                                    ? _panel(
                                        Padding(
                                          padding: const EdgeInsets.all(24),
                                          child: Column(
                                            children: [
                                              const Icon(
                                                Icons.account_tree_outlined,
                                                size: 38,
                                                color: Color(0xff57808d),
                                              ),
                                              _gap,
                                              Text(
                                                s.ontDetails,
                                                style: Theme.of(
                                                  context,
                                                ).textTheme.titleMedium,
                                              ),
                                              _gap,
                                              Text(
                                                s.ontSelect,
                                                textAlign: TextAlign.center,
                                              ),
                                            ],
                                          ),
                                        ),
                                      )
                                    : _details(pending),
                              ),
                            ],
                          ),
                    ],
                  ),
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  Widget _filtersBar(Json page) {
    final counts = page['counts'] as Json;
    final labels = {
      'ALL': s.ontAll,
      'ACTIVE': s.ontActive,
      'INSTALLED': s.ontInstalled,
      'AVAILABLE': s.ontAvailable,
      'RETIRED': s.ontRetired,
    };
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 6,
          runSpacing: 4,
          children: [
            for (final entry in labels.entries)
              ChoiceChip(
                showCheckmark: false,
                selected: entry.key == status,
                label: Text(
                  "${entry.value}  ${entry.key == 'ALL' ? counts.values.cast<int>().fold(0, (a, b) => a + b) : counts[entry.key] ?? 0}",
                ),
                onSelected: (_) => _filters(state: entry.key),
              ),
          ],
        ),
        const SizedBox(height: 8),
        Wrap(
          spacing: 10,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            SizedBox(
              width: 340,
              child: TextField(
                controller: search,
                maxLength: 256,
                textInputAction: TextInputAction.search,
                onSubmitted: (_) => _filters(),
                decoration: InputDecoration(
                  labelText: s.ontSearch,
                  counterText: '',
                  border: const OutlineInputBorder(),
                  suffixIcon: IconButton(
                    tooltip: s.ontSearch,
                    onPressed: () => _filters(),
                    icon: const Icon(Icons.search),
                  ),
                ),
              ),
            ),
            DropdownButton<String>(
              value: kind,
              items: [
                for (final e in {
                  'ALL': s.ontAllTypes,
                  'PACKAGED': s.ontPackaged,
                  'CUSTOMER': s.ontCustomer,
                }.entries)
                  DropdownMenuItem(value: e.key, child: Text(e.value)),
              ],
              onChanged: (v) => _filters(type: v),
            ),
            if (query.isNotEmpty || kind != 'ALL' || status != 'ALL')
              TextButton(
                onPressed: () => _filters(clear: true),
                child: Text(s.ontClear),
              ),
          ],
        ),
      ],
    );
  }

  Widget _inventory(Json page) => _panel(
    LayoutBuilder(
      builder: (context, box) {
        final wide =
            box.maxWidth >= 530 &&
            MediaQuery.textScalerOf(context).scale(14) <= 16;
        Widget cells(Widget name, Widget type, Widget version, Widget state) =>
            Row(
              children: [
                Expanded(flex: 4, child: name),
                Expanded(flex: 2, child: type),
                Expanded(flex: 2, child: version),
                Expanded(
                  flex: 3,
                  child: Align(alignment: Alignment.centerLeft, child: state),
                ),
                const SizedBox(width: 18),
              ],
            );
        final items = (page['items'] as List).cast<Json>();
        return Column(
          children: [
            if (wide)
              Container(
                color: const Color(0xfff2f6f8),
                padding: const EdgeInsets.symmetric(
                  horizontal: 12,
                  vertical: 11,
                ),
                child: DefaultTextStyle(
                  style: const TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w600,
                    color: _ink,
                  ),
                  child: cells(
                    Text(s.ontName),
                    Text(s.ontType),
                    Text(s.ontVersion),
                    Text(s.ontState),
                  ),
                ),
              ),
            if (items.isEmpty)
              Padding(
                padding: const EdgeInsets.all(20),
                child: Text(s.ontEmpty),
              ),
            for (final row in items) ...[
              Material(
                color: selected != null && _key(selected!) == _key(row)
                    ? const Color(0xffe1f3f2)
                    : Colors.white,
                child: InkWell(
                  onTap: () => _run(() => _select(row)),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 12,
                      vertical: 12,
                    ),
                    child: Row(
                      children: [
                        Expanded(
                          child: wide
                              ? cells(
                                  Text(
                                    _name(row),
                                    style: const TextStyle(
                                      fontWeight: FontWeight.w600,
                                    ),
                                  ),
                                  Text(
                                    _customer(row)
                                        ? s.ontCustomer
                                        : s.ontPackaged,
                                  ),
                                  Text(row['version']),
                                  _badge(s, row['state']),
                                )
                              : Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(
                                      _edition(row),
                                      style: const TextStyle(
                                        fontWeight: FontWeight.w600,
                                      ),
                                    ),
                                    const SizedBox(height: 5),
                                    Wrap(
                                      spacing: 10,
                                      runSpacing: 4,
                                      children: [
                                        Text(
                                          _customer(row)
                                              ? s.ontCustomer
                                              : s.ontPackaged,
                                        ),
                                        _badge(s, row['state']),
                                      ],
                                    ),
                                  ],
                                ),
                        ),
                        Icon(
                          row['protectedRoot'] == true
                              ? Icons.lock_outline
                              : Icons.chevron_right,
                          size: 18,
                          color: _ink,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
              const Divider(height: 1, color: _border),
            ],
            _pager(s, offset, page, 16, (i) => _run(() => _load(start: i))),
          ],
        );
      },
    ),
  );
  Widget _relations(String title, List values) {
    if (values.isEmpty) return _line(title, s.ontNone);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('$title (${values.length})'),
        for (final String label in values)
          TextButton.icon(
            icon: const Icon(Icons.search, size: 16),
            label: Text(label),
            onPressed: label.length > 256
                ? null
                : () {
                    search.text = label.replaceFirst(' · ', ' ');
                    setState(() {
                      selected = null;
                      detail = null;
                    });
                    _filters(type: 'ALL', state: 'ALL');
                  },
          ),
      ],
    );
  }

  Widget _details(bool pending) {
    final row = selected!, info = detail!;
    final managed = row['receipt'] != null;
    final active = row['state'] == 'ACTIVE';
    final deps =
        info['dependencies'] ??
        [...?info['requires'] as List?, ...?info['prerequisites'] as List?];
    return _panel(
      Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(
                  child: Text(
                    _name(row),
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                ),
                IconButton(
                  tooltip: s.ontClose,
                  icon: const Icon(Icons.close),
                  onPressed: () => setState(() {
                    detail = null;
                    selected = null;
                  }),
                ),
              ],
            ),
            Wrap(
              spacing: 10,
              children: [_badge(s, row['state']), Text(row['version'])],
            ),
            _gap,
            if (row['protectedRoot'] == true)
              _notice(s.ontProtected)
            else if (active && !managed)
              _notice(s.ontBaseline),
            if (info['replaces'] != null)
              _line(s.ontReplaces, info['replaces']),
            Wrap(
              spacing: 8,
              runSpacing: 6,
              children: [
                if (!pending && row['state'] == 'AVAILABLE')
                  FilledButton(
                    onPressed: () => _run(() => _review('INSTALL')),
                    child: Text(s.ontInstall),
                  ),
                if (!pending && managed && row['state'] != 'RETIRED')
                  for (final action
                      in active
                          ? ['DEACTIVATE']
                          : [
                              info['replaces'] == null ? 'ACTIVATE' : 'UPGRADE',
                              'RETIRE',
                            ])
                    OutlinedButton(
                      onPressed: () => _run(() => _review(action)),
                      child: Text(_caption(s, action)),
                    ),
                if (managed && _customer(row))
                  OutlinedButton.icon(
                    onPressed: () => _inspect(semantic: true),
                    icon: const Icon(Icons.manage_search),
                    label: Text(s.ontSemantics),
                  ),
              ],
            ),
            _line(s.ontLicense, info['license']),
            if (info['installedAt'] != null)
              _line(s.ontInstalledOne, _when(info['installedAt'])),
            _relations(s.ontDependencies, deps),
            _relations(s.ontDependents, info['dependentNames'] ?? []),
            if (managed)
              Text(
                s.ontReferences,
                style: Theme.of(context).textTheme.bodySmall,
              ),
            if (_customer(row)) _languages(s, info['coordinates']),
            ExpansionTile(
              tilePadding: EdgeInsets.zero,
              title: Text(s.ontTechnical),
              children: [
                _line('IRI', info['ontologyIri']),
                _line('${s.ontVersion} IRI', info['versionIri']),
                _line(s.ontSource, row['distribution']),
                _line(s.ontReceipt, row['receipt']),
                _line(s.ontBefore, data!['composition']),
                if (!_customer(row))
                  for (final e in (info['coordinates'] as Json).entries)
                    _line(e.key, e.value),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
