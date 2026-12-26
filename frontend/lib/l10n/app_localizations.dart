import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'app_localizations_en.dart';
import 'app_localizations_it.dart';

// ignore_for_file: type=lint

/// Callers can lookup localized strings with an instance of AppLocalizations
/// returned by `AppLocalizations.of(context)`.
///
/// Applications need to include `AppLocalizations.delegate()` in their app's
/// `localizationDelegates` list, and the locales they support in the app's
/// `supportedLocales` list. For example:
///
/// ```dart
/// import 'l10n/app_localizations.dart';
///
/// return MaterialApp(
///   localizationsDelegates: AppLocalizations.localizationsDelegates,
///   supportedLocales: AppLocalizations.supportedLocales,
///   home: MyApplicationHome(),
/// );
/// ```
///
/// ## Update pubspec.yaml
///
/// Please make sure to update your pubspec.yaml to include the following
/// packages:
///
/// ```yaml
/// dependencies:
///   # Internationalization support.
///   flutter_localizations:
///     sdk: flutter
///   intl: any # Use the pinned version from flutter_localizations
///
///   # Rest of dependencies
/// ```
///
/// ## iOS Applications
///
/// iOS applications define key application metadata, including supported
/// locales, in an Info.plist file that is built into the application bundle.
/// To configure the locales supported by your app, you’ll need to edit this
/// file.
///
/// First, open your project’s ios/Runner.xcworkspace Xcode workspace file.
/// Then, in the Project Navigator, open the Info.plist file under the Runner
/// project’s Runner folder.
///
/// Next, select the Information Property List item, select Add Item from the
/// Editor menu, then select Localizations from the pop-up menu.
///
/// Select and expand the newly-created Localizations item then, for each
/// locale your application supports, add a new item and select the locale
/// you wish to add from the pop-up menu in the Value field. This list should
/// be consistent with the languages listed in the AppLocalizations.supportedLocales
/// property.
abstract class AppLocalizations {
  AppLocalizations(String locale)
    : localeName = intl.Intl.canonicalizedLocale(locale.toString());

  final String localeName;

  static AppLocalizations? of(BuildContext context) {
    return Localizations.of<AppLocalizations>(context, AppLocalizations);
  }

  static const LocalizationsDelegate<AppLocalizations> delegate =
      _AppLocalizationsDelegate();

  /// A list of this localizations delegate along with the default localizations
  /// delegates.
  ///
  /// Returns a list of localizations delegates containing this delegate along with
  /// GlobalMaterialLocalizations.delegate, GlobalCupertinoLocalizations.delegate,
  /// and GlobalWidgetsLocalizations.delegate.
  ///
  /// Additional delegates can be added by appending to this list in
  /// MaterialApp. This list does not have to be used at all if a custom list
  /// of delegates is preferred or required.
  static const List<LocalizationsDelegate<dynamic>> localizationsDelegates =
      <LocalizationsDelegate<dynamic>>[
        delegate,
        GlobalMaterialLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
      ];

  /// A list of this localizations delegate's supported locales.
  static const List<Locale> supportedLocales = <Locale>[
    Locale('en'),
    Locale('it'),
  ];

  /// No description provided for @appTitle.
  ///
  /// In en, this message translates to:
  /// **'Karabakom Studio'**
  String get appTitle;

  /// No description provided for @loginDiscovery.
  ///
  /// In en, this message translates to:
  /// **'Semantic Discovery'**
  String get loginDiscovery;

  /// No description provided for @loginFor.
  ///
  /// In en, this message translates to:
  /// **'for'**
  String get loginFor;

  /// No description provided for @loginAccent.
  ///
  /// In en, this message translates to:
  /// **'agentic AI'**
  String get loginAccent;

  /// No description provided for @loginAdministrator.
  ///
  /// In en, this message translates to:
  /// **'Local Administrator'**
  String get loginAdministrator;

  /// No description provided for @loginRetry.
  ///
  /// In en, this message translates to:
  /// **'Retry'**
  String get loginRetry;

  /// No description provided for @signInHeading.
  ///
  /// In en, this message translates to:
  /// **'Sign in'**
  String get signInHeading;

  /// No description provided for @signInExplanation.
  ///
  /// In en, this message translates to:
  /// **'Choose how to access Karabakom.'**
  String get signInExplanation;

  /// No description provided for @ssoButton.
  ///
  /// In en, this message translates to:
  /// **'Sign in with SSO'**
  String get ssoButton;

  /// No description provided for @localAdministrator.
  ///
  /// In en, this message translates to:
  /// **'Local administrator'**
  String get localAdministrator;

  /// No description provided for @administratorExplanation.
  ///
  /// In en, this message translates to:
  /// **'Enter the local administrator secret for installation configuration and recovery.'**
  String get administratorExplanation;

  /// No description provided for @bootstrapExplanation.
  ///
  /// In en, this message translates to:
  /// **'This installation requires initial Identity Provider configuration. Sign in as the Local Administrator to continue.'**
  String get bootstrapExplanation;

  /// No description provided for @administratorSecret.
  ///
  /// In en, this message translates to:
  /// **'Administrator secret'**
  String get administratorSecret;

  /// No description provided for @showSecret.
  ///
  /// In en, this message translates to:
  /// **'Show secret'**
  String get showSecret;

  /// No description provided for @hideSecret.
  ///
  /// In en, this message translates to:
  /// **'Hide secret'**
  String get hideSecret;

  /// No description provided for @signIn.
  ///
  /// In en, this message translates to:
  /// **'Sign in'**
  String get signIn;

  /// No description provided for @serverHeading.
  ///
  /// In en, this message translates to:
  /// **'Connect to a Karabakom server'**
  String get serverHeading;

  /// No description provided for @serverExplanation.
  ///
  /// In en, this message translates to:
  /// **'Enter the HTTPS address of your Karabakom server.'**
  String get serverExplanation;

  /// No description provided for @serverAddress.
  ///
  /// In en, this message translates to:
  /// **'Server HTTPS address'**
  String get serverAddress;

  /// No description provided for @connect.
  ///
  /// In en, this message translates to:
  /// **'Connect'**
  String get connect;

  /// No description provided for @changeServer.
  ///
  /// In en, this message translates to:
  /// **'Change server'**
  String get changeServer;

  /// No description provided for @signingIn.
  ///
  /// In en, this message translates to:
  /// **'Signing in…'**
  String get signingIn;

  /// No description provided for @checkingServer.
  ///
  /// In en, this message translates to:
  /// **'Checking server…'**
  String get checkingServer;

  /// No description provided for @authenticationCancelled.
  ///
  /// In en, this message translates to:
  /// **'Authentication was cancelled. Try again.'**
  String get authenticationCancelled;

  /// No description provided for @browserReturnMessage.
  ///
  /// In en, this message translates to:
  /// **'Sign-in received. You may return to Karabakom Studio.'**
  String get browserReturnMessage;

  /// No description provided for @invalidSecret.
  ///
  /// In en, this message translates to:
  /// **'The administrator secret is invalid.'**
  String get invalidSecret;

  /// No description provided for @sessionExpired.
  ///
  /// In en, this message translates to:
  /// **'Your session expired. Sign in again.'**
  String get sessionExpired;

  /// No description provided for @providerUnavailable.
  ///
  /// In en, this message translates to:
  /// **'The Identity Provider is unavailable. Try again later.'**
  String get providerUnavailable;

  /// No description provided for @providerNotConfigured.
  ///
  /// In en, this message translates to:
  /// **'SSO is not configured for this installation.'**
  String get providerNotConfigured;

  /// No description provided for @serverUnavailable.
  ///
  /// In en, this message translates to:
  /// **'The server is unavailable or incompatible.'**
  String get serverUnavailable;

  /// No description provided for @tlsFailure.
  ///
  /// In en, this message translates to:
  /// **'The server certificate could not be trusted, or the secure connection failed.'**
  String get tlsFailure;

  /// No description provided for @insufficientAuthorization.
  ///
  /// In en, this message translates to:
  /// **'You do not have sufficient authorization.'**
  String get insufficientAuthorization;

  /// No description provided for @invalidServer.
  ///
  /// In en, this message translates to:
  /// **'Enter a valid HTTPS server address.'**
  String get invalidServer;

  /// No description provided for @logout.
  ///
  /// In en, this message translates to:
  /// **'Sign out'**
  String get logout;

  /// No description provided for @productName.
  ///
  /// In en, this message translates to:
  /// **'Karabakom'**
  String get productName;

  /// No description provided for @authenticatedUser.
  ///
  /// In en, this message translates to:
  /// **'Authenticated user'**
  String get authenticatedUser;

  /// No description provided for @userMenu.
  ///
  /// In en, this message translates to:
  /// **'User menu'**
  String get userMenu;

  /// No description provided for @interfaceLanguage.
  ///
  /// In en, this message translates to:
  /// **'Interface language'**
  String get interfaceLanguage;

  /// No description provided for @englishLanguage.
  ///
  /// In en, this message translates to:
  /// **'English'**
  String get englishLanguage;

  /// No description provided for @detailProviderId.
  ///
  /// In en, this message translates to:
  /// **'Provider ID'**
  String get detailProviderId;

  /// No description provided for @collapseNavigation.
  ///
  /// In en, this message translates to:
  /// **'Collapse navigation'**
  String get collapseNavigation;

  /// No description provided for @expandNavigation.
  ///
  /// In en, this message translates to:
  /// **'Expand navigation'**
  String get expandNavigation;

  /// No description provided for @destinationPending.
  ///
  /// In en, this message translates to:
  /// **'This destination is not available yet.'**
  String get destinationPending;

  /// No description provided for @noAvailableDestinations.
  ///
  /// In en, this message translates to:
  /// **'No available destinations'**
  String get noAvailableDestinations;

  /// No description provided for @registry.
  ///
  /// In en, this message translates to:
  /// **'Registry'**
  String get registry;

  /// No description provided for @tools.
  ///
  /// In en, this message translates to:
  /// **'Tools'**
  String get tools;

  /// No description provided for @exploreOntology.
  ///
  /// In en, this message translates to:
  /// **'Ontologies'**
  String get exploreOntology;

  /// No description provided for @exploreRegistryIntro.
  ///
  /// In en, this message translates to:
  /// **'Search for a provider or leave the field empty to browse all. Select a capability to see its published mappings.'**
  String get exploreRegistryIntro;

  /// No description provided for @exploreClass.
  ///
  /// In en, this message translates to:
  /// **'Class'**
  String get exploreClass;

  /// No description provided for @exploreProvider.
  ///
  /// In en, this message translates to:
  /// **'Provider'**
  String get exploreProvider;

  /// No description provided for @exploreDetails.
  ///
  /// In en, this message translates to:
  /// **'Node details'**
  String get exploreDetails;

  /// No description provided for @exploreTechnical.
  ///
  /// In en, this message translates to:
  /// **'Technical details'**
  String get exploreTechnical;

  /// No description provided for @exploreOffers.
  ///
  /// In en, this message translates to:
  /// **'Offers'**
  String get exploreOffers;

  /// No description provided for @exploreBy.
  ///
  /// In en, this message translates to:
  /// **'Offered by'**
  String get exploreBy;

  /// No description provided for @exploreOnlyClass.
  ///
  /// In en, this message translates to:
  /// **'Only class links are available here.'**
  String get exploreOnlyClass;

  /// No description provided for @exploreZoomIn.
  ///
  /// In en, this message translates to:
  /// **'Zoom in'**
  String get exploreZoomIn;

  /// No description provided for @exploreZoomOut.
  ///
  /// In en, this message translates to:
  /// **'Zoom out'**
  String get exploreZoomOut;

  /// No description provided for @exploreIntro.
  ///
  /// In en, this message translates to:
  /// **'Find a term and see how it connects to others.'**
  String get exploreIntro;

  /// No description provided for @exploreHint.
  ///
  /// In en, this message translates to:
  /// **'Enter a term'**
  String get exploreHint;

  /// No description provided for @exploreSearch.
  ///
  /// In en, this message translates to:
  /// **'Search'**
  String get exploreSearch;

  /// No description provided for @exploreSub.
  ///
  /// In en, this message translates to:
  /// **'More specific'**
  String get exploreSub;

  /// No description provided for @exploreSuper.
  ///
  /// In en, this message translates to:
  /// **'More general'**
  String get exploreSuper;

  /// No description provided for @exploreEq.
  ///
  /// In en, this message translates to:
  /// **'Equivalent'**
  String get exploreEq;

  /// No description provided for @exploreMap.
  ///
  /// In en, this message translates to:
  /// **'Map'**
  String get exploreMap;

  /// No description provided for @exploreList.
  ///
  /// In en, this message translates to:
  /// **'List'**
  String get exploreList;

  /// No description provided for @exploreReset.
  ///
  /// In en, this message translates to:
  /// **'Reset layout'**
  String get exploreReset;

  /// No description provided for @exploreDrag.
  ///
  /// In en, this message translates to:
  /// **'Open a term or drag it to move it. Layout changes only affect this view.'**
  String get exploreDrag;

  /// No description provided for @exploreNone.
  ///
  /// In en, this message translates to:
  /// **'No links of this kind. Try another relationship.'**
  String get exploreNone;

  /// No description provided for @exploreChanged.
  ///
  /// In en, this message translates to:
  /// **'The catalog changed. Search again to see the latest terms.'**
  String get exploreChanged;

  /// No description provided for @explorePartial.
  ///
  /// In en, this message translates to:
  /// **'Some terms have no available details.'**
  String get explorePartial;

  /// No description provided for @exploreLimit.
  ///
  /// In en, this message translates to:
  /// **'Narrow your search to see fewer results.'**
  String get exploreLimit;

  /// No description provided for @exploreWait.
  ///
  /// In en, this message translates to:
  /// **'Too many requests. Wait a moment and try again.'**
  String get exploreWait;

  /// No description provided for @explorePrevious.
  ///
  /// In en, this message translates to:
  /// **'Previous'**
  String get explorePrevious;

  /// No description provided for @exploreMore.
  ///
  /// In en, this message translates to:
  /// **'More'**
  String get exploreMore;

  /// No description provided for @exploreMissing.
  ///
  /// In en, this message translates to:
  /// **'Details unavailable'**
  String get exploreMissing;

  /// No description provided for @exploreEnd.
  ///
  /// In en, this message translates to:
  /// **'You reached the browsing limit.'**
  String get exploreEnd;

  /// No description provided for @semanticExplorer.
  ///
  /// In en, this message translates to:
  /// **'Semantic Explorer'**
  String get semanticExplorer;

  /// No description provided for @editorNew.
  ///
  /// In en, this message translates to:
  /// **'New term'**
  String get editorNew;

  /// No description provided for @editorAll.
  ///
  /// In en, this message translates to:
  /// **'All sources'**
  String get editorAll;

  /// No description provided for @editorEnterprise.
  ///
  /// In en, this message translates to:
  /// **'Enterprise'**
  String get editorEnterprise;

  /// No description provided for @editorStandard.
  ///
  /// In en, this message translates to:
  /// **'Standard'**
  String get editorStandard;

  /// No description provided for @editorSearch.
  ///
  /// In en, this message translates to:
  /// **'Search by name, meaning or synonym'**
  String get editorSearch;

  /// No description provided for @editorTerm.
  ///
  /// In en, this message translates to:
  /// **'Term'**
  String get editorTerm;

  /// No description provided for @editorMeaning.
  ///
  /// In en, this message translates to:
  /// **'Meaning'**
  String get editorMeaning;

  /// No description provided for @editorSource.
  ///
  /// In en, this message translates to:
  /// **'Source'**
  String get editorSource;

  /// No description provided for @editorOpen.
  ///
  /// In en, this message translates to:
  /// **'Open'**
  String get editorOpen;

  /// No description provided for @editorNext.
  ///
  /// In en, this message translates to:
  /// **'Next'**
  String get editorNext;

  /// No description provided for @editorBack.
  ///
  /// In en, this message translates to:
  /// **'Back'**
  String get editorBack;

  /// No description provided for @editorEmpty.
  ///
  /// In en, this message translates to:
  /// **'No terms found. Try a different word.'**
  String get editorEmpty;

  /// No description provided for @editorFailed.
  ///
  /// In en, this message translates to:
  /// **'Cannot load the catalog. Try again.'**
  String get editorFailed;

  /// No description provided for @editorRetry.
  ///
  /// In en, this message translates to:
  /// **'Try again'**
  String get editorRetry;

  /// No description provided for @editorStale.
  ///
  /// In en, this message translates to:
  /// **'The catalog changed. Reload it without losing your draft.'**
  String get editorStale;

  /// No description provided for @editorReload.
  ///
  /// In en, this message translates to:
  /// **'Reload and keep draft'**
  String get editorReload;

  /// No description provided for @editorKeep.
  ///
  /// In en, this message translates to:
  /// **'If the meaning is different, create a new term.'**
  String get editorKeep;

  /// No description provided for @editorDenied.
  ///
  /// In en, this message translates to:
  /// **'You do not have permission for this action.'**
  String get editorDenied;

  /// No description provided for @editorInvalid.
  ///
  /// In en, this message translates to:
  /// **'Check the name, meaning and synonyms. Avoid repeated words.'**
  String get editorInvalid;

  /// No description provided for @editorUncertain.
  ///
  /// In en, this message translates to:
  /// **'Save could not be confirmed. Check the catalog before trying again.'**
  String get editorUncertain;

  /// No description provided for @editorSaved.
  ///
  /// In en, this message translates to:
  /// **'Term saved.'**
  String get editorSaved;

  /// No description provided for @editorEdit.
  ///
  /// In en, this message translates to:
  /// **'Edit term'**
  String get editorEdit;

  /// No description provided for @editorDetails.
  ///
  /// In en, this message translates to:
  /// **'Details'**
  String get editorDetails;

  /// No description provided for @editorPrevious.
  ///
  /// In en, this message translates to:
  /// **'Previous version'**
  String get editorPrevious;

  /// No description provided for @editorClose.
  ///
  /// In en, this message translates to:
  /// **'Close'**
  String get editorClose;

  /// No description provided for @editorEnglish.
  ///
  /// In en, this message translates to:
  /// **'Write in English so the catalog can recognize the term.'**
  String get editorEnglish;

  /// No description provided for @editorCollection.
  ///
  /// In en, this message translates to:
  /// **'Collection'**
  String get editorCollection;

  /// No description provided for @editorName.
  ///
  /// In en, this message translates to:
  /// **'Name'**
  String get editorName;

  /// No description provided for @editorDefinition.
  ///
  /// In en, this message translates to:
  /// **'What does it mean?'**
  String get editorDefinition;

  /// No description provided for @editorAliases.
  ///
  /// In en, this message translates to:
  /// **'Synonyms (optional, comma-separated)'**
  String get editorAliases;

  /// No description provided for @editorCheck.
  ///
  /// In en, this message translates to:
  /// **'Check'**
  String get editorCheck;

  /// No description provided for @editorReview.
  ///
  /// In en, this message translates to:
  /// **'Review and confirm'**
  String get editorReview;

  /// No description provided for @editorBefore.
  ///
  /// In en, this message translates to:
  /// **'Before'**
  String get editorBefore;

  /// No description provided for @editorAfter.
  ///
  /// In en, this message translates to:
  /// **'After'**
  String get editorAfter;

  /// No description provided for @editorWhen.
  ///
  /// In en, this message translates to:
  /// **'When is it used?'**
  String get editorWhen;

  /// No description provided for @editorDifference.
  ///
  /// In en, this message translates to:
  /// **'What makes it different?'**
  String get editorDifference;

  /// No description provided for @editorMinimum.
  ///
  /// In en, this message translates to:
  /// **'At least 12 characters per answer.'**
  String get editorMinimum;

  /// No description provided for @editorSave.
  ///
  /// In en, this message translates to:
  /// **'Save changes'**
  String get editorSave;

  /// No description provided for @editorCreate.
  ///
  /// In en, this message translates to:
  /// **'Create term'**
  String get editorCreate;

  /// No description provided for @editorSimilar.
  ///
  /// In en, this message translates to:
  /// **'Similar terms found. Open one to compare meanings or revise your draft.'**
  String get editorSimilar;

  /// No description provided for @editorBlocked.
  ///
  /// In en, this message translates to:
  /// **'The comparison is incomplete. You cannot save yet.'**
  String get editorBlocked;

  /// No description provided for @editorImpact.
  ///
  /// In en, this message translates to:
  /// **'Registrations to review'**
  String get editorImpact;

  /// No description provided for @editorAmbiguous.
  ///
  /// In en, this message translates to:
  /// **'Ambiguous matches'**
  String get editorAmbiguous;

  /// No description provided for @editorUnchanged.
  ///
  /// In en, this message translates to:
  /// **'Change the meaning or synonyms first.'**
  String get editorUnchanged;

  /// No description provided for @editorReadOnly.
  ///
  /// In en, this message translates to:
  /// **'Read only'**
  String get editorReadOnly;

  /// No description provided for @editorCancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get editorCancel;

  /// No description provided for @semanticEditor.
  ///
  /// In en, this message translates to:
  /// **'Semantic Editor'**
  String get semanticEditor;

  /// No description provided for @qualityIntro.
  ///
  /// In en, this message translates to:
  /// **'Which capabilities are available and which need attention?'**
  String get qualityIntro;

  /// No description provided for @qualityPublished.
  ///
  /// In en, this message translates to:
  /// **'Published'**
  String get qualityPublished;

  /// No description provided for @qualityOperational.
  ///
  /// In en, this message translates to:
  /// **'Operational'**
  String get qualityOperational;

  /// No description provided for @qualityReused.
  ///
  /// In en, this message translates to:
  /// **'Reused'**
  String get qualityReused;

  /// No description provided for @qualityAttention.
  ///
  /// In en, this message translates to:
  /// **'Needs attention'**
  String get qualityAttention;

  /// No description provided for @qualityOne.
  ///
  /// In en, this message translates to:
  /// **'At least one service'**
  String get qualityOne;

  /// No description provided for @qualityNow.
  ///
  /// In en, this message translates to:
  /// **'Available now'**
  String get qualityNow;

  /// No description provided for @qualityMultiple.
  ///
  /// In en, this message translates to:
  /// **'Multiple services'**
  String get qualityMultiple;

  /// No description provided for @qualityUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Missing or offline'**
  String get qualityUnavailable;

  /// No description provided for @qualityAll.
  ///
  /// In en, this message translates to:
  /// **'All capabilities'**
  String get qualityAll;

