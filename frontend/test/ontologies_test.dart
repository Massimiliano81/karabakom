// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:typed_data';
import 'package:file_selector/file_selector.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';
import 'package:karabakom_studio/ontologies/api.dart';
import 'package:karabakom_studio/ontologies/screen.dart';

void main() {
  late AuthenticationService service;
  final calls = <String>[];
  final bodies = <Json>[];
  const edition = {
    'name': 'Factory',
    'version': 'v1',
    'distribution': 'external-id',
    'entry': 'default',
    'receipt': 'id',
    'state': 'INSTALLED',
    'coordinates': {'english': '1', 'untagged': '2', 'other': '0'},
  };
  const page = {
    'revision': 'r',
    'counts': {'INSTALLED': 1},
    'items': [edition],
    'total': 1,
  };
  bool pending = false;
  bool multipleRoots = false;
  setUp(() async {
    calls.clear();
    bodies.clear();
    pending = false;
    multipleRoots = false;
    service = AuthenticationService(
      client: MockClient((request) async {
        http.Response ok(Json obj) => http.Response(
          jsonEncode(obj),
          200,
          headers: {'content-type': 'application/json'},
        );
        switch (request.url.path) {
          case '/api/v1/auth/configuration':
            return ok({'bootstrap': true});
          case '/api/v1/admin/login':
            return ok({'session': 'synthetic'});
          case '/api/v1/admin/status':
            return ok({
              'bootstrap': false,
              'navigationPermissions': ['administration'],
            });
          case '/api/v1/admin/logout':
            return http.Response('', 204);
        }
        final op = request.url.path.split('/ontologies').last;
        calls.add(op);
        bodies.add(request.body.isEmpty ? {} : jsonDecode(request.body));
        switch (op) {
          case '':
            return ok({
              ...page,
              if (multipleRoots) ...{
                'items': [
                  for (final entry in ['core', 'saref4bldg'])
                    {
                      'name': 'ETSI',
                      'entry': entry,
                      'distribution': 'saref',
                      'version': 'v1',
                      'state': 'AVAILABLE',
                    },
                ],
                'counts': {'AVAILABLE': 2},
                'total': 2,
              },
              if (pending) ...{
                'pendingRestart': 'hash',
                'pendingAction': 'ACTIVATE',
                'pendingEdition': 'Factory',
              },
            });
          case '/page':
            return ok(page);
          case '/detail':
            return ok({
              ...edition,
              'dependencies': ['Commons'],
            });
          case '/plan':
            return ok({
              'accept': 'digest',
              'additionalNames': ['Commons v2'],
              'plan': {
                'reason': 'test',
                'selection': {
                  'required': ['Commons'],
                  'additional': ['id2'],
                },
              },
            });
          case '/apply':
            return http.Response('REFRESH_REQUIRED', 409);
          case '/cancel':
            pending = false;
            return ok({});
          case '/import/preview':
            return ok({
              'accept': 'review',
              'requiresEnglishConfirmation': true,
              'preview': {'edition': edition, 'dependencies': []},
            });
          case '/import/install':
            return ok({});
          case '/semantics':
            return ok({
              'revision': 'r',
              'concepts': 1,
              'sharedLabels': 0,
              'items': [
                {
                  'word': {'value': 'Gear'},
                },
              ],
            });
          case '/match':
            return ok({
              'revision': 'r',
              'decision': {
                'outcome': 'UNMATCHED',
                'reason': 'NONE',
                'proposals': [],
                'rejected': [],
              },
            });
          case '/history':
            return ok({'revision': 'r', 'items': []});
          case '/events':
            return ok({
              'revision': 'r',
              'names': {'id': 'Factory v1'},
              'items': [
                {
                  'time': '2026-12-24T11:00:00Z',
                  'actor': 'LOCAL_ADMINISTRATOR',
                  'outcome': 'APPLIED',
                  'plan': {'receipt': 'id', 'action': 'ACTIVATE'},
                },
              ],
            });
          default:
            throw StateError(op);
        }
      }),
    );
    await service.connect(Uri.parse('https://studio.example'));
    await service.signInAsAdministrator('synthetic');
  });
  tearDown(() => service.dispose());
  Future<void> start(
    WidgetTester t, {
    double width = 1380,
    String lang = 'en',
  }) async {
    await t.binding.setSurfaceSize(Size(width, 930));
    addTearDown(() => t.binding.setSurfaceSize(null));
    await t.pumpWidget(
      MaterialApp(
        locale: Locale(lang),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: Scaffold(
          body: OntologyScreen(
            authentication: service,
            chooseFile: () async => XFile.fromData(
              Uint8List.fromList([97]),
              path: 'test.nt',
              name: 'test.nt',
            ),
          ),
        ),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label) async {
    final target = find.textContaining(label).last;
    await t.ensureVisible(target);
    await t.tap(target);
    await t.pumpAndSettle();
  }

  test('only current administrator and allowed operations', () async {
    final api = OntologyApi(service);
    await expectLater(
      api.read('../other', {}),
      throwsA(isA<AuthenticationException>()),
    );
    await service.logout();
    await expectLater(api.read(''), throwsA(isA<AuthenticationException>()));
    expect(calls, isEmpty);
  });
  testWidgets('explicit dependencies and no automatic retry after conflict', (
    t,
  ) async {
    await start(t);
    await tap(t, 'Factory');
    await tap(t, 'Activate');
    await t.enterText(find.byType(TextField).last, 'test');
    await t.pump();
    await tap(t, 'Review change');
    expect(find.text('Commons v2'), findsOneWidget);
    expect(
      t
          .widget<FilledButton>(
            find.widgetWithText(FilledButton, 'Confirm change'),
          )
          .onPressed,
      isNull,
    );
    await tap(t, 'I approve');
    await tap(t, 'Confirm change');
    expect(bodies.last, containsPair('accept', 'digest'));
    expect(calls.where((e) => e == '/apply'), hasLength(1));
    expect(find.textContaining('inventory changed'), findsOneWidget);
  });
  testWidgets('narrow selection survives language change and private probe', (
    t,
  ) async {
    await start(t, width: 380);
    await tap(t, 'Factory');
    await start(t, width: 380, lang: 'it');
    expect(find.text('Commons'), findsOneWidget);
    await start(t, width: 380);
    await tap(t, 'Semantic preview');
    await tap(t, 'Test matching');
    await t.enterText(find.byType(TextField).first, 'part');
    await t.pump();
    await tap(t, 'Evaluate');
    expect(find.text('No match'), findsOneWidget);
    expect(calls, ['', '/detail', '/semantics', '/match']);
  });
  testWidgets('pending change and history', (t) async {
    pending = true;
    await start(t);
    await tap(t, 'Cancel pending change');
    await tap(t, 'Cancel pending change');
    expect(bodies[1], {'revision': 'r', 'accept': 'hash'});
    await tap(t, 'History');
    await tap(t, 'Lifecycle');
    expect(find.text('Factory v1'), findsOneWidget);
  });
  testWidgets(
    'customer file requires both confirmations and exact reviewed bytes',
    (t) async {
      await start(t);
      await tap(t, 'Import ontology');
      await tap(t, 'Choose file');
      await t.enterText(find.byType(TextFormField).first, 'Factory');
      await t.enterText(find.byType(TextFormField).last, 'MIT');
      await tap(t, 'Use language tags only');
      await tap(t, 'Untagged labels are English');
      await tap(t, 'Preview');
      await tap(t, 'I confirm namespace');
      expect(
        t
            .widget<FilledButton>(find.widgetWithText(FilledButton, 'Install'))
            .onPressed,
        isNull,
      );
      await tap(t, 'I verified');
      await tap(t, 'Install');
      expect(calls, ['', '/import/preview', '/import/install', '']);
      expect(bodies[2], {
        ...bodies[1],
        'accept': 'review',
        'confirmRights': true,
        'confirmEnglish': true,
      });
      expect(bodies[1]['source'], 'YQ==');
    },
  );

  testWidgets(
    'dependency link resets filters and keeps the inventory revision',
    (t) async {
      await start(t);
      await tap(t, 'Factory');
      await tap(t, 'Commons');
      expect(calls, ['', '/detail', '/page']);
      expect(bodies.last, {
        'revision': 'r',
        'offset': 0,
        'query': 'Commons',
        'kind': 'ALL',
        'state': 'ALL',
      });
    },
  );

  testWidgets('same publisher and version expose distinct selectable roots', (
    t,
  ) async {
    multipleRoots = true;
    await start(t);
    expect(find.textContaining('ETSI · core'), findsOneWidget);
    await tap(t, 'ETSI · saref4bldg');
    expect(bodies.last, {
      'revision': 'r',
      'distribution': 'saref',
      'entry': 'saref4bldg',
    });
  });
}
