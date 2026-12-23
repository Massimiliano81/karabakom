// SPDX-License-Identifier: Apache-2.0
import 'dart:async';
import 'dart:math';
import 'package:flutter/material.dart';
import '../l10n/app_localizations.dart';
import '../l10n/app_localizations_en.dart';
import 'api.dart';
import 'usage.dart';

typedef AiRecord = Map<String, dynamic>;

String _inferenceDetails(AiRecord record) => [
  if (record['responseModel'] case String model) ' · Response model $model',
  if (record['inputTokens'] case int count) ' · Input tokens $count',
  if (record['outputTokens'] case int count) ' · Output tokens $count',
].join();

class AiWorkspace extends StatefulWidget {
  const AiWorkspace({super.key, required this.api});
  final AiApi api;
  @override
  AiWorkspaceState createState() => AiWorkspaceState();
}

String _uuid() {
  final random = Random.secure();
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replaceAllMapped(
    RegExp('[xy]'),
    (m) => (m[0] == 'x' ? random.nextInt(16) : 8 + random.nextInt(4))
        .toRadixString(16),
  );
}

String _failure(Object e, AppLocalizations strings) {
  if (e is AiFailure) {
    final reasons = {
      'invalid_endpoint': strings.aiBadEndpoint,
      'https_required': strings.aiPublicHttps,
      'http_authorization_required': strings.aiHttpRequired,
      'destination_denied': strings.aiDenied,
      'policy_missing': strings.aiMissingPolicy,
      'http_credentials': strings.aiHttpCredentials,
      'unsupported_auth': strings.aiBadAuth,
      'invalid_model': strings.aiBadModel,
      'invalid_name': strings.aiBadName,
      'AUTHENTICATION': strings.aiAuthenticationFailed,
      'TLS': strings.aiTLSFailure,
      'POLICY': strings.aiNetworkPolicyRejectedTheDestination,
      'TIMEOUT': strings.aiTimeout,
      'UNAVAILABLE': strings.aiNetworkOrProviderUnavailable,
      'RATE_LIMIT': strings.aiRateLimit,
      'UNSUPPORTED': strings.aiUnsupportedOperation,
      'PROTOCOL': strings.aiProviderProtocol,
      'CATALOG_INVALID': strings.aiInvalidCatalog,
      'REJECTED': strings.aiProviderRejectedRequest,
      'BUSY': strings.aiDiagnosticCapacityReached,
      'STALE': strings.aiConfigurationChanged,
      'invalid_response': strings.aiInvalidResponse,
    };
    return reasons[e.code] ??
        switch (e.status) {
          400 => strings.aiInvalidSettingsCheckTheName,
          401 || 403 => strings.aiAccessDeniedCheckTheSession,
          409 => strings.aiConflictCheckNameInstallationKeys,
          412 || 428 => strings.aiReconfirm,
          429 => strings.aiRateLimit,
          504 => strings.aiTimeout,
          _ => strings.aiServiceUnavailable,
        };
  }
  return strings.aiUnexpectedResponse;
}

class AiWorkspaceState extends State<AiWorkspace> {
  final providers = GlobalKey<_ProvidersState>();
  final usage = GlobalKey<UsageState>();
  bool showingUsage = false;
  Future<bool> canLeave() async => showingUsage
      ? await usage.currentState?.canLeave() ?? false
      : await providers.currentState?.canLeave() ?? false;
  Future<void> switchTab(bool next) async {
    if (next == showingUsage || !await canLeave() || !mounted) return;
    setState(() => showingUsage = next);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context) ?? AppLocalizationsEn();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            for (final next in [false, true])
              Expanded(
                child: Semantics(
                  selected: next == showingUsage,
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      border: Border(
                        bottom: BorderSide(
                          width: 2,
                          color: next == showingUsage
                              ? Theme.of(context).colorScheme.primary
                              : Theme.of(context).dividerColor,
                        ),
                      ),
                    ),
                    child: TextButton(
                      onPressed: () => switchTab(next),
                      child: Text(next ? s.aiUsageTab : s.aiProvidersTab),
                    ),
                  ),
                ),
              ),
          ],
        ),
        Expanded(
          child: showingUsage
              ? Usage(
                  key: usage,
                  api: widget.api,
                  onProviders: () => switchTab(false),
                )
              : _Providers(key: providers, api: widget.api),
        ),
      ],
    );
  }
}

