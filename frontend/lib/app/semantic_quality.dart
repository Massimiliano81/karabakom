// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart' show setEquals;
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';

typedef _Data = Map<String, dynamic>;

class SemanticQuality extends StatefulWidget {
  const SemanticQuality({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<SemanticQuality> createState() => _SemanticQualityState();
}

class _SemanticQualityState extends State<SemanticQuality> {
  final query = TextEditingController();
  late final int session;
  late Set<String> permissions;
  Timer? timer;
  _Data? data, selected;
  int serial = 0, offset = 0;
  bool loading = false;
  String filter = 'all';
  Object? failure;
  AuthenticationService get auth => widget.authentication;
  AppLocalizations get s => AppLocalizations.of(context)!;
  bool get authorized =>
      session == auth.sessionGeneration && auth.canReadRegistry;
  bool get groups => filter == 'groups';
  bool get steward => data?['steward'] == true;

  @override
  void initState() {
    super.initState();
    session = auth.sessionGeneration;
    permissions = {...auth.effectivePermissions};
    auth.addListener(_sessionChanged);
    _load();
  }

  void _sessionChanged() {
    if (!authorized || !setEquals(permissions, auth.effectivePermissions)) {
      permissions = {...auth.effectivePermissions};
      serial++;
      timer?.cancel();
      setState(() {
        data = null;
        selected = null;
        query.clear();
        filter = 'all';
      });
      if (authorized) _load(fresh: true);
    }
  }

  @override
  void dispose() {
    timer?.cancel();
    auth.removeListener(_sessionChanged);
    query.dispose();
    super.dispose();
  }

  Future<_Data> _request(Map<String, String> fields) async {
    final response = await auth.qualityRequest(fields);
    if (response.statusCode != 200) throw response.statusCode;
    return jsonDecode(utf8.decode(response.bodyBytes)) as _Data;
  }

  Future<void> _load({
    String? scope,
    int start = 0,
    _Data? detail,
    bool fresh = false,
  }) async {
    timer?.cancel();
    if (!authorized) return;
    final id = ++serial;
    final current = scope ?? data?['scope'];
    setState(() {
      loading = true;
      failure = null;
      selected = null;
    });
    try {
      final page = await _request({
        'scope': ?current,
        'filter': filter,
        if (query.text.trim().isNotEmpty) 'query': query.text.trim(),
        if (start != 0) 'offset': '$start',
        if (!fresh && scope == null && data?['generation'] != null)
          'generation': data!['generation'],
        if (detail != null) 'detail': detail['id'],
      });
      if (!mounted || id != serial || !authorized) return;
      if (page['scopes'] is! List ||
          page['steward'] is! bool ||
          (page.containsKey('generation') &&
              (page['rows'] is! List ||
                  page['total'] is! int ||
                  page['found'] is! int)) ||
          (detail != null && page['detail'] is! List) ||
          groups && page['steward'] != true) {
        throw const FormatException();
      }
      data = page;
      offset = start;
      selected = detail;
    } catch (e) {
      if (!mounted || id != serial) return;
      failure = e;
      data = null;
      selected = null;
    } finally {
      if (mounted && id == serial) setState(() => loading = false);
    }
  }

  void _choose(String choice, {String? scope, bool fresh = false}) {
    query.clear();
    filter = choice;
    _load(scope: scope, fresh: fresh);
  }

  Future<void> _designate(_Data collection) async {
    final enable = collection['enabled'] != true;
    final pin = data!['designation'] as String;
    final agreed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(collection['name']),
        scrollable: true,
        content: Text(enable ? s.qualityEnableNote : s.qualityDisableNote),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: Text(s.editorCancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(enable ? s.qualityEnable : s.qualityDisable),
          ),
        ],
      ),
    );
    if (!mounted ||
        !authorized ||
        agreed != true ||
        loading ||
        !steward ||
        pin != data?['designation']) {
      return;
    }
    final id = ++serial;
    setState(() => loading = true);
    try {
      final response = await _request({
        'action': enable ? 'enable' : 'disable',
        'scope': collection['id'],
        'generation': pin,
      });
      if (!mounted || id != serial || !authorized) return;
      if (response['saved'] != true) throw const FormatException();
      _choose('all', scope: collection['id']);
    } catch (e) {
      if (mounted && id == serial) {
        setState(() {
          loading = false;
          data = null;
          failure = e == 403 || e == 409 ? e : 'uncertain';
        });
      }
    }
  }

  Map<String, String> get states => {
    'ok': s.qualityOk,
    'pause': s.qualityPause,
    'wait': s.qualityWait,
    'fix': s.qualityFix,
    'missing': s.qualityMissing,
    'unknown': s.qualityUnknown,
  };
  Map<String, String> get titles => {
    'published': s.qualityPublished,
    'ok': s.qualityOperational,
    'reuse': s.qualityReused,
    'todo': s.qualityAttention,
  };
  Widget _badge(String state) {
    final (background, foreground) = switch (state) {
      'ok' => (0xffe0f4ec, 0xff106049),
      'pause' || 'fix' => (0xfffff1d7, 0xff815118),
      'wait' => (0xffe9effb, 0xff375889),
      _ => (0xffedf1f4, 0xff405866),
    };
    return DecoratedBox(
      decoration: BoxDecoration(
        color: Color(background),
        borderRadius: BorderRadius.circular(6),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
        child: Text(
          states[state] ?? s.qualityUnknown,
          style: TextStyle(
            color: Color(foreground),
            fontWeight: FontWeight.w600,
          ),
        ),
      ),
    );
  }

  Widget _metrics(double width) {
    final captions = {
      'published': s.qualityOne,
      'ok': s.qualityNow,
      'reuse': s.qualityMultiple,
      'todo': s.qualityUnavailable,
    };
    final columns = width >= 790
        ? 4
        : width >= 260
        ? 2
        : 1;
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: [
        for (final key in titles.keys)
          SizedBox(
            width: (width - 8 * (columns - 1)) / columns,
            child: Material(
              color: filter == key ? const Color(0xffeffafb) : Colors.white,
              shape: RoundedRectangleBorder(
                side: BorderSide(
                  color: filter == key
                      ? const Color(0xff007284)
                      : const Color(0xffd5e0e5),
                ),
                borderRadius: BorderRadius.circular(8),
              ),
              child: InkWell(
                onTap: data![key] == null ? null : () => _choose(key),
                child: Padding(
                  padding: const EdgeInsets.all(12),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        titles[key]!,
                        style: const TextStyle(fontWeight: FontWeight.w600),
                      ),
                      Text(
                        data![key] == null
                            ? '—'
                            : [data![key], data!['total']].join(' / '),
                        style: Theme.of(context).textTheme.headlineSmall,
                      ),
                      if (data![key] != null)
                        LinearProgressIndicator(
                          value: data![key] / data!['total'],
                          minHeight: 5,
                          color: const Color(0xff007484),
                          backgroundColor: const Color(0xffe1ecef),
                        ),
                      const SizedBox(height: 6),
                      Text(
                        captions[key]!,
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
      ],
    );
  }

  Widget _detail(_Data row) {
    final advice = {
      'ok': s.qualityActive,
      'pause': s.qualityCheck,
      'wait': s.qualityConfirm,
      'fix': s.qualityCorrect,
      'missing': s.qualityOwner,
      'unknown': s.qualityNoData,
    };
    final items = (data!['detail'] as List).cast<_Data>();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        TextButton.icon(
          onPressed: () => setState(() {
            selected = null;
            data!.remove('detail');
          }),
          icon: const Icon(Icons.arrow_back),
          label: Text(s.editorBack),
        ),
        Text(row['name'], style: Theme.of(context).textTheme.titleLarge),
        if (!groups) _badge(row['state']),
        const SizedBox(height: 12),
        Text(
          groups ? s.qualitySimilar : advice[row['state']] ?? s.qualityNoData,
        ),
        const SizedBox(height: 12),
        if (!groups && items.isNotEmpty)
          Text(
            s.qualityServices,
            style: Theme.of(context).textTheme.titleMedium,
          ),
        for (final item in items)
          Card.outlined(
            child: ListTile(
              title: Text(item['provider']),
              subtitle: Text(
                groups
                    ? [item['operation'], item['description']]
                          .whereType<String>()
                          .where((text) => text.isNotEmpty)
                          .join('\n')
                    : data!['observed'] != true
                    ? s.qualityUnknown
                    : item['live'] == true
                    ? s.qualityOn
                    : s.qualityOff,
              ),
            ),
          ),
        if (groups) Text(s.qualityPrivate),
      ],
    );
  }

  Widget _table(bool narrow) {
    final rows = (data!['rows'] as List).cast<_Data>();
    final found = data!['found'] as int;
    Widget line([_Data? row]) {
      final name = Text(
        row?['name'] ?? (groups ? s.qualityGroups : s.qualityExpected),
        style: const TextStyle(fontWeight: FontWeight.w600),
      );
      final serviceCount = row == null
          ? s.qualityServices
          : row['services'].toString();
      final live = row == null
          ? s.qualityAvailable
          : data!['observed'] == true
          ? row['live'].toString()
          : '—';
      final count = row == null
          ? s.qualityProposals
          : row['proposals'].toString();
      void open() => _load(start: offset, detail: row);
      final button = TextButton(
        onPressed: open,
        child: Text(groups ? s.qualityCompare : s.editorOpen),
      );
      if (narrow && row != null) {
        return Card.outlined(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                name,
                if (groups)
                  Text([s.qualityProposals, count].join(' · '))
                else ...[
                  _badge(row['state']),
                  Text([s.qualityServices, serviceCount].join(' · ')),
                  Text([s.qualityAvailable, live].join(' · ')),
                ],
                button,
              ],
            ),
          ),
        );
      }
      return Padding(
        padding: const EdgeInsets.symmetric(vertical: 6),
        child: Row(
          children: [
            Expanded(flex: 4, child: name),
            if (groups)
              Expanded(flex: 3, child: Text(count))
            else ...[
              Expanded(
                flex: 3,
                child: Align(
                  alignment: Alignment.centerLeft,
                  child: row == null
                      ? Text(s.qualityState)
                      : _badge(row['state']),
                ),
              ),
              Expanded(flex: 2, child: Text(serviceCount)),
              Expanded(flex: 2, child: Text(live)),
            ],
            SizedBox(width: 112, child: row == null ? null : button),
          ],
        ),
      );
    }

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (!narrow) line(),
        if (rows.isEmpty) Text(s.qualityEmpty),
        for (final row in rows) ...[
          if (!narrow) const Divider(height: 1),
          line(row),
        ],
        Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            if (found > 0)
              Text(
                [
                  [offset + 1, offset + rows.length].join('–'),
                  found,
                ].join(' / '),
              ),
            if (offset > 0)
              TextButton(
                onPressed: () => _load(start: offset - 5),
                child: Text(s.explorePrevious),
              ),
            if (offset + rows.length < found)
              TextButton(
                onPressed: () => _load(start: offset + 5),
                child: Text(s.editorNext),
              ),
          ],
        ),
        Text(
          groups ? s.qualityPrivate : s.qualityHint,
          style: Theme.of(context).textTheme.bodySmall,
        ),
      ],
    );
  }

  @override
  Widget build(BuildContext context) {
    if (!authorized) return const SizedBox.shrink();
    final scopes = (data?['scopes'] as List? ?? []).cast<_Data>();
    final current = scopes.where((c) => c['id'] == data?['scope']).firstOrNull;
    final choices = {'all': s.qualityAll, ...titles, ...states};
    return LayoutBuilder(
      builder: (context, box) {
        final width = box.maxWidth - 2 * StudioLayout.margin;
        final narrow =
            width < 740 || MediaQuery.textScalerOf(context).scale(14) > 20;
        return ListView(
          padding: const EdgeInsets.all(StudioLayout.margin),
          children: [
            Wrap(
              alignment: WrapAlignment.spaceBetween,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Text(
                  s.semanticQuality,
                  style: Theme.of(context).textTheme.titleLarge,
                ),
                IconButton(
                  tooltip: s.qualityRefresh,
                  icon: const Icon(Icons.refresh),
                  onPressed: loading ? null : () => _choose('all', fresh: true),
                ),
              ],
            ),
            if (selected != null && !loading)
              _detail(selected!)
            else ...[
              Text(s.qualityIntro),
              const SizedBox(height: 10),
              if (failure != null)
                Text(
                  switch (failure) {
                    403 => s.editorDenied,
                    409 => s.qualityStale,
                    'uncertain' => s.qualityUnsure,
                    _ => s.qualityFailure,
                  },
                  style: TextStyle(color: Theme.of(context).colorScheme.error),
                ),
              if (current != null)
                Wrap(
                  spacing: 12,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    SizedBox(
                      width: width.clamp(0, 320).toDouble(),
                      child: DropdownButton<String>(
                        value: current['id'],
                        isExpanded: true,
                        items: [
                          for (final c in scopes)
                            DropdownMenuItem(
                              value: c['id'] as String,
                              child: Text(
                                c['name'],
                                overflow: TextOverflow.ellipsis,
                              ),
                            ),
                        ],
                        onChanged: loading
                            ? null
                            : (v) => _choose('all', scope: v),
                      ),
                    ),
                    if (steward)
                      TextButton(
                        onPressed: loading ? null : () => _designate(current),
                        child: Text(
                          current['enabled'] == true
                              ? s.qualityDisable
                              : s.qualityEnable,
                        ),
                      ),
                  ],
                ),
              if (data != null && current == null) Text(s.qualityNoScope),
              if (current != null && current['enabled'] != true)
                Text(s.qualityNotSelected),
              if (data?['generation'] != null) ...[
                const SizedBox(height: 12),
                IgnorePointer(ignoring: loading, child: _metrics(width)),
                if (data!['observed'] != true) Text(s.qualityNoData),
                const SizedBox(height: 16),
                if (steward)
                  Wrap(
                    spacing: 12,
                    children: [
                      ChoiceChip(
                        label: Text(s.qualityCaps),
                        showCheckmark: false,
                        selected: !groups,
                        onSelected: loading ? null : (_) => _choose('all'),
                      ),
                      ChoiceChip(
                        label: Text(s.qualityGroups),
                        showCheckmark: false,
                        selected: groups,
                        onSelected: loading ? null : (_) => _choose('groups'),
                      ),
                    ],
                  ),
                const SizedBox(height: 10),
                Wrap(
                  spacing: 12,
                  runSpacing: 8,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    SizedBox(
                      width: narrow ? width : width * .43,
                      child: TextField(
                        controller: query,
                        maxLength: 160,
                        decoration: InputDecoration(
                          prefixIcon: const Icon(Icons.search),
                          hintText: s.qualitySearch,
                          border: const OutlineInputBorder(),
                          counterText: '',
                          isDense: true,
                        ),
                        onSubmitted: (_) => _load(),
                        onChanged: (_) {
                          timer?.cancel();
                          serial++;
                          setState(() => loading = true);
                          timer = Timer(
                            const Duration(milliseconds: 400),
                            () => _load(),
                          );
                        },
                      ),
                    ),
                    if (!groups)
                      SizedBox(
                        width: narrow ? width : width * .30,
                        child: DropdownButton<String>(
                          value: filter,
                          isExpanded: true,
                          items: [
                            for (final entry in choices.entries)
                              DropdownMenuItem(
                                value: entry.key,
                                child: Text(entry.value),
                              ),
                          ],
                          onChanged: loading
                              ? null
                              : (value) {
                                  filter = value!;
                                  _load();
                                },
                        ),
                      ),
                    TextButton(
                      onPressed: loading
                          ? null
                          : () => _choose(groups ? 'groups' : 'all'),
                      child: Text(s.qualityReset),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                if (!loading) _table(narrow),
              ],
              if (loading) const LinearProgressIndicator(),
            ],
          ],
        );
      },
    );
  }
}
