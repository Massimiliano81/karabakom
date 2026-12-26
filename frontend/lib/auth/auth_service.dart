// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:convert';
import 'dart:math';
import 'dart:typed_data';

import 'package:crypto/crypto.dart';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;
import 'package:url_launcher/url_launcher.dart';

import 'auth_bridge_io.dart'
    if (dart.library.js_interop) 'auth_bridge_web.dart'
    as bridge;
import 'http_client_io.dart'
    if (dart.library.js_interop) 'http_client_web.dart'
    as client_factory;
import 'pending_io.dart'
    if (dart.library.js_interop) 'auth_bridge_web.dart'
    as pending;

enum AuthFailure {
  server,
  tls,
  provider,
  cancelled,
  invalidSecret,
  expired,
  forbidden,
  unavailable,
}

class AuthenticationException implements Exception {
  const AuthenticationException(this.reason);
  final AuthFailure reason;
}

class AuthenticationConfiguration {
  const AuthenticationConfiguration(
    this.bootstrap,
    this.issuer,
    this.clientId,
    this.scopes,
  );
  final bool bootstrap;
  final Uri? issuer;
  final String? clientId;
  final List<String> scopes;

  factory AuthenticationConfiguration.parse(Map<String, dynamic> json) {
    final bootstrap = json['bootstrap'] == true;
    final issuer = json['issuer'] is String
        ? Uri.tryParse(json['issuer'] as String)
        : null;
    final client = json[kIsWeb ? 'webClient' : 'desktopClient'];
    final scopes = (json['scopes'] as List<dynamic>? ?? [])
        .whereType<String>()
        .toList();
    if (!bootstrap &&
        (issuer?.scheme != 'https' ||
            issuer?.host.isEmpty != false ||
            issuer!.userInfo.isNotEmpty ||
            issuer.hasQuery ||
            issuer.hasFragment)) {
      throw const FormatException('Invalid issuer');
    }
    return AuthenticationConfiguration(
      bootstrap,
      issuer,
      client is String ? client : null,
      scopes,
    );
  }
}

/// Owns only the active in-memory credential and the configured HTTPS server origin.
class AuthenticationService extends ChangeNotifier {
  AuthenticationService({http.Client? client})
    : _client = client ?? client_factory.createAuthClient();

  final http.Client _client;
  Uri? _server;
  AuthenticationConfiguration? configuration;
  String? _accessToken;
  String? subject;
  String? _displayName;
  String? get displayName => _displayName;

  // Presentation only, after the server accepted this exact bearer. Neither
  // authentication nor access decisions depend on optional profile labels.
  static String? _profileLabel(String bearer, Map<String, dynamic> session) {
    final parts = bearer.split('.');
    if (parts.length != 3) return null;
    try {
      final claims = jsonDecode(
        utf8.decode(base64Url.decode(base64Url.normalize(parts[1]))),
      );
      if (claims is! Map ||
          claims['iss'] != session['issuer'] ||
          claims['sub'] != session['subject']) {
        return null;
      }
      for (final value in [
        claims['name'],
        if (claims['given_name'] is String && claims['family_name'] is String)
          '${claims["given_name"]} ${claims["family_name"]}',
        claims['preferred_username'],
      ]) {
        if (value is! String) continue;
        final label = value.trim();
        if (label.isNotEmpty && label.length <= 160 &&
            !RegExp(r'[\x00-\x1f\x7f-\x9f]').hasMatch(label) &&
            !RegExp(
              r'^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}$',
              caseSensitive: false,
            ).hasMatch(label)) {
          return label;
        }
      }
    } on FormatException {
      // An unavailable profile leaves the authenticated subject intact.
    }
    return null;
  }

  bool registryRead = false;
  String? accountState;
  Set<String> effectivePermissions = {};
  bool administratorPermissionsReported = false;
  Set<String> administratorPermissions = {};
  Set<String> administratorRoles = {};
  Set<String> administratorNavigation = {};
  bool administratorBootstrap = true;
  String? _adminSession;
  String? _csrf;
  DateTime? _expires;
  Uri? _endSession;
  Uri? _pendingCallback;
  Timer? _sessionCheck;
  int _sessionGeneration = 0;
  int get sessionGeneration => _sessionGeneration;

