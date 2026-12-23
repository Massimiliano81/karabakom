// SPDX-License-Identifier: Apache-2.0

import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/application_shell.dart';
import 'package:karabakom_studio/app/studio_theme.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

import 'studio_fonts.dart';

void main() {
  testWidgets('pending and disabled accounts have no protected navigation', (
    tester,
  ) async {
    await tester.runAsync(() => loadStudioFonts(['Roboto', 'Segoe UI']));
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
      matchesGoldenFile('goldens/pending-access-narrow.png'),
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
}
