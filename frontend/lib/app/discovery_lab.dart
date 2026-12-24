// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';
import 'studio_theme.dart';

typedef _Json = Map<String, dynamic>;

class DiscoveryLab extends StatefulWidget {
  const DiscoveryLab({super.key, required this.authentication});
  final AuthenticationService authentication;
  @override
  State<DiscoveryLab> createState() => _DiscoveryLabState();
}

class _DiscoveryLabState extends State<DiscoveryLab> {
  AuthenticationService get auth => widget.authentication;
  AppLocalizations get s => AppLocalizations.of(context)!;
  late final int session;
  int serial = 0;
  bool busy = false;
  int? error, expanded;
  String? input, output;
  Map<String, String> inputs = {}, outputs = {};
  List<({int verdict, _Json item})>? rows;
  bool truncated = false;
  bool get allowed => auth.sessionGeneration == session && auth.canDiscover;
  @override
  void initState() {
    super.initState();
    session = auth.sessionGeneration;
    auth.addListener(_access);
    _read();
  }

  void _access() {
    if (!allowed) {
      serial++;
      setState(() {
        _clear();
        busy = false;
        error = 403;
      });
    }
  }

  @override
  void dispose() {
    auth.removeListener(_access);
    super.dispose();
  }

  void _clear() {
    inputs = {};
    outputs = {};
    input = null;
    output = null;
    rows = null;
    expanded = null;
  }

  _Json _decode(http.Response response) {
    if (response.statusCode == 503) {
      final failure = jsonDecode(utf8.decode(response.bodyBytes));
      if (failure is Map && failure['code'] == 'DISCOVERY_TIMEOUT') {
        throw 504;
      }
    }
    if (response.statusCode != 200) throw response.statusCode;
    return jsonDecode(utf8.decode(response.bodyBytes)) as _Json;
  }

  Map<String, String> _labels(dynamic source) {
    final values = Map<String, String>.from(source as Map);
    final seen = <String>{}, repeated = <String>{};
    for (final value in values.values) {
      if (value.trim().isEmpty) throw const FormatException();
      if (!seen.add(value)) repeated.add(value);
    }
    final entries = values.entries.toList()
      ..sort((a, b) => a.value.toLowerCase().compareTo(b.value.toLowerCase()));
    return {
      for (final e in entries)
        e.key: repeated.contains(e.value) ? '${e.value} · ${e.key}' : e.value,
    };
  }

  Future<void> _read({bool search = false}) async {
    if (!allowed || busy) return;
    final id = ++serial;
    setState(() {
      busy = true;
      error = null;
      expanded = null;
      rows = null;
    });
    try {
      final choices = _decode(await auth.discoveryChoices());
      if (!mounted || id != serial || !allowed) return;
      final composition = choices['composition'] as String;
      final snapshot = choices['snapshot'] as String;
      final limit = choices['maxResults'] as int;
      if (limit < 1 || limit > 10 || composition.isEmpty || snapshot.isEmpty) {
        throw const FormatException();
      }
      inputs = _labels(choices['inputs']);
      outputs = _labels(choices['outputs']);
      if (input != null && !inputs.containsKey(input) ||
          output != null && !outputs.containsKey(output)) {
        input = null;
        output = null;
        error = 409;
        return;
      }
      if (!search || output == null) return;
      final result = _decode(
        await auth.discover(composition, output!, input, limit),
      );
      if (!mounted || id != serial || !allowed) return;
      if (result['snapshot'] != snapshot ||
          result['composition'] != composition) {
        throw 409;
      }
      const groups = ['compatible', 'conditional', 'rejected'];
      final found = [
        for (var i = 0; i < groups.length; i++)
          for (final item in result[groups[i]] as List)
            (verdict: i, item: item as _Json),
      ];
      if (found.length > limit ||
          found.any((r) => r.item['provider'] is! String)) {
        throw const FormatException();
      }
      truncated = result['truncated'] as bool;
      rows = found;
    } catch (e) {
      if (mounted && id == serial) {
        _clear();
        error = e is int ? e : 500;
      }
    } finally {
      if (mounted && id == serial) setState(() => busy = false);
    }
  }

  String _reason(int verdict, _Json item) {
    if (verdict == 0) return s.labMatch;
    final assessment = item['contractAssessment'];
    final evidence = assessment is Map ? assessment['conditions'] : null;
    if (evidence is List) {
      for (final condition in evidence.whereType<Map>()) {
        switch (condition['code']) {
          case 'INPUT_MISSING':
            return s.labNeedsInput;
          case 'INPUT_MEANING_DIFFERS':
            return s.labDiffInput;
          case 'OUTPUT_MEANING_DIFFERS':
            return s.labDiffOutput;
        }
      }
    }
    return verdict == 1 ? s.labUnsure : s.labMismatch;
  }

