# Step 24.8.2 governed A2A publication acceptance

**Final Standard disposition: PASS for maintainer review.** This section records the implementation after the maintainer resolved A2A01–A2A06. The rejected converter assessment is retained below as historical evidence; its NOT_RUN recommendation no longer describes the current implementation.

## Accepted predecessor and approved decisions

Step 24.8.1.1 remains **CONDITIONALLY ACCEPTED**: Gates A–H are accepted within their documented scope; genuine physical storage failure and supported recovery are **DEFERRED — NOT_RUN** to Step 27 and mandatory before the first public release. The accepted predecessor baseline is 956 distinct passing identities across 26 Maven projects, with zero failures, errors or skips, and 55 verified external runtime dependencies. The reconstructed 890-identity comparison, mixed-store compatibility and independent read-only review retain their documented limits. No persistence qualification campaign was repeated.

The maintainer approved A2A01 reuse of owner supplementation, A2A02 explicit owner-declared request/response field correspondences, A2A03 separation of acquired and supplied provenance, A2A04 declared and independently approved rather than remotely verified behavior, A2A05 private incompleteness, and A2A06 reuse of the existing architecture. A later bounded approval allowed one nonsecret acquired security metadata property in the interface metamodel. Optional source-URL receipt retention was also authorized, but the reviewed source/revision/receipt-digest/original-byte chain made a receipt-format change unnecessary for this increment.

## Implemented governed workflow

An authorized owner acquires one public A2A 1.0.1 Agent Card by the existing peer-bound metadata GET. The immutable receipt and original bytes remain separate from the normalized private draft. The owner selects one exact skill and JSON-RPC 1.0 interface, supplies an input and output schema and explicit JSON Pointer correspondences through the reused private `OutputSupplement`, and makes a fresh English-3 semantic assertion. The supplement pins source, acquired revision/content, composition, skill, interface and owner identity. It neither edits the original Card nor turns the skill ID into an invocation parameter.

The supported owner-declared interaction is JSON-RPC `SendMessage` with one required string input at `/params/message/parts/0/data/<field>` and one required string output at `/result/message/parts/0/data/<field>`. Both effective media-mode lists must include `application/json`. The selected endpoint is taken from the acquired interface. The declaration is structurally checked against both schemas; unsupported or ambiguous locations fail closed. Only bounded acquired HTTP bearer definitions containing only the `scheme` field, requirements with empty `list` scopes, and anonymous alternatives can be represented. Other security schemes, scope declarations, non-JSON modes and richer interactions remain private and non-publishable. The bounded `kif:securityMetadata` value encodes applicable requirements and referenced scheme definitions from the acquired Card, not credentials or an owner assertion.

