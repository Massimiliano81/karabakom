# Foundational Semantic Engine acceptance

**Decision: PASS for the foundational in-process Java library.** Acceptance covers the 12 macro-steps below using the packaged edition, JDK 27 and Jena 5.5.0. Product-level registry, mapping management and application discovery remain future integration work.

## Verification record

The root command `mvn -pl libraries/karabakom-engine -am clean test` passed in 01:53 min. Aggregation of 24 Surefire XML reports gave **442 tests, zero failures, zero errors and zero skipped**. This includes all 438 preceding cases, three new configuration/lifecycle tests and one new full packaged-workload test. The proxy-guarded SPARQL, explorer and facade tests completed with zero observed runtime network attempts. The build reported zero unresolved ontology imports.

The table distinguishes tests actually rerun in this reactor from historical assessments. PASS applies to each stated contract. No mandatory foundation gate was blocked or left untested.

| Step | Decision | Evidence in this increment |
|---|---|---|
| 1. Ontology Resource Loader | PASS | Reran syntax, local resource, base and malformed-input tests. Source configuration uses the same local URL restrictions. External consumer read resources from local JARs. |
| 2. Ontology Catalog | PASS | Reran catalog traversal and duplicate/conflict tests. Packaged overview returned 390 distinct mappings. |
| 3. Ontology Resolver | PASS | Reran exact catalog resolution and missing-entry tests. Missing configured root failed facade bootstrap. |
| 4. Recursive Ontology Loader | PASS | Reran closure, cycles, failure and offline tests. Packaged bootstrap loaded 195 documents with zero unresolved imports. |
| 5. Knowledge Graph | PASS | Reran transaction, lifecycle, classification, failed-build abort and disposal tests. Compared exact triple sets in every named graph around facade operations. |
| 6. SPARQL | PASS | Executed SELECT, ASK, CONSTRUCT and DESCRIBE through the facade. Restricted SERVICE failed. Existing query admission, scope and materialization-limit tests passed. |
| 7. Concept Explorer and integration | PASS | Found FIBO Person, its asserted Commons Party superclass, Italy's Italian preferred label, BIAN ServiceDomain and all 17 semantic-union individuals. Default ontology-only lookup returned no Service Domain instances. |
| 8. Reasoning | PASS | Explicitly reused one semantic-union session for Person to Agent, Loan to CreditAgreement, Commons/FIBO Authorization equivalence, Italy as GeographicRegion and all 17 Service Domain individuals as inferred ArchitecturalElements. Ran session-bound Italy type exploration. Reran existing bounded enumeration and provider-failure cases. |
| 9. Semantic Matcher | PASS | Identity, asserted directional evidence, two-edge asserted path, on-demand loan reasoning, positive equivalence, and unknown FIBO-to-BIAN comparison retained their original contracts. Foreign live sessions were rejected. |
| 10. SHACL | PASS | Architecture, pilot and release acceptance all conformed over the explicit 9,437-triple four-graph union. Independent mutations produced a minimum-count finding for the first two and a class finding for the third, at the affected focus. |
| 11. Semantic Explanation | PASS | Explained ground, matching and validation results. Combined a positive loan match with separate graph-wide application validation. The first missing-identifier observation survived the data change and second validation. Standalone tests reran evidence direction, truncation and detached concurrency. |
| 12. Semantic Engine Facade | PASS | Default and explicit local bootstrap, bad paths/catalog/root/classification, independent builds, caller-owned session and model lifetime, concurrent reads, idempotent close, historical explanations, statistics and qualified capabilities. External Java compiled and ran against the binary artifacts. |

The prior [BIAN integration assessment](archive/historical-analysis-2026-12-12.zip "member: bian-integration-acceptance.md") records distribution admission and origin of the shipped edition. The prior [reasoning qualification](reasoning-benchmark-report.md) and [reasoning decision](../adr/0005-scoped-discovery-reasoning.md) establish the limited regime. This run exercised the production regressions. It did not repeat the historical provider-selection study or recertify ontology licenses.

## Cross-cutting gates