  bool get canManageAiProviders =>
      administrator &&
      !administratorBootstrap &&
      administratorNavigation.contains('administration');
  final _registryRequests = <Completer<void>>{};
  bool sessionExpired = false;
  bool busy = false;
  bool administrator = false;

  Uri? get server => _server;
  bool get authenticated =>
      administrator ||
      (_accessToken != null &&
          _expires != null &&
          DateTime.now().isBefore(_expires!));

  static Uri validateServer(String value) {
    final uri = Uri.tryParse(value.trim());
    if (uri == null ||
        uri.scheme != 'https' ||
        uri.host.isEmpty ||
        uri.userInfo.isNotEmpty ||
        uri.hasQuery ||
        uri.hasFragment ||
        (uri.path.isNotEmpty && uri.path != '/')) {
      throw const FormatException('Expected an HTTPS server origin');
    }
    return uri.replace(path: '', query: '', fragment: '');
  }

  Future<http.Response> _send(
    http.Request request, {
    int waitSeconds = 10,
  }) async {
    request.followRedirects = false;
    final response = await _client
        .send(request)
        .timeout(Duration(seconds: waitSeconds));
    const limit = 256 * 1024;
    final body = BytesBuilder(copy: false);
    final result = Completer<http.Response>();
    late final StreamSubscription<List<int>> subscription;
    void fail(Object error) {
      if (result.isCompleted) return;
      unawaited(subscription.cancel());
      result.completeError(error);
    }

    final deadline = Timer(
      const Duration(seconds: 10),
      () => fail(TimeoutException('Authentication response timed out')),
    );
    subscription = response.stream.listen(
      (chunk) {
        if (body.length + chunk.length > limit) {
          fail(const FormatException('Authentication response too large'));
        } else {
          body.add(chunk);
        }
      },
      onError: fail,
      onDone: () {
        if (result.isCompleted) return;
        result.complete(
          http.Response.bytes(
            body.takeBytes(),
            response.statusCode,
            headers: response.headers,
            request: response.request,
            isRedirect: response.isRedirect,
            persistentConnection: response.persistentConnection,
            reasonPhrase: response.reasonPhrase,
          ),
        );
      },
    );
    try {
      return await result.future;
    } finally {
      deadline.cancel();
    }
  }

  Future<void> connect(Uri server) async {
    if (kIsWeb) _pendingCallback ??= bridge.pendingCallback();
    clear();
    _server = server;
    try {
      final response = await _send(
        http.Request('GET', server.resolve('/api/v1/auth/configuration')),
      );
      if (response.statusCode != 200 ||
          response.headers['content-type']?.startsWith('application/json') !=
              true) {
        throw const AuthenticationException(AuthFailure.server);
      }
      configuration = AuthenticationConfiguration.parse(
        jsonDecode(response.body) as Map<String, dynamic>,
      );
      notifyListeners();
      if (kIsWeb) await resumeWebCallback();
    } on AuthenticationException {
      rethrow;
    } on http.ClientException {
      throw const AuthenticationException(AuthFailure.server);
    } on TimeoutException {
      throw const AuthenticationException(AuthFailure.server);
    } on FormatException {
      throw const AuthenticationException(AuthFailure.server);
    } catch (_) {
      throw const AuthenticationException(AuthFailure.tls);
    }
  }

  Future<void> resumeWebCallback() async {
    final callback = _pendingCallback ?? bridge.pendingCallback();
    _pendingCallback = null;
    if (callback == null) return;
    final state = pending.consumeState();
    final verifier = pending.consumeVerifier();
    if (state == null || verifier == null) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    await _exchange(callback, state, verifier);
  }

