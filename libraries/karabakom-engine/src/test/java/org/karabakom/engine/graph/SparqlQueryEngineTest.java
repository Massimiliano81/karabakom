// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.ReadWrite;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.exception.SparqlQueryException;
import org.karabakom.engine.exception.SparqlQueryException.Reason;
import org.karabakom.engine.query.*;

/**
 * Exercises the public detached-result API against two small transactional family
 * graphs. Shared triples and blank nodes expose set/bag and graph-scope mistakes.
 * Dataset references exist only in these package-local tests to assert transaction
 * cleanup directly. No test fixture requires remote resources or timing races.
 */
class SparqlQueryEngineTest {
    private static final String A = "urn:test:graph:a";
    private static final String B = "urn:test:graph:b";
    private static final String PREFIX = "PREFIX t: <urn:test:> ";

    @Test
    void preservesTermsUnboundVariablesOrderingAndDuplicateRows() {
        var ds = dataset();
        try (var graph = snapshot(ds)) {
            var engine = new SparqlQueryEngine(graph);
            var result = select(engine, "SELECT ?u ?n ?lang ?plain ?blank ?missing WHERE { "
                    + "t:s t:p ?u; t:number ?n; t:label ?lang; t:plain ?plain; t:blank ?blank . "
                    + "OPTIONAL { t:s t:absent ?missing } VALUES ?duplicate { 1 1 } } ORDER BY ?u");
            assertEquals(List.of("u", "n", "lang", "plain", "blank", "missing"), result.variables());
            assertEquals(2, result.rows().size());
            assertEquals(result.rows().getFirst(), result.rows().getLast());
            var row = result.rows().getFirst();
            assertEquals("urn:test:o", row.get("u").getURI());
            assertEquals("007", row.get("n").getLiteralLexicalForm());
            assertEquals("http://www.w3.org/2001/XMLSchema#integer", row.get("n").getLiteralDatatypeURI());
            assertEquals("it", row.get("lang").getLiteralLanguage());
            assertEquals("ciao", row.get("lang").getLiteralLexicalForm());
            assertEquals("plain", row.get("plain").getLiteralLexicalForm());
            assertTrue(row.get("blank").isBlank());
            assertFalse(row.containsKey("missing"));
            assertEquals(1, select(engine, "SELECT DISTINCT ?u { t:s t:p ?u VALUES ?x {1 1} }").rows().size());
            assertThrows(UnsupportedOperationException.class, () -> result.rows().clear());
            assertThrows(UnsupportedOperationException.class, () -> row.clear());
            assertEquals(2, result.statistics().rowCount());
            assertEquals("SELECT", result.statistics().form());
            assertFalse(ds.isInTransaction());
            graph.close();
            assertEquals("007", result.rows().getFirst().get("n").getLiteralLexicalForm());
        }
    }