  /// No description provided for @qualityCaps.
  ///
  /// In en, this message translates to:
  /// **'Capabilities'**
  String get qualityCaps;

  /// No description provided for @qualityGroups.
  ///
  /// In en, this message translates to:
  /// **'Possible duplicates'**
  String get qualityGroups;

  /// No description provided for @qualityCompare.
  ///
  /// In en, this message translates to:
  /// **'Compare'**
  String get qualityCompare;

  /// No description provided for @qualitySearch.
  ///
  /// In en, this message translates to:
  /// **'Search by name or service'**
  String get qualitySearch;

  /// No description provided for @qualityReset.
  ///
  /// In en, this message translates to:
  /// **'Clear filters'**
  String get qualityReset;

  /// No description provided for @qualityExpected.
  ///
  /// In en, this message translates to:
  /// **'Expected capability'**
  String get qualityExpected;

  /// No description provided for @qualityServices.
  ///
  /// In en, this message translates to:
  /// **'Published services'**
  String get qualityServices;

  /// No description provided for @qualityAvailable.
  ///
  /// In en, this message translates to:
  /// **'Available'**
  String get qualityAvailable;

  /// No description provided for @qualityState.
  ///
  /// In en, this message translates to:
  /// **'Status'**
  String get qualityState;

  /// No description provided for @qualityOk.
  ///
  /// In en, this message translates to:
  /// **'Operational'**
  String get qualityOk;

  /// No description provided for @qualityPause.
  ///
  /// In en, this message translates to:
  /// **'Offline'**
  String get qualityPause;

  /// No description provided for @qualityWait.
  ///
  /// In en, this message translates to:
  /// **'Awaiting confirmation'**
  String get qualityWait;

  /// No description provided for @qualityFix.
  ///
  /// In en, this message translates to:
  /// **'Needs correction'**
  String get qualityFix;

  /// No description provided for @qualityMissing.
  ///
  /// In en, this message translates to:
  /// **'Uncovered'**
  String get qualityMissing;

  /// No description provided for @qualityUnknown.
  ///
  /// In en, this message translates to:
  /// **'Availability unknown'**
  String get qualityUnknown;

  /// No description provided for @qualityEmpty.
  ///
  /// In en, this message translates to:
  /// **'No results. Try changing the filters.'**
  String get qualityEmpty;

  /// No description provided for @qualityNoScope.
  ///
  /// In en, this message translates to:
  /// **'No expected capabilities defined. Coverage is unavailable.'**
  String get qualityNoScope;

  /// No description provided for @qualityHint.
  ///
  /// In en, this message translates to:
  /// **'Each expected capability counts once. Filters only change the list.'**
  String get qualityHint;

  /// No description provided for @qualityPrivate.
  ///
  /// In en, this message translates to:
  /// **'Only private proposals you can access are shown. Each remains separate.'**
  String get qualityPrivate;

  /// No description provided for @qualityProposals.
  ///
  /// In en, this message translates to:
  /// **'Proposals'**
  String get qualityProposals;

  /// No description provided for @qualitySimilar.
  ///
  /// In en, this message translates to:
  /// **'Compare each proposal in the Registry. A shared candidate can have different meanings.'**
  String get qualitySimilar;

  /// No description provided for @qualityCheck.
  ///
  /// In en, this message translates to:
  /// **'Check that the service is running and registered.'**
  String get qualityCheck;

  /// No description provided for @qualityConfirm.
  ///
  /// In en, this message translates to:
  /// **'Check pending approvals in the Registry.'**
  String get qualityConfirm;

  /// No description provided for @qualityCorrect.
  ///
  /// In en, this message translates to:
  /// **'Review the issue in the Registry and ask the provider to correct the source data.'**
  String get qualityCorrect;

  /// No description provided for @qualityOwner.
  ///
  /// In en, this message translates to:
  /// **'Check with the owner whether a service offers this capability.'**
  String get qualityOwner;

  /// No description provided for @qualityActive.
  ///
  /// In en, this message translates to:
  /// **'At least one service is available.'**
  String get qualityActive;

  /// No description provided for @qualityOff.
  ///
  /// In en, this message translates to:
  /// **'Offline'**
  String get qualityOff;

  /// No description provided for @qualityOn.
  ///
  /// In en, this message translates to:
  /// **'Available'**
  String get qualityOn;

  /// No description provided for @qualityRefresh.
  ///
  /// In en, this message translates to:
  /// **'Refresh'**
  String get qualityRefresh;

  /// No description provided for @qualityStale.
  ///
  /// In en, this message translates to:
  /// **'The data changed. Refresh to see the current situation.'**
  String get qualityStale;

  /// No description provided for @qualityFailure.
  ///
  /// In en, this message translates to:
  /// **'Could not calculate coverage. Try again.'**
  String get qualityFailure;

  /// No description provided for @qualityScope.
  ///
  /// In en, this message translates to:
  /// **'Collection'**
  String get qualityScope;

  /// No description provided for @qualityEnable.
  ///
  /// In en, this message translates to:
  /// **'Use as reference'**
  String get qualityEnable;

  /// No description provided for @qualityDisable.
  ///
  /// In en, this message translates to:
  /// **'Remove reference'**
  String get qualityDisable;

  /// No description provided for @qualityEnableNote.
  ///
  /// In en, this message translates to:
  /// **'All active capabilities in this collection will be counted, including future additions. Services stay unchanged.'**
  String get qualityEnableNote;

  /// No description provided for @qualityDisableNote.
  ///
  /// In en, this message translates to:
  /// **'This collection will no longer appear in coverage reports. Its capabilities and services will stay unchanged.'**
  String get qualityDisableNote;

  /// No description provided for @qualityUnsure.
  ///
  /// In en, this message translates to:
  /// **'Refresh to check whether the reference was changed.'**
  String get qualityUnsure;

  /// No description provided for @qualityNoData.
  ///
  /// In en, this message translates to:
  /// **'Some information is unavailable. Do not interpret a dash as zero.'**
  String get qualityNoData;

  /// No description provided for @qualityNotSelected.
  ///
  /// In en, this message translates to:
  /// **'This collection is not a reference for coverage.'**
  String get qualityNotSelected;

  /// No description provided for @qualityIssue.
  ///
  /// In en, this message translates to:
  /// **'The association needs review.'**
  String get qualityIssue;

  /// No description provided for @qualityProposed.
  ///
  /// In en, this message translates to:
  /// **'Proposed meaning'**
  String get qualityProposed;

  /// No description provided for @semanticQuality.
  ///
  /// In en, this message translates to:
  /// **'Semantic Quality'**
  String get semanticQuality;

  /// No description provided for @labLead.
  ///
  /// In en, this message translates to:
  /// **'Find services that can provide the result you need.'**
  String get labLead;

  /// No description provided for @labOutput.
  ///
  /// In en, this message translates to:
  /// **'What do you need?'**
  String get labOutput;

  /// No description provided for @labInput.
  ///
  /// In en, this message translates to:
  /// **'What do you already have?'**
  String get labInput;

  /// No description provided for @labChoose.
  ///
  /// In en, this message translates to:
  /// **'Choose a result'**
  String get labChoose;

  /// No description provided for @labNone.
  ///
  /// In en, this message translates to:
  /// **'None'**
  String get labNone;

  /// No description provided for @labSearch.
  ///
  /// In en, this message translates to:
  /// **'Find services'**
  String get labSearch;

  /// No description provided for @labReset.
  ///
  /// In en, this message translates to:
  /// **'Clear'**
  String get labReset;

  /// No description provided for @labNote.
  ///
  /// In en, this message translates to:
  /// **'Select the type of information only. Search does not contact services.'**
  String get labNote;

  /// No description provided for @labNoChoices.
  ///
  /// In en, this message translates to:
  /// **'No output is selectable. Check that providers are online and you have access to published services, then select Refresh.'**
  String get labNoChoices;

  /// No description provided for @labResults.
  ///
  /// In en, this message translates to:
  /// **'Results'**
  String get labResults;

  /// No description provided for @labHint.
  ///
  /// In en, this message translates to:
  /// **'Choose a result and select “Find services”.'**
  String get labHint;

  /// No description provided for @labEmpty.
  ///
  /// In en, this message translates to:
  /// **'No services available for this request. Try a different result.'**
  String get labEmpty;

  /// No description provided for @labPartial.
  ///
  /// In en, this message translates to:
  /// **'Only the first results are shown.'**
  String get labPartial;

  /// No description provided for @labGood.
  ///
  /// In en, this message translates to:
  /// **'Compatible'**
  String get labGood;

  /// No description provided for @labCheck.
  ///
  /// In en, this message translates to:
  /// **'Needs review'**
  String get labCheck;

  /// No description provided for @labBad.
  ///
  /// In en, this message translates to:
  /// **'Incompatible'**
  String get labBad;

  /// No description provided for @labWhy.
  ///
  /// In en, this message translates to:
  /// **'Why?'**
  String get labWhy;

  /// No description provided for @labMatch.
  ///
  /// In en, this message translates to:
  /// **'The service meets the request.'**
  String get labMatch;

  /// No description provided for @labMismatch.
  ///
  /// In en, this message translates to:
  /// **'The service does not meet all requirements.'**
  String get labMismatch;

  /// No description provided for @labUnsure.
  ///
  /// In en, this message translates to:
  /// **'There is not enough information to confirm compatibility.'**
  String get labUnsure;

  /// No description provided for @labNeedsInput.
  ///
  /// In en, this message translates to:
  /// **'An input required by the service is missing.'**
  String get labNeedsInput;

  /// No description provided for @labDiffInput.
  ///
  /// In en, this message translates to:
  /// **'The selected input does not match the requirement.'**
  String get labDiffInput;

  /// No description provided for @labDiffOutput.
  ///
  /// In en, this message translates to:
  /// **'The offered result differs from the requested one.'**
  String get labDiffOutput;

  /// No description provided for @labFailure.
  ///
  /// In en, this message translates to:
  /// **'Search is unavailable. Try again.'**
  String get labFailure;

  /// No description provided for @labBusy.
  ///
  /// In en, this message translates to:
  /// **'Too many requests. Wait before refreshing.'**
  String get labBusy;

  /// No description provided for @labLarge.
  ///
  /// In en, this message translates to:
  /// **'The request exceeds the server’s search limits.'**
  String get labLarge;

  /// No description provided for @labTimeout.
  ///
  /// In en, this message translates to:
  /// **'Search took too long. Try again.'**
  String get labTimeout;

  /// No description provided for @labRequested.
  ///
  /// In en, this message translates to:
  /// **'Requested result'**
  String get labRequested;

  /// No description provided for @labGiven.
  ///
  /// In en, this message translates to:
  /// **'Available input'**
  String get labGiven;

  /// No description provided for @labOther.
  ///
  /// In en, this message translates to:
  /// **'Try changing the available input or requested result.'**
  String get labOther;

  /// No description provided for @labAsk.
  ///
  /// In en, this message translates to:
  /// **'Ask the service owner to check the requirements.'**
  String get labAsk;

  /// No description provided for @discoveryLab.
  ///
  /// In en, this message translates to:
  /// **'Discovery Lab'**
  String get discoveryLab;

  /// No description provided for @sparqlConsole.
  ///
  /// In en, this message translates to:
  /// **'SPARQL Console'**
  String get sparqlConsole;

  /// No description provided for @statsTitle.
  ///
  /// In en, this message translates to:
  /// **'Statistics'**
  String get statsTitle;

  /// No description provided for @statsPeriod.
  ///
  /// In en, this message translates to:
  /// **'Semantic searches'**
  String get statsPeriod;

  /// No description provided for @statsHour.
  ///
  /// In en, this message translates to:
  /// **'Last hour'**
  String get statsHour;

  /// No description provided for @statsDay.
  ///
  /// In en, this message translates to:
  /// **'24 hours'**
  String get statsDay;

  /// No description provided for @statsWeek.
  ///
  /// In en, this message translates to:
  /// **'7 days'**
  String get statsWeek;

  /// No description provided for @statsAll.
  ///
  /// In en, this message translates to:
  /// **'All searches'**
  String get statsAll;

  /// No description provided for @statsReset.
  ///
  /// In en, this message translates to:
  /// **'Show all'**
  String get statsReset;

  /// No description provided for @statsCount.
  ///
  /// In en, this message translates to:
  /// **'Searches'**
  String get statsCount;

  /// No description provided for @statsCompleted.
  ///
  /// In en, this message translates to:
  /// **'Completed requests'**
  String get statsCompleted;

  /// No description provided for @statsMean.
  ///
  /// In en, this message translates to:
  /// **'Average time'**
  String get statsMean;

  /// No description provided for @statsPer.
  ///
  /// In en, this message translates to:
  /// **'Per search'**
  String get statsPer;

  /// No description provided for @statsPercentile.
  ///
  /// In en, this message translates to:
  /// **'95% within'**
  String get statsPercentile;

  /// No description provided for @statsEstimate.
  ///
  /// In en, this message translates to:
  /// **'Estimate for 95 in 100 searches'**
  String get statsEstimate;

  /// No description provided for @statsTimes.
  ///
  /// In en, this message translates to:
  /// **'Response times'**
  String get statsTimes;

  /// No description provided for @statsValues.
  ///
  /// In en, this message translates to:
  /// **'View values'**
  String get statsValues;

  /// No description provided for @statsStart.
  ///
  /// In en, this message translates to:
  /// **'Start'**
  String get statsStart;

  /// No description provided for @statsTop.
  ///
  /// In en, this message translates to:
  /// **'Most frequent searches'**
  String get statsTop;

  /// No description provided for @statsHint.
  ///
  /// In en, this message translates to:
  /// **'Select a search to see its response times.'**
  String get statsHint;

  /// No description provided for @statsOther.
  ///
  /// In en, this message translates to:
  /// **'Other searches'**
  String get statsOther;

  /// No description provided for @statsFoot.
  ///
  /// In en, this message translates to:
  /// **'Times exclude the network and service execution. History resets on restart.'**
  String get statsFoot;

  /// No description provided for @statsEmpty.
  ///
  /// In en, this message translates to:
  /// **'No searches completed during the available period.'**
  String get statsEmpty;

  /// No description provided for @statsMissing.
  ///
  /// In en, this message translates to:
  /// **'History unavailable'**
  String get statsMissing;

  /// No description provided for @statsNoGroup.
  ///
  /// In en, this message translates to:
  /// **'No searches with an identified meaning.'**
  String get statsNoGroup;

  /// No description provided for @statsIncomplete.
  ///
  /// In en, this message translates to:
  /// **'Some measurements are missing. Counts are partial.'**
  String get statsIncomplete;

  /// No description provided for @statsLimited.
  ///
  /// In en, this message translates to:
  /// **'Partial ranking. Entries beyond the limit are included in other searches.'**
  String get statsLimited;

  /// No description provided for @statsFailure.
  ///
  /// In en, this message translates to:
  /// **'Statistics unavailable. Try again.'**
  String get statsFailure;

  /// No description provided for @statsFrom.
  ///
  /// In en, this message translates to:
  /// **'Data available from'**
  String get statsFrom;

  /// No description provided for @statsUntil.
  ///
  /// In en, this message translates to:
  /// **'to'**
  String get statsUntil;

  /// No description provided for @statsBefore.
  ///
  /// In en, this message translates to:
  /// **'Previous interval'**
  String get statsBefore;

  /// No description provided for @statsAfter.
  ///
  /// In en, this message translates to:
  /// **'Next interval'**
  String get statsAfter;

  /// No description provided for @systemHealth.
  ///
  /// In en, this message translates to:
  /// **'System Health'**
  String get systemHealth;

  /// No description provided for @aiAddConfiguration.
  ///
  /// In en, this message translates to:
  /// **'+ New configuration'**
  String get aiAddConfiguration;

  /// No description provided for @aiAWSBedrockConfigurationOnlyNative.
  ///
  /// In en, this message translates to:
  /// **'AWS Bedrock · Configuration only. Native authentication, diagnostics and activation are unavailable.'**
  String get aiAWSBedrockConfigurationOnlyNative;

  /// No description provided for @aiAccessDeniedCheckTheSession.
  ///
  /// In en, this message translates to:
  /// **'Access denied. Check the session and credential intent.'**
  String get aiAccessDeniedCheckTheSession;

  /// No description provided for @aiActivate.
  ///
  /// In en, this message translates to:
  /// **'Activate'**
  String get aiActivate;

  /// No description provided for @aiActive.
  ///
  /// In en, this message translates to:
  /// **'Active'**
  String get aiActive;

  /// No description provided for @aiAdvancedSettings.
  ///
  /// In en, this message translates to:
  /// **'Advanced settings'**
  String get aiAdvancedSettings;

  /// No description provided for @aiAllConfigurations.
  ///
  /// In en, this message translates to:
  /// **'All configurations'**
  String get aiAllConfigurations;

  /// No description provided for @aiAuditHistory.
  ///
  /// In en, this message translates to:
  /// **'Audit history'**
  String get aiAuditHistory;

  /// No description provided for @aiAuthentication.
  ///
  /// In en, this message translates to:
  /// **'Authentication'**
  String get aiAuthentication;

  /// No description provided for @aiAuthenticationFailed.
  ///
  /// In en, this message translates to:
  /// **'Authentication failed'**
  String get aiAuthenticationFailed;

  /// No description provided for @aiAvailableModels.
  ///
  /// In en, this message translates to:
  /// **'Available models'**
  String get aiAvailableModels;

  /// No description provided for @aiBackToConfiguration.
  ///
  /// In en, this message translates to:
  /// **'Back to configuration'**
  String get aiBackToConfiguration;

  /// No description provided for @aiAllowHttp.
  ///
  /// In en, this message translates to:
  /// **'Allow insecure HTTP'**
  String get aiAllowHttp;

  /// No description provided for @aiHttpWarning.
  ///
  /// In en, this message translates to:
  /// **'HTTP (unencrypted). This connection does not verify the provider’s identity. Someone with network access may intercept or change information sent to this provider and its responses.'**
  String get aiHttpWarning;

  /// No description provided for @aiNoneDiagnostics.
  ///
  /// In en, this message translates to:
  /// **'No credentials will be sent. Activation requires a separate semantic grant and successful test inference.'**
  String get aiNoneDiagnostics;

  /// No description provided for @aiBadEndpoint.
  ///
  /// In en, this message translates to:
  /// **'Invalid Base URL. Use a lowercase host without credentials, query, fragment or trailing slash.'**
  String get aiBadEndpoint;

  /// No description provided for @aiPublicHttps.
  ///
  /// In en, this message translates to:
  /// **'HTTPS required for public providers.'**
  String get aiPublicHttps;

  /// No description provided for @aiHttpRequired.
  ///
  /// In en, this message translates to:
  /// **'Private HTTP authorization required. Confirm Allow insecure HTTP.'**
  String get aiHttpRequired;

  /// No description provided for @aiDenied.
  ///
  /// In en, this message translates to:
  /// **'Destination not authorized. Check the host, port and network range with the operator.'**
  String get aiDenied;

  /// No description provided for @aiMissingPolicy.
  ///
  /// In en, this message translates to:
  /// **'Private network policy missing. Ask the operator to configure a grant.'**
  String get aiMissingPolicy;

  /// No description provided for @aiHttpCredentials.
  ///
  /// In en, this message translates to:
  /// **'Credentials prohibited over HTTP. Select None.'**
  String get aiHttpCredentials;

  /// No description provided for @aiBadModel.
  ///
  /// In en, this message translates to:
  /// **'Enter a model identifier of 1–128 characters starting with a letter or digit. Only ASCII letters, digits and _ . : / - are allowed. Avoid repeated dots.'**
  String get aiBadModel;

  /// No description provided for @aiBadName.
  ///
  /// In en, this message translates to:
  /// **'Invalid configuration name. Start with a letter or digit. Use up to 80 ASCII letters, digits, internal spaces, dots, underscores or hyphens.'**
  String get aiBadName;

  /// No description provided for @aiBadAuth.
  ///
  /// In en, this message translates to:
  /// **'Unsupported authentication mode. Check the adapter, deployment and grant.'**
  String get aiBadAuth;

  /// No description provided for @aiBadDescription.
  ///
  /// In en, this message translates to:
  /// **'Use up to 240 characters without control characters.'**
  String get aiBadDescription;

  /// No description provided for @aiCompatible.
  ///
  /// In en, this message translates to:
  /// **'OpenAI Compatible'**
  String get aiCompatible;

  /// No description provided for @aiReviewPolicy.
  ///
  /// In en, this message translates to:
  /// **'Review the installation grant, then confirm and save the destination again.'**
  String get aiReviewPolicy;

  /// No description provided for @aiBaseURL.
  ///
  /// In en, this message translates to:
  /// **'Base URL'**
  String get aiBaseURL;

  /// No description provided for @aiBearerOrAPIKeyOperator.
  ///
  /// In en, this message translates to:
  /// **'Bearer or API key (operator grant)'**
  String get aiBearerOrAPIKeyOperator;

  /// No description provided for @aiCancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get aiCancel;

  /// No description provided for @aiClientIdentityPassword.
  ///
  /// In en, this message translates to:
  /// **'Client identity password'**
  String get aiClientIdentityPassword;

  /// No description provided for @aiConfigurationChanged.
  ///
  /// In en, this message translates to:
  /// **'Configuration changed'**
  String get aiConfigurationChanged;

  /// No description provided for @aiReconfirm.
  ///
  /// In en, this message translates to:
  /// **'Configuration changed. Reload and reconfirm.'**
  String get aiReconfirm;

  /// No description provided for @aiConfigurationName.
  ///
  /// In en, this message translates to:
  /// **'Configuration name'**
  String get aiConfigurationName;

  /// No description provided for @aiConfigureCredentials.
  ///
  /// In en, this message translates to:
  /// **'Configure credentials'**
  String get aiConfigureCredentials;

  /// No description provided for @aiConfirm.
  ///
  /// In en, this message translates to:
  /// **'Confirm'**
  String get aiConfirm;

  /// No description provided for @aiConfirmAction.
  ///
  /// In en, this message translates to:
  /// **'Confirm action'**
  String get aiConfirmAction;

  /// No description provided for @aiConfirmReplacement.
  ///
  /// In en, this message translates to:
  /// **'Confirm replacement'**
  String get aiConfirmReplacement;

  /// No description provided for @aiConflictCheckNameInstallationKeys.
  ///
  /// In en, this message translates to:
  /// **'Conflict. Check name, installation keys and exact network grant.'**
  String get aiConflictCheckNameInstallationKeys;

