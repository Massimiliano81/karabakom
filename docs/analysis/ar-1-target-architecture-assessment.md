# AR.1 target architecture assessment

## 1. Executive summary and status

**Recommendation: a consolidated modular monolith, subject to the decisions below.** Keep one JVM, one TDB2 dataset owner, one logical semantic catalog and the existing ontology reactor. Consolidate Registration, Runtime and Discovery into Registry; turn the MCP server into the composition root and general Server; move the reusable English-3 decision path into Engine. Preserve the independently distributed Provider SDK. Nine Java modules are a useful outcome of these boundaries, not a goal in themselves. No implementation is authorized by this report.

This document distinguishes **FACT** (observed current checkout), **REQUIREMENT** (AR.1 authorization and active specifications), **RECOMMENDATION**, and **DECISION** (requires maintainer approval). Historical evidence is not current qualification.

## 2. Verified baseline and assessment method

| Item | Observed value |
| --- | --- |
| Branch / HEAD | `main` / `e32332490c10786e3c007845960af010067aa58e` |
| Historical pre-cleanup reference | `fae169f72320822e1bab6752263cf53340581aa4` exists; its deleted files were inspected with `git show` |
| Entry working tree / staged inventory | clean / empty |
| Entry raw index SHA-256 | `2E138F23CD161D8FAAC20C9681E557170863634C13472734EBEF7E33BFD983E4` |
| Reactor | 26 POMs: root, ontology aggregator, 12 ontology artifacts, 12 Java libraries |
| Java inventory | 166 production and 75 JUnit test source files under `libraries/` |
| Scope of checks | Read-only POM/source/history/configuration/harness inspection and offline Maven dependency goal; no Java regression or Full Qualification |

The historical 942 passing tests and 59 runtime coordinates belong to AR.0.1. The source count and reactor count reconcile; the current Java test-file count is 75. A test count or dependency-coordinate count is not inferred from source files. The cleanup report's first section describes an earlier, incomplete AR.0 state; its later batch record and the current checkout are the relevant completion evidence. The Batch A exception remains historical and scoped.

All 26 current POMs and all 166 current production Java files were traversed for package, declaration, import, and source responsibility; the source-by-source accounting appears in section 7. Relevant tests, resources, ServiceLoader wiring, configuration and packaging drivers were inspected by path and caller. The file-level inventory records an architectural proposal, not a claim that every migration has already been qualified.

## 3. Current architecture and dependency graph

Current Java module compile dependencies, from the checked-out POMs (arrows mean *depends on*):

```mermaid
flowchart LR
  duration
  engine
  setup --> engine
  persistence --> setup
  security --> setup
  registration --> duration & persistence & security
  registry --> registration
  runtime --> registry
  discovery --> runtime
  integration --> registry & persistence & security
  mcp_server --> discovery
  provider_sdk --> duration
```

`mcp-server` also has a **runtime** dependency on Integration to supply `EnglishCatalogAssessment` through ServiceLoader. The registry selects that provider by the literal implementation name. This is a hidden runtime inversion: the Registry requires the algorithm, yet the algorithm is packaged in an adapter module that depends on the Registry. Integration also directly uses `ImportStorage` for vocabulary reads, mixing matcher and private acquisition persistence. Source imports of Jena, Gson, YAML and HTTP types must be checked against effective transitive classpaths before a module move; Maven's implicit transitivity currently masks some direct source dependencies.

| Current module | Direct non-test dependencies declared in its POM | Relevant test dependencies |
| --- | --- | --- |
| duration | none | none |
| engine | Jena ARQ, Jena SHACL, SLF4J API | JUnit, banking alignments |
| setup | engine, SnakeYAML, Gson | JUnit |
| persistence | setup, Jena TDB2 | JUnit |
| security | setup, SLF4J API, Nimbus JOSE JWT | JUnit |
| integration | registry, persistence, security, OpenAPI parser, SnakeYAML, Gson | JUnit; BIAN, banking alignments, SAREF, SSN, FIBO, IOF, Insurance ontology artifacts |
| registration | duration, persistence, security | JUnit |
| registry | registration | JUnit |
| runtime | registry | JUnit |
| discovery | runtime | JUnit |
| mcp-server | discovery, MCP core, MCP JSON Jackson3, Jetty EE11 servlet; integration and SLF4J Simple at runtime | JUnit |
| provider-sdk | duration, Gson | JUnit |

The ontology reactor is retained: FIBO imports OMG, IOF imports BFO, and banking alignments import native ontology, FIBO and BIAN; other ontology POMs have no direct artifact dependencies. The root and ontology aggregator have no application compile edge. Installed edition artifacts are loaded by setup/resource selection, not by making the Engine business-domain-specific. No Maven cycle exists today; the ServiceLoader relationship creates a *logical* cycle.

External runtime families currently include Jena/ARQ/SHACL/TDB2, SLF4J, SnakeYAML, Gson, Nimbus JOSE JWT, OpenAPI parser, MCP SDK, Jackson3 and Jetty. These each bring transitives; the current effective external coordinate list is given below; any migration requires a fresh resolved-tree and license comparison. Source references to `com.google.gson` in Discovery and `org.apache.jena` in Registry, for example, reach the compile classpath transitively rather than through direct POM declarations. The current POM table is authoritative for explicit edges; dependency management/BOM declarations in the parent do not themselves create runtime edges.

**Resolved current external runtime inventory.** Offline reactor-aware `mvn -o -q -pl libraries/<module> -am dependency:tree` was run for all 12 Java modules. Its union is **59 external compile/runtime group:artifact coordinates**, reconciling the historical AR.0.1 count at this checkout. Isolated `-pl` trees gave a misleading 60 because locally installed module artifacts differed from reactor-resolved inputs; those isolated results were rejected. The trees were written outside the repository. The table identifies all resolved coordinates, versions and direct POM declarations; ?transitive? means no library POM declares the coordinate directly. Test-scoped coordinates remain shown in the POM table and per-module raw trees.

| External runtime coordinate | Reactor-resolved version | Direct declaration / resolution |
| --- | --- | --- |
| `com.apicatalog:titanium-jcs` | `1.1.1` | transitive |
| `com.apicatalog:titanium-json-ld` | `1.7.0` | transitive |
| `com.apicatalog:titanium-rdf-api` | `1.0.0` | transitive |
| `com.apicatalog:titanium-rdf-n-quads` | `1.0.2` | transitive |
| `com.ethlo.time:itu` | `1.14.0` | transitive |
| `com.fasterxml.jackson.core:jackson-annotations` | `2.22` | transitive |
| `com.github.andrewoma.dexx:collection` | `0.7` | transitive |
| `com.github.ben-manes.caffeine:caffeine` | `3.3.1` | transitive |
| `com.google.code.gson:gson` | `2.15.0` | integration, provider-sdk, setup |
| `com.google.errorprone:error_prone_annotations` | `2.50.0` | transitive |
| `com.google.protobuf:protobuf-java` | `4.36.2` | transitive |
| `com.networknt:json-schema-validator` | `3.0.8` | transitive |
| `com.nimbusds:nimbus-jose-jwt` | `10.9.1` | security |
| `commons-codec:commons-codec` | `1.23.0` | transitive |
| `commons-io:commons-io` | `2.22.0` | transitive |
| `io.modelcontextprotocol.sdk:mcp-core` | `2.2.0` | mcp-server |
| `io.modelcontextprotocol.sdk:mcp-json-jackson3` | `2.2.0` | mcp-server |
| `io.openapiprocessor:io-interfaces` | `2026.3` | transitive |
| `io.openapiprocessor:json-schema-validator` | `2026.3` | transitive |
| `io.openapiprocessor:openapi-parser` | `2026.3` | integration |
| `io.projectreactor:reactor-core` | `3.9.0` | transitive |
| `jakarta.servlet:jakarta.servlet-api` | `6.1.0` | transitive |
| `org.apache.commons:commons-collections4` | `4.6.0` | transitive |
| `org.apache.commons:commons-compress` | `1.28.0` | transitive |
| `org.apache.commons:commons-csv` | `1.14.1` | transitive |
| `org.apache.commons:commons-lang3` | `3.22.0` | transitive |
| `org.apache.jena:jena-arq` | `6.3.0` | engine |
| `org.apache.jena:jena-base` | `6.3.0` | transitive |
| `org.apache.jena:jena-core` | `6.3.0` | transitive |
| `org.apache.jena:jena-dboe-base` | `6.3.0` | transitive |
| `org.apache.jena:jena-dboe-index` | `6.3.0` | transitive |
| `org.apache.jena:jena-dboe-storage` | `6.3.0` | transitive |
| `org.apache.jena:jena-dboe-trans-data` | `6.3.0` | transitive |
| `org.apache.jena:jena-dboe-transaction` | `6.3.0` | transitive |
| `org.apache.jena:jena-iri3986` | `6.3.0` | transitive |
| `org.apache.jena:jena-langtag` | `6.3.0` | transitive |
| `org.apache.jena:jena-shacl` | `6.3.0` | engine |
| `org.apache.jena:jena-tdb2` | `6.3.0` | persistence |
| `org.apache.thrift:libthrift` | `0.25.0` | transitive |
| `org.checkerframework:checker-qual` | `4.4.0` | transitive |
| `org.eclipse.jetty:jetty-http` | `12.1.15` | transitive |
| `org.eclipse.jetty:jetty-io` | `12.1.15` | transitive |
| `org.eclipse.jetty:jetty-security` | `12.1.15` | transitive |
| `org.eclipse.jetty:jetty-server` | `12.1.15` | transitive |
| `org.eclipse.jetty:jetty-session` | `12.1.15` | transitive |
| `org.eclipse.jetty:jetty-util` | `12.1.15` | transitive |
| `org.eclipse.jetty.ee11:jetty-ee11-servlet` | `12.1.15` | mcp-server |
| `org.glassfish:jakarta.json` | `2.0.1` | transitive |
| `org.jspecify:jspecify` | `1.0.1` | transitive |
| `org.reactivestreams:reactive-streams` | `1.0.4` | transitive |
| `org.roaringbitmap:RoaringBitmap` | `1.6.29` | transitive |
| `org.slf4j:jcl-over-slf4j` | `2.0.20` | transitive |
| `org.slf4j:slf4j-api` | `2.0.20` | engine, security |
| `org.slf4j:slf4j-simple` | `2.0.20` | mcp-server |
| `org.snakeyaml:snakeyaml-engine` | `3.0.1` | transitive |
| `org.yaml:snakeyaml` | `2.7` | integration, setup |
| `tools.jackson.core:jackson-core` | `3.2.4` | transitive |
| `tools.jackson.core:jackson-databind` | `3.2.4` | transitive |
| `tools.jackson.dataformat:jackson-dataformat-yaml` | `3.2.4` | transitive |

## 4. Architectural debt and alternatives

| Concern | Current evidence | Target correction |
| --- | --- | --- |
| Matcher ownership | `DeterministicMatching`, `InstalledConceptIndex`, `EnglishCatalogAssessment`, `MatchingEvidence` in Integration; matcher reads `ImportStorage` | Engine owns reusable matching policy and neutral input/evidence; Registry supplies authorized pinned vocabulary |
| Registry lifecycle split | Registration, Registry, Runtime, Discovery modules and HTTP endpoints have sequential Maven edges | One Registry module with constrained functional packages; Server owns listeners |
| Storage concentration | `Tdb2KnowledgeStore` is 2,545 lines, implements six interfaces and coordinates lock/transactions | Cohesive internal collaborators under one dataset/transaction owner; retain atomic cross-area methods |
| Adapter/application leakage | Integration depends on Registry and security, while protocol acquisition produces private drafts | Integration returns bounded technical facts and immutable acquisition evidence; Registry owns qualification and governance |
| Bootstrap split | `McpApplication`, `RegistrationHttp`, `RuntimeHttp`, `DiscoveryHttp`, `McpListener` assemble infrastructure | Explicit Server composition root, reusable security at protected operations |
| Incomplete lifecycle | README and cleanup record say automatic provider-to-publication is not implemented | Incremental design and later separately authorized implementation, with exact-revision gates |

| Criterion | A: retain 12 modules | B: nine module monolith | C: fewer than nine |
| --- | --- | --- | --- |
| Simplicity/cohesion | Lowest file moves, continuing split application ownership | Consolidates lifecycle while keeping engine, storage, security, integration and SDK boundaries | Fewer POMs but broad mixed modules and weaker dependency checks |
| Coupling/testability | Existing linear edges and hidden runtime edge remain to correct | Explicit ports and package rules permit unit and packaged checks | Internal-only rules would carry too much of the boundary burden |
| Security/semantic/transaction integrity | Can preserve current controls, but cross-module orchestration remains | Preserves current owners and allows one governed lifecycle | Greater risk of accidental adapter or transport bypass |
| Footprint/migration/regression risk | Least migration; no clear target architecture improvement | Moderate, staged migration; no new runtime dependency required | High migration risk for small footprint gain |
| Maintainability/extensibility | Fragmented lifecycle | Best balance for current single-server requirement | Generic mega-module likely to hinder later review |

**Recommendation B**, contingent on the dependency and behavior gates in sections 11 and 17. A is the fallback if a consolidation cannot retain an independently testable boundary. C lacks a concrete first-release benefit.

## 5. Target responsibilities and modules

| Target Java module | Responsibility and reason for Maven boundary |
| --- | --- |
| `karabakom-duration` | Tiny stable duration primitive reused by SDK and server-side code; retain while SDK independence needs it; reconsider only with measured packaging cost |
| `karabakom-engine` | Ontology loading, graph/query/reasoning/SHACL and one English-3 matcher over pinned authorized vocabulary; independently reusable semantic library |
| `karabakom-setup` | Installation inventory, edition composition and bounded policy parsing; installation-specific configuration is not a generic utility library |
| `karabakom-persistence` | Single TDB2 owner and transactional adapters; physical-storage boundary |
| `karabakom-security` | JWT verification, principal/grants and reusable authorization policy; independent trust boundary |
| `karabakom-integration` | Secure acquisition, protocol parsing, normalized technical contract and immutable source provenance; external input boundary |
| `karabakom-registry` | Unified catalog, identity/revision, provider, contract, registration, qualification, governance, publication, discovery and runtime availability; application core |
| `karabakom-server` | Sole composition root, configuration/lifecycle, REST and MCP transport, TLS and workload controls; replace MCP-server artifact only under a compatibility decision |
| `karabakom-provider-sdk` | Independent outbound client and native registration builder; never depends on server libraries |

