# Scoped reasoning engine

Step 8.2 provides on-demand ground entailment in the existing Java library. A session uses Apache Jena 5.5.0 OWL Micro over the exact asserted graph selection. The caller chooses the scope explicitly. Opening an ordinary KnowledgeGraph performs no reasoning work.

```java
var engine = new ReasoningEngine();
var person = NodeFactory.createURI("https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Person");
var agent = NodeFactory.createURI("https://www.omg.org/spec/Commons/PartiesAndSituations/Agent");
try (var session = engine.open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
    var result = session.entails(Triple.create(person, RDFS.subClassOf.asNode(), agent));
    // ENTAILED, INFERRED on the packaged graph. The caller still owns graph.
}
```

## Public surface

The production package is `org.karabakom.engine.reasoning`. The engine uses the installed `OWLMicroReasonerFactory` and exposes no provider SPI. Applications can keep a stateless engine and explicitly manage one or more sessions.

| API | Responsibility |
|---|---|
| `new ReasoningEngine()` | Construct a coordinator without preparing or retaining a graph. |
| `Map<ReasoningCapabilities.Form, ReasoningCapabilities.Level> capabilities()` | Immutable qualification matrix for the single regime. |
| `ReasoningSession open(KnowledgeGraph graph, QueryScope scope, ReasoningOptions options)` | Copy, bind and prepare synchronously. Successful return means the session is ready. |
| `new ReasoningOptions(long maxAssertedTriples, Duration preparationBudget, Duration operationBudget)` | Positive distinct input limit and observational time budgets. |
| `ReasoningOptions.defaults()` | 250,000 triples, two minutes for opening, ten seconds per admitted ground request. |
| `ReasoningOptions requireHardDeadline()` | Reject a hard deadline requirement with UnsupportedOperationException. |
| `EntailmentResult entails(Triple claim)` | Serialized, oriented check using Jena immutable RDF terms. |
| `ReasoningContext context()`, `long assertedTriples()` | Exact source selection, actual snapshot UUID, provider factory URI, Jena version, profile, options and distinct input size. |
| `Duration snapshotDuration()`, `Duration preparationDuration()` | Opening phases measured with a monotonic clock. |
| `ReasoningSession.State state()`, `void close()` | Inspect local resource state or dispose once. Detached metadata remains readable. |

EntailmentResult exposes `claim()`, `status()`, `origin()`, `context()`, `consistency()`, `duration()` and `detail()`. ReasoningException exposes `reason()` for input cap, preparation deadline and provider initialization failures. Errors in scope or RDF arguments and attempts to use a closed graph/session retain argument/state exception semantics.

```mermaid
classDiagram
    ReasoningEngine ..> KnowledgeGraph : borrow
    ReasoningEngine ..> ReasoningSession : opens
    KnowledgeGraph ..> OntologyGraphView : transaction-bound
    ReasoningSession --> KnowledgeGraph : check closure
    ReasoningSession *-- Model : detached assertions
    ReasoningSession *-- InfModel : OWL Micro
    ReasoningSession --> ReasoningContext
    ReasoningSession ..> EntailmentResult
    EntailmentResult --> ReasoningContext
    ReasoningContext --> GraphDescriptor
    ReasoningContext --> ReasoningOptions
```

## Selection and ownership

KnowledgeGraph selects descriptors in one place for SPARQL and reasoning. ONTOLOGY_UNION includes all ONTOLOGY descriptors. SEMANTIC_UNION also includes ASSERTIONS. Named or explicitly selected graphs must all exist and have eligible roles. One unknown, EVIDENCE or DIAGNOSTICS graph rejects the whole reasoning request. DATASET is rejected. Ordinary asserted SPARQL continues to support all of its existing scopes. Concept Explorer keeps its asserted hierarchy traversal semantics.

The narrow readReasoningInput callback receives immutable descriptors and an expiring read-only view. The engine copies distinct triples from that union directly into a private same-term model inside one READ transaction under the lifecycle read lock. This preserves lexical RDF terms and blank-node connectivity across triples. It neither reparses documents nor dereferences imports. SHACL files have no automatically selected descriptor. Source graph identity is preserved in the context. The union alone cannot supply an individual premise's graph or document provenance.