  /// No description provided for @aiConnection.
  ///
  /// In en, this message translates to:
  /// **'Connection'**
  String get aiConnection;

  /// No description provided for @aiCredentialConfigured.
  ///
  /// In en, this message translates to:
  /// **'Credential configured'**
  String get aiCredentialConfigured;

  /// No description provided for @aiCustom.
  ///
  /// In en, this message translates to:
  /// **'Custom'**
  String get aiCustom;

  /// No description provided for @aiDeactivate.
  ///
  /// In en, this message translates to:
  /// **'Deactivate'**
  String get aiDeactivate;

  /// No description provided for @aiDeactivateToEditOrRotate.
  ///
  /// In en, this message translates to:
  /// **'Deactivate to edit or rotate credentials, or duplicate to prepare a replacement.'**
  String get aiDeactivateToEditOrRotate;

  /// No description provided for @aiDelete.
  ///
  /// In en, this message translates to:
  /// **'Delete'**
  String get aiDelete;

  /// No description provided for @aiDeployment.
  ///
  /// In en, this message translates to:
  /// **'Deployment'**
  String get aiDeployment;

  /// No description provided for @aiDeploymentName.
  ///
  /// In en, this message translates to:
  /// **'Deployment name'**
  String get aiDeploymentName;

  /// No description provided for @aiDescriptionOptional.
  ///
  /// In en, this message translates to:
  /// **'Description (optional)'**
  String get aiDescriptionOptional;

  /// No description provided for @aiDiagnosticCapacityReached.
  ///
  /// In en, this message translates to:
  /// **'Diagnostic capacity reached'**
  String get aiDiagnosticCapacityReached;

  /// No description provided for @aiDiagnostics.
  ///
  /// In en, this message translates to:
  /// **'Diagnostics'**
  String get aiDiagnostics;

  /// No description provided for @aiDiscardChanges.
  ///
  /// In en, this message translates to:
  /// **'Discard changes'**
  String get aiDiscardChanges;

  /// No description provided for @aiDiscardPrompt.
  ///
  /// In en, this message translates to:
  /// **'Discard unsaved changes?'**
  String get aiDiscardPrompt;

  /// No description provided for @aiDuplicate.
  ///
  /// In en, this message translates to:
  /// **'Duplicate'**
  String get aiDuplicate;

  /// No description provided for @aiDuplicateWithoutCredentials.
  ///
  /// In en, this message translates to:
  /// **'Duplicate without credentials'**
  String get aiDuplicateWithoutCredentials;

  /// No description provided for @aiGeneral.
  ///
  /// In en, this message translates to:
  /// **'General'**
  String get aiGeneral;

  /// No description provided for @aiHosted.
  ///
  /// In en, this message translates to:
  /// **'Hosted'**
  String get aiHosted;

  /// No description provided for @aiInactive.
  ///
  /// In en, this message translates to:
  /// **'Inactive'**
  String get aiInactive;

  /// No description provided for @aiInferenceVerified.
  ///
  /// In en, this message translates to:
  /// **'Inference verified'**
  String get aiInferenceVerified;

  /// No description provided for @aiInstallation.
  ///
  /// In en, this message translates to:
  /// **'Installation'**
  String get aiInstallation;

  /// No description provided for @aiInvalidResponse.
  ///
  /// In en, this message translates to:
  /// **'Invalid Studio API response'**
  String get aiInvalidResponse;

  /// No description provided for @aiProviderProtocol.
  ///
  /// In en, this message translates to:
  /// **'Unexpected provider response. Check the HTTP format, content type and selected protocol.'**
  String get aiProviderProtocol;

  /// No description provided for @aiInvalidCatalog.
  ///
  /// In en, this message translates to:
  /// **'Invalid model catalog. Check the JSON data array and model IDs.'**
  String get aiInvalidCatalog;

  /// No description provided for @aiInvalidSettingsCheckTheName.
  ///
  /// In en, this message translates to:
  /// **'Request rejected. Check adapter requirements and reload the current configuration.'**
  String get aiInvalidSettingsCheckTheName;

  /// No description provided for @aiLastDiagnosticThisSessionNot.
  ///
  /// In en, this message translates to:
  /// **'Last diagnostic this session · Not tested'**
  String get aiLastDiagnosticThisSessionNot;

  /// No description provided for @aiModel.
  ///
  /// In en, this message translates to:
  /// **'Model'**
  String get aiModel;

  /// No description provided for @aiModelDiscoveryUnsupportedConnectionChecks.
  ///
  /// In en, this message translates to:
  /// **'Model discovery unsupported. Connection checks TLS only.'**
  String get aiModelDiscoveryUnsupportedConnectionChecks;

  /// No description provided for @aiModelIdentifier.
  ///
  /// In en, this message translates to:
  /// **'Model identifier'**
  String get aiModelIdentifier;

  /// No description provided for @aiNetworkOrProviderUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Network or provider unavailable'**
  String get aiNetworkOrProviderUnavailable;

  /// No description provided for @aiNetworkPolicyBlockedReviewThe.
  ///
  /// In en, this message translates to:
  /// **'Policy changed. Review the grant, save the configuration again and retest.'**
  String get aiNetworkPolicyBlockedReviewThe;

  /// No description provided for @aiNetworkPolicyRejectedTheDestination.
  ///
  /// In en, this message translates to:
  /// **'Policy blocked this test. Check the destination grant and explicit inference authorization.'**
  String get aiNetworkPolicyRejectedTheDestination;

  /// No description provided for @aiNewConfiguration.
  ///
  /// In en, this message translates to:
  /// **'New configuration'**
  String get aiNewConfiguration;

  /// No description provided for @aiNewConfigurationName.
  ///
  /// In en, this message translates to:
  /// **'New configuration name'**
  String get aiNewConfigurationName;

  /// No description provided for @aiNewSecret.
  ///
  /// In en, this message translates to:
  /// **'New secret'**
  String get aiNewSecret;

  /// No description provided for @aiNext.
  ///
  /// In en, this message translates to:
  /// **'Next'**
  String get aiNext;

  /// No description provided for @aiNoCredential.
  ///
  /// In en, this message translates to:
  /// **'No credential'**
  String get aiNoCredential;

  /// No description provided for @aiNoMatchingEventsInThis.
  ///
  /// In en, this message translates to:
  /// **'No matching events in this window.'**
  String get aiNoMatchingEventsInThis;

  /// No description provided for @aiNoSavedConfigurations.
  ///
  /// In en, this message translates to:
  /// **'No saved configurations.'**
  String get aiNoSavedConfigurations;

  /// No description provided for @aiNone.
  ///
  /// In en, this message translates to:
  /// **'None'**
  String get aiNone;

  /// No description provided for @aiNotVerified.
  ///
  /// In en, this message translates to:
  /// **'Not verified'**
  String get aiNotVerified;

  /// No description provided for @aiPrevious.
  ///
  /// In en, this message translates to:
  /// **'Previous destination'**
  String get aiPrevious;

  /// No description provided for @aiProviderRejectedRequest.
  ///
  /// In en, this message translates to:
  /// **'Provider rejected request'**
  String get aiProviderRejectedRequest;

  /// No description provided for @aiProviderType.
  ///
  /// In en, this message translates to:
  /// **'Provider type'**
  String get aiProviderType;

  /// No description provided for @aiRateLimit.
  ///
  /// In en, this message translates to:
  /// **'Rate limit'**
  String get aiRateLimit;

  /// No description provided for @aiReload.
  ///
  /// In en, this message translates to:
  /// **'Reload'**
  String get aiReload;

  /// No description provided for @aiReplaceCredentials.
  ///
  /// In en, this message translates to:
  /// **'Replace credentials'**
  String get aiReplaceCredentials;

  /// No description provided for @aiRevokeCredentials.
  ///
  /// In en, this message translates to:
  /// **'Revoke credentials'**
  String get aiRevokeCredentials;

  /// No description provided for @aiSaveConfiguration.
  ///
  /// In en, this message translates to:
  /// **'Save configuration'**
  String get aiSaveConfiguration;

  /// No description provided for @aiSaveEditsAndRemoveThe.
  ///
  /// In en, this message translates to:
  /// **'Save edits and remove the saved credentials?'**
  String get aiSaveEditsAndRemoveThe;

  /// No description provided for @aiSaveConfigureCredentialsAndPass.
  ///
  /// In en, this message translates to:
  /// **'Save, configure credentials and pass diagnostic inference before activation.'**
  String get aiSaveConfigureCredentialsAndPass;

  /// No description provided for @aiSavedConfiguration.
  ///
  /// In en, this message translates to:
  /// **'Saved configuration'**
  String get aiSavedConfiguration;

  /// No description provided for @aiSavingEditsClearsCredentialsAuthorize.
  ///
  /// In en, this message translates to:
  /// **'Saving edits clears credentials. Authorize the exact destination and model before enrollment.'**
  String get aiSavingEditsClearsCredentialsAuthorize;

  /// No description provided for @aiSecurityAndGovernance.
  ///
  /// In en, this message translates to:
  /// **'Security and governance'**
  String get aiSecurityAndGovernance;

  /// No description provided for @aiSelectedOnly.
  ///
  /// In en, this message translates to:
  /// **'Selected only'**
  String get aiSelectedOnly;

  /// No description provided for @aiSelfHosted.
  ///
  /// In en, this message translates to:
  /// **'Self-hosted'**
  String get aiSelfHosted;

  /// No description provided for @aiServiceUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Service unavailable'**
  String get aiServiceUnavailable;

  /// No description provided for @aiSubmitCredential.
  ///
  /// In en, this message translates to:
  /// **'Submit credential'**
  String get aiSubmitCredential;

  /// No description provided for @aiSubmitOnlyANewCredential.
  ///
  /// In en, this message translates to:
  /// **'Submit only a new credential for this saved destination. Stored values cannot be read.'**
  String get aiSubmitOnlyANewCredential;

  /// No description provided for @aiSuccessful.
  ///
  /// In en, this message translates to:
  /// **'Successful'**
  String get aiSuccessful;

  /// No description provided for @aiSyntheticDiagnosticsOnlySemanticTransmission.
  ///
  /// In en, this message translates to:
  /// **'Diagnostics use synthetic data. Registration assistance requires separate approval in Usage. Ask the operator to authorize the exact endpoint, model, zone and network scope. Check TLS settings for HTTPS. Inference requires explicit permission. Public services may charge for requests. Never place secrets in settings.'**
  String get aiSyntheticDiagnosticsOnlySemanticTransmission;

  /// No description provided for @aiTLSFailure.
  ///
  /// In en, this message translates to:
  /// **'TLS failure'**
  String get aiTLSFailure;

  /// No description provided for @aiTLSReachableOnly.
  ///
  /// In en, this message translates to:
  /// **'TLS reachable only'**
  String get aiTLSReachableOnly;

  /// No description provided for @aiTestConnection.
  ///
  /// In en, this message translates to:
  /// **'Test connection'**
  String get aiTestConnection;

  /// No description provided for @aiTestInference.
  ///
  /// In en, this message translates to:
  /// **'Test inference'**
  String get aiTestInference;

  /// No description provided for @aiTimeout.
  ///
  /// In en, this message translates to:
  /// **'Timed out. Check provider availability and latency before retrying.'**
  String get aiTimeout;

  /// No description provided for @aiUnexpectedResponse.
  ///
  /// In en, this message translates to:
  /// **'Unexpected response'**
  String get aiUnexpectedResponse;

  /// No description provided for @aiUnsupportedOperation.
  ///
  /// In en, this message translates to:
  /// **'Unsupported operation'**
  String get aiUnsupportedOperation;

  /// No description provided for @aiProviders.
  ///
  /// In en, this message translates to:
  /// **'AI Providers'**
  String get aiProviders;

  /// No description provided for @administration.
  ///
  /// In en, this message translates to:
  /// **'Administration'**
  String get administration;

  /// No description provided for @identityProvider.
  ///
  /// In en, this message translates to:
  /// **'Identity Provider'**
  String get identityProvider;

  /// No description provided for @idpDescription.
  ///
  /// In en, this message translates to:
  /// **'Configure the external OIDC identity provider used for user authentication (SSO).'**
  String get idpDescription;

  /// No description provided for @idpConfigTitle.
  ///
  /// In en, this message translates to:
  /// **'OIDC Configuration'**
  String get idpConfigTitle;

  /// No description provided for @idpTestTitle.
  ///
  /// In en, this message translates to:
  /// **'Configuration Test'**
  String get idpTestTitle;

  /// No description provided for @idpGuidanceTitle.
  ///
  /// In en, this message translates to:
  /// **'Activation and operation'**
  String get idpGuidanceTitle;

  /// No description provided for @idpTestAction.
  ///
  /// In en, this message translates to:
  /// **'Test Configuration'**
  String get idpTestAction;

  /// No description provided for @idpSaveAction.
  ///
  /// In en, this message translates to:
  /// **'Save Configuration'**
  String get idpSaveAction;

  /// No description provided for @idpRefresh.
  ///
  /// In en, this message translates to:
  /// **'Refresh configuration'**
  String get idpRefresh;

  /// No description provided for @idpProviderName.
  ///
  /// In en, this message translates to:
  /// **'Provider name'**
  String get idpProviderName;

  /// No description provided for @idpIssuerUrl.
  ///
  /// In en, this message translates to:
  /// **'Issuer URL'**
  String get idpIssuerUrl;

  /// No description provided for @idpAudience.
  ///
  /// In en, this message translates to:
  /// **'Audience'**
  String get idpAudience;

  /// No description provided for @idpWebClient.
  ///
  /// In en, this message translates to:
  /// **'Web Client ID'**
  String get idpWebClient;

  /// No description provided for @idpDesktopClient.
  ///
  /// In en, this message translates to:
  /// **'Desktop Client ID'**
  String get idpDesktopClient;

  /// No description provided for @idpScopes.
  ///
  /// In en, this message translates to:
  /// **'Required scopes'**
  String get idpScopes;

  /// No description provided for @idpKeysFile.
  ///
  /// In en, this message translates to:
  /// **'Public verification keys (local filename)'**
  String get idpKeysFile;

  /// No description provided for @idpImportKeys.
  ///
  /// In en, this message translates to:
  /// **'Import public JWKS JSON'**
  String get idpImportKeys;

  /// No description provided for @idpImportTitle.
  ///
  /// In en, this message translates to:
  /// **'Import public verification keys'**
  String get idpImportTitle;

  /// No description provided for @idpImportInput.
  ///
  /// In en, this message translates to:
  /// **'Public-only JWKS JSON'**
  String get idpImportInput;

  /// No description provided for @idpImportPrivate.
  ///
  /// In en, this message translates to:
  /// **'Private keys are rejected by the server.'**
  String get idpImportPrivate;

  /// No description provided for @idpImportAction.
  ///
  /// In en, this message translates to:
  /// **'Import'**
  String get idpImportAction;

  /// No description provided for @idpCancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get idpCancel;

  /// No description provided for @idpRetry.
  ///
  /// In en, this message translates to:
  /// **'Retry'**
  String get idpRetry;

  /// No description provided for @idpTesting.
  ///
  /// In en, this message translates to:
  /// **'Testing…'**
  String get idpTesting;

  /// No description provided for @idpSaving.
  ///
  /// In en, this message translates to:
  /// **'Saving…'**
  String get idpSaving;

  /// No description provided for @idpImporting.
  ///
  /// In en, this message translates to:
  /// **'Importing…'**
  String get idpImporting;

  /// No description provided for @idpNoTest.
  ///
  /// In en, this message translates to:
  /// **'No test result for the current candidate.'**
  String get idpNoTest;

  /// No description provided for @idpUnsaved.
  ///
  /// In en, this message translates to:
  /// **'Unsaved form changes'**
  String get idpUnsaved;

  /// No description provided for @idpExistingRotation.
  ///
  /// In en, this message translates to:
  /// **'Existing installation key rotation follows the controlled operator procedure.'**
  String get idpExistingRotation;

  /// No description provided for @idpIdentityMigration.
  ///
  /// In en, this message translates to:
  /// **'Issuer and audience replacement requires a separate migration and governance requalification.'**
  String get idpIdentityMigration;

  /// No description provided for @idpScopesHint.
  ///
  /// In en, this message translates to:
  /// **'Space-separated scopes'**
  String get idpScopesHint;

  /// No description provided for @idpIssuerError.
  ///
  /// In en, this message translates to:
  /// **'Enter an HTTPS issuer URL.'**
  String get idpIssuerError;

  /// No description provided for @idpAudienceError.
  ///
  /// In en, this message translates to:
  /// **'Audience is required.'**
  String get idpAudienceError;

  /// No description provided for @idpScopesError.
  ///
  /// In en, this message translates to:
  /// **'Enter at least one scope.'**
  String get idpScopesError;

  /// No description provided for @idpFieldError.
  ///
  /// In en, this message translates to:
  /// **'Invalid field value.'**
  String get idpFieldError;

  /// No description provided for @idpConfigured.
  ///
  /// In en, this message translates to:
  /// **'Active runtime configuration is present. Reachability has not been tested here.'**
  String get idpConfigured;

  /// No description provided for @idpNotConfigured.
  ///
  /// In en, this message translates to:
  /// **'No active Identity Provider configuration. Complete the bootstrap form.'**
  String get idpNotConfigured;

  /// No description provided for @idpPending.
  ///
  /// In en, this message translates to:
  /// **'Pending activation. The running authentication policy remains unchanged.'**
  String get idpPending;

  /// No description provided for @idpRestart.
  ///
  /// In en, this message translates to:
  /// **'Persisted configuration differs from the running policy. Restart required.'**
  String get idpRestart;

  /// No description provided for @idpReadOnly.
  ///
  /// In en, this message translates to:
  /// **'Read-only installation. Configuration changes are unavailable.'**
  String get idpReadOnly;

  /// No description provided for @idpInvalid.
  ///
  /// In en, this message translates to:
  /// **'Configuration is invalid or conflicted. Resolve it with the operator procedure.'**
  String get idpInvalid;

  /// No description provided for @idpPendingGuidance.
  ///
  /// In en, this message translates to:
  /// **'A saved candidate is pending activation. The running authentication policy remains unchanged. Test results do not prove sign-in, PKCE, or token acceptance.'**
  String get idpPendingGuidance;

  /// No description provided for @idpSavingGuidance.
  ///
  /// In en, this message translates to:
  /// **'Saving stages a candidate for offline activation. Test results do not prove sign-in, PKCE, or token acceptance.'**
  String get idpSavingGuidance;

  /// No description provided for @idpOperatorSteps.
  ///
  /// In en, this message translates to:
  /// **'1. Stop Karabakom Server.\n2. Back up the entire installation.\n3. Run offline IdentityProviderActivation against the installation directory.\n4. Run StoreInitialization only when required for a new installation.\n5. Start Karabakom Server.'**
  String get idpOperatorSteps;

  /// No description provided for @idpActivationEntry.
  ///
  /// In en, this message translates to:
  /// **'Activation entry point (use the Server runtime classpath):'**
  String get idpActivationEntry;

  /// No description provided for @idpCleanup.
  ///
  /// In en, this message translates to:
  /// **'Cleanup required: verify the stale pending file equals active YAML, then remove only that file while stopped.'**
  String get idpCleanup;

  /// No description provided for @idpAllowlist.
  ///
  /// In en, this message translates to:
  /// **'An operator must add the exact issuer host and port to administration.oidc-test-hosts in installation YAML, then activate it offline.'**
  String get idpAllowlist;

  /// No description provided for @idpLoadError.
  ///
  /// In en, this message translates to:
  /// **'Unable to load configuration.'**
  String get idpLoadError;

  /// No description provided for @idpSessionError.
  ///
  /// In en, this message translates to:
  /// **'Administrative session is no longer available.'**
  String get idpSessionError;

  /// No description provided for @idpNetworkError.
  ///
  /// In en, this message translates to:
  /// **'The server is unavailable. Check the connection and try again.'**
  String get idpNetworkError;

  /// No description provided for @idpConflictError.
  ///
  /// In en, this message translates to:
  /// **'Configuration conflict. Refresh and review the current server state.'**
  String get idpConflictError;

  /// No description provided for @idpReadOnlyError.
  ///
  /// In en, this message translates to:
  /// **'This installation is read-only or this operation is unavailable.'**
  String get idpReadOnlyError;

  /// No description provided for @idpInvalidResponse.
  ///
  /// In en, this message translates to:
  /// **'The server returned an invalid response.'**
  String get idpInvalidResponse;

  /// No description provided for @idpRequestFailed.
  ///
  /// In en, this message translates to:
  /// **'Server request failed'**
  String get idpRequestFailed;

  /// No description provided for @idpSourceLabel.
  ///
  /// In en, this message translates to:
  /// **'Form source'**
  String get idpSourceLabel;

  /// No description provided for @idpSourcePending.
  ///
  /// In en, this message translates to:
  /// **'pending candidate'**
  String get idpSourcePending;

  /// No description provided for @idpSourcePersisted.
  ///
  /// In en, this message translates to:
  /// **'persisted YAML'**
  String get idpSourcePersisted;

  /// No description provided for @idpSourceRuntime.
  ///
  /// In en, this message translates to:
  /// **'runtime'**
  String get idpSourceRuntime;

  /// No description provided for @idpSourceEmpty.
  ///
  /// In en, this message translates to:
  /// **'empty form'**
  String get idpSourceEmpty;

  /// No description provided for @idpRuntimeLabel.
  ///
  /// In en, this message translates to:
  /// **'Runtime'**
  String get idpRuntimeLabel;

  /// No description provided for @idpPersistedLabel.
  ///
  /// In en, this message translates to:
  /// **'Persisted YAML'**
  String get idpPersistedLabel;

  /// No description provided for @idpConfiguredWord.
  ///
  /// In en, this message translates to:
  /// **'configured'**
  String get idpConfiguredWord;

  /// No description provided for @idpNotConfiguredWord.
  ///
  /// In en, this message translates to:
  /// **'not configured'**
  String get idpNotConfiguredWord;

  /// No description provided for @idpPendingConflict.
  ///
  /// In en, this message translates to:
  /// **'A pending configuration conflicts with authoritative YAML. Resolve it offline.'**
  String get idpPendingConflict;

  /// No description provided for @idpInstallationReadOnly.
  ///
  /// In en, this message translates to:
  /// **'Installation is read-only.'**
  String get idpInstallationReadOnly;

  /// No description provided for @idpCleanupShort.
  ///
  /// In en, this message translates to:
  /// **'Stale pending file cleanup is required.'**
  String get idpCleanupShort;

