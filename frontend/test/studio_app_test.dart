// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:karabakom_studio/app/application_shell.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

void main() {
  testWidgets('Login starts with English text and Material 3 light theme', (
    tester,
  ) async {
    await tester.pumpWidget(const StudioApp());
    await tester.pumpAndSettle();

    expect(find.text('Karabakom'), findsOneWidget);
    final logo = tester.widget<Image>(find.byType(Image));
    expect(
      (logo.image as AssetImage).assetName,
      'assets/branding/karabakom-k.png',
    );
    expect(tester.takeException(), isNull);
    final app = tester.widget<MaterialApp>(find.byType(MaterialApp));
    expect(app.supportedLocales, const [Locale('en')]);
    expect(app.theme!.useMaterial3, isTrue);
    expect(app.theme!.brightness, Brightness.light);
  });

  testWidgets(
    'SSO stays available when expanded, bootstrap opens local administration',
    (tester) async {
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
      expect(find.text('Choose how to access Karabakom.'), findsOneWidget);
      expect(find.text('Sign in with SSO'), findsOneWidget);
      expect(find.byType(TextField), findsNothing);
      await tester.tap(find.text('Local Administrator'));
      await tester.pumpAndSettle();
      expect(find.text('Administrator secret'), findsOneWidget);
      expect(find.text('Sign in with SSO'), findsOneWidget);
      await tester.pumpWidget(const SizedBox.shrink());
      service.dispose();

      final bootstrap = AuthenticationService(
        client: MockClient(
          (request) async => http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          ),
        ),
      );
      await bootstrap.connect(Uri.parse('https://server.example'));
      await tester.pumpWidget(StudioApp(authenticationService: bootstrap));
      await tester.pumpAndSettle();
      expect(find.text('Sign in with SSO'), findsNothing);
      expect(
        find.textContaining('requires initial Identity Provider configuration'),
        findsOneWidget,
      );
      bootstrap.dispose();
    },
  );

  testWidgets('administrator sees only administration and can sign out', (
    tester,
  ) async {
    final service = AuthenticationService(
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
        if (request.url.path == '/api/v1/admin/status') {
          return http.Response(
            '{"bootstrap":true,"permissions":[],"navigationPermissions":["installation"]}',
            200,
          );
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
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pumpAndSettle();
    expect(find.text('Identity Provider'), findsWidgets);
    expect(find.text('Users & Roles'), findsNothing);
    expect(find.text('Registry'), findsNothing);
    expect(find.text('OIDC Configuration'), findsOneWidget);
    await tester.tap(find.byTooltip('User menu'));
    await tester.pumpAndSettle();
    expect(find.text('Local administrator'), findsOneWidget);
    await tester.tap(find.text('Sign out'));
    await tester.pumpAndSettle();
    expect(find.text('Administrator secret'), findsOneWidget);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets('missing Registry grant exposes no semantic navigation', (
    tester,
  ) async {
    const label =
        'verified-very-long-username-for-the-authenticated-account-without-a-registry-grant';
    final service = AuthenticationService()..subject = label;
    tester.view.physicalSize = const Size(1366, 768);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetDevicePixelRatio);
    addTearDown(tester.view.resetPhysicalSize);
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: const [
          AppLocalizations.delegate,
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        home: ApplicationShell(
          authenticationService: service,
          onLogout: () async {},
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('No available destinations'), findsOneWidget);
    expect(find.byIcon(Icons.domain_outlined), findsNothing);
    expect(find.text(label), findsOneWidget);
    expect(find.text('VV'), findsOneWidget);
    tester.view.physicalSize = const Size(320, 640);
    await tester.pumpAndSettle();
    expect(find.text(label), findsNothing);
    for (final tooltip in ['Interface language', 'User menu']) {
      final target = tester.getSize(find.byTooltip(tooltip));
      expect(target.width, greaterThanOrEqualTo(48));
      expect(target.height, greaterThanOrEqualTo(48));
    }
    await tester.tap(find.byTooltip('User menu'));
    await tester.pumpAndSettle();
    expect(find.text(label), findsOneWidget);
    expect(find.text('Sign out'), findsOneWidget);
    expect(find.text('Registry'), findsNothing);
    expect(find.text('Identity Provider'), findsNothing);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets('invalidated administrator session removes the shell', (
    tester,
  ) async {
    final service = AuthenticationService(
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
        if (request.url.path == '/api/v1/admin/status') {
          return http.Response(
            '{"bootstrap":true,"permissions":[],"navigationPermissions":["installation"]}',
            200,
          );
        }
        if (request.url.path == '/api/v1/admin/identity-provider') {
          return http.Response(
            '{"revision":"r","bootstrap":true,"readOnly":false,"conflict":false,"status":"notConfigured"}',
            200,
          );
        }
        return http.Response('', 401);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('test-secret');
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pumpAndSettle();
    expect(find.text('Identity Provider'), findsWidgets);
    await service.checkAdministrator();
    await tester.pumpAndSettle();
    expect(find.text('Identity Provider'), findsNothing);
    expect(find.text('Your session expired. Sign in again.'), findsOneWidget);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets('scaled narrow shell retains drawer and keyboard focus', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(500, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final service = AuthenticationService()
      ..subject = 'verified-subject'
      ..registryRead = true
      ..accountState = 'ACTIVE';
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: const [
          AppLocalizations.delegate,
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        home: MediaQuery(
          data: const MediaQueryData(textScaler: TextScaler.linear(2)),
          child: ApplicationShell(
            authenticationService: service,
            onLogout: () async {},
          ),
        ),
      ),
    );
    await tester.pump(const Duration(milliseconds: 300));
    expect(tester.takeException(), isNull);
    await tester.tap(find.byIcon(Icons.menu).first);
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 300));
    expect(find.text('Semantic Explorer'), findsOneWidget);
    expect(
      tester.getTopLeft(find.text('Semantic Editor')).dy,
      lessThan(tester.getTopLeft(find.text('Semantic Explorer')).dy),
    );
    await tester.scrollUntilVisible(
      find.text('Playground'),
      200,
      scrollable: find.descendant(
        of: find.byType(Drawer),
        matching: find.byType(Scrollable),
      ),
    );
    expect(find.text('Playground'), findsOneWidget);
    await tester.sendKeyEvent(LogicalKeyboardKey.escape);
    await tester.pump(const Duration(milliseconds: 300));
    await tester.sendKeyEvent(LogicalKeyboardKey.tab);
    expect(FocusManager.instance.primaryFocus, isNotNull);
    await tester.sendKeyDownEvent(LogicalKeyboardKey.shiftLeft);
    await tester.sendKeyEvent(LogicalKeyboardKey.tab);
    await tester.sendKeyUpEvent(LogicalKeyboardKey.shiftLeft);
    expect(tester.takeException(), isNull);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });
}
