// SPDX-License-Identifier: Apache-2.0
import 'package:web/web.dart' as web;

Uri callbackUri() => Uri.base.resolve('auth.html');

Uri? pendingCallback() {
  final uri = Uri.base;
  if (!uri.queryParameters.containsKey('code') &&
      !uri.queryParameters.containsKey('error')) {
    return null;
  }
  web.window.history.replaceState(null, '', uri.replace(query: '').toString());
  return callbackUri().replace(query: uri.query);
}

Future<Uri> authorize(
  Uri url,
  String state,
  String verifier,
  String callbackMessage,
) async {
  web.window.sessionStorage.setItem('karabakom_oidc_state', state);
  web.window.sessionStorage.setItem('karabakom_oidc_verifier', verifier);
  web.window.location.href = url.toString();
  // Navigation disposes this page. The new page resumes from pendingCallback.
  return await Future<Uri>.delayed(const Duration(days: 1));
}

String? consumeState() {
  final value = web.window.sessionStorage.getItem('karabakom_oidc_state');
  web.window.sessionStorage.removeItem('karabakom_oidc_state');
  return value;
}

String? consumeVerifier() {
  final value = web.window.sessionStorage.getItem('karabakom_oidc_verifier');
  web.window.sessionStorage.removeItem('karabakom_oidc_verifier');
  return value;
}
