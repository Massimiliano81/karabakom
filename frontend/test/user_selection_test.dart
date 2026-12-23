// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

import 'studio_fonts.dart';
import 'user_fixture.dart';

void main() {
  testWidgets('older account detail cannot replace a newer selection', (
    tester,
  ) async {
    await tester.runAsync(() => loadStudioFonts(['Roboto', 'Segoe UI']));
    tester.view.physicalSize = const Size(1366, 900);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);
    final requested = <String>[];
    final oldDetail = Completer<http.Response>();
    const secondId = '22222222-2222-2222-2222-222222222222';
    final second = {
      ...ordinary(),
      'id': secondId,
      'displayName': 'Second Person',
    };
    final service = AuthenticationService(
      client: MockClient((request) async {
        switch (request.url.path) {
          case '/api/v1/auth/configuration':
            return http.Response(
              '{"bootstrap":false,"issuer":"https://issuer.example","desktopClient":"studio","scopes":["openid"]}',
              200,
              headers: {'content-type': 'application/json'},
            );
          case '/api/v1/admin/login':
            return http.Response('{"session":"test-session"}', 200);
          case '/api/v1/admin/status':
            return http.Response(
              '{"bootstrap":false,"roles":["ALL"],"permissions":[],"navigationPermissions":["administration"]}',
              200,
            );
          case '/api/v1/admin/identity-provider':
            return http.Response(
              '{"revision":"r","bootstrap":false,"readOnly":false,"conflict":false,"status":"configured"}',
              200,
            );
          case '/api/v1/admin/roles':
            return http.Response('{"roles":[]}', 200);
          case '/api/v1/admin/users':
            return http.Response(
              jsonEncode({
                'users': [ordinary(), second],
                'offset': 0,
                'limit': 20,
                'total': 2,
              }),
              200,
            );
          case '/api/v1/admin/users/$userId':
            requested.add(userId);
            return oldDetail.future;
          case '/api/v1/admin/users/$secondId':
            requested.add(secondId);
            return http.Response(jsonEncode(second), 200);
        }
        return http.Response('', 204);
      }),
    );
    try {
      await service.connect(Uri.parse('https://server.example'));
      await service.signInAsAdministrator('secret');
      await tester.pumpWidget(StudioApp(authenticationService: service));
      await tester.pumpAndSettle();
      await tester.ensureVisible(find.text('Users & Roles'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Users & Roles'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Sample Person'));
      await tester.pump();
      await tester.tap(find.text('Second Person'));
      await tester.pumpAndSettle();
      expect(requested, [userId, secondId]);
      expect(find.text('Second Person'), findsAtLeastNWidgets(2));
      oldDetail.complete(http.Response(jsonEncode(ordinary()), 200));
      await tester.pumpAndSettle();
      expect(find.text('Second Person'), findsAtLeastNWidgets(2));
      expect(find.text('Sample Person'), findsOneWidget);
    } finally {
      await tester.pumpWidget(const SizedBox.shrink());
      service.dispose();
    }
  });
}
