# Semantic explanation design

An explanation is a projection of recorded facts. It requires neither provider admission nor lifecycle access to an underlying dataset. The engine preserves each observation's own context and completion. The renderer has access only to the structured output.

```mermaid
classDiagram
    SemanticExplanationEngine --> SemanticExplanation
    SemanticExplanationEngine --> ShapeSet : optional captured triples
    SemanticExplanationEngine --> ExplanationRenderer : render
    SemanticExplanation *-- Observation
    SemanticExplanation o-- Association
    Observation *-- Summary
    Observation *-- Evidence
    Summary <|.. Ground
    Summary <|.. Inventory
    Summary <|.. Match
    Summary <|.. Validation
    Summary <|.. Relationship
    Evidence <|.. Identity
    Evidence <|.. Claim
    Evidence <|.. Finding
    Ground --> EntailmentResult
    Inventory --> ReasoningContext
    Match --> SemanticMatchRequest
    class ValidationResultFinding["ValidationResult.Finding"]
    Finding --> ValidationResultFinding
    ExplanationRenderer --> Rendered
```

```mermaid
sequenceDiagram
    participant C as Caller with detached results
    participant E as SemanticExplanationEngine
    participant S as SemanticExplanation
    participant R as ExplanationRenderer
    C->>E: explainCombined(match, report, candidate, subject, callerType)
    E->>E: Verify candidate and subject roles
    E->>E: Check returned findings for subject focus
    E->>E: Project matcher status, directions and witnessed claims
    E->>E: Preserve validation decision, context and report counts
    E-->>C: S with two observations and explicit association
    C->>E: render(S)
    E->>R: Render source conclusions then evidence under character cap
    R-->>C: Plain text and independent truncation flag
```

## Evidence and ownership

A positive ground observation provides an exact claim and provider origin. ASSERTED establishes that the oriented triple is present in the selected input. INFERRED establishes the claim within the recorded reasoning profile. A logical observation can coexist with a direct asserted edge or an observed multi-edge path. The engine shares immutable RDF terms and retains the original order of path edges. Matcher observations for the same oriented claim share a support record, while original ground checks preserve the status and detail of each attempt. An opposite direction remains a distinct claim.

Selected graph descriptors describe the search space. A row explicitly reporting statement membership can identify one containing graph. An enriched concept descriptor describes resource occurrence and metadata to the extent supplied by its source. No adapter dereferences an IRI, queries a BIAN witness or fills in missing derivation steps. The public surface and its operation-specific fields are described in the [engine guide](../semantic-explanation-engine.md).

The explanation can be complete with respect to an incomplete source. An empty local inventory, a timeout after a positive forward comparison, a SHACL input limit and a truncated provider report each retain their different meanings. Source result limits, omitted explanation evidence and clipped text remain independently observable.

## Cost and limits

Enumeration and report projection materialize a prefix of the original inventory. Matcher checks and source limitations remain in its header, including when no supplementary items fit. Optional outgoing shape or detail statements are selected with a bounded priority queue ordered by RDF terms. Lookup is at most one hop per retained finding and per graph, and inputs exceeding maxLookupTriples skip that lookup. Per-finding scans trade repeated work on small immutable captures for avoiding an unbounded graph index. Named focus verification in a combined explanation can scan the returned finding list once. Display clipping bounds text output. Shared immutable path lengths, literal sizes, original source headers and term-formatting temporaries still affect memory consumption.

## Measurements

The isolated Surefire run selected only SemanticExplanationEngineTest#sampleDetachedOperations. It built the comparison, inventory, ground and validation inputs before sampling. The graph, reasoning session and caller data models were closed. For each scenario the test timed explanation, then separately timed rendering the resulting record. It recorded one first call and 20 warm calls. Warm medians average the two central samples. Counts refer to the last sample and exclude any text-truncation marker from the structured counts. One statement here means one primary structured observation. Supporting evidence items are counted separately.

The first ground call was cold for the explanation path in this JVM. Later first calls exercised a new scenario in the same process. Process start, dataset loading, matching, reasoning, SHACL execution and upstream disposal are outside both timers.

