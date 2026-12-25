// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

void main() {
  testWidgets('Italian can be selected before login and survives a reset', (
    tester,
  ) async {
    final service = AuthenticationService();
    addTearDown(service.dispose);
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Interface language'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Italiano').last);
    await tester.pumpAndSettle();
    expect(find.text('Connettiti a un server Karabakom'), findsOneWidget);
    service.clear();
    await tester.pumpAndSettle();
    expect(find.text('Connetti'), findsOneWidget);
    await tester.tap(find.byTooltip('Lingua dell’interfaccia'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('English').last);
    await tester.pumpAndSettle();
    expect(find.text('Connect'), findsOneWidget);
  });

  testWidgets('Studio bundles the default font for offline login', (_) async {
    final manifest =
        jsonDecode(await rootBundle.loadString('FontManifest.json')) as List;
    final roboto = manifest.singleWhere((row) => row['family'] == 'Roboto');
    final faces = roboto['fonts'] as List;
    expect(
      faces.map((face) => face['weight'] ?? 400),
      containsAll([400, 500, 700]),
    );
    for (final face in faces) {
      final font = await rootBundle.load(face['asset'] as String);
      expect(font.lengthInBytes, greaterThan(0));
    }
    expect(
      await rootBundle.loadString('assets/fonts/Roboto_LICENSE.txt'),
      contains('Apache License'),
    );
  });

  testWidgets('pulses pause for inactivity, reduced motion and disposal', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(1280, 800);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    final binding = tester.binding;
    addTearDown(binding.platformDispatcher.clearAccessibilityFeaturesTestValue);
    binding.handleAppLifecycleStateChanged(AppLifecycleState.resumed);
    await tester.pumpWidget(const StudioApp());
    await tester.pump();
    expect(binding.transientCallbackCount, greaterThan(0));
    binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    await tester.pumpAndSettle();
    expect(binding.transientCallbackCount, 0);
    binding.handleAppLifecycleStateChanged(AppLifecycleState.resumed);
    await tester.pump();
    expect(binding.transientCallbackCount, greaterThan(0));
    binding.platformDispatcher.accessibilityFeaturesTestValue =
        const FakeAccessibilityFeatures(disableAnimations: true);
    await tester.pumpAndSettle();
    expect(binding.transientCallbackCount, 0);
    binding.platformDispatcher.clearAccessibilityFeaturesTestValue();
    await tester.pump();
    expect(binding.transientCallbackCount, greaterThan(0));
    await tester.pumpWidget(const SizedBox.shrink());
    expect(binding.transientCallbackCount, 0);
    expect(tester.takeException(), isNull);
  });

  testWidgets(
    'server retry, local only, pending and rejected secret, server change',
    (tester) async {
      final reply = Completer<http.Response>();
      var connections = 0;
      final service = AuthenticationService(
        client: MockClient((request) async {
          if (request.method == 'POST') return reply.future;
          if (connections++ == 0) return http.Response('', 503);
          return http.Response(
            '{"bootstrap":false,"issuer":"https://issuer.example"}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }),
      );
      addTearDown(service.dispose);
      await tester.pumpWidget(StudioApp(authenticationService: service));
      await tester.enterText(find.byType(TextField), 'https://server.example');
      await tester.tap(find.text('Connect'));
      await tester.pumpAndSettle();
      expect(
        find.text('The server is unavailable or incompatible.'),
        findsOneWidget,
      );
      await tester.tap(find.text('Connect'));
      await tester.pumpAndSettle();
      expect(find.text('Sign in with SSO'), findsNothing);
      expect(
        find.text('SSO is not configured for this installation.'),
        findsOneWidget,
      );
      await tester.tap(find.byTooltip('Show secret'));
      await tester.enterText(find.byType(TextField), 'invalid');
      await tester.testTextInput.receiveAction(TextInputAction.done);
      await tester.pump();
      expect(find.text('Signing in…'), findsOneWidget);
      expect(find.byType(LinearProgressIndicator), findsOneWidget);
      reply.complete(http.Response('', 401));
      await tester.pumpAndSettle();
      expect(find.text('The administrator secret is invalid.'), findsOneWidget);
      expect(
        tester.widget<TextField>(find.byType(TextField)).obscureText,
        isTrue,
      );
      expect(find.text('invalid'), findsNothing);
      await tester.ensureVisible(find.text('Change server'));
      await tester.tap(find.text('Change server'));
      await tester.pumpAndSettle();
      expect(find.text('https://server.example'), findsOneWidget);
      expect(find.text('The administrator secret is invalid.'), findsNothing);
    },
  );

  testWidgets('keyboard, language and expanded login at 200 percent', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 600);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    final service = AuthenticationService()
      ..configuration = const AuthenticationConfiguration(
        false,
        null,
        'desktop',
        ['openid'],
      );
    addTearDown(service.dispose);
    await tester.pumpWidget(StudioApp(authenticationService: service));
    await tester.pumpAndSettle();
    await tester.sendKeyEvent(LogicalKeyboardKey.tab);
    await tester.sendKeyEvent(LogicalKeyboardKey.enter);
    await tester.pumpAndSettle();
    expect(find.text('English'), findsNWidgets(2));
    await tester.tap(find.text('English').last);
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.text('Local Administrator'));
    await tester.tap(find.text('Local Administrator'));
    await tester.pumpAndSettle();
    await tester.ensureVisible(find.byType(TextField));
    expect(find.byType(TextField).hitTestable(), findsOneWidget);
    expect(tester.takeException(), isNull);
  });
}
