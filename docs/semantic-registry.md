# Governed semantic registry

The registry provides governed review and publication for retained Native and OpenAPI descriptions. Its security, exact-revision, withdrawal and immutable-history controls remain in force. [ADR 0031](adr/0031-unified-enterprise-catalog-and-automatic-governance.md) records the historical architectural decision.

The provider-free [Enterprise Semantic Catalog foundation](enterprise-semantic-catalog.md) is available through the trusted registry application service. Its namespace grants and vocabulary snapshots are separate from provider registration decisions.

Start `org.karabakom.runtime.RuntimeHttp <installation> <port> https` from the Server JAR to enable governance with runtime routes, or `org.karabakom.discovery.DiscoveryHttp` when discovery is enabled. Both use the shared Server assembly, existing keystore, password file, JSSE settings, worker pool, request limits and admission permits. Local embedding code belongs to the trusted process. [Deployment](platform-deployment.md)

```mermaid
flowchart LR
  TLS[HTTPS listener] --> JWT[ResourceServer]
  JWT --> Intake[RegistrationService]
  JWT --> Review[SemanticRegistry]
  Intake --> Inbox[Private registration inbox]
  Review --> Policy[Startup grants and exact assignments]
  Review --> Journal[RegistryJournal]
  Journal --> Writer[TDB2 writer]
  Writer --> Inbox
  Writer --> Snapshots[Enterprise snapshots and immutable graphs]
```

## Configuration and jurisdiction

Add operator client IDs under `karabakom.security.authorization.operators` in the existing installation YAML. Operator and provider client IDs must be disjoint. The JWT requires the trusted issuer, audience, signature, lifetime and matching signed scope. An interactive confirmation additionally requires `gty=authorization_code`, a distinct user `sub` and `azp` equal to the authorized operator client ID. The service checks the complete set of affected IRIs, including ownership-sensitive relationship endpoints. Grant only the permissions and identities required.

```yaml
operators:
  validator:
    permissions: ['registry:read', 'registry:validate']
    resources: ['urn:example:asset', 'urn:example:revision1']
  reviewer:
    permissions: ['registry:read', 'registry:approve', 'registry:reject']
    resources: ['urn:example:asset', 'urn:example:revision1']
  publisher:
    permissions: ['registry:publish']
    resources: ['urn:example:asset', 'urn:example:revision1']
```

A caller processing governance declarations additionally needs `registry:declaration` over the same resources. These assertions retain their declared semantic meaning. Security ownership comes from exact administrator assignments and provider namespaces. Registry publication grants neither invocation permission nor runtime availability. The registry can publish an unreviewed descriptive mapping proposal in the qualified banking installation. Intake and publication enforce the same provider Mapping vocabulary. Older admitted packets retain their original bytes for authorized inspection, rejection and receipt replay. Mapping review decisions and validation observations cannot be issued through provider publication.

Restart activates policy changes. Approval and publication recheck the original issuer and client against the active enabled provider, local submit permission, namespace and exact assignments. The receipt retains historical authentication metadata. No bearer token is replayed.

The application assessor's READ and VALIDATE grants permit private validation of permitted provider declarations. They do not issue governance authority. Prohibited assertions remain rejected; ordinary declaration, approval and publication retain separate live grants. Provider assertions alone do not establish trusted governance evidence.

### Assigning Registry access in Studio

As Local Administrator, open Users & Roles and assign the required roles. Registry Operator and Semantic Steward apply their respective Registry operations to every existing and future provider, capability and private registration. No resource list is required. Semantic Reviewer covers mapping decisions. Registry approval requires Semantic Steward or a separate authorized approval grant and the matching signed scope. Active account, independence, revision and governance checks still apply.

**Upgrade impact.** Review existing role holders before deploying UX.E. Old managed Registry selections no longer restrict role operations, even when empty. Revoke a role before upgrading if its holder must not have Registry-wide access. Direct compatibility permissions retain their original scope, as do machine identities. Discovery and mapping review still require separate assignments.

For diagnostics, administrators can use the existing paged provider and capability reads followed by `POST /api/v1/registry/providers/{providerId}/capabilities-light/describe` with `visibility=CURRENT`, `offeringRevisionIri`, `resourcePreview=registration` and the snapshot ETag in `If-Match`. This read-only option returns the selected offering revision and exact registryResources from its admitted registration. Ordinary callers cannot request the preview. No generated identifier is inferred from a label or domain.

