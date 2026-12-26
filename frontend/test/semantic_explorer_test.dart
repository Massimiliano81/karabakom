// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/semantic_explorer.dart';
import 'package:karabakom_studio/app/application_shell.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

typedef _Json = Map<String, dynamic>;
class _Human extends AuthenticationService {
  @override
  bool get authenticated => true;
}

void main() {
  late AuthenticationService service;
  bool stale=false;
  final providerQueries = <String?>[];
  final calls = <_Json>[];
  late FutureOr<http.Response> Function(_Json) respond;
  http.Response ok(_Json value) => http.Response.bytes(
    utf8.encode(jsonEncode(value)),
    200,
    headers: {'content-type': 'application/json'},
  );
  _Json term(String name) => {
    'iri': 'urn:$name',
    'types': ['OWL_CLASS'],
    'annotations': [
      {'role': 'LABEL', 'value': name, 'language': 'en'},
      {'role': 'COMMENT', 'value': 'Definition of $name', 'language': 'en'},
    ],
  };
  http.Response answer(
    _Json body, {
    String version = 'a',
    bool partial = false,
  }) {
    final mode = body['mode'], value = body['value'];
    final links = <String>[
      if (mode == 'SUBCLASSES' && value == 'urn:Machine')
        ...body['offset'] == 0
            ? ['urn:Robot', 'urn:Drill', 'urn:Press', 'urn:Mill']
            : ['urn:Lathe'],
      if (mode == 'SUPERCLASSES') 'urn:Equipment',
    ];
    return ok({
      'composition': version,
      'concepts': [
        if (mode == 'LABEL' && value != 'empty') term(value),
        if (mode == 'EXACT' && !partial) term(value.substring(4)),
      ],
      'related': links,
      'hasMore': links.length == 4,
    });
  }

  setUp(() async {
    calls.clear();
    providerQueries.clear();
    stale=false;
    respond = answer;
    service = AuthenticationService(
      client: MockClient((r) async {
        if (r.url.path.startsWith('/api/v1/registry/providers/')) {
          const provider = {'providerId': 'assets', 'displayName': 'Asset service'};
          const tag = '"v1"';
          const revision = 'urn:offer:1';
          final route = r.url.path.split('/providers/').last;
          if (route == 'search-light') {
            providerQueries.add(jsonDecode(r.body)['query'] as String?);
          }
          if (route != 'search-light') expect(r.headers['If-Match'], tag);
          if (route.endsWith('semantic-mapping-light/search')) {
            expect(jsonDecode(r.body)['offeringRevisionIri'], revision);
          }
          final data = switch (route) {
            'search-light' => {
              'items': [provider], 'composition': {'installedSectors': ['manufacturing']},
            },
            'assets/summary-light' => {...provider, 'publicationSelector': true},
            'assets/capabilities-light/search' => {
              'providerId': 'assets', 'items': [
                {'name': 'Equipment details', 'capabilityIri': 'urn:detail',
                 'offeringIri': 'urn:offer', 'offeringRevisionIri': revision},
              ],
            },
            'assets/semantic-mapping-light/search' => {
              'providerId': 'assets', 'items': [
                {'offeringRevisionIri': stale ? 'urn:different' : revision,
                 'category':'PARAMETER', 'edition':'urn:edition', 'evidenceId':'urn:evidence',
                 'targetSelector':['equipmentId'], 'targetIri':'urn:id',
                 'conceptLabel':{'value':'Equipment ID'},
                 'definition':{'value':'Equipment identifier definition'}},
              ],
            },
            _ => throw StateError(route),
          };
          return http.Response(jsonEncode(data), 200, headers: {'etag': tag});
        }
        switch (r.url.path) {
          case '/api/v1/auth/configuration':
            return ok({'bootstrap': true});
          case '/api/v1/admin/login':
            return ok({'session': 'synthetic'});
          case '/api/v1/admin/status':
            return ok({
              'bootstrap': false,
              'permissions': ['concepts:read'],
              'navigationPermissions': ['discovery'],
            });
          case '/api/v1/discovery/concepts':
            expect(r.method, 'POST');
            expect(r.headers['Authorization'], 'Bearer synthetic');
            expect(r.headers['Content-Type'], 'application/json');
            final body = jsonDecode(r.body) as _Json;
            calls.add(body);
            return respond(body);
          default:
            throw StateError(r.url.path);
        }
      }),
    );
    await service.connect(Uri.parse('https://studio.example'));
    await service.signInAsAdministrator('synthetic');
  });
  tearDown(() => service.dispose());
  Future<void> start(
    WidgetTester t, {
    String lang = 'en',
    double width = 1024,
    bool shell = false,
  }) async {
    await t.binding.setSurfaceSize(Size(width, 960));
    addTearDown(() => t.binding.setSurfaceSize(null));
    await t.pumpWidget(
      MaterialApp(
        locale: Locale(lang),
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: shell
            ? ApplicationShell(
                authenticationService: service,
                onLogout: () async {},
              )
            : Scaffold(body: SemanticExplorer(authentication: service)),
      ),
    );
    await t.pumpAndSettle();
  }

  Future<void> tap(WidgetTester t, String label) async {
    final target = find.text(label).last;
    await t.ensureVisible(target);
    await t.tap(target);
    await t.pumpAndSettle();
  }

  Future<void> search(WidgetTester t, [String name = 'Machine']) async {
    await t.enterText(find.byType(TextField), name);
    await t.testTextInput.receiveAction(TextInputAction.search);
    await t.pumpAndSettle();
  }

  test('bootstrap and Registry access alone do not authorize concept requests', () async {
    final gen = service.sessionGeneration;
    for (final op in ['POST', 'edit', 'DESCRIBE']) {
      await expectLater(
        service.conceptRequest(gen, op, 'x'),
        throwsArgumentError,
      );
    }
    await expectLater(
      service.conceptRequest(gen, 'LABEL', 'x', offset: 4097),
      throwsArgumentError,
    );
    service.administratorBootstrap = true;
    await expectLater(
      service.conceptRequest(gen, 'LABEL', 'x'),
      throwsA(isA<AuthenticationException>()),
    );
    service.administratorBootstrap = false;
    service.administrator = false;
    service.registryRead = true;
    await expectLater(
      service.conceptRequest(gen, 'LABEL', 'x'),
      throwsA(isA<AuthenticationException>()),
    );
    expect(calls, isEmpty);
  });
  testWidgets('human read permissions open tools without Registry or Administration', (t) async {
    service.dispose();
    service = _Human()
      ..accountState = 'ACTIVE'
      ..effectivePermissions = {'concepts:read', 'statistics:read'};
    await start(t, shell: true);
    expect(find.byType(SemanticExplorer), findsOneWidget);
    expect(find.text('Statistics'), findsOneWidget);
    expect(find.text('Administration'), findsNothing);
    expect(find.text('Registry'), findsNothing);
    expect(service.canDiscover, isFalse);
    service.effectivePermissions = {'concepts:read', 'discovery:read'};
    expect(service.canReadStatistics, isFalse);
    expect(service.canExploreConcepts, isTrue);
    service.effectivePermissions = {'statistics:read'};
    expect(service.canReadStatistics, isTrue);
    expect(service.canExploreConcepts, isFalse);
    service.accountState = 'DISABLED';
    expect(service.canReadStatistics, isFalse);
    expect(service.canExploreConcepts, isFalse);
  });

  testWidgets('standalone admin navigation and logout', (t) async {
    await start(t, shell: true);
    await tap(t, 'Semantic Explorer');
    expect(find.text('Read only'), findsOneWidget);
    expect(calls, isEmpty);
    service.clear();
    await t.pumpAndSettle();
    expect(find.text('Read only'), findsNothing);
  });
  testWidgets('no destination when concepts permission is absent', (t) async {
    service.administratorPermissions.clear();
    await start(t, shell: true);
    expect(find.text('Semantic Explorer'), findsNothing);
  });
  testWidgets('bounded direct links, local moves, paging and back', (t) async {
    await start(t);
    await search(t);
    await tap(t, 'Machine');
    expect(calls.map((m) => m['mode']), [
      'LABEL',
      'SUBCLASSES',
      'EXACT',
      'EXACT',
      'EXACT',
      'EXACT',
    ]);
    expect(calls[1]['limit'], 4);
    expect(calls[0]['limit'], 8);
    final viewer = t.widget<InteractiveViewer>(find.byType(InteractiveViewer));
    await t.tap(find.byTooltip('Zoom in'));
    await t.pumpAndSettle();
    expect(viewer.transformationController!.value.getMaxScaleOnAxis(), greaterThan(1));
    await tap(t, 'Reset layout');
    expect(viewer.transformationController!.value.getMaxScaleOnAxis(), 1);
    final robot = find.text('Robot');
    final point = t.getCenter(robot);
    await t.timedDrag(
      robot,
      const Offset(-95, 55),
      const Duration(milliseconds: 350),
    );
    await t.pumpAndSettle();
    expect(t.getCenter(robot), isNot(point));
    await tap(t, 'Reset layout');
    expect(t.getCenter(robot), point);
    expect(calls.length, 6);
    await tap(t, 'More');
    expect(calls[calls.length - 2]['offset'], 4);
    await tap(t, 'List');
    await tap(t, 'Lathe');
    expect(find.textContaining('No links'), findsOneWidget);
    final beforeBack = calls.length;
    await tap(t, 'Back');
    expect(calls.length, beforeBack + 1);
    expect(calls.last, {
      'mode': 'SUBCLASSES',
      'value': 'urn:Machine',
      'limit': 4,
      'offset': 4,
    });
    expect(find.text('Lathe'), findsOneWidget);
    await tap(t, 'More general');
    expect(find.text('Equipment'), findsOneWidget);
    await tap(t, 'Equivalent');
    expect(calls.last['mode'], 'EQUIVALENT_CLASSES');
  });
  testWidgets('Italian narrow map and list preserve the original labels', (
    t,
  ) async {
    await start(t, width: 320, lang: 'it');
    await search(t);
    await tap(t, 'Machine');
    expect(find.text('Robot'), findsOneWidget);
    await tap(t, 'Elenco');
    await tap(t, 'Robot');
    expect(find.text('Definition of Robot'), findsOneWidget);
    await tap(t, 'Indietro');
    await tap(t, 'Mappa');
    expect(find.text('Riordina mappa'), findsOneWidget);
  });
  testWidgets(
    'changed installation invalidates the search and stops resolution',
    (t) async {
      await start(t);
      await search(t);
      respond = (m) => answer(m, version: m['mode'] == 'EXACT' ? 'b' : 'a');
      await tap(t, 'Machine');
      expect(find.textContaining('catalog changed'), findsOneWidget);
      expect(calls.length, 3);
      expect(find.text('Robot'), findsNothing);
    },
  );
  testWidgets('partial details are distinct from an empty result', (t) async {
    await start(t);
    await search(t, 'empty');
    expect(find.textContaining('No terms found'), findsOneWidget);
    respond = (m) => answer(m, partial: m['value'] == 'urn:Mill');
    await search(t);
    await tap(t, 'Machine');
    expect(find.text('Details unavailable'), findsOneWidget);
    expect(find.text('Robot'), findsOneWidget);
  });
  testWidgets('rate limit stops the page without retrying', (t) async {
    await start(t);
    await search(t);
    respond = (m) => m['mode'] == 'EXACT' ? http.Response('', 429) : answer(m);
    await tap(t, 'Machine');
    expect(find.textContaining('Too many requests'), findsOneWidget);
    expect(calls.length, 3);
  });
  testWidgets('late response cannot replace a new search', (t) async {
    await start(t);
    final pending = Completer<http.Response>();
    respond = (m) => m['value'] == 'old' ? pending.future : answer(m);
    await t.enterText(find.byType(TextField), 'old');
    await t.testTextInput.receiveAction(TextInputAction.search);
    await t.pump();
    await search(t);
    pending.complete(answer(calls.first, version: 'old'));
    await t.pumpAndSettle();
    expect(find.text('Machine'), findsWidgets);
    expect(find.text('old'), findsNothing);
  });
  testWidgets('session expiry erases the view and stops further lookups', (
    t,
  ) async {
    await start(t);
    await search(t);
    respond = (m) => http.Response('', 401);
    await tap(t, 'Machine');
    expect(service.sessionExpired, isTrue);
    expect(find.byType(TextField), findsNothing);
    expect(calls.length, 2);
  });

  testWidgets('a changed composition on Back drops retained labels', (t) async {
    await start(t);
    await search(t);
    await tap(t, 'Machine');
    await tap(t, 'Robot');
    respond = (m) => answer(m, version: 'changed');
    await tap(t, 'Back');
    expect(find.textContaining('catalog changed'), findsOneWidget);
    expect(find.text('Machine'), findsNothing);
    expect(find.text('Drill'), findsNothing);
  });
  testWidgets('a stale response cannot reveal labels after logout', (t) async {
    await start(t);
    await search(t);
    final pending = Completer<http.Response>();
    respond = (m) => pending.future;
    await t.tap(find.text('Machine').last);
    await t.pump();
    service.clear();
    pending.complete(answer(calls.last));
    await t.pumpAndSettle();
    expect(find.text('Robot'), findsNothing);
    expect(calls.length, 2);
  });
  testWidgets('a property remains visible without inventing class relationships', (t) async {
    await start(t, width: 320);
    expect(find.text('Providers'), findsNothing);
    expect(providerQueries, isEmpty);
    respond = (m) => ok({
      'composition': 'v1', 'hasMore': false, 'related': [],
      'concepts': [{...term('actor'), 'types': ['OBJECT_PROPERTY']}],
    });
    await tap(t, 'All types');
    await tap(t, 'OBJECT_PROPERTY');
    await search(t, 'actor');
    await tap(t, 'actor');
    expect(calls.single['type'], 'OBJECT_PROPERTY');
    expect(find.text('More specific'), findsNothing);
    expect(find.byType(InteractiveViewer), findsOneWidget);
    expect(find.text('Definition of actor'), findsOneWidget);
    await tap(t, 'Technical details');
    expect(find.text('urn:actor'), findsOneWidget);
  });

  testWidgets('narrow provider landing filters once and clears back to all', (t) async {
    service.administratorNavigation.add('registry');
    await start(t, width: 320);
    expect(find.text('Asset service'), findsOneWidget);
    expect(providerQueries, [null]);
    final input = find.byType(TextField);
    await t.enterText(input, 'ass');
    await t.pump(const Duration(milliseconds: 180));
    await t.enterText(input, 'assets');
    await t.pump(const Duration(milliseconds: 200));
    expect(providerQueries, [null]);
    await t.pump(const Duration(milliseconds: 120));
    await t.pumpAndSettle();
    expect(providerQueries, [null, 'assets']);
    await search(t, 'service');
    await t.pump(const Duration(milliseconds: 400));
    expect(providerQueries, [null, 'assets', 'service']);
    await t.enterText(input, '');
    await t.pump(const Duration(milliseconds: 320));
    await t.pumpAndSettle();
    expect(providerQueries.last, isNull);
    expect(find.text('Asset service'), findsOneWidget);
    await t.enterText(input, 'cancelled');
    service.clear();
    await t.pump(const Duration(milliseconds: 400));
    expect(providerQueries.length, 4);
    expect(find.text('Asset service'), findsNothing);
  });

  for (final mismatch in [false, true]) {
    testWidgets('provider graph checks the exact published offering (stale: $mismatch)', (t) async {
      stale=mismatch;
      service.administratorNavigation.add('registry');
      await start(t, width: 1150);
      expect(providerQueries, [null]);
      expect(find.byType(ChoiceChip), findsNothing);
      expect(calls, isEmpty);
      await tap(t, 'Asset service');
      await tap(t, 'Equipment details');
      if (stale) {
        expect(find.textContaining('catalog changed'), findsOneWidget);
        expect(find.text('Equipment ID'), findsNothing);
        expect(find.text('Equipment details'), findsNothing);
      } else {
        await tap(t, 'Equipment ID');
        expect(find.text('Equipment identifier definition'), findsOneWidget);
        await tap(t, 'Back');
        expect(find.text('Equipment ID'), findsOneWidget);
        service.clear();
        await t.pumpAndSettle();
        expect(find.text('Equipment ID'), findsNothing);
      }
    });
  }
}