Keep the ontology aggregator and its 12 artifacts unchanged absent a demonstrated semantic defect. Functional package suggestions are `registry.catalog`, `identity`, `provider`, `contract`, `registration`, `qualification`, `governance`, `publication`, `discovery`, `runtime`, `triage`; use existing names where they already convey the same role. Engine may use `engine.matching`; Integration may use `integration.acquisition`, `openapi`, `mcp`, `a2a`, `contract`. Package names are recommendations, not new domain entities.

## 6. Proposed dependency allowlist and ownership

```mermaid
flowchart LR
  setup --> engine
  persistence --> setup
  security --> setup
  integration --> engine & security
  registry --> engine & setup & security & persistence & integration & duration
  server --> registry & persistence & security & integration & setup
  provider_sdk --> duration
```

This graph is acyclic. A narrower final implementation may remove some listed edges; no unlisted application-module edge is allowed without a new review. Server is the only module that constructs concrete adapters; the Registry must not import Jetty, JDK HTTP server, MCP SDK or servlet types. Engine must not import Persistence, Integration, Registry, TDB2, transport or provider lifecycle types. Integration must not import Registry or publication/governance packages. SDK may depend only on Duration and its own serialization dependency. Persistence may depend on Setup/Engine value and graph types but not Registry services.

**AR.1.1 correction:** Persistence owns its existing storage capability interfaces and value types. Registry consumes them; Persistence never implements a Registry-owned interface. Engine owns only neutral matcher input, vocabulary and result values. Registry authorizes and pins a Persistence vocabulary projection before adapting it to Engine input. Integration owns protocol normalization and technical acquisition, while the Persistence- and Security-dependent `AuthorizedAcquisition` service moves to Registry. Server constructs concrete storage once and injects the required capabilities. See section 16 for the definitive allowlist, interface-by-interface disposition and transaction rules; that section supersedes this preliminary graph where necessary.

Use existing Maven Enforcer dependency convergence and a lightweight source/package import rule (for example a test that scans class dependencies, or an existing build plugin if present) to reject the forbidden edges. Avoid a new architectural framework. Add direct POM dependencies for actually imported external APIs during migration and compare the resolved runtime trees and licenses before accepting a phase. The allowlist is a design constraint; it is not yet a running gate.

At test scope, retain JUnit per affected module and the present Engine/Integration ontology fixture artifacts. Tests may use fixture helpers in their own module; cross-module test dependencies need a specific contract case. In particular, Engine tests must not import Integration or Persistence to construct matcher fixtures, and SDK tests must exercise the wire protocol without a server-side compile dependency. At package scope, `registry.discovery` may read eligible published views but not mutate governance state; `registry.publication` is the only application path that advances active membership; `registry.registration` may create private revisions but cannot directly publish; protocol adapter packages cannot call `registry.governance`; Server HTTP/MCP packages call the same Registry use cases. Check these imports and privileged entry points in an architectural test before deleting old modules.

## 7. Complete production source and significant type inventory

The table below is generated from every `libraries/*/src/main/java/**/*.java` file in this checkout. `Type(s)` includes declared nested records/interfaces/enums when visible in source. `Dependencies` lists significant imported project packages and external API families; same-package usage is implicit. Each row proposes a file-level disposition: **KEEP** means retain role and location, **MOVE** is packaging only, **REFACTOR** changes dependencies/responsibility and needs behavior checks. No current production file is proposed for unconditional removal or merger; obsolescence must be proved per consumer during an authorized implementation phase. `Target` is the proposed module/package, abbreviated by omitting the common `karabakom-` and `org.karabakom.` prefixes. `Prerequisite/risk` and coverage are summarized by family after the table.

