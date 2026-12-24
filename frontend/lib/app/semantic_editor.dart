// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';

typedef _Data = Map<String, dynamic>;

Future<_Data> _request(
  AuthenticationService auth,
  Map<String, String> fields,
) async {
  final response = await auth.catalogRequest(fields);
  if (response.statusCode != 200) throw response.statusCode;
  return jsonDecode(utf8.decode(response.bodyBytes)) as _Data;
}

String _error(AppLocalizations s, Object e, {bool saving = false}) {
  if (e == 409) return s.editorStale;
  if (e == 403 || e is AuthenticationException) return s.editorDenied;
  if (e == 400) return s.editorInvalid;
  return saving ? s.editorUncertain : s.editorFailed;
}

String _source(AppLocalizations s, _Data row) =>
    row['enterprise'] == true ? s.editorEnterprise : s.editorStandard;
String _aliases(_Data term) => (term['synonyms'] as List? ?? []).join(', ');

class SemanticEditor extends StatefulWidget {
  const SemanticEditor({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<SemanticEditor> createState() => _SemanticEditorState();
}

class _SemanticEditorState extends State<SemanticEditor> {
  final search = TextEditingController();
  Timer? timer;
  int generation = 0, offset = 0;
  String source = 'all';
  bool busy = true;
  Object? failure;
  _Data? page;
  Map<String, String> get snapshot => {
    'head': page!['head'],
    'scope': page!['scope'],
  };

  @override
  void initState() {
    super.initState();
    load();
  }

  @override
  void dispose() {
    timer?.cancel();
    search.dispose();
    super.dispose();
  }

  Future<void> load([int start = 0]) async {
    timer?.cancel();
    final id = ++generation;
    setState(() {
      busy = true;
      failure = null;
    });
    try {
      final data = await _request(widget.authentication, {
        'action': 'list',
        'source': source,
        if (search.text.trim().isNotEmpty) 'query': search.text.trim(),
        if (start != 0) ...{'offset': '$start', ...snapshot},
      });
      if (!mounted || generation != id) return;
      if (data['rows'] is! List ||
          data['collections'] is! List ||
          data['head'] is! String ||
          data['scope'] is! String) {
        throw const FormatException();
      }
      setState(() {
        page = data;
        offset = start;
        busy = false;
      });
    } catch (e) {
      if (mounted && generation == id) {
        setState(() {
          failure = e;
          busy = false;
          page = null;
        });
      }
    }
  }

  Future<void> open([_Data? row]) async {
    final auth = widget.authentication;
    final session = auth.sessionGeneration;
    final saved = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (_) => _TermDialog(
        auth: auth,
        snapshot: snapshot,
        collections: (page!['collections'] as List).cast<_Data>(),
        row: row,
      ),
    );
    if (!mounted || session != auth.sessionGeneration) return;
    if (saved == true) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(AppLocalizations.of(context)!.editorSaved)),
      );
      search.clear();
      source = 'all';
      load();
    } else if (saved == false) {
      load();
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final rows = (page?['rows'] as List? ?? []).cast<_Data>();
    final create = !busy && (page?['collections'] as List? ?? []).isNotEmpty;
    return LayoutBuilder(
      builder: (context, box) {
        final small = box.maxWidth < 680;
        final query = TextField(
          controller: search,
          maxLength: 160,
          decoration: InputDecoration(
            border: const OutlineInputBorder(),
            counterText: '',
            isDense: true,
            prefixIcon: const Icon(Icons.search),
            hintText: s.editorSearch,
            suffixIcon: search.text.isEmpty
                ? null
                : IconButton(
                    icon: const Icon(Icons.clear),
                    onPressed: () {
                      search.clear();
                      load();
                    },
                  ),
          ),
          onSubmitted: (_) => load(),
          onChanged: (_) {
            timer?.cancel();
            generation++;
            setState(() => busy = true);
            timer = Timer(const Duration(milliseconds: 300), load);
          },
        );
        final filter = DropdownButton<String>(
          value: source,
          items: [
            for (final pair in {
              'all': s.editorAll,
              'enterprise': s.editorEnterprise,
              'standard': s.editorStandard,
            }.entries)
              DropdownMenuItem(value: pair.key, child: Text(pair.value)),
          ],
          onChanged: (v) {
            source = v!;
            load();
          },
        );
        Widget line(String name, String meaning, String origin, [_Data? row]) {
          final style = row == null
              ? Theme.of(context).textTheme.labelLarge
              : null;
          return Padding(
            padding: const EdgeInsets.symmetric(vertical: 8),
            child: Row(
              children: [
                Expanded(
                  flex: 3,
                  child: Text(
                    name,
                    style:
                        style ?? const TextStyle(fontWeight: FontWeight.w600),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  flex: 6,
                  child: Text(
                    meaning,
                    maxLines: 3,
                    overflow: TextOverflow.ellipsis,
                    style: style,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(flex: 2, child: Text(origin, style: style)),
                SizedBox(
                  width: 80,
                  child: row == null
                      ? null
                      : TextButton(
                          onPressed: () => open(row),
                          child: Text(s.editorOpen),
                        ),
                ),
              ],
            ),
          );
        }

        return ListView(
          padding: const EdgeInsets.all(StudioLayout.margin),
          children: [
            Wrap(
              alignment: WrapAlignment.spaceBetween,
              crossAxisAlignment: WrapCrossAlignment.center,
              runSpacing: 8,
              children: [
                Text(
                  s.semanticEditor,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                if (create)
                  FilledButton.icon(
                    onPressed: () => open(),
                    icon: const Icon(Icons.add),
                    label: Text(s.editorNew),
                  ),
              ],
            ),
            const SizedBox(height: 16),
            if (small) ...[
              query,
              Align(alignment: Alignment.centerLeft, child: filter),
            ] else
              Row(
                children: [
                  Expanded(child: query),
                  const SizedBox(width: 16),
                  filter,
                ],
              ),
            const SizedBox(height: 12),
            if (busy)
              const LinearProgressIndicator()
            else if (failure != null) ...[
              Text(_error(s, failure!)),
              TextButton(onPressed: () => load(), child: Text(s.editorRetry)),
            ] else if (rows.isEmpty)
              Text(s.editorEmpty)
            else ...[
              if (!small) line(s.editorTerm, s.editorMeaning, s.editorSource),
              for (final row in rows)
                if (small)
                  Card(
                    child: ListTile(
                      title: Text(row['name']),
                      subtitle: Text(
                        [row['meaning'], _source(s, row)].join('\n'),
                        maxLines: 5,
                        overflow: TextOverflow.ellipsis,
                      ),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: () => open(row),
                    ),
                  )
                else ...[
                  const Divider(height: 1),
                  line(row['name'], row['meaning'], _source(s, row), row),
                ],
              Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  if (offset > 0)
                    TextButton(
                      onPressed: () => load(offset - 6),
                      child: Text(s.editorBack),
                    ),
                  if (page?['more'] == true)
                    TextButton(
                      onPressed: () => load(offset + 6),
                      child: Text(s.editorNext),
                    ),
                ],
              ),
            ],
          ],
        );
      },
    );
  }
}

enum _Stage { detail, draft, review, matches }

class _TermDialog extends StatefulWidget {
  const _TermDialog({
    required this.auth,
    required this.snapshot,
    required this.collections,
    this.row,
  });
  final AuthenticationService auth;
  final Map<String, String> snapshot;
  final List<_Data> collections;
  final _Data? row;
  @override
  State<_TermDialog> createState() => _TermDialogState();
}

class _TermDialogState extends State<_TermDialog> {
  final name = TextEditingController(),
      meaning = TextEditingController(),
      aliases = TextEditingController(),
      usage = TextEditingController(),
      difference = TextEditingController();
  late final int session;
  late Map<String, String> snapshot;
  bool stale = false;
  late _Stage stage;
  String? collection, problem;
  _Data? term;
  _Data check = {};
  bool busy = false, refresh = false;
  bool get editing => widget.row != null;
  AppLocalizations get s => AppLocalizations.of(context)!;

  @override
  void initState() {
    super.initState();
    session = widget.auth.sessionGeneration;
    snapshot = widget.snapshot;
    stage = editing ? _Stage.detail : _Stage.draft;
    if (widget.collections.length == 1) {
      collection = widget.collections.first['id'];
    }
    if (editing) send('open');
  }

  @override
  void dispose() {
    for (final c in [name, meaning, aliases, usage, difference]) {
      c.dispose();
    }
    super.dispose();
  }

  // Refresh only the reference version. Keep every draft field and invalidate
  // the old preview so the next save requires a new comparison.
  Future<void> reload() async {
    if (busy || session != widget.auth.sessionGeneration) return;
    setState(() => busy = true);
    try {
      final page = await _request(widget.auth, {'action': 'list'});
      final current = <String, String>{
        'head': page['head'],
        'scope': page['scope'],
      };
      _Data? latest;
      if (editing) {
        final response = await _request(widget.auth, {
          ...current,
          'action': 'open',
          'concept': widget.row!['concept'],
        });
        latest = response['term'] as _Data;
        if (latest['editable'] != true) throw 403;
      } else if (!(page['collections'] as List).any(
        (c) => c['id'] == collection,
      )) {
        throw 403;
      }
      if (!mounted || session != widget.auth.sessionGeneration) return;
      snapshot = current;
      term = latest;
      check = {};
      refresh = stale = false;
      stage = _Stage.draft;
      problem = null;
    } catch (e) {
      if (mounted) problem = _error(s, e);
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Future<void> send(String action) async {
    if (busy || refresh || session != widget.auth.sessionGeneration) return;
    final saving = action == 'save';
    if (action != 'open') {
      if (name.text.trim().isEmpty ||
          meaning.text.trim().isEmpty ||
          (!editing && collection == null)) {
        setState(() => problem = s.editorInvalid);
        return;
      }
      if (editing &&
          meaning.text.trim() == term!['meaning'] &&
          aliases.text.trim() == _aliases(term!)) {
        setState(() => problem = s.editorUnchanged);
        return;
      }
      if (saving &&
          !editing &&
          (usage.text.trim().length < 12 ||
              difference.text.trim().length < 12)) {
        setState(() => problem = s.editorMinimum);
        return;
      }
    }
    setState(() {
      busy = true;
      problem = null;
    });
    try {
      final result = await _request(widget.auth, {
        ...snapshot,
        'action': action == 'open'
            ? 'open'
            : editing
            ? 'edit'
            : saving
            ? 'create'
            : 'check',
        if (editing) 'concept': widget.row!['concept'],
        if (action != 'open') ...{
          if (!editing) ...{
            'collection': collection!,
            'name': name.text.trim(),
          },
          'meaning': meaning.text.trim(),
          if (aliases.text.trim().isNotEmpty) 'synonyms': aliases.text.trim(),
          if (saving) ...{
            'preview': check['preview'],
            if (!editing) ...{
              'context': usage.text.trim(),
              'difference': difference.text.trim(),
            },
          },
        },
      });
      if (!mounted || session != widget.auth.sessionGeneration) return;
      if (action == 'open') {
        term = result['term'] as _Data;
        name.text = term!['name'];
        meaning.text = term!['meaning'];
        aliases.text = _aliases(term!);
      } else if (result['matches'] is List) {
        check = result;
        stage = _Stage.matches;
      } else if (saving && result['saved'] == true) {
        setState(() => busy = false);
        Navigator.pop(context, true);
        return;
      } else if (!saving && result['preview'] is String) {
        check = result;
        stage = _Stage.review;
      } else {
        throw const FormatException();
      }
    } catch (e) {
      if (mounted) {
        problem = _error(s, e, saving: saving);
        stale = e == 409 && action != 'open';
        refresh = e == 409 || e == 403 || saving && e != 400;
      }
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Widget field(TextEditingController c, String label, int max) => Padding(
    padding: const EdgeInsets.only(top: 14),
    child: TextField(
      controller: c,
      enabled: !busy,
      maxLength: max,
      decoration: InputDecoration(
        labelText: label,
        border: const OutlineInputBorder(),
        counterText: '',
      ),
    ),
  );
  Widget summary(_Data row) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(row['name'], style: Theme.of(context).textTheme.titleMedium),
      Text(row['meaning']),
      if (_aliases(row).isNotEmpty)
        Text(_aliases(row), style: Theme.of(context).textTheme.bodySmall),
    ],
  );
  @override
  Widget build(BuildContext context) {
    final detail = stage == _Stage.detail,
        review = stage == _Stage.review,
        matches = stage == _Stage.matches;
    return PopScope(
      canPop: !busy,
      child: AlertDialog(
        scrollable: true,
        insetPadding: const EdgeInsets.all(16),
        title: Text(
          detail
              ? s.editorTerm
              : review
              ? s.editorReview
              : editing
              ? s.editorEdit
              : s.editorNew,
        ),
        content: SizedBox(
          width: 510,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (detail && term != null) ...[
                Text(_source(s, term!)),
                summary(term!),
                if (term!['editable'] != true) Text(s.editorReadOnly),
                if (term!['previous'] != null)
                  ExpansionTile(
                    title: Text(s.editorDetails),
                    children: [
                      Text(s.editorPrevious),
                      summary(term!['previous']),
                    ],
                  ),
              ],
              if (stage == _Stage.draft) ...[
                Text(s.editorEnglish),
                if (editing) Text(s.editorKeep),
                if (!editing && widget.collections.length > 1)
                  DropdownButton<String>(
                    value: collection,
                    hint: Text(s.editorCollection),
                    isExpanded: true,
                    items: [
                      for (final c in widget.collections)
                        DropdownMenuItem<String>(
                          value: c['id'],
                          child: Text(c['name']),
                        ),
                    ],
                    onChanged: busy
                        ? null
                        : (v) => setState(() => collection = v),
                  ),
                if (editing)
                  Text(
                    name.text,
                    style: Theme.of(context).textTheme.titleMedium,
                  )
                else
                  field(name, s.editorName, 160),
                field(meaning, s.editorDefinition, 1024),
                field(aliases, s.editorAliases, 512),
              ],
              if (matches) ...[
                Text(
                  (check['matches'] as List).isEmpty
                      ? s.editorBlocked
                      : s.editorSimilar,
                ),
                for (final row in check['matches'])
                  ExpansionTile(
                    title: Text(row['name']),
                    subtitle: Text(_source(s, row)),
                    children: [summary(row)],
                  ),
              ],
              if (review) ...[
                if (editing) ...[
                  Text(s.editorBefore),
                  summary(term!),
                  const Divider(),
                  Text(s.editorAfter),
                ],
                summary({
                  'name': name.text.trim(),
                  'meaning': meaning.text.trim(),
                  'synonyms': [aliases.text.trim()],
                }),
                if (!editing) ...[
                  field(usage, s.editorWhen, 1024),
                  field(difference, s.editorDifference, 1024),
                  Text(s.editorMinimum),
                ] else ...[
                  Text([s.editorImpact, check['affected']].join(' · ')),
                  Text([s.editorAmbiguous, check['ambiguous']].join(' · ')),
                ],
              ],
              if (problem != null)
                SelectionArea(
                  child: Text(
                    problem!,
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.error,
                    ),
                  ),
                ),
              if (busy) const LinearProgressIndicator(),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: busy
                ? null
                : () => Navigator.pop(context, refresh ? false : null),
            child: Text(detail || refresh ? s.editorClose : s.editorCancel),
          ),
          if (stale)
            FilledButton(
              onPressed: busy ? null : reload,
              child: Text(s.editorReload),
            ),
          if (review || matches)
            TextButton(
              onPressed: busy
                  ? null
                  : () => setState(() {
                      stage = _Stage.draft;
                      if (!refresh) problem = null;
                    }),
              child: Text(s.editorBack),
            ),
          if (detail && term?['editable'] == true)
            FilledButton(
              onPressed: () => setState(() => stage = _Stage.draft),
              child: Text(s.editorEdit),
            ),
          if (!detail && !matches && !refresh)
            FilledButton(
              onPressed: busy ? null : () => send(review ? 'save' : 'check'),
              child: Text(
                review
                    ? (editing ? s.editorSave : s.editorCreate)
                    : s.editorCheck,
              ),
            ),
        ],
      ),
    );
  }
}
