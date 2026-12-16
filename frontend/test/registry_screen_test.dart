// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

void main() {
  testWidgets('origin change and Refresh restart the filtered first page', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('First', cursor: 'next-anchor'));
    await tester.pumpAndSettle();
    expect(find.text('Domain'), findsNothing);
    await tester.tap(find.text('Next page'));
    await tester.pump();
    expect(workspace.searches.last.body['cursor'], 'next-anchor');
    workspace.searches.last.reply(_page('Second'));
    await tester.pumpAndSettle();
    expect(find.text('Page 2'), findsOneWidget);

    await tester.tap(find.text('All origins'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('MCP').last);
    await tester.pump();
    final criteria = {'visibility': 'CURRENT', 'pageSize': 16, 'origin': 'MCP'};
    expect(workspace.searches.last.body, criteria);
    workspace.searches.last.reply(_page('Matching'));
    await tester.pumpAndSettle();
    expect(find.text('Page 1'), findsOneWidget);
    expect(find.text('Matching'), findsOneWidget);
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    expect(workspace.searches.last.body, criteria);
    workspace.searches.last.reply(_page('Refreshed'));
    await tester.pumpAndSettle();
    expect(find.text('Refreshed'), findsOneWidget);
    await workspace.close();
  });

  testWidgets('typing invalidates old searches and debounces the final query', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    final initial = workspace.searches.single;
    await tester.enterText(find.byType(TextField), 'al');
    await tester.pump(const Duration(milliseconds: 300));
    await tester.enterText(find.byType(TextField), ' alpha ');
    initial.reply(_page('Stale during debounce'));
    await tester.pump(const Duration(milliseconds: 349));
    expect(find.text('Stale during debounce'), findsNothing);
    expect(workspace.searches, hasLength(1));
    await tester.pump(const Duration(milliseconds: 1));
    final alpha = workspace.searches.last;
    expect(alpha.body['query'], 'alpha');
    await tester.enterText(find.byType(TextField), 'beta');
    await tester.pump(const Duration(milliseconds: 350));
    expect(workspace.searches, hasLength(3));
    expect(workspace.searches.last.body['query'], 'beta');
    workspace.searches.last.reply(_page('Newest'));
    await tester.pumpAndSettle();
    alpha.reply(_page('Slow alpha'));
    await tester.pump();
    expect(find.text('Newest'), findsOneWidget);
    expect(find.text('Slow alpha'), findsNothing);
    await workspace.close();
  });

  testWidgets('expired cursor reloads the same criteria from page one', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('Initial'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), 'match');
    await tester.pump(const Duration(milliseconds: 350));
    workspace.searches.last.reply(_page('Match', cursor: 'expired'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Next page'));
    await tester.pump();
    expect(workspace.searches.last.body['cursor'], 'expired');
    workspace.searches.last.reply(http.Response('', 422));
    await tester.pump();
    expect(workspace.searches.last.body, {
      'query': 'match',
      'visibility': 'CURRENT',
      'pageSize': 16,
    });
    workspace.searches.last.reply(_page('Recovered match'));
    await tester.pumpAndSettle();
    expect(find.text('Page 1'), findsOneWidget);
    expect(find.text('Recovered match'), findsOneWidget);
    await workspace.close();
  });

  testWidgets(
    'withdrawn row navigation keeps its exact identity and criteria',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('Same display name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Current providers'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Withdrawn providers').last);
      await tester.pump();
      await tester.tap(find.text('Same display name'));
      expect(find.text('fixture-provider'), findsNothing);
      workspace.searches.last.reply(
        _page(
          'Same display name',
          publication: 'WITHDRAWN',
          id: 'withdrawn-id',
        ),
      );
      await tester.pumpAndSettle();
      await tester.tap(find.text('Same display name'));
      await tester.pumpAndSettle();
      expect(find.text('withdrawn-id'), findsOneWidget);
      expect(find.text('fixture-provider'), findsNothing);
      await tester.tap(find.widgetWithText(TextButton, 'Providers'));
      await tester.pump();
      expect(workspace.searches.last.body['visibility'], 'WITHDRAWN');
      workspace.searches.last.reply(
        _page('Withdrawn', publication: 'WITHDRAWN'),
      );
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  for (final status in [409, 422]) {
    testWidgets('lease response $status suspends polling until Refresh', (
      tester,
    ) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('Fixture row', token: 'old'));
      await tester.pumpAndSettle();
      await workspace.tick();
      expect(workspace.leases.single.body, {'leaseRefreshToken': 'old'});
      workspace.leases.single.reply(http.Response('', status));
      await tester.pumpAndSettle();
      expect(find.text('Fixture row'), findsNothing);
      expect(
        find.textContaining('Lease status could not be refreshed'),
        findsOneWidget,
      );
      await workspace.tick();
      expect(workspace.leases, hasLength(1));
      await tester.tap(find.text('Refresh'));
      await tester.pump();
      workspace.searches.last.reply(_page('Fixture row', token: 'new'));
      await tester.pumpAndSettle();
      await workspace.tick();
      expect(workspace.leases.last.body, {'leaseRefreshToken': 'new'});
      workspace.leases.last.reply(_active);
      await tester.pumpAndSettle();
      expect(find.text('Active'), findsOneWidget);
      await workspace.close();
    });
  }

  testWidgets('late lease responses cannot change a replacement page or tab', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('First', token: 'first'));
    await tester.pumpAndSettle();
    await workspace.tick();
    final firstPoll = workspace.leases.single;
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    workspace.searches.last.reply(_page('Replacement', token: 'second'));
    await tester.pumpAndSettle();
    firstPoll.reply(_active);
    await tester.pumpAndSettle();
    expect(find.text('Replacement'), findsOneWidget);
    expect(find.text('Unknown'), findsOneWidget);
    expect(find.text('Active'), findsNothing);

    await workspace.tick();
    await tester.tap(find.text('Approvals'));
    await tester.pumpAndSettle();
    workspace.leases.last.reply(_active);
    await tester.pumpAndSettle();
    await workspace.tick();
    expect(workspace.leases, hasLength(2));
    expect(find.text('Replacement'), findsNothing);
    await tester.tap(find.text('Providers'));
    await tester.pump();
    workspace.searches.last.reply(_page('Returned'));
    await tester.pumpAndSettle();
    expect(find.text('Returned'), findsOneWidget);
    expect(find.text('Active'), findsNothing);
    await workspace.close();
  });

  testWidgets('lease denial removes protected rows before session recheck', (
    tester,
  ) async {
    final check = Completer<http.Response>();
    final workspace = await _Workspace.open(tester, administratorCheck: check);
    workspace.searches.single.reply(_page('Protected', token: 'anchor'));
    await tester.pumpAndSettle();
    await workspace.tick();
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    final concurrentSearch = workspace.searches.last;
    workspace.leases.single.reply(http.Response('', 403));
    await tester.pumpAndSettle();
    expect(check.isCompleted, isFalse);
    expect(find.text('Protected'), findsNothing);
    expect(
      find.textContaining('Registry access is unavailable'),
      findsOneWidget,
    );
    concurrentSearch.reply(_page('Late protected result'));
    await tester.pumpAndSettle();
    expect(find.text('Late protected result'), findsNothing);
    check.complete(http.Response('', 403));
    await tester.pumpAndSettle();
    expect(find.text('Providers'), findsNothing);
    expect(workspace.service.authenticated, isFalse);
    await workspace.tick();
    expect(workspace.leases, hasLength(1));
    await workspace.close();
  });

  testWidgets(
    'logout aborts outstanding Registry requests and drops old data',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('Old protected row', token: 'old'));
      await tester.pumpAndSettle();
      await workspace.tick();
      final lease = workspace.leases.single;
      await tester.tap(find.text('Refresh'));
      await tester.pump();
      final search = workspace.searches.last;
      await workspace.service.logout();
      await tester.pumpAndSettle();
      expect(lease.aborted, isTrue);
      expect(search.aborted, isTrue);
      expect(find.text('Old protected row'), findsNothing);
      await workspace.service.signInAsAdministrator('test-secret');
      await tester.pump();
      workspace.searches.last.reply(_page('New session'));
      await tester.pumpAndSettle();
      search.reply(_page('Late protected row'));
      lease.reply(_active);
      await workspace.tick();
      expect(find.text('Late protected row'), findsNothing);
      expect(find.text('Old protected row'), findsNothing);
      expect(find.text('New session'), findsOneWidget);
      expect(workspace.leases, hasLength(1));
      await workspace.close();
    },
  );

  testWidgets('administrator opens Registry first with provider projection', (
    tester,
  ) async {
    var sdk = File(Platform.resolvedExecutable).parent;
    while (!Directory(
      '${sdk.path}/bin/cache/artifacts/material_fonts',
    ).existsSync()) {
      if (sdk.path == sdk.parent.path) {
        throw StateError('Flutter fonts unavailable');
      }
      sdk = sdk.parent;
    }
    await tester.runAsync(() async {
      for (final (family, file) in [
        ('Roboto', 'roboto-regular.ttf'),
        ('MaterialIcons', 'materialicons-regular.otf'),
      ]) {
        final loader = FontLoader(family);
        loader.addFont(
          File(
            '${sdk.path}/bin/cache/artifacts/material_fonts/$file',
          ).readAsBytes().then((bytes) => bytes.buffer.asByteData()),
        );
        await loader.load();
      }
    });
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final requests = <http.Request>[];
    final service = AuthenticationService(
      client: MockClient((request) async {
        requests.add(request);
        switch (request.url.path) {
          case '/api/v1/auth/configuration':
            return http.Response(
              '{"bootstrap":true}',
              200,
              headers: {'content-type': 'application/json'},
            );
          case '/api/v1/admin/login':
            return http.Response('{"session":"test-session"}', 200);
          case '/api/v1/admin/status':
            return http.Response(
              '{"bootstrap":false,"permissions":["ALL"],"roles":["ALL"],"navigationPermissions":["registry","administration"]}',
              200,
            );
          case '/api/v1/registry/providers/search':
            return http.Response(
              '''{"composition":{"installedSectors":["BANKING","INSURANCE"]},
            "items":[{"providerId":"provider_1","displayName":"Provider One","publicationState":"CURRENT",
            "origins":["NATIVE","MCP"],"domains":["BANKING","INSURANCE"],"leaseStatus":"UNKNOWN",
            "lastUpdated":null}],"nextCursor":null,"leaseRefreshToken":"anchor"}''',
              200,
            );
          case '/api/v1/registry/providers/lease-status':
            expect(request.body, '{"leaseRefreshToken":"anchor"}');
            return http.Response(
              '''{"observedAt":"2026-12-16T08:00:00Z",
              "items":[{"providerId":"provider_1","leaseStatus":"ACTIVE"}]}''',
              200,
            );
          default:
            return http.Response('', 404);
        }
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('secret');
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pump(const Duration(milliseconds: 100));
    await tester.runAsync(
      () => precacheImage(
        const AssetImage('assets/branding/karabakom-k.png'),
        tester.element(find.byType(Scaffold).first),
      ),
    );
    await tester.pump();
    expect(
      requests.any((r) => r.url.path == '/api/v1/registry/providers/search'),
      isTrue,
    );
    expect(find.text('Provider One'), findsOneWidget);
    expect(find.text('Providers'), findsOneWidget);
    expect(find.text('Approvals'), findsOneWidget);
    expect(find.text('Triage'), findsOneWidget);
    expect(find.text('MCP'), findsOneWidget);
    expect(find.text('Unknown'), findsOneWidget);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../docs/analysis/evidence/r1-3-c/registry-wide-d32.png',
      ),
    );
    tester.view.physicalSize = const Size(650, 900);
    await tester.pump(const Duration(milliseconds: 300));
    expect(tester.takeException(), isNull);
    expect(find.text('Provider One'), findsOneWidget);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../docs/analysis/evidence/r1-3-c/registry-narrow-d32.png',
      ),
    );
    await tester.pump(const Duration(seconds: 30));
    await tester.pump();
    expect(find.text('Active'), findsOneWidget);
    await tester.tap(find.text('Refresh'));
    await tester.pump();
    expect(
      requests
          .where((r) => r.url.path == '/api/v1/registry/providers/search')
          .length,
      2,
    );
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });
}

