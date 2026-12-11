# AR.7.1 test suite reengineering and coverage preservation

## Status and scope

AR.7.1 is **ACCEPTED WITH DOCUMENTED LIMITATIONS** based on commit `26f30fe61b65319b1e8d19683744313a88521e2a`, this report and independent static review. The maintainer accepted the AR.7 functional and performance implementation checkpoint at `fd2496376d092b6db18e591b359a431506769ec8` and authorized this phase. AR.7 remains **IN PROGRESS** until the now-authorized AR.7.2 Full Qualification and independent review pass. The administrative listing benchmark retains its documented limitation: equivalent request inputs but different baseline and current response sizes. This record covers ordinary reactor tests and a focused extended-timeout check; it does not start the complete packaged, recovery, performance, historical compatibility or independent-review campaigns reserved for AR.7.2.

## Baseline

The entry working tree and staged inventory were empty; HEAD was `fd2496376d092b6db18e591b359a431506769ec8`. Both runs used Windows 11, Maven 3.9.11, Temurin 27.0.1.0.2 explicitly through `JAVA_HOME` and `PATH`, and `mvn -o -B clean test` from the reactor root. The baseline command passed in 639.47 seconds (Maven reported 10:37). All 23 reactor projects succeeded. **Corrected inventory:** the active reactor executed 973 invocations, with zero failures, errors or skips, in 73 Surefire report classes. There were 83 Java test source files and 21,415 physical source lines. The initial 1,021/80 inventory mistakenly included 48 stale test results in seven report classes under `libraries/karabakom-discovery`, `libraries/karabakom-registration` and `libraries/karabakom-runtime`, which are not reactor modules. Those directories contain no current test sources. The correction affects inventory and traceability counts, not Maven's measured reactor duration. Subsequent counts include only reactor modules declared in the root and ontology POMs.

The highest class durations in the baseline were Server `RegistryTest` 234.03 s (22 tests) and `RegistrationTest` 37.59 s, Integration `McpTransportTest` 36.36 s, Engine `KnowledgeGraphIntegrationTest` 35.69 s and `ConceptExplorerIntegrationTest` 34.20 s, and Persistence `StoreTest` 34.60 s. These class times include fixture work and are not additive estimates of reactor wall time. Source inspection found 38 `new Installation` sites, 79 `Tdb2KnowledgeStore.create` sites, 13 `SemanticEngine.open` sites, 14 `KnowledgeGraphBuilder` sites, 28 `RSAKeyGenerator` sites and 17 `ProcessBuilder` sites across Java test files. These are static call sites, not executed initialization counts. The Maven and Surefire outputs do not reliably attribute process peak memory, JVM launches, Server starts, Jena initializations or TDB2 creations; no before/after resource reduction is claimed for those measures.

## Redundancy assessment and implemented consolidation

The Server production publication and discovery test used two wrapper methods for the same `externalOriginPublication` body. They are now one parameterized test with independently executed MCP and A2A invocations. Its origin-specific adapter, protocol version, assertions and fresh installation remain intact. Twelve Server test paths generated a separate 2048-bit RSA key with the same `test` key ID, even though key rotation was not their subject. They now reuse one class-scoped process-local signing key while keeping a fresh temporary installation, public-key file, verifier and authorization context for each case. Tests with distinct key IDs retain their distinct keys. No test or assertion was removed, disabled or given a longer timeout.

Fresh ontology loads, stores and Server processes were retained where they establish offline import closure, ownership, restart, transaction isolation, interrupted-publication recovery or distinct negative/security decisions. In the current Server report, `timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes` alone took 121.98 s: it deliberately holds a protected write until the production persistence deadline, so shortening its wait without an equivalent timeout mechanism would remove the observed recovery decision. The graph performance samples remain in the ordinary suite because they supply current executable resource observations. No Maven module, testing framework, production behavior or persisted format changed. Parallel execution was not enabled: these suites mutate global proxy or JVM state, use ephemeral ports and exercise real store ownership; no isolated subset was shown to be deterministic under concurrency.

## Substantial reengineering checkpoint

The public Registry path fixes the persistence wait at 120 seconds. `PersistenceExecution` already accepts an explicit deadline within the Persistence module; no test-only override exists at the Registry boundary. The original Registry timeout test is retained under the `extended-timeout` JUnit tag and Server Maven profile. Ordinary Server regression excludes that one production-duration case. The profile executed it separately and passed in a 132.52-second focused reactor run (Server module 2:05); AR.7.2 must run it, and its time is part of Full Qualification rather than an efficiency saving. The ordinary suite retains the Registry caller-interruption model-lifetime case and `PersistenceExecutionTest` short-deadline cases. The borrowed-deadline case now checks that a real Jena model remains open during protected work and closes only after release; its focused run passed in 0.364 seconds.

