# AR.0 architectural cleanup report

## A. Executive summary

AR.0 began at `fae169f72320822e1bab6752263cf53340581aa4` with no staged changes and extensive unstaged and untracked Step 24 work. The initial raw Git index SHA-256 was `621F33BBB39619F8DCB8C6425991530AEC5E553A141DA3CEFFBC922208E684D1`. The roadmap was suspended by a notice at its head. Its existing entries and the maintainer's uncommitted edits remain visible as historical planning context.

The requested architectural cleanup is **not complete**. No production code, tests, modules, dependencies, endpoints or historical evidence were removed. The obsolete manual workflow is coupled to retained protocol acquisition, matching evidence, persistence and publication safeguards; many of those same files contain pre-existing uncommitted maintainer work. Deleting the path without separating those responsibilities would put the mandatory preservation scope at risk. This report records the inventory and the unresolved cleanup; it is not acceptance of the present architecture.

## B. Component inventory

| Component | Original responsibility | Class | Actual action | Reason and remaining concern |
| --- | --- | --- | --- | --- |
| Ontology reactor, universal metamodel and domain packs | RDF/OWL terms, editions, import closure, sector isolation | KEEP | Retained | Required semantic foundation; no ontology change assessed. |
| Semantic engine, Jena, ARQ, SPARQL, SHACL and reasoning | Loading, query, validation and inference | KEEP | Retained | Independently reusable; application admission remains coupled elsewhere. |
| English-3 matching and evidence in integration | Deterministic grounding, ranking, ambiguity and explanation | CLEAN | Retained | Reusable algorithm is embedded in import draft types; separation requires a bounded contract decision. |
| TDB2 persistence, journals and snapshots | Transactional state, history, locking and recovery | KEEP | Retained | Safety mechanisms must survive any workflow removal. Private import storage remains coupled. |
| Discovery, runtime and MCP discovery server | Authorized deterministic discovery and provider availability | KEEP | Retained | Public and packaged consumer wiring needs separate review after workflow removal. |
| Security and registration | JWT/OAuth2, grants, intake and ownership | CLEAN | Retained | Controls are reusable; legacy intake and proposed startup paths overlap in uncommitted work. |
| OpenAPI, MCP and A2A acquisition and normalization | Obtain, validate and retain technical contracts | CLEAN | Retained | Acquisition types currently depend on `ImportWorkspace.Draft`; do not delete with workspace. |
| Import Workspace, manual mapping and import publication | Private draft, manual assertion and governed publication orchestration | DEFER | Retained | Obsolete workflow candidate, but it owns types and controls reused by acquisition, matching and conversion. Maintainer changes overlap. |
| Provider SDK, identities, leases and endpoints | Provider submission and availability primitives | KEEP | Retained | Required foundation; startup registration work is uncommitted and unresolved. |
| Enterprise Semantic Catalog | Concepts, capability identities, revisions and snapshots | DEFER | Retained | Reusable primitives exist; canonical uniqueness and governance lifecycle are unresolved. |
| Governance evaluation and publication safeguards | Independent review, policy, evidence and transactional decisions | CLEAN | Retained | Do not remove security primitives with old orchestration. |
| Runtime, Docker and packaging harnesses | Bootstrap and distribution | KEEP | Retained | Consumer and recovery checks remain necessary for any later code cleanup. |
| Java tests and qualification fixtures | Regression and historical evidence | KEEP | Retained | No test was proven exclusively obsolete without loss of retained coverage. |
| Active integration and design documentation | Current contracts and earlier workflow design | DEFER | Retained | Old procedures remain linked from ADRs, specifications and historical reports; active/historical separation is unfinished. |
| Roadmap | Development sequence | CLEAN | Suspension notice added | Existing uncommitted edits retained for inspectability; no replacement roadmap. |

## C. Cleanup metrics

Counts use the working tree at entry, including pre-existing changes. Java counts include `libraries/**/src/{main,test}/java/**/*.java`; documentation counts include `docs/**/*.md`. Lines use PowerShell `Measure-Object -Line`. Maven count comes from the actual reactor order. Runtime dependency transitive identity counts were not measured.

| Metric | Before | After | Delta |
| --- | ---: | ---: | ---: |
| Maven modules (including aggregators) | 26 | 26 | 0 |
| Production Java files | 175 | 175 | 0 |
| Production lines of code | 24,346 | 24,346 | 0 |
| Test Java files | 89 | 89 | 0 |
| Test lines of code | 22,259 | 22,259 | 0 |
| Documentation files (`docs/**/*.md`) | 182 | 183 | +1 |
| Documentation lines | 15,500 | 15,561 | +61 |
| Runtime dependencies | NOT_AVAILABLE | NOT_AVAILABLE | NOT_AVAILABLE |

The after-line count includes this report; changing text on existing lines does not change this count.

## D. Removed components

None. No test class or meaningful test group was removed. Manual import, mapping, publication, related endpoints, configurations and documents remain cleanup candidates. No claim is made that the removal scope has been satisfied.

## E. Retained foundations

The reactor retains the universal semantic metamodel; ontology editions and banking, FIBO, BIAN, insurance and industrial resources; local import resolution; Jena graph, ARQ, SPARQL, SHACL and reasoning services; English-3 deterministic matching and evidence; TDB2 transactions, named graphs, snapshots, ownership, restart and recovery controls; discovery, authorization and deadlines; OAuth2/JWT, RBAC, namespace grants and audit; OpenAPI/MCP/A2A contract acquisition and normalization; provider identity, leases and SDK; catalog identity and revision primitives; governance evidence and publication safeguards; MCP discovery and REST infrastructure; and unit, integration, security and packaging harnesses. These are retained implementations, not a qualification of every boundary after architectural refactoring. Engine, ontology, persistence, security, provider and discovery modules are the clearest independent reuse candidates. Integration and catalog primitives still require decoupling.

## F. Remaining technical debt

- `ImportWorkspace`, `SemanticMappingService`, `ImportPublication`, `IntegrationManagement` and packet conversion share draft, mapping, protocol and publication types. The obsolete orchestration cannot be removed safely by deleting whole classes or the integration module.
- Startup registration, canonical uniqueness and catalog governance are incomplete and overlap pre-existing uncommitted Step 24 edits. AR.0 did not complete or continue Step 24.14.5.
- Current specs and design files still describe manual import and publication. They have links from ADRs and qualification records. Active guidance requires separation from historical evidence after its replacement contracts are decided.
- No dependency or module has been demonstrated unused after accounting for packaging, service wiring and indirect consumers.
- Security and persistence safety controls are retained but no post-removal regression evidence exists, because the removal has not occurred.

## G. Unit test qualification

Java 27.0.1.0.2 (Temurin) was selected explicitly for `mvn -B clean test`. Maven is 3.9.11. The command covered the 26-project reactor, including 12 ontology child projects and 12 Java library projects, plus two aggregators. The build finished **SUCCESS** in 13:04. The 77 Surefire XML reports under module `target/surefire-reports` total **992 executed, 992 passed, 0 failed, 0 errors, 0 skipped**. No `skipTests`, `maven.test.skip`, `@Disabled` or `@Ignore` was found in the reactor sources/configuration search. Test classes named `*IntegrationTest` that Surefire selected are included in those 992; separate packaged integration and recovery harnesses are **NOT_RUN**. Coverage is **NOT_AVAILABLE**. Surefire emitted a corrupted-channel warning and a `dumpstream` file for the integration fork, but reported no test failure; the stream warning remains a qualification limitation.

| Check | State | Evidence or limitation |
| --- | --- | --- |
| Reactor consistency and dependency resolution | PASS | All 26 Maven projects built successfully. |
| Production and test compilation | PASS | `mvn -B clean test` compiled retained sources and tests. |
| Retained unit tests | PASS | 77 Surefire XML reports; 992/992 passed, zero failed/errors/skipped. |
| Semantic regression | PASS | Engine and ontology tests selected by Surefire passed; no new semantic artifact was edited. |
| Architectural and static checks | NOT_RUN | Not executed separately. |
| Packaged integration and recovery | NOT_RUN | Outside this unit test run. |
| Independent critical-change review | NOT_RUN | Unavailable in this single-agent session. |
| Whitespace consistency | PASS | `git diff --check` returned no findings. |

## H. Repository integrity

Initial and final HEAD: `fae169f72320822e1bab6752263cf53340581aa4`. Initial and final raw index SHA-256: `621F33BBB39619F8DCB8C6425991530AEC5E553A141DA3CEFFBC922208E684D1`. Initial staged inventory was empty and remained empty. Thirty-nine tracked paths were modified and additional untracked Step 24 files and a Python bytecode file existed before AR.0. AR.0 added only the roadmap notice and this report. The final status retained all pre-existing changes. No staging, commit, push, branch switch, history rewrite or destructive restore was performed.

## I. Final disposition

**NOT PASS.** The obsolete components have not been removed, documentation is not fully cleaned, and the required post-cleanup qualification cannot establish a cleaned foundation. The roadmap is suspended. Further deletion depends on distinguishing the pre-existing maintainer changes and decoupling retained capabilities without weakening their contracts; no future architecture or replacement roadmap was implemented.

## AR.0.1 continuation — 2026-12-08

**Disposition: NOT PASS.** This is an intermediate decoupling increment, not the requested destructive cleanup. The AR.0 result above remains historical evidence and is not revised. No replacement architecture or roadmap was implemented; the roadmap remains suspended.

### Recovery and repository integrity

