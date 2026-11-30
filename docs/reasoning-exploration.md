# Bounded reasoning exploration

Step 8.3 exposes four serialized operations on an open `ReasoningSession`. Each accepts a Jena `Node` containing an absolute IRI and immutable `EnumerationOptions`. Each returns an `EnumerationResult`. An admitted request borrows the prepared OWL Micro graph and the corresponding detached asserted input until its result is frozen.

| Method | Exact oriented ground claim |
|---|---|
| `getSuperClasses(Node resource, EnumerationOptions options)` | request rdfs:subClassOf entry |
| `getSubClasses(Node resource, EnumerationOptions options)` | entry rdfs:subClassOf request |
| `getEquivalentClasses(Node resource, EnumerationOptions options)` | request owl:equivalentClass entry |
| `getTypes(Node resource, EnumerationOptions options)` | request rdf:type entry |

```java
try (var session = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
    var options = EnumerationOptions.defaults();
    var parents = session.getSuperClasses(person, options);
    var children = session.getSubClasses(person, options);
    // Inspect status() before interpreting entities(). Both pages identify this exact snapshot.
}
```

## Named terms and directness

During the existing input copy, the engine records class IRIs declared as owl:Class or rdfs:Class, subjects and objects of subClassOf and equivalentClass, and objects of type, domain and range. The two OWL boundary classes are explicit candidates. Filtering excludes RDF, RDFS, OWL and XSD namespace terms except the independently opt-in owl:Thing and owl:Nothing. Self is opt-in. Anonymous terms never appear in a result. A type request requires the individual IRI to occur as subject or object in the asserted selection. These rules admit implicit classes used in assertions and preserve different names even when they could denote one individual.

Hierarchy lookups consume the complete oriented relation for the requested class within the work allowance. Equivalence combines outgoing equivalentClass consequences with superclass candidates that also subsume the request in reverse. A reverse assertion or two subclass edges alone do not count as an exact outgoing equivalentClass assertion. Only the oriented triple in the selected asserted input receives ASSERTED, including when also derivable. All additional positive entries receive INFERRED. The graph descriptors identify the input selection, and do not identify statement-level sources or proofs.

DIRECT operates on all eligible observed candidates before applying the output cap. For superclasses, a different candidate M can suppress C when M is observed below C and the reverse is unestablished. A peer of the requested class cannot intervene. For subclasses the two directions reverse. For types the most-specific observed groups survive. Mutual positive subsumption keeps peers together. No traversal of a cyclic path is needed. A missing reverse answer under Micro leaves logical strictness unknown. Equivalent peers of the queried class can appear among its direct results. These semantics describe the qualified observed hierarchy and do not certify OWL classification.

## Type coverage

The eight-argument options constructor and `defaults()` select `TypeCoverage.EVERY_CLASS`. It tests all eligible class IRIs using ground rdf:type membership. This includes positive types established through OWL Micro rules beyond hierarchy or domain/range. Negative probes can be very expensive on a large ontology. A single Jena call can prevent timely return.

The nine-argument constructor accepts `TypeCoverage.LOCAL_PREMISES` as its final argument. This explicitly narrower inventory starts with the individual's asserted types and asserted property occurrences on either side. It uses domain on outgoing properties, range on incoming properties, and declared signatures of positively established superproperties. It adds observed superclasses of those seeds and checks each eligible named type in the prepared view. Other positive types, including those requiring unrelated restriction recognition, can fall outside this inventory. DIRECT is relative to the selected inventory. Both modes retain the coverage choice in each result.

## Limits and outcomes

| Option | Default | Maximum |
|---|---:|---:|
| maxResults | 128 | 4,096 |
| maxCandidates | 4,096 | 65,536 |
| maxComparisons | 16,384 | 262,144 |
| budget | 5 s | 60 s |

All limits are positive. The effective deadline is the shorter of the session operation budget and the enumeration budget, starting after admission. The candidate limit charges provider rows before filtering and deduplication, or one slot per inventory term for EVERY_CLASS. The comparison limit charges individual ground subclass checks in directness and mutual-subsumption processing. Ground type checks in local coverage are bounded by collected candidates. The engine closes its iterators also on early return. Work inside a single provider call, temporary provider indexes, CPU and heap are outside these bounds. Trusted synchronous callers must tolerate late returns.

Entries are deduplicated by named RDF term and sorted by full IRI using Java String ordering. RESULT_LIMIT is a deterministic prefix after sufficient processing to establish each returned entry and at least one additional eligible result. COMPLETE includes the successful empty case. Completeness is relative to the observed relation, scope, filters and coverage. An empty page supplies no negative entailment.