```mermaid
sequenceDiagram
    participant A as Application
    participant E as ReasoningEngine
    participant G as KnowledgeGraph
    participant S as ReasoningSession
    A->>E: open(graph, scope, options)
    E->>G: readReasoningInput
    G->>G: lock, begin READ, resolve and validate descriptors
    G-->>E: callback copies selected triples
    G->>G: invalidate view, end READ, unlock
    E->>E: bind private OWL Micro model and prepare
    E-->>A: ready session
    A->>S: entails(ground claim)
    S->>S: serialize, check parent, check assertion then inference
    S-->>A: detached result and context
    A->>S: close
    S->>S: release inference and asserted models
```

Each successful build already has a UUID. New builds receive distinct identities even with identical RDF. No generation counter, permanent dataset, derived graph or shared cache is needed. A named graph can mention terms whose defining graph is outside the session. Such references never expand visibility. Applications enforce banking authorization before requesting a scope.

## Ground-claim contract

| Claim form | Qualification |
|---|---|
| Named subclass or subproperty | Positive directional subsumption via `rdfs:subClassOf` or `rdfs:subPropertyOf`. A missing reverse answer leaves strictness unknown. |
| Named class or property equivalence | Exact asserted triple, positive equivalentClass/equivalentProperty rule consequence or both corresponding subsumption directions. |
| Named individual type | Positive `rdf:type` consequences, including supported class hierarchy, domain and range propagation. |
| Instance property relationship | Named subject, application predicate and named or literal object. Partial rule coverage includes qualified inverse and subproperty consequences. This queries the resulting relationship rather than enumerating schema inverses. |
| Disjointness | Unqualified. |
| Cardinality, property chains, arbitrary anonymous expressions, complete consistency, explanations | Outside the public reasoning contract. |

Use complete RDF terms. A single Triple interface preserves orientation for all qualified forms. Reserved vocabulary predicates are gated before asserted membership is checked. Variables, wildcard nodes, invalid/relative IRIs, invalid literals and illegal RDF positions are rejected. Anonymous class-expression queries and unqualified predicate forms return UNSUPPORTED. Session enumeration uses a separate bounded API. Inferred SPARQL remains outside the contract.

An exact match in the selected asserted input yields ENTAILED/ASSERTED even when also derivable. An additional positive consequence yields ENTAILED/INFERRED. A supported miss yields NOT_ESTABLISHED/NONE. Absence supplies no negation under open-world semantics. Distinct names do not supply evidence of distinct individuals. The engine never runs full validation. All results carry NOT_CHECKED for consistency. The combined closure's unrestricted consistency remains unknown. Callers with independently known inconsistent data should exclude that context from discovery.

## Lifecycle and budgets

Opening proceeds from private initialization through copying and preparation to READY. A failed open releases partially created models and publishes no session. Normal close serializes with active ground operations. A provider execution exception releases model references, marks the session FAILED and returns EXECUTION_FAILURE with no semantic origin. Later calls fail. An explicit close moves the local state to CLOSED and is idempotent. Fatal JVM errors propagate after cleanup.

Entailment admission checks the parent close flag under the session monitor. A parent close that wins admission prevents execution. An operation already admitted may complete on its detached model while parent close returns. A newly queued operation rechecks both states on admission. The parent owns no sessions and does not wait for detached inference. Callers close their own sessions even after parent closure. No lifecycle lock or dataset transaction spans a ground request.

The copy checks elapsed time per visited triple and checks the cap before adding each distinct triple. After detachment the engine checks the preparation clock before and after Jena binding/preparation. A blocked lock acquisition or provider call may exceed its budget. Ground operation timing starts after session monitor acquisition and includes validation and lookup. A late completed lookup returns TIMEOUT with no origin. Timeout discards the answer and leaves the session available; a provider failure invalidates it. There is no automatic retry, background cancellation, worker pool or hard memory guarantee. The caller bounds concurrent sessions and request queues. Deployment directly against untrusted remote workloads remains unqualified.

## Real-resource verification

The guarded production test opens actual packaged scopes. Person → Party is asserted. Person → Commons Agent, SpotContract → Agreement, Loan → CreditAgreement, FinancialInstrument → Agreement, Commons Authorization → FIBO Authorization and Italy → GeographicRegion are inferred. The real GLEIF individual acquires the Commons playsRole relationship to its FIBO service-provider individual. BIAN HTTPOperation → TechnicalElement is inferred from vocabulary alone.

