# KISS.1 · Architecture and complexity assessment

## Executive summary

Keep the installed discovery architecture. Its most consequential boundaries distinguish who can submit a claim, who can publish it, which revision a consumer may see, and whether a provider is currently available. Removing a layer at any of those transitions would save little packaging work and expand the security and recovery surface of the change. The strongest release opportunity is to defer positive import reuse until the maintainer decides what constitutes an authorized technical binding. The strongest immediate improvement is editorial: a new developer following the README encounters a “future Discovery service” after seeing the implemented service in its architecture diagram.

## Checkout and qualification baseline

Filesystem inspection found main pointing at `bb764a3fad187526331963534f85bc9409ae0ee8`. The working files, including uncommitted inputs, are the assessment subject. The ref identifies the checkout context only. The current [root POM](../../pom.xml) selects Java 27 and Jena 6.3.0. Java implementation lives under libraries, with ontology resources selected at installation. The public surfaces include the embedded engine, setup commands and lock, provider Java client, versioned HTTPS contracts for registration, registry, runtime, discovery and exploration, and an optional inbound MCP listener. The empty services and frontend directories contribute no reactor applications.

| Evidence | What it establishes |
|---|---|
| [Step 23 closure](mcp-discovery-server-final-acceptance-closure.md) | Historical 25-project reactor, 683 passing Java tests, five installation profiles, 13 transitions, five recoveries and cold restore. The scoped three-tool product profile passed. The general-purpose MCP suite failed with recorded dispositions. Credential rotation remains unverified. |
| [Step 24 roadmap](../../ROADMAP.md) and [ADR 0027](../adr/0027-governed-ecosystem-integration.md) | The checkout already contains the compiled integration framework, secure acquisition, OpenAPI normalization, declarative mapping and deterministic matching. Framework acceptance has a scoped exception. English-3 closed the independent matching gate after earlier failed attempts. |
| [Latest acceptance](ambiguity-resolution-reuse-acceptance.md) | Step 24.5.3 has implemented private clarification and eligibility checks. Standard regression recorded 855 test identities across 26 projects. Independent question grounding failed on three banking questions. Positive reuse R1–R4 lacks governed bindings. Step 24.6 is blocked. This is a new feature gate, with no demonstrated loss of the Step 23 discovery contract. |

After integration, the approved roadmap places AI assistance, Studio, production readiness and the independent demo before release in Step 29. Moving a gate or excluding an approved deliverable requires a maintainer decision. Historical results here establish milestone status only.

## Reactor and deployment boundaries

Arrows point from consumer to direct internal compile dependency. Labels abbreviate artifact names. All 26 projects are accounted for. The root and ontology parent aggregate builds. The two 0.2 editions are separately packaged versions with no declared module dependencies. Test and external edges are described below. [Reactor](../../pom.xml) · [Ontology aggregator](../../ontology/pom.xml)

```mermaid
flowchart LR
  MCP --> Discovery --> Runtime --> Registry --> Registration
  Registration --> Duration
  SDK --> Duration
  Registration --> Persistence
  Registration --> Security
  Integration --> Persistence
  Integration --> Security
  Persistence --> Setup
  Security --> Setup
  Setup --> Engine --> Native
  BankingAlignments --> Native
  BankingAlignments --> FIBO --> OMG
  BankingAlignments --> BIAN
  IOF --> BFO
  SAREF
  SSN
  Insurance
  Native02["Native edition 0.2"]
  Banking02["Banking alignments edition 0.2"]
  Root["Root (aggregator)"]
  OntParent["Ontology parent (aggregator)"]
```

**KEEP all module boundaries for release.** The 12 library JARs have consumers or dependency isolation purposes in the table below. Duration is the smallest defensible extraction: `AggregationDuration.parse` gives Registration and the Provider SDK a shared lexical contract without bringing Jena, TDB2 or server security into client applications. The two POM aggregators add no runtime indirection. The 12 ontology JARs separate native schema, selectable families and version-pinned editions. OMG and BFO supply upstream dependencies for FIBO and IOF respectively. BIAN and FIBO can enter through banking alignments, while SAREF, SSN and Insurance can be selected independently. Merging all resources would change classpath visibility, edition selection and the packaged recovery matrix. There is no separate API/implementation JAR pair to collapse.

The compile graph is acyclic. Engine adds banking alignments for tests. Integration adds Discovery and seven ontology distributions for tests; those edges exercise installed meanings without pulling import parsing into Discovery. External dependencies follow capabilities, including ARQ/SHACL in Engine, TDB2 in Persistence, Nimbus in Security, OpenAPI parser in Integration and Jetty/MCP transport in MCP Server. One maintenance hazard is transitive visibility: DiscoveryHttp imports Gson directly, while the Discovery POM declares only Runtime for production. A Setup dependency change could therefore break compilation several modules away. No unused external dependency was demonstrated by the static review. Classpath-loaded ontology resources, logging providers, parser implementations and independent consumers make a missing Java import insufficient deletion evidence.

## Component and functional assessment

