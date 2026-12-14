// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

void main() {
  testWidgets('Login starts with English text and Material 3 light theme', (
    tester,
  ) async {
    await tester.pumpWidget(const StudioApp());
    await tester.pumpAndSettle();

    expect(find.text('Karabakom Studio'), findsOneWidget);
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
    'ordinary users see SSO only, bootstrap opens local administration',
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
      expect(find.text('Semantic Discovery for agentic AI'), findsOneWidget);
      expect(find.text('Sign in with SSO'), findsOneWidget);
      expect(find.byType(TextField), findsNothing);
      await tester.tap(find.text('Local administrator'));
      await tester.pumpAndSettle();
      expect(find.text('Administrator secret'), findsOneWidget);
      expect(find.text('Sign in with SSO'), findsNothing);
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
}