Before editing, the full checkout, including `.git`, untracked Step 24 sources, documentation, configuration, tests and build files, was copied to `C:\Users\fazzini\karabakom-ar-0-1-recovery-20261208` outside the active repository. Robocopy returned 1 (files copied, no copy failure). A SHA-256 comparison of all 4,800 non-`target` source files against the copy found zero missing or mismatched files. The copied raw index and active initial index both had SHA-256 `621F33BBB39619F8DCB8C6425991530AEC5E553A141DA3CEFFBC922208E684D1`. The checkout HEAD was `fae169f72320822e1bab6752263cf53340581aa4`, with no staged paths. After this increment, HEAD, raw index fingerprint and staged inventory remained identical. No Git staging, commit, push, branch switch or history rewrite occurred. The recovery copy was not uploaded.

### Decoupling performed

- Extracted `ContractSource` and `ContractRevision` from `ImportWorkspace`. Both retain the original value fields and Gson field names; acquisition, normalization, matching, publication consumers and tests now reference these neutral types. The workspace's nested `Source` and `Draft` records were removed.
- Extracted `AcquisitionAuthority` for current owner, configuration, attempt and receipt checks. `SecureAcquisition` depends on that boundary, and `ImportWorkspace` supplies the existing implementation. The transport's limits, destination controls, audit and receipt writes were not relaxed.
- Added workflow-independent `DeterministicMatching.evaluate` over an authorized normalized contract and installed vocabulary. Moved term-category compatibility evaluation from `SemanticMappingService` into English-3. A regression test compares its decisions with the existing mapping workflow on the same contract.
- Updated the active registry specification's source-type name. No ontology, persistence implementation, security policy, Maven configuration or packaging code was changed by this increment.

### Removal and remaining scope

No manual import, mapping or publication workflow, endpoint, Maven module, dependency, configuration, test class or documentation file was removed. No obsolete test assertion was weakened or skipped. `ImportWorkspace`, `SemanticMappingService`, `ImportPublication`, `IntegrationManagement`, manual routes and Step 24 startup work still require the ordered extraction and removal in this directive. Acquisition still uses the workspace as its concrete authority and receipt store; publication and mapping still use the obsolete orchestration. The documentation set still describes those workflows. Thus the current source, test and documentation cleanup does **not** satisfy AR.0.1 acceptance. There is no newly identified maintainer decision needed to continue; the work is incomplete.

| Metric | AR.0 baseline | AR.0.1 current | Delta |
| --- | ---: | ---: | ---: |
| Maven projects | 26 | 26 | 0 |
| Production Java files | 175 | 178 | +3 |
| Production Java lines | 24,346 | 24,397 | +51 |
| Test Java files | 89 | 89 | 0 |
| Test Java lines | 22,259 | 22,264 | +5 |
| Documentation files | 183 | 183 | 0 |
| Executed tests | 992 | 992 | 0 |
| Runtime dependencies | NOT_AVAILABLE | NOT_AVAILABLE | NOT_AVAILABLE |

### Verification and review

The focused Java 27 command `mvn -B -pl libraries/karabakom-integration -am '-Dtest=EnterpriseMatchingIndexTest,AcquisitionTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` passed 40 tests with zero failures, errors or skips. The exact full command `mvn -B clean test`, with Temurin 27.0.1.0.2, passed all 26 reactor projects in 10:35. The 77 Surefire XML reports record 992 tests, zero failures, zero errors and zero skips. This is unit-test evidence for the current intermediate checkout, not post-cleanup acceptance or packaged integration, restart and recovery qualification. The matching test covers decision equality; existing acquisition, security, persistence, ontology and discovery regressions passed within the reactor.

Surefire again warned about a corrupted native stream in the integration fork and wrote seven 64-character stream fragments to `2026-12-08T19-04-58_908-jvmRun1.dumpstream`. The fork continued and its 240 integration-module tests were reported in XML with no errors or skips. The warning does not indicate a missing or failed test in this run, but its source remains unidentified and output-channel integrity remains a qualification limitation. Packaged integration, recovery, Full Qualification and independent critical-change review are **NOT_RUN**. The author inspected the affected source and tests; no independent reviewer was available in this single-agent work.

## AR.0.1 execution batch A — physical ImportWorkspace removal (2026-12-08)

**Batch disposition: NOT PASS against the strict index-fingerprint criterion. Overall AR.0.1 remains NOT PASS.** This section records work after the historical intermediate result above; the earlier results are not revised.

`ImportWorkspace` was physically deleted. The obsolete manual mapping, clarification, publication, integration management, packet conversion and workspace-dependent A2A/MCP orchestration classes were deleted with it. `RegistrationHttp` no longer attaches or dispatches `/api/v1/integrations/` routes, `McpApplication` no longer installs those routes, and `ProviderClient.startupSource` and its obsolete receipt type were removed. The retained acquisition path is `SecureAcquisition` over `AcquisitionAuthority`/`AuthorizedAcquisition` and `AcquisitionReceipt`; `IntegrationProfile` now uses `AuthorizedAcquisition.Assignment`. Protocol adapters and workflow-independent `DeterministicMatching.evaluate` remain. No production or retained test Java/Python source references the deleted classes or route.

The deleted integration test classes were `ClarificationServiceTest`, `ImportPublicationTest`, `ClarificationReuseBenchmark`, `HistoricalReceiptBenchmark`, `PrivateSemanticProposalTest`, `ApprovedMappingReuseTest`, `GroupedImportConversionTest`, `IntegrationManagementTest`, `MatchingIsolationTest`, `MatchingQualityBenchmark`, `MappingQualificationTest`, `OracleFeasibilityBenchmark` and `EnterprisePublicationPacketTest`. They exercised deleted orchestration or conversion paths. `WorkspaceTest` was replaced by `AcquisitionStorageTest`, retaining normalization, atomic receipt, rollback, replay, ownership, restart and corruption assertions; a new test exercises `AuthorizedAcquisition` and original-byte retrieval without the workspace. Workflow-specific portions of A2A/MCP adapter and enterprise index tests were removed; normalization and active-index assertions remain. The obsolete integration publication and startup packaging drivers were removed, while native discovery, MCP and security harnesses remain. The active integration management API guide was deleted and affected registration, SDK, registry and persistence documentation was corrected. Historical acceptance records were not rewritten.

Temurin Java 27.0.1.0.2 and Maven 3.9.11 were used. `mvn -B -pl libraries/karabakom-integration,libraries/karabakom-mcp-server,libraries/karabakom-provider-sdk -am clean test-compile` passed for 24 selected/dependency projects. A focused `test` run with 11 named suites produced 11 Surefire XML reports: 212 executed, 212 passed, 0 failures, 0 errors, 0 skipped. The subsequent direct `AcquisitionStorageTest` run passed 8/8, including the new authority case. No corrupted-channel warning appeared in the focused log. Python AST parsing passed for the two edited retained packaging drivers. Static reference search and `git diff --check` passed. The full reactor test, separate packaged integration, recovery and Full Qualification were NOT_RUN for this batch.

The recovery snapshot remains available at `C:\Users\fazzini\karabakom-ar-0-1-recovery-20261208`. HEAD remained `fae169f72320822e1bab6752263cf53340581aa4` and staged inventory remained empty. The raw index SHA-256 changed unexpectedly from `621F33BBB39619F8DCB8C6425991530AEC5E553A141DA3CEFFBC922208E684D1` to `D216F9A6BFA6BD20C6686656ED703375D4D4D737EB6E4CAFFDC2DFFB41E8E8E3`. Read-only comparison with the recovery index found the same 1,034 staged entries and only two cached mtime differences, for `ProviderSdkTest.java` and `tests/packaging/discovery/qualify.py`, plus the index checksum. The index was not restored or manipulated. No staging, commit, push, branch switch or history rewrite was performed. The physical fingerprint requirement therefore failed despite unchanged staged content.

Final batch read-only integrity check: HEAD remained unchanged, staged count was 0, raw index SHA-256 remained D216F9A6BFA6BD20C6686656ED703375D4D4D737EB6E4CAFFDC2DFFB41E8E8E3 before and after the check, and git diff --check exited 0. Final affected test compilation passed after import cleanup. Independent critical-change review was NOT_RUN in this single-agent batch. Superseded historical design documents and broader architectural documentation cleanup remain for the overall AR.0.1 work; this batch did not qualify them as current support.

## AR.0.1 maintainer exception and Batch B verification (2026-12-08)

The original Batch A **NOT PASS** result above is preserved. Read-only parsing of the recovery and current Git index files found 1,034 entries in each, with identical entry paths, object IDs, modes, stages, flags, and extension payload. Both index checksums are valid. Only cached mtime fields for `ProviderSdkTest.java` and `tests/packaging/discovery/qualify.py`, plus the consequent checksum bytes, differ. The maintainer's disposition for Batch A is therefore **ACCEPTED WITH MAINTAINER EXCEPTION**, limited to that physical fingerprint difference. The current raw index SHA-256, `D216F9A6BFA6BD20C6686656ED703375D4D4D737EB6E4CAFFDC2DFFB41E8E8E3`, is the new baseline. The index was not repaired or manipulated. Overall AR.0.1 remains **NOT PASS**.

Batch B's obsolete manual mapping, publication, and integration management orchestration was already physically removed in Batch A, including its routes, workspace, packet conversion, SDK startup call, and directly affected tests. Source search found no retained Java or Python runtime references to those removed types or routes. Batch B is recorded **completed within Batch A**. One active SDK guide still described the deleted startup call; Batch C removed that residual instruction. Historical acceptance and design records remain historical evidence.

## AR.0.1 execution batch C — repository cleanup evidence (2026-12-08)