  Future<Map<String, dynamic>> _discovery() async {
    final issuer = configuration?.issuer;
    if (issuer == null) {
      throw const AuthenticationException(AuthFailure.unavailable);
    }
    try {
      final uri = issuer.replace(
        path: '${issuer.path}/.well-known/openid-configuration',
      );
      final response = await _send(http.Request('GET', uri));
      if (response.statusCode != 200) {
        throw const AuthenticationException(AuthFailure.provider);
      }
      final metadata = jsonDecode(response.body) as Map<String, dynamic>;
      if (metadata['issuer'] != issuer.toString()) {
        throw const AuthenticationException(AuthFailure.provider);
      }
      for (final name in ['authorization_endpoint', 'token_endpoint']) {
        final endpoint = Uri.tryParse('${metadata[name]}');
        if (endpoint?.scheme != 'https' || endpoint?.host != issuer.host) {
          throw const AuthenticationException(AuthFailure.provider);
        }
      }
      return metadata;
    } on AuthenticationException {
      rethrow;
    } catch (_) {
      throw const AuthenticationException(AuthFailure.provider);
    }
  }

  Future<void> signInWithSso(String callbackMessage) async {
    if (busy) return;
    final generation = _sessionGeneration;
    final config = configuration;
    if (config?.clientId == null) {
      throw const AuthenticationException(AuthFailure.unavailable);
    }
    busy = true;
    notifyListeners();
    try {
      final metadata = await _discovery();
      if (generation != _sessionGeneration) {
        throw const AuthenticationException(AuthFailure.cancelled);
      }
      final endSession = Uri.tryParse('${metadata['end_session_endpoint']}');
      _endSession =
          endSession?.scheme == 'https' &&
              endSession?.host == config!.issuer?.host
          ? endSession
          : null;
      final verifier = _random(32);
      final state = _random(32);
      final challenge = base64Url
          .encode(sha256.convert(ascii.encode(verifier)).bytes)
          .replaceAll('=', '');
      final redirect = bridge.callbackUri();
      final url = Uri.parse(metadata['authorization_endpoint'] as String)
          .replace(
            queryParameters: {
              'response_type': 'code',
              'client_id': config!.clientId!,
              'redirect_uri': redirect.toString(),
              'scope': config.scopes.join(' '),
              'state': state,
              'code_challenge': challenge,
              'code_challenge_method': 'S256',
            },
          );
      final callback = await bridge.authorize(
        url,
        state,
        verifier,
        callbackMessage,
      );
      if (generation != _sessionGeneration) {
        throw const AuthenticationException(AuthFailure.cancelled);
      }
      await _exchange(callback, state, verifier, metadata: metadata);
    } on AuthenticationException {
      rethrow;
    } catch (_) {
      throw const AuthenticationException(AuthFailure.cancelled);
    } finally {
      busy = false;
      notifyListeners();
    }
  }