| Component and disposition | Implemented responsibility, complexity and release judgment |
|---|---|
| Semantic Core · KEEP | SemanticEngine composes local loading, graph inspection, SPARQL and SHACL. An embedded consumer can use these without an installation or server. A generic service layer would duplicate that entry point. [Engine contract](../semantic-engine.md) |
| Universal Metamodel · KEEP | Seven semantic modules describe core identity, assets, capabilities, data, interfaces, mappings and governance. They share a native distribution. Separate vocabularies do not require seven Java services. Edition identity matters to persisted references. [Metamodel](../semantic-metamodel.md) |
| Ontology Engine · KEEP | Catalog resolution, import closure, named graph roles and scoped queries determine what counts as evidence. KnowledgeGraphBuilder and ShapeSet serve different queries and validation profiles. Flattening the graphs risks admitting out-of-scope facts. [Engine contract](../semantic-engine.md) |
| Domain Setup · KEEP | Setup resolves administrator intent against installed inventory. Installation reads the accepted composition lock. YAML, lock and loaded graphs represent distinct stages that detect drift. Consolidating them would shift errors into startup or discovery. [Setup](../domain-setup.md) |
| Domain Packs · KEEP | Banking, manufacturing and limited insurance exercise reuse across domains. Separate artifacts keep optional vocabularies out of Native. Maintain selection recipes and edition probes despite their testing cost. [Domain packs](../multi-domain-packs.md) |
| ABox Persistence · KEEP | Tdb2KnowledgeStore owns transactional state, including immutable snapshots, inbox, journal and private import storage. PublishedMembership and PublishedDescription constrain reads. Splitting stores would complicate atomicity, restore and ownership. [Persistence](../enterprise-persistence.md) |
| Security · KEEP | ResourceServer and VerificationKeys centralize identity, verifier configuration and grants. Operation-, owner- and audience-specific checks protect different disclosures. Removing a later current-grant check can expose historical or withdrawn information. [Security](../provider-security.md) |
| Registration API · KEEP | RegistrationService.submit admits versioned owner submissions with replay handling. A receipt is useful before review completes. Combining submit and publish would erase that distinction. [Registration](../registration-api.md) |
| Semantic Registry · KEEP | SemanticRegistry, MappingReviews and EffectiveMappingReviews separate recorded review from effective authority over published revisions. Evidence must remain interpretable after revocation. Import approval cannot be inferred from registered directional mappings. [Registry](../semantic-registry.md) |
| Provider SDK · KEEP | ProviderClient.bootstrap, submit and status support a small authoring path and explicit recovery. registerInstance and heartbeat carry a generation-bound lease. AccessTokenProvider allows caller-managed credentials. Hiding all these operations behind automatic publication or heartbeat would change authority or lifecycle. [Provider walkthrough](../provider-sdk.md) |
| Runtime Registry · KEEP | RuntimeRegistry.register/renew and currentlyPublished link volatile provider leases to durable published facts. MemoryRuntimeStore enforces expiry and generation checks. RuntimeStore has a concrete lifecycle contract even with one production backend. A persistent lease store adds restart semantics and recovery cost without a current requirement. [Runtime](../runtime-registry.md) |
| Semantic Discovery · KEEP | DiscoveryService combines authorized current and pinned facts, semantic and contract compatibility, and exact availability. Separate technical, mapping and usage checks explain distinct rejection reasons. Consumers invoke the provider directly. [Discovery](../semantic-discovery.md) |
| Reasoning Lifecycle · KEEP | Installation-owned OWL Micro session, readiness and serialized unequal comparisons amortize preparation and bound access to shared inference state. Per-request sessions or a separate reasoner service would reopen deadline and isolation qualification. [ADR 0026](../adr/0026-installed-discovery-reasoning-session.md) |
| REST API · SIMPLIFY locally | RegistrationHttp.startDiscovery and handle centralize TLS, admission and dispatch. DiscoveryHttp.routes assembles a RuntimeRegistry and closes it on discovery construction failure. Factories and the RuntimeHttp subclass make ownership harder to trace but allow one live registry and store. Retain the wiring. The duplicated response-size guard is a smaller change below. [Discovery wire contract](../discovery-v1.yaml) |
| MCP Server · KEEP | McpApplication.main passes the shared verifier and search entry to McpListener with distinct audience and port. semantic_concepts, semantic_search and semantic_describe exhaust the accepted inbound scope. Protocol negotiation and result parity justify a transport-specific module. Keep execution and provider invocation outside this surface. [MCP closure](mcp-discovery-server-final-acceptance-closure.md) |
| Ecosystem Integration · DEFER expansion | ImportWorkspace takes compiled adapters, private ImportStorage and existing security. OpenApiAdapter.normalize and revision-bound proposals serve a concrete import path. Matching narrows candidate meanings. Neither parsing nor a steward answer grants publication. Outbound MCP/A2A, synchronization, external lifecycle and management API have gated designs. Adding them now multiplies unsupported publication paths. [Integration design](../design/ecosystem-integration.md) |

## Prioritized decisions

Each row identifies the supported change, the complexity it would remove, the exposed guarantee and when the benefit warrants the risk. No production removal clears that threshold in this assessment.

