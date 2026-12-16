// SPDX-License-Identifier: Apache-2.0
import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/application_shell.dart';
import 'package:karabakom_studio/app/studio_theme.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

void main() {
  testWidgets('capture R1.2 shell layouts without credentials', (tester) async {
    var sdk = File(Platform.resolvedExecutable).parent;
    while (!Directory(
      '${sdk.path}/bin/cache/artifacts/material_fonts',
    ).existsSync()) {
      if (sdk.path == sdk.parent.path) {
        throw StateError('Flutter SDK fonts unavailable');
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
    tester.view.physicalSize = const Size(1280, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    var service = AuthenticationService()..registryRead = true;
    service.subject = 'Verified subject';
    Future<void> render() async {
      await tester.pumpWidget(
        MaterialApp(
          theme: studioLightTheme,
          supportedLocales: AppLocalizations.supportedLocales,
          localizationsDelegates: const [
            AppLocalizations.delegate,
            GlobalMaterialLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
            GlobalCupertinoLocalizations.delegate,
          ],
          home: RepaintBoundary(
            child: ApplicationShell(
              key: ValueKey(service),
              authenticationService: service,
              onLogout: () async {},
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();
      await tester.runAsync(() async {
        await precacheImage(
          const AssetImage('assets/branding/karabakom-k.png'),
          tester.element(find.byType(Image)),
        );
      });
      await tester.pumpAndSettle();
    }

    Future<void> capture(String name) => expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile('../../../docs/analysis/evidence/r1-2/$name.png'),
    );
    await render();
    expect(find.text('Registry'), findsWidgets);
    for (final label in ['Providers', 'Capabilities', 'Approvals', 'Triage']) {
      expect(find.text(label), findsNothing);
    }
    expect(find.text('Semantic Explorer'), findsOneWidget);
    expect(find.text('Semantic Editor'), findsOneWidget);
    await capture('ordinary-expanded-widget');
    await tester.tap(find.byTooltip('Collapse navigation'));
    await tester.pumpAndSettle();
    await capture('ordinary-collapsed-widget');
    tester.view.physicalSize = const Size(500, 800);
    await tester.pumpAndSettle();
    await capture('ordinary-narrow-widget');
    await tester.tap(find.byIcon(Icons.menu).first);
    await tester.pumpAndSettle();
    expect(find.text('Semantic Explorer'), findsOneWidget);
    expect(find.text('Semantic Editor'), findsOneWidget);
    await capture('ordinary-narrow-drawer-widget');
    await tester.sendKeyEvent(LogicalKeyboardKey.escape);
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('User menu'));
    await tester.pumpAndSettle();
    expect(tester.takeException(), isNull);
    await capture('ordinary-user-menu-widget');
    await tester.sendKeyEvent(LogicalKeyboardKey.escape);
    await tester.pumpAndSettle();
    service.dispose();
    service = AuthenticationService(
      client: MockClient((request) async {
        if (request.url.path == '/api/v1/auth/configuration') {
          return http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        if (request.url.path.endsWith('/login')) {
          return http.Response('{"session":"test-session"}', 200);
        }
        if (request.url.path == '/api/v1/admin/identity-provider') {
          return http.Response(
            '{"revision":"r","bootstrap":true,"readOnly":false,"conflict":false,"status":"notConfigured"}',
            200,
          );
        }
        return http.Response('', 204);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('test-secret');
    tester.view.physicalSize = const Size(1280, 800);
    await render();
    expect(find.text('OIDC Configuration'), findsOneWidget);
    service.dispose();
  }, skip: true); // Historical capture predates R1.3.C navigation.
}