Usage tracing found `IntegrationProfile` orphaned by the Batch A route and workspace deletion: no production, test, packaging, ServiceLoader, or runtime caller remained. Batch C deleted that loader and its unused `Installation.integrationConfiguration` DTO and parser field. The obsolete `registration.integration-profile-sha256` setting is no longer accepted. Import source and configuration pins remain because TDB2 persistence checks them. The integration module's direct registration dependency was removed after source and test reference inspection; registry, persistence, security, Gson, OpenAPI parser, and SnakeYAML remain used. No Maven module was removed: ontology resource modules and the SDK, CLI, runtime, discovery, and listener modules have retained roles. No third-party dependency was removed in this increment.

Focused verification with Temurin 27.0.1.0.2: `mvn -B -pl libraries/karabakom-integration,libraries/karabakom-setup -am '-Dtest=InstallationTest,AcquisitionStorageTest,AcquisitionTest,OpenApiAdapterTest,A2aCardAdapterTest,McpCatalogAdapterTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` passed all 22 selected/dependency projects and 116 tests (0 failures, errors, or skips). The first attempt under the ambient Java 21 failed at compilation because release 27 is unsupported; the Java 27 rerun passed. The focused run covers retained setup, acquisition storage and authorization, and contract adapters. Full reactor qualification and packaged recovery were NOT_RUN as directed. The wider repository-wide dead-code and dependency audit is not yet demonstrated by this focused increment, so Batch C completion and overall AR.0.1 acceptance are **NOT PASS**.

Final `git diff --check` exited 0, HEAD remained `fae169f72320822e1bab6752263cf53340581aa4`, and staged inventory remained empty. However, the raw index changed during final read-only Git inspection from the new baseline `D216F9A6BFA6BD20C6686656ED703375D4D4D737EB6E4CAFFDC2DFFB41E8E8E3` to `5F0FF1B9231508B6B8F5AD3665802A3B62EA527EE70BD51310297D528B520438`. Read-only parsing against the recovery index shows that the two previously identified cached mtimes and one additional cached mtime for `docs/provider-sdk.md` differ; paths, object IDs, modes, stages, flags, other cached fields, and extension payload remain identical. The checksum is valid. Physical fingerprint preservation is **FAIL** for Batch C. The index was not restored or manipulated. No staging, commit, push, branch switch, or history rewrite occurred.

## AR.0.1 execution batch C — completion review (2026-12-08)

The maintainer subsequently removed raw byte-for-byte index preservation from the remaining cleanup acceptance criteria. The previous Batch C fingerprint failure above remains historical evidence. Read-only parsing confirmed that its only additional difference against the recovery index was the cached mtime of `docs/provider-sdk.md`, with identical paths, object IDs, modes, stages, flags, other cached fields and extensions, and a valid checksum. Logical index integrity therefore passes under the revised criterion. The index was not restored or manipulated.

The remaining cleanup removed the uncalled `RegistrationService.submitImport`, `submitCanonical`, `CanonicalSelection` and `authorizeImportDefinitions` paths and their admission-only branches. Ordinary native submission still rejects direct qualified enterprise capability links, requires an assigned provider, and retains idempotency, exact snapshot, policy and writer checks. `RegistrationInbox` and TDB2 no longer expose the uncalled private import preparation, edition checks or host attachment hook. Historical import intents, receipt reads, source pins, original bytes and validation remain readable and checked. The MCP module's integration dependency is now runtime-scoped: its packaged `target/lib` contains the integration JAR whose ServiceLoader descriptor supplies `EnglishCatalogAssessment` to the catalog. The integration module also dropped an unused test-only discovery dependency. No third-party dependency or Maven module was removed: resource-only ontology modules encode offline import closure, and the remaining external libraries have direct source or runtime service uses. No retained Java or packaging Python source references the removed entry points, routes or configuration. A scan found no unused explicit Java imports or production TODO/FIXME markers.

| Retained production module | Disposition | Retained responsibility and cleanup finding |
| --- | --- | --- |
| `karabakom-duration` | KEEP | Shared duration datatype parser used by SDK and registration through fully qualified calls. |
| `karabakom-engine` | KEEP | Jena graph, reasoning, SHACL, ontology loading and exploration; resource and Jena dependencies are active. |
| `karabakom-setup` | CLEAN | Offline composition and installation policies retained; unused integration profile setting removed. |
| `karabakom-persistence` | CLEAN | TDB2 snapshots, acquisition evidence, inbox and historical integrity retained; unreachable import-intent preparation removed. |
| `karabakom-security` | KEEP | JWT verification, local grants and acquisition, registry and discovery authorization remain exercised. |
| `karabakom-registration` | CLEAN | Native admission, bounded HTTPS service and historical receipts retained; orphaned import and canonical admission branches removed. |
| `karabakom-registry` | KEEP | Enterprise catalog, immutable governance journal, review and publication safeguards are used by registration and discovery. |
| `karabakom-runtime` | KEEP | Provider identity and lease stores and routes are used by discovery. |
| `karabakom-discovery` | KEEP | Semantic matching and REST discovery are used by the MCP installation and packaging harness. |
| `karabakom-integration` | CLEAN | Secure contract acquisition, OpenAPI/MCP/A2A normalization, English-3 and catalog assessment retained; orphaned profile loader and unused dependencies removed. |
| `karabakom-mcp-server` | CLEAN | MCP discovery listener and packaged ServiceLoader provider retained; integration dependency narrowed to runtime. |
| `karabakom-provider-sdk` | CLEAN | Native immutable envelope and client retained; obsolete source-startup API was removed in Batch A and its remaining guide text in Batch C. |

The ontology parent and all twelve resource distributions/edition modules remain because the offline catalog, RDF import closure, selected editions and domain packs depend on their packaged resources. The two edition packaging modules are resource-bearing rather than empty. Source searches included reflection strings, ServiceLoader descriptors, configuration keys and packaging harnesses. The only apparent production classes without another production source reference are supported CLI/SDK entry points or standalone acquisition and adapter APIs; their test, runtime or distribution role was checked before retention. Historical design and acceptance documents were not rewritten; affected current catalog, security, registry and persistence guides were corrected.

Focused Java 27 evidence after the additional removals: the MCP/dependency run passed 55 tests (ResourceServer, discovery request and MCP foundation); the registration/registry/acquisition/catalog run passed 44; the persistence/registry/acquisition/catalog run passed 95; and the final registration/canonical/matching run passed 28, all with zero failures, errors or skips. The earlier Batch C 116-test setup/acquisition/adapter run remains valid for those unchanged inputs. A selected/dependency `package -DskipTests` run for the MCP server passed and placed `karabakom-integration-0.1.0-SNAPSHOT.jar` in its runtime `target/lib`; the descriptor names `EnglishCatalogAssessment`. Maven dependency analysis was attempted but the installed plugin cannot parse Java 27 class files (major version 71); static dependency tracing, Java compilation, focused tests and packaging provide the available consistency evidence. Full reactor qualification and packaged recovery were **NOT_RUN** as directed. Independent critical-change review was unavailable; the author performed the task diff review.

After the final constructor-call simplification, the fresh Java 27 `RegistrationTest` rerun passed 9/9 and its 24 selected/dependency Maven projects compiled. Final `git diff --check` exited 0. Read-only inspection found HEAD `fae169f72320822e1bab6752263cf53340581aa4`, branch `main`, zero staged paths and 1,034 logically identical index entries. The raw SHA-256 remained `5F0FF1B9231508B6B8F5AD3665802A3B62EA527EE70BD51310297D528B520438` before and after the final check. The three differences against the recovery index are cached mtimes only; the checksum is valid. No unrelated maintainer path was edited by this continuation. Searches found zero retained Java/Python/XML source references to removed entry points, routes or configuration, and zero production TODO/FIXME markers. **Batch C: PASS under the revised logical-index criterion. Overall AR.0.1: NOT PASS; later batches and final qualification remain unperformed.**


## AR.0.1 execution batch D ? retained test consolidation (2026-12-08)

**Batch disposition: PASS for the reviewed retained suite; overall AR.0.1 remains NOT PASS.** Batch E, the complete reactor test and Batch F qualification were not started.

### Review and classification

The repository-wide inventory covered the Java test trees in all 11 test-bearing library modules, their 45 test resources, and 55 remaining Java/Python qualification scripts under `tests/`. Source searches checked deleted workflow names, removed routes, disabled annotations, subprocess output handling, resource references, helpers and Maven test dependencies. The active component suites are KEEP except the changes below. The helper classes listed below are retained because direct test or packaged-harness callers remain. Frozen qualification JSON, source packets and historical result bundles were treated as records, not active tests; they were not rewritten.