CANDIDATE_LIMIT, COMPARISON_LIMIT and TIMEOUT discard provisional entries and leave the session reusable. UNKNOWN_RESOURCE indicates a missing required inventory term or individual occurrence. UNSUPPORTED includes anonymous requests and DIRECT equivalence. Invalid terms and options are argument errors. Provider runtime exceptions produce EXECUTION_FAILURE and invalidate the session. Every result carries the exact session context, original operation and resource, options, entries with oriented origins, status, detail, elapsed duration, examined candidates, comparisons and NOT_CHECKED consistency.

## Ownership and isolation

```mermaid
classDiagram
    ReasoningEngine ..> ReasoningSession : prepares
    ReasoningSession *-- InfModel
    ReasoningSession *-- Model
    ReasoningSession ..> NamedExploration : per request
    NamedExploration --> EnumerationOptions
    NamedExploration ..> EnumerationResult
    EnumerationResult --> ReasoningContext
```

```mermaid
sequenceDiagram
    participant Client
    participant S as ReasoningSession
    participant E as NamedExploration
    participant J as Detached Jena graphs
    Client->>S: request with options
    S->>S: acquire monitor and check parent
    S->>E: run with selected inventory
    E->>J: collect candidates and compare hierarchy
    E->>J: check oriented asserted membership
    E-->>S: detached ordered entries and status
    S-->>Client: release monitor and return
```

The same selection and admission rules govern ground and enumeration requests. No parent transaction runs during enumeration. Parent close prevents later admission, and session close serializes with admitted work. Scope does not expand through imports or referenced classes. Each session owns its class inventory and drops it on disposal. Neither models nor iterators escape.

## Proposed Step 8.4 review

Review result interpretation with discovery clients before adding an explicit ConceptExplorer integration. Keep exact asserted edges, asserted multi-edge paths with depth, and established logical consequences as distinct evidence kinds. Require an explicit reasoning session and scope for logical navigation, propagate incomplete statuses, and qualify direction, origin and context in consumer tests. Decide separately whether any compatibility scoring or explanations have sufficient evidence. Existing asserted exploration remains available through its existing APIs.

## Packaged graph qualification and measurements

Final JDK 27 clean reactor run on Windows 11, 24 visible CPUs. The guarded integration test built the default graph once, retained its asserted comparison sets, and reused one prepared model per session. First and warm figures below are elapsed milliseconds. First means first call for that probe in the session. Only PersonSuper was the first enumeration after preparation. Each warm figure is the median of five repeats after the ground cross-check. The direct comparison-limit probe ran once per scope.

| Probe | Returned | Examined | Comparisons | Status | Ontology first / warm ms | Semantic first / warm ms |
|---|---:|---:|---:|---|---:|---:|
| PersonSuper | 2 | 44 | 0 | COMPLETE | 27.602 / 0.180 | 31.974 / 0.053 |
| PersonSub | 11 | 13 | 0 | COMPLETE | 0.302 / 0.137 | 0.145 / 0.019 |
| PersonDirect | 1 | 44 | 5 | COMPLETE | 0.391 / 0.151 | 0.137 / 0.043 |
| Loan | 8 | 119 | 0 | COMPLETE | 0.827 / 0.362 | 0.198 / 0.097 |
| FinancialInstrument | 128 | 590 | 0 | RESULT_LIMIT | 4.485 / 1.509 | 1.658 / 0.989 |
| FinancialInstrumentFull | 581 | 590 | 0 | COMPLETE | 1.946 / 3.320 | 1.217 / 1.510 |
| InstrumentDirect | 0 | 590 | 16384 | COMPARISON_LIMIT | 43.879 / unmeasured | 17.093 / unmeasured |
| Authorization | 1 | 41 | 2 | COMPLETE | 1.153 / 0.100 | 0.751 / 0.040 |
| Italy | 8 | 339 | 0 | COMPLETE | 20.308 / 1.007 | 20.633 / 1.014 |
| ServiceDomain | 1 | 31 | 0 | COMPLETE | 0.106 / 0.050 | 0.108 / 0.052 |
| ArchitecturalElement | 25 | 27 | 0 | COMPLETE | 0.222 / 0.084 | 0.090 / 0.045 |
| HTTPOperation | 2 | 32 | 0 | COMPLETE | 0.217 / 0.066 | 0.067 / 0.049 |