    @Test
    void scopesPreserveUnionSetsAndNamedMembershipWithoutEscape() {
        try (var graph = snapshot(dataset())) {
            var engine = new SparqlQueryEngine(graph);
            assertEquals(1, select(engine, "SELECT * {t:s t:p t:o}").rows().size());
            assertEquals(2, select(engine, "SELECT ?g {GRAPH ?g {t:s t:p t:o}}").rows().size());
            for (var scope : List.of(QueryScope.namedGraph(A), QueryScope.selectedGraphs(List.of(A)))) {
                assertFalse(ask(engine, "ASK { GRAPH <" + B + "> {?s ?p ?o} }", scope));
                assertFalse(ask(engine, "ASK { t:o t:q t:end }", scope));
                assertFalse(ask(engine, "ASK {GRAPH <urn:x-arq:UnionGraph> {t:o t:q t:end}}", scope));
                var names = (SelectQueryResult) engine.execute(PREFIX + "SELECT DISTINCT ?g {GRAPH ?g {?s ?p ?o}}", scope, QueryOptions.defaults());
                assertEquals(List.of(Map.of("g", org.apache.jena.graph.NodeFactory.createURI(A))), names.rows());
                try (var described = (RdfQueryResult) engine.execute(PREFIX + "DESCRIBE t:o", scope, QueryOptions.defaults())) {
                    assertFalse(described.model().contains(null, described.model().createProperty("urn:test:q")));
                }
            }
            assertTrue(ask(engine, "ASK {t:s t:p/t:q t:end}", QueryScope.ontologyUnion()));
            assertTrue(ask(engine, "ASK {t:s t:p/t:q t:end}", QueryScope.selectedGraphs(List.of(A, B))));
            assertFalse(ask(engine, "ASK {?s ?p ?o}", QueryScope.dataset()));
            assertTrue(ask(engine, "ASK {GRAPH ?g {?s ?p ?o}}", QueryScope.dataset()));
            assertEquals(Reason.SCOPE, assertThrows(SparqlQueryException.class, () -> engine.execute("ASK {}",
                    QueryScope.namedGraph("urn:test:missing"), QueryOptions.defaults())).reason());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "SELECT ?s { ?s t:p t:o FILTER(?s = t:s) }",
        "SELECT ?s { { ?s t:p t:o } UNION { ?s t:absent t:o } }",
        "SELECT ?n { VALUES ?v {1 2} BIND(?v + 1 AS ?n) FILTER(?n = 2) }",
        "SELECT (COUNT(?s) AS ?n) { ?s t:p t:o } GROUP BY ?s HAVING(COUNT(?s) = 1)",
        "SELECT ?s { {SELECT ?s { ?s t:p t:o }} FILTER EXISTS {?s t:number ?n} }",
        "SELECT ?s { ?s t:p t:o FILTER NOT EXISTS {?s t:absent ?v} }",
        "SELECT ?s { ?s t:p/t:q t:end }",
        "SELECT (<http://www.w3.org/2001/XMLSchema#integer>(\"12\") AS ?n) {}",
        "SELECT (STRLEN(\"SERVICE FROM LOAD\") AS ?n) {} # SERVICE <http://invalid.test/> {}"
    })
    void delegatesStandardFeaturesToArq(String query) {
        try (var graph = snapshot(dataset())) {
            assertEquals(1, select(new SparqlQueryEngine(graph), query).rows().size());
        }
    }

