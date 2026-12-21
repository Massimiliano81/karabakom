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
  String get semanticExplorer => 'Semantic Explorer';

  @override
  String get semanticEditor => 'Semantic Editor';

  @override
  String get semanticQuality => 'Semantic Quality';

  @override
  String get playground => 'Playground';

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
      'Use unique exact URNs and a valid review jurisdiction JSON object.';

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
      'Select one or more roles, then save changes. Roles alone do not grant access to every resource.';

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
      'Operational Registry inspection and management.';

  @override
  String get usersStewardDescription =>
      'Management of the enterprise semantic catalog.';

  @override
  String get usersReviewerDescription =>
      'Independent semantic review and confirmation.';

  @override
  String get usersConsumerDescription =>
      'Discovery and capability inspection within assigned resources.';

  @override
  String get usersAuditorDescription =>
      'Audit read is not implemented; this is a reserved future capability.';

  @override
  String usersAdminStatus(String roles, String permissions) {
    return '$roles · Application permissions: $permissions';
  }

  @override
  String get usersResourceAccess => 'Resource access';

  @override
  String get usersResourceHint =>
      'Exact managed jurisdictions. Role assignment does not grant all resources.';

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
  String get auditTrail => 'Audit Trail';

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
  String get detailCanonicalDefinition => 'Canonical meaning';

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
  String get approvalReason => 'Reason shared with the provider';

  @override
  String get approvalScope =>
      'Your decision covers every capability and property in this exact revision.';

  @override
  String get approvalWarning =>
      'This revision will remain private. Any existing publication will be preserved.';

  @override
  String get approvalRejected =>
      'Rejection recorded. The provider can read your reason.';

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
  String get approvalMapping => 'Meaning changed';

  @override
  String get approvalUnchanged => 'Unchanged';

  @override
  String get approvalMeaning => 'Proposed meaning';

  @override
  String get approvalFrom => 'Submitted from';

  @override
  String get approvalUntil => 'Submitted through';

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
  String get triageTitle => 'Registrations requiring attention';

  @override
  String get triageIntro =>
      'These registrations remain private until qualification succeeds.';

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
  String get triageCategory => 'Diagnostic category';

  @override
  String get triageSeverity => 'Severity';

  @override
  String get triageBlocking => 'Blocking';

  @override
  String get triageDate => 'Registration dates';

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
  String get triageSnapshot =>
      'Historical results only. Coverage checks whether each expected target was assessed. Even an unmatched property counts as assessed. Matching requires one supported meaning per target and an available canonical capability. A missing result gives no evidence of success or failure.';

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
}
