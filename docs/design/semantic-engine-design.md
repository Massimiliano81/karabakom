# Semantic Engine facade design

SemanticEngine publishes a ready object only after its snapshot is committed and its component references are initialized. The configuration has three source identifiers. Existing request records carry operation policies. No builder or container is necessary to assemble the default graph.

```mermaid
classDiagram
    SemanticEngine --> SemanticEngineConfiguration : open
    SemanticEngine *-- KnowledgeGraph
    SemanticEngine *-- SparqlQueryEngine
    SemanticEngine *-- ConceptExplorer
    SemanticEngine *-- ReasoningEngine
    SemanticEngine *-- SemanticMatcher
    SemanticEngine *-- ShaclValidationEngine
    SemanticEngine *-- SemanticExplanationEngine
    SemanticEngine --> Statistics
    SemanticEngine --> Capabilities
    ReasoningEngine --> ReasoningSession : creates for caller
    ReasoningAwareExplorer --> ReasoningSession : borrows
    Statistics --> KnowledgeGraphStatistics
```

```mermaid
flowchart LR
    Consumer[Trusted Java consumer] --> F[SemanticEngine]
    Config[Local catalogs and sources inventory] --> B[OntologyResolver and OntologyLoader]
    B --> K[KnowledgeGraphBuilder]
    K --> G[Immutable named graphs]
    F --> Q[Asserted SPARQL and concept explorer]
    Q --> G
    F --> M[SemanticMatcher]
    M --> Q
    F --> R[Explicit reasoning session]
    R --> G
    F --> V[SHACL validation]
    G -->|Scoped data copy| V
    Inputs[Caller model and shape capture] --> V
    F --> E[Detached explanation]
    Observations[Caller-selected recorded results] --> E
```

```mermaid
sequenceDiagram
    participant C as Caller
    participant F as SemanticEngine
    participant L as Local resource and catalog loaders
    participant B as KnowledgeGraphBuilder
    participant G as KnowledgeGraph
    participant S as ReasoningSession
    C->>F: open(configuration)
    F->>L: Load catalog and parse local sources inventory
    F->>B: Build root using resolver, recursive loader and classifier
    B->>G: Commit named graphs and document index
    B-->>F: Owned snapshot
    F-->>C: Ready engine
    C->>F: openSession(explicit scope, options)
    F->>G: ReasoningEngine copies eligible asserted data in READ
    F-->>C: Caller-owned prepared session
    C->>F: match(request, session)
    F->>S: Matcher borrows compatible session when requested
    F-->>C: Original detached match
    C->>S: close()
    C->>F: close()
    F->>G: Wait for admitted graph reads and dispose dataset
```

## Construction and failure boundaries

OntologyCatalogLoader loads the configured mapping closure once. OntologyResourceLoader opens the local source inventory with uncached streams, including the backing-URL check for JAR resources. OntologySourceClassifier parses that stream before it closes. OntologyResolver and OntologyLoader feed KnowledgeGraphBuilder. The builder owns its dataset until commit and covers abort, transaction end and disposal on failure. After successful transfer, any exception during component construction closes the published graph before the exception escapes open. The facade returns no partially initialized object.

There is one operational graph per engine. No borrowed-graph overload is necessary for the default or explicitly configured bootstrap. Direct component constructors remain available to applications that already own graphs. The facade verifies the session UUID for every session-taking method, even if a match strategy ultimately uses only asserted evidence. The session-aware explorer and matcher retain their effective-selection checks. Historical detached output can carry any original UUID.

## Lifecycle and concurrency

Initialization and failure are represented by the outcome of open. The published facade delegates its ready/closed state to KnowledgeGraph. Obtaining a component does not acquire a transaction. A cached query or explorer still reaches the same graph admission boundary on subsequent live reads. Explicit statistics scans run in separate read transactions over the immutable build. Close may interleave between them and reject the second read.

Session preparation copies its selected graph, prepares OWL Micro outside the transaction, and checks whether its parent closed before returning. Session calls have their original monitor and parent check. Engine close does not take a session monitor. The caller owns session disposal irrespective of admission of later operations. Independent caller-model validation admitted before closure can complete. Results that own models, including RDF query results, remain the caller's responsibility. Capabilities and the explanation component are independent of graph availability.

The engine introduces no persistent union, inferred dataset, session registry or cache. Its structural metadata is immutable. The explicit overview scan incurs full distinct-union traversal cost. Operational time budgets are observational. Concurrency, provider work, memory and host safety retain the qualifications of the underlying components.

## Consumer boundaries

The registry retains its own asset identities and lifecycle and requests engine validation against its selected publication base. A mapping consumer can store explicit mappings and evidence without treating a matcher observation as a new asserted triple. A discovery consumer can choose its authorized selection, candidate generation, policy and independent explanation. Each should retain build and shape identities, scope, original statuses and partial evidence. Authentication, authorization, persistence and admission remain application responsibilities.

The [public API guide](../semantic-engine.md) provides the quickstart and exact facade signatures. The [acceptance report](../analysis/semantic-engine-acceptance.md) records measurements, artifacts, evidence and remaining limitations.
