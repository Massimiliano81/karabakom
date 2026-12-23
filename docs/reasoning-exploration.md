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

## Step 8.4 reasoning integration

ReasoningAwareExplorer consumes one bounded inventory and preserves its exact origin, status, coverage, context and ordering while attaching scoped evidence. [Integration contract and acceptance](reasoning-integration.md)
