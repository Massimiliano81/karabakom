// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.exception.SparqlQueryException;
import org.karabakom.engine.graph.KnowledgeGraphBuilder;
import org.karabakom.engine.graph.OntologySourceClassifier;
import org.karabakom.engine.ontology.OntologyLoader;
import org.karabakom.engine.ontology.OntologyResolver;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/**
 * Runs representative queries over the unchanged complete offline ontology
 * closure. A rejecting proxy detects attempted JDK HTTP access; policy tests also
 * reject local/remote dataset loading before evaluation. Measurements include
 * parsing and detachment, exclude ontology loading and are informal in-process
 * observations, not isolated JVM benchmarks. Global proxy changes are restored.
 */
class SparqlQueryIntegrationTest {
    private static final String PREFIX = """
            PREFIX owl: <http://www.w3.org/2002/07/owl#>
            PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
            PREFIX skos: <http://www.w3.org/2004/02/skos/core#>
            PREFIX people: <https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/>
            PREFIX parties: <https://www.omg.org/spec/Commons/PartiesAndSituations/>
            PREFIX countries: <https://www.omg.org/spec/LCC/Countries/ISO3166-1-CountryCodes/>
            """;

    @Test
    void queriesCompleteOfflineSnapshotAndReportsIndicativeLatency() throws Exception {
        var attempts = new AtomicInteger();
        var previous = ProxySelector.getDefault();
        ProxySelector.setDefault(new ProxySelector() {
            @Override public List<Proxy> select(URI uri) {
                attempts.incrementAndGet();
                throw new AssertionError("Unexpected query network attempt: " + uri);
            }
            @Override public void connectFailed(URI uri, SocketAddress address, IOException error) {
                throw new AssertionError("Unexpected connection failure", error);
            }
        });
        try {
            var resources = getClass().getClassLoader();
            var loader = new OntologyLoader(new OntologyResolver(new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml")),
                    new OntologyResourceLoader(resources));
            OntologySourceClassifier classifier;
            try (var input = resources.getResourceAsStream("catalog/sources.json")) {
                classifier = OntologySourceClassifier.fromSources(input);
            }
            try (var graph = new KnowledgeGraphBuilder(loader, classifier).build("https://karabakom.org/karabakom/ontology/")) {
                var baseline = graph.statistics();
                assertEquals(202, baseline.documentCount());
                assertEquals(16, baseline.namedGraphCount());
                assertEquals(164927, baseline.quadCount());
                assertEquals(155960, baseline.unionTripleCount());
                assertEquals(0, baseline.unresolvedImportCount());
                var engine = new SparqlQueryEngine(graph);
                String fiboGraph = graph.graphs().stream().filter(g -> g.familyId().equals("fibo")).findFirst().orElseThrow().graphIri();

                // First execution of each query is recorded before this test's functional query warm-up.
                measure(engine, "select-classes", "SELECT ?class { ?class a owl:Class } ORDER BY ?class LIMIT 20", QueryScope.ontologyUnion());
                measure(engine, "ask-person", "ASK {people:Person a owl:Class}", QueryScope.ontologyUnion());
                measure(engine, "cross-ontology", "SELECT ?parent ?label {people:Person rdfs:subClassOf ?parent . ?parent rdfs:label ?label FILTER(isIRI(?parent))}", QueryScope.ontologyUnion());
                measure(engine, "union-count", "SELECT (COUNT(*) AS ?count) {?s ?p ?o}", QueryScope.ontologyUnion());
                measure(engine, "named-count", "SELECT (COUNT(*) AS ?count) {?s ?p ?o}", QueryScope.namedGraph(fiboGraph));

                var classes = select(engine, "SELECT ?class {?class a owl:Class} ORDER BY ?class LIMIT 20");
                assertEquals(20, classes.rows().size());
                assertTrue(((AskQueryResult) engine.execute(PREFIX + "ASK {people:Person a owl:Class}")).answer());
                var person = select(engine, "SELECT ?label ?definition {people:Person rdfs:label ?label; skos:definition ?definition}");
                assertEquals("person", person.rows().getFirst().get("label").getLiteralLexicalForm());
                assertEquals("individual human being, with consciousness of self", person.rows().getFirst().get("definition").getLiteralLexicalForm());
                var parent = select(engine, "SELECT ?parent ?label {people:Person rdfs:subClassOf ?parent . ?parent rdfs:label ?label FILTER(isIRI(?parent))}");
                assertTrue(parent.rows().stream().anyMatch(row -> row.get("parent").getURI().equals("https://www.omg.org/spec/Commons/PartiesAndSituations/Party")));
                var children = select(engine, "SELECT ?child {?child rdfs:subClassOf people:Person FILTER(isIRI(?child))} ORDER BY ?child");
                assertFalse(children.rows().isEmpty());
                assertFalse(select(engine, "SELECT ?property {?property a owl:ObjectProperty} LIMIT 10").rows().isEmpty());
                assertTrue(((AskQueryResult) engine.execute(PREFIX + "ASK {people:hasCitizenship a owl:ObjectProperty}")).answer());
                var ontologies = select(engine, "SELECT ?ontology ?version {?ontology a owl:Ontology OPTIONAL {?ontology owl:versionIRI ?version}}");
                assertEquals(202, ontologies.rows().size());
                var imports = select(engine, "SELECT ?ontology ?import {?ontology owl:imports ?import}");
                assertFalse(imports.rows().isEmpty());
                assertEquals(155960, count(engine, QueryScope.ontologyUnion()));
                assertEquals(0, count(engine, QueryScope.dataset()));
                for (var descriptor : graph.graphs()) {
                    assertEquals(baseline.graphs().get(descriptor.graphIri()).tripleCount(), count(engine, QueryScope.namedGraph(descriptor.graphIri())));
                }
                var provenance = select(engine, "SELECT ?graph (COUNT(*) AS ?count) {GRAPH ?graph {?s ?p ?o}} GROUP BY ?graph ORDER BY ?graph");
                assertEquals(13, provenance.rows().size());
                assertEquals(156063, provenance.rows().stream().mapToLong(row -> ((Number) row.get("count").getLiteralValue()).longValue()).sum());
                var italy = select(engine, "SELECT ?label ?definition {countries:Italy rdfs:label ?label; skos:definition ?definition}");
                assertFalse(italy.rows().isEmpty());
                assertEquals("the country of Italy", italy.rows().getFirst().get("definition").getLiteralLexicalForm());
                System.out.printf("SPARQL TERMS person=%s parent=%s children=%s italy=%s%n", person.rows(), parent.rows(), children.rows(), italy.rows());
                try (var described = (RdfQueryResult) engine.execute(PREFIX + "DESCRIBE people:Person");
                        var constructed = (RdfQueryResult) engine.execute(PREFIX + "CONSTRUCT {people:Person rdfs:label ?label} WHERE {people:Person rdfs:label ?label}")) {
                    assertTrue(described.model().size() > 1);
                    assertEquals(1, constructed.model().size());
                    System.out.printf(Locale.ROOT, "SPARQL RESULTS classesPage=%d ontologies=%d imports=%d personChildren=%d describeTriples=%d constructTriples=%d%n",
                            classes.rows().size(), ontologies.rows().size(), imports.rows().size(), children.rows().size(), described.model().size(), constructed.model().size());
                    described.model().removeAll();
                    constructed.model().removeAll();
                }
                for (String prohibited : List.of("ASK {SERVICE <https://example.invalid/> {?s ?p ?o}}",
                        "SELECT * FROM <file:///secret.ttl> {?s ?p ?o}",
                        "SELECT (<http://jena.apache.org/ARQ/function#load>(\"https://example.invalid/\") AS ?x) {}")) {
                    assertThrows(SparqlQueryException.class, () -> engine.execute(prohibited));
                }
                assertEquals(155960, count(engine, QueryScope.ontologyUnion()));
                assertEquals(baseline, graph.statistics());
                assertEquals(0, attempts.get());
                System.out.printf("SPARQL BASELINE documents=%d graphs=%d quads=%d union=%d unresolved=%d networkAttempts=%d%n",
                        baseline.documentCount(), baseline.namedGraphCount(), baseline.quadCount(), baseline.unionTripleCount(), baseline.unresolvedImportCount(), attempts.get());
            }
        } finally { ProxySelector.setDefault(previous); }
    }

    private static SelectQueryResult select(SparqlQueryEngine engine, String query) {
        return (SelectQueryResult) engine.execute(PREFIX + query);
    }

    private static long count(SparqlQueryEngine engine, QueryScope scope) {
        var result = (SelectQueryResult) engine.execute("SELECT (COUNT(*) AS ?count) {?s ?p ?o}", scope, QueryOptions.defaults());
        return ((Number) result.rows().getFirst().get("count").getLiteralValue()).longValue();
    }

    /** Measures first invocation and warmed samples without caching results or forcing GC. */
    private static void measure(SparqlQueryEngine engine, String name, String query, QueryScope scope) {
        var runtime = ManagementFactory.getRuntimeMXBean();
        long heapBefore = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        long first = timed(engine, query, scope);
        for (int i = 0; i < 5; i++) { timed(engine, query, scope); }
        var samples = new ArrayList<Long>();
        for (int i = 0; i < 20; i++) { samples.add(timed(engine, query, scope)); }
        samples.sort(Long::compare);
        long heapAfter = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        System.out.printf(Locale.ROOT, "SPARQL MEASURE name=%s firstMs=%.3f warmMedianMs=%.3f warmMinMs=%.3f warmMaxMs=%.3f heapBefore=%d heapAfter=%d jvm=%s args=%s os=%s arch=%s cpus=%d maxHeap=%d%n",
                name, first / 1e6, samples.get(10) / 1e6, samples.getFirst() / 1e6, samples.getLast() / 1e6,
                heapBefore, heapAfter, runtime.getVmVersion(), runtime.getInputArguments(), System.getProperty("os.name"),
                System.getProperty("os.arch"), Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory());
    }

    private static long timed(SparqlQueryEngine engine, String query, QueryScope scope) {
        long start = System.nanoTime();
        try (var result = engine.execute(PREFIX + query, scope, QueryOptions.defaults())) {
            assertNotNull(result.statistics());
        }
        return System.nanoTime() - start;
    }
}