  Future<void> _exchange(
    Uri callback,
    String state,
    String verifier, {
    Map<String, dynamic>? metadata,
  }) async {
    if (callback.scheme != bridge.callbackUri().scheme ||
        callback.host != bridge.callbackUri().host ||
        callback.port != bridge.callbackUri().port ||
        callback.path != bridge.callbackUri().path ||
        callback.queryParameters['state'] != state) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    if (callback.queryParameters.containsKey('error')) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    final code = callback.queryParameters['code'];
    if (code == null || code.isEmpty) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    final config = configuration!;
    final server = _server!;
    final generation = _sessionGeneration;
    final data = metadata ?? await _discovery();
    if (generation != _sessionGeneration) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    try {
      final tokenRequest =
          http.Request('POST', Uri.parse(data['token_endpoint'] as String))
            ..bodyFields = {
              'grant_type': 'authorization_code',
              'client_id': config.clientId!,
              'code': code,
              'redirect_uri': bridge.callbackUri().toString(),
              'code_verifier': verifier,
            };
      final response = await _send(tokenRequest);
      if (response.statusCode != 200) {
        throw const AuthenticationException(AuthFailure.forbidden);
      }
      final token = jsonDecode(response.body) as Map<String, dynamic>;
      if (token['token_type'] != 'Bearer' ||
          token['access_token'] is! String ||
          token['expires_in'] is! num ||
          (token['expires_in'] as num) <= 0) {
        throw const AuthenticationException(AuthFailure.forbidden);
      }
      final accessToken = token['access_token'] as String;
      final proofRequest = http.Request(
        'GET',
        server.resolve('/api/v1/auth/session'),
      )..headers['Authorization'] = 'Bearer $accessToken';
      final proof = await _send(proofRequest);
      if (proof.statusCode != 200) {
        throw const AuthenticationException(AuthFailure.forbidden);
      }
      final identity = jsonDecode(proof.body) as Map<String, dynamic>;
      if (identity['issuer'] != config.issuer.toString() ||
          identity['subject'] is! String) {
        throw const AuthenticationException(AuthFailure.forbidden);
      }
      if (generation != _sessionGeneration) {
        throw const AuthenticationException(AuthFailure.cancelled);
      }
      subject = identity['subject'] as String;
      _displayName = _profileLabel(accessToken, identity);
      registryRead = identity['registryRead'] == true;
      accountState = identity['state'] as String?;
      effectivePermissions =
          (identity['effectivePermissions'] as List<dynamic>? ?? [])
              .whereType<String>()
              .toSet();
      _accessToken = accessToken;
      _expires = DateTime.now().add(
        Duration(seconds: min(900, (token['expires_in'] as num).toInt())),
      );
      administrator = false;
      _sessionGeneration++;
      sessionExpired = false;
      _sessionCheck?.cancel();
      _sessionCheck = Timer(_expires!.difference(DateTime.now()), _expire);
      notifyListeners();
    } on AuthenticationException {
      rethrow;
    } catch (_) {
      throw const AuthenticationException(AuthFailure.provider);
    }
  }

  Future<void> signInAsAdministrator(String secret) async {
    if (busy) return;
    final generation = _sessionGeneration;
    final server = _server!;
    busy = true;
    notifyListeners();
    try {
      final request =
          http.Request('POST', server.resolve('/api/v1/admin/login'))
            ..headers['Content-Type'] = 'application/json'
            ..body = jsonEncode({'secret': secret});
      final response = await _send(request);
      if (generation != _sessionGeneration) {
        throw const AuthenticationException(AuthFailure.cancelled);
      }
      if (response.statusCode == 401) {
        throw const AuthenticationException(AuthFailure.invalidSecret);
      }
      if (response.statusCode == 403) {
        throw const AuthenticationException(AuthFailure.forbidden);
      }
      if (kIsWeb && response.statusCode == 204) {
        _csrf = response.headers['x-csrf-token'];
        if (_csrf == null || _csrf!.isEmpty) {
          throw const AuthenticationException(AuthFailure.server);
        }
      } else if (!kIsWeb && response.statusCode == 200) {
        _adminSession =
            (jsonDecode(response.body) as Map<String, dynamic>)['session']
                as String?;
        if (_adminSession == null || _adminSession!.isEmpty) {
          throw const AuthenticationException(AuthFailure.server);
        }
      } else {
        throw const AuthenticationException(AuthFailure.server);
      }
      administrator = true;
      _sessionGeneration++;
      sessionExpired = false;
      _sessionCheck?.cancel();
      _sessionCheck = Timer.periodic(
        const Duration(seconds: 30),
        (_) => checkAdministrator(),
      );
      try {
        await refreshAdministratorStatus();
      } catch (_) {
        _clearSession();
        rethrow;
      }
    } on AuthenticationException {
      rethrow;
    } catch (_) {
      throw const AuthenticationException(AuthFailure.server);
    } finally {
      busy = false;
      notifyListeners();
    }
  }