Save changes applies the account version check. Studio deduplicates pasted resource lists and verifies the returned account version and changed role/resource sets with a fresh read. If verification fails, reload the account and compare the stored assignment before retrying. An empty Registry view for an SSO user provides a session recheck without exposing hidden providers.

## Publication and history

For technical registrations, an exact operator grant on the assigned source also covers subjects produced by the trusted publication compiler under that source's `:published:` identity boundary. The same operation permission and independent reviewer or publisher checks still apply. A consumer's exact source grant exposes only subjects recovered from confirmed, published qualification evidence for that source, through the ordinary Discovery and Describe checks. A source grant does not authorize another provider's source or an arbitrary matching URI. Qualification identity binds the submitting provider's grant and assignments, the shared application grants, policy issuer and audience, automatic rule, validator and limits. Unrelated provider and reviewer grant edits do not change that identity. Current provider, reviewer and publisher authority is rechecked at confirmation, publication and eligibility; a relevant change fails closed without rewriting historical evidence. Qualifications written with the earlier global identity remain eligible while that complete identity is unchanged. After a policy edit they require fresh qualification and independent confirmation because their digest cannot prove which grant changed.

Native, OpenAPI, MCP and A2A qualification compile a governed RDF publication from the complete qualified association before Pending Confirmation. The internal `SemanticPublicationCompiler` retains Native declarations as source evidence and builds provider-owned asset, offering, contract, interface, binding, slot and exact correspondence resources under deterministic source-owned identities. A2A supported interface alternatives receive separate technical interfaces and bindings for the same offering and contract; each carries the acquired security metadata applicable to its operation. The compiler cites existing canonical meanings without redefining them. The TDB2 journal validates the graph against the current head, immutable revisions, ontology and SHACL, then retains its canonical N-Triples and digest privately in the qualification evidence. Confirmation binds the association and exact publication effect. Publication consumes those retained triples under fresh ownership, decision authority and publisher checks. A failed compilation or validation remains private Exception Triage. Generated identities inherit ownership from the installed source assignment; consumer visibility still requires exact discovery grants. The private Registry application boundary can retain an owner-supplied missing MCP output schema against the original document digest, tool identity and technical revision, then requalifies automatically. Original and supplementary bytes remain independently immutable. An identical later acquisition retains its own provenance and can reuse a still-valid confirmation and publication receipt without advancing the enterprise head. For Native, the journal compares the new immutable intake with the trusted original packet and checks the compiler-produced definitions in the original and current active snapshots before reuse; changed content, invalid reviewer authority or withdrawn membership cannot inherit confirmation.

A changed installed technical source assignment or configuration invalidates pending qualification and current eligibility for publications bound to the old source. Discovery's source index excludes those stale registrations while preserving unrelated valid publications; their original contracts, qualifications, confirmations and publication decisions remain historical evidence. A newly installed source needs its own acquired registration, automatic qualification and independent confirmation before its offering becomes eligible.

Native withdrawal resolves the exact original published offering through its indexed registration, retained intake digest, qualification bound to its confirmation, publication effect and publication snapshot. The single-offering operation still rejects a qualified publication containing multiple offerings. An explicitly authorized aggregate request can instead confirm the complete active member set of that qualified Native publication at the expected snapshot; the same writer transaction used for acquired aggregate withdrawal retires all of its definition graphs. It rejects incomplete or overbroad sets and checks dependencies from resources outside the retired set. Withdrawal retains immutable definitions, the provider declaration, confirmation and publication evidence; independent equivalent registration receipts do not add membership or authority to withdraw the original. Legacy manually published Native packets retain exact definition comparison at withdrawal.

The inbox retains the original admitted packet. A validator reparses the original bounded N-Quads, verifies its SHA-256 digest and composition, checks existing definitions and validates the proposed union of current assertions and the head's historical pins and any required exact revision pins against the installed enterprise shapes. An inactive registry revision referenced by a succession, contract or mapping revision pin can supply its immutable single-subject graph. Resolving a single revision from a previously unselected multi-subject historical packet fails closed. Citation verification resolves external terms against the selected ontology release. The evidence records the aggregate SHACL outcome, shape digest and paths. Successful validation does not measure focus-node coverage. Native packets containing technical bindings are automatically validated and privately qualified during authenticated intake under the separately configured application assessor. By default a separate authorized human confirms the exact association digest and qualification revision through `POST /api/v1/registry/registrations/{id}/confirm`; the application publisher then commits the canonical representation and active membership in one writer transaction. The original provider packet remains private evidence. The old approve and publish actions remain blocked for Native association publication.

