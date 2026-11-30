# SHACL validation design

The engine evaluates one RDF data graph and one separately identified shape set per call. KnowledgeGraph supplies its existing transaction and graph selection machinery. The independent model entry point uses the same bounded data-copy and report path. The immutable capture avoids a close protocol or shared mutable parsed shapes.

```mermaid
classDiagram
    ShaclValidationEngine --> KnowledgeGraph : readScopedInput
    ShaclValidationEngine --> ShapeSet
    ShaclValidationEngine --> ValidationOptions
    ShaclValidationEngine --> ShapeProfile : qualify and parse
    ShaclValidationEngine --> ShaclValidator : validate
    ShaclValidationEngine --> ValidationResult
    ValidationResult --> Finding
    ShapeSet --> OntologyResourceLoader : local resources
    ShapeProfile --> OntologyResourceLoader : bundled syntax shapes
```

```mermaid
sequenceDiagram
    participant C as Trusted caller
    participant S as ShapeSet
    participant V as ShaclValidationEngine
    participant G as KnowledgeGraph
    participant P as ShapeProfile
    participant J as Jena SHACL
    C->>S: Capture models or load explicit local paths
    C->>V: validate(data, shapes, options)
    alt KnowledgeGraph scope
        V->>G: readScopedInput(scope, callback)
        G->>G: Acquire lifecycle read lock and begin READ
        G->>V: Selected descriptors and transaction-bound union
        V->>V: Copy RDF terms under count and elapsed limits
        G->>G: Invalidate view, end READ, unlock
    else Independent RDF model
        V->>V: Copy caller-stabilized model
    end
    V->>P: Qualify vocabulary, structure and queries
    P->>J: Check bundled syntax shapes and parse
    V->>J: Validate detached data against parsed shapes
    J-->>V: Provider decision and full report
    V->>V: Select ordered findings and optional RDF export
    V->>V: Release owned report model and temporary graphs
    V-->>C: Detached status, outcome, context and observations
```

## Implementation decisions

* **Exact read boundary.** KnowledgeGraph.readScopedInput accepts a QueryScope and BiFunction of immutable graph descriptors and OntologyGraphView. GraphUnionRead iterates the exact selected graphs. Reasoning keeps its role check in readReasoningInput. Import IRIs and class targets cannot enlarge the selection.
* **Shape capture.** A capture has a UUID, paths, a SHA-256 digest and a read-only list of distinct triples. Sorting the encoded triples makes the digest independent of capture order for identical RDF terms. It can be reused across builds. The engine parses a fresh temporary graph each time. Shape qualification uses positive predicate and query restrictions followed by the provider's bundled syntax checks and parser. No application-specific predicate or rule occurs in production Java.
* **Report handling.** The provider constructs the complete report. A bounded priority queue retains at most the requested number of ordered findings. A separate all-or-nothing export can preserve the provider's RDF structure and detail references. The result holds Jena RDF terms and immutable collections. Neither the result nor the input includes inferred facts.
* **Failure handling.** Scoped read failure, shape admission, elapsed budget and provider failure have separate paths to an undetermined outcome. Preparation includes lifecycle waiting, graph copying and shape qualification. Failure to open or parse a shape resource happens at capture time. No operation retries with a broader graph or a fresh budget.
* **Concurrency.** Each validation owns mutable state. Independent validations can overlap, including two uses of a single ShapeSet. Provider failure tests capture the temporary graphs and verify both close. The parent KnowledgeGraph and external models remain caller-owned.
* **Reproducibility.** Result ordering uses detached fields and RDF messages. Anonymous terms remain meaningful within the snapshot and shape capture. Capture UUIDs and blank labels have no cross-build content-addressing guarantee.

The shared callback has this signature on KnowledgeGraph.

```java
public <T> T readScopedInput(QueryScope scope,
        BiFunction<List<GraphDescriptor>, OntologyGraphView, T> copy)
```

The callback runs synchronously inside the read transaction. Its graph view expires when the callback returns. Descriptors and RDF triples may be retained independently.

## Measurement protocol

The integration test times local shape loading, capture, scoped graph extraction, shape qualification and parsing, provider validation, report detachment and temporary resource disposal together. The source KnowledgeGraph is already built. Starting the timer before ShapeSet.load and stopping it after validate returns includes synchronous close operations. The result's own duration starts at validation entry and ends when constructing the detached result.

