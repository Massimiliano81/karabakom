// SPDX-License-Identifier: Apache-2.0
import 'package:flutter/material.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:karabakom_studio/l10n/app_localizations.dart';
import 'package:package_info_plus/package_info_plus.dart';
import '../auth/auth_service.dart';
import 'studio_theme.dart';
import 'login_brand.dart';
import 'application_shell.dart';

class StudioApp extends StatefulWidget {
  const StudioApp({super.key, this.authenticationService});
  final AuthenticationService? authenticationService;

  @override
  State<StudioApp> createState() => _StudioAppState();
}

class _StudioAppState extends State<StudioApp> {
  Locale language = const Locale('en');

  void selectLanguage(Locale value) {
    if (mounted && value != language) setState(() => language = value);
  }

  @override
  Widget build(BuildContext context) => MaterialApp(
    locale: language,
    debugShowCheckedModeBanner: false,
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
      child: LoginScreen(
        authenticationService: widget.authenticationService,
        onLanguage: selectLanguage,
      ),
    ),
  );
}

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key, this.authenticationService, this.onLanguage});
  final ValueChanged<Locale>? onLanguage;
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
  Locale loginLanguage = const Locale('en');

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
    if (!mounted) return;
    if (!auth.authenticated) {
      widget.onLanguage?.call(loginLanguage);
      // Menus and confirmation routes can outlive the authenticated home.
      Navigator.of(context).popUntil((route) => route.isFirst);
    }
    setState(() {});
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
    showSecret = false;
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
    if (auth.authenticated) {
      return ApplicationShell(
        key: ValueKey(auth.sessionGeneration),
        onLanguage: widget.onLanguage,
        authenticationService: auth,
        onLogout: () async {
          await auth.logout();
          if (mounted && kIsWeb) await _connect(Uri.base.origin);
        },
      );
    }
    final theme = Theme.of(context);
    final configured = auth.configuration != null;
    final canSso = auth.configuration?.clientId != null;
    final bootstrap = auth.configuration?.bootstrap == true;
    final choice = canSso && !bootstrap;
    final busy = auth.busy || checking;
    const teal = Color(0xff007574);
    const ink = Color(0xff082436);
    const title = TextStyle(
      fontSize: 26,
      fontWeight: FontWeight.w700,
      color: ink,
    );
    final compact = StudioLayout.desktop(context)
        ? studioCompactTheme(theme)
        : theme;
    final panel = Theme(
      data: compact.copyWith(
        colorScheme: compact.colorScheme.copyWith(
          primary: teal,
          onPrimary: Colors.white,
        ),
        filledButtonTheme: FilledButtonThemeData(
          style: FilledButton.styleFrom(
            minimumSize: Size(210, StudioLayout.desktop(context) ? 48 : 40),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(7),
            ),
          ),
        ),
      ),
      child: SizedBox(
        width: 300,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            if (!configured && !kIsWeb) ...[
              Text(strings.serverHeading, style: title),
              const SizedBox(height: 6),
              Text(strings.serverExplanation),
              const SizedBox(height: 20),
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
                onPressed: checking ? null : () => _connect(server.text),
                child: Text(
                  checking ? strings.checkingServer : strings.connect,
                ),
              ),
            ] else if (!configured) ...[
              if (checking) Text(strings.checkingServer),
              if (!checking && failure != null)
                FilledButton(
                  onPressed: () => _connect(Uri.base.origin),
                  child: Text(strings.loginRetry),
                ),
            ] else ...[
              if (choice) ...[
                Text(strings.signInHeading, style: title),
                const SizedBox(height: 4),
                Text(
                  strings.signInExplanation,
                  style: const TextStyle(
                    fontSize: 14,
                    color: Color(0xff495868),
                  ),
                ),
                const SizedBox(height: 24),
                FilledButton.icon(
                  onPressed: busy
                      ? null
                      : () {
                          secret.clear();
                          setState(() {
                            local = false;
                            showSecret = false;
                          });
                          _sso();
                        },
                  icon: const Icon(Icons.login, size: 20),
                  label: Text(
                    auth.busy && !local ? strings.signingIn : strings.ssoButton,
                  ),
                ),
                const SizedBox(height: 14),
                const Divider(color: Color(0xffd5dfe6)),
                Semantics(
                  expanded: local,
                  child: TextButton(
                    style: TextButton.styleFrom(
                      padding: const EdgeInsets.symmetric(vertical: 8),
                      minimumSize: const Size(0, 40),
                    ),
                    onPressed: busy
                        ? null
                        : () => setState(() {
                            local = !local;
                            failure = null;
                            showSecret = false;
                            secret.clear();
                          }),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        const Icon(Icons.shield_outlined, size: 20),
                        const SizedBox(width: 10),
                        Flexible(child: Text(strings.loginAdministrator)),
                        const SizedBox(width: 6),
                        Icon(
                          local ? Icons.expand_less : Icons.expand_more,
                          size: 18,
                        ),
                      ],
                    ),
                  ),
                ),
              ] else
                Text(strings.loginAdministrator, style: title),
              if (local || !choice) ...[
                const SizedBox(height: 8),
                Text(
                  bootstrap
                      ? strings.bootstrapExplanation
                      : strings.administratorExplanation,
                ),
                if (!bootstrap && !canSso) Text(strings.providerNotConfigured),
                const SizedBox(height: 18),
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
                      onPressed: () => setState(() => showSecret = !showSecret),
                      icon: Icon(
                        showSecret ? Icons.visibility_off : Icons.visibility,
                      ),
                    ),
                  ),
                  onSubmitted: (_) => _admin(),
                ),
                const SizedBox(height: 16),
                FilledButton(
                  onPressed: busy ? null : _admin,
                  child: Text(auth.busy ? strings.signingIn : strings.signIn),
                ),
              ],
            ],
            if (busy) ...[
              const SizedBox(height: 12),
              const LinearProgressIndicator(),
            ],
            if (failure != null || auth.sessionExpired) ...[
              const SizedBox(height: 12),
              Semantics(
                liveRegion: true,
                child: Text(
                  auth.sessionExpired
                      ? strings.sessionExpired
                      : _failureText(strings),
                  style: TextStyle(color: theme.colorScheme.error),
                ),
              ),
            ],
            if (!kIsWeb && configured)
              TextButton(
                onPressed: busy
                    ? null
                    : () {
                        auth.clear();
                        setState(() {
                          local = false;
                          showSecret = false;
                          failure = null;
                          secret.clear();
                        });
                      },
                child: Text(strings.changeServer),
              ),
          ],
        ),
      ),
    );
    return Scaffold(
      backgroundColor: Colors.white,
      body: SafeArea(
        child: LayoutBuilder(
          builder: (context, bounds) {
            final split =
                bounds.maxWidth >= 820 &&
                bounds.maxHeight >= 480 &&
                MediaQuery.textScalerOf(context).scale(14) <= 14.7;
            return Row(
              children: [
                if (split) const Expanded(flex: 53, child: LoginBrand()),
                Expanded(
                  flex: 47,
                  child: SingleChildScrollView(
                    child: ConstrainedBox(
                      constraints: BoxConstraints(minHeight: bounds.maxHeight),
                      child: Column(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Column(
                            children: [
                              if (!split) const LoginBrand(compact: true),
                              Align(
                                alignment: Alignment.centerRight,
                                child: Padding(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 20,
                                    vertical: 10,
                                  ),
                                  child: PopupMenuButton<String>(
                                    tooltip: strings.interfaceLanguage,
                                    initialValue: Localizations.localeOf(
                                      context,
                                    ).languageCode,
                                    onSelected: (value) {
                                      loginLanguage = Locale(value);
                                      widget.onLanguage?.call(loginLanguage);
                                    },
                                    itemBuilder: (_) => [
                                      PopupMenuItem(
                                        value: 'en',
                                        child: Text(strings.englishLanguage),
                                      ),
                                      if (widget.onLanguage != null)
                                        const PopupMenuItem(
                                          value: 'it',
                                          child: Text('Italiano'),
                                        ),
                                    ],
                                    child: ConstrainedBox(
                                      constraints: const BoxConstraints(
                                        minHeight: 48,
                                      ),
                                      child: Row(
                                        mainAxisSize: MainAxisSize.min,
                                        children: [
                                          const Icon(
                                            Icons.language,
                                            size: 18,
                                            color: ink,
                                          ),
                                          const SizedBox(width: 8),
                                          Flexible(
                                            child: Text(
                                              strings.localeName == 'it'
                                                  ? 'Italiano'
                                                  : strings.englishLanguage,
                                              style: const TextStyle(
                                                color: ink,
                                                fontWeight: FontWeight.w500,
                                              ),
                                            ),
                                          ),
                                          const Icon(
                                            Icons.expand_more,
                                            size: 18,
                                            color: ink,
                                          ),
                                        ],
                                      ),
                                    ),
                                  ),
                                ),
                              ),
                            ],
                          ),
                          Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 20,
                              vertical: 12,
                            ),
                            child: panel,
                          ),
                          ConstrainedBox(
                            constraints: const BoxConstraints(minHeight: 68),
                            child: Center(
                              child: Text(
                                version.isEmpty
                                    ? ''
                                    : strings.versionLabel(version),
                                style: theme.textTheme.bodySmall,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ],
            );
          },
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