SEMANTIC_UNION established all 17 Service Domain → ArchitecturalElement types and all 17 additional describesElement relationships. ONTOLOGY_UNION returned NOT_ESTABLISHED for every corresponding ground claim. All 18 unresolved diagnostic operation subjects were checked against the 185 named subject/object resources occurring in the BIAN assertion graph. Zero of those 3,330 representsServiceOperation claims was established. This finite check supplies no universal negation. All nine asserted graph triple sets compared equal before and after the reasoning workloads. The test observed zero proxy-mediated network attempts.

Synthetic tests cover exact graph selection, lexical literal identity, connected blank nodes, duplicate removal, malformed and unsupported forms, preparation limits, late results, provider failure, parent closure during an admitted operation, idempotent close and caller ownership. Four threads also issued 80 requests through one shared session. A separate real-data workload opened two independently scoped sessions concurrently and executed eight positive requests in each. These bounded tests qualify the specified admission and serialization behavior. Production throughput, tail latency, peak memory and cancellation still require workload-specific qualification.

## Production integration measurements

The final reactor run used Windows 11 amd64, Temurin 27.0.1.0.2, 24 visible processors and a 17,037,262,848-byte maximum JVM heap. The test ran in the existing Surefire JVM after earlier engine tests. One timed graph bootstrap took 2.307 s and coordinator construction took 0.883 ms. JVM startup is outside these measurements. The 8.1 fresh-process medians measure a different workload.

Four sessions opened sequentially against the same immutable graph. Each row measures the first Person → Agent request on that prepared session, followed by the median of nine repeats. Preparation can leave work for the first lookup. Open includes both copy and preparation. Disposal excludes the subsequent GC request.

| Scope / pass | Distinct triples | Open ms | Copy ms | Prepare ms | First lookup ms | Warm median µs | Dispose µs |
|---|---:|---:|---:|---:|---:|---:|---:|
| Ontology 1 | 155134 | 2976.8 | 337.6 | 2638.5 | 54.36 | 23.1 | 64.8 |
| Semantic 1 | 155680 | 2405.5 | 205.0 | 2200.4 | 40.17 | 12.2 | 56.4 |
| Ontology 2 | 155134 | 2453.6 | 177.9 | 2275.7 | 29.52 | 14.9 | 23.0 |
| Semantic 2 | 155680 | 2309.1 | 181.6 | 2127.5 | 27.20 | 4.5 | 28.9 |

| Scope / pass | JVM heap before open, bytes | After ground probes, bytes | After close and GC request, bytes |
|---|---:|---:|---:|
| Ontology 1 | 1378092168 | 1730413704 | 156239176 |
| Semantic 1 | 156239176 | 508560712 | 156240328 |
| Ontology 2 | 156240328 | 491784648 | 156240400 |
| Semantic 2 | 156240400 | 491784720 | 156240824 |

The test retained the source KnowledgeGraph and comparison triple sets throughout. Earlier tests and ordinary garbage collection contribute to these whole-JVM readings. Post-disposal samples clustered around 149 MiB. Four samples establish neither a leak bound nor a production capacity estimate. A final bounded concurrent run opened one session per scope. Process RSS, saturation throughput and tail latency were outside this qualification.

The JDK 27 reactor completed in 1 min 18 s. All 340 existing tests and 12 new tests passed with zero failures, errors or skips. The source and packaged BIAN directories passed the existing independent distribution verifier. All ontology resources, graph counts and production dependencies were preserved.

## Bounded exploration

Use `getSuperClasses`, `getSubClasses`, `getEquivalentClasses` and `getTypes` on the open session. Each accepts a named Node and EnumerationOptions. The capability matrix separately qualifies these four forms, observed direct hierarchy and observed direct types. Named type discovery supports an exhaustive scoped class inventory and an explicitly selected local-premise inventory. Review the measured difference before choosing coverage for a large graph. [Contracts, examples and benchmarks](reasoning-exploration.md)

## Step 8.4 reasoning integration

Bind a caller-owned graph and prepared session to ReasoningAwareExplorer to obtain exact edge, asserted path and logical support for oriented claims. [Integration contract and acceptance](reasoning-integration.md)
