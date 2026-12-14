// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:karabakom_studio/auth/auth_bridge_io.dart' as bridge;

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  HttpOverrides.global = null;
  const channel = MethodChannel('plugins.flutter.io/url_launcher');

  test(
    'desktop launches an external URL and receives exact loopback callback',
    () async {
      expect(bridge.callbackUri().toString(), 'http://127.0.0.1:8398/callback');
      const fixedPort = bool.fromEnvironment('KARABAKOM_TEST_FIXED_CALLBACK');
      final int port;
      if (fixedPort) {
        port = 8398;
      } else {
        final socket = await ServerSocket.bind(InternetAddress.loopbackIPv4, 0);
        port = socket.port;
        await socket.close();
      }
      final messenger =
          TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
      messenger.setMockMethodCallHandler(channel, (call) async {
        if (call.method != 'launch') return false;
        final options = call.arguments as Map<Object?, Object?>;
        expect(options['url'], 'https://issuer.example/auth');
        Future(() async {
          final client = HttpClient();
          try {
            final wrongPath = await client.getUrl(
              Uri.parse('http://127.0.0.1:$port/other?code=bad&state=expected'),
            );
            expect((await wrongPath.close()).statusCode, 404);
            final wrongHost = await client.getUrl(
              Uri.parse(
                'http://127.0.0.1:$port/callback?code=bad&state=expected',
              ),
            );
            wrongHost.headers.set(HttpHeaders.hostHeader, 'localhost:$port');
            expect((await wrongHost.close()).statusCode, 404);
            final request = await client.getUrl(
              Uri.parse(
                'http://127.0.0.1:$port/callback?code=example&state=expected',
              ),
            );
            final response = await request.close();
            expect(response.statusCode, 200);
            expect(
              await response.transform(utf8.decoder).join(),
              'Return to Studio.',
            );
          } finally {
            client.close(force: true);
          }
        });
        return true;
      });
      addTearDown(() => messenger.setMockMethodCallHandler(channel, null));
      final callback = await bridge
          .authorize(
            Uri.parse('https://issuer.example/auth'),
            'expected',
            'verifier',
            'Return to Studio.',
            port: port,
          )
          .timeout(const Duration(seconds: 5));
      expect(
        callback,
        bridge.callbackUri().replace(
          port: port,
          query: 'code=example&state=expected',
        ),
      );
    },
  );
}
