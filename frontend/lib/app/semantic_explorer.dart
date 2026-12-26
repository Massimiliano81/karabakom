// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';
import 'registry_models.dart';
import 'provider_detail_models.dart';

typedef _Json = Map<String, dynamic>;
typedef _View = ({_Term term, String mode, int offset});

class _Term {
  final String iri;
  final List<_Json> annotations;
  final List<String> types;
  final DetailRow? mapping;
  const _Term(this.iri, this.annotations, this.types, {this.mapping});
  factory _Term.registry(
    String reference,
    String label,
    String? description,
    String kind, {
    DetailRow? mapping,
  }) => _Term(
    reference,
    [
      {'role': 'LABEL', 'language': '', 'value': label},
      if (description != null)
        {'role': 'DESCRIPTION', 'language': '', 'value': description},
    ],
    [kind],
    mapping: mapping,
  );
  bool get property => types.any((type) => type.endsWith('_PROPERTY'));
  bool get provider => types.contains('PROVIDER');
  bool get capability => types.contains('CAPABILITY');
  bool get isClass =>
      types.contains('OWL_CLASS') || types.contains('RDFS_CLASS');
  bool get classLinks => !property || isClass;
  Color get color => provider
      ? const Color(0xff7143b5)
      : capability
      ? const Color(0xff007568)
      : property
      ? const Color(0xff995300)
      : const Color(0xff195eb9);
  IconData get icon => provider
      ? Icons.dns_outlined
      : capability
      ? Icons.bolt
      : property
      ? Icons.sell_outlined
      : Icons.category_outlined;
  String category(AppLocalizations s) => provider
      ? s.exploreProvider
      : capability
      ? s.detailCapability
      : property
      ? s.ontProperty
      : isClass
      ? s.exploreClass
      : s.editorTerm;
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
    return _Term(iri, notes, List<String>.from(data['types'] as List));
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
  final transform = TransformationController();
  final canvasKey = GlobalKey();

  void _zoom(bool enlarge) {
    final box = canvasKey.currentContext?.findRenderObject() as RenderBox?;
    if (box == null) return;
    final center = box.size.center(Offset.zero);
    final scene = transform.toScene(center);
    final scale = (transform.value.getMaxScaleOnAxis() * (enlarge ? 1.25 : .8))
        .clamp(1.0, 2.5);
    transform.value = scale == 1
        ? Matrix4.identity()
        : (Matrix4.identity()
            ..translateByDouble(
              center.dx - scene.dx * scale,
              center.dy - scene.dy * scale,
              0,
              1,
            )
            ..scaleByDouble(scale, scale, 1, 1));
  }

