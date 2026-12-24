// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';

typedef Json = Map<String, dynamic>;

class OntologyFailure implements Exception {
  const OntologyFailure(this.code);
  final String code;
}

class OntologyApi {
  OntologyApi(this.service) : generation = service.sessionGeneration;
  final AuthenticationService service;
  final int generation;

  Future<Json> read(String operation, [Json? body]) async {
    final response = await service.ontologyRequest(generation, operation, body);
    if (response.bodyBytes.length > 65536) throw const OntologyFailure('LIMIT');
    final text = utf8.decode(response.bodyBytes);
    if (response.statusCode != 200) {
      throw OntologyFailure(switch (response.statusCode) {
        401 || 403 => 'FORBIDDEN',
        400 => 'INVALID',
        413 => 'LIMIT',
        429 => 'BUSY',
        409 || 422 => text,
        _ => 'UNAVAILABLE',
      });
    }
    final result = jsonDecode(text) as Json;
    if (['', 'page', 'history', 'events', 'semantics'].contains(operation)) {
      if (result['revision'] is! String ||
          body != null && result['revision'] != body['revision'] ||
          result['items'] is! List ||
          (result['items'] as List).length > 16) {
        throw const OntologyFailure('REFRESH_REQUIRED');
      }
    }
    return result;
  }
}

String message(AppLocalizations s, Object error) {
  if (error is AuthenticationException) return s.ontForbidden;
  if (error is! OntologyFailure) return s.ontUnavailable;
  return switch (error.code) {
    'FORBIDDEN' => s.ontForbidden,
    'LIMIT' ||
    'ONTOLOGY_LIMIT' ||
    'ONTOLOGY_RESPONSE_LIMIT' ||
    'INDEX_LIMIT' => s.ontLimit,
    'PROTECTED_OR_ACTIVE' => s.ontLocked,
    'DEPENDENCY_CYCLE' => s.ontCycle,
    'LANGUAGE_SCOPE_REQUIRED' => s.ontLanguageRequired,
    'EXPLICIT_SELECTION' || 'CONFIRMATION_REQUIRED' => s.ontExplicitApproval,
    'BUSY' => s.ontBusy,
    'REFRESH_REQUIRED' ||
    'INVALID_TRANSITION' ||
    'PENDING_RESTART' => s.ontStale,
    'IMPACT_UNRESOLVED' => s.ontImpact,
    'CANONICAL_IDENTITY_CONFLICT' ||
    'CANONICAL_REVIEW_REQUIRED' ||
    'NAMESPACE_CONFLICT' ||
    'EDITION_CONFLICT' => s.ontConflict,
    'NO_CUSTOMER_CONCEPTS' => s.ontNoTerms,
    'DEPENDENCY_IN_USE' => s.ontInUse,
    'DUPLICATE_EDITION' => s.ontDuplicate,
    'MISSING_IMPORT' ||
    'INACTIVE_DEPENDENCY' ||
    'RETIRED_EDITION' => s.ontMissing,
    'INVALID' ||
    'INVALID_NTRIPLES' ||
    'INVALID_EDITION' ||
    'INVALID_NAMESPACE' ||
    'INVALID_LABEL' ||
    'INVALID_DECLARATION' ||
    'NO_ENGLISH_EVIDENCE' ||
    'INVALID_SOURCE' => s.ontInvalid,
    _ => s.ontUnavailable,
  };
}