| Module | Retained test classes and helpers |
| --- | --- |
| `karabakom-discovery` | `ContractCompatibilityTest`, `DiscoveryReleaseTest`, `DiscoveryRequestTest`, `MappingCompatibilityTest`, `UsageEligibilityTest` |
| `karabakom-engine` | `AlignmentCollectionIntegrationTest`, `AssetModelIntegrationTest`, `CapabilityModelIntegrationTest`, `ConceptExplorerIntegrationTest`, `ConceptExplorerTest`, `CoreModelIntegrationTest`, `DataModelIntegrationTest`, `ExternalOntologyDependenciesTest`, `GovernanceModelIntegrationTest`, `InterfaceModelIntegrationTest`, `KnowledgeGraphIntegrationTest`, `KnowledgeGraphTest`, `MappingModelIntegrationTest`, `NamedExplorationTest`, `OntologyCatalogIntegrationTest`, `OntologyCatalogTest`, `OntologyLoaderIntegrationTest`, `OntologyLoaderTest`, `OntologyResolverIntegrationTest`, `OntologyResolverTest`, `OntologyResourceLoaderIntegrationTest`, `OntologyResourceLoaderTest`, `ReasoningAwareExplorerTest`, `ReasoningIntegrationTest`, `ReasoningSessionTest`, `SemanticEngineAcceptanceTest`, `SemanticEngineTest`, `SemanticExplanationEngineTest`, `SemanticMatcherTest`, `ShaclValidationEngineTest`, `SparqlQueryEngineTest`, `SparqlQueryIntegrationTest`, `ValidationCompositionIntegrationTest`; helpers: `ExplorerTestGraph`, `LoanExample`, `PackagedReferenceChecks`, `ReasoningTestGraph` |
| `karabakom-integration` | `A2aCardAdapterTest`, `AcquisitionStorageTest`, `AcquisitionTest`, `CanonicalResolutionTest`, `CapabilityUniquenessTest`, `CatalogRegistryTest`, `ComparativeDiscriminationTest`, `EnglishCatalogAssessmentTest`, `EnterpriseMatchingIndexTest`, `EnterpriseVocabularyFeasibilityTest`, `InstalledLexicalPolicyTest`, `ManifestFormatTest`, `MatchingEligibilityTest`, `MatchingProfileTest`, `McpCatalogAdapterTest`, `McpTransportTest`, `OpenApiAdapterTest`; helpers: `FeasibilityOntologyView`, `MountedSecretProbe`, `SyntheticAdapter` |
| `karabakom-mcp-server` | `McpFoundationTest` |
| `karabakom-persistence` | `PersistenceExecutionTest`, `StoreTest`, `Tdb2TermCompatibilityTest`, `TransactionFailureTest`; helpers: `LifecycleReleaseFailureProbe` |
| `karabakom-provider-sdk` | `ProviderSdkTest` |
| `karabakom-registration` | `RegistrationTest` |
| `karabakom-registry` | `RegistryTest`, `ReviewDefinitionTest` |
| `karabakom-runtime` | `MemoryRuntimeStoreTest` |
| `karabakom-security` | `ResourceServerTest` |
| `karabakom-setup` | `InstallationTest` |

**REMOVE:** `AutomaticQualificationFeasibilityTest` (124 physical lines; 114 nonblank lines). Its private `Profile`, `Offering`, and `qualify` implementation modeled an unapproved future qualification workflow. The reusable English-3 strong-evidence, negation, competing qualifier and contradiction checks remain in `MatchingEligibilityTest`, `ComparativeDiscriminationTest` and `EnglishCatalogAssessmentTest`. `VerifyOracle.java` was an uninvoked standalone verifier for the removed manual import/publication workflow; current citation, SHACL, admission and storage checks reside in engine, registration and persistence tests. The already removed Batch A workflow tests remain removed.

**REFACTOR:** `RegistrationTest`, `RegistryTest` and `McpFoundationTest` now redirect subprocess stdout/stderr to files under their temporary test directories. Their original assertions and child process lifecycle checks remain. No retained JUnit test uses `inheritIO`.

**CONSOLIDATE:** The synthetic automatic-qualification scenarios overlapped retained matcher decisions while testing only their own invented verdict function. Removing that class leaves one supported English-3 decision path for these cases. No applicable security or persistence assertion was removed.

**Resources and dependencies:** Removed the dead `VerifyOracle.java` script and corrected its fixture README. No test resource file or Maven dependency was removed in this batch: all 45 library test resources have direct or parameterized test/packaging consumers, and the historical sector oracle inputs and qualification results were preserved. The test-scoped ontology editions and JUnit dependency in the integration POM have retained consumers. The frozen clarification-reuse and comparative bundles are historical evidence rather than current executable qualification.

### Retained guarantees and checks

| Guarantee | Retained regression entry points | Batch D evidence |
| --- | --- | --- |
| RDF/OWL, Jena, SHACL, SPARQL, reasoning, semantic references, ontology editions, FIBO/BIAN, Insurance/Industrial isolation | Engine `*ModelIntegrationTest`, `Ontology*Test`, `ValidationCompositionIntegrationTest`, `ShaclValidationEngineTest`, `Reasoning*Test`, `SparqlQuery*Test` | KEEP; unchanged sources and resources |
| English-3 matching, grounding, ambiguity, explainability, enterprise vocabulary | `MatchingEligibilityTest`, `ComparativeDiscriminationTest`, `EnglishCatalogAssessmentTest`, `EnterpriseMatchingIndexTest` | Focused PASS for first three |
| TDB2 transactions, graphs, immutable revisions, restart and recovery | `StoreTest`, `TransactionFailureTest`, `PersistenceExecutionTest`, `Tdb2TermCompatibilityTest` | KEEP; unchanged sources |
| Discovery ranking, authorization and deadlines | `DiscoveryRequestTest`, `DiscoveryReleaseTest`, `UsageEligibilityTest`, `MappingCompatibilityTest` | KEEP; unchanged sources |
| OAuth2/JWT, RBAC, namespace grants, deny by default, audit | `ResourceServerTest`, `RegistrationTest`, `RegistryTest`, `McpFoundationTest` | Focused PASS for last three |
| Provider, acquisition and protocol contracts | `ProviderSdkTest`, `AcquisitionTest`, `AcquisitionStorageTest`, `OpenApiAdapterTest`, `McpCatalogAdapterTest`, `A2aCardAdapterTest`, `McpTransportTest` | KEEP; Batch A/C focused evidence remains recorded above |
| Governance, catalog, confirmation and withdrawal | `CatalogRegistryTest`, `CapabilityUniquenessTest`, `CanonicalResolutionTest`, `ReviewDefinitionTest`, `RegistryTest` | Focused PASS for `RegistryTest`; other suites KEEP |

### Metrics and verification

| Metric | Before Batch D | After Batch D |
| --- | ---: | ---: |
| Library test Java files (including helpers) | 76 | 75 |
| Library test Java nonblank lines | 17,718 | 17,604 |
| Library test resources | 45 | 45 |
| Qualification Java/Python scripts | 56 | 55 |

Java 27.0.1.0.2 focused command: `mvn -B -pl libraries/karabakom-integration,libraries/karabakom-registry,libraries/karabakom-registration,libraries/karabakom-mcp-server -am -Dtest=MatchingEligibilityTest,ComparativeDiscriminationTest,EnglishCatalogAssessmentTest,RegistryTest,RegistrationTest,McpFoundationTest -Dsurefire.failIfNoSpecifiedTests=false test`. All 23 selected/dependency reactor projects succeeded. The affected module test sources compiled; 73 selected tests passed (0 failures, 0 errors, 0 skips). The six named suites reported 18, 10, 1, 16, 9 and 19 tests respectively. The focused log is `%TEMP%\batchd-focused.log` and the module Surefire XML reports are in their `target/surefire-reports` directories. No corrupted-channel warning occurred. This is focused evidence only; full retained-suite execution and packaged qualification are deferred to Batch F by directive.

Static scan: zero retained Java/Python source references to deleted workflow classes or entry points; zero `@Disabled`, `@Ignore` or `inheritIO` occurrences in retained library test classes. Resource basenames absent from literal Java source were checked for parameterized loading or packaging harness use. No new test exclusions or skip settings were introduced.

### Integrity and limitations

Initial and final HEAD `fae169f72320822e1bab6752263cf53340581aa4`, branch `main`, 1,034 logical index entries and no staged paths. Initial and final raw index SHA-256 `5F0FF1B9231508B6B8F5AD3665802A3B62EA527EE70BD51310297D528B520438`. `git diff --check` exited 0. No stage, commit, push, branch switch, history rewrite or recovery-snapshot change occurred. Pre-existing maintainer changes remain in the working tree. Author self-review inspected the task edits and relevant consumers; independent critical-change review was unavailable in this single-agent batch. Full reactor, packaged runtime, restart/cold restore and final warning confirmation are NOT_RUN until Batch F.


## AR.0.1 execution batch E ? documentation cleanup (2026-12-08)

**Batch E: PASS for documentation cleanup. Overall AR.0.1: NOT PASS.** Batch F was not executed. This section records the documentary state after the authorized cleanup; earlier AR.0 and AR.0.1 evidence above remains historical and unaltered.

### Inventory and disposition

The inventory covered `docs/` (top-level specifications, `design/`, `adr/`, `analysis/`, `engineering/`), root `README.md`, `ROADMAP.md`, `CONTRIBUTING.md`, `AGENTS.md`, ontology distribution READMEs and test/fixture Markdown outside `docs/`. Licensing, ontology notices and third-party attributions were retained. Active technical specifications under `docs/` and the engineering standards are KEEP/UPDATE; 91 remaining `docs/analysis/` documents are HISTORICAL evidence for their stated checkouts, not current contracts. The historical [cleanup report](ar-0-architectural-cleanup-report.md) retains all prior FAIL, NOT PASS, maintainer-exception and qualification dispositions. The ontology and test READMEs remain as distribution or fixture descriptions.

**Removed (15):** `docs/design/ecosystem-import-controls.md`, `ecosystem-integration.md`, `ecosystem-standards.md`, `governed-import-publication.md`, `reasoning-engine-design.md`, `semantic-engine-design.md`, `semantic-explanation-design.md`, `semantic-matcher-design.md`, `shacl-validation-design.md`; `docs/analysis/enterprise-semantic-governance-and-automatic-registration-roadmap-extension.md`, `first-release-scope-and-simplification-plan.md`, `architecture-simplicity-assessment.md`, `mapping-reuse-feasibility.md`, `mcp-architecture-and-protocol-design.md`, and `persistence-execution-boundary-design.md`. The empty `docs/design/` directory was removed. These files were superseded workflow designs, future implementation plans, abandoned experiment discussion, or design duplication. The external recovery snapshot retains their original bytes; they are not active authority.

