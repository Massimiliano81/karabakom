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
  String get loginDiscovery => 'Semantic Discovery';

  @override
  String get loginFor => 'for';

  @override
  String get loginAccent => 'agentic AI';

  @override
  String get loginAdministrator => 'Local Administrator';

  @override
  String get loginRetry => 'Retry';

  @override
  String get signInHeading => 'Sign in';

  @override
  String get signInExplanation => 'Choose how to access Karabakom.';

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
  String get interfaceLanguage => 'Interface language';

  @override
  String get englishLanguage => 'English';

  @override
  String get detailProviderId => 'Provider ID';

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
  String get exploreOntology => 'Ontologies';

  @override
  String get exploreRegistryIntro =>
      'Search for a provider or leave the field empty to browse all. Select a capability to see its published mappings.';

  @override
  String get exploreClass => 'Class';

  @override
  String get exploreProvider => 'Provider';

  @override
  String get exploreDetails => 'Node details';

  @override
  String get exploreTechnical => 'Technical details';

  @override
  String get exploreOffers => 'Offers';

  @override
  String get exploreBy => 'Offered by';

  @override
  String get exploreOnlyClass => 'Only class links are available here.';

  @override
  String get exploreZoomIn => 'Zoom in';

  @override
  String get exploreZoomOut => 'Zoom out';

  @override
  String get exploreIntro => 'Find a term and see how it connects to others.';

  @override
  String get exploreHint => 'Enter a term';

  @override
  String get exploreSearch => 'Search';

  @override
  String get exploreSub => 'More specific';

  @override
  String get exploreSuper => 'More general';

  @override
  String get exploreEq => 'Equivalent';

  @override
  String get exploreMap => 'Map';

  @override
  String get exploreList => 'List';

  @override
  String get exploreReset => 'Reset layout';

  @override
  String get exploreDrag =>
      'Open a term or drag it to move it. Layout changes only affect this view.';

  @override
  String get exploreNone => 'No links of this kind. Try another relationship.';

  @override
  String get exploreChanged =>
      'The catalog changed. Search again to see the latest terms.';

  @override
  String get explorePartial => 'Some terms have no available details.';

  @override
  String get exploreLimit => 'Narrow your search to see fewer results.';

  @override
  String get exploreWait => 'Too many requests. Wait a moment and try again.';

  @override
  String get explorePrevious => 'Previous';

  @override
  String get exploreMore => 'More';

  @override
  String get exploreMissing => 'Details unavailable';

  @override
  String get exploreEnd => 'You reached the browsing limit.';

  @override
  String get semanticExplorer => 'Semantic Explorer';

  @override
  String get editorNew => 'New term';

  @override
  String get editorAll => 'All sources';

  @override
  String get editorEnterprise => 'Enterprise';

  @override
  String get editorStandard => 'Standard';

  @override
  String get editorSearch => 'Search by name, meaning or synonym';

  @override
  String get editorTerm => 'Term';

  @override
  String get editorMeaning => 'Meaning';

  @override
  String get editorSource => 'Source';

  @override
  String get editorOpen => 'Open';

  @override
  String get editorNext => 'Next';

  @override
  String get editorBack => 'Back';

  @override
  String get editorEmpty => 'No terms found. Try a different word.';

  @override
  String get editorFailed => 'Cannot load the catalog. Try again.';

  @override
  String get editorRetry => 'Try again';

  @override
  String get editorStale =>
      'The catalog changed. Reload it without losing your draft.';

  @override
  String get editorReload => 'Reload and keep draft';

  @override
  String get editorKeep => 'If the meaning is different, create a new term.';

  @override
  String get editorDenied => 'You do not have permission for this action.';

  @override
  String get editorInvalid =>
      'Check the name, meaning and synonyms. Avoid repeated words.';

  @override
  String get editorUncertain =>
      'Save could not be confirmed. Check the catalog before trying again.';

  @override
  String get editorSaved => 'Term saved.';

  @override
  String get editorEdit => 'Edit term';

  @override
  String get editorDetails => 'Details';

  @override
  String get editorPrevious => 'Previous version';

  @override
  String get editorClose => 'Close';

  @override
  String get editorEnglish =>
      'Write in English so the catalog can recognize the term.';

  @override
  String get editorCollection => 'Collection';

  @override
  String get editorName => 'Name';

  @override
  String get editorDefinition => 'What does it mean?';

  @override
  String get editorAliases => 'Synonyms (optional, comma-separated)';

  @override
  String get editorCheck => 'Check';

  @override
  String get editorReview => 'Review and confirm';

  @override
  String get editorBefore => 'Before';

  @override
  String get editorAfter => 'After';

  @override
  String get editorWhen => 'When is it used?';

  @override
  String get editorDifference => 'What makes it different?';

  @override
  String get editorMinimum => 'At least 12 characters per answer.';

  @override
  String get editorSave => 'Save changes';

  @override
  String get editorCreate => 'Create term';

  @override
  String get editorSimilar =>
      'Similar terms found. Open one to compare meanings or revise your draft.';

  @override
  String get editorBlocked =>
      'The comparison is incomplete. You cannot save yet.';

  @override
  String get editorImpact => 'Registrations to review';

  @override
  String get editorAmbiguous => 'Ambiguous matches';

  @override
  String get editorUnchanged => 'Change the meaning or synonyms first.';

  @override
  String get editorReadOnly => 'Read only';

  @override
  String get editorCancel => 'Cancel';

  @override
  String get semanticEditor => 'Semantic Editor';

  @override
  String get qualityIntro =>
      'Which capabilities are available and which need attention?';

  @override
  String get qualityPublished => 'Published';

  @override
  String get qualityOperational => 'Operational';

  @override
  String get qualityReused => 'Reused';

  @override
  String get qualityAttention => 'Needs attention';

  @override
  String get qualityOne => 'At least one service';

  @override
  String get qualityNow => 'Available now';

  @override
  String get qualityMultiple => 'Multiple services';

  @override
  String get qualityUnavailable => 'Missing or offline';

  @override
  String get qualityAll => 'All capabilities';

  @override
  String get qualityCaps => 'Capabilities';

  @override
  String get qualityGroups => 'Possible duplicates';

  @override
  String get qualityCompare => 'Compare';

  @override
  String get qualitySearch => 'Search by name or service';

  @override
  String get qualityReset => 'Clear filters';

  @override
  String get qualityExpected => 'Expected capability';

  @override
  String get qualityServices => 'Published services';

  @override
  String get qualityAvailable => 'Available';

  @override
  String get qualityState => 'Status';

  @override
  String get qualityOk => 'Operational';

  @override
  String get qualityPause => 'Offline';

  @override
  String get qualityWait => 'Awaiting confirmation';

  @override
  String get qualityFix => 'Needs correction';

  @override
  String get qualityMissing => 'Uncovered';

  @override
  String get qualityUnknown => 'Availability unknown';

  @override
  String get qualityEmpty => 'No results. Try changing the filters.';

  @override
  String get qualityNoScope =>
      'No expected capabilities defined. Coverage is unavailable.';

  @override
  String get qualityHint =>
      'Each expected capability counts once. Filters only change the list.';

  @override
  String get qualityPrivate =>
      'Only private proposals you can access are shown. Each remains separate.';

  @override
  String get qualityProposals => 'Proposals';

  @override
  String get qualitySimilar =>
      'Compare each proposal in the Registry. A shared candidate can have different meanings.';

  @override
  String get qualityCheck =>
      'Check that the service is running and registered.';

  @override
  String get qualityConfirm => 'Check pending approvals in the Registry.';

  @override
  String get qualityCorrect =>
      'Review the issue in the Registry and ask the provider to correct the source data.';

  @override
  String get qualityOwner =>
      'Check with the owner whether a service offers this capability.';

  @override
  String get qualityActive => 'At least one service is available.';

  @override
  String get qualityOff => 'Offline';

  @override
  String get qualityOn => 'Available';

  @override
  String get qualityRefresh => 'Refresh';

  @override
  String get qualityStale =>
      'The data changed. Refresh to see the current situation.';

  @override
  String get qualityFailure => 'Could not calculate coverage. Try again.';

  @override
  String get qualityScope => 'Collection';

  @override
  String get qualityEnable => 'Use as reference';

  @override
  String get qualityDisable => 'Remove reference';

  @override
  String get qualityEnableNote =>
      'All active capabilities in this collection will be counted, including future additions. Services stay unchanged.';

  @override
  String get qualityDisableNote =>
      'This collection will no longer appear in coverage reports. Its capabilities and services will stay unchanged.';

  @override
  String get qualityUnsure =>
      'Refresh to check whether the reference was changed.';

  @override
  String get qualityNoData =>
      'Some information is unavailable. Do not interpret a dash as zero.';

  @override
  String get qualityNotSelected =>
      'This collection is not a reference for coverage.';

  @override
  String get qualityIssue => 'The association needs review.';

  @override
  String get qualityProposed => 'Proposed meaning';

  @override
  String get semanticQuality => 'Semantic Quality';

  @override
  String get labLead => 'Find services that can provide the result you need.';

  @override
  String get labOutput => 'What do you need?';

  @override
  String get labInput => 'What do you already have?';

  @override
  String get labChoose => 'Choose a result';

  @override
  String get labNone => 'None';

  @override
  String get labSearch => 'Find services';

  @override
  String get labReset => 'Clear';

  @override
  String get labNote =>
      'Select the type of information only. Search does not contact services.';

  @override
  String get labNoChoices =>
      'No output is selectable. Check that providers are online and you have access to published services, then select Refresh.';

  @override
  String get labResults => 'Results';

  @override
  String get labHint => 'Choose a result and select “Find services”.';

  @override
  String get labEmpty =>
      'No services available for this request. Try a different result.';

  @override
  String get labPartial => 'Only the first results are shown.';

  @override
  String get labGood => 'Compatible';

  @override
  String get labCheck => 'Needs review';

  @override
  String get labBad => 'Incompatible';

  @override
  String get labWhy => 'Why?';

  @override
  String get labMatch => 'The service meets the request.';

  @override
  String get labMismatch => 'The service does not meet all requirements.';

  @override
  String get labUnsure =>
      'There is not enough information to confirm compatibility.';

  @override
  String get labNeedsInput => 'An input required by the service is missing.';

  @override
  String get labDiffInput =>
      'The selected input does not match the requirement.';

  @override
  String get labDiffOutput =>
      'The offered result differs from the requested one.';

  @override
  String get labFailure => 'Search is unavailable. Try again.';

  @override
  String get labBusy => 'Too many requests. Wait before refreshing.';

  @override
  String get labLarge => 'The request exceeds the server’s search limits.';

  @override
  String get labTimeout => 'Search took too long. Try again.';

  @override
  String get labRequested => 'Requested result';

  @override
  String get labGiven => 'Available input';

  @override
  String get labOther =>
      'Try changing the available input or requested result.';

  @override
  String get labAsk => 'Ask the service owner to check the requirements.';

  @override
  String get discoveryLab => 'Discovery Lab';

  @override
  String get sparqlConsole => 'SPARQL Console';

  @override
  String get statsTitle => 'Statistics';

  @override
  String get statsPeriod => 'Semantic searches';

  @override
  String get statsHour => 'Last hour';

  @override
  String get statsDay => '24 hours';

  @override
  String get statsWeek => '7 days';

  @override
  String get statsAll => 'All searches';

  @override
  String get statsReset => 'Show all';

  @override
  String get statsCount => 'Searches';

  @override
  String get statsCompleted => 'Completed requests';

  @override
  String get statsMean => 'Average time';

  @override
  String get statsPer => 'Per search';

  @override
  String get statsPercentile => '95% within';

  @override
  String get statsEstimate => 'Estimate for 95 in 100 searches';

  @override
  String get statsTimes => 'Response times';

  @override
  String get statsValues => 'View values';

  @override
  String get statsStart => 'Start';

  @override
  String get statsTop => 'Most frequent searches';

  @override
  String get statsHint => 'Select a search to see its response times.';

  @override
  String get statsOther => 'Other searches';

  @override
  String get statsFoot =>
      'Times exclude the network and service execution. History resets on restart.';

  @override
  String get statsEmpty => 'No searches completed during the available period.';

  @override
  String get statsMissing => 'History unavailable';

  @override
  String get statsNoGroup => 'No searches with an identified meaning.';

  @override
  String get statsIncomplete =>
      'Some measurements are missing. Counts are partial.';

  @override
  String get statsLimited =>
      'Partial ranking. Entries beyond the limit are included in other searches.';

  @override
  String get statsFailure => 'Statistics unavailable. Try again.';

  @override
  String get statsFrom => 'Data available from';

  @override
  String get statsUntil => 'to';

  @override
  String get statsBefore => 'Previous interval';

  @override
  String get statsAfter => 'Next interval';

  @override
  String get systemHealth => 'System Health';

  @override
  String get aiAddConfiguration => '+ New configuration';

  @override
  String get aiAWSBedrockConfigurationOnlyNative =>
      'AWS Bedrock · Configuration only. Native authentication, diagnostics and activation are unavailable.';

  @override
  String get aiAccessDeniedCheckTheSession =>
      'Access denied. Check the session and credential intent.';

  @override
  String get aiActivate => 'Activate';

  @override
  String get aiActive => 'Active';

  @override
  String get aiAdvancedSettings => 'Advanced settings';

  @override
  String get aiAllConfigurations => 'All configurations';

  @override
  String get aiAuditHistory => 'Audit history';

  @override
  String get aiAuthentication => 'Authentication';

  @override
  String get aiAuthenticationFailed => 'Authentication failed';

  @override
  String get aiAvailableModels => 'Available models';

  @override
  String get aiBackToConfiguration => 'Back to configuration';

  @override
  String get aiAllowHttp => 'Allow insecure HTTP';

  @override
  String get aiHttpWarning =>
      'HTTP (unencrypted). This connection does not verify the provider’s identity. Someone with network access may intercept or change information sent to this provider and its responses.';

  @override
  String get aiNoneDiagnostics =>
      'No credentials will be sent. Activation requires a separate semantic grant and successful test inference.';

  @override
  String get aiBadEndpoint =>
      'Invalid Base URL. Use a lowercase host without credentials, query, fragment or trailing slash.';

  @override
  String get aiPublicHttps => 'HTTPS required for public providers.';

  @override
  String get aiHttpRequired =>
      'Private HTTP authorization required. Confirm Allow insecure HTTP.';

  @override
  String get aiDenied =>
      'Destination not authorized. Check the host, port and network range with the operator.';

  @override
  String get aiMissingPolicy =>
      'Private network policy missing. Ask the operator to configure a grant.';

  @override
  String get aiHttpCredentials =>
      'Credentials prohibited over HTTP. Select None.';

  @override
  String get aiBadModel =>
      'Enter a model identifier of 1–128 characters starting with a letter or digit. Only ASCII letters, digits and _ . : / - are allowed. Avoid repeated dots.';

  @override
  String get aiBadName =>
      'Invalid configuration name. Start with a letter or digit. Use up to 80 ASCII letters, digits, internal spaces, dots, underscores or hyphens.';

  @override
  String get aiBadAuth =>
      'Unsupported authentication mode. Check the adapter, deployment and grant.';

  @override
  String get aiBadDescription =>
      'Use up to 240 characters without control characters.';

  @override
  String get aiCompatible => 'OpenAI Compatible';

  @override
  String get aiReviewPolicy =>
      'Review the installation grant, then confirm and save the destination again.';

  @override
  String get aiBaseURL => 'Base URL';

  @override
  String get aiBearerOrAPIKeyOperator => 'Bearer or API key (operator grant)';

  @override
  String get aiCancel => 'Cancel';

  @override
  String get aiClientIdentityPassword => 'Client identity password';

  @override
  String get aiConfigurationChanged => 'Configuration changed';

  @override
  String get aiReconfirm => 'Configuration changed. Reload and reconfirm.';

  @override
  String get aiConfigurationName => 'Configuration name';

  @override
  String get aiConfigureCredentials => 'Configure credentials';

  @override
  String get aiConfirm => 'Confirm';

  @override
  String get aiConfirmAction => 'Confirm action';

  @override
  String get aiConfirmReplacement => 'Confirm replacement';

  @override
  String get aiConflictCheckNameInstallationKeys =>
      'Conflict. Check name, installation keys and exact network grant.';

  @override
  String get aiConnection => 'Connection';

  @override
  String get aiCredentialConfigured => 'Credential configured';

  @override
  String get aiCustom => 'Custom';

  @override
  String get aiDeactivate => 'Deactivate';

  @override
  String get aiDeactivateToEditOrRotate =>
      'Deactivate to edit or rotate credentials, or duplicate to prepare a replacement.';

  @override
  String get aiDelete => 'Delete';

  @override
  String get aiDeployment => 'Deployment';

  @override
  String get aiDeploymentName => 'Deployment name';

  @override
  String get aiDescriptionOptional => 'Description (optional)';

  @override
  String get aiDiagnosticCapacityReached => 'Diagnostic capacity reached';

  @override
  String get aiDiagnostics => 'Diagnostics';

  @override
  String get aiDiscardChanges => 'Discard changes';

  @override
  String get aiDiscardPrompt => 'Discard unsaved changes?';

  @override
  String get aiDuplicate => 'Duplicate';

  @override
  String get aiDuplicateWithoutCredentials => 'Duplicate without credentials';

  @override
  String get aiGeneral => 'General';

  @override
  String get aiHosted => 'Hosted';

  @override
  String get aiInactive => 'Inactive';

  @override
  String get aiInferenceVerified => 'Inference verified';

  @override
  String get aiInstallation => 'Installation';

  @override
  String get aiInvalidResponse => 'Invalid Studio API response';

  @override
  String get aiProviderProtocol =>
      'Unexpected provider response. Check the HTTP format, content type and selected protocol.';

  @override
  String get aiInvalidCatalog =>
      'Invalid model catalog. Check the JSON data array and model IDs.';

  @override
  String get aiInvalidSettingsCheckTheName =>
      'Request rejected. Check adapter requirements and reload the current configuration.';

  @override
  String get aiLastDiagnosticThisSessionNot =>
      'Last diagnostic this session · Not tested';

  @override
  String get aiModel => 'Model';

  @override
  String get aiModelDiscoveryUnsupportedConnectionChecks =>
      'Model discovery unsupported. Connection checks TLS only.';

  @override
  String get aiModelIdentifier => 'Model identifier';

  @override
  String get aiNetworkOrProviderUnavailable =>
      'Network or provider unavailable';

  @override
  String get aiNetworkPolicyBlockedReviewThe =>
      'Policy changed. Review the grant, save the configuration again and retest.';

  @override
  String get aiNetworkPolicyRejectedTheDestination =>
      'Policy blocked this test. Check the destination grant and explicit inference authorization.';

  @override
  String get aiNewConfiguration => 'New configuration';

  @override
  String get aiNewConfigurationName => 'New configuration name';

  @override
  String get aiNewSecret => 'New secret';

  @override
  String get aiNext => 'Next';

  @override
  String get aiNoCredential => 'No credential';

  @override
  String get aiNoMatchingEventsInThis => 'No matching events in this window.';

  @override
  String get aiNoSavedConfigurations => 'No saved configurations.';

  @override
  String get aiNone => 'None';

  @override
  String get aiNotVerified => 'Not verified';

  @override
  String get aiPrevious => 'Previous destination';

  @override
  String get aiProviderRejectedRequest => 'Provider rejected request';

  @override
  String get aiProviderType => 'Provider type';

  @override
  String get aiRateLimit => 'Rate limit';

  @override
  String get aiReload => 'Reload';

  @override
  String get aiReplaceCredentials => 'Replace credentials';

  @override
  String get aiRevokeCredentials => 'Revoke credentials';

  @override
  String get aiSaveConfiguration => 'Save configuration';

  @override
  String get aiSaveEditsAndRemoveThe =>
      'Save edits and remove the saved credentials?';

  @override
  String get aiSaveConfigureCredentialsAndPass =>
      'Save, configure credentials and pass diagnostic inference before activation.';

  @override
  String get aiSavedConfiguration => 'Saved configuration';

  @override
  String get aiSavingEditsClearsCredentialsAuthorize =>
      'Saving edits clears credentials. Authorize the exact destination and model before enrollment.';

  @override
  String get aiSecurityAndGovernance => 'Security and governance';

  @override
  String get aiSelectedOnly => 'Selected only';

  @override
  String get aiSelfHosted => 'Self-hosted';

  @override
  String get aiServiceUnavailable => 'Service unavailable';

  @override
  String get aiSubmitCredential => 'Submit credential';

  @override
  String get aiSubmitOnlyANewCredential =>
      'Submit only a new credential for this saved destination. Stored values cannot be read.';

  @override
  String get aiSuccessful => 'Successful';

  @override
  String get aiSyntheticDiagnosticsOnlySemanticTransmission =>
      'Diagnostics use synthetic data. Registration assistance requires separate approval in Usage. Ask the operator to authorize the exact endpoint, model, zone and network scope. Check TLS settings for HTTPS. Inference requires explicit permission. Public services may charge for requests. Never place secrets in settings.';

  @override
  String get aiTLSFailure => 'TLS failure';

  @override
  String get aiTLSReachableOnly => 'TLS reachable only';

  @override
  String get aiTestConnection => 'Test connection';

  @override
  String get aiTestInference => 'Test inference';

  @override
  String get aiTimeout =>
      'Timed out. Check provider availability and latency before retrying.';

  @override
  String get aiUnexpectedResponse => 'Unexpected response';

  @override
  String get aiUnsupportedOperation => 'Unsupported operation';

  @override
  String get aiProviders => 'AI Providers';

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
  String get idpIssuerError => 'Enter an HTTPS issuer URL.';

  @override
  String get idpAudienceError => 'Audience is required.';

  @override
  String get idpScopesError => 'Enter at least one scope.';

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
  String get usersSubtitle => 'Manage user access and application permissions.';

  @override
  String get usersUserTab => 'Users';

  @override
  String get usersRolesTab => 'Roles';

  @override
  String get usersSearch => 'Search users by name, email or subject';

  @override
  String get usersAllStates => 'All states';

  @override
  String get usersRefresh => 'Refresh users';

  @override
  String usersTotal(String count) {
    return '$count matching users';
  }

  @override
  String get usersUnavailable => '—';

  @override
  String get usersUnavailableService =>
      'The user service is unavailable. Try again later.';

  @override
  String get usersRequestFailed =>
      'Unable to load or update user information. Try again.';

  @override
  String get usersInvalidAssignment =>
      'Invalid assignment. Check exact resource identifiers and incompatible legacy consumer grants.';

  @override
  String get usersInvalidResources =>
      'Use exact resource URNs and valid review jurisdiction JSON.';

  @override
  String get usersDenied => 'Administrator access was denied.';

  @override
  String get usersMissing => 'This account no longer exists.';

  @override
  String get usersConflict =>
      'This account changed. Load and review current details before saving again. Your draft remains visible until then.';

  @override
  String get usersLoadCurrent => 'Load current account';

  @override
  String get usersDiscardTitle => 'Discard unsaved changes?';

  @override
  String get usersDiscardPrompt =>
      'This action will discard the current role and resource edits.';

  @override
  String get usersDiscard => 'Discard changes';

  @override
  String get usersSaved => 'Changes saved.';

  @override
  String get usersEmpty => 'No users have been registered.';

  @override
  String get usersNoResults => 'No users match these filters.';

  @override
  String get usersUser => 'User';

  @override
  String get usersEmail => 'Email';

  @override
  String get usersRoles => 'Roles';

  @override
  String get usersRoleDescription => 'Description';

  @override
  String get usersCloseDetails => 'Close details';

  @override
  String get usersStatus => 'Status';

  @override
  String get usersLastLogin => 'Last login';

  @override
  String get usersActions => 'Actions';

  @override
  String get usersOpenDetails => 'Open user details';

  @override
  String get usersPrevious => 'Previous page';

  @override
  String get usersNext => 'Next page';

  @override
  String get usersSelect => 'Select a user to view details.';

  @override
  String get usersActive => 'Active';

  @override
  String get usersPending => 'Pending';

  @override
  String get usersDisabled => 'Disabled';

  @override
  String get usersProtected => 'Protected administrator';

  @override
  String get usersInstallationOwned => 'Installation-owned identity';

  @override
  String get usersAllExplanation =>
      'ALL provides complete supported application and administrative authority, subject to mandatory governance requirements. This protected account is read only.';

  @override
  String get usersAssignRoles => 'Assigned roles';

  @override
  String get usersRolesHint =>
      'Registry permissions apply to the entire Registry, including future providers and capabilities.';

  @override
  String get usersRoleAll => 'ALL';

  @override
  String get usersRoleRegistryOperator => 'Registry Operator';

  @override
  String get usersRoleSemanticSteward => 'Semantic Steward';

  @override
  String get usersRoleSemanticReviewer => 'Semantic Reviewer';

  @override
  String get usersRoleSemanticConsumer => 'Semantic Consumer';

  @override
  String get usersRoleAuditor => 'Auditor';

  @override
  String get usersRegistryOperatorDescription =>
      'Registry inspection and management without approval.';

  @override
  String get usersStewardDescription =>
      'Enterprise catalog management and Registry approval.';

  @override
  String get usersReviewerDescription =>
      'Independent mapping review. Registry approval is separate.';

  @override
  String get usersConsumerDescription =>
      'Discovery and capability inspection within assigned resources.';

  @override
  String get usersAuditorDescription =>
      'Read ontology concepts and installation-wide search statistics.';

  @override
  String get usersRoleScope =>
      'Search and review also depend on assigned resources and revisions.';

  @override
  String get usersAdminRole => 'Administrator role';

  @override
  String get usersPermissionLabel => 'Permissions';

  @override
  String get usersPermissionMissing => 'Permissions unavailable';

  @override
  String get idpLeavePrompt =>
      'Leaving will discard changes to the identity provider.';

  @override
  String get usersResourceAccess => 'Discovery and mapping review';

  @override
  String get usersResourceHint =>
      'These operations require separate resource or revision assignments.';

  @override
  String get usersRegistryResources => 'Registry resources';

  @override
  String get usersDiscoveryResources => 'Discovery resources';

  @override
  String get usersReviewRevisions => 'Review revisions';

  @override
  String get usersMappingRevisions => 'Mapping review revisions';

  @override
  String get usersRevisionHint =>
      'JSON map of exact revision URNs to reviewer jurisdiction objects';

  @override
  String get usersUrnHint => 'One exact resource URN per line';

  @override
  String get usersLegacy => 'Legacy permissions';

  @override
  String get usersLegacyHint =>
      'Migrated direct grants and their original jurisdictions; these cannot be added.';

  @override
  String get usersRevoke => 'Revoke permission';

  @override
  String get usersRevokePrompt =>
      'Revoke this migrated direct permission? This cannot be undone here.';

  @override
  String get usersSave => 'Save changes';

  @override
  String get usersEnable => 'Enable account';

  @override
  String get usersDisable => 'Disable account';

  @override
  String get usersEnablePrompt =>
      'Enable this account with its existing assignments?';

  @override
  String get usersDisablePrompt =>
      'Disable this account? Protected application access will stop immediately.';

  @override
  String get usersConfirm => 'Confirm';

  @override
  String get usersTechnicalDetails => 'Identity and change details';

  @override
  String get usersIssuer => 'Verified issuer';

  @override
  String get usersSubject => 'Subject';

  @override
  String get usersRegistered => 'Registered';

  @override
  String get usersChangedAt => 'Last changed';

  @override
  String get usersChangedBy => 'Changed by';

  @override
  String get usersPermissions => 'Supported operations';

  @override
  String get usersAssignable => 'Assignable';

  @override
  String get usersReserved => 'Reserved';

  @override
  String get usersPendingMessage =>
      'Your account has been registered. Please contact your administrator to obtain access permissions.';

  @override
  String get usersDisabledMessage =>
      'Your account is disabled. Contact your administrator.';

  @override
  String get usersRestrictedMessage =>
      'Your active account has no currently usable application permissions.';

  @override
  String get usersCheckAccess => 'Check access';

  @override
  String get policies => 'Policies';

  @override
  String versionLabel(String version) {
    return 'Version $version';
  }

  @override
  String get providers => 'Providers';

  @override
  String get providerNameUnavailable => 'Name unavailable';

  @override
  String get detailCapabilityAssociation => 'Capability association';

  @override
  String get detailCanonicalNameUnavailable =>
      'Canonical name not available in this row';

  @override
  String get detailFieldAssociationDirectionUnavailable =>
      'Field association (direction unavailable)';

  @override
  String get detailInputAssociation => 'Input field association';

  @override
  String get detailAssociationRationaleUnavailable =>
      'Why this association was chosen: not established by this view.';

  @override
  String get detailAssociationCompletenessUnavailable =>
      'Whole-capability completeness: not established by this view.';

  @override
  String get detailAssociationActionUnavailable =>
      'Required human action: not established by this view.';

  @override
  String get runtimeLeaseNotHealth =>
      'An active asset lease shows registered presence. Only live registrations with eligible offering pins indicate capability availability. Expired registrations are retained for reference. Endpoint health is not measured.';

  @override
  String get detailOutputAssociation => 'Output field association';

  @override
  String providerReference(String id) {
    return 'Reference: $id';
  }

  @override
  String get columnPublication => 'Publication';

  @override
  String get approvals => 'Approvals';

  @override
  String get triage => 'Triage';

  @override
  String get backToProviders => 'Back to Providers';

  @override
  String get publicationCurrent => 'Current';

  @override
  String get publicationWithdrawn => 'Withdrawn';

  @override
  String get detailCapabilities => 'Capabilities';

  @override
  String get detailContracts => 'Contracts';

  @override
  String get detailSemanticMapping => 'Semantic Mapping';

  @override
  String get detailInstances => 'Instances';

  @override
  String get detailHistory => 'History';

  @override
  String get detailCapability => 'Capability';

  @override
  String get detailCanonicalDefinition => 'Business meaning';

  @override
  String get detailMeaning => 'Meaning';

  @override
  String get detailDefinition => 'Definition';

  @override
  String get detailAgentDescription => 'Agent description';

  @override
  String get detailHistoricalName => 'Historical resource name';

  @override
  String get detailMetadataRole => 'Source field or predicate';

  @override
  String get detailMetadataSource => 'Metadata source';

  @override
  String get detailMetadataSourceRevision => 'Metadata source revision';

  @override
  String get detailMetadataLanguage => 'Language';

  @override
  String get detailMetadataPredicate => 'Annotation predicate';

  @override
  String get detailMetadataGraph => 'Annotation graph';

  @override
  String get detailOntologyNotDeclared => 'Ontology identity not declared';

  @override
  String get detailMetadataOntology => 'Ontology identity';

  @override
  String get detailMetadataEdition => 'Ontology edition';

  @override
  String get detailShowTechnicalDetails => 'Show technical details';

  @override
  String get detailSelectRow => 'Select a row to inspect its declared meaning.';

  @override
  String get detailConceptDefinition => 'Concept definition';

  @override
  String get detailProviderName => 'Provider name';

  @override
  String detailMappingSentence(String level, String source, String target) {
    return 'This $level associates $source with $target.';
  }

  @override
  String detailCapabilityMappingSentence(String target) {
    return 'This capability is associated with $target.';
  }

  @override
  String get approvalIntro =>
      'Review how a provider’s capabilities and information relate to the enterprise catalog.';

  @override
  String get approvalEmpty => 'No registrations are awaiting your review.';

  @override
  String get approvalBack => 'Back to pending registrations';

  @override
  String get approvalFirst => 'Publish this registration when eligible.';

  @override
  String get approvalCoexist =>
      'Publish alongside existing versions. They remain available.';

  @override
  String get approvalReplace =>
      'Replace the selected publication when eligible. Its history will be retained.';

  @override
  String get approvalPrevious => 'Previously rejected';

  @override
  String get approvalProposal => 'Complete proposal';

  @override
  String get approvalChanges => 'Compare changes';

  @override
  String get approvalConfirm => 'Confirm proposal';

  @override
  String get approvalReject => 'Reject proposal';

  @override
  String get approvalReason => 'Reason (required)';

  @override
  String get approvalScope =>
      'Your decision covers every capability and property in this exact revision.';

  @override
  String get approvalRejected =>
      'Revision rejected. The provider can read your reason.';

  @override
  String get approvalPublished => 'Registration published.';

  @override
  String get approvalReadOnly => 'Read-only access';

  @override
  String get approvalChanged =>
      'This proposal is no longer available for review. Refresh the list.';

  @override
  String get approvalFailed =>
      'Unable to load registrations. Refresh to try again.';

  @override
  String get approvalUnknown =>
      'The decision outcome could not be verified. Check the registration history before retrying.';

  @override
  String get approvalBefore => 'Comparison revision';

  @override
  String get approvalBaseline => 'Published registration revision';

  @override
  String get detailPublicationId => 'Publication ID';

  @override
  String get detailSuccessorPublication => 'Successor publication ID';

  @override
  String get detailRegistrationRevision => 'Registration revision';

  @override
  String get detailInspectRevisions => 'Select to view revisions';

  @override
  String get filterPublication => 'Filter by publication';

  @override
  String get detailAllPublications => 'All published versions';

  @override
  String get detailConcurrent => 'Published alongside other current versions';

  @override
  String get detailPublished => 'Published';

  @override
  String get detailVersionUnavailable => 'Version unavailable';

  @override
  String get detailApiVersion => 'API version';

  @override
  String get detailContractVersion => 'Contract version';

  @override
  String get detailAssetOnly => 'Asset only';

  @override
  String get detailOfferingRegistered => 'Offering registered';

  @override
  String get detailLeaseScope => 'Registration scope';

  @override
  String get detailFilterOffering => 'Only this offering';

  @override
  String get detailFilterCapability => 'Only this capability';

  @override
  String get detailNoMatches =>
      'No matching runtime registrations for this offering.';

  @override
  String get detailRegistrationLease => 'Provider lease';

  @override
  String get detailCurrentScope => 'Selected offering';

  @override
  String get approvalAdded => 'Added';

  @override
  String get approvalRemoved => 'Removed';

  @override
  String get approvalModified => 'Contract changed';

  @override
  String get approvalMapping => 'Business meaning changed';

  @override
  String get approvalUnchanged => 'Unchanged';

  @override
  String get approvalMeaning => 'Proposed meaning';

  @override
  String reviewAutoCount(int count) {
    return '$count automatic';
  }

  @override
  String reviewAiCount(int count) {
    return '$count AI-assisted';
  }

  @override
  String get rejectVisible => 'The provider can read your reason.';

  @override
  String get reviewNoEvidence => 'No additional explanation available.';

  @override
  String get rejectScope =>
      'Reject this entire revision? Existing publications stay unchanged.';

  @override
  String rejectAi(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: 'Includes $count AI-assisted associations.',
      one: 'Includes 1 AI-assisted association.',
    );
    return '$_temp0';
  }

  @override
  String get approvalRequired => 'Required';

  @override
  String get approvalOptional => 'Optional';

  @override
  String get approvalEffect => 'Publication effect';

  @override
  String get approvalPending => 'Pending registrations';

  @override
  String get registryIntro =>
      'Explore published providers and their declared meaning.';

  @override
  String get detailCapabilitiesIntro =>
      'Canonical capability meaning and the provider offering are shown separately.';

  @override
  String get detailContractsIntro =>
      'Select an interaction contract to inspect declared inputs and outputs.';

  @override
  String get detailMappingIntro =>
      'Associations express only the granularity supported by the selected evidence.';

  @override
  String get detailHistoryIntro =>
      'Events show only publication changes supported by the historical record.';

  @override
  String get detailHideTechnicalDetails => 'Hide technical details';

  @override
  String get detailDescription => 'Description';

  @override
  String get detailAgent => 'Agent';

  @override
  String get detailTechnicalName => 'Source operation or tool name';

  @override
  String get detailProviderDescription => 'Provider description';

  @override
  String get detailOfferingDescription => 'Provider offering description';

  @override
  String get detailVersion => 'Version';

  @override
  String get detailCapabilityRevision => 'Capability revision';

  @override
  String get detailOffering => 'Offering';

  @override
  String get detailOfferingRevision => 'Offering revision';

  @override
  String get detailAssetRevision => 'Asset revision';

  @override
  String get searchCapabilities => 'Search capabilities';

  @override
  String get clearSearch => 'Clear search';

  @override
  String get backToCapabilities => 'Back to capabilities';

  @override
  String get semanticView => 'Semantic View';

  @override
  String get direction => 'Direction';

  @override
  String get providerProperty => 'Provider property';

  @override
  String get semanticSource => 'Semantic source';

  @override
  String get legacyProviderScope =>
      'Provider-wide results. This source does not establish offering scope.';

  @override
  String get contractFormat => 'Format';

  @override
  String get contractNullable => 'Nullable';

  @override
  String get contractItems => 'Array items';

  @override
  String get contractCardinality => 'Cardinality';

  @override
  String get detailContract => 'Contract';

  @override
  String get detailContractRevision => 'Contract revision';

  @override
  String get detailTechnicalReferencesAndProvenance =>
      'Technical references and provenance';

  @override
  String get contractMembersUnavailable =>
      'No published contract members are available.';

  @override
  String get contractOperations => 'Operations';

  @override
  String get contractTools => 'Tools';

  @override
  String get contractSkills => 'Skills';

  @override
  String get contractInput => 'Input';

  @override
  String get contractOutput => 'Output';

  @override
  String get contractMetadata => 'Metadata';

  @override
  String get contractMethod => 'Method';

  @override
  String get contractPath => 'API path';

  @override
  String get contractOperationId => 'Operation ID';

  @override
  String get contractToolName => 'Tool name';

  @override
  String get contractSkillId => 'Skill identifier';

  @override
  String get contractAgentVersion => 'Agent version';

  @override
  String get contractProtocolVersion => 'Protocol version';

  @override
  String get contractInteractionMode => 'Interaction mode';

  @override
  String get contractTransport => 'Transport';

  @override
  String get contractInputModes => 'Input modes';

  @override
  String get contractOutputModes => 'Output modes';

  @override
  String get contractProtocol => 'Protocol';

  @override
  String get contractNoFields => 'No fields declared.';

  @override
  String get contractSchemaUnavailable =>
      'Structured fields are not declared or available from this source.';

  @override
  String get contractPartialSchema =>
      'Only supported declared fields are shown.';

  @override
  String get contractFieldName => 'Name';

  @override
  String get contractDataType => 'Data type';

  @override
  String get contractRequired => 'Required';

  @override
  String get contractUnknown => 'Unknown';

  @override
  String get contractYes => 'Yes';

  @override
  String get contractNo => 'No';

  @override
  String get contractAllowedValues => 'Allowed values';

  @override
  String get contractParameter => 'Parameter';

  @override
  String get contractRequestBody => 'Request body';

  @override
  String get contractResponseBody => 'Response body';

  @override
  String get contractDeclaredSchema => 'Declared schema';

  @override
  String get detailSourceId => 'Source ID';

  @override
  String get detailSourceRevision => 'Source revision';

  @override
  String get detailBindingRevision => 'Binding revision';

  @override
  String get detailTarget => 'Business concept';

  @override
  String get detailProviderField => 'Provider field or capability';

  @override
  String get detailBusinessSource => 'Business source';

  @override
  String get detailEnterpriseCatalog => 'Enterprise Catalog';

  @override
  String get detailKarabakomNative => 'Karabakom Native';

  @override
  String get detailSourceUnavailable => 'Source unavailable';

  @override
  String get detailUnnamedResource => 'Unnamed resource';

  @override
  String get detailEdition => 'Edition';

  @override
  String get detailOntology => 'Ontology';

  @override
  String get detailCategory => 'Category';

  @override
  String get detailEvidence => 'Evidence ID';

  @override
  String get detailSelector => 'Target selector';

  @override
  String get detailInstance => 'Instance';

  @override
  String detailInstanceReference(String reference) {
    return 'Instance · ref $reference';
  }

  @override
  String get detailAuthorizedCapabilities => 'Authorized capabilities';

  @override
  String get detailLastHeartbeat => 'Last heartbeat';

  @override
  String get detailEventSupersession => 'Supersession';

  @override
  String get detailExpiration => 'Expires at';

  @override
  String get detailEvent => 'Event';

  @override
  String get detailTime => 'Time';

  @override
  String get detailEventId => 'Event ID';

  @override
  String get detailAffectedResource => 'Affected resource';

  @override
  String get detailAffectedRevision => 'Affected revision';

  @override
  String get detailRegistrationId => 'Registration ID';

  @override
  String get detailEventPublication => 'Publication';

  @override
  String get detailEventRevision => 'Revision';

  @override
  String get detailEventWithdrawal => 'Withdrawal';

  @override
  String get loadingProviderDetail => 'Loading provider details';

  @override
  String get providerUnavailableInView => 'Provider unavailable in this view.';

  @override
  String get providerDetailLoadFailed =>
      'Unable to load provider details. Use Refresh to try again.';

  @override
  String get noProviderSections =>
      'No provider sections are available in this view.';

  @override
  String get noProviderCapabilities => 'No visible capabilities in this view.';

  @override
  String get noProviderContracts => 'No visible contracts in this view.';

  @override
  String get noProviderMappings =>
      'No published semantic mapping evidence in this view.';

  @override
  String get noVisibleInstances => 'No visible instances observed.';

  @override
  String get runtimeObservationUnavailable =>
      'Runtime observation unavailable.';

  @override
  String get noProviderHistory =>
      'No visible publication history in this view.';

  @override
  String get technicalReferenceCopied => 'Technical reference copied.';

  @override
  String providerLastUpdated(String time) {
    return 'Last updated $time';
  }

  @override
  String runtimeObservedAt(String time) {
    return 'Observed $time';
  }

  @override
  String runtimeObservationAttempted(String time) {
    return 'Observation attempted $time';
  }

  @override
  String detailUtcTime(String time) {
    return '$time UTC';
  }

  @override
  String detailLocalTime(String time, String zone) {
    return '$time $zone';
  }

  @override
  String detailCorrelationId(String id) {
    return 'Correlation ID: $id';
  }

  @override
  String copyTechnicalReference(String field) {
    return 'Copy $field';
  }

  @override
  String get searchProviders => 'Search providers';

  @override
  String get allOrigins => 'All origins';

  @override
  String get allDomains => 'All domains';

  @override
  String get allStatuses => 'All statuses';

  @override
  String get visibility => 'Visibility';

  @override
  String get currentProviders => 'Current providers';

  @override
  String get withdrawnProviders => 'Withdrawn providers';

  @override
  String get refresh => 'Refresh';

  @override
  String get columnLease => 'Lease';

  @override
  String get columnProvider => 'Provider';

  @override
  String get columnOrigin => 'Origin';

  @override
  String get columnDomain => 'Domain';

  @override
  String get columnLastUpdated => 'Last updated';

  @override
  String get originNative => 'Native';

  @override
  String get originOpenApi => 'OpenAPI';

  @override
  String get originMcp => 'MCP';

  @override
  String get originA2a => 'A2A';

  @override
  String get domainBanking => 'Banking';

  @override
  String get domainInsurance => 'Insurance';

  @override
  String get domainManufacturing => 'Manufacturing';

  @override
  String get domainUnclassified => 'Unclassified';

  @override
  String get leaseActive => 'Active';

  @override
  String get leaseExpiring => 'Expiring';

  @override
  String get leaseExpired => 'Expired';

  @override
  String get leaseUnknown => 'Unknown';

  @override
  String get registryUnauthorized =>
      'Registry access is unavailable. Check access or contact your administrator.';

  @override
  String get registryResourceLimit =>
      'This result exceeds a resource limit. Narrow the search or select a smaller page, then retry.';

  @override
  String get registryBusy =>
      'The Registry is busy or receiving too many requests. Wait briefly, then retry.';

  @override
  String get registryTimeout =>
      'The Registry did not complete the request in time. Narrow the search and retry.';

  @override
  String get registryUnavailable =>
      'Unable to load providers. Check the connection and refresh.';

  @override
  String get leaseRefreshUnavailable =>
      'Lease status could not be refreshed. Use Refresh to reload the page.';

  @override
  String get emptyProviders => 'No current providers are published.';

  @override
  String get noMatchingProviders => 'No providers match these filters.';

  @override
  String get selectCapabilityForSection =>
      'Select a capability to view this section.';

  @override
  String get loadingProviders => 'Loading providers';

  @override
  String get pageSize => 'Page size';

  @override
  String pageNumber(int number) {
    return 'Page $number';
  }

  @override
  String openProvider(String name) {
    return 'Open provider $name';
  }

  @override
  String get triageTitle => 'Private registrations';

  @override
  String get triageIntro =>
      'Check progress or select a registration that needs attention.';

  @override
  String get triageSearch => 'Search registrations';

  @override
  String get triageEmpty => 'No matching registrations.';

  @override
  String get triageSelect => 'Select a registration to inspect its evidence.';

  @override
  String get triageIssues => 'Issues';

  @override
  String get triageResults => 'Validation results';

  @override
  String get triagePrivate => 'Private';

  @override
  String get triageResolve => 'How to resolve';

  @override
  String get triageOwner => 'Provider owner';

  @override
  String get triageSteward => 'Data steward';

  @override
  String get triageCategory => 'Issue type';

  @override
  String get triageSeverity => 'Severity';

  @override
  String get triageBlocking => 'Blocking';

  @override
  String get triageDate => 'Registration dates';

  @override
  String get triageBack => 'All registrations';

  @override
  String get triageAll => 'All';

  @override
  String get triageAmbiguous => 'Ambiguous meaning';

  @override
  String get triageConflict => 'Contradictory evidence';

  @override
  String get triageUnmatched => 'No matching meaning';

  @override
  String get triageSchema => 'Missing output schema';

  @override
  String get triageUnsupported => 'Unsupported output schema';

  @override
  String get triageIncomplete => 'Incomplete contract';

  @override
  String get triageCoverageFailed => 'Incomplete semantic coverage';

  @override
  String get triageShacl => 'Publication candidate SHACL validation';

  @override
  String get triageCoverage => 'Semantic target coverage';

  @override
  String get triageCanonical => 'Canonical capability unavailable';

  @override
  String get triageIdentity => 'Identity review required';

  @override
  String get triageGraph => 'Publication validation failed';

  @override
  String get triageLimit => 'Evidence limit exceeded';

  @override
  String get triageFailed => 'Automatic qualification failed';

  @override
  String get triageMeaning => 'Possible meaning';

  @override
  String get triageDefinition => 'Definition';

  @override
  String get triageExplain =>
      'Automatic matching could not establish one consistent meaning.';

  @override
  String get triageClarify =>
      'Clarify the capability or property description and schema, then submit the corrected registration.';

  @override
  String get triageCatalog =>
      'Check the catalog with a data steward. If a concept or synonym is missing, request governed creation or enrichment before resubmitting.';

  @override
  String get triageCorrect =>
      'Ask the provider developer to correct the authoritative contract, including descriptions and complete input and output schemas. Submit a new revision for automatic reassessment.';

  @override
  String get triageSkill =>
      'This historical assessment required a structured contract. Ask the provider developer to resubmit the A2A card for reassessment. Structured skill contracts are optional.';

  @override
  String get triageMcp =>
      'This historical assessment required outputSchema. Ask the provider developer to resubmit the MCP catalog for reassessment. Only inputSchema is mandatory.';

  @override
  String get triageReview =>
      'Review the retained contract and validation evidence with the provider. Check the governed identity, dependencies and applicable constraints before resubmitting.';

  @override
  String get uxInitial => 'Initial assessment';

  @override
  String get uxPublication => 'Current publication';

  @override
  String get uxPublished => 'Published';

  @override
  String get uxPending => 'Private · Awaiting approval';

  @override
  String get uxPrivate => 'Private · In Triage';

  @override
  String get uxQualified => 'Qualification passed';

  @override
  String get uxAttention => 'Needs attention';

  @override
  String get uxUnknownAssessment => 'Overall result unavailable';

  @override
  String get uxAssessedUnmatched =>
      'All expected items were assessed. At least one meaning could not be established or its capability was unavailable.';

  @override
  String get uxMatchProblem =>
      'A meaning could not be established or its capability was unavailable.';

  @override
  String get uxReviewIssues => 'Review issues';

  @override
  String get uxReviewProposal => 'Review proposed meanings';

  @override
  String get uxConfirmationMissing => 'Confirmation not documented';

  @override
  String get uxConfirmed => 'Confirmed';

  @override
  String get uxProposal => 'Proposed';

  @override
  String get uxNoCorrection => 'No manual correction recorded';

  @override
  String get uxNoEvidence => 'Meaning unavailable';

  @override
  String get uxReadDetails => 'View details';

  @override
  String get uxProposalHint =>
      'Open a field to review the proposal. This does not confirm it.';

  @override
  String get uxReadMapping =>
      'Select an item to see its meaning and source. Published mappings are read-only.';

  @override
  String get uxMeaningStatus => 'Meaning and status';

  @override
  String get uxCandidateOnly => 'Possible meanings · No confirmed match shown';

  @override
  String get uxContractIssue =>
      'Check the declared inputs, outputs and descriptions.';

  @override
  String get triageSnapshot =>
      'These checks describe the original registration. A missing result proves neither success nor failure.';

  @override
  String get triageAdmission => 'Registration admission';

  @override
  String get triageContract => 'Technical completeness of inputs and outputs';

  @override
  String get triageSchemaCheck => 'Independent schema validation';

  @override
  String get triageMatch => 'Semantic matching and canonical availability';

  @override
  String get triageUnique => 'Identity and stewardship stage';

  @override
  String get triageValidation => 'Compilation, ownership and validation stage';

  @override
  String get triageDependencies => 'Ownership and dependency verification';

  @override
  String get triagePass => 'Passed';

  @override
  String get triageFail => 'Failed';

  @override
  String get triageUnknown => 'No result recorded';

  @override
  String get triageSkipped => 'Not executed';

  @override
  String get triageNA => 'Not applicable';

  @override
  String get triageWarning => 'Warning';

  @override
  String get validationQualification => 'Automatic qualification';

  @override
  String get triageGroup => 'Registration group';

  @override
  String get triageProgress => 'In progress';

  @override
  String get triageBusiness => 'Requires attention · Business meaning';

  @override
  String get triageService => 'Requires attention · Service';

  @override
  String get triagePending => 'Qualification pending';

  @override
  String get triageRunning => 'Assistance in progress';

  @override
  String get triageWait => 'Refresh to check progress.';

  @override
  String get triageInterrupted => 'Qualification interrupted';

  @override
  String get triageUncertain => 'Request outcome unknown';

  @override
  String get triageAuthorization => 'Authorization required';

  @override
  String get triageUnavailable => 'Assistance unavailable';

  @override
  String get triageServiceAdvice =>
      'Check service availability, configuration and authorization before resuming qualification.';

  @override
  String get triageUncertainAdvice =>
      'Check whether the service received this request before considering another attempt.';

  @override
  String get reviewThreshold => 'AI review threshold (0–1)';

  @override
  String get reviewModelConfidence =>
      'AI confidence (model estimate, not verified accuracy)';

  @override
  String get reviewLowConfidence =>
      'Review required · AI confidence below threshold';

  @override
  String get reviewMissingConfidence =>
      'Review required · AI confidence missing or invalid';

  @override
  String get triageInsufficient => 'Insufficient information';

  @override
  String get triageStructure => 'Structure requires review';

  @override
  String get triageCompare =>
      'Compare the name and description with the business definitions. Ask the provider owner to clarify which meaning is intended and correct the declaration at its source.';

  @override
  String get publishedMeaning => 'Confirmed meaning';

  @override
  String get publishedConfirmed =>
      'A reviewer confirmed the proposal for this mapping.';

  @override
  String get reviewSource => 'Match source';

  @override
  String get reviewAutomatic => 'Automatic match';

  @override
  String get reviewAssisted => 'AI-assisted match';

  @override
  String get reviewMixed => 'Mixed';

  @override
  String get reviewDeclaration => 'Provider declaration';

  @override
  String get reviewUnavailable => 'Unavailable';

  @override
  String get reviewAll => 'All match sources';

  @override
  String reviewTotal(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count associations',
      one: '1 association',
    );
    return '$_temp0';
  }

  @override
  String get reviewStatus => 'Awaiting review';

  @override
  String reviewNotice(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count AI-assisted associations',
      one: '1 AI-assisted association',
    );
    return '$_temp0 in this revision. Check the suggested meanings against the provider’s declaration.';
  }

  @override
  String get reviewDescription => 'Provider description';

  @override
  String get reviewDefinition => 'Business definition';

  @override
  String get reviewWhy => 'Why this meaning?';

  @override
  String get reviewSuggestion => 'AI-generated suggestion';

  @override
  String get reviewOther => 'Other possible meanings';

  @override
  String get reviewEdition => 'Ontology edition';

  @override
  String get reviewIdentity => 'Canonical identity';

  @override
  String get reviewModel => 'Returned model';

  @override
  String get reviewPass => 'Classification pass';

  @override
  String get reviewCapability => 'Capability';

  @override
  String get reviewPublished => 'Published';

  @override
  String get reviewSame => 'Same meaning';

  @override
  String get reviewSourceChanged => 'Match source changed';

  @override
  String get reviewDescriptionChanged => 'Description changed';

  @override
  String get reviewEditionChanged => 'Edition changed';

  @override
  String get reviewChanged => 'Changed';

  @override
  String get reviewLocked => 'AI-assisted confirmation is unavailable.';

  @override
  String get reviewEvidence => 'Review details';

  @override
  String get reviewPolicy => 'Matching policy';

  @override
  String get reviewRevision => 'Qualification revision';

  @override
  String get reviewDigest => 'Association digest';

  @override
  String get reviewConfirm => 'Confirm entire proposal?';

  @override
  String get reviewReject => 'Reject proposal?';

  @override
  String get reviewExpired =>
      'Inspection expired or incomplete. Reopen the registration to review it again.';

  @override
  String get reviewNumber => 'Number';

  @override
  String get reviewRequested => 'Requested model';

  @override
  String get reviewScope => 'Validation applies to the complete registration.';

  @override
  String get reviewAutomaticWhy =>
      'Automatic text match. No individual explanation available.';

  @override
  String get reviewNone => 'None';

  @override
  String get reviewDate => 'Registration date';

  @override
  String get reviewResult => 'Result';

  @override
  String get aiAdministration => 'Artificial Intelligence';

  @override
  String get aiProvidersTab => 'Providers';

  @override
  String get aiUsageTab => 'Usage';

  @override
  String get aiActivationNote =>
      'Activation selects a provider. Approve registration data sharing separately in Usage.';

  @override
  String get aiAssistance => 'AI assistance';

  @override
  String get aiMatching => 'Assist with registration';

  @override
  String get aiMatchingHelp =>
      'Karabakom matches automatically first. With approval, AI can help with unresolved business meanings.';

  @override
  String get aiSharing => 'Data sharing';

  @override
  String get aiPermission => 'Allow sharing with this provider';

  @override
  String get aiProjection =>
      'Semantic metadata v2 includes operation names, summaries and descriptions, field names, titles, descriptions, types, formats, parent names, roles, scalar output flags and eligible shortlisted definitions from standard ontologies and the Enterprise Catalog. Candidates may include names, labels, synonyms, business definitions, capability and property descriptions and semantic types. Credentials, examples, schemas, runtime values, internal IDs, full catalogs, graphs and complete payloads are excluded.';

  @override
  String get aiFuture =>
      'Allow automatic sharing with this provider and model for future eligible registrations from all installed sources, including eligible Enterprise Catalog definitions. Switching or deactivating the provider clears permission.';

  @override
  String get aiExcluded =>
      'Text checks can miss confidential information. Revoking permission cannot recall data already sent.';

  @override
  String get aiResponsibility =>
      'Confirm that eligible registration text may leave this installation and that the recipient account, retention, training, residency and subprocessors are acceptable. Revoke permission if these change.';

  @override
  String get aiWhatShared => 'What data is shared?';

  @override
  String get aiTransportLimit =>
      'Transport connections · 10 maximum across the server';

  @override
  String get aiConfirmSharing => 'Allow future sharing?';

  @override
  String get aiAgree => 'I agree';

  @override
  String get triageRestricted =>
      'Sharing blocked. Check names, descriptions and catalog eligibility or resolve locally.';

  @override
  String get aiLimits => 'Processing limits';

  @override
  String get aiConcurrency => 'Concurrent AI requests';

  @override
  String get aiQueue => 'Pending jobs';

  @override
  String get aiAdvanced => 'Advanced settings';

  @override
  String get aiDeadline => 'Whole job including wait (seconds)';

  @override
  String get aiShortlist => 'Candidates per target';

  @override
  String get aiTokens => 'Output tokens per call';

  @override
  String get aiRetries => 'Local capacity retries';

  @override
  String get aiDisabledStatus => 'Disabled';

  @override
  String get aiMissingProvider => 'No active provider';

  @override
  String get aiApprovalNeeded => 'Data sharing approval required';

  @override
  String get aiIncomplete => 'Configuration incomplete';

  @override
  String get aiReadyStatus => 'Ready';

  @override
  String get aiUnavailableStatus => 'Production assistance locked';

  @override
  String get aiLockedStatus =>
      'Saved settings cannot start AI requests while production is locked.';

  @override
  String get aiSelectProvider => 'Activate a configuration in Providers.';

  @override
  String get aiBlockedProvider =>
      'Check the active configuration and its network permissions in Providers.';

  @override
  String get aiNeedConsent =>
      'Review the destination and approve sharing separately.';

  @override
  String get aiSavedStatus => 'Saved status';

  @override
  String get aiSavedUsage => 'Usage settings saved.';

  @override
  String get aiStaleUsage =>
      'Configuration changed. Your draft was not applied. Reload to review the latest provider and settings before deciding again.';

  @override
  String get aiUnknownUsage =>
      'Save outcome uncertain. Reload and verify the saved settings before trying again.';

  @override
  String get aiRetryUsage => 'Could not load settings. Reload to try again.';

  @override
  String get aiInvalidUsage =>
      'Settings rejected. Check the limits and sharing permission.';

  @override
  String get aiSaveUsage => 'Save';

  @override
  String get aiDraftUsage => 'Unsaved changes';

  @override
  String get aiRangeError => 'Outside the allowed range';

  @override
  String get aiCurrentDestination => 'Active destination';

  @override
  String get aiChanges => 'Changed since last load';

  @override
  String get aiLastKnown => 'Last known status';

  @override
  String get aiUpdatedUsage =>
      'Latest settings loaded. Review before making changes.';

  @override
  String get offManual => 'Manual correction';

  @override
  String get offIndependent =>
      'Manual corrections require confirmation by an independent reviewer.';

  @override
  String get offChanged =>
      'The record has changed or is unavailable. Refresh and check the latest receipt.';

  @override
  String get offAutomatic => 'Automatic approvals';

  @override
  String get offPolicyInfo =>
      'Allow eligible deterministic proposals to proceed automatically. Leave off for human review.';

  @override
  String get offLocked => 'AI assistance is disabled for this release.';

  @override
  String get offPolicyWarning =>
      'Saving will enable automatic approval for eligible new proposals.';

  @override
  String get offMode => 'Approval method';

  @override
  String get offReceipt => 'Recorded assessment';

  @override
  String get offReady => 'Ready for review';

  @override
  String get offReview => 'Review offerings';

  @override
  String get offFailed =>
      'Could not verify the outcome. Refresh before trying again.';

  @override
  String get offRetired => 'Retired correction';

  @override
  String get offReason => 'Reason for the decision';

  @override
  String get offRequest => 'Request resubmission';

  @override
  String get offReassess => 'Reassess';

  @override
  String get offOverride => 'Save correction';

  @override
  String get offRetire => 'Retire correction';

  @override
  String get offConcept => 'Enterprise concept IRI';

  @override
  String get offEvidence =>
      'These results describe the original assessment. Check publication history for the active version.';

  @override
  String get offReused => 'Reused assessment';

  @override
  String get offConflict =>
      'The submitted meaning conflicts with a manual correction.';

  @override
  String get offSynonyms => 'Enterprise synonyms';

  @override
  String get offAdd => 'Synonym to add';

  @override
  String get offRemove => 'Synonym to remove';

  @override
  String get offImpact =>
      'Estimated impact on retained selectors. Reassess affected offerings after saving.';

  @override
  String get offExamined => 'Examined';

  @override
  String get offUnmatched => 'Previously unmatched';

  @override
  String get offResolved => 'Newly resolved';

  @override
  String get offPreview => 'Preview impact';

  @override
  String get offApply => 'Apply reviewed change';

  @override
  String get uxFind => 'Search concepts by name or description';

  @override
  String get uxSearch => 'Search';

  @override
  String get uxMore => 'Showing 20 results. Refine your search.';

  @override
  String get uxEmpty => 'No compatible concepts available for this search.';

  @override
  String get uxReason => 'Enter a reason for the decision above to continue.';

  @override
  String get uxSelect => 'Select a result to propose a correction.';

  @override
  String get uxGuide =>
      'Check the affected field or capability. Correct its meaning or ask the provider owner to resubmit.';

  @override
  String get uxItem => 'Offering';

  @override
  String get uxCurrent => 'Current manual correction';

  @override
  String get uxProposed => 'Proposed meaning';

  @override
  String get uxCapability => 'Capability';

  @override
  String get uxParameter => 'Parameter';

  @override
  String get uxField => 'Field';

  @override
  String get uxTwo => 'Enter at least two characters.';

  @override
  String get grantCount => 'Unique resources';

  @override
  String get grantVerify =>
      'Save could not be verified. Reload the user and compare assignments before retrying.';

  @override
  String get grantHint =>
      'Semantic Reviewer reviews mappings. Registry approval requires registry:approve, included in Semantic Steward. Check all permissions before assigning a role.';

  @override
  String get grantPreview => 'Assigned operations in this draft';

  @override
  String get grantScope =>
      'Access also depends on the active account and signed token scopes.';

  @override
  String get grantEmpty => 'No current providers match this view.';

  @override
  String get grantNone => 'No assigned operations';

  @override
  String get grantDuplicates => 'Repeated entries are counted and saved once.';

  @override
  String get bootChecks => 'MCP startup prerequisites';

  @override
  String get bootReady =>
      'Runtime, discovery and TDB2 are configured. Initialize a new store offline before starting the server.';

  @override
  String get bootMissing =>
      'Before activation, configure the missing services in the installation YAML and stage the candidate again.';

  @override
  String get bootStorage => 'TDB2 persistence';

  @override
  String get bootDiscovery => 'Discovery service';

  @override
  String get bootHost => 'Discovery test blocked for';

  @override
  String get bootToken =>
      'The metadata test blocks loopback addresses even on the allowlist. Sign-in and token acceptance remain unverified.';

  @override
  String get bootFile =>
      'Server filename only, for example public-keys.json. Do not enter a Windows path or URL.';

  @override
  String get bootPath =>
      'Enter a filename such as public-keys.json without a folder or URL.';

  @override
  String get ontTitle => 'Ontologies';

  @override
  String get ontIntro => 'Manage installed editions and their dependencies.';

  @override
  String get ontImport => 'Import ontology';

  @override
  String get ontName => 'Name';

  @override
  String get ontType => 'Type';

  @override
  String get ontVersion => 'Version';

  @override
  String get ontState => 'Status';

  @override
  String get ontAll => 'All';

  @override
  String get ontAvailable => 'Available';

  @override
  String get ontInstalled => 'Installed';

  @override
  String get ontActive => 'Active';

  @override
  String get ontRetired => 'Retired';

  @override
  String get ontAvailableOne => 'Available';

  @override
  String get ontInstalledOne => 'Installed';

  @override
  String get ontActiveOne => 'Active';

  @override
  String get ontRetiredOne => 'Retired';

  @override
  String get ontAllTypes => 'All types';

  @override
  String get ontPackaged => 'Packaged';

  @override
  String get ontCustomer => 'Customer';

  @override
  String get ontSearch => 'Search by name or version';

  @override
  String get ontClear => 'Clear filters';

  @override
  String get ontRefresh => 'Refresh';

  @override
  String get ontEmpty => 'No editions match these filters.';

  @override
  String get ontPrevious => 'Previous page';

  @override
  String get ontNext => 'Next page';

  @override
  String get ontDetails => 'Edition details';

  @override
  String get ontProtected => 'Native is always active.';

  @override
  String get ontBaseline => 'Managed by the installation configuration.';

  @override
  String get ontLicense => 'License';

  @override
  String get ontDependencies => 'Dependencies';

  @override
  String get ontDependents => 'Active dependents';

  @override
  String get ontTechnical => 'Technical details';

  @override
  String get ontNone => 'None';

  @override
  String get ontHistory => 'History';

  @override
  String get ontInstalls => 'Installations';

  @override
  String get ontEvents => 'Lifecycle';

  @override
  String get ontNoHistory => 'No events recorded.';

  @override
  String get ontReason => 'Reason for change';

  @override
  String get ontPlan => 'Review change';

  @override
  String get ontInstall => 'Install';

  @override
  String get ontActivate => 'Activate';

  @override
  String get ontDeactivate => 'Deactivate';

  @override
  String get ontUpgrade => 'Upgrade';

  @override
  String get ontRetire => 'Retire';

  @override
  String get ontApply => 'Confirm change';

  @override
  String get ontCancel => 'Cancel';

  @override
  String get ontClose => 'Close';

  @override
  String get ontReview => 'Review installation';

  @override
  String get ontInactive =>
      'Installation keeps the edition inactive. Activation is a separate step.';

  @override
  String get ontPending => 'Waiting for restart';

  @override
  String get ontRestart =>
      'Changes take effect only after a verified restart. The current composition stays active until then.';

  @override
  String get ontRetireWarning =>
      'Retirement is immediate and irreversible. The original source and history are retained.';

  @override
  String get ontReplaces => 'Replaces and retires';

  @override
  String get ontAdditional => 'Also activate';

  @override
  String get ontConsent =>
      'I approve the listed dependencies and any additional activations.';

  @override
  String get ontCancelPending => 'Cancel pending change';

  @override
  String get ontKeep => 'Keep change';

  @override
  String get ontApplied => 'Applied';

  @override
  String get ontCancelled => 'Cancelled';

  @override
  String get ontRejected => 'Rejected';

  @override
  String get ontSaved =>
      'Decision recorded. Check the inventory for the effective state.';

  @override
  String get ontChoose => 'Choose file';

  @override
  String get ontFileHelp =>
      'Select one UTF-8 N-Triples file (.nt), up to 128 KiB and 2,048 triples. Preview sends it to your Karabakom server for validation.';

  @override
  String get ontFileError => 'Choose a valid UTF-8 .nt file up to 128 KiB.';

  @override
  String get ontAscii => 'Use a short name and license identifier in ASCII.';

  @override
  String get ontLanguage => 'Source language';

  @override
  String get ontTagged => 'Use language tags only';

  @override
  String get ontEnglish => 'Untagged labels are English';

  @override
  String get ontTags =>
      'Explicit tags are preserved. Other languages are excluded from English-3.';

  @override
  String get ontExplicit => 'English';

  @override
  String get ontUntagged => 'Untagged';

  @override
  String get ontOther => 'Other languages';

  @override
  String get ontRights =>
      'I confirm namespace ownership and permission to store this ontology.';

  @override
  String get ontEnglishConsent =>
      'I verified that all untagged labels are English.';

  @override
  String get ontLanguageRequired =>
      'Review the untagged labels. Declare English only if every untagged label is English, then preview again.';

  @override
  String get ontPreview => 'Preview';

  @override
  String get ontSemantics => 'Semantic preview';

  @override
  String get ontConcepts => 'Concepts';

  @override
  String get ontShared => 'Shared labels';

  @override
  String get ontProbe => 'Test matching';

  @override
  String get ontQuery => 'Name to match';

  @override
  String get ontDescription => 'Independent description (optional)';

  @override
  String get ontSchema => 'Schema';

  @override
  String get ontProperty => 'Property';

  @override
  String get ontMatch => 'Evaluate';

  @override
  String get ontStrong => 'Strong evidence';

  @override
  String get ontAmbiguous => 'Ambiguous';

  @override
  String get ontUnmatched => 'No match';

  @override
  String get ontScope =>
      'Private English-3 preview. No publication or changes to discovery.';

  @override
  String get ontEvidence => 'Admitted evidence';

  @override
  String get ontReviewRequired => 'Review required';

  @override
  String get ontNoTerms => 'No eligible concepts in this edition.';

  @override
  String get ontUnavailable =>
      'Unable to complete the request. Refresh the inventory and check history before retrying.';

  @override
  String get ontStale =>
      'The inventory changed. Refresh and review the new state.';

  @override
  String get ontImpact =>
      'Existing registrations or semantic records require an impact review. The change is blocked.';

  @override
  String get ontConflict =>
      'Resolve the conflicting identities or shared labels before activation.';

  @override
  String get ontInUse =>
      'An active edition requires this version. Deactivate the dependent edition first.';

  @override
  String get ontMissing =>
      'A required edition is missing, inactive or retired. Check the exact version IRI.';

  @override
  String get ontInvalid =>
      'Check the file, ontology and version IRIs, labels, name and license.';

  @override
  String get ontDuplicate => 'This edition has already been installed.';

  @override
  String get ontForbidden =>
      'A current local administrator session is required.';

  @override
  String get ontBusy => 'Another validation is running. Try again shortly.';

  @override
  String get ontLimit => 'The request exceeds a server limit.';

  @override
  String get ontBefore => 'Current composition';

  @override
  String get ontAfter => 'Proposed composition';

  @override
  String get ontSource => 'Source';

  @override
  String get ontEdition => 'Edition';

  @override
  String get ontReceipt => 'Receipt';

  @override
  String get ontSelect =>
      'Select an edition to inspect its details and available actions.';

  @override
  String get ontReferences =>
      'Historical reference counts are unavailable. Existing associations keep their original edition.';

  @override
  String get ontCycle =>
      'Dependency cycle. Review the imports before retrying.';

  @override
  String get ontHead => 'Change head';

  @override
  String get ontActor => 'Actor';

  @override
  String get ontLocked => 'This edition is protected or already active.';

  @override
  String get ontExplicitApproval =>
      'The operation needs an explicit selection or confirmation.';

  @override
  String get domainRetail => 'Retail and E-commerce';

  @override
  String get domainHealthcare => 'Healthcare';

  @override
  String get domainEnergy => 'Energy';

  @override
  String get domainIoT => 'Internet of Things';

  @override
  String get domainSmartBuildings => 'Smart Buildings';

  @override
  String get triageAdminEmpty =>
      'The local administrator cannot review private exceptions. Sign in with an authorized reviewer account to check them.';
}