  /// No description provided for @idpStagedKeyIds.
  ///
  /// In en, this message translates to:
  /// **'Staged key IDs'**
  String get idpStagedKeyIds;

  /// No description provided for @idpLocalKeys.
  ///
  /// In en, this message translates to:
  /// **'Local keys'**
  String get idpLocalKeys;

  /// No description provided for @idpKeyIds.
  ///
  /// In en, this message translates to:
  /// **'Key IDs'**
  String get idpKeyIds;

  /// No description provided for @idpConfigurationCheck.
  ///
  /// In en, this message translates to:
  /// **'Configuration'**
  String get idpConfigurationCheck;

  /// No description provided for @idpVerificationKeysCheck.
  ///
  /// In en, this message translates to:
  /// **'Verification keys'**
  String get idpVerificationKeysCheck;

  /// No description provided for @idpDiscoveryCheck.
  ///
  /// In en, this message translates to:
  /// **'OIDC discovery'**
  String get idpDiscoveryCheck;

  /// No description provided for @idpTokenProfileCheck.
  ///
  /// In en, this message translates to:
  /// **'Token profile'**
  String get idpTokenProfileCheck;

  /// No description provided for @idpClientRegistrationCheck.
  ///
  /// In en, this message translates to:
  /// **'Client registration'**
  String get idpClientRegistrationCheck;

  /// No description provided for @idpDisposition.
  ///
  /// In en, this message translates to:
  /// **'Disposition'**
  String get idpDisposition;

  /// No description provided for @idpPassed.
  ///
  /// In en, this message translates to:
  /// **'passed'**
  String get idpPassed;

  /// No description provided for @idpFailed.
  ///
  /// In en, this message translates to:
  /// **'failed'**
  String get idpFailed;

  /// No description provided for @idpNotVerified.
  ///
  /// In en, this message translates to:
  /// **'not verified'**
  String get idpNotVerified;

  /// No description provided for @idpDiscardTitle.
  ///
  /// In en, this message translates to:
  /// **'Discard unsaved changes?'**
  String get idpDiscardTitle;

  /// No description provided for @idpDiscardPrompt.
  ///
  /// In en, this message translates to:
  /// **'Refreshing will replace the current form with the latest server configuration.'**
  String get idpDiscardPrompt;

  /// No description provided for @idpDiscardAction.
  ///
  /// In en, this message translates to:
  /// **'Discard and refresh'**
  String get idpDiscardAction;

  /// No description provided for @usersAndRoles.
  ///
  /// In en, this message translates to:
  /// **'Users & Roles'**
  String get usersAndRoles;

  /// No description provided for @usersSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Manage user access and application permissions.'**
  String get usersSubtitle;

  /// No description provided for @usersUserTab.
  ///
  /// In en, this message translates to:
  /// **'Users'**
  String get usersUserTab;

  /// No description provided for @usersRolesTab.
  ///
  /// In en, this message translates to:
  /// **'Roles'**
  String get usersRolesTab;

  /// No description provided for @usersSearch.
  ///
  /// In en, this message translates to:
  /// **'Search users by name, email or subject'**
  String get usersSearch;

  /// No description provided for @usersAllStates.
  ///
  /// In en, this message translates to:
  /// **'All states'**
  String get usersAllStates;

  /// No description provided for @usersRefresh.
  ///
  /// In en, this message translates to:
  /// **'Refresh users'**
  String get usersRefresh;

  /// No description provided for @usersTotal.
  ///
  /// In en, this message translates to:
  /// **'{count} matching users'**
  String usersTotal(String count);

  /// No description provided for @usersUnavailable.
  ///
  /// In en, this message translates to:
  /// **'—'**
  String get usersUnavailable;

  /// No description provided for @usersUnavailableService.
  ///
  /// In en, this message translates to:
  /// **'The user service is unavailable. Try again later.'**
  String get usersUnavailableService;

  /// No description provided for @usersRequestFailed.
  ///
  /// In en, this message translates to:
  /// **'Unable to load or update user information. Try again.'**
  String get usersRequestFailed;

  /// No description provided for @usersInvalidAssignment.
  ///
  /// In en, this message translates to:
  /// **'Invalid assignment. Check exact resource identifiers and incompatible legacy consumer grants.'**
  String get usersInvalidAssignment;

  /// No description provided for @usersInvalidResources.
  ///
  /// In en, this message translates to:
  /// **'Use exact resource URNs and valid review jurisdiction JSON.'**
  String get usersInvalidResources;

  /// No description provided for @usersDenied.
  ///
  /// In en, this message translates to:
  /// **'Administrator access was denied.'**
  String get usersDenied;

  /// No description provided for @usersMissing.
  ///
  /// In en, this message translates to:
  /// **'This account no longer exists.'**
  String get usersMissing;

  /// No description provided for @usersConflict.
  ///
  /// In en, this message translates to:
  /// **'This account changed. Load and review current details before saving again. Your draft remains visible until then.'**
  String get usersConflict;

  /// No description provided for @usersLoadCurrent.
  ///
  /// In en, this message translates to:
  /// **'Load current account'**
  String get usersLoadCurrent;

  /// No description provided for @usersDiscardTitle.
  ///
  /// In en, this message translates to:
  /// **'Discard unsaved changes?'**
  String get usersDiscardTitle;

  /// No description provided for @usersDiscardPrompt.
  ///
  /// In en, this message translates to:
  /// **'This action will discard the current role and resource edits.'**
  String get usersDiscardPrompt;

  /// No description provided for @usersDiscard.
  ///
  /// In en, this message translates to:
  /// **'Discard changes'**
  String get usersDiscard;

  /// No description provided for @usersSaved.
  ///
  /// In en, this message translates to:
  /// **'Changes saved.'**
  String get usersSaved;

  /// No description provided for @usersEmpty.
  ///
  /// In en, this message translates to:
  /// **'No users have been registered.'**
  String get usersEmpty;

  /// No description provided for @usersNoResults.
  ///
  /// In en, this message translates to:
  /// **'No users match these filters.'**
  String get usersNoResults;

  /// No description provided for @usersUser.
  ///
  /// In en, this message translates to:
  /// **'User'**
  String get usersUser;

  /// No description provided for @usersEmail.
  ///
  /// In en, this message translates to:
  /// **'Email'**
  String get usersEmail;

  /// No description provided for @usersRoles.
  ///
  /// In en, this message translates to:
  /// **'Roles'**
  String get usersRoles;

  /// No description provided for @usersRoleDescription.
  ///
  /// In en, this message translates to:
  /// **'Description'**
  String get usersRoleDescription;

  /// No description provided for @usersCloseDetails.
  ///
  /// In en, this message translates to:
  /// **'Close details'**
  String get usersCloseDetails;

  /// No description provided for @usersStatus.
  ///
  /// In en, this message translates to:
  /// **'Status'**
  String get usersStatus;

  /// No description provided for @usersLastLogin.
  ///
  /// In en, this message translates to:
  /// **'Last login'**
  String get usersLastLogin;

  /// No description provided for @usersActions.
  ///
  /// In en, this message translates to:
  /// **'Actions'**
  String get usersActions;

  /// No description provided for @usersOpenDetails.
  ///
  /// In en, this message translates to:
  /// **'Open user details'**
  String get usersOpenDetails;

  /// No description provided for @usersPrevious.
  ///
  /// In en, this message translates to:
  /// **'Previous page'**
  String get usersPrevious;

  /// No description provided for @usersNext.
  ///
  /// In en, this message translates to:
  /// **'Next page'**
  String get usersNext;

  /// No description provided for @usersSelect.
  ///
  /// In en, this message translates to:
  /// **'Select a user to view details.'**
  String get usersSelect;

  /// No description provided for @usersActive.
  ///
  /// In en, this message translates to:
  /// **'Active'**
  String get usersActive;

  /// No description provided for @usersPending.
  ///
  /// In en, this message translates to:
  /// **'Pending'**
  String get usersPending;

  /// No description provided for @usersDisabled.
  ///
  /// In en, this message translates to:
  /// **'Disabled'**
  String get usersDisabled;

  /// No description provided for @usersProtected.
  ///
  /// In en, this message translates to:
  /// **'Protected administrator'**
  String get usersProtected;

  /// No description provided for @usersInstallationOwned.
  ///
  /// In en, this message translates to:
  /// **'Installation-owned identity'**
  String get usersInstallationOwned;

  /// No description provided for @usersAllExplanation.
  ///
  /// In en, this message translates to:
  /// **'ALL provides complete supported application and administrative authority, subject to mandatory governance requirements. This protected account is read only.'**
  String get usersAllExplanation;

  /// No description provided for @usersAssignRoles.
  ///
  /// In en, this message translates to:
  /// **'Assigned roles'**
  String get usersAssignRoles;

  /// No description provided for @usersRolesHint.
  ///
  /// In en, this message translates to:
  /// **'Registry permissions apply to the entire Registry, including future providers and capabilities.'**
  String get usersRolesHint;

  /// No description provided for @usersRoleAll.
  ///
  /// In en, this message translates to:
  /// **'ALL'**
  String get usersRoleAll;

  /// No description provided for @usersRoleRegistryOperator.
  ///
  /// In en, this message translates to:
  /// **'Registry Operator'**
  String get usersRoleRegistryOperator;

  /// No description provided for @usersRoleSemanticSteward.
  ///
  /// In en, this message translates to:
  /// **'Semantic Steward'**
  String get usersRoleSemanticSteward;

  /// No description provided for @usersRoleSemanticReviewer.
  ///
  /// In en, this message translates to:
  /// **'Semantic Reviewer'**
  String get usersRoleSemanticReviewer;

  /// No description provided for @usersRoleSemanticConsumer.
  ///
  /// In en, this message translates to:
  /// **'Semantic Consumer'**
  String get usersRoleSemanticConsumer;

  /// No description provided for @usersRoleAuditor.
  ///
  /// In en, this message translates to:
  /// **'Auditor'**
  String get usersRoleAuditor;

  /// No description provided for @usersRegistryOperatorDescription.
  ///
  /// In en, this message translates to:
  /// **'Registry inspection and management without approval.'**
  String get usersRegistryOperatorDescription;

  /// No description provided for @usersStewardDescription.
  ///
  /// In en, this message translates to:
  /// **'Enterprise catalog management and Registry approval.'**
  String get usersStewardDescription;

  /// No description provided for @usersReviewerDescription.
  ///
  /// In en, this message translates to:
  /// **'Independent mapping review. Registry approval is separate.'**
  String get usersReviewerDescription;

  /// No description provided for @usersConsumerDescription.
  ///
  /// In en, this message translates to:
  /// **'Discovery and capability inspection within assigned resources.'**
  String get usersConsumerDescription;

  /// No description provided for @usersAuditorDescription.
  ///
  /// In en, this message translates to:
  /// **'Read ontology concepts and installation-wide search statistics.'**
  String get usersAuditorDescription;

  /// No description provided for @usersRoleScope.
  ///
  /// In en, this message translates to:
  /// **'Search and review also depend on assigned resources and revisions.'**
  String get usersRoleScope;

  /// No description provided for @usersAdminRole.
  ///
  /// In en, this message translates to:
  /// **'Administrator role'**
  String get usersAdminRole;

  /// No description provided for @usersPermissionLabel.
  ///
  /// In en, this message translates to:
  /// **'Permissions'**
  String get usersPermissionLabel;

  /// No description provided for @usersPermissionMissing.
  ///
  /// In en, this message translates to:
  /// **'Permissions unavailable'**
  String get usersPermissionMissing;

  /// No description provided for @idpLeavePrompt.
  ///
  /// In en, this message translates to:
  /// **'Leaving will discard changes to the identity provider.'**
  String get idpLeavePrompt;

  /// No description provided for @usersResourceAccess.
  ///
  /// In en, this message translates to:
  /// **'Discovery and mapping review'**
  String get usersResourceAccess;

  /// No description provided for @usersResourceHint.
  ///
  /// In en, this message translates to:
  /// **'These operations require separate resource or revision assignments.'**
  String get usersResourceHint;

  /// No description provided for @usersRegistryResources.
  ///
  /// In en, this message translates to:
  /// **'Registry resources'**
  String get usersRegistryResources;

  /// No description provided for @usersDiscoveryResources.
  ///
  /// In en, this message translates to:
  /// **'Discovery resources'**
  String get usersDiscoveryResources;

  /// No description provided for @usersReviewRevisions.
  ///
  /// In en, this message translates to:
  /// **'Review revisions'**
  String get usersReviewRevisions;

  /// No description provided for @usersMappingRevisions.
  ///
  /// In en, this message translates to:
  /// **'Mapping review revisions'**
  String get usersMappingRevisions;

  /// No description provided for @usersRevisionHint.
  ///
  /// In en, this message translates to:
  /// **'JSON map of exact revision URNs to reviewer jurisdiction objects'**
  String get usersRevisionHint;

  /// No description provided for @usersUrnHint.
  ///
  /// In en, this message translates to:
  /// **'One exact resource URN per line'**
  String get usersUrnHint;

  /// No description provided for @usersLegacy.
  ///
  /// In en, this message translates to:
  /// **'Legacy permissions'**
  String get usersLegacy;

  /// No description provided for @usersLegacyHint.
  ///
  /// In en, this message translates to:
  /// **'Migrated direct grants and their original jurisdictions; these cannot be added.'**
  String get usersLegacyHint;

  /// No description provided for @usersRevoke.
  ///
  /// In en, this message translates to:
  /// **'Revoke permission'**
  String get usersRevoke;

  /// No description provided for @usersRevokePrompt.
  ///
  /// In en, this message translates to:
  /// **'Revoke this migrated direct permission? This cannot be undone here.'**
  String get usersRevokePrompt;

  /// No description provided for @usersSave.
  ///
  /// In en, this message translates to:
  /// **'Save changes'**
  String get usersSave;

  /// No description provided for @usersEnable.
  ///
  /// In en, this message translates to:
  /// **'Enable account'**
  String get usersEnable;

  /// No description provided for @usersDisable.
  ///
  /// In en, this message translates to:
  /// **'Disable account'**
  String get usersDisable;

  /// No description provided for @usersEnablePrompt.
  ///
  /// In en, this message translates to:
  /// **'Enable this account with its existing assignments?'**
  String get usersEnablePrompt;

  /// No description provided for @usersDisablePrompt.
  ///
  /// In en, this message translates to:
  /// **'Disable this account? Protected application access will stop immediately.'**
  String get usersDisablePrompt;

  /// No description provided for @usersConfirm.
  ///
  /// In en, this message translates to:
  /// **'Confirm'**
  String get usersConfirm;

  /// No description provided for @usersTechnicalDetails.
  ///
  /// In en, this message translates to:
  /// **'Identity and change details'**
  String get usersTechnicalDetails;

  /// No description provided for @usersIssuer.
  ///
  /// In en, this message translates to:
  /// **'Verified issuer'**
  String get usersIssuer;

  /// No description provided for @usersSubject.
  ///
  /// In en, this message translates to:
  /// **'Subject'**
  String get usersSubject;

  /// No description provided for @usersRegistered.
  ///
  /// In en, this message translates to:
  /// **'Registered'**
  String get usersRegistered;

  /// No description provided for @usersChangedAt.
  ///
  /// In en, this message translates to:
  /// **'Last changed'**
  String get usersChangedAt;

  /// No description provided for @usersChangedBy.
  ///
  /// In en, this message translates to:
  /// **'Changed by'**
  String get usersChangedBy;

  /// No description provided for @usersPermissions.
  ///
  /// In en, this message translates to:
  /// **'Supported operations'**
  String get usersPermissions;

  /// No description provided for @usersAssignable.
  ///
  /// In en, this message translates to:
  /// **'Assignable'**
  String get usersAssignable;

  /// No description provided for @usersReserved.
  ///
  /// In en, this message translates to:
  /// **'Reserved'**
  String get usersReserved;

  /// No description provided for @usersPendingMessage.
  ///
  /// In en, this message translates to:
  /// **'Your account has been registered. Please contact your administrator to obtain access permissions.'**
  String get usersPendingMessage;

  /// No description provided for @usersDisabledMessage.
  ///
  /// In en, this message translates to:
  /// **'Your account is disabled. Contact your administrator.'**
  String get usersDisabledMessage;

  /// No description provided for @usersRestrictedMessage.
  ///
  /// In en, this message translates to:
  /// **'Your active account has no currently usable application permissions.'**
  String get usersRestrictedMessage;

  /// No description provided for @usersCheckAccess.
  ///
  /// In en, this message translates to:
  /// **'Check access'**
  String get usersCheckAccess;

  /// No description provided for @policies.
  ///
  /// In en, this message translates to:
  /// **'Policies'**
  String get policies;

  /// No description provided for @versionLabel.
  ///
  /// In en, this message translates to:
  /// **'Version {version}'**
  String versionLabel(String version);

  /// No description provided for @providers.
  ///
  /// In en, this message translates to:
  /// **'Providers'**
  String get providers;

  /// No description provided for @providerNameUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Name unavailable'**
  String get providerNameUnavailable;

  /// No description provided for @detailCapabilityAssociation.
  ///
  /// In en, this message translates to:
  /// **'Capability association'**
  String get detailCapabilityAssociation;

  /// No description provided for @detailCanonicalNameUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Canonical name not available in this row'**
  String get detailCanonicalNameUnavailable;

  /// No description provided for @detailFieldAssociationDirectionUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Field association (direction unavailable)'**
  String get detailFieldAssociationDirectionUnavailable;

  /// No description provided for @detailInputAssociation.
  ///
  /// In en, this message translates to:
  /// **'Input field association'**
  String get detailInputAssociation;

  /// No description provided for @detailAssociationRationaleUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Why this association was chosen: not established by this view.'**
  String get detailAssociationRationaleUnavailable;

  /// No description provided for @detailAssociationCompletenessUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Whole-capability completeness: not established by this view.'**
  String get detailAssociationCompletenessUnavailable;

  /// No description provided for @detailAssociationActionUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Required human action: not established by this view.'**
  String get detailAssociationActionUnavailable;

  /// No description provided for @runtimeLeaseNotHealth.
  ///
  /// In en, this message translates to:
  /// **'An active asset lease shows registered presence. Only live registrations with eligible offering pins indicate capability availability. Expired registrations are retained for reference. Endpoint health is not measured.'**
  String get runtimeLeaseNotHealth;

  /// No description provided for @detailOutputAssociation.
  ///
  /// In en, this message translates to:
  /// **'Output field association'**
  String get detailOutputAssociation;

  /// No description provided for @providerReference.
  ///
  /// In en, this message translates to:
  /// **'Reference: {id}'**
  String providerReference(String id);

  /// No description provided for @columnPublication.
  ///
  /// In en, this message translates to:
  /// **'Publication'**
  String get columnPublication;

  /// No description provided for @approvals.
  ///
  /// In en, this message translates to:
  /// **'Approvals'**
  String get approvals;

  /// No description provided for @triage.
  ///
  /// In en, this message translates to:
  /// **'Triage'**
  String get triage;

  /// No description provided for @backToProviders.
  ///
  /// In en, this message translates to:
  /// **'Back to Providers'**
  String get backToProviders;

  /// No description provided for @publicationCurrent.
  ///
  /// In en, this message translates to:
  /// **'Current'**
  String get publicationCurrent;

  /// No description provided for @publicationWithdrawn.
  ///
  /// In en, this message translates to:
  /// **'Withdrawn'**
  String get publicationWithdrawn;

  /// No description provided for @detailCapabilities.
  ///
  /// In en, this message translates to:
  /// **'Capabilities'**
  String get detailCapabilities;

  /// No description provided for @detailContracts.
  ///
  /// In en, this message translates to:
  /// **'Contracts'**
  String get detailContracts;

  /// No description provided for @detailSemanticMapping.
  ///
  /// In en, this message translates to:
  /// **'Semantic Mapping'**
  String get detailSemanticMapping;

  /// No description provided for @detailInstances.
  ///
  /// In en, this message translates to:
  /// **'Instances'**
  String get detailInstances;

  /// No description provided for @detailHistory.
  ///
  /// In en, this message translates to:
  /// **'History'**
  String get detailHistory;

  /// No description provided for @detailCapability.
  ///
  /// In en, this message translates to:
  /// **'Capability'**
  String get detailCapability;

  /// No description provided for @detailCanonicalDefinition.
  ///
  /// In en, this message translates to:
  /// **'Business meaning'**
  String get detailCanonicalDefinition;

  /// No description provided for @detailMeaning.
  ///
  /// In en, this message translates to:
  /// **'Meaning'**
  String get detailMeaning;

  /// No description provided for @detailDefinition.
  ///
  /// In en, this message translates to:
  /// **'Definition'**
  String get detailDefinition;

  /// No description provided for @detailAgentDescription.
  ///
  /// In en, this message translates to:
  /// **'Agent description'**
  String get detailAgentDescription;

  /// No description provided for @detailHistoricalName.
  ///
  /// In en, this message translates to:
  /// **'Historical resource name'**
  String get detailHistoricalName;

  /// No description provided for @detailMetadataRole.
  ///
  /// In en, this message translates to:
  /// **'Source field or predicate'**
  String get detailMetadataRole;

  /// No description provided for @detailMetadataSource.
  ///
  /// In en, this message translates to:
  /// **'Metadata source'**
  String get detailMetadataSource;

  /// No description provided for @detailMetadataSourceRevision.
  ///
  /// In en, this message translates to:
  /// **'Metadata source revision'**
  String get detailMetadataSourceRevision;

  /// No description provided for @detailMetadataLanguage.
  ///
  /// In en, this message translates to:
  /// **'Language'**
  String get detailMetadataLanguage;

  /// No description provided for @detailMetadataPredicate.
  ///
  /// In en, this message translates to:
  /// **'Annotation predicate'**
  String get detailMetadataPredicate;

  /// No description provided for @detailMetadataGraph.
  ///
  /// In en, this message translates to:
  /// **'Annotation graph'**
  String get detailMetadataGraph;

  /// No description provided for @detailOntologyNotDeclared.
  ///
  /// In en, this message translates to:
  /// **'Ontology identity not declared'**
  String get detailOntologyNotDeclared;

  /// No description provided for @detailMetadataOntology.
  ///
  /// In en, this message translates to:
  /// **'Ontology identity'**
  String get detailMetadataOntology;

  /// No description provided for @detailMetadataEdition.
  ///
  /// In en, this message translates to:
  /// **'Ontology edition'**
  String get detailMetadataEdition;

