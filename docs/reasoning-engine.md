# Scoped reasoning engine

Step 8.2 provides on-demand ground entailment in the existing Java library. A session uses Apache Jena 6.3.0 OWL Micro over the exact asserted graph selection. The caller chooses the scope explicitly. Opening an ordinary KnowledgeGraph performs no reasoning work.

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

## Bounded exploration

Use `getSuperClasses`, `getSubClasses`, `getEquivalentClasses` and `getTypes` on the open session. Each accepts a named Node and EnumerationOptions. The capability matrix separately qualifies these four forms, observed direct hierarchy and observed direct types. Named type discovery supports an exhaustive scoped class inventory and an explicitly selected local-premise inventory. Review the measured difference before choosing coverage for a large graph. [Contracts, examples and benchmarks](reasoning-exploration.md)

## Step 8.4 reasoning integration

Bind a caller-owned graph and prepared session to ReasoningAwareExplorer to obtain exact edge, asserted path and logical support for oriented claims. [Integration contract and acceptance](reasoning-integration.md)