Person's two superclasses include Commons Party (asserted) and Agent (inferred). Loan includes CreditAgreement. FinancialInstrumentFull raises the output allowance to 1,024. All 581 entries were checked as subclasses of FinancialInstrument through ground entailment. The bounded prefix uses the default 128. Person's five directness probes finished, while 16,384 were insufficient for direct FinancialInstrument subclasses. The latter result has no entries.

The Commons BusinessAuthorizations Authorization query returned the FIBO Executives Authorization. Italy returned eight local-premise types including GeographicRegion. The integration test checked the oriented ground origin of every returned entry in each measured successful or truncated page. An exploratory unconstrained type-pattern iterator for Italy spent over two minutes in one provider call. Exhaustive named-class ground probing was also stopped during investigation. Neither experiment yielded a completed exhaustive Italy count.

ServiceDomain has one observed superclass, ArchitecturalElement. The reverse ArchitecturalElement query returned 25 subclasses. HTTPOperation has two observed superclasses including TechnicalElement. All 17 BIAN Service Domain individuals returned an asserted ServiceDomain and inferred ArchitecturalElement in local-premise coverage in SEMANTIC_UNION. ONTOLOGY_UNION reported UNKNOWN_RESOURCE for each. EVIDENCE and DIAGNOSTICS remain ineligible. The test checked the 18 unresolved mappings and performed 3,330 negative representsServiceOperation probes.

The 4,096 default candidate allowance covers the 590 examined FinancialInstrument rows and the 339 local Italy rows with headroom. The lower 128-output default keeps broad branches manageable. The separate comparison cap permits small direct hierarchies and exposes the quadratic cost on the large branch. The maxima are policy ceilings for explicit trusted requests. The measurements establish neither safe latency bounds nor deployment capacity.

| Pass / scope | Copy ms | Prepare ms | Open ms | First ground ms | Ground warm median ms | Dispose ms | Heap before / open after probes / after close and GC request (MiB) |
|---|---:|---:|---:|---:|---:|---:|---|
| 1 / ONTOLOGY_UNION | 263.680 | 2619.024 | 2882.726 | 0.025 | 0.009 | 0.043 | 513.5 / 865.5 / 149.3 |
| 1 / SEMANTIC_UNION | 222.162 | 2508.018 | 2730.207 | 0.019 | 0.006 | 0.045 | 149.3 / 493.3 / 149.3 |
| 2 / ONTOLOGY_UNION | 211.541 | 2691.853 | 2903.441 | 30.174 | 0.005 | 0.035 | 149.3 / 477.3 / 149.3 |
| 2 / SEMANTIC_UNION | 215.542 | 2559.842 | 2775.418 | 29.633 | 0.006 | 0.031 | 149.3 / 469.3 / 149.3 |

The first ground timing on pass one followed enumeration. Pass two measured ground lookup on freshly prepared sessions. Ground warm medians use nine repetitions. Two simultaneous independent sessions each completed eight mixed ground and enumeration iterations. Four concurrent callers also exercised one serialized synthetic session. Whole-JVM heap samples include the retained graph, comparison sets and other tests. Neither peak session memory nor tail latency was measured.

## Final verification and files

The root command `mvn -pl libraries/karabakom-engine -am clean test` succeeded in 1 min 31 s under Temurin 27.0.1.0.2. Surefire reported 361 tests (352 existing and nine new), zero failures, errors or skips. The distribution verifier ran in the ontology module. Guarded integration checks recorded zero unresolved imports and zero observed network attempts. The baseline comprised 195 documents in six families, three supplementary resources, nine named graphs, 390 catalog mappings and 164,101 quads. The distinct ontology, semantic and all-graph unions measured 155,134, 155,680 and 163,998 triples respectively. Full per-graph asserted triple sets compared equal before and after inference.

| Step 8.3 files | Created | Modified |
|---|---|---|
| Production reasoning package | EnumerationOptions.java, EnumerationResult.java, NamedExploration.java | ReasoningEngine.java, ReasoningSession.java, ReasoningCapabilities.java |
| Tests | NamedExplorationTest.java | ReasoningTestGraph.java, ReasoningSessionTest.java, ReasoningIntegrationTest.java |
| Documentation | docs/reasoning-exploration.md | docs/reasoning-engine.md, docs/design/reasoning-engine-design.md, docs/adr/0005-scoped-discovery-reasoning.md |

The working tree already contained the Step 8.2 implementation and graph changes before this increment. No production POM, ontology data, distribution edition or checksum index changed in Step 8.3.
