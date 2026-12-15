import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'app_localizations_en.dart';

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
  static const List<Locale> supportedLocales = <Locale>[Locale('en')];

  /// No description provided for @appTitle.
  ///
  /// In en, this message translates to:
  /// **'Karabakom Studio'**
  String get appTitle;

  /// No description provided for @tagline.
  ///
  /// In en, this message translates to:
  /// **'Semantic Discovery for agentic AI'**
  String get tagline;

  /// No description provided for @signInHeading.
  ///
  /// In en, this message translates to:
  /// **'Sign in to Karabakom Studio'**
  String get signInHeading;

  /// No description provided for @signInExplanation.
  ///
  /// In en, this message translates to:
  /// **'Continue with your organization\'s identity provider.'**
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

  /// No description provided for @returnToSso.
  ///
  /// In en, this message translates to:
  /// **'Return to SSO sign-in'**
  String get returnToSso;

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

  /// No description provided for @providers.
  ///
  /// In en, this message translates to:
  /// **'Providers'**
  String get providers;

  /// No description provided for @capabilities.
  ///
  /// In en, this message translates to:
  /// **'Capabilities'**
  String get capabilities;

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

  /// No description provided for @tools.
  ///
  /// In en, this message translates to:
  /// **'Tools'**
  String get tools;

  /// No description provided for @semanticExplorer.
  ///
  /// In en, this message translates to:
  /// **'Semantic Explorer'**
  String get semanticExplorer;

  /// No description provided for @semanticEditor.
  ///
  /// In en, this message translates to:
  /// **'Semantic Editor'**
  String get semanticEditor;

  /// No description provided for @validation.
  ///
  /// In en, this message translates to:
  /// **'Validation'**
  String get validation;

  /// No description provided for @semanticQuality.
  ///
  /// In en, this message translates to:
  /// **'Semantic Quality'**
  String get semanticQuality;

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

  /// No description provided for @systemHealth.
  ///
  /// In en, this message translates to:
  /// **'System Health'**
  String get systemHealth;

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

  /// No description provided for @usersAndRoles.
  ///
  /// In en, this message translates to:
  /// **'Users & Roles'**
  String get usersAndRoles;

  /// No description provided for @policies.
  ///
  /// In en, this message translates to:
  /// **'Policies'**
  String get policies;

  /// No description provided for @auditTrail.
  ///
  /// In en, this message translates to:
  /// **'Audit Trail'**
  String get auditTrail;

  /// No description provided for @versionLabel.
  ///
  /// In en, this message translates to:
  /// **'Version {version}'**
  String versionLabel(String version);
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
      <String>['en'].contains(locale.languageCode);

  @override
  bool shouldReload(_AppLocalizationsDelegate old) => false;
}

AppLocalizations lookupAppLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'en':
      return AppLocalizationsEn();
  }

  throw FlutterError(
    'AppLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
    'an issue with the localizations generation tool. Please file an issue '
    'on GitHub with a reproducible sample app and the gen-l10n configuration '
    'that was used.',
  );
}
