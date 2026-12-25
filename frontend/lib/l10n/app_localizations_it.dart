// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Italian (`it`).
class AppLocalizationsIt extends AppLocalizations {
  AppLocalizationsIt([String locale = 'it']) : super(locale);

  @override
  String get appTitle => 'Karabakom Studio';

  @override
  String get loginDiscovery => 'Semantic Discovery';

  @override
  String get loginFor => 'for';

  @override
  String get loginAccent => 'agentic AI';

  @override
  String get loginAdministrator => 'Amministratore locale';

  @override
  String get loginRetry => 'Retry';

  @override
  String get signInHeading => 'Sign in';

  @override
  String get signInExplanation => 'Choose how to access Karabakom.';

  @override
  String get ssoButton => 'Sign in with SSO';

  @override
  String get localAdministrator => 'Amministratore locale';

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
  String get logout => 'Esci';

  @override
  String get productName => 'Karabakom';

  @override
  String get authenticatedUser => 'Utente autenticato';

  @override
  String get userMenu => 'Menu utente';

  @override
  String get interfaceLanguage => 'Lingua dell’interfaccia';

  @override
  String get englishLanguage => 'English';

  @override
  String get detailProviderId => 'ID provider';

  @override
  String get collapseNavigation => 'Comprimi navigazione';

  @override
  String get expandNavigation => 'Espandi navigazione';

  @override
  String get destinationPending => 'Questa sezione non è ancora disponibile.';

  @override
  String get noAvailableDestinations => 'Nessuna sezione disponibile';

  @override
  String get registry => 'Registro';

  @override
  String get tools => 'Strumenti';

  @override
  String get exploreIntro =>
      'Cerca un termine e scopri come si collega agli altri.';

  @override
  String get exploreHint => 'Inserisci un termine';

  @override
  String get exploreSearch => 'Cerca';

  @override
  String get exploreSub => 'Più specifici';

  @override
  String get exploreSuper => 'Più generali';

  @override
  String get exploreEq => 'Equivalenti';

  @override
  String get exploreMap => 'Mappa';

  @override
  String get exploreList => 'Elenco';

  @override
  String get exploreReset => 'Riordina mappa';

  @override
  String get exploreDrag =>
      'Apri un termine o trascinalo per spostarlo. La disposizione cambia solo qui.';

  @override
  String get exploreNone =>
      'Nessun collegamento di questo tipo. Prova un’altra relazione.';

  @override
  String get exploreChanged =>
      'Il catalogo è cambiato. Ripeti la ricerca per vedere i termini aggiornati.';

  @override
  String get explorePartial =>
      'Per alcuni termini i dettagli non sono disponibili.';

  @override
  String get exploreLimit =>
      'Restringi la ricerca per ottenere meno risultati.';

  @override
  String get exploreWait => 'Troppe richieste. Attendi un momento e riprova.';

  @override
  String get explorePrevious => 'Precedenti';

  @override
  String get exploreMore => 'Altri';

  @override
  String get exploreMissing => 'Dettagli non disponibili';

  @override
  String get exploreEnd => 'Hai raggiunto il limite di consultazione.';

  @override
  String get semanticExplorer => 'Esplora semantica';

  @override
  String get editorNew => 'Nuovo termine';

  @override
  String get editorAll => 'Tutte le origini';

  @override
  String get editorEnterprise => 'Aziendale';

  @override
  String get editorStandard => 'Standard';

  @override
  String get editorSearch => 'Cerca per nome, significato o sinonimo';

  @override
  String get editorTerm => 'Termine';

  @override
  String get editorMeaning => 'Significato';

  @override
  String get editorSource => 'Origine';

  @override
  String get editorOpen => 'Apri';

  @override
  String get editorNext => 'Avanti';

  @override
  String get editorBack => 'Indietro';

  @override
  String get editorEmpty =>
      'Nessun termine trovato. Prova con un’altra parola.';

  @override
  String get editorFailed => 'Impossibile caricare il catalogo. Riprova.';

  @override
  String get editorRetry => 'Riprova';

  @override
  String get editorStale =>
      'Qualcuno ha aggiornato il catalogo. Puoi ricaricarlo senza perdere la bozza.';

  @override
  String get editorReload => 'Ricarica e mantieni la bozza';

  @override
  String get editorKeep =>
      'Se il significato è diverso, crea un nuovo termine.';

  @override
  String get editorDenied => 'Non hai i permessi per questa operazione.';

  @override
  String get editorInvalid =>
      'Controlla nome, significato e sinonimi. Evita le ripetizioni.';

  @override
  String get editorUncertain =>
      'Salvataggio da verificare. Controlla il catalogo prima di riprovare.';

  @override
  String get editorSaved => 'Termine salvato.';

  @override
  String get editorEdit => 'Modifica termine';

  @override
  String get editorDetails => 'Dettagli';

  @override
  String get editorPrevious => 'Versione precedente';

  @override
  String get editorClose => 'Chiudi';

  @override
  String get editorEnglish =>
      'Scrivi in inglese per rendere il termine riconoscibile nel catalogo.';

  @override
  String get editorCollection => 'Raccolta';

  @override
  String get editorName => 'Nome';

  @override
  String get editorDefinition => 'Che cosa significa?';

  @override
  String get editorAliases => 'Sinonimi (facoltativi, separati da virgole)';

  @override
  String get editorCheck => 'Controlla';

  @override
  String get editorReview => 'Rivedi e conferma';

  @override
  String get editorBefore => 'Prima';

  @override
  String get editorAfter => 'Dopo';

  @override
  String get editorWhen => 'Quando si usa?';

  @override
  String get editorDifference => 'Che cosa lo distingue?';

  @override
  String get editorMinimum => 'Almeno 12 caratteri per risposta.';

  @override
  String get editorSave => 'Salva modifica';

  @override
  String get editorCreate => 'Crea termine';

  @override
  String get editorSimilar =>
      'Ho trovato termini simili. Aprine uno per confrontare i significati o correggi la bozza.';

  @override
  String get editorBlocked =>
      'Il confronto è incompleto. Per ora non puoi salvare.';

  @override
  String get editorImpact => 'Registrazioni da verificare';

  @override
  String get editorAmbiguous => 'Corrispondenze ambigue';

  @override
  String get editorUnchanged => 'Modifica prima il significato o i sinonimi.';

  @override
  String get editorReadOnly => 'Sola lettura';

  @override
  String get editorCancel => 'Annulla';

  @override
  String get semanticEditor => 'Editor semantico';

  @override
  String get qualityIntro =>
      'Quali capacità sono disponibili e quali richiedono attenzione?';

  @override
  String get qualityPublished => 'Pubblicate';

  @override
  String get qualityOperational => 'Operative';

  @override
  String get qualityReused => 'Riutilizzate';

  @override
  String get qualityAttention => 'Da verificare';

  @override
  String get qualityOne => 'Con almeno un servizio';

  @override
  String get qualityNow => 'Disponibili ora';

  @override
  String get qualityMultiple => 'Offerte da più servizi';

  @override
  String get qualityUnavailable => 'Mancanti o non operative';

