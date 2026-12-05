# Ecosystem Integration architecture assessment

## Step 24.7 MCP catalog subset

`McpCatalogAcquisition` uses the installation's `SecureAcquisition` grants for one `server/discover` request and at most eight `tools/list` pages. Each response has a private acquisition receipt. Only a terminal, bounded catalog may advance an immutable workspace revision. The compiled `McpCatalogAdapter` retains source-local tool names, descriptions, supported annotations and bounded input and optional output schemas. A missing output schema remains unknown. Selectors identify the operation and exact input or output property in that revision.

The first publication conversion accepts a reviewed request-response READ tool with one required string input property and one required string `structuredContent` output property. An authenticated owner can supply that scalar output shape when the acquired catalog omits it, bound to the exact source revision and independently reviewed without altering acquisition evidence. The owner supplies the reviewed endpoint, asset kind, version and labels. Its MCP protocol binding uses the existing offering, contract, correspondence and intent pipeline; the publication service still requires independent review. This subset does not execute or proxy the tool. Metadata acquisition creates no native availability lease. The [final acceptance record](../analysis/mcp-importer-final-acceptance.md) states the qualified boundary.

The lowest-risk first integration is an OpenAPI description that can produce one reviewable offering with an exact contract and binding. A successful fetch proves possession of a description. A successful publication additionally requires an authorized owner, validated definitions and a decision against the current installation. The existing Interface model already distinguishes REST, MCP and A2A. Introducing three semantic models would discard that distinction between a capability and its exposures. [Interface model](../semantic-metamodel-interface.md)

[Approved decisions](../adr/0027-governed-ecosystem-integration.md) · [Standards and interoperability](ecosystem-standards.md) · [Import controls and lifecycle](ecosystem-import-controls.md) · [Roadmap](../../ROADMAP.md)

## First-release publication boundary

OpenAPI intake and mapping produce a private revision-bound proposal. The owner can prepare a supported operation for governed publication. Step 24.6 defines the shared handoff for OpenAPI operations, MCP tools acquired read-only in 24.7 and A2A Agent Card skills acquired in 24.8. The shared registration and governance services must link the exact technical selector and explicit owner assertion to an authorized registered member and revision, independently review every binding, and commit through existing publication. Generated questions, answer-derived candidates and automatic reuse cannot approve a binding. The private clarification operations below describe retained implementation outside the release workflow. The maintainer approved the handoff. The [Step 24.6 acceptance record](../analysis/governed-import-publication-acceptance-continuation.md) tracks implementation and qualification. The essential management API and free, internationalized Studio use this workflow for all three sources. [First-release decision and handoff requirements](../adr/0028-first-release-scope.md)

## Verified components and proposed reuse

Module names below resolve under [libraries](../../libraries/). Symbols in the second and last columns identify implementation and test classes respectively. The middle two columns describe future work. The native ontology distributions live under [ontology](../../ontology/).

