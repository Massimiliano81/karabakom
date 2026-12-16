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
  testWidgets('capture Identity Provider workspace without credentials', (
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
    final service = AuthenticationService(
      client: MockClient((request) async {
        if (request.url.path == '/api/v1/auth/configuration') {
          return http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        if (request.url.path == '/api/v1/admin/login') {
          return http.Response('{"session":"temporary"}', 200);
        }
        if (request.url.path == '/api/v1/admin/identity-provider') {
          return http.Response(
            '{"revision":"preview","bootstrap":true,"readOnly":false,"conflict":false,"pendingActivation":false,"status":"notConfigured"}',
            200,
          );
        }
        return http.Response('', 204);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('example');
    Future<void> render(Size size) async {
      tester.view.physicalSize = size;
      tester.view.devicePixelRatio = 1;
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
      await tester.runAsync(() async {
        await precacheImage(
          const AssetImage('assets/branding/karabakom-k.png'),
          tester.element(find.byType(Image)),
        );
      });
      await tester.pumpAndSettle();
    }

    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await render(const Size(1440, 1000));
    expect(find.text('OIDC Configuration'), findsOneWidget);
    expect(tester.takeException(), isNull);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../../docs/analysis/evidence/r1-10-a-3/identity-provider-wide.png',
      ),
    );
    await render(const Size(650, 1000));
    expect(tester.takeException(), isNull);
    await expectLater(
      find.byType(MaterialApp),
      matchesGoldenFile(
        '../../../docs/analysis/evidence/r1-10-a-3/identity-provider-narrow.png',
      ),
    );
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  }, skip: true); // Historical capture predates R1.3.C navigation.
}
