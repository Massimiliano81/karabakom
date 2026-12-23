# Reasoning integration and semantic evidence

Step 8.4 adds an optional library facade for trusted callers that already own a knowledge graph and a prepared OWL Micro session. It returns oriented semantic claims with independently identifiable support. The existing asserted explorer and SPARQL entry points keep their defaults.

## Using the API

```java
var explorer = new ReasoningAwareExplorer(graph, session);
var options = SemanticExplorationOptions.defaults();
var result = explorer.explore(EnumerationResult.Operation.SUPER_CLASSES, person, options);
for (var evidence : result.evidence()) {
    // claim() has RDF direction, kinds() identifies support, path() contains actual triples.
}
var ground = explorer.check(Triple.create(person, RDFS.subClassOf.asNode(), agent));
// Inspect ground.entailment().status() even when ground.evidence() is empty.
```

| Public entry point | Contract |
|---|---|
| `ReasoningAwareExplorer(KnowledgeGraph graph, ReasoningSession session)` | Bind to the session's scope. |
| `ReasoningAwareExplorer(KnowledgeGraph graph, ReasoningSession session, QueryScope selection)` | Validate another spelling of the same effective selection. |
| `SemanticExplorationResult explore(EnumerationResult.Operation operation, Node resource, SemanticExplorationOptions policy)` | Request SUPER_CLASSES, SUB_CLASSES, EQUIVALENT_CLASSES or TYPES. |
| `GroundObservation check(Triple claim)` | Preserve the complete EntailmentResult and supply evidence for a positive ground answer. |
| `SemanticExplorationOptions(EnumerationOptions enumeration, int maxQueries, int maxRows, int pathDepth, boolean describeResource)` | Bound underlying work, optionally collect the requested resource's existing ConceptDescriptor. |
| `SemanticExplorationOptions.defaults()` | LOCAL_PREMISES, 128 entries, 4,096 reasoning candidates, 16,384 comparisons, 5 seconds, 32 asserted queries, 4,096 rows, depth 8, metadata off. |

The facade lives in `org.karabakom.engine.explorer`. Construction compares the build UUID, resolves the selection through KnowledgeGraph.readReasoningInput, and compares the full immutable descriptor sets. This short validation read copies no triples. A union and an explicit list covering exactly that union can agree. A different build or membership, an unknown graph, DATASET, EVIDENCE or DIAGNOSTICS fails before any combined query. All subsequent asserted operations derive their scope from the validated session context. Authorization remains the caller's responsibility.

## Evidence and lifecycle

Every enumeration entry carries the immutable oriented triple, its ASSERTED or INFERRED origin and its positive entailment status. The enclosing inventory provides the requested operation, endpoint, consistency NOT_CHECKED, snapshot UUID, graph descriptors, provider, version, profile and reasoning options. It also records directness, type coverage, resource consumption and the original status. Selected graph descriptors describe possible inputs. They do not locate a specific inferred premise in a graph or document.

* **ASSERTED_EDGE** requires exact membership of the oriented triple in the session's asserted input. Origin retains precedence when the triple also follows from the rules.
* **ASSERTED_PATH** records a multi-edge, named, asserted subclass witness. Its depth is the length of the triple list. Both superclass and subclass queries return triples ordered from the RDF subject of the claim to its object.
* **LOGICAL_ENTAILMENT** records every positive answer in the qualified regime. An exact assertion can therefore carry both edge and logical support. A returned logical relationship can lack a path even after a completed asserted search.

ConceptExplorer previously exposed shortest depth and reachability. Witness collection enables an extra predecessor binding on its existing batched breadth-first traversal. Frontiers are sorted, batches are deterministic, and rows within a witness batch are ordered by predecessor and endpoint. First discovery records one actual edge. The visited set handles cycles. Following these parent links yields one shortest path. A single-edge shortest witness adds edge support only, even if a longer route also exists. Self edges, equivalence and type claims receive no invented multi-edge path. Equivalent-class lookup preserves the qualified explicit-equivalence or mutual-subsumption contract. Ground callers can test either subclass direction independently. Exact endpoint identity is RDF term equality. A missing reverse answer cannot establish strict subsumption.

```mermaid
classDiagram
    ReasoningAwareExplorer --> ConceptExplorer : scoped asserted reads
    ReasoningAwareExplorer --> ReasoningSession : borrows
    ConceptExplorer --> SparqlQueryEngine
    ReasoningAwareExplorer ..> SemanticExplorationResult
    SemanticExplorationResult --> EnumerationResult
    SemanticExplorationResult --> SemanticEvidence
    SemanticExplorationResult --> ConceptDescriptor
    EnumerationResult --> ReasoningContext
```

```mermaid
sequenceDiagram
    participant A as Caller
    participant F as ReasoningAwareExplorer
    participant S as ReasoningSession
    participant C as ConceptExplorer
    A->>F: explore(operation, resource, policy)
    F->>S: serialize and enumerate once
    S-->>F: detached entries, origins and context
    opt hierarchy witnesses
        F->>C: bounded BFS with predecessor bindings
    end
    opt root metadata
        F->>C: findConcept using remaining ARQ allowance
    end
    F-->>A: oriented evidence and individual source outcomes
```