  /// No description provided for @detailShowTechnicalDetails.
  ///
  /// In en, this message translates to:
  /// **'Show technical details'**
  String get detailShowTechnicalDetails;

  /// No description provided for @detailSelectRow.
  ///
  /// In en, this message translates to:
  /// **'Select a row to inspect its declared meaning.'**
  String get detailSelectRow;

  /// No description provided for @detailConceptDefinition.
  ///
  /// In en, this message translates to:
  /// **'Concept definition'**
  String get detailConceptDefinition;

  /// No description provided for @detailProviderName.
  ///
  /// In en, this message translates to:
  /// **'Provider name'**
  String get detailProviderName;

  /// No description provided for @detailMappingSentence.
  ///
  /// In en, this message translates to:
  /// **'This {level} associates {source} with {target}.'**
  String detailMappingSentence(String level, String source, String target);

  /// No description provided for @detailCapabilityMappingSentence.
  ///
  /// In en, this message translates to:
  /// **'This capability is associated with {target}.'**
  String detailCapabilityMappingSentence(String target);

  /// No description provided for @approvalIntro.
  ///
  /// In en, this message translates to:
  /// **'Review how a provider’s capabilities and information relate to the enterprise catalog.'**
  String get approvalIntro;

  /// No description provided for @approvalEmpty.
  ///
  /// In en, this message translates to:
  /// **'No registrations are awaiting your review.'**
  String get approvalEmpty;

  /// No description provided for @approvalBack.
  ///
  /// In en, this message translates to:
  /// **'Back to pending registrations'**
  String get approvalBack;

  /// No description provided for @approvalFirst.
  ///
  /// In en, this message translates to:
  /// **'Publish this registration when eligible.'**
  String get approvalFirst;

  /// No description provided for @approvalCoexist.
  ///
  /// In en, this message translates to:
  /// **'Publish alongside existing versions. They remain available.'**
  String get approvalCoexist;

  /// No description provided for @approvalReplace.
  ///
  /// In en, this message translates to:
  /// **'Replace the selected publication when eligible. Its history will be retained.'**
  String get approvalReplace;

  /// No description provided for @approvalPrevious.
  ///
  /// In en, this message translates to:
  /// **'Previously rejected'**
  String get approvalPrevious;

  /// No description provided for @approvalProposal.
  ///
  /// In en, this message translates to:
  /// **'Complete proposal'**
  String get approvalProposal;

  /// No description provided for @approvalChanges.
  ///
  /// In en, this message translates to:
  /// **'Compare changes'**
  String get approvalChanges;

  /// No description provided for @approvalConfirm.
  ///
  /// In en, this message translates to:
  /// **'Confirm proposal'**
  String get approvalConfirm;

  /// No description provided for @approvalReject.
  ///
  /// In en, this message translates to:
  /// **'Reject proposal'**
  String get approvalReject;

  /// No description provided for @approvalReason.
  ///
  /// In en, this message translates to:
  /// **'Reason (required)'**
  String get approvalReason;

  /// No description provided for @approvalScope.
  ///
  /// In en, this message translates to:
  /// **'Your decision covers every capability and property in this exact revision.'**
  String get approvalScope;

  /// No description provided for @approvalRejected.
  ///
  /// In en, this message translates to:
  /// **'Revision rejected. The provider can read your reason.'**
  String get approvalRejected;

  /// No description provided for @approvalPublished.
  ///
  /// In en, this message translates to:
  /// **'Registration published.'**
  String get approvalPublished;

  /// No description provided for @approvalReadOnly.
  ///
  /// In en, this message translates to:
  /// **'Read-only access'**
  String get approvalReadOnly;

  /// No description provided for @approvalChanged.
  ///
  /// In en, this message translates to:
  /// **'This proposal is no longer available for review. Refresh the list.'**
  String get approvalChanged;

  /// No description provided for @approvalFailed.
  ///
  /// In en, this message translates to:
  /// **'Unable to load registrations. Refresh to try again.'**
  String get approvalFailed;

  /// No description provided for @approvalUnknown.
  ///
  /// In en, this message translates to:
  /// **'The decision outcome could not be verified. Check the registration history before retrying.'**
  String get approvalUnknown;

  /// No description provided for @approvalBefore.
  ///
  /// In en, this message translates to:
  /// **'Comparison revision'**
  String get approvalBefore;

  /// No description provided for @approvalBaseline.
  ///
  /// In en, this message translates to:
  /// **'Published registration revision'**
  String get approvalBaseline;

  /// No description provided for @detailPublicationId.
  ///
  /// In en, this message translates to:
  /// **'Publication ID'**
  String get detailPublicationId;

  /// No description provided for @detailSuccessorPublication.
  ///
  /// In en, this message translates to:
  /// **'Successor publication ID'**
  String get detailSuccessorPublication;

  /// No description provided for @detailRegistrationRevision.
  ///
  /// In en, this message translates to:
  /// **'Registration revision'**
  String get detailRegistrationRevision;

  /// No description provided for @detailInspectRevisions.
  ///
  /// In en, this message translates to:
  /// **'Select to view revisions'**
  String get detailInspectRevisions;

  /// No description provided for @filterPublication.
  ///
  /// In en, this message translates to:
  /// **'Filter by publication'**
  String get filterPublication;

  /// No description provided for @detailAllPublications.
  ///
  /// In en, this message translates to:
  /// **'All published versions'**
  String get detailAllPublications;

  /// No description provided for @detailConcurrent.
  ///
  /// In en, this message translates to:
  /// **'Published alongside other current versions'**
  String get detailConcurrent;

  /// No description provided for @detailPublished.
  ///
  /// In en, this message translates to:
  /// **'Published'**
  String get detailPublished;

  /// No description provided for @detailVersionUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Version unavailable'**
  String get detailVersionUnavailable;

  /// No description provided for @detailApiVersion.
  ///
  /// In en, this message translates to:
  /// **'API version'**
  String get detailApiVersion;

  /// No description provided for @detailContractVersion.
  ///
  /// In en, this message translates to:
  /// **'Contract version'**
  String get detailContractVersion;

  /// No description provided for @detailAssetOnly.
  ///
  /// In en, this message translates to:
  /// **'Asset only'**
  String get detailAssetOnly;

  /// No description provided for @detailOfferingRegistered.
  ///
  /// In en, this message translates to:
  /// **'Offering registered'**
  String get detailOfferingRegistered;

  /// No description provided for @detailLeaseScope.
  ///
  /// In en, this message translates to:
  /// **'Registration scope'**
  String get detailLeaseScope;

  /// No description provided for @detailFilterOffering.
  ///
  /// In en, this message translates to:
  /// **'Only this offering'**
  String get detailFilterOffering;

  /// No description provided for @detailFilterCapability.
  ///
  /// In en, this message translates to:
  /// **'Only this capability'**
  String get detailFilterCapability;

  /// No description provided for @detailNoMatches.
  ///
  /// In en, this message translates to:
  /// **'No matching runtime registrations for this offering.'**
  String get detailNoMatches;

  /// No description provided for @detailRegistrationLease.
  ///
  /// In en, this message translates to:
  /// **'Provider lease'**
  String get detailRegistrationLease;

  /// No description provided for @detailCurrentScope.
  ///
  /// In en, this message translates to:
  /// **'Selected offering'**
  String get detailCurrentScope;

  /// No description provided for @approvalAdded.
  ///
  /// In en, this message translates to:
  /// **'Added'**
  String get approvalAdded;

  /// No description provided for @approvalRemoved.
  ///
  /// In en, this message translates to:
  /// **'Removed'**
  String get approvalRemoved;

  /// No description provided for @approvalModified.
  ///
  /// In en, this message translates to:
  /// **'Contract changed'**
  String get approvalModified;

  /// No description provided for @approvalMapping.
  ///
  /// In en, this message translates to:
  /// **'Business meaning changed'**
  String get approvalMapping;

  /// No description provided for @approvalUnchanged.
  ///
  /// In en, this message translates to:
  /// **'Unchanged'**
  String get approvalUnchanged;

  /// No description provided for @approvalMeaning.
  ///
  /// In en, this message translates to:
  /// **'Proposed meaning'**
  String get approvalMeaning;

  /// No description provided for @reviewAutoCount.
  ///
  /// In en, this message translates to:
  /// **'{count} automatic'**
  String reviewAutoCount(int count);

  /// No description provided for @reviewAiCount.
  ///
  /// In en, this message translates to:
  /// **'{count} AI-assisted'**
  String reviewAiCount(int count);

  /// No description provided for @rejectVisible.
  ///
  /// In en, this message translates to:
  /// **'The provider can read your reason.'**
  String get rejectVisible;

  /// No description provided for @reviewNoEvidence.
  ///
  /// In en, this message translates to:
  /// **'No additional explanation available.'**
  String get reviewNoEvidence;

  /// No description provided for @rejectScope.
  ///
  /// In en, this message translates to:
  /// **'Reject this entire revision? Existing publications stay unchanged.'**
  String get rejectScope;

  /// No description provided for @rejectAi.
  ///
  /// In en, this message translates to:
  /// **'{count, plural, =1{Includes 1 AI-assisted association.} other{Includes {count} AI-assisted associations.}}'**
  String rejectAi(int count);

  /// No description provided for @approvalRequired.
  ///
  /// In en, this message translates to:
  /// **'Required'**
  String get approvalRequired;

  /// No description provided for @approvalOptional.
  ///
  /// In en, this message translates to:
  /// **'Optional'**
  String get approvalOptional;

  /// No description provided for @approvalEffect.
  ///
  /// In en, this message translates to:
  /// **'Publication effect'**
  String get approvalEffect;

  /// No description provided for @approvalPending.
  ///
  /// In en, this message translates to:
  /// **'Pending registrations'**
  String get approvalPending;

  /// No description provided for @registryIntro.
  ///
  /// In en, this message translates to:
  /// **'Explore published providers and their declared meaning.'**
  String get registryIntro;

  /// No description provided for @detailCapabilitiesIntro.
  ///
  /// In en, this message translates to:
  /// **'Canonical capability meaning and the provider offering are shown separately.'**
  String get detailCapabilitiesIntro;

  /// No description provided for @detailContractsIntro.
  ///
  /// In en, this message translates to:
  /// **'Select an interaction contract to inspect declared inputs and outputs.'**
  String get detailContractsIntro;

  /// No description provided for @detailMappingIntro.
  ///
  /// In en, this message translates to:
  /// **'Associations express only the granularity supported by the selected evidence.'**
  String get detailMappingIntro;

  /// No description provided for @detailHistoryIntro.
  ///
  /// In en, this message translates to:
  /// **'Events show only publication changes supported by the historical record.'**
  String get detailHistoryIntro;

  /// No description provided for @detailHideTechnicalDetails.
  ///
  /// In en, this message translates to:
  /// **'Hide technical details'**
  String get detailHideTechnicalDetails;

  /// No description provided for @detailDescription.
  ///
  /// In en, this message translates to:
  /// **'Description'**
  String get detailDescription;

  /// No description provided for @detailAgent.
  ///
  /// In en, this message translates to:
  /// **'Agent'**
  String get detailAgent;

  /// No description provided for @detailTechnicalName.
  ///
  /// In en, this message translates to:
  /// **'Source operation or tool name'**
  String get detailTechnicalName;

  /// No description provided for @detailProviderDescription.
  ///
  /// In en, this message translates to:
  /// **'Provider description'**
  String get detailProviderDescription;

  /// No description provided for @detailOfferingDescription.
  ///
  /// In en, this message translates to:
  /// **'Provider offering description'**
  String get detailOfferingDescription;

  /// No description provided for @detailVersion.
  ///
  /// In en, this message translates to:
  /// **'Version'**
  String get detailVersion;

  /// No description provided for @detailCapabilityRevision.
  ///
  /// In en, this message translates to:
  /// **'Capability revision'**
  String get detailCapabilityRevision;

  /// No description provided for @detailOffering.
  ///
  /// In en, this message translates to:
  /// **'Offering'**
  String get detailOffering;

  /// No description provided for @detailOfferingRevision.
  ///
  /// In en, this message translates to:
  /// **'Offering revision'**
  String get detailOfferingRevision;

  /// No description provided for @detailAssetRevision.
  ///
  /// In en, this message translates to:
  /// **'Asset revision'**
  String get detailAssetRevision;

  /// No description provided for @searchCapabilities.
  ///
  /// In en, this message translates to:
  /// **'Search capabilities'**
  String get searchCapabilities;

  /// No description provided for @clearSearch.
  ///
  /// In en, this message translates to:
  /// **'Clear search'**
  String get clearSearch;

  /// No description provided for @backToCapabilities.
  ///
  /// In en, this message translates to:
  /// **'Back to capabilities'**
  String get backToCapabilities;

  /// No description provided for @semanticView.
  ///
  /// In en, this message translates to:
  /// **'Semantic View'**
  String get semanticView;

  /// No description provided for @direction.
  ///
  /// In en, this message translates to:
  /// **'Direction'**
  String get direction;

  /// No description provided for @providerProperty.
  ///
  /// In en, this message translates to:
  /// **'Provider property'**
  String get providerProperty;

  /// No description provided for @semanticSource.
  ///
  /// In en, this message translates to:
  /// **'Semantic source'**
  String get semanticSource;

  /// No description provided for @legacyProviderScope.
  ///
  /// In en, this message translates to:
  /// **'Provider-wide results. This source does not establish offering scope.'**
  String get legacyProviderScope;

  /// No description provided for @contractFormat.
  ///
  /// In en, this message translates to:
  /// **'Format'**
  String get contractFormat;

  /// No description provided for @contractNullable.
  ///
  /// In en, this message translates to:
  /// **'Nullable'**
  String get contractNullable;

  /// No description provided for @contractItems.
  ///
  /// In en, this message translates to:
  /// **'Array items'**
  String get contractItems;

  /// No description provided for @contractCardinality.
  ///
  /// In en, this message translates to:
  /// **'Cardinality'**
  String get contractCardinality;

  /// No description provided for @detailContract.
  ///
  /// In en, this message translates to:
  /// **'Contract'**
  String get detailContract;

  /// No description provided for @detailContractRevision.
  ///
  /// In en, this message translates to:
  /// **'Contract revision'**
  String get detailContractRevision;

  /// No description provided for @detailTechnicalReferencesAndProvenance.
  ///
  /// In en, this message translates to:
  /// **'Technical references and provenance'**
  String get detailTechnicalReferencesAndProvenance;

  /// No description provided for @contractMembersUnavailable.
  ///
  /// In en, this message translates to:
  /// **'No published contract members are available.'**
  String get contractMembersUnavailable;

  /// No description provided for @contractOperations.
  ///
  /// In en, this message translates to:
  /// **'Operations'**
  String get contractOperations;

  /// No description provided for @contractTools.
  ///
  /// In en, this message translates to:
  /// **'Tools'**
  String get contractTools;

  /// No description provided for @contractSkills.
  ///
  /// In en, this message translates to:
  /// **'Skills'**
  String get contractSkills;

  /// No description provided for @contractInput.
  ///
  /// In en, this message translates to:
  /// **'Input'**
  String get contractInput;

  /// No description provided for @contractOutput.
  ///
  /// In en, this message translates to:
  /// **'Output'**
  String get contractOutput;

  /// No description provided for @contractMetadata.
  ///
  /// In en, this message translates to:
  /// **'Metadata'**
  String get contractMetadata;

  /// No description provided for @contractMethod.
  ///
  /// In en, this message translates to:
  /// **'Method'**
  String get contractMethod;

  /// No description provided for @contractPath.
  ///
  /// In en, this message translates to:
  /// **'API path'**
  String get contractPath;

  /// No description provided for @contractOperationId.
  ///
  /// In en, this message translates to:
  /// **'Operation ID'**
  String get contractOperationId;

  /// No description provided for @contractToolName.
  ///
  /// In en, this message translates to:
  /// **'Tool name'**
  String get contractToolName;

  /// No description provided for @contractSkillId.
  ///
  /// In en, this message translates to:
  /// **'Skill identifier'**
  String get contractSkillId;

  /// No description provided for @contractAgentVersion.
  ///
  /// In en, this message translates to:
  /// **'Agent version'**
  String get contractAgentVersion;

  /// No description provided for @contractProtocolVersion.
  ///
  /// In en, this message translates to:
  /// **'Protocol version'**
  String get contractProtocolVersion;

  /// No description provided for @contractInteractionMode.
  ///
  /// In en, this message translates to:
  /// **'Interaction mode'**
  String get contractInteractionMode;

  /// No description provided for @contractTransport.
  ///
  /// In en, this message translates to:
  /// **'Transport'**
  String get contractTransport;

  /// No description provided for @contractInputModes.
  ///
  /// In en, this message translates to:
  /// **'Input modes'**
  String get contractInputModes;

  /// No description provided for @contractOutputModes.
  ///
  /// In en, this message translates to:
  /// **'Output modes'**
  String get contractOutputModes;

  /// No description provided for @contractProtocol.
  ///
  /// In en, this message translates to:
  /// **'Protocol'**
  String get contractProtocol;

  /// No description provided for @contractNoFields.
  ///
  /// In en, this message translates to:
  /// **'No fields declared.'**
  String get contractNoFields;

  /// No description provided for @contractSchemaUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Structured fields are not declared or available from this source.'**
  String get contractSchemaUnavailable;

  /// No description provided for @contractPartialSchema.
  ///
  /// In en, this message translates to:
  /// **'Only supported declared fields are shown.'**
  String get contractPartialSchema;

  /// No description provided for @contractFieldName.
  ///
  /// In en, this message translates to:
  /// **'Name'**
  String get contractFieldName;

  /// No description provided for @contractDataType.
  ///
  /// In en, this message translates to:
  /// **'Data type'**
  String get contractDataType;

  /// No description provided for @contractRequired.
  ///
  /// In en, this message translates to:
  /// **'Required'**
  String get contractRequired;

  /// No description provided for @contractUnknown.
  ///
  /// In en, this message translates to:
  /// **'Unknown'**
  String get contractUnknown;

  /// No description provided for @contractYes.
  ///
  /// In en, this message translates to:
  /// **'Yes'**
  String get contractYes;

  /// No description provided for @contractNo.
  ///
  /// In en, this message translates to:
  /// **'No'**
  String get contractNo;

  /// No description provided for @contractAllowedValues.
  ///
  /// In en, this message translates to:
  /// **'Allowed values'**
  String get contractAllowedValues;

  /// No description provided for @contractParameter.
  ///
  /// In en, this message translates to:
  /// **'Parameter'**
  String get contractParameter;

  /// No description provided for @contractRequestBody.
  ///
  /// In en, this message translates to:
  /// **'Request body'**
  String get contractRequestBody;

  /// No description provided for @contractResponseBody.
  ///
  /// In en, this message translates to:
  /// **'Response body'**
  String get contractResponseBody;

  /// No description provided for @contractDeclaredSchema.
  ///
  /// In en, this message translates to:
  /// **'Declared schema'**
  String get contractDeclaredSchema;

  /// No description provided for @detailSourceId.
  ///
  /// In en, this message translates to:
  /// **'Source ID'**
  String get detailSourceId;

  /// No description provided for @detailSourceRevision.
  ///
  /// In en, this message translates to:
  /// **'Source revision'**
  String get detailSourceRevision;

  /// No description provided for @detailBindingRevision.
  ///
  /// In en, this message translates to:
  /// **'Binding revision'**
  String get detailBindingRevision;

  /// No description provided for @detailTarget.
  ///
  /// In en, this message translates to:
  /// **'Business concept'**
  String get detailTarget;

  /// No description provided for @detailProviderField.
  ///
  /// In en, this message translates to:
  /// **'Provider field or capability'**
  String get detailProviderField;

  /// No description provided for @detailBusinessSource.
  ///
  /// In en, this message translates to:
  /// **'Business source'**
  String get detailBusinessSource;

  /// No description provided for @detailEnterpriseCatalog.
  ///
  /// In en, this message translates to:
  /// **'Enterprise Catalog'**
  String get detailEnterpriseCatalog;

  /// No description provided for @detailKarabakomNative.
  ///
  /// In en, this message translates to:
  /// **'Karabakom Native'**
  String get detailKarabakomNative;

  /// No description provided for @detailSourceUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Source unavailable'**
  String get detailSourceUnavailable;

  /// No description provided for @detailUnnamedResource.
  ///
  /// In en, this message translates to:
  /// **'Unnamed resource'**
  String get detailUnnamedResource;

  /// No description provided for @detailEdition.
  ///
  /// In en, this message translates to:
  /// **'Edition'**
  String get detailEdition;

  /// No description provided for @detailOntology.
  ///
  /// In en, this message translates to:
  /// **'Ontology'**
  String get detailOntology;

  /// No description provided for @detailCategory.
  ///
  /// In en, this message translates to:
  /// **'Category'**
  String get detailCategory;

  /// No description provided for @detailEvidence.
  ///
  /// In en, this message translates to:
  /// **'Evidence ID'**
  String get detailEvidence;

  /// No description provided for @detailSelector.
  ///
  /// In en, this message translates to:
  /// **'Target selector'**
  String get detailSelector;

  /// No description provided for @detailInstance.
  ///
  /// In en, this message translates to:
  /// **'Instance'**
  String get detailInstance;

  /// No description provided for @detailInstanceReference.
  ///
  /// In en, this message translates to:
  /// **'Instance · ref {reference}'**
  String detailInstanceReference(String reference);

  /// No description provided for @detailAuthorizedCapabilities.
  ///
  /// In en, this message translates to:
  /// **'Authorized capabilities'**
  String get detailAuthorizedCapabilities;

  /// No description provided for @detailLastHeartbeat.
  ///
  /// In en, this message translates to:
  /// **'Last heartbeat'**
  String get detailLastHeartbeat;

  /// No description provided for @detailEventSupersession.
  ///
  /// In en, this message translates to:
  /// **'Supersession'**
  String get detailEventSupersession;

  /// No description provided for @detailExpiration.
  ///
  /// In en, this message translates to:
  /// **'Expires at'**
  String get detailExpiration;

  /// No description provided for @detailEvent.
  ///
  /// In en, this message translates to:
  /// **'Event'**
  String get detailEvent;

  /// No description provided for @detailTime.
  ///
  /// In en, this message translates to:
  /// **'Time'**
  String get detailTime;

  /// No description provided for @detailEventId.
  ///
  /// In en, this message translates to:
  /// **'Event ID'**
  String get detailEventId;

  /// No description provided for @detailAffectedResource.
  ///
  /// In en, this message translates to:
  /// **'Affected resource'**
  String get detailAffectedResource;

