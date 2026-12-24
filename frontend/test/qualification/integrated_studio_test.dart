// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/app/application_shell.dart';
import 'package:karabakom_studio/app/studio_app.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

void main() {
  testWidgets('Registry to Discovery to Statistics, then session expiry', (
    t,
  ) async {
    t.view.physicalSize = const Size(1600, 900);
    t.view.devicePixelRatio = 1;
    addTearDown(t.view.resetPhysicalSize);
    addTearDown(t.view.resetDevicePixelRatio);
    final searches = <Object?>[];
    final periods = <int>[];
    final unexpected = <String>[];
    final auth = AuthenticationService(
      client: MockClient((r) async {
        switch (r.url.path) {
          case '/api/v1/auth/configuration':
            return http.Response(
              '{"bootstrap":true}',
              200,
              headers: {'content-type': 'application/json'},
            );
          case '/api/v1/admin/login':
            return http.Response('{"session":"test-session"}', 200);
          case '/api/v1/admin/status':
            return http.Response(
              '{"bootstrap":false,"permissions":["discovery:read"],"roles":["ALL"],"navigationPermissions":["registry","discovery"]}',
              200,
            );
          case '/api/v1/registry/providers/search-light':
            return http.Response(
              '{"composition":{"installedSectors":["MANUFACTURING"]},"items":[],"nextCursor":null}',
              200,
            );
          case '/api/v1/discovery/choices':
            return http.Response(
              '{"composition":"current","snapshot":"one","maxResults":5,"outputs":{"urn:track":"Shipment status"},"inputs":{}}',
              200,
            );
          case '/api/v1/discovery/search':
            searches.add(jsonDecode(r.body));
            return http.Response(
              '{"composition":"current","snapshot":"one","compatible":[{"provider":"Transport API"}],"conditional":[],"rejected":[],"truncated":false}',
              200,
            );
          case '/api/v1/discovery/statistics':
            final hours = jsonDecode(r.body)['hours'] as int;
            periods.add(hours);
            if (hours == 168) return http.Response('', 401);
            const start = 1797000000000;
            Map<String, int> point(int i) => {
              'start': start + i * 3600000,
              'count': 0,
            };
            return http.Response(
              jsonEncode({
                'from': start,
                'until': start + 24 * 3600000,
                'incomplete': false,
                'limited': false,
                'all': {
                  'label': '',
                  'total': point(0),
                  'points': List.generate(24, point),
                },
                'top': [],
              }),
              200,
            );
          default:
            unexpected.add(r.url.path);
            return http.Response('', 404);
        }
      }),
    );
    addTearDown(auth.dispose);
    await auth.connect(Uri.parse('https://studio.example'));
    await auth.signInAsAdministrator('secret');
    await t.pumpWidget(StudioApp(authenticationService: auth));
    await t.pumpAndSettle();
    Future<void> tap(String label) async {
      await t.tap(find.text(label).last);
      await t.pumpAndSettle();
    }

    expect(find.text('Providers'), findsOneWidget);
    await tap('Discovery Lab');
    await tap('Choose a result');
    await tap('Shipment status');
    expect(searches, isEmpty);
    await tap('Find services');
    expect(searches, [
      {
        'composition': 'current',
        'outputs': [
          {'meaning': 'urn:track'},
        ],
        'maxResults': 5,
      },
    ]);
    expect(find.text('Transport API'), findsOneWidget);
    await tap('Statistics');
    expect(periods, [24]);
    await t.tap(find.byIcon(Icons.language));
    await t.pumpAndSettle();
    await tap('Italiano');
    expect(find.text('Statistiche'), findsWidgets);
    await tap('7 giorni');
    expect(periods, [24, 168]);
    expect(auth.authenticated, isFalse);
    expect(find.byType(ApplicationShell), findsNothing);
    expect(find.text('Statistiche'), findsNothing);
    expect(find.text('Transport API'), findsNothing);
    expect(unexpected, isEmpty);
  });
}