  @override
  String get qualityAll => 'Tutte le capacità';

  @override
  String get qualityCaps => 'Capacità';

  @override
  String get qualityGroups => 'Possibili doppioni';

  @override
  String get qualityCompare => 'Confronta';

  @override
  String get qualitySearch => 'Cerca per nome o servizio';

  @override
  String get qualityReset => 'Azzera filtri';

  @override
  String get qualityExpected => 'Capacità attesa';

  @override
  String get qualityServices => 'Servizi pubblicati';

  @override
  String get qualityAvailable => 'Disponibili';

  @override
  String get qualityState => 'Stato';

  @override
  String get qualityOk => 'Operativa';

  @override
  String get qualityPause => 'Non operativa';

  @override
  String get qualityWait => 'In attesa di conferma';

  @override
  String get qualityFix => 'Da correggere';

  @override
  String get qualityMissing => 'Non coperta';

  @override
  String get qualityUnknown => 'Disponibilità da verificare';

  @override
  String get qualityEmpty => 'Nessun risultato. Prova a cambiare i filtri.';

  @override
  String get qualityNoScope =>
      'Nessuna capacità attesa definita. La copertura non è calcolabile.';

  @override
  String get qualityHint =>
      'Ogni capacità attesa conta una sola volta. I filtri cambiano solo l’elenco.';

  @override
  String get qualityPrivate =>
      'Vedi solo le proposte private autorizzate. Ogni proposta resta separata.';

  @override
  String get qualityProposals => 'Proposte';

  @override
  String get qualitySimilar =>
      'Confronta le singole proposte nel Registro. Lo stesso termine può avere significati diversi.';

  @override
  String get qualityCheck =>
      'Verifica che il servizio sia in esecuzione e registrato.';

  @override
  String get qualityConfirm =>
      'Consulta le richieste in attesa di conferma nel Registro.';

  @override
  String get qualityCorrect =>
      'Consulta il problema nel Registro e chiedi al fornitore di correggere i dati alla fonte.';

  @override
  String get qualityOwner =>
      'Verifica con il responsabile se esiste un servizio che offre questa capacità.';

  @override
  String get qualityActive => 'Almeno un servizio è disponibile.';

  @override
  String get qualityOff => 'Non disponibile';

  @override
  String get qualityOn => 'Disponibile';

  @override
  String get qualityRefresh => 'Aggiorna';

  @override
  String get qualityStale =>
      'I dati sono cambiati. Aggiorna per vedere la situazione attuale.';

  @override
  String get qualityFailure => 'Impossibile calcolare la copertura. Riprova.';

  @override
  String get qualityScope => 'Raccolta';

  @override
  String get qualityEnable => 'Usa come riferimento';

  @override
  String get qualityDisable => 'Rimuovi riferimento';

  @override
  String get qualityEnableNote =>
      'Verranno conteggiate tutte le capacità attive della raccolta, anche quelle aggiunte in futuro. I servizi resteranno invariati.';

  @override
  String get qualityDisableNote =>
      'Questa raccolta non comparirà più nella copertura. Le capacità e i servizi resteranno invariati.';

  @override
  String get qualityUnsure =>
      'Aggiorna per verificare se il riferimento è cambiato.';

  @override
  String get qualityNoData =>
      'Alcune informazioni non sono disponibili. Il trattino non indica zero.';

  @override
  String get qualityNotSelected =>
      'Questa raccolta non è usata come riferimento per la copertura.';

  @override
  String get qualityIssue => 'L’associazione richiede una verifica.';

  @override
  String get qualityProposed => 'Significato proposto';

  @override
  String get semanticQuality => 'Qualità semantica';

  @override
  String get playground => 'Area di prova';

  @override
  String get labLead =>
      'Trova i servizi che possono fornirti il risultato che cerchi.';

  @override
  String get labOutput => 'Cosa vuoi ottenere?';

  @override
  String get labInput => 'Quale dato hai già?';

  @override
  String get labChoose => 'Seleziona un risultato';

  @override
  String get labNone => 'Nessuno';

  @override
  String get labSearch => 'Cerca servizi';

  @override
  String get labReset => 'Azzera';

  @override
  String get labNote =>
      'Scegli solo il tipo di dato. La ricerca non contatta i servizi.';

  @override
  String get labNoChoices =>
      'Nessun risultato selezionabile nei servizi visibili. Aggiorna dopo la pubblicazione di nuovi servizi.';

  @override
  String get labResults => 'Risultati';

  @override
  String get labHint =>
      'Scegli il risultato desiderato e premi “Cerca servizi”.';

  @override
  String get labEmpty =>
      'Nessun servizio disponibile per questa richiesta. Prova un altro risultato.';

  @override
  String get labPartial => 'Sono mostrati solo i primi risultati.';

  @override
  String get labGood => 'Compatibile';

  @override
  String get labCheck => 'Da verificare';

  @override
  String get labBad => 'Non compatibile';

  @override
  String get labWhy => 'Perché?';

  @override
  String get labMatch => 'Il servizio soddisfa la richiesta.';

  @override
  String get labMismatch => 'Il servizio non soddisfa tutti i requisiti.';

  @override
  String get labUnsure =>
      'Le informazioni disponibili non bastano per confermare la compatibilità.';

  @override
  String get labNeedsInput => 'Manca un dato richiesto dal servizio.';

  @override
  String get labDiffInput =>
      'Il dato scelto non corrisponde a quello richiesto.';

  @override
  String get labDiffOutput =>
      'Il risultato offerto è diverso da quello richiesto.';

  @override
  String get labFailure => 'Ricerca non disponibile. Riprova.';

  @override
  String get labBusy => 'Troppe richieste. Attendi prima di aggiornare.';

  @override
  String get labLarge => 'La richiesta supera i limiti di ricerca del server.';

  @override
  String get labTimeout => 'La ricerca ha impiegato troppo tempo. Riprova.';

  @override
  String get labRequested => 'Risultato richiesto';

  @override
  String get labGiven => 'Dato disponibile';

  @override
  String get labOther =>
      'Prova a cambiare il dato disponibile o il risultato richiesto.';

  @override
  String get labAsk =>
      'Chiedi al responsabile del servizio di verificare i requisiti.';

  @override
  String get discoveryLab => 'Laboratorio di ricerca';

  @override
  String get sparqlConsole => 'Console SPARQL';

  @override
  String get statsTitle => 'Statistiche';

  @override
  String get statsPeriod => 'Ricerche semantiche';

  @override
  String get statsHour => 'Ultima ora';

  @override
  String get statsDay => '24 ore';

  @override
  String get statsWeek => '7 giorni';

  @override
  String get statsAll => 'Tutte le ricerche';

  @override
  String get statsReset => 'Mostra tutte';

  @override
  String get statsCount => 'Ricerche';

  @override
  String get statsCompleted => 'Richieste completate';

  @override
  String get statsMean => 'Tempo medio';

  @override
  String get statsPer => 'Per ricerca';

  @override
  String get statsPercentile => '95% entro';

  @override
  String get statsEstimate => 'Stima per 95 ricerche su 100';