  Future<void> logout() async {
    final wasAdministrator = administrator;
    final server = _server;
    final csrf = _csrf;
    final adminSession = _adminSession;
    final providerLogout = !administrator ? _endSession : null;
    final clientId = configuration?.clientId;
    _clearSession();
    if (wasAdministrator && server != null) {
      try {
        final request = http.Request(
          'POST',
          server.resolve('/api/v1/admin/logout'),
        );
        if (csrf != null) request.headers['X-CSRF-Token'] = csrf;
        if (adminSession != null) {
          request.headers['Authorization'] = 'Bearer $adminSession';
        }
        await _send(request);
      } catch (_) {
        /* Local credentials are always cleared below. */
      }
    }
    if (providerLogout?.scheme == 'https' && clientId != null) {
      try {
        await launchUrl(
          providerLogout!.replace(queryParameters: {'client_id': clientId}),
          mode: LaunchMode.externalApplication,
        );
      } catch (_) {
        /* Local sign-out has already completed. */
      }
    }
  }

  void clear() {
    _clearSession();
    configuration = null;
    _server = null;
    _endSession = null;
    notifyListeners();
  }

  void _clearSession() {
    _sessionGeneration++;
    for (final request in _registryRequests) {
      if (!request.isCompleted) request.complete();
    }
    _registryRequests.clear();
    _sessionCheck?.cancel();
    _sessionCheck = null;
    _accessToken = null;
    subject = null;
    _displayName = null;
    registryRead = false;
    accountState = null;
    effectivePermissions = {};
    administratorPermissionsReported = false;
    administratorPermissions = {};
    administratorRoles = {};
    administratorNavigation = {};
    administratorBootstrap = true;
    _adminSession = null;
    _csrf = null;
    _expires = null;
    administrator = false;
    sessionExpired = false;
    notifyListeners();
  }

  void _expire() {
    _clearSession();
    sessionExpired = true;
    notifyListeners();
  }

  /// Confirms the current administrative session without extending server idle time.
  Future<void> checkAdministrator() async {
    if (!administrator || _server == null) return;
    final generation = _sessionGeneration;
    try {
      final request = http.Request(
        'GET',
        _server!.resolve('/api/v1/admin/check'),
      );
      if (_adminSession != null) {
        request.headers['Authorization'] = 'Bearer $_adminSession';
      }
      final response = await _send(request);
      if (generation == _sessionGeneration &&
          administrator &&
          (response.statusCode == 401 ||
              response.statusCode == 403 ||
              response.statusCode == 503)) {
        _expire();
      }
    } catch (_) {
      /* A transient outage does not prove invalidation. */
    }
  }

  /// Uses the current administrative session and rejects responses from an old session.
  Future<http.Response> administratorRequest(
    String method,
    String path, [
    Map<String, dynamic>? body,
  ]) async {
    if (!administrator ||
        _server == null ||
        !(path.startsWith('/api/v1/admin/identity-provider') ||
            (path == '/api/v1/admin/automatic-approvals' &&
                !administratorBootstrap &&
                administratorNavigation.contains('administration') &&
                (method == 'GET' || method == 'POST')) ||
            path == '/api/v1/admin/status' ||
            path == '/api/v1/admin/roles' ||
            path == '/api/v1/admin/users' ||
            path.startsWith('/api/v1/admin/users?') ||
            path.startsWith('/api/v1/admin/users/'))) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _sendAdministrator(method, path, body);
  }

  bool get canDiscover =>
      authenticated &&
      (administrator
          ? !administratorBootstrap &&
                administratorNavigation.contains('discovery') &&
                administratorPermissions.contains('discovery:read')
          : accountState == 'ACTIVE' &&
                effectivePermissions.contains('discovery:read'));

  bool get canReadStatistics => administrator
      ? canDiscover
      : authenticated &&
            accountState == 'ACTIVE' &&
            effectivePermissions.contains('statistics:read');

  Future<http.Response> searchStatistics(int hours) async {
    if (!canReadStatistics || _server == null) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    if (!const {1, 24, 168}.contains(hours)) throw ArgumentError.value(hours);
    final response = await _registryRead(
      'POST',
      '/api/v1/discovery/statistics',
      body: {'hours': hours},
    );
    if (!canReadStatistics) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    return response;
  }

