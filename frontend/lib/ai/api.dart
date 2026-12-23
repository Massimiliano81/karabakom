// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';

import '../auth/auth_service.dart';

abstract interface class AiApi {
  Future<Map<String, dynamic>> request(
    String method,
    String suffix, {
    Map<String, dynamic>? body,
    int? revision,
  });
}

const aiValidationFields = {
  'invalid_endpoint': 'endpoint',
  'https_required': 'endpoint',
  'http_authorization_required': 'endpoint',
  'destination_denied': 'endpoint',
  'policy_missing': 'endpoint',
  'http_credentials': 'authentication',
  'unsupported_auth': 'authentication',
  'invalid_model': 'model',
  'invalid_name': 'name',
};

class AiFailure implements Exception {
  const AiFailure(this.status, this.code);
  final int status;
  final String code;
}

/// Bound to one authenticated administrator generation, even across a
/// multi-request credential exchange.
class AdministratorAiApi implements AiApi {
  AdministratorAiApi(this._service) : _generation = _service.sessionGeneration;
  final AuthenticationService _service;
  final int _generation;

  @override
  Future<Map<String, dynamic>> request(
    String method,
    String suffix, {
    Map<String, dynamic>? body,
    int? revision,
  }) async {
    if (_generation != _service.sessionGeneration ||
        !_service.canManageAiProviders) {
      throw const AiFailure(403, 'forbidden');
    }
    try {
      final response = await _service.aiProvidersRequest(
        method,
        suffix,
        body,
        revision,
      );
      final status = response.statusCode;
      if (status != 200 && status != 201 && status != 204) {
        String code = 'unavailable';
        try {
          final value = jsonDecode(utf8.decode(response.bodyBytes))['code'];
          if (value is String &&
              (aiValidationFields.containsKey(value) ||
                  const {
                    'forbidden',
                    'not_found',
                    'stale',
                    'invalid_request',
                    'conflict',
                    'unavailable',
                    'if_match_required',
                    'rate_limited',
                    'BUSY',
                    'POLICY',
                    'UNSUPPORTED',
                    'STALE',
                    'TLS',
                    'PROTOCOL',
                    'CATALOG_INVALID',
                    'TIMEOUT',
                    'UNAVAILABLE',
                    'AUTHENTICATION',
                    'RATE_LIMIT',
                    'REJECTED',
                  }.contains(value))) {
            code = value;
          }
        } catch (_) {
          // A proxy error may have no JSON envelope. Never forward its body.
        }
        throw AiFailure(status, code);
      }
      final tag = response.headers['etag'];
      if (tag == null || !RegExp(r'^"[0-9]+"$').hasMatch(tag)) {
        throw const AiFailure(0, 'invalid_response');
      }
      final updated = int.parse(tag.substring(1, tag.length - 1));
      if (status == 204) return {'revision': updated};
      final result =
          jsonDecode(utf8.decode(response.bodyBytes)) as Map<String, dynamic>;
      if (result['revision'] != updated) {
        throw const AiFailure(0, 'invalid_response');
      }
      return result;
    } on AiFailure {
      rethrow;
    } on AuthenticationException catch (error) {
      if (error.reason == AuthFailure.forbidden) {
        throw const AiFailure(403, 'forbidden');
      }
      throw const AiFailure(401, 'expired');
    } on TimeoutException {
      throw const AiFailure(0, 'TIMEOUT');
    } on FormatException {
      throw const AiFailure(0, 'invalid_response');
    } catch (_) {
      throw const AiFailure(0, 'unavailable');
    }
  }
}
