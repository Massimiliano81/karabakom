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
  String get loginDiscovery => 'Ricerca semantica';

  @override
  String get loginFor => 'per';

  @override
  String get loginAccent => 'agenti IA';

  @override
  String get loginAdministrator => 'Amministratore locale';

  @override
  String get loginRetry => 'Riprova';

  @override
  String get signInHeading => 'Accedi';

  @override
  String get signInExplanation => 'Scegli come accedere a Karabakom.';

  @override
  String get ssoButton => 'Accedi con SSO';

  @override
  String get localAdministrator => 'Amministratore locale';

  @override
  String get administratorExplanation =>
      'Inserisci il segreto dell’amministratore locale per configurare o ripristinare l’installazione.';

  @override
  String get bootstrapExplanation =>
      'Configura il gestore di identità per il primo accesso. Accedi come amministratore locale per continuare.';

  @override
  String get administratorSecret => 'Segreto dell’amministratore';

  @override
  String get showSecret => 'Mostra segreto';

  @override
  String get hideSecret => 'Nascondi segreto';

  @override
  String get signIn => 'Accedi';

  @override
  String get serverHeading => 'Connettiti a un server Karabakom';

  @override
  String get serverExplanation =>
      'Inserisci l’indirizzo HTTPS del server Karabakom.';

  @override
  String get serverAddress => 'Indirizzo HTTPS del server';

  @override
  String get connect => 'Connetti';

  @override
  String get changeServer => 'Cambia server';

  @override
  String get signingIn => 'Accesso in corso…';

  @override
  String get checkingServer => 'Verifica del server…';

  @override
  String get authenticationCancelled => 'Accesso annullato. Riprova.';

  @override
  String get browserReturnMessage =>
      'Richiesta di accesso ricevuta. Puoi tornare a Karabakom Studio.';

  @override
  String get invalidSecret => 'Il segreto dell’amministratore non è valido.';

  @override
  String get sessionExpired => 'Sessione scaduta. Accedi di nuovo.';

  @override
  String get providerUnavailable =>
      'Gestore di identità non disponibile. Riprova più tardi.';

  @override
  String get providerNotConfigured =>
      'SSO non configurato per questa installazione.';

  @override
  String get serverUnavailable => 'Server non disponibile o incompatibile.';

  @override
  String get tlsFailure =>
      'Certificato del server non attendibile o connessione sicura non riuscita.';

  @override
  String get insufficientAuthorization => 'Non hai i permessi necessari.';

  @override
  String get invalidServer =>
      'Inserisci un indirizzo HTTPS valido per il server.';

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
  String get exploreOntology => 'Ontologie';

  @override
  String get exploreRegistryIntro =>
      'Cerca un provider o lascia vuoto per esplorarli tutti. Seleziona una capability per vedere le associazioni pubblicate.';

  @override
  String get exploreClass => 'Classe';

  @override
  String get exploreProvider => 'Provider';

  @override
  String get exploreDetails => 'Dettaglio nodo';

  @override
  String get exploreTechnical => 'Dati tecnici';

  @override
  String get exploreOffers => 'Offre';

  @override
  String get exploreBy => 'Offerta da';

  @override
  String get exploreOnlyClass =>
      'Qui sono disponibili solo collegamenti tra classi.';

  @override
  String get exploreZoomIn => 'Ingrandisci';

  @override
  String get exploreZoomOut => 'Riduci';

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
      'Nessun risultato selezionabile. Verifica che i provider siano attivi e che tu abbia accesso ai servizi pubblicati, poi premi Aggiorna.';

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
  String get aiAddConfiguration => '+ Nuova configurazione';

  @override
  String get aiAWSBedrockConfigurationOnlyNative =>
      'AWS Bedrock · Solo configurazione. Autenticazione nativa, diagnostica e attivazione non disponibili.';

  @override
  String get aiAccessDeniedCheckTheSession =>
      'Accesso negato. Verifica la sessione e l’uso previsto delle credenziali.';

  @override
  String get aiActivate => 'Attiva';

  @override
  String get aiActive => 'Attiva';

  @override
  String get aiAdvancedSettings => 'Impostazioni avanzate';

  @override
  String get aiAllConfigurations => 'Tutte le configurazioni';

  @override
  String get aiAuditHistory => 'Registro delle attività';

  @override
  String get aiAuthentication => 'Autenticazione';

  @override
  String get aiAuthenticationFailed => 'Autenticazione non riuscita';

  @override
  String get aiAvailableModels => 'Modelli disponibili';

  @override
  String get aiBackToConfiguration => 'Torna alla configurazione';

  @override
  String get aiAllowHttp => 'Consenti HTTP non sicuro';

  @override
  String get aiHttpWarning =>
      'HTTP senza cifratura. La connessione non verifica l’identità del provider. Chi ha accesso alla rete potrebbe intercettare o modificare le informazioni inviate e le risposte.';

  @override
  String get aiNoneDiagnostics =>
      'Non verranno inviate credenziali. Per attivare il servizio servono un’autorizzazione semantica separata e una prova di inferenza riuscita.';

  @override
  String get aiBadEndpoint =>
      'URL di base non valido. Usa un host in minuscolo senza credenziali, parametri, frammento o barra finale.';

  @override
  String get aiPublicHttps => 'Per i provider pubblici è obbligatorio HTTPS.';

  @override
  String get aiHttpRequired =>
      'Per usare HTTP su rete privata serve un’autorizzazione. Conferma «Consenti HTTP non sicuro».';

  @override
  String get aiDenied =>
      'Destinazione non autorizzata. Verifica host, porta e intervallo di rete con l’operatore.';

  @override
  String get aiMissingPolicy =>
      'Manca una regola per la rete privata. Chiedi all’operatore di configurare un’autorizzazione.';

  @override
  String get aiHttpCredentials =>
      'Credenziali vietate su HTTP. Seleziona «Nessuna».';

  @override
  String get aiBadModel =>
      'Usa da 1 a 128 caratteri per il modello, iniziando con una lettera o una cifra. Sono ammessi solo lettere ASCII, cifre e i simboli _ . : / - senza punti consecutivi.';

  @override
  String get aiBadName =>
      'Nome non valido. Inizia con una lettera o cifra. Usa fino a 80 caratteri ASCII tra lettere, cifre, spazi interni, punti, trattini bassi e trattini.';

  @override
  String get aiBadAuth =>
      'Autenticazione non supportata. Verifica adattatore, distribuzione e autorizzazione.';

  @override
  String get aiBadDescription =>
      'Usa al massimo 240 caratteri senza caratteri di controllo.';

  @override
  String get aiCompatible => 'Compatibile con OpenAI';

  @override
  String get aiReviewPolicy =>
      'Verifica l’autorizzazione dell’installazione, conferma e salva di nuovo la destinazione.';

  @override
  String get aiBaseURL => 'URL di base';

  @override
  String get aiBearerOrAPIKeyOperator =>
      'Token Bearer o chiave API (autorizzazione dell’operatore)';

  @override
  String get aiCancel => 'Annulla';

  @override
  String get aiClientIdentityPassword => 'Password dell’identità client';

  @override
  String get aiConfigurationChanged => 'Configurazione modificata';

  @override
  String get aiReconfirm =>
      'Configurazione modificata. Ricarica e conferma di nuovo.';

  @override
  String get aiConfigurationName => 'Nome configurazione';

  @override
  String get aiConfigureCredentials => 'Configura credenziali';

  @override
  String get aiConfirm => 'Conferma';

  @override
  String get aiConfirmAction => 'Conferma azione';

  @override
  String get aiConfirmReplacement => 'Conferma sostituzione';

  @override
  String get aiConflictCheckNameInstallationKeys =>
      'Conflitto. Verifica nome, chiavi dell’installazione e autorizzazione per la rete specifica.';

  @override
  String get aiConnection => 'Connessione';

  @override
  String get aiCredentialConfigured => 'Credenziale configurata';

  @override
  String get aiCustom => 'Personalizzata';

  @override
  String get aiDeactivate => 'Disattiva';

  @override
  String get aiDeactivateToEditOrRotate =>
      'Disattiva per modificare o sostituire le credenziali, oppure duplica per preparare una sostituzione.';

  @override
  String get aiDelete => 'Elimina';

  @override
  String get aiDeployment => 'Distribuzione';

  @override
  String get aiDeploymentName => 'Nome distribuzione';

  @override
  String get aiDescriptionOptional => 'Descrizione facoltativa';

  @override
  String get aiDiagnosticCapacityReached => 'Limite diagnostico raggiunto';

  @override
  String get aiDiagnostics => 'Diagnostica';

  @override
  String get aiDiscardChanges => 'Scarta modifiche';

  @override
  String get aiDiscardPrompt => 'Scartare le modifiche non salvate?';

  @override
  String get aiDuplicate => 'Duplica';

  @override
  String get aiDuplicateWithoutCredentials => 'Duplica senza credenziali';

  @override
  String get aiGeneral => 'Generale';

  @override
  String get aiHosted => 'Gestita dal provider';

  @override
  String get aiInactive => 'Inattiva';

  @override
  String get aiInferenceVerified => 'Inferenza verificata';

  @override
  String get aiInstallation => 'Installazione';

  @override
  String get aiInvalidResponse => 'Risposta API di Studio non valida';

  @override
  String get aiProviderProtocol =>
      'Risposta inattesa del provider. Verifica formato HTTP, tipo di contenuto e protocollo selezionato.';

  @override
  String get aiInvalidCatalog =>
      'Catalogo modelli non valido. Verifica l’elenco dei dati JSON e gli ID dei modelli.';

  @override
  String get aiInvalidSettingsCheckTheName =>
      'Richiesta rifiutata. Verifica i requisiti dell’adattatore e ricarica la configurazione corrente.';

  @override
  String get aiLastDiagnosticThisSessionNot =>
      'Ultima verifica della sessione · Nessuna prova';

  @override
  String get aiModel => 'Modello';

  @override
  String get aiModelDiscoveryUnsupportedConnectionChecks =>
      'Ricerca dei modelli non supportata. La connessione verifica solo TLS.';

  @override
  String get aiModelIdentifier => 'Identificativo modello';

  @override
  String get aiNetworkOrProviderUnavailable =>
      'Rete o provider non disponibile';

  @override
  String get aiNetworkPolicyBlockedReviewThe =>
      'Regole modificate. Verifica l’autorizzazione, salva di nuovo la configurazione e ripeti la prova.';

  @override
  String get aiNetworkPolicyRejectedTheDestination =>
      'Prova bloccata dalle regole. Verifica le autorizzazioni per la destinazione e per l’inferenza.';

  @override
  String get aiNewConfiguration => 'Nuova configurazione';

  @override
  String get aiNewConfigurationName => 'Nome della nuova configurazione';

  @override
  String get aiNewSecret => 'Nuovo segreto';

  @override
  String get aiNext => 'Avanti';

  @override
  String get aiNoCredential => 'Nessuna credenziale';

  @override
  String get aiNoMatchingEventsInThis =>
      'Nessun evento corrispondente in questo intervallo.';

  @override
  String get aiNoSavedConfigurations => 'Nessuna configurazione salvata.';

  @override
  String get aiNone => 'Nessuna';

  @override
  String get aiNotVerified => 'Non verificata';

  @override
  String get aiPrevious => 'Destinazione precedente';

  @override
  String get aiProviderRejectedRequest => 'Richiesta rifiutata dal provider';

  @override
  String get aiProviderType => 'Tipo di provider';

  @override
  String get aiRateLimit => 'Limite di frequenza';

  @override
  String get aiReload => 'Ricarica';

  @override
  String get aiReplaceCredentials => 'Sostituisci credenziali';

  @override
  String get aiRevokeCredentials => 'Revoca credenziali';

  @override
  String get aiSaveConfiguration => 'Salva configurazione';

  @override
  String get aiSaveEditsAndRemoveThe =>
      'Salvare le modifiche e rimuovere le credenziali memorizzate?';

  @override
  String get aiSaveConfigureCredentialsAndPass =>
      'Salva, configura le credenziali e supera la prova di inferenza prima dell’attivazione.';

  @override
  String get aiSavedConfiguration => 'Configurazione salvata';

  @override
  String get aiSavingEditsClearsCredentialsAuthorize =>
      'Il salvataggio elimina le credenziali. Autorizza la destinazione e il modello esatti prima di inserirle.';

  @override
  String get aiSecurityAndGovernance => 'Sicurezza e gestione';

  @override
  String get aiSelectedOnly => 'Solo selezione';

  @override
  String get aiSelfHosted => 'Gestita in proprio';

  @override
  String get aiServiceUnavailable => 'Servizio non disponibile';

  @override
  String get aiSubmitCredential => 'Invia credenziale';

  @override
  String get aiSubmitOnlyANewCredential =>
      'Invia solo una nuova credenziale per questa destinazione salvata. I valori memorizzati non sono leggibili.';

  @override
  String get aiSuccessful => 'Operazione riuscita';

  @override
  String get aiSyntheticDiagnosticsOnlySemanticTransmission =>
      'Le prove usano dati sintetici. L’assistenza alla registrazione richiede un’approvazione separata in Utilizzo. Chiedi all’operatore di autorizzare indirizzo, modello, zona e rete specifici. Per HTTPS verifica le impostazioni TLS. L’inferenza richiede un permesso esplicito. I servizi pubblici possono addebitare costi per le richieste. Non inserire mai segreti nelle impostazioni.';

  @override
  String get aiTLSFailure => 'Errore TLS';

  @override
  String get aiTLSReachableOnly => 'Verificata solo la raggiungibilità TLS';

  @override
  String get aiTestConnection => 'Prova connessione';

  @override
  String get aiTestInference => 'Prova inferenza';

  @override
  String get aiTimeout =>
      'Tempo scaduto. Verifica disponibilità e tempi di risposta del provider prima di riprovare.';

  @override
  String get aiUnexpectedResponse => 'Risposta inattesa';

  @override
  String get aiUnsupportedOperation => 'Operazione non supportata';

  @override
  String get aiProviders => 'Provider IA';

  @override
  String get administration => 'Amministrazione';

  @override
  String get identityProvider => 'Provider di identità';

  @override
  String get idpDescription =>
      'Configura il gestore di identità OIDC esterno per autenticare gli utenti tramite SSO.';

  @override
  String get idpConfigTitle => 'Configurazione OIDC';

  @override
  String get idpTestTitle => 'Verifica configurazione';

  @override
  String get idpGuidanceTitle => 'Attivazione e funzionamento';

  @override
  String get idpTestAction => 'Prova configurazione';

  @override
  String get idpSaveAction => 'Salva configurazione';

  @override
  String get idpRefresh => 'Aggiorna configurazione';

  @override
  String get idpProviderName => 'Nome provider';

  @override
  String get idpIssuerUrl => 'URL dell’emittente';

  @override
  String get idpAudience => 'Destinatario (audience)';

  @override
  String get idpWebClient => 'ID client Web';

  @override
  String get idpDesktopClient => 'ID client desktop';

  @override
  String get idpScopes => 'Ambiti richiesti';

  @override
  String get idpKeysFile =>
      'Chiavi pubbliche di verifica (nome del file locale)';

  @override
  String get idpImportKeys => 'Importa JWKS pubblico in JSON';

  @override
  String get idpImportTitle => 'Importa chiavi pubbliche di verifica';

  @override
  String get idpImportInput => 'JWKS in JSON con sole chiavi pubbliche';

  @override
  String get idpImportPrivate => 'Il server rifiuta le chiavi private.';

  @override
  String get idpImportAction => 'Importa';

  @override
  String get idpCancel => 'Annulla';

  @override
  String get idpRetry => 'Riprova';

  @override
  String get idpTesting => 'Verifica in corso…';

  @override
  String get idpSaving => 'Salvataggio…';

  @override
  String get idpImporting => 'Importazione…';

  @override
  String get idpNoTest => 'Nessun risultato per la configurazione proposta.';

  @override
  String get idpUnsaved => 'Modifiche non salvate';

  @override
  String get idpExistingRotation =>
      'Per sostituire le chiavi esistenti segui la procedura controllata dell’operatore.';

  @override
  String get idpIdentityMigration =>
      'Per sostituire emittente e destinatario servono una migrazione separata e una nuova verifica delle regole.';

  @override
  String get idpScopesHint => 'Ambiti separati da spazi';

  @override
  String get idpIssuerError => 'Inserisci l’URL HTTPS dell’emittente.';

  @override
  String get idpAudienceError => 'Il destinatario è obbligatorio.';

  @override
  String get idpScopesError => 'Inserisci almeno un ambito.';

  @override
  String get idpFieldError => 'Valore non valido.';

  @override
  String get idpConfigured =>
      'Configurazione attiva. La raggiungibilità non è stata verificata qui.';

  @override
  String get idpNotConfigured =>
      'Nessun gestore di identità attivo. Completa la configurazione iniziale.';

  @override
  String get idpPending =>
      'In attesa di attivazione. Le regole di autenticazione in uso restano invariate.';

  @override
  String get idpRestart =>
      'La configurazione salvata differisce da quella in uso. Riavvio necessario.';

  @override
  String get idpReadOnly =>
      'Installazione in sola lettura. Non puoi modificare la configurazione.';

  @override
  String get idpInvalid =>
      'Configurazione non valida o in conflitto. Segui la procedura dell’operatore.';

  @override
  String get idpPendingGuidance =>
      'Una configurazione salvata attende l’attivazione. Le regole in uso restano invariate. Le prove non garantiscono accesso, PKCE o accettazione dei token.';

  @override
  String get idpSavingGuidance =>
      'Il salvataggio prepara la configurazione per l’attivazione offline. Le prove non garantiscono accesso, PKCE o accettazione dei token.';

  @override
  String get idpOperatorSteps =>
      '1. Arresta Karabakom Server.\n2. Esegui il backup completo dell’installazione.\n3. Esegui IdentityProviderActivation offline sulla cartella di installazione.\n4. Esegui StoreInitialization solo se richiesto per una nuova installazione.\n5. Avvia Karabakom Server.';

  @override
  String get idpActivationEntry =>
      'Comando di attivazione (usa il classpath del server)';

  @override
  String get idpCleanup =>
      'Verifica che il file in sospeso obsoleto coincida con lo YAML attivo, poi elimina solo quel file a server fermo.';

  @override
  String get idpAllowlist =>
      'L’operatore deve aggiungere l’host e la porta esatti dell’emittente a administration.oidc-test-hosts nello YAML di installazione e attivare la modifica offline.';

  @override
  String get idpLoadError => 'Impossibile caricare la configurazione.';

  @override
  String get idpSessionError => 'Sessione amministrativa non più disponibile.';

  @override
  String get idpNetworkError =>
      'Server non disponibile. Verifica la connessione e riprova.';

  @override
  String get idpConflictError =>
      'Configurazione in conflitto. Aggiorna e verifica lo stato del server.';

  @override
  String get idpReadOnlyError =>
      'Installazione in sola lettura o operazione non disponibile.';

  @override
  String get idpInvalidResponse =>
      'Il server ha restituito una risposta non valida.';

  @override
  String get idpRequestFailed => 'Richiesta al server non riuscita';

  @override
  String get idpSourceLabel => 'Origine dei dati';

  @override
  String get idpSourcePending => 'proposta in attesa';

  @override
  String get idpSourcePersisted => 'YAML salvato';

  @override
  String get idpSourceRuntime => 'in uso';

  @override
  String get idpSourceEmpty => 'modulo vuoto';

  @override
  String get idpRuntimeLabel => 'In uso';

  @override
  String get idpPersistedLabel => 'YAML salvato';

  @override
  String get idpConfiguredWord => 'configurato';

  @override
  String get idpNotConfiguredWord => 'non configurato';

  @override
  String get idpPendingConflict =>
      'Una configurazione in attesa è in conflitto con lo YAML di riferimento. Risolvi offline.';

  @override
  String get idpInstallationReadOnly => 'Installazione in sola lettura.';

  @override
  String get idpCleanupShort =>
      'Occorre eliminare il file in sospeso obsoleto.';

  @override
  String get idpStagedKeyIds => 'ID delle chiavi predisposte';

  @override
  String get idpLocalKeys => 'Chiavi locali';

  @override
  String get idpKeyIds => 'ID chiavi';

  @override
  String get idpConfigurationCheck => 'Configurazione';

  @override
  String get idpVerificationKeysCheck => 'Chiavi di verifica';

  @override
  String get idpDiscoveryCheck => 'Rilevamento OIDC';

  @override
  String get idpTokenProfileCheck => 'Profilo token';

  @override
  String get idpClientRegistrationCheck => 'Registrazione client';

  @override
  String get idpDisposition => 'Esito';

  @override
  String get idpPassed => 'superata';

  @override
  String get idpFailed => 'non superata';

  @override
  String get idpNotVerified => 'non verificata';

  @override
  String get idpDiscardTitle => 'Scartare le modifiche non salvate?';

  @override
  String get idpDiscardPrompt =>
      'L’aggiornamento sostituirà i dati del modulo con l’ultima configurazione del server.';

  @override
  String get idpDiscardAction => 'Scarta e aggiorna';

  @override
  String get usersAndRoles => 'Utenti e ruoli';

  @override
  String get usersSubtitle => 'Gestisci accessi e permessi degli utenti.';

  @override
  String get usersUserTab => 'Utenti';

  @override
  String get usersRolesTab => 'Ruoli';

  @override
  String get usersSearch => 'Cerca utenti per nome, email o identificativo';

  @override
  String get usersAllStates => 'Tutti gli stati';

  @override
  String get usersRefresh => 'Aggiorna utenti';

  @override
  String usersTotal(String count) {
    return 'Utenti trovati: $count';
  }

  @override
  String get usersUnavailable => '—';

  @override
  String get usersUnavailableService =>
      'Servizio utenti non disponibile. Riprova più tardi.';

  @override
  String get usersRequestFailed =>
      'Impossibile caricare o aggiornare i dati dell’utente. Riprova.';

  @override
  String get usersInvalidAssignment =>
      'Assegnazione non valida. Verifica gli identificativi esatti delle risorse e i vecchi permessi incompatibili dei consumatori.';

  @override
  String get usersInvalidResources =>
      'Usa URN esatte e un JSON valido per gli ambiti di revisione.';

  @override
  String get usersDenied => 'Accesso amministrativo negato.';

  @override
  String get usersMissing => 'Questo account non esiste più.';

  @override
  String get usersConflict =>
      'Account modificato. Carica e verifica i dati aggiornati prima di salvare di nuovo. La bozza resta visibile fino ad allora.';

  @override
  String get usersLoadCurrent => 'Carica account aggiornato';

  @override
  String get usersDiscardTitle => 'Scartare le modifiche non salvate?';

  @override
  String get usersDiscardPrompt => 'Perderai le modifiche a ruoli e risorse.';

  @override
  String get usersDiscard => 'Scarta modifiche';

  @override
  String get usersSaved => 'Modifiche salvate.';

  @override
  String get usersEmpty => 'Nessun utente registrato.';

  @override
  String get usersNoResults => 'Nessun utente corrisponde ai filtri.';

  @override
  String get usersUser => 'Utente';

  @override
  String get usersEmail => 'Email';

  @override
  String get usersRoles => 'Ruoli';

  @override
  String get usersRoleDescription => 'Descrizione';

  @override
  String get usersCloseDetails => 'Chiudi dettagli';

  @override
  String get usersStatus => 'Stato';

  @override
  String get usersLastLogin => 'Ultimo accesso';

  @override
  String get usersActions => 'Azioni';

  @override
  String get usersOpenDetails => 'Apri dettagli utente';

  @override
  String get usersPrevious => 'Pagina precedente';

  @override
  String get usersNext => 'Pagina successiva';

  @override
  String get usersSelect => 'Seleziona un utente per vedere i dettagli.';

  @override
  String get usersActive => 'Attivo';

  @override
  String get usersPending => 'In attesa';

  @override
  String get usersDisabled => 'Disabilitato';

  @override
  String get usersProtected => 'Amministratore protetto';

  @override
  String get usersInstallationOwned => 'Identità dell’installazione';

  @override
  String get usersAllExplanation =>
      'ALL concede tutti i permessi applicativi e amministrativi supportati nel rispetto delle regole obbligatorie. Questo account protetto è in sola lettura.';

  @override
  String get usersAssignRoles => 'Ruoli assegnati';

  @override
  String get usersRolesHint =>
      'I permessi del registro valgono anche per i provider e le capacità future.';

  @override
  String get usersRoleAll => 'TUTTI';

  @override
  String get usersRoleRegistryOperator => 'Operatore del registro';

  @override
  String get usersRoleSemanticSteward => 'Responsabile semantico';

  @override
  String get usersRoleSemanticReviewer => 'Revisore semantico';

  @override
  String get usersRoleSemanticConsumer => 'Consumatore semantico';

  @override
  String get usersRoleAuditor => 'Revisore delle attività';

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
      'Consultazione dei concetti ontologici e delle statistiche di ricerca dell’intera installazione.';

  @override
  String get usersRoleScope =>
      'Per la ricerca e la revisione contano anche le risorse e le revisioni assegnate.';

  @override
  String get usersAdminRole => 'Ruolo amministratore';

  @override
  String get usersPermissionLabel => 'Permessi';

  @override
  String get usersPermissionMissing => 'Permessi non disponibili';

  @override
  String get idpLeavePrompt =>
      'Uscendo perderai le modifiche al provider di identità.';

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
  String get usersLegacy => 'Permessi precedenti';

  @override
  String get usersLegacyHint =>
      'Permessi diretti migrati con i relativi ambiti originari. Non è possibile aggiungerne altri.';

  @override
  String get usersRevoke => 'Revoca permesso';

  @override
  String get usersRevokePrompt =>
      'Revocare questo permesso diretto migrato? Non potrai annullare la revoca da qui.';

  @override
  String get usersSave => 'Salva modifiche';

  @override
  String get usersEnable => 'Abilita account';

  @override
  String get usersDisable => 'Disabilita account';

  @override
  String get usersEnablePrompt =>
      'Abilitare l’account con le assegnazioni esistenti?';

  @override
  String get usersDisablePrompt =>
      'Disabilitare l’account? L’accesso alle funzioni protette verrà interrotto subito.';

  @override
  String get usersConfirm => 'Conferma';

  @override
  String get usersTechnicalDetails => 'Identità e modifiche';

  @override
  String get usersIssuer => 'Emittente verificato';

  @override
  String get usersSubject => 'Identificativo utente';

  @override
  String get usersRegistered => 'Registrazione';

  @override
  String get usersChangedAt => 'Ultima modifica';

  @override
  String get usersChangedBy => 'Modificato da';

  @override
  String get usersPermissions => 'Operazioni supportate';

  @override
  String get usersAssignable => 'Assegnabile';

  @override
  String get usersReserved => 'Riservato';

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
  String versionLabel(String version) {
    return 'Versione $version';
  }

  @override
  String get providers => 'Provider';

  @override
  String get providerNameUnavailable => 'Nome non disponibile';

  @override
  String get detailCapabilityAssociation => 'Associazione della capacità';

  @override
  String get detailCanonicalNameUnavailable =>
      'Nome canonico non disponibile in questa riga';

  @override
  String get detailFieldAssociationDirectionUnavailable =>
      'Associazione del campo (direzione non disponibile)';

  @override
  String get detailInputAssociation => 'Associazione del campo di ingresso';

  @override
  String get detailAssociationRationaleUnavailable =>
      'Questa vista non indica il motivo della scelta.';

  @override
  String get detailAssociationCompletenessUnavailable =>
      'Questa vista non indica se la capacità è completa.';

  @override
  String get detailAssociationActionUnavailable =>
      'Questa vista non indica quale intervento sia richiesto.';

  @override
  String get runtimeLeaseNotHealth =>
      'Una registrazione attiva della risorsa ne indica la presenza. La capacità è disponibile solo con registrazioni valide collegate a offerte idonee. Le registrazioni scadute restano consultabili. Lo stato di salute del servizio non viene misurato.';

  @override
  String get detailOutputAssociation => 'Associazione del campo di uscita';

  @override
  String providerReference(String id) {
    return 'Riferimento $id';
  }

  @override
  String get columnPublication => 'Pubblicazione';

  @override
  String get approvals => 'Approvazioni';

  @override
  String get triage => 'Triage';

  @override
  String get backToProviders => 'Torna ai provider';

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
  String get detailAgentDescription => 'Descrizione agente';

  @override
  String get detailHistoricalName => 'Nome storico della risorsa';

  @override
  String get detailMetadataRole => 'Campo o predicato di origine';

  @override
  String get detailMetadataSource => 'Origine dei metadati';

  @override
  String get detailMetadataSourceRevision =>
      'Revisione della fonte dei metadati';

  @override
  String get detailMetadataLanguage => 'Lingua';

  @override
  String get detailMetadataPredicate => 'Predicato dell’annotazione';

  @override
  String get detailMetadataGraph => 'Grafo dell’annotazione';

  @override
  String get detailOntologyNotDeclared =>
      'Identità dell’ontologia non dichiarata';

  @override
  String get detailMetadataOntology => 'Identità dell’ontologia';

  @override
  String get detailMetadataEdition => 'Edizione dell’ontologia';

  @override
  String get detailShowTechnicalDetails => 'Mostra dettagli tecnici';

  @override
  String get detailSelectRow =>
      'Seleziona una riga per esaminare il significato dichiarato.';

  @override
  String get detailConceptDefinition => 'Definizione del concetto';

  @override
  String get detailProviderName => 'Nome provider';

  @override
  String detailMappingSentence(String level, String source, String target) {
    return '$level · $source è associato a $target.';
  }

  @override
  String detailCapabilityMappingSentence(String target) {
    return 'Questa capacità è associata a $target.';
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
  String get detailApiVersion => 'Versione API';

  @override
  String get detailContractVersion => 'Versione contratto';

  @override
  String get detailAssetOnly => 'Solo risorsa';

  @override
  String get detailOfferingRegistered => 'Offerta registrata';

  @override
  String get detailLeaseScope => 'Ambito di registrazione';

  @override
  String get detailFilterOffering => 'Solo questa offerta';

  @override
  String get detailFilterCapability => 'Solo questa capacità';

  @override
  String get detailNoMatches =>
      'Nessuna registrazione in esecuzione corrisponde a questa offerta.';

  @override
  String get detailRegistrationLease => 'Validità del provider';

  @override
  String get detailCurrentScope => 'Offerta selezionata';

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
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count automatiche',
      one: '1 automatica',
    );
    return '$_temp0';
  }

  @override
  String reviewAiCount(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count assistite da IA',
      one: '1 assistita da IA',
    );
    return '$_temp0';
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
      'Il significato canonico della capacità e l’offerta del provider sono mostrati separatamente.';

  @override
  String get detailContractsIntro =>
      'Seleziona un contratto di interazione per esaminare ingressi e uscite dichiarati.';

  @override
  String get detailMappingIntro =>
      'Il dettaglio delle associazioni dipende dalle informazioni disponibili nella fonte selezionata.';

  @override
  String get detailHistoryIntro =>
      'Gli eventi mostrano le modifiche di pubblicazione documentate nella cronologia.';

  @override
  String get detailHideTechnicalDetails => 'Nascondi dettagli tecnici';

  @override
  String get detailDescription => 'Descrizione';

  @override
  String get detailAgent => 'Agente';

  @override
  String get detailTechnicalName =>
      'Nome originale dell’operazione o dello strumento';

  @override
  String get detailProviderDescription => 'Descrizione provider';

  @override
  String get detailOfferingDescription =>
      'Descrizione dell’offerta del provider';

  @override
  String get detailVersion => 'Versione';

  @override
  String get detailCapabilityRevision => 'Revisione della capacità';

  @override
  String get detailOffering => 'Offerta';

  @override
  String get detailOfferingRevision => 'Revisione dell’offerta';

  @override
  String get detailAssetRevision => 'Revisione della risorsa';

  @override
  String get searchCapabilities => 'Cerca capacità';

  @override
  String get clearSearch => 'Cancella ricerca';

  @override
  String get backToCapabilities => 'Torna alle capacità';

  @override
  String get semanticView => 'Vista semantica';

  @override
  String get direction => 'Direzione';

  @override
  String get providerProperty => 'Proprietà del provider';

  @override
  String get semanticSource => 'Fonte semantica';

  @override
  String get legacyProviderScope =>
      'Risultati dell’intero provider. Questa fonte non specifica l’offerta.';

  @override
  String get contractFormat => 'Formato';

  @override
  String get contractNullable => 'Ammette valori nulli';

  @override
  String get contractItems => 'Elementi dell’elenco';

  @override
  String get contractCardinality => 'Cardinalità';

  @override
  String get detailContract => 'Contratto';

  @override
  String get detailContractRevision => 'Revisione del contratto';

  @override
  String get detailTechnicalReferencesAndProvenance =>
      'Riferimenti tecnici e provenienza';

  @override
  String get contractMembersUnavailable =>
      'Nessun elemento pubblicato del contratto disponibile.';

  @override
  String get contractOperations => 'Operazioni';

  @override
  String get contractTools => 'Strumenti';

  @override
  String get contractSkills => 'Competenze';

  @override
  String get contractInput => 'Ingresso';

  @override
  String get contractOutput => 'Uscita';

  @override
  String get contractMetadata => 'Metadati';

  @override
  String get contractMethod => 'Metodo';

  @override
  String get contractPath => 'Percorso API';

  @override
  String get contractOperationId => 'ID operazione';

  @override
  String get contractToolName => 'Nome strumento';

  @override
  String get contractSkillId => 'Identificativo competenza';

  @override
  String get contractAgentVersion => 'Versione agente';

  @override
  String get contractProtocolVersion => 'Versione protocollo';

  @override
  String get contractInteractionMode => 'Modalità di interazione';

  @override
  String get contractTransport => 'Trasporto';

  @override
  String get contractInputModes => 'Modalità di ingresso';

  @override
  String get contractOutputModes => 'Modalità di uscita';

  @override
  String get contractProtocol => 'Protocollo';

  @override
  String get contractNoFields => 'Nessun campo dichiarato.';

  @override
  String get contractSchemaUnavailable =>
      'Campi strutturati non dichiarati o non disponibili da questa fonte.';

  @override
  String get contractPartialSchema =>
      'Sono mostrati solo i campi dichiarati supportati.';

  @override
  String get contractFieldName => 'Nome';

  @override
  String get contractDataType => 'Tipo di dato';

  @override
  String get contractRequired => 'Obbligatorio';

  @override
  String get contractUnknown => 'Sconosciuto';

  @override
  String get contractYes => 'Sì';

  @override
  String get contractNo => 'No';

  @override
  String get contractAllowedValues => 'Valori consentiti';

  @override
  String get contractParameter => 'Parametro';

  @override
  String get contractRequestBody => 'Corpo della richiesta';

  @override
  String get contractResponseBody => 'Corpo della risposta';

  @override
  String get contractDeclaredSchema => 'Schema dichiarato';

  @override
  String get detailSourceId => 'ID origine';

  @override
  String get detailSourceRevision => 'Revisione di origine';

  @override
  String get detailBindingRevision => 'Revisione del collegamento';

  @override
  String get detailTarget => 'Concetto aziendale';

  @override
  String get detailProviderField => 'Campo o capacità del provider';

  @override
  String get detailBusinessSource => 'Fonte aziendale';

  @override
  String get detailEnterpriseCatalog => 'Catalogo aziendale';

  @override
  String get detailKarabakomNative => 'Karabakom nativo';

  @override
  String get detailSourceUnavailable => 'Fonte non disponibile';

  @override
  String get detailUnnamedResource => 'Risorsa senza nome';

  @override
  String get detailEdition => 'Edizione';

  @override
  String get detailOntology => 'Ontologia';

  @override
  String get detailCategory => 'Categoria';

  @override
  String get detailEvidence => 'Evidenze';

  @override
  String get detailSelector => 'Selettore';

  @override
  String get detailInstance => 'Istanza';

  @override
  String detailInstanceReference(String reference) {
    return 'Istanza · rif. $reference';
  }

  @override
  String get detailAuthorizedCapabilities => 'Capacità autorizzate';

  @override
  String get detailLastHeartbeat => 'Ultimo segnale';

  @override
  String get detailEventSupersession => 'Sostituzione';

  @override
  String get detailExpiration => 'Scadenza';

  @override
  String get detailEvent => 'Evento';

  @override
  String get detailTime => 'Ora';

  @override
  String get detailEventId => 'ID evento';

  @override
  String get detailAffectedResource => 'Risorsa interessata';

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
  String get loadingProviderDetail => 'Caricamento dettagli provider';

  @override
  String get providerUnavailableInView =>
      'Provider non disponibile in questa vista.';

  @override
  String get providerDetailLoadFailed =>
      'Impossibile caricare il provider. Aggiorna per riprovare.';

  @override
  String get noProviderSections =>
      'Nessuna sezione del provider disponibile in questa vista.';

  @override
  String get noProviderCapabilities =>
      'Nessuna capacità visibile in questa vista.';

  @override
  String get noProviderContracts =>
      'Nessun contratto visibile in questa vista.';

  @override
  String get noProviderMappings =>
      'Nessuna associazione semantica pubblicata visibile in questa vista.';

  @override
  String get noVisibleInstances => 'Nessuna istanza visibile rilevata.';

  @override
  String get runtimeObservationUnavailable =>
      'Osservazione in esecuzione non disponibile.';

  @override
  String get noProviderHistory =>
      'Nessuna pubblicazione visibile in questa vista.';

  @override
  String get technicalReferenceCopied => 'Riferimento tecnico copiato.';

  @override
  String providerLastUpdated(String time) {
    return 'Ultimo aggiornamento $time';
  }

  @override
  String runtimeObservedAt(String time) {
    return 'Rilevato alle $time';
  }

  @override
  String runtimeObservationAttempted(String time) {
    return 'Tentativo di rilevamento alle $time';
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
    return 'Copia $field';
  }

  @override
  String get searchProviders => 'Cerca provider';

  @override
  String get allOrigins => 'Tutte le origini';

  @override
  String get allDomains => 'Tutti i domini';

  @override
  String get allStatuses => 'Tutti gli stati';

  @override
  String get visibility => 'Visibilità';

  @override
  String get currentProviders => 'Provider attuali';

  @override
  String get withdrawnProviders => 'Provider ritirati';

  @override
  String get refresh => 'Aggiorna';

  @override
  String get columnLease => 'Validità';

  @override
  String get columnProvider => 'Provider';

  @override
  String get columnOrigin => 'Origine';

  @override
  String get columnDomain => 'Dominio';

  @override
  String get columnLastUpdated => 'Ultimo aggiornamento';

  @override
  String get originNative => 'Nativa';

  @override
  String get originOpenApi => 'OpenAPI';

  @override
  String get originMcp => 'MCP';

  @override
  String get originA2a => 'A2A';

  @override
  String get domainBanking => 'Banche';

  @override
  String get domainInsurance => 'Assicurazioni';

  @override
  String get domainManufacturing => 'Industria';

  @override
  String get domainUnclassified => 'Non classificato';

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
      'Impossibile caricare i provider. Verifica la connessione e aggiorna.';

  @override
  String get leaseRefreshUnavailable =>
      'Impossibile aggiornare la validità. Premi Aggiorna per ricaricare la pagina.';

  @override
  String get emptyProviders => 'Nessun provider attualmente pubblicato.';

  @override
  String get noMatchingProviders => 'Nessun provider corrisponde ai filtri.';

  @override
  String get selectCapabilityForSection =>
      'Seleziona una capacità per vedere questa sezione.';

  @override
  String get loadingProviders => 'Caricamento provider';

  @override
  String get pageSize => 'Righe per pagina';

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
  String get aiProvidersTab => 'Provider';

  @override
  String get aiUsageTab => 'Utilizzo';

  @override
  String get aiActivationNote =>
      'L’attivazione seleziona un provider. Approva separatamente la condivisione dei dati di registrazione in Utilizzo.';

  @override
  String get aiAssistance => 'Assistenza IA';

  @override
  String get aiMatching => 'Assistenza alla registrazione';

  @override
  String get aiMatchingHelp =>
      'Karabakom cerca prima una corrispondenza automatica. Con la tua approvazione, l’IA può aiutare a chiarire i significati aziendali irrisolti.';

  @override
  String get aiSharing => 'Condivisione dei dati';

  @override
  String get aiPermission => 'Consenti la condivisione con questo provider';

  @override
  String get aiProjection =>
      'I metadati semantici v2 includono nomi, sintesi e descrizioni delle operazioni, nomi, titoli, descrizioni e tipi dei campi, formati, nomi degli elementi superiori, ruoli, indicatori di uscita scalare e definizioni idonee preselezionate dalle ontologie standard e dal catalogo aziendale. Le proposte possono includere nomi, etichette, sinonimi, definizioni aziendali, descrizioni di capacità e proprietà e tipi semantici. Sono esclusi credenziali, esempi, schemi, valori in esecuzione, ID interni, cataloghi completi, grafi e messaggi integrali.';

  @override
  String get aiFuture =>
      'Consenti la condivisione automatica con questo provider e modello per le future registrazioni idonee da tutte le fonti installate, comprese le definizioni idonee del catalogo aziendale. Il cambio o la disattivazione del provider revoca il permesso.';

  @override
  String get aiExcluded =>
      'I controlli sul testo potrebbero non rilevare informazioni riservate. La revoca non recupera i dati già inviati.';

  @override
  String get aiResponsibility =>
      'Conferma che i testi idonei possano uscire dall’installazione e che siano accettabili l’account destinatario, la conservazione, l’uso per addestramento, la localizzazione dei dati e i subfornitori. Revoca il permesso in caso di variazioni.';

  @override
  String get aiWhatShared => 'Quali dati vengono condivisi?';

  @override
  String get aiTransportLimit =>
      'Connessioni di trasporto · Massimo 10 per l’intero server';

  @override
  String get aiConfirmSharing => 'Consentire la condivisione futura?';

  @override
  String get aiAgree => 'Accetto';

  @override
  String get triageRestricted =>
      'Condivisione bloccata. Verifica nomi, descrizioni e idoneità del catalogo oppure risolvi localmente.';

  @override
  String get aiLimits => 'Limiti di elaborazione';

  @override
  String get aiConcurrency => 'Richieste IA simultanee';

  @override
  String get aiQueue => 'Attività in attesa';

  @override
  String get aiAdvanced => 'Impostazioni avanzate';

  @override
  String get aiDeadline => 'Durata totale inclusa l’attesa (secondi)';

  @override
  String get aiShortlist => 'Proposte per elemento';

  @override
  String get aiTokens => 'Token in uscita per chiamata';

  @override
  String get aiRetries => 'Nuovi tentativi per limiti di capacità locale';

  @override
  String get aiDisabledStatus => 'Disabilitata';

  @override
  String get aiMissingProvider => 'Nessun provider attivo';

  @override
  String get aiApprovalNeeded => 'Serve l’approvazione per condividere i dati';

  @override
  String get aiIncomplete => 'Configurazione incompleta';

  @override
  String get aiReadyStatus => 'Pronta';

  @override
  String get aiUnavailableStatus => 'Assistenza bloccata in produzione';

  @override
  String get aiLockedStatus =>
      'Finché il blocco in produzione è attivo, le impostazioni salvate non possono avviare richieste IA.';

  @override
  String get aiSelectProvider => 'Attiva una configurazione in Provider.';

  @override
  String get aiBlockedProvider =>
      'Verifica la configurazione attiva e i permessi di rete in Provider.';

  @override
  String get aiNeedConsent =>
      'Verifica la destinazione e approva separatamente la condivisione.';

  @override
  String get aiSavedStatus => 'Stato salvato';

  @override
  String get aiSavedUsage => 'Impostazioni di utilizzo salvate.';

  @override
  String get aiStaleUsage =>
      'Configurazione modificata. La bozza non è stata applicata. Ricarica e verifica provider e impostazioni aggiornati prima di decidere di nuovo.';

  @override
  String get aiUnknownUsage =>
      'Esito del salvataggio incerto. Ricarica e verifica le impostazioni salvate prima di riprovare.';

  @override
  String get aiRetryUsage =>
      'Impossibile caricare le impostazioni. Ricarica per riprovare.';

  @override
  String get aiInvalidUsage =>
      'Impostazioni rifiutate. Verifica limiti e permesso di condivisione.';

  @override
  String get aiSaveUsage => 'Salva';

  @override
  String get aiDraftUsage => 'Modifiche non salvate';

  @override
  String get aiRangeError => 'Valore fuori dai limiti';

  @override
  String get aiCurrentDestination => 'Destinazione attiva';

  @override
  String get aiChanges => 'Modificata dall’ultimo caricamento';

  @override
  String get aiLastKnown => 'Ultimo stato noto';

  @override
  String get aiUpdatedUsage =>
      'Impostazioni aggiornate caricate. Verificale prima di modificarle.';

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

  @override
  String get triageAdminEmpty =>
      'L’amministratore locale non può esaminare le eccezioni private. Per verificarle, accedi con un account autorizzato alla revisione.';
}