  Widget _selector(bool requiredOutput) {
    final options = requiredOutput ? outputs : inputs;
    final current = requiredOutput ? output : input;
    return InputDecorator(
      decoration: InputDecoration(
        labelText: requiredOutput ? s.labOutput : s.labInput,
        border: const OutlineInputBorder(),
        isDense: true,
      ),
      child: DropdownButtonHideUnderline(
        child: DropdownButton<String>(
          isExpanded: true,
          isDense: true,
          menuMaxHeight: 360,
          value: current ?? '',
          items: [
            DropdownMenuItem(
              value: '',
              child: Text(
                requiredOutput ? s.labChoose : s.labNone,
                overflow: TextOverflow.ellipsis,
              ),
            ),
            for (final option in options.entries)
              DropdownMenuItem(
                value: option.key,
                child: Text(option.value, overflow: TextOverflow.ellipsis),
              ),
          ],
          onChanged: busy || options.isEmpty
              ? null
              : (value) => setState(() {
                  final choice = value == '' ? null : value;
                  if (requiredOutput) {
                    output = choice;
                  } else {
                    input = choice;
                  }
                  rows = null;
                  expanded = null;
                  error = null;
                }),
        ),
      ),
    );
  }

  Widget _result(int index) {
    final row = rows![index];
    final v = row.verdict;
    final provider = row.item['provider'] as String;
    final technical = row.item['technical'];
    final operation = technical is Map
        ? technical['operationIdentifier']
        : null;
    final name =
        operation is String && operation.isNotEmpty && operation != provider
        ? '$provider · $operation'
        : provider;
    final reason = _reason(v, row.item);
    final isOpen = expanded == index;
    final status = [s.labGood, s.labCheck, s.labBad][v];
    final badge = Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        color: const [
          Color(0xffe0f4ec),
          Color(0xfffff1d7),
          Color(0xffedf1f4),
        ][v],
        borderRadius: BorderRadius.circular(6),
      ),
      child: Text(status, style: const TextStyle(fontWeight: FontWeight.w600)),
    );
    final why = TextButton(
      onPressed: () => setState(() => expanded = isOpen ? null : index),
      child: Text(isOpen ? s.editorClose : s.labWhy),
    );
    final service = Text(
      name,
      style: const TextStyle(fontWeight: FontWeight.bold),
    );
    return Padding(
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          LayoutBuilder(
            builder: (_, c) =>
                c.maxWidth < 690 ||
                    MediaQuery.textScalerOf(context).scale(14) > 18
                ? Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    spacing: 8,
                    children: [service, badge, Text(reason), why],
                  )
                : Row(
                    spacing: 16,
                    children: [
                      Expanded(flex: 2, child: service),
                      badge,
                      Expanded(flex: 3, child: Text(reason)),
                      why,
                    ],
                  ),
          ),
          if (isOpen)
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(14),
              color: const Color(0xfff4f7f9),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                spacing: 8,
                children: [
                  Text('${s.labRequested} · ${outputs[output]}'),
                  Text('${s.labGiven} · ${inputs[input] ?? s.labNone}'),
                  Text([s.labNote, s.labAsk, s.labOther][v]),
                ],
              ),
            ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final message = switch (error) {
      403 => s.editorDenied,
      409 => s.qualityStale,
      413 => s.labLarge,
      429 => s.labBusy,
      504 => s.labTimeout,
      _ => s.labFailure,
    };
    return ListView(
      padding: const EdgeInsets.all(StudioLayout.margin),
      children: [
        Row(
          children: [
            Expanded(
              child: Text(
                s.discoveryLab,
                style: Theme.of(context).textTheme.headlineSmall,
              ),
            ),
            IconButton(
              tooltip: s.qualityRefresh,
              onPressed: busy || !allowed ? null : () => _read(),
              icon: const Icon(Icons.refresh),
            ),
          ],
        ),
        Text(s.labLead),
        const SizedBox(height: 14),
        if (busy) const LinearProgressIndicator(),
        if (error != null)
          Padding(padding: const EdgeInsets.all(12), child: Text(message)),
        if (outputs.isEmpty && !busy && error == null) Text(s.labNoChoices),
        if (outputs.isNotEmpty) ...[
          Card.outlined(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: LayoutBuilder(
                builder: (_, c) {
                  final width = c.maxWidth > 850
                      ? (c.maxWidth - 325) / 2
                      : c.maxWidth;
                  return Wrap(
                    spacing: 12,
                    runSpacing: 16,
                    crossAxisAlignment: WrapCrossAlignment.center,
                    children: [
                      SizedBox(width: width, child: _selector(true)),
                      SizedBox(width: width, child: _selector(false)),
                      FilledButton.icon(
                        onPressed: busy || output == null
                            ? null
                            : () => _read(search: true),
                        icon: const Icon(Icons.search),
                        label: Text(s.labSearch),
                      ),
                      TextButton(
                        onPressed: busy
                            ? null
                            : () => setState(() {
                                input = null;
                                output = null;
                                rows = null;
                                expanded = null;
                                error = null;
                              }),
                        child: Text(s.labReset),
                      ),
                    ],
                  );
                },
              ),
            ),
          ),
          Text(s.labNote),
          const SizedBox(height: 20),
          if (!busy) ...[
            Text(
              rows == null ? s.labResults : '${s.labResults} (${rows!.length})',
              style: Theme.of(context).textTheme.titleLarge,
            ),
            if (rows != null && truncated) Text(s.labPartial),
            Card.outlined(
              child: rows == null || rows!.isEmpty
                  ? Padding(
                      padding: const EdgeInsets.all(16),
                      child: Text(rows == null ? s.labHint : s.labEmpty),
                    )
                  : Column(
                      children: [
                        for (var i = 0; i < rows!.length; i++) ...[
                          if (i > 0) const Divider(height: 1),
                          _result(i),
                        ],
                      ],
                    ),
            ),
          ],
        ],
      ],
    );
  }
}