    @Test
    void emptyResultsAndDetachedRdfOwnership() {
        try (var graph = snapshot(dataset())) {
            var engine = new SparqlQueryEngine(graph);
            assertTrue(select(engine, "SELECT ?s {?s t:missing ?o}").rows().isEmpty());
            assertFalse(ask(engine, "ASK {?s t:missing ?o}", QueryScope.ontologyUnion()));
            for (String query : List.of("CONSTRUCT {t:s t:p ?o} WHERE {t:s t:p ?o}", "DESCRIBE t:s")) {
                Model model;
                try (var result = (RdfQueryResult) engine.execute(PREFIX + query)) {
                    model = result.model();
                    assertTrue(model.contains(model.createResource("urn:test:s"), model.createProperty("urn:test:p"), model.createResource("urn:test:o")));
                    model.removeAll();
                    assertTrue(ask(engine, "ASK {t:s t:p t:o}", QueryScope.ontologyUnion()));
                }
                assertTrue(model.isClosed());
            }
            var result = (RdfQueryResult) engine.execute(PREFIX + "CONSTRUCT {[] t:p ?x} WHERE {VALUES ?x {1 2}}");
            graph.close();
            try (result) {
                assertEquals(2, result.model().size());
                assertEquals(2, result.model().listSubjects().toSet().size());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "ASK { SERVICE <http://invalid.test/> {?s ?p ?o} }",
        "ASK { SERVICE SILENT <http://invalid.test/> {?s ?p ?o} }",
        "SELECT * { SERVICE ?endpoint {?s ?p ?o} }",
        "SELECT * {{SELECT * {SERVICE <http://invalid.test/> {?s ?p ?o}}}}",
        "ASK {FILTER EXISTS {SERVICE <http://invalid.test/> {?s ?p ?o}}}",
        "SELECT (EXISTS {SERVICE <http://invalid.test/> {?s ?p ?o}} AS ?v) {}",
        "SELECT (COUNT(EXISTS {SERVICE <http://invalid.test/> {?s ?p ?o}}) AS ?v) {}",
        "SELECT * FROM <http://invalid.test/data> {?s ?p ?o}",
        "SELECT * FROM NAMED <http://invalid.test/data> {GRAPH ?g {?s ?p ?o}}",
        "ASK FROM <file:///C:/secret.ttl> {?s ?p ?o}",
        "SELECT (<java:java.lang.System.getenv>(\"HOME\") AS ?v) {}",
        "SELECT (<http://jena.apache.org/ARQ/function#load>(\"file:///secret\") AS ?v) {}",
        "SELECT * {BIND(<urn:test:custom>() AS ?v)}",
        "SELECT * {} ORDER BY <urn:test:custom>()",
        "SELECT (SUM(<urn:test:custom>(?x)) AS ?v) {VALUES ?x {1}}",
        "SELECT * {FILTER(false && EXISTS {SERVICE SILENT <http://invalid.test/> {}})}"
    })
    void rejectsProhibitedAlgebraBeforeExecution(String query) {
        var ds = dataset();
        try (var graph = snapshot(ds)) {
            var engine = new SparqlQueryEngine(graph);
            var failure = assertThrows(SparqlQueryException.class, () -> engine.execute(query));
            assertEquals(Reason.PROHIBITED, failure.reason());
            assertFalse(ds.isInTransaction());
            assertTrue(ask(engine, "ASK {t:s t:p t:o}", QueryScope.ontologyUnion()));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "INSERT DATA {<urn:s> <urn:p> <urn:o>}", "DELETE WHERE {?s ?p ?o}",
        "LOAD <file:///secret.ttl>", "CLEAR ALL", "DROP ALL", "CREATE GRAPH <urn:g>",
        "COPY DEFAULT TO GRAPH <urn:g>", "MOVE DEFAULT TO GRAPH <urn:g>", "ADD DEFAULT TO GRAPH <urn:g>"
    })
    void rejectsUpdatesWithOriginalParserCause(String query) {
        try (var graph = snapshot(dataset())) {
            var failure = assertThrows(SparqlQueryException.class, () -> new SparqlQueryEngine(graph).execute(query));
            assertEquals(Reason.UNSUPPORTED, failure.reason());
            assertNotNull(failure.getCause());
        }
    }

    @Test
    void validatesSyntaxOptionsScopesAndInputLength() {
        try (var graph = snapshot(dataset())) {
            var engine = new SparqlQueryEngine(graph);
            for (String invalid : new String[] {null, "", "SELECT where nonsense"}) {
                assertEquals(Reason.SYNTAX, assertThrows(SparqlQueryException.class, () -> engine.execute(invalid)).reason());
            }
            var small = new QueryOptions(Duration.ofSeconds(1), 1, 1, 4);
            assertEquals(Reason.LIMIT, assertThrows(SparqlQueryException.class,
                    () -> engine.execute("ASK {}", QueryScope.ontologyUnion(), small)).reason());
        }
        assertThrows(IllegalArgumentException.class, () -> new QueryOptions(Duration.ZERO, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new QueryOptions(Duration.ofSeconds(1), 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new QueryOptions(Duration.ofSeconds(1), 1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new QueryOptions(Duration.ofSeconds(1), 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> QueryScope.namedGraph("relative"));
        assertThrows(IllegalArgumentException.class, () -> QueryScope.namedGraph("urn:x-arq:UnionGraph"));
        assertThrows(IllegalArgumentException.class, () -> QueryScope.selectedGraphs(List.of()));
        assertThrows(IllegalArgumentException.class, () -> QueryScope.selectedGraphs(List.of(A, A)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SELECT ?s ?p ?o {?s ?p ?o}", "CONSTRUCT {?s ?p ?o} WHERE {?s ?p ?o}", "DESCRIBE <urn:test:s>"})
    void enforcesOutputLimitsAndReleasesReadTransaction(String query) {
        var ds = dataset();
        try (var graph = snapshot(ds)) {
            var engine = new SparqlQueryEngine(graph);
            var small = new QueryOptions(Duration.ofSeconds(5), 1, 1, 65536);
            var failure = assertThrows(SparqlQueryException.class, () -> engine.execute(query, QueryScope.ontologyUnion(), small));
            assertEquals(Reason.LIMIT, failure.reason());
            assertFalse(ds.isInTransaction());
            assertTrue(ask(engine, "ASK {t:s t:p t:o}", QueryScope.ontologyUnion()));
        }
    }

    @Test
    void rdfLimitCountsDistinctTriplesAndSelectLimitPreservesExplicitLimit() {
        try (var graph = snapshot(dataset())) {
            var engine = new SparqlQueryEngine(graph);
            var options = new QueryOptions(Duration.ofSeconds(5), 1, 1, 65536);
            try (var result = (RdfQueryResult) engine.execute(PREFIX + "CONSTRUCT {t:s t:p t:o} WHERE {VALUES ?x {1 1 2}}",
                    QueryScope.ontologyUnion(), options)) {
                assertEquals(1, result.model().size());
            }
            var select = (SelectQueryResult) engine.execute("SELECT * {?s ?p ?o} LIMIT 1", QueryScope.ontologyUnion(), options);
            assertEquals(1, select.rows().size());
        }
    }

    @Test
    void supportsConcurrentReadsAndRejectsClosedOrNestedUse() throws Exception {
        var ds = dataset();
        try (var graph = snapshot(ds); var executor = Executors.newFixedThreadPool(4)) {
            var engine = new SparqlQueryEngine(graph);
            var tasks = java.util.stream.IntStream.range(0, 20).mapToObj(i -> executor.submit(
                    () -> ask(engine, "ASK {t:s t:p/t:q t:end}", QueryScope.ontologyUnion()))).toList();
            for (var task : tasks) { assertTrue(task.get(10, TimeUnit.SECONDS)); }
            assertThrows(IllegalStateException.class, () -> graph.readUnion(v -> engine.execute("ASK {}")));
            assertFalse(ds.isInTransaction());
            graph.close();
            assertThrows(IllegalStateException.class, () -> engine.execute("ASK {}"));
        }
    }

    @Test
    void monotonicDeadlineIsDeterministicAndIncludesMaterialization() {
        var deadline = new SparqlExecution.Deadline(100, 50);
        deadline.check(149);
        assertEquals(Reason.TIMEOUT, assertThrows(SparqlQueryException.class, () -> deadline.check(150)).reason());
        var wraparound = new SparqlExecution.Deadline(Long.MAX_VALUE - 10, 20);
        wraparound.check(Long.MIN_VALUE + 8);
        assertThrows(SparqlQueryException.class, () -> wraparound.check(Long.MIN_VALUE + 9));
    }

    @Test
    void nativeCancellationClosesExecutionAndPreservesCauseWithoutTimingRace() {
        var ds = dataset();
        var captured = new java.util.concurrent.atomic.AtomicReference<org.apache.jena.sparql.exec.QueryExec>();
        ds.begin(ReadWrite.READ);
        try {
            var prepared = SparqlExecution.prepare("SELECT * {?s ?p ?o}", QueryScope.ontologyUnion(), QueryOptions.defaults());
            var failure = assertThrows(SparqlQueryException.class, () -> SparqlExecution.execute(ds, List.of(A, B), prepared, builder -> {
                var execution = builder.build();
                captured.set(execution);
                execution.abort(); // Uses the same native cancellation signal as the ARQ timeout alarm.
                return execution;
            }));
            assertEquals(Reason.TIMEOUT, failure.reason());
            assertInstanceOf(org.apache.jena.query.QueryCancelledException.class, failure.getCause());
            assertTrue(captured.get().isClosed());
        } finally { ds.end(); ds.close(); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"CONSTRUCT {?s ?p ?o} WHERE {?s ?p ?o}", "DESCRIBE <urn:test:s>"})
    void rdfFailureClosesPartialModelAndExecution(String query) {
        var ds = dataset();
        var captured = new java.util.concurrent.atomic.AtomicReference<org.apache.jena.sparql.exec.QueryExec>();
        var output = new java.util.concurrent.atomic.AtomicReference<org.apache.jena.graph.Graph>();
        var cause = new IllegalStateException("Injected RDF execution failure");
        ds.begin(ReadWrite.READ);
        try {
            var prepared = SparqlExecution.prepare(query, QueryScope.ontologyUnion(), QueryOptions.defaults());
            var failure = assertThrows(SparqlQueryException.class, () -> SparqlExecution.execute(ds, List.of(A, B), prepared, builder -> {
                var execution = builder.build();
                captured.set(execution);
                return (org.apache.jena.sparql.exec.QueryExec) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                        new Class<?>[] {org.apache.jena.sparql.exec.QueryExec.class}, (proxy, method, arguments) -> {
                            if (method.getName().equals("construct") || method.getName().equals("describe")) {
                                output.set((org.apache.jena.graph.Graph) arguments[0]);
                                throw cause;
                            }
                            try { return method.invoke(execution, arguments); }
                            catch (java.lang.reflect.InvocationTargetException error) { throw error.getCause(); }
                        });
            }));
            assertEquals(Reason.EXECUTION, failure.reason());
            assertSame(cause, failure.getCause());
            assertTrue(captured.get().isClosed());
            assertTrue(output.get().isClosed());
        } finally { ds.end(); ds.close(); }
    }

    @Test
    void contextDoesNotInvokeGlobalFunctionOrPropertyFunctionOverrides() {
        String cast = "http://www.w3.org/2001/XMLSchema#integer";
        var functions = org.apache.jena.sparql.function.FunctionRegistry.get();
        var original = functions.get(cast);
        var properties = org.apache.jena.sparql.pfunction.PropertyFunctionRegistry.get();
        var originalProperty = properties.get("urn:test:p");
        functions.put(cast, iri -> { throw new AssertionError("Global function override invoked"); });
        properties.put("urn:test:p", iri -> { throw new AssertionError("Property function invoked"); });
        try (var graph = snapshot(dataset())) {
            var engine = new SparqlQueryEngine(graph);
            assertEquals(12, ((Number) select(engine, "SELECT (<" + cast + ">(\"12\") AS ?n) {}").rows().getFirst().get("n").getLiteralValue()).intValue());
            assertTrue(ask(engine, "ASK {t:s t:p t:o}", QueryScope.ontologyUnion()));
        } finally {
            functions.put(cast, original);
            properties.remove("urn:test:p");
            if (originalProperty != null) { properties.put("urn:test:p", originalProperty); }
        }
    }

    @Test
    void refusesCustomDescribeHandlersWithoutChangingTheGlobalRegistry() {
        var registry = org.apache.jena.sparql.core.describe.DescribeHandlerRegistry.get();
        org.apache.jena.sparql.core.describe.DescribeHandlerFactory custom = () -> {
            throw new AssertionError("Custom DESCRIBE handler must not be instantiated");
        };
        registry.add(custom);
        try (var graph = snapshot(dataset())) {
            var engine = new SparqlQueryEngine(graph);
            assertEquals(Reason.PROHIBITED, assertThrows(SparqlQueryException.class,
                    () -> engine.execute("DESCRIBE <urn:test:s>")).reason());
            var handlers = new java.util.ArrayList<org.apache.jena.sparql.core.describe.DescribeHandlerFactory>();
            registry.handlers().forEachRemaining(handlers::add);
            assertTrue(handlers.contains(custom));
        } finally { registry.remove(custom); }
    }

    private static SelectQueryResult select(SparqlQueryEngine engine, String query) {
        return (SelectQueryResult) engine.execute(PREFIX + query);
    }

    private static boolean ask(SparqlQueryEngine engine, String query, QueryScope scope) {
        return ((AskQueryResult) engine.execute(PREFIX + query, scope, QueryOptions.defaults())).answer();
    }

    /** Builds only test-owned data; production snapshots are still created by KnowledgeGraphBuilder. */
    private static Dataset dataset() {
        var dataset = DatasetFactory.createTxnMem();
        dataset.begin(ReadWrite.WRITE);
        try {
            RDFParser.fromString("""
                    @prefix t: <urn:test:> .
                    t:s t:p t:o; t:number "007"^^<http://www.w3.org/2001/XMLSchema#integer>;
                      t:label "ciao"@it; t:plain "plain"; t:blank _:one .
                    _:one t:value "blank" .
                    """, Lang.TURTLE).parse(dataset.getNamedModel(A));
            RDFParser.fromString("@prefix t: <urn:test:> . t:s t:p t:o . t:o t:q t:end .", Lang.TURTLE)
                    .parse(dataset.getNamedModel(B));
            dataset.commit();
        } finally { dataset.end(); }
        return dataset;
    }

    private static KnowledgeGraph snapshot(Dataset dataset) {
        var families = Map.of(A, new KnowledgeGraphStatistics.FamilyStatistics(new GraphDescriptor("a", A, Optional.empty()), 1, 6),
                B, new KnowledgeGraphStatistics.FamilyStatistics(new GraphDescriptor("b", B, Optional.empty()), 1, 2));
        var stats = new KnowledgeGraphStatistics(UUID.randomUUID(), Instant.now(), "urn:test:root", 2,
                families, 8, 7, 0, Duration.ZERO, Duration.ZERO);
        return new KnowledgeGraph(dataset, stats, new OntologyDocumentIndex(List.of()));
    }
}