| Module or distribution | Verified owner and responsibility | Reuse and required addition | Risk or gap | Existing tests |
|---|---|---|---|---|
| karabakom-setup | [Installation](../../libraries/karabakom-setup/src/main/java/org/karabakom/setup/Installation.java), [Intent](../../libraries/karabakom-setup/src/main/java/org/karabakom/setup/Intent.java) and [Composition](../../libraries/karabakom-setup/src/main/java/org/karabakom/setup/Composition.java) read configuration and verify the installed lock | Bootstrap integration after the existing installation is ready. Add an optional policy outside ontology selection | Source edits must never trigger recomposition | [InstallationTest](../../libraries/karabakom-setup/src/test/java/org/karabakom/setup/InstallationTest.java) |
| Native metamodel | Core identities/revisions, Asset, Capability, Data, Interface, Governance and Mapping vocabularies | Project selected operations into existing packet shapes | Technical detail alone cannot satisfy mandatory semantic slots | [CoreModelIntegrationTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/CoreModelIntegrationTest.java), [InterfaceModelIntegrationTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/InterfaceModelIntegrationTest.java), [MappingModelIntegrationTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/MappingModelIntegrationTest.java) |
| karabakom-engine | [OntologyCatalog](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/catalog/OntologyCatalog.java), [OntologyResolver](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/ontology/OntologyResolver.java), [SemanticEngine](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/SemanticEngine.java), [KnowledgeGraphBuilder](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/graph/KnowledgeGraphBuilder.java) resolve offline imports and compose graph roles | Resolve manifest citations against the selected edition | Remote schema references must never enter the ontology resolver | [OntologyResolverIntegrationTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/OntologyResolverIntegrationTest.java), [KnowledgeGraphIntegrationTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/KnowledgeGraphIntegrationTest.java) |
| karabakom-engine | [ShaclValidationEngine](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/validation/ShaclValidationEngine.java), [ShapeSet](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/validation/ShapeSet.java), [ReasoningSession](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/reasoning/ReasoningSession.java) supply composition validation and scoped inference | Use existing publication validation and installed term lookup | Bypassing admission or preparing inference per import would change readiness and memory | [ValidationCompositionIntegrationTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/ValidationCompositionIntegrationTest.java), [ReasoningSessionTest](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/reasoning/ReasoningSessionTest.java) |
| karabakom-persistence | [EnterpriseKnowledgeStore](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/EnterpriseKnowledgeStore.java), [Tdb2KnowledgeStore](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java) own exclusive installation handle, writer transactions, head and immutable packets | Add private transactional workspace repository on same owner | Writer contention, migration and restore coverage | [StoreTest](../../libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/StoreTest.java), [Tdb2TermCompatibilityTest](../../libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/Tdb2TermCompatibilityTest.java) |
| karabakom-persistence | [RegistrationInbox](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/RegistrationInbox.java), [RegistryJournal](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/RegistryJournal.java), [PublishedMembership](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/PublishedMembership.java) and [PublishedDescription](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/PublishedDescription.java) separate pending intake, governance and public reads | Record receipt and publication references, restrict all projections to existing membership | Raw source material entering public graphs or backups without controls | [StoreTest](../../libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/StoreTest.java) |
| karabakom-registration | [RegistrationHttp](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/RegistrationHttp.java), [RegistrationService](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/RegistrationService.java), [SubmissionPolicy](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/SubmissionPolicy.java) handle bootstrap, authenticated bounded packets, idempotency, exact write sets and receipts | Submit selected packet through normal service with verified owner authority | Operator may have no provider grant. No privileged internal submit shortcut | [RegistrationTest](../../libraries/karabakom-registration/src/test/java/org/karabakom/registration/RegistrationTest.java) |
| karabakom-security | [ResourceServer](../../libraries/karabakom-security/src/main/java/org/karabakom/security/ResourceServer.java), [VerificationKeys](../../libraries/karabakom-security/src/main/java/org/karabakom/security/VerificationKeys.java) verify installation audience, issuer and grants, enforce local assignments and emit security events | Extend exact operation/source permissions and owner scoping | A source URL or Agent Card signer cannot establish local provider identity | [ResourceServerTest](../../libraries/karabakom-security/src/test/java/org/karabakom/security/ResourceServerTest.java) |
| karabakom-registry | [SemanticRegistry](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java), [EffectiveAuthority](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/EffectiveAuthority.java), [MappingReviews](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/MappingReviews.java), [EffectiveMappingReviews](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/EffectiveMappingReviews.java) and [EndpointSelector](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/EndpointSelector.java) own review, scoped grants, publication decisions and historical review evidence | Reuse directed, revision-bound independent review and existing withdrawal path | New draft ownership and changes to selector targets need validation | [RegistryTest](../../libraries/karabakom-registry/src/test/java/org/karabakom/registry/RegistryTest.java), [ReviewDefinitionTest](../../libraries/karabakom-registry/src/test/java/org/karabakom/registry/ReviewDefinitionTest.java) |
| karabakom-discovery | [DiscoveryService](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/DiscoveryService.java), [ContractCompatibility](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/ContractCompatibility.java), [MappingCompatibility](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/MappingCompatibility.java), [TechnicalBinding](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/TechnicalBinding.java) evaluate authorized current tuples, grouped contracts and reviewed mappings | Project only published tuples, add explicit observation/drift policy if approved | A schema, cached tool description or source name could falsely establish compatibility | [ContractCompatibilityTest](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/ContractCompatibilityTest.java), [MappingCompatibilityTest](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/MappingCompatibilityTest.java), [UsageEligibilityTest](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/UsageEligibilityTest.java) |
| karabakom-runtime | [RuntimeRegistry](../../libraries/karabakom-runtime/src/main/java/org/karabakom/runtime/RuntimeRegistry.java), [RuntimeStore](../../libraries/karabakom-runtime/src/main/java/org/karabakom/runtime/RuntimeStore.java), [MemoryRuntimeStore](../../libraries/karabakom-runtime/src/main/java/org/karabakom/runtime/MemoryRuntimeStore.java) verify published pins, issue expiring generation-fenced leases | Extend the existing registry facade with a separate observation read path | Lease methods have no external observation semantics | [MemoryRuntimeStoreTest](../../libraries/karabakom-runtime/src/test/java/org/karabakom/runtime/MemoryRuntimeStoreTest.java) |
| karabakom-provider-sdk | [ProviderConfiguration](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/ProviderConfiguration.java), [ClientCredentials](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/ClientCredentials.java), [ProviderClient](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/ProviderClient.java), [Wire](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/Wire.java) implement configured HTTPS provider operations | Reuse conventions for credential indirection and TLS | Provider SDK is a submitting client, lacks safe arbitrary destination acquisition | [ProviderSdkTest](../../libraries/karabakom-provider-sdk/src/test/java/org/karabakom/provider/ProviderSdkTest.java) |
| karabakom-registration / discovery | [RegistrationHttp](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/RegistrationHttp.java) and [DiscoveryHttp](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/DiscoveryHttp.java) expose bounded HTTP, status translation and shared application services | Mount authorized management routes at host boundary with separate budgets | Parser work on handler threads starves discovery | [RegistrationTest](../../libraries/karabakom-registration/src/test/java/org/karabakom/registration/RegistrationTest.java), [DiscoveryRequestTest](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/DiscoveryRequestTest.java) |
| karabakom-mcp-server | [McpApplication](../../libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpApplication.java), [McpAdmission](../../libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpAdmission.java), [McpListener](../../libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpListener.java), [SemanticTools](../../libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/SemanticTools.java) provide authorized inbound HTTPS and the three semantic tools | Reuse matching SDK coordinates at outer integration client only | Client code sharing admission state, optional features or server dependencies could alter qualified behavior | [McpFoundationTest](../../libraries/karabakom-mcp-server/src/test/java/org/karabakom/mcp/McpFoundationTest.java) and [packaged probes](../../tests/packaging/verify-mcp.py) |

## Compiled framework

The [integration module](../../libraries/karabakom-integration/pom.xml) depends on persistence and security. The root that already owns the installation constructs ImportWorkspace with its ImportStorage handle, ResourceServer, immutable source assignments and compiled adapters. It closes the Knowledge Store using its existing lifecycle. Constructing the workspace performs no I/O. Standalone REST and MCP launchers require no additional services to start.