A successful VALIDATED decision records the plan with affected identifiers, owner, existing definitions, added graph names, payload, composition, policy and base snapshot. Subjects have independent graph names derived from SHA-256 of their IRI. Equivalent existing definitions require the same RDF terms for all outgoing statements and current membership of the actual immutable graph. Equivalent subjects in earlier multi-subject packets can produce a no-op. An inactive definition requires a separate membership decision. Historical definitions participate in collision detection. Distinct revision IRIs cannot reuse the same version identifier of a stable resource.

For legacy administrative packets outside the Native association path, inspect the plan and submitted assertions, then send its fingerprint in the `Publication-Plan` header for approval. Publication requires a separate authorized request carrying the same fingerprint. A changed head or policy requires fresh validation and approval. A successor can explicitly cite its predecessor. Both revision definitions remain available, and existing contract and binding pins keep their original targets. Adding a revision preserves earlier membership until an explicit membership decision.

The writer verifies the exact approved additions, defines immutable graphs, checks the resulting membership and citations, writes the snapshot and links the outcome before committing. A final grant check can abort all staged writes. A no-op records its outcome against the existing head. A completed retry checks caller jurisdiction and the original plan. Rejection closes a workflow. Single-offering withdrawal requires a published registration, an exact offering revision, a reason and an independent subject packet. Qualified Native and acquired aggregate withdrawal instead require an exact confirmed publication member set and expected head. The member set contains asserted publication subjects; inherited version targets remain current dependencies rather than owned definitions. The writer inspects current dependencies, rejects a broken reference and retains all immutable packets. A withdrawal event leaves the historical publication receipt intact.

The optional `automatic-application-v1` mapping under `security.authorization` takes `enabled`, `provider`, `composition` (the exact lock identity) and `resources` (exact IRIs). Its fixed category is a wholly new application and first revision with exactly four RDF statements covering both types, the version link and the string version identifier "1". It requires conformance to the entire pinned installation profile. During validation, an applicable rule records a system approval. Publication still requires a publisher. Omitting or disabling the rule selects manual approval.

## Operations and limits

The Providers projection uses exact published offering revisions and attributable
journal effects. Provider identity is the configured case sensitive ID. Collection,
detail, section and passive page refresh requests reuse the existing Registry
jurisdictions and recheck authority before release. Missing current membership
alone does not establish a withdrawal. The private journal links an explicit
withdrawal to its exact effects even when a legacy receipt added no offering.
An attributable, currently published successor replaces its predecessor in the
view of a caller who can inspect the successor. Retained predecessor membership
is available through authorized historical evidence and supports existing
references to the exact revision.

### Studio publication and runtime scope

Under `/api/v1/registry/providers/{providerId}/`, POST `publications-light/search` pages admitted current publication anchors in journal order. A publication ID is a decision, not a version number. Each row gives the event time, origin, registration revision when available and an optional declared version based on agreement across authorized contracts. Use explicit Native contract metadata, OpenAPI info.version and A2A agentVersion. MCP tool versions are unavailable in this projection. Concurrent publication is a current relationship. No chronology implies replacement.

Use optional `publicationId` on `capabilities-light/search`, `instances-light/search` and `history-events-light/search`. Capability identities retain exact offering, asset and publication references. Select an exact offering for Contract and Semantic View. The bounded `semantic-mapping-light/search` page resolves optional concept labels under the same target, grant, active graph, edition and language checks as describe. Definitions and descriptions stay deferred to the selected association. Preserve its selection key even when evidence identifiers repeat. History can filter by canonical `capabilityIri` at the event snapshot. A historical publication filter includes its registration events and authorized replacement edges. Supersession references the original publication scope and exposes the successor publication ID only with independent historical access. Follow nextCursor even on short pages.

