// SPDX-License-Identifier: Apache-2.0
import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:package_info_plus/package_info_plus.dart';

void main() {
  testWidgets(
    'capture R1.5 compact Login states',
    (tester) async {
      PackageInfo.setMockInitialValues(
        appName: 'Karabakom Studio',
        packageName: 'karabakom_studio',
        version: '1.0.0',
        buildNumber: '1',
        buildSignature: '',
      );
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
      tester.binding.platformDispatcher.accessibilityFeaturesTestValue =
          const FakeAccessibilityFeatures(disableAnimations: true);
      addTearDown(
        tester.binding.platformDispatcher.clearAccessibilityFeaturesTestValue,
      );
      tester.view.physicalSize = const Size(1280, 800);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);
      final service = AuthenticationService(
        client: MockClient(
          (request) async => http.Response(
            '{"bootstrap":false,"issuer":"https://issuer.example","desktopClient":"studio-desktop","scopes":["openid"]}',
            200,
            headers: {'content-type': 'application/json'},
          ),
        ),
      );
      await service.connect(Uri.parse('https://server.example'));
      await tester.pumpWidget(StudioApp(authenticationService: service));
      await tester.pumpAndSettle();
      await tester.runAsync(() async {
        await precacheImage(
          const AssetImage('assets/branding/karabakom-k.png'),
          tester.element(find.byType(Image)),
        );
      });
      await tester.pumpAndSettle();
      await expectLater(
        find.byType(RepaintBoundary).first,
        matchesGoldenFile(
          '../../../docs/analysis/evidence/r1-5/login/goldens/login-sso-desktop.png',
        ),
      );
      await tester.tap(find.text('Local Administrator'));
      await tester.pumpAndSettle();
      await expectLater(
        find.byType(RepaintBoundary).first,
        matchesGoldenFile(
          '../../../docs/analysis/evidence/r1-5/login/goldens/login-administrator-desktop.png',
        ),
      );
      tester.view.physicalSize = const Size(390, 800);
      await tester.pumpAndSettle();
      await expectLater(
        find.byType(RepaintBoundary).first,
        matchesGoldenFile(
          '../../../docs/analysis/evidence/r1-5/login/goldens/login-administrator-narrow.png',
        ),
      );
      service.dispose();
    },
    variant: TargetPlatformVariant.only(TargetPlatform.windows),
  );
}
