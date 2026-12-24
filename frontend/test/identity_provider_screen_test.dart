// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/identity_provider_screen.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';

const candidate = {
  'providerName': '',
  'issuer': 'https://id.example/oidc',
  'audience': 'studio',
  'webClient': '',
  'desktopClient': 'desktop',
  'requiredScopes': ['openid', 'profile'],
  'jwksFile': 'public.json',
};

void main() {
  Future<AuthenticationService> signedIn(
    Future<http.Response> Function(http.Request) handler,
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
        if (request.url.path == '/api/v1/admin/login') {
          return http.Response('{"session":"session"}', 200);
        }
        if (request.url.path == '/api/v1/admin/status') {
          return http.Response(
            '{"bootstrap":true,"permissions":[],"navigationPermissions":["installation"]}',
            200,
          );
        }
        return handler(request);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('secret');
    return service;
  }

  Future<void> show(
    WidgetTester tester,
    AuthenticationService service, {
    double width = 1400,
    double textScale = 1,
  }) async {
    tester.view.physicalSize = Size(width, 1000);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    await tester.pumpWidget(
      MaterialApp(
        builder: (context, child) => MediaQuery(
          data: MediaQuery.of(
            context,
          ).copyWith(textScaler: TextScaler.linear(textScale)),
          child: child!,
        ),
        localizationsDelegates: const [
          AppLocalizations.delegate,
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        home: Scaffold(
          body: SingleChildScrollView(
            child: IdentityProviderScreen(authenticationService: service),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets(
    'loads authoritative state and serializes exact test and save requests',
    (tester) async {
      final requests = <http.Request>[];
      var pending = false;
      final service = await signedIn((request) async {
        requests.add(request);
        if (request.method == 'GET') {
          return http.Response(
            jsonEncode({
              'revision': 'a' * 64,
              'bootstrap': true,
              'readOnly': false,
              'conflict': false,
              'status': pending ? 'restartRequired' : 'notConfigured',
              'pendingActivation': pending,
              if (pending) 'pending': candidate,
            }),
            200,
          );
        }
        if (request.url.path.endsWith('/test')) {
          return http.Response(
            jsonEncode({
              'configuration': {
                'status': 'passed',
                'message': 'Schema accepted',
              },
              'verificationKeys': {'status': 'passed', 'message': 'Keys valid'},
              'discovery': {
                'status': 'failed',
                'message': 'Issuer host is not allowed for discovery testing',
              },
              'tokenProfile': {'status': 'notVerified', 'message': 'No token'},
              'clientRegistration': {
                'status': 'notVerified',
                'message': 'No client test',
              },
              'disposition': 'failed',
            }),
            200,
          );
        }
        if (request.url.path.endsWith('/save')) {
          pending = true;
          return http.Response('{}', 200);
        }
        return http.Response('', 404);
      });
      await show(tester, service);
      final fields = find.byType(TextFormField);
      expect(fields, findsNWidgets(7));
      for (var i = 0; i < 7; i++) {
        await tester.enterText(
          fields.at(i),
          i == 5 ? 'openid profile' : '${candidate.values.elementAt(i)}',
        );
      }
      // Replace the array's string representation with the exact scopes input.
      await tester.enterText(fields.at(5), 'openid profile');
      await tester.tap(find.text('Test Configuration'));
      await tester.pumpAndSettle();
      final test = requests.lastWhere((r) => r.url.path.endsWith('/test'));
      expect(jsonDecode(test.body), {'candidate': candidate});
      expect(test.headers['Authorization'], 'Bearer session');
      expect(find.textContaining('not verified'), findsNWidgets(2));
      expect(find.textContaining('oidc-test-hosts'), findsWidgets);
      expect(find.textContaining('id.example:443'), findsOneWidget);
      await tester.tap(find.text('Save Configuration'));
      await tester.pumpAndSettle();
      final save = requests.lastWhere((r) => r.url.path.endsWith('/save'));
      expect(jsonDecode(save.body), {
        'revision': 'a' * 64,
        'candidate': candidate,
      });
      expect(find.textContaining('Pending activation'), findsOneWidget);
      await tester.pumpWidget(const SizedBox.shrink());
      service.dispose();
    },
  );

  testWidgets(
    'writable bootstrap allows public key import despite invalid key status',
    (tester) async {
      final requests = <http.Request>[];
      final service = await signedIn((request) async {
        requests.add(request);
        if (request.method == 'GET') {
          return http.Response(
            jsonEncode({
              'revision': 'a' * 64,
              'bootstrap': true,
              'readOnly': false,
              'status': 'configurationInvalid',
              'mcpBlockers': ['RUNTIME_DISABLED', 'TDB2_NOT_CONFIGURED'],
              'verificationKeys': {
                'status': 'failed',
                'message': 'Missing keys',
              },
            }),
            200,
          );
        }
        if (request.url.path.endsWith('/keys')) {
          if (request.body.contains('invalid')) return http.Response('{}', 400);
          return http.Response('{"status":"passed","keyIds":["key-1"]}', 200);
        }
        return http.Response('', 404);
      });
      await show(tester, service, width: 650);
      await tester.enterText(find.byType(TextFormField).first, 'Manufacturing Identity');
      expect(find.text('public-keys.json'), findsOneWidget);
      await tester.ensureVisible(find.text('Import public JWKS JSON'));
      await tester.tap(find.text('Import public JWKS JSON'));
      await tester.pumpAndSettle();
      await tester.enterText(find.byType(TextField).last, '{"keys":[]}');
      await tester.tap(find.text('Import'));
      await tester.pumpAndSettle();
      expect(
        jsonDecode(
          requests.firstWhere((r) => r.url.path.endsWith('/keys')).body,
        ),
        {'publicJwks': '{"keys":[]}', 'revision': 'a' * 64},
      );
      expect(find.text('Manufacturing Identity'), findsOneWidget);
      expect(find.text('public-keys.json'), findsOneWidget);
      expect(find.textContaining('TDB2 persistence'), findsOneWidget);
      for (final cancel in [true, false]) {
        await tester.ensureVisible(find.text('Import public JWKS JSON'));
        await tester.tap(find.text('Import public JWKS JSON'));
        await tester.pumpAndSettle();
        if (!cancel) {
          await tester.enterText(find.byType(TextField).last, 'invalid');
        }
        await tester.tap(find.text(cancel ? 'Cancel' : 'Import'));
        await tester.pumpAndSettle();
        expect(find.text('Manufacturing Identity'), findsOneWidget);
        expect(find.text('public-keys.json'), findsOneWidget);
      }
      expect(requests.where((r) => r.url.path.endsWith('/keys')), hasLength(2));
      expect(find.textContaining('key-1'), findsOneWidget);
      await tester.pumpWidget(const SizedBox.shrink());
      service.dispose();
    },
  );

  testWidgets('logout discards an active configuration response', (
    tester,
  ) async {
    final pending = Completer<http.Response>();
    final service = await signedIn((request) async {
      if (request.method == 'GET') return pending.future;
      return http.Response('', 204);
    });
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: const [
          AppLocalizations.delegate,
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        home: IdentityProviderScreen(authenticationService: service),
      ),
    );
    await tester.pump();
    await service.logout();
    pending.complete(
      http.Response('{"revision":"stale","status":"configured"}', 200),
    );
    await tester.pump();
    expect(find.textContaining('stale'), findsNothing);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets(
    'configured read-only state shows locked identity and disables save',
    (tester) async {
      final service = await signedIn(
        (request) async => http.Response(
          jsonEncode({
            'revision': 'a' * 64,
            'bootstrap': false,
            'readOnly': true,
            'status': 'readOnly',
            'runtime': candidate,
            'persisted': candidate,
            'verificationKeys': {
              'status': 'passed',
              'message': 'Keys valid',
              'keyIds': ['key-1'],
            },
          }),
          200,
        ),
      );
      await show(tester, service);
      expect(find.textContaining('read-only'), findsWidgets);
      expect(find.textContaining('key-1'), findsOneWidget);
      expect(
        tester
            .widget<TextField>(
              find.descendant(
                of: find.byType(TextFormField).at(1),
                matching: find.byType(TextField),
              ),
            )
            .readOnly,
        isTrue,
      );
      expect(
        tester
            .widget<FilledButton>(
              find.widgetWithText(FilledButton, 'Save Configuration'),
            )
            .onPressed,
        isNull,
      );
      await tester.pumpWidget(const SizedBox.shrink());
      service.dispose();
    },
  );

  test(
    'administrative generation failure expires the session immediately',
    () async {
      final service = await signedIn((request) async => http.Response('', 503));
      await expectLater(
        service.administratorRequest('GET', '/api/v1/admin/identity-provider'),
        throwsA(
          isA<AuthenticationException>().having(
            (e) => e.reason,
            'reason',
            AuthFailure.expired,
          ),
        ),
      );
      expect(service.administrator, isFalse);
      service.dispose();
    },
  );

  testWidgets('conflict prevents staging and a failed load is recoverable', (
    tester,
  ) async {
    var failed = true;
    final service = await signedIn((request) async {
      if (request.url.path == '/api/v1/admin/check') {
        return http.Response('', 204);
      }
      if (failed) return http.Response('', 500);
      return http.Response(
        jsonEncode({
          'revision': 'a' * 64,
          'bootstrap': true,
          'readOnly': false,
          'conflict': true,
          'status': 'configurationInvalid',
        }),
        200,
      );
    });
    await show(tester, service);
    expect(find.textContaining('Server request failed'), findsOneWidget);
    expect(service.administrator, isTrue);
    failed = false;
    await tester.tap(find.text('Retry'));
    await tester.pumpAndSettle();
    expect(
      find.textContaining('conflicts with authoritative YAML'),
      findsOneWidget,
    );
    expect(
      tester
          .widget<FilledButton>(
            find.widgetWithText(FilledButton, 'Save Configuration'),
          )
          .onPressed,
      isNull,
    );
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });

  testWidgets('narrow scaled form remains accessible by keyboard', (
    tester,
  ) async {
    final service = await signedIn(
      (request) async => http.Response(
        jsonEncode({
          'revision': 'a' * 64,
          'bootstrap': true,
          'readOnly': false,
          'status': 'notConfigured',
        }),
        200,
      ),
    );
    await show(tester, service, width: 650, textScale: 1.8);
    expect(tester.takeException(), isNull);
    expect(find.byType(TextFormField), findsNWidgets(7));
    await tester.sendKeyEvent(LogicalKeyboardKey.tab);
    expect(FocusManager.instance.primaryFocus, isNotNull);
    await tester.ensureVisible(find.byType(TextFormField).last);
    expect(tester.takeException(), isNull);
    await tester.pumpWidget(const SizedBox.shrink());
    service.dispose();
  });
}
