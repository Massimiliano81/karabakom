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

## Packaged evidence

The guarded test checked every returned oriented claim against ground entailment and every recorded path edge for ASSERTED ground origin. Results below describe observations in the selected packaged graph.

| Requested relationship | Observed support |
|---|---|
| FIBO Person subclass of OMG Party | Exact asserted edge and logical entailment. |
| FIBO Person subclass of OMG Agent | Logical entailment and two-edge asserted path through Party. |
| Loan subclass of CreditAgreement | Logical entailment and two-edge asserted path through CreditAgreementRepaidPeriodically. |
| FinancialInstrument subclasses | The 128-entry prefix carried 128 logical claims, one exact edge and 126 multi-edge witnesses. One logical claim had neither additional kind. |
| OMG BusinessAuthorizations Authorization equivalent to FIBO Executives Authorization | One positive inferred equivalentClass claim in this direction. |
| LCC Italy types | Eight local-premise logical claims, including GeographicRegion. One had exact asserted origin. |
| ServiceDomain subclass of ArchitecturalElement | Exact edge and positive entailment. |
| HTTPOperation hierarchy | Exact APIOperation parent. The inferred TechnicalElement relationship has an asserted path through APIOperation. |
| ArchitecturalElement subclasses | 25 positive oriented relationships with exact edge support. |
| All 17 BIAN Service Domain individuals | Each had an exact ServiceDomain type and an inferred ArchitecturalElement type in SEMANTIC_UNION. ONTOLOGY_UNION returned UNKNOWN_RESOURCE for every individual. |

The guarded integration run also checked all 18 unresolved mapping diagnostics and retained the 3,330 existing representsServiceOperation ground probes. No new RDF was introduced.

## Step 8 acceptance

| Mandatory criterion | Decision | Basis and boundary |
|---|---|---|
| 8.0 inventory actual families, expressivity and profile limitations | PASS | Existing per-document and scoped profile assessment identifies constructs outside the operational regime. [Assessment](analysis/ontology-expressivity-assessment.md) |
| 8.1 compare providers and qualify one incomplete discovery regime | PASS | Existing isolated workloads and ground probes support OWL Micro for the selected named operations. Advanced candidates exceeded limits on parts of the real workload. [Provider assessment](analysis/reasoner-assessment.md) and [benchmark](analysis/reasoning-benchmark-report.md) |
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

## Production-path measurements

Final clean reactor run on Temurin 27.0.1.0.2, Windows 11 amd64. The test built the default graph once. Each scope used one already-prepared session per measurement pass. First means first execution of this probe in that session. Person was the first integrated operation after opening. Warm is the median of three further executions. Metadata was enabled for these probes. Every returned claim and witness was cross-checked separately after timing. Times are milliseconds.

| Scope | Probe | Entries | Queries / rows | Candidates / comparisons | Inventory | First / warm median |
|---|---|---:|---:|---:|---|---:|
| ONTOLOGY_UNION | Person | 2 | 6 / 9 | 44 / 0 | COMPLETE | 36.106 / 5.916 |
| ONTOLOGY_UNION | Loan | 8 | 10 / 16 | 119 / 0 | COMPLETE | 6.888 / 9.332 |
| ONTOLOGY_UNION | FinancialInstrument | 128 | 15 / 1585 | 590 / 0 | RESULT_LIMIT | 44.791 / 49.542 |
| ONTOLOGY_UNION | Authorization | 1 | 3 / 8 | 41 / 2 | COMPLETE | 3.622 / 2.990 |
| ONTOLOGY_UNION | Italy | 8 | 3 / 8 | 339 / 0 | COMPLETE | 17.981 / 3.641 |
| ONTOLOGY_UNION | ServiceDomain | 1 | 5 / 6 | 31 / 0 | COMPLETE | 3.329 / 3.354 |
| ONTOLOGY_UNION | HTTPOperation | 2 | 6 / 7 | 32 / 0 | COMPLETE | 3.661 / 4.022 |
| ONTOLOGY_UNION | ArchitecturalElement | 25 | 5 / 29 | 27 / 0 | COMPLETE | 6.865 / 4.237 |
| SEMANTIC_UNION | Person | 2 | 6 / 9 | 44 / 0 | COMPLETE | 40.102 / 4.405 |
| SEMANTIC_UNION | Loan | 8 | 10 / 16 | 119 / 0 | COMPLETE | 6.443 / 6.174 |
| SEMANTIC_UNION | FinancialInstrument | 128 | 15 / 1585 | 590 / 0 | RESULT_LIMIT | 49.969 / 44.760 |
| SEMANTIC_UNION | Authorization | 1 | 3 / 8 | 41 / 2 | COMPLETE | 5.670 / 4.211 |
| SEMANTIC_UNION | Italy | 8 | 3 / 8 | 339 / 0 | COMPLETE | 12.465 / 3.160 |
| SEMANTIC_UNION | ServiceDomain | 1 | 5 / 7 | 31 / 0 | COMPLETE | 3.442 / 4.316 |
| SEMANTIC_UNION | HTTPOperation | 2 | 6 / 8 | 32 / 0 | COMPLETE | 3.593 / 3.332 |
| SEMANTIC_UNION | ArchitecturalElement | 25 | 5 / 29 | 27 / 0 | COMPLETE | 5.800 / 4.910 |

