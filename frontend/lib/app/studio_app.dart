// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';
import 'package:package_info_plus/package_info_plus.dart';
import '../auth/auth_service.dart';
import 'studio_theme.dart';

class StudioApp extends StatelessWidget {
  const StudioApp({super.key, this.authenticationService});
  final AuthenticationService? authenticationService;

  @override
  Widget build(BuildContext context) => MaterialApp(
    onGenerateTitle: (context) => AppLocalizations.of(context)!.appTitle,
    theme: studioLightTheme,
    supportedLocales: AppLocalizations.supportedLocales,
    localizationsDelegates: const [
      AppLocalizations.delegate,
      GlobalMaterialLocalizations.delegate,
      GlobalWidgetsLocalizations.delegate,
      GlobalCupertinoLocalizations.delegate,
    ],
    home: RepaintBoundary(
      child: LoginScreen(authenticationService: authenticationService),
    ),
  );
}

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key, this.authenticationService});
  final AuthenticationService? authenticationService;
  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  late final AuthenticationService auth;
  final server = TextEditingController();
  final secret = TextEditingController();
  bool local = false, showSecret = false, checking = false;
  AuthFailure? failure;
  String version = '';

  @override
  void initState() {
    super.initState();
    auth = widget.authenticationService ?? AuthenticationService();
    auth.addListener(_refresh);
    PackageInfo.fromPlatform()
        .then((info) {
          if (mounted) setState(() => version = info.version);
        })
        .onError((_, _) {
          /* Test hosts may not have the platform plugin. */
        });
    if (kIsWeb) {
      WidgetsBinding.instance.addPostFrameCallback(
        (_) => _connect(Uri.base.origin),
      );
    }
  }

  void _refresh() {
    if (mounted) setState(() {});
  }

  Future<void> _connect(String value) async {
    if (checking) return;
    setState(() {
      checking = true;
      failure = null;
    });
    try {
      await auth.connect(AuthenticationService.validateServer(value));
      if (mounted) {
        setState(() => local = auth.configuration?.bootstrap == true);
      }
    } on FormatException {
      if (mounted) setState(() => failure = AuthFailure.unavailable);
    } on AuthenticationException catch (error) {
      if (mounted) setState(() => failure = error.reason);
    } finally {
      if (mounted) setState(() => checking = false);
    }
  }

  Future<void> _sso() async {
    if (auth.busy) return;
    setState(() => failure = null);
    try {
      await auth.signInWithSso(
        AppLocalizations.of(context)!.browserReturnMessage,
      );
    } on AuthenticationException catch (error) {
      if (mounted) setState(() => failure = error.reason);
    }
  }

  Future<void> _admin() async {
    if (auth.busy || secret.text.isEmpty) return;
    setState(() => failure = null);
    final value = secret.text;
    secret.clear();
    try {
      await auth.signInAsAdministrator(value);
    } on AuthenticationException catch (error) {
      if (mounted) setState(() => failure = error.reason);
    }
  }

  String _failureText(AppLocalizations s) => switch (failure) {
    AuthFailure.server => s.serverUnavailable,
    AuthFailure.tls => s.tlsFailure,
    AuthFailure.provider => s.providerUnavailable,
    AuthFailure.cancelled => s.authenticationCancelled,
    AuthFailure.invalidSecret => s.invalidSecret,
    AuthFailure.expired => s.sessionExpired,
    AuthFailure.forbidden => s.insufficientAuthorization,
    AuthFailure.unavailable =>
      auth.configuration == null ? s.invalidServer : s.providerNotConfigured,
    null => '',
  };

  @override
  Widget build(BuildContext context) {
    final strings = AppLocalizations.of(context)!;
    final theme = Theme.of(context);
    final configured = auth.configuration != null;
    final canSso = auth.configuration?.clientId != null;
    final bootstrap = auth.configuration?.bootstrap == true;
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 480),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Image.asset(
                    'assets/branding/karabakom-k.png',
                    height: 44,
                    width: 44,
                  ),
                  const SizedBox(height: 16),
                  Text(
                    strings.appTitle,
                    textAlign: TextAlign.center,
                    style: theme.textTheme.titleLarge,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    strings.tagline,
                    textAlign: TextAlign.center,
                    style: theme.textTheme.bodyLarge,
                  ),
                  const SizedBox(height: 32),
                  Card.outlined(
                    child: Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          if (auth.authenticated) ...[
                            Text(
                              strings.qualificationHeading,
                              style: theme.textTheme.headlineSmall,
                            ),
                            const SizedBox(height: 12),
                            Text(strings.qualificationExplanation),
                            const SizedBox(height: 24),
                            FilledButton.tonal(
                              onPressed: () async {
                                await auth.logout();
                                if (mounted && kIsWeb) {
                                  await _connect(Uri.base.origin);
                                }
                              },
                              child: Text(strings.logout),
                            ),
                          ] else if (!configured && !kIsWeb) ...[
                            Text(
                              strings.serverHeading,
                              style: theme.textTheme.headlineSmall,
                            ),
                            const SizedBox(height: 8),
                            Text(strings.serverExplanation),
                            const SizedBox(height: 24),
                            TextField(
                              controller: server,
                              keyboardType: TextInputType.url,
                              decoration: InputDecoration(
                                labelText: strings.serverAddress,
                                border: const OutlineInputBorder(),
                              ),
                              onSubmitted: checking ? null : _connect,
                            ),
                            const SizedBox(height: 16),
                            FilledButton(
                              onPressed: checking
                                  ? null
                                  : () => _connect(server.text),
                              child: Text(
                                checking
                                    ? strings.checkingServer
                                    : strings.connect,
                              ),
                            ),
                          ] else if (!configured) ...[
                            Text(
                              strings.checkingServer,
                              textAlign: TextAlign.center,
                            ),
                          ] else if (local || bootstrap || !canSso) ...[
                            Text(
                              strings.localAdministrator,
                              style: theme.textTheme.headlineSmall,
                            ),
                            const SizedBox(height: 8),
                            Text(
                              bootstrap
                                  ? strings.bootstrapExplanation
                                  : strings.administratorExplanation,
                            ),
                            if (!bootstrap && !canSso)
                              Text(strings.providerNotConfigured),
                            const SizedBox(height: 24),
                            TextField(
                              controller: secret,
                              obscureText: !showSecret,
                              decoration: InputDecoration(
                                labelText: strings.administratorSecret,
                                border: const OutlineInputBorder(),
                                suffixIcon: IconButton(
                                  tooltip: showSecret
                                      ? strings.hideSecret
                                      : strings.showSecret,
                                  onPressed: () =>
                                      setState(() => showSecret = !showSecret),
                                  icon: Icon(
                                    showSecret
                                        ? Icons.visibility_off
                                        : Icons.visibility,
                                  ),
                                ),
                              ),
                              onSubmitted: (_) => _admin(),
                            ),
                            const SizedBox(height: 16),
                            FilledButton(
                              onPressed: auth.busy ? null : _admin,
                              child: Text(
                                auth.busy ? strings.signingIn : strings.signIn,
                              ),
                            ),
                            if (canSso && !bootstrap)
                              TextButton(
                                onPressed: auth.busy
                                    ? null
                                    : () => setState(() {
                                        local = false;
                                        failure = null;
                                        secret.clear();
                                      }),
                                child: Text(strings.returnToSso),
                              ),
                          ] else ...[
                            Text(
                              strings.signInHeading,
                              style: theme.textTheme.headlineSmall,
                            ),
                            const SizedBox(height: 8),
                            Text(strings.signInExplanation),
                            const SizedBox(height: 24),
                            FilledButton(
                              onPressed: auth.busy ? null : _sso,
                              child: Text(
                                auth.busy
                                    ? strings.signingIn
                                    : strings.ssoButton,
                              ),
                            ),
                            TextButton(
                              onPressed: auth.busy
                                  ? null
                                  : () => setState(() {
                                      local = true;
                                      failure = null;
                                    }),
                              child: Text(strings.localAdministrator),
                            ),
                          ],
                          if (failure != null || auth.sessionExpired) ...[
                            const SizedBox(height: 16),
                            Semantics(
                              liveRegion: true,
                              child: Text(
                                auth.sessionExpired
                                    ? strings.sessionExpired
                                    : _failureText(strings),
                                style: TextStyle(
                                  color: theme.colorScheme.error,
                                ),
                              ),
                            ),
                          ],
                        ],
                      ),
                    ),
                  ),
                  if (!kIsWeb && configured)
                    TextButton(
                      onPressed: auth.busy || checking
                          ? null
                          : () {
                              auth.clear();
                              setState(() {
                                local = false;
                                secret.clear();
                              });
                            },
                      child: Text(strings.changeServer),
                    ),
                  const SizedBox(height: 24),
                  if (version.isNotEmpty)
                    Text(
                      strings.versionLabel(version),
                      textAlign: TextAlign.center,
                      style: theme.textTheme.bodySmall,
                    ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  @override
  void dispose() {
    auth.removeListener(_refresh);
    if (widget.authenticationService == null) auth.dispose();
    server.dispose();
    secret.dispose();
    super.dispose();
  }
}
