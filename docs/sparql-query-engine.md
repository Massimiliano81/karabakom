# Step 6: SPARQL Query Engine implementation report

## Verification

Executed from the repository root with Temurin **27.0.1.0.2**, without preview features:

```text
mvn -pl libraries/karabakom-engine -am clean test
BUILD SUCCESS
Tests run: 267, Failures: 0, Errors: 0, Skipped: 0
```

All previous 217 tests ran unchanged. The increment adds 49 unit-test invocations
and one full-source integration test. The final clean build completed in 41.935
seconds on 2026-11-27. A subsequent isolated run of `SparqlQueryIntegrationTest`
also passed, for first-query measurements in a fresh Surefire JVM.

The ontology baseline remains unchanged:

| Metric | Observed |
| --- | ---: |
| Ontology documents | 187 |
| Family named graphs | 5 |
| Stored quads | 154,663 |
| Distinct ontology-union triples | 154,560 |
| Unresolved imports | 0 |
| Network attempts observed by integration-test proxy guard | 0 |

No dependencies, Maven configuration, source catalogs or third-party resources
were changed. Compilation introduced no deprecated-API warnings. Maven's existing
Java 27 internal-API warnings and the expected absence of an SLF4J runtime provider
remain unrelated to this increment.

Local verification logs are under `libraries/karabakom-engine/target/`:
`query-final.log` and `query-measurements.log`. These are disposable build artifacts,
removed by subsequent `clean` operations, not source documentation dependencies.

## Created and modified files

Production paths below are relative to
`libraries/karabakom-engine/src/main/java/org/karabakom/engine/`.

| File | Responsibility |
| --- | --- |
| `query/SparqlQueryEngine.java` | Borrowed-snapshot query facade, default and explicit execution options |
| `query/QueryScope.java` | Immutable logical graph visibility, including scope kind and validated names |
| `query/QueryOptions.java` | Validated immutable timeout, output and input budgets |
| `query/QueryResult.java` | Sealed detached-result and close contract |
| `query/SelectQueryResult.java` | Ordered variables and immutable Node bindings; absent key means unbound |
| `query/AskQueryResult.java` | Boolean answer with execution metadata |
| `query/RdfQueryResult.java` | Caller-owned mutable detached Model with explicit close |
| `query/QueryExecutionStatistics.java` | Successful form, scope, timings and result counts |
| `exception/SparqlQueryException.java` | Failure categories with preserved original causes |
| `graph/SparqlExecution.java` | Package-private ARQ validation, scoped views, bounded consumption and cleanup |

Modified `graph/KnowledgeGraph.java` adds `executeQuery` and extracts its existing
private READ lifecycle boundary into `inRead`. Existing public read APIs and
ownership behavior are preserved. No underlying Dataset or mutable source Model
is exposed. OntologyLoader and the other loading components are unchanged.

New tests, relative to `libraries/karabakom-engine/src/test/java/`:

- `org/karabakom/engine/graph/SparqlQueryEngineTest.java` — 49 invocations covering
  forms, terms, scopes, SPARQL features, prohibited constructs, global extension
  overrides, cleanup, deterministic native cancellation, budgets and concurrency.
- `org/karabakom/engine/query/SparqlQueryIntegrationTest.java` — complete real
  closure, semantic queries, provenance, offline guard and indicative measurements.

New documentation:

- `docs/adr/0002-offline-sparql-query-engine.md`.
- `docs/sparql-query-engine.md`, this report.

Every new Java file has the Apache-2.0 SPDX first line. Existing files and all
third-party licenses remain intact.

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

## Concrete API examples and actual results

These examples assume an already built `KnowledgeGraph graph`. The engine borrows
it; the application remains responsible for closing the graph.

### FIBO class labels and definitions

```java
var engine = new SparqlQueryEngine(graph);
var result = (SelectQueryResult) engine.execute("""
    PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
    PREFIX skos: <http://www.w3.org/2004/02/skos/core#>
    PREFIX people: <https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/>
    SELECT ?label ?definition {
        people:Person rdfs:label ?label; skos:definition ?definition
    }
    """);
Node label = result.rows().getFirst().get("label");
String language = label.getLiteralLanguage(); // "en"
```

Observed row: `"person"@en`, definition
`"individual human being, with consciousness of self"`.

### Cross-family FIBO → OMG navigation

```java
var result = (SelectQueryResult) engine.execute("""
    PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
    PREFIX people: <https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/>
    SELECT ?parent ?label {
        people:Person rdfs:subClassOf ?parent .
        ?parent rdfs:label ?label
        FILTER(isIRI(?parent))
    }
    """);
```

