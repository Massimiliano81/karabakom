// SPDX-License-Identifier: Apache-2.0
import 'dart:convert';

import 'package:flutter/material.dart';
import 'studio_theme.dart';
import '../auth/auth_service.dart';
import '../l10n/app_localizations.dart';

/// Local Administrator view of the server-owned Identity Provider state.
class IdentityProviderScreen extends StatefulWidget {
  const IdentityProviderScreen({
    super.key,
    required this.authenticationService,
  });
  final AuthenticationService authenticationService;

  @override
  State<IdentityProviderScreen> createState() => IdentityProviderScreenState();
}

class IdentityProviderScreenState extends State<IdentityProviderScreen> {
  static const _route = '/api/v1/admin/identity-provider';
  static const _names = [
    'providerName',
    'issuer',
    'audience',
    'webClient',
    'desktopClient',
    'requiredScopes',
    'jwksFile',
  ];
  String _label(BuildContext context, int index) {
    final s = AppLocalizations.of(context)!;
    return [
      s.idpProviderName,
      s.idpIssuerUrl,
      s.idpAudience,
      s.idpWebClient,
      s.idpDesktopClient,
      s.idpScopes,
      s.idpKeysFile,
    ][index];
  }

  final _form = GlobalKey<FormState>();
  late final List<TextEditingController> _fields = List.generate(
    7,
    (_) => TextEditingController(),
  );
  Map<String, dynamic>? _state;
  Map<String, dynamic>? _test;
  Map<String, dynamic>? _importedKeys;
  String? _error;
  bool _loading = true,
      _testing = false,
      _saving = false,
      _importing = false,
      _dirty = false;
  int _epoch = 0;
  int _candidateVersion = 0;