An assignment binds an opaque installation-local UUID, provider grant, technical format, configuration reference and adapter identity. The authenticated issuer and configured provider partition durable state. The source UUID, source description and technical provider name carry no authority. The source becomes available after create succeeds. Its head starts empty. A successful new revision advances the head only from the caller's expected revision. Reading the source header returns the creation and last head-change timestamps. Earlier drafts remain readable by digest.

To add a compiled adapter, implement IntegrationAdapter, declare a stable implementation ID/version and exact supported source type, media type and format version. Supply the adapter to the host constructor. Duplicate implementation identities or source assignments fail construction. Only trusted, reviewed implementations may supply sanitized TechnicalMetadata. Preserve operation ordering, input/output schema citations, bindings, security scheme names, extension names and missing/unsupported diagnostics. Remove credentials, example values and customer data before returning descriptions. No adapter receives a store, credential or transport. The test-source synthetic implementation has no production registration.

The version-one revision key is SHA-256 over UTF-8 compact Gson serialization of the ordered version tag, source configuration, adapter identity and normalization result. The content digest separately identifies the input text encoded as UTF-8. Repeating an equivalent normalized result under the same source and adapter reuses its immutable draft. Each attempt UUID binds its own content digest and result. Reusing an attempt UUID with different evidence fails. Diagnosed rejection records a receipt without advancing the head. Input envelope, authorization and stale-head failures abort before committing. These are private technical states. Semantic enrichment, synchronization and submission are later gates.

## Secure acquisition

The trusted installation host constructs one `SecureAcquisition` for its existing `ImportWorkspace` and closes it at shutdown. Construction reads local trust material only. The outer integration module owns the acquisition policy, transport and credential resolver. Semantic Core, discovery, runtime and the MCP listener have no production dependency on acquisition. The provider SDK's HTTP client accepts configured provider endpoints but offers no per-request binding to an authorized DNS answer. The acquisition client uses JDK sockets, JSSE and SHA-256. It adds no runtime coordinate.

An `AcquisitionGrant` binds the entire immutable source configuration, metadata purpose, HTTPS GET, exact authority and path, explicit peer addresses, server trust and optional bearer reference. The caller supplies its verified principal, source UUID and unused attempt UUID. The service checks the installation assignment, persisted configuration and live write permission before DNS and repeats authorization on the verified channel. A supplied byte array follows the same owner check, receipt and size ceiling. Treat it as immutable during the call. The service returns bounded private bytes for the authorized caller. Acquisition performs no parsing, execution, mapping or publication.

Each fresh connection resolves once through a dedicated bounded resolver and validates every answer. Up to 32 individual IPv4 /32 or IPv6 /128 grants can represent an enterprise endpoint. Any mixed denial fails the operation. Only the first authorized address is used. A direct, proxy-free TCP socket connects to that address. The client checks its peer and wraps the connected socket with JSSE using the original hostname, HTTPS endpoint identification and DNS-name SNI. TLS 1.2 and 1.3 use platform PKIX anchors or a host-supplied enterprise CA store, and certificate validity is checked before credentials. The host must keep JVM trust settings fixed. Online AIA/revocation retrieval and TLS debugging are outside the supported process profile. There are no client keys, ambient authentication, transferred cookies, retries, pooled sockets or automatic redirects.

