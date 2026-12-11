# AR.7.1 test suite reengineering and coverage preservation

## Status and scope

AR.7.1 is **IN PROGRESS**. The maintainer accepted the AR.7 functional and performance implementation checkpoint at `fd2496376d092b6db18e591b359a431506769ec8` and authorized this phase. AR.7 remains **IN PROGRESS** until separately authorized AR.7.2 Full Qualification and independent review pass. The administrative listing benchmark retains its documented limitation: equivalent request inputs but different baseline and current response sizes. This record covers ordinary reactor tests only; it does not start packaged, recovery, performance, or independent-review qualification campaigns.

## Baseline

The entry working tree and staged inventory were empty; HEAD was `fd2496376d092b6db18e591b359a431506769ec8`. Both runs used Windows 11, Maven 3.9.11, Temurin 27.0.1.0.2 explicitly through `JAVA_HOME` and `PATH`, and `mvn -o -B clean test` from the reactor root. The baseline command passed in 639.47 seconds (Maven reported 10:37). All 23 reactor projects succeeded. Surefire reported 1,021 executed invocations, zero failures, zero errors and zero skips in 80 report classes. There were 83 Java test source files and 21,415 physical source lines. The 973 distinct class/method display identities are fewer than the invocations because names recur in separate reactor modules and parameterized cases; the executed invocation total is the comparison measure.

The highest class durations in the baseline were Server `RegistryTest` 234.03 s (22 tests), `RegistrationTest` 37.59 s in Server and 30.08 s in Registry, Integration `McpTransportTest` 36.36 s, Engine `KnowledgeGraphIntegrationTest` 35.69 s and `ConceptExplorerIntegrationTest` 34.20 s, and Persistence `StoreTest` 34.60 s. These class times include fixture work and are not additive estimates of reactor wall time. Source inspection found 38 `new Installation` sites, 79 `Tdb2KnowledgeStore.create` sites, 13 `SemanticEngine.open` sites, 14 `KnowledgeGraphBuilder` sites, 28 `RSAKeyGenerator` sites and 17 `ProcessBuilder` sites across Java test files. These are static call sites, not executed initialization counts. The Maven and Surefire outputs do not reliably attribute process peak memory, JVM launches, Server starts, Jena initializations or TDB2 creations; no before/after resource reduction is claimed for those measures.

## Redundancy assessment and implemented consolidation

The Server production publication and discovery test used two wrapper methods for the same `externalOriginPublication` body. They are now one parameterized test with independently executed MCP and A2A invocations. Its origin-specific adapter, protocol version, assertions and fresh installation remain intact. Twelve Server test paths generated a separate 2048-bit RSA key with the same `test` key ID, even though key rotation was not their subject. They now reuse one class-scoped process-local signing key while keeping a fresh temporary installation, public-key file, verifier and authorization context for each case. Tests with distinct key IDs retain their distinct keys. No test or assertion was removed, disabled or given a longer timeout.

Fresh ontology loads, stores and Server processes were retained where they establish offline import closure, ownership, restart, transaction isolation, interrupted-publication recovery or distinct negative/security decisions. In the current Server report, `timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes` alone took 121.98 s: it deliberately holds a protected write until the production persistence deadline, so shortening its wait without an equivalent timeout mechanism would remove the observed recovery decision. The graph performance samples remain in the ordinary suite because they supply current executable resource observations. No Maven module, testing framework, production behavior or persisted format changed. Parallel execution was not enabled: these suites mutate global proxy or JVM state, use ephemeral ports and exercise real store ownership; no isolated subset was shown to be deterministic under concurrency.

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

## Before/after measurement

| Measure | Baseline | Current | Interpretation |
| --- | ---: | ---: | --- |
| Executed test invocations | 1,021 | 1,021 | Preserved; zero failures, errors or skips in each run |
| Surefire report classes | 80 | 80 | Preserved |
| Java test source files | 83 | 83 | Preserved |
| Java test source lines | 21,415 | 21,420 | Five more lines for shared setup and parameterization |
| Clean reactor wall time | 639.47 s | 640.80 s | 1.33 s slower; no demonstrated runtime gain |
| Sum of Surefire class times | 621.39 s | 623.30 s | 1.91 s slower; sensitive to machine variation |
| Server `RegistryTest` class time | 234.03 s | 247.33 s | 13.30 s slower in the second run; does not support a speed claim |
| `RSAKeyGenerator` source call sites | 28 | 17 | Eleven fewer static sites; twelve formerly repeated `test` key generations now share one class setup |
| Installation, TDB2, Engine, graph builder and process source sites | 38, 79, 13, 14, 17 | 38, 79, 13, 14, 17 | No reduction |

The before/after Surefire case-identity comparison found exactly four differences: baseline `RegistryTest#mcpProductionPublicationAndDiscovery` and `#a2aSupplementedProductionPublicationAndDiscovery` became parameterized `#externalProductionPublicationAndDiscovery(String)[1]` (MCP) and `[2]` (A2A). The number of executed cases and the number of unique display identities both stayed at 1,021 and 973 respectively. The same test body, origin data and assertions ran in both cases. Sample graph measurement output in the two runs provides per-case heap and CPU observations, but it does not establish a reactor-wide resource bound or improvement. No comparable count of actual JVM/Server launches or Jena/TDB2 creations was captured. The available measurements therefore do not support the requested resource-consumption comparison beyond unchanged source sites.

## Verification and recommendation

Baseline and post-change ordinary reactors are **PASS** on the stated Java and checkout inputs. The requirement witness and executed-case comparison is **PASS** for this limited edit. `git diff --check` and author self-review are **PASS**. Packaged, historical recovery, specialized performance and independent review are **NOT_RUN**, reserved for AR.7.2. No independent review of this AR.7.1 change was available; this review is by the author. AR.7.1 acceptance is **not recommended**: the suite still takes about 10:40, no total runtime improvement or repeated installation/Server/Jena/TDB2 reduction was demonstrated, and resource initialization was not measured dynamically. The phase remains open for further safe fixture consolidation and a measured before/after result. This recommendation does not reopen the accepted AR.7 functional and performance checkpoint or authorize AR.7.2.
