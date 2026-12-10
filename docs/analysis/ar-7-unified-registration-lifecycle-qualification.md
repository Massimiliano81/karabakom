# AR.7 Unified Registration Lifecycle qualification

## Status and accepted baseline

**Implementation in progress; no AR.7 acceptance recommendation yet.** The maintainer accepted AR.6 at `0e43f5801050514f0d4bd1cb3dbf71d0607b7fdd` with its documented MCP empty-response and exceptional shutdown recovery limitations. Its current reactor reference is nine Java libraries, 23 projects, 964 distinct passing tests and 73 Surefire suites. These are historical AR.6 results, not AR.7 qualification.

## Production inventory before lifecycle implementation

| Requirement | Existing mechanism | AR.7 gap |
| --- | --- | --- |
| Authenticated registration | Server's `RegistrationHttp` dispatches to `RegistrationService`; `ResourceServer` verifies provider identity and ownership. `RegistrationInbox` retains immutable packets; `RegistryJournal` records decisions. | `RegistrationService.submit` admits complete RDF descriptions, not provider startup technical evidence through the common normalized contract. |
| Exact technical acquisition | Registry's `AuthorizedAcquisition` binds approved source assignments, live grants, original evidence and receipt to Persistence's `ImportStorage`. AR.3 also qualified retained-packet Native conversion through `SemanticRegistry.nativeTechnical`, including exact binding identity and revision preservation. | These private acquisition paths are not yet unified provider startup registration endpoints. |
| Four-origin normalization | AR.3 qualified Integration's `NormalizedTechnicalContract` and protocol adapters for Native, REST/OpenAPI, MCP and A2A, distinguishing complete, missing, unknown, unsupported and contradictory structure. | No common automatic downstream semantic association or application lifecycle is wired to the normalized contracts. |
| Supplements | AR.3 qualified authenticated A2A structured supplementation and multi-skill reconstruction through `AuthorizedAcquisition.supplementedCard`, with separately attributable, source-bound evidence and duplicate skill rejection. | Automatic requalification and private correction entry points are incomplete. |
| Matching | Registry's `EnglishCatalogAssessment` is the existing catalog admission assessment adapter; it calls the Engine-owned `InstalledConceptIndex` and `DeterministicMatching` against a snapshot-pinned authorized vocabulary and preserves candidate evidence. | Catalog admission is not a complete provider-contract association. No complete target-by-target association of a normalized provider contract is wired into registration. |
| Canonical catalog | `EnterpriseSemanticCatalog` maintains definitions, canonical resolutions, stewardship decisions and expected-head writes; `EnterpriseKnowledgeStore.canonicalImpact` exposes dependency impact. | Provider capability reuse, restricted-scope uniqueness evaluation and concurrent proposal handling are not integrated into one lifecycle. |
| Review and publication | `SemanticRegistry.execute` uses `RegistryJournal.approve` for an interactive human and invokes `publishApproved` under separate application publisher authority. Persistence owns the writer transaction and membership. | Current approval is over a retained RDF packet. It does not bind the required complete technical-to-canonical association, and durable confirmation reconciliation is absent. |
| Discovery and availability | `DiscoveryService` projects governed published membership under current grants; `RuntimeRegistry` keeps instance leases separate from semantic descriptions. | It must consume the new confirmation validity and publication eligibility checks before the four-origin lifecycle can claim safety. |

Manual Import Workspace and ordinary manual mapping/publication implementations removed in earlier phases must not be restored. The existing administrative bootstrap remains narrowly scoped and cannot confirm business associations.

## Implementation checkpoints

| Checkpoint | State | Required remaining result |
| --- | --- | --- |
| A. Unified automatic registration | NOT_RUN | Authenticated four-origin startup, immutable revision and automatic assessment. |
| B. Semantic association | IN_PROGRESS | For Native contracts, `MatchingSelectorAdapter.inputs` now obtains meaningful names, descriptions and property observations from Integration's existing selector extractor. `EnglishCatalogAssessment.assessTechnical` uses those observations with English-3 and retains the normalized contract with its requiredness, cardinality, selectors and constraints. Nested schema/property target coverage, canonical association, production registration wiring and durable evidence remain. Other origins fail closed at this new extraction entry point until their target enumeration is connected. |
| C. Canonical uniqueness | NOT_RUN | Reuse, restricted stewardship, non-disclosure and serialized concurrent decisions. |
| D. Qualification and private views | NOT_RUN | Durable Pending Confirmation and Exception Triage projections with correction replay. |
| E. Independent confirmation | NOT_RUN | Exact complete-association human confirmation with live independence checks. |
| F. Governed publication | NOT_RUN | Atomic exact-idempotent packet, membership and receipt after current checks. |
| G. Restart and reconciliation | NOT_RUN | Substantive dependency validity and bounded recovery across interruption points. |
| H. Discovery integration | NOT_RUN | Only live eligible published capabilities across all origins. |

## Qualification accounting

| Check | State | Evidence |
| --- | --- | --- |
| AR.6 reference | REUSED | Accepted AR.6 qualification report; its limitations remain. |
| AR-F21 direct Server dependency | PASS | Focused Temurin 27 `mvn -o -B -pl libraries/karabakom-server -am -DskipTests verify`, including Server dependency convergence, and 28 selected Server tests with zero failures, errors or skips. Engine was already in Server's runtime closure through Registry; the direct declaration adds no artifact. This is AR.6 closure, not AR.7 qualification. |
| Native evidence correction | PASS | Temurin 27 focused `EnglishCatalogAssessmentTest` and Server `RegistryTest#retainedSdkNativeDeclarationProducesAuthorizedTechnicalContract`. The latter uses an actual SDK-authored retained Native declaration and verifies that the binding revision remains technical identity while the semantic observation is `lookup`, with input/output property targets. The former verifies retained normalized structural facts. These checks do not establish canonical association or lifecycle state. |
| Four-origin lifecycle and semantic qualification | NOT_RUN | No completed production lifecycle to exercise. |
| Full AR.7 reactor, packaged clients and independent review | NOT_RUN | Required after implementation and focused corrections. |

The requested four-origin behavior, canonical reuse, substantive confirmation validity, publication and recovery invariants, obsolete-path constraints and Full Qualification are **not established**. Definitive recommendation: **do not accept AR.7 at this checkpoint**.