`McpTransportTest` previously called `AcquisitionTest.tlsFixture` in each relevant invocation, generating a CA and certificate with seven `keytool` child processes each time. It now creates one valid and one expired immutable TLS fixture for the class. Each test still uses its own credential directory, listener socket, port and negative assertion. The 13-case class passed twice with experimental test-level parallelism (11.22 s and 10.42 s versus 37.51 s in the preceding complete reactor). A sequential run with fixture reuse passed in 11.72 s. Class-level parallelism was removed before final verification because another Integration test uses a mutable JVM-wide proxy selector, and the full-run instrumentation showed interleaved certificate launches. No test-level parallel setting remains enabled.

`StoreTest` now prepares one validated native installation lock at class setup and copies its immutable lock bytes to each test's fresh directory. It keeps per-test YAML, TDB2 creation, mutable state, transaction ownership and reopen assertions. No claim is made for faster TDB2 creation.

The final serialized reactor measured 53 Store lock copies from one `Installation.apply` and all 59 Store cases passed in 25.92 s. The previous checkpoint's Store class took 34.60 s; the intermediate 51.12 s result shows run-to-run variation. The unchanged helper call graph had one `Installation.apply` for each of those 53 fixture requests before consolidation, so this change removes 52 repeated setup applications. Each TDB2 store still opens independently. In the final Integration class, `McpTransportTest` measured 14 actual `keytool` process starts and passed all 13 cases in 8.882 s. The preceding test body created eight TLS fixtures (seven `keytool` launches each); this checkpoint creates two. The baseline 56-launch figure is reconstructed from that executed control flow, rather than a recorded baseline process counter.

| Ordinary reactor measure | Original AR.7.1 baseline | Previous checkpoint | Current serialized run |
| --- | ---: | ---: | ---: |
| Wall time, `mvn -o -B clean test` | 639.47 s | 640.80 s | 292.11 s |
| Active-reactor Surefire invocations | 973 | 973 | 972 |
| Active-reactor report classes | 73 | 73 | 73 |
| Java test files / physical lines | 83 / 21,415 | 83 / 21,420 | 83 / 21,459 |
| Server `RegistryTest` | 234.03 s | 247.33 s | 65.06 s, one extended case moved |
| Integration `McpTransportTest` | 36.36 s | 37.51 s | 8.882 s |
| Persistence `StoreTest` | 34.60 s | 34.60 s | 25.92 s |

The current ordinary count is one lower solely because the original real-duration Registry timeout is in the mandatory extended campaign. Ordinary plus that campaign executes 973 invocations. The extended campaign passed in 132.52 s including its reactor prerequisites; adding that focused run to ordinary wall time gives 424.63 s of measured commands, but it does not represent AR.7.2 Full Qualification time and cannot be compared as an overall product qualification speedup. Other packaged, performance and historical campaigns remain unrun. Source lines increased because the campaign selection, fixture ownership and measurement code are explicit; this checkpoint reduces repeated execution work but has not reduced physical source size.

Scenario review found that Registry approval variants, Native/OpenAPI/MCP/A2A lifecycle paths, Store rollback/concurrency cases, and TLS/DNS negative cases distinguish different outcomes or trust boundaries. They remain executable. Stale Surefire reports in removed modules were excluded from inventory, not treated as removable current tests. No executable case was deleted without equivalent coverage.

| Campaign | Current entry point and AR.7.2 obligation |
| --- | --- |
| Ordinary regression | `mvn -o -B clean test`, Server `extended-timeout` tag excluded; records all other executable cases |
| Extended timeout and recovery | `mvn -o -B -Pextended-timeout -pl libraries/karabakom-server -am '-Dtest=RegistryTest#timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes' '-Dsurefire.failIfNoSpecifiedTests=false' test`; mandatory in AR.7.2 |
| Packaged integration | Existing `tests/packaging/verify.py`; reserved for AR.7.2 |
| Specialized performance | Retained performance fixtures and applicable packaged measurements; reserved for AR.7.2 |
| Historical compatibility | Existing retained-original upgrade harness and evidence; reserved for AR.7.2 |

## Requirement-to-test traceability

