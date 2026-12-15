// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class AppLocalizationsEn extends AppLocalizations {
  AppLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get appTitle => 'Karabakom Studio';

  @override
  String get tagline => 'Semantic Discovery for agentic AI';

  @override
  String get signInHeading => 'Sign in to Karabakom Studio';

  @override
  String get signInExplanation =>
      'Continue with your organization\'s identity provider.';

  @override
  String get ssoButton => 'Sign in with SSO';

  @override
  String get localAdministrator => 'Local administrator';

  @override
  String get administratorExplanation =>
      'Enter the local administrator secret for installation configuration and recovery.';

  @override
  String get bootstrapExplanation =>
      'This installation requires initial Identity Provider configuration. Sign in as the Local Administrator to continue.';

  @override
  String get administratorSecret => 'Administrator secret';

  @override
  String get showSecret => 'Show secret';

  @override
  String get hideSecret => 'Hide secret';

  @override
  String get signIn => 'Sign in';

  @override
  String get returnToSso => 'Return to SSO sign-in';

  @override
  String get serverHeading => 'Connect to a Karabakom server';

  @override
  String get serverExplanation =>
      'Enter the HTTPS address of your Karabakom server.';

  @override
  String get serverAddress => 'Server HTTPS address';

  @override
  String get connect => 'Connect';

  @override
  String get changeServer => 'Change server';

  @override
  String get signingIn => 'Signing in…';

  @override
  String get checkingServer => 'Checking server…';

  @override
  String get authenticationCancelled =>
      'Authentication was cancelled. Try again.';

  @override
  String get browserReturnMessage =>
      'Sign-in received. You may return to Karabakom Studio.';

  @override
  String get invalidSecret => 'The administrator secret is invalid.';

  @override
  String get sessionExpired => 'Your session expired. Sign in again.';

  @override
  String get providerUnavailable =>
      'The Identity Provider is unavailable. Try again later.';

  @override
  String get providerNotConfigured =>
      'SSO is not configured for this installation.';

  @override
  String get serverUnavailable => 'The server is unavailable or incompatible.';

  @override
  String get tlsFailure =>
      'The server certificate could not be trusted, or the secure connection failed.';

  @override
  String get insufficientAuthorization =>
      'You do not have sufficient authorization.';

  @override
  String get invalidServer => 'Enter a valid HTTPS server address.';

  @override
  String get logout => 'Sign out';

  @override
  String get productName => 'Karabakom';

  @override
  String get authenticatedUser => 'Authenticated user';

  @override
  String get userMenu => 'User menu';

  @override
  String get collapseNavigation => 'Collapse navigation';

  @override
  String get expandNavigation => 'Expand navigation';

  @override
  String get destinationPending => 'This destination is not available yet.';

  @override
  String get noAvailableDestinations => 'No available destinations';

  @override
  String get registry => 'Registry';

  @override
  String get providers => 'Providers';

  @override
  String get capabilities => 'Capabilities';

  @override
  String get approvals => 'Approvals';

  @override
  String get triage => 'Triage';

  @override
  String get tools => 'Tools';

  @override
  String get semanticExplorer => 'Semantic Explorer';

  @override
  String get semanticEditor => 'Semantic Editor';

  @override
  String get validation => 'Validation';

  @override
  String get semanticQuality => 'Semantic Quality';

  @override
  String get discoveryLab => 'Discovery Lab';

  @override
  String get sparqlConsole => 'SPARQL Console';

  @override
  String get systemHealth => 'System Health';

  @override
  String get administration => 'Administration';

  @override
  String get identityProvider => 'Identity Provider';

  @override
  String get usersAndRoles => 'Users & Roles';

  @override
  String get policies => 'Policies';

  @override
  String get auditTrail => 'Audit Trail';

  @override
  String versionLabel(String version) {
    return 'Version $version';
  }
}