Instances search and describe accept optional `offeringRevisionIri` and `publicationId`. With neither, they cover the provider. A verified asset lease contributes to provider status even without advertised offerings. Only matching eligible pins contribute to offering-specific observations. Active and expiring leases are live at observedAt. Retained expired leases are historical presence. Unknown means there is no verified status. No lease proves endpoint health. Search uses the strongest visible status in the order Active, Expiring, Expired, Unknown. A changed runtime epoch invalidates lease-filtered cursors. Withdrawn search filters origins and domains on authorized historical contributions and has Unknown lease status. The same resource limits and final authorization checks apply to these reads.

[Provider operations](registry-v1.yaml)

Providers search uses a request-local bounded projection. It establishes exact
authorized publication identity, current or withdrawn visibility, origin,
semantic domain attribution and lease status before applying filters and the
provider-ID keyset. Only selected page rows and one continuation lookahead
complete the capability and contract pin material needed for passive lease
refresh. Search does not build mapping, history or instance detail sections;
their dedicated endpoints retain the full projection. A final storage read
rechecks the publication head, runtime eligibility, live authorization and
session validity before returning any row or cursor. The 2,000 ms deadline,
10,000-work allowance, 16/64 page limits and 256 KiB response bound are unchanged.

The collection returns at most sixteen authorized UUIDs in Java UUID comparison order. Pass the last returned UUID in `After-Registration` for the next page. Each request reads one snapshot of the inbox. Concurrent insertions ordered before an existing cursor require a fresh listing. Scanning stops with a rate-limit diagnostic at ten thousand receipts or a cooperative two-second budget. The UUID detail route exposes the bounded submitted description and recent history to scoped reviewers. [Registry OpenAPI](registry-v1.yaml)

Keep CPU, heap, native memory and disk limits, monitoring, a redacted audit sink and cold backups in place. The SHACL budgets, maximum 512 submitted quads, maximum 1024 prior revisions checked per stable resource and shared semaphore bound individual phases. Cooperative deadlines do not terminate arbitrary JVM work. The workflow serializes management calls within one assembly. The security audit sink receives denial events. The journal separately retains denied requests by verified callers without looking up their target or modifying its workflow. Successfully authorized workflow decisions and scoped transition failures are stored in the inbox graph.

Every retained receipt counts toward `registration.max-pending`, including rejected and published receipts. Completing a workflow frees no slot. Matching authenticated intake retries still return the immutable receipt at capacity. Registry decisions increase disk usage throughout the lifetime of the installation. Recovery uses the existing whole-dataset cold transfer and a fresh destination. Verify the archive, exact lock, retained decisions, snapshot lineage and authorized replay before switching traffic.

## Authenticated semantic review

The original post-publication profile covers a five-subject directional proposal with two designation endpoints and a business-purpose context. Inspect the exact revision with its originating registration UUID. The service verifies the SHA-256 of the retained N-Quads and matches each subject's complete RDF statements to active immutable graph membership at the selected head. Intake excludes blank nodes. Digest identity describes those bytes, including serialization choices.

Extended inspection accepts a designation, a Core citation, a stable resource, an immutable revision or an owned element at either endpoint. The mapping packet still supplies exactly the mapping, revision, two endpoints and context. Put additional definition subjects and qualifier identities in the exact review jurisdiction's `dependencies` grant. A subject mentioned by the provider confers no read permission. The publisher and the Discovery consumer also need visibility of the dependencies.

For extended content, inspection's `digest` is `v2-` followed by SHA-256 over UTF-8 bytes. The input joins the original packet digest, composition identity and sorted distinct dependency triples with LF. Each triple uses Jena N-Triples term rendering, one separating space, and a final space and dot. The returned definition contains the original N-Quads lines followed by those dependency triples. The private review retains the original packet SHA-256 in `digest` and the extended identity in `bindingDigest`. Older records omit the latter. Issue and publish echo the inspection digest. The server verifies it against the current head and checks the stored binding again when projecting approval.

The extended profile reads at most 64 explicitly granted subjects and 512 projected triples. It accepts at most four subjects on a dependency path, 256 distinct bound triples and 128 KiB of inspection lines. Blank nodes, cycles, unknown relationship paths and incomplete definitions make the binding unavailable. An owned element includes its typed member definition, the unique membership edge, owner identity and version, stable parent and applicable schema qualifiers. An exact historical pin can select an explicitly retained definition. An unversioned stable selector supplies identity only. Citation definitions retain term kind, exact term and source ontology, release or version and any supplied document digest. Publication validation already checks the declaration in the locally installed source document under the same composition.

