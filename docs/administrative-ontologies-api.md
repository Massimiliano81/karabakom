# D34.3 — Local ontology administration

24 December 2026 · [Approved functional design](analysis/d34-2-ontologies.md) · [Roadmap](../ROADMAP.md#d34-administrative-ontology-management) · [Setup](domain-setup.md)

The local administrator can enumerate, inspect and validate packaged ontology roots and retain a reviewed edition for later activation. Installation means recording a validated inactive edition whose bytes are already on the host. It does not copy an artifact, install Java code, enable a root or change the semantic head. Supply only trusted, rights-cleared local distributions. A license string is provenance, not legal clearance.

## HTTP contract

Use HTTPS and a live post-bootstrap Local Administrator session. Desktop sends the administrative bearer token. Browser writes require the configured origin, session cookie and CSRF header. Operator and provider identities cannot substitute for this session. The handler checks authorization again before commit and before returning data. No query strings. POST takes a flat JSON object, at most 8,192 bytes except for the two customer import routes. Responses use no-store. Never log the token, cookie or raw requests.

| Method and path under `/api/v1/admin/ontologies` | Input | Result |
| --- | --- | --- |
| GET collection | None | Effective composition, inventory revision, first 16 summaries and nextOffset if present. |
| POST /page | revision, offset | A page at a multiple of 16. Use the returned nextOffset. |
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
- Startup checks the TDB2 composition against the verified lock. Applying a different lock alone to an existing store would fail that check. No hot swap or automatic startup promotion is supported. Future activation must coordinate the persistent composition, import closure, impact on existing decisions and recovery, then report effective state only after verified reopen. Until D34.6, the current verified composition remains effective across restarts.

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
2. Review `preview.edition`, including the ontology and version IRIs, license and coordinates. Coordinates carry the source SHA-256, language declaration and distinct statement counts for english, untagged and other. Dependencies are resolved only against identities in the verified running lock. For this preview, candidate is the file digest. The running composition stays unchanged.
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

- [Offline reader](../libraries/karabakom-setup/src/main/java/org/karabakom/setup/ExternalOntology.java) accepts one named owl:Ontology, an HTTPS root with a lowercase host and simple path, and one owl:versionIRI formed by appending a slash and version identifier. Additional subjects must be named fragments of that root. Reserved and overlapping namespaces are refused. Only root-level owl:imports already available in the active composition can be referenced. No external dependency installation or code loading.
- Up to 128 KiB decoded and 2,048 distinct triples. No blank nodes, archives, quoted triples or explicitly typed literals. The profile rejects the sequences `<<` and `^^` anywhere in the file. The existing receipt size and count limits also apply.
- Count rdfs:label and SKOS prefLabel, altLabel and hiddenLabel. Explicit English and variants count as English. Preserve all original bytes, including explicit other languages, without translation or detection. Other tags remain excluded from English evidence. At least one English or confirmable untagged label is required. No terms are admitted to English-3 here. OWL consistency, semantic identity and activation require later checks.
- HTTP 422 identifies invalid syntax, edition, namespace, label, declaration, absent English evidence or missing imports. A duplicate edition, missing confirmation or changed review returns 409. Invalid fields or Base64 return 400. A decoded file over the limit within the request envelope returns 413. No source body is returned in error responses. See [storage and rollback](enterprise-persistence.md#ontology-staging).

### D34.4 verification

24 December 2026 · [Baseline](https://github.com/Massimiliano81/karabakom/tree/ee6096bcd3482125cf3b29d1658feb4a1f76b18b)

Level 2 focused verification with the Java 27 command above passed 141 tests (28 setup, 97 persistence, 16 server), zero skipped. The [administrative regression](../libraries/karabakom-server/src/test/java/org/karabakom/registration/AdministrativeHttpTest.java) covers syntax, permission, missing imports, namespace collisions, size, mixed tags, missing confirmations, changed bytes, stale writes, duplicates, preserved composition, reopen and a fully tagged successor.

A disposable packaged HTTPS run counted 18 English, five untagged and two Italian labels. An unauthenticated preview returned 401. Missing confirmation and replay returned 409. Across process restart the customer source and packaged BFO were installed, Native remained active and the accepted lock stayed byte-identical. A separate offline change to the stored source literal caused reopen to fail with ONTOLOGY_SOURCE. This tests logical corruption only. Full qualification, physical failure recovery, independent review, Windows and Flutter remain outside this evidence.
