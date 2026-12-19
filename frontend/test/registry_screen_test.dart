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
  for (final (status, message) in [
    (413, 'This result exceeds a resource limit.'),
    (429, 'The Registry is busy'),
    (504, 'The Registry did not complete'),
  ]) {
    testWidgets('Registry explains HTTP $status', (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(http.Response('', status));
      await tester.pumpAndSettle();
      expect(find.textContaining(message), findsOneWidget);
      expect(find.text('No current providers are published.'), findsNothing);
      await workspace.close();
    });
  }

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
      await tester.tap(find.byType(DropdownButtonFormField<String?>).last);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Withdrawn').last);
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
      await tester.pump();
      final summary = workspace.details.single;
      expect(summary.method, 'GET');
      expect(summary.path, '/api/v1/registry/providers/withdrawn-id');
      expect(summary.headers['provider-visibility'], 'WITHDRAWN');
      summary.reply(_detail(id: 'withdrawn-id', publication: 'WITHDRAWN'));
      await tester.pump();
      final history = workspace.details.last;
      expect(history.path, endsWith('/history/search'));
      expect(history.body['visibility'], 'WITHDRAWN');
      history.reply(_section([], id: 'withdrawn-id'));
      await tester.pumpAndSettle();
      expect(find.text('withdrawn-id'), findsNothing);
      await tester.tap(find.text('Technical references and provenance'));
      await tester.pumpAndSettle();
      expect(find.text('Provider ID'), findsOneWidget);
      expect(find.text('withdrawn-id'), findsOneWidget);
      expect(find.text('fixture-provider'), findsNothing);
      expect(find.text('Withdrawn'), findsOneWidget);
      expect(find.text('Capabilities'), findsNothing);
      expect(find.text('Lease'), findsNothing);
      await tester.tap(find.text('Back to Providers'));
      await tester.pump();
      expect(workspace.searches.last.body['visibility'], 'WITHDRAWN');
      workspace.searches.last.reply(
        _page('Withdrawn', publication: 'WITHDRAWN'),
      );
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  testWidgets(
    'loads each section on selection and displays exact authorized references',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      workspace.details.single.reply(_detail());
      await tester.pump();
      expect(find.text('Authorized provider'), findsOneWidget);
      for (final origin in ['Native', 'OpenAPI', 'MCP', 'A2A']) {
        expect(find.text(origin), findsOneWidget);
      }

      final fixtures = [
        (
          'Capabilities',
          'capabilities',
          {
            'capabilityIri':
                'https://fixture.example/capability/process-payment',
            'capabilityRevisionIri': 'urn:fixture:capability:r2',
            'offeringIri': 'urn:fixture:offering:payments',
            'offeringRevisionIri': 'urn:fixture:offering:r3',
            'assetRevisionIri': 'urn:fixture:asset:r4',
          },
          'urn:fixture:capability:r2',
        ),
        (
          'Contracts',
          'contracts',
          {
            'contractIri': 'urn:fixture:contract',
            'contractRevisionIri': 'urn:fixture:contract:r1',
            'origin': 'A2A',
            'sourceId': 'urn:fixture:source',
            'sourceRevision': 'urn:fixture:source:r6',
            'bindingRevisionIri': 'urn:fixture:binding:r5',
          },
          'urn:fixture:source:r6',
        ),
        (
          'Semantic Mapping',
          'semantic-mapping',
          {
            'targetIri': 'urn:fixture:confirmed-target',
            'edition': 'urn:fixture:edition:r7',
            'category': 'PARAMETER',
            'offeringRevisionIri': 'urn:fixture:offering:r3',
            'evidenceId': 'urn:fixture:confirmed-evidence',
            'targetSelector': ['exact', 'inputs/value'],
            'privateReview': 'private detail',
          },
          'inputs/value',
        ),
        (
          'Instances',
          'instances',
          {
            'instanceId': 'instance-01',
            'leaseStatus': 'EXPIRING',
            'expiresAt': '2026-12-16T08:03:00Z',
            'assetRevisionIri': 'urn:fixture:asset:r4',
            'offeringRevisionIris': ['urn:fixture:offering:r3'],
            'bindingRevisionIris': ['urn:fixture:binding:r5'],
            'endpoint': 'private detail',
          },
          'urn:fixture:binding:r5',
        ),
        (
          'History',
          'history',
          {
            'eventId': '10000000-0000-0000-0000-000000000001',
            'type': 'REVISION',
            'at': '2026-12-16T08:01:00Z',
            'registrationId': '10000000-0000-0000-0000-000000000002',
            'revisions': [
              {
                'iri': 'urn:fixture:offering:payments',
                'revisionIri': 'urn:fixture:offering:r1',
              },
            ],
            'actor': 'private detail',
          },
          'urn:fixture:offering:r1',
        ),
      ];
      for (final (index, fixture) in fixtures.indexed) {
        final (label, route, row, exact) = fixture;
        if (index > 0) {
          await tester.tap(find.text(label));
          await tester.pump();
        }
        expect(workspace.details, isNotEmpty);
        final request = workspace.details.last;
        expect(request.method, 'POST');
        expect(request.headers['authorization'], 'Bearer test-session');
        expect(
          request.path,
          endsWith(
            '/fixture-provider/$route/${route == 'contracts' ? 'functional-search' : 'search'}',
          ),
        );
        expect(request.body, {
          'visibility': 'CURRENT',
          'language': 'en',
          'pageSize': 16,
        });
        request.reply(
          _section([
            row,
          ], observation: route == 'instances' ? 'OBSERVED' : null),
        );
        await tester.pumpAndSettle();
        if (route == 'semantic-mapping') {
          expect(
            find.text('Field association (direction unavailable)'),
            findsOneWidget,
          );
        }
        if (route != 'semantic-mapping') expect(find.text(exact), findsNothing);
        await tester.tap(find.byIcon(Icons.expand_more).last);
        await tester.pumpAndSettle();
        if (route == 'semantic-mapping') {
          expect(
            find.text(
              'Why this association was chosen: not established by this view.',
            ),
            findsOneWidget,
          );
        }
        if (route == 'contracts') {
          expect(workspace.details.last.path, endsWith('/contracts/describe'));
          workspace.details.last.reply(
            http.Response('{"contract":{},"members":[]}', 200),
          );
          await tester.pumpAndSettle();
        }
        if (route != 'semantic-mapping') expect(find.text(exact), findsNothing);
        final technical = find.text('Technical references and provenance').last;
        await tester.ensureVisible(technical);
        await tester.tap(technical);
        await tester.pumpAndSettle();
        expect(
          find.widgetWithText(SelectableText, exact),
          route == 'semantic-mapping' ? findsWidgets : findsOneWidget,
        );
        expect(find.text('private detail'), findsNothing);
        expect(tester.takeException(), isNull);
      }
      await workspace.close();
    },
  );

  testWidgets('descriptive source text remains selectable literal text', (
    tester,
  ) async {
    const untrusted = '<img src="https://example.invalid/x" onerror="run()">';
    final workspace = await _Workspace.open(tester);
    workspace.searches.single.reply(_page('List name'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('List name'));
    await tester.pump();
    workspace.details.single.reply(_detail());
    await tester.pump();
    workspace.details.last.reply(
      _section([
        {
          'capabilityIri': 'urn:fixture:capability',
          'offeringIri': 'urn:fixture:offering',
          'offeringRevisionIri': 'urn:fixture:offering:r1',
          'assetRevisionIri': 'urn:fixture:asset:r1',
          'canonicalLabel': {
            'value': untrusted,
            'role': 'rdfs:label',
            'source': 'urn:fixture:graph',
            'sourceRevision': 'urn:fixture:edition',
          },
        },
      ]),
    );
    await tester.pumpAndSettle();
    expect(find.widgetWithText(SelectableText, untrusted), findsOneWidget);
    expect(tester.takeException(), isNull);
    await workspace.close();
  });

  testWidgets(
    'detail cursor recovery and Back retain the Providers page and focus',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('First', cursor: 'list-next'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Next page'));
      await tester.pump();
      workspace.searches.last.reply(_page('Second'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Second'));
      await tester.pump();
      workspace.details.last.reply(_detail());
      await tester.pump();
      workspace.details.last.reply(_section([], cursor: 'detail-next'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Next page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], 'detail-next');
      workspace.details.last.reply(_section([]));
      await tester.pumpAndSettle();
      expect(find.text('Page 2'), findsOneWidget);
      await tester.tap(find.text('Previous page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], isNull);
      workspace.details.last.reply(_section([], cursor: 'new-detail-next'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Next page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], 'new-detail-next');
      workspace.details.last.reply(http.Response('', 422));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], isNull);
      workspace.details.last.reply(_section([]));
      await tester.pumpAndSettle();
      expect(find.text('Page 1'), findsOneWidget);
      await tester.tap(find.text('Back to Providers'));
      await tester.pump();
      expect(workspace.searches.last.body['cursor'], 'list-next');
      expect(find.text('Second'), findsNothing);
      workspace.searches.last.reply(_page('Second'));
      await tester.pumpAndSettle();
      expect(find.text('Page 2'), findsOneWidget);
      await tester.sendKeyEvent(LogicalKeyboardKey.enter);
      await tester.pump();
      expect(workspace.details.last.method, 'GET');
      workspace.details.last.reply(http.Response('', 404));
      await tester.pumpAndSettle();
      await workspace.close();
    },
  );

  testWidgets(
    'Instances distinguishes observed empty from unavailable during Refresh',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      workspace.details.last.reply(_detail(sections: ['instances']));
      await tester.pump();
      expect(find.text('Capabilities'), findsNothing);
      workspace.details.last.reply(_section([], observation: 'OBSERVED'));
      await tester.pumpAndSettle();
      expect(
        find.text(
          'A lease indicates registration eligibility observed at a time; it does not report endpoint health.',
        ),
        findsOneWidget,
      );
      expect(find.text('No visible instances observed.'), findsOneWidget);
      expect(find.textContaining('Observed Dec'), findsOneWidget);
      await tester.tap(find.text('Refresh'));
      await tester.pump();
      expect(find.text('No visible instances observed.'), findsNothing);
      workspace.details.last.reply(_detail(sections: ['instances']));
      await tester.pump();
      expect(workspace.details.last.path, endsWith('/instances/search'));
      workspace.details.last.reply(_section([], observation: 'UNAVAILABLE'));
      await tester.pumpAndSettle();
      expect(find.text('Runtime observation unavailable.'), findsOneWidget);
      expect(find.text('No visible instances observed.'), findsNothing);
      await workspace.close();
    },
  );

  testWidgets(
    'late sections stay hidden and a denial clears all Registry data',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      workspace.details.last.reply(_detail());
      await tester.pump();
      final delayed = workspace.details.last;
      await tester.tap(find.text('Contracts'));
      await tester.pump();
      workspace.details.last.reply(_section([]));
      await tester.pumpAndSettle();
      delayed.reply(
        _section([
          {
            'capabilityIri': 'stale capability',
            'offeringIri': 'stale offering',
            'offeringRevisionIri': 'stale offering revision',
            'assetRevisionIri': 'stale asset revision',
          },
        ]),
      );
      await tester.pumpAndSettle();
      expect(find.text('stale capability'), findsNothing);
      await tester.tap(find.text('History'));
      await tester.pump();
      final denied = workspace.details.last;
      await tester.tap(find.text('Back to Providers'));
      await tester.pump();
      denied.reply(http.Response('', 403));
      workspace.searches.last.reply(_page('Old protected list'));
      await tester.pumpAndSettle();
      expect(find.text('Old protected list'), findsNothing);
      expect(find.text('Authorized provider'), findsNothing);
      expect(
        find.textContaining('Registry access is unavailable'),
        findsOneWidget,
      );
      await workspace.close();
    },
  );

  testWidgets(
    'logout aborts outstanding detail and rejects its late response',
    (tester) async {
      final workspace = await _Workspace.open(tester);
      workspace.searches.single.reply(_page('List name'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('List name'));
      await tester.pump();
      final pending = workspace.details.last;
      await workspace.service.logout();
      await tester.pumpAndSettle();
      expect(pending.aborted, isTrue);
      pending.reply(_detail());
      await tester.pumpAndSettle();
      expect(find.text('Authorized provider'), findsNothing);
      expect(workspace.details, hasLength(1));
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
    expect(find.textContaining('MCP'), findsWidgets);
    expect(find.text('Unknown'), findsOneWidget);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../docs/analysis/evidence/d47/registry-wide-d47.png',
      ),
    );
    tester.view.physicalSize = const Size(650, 900);
    await tester.pump(const Duration(milliseconds: 300));
    expect(tester.takeException(), isNull);
    expect(find.text('Provider One'), findsOneWidget);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../docs/analysis/evidence/d47/registry-narrow-d47.png',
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

  testWidgets('light Registry loads selected detail and preserves revision', (
    tester,
  ) async {
    final workspace = await _Workspace.open(tester, light: true);
    const revision = '"11111111-1111-1111-1111-111111111111"';
    expect(
      workspace.searches.single.path,
      '/api/v1/registry/providers/search-light',
    );
    workspace.searches.single.reply(
      http.Response(
        jsonEncode({
          'composition': {
            'installedSectors': ['BANKING'],
          },
          'items': [
            {'providerId': 'provider_1'},
          ],
          'nextCursor': null,
        }),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Reference: provider_1'));
    await tester.pump();
    final summary = workspace.details.single;
    expect(summary.path, '/api/v1/registry/providers/provider_1/summary-light');
    expect(summary.headers['if-match'], revision);
    summary.reply(
      http.Response(
        '{"providerId":"provider_1"}',
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pump();
    final capabilities = workspace.details.last;
    expect(capabilities.path, endsWith('/capabilities-light/search'));
    expect(capabilities.headers['if-match'], revision);
    capabilities.reply(
      _section(
        [
          {
            'capabilityIri': 'urn:test:capability',
            'offeringIri': 'urn:test:offering',
            'offeringRevisionIri': 'urn:test:offering:r1',
            'name': 'Selected capability',
            'description': 'Provider claim text',
          },
        ],
        id: 'provider_1',
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    expect(workspace.details, hasLength(2));
    expect(find.text('Selected capability'), findsOneWidget);
    expect(find.text('Provider claim text'), findsOneWidget);
    expect(
      find.text('Canonical name not available in this row'),
      findsOneWidget,
    );
    expect(find.text('urn:test:offering'), findsNothing);
    await tester.tap(find.byTooltip('Show technical details').first);
    await tester.pumpAndSettle();
    final selected = workspace.details.last;
    expect(selected.path, endsWith('/capabilities-light/describe'));
    expect(selected.body['offeringRevisionIri'], 'urn:test:offering:r1');
    expect(selected.headers['if-match'], revision);
    selected.reply(
      http.Response(
        jsonEncode({
          'capabilityIri': 'urn:test:capability',
          'offeringIri': 'urn:test:offering',
          'offeringRevisionIri': 'urn:test:offering:r1',
          'assetRevisionIri': 'urn:test:asset:r1',
          'canonicalLabel': {'value': 'Canonical capability'},
        }),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Contracts'));
    await tester.pump();
    final contracts = workspace.details.last;
    expect(contracts.path, endsWith('/contracts-light/search'));
    expect(contracts.body['offeringRevisionIri'], 'urn:test:offering:r1');
    expect(contracts.headers['if-match'], revision);
    contracts.reply(
      _section([], id: 'provider_1', headers: {'etag': revision}),
    );
    await tester.pumpAndSettle();
    expect(workspace.details, hasLength(4));
    await tester.tap(find.text('Semantic Mapping'));
    await tester.pump();
    final mapping = workspace.details.last;
    expect(mapping.path, endsWith('/semantic-mapping-light/search'));
    Map<String, Object?> mapped(String target, String key) => {
      'targetIri': target,
      'edition': 'urn:test:edition',
      'category': 'INPUT',
      'offeringRevisionIri': 'urn:test:offering:r1',
      'evidenceId': 'urn:test:shared-evidence',
      'targetSelector': ['inputs', target],
      'selectionKey': key,
    };
    mapping.reply(
      _section(
        [
          mapped('first-field', 'position-first'),
          mapped('second-field', 'position-second'),
        ],
        id: 'provider_1',
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.byIcon(Icons.expand_more).last);
    await tester.pump();
    final second = workspace.details.last;
    expect(second.path, endsWith('/semantic-mapping-light/describe'));
    expect(second.body['selectionKey'], 'position-second');
    second.reply(
      http.Response(
        jsonEncode(mapped('second-field', 'position-second')),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Show technical details').first);
    await tester.pump();
    expect(workspace.details.last.body['selectionKey'], 'position-first');
    workspace.details.last.reply(
      http.Response(
        jsonEncode(mapped('first-field', 'position-first')),
        200,
        headers: {'etag': revision},
      ),
    );
    await tester.pumpAndSettle();
    await workspace.close();
  });

  testWidgets(
    'light Instances renders active, expiring and expired rows across pages',
    (tester) async {
      final workspace = await _openLightCapability(tester);
      await tester.tap(find.text('Instances'));
      await tester.pump();
      expect(workspace.details.last.path, endsWith('/instances-light/search'));
      expect(
        workspace.details.last.body['offeringRevisionIri'],
        'urn:test:offering:r1',
      );
      expect(workspace.details.last.headers['if-match'], _lightRevision);
      workspace.details.last.reply(
        _section(
          [
            _lightInstance('one', 'ACTIVE'),
            _lightInstance('two', 'ACTIVE'),
            _lightInstance('expiring', 'EXPIRING'),
          ],
          id: 'provider_1',
          cursor: 'next-instances',
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
      expect(find.text('Instance · ref one'), findsOneWidget);
      expect(find.text('Instance · ref two'), findsOneWidget);
      expect(find.text('Instance · ref expiring'), findsOneWidget);
      expect(find.text('Active'), findsNWidgets(2));
      expect(find.text('Expiring'), findsWidgets);

      await tester.tap(find.text('Next page'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], 'next-instances');
      workspace.details.last.reply(
        _section(
          [_lightInstance('three', 'EXPIRED')],
          id: 'provider_1',
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(tester.takeException(), isNull);
      expect(find.text('Instance · ref three'), findsOneWidget);
      expect(find.text('Expired'), findsOneWidget);
      expect(find.text('Page 2'), findsOneWidget);

      await tester.tap(find.text('Contracts'));
      await tester.pump();
      workspace.details.last.reply(
        _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
      );
      await tester.pumpAndSettle();
      await tester.tap(find.text('Instances'));
      await tester.pump();
      expect(workspace.details.last.body['cursor'], isNull);
      workspace.details.last.reply(
        _section(
          [_lightInstance('returned', 'ACTIVE')],
          id: 'provider_1',
          headers: {'etag': _lightRevision},
        ),
      );
      await tester.pumpAndSettle();
      expect(find.text('Instance · ref returned'), findsOneWidget);
      expect(tester.takeException(), isNull);
      await workspace.close();
    },
  );

  testWidgets('light Instances empty state and Refresh discard prior rows', (
    tester,
  ) async {
    final workspace = await _openLightCapability(tester);
    await tester.tap(find.text('Instances'));
    await tester.pump();
    workspace.details.last.reply(
      _section([], id: 'provider_1', headers: {'etag': _lightRevision}),
    );
    await tester.pumpAndSettle();
    expect(find.text('No visible instances observed.'), findsOneWidget);
    expect(tester.takeException(), isNull);

    await tester.tap(find.text('Refresh'));
    await tester.pump();
    expect(find.text('No visible instances observed.'), findsNothing);
    workspace.details.last.reply(
      http.Response(
        '{"providerId":"provider_1"}',
        200,
        headers: {'etag': _lightRevision},
      ),
    );
    await tester.pumpAndSettle();
    expect(
      find.text('Select a capability to view this section.'),
      findsOneWidget,
    );
    await tester.tap(find.text('Capabilities'));
    await tester.pump();
    workspace.details.last.reply(_lightCapabilities());
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Show technical details').first);
    await tester.pump();
    workspace.details.last.reply(_lightCapabilityDetail());
    await tester.pumpAndSettle();
    await tester.tap(find.text('Instances'));
    await tester.pump();
    workspace.details.last.reply(
      _section(
        [_lightInstance('after-refresh', 'ACTIVE')],
        id: 'provider_1',
        headers: {'etag': _lightRevision},
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('Instance · ref after-refresh'), findsOneWidget);
    expect(tester.takeException(), isNull);
    await workspace.close();
  });
}

const _lightRevision = '"11111111-1111-1111-1111-111111111111"';

Map<String, Object?> _lightInstance(String id, String lease) => {
  'instanceId': id,
  'leaseStatus': lease,
  'lastHeartbeatAt': '2026-12-18T10:00:00Z',
  'expiresAt': '2026-12-18T10:01:30Z',
};

http.Response _lightCapabilities() => _section(
  [
    {
      'capabilityIri': 'urn:test:capability',
      'offeringIri': 'urn:test:offering',
      'offeringRevisionIri': 'urn:test:offering:r1',
      'name': 'Selected capability',
    },
  ],
  id: 'provider_1',
  headers: {'etag': _lightRevision},
);

http.Response _lightCapabilityDetail() => http.Response(
  jsonEncode({
    'capabilityIri': 'urn:test:capability',
    'offeringIri': 'urn:test:offering',
    'offeringRevisionIri': 'urn:test:offering:r1',
    'assetRevisionIri': 'urn:test:asset:r1',
  }),
  200,
  headers: {'etag': _lightRevision},
);

Future<_Workspace> _openLightCapability(WidgetTester tester) async {
  final workspace = await _Workspace.open(tester, light: true);
  workspace.searches.single.reply(
    http.Response(
      jsonEncode({
        'composition': {
          'installedSectors': ['BANKING'],
        },
        'items': [
          {'providerId': 'provider_1'},
        ],
        'nextCursor': null,
      }),
      200,
      headers: {'etag': _lightRevision},
    ),
  );
  await tester.pumpAndSettle();
  await tester.tap(find.text('Reference: provider_1'));
  await tester.pump();
  workspace.details.last.reply(
    http.Response(
      '{"providerId":"provider_1"}',
      200,
      headers: {'etag': _lightRevision},
    ),
  );
  await tester.pump();
  workspace.details.last.reply(_lightCapabilities());
  await tester.pumpAndSettle();
  await tester.tap(find.byTooltip('Show technical details').first);
  await tester.pump();
  workspace.details.last.reply(_lightCapabilityDetail());
  await tester.pumpAndSettle();
  return workspace;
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

http.Response _detail({
  String id = 'fixture-provider',
  String publication = 'CURRENT',
  List<String> sections = const [
    'capabilities',
    'contracts',
    'semantic-mapping',
    'instances',
    'history',
  ],
}) => http.Response(
  jsonEncode({
    'provider': {
      'providerId': id,
      'displayName': 'Authorized provider',
      'publicationState': publication,
      'origins': ['NATIVE', 'OPENAPI', 'MCP', 'A2A'],
      'domains': ['BANKING'],
      'leaseStatus': 'UNKNOWN',
      'lastUpdated': '2026-12-16T08:00:00Z',
    },
    'availableSections': sections,
  }),
  200,
);

http.Response _section(
  List<Map<String, Object?>> rows, {
  String id = 'fixture-provider',
  String? cursor,
  String? observation,
  Map<String, String> headers = const {},
}) => http.Response(
  jsonEncode({
    'providerId': id,
    'items': rows,
    'nextCursor': cursor,
    'observation': ?observation,
    if (observation != null) 'observedAt': '2026-12-16T08:00:00Z',
  }),
  200,
  headers: headers,
);

class _Pending {
  _Pending(http.Request request)
    : method = request.method,
      path = request.url.path,
      headers = request.headers,
      body = request.body.isEmpty
          ? const {}
          : jsonDecode(request.body) as Map<String, dynamic> {
    unawaited(
      (request as http.AbortableRequest).abortTrigger!.then((_) {
        aborted = true;
      }),
    );
  }

  final Map<String, dynamic> body;
  final Map<String, String> headers;
  final String method, path;
  final response = Completer<http.Response>();
  bool aborted = false;

  void reply(http.Response value) => response.complete(value);
}

class _Workspace {
  _Workspace(this.tester, this.light);

  final WidgetTester tester;
  final bool light;
  final searches = <_Pending>[];
  final leases = <_Pending>[];
  final details = <_Pending>[];
  late final AuthenticationService service;

  static Future<_Workspace> open(
    WidgetTester tester, {
    Completer<http.Response>? administratorCheck,
    bool light = false,
  }) async {
    final workspace = _Workspace(tester, light);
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
      case '/api/v1/registry/providers/search-light':
        if (!light) return http.Response('', 404);
        final call = _Pending(request);
        searches.add(call);
        return call.response.future;
      case '/api/v1/registry/providers/lease-status':
        final call = _Pending(request);
        leases.add(call);
        return call.response.future;
      default:
        if (request.url.path.endsWith('/summary-light')) {
          if (!light) return http.Response('', 404);
        }
        if (request.url.path.startsWith('/api/v1/registry/providers/')) {
          final call = _Pending(request);
          details.add(call);
          return call.response.future;
        }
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
