// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:karabakom_studio/app/semantic_quality.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

class _Registry extends ChangeNotifier implements AuthenticationService {
  bool allow = true,
      steward = false,
      enabled = true,
      empty = false,
      observed = true;
  @override
  Set<String> effectivePermissions = {'registry:read', 'registry:declaration'};
  void loseStewardship() {
    steward = false;
    effectivePermissions.remove('registry:declaration');
    notifyListeners();
  }

  int status = 200;
  final calls = <Map<String, String>>[];
  Completer<void>? hold;
  @override
  bool get canReadRegistry => allow;
  @override
  int get sessionGeneration => 1;
  @override
  Future<http.Response> qualityRequest(Map<String, String> fields) async {
    calls.add(fields);
    if (fields['query'] == 'old') await hold!.future;
    if (status != 200) return http.Response('', status);
    if (fields.containsKey('action')) {
      enabled = fields['action'] == 'enable';
      return http.Response('{"saved":true}', 200);
    }
    final groups = fields['filter'] == 'groups';
    final second = fields['offset'] == '5';
    final visible = fields['filter'] == 'all' && fields['query'] == null;
    return http.Response(
      jsonEncode({
        'steward': steward,
        'designation': 'pin',
        'scope': 'one',
        'scopes': [
          if (!empty)
            {'name': 'Shipping', 'id': 'one', 'enabled': enabled, 'count': 6},
        ],
        if (enabled && !empty) ...{
          'generation': 'version',
          'total': 6,
          'found': visible ? 6 : 1,
          'published': 4,
          'reuse': 2,
          'observed': observed,
          if (observed) ...{'ok': 3, 'todo': 3},
          'rows': [
            for (int i = 0; i < (visible && !second ? 5 : 1); i++)
              {
                'id': 'row$i',
                'name': groups
                    ? 'Pickup window'
                    : second
                    ? 'Print label'
                    : i == 0
                    ? 'Track shipment'
                    : 'Service $i',
                'state': observed ? 'ok' : 'unknown',
                'services': 2,
                'live': 1,
                'proposals': groups ? 2 : 0,
              },
          ],
          if (fields['detail'] != null)
            'detail': [
              for (final name in ['Parcel service', 'Carrier portal'])
                {
                  'provider': name,
                  'live': name == 'Parcel service',
                  'operation': 'Pickup',
                  'description': 'Proposal from $name',
                },
            ],
        },
      }),
      200,
    );
  }

  void revoke() {
    allow = false;
    notifyListeners();
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

void main() {
  late _Registry auth;
  setUp(() => auth = _Registry());
  Future<void> start(
    WidgetTester t, {
    String lang = 'en',
    double width = 1024,
  }) async {
    await t.binding.setSurfaceSize(Size(width, 1000));
    addTearDown(() => t.binding.setSurfaceSize(null));
    await t.pumpWidget(
      MaterialApp(
        locale: Locale(lang),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(body: SemanticQuality(authentication: auth)),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label, {bool last = false}) async {
    final target = last ? find.text(label).last : find.text(label).first;
    await t.ensureVisible(target);
    await t.pumpAndSettle();
    await t.tap(target);
    await t.pumpAndSettle();
  }

  testWidgets('summary stays scoped when a reader filters or opens a service', (
    t,
  ) async {
    await start(t);
    expect(find.text('Possible duplicates'), findsNothing);
    expect(find.text('Remove reference'), findsNothing);
    await tap(t, 'Reused');
    expect(auth.calls.last['filter'], 'reuse');
    expect(find.text('4 / 6'), findsOneWidget);
    await tap(t, 'Open');
    expect(auth.calls.last['generation'], 'version');
    expect(auth.calls.last['detail'], 'row0');
    expect(find.text('Parcel service'), findsOneWidget);
    expect(find.text('Carrier portal'), findsOneWidget);
    await tap(t, 'Back');
    expect(find.text('Track shipment'), findsOneWidget);
  });
  testWidgets('narrow Italian page navigates and preserves totals', (t) async {
    await start(t, width: 320, lang: 'it');
    await tap(t, 'Avanti');
    expect(find.text('Print label'), findsOneWidget);
    expect(auth.calls.last['offset'], '5');
    await tap(t, 'Precedenti');
    expect(find.text('Track shipment'), findsOneWidget);
  });
  testWidgets('steward compares two private proposals without a write', (
    t,
  ) async {
    auth.steward = true;
    await start(t);
    await tap(t, 'Possible duplicates');
    await tap(t, 'Compare');
    expect(find.textContaining('Proposal from'), findsNWidgets(2));
    expect(auth.calls.any((r) => r.containsKey('action')), isFalse);
    auth.loseStewardship();
    await t.pumpAndSettle();
    expect(find.text('Possible duplicates'), findsNothing);
    expect(find.text('Track shipment'), findsOneWidget);
    expect(find.textContaining('Proposal from'), findsNothing);
  });
  testWidgets('a scope change requires confirmation and is not retried', (
    t,
  ) async {
    auth.steward = true;
    auth.enabled = false;
    await start(t);
    await tap(t, 'Use as reference');
    await tap(t, 'Cancel');
    expect(auth.calls.length, 1);
    await tap(t, 'Use as reference');
    await tap(t, 'Use as reference', last: true);
    expect(auth.calls[1], {
      'scope': 'one',
      'action': 'enable',
      'generation': 'pin',
    });
    expect(find.text('4 / 6'), findsOneWidget);
    await tap(t, 'Remove reference');
    auth.status = 503;
    await tap(t, 'Remove reference', last: true);
    expect(find.textContaining('whether the reference'), findsOneWidget);
    expect(auth.calls.length, 4);
  });
  testWidgets('missing scope is not zero coverage', (t) async {
    auth.empty = true;
    await start(t);
    expect(find.textContaining('No expected'), findsOneWidget);
    expect(find.text('0 / 0'), findsNothing);
  });
  testWidgets('missing observation is not offline', (t) async {
    auth.observed = false;
    await start(t);
    expect(find.text('—'), findsWidgets);
    expect(find.text('Availability unknown'), findsWidgets);
    expect(find.text('4 / 6'), findsOneWidget);
  });
  for (final status in [403, 409, 503]) {
    testWidgets('discard previous results after $status', (t) async {
      await start(t);
      auth.status = status;
      await tap(t, 'Open');
      expect(find.text('Track shipment'), findsNothing);
      expect(find.text('4 / 6'), findsNothing);
      expect(find.textContaining('No results'), findsNothing);
    });
  }
  testWidgets('late search and logout cannot restore old data', (t) async {
    await start(t);
    auth.hold = Completer<void>();
    await t.enterText(find.byType(TextField), 'old');
    await t.pump(const Duration(milliseconds: 500));
    await t.enterText(find.byType(TextField), 'fresh');
    await t.pump(const Duration(milliseconds: 500));
    await t.pumpAndSettle();
    expect(auth.calls.last['query'], 'fresh');
    auth.revoke();
    auth.hold!.complete();
    await t.pumpAndSettle();
    expect(find.text('Track shipment'), findsNothing);
  });
}