Destinations require canonical lowercase ASCII DNS names or address literals, an explicit absolute path, and an approved port (443 by default). Queries, fragments, userinfo, IDNs, percent escapes, scoped IP literals, numeric aliases and dot segments are unsupported. The hard-denial table in `OutboundDestination` covers loopback, link-local, unspecified, multicast, reserved ranges, documentation and protocol-assignment networks, transition prefixes and known cloud metadata addresses. IPv6 requires global-unicast space or ULA and must pass that table. Explicit pins may authorize RFC 1918 addresses and enterprise ULA. Approval of a hostname alone never grants network access. The prefix table is maintained against the IANA registries. [IPv4 special-purpose assignments](https://www.iana.org/assignments/iana-ipv4-special-registry/) and [IPv6 special-purpose assignments](https://www.iana.org/assignments/iana-ipv6-special-registry/)

Credential configuration holds either one exact environment name or a dedicated mounted root and single key. The host binds that reference to the source and verified endpoint. Only printable non-space ASCII bearer bytes are accepted. Provision secret files without a trailing newline. The trusted provisioner owns the root, its ancestors and the projected directories. Kubernetes key and generation symlinks may resolve to a regular file inside the mount. The resolver canonicalizes and checks containment, then opens the resolved file without following a final symlink. An untrusted writable mount or shared general-purpose directory is outside this trust model. Resolution occurs per authorized operation without caching. File rotation becomes visible at the next open. Environment rotation follows the process environment lifecycle. Temporary credential bytes are cleared after use. Process environment strings and TLS implementation buffers have JVM-managed lifetimes. New provider types require reviewed compiled resolver code.

| Resource | Default | Upper bound and rationale |
|---|---:|---|
| DNS, connect, handshake | 1,000 / 2,000 / 3,000 ms | 60,000 ms each. Bound local resolver occupancy and enterprise TLS establishment separately. |
| Read inactivity / total network work | 2,000 / 8,000 ms | 60,000 ms each. The total deadline also bounds request writes and a slow trickle. |
| Response or supplied document | 65,536 bytes | 1 MiB. Count bytes while streaming, independent of declared length. |
| Header section | 8,192 bytes | 32 KiB. Stop reading before decoding untrusted fields. |
| Credential | 4,096 bytes | 8 KiB. Bound file reads and bearer header construction. |
| Concurrent operations | 4 | 32 installation-wide, one per source. Includes receipt work. No pending queue. |
| Retries, redirects, decompression | 0 | Fixed. Reject encoded bodies, transfer codings and redirects. |

HTTP/1.1 acquisition accepts status 200 and identity bodies with Content-Length or close framing. Only recognized media names or a fixed classification enter evidence. The response has no authority to initiate another request. A stalled worker retains its permit until it exits. Native resolver calls that outlive cancellation remain confined to a bounded, zero-queue DNS pool. Remote work runs outside store transactions and reasoning locks. The total network budget excludes synchronous host authorization, audit and the short private journal transaction.

On success the workspace stores the actor, source configuration, operation, UTC time, sanitized authority, status, media classification, declared and received lengths and SHA-256. Each acquired document needs a fresh attempt ID. After an ambiguous completion, read the private receipt. A consumed attempt is rejected before transport. Failures produce fixed correlation-based audit codes and leave the workspace head intact. The durable receipt identifies success even if a host audit consumer fails after commit. Audit consumers must be trusted, bounded and thread-safe.

The common address-bound TLS operation has no HTTP method, payload or model authority. A future compiled inference service can reuse it alongside credential resolution. Inference requires a separate grant binding provider, model, method, payload, disclosure decision, budgets and audit. Only metadata GET is implemented. A future POST must enter through an authorized protocol service. No code in deterministic discovery depends on the presence of either service.

## Proposed boundaries and data flow

Start with one outer Maven module, provisionally karabakom-integration. Source management, acquisition policy, normalization, manifest resolution, synchronization, workspace access and API DTOs can be packages. Compile adapter implementations into an explicit registry keyed by protocol and supported dialect. Add a module only if optional packaging or dependency isolation demonstrates a concrete need. The composition root supplies existing service handles. If the present standalone launchers cannot attach the service without a cycle, put the wiring in an outer host and keep an inward-facing route interface beside the existing bootstrap hooks. Preserve standalone server packaging. [MCP hosting decision](../adr/0022-embedded-mcp-https-listener.md)

```mermaid
flowchart LR
 Operator --> Management --> Jobs
 Jobs --> Acquisition --> Adapter --> Workspace
 Workspace --> Enrichment --> Intake --> Governance --> Published
 Published --> Discovery
 Registry --> Discovery
 Discovery --> REST
 Discovery --> MCP
```

```mermaid
flowchart TD
 Host --> Integration
 Host --> Server[MCP Discovery Server]
 Integration --> Registration
 Integration --> RegistryServices[Semantic Registry]
 Integration --> Storage[Existing persistence owner]
 Integration --> Security
 Server --> Discovery
 Discovery --> Runtime
 Storage --> Setup
 Setup --> Engine
```

Arrows in the second diagram indicate selected dependencies. Public application operations accept an authenticated actor, source ID, expected revision, request ID and typed command. Internally, an adapter declares supported document/profile versions and translates bounded evidence into normalized metadata. Only acquisition holds an outbound transport. Supply a bounded document lookup or page port with an allowlisted operation set for MCP. Adapters get neither store handles nor credentials. Unknown versions fail closed with a diagnostic. Adding an adapter requires compilation, review and fixtures.

Assign an opaque source ID to an owner-scoped configuration revision. Record protocol/profile, approved origin/path, acquisition principal reference, visibility scope, allowed references and limits. Scheduling belongs to deferred Step 24.9. A job captures these plus deadline, cancellation, policy digest, expected source head and installation identity. Normalize into source-local operation keys, interface/endpoint alternatives, direction, typed fields, container paths, media, schema dialect, explicit unknowns and evidence pointers. Preserve constraints that cannot be projected as private technical evidence. Adapter output has no write authority.

Network and parsing work precede a short compare-and-set workspace commit. One active acquisition per source/configuration generation, bounded worker pools, per-owner quotas and fair scheduling prevent refresh backlog. Use monotonic time limits for connect/read/total work, byte and node ceilings across references and pages, cancellation on shutdown and bounded retries. Numeric defaults need load evidence in 24.3. Expose counters by protocol and result, queue delay, duration, rejected limits and redacted correlation IDs. Never use free-form source text as metric labels. Explicit stale-generation, partial, denied, unsupported and transient errors carry a stage, stable code, safe pointer and retry classification.

Discovery reads only authorized local projections. It makes no outbound calls, waits for no workers and retains its 2,000 ms total deadline. Preserve one Knowledge Store, one Runtime Registry and the installation-owned, prepared OWL Micro session. Its fair interruptible gate serializes unequal comparisons within the discovery deadline. Startup preparation failure prevents readiness. Shutdown drains borrowers before close. Import workers may not borrow this comparator for bulk processing. Measure writer contention and memory pressure under mixed workload before accepting isolation. [ADR 0026](../adr/0026-installed-discovery-reasoning-session.md)

## Metamodel fit and publication criteria

| Requirement | Classification | Representation or residual gap |
|---|---|---|
| Source identity, configuration, acquisition identity | Operational metadata | Stable workspace ID plus owner, version and approved location. A published document may be pinned as an InterfaceSpecification revision. |
| Provider identity | Existing | Asset/provider role and local authenticated ownership are separate. Verify assignment before submission. |
| Technical operation and capability identities | Existing | Revision-owned InterfaceOperation plus identifier, stable capability and offering revision. Multiple protocols can expose the same offering. |
| Inputs and outputs | Existing | ContractParameters carry direction and cardinality. Require an explicit supported contract to publish. |
| Grouped contracts | Existing | ObservationContainer, contract slot, Data schema revision and owned elements preserve per-observation semantics. No array-length inference. |
| Structured schemas | Existing extension mechanism | Reference a pinned technical specification and map selected fields to Data elements and correspondences. Full JSON Schema semantics stay in the snapshot. |
| Protocol bindings | Existing | ProtocolBinding pinning operation, contract and offering. Native REST/MCP/A2A kinds already exist. |
| Authentication requirements | Operational metadata | Retain nonsecret scheme and scope alternatives with binding evidence. Local authorization operates independently. |
| Provenance and fingerprints | Existing plus operational | Pin description and digest in Interface evidence, retain acquisition actor, visibility, reference closure and parser version in workspace. |
| Historical revisions | Existing | Immutable revision and snapshot membership, linked to workspace publication receipt. |
| Incomplete metadata | Operational metadata | Explicit unknown/unsupported diagnostic, allow preview only for insufficient contract. |
| External availability | Operational metadata | Separate ephemeral, time-bounded observation for exact pins. |
| Semantic mappings | Existing | Qualified directional Mapping revision, endpoint selector, context, provenance and effective review. |
| Removal and withdrawal | Existing plus operational | Detect absence privately. Governed withdrawal changes active membership while preserving history. |
| Arbitrary schema execution or universally consumable authentication flows | Not required | No provider execution or gateway behavior. |

**Potential extension requiring separate approval.** A future requirement to discover partially specified capabilities could need an explicit contract-completeness predicate with scoped unknown input/output guarantees. Present design keeps them private. Prefer that alternative until a competency question cannot be met. If adopted, absence in older editions must remain unknown, incomplete results must never satisfy an exact compatibility requirement, and new SHACL targets, graph projection, migration, historical read, all edition transitions, restore and REST/MCP parity need qualification. No material metamodel change is needed for the proposed complete-contract subset. [Capability](../semantic-metamodel-capability.md) Ã‚Â· [Data](../semantic-metamodel-data.md) Ã‚Â· [Discovery contract](../semantic-discovery.md)

## Semantic Mapping Manifest

The integration module accepts private candidate annotations. Version 1 accepts one JSON object or one YAML
mapping with the same fields. The [machine-readable schema](../../libraries/karabakom-integration/src/main/resources/semantic-mapping-v1.schema.json)
describes the wire structure. The application additionally enforces the limits, uniqueness, identifier syntax
and reference checks below. All fields are required. Unknown versions, fields, enum values, duplicate keys,
explicit YAML tags, anchors, aliases and multiple documents fail closed. Use `application/json` or
`application/yaml`. Quote the YAML version string `'1'`. Strings retain their original code points.

| Field | Contract |
|---|---|
| version, id, revision | Format string, lowercase canonical UUID, positive sequential integer revision. |
| source, artifact, content | Workspace source UUID, immutable normalized draft revision and its stored source content SHA-256. The draft identifies the exact configuration, format and adapter. |
| composition | Installation composition identity returned by the existing store ontology lookup. Its lock pins original distribution bytes, release, module and graph membership. |
| entries | At most 32 uniquely identified proposals. Each binds an entry UUID, selector, meaning, concept IRI and exact edition graph IRI. |

Canonical JSON uses compact Gson string escaping, object keys in Java String order and entries in Java UUID
order. Selector segments retain their order. The fingerprint is lowercase SHA-256 over these UTF-8 bytes.
Transport whitespace and object-member order carry no meaning. For deployed examples see the
[synthetic manifests](../../examples/semantic-mapping/). Their source UUIDs and hashes apply only to the
corresponding qualification inputs. A new source or changed installed edition needs its own validated submission.

### Technical selectors and meanings

Each selector has a target enum and an array of literal inventory keys. A path segment can contain a slash.
No expression, JSON Pointer decoding, dynamic reference traversal or namespace search occurs. In the following
table, angle brackets stand for a single exact key. The OpenAPI operation key hashes the lowercase HTTP method,
one space and path template. Missing or duplicate operationId has no role in the address.

| Target | Path below the normalized inventory |
|---|---|
| CAPABILITY | operations / &lt;operation key&gt; |
| INPUT | Operation followed by requestBody |
| OUTPUT | Operation followed by responses / &lt;status&gt; |
| PARAMETER | Operation followed by parameters / &lt;location/name&gt; |
| SCHEMA | Parameter followed by schema, request/response group followed by content / &lt;media type&gt; / schema, or schemas / &lt;definition key&gt; |
| PROPERTY | Schema followed by properties / &lt;exact name&gt;. Continue with nested properties or items. An items endpoint has target SCHEMA. |

A grouped message has one input or output selector, with separate media alternatives. Reused and recursive schemas
are addressable at their finite normalized definitions, including bundle-qualified keys. A selector never crosses
a reference implicitly. Provider metadata, header correspondence, arbitrary schema keywords and composed-schema
branch addressing are outside this selector profile. When an operation reports a collapsed duplicate parameter, all parameter selectors for that operation receive AMBIGUOUS_SELECTOR. Other target families remain addressable.
A partial draft carries a review diagnostic. All source diagnostics remain available on its private revision.

DENOTES proposes one primary meaning. Capability, message and schema targets accept asserted OWL/RDFS classes or
SKOS concepts. A schema can also denote a datatype. A property or parameter can denote an object property, datatype
property or datatype. TOPIC is additive and accepts a class or SKOS concept on any supported target. Validation
uses exact lookup in the selected installed ontology graph. Occurrence alone is insufficient. The composition
and family graph jointly identify the edition. No claim of individual document authorship follows from family membership.

### Application operations and source evidence

The installation host obtains the service through `ImportWorkspace.mappings()`. Submit a document through
`submit` or a typed selection through `manual`. The workspace verifies the current provider grant before reading
the immutable draft. Exact reference validation is part of the import write operation. Interactive concept search,
language-tagged labels and definitions remain subject to the existing concept discovery grant. A Studio client can
pair a displayed concept with its authoritative graph and IRI. Validation rejections expose a fixed diagnostic code and the affected entry UUID when known. Source-access denial follows the workspace disclosure rules.

Source assignments can select `new OpenApiAdapter(true)` (normalization version 2). The default constructor retains
version 1 and its citation-only `x-semantic-ref` behavior. On an operation, request body, response or supported schema node, `x-karabakom` is an array of one to
eight concept IRI strings with implicit DENOTES semantics. The adapter retains their SHA-256 values and structural
locations. An invalid extension produces a diagnostic. Example synthetic source fragment:

```yaml
x-karabakom:
  - https://gov.tesseract.academy/def/insurance#InsuranceUndertaking
```

`fromAnnotations` converts source digests using exact concept/edition witnesses from the producer or a verified
operator selection. Missing witnesses stop conversion. Multiple editions for a witness require clarification.
`explicit` verifies an already constructed selection against all retained alternatives on each selected node.
Source hashes avoid storing arbitrary extension text. Evidence is the immutable source, technical path and
verified reference. Free-form evidence, actor claims, custom methods and approval flags are outside v1.
Actor issuer, client and subject come from the verified principal. MANIFEST attests who submitted a document. The application makes no claim about who originally drafted its contents. Neither source text nor manifest content
can set these fields.

The bounded token reader accepts 65,536 UTF-8 bytes, depth 32, 8,192 nodes and 4,096 UTF-16 units per scalar.
Selectors have 2 to 24 segments of at most 256 units. Concept and edition IRIs have at most 512 units.
Each workspace admits four concurrent validations. A shared two-second cooperative budget covers validation
and passes remaining time to each ontology lookup. Storage transaction completion, lock waits and hard CPU
preemption have no independent deadline guarantee. Private payloads have a 131,072 UTF-16 unit ceiling.
32 entries bound pairwise duplicate/alternative findings to 496 plus at most 32 partial-inventory findings.

### Persistence and governance handoff

The existing private workspace graph stores immutable, owner-scoped manifest revisions and actor evidence.
Every append verifies the source draft in the writer, enforces sequential revisions and rechecks the grant
before commit. Exact replay returns the same candidate. A different actor, method or payload at an occupied
revision conflicts. The store permits 32 candidate revisions per source draft within its existing owner quota.
Read a revision through `read`. `alternatives` returns the original candidates for an exact private target.
`conflicts` groups duplicate proposals and incompatible primary meanings across those revisions within their
own composition. Compatible topics coexist. No origin or revision order resolves alternatives.

The authoritative Step 22 selectors operate on registered designations, citations, resources, revisions and
granted contract/schema-owned members. After registration, Step 24.6 must identify the corresponding registered
entities, establish ownership and exact endpoint grants, then use existing review jurisdictions for any governed
relationship. Business correctness and governance approval require independent decisions. Candidate annotations
never establish concept equivalence, historical schema compatibility or published provider capabilities.

For grouped governed endpoints, the collection slot, binding-owned container and schema-owned member jointly
establish context. A field correspondence belongs to the binding revision. A grant must establish ownership
of the ContractParameter, DataElement or ParameterCorrespondence at the selected revision. Only independently
approved, applicable directional EXACT mappings support the existing substitution path. See the
[governed mapping specification](../semantic-metamodel-mapping.md).

## OpenAPI import profile

The trusted host registers `OpenApiAdapter` with the existing `ImportWorkspace`.
It obtains each document with `SecureAcquisition.supplied` or `fetch`. It submits
the returned documents, acquisition attempt IDs and one logical root name to
`submitAcquired`. Members use the source's configured JSON or YAML media type.
Each source owns its own logical namespace. The write-authorized caller must
present matching receipt evidence. The raw-string workspace entry rejects this
adapter. The public SPI can translate an in-memory string independently of a
store. Only the workspace can create a private revision.

| Area | Qualified representation or disposition |
|---|---|
| Input families | Exact 3.0.4, 3.1.1 and 3.2.0. JSON uses strict Gson streaming. YAML uses SnakeYAML events, string keys, JSON-style plain numbers, lowercase booleans and null. Quoted scalars retain their text. Other patch versions and Swagger 2 are rejected. |
| Identity and provenance | A source UUID and SHA-256 of lowercase method, space and path template select an operation. Changing the operationId retains this selector. Changing the path or method gives a new selector. The declared title and hosts supply no owner identity. Duplicate operationIds generate diagnostics. Revision and member fingerprints are separately available. |
| API and operations | The contract JSON stores info, tags, method, path, operationId, summary, description, tags and deprecation when present. Supports standard Path Item methods and QUERY in 3.2.0. Additional operations, webhooks, callbacks and links have no executable binding. Unknown members generate findings. |
| Parameters and bodies | Override path parameters by the same name and location at the operation layer. Retain required, style, explode, allowReserved, descriptions, request bodies and media-specific schemas. Each response status or default has its own description, supported headers and media contracts. A status beginning with 2 identifies success. |
| Servers and authentication | Operation declarations override path and root servers. Retain eligible URLs, variables and enum constraints. Omitting variable defaults generates a finding. Keep security requirement alternatives, scheme names and scope arrays. HTTP and API key declarations retain their supported fields. Flow details outside the allowlist generate findings. |
| Schemas | Preserve object properties, nesting, required arrays, primitive and array types, enum, const in modern profiles, formats, supported numeric, string and cardinality constraints, additionalProperties, readOnly/writeOnly and discriminator propertyName. Preserve composition branches for allOf, oneOf, anyOf and not. A recursive schema is represented through a named definition and a reference. |
| Dialect differences | 3.0 retains nullable and boolean exclusive bounds. The modern profiles support null in type unions, numeric exclusive bounds and boolean schemas. Unknown keywords, conditionals, unevaluatedProperties, discriminator mappings and unsupported constraints generate diagnostics. These records support technical inspection. They do not establish full JSON Schema validation. |
| Reference policy | The qualified syntax uses a local pointer or an explicit flat member name with optional pointer. Decode ~0 and ~1. Resolve array indices within bounds. The model reader uses an inline view and its two external loader entry points fail closed. Resolve the original reference-bearing contracts with a separate bounded traversal over those same acquired trees. Retain repeated and recursive schema relationships. Non-schema cycles mark the operation incomplete. Reject URI schemes, UNC names, traversal names and unsupported pointer syntax. Explicit dialect changes, base identifiers, dynamic and recursive reference mechanisms are outside the profile. Unknown anchors and vocabularies receive findings. |
| Privacy | Omit illustrative examples, external examples, documentation links and arbitrary extension payloads. Treat contract defaults separately and mark omitted constraints. Mark privacy-driven loss of fidelity. Preserve eligible `x-semantic-ref` URN strings on operations and schemas as unverified candidate evidence. Names, arrays and descriptive text are bounded. Literal screening recognizes configured credential markers and sensitive URL patterns. Free text remains untrusted and may contain information outside those patterns. |
| Diagnostics | Stable codes, severity, technical selector and optional logical document, section and remediation key support a future localized explanation. Fatal failures carry a source-level finding. An operation's complete flag records representation within this limited profile. The workspace stores drafts only. |
| Mapping and storage | The common projection cites the structured contract. Inputs, output statuses and bindings remain distinguishable. Semantic consumers can use the technical evidence under a source revision, subject to future mapping and review rules. No provider operation, semantic inference, AI client or publication runs here. |

The default document limit is 65,536 UTF-8 bytes, with up to 8 documents and
131,072 aggregate bytes per submission. Structural budgets are 32 levels,
8,192 value nodes per bundle, 4,096 UTF-16 units per scalar, 128 numeric
characters and absolute decimal scale 1,024. Explicit YAML tags, anchors,
aliases, merge keys, duplicate keys and multiple YAML documents are rejected.
Budgets include 128 operations, 512 parameters, 512 schema visits, 256
reference occurrences, 16 reference traversal levels, 128 diagnostics and
131,072 UTF-8 bytes of structured contract. Projection lists retain the
existing 32-entry ceiling. Four nonqueued permits bound parsing, with a
separate four-permit gate for acquisition-proof preprocessing per workspace.

The caller waits up to two seconds for an admitted parser worker. On timeout
or cancellation it interrupts the worker and returns a rejection. Traversal
and output also check the deadline. The worker holds its permit until exit,
has bounded input, and has no workspace, network reader or store handle.
Synchronous vendor code can finish after interruption. This bounds concurrent
outstanding work and caller wait under normal scheduling. Hard CPU preemption
and independent process memory isolation are unqualified. Acquisition,
trusted storage and caller scheduling are measured separately. See the
[acceptance record](../analysis/openapi-integration-acceptance.md) for
executable coverage and remaining limits.

### Deterministic matching of private technical drafts

Call `ImportWorkspace.mappings().match(actor, source, artifact, selectors)` with an immutable draft revision and one to six distinct selectors. Generating evidence requires the signed and local integration read, integration write and concept read grants. The service rechecks grants and confines each draft and receipt to the source assignment. Readers of generated evidence also require concept read permission. No matching operation opens network connections.

The first authorized request constructs a detached index from the store-owned ontology graph views. Each posting carries the installed graph, concept IRI and asserted categories. A workspace reuses its index until disposal. Reopen rebuilds it. Source text never enters the index. No new reasoning session, persistent index, assertion graph or Maven module is involved. Installation readiness and discovery use their existing paths.

The English profile uses installed identifiers, language-tagged English labels and selected authoritative annotations. Every indexed literal retains its original spelling, language, predicate and admission reason. The index admits an untagged label that repeats its identifier, a declared compact technical abbreviation, or a synonym covered by the reviewed IOF SupplyChain edition policy. Derived initials are retrieval hypotheses. The [lexical policy and edition evidence](../analysis/deterministic-lexical-hardening.md) specify these cases. No translation or language detection participates.

Step 24.5.2.2 generates private receipts under `english-3`. Historical receipts retain their original `english-1` or `english-2` identifiers and evidence. The immutable source revision and composition identify the contract and edition against which each decision was made.

| Stage | Contract |
|---|---|
| Retrieval | Look up target-local names and bounded descriptive phrases, including explicit reference digests. Normalized English word and identifier postings preserve qualifiers. Use up to twelve non-generic tokens per source phrase. For saturated postings, retain bounded exact aliases, recover qualified name suffixes and look up complete source phrases. Recovery permits 1,024 phrase probes and evaluation permits 2,048 terms per target. Retrieval alone establishes no business meaning. |
| Evaluation | Attribute observations to identifier, description, structure, context or explicit source-reference families. A policy observation can record a limitation. Multiple normalizations, labels and aliases matched against the same source remain one family. Generic object shape has zero weight. Named asserted property domains, XSD ranges and superclasses apply only where the technical evidence supports them. |
| Eligibility | Decisive type, range, format or explicit descriptive contradictions exclude the term from mapping entries. Informative but uncorroborated disagreement, generic identifiers and unsupported schema constructs can veto strong classification. Missing corroboration supplies zero points. Require an anchor worth at least 48 points and two distinct evidence families worth at least 18 each. |
| Ranking | Sum the highest contribution per family. Sort reviewable proposals by descending score, then IRI and exact edition. Assess every material challenger to the ranked leader before choosing the five presentation slots. Within the bounded comparison, an unresolved alternative remains eligible for presentation regardless of its distance from the leader. Scores order proposals and have no probability interpretation. |
| Classification | Require independent corroboration, a resolved source reference when supplied, a complete bounded assessment and a positive distinction from each material competing interpretation. A partial normalized draft prevents strong classification. Preserve unresolved competitors as ambiguous. Reviewable terms within 14 points, meaningful anchors, the same source alias and relevant structural or contextual evidence can establish material competition. A contained phrase in descriptive prose alone can refer to a participant rather than the named subject. Return unmatched for an empty reviewable set and a separate diagnostic for unsupported selectors. Up to five contradicted terms remain visible as diagnostics. |
| Persistence | Convert reviewable entries through the existing manifest validator and private workspace. Rejected diagnostics never produce entries. A request yielding no entries has no stored receipt. Evidence from a prior mapping never supplies corroboration for a new proposal. |
| Capacity | Six selectors per request, one active matcher per workspace, zero queued calls, a cooperative 30-second budget, 100,000 indexed identities, 64 lexemes per identity and 128 named neighbors per predicate. Structural checks are direct and bounded. Full OWL restrictions, arbitrary prose and production-scale latency remain outside this profile. |

Ranking uses 84 points for an exact source digest, 70 for an exact identifier or title, 60 for an exact prose phrase, and 58 for an exact identifier matching derived initials. A contained multiword phrase contributes 48 and a single word 28. A qualified ontology name ending in the technical name contributes 22. Independent descriptive agreement contributes 24 and a directly asserted superclass mention 22. An exact parent domain or distinctive domain property contributes 24, a parent qualifier 12, an applicable range 20 and a plain string range 8. Bounded explicit negation and disjoint supported datatype or format evidence veto the candidate regardless of score. A competing installed qualifier blocks strong classification without asserting OWL disjointness. An informative description without shared terms can withhold strong status without proving contradiction. Missing fields carry no negative OWL entailment.

The scorer, frozen datasets and qualification evidence define the supported quality claims. [Historical benchmark](../../tests/semantic-matching/README.md) and [independent hardening qualification](../../tests/semantic-matching/hardening/methodology.md)

The comparative gate evaluates the leading interpretation against at most 128 material rivals. A resolved source concept digest, a fully specified identifier qualifier relative to a contained alias, or an exact named subtype corroborated by an asserted domain property can distinguish the leader. A supported contradiction independently excludes the contradicted concept before this comparison. Longer definitions, missing translations and multiple synonymous annotations supply no comparative priority. Deterministic IRI and edition ordering controls display.

Direct named OWL class or property equivalence and repeated identities identify cases where the meaning can coincide but the installed receipt identity still needs selection. The private manifest preserves the exact edition and IRI. Broader, narrower and related concepts remain distinct. The matcher uses the existing asserted installation view. The approved enterprise mapping register and published discovery session do not supply comparative evidence.

Up to five unresolved proposals and five separately rejected alternatives are visible. A presentation overflow reports `ADDITIONAL_PLAUSIBLE_ALTERNATIVES`; incomplete comparison reports `COMPARATIVE_BUDGET_EXHAUSTED`. When no reviewable entry survives incomplete evaluation, the latter diagnostic accompanies an empty unmatched decision. Evidence recorded in the existing receipt identifies unresolved support or the location and rival identity of a successful distinction. [Comparative qualification](../analysis/comparative-disambiguation-acceptance.md)

## Private clarification and governed reuse eligibility

An application can call `MappingWorkflow.evaluate` for one to six selectors on an immutable source draft.
The authorized reuse check resolves each literal technical path. The current review grammar has no endpoint
for a private selector. The assessment identifies this missing binding or the technical problem. It reads
only the caller's assigned source and installed-context permission. A future positive association needs
a governed decision binding that target, authority for the requested scope, compatible current evidence
and validation at the persistence boundary. [Governance feasibility and publication handoff](../analysis/mapping-reuse-feasibility.md)

The workflow then calls English-3 through the ordinary private candidate service. Its summary distinguishes
original strong, ambiguous, unmatched and unsupported outcomes from targets still requiring interpretation.
A private selection can explain an ambiguous result while its proposed mapping still requires governance.
A conflicting private assertion, rejected set of options or missing business context may still require owner review.
An unmatched target with no proposals is counted as unmatched even if the owner could provide more documentation.
Counts cover the selected targets and authorized history observed during the call. Concurrent writes can appear on the next evaluation.

Use `ImportWorkspace.clarifications()` with the current source head and one selector to request a question.
The question cites the technical artifact and content fingerprint, generation, matching policy, composition,
edition-scoped alternatives, decision and evidence. English templates ask about the supplied request, response,
parameter role, documented meaning or vocabulary identity when the corresponding observations permit it.
A lack of distinguishing definitions is identified explicitly. Invalid selectors receive a correction diagnostic.
No returned meaning can also lead to a request for documentation or installation review. Only the established
setup lifecycle can change the installed vocabulary.

The question retains the original presentation, at most five more evaluated unresolved alternatives, the observed
omitted count and an incomplete-evaluation flag. These observations describe the bounded retrieval and comparison.
Unretrieved concepts cannot be enumerated. Existing conflicting private selections, where cited, retain their manifest
and entry identities. A client can present the labels and definitions and submit the selected pair behind the user's choice.

An answer selects an offered identity and exact edition, rejects the alternatives, records insufficient information,
leaves the target unresolved or requests metadata correction. The available choices depend on the question.
An optional note is untrusted evidence limited to 1,024 UTF-8 bytes. The deterministic service assigns no semantic
interpretation to that note. Submission names a saved question and revision and requires source read, write and concept
read authority. A selection enters the existing manifest validator with application-derived clarification provenance.
History and conflict inspection require current source and concept read authority.
[Private storage](../enterprise-persistence.md) and [Step 24.5.3 qualification](../analysis/ambiguity-resolution-reuse-acceptance.md)
