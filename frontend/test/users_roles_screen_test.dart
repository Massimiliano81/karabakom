// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:io';
import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/app/application_shell.dart';
import 'package:karabakom_studio/app/studio_theme.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

const userId = '11111111-1111-1111-1111-111111111111';
const adminId = '00000000-0000-0000-0000-000000000001';

Map<String, dynamic> ordinary({
  int version = 0,
  List<String> roles = const [],
}) => {
  'id': userId,
  'kind': 'OIDC_HUMAN',
  'issuer': 'https://issuer.example',
  'subject': 'subject-1',
  'displayName': 'Sample Person',
  'email': 'sample@example.test',
  'state': roles.isEmpty ? 'PENDING' : 'ACTIVE',
  'version': version,
  'roles': roles,
  'lastLoginAt': '2026-12-15T10:00:00Z',
  'registeredAt': '2026-12-15T09:00:00Z',
  'registryResources': <String>[],
  'discoveryResources': <String>[],
  'reviewRevisions': <String, dynamic>{},
  'mappingReviewRevisions': <String>[],
  'directCompatibilityPermissions': <String>[],
};

void main() {
  testWidgets(
    'administrator navigation opens paged users and reserved account is read only',
    (tester) async {
      var listingTotal = 2;
      var currentUser = ordinary();
      var conflictNext = false;
      var sdk = File(Platform.resolvedExecutable).parent;
      while (!Directory(
        '${sdk.path}/bin/cache/artifacts/material_fonts',
      ).existsSync()) {
        sdk = sdk.parent;
      }
      await tester.runAsync(() async {
        for (final (family, file) in [
          ('Roboto', 'roboto-regular.ttf'),
          ('Segoe UI', 'roboto-regular.ttf'),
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
      tester.view.physicalSize = const Size(1752, 900);
      tester.view.devicePixelRatio = 1;
      addTearDown(() {
        tester.view.resetPhysicalSize();
        tester.view.resetDevicePixelRatio();
      });
      final requests = <http.Request>[];
      final service = AuthenticationService(
        client: MockClient((request) async {
          requests.add(request);
          switch (request.url.path) {
            case '/api/v1/auth/configuration':
              return http.Response(
                '{"bootstrap":false,"issuer":"https://issuer.example","desktopClient":"studio","scopes":["openid"]}',
                200,
                headers: {'content-type': 'application/json'},
              );
            case '/api/v1/admin/login':
              return http.Response('{"session":"test-session"}', 200);
            case '/api/v1/admin/status':
              return http.Response(
                '{"bootstrap":false,"roles":["ALL"],"permissions":["registry:read"],"navigationPermissions":["administration","registry"]}',
                200,
              );
            case '/api/v1/admin/identity-provider':
              return http.Response(
                '{"revision":"r","bootstrap":false,"readOnly":false,"conflict":false,"status":"configured"}',
                200,
              );
            case '/api/v1/admin/roles':
              return http.Response(
                jsonEncode({
                  'roles': [
                    {
                      'id': 'ALL',
                      'assignable': false,
                      'description': 'Reserved',
                      'permissions': ['registry:read'],
                    },
                    {
                      'id': 'REGISTRY_OPERATOR',
                      'assignable': true,
                      'description': 'Registry operations',
                      'permissions': ['registry:write'],
                    },
                    {
                      'id': 'SEMANTIC_REVIEWER',
                      'assignable': true,
                      'description': 'Review',
                      'permissions': ['review:write'],
                    },
                    {
                      'id': 'AUDITOR',
                      'assignable': true,
                      'description': 'Audit read is not implemented',
                      'permissions': [],
                    },
                  ],
                }),
                200,
              );
            case '/api/v1/admin/users':
              return http.Response(
                jsonEncode({
                  'users': [
                    {
                      'id': adminId,
                      'kind': 'LOCAL_ADMINISTRATOR',
                      'displayName': 'Local Administrator',
                      'state': 'LOCAL_ADMINISTRATOR',
                      'roles': ['ALL'],
                    },
                    ordinary(),
                  ],
                  'offset': 0,
                  'limit': 20,
                  'total': listingTotal,
                }),
                200,
              );
            case '/api/v1/admin/users/$adminId':
              return http.Response(
                jsonEncode({
                  'id': adminId,
                  'kind': 'LOCAL_ADMINISTRATOR',
                  'displayName': 'Local Administrator',
                  'state': 'LOCAL_ADMINISTRATOR',
                  'roles': ['ALL'],
                  'readOnly': true,
                }),
                200,
              );
            case '/api/v1/admin/users/$userId':
              if (request.method == 'PATCH') {
                if (conflictNext) {
                  conflictNext = false;
                  currentUser = {
                    ...currentUser,
                    'version': (currentUser['version'] as int) + 1,
                  };
                  return http.Response('', 409);
                }
                final body = jsonDecode(request.body) as Map<String, dynamic>;
                currentUser = {
                  ...currentUser,
                  ...body,
                  'version': (currentUser['version'] as int) + 1,
                };
                if (body['disabled'] is bool) {
                  currentUser['state'] = body['disabled'] == true
                      ? 'DISABLED'
                      : (currentUser['roles'] as List).isEmpty
                      ? 'PENDING'
                      : 'ACTIVE';
                }
                if (body['revokeDirectPermissions'] is List) {
                  currentUser['directCompatibilityPermissions'] =
                      (currentUser['directCompatibilityPermissions'] as List)
                          .where(
                            (item) => !(body['revokeDirectPermissions'] as List)
                                .contains(item),
                          )
                          .toList();
                }
                currentUser.remove('revokeDirectPermissions');
                return http.Response(jsonEncode(currentUser), 200);
              }
              return http.Response(jsonEncode(currentUser), 200);
          }
          return http.Response('', 204);
        }),
      );
      await service.connect(Uri.parse('https://server.example'));
      await service.signInAsAdministrator('secret');
      await tester.pumpWidget(StudioApp(authenticationService: service));
      await tester.pumpAndSettle();
      expect(find.text('Users & Roles'), findsOneWidget);
      expect(find.text('Registry'), findsWidgets);
      await tester.ensureVisible(find.text('Users & Roles'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Users & Roles'));
      await tester.pumpAndSettle();
      await tester.runAsync(() async {
        await precacheImage(
          const AssetImage('assets/branding/karabakom-k.png'),
          tester.element(find.byType(Image)),
        );
      });
      await tester.pumpAndSettle();
      Future<void> capture(String name) => expectLater(
        find.byType(MaterialApp),
        matchesGoldenFile(
          name.endsWith('-narrow')
              ? '../../docs/analysis/evidence/r1-5/enterprise-compact/$name.png'
              : '../../docs/analysis/evidence/d34k/sidebar/$name.png',
        ),
      );
      double width(Finder finder) => tester.getSize(finder).width;
      void expectTableFillsParent() {
        final table = find.byType(DataTable).last;
        final viewport = find
            .ancestor(of: table, matching: find.byType(SingleChildScrollView))
            .first;
        expect(width(table), greaterThanOrEqualTo(width(viewport)));
      }

      await capture('users-wide');
      expectTableFillsParent();
      expect(find.text('Sample Person'), findsOneWidget);
      expect(
        requests.any(
          (r) =>
              r.url.queryParameters['offset'] == '0' &&
              r.url.queryParameters['limit'] == '20',
        ),
        isTrue,
      );
      await tester.tap(
        find.descendant(
          of: find.byType(DataTable),
          matching: find.text('Local administrator'),
        ),
      );
      await tester.pumpAndSettle();
      expect(
        find.textContaining('complete supported application'),
        findsOneWidget,
      );
      expect(find.text('Save changes'), findsNothing);
      await capture('local-administrator-wide');
      await tester.tap(find.text('Sample Person'));
      await tester.pumpAndSettle();
      expect(find.text('Save changes'), findsOneWidget);
      await capture('pending-detail-wide');
      expectTableFillsParent();
      final openWidth = width(find.byType(DataTable).last);
      await tester.tap(find.byTooltip('Close details'));
      await tester.pumpAndSettle();
      expectTableFillsParent();
      expect(width(find.byType(DataTable).last), greaterThan(openWidth));
      await tester.tap(find.text('Sample Person'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Registry Operator').last);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Semantic Reviewer').last);
      await tester.pumpAndSettle();
      await capture('role-assignment-wide');
      await tester.tap(find.text('Save changes'));
      await tester.pumpAndSettle();
      final patch = requests.singleWhere((r) => r.method == 'PATCH');
      expect(jsonDecode(patch.body), {
        'version': 0,
        'roles': ['REGISTRY_OPERATOR', 'SEMANTIC_REVIEWER'],
      });
      await tester.tap(find.text('Roles').first);
      await tester.pumpAndSettle();
      await capture('roles-wide');
      expectTableFillsParent();
      tester.view.physicalSize = const Size(1400, 900);
      await tester.pumpAndSettle();
      await capture('roles-medium');
      expectTableFillsParent();
      expect(width(find.byType(DataTable).last), lessThan(1380));
      expect(tester.takeException(), isNull);
      tester.view.physicalSize = const Size(600, 900);
      await tester.pumpAndSettle();
      await capture('roles-narrow');
      expect(find.byType(DataTable), findsNothing);
      tester.view.physicalSize = const Size(900, 900);
      await tester.pumpAndSettle();
      expect(
        find.textContaining('Audit read is not implemented'),
        findsOneWidget,
      );
      expect(find.text('Reserved'), findsOneWidget);
      for (final unsupported in [
        'Add User',
        'Invite User',
        'Delete User',
        'Create role',
        'Delete role',
      ]) {
        expect(find.text(unsupported), findsNothing);
      }
      await tester.tap(find.text('Users').first);
      await tester.pumpAndSettle();
      await capture('users-medium');
      expect(find.byType(DataTable), findsNothing);
      expect(find.text('Sample Person'), findsWidgets);
      tester.view.physicalSize = const Size(1752, 900);
      await tester.pumpAndSettle();
      expectTableFillsParent();
      final searchBox = tester.getRect(find.byType(TextField).first);
      final filterBox = tester.getRect(find.byType(DropdownButton<String?>));
      expect(filterBox.left - searchBox.right, greaterThanOrEqualTo(15));
      tester.view.physicalSize = const Size(600, 900);
      await tester.pumpAndSettle();
      await capture('users-narrow');
      expect(find.byType(DataTable), findsNothing);
      expect(tester.takeException(), isNull);
      tester.view.physicalSize = const Size(1752, 1800);
      listingTotal = 42;
      await tester.pumpAndSettle();
      await tester.tap(find.byTooltip('Refresh users'));
      await tester.pumpAndSettle();
      await tester.tap(find.byTooltip('Next page'));
      await tester.pumpAndSettle();
      expect(
        requests.any(
          (r) =>
              r.url.path == '/api/v1/admin/users' &&
              r.url.queryParameters['offset'] == '20',
        ),
        isTrue,
      );
      await tester.enterText(find.byType(TextField).first, 'sample');
      await tester.testTextInput.receiveAction(TextInputAction.done);
      await tester.pumpAndSettle();
      expect(
        requests.any(
          (r) =>
              r.url.queryParameters['search'] == 'sample' &&
              r.url.queryParameters['offset'] == '0',
        ),
        isTrue,
      );
      await tester.tap(find.byType(DropdownButton<String?>));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Disabled').last);
      await tester.pumpAndSettle();
      expect(
        requests.any((r) => r.url.queryParameters['state'] == 'DISABLED'),
        isTrue,
      );
      await tester.tap(find.text('Sample Person'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Resource access'));
      await tester.pumpAndSettle();
      await tester.enterText(
        find.byType(TextField).at(1),
        'urn:sample:registry',
      );
      await tester.pumpAndSettle();
      await tester.tap(find.text('Save changes'));
      await tester.pumpAndSettle();
      expect(
        (jsonDecode(requests.lastWhere((r) => r.method == 'PATCH').body)
            as Map)['registryResources'],
        ['urn:sample:registry'],
      );
      conflictNext = true;
      await tester.tap(find.text('Registry Operator').last);
      await tester.pumpAndSettle();
      await tester.tap(find.text('Save changes'));
      await tester.pumpAndSettle();
      expect(find.text('Load current account'), findsOneWidget);
      expect(
        tester
            .widget<FilledButton>(
              find.widgetWithText(FilledButton, 'Save changes'),
            )
            .onPressed,
        isNull,
      );
      await tester.tap(find.text('Load current account'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Discard changes'));
      await tester.pumpAndSettle();
      currentUser['directCompatibilityPermissions'] = ['registry:read'];
      await tester.tap(find.byTooltip('Refresh users'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Sample Person'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Legacy permissions'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Revoke permission'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Confirm'));
      await tester.pumpAndSettle();
      expect(
        (jsonDecode(requests.lastWhere((r) => r.method == 'PATCH').body)
            as Map)['revokeDirectPermissions'],
        ['registry:read'],
      );
      await tester.tap(find.text('Disable account'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Confirm'));
      await tester.pumpAndSettle();
      expect(currentUser['state'], 'DISABLED');
      await tester.tap(find.text('Enable account'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Confirm'));
      await tester.pumpAndSettle();
      expect(currentUser['state'], 'ACTIVE');
      await tester.pumpWidget(const SizedBox.shrink());
      service.dispose();
    },
    variant: TargetPlatformVariant.only(TargetPlatform.windows),
  );

  testWidgets('pending and disabled accounts have no protected navigation', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(600, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(() {
      tester.view.resetPhysicalSize();
      tester.view.resetDevicePixelRatio();
    });
    final service = AuthenticationService()
      ..subject = 'verified-subject'
      ..accountState = 'PENDING';
    Future<void> render() async {
      await tester.pumpWidget(
        MaterialApp(
          debugShowCheckedModeBanner: false,
          theme: studioLightTheme,
          localizationsDelegates: const [
            AppLocalizations.delegate,
            GlobalMaterialLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
            GlobalCupertinoLocalizations.delegate,
          ],
          home: RepaintBoundary(
            child: ApplicationShell(
              authenticationService: service,
              onLogout: () async {},
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();
    }

    await render();
    await tester.runAsync(() async {
      await precacheImage(
        const AssetImage('assets/branding/karabakom-k.png'),
        tester.element(find.byType(Image)),
      );
    });
    await tester.pumpAndSettle();
    expect(
      find.text(
        'Your account has been registered. Please contact your administrator to obtain access permissions.',
      ),
      findsOneWidget,
    );
    expect(find.text('Check access'), findsOneWidget);
    expect(find.text('Registry'), findsNothing);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../docs/analysis/evidence/r1-5/enterprise-compact/pending-access-narrow.png',
      ),
    );
    service.accountState = 'DISABLED';
    await render();
    expect(
      find.text('Your account is disabled. Contact your administrator.'),
      findsOneWidget,
    );
    expect(find.text('Registry'), findsNothing);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets('older account detail cannot replace a newer selection', (
    tester,
  ) async {
    final oldDetail = Completer<http.Response>();
    const secondId = '22222222-2222-2222-2222-222222222222';
    final second = {
      ...ordinary(),
      'id': secondId,
      'displayName': 'Second Person',
    };
    final service = AuthenticationService(
      client: MockClient((request) async {
        switch (request.url.path) {
          case '/api/v1/auth/configuration':
            return http.Response(
              '{"bootstrap":false,"issuer":"https://issuer.example","desktopClient":"studio","scopes":["openid"]}',
              200,
              headers: {'content-type': 'application/json'},
            );
          case '/api/v1/admin/login':
            return http.Response('{"session":"test-session"}', 200);
          case '/api/v1/admin/status':
            return http.Response(
              '{"bootstrap":false,"roles":["ALL"],"permissions":[],"navigationPermissions":["administration"]}',
              200,
            );
          case '/api/v1/admin/identity-provider':
            return http.Response(
              '{"revision":"r","bootstrap":false,"readOnly":false,"conflict":false,"status":"configured"}',
              200,
            );
          case '/api/v1/admin/roles':
            return http.Response('{"roles":[]}', 200);
          case '/api/v1/admin/users':
            return http.Response(
              jsonEncode({
                'users': [ordinary(), second],
                'offset': 0,
                'limit': 20,
                'total': 2,
              }),
              200,
            );
          case '/api/v1/admin/users/$userId':
            return oldDetail.future;
          case '/api/v1/admin/users/$secondId':
            return http.Response(jsonEncode(second), 200);
        }
        return http.Response('', 204);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('secret');
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.text('Users & Roles'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Users & Roles'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Sample Person'));
    await tester.pump();
    await tester.tap(find.text('Second Person'));
    await tester.pumpAndSettle();
    oldDetail.complete(http.Response(jsonEncode(ordinary()), 200));
    await tester.pumpAndSettle();
    expect(find.text('Second Person'), findsWidgets);
    expect(find.text('Sample Person'), findsOneWidget);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });
}