| Current module/source, Java package, declared types | Role and significant dependencies | Target / disposition | Prerequisite, coverage and risk |
| --- | --- | --- | --- |
| `discovery/Compatibility.java` (`org.karabakom.discovery`) (`Compatibility`) | Outcomes for independently evaluated semantic, contract, binding and governance requirements; JDK / same package | `registry` / `org.karabakom.registry.discovery`; **MOVE** | Caller/API migration; discovery regression; coverage: ContractCompatibilityTest, MappingCompatibilityTest |
| `discovery/ContractCompatibility.java` (`org.karabakom.discovery`) (`ContractCompatibility, Field, Member, MemberWitness, MappingPin, Finding, DataPin, DurationEvidence, Condition, Selector, Citation, MappingWitness, Assessment`) | Conservative evaluation of asserted contract parameters within an authorized active description; org.apache | `registry` / `org.karabakom.registry.discovery`; **MOVE** | Caller/API migration; discovery regression; coverage: ContractCompatibilityTest |
| `discovery/DiscoveryHttp.java` (`org.karabakom.discovery`) (`DiscoveryHttp`) | TLS-only search adapter sharing the listener, verifier and exact live registry used for provider hea; persistence, registration, registry, runtime, security, setup, com.google | `server` / `org.karabakom.server.http`; **REFACTOR** | REST visibility parity; coverage: suite in discovery |
| `discovery/DiscoveryService.java` (`org.karabakom.discovery`) (`DiscoveryService, Request, Candidate, ClassEvidence, Response, Kind, ResourceDetail, Visible`) | Operational discovery of exact enterprise capability identities; engine, persistence, runtime, security, setup, org.apache | `registry` / `org.karabakom.registry.discovery`; **REFACTOR** | Authorized ranking/visibility; coverage: DiscoveryReleaseTest, DiscoveryRequestTest |
| `discovery/MappingCompatibility.java` (`org.karabakom.discovery`) (`MappingCompatibility, Observation`) | Evaluates one explicitly directed correspondence between two identified semantic positions; registry, org.apache | `registry` / `org.karabakom.registry.discovery`; **MOVE** | Caller/API migration; discovery regression; coverage: MappingCompatibilityTest |
| `discovery/ObservationCompatibility.java` (`org.karabakom.discovery`) (`ObservationCompatibility, Scope`) | Evaluates collection-valued parameters against exact observation and member citations; org.apache | `registry` / `org.karabakom.registry.discovery`; **MOVE** | Caller/API migration; discovery regression; coverage: suite in discovery |
| `discovery/TechnicalBinding.java` (`org.karabakom.discovery`) (`TechnicalBinding, Field, Container`) | Authorized asserted technical metadata for one exact binding; org.apache | `registry` / `org.karabakom.registry.discovery`; **MOVE** | Caller/API migration; discovery regression; coverage: suite in discovery |
| `discovery/UsageEligibility.java` (`org.karabakom.discovery`) (`UsageEligibility, Requirement, Decision, UsageCondition, AuthorityEvidence, Responsibility, Access`) | Evaluates purpose and locally attested consumer qualifiers in usage declarations on the candidate an; persistence, org.apache | `registry` / `org.karabakom.registry.discovery`; **MOVE** | Caller/API migration; discovery regression; coverage: UsageEligibilityTest |
| `duration/AggregationDuration.java` (`org.karabakom.data`) (`AggregationDuration`) | Validates fixed elapsed windows for the Data schema revision property; JDK / same package | `duration` / `org.karabakom.data`; **KEEP** | Current role; module regression; coverage: no direct Java suite |
| `engine/OntologyCatalog.java` (`org.karabakom.engine.catalog`) (`OntologyCatalog`) | Immutable snapshot of an eagerly loaded XML catalog closure; JDK / same package | `engine` / `org.karabakom.engine.catalog`; **KEEP** | Current role; module regression; coverage: OntologyCatalogIntegrationTest, OntologyCatalogTest |
| `engine/OntologyCatalogEntry.java` (`org.karabakom.engine.catalog`) (`OntologyCatalogEntry`) | An immutable exact IRI-to-classpath association read from a catalog; org.apache | `engine` / `org.karabakom.engine.catalog`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyCatalogLoader.java` (`org.karabakom.engine.catalog`) (`OntologyCatalogLoader, LoadState`) | Loads a strict, local subset of OASIS XML Catalogs into immutable snapshots; org.slf4j, org.w3c, org.xml | `engine` / `org.karabakom.engine.catalog`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ConceptExplorerException.java` (`org.karabakom.engine.exception`) (`ConceptExplorerException, Reason`) | Explicit failure of a multi-query exploration budget; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyCatalogException.java` (`org.karabakom.engine.exception`) (`OntologyCatalogException`) | Reports a catalog syntax, policy, cycle or I/O failure; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyCatalogNotFoundException.java` (`org.karabakom.engine.exception`) (`OntologyCatalogNotFoundException`) | Reports a missing root or referenced classpath catalog; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyClassificationException.java` (`org.karabakom.engine.exception`) (`OntologyClassificationException`) | Reports missing, ambiguous or conflicting document-family configuration; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyLoadException.java` (`org.karabakom.engine.exception`) (`OntologyLoadException`) | Fail-fast import-closure failure retaining the original cause and discovery path; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyResourceException.java` (`org.karabakom.engine.exception`) (`OntologyResourceException`) | Reports an I/O, resource policy, or parsing failure while loading an ontology document; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyResourceNotFoundException.java` (`org.karabakom.engine.exception`) (`OntologyResourceNotFoundException`) | Indicates that a validated classpath resource name could not be located; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SparqlQueryException.java` (`org.karabakom.engine.exception`) (`SparqlQueryException, Reason`) | Explicit failed-query outcome; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/UnknownOntologyIriException.java` (`org.karabakom.engine.exception`) (`UnknownOntologyIriException`) | Reports an absolute ontology identifier absent from the local catalog closure; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/UnsupportedRdfFormatException.java` (`org.karabakom.engine.exception`) (`UnsupportedRdfFormatException`) | Indicates an unknown extension or an RDF syntax outside the loader's supported formats; JDK / same package | `engine` / `org.karabakom.engine.exception`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ExplanationRenderer.java` (`org.karabakom.engine.explanation`) (`ExplanationRenderer, Rendered`) | Deterministic English plain-text projection of the detached record; org.apache | `engine` / `org.karabakom.engine.explanation`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SemanticExplanation.java` (`org.karabakom.engine.explanation`) (`SemanticExplanation, Observation, Summary, Ground, Inventory, Match, Validation, Relationship, Evidence, Claim, Identity, Finding, Association`) | Detached, typed account of one operation or an explicitly associated pair; org.apache | `engine` / `org.karabakom.engine.explanation`; **KEEP** | Current role; module regression; coverage: SemanticExplanationEngineTest |
| `engine/SemanticExplanationEngine.java` (`org.karabakom.engine.explanation`) (`SemanticExplanationEngine, Options, Statements`) | Projects already detached observations into explanation records; org.apache | `engine` / `org.karabakom.engine.explanation`; **KEEP** | Current role; module regression; coverage: SemanticExplanationEngineTest |
| `engine/AnnotationVocabulary.java` (`org.karabakom.engine.explorer`) (`AnnotationVocabulary, Role`) | Immutable configurable annotation roles and presentation precedence; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ConceptDescriptor.java` (`org.karabakom.engine.explorer`) (`ConceptDescriptor`) | Detached immutable description of a named RDF resource, including untyped or reference-only resource; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ConceptExplorer.java` (`org.karabakom.engine.explorer`) (`ConceptExplorer, Traversal, Operation`) | High-level, ontology-agnostic exploration of an existing immutable snapshot; org.apache, org.slf4j | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: ConceptExplorerIntegrationTest, ConceptExplorerTest |
| `engine/ConceptProvenance.java` (`org.karabakom.engine.explorer`) (`ConceptProvenance, Role`) | Immutable family-level evidence about a resource; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ConceptRelationship.java` (`org.karabakom.engine.explorer`) (`ConceptRelationship, Direction`) | Detached asserted RDF statement with direction relative to the requested resource; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ConceptSearchOptions.java` (`org.karabakom.engine.explorer`) (`ConceptSearchOptions, Field`) | Immutable lexical selection, independent of semantic similarity; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ConceptType.java` (`org.karabakom.engine.explorer`) (`ConceptType`) | Nonexclusive classifications based on asserted RDF; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ExplorerOptions.java` (`org.karabakom.engine.explorer`) (`ExplorerOptions`) | Immutable policy shared by every query in one exploration operation; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ExplorerPage.java` (`org.karabakom.engine.explorer`) (`ExplorerPage`) | Detached immutable page in deterministic order; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ExplorerTerms.java` (`org.karabakom.engine.explorer`) (`ExplorerTerms`) | Package-local vocabulary and native RDF-term serialization shared by query templates; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/HierarchyOptions.java` (`org.karabakom.engine.explorer`) (`HierarchyOptions`) | Bounds breadth-first traversal of asserted named rdfs:subClassOf edges; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/HierarchyResult.java` (`org.karabakom.engine.explorer`) (`HierarchyResult, Entry`) | Detached hierarchy page; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyDescriptor.java` (`org.karabakom.engine.explorer`) (`OntologyDescriptor`) | Detached ontology header and existing loader metadata; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyLookup.java` (`org.karabakom.engine.explorer`) (`OntologyLookup, Mode, Request, Annotation, Concept, Result`) | Bounded lexical lookup and one-edge inspection of the configured ontology closure; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/PageRequest.java` (`org.karabakom.engine.explorer`) (`PageRequest`) | Immutable offset pagination over a stable ontology snapshot; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/PropertyDescriptor.java` (`org.karabakom.engine.explorer`) (`PropertyDescriptor`) | Immutable asserted property structure; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/PropertyMatch.java` (`org.karabakom.engine.explorer`) (`PropertyMatch, Origin`) | Immutable property discovery evidence, deduplicated by property, domain and origin; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ReasoningAwareExplorer.java` (`org.karabakom.engine.explorer`) (`ReasoningAwareExplorer, GroundObservation`) | Explicit bridge between asserted ConceptExplorer operations and a caller's prepared reasoning sessio; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: ReasoningAwareExplorerTest |
| `engine/SemanticEvidence.java` (`org.karabakom.engine.explorer`) (`SemanticEvidence, Kind`) | Detached positive evidence for one oriented claim; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SemanticExplorationOptions.java` (`org.karabakom.engine.explorer`) (`SemanticExplorationOptions`) | Immutable aggregate policy for one admitted exploration; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SemanticExplorationResult.java` (`org.karabakom.engine.explorer`) (`SemanticExplorationResult, Phase, Status`) | Immutable combined observation; JDK / same package | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SemanticMatcher.java` (`org.karabakom.engine.explorer`) (`SemanticMatcher, Work`) | Compares named schema terms within one published graph; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: SemanticMatcherTest |
| `engine/SemanticMatchRequest.java` (`org.karabakom.engine.explorer`) (`SemanticMatchRequest, Kind, Objective, Strategy, Options`) | Immutable pair of named RDF terms in offered-to-required order; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SemanticMatchResult.java` (`org.karabakom.engine.explorer`) (`SemanticMatchResult, Relation, Assessment, Availability, Completion, Witness`) | Detached observations for one scoped comparison; org.apache | `engine` / `org.karabakom.engine.explorer`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/GraphDescriptor.java` (`org.karabakom.engine.graph`) (`GraphDescriptor`) | Immutable identity and purpose of a named graph associated with a configured source; JDK / same package | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/GraphRole.java` (`org.karabakom.engine.graph`) (`GraphRole`) | Configured purpose of a named graph; JDK / same package | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/KnowledgeGraph.java` (`org.karabakom.engine.graph`) (`KnowledgeGraph`) | Owns an immutable-after-build transactional in-memory ontology dataset; org.apache | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: KnowledgeGraphIntegrationTest, KnowledgeGraphTest |
| `engine/KnowledgeGraphBuilder.java` (`org.karabakom.engine.graph`) (`KnowledgeGraphBuilder`) | Builds an ontology and supplementary RDF snapshot in a single write transaction; org.apache, org.slf4j | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/KnowledgeGraphStatistics.java` (`org.karabakom.engine.graph`) (`KnowledgeGraphStatistics, FamilyStatistics`) | Immutable completion statistics identifying one independently built snapshot; JDK / same package | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyDocumentIndex.java` (`org.karabakom.engine.graph`) (`OntologyDocumentIndex, Entry`) | Immutable lookup of requested document identifiers and their family provenance; JDK / same package | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyGraphView.java` (`org.karabakom.engine.graph`) (`OntologyGraphView`) | Read-only, transaction-scoped operations over a family graph or the logical union; org.apache | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologySourceClassifier.java` (`org.karabakom.engine.graph`) (`OntologySourceClassifier, Rule`) | Immutable declarative classifier using physical classpath and catalog provenance; org.apache | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SparqlExecution.java` (`org.karabakom.engine.graph`) (`SparqlExecution, Prepared, Policy, Deadline`) | Package-private ARQ integration inside the snapshot's protection boundary; org.apache, org.slf4j | `engine` / `org.karabakom.engine.graph`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ClasspathLocation.java` (`org.karabakom.engine.internal`) (`ClasspathLocation`) | Locates a uniquely named resource on a trusted local classpath; JDK / same package | `engine` / `org.karabakom.engine.internal`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/LoadedOntology.java` (`org.karabakom.engine.ontology`) (`LoadedOntology`) | Immutable description of one parsed document in an import closure; JDK / same package | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyLoader.java` (`org.karabakom.engine.ontology`) (`OntologyLoader`) | Loads a complete local owl:imports closure using the existing resolver and parser; org.apache, org.slf4j | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: OntologyLoaderIntegrationTest, OntologyLoaderTest |
| `engine/OntologyLoadResult.java` (`org.karabakom.engine.ontology`) (`OntologyLoadResult`) | Owns a successfully loaded import closure and its immutable descriptive snapshot; org.apache | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyLoadSummary.java` (`org.karabakom.engine.ontology`) (`OntologyLoadSummary`) | Immutable completion metadata for progressive ontology loading; JDK / same package | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/OntologyResolver.java` (`org.karabakom.engine.ontology`) (`OntologyResolver`) | Resolves logical ontology identifiers through an immutable local catalog; org.slf4j | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: OntologyResolverIntegrationTest, OntologyResolverTest |
| `engine/OntologyResourceLoader.java` (`org.karabakom.engine.ontology`) (`OntologyResourceLoader`) | Loads one classpath RDF document into an independent in-memory Jena model; org.apache, org.slf4j, org.xml | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: OntologyResourceLoaderIntegrationTest, OntologyResourceLoaderTest |
| `engine/ResolvedOntologyResource.java` (`org.karabakom.engine.ontology`) (`ResolvedOntologyResource`) | Immutable loading metadata separating a requested identifier from its location; org.apache | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SemanticReferenceVerifier.java` (`org.karabakom.engine.ontology`) (`SemanticReferenceVerifier`) | Checks an edition-pinned external term citation against the declaring document; org.apache | `engine` / `org.karabakom.engine.ontology`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/AskQueryResult.java` (`org.karabakom.engine.query`) (`AskQueryResult`) | Immutable detached ASK answer and successful execution metadata; JDK / same package | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/QueryExecutionStatistics.java` (`org.karabakom.engine.query`) (`QueryExecutionStatistics`) | Immutable successful-execution metadata, safe to retain after snapshot closure; JDK / same package | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/QueryOptions.java` (`org.karabakom.engine.query`) (`QueryOptions`) | Immutable per-execution budgets; JDK / same package | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/QueryResult.java` (`org.karabakom.engine.query`) (`QueryResult`) | Detached result of a completed read transaction; JDK / same package | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/QueryScope.java` (`org.karabakom.engine.query`) (`QueryScope, Kind`) | Immutable logical dataset selection; JDK / same package | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/RdfQueryResult.java` (`org.karabakom.engine.query`) (`RdfQueryResult`) | Independently owned CONSTRUCT or DESCRIBE graph; org.apache | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SelectQueryResult.java` (`org.karabakom.engine.query`) (`SelectQueryResult`) | Immutable ordered SELECT rows using native immutable Jena RDF terms; org.apache | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/SparqlQueryEngine.java` (`org.karabakom.engine.query`) (`SparqlQueryEngine`) | Lightweight offline ARQ entry point over an existing ontology snapshot; JDK / same package | `engine` / `org.karabakom.engine.query`; **KEEP** | Current role; module regression; coverage: SparqlQueryEngineTest |
| `engine/EntailmentResult.java` (`org.karabakom.engine.reasoning`) (`EntailmentResult, Status, Origin, Consistency`) | Immutable observation of one oriented ground claim in a scoped discovery session; org.apache | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/EnumerationOptions.java` (`org.karabakom.engine.reasoning`) (`EnumerationOptions, TypeCoverage, Mode`) | Immutable per-request limits for trusted exploration on a serialized session; JDK / same package | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/EnumerationResult.java` (`org.karabakom.engine.reasoning`) (`EnumerationResult, Operation, Status, Entry`) | Detached page of positive relationships observed in one selected OWL Micro input; org.apache | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/NamedExploration.java` (`org.karabakom.engine.reasoning`) (`NamedExploration, Stop`) | Per-admission scratch space; org.apache | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: NamedExplorationTest |
| `engine/ReasoningCapabilities.java` (`org.karabakom.engine.reasoning`) (`ReasoningCapabilities, Level, Form`) | Qualification for the public discovery contract of OWL Micro; JDK / same package | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ReasoningContext.java` (`org.karabakom.engine.reasoning`) (`ReasoningContext`) | Detached identity of an immutable asserted selection; JDK / same package | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ReasoningEngine.java` (`org.karabakom.engine.reasoning`) (`ReasoningEngine`) | Opens independent OWL Micro discovery sessions for a caller-owned immutable graph; org.apache | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ReasoningException.java` (`org.karabakom.engine.reasoning`) (`ReasoningException, Reason`) | Reports why a synchronous session open failed; JDK / same package | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ReasoningOptions.java` (`org.karabakom.engine.reasoning`) (`ReasoningOptions`) | Immutable per-session budgets for trusted in-process work; JDK / same package | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ReasoningSession.java` (`org.karabakom.engine.reasoning`) (`ReasoningSession, State`) | Owns one detached asserted model and its prepared OWL Micro view; org.apache | `engine` / `org.karabakom.engine.reasoning`; **KEEP** | Current role; module regression; coverage: ReasoningSessionTest |
| `engine/SemanticEngine.java` (`org.karabakom.engine`) (`SemanticEngine, Statistics, Capabilities`) | In-process entry point for one immutable asserted knowledge graph; org.apache | `engine` / `org.karabakom.engine`; **KEEP** | Current role; module regression; coverage: SemanticEngineAcceptanceTest, SemanticEngineTest |
| `engine/SemanticEngineConfiguration.java` (`org.karabakom.engine`) (`SemanticEngineConfiguration`) | Immutable selection of local bootstrap resources; JDK / same package | `engine` / `org.karabakom.engine`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ShaclValidationEngine.java` (`org.karabakom.engine.validation`) (`ShaclValidationEngine, Stop, Run`) | Validates explicitly selected asserted RDF with Apache Jena SHACL; org.apache | `engine` / `org.karabakom.engine.validation`; **KEEP** | Current role; module regression; coverage: ShaclValidationEngineTest |
| `engine/ShapeProfile.java` (`org.karabakom.engine.validation`) (`ShapeProfile`) | Admission profile for trusted local shapes; org.apache | `engine` / `org.karabakom.engine.validation`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ShapeSet.java` (`org.karabakom.engine.validation`) (`ShapeSet`) | Immutable snapshot of explicitly supplied shape triples; org.apache | `engine` / `org.karabakom.engine.validation`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ValidationOptions.java` (`org.karabakom.engine.validation`) (`ValidationOptions`) | Per-operation limits for trusted synchronous validation; JDK / same package | `engine` / `org.karabakom.engine.validation`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `engine/ValidationResult.java` (`org.karabakom.engine.validation`) (`ValidationResult, Status, Outcome, Finding`) | Detached observation over asserted data and one immutable shape capture; org.apache | `engine` / `org.karabakom.engine.validation`; **KEEP** | Current role; module regression; coverage: suite in engine |
| `integration/A2aCardAdapter.java` (`org.karabakom.integration`) (`A2aCardAdapter`) | Bounded, deterministic projection of a public A2A 1; com.google | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: A2aCardAdapterTest |
| `integration/AcquisitionAuthority.java` (`org.karabakom.integration`) (`AcquisitionAuthority`) | Host controls for authorized acquisition and immutable receipt retention; security | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/AcquisitionGrant.java` (`org.karabakom.integration`) (`AcquisitionGrant`) | Trusted installation grant for one metadata GET, one source configuration and exact peer addresses (; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/AcquisitionReceipt.java` (`org.karabakom.integration`) (`AcquisitionReceipt`) | Immutable acquisition or normalization evidence retained with the original contract bytes; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/AuthorizedAcquisition.java` (`org.karabakom.integration`) (`AuthorizedAcquisition, Assignment`) | Installation-owned acquisition authorization and immutable original-byte retention; persistence, security, com.google | `registry` / `org.karabakom.registry.acquisition`; **REFACTOR** | Move application authority and storage orchestration; retain Integration's technical acquisition port; acquisition/security regression |
| `integration/ContractRevision.java` (`org.karabakom.integration`) (`ContractRevision`) | Immutable normalized contract revision with its source, content fingerprint, adapter identity and re; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/ContractSource.java` (`org.karabakom.integration`) (`ContractSource`) | Pinned configuration and adapter identity for one acquired or supplied technical contract; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/CredentialReference.java` (`org.karabakom.integration`) (`CredentialReference, Environment, Mounted, CredentialResolver`) | Installation-owned bearer reference; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/DeterministicMatching.java` (`org.karabakom.integration`) (`DeterministicMatching, Outcome, Family, Status, Evidence, Proposal, Decision, Summary, Evaluation, Evaluated, Reference, Trace`) | Generates bounded private proposals for a single revision-local selector; persistence, com.google | `engine` / `org.karabakom.engine.matching`; **REFACTOR** | Pinned vocabulary; English-3 parity; coverage: suite in integration |
| `integration/EnglishCatalogAssessment.java` (`org.karabakom.integration`) (`EnglishCatalogAssessment`) | Registry admission adapter for the installed English-3 index and classifier; persistence, registry, security, com.google | `registry` / `org.karabakom.registry.catalog`; **REFACTOR** | Matcher/policy split; canonical tests; coverage: EnglishCatalogAssessmentTest |
| `integration/InstalledConceptIndex.java` (`org.karabakom.integration`) (`InstalledConceptIndex, Lexeme, Term`) | Detached edition-scoped lexical postings over installed ontology and authorized active enterprise vo; engine, persistence, org.apache | `engine` / `org.karabakom.engine.matching`; **REFACTOR** | Pinned vocabulary; English-3 parity; coverage: suite in integration |
| `integration/IntegrationAdapter.java` (`org.karabakom.integration`) (`IntegrationAdapter, Identity, Format, Diagnostic, Severity, Result`) | Compiled translator for sanitized, bounded local evidence; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/MappingTarget.java` (`org.karabakom.integration`) (`MappingTarget`) | Resolves protocol-specific literal member keys in a sanitized contract; com.google | `integration`; **KEEP technical selector resolution**; extract only neutral target identity/category into Engine | Pinned vocabulary; English-3 parity; coverage: suite in integration |
| `integration/MatchingEvidence.java` (`org.karabakom.integration`) (`MatchingEvidence, Technical`) | Collects source-local observations against one asserted ontology term; com.google | `engine` / `org.karabakom.engine.matching`; **REFACTOR** | Extract source-local and contextual evidence from Gson contract shape; preserve English-3 parity |
| `integration/McpCatalogAdapter.java` (`org.karabakom.integration`) (`McpCatalogAdapter`) | Normalizes a complete, acquired modern MCP tool listing; com.google | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: McpCatalogAdapterTest |
| `integration/MetadataTransport.java` (`org.karabakom.integration`) (`MetadataTransport`) | Single-use HTTP/1; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/OpenApiAdapter.java` (`org.karabakom.integration`) (`OpenApiAdapter, Run, Resolved`) | Normalizes acquired OpenAPI descriptions into private technical evidence; com.google, io.openapiparser, io.openapiprocessor | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: OpenApiAdapterTest |
| `integration/OpenApiInput.java` (`org.karabakom.integration`) (`OpenApiInput, Fault`) | Reads the bounded JSON data model directly from tokens; com.google, org.yaml | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/OutboundDestination.java` (`org.karabakom.integration`) (`OutboundDestination, Prefix`) | Immutable connection parameters shared by compiled outbound policies; JDK / same package | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/SecureAcquisition.java` (`org.karabakom.integration`) (`SecureAcquisition, Limits, Evidence, Document, Acquisition, Event, Lookup, Slot`) | Installation-scoped metadata acquisition; security | `integration` / `org.karabakom.integration`; **KEEP** | Current role; module regression; coverage: suite in integration |
| `integration/SemanticMappingManifest.java` (`org.karabakom.integration`) (`SemanticMappingManifest, Meaning, Target, Selector, Entry`) | Version-one private annotation document; com.google | `integration` / `org.karabakom.integration`; **REFACTOR** | Evidence vs serialization; coverage: suite in integration |
| `integration/TechnicalMetadata.java` (`org.karabakom.integration`) (`TechnicalMetadata, Schema, Operation`) | Sanitized technical observations in source order; JDK / same package | `integration` / `org.karabakom.integration`; **REFACTOR** | Required slots across four origins; coverage: suite in integration |
| `mcp-server/JsonAccept.java` (`org.karabakom.mcp`) (`JsonAccept`) | Determines whether the synchronous MCP transport can send its UTF-8 JSON result; org.eclipse | `server` / `org.karabakom.server.mcp`; **MOVE** | Packaging/listener compatibility; MCP regression; coverage: suite in mcp-server |
| `mcp-server/McpAdmission.java` (`org.karabakom.mcp`) (`McpAdmission, ScopeChallenge, Utf8Request, JsonResponse`) | Admits a single exact protocol route and serves its configured OAuth metadata; security, setup, jakarta.servlet, tools.jackson | `server` / `org.karabakom.server.mcp`; **MOVE** | Packaging/listener compatibility; MCP regression; coverage: suite in mcp-server |
| `mcp-server/McpApplication.java` (`org.karabakom.mcp`) (`McpApplication`) | Combined installation entry point; discovery, registration, registry, setup | `server` / `org.karabakom.server.mcp`; **REFACTOR** | Composition and packaged startup; coverage: suite in mcp-server |
| `mcp-server/McpListener.java` (`org.karabakom.mcp`) (`McpListener`) | Hosts a stateless SDK endpoint under the shared installation verifier; registration, security, setup, io.modelcontextprotocol, jakarta.servlet, org.eclipse, tools.jackson | `server` / `org.karabakom.server.mcp`; **REFACTOR** | TLS, audience, limits, shutdown; coverage: suite in mcp-server |
| `mcp-server/SearchSchemas.java` (`org.karabakom.mcp`) (`SearchSchemas`) | Bundles schemas from versioned semantic contracts packaged in the jar; com.google, org.yaml | `server` / `org.karabakom.server.mcp`; **MOVE** | Packaging/listener compatibility; MCP regression; coverage: suite in mcp-server |
| `mcp-server/SemanticTools.java` (`org.karabakom.mcp`) (`SemanticTools`) | Fixed read-only catalog for the installation's semantic operations; registration, security, io.modelcontextprotocol, org.slf4j | `server` / `org.karabakom.server.mcp`; **MOVE** | Packaging/listener compatibility; MCP regression; coverage: suite in mcp-server |
| `persistence/EnterpriseKnowledgeStore.java` (`org.karabakom.persistence`) (`EnterpriseKnowledgeStore, Metadata, Snapshot, Commit, StewardDecision, SemanticProposal, ProposalDecision, CanonicalDependency, CanonicalImpact`) | Owns the enterprise history for one verified installation composition; engine, org.apache | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: suite in persistence |
| `persistence/EnterpriseReferences.java` (`org.karabakom.persistence`) (`EnterpriseReferences`) | Resolves citations in the proposed membership only; engine, org.apache | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: suite in persistence |
| `persistence/ImportStorage.java` (`org.karabakom.persistence`) (`ImportStorage, SourceState, MatchingVocabulary, AnswerRecord`) | Installation-owned private documents; JDK / same package | `persistence` / `org.karabakom.persistence`; **REFACTOR** | Port consumers and storage compatibility; coverage: suite in persistence |
| `persistence/PersistenceExecution.java` (`org.karabakom.persistence`) (`PersistenceExecution, Task`) | Bounded, store-owned execution of TDB2 work on threads that application callers never interrupt; JDK / same package | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: PersistenceExecutionTest |
| `persistence/PublishedDescription.java` (`org.karabakom.persistence`) (`PublishedDescription, Description`) | Detached, bounded description of explicitly requested enterprise subjects; org.apache | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: suite in persistence |
| `persistence/PublishedMembership.java` (`org.karabakom.persistence`) (`PublishedMembership, PublishedFacts`) | Trusted read-only projection of the current Semantic Registry membership; JDK / same package | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: suite in persistence |
| `persistence/RegistrationInbox.java` (`org.karabakom.persistence`) (`RegistrationInbox, Packet, ImportIntent, Pending, Result`) | Trusted intake capability on the existing database owner; org.apache | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: suite in persistence |
| `persistence/RegistryJournal.java` (`org.karabakom.persistence`) (`RegistryJournal, Decision, Review, ReviewState, Attestation, AuthorityState, Inspection`) | Trusted persistence capability for publication of an admitted packet; org.apache | `persistence` / `org.karabakom.persistence`; **KEEP** | Current role; module regression; coverage: suite in persistence |
| `persistence/Tdb2KnowledgeStore.java` (`org.karabakom.persistence`) (`Tdb2KnowledgeStore, OpenObserver, OpenHandoff, OpenCleanupFailure, StoreFailure, Owner`) | Embedded single-process store; engine, setup, org.apache | `persistence` / `org.karabakom.persistence`; **REFACTOR** | One owner/transaction; rollback, concurrency, restart; coverage: suite in persistence |
| `provider-sdk/AccessTokenProvider.java` (`org.karabakom.provider`) (`AccessTokenProvider`) | AccessTokenProvider; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/ClientCredentials.java` (`org.karabakom.provider`) (`ClientCredentials`) | OAuth2 client_secret_basic machine profile; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/PreparedRegistration.java` (`org.karabakom.provider`) (`PreparedRegistration`) | Frozen registration-v1 envelope; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/ProviderClient.java` (`org.karabakom.provider`) (`ProviderClient, Instance, RuntimeStatus, Lease`) | Synchronous provider client for one trusted installation; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/ProviderConfiguration.java` (`org.karabakom.provider`) (`ProviderConfiguration`) | Immutable connection policy for one trusted registration origin and one installation; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/ProviderException.java` (`org.karabakom.provider`) (`ProviderException`) | Credential-safe failure of an SDK exchange; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/RegistrationContext.java` (`org.karabakom.provider`) (`RegistrationContext`) | Immutable registration-v1 installation advertisement; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/RegistrationReceipt.java` (`org.karabakom.provider`) (`RegistrationReceipt, Status`) | Immutable provider-visible intake or workflow projection; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/SemanticDescriptionBuilder.java` (`org.karabakom.provider`) (`SemanticDescriptionBuilder, Graph`) | Single-threaded authoring of explicit native instance statements; JDK / same package | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `provider-sdk/Wire.java` (`org.karabakom.provider`) (`Wire`) | Shared HTTPS and strict JSON rules for both trusted endpoints; com.google | `provider-sdk` / `org.karabakom.provider`; **KEEP** | Current role; module regression; coverage: suite in provider-sdk |
| `registration/RegistrationHttp.java` (`org.karabakom.registration`) (`RegistrationHttp, Companion, DiscoverySearch, DiscoveryCompanion`) | Dedicated registration listener with direct TLS or explicitly local HTTP; security, com.google, com.sun, org.slf4j | `server` / `org.karabakom.server.http`; **REFACTOR** | Transport/wire compatibility; coverage: suite in registration |
| `registration/RegistrationService.java` (`org.karabakom.registration`) (`RegistrationService, Receipt, Submission, RuntimeFactory, RuntimeRoutes, DiscoveryRoutes, ManagementFactory, Management, ModelCleanup`) | Transport-independent service for an explicitly opened, administrator-owned installation; persistence, security, setup, com.google, org.apache | `registry` / `org.karabakom.registry.registration`; **REFACTOR** | Unified lifecycle/authority; coverage: RegistrationTest |
| `registration/SubmissionPolicy.java` (`org.karabakom.registration`) (`SubmissionPolicy`) | Positive instance admission vocabulary derived only from the seven packaged native modules; engine, org.apache | `registry` / `org.karabakom.registry.registration`; **MOVE** | Caller/API migration; registration regression; coverage: suite in registration |
| `registry/AuthorityAttestations.java` (`org.karabakom.registry`) (`AuthorityAttestations, PublicAttestation, HistoryEntry, Binding`) | Endorses an immutable, published authority declaration and its supporting evidence; persistence, registration, security, org.apache | `registry` / `org.karabakom.registry`; **KEEP** | Current role; module regression; coverage: suite in registry |
| `registry/CatalogSemanticAssessment.java` (`org.karabakom.registry`) (`CatalogSemanticAssessment, Evidence, Candidate, Comparison, Result, Outcome`) | Trusted catalog admission port; persistence, security | `registry` / `org.karabakom.registry`; **REFACTOR** | Application wrapper over Engine; coverage: suite in registry |
| `registry/EffectiveAuthority.java` (`org.karabakom.registry`) (`EffectiveAuthority, Result`) | Read-only authority provenance for one visible declaration and one captured head; security | `registry` / `org.karabakom.registry`; **KEEP** | Current role; module regression; coverage: suite in registry |
| `registry/EffectiveMappingReviews.java` (`org.karabakom.registry`) (`EffectiveMappingReviews, Result, Approval`) | Trusted read-only projection of an exact published mapping under the active administrative review ju; persistence, security | `registry` / `org.karabakom.registry`; **KEEP** | Current role; module regression; coverage: suite in registry |
| `registry/EndpointSelector.java` (`org.karabakom.registry`) (`EndpointSelector`) | Resolves the five closed Mapping endpoint forms in a caller-supplied authorized projection; org.apache | `registry` / `org.karabakom.registry`; **KEEP** | Current role; module regression; coverage: suite in registry |
| `registry/EnterpriseSemanticCatalog.java` (`org.karabakom.registry`) (`EnterpriseSemanticCatalog, Kind, Relation, Relationship, Definition, Entry, MeaningDecision, NoveltyEvidence, Adjudication, Resolution, CanonicalResolution, ResolutionMeaning`) | Governed provider-free authoring over the installation's immutable enterprise packets; engine, persistence, security, org.apache | `registry` / `org.karabakom.registry`; **REFACTOR** | Explicit injection; identity/authorization; coverage: suite in registry |
| `registry/MappingReviews.java` (`org.karabakom.registry`) (`MappingReviews, Binding, UnsupportedBinding, Inspection, Decision`) | Reviews the original, published directional mapping proposal; persistence, registration, security, setup, org.apache | `registry` / `org.karabakom.registry`; **KEEP** | Current role; module regression; coverage: suite in registry |
| `registry/SemanticRegistry.java` (`org.karabakom.registry`) (`SemanticRegistry, ModelCleanup, PublicationPlan`) | Coordinates explicit machine-operator review of immutable admitted descriptions; persistence, registration, security, org.apache | `registry` / `org.karabakom.registry`; **REFACTOR** | Atomic governance/publication; coverage: suite in registry |
| `runtime/MemoryRuntimeStore.java` (`org.karabakom.runtime`) (`MemoryRuntimeStore, Key, Entry`) | Bounded single-owner lease table; security, setup | `registry` / `org.karabakom.registry.runtime`; **MOVE** | Caller/API migration; runtime regression; coverage: MemoryRuntimeStoreTest |
| `runtime/RuntimeHttp.java` (`org.karabakom.runtime`) (`RuntimeHttp`) | Direct HTTPS assembly for one explicitly enabled runtime registry; persistence, registration, registry, security, setup, com.google | `server` / `org.karabakom.server.http`; **REFACTOR** | Lease API parity; coverage: suite in runtime |
| `runtime/RuntimeInstance.java` (`org.karabakom.runtime`) (`RuntimeInstance`) | Provider-selected immutable revision pins for a single replica; JDK / same package | `registry` / `org.karabakom.registry.runtime`; **MOVE** | Caller/API migration; runtime regression; coverage: suite in runtime |
| `runtime/RuntimeRegistry.java` (`org.karabakom.runtime`) (`RuntimeRegistry, Availability, Ineligible`) | Provider service and trusted availability boundary, scoped to the lifetime of the installation's sec; persistence, security, setup | `registry` / `org.karabakom.registry.runtime`; **MOVE** | Caller/API migration; runtime regression; coverage: suite in runtime |
| `runtime/RuntimeStore.java` (`org.karabakom.runtime`) (`RuntimeStore, Lease`) | Trusted process-local lease storage; JDK / same package | `registry` / `org.karabakom.registry.runtime`; **MOVE** | Caller/API migration; runtime regression; coverage: MemoryRuntimeStoreTest |
| `security/ResourceServer.java` (`org.karabakom.security`) (`ResourceServer, Principal, Operation, RuntimeEvent, Ownership, Absent, Owned, AuditEvent, MachineResource, KeySourceUnavailable, AdmissionEvent`) | Resource-server boundary for a single externally administered token issuer; setup, com.nimbusds, org.slf4j | `security` / `org.karabakom.security`; **KEEP** | Current role; module regression; coverage: ResourceServerTest |
| `security/VerificationKeys.java` (`org.karabakom.security`) (`VerificationKeys`) | Resolves only public RSA verification keys from a regular local file beside the trusted installation; com.nimbusds | `security` / `org.karabakom.security`; **KEEP** | Current role; module regression; coverage: suite in security |
| `setup/Composition.java` (`org.karabakom.setup`) (`Composition`) | One isolated resolution attempt; engine, com.google | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/DiscoveryPolicy.java` (`org.karabakom.setup`) (`DiscoveryPolicy`) | Finite installation budgets for consumer search; org.yaml | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/Installation.java` (`org.karabakom.setup`) (`Installation, ConfiguredStorage, Loaded`) | File-based installation service; engine, com.google | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: InstallationTest |
| `setup/Intent.java` (`org.karabakom.setup`) (`Intent, Selection, Configuration`) | Reads the small versioned installation language directly from YAML nodes; org.yaml | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/Inventory.java` (`org.karabakom.setup`) (`Inventory, Entry, Distribution`) | Catalogs describe resolution aliases, while distribution descriptors advertise supported choices; engine, com.google | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/McpPolicy.java` (`org.karabakom.setup`) (`McpPolicy`) | Version-one installation settings for the optional HTTPS listener; org.yaml | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/ProviderPolicy.java` (`org.karabakom.setup`) (`ProviderPolicy, Jurisdiction, Reviewer, ConsumerGrant, Automatic, Operator, Grant`) | Installation-time projection of security version 1; org.yaml | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/RuntimePolicy.java` (`org.karabakom.setup`) (`RuntimePolicy`) | Immutable operator limits for one process; org.yaml | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |
| `setup/Setup.java` (`org.karabakom.setup`) (`Setup`) | Administrative entry point for local installations; JDK / same package | `setup` / `org.karabakom.setup`; **KEEP** | Current role; module regression; coverage: suite in setup |