The caller owns both the graph and the session. Requests on the same session serialize, including enrichment. This can delay ground requests behind a broad asserted traversal. An operation admitted before parent close may retain a successful detached enumeration while later asserted reads report PARENT_CLOSED. Later admissions follow the session's ordinary closed or failed state contract. A provider failure retains EXECUTION_FAILURE and invalidates the reasoning session. An independent requested asserted descriptor may still succeed. The returned observation needs neither open resource.

## Completion and aggregate work

The underlying inventory determines which claims appear. No extra ground query runs per returned entity. Enumeration supplies origin and deterministic full-IRI ordering. The facade retains the original prefix for RESULT_LIMIT. CANDIDATE_LIMIT, COMPARISON_LIMIT, UNKNOWN_RESOURCE, TIMEOUT, UNSUPPORTED and EXECUTION_FAILURE retain their original status and discarded entries stay discarded. A COMPLETE empty answer has open-world semantics.

Path and metadata phases independently report COMPLETE, SKIPPED, DEPTH_LIMIT, EXPLORER_FAILURE, QUERY_FAILURE, PARENT_CLOSED or DEADLINE. Native ARQ and explorer failure reasons survive in phase detail. On interrupted traversal, predecessor bindings from earlier successful batches remain positive witnesses. Missing witnesses carry no negative conclusion. Inspect `complete()` and the individual phases. A completed applicable phase, a disabled phase and a failed phase have distinct meanings. `deadlineExceeded()` marks a late combined response even if the underlying calls completed. Already detached logical entries survive a late enrichment.

The policy authorizes one enumeration, at most one asserted hierarchy search and at most one root metadata lookup. All asserted work shares one ConceptExplorer.Operation with a cumulative query cap (maximum 128), row cap (maximum 50,000) and remaining aggregate time. Depth is 0 through 50. The visited allowance is bounded by the row allowance plus the root. The enumeration's output, candidate and comparison allowances apply once. Its configured duration is also the aggregate observational budget after admission. The session independently enforces its own reasoning deadline. Witness reconstruction costs at most returned entries times path depth. Jena may perform costly internal work before returning control. These limits supply neither hard cancellation nor process memory isolation.

LOCAL_PREMISES inventories asserted types and relevant local property signatures with positively confirmed named consequences. It may omit other positive types. Explicit EVERY_CLASS remains available using the existing EnumerationOptions constructor. Its expensive negative ground probes can stall on packaged data. An absent or empty local inventory cannot establish that an individual has no other types.

## Step 8 acceptance

| Mandatory criterion | Decision | Basis and boundary |
|---|---|---|
| 8.0 inventory actual families, expressivity and profile limitations | PASS | Existing per-document and scoped profile assessment identifies constructs outside the operational regime. |
| 8.1 compare providers and qualify one incomplete discovery regime | PASS | Existing isolated workloads and ground probes support OWL Micro for the selected named operations. Advanced candidates exceeded limits on parts of the real workload. Provider assessment and benchmark |
| 8.2 scoped, detached, reusable ground entailment | PASS | Current reactor reruns oriented origin, lifecycle, timing, failure and exact selection tests. |
| 8.3 bounded deterministic hierarchy, equivalence and types | PASS | Synthetic and packaged tests qualify observed directness and explicit type coverage. Truncated and exhausted inventories retain their statuses. |
| 8.4 explicit integration and caller ownership | PASS | Facade accepts a prepared session. Build and descriptor checks precede enrichment. Fixtures cover equivalent selection, rejected selection, closed resources and reuse. |
| 8.4 evidence accuracy and direction | PASS | Shortest observed paths checked in both directions. Cycles, equal-length alternatives, exact edges, equivalence and additional logical support covered. |
| 8.4 incomplete and failed sources | PASS | Synthetic checks cover enumeration statuses, aggregate query exhaustion, incomplete path search, provider failure and loss of parent during admission. |
| 8.4 offline real-data qualification and integrity | PASS | Actual guarded default graph, all nine asserted sets compared before/after, packaged FIBO, OMG and BIAN probes and distribution verification. |
| 8.4 resource assessment | PASS | Reused sessions, limited queries, phase timings, warm repetitions and whole-JVM samples below. |
| Complete OWL classification, disjointness determination, general proof generation | NOT TESTED | Outside milestone qualification. Consistency remains NOT_CHECKED. |
| Hostile-input isolation, production capacity and tail-latency guarantees | NOT TESTED | In-process observational budgets only. |

**Acceptance decision.** Step 8 passes for trusted first-milestone semantic discovery over the qualified named forms. Prior assessment experiments are recorded evidence and were not rerun as part of the Maven reactor. The results leave advanced reasoning and deployment qualification open.

## Extension points and remaining work

A future matcher can consume the exact oriented triple, positive origin, evidence kinds, coverage, context and per-source completion. It should examine both directions when the use case requires them and retain unknown outcomes. A future explanation component can present actual asserted path edges and distinguish them from rule-based answers without a derivation. Neither component is implemented here.

The facade searches the bounded asserted closure even for a small result prefix. A target-aware early stop on the existing BFS is a possible optimization if broader workloads justify it. One witness per endpoint omits alternate paths. OWL proof traces, statement-level source attribution and cross-snapshot evidence reuse remain outside the contract.