  Future<http.Response> discoveryChoices() =>
      _registryRead('POST', '/api/v1/discovery/choices', body: const {});

  Future<http.Response> discover(
    String composition, String output, String? input, int limit,
  ) => _registryRead('POST', '/api/v1/discovery/search', body: {
    'composition': composition,
    'outputs': [{'meaning': output}],
    if (input != null) 'inputs': [{'meaning': input}],
    'maxResults': limit,
  });

  bool get canExploreConcepts =>
      authenticated &&
      (administrator
          ? !administratorBootstrap &&
                administratorNavigation.contains('discovery') &&
                administratorPermissions.contains('concepts:read')
          : accountState == 'ACTIVE' &&
                effectivePermissions.contains('concepts:read'));

  Future<http.Response> conceptRequest(
    int generation,
    String mode,
    String value, {
    int offset = 0,
    String? type,
  }) async {
    if (!canExploreConcepts || _server == null ||
        generation != _sessionGeneration) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    const limits = {
      'LABEL': 8,
      'EXACT': 1,
      'SUBCLASSES': 4,
      'SUPERCLASSES': 4,
      'EQUIVALENT_CLASSES': 4,
    };
    if ((type != null && mode != 'LABEL') ||
        !limits.containsKey(mode) || value.trim().isEmpty ||
        value.length > 1024 || offset < 0 || offset > 4096 ||
        (mode == 'EXACT' && offset != 0)) {
      throw ArgumentError('Invalid concept request');
    }
    final result = await _registryRead(
      'POST',
      '/api/v1/discovery/concepts',
      body: {
        'mode': mode, 'value': value, 'limit': limits[mode],
        'offset': offset, 'type': ?type,
      },
    );
    if (!canExploreConcepts || generation != _sessionGeneration) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    return result;
  }

  bool get canManageOntologies =>
      administrator && !administratorBootstrap &&
      administratorNavigation.contains('administration');

  /// Bind the whole preview/confirmation exchange to one local session.
  Future<http.Response> ontologyRequest(int generation, String operation, Map<String,dynamic>? body) async {
    const allowed = {'page','detail','history','events','preview','install','plan','apply',
      'cancel','import/preview','import/install','semantics','match'};
    if (!canManageOntologies || _server == null || generation != _sessionGeneration ||
        (operation.isEmpty ? body != null : !allowed.contains(operation) || body == null)) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    const root = '/api/v1/admin/ontologies';
    final response = await _sendAdministrator(operation.isEmpty ? 'GET' : 'POST',
      operation.isEmpty ? root : '$root/$operation', body);
    if (!canManageOntologies || generation != _sessionGeneration) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    return response;
  }

  Future<http.Response> aiProvidersRequest(
    String method,
    String suffix,
    Map<String, dynamic>? body,
    int? revision,
  ) {
    if (!canManageAiProviders ||
        _server == null ||
        !RegExp(r'^(?:/[a-z0-9-]+)*(?:\?[^#]*)?$').hasMatch(suffix) ||
        (method != 'GET' && revision == null)) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _sendAdministrator(
      method,
      '/api/v1/admin/ai-providers$suffix',
      body,
      revision: revision,
      ai: true,
    );
  }

  Future<http.Response> _sendAdministrator(
    String method,
    String path,
    Map<String, dynamic>? body, {
    int? revision,
    bool ai = false,
  }) async {
    final generation = _sessionGeneration;
    final request = http.Request(method, _server!.resolve(path));
    if (_adminSession != null) {
      request.headers['Authorization'] = 'Bearer $_adminSession';
    }
    if (method != 'GET') {
      request.headers['Content-Type'] = 'application/json';
      if (_csrf != null) request.headers['X-CSRF-Token'] = _csrf!;
      if (revision != null) request.headers['If-Match'] = '"$revision"';
      if (!ai || method != 'DELETE') request.body = jsonEncode(body);
    }
    final response = await _send(request, waitSeconds: ai ? 75 : 10);
    if (generation != _sessionGeneration ||
        !administrator ||
        (ai && !canManageAiProviders)) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    if (response.statusCode == 401) {
      _expire();
      throw const AuthenticationException(AuthFailure.expired);
    }
    if (response.statusCode == 503) {
      await checkAdministrator();
      if (generation != _sessionGeneration || !administrator) {
        throw const AuthenticationException(AuthFailure.expired);
      }
    }
    return response;
  }