  @override
  String get statsTimes => 'Tempi di risposta';

  @override
  String get statsValues => 'Vedi i valori';

  @override
  String get statsStart => 'Inizio';

  @override
  String get statsTop => 'Ricerche più frequenti';

  @override
  String get statsHint => 'Seleziona una voce per vederne i tempi.';

  @override
  String get statsOther => 'Altre ricerche';

  @override
  String get statsFoot =>
      'Il tempo esclude la rete e l’esecuzione dei servizi. Lo storico si azzera al riavvio.';

  @override
  String get statsEmpty =>
      'Nessuna ricerca completata nel periodo disponibile.';

  @override
  String get statsMissing => 'Storico non disponibile';

  @override
  String get statsNoGroup => 'Nessuna ricerca con un significato identificato.';

  @override
  String get statsIncomplete =>
      'Alcune misurazioni mancano. I conteggi sono parziali.';

  @override
  String get statsLimited =>
      'Classifica parziale. Le voci oltre il limite rientrano nelle altre ricerche.';

  @override
  String get statsFailure => 'Statistiche non disponibili. Riprova.';

  @override
  String get statsFrom => 'Dati disponibili dal';

  @override
  String get statsUntil => 'al';

  @override
  String get statsBefore => 'Intervallo precedente';

  @override
  String get statsAfter => 'Intervallo successivo';

  @override
  String get systemHealth => 'Stato del sistema';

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
  String get administration => 'Amministrazione';

  @override
  String get identityProvider => 'Provider di identità';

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
  String get idpCancel => 'Annulla';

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
  String get usersAndRoles => 'Utenti e ruoli';

  @override
  String get usersSubtitle => 'Manage user access and application permissions.';

  @override
  String get usersUserTab => 'Users';

  @override
  String get usersRolesTab => 'Ruoli';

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
      'Impossibile caricare o aggiornare i dati dell’utente. Riprova.';

  @override
  String get usersInvalidAssignment =>
      'Invalid assignment. Check exact resource identifiers and incompatible legacy consumer grants.';

  @override
  String get usersInvalidResources =>
      'Usa URN esatte e un JSON valido per gli ambiti di revisione.';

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
  String get usersSaved => 'Modifiche salvate.';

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
  String get usersCloseDetails => 'Chiudi dettagli';

  @override
  String get usersStatus => 'Stato';

  @override
  String get usersLastLogin => 'Last login';

  @override
  String get usersActions => 'Actions';

  @override
  String get usersOpenDetails => 'Open user details';

  @override
  String get usersPrevious => 'Pagina precedente';

  @override
  String get usersNext => 'Pagina successiva';

  @override
  String get usersSelect => 'Select a user to view details.';

  @override
  String get usersActive => 'Attivo';

  @override
  String get usersPending => 'In attesa';

  @override
  String get usersDisabled => 'Disabilitato';

  @override
  String get usersProtected => 'Protected administrator';

  @override
  String get usersInstallationOwned => 'Installation-owned identity';

  @override
  String get usersAllExplanation =>
      'ALL provides complete supported application and administrative authority, subject to mandatory governance requirements. This protected account is read only.';

  @override
  String get usersAssignRoles => 'Ruoli assegnati';

  @override
  String get usersRolesHint =>
      'I permessi del Registry valgono per tutto il registro, inclusi i provider e le capability futuri.';

  @override
  String get usersRoleAll => 'TUTTI';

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
      'Consultazione e gestione del Registry senza approvazione.';

  @override
  String get usersStewardDescription =>
      'Gestione del catalogo enterprise e approvazione nel Registry.';

  @override
  String get usersReviewerDescription =>
      'Revisione indipendente delle corrispondenze. L’approvazione nel Registry è separata.';

  @override
  String get usersConsumerDescription =>
      'Discovery e consultazione delle funzionalità sulle risorse assegnate.';

  @override
  String get usersAuditorDescription =>
      'Consultazione degli audit riservata a una versione futura.';

  @override
  String usersAdminStatus(String roles, String permissions) {
    return '$roles · Permessi applicativi $permissions';
  }

  @override
  String get usersResourceAccess =>
      'Discovery e revisione delle corrispondenze';

  @override
  String get usersResourceHint =>
      'Queste operazioni richiedono risorse o revisioni assegnate separatamente.';

  @override
  String get usersRegistryResources => 'Risorse del Registry';

  @override
  String get usersDiscoveryResources => 'Risorse di discovery';

  @override
  String get usersReviewRevisions => 'Revisioni autorizzate';

  @override
  String get usersMappingRevisions => 'Revisioni delle corrispondenze';

  @override
  String get usersRevisionHint =>
      'Mappa JSON delle revisioni e dei relativi ambiti';

  @override
  String get usersUrnHint => 'Una URN esatta per riga';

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
  String get usersSave => 'Salva modifiche';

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
  String get usersPermissions => 'Operazioni supportate';

  @override
  String get usersAssignable => 'Assignable';

  @override
  String get usersReserved => 'Reserved';

  @override
  String get usersPendingMessage =>
      'Account registrato. Contatta l’amministratore per ottenere i permessi di accesso.';

  @override
  String get usersDisabledMessage =>
      'Account disabilitato. Contatta l’amministratore.';

  @override
  String get usersRestrictedMessage =>
      'Il tuo account è attivo ma non dispone di permessi utilizzabili.';

  @override
  String get usersCheckAccess => 'Verifica accesso';

  @override
  String get policies => 'Criteri';

  @override
  String get auditTrail => 'Registro di controllo';

  @override
  String versionLabel(String version) {
    return 'Version $version';
  }

  @override
  String get providers => 'Provider';

  @override
  String get providerNameUnavailable => 'Nome non disponibile';