  @override
  void initState() {
    super.initState();
    widget.authenticationService.addListener(_sessionChanged);
    for (final field in _fields) {
      field.addListener(_edited);
    }
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _load();
    });
  }

  void _sessionChanged() {
    if (!widget.authenticationService.administrator) {
      _epoch++;
      _test = null;
      _state = null;
    }
  }

  void _edited() {
    if (_loading) return;
    _candidateVersion++;
    setState(() {
      _dirty = true;
      _test = null;
    });
  }

  Map<String, dynamic> get _candidate => {
    for (var i = 0; i < _names.length; i++)
      _names[i]: i == 5
          ? _fields[i].text
                .trim()
                .split(RegExp(r'\s+'))
                .where((s) => s.isNotEmpty)
                .toList()
          : _fields[i].text.trim(),
  };

  Map<String, dynamic>? _object(Object? value) =>
      value is Map<String, dynamic> ? value : null;
  bool get _readOnly =>
      _state?['readOnly'] == true || _state?['conflict'] == true;
  bool get _lockedIdentity =>
      _object(_state?['persisted'])?['issuer'] is String &&
      (_object(_state?['persisted'])?['issuer'] as String).isNotEmpty;

  void _apply(Map<String, dynamic> state) {
    final values =
        _object(state['pending']) ??
        _object(state['persisted']) ??
        _object(state['runtime']) ??
        {};
    _loading = true;
    for (var i = 0; i < _fields.length; i++) {
      final value = values[_names[i]];
      _fields[i].text = value is List
          ? value.join(' ')
          : value is String
          ? value
          : '';
    }
    if (state['bootstrap'] == true && values.isEmpty && state['readOnly'] != true && state['conflict'] != true) {
      _fields[6].text = 'public-keys.json';
    }
    _state = state;
    _dirty = false;
    _test = null;
    _loading = false;
  }

  Future<Map<String, dynamic>> _request(
    String method,
    String path, [
    Map<String, dynamic>? body,
  ]) async {
    final s = AppLocalizations.of(context)!;
    final response = await widget.authenticationService.administratorRequest(
      method,
      path,
      body,
    );
    if (response.statusCode == 409) {
      throw _RequestFailure(s.idpConflictError);
    }
    if (response.statusCode == 403) {
      throw _RequestFailure(s.idpReadOnlyError);
    }
    if (response.statusCode != 200) {
      throw _RequestFailure('${s.idpRequestFailed} (${response.statusCode}).');
    }
    try {
      return jsonDecode(response.body) as Map<String, dynamic>;
    } catch (_) {
      throw _RequestFailure(s.idpInvalidResponse);
    }
  }

  Future<void> _load() async {
    final epoch = ++_epoch;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final state = await _request('GET', _route);
      if (!mounted || epoch != _epoch) return;
      setState(() {
        _apply(state);
        _importedKeys = null;
      });
    } catch (error) {
      if (!mounted || epoch != _epoch) return;
      setState(() {
        _error = _message(error);
        _loading = false;
      });
    }
  }

  Future<void> _refresh() async {
    if (_loading || _saving || _testing || _importing) return;
    if (await _confirmDiscard(refresh: true) && mounted) await _load();
  }

  Future<bool> canLeave() async =>
      !_saving && !_importing && await _confirmDiscard(refresh: false);

  Future<bool> _confirmDiscard({required bool refresh}) async {
    if (!_dirty) return true;
    final s = AppLocalizations.of(context)!;
    return await showDialog<bool>(
          context: context,
          builder: (context) => AlertDialog(
            title: Text(s.idpDiscardTitle),
            content: Text(refresh ? s.idpDiscardPrompt : s.idpLeavePrompt),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: Text(s.idpCancel),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: Text(refresh ? s.idpDiscardAction : s.usersDiscard),
              ),
            ],
          ),
        ) ??
        false;
  }

  String _message(Object error) => error is _RequestFailure
      ? error.message
      : error is AuthenticationException
      ? AppLocalizations.of(context)!.idpSessionError
      : AppLocalizations.of(context)!.idpNetworkError;

  String _statusLabel(BuildContext context, Object? status) {
    final s = AppLocalizations.of(context)!;
    return switch (status) {
      'passed' => s.idpPassed,
      'failed' => s.idpFailed,
      _ => s.idpNotVerified,
    };
  }

  Future<void> _runTest() async {
    if (_testing || _saving || _importing || !_form.currentState!.validate()) {
      return;
    }
    final epoch = _epoch;
    final candidateVersion = _candidateVersion;
    setState(() {
      _testing = true;
      _test = null;
      _error = null;
    });
    try {
      final result = await _request('POST', '$_route/test', {
        'candidate': _candidate,
      });
      if (!mounted ||
          epoch != _epoch ||
          candidateVersion != _candidateVersion) {
        return;
      }
      setState(() => _test = result);
    } catch (error) {
      if (!mounted ||
          epoch != _epoch ||
          candidateVersion != _candidateVersion) {
        return;
      }
      setState(() => _error = _message(error));
    } finally {
      if (mounted && epoch == _epoch) setState(() => _testing = false);
    }
  }

  Future<void> _save() async {
    if (_saving ||
        _testing ||
        _importing ||
        _readOnly ||
        !_form.currentState!.validate()) {
      return;
    }
    final revision = _state?['revision'];
    if (revision is! String) return;
    final epoch = _epoch;
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      await _request('POST', '$_route/save', {
        'revision': revision,
        'candidate': _candidate,
      });
      final state = await _request('GET', _route);
      if (!mounted || epoch != _epoch) return;
      setState(() => _apply(state));
    } catch (error) {
      if (!mounted || epoch != _epoch) return;
      setState(() => _error = _message(error));
    } finally {
      if (mounted && epoch == _epoch) setState(() => _saving = false);
    }
  }

  Future<void> _importKeys() async {
    if (_importing || _testing || _saving) return;
    final s = AppLocalizations.of(context)!;
    final epoch = _epoch;
    var input = '';
    final jwks = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.idpImportTitle),
        content: SizedBox(
          width: 520,
          child: TextField(
            onChanged: (value) => input = value,
            maxLines: 10,
            minLines: 5,
            decoration: InputDecoration(
              labelText: s.idpImportInput,
              border: OutlineInputBorder(),
              helperText: s.idpImportPrivate,
            ),
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: Text(s.idpCancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, input),
            child: Text(s.idpImportAction),
          ),
        ],
      ),
    );
    if (jwks == null || !mounted || epoch != _epoch) return;
    setState(() {
      _importing = true;
      _error = null;
      _test = null;
    });
    try {
      final result = await _request('POST', '$_route/keys', {
        'publicJwks': jwks,
        'revision': _state?['revision'],
      });
      final state = await _request('GET', _route);
      if (!mounted || epoch != _epoch) return;
      // Only refresh the revision and staged key metadata. Keep the form draft.
      if (_fields[6].text.trim().isEmpty) _fields[6].text = 'public-keys.json';
      setState(() {
        _state = state;
        _candidateVersion++;
        _importedKeys = result;
        _test = null;
      });
    } catch (error) {
      if (!mounted || epoch != _epoch) return;
      setState(() => _error = _message(error));
    } finally {
      if (mounted && epoch == _epoch) setState(() => _importing = false);
    }
  }

  String? _validate(int i, String? raw) {
    final s = AppLocalizations.of(context)!;
    final value = raw?.trim() ?? '';
    if (i == 1) {
      final uri = Uri.tryParse(value);
      if (uri == null ||
          uri.scheme != 'https' ||
          uri.host.isEmpty ||
          uri.userInfo.isNotEmpty ||
          uri.hasQuery ||
          uri.hasFragment) {
        return s.idpIssuerError;
      }
    } else if (i == 2 && value.isEmpty) {
      return s.idpAudienceError;
    } else if (i == 5 && value.isEmpty) {
      return s.idpScopesError;
    } else if (i == 6 && !RegExp(r'^[A-Za-z0-9_-]+\.json$').hasMatch(value)) {
      return s.bootPath;
    }
    if (value.length > 1024 || value.runes.any((r) => r < 32 || r == 127)) {
      return s.idpFieldError;
    }
    return null;
  }

  Widget _banner(BuildContext context) {
    final s = AppLocalizations.of(context)!;
    final state = _state!;
    final status = state['status'] as String? ?? 'configurationInvalid';
    final pending = state['pendingActivation'] == true;
    final text = switch (status) {
      'configured' => s.idpConfigured,
      'notConfigured' => s.idpNotConfigured,
      'restartRequired' => pending ? s.idpPending : s.idpRestart,
      'readOnly' => s.idpReadOnly,
      _ => s.idpInvalid,
    };
    final source = state['pending'] != null
        ? s.idpSourcePending
        : state['persisted'] != null
        ? s.idpSourcePersisted
        : state['runtime'] != null
        ? s.idpSourceRuntime
        : s.idpSourceEmpty;
    return Card.filled(
      color: status == 'configurationInvalid'
          ? const Color(0xFFFFECEC)
          : const Color(0xFFE7F4EE),
      child: Padding(
        padding: const EdgeInsets.all(StudioLayout.section),
        child: Row(
          children: [
            Icon(
              status == 'configurationInvalid'
                  ? Icons.error_outline
                  : Icons.info_outline,
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(text),
                  Text(
                    '${s.idpSourceLabel}: $source. ${s.idpRuntimeLabel}: ${state['runtime'] == null ? s.idpNotConfiguredWord : s.idpConfiguredWord}. ${s.idpPersistedLabel}: ${state['persisted'] == null ? s.idpNotConfiguredWord : s.idpConfiguredWord}.',
                  ),
                  if (state['conflict'] == true) Text(s.idpPendingConflict),
                  if (state['readOnly'] == true)
                    Text(s.idpInstallationReadOnly),
                  if (state['cleanupRequired'] == true) Text(s.idpCleanupShort),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _section(BuildContext context, String title, List<Widget> children) =>
      Card.outlined(
        child: Padding(
          padding: const EdgeInsets.all(StudioLayout.section),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                title,
                style: Theme.of(
                  context,
                ).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: StudioLayout.section),
              ...children,
            ],
          ),
        ),
      );

  Widget _configuration(
    BuildContext context,
  ) => _section(context, AppLocalizations.of(context)!.idpConfigTitle, [
    ConstrainedBox(
      constraints: const BoxConstraints(maxWidth: 640),
      child: Form(
        key: _form,
        child: Column(
          children: [
            for (var i = 0; i < _fields.length; i++)
              Padding(
                padding: const EdgeInsets.only(bottom: 14),
                child: TextFormField(
                  controller: _fields[i],
                  readOnly:
                      _readOnly ||
                      _saving ||
                      (_lockedIdentity && (i == 1 || i == 2)),
                  keyboardType: i == 1 ? TextInputType.url : TextInputType.text,
                  decoration: InputDecoration(
                    labelText: _label(context, i),
                    border: const OutlineInputBorder(),
                    helperMaxLines: 4,
                    errorMaxLines: 3,
                    helperText: i == 5
                        ? AppLocalizations.of(context)!.idpScopesHint
                        : i == 6
                        ? AppLocalizations.of(context)!.bootFile
                        : null,
                  ),
                  validator: (value) => _validate(i, value),
                ),
              ),
          ],
        ),
      ),
    ),
    if (_lockedIdentity)
      Text(AppLocalizations.of(context)!.idpIdentityMigration),
    if (_dirty)
      Padding(
        padding: EdgeInsets.only(top: 10),
        child: Text(AppLocalizations.of(context)!.idpUnsaved),
      ),
    if (_state?['bootstrap'] == true && !_readOnly)
      TextButton.icon(
        onPressed: _importing || _testing || _saving ? null : _importKeys,
        icon: const Icon(Icons.upload_file),
        label: Text(
          _importing
              ? AppLocalizations.of(context)!.idpImporting
              : AppLocalizations.of(context)!.idpImportKeys,
        ),
      ),
    if (_state?['bootstrap'] != true)
      Text(AppLocalizations.of(context)!.idpExistingRotation),
    if (_object(_importedKeys) case final imported?)
      Text(
        '${AppLocalizations.of(context)!.idpStagedKeyIds}: ${(imported['keyIds'] as List? ?? []).join(', ')}',
      ),
    if (_object(_state?['verificationKeys']) case final keys?)
      Text(
        '${AppLocalizations.of(context)!.idpLocalKeys}: ${_statusLabel(context, keys['status'])} — ${keys['message']}${keys['keyIds'] is List ? ' (${AppLocalizations.of(context)!.idpKeyIds}: ${(keys['keyIds'] as List).join(', ')})' : ''}',
      ),
  ]);

  Widget _results(
    BuildContext context,
  ) => _section(context, AppLocalizations.of(context)!.idpTestTitle, [
    if (_testing) const LinearProgressIndicator(),
    if (_test == null) Text(AppLocalizations.of(context)!.idpNoTest),
    if (_test != null) ...[
      for (final entry in [
        ('configuration', AppLocalizations.of(context)!.idpConfigurationCheck),
        (
          'verificationKeys',
          AppLocalizations.of(context)!.idpVerificationKeysCheck,
        ),
        ('discovery', AppLocalizations.of(context)!.idpDiscoveryCheck),
        ('tokenProfile', AppLocalizations.of(context)!.idpTokenProfileCheck),
        (
          'clientRegistration',
          AppLocalizations.of(context)!.idpClientRegistrationCheck,
        ),
      ])
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(
                switch (_object(_test![entry.$1])?['status']) {
                  'passed' => Icons.check_circle,
                  'failed' => Icons.cancel,
                  _ => Icons.help_outline,
                },
                color: switch (_object(_test![entry.$1])?['status']) {
                  'passed' => Colors.green,
                  'failed' => Colors.red,
                  _ => Colors.grey,
                },
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      '${entry.$2}: ${_statusLabel(context, _object(_test![entry.$1])?['status'])}',
                    ),
                    Text('${_object(_test![entry.$1])?['message'] ?? ''}'),
                  ],
                ),
              ),
            ],
          ),
        ),
      Text(
        '${AppLocalizations.of(context)!.idpDisposition}: ${_statusLabel(context, _test!['disposition'])}',
        style: const TextStyle(fontWeight: FontWeight.bold),
      ),
      if (_object(_test!['discovery'])?['message'] ==
          'Issuer host is not allowed for discovery testing')
        ...[
          Text('${AppLocalizations.of(context)!.bootHost} ${_issuerEndpoint()}'),
          Text(AppLocalizations.of(context)!.idpAllowlist),
          Text(AppLocalizations.of(context)!.bootToken),
        ],
    ],
  ]);

  String _issuerEndpoint() {
    final uri = Uri.parse(_fields[1].text.trim());
    final host = uri.host.contains(':') ? '[${uri.host}]' : uri.host;
    return '$host:${uri.port}';
  }

  Widget _prerequisites(AppLocalizations s, List blockers) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Text(s.bootChecks, style: Theme.of(context).textTheme.titleSmall),
      if (blockers.isEmpty) Text(s.bootReady) else ...[
        Text(s.bootMissing),
        for (final code in blockers)
          Text('• ${switch (code) {
            'RUNTIME_DISABLED' => 'Runtime',
            'DISCOVERY_DISABLED' => s.bootDiscovery,
            'TDB2_NOT_CONFIGURED' => s.bootStorage,
            _ => s.idpInvalid,
          }}'),
      ],
      const SizedBox(height: 12),
    ],
  );

  Widget _guidance(
    BuildContext context,
  ) => _section(context, AppLocalizations.of(context)!.idpGuidanceTitle, [
    if (_state?['mcpBlockers'] case final List blockers)
      _prerequisites(AppLocalizations.of(context)!, blockers),
    Text(
      _state?['pendingActivation'] == true
          ? AppLocalizations.of(context)!.idpPendingGuidance
          : AppLocalizations.of(context)!.idpSavingGuidance,
    ),
    const SizedBox(height: 12),
    ExpansionTile(
      title: Text(AppLocalizations.of(context)!.idpOperatorSteps),
      children: [
        Text(AppLocalizations.of(context)!.idpActivationEntry),
        const SelectableText(
          "docker compose run --rm --no-deps --entrypoint java karabakom -cp '/opt/karabakom/lib/*' org.karabakom.registration.IdentityProviderActivation /var/lib/karabakom --mcp",
        ),
        const SizedBox(height: 8),
        const SelectableText(
          'docker compose run --rm --no-deps --entrypoint sh karabakom -c \'umask 077; exec java -cp "/opt/karabakom/lib/*" org.karabakom.persistence.StoreInitialization /var/lib/karabakom\'',
        ),
        if (_state?['cleanupRequired'] == true)
          Padding(
            padding: EdgeInsets.only(top: 12),
            child: Text(AppLocalizations.of(context)!.idpCleanup),
          ),
      ],
    ),
  ]);

  @override
  Widget build(BuildContext context) {
    if (_loading && _state == null) {
      return const Center(child: CircularProgressIndicator());
    }
    if (_state == null) {
      return Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(AppLocalizations.of(context)!.identityProvider),
          Text(_error ?? AppLocalizations.of(context)!.idpLoadError),
          TextButton(
            onPressed: _load,
            child: Text(AppLocalizations.of(context)!.idpRetry),
          ),
        ],
      );
    }
    return LayoutBuilder(
      builder: (context, constraints) {
        final wide = constraints.maxWidth >= 900;
        final heading = Wrap(
          alignment: WrapAlignment.spaceBetween,
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: StudioLayout.section,
          runSpacing: 12,
          children: [
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  AppLocalizations.of(context)!.identityProvider,
                  style: Theme.of(context).textTheme.headlineMedium?.copyWith(
                    fontWeight: FontWeight.w700,
                  ),
                ),
                Text(AppLocalizations.of(context)!.idpDescription),
              ],
            ),
            Wrap(
              spacing: 10,
              children: [
                OutlinedButton.icon(
                  onPressed: _testing || _saving || _importing
                      ? null
                      : _runTest,
                  icon: const Icon(Icons.play_arrow),
                  label: Text(
                    _testing
                        ? AppLocalizations.of(context)!.idpTesting
                        : AppLocalizations.of(context)!.idpTestAction,
                  ),
                ),
                FilledButton.icon(
                  onPressed: _readOnly || _saving || _testing || _importing
                      ? null
                      : _save,
                  icon: const Icon(Icons.save_outlined),
                  label: Text(
                    _saving
                        ? AppLocalizations.of(context)!.idpSaving
                        : AppLocalizations.of(context)!.idpSaveAction,
                  ),
                ),
              ],
            ),
            IconButton(
              onPressed: _loading || _saving || _testing || _importing
                  ? null
                  : _refresh,
              tooltip: AppLocalizations.of(context)!.idpRefresh,
              icon: const Icon(Icons.refresh),
            ),
          ],
        );
        return Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            heading,
            const SizedBox(height: StudioLayout.section),
            _banner(context),
            if (_error != null)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 10),
                child: Semantics(
                  liveRegion: true,
                  child: Text(
                    _error!,
                    style: TextStyle(
                      color: Theme.of(context).colorScheme.error,
                    ),
                  ),
                ),
              ),
            const SizedBox(height: StudioLayout.section),
            if (wide)
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Expanded(flex: 3, child: _configuration(context)),
                  const SizedBox(width: 20),
                  Expanded(
                    flex: 2,
                    child: Column(
                      children: [
                        _results(context),
                        const SizedBox(height: StudioLayout.section),
                        _guidance(context),
                      ],
                    ),
                  ),
                ],
              )
            else
              Column(
                children: [
                  _configuration(context),
                  const SizedBox(height: StudioLayout.section),
                  _results(context),
                  const SizedBox(height: StudioLayout.section),
                  _guidance(context),
                ],
              ),
          ],
        );
      },
    );
  }

  @override
  void dispose() {
    _epoch++;
    widget.authenticationService.removeListener(_sessionChanged);
    for (final field in _fields) {
      field.removeListener(_edited);
      field.dispose();
    }
    super.dispose();
  }
}

class _RequestFailure implements Exception {
  const _RequestFailure(this.message);
  final String message;
}