| Approved coverage | Executable witnesses before and after this change |
| --- | --- |
| Semantic matching and canonical uniqueness | `SemanticMatcherTest`, `CapabilityUniquenessTest`, `CanonicalResolutionTest` |
| Ontology and SHACL validation | `ValidationCompositionIntegrationTest`, `KnowledgeGraphIntegrationTest`, `GovernanceModelIntegrationTest` |
| Four-origin automatic registration | `RegistryTest` Native admission, OpenAPI and four-origin listing cases; MCP and A2A publication cases now parameterized; `RegistrationTest` |
| Semantic compilation and publication | `NormalizedTechnicalContractTest`, `RegistryTest` publication and discovery cases |
| Independent human confirmation | `RegistryTest#independentHumanApprovalCanPrecedeApplicationPublication`, `interactiveConfirmationInvokesGovernedPublisher` |
| Authorization and tenant isolation | `ResourceServerTest`, `AuthorizedSupplementTest`, `RegistryTest#tlsManagementUsesSeparateGrantsAndProtectsExistence` |
| Private Exception Triage and supplementation | `NormalizedTechnicalContractTest`, `AuthorizedSupplementTest`, `RegistryTest` acquired-origin cases |
| Discovery and runtime behavior | `DiscoveryRequestTest`, `DiscoveryReleaseTest`, `ContractCompatibilityTest`, `RegistryTest` production discovery cases |
| Immutable technical and semantic revisions | `StoreTest#immutableDefinitionsAndRollbackSurviveReopen`, `RegistryTest#fourthProviderAndOfferingWithdrawalPreserveExactHistory` |
| Replay, restart and interrupted-publication recovery | `RegistryTest#governedPublicationAndRecovery`, `restartRechecksProviderAndPolicyBeforePublication`, `StoreTest` interrupted-close and reopen cases |
| Concurrent changes and transaction consistency | `StoreTest` concurrent publication and racing readers/writers cases, `RegistryTest#incompatibleConcurrentPublicationsPreserveOneDefinition` |
| Performance and resource bounds | `KnowledgeGraphIntegrationTest#reportsIndicativeAggregateAndDatasetMeasurements`, `ConceptExplorerIntegrationTest#exploresRealKnowledgeOfflineAndReportsIndicativeMeasurements`, `RegistryTest` bounded listing and discovery cases |
| Persisted-data compatibility | `StoreTest#immutableDefinitionsAndRollbackSurviveReopen`, `PersistenceExecutionTest`; retained historical compatibility evidence remains in its original reports, with full retained-original qualification reserved for AR.7.2 |

This matrix identifies executable witnesses, not a claim that the ordinary reactor alone completes AR.7 qualification. Distinct authorization, semantic rejection, rollback and recovery cases are retained. The two renamed lifecycle invocations are mapped by origin in the final Surefire comparison.

## Previous checkpoint measurement

| Measure | Baseline | Current | Interpretation |
| --- | ---: | ---: | --- |
| Executed test invocations in active reactor | 973 | 973 | Preserved in the prior checkpoint; zero failures, errors or skips in each run |
| Surefire report classes in active reactor | 73 | 73 | Preserved in the prior checkpoint |
| Java test source files | 83 | 83 | Preserved |
| Java test source lines | 21,415 | 21,420 | Five more lines for shared setup and parameterization |
| Clean reactor wall time | 639.47 s | 640.80 s | 1.33 s slower; no demonstrated runtime gain |
| Sum of Surefire class times | 621.39 s | 623.30 s | 1.91 s slower; sensitive to machine variation |
| Server `RegistryTest` class time | 234.03 s | 247.33 s | 13.30 s slower in the second run; does not support a speed claim |
| `RSAKeyGenerator` source call sites | 28 | 17 | Eleven fewer static sites; twelve formerly repeated `test` key generations now share one class setup |
| Installation, TDB2, Engine, graph builder and process source sites | 38, 79, 13, 14, 17 | 38, 79, 13, 14, 17 | No reduction |

The before/after Surefire case-identity comparison found exactly four differences: baseline `RegistryTest#mcpProductionPublicationAndDiscovery` and `#a2aSupplementedProductionPublicationAndDiscovery` became parameterized `#externalProductionPublicationAndDiscovery(String)[1]` (MCP) and `[2]` (A2A). The active reactor executed 973 cases in both runs. The same test body, origin data and assertions ran in both cases. Sample graph measurement output in the two runs provides per-case heap and CPU observations, but it does not establish a reactor-wide resource bound or improvement. No comparable count of actual JVM/Server launches or Jena/TDB2 creations was captured. The available measurements therefore do not support the requested resource-consumption comparison beyond unchanged source sites.