Observed parent: `https://www.omg.org/spec/Commons/PartiesAndSituations/Party`,
label `"party"`. This joins a FIBO relationship with the OMG declaration through
the default union, without reasoning. Five directly declared named subclasses of
Person were returned: LegallyCompetentNaturalPerson, Adult, LegalWorkingAgePerson,
Minor and InstitutionalPerson, with their actual FIBO IRIs preserved in results.

### Query a selected family

```java
String familyGraph = graph.graphs().stream()
    .filter(descriptor -> descriptor.familyId().equals("fibo"))
    .findFirst().orElseThrow().graphIri();
var count = (SelectQueryResult) engine.execute(
    "SELECT (COUNT(*) AS ?count) { ?s ?p ?o }",
    QueryScope.namedGraph(familyGraph), QueryOptions.defaults());
```

Observed FIBO count: **134,232**. Union count: **154,560**. DATASET default count:
**0**. `GRAPH ?graph` aggregation returns five graph rows totalling **154,663**.

| Actual graph IRI suffix after `urn:karabakom:graph:ontology:` | Triples |
| --- | ---: |
| karabakom-root | 8 |
| fibo | 134,232 |
| omg-commons | 3,695 |
| omg-mvf | 309 |
| omg-lcc | 16,419 |

These names occur only in application configuration, tests and examples, not
production query classification logic.

### OMG LCC country metadata

```java
var italy = (SelectQueryResult) engine.execute("""
    PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
    PREFIX skos: <http://www.w3.org/2004/02/skos/core#>
    SELECT ?label ?definition {
      <https://www.omg.org/spec/LCC/Countries/ISO3166-1-CountryCodes/Italy>
          rdfs:label ?label; skos:definition ?definition
    }
    """);
```

Observed label: `"Italia (l')"@it`; definition: `"the country of Italy"`.

### Boolean and owned RDF results

```java
boolean present = ((AskQueryResult) engine.execute("""
    ASK {
      <https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Person>
        a <http://www.w3.org/2002/07/owl#Class>
    }
    """)).answer(); // true

try (var description = (RdfQueryResult) engine.execute("""
    DESCRIBE <https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Person>
    """)) {
    long triples = description.model().size(); // observed: 46
}

try (var constructed = (RdfQueryResult) engine.execute("""
    PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
    PREFIX people: <https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/>
    CONSTRUCT { people:Person rdfs:label ?label }
    WHERE { people:Person rdfs:label ?label }
    """)) {
    constructed.model().removeAll(); // changes only this detached result
}
```

The CONSTRUCT result had one triple before mutation. Other integration results:
20 OWL classes in an explicitly limited ordered page, 187 ontology metadata rows,
2,523 distinct declared import triples, and actual FIBO object properties including
`People/hasCitizenship`. Counts remain unchanged after mutating RDF results.

## Indicative performance observations

Environment: Windows 11 amd64, Temurin JVM `27.0.1.0.2+1`, 24 reported processors,
no explicit Surefire JVM arguments, maximum heap 17,037,262,848 bytes. No JMH or
additional production dependency was introduced.

The isolated integration run loads one complete snapshot before measuring. Each
query has a first invocation, five warm-up invocations and twenty measured samples;
the table reports sample 11 of the sorted twenty as the warm median. Timings
include parsing, policy validation, transaction entry, execution, materialization
and result close; ontology initialization is excluded. No results are cached.
Only the first SELECT is the first query in that JVM. Later “first” measurements
are first-use of their query shape after preceding workloads, not independent cold
processes. Jena has already initialized during ontology loading.

| Query shape | First invocation ms | Warm median ms | Warm min–max ms |
| --- | ---: | ---: | ---: |
| SELECT 20 ordered OWL classes | 90.891 | 1.597 | 1.159–5.448 |
| ASK for FIBO Person | 1.048 | 0.492 | 0.352–1.615 |
| FIBO Person → OMG parent label | 7.748 | 0.723 | 0.567–1.823 |
| COUNT of distinct union triples | 92.997 | 111.921 | 97.424–163.643 |
| COUNT of FIBO graph triples | 64.205 | 63.415 | 57.481–79.549 |

Live heap observations before/after each group of 26 executions, in bytes:

| Query shape | Before | After |
| --- | ---: | ---: |
| SELECT classes | 281,627,432 | 315,181,864 |
| ASK | 315,181,864 | 315,181,864 |
| Cross-ontology join | 315,181,864 | 323,570,472 |
| Union count | 323,570,472 | 931,073,160 |
| Named count | 931,073,160 | 551,760,664 |

GC can occur between observations; these figures are neither retained-per-query
memory nor process RSS, a peak measurement or evidence of a leak. Full union scans
allocate substantially more temporary state than selective lookups. No reliable
per-query CPU attribution was measured. Full-suite warm medians differed (5.194,
1.294, 1.622, 116.148 and 65.780 ms respectively), illustrating test-order, JIT and
GC sensitivity. These observations are not rigorous benchmarks or latency guarantees.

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