  bool registry = false;
  String? type;
  final cursors = <String?>[null];
  String? revision, nextCursor;
  _Term? selectedProvider, selectedCapability;
  String submittedFilter = '';
  final capabilityQuery = TextEditingController();
  void _layout() {
    positions.clear();
    transform.value = Matrix4.identity();
  }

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
    if (!authorized || registry && !auth.canReadRegistry) {
      request++;
      setState(() {
        _clear();
        registry = false;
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
    _layout();
    cursors
      ..clear()
      ..add(null);
    selectedProvider = null;
    selectedCapability = null;
    nextCursor = null;
    revision = null;
    capabilityQuery.clear();
    submittedFilter = '';
    composition = null;
    more = false;
  }

  @override
  void dispose() {
    auth.removeListener(_sessionChanged);
    query.dispose();
    transform.dispose();
    capabilityQuery.dispose();
    super.dispose();
  }

  Future<_Json> _load(int id, String mode, String value, int offset) async {
    if (!mounted || id != request || !authorized) throw _Problem.denied;
    final r = await auth.conceptRequest(
      session,
      mode,
      value,
      offset: offset,
      type: mode == "LABEL" ? type : null,
    );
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
    if (busy) return;
    if (registry) {
      _clear();
      _providers();
      return;
    }
    if (text.isEmpty) return;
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

  void _remember(_Term term) {
    if (view == null || view!.term.iri == term.iri) return;
    if (history.length == 24) history.removeAt(0);
    history.add((page: view!, links: neighbors));
  }

  void _open(_Term term) {
    if (registry) {
      if (term.mapping != null) {
        setState(() {
          view = (term: term, mode: 'MAPPED_BY', offset: 0);
          neighbors = [selectedCapability!];
          _layout();
        });
      } else if (term.capability) {
        _mappings(term);
      } else {
        _capabilities(term);
      }
      return;
    }
    if (!term.classLinks) {
      setState(() {
        _remember(term);
        query.clear();
        results = null;
        neighbors = [];
        more = false;
        problem = null;
        view = (term: term, mode: 'SUBCLASSES', offset: 0);
        _layout();
      });
      return;
    }
    _show((term: term, mode: 'SUBCLASSES', offset: 0), remember: true);
  }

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
      if (remember) _remember(target.term);
      query.clear();
      results = null;
      view = target;
      _layout();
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
              leading: Icon(term.icon, color: term.color),
              title: Text(term.label(context)),
              subtitle: names.where((n) => n == term.label(context)).length > 1
                  ? Text(
                      [
                        term.iri,
                        if (term.mapping case final row?)
                          ...row.references
                              .where((e) => e.$1 == DetailField.selector)
                              .map((e) => e.$2),
                      ].join(" · "),
                    )
                  : Text(term.category(s)),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => _open(term),
            ),
      ],
    );
  }

  // Registry search uses opaque cursors and revision-bound reads. Never
  // join a provider to an ontology term by its display label.
  void _checkRegistry(int id, int status) {
    if (!mounted || id != request || !authorized || !auth.canReadRegistry) {
      throw _Problem.denied;
    }
    if (status != 200) {
      throw switch (status) {
        401 || 403 => _Problem.denied,
        409 || 404 => _Problem.changed,
        429 => _Problem.busy,
        413 => _Problem.limited,
        _ => _Problem.failed,
      };
    }
  }

  void _providers({String? cursor, bool previous = false}) => _run((id) async {
    final r = await auth.registryRequest(
      '/api/v1/registry/providers/search-light',
      ProviderSearchCriteria(
        query: query.text.trim(),
        pageSize: 8,
        cursor: cursor,
      ).toJson(),
    );
    _checkRegistry(id, r.statusCode);
    final data = ProviderPage.parseLight(utf8.decode(r.bodyBytes));
    if (data.items.length > 8 ||
        data.items.any(
          (p) => p.publicationState != PublicationVisibility.current,
        )) {
      throw const FormatException();
    }
    final items = [
      for (final p in data.items)
        _Term.registry(p.providerId, p.displayName, p.description, 'PROVIDER'),
    ];
    if (previous) {
      cursors.removeLast();
    } else if (cursor != null) {
      cursors.add(cursor);
    }
    nextCursor = data.nextCursor;
    revision = r.headers['etag'];
    if (revision == null || revision!.isEmpty) throw _Problem.changed;
    results = items;
  });

  void _capabilities(_Term provider, {String? cursor, bool previous = false}) =>
      _run((id) async {
        final key = provider.iri;
        final initial = cursor == null && !previous;
        final filter = initial ? capabilityQuery.text.trim() : submittedFilter;
        var current = provider;
        var tag = revision;
        if (initial) {
          final r = await auth.readProviderLight(key, ifMatch: tag);
          _checkRegistry(id, r.statusCode);
          final body = utf8.decode(r.bodyBytes);
          final summary = ProviderDetail.parseLight(body, key).provider;
          if (summary.publicationState != PublicationVisibility.current ||
              tag != null && tag != r.headers['etag']) {
            throw _Problem.changed;
          }
          tag = r.headers['etag'];
          current = _Term.registry(
            key,
            summary.displayName,
            summary.description,
            'PROVIDER',
          );
        }
        if (tag == null || tag.isEmpty) throw _Problem.changed;
        final r = await auth.registryRequest(
          '/api/v1/registry/providers/$key/capabilities-light/search',
          {
            'visibility': 'CURRENT',
            'language': 'en',
            'pageSize': 4,
            'cursor': ?cursor,
            if (filter.isNotEmpty) 'query': filter,
          },
          ifMatch: tag,
        );
        _checkRegistry(id, r.statusCode);
        if (r.headers['etag'] != tag) throw _Problem.changed;
        final data = ProviderSectionPage.parseLight(
          utf8.decode(r.bodyBytes),
          key,
          ProviderSection.capabilities,
        );
        if (data.items.length > 4) throw const FormatException();
        final items = [
          for (final row in data.items)
            _Term.registry(
              row.referenceFor(DetailField.offeringRevision)!,
              row.cells[2] ?? row.referenceFor(DetailField.capability)!,
              row.cells[3],
              'CAPABILITY',
            ),
        ];
        if (initial) {
          cursors
            ..clear()
            ..add(null);
        } else if (previous) {
          cursors.removeLast();
        } else {
          cursors.add(cursor);
        }
        nextCursor = data.nextCursor;
        revision = tag;
        submittedFilter = filter;
        capabilityQuery.text = filter;
        selectedProvider = current;
        view = (term: current, mode: 'OFFERS', offset: 0);
        results = null;
        neighbors = items;
        _layout();
      });

  // Mapping rows belong to an exact published offering, not the current
  // ontology closure. Keep their source selector and edition visible.
  void _mappings(_Term capability, {String? cursor, bool previous = false}) =>
      _run((id) async {
        final key = selectedProvider!.iri;
        final tag = revision;
        if (tag == null) throw _Problem.changed;
        final r = await auth.registryRequest(
          '/api/v1/registry/providers/$key/semantic-mapping-light/search',
          {
            'visibility': 'CURRENT',
            'language': 'en',
            'pageSize': 4,
            'cursor': ?cursor,
            'offeringRevisionIri': capability.iri,
          },
          ifMatch: tag,
        );
        _checkRegistry(id, r.statusCode);
        if (r.headers['etag'] != tag) throw _Problem.changed;
        final data = ProviderSectionPage.parseLight(
          utf8.decode(r.bodyBytes),
          key,
          ProviderSection.mapping,
        );
        if (data.items.length > 4) throw const FormatException();
        final items = <_Term>[];
        for (final row in data.items) {
          if (row.referenceFor(DetailField.offeringRevision) !=
              capability.iri) {
            throw _Problem.changed;
          }
          final iri = row.referenceFor(DetailField.target)!;
          items.add(
            _Term.registry(
              iri,
              row.cells[1] ?? iri,
              row.cells[2],
              'MAPPING',
              mapping: row,
            ),
          );
        }
        if (previous) {
          cursors.removeLast();
        } else if (cursor != null) {
          cursors.add(cursor);
        } else {
          cursors
            ..clear()
            ..add(null);
        }
        nextCursor = data.nextCursor;
        selectedCapability = capability;
        view = (term: capability, mode: 'MAPPINGS', offset: 0);
        neighbors = items;
        _layout();
      });
  Widget _registryPaging(_Term? provider) {
    void move(bool previous) {
      final cursor = previous ? cursors[cursors.length - 2] : nextCursor;
      if (provider == null) {
        _providers(cursor: cursor, previous: previous);
      } else if (provider.capability) {
        _mappings(provider, cursor: cursor, previous: previous);
      } else {
        _capabilities(provider, cursor: cursor, previous: previous);
      }
    }

    return Wrap(
      children: [
        if (cursors.length > 1)
          TextButton(
            onPressed: () => move(true),
            child: Text(s.explorePrevious),
          ),
        if (nextCursor != null && cursors.length < 1024)
          TextButton(onPressed: () => move(false), child: Text(s.exploreMore)),
        if (nextCursor != null && cursors.length >= 1024) Text(s.exploreEnd),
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
    final labels = [
      term.label(context),
      ...neighbors.nonNulls.map((n) => n.label(context)),
    ];
    final canMap =
        !neighbors.contains(null) &&
        labels.toSet().length == labels.length &&
        MediaQuery.textScalerOf(context).scale(14) <= 20;
    final asList = list && neighbors.isNotEmpty || !canMap;
    final definition = term.definition(context);
    final relation =
        modes[current.mode] ??
        (term.provider ? s.exploreOffers : s.detailSemanticMapping);
    final detail = Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              s.exploreDetails,
              style: Theme.of(context).textTheme.labelLarge,
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Icon(term.icon, color: term.color),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    term.category(s),
                    style: TextStyle(color: term.color),
                  ),
                ),
              ],
            ),
            Text(
              term.label(context),
              style: Theme.of(context).textTheme.titleLarge,
            ),
            if (definition.isNotEmpty) Text(definition),
            if (term.capability)
              Text('${s.exploreBy} · ${selectedProvider!.label(context)}'),
            if (term.mapping case final row?)
              Text([row.cells[3], row.cells[0]].nonNulls.join(' · ')),
            for (final alias in term.annotations.where(
              (a) => a['role'] == 'ALTERNATIVE_LABEL',
            ))
              Text(alias['value'] as String),
            ExpansionTile(
              key: ValueKey(term.iri),
              tilePadding: EdgeInsets.zero,
              title: Text(s.exploreTechnical),
              children: [
                SelectableText(term.types.join(' · ')),
                SelectableText(term.iri),
                if (term.mapping case final row?)
                  for (final pair in row.references)
                    SelectableText('${pair.$1.name} · ${pair.$2}'),
              ],
            ),
          ],
        ),
      ),
    );
    final graph = Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (asList) ...[
          if (neighbors.contains(null)) Text(s.explorePartial),
          _choices(neighbors),
        ] else ...[
          _map(term, neighbors.cast<_Term>(), relation),
          if (neighbors.isNotEmpty)
            Text(s.exploreDrag, style: Theme.of(context).textTheme.bodySmall),
        ],
        if (neighbors.isEmpty)
          Text(
            registry
                ? term.capability
                      ? s.noProviderMappings
                      : s.noProviderCapabilities
                : term.classLinks
                ? s.exploreNone
                : s.exploreOnlyClass,
          ),
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (term.provider || term.capability)
              _registryPaging(term)
            else if (!registry)
              _paging(
                current.offset,
                4,
                (offset) =>
                    _show((term: term, mode: current.mode, offset: offset)),
              ),
            if (!asList && neighbors.isNotEmpty)
              TextButton.icon(
                onPressed: () => setState(_layout),
                icon: const Icon(Icons.restart_alt),
                label: Text(s.exploreReset),
              ),
          ],
        ),
      ],
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const Divider(),
        Wrap(
          spacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (history.isNotEmpty || registry)
              TextButton.icon(
                onPressed: () {
                  if (!registry) {
                    _show(history.last.page, back: true);
                  } else if (term.mapping != null) {
                    _mappings(selectedCapability!);
                  } else if (term.capability) {
                    _capabilities(selectedProvider!);
                  } else {
                    _search();
                  }
                },
                icon: const Icon(Icons.arrow_back),
                label: Text(s.editorBack),
              ),
            if (!registry && term.classLinks)
              for (final entry in modes.entries)
                ChoiceChip(
                  showCheckmark: false,
                  label: Text(entry.value),
                  selected: current.mode == entry.key,
                  onSelected: (on) {
                    if (on) _show((term: term, mode: entry.key, offset: 0));
                  },
                )
            else if (registry)
              Text(
                term.provider
                    ? '$relation · ${s.detailAllPublications}'
                    : relation,
              ),
            if (canMap && neighbors.isNotEmpty)
              TextButton.icon(
                onPressed: () => setState(() => list = !list),
                icon: Icon(list ? Icons.account_tree_outlined : Icons.list),
                label: Text(list ? s.exploreMap : s.exploreList),
              ),
            if (!asList && neighbors.isNotEmpty)
              for (final zoom in [false, true])
                IconButton(
                  tooltip: zoom ? s.exploreZoomIn : s.exploreZoomOut,
                  icon: Icon(zoom ? Icons.zoom_in : Icons.zoom_out),
                  onPressed: () => _zoom(zoom),
                ),
          ],
        ),
        if (term.provider)
          TextField(
            controller: capabilityQuery,
            maxLength: 128,
            textInputAction: TextInputAction.search,
            onSubmitted: (_) => _capabilities(term),
            decoration: InputDecoration(
              labelText: s.searchCapabilities,
              counterText: '',
              suffixIcon: IconButton(
                onPressed: () => _capabilities(term),
                icon: const Icon(Icons.search),
              ),
            ),
          ),
        const SizedBox(height: 10),
        LayoutBuilder(
          builder: (context, box) => box.maxWidth >= 900
              ? Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(child: graph),
                    const SizedBox(width: 16),
                    SizedBox(width: 280, child: detail),
                  ],
                )
              : Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [graph, detail],
                ),
        ),
      ],
    );
  }

  Widget _edgeLabel(
    Offset root,
    Offset other,
    String relation,
    double card,
    bool compact,
  ) {
    final center = Offset.lerp(root, other, .5)!;
    final gap = compact ? card * .92 : (root.dx - other.dx).abs() - card - 8;
    if (gap < 82) return const SizedBox.shrink();
    return Positioned(
      left: center.dx - gap / 2,
      top: center.dy - 12,
      width: gap,
      height: 24,
      child: IgnorePointer(
        child: Center(
          child: DecoratedBox(
            decoration: BoxDecoration(
              color: const Color(0xffebf2fa),
              borderRadius: BorderRadius.circular(6),
            ),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 2),
              child: Text(
                relation,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: const TextStyle(fontSize: 11, color: Color(0xff334f69)),
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _map(_Term root, List<_Term> links, String relation) => LayoutBuilder(
    builder: (context, box) {
      final width = box.maxWidth;
      final compact = width < 530;
      final height = links.isEmpty
          ? 154.0
          : compact
          ? 340.0
          : 380.0;
      final card = math.min(182.0, width * (compact ? 0.46 : .29));
      const nodeHeight = 78.0;
      final terms = [root, ...links];
      final points = <Offset>[];
      for (int i = 0; i < terms.length; i++) {
        final single = links.length == 1;
        final side = i.isOdd ? -1 : 1;
        final row = i <= 2 ? -1 : 1;
        final relative =
            positions[i] ??
            (i == 0
                ? const Offset(.5, .5)
                : compact
                ? Offset(single ? 0.5 : .5 + side * .25, .5 + row * .34)
                : Offset(
                    .5 + side * .34,
                    links.length <= 2 ? 0.5 : .5 + row * .29,
                  ));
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
        child: ClipRRect(
          borderRadius: BorderRadius.circular(14),
          child: InteractiveViewer(
            key: canvasKey,
            transformationController: transform,
            maxScale: 2.5,
            child: ColoredBox(
              color: const Color(0xfff6f9fd),
              child: Stack(
                children: [
                  Positioned.fill(
                    child: CustomPaint(painter: _Connections(points)),
                  ),
                  if (positions.isEmpty)
                    for (final point in points.skip(1))
                      _edgeLabel(points.first, point, relation, card, compact),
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
                            () => positions[i] = Offset(
                              p.dx / width,
                              p.dy / height,
                            ),
                          );
                        },
                        child: Tooltip(
                          message: terms[i].label(context),
                          child: Material(
                            elevation: 2,
                            shadowColor: const Color(0x33152a44),
                            color: i == 0 ? terms[i].color : Colors.white,
                            shape: RoundedRectangleBorder(
                              side: BorderSide(
                                color: i == 0
                                    ? terms[i].color
                                    : const Color(0xffcbd9e7),
                              ),
                              borderRadius: BorderRadius.circular(12),
                            ),
                            child: InkWell(
                              onTap: i == 0 ? null : () => _open(terms[i]),
                              child: Padding(
                                padding: const EdgeInsets.all(6),
                                child: Column(
                                  mainAxisAlignment: MainAxisAlignment.center,
                                  children: [
                                    Row(
                                      mainAxisAlignment:
                                          MainAxisAlignment.center,
                                      children: [
                                        Icon(
                                          terms[i].icon,
                                          size: 16,
                                          color: i == 0
                                              ? Colors.white
                                              : terms[i].color,
                                        ),
                                        const SizedBox(width: 4),
                                        Flexible(
                                          child: Text(
                                            terms[i].category(s),
                                            maxLines: 1,
                                            overflow: TextOverflow.ellipsis,
                                            style: TextStyle(
                                              fontSize: 11,
                                              color: i == 0
                                                  ? Colors.white
                                                  : terms[i].color,
                                            ),
                                          ),
                                        ),
                                      ],
                                    ),
                                    Flexible(
                                      child: Text(
                                        terms[i].label(context),
                                        maxLines: 2,
                                        overflow: TextOverflow.ellipsis,
                                        textAlign: TextAlign.center,
                                        style: TextStyle(
                                          fontSize: 13,
                                          height: 1.15,
                                          color: i == 0
                                              ? Colors.white
                                              : const Color(0xff12324b),
                                          fontWeight: FontWeight.w600,
                                        ),
                                      ),
                                    ),
                                  ],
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
          ),
        ),
      );
    },
  );
  @override
  Widget build(BuildContext context) {
    if (!authorized || registry && !auth.canReadRegistry) {
      return const SizedBox.shrink();
    }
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
        Text(registry ? s.exploreRegistryIntro : s.exploreIntro),
        Wrap(
          spacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (auth.canReadRegistry)
              for (final provider in [false, true])
                ChoiceChip(
                  label: Text(provider ? s.providers : s.exploreOntology),
                  selected: registry == provider,
                  onSelected: (selected) {
                    if (!selected) return;
                    request++;
                    setState(() {
                      busy = false;
                      problem = null;
                      _clear();
                      registry = provider;
                      query.clear();
                    });
                  },
                ),
            if (!registry)
              SizedBox(
                width: 240,
                child: DropdownButton<String>(
                  isExpanded: true,
                  value: type ?? '',
                  onChanged: (v) {
                    request++;
                    setState(() {
                      busy = false;
                      problem = null;
                      _clear();
                      type = v == '' ? null : v;
                    });
                  },
                  items: [
                    DropdownMenuItem(value: '', child: Text(s.ontAllTypes)),
                    for (final k in [
                      'OWL_CLASS',
                      'RDFS_CLASS',
                      'RDF_PROPERTY',
                      'OBJECT_PROPERTY',
                      'DATATYPE_PROPERTY',
                      'ANNOTATION_PROPERTY',
                      'SKOS_CONCEPT',
                      'NAMED_INDIVIDUAL',
                      'CLASS_MEMBER',
                      'DATATYPE',
                      'CONCEPT_SCHEME',
                      'ONTOLOGY',
                      'OTHER',
                    ])
                      DropdownMenuItem(
                        value: k,
                        child: Text(k, overflow: TextOverflow.ellipsis),
                      ),
                  ],
                ),
              ),
          ],
        ),
        const SizedBox(height: 16),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: query,
                maxLength: registry ? 128 : 160,
                textInputAction: TextInputAction.search,
                decoration: InputDecoration(
                  labelText: registry ? s.searchProviders : s.exploreHint,
                  counterText: '',
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                onChanged: (_) {
                  request++;
                  setState(() {
                    busy = false;
                    _clear();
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
          if (registry)
            _registryPaging(null)
          else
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
    final dot = Paint()..color = const Color(0xffd8e2ed);
    for (double x = 9; x < size.width; x += 18) {
      for (double y = 9; y < size.height; y += 18) {
        canvas.drawCircle(Offset(x, y), .9, dot);
      }
    }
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