  /// No description provided for @detailAffectedRevision.
  ///
  /// In en, this message translates to:
  /// **'Affected revision'**
  String get detailAffectedRevision;

  /// No description provided for @detailRegistrationId.
  ///
  /// In en, this message translates to:
  /// **'Registration ID'**
  String get detailRegistrationId;

  /// No description provided for @detailEventPublication.
  ///
  /// In en, this message translates to:
  /// **'Publication'**
  String get detailEventPublication;

  /// No description provided for @detailEventRevision.
  ///
  /// In en, this message translates to:
  /// **'Revision'**
  String get detailEventRevision;

  /// No description provided for @detailEventWithdrawal.
  ///
  /// In en, this message translates to:
  /// **'Withdrawal'**
  String get detailEventWithdrawal;

  /// No description provided for @loadingProviderDetail.
  ///
  /// In en, this message translates to:
  /// **'Loading provider details'**
  String get loadingProviderDetail;

  /// No description provided for @providerUnavailableInView.
  ///
  /// In en, this message translates to:
  /// **'Provider unavailable in this view.'**
  String get providerUnavailableInView;

  /// No description provided for @providerDetailLoadFailed.
  ///
  /// In en, this message translates to:
  /// **'Unable to load provider details. Use Refresh to try again.'**
  String get providerDetailLoadFailed;

  /// No description provided for @noProviderSections.
  ///
  /// In en, this message translates to:
  /// **'No provider sections are available in this view.'**
  String get noProviderSections;

  /// No description provided for @noProviderCapabilities.
  ///
  /// In en, this message translates to:
  /// **'No visible capabilities in this view.'**
  String get noProviderCapabilities;

  /// No description provided for @noProviderContracts.
  ///
  /// In en, this message translates to:
  /// **'No visible contracts in this view.'**
  String get noProviderContracts;

  /// No description provided for @noProviderMappings.
  ///
  /// In en, this message translates to:
  /// **'No published semantic mapping evidence in this view.'**
  String get noProviderMappings;

  /// No description provided for @noVisibleInstances.
  ///
  /// In en, this message translates to:
  /// **'No visible instances observed.'**
  String get noVisibleInstances;

  /// No description provided for @runtimeObservationUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Runtime observation unavailable.'**
  String get runtimeObservationUnavailable;

  /// No description provided for @noProviderHistory.
  ///
  /// In en, this message translates to:
  /// **'No visible publication history in this view.'**
  String get noProviderHistory;

  /// No description provided for @technicalReferenceCopied.
  ///
  /// In en, this message translates to:
  /// **'Technical reference copied.'**
  String get technicalReferenceCopied;

  /// No description provided for @providerLastUpdated.
  ///
  /// In en, this message translates to:
  /// **'Last updated {time}'**
  String providerLastUpdated(String time);

  /// No description provided for @runtimeObservedAt.
  ///
  /// In en, this message translates to:
  /// **'Observed {time}'**
  String runtimeObservedAt(String time);

  /// No description provided for @runtimeObservationAttempted.
  ///
  /// In en, this message translates to:
  /// **'Observation attempted {time}'**
  String runtimeObservationAttempted(String time);

  /// No description provided for @detailUtcTime.
  ///
  /// In en, this message translates to:
  /// **'{time} UTC'**
  String detailUtcTime(String time);

  /// No description provided for @detailLocalTime.
  ///
  /// In en, this message translates to:
  /// **'{time} {zone}'**
  String detailLocalTime(String time, String zone);

  /// No description provided for @detailCorrelationId.
  ///
  /// In en, this message translates to:
  /// **'Correlation ID: {id}'**
  String detailCorrelationId(String id);

  /// No description provided for @copyTechnicalReference.
  ///
  /// In en, this message translates to:
  /// **'Copy {field}'**
  String copyTechnicalReference(String field);

  /// No description provided for @searchProviders.
  ///
  /// In en, this message translates to:
  /// **'Search providers'**
  String get searchProviders;

  /// No description provided for @allOrigins.
  ///
  /// In en, this message translates to:
  /// **'All origins'**
  String get allOrigins;

  /// No description provided for @allDomains.
  ///
  /// In en, this message translates to:
  /// **'All domains'**
  String get allDomains;

  /// No description provided for @allStatuses.
  ///
  /// In en, this message translates to:
  /// **'All statuses'**
  String get allStatuses;

  /// No description provided for @visibility.
  ///
  /// In en, this message translates to:
  /// **'Visibility'**
  String get visibility;

  /// No description provided for @currentProviders.
  ///
  /// In en, this message translates to:
  /// **'Current providers'**
  String get currentProviders;

  /// No description provided for @withdrawnProviders.
  ///
  /// In en, this message translates to:
  /// **'Withdrawn providers'**
  String get withdrawnProviders;

  /// No description provided for @refresh.
  ///
  /// In en, this message translates to:
  /// **'Refresh'**
  String get refresh;

  /// No description provided for @columnLease.
  ///
  /// In en, this message translates to:
  /// **'Lease'**
  String get columnLease;

  /// No description provided for @columnProvider.
  ///
  /// In en, this message translates to:
  /// **'Provider'**
  String get columnProvider;

  /// No description provided for @columnOrigin.
  ///
  /// In en, this message translates to:
  /// **'Origin'**
  String get columnOrigin;

  /// No description provided for @columnDomain.
  ///
  /// In en, this message translates to:
  /// **'Domain'**
  String get columnDomain;

  /// No description provided for @columnLastUpdated.
  ///
  /// In en, this message translates to:
  /// **'Last updated'**
  String get columnLastUpdated;

  /// No description provided for @originNative.
  ///
  /// In en, this message translates to:
  /// **'Native'**
  String get originNative;

  /// No description provided for @originOpenApi.
  ///
  /// In en, this message translates to:
  /// **'OpenAPI'**
  String get originOpenApi;

  /// No description provided for @originMcp.
  ///
  /// In en, this message translates to:
  /// **'MCP'**
  String get originMcp;

  /// No description provided for @originA2a.
  ///
  /// In en, this message translates to:
  /// **'A2A'**
  String get originA2a;

  /// No description provided for @domainBanking.
  ///
  /// In en, this message translates to:
  /// **'Banking'**
  String get domainBanking;

  /// No description provided for @domainInsurance.
  ///
  /// In en, this message translates to:
  /// **'Insurance'**
  String get domainInsurance;

  /// No description provided for @domainManufacturing.
  ///
  /// In en, this message translates to:
  /// **'Manufacturing'**
  String get domainManufacturing;

  /// No description provided for @domainUnclassified.
  ///
  /// In en, this message translates to:
  /// **'Unclassified'**
  String get domainUnclassified;

  /// No description provided for @leaseActive.
  ///
  /// In en, this message translates to:
  /// **'Active'**
  String get leaseActive;

  /// No description provided for @leaseExpiring.
  ///
  /// In en, this message translates to:
  /// **'Expiring'**
  String get leaseExpiring;

  /// No description provided for @leaseExpired.
  ///
  /// In en, this message translates to:
  /// **'Expired'**
  String get leaseExpired;

  /// No description provided for @leaseUnknown.
  ///
  /// In en, this message translates to:
  /// **'Unknown'**
  String get leaseUnknown;

  /// No description provided for @registryUnauthorized.
  ///
  /// In en, this message translates to:
  /// **'Registry access is unavailable. Check access or contact your administrator.'**
  String get registryUnauthorized;

  /// No description provided for @registryResourceLimit.
  ///
  /// In en, this message translates to:
  /// **'This result exceeds a resource limit. Narrow the search or select a smaller page, then retry.'**
  String get registryResourceLimit;

  /// No description provided for @registryBusy.
  ///
  /// In en, this message translates to:
  /// **'The Registry is busy or receiving too many requests. Wait briefly, then retry.'**
  String get registryBusy;

  /// No description provided for @registryTimeout.
  ///
  /// In en, this message translates to:
  /// **'The Registry did not complete the request in time. Narrow the search and retry.'**
  String get registryTimeout;

  /// No description provided for @registryUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Unable to load providers. Check the connection and refresh.'**
  String get registryUnavailable;

  /// No description provided for @leaseRefreshUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Lease status could not be refreshed. Use Refresh to reload the page.'**
  String get leaseRefreshUnavailable;

  /// No description provided for @emptyProviders.
  ///
  /// In en, this message translates to:
  /// **'No current providers are published.'**
  String get emptyProviders;

  /// No description provided for @noMatchingProviders.
  ///
  /// In en, this message translates to:
  /// **'No providers match these filters.'**
  String get noMatchingProviders;

  /// No description provided for @selectCapabilityForSection.
  ///
  /// In en, this message translates to:
  /// **'Select a capability to view this section.'**
  String get selectCapabilityForSection;

  /// No description provided for @loadingProviders.
  ///
  /// In en, this message translates to:
  /// **'Loading providers'**
  String get loadingProviders;

  /// No description provided for @pageSize.
  ///
  /// In en, this message translates to:
  /// **'Page size'**
  String get pageSize;

  /// No description provided for @pageNumber.
  ///
  /// In en, this message translates to:
  /// **'Page {number}'**
  String pageNumber(int number);

  /// No description provided for @openProvider.
  ///
  /// In en, this message translates to:
  /// **'Open provider {name}'**
  String openProvider(String name);

  /// No description provided for @triageTitle.
  ///
  /// In en, this message translates to:
  /// **'Private registrations'**
  String get triageTitle;

  /// No description provided for @triageIntro.
  ///
  /// In en, this message translates to:
  /// **'Check progress or select a registration that needs attention.'**
  String get triageIntro;

  /// No description provided for @triageSearch.
  ///
  /// In en, this message translates to:
  /// **'Search registrations'**
  String get triageSearch;

  /// No description provided for @triageEmpty.
  ///
  /// In en, this message translates to:
  /// **'No matching registrations.'**
  String get triageEmpty;

  /// No description provided for @triageSelect.
  ///
  /// In en, this message translates to:
  /// **'Select a registration to inspect its evidence.'**
  String get triageSelect;

  /// No description provided for @triageIssues.
  ///
  /// In en, this message translates to:
  /// **'Issues'**
  String get triageIssues;

  /// No description provided for @triageResults.
  ///
  /// In en, this message translates to:
  /// **'Validation results'**
  String get triageResults;

  /// No description provided for @triagePrivate.
  ///
  /// In en, this message translates to:
  /// **'Private'**
  String get triagePrivate;

  /// No description provided for @triageResolve.
  ///
  /// In en, this message translates to:
  /// **'How to resolve'**
  String get triageResolve;

  /// No description provided for @triageOwner.
  ///
  /// In en, this message translates to:
  /// **'Provider owner'**
  String get triageOwner;

  /// No description provided for @triageSteward.
  ///
  /// In en, this message translates to:
  /// **'Data steward'**
  String get triageSteward;

  /// No description provided for @triageCategory.
  ///
  /// In en, this message translates to:
  /// **'Issue type'**
  String get triageCategory;

  /// No description provided for @triageSeverity.
  ///
  /// In en, this message translates to:
  /// **'Severity'**
  String get triageSeverity;

  /// No description provided for @triageBlocking.
  ///
  /// In en, this message translates to:
  /// **'Blocking'**
  String get triageBlocking;

  /// No description provided for @triageDate.
  ///
  /// In en, this message translates to:
  /// **'Registration dates'**
  String get triageDate;

  /// No description provided for @triageBack.
  ///
  /// In en, this message translates to:
  /// **'All registrations'**
  String get triageBack;

  /// No description provided for @triageAll.
  ///
  /// In en, this message translates to:
  /// **'All'**
  String get triageAll;

  /// No description provided for @triageAmbiguous.
  ///
  /// In en, this message translates to:
  /// **'Ambiguous meaning'**
  String get triageAmbiguous;

  /// No description provided for @triageConflict.
  ///
  /// In en, this message translates to:
  /// **'Contradictory evidence'**
  String get triageConflict;

  /// No description provided for @triageUnmatched.
  ///
  /// In en, this message translates to:
  /// **'No matching meaning'**
  String get triageUnmatched;

  /// No description provided for @triageSchema.
  ///
  /// In en, this message translates to:
  /// **'Missing output schema'**
  String get triageSchema;

  /// No description provided for @triageUnsupported.
  ///
  /// In en, this message translates to:
  /// **'Unsupported output schema'**
  String get triageUnsupported;

  /// No description provided for @triageIncomplete.
  ///
  /// In en, this message translates to:
  /// **'Incomplete contract'**
  String get triageIncomplete;

  /// No description provided for @triageCoverageFailed.
  ///
  /// In en, this message translates to:
  /// **'Incomplete semantic coverage'**
  String get triageCoverageFailed;

  /// No description provided for @triageShacl.
  ///
  /// In en, this message translates to:
  /// **'Publication candidate SHACL validation'**
  String get triageShacl;

  /// No description provided for @triageCoverage.
  ///
  /// In en, this message translates to:
  /// **'Semantic target coverage'**
  String get triageCoverage;

  /// No description provided for @triageCanonical.
  ///
  /// In en, this message translates to:
  /// **'Canonical capability unavailable'**
  String get triageCanonical;

  /// No description provided for @triageIdentity.
  ///
  /// In en, this message translates to:
  /// **'Identity review required'**
  String get triageIdentity;

  /// No description provided for @triageGraph.
  ///
  /// In en, this message translates to:
  /// **'Publication validation failed'**
  String get triageGraph;

  /// No description provided for @triageLimit.
  ///
  /// In en, this message translates to:
  /// **'Evidence limit exceeded'**
  String get triageLimit;

  /// No description provided for @triageFailed.
  ///
  /// In en, this message translates to:
  /// **'Automatic qualification failed'**
  String get triageFailed;

  /// No description provided for @triageMeaning.
  ///
  /// In en, this message translates to:
  /// **'Possible meaning'**
  String get triageMeaning;

  /// No description provided for @triageDefinition.
  ///
  /// In en, this message translates to:
  /// **'Definition'**
  String get triageDefinition;

  /// No description provided for @triageExplain.
  ///
  /// In en, this message translates to:
  /// **'Automatic matching could not establish one consistent meaning.'**
  String get triageExplain;

  /// No description provided for @triageClarify.
  ///
  /// In en, this message translates to:
  /// **'Clarify the capability or property description and schema, then submit the corrected registration.'**
  String get triageClarify;

  /// No description provided for @triageCatalog.
  ///
  /// In en, this message translates to:
  /// **'Check the catalog with a data steward. If a concept or synonym is missing, request governed creation or enrichment before resubmitting.'**
  String get triageCatalog;

  /// No description provided for @triageCorrect.
  ///
  /// In en, this message translates to:
  /// **'Ask the provider developer to correct the authoritative contract, including descriptions and complete input and output schemas. Submit a new revision for automatic reassessment.'**
  String get triageCorrect;

  /// No description provided for @triageSkill.
  ///
  /// In en, this message translates to:
  /// **'This historical assessment required a structured contract. Ask the provider developer to resubmit the A2A card for reassessment. Structured skill contracts are optional.'**
  String get triageSkill;

  /// No description provided for @triageMcp.
  ///
  /// In en, this message translates to:
  /// **'This historical assessment required outputSchema. Ask the provider developer to resubmit the MCP catalog for reassessment. Only inputSchema is mandatory.'**
  String get triageMcp;

  /// No description provided for @triageReview.
  ///
  /// In en, this message translates to:
  /// **'Review the retained contract and validation evidence with the provider. Check the governed identity, dependencies and applicable constraints before resubmitting.'**
  String get triageReview;

  /// No description provided for @uxInitial.
  ///
  /// In en, this message translates to:
  /// **'Initial assessment'**
  String get uxInitial;

  /// No description provided for @uxPublication.
  ///
  /// In en, this message translates to:
  /// **'Current publication'**
  String get uxPublication;

  /// No description provided for @uxPublished.
  ///
  /// In en, this message translates to:
  /// **'Published'**
  String get uxPublished;

  /// No description provided for @uxPending.
  ///
  /// In en, this message translates to:
  /// **'Private · Awaiting approval'**
  String get uxPending;

  /// No description provided for @uxPrivate.
  ///
  /// In en, this message translates to:
  /// **'Private · In Triage'**
  String get uxPrivate;

  /// No description provided for @uxQualified.
  ///
  /// In en, this message translates to:
  /// **'Qualification passed'**
  String get uxQualified;

  /// No description provided for @uxAttention.
  ///
  /// In en, this message translates to:
  /// **'Needs attention'**
  String get uxAttention;

  /// No description provided for @uxUnknownAssessment.
  ///
  /// In en, this message translates to:
  /// **'Overall result unavailable'**
  String get uxUnknownAssessment;

  /// No description provided for @uxAssessedUnmatched.
  ///
  /// In en, this message translates to:
  /// **'All expected items were assessed. At least one meaning could not be established or its capability was unavailable.'**
  String get uxAssessedUnmatched;

  /// No description provided for @uxMatchProblem.
  ///
  /// In en, this message translates to:
  /// **'A meaning could not be established or its capability was unavailable.'**
  String get uxMatchProblem;

  /// No description provided for @uxReviewIssues.
  ///
  /// In en, this message translates to:
  /// **'Review issues'**
  String get uxReviewIssues;

  /// No description provided for @uxReviewProposal.
  ///
  /// In en, this message translates to:
  /// **'Review proposed meanings'**
  String get uxReviewProposal;

  /// No description provided for @uxConfirmationMissing.
  ///
  /// In en, this message translates to:
  /// **'Confirmation not documented'**
  String get uxConfirmationMissing;

  /// No description provided for @uxConfirmed.
  ///
  /// In en, this message translates to:
  /// **'Confirmed'**
  String get uxConfirmed;

  /// No description provided for @uxProposal.
  ///
  /// In en, this message translates to:
  /// **'Proposed'**
  String get uxProposal;

  /// No description provided for @uxNoCorrection.
  ///
  /// In en, this message translates to:
  /// **'No manual correction recorded'**
  String get uxNoCorrection;

  /// No description provided for @uxNoEvidence.
  ///
  /// In en, this message translates to:
  /// **'Meaning unavailable'**
  String get uxNoEvidence;

  /// No description provided for @uxReadDetails.
  ///
  /// In en, this message translates to:
  /// **'View details'**
  String get uxReadDetails;

  /// No description provided for @uxProposalHint.
  ///
  /// In en, this message translates to:
  /// **'Open a field to review the proposal. This does not confirm it.'**
  String get uxProposalHint;

  /// No description provided for @uxReadMapping.
  ///
  /// In en, this message translates to:
  /// **'Select an item to see its meaning and source. Published mappings are read-only.'**
  String get uxReadMapping;

  /// No description provided for @uxMeaningStatus.
  ///
  /// In en, this message translates to:
  /// **'Meaning and status'**
  String get uxMeaningStatus;

  /// No description provided for @uxCandidateOnly.
  ///
  /// In en, this message translates to:
  /// **'Possible meanings · No confirmed match shown'**
  String get uxCandidateOnly;

  /// No description provided for @uxContractIssue.
  ///
  /// In en, this message translates to:
  /// **'Check the declared inputs, outputs and descriptions.'**
  String get uxContractIssue;

  /// No description provided for @triageSnapshot.
  ///
  /// In en, this message translates to:
  /// **'These checks describe the original registration. A missing result proves neither success nor failure.'**
  String get triageSnapshot;

  /// No description provided for @triageAdmission.
  ///
  /// In en, this message translates to:
  /// **'Registration admission'**
  String get triageAdmission;

  /// No description provided for @triageContract.
  ///
  /// In en, this message translates to:
  /// **'Technical completeness of inputs and outputs'**
  String get triageContract;

  /// No description provided for @triageSchemaCheck.
  ///
  /// In en, this message translates to:
  /// **'Independent schema validation'**
  String get triageSchemaCheck;

  /// No description provided for @triageMatch.
  ///
  /// In en, this message translates to:
  /// **'Semantic matching and canonical availability'**
  String get triageMatch;

  /// No description provided for @triageUnique.
  ///
  /// In en, this message translates to:
  /// **'Identity and stewardship stage'**
  String get triageUnique;

  /// No description provided for @triageValidation.
  ///
  /// In en, this message translates to:
  /// **'Compilation, ownership and validation stage'**
  String get triageValidation;

  /// No description provided for @triageDependencies.
  ///
  /// In en, this message translates to:
  /// **'Ownership and dependency verification'**
  String get triageDependencies;

  /// No description provided for @triagePass.
  ///
  /// In en, this message translates to:
  /// **'Passed'**
  String get triagePass;

  /// No description provided for @triageFail.
  ///
  /// In en, this message translates to:
  /// **'Failed'**
  String get triageFail;

  /// No description provided for @triageUnknown.
  ///
  /// In en, this message translates to:
  /// **'No result recorded'**
  String get triageUnknown;

  /// No description provided for @triageSkipped.
  ///
  /// In en, this message translates to:
  /// **'Not executed'**
  String get triageSkipped;

  /// No description provided for @triageNA.
  ///
  /// In en, this message translates to:
  /// **'Not applicable'**
  String get triageNA;

  /// No description provided for @triageWarning.
  ///
  /// In en, this message translates to:
  /// **'Warning'**
  String get triageWarning;

  /// No description provided for @validationQualification.
  ///
  /// In en, this message translates to:
  /// **'Automatic qualification'**
  String get validationQualification;

  /// No description provided for @triageGroup.
  ///
  /// In en, this message translates to:
  /// **'Registration group'**
  String get triageGroup;

  /// No description provided for @triageProgress.
  ///
  /// In en, this message translates to:
  /// **'In progress'**
  String get triageProgress;

  /// No description provided for @triageBusiness.
  ///
  /// In en, this message translates to:
  /// **'Requires attention · Business meaning'**
  String get triageBusiness;

  /// No description provided for @triageService.
  ///
  /// In en, this message translates to:
  /// **'Requires attention · Service'**
  String get triageService;

  /// No description provided for @triagePending.
  ///
  /// In en, this message translates to:
  /// **'Qualification pending'**
  String get triagePending;

  /// No description provided for @triageRunning.
  ///
  /// In en, this message translates to:
  /// **'Assistance in progress'**
  String get triageRunning;

  /// No description provided for @triageWait.
  ///
  /// In en, this message translates to:
  /// **'Refresh to check progress.'**
  String get triageWait;

  /// No description provided for @triageInterrupted.
  ///
  /// In en, this message translates to:
  /// **'Qualification interrupted'**
  String get triageInterrupted;

