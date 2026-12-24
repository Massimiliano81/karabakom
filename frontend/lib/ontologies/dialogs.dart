// SPDX-License-Identifier: Apache-2.0
part of 'screen.dart';

Widget _languages(AppLocalizations s, Json c) => _line(
  s.ontLanguage,
  "${s.ontExplicit} · ${c['english']}\n${s.ontUntagged} · ${c['untagged']}\n${s.ontOther} · ${c['other']}",
);

Widget _body(List<Widget> children) => SizedBox(
  width: 560,
  child: Column(
    mainAxisSize: MainAxisSize.min,
    crossAxisAlignment: CrossAxisAlignment.start,
    children: children,
  ),
);

Future<String?> _reason(BuildContext context, String title, String edition) {
  String reason = '';
  return showDialog<String>(
    context: context,
    builder: (ctx) => StatefulBuilder(
      builder: (ctx, update) {
        final s = AppLocalizations.of(ctx)!;
        return AlertDialog(
          scrollable: true,
          title: Text(title),
          content: _body([
            Text(edition),
            _gap,
            TextField(
              autofocus: true,
              maxLength: 256,
              decoration: InputDecoration(labelText: s.ontReason),
              onChanged: (v) => update(() => reason = v.trim()),
            ),
          ]),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: Text(s.ontCancel),
            ),
            FilledButton(
              onPressed:
                  reason.isEmpty ||
                      RegExp(r'[\x00-\x1f\x7f-\x9f]').hasMatch(reason)
                  ? null
                  : () => Navigator.pop(ctx, reason),
              child: Text(s.ontPlan),
            ),
          ],
        );
      },
    ),
  );
}

Future<bool> _confirm(
  BuildContext context,
  String action,
  Json row,
  Json result,
  Json detail,
) async {
  final install = action == 'INSTALL';
  final plan = result['plan'] as Json?;
  final deps =
      (install ? result['dependencies'] : plan!['selection']['required'])
          as List;
  final additional = (result['additionalNames'] as List?) ?? [];
  bool consent = false;
  return await showDialog<bool>(
        context: context,
        builder: (ctx) => StatefulBuilder(
          builder: (ctx, update) {
            final s = AppLocalizations.of(ctx)!;
            return AlertDialog(
              scrollable: true,
              title: Text(install ? s.ontReview : _caption(s, action)),
              content: _body([
                _line(s.ontEdition, _edition(row)),
                _line(s.ontLicense, detail['license']),
                if (action == 'UPGRADE')
                  _line(s.ontReplaces, detail['replaces']),
                _notice(
                  install
                      ? s.ontInactive
                      : action == 'RETIRE'
                      ? s.ontRetireWarning
                      : s.ontRestart,
                  alert: action == 'RETIRE',
                ),
                _line(s.ontReason, plan?['reason']),
                _line(s.ontDependencies, deps.isEmpty ? s.ontNone : deps),
                _line(s.ontAdditional, additional),
                if (deps.isNotEmpty || additional.isNotEmpty)
                  CheckboxListTile(
                    contentPadding: EdgeInsets.zero,
                    value: consent,
                    onChanged: (v) => update(() => consent = v!),
                    title: Text(s.ontConsent),
                  ),
                ExpansionTile(
                  title: Text(s.ontTechnical),
                  children: [
                    _line('IRI', detail['versionIri']),
                    _line(s.ontReceipt, plan?['receipt']),
                    _line(s.ontHead, plan?['head']),
                    _line(s.ontActive, plan?['selection']['active']),
                    _line(
                      s.ontBefore,
                      plan?['before'] ?? result['composition'],
                    ),
                    _line(s.ontAfter, plan?['after'] ?? result['candidate']),
                    _line('SHA-256', result['digest'] ?? result['accept']),
                  ],
                ),
              ]),
              actions: [
                TextButton(
                  onPressed: () => Navigator.pop(ctx),
                  child: Text(s.ontCancel),
                ),
                FilledButton(
                  onPressed: consent || deps.isEmpty && additional.isEmpty
                      ? () => Navigator.pop(ctx, true)
                      : null,
                  child: Text(install ? s.ontInstall : s.ontApply),
                ),
              ],
            );
          },
        ),
      ) ??
      false;
}

class _Import extends StatefulWidget {
  const _Import({required this.api, required this.revision, this.choose});
  final OntologyApi api;
  final String revision;
  final Future<XFile?> Function()? choose;
  @override
  State<_Import> createState() => _ImportState();
}

