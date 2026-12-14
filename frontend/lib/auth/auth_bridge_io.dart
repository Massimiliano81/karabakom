// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:io';

import 'package:url_launcher/url_launcher.dart';

Uri callbackUri() => Uri.parse('http://127.0.0.1:8398/callback');

Uri? pendingCallback() => null;

Future<Uri> authorize(
  Uri url,
  String state,
  String verifier,
  String callbackMessage, {
  int port = 8398,
}) async {
  final listener = await HttpServer.bind(InternetAddress.loopbackIPv4, port);
  try {
    final received = Completer<Uri>();
    final subscription = listener.listen((request) async {
      final valid =
          request.connectionInfo?.remoteAddress.isLoopback == true &&
          request.uri.path == '/callback' &&
          request.headers.host == '127.0.0.1' &&
          request.headers.port == port;
      request.response.headers.contentType = ContentType.text;
      request.response.headers.set('Cache-Control', 'no-store');
      request.response.statusCode = valid ? 200 : 404;
      if (valid) request.response.write(callbackMessage);
      await request.response.close();
      if (valid && !received.isCompleted) {
        received.complete(
          callbackUri().replace(port: port, query: request.uri.query),
        );
      }
    });
    try {
      if (!await launchUrl(url, mode: LaunchMode.externalApplication)) {
        throw const FormatException('Browser launch failed');
      }
      return await received.future.timeout(const Duration(minutes: 5));
    } finally {
      await subscription.cancel();
    }
  } finally {
    await listener.close(force: true);
  }
}
