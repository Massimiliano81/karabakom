// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';

typedef _Json = Map<String, dynamic>;
typedef _View = ({_Term term, String mode, int offset});

class _Term {
  final String iri;
  final List<_Json> annotations;
  const _Term(this.iri, this.annotations);
  factory _Term.read(_Json data) {
    final iri = data['iri'] as String;
    if (iri.isEmpty || iri.length > 1024) throw const FormatException();
    final notes = (data['annotations'] as List).cast<_Json>();
    for (final a in notes) {
      if (a['role'] is! String ||
          a['value'] is! String ||
          a['language'] is! String) {
        throw const FormatException();
      }
    }
    return _Term(iri, notes);
  }
  String _text(BuildContext context, List<String> roles) {
    final locale = Localizations.localeOf(context).languageCode;
    for (final role in roles) {
      final values = annotations.where((a) => a['role'] == role);
      for (final lang in [locale, 'en', '', null]) {
        for (final a in values) {
          if (lang == null ||
              (a['language'] as String).toLowerCase().split('-').first ==
                  lang) {
            final value = (a['value'] as String).trim();
            if (value.isNotEmpty) return value;
          }
        }
      }
    }
    return '';
  }

  String label(BuildContext context) {
    final name = _text(context, ['LABEL', 'ALTERNATIVE_LABEL']);
    if (name.isNotEmpty) return name;
    final tail = iri.split(RegExp('[/#:]')).last;
    return tail.isEmpty ? iri : tail;
  }

  String definition(BuildContext context) =>
      _text(context, ['DEFINITION', 'DESCRIPTION', 'COMMENT']);
}