| Priority and class | Evidence and concrete change | Expected benefit, risk and timing |
|---|---|---|
| 1 · REMOVE stale onboarding claims | The [README](../../README.md) calls Registry and Discovery future work in the introduction, architecture narrative and use-case introduction. The same document diagrams the installed APIs. Remove the obsolete tense and direct readers to one supported path from [setup](../domain-setup.md) through [SDK submission](../provider-sdk.md), review and discovery. Keep prospective use cases identified individually. | High onboarding value, low editorial risk. Do before public release. Check every capability statement against its accepted profile so private imports do not appear publicly discoverable. |
| 2 · DEFER positive reuse and additional adapters | ApprovedMappingReuse.lookup authorizes and resolves a technical selector but can return only unsupported or no governed binding. MappingWorkflow.evaluate supplies literal zeros for exact associations, reuse candidates, invalidated and conflicting approvals. The [feasibility record](mapping-reuse-feasibility.md) explains why. Keep the negative diagnostics. Defer more ranking, reuse backends and additional adapters pending the grounding and governance decisions. | Avoids implementing four unprovable success paths or repeating benchmarks against unavailable authority. Low implementation risk to hold scope, material schedule impact if reuse is mandatory. Resolve scope before release and retain the 24.6 gate unless the maintainer changes it. |
| 3 · CONSOLIDATE evidence references | Packaged verify.py consumes Surefire classpaths and built artifacts. verify-upgrade.py exercises reopen and restore; verify-mcp.py exercises actual transport. The same products appear in multiple suites, but their observations differ. Use one identity-checked reactor result within a qualification attempt and reference it in each applicable disposition. | Saves repeated builds when inputs match. Low risk with artifact, dependency, fixture, configuration, semantic edition and environment identity checks. Apply existing policy now. Fresh milestone runs and required CI gates still apply. No redundant suite or measured duplicate build frequency was established. [Testing strategy](../engineering/testing-strategy.md) |
| 4 · SIMPLIFY response-size enforcement when next touched | DiscoveryHttp.search and explore each create a Gson serializer, encode the response as UTF-8 and perform the same explanationBytes check. Use one class-local check with identical serialization, byte threshold and DISCOVERY_LIMIT behavior. | Removes two places to update the same transport limit. Small benefit, low risk with byte-boundary and REST/MCP parity checks. Optional after release; insufficient reason to reopen accepted transport code alone. |
| 5 · SIMPLIFY dependency ownership when next touched | DiscoveryHttp.parse uses Gson JsonReader directly across the Discovery → Runtime → Registry → Registration chain. Declare that direct library use at its consumer when reviewing the POM, retaining the already resolved version. | Makes necessary classpath inputs visible and avoids coupling parsing to an incidental transitive dependency. Small benefit, low to moderate risk from Maven mediation. Compare resolved runtime trees and packaged JARs. No release blocker. |

## Qualification, documentation and developer experience

Use Incremental for report and editorial checks, Standard for supported behavior changes and normal semantic evolution, and Full for milestone, architecture, security, persistence or historical compatibility impact. Module tests check individual contracts and failure paths. Packaged independent consumers catch missing distributions, startup ordering and wire discrepancies. Historical reopen tests protect persisted bytes through edition changes. The independent matching fixtures caught question-grounding failures after a green reactor. These are concrete reasons to retain all four levels of observation. No candidate dead class, redundant factory, duplicated test assertion or historical harness was shown safe to delete. Relevant code paths include [packaged scenarios](../../tests/packaging/verify.py), [recovery](../../tests/packaging/verify-upgrade.py) and [MCP qualification](../../tests/packaging/verify-mcp.py).

A new contributor can find the JDK, root Maven build and focused engine command through [CONTRIBUTING](../../CONTRIBUTING.md). Finding the path from an accepted provider receipt to a published, discoverable binding requires several component guides. The first recommendation addresses that navigation cost. [AGENTS.md](../../AGENTS.md) routes to five procedural skills, [Engineering Standards](../engineering/README.md) owns verification policy, ADRs own decisions, and the roadmap owns sequence. Repeated references to verification in skills and contributor guidance serve distinct audiences. Keep those links and the historical FAIL/closure pairs. Rewriting old reports to match current code would destroy evidence while doing little for onboarding.

## Verification and repository preservation

Incremental documentation assessment. The entry SHA-256 inventory covered 4,684 files including ignored files and private repository metadata. The raw index digest was `30c811bdbb7dced5b9d8149484c96065647fc1145b742b3feea5f0519dd87019`. The checkout had a local metadata directory, no shared index or commondir file in the inventory, and no active directory, common-directory, worktree or index override among the four exact names checked. Filesystem reads sufficed. Zero Git processes ran. The closing comparison found one added path (this report), zero removals and byte-identical contents for all 4,684 entry files, including the raw index and historical reports.

**PASS** for inspection of current module declarations, component responsibilities, representative source paths, acceptance dispositions and report references. **NOT_APPLICABLE** for reactor, packaging, historical recovery, cold restore, benchmark and MCP execution in this assessment-only change. No historical run is claimed as current qualification. Static inspection does not measure a speedup, establish a clean logical working tree or qualify a future removal.