Use HTTPS POST on `/api/v1/registry/mapping-reviews/inspect`, `issue` and `publish`. Inspection returns the verified digest, composition, snapshot and exact grant. Issue and publish echo those bindings, context and policy. An issue request names one evidence URN, a reason, a half-open validity interval and an explicit decision. Revocation adds the UUID of a published approval in that jurisdiction. Server timestamps and reviewer identities come from the registry. The exact JSON fields and request constraints appear in the [Registry OpenAPI specification](registry-v1.yaml).

Issuance appends a private pending record. The publisher needs explicit jurisdiction over the mapping, revision, endpoints, context, policy and any explicit endpoint roles. Publication rechecks authorization, independence, validity, binding and the original semantic head under the store writer. Validation and publication commit the public MappingReview and its private publication outcome together. Withdrawal takes effect when the revocation is published and applicable. Old decisions remain available for authorized inspection. The effective lookup resolves applicable approvals and rejections together, removes approvals targeted by applicable revocations, and reports conflicts or insufficient evidence conservatively. All intervals are start-inclusive and end-exclusive. A grant change that invalidates a published reviewer prevents a positive determination.

`EffectiveMappingReviews.lookup` returns the snapshot, outcome and authorized provenance for an exact revision and mapping context. The private journal resolves the original proposal receipt. The read-only approval projection accepts the Discovery snapshot, evaluation instant and authorized consumer. It evaluates complete trusted history before returning the visible surviving public approval and content digest. Installations requiring reviewed mapping publication at admission would need a separate staged inbox-digest and publication-plan workflow.

Retry keys are scoped to issuer, client, subject and operation. Repeating the original content under current authorization returns the original outcome. A changed request conflicts. A pending decision whose base moved requires fresh issuance. History capacity is 128 decisions per revision. The packaged example drives these operations using independent clients. [Executable example](../tests/packaging/discovery/qualify.py)

The 0.2.0-SNAPSHOT edition validates the optional observation window using the installed Data profile. The original schema stays independently addressable after a successor changes its duration. Historical reviews retain their recorded digest and jurisdiction after a qualified edition upgrade. An authenticated history inspection can report `HISTORICAL_COMPOSITION`. An effective approval in the new composition needs a newly published mapping revision and independent review.

## Complete association decisions

[ADR 0034](adr/0034-registration-decisions.md) governs R1.4. Only successful governed publication can expose a confirmed association to discovery. Human rejection retains private evidence and never withdraws a prior publication. Explicit coexistence preserves existing eligible versions. Replacement targets one exact predecessor. Automatic qualification failures remain separate from human rejection. See the [registration API](registration-api.md).

## Offering evidence

AR.10.4 adds an identity and matching layer inside the existing qualification write. Stable identity uses the authenticated issuer and provider, protocol, assigned source and local selector. A Native offering groups its binding revisions and the RDF reachable from those bindings. Acquired operations use normalized selectors and local structures, including transitive OpenAPI schema references and relevant tags and security schemes. The document digest and submission version remain separate provenance. Technical revisions and matcher assessments have independent identities.

Reuse checks the normalized matching inputs, technical revision, submitting identity, installed composition, active enterprise vocabulary revisions, current readable namespaces, matcher and policy context. The authorized index is rebuilt. Unrelated publication graphs do not enter the vocabulary key. Changes to shared vocabulary or policy can conservatively invalidate multiple evaluations. Live authority and canonical validation still run. No AI output, human decision or publication right is inferred from a cache hit.