  @override
  String get detailCapabilityAssociation => 'Associazione della capacità';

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
    return 'Riferimento $id';
  }

  @override
  String get columnPublication => 'Publication';

  @override
  String get approvals => 'Approvazioni';

  @override
  String get triage => 'Triage';

  @override
  String get backToProviders => 'Back to Providers';

  @override
  String get publicationCurrent => 'Attuale';

  @override
  String get publicationWithdrawn => 'Ritirata';

  @override
  String get detailCapabilities => 'Capacità';

  @override
  String get detailContracts => 'Contratti';

  @override
  String get detailSemanticMapping => 'Mappatura semantica';

  @override
  String get detailInstances => 'Istanze';

  @override
  String get detailHistory => 'Cronologia';

  @override
  String get detailCapability => 'Capacità';

  @override
  String get detailCanonicalDefinition => 'Definizione canonica';

  @override
  String get detailMeaning => 'Significato';

  @override
  String get detailDefinition => 'Definizione';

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
  String get detailShowTechnicalDetails => 'Mostra dettagli tecnici';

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
      'Verifica come le capacità e i dati del provider si collegano al catalogo aziendale.';

  @override
  String get approvalEmpty => 'Nessuna registrazione in attesa di revisione.';

  @override
  String get approvalBack => 'Torna alle registrazioni in attesa';

  @override
  String get approvalFirst =>
      'Pubblica questa registrazione quando sarà idonea.';

  @override
  String get approvalCoexist =>
      'Pubblica accanto alle versioni già disponibili, che resteranno attive.';

  @override
  String get approvalReplace =>
      'Sostituisci la pubblicazione selezionata quando la nuova versione sarà idonea. La cronologia sarà conservata.';

  @override
  String get approvalPrevious => 'Rifiutata in precedenza';

  @override
  String get approvalProposal => 'Proposta completa';

  @override
  String get approvalChanges => 'Confronta modifiche';

  @override
  String get approvalConfirm => 'Conferma proposta';

  @override
  String get approvalReject => 'Rifiuta proposta';

  @override
  String get approvalReason => 'Motivazione obbligatoria';

  @override
  String get approvalScope =>
      'La decisione riguarda tutte le capacità e le proprietà di questa specifica revisione.';

  @override
  String get approvalRejected =>
      'Revisione rifiutata. Il provider può leggere la motivazione.';

  @override
  String get approvalPublished => 'Registrazione pubblicata.';

  @override
  String get approvalReadOnly => 'Accesso in sola lettura';

  @override
  String get approvalChanged =>
      'La proposta non è più disponibile per la revisione. Aggiorna l’elenco.';

  @override
  String get approvalFailed =>
      'Impossibile caricare le registrazioni. Aggiorna per riprovare.';

  @override
  String get approvalUnknown =>
      'Esito della decisione incerto. Controlla la cronologia della registrazione prima di riprovare.';

  @override
  String get approvalBefore => 'Revisione di confronto';

  @override
  String get approvalBaseline => 'Revisione pubblicata';

  @override
  String get detailPublicationId => 'ID pubblicazione';

  @override
  String get detailSuccessorPublication => 'ID pubblicazione successiva';

  @override
  String get detailRegistrationRevision => 'Revisione registrazione';

  @override
  String get detailInspectRevisions => 'Seleziona per vedere le revisioni';

  @override
  String get filterPublication => 'Filtra per pubblicazione';

  @override
  String get detailAllPublications => 'Tutte le versioni pubblicate';

  @override
  String get detailConcurrent =>
      'Pubblicata insieme alle altre versioni attive';

  @override
  String get detailPublished => 'Pubblicata';

  @override
  String get detailVersionUnavailable => 'Versione non disponibile';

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
  String get approvalAdded => 'Aggiunta';

  @override
  String get approvalRemoved => 'Rimossa';

  @override
  String get approvalModified => 'Contratto modificato';

  @override
  String get approvalMapping => 'Significato modificato';

  @override
  String get approvalUnchanged => 'Invariata';

  @override
  String get approvalMeaning => 'Significato proposto';

  @override
  String reviewAutoCount(int count) {
    return '$count automatiche';
  }

  @override
  String reviewAiCount(int count) {
    return '$count assistite da IA';
  }

  @override
  String get rejectVisible => 'Il provider può leggere la motivazione.';

  @override
  String get reviewNoEvidence => 'Nessuna spiegazione aggiuntiva disponibile.';

  @override
  String get rejectScope =>
      'Rifiutare l’intera revisione? Le pubblicazioni esistenti restano invariate.';

  @override
  String rejectAi(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: 'Include $count associazioni assistite da IA.',
      one: 'Include 1 associazione assistita da IA.',
    );
    return '$_temp0';
  }

  @override
  String get approvalRequired => 'Obbligatorio';

  @override
  String get approvalOptional => 'Facoltativo';

  @override
  String get approvalEffect => 'Effetto della pubblicazione';

  @override
  String get approvalPending => 'Registrazioni in attesa';

  @override
  String get registryIntro =>
      'Esplora i provider pubblicati e il significato delle loro dichiarazioni.';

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
      'Gli eventi mostrano le modifiche di pubblicazione documentate nella cronologia.';

  @override
  String get detailHideTechnicalDetails => 'Nascondi dettagli tecnici';

  @override
  String get detailDescription => 'Descrizione';

  @override
  String get detailAgent => 'Agent';

  @override
  String get detailTechnicalName => 'Source operation or tool name';

  @override
  String get detailProviderDescription => 'Provider description';

  @override
  String get detailOfferingDescription => 'Provider offering description';

  @override
  String get detailVersion => 'Versione';

  @override
  String get detailCapabilityRevision => 'Revisione della capacità';

  @override
  String get detailOffering => 'Offerta';

  @override
  String get detailOfferingRevision => 'Revisione dell’offerta';

  @override
  String get detailAssetRevision => 'Asset revision';

  @override
  String get searchCapabilities => 'Search capabilities';

  @override
  String get clearSearch => 'Cancella ricerca';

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
  String get detailContract => 'Contratto';

  @override
  String get detailContractRevision => 'Contract revision';

  @override
  String get detailTechnicalReferencesAndProvenance =>
      'Riferimenti tecnici e provenienza';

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
  String get contractInput => 'Ingresso';

  @override
  String get contractOutput => 'Uscita';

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
  String get contractUnknown => 'Sconosciuto';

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
  String get detailSourceRevision => 'Revisione di origine';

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
  String get detailUnnamedResource => 'Risorsa senza nome';

  @override
  String get detailEdition => 'Edizione';

  @override
  String get detailOntology => 'Ontologia';

  @override
  String get detailCategory => 'Category';

  @override
  String get detailEvidence => 'Evidenze';

  @override
  String get detailSelector => 'Selettore';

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
  String get detailEventSupersession => 'Sostituzione';

  @override
  String get detailExpiration => 'Expires at';

  @override
  String get detailEvent => 'Evento';

  @override
  String get detailTime => 'Ora';

  @override
  String get detailEventId => 'ID evento';

  @override
  String get detailAffectedResource => 'Affected resource';

  @override
  String get detailAffectedRevision => 'Revisione interessata';

  @override
  String get detailRegistrationId => 'ID registrazione';

  @override
  String get detailEventPublication => 'Pubblicazione';

  @override
  String get detailEventRevision => 'Revisione';

  @override
  String get detailEventWithdrawal => 'Ritiro';

  @override
  String get loadingProviderDetail => 'Loading provider details';

  @override
  String get providerUnavailableInView =>
      'Provider non disponibile in questa vista.';

  @override
  String get providerDetailLoadFailed =>
      'Impossibile caricare il provider. Aggiorna per riprovare.';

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
      'Nessuna pubblicazione visibile in questa vista.';

  @override
  String get technicalReferenceCopied => 'Technical reference copied.';

  @override
  String providerLastUpdated(String time) {
    return 'Ultimo aggiornamento $time';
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
    return 'ID correlazione $id';
  }

  @override
  String copyTechnicalReference(String field) {
    return 'Copy $field';
  }

  @override
  String get searchProviders => 'Cerca provider';

  @override
  String get allOrigins => 'Tutte le origini';

  @override
  String get allDomains => 'All domains';

  @override
  String get allStatuses => 'All statuses';

  @override
  String get visibility => 'Visibility';

  @override
  String get currentProviders => 'Provider attuali';

  @override
  String get withdrawnProviders => 'Provider ritirati';

  @override
  String get refresh => 'Aggiorna';

  @override
  String get columnLease => 'Lease';

  @override
  String get columnProvider => 'Provider';

  @override
  String get columnOrigin => 'Origine';

  @override
  String get columnDomain => 'Domain';

  @override
  String get columnLastUpdated => 'Last updated';

  @override
  String get originNative => 'Nativa';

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
  String get leaseActive => 'Attiva';

  @override
  String get leaseExpiring => 'In scadenza';

  @override
  String get leaseExpired => 'Scaduta';

  @override
  String get leaseUnknown => 'Sconosciuta';

  @override
  String get registryUnauthorized =>
      'Registro non disponibile. Controlla i permessi o contatta l’amministratore.';

  @override
  String get registryResourceLimit =>
      'Il risultato supera un limite di risorse. Restringi la ricerca o riduci la dimensione della pagina.';

  @override
  String get registryBusy =>
      'Il registro è occupato o riceve troppe richieste. Attendi e riprova.';

  @override
  String get registryTimeout =>
      'Tempo scaduto. Restringi la ricerca e riprova.';

  @override
  String get registryUnavailable =>
      'Unable to load providers. Check the connection and refresh.';

  @override
  String get leaseRefreshUnavailable =>
      'Lease status could not be refreshed. Use Refresh to reload the page.';

  @override
  String get emptyProviders => 'No current providers are published.';

  @override
  String get noMatchingProviders => 'Nessun provider corrisponde ai filtri.';

  @override
  String get selectCapabilityForSection =>
      'Select a capability to view this section.';

  @override
  String get loadingProviders => 'Loading providers';

  @override
  String get pageSize => 'Page size';

  @override
  String pageNumber(int number) {
    return 'Pagina $number';
  }

  @override
  String openProvider(String name) {
    return 'Apri provider $name';
  }

  @override
  String get triageTitle => 'Registrazioni private';

  @override
  String get triageIntro =>
      'Controlla lo stato o seleziona una registrazione che richiede attenzione.';

  @override
  String get triageSearch => 'Cerca registrazioni';

  @override
  String get triageEmpty => 'Nessuna registrazione corrispondente.';

  @override
  String get triageSelect =>
      'Seleziona una registrazione per esaminarne i dati.';

  @override
  String get triageIssues => 'Problemi';

  @override
  String get triageResults => 'Risultati di validazione';

  @override
  String get triagePrivate => 'Privata';

  @override
  String get triageResolve => 'Come risolvere';

  @override
  String get triageOwner => 'Responsabile del provider';

  @override
  String get triageSteward => 'Responsabile dei dati';

  @override
  String get triageCategory => 'Tipo di problema';

  @override
  String get triageSeverity => 'Gravità';

  @override
  String get triageBlocking => 'Bloccante';

  @override
  String get triageDate => 'Date di registrazione';

  @override
  String get triageBack => 'Tutte le registrazioni';

  @override
  String get triageAll => 'Tutti';

  @override
  String get triageAmbiguous => 'Significato ambiguo';

  @override
  String get triageConflict => 'Evidenze contraddittorie';

  @override
  String get triageUnmatched => 'Nessun significato corrispondente';

  @override
  String get triageSchema => 'Schema di uscita mancante';

  @override
  String get triageUnsupported => 'Schema di uscita non supportato';

  @override
  String get triageIncomplete => 'Contratto incompleto';

  @override
  String get triageCoverageFailed => 'Copertura semantica incompleta';

  @override
  String get triageShacl => 'Validazione SHACL della proposta di pubblicazione';

  @override
  String get triageCoverage => 'Copertura degli elementi semantici';

  @override
  String get triageCanonical => 'Capacità canonica non disponibile';

  @override
  String get triageIdentity => 'Verifica dell’identità necessaria';

  @override
  String get triageGraph => 'Validazione della pubblicazione fallita';

  @override
  String get triageLimit => 'Limite delle evidenze superato';

  @override
  String get triageFailed => 'Qualificazione automatica fallita';

  @override
  String get triageMeaning => 'Significato possibile';

  @override
  String get triageDefinition => 'Definizione';

  @override
  String get triageExplain =>
      'L’associazione automatica non ha individuato un significato univoco e coerente.';

  @override
  String get triageClarify =>
      'Chiarisci la descrizione e lo schema della capacità o della proprietà, poi invia la registrazione corretta.';

  @override
  String get triageCatalog =>
      'Verifica il catalogo con il responsabile dei dati. Se manca un concetto o un sinonimo, chiedine l’inserimento autorizzato prima del reinvio.';

  @override
  String get triageCorrect =>
      'Chiedi allo sviluppatore del provider di correggere il contratto di origine, comprese le descrizioni e gli schemi di ingresso e uscita. Invia una nuova revisione per la rivalutazione automatica.';

  @override
  String get triageSkill =>
      'Questa valutazione storica richiedeva un contratto strutturato. Chiedi allo sviluppatore di reinviare la scheda A2A. I contratti strutturati delle competenze sono facoltativi.';

  @override
  String get triageMcp =>
      'Questa valutazione storica richiedeva outputSchema. Chiedi allo sviluppatore di reinviare il catalogo MCP. Solo inputSchema è obbligatorio.';

  @override
  String get triageReview =>
      'Esamina con il provider il contratto e le verifiche registrate. Controlla identità, dipendenze e vincoli prima del reinvio.';

  @override
  String get uxInitial => 'Valutazione iniziale';

  @override
  String get uxPublication => 'Pubblicazione attuale';

  @override
  String get uxPublished => 'Pubblicata';

  @override
  String get uxPending => 'Privata · In attesa di approvazione';

  @override
  String get uxPrivate => 'Privata · In Triage';

  @override
  String get uxQualified => 'Qualificazione superata';

  @override
  String get uxAttention => 'Da verificare';

  @override
  String get uxUnknownAssessment => 'Esito complessivo non disponibile';

  @override
  String get uxAssessedUnmatched =>
      'Tutti gli elementi previsti sono stati esaminati. Almeno un significato non è stato identificato con certezza oppure la capacità non era disponibile.';

  @override
  String get uxMatchProblem =>
      'Non è stato possibile stabilire un significato univoco oppure la capacità non era disponibile.';

  @override
  String get uxReviewIssues => 'Esamina i problemi';

  @override
  String get uxReviewProposal => 'Esamina i significati proposti';

  @override
  String get uxConfirmationMissing => 'Conferma non documentata';

  @override
  String get uxConfirmed => 'Confermato';

  @override
  String get uxProposal => 'Proposto';

  @override
  String get uxNoCorrection => 'Nessuna correzione manuale registrata';

  @override
  String get uxNoEvidence => 'Significato non disponibile';

  @override
  String get uxReadDetails => 'Vedi dettagli';

  @override
  String get uxProposalHint =>
      'Apri un elemento per esaminare la proposta. La selezione non la conferma.';

  @override
  String get uxReadMapping =>
      'Seleziona un elemento per vedere significato e origine. Le associazioni pubblicate sono in sola lettura.';

  @override
  String get uxMeaningStatus => 'Significato e stato';

  @override
  String get uxCandidateOnly =>
      'Significati possibili · Nessuna conferma documentata';

  @override
  String get uxContractIssue =>
      'Verifica gli ingressi, le uscite e le descrizioni del contratto.';

  @override
  String get triageSnapshot =>
      'I controlli riguardano la registrazione iniziale. Un esito assente non indica né successo né errore.';

  @override
  String get triageAdmission => 'Ammissione della registrazione';

  @override
  String get triageContract => 'Completezza tecnica di ingressi e uscite';

  @override
  String get triageSchemaCheck => 'Validazione indipendente dello schema';

  @override
  String get triageMatch => 'Associazione semantica e disponibilità canonica';

  @override
  String get triageUnique => 'Identità e responsabilità';

  @override
  String get triageValidation => 'Compilazione, titolarità e validazione';

  @override
  String get triageDependencies =>
      'Verifica della titolarità e delle dipendenze';

  @override
  String get triagePass => 'Superata';

  @override
  String get triageFail => 'Fallita';

  @override
  String get triageUnknown => 'Nessun risultato registrato';

  @override
  String get triageSkipped => 'Non eseguita';

  @override
  String get triageNA => 'Non applicabile';

  @override
  String get triageWarning => 'Avviso';

  @override
  String get validationQualification => 'Qualificazione automatica';

  @override
  String get triageGroup => 'Gruppo di registrazioni';

  @override
  String get triageProgress => 'In corso';

  @override
  String get triageBusiness => 'Richiede attenzione · Significato';

  @override
  String get triageService => 'Richiede attenzione · Servizio';

  @override
  String get triagePending => 'Qualificazione in attesa';

  @override
  String get triageRunning => 'Assistenza in corso';

  @override
  String get triageWait => 'Aggiorna per controllare lo stato.';

  @override
  String get triageInterrupted => 'Qualificazione interrotta';

  @override
  String get triageUncertain => 'Esito della richiesta sconosciuto';

  @override
  String get triageAuthorization => 'Autorizzazione necessaria';

  @override
  String get triageUnavailable => 'Assistenza non disponibile';

  @override
  String get triageServiceAdvice =>
      'Verifica disponibilità del servizio, configurazione e autorizzazioni prima di riprendere la qualificazione.';

  @override
  String get triageUncertainAdvice =>
      'Controlla se il servizio ha ricevuto la richiesta prima di riprovare.';

  @override
  String get reviewThreshold => 'Soglia di revisione IA (0–1)';

  @override
  String get reviewModelConfidence =>
      'Confidenza IA (stima del modello con accuratezza da verificare)';

  @override
  String get reviewLowConfidence =>
      'Revisione necessaria · Confidenza IA sotto soglia';

  @override
  String get reviewMissingConfidence =>
      'Revisione necessaria · Confidenza IA assente o non valida';

  @override
  String get triageInsufficient => 'Informazioni insufficienti';

  @override
  String get triageStructure => 'Struttura da verificare';

  @override
  String get triageCompare =>
      'Confronta nome e descrizione con le definizioni aziendali. Chiedi al responsabile del provider di chiarire il significato e correggere la dichiarazione all’origine.';

  @override
  String get publishedMeaning => 'Significato confermato';

  @override
  String get publishedConfirmed =>
      'Un revisore ha confermato la proposta per questa associazione.';

  @override
  String get reviewSource => 'Origine dell’associazione';

  @override
  String get reviewAutomatic => 'Associazione automatica';

  @override
  String get reviewAssisted => 'Associazione assistita da IA';

  @override
  String get reviewMixed => 'Mista';

  @override
  String get reviewDeclaration => 'Dichiarazione del provider';

  @override
  String get reviewUnavailable => 'Non disponibile';

  @override
  String get reviewAll => 'Tutte le origini delle associazioni';

  @override
  String reviewTotal(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count associazioni',
      one: '1 associazione',
    );
    return '$_temp0';
  }

  @override
  String get reviewStatus => 'In attesa di revisione';

  @override
  String reviewNotice(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count associazioni assistite da IA',
      one: '1 associazione assistita da IA',
    );
    return '$_temp0 in questa revisione. Verifica i significati proposti rispetto alla dichiarazione del provider.';
  }

  @override
  String get reviewDescription => 'Descrizione del provider';

  @override
  String get reviewDefinition => 'Definizione aziendale';

  @override
  String get reviewWhy => 'Perché questo significato?';

  @override
  String get reviewSuggestion => 'Suggerimento generato dall’IA';

  @override
  String get reviewOther => 'Altri significati possibili';

  @override
  String get reviewEdition => 'Edizione dell’ontologia';

  @override
  String get reviewIdentity => 'Identità canonica';

  @override
  String get reviewModel => 'Modello restituito';

  @override
  String get reviewPass => 'Passaggio di classificazione';

  @override
  String get reviewCapability => 'Capacità';

  @override
  String get reviewPublished => 'Pubblicata';

  @override
  String get reviewSame => 'Stesso significato';

  @override
  String get reviewSourceChanged => 'Origine dell’associazione modificata';

  @override
  String get reviewDescriptionChanged => 'Descrizione modificata';

  @override
  String get reviewEditionChanged => 'Edizione modificata';

  @override
  String get reviewChanged => 'Modificata';

  @override
  String get reviewLocked => 'Conferma assistita da IA non disponibile.';

  @override
  String get reviewEvidence => 'Dettagli della revisione';

  @override
  String get reviewPolicy => 'Criterio di associazione';

  @override
  String get reviewRevision => 'Revisione della qualificazione';

  @override
  String get reviewDigest => 'Impronta delle associazioni';

  @override
  String get reviewConfirm => 'Confermare l’intera proposta?';

  @override
  String get reviewReject => 'Rifiutare la proposta?';

  @override
  String get reviewExpired =>
      'Esame scaduto o incompleto. Riapri la registrazione per ripetere la verifica.';

  @override
  String get reviewNumber => 'Numero';

  @override
  String get reviewRequested => 'Modello richiesto';

  @override
  String get reviewScope => 'La validazione riguarda l’intera registrazione.';

  @override
  String get reviewAutomaticWhy =>
      'Corrispondenza testuale automatica. Nessuna spiegazione individuale disponibile.';

  @override
  String get reviewNone => 'Nessuna';

  @override
  String get reviewDate => 'Data di registrazione';

  @override
  String get reviewResult => 'Risultato';

  @override
  String get aiAdministration => 'Intelligenza artificiale';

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
      'Condivisione bloccata. Verifica nomi, descrizioni e idoneità del catalogo oppure risolvi localmente.';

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
  String get offManual => 'Correzione manuale';

  @override
  String get offIndependent =>
      'Le correzioni manuali richiedono la conferma di un revisore indipendente.';

  @override
  String get offChanged =>
      'La registrazione è cambiata o non è disponibile. Aggiorna e verifica la ricevuta più recente.';

  @override
  String get offAutomatic => 'Approvazioni automatiche';

  @override
  String get offPolicyInfo =>
      'Consenti alle proposte deterministiche idonee di procedere automaticamente. Disattiva per richiedere la revisione umana.';

  @override
  String get offLocked => 'L’assistenza IA è disabilitata per questa versione.';

  @override
  String get offPolicyWarning =>
      'Il salvataggio abiliterà l’approvazione automatica per le nuove proposte idonee.';

  @override
  String get offMode => 'Metodo di approvazione';

  @override
  String get offReceipt => 'Valutazione registrata';

  @override
  String get offReady => 'Pronte per la revisione';

  @override
  String get offReview => 'Esamina offerte';

  @override
  String get offFailed =>
      'Impossibile verificare l’esito. Aggiorna prima di riprovare.';

  @override
  String get offRetired => 'Correzione ritirata';

  @override
  String get offReason => 'Motivazione della decisione';

  @override
  String get offRequest => 'Richiedi reinvio';

  @override
  String get offReassess => 'Rivaluta';

  @override
  String get offOverride => 'Salva correzione';

  @override
  String get offRetire => 'Ritira correzione';

  @override
  String get offConcept => 'IRI del concetto aziendale';

  @override
  String get offEvidence =>
      'La valutazione si riferisce alla ricevuta. Verifica la versione attiva nella cronologia delle pubblicazioni.';

  @override
  String get offReused => 'Valutazione riutilizzata';

  @override
  String get offConflict =>
      'Il significato inviato è in conflitto con una correzione manuale.';

  @override
  String get offSynonyms => 'Sinonimi aziendali';

  @override
  String get offAdd => 'Sinonimo da aggiungere';

  @override
  String get offRemove => 'Sinonimo da rimuovere';

  @override
  String get offImpact =>
      'Impatto stimato sui selettori conservati. Rivaluta le offerte interessate dopo il salvataggio.';

  @override
  String get offExamined => 'Esaminati';

  @override
  String get offUnmatched => 'Prima senza corrispondenza';

  @override
  String get offResolved => 'Nuove corrispondenze';

  @override
  String get offPreview => 'Anteprima impatto';

  @override
  String get offApply => 'Applica modifica verificata';

  @override
  String get uxFind => 'Cerca concetti per nome o descrizione';

  @override
  String get uxSearch => 'Cerca';

  @override
  String get uxMore => 'Primi 20 risultati. Affina la ricerca.';

  @override
  String get uxEmpty =>
      'Nessun concetto compatibile disponibile per questa ricerca.';

  @override
  String get uxReason => 'Per continuare inserisci la motivazione in alto.';

  @override
  String get uxSelect => 'Seleziona un risultato per proporre una correzione.';

  @override
  String get uxGuide =>
      'Verifica il campo o la funzionalità. Correggi il significato o richiedi un nuovo invio al responsabile del provider.';

  @override
  String get uxItem => 'Offerta';

  @override
  String get uxCurrent => 'Correzione manuale attuale';

  @override
  String get uxProposed => 'Significato proposto';

  @override
  String get uxCapability => 'Funzionalità';

  @override
  String get uxParameter => 'Parametro';

  @override
  String get uxField => 'Campo';

  @override
  String get uxTwo => 'Inserisci almeno due caratteri.';

  @override
  String get grantCount => 'Risorse univoche';

  @override
  String get grantVerify =>
      'Salvataggio non verificato. Ricarica l’utente e confronta le assegnazioni prima di riprovare.';

  @override
  String get grantHint =>
      'Semantic Reviewer verifica le corrispondenze. Per approvare nel Registry serve registry:approve, incluso in Semantic Steward. Controlla tutti i permessi prima di assegnare un ruolo.';

  @override
  String get grantPreview => 'Operazioni assegnate nella bozza';

  @override
  String get grantScope =>
      'L’accesso dipende anche dallo stato dell’account e dagli ambiti del token.';

  @override
  String get grantEmpty =>
      'Nessun provider corrente corrisponde a questa vista.';

  @override
  String get grantNone => 'Nessuna operazione assegnata';

  @override
  String get grantDuplicates =>
      'Le voci ripetute vengono conteggiate e salvate una sola volta.';

  @override
  String get bootChecks => 'Prerequisiti di avvio MCP';

  @override
  String get bootReady =>
      'Runtime, discovery e TDB2 configurati. Inizializza offline un nuovo archivio prima di avviare il server.';

  @override
  String get bootMissing =>
      'Prima dell’attivazione configura i servizi mancanti nello YAML di installazione e prepara nuovamente la configurazione.';

  @override
  String get bootStorage => 'Persistenza TDB2';

  @override
  String get bootDiscovery => 'Servizio di discovery';

  @override
  String get bootHost => 'Test di discovery bloccato per';

  @override
  String get bootToken =>
      'Il test dei metadati blocca gli indirizzi di loopback anche se autorizzati. Accesso e accettazione dei token restano da verificare.';

  @override
  String get bootFile =>
      'Solo nome del file sul server, ad esempio public-keys.json. Non inserire percorsi Windows o URL.';

  @override
  String get bootPath =>
      'Inserisci un nome come public-keys.json senza cartella o URL.';

  @override
  String get ontTitle => 'Ontologie';

  @override
  String get ontIntro =>
      'Gestisci le edizioni installate e le relative dipendenze.';

  @override
  String get ontImport => 'Importa ontologia';

  @override
  String get ontName => 'Nome';

  @override
  String get ontType => 'Tipo';

  @override
  String get ontVersion => 'Versione';

  @override
  String get ontState => 'Stato';

  @override
  String get ontAll => 'Tutte';

  @override
  String get ontAvailable => 'Disponibili';

  @override
  String get ontInstalled => 'Installate';

  @override
  String get ontActive => 'Attive';

  @override
  String get ontRetired => 'Ritirate';

  @override
  String get ontAvailableOne => 'Disponibile';

  @override
  String get ontInstalledOne => 'Installata';

  @override
  String get ontActiveOne => 'Attiva';

  @override
  String get ontRetiredOne => 'Ritirata';

  @override
  String get ontAllTypes => 'Tutti i tipi';

  @override
  String get ontPackaged => 'Inclusa';

  @override
  String get ontCustomer => 'Aziendale';

  @override
  String get ontSearch => 'Cerca per nome o versione';

  @override
  String get ontClear => 'Azzera filtri';

  @override
  String get ontRefresh => 'Aggiorna';

  @override
  String get ontEmpty => 'Nessuna edizione corrisponde ai filtri.';

  @override
  String get ontPrevious => 'Pagina precedente';

  @override
  String get ontNext => 'Pagina successiva';

  @override
  String get ontDetails => 'Dettagli edizione';

  @override
  String get ontProtected => 'Native è sempre attiva.';

  @override
  String get ontBaseline => 'Gestita dalla configurazione di installazione.';

  @override
  String get ontLicense => 'Licenza';

  @override
  String get ontDependencies => 'Dipendenze';

  @override
  String get ontDependents => 'Dipendenti attive';

  @override
  String get ontTechnical => 'Dettagli tecnici';

  @override
  String get ontNone => 'Nessuna';

  @override
  String get ontHistory => 'Cronologia';

  @override
  String get ontInstalls => 'Installazioni';

  @override
  String get ontEvents => 'Ciclo di vita';

  @override
  String get ontNoHistory => 'Nessun evento registrato.';

  @override
  String get ontReason => 'Motivo della modifica';

  @override
  String get ontPlan => 'Esamina modifica';

  @override
  String get ontInstall => 'Installa';

  @override
  String get ontActivate => 'Attiva';

  @override
  String get ontDeactivate => 'Disattiva';

  @override
  String get ontUpgrade => 'Aggiorna versione';

  @override
  String get ontRetire => 'Ritira';

  @override
  String get ontApply => 'Conferma modifica';

  @override
  String get ontCancel => 'Annulla';

  @override
  String get ontClose => 'Chiudi';

  @override
  String get ontReview => 'Verifica installazione';

  @override
  String get ontInactive =>
      'L’edizione viene installata ma resta inattiva. L’attivazione è un passaggio separato.';

  @override
  String get ontPending => 'In attesa di riavvio';

  @override
  String get ontRestart =>
      'Le modifiche diventano effettive solo dopo un riavvio verificato. Fino ad allora resta attiva la composizione attuale.';

  @override
  String get ontRetireWarning =>
      'Il ritiro è immediato e irreversibile. Il file originale e la cronologia vengono conservati.';

  @override
  String get ontReplaces => 'Sostituisce e ritira';

  @override
  String get ontAdditional => 'Attiva anche';

  @override
  String get ontConsent =>
      'Approvo le dipendenze elencate e le eventuali attivazioni aggiuntive.';

  @override
  String get ontCancelPending => 'Annulla modifica in attesa';

  @override
  String get ontKeep => 'Mantieni modifica';

  @override
  String get ontApplied => 'Applicata';

  @override
  String get ontCancelled => 'Annullata';

  @override
  String get ontRejected => 'Respinta';

  @override
  String get ontSaved =>
      'Decisione registrata. Verifica lo stato effettivo nell’inventario.';

  @override
  String get ontChoose => 'Scegli file';

  @override
  String get ontFileHelp =>
      'Seleziona un file N-Triples UTF-8 (.nt), fino a 128 KiB e 2.048 triple. L’anteprima lo invia al tuo server Karabakom per la verifica.';

  @override
  String get ontFileError => 'Scegli un file .nt UTF-8 valido fino a 128 KiB.';

  @override
  String get ontAscii =>
      'Usa un nome breve e un identificativo di licenza in caratteri ASCII.';

  @override
  String get ontLanguage => 'Lingua della fonte';

  @override
  String get ontTagged => 'Usa solo i tag di lingua';

  @override
  String get ontEnglish => 'Le etichette senza tag sono in inglese';

  @override
  String get ontTags =>
      'I tag espliciti vengono conservati. Le altre lingue sono escluse da English-3.';

  @override
  String get ontExplicit => 'Inglese';

  @override
  String get ontUntagged => 'Senza tag';

  @override
  String get ontOther => 'Altre lingue';

  @override
  String get ontRights =>
      'Confermo la titolarità del namespace e il diritto di archiviare questa ontologia.';

  @override
  String get ontEnglishConsent =>
      'Ho verificato che tutte le etichette senza tag sono in inglese.';

  @override
  String get ontLanguageRequired =>
      'Verifica le etichette senza tag. Dichiara l’inglese solo se lo sono tutte, poi ripeti l’anteprima.';

  @override
  String get ontPreview => 'Anteprima';

  @override
  String get ontSemantics => 'Anteprima semantica';

  @override
  String get ontConcepts => 'Concetti';

  @override
  String get ontShared => 'Etichette condivise';

  @override
  String get ontProbe => 'Prova associazione';

  @override
  String get ontQuery => 'Nome da associare';

  @override
  String get ontDescription => 'Descrizione indipendente (facoltativa)';

  @override
  String get ontSchema => 'Schema';

  @override
  String get ontProperty => 'Proprietà';

  @override
  String get ontMatch => 'Valuta';

  @override
  String get ontStrong => 'Evidenza forte';

  @override
  String get ontAmbiguous => 'Ambigua';

  @override
  String get ontUnmatched => 'Nessuna corrispondenza';

  @override
  String get ontScope =>
      'Anteprima privata English-3. Nessuna pubblicazione o modifica alla discovery.';

  @override
  String get ontEvidence => 'Evidenze ammesse';

  @override
  String get ontReviewRequired => 'Verifica necessaria';

  @override
  String get ontNoTerms => 'Nessun concetto idoneo in questa edizione.';

  @override
  String get ontUnavailable =>
      'Richiesta non completata. Aggiorna l’inventario e verifica la cronologia prima di riprovare.';

  @override
  String get ontStale =>
      'L’inventario è cambiato. Aggiorna e verifica il nuovo stato.';

  @override
  String get ontImpact =>
      'Registrazioni o dati semantici esistenti richiedono una verifica d’impatto. Modifica bloccata.';

  @override
  String get ontConflict =>
      'Risolvi i conflitti di identità o le etichette condivise prima dell’attivazione.';

  @override
  String get ontInUse =>
      'Un’edizione attiva richiede questa versione. Prima disattiva l’edizione dipendente.';

  @override
  String get ontMissing =>
      'Una dipendenza è mancante, inattiva o ritirata. Verifica l’IRI della versione esatta.';

  @override
  String get ontInvalid =>
      'Verifica file, IRI dell’ontologia e della versione, etichette, nome e licenza.';

  @override
  String get ontDuplicate => 'Questa edizione è già stata installata.';

  @override
  String get ontForbidden =>
      'Serve una sessione attiva di amministratore locale.';

  @override
  String get ontBusy => 'È in corso un’altra verifica. Riprova tra poco.';

  @override
  String get ontLimit => 'La richiesta supera un limite del server.';

  @override
  String get ontBefore => 'Composizione attuale';

  @override
  String get ontAfter => 'Composizione proposta';

  @override
  String get ontSource => 'Fonte';

  @override
  String get ontEdition => 'Edizione';

  @override
  String get ontReceipt => 'Ricevuta';

  @override
  String get ontSelect =>
      'Seleziona un’edizione per vedere i dettagli e le azioni disponibili.';

  @override
  String get ontReferences =>
      'Il numero di riferimenti storici non è disponibile. Le associazioni esistenti conservano l’edizione originale.';

  @override
  String get ontCycle =>
      'Dipendenza ciclica. Controlla le importazioni prima di riprovare.';

  @override
  String get ontHead => 'Ultima decisione';

  @override
  String get ontActor => 'Autore';

  @override
  String get ontLocked => 'Questa edizione è protetta o già attiva.';

  @override
  String get ontExplicitApproval =>
      'L’operazione richiede una selezione o una conferma esplicita.';

  @override
  String get domainRetail => 'Commercio al dettaglio ed e-commerce';

  @override
  String get domainHealthcare => 'Sanità';

  @override
  String get domainEnergy => 'Energia';

  @override
  String get domainIoT => 'Internet delle cose';

  @override
  String get domainSmartBuildings => 'Edifici intelligenti';
}
