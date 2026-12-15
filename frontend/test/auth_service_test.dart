// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:karabakom_studio/auth/auth_service.dart';

void main() {
  test('desktop accepts only an HTTPS server origin', () {
    expect(
      AuthenticationService.validateServer(
        'https://server.example:8443',
      ).origin,
      'https://server.example:8443',
    );
    for (final invalid in [
      'http://server.example',
      'https://user@server.example',
      'https://server.example/path',
      'https://server.example?x=1',
    ]) {
      expect(
        () => AuthenticationService.validateServer(invalid),
        throwsFormatException,
      );
    }
  });

  test('server switching clears the prior admin session', () async {
    final requests = <http.Request>[];
    final service = AuthenticationService(
      client: MockClient((request) async {
        requests.add(request);
        if (request.url.path == '/api/v1/admin/status') {
          return http.Response(
            '{"bootstrap":true,"permissions":[],"navigationPermissions":["installation"]}',
            200,
          );
        }
        if (request.url.path == '/api/v1/auth/configuration') {
          return http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        if (request.url.path == '/api/v1/admin/login') {
          return http.Response('{"session":"temporary"}', 200);
        }
        return http.Response('', 404);
      }),
    );
    await service.connect(Uri.parse('https://one.example'));
    await service.signInAsAdministrator('example-secret');
    expect(service.authenticated, isTrue);
    await service.connect(Uri.parse('https://two.example'));
    expect(service.authenticated, isFalse);
    expect(service.server?.host, 'two.example');
    expect(requests.last.url.host, 'two.example');
    service.dispose();
  });

  test('invalid admin secret never creates a session', () async {
    final service = AuthenticationService(
      client: MockClient((request) async {
        if (request.url.path.endsWith('configuration')) {
          return http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        return http.Response('', 401);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await expectLater(
      service.signInAsAdministrator('wrong'),
      throwsA(
        isA<AuthenticationException>().having(
          (e) => e.reason,
          'reason',
          AuthFailure.invalidSecret,
        ),
      ),
    );
    expect(service.authenticated, isFalse);
    service.dispose();
  });

  test('admin response without session is not authenticated', () async {
    final service = AuthenticationService(
      client: MockClient((request) async {
        if (request.url.path.endsWith('configuration')) {
          return http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        return http.Response('{}', 200);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await expectLater(
      service.signInAsAdministrator('example'),
      throwsA(isA<AuthenticationException>()),
    );
    expect(service.authenticated, isFalse);
    service.dispose();
  });

  test('stale admin check cannot expire a replacement session', () async {
    final oldCheck = Completer<http.Response>();
    var logins = 0;
    final service = AuthenticationService(
      client: MockClient((request) async {
        if (request.url.path.endsWith('configuration')) {
          return http.Response(
            '{"bootstrap":true}',
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        if (request.url.path.endsWith('login')) {
          return http.Response('{"session":"session-${++logins}"}', 200);
        }
        if (request.url.path == '/api/v1/admin/status') {
          return http.Response(
            '{"bootstrap":true,"permissions":[],"navigationPermissions":["installation"]}',
            200,
          );
        }
        if (request.url.path.endsWith('check')) return oldCheck.future;
        return http.Response('', 204);
      }),
    );
    await service.connect(Uri.parse('https://server.example'));
    await service.signInAsAdministrator('first');
    final inFlight = service.checkAdministrator();
    await service.logout();
    await service.signInAsAdministrator('second');
    oldCheck.complete(http.Response('', 401));
    await inFlight;
    expect(service.authenticated, isTrue);
    service.dispose();
  });

  test(
    'old server login response cannot authenticate after switching',
    () async {
      final oldLogin = Completer<http.Response>();
      final service = AuthenticationService(
        client: MockClient((request) async {
          if (request.url.path.endsWith('configuration')) {
            return http.Response(
              '{"bootstrap":true}',
              200,
              headers: {'content-type': 'application/json'},
            );
          }
          if (request.url.host == 'one.example') return oldLogin.future;
          return http.Response('{"session":"new"}', 200);
        }),
      );
      await service.connect(Uri.parse('https://one.example'));
      final inFlight = service.signInAsAdministrator('example');
      await service.connect(Uri.parse('https://two.example'));
      oldLogin.complete(http.Response('{"session":"old"}', 200));
      await expectLater(inFlight, throwsA(isA<AuthenticationException>()));
      expect(service.authenticated, isFalse);
      expect(service.server?.host, 'two.example');
      service.dispose();
    },
  );

  test('oversized authentication configuration is rejected', () async {
    final service = AuthenticationService(
      client: MockClient(
        (_) async => http.Response(
          'x' * (256 * 1024 + 1),
          200,
          headers: {'content-type': 'application/json'},
        ),
      ),
    );
    await expectLater(
      service.connect(Uri.parse('https://server.example')),
      throwsA(isA<AuthenticationException>()),
    );
    expect(service.authenticated, isFalse);
    service.dispose();
  });

  test('stalled authentication response body times out', () async {
    final stream = StreamController<List<int>>();
    final service = AuthenticationService(
      client: _StreamingClient(stream.stream),
    );
    stream.add([123]);
    await expectLater(
      service.connect(Uri.parse('https://server.example')),
      throwsA(
        isA<AuthenticationException>().having(
          (error) => error.reason,
          'reason',
          AuthFailure.server,
        ),
      ),
    );
    await stream.close();
    service.dispose();
  });
}

class _StreamingClient extends http.BaseClient {
  _StreamingClient(this.body);
  final Stream<List<int>> body;
  @override
  Future<http.StreamedResponse> send(http.BaseRequest request) async =>
      http.StreamedResponse(
        body,
        200,
        headers: {'content-type': 'application/json'},
      );
}