class SemanticExplorer extends StatefulWidget {
  const SemanticExplorer({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<SemanticExplorer> createState() => _SemanticExplorerState();
}

enum _Problem { changed, denied, limited, busy, failed }

class _SemanticExplorerState extends State<SemanticExplorer> {
  final query = TextEditingController();
  final history = <({_View page, List<_Term?> links})>[];
  final positions = <int, Offset>{};
  late final int session;
  int request = 0, searchOffset = 0;
  String? composition;
  List<_Term>? results;
  _View? view;
  List<_Term?> neighbors = [];
  bool more = false, busy = false, list = false;
  _Problem? problem;
  AuthenticationService get auth => widget.authentication;
  AppLocalizations get s => AppLocalizations.of(context)!;
  bool get authorized =>
      session == auth.sessionGeneration && auth.canExploreConcepts;

  @override
  void initState() {
    super.initState();
    session = auth.sessionGeneration;
    auth.addListener(_sessionChanged);
  }

  void _sessionChanged() {
    if (!authorized) {
      request++;
      setState(() {
        _clear();
        query.clear();
        busy = false;
      });
    }
  }

  void _clear() {
    results = null;
    view = null;
    history.clear();
    neighbors = [];
    positions.clear();
    composition = null;
    more = false;
  }

  @override
  void dispose() {
    auth.removeListener(_sessionChanged);
    query.dispose();
    super.dispose();
  }

  Future<_Json> _load(int id, String mode, String value, int offset) async {
    if (!mounted || id != request || !authorized) throw _Problem.denied;
    final r = await auth.conceptRequest(session, mode, value, offset: offset);
    if (!mounted || id != request || !authorized) throw _Problem.denied;
    if (r.statusCode != 200) {
      throw switch (r.statusCode) {
        401 || 403 => _Problem.denied,
        413 => _Problem.limited,
        429 => _Problem.busy,
        _ => _Problem.failed,
      };
    }
    final data = jsonDecode(utf8.decode(r.bodyBytes)) as _Json;
    final version = data['composition'] as String;
    if (version.isEmpty ||
        data['hasMore'] is! bool ||
        data['concepts'] is! List ||
        data['related'] is! List) {
      throw const FormatException();
    }
    if (composition != null && version != composition) throw _Problem.changed;
    composition = version;
    return data;
  }

  Future<void> _run(Future<void> Function(int) operation) async {
    final id = ++request;
    setState(() {
      busy = true;
      problem = null;
    });
    try {
      await operation(id);
    } catch (e) {
      if (!mounted || id != request) return;
      problem = e is _Problem
          ? e
          : e is AuthenticationException
          ? _Problem.denied
          : _Problem.failed;
      if (problem == _Problem.changed || problem == _Problem.denied) _clear();
    } finally {
      if (mounted && id == request) setState(() => busy = false);
    }
  }

  void _search([int offset = 0]) {
    final text = query.text.trim();
    if (text.isEmpty || busy) return;
    if (offset == 0) _clear();
    _run((id) async {
      final data = await _load(id, 'LABEL', text, offset);
      final items = data['concepts'] as List;
      if (items.length > 8) throw const FormatException();
      results = items.cast<_Json>().map(_Term.read).toList();
      more = data['hasMore'];
      searchOffset = offset;
    });
  }

  void _open(_Term term) =>
      _show((term: term, mode: 'SUBCLASSES', offset: 0), remember: true);
  void _show(_View target, {bool remember = false, bool back = false}) {
    _run((id) async {
      final data = await _load(id, target.mode, target.term.iri, target.offset);
      final ids = (data['related'] as List).cast<String>();
      if (ids.length > 4 || ids.toSet().length != ids.length) {
        throw const FormatException();
      }
      // Always re-read the links first. Only reuse annotations already visible
      // in this screen's trail for the same session and installed composition.
      final known = <String, _Term>{
        for (final v in history) v.page.term.iri: v.page.term,
        if (view != null) view!.term.iri: view!.term,
        for (final t in neighbors.nonNulls) t.iri: t,
        if (back)
          for (final t in history.last.links.nonNulls) t.iri: t,
      };
      final resolved = <_Term?>[];
      for (final iri in ids) {
        if (known.containsKey(iri)) {
          resolved.add(known[iri]);
          continue;
        }
        final detail = await _load(id, 'EXACT', iri, 0);
        final rows = detail['concepts'] as List;
        if (rows.isEmpty) {
          resolved.add(null);
          continue;
        }
        final term = _Term.read(rows.single);
        if (term.iri != iri) throw _Problem.changed;
        resolved.add(term);
      }
      if (!mounted || id != request || !authorized) return;
      if (back) history.removeLast();
      if (remember && view != null && view!.term.iri != target.term.iri) {
        if (history.length == 24) history.removeAt(0);
        history.add((page: view!, links: neighbors));
      }
      query.clear();
      results = null;
      view = target;
      positions.clear();
      neighbors = resolved;
      more = data['hasMore'];
    });
  }

  Widget _paging(int offset, int size, ValueChanged<int> move) => Wrap(
    spacing: 8,
    children: [
      if (offset > 0)
        TextButton(
          onPressed: () => move(offset - size),
          child: Text(s.explorePrevious),
        ),
      if (more && offset + size <= 4096)
        OutlinedButton(
          onPressed: () => move(offset + size),
          child: Text(s.exploreMore),
        ),
      if (more && offset + size > 4096) Text(s.exploreEnd),
    ],
  );

  Widget _choices(List<_Term?> items) {
    final names = items.map((v) => v?.label(context)).toList();
    return Column(
      children: [
        for (final term in items)
          if (term == null)
            ListTile(enabled: false, title: Text(s.exploreMissing))
          else
            ListTile(
              title: Text(term.label(context)),
              subtitle: names.where((n) => n == term.label(context)).length > 1
                  ? Text(term.iri)
                  : null,
              trailing: const Icon(Icons.chevron_right),
              onTap: () => _open(term),
            ),
      ],
    );
  }

  Widget _workspace(_View current) {
    final modes = {
      'SUBCLASSES': s.exploreSub,
      'SUPERCLASSES': s.exploreSuper,
      'EQUIVALENT_CLASSES': s.exploreEq,
    };
    final term = current.term;
    final definition = term.definition(context);
    void move(int offset) =>
        _show((term: term, mode: current.mode, offset: offset));
    final labels = neighbors.nonNulls.map((n) => n.label(context)).toList();
    final canMap =
        neighbors.isNotEmpty &&
        !neighbors.contains(null) &&
        labels.toSet().length == labels.length &&
        MediaQuery.textScalerOf(context).scale(14) <= 20;
    final asList = list || !canMap;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const Divider(),
        if (history.isNotEmpty)
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton.icon(
              onPressed: () => _show(history.last.page, back: true),
              icon: const Icon(Icons.arrow_back),
              label: Text(s.editorBack),
            ),
          ),
        Text(
          term.label(context),
          style: Theme.of(context).textTheme.titleLarge,
        ),
        if (definition.isNotEmpty) Text(definition),
        const SizedBox(height: 12),
        Wrap(
          spacing: 8,
          runSpacing: 4,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            for (final entry in modes.entries)
              ChoiceChip(
                showCheckmark: false,
                label: Text(entry.value),
                selected: current.mode == entry.key,
                onSelected: (on) {
                  if (on) _show((term: term, mode: entry.key, offset: 0));
                },
              ),
            if (canMap)
              TextButton.icon(
                onPressed: () => setState(() => list = !list),
                icon: Icon(list ? Icons.account_tree_outlined : Icons.list),
                label: Text(list ? s.exploreMap : s.exploreList),
              ),
          ],
        ),
        const SizedBox(height: 12),
        if (neighbors.isEmpty)
          Text(s.exploreNone)
        else if (asList) ...[
          if (neighbors.contains(null)) Text(s.explorePartial),
          _choices(neighbors),
        ] else ...[
          _map(term, neighbors.cast<_Term>()),
          const SizedBox(height: 8),
          Text(s.exploreDrag, style: Theme.of(context).textTheme.bodySmall),
        ],
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            _paging(current.offset, 4, move),
            if (!asList && neighbors.isNotEmpty)
              TextButton.icon(
                onPressed: () => setState(positions.clear),
                icon: const Icon(Icons.restart_alt),
                label: Text(s.exploreReset),
              ),
          ],
        ),
      ],
    );
  }

  Widget _map(_Term root, List<_Term> links) => LayoutBuilder(
    builder: (context, box) {
      final width = box.maxWidth;
      final card = math.min(210.0, width * .44);
      const height = 360.0;
      const nodeHeight = 70.0;
      final terms = [root, ...links];
      final points = <Offset>[];
      for (int i = 0; i < terms.length; i++) {
        final relative =
            positions[i] ??
            (i == 0
                ? const Offset(.25, .5)
                : Offset(.75, (i - .5) / links.length));
        points.add(
          Offset(
            (relative.dx * width).clamp(card / 2, width - card / 2).toDouble(),
            (relative.dy * height)
                .clamp(nodeHeight / 2, height - nodeHeight / 2)
                .toDouble(),
          ),
        );
      }
      return SizedBox(
        height: height,
        child: ColoredBox(
          color: const Color(0xfff4f8fa),
          child: Stack(
            children: [
              Positioned.fill(
                child: CustomPaint(painter: _Connections(points)),
              ),
              for (int i = 0; i < terms.length; i++)
                Positioned(
                  left: points[i].dx - card / 2,
                  top: points[i].dy - nodeHeight / 2,
                  width: card,
                  height: nodeHeight,
                  child: GestureDetector(
                    onPanUpdate: (event) {
                      final p = points[i] + event.delta;
                      setState(
                        () =>
                            positions[i] = Offset(p.dx / width, p.dy / height),
                      );
                    },
                    child: Tooltip(
                      message: terms[i].label(context),
                      child: Material(
                        color: i == 0 ? const Color(0xff065f70) : Colors.white,
                        shape: RoundedRectangleBorder(
                          side: const BorderSide(color: Color(0xff8db4bb)),
                          borderRadius: BorderRadius.circular(9),
                        ),
                        child: InkWell(
                          onTap: i == 0 ? null : () => _open(terms[i]),
                          child: Center(
                            child: Padding(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 6,
                              ),
                              child: Text(
                                terms[i].label(context),
                                maxLines: 3,
                                overflow: TextOverflow.ellipsis,
                                textAlign: TextAlign.center,
                                style: TextStyle(
                                  color: i == 0
                                      ? Colors.white
                                      : const Color(0xff006477),
                                  fontWeight: FontWeight.w600,
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ),
      );
    },
  );

  @override
  Widget build(BuildContext context) {
    if (!authorized) return const SizedBox.shrink();
    return ListView(
      padding: const EdgeInsets.all(StudioLayout.margin),
      children: [
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            Text(
              s.semanticExplorer,
              style: Theme.of(context).textTheme.titleLarge,
            ),
            Text(s.editorReadOnly),
          ],
        ),
        Text(s.exploreIntro),
        const SizedBox(height: 16),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: query,
                maxLength: 160,
                textInputAction: TextInputAction.search,
                decoration: InputDecoration(
                  labelText: s.exploreHint,
                  counterText: '',
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                onChanged: (_) {
                  request++;
                  setState(() {
                    busy = false;
                    results = null;
                    problem = null;
                  });
                },
                onSubmitted: (_) => _search(),
              ),
            ),
            const SizedBox(width: 8),
            FilledButton(
              onPressed: busy ? null : () => _search(),
              child: Text(s.exploreSearch),
            ),
          ],
        ),
        const SizedBox(height: 12),
        if (problem != null)
          Text(switch (problem!) {
            _Problem.changed => s.exploreChanged,
            _Problem.denied => s.editorDenied,
            _Problem.limited => s.exploreLimit,
            _Problem.busy => s.exploreWait,
            _Problem.failed => s.editorFailed,
          }, style: TextStyle(color: Theme.of(context).colorScheme.error)),
        if (busy)
          const LinearProgressIndicator()
        else if (results != null) ...[
          if (results!.isEmpty) Text(s.editorEmpty) else _choices(results!),
          _paging(searchOffset, 8, _search),
        ] else if (view != null)
          _workspace(view!),
      ],
    );
  }
}

class _Connections extends CustomPainter {
  final List<Offset> points;
  const _Connections(this.points);
  @override
  void paint(Canvas canvas, Size size) {
    final pen = Paint()
      ..color = const Color(0xff63939b)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.6;
    final a = points.first;
    for (final b in points.skip(1)) {
      final mid = (a.dx + b.dx) / 2;
      canvas.drawPath(
        Path()
          ..moveTo(a.dx, a.dy)
          ..cubicTo(mid, a.dy, mid, b.dy, b.dx, b.dy),
        pen,
      );
    }
  }

  @override
  bool shouldRepaint(_Connections oldDelegate) => oldDelegate.points != points;
}