**Accounting:** 166 source rows; nested types are shown with their owning source. MOVE is packaging only; REFACTOR changes responsibility/dependency and needs focused regression. All moves require checking callers, reflection, ServiceLoader and packaging. No current source is proposed for unconditional removal.


## 8. Test responsibility inventory and new qualification gaps

| Current test source | Target responsibility / gap |
| --- | --- |
| `discovery/ContractCompatibilityTest` | `registry.discovery`; retain current contract coverage; rerun after move |
| `discovery/DiscoveryReleaseTest` | `registry.discovery`; retain current contract coverage; rerun after move |
| `discovery/DiscoveryRequestTest` | `registry.discovery`; retain current contract coverage; rerun after move |
| `discovery/MappingCompatibilityTest` | `registry.discovery`; retain current contract coverage; rerun after move |
| `discovery/UsageEligibilityTest` | `registry.discovery`; retain current contract coverage; rerun after move |
| `engine/OntologyCatalogIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyCatalogTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/SemanticExplanationEngineTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ConceptExplorerIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ConceptExplorerTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ReasoningAwareExplorerTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/SemanticMatcherTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ExplorerTestGraph` | `engine`; retain current contract coverage; rerun after move |
| `engine/KnowledgeGraphIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/KnowledgeGraphTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ReasoningTestGraph` | `engine`; retain current contract coverage; rerun after move |
| `engine/SparqlQueryEngineTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/AlignmentCollectionIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/AssetModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/CapabilityModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/CoreModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/DataModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ExternalOntologyDependenciesTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/GovernanceModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/InterfaceModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/MappingModelIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyLoaderIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyLoaderTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyResolverIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyResolverTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyResourceLoaderIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/OntologyResourceLoaderTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/PackagedReferenceChecks` | `engine`; retain current contract coverage; rerun after move |
| `engine/ValidationCompositionIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/SparqlQueryIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/NamedExplorationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ReasoningIntegrationTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ReasoningSessionTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/SemanticEngineAcceptanceTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/SemanticEngineTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/ShaclValidationEngineTest` | `engine`; retain current contract coverage; rerun after move |
| `engine/LoanExample` | `engine`; retain current contract coverage; rerun after move |
| `integration/FeasibilityOntologyView` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/A2aCardAdapterTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/AcquisitionStorageTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/AcquisitionTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/CanonicalResolutionTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/CapabilityUniquenessTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/ComparativeDiscriminationTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/EnglishCatalogAssessmentTest` | Split: Registry admission/authorization assertions in Registry; pure Engine comparison assertions in Engine fixtures; TDB2 vocabulary projection assertions in Persistence; retain cross-component case in Server/integration qualification |
| `integration/EnterpriseMatchingIndexTest` | Split: Engine deterministic/edition assertions with detached fixtures; Persistence pinned projection tests; Registry namespace authorization tests; retain TDB2-backed end-to-end assertions outside Engine |
| `integration/EnterpriseVocabularyFeasibilityTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/InstalledLexicalPolicyTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/ManifestFormatTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/MatchingEligibilityTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/MatchingProfileTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/McpCatalogAdapterTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/McpTransportTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/MountedSecretProbe` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/OpenApiAdapterTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/SyntheticAdapter` | `integration`; protocol/matcher regression; add common lifecycle |
| `integration/CatalogRegistryTest` | `integration`; protocol/matcher regression; add common lifecycle |
| `mcp-server/McpFoundationTest` | `server.mcp`; MCP listener; add REST/MCP parity |
| `persistence/LifecycleReleaseFailureProbe` | `persistence`; transaction/restart; add cross-area atomicity |
| `persistence/PersistenceExecutionTest` | `persistence`; transaction/restart; add cross-area atomicity |
| `persistence/StoreTest` | `persistence`; transaction/restart; add cross-area atomicity |
| `persistence/Tdb2TermCompatibilityTest` | `persistence`; transaction/restart; add cross-area atomicity |
| `persistence/TransactionFailureTest` | `persistence`; transaction/restart; add cross-area atomicity |
| `provider-sdk/ProviderSdkTest` | `provider-sdk`; retain current contract coverage; rerun after move |
| `registration/RegistrationTest` | `registry.registration`; retain current contract coverage; rerun after move |
| `registry/RegistryTest` | `registry`; catalog/governance; add confirmation invalidation |
| `registry/ReviewDefinitionTest` | `registry`; catalog/governance; add confirmation invalidation |
| `runtime/MemoryRuntimeStoreTest` | `registry.runtime`; retain current contract coverage; rerun after move |
| `security/ResourceServerTest` | `security`; JWT/grants; add reviewer independence |
| `setup/InstallationTest` | `setup`; retain current contract coverage; rerun after move |