  /// No description provided for @triageUncertain.
  ///
  /// In en, this message translates to:
  /// **'Request outcome unknown'**
  String get triageUncertain;

  /// No description provided for @triageAuthorization.
  ///
  /// In en, this message translates to:
  /// **'Authorization required'**
  String get triageAuthorization;

  /// No description provided for @triageUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Assistance unavailable'**
  String get triageUnavailable;

  /// No description provided for @triageServiceAdvice.
  ///
  /// In en, this message translates to:
  /// **'Check service availability, configuration and authorization before resuming qualification.'**
  String get triageServiceAdvice;

  /// No description provided for @triageUncertainAdvice.
  ///
  /// In en, this message translates to:
  /// **'Check whether the service received this request before considering another attempt.'**
  String get triageUncertainAdvice;

  /// No description provided for @reviewThreshold.
  ///
  /// In en, this message translates to:
  /// **'AI review threshold (0–1)'**
  String get reviewThreshold;

  /// No description provided for @reviewModelConfidence.
  ///
  /// In en, this message translates to:
  /// **'AI confidence (model estimate, not verified accuracy)'**
  String get reviewModelConfidence;

  /// No description provided for @reviewLowConfidence.
  ///
  /// In en, this message translates to:
  /// **'Review required · AI confidence below threshold'**
  String get reviewLowConfidence;

  /// No description provided for @reviewMissingConfidence.
  ///
  /// In en, this message translates to:
  /// **'Review required · AI confidence missing or invalid'**
  String get reviewMissingConfidence;

  /// No description provided for @triageInsufficient.
  ///
  /// In en, this message translates to:
  /// **'Insufficient information'**
  String get triageInsufficient;

  /// No description provided for @triageStructure.
  ///
  /// In en, this message translates to:
  /// **'Structure requires review'**
  String get triageStructure;

  /// No description provided for @triageCompare.
  ///
  /// In en, this message translates to:
  /// **'Compare the name and description with the business definitions. Ask the provider owner to clarify which meaning is intended and correct the declaration at its source.'**
  String get triageCompare;

  /// No description provided for @publishedMeaning.
  ///
  /// In en, this message translates to:
  /// **'Confirmed meaning'**
  String get publishedMeaning;

  /// No description provided for @publishedConfirmed.
  ///
  /// In en, this message translates to:
  /// **'A reviewer confirmed the proposal for this mapping.'**
  String get publishedConfirmed;

  /// No description provided for @reviewSource.
  ///
  /// In en, this message translates to:
  /// **'Match source'**
  String get reviewSource;

  /// No description provided for @reviewAutomatic.
  ///
  /// In en, this message translates to:
  /// **'Automatic match'**
  String get reviewAutomatic;

  /// No description provided for @reviewAssisted.
  ///
  /// In en, this message translates to:
  /// **'AI-assisted match'**
  String get reviewAssisted;

  /// No description provided for @reviewMixed.
  ///
  /// In en, this message translates to:
  /// **'Mixed'**
  String get reviewMixed;

  /// No description provided for @reviewDeclaration.
  ///
  /// In en, this message translates to:
  /// **'Provider declaration'**
  String get reviewDeclaration;

  /// No description provided for @reviewUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Unavailable'**
  String get reviewUnavailable;

  /// No description provided for @reviewAll.
  ///
  /// In en, this message translates to:
  /// **'All match sources'**
  String get reviewAll;

  /// No description provided for @reviewTotal.
  ///
  /// In en, this message translates to:
  /// **'{count, plural, =1{1 association} other{{count} associations}}'**
  String reviewTotal(int count);

  /// No description provided for @reviewStatus.
  ///
  /// In en, this message translates to:
  /// **'Awaiting review'**
  String get reviewStatus;

  /// No description provided for @reviewNotice.
  ///
  /// In en, this message translates to:
  /// **'{count, plural, =1{1 AI-assisted association} other{{count} AI-assisted associations}} in this revision. Check the suggested meanings against the provider’s declaration.'**
  String reviewNotice(int count);

  /// No description provided for @reviewDescription.
  ///
  /// In en, this message translates to:
  /// **'Provider description'**
  String get reviewDescription;

  /// No description provided for @reviewDefinition.
  ///
  /// In en, this message translates to:
  /// **'Business definition'**
  String get reviewDefinition;

  /// No description provided for @reviewWhy.
  ///
  /// In en, this message translates to:
  /// **'Why this meaning?'**
  String get reviewWhy;

  /// No description provided for @reviewSuggestion.
  ///
  /// In en, this message translates to:
  /// **'AI-generated suggestion'**
  String get reviewSuggestion;

  /// No description provided for @reviewOther.
  ///
  /// In en, this message translates to:
  /// **'Other possible meanings'**
  String get reviewOther;

  /// No description provided for @reviewEdition.
  ///
  /// In en, this message translates to:
  /// **'Ontology edition'**
  String get reviewEdition;

  /// No description provided for @reviewIdentity.
  ///
  /// In en, this message translates to:
  /// **'Canonical identity'**
  String get reviewIdentity;

  /// No description provided for @reviewModel.
  ///
  /// In en, this message translates to:
  /// **'Returned model'**
  String get reviewModel;

  /// No description provided for @reviewPass.
  ///
  /// In en, this message translates to:
  /// **'Classification pass'**
  String get reviewPass;

  /// No description provided for @reviewCapability.
  ///
  /// In en, this message translates to:
  /// **'Capability'**
  String get reviewCapability;

  /// No description provided for @reviewPublished.
  ///
  /// In en, this message translates to:
  /// **'Published'**
  String get reviewPublished;

  /// No description provided for @reviewSame.
  ///
  /// In en, this message translates to:
  /// **'Same meaning'**
  String get reviewSame;

  /// No description provided for @reviewSourceChanged.
  ///
  /// In en, this message translates to:
  /// **'Match source changed'**
  String get reviewSourceChanged;

  /// No description provided for @reviewDescriptionChanged.
  ///
  /// In en, this message translates to:
  /// **'Description changed'**
  String get reviewDescriptionChanged;

  /// No description provided for @reviewEditionChanged.
  ///
  /// In en, this message translates to:
  /// **'Edition changed'**
  String get reviewEditionChanged;

  /// No description provided for @reviewChanged.
  ///
  /// In en, this message translates to:
  /// **'Changed'**
  String get reviewChanged;

  /// No description provided for @reviewLocked.
  ///
  /// In en, this message translates to:
  /// **'AI-assisted confirmation is unavailable.'**
  String get reviewLocked;

  /// No description provided for @reviewEvidence.
  ///
  /// In en, this message translates to:
  /// **'Review details'**
  String get reviewEvidence;

  /// No description provided for @reviewPolicy.
  ///
  /// In en, this message translates to:
  /// **'Matching policy'**
  String get reviewPolicy;

  /// No description provided for @reviewRevision.
  ///
  /// In en, this message translates to:
  /// **'Qualification revision'**
  String get reviewRevision;

  /// No description provided for @reviewDigest.
  ///
  /// In en, this message translates to:
  /// **'Association digest'**
  String get reviewDigest;

  /// No description provided for @reviewConfirm.
  ///
  /// In en, this message translates to:
  /// **'Confirm entire proposal?'**
  String get reviewConfirm;

  /// No description provided for @reviewReject.
  ///
  /// In en, this message translates to:
  /// **'Reject proposal?'**
  String get reviewReject;

  /// No description provided for @reviewExpired.
  ///
  /// In en, this message translates to:
  /// **'Inspection expired or incomplete. Reopen the registration to review it again.'**
  String get reviewExpired;

  /// No description provided for @reviewNumber.
  ///
  /// In en, this message translates to:
  /// **'Number'**
  String get reviewNumber;

  /// No description provided for @reviewRequested.
  ///
  /// In en, this message translates to:
  /// **'Requested model'**
  String get reviewRequested;

  /// No description provided for @reviewScope.
  ///
  /// In en, this message translates to:
  /// **'Validation applies to the complete registration.'**
  String get reviewScope;

  /// No description provided for @reviewAutomaticWhy.
  ///
  /// In en, this message translates to:
  /// **'Automatic text match. No individual explanation available.'**
  String get reviewAutomaticWhy;

  /// No description provided for @reviewNone.
  ///
  /// In en, this message translates to:
  /// **'None'**
  String get reviewNone;

  /// No description provided for @reviewDate.
  ///
  /// In en, this message translates to:
  /// **'Registration date'**
  String get reviewDate;

  /// No description provided for @reviewResult.
  ///
  /// In en, this message translates to:
  /// **'Result'**
  String get reviewResult;

  /// No description provided for @aiAdministration.
  ///
  /// In en, this message translates to:
  /// **'Artificial Intelligence'**
  String get aiAdministration;

  /// No description provided for @aiProvidersTab.
  ///
  /// In en, this message translates to:
  /// **'Providers'**
  String get aiProvidersTab;

  /// No description provided for @aiUsageTab.
  ///
  /// In en, this message translates to:
  /// **'Usage'**
  String get aiUsageTab;

  /// No description provided for @aiActivationNote.
  ///
  /// In en, this message translates to:
  /// **'Activation selects a provider. Approve registration data sharing separately in Usage.'**
  String get aiActivationNote;

  /// No description provided for @aiAssistance.
  ///
  /// In en, this message translates to:
  /// **'AI assistance'**
  String get aiAssistance;

  /// No description provided for @aiMatching.
  ///
  /// In en, this message translates to:
  /// **'Assist with registration'**
  String get aiMatching;

  /// No description provided for @aiMatchingHelp.
  ///
  /// In en, this message translates to:
  /// **'Karabakom matches automatically first. With approval, AI can help with unresolved business meanings.'**
  String get aiMatchingHelp;

  /// No description provided for @aiSharing.
  ///
  /// In en, this message translates to:
  /// **'Data sharing'**
  String get aiSharing;

  /// No description provided for @aiPermission.
  ///
  /// In en, this message translates to:
  /// **'Allow sharing with this provider'**
  String get aiPermission;

  /// No description provided for @aiProjection.
  ///
  /// In en, this message translates to:
  /// **'Semantic metadata v2 includes operation names, summaries and descriptions, field names, titles, descriptions, types, formats, parent names, roles, scalar output flags and eligible shortlisted definitions from standard ontologies and the Enterprise Catalog. Candidates may include names, labels, synonyms, business definitions, capability and property descriptions and semantic types. Credentials, examples, schemas, runtime values, internal IDs, full catalogs, graphs and complete payloads are excluded.'**
  String get aiProjection;

  /// No description provided for @aiFuture.
  ///
  /// In en, this message translates to:
  /// **'Allow automatic sharing with this provider and model for future eligible registrations from all installed sources, including eligible Enterprise Catalog definitions. Switching or deactivating the provider clears permission.'**
  String get aiFuture;

  /// No description provided for @aiExcluded.
  ///
  /// In en, this message translates to:
  /// **'Text checks can miss confidential information. Revoking permission cannot recall data already sent.'**
  String get aiExcluded;

  /// No description provided for @aiResponsibility.
  ///
  /// In en, this message translates to:
  /// **'Confirm that eligible registration text may leave this installation and that the recipient account, retention, training, residency and subprocessors are acceptable. Revoke permission if these change.'**
  String get aiResponsibility;

  /// No description provided for @aiWhatShared.
  ///
  /// In en, this message translates to:
  /// **'What data is shared?'**
  String get aiWhatShared;

  /// No description provided for @aiTransportLimit.
  ///
  /// In en, this message translates to:
  /// **'Transport connections · 10 maximum across the server'**
  String get aiTransportLimit;

  /// No description provided for @aiConfirmSharing.
  ///
  /// In en, this message translates to:
  /// **'Allow future sharing?'**
  String get aiConfirmSharing;

  /// No description provided for @aiAgree.
  ///
  /// In en, this message translates to:
  /// **'I agree'**
  String get aiAgree;

  /// No description provided for @triageRestricted.
  ///
  /// In en, this message translates to:
  /// **'Sharing blocked. Check names, descriptions and catalog eligibility or resolve locally.'**
  String get triageRestricted;

  /// No description provided for @aiLimits.
  ///
  /// In en, this message translates to:
  /// **'Processing limits'**
  String get aiLimits;

  /// No description provided for @aiConcurrency.
  ///
  /// In en, this message translates to:
  /// **'Concurrent AI requests'**
  String get aiConcurrency;

  /// No description provided for @aiQueue.
  ///
  /// In en, this message translates to:
  /// **'Pending jobs'**
  String get aiQueue;

  /// No description provided for @aiAdvanced.
  ///
  /// In en, this message translates to:
  /// **'Advanced settings'**
  String get aiAdvanced;

  /// No description provided for @aiDeadline.
  ///
  /// In en, this message translates to:
  /// **'Whole job including wait (seconds)'**
  String get aiDeadline;

  /// No description provided for @aiShortlist.
  ///
  /// In en, this message translates to:
  /// **'Candidates per target'**
  String get aiShortlist;

  /// No description provided for @aiTokens.
  ///
  /// In en, this message translates to:
  /// **'Output tokens per call'**
  String get aiTokens;

  /// No description provided for @aiRetries.
  ///
  /// In en, this message translates to:
  /// **'Local capacity retries'**
  String get aiRetries;

  /// No description provided for @aiDisabledStatus.
  ///
  /// In en, this message translates to:
  /// **'Disabled'**
  String get aiDisabledStatus;

  /// No description provided for @aiMissingProvider.
  ///
  /// In en, this message translates to:
  /// **'No active provider'**
  String get aiMissingProvider;

  /// No description provided for @aiApprovalNeeded.
  ///
  /// In en, this message translates to:
  /// **'Data sharing approval required'**
  String get aiApprovalNeeded;

  /// No description provided for @aiIncomplete.
  ///
  /// In en, this message translates to:
  /// **'Configuration incomplete'**
  String get aiIncomplete;

  /// No description provided for @aiReadyStatus.
  ///
  /// In en, this message translates to:
  /// **'Ready'**
  String get aiReadyStatus;

  /// No description provided for @aiUnavailableStatus.
  ///
  /// In en, this message translates to:
  /// **'Production assistance locked'**
  String get aiUnavailableStatus;

  /// No description provided for @aiLockedStatus.
  ///
  /// In en, this message translates to:
  /// **'Saved settings cannot start AI requests while production is locked.'**
  String get aiLockedStatus;

  /// No description provided for @aiSelectProvider.
  ///
  /// In en, this message translates to:
  /// **'Activate a configuration in Providers.'**
  String get aiSelectProvider;

  /// No description provided for @aiBlockedProvider.
  ///
  /// In en, this message translates to:
  /// **'Check the active configuration and its network permissions in Providers.'**
  String get aiBlockedProvider;

  /// No description provided for @aiNeedConsent.
  ///
  /// In en, this message translates to:
  /// **'Review the destination and approve sharing separately.'**
  String get aiNeedConsent;

  /// No description provided for @aiSavedStatus.
  ///
  /// In en, this message translates to:
  /// **'Saved status'**
  String get aiSavedStatus;

  /// No description provided for @aiSavedUsage.
  ///
  /// In en, this message translates to:
  /// **'Usage settings saved.'**
  String get aiSavedUsage;

  /// No description provided for @aiStaleUsage.
  ///
  /// In en, this message translates to:
  /// **'Configuration changed. Your draft was not applied. Reload to review the latest provider and settings before deciding again.'**
  String get aiStaleUsage;

  /// No description provided for @aiUnknownUsage.
  ///
  /// In en, this message translates to:
  /// **'Save outcome uncertain. Reload and verify the saved settings before trying again.'**
  String get aiUnknownUsage;

  /// No description provided for @aiRetryUsage.
  ///
  /// In en, this message translates to:
  /// **'Could not load settings. Reload to try again.'**
  String get aiRetryUsage;

  /// No description provided for @aiInvalidUsage.
  ///
  /// In en, this message translates to:
  /// **'Settings rejected. Check the limits and sharing permission.'**
  String get aiInvalidUsage;

  /// No description provided for @aiSaveUsage.
  ///
  /// In en, this message translates to:
  /// **'Save'**
  String get aiSaveUsage;

  /// No description provided for @aiDraftUsage.
  ///
  /// In en, this message translates to:
  /// **'Unsaved changes'**
  String get aiDraftUsage;

  /// No description provided for @aiRangeError.
  ///
  /// In en, this message translates to:
  /// **'Outside the allowed range'**
  String get aiRangeError;

  /// No description provided for @aiCurrentDestination.
  ///
  /// In en, this message translates to:
  /// **'Active destination'**
  String get aiCurrentDestination;

  /// No description provided for @aiChanges.
  ///
  /// In en, this message translates to:
  /// **'Changed since last load'**
  String get aiChanges;

  /// No description provided for @aiLastKnown.
  ///
  /// In en, this message translates to:
  /// **'Last known status'**
  String get aiLastKnown;

  /// No description provided for @aiUpdatedUsage.
  ///
  /// In en, this message translates to:
  /// **'Latest settings loaded. Review before making changes.'**
  String get aiUpdatedUsage;

  /// No description provided for @offManual.
  ///
  /// In en, this message translates to:
  /// **'Manual correction'**
  String get offManual;

  /// No description provided for @offIndependent.
  ///
  /// In en, this message translates to:
  /// **'Manual corrections require confirmation by an independent reviewer.'**
  String get offIndependent;

  /// No description provided for @offChanged.
  ///
  /// In en, this message translates to:
  /// **'The record has changed or is unavailable. Refresh and check the latest receipt.'**
  String get offChanged;

  /// No description provided for @offAutomatic.
  ///
  /// In en, this message translates to:
  /// **'Automatic approvals'**
  String get offAutomatic;

  /// No description provided for @offPolicyInfo.
  ///
  /// In en, this message translates to:
  /// **'Allow eligible deterministic proposals to proceed automatically. Leave off for human review.'**
  String get offPolicyInfo;

  /// No description provided for @offLocked.
  ///
  /// In en, this message translates to:
  /// **'AI assistance is disabled for this release.'**
  String get offLocked;

  /// No description provided for @offPolicyWarning.
  ///
  /// In en, this message translates to:
  /// **'Saving will enable automatic approval for eligible new proposals.'**
  String get offPolicyWarning;

  /// No description provided for @offMode.
  ///
  /// In en, this message translates to:
  /// **'Approval method'**
  String get offMode;

  /// No description provided for @offReceipt.
  ///
  /// In en, this message translates to:
  /// **'Recorded assessment'**
  String get offReceipt;

  /// No description provided for @offReady.
  ///
  /// In en, this message translates to:
  /// **'Ready for review'**
  String get offReady;

  /// No description provided for @offReview.
  ///
  /// In en, this message translates to:
  /// **'Review offerings'**
  String get offReview;

  /// No description provided for @offFailed.
  ///
  /// In en, this message translates to:
  /// **'Could not verify the outcome. Refresh before trying again.'**
  String get offFailed;

  /// No description provided for @offRetired.
  ///
  /// In en, this message translates to:
  /// **'Retired correction'**
  String get offRetired;

  /// No description provided for @offReason.
  ///
  /// In en, this message translates to:
  /// **'Reason for the decision'**
  String get offReason;

  /// No description provided for @offRequest.
  ///
  /// In en, this message translates to:
  /// **'Request resubmission'**
  String get offRequest;

  /// No description provided for @offReassess.
  ///
  /// In en, this message translates to:
  /// **'Reassess'**
  String get offReassess;

  /// No description provided for @offOverride.
  ///
  /// In en, this message translates to:
  /// **'Save correction'**
  String get offOverride;

  /// No description provided for @offRetire.
  ///
  /// In en, this message translates to:
  /// **'Retire correction'**
  String get offRetire;

  /// No description provided for @offConcept.
  ///
  /// In en, this message translates to:
  /// **'Enterprise concept IRI'**
  String get offConcept;

  /// No description provided for @offEvidence.
  ///
  /// In en, this message translates to:
  /// **'These results describe the original assessment. Check publication history for the active version.'**
  String get offEvidence;

  /// No description provided for @offReused.
  ///
  /// In en, this message translates to:
  /// **'Reused assessment'**
  String get offReused;

  /// No description provided for @offConflict.
  ///
  /// In en, this message translates to:
  /// **'The submitted meaning conflicts with a manual correction.'**
  String get offConflict;

  /// No description provided for @offSynonyms.
  ///
  /// In en, this message translates to:
  /// **'Enterprise synonyms'**
  String get offSynonyms;

  /// No description provided for @offAdd.
  ///
  /// In en, this message translates to:
  /// **'Synonym to add'**
  String get offAdd;

  /// No description provided for @offRemove.
  ///
  /// In en, this message translates to:
  /// **'Synonym to remove'**
  String get offRemove;

  /// No description provided for @offImpact.
  ///
  /// In en, this message translates to:
  /// **'Estimated impact on retained selectors. Reassess affected offerings after saving.'**
  String get offImpact;

  /// No description provided for @offExamined.
  ///
  /// In en, this message translates to:
  /// **'Examined'**
  String get offExamined;

  /// No description provided for @offUnmatched.
  ///
  /// In en, this message translates to:
  /// **'Previously unmatched'**
  String get offUnmatched;

  /// No description provided for @offResolved.
  ///
  /// In en, this message translates to:
  /// **'Newly resolved'**
  String get offResolved;

  /// No description provided for @offPreview.
  ///
  /// In en, this message translates to:
  /// **'Preview impact'**
  String get offPreview;

  /// No description provided for @offApply.
  ///
  /// In en, this message translates to:
  /// **'Apply reviewed change'**
  String get offApply;

  /// No description provided for @uxFind.
  ///
  /// In en, this message translates to:
  /// **'Search concepts by name or description'**
  String get uxFind;

  /// No description provided for @uxSearch.
  ///
  /// In en, this message translates to:
  /// **'Search'**
  String get uxSearch;

  /// No description provided for @uxMore.
  ///
  /// In en, this message translates to:
  /// **'Showing 20 results. Refine your search.'**
  String get uxMore;

  /// No description provided for @uxEmpty.
  ///
  /// In en, this message translates to:
  /// **'No compatible concepts available for this search.'**
  String get uxEmpty;

  /// No description provided for @uxReason.
  ///
  /// In en, this message translates to:
  /// **'Enter a reason for the decision above to continue.'**
  String get uxReason;

  /// No description provided for @uxSelect.
  ///
  /// In en, this message translates to:
  /// **'Select a result to propose a correction.'**
  String get uxSelect;

  /// No description provided for @uxGuide.
  ///
  /// In en, this message translates to:
  /// **'Check the affected field or capability. Correct its meaning or ask the provider owner to resubmit.'**
  String get uxGuide;

