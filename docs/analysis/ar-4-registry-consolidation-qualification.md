# AR.4 Registry Consolidation qualification

## Scope and disposition

AR.4 starts from accepted AR.3 commit `c830ce4a572370be3b5499da91fe9268303fc440` on `main`. The maintainer directed Standard Qualification and accepted the AR.3 baseline of 26 reactor projects, 964 tests and 73 suites. AR.3 qualification campaigns were not run separately. No English-3, ontology content, four-origin normalization, stored format or transaction coordinator changed.

**Definitive acceptance recommendation: ACCEPT AR.4.** The final reactor and both targeted packaged consumer checks pass. The independent review required for a critical cross-module change was unavailable; the complete change is author reviewed. AR.5 remains outside this authorization.

## Consolidation

| Boundary | Before AR.4 | After AR.4 |
| --- | --- | --- |
| Java Maven libraries | 12 | 9 |
| Reactor projects, including ontology projects | 26 | 23 |
| Application artifacts | `karabakom-registration`, `karabakom-runtime`, `karabakom-discovery`, `karabakom-registry` | One `karabakom-registry` JAR |
| Functional packages | Distributed across four artifacts | `org.karabakom.registration`, `.runtime`, `.discovery`, `.registry` and `.registry.acquisition` in Registry |
| Storage and transactions | Persistence-owned TDB2 store and one coordinator | Same owner and coordinator |

The three obsolete module POMs and reactor entries were removed. Their 16 production Java files, seven test files and one test resource moved to Registry. Twenty-one moved files are byte identical to the AR.3 versions; `RegistrationService`, `DiscoveryHttp` and `DiscoveryService` changed for explicit wiring. Registry now declares its direct Engine, Setup, Persistence, Security, Integration, Duration, Jena, Gson and SLF4J dependencies. MCP now depends on Registry rather than Discovery. No new module, service, internal HTTP link or event bus was added.

`SemanticRegistry` has an explicit constructor receiving `EnterpriseKnowledgeStore`, `RegistrationInbox`, `RegistryJournal`, `ImportStorage` and `PublishedDescription`; `RuntimeRegistry` receives `PublishedMembership`. Registration uses separately held inbox and journal capabilities. Mapping and authority review use injected journal, inbox and published description capabilities. Production listeners use `SemanticRegistry.fromStorage` to supply the Persistence-owned interfaces at the existing three-argument listener factory boundary. The compatibility constructor retains lazy capability access for storage decorators that implement only the interfaces their use case needs. `DiscoveryService` receives its review capability explicitly; the implicit type-based selection was removed. The existing public package names and HTTP entry points remain available in the Registry JAR.

## Verification

| Check | State | Evidence and scope |
| --- | --- | --- |
| Focused moved suites | PASS | `mvn -o -B -pl libraries/karabakom-registry -am -Dtest=RegistrationTest,MemoryRuntimeStoreTest,DiscoveryRequestTest,MappingCompatibilityTest,UsageEligibilityTest -Dsurefire.failIfNoSpecifiedTests=false test` on Temurin 27.0.1.0.2. Registration, runtime storage and discovery cases pass. |
| Final integrated reactor | PASS | `mvn -o -B clean verify`: 23 projects succeed; **964 tests in 73 suites, zero failures, errors or skips**. MCP dependency convergence passes. Log: system temporary directory `ar4-reactor-accepted.log`. |
| Packaged Native onboarding | PASS | `python -B tests/packaging/verify.py --sdk-native-only` on the final Registry JAR. Provider registration, governance and runtime HTTPS checks pass. Log: `ar4-packaged-native-final.log` in the system temporary directory. |
| Packaged governed Discovery | PASS | `python -B tests/packaging/discovery/qualify.py --scenario governed-discovery` on the final Registry JAR. Authenticated HTTPS discovery, published review, negative visibility, direct invocation, revocation, restart, restored history, rollback and changed grants pass. Log: `ar4-packaged-discovery-accepted.log` in the system temporary directory. The earlier run exposed eager `ImportStorage` casting on a qualified proxy; the corrected run supersedes it. |
| Package dependency boundary | PASS | The packaged MCP `target/lib` contains `karabakom-registry-0.1.0-SNAPSHOT.jar` and none of the three removed application JARs. Registry JAR SHA-256: `BB06F5F705CB18A9AF61BADBBA228EC284175BB530E6301E698142BCA9636E50`. |
| Semantic behavior | PASS | The Registry reactor suites and packaged governed Discovery exercise publication and authorization-aware matching, mapping review and exact discovery. Ontology, SHACL and English-3 artifacts are unchanged; no separate ontology or parity campaign was required. |
| Historical upgrade and AR.3 campaigns | NOT_APPLICABLE | No storage format or semantic artifact changes; these campaigns were outside AR.4 Standard Qualification and were not repeated. |
| Logical repository preservation | PASS | Entry baseline was clean at the stated HEAD on `main`, with no staged entries and 1067 logical index entries. Final `git diff --cached --exit-code` and `git diff --check` pass; HEAD, branch, staged inventory and logical index entry count are preserved. |

The first integrated attempt stopped at Registry compilation because Duration was omitted from its direct dependencies. Duration is used by the moved Registration and Discovery classes; restoring it resolved the failure. A first packaged governed Discovery run failed when the compatibility constructor eagerly requested `ImportStorage` from a journal and inbox fault injection proxy (`ar4-packaged-discovery.log` in the system temporary directory). The constructor now requests only those capabilities at construction and preserves the prior lazy behavior for the proxy path. These failures remain part of the task evidence; the successful runs above supersede them for the corrected inputs.

## Compatibility, limits and review

Packaged Registration, Runtime, Discovery and MCP consumers use the single Registry artifact. A direct Java consumer of the former five-argument `DiscoveryService` constructor must pass an explicit `EffectiveMappingReviews` argument and switch its artifact dependency to Registry. The existing listener factory accepts `EnterpriseKnowledgeStore`, so its trusted assembly method still casts that store to the Persistence-owned interfaces; this keeps the compatible factory signature until the separately authorized AR.6 server consolidation. Other compatibility casts are confined to legacy assembly or lazy fallback paths, not the explicitly injected use cases. A broad multi-scenario packaged campaign and independent reviewer assessment were not run under this Standard Qualification; the targeted Native and governed Discovery scenarios cover the changed installed boundaries.

The author reviewed the module graph, moved-file identities, new source contents, packaged classpaths and complete task diff. No staging, commit, reset, branch switch or push was performed. AR.5 requires separate maintainer authorization.