  static const _providers = '/api/v1/registry/providers';
  static final _providerKey = RegExp(r'^[A-Za-z0-9_-]{1,128}$');
  static final _providerSectionPath = RegExp(
    '^$_providers/[A-Za-z0-9_-]{1,128}/'
    r'(?:(?:capabilities|contracts|semantic-mapping|instances|history|capabilities-light|contracts-light|semantic-mapping-light|instances-light|history-light|history-events-light|publications-light)/(?:search|describe)|contracts/functional-search)$',
  );

  bool get canReadRegistry =>
      authenticated &&
      (administrator
          ? !administratorBootstrap &&
                administratorNavigation.contains('registry')
          : accountState == 'ACTIVE' && registryRead);

  /// Reads the exact provider in the requested publication view.
  Future<http.Response> readProvider(
    String providerId,
    String visibility,
  ) async {
    if (_providerKey.matchAsPrefix(providerId)?.end != providerId.length ||
        (visibility != 'CURRENT' && visibility != 'WITHDRAWN')) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _registryRead(
      'GET',
      '$_providers/$providerId',
      visibility: visibility,
    );
  }

  Future<http.Response> readProviderLight(
    String providerId, {
    String visibility = 'CURRENT',
    String? ifMatch,
  }) {
    if (_providerKey.matchAsPrefix(providerId)?.end != providerId.length ||
        (visibility != 'CURRENT' && visibility != 'WITHDRAWN')) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _registryRead(
      'GET',
      '$_providers/$providerId/summary-light',
      visibility: visibility,
      ifMatch: ifMatch,
    );
  }

  /// Searches the approved collection and section routes or refreshes leases.
  Future<http.Response> registryRequest(
    String path,
    Map<String, dynamic> body, {
    String? ifMatch,
  }) async {
    if (path != '$_providers/search' &&
        path != '$_providers/search-light' &&
        path != '$_providers/lease-status' &&
        _providerSectionPath.matchAsPrefix(path)?.end != path.length) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _registryRead('POST', path, body: body, ifMatch: ifMatch);
  }

  /// Use the same session and logout cancellation as other private Registry reads.
  Future<http.Response> qualityRequest(Map<String, String> fields) =>
      _registryRead('POST', '/api/v1/registry/providers/quality', body: fields);

  Future<http.Response> catalogRequest(Map<String, String> fields) =>
      _registryRead('POST', '/api/v1/registry/catalog', body: fields);

  Future<http.Response> synonymRequest(Map<String, String> fields) {
    if (administrator) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _registryRead('POST', '/api/v1/registry/synonyms', body: fields);
  }

  Future<http.Response> approvalRequest(
    String route,
    Map<String, dynamic> body, {
    Completer<void>? cancellation,
  }) {
    if (route != 'pending' &&
        route != 'triage' &&
        !RegExp(
          r'^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/(confirm|reject|triage)$',
        ).hasMatch(route)) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return _registryRead(
      'POST',
      '/api/v1/registry/registrations/$route',
      body: body,
      pending: cancellation,
    );
  }