class _ImportState extends State<_Import> {
  String name = '', license = '', language = 'TAGGED', file = '', source = '';
  bool rights = false, english = false, busy = false;
  Json? review;
  Object? error;
  Future<void> run(Future<void> Function() work) async {
    if (busy) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      await work();
    } catch (e) {
      error = e;
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Future<void> pick() async {
    final x =
        await (widget.choose?.call() ??
            openFile(
              acceptedTypeGroups: [
                const XTypeGroup(label: 'N-Triples', extensions: ['nt']),
              ],
            ));
    if (x == null) return;
    source = file = '';
    if (!x.name.toLowerCase().endsWith('.nt') || await x.length() > 131072) {
      throw const FormatException();
    }
    final bytes = await x.readAsBytes();
    if (bytes.isEmpty || bytes.length > 131072) throw const FormatException();
    utf8.decode(bytes);
    source = base64Encode(bytes);
    file = x.name;
  }

  Future<void> submit() async {
    final body = {
      'revision': widget.revision,
      'name': name.trim(),
      'license': license.trim(),
      'language': language,
      'source': source,
    };
    if (review == null) {
      review = await widget.api.read('import/preview', body);
    } else {
      await widget.api.read('import/install', {
        ...body,
        'accept': review!['accept'],
        'confirmRights': rights,
        'confirmEnglish': english,
      });
      if (mounted) Navigator.pop(context, true);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final edition = review?['preview']['edition'] as Json?;
    final need = review?['requiresEnglishConfirmation'] == true;
    final valid =
        RegExp(r'^[A-Za-z0-9][A-Za-z0-9 ._-]{0,79}$').hasMatch(name.trim()) &&
        RegExp(
          r'^[A-Za-z0-9][A-Za-z0-9 ._+()-]{0,95}$',
        ).hasMatch(license.trim());
    return PopScope(
      canPop: !busy,
      child: AlertDialog(
        scrollable: true,
        title: Text(s.ontImport),
        content: AbsorbPointer(
          absorbing: busy,
          child: _body([
            if (edition == null) ...[
              Text(s.ontFileHelp),
              _gap,
              OutlinedButton.icon(
                onPressed: () => run(pick),
                icon: const Icon(Icons.folder_open),
                label: Text(s.ontChoose),
              ),
              Text(file),
              _gap,
              Text(s.ontAscii),
              TextFormField(
                enabled: !busy,
                initialValue: name,
                maxLength: 80,
                decoration: InputDecoration(labelText: s.ontName),
                onChanged: (v) => setState(() => name = v),
              ),
              TextFormField(
                enabled: !busy,
                initialValue: license,
                maxLength: 96,
                decoration: InputDecoration(labelText: s.ontLicense),
                onChanged: (v) => setState(() => license = v),
              ),
              Text(s.ontLanguage),
              DropdownButton<String>(
                isExpanded: true,
                value: language,
                items: [
                  DropdownMenuItem(value: 'TAGGED', child: Text(s.ontTagged)),
                  DropdownMenuItem(value: 'ENGLISH', child: Text(s.ontEnglish)),
                ],
                onChanged: (v) => setState(() => language = v!),
              ),
              Text(s.ontTags),
            ] else ...[
              _line(s.ontEdition, _edition(edition)),
              _line(s.ontLicense, edition['license']),
              _line('IRI', edition['versionIri']),
              _line(s.ontDependencies, review!['preview']['dependencies']),
              _languages(s, edition['coordinates']),
              _line('SHA-256', edition['coordinates']['sha256']),
              _notice(s.ontInactive),
              if (need && language != 'ENGLISH')
                _notice(s.ontLanguageRequired, alert: true)
              else ...[
                if (need)
                  CheckboxListTile(
                    value: english,
                    onChanged: (v) => setState(() => english = v!),
                    title: Text(s.ontEnglishConsent),
                  ),
                CheckboxListTile(
                  value: rights,
                  onChanged: (v) => setState(() => rights = v!),
                  title: Text(s.ontRights),
                ),
              ],
            ],
            if (error != null)
              _notice(
                error is FormatException ? s.ontFileError : message(s, error!),
                alert: true,
              ),
            if (busy) const LinearProgressIndicator(),
          ]),
        ),
        actions: [
          TextButton(
            onPressed: busy ? null : () => Navigator.pop(context),
            child: Text(s.ontCancel),
          ),
          if (edition != null)
            TextButton(
              onPressed: busy
                  ? null
                  : () => setState(() {
                      review = null;
                      error = null;
                      rights = english = false;
                    }),
              child: Text(MaterialLocalizations.of(context).backButtonTooltip),
            ),
          FilledButton(
            onPressed:
                busy ||
                    (edition == null
                        ? source.isEmpty || !valid
                        : !rights || need && !english)
                ? null
                : () => run(submit),
            child: Text(edition == null ? s.ontPreview : s.ontInstall),
          ),
        ],
      ),
    );
  }
}

class _Inspection extends StatefulWidget {
  const _Inspection({
    required this.api,
    required this.revision,
    required this.row,
  });
  final OntologyApi api;
  final String revision;
  final Json? row;
  @override
  State<_Inspection> createState() => _InspectionState();
}

class _InspectionState extends State<_Inspection> {
  late String mode = widget.row == null ? 'history' : 'semantics';
  String category = 'SCHEMA', query = '', description = '';
  int offset = 0;
  Object? error;
  Json? data;
  bool busy = false;
  @override
  void initState() {
    super.initState();
    load(mode);
  }

  Future<void> load(String next, [int start = 0]) async {
    if (busy) return;
    setState(() {
      busy = true;
      mode = next;
      error = null;
      data = null;
      offset = start;
    });
    try {
      data = await widget.api.read(next, {
        'revision': widget.revision,
        if (widget.row != null) 'receipt': widget.row!['receipt'],
        if (next == 'match') ...{
          'query': query.trim(),
          'category': category,
          if (description.trim().isNotEmpty) 'description': description.trim(),
        } else
          'offset': start,
      });
    } catch (e) {
      error = e;
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Widget item(AppLocalizations s, Json entry) {
    if (mode == 'semantics') {
      final word = entry['word'];
      return ExpansionTile(
        title: Text(word['value']),
        subtitle: entry['reviewRequired'] == true
            ? Text(s.ontReviewRequired)
            : null,
        children: [
          _line('IRI', entry['concept']),
          _line(s.ontType, entry['types']),
          _line(s.ontLanguage, word['originalLanguage']),
          _line(s.ontEvidence, [
            word['predicate'],
            word['role'],
            word['admission'],
          ]),
        ],
      );
    }
    final plan = entry['plan'] as Json?;
    final label = plan == null
        ? _edition(entry['preview']['edition'])
        : data!['names'][plan['receipt']];
    return ExpansionTile(
      title: Text(label),
      subtitle: Text(
        [
          _when(entry['time']),
          if (plan != null) ...[
            _caption(s, plan['action']),
            _caption(s, entry['outcome']),
          ],
        ].join(' · '),
      ),
      children: [
        _line(s.ontActor, _caption(s, entry['actor'])),
        _line(s.ontReason, plan?['reason']),
        _line(s.ontReceipt, plan?['receipt'] ?? entry['id']),
        _line(s.ontBefore, plan?['before']),
        _line(s.ontAfter, plan?['after']),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final semantic = widget.row != null;
    final options = semantic
        ? {'semantics': s.ontEvidence, 'match': s.ontProbe}
        : {'history': s.ontInstalls, 'events': s.ontEvents};
    final decision = data?['decision'];
    return AlertDialog(
      scrollable: true,
      title: Text(semantic ? s.ontSemantics : s.ontHistory),
      content: _body([
        if (semantic) ...[
          Text(_edition(widget.row!)),
          _gap,
          _notice(s.ontScope),
        ],
        Wrap(
          spacing: 8,
          children: [
            for (final option in options.entries)
              ChoiceChip(
                label: Text(option.value),
                selected: mode == option.key,
                onSelected: busy
                    ? null
                    : (_) {
                        if (option.key == 'match') {
                          setState(() {
                            mode = 'match';
                            error = null;
                            data = null;
                          });
                        } else {
                          load(option.key);
                        }
                      },
              ),
          ],
        ),
        _gap,
        if (mode == 'match') ...[
          DropdownButton<String>(
            value: category,
            items: [
              DropdownMenuItem(value: 'SCHEMA', child: Text(s.ontSchema)),
              DropdownMenuItem(value: 'PROPERTY', child: Text(s.ontProperty)),
            ],
            onChanged: busy
                ? null
                : (v) => setState(() {
                    category = v!;
                    data = null;
                  }),
          ),
          TextFormField(
            enabled: !busy,
            initialValue: query,
            maxLength: 128,
            decoration: InputDecoration(labelText: s.ontQuery),
            onChanged: (v) => setState(() {
              query = v;
              data = null;
            }),
          ),
          TextFormField(
            enabled: !busy,
            initialValue: description,
            maxLength: 256,
            decoration: InputDecoration(labelText: s.ontDescription),
            onChanged: (v) => setState(() {
              description = v;
              data = null;
            }),
          ),
          FilledButton(
            onPressed: busy || query.trim().isEmpty
                ? null
                : () => load('match'),
            child: Text(s.ontMatch),
          ),
          if (decision != null) ...[
            _gap,
            _notice(_caption(s, decision['outcome'])),
            Text(decision['reason']),
            for (final key in ['proposals', 'rejected'])
              for (final p in decision[key])
                _line(
                  "${key == 'rejected' ? s.ontRejected : s.ontEvidence} · ${p['label']} · ${p['score']}",
                  p['concept'],
                ),
          ],
        ] else if (data != null) ...[
          if (semantic)
            Text(
              "${s.ontConcepts} · ${data!['concepts']}   ${s.ontShared} · ${data!['sharedLabels']}",
            ),
          if (data!['items'].isEmpty)
            Text(semantic ? s.ontNoTerms : s.ontNoHistory),
          for (final entry in data!['items']) item(s, entry),
          _pager(
            s,
            offset,
            data!,
            mode == 'events' ? 4 : 16,
            (i) => load(mode, i),
          ),
        ],
        if (busy) const LinearProgressIndicator(),
        if (error != null) _notice(message(s, error!), alert: true),
      ]),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: Text(s.ontClose),
        ),
      ],
    );
  }
}