| Criterion | Decision | Observation |
|---|---|---|
| Bootstrap and configuration | PASS | One local catalog closure, one source classifier and one committed dataset per open. Configuration validation precedes I/O. The one-triple fixture can open after failed builds. |
| Failure cleanup and ownership | PASS | Existing builder tests observed abort, end and close after partial loads. Facade tests exercised missing configuration and classification failure. Source streams close before graph build. Code review verifies close on post-build constructor failure; that constructor has no injected failure hook. |
| Context isolation and explicit delegation | PASS | UUID check applies even when an asserted-only request supplies a foreign session. Live operations preserve component-specific scope admission. Matching and SHACL return their native independent statuses. Code inspection confirms no automatic session creation or validation. |
| Closure and trusted concurrency | PASS | Independent concurrent ASK calls passed. Closing the graph invalidated live work and retained session ownership with the caller. Detached RDF remained readable. A second engine explained a historical match after the first closed. |
| Inventory and snapshot preservation | PASS | Six ontology families, three supplementary resources, nine named graphs, 164,101 stored quads. Distinct ontology, semantic and all-graph unions measured 155,134, 155,680 and 163,998. Before/after comparison included every asserted RDF triple in all nine graphs. |
| BIAN coverage boundaries | PASS | The approved edition retains 546 assertions, 767 witnesses, 17 Service Domains and 18 unresolved technical-to-architectural operation mappings. Diagnostics remained outside operational reasoning. |
| Binary packaging and offline execution | PASS | Local package lifecycle and verifier passed. An external JVM used only compiled consumer classes and runtime JARs. All three packaged validation profiles passed. |
| Dependencies and project scope | PASS | No Maven descriptor or external resource changed. Java 27, Jena 5.5.0 and Apache-2.0 source notices are retained. The increment added no framework, service endpoint or product-level module. |
| Performance qualification and documentation | PASS | Measured the production facade and compared direct component access below. The guide, design, executable example and ADR document the implemented boundary. |

## Packaged consumer

After the clean reactor, the local packaging invocation used `mvn -o -pl libraries/karabakom-engine -am package -DskipTests org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies -DincludeScope=runtime -DoutputDirectory=<absolute-local-lib-directory>`. Packaging passed in 9.935 s and ran the BIAN distribution verifier again. The offline flag used already cached Maven dependencies. Runtime lookup has no dependency acquisition step.

Copied the resulting engine JAR alongside the reactor ontology JAR and runtime dependencies into a fresh temporary directory. With JDK 27, compiled the checked-in LoanExample and a temporary acceptance driver using `javac --release 27 -cp "lib/*" -d classes`. Started the driver from that directory with `java -cp "classes;lib/*" PackagedCheck` on Windows. The classpath included 30 JARs in total and excluded checkout source and target class directories. The driver verified the engine code source and local JAR URLs for catalog, source inventory and shapes. It ran the complete loan example, checked inventory, validated the three profiles and exited successfully with zero observed proxy attempts. The log contained NON_CONFORMANT with one returned finding followed by CONFORMANT with zero.

The ontology archive contained precisely the same 27 BIAN paths and bytes as the approved resource directory. SHA-256 of the packaged checksum index equaled the verifier's independent pin `863ab0efbe4d73270d5d0c3e196a477b81b12aca607f7fa7f601df9f1efb494f`. The Java proxy observation covers the guarded workload; it is not a system-wide network monitor.

## Measurements

Windows 11 amd64, 24 logical processors, Temurin OpenJDK 27.0.1.0.2, G1, maximum JVM heap 17,037,262,848 bytes. Each row below uses a first observation and the median of three subsequent samples in the clean reactor. The JVM had already executed other component tests. In a separate focused test fork, first facade bootstrap including cold component initialization took 1,821.119 ms, including 12.111 ms constructing components. These observations are workload samples rather than startup guarantees.

