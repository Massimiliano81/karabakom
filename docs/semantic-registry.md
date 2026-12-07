# Governed semantic registry

[ADR 0031](adr/0031-unified-enterprise-catalog-and-automatic-governance.md) supersedes mandatory manual import, ordinary manual mapping and separate manual publication for the future ordinary provider lifecycle. It retains independent authorized human confirmation of an automatically proposed exact association. The operations below describe the **currently implemented** registry until the qualified Step 24.14 replacement and consumer transition occur. Their security, exact-revision, withdrawal and immutable-history controls remain in force.

The provider-free [Enterprise Semantic Catalog foundation](enterprise-semantic-catalog.md) is available through the trusted registry application service. Its namespace grants and vocabulary snapshots are separate from provider registration decisions.

Start `org.karabakom.registry.SemanticRegistry <installation> <port> https` with the registration runtime, the registry JAR and the installation's lock-selected ontology JARs. The launcher uses the existing keystore, password file, JSSE settings, worker pool, request limits and two shared admission permits. Local embedding code belongs to the trusted process. [Deployment](platform-deployment.md)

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

Add operator machine client IDs under `karabakom.security.authorization.operators` in the existing installation YAML. Operator and provider client IDs must be disjoint. The JWT still requires the trusted issuer, audience, signature, machine grant, lifetime and matching signed scope. The service checks the complete set of affected IRIs, including ownership-sensitive relationship endpoints. Grant only the permissions and identities required.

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

## Publication and history

The inbox retains its original ADMITTED receipt. A validator reparses the original bounded N-Quads, verifies its SHA-256 digest and composition, checks existing definitions and validates the proposed union of current assertions and the head's historical pins and any required exact revision pins against the installed enterprise shapes. An inactive registry revision referenced by a succession, contract or mapping revision pin can supply its immutable single-subject graph. Resolving a single revision from a previously unselected multi-subject historical packet fails closed. Citation verification resolves external terms against the selected ontology release. The evidence records the aggregate SHACL outcome, shape digest and paths. Successful validation does not measure focus-node coverage.

A successful VALIDATED decision records the plan with affected identifiers, owner, existing definitions, added graph names, payload, composition, policy and base snapshot. Subjects have independent graph names derived from SHA-256 of their IRI. Equivalent existing definitions require the same RDF terms for all outgoing statements and current membership of the actual immutable graph. Equivalent subjects in earlier multi-subject packets can produce a no-op. An inactive definition requires a separate membership decision. Historical definitions participate in collision detection. Distinct revision IRIs cannot reuse the same version identifier of a stable resource.

Inspect the plan and submitted assertions, then send its fingerprint in the `Publication-Plan` header for approval. Publication requires a separate authorized request carrying the same fingerprint. A changed head or policy requires fresh validation and approval. A successor can explicitly cite its predecessor. Both revision definitions remain available, and existing contract and binding pins keep their original targets. Adding a revision preserves earlier membership until an explicit membership decision.

The writer verifies the exact approved additions, defines immutable graphs, checks the resulting membership and citations, writes the snapshot and links the outcome before committing. A final grant check can abort all staged writes. A no-op records its outcome against the existing head. A completed retry checks caller jurisdiction and the original plan. Rejection closes a workflow. Withdrawal requires a published registration, an exact offering revision and a reason. Withdrawal requires an independent subject packet. The writer inspects current dependencies, rejects a broken reference and retains all immutable packets. A withdrawal event leaves the historical publication receipt intact.

The optional `automatic-application-v1` mapping under `security.authorization` takes `enabled`, `provider`, `composition` (the exact lock identity) and `resources` (exact IRIs). Its fixed category is a wholly new application and first revision with exactly four RDF statements covering both types, the version link and the string version identifier "1". It requires conformance to the entire pinned installation profile. During validation, an applicable rule records a system approval. Publication still requires a publisher. Omitting or disabling the rule selects manual approval.

## Operations and limits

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

## Governed import registration and withdrawal

For each imported binding and offering, list both stable IRIs and exact revision IRIs in the existing registration owner assignments. In the optional `registration.import-sources` mapping, associate each of those IRIs with the assigned source UUID. Native submission cannot define a reserved subject or extend its revision family. Prepare also records the reservation in private storage.

On an attached workspace the writer checks the live installation's source assignment. A standalone registry process needs `registration.import-configurations`, mapping the source UUID to the SHA-256 of the UTF-8 Gson serialization of its immutable `ImportWorkspace.Source`. This is the same configuration checked at source creation. The [packaged HTTPS rehearsal](../tests/packaging/discovery/import_publication_parity.py) configures this pin and exercises review and publication after a process restart.

Registry READ projects the selected correspondence evidence, assertion and submission identities, draft and intent digest under exact jurisdiction. Imported approval requires READ and APPROVE permissions and independence from both actors. A separately authorized publisher may be the reviewer. Validation and approval produce private decisions. Publication rechecks the exact approval, current grants, source and dependencies in the single writer before advancing membership.

For one published imported registration, POST to its existing withdrawal route with `Withdrawal-Base` (current snapshot UUID), `Withdrawal-Members` (comma-separated exact subject IRIs with no spaces) and `Withdrawal-Reason`. Include the offering revision, binding revision, each owned correspondence and each owned container. The existing offering-only request uses `Withdrawal-Offering` and its reason. The writer resolves the required members at the supplied base, checks each grant, rejects incoming dependencies and validates the successor. Historical publication replay returns the original publication receipt while active membership and runtime selection reflect the withdrawal.