| Detached input | Explanation first / median µs | Rendering first / median µs | Statements | Evidence | UTF-16 units | Evidence / text limited |
|---|---:|---:|---:|---:|---:|---|
| Ground entailment | 1353.20 / 10.40 | 4726.20 / 53.45 | 1 | 1 | 648 | no / no |
| Asserted path | 685.90 / 15.60 | 228.60 / 25.25 | 1 | 1 | 752 | no / no |
| Direct semantic match | 28.00 / 14.60 | 28.50 / 17.80 | 1 | 1 | 569 | no / no |
| Unknown match | 39.70 / 6.70 | 33.90 / 11.05 | 1 | 0 | 430 | no / no |
| Hierarchy inventory | 1817.50 / 24.70 | 1099.70 / 33.50 | 1 | 3 | 903 | no / no |
| SHACL conformance | 347.00 / 1.85 | 506.30 / 5.70 | 1 | 0 | 252 | no / no |
| Two SHACL findings with capture | 814.10 / 155.60 | 431.10 / 52.65 | 1 | 2 | 2134 | no / no |
| Combined observation | 209.10 / 21.90 | 198.50 / 28.55 | 2 | 3 | 1716 | no / no |
| One item, one definition triple, 128 characters | 53.80 / 27.55 | 82.00 / 8.40 | 1 | 1 | 128 | yes / yes |

Environment was Windows 11 amd64, 24 logical processors, Temurin OpenJDK 27.0.1.0.2, G1, maximum heap 17,037,262,848 bytes and Apache Jena 5.5.0. Post-scenario whole-JVM used-heap readings ranged from 10,191,328 to 18,579,936 bytes. They include fixtures, runtime state and objects awaiting collection. These samples do not isolate explanation allocations or establish capacity or latency guarantees.

## File inventory and verification

| Change | Responsibility |
|---|---|
| New SemanticExplanation.java | Detached statement, evidence and association records, source and explanation completeness |
| New SemanticExplanationEngine.java | Typed projections, exact capture checks, bounded enrichment and explicit association |
| New ExplanationRenderer.java | Bounded deterministic English output |
| New SemanticExplanationEngineTest.java | Isolated status, direction, lifecycle, concurrency, association, report detail, truncation and timing checks |
| Extended SemanticMatcherTest.java | Mutual subsumption and a positive forward observation surviving a reverse timeout |
| Extended ReasoningIntegrationTest.java | Packaged FIBO, OMG and BIAN witnesses, LOCAL_PREMISES coverage and the independent financial application example |
| Extended KnowledgeGraphIntegrationTest.java | Packaged BIAN conformance and detached violation explanations within the guarded graph-preservation test |
| New documentation | docs/semantic-explanation-engine.md, docs/design/semantic-explanation-design.md and docs/adr/0008-detached-semantic-explanations.md |

The root command `mvn -pl libraries/karabakom-engine -am clean test` succeeded on JDK 27 in 45.363 s. Surefire XML contained 438 tests across 22 reports, including all 418 baseline tests and 20 new cases. Failures, errors and skips were zero. Guarded tests recorded zero unresolved imports and zero observed runtime network attempts. The existing BIAN verifier ran against the pinned distribution of 27 resources. All three SHACL profiles conformed over the explicit 9,437-triple union.

The guarded workloads compared all nine asserted graph triple sets before and after execution. The verified inventory contains 195 ontology documents, six ontology families, three supplementary resources and 390 catalog mappings. Stored quads total 164,101. Distinct union counts are 155,134 for ontology, 155,680 for semantic and 163,998 for all graphs. Production dependency declarations and upstream public contracts required no changes.

## Integration boundary

A future facade can accept existing results and expose the typed explanation and optional renderer as a final read-only operation. It should carry source policy, build identity and explicit association through its own response. Consent to enrich evidence, authenticated input receipts, per-instance target coverage, proof traces and document attribution require separate contracts. The present engine cannot verify an independently supplied type triple against historical validation data or resolve blank identities between captures. [ADR 0008](../adr/0008-detached-semantic-explanations.md) records these decisions.