**Consolidated:** Engine facade, semantic matcher, explanation, SHACL and reasoning design descriptions now have their maintained component specifications as their sole active technical owners (`semantic-engine.md`, `semantic-matcher.md`, `semantic-explanation-engine.md`, `shacl-validation-engine.md`, `reasoning-engine.md`). The obsolete ecosystem design quartet and implementation proposals have no active replacement specifications; retained acquisition, catalog, registration, security, persistence and discovery contracts reside in their existing component documents. Links to deleted design documents were converted to explicit historical-text references without changing recorded qualification outcomes.

**Updated:** `README.md`, `ROADMAP.md`, `AGENTS.md`, `CONTRIBUTING.md`, `docs/engineering/README.md`, `coding-standards.md`, three superseded ADRs (0027, 0028, 0031), and active `semantic-metamodel.md`, `semantic-metamodel-alignments.md`, `semantic-metamodel-validation.md`, `enterprise-semantic-catalog.md`, `provider-security.md`, `semantic-engine.md`, `semantic-matcher.md`, `semantic-explanation-engine.md` and `shacl-validation-engine.md`. Historical acceptance documents received link-only corrections where their old design or source-file targets were deleted. No historical test result, disposition or exception was revised.

The README now identifies retained implemented foundations and explicitly distinguishes them from the unimplemented automatic lifecycle and Studio. The roadmap contains only its suspension and links to historical evidence: previous activities are suspended, AR.0.1 is the only authorized work, and no replacement roadmap or future phase is approved. Agent and contributor instructions route to applicable ADRs, preserve security/testing/qualification standards, and use the maintainer's logical Git index criterion. ADRs 0027, 0028 and 0031 retain their original decisions and acceptance history with prominent historical/superseded notices; their suspended workflow and release instructions are no longer normative.

### Measured documentation metrics

The counting scope is `docs/**/*.md`. Lines are nonblank physical lines, matching the AR.0 report's PowerShell `Measure-Object -Line` convention. The AR.0 column is the documented 183-file post-report baseline; the before-Batch-E line count was reconstructed from the measured after count plus the 15 unchanged deleted documents in the verified recovery snapshot, minus the three new ADR banners and plus the one removed metamodel row. File/class counts use the same classification at each point. Active technical specifications mean top-level `docs/*.md` excluding the two measurement/verification records, plus `docs/design/*.md`; active ADRs exclude the three now marked superseded; historical evidence counts `docs/analysis/*.md` plus the two top-level measurement/verification records. The after line count includes this section.

| Metric | AR.0 baseline | Before Batch E | After Batch E | Delta |
| --- | ---: | ---: | ---: | ---: |
| Markdown documents under docs/ | 183 | 182 | 167 | -15 |
| Documentation lines | 15,561 | 15,506 | 13,982 | -1,524 |
| Active technical specifications | 47 | 47 | 38 | -9 |
| Active ADRs | 31 | 31 | 28 | -3 |
| Historical evidence documents | 99 | 99 | 93 | -6 |

### Consistency, review and integrity

A repository-wide Markdown link check resolved 879 local links with zero missing targets after correction. Ten pre-existing links to deleted production/test artifacts or an absent ontology manifest were changed to plain historical-artifact references in their acceptance records; incoming links to the 15 deleted documents were likewise corrected. Active README, roadmap, contributor/agent instructions, engineering standards and component guides have no references to deleted workflow classes, removed integration routes or the retired configuration property. The README's focused Maven command names the retained engine module; deployment and packaging guides keep their existing supported commands. No source, configuration, ontology, test or licensing artifact was modified in this batch. Documentation inspection and `git diff --check` are PASS. Java compilation and the full reactor are NOT_APPLICABLE to this documentation-only batch; Batch F qualification is NOT_RUN by directive.

The final HEAD remains `fae169f72320822e1bab6752263cf53340581aa4` on `main`; the logical index still has 1,034 entries, staged inventory remains empty, and unrelated working-tree changes and the external recovery snapshot remain intact. Initial and final raw index SHA-256: `5F0FF1B9231508B6B8F5AD3665802A3B62EA527EE70BD51310297D528B520438`. No stage, commit, push, branch switch or history rewrite occurred. Residual limitation: historical acceptance records still describe their original removed workflows and source names as evidence of earlier checkouts; the folder-level historical status in the README and engineering index, and ADR banners, prevent them from serving as current authority. The future architecture and replacement roadmap remain undecided.

## AR.0.1 execution batch F — final foundation qualification (2026-12-08)

### Executive summary and cleanup consistency

The status entering this batch was A **ACCEPTED WITH MAINTAINER EXCEPTION**, B completed within A, C **PASS**, D **PASS**, E **PASS**. The historical intermediate and exception dispositions above remain unchanged. The retained root reactor has 26 projects. Targeted searches of retained production Java and packaging source found no reference to `ImportWorkspace`, `SemanticMappingService`, `ImportPublication`, `IntegrationManagement`, `/api/v1/integrations`, or `startupSource`; the named classes and the obsolete route are absent. The manual import, semantic mapping, publication and integration management orchestration removed by A–C has no compatibility entry point or runtime wiring. Retained acquisition, matching, registry, registration and provider primitives have distinct current contracts. The 26 POMs resolve in the reactor; active documentation was reconciled in E. ADRs 0027, 0028 and 0031 visibly mark their workflow decisions historical and superseded. `ROADMAP.md` remains suspended. No further source, test, configuration or semantic-artifact correction was identified in this targeted verification.

### Retained Maven projects and observed dependency graph

Coordinates below have group `org.karabakom`. Their version is `0.1.0-SNAPSHOT` except the two `edition-0.2` directories, which build `0.2.0-SNAPSHOT`. A dependency arrow means a direct POM declaration, not an inferred design obligation. The root and ontology parent are aggregators. Edition and sector projects package ontology resources, not Java APIs; their principal public entry point is the packaged ontology/catalog resource and they have no production Java packages. Other rows list production packages or representative public classes, direct internal edges, and direct external dependencies. JUnit 5.13.4 is the test dependency of each test-bearing library; ontology fixtures used only by tests are listed separately below. Limitations in the last column describe the present boundary, not requested development.

| Project (path) | Current responsibility; production package and principal entry points | Direct internal dependencies | Direct external dependencies; current limitation |
| --- | --- | --- | --- |
| `karabakom` (`.`) | Root version, Java 27 and reactor aggregator; no API | none | none; not executable |
| `karabakom-ontology-parent` (`ontology`) | Ontology aggregator; no API | none | none; not executable |
| `karabakom-ontology` (`ontology/karabakom-ontology`) | Native semantic vocabulary, shapes and catalog resources | none | none; packaged resource |
| `karabakom-ontology` (`ontology/edition-0.2`) | Earlier native ontology edition | none | none; edition resource, no Java API |
| `karabakom-ontology-banking-alignments` (`ontology/banking-edition-0.2`) | Earlier banking alignment edition | none | none; edition resource, no Java API |
| `karabakom-ontology-banking-alignments` (`ontology/karabakom-ontology-banking-alignments`) | Current banking alignments | ontology, FIBO, BIAN | none; banking-specific resource |
| `karabakom-ontology-fibo` (`ontology/karabakom-ontology-fibo`) | FIBO offline distribution | OMG | none; sector/reference resource |
| `karabakom-ontology-bian` (`ontology/karabakom-ontology-bian`) | BIAN offline distribution | none | none; sector resource |
| `karabakom-ontology-insurance` (`ontology/karabakom-ontology-insurance`) | Insurance ontology distribution | none | none; sector resource |
| `karabakom-ontology-iof` (`ontology/karabakom-ontology-iof`) | Industrial ontology distribution | BFO | none |
| `karabakom-ontology-bfo` (`ontology/karabakom-ontology-bfo`) | BFO offline distribution | none | none |
| `karabakom-ontology-omg` (`ontology/karabakom-ontology-omg`) | OMG offline distribution | none | none |
| `karabakom-ontology-saref` (`ontology/karabakom-ontology-saref`) | SAREF offline distribution | none | none |
| `karabakom-ontology-ssn` (`ontology/karabakom-ontology-ssn`) | SSN offline distribution | none | none |
| `karabakom-duration` (`libraries/karabakom-duration`) | Duration value handling; `org.karabakom.duration.AggregationDuration` | none | none; narrow value primitive |
| `karabakom-engine` (`libraries/karabakom-engine`) | Jena ontology loading, graph, exploration, query, SHACL, reasoning; `org.karabakom.engine.*`, `SemanticEngine`, `KnowledgeGraph`, `OntologyLoader`, `SparqlQueryEngine`, `ReasoningSession` | native ontology | Jena ARQ/SHACL, SLF4J; reasoning scope and consistency limits in component specs |
| `karabakom-setup` (`libraries/karabakom-setup`) | Installation/ontology composition and CLI; `org.karabakom.setup.*`, `Installation`, `Setup` | engine | SnakeYAML, Gson; single installation configuration |
| `karabakom-persistence` (`libraries/karabakom-persistence`) | TDB2 ownership, snapshots, journals, inbox and acquisition storage; `org.karabakom.persistence.*`, `EnterpriseKnowledgeStore`, `Tdb2KnowledgeStore` | setup | Jena TDB2; single process, no live backup/pruning |
| `karabakom-security` (`libraries/karabakom-security`) | JWT resource server and verification keys; `org.karabakom.security.*`, `ResourceServer` | setup | Nimbus JOSE JWT, SLF4J; external identity provider required |
| `karabakom-registration` (`libraries/karabakom-registration`) | Provider admission and HTTPS route host; `org.karabakom.registration.*`, `RegistrationService`, `RegistrationHttp` | duration, persistence, security | JDK HTTP server; registration is not a complete automatic provider lifecycle |
| `karabakom-registry` (`libraries/karabakom-registry`) | Registry policy, catalog authoring, review and authority primitives; `org.karabakom.registry.*`, `SemanticRegistry`, `EnterpriseSemanticCatalog` | registration | no direct external declaration; governance remains incomplete |
| `karabakom-runtime` (`libraries/karabakom-runtime`) | Provider instance lease registry; `org.karabakom.runtime.*`, `RuntimeRegistry`, `RuntimeHttp` | registry | no direct external declaration; runtime observations are separate from semantic store |
| `karabakom-discovery` (`libraries/karabakom-discovery`) | Deterministic discovery and REST adapter; `org.karabakom.discovery.*`, `DiscoveryService`, `DiscoveryHttp` | runtime | no direct external declaration; depends on registry/runtime composition |
| `karabakom-integration` (`libraries/karabakom-integration`) | Authorized acquisition, OpenAPI/MCP/A2A normalization and English-3; `org.karabakom.integration.*`, `SecureAcquisition`, `IntegrationAdapter`, `DeterministicMatching`, `EnglishCatalogAssessment` | registry, persistence, security | OpenAPI parser, SnakeYAML, Gson; no automatic registration/publication workflow |
| `karabakom-mcp-server` (`libraries/karabakom-mcp-server`) | MCP Discovery Server and combined bootstrap; `org.karabakom.mcp.*`, `McpApplication`, `McpListener`, `SemanticTools` | discovery; integration **runtime only** | MCP SDK, Jackson provider, Jetty servlet; separate MCP listener and REST listener |
| `karabakom-provider-sdk` (`libraries/karabakom-provider-sdk`) | Native Java provider client and registration description builder; `org.karabakom.provider.*`, `ProviderClient`, `SemanticDescriptionBuilder` | duration | Gson; explicit provider operations, incomplete startup registration |