**Accounting:** 75 current Java test files, including eight helpers/probes. Historical deleted workflow tests are not current coverage.


Existing packaging drivers `tests/packaging/verify.py`, `verify-mcp.py`, `verify-shutdown.py` and `verify-upgrade.py` cover independent artifact, protocol, lifecycle and recovery behavior at their recorded inputs. The semantic matching fixture/oracle trees are historical comparison material, not proof of the new lifecycle. New gaps are four-origin common startup flow; exact-revision confirmation reuse and invalidation; simultaneous instances; policy and catalog change races; automatic triage/reevaluation; semantic uniqueness across providers; cross-domain and combined-domain authorization; end-to-end REST/MCP visibility parity after automatic publication; and listener migration if chosen.

## 9. Historical capability recovery assessment

Inspection of the pre-cleanup tree at `fae169f...` shows that `ImportWorkspace`, `IntegrationManagement`, `SemanticMappingService` and `ImportPublication` carried manual draft, choice, submission and publication orchestration. Keep that orchestration deleted. `McpCatalogAcquisition` and `A2aCardAcquisition` were replaced by retained bounded adapters and `SecureAcquisition`/`AuthorizedAcquisition`; do not restore duplicate clients. `IntegrationProfile` contained old workflow configuration and should not be revived as a generic configuration layer.

`OpenApiPublicationPacket` encoded reusable *mechanisms*: contract-to-RDF conversion; stable/revision identity separation; slot, parameter, schema and observation construction; required field checks; source and supplement provenance; deterministic packet bytes. Its private rows were coupled to `SemanticMappingService.SelectedEntry` and `ImportPublication.Contract`, so recovery means extracting the essential conversion behavior against the new normalized contract and qualified semantic association, **not** copying the old class. Historical grouped conversion and enterprise publication packet tests document safety properties requiring new regression cases. Current `TechnicalMetadata`, `ContractRevision`, `ContractSource`, `AcquisitionReceipt`, `MatchingEvidence`, `SemanticMappingManifest`, persistence acquisition receipts and registry publication primitives retain parts of that knowledge. The retained metadata model is citation oriented and may be insufficient for complete required input/output semantics; inspect concrete adapter outputs before finalizing its successor.

The future lifecycle needs redesigned governance handoff and atomic publication: exact acquired bytes and digest, source owner, technical selector and revision, pinned semantic edition/catalog snapshot, independent confirmation and active policy must be checked again inside the final write. Withdrawal must invalidate affected membership without erasing history. Startup replay must be idempotent by logical provider/offering and exact contract revision. MCP output schema supplementation and A2A skill/contract representations need explicit completeness tests, including private rejection of missing required schemas. No historical class is restored by AR.1.

## 10. Unified semantic domain model

```mermaid
flowchart LR
  Concept[Semantic Concept] -->|may specialize/relate| Capability[Abstract Capability]
  Offering[CapabilityOffering revision] -->|realizesCapability| Capability
  Offering -->|provider role| Provider[Provider identity]
  Offering -->|commits to| Contract[Technical Contract revision]
  Contract -->|inputs/outputs| Concept
  Association[Semantic association evidence] --> Offering & Capability & Contract
  Governance[Governance evidence] --> Association
  Instance[Provider instance lease] --> Provider
  Instance --> Availability[Runtime availability]
```

The existing universal metamodel's `Capability`, `CapabilityOffering`, contract revision, semantic reference and provider role are the primary terms. One canonical concept or abstract capability can be realized by zero to many offerings; each published offering revision has one accountable provider identity, one exact contract revision and one pinned semantic association. One provider may have many offerings and instances. A contract has stable identity and immutable revisions; changing its schema does not by itself redefine the abstract outcome. A provider instance is an authenticated runtime identity with a lease, never the canonical semantic identity.

Catalog identity is assigned by the governed catalog, with stable IDs for unchanged meaning and immutable semantic revisions. Provider-originated descriptions are **proposals**; independent provider-free authoring is also valid. English-3 retrieves and explains candidates, including ambiguity and contradiction; its score cannot establish equivalence or novelty. Canonical reuse or a new identity requires governed comparison, type/namespace authority, semantic constraints and independent confirmation. Two providers of the same outcome point their distinct offerings at the *same* abstract capability; no duplicate capability packet is created. Publication exposes only committed eligible revisions under consumer authorization. Lease state separately determines availability filters. Withdrawal removes active membership or eligibility, preserves immutable evidence/history and invalidates affected associations/confirmations as their dependency pins dictate.

## 11. One provider lifecycle and transaction design

```mermaid
flowchart LR
  Native --> Intake
  OpenAPI --> Acquire --> Intake
  MCP --> Acquire
  A2A --> Acquire
  Intake --> Normalize --> Match[English-3 association]
  Match --> Identity --> Qualify
  Qualify -->|complete| Pending[Pending Confirmation]
  Qualify -->|ineligible| Triage[Exception Triage]
  Pending --> Confirm[Independent human confirmation]
  Confirm --> Publish[Atomic governed publication]
  Publish --> Discover[Authorized discovery]
  Triage -->|corrected revision| Normalize
```

Provider startup enters through SDK/native or authenticated server endpoints. The Server authenticates transport and enforces limits; Registry verifies provider identity/authority at the protected operation. Native supplies technical description; the three remote origins use the same authorized acquisition port with protocol-specific parsing only. Integration returns bounded normalized contract, diagnostics, immutable source bytes/digest and provenance. Registry stores a private revision atomically, obtains an authorized and edition-pinned vocabulary view, invokes English-3 once, resolves canonical identity under catalog rules, then evaluates independent technical validity, semantic completeness, identity eligibility, security/governance qualification and policy. A complete candidate becomes Pending Confirmation; incomplete, ambiguous, contradictory or unauthorized candidates remain private in Exception Triage. Reviewer authority must be independent of provider declaration and publisher authority.

**AR.1.1 correction:** the evaluation snapshot is immutable historical evidence, not a perpetual equality condition for confirmation reuse. Publication compares the *current* head inside the writer transaction and checks the substantive dependency and impact rules in section 16. A changed global head alone triggers bounded impact assessment, not renewed human confirmation. Confirmation is durable before publication; reconciliation retries the pending publication after interruption. Instance lease remains separate from eligibility.

**Persistence:** Keep one `Tdb2KnowledgeStore` dataset owner, file ownership, fair writer semaphore, lifecycle read/write lock, transaction coordinator, snapshot and journal semantics. Internally split dataset lifecycle, catalog/contract records, registration/governance, publication and recovery only when an extracted collaborator can share the same transaction context. Keep an operation that atomically spans logical areas. Do not change graph names or serialized records in a structural phase. Verify rollback, writer coordination, shutdown and historical replay before considering any storage format change.

## 12. Server, transport and trust boundaries

The target Server explicitly constructs installation, storage, security, matcher, integration adapters, registry use cases and REST/MCP listeners. Constructor wiring replaces the `EnterpriseSemanticCatalog` ServiceLoader/hardcoded `EnglishCatalogAssessment` selection; no DI framework. Security verifies JWT issuer/audience, scope and namespace grants at the operation; source declarations never grant themselves authority. Acquisition is an outbound SSRF/credential boundary. Normalization is untrusted data; semantic evidence is inert until governed qualification. Publication is the write boundary; discovery is an authorization read boundary. Preserve immutable audit and evidence on every transition.

**HTTP choice:** Keep JDK HTTP for REST and Jetty for MCP initially. The current split has already qualified listener behavior; Jetty-only would simplify one HTTP stack and could unify TLS/limits/shutdown, but requires migration of REST authentication, audience isolation, request limits, error shape, lifecycle and packaging. Current POMs already include Jetty through MCP, so removal of JDK HTTP would not necessarily reduce dependencies. Decide only after a measured side-by-side transport design and equivalent packaged security tests. Server may own two listeners with distinct audiences and limits; one composition root does not imply one listener.

## 13. Ordered migration proposals (not authorized implementation)

| Phase | Objective / scope and exclusions | Prerequisite and risk | Required evidence / acceptance / rollback |
| --- | --- | --- | --- |
| AR.2 Engine decoupling | Neutral pinned vocabulary/input/evidence contracts, move English-3; no matcher rewrite or catalog policy move | Freeze current English-3 decisions; avoid Jena/Persistence cycles | English-3 parity, ambiguity/contradiction, authorized edition isolation; revert relocation if parity fails |
| AR.3 Integration boundary | Normalize four technical origins, keep exact acquisition evidence; no governance decision in adapters | AR.2 contracts; incomplete schema/selector semantics | Protocol fixtures, hostile acquisition, original bytes/digest and required slot coverage; retain old adapter until equivalent |
| AR.4 Registry consolidation | Move registration/runtime/discovery into functional packages and explicit use cases; no listener migration | AR.2/3 neutral values; avoid API breaks | Current regressions and package import rules; old artifacts can remain as transitional facades until consumers moved |
| AR.5 Persistence internal refactor | Split internals under one dataset and transaction coordinator; no format migration | Stable application operations; highest data risk | rollback, concurrency, restart, recovery, snapshot and exact historical compatibility; revert internal extraction atomically |
| AR.6 Unified Server | One composition root, explicit injection, server artifact and listener lifecycle; no automatic registration | AR.4/5 stable APIs; packaging/public API risk | REST/MCP parity, audience/TLS/limits, shutdown and independent packaged clients; preserve old artifact during transition |
| AR.7 Unified registration lifecycle | Private candidate, confirmation, automatic governed publication, triage and replay; no auto human replacement | All preceding boundaries and approved decision register | Four-origin E2E, source/policy/catalog races, multi-instance, uniqueness, authorization and atomicity; feature-gated rollout or rollback to prior supported behavior |
| AR.7.1 Test Suite Reengineering & Qualification Efficiency | Consolidate redundant tests and fixtures, improve execution efficiency and preserve meaningful qualification coverage; no implementation in AR.4 | AR.7 complete and separately authorized | Demonstrated coverage preservation and measured execution improvement |
| AR.8 Integrated qualification | Full milestone qualification and independent review; no new features | AR.7.1 complete | Reactor, semantic, packaged, security, recovery, performance, dependency/license evidence; fix failures before acceptance |
| AR.9 Replacement roadmap | Propose future work; no resumed Step 24 | AR.8 accepted | Maintainer review and explicit roadmap approval |