class _Providers extends StatefulWidget {
  const _Providers({super.key, required this.api});
  final AiApi api;
  @override
  State<_Providers> createState() => _ProvidersState();
}

class _ProvidersState extends State<_Providers> {
  AppLocalizations strings = AppLocalizationsEn();

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    strings = AppLocalizations.of(context) ?? AppLocalizationsEn();
  }

  AiApi get api => widget.api;
  final secret = TextEditingController(),
      password = TextEditingController(),
      copyName = TextEditingController();
  final fields = {
    for (final key in ['name', 'description', 'endpoint', 'model'])
      key: TextEditingController(),
  };
  AiRecord? snapshot, selected, intent;
  AiRecord get profile => profiles.firstWhere((p) => p['id'] == preset);
  List<AiRecord> profiles = [];
  String preset = '', zone = '', message = '', diagnostic = '';
  final results = <(String, int), String>{};
  (String, int) get binding => (id!, selected!['version'] as int);
  bool dirty = false, busy = false, blocked = false, copying = false;
  String? get id => selected?['id'];
  bool get locked => selected?['active'] == true;
  bool get supported => profile['implemented'] == true;
  bool get present => selected?['credentialPresent'] == true;
  bool none = false, allowHttp = false;
  bool get eligible =>
      supported &&
      zone != 'public' &&
      const {'custom', 'vllm', 'lmstudio', 'ollama'}.contains(preset);
  String get endpoint => fields['endpoint']!.text;
  bool get http => endpoint.toLowerCase().startsWith('http:');
  final errors = <String, String>{};

  void edit({bool resetHttp = false}) {
    // A saved approval belongs to the persisted grant, never to a new edit.
    if (!dirty || resetHttp) allowHttp = false;
    dirty = true;
    errors.clear();
    diagnostic = '';
    if (!eligible) none = false;
  }

  Future<void> authorizeHttp(bool? value) async {
    final target = (preset, zone, endpoint, fields['model']!.text);
    if (value == true &&
        !await confirm(
          '${strings.aiAllowHttp}?\n$zone · $endpoint · ${fields['model']!.text}\n${strings.aiHttpWarning}',
        )) {
      return;
    }
    if (!mounted || target != (preset, zone, endpoint, fields['model']!.text)) {
      return;
    }
    setState(() {
      edit();
      allowHttp = value == true;
    });
  }

  void save() {
    final name = fields['name']!.text, model = fields['model']!.text;
    final description = fields['description']!.text;
    final uri = Uri.tryParse(endpoint);
    setState(() {
      errors.clear();
      if (!RegExp(r'^[A-Za-z0-9][A-Za-z0-9 ._-]{0,79}$').hasMatch(name) ||
          name.trim() != name) {
        errors['name'] = strings.aiBadName;
      }
      if (description.length > 240 ||
          description.contains(RegExp(r'[\x00-\x1f\x7f-\x9f]'))) {
        errors['description'] = strings.aiBadDescription;
      }
      if (!RegExp(r'^[A-Za-z0-9][A-Za-z0-9_.:/-]{0,127}$').hasMatch(model) ||
          model.contains('..')) {
        errors['model'] = strings.aiBadModel;
      }
      if (http && zone == 'public') {
        errors['endpoint'] = strings.aiPublicHttps;
      } else if (uri == null ||
          uri.host.isEmpty ||
          !{'https', 'http'}.contains(uri.scheme) ||
          uri.userInfo.isNotEmpty ||
          uri.hasFragment ||
          uri.hasQuery ||
          endpoint.endsWith('/') ||
          endpoint.contains(RegExp(r'[\s{}]'))) {
        errors['endpoint'] = strings.aiBadEndpoint;
      } else if (http) {
        if (!allowHttp) errors['endpoint'] = strings.aiHttpRequired;
        if (!none) errors['authentication'] = strings.aiHttpCredentials;
      }
    });
    if (errors.isNotEmpty) return;
    change(
      id != null ? 'PATCH' : 'POST',
      id != null ? '/$id' : '',
      body: {
        'preset': preset,
        'zone': zone,
        if (none) 'authentication': 'none',
        if (http) 'allowInsecureHttp': allowHttp,
        for (final e in fields.entries) e.key: e.value.text,
      },
      warning: present ? strings.aiSaveEditsAndRemoveThe : null,
    );
  }

  AiRecord? get active => snapshot?['activeItem'];
  Completer<bool>? decision;
  String question = '';
  List<AiRecord>? audit;
  int offset = 0, total = 0;
  bool filtered = false;
  @override
  void initState() {
    super.initState();
    run(load);
  }

  void clearEntry() {
    secret.clear();
    password.clear();
    intent = null;
    copyName.clear();
    copying = false;
  }

  @override
  void dispose() {
    if (decision != null) {
      decision!.complete(false);
    }
    for (final c in [...fields.values, secret, password, copyName]) {
      c.clear();
      c.dispose();
    }
    super.dispose();
  }

  Future<bool> confirm(String text) {
    if (decision != null || !mounted) return Future.value(false);
    setState(() {
      question = text;
      decision = Completer<bool>();
    });
    return decision!.future;
  }

  void answer(bool value) {
    setState(() {
      decision!.complete(value);
      decision = null;
    });
  }

  Future<bool> canLeave() async {
    if (decision != null || busy) return false;
    clearEntry();
    setState(() {});
    return !dirty || await confirm(strings.aiDiscardPrompt);
  }

  Future<void> run(Future<void> Function() task) async {
    if (busy || !mounted) return;
    setState(() {
      busy = true;
      message = '';
    });
    try {
      await task();
    } catch (e) {
      if (!mounted) return;
      clearEntry();
      if (e is AiFailure && (e.status == 401 || e.status == 403)) {
        snapshot = null;
        selected = null;
        profiles = [];
        results.clear();
        audit = null;
        diagnostic = '';
        dirty = false;
        for (final c in fields.values) {
          c.clear();
        }
      }
      if (dirty &&
          e is AiFailure &&
          aiValidationFields.containsKey(e.code) &&
          e.status == 400) {
        edit(resetHttp: true);
        errors[aiValidationFields[e.code]!] = _failure(e, strings);
        return;
      }
      blocked = true;
      message =
          '${_failure(e, strings)}. Reload and inspect audit before retrying.';
    } finally {
      if (mounted) {
        setState(() {
          busy = false;
        });
      }
    }
  }

  Future<void> load([String? focus]) async {
    final data = await api.request('GET', '?limit=100');
    if (profiles.isEmpty) {
      final list = await api.request('GET', '/presets');
      profiles = (list['items'] as List).cast<AiRecord>();
    }
    if (!mounted) return;

    final rows = (data['items'] as List).cast<AiRecord>();
    final names = profiles.map((p) => p['id']).toSet();
    if (profiles.isEmpty ||
        names.length != profiles.length ||
        profiles.any(
          (p) =>
              p['id'] is! String ||
              p['label'] is! String ||
              p['base'] is! String,
        ) ||
        rows.any(
          (r) =>
              !names.contains(r['preset']) ||
              !zonesFor(r['preset']).contains(r['zone']) ||
              r['id'] is! String ||
              r['version'] is! int ||
              (r['description'] != null && r['description'] is! String) ||
              r['name'] is! String ||
              r['endpoint'] is! String ||
              r['model'] is! String,
        ) ||
        data['revision'] is! int ||
        data['generation'] is! int ||
        rows.map((r) => r['id']).toSet().length != rows.length) {
      throw const AiFailure(0, 'invalid_response');
    }
    results.removeWhere(
      (key, _) => !rows.any((r) => r['id'] == key.$1 && r['version'] == key.$2),
    );
    snapshot = data;
    blocked = false;
    select(
      focus == null
          ? rows.firstOrNull
          : rows.where((r) => r['id'] == focus).firstOrNull,
    );
  }

  void select(AiRecord? row) {
    clearEntry();
    audit = null;
    filtered = false;
    dirty = false;
    selected = row;
    errors.clear();
    none = row?['authentication'] == 'none';
    allowHttp =
        row?['allowInsecureHttp'] == true && row?['policyBlocked'] != true;
    diagnostic = id == null ? '' : results[binding] ?? '';
    preset = row?['preset'] ?? profiles.first['id'];
    zone = row?['zone'] ?? zones.first;
    for (final entry in fields.entries) {
      entry.value.text =
          row?[entry.key] ?? (entry.key == 'endpoint' ? profile['base'] : '');
    }
  }

  List<String> get zones => zonesFor(preset);
  List<String> zonesFor(String type) => switch (type) {
    'custom' => ['private', 'local', 'public'],
    'ollama' || 'vllm' || 'lmstudio' => ['private', 'local'],
    _ => ['public'],
  };
  Future<AiRecord> send(String method, String path, [AiRecord? body]) =>
      api.request(method, path, body: body, revision: snapshot!['revision']);
  Future<void> change(
    String method,
    String path, {
    AiRecord? body,
    String? warning,
  }) async {
    if (warning != null && !await confirm(warning)) return;
    await run(() async {
      final res = await send(method, path, body);
      if (mounted) await load(res['item']?['id'] ?? id);
    });
  }

  String describe(AiRecord? item) => item == null
      ? strings.aiNone
      : "${item['name']} · ${item['preset']} · ${item['zone']} · v${item['version']}\n${item['endpoint']} · ${item['model']}";
  void switchProvider() {
    final old = active, next = locked ? null : selected;
    final external =
        old != null && old['zone'] != 'public' && next?['zone'] == 'public';
    change(
      'PUT',
      '/activation',
      body: {
        'generation': snapshot!['generation'],
        'oldId': old?['id'] ?? '',
        'oldVersion': old?['version'] ?? 0,
        'newId': next?['id'] ?? '',
        'newVersion': next?['version'] ?? 0,
      },
      warning:
          "${external ? 'Warning · Private to public transmission boundary\n' : ''}Current: ${describe(old)}\nProposed: ${describe(next)}\n"
          "This replaces the installation-wide selection. Sharing permission is cleared. ${strings.aiActivationNote} Deactivation leaves diagnostics available.",
    );
  }

  void enroll() => run(() async {
    final result = await send('POST', '/$id/credential-intent', {});
    if (mounted) intent = result;
  });
  void submit() {
    final body = {
      'intent': intent!['intent'],
      'secret': secret.text,
      if (intent!['clientPasswordRequired'] == true)
        'clientPassword': password.text,
    };
    setState(clearEntry);
    change('PUT', '/$id/credential', body: body);
  }

  Future<void> test(String operation) async {
    if (!await confirm(
      "Run $operation against ${describe(selected)}?\nThe server may transmit synthetic diagnostic data externally and incur costs. No business content is sent.",
    )) {
      return;
    }
    await run(() async {
      final timer = Stopwatch()..start();
      try {
        final result = await send('POST', '/$id/$operation', {
          'confirm': true,
          'requestId': _uuid(),
        });
        final duration = timer.elapsedMilliseconds;
        final outcome = switch (result['outcome']) {
          'OK' => strings.aiSuccessful,
          'TLS_ONLY' => strings.aiTLSReachableOnly,
          _ => throw const AiFailure(0, 'invalid_response'),
        };
        final models = (result['models'] as List? ?? []).join(', ');
        if (!mounted) return;
        final original = binding;
        final target = id;
        await load(target);
        if (id == target && binding == original) {
          results[binding] = diagnostic =
              '$operation · $outcome · $duration ms${models.isEmpty ? '' : ' · $models'}${_inferenceDetails(result)}';
        }
      } catch (e) {
        results[binding] = diagnostic =
            '$operation · ${_failure(e, strings)} · ${timer.elapsedMilliseconds} ms';
        rethrow;
      }
    });
  }

  void history(int start, {bool? filter}) => run(() async {
    final byId = filter ?? filtered;
    final result = await api.request(
      'GET',
      '/audit?offset=$start&limit=20${byId ? '&id=$id' : ''}',
    );
    if (audit == null || filter != null) total = result['total'];
    filtered = byId;
    offset = start;
    audit = (result['items'] as List)
        .cast<AiRecord>()
        .where((e) => e['sequence'] <= total)
        .toList();
  });

  Widget button(String label, VoidCallback? action) =>
      OutlinedButton(onPressed: action, child: Text(label));
  Widget group(List<Widget> children) => Wrap(
    spacing: 8,
    runSpacing: 6,
    crossAxisAlignment: WrapCrossAlignment.center,
    children: children,
  );
  Widget heading(String text) => Padding(
    padding: const EdgeInsets.only(top: 10, bottom: 6),
    child: Text(text, style: Theme.of(context).textTheme.titleSmall),
  );
  Widget input(String key, String label, {bool fixed = false}) => TextField(
    controller: fields[key],
    readOnly: locked || fixed,
    decoration: InputDecoration(
      labelText: label,
      errorText: errors[key],
      errorMaxLines: 5,
      isDense: true,
      border: const OutlineInputBorder(),
    ),
    onChanged: (_) => setState(() {
      edit(resetHttp: key == 'endpoint' || key == 'model');
    }),
  );
  Widget dropdown(
    String label,
    String? value,
    Map<String, String> options,
    ValueChanged<String>? choose,
  ) => InputDecorator(
    decoration: InputDecoration(
      labelText: label,
      isDense: true,
      border: const OutlineInputBorder(),
      contentPadding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
    ),
    child: DropdownButtonHideUnderline(
      child: DropdownButton<String>(
        value: value,
        hint: Text(strings.aiNewConfiguration),
        isExpanded: true,
        isDense: true,
        itemHeight: 48,
        items: [
          for (final e in options.entries)
            DropdownMenuItem(
              value: e.key,
              child: Text(e.value, overflow: TextOverflow.ellipsis),
            ),
        ],
        onChanged: choose == null ? null : (v) => choose(v!),
      ),
    ),
  );
  Widget grid(List<Widget> children) => LayoutBuilder(
    builder: (_, box) {
      final n = min(children.length, max(1, (box.maxWidth / 260).floor()));
      return Wrap(
        spacing: 10,
        runSpacing: 12,
        children: [
          for (final child in children)
            SizedBox(width: (box.maxWidth - 10 * (n - 1)) / n, child: child),
        ],
      );
    },
  );
  Widget protected(String label, TextEditingController c) => TextField(
    controller: c,
    obscureText: true,
    onChanged: (_) => setState(() {}),
    enableSuggestions: false,
    autocorrect: false,
    enableIMEPersonalizedLearning: false,
    autofillHints: null,
    enableInteractiveSelection: false,
    decoration: InputDecoration(
      labelText: label,
      border: const OutlineInputBorder(),
      isDense: true,
    ),
  );
  List<Widget> credentials() => [
    heading(
      present ? strings.aiReplaceCredentials : strings.aiConfigureCredentials,
    ),
    Text(describe(selected)),
    Text(strings.aiSubmitOnlyANewCredential),
    const SizedBox(height: 12),
    protected(strings.aiNewSecret, secret),
    if (intent!['clientPasswordRequired'] == true)
      protected(strings.aiClientIdentityPassword, password),
    group([
      FilledButton(
        onPressed:
            secret.text.isEmpty ||
                (intent!['clientPasswordRequired'] == true &&
                    password.text.isEmpty)
            ? null
            : submit,
        child: Text(
          present ? strings.aiConfirmReplacement : strings.aiSubmitCredential,
        ),
      ),
      button(strings.aiCancel, () => setState(clearEntry)),
    ]),
  ];
  List<Widget> auditView() => [
    heading(strings.aiAuditHistory),
    group([
      button(
        strings.aiBackToConfiguration,
        () => setState(() {
          audit = null;
        }),
      ),
      if (id != null)
        button(
          filtered ? strings.aiAllConfigurations : strings.aiSelectedOnly,
          () => history(0, filter: !filtered),
        ),
      button(
        strings.aiPrevious,
        offset > 0 ? () => history(offset - 20) : null,
      ),
      Text('${min(offset + 1, total)}–${min(offset + 20, total)} of $total'),
      button(
        strings.aiNext,
        offset + 20 < total ? () => history(offset + 20) : null,
      ),
    ]),
    if (audit!.isEmpty) Text(strings.aiNoMatchingEventsInThis),
    for (final event in audit!)
      ListTile(
        dense: true,
        contentPadding: EdgeInsets.zero,
        title: Text(
          "${event['operation']} · ${event['outcome']} · ${event['actor']}",
        ),
        subtitle: Text(
          "${DateTime.fromMillisecondsSinceEpoch(event['timestamp'] * 1000, isUtc: true)} · ${event['id'] ?? strings.aiInstallation} · v${event['version']}${_inferenceDetails(event)}",
        ),
      ),
  ];
  List<Widget> form() {
    final saved = id != null;
    final ready = saved && !dirty && !blocked;
    final canTest =
        ready &&
        supported &&
        (none || present) &&
        (!http || allowHttp && none) &&
        selected?['policyBlocked'] != true;
    final rows = (snapshot!['items'] as List).cast<AiRecord>();
    final verified = selected?['verified'] == true;
    return [
      grid([
        dropdown(
          strings.aiSavedConfiguration,
          id,
          {
            for (final r in rows)
              r['id']:
                  "${r['name']} · ${r['active'] ? strings.aiActive : strings.aiInactive}",
          },
          blocked
              ? null
              : (v) async {
                  if (await canLeave() && mounted) {
                    setState(
                      () => select(rows.firstWhere((r) => r['id'] == v)),
                    );
                  }
                },
        ),
        group([
          button(
            strings.aiAddConfiguration,
            blocked
                ? null
                : () async {
                    if (await canLeave() && mounted) {
                      setState(() => select(null));
                    }
                  },
          ),
          button(strings.aiAuditHistory, () => history(0)),
        ]),
      ]),
      if (rows.isEmpty) Text(strings.aiNoSavedConfigurations),
      group([
        Text(locked ? strings.aiActive : strings.aiInactive),
        Text(verified ? strings.aiInferenceVerified : strings.aiNotVerified),
        if (saved) ...[
          button(
            locked ? strings.aiDeactivate : strings.aiActivate,
            ready &&
                    (locked ||
                        supported &&
                            verified &&
                            (!none ||
                                selected?['semanticCapable'] == true &&
                                    (!http || allowHttp && zone == 'private')))
                ? switchProvider
                : null,
          ),
          button(
            strings.aiDuplicate,
            ready && !none
                ? () => setState(() {
                    copying = true;
                  })
                : null,
          ),
          button(
            strings.aiDelete,
            ready && !locked
                ? () => change(
                    'DELETE',
                    '/$id',
                    warning:
                        'Delete ${describe(selected)} and its credentials?',
                  )
                : null,
          ),
        ],
      ]),
      if (locked) Text(strings.aiDeactivateToEditOrRotate),
      if (!supported) Text(strings.aiAWSBedrockConfigurationOnlyNative),
      if (selected?['policyBlocked'] == true)
        Text(
          none
              ? strings.aiReviewPolicy
              : strings.aiNetworkPolicyBlockedReviewThe,
        ),
      heading(strings.aiGeneral),
      grid([
        dropdown(
          strings.aiProviderType,
          preset,
          {
            for (final p in profiles)
              p['id']:
                  "${switch (p['id']) {
                    'custom' => strings.aiCustom,
                    'ollama' || 'vllm' || 'lmstudio' => strings.aiSelfHosted,
                    _ => strings.aiHosted,
                  }} · ${p['label']}",
          },
          locked
              ? null
              : (v) => setState(() {
                  if (v == preset) return;
                  preset = v;
                  zone = zones.first;
                  fields['endpoint']!.text = profile['base'];
                  fields['model']!.clear();
                  edit(resetHttp: true);
                }),
        ),
        input('name', strings.aiConfigurationName),
        input('description', strings.aiDescriptionOptional),
      ]),
      heading(strings.aiConnection),
      grid([
        dropdown(
          strings.aiDeployment,
          zone,
          {for (final z in zones) z: z},
          locked
              ? null
              : (v) => setState(() {
                  zone = v;
                  edit(resetHttp: true);
                }),
        ),
        input(
          'endpoint',
          strings.aiBaseURL,
          fixed: preset != 'custom' && !profile['base'].contains('{'),
        ),
      ]),
      Text(
        "Protocol · ${profile['protocol'] == 'chat' ? strings.aiCompatible : profile['protocol']}",
      ),
      if (eligible && http)
        CheckboxListTile(
          dense: true,
          contentPadding: EdgeInsets.zero,
          controlAffinity: ListTileControlAffinity.leading,
          title: Text(strings.aiAllowHttp),
          value: allowHttp,
          onChanged: locked || !none ? null : authorizeHttp,
        ),
      heading(strings.aiAuthentication),
      if (eligible)
        dropdown(
          strings.aiAuthentication,
          none ? 'none' : 'credential',
          {
            'credential': preset == 'custom'
                ? strings.aiBearerOrAPIKeyOperator
                : profile['auth'],
            'none': strings.aiNone,
          },
          locked
              ? null
              : (v) => setState(() {
                  none = v == 'none';
                  edit(resetHttp: true);
                }),
        )
      else
        Text(
          preset == 'custom'
              ? strings.aiBearerOrAPIKeyOperator
              : profile['auth'],
        ),
      if (errors['authentication'] != null)
        Text(
          errors['authentication']!,
          style: TextStyle(color: Theme.of(context).colorScheme.error),
        ),
      if (none)
        Text(strings.aiNoneDiagnostics)
      else ...[
        Text(present ? strings.aiCredentialConfigured : strings.aiNoCredential),
        group([
          button(
            present
                ? strings.aiReplaceCredentials
                : strings.aiConfigureCredentials,
            ready && supported && !locked ? enroll : null,
          ),
          button(
            strings.aiRevokeCredentials,
            ready && present
                ? () => change(
                    'DELETE',
                    '/$id/credential',
                    warning:
                        'Revoke locally and deactivate if active? Also revoke at the issuer.\n${describe(selected)}',
                  )
                : null,
          ),
        ]),
        Text(strings.aiSavingEditsClearsCredentialsAuthorize),
      ],
      heading(strings.aiModel),
      input(
        'model',
        preset == 'azure'
            ? strings.aiDeploymentName
            : strings.aiModelIdentifier,
      ),
      ExpansionTile(
        dense: true,
        tilePadding: EdgeInsets.zero,
        title: Text(strings.aiAdvancedSettings),
        children: [
          Text(
            "Installation limits · 10 s connect/read inactivity · 60 s socket deadline · 10 concurrent sockets · 8 output tokens (${preset == 'custom' ? 'max_tokens or max_completion_tokens by grant' : profile['cap']}).",
          ),
        ],
      ),
      ExpansionTile(
        dense: true,
        tilePadding: EdgeInsets.zero,
        title: Text(strings.aiSecurityAndGovernance),
        children: [
          Text(strings.aiSyntheticDiagnosticsOnlySemanticTransmission),
        ],
      ),
      group([
        FilledButton(
          onPressed: dirty && !locked && !blocked ? save : null,
          child: Text(strings.aiSaveConfiguration),
        ),
        if (dirty)
          button(strings.aiDiscardChanges, () async {
            if (await canLeave() && mounted) setState(() => select(selected));
          }),
      ]),
      heading(strings.aiDiagnostics),
      Text(
        diagnostic.isEmpty
            ? strings.aiLastDiagnosticThisSessionNot
            : diagnostic,
      ),
      group([
        button(
          strings.aiTestConnection,
          canTest && !(http && preset == 'ollama')
              ? () => test('connection')
              : null,
        ),
        button(
          strings.aiAvailableModels,
          canTest && profile['discovery'] == true ? () => test('models') : null,
        ),
        button(
          strings.aiTestInference,
          canTest ? () => test('inference') : null,
        ),
      ]),
      if (supported && !http && profile['discovery'] != true)
        Text(strings.aiModelDiscoveryUnsupportedConnectionChecks),
      if (supported && !locked && !none)
        Text(strings.aiSaveConfigureCredentialsAndPass),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final current = active;
    return Theme(
      data: Theme.of(context).copyWith(visualDensity: VisualDensity.compact),
      child: Stack(
        children: [
          Positioned.fill(
            child: ExcludeFocus(
              excluding: busy || decision != null,
              child: AbsorbPointer(
                absorbing: busy || decision != null,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 5,
                      ),
                      child: group([
                        Text(
                          strings.aiActivationNote,
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                        if (snapshot != null)
                          Text(
                            "Active · ${current?['name'] ?? strings.aiNone}${blocked ? ' (last known)' : ''}",
                          ),
                        if (intent == null && !copying)
                          button(strings.aiReload, () async {
                            if (await canLeave() && mounted) {
                              run(() => load(id));
                            }
                          }),
                      ]),
                    ),
                    if (snapshot != null &&
                        (http ||
                            selected?['endpoint']?.startsWith('http:') == true))
                      Text(
                        strings.aiHttpWarning,
                        style: TextStyle(
                          color: Theme.of(context).colorScheme.error,
                        ),
                      ),
                    if (busy) const LinearProgressIndicator(),
                    if (message.isNotEmpty)
                      Text(
                        message,
                        style: TextStyle(
                          color: Theme.of(context).colorScheme.error,
                        ),
                      ),
                    Expanded(
                      child: SingleChildScrollView(
                        key: ValueKey((
                          id,
                          intent != null,
                          copying,
                          audit != null,
                          offset,
                        )),
                        padding: const EdgeInsets.all(14),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: snapshot == null
                              ? []
                              : intent != null
                              ? credentials()
                              : copying
                              ? [
                                  TextField(
                                    controller: copyName,
                                    decoration: InputDecoration(
                                      labelText: strings.aiNewConfigurationName,
                                    ),
                                  ),
                                  group([
                                    button(
                                      strings.aiDuplicateWithoutCredentials,
                                      () => change(
                                        'POST',
                                        '/$id/duplicate',
                                        body: {'name': copyName.text},
                                      ),
                                    ),
                                    button(
                                      strings.aiCancel,
                                      () => setState(clearEntry),
                                    ),
                                  ]),
                                ]
                              : audit != null
                              ? auditView()
                              : form(),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
          if (decision != null) ...[
            const ModalBarrier(dismissible: false, color: Colors.black38),
            AlertDialog(
              constraints: const BoxConstraints(maxWidth: 560),
              scrollable: true,
              title: Text(strings.aiConfirmAction),
              content: Text(question),
              actions: [
                button(strings.aiCancel, () => answer(false)),
                FilledButton(
                  onPressed: () => answer(true),
                  child: Text(strings.aiConfirm),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}
