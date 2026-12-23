// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

import 'studio_fonts.dart';

void main() {
  testWidgets(
    'administrator opens Registry first with provider projection',
    (tester) async {
      await tester.runAsync(() => loadStudioFonts(['Roboto', 'Segoe UI']));
      tester.view.physicalSize = const Size(1600, 900);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);
      var installed = ['BANKING', 'INSURANCE'];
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
                '''{"composition":{"installedSectors":${jsonEncode(installed)}},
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
      try {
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
          requests.any(
            (r) => r.url.path == '/api/v1/registry/providers/search',
          ),
          isTrue,
        );
        expect(find.text('Provider One'), findsOneWidget);
        expect(find.text('Providers'), findsOneWidget);
        expect(find.text('Approvals'), findsOneWidget);
        expect(find.text('Triage'), findsOneWidget);
        expect(find.text('Validation'), findsNothing);
        expect(find.textContaining('MCP'), findsWidgets);
        expect(find.text('Banking · Insurance'), findsOneWidget);
        expect(tester.getSize(find.byType(AppBar)).height, 44);
        expect(tester.getSize(find.byType(ListView).first).width, 216);
        expect(
          tester.getTopLeft(find.text('Native · MCP')).dx,
          greaterThan(tester.getTopRight(find.text('Provider One')).dx),
        );
        expect(
          tester.getSize(find.byType(TextField).first).height,
          inInclusiveRange(36, 40),
        );
        expect(find.text('Unknown'), findsOneWidget);
        await expectLater(
          find.byType(MaterialApp),
          matchesGoldenFile('goldens/registry-wide.png'),
        );
        tester.view.physicalSize = const Size(650, 900);
        await tester.pump(const Duration(milliseconds: 300));
        expect(tester.takeException(), isNull);
        expect(find.text('Provider One'), findsOneWidget);
        await expectLater(
          find.byType(MaterialApp),
          matchesGoldenFile('goldens/registry-narrow.png'),
        );
        tester.platformDispatcher.textScaleFactorTestValue = 2;
        addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
        tester.view.physicalSize = const Size(390, 844);
        await tester.pumpAndSettle();
        expect(tester.takeException(), isNull);
        expect(find.text('Provider One'), findsOneWidget);
        expect(find.byTooltip('User menu'), findsOneWidget);
        tester.platformDispatcher.clearTextScaleFactorTestValue();
        await tester.pumpAndSettle();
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
        tester.view.physicalSize = const Size(1366, 768);
        await tester.pumpAndSettle();
        for (final sector in [
          'MANUFACTURING',
          'A very long sector name ' * 8,
          '',
        ]) {
          installed = sector.isEmpty ? [] : [sector];
          await tester.tap(find.text('Refresh'));
          await tester.pumpAndSettle();
          expect(tester.takeException(), isNull);
          if (sector.isEmpty) {
            expect(find.byIcon(Icons.domain_outlined), findsNothing);
          } else {
            expect(
              find.byTooltip(
                sector == 'MANUFACTURING' ? 'Manufacturing' : sector,
              ),
              findsOneWidget,
            );
          }
        }
        await tester.tap(find.byTooltip('Interface language'));
        await tester.pumpAndSettle();
        await tester.tap(find.text('Italiano').last);
        await tester.pumpAndSettle();
        expect(find.text('Approvazioni'), findsOneWidget);
        expect(find.text('Provider One'), findsOneWidget);
        expect(find.byTooltip('Lingua dell’interfaccia'), findsOneWidget);
        await tester.tap(find.byTooltip('Lingua dell’interfaccia'));
        await tester.pumpAndSettle();
        await tester.tap(find.text('English').last);
        await tester.pumpAndSettle();
        expect(find.text('Approvals'), findsOneWidget);
        await tester.tap(find.byTooltip('Interface language'));
        await tester.pumpAndSettle();
        await tester.tap(find.text('Italiano').last);
        await tester.pumpAndSettle();
        expect(tester.widget<MaterialApp>(find.byType(MaterialApp)).locale,
            const Locale('it'));
        service.clear();
        await tester.pumpAndSettle();
        expect(tester.widget<MaterialApp>(find.byType(MaterialApp)).locale,
            const Locale('en'));
      } finally {
        await tester.pumpWidget(const SizedBox.shrink());
        service.dispose();
      }
    },
    variant: TargetPlatformVariant.only(TargetPlatform.windows),
  );
}