  Future<http.Response> _registryRead(
    String method,
    String path, {
    Map<String, dynamic>? body,
    String? visibility,
    Completer<void>? pending,
    String? ifMatch,
  }) async {
    bool allowed() => switch (path) {
      '/api/v1/discovery/search' || '/api/v1/discovery/choices' => canDiscover,
      '/api/v1/discovery/concepts' => canExploreConcepts,
      '/api/v1/discovery/statistics' => canReadStatistics,
      _ => canReadRegistry,
    };
    if (_server == null || !allowed()) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    final generation = _sessionGeneration;
    final cancellation = pending ?? Completer<void>();
    final request = http.AbortableRequest(
      method,
      _server!.resolve(path),
      abortTrigger: cancellation.future,
    );
    if (administrator) {
      if (_adminSession != null) {
        request.headers['Authorization'] = 'Bearer $_adminSession';
      }
      if (body != null && _csrf != null) {
        request.headers['X-CSRF-Token'] = _csrf!;
      }
    } else {
      request.headers['Authorization'] = 'Bearer $_accessToken';
    }
    if (visibility != null) request.headers['Provider-Visibility'] = visibility;
    if (ifMatch != null) request.headers['If-Match'] = ifMatch;
    if (body != null) {
      request.headers['Content-Type'] = 'application/json';
      request.body = jsonEncode(body);
    }
    _registryRequests.add(cancellation);
    final http.Response response;
    try {
      response = await _send(request);
    } finally {
      _registryRequests.remove(cancellation);
    }
    if (generation != _sessionGeneration || !authenticated) {
      throw const AuthenticationException(AuthFailure.cancelled);
    }
    if (response.statusCode == 401) {
      _expire();
      throw const AuthenticationException(AuthFailure.expired);
    }
    if (response.statusCode == 403) unawaited(_recheckRegistrySession());
    if (!allowed()) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    return response;
  }

  Future<void> _recheckRegistrySession() async {
    try {
      if (administrator) {
        await checkAdministrator();
      } else {
        await refreshOrdinarySession();
      }
    } catch (_) {
      // The denied Registry response clears the workspace independently.
    }
  }

  Future<void> refreshAdministratorStatus() async {
    final response = await administratorRequest('GET', '/api/v1/admin/status');
    if (response.statusCode != 200) {
      throw const AuthenticationException(AuthFailure.server);
    }
    final status = jsonDecode(response.body) as Map<String, dynamic>;
    administratorBootstrap = status['bootstrap'] != false;
    administratorPermissionsReported =
        status['permissions'] is List &&
        (status['permissions'] as List).every(
          (item) => item is String && item.isNotEmpty,
        );
    administratorPermissions = (status['permissions'] as List<dynamic>? ?? [])
        .whereType<String>()
        .toSet();
    administratorRoles = (status['roles'] as List<dynamic>? ?? [])
        .whereType<String>()
        .toSet();
    administratorNavigation =
        (status['navigationPermissions'] as List<dynamic>? ?? [])
            .whereType<String>()
            .toSet();
    notifyListeners();
  }

  Future<void> refreshOrdinarySession() async {
    if (_accessToken == null || _server == null || administrator) return;
    final generation = _sessionGeneration;
    final request = http.Request(
      'GET',
      _server!.resolve('/api/v1/auth/session'),
    )..headers['Authorization'] = 'Bearer $_accessToken';
    final response = await _send(request);
    if (generation != _sessionGeneration) return;
    if (response.statusCode == 401) {
      _expire();
      return;
    }
    if (response.statusCode != 200) {
      throw const AuthenticationException(AuthFailure.server);
    }
    final identity = jsonDecode(response.body) as Map<String, dynamic>;
    if (identity['subject'] != subject) {
      throw const AuthenticationException(AuthFailure.forbidden);
    }
    accountState = identity['state'] as String?;
    effectivePermissions =
        (identity['effectivePermissions'] as List<dynamic>? ?? [])
            .whereType<String>()
            .toSet();
    registryRead = identity['registryRead'] == true;
    notifyListeners();
  }

  static String _random(int bytes) {
    final random = Random.secure();
    return base64Url
        .encode(List<int>.generate(bytes, (_) => random.nextInt(256)))
        .replaceAll('=', '');
  }

  @override
  void dispose() {
    clear();
    _client.close();
    super.dispose();
  }
}