The phase order moves technical normalization ahead of Registry consolidation so the application core can consume one stable contract; persistence internal refactoring follows explicit Registry consumption of Persistence-owned interfaces while retaining its current transaction interface until verified. Each phase needs separate authorization. Rollback of a format-preserving phase is source/artifact rollback, with compatibility checked against actual stored data; AR.7 additionally needs a governed operational rollback plan.

## 14. Qualification and evidence accounting

For this document-only assessment, Incremental verification applies: inspect all source/POMs, historical mechanisms, report structure/links/claims, full report diff and index integrity. Java tests and Full Qualification are **NOT_APPLICABLE** to this assessment's unchanged runtime. The historical 942 tests are **NOT_RUN as current evidence**; they must run fresh at relevant future milestone gates. Each migration phase uses the testing strategy's highest applicable level, with Full Qualification for security/transaction critical and integrated architectural change. Reuse requires equality of source, artifacts, dependencies, configuration, fixtures, semantic editions and environment; otherwise rerun.

Future acceptance needs reactor and dependency rules; English-3 decision parity; authorized unified catalog matching; identity stability and semantic uniqueness; domain isolation and combined editions; four-origin startup registration; independent confirmation and revocation; REST/MCP parity; JWT/grants and SSRF boundaries; concurrency, atomicity, shutdown, restart/recovery and cold restore; packaged client checks; performance and runtime dependency/license inventory. Existing engine, acquisition, security, persistence and discovery suites provide prior *scope*, not new-lifecycle acceptance.

| AR.1 check | State | Evidence and limit |
| --- | --- | --- |
| Entry/exit repository identity and index | PASS | `main`/`e323324...`; raw index SHA-256 unchanged; staged inventory empty |
| Reactor/POM and production/test source inventories | PASS | All 26 POMs, 166 production sources and 75 test sources accounted for above |
| Current external dependency resolution | PASS | Offline reactor-aware Maven trees for all 12 Java modules; 59 external runtime coordinates |
| Historical capability tracing | PASS | Pre-cleanup `git show`, cleanup diff and current replacements; no old workflow restored |
| Report structure, proposal graph and scope review | PASS | Self-review of this report and acyclic module allowlist; proposals remain unimplemented |
| Independent architectural review | NOT_RUN | No independent reviewer was available in this assessment; self-review is not independent evidence |
| Java regression / packaged Full Qualification | NOT_APPLICABLE | Runtime, POM, ontology, test and packaging inputs were not changed |

## 15. Decisions, risks and disposition

| ID | Question / alternatives | Recommendation and evidence | Trade-off, impact, risk of deferral |
| --- | --- | --- | --- |
| AR-D01 | Keep 12 modules, consolidate to nine, or fewer | Nine by Alternative B; current lifecycle chain spans five modules | Moderate migration; deferral retains split ownership |
| AR-D02 | English-3 in Integration or Engine | Engine with neutral pinned vocabulary; current ImportStorage coupling and runtime ServiceLoader cycle | Requires API migration and parity proof; deferral blocks clean graph |
| AR-D03 | Where do shared contract/port types live? | Matcher values in Engine, normalized contract in Integration, existing storage interfaces in Persistence; Registry consumes and Server injects them | Narrow storage contracts without a Registry-to-Persistence reverse edge; section 16 fixes ownership before AR.2 |
| AR-D04 | Persistence internal decomposition now or later? | After stable Registry operations, one coordinator/dataset and unchanged format | Refactor risk high; deferral retains large class but is safer than premature split |
| AR-D05 | One or two HTTP implementations? | Retain JDK HTTP plus Jetty initially; quantify Jetty-only in AR.6 | Two listener stacks remain; migration without parity risks TLS/audience drift |
| AR-D06 | MCP-server artifact rename and compatibility | General Server with transitional packaging/entrypoint compatibility | Artifact consumers need migration; deferral retains misleading composition ownership |
| AR-D07 | Exact automatic lifecycle and confirmation binding | First release human confirmation with exact revision/dependency pins | Requires new state/evidence and qualification; deferral means no automatic publication product claim |
| AR-D08 | Historical packet conversion recovery scope | Rebuild essential RDF/slot/provenance conversion from old evidence, never old workflow | Significant regression work; deferral leaves four-origin completeness uncertain |

Highest risks are incomplete normalized input/output semantics, public API/package compatibility, accidental semantic-equivalence inference from matching scores, a split transaction during persistence extraction, and stale confirmation reuse after policy or catalog change. Assumption: a single standalone TDB2 installation remains the release deployment model. Open design questions include exact compatibility of the existing storage ports, per-origin required schema rules, and whether a Jetty-only listener has measured net benefit. Resolve these before implementing dependent phases.

**Final AR.1 disposition: NOT PASS — ARCHITECTURAL GAPS REMAIN.** This report establishes a concrete preferred architecture and a reconciled current transitive inventory. Independent architectural review was unavailable; exact port signatures and protocol contract completeness remain open design gates. Maintainer approval of the architectural decisions and separate phase authorization are required before AR.2.

## 16. AR.1.1 — Architectural Design Closure (proposed, 2026-12-09)

This section is the **active proposed design**. The AR.1 NOT PASS result above remains historical evidence, not an alternative implementation authority. Where earlier target prose differs, this section governs the proposal. No Java, POM, ontology, test, packaging or roadmap change is authorized by this report. Source evidence below is from `main` at `5aec89910c2b3ab9b2cfc17aef01a35061f7a434`; the retained implementation baseline `e32332490c10786e3c007845960af010067aa58e` precedes this assessment commit. The entry working tree and staged inventory were empty. The raw index SHA-256 before Git inspection was `817B67D2A51521EDD251B9CB78E470804E209026978AB669D9A47B56CE68A70E`.

### 16.1 Definitive graph, ownership and composition (AR-F01)

**Concern and evidence.** A Registry-owned transactional port implemented by Persistence would create `Registry → Persistence → Registry`. Actual `EnterpriseKnowledgeStore`, `RegistrationInbox`, `RegistryJournal`, `PublishedMembership`, `PublishedDescription` and `ImportStorage` are public interfaces in `org.karabakom.persistence`; `Tdb2KnowledgeStore` implements all six. `SemanticRegistry` receives `EnterpriseKnowledgeStore` but casts it to journal/inbox and other storage capabilities; `RegistrationService.open` creates the store itself. These are concrete constructor and capability assumptions, not an established abstraction boundary.

**Definitive direct production Maven allowlist** (arrows are compile dependencies; runtime construction follows the same direction, and a dependency may be removed when no source import remains):

```text
duration      → ∅
engine        → ∅
setup         → engine
persistence   → setup, engine
security      → setup
integration   → engine, security
registry      → engine, setup, persistence, security, integration, duration
server        → registry, integration, persistence, security, setup, engine, duration
provider-sdk  → duration
```

No additional direct application-module edge is allowed without architectural review; remove a listed edge if source imports no longer need it. Ontology artifacts remain resource/build inputs to Engine and test fixtures, not a new Java-library layer. The order `duration; engine → setup → persistence/security/integration → registry → server` is topological; the SDK remains an independent leaf from Duration. The two HTTP stacks and SDK libraries are **external** dependencies, not arrows among these nine Java libraries. Every intermediate phase preserves this order: AR.2 moves matcher values from Integration into Engine before Registry uses them; AR.3 moves `AuthorizedAcquisition` to Registry before removing Integration's Persistence import; AR.4 moves application callers into Registry; AR.5 changes only Persistence internals; AR.6 moves construction into Server; AR.7 adds lifecycle methods to the existing store boundary. Transitional facade modules can delegate down this order only and are removed after their callers migrate. No reflection or ServiceLoader supplies a missing dependency. Registry calls Integration's technical acquisition interface; its narrow Integration-owned `AcquisitionAuthority` callback is implemented by Registry for synchronous authority/evidence checks. It is not a publication path, and the callback must not reenter Registry through another storage call.

| Existing storage interface / package | Actual consumers and implementation | Visibility, values and transaction owner | Target disposition |
| --- | --- | --- | --- |
| `EnterpriseKnowledgeStore` / `org.karabakom.persistence` | Registry catalog/governance, Registration intake, Discovery; `Tdb2KnowledgeStore` | Public; `Snapshot`, `Commit`, canonical impact/proposal/steward values; one writer owns `commit`, `revise`, `governedDecision` and compare-and-set | Preserve public interface and borrowing rules; narrow specific callers by constructor type. Never move it to Registry. |
| `RegistrationInbox` / same | `RegistrationService`, `SemanticRegistry` via current casts; TDB2 | Public `Packet`, `Pending`, `ImportIntent`, `Result`; private admission/retry/receipt and expected-head writer checks | Keep compatibility and historical intent reads; inject explicitly; adapt new private revisions without exposing them. |
| `RegistryJournal` / same | `SemanticRegistry` publication/review; TDB2 | Public decision/review/authority/inspection records; `validate`, `approve`, `publishApproved`, withdrawal and journal writes are transactional | Preserve historical contract; use a bounded exact-confirmation record and publication operation under this owner, without a second transaction coordinator. |
| `PublishedMembership` / same | Discovery/Registry; TDB2 | Public `PublishedFacts`; read-only active membership projection in a store read | Preserve and consume only for eligible discovery. |
| `PublishedDescription` / same | Discovery/Registry; TDB2 | Public detached `Description`; bounded description read | Preserve. |
| `ImportStorage` / same | Current Integration acquisition/index, Registry after move; TDB2 | Public `SourceState`, `MatchingVocabulary`, `AnswerRecord`; source/attempt/draft receipts, exact bytes and vocabulary visitor | Preserve historical reads and source storage; move application consumption to Registry; narrow the matcher-facing use by an Engine-neutral adapter. Do not copy its broad API into Engine. |

All six remain Persistence-owned and public while existing consumers/compatibility require them; concrete TDB2 helpers stay package-internal where possible. `Tdb2KnowledgeStore` remains the sole dataset, file-lock and transaction owner. No storage capability bundle is needed: explicit constructor parameters for the capabilities actually used expose the dependency more clearly. Server may retain the one concrete reference for lifecycle ownership while passing its interface views. At construction, assert the concrete store supports all required capabilities once; no runtime `instanceof` cast inside business operations.

```java
// Representative target signatures, not implemented APIs.
SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore catalog,
    RegistrationInbox inbox, RegistryJournal journal, ImportStorage sources,
    PublishedMembership membership, PublishedDescription descriptions,
    AuthorizedAcquisition acquisition, EnglishMatching matching);
// Server opens one concrete store and closes it once after both listeners drain.
Tdb2KnowledgeStore store = Tdb2KnowledgeStore.openConcrete(installation);
var acquisition = new AuthorizedAcquisition((ImportStorage) store, security, assignments);
var registry = new SemanticRegistry(security, store, store, store, store, store, store,
    acquisition, new EnglishMatching());
```

`openConcrete` is illustrative: the present `open` returns `EnterpriseKnowledgeStore`; AR.6 must add an explicit construction route or a checked one-time capability handoff without changing historical callers. The cast above is deliberately confined to composition; the preferred concrete-returning factory removes it. `RegistrationService.open` becomes a compatibility facade only after Server owns construction. Do not close the same store through several injected views.

```mermaid
flowchart LR
  SDK --> Server
  Server --> Security & Registry & Integration & Store[Tdb2KnowledgeStore]
  Registry --> Engine & Security & Integration & Ports[Persistence interfaces]
  Integration --> Engine & Security
  Store -. implements .-> Ports
  Store --> Setup & Engine
  Registry --> Discovery[Authorized discovery view]
```

Package rules supplement Maven boundaries: `engine.matching` may import Jena graph/value APIs but no application or physical store package; `integration.acquisition` may call `AcquisitionAuthority` but no persistence/registry/publication package; `registry.acquisition` owns grants/source admission and calls only the technical Integration port and Persistence source methods; `registry.publication` is the sole business entry to journal publication; `registry.discovery` has no mutation imports; `persistence` has no Registry or Integration imports; Server may import all for wiring but transport handlers call Registry use cases, never storage writes. `provider-sdk` imports no server-side package. Architectural import checks and direct POM declarations must enforce this, including Jena, Gson, YAML, OpenAPI parser, MCP SDK, Jackson, Jetty and SLF4J where source imports them. The current report's direct-POM table shows Registry's Jena/Gson and Discovery's Gson imports reached transitively; those must become direct dependencies in their owning target modules, or disappear with moved code. Compare the resolved runtime tree and licenses after each phase; no new dependency is proposed here.

| Sensitive operation (current owner) | Target caller and check at protected operation |
| --- | --- |
| `ImportStorage.requireConfiguration`, `sourceState`, `recordAcquisition`, `readEvidence`, `recordAttempt` (TDB2) | Registry acquisition service supplies live owner grant; store checks source/configuration, attempt replay, digest and immutable bytes in its transaction. |
| `ImportStorage.visitMatchingVocabulary`, `enterpriseConcept` (TDB2) | Registry authorizes namespace and composition, pins one read snapshot, supplies detached authorized projection to Engine. Engine does not authorize. |
| `RegistrationInbox.admit`/`retry`/`pending`/`requireImportAccess` (TDB2) | Registry intake checks authenticated issuer/provider, exact contract and current grant; store rechecks expected head and idempotency in writer transaction. |
| `EnterpriseKnowledgeStore.commit`, `revise`, `governedDecision`, `canonicalImpact` (TDB2) | Registry governance/publication supplies checked expected head and current authorization; store commits full membership and immutable records atomically. |
| `RegistryJournal.approve`, `publishApproved`, `withdraw`, review/authority history (TDB2) | Registry checks independent reviewer or publisher role and exact evidence; final store writer rechecks current grants, confirmation validity, canonical impact and membership before atomic journal/publication. |
| `PublishedMembership.publishedFacts`, `PublishedDescription.describe` (TDB2) | Registry discovery applies consumer visibility before returning detached facts; no private proposal leaks. |