Each operation made one reasoning enumeration plus the counted ARQ executions. All requested path phases completed, and equivalence/type operations skipped hierarchy lookup. The FinancialInstrument prefix retained RESULT_LIMIT. The table below splits the first SEMANTIC_UNION execution. Asserted time includes traversal and root metadata. Witness reconstruction follows the asserted reads. Combine excludes reconstruction. Ground sum is separate verification time for the returned claims and excludes witness-edge verification.

| Probe | Enumeration | Asserted total | BFS within asserted | Witness reconstruction | Combine | Ground sum |
|---|---:|---:|---:|---:|---:|---:|
| Person | 33.8121 | 6.2388 | 2.8090 | 0.0119 | 0.0172 | 0.1051 |
| Loan | 0.2840 | 6.1237 | 3.5895 | 0.0139 | 0.0115 | 0.0767 |
| FinancialInstrument | 1.7541 | 48.0859 | 45.0404 | 0.0704 | 0.0495 | 1.2725 |
| Authorization | 1.0692 | 4.5727 | 0.0000 | 0.0000 | 0.0102 | 0.2425 |
| Italy | 9.2061 | 3.2354 | 0.0000 | 0.0000 | 0.0107 | 0.1067 |
| ServiceDomain | 0.0871 | 3.3402 | 0.9172 | 0.0030 | 0.0058 | 0.0113 |
| HTTPOperation | 0.0968 | 3.4775 | 1.2007 | 0.0062 | 0.0070 | 0.0282 |
| ArchitecturalElement | 0.1076 | 5.6436 | 2.1811 | 0.0141 | 0.0283 | 0.1086 |

| Scope | Snapshot copy ms | Provider preparation ms | Total open ms | Heap before / after pass / after close and GC request (MiB) |
|---|---:|---:|---:|---:|
| ONTOLOGY_UNION | 384.41 | 2600.23 | 2984.66 | 2295.0 / 658.8 / 149.5 |
| SEMANTIC_UNION | 190.08 | 2053.06 | 2243.17 | 149.5 / 669.5 / 149.5 |

These are whole-JVM observations with the graph and baseline comparison sets retained. The pass also exercised ground and standalone enumeration workloads. Heap samples do not isolate allocations or measure peak memory. FinancialInstrument used 15 ARQ calls for 128 entries. This reflects batch traversal and root metadata work, without per-entry queries in the production path. The measurements give no production capacity or tail-latency guarantee.

## Verification and file inventory

The repository-root command `mvn -pl libraries/karabakom-engine -am clean test` passed in 1 min 24 s. Surefire XML totals were 368 tests, including all 361 baseline tests and seven new tests, with zero failures, errors or skips. The final guarded run observed zero network attempts and zero unresolved ontology imports. The ontology reactor module ran its distribution verifier for the approved 27 BIAN resources. No POM, checksum pin or packaged ontology was changed.

All nine asserted graph triple sets compared equal before and after the integrated operations. Counts remained 195 ontology documents, six families, three supplementary RDF resources, 390 catalog mappings, 164,101 stored quads, 155,134 distinct ontology-union triples, 155,680 distinct semantic-union triples and 163,998 distinct all-graph triples.

| Area | Created | Modified |
|---|---|---|
| Production explorer package | ReasoningAwareExplorer.java, SemanticEvidence.java, SemanticExplorationOptions.java, SemanticExplorationResult.java | ConceptExplorer.java |
| Tests | ReasoningAwareExplorerTest.java | ReasoningIntegrationTest.java, ReasoningSessionTest.java |
| Documentation | docs/reasoning-integration.md | docs/concept-explorer.md, docs/reasoning-engine.md, docs/reasoning-exploration.md, docs/design/reasoning-engine-design.md, docs/adr/0005-scoped-discovery-reasoning.md |