http.Response _page(
  String name, {
  String? cursor,
  String? token,
  String publication = 'CURRENT',
  String id = 'fixture-provider',
}) => http.Response(
  jsonEncode({
    'composition': {
      'installedSectors': ['BANKING'],
    },
    'items': [
      {
        'providerId': id,
        'displayName': name,
        'publicationState': publication,
        'origins': ['NATIVE'],
        'domains': ['BANKING'],
        'leaseStatus': 'UNKNOWN',
        'lastUpdated': null,
      },
    ],
    'nextCursor': cursor,
    'leaseRefreshToken': token,
  }),
  200,
);

http.Response get _active => http.Response(
  '{"observedAt":"2026-12-16T08:00:00Z","items":[{"providerId":"fixture-provider","leaseStatus":"ACTIVE"}]}',
  200,
);

class _Pending {
  _Pending(http.Request request)
    : body = jsonDecode(request.body) as Map<String, dynamic> {
    unawaited(
      (request as http.AbortableRequest).abortTrigger!.then((_) {
        aborted = true;
      }),
    );
  }

  final Map<String, dynamic> body;
  final response = Completer<http.Response>();
  bool aborted = false;

  void reply(http.Response value) => response.complete(value);
}

class _Workspace {
  _Workspace(this.tester);

  final WidgetTester tester;
  final searches = <_Pending>[];
  final leases = <_Pending>[];
  late final AuthenticationService service;

