# Registration API v1

The authenticated HTTPS application exposes registration and registry governance routes.
The former integration management routes have been removed during AR.0.1 cleanup.

The Java Provider SDK prepares immutable v1 envelopes, submits them over HTTPS and reads provider-owned receipts. [Integration guide and runnable consumer](provider-sdk.md)

The registration service accepts pending semantic descriptions for one verified installation. A successful receipt records intake against an enterprise snapshot. A retained Native binding is also validated and privately qualified during submission. By default an independent human confirms its complete association through Registry management. [Automatic approvals](semantic-registry.md#automatic-approvals) can route new deterministic proposals to a separate application authority. The application publisher then publishes the canonical offering. Discovery eligibility and runtime availability are checked separately. The contract applies to a REST service, MCP server, A2A agent or other digital asset using the same universal vocabulary. [OpenAPI contract](registration-v1.yaml)

```mermaid
flowchart LR
  Client -->|TLS 1.2 or 1.3| HTTP[RegistrationHttp]
  HTTP --> Service[RegistrationService]
  Service --> Security[ResourceServer]
  Service --> Policy[SubmissionPolicy and exact assignments]
  Service --> Inbox[RegistrationInbox]
  Inbox --> Validation[Selected installation and SHACL]
  Inbox --> TDB[TDB2 owner]
  TDB --> Pending[Private inbox graph]
  TDB --> Published[Snapshot graph membership]
```

## Installation and startup

Use Temurin 27 in a dedicated process. Prepare the accepted lock and existing TDB2 store following the setup and persistence guides. Configure an enabled local provider, external issuer and public verification keys in the same installation. Assign exact stable, revision and owned component identities under the provider's allowed namespace. Restart the process to activate policy changes. An empty assignment table denies resource creation. [Security configuration example](../config/security.example.yaml)

```yaml
  # Inside karabakom, alongside setup, persistence and security
  registration:
    version: 1
    max-pending: 10000
    assignments:
      'urn:fixture:native:asset': native
      'urn:fixture:native:asset:v1': native
```

Automatic Native qualification requires an explicitly configured `application-assessor` operator with `registry:validate` and `registry:read` grants over the admitted resources, `urn:karabakom:catalog:standard-read`, and each governed catalog namespace it may inspect. The application uses a separate short-lived internal identity and rechecks those grants when persisting evidence. Missing grants fail closed; the provider's submission grant never supplies qualification authority.

Native confirmation requires a distinct interactive reviewer with current `registry:read` and `registry:approve` grants over the complete association scope. Publication uses a separately configured `application-publisher` with `registry:publish` over the provider's affected resources. The `application-uniqueness` identity needs `registry:read` over the standard catalog and every active enterprise namespace; a missing namespace grant blocks confirmation without revealing restricted candidates. The reviewer sends the qualification revision UUID and association digest to the [Registry confirmation route](registry-v1.yaml). Publication follows automatically; a second publish request is not used.

Run with the Server JAR, its Maven runtime dependencies and the ontology distributions selected by the lock on the classpath. The second argument is the TCP port. Select local-reference for local tests or trusted-loopback-proxy to declare the deployment behind a same-host HTTPS terminator. These plaintext modes bind exclusively to IPv4 loopback. Select https for the direct TLS listener. [Certificate configuration and secure startup](platform-deployment.md) Startup verifies the JWKS and opens the store before binding. Process shutdown stops the listener and releases the store.

```powershell
java -cp $env:KARABAKOM_CLASSPATH org.karabakom.registration.RegistrationHttp C:\karabakom\installation 8090 local-reference
```

When using the legacy proxy mode, the operator must terminate HTTPS on the same trusted host, enforce its own quotas and timeouts, and protect the plaintext hop from untrusted local processes. The application ignores forwarded headers. Bearer credentials can be replayed until expiry. The reference process has no sender constraint or issuer-side introspection. Never put tokens, live business data or credentials in a description.

## HTTP operations

Obtain the exact composition from the context operation. PowerShell examples assume an authorized test token and the illustrated assignments.

```powershell
$api = 'http://127.0.0.1:8090'
$auth = @{Authorization = "Bearer $env:KARABAKOM_TOKEN"}
$context = Invoke-RestMethod "$api/api/v1/registration-context" -Headers $auth
$submit = $auth + @{'Registration-Version'='1'; 'Ontology-Composition'=$context.composition; 'Idempotency-Key'='asset-v1'}
$receipt = Invoke-RestMethod "$api/api/v1/registrations" -Method Post -Headers $submit -ContentType 'application/n-quads' -InFile 'asset.nq'
Invoke-RestMethod ($api + $receipt.location) -Headers $auth
```

Example contents of `asset.nq`

```nquads
<urn:fixture:native:asset> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <https://karabakom.org/karabakom/ontology/asset/Application> <urn:registration:assertions> .
<urn:fixture:native:asset:v1> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <https://karabakom.org/karabakom/ontology/core/ResourceVersion> <urn:registration:assertions> .
<urn:fixture:native:asset:v1> <https://karabakom.org/karabakom/ontology/core/isVersionOf> <urn:fixture:native:asset> <urn:registration:assertions> .
<urn:fixture:native:asset:v1> <https://karabakom.org/karabakom/ontology/core/versionIdentifier> "1" <urn:registration:assertions> .
```

| Operation | Exact permission | Success |
|---|---|---|
| POST /api/v1/registrations | registration:submit | 202 on commit, 200 on matching provider-scoped retry, both with Location |
| POST /api/v1/registrations/{openapi,mcp,a2a} | registration:submit, integration:write, integration:read | 202 on technical intake, 200 on exact replay |
| POST /api/v1/registrations/{openapi,mcp,a2a}/acquire | registration:submit, integration:write, integration:read | 202 after pinned acquisition and private qualification, 200 on exact retry |
| POST /api/v1/registrations/{mcp,a2a}/supplement | registration:submit, integration:write, integration:read | 202 after authorized evidence retention and qualification |
| GET /api/v1/registrations/{registrationId} | registration:read | 200 for a receipt owned by the authenticated issuer and local provider |
| GET /api/v1/registration-context | registration:context:read | Version, composition, selected entry points, release coordinates, format and limits |

The security library verifies the token before dispatch. It intersects local grants and signed scopes and rechecks context lifetime. Receipt lookup uses stored provider identity. Foreign and missing receipts receive the same 404. The public receipt exposes registrationId, status, provider, composition, digest, received and location.

## Offering triage commands

Use `POST /api/v1/registry/registrations/{registrationId}/triage` with the original receipt UUID, a signed human token, and `Content-Type: application/json`. Send flat JSON string values, including the offset. The independent operator needs registry read and approve authority on the receipt resources and standard catalog. The submitter, machines and the Local Administrator cannot act as this reviewer. A formal rejection remains a separate decision.

| Action | Required input and effect |
| --- | --- |
| LIST | Send `offset` equal to `"0"` initially. Subsequent requests use the returned `generation` and `nextOffset`. Inspect the mixed page of up to 25 offerings and select an individual TRIAGE entry. |
| TARGETS | Supply the exact pin below. Read typed selector IDs and paths, latest corrections and versions, and any resubmission request. Reading a correction also requires its vocabulary scope. |
| SEARCH | Supply the pin, typed `selector` and `query` (2–100 characters). Search active enterprise labels and descriptions. Returns up to 20 compatible authorized `items` with label, description, concept and edition, and `more` to request refinement. No mutation. |
| REQUEST_RESUBMISSION | Supply the pin and a nonblank `reason` of up to 512 characters. The writer records the actor, provider, time and correlation. A retry of the same command returns the original request. |
| SET_OVERRIDE | Supply pin, reason, `selector`, `concept` (canonical IRI), `edition` (exact active graph) and `version` (previous correction UUID for this selector, or `NONE` on first edit). Requires jurisdiction on the chosen vocabulary. |
| RETIRE_OVERRIDE | Supply pin, reason, selector and previous version. Retains the old decision and reason for audit. |
| REASSESS | Supply pin and reason. Re-evaluate the admitted evidence using current submitter, operator and vocabulary authority. Use after a relevant catalog change or to resume after a committed edit whose second-stage qualification was interrupted. |

A pin contains `generation`, `offset` (page start), `offering` from offeringId, `revision` from revisionId and `assessment` from assessmentId when present. Refresh the page after an edit or a 409. Never transfer a selector by label or position. Corrected offers still require independent confirmation, including when automatic approval is on.

In Studio, select a receipt under Registry → Triage. Review the counts and open the offering page. An independent operator can also look up a receipt by its original registration ID, including after the last exception has been resolved. Select a Triage row to request resubmission or correct a selector. Search by name or description and select a result. Enter a decision reason. Studio submits the selected identity and edition together. If the edition or revision changed, reload and select again. On a ready offering only existing active corrections can be revised or retired. Approval of a corrected proposal requires a different reviewer. In the published provider history, an authorized publication or revision detail can show `approvalMode` (HUMAN or AUTOMATIC) when the event references the audited confirmation. Missing mode conveys no approval method.

The submitting provider can read `GET /api/v1/registrations/{registrationId}/remediation/{generation}/{offset}/{offering}` using the same credentials and source scope as offering pages. The response includes request UUID, reason and WAITING_FOR_RESUBMISSION, then RESUBMITTED with a successor receipt after the same stable offering arrives with changed technical evidence. This does not imply qualification. An unchanged retry leaves the request open. Read the original receipt to follow the successor. This is a pull API. No outbound notification is sent.

### Governed enterprise synonyms

An authenticated human steward sends `POST /api/v1/registry/synonyms` with the current snapshot UUID in `head`, enterprise concept IRI in `concept` and a string in `add`, `remove` or both for a substitution. The actor needs declaration authority on the namespace and read access to all sources and vocabulary involved in the preview. The response includes the preview digest, examined offering count, previously unmatched, newly resolved and ambiguous selector counts, and impacted offering IDs. Review the result, then repeat the exact request including `preview`. Success returns the new head and concept. A changed head or inventory requires a fresh preview. Standard editions cannot be edited.

## Offering receipt pages

A provider may inspect the technical identities and English-3 evaluations recorded for one private submission. Use the same issuer, configured provider, client and subject as the submitter with `registration:read`. Acquired sources also require `integration:read` and the current source assignment. Native selectors remain subject to ownership and submission scope. These endpoints use the existing authentication, audit, rate limits and no-store response policy.

- Start with `GET /api/v1/registrations/{registrationId}/offerings`.
- Read up to 25 items ordered by offering ID. If `nextOffset` is present, request `GET /api/v1/registrations/{registrationId}/offerings/{generation}/{nextOffset}`. Use lowercase UUIDs, no query string, and the exact coordinates from the previous page.
- A missing receipt, a different submitting identity or a receipt without a recorded offering view returns 404. This includes Application-only packets and older receipts without a view. Missing permissions can yield 403. Restart paging on 409 REFRESH_REQUIRED. A numeric offset outside the page boundaries returns 422 INVALID_CURSOR if the route syntax is valid.

`providerId` identifies the authenticated issuer and configured owner. Each `offeringId` identifies the source-local offering. The `selector` is its Native stable resource or normalized operation, tool or skill key. `revisionId` covers local technical evidence, dependencies and binding membership. `bindings` counts grouped Native binding revisions or the acquired operation unit. The optional `assessmentId` binds the English-3 evidence and correction versions for that unit, including unresolved results. `reused` is true only when every member used retained deterministic decisions for this evaluation. An exact receipt retry preserves the recorded result.

For a deterministic evaluation, `outcome` records either `ACCEPTANCE` (ready for review) or `TRIAGE` (a private exception with a `reason` code). A reused assessment can still require Triage. The field can be absent on earlier records or during assisted processing. Absence conveys no readiness. No child is approved or published by these values.

For a multi-offering deterministic assessment, `reviewId` identifies the individual review workflow of an eligible offering. Use it as the registration identifier for status, intent and independent review. The admission UUID continues to identify the original submission. Use the current qualification revision and association digest obtained by the authorized reviewer. A review identifier alone grants no authority. A Triage row has no review identifier. Single-offering workflows continue to use their admission UUID.

When changing an existing offering, send the intent on the new review ID and name the exact predecessor review ID and publication decision. REPLACE retires that predecessor only on successful publication. COEXIST keeps the comparison publication active. A different operation of the same acquisition is independent. A matching historical review can be returned again after resubmission. Check its current decision and runtime availability separately. GET status on a retired child returns `SUPERSEDED` after a replacement or `WITHDRAWN` after a withdrawal. The publication decision identifier is omitted in both states. The original decision remains in the audit history.

A mixed submission keeps the public `PRIVATE_QUALIFICATION` status. Read the offering pages to distinguish the results. A multi-offering result cannot be approved by a receipt-level command. The reader reports historical evidence and provides no current runtime or discovery guarantee. No model response, candidate list or authorization grant is included. See the [schema](registration-v1.yaml) and [Registry rules](semantic-registry.md#offering-evidence).

## Semantic admission

Under [ADR 0034](adr/0034-registration-decisions.md#protocol-native-semantic-qualification), providers own the logical consistency, satisfiability and functional correctness of Native, OpenAPI, MCP and A2A contracts. Absence of satisfiability certification is an accepted first-release limitation. Qualification preserves protocol, structural schema, required metadata, semantic, applicable SHACL and governance checks. Success establishes no guarantee of functional correctness or invocability.

MCP tools require inputSchema. Output schemas and A2A structured skill contracts are optional. Every applicable declared target must qualify. An absent optional schema provides no field information and does not by itself prevent publication or discovery. A capability-only search may return a conditional result. Unsupported declarations still block qualification.

Persist the registration key, original attempt, receipt and exact bytes across startups and replicas. Reuse these identifiers for delivery retries. For supplements send registration, skillId (exact skill or tool name), attempt and documentBase64. A new attempt UUID with identical authorized evidence creates an audit record and contributes no additional contract target. A conflicting UUID or a different assertion for the same original and target fails with IDEMPOTENCY_CONFLICT. Use a fresh intake and key for changed evidence. Submit any optional companions before a decision. A confirmed, rejected or reused set is closed even when it contains no supplements.

A qualification revision pins the reviewed association. Publication has its own decision ID. Exact retries retain current valid revisions. A fresh acquisition has its own registration and assessment and can reuse an eligible publication and confirmation after scope, owner, client, policy, dependency and content checks. Runtime instances keep their own lease identities. Retry storage remains subject to installation capacity.

The Native `/api/v1/registrations` route accepts UTF-8 N-Quads. The line-oriented format preserves graph names and avoids nested collections, base directives and prefix expansion. Use absolute IRIs and explicit node identities. Graph labels are limited to `urn:registration:assertions` and `urn:registration:governance`. Each subject belongs to one graph. Original bytes retain these boundaries while verification uses their union. The parser receives a byte stream and a fixed language. Submitted URLs are never opened.

The OpenAPI, MCP and A2A submission routes accept a bounded JSON envelope with the installed `ContractSource`, an acquisition attempt UUID, an idempotency key, a technical revision and the Base64 encoded original document. These compatibility routes record `SUPPLIED_DOCUMENT` provenance. The decoded document is limited to 65536 bytes.

For live acquisition, the provider sends `source`, `attempt`, `revision` and `key` to the corresponding `/acquire` route. The request has no URL, peer, credential, trust or document field. At startup the administrator may install `acquisition-sources.json` beside `karabakom.yaml`. Its `sources` array contains entries with the exact installed `source`, a canonical HTTPS `destination`, exact `peers`, an optional `trustCertificate` path within the installation directory, and an optional `credentialEnvironment` name for a bearer token. A2A destinations use `/.well-known/agent-card.json`. Each live source carries `acquisitionPolicyDigest`, the SHA-256 of UTF-8 lines `destination`, sorted comma-joined peer IPs, SHA-256 of the certificate bytes (or `platform`), and the credential reference name (or an empty line). The installed source configuration digest in `karabakom.yaml` pins this field along with the source identity. Changing a destination, peer, certificate or credential reference requires a new source configuration pin and fresh qualification; once that source UUID has immutable acquisition records, use a new source UUID and assignment as well. Provider assignment remains authoritative. Changes to acquisition grants require a Server restart. An absent grant denies live acquisition.

```json
{"sources":[{"source":{"id":"<installed UUID>","configuration":"<pinned configuration>","format":{"sourceType":"openapi","mediaType":"application/json","version":"3.1.1"},"adapter":{"id":"openapi","version":"1"},"acquisitionPolicyDigest":"<64 lowercase hex characters>"},"destination":"https://api.example.org/openapi.json","peers":["<approved IP>"],"trustCertificate":"provider-ca.cer","credentialEnvironment":"KARABAKOM_PROVIDER_METADATA_TOKEN"}]}
```

The installation-owned acquisition service pins the TLS peer, rechecks source ownership and current grants, then retains the original bounded response and sanitized receipt. OpenAPI and A2A use one metadata GET. MCP performs `server/discover` capability negotiation followed by up to eight `tools/list` pages; each response has its own immutable attempt. The registered catalog receipt binds those page attempts and exact bytes. Registration consumes the retained receipt without writing a second supplied-document receipt. An exact authenticated retry preserves the registration identity and does not fetch again. MCP missing output schemas can be supplemented through the owner-authorized `/mcp/supplement` route; the original pages remain unchanged.

The installed source assignment and configuration digest, live provider grants, exact document digest and acquisition receipt are checked before private qualification. Original bytes remain once in `ImportStorage`; the inbox retains their source and attempt reference. Complete, uniquely resolved semantic targets enter Pending Confirmation only after the qualified publication graph has been compiled and validated. Incomplete or ambiguous evidence enters private Exception Triage. A corrected source attempt uses a new immutable registration and is qualified automatically. After confirmation the separate application publisher commits the exact retained graph. Eligible offerings become visible only to consumers with current exact resource grants.

The request ceiling is 131072 bytes, 512 quad occurrences including duplicates, 16 semantic references, two graphs, 8192 UTF-16 units per line, 512 per subject IRI, 1024 per object IRI and 2048 per literal. The admission vocabulary comprises instance typing with packaged native classes, native object and datatype properties, literal labels and bounded `rdfs:comment` descriptions. It rejects blank nodes, embedded triples, schema and shape declarations, extensions to native predicates and arbitrary literal datatypes. SemanticReference records can cite terms in other selected releases. Local designations are allowed on a positive set of qualifying predicates such as unit and identifier scheme. Arbitrary external predicates cannot declare new semantics.

Submit a bounded description containing a revision and its stable resource. Subjects are affected identities. Non-designation relationship endpoints outside the packet also require exact assignments unless the predicate is a supported read-only reference, such as dependsOnAsset, supersedesVersion, hasSemanticReference or a pinned contract link. Trusted SHACL profiles check structural links. Providers can propose mappings and submit permitted governance declarations. A new packet that uses Mapping review issuance terms receives HTTP 422 PROHIBITED_ASSERTION before admission. An exact authorized retry returns its original receipt. An operator can inspect or reject an older admitted packet and request a new proposal under a fresh idempotency key. Validation continues to reject its prohibited statements. All affected identities must satisfy administrator assignment, operation and namespace checks. Unassigned and shared identities fail closed. For an existing committed subject, submitted outgoing statements must equal its stored definition. Historic definitions participate in conflict detection. A successor needs its own revision identity and authorization for the stable identity.

Admission uses the inspected head's active membership and explicit historical pins, selected ontology and trusted shapes. It checks external semantic references with the persistence verifier. Validation is synchronous. Engine time budgets are cooperative and cannot interrupt an expensive provider call. The HTTP process bounds parallel work. Operators still need workload-specific testing and process resource limits.

The automatic Native qualifier may privately validate a permitted provider declaration, but it does not issue or publish governance evidence from that claim. A Native packet containing governance terms remains private Exception Triage for automatic publication. A corrected technical packet can use a fresh idempotency key. Governance issuance uses the separate authorized path.

## Inbox and replay

Native POST fingerprints the ASCII fields `submit`, version, composition, canonical media type and lowercase SHA-256 payload digest joined by LF, then hashes that sequence with SHA-256. OpenAPI POST fingerprints the installed source identity and configuration, adapter and format, attempt, revision, original-document digest and composition. A changed byte, including whitespace, produces a distinct request fingerprint. Equal bytes establish request replay only. The key index is scoped to issuer and local provider across intake routes. A replay must also match the submitting client and subject and pass current ownership and namespace checks.

Back up the complete store directory. A Step 17 binary checks its exact graph inventory and cannot open a store after the new inbox graph is first written. Use the registration-aware build for reopening that directory.

The store checks the expected head in its writer transaction. The index, immutable original bytes (Base64), security metadata, intake decision, reference snapshot, timestamp and UUID share one commit. A matching retry returns its original receipt after fresh authentication and submit authorization even when the head has advanced. An incompatible fingerprint returns 409. Concurrent submissions for one prospective identity under different keys can both remain pending. Intake grants neither ownership nor priority at publication.

Security audit records and request outcomes share a server-generated correlation UUID. Logging uses the deployment's SLF4J sink. Receipts have TDB2 durability. Authorized exact Native retries recover the registration identity and retained state without invoking current qualification. A fresh authorized submission invokes qualification; replay alone does not establish current semantic validity or publication eligibility. Provider receipts expose `PRIVATE_QUALIFICATION` for Pending Confirmation and Exception Triage alike, and `PUBLISHED` after governed publication. The scoped registry detail includes the exact proposed association and private diagnostics only for callers with current resource and vocabulary read grants. The verified submitter identity remains private to the trusted process. [Registry management](semantic-registry.md)

## Transport and diagnostics

The JDK listener limits connections to 32, headers to 32 and header bytes to 12288. It allows eight workers with a 32-entry queue, two simultaneous intake operations and 120 requests per minute across the process. Request and response deadlines are 15 and 120 seconds, with a ten-second idle limit. Connection-level limits can close the socket before application dispatch. Application responses include X-Request-Id and Cache-Control: no-store. There is no cookie authentication or CORS grant.

| HTTP | Application diagnostic |
|---|---|
| 400 | MALFORMED_REQUEST, MALFORMED_RDF, UNSUPPORTED_VERSION |
| 401 | INVALID_AUTHENTICATION |
| 403 | INSUFFICIENT_PERMISSION, RESOURCE_DENIED, UNKNOWN_OWNERSHIP |
| 404, 405 | NOT_FOUND, METHOD_NOT_ALLOWED |
| 409 | COMPOSITION_MISMATCH, STALE_SNAPSHOT, IMMUTABLE_REVISION_CONFLICT, IDEMPOTENCY_CONFLICT |
| 413, 415 | BODY_TOO_LARGE, EXCESSIVE_COMPLEXITY, UNSUPPORTED_MEDIA_TYPE |
| 422 | PROHIBITED_ASSERTION, SEMANTIC_ADMISSION_FAILED |
| 429 | RATE_LIMITED |
| 503 | PERSISTENCE_FAILURE, SERVICE_SHUTDOWN |
| 507 | INBOX_CAPACITY |

The packaged consumer builds the native and sector descriptions from accepted synthetic fixtures. Banking cites the packaged principal, scheme and functional-context references. Insurance retains upstream and local designations. Manufacturing retains temporal semantics and REST, MCP and A2A bindings. The combined installation submits two separately authorized descriptions. [Packaged consumer](../tests/packaging/RegistrationCheck.java) · [Banking description](../tests/packaging/banking-registration.ttl)

The [governed registry](semantic-registry.md) describes the HTTPS management launcher, operator grants, durable decisions and snapshot publication on this installation.

Native edition 0.2.0-SNAPSHOT admits `data:aggregationDuration` on an authorized schema revision. Supply a positive `xsd:dayTimeDuration` literal. The original N-Quads remain receipt evidence. Intake leaves the description pending. Registry validation and governed publication control its availability for Discovery.

## R1.4 private registration review

These operations use authenticated HTTPS, JSON and the existing listeners. See [ADR 0034](adr/0034-registration-decisions.md) and [management schemas](registry-v1.yaml). Do not put credentials, search text or rejection reasons in URLs.

### Provider

GET `/api/v1/registrations/{id}` requires receipt ownership, issuer and applicable import access. A published receipt can carry `publicationDecision`. A rejected one can carry `remediationReason`. The latter is provider-visible text. Never include secrets or confidential internal notes. REJECTED_DUPLICATE means a new receipt repeats a previously rejected proposal. Correct the authoritative source and submit under a new idempotency key. A retry of the original request retains the original receipt.

POST `/api/v1/registrations/{id}/intent` as the submitting client with registration creation and applicable import write authority. Omit the intent call for a first submission. To replace a publication send `effect` set to REPLACE and both UUID strings `predecessorRegistration` and `predecessorPublication`. To preserve existing publications send COEXIST with the same pair as a comparison only. Add `correctionOf` with the rejected receipt UUID for a corrected submission. COEXIST with a correction can omit the publication pair. A bare COEXIST declaration returns 400 even before a first publication. A named publication must remain active through publication, including recovery. An identical declaration is replayable. Conflicting edits require a fresh receipt. A declaration after qualification changes its UUID. Obtain the latest review pins after declaring intent. A pending successor requiring intent remains outside Approvals until declared.

### Studio and interactive operators

POST `/api/v1/registry/registrations/pending` performs a read. Use an empty object or specify numeric `pageSize` (1–64, default 16), provider substring `query`, uppercase `origin`, and ISO instant `from` inclusive and `until` exclusive. The response has `head`, `items`, and `more`. Continue with that head, identical filters and the last visible registration UUID as `after`. Order is Java UUID order. Refresh after a conflict. No counts are returned.

For a detail page on the same route, supply `registration`, `qualificationRevision`, `associationDigest` and the page head. Select `section` of overview, proposal, changes, validation or evidence. Use `offset` as a decimal string and numeric pageSize for the two item sections. Comparison uses the declared correction when present, otherwise the predecessor. Each side retains its own selectors, contract pins and canonical edition. Treat unavailable evidence as unknown. Do not infer substitution, equivalence or confidence.

POST `/api/v1/registry/registrations/{id}/confirm` with the exact qualificationRevision UUID and 64 lowercase hex associationDigest. Only for replacement, echo both predecessor UUIDs. Confirmation and publication commit separately. If a response is lost, inspect the journal before retrying. POST `/{id}/reject` under the same collection with the two qualification pins and a trimmed, nonblank, single-line `reason` up to 512 UTF-16 code units. A decision covers the complete proposal. No manual publication step follows. Legacy bodyless rejection cannot decide a pending association.

Missing or inaccessible evidence can yield 403 or concealed 404. Treat 409 as a stale or conflicting decision, 413 as a size limit, 429 as backoff, 503 as unavailable and 504 as a read deadline. Never automatically retry decisions with different pins.

## Studio exception evidence

POST `/api/v1/registry/registrations/triage` is a private management read using the Registry admission gate, read budget and response limits. It requires a human Registry reader with current resource, standard catalog and retained candidate namespace grants. The Local Administrator has no diagnostic authority here. No global count is returned. A mixed receipt can show `acceptanceCount` and `triageCount` from its recorded assessment. These counts describe the submission even after a later receipt supersedes individual offerings. Only a fresh detail may signal `canManageOfferings`. The command repeats the authority and coordinate checks. The service rechecks grants including the pagination lookahead and checks the semantic head before release.

Use a JSON object with numeric `pageSize` (1–64), optional provider substring `query`, `origin`, issue `category`, `severity` (BLOCKING), and ISO instant bounds `from` inclusive and `until` exclusive. Pass the returned `head` and last registration UUID as `after` to continue while `more` is true. Category can match a secondary issue. Read details with the same head, `registration`, `qualificationRevision`, `section` (issues or validation), and optional decimal string `offset` for issue pages. Refresh stale selections. Never retry a decision through this read.

The queue accepts undecided EXCEPTION_TRIAGE receipts and OFFERING_RESULTS receipts with at least one recorded exception. A confirmed single receipt cannot be edited. A child confirmation does not close the parent to unrelated offering corrections. Earlier failure records may lack issue counts and candidates. Raw diagnostic targets and candidate grants are excluded from this route. Combined validation stages cannot identify a specific failing shape. Pending human confirmation, explicit rejection, failed publication and lease status remain separate.

### First-release technical corrections

Provider developers correct the source contract upstream. Studio offers no manual schema entry, delegated owner authorization or contract edits. A private exception remains distinct from a human rejection. Reading Triage never changes a registration.

| Origin | Developer action |
| --- | --- |
| Native | Supply the missing direction and its selectors in the provider declaration. Give changed revisions new identities and version identifiers. |
| OpenAPI | Repair the authoritative operation and schemas and submit the corrected document with its declared version. |
| MCP | Correct malformed or unsupported declared schemas in the catalog. For a historical missing-output finding, resubmit for reassessment. Keep inputSchema. |
| A2A | Correct the card upstream. An authorized provider can supply a structured companion for a skill. Historical missing-companion findings can be reassessed without adding schemas. |

The lifecycle reassesses corrected evidence automatically. Exact retries preserve identity. Inspect the new private result, supply any required publication intent and obtain independent confirmation where applicable. A new pending proposal leaves the previous publication and earlier failed intake intact.

**Compatibility.** Existing POST routes under `/api/v1/registrations` for `mcp/supplement` and `a2a/supplement` remain bound to the authorized provider client and original source. For MCP the separate document uses matching skillId, schemaDialect json-schema-2020-12, original inputSchema and complete outputSchema. These routes retain the original bytes and retry qualification. R1 defers human supplementation. There is no new public endpoint.

## Interpreting validation results

POST `/api/v1/registry/providers/{provider}/publications-light/describe` with the selected `publicationId` and the selector’s `If-Match` ETag. Check the returned ETag, providerId and publicationId. Only a current, authorized capability anchored to that publication can witness the read. No private issues or approval data are returned. For pending and triage details request `section` equal to `validation` with the existing head and revision pins. All three return a `checks` object. Discard changed selections, conflicts and denied responses.

| Check | What the historical result establishes |
| --- | --- |
| Admission | The registration entered the governed intake. |
| Technical completeness | Required contract information was present. An unsupported declared output schema is a completeness finding. |
| Schema validation | A separate schema validation outcome would require its own evidence. Neither completeness nor a missing schema proves that a schema validator ran. |
| Semantic target coverage | Expected selectors have corresponding assessments, including operation and property targets. An assessment of UNMATCHED counts toward coverage. |
| Matching and canonical availability | Each target needs one strong proposal without rejected alternatives. A capability also requires the canonical capability in the specified edition. An unmatched property fails this stage even with complete coverage. |
| Identity and publication | Canonical uniqueness precedes compilation, ownership checks and candidate validation. A combined publication failure cannot identify the failing subcheck. |
| SHACL | Candidate assertions with the active graphs and required pins must conform to the configured shapes. This aggregate outcome does not establish shape-level findings or current conformance. |
| Governance and dependencies | Historical authorization, ownership and reference gates are distinct from current read access, reviewer confirmation and runtime health. |

A verified version-two compiled qualification is retained only after the mandatory gates return successfully. For publication the decision must reference its confirmation. Traditional approved publications can attest admission, candidate validation and reference checks through the linked VALIDATED and APPROVED decisions. They supply no automatic matching outcome. Earlier fail-fast exceptions can lack full coverage evidence.

PASSED and FAILED refer to established gate outcomes. WARNING denotes an explicit advisory. NOT_APPLICABLE means the check does not apply. NOT_EXECUTED requires evidence that execution stopped before the check. Missing or unknown keys display as No result recorded. The current projection creates no synthetic warnings or exemptions. These reads never execute a fresh qualification.

New private failures retain bounded gate outcomes alongside the diagnostic when space permits. Rejection of the first incomplete contract stops coverage and matching. A later binding failure does not establish that earlier bindings were skipped. The dependencies row concerns compiled candidate ownership and reference verification, distinct from intake authorization. A pre-compilation stop skips those checks. At the evidence limit the diagnostic takes priority. Older failures retain their original evidence. A compiled version-two publication proves the combined gates that precede retention. Neither it nor a missing schema proves a separate schema validation result. The UI leaves this row unknown.

## D34.1.K.6 human Acceptance and confidence

Acceptance is the existing whole-proposal Approvals workflow. A complete
English-3 proposal reaches private PENDING_CONFIRMATION without inference.
Assisted qualification remains release-locked. The isolated response uses
the existing array of target, outcome, candidate and explanation objects.
Each MATCH also needs a numeric `confidence` in [0,1] to qualify. For example
`{"target":"t0","outcome":"MATCH","candidate":"t0c0","explanation":"Matches the declared field.","confidence":0.95}`.
Only Karabakom resolves the candidate against the authorized pool. Neither
model text nor numeric confidence can supply a decision or trusted identity.

A validated selection below [the threshold](administrative-ai-providers-api.md)
is a LOW_CONFIDENCE issue. A missing or invalid score is CONFIDENCE_UNAVAILABLE.
Even a bound MATCH at 1.00 remains private with CALIBRATION_UNAVAILABLE
while independent calibration is absent. These are also Triage category filter values. An invalid batch can instead
fail as a service issue. Detail responses include `assistance.threshold` and,
when valid, `assistance.confidence` on model selections. Approvals exposes
these on the association contract. Triage exposes them on the issue.
Read only the authorized pages. Never calculate eligibility from presentation
rounding. All issues must clear before independent confirmation, including
after provider correction. Existing Triage reads grant no mapping write.

Legacy manual semantic plans require a human reviewer. A machine approval
cannot authorize their publication. This does not change the separate
explicitly configured initial Application inventory rule for four triples
with no semantic mapping. Unchanged AR.7.2 reuse checks remain authoritative.

## D34.1.J.A review integration

Native, OpenAPI, MCP and A2A use the installed registry. Exact replay can
resume queued assessment. A provider receives the ordinary receipt and
does not participate in inference. The MCP supplement route uses the same
management instance as admission.

J.1 must display `assistedCount`, `deterministicCount`, any `manualCount` and per-row
`matchingSource` (AI, MANUAL or ENGLISH_3), the declaration, proposed identity,
edition, definition, alternatives, model, pass, explanation and validation
results. Render model text literally. Keep unresolved issues and recoverable
technical failures private. A missing result conveys no positive evidence.

UX-17 allows an authorized reviewer to confirm the entire pinned proposal
after opening its first page. Additional pages are optional. Confirmation
requires an explicit decision and the same revision, association digest and
applicable replacement pins. The author of a correction cannot confirm it.

In isolated assisted review qualification, start at offset zero. Use the
latest returned `inspection` UUID either to confirm immediately or to fetch
the next page. Pagination checks the next offset. Confirmation checks the
reviewer, registration, revision, digest and semantic head regardless of
page position. Each receipt binds issuer, client and subject, is single use,
expires after 15 minutes and may be evicted at 256 entries or lost at restart.
Start again if stale. Receipts do not attest reading. Require a deliberate
independent human decision. Legacy confirmation cannot approve assisted
proposals. Production returns `canConfirmAssisted=false` and issues no receipt.

## D34.1.J.1 reviewer projections

POST under `/api/v1/registry/registrations/` using the existing authenticated JSON reads. On the pending list, optional `matchSource` accepts AUTOMATIC, ASSISTED, MIXED or MANUAL. MANUAL takes precedence for any revision containing a correction. On the triage list, optional `group` accepts PROGRESS, BUSINESS or SERVICE. Apply the predicate before truncation, keep the same filters and head across cursors and restart at the first page after changing filters. Omit list predicates for detail. Counts of registrations are exact only for a complete authorized result. Never infer a global count from a partial page.

Pending `deterministicCount`, `assistedCount` and optional `manualCount` (zero if omitted) describe the complete revision. A zero or unknown total gives no source classification. Within current and previous association rows, `matchingSource` is ENGLISH_3, AI or MANUAL. Each manual entry identifies its `contract.overrideVersion`. A changed version is a revision difference even with the same target. Use `contract.providerDescription` for retained field wording and `contract.description` for the operation. Missing descriptions remain unavailable. Compare canonical identity, edition, description and source independently. The [inspection protocol](#d341ja-review-integration) remains mandatory for assisted decisions.

Triage uses recorded assistance status. METADATA_RESTRICTED is a private SERVICE diagnostic before dispatch. Check operation and property text and candidate eligibility or resolve locally. It offers no release override or resend. QUEUED and DISPATCHED indicate ongoing work. AWAITING_REPLAY, AUTHORIZATION_REQUIRED, DELIVERY_UNKNOWN and INFRASTRUCTURE_FAILURE require service attention. Preserve specific issue evidence. A generic failure does not establish a timeout, invalid response or provider outage.

Published mapping reads may include `matchSource` (AUTOMATIC, MANUAL or ASSISTED) and `humanConfirmed` (false for an automatic decision) for an authorized, historically confirmed revision. A missing or null value supplies no evidence for that field. The mapping source does not establish who approved the proposal or the status of sibling offerings. Do not copy private assistance objects, inspection receipts, rejection reasons or model details into published mappings.
