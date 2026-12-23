# SPARQL Query Engine

## Public API

```java
new SparqlQueryEngine(KnowledgeGraph graph)
QueryResult execute(String sparql)
QueryResult execute(String sparql, QueryScope scope, QueryOptions options)

// Narrow integration method, also available directly on KnowledgeGraph:
QueryResult executeQuery(String sparql, QueryScope scope, QueryOptions options)

new QueryScope(QueryScope.Kind kind, List<String> graphIris)
QueryScope QueryScope.ontologyUnion()
QueryScope QueryScope.semanticUnion()
QueryScope QueryScope.namedGraph(String iri)
QueryScope QueryScope.selectedGraphs(List<String> iris)
QueryScope QueryScope.dataset()

new QueryOptions(Duration timeout, int maxSelectRows,
                 int maxRdfTriples, int maxQueryLength)
QueryOptions QueryOptions.defaults()

// Every result:
QueryExecutionStatistics statistics()
void close()

// SelectQueryResult:
List<String> variables()
List<Map<String, Node>> rows()

// AskQueryResult:
boolean answer()

// RdfQueryResult:
Model model()

// QueryExecutionStatistics:
String form()
QueryScope scope()
Duration parsingDuration()
Duration executionDuration()
long rowCount()
long tripleCount()

// SparqlQueryException extends RuntimeException:
new SparqlQueryException(Reason reason, String message, Throwable cause)
Reason reason()
```

Records also expose their canonical constructors and standard value methods.
`QueryScope.Kind` contains `SEMANTIC_UNION`, `ONTOLOGY_UNION`, `NAMED_GRAPH`, `SELECTED_GRAPHS`,
`DATASET`. Failure `Reason` contains `SYNTAX`, `UNSUPPORTED`, `PROHIBITED`, `SCOPE`,
`TIMEOUT`, `LIMIT`, `EXECUTION`. Invalid option/scope shapes use standard argument
validation exceptions. Closed or nested snapshot reads retain `IllegalStateException`.

No additional QueryBinding abstraction was needed: immutable maps of native Jena
Nodes preserve RDF terms without introducing a second RDF value model.

## Execution behavior

SELECT, ASK, CONSTRUCT and native DESCRIBE are supported. Standard FILTER,
OPTIONAL, UNION, VALUES, BIND, GRAPH, property paths, aggregation, GROUP BY,
ORDER BY, DISTINCT, subqueries, EXISTS and NOT EXISTS remain native ARQ operations.

Default execution exposes ontology graphs and their distinct union. SEMANTIC_UNION also exposes assertion graphs. See the [semantic exploration record](bian-semantic-exploration.md). NAMED_GRAPH exposes one family as both
default and named graph. SELECTED_GRAPHS exposes the selected distinct union as
default and only selected named graphs. DATASET retains the empty default graph
and all configured named graphs. An out-of-scope GRAPH pattern cannot reach
excluded data; it has no solutions, following SPARQL dataset semantics. An unknown
graph supplied as a scope parameter is an explicit SCOPE failure.

Parsing and policy validation precede execution. A scoped link view borrows native
graphs, wrapped read-only, without copying stored triples. Query execution and
consumption run in one snapshot READ transaction. Finally blocks release execution
and transaction resources after success and errors. Concurrency and graph closure
continue to use KnowledgeGraph's lifecycle lock. No iterator or view escapes.

SELECT/ASK results are immutable detached values. RDF results are independent,
mutable Models that the caller must close. Mutating them cannot change the source
snapshot. DESCRIBE follows native ARQ behavior and is implementation-dependent.

The policy rejects Update, SERVICE in all expression/pattern positions, FROM,
FROM NAMED, arbitrary extension functions and custom aggregates. It also disables
service and property-function execution in local ARQ contexts. Only native XSD
cast functions are retained in a private function registry. Host customizations
of DESCRIBE handlers fail closed. Query text and values are not logged by the
engine. The [ADR](adr/0002-offline-sparql-query-engine.md) documents the native
5.5.0 implementation details and trusted-JVM boundary.

Defaults are 30 seconds, 10,000 SELECT rows, 100,000 distinct RDF result triples
and 65,536 UTF-16 input characters. Native overall timeout covers lazy consumption;
monotonic deadline checks additionally cover RDF insertion and post-query
DESCRIBE work. SELECT reads incrementally; native CONSTRUCT/DESCRIBE use a bounded
destination graph. Exceeding a budget fails the query, closes partial results and
never silently truncates data. Query-level LIMIT is not rewritten.

Successful statistics separate parsing/policy from combined execution and
materialization. Failures carry an explicit reason and original cause, not a
misleading empty result or success record.

## Remaining limitations

- Budgets are cooperative. They do not cap all intermediate ARQ allocations,
  parsing recursion, regex execution, CPU time or JVM heap.
- Native DESCRIBE can retain its resource set before producing bounded output.
  Its exact composition is Jena-specific; custom handlers are refused.
- The host JVM and installed Java/ARQ extensions remain trusted; this is not an
  operating-system sandbox. Arbitrary extension functions, property procedures,
  federation, query-level dataset loading and Update are intentionally unavailable.
- SELECT results are bounded in-memory snapshots, not a streaming public API.
  RDF Models are mutable and callers coordinate their access and close them.
- Timings combine native planning, execution and materialization where those
  phases cannot reliably be separated.

No unresolved test or ontology-loading failure remains. Work stops at the query
layer; no Step 7 Concept Explorer or other future component is implemented.