## Previous checkpoint disposition

Baseline and first-checkpoint ordinary reactors were **PASS** on the stated Java and checkout inputs. The requirement witness and executed-case comparison was **PASS** for that limited edit. `git diff --check` and author self-review were **PASS**. Packaged, historical recovery, specialized performance and independent review were **NOT_RUN**, reserved for AR.7.2. The first-checkpoint recommendation was **not to accept** AR.7.1 because its ordinary suite still took about 10:40 and repeated infrastructure setup had not decreased. That recommendation is superseded by the substantial checkpoint below; the historical result remains intact.

## Current verification and acceptance recommendation

The final serialized ordinary reactor is **PASS**: `mvn -o -B clean test`, Temurin 27.0.1.0.2, 292.11 s, 972 active-reactor invocations in 73 classes, with zero failures, errors or skips. The first substantial intermediate ordinary run was also **PASS** in 408.44 s; its test-level parallel experiment was removed before the final run. The separate mandatory extended Registry timeout case is **PASS** under `-Pextended-timeout` in 132.52 s for its focused reactor, including 2:05 in Server. `McpTransportTest` is **PASS** in two focused concurrent experiments (13 cases, 11.22 s and 10.42 s) and one focused sequential experiment (13 cases, 11.72 s); the final serialized reactor measured 8.882 s. Maven reactor `mvn -o -B -T 2 clean test` is **PASS** at 265.09 s with the same 972 ordinary invocations. It is an experiment, not the default: only one complete `-T 2` run has been observed, and its 27.02 s difference from the serialized run cannot be isolated from machine variation. No test-level parallelism remains enabled.

The active-reactor case-identity comparison against the baseline found only the two previously mapped MCP/A2A parameterized names, the renamed strengthened `PersistenceExecutionTest#borrowedDeadlineWaitsForTaskReleaseAndPreservesModel`, and the Registry timeout case moved to the mandatory extended campaign. No other original case disappeared. The strengthened persistence case and the Registry interruption case retain fast ordinary checks for deadline versus interruption, unknown outcome and model lifetime. Current requirement coverage remains as mapped above; the exact public Registry deadline decision is covered in the extended campaign. Test source size increased to 21,459 physical lines, so source-size reduction is **not achieved**.

Actual fixture observations from the final ordinary run are 53 Store lock copies with one validated `Installation.apply`, and 14 MCP `keytool` child starts for two shared TLS fixtures. Their previous executed counts are reconstructed from the unchanged per-case call paths (53 applications and eight TLS fixture builds with seven child starts each), not from a baseline process counter. TDB2 store creation and Server starts were intentionally retained for isolation and restart semantics. Whole-reactor JVM/Server start counts, Jena/TDB2 initialization counts and comparable peak resource consumption remain **NOT_RUN** as dynamic before/after measurements; the previous baseline did not record them and the current log does not supply a like-for-like attribution. The graph measurement fixtures still ran and passed, but their process CPU and heap samples are not a reactor-wide resource comparison.

`git diff --check`, affected source review and documentation consistency checks are **PASS**. This is author self-review; the independent static review of `bbbd621b8c2c52b6648d6623acd9838bb22dcf86` covers the prior checkpoint, not this change. Packaged, specialized performance, historical compatibility and independent AR.7 review remain **NOT_RUN** for AR.7.2. The acceptance recommendation is **continue AR.7.1**: ordinary regression is materially faster and executed coverage is preserved across its required campaigns, but the requested whole-suite initialization/resource accounting and source-complexity reduction are incomplete. Do not begin AR.7.2, AR.8 or AR.9 on this record. AR.7 remains IN PROGRESS, and the administrative listing benchmark retains its response-size limitation.

## Definitive maintainer disposition

AR.7.1 is **ACCEPTED WITH DOCUMENTED LIMITATIONS**. All 973 baseline test invocations are retained across 972 ordinary and one mandatory extended case, with zero failures, errors or skips and no production behavior changes. Ordinary regression fell from 639.47 to 292.11 seconds through reduced repeated ontology installation preparation and TLS certificate generation. Source size rose from 21,415 to 21,459 lines; whole-reactor initialization and resource measurements remain incomplete; parallel execution remains experimental and must not be the default. The ordinary improvement is not a Full Qualification speed claim. The earlier recommendation to continue AR.7.1 is superseded by this maintainer decision. AR.7.2 is authorized; AR.7 remains IN PROGRESS until its qualification gate passes.