The direct library chain is `engine → setup → persistence/security → registration → registry → runtime → discovery → mcp-server`. `integration → registry,persistence,security`; `mcp-server → integration` is runtime scoped and supplies `EnglishCatalogAssessment` through `ServiceLoader<CatalogSemanticAssessment>`. `provider-sdk → duration` and `registration → duration`. There are no direct POM dependency cycles. Registry and registration are the main shared implementation dependencies; the integration module couples acquisition, protocol adapters and matching, while the registration module hosts HTTP, admission and runtime dispatch. Ontology edges are `FIBO → OMG`, `IOF → BFO`, `banking-alignments → ontology,FIBO,BIAN`; engine directly uses native ontology and tests banking alignments. Integration test scope uses BIAN, banking alignments, SAREF, SSN, FIBO, IOF and Insurance. Persistence depends on TDB2, protocol normalization on OpenAPI parser/Gson/YAML, security on Nimbus, MCP transport on MCP SDK/Jetty. No dependency direction above implies that a future module split is approved.

### Existing reusable components

| Component / implementation (module) | Current input → output and interface | Persistence/security; regression evidence | Classification and limitation |
| --- | --- | --- | --- |
| Ontology graph and loader (`engine`: `OntologyCatalog`, `OntologyLoader`, `KnowledgeGraphBuilder`) | Installed resources and selected editions → classified named graph view | In-memory Jena dataset; engine ontology tests | **INDEPENDENTLY REUSABLE**; selected offline closure and composition rules apply |
| Query, exploration, SHACL and reasoning (`engine`: `SparqlQueryEngine`, `ConceptExplorer`, `ShaclValidationEngine`, `ReasoningSession`) | Scoped graph and request → detached results, explanations or validation | Caller supplies graph; engine query, reasoning and validation tests | **INDEPENDENTLY REUSABLE** within documented reasoning and budget limits |
| Installation composition (`setup`: `Installation`, `Composition`, `Setup`) | YAML, ontology lock and resources → verified installed composition/CLI actions | Filesystem lock/config; `InstallationTest` | **INDEPENDENTLY REUSABLE** for one installation |
| Enterprise store (`persistence`: `EnterpriseKnowledgeStore`, `Tdb2KnowledgeStore`) | Immutable RDF packets, expected head and memberships → validated snapshot | Owns TDB2 and directory; trusted caller must authorize; persistence tests | **INDEPENDENTLY REUSABLE** in one process; no live backup, pruning or distributed owner |
| Security verifier (`security`: `ResourceServer`) | JWT and policy → principal and authorization decision/audit | Caller supplies installed keys/policy; `ResourceServerTest` | **INDEPENDENTLY REUSABLE**; external issuer and correct configuration required |
| Native provider client (`provider-sdk`: `ProviderClient`, `SemanticDescriptionBuilder`) | Prepared semantic registration and lease calls → receipt/lease/status | HTTPS and bearer token; `ProviderSdkTest` | **REUSABLE WITH REFACTORING**; startup orchestration is incomplete |
| Runtime leases (`runtime`: `RuntimeRegistry`, `RuntimeHttp`) | Provider instance/generation/heartbeat → active lease or rejection | Memory store; authenticated route host; `MemoryRuntimeStoreTest`, registration tests | **REUSABLE WITH REFACTORING**; no durable instance state |
| Discovery (`discovery`: `DiscoveryService`, `DiscoveryHttp`) | Authorized semantic selectors and deadline → ranked explained matches | Reads registry/runtime/semantic views; `Discovery*Test` | **REUSABLE WITH REFACTORING** due to current composition chain |
| Acquisition and normalization (`integration`: `SecureAcquisition`, `AcquisitionAuthority`, `AuthorizedAcquisition`, `IntegrationAdapter` plus OpenAPI/MCP/A2A adapters) | Authorized bounded source and credentials → receipt, original bytes and normalized technical metadata | Import storage and audit; authority/ownership required; acquisition and adapter tests | **INDEPENDENTLY REUSABLE** as primitives; no automatic lifecycle |
| English-3 (`integration`: `DeterministicMatching`, `InstalledConceptIndex`, `EnglishCatalogAssessment`) | Normalized contract and installed English vocabulary → candidates/evidence/ambiguity | Vocabulary edition and scope; matching tests | **REUSABLE WITH REFACTORING** because assessment is loaded through registry SPI and integration module |
| Enterprise catalog and governance (`registry`: `EnterpriseSemanticCatalog`, `SemanticRegistry`, review/authority types) | Provider-free definitions, evidence and authorization → immutable catalog packets or decisions | TDB2 snapshots, namespace grants and security; catalog/registry tests | **PARTIALLY IMPLEMENTED**; no complete human confirmation or publication lifecycle |
| Registration (`registration`: `RegistrationService`, `RegistrationHttp`) | Authenticated provider packet → receipt, status and management decisions | Inbox/store, security and HTTPS; `RegistrationTest` | **REQUIRES FUTURE ARCHITECTURAL DECISION** for lifecycle composition; existing API remains operational where configured |
| MCP discovery (`mcp-server`: `SemanticTools`, `McpListener`, `McpApplication`) | Authorized MCP tool arguments → discovery/concept/description results | Shared verifier and installation, runtime integration provider; `McpFoundationTest` | **REUSABLE WITH REFACTORING** due to combined bootstrap/runtime dependency |

### Current semantic and storage model

The native Universal Semantic Metamodel describes assets, capabilities, contracts, schemas, bindings, mappings, governance and provider relationships as RDF/OWL resources. Semantic References are scoped URI references checked against installed editions and graph roles. Identity uses stable resource IRIs, provider/instance identifiers, graph names and UUIDs for snapshots/registrations; revision identity is separate from stable semantic identity. `EnterpriseSemanticCatalog.Definition` supports OWL classes, SKOS concepts and abstract capabilities, alternative labels/synonyms and typed subclass or SKOS broader relations. Its `iri()` combines the authorized namespace and local name. Contract sources and revisions retain source identity, original contract bytes and normalized metadata; acquisition receipts bind authorized attempts. Registry reviews and authority attestations are revision/scope-specific evidence, not global semantic equivalence. Current canonical uniqueness and identity evolution are not completely qualified; no replacement model is defined here.

`Tdb2KnowledgeStore` owns one embedded TDB2 dataset and directory lock. A private `urn:karabakom:storage:index` graph records store identity, format, composition and head; enterprise packet graph names use `urn:karabakom:enterprise:<role>:<id>`, with assertions, governance, evidence and vocabulary roles. Immutable packet contents are shared across snapshot memberships; a snapshot UUID has parent, creation time, composition and exact active and reference graph sets. A write transaction checks the expected head, stages content, validates, then atomically publishes membership and head; conflict or exception aborts. Reads select a detached active or reference-inclusive semantic view; evidence requires explicit graph selection and the internal index is hidden. Inference is not persisted as asserted content. Inbox, acquisition and registry journal data have their own private persistence surfaces; historical import rows may remain in format-2 stores but do not participate in active membership. TDB2 serializes writers, permits concurrent reads, and close drains in-flight work and releases directory ownership. Restart verifies lineage and composition. Storage lacks pruning, live backup, automatic migration and distributed coordination; power-loss recovery is not certified by this reactor run.

### Implemented interfaces

