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

class _Consumer extends AuthenticationService {
  @override
  bool get canDiscover => true;

  @override
  Future<http.Response> discoveryChoices() async => http.Response('{}', 403);
}

void main() {
  testWidgets('discovery-only navigation has a single direct destination', (
    tester,
  ) async {
    final auth = _Consumer()..accountState = 'ACTIVE';
    addTearDown(auth.dispose);
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        home: ApplicationShell(
          authenticationService: auth,
          onLogout: () async {},
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.byTooltip('Discovery Lab'), findsOneWidget);
    for (final name in [
      'Registry',
      'Playground',
      'Tools',
      'Semantic Editor',
      'Statistics',
      'Administration',
    ]) {
      expect(find.byTooltip(name), findsNothing);
    }
  });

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
    expect(app.locale, const Locale('en'));
    expect(app.supportedLocales, const [Locale('en'), Locale('it')]);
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
    expect(find.text('Artificial Intelligence'), findsNothing);
    expect(find.text('Registry'), findsNothing);
    expect(find.text('OIDC Configuration'), findsOneWidget);
    expect(find.text('Audit Trail'), findsNothing);
    expect(find.text('Policies'), findsNothing);
    expect(find.text('Tools'), findsNothing);
    expect(find.text('No assigned operations'), findsOneWidget);
    await tester.enterText(find.byType(TextFormField).first, 'Draft issuer');
    await tester.pumpAndSettle();
    for (final action in ['Cancel', 'Discard changes']) {
      await tester.tap(find.byTooltip('User menu'));
      await tester.pumpAndSettle();
      expect(find.text('Local administrator'), findsOneWidget);
      await tester.tap(find.text('Sign out'));
      await tester.pumpAndSettle();
      expect(find.text('Discard unsaved changes?'), findsOneWidget);
      await tester.tap(find.text(action));
      await tester.pumpAndSettle();
      if (action == 'Cancel') {
        expect(find.text('Draft issuer'), findsOneWidget);
      }
    }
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
    expect(find.text('Tools'), findsNothing);
    expect(find.text('Semantic Editor'), findsNothing);
    expect(find.text('Artificial Intelligence'), findsNothing);
    expect(find.byIcon(Icons.domain_outlined), findsNothing);
    expect(find.text(label), findsNothing);
    expect(find.text('Authenticated user'), findsOneWidget);
    expect(find.text('AU'), findsOneWidget);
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
    expect(find.text(label), findsNothing);
    expect(find.text('Authenticated user'), findsOneWidget);
    expect(find.text('Sign out'), findsOneWidget);
    expect(find.text('Registry'), findsNothing);
    expect(find.text('Identity Provider'), findsNothing);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets('AI Providers opens only after bootstrap and disappears on expiry', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1440, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetDevicePixelRatio);
    addTearDown(tester.view.resetPhysicalSize);
    var reads = 0;
    final service = AuthenticationService(
      client: MockClient((request) async {
        switch (request.url.path) {
          case '/api/v1/auth/configuration':
            return http.Response(
              '{"bootstrap":true}',
              200,
              headers: {'content-type': 'application/json'},
            );
          case '/api/v1/admin/login':
            return http.Response('{"session":"synthetic"}', 200);
          case '/api/v1/admin/status':
            return http.Response(
              '{"bootstrap":false,"navigationPermissions":["administration"]}',
              200,
            );
          case '/api/v1/admin/identity-provider':
            return http.Response(
              '{"revision":"r","bootstrap":false,"readOnly":true,"conflict":false,"status":"notConfigured"}',
              200,
            );
          case '/api/v1/admin/ai-providers':
            reads++;
            return http.Response(
              '{"revision":1,"generation":0,"items":[],"total":0}',
              200,
              headers: {'etag': '"1"'},
            );
          case '/api/v1/admin/ai-providers/presets':
            reads++;
            return http.Response(
              '{"revision":1,"items":[{"id":"openai","label":"OpenAI","base":"https://api.openai.com/v1","implemented":true,"discovery":true,"auth":"bearer","protocol":"chat","cap":"max_completion_tokens"}]}',
              200,
              headers: {'etag': '"1"'},
            );
          case '/api/v1/admin/check':
            return http.Response('', 401);
          default:
            if (request.url.path.startsWith('/api/v1/admin/ai-providers')) {
              reads++;
            }
            return http.Response('{"code":"unavailable"}', 503);
        }
      }),
    );
    await service.connect(Uri.parse('https://studio.example'));
    await service.signInAsAdministrator('synthetic');
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pumpAndSettle();
    expect(find.text('Permissions unavailable'), findsOneWidget);
    expect(reads, 0);
    await tester.ensureVisible(find.text('Artificial Intelligence'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Artificial Intelligence'));
    await tester.pumpAndSettle();
    expect(reads, 2);
    for (final size in const [
      Size(1920, 1080),
      Size(1440, 900),
      Size(1024, 768),
      Size(820, 1080),
      Size(390, 844),
    ]) {
      tester.view.physicalSize = size;
      await tester.pumpAndSettle();
      expect(find.text('No saved configurations.'), findsOneWidget);
      expect(tester.takeException(), isNull);
    }
    await service.checkAdministrator();
    await tester.pumpAndSettle();
    expect(find.text('Artificial Intelligence'), findsNothing);
    expect(find.text('Your session expired. Sign in again.'), findsOneWidget);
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
    expect(find.text('Semantic Explorer'), findsNothing);
    expect(
      tester.getTopLeft(find.text('Semantic Editor')).dy,
      lessThan(tester.getTopLeft(find.text('Semantic Quality')).dy),
    );
    await tester.scrollUntilVisible(
      find.text('Semantic Quality'),
      200,
      scrollable: find.descendant(
        of: find.byType(Drawer),
        matching: find.byType(Scrollable),
      ),
    );
    expect(find.text('Semantic Quality'), findsOneWidget);
    expect(find.text('Statistics'), findsNothing);
    expect(find.text('Discovery Lab'), findsNothing);
    expect(find.text('SPARQL Console'), findsNothing);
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