  static Future<_Workspace> open(
    WidgetTester tester, {
    Completer<http.Response>? administratorCheck,
  }) async {
    final workspace = _Workspace(tester);
    tester.view.physicalSize = const Size(1600, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    workspace.service = AuthenticationService(
      client: MockClient.streaming((request, _) async {
        final response = await workspace.respond(
          request as http.Request,
          administratorCheck,
        );
        return http.StreamedResponse(
          Stream.value(response.bodyBytes),
          response.statusCode,
          headers: response.headers,
        );
      }),
    );
    await workspace.service.connect(Uri.parse('https://server.example'));
    await workspace.service.signInAsAdministrator('test-secret');
    await tester.pumpWidget(
      StudioApp(authenticationService: workspace.service),
    );
    await tester.pump();
    return workspace;
  }

  Future<http.Response> respond(
    http.Request request,
    Completer<http.Response>? administratorCheck,
  ) async {
    switch (request.url.path) {
      case '/api/v1/auth/configuration':
        return http.Response(
          '{"bootstrap":true}',
          200,
          headers: {'content-type': 'application/json'},
        );
      case '/api/v1/admin/login':
        return http.Response('{"session":"test-session"}', 200);
      case '/api/v1/admin/status':
        return http.Response(
          '{"bootstrap":false,"navigationPermissions":["registry","administration"]}',
          200,
        );
      case '/api/v1/admin/check':
        return administratorCheck?.future ?? http.Response('', 204);
      case '/api/v1/admin/logout':
        return http.Response('', 204);
      case '/api/v1/registry/providers/search':
        final call = _Pending(request);
        searches.add(call);
        return call.response.future;
      case '/api/v1/registry/providers/lease-status':
        final call = _Pending(request);
        leases.add(call);
        return call.response.future;
      default:
        throw StateError('Unexpected route: ${request.url.path}');
    }
  }

  Future<void> tick() async {
    await tester.pump(const Duration(seconds: 30));
    await tester.pump();
  }

  Future<void> close() async {
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  }
}
