# D34.3 — Local ontology administration

24 December 2026 · [Approved functional design](analysis/d34-2-ontologies.md) · [Roadmap](../ROADMAP.md#d34-administrative-ontology-management) · [Setup](domain-setup.md)

The local administrator can enumerate, inspect and validate packaged ontology roots and retain a reviewed edition for later activation. Installation means recording a validated inactive edition whose bytes are already on the host. It does not copy an artifact, install Java code, enable a root or change the semantic head. Supply only trusted, rights-cleared local distributions. A license string is provenance, not legal clearance.

## HTTP contract

Use HTTPS and a live post-bootstrap Local Administrator session. Desktop sends the administrative bearer token. Browser writes require the configured origin, session cookie and CSRF header. Operator and provider identities cannot substitute for this session. The handler checks authorization again before commit and before returning data. No query strings. POST takes a flat JSON object, at most 8,192 bytes except for the two customer import routes. Responses use no-store. Never log the token, cookie or raw requests.

| Method and path under `/api/v1/admin/ontologies` | Input | Result |
| --- | --- | --- |
| GET collection | None | Effective composition, inventory revision, first 16 summaries and nextOffset if present. |
| POST /page | revision, offset and optional query, kind, state | A page at a multiple of 16. Use the returned nextOffset. |
| POST /detail | revision, distribution, entry | Selectable root, aliases, coordinates, artifact, license, ontology and version IRIs, required distributions and explicit prerequisites. |
| POST /preview | revision, distribution, entry | Current and candidate compositions, reviewed edition, transitive descriptor dependencies, resolved document count and digest. |
| POST /install | revision, distribution, entry, accept | Set accept to the reviewed digest. The server validates again and appends the private receipt only on an exact match. |
| POST /history | revision, offset | Start at zero. Each receipt records a unique event ID, UTC time, actor, inventory identity and reviewed preview. Stable receipt-ID order. |

Example for a host explicitly provisioned with the optional BFO distribution. Read the current revision, then send the following body to /preview. Substitute the actual revision and present the resolved dependencies and exact edition to the administrator. Only after explicit confirmation add the returned digest as the string field `accept` to the same body and POST to /install.

```json
{"revision":"<current revision>","distribution":"bfo","entry":"default"}
```

Read the collection again after a write. A successful response is HTTP 200. Malformed commands return 400, an invalid session 401, an unavailable administrative context 403 and an unknown route or edition 404. On 409 refresh before making a new decision. Native and active roots are protected. A distribution already explicitly configured cannot be replaced or silently enabled here. The handler refuses oversized projections with 413, invalid candidate input with 422 and overlapping validations with 429. On 503, timeout or lost acknowledgement, inspect history before retrying. Never infer activation from a receipt.

## State and recovery

- [Inventory](../libraries/karabakom-setup/src/main/java/org/karabakom/setup/OntologyInventory.java) groups equivalent descriptor entries. The preferred alias is default when present. ACTIVE identifies an explicitly selected root verified against the running lock. A document can also be loaded through imports. See loadedDocument before drawing conclusions about its use. INSTALLED requires a matching staging receipt for the same inventory. Other local roots are AVAILABLE. An inventory change conservatively requires renewed review. Historical receipts remain accessible.
- [The handler](../libraries/karabakom-server/src/main/java/org/karabakom/registration/OntologyAdministration.java) uses one isolated validation at a time outside the TDB2 writer. Setup checks the accepted intent and lock, verifies the candidate with the existing offline resolver and closes it. Keep the installation directory and classpath stable during operation. Treat offline operator edits as maintenance requiring a new session and restart.
- [Persistence](enterprise-persistence.md#ontology-staging) serializes compare-and-append under the existing store owner. Two writers cannot commit against one prior inventory. The receipt is the installation audit record. No additional dependency becomes installed or active. The response ceiling is 65,536 bytes, preview evidence is capped at 3,500 bytes to keep receipt pages bounded and the installation retains up to 256 receipts. The limit stops new writes without deleting history.
- Startup checks the TDB2 composition against the verified lock. Applying a different lock alone to an existing store would fail that check. D34.6 coordinates changes at verified reopen using a separate durable decision. Staging alone never activates a root.

D34.4 adds customer imports below. Semantic integration belongs to D34.5, lifecycle changes to D34.6 and production Studio controls to D34.7. No AI or provider workflow changes.

## D34.3 verification

24 December 2026 · [Baseline](https://github.com/Massimiliano81/karabakom/tree/2389ea251bd7c214653928338dd0a877234c8ab5)

Level 2 focused verification covers setup, persistence and the administrative session boundary. Run with Java 27 and a populated Maven cache.

```sh
mvn -o -B -ntp -pl libraries/karabakom-server -am package \
  '-Dtest=InstallationTest,LocalAdministratorTest,IdentityProviderConfigurationTest,AdministrativeHttpTest,AiProvidersTest,StoreTest,TransactionFailureTest,OfferingRecordsTest,PersistenceExecutionTest,ProviderReadBudgetTest,Tdb2TermCompatibilityTest,QualificationEvidenceCodecTest' \
  -Dsurefire.failIfNoSpecifiedTests=false
```

140 tests passed (28 setup, 97 persistence, 15 server). Cases include protected Native, alias deduplication, CSRF, invalid and expired authority, duplicate fields, lock drift, wrong acceptance digest, conflicting writes and reopen.

A separate disposable HTTPS run against the packaged server used a temporary certificate and a local BFO distribution. An unauthenticated read returned 401. Preview and acceptance changed BFO from AVAILABLE to INSTALLED. Replay returned 409. After process restart the receipt remained visible, Native remained ACTIVE and the accepted lock was unchanged. BFO is a test dependency only for the server module.

This evidence excludes full qualification, independent review, Windows, Studio integration, physical failure recovery and release authorization.

## D34.4 customer imports

Use the same Local Administrator session and inventory revision. The following two POST routes under `/api/v1/admin/ontologies` accept up to 180,224 bytes of flat JSON. The service never fetches a supplied URL. Use only material authorized for local storage.

1. POST `/import/preview` with `revision`, `name`, `license`, `language` and `source`. Supply the original UTF-8 N-Triples file as standard Base64 in source. Use a short ASCII name and license identifier such as Internal or Apache-2.0. Choose TAGGED for existing tags or ENGLISH to declare English for all untagged labels in this exact edition.
2. Review `preview.edition`, including the ontology and version IRIs, license and coordinates. Coordinates carry the source SHA-256, language declaration and distinct statement counts for english, untagged and other. Dependencies must resolve to the baseline or to a previously installed customer edition by its exact version IRI. For this preview, candidate is the file digest. The running composition stays unchanged.
3. If `requiresEnglishConfirmation` is true, the review remains pending until the administrator has verified every untagged label. If needed, preview again with ENGLISH. Cancel by discarding the preview. No pending file or receipt is stored on the server. An edition mixing languages without tags needs correction at the source.
4. POST `/import/install` with the identical preview inputs plus the returned top-level `accept` value, boolean `confirmRights` set to true and boolean `confirmEnglish` matching the requirement above. Rights confirmation attests to provenance, namespace authority and permission to store this material. It is an administrator assertion. No remote ownership or licensing check occurs. The server repeats validation and checks the inventory revision under the writer. Changing the edition, source bytes, declaration or inventory requires renewed review.
5. Refresh inventory and history. The receipt contains importDecision, actor, time, source evidence and the reviewed composition. The original source remains private. An installed edition is inactive even across a restart. Further editions may coexist under the same root with distinct version IRIs. An external receipt records retained bytes independently of changes to packaged descriptors. Revalidate dependencies before any future activation.

Example of a minimal file for the ENGLISH declaration.

```nt
<https://factory.example/maintenance> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Ontology> .
<https://factory.example/maintenance> <http://www.w3.org/2002/07/owl#versionIRI> <https://factory.example/maintenance/1.0> .
<https://factory.example/maintenance#Pump> <http://www.w3.org/2000/01/rdf-schema#label> "Pump"@en-GB .
<https://factory.example/maintenance#Pump> <http://www.w3.org/2004/02/skos/core#altLabel> "Water pump" .
<https://factory.example/maintenance#Pump> <http://www.w3.org/2000/01/rdf-schema#label> "Pompa"@it .
```

### Supported profile and limits

- [Offline reader](../libraries/karabakom-setup/src/main/java/org/karabakom/setup/ExternalOntology.java) accepts one named owl:Ontology, an HTTPS root with a lowercase host and simple path, and one owl:versionIRI formed by appending a slash and version identifier. Additional subjects must be named fragments of that root. Reserved and overlapping namespaces are refused. Only root-level owl:imports are accepted. A customer dependency must already be staged and use its exact version IRI. No downloads or code loading.
- Up to 128 KiB decoded and 2,048 distinct triples. No blank nodes, archives, quoted triples or explicitly typed literals. The profile rejects the sequences `<<` and `^^` anywhere in the file. The existing receipt size and count limits also apply.
- Count rdfs:label and SKOS prefLabel, altLabel and hiddenLabel. Explicit English and variants count as English. Preserve all original bytes, including explicit other languages, without translation or detection. Other tags remain excluded from English evidence. At least one English or confirmable untagged label is required. No terms are admitted to English-3 here. OWL consistency, semantic identity and activation require later checks.
- HTTP 422 identifies invalid syntax, edition, namespace, label, declaration, absent English evidence or missing imports. A duplicate edition, missing confirmation or changed review returns 409. Invalid fields or Base64 return 400. A decoded file over the limit within the request envelope returns 413. No source body is returned in error responses. See [storage and rollback](enterprise-persistence.md#ontology-staging).

### D34.4 verification

24 December 2026 · [Baseline](https://github.com/Massimiliano81/karabakom/tree/ee6096bcd3482125cf3b29d1658feb4a1f76b18b)

Level 2 focused verification with the Java 27 command above passed 141 tests (28 setup, 97 persistence, 16 server), zero skipped. The [administrative regression](../libraries/karabakom-server/src/test/java/org/karabakom/registration/AdministrativeHttpTest.java) covers syntax, permission, missing imports, namespace collisions, size, mixed tags, missing confirmations, changed bytes, stale writes, duplicates, preserved composition, reopen and a fully tagged successor.

A disposable packaged HTTPS run counted 18 English, five untagged and two Italian labels. An unauthenticated preview returned 401. Missing confirmation and replay returned 409. Across process restart the customer source and packaged BFO were installed, Native remained active and the accepted lock stayed byte-identical. A separate offline change to the stored source literal caused reopen to fail with ONTOLOGY_SOURCE. This tests logical corruption only. Full qualification, physical failure recovery, independent review, Windows and Flutter remain outside this evidence.

## D34.5 semantic preview

The Local Administrator can evaluate one retained customer edition alongside the running standard graphs before activation. A request requires the same post-bootstrap HTTPS session, browser CSRF protection and current inventory revision as the other ontology routes. Choose the receipt from an installed customer row. The server verifies the immutable receipt, file hash, current lock, dependencies, inventory and composition before using the source. It holds the TDB2 reader only to copy the retained file. Neither operation creates a canonical record, changes a provider proposal, publishes a capability or changes discovery.

| POST route under `/api/v1/admin/ontologies` | Flat JSON fields | Response |
| --- | --- | --- |
| `/semantics` | revision, receipt, offset | Start at 0. Read up to 16 evidence rows and follow nextOffset. |
| `/match` | revision, receipt, category, query, optional description | A private English-3 decision for SCHEMA or PROPERTY. Query and optional description each accept up to 256 characters. |

A query supplies identifier evidence. A separate description can corroborate or contradict it. An exact label alone does not establish a strong match. Both responses include the scope, receipt, revision, candidate composition and edition, policy, selected customer concept count and sharedLabels count. The latter counts affected evidence rows. A probe searches the combined scope, so check the proposal edition before attributing a result to the customer file. A strong proposal alone grants no permission to reuse a meaning. The 8 KiB command and 64 KiB response limits apply. Validation and preview share one slot. Index construction and matching use a two-second cooperative deadline. On 409 refresh a stale revision or investigate the named conflict. On 413 inspect the edition bounds. On 429 or 503 retry later. No partial result is returned on a limit failure.

### English evidence and identity

- [The reader](../libraries/karabakom-setup/src/main/java/org/karabakom/setup/ExternalOntology.java) accepts only the pinned source. Each term needs a named RDF subject, a supported explicit type and at least one usable English label, alternative or synonym. English-3 recognizes OWL and RDFS classes, SKOS concepts, OWL object and datatype properties and RDFS datatypes. For the D34.4 example, add the following assertion to the file before import to make Pump a typed candidate.

```nt
<https://factory.example/maintenance#Pump> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Class> .
```

- [The candidate index](../libraries/karabakom-engine/src/main/java/org/karabakom/engine/matching/CustomerVocabulary.java) preserves the subject IRI and pins the edition to the reviewed preview digest. A successor with the same subject retains its IRI and receives a distinct edition. Each preview selects only one receipt. English tags and variants are admitted. The edition-specific confirmation covers only untagged rdfs:label, skos:prefLabel, skos:altLabel and skos:hiddenLabel. It cannot grant other untagged annotations, including definitions and comments. Explicit other languages remain in the original file. Untyped, foreign-only and identifier-only subjects do not become customer candidates. A valid installation can yield zero concepts.
- Each evidence row gives the source IRI, semantic types, lexical value, predicate, role, original language, normalized phrase and admission reason. Derived identifiers and initials remain internal to English-3. Shared normalized labels across different IRIs or incomplete exact postings set reviewRequired. Distinct IRIs remain distinct. A conflicting indexed IRI blocks the preview with CANONICAL_IDENTITY_CONFLICT. Customer assertions of owl:sameAs, owl:equivalentClass, owl:equivalentProperty or skos:exactMatch require separate stewardship and block the preview with CANONICAL_REVIEW_REQUIRED.
- A Local Administrator session provides no enterprise namespace grants. Its preview scope is STANDARD_AND_SELECTED_CUSTOMER_PREVIEW. The shared index adapter preserves a supplied authorized vocabulary scope and snapshot. An installed customer preview needs its imported versions active. The selected family replaces its current edition in this private preview only. An administrative preview cannot clear conflicts in unseen namespaces. Existing [catalog governance](enterprise-semantic-catalog.md) retains authority over canonical reuse and resolution. Before activation, D34.6 checks the intended composition and blocks unresolved impact. The preview creates no durable approval or activation token.

### D34.5 verification

24 December 2026 · [Baseline](https://github.com/Massimiliano81/karabakom/tree/d279b273c0e010c5c71c21a8c985a9501f1a4e6d)

Level 2 focused verification on Java 27. Use the same Maven command as D34.3, selecting the following tests.

```text
InstallationTest,LocalAdministratorTest,IdentityProviderConfigurationTest,AdministrativeHttpTest,AiProvidersTest,StoreTest,TransactionFailureTest,OfferingRecordsTest,PersistenceExecutionTest,ProviderReadBudgetTest,Tdb2TermCompatibilityTest,QualificationEvidenceCodecTest,CustomerVocabularyTest,MatchingInputTest,TechnicalMatchingInputTest,MatchingProfileTest,MatchingEligibilityTest,EnterpriseMatchingIndexTest,EnglishCatalogAssessmentTest,CanonicalResolutionTest,CapabilityUniquenessTest,CatalogRegistryTest,SemanticOntologySourceTest,HybridMatchingTest
```

217 distinct tests passed with no skips (7 engine, 28 setup, 97 persistence, 1 integration, 68 registry and 16 server). The 16 server tests were rerun successfully after adding optional description input. Coverage includes [typed English evidence, scope, overlap and prohibited identity claims](../libraries/karabakom-engine/src/test/java/org/karabakom/engine/matching/CustomerVocabularyTest.java), exact successor pins, explicit negation, stale reads and separation from the ordinary index.

A disposable packaged HTTPS run used 25 typed subjects with 18 explicitly English labels, five confirmed untagged labels and two Italian labels, plus one English definition. The preview yielded 23 customer concepts and 24 evidence rows on two pages. Pump 20 alone produced AMBIGUOUS. Adding “Transfers hydraulic fluid” produced STRONG_EVIDENCE with INDEPENDENT_CORROBORATION. Both pages and decisions were identical after process restart. The lock remained unchanged and Native remained active.

Full qualification, independent review, production activation, Windows and Flutter are outside this evidence.

## D34.6 lifecycle and dependencies

The verified YAML and lock remain the fixed installation baseline. Native stays active. The following actions manage editions installed through the administrative API. Baseline roots have no staging receipt and cannot be removed here. Keep a consistent [backup](enterprise-persistence.md#ontology-lifecycle) before the first change.

Use the same authenticated post-bootstrap Local Administrator HTTPS session, browser CSRF protection and flat JSON format as above. The inventory revision covers staging receipts and the latest lifecycle event. Read the inventory again after every decision. The collection returns baseComposition and effective composition separately. A pendingRestart digest identifies a decision waiting for the next exclusive store open. Effective states remain unchanged until the owner verifies and applies it.

| POST route under `/api/v1/admin/ontologies` | Fields | Result |
| --- | --- | --- |
| `/plan` | revision, receipt, action, reason | Read-only plan and exact accept digest. The reason is retained in history. Do not include credentials or confidential source data. |
| `/apply` | Same fields plus accept and boolean confirmDependencies | Rebuild, compare, recheck authority and persist the decision. A composition change returns PENDING_RESTART. |
| `/cancel` | revision, accept | Cancel the still-pending decision by its exact digest before the next open. |
| `/events` | revision, offset | Start at zero and follow nextOffset. Four ordered lifecycle events per page. Installation receipts remain under /history. |

Example request to plan activation.

```json
{"revision":"<current revision>","receipt":"<installed receipt UUID>","action":"ACTIVATE","reason":"Enable the maintenance vocabulary"}
```

Check the exact current and candidate composition, head, selected receipt and intended active receipt list. Look up all selection.additional receipts in the inventory and inspect selection.required for resolved imports and packaged distribution requirements. The accept digest covers this exact set. Set confirmDependencies to true only after reviewing all dependencies. Cancel an unsubmitted review by discarding it. Refusal or stale evidence leaves the effective state unchanged.

| Action | Preconditions and outcome |
| --- | --- |
| ACTIVATE | An installed inactive edition with no active edition of the same root. The plan includes any additionally required, previously installed customer versions transitively. |
| DEACTIVATE | An active managed root with no remaining active dependent. It returns to INSTALLED. Dependencies remain active until separately removed. |
| UPGRADE | A separately installed replacement of the same ontology IRI. Review the exact version IRIs. The administrator chooses the successor without ordering arbitrary version strings. Only the successful switch retires the predecessor. An active dependent pinned to the predecessor blocks the switch. |
| RETIRE | An inactive installation. The irreversible logical retirement takes effect immediately and preserves the source and decisions. Retired editions cannot be activated. |

### Operating limits

- The first implementation permits changes on a store with no unresolved semantic usage. Existing semantic membership or historical pins, private proposals, steward decisions, acquisition data, registration activity beyond initialization markers, and prior offline migration history block the change with IMPACT_UNRESOLVED. This conservative check can also block unrelated changes. No associations are migrated or removed. There is no override through this API.
- Exact customer dependency versions must have been staged earlier. Dependencies therefore form an ordered chain. Packaged roots still require offline setup validation and explicit setup prerequisites. Activation rebuilds the combined graph and English-3 index, checks typed customer evidence, identity collisions, conflicting equivalence assertions and shared normalized labels. This check is not an OWL consistency proof.
- One pending decision at a time, at most 16 active managed roots, 64 distinct declared dependencies, a 12,000-byte plan and 256 lifecycle events. Pending decisions reserve one completion slot. Limits stop writes without pruning evidence.
- A 409 response indicates stale state, a blocked dependency, invalid transition, conflict or missing confirmation. Check the returned reason and reread the inventory. Missing receipts return 404. Treat a timeout or 503 as an uncertain outcome. Read events before resubmitting.
- Restart the single owner after acceptance. Every exclusive open, including an offline tool opening the same store, can finalize a pending decision. Verify the effective composition, active editions and APPLIED event. A changed head or newly discovered usage yields REJECTED and keeps the previous composition. A damaged store or invalid previously effective configuration fails closed. No process restart is triggered by HTTP.

### D34.6 verification

24 December 2026 · [Baseline](https://github.com/Massimiliano81/karabakom/tree/02c4c69b27cb96aa95ea9f9515816a7dfecb28e4)

Level 2 focused qualification with Java 27. Use the same Maven command as D34.3 with these tests.

```text
InstallationTest,LocalAdministratorTest,IdentityProviderConfigurationTest,AdministrativeHttpTest,AiProvidersTest,StoreTest,TransactionFailureTest,OfferingRecordsTest,PersistenceExecutionTest,ProviderReadBudgetTest,Tdb2TermCompatibilityTest,QualificationEvidenceCodecTest,CustomerVocabularyTest,MatchingInputTest,TechnicalMatchingInputTest,MatchingProfileTest,MatchingEligibilityTest,EnterpriseMatchingIndexTest,EnglishCatalogAssessmentTest,CanonicalResolutionTest,CapabilityUniquenessTest,CatalogRegistryTest,SemanticOntologySourceTest,HybridMatchingTest,KnowledgeGraphTest,KnowledgeGraphIntegrationTest,SemanticEngineTest,InstalledSectorsTest,InstalledLexicalPolicyTest,AcquisitionStorageTest,ContractCompatibilityTest,ComparativeDiscriminationTest,EnterpriseVocabularyFeasibilityTest,MappingCompatibilityTest,ObservationCompatibilityTest,ReviewDefinitionTest,UsageEligibilityTest,OntologyLifecycleTest
```

304 distinct tests passed across focused runs, with no skips. Engine 44, setup 28, persistence 97, integration 1, registry 116 and server 18. The first registry run reported an unavailable private network interface in AcquisitionStorageTest. The supplied-bytes fixture now uses a fixed private peer and performs no outbound operation. All three acquisition storage tests passed on rerun with the original evidence and authorization assertions. Transport and production address checks did not change.

The [lifecycle test](../libraries/karabakom-server/src/test/java/org/karabakom/registration/OntologyLifecycleTest.java) covers cancellation, activation, replacement, retirement, historical composition pins and restoration of the base. The [HTTP and store regression](../libraries/karabakom-server/src/test/java/org/karabakom/registration/AdministrativeHttpTest.java) covers dependency confirmation, stale replay, lost authority, admission of reviewed English into the ordinary index and rejection of a pending change when a private proposal appears before restart.

The initial packaged restart exposed COMPOSITION_MISMATCH in registration startup. The registration service now checks the accepted base and obtains the verified effective context from the store. A disposable HTTPS rehearsal spanning seven process starts exercised two customer roots, an exact dependency pin, blocked removal and replacement, a successful upgrade after deactivation, retirement, packaged BFO activation and deactivation, and pagination of 15 events. Native stayed active and the base lock remained unchanged.

This record does not qualify live migration of a populated registry, physical storage failure, independent review, Windows, Flutter, complete provider-to-consumer qualification or a public release.

## D34.7 Studio administration

The maintainer accepted D34.6 with the documented restrictions on 24 December 2026. D34.7 adds English and Italian controls to Administration → Ontologies. Use the same post-bootstrap Local Administrator session for preview and confirmation. A session change invalidates the operation. Studio requests no provider credentials and uses no AI.

1. Search the inventory or select a type and status. Installed means inactive. Select an edition to inspect its license, requirements, active dependents and provenance. On narrow screens details replace the list. Use Back to return. Dependency links search the inventory. Check the exact version IRI before proceeding.
2. Review a local package or choose one UTF-8 customer .nt file up to 128 KiB. Preview sends the selected bytes to the configured server. Check namespace rights, language counts and dependencies. For untagged labels, return to the form and preview again with English selected only if every such label is English. Confirm rights and the applicable language declaration. Installation alone leaves matching unchanged.
3. Semantic preview tests a private schema or property match. Review candidate identity and score. This action neither confirms a registration nor publishes a capability.
4. Enter a reason and review the plan before changing state. Confirm additional activations together. Inspect the exact receipts and compositions in Technical details. An upgrade retires the prior edition when effective. Retirement of an inactive edition is immediate. The server blocks unresolved usage. No per-edition historical reference count is exposed. Never infer zero usage from an empty dependency list.
5. While a change is pending, cancel it or perform a controlled server restart. Studio never restarts the server. Refresh after reopening and check History for the effective result. On a conflict or timeout, refresh and check History before any new decision. No automatic write retry.

### Read projections

POST /page accepts an optional nonblank query of up to 256 characters, matched case-insensitively against name, version, distribution, entry and version IRI. The kind field accepts ALL, PACKAGED or CUSTOMER. The state field accepts ALL, AVAILABLE, INSTALLED, ACTIVE or RETIRED. Filters precede pagination. Counts reflect query and kind before the state restriction. Total includes the state restriction. Use offset zero after changing filters. History rejects these filters.

The collection and filtered pages expose pendingAction and pendingEdition alongside the pending digest when applicable. Detail adds installedAt, dependentNames and an optional active predecessor (replaces). Plan adds additionalNames. Events maps receipts to labels in names. Labels are for display only. Receipt IDs, the revision and the accepted digest remain authoritative. Existing response size limits still apply.

### D34.7 verification

Focused Level 3 evidence against D34.6 commit c2d21cd0. The changed HTTP projections, session-bound client, native file chooser integration, localization and shell navigation affect administrative reads and decision presentation. Authorization, lifecycle persistence, provider registration and matching rules are unchanged.

- The offline Maven server reactor package with AdministrativeHttpTest, OntologyLifecycleTest and AiProvidersTest passed 18 tests. A disposable HTTPS store exercised seven server starts and 15 lifecycle events.
- Flutter analysis and the release Web build with local resources under /studio/ passed. The build reported a Cupertino font warning and 448 existing untranslated messages. The new ontology strings have both English and Italian values.
- All six [focused tests](../frontend/test/ontologies_test.dart) passed. Coverage includes session binding, dependency consent, stale refusal without retry, language changes at narrow width, matching, history, cancellation, reviewed import bytes and dependency navigation.
- Chromium loaded the release assets through a local test route with a live disposable HTTPS backend. Local administrator login, inventory, customer detail, activation review, pending change, cancellation and installation history reached the real endpoints. This does not qualify packaged asset delivery or native file selection.
- Full Flutter suite **NOT PASS**. 142 passed and four image comparisons failed. The same four tests failed on D34.6 in the same environment. Across the eleven emitted image pairs, the three login images and pending access image matched the baseline render pixel for pixel. Differences in the seven administrative views were confined to the navigation region (x 32–196, y 532–672) containing the added menu item. Reference images remain unchanged.

Desktop builds, native picker behavior, independent review, maintainer visual acceptance and full integrated qualification remain open. No release approval is implied.
