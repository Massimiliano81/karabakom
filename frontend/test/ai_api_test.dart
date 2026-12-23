// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/ai/api.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

void main() {
  late AuthenticationService service;
  late AdministratorAiApi api;
  final calls = <http.Request>[];
  late Future<http.Response> Function() reply;
  setUp(() async {
    calls.clear();
    service = AuthenticationService(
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
          case '/api/v1/admin/logout':
            return http.Response('', 204);
          default:
            calls.add(request);
            return reply();
        }
      }),
    );
    reply = () async => http.Response('', 204, headers: {'etag': '"9"'});
    await service.connect(Uri.parse('https://studio.example'));
    await service.signInAsAdministrator('synthetic');
    api = AdministratorAiApi(service);
  });
  tearDown(() => service.dispose());

  final denied = throwsA(
    isA<AiFailure>().having((e) => e.status, 'status', 403),
  );
  test(
    'direct AI requests require local post-bootstrap administration',
    () async {
      await expectLater(api.request('GET', '/../status'), denied);
      await expectLater(api.request('POST', ''), denied);
      service.administratorBootstrap = true;
      await expectLater(api.request('GET', ''), denied);
      service.administratorBootstrap = false;
      service.administratorNavigation.clear();
      await expectLater(api.request('GET', '/presets'), denied);
      service.administratorNavigation.add('administration');
      service.administrator = false;
      for (final role in ['Reviewer', 'Steward', 'SSO']) {
        service.effectivePermissions = {role};
        await expectLater(api.request('GET', '/audit'), denied);
        await expectLater(
          api.request('POST', '/x/inference', revision: 1),
          denied,
        );
      }
      expect(calls, isEmpty);
    },
  );

  test(
    'desktop uses bearer, strong revision, bodyless DELETE and no redirects',
    () async {
      final result = await api.request('DELETE', '/x/credential', revision: 8);
      expect(result['revision'], 9);
      final request = calls.single;
      expect(
        request.url.toString(),
        'https://studio.example/api/v1/admin/ai-providers/x/credential',
      );
      expect(request.headers['Authorization'], 'Bearer synthetic');
      expect(request.headers['If-Match'], '"8"');
      expect(request.bodyBytes, isEmpty);
      expect(request.followRedirects, isFalse);
    },
  );

  test(
    'a stale response is never retried, a mismatched ETag fails closed',
    () async {
      reply = () async => http.Response('{"code":"stale"}', 412);
      await expectLater(
        api.request('PUT', '/activation', revision: 8, body: {}),
        throwsA(isA<AiFailure>().having((e) => e.status, 'status', 412)),
      );
      expect(calls, hasLength(1));
      reply = () async =>
          http.Response('{"revision":7}', 200, headers: {'etag': '"8"'});
      await expectLater(api.request('GET', ''), throwsA(isA<AiFailure>()));
    },
  );

  test('only known diagnostic codes reach Studio', () async {
    for (final code in ['CATALOG_INVALID', 'PROTOCOL', 'upstream-detail']) {
      reply = () async =>
          http.Response('{"code":"$code","detail":"private"}', 502);
      await expectLater(
        api.request('POST', '/x/connection', revision: 8, body: {}),
        throwsA(
          isA<AiFailure>().having(
            (e) => e.code,
            'code',
            code == 'upstream-detail' ? 'unavailable' : code,
          ),
        ),
      );
    }
  });

  test('expired sessions clear local authentication', () async {
    reply = () async => http.Response('', 401);
    await expectLater(api.request('GET', ''), throwsA(isA<AiFailure>()));
    expect(service.authenticated, isFalse);
    await expectLater(api.request('GET', ''), denied);
    expect(calls, hasLength(1));
  });

  test('old requests and clients cannot cross session generations', () async {
    final response = Completer<http.Response>();
    reply = () => response.future;
    final pending = api.request('GET', '');
    await service.logout();
    await service.signInAsAdministrator('synthetic');
    response.complete(
      http.Response('{"revision":7}', 200, headers: {'etag': '"7"'}),
    );
    await expectLater(pending, throwsA(isA<AiFailure>()));
    await expectLater(api.request('GET', ''), denied);
    expect(calls, hasLength(1));
  });
}
