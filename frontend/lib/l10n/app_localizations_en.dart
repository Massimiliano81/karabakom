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
  String get idpDescription =>
      'Configure the external OIDC identity provider used for user authentication (SSO).';

  @override
  String get idpConfigTitle => 'OIDC Configuration';

  @override
  String get idpTestTitle => 'Configuration Test';

  @override
  String get idpGuidanceTitle => 'Activation and operation';

  @override
  String get idpTestAction => 'Test Configuration';

  @override
  String get idpSaveAction => 'Save Configuration';

  @override
  String get idpRefresh => 'Refresh configuration';

  @override
  String get idpProviderName => 'Provider name';

  @override
  String get idpIssuerUrl => 'Issuer URL';

  @override
  String get idpAudience => 'Audience';

  @override
  String get idpWebClient => 'Web Client ID';

  @override
  String get idpDesktopClient => 'Desktop Client ID';

  @override
  String get idpScopes => 'Required scopes';

  @override
  String get idpKeysFile => 'Public verification keys (local filename)';

  @override
  String get idpImportKeys => 'Import public JWKS JSON';

  @override
  String get idpImportTitle => 'Import public verification keys';

  @override
  String get idpImportInput => 'Public-only JWKS JSON';

  @override
  String get idpImportPrivate => 'Private keys are rejected by the server.';

  @override
  String get idpImportAction => 'Import';

  @override
  String get idpCancel => 'Cancel';

  @override
  String get idpRetry => 'Retry';

  @override
  String get idpTesting => 'Testing…';

  @override
  String get idpSaving => 'Saving…';

  @override
  String get idpImporting => 'Importing…';

  @override
  String get idpNoTest => 'No test result for the current candidate.';

  @override
  String get idpUnsaved => 'Unsaved form changes';

  @override
  String get idpExistingRotation =>
      'Existing installation key rotation follows the controlled operator procedure.';

  @override
  String get idpIdentityMigration =>
      'Issuer and audience replacement requires a separate migration and governance requalification.';

  @override
  String get idpScopesHint => 'Space-separated scopes';

  @override
  String get idpKeysHint => 'Local filename, never a remote URL';

  @override
  String get idpIssuerError => 'Enter an HTTPS issuer URL.';

  @override
  String get idpAudienceError => 'Audience is required.';

  @override
  String get idpScopesError => 'Enter at least one scope.';

  @override
  String get idpKeysError => 'Enter a trusted local .json filename.';

  @override
  String get idpFieldError => 'Invalid field value.';

  @override
  String get idpConfigured =>
      'Active runtime configuration is present. Reachability has not been tested here.';

  @override
  String get idpNotConfigured =>
      'No active Identity Provider configuration. Complete the bootstrap form.';

  @override
  String get idpPending =>
      'Pending activation. The running authentication policy remains unchanged.';

  @override
  String get idpRestart =>
      'Persisted configuration differs from the running policy. Restart required.';

  @override
  String get idpReadOnly =>
      'Read-only installation. Configuration changes are unavailable.';

  @override
  String get idpInvalid =>
      'Configuration is invalid or conflicted. Resolve it with the operator procedure.';

  @override
  String get idpPendingGuidance =>
      'A saved candidate is pending activation. The running authentication policy remains unchanged. Test results do not prove sign-in, PKCE, or token acceptance.';

  @override
  String get idpSavingGuidance =>
      'Saving stages a candidate for offline activation. Test results do not prove sign-in, PKCE, or token acceptance.';

  @override
  String get idpOperatorSteps =>
      '1. Stop Karabakom Server.\n2. Back up the entire installation.\n3. Run offline IdentityProviderActivation against the installation directory.\n4. Run StoreInitialization only when required for a new installation.\n5. Start Karabakom Server.';

  @override
  String get idpActivationEntry =>
      'Activation entry point (use the Server runtime classpath):';

  @override
  String get idpCleanup =>
      'Cleanup required: verify the stale pending file equals active YAML, then remove only that file while stopped.';

  @override
  String get idpAllowlist =>
      'An operator must add the exact issuer host and port to administration.oidc-test-hosts in installation YAML, then activate it offline.';

  @override
  String get idpLoadError => 'Unable to load configuration.';

  @override
  String get idpSessionError =>
      'Administrative session is no longer available.';

  @override
  String get idpNetworkError =>
      'The server is unavailable. Check the connection and try again.';

  @override
  String get idpConflictError =>
      'Configuration conflict. Refresh and review the current server state.';

  @override
  String get idpReadOnlyError =>
      'This installation is read-only or this operation is unavailable.';

  @override
  String get idpInvalidResponse => 'The server returned an invalid response.';

  @override
  String get idpRequestFailed => 'Server request failed';

  @override
  String get idpSourceLabel => 'Form source';

  @override
  String get idpSourcePending => 'pending candidate';

  @override
  String get idpSourcePersisted => 'persisted YAML';

  @override
  String get idpSourceRuntime => 'runtime';

  @override
  String get idpSourceEmpty => 'empty form';

  @override
  String get idpRuntimeLabel => 'Runtime';

  @override
  String get idpPersistedLabel => 'Persisted YAML';

  @override
  String get idpConfiguredWord => 'configured';

  @override
  String get idpNotConfiguredWord => 'not configured';

  @override
  String get idpPendingConflict =>
      'A pending configuration conflicts with authoritative YAML. Resolve it offline.';

  @override
  String get idpInstallationReadOnly => 'Installation is read-only.';

  @override
  String get idpCleanupShort => 'Stale pending file cleanup is required.';

  @override
  String get idpStagedKeyIds => 'Staged key IDs';

  @override
  String get idpLocalKeys => 'Local keys';

  @override
  String get idpKeyIds => 'Key IDs';

  @override
  String get idpConfigurationCheck => 'Configuration';

  @override
  String get idpVerificationKeysCheck => 'Verification keys';

  @override
  String get idpDiscoveryCheck => 'OIDC discovery';

  @override
  String get idpTokenProfileCheck => 'Token profile';

  @override
  String get idpClientRegistrationCheck => 'Client registration';

  @override
  String get idpDisposition => 'Disposition';

  @override
  String get idpPassed => 'passed';

  @override
  String get idpFailed => 'failed';

  @override
  String get idpNotVerified => 'not verified';

  @override
  String get idpDiscardTitle => 'Discard unsaved changes?';

  @override
  String get idpDiscardPrompt =>
      'Refreshing will replace the current form with the latest server configuration.';

  @override
  String get idpDiscardAction => 'Discard and refresh';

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
