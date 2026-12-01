# Governed semantic registry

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

A caller processing governance declarations additionally needs `registry:declaration` over the same resources. These assertions retain their declared semantic meaning. Security ownership comes from exact administrator assignments and provider namespaces. Registry publication grants neither invocation permission nor runtime availability. The registry admits descriptive qualified mappings. Mapping review decisions and validation observations cannot be issued through provider publication.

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