| Workload | First ms | Warm median ms |
|---|---:|---:|
| Entire open | 2029.531 | 2005.797 |
| Recursive load including insertion | 1725.175 | 1734.155 |
| Graph build through commit, including load | 2016.728 | 1994.868 |
| Component construction after commit | 0.187 | 0.221 |
| Open semantic-union reasoning session | 2414.852 | 2263.159 |
| Session asserted copy | 225.089 | 181.883 |
| Session provider preparation | 2189.728 | 2091.296 |
| ASK via facade accessor | 0.501 | 0.210 |
| Same ASK via retained direct component | 0.341 | 0.176 |
| FIBO Person concept lookup | 3.398 | 2.490 |
| Asserted Person-to-Agent path match | 2.977 | 2.560 |
| Explain detached equivalence match | 0.083 | 0.017 |
| Architecture validation | 122.973 | 106.847 |
| Pilot validation | 69.346 | 68.062 |
| Release acceptance validation | 56.998 | 57.195 |
| Session disposal | 0.025 | 0.019 |
| Engine disposal | 0.075 | 0.021 |

The first open handled the complete scenario, including graph comparison, before disposal. Later opens measured bootstrap and disposal around inventory checks. Four session preparations used the same immutable source graph; the first session served the multiple live semantic operations. Validation rows include scoped extraction, preparation, validation and resource disposal with the immutable shape capture already loaded. Explanation and assertions on those validation results were outside the validation timer. Load and graph build overlap and must not be added together.

The observed warm ASK median difference (accessor minus retained) was +0.035 ms. Both paths executed the same borrowed SparqlQueryEngine. The accessor sample ran first, and JVM state and query execution dominate the comparison. It does not isolate a pure method-call cost. Used-heap readings after measured operations and bootstrap ranged from 620,346,320 to 1,779,086,680 bytes. These whole-JVM samples include graph comparison sets, cached runtime classes, previous workloads and garbage awaiting collection. They do not establish provider allocation, peak memory or production capacity.

## Limitations and technical debt

* **Reasoning qualification.** OWL Micro supports a qualified incomplete discovery regime. Unrestricted OWL logical consistency remains undetermined. Disjointness determination is unqualified. Property chains, advanced cardinalities and arbitrary anonymous expressions lack general support. LOCAL_PREMISES can omit positive types, and direct hierarchy processing or exhaustive type enumeration can be expensive.
* **Execution limits.** Time budgets are observational. Synchronous provider work can return late. Input, finding and output limits cannot guarantee hard memory bounds. Trusted host configuration, in-process callers and trusted SHACL shapes are required. Restricted local SHACL-SPARQL is qualified for the shipped profiles. This library provides no hostile-input sandbox.
* **Evidence.** Entailment can be established without a complete OWL derivation trace. Graph membership alone cannot attribute a statement to a document. A conformant whole-graph SHACL report can lack individual focus coverage. Historical cross-context associations require explicit caller evidence.
* **Data integration.** The approved BIAN edition has partial coverage. Its 18 unresolved operation mappings remain unresolved. Loading FIBO and BIAN together creates no alignment mappings. Requested-IRI traversal deduplicates that identifier; separate aliases of the same physical document can still be scheduled independently in another closure.
* **Operations.** Each open rebuilds a local in-memory graph. Each session owns a detached asserted copy and an inference view. Broad union statistics require explicit scans. The measurements supply neither production throughput nor tail-latency assurances.

## Files and integration decision

New production files are SemanticEngine.java and SemanticEngineConfiguration.java. OntologyResourceLoader.java shares its local resource-opening boundary, OntologySourceClassifier.java exposes the existing classpath-path check, and ShapeProfile.java and ShaclValidationEngine.java expose the validator's admitted predicate inventory. Added SemanticEngineTest.java, SemanticEngineAcceptanceTest.java, catalog/facade-sources.json and the standalone consumer LoanExample.java. Updated README.md and added the [public guide](../semantic-engine.md), design and diagrams (design consolidated into the active component specification), this report and [ADR 0009](../adr/0009-owned-semantic-engine-facade.md).

A future Semantic Registry can own persistence, authorization and admission. Semantic Mapping can own independently justified, versioned mapping assertions. Semantic Discovery can choose scopes, candidate selection and how to present the independent semantic and validation observations. This acceptance closes the foundational library increment only.