The remaining HTTPS REST routes in `RegistrationHttp` are `GET /api/v1/registration-context`, `POST /api/v1/registrations`, `GET /api/v1/registrations/{uuid}`, `GET /api/v1/registry/registrations`, `GET /api/v1/registry/registrations/{uuid}`, and `POST` actions `validate`, `approve`, `reject`, `publish`, `withdraw` under that registry resource. Review routes are `POST /api/v1/registry/mapping-reviews/{inspect|issue|publish}` and authority routes are `POST /api/v1/registry/authority-attestations/{inspect|issue|publish|invalidate}`. Discovery uses `POST /api/v1/discovery/search`. Runtime uses `/api/v1/runtime/instances/{id}` with `POST`, `PUT`, `GET` and `DELETE` dispatch for registration, heartbeat, inspection and deregistration. Each optional route group depends on installation composition and a supplied management/runtime factory; its presence in a dispatcher does not imply a complete automatic provider workflow. `/api/v1/integrations/*` is absent.

MCP exposes the three tools `semantic_search`, `semantic_concepts`, `semantic_describe` through `SemanticTools` and the MCP listener. Native provider contracts are `ProviderClient.context`, `bootstrap`, `submit`, `status`, `registerInstance`, `heartbeat`, `inspectInstance`, `deregister` and `close`, plus `SemanticDescriptionBuilder`. The setup CLI exposes `list`, `plan`, `validate`, `apply`, `show`, `verify`. Internal application interfaces include `IntegrationAdapter.normalize`, `AcquisitionAuthority`, `AuthorizedAcquisition`, `CatalogSemanticAssessment`, `EnterpriseKnowledgeStore`, `RegistrationService` factories, runtime store and discovery routes. Manual import orchestration, manual mapping, manual publication, integration management, unified automatic qualification and Studio are intentionally absent; their historical records are not operational interfaces.

### Qualification boundaries and limitations

The retained suite exercises engine model/loader/query/reasoning/SHACL behavior, installed ontology editions and domain isolation, English-3 matching and ambiguity, TDB2 transaction/restart/concurrency cases, JWT and authorization, discovery ranking/deadlines, acquisition/adapters, provider SDK, registration/registry, runtime and MCP foundations. This evidence is scoped to the test fixtures and does not establish a complete operational provider startup, unified qualification, governance, triage, confirmation or publication lifecycle. Those are intentional cleanup absences or future product requirements. Canonical uniqueness, identity evolution and semantic association lifecycle have partial primitives and incomplete end-to-end qualification; residual registry/registration/runtime/integration coupling and protocol composition are architectural debt. The reflective final-field mutation warning in persistence tests and Maven's deprecated Unsafe use are toolchain compatibility warnings, not a reported test failure. Packaged installation, independent protocol client, performance, cold restart and disaster recovery qualifications remain separate from this Surefire run.

| Retained foundation | Result and direct retained regression entry points | Unqualified scope |
| --- | --- | --- |
| Universal Semantic Metamodel; Jena; RDF/OWL; SHACL; ARQ/SPARQL; scoped reasoning; Semantic References and relationships | **VERIFIED** within fixtures: engine `*ModelIntegrationTest`, `SemanticEngineAcceptanceTest`, `ShaclValidationEngineTest`, `SparqlQuery*Test`, `Reasoning*Test`, `SemanticReferenceVerifier` consumers | OWL consistency beyond supported profile and general semantic identity evolution are **PARTIALLY VERIFIED** |
| Domain independence, ontology loading/editions/composition/local imports; FIBO, BIAN, Insurance, Industrial and isolation | **VERIFIED** within installed fixtures: `Ontology*Test`, `ExternalOntologyDependenciesTest`, model integration and integration vocabulary tests | Arbitrary external edition combinations **NOT_RUN** |
| English-3 deterministic matching, grounding, candidates, ambiguity, explainability, workflow independence and enterprise vocabulary | **VERIFIED**: `MatchingEligibilityTest`, `ComparativeDiscriminationTest`, `EnterpriseMatchingIndexTest`, `EnglishCatalogAssessmentTest` | Unified semantic qualification lifecycle **NOT_IMPLEMENTED** |
| TDB2, transactions, named graphs, owner lock, immutable snapshots, revisions, concurrency, shutdown/restart and recovery primitives | **VERIFIED** by `StoreTest`, `PersistenceExecutionTest`, `TransactionFailureTest`, `Tdb2TermCompatibilityTest`, `AcquisitionStorageTest` | Packaged cold restore/power-loss recovery **NOT_RUN** |
| Authentication, OAuth2/JWT, authorization/RBAC, namespace grants, ownership, separation of duties, deny-by-default and audit | **VERIFIED** in `ResourceServerTest`, `RegistrationTest`, `RegistryTest`, `McpFoundationTest`, acquisition adversarial tests | External issuer and packaged deployment **NOT_RUN** |
| Deterministic discovery, selectors, ranking, explanation, authorization and deadlines | **VERIFIED** in `DiscoveryRequestTest`, `DiscoveryReleaseTest`, `UsageEligibilityTest` and compatibility tests | Independent packaged client and performance qualification **NOT_RUN** |
| Provider/instance identity, leases/heartbeats, native provider, OpenAPI/MCP/A2A, original contract and acquisition authority/receipt/source/revision | **VERIFIED** for primitives by `ProviderSdkTest`, `MemoryRuntimeStoreTest`, `AcquisitionTest`, `AcquisitionStorageTest`, `OpenApiAdapterTest`, `McpCatalogAdapterTest`, `A2aCardAdapterTest`, `McpTransportTest` | Complete startup registration **PARTIALLY VERIFIED**; automatic integration workflow **NOT_IMPLEMENTED** |
| Enterprise concepts/capabilities, provider-free authoring, canonical identities, revisions, snapshots, namespace policy, reviews, confirmation and withdrawal primitives | **PARTIALLY VERIFIED** by `CatalogRegistryTest`, `CapabilityUniquenessTest`, `CanonicalResolutionTest`, `ReviewDefinitionTest`, `RegistryTest`, `RegistrationTest` | Canonical uniqueness/evolution, independent human confirmation and complete publication lifecycle unqualified or **NOT_IMPLEMENTED** |
| REST, MCP Discovery Server, Java SDK, CLI, runtime bootstrap/configuration, ServiceLoader and distribution | **PARTIALLY VERIFIED** by `RegistrationTest`, `McpFoundationTest`, `ProviderSdkTest`, `InstallationTest`, `MemoryRuntimeStoreTest` plus POM and descriptor inspection | Separate packaged integration, CLI installation, performance and recovery **NOT_RUN** |

The table's **VERIFIED** label means that actual retained test cases passed for the named fixtures and contracts, not that every conceivable ontology, deployment or adversarial case was executed. No new semantic artifact or meaning change was made in F; engine/ontology test evidence is the available semantic validation. The separate OWL profile, consistency, SHACL, application decision and historical-edition questions remain bounded by their component specifications and were not recertified as a new ontology qualification. No tests were disabled to obtain this result.

### Complete retained unit-test execution and Surefire channel

Java was Temurin OpenJDK `27.0.1.0.2+1` (Eclipse Adoptium); Maven was Apache Maven `3.9.11`. With `JAVA_HOME` and `PATH` set to that JDK, the exact root command was `mvn -B clean test`, without exclusions, skip flags or assertion changes. The captured output is `%TEMP%/karabakom-batch-f-clean-test.log`; the generated XML evidence is `libraries/*/target/surefire-reports/TEST-*.xml`. The Maven reactor summary reports **26 projects succeeded, 0 failed, BUILD SUCCESS, 08:11 min**. All **67** generated Surefire XML test suites were parsed individually: **942 tests executed, 942 passed, 0 failures, 0 errors, 0 skipped**; sum of suite-reported execution time is **450.789 seconds** (the Maven wall time includes compilation and other work). **17** class names end in `IntegrationTest` and account for **99** tests; these ran through Surefire as part of this reactor, not as a separate packaged integration qualification. Other suites may also exercise integration behavior. The historical 992-test count is not an acceptance threshold; the smaller retained suite reflects the accepted workflow-test removals and consolidation recorded above.

The captured Maven output contains no `corrupt` or `dumpstream` warning. No `.dump` or `.dumpstream` was generated in the reactor's library trees. The Surefire XML reports have no failed/error/skipped suites and no fork-channel diagnostic; the previously observed corrupted-channel warning is absent in this complete run. Java 27 did emit unrelated deprecated `sun.misc.Unsafe`/reflective final-field warnings (Maven tooling and reflection in persistence/registry tests), an engine test deprecation compile warning, and SLF4J no-provider notices in selected test modules. They did not suppress tests or compromise the reported Surefire channel, but reflective final-field mutation is a future JDK compatibility limitation.

This is retained reactor test qualification, **not Full Qualification**. Separate packaged installation/integration, independent MCP or REST protocol-client, sustained performance, process restart, controlled restore, power-loss and disaster recovery qualifications were **NOT_RUN** in F. Existing reusable recovery primitives have unit/regression evidence, but no new recovery certification is claimed. No applicable test was found disabled through `@Disabled`, `@Ignore` or Maven skip configuration in the retained test inventory from D; this run reports zero skips.

### Runtime dependency measurement

After the successful test, `mvn -B dependency:tree` ran against all 26 reactor projects and succeeded in 1.336 seconds. Its output is `%TEMP%/karabakom-batch-f-dependency-tree.log`. Counting distinct external `groupId:artifactId:version` entries with Maven `compile` or `runtime` scope across all tree sections yields **59 unique runtime dependencies**; the resolved test closure adds **8 test-only coordinates**. There are **12 unique direct external runtime declarations** and **47 transitive runtime coordinates**. Maven scope is the classification used here; it does not claim each artifact is loaded in every process. `mcp-server` directly declares `integration` with `runtime` scope so that registry's `ServiceLoader<CatalogSemanticAssessment>` finds `EnglishCatalogAssessment`; `slf4j-simple` is also direct runtime scope. JUnit 5.13.4 is direct test scope. No dependency was changed in F.