The security requirement parser follows the [A2A 1.0.1 `SecurityRequirement.schemes` and `StringList.list` definitions](https://a2a-protocol.org/v1.0.1/definitions/). The rejected nonstandard flat requirement fixture was corrected; no historical report was rewritten.

The existing immutable publication intent binds provider, assigned agent, source and revision, selected skill and interface, owner supplement and its fingerprint, semantic assertions, registration and approvals. Registration validation, independent review, explicit publication and atomic withdrawal reuse the OpenAPI/MCP path and GP01–GP13.1 controls. The reviewer evidence boundary returns the exact retained Card bytes, receipt/digest and the separate declaration to an authorized independent reviewer. Changed valid supplementation yields a different intent; mixed old/new assertions are rejected. Historical publication replay after withdrawal does not restore membership.

Published A2A bindings use the universal registry and existing REST/MCP discovery. They expose semantic identity, required scalar slots, JSON media types, selected operation and skill, advertised display name, HTTPS JSON-RPC endpoint, owner-declared field pointers, acquired bounded security metadata and `PUBLISHED_DECLARATION_UNVERIFIED`. The full JSON Schema supplement remains authorized review evidence, not a public schema download. The interaction specification's artifact location follows the established service-endpoint convention; it is neither the Card nor declaration retrieval URL. Acquired advertised identity is distinct from assigned provider ownership. Discovery does not invoke an agent, attest remote conformance or create a runtime lease.

## Qualification matrix

| Requirement | State | Evidence |
| --- | --- | --- |
| Private acquisition, exact revision and original evidence | PASS focused | Three-sector workflow and authorized reviewer byte comparison; one metadata GET, no agent request. |
| Missing/inconsistent supplement and semantic ambiguity | PASS focused | Missing contract stays private; bad schema pointers, interface and revision reject; English-3 returns explicit ambiguous decisions. |
| Owner/reviewer authorization and immutable intent | PASS focused | Cross-owner supplement and owner self-review reject; changed valid supplement produces distinct intent and mixed assertions reject. |
| Independent publication, discovery, withdrawal and replay | PASS focused | Banking, Insurance and Manufacturing workflow tests; no runtime lease. |
| Acquired security metadata | PASS focused | Bounded bearer declaration survives graph validation and authorized discovery; unsupported mode/scheme fails closed. |
| Complete Java 27 Standard reactor and exact inventory | PASS | Final-source `mvn -o -B -q clean verify` exited zero: 26 projects, 67 XML suites, 961 cases and distinct identities, no duplicates, failures, errors or skips. Exact prior 956 identities preserved, plus five A2A identities. |
| Authenticated packaged REST/MCP discovery | PASS | Final packaged three-sector A2A run passed publication, REST/MCP parity, withdrawal and historical replay; all six measured searches were below 2,000 ms. Representative packaged MCP Banking and OpenAPI Insurance parity also passed. |
| Consolidated independent review | PASS as review execution | Independent read-only reviewer found no remaining material implementation blocker after the A2A 1.0.1 security-shape correction, ontology/SHACL projection and fixture updates. The reviewer did not independently execute tests. |

The configured discovery deadline remains 2,000 ms; observed 2,000–4,000 ms is a non-blocking warning, and above 4,000 ms fails. No deadline hardening was undertaken. Existing OpenAPI, MCP and native workflows remain in the full-reactor compatibility scope. Step 24.8.3 Full Qualification requires separate authorization; Step 27 retains physical failure/recovery. No new module, external dependency, registry, lifecycle state, public management API or persistence format was added.

The representative final-artifact compatibility commands also exited zero: packaged MCP Banking (`%TEMP%/kb2482-mcp-compat-final.log`, SHA-256 `c5e349aae40d113f4678290d15fa0f5f906073cea1ed3d8ab6cd4a3ec1c5a55a`) and packaged OpenAPI Insurance (`%TEMP%/kb2482-openapi-compat-final.log`, SHA-256 `48dc8cfbd0161d64e86e3939d565a3347d5791de11ff747de76705a3f88160be`). The final clean reactor covers native registration and all existing Java workflow identities. The earlier packaged-driver attempt with a different Python installation stopped at import because `jsonschema` was absent; it ran no Java/product check and is not acceptance evidence. The corrected installed-Python run is the PASS evidence above.

## Packaged authenticated discovery

`tests/packaging/discovery/import_publication_parity.py --source-type a2a` exited zero on the Java 27 reactor artifacts with the installed Python 3.14/jsonschema 4.26.0 harness. Log: `%TEMP%/kb2482-a2a-packaged-final.log`, SHA-256 `6716824452157faecf7acd70a132ac83383fcf3d58ddcd3fb85b4dc79491dec5`. The harness acquired the Card by one metadata GET, retained and compared original bytes and receipt digest, submitted independently reviewed registrations, queried the packaged authenticated HTTPS REST and MCP discovery surfaces, checked declared pointers and acquired bearer metadata, withdrew membership, and confirmed historical publish replay did not restore discovery. It sent no external agent execution request.

| Sector | REST search | MCP search | Published / withdrawn / replay outcome |
| --- | ---: | ---: | --- |
| Banking | 46.471 ms | 46.035 ms | PASS / removed / not restored |
| Insurance | 46.435 ms | 39.965 ms | PASS / removed / not restored |
| Manufacturing | 48.834 ms | 43.134 ms | PASS / removed / not restored |

## Reactor, semantic and dependency evidence

The final Java 27 reactor log is `%TEMP%/kb2482-reactor-final.log` (SHA-256 `ee90d10e6c7dc81a7d6c9edb6f68c71d572b0caa00ee56848e9a84551ac5a204`). The exact sorted `(classname,name)` inventory is [a2a-governed-publication-test-identities.json](a2a-governed-publication-test-identities.json), SHA-256 `e25b43ddc7779c235c0d7a8867ef29bc3e839c54eb75d5eab26e434e537bf924`. It contains 961 identities in 67 XML suites, with zero duplicates, failures, errors or skips. The prior 960-identity final-source comparison snapshot is `%TEMP%/kb2482-presecurity-960-identities.json` (SHA-256 `0caf0780edf8b629f36e65e9d17ab6eca98db3c7352c519d53e2061b2944c1bb`). Exact set comparison found zero omissions and one later addition. Removing the earlier four A2A additions from that snapshot and the final five A2A additions from the current inventory yielded the same 956 predecessor identities. The five additions are `A2aCardAdapterTest.ownerDeclarationRequiresExactRevisionInterfaceAndMessagePointers`, `A2aCardAdapterTest.directMessagePublicationRequiresJsonModesAndRepresentableSecurity`, and `ImportPublicationTest.acquiredA2aSkillUsesGovernedPublication(String)[1]`, `[2]`, `[3]`.

The approved interface ontology term adds three triples to the native interface document. Positive three-sector registration and a focused interface-model shape check validate `kif:securityMetadata`; the focused negative test rejects a non-string value. The pinned interface-shape SHA-256 is `0393fbd1f41ac8ab106234975f3c0572e6df22a488b6460aef2fc9ad7dba4d38` in both active shape manifests. The changed ontology composition identities are reflected in the three current sector oracles and semantic-mapping examples; historical qualification records and frozen baselines remain unchanged. An initial focused run found a stale shape digest; correcting both active manifests resolved it. Earlier full-reactor attempts then found obsolete static triple counts (engine and setup); those assertions were updated by the exact three-triple delta, the engine suite passed, and the final clean reactor exited zero. The failed diagnostic runs are not acceptance evidence.

There is no POM or dependency-input change. The accepted 55 external runtime JARs are **REUSED** under Delta-first evidence; the final package still contains 65 runtime JARs, comprising those 55 external and ten internal artifacts. No external dependency or Maven module was added.

## Changed-file inventory

| Area | Exact affected paths |
| --- | --- |
| Production Java | `libraries/karabakom-integration/src/main/java/org/karabakom/integration/{A2aCardAdapter,SemanticMappingService,OpenApiPublicationPacket,ImportPublication}.java`; `libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/TechnicalBinding.java` |
| Semantic resources | `ontology/karabakom-ontology/src/main/resources/ontologies/metamodel/karabakom-interface.ttl`; `ontology/karabakom-ontology/src/main/resources/shapes/{karabakom-interface-shapes.ttl,validation-profiles.json}`; `ontology/edition-0.2/src/main/resources/shapes/validation-profiles.json` |
| Java qualification | `libraries/karabakom-integration/src/test/java/org/karabakom/integration/{A2aCardAdapterTest,ImportPublicationTest}.java`; `libraries/karabakom-engine/src/test/java/org/karabakom/engine/{SemanticEngineAcceptanceTest,explorer/ConceptExplorerIntegrationTest,graph/KnowledgeGraphIntegrationTest,ontology/InterfaceModelIntegrationTest,query/SparqlQueryIntegrationTest,reasoning/ReasoningIntegrationTest}.java`; `libraries/karabakom-setup/src/test/java/org/karabakom/setup/InstallationTest.java` |
| Packaged and active fixtures | `tests/packaging/discovery/{ImportPublicationSeed.java,import_publication_parity.py}`; `tests/governed-import-publication/{banking,insurance,manufacturing}/oracle.json`; `examples/semantic-mapping/{banking,insurance,manufacturing}.json` |
| Documentation and evidence | `ROADMAP.md`; `docs/adr/0029-immutable-acquisition-evidence.md`; `docs/analysis/{immutable-acquisition-evidence-reviewer-closure.md,persistence-execution-boundary-acceptance.md,a2a-governed-publication-acceptance.md,a2a-governed-publication-test-identities.json}`; `docs/design/ecosystem-standards.md`; `docs/discovery-v1.yaml`; `docs/semantic-metamodel-interface.md` |

The first four documentation files in the last row record the approved Step 24.8.1.1 conditional closure and deferral. No historical PASS, FAIL or BLOCKED report was rewritten.

## Operational limits and next gate

The bounded profile does not cover tasks, streaming, multimodal or nested schemas, OAuth/API-key/mTLS schemes, bearer definition fields beyond `scheme`, nonempty scope lists, signed or restricted cards, legacy profiles, additional transports, automatic source synchronization, endpoint probing or remote contract conformance. The consumer remains responsible for authentication and interaction with the external agent. The published status denotes an owner declaration that passed independent governance; it is not a live availability assertion. Step 24.10 owns minimum runtime availability. The full A2A qualification campaign remains **NOT_RUN** in Step 24.8.3 pending separate maintainer authorization, including broader adversarial and recovery evidence for the approved profile. Step 27 still owns genuine physical storage-failure and recovery qualification before public release.

The consolidated independent read-only reviewer found no remaining material implementation blocker or Standard gate gap after the A2A 1.0.1 security correction and metamodel validation. The reviewer independently checked the final report, current diff, 961-identity inventory and all four cited log hashes, and confirmed the three-sector packaged results and representative compatibility PASS evidence; the reviewer did not independently execute the campaigns. Final `git diff --check` passed, and all nine edited or new JSON data files parsed successfully. **Recommendation: Step 24.8.2 PASS for maintainer review within the stated Standard scope.** No remote agent behavior or unconditional persistence Full Qualification is claimed.

## Historical rejected converter assessment

The following assessment records the earlier removed implementation and remains historical evidence. Its NOT_RUN statements are not the current Step 24.8.2 disposition.

### Accepted predecessor and evidence boundary (historical)

Step 24.8.1.1 is **CONDITIONALLY ACCEPTED**. Gates A–H are accepted within their documented qualified scope. Genuine physical storage failure and supported recovery are **DEFERRED — NOT_RUN** to Step 27 Production Readiness and remain mandatory before the first public release. The accepted reactor baseline is 956 distinct passing identities across 26 Maven projects, zero failures, errors or skips, and 55 verified external runtime dependencies. The exact predecessor comparison is recorded in the [persistence acceptance matrix](persistence-execution-boundary-acceptance.md): its 890 identities were reconstructed from commit `35761b5`, not recovered from an original manifest; the isolated reconstruction run had nine failures and is not a new passing historical qualification. The accepted 956-identity reactor result and 55-dependency comparison retain their documented scope. No persistence qualification campaign was repeated here.

### Implementation assessment (historical)

The current A2A path supports authorized public Agent Card acquisition, immutable original evidence and receipt, private normalized draft, skill and interface selectors, and explicit missing-contract diagnostics. It remains private. Existing OpenAPI and MCP paths supply the intended workspace, owner assertion, immutable intent, registration, independent review, publication, withdrawal and REST/MCP discovery mechanisms. No A2A conversion is accepted in this increment.

An initial converter and owner supplementation delta compiled under Java 27 and a focused existing integration regression passed. A focused draft-only supplementation check also passed. Independent read-only review found material defects before any A2A workflow qualification. The converter asserted JSON Pointer wire positions and a request-response READ interaction that the Agent Card and supplied scalar schema did not establish. It also could admit unsupported card obligations, combine assertions from different supplements, could not run deterministic matching against supplemented fields, and projected the endpoint as the card artifact location. Advertised agent identity was absent from the published projection. The unsafe code and its draft-only test were removed. The focused run therefore does not qualify a final A2A implementation.

The accepted implementation must bind the exact provider, source revision, selected skill and interface, owner-supplied structured contract, semantic assertion, registration and intent. It must preserve advertised identity separately from assigned provider identity and avoid portraying a skill selector as an executable remote operation. The original card must remain separate from supplementation. Current grants and independent reviewer authorization must be rechecked at the existing boundaries. No new registry, lifecycle state, dependency, module, public management API or persistence design is authorized.

**Open contract decision:** the approved acquisition profile establishes a skill advertisement and interface, but no structured A2A wire-field contract. The existing publication packet requires contract-to-binding correspondences. Before conversion, specify which owner-supplied, reviewable information establishes those correspondences and how discovery labels them as owner assertions rather than verified remote behavior. The attempted scalar JSON schemas alone cannot support that claim.

### Standard qualification disposition (historical)

| Area | State | Evidence or gap |
| --- | --- | --- |
| Step 24.8.1.1 conditional closure | PASS as maintainer disposition | ADR 0029, matrix, reviewer ledger and roadmap now record the decision and Step 27 recovery deferral. Historical reports remain unchanged. |
| A2A governed publication, owner supplementation and exact selector/revision binding | NOT_RUN | No accepted A2A publication converter or complete workflow test. Incomplete skills remain private. |
| English-3 mapping, ambiguity and sector parity | NOT_RUN | No A2A mapping qualification on supplemented input/output fields in Banking, Insurance or Manufacturing. Ontology artifacts were unchanged. |
| Reviewer original bytes, digest and independent grants | NOT_RUN for A2A publication | Private acquisition retention is accepted within Step 24.8.1.1 scope; no A2A registration-linked reviewer path was qualified. |
| Independent publication, REST/MCP discovery, withdrawal and replay | NOT_RUN | No newly published A2A binding exists for a packaged authenticated consumer to inspect. Existing OpenAPI/MCP behavior has its prior accepted evidence only. |
| Metadata acquisition without execution | REUSED | Step 24.8.1 read-only acquisition profile and its accepted tests are unchanged. This does not establish a publication workflow. |
| Focused Java 27 checks | PASS for attempted delta only | Offline `mvn -o -B -q -pl libraries/karabakom-integration -am -DskipTests compile`; focused `ImportPublicationTest,WorkspaceTest,A2aCardAdapterTest` and draft-only supplementation test each exited zero before removal of the unsafe delta. They are diagnostic, not final-source acceptance evidence. |
| Fresh complete reactor, exact new identity inventory, dependency comparison and packaged discovery | NOT_RUN | No final A2A implementation to qualify. The accepted 956 predecessor result is preserved by reference above; no new identity count or dependency comparison is claimed. |
| Consolidated independent review | PASS as review execution; implementation finding OPEN | A separate read-only reviewer identified the material defects above and did not execute tests independently. No final implementation was available for acceptance review. |

### Operational limits and next gate (historical)

The supported acquisition profile remains the approved A2A 1.0.1 public Agent Card. Signed or restricted cards, legacy profiles, additional transports, execution, proxying, orchestration, live availability inference and automatic synchronization or publication remain excluded. The 2,000 ms configured discovery deadline and 2,000–4,000 ms warning / above 4,000 ms failure policy remain unchanged; no deadline qualification was repeated. Step 24.8.3 Full Qualification requires separate authorization after Step 24.8.2 Standard acceptance. Step 27 retains physical failure and recovery before release.

Changed files in this record: `ROADMAP.md`, ADR 0029, the existing persistence acceptance matrix, the reviewer ledger and this report. No production code, test, POM, ontology or persistence format remains changed. `git diff --check` passed. The definitive recommendation is **do not accept Step 24.8.2 as PASS** until the material implementation findings are resolved and the required Standard qualification runs on the final implementation.
