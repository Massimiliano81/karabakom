// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/discovery_lab.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Lab extends ChangeNotifier implements AuthenticationService {
  @override
  bool canDiscover = true;
  @override
  int get sessionGeneration => 1;
  int status = 200;
  String snapshot = 'one';
  Map<String, String> outputs = {'urn:track': 'Shipment status'};
  final calls = <List<Object?>>[];
  Completer<void>? hold;
  void revoke() {
    canDiscover = false;
    notifyListeners();
  }

  @override
  Future<http.Response> discoveryChoices() async => http.Response(
    jsonEncode({
      'composition': 'current',
      'snapshot': 'one',
      'maxResults': 5,
      'outputs': outputs,
      'inputs': {'urn:key': 'Tracking number'},
    }),
    200,
  );
  @override
  Future<http.Response> discover(
    String composition,
    String output,
    String? input,
    int limit,
  ) async {
    calls.add([composition, output, input, limit]);
    if (hold != null) await hold!.future;
    if (status == 503) {
      return http.Response('{"code":"DISCOVERY_TIMEOUT"}', 503);
    }
    return http.Response(
      jsonEncode({
        'snapshot': snapshot,
        'composition': composition,
        'truncated': true,
        'compatible': [
          {'provider': 'Trackway'},
        ],
        'conditional': [
          {'provider': 'Parcel Hub'},
        ],
        'rejected': [
          {
            'provider': 'Order Link',
            'contractAssessment': {
              'conditions': [
                {'code': 'INPUT_MISSING'},
              ],
            },
          },
        ],
      }),
      status,
    );
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

void main() {
  late _Lab auth;
  setUp(() => auth = _Lab());
  Future<void> start(WidgetTester t, {bool narrow = false}) async {
    await t.binding.setSurfaceSize(Size(narrow ? 320 : 1080, 1100));
    addTearDown(() => t.binding.setSurfaceSize(null));
    await t.pumpWidget(
      MaterialApp(
        locale: Locale(narrow ? 'it' : 'en'),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: DiscoveryLab(authentication: auth)),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label) async {
    final target = find.text(label).last;
    await t.ensureVisible(target);
    await t.pumpAndSettle();
    await t.tap(target);
    await t.pumpAndSettle();
  }

  Future<void> choose(WidgetTester t, {bool narrow = false}) async {
    await tap(t, narrow ? 'Seleziona un risultato' : 'Choose a result');
    await tap(t, 'Shipment status');
  }

  testWidgets('only chosen meanings, ordered server verdicts and reset', (
    t,
  ) async {
    await start(t);
    await choose(t);
    await tap(t, 'None');
    await tap(t, 'Tracking number');
    expect(auth.calls, isEmpty);
    await tap(t, 'Find services');
    expect(auth.calls.single, ['current', 'urn:track', 'urn:key', 5]);
    for (final text in [
      'Compatible',
      'Needs review',
      'Incompatible',
      'Only the first results are shown.',
      'An input required by the service is missing.',
    ]) {
      expect(find.text(text), findsOneWidget);
    }
    await tap(t, 'Why?');
    expect(
      find.textContaining('Available input · Tracking number'),
      findsOneWidget,
    );
    await tap(t, 'Clear');
    expect(find.text('Trackway'), findsNothing);
  });
  testWidgets('Italian phone with optional input', (t) async {
    await start(t, narrow: true);
    await choose(t, narrow: true);
    await tap(t, 'Cerca servizi');
    expect(auth.calls.single[2], isNull);
    expect(find.text('Compatibile'), findsOneWidget);
    await tap(t, 'Perché?');
    await tap(t, 'Chiudi');
  });
  testWidgets('published set changes before submit', (t) async {
    await start(t);
    await choose(t);
    auth.outputs = {'urn:date': 'Delivery date'};
    await tap(t, 'Find services');
    expect(auth.calls, isEmpty);
    expect(find.text('Shipment status'), findsNothing);
    await tap(t, 'Choose a result');
    await tap(t, 'Delivery date');
    await tap(t, 'Find services');
    expect(auth.calls.single[1], 'urn:date');
  });
  testWidgets('equal labels preserve identities', (t) async {
    auth.outputs = {'urn:a': 'Status', 'urn:b': 'Status'};
    await start(t);
    await tap(t, 'Choose a result');
    await tap(t, 'Status · urn:b');
    await tap(t, 'Find services');
    expect(auth.calls.single[1], 'urn:b');
  });
  testWidgets('refresh restores choices when services become visible', (t) async {
    auth.outputs.clear();
    await start(t);
    expect(find.textContaining('providers are online'), findsOneWidget);
    expect(find.text('Find services'), findsNothing);
    auth.outputs['urn:track'] = 'Shipment status';
    await t.tap(find.byTooltip('Refresh'));
    await t.pumpAndSettle();
    await choose(t);
    await tap(t, 'Find services');
    expect(auth.calls.single[1], 'urn:track');
  });
  testWidgets('reject changed snapshot', (t) async {
    await start(t);
    await choose(t);
    auth.snapshot = 'new';
    await tap(t, 'Find services');
    expect(find.text('Trackway'), findsNothing);
    expect(find.textContaining('data changed'), findsOneWidget);
  });
  for (final status in [403, 413, 429, 504, 503]) {
    testWidgets('discard previously visible services on $status', (t) async {
      await start(t);
      await choose(t);
      await tap(t, 'Find services');
      expect(find.text('Trackway'), findsOneWidget);
      auth.status = status;
      await tap(t, 'Find services');
      if (status == 503) {
        expect(find.textContaining('took too long'), findsOneWidget);
      }
      expect(find.text('Trackway'), findsNothing);
      expect(find.text('Shipment status'), findsNothing);
    });
  }
  testWidgets('revoked user cannot see a late reply', (t) async {
    await start(t);
    await choose(t);
    auth.hold = Completer<void>();
    await t.tap(find.text('Find services'));
    await t.pump();
    auth.revoke();
    auth.hold!.complete();
    await t.pumpAndSettle();
    expect(find.text('Trackway'), findsNothing);
    expect(find.text('Shipment status'), findsNothing);
  });
}