The direct external runtime coordinates are `com.google.code.gson:gson:2.15.0`, `com.nimbusds:nimbus-jose-jwt:10.9.1`, `io.modelcontextprotocol.sdk:mcp-core:2.2.0`, `io.modelcontextprotocol.sdk:mcp-json-jackson3:2.2.0`, `io.openapiprocessor:openapi-parser:2026.3`, `org.apache.jena:jena-arq:6.3.0`, `org.apache.jena:jena-shacl:6.3.0`, `org.apache.jena:jena-tdb2:6.3.0`, `org.eclipse.jetty.ee11:jetty-ee11-servlet:12.1.15`, `org.slf4j:slf4j-api:2.0.20`, `org.slf4j:slf4j-simple:2.0.20` (runtime scope), and `org.yaml:snakeyaml:2.7`. The test-only coordinates are `org.apiguardian:apiguardian-api:1.1.2`, `org.junit.jupiter:junit-jupiter:5.13.4`, `org.junit.jupiter:junit-jupiter-api:5.13.4`, `org.junit.jupiter:junit-jupiter-engine:5.13.4`, `org.junit.jupiter:junit-jupiter-params:5.13.4`, `org.junit.platform:junit-platform-commons:1.13.4`, `org.junit.platform:junit-platform-engine:1.13.4`, and `org.opentest4j:opentest4j:1.3.0`. The complete 59-coordinate runtime closure follows, making the count reproducible from this report as well as the command log.

- `com.apicatalog:titanium-jcs:1.1.1`
- `com.apicatalog:titanium-json-ld:1.7.0`
- `com.apicatalog:titanium-rdf-api:1.0.0`
- `com.apicatalog:titanium-rdf-n-quads:1.0.2`
- `com.ethlo.time:itu:1.14.0`
- `com.fasterxml.jackson.core:jackson-annotations:2.22`
- `com.github.andrewoma.dexx:collection:0.7`
- `com.github.ben-manes.caffeine:caffeine:3.3.1`
- `com.google.code.gson:gson:2.15.0`
- `com.google.errorprone:error_prone_annotations:2.50.0`
- `com.google.protobuf:protobuf-java:4.36.2`
- `com.networknt:json-schema-validator:3.0.8`
- `com.nimbusds:nimbus-jose-jwt:10.9.1`
- `commons-codec:commons-codec:1.23.0`
- `commons-io:commons-io:2.22.0`
- `io.modelcontextprotocol.sdk:mcp-core:2.2.0`
- `io.modelcontextprotocol.sdk:mcp-json-jackson3:2.2.0`
- `io.openapiprocessor:io-interfaces:2026.3`
- `io.openapiprocessor:json-schema-validator:2026.3`
- `io.openapiprocessor:openapi-parser:2026.3`
- `io.projectreactor:reactor-core:3.9.0`
- `jakarta.servlet:jakarta.servlet-api:6.1.0`
- `org.apache.commons:commons-collections4:4.6.0`
- `org.apache.commons:commons-compress:1.28.0`
- `org.apache.commons:commons-csv:1.14.1`
- `org.apache.commons:commons-lang3:3.22.0`
- `org.apache.jena:jena-arq:6.3.0`
- `org.apache.jena:jena-base:6.3.0`
- `org.apache.jena:jena-core:6.3.0`
- `org.apache.jena:jena-dboe-base:6.3.0`
- `org.apache.jena:jena-dboe-index:6.3.0`
- `org.apache.jena:jena-dboe-storage:6.3.0`
- `org.apache.jena:jena-dboe-transaction:6.3.0`
- `org.apache.jena:jena-dboe-trans-data:6.3.0`
- `org.apache.jena:jena-iri3986:6.3.0`
- `org.apache.jena:jena-langtag:6.3.0`
- `org.apache.jena:jena-shacl:6.3.0`
- `org.apache.jena:jena-tdb2:6.3.0`
- `org.apache.thrift:libthrift:0.25.0`
- `org.checkerframework:checker-qual:4.4.0`
- `org.eclipse.jetty.ee11:jetty-ee11-servlet:12.1.15`
- `org.eclipse.jetty:jetty-http:12.1.15`
- `org.eclipse.jetty:jetty-io:12.1.15`
- `org.eclipse.jetty:jetty-security:12.1.15`
- `org.eclipse.jetty:jetty-server:12.1.15`
- `org.eclipse.jetty:jetty-session:12.1.15`
- `org.eclipse.jetty:jetty-util:12.1.15`
- `org.glassfish:jakarta.json:2.0.1`
- `org.jspecify:jspecify:1.0.1`
- `org.reactivestreams:reactive-streams:1.0.4`
- `org.roaringbitmap:RoaringBitmap:1.6.29`
- `org.slf4j:jcl-over-slf4j:2.0.20`
- `org.slf4j:slf4j-api:2.0.20`
- `org.slf4j:slf4j-simple:2.0.20`
- `org.snakeyaml:snakeyaml-engine:3.0.1`
- `org.yaml:snakeyaml:2.7`
- `tools.jackson.core:jackson-core:3.2.4`
- `tools.jackson.core:jackson-databind:3.2.4`
- `tools.jackson.dataformat:jackson-dataformat-yaml:3.2.4`

### Final cleanup measurements

The AR.0 column is the historical baseline recorded at the start of this report. For F, Maven project count is the 26 successful reactor summary entries. Production/test file counts cover `libraries/**/src/main/java/**/*.java` and `libraries/**/src/test/java/**/*.java`; lines are nonblank physical lines counted with PowerShell `Get-Content | Measure-Object -Line`, matching the earlier AR.0 convention. Documentation covers `docs/**/*.md` only, including this consolidated report. Executed tests are the sum of all post-clean `TEST-*.xml` suite attributes. Runtime dependencies are unique external `groupId:artifactId:version` entries in the resolved Maven dependency tree with `compile` or `runtime` scope, counted once across the reactor. The baseline runtime count was not available.

| Metric | AR.0 baseline | AR.0.1 final | Delta |
| --- | ---: | ---: | ---: |
| Maven projects | 26 | 26 | 0 |
| Production Java files | 175 | 166 | -9 |
| Production Java lines | 24,346 | 21,177 | -3,169 |
| Test Java files | 89 | 75 | -14 |
| Test Java lines | 22,259 | 17,604 | -4,655 |
| Markdown documents under `docs/` | 183 | 167 | -16 |
| Documentation lines | 15,561 | 14137 | -1424 |
| Executed tests | 992 | 942 | -50 |
| Runtime dependencies | NOT_AVAILABLE | 59 | NOT_AVAILABLE |

Suite distribution is engine 33 classes/515 tests, integration 17/191, persistence 4/82, security 1/32, discovery 5/29, MCP server 1/19, provider SDK 1/19, setup 1/18, registry 2/18, runtime 1/10 and registration 1/9. Duration and ontology artifacts contain no Surefire test classes; their behavior/resources are exercised by consuming module tests. This distribution documents relevant test coverage for every library row above; the exact suites appear in the generated XML directories and the retained test inventory in Batch D.

### Maintenance, review, integrity and overall disposition

Batch F changed this consolidated report only. The report was checked against the actual POM declarations, retained production entry points, generated Surefire reports, captured Maven output, dependency tree and active storage/semantic specifications. Targeted searches found no obsolete production workflow references or route. No new dependency, configuration, source code, test, ontology or architectural component was added, and no unrelated maintainer change was edited. Author self-review inspected the new Batch F section and its evidence. An independent critical-change review was unavailable in this single-agent batch; this is a review limitation, not a claim that one occurred.

The recovery snapshot `C:\Users\fazzini\karabakom-ar-0-1-recovery-20261208` exists. Initial and final HEAD are `fae169f72320822e1bab6752263cf53340581aa4`, branch `main`; the index retains 1,034 entries, zero staged paths and identical raw SHA-256 `5F0FF1B9231508B6B8F5AD3665802A3B62EA527EE70BD51310297D528B520438`. Identical raw bytes establish identical paths, object IDs, modes, stages and flags for this batch. `GIT_OPTIONAL_LOCKS=0` was used for read-only inspection. `git diff --check` exited 0; the untracked report was separately checked for trailing whitespace. Git emitted line-ending conversion notices for existing working-tree paths, but no diff-check finding. No index manipulation, staging, commit, push, branch switch or history rewrite occurred.

Verification accounting: complete retained reactor and XML reconciliation **PASS**; targeted removal and reactor consistency **PASS**; Surefire corrupted-channel check **PASS**; dependency inventory **PASS**; semantic regression within retained tests **PASS** with the stated scope; repository integrity/recovery presence **PASS**; packaged integration, performance, independent protocol-client and recovery certification **NOT_RUN**; full qualification **NOT_RUN**; complete automatic provider registration, unified qualification and publication lifecycle **NOT_IMPLEMENTED** by the authorized cleanup. No unresolved cleanup defect was found. The separate qualifications and incomplete lifecycle do not violate this AR.0.1 acceptance scope and remain explicitly recorded for the maintainer's later architectural decisions.

**Batch F: PASS. Definitive AR.0.1 disposition: PASS.** This disposition qualifies the retained technological foundation under the stated AR.0.1 criteria and the historical Batch A maintainer exception. It does not approve the future architecture, a replacement roadmap, or a full operational product lifecycle.