  /// No description provided for @uxItem.
  ///
  /// In en, this message translates to:
  /// **'Offering'**
  String get uxItem;

  /// No description provided for @uxCurrent.
  ///
  /// In en, this message translates to:
  /// **'Current manual correction'**
  String get uxCurrent;

  /// No description provided for @uxProposed.
  ///
  /// In en, this message translates to:
  /// **'Proposed meaning'**
  String get uxProposed;

  /// No description provided for @uxCapability.
  ///
  /// In en, this message translates to:
  /// **'Capability'**
  String get uxCapability;

  /// No description provided for @uxParameter.
  ///
  /// In en, this message translates to:
  /// **'Parameter'**
  String get uxParameter;

  /// No description provided for @uxField.
  ///
  /// In en, this message translates to:
  /// **'Field'**
  String get uxField;

  /// No description provided for @uxTwo.
  ///
  /// In en, this message translates to:
  /// **'Enter at least two characters.'**
  String get uxTwo;

  /// No description provided for @grantCount.
  ///
  /// In en, this message translates to:
  /// **'Unique resources'**
  String get grantCount;

  /// No description provided for @grantVerify.
  ///
  /// In en, this message translates to:
  /// **'Save could not be verified. Reload the user and compare assignments before retrying.'**
  String get grantVerify;

  /// No description provided for @grantHint.
  ///
  /// In en, this message translates to:
  /// **'Semantic Reviewer reviews mappings. Registry approval requires registry:approve, included in Semantic Steward. Check all permissions before assigning a role.'**
  String get grantHint;

  /// No description provided for @grantPreview.
  ///
  /// In en, this message translates to:
  /// **'Assigned operations in this draft'**
  String get grantPreview;

  /// No description provided for @grantScope.
  ///
  /// In en, this message translates to:
  /// **'Access also depends on the active account and signed token scopes.'**
  String get grantScope;

  /// No description provided for @grantEmpty.
  ///
  /// In en, this message translates to:
  /// **'No current providers match this view.'**
  String get grantEmpty;

  /// No description provided for @grantNone.
  ///
  /// In en, this message translates to:
  /// **'No assigned operations'**
  String get grantNone;

  /// No description provided for @grantDuplicates.
  ///
  /// In en, this message translates to:
  /// **'Repeated entries are counted and saved once.'**
  String get grantDuplicates;

  /// No description provided for @bootChecks.
  ///
  /// In en, this message translates to:
  /// **'MCP startup prerequisites'**
  String get bootChecks;

  /// No description provided for @bootReady.
  ///
  /// In en, this message translates to:
  /// **'Runtime, discovery and TDB2 are configured. Initialize a new store offline before starting the server.'**
  String get bootReady;

  /// No description provided for @bootMissing.
  ///
  /// In en, this message translates to:
  /// **'Before activation, configure the missing services in the installation YAML and stage the candidate again.'**
  String get bootMissing;

  /// No description provided for @bootStorage.
  ///
  /// In en, this message translates to:
  /// **'TDB2 persistence'**
  String get bootStorage;

  /// No description provided for @bootDiscovery.
  ///
  /// In en, this message translates to:
  /// **'Discovery service'**
  String get bootDiscovery;

  /// No description provided for @bootHost.
  ///
  /// In en, this message translates to:
  /// **'Discovery test blocked for'**
  String get bootHost;

  /// No description provided for @bootToken.
  ///
  /// In en, this message translates to:
  /// **'The metadata test blocks loopback addresses even on the allowlist. Sign-in and token acceptance remain unverified.'**
  String get bootToken;

  /// No description provided for @bootFile.
  ///
  /// In en, this message translates to:
  /// **'Server filename only, for example public-keys.json. Do not enter a Windows path or URL.'**
  String get bootFile;

  /// No description provided for @bootPath.
  ///
  /// In en, this message translates to:
  /// **'Enter a filename such as public-keys.json without a folder or URL.'**
  String get bootPath;

  /// No description provided for @ontTitle.
  ///
  /// In en, this message translates to:
  /// **'Ontologies'**
  String get ontTitle;

  /// No description provided for @ontIntro.
  ///
  /// In en, this message translates to:
  /// **'Manage installed editions and their dependencies.'**
  String get ontIntro;

  /// No description provided for @ontImport.
  ///
  /// In en, this message translates to:
  /// **'Import ontology'**
  String get ontImport;

  /// No description provided for @ontName.
  ///
  /// In en, this message translates to:
  /// **'Name'**
  String get ontName;

  /// No description provided for @ontType.
  ///
  /// In en, this message translates to:
  /// **'Type'**
  String get ontType;

  /// No description provided for @ontVersion.
  ///
  /// In en, this message translates to:
  /// **'Version'**
  String get ontVersion;

  /// No description provided for @ontState.
  ///
  /// In en, this message translates to:
  /// **'Status'**
  String get ontState;

  /// No description provided for @ontAll.
  ///
  /// In en, this message translates to:
  /// **'All'**
  String get ontAll;

  /// No description provided for @ontAvailable.
  ///
  /// In en, this message translates to:
  /// **'Available'**
  String get ontAvailable;

  /// No description provided for @ontInstalled.
  ///
  /// In en, this message translates to:
  /// **'Installed'**
  String get ontInstalled;

  /// No description provided for @ontActive.
  ///
  /// In en, this message translates to:
  /// **'Active'**
  String get ontActive;

  /// No description provided for @ontRetired.
  ///
  /// In en, this message translates to:
  /// **'Retired'**
  String get ontRetired;

  /// No description provided for @ontAvailableOne.
  ///
  /// In en, this message translates to:
  /// **'Available'**
  String get ontAvailableOne;

  /// No description provided for @ontInstalledOne.
  ///
  /// In en, this message translates to:
  /// **'Installed'**
  String get ontInstalledOne;

  /// No description provided for @ontActiveOne.
  ///
  /// In en, this message translates to:
  /// **'Active'**
  String get ontActiveOne;

  /// No description provided for @ontRetiredOne.
  ///
  /// In en, this message translates to:
  /// **'Retired'**
  String get ontRetiredOne;

  /// No description provided for @ontAllTypes.
  ///
  /// In en, this message translates to:
  /// **'All types'**
  String get ontAllTypes;

  /// No description provided for @ontPackaged.
  ///
  /// In en, this message translates to:
  /// **'Packaged'**
  String get ontPackaged;

  /// No description provided for @ontCustomer.
  ///
  /// In en, this message translates to:
  /// **'Customer'**
  String get ontCustomer;

  /// No description provided for @ontSearch.
  ///
  /// In en, this message translates to:
  /// **'Search by name or version'**
  String get ontSearch;

  /// No description provided for @ontClear.
  ///
  /// In en, this message translates to:
  /// **'Clear filters'**
  String get ontClear;

  /// No description provided for @ontRefresh.
  ///
  /// In en, this message translates to:
  /// **'Refresh'**
  String get ontRefresh;

  /// No description provided for @ontEmpty.
  ///
  /// In en, this message translates to:
  /// **'No editions match these filters.'**
  String get ontEmpty;

  /// No description provided for @ontPrevious.
  ///
  /// In en, this message translates to:
  /// **'Previous page'**
  String get ontPrevious;

  /// No description provided for @ontNext.
  ///
  /// In en, this message translates to:
  /// **'Next page'**
  String get ontNext;

  /// No description provided for @ontDetails.
  ///
  /// In en, this message translates to:
  /// **'Edition details'**
  String get ontDetails;

  /// No description provided for @ontProtected.
  ///
  /// In en, this message translates to:
  /// **'Native is always active.'**
  String get ontProtected;

  /// No description provided for @ontBaseline.
  ///
  /// In en, this message translates to:
  /// **'Managed by the installation configuration.'**
  String get ontBaseline;

  /// No description provided for @ontLicense.
  ///
  /// In en, this message translates to:
  /// **'License'**
  String get ontLicense;

  /// No description provided for @ontDependencies.
  ///
  /// In en, this message translates to:
  /// **'Dependencies'**
  String get ontDependencies;

  /// No description provided for @ontDependents.
  ///
  /// In en, this message translates to:
  /// **'Active dependents'**
  String get ontDependents;

  /// No description provided for @ontTechnical.
  ///
  /// In en, this message translates to:
  /// **'Technical details'**
  String get ontTechnical;

  /// No description provided for @ontNone.
  ///
  /// In en, this message translates to:
  /// **'None'**
  String get ontNone;

  /// No description provided for @ontHistory.
  ///
  /// In en, this message translates to:
  /// **'History'**
  String get ontHistory;

  /// No description provided for @ontInstalls.
  ///
  /// In en, this message translates to:
  /// **'Installations'**
  String get ontInstalls;

  /// No description provided for @ontEvents.
  ///
  /// In en, this message translates to:
  /// **'Lifecycle'**
  String get ontEvents;

  /// No description provided for @ontNoHistory.
  ///
  /// In en, this message translates to:
  /// **'No events recorded.'**
  String get ontNoHistory;

  /// No description provided for @ontReason.
  ///
  /// In en, this message translates to:
  /// **'Reason for change'**
  String get ontReason;

  /// No description provided for @ontPlan.
  ///
  /// In en, this message translates to:
  /// **'Review change'**
  String get ontPlan;

  /// No description provided for @ontInstall.
  ///
  /// In en, this message translates to:
  /// **'Install'**
  String get ontInstall;

  /// No description provided for @ontActivate.
  ///
  /// In en, this message translates to:
  /// **'Activate'**
  String get ontActivate;

  /// No description provided for @ontDeactivate.
  ///
  /// In en, this message translates to:
  /// **'Deactivate'**
  String get ontDeactivate;

  /// No description provided for @ontUpgrade.
  ///
  /// In en, this message translates to:
  /// **'Upgrade'**
  String get ontUpgrade;

  /// No description provided for @ontRetire.
  ///
  /// In en, this message translates to:
  /// **'Retire'**
  String get ontRetire;

  /// No description provided for @ontApply.
  ///
  /// In en, this message translates to:
  /// **'Confirm change'**
  String get ontApply;

  /// No description provided for @ontCancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get ontCancel;

  /// No description provided for @ontClose.
  ///
  /// In en, this message translates to:
  /// **'Close'**
  String get ontClose;

  /// No description provided for @ontReview.
  ///
  /// In en, this message translates to:
  /// **'Review installation'**
  String get ontReview;

  /// No description provided for @ontInactive.
  ///
  /// In en, this message translates to:
  /// **'Installation keeps the edition inactive. Activation is a separate step.'**
  String get ontInactive;

  /// No description provided for @ontPending.
  ///
  /// In en, this message translates to:
  /// **'Waiting for restart'**
  String get ontPending;

  /// No description provided for @ontRestart.
  ///
  /// In en, this message translates to:
  /// **'Changes take effect only after a verified restart. The current composition stays active until then.'**
  String get ontRestart;

  /// No description provided for @ontRetireWarning.
  ///
  /// In en, this message translates to:
  /// **'Retirement is immediate and irreversible. The original source and history are retained.'**
  String get ontRetireWarning;

  /// No description provided for @ontReplaces.
  ///
  /// In en, this message translates to:
  /// **'Replaces and retires'**
  String get ontReplaces;

  /// No description provided for @ontAdditional.
  ///
  /// In en, this message translates to:
  /// **'Also activate'**
  String get ontAdditional;

  /// No description provided for @ontConsent.
  ///
  /// In en, this message translates to:
  /// **'I approve the listed dependencies and any additional activations.'**
  String get ontConsent;

  /// No description provided for @ontCancelPending.
  ///
  /// In en, this message translates to:
  /// **'Cancel pending change'**
  String get ontCancelPending;

  /// No description provided for @ontKeep.
  ///
  /// In en, this message translates to:
  /// **'Keep change'**
  String get ontKeep;

  /// No description provided for @ontApplied.
  ///
  /// In en, this message translates to:
  /// **'Applied'**
  String get ontApplied;

  /// No description provided for @ontCancelled.
  ///
  /// In en, this message translates to:
  /// **'Cancelled'**
  String get ontCancelled;

  /// No description provided for @ontRejected.
  ///
  /// In en, this message translates to:
  /// **'Rejected'**
  String get ontRejected;

  /// No description provided for @ontSaved.
  ///
  /// In en, this message translates to:
  /// **'Decision recorded. Check the inventory for the effective state.'**
  String get ontSaved;

  /// No description provided for @ontChoose.
  ///
  /// In en, this message translates to:
  /// **'Choose file'**
  String get ontChoose;

  /// No description provided for @ontFileHelp.
  ///
  /// In en, this message translates to:
  /// **'Select one UTF-8 N-Triples file (.nt), up to 128 KiB and 2,048 triples. Preview sends it to your Karabakom server for validation.'**
  String get ontFileHelp;

  /// No description provided for @ontFileError.
  ///
  /// In en, this message translates to:
  /// **'Choose a valid UTF-8 .nt file up to 128 KiB.'**
  String get ontFileError;

  /// No description provided for @ontAscii.
  ///
  /// In en, this message translates to:
  /// **'Use a short name and license identifier in ASCII.'**
  String get ontAscii;

  /// No description provided for @ontLanguage.
  ///
  /// In en, this message translates to:
  /// **'Source language'**
  String get ontLanguage;

  /// No description provided for @ontTagged.
  ///
  /// In en, this message translates to:
  /// **'Use language tags only'**
  String get ontTagged;

  /// No description provided for @ontEnglish.
  ///
  /// In en, this message translates to:
  /// **'Untagged labels are English'**
  String get ontEnglish;

  /// No description provided for @ontTags.
  ///
  /// In en, this message translates to:
  /// **'Explicit tags are preserved. Other languages are excluded from English-3.'**
  String get ontTags;

  /// No description provided for @ontExplicit.
  ///
  /// In en, this message translates to:
  /// **'English'**
  String get ontExplicit;

  /// No description provided for @ontUntagged.
  ///
  /// In en, this message translates to:
  /// **'Untagged'**
  String get ontUntagged;

  /// No description provided for @ontOther.
  ///
  /// In en, this message translates to:
  /// **'Other languages'**
  String get ontOther;

  /// No description provided for @ontRights.
  ///
  /// In en, this message translates to:
  /// **'I confirm namespace ownership and permission to store this ontology.'**
  String get ontRights;

  /// No description provided for @ontEnglishConsent.
  ///
  /// In en, this message translates to:
  /// **'I verified that all untagged labels are English.'**
  String get ontEnglishConsent;

  /// No description provided for @ontLanguageRequired.
  ///
  /// In en, this message translates to:
  /// **'Review the untagged labels. Declare English only if every untagged label is English, then preview again.'**
  String get ontLanguageRequired;

  /// No description provided for @ontPreview.
  ///
  /// In en, this message translates to:
  /// **'Preview'**
  String get ontPreview;

  /// No description provided for @ontSemantics.
  ///
  /// In en, this message translates to:
  /// **'Semantic preview'**
  String get ontSemantics;

  /// No description provided for @ontConcepts.
  ///
  /// In en, this message translates to:
  /// **'Concepts'**
  String get ontConcepts;

  /// No description provided for @ontShared.
  ///
  /// In en, this message translates to:
  /// **'Shared labels'**
  String get ontShared;

  /// No description provided for @ontProbe.
  ///
  /// In en, this message translates to:
  /// **'Test matching'**
  String get ontProbe;

  /// No description provided for @ontQuery.
  ///
  /// In en, this message translates to:
  /// **'Name to match'**
  String get ontQuery;

  /// No description provided for @ontDescription.
  ///
  /// In en, this message translates to:
  /// **'Independent description (optional)'**
  String get ontDescription;

  /// No description provided for @ontSchema.
  ///
  /// In en, this message translates to:
  /// **'Schema'**
  String get ontSchema;

  /// No description provided for @ontProperty.
  ///
  /// In en, this message translates to:
  /// **'Property'**
  String get ontProperty;

  /// No description provided for @ontMatch.
  ///
  /// In en, this message translates to:
  /// **'Evaluate'**
  String get ontMatch;

  /// No description provided for @ontStrong.
  ///
  /// In en, this message translates to:
  /// **'Strong evidence'**
  String get ontStrong;

  /// No description provided for @ontAmbiguous.
  ///
  /// In en, this message translates to:
  /// **'Ambiguous'**
  String get ontAmbiguous;

  /// No description provided for @ontUnmatched.
  ///
  /// In en, this message translates to:
  /// **'No match'**
  String get ontUnmatched;

  /// No description provided for @ontScope.
  ///
  /// In en, this message translates to:
  /// **'Private English-3 preview. No publication or changes to discovery.'**
  String get ontScope;

  /// No description provided for @ontEvidence.
  ///
  /// In en, this message translates to:
  /// **'Admitted evidence'**
  String get ontEvidence;

  /// No description provided for @ontReviewRequired.
  ///
  /// In en, this message translates to:
  /// **'Review required'**
  String get ontReviewRequired;

  /// No description provided for @ontNoTerms.
  ///
  /// In en, this message translates to:
  /// **'No eligible concepts in this edition.'**
  String get ontNoTerms;

  /// No description provided for @ontUnavailable.
  ///
  /// In en, this message translates to:
  /// **'Unable to complete the request. Refresh the inventory and check history before retrying.'**
  String get ontUnavailable;

  /// No description provided for @ontStale.
  ///
  /// In en, this message translates to:
  /// **'The inventory changed. Refresh and review the new state.'**
  String get ontStale;

  /// No description provided for @ontImpact.
  ///
  /// In en, this message translates to:
  /// **'Existing registrations or semantic records require an impact review. The change is blocked.'**
  String get ontImpact;

  /// No description provided for @ontConflict.
  ///
  /// In en, this message translates to:
  /// **'Resolve the conflicting identities or shared labels before activation.'**
  String get ontConflict;

  /// No description provided for @ontInUse.
  ///
  /// In en, this message translates to:
  /// **'An active edition requires this version. Deactivate the dependent edition first.'**
  String get ontInUse;

  /// No description provided for @ontMissing.
  ///
  /// In en, this message translates to:
  /// **'A required edition is missing, inactive or retired. Check the exact version IRI.'**
  String get ontMissing;

  /// No description provided for @ontInvalid.
  ///
  /// In en, this message translates to:
  /// **'Check the file, ontology and version IRIs, labels, name and license.'**
  String get ontInvalid;

  /// No description provided for @ontDuplicate.
  ///
  /// In en, this message translates to:
  /// **'This edition has already been installed.'**
  String get ontDuplicate;

  /// No description provided for @ontForbidden.
  ///
  /// In en, this message translates to:
  /// **'A current local administrator session is required.'**
  String get ontForbidden;

  /// No description provided for @ontBusy.
  ///
  /// In en, this message translates to:
  /// **'Another validation is running. Try again shortly.'**
  String get ontBusy;

  /// No description provided for @ontLimit.
  ///
  /// In en, this message translates to:
  /// **'The request exceeds a server limit.'**
  String get ontLimit;

  /// No description provided for @ontBefore.
  ///
  /// In en, this message translates to:
  /// **'Current composition'**
  String get ontBefore;

  /// No description provided for @ontAfter.
  ///
  /// In en, this message translates to:
  /// **'Proposed composition'**
  String get ontAfter;

  /// No description provided for @ontSource.
  ///
  /// In en, this message translates to:
  /// **'Source'**
  String get ontSource;

  /// No description provided for @ontEdition.
  ///
  /// In en, this message translates to:
  /// **'Edition'**
  String get ontEdition;

  /// No description provided for @ontReceipt.
  ///
  /// In en, this message translates to:
  /// **'Receipt'**
  String get ontReceipt;

  /// No description provided for @ontSelect.
  ///
  /// In en, this message translates to:
  /// **'Select an edition to inspect its details and available actions.'**
  String get ontSelect;

  /// No description provided for @ontReferences.
  ///
  /// In en, this message translates to:
  /// **'Historical reference counts are unavailable. Existing associations keep their original edition.'**
  String get ontReferences;

  /// No description provided for @ontCycle.
  ///
  /// In en, this message translates to:
  /// **'Dependency cycle. Review the imports before retrying.'**
  String get ontCycle;

  /// No description provided for @ontHead.
  ///
  /// In en, this message translates to:
  /// **'Change head'**
  String get ontHead;

  /// No description provided for @ontActor.
  ///
  /// In en, this message translates to:
  /// **'Actor'**
  String get ontActor;

  /// No description provided for @ontLocked.
  ///
  /// In en, this message translates to:
  /// **'This edition is protected or already active.'**
  String get ontLocked;

  /// No description provided for @ontExplicitApproval.
  ///
  /// In en, this message translates to:
  /// **'The operation needs an explicit selection or confirmation.'**
  String get ontExplicitApproval;

  /// No description provided for @domainRetail.
  ///
  /// In en, this message translates to:
  /// **'Retail and E-commerce'**
  String get domainRetail;

  /// No description provided for @domainHealthcare.
  ///
  /// In en, this message translates to:
  /// **'Healthcare'**
  String get domainHealthcare;

  /// No description provided for @domainEnergy.
  ///
  /// In en, this message translates to:
  /// **'Energy'**
  String get domainEnergy;

  /// No description provided for @domainIoT.
  ///
  /// In en, this message translates to:
  /// **'Internet of Things'**
  String get domainIoT;

  /// No description provided for @domainSmartBuildings.
  ///
  /// In en, this message translates to:
  /// **'Smart Buildings'**
  String get domainSmartBuildings;

  /// No description provided for @triageAdminEmpty.
  ///
  /// In en, this message translates to:
  /// **'The local administrator cannot review private exceptions. Sign in with an authorized reviewer account to check them.'**
  String get triageAdminEmpty;
}

class _AppLocalizationsDelegate
    extends LocalizationsDelegate<AppLocalizations> {
  const _AppLocalizationsDelegate();

  @override
  Future<AppLocalizations> load(Locale locale) {
    return SynchronousFuture<AppLocalizations>(lookupAppLocalizations(locale));
  }

  @override
  bool isSupported(Locale locale) =>
      <String>['en', 'it'].contains(locale.languageCode);

  @override
  bool shouldReload(_AppLocalizationsDelegate old) => false;
}

AppLocalizations lookupAppLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'en':
      return AppLocalizationsEn();
    case 'it':
      return AppLocalizationsIt();
  }

  throw FlutterError(
    'AppLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
    'an issue with the localizations generation tool. Please file an issue '
    'on GitHub with a reproducible sample app and the gen-l10n configuration '
    'that was used.',
  );
}