**Closure:** AR-F01 design closed. Prerequisites: source/API compatibility inventory, explicit wiring, package gate, transaction-focused tests. Future qualification: compile graph, integration, borrowing, rollback, restart and independent consumer compatibility. A target runtime call cycle cannot arise from the proposed composition because store callbacks are bounded authorization suppliers into Security/Registry with no attempt to call a Registry storage operation; test nested callback/reentrancy and fail closed if one appears.

### 16.2 Acquisition boundary (AR-F02)

**Concern and evidence.** `AuthorizedAcquisition` currently imports `ImportStorage` and `ResourceServer` and implements `AcquisitionAuthority`; `SecureAcquisition` invokes that authority while enforcing transport limits. Integration also depends on Registry for `EnglishCatalogAssessment`. Keeping the current class in Integration contradicts the direct allowlist.

Move the application implementation, including source assignment and original-byte retrieval, to `registry.acquisition`; keep `AcquisitionAuthority`, `SecureAcquisition`, acquisition grant/receipt values, protocol parsing and normalization in Integration. Source identity, provider assignment, configured destination and attempt identity are Registry-authorized application facts; technical transport grants are scoped immutable instructions from Registry to Integration. Exact document bytes and receipt are retained by one `ImportStorage` transaction; normalized revision and diagnostics are private Integration output subsequently admitted by Registry. Source-head checks and replay decisions remain store operations with Registry authorization. Credentials stay in the technical acquisition boundary and never enter semantic evidence, logs or provider assertions. The authority callback must not perform publication. The Integration adapter cannot grant itself access or commit a governed semantic packet.

Preserve current owner/source assignment, live authorization, destination pinning, outbound address restrictions, response/size/deadline limits, digest verification, original-byte retention and idempotent attempt behavior. The move is a structural split, not a replacement HTTP client. A failure at any of these checks leaves private/failed evidence only. Reconcile `IntegrationProfile`'s current reference to `AuthorizedAcquisition.Assignment` by moving the assignment value to an Integration-neutral `ContractSource`-based value or a Registry constructor parameter; do not make Integration import Registry to retain the nested name. **Closure:** design closed; AR.3 must prove hostile destination, credential, replay, source-head and atomic evidence cases, plus API compatibility.

### 16.3 English-3 extraction and parity (AR-F03)

**Concern and evidence.** `DeterministicMatching` receives `ImportStorage` and Gson contract JSON; `InstalledConceptIndex` calls `visitMatchingVocabulary`; `MatchingEvidence.Technical` reads `SemanticMappingManifest.Selector` paths and specific `operations`/`schemas` JSON shape. `EnglishCatalogAssessment` consumes package-private index/matcher details and the current Registry loads it by implementation name via ServiceLoader. The index embeds IOF/OMG annotation predicates and an exact IOF supply-chain edition check. A file move alone does not compile or preserve semantics.

Engine owns a minimal immutable matcher request: a bounded ordered list of targets, each with target kind (`CAPABILITY`, `INPUT`, `OUTPUT`, `PARAMETER`, `SCHEMA`, `PROPERTY` as applicable), source-local selector, name/title/summary/description, parent context, type/format, properties, explicit annotation digests and schema/relationship evidence; a pinned vocabulary view has composition, ontology edition, active packet revisions and read snapshot, and yields detached term records/graph access. Result contains ordered candidates, scores, supporting/contradicting evidence, ambiguity and incomplete/timeout flags. It has **no provider identity, source owner, publication status or reviewer**. Registry adapts `TechnicalMetadata`/the normalized contract to that request after authorization; the current JSON-shape extraction is a temporary adapter in Integration/Registry and is removed only after parity. `SemanticMappingManifest` stays in Integration for historical serialization; extract only reusable selector/target/evidence values. Engine's index gets the authorized pinned view rather than `ImportStorage`; its algorithm and ranking remain unchanged. `EnglishCatalogAssessment` becomes a Registry wrapper over the Engine result and Registry admission rules; Server explicitly constructs it. No ServiceLoader provider or literal implementation-name selection remains.

```java
// Sketch; names and field sets are design commitments, not source changes.
record MatchTarget(Selector selector, TargetKind kind, LocalEvidence local,
                   ContextEvidence context, StructuralEvidence structure) {}
record VocabularyPin(String composition, String ontologyEdition, UUID evaluationSnapshot,
                     Map<String,String> activeSemanticRevisions) {}
interface VocabularyView { VocabularyPin pin(); void visitTerms(Consumer<TermEvidence> consumer); }
record MatchResult(List<Candidate> candidates, boolean ambiguous,
                   boolean contradictory, boolean incomplete, String limitation) {}
MatchResult match(List<MatchTarget> targets, VocabularyView authorizedVocabulary,
                  long deadlineNanos);
```

The source's matcher limits remain: `DeterministicMatching.evaluate` currently admits one to six selectors per call and uses a 30-second deadline; `TechnicalMetadata` caps 128 operations; index caps 100,000 names and 64 words per term; `MatchingEvidence` examines at most 32 properties and eight tags; candidate retrieval caps large hit sets (2,048) and records incompleteness. AR.2 must inventory any further selector and deadline limits in `MappingTarget` and callers and preserve their exact effects. Required target coverage is checked **before** accepting qualification: enumerate every mandatory operation/slot/semantic target in the normalized contract, batch within the existing deadline or return `incomplete`/private triage; never silently take only a leading subset. A timeout, saturated posting or unexamined required target cannot be a successful complete result. Do not raise limits just to obtain a pass.

The generic rules are lexical tokenization, type compatibility, graph relationships, score/ambiguity and bounded retrieval. Vocabulary conventions are RDFS/SKOS/OWL labels, SKOS broader, IOF natural-language definition/synonym/acronym, OMG Commons synonym/acronym/abbreviation and the enterprise vocabulary graph prefix. Edition accommodations include the exact IOF supply-chain `versionIRI` and `isDefinedBy` check; historical quality rules include derived initials, qualified suffixes, language/admission filters and the special hidden-label behavior. Freeze these constants and decisions in AR.2 fixtures. Later, migrate only proven vocabulary-specific conventions to versioned, governed ontology metadata/configuration, one bounded family at a time, with parity or an explicit behavior decision; no generic rules engine.

Engine tests receive detached vocabulary and target fixtures, no Persistence or Integration test dependency. Split current `EnglishCatalogAssessmentTest` and `EnterpriseMatchingIndexTest` as in section 8's corrected rows. Protocol normalization assertions remain in Integration; Registry tests cover grant filtering/catalog admission; Persistence tests cover pinned TDB2 vocabulary projection; Server/integration tests cover the actual cross-component chain. Retain all relevant existing assertions or equivalent fixture-based cases. AR.2 gate compares exact candidate ordering, scores, evidence, ambiguity, contradiction, bounded limitations and outcomes with retained English-3 fixtures and the historical comparison evidence, while separately checking unauthorized vocabulary exclusion and multi-edition isolation. Historical test results establish expected behavior, not a fresh pass. **Closure:** design closed; AR.2 must freeze fixture inputs and run parity before deleting the old adapter.

### 16.4 One normalized technical contract (AR-F04)

**Concern and evidence.** `TechnicalMetadata` contains a description, operation list, schema citations and optional `contractJson`; it does not express full slot semantics. `A2aCardAdapter` emits `MISSING_STRUCTURED_CONTRACT`; `McpCatalogAdapter` distinguishes missing from unsupported output schema. Historical `OpenApiPublicationPacket` conversion contained reusable packet/slot/provenance mechanics but depended on deleted manual workflow rows.

Use one immutable `NormalizedTechnicalContract` value in Integration with an origin discriminator, source provenance and exact document digest; logical operation/capability identity; source-local technical contract identity and immutable revision; description and invocation binding; ordered input/output positions with direction, requiredness, cardinality, type/format, supported structural constraints, source selector, semantic context and schema dialect; diagnostics and explicit completeness state. Reuse the universal metamodel's Capability, Offering, Interface, Contract, Parameter/position and revision concepts when converting to RDF; this value is private technical evidence, not a second semantic model or canonical identity. A native declaration follows the same shape. A schema citation without parsed structure remains `UNKNOWN`, never a complete slot. Preserve origin-specific transport facts (OpenAPI method/path/status, MCP tool name and schema, A2A skill/interface/security, Native binding) as bounded source attributes under the common operation.

```text
Native: operation transfer, local binding, declared required accountId:string,
        declared output receiptId:string → complete if authenticated declaration validates.
OpenAPI: POST /transfer, requestBody schema accountId, 200 response receiptId
         → two positions with source JSON pointers and OpenAPI dialect.
MCP: tool transfer, inputSchema accountId, outputSchema receiptId
     → same positions; missing outputSchema remains private.
A2A: skill transfer + structured provider-supplied input/output contract
     bound to exact Agent Card digest/revision → same positions.
```

For all origins, minimum evidence is authenticated source/provenance, stable source-local operation identity, exact revision/digest, valid invocation binding and a complete account of required input/output positions (including explicit emptiness). Mandatory semantic targets are the abstract capability, offering/operation, each required input/output position and any type/relationship needed to disambiguate its meaning; optional positions still require technical representation and semantic association when their meaning affects qualification. A position marked optional is **present** with `required=false`; an intentionally empty direction is an explicit validated zero-position declaration; unknown means the source supplies no reliable assertion; a missing required schema is absent evidence under that protocol; unsupported means supplied syntax cannot be safely normalized. Unknown/missing/unsupported required semantics, contradictory structure, unresolved references, ambiguity or incomplete bounded evaluation yield private Exception Triage. A high matcher score cannot fill a schema gap.

Native requires an explicit validated technical declaration, including explicit zero inputs/outputs if legitimate for its invocation semantics. OpenAPI may have no request body for a genuine zero-input operation, or an explicitly no-content response for zero output; status/media alternatives and required fields must be covered, and unresolved `$ref`/unsupported dialects triage. MCP tool input schema is required; output schema is required for public tool publication under the approved rule, even if a tool's implementation ordinarily returns no data—an explicit validated empty output schema may establish emptiness where protocol semantics support it. A2A Agent Card skill name/description/media types alone never establish structured input/output; a provider supplies an authenticated, independently revision-bound structured contract for the exact card/skill, through the private registration/backend boundary. Missing required evidence triages. No parser fabricates fields from prose.

MCP owner supplementation preserves the acquired document and receipt, records a separately attributable exact-source-digest and tool-revision-bound assertion, validates it under live owner authority, and automatically requalifies. It is not a public manual schema API; the approved future Studio/backend private boundary may supply it. The original source and supplement remain independently inspectable. Recover only the historical conversion mechanisms needed to map qualified positions/provenance into the existing RDF metamodel, with deterministic packet bytes and stable/revision identity separation. No Import Workspace or manual publication orchestration returns. **Closure:** design closed; AR.3 must qualify fixtures for four origins, empty/optional/unknown/missing/unsupported cases and immutable evidence before AR.7 uses the contract.

### 16.5 Confirmation validity versus global head (AR-F05)

**Concern and evidence.** `Tdb2KnowledgeStore.visitMatchingVocabulary` returns the current enterprise snapshot with the vocabulary visit. That snapshot is essential to a consistent evaluation, but the current AR.1 prose treated its identity as a perpetual confirmation pin. `EnterpriseKnowledgeStore.canonicalImpact` and immutable active membership supply bounded impact primitives; they do not prove that an unchanged selected revision is still unambiguous after a new competing term appears.

Separate: (1) evaluate against one consistent authorized ontology/catalog snapshot, retaining its ID as immutable evidence; (2) compare current head and authorization in the final writer transaction; (3) determine substantive validity by comparing the confirmed association's exact dependencies and by reevaluating candidate competition within its approved scope when relevant catalog changes occur. A confirmation identity includes logical provider, exact technical contract revision, source digest and supplements, complete target-to-canonical association, canonical IRIs and semantic revisions, ontology edition/composition, applicable policy versions, reviewer subject/authorization evidence, provider/source ownership and impact scope. It is never inferred from an instance lease. Store a digest of the complete qualified association and dependency pins with the immutable human decision. Reuse an existing canonical dependency/impact query plus a bounded reevaluation of affected targets; do not build a generic dependency framework. An inability to determine impact or finish reevaluation fails closed to private requalification.

| Change/event | Action for existing confirmation and discovery eligibility |
| --- | --- |
| Identical provider restart or added instance, same logical provider/contract/source | Reuse after live ownership, policy and dependency checks; update lease independently. |
| Unrelated global head change, proven no affected dependency or competing candidate in relevant scope | No new human decision; publication transaction still compares current head. |
| Catalog change potentially intersects target vocabulary, but bounded impact is undecided | Automatic impact assessment; exclude affected offering temporarily until it finishes. |
| Referenced semantic revision or canonical resolution changes | Automatic requalification; exclude old eligibility; renewed confirmation if association or meaning pins change. |
| Ontology edition/composition changes | Requalify; renewed confirmation if semantic basis changes; no cross-edition reuse by ID alone. |
| New competing concept creates ambiguity or changes candidate decision | Exclude and triage/requalify; renewed independent confirmation only after a complete, unambiguous changed association is proposed. |
| Policy changes affecting the association, source or qualification | Recheck and requalify; renew confirmation when the reviewed basis changes. |
| Reviewer authorization revoked | Invalidate the affected confirmation under current policy, exclude eligibility pending fresh independent review; historical decision remains. |
| Provider/source ownership revoked or transferred | Exclude immediately; requalify under new authority and renew confirmation if identity/ownership basis changes. |
| Concurrent unrelated publication advances head | Retry compare-and-set with fresh impact check; never reuse stale expected head blindly. |

No action is allowed only with positive evidence of irrelevance, not merely a different namespace label or unchanged selected term. Automatic requalification can preserve the human decision only when the exact association, semantic basis and reviewer authority remain substantively valid under current policy; a newly qualified different association requires renewed human confirmation. The original evaluation snapshot never changes. **Closure:** design closed; AR.7 must test restart, multi-instance, competing candidate, policy/ownership/reviewer revocation and concurrent heads; AR.8 must qualify recovery and domain/edition isolation.

### 16.6 Authorized enterprise uniqueness (AR-F06)