The synthetic test times construction and parsing of both fixture inputs, validation, and model closure. Its pair scenario times two complete independent jobs submitted concurrently. Counts in that row refer to each job. Each scenario uses its first invocation and the median of the next three. The isolated synthetic test also measures first use in a fresh Surefire JVM. Process start time is outside both timers. These samples describe this machine and test workload only.

## Production-path samples

Windows 11 amd64, Intel Core Ultra 9 275HX, 24 logical CPUs, Temurin OpenJDK 27.0.1.0.2, G1, maximum JVM heap 17,037,262,848 bytes, Apache Maven 3.9.11 and Jena 5.5.0. Times are milliseconds. The synthetic rows come from a fresh fork running only sampleSmallValidations. The 354.159 ms first positive includes cold Jena initialization. Later rows show first use of each scenario in an initialized process. The BIAN rows come from the full reactor with the knowledge graph already constructed.

| Scenario | Data triples | Shape triples | Outcome | Total / returned findings | First ms | Warm median ms |
|---|---:|---:|---|---:|---:|---:|
| Synthetic positive | 2 | 5 | Conformant | 0 / 0 | 354.159 | 10.686 |
| Synthetic missing values | 0 | 5 | Non-conformant | 2 / 2 | 18.322 | 11.185 |
| Same data, one finding allowed | 0 | 5 | Non-conformant | 2 / 1 | 7.169 | 11.737 |
| Two independent concurrent jobs | 0 each | 5 each | Both non-conformant | 2 / 2 each | 6.496 | 9.234 |
| BIAN architecture | 9,437 | 61 | Conformant | 0 / 0 | 499.668 | 173.181 |
| BIAN pilot | 9,437 | 331 | Conformant | 0 / 0 | 180.407 | 120.355 |
| BIAN release acceptance | 9,437 | 28 | Conformant | 0 / 0 | 94.528 | 81.641 |

The twelve post-call whole-JVM heap readings during the BIAN runs ranged from 368,882,160 to 2,417,017,272 bytes. They include the test harness, graph build, all nine graph comparison sets, Jena state and uncollected objects. GC occurred between samples. These readings cannot attribute allocations or a peak to SHACL. The experiment provides no hard memory bound or throughput guarantee.

## Implementation inventory

| Change | Files and responsibility |
|---|---|
| New production package | ShaclValidationEngine.java runs both modes, ShapeSet.java captures inputs, ShapeProfile.java qualifies constraints, ValidationOptions.java defines budgets and ValidationResult.java contains findings and outcomes. |
| Existing graph API | KnowledgeGraph.java adds the generic scoped read callback shared with reasoning. |
| New tests | ShaclValidationEngineTest.java qualifies Core behavior, target and path semantics, reports, offline admission, failure cleanup, concurrent requests, and application examples. |
| Extended integration tests | KnowledgeGraphIntegrationTest.java exercises the three production profiles and detached mutations, checks scopes and compares all nine asserted triple sets. |
| Documentation | docs/shacl-validation-engine.md, docs/design/shacl-validation-design.md, docs/adr/0007-explicit-shacl-validation.md. |

## Integration boundary

A Step 11 explanation can join a customer's chosen match observation and a validation finding through the identified resource, exact build, graph membership and shape capture. It should preserve which assertions support a path and which constraint reported a missing value. A missing required value is meaningful in a closed validation input even when an ontology leaves the fact unknown. The explanation consumer would need the original shape capture to resolve an anonymous source shape. Future registry policy can consume these separate outcomes without changing either engine.

The [engine guide](../shacl-validation-engine.md) contains the signatures, profile, BIAN walkthrough, financial examples and limits. The [decision record](../adr/0007-explicit-shacl-validation.md) describes the scope and lifecycle tradeoffs.

## Reactor verification

The repository-root command `mvn -pl libraries/karabakom-engine -am clean test` succeeded on JDK 27 in 1 minute 33 seconds. The 21 Surefire XML reports totaled 418 tests, zero failures, zero errors and zero skipped. The 30 additional cases comprise 29 validation-package cases and one guarded production graph integration case. The reactor ran the BIAN distribution verifier with the existing checksum pin and 27 approved resources. No Maven dependency changes were required.

All nine named graphs had exactly equal asserted triple sets before and after the validation workload. The baseline contains 195 ontology documents, six ontology families, three supplementary resources, nine named graphs and 390 catalog mappings. There are 164,101 stored quads, 155,134 distinct ontology-union triples, 155,680 distinct semantic-union triples and 163,998 distinct all-graph union triples. The guarded tests recorded zero unresolved ontology imports and zero observed runtime network attempts.