[Offering pages](registration-api.md#offering-receipt-pages) expose historical identity, reuse and deterministic AR.10.5 outcomes. When assistance is off, the Registry compares each required target with the full vocabulary visible to the uniqueness authority. Only one strong, uncontradicted result with the same canonical identity and edition may pass. Native bindings in one offering must agree on capability. Each independently evaluable member has its own evidence bound to its technical and assessment IDs. Unknown or shared failures conservatively block the affected group.

Multi-offering results with at least one ready member use a private `OFFERING_RESULTS` summary. Single-offering receipts retain their existing compilation and review path. The earlier assisted path remains separate pending its qualification. Publication and administration are governed by [ADR 0037](adr/0037-offering-qualification-lifecycle.md) and the [roadmap](../ROADMAP.md).

### Automatic approvals

[ADR 0037](adr/0037-offering-qualification-lifecycle.md) governs this opt-in path. An installation starts with automatic approvals off and independent manual review required. Only the authenticated Local Administrator on the HTTPS server with an attached registry can change routing.

- `GET /api/v1/admin/automatic-approvals` returns `revision` (UUID), `automaticApprovals` (boolean) and `independentManualReview` (true). The last field is read-only.
- `POST /api/v1/admin/automatic-approvals` takes exactly the returned revision and the desired boolean in JSON. Use the existing administrator session and web CSRF header. A stale revision yields HTTP 409. Read the current value again before choosing whether to retry.
- A change creates a durable revision and records the previous revision, authority, time and correlation in the private store. The writer rechecks the session before committing. A repeated request at the current revision for the same setting is a no-op.

For example, on a fresh installation the initial update body is

```json
{"revision":"00000000-0000-0000-0000-000000000000","automaticApprovals":true}
```

Add the dedicated operator under the installation's existing `operators` mapping. Replace the illustrative resources with the exact source, owned resources and vocabulary grants required by the proposal. The two permissions must match exactly.

```yaml
application-approver:
  permissions: ['registry:read', 'registry:approve']
  resources: ['urn:example:source', 'urn:karabakom:catalog:standard-read']
```

The client ID is reserved for internal decisions. Incoming OAuth tokens cannot claim it. Configure `application-assessor`, `application-uniqueness` and `application-publisher` independently. No grant follows from a setting. Do not use the legacy bare application inventory rule for this workflow.

The writer pins the policy revision and route on entry to Acceptance. Existing human work remains human. A provider intent preserves the route when it changes the qualification identifier. A server worker checks at most eight entries per pass, waiting two seconds between passes. Only the current enabled revision may commit an automatic decision. A disable followed by a re-enable never revives older tasks. A failed attempt leaves the proposal available for independent review if still valid. Declaring a required intent can requeue the same eligible route. A stale worker cannot clear a new qualification.

Only a complete retained compilation with matching positive deterministic decisions can proceed automatically. AI evidence is excluded. [Manual corrections](registration-api.md#offering-triage-commands) require independent human review even when the matcher agrees. A manual contribution excludes the proposal from the automatic queue. Nothing enables model traffic. REPLACE requires the exact provider predecessor. Review and publication remain separate commits. The private confirmation binds the mode, reason, policy revision, correlation, resources and intent to its actor, qualification, validated effect and snapshot. Historical decisions survive a routing change. Live authorization and availability remain mandatory.

### Offering-level Triage

The private inbox tracks the most recently assessed receipt for each stable provider, origin, source and offering identity. Review the [command and authorization contract](registration-api.md#offering-triage-commands). A resubmission request has no rejection effect. It follows the original offering until its local technical revision changes. A new review pin cannot change the prior published graph.

A correction is a separate immutable record with an author, reason, previous version, typed selector, context digest, canonical IRI and exact edition. The operator must refresh the assessment before approval. An edit first commits the correction, then starts synchronous reassessment from verified admission evidence. The two commits allow explicit REASSESS recovery. A changed context, incompatible or negated term, conflicting match or invalid authority withholds the correction. A removed selector is archived when a complete new selector inventory is available. The system never matches an old override to a new offering by label.

An active correction enters the association digest. It keeps its origin when a deterministic result agrees. Approval checks the author and prohibits self-confirmation. The writer compares every contributing correction version before new confirmation and publication. Replay and eligibility retain live authorization checks.

### Independent human review

AR.10.6 prepares one bounded proposal per eligible deterministic offering in a multi-offering submission. Native compilation follows the selected bindings' reachable declarations and the inverse owner links for interface operations and provider roles. It refuses to publish a closure containing additional binding, operation or role declarations outside the selected group. Acquired compilation projects the normalized operation, tool or skill. The review references its immutable source admission. Current evidence is checked again for approval. The existing journal keeps the association, human confirmation and application publisher decision separate. Graph validation, ownership and current authority checks still apply at confirmation and publication.

The provider can follow the [review identifier](registration-api.md#offering-receipt-pages) from a receipt. A review ID is stable across unchanged scoped evaluations. Readiness is historical. A previous rejection, withdrawal or supersession cannot be reversed by resubmitting the same review. Explicit predecessor intent applies to the selected offering. A new review never withdraws the existing publication by itself. Shared references remain subject to withdrawal checks. The runtime still requires valid grants and lease evidence before returning a usable endpoint.