**Concern and evidence.** The current `InstalledConceptIndex` accepts an `authorizedEnterpriseIri` predicate, and `EnglishCatalogAssessment` limits vocabulary to the actor's authorized namespace. This is correct for provider association and consumer discovery but cannot prove enterprise novelty when another namespace is restricted.

Reuse **the same Engine matcher and catalog** for a separate, explicitly granted stewardship uniqueness evaluation. Registry requests a bounded projection through a trusted application/stewardship principal with installation/domain and approved uniqueness scope; the grant is configured independently of provider declarations and audited with purpose, actor, scope, revision and outcome. This authority never flows back to the provider's discovery or association view. Registry returns only a generic private outcome: `REUSE_AUTHORIZED`, `STEWARDSHIP_REQUIRED`, or `INCOMPLETE`; no restricted identity, label, description, score, candidate count or existence bit reaches a provider response or timing-sensitive public endpoint. A restricted equivalent therefore routes to private stewardship, where an authorized steward decides canonical reuse without disclosing protected terms. Provider-facing response is indistinguishable from other unresolved cases. A same-label but semantically different concept needs relationship/definition review, not label deduplication. No supported candidate is **not proof** of novelty: a steward may approve a new stable canonical ID only after scope-complete uniqueness evidence and policy checks. Incomplete comparison remains private. Two concurrent equivalent proposals serialize under expected-head publication and one canonical decision; the loser requalifies/reuses the winner after a fresh authorized check. Several providers can point separate CapabilityOfferings to one abstract Capability canonical revision. The trusted principal has no automatic publication or reviewer power. **Closure:** design closed; AR.7 must verify non-disclosure including error shape, response timing bounds, cross-namespace cases, concurrent proposals and steward audit.

### 16.7 Durable confirmation and publication (AR-F07)

**Concern and evidence.** `SemanticRegistry.execute` routes approval through application publication, while `RegistryJournal.approve` and `publishApproved` are separate persisted operations. Current `Tdb2KnowledgeStore` has one journal, writer transaction and membership owner. Treating a successful reviewer action as proof that publication completed would strand or duplicate work after interruption.

The smallest durable representation is immutable private technical/evaluation evidence, an exact confirmation journal record, and a publication receipt plus active membership in the existing store. `Pending Confirmation` is a query over a complete qualified revision without a valid confirmation. `Pending governed publication` is a valid durable confirmation with no matching committed publication receipt. `Exception Triage` is private failed/incomplete qualification; invalidated/withdrawn eligibility is reflected by membership and immutable decision history. These are conceptual views, not separate state machines or queues.

```text
private revision → semantic association → complete qualification
  → Pending Confirmation → durable independent confirmation
  → Pending governed publication → atomic publication receipt + membership
  → published eligibility (subject to live policy/lease/discovery visibility)
Any failed, stale, withdrawn or incomplete branch → private triage or excluded eligibility.
```

`RegistryJournal.approve` (or its narrowly extended exact-association equivalent) commits confirmation and its evidence first, under current reviewer authorization and independence from the provider, submitting actor and asserting owner. A successful confirmation transaction does **not** claim publication. The application publisher then uses its own narrowly scoped authority. In one final `Tdb2KnowledgeStore` writer transaction it checks current provider/source/reviewer/publisher authority, exact technical revision and source receipt, confirmation digest and substantive validity, qualification completeness, ontology/catalog impact, uniqueness, expected head and canonical dependencies. It writes any immutable packet, complete active membership and publication journal receipt atomically; denial rolls back all three. Publication retry identity is logical provider + technical revision + association digest + confirmation ID + packet digest (scoped to installation). Exact replay returns the prior receipt; same key/different content conflicts. Immutable evidence and historical decisions are never overwritten.

On startup and on a registration/confirmation request, bounded reconciliation scans durable confirmations lacking a corresponding publication receipt and attempts the same idempotent final transaction. A crash before confirmation commit leaves Pending Confirmation; a crash afterward preserves Pending Publication; a crash during publication rolls back or commits both membership and receipt; a crash after commit returns the exact receipt on retry. If current dependencies changed, reconciliation excludes/triages and requalifies instead of publishing stale evidence. Simultaneous registrations use source/revision identity and expected-head compare-and-set; conflicting winner causes bounded reread/impact reassessment, never a blind second commit. No broker, scheduler or workflow engine is required. Explicit withdrawal atomically removes eligibility and records its reason while retaining history. Existing automatic bootstrap approval for minimal administrative application declarations is isolated by packet type and authorization path; it cannot approve business capability associations or bypass first-publication independent human confirmation. No alternative listener or storage call can publish directly. **Closure:** design closed; AR.7 must fault-inject every interruption boundary and test exact replay, concurrent publishers, revocation and restart; AR.8 requires Full Qualification.

### 16.8 Reconciled decisions and delivery gates

**Maintainer-approved AR.2 clarification (2026-12-09):** [ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md) records approval of AR-D01–AR-D08 and authorization of AR.2 only. The inventory row above corrects the earlier unconditional `MappingTarget` move: Integration retains technical path interpretation; Engine owns neutral target identity and category. `MatchingEvidence.Technical` likewise needs adapter extraction before reuse. Engine results must retain each target's ordered candidates, exact editions/revisions, scores, outcome, reason, evidence and bounded-search diagnostics. Intermediate Maven dependency directions require checks; `Integration → Registry` and `Registry → Integration` must never coexist. `IntegrationProfile.java` was removed in AR.0.1 and is not retained production work for AR.3. Existing intentional transaction reentrancy is a preservation constraint, distinct from unsafe nested transaction calls; AR.2 does not change transaction management. These corrections do not revise the historical AR.1 NOT PASS or AR.1.1 design-level technical acceptance evidence below.

**AR.3 execution update (2026-12-09):** The maintainer later accepted AR.2 with the two recorded historical physical index exceptions after independently reviewing `c37051525ef6f9e898823fc77e9fb3fd070a97d7`. This supersedes the earlier AR.2-only authorization statement for execution. AR.3 Integration Boundary is now authorized under [ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md); AR.4, AR.7 and Step 24 are not. Preserve the earlier qualification findings and follow the [AR.3 qualification record](ar-3-integration-boundary-qualification.md) for implementation evidence.

**AR.4 execution update (2026-12-10):** The maintainer accepts AR.3 commit `c830ce4a572370be3b5499da91fe9268303fc440` and its qualification evidence with the historical physical index exception. AR.4 Registry Consolidation is authorized under ADR 0032 and section 16. The additional AR.7.1 Test Suite Reengineering & Qualification Efficiency phase follows AR.7 and precedes AR.8; implementation requires separate authorization. Earlier findings remain historical evidence. AR.5 and later phases, including Step 24, are not authorized by this update.

**AR.5 execution update (2026-12-10):** The maintainer accepts AR.4 commit `3241a70bc89a26eba64690d5bd748eaa70d556f8`, its qualification report and independent static architecture review. **AR.4 — ACCEPTED.** The documented compatibility limitations remain; listener assembly concerns belong to AR.6. AR.5 Persistence Internal Refactoring is authorized under AR-D04 and ADR 0032 with Full Qualification. AR.6, AR.7, AR.7.1 and Step 24 remain unauthorized. This update supersedes earlier phase authorization statements for execution without changing their historical evidence.

| Decision | Active AR.1.1 technical recommendation; maintainer approval still required |
| --- | --- |
| AR-D01 | Nine Java libraries as listed in section 5, plus unchanged ontology reactor; count is a preference, boundaries are binding. |
| AR-D02 | One English-3 in Engine with detached neutral inputs and pinned authorized vocabulary supplied by Registry. |
| AR-D03 | Persistence owns storage interfaces and values; Registry consumes; Server wires; no new shared Maven module or Registry-owned implemented port. |
| AR-D04 | One TDB2 dataset/transaction coordinator; internal extraction only with same transaction context and unchanged persistent formats. |
| AR-D05 | Retain JDK HTTP and Jetty for initial Server; decide possible consolidation separately in AR.6 from measured benefit and equivalent security qualification. |
| AR-D06 | General Server owns composition and listeners; compatibility entry points/facades are temporary with explicit consumer migration and removal gate. |
| AR-D07 | One four-origin lifecycle; first complete business association needs independent durable human confirmation, then automatic idempotent publication; substantive validity is distinct from global snapshot identity. |
| AR-D08 | Recover RDF conversion, slot/provenance and deterministic packet mechanics only; do not revive manual workflow or duplicate semantic model. |

| Phase | Necessary input and transitional constraint | Acceptance and qualification level for future authorized work |
| --- | --- | --- |
| AR.2 | Frozen English-3 fixtures, neutral selector/vocabulary/result values; keep old adapter only until parity | Exact decision/evidence/bounds parity, no Engine application imports; Standard plus semantic checks. |
| AR.3 | AR.2 values, four-origin completeness rules; move acquisition authority before removing Integration→Persistence | Secure acquisition, bytes/digest/replay, protocol normalization and private triage fixtures; Standard, escalating for security/persistence changes. |
| AR.4 | AR.3 contract, Persistence-owned interface injection | Consolidated application use cases, no casts or ServiceLoader selection, package gate and compatibility; Standard. |
| AR.5 | Stable AR.4 store calls; one dataset/transaction and unchanged on-disk format | Atomicity, locking, restart, recovery and historical compatibility; Full Qualification for persistence-critical refactor. |
| AR.6 | Stable Registry APIs and one store construction route; retain two HTTP implementations | Single composition root, packaged REST/MCP security, shutdown and independent consumers; Full Qualification for server-critical migration. |
| AR.7 | All prior boundaries plus approved confirmation/uniqueness policy | Four-origin complete lifecycle, independent review, non-disclosure, fault/retry/impact cases; Full Qualification. |
| AR.7.1 | Accepted AR.7 and separate maintainer authorization | Consolidate redundant tests and fixtures and measure efficiency while preserving meaningful qualification coverage. |
| AR.8 | Integrated AR.7 implementation, AR.7.1 closure and repaired findings | Fresh complete reactor, semantic, packaged, security, restart/recovery, dependency/license and independent review evidence; Full Qualification. |
| AR.9 | Accepted AR.8 evidence and explicit maintainer direction | Replacement roadmap proposal for separate approval; documentation Incremental check. |

All intermediate compile graphs follow section 16.1's topological order; a compatibility facade delegates only to lower layers. No phase may carry an unresolved reversed port edge into the next phase. Exact class/package signatures and public compatibility adjustments are phase-specific only where they cannot change the approved ownership or transaction design. AR.6 may remove old facades after consumer migration; no indefinite historical alias is required. The known implementation risks are neutral evidence extraction without ranking drift, complete schema conversion without invented facts, cross-namespace uniqueness non-disclosure, large-store bounded impact checks, one-writer callback reentrancy, on-disk backward compatibility and packaged consumer migration. These are qualification risks, not open architectural contradictions.

**Finding closure register.** AR-F01: design closed (Persistence-owned ports and acyclic graph). AR-F02: design closed (Registry acquisition authority, Integration technical boundary). AR-F03: design closed (neutral Engine matcher and parity gate). AR-F04: design closed (one normalized model and four-origin completeness). AR-F05: design closed (substantive validity distinct from snapshot/CAS). AR-F06: design closed (authorized stewardship uniqueness without provider disclosure). AR-F07: design closed (durable confirmation, atomic publication and reconciliation). Each finding's original concern, source evidence, affected components, prerequisites and future qualification appear in its section above. Design closure is not implementation verification.

**Verification record for this documentation change:** Incremental document review and source/POM cross-check are the applicable checks; no executable code or supported implementation contract changed. Full Java reactor and runtime qualification are `NOT_APPLICABLE` to this documentation-only task and remain future phase gates. The external seven findings are review inputs; they do not independently certify this revised design. Additional independent architectural review was unavailable in this single-agent task; this document receives author self-review only. The maintainer must approve AR-D01–AR-D08, the normalized completeness and confirmation/uniqueness policy, and authorize each phase separately. No ADR is accepted and no implementation is authorized here.

**Final AR.1.1 technical disposition: PASS — READY FOR MAINTAINER ARCHITECTURAL APPROVAL.** The proposed architecture resolves the seven identified contradictions at design level, with nine Java libraries and no target or intermediate Maven cycle. This technical recommendation does not resume Step 24, authorize AR.2, or change the historical AR.1 NOT PASS result.

**AR.6 execution update (2026-12-10):** The maintainer accepts AR.5 commit `60d0e0988b25a77d8f309109ca335962fb8e4bdd` with an exception for the unavailable original Step 18.3 artifacts. The five retained AR.4 fixtures in `C:\Users\fazzini\karabakom-compatibility\ar5-from-ar4-3241a70` are the current historical compatibility reference, with their provenance and integrity manifest retained. The original Step 18.3 check remains NOT_RUN; future persisted-data compatibility is not waived. AR.6 Unified Server is authorized under AR-D05, AR-D06 and the section 16 dependency and ownership rules. AR.7 and AR.7.1 remain unauthorized.

**AR.7 execution update (2026-12-10):** The maintainer accepts AR.6 commit `0e43f5801050514f0d4bd1cb3dbf71d0607b7fdd`, its qualification evidence and independent static review. **AR.6 — ACCEPTED WITH DOCUMENTED RESIDUAL LIMITATION.** The historical MCP empty response remains unexplained and exceptional shutdown recovery remains limited. AR.7 Unified Registration Lifecycle is authorized under sections 16.4–16.7 and ADR 0032. AR.7.1, AR.8, AR.9 and Step 24 remain unauthorized.

**AR.7 qualification-order update (2026-12-11):** The maintainer revised the active sequence to AR.7 functional and performance completion with focused qualification, AR.7.1 Test Suite Reengineering and Coverage Preservation, AR.7.2 AR.7 Full Qualification and independent critical-change review, AR.8 Integrated Architecture Qualification, and AR.9 Replacement Roadmap. AR.7 remains IN PROGRESS until AR.7.2 passes. AR.7.1 may begin after acceptance of the functional and performance implementation checkpoint; this does not authorize implementation of AR.7.1 now. AR.7.1 eliminates redundant tests, consolidates fixtures, parameterizes equivalent four-origin scenarios, reduces repeated Jena/TDB2/Server initialization, and parallelizes independent tests where safe. It preserves semantic, functional, security, governance and recovery coverage and requirement-to-test traceability, and measures execution time and resource consumption before and after without an arbitrary target test count. Earlier assessment and qualification statements remain historical evidence.
