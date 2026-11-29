// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.ReadWrite;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import java.util.Set;
import org.karabakom.engine.explorer.ConceptExplorer;
import org.karabakom.engine.explorer.ConceptSearchOptions;
import org.karabakom.engine.explorer.ExplorerOptions;
import org.karabakom.engine.explorer.PageRequest;
import org.karabakom.engine.query.AskQueryResult;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.query.SelectQueryResult;
import org.karabakom.engine.query.SparqlQueryEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.exception.OntologyClassificationException;
import org.karabakom.engine.exception.OntologyLoadException;
import org.karabakom.engine.ontology.LoadedOntology;
import org.karabakom.engine.ontology.OntologyLoader;
import org.karabakom.engine.ontology.OntologyResolver;
import org.karabakom.engine.ontology.OntologyResourceLoader;
import org.karabakom.engine.ontology.ResolvedOntologyResource;

/**
 * Exercises family partitioning, RDF union semantics and the public read boundary.
 * Small directory fixtures contain shared triples, cycles and identical blank-node
 * labels. Tests own their class loaders and graph snapshots. A delegated Dataset
 * proxy observes real transaction rollback without replacing Jena storage.
 */
class KnowledgeGraphTest {
    @TempDir
    Path directory;
    private static final String ROOT = "https://example.test/root/";

    @Test
    void partitionsFamiliesAndMaintainsImmutableDocumentIndex() throws Exception {
        try (var resources = fixture(); var graph = builder(resources).build(ROOT)) {
            var stats = graph.statistics();
            assertEquals(ROOT, stats.rootIri());
            assertEquals(3, stats.documentCount());
            assertEquals(2, stats.namedGraphCount());
            assertEquals(0, stats.unresolvedImportCount());
            assertEquals(List.of("urn:test:graph:a", "urn:test:graph:b"),
                    graph.graphs().stream().map(GraphDescriptor::graphIri).toList());
            assertEquals(2, stats.graphs().get("urn:test:graph:a").documentCount());
            assertEquals(1, stats.graphs().get("urn:test:graph:b").documentCount());
            assertEquals(10, stats.quadCount());
            assertEquals(9, stats.unionTripleCount());
            assertEquals(6, stats.graphs().get("urn:test:graph:a").tripleCount());
            assertEquals(4, stats.graphs().get("urn:test:graph:b").tripleCount());
            assertEquals(9L, graph.readUnion(OntologyGraphView::size));
            assertTrue(stats.datasetBuildDuration().compareTo(stats.loadDuration()) >= 0);
            var entry = graph.documents().find(ROOT).orElseThrow();
            assertEquals("a/root.ttl", entry.document().resource().resourcePath());
            assertEquals("catalog.xml", entry.document().resource().sourceCatalogPath());
            assertEquals(ROOT, entry.document().resource().baseIri());
            assertEquals(Lang.TURTLE, entry.document().resource().language().orElseThrow());
            assertEquals(List.of("urn:test:ontology"), entry.document().ontologyIris());
            assertEquals(List.of("urn:test:version"), entry.document().versionIris());
            assertEquals(List.of("urn:test:b", "urn:test:c"), entry.document().directImports());
            assertEquals("a", entry.graph().familyId());
            assertTrue(entry.sha256().isEmpty());
            assertThrows(UnsupportedOperationException.class, () -> graph.documents().entries().clear());
            assertThrows(UnsupportedOperationException.class, () -> stats.graphs().clear());
            assertThrows(IllegalArgumentException.class, () -> graph.readGraph("urn:test:missing", OntologyGraphView::size));
        }
    }

    @Test
    void unionIsIsomorphicAndBlankNodesRemainDocumentScoped() throws Exception {
        try (var resources = fixture(); var graph = builder(resources).build(ROOT);
                var aggregate = loader(resources).load(ROOT)) {
            var copy = ModelFactory.createDefaultModel();
            try {
                graph.readUnion(view -> { view.forEach(Node.ANY, Node.ANY, Node.ANY, copy.getGraph()::add); return null; });
                assertTrue(copy.isIsomorphicWith(aggregate.model()));
                var subjects = copy.listSubjectsWithProperty(copy.createProperty("urn:test:blank")).toList();
                assertEquals(2, subjects.size());
                assertNotEquals(subjects.get(0), subjects.get(1));
                subjects.forEach(subject -> assertTrue(copy.contains(subject, copy.createProperty("urn:test:blank"), subject)));
                copy.removeAll();
                assertEquals(9L, graph.readUnion(OntologyGraphView::size), "Detached copies cannot mutate the snapshot");
            } finally { copy.close(); }
        }
    }

    @Test
    void refusesEscapedViewsAndClosesTransactionsAfterCallbackErrors() throws Exception {
        try (var resources = fixture(); var graph = builder(resources).build(ROOT)) {
            var escaped = graph.readUnion(view -> view);
            assertThrows(IllegalStateException.class, escaped::size);
            var failure = new IllegalArgumentException("read failure");
            assertSame(failure, assertThrows(IllegalArgumentException.class, () -> graph.readUnion(view -> {
                view.forEach(Node.ANY, Node.ANY, Node.ANY, triple -> { throw failure; });
                return null;
            })));
            assertEquals(9L, graph.readUnion(OntologyGraphView::size));
            graph.readUnion(view -> {
                assertThrows(IllegalStateException.class, graph::close);
                assertThrows(IllegalStateException.class, () -> graph.readUnion(OntologyGraphView::size));
                return null;
            });
            for (var method : OntologyGraphView.class.getMethods()) {
                assertFalse(Model.class.isAssignableFrom(method.getReturnType()));
                assertFalse(org.apache.jena.graph.Graph.class.isAssignableFrom(method.getReturnType()));
                assertFalse(Dataset.class.isAssignableFrom(method.getReturnType()));
                assertFalse(java.util.Iterator.class.isAssignableFrom(method.getReturnType()));
            }
        }
    }

    @Test
    void supportsConcurrentReadersButRejectsCrossThreadViews() throws Exception {
        try (var resources = fixture(); var graph = builder(resources).build(ROOT);
                var pool = Executors.newFixedThreadPool(4)) {
            var futures = new ArrayList<java.util.concurrent.Future<Long>>();
            for (int i = 0; i < 20; i++) { futures.add(pool.submit(() -> graph.readUnion(OntologyGraphView::size))); }
            for (var result : futures) { assertEquals(9L, result.get(10, TimeUnit.SECONDS)); }
            graph.readUnion(view -> {
                try {
                    pool.submit(() -> assertThrows(IllegalStateException.class, view::size)).get(10, TimeUnit.SECONDS);
                } catch (Exception e) { throw new AssertionError(e); }
                return null;
            });
        }
    }

    @Test
    void closeWaitsForReadersAndInstancesRemainIsolated() throws Exception {
        try (var resources = fixture(); var first = builder(resources).build(ROOT);
                var second = builder(resources).build(ROOT); var pool = Executors.newFixedThreadPool(2)) {
            assertNotEquals(first.statistics().snapshotId(), second.statistics().snapshotId());
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var closing = new CountDownLatch(1);
            var read = pool.submit(() -> first.readUnion(view -> {
                entered.countDown();
                try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return view.size();
            }));
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            var close = pool.submit(() -> { closing.countDown(); first.close(); });
            try {
                assertTrue(closing.await(10, TimeUnit.SECONDS));
                assertFalse(close.isDone());
            } finally { release.countDown(); }
            assertEquals(9L, read.get(10, TimeUnit.SECONDS));
            close.get(10, TimeUnit.SECONDS);
            assertThrows(IllegalStateException.class, () -> first.readUnion(OntologyGraphView::size));
            assertEquals(3, first.documents().entries().size());
            assertEquals(9L, second.readUnion(OntologyGraphView::size));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"classification", "unknownImport", "invalidRdf", "missingSupplement", "malformedSupplement", "unknownSyntax"})
    void abortsAndClosesDatasetOnFailure(String mode) throws Exception {
        try (var resources = fixture()) {
            if (mode.equals("unknownImport")) {
                Files.writeString(directory.resolve("b/b.ttl"), "<urn:test:b> <http://www.w3.org/2002/07/owl#imports> <urn:test:missing> .");
            } else if (mode.equals("invalidRdf")) { Files.writeString(directory.resolve("b/b.ttl"), "invalid turtle ["); }
            Dataset actual = DatasetFactory.createTxnMem();
            var events = new ArrayList<String>();
            Dataset observed = (Dataset) Proxy.newProxyInstance(Dataset.class.getClassLoader(), new Class<?>[] {Dataset.class},
                    (proxy, method, args) -> {
                        if (List.of("abort", "end", "close").contains(method.getName())) { events.add(method.getName()); }
                        if (method.getName().equals("close")) {
                            actual.begin(ReadWrite.READ);
                            try { assertTrue(actual.asDatasetGraph().isEmpty(), "Aborted triples must not survive"); }
                            finally { actual.end(); }
                        }
                        try { return method.invoke(actual, args); }
                        catch (InvocationTargetException e) { throw e.getCause(); }
                    });
            var classifier = mode.equals("classification") ? new OntologySourceClassifier(List.of(rule("a", "a/"))) : classifier();
            boolean supplement = mode.endsWith("Supplement") || mode.equals("unknownSyntax");
            if (supplement) {
                String path = mode.equals("unknownSyntax") ? "extra.unknown" : "extra.ttl";
                if (!mode.equals("missingSupplement")) { Files.writeString(directory.resolve(path), "[ invalid"); }
                classifier = supplementary("urn:test:extra", "DIAGNOSTICS", path);
            }
            var builder = new KnowledgeGraphBuilder(loader(resources), classifier, () -> observed);
            if (supplement) {
                assertThrows(RuntimeException.class, () -> builder.build(ROOT));
            } else {
                var error = assertThrows(OntologyLoadException.class, () -> builder.build(ROOT));
                assertEquals("urn:test:b", error.importPath().get(1));
                if (mode.equals("classification")) { assertInstanceOf(OntologyClassificationException.class, error.getCause()); }
            }
            assertEquals(List.of("abort", "end", "close"), events);
        }
    }

    @Test
    void rejectsUnknownAmbiguousAndConflictingClassification() {
        var metadata = metadata("a/root.ttl", "catalog.xml");
        assertThrows(OntologyClassificationException.class, () -> new OntologySourceClassifier(List.of()).classify(metadata));
        var overlapping = new OntologySourceClassifier(List.of(rule("a", "a/"), rule("other", "a/root.ttl")));
        assertThrows(OntologyClassificationException.class, () -> overlapping.classify(metadata));
        assertThrows(OntologyClassificationException.class,
                () -> new OntologySourceClassifier(List.of(rule("a", "a/"), rule("a", "b/"))));
        var reusedGraph = new OntologySourceClassifier.Rule(new GraphDescriptor("different", "urn:test:graph:a", Optional.empty()),
                "b/", "catalog.xml", Map.of());
        assertThrows(OntologyClassificationException.class, () -> new OntologySourceClassifier(List.of(rule("a", "a/"), reusedGraph)));
        assertThrows(OntologyClassificationException.class, () -> classifier().classify(metadata("a/root.ttl", "other.xml")));
        assertThrows(OntologyClassificationException.class, () -> classifier().classify(metadata("ab/root.ttl", "catalog.xml")));
        assertEquals("b", classifier().classify(metadata("b/b.ttl", "catalog.xml")).graph().familyId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"../escape/", "http://remote/", "/absolute/", "a//b/", "a/./b/"})
    void rejectsInvalidRulePaths(String path) {
        assertThrows(IllegalArgumentException.class, () -> rule("a", path));
    }

    @Test
    void parsesDeclarativeSourcesAndRecordsChecksums() {
        String hash = "a".repeat(64);
        String json = """
                {"sources":[{"id":"a","location":"a/","catalogPath":"catalog.xml",
                 "graphIri":"urn:test:graph:a","version":"1","artifacts":[
                 {"location":"a/root.ttl","sha256":"%s"}]}, {"enabled":false}]}
                """.formatted(hash);
        var classifier = OntologySourceClassifier.fromSources(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        var rule = classifier.classify(metadata("a/root.ttl", "catalog.xml"));
        assertEquals(hash, rule.checksums().get("a/root.ttl"));
        assertEquals(Optional.of("1"), rule.graph().version());
        assertThrows(UnsupportedOperationException.class, () -> rule.checksums().clear());
        assertThrows(IllegalArgumentException.class, () -> new GraphDescriptor("a", "relative", Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new GraphDescriptor("a", "urn:x-arq:UnionGraph", Optional.empty()));
    }

    @Test
    void requiresExplicitGraphConfigurationAndAllowsUnknownVersion() {
        String json = """
                {"sources":[{"id":"a","location":"a/","catalog":"catalog.xml","graphIri":"urn:test:graph:a"}]}
                """;
        var configured = OntologySourceClassifier.fromSources(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        assertTrue(configured.classify(metadata("a/root.ttl", "a/catalog.xml")).graph().version().isEmpty());
        String missingGraph = json.replace(",\"graphIri\":\"urn:test:graph:a\"", "");
        assertThrows(OntologyClassificationException.class, () -> OntologySourceClassifier.fromSources(
                new ByteArrayInputStream(missingGraph.getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void representsAnEmptyLoadedFamilyWithoutInventingTriples() throws Exception {
        try (var resources = fixture()) {
            Files.writeString(directory.resolve("a/root.ttl"), "# SPDX-License-Identifier: Apache-2.0\n");
            try (var graph = builder(resources).build(ROOT)) {
                assertEquals(1, graph.statistics().namedGraphCount());
                assertEquals(1, graph.statistics().documentCount());
                assertEquals(0L, graph.readGraph("urn:test:graph:a", OntologyGraphView::size));
                assertEquals(0L, graph.readUnion(OntologyGraphView::size));
            }
        }
    }

    @Test
    void keepsAliasBasesDistinctAndDefaultGraphEmpty() throws Exception {
        try (var resources = fixture()) {
            String stable = "https://example.test/stable/";
            String version = "https://example.test/version/";
            Path catalog = directory.resolve("catalog.xml");
            Files.writeString(catalog, Files.readString(catalog).replace("</catalog>",
                    "<uri name='" + stable + "' uri='a/shared.ttl'/><uri name='" + version
                            + "' uri='a/shared.ttl'/></catalog>"));
            Files.writeString(directory.resolve("a/root.ttl"), "# SPDX-License-Identifier: Apache-2.0\n"
                    + "<> <http://www.w3.org/2002/07/owl#imports> <" + stable + ">, <" + version + "> .");
            Files.writeString(directory.resolve("a/shared.ttl"), "# SPDX-License-Identifier: Apache-2.0\n"
                    + "<subject> <urn:test:p> <object> .");
            var dataset = DatasetFactory.createTxnMem();
            try (var graph = new KnowledgeGraphBuilder(loader(resources), classifier(), () -> dataset).build(ROOT)) {
                assertEquals(3, graph.statistics().documentCount());
                assertEquals(1, graph.statistics().namedGraphCount());
                assertEquals(4, graph.statistics().unionTripleCount());
                for (String base : List.of(stable, version)) {
                    boolean present = graph.readUnion(view -> view.contains(NodeFactory.createURI(base + "subject"),
                            NodeFactory.createURI("urn:test:p"), NodeFactory.createURI(base + "object")));
                    assertTrue(present);
                }
                dataset.begin(ReadWrite.READ);
                try { assertTrue(dataset.getDefaultModel().isEmpty()); }
                finally { dataset.end(); }
            }
        }
    }

    private static LoadedOntology metadata(String path, String catalog) {
        return new LoadedOntology(new ResolvedOntologyResource(ROOT, path, Optional.of(Lang.TURTLE), ROOT, catalog),
                List.of(), List.of(), List.of(), 0);
    }

    private static OntologySourceClassifier.Rule rule(String family, String path) {
        return new OntologySourceClassifier.Rule(new GraphDescriptor(family, "urn:test:graph:" + family, Optional.of("1")),
                path, "catalog.xml", Map.of());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ASSERTIONS", "EVIDENCE", "DIAGNOSTICS", "none"})
    void semanticScopeUsesConfiguredRolesAndDeduplicatesSharedTriples(String role) throws Exception {
        try (var resources = fixture()) {
            Files.writeString(directory.resolve("extra.ttl"),
                    "<urn:test:s> <urn:test:p> <urn:test:o>, <urn:test:new> .");
            boolean extraVisible = role.equals("ASSERTIONS");
            var config = role.equals("none") ? classifier() : supplementary("urn:test:extra", role, "extra.ttl");
            try (var graph = new KnowledgeGraphBuilder(loader(resources), config).build(ROOT)) {
                var engine = new SparqlQueryEngine(graph);
                var scope = QueryScope.semanticUnion();
                var explorer = new ConceptExplorer(engine);
                var options = ExplorerOptions.defaults().withScope(scope);
                var search = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.IRI), Set.of(), true, new PageRequest(1, 0));
                var matches = explorer.search("urn:test:s", search, options);
                assertEquals(1, matches.items().size());
                assertFalse(matches.hasMore());
                assertEquals(extraVisible ? 3 : 2, matches.items().getFirst().graphIris().size());
                try (var triples = (SelectQueryResult) engine.execute("SELECT * { ?s ?p ?o }", scope, QueryOptions.defaults());
                        var names = (SelectQueryResult) engine.execute("SELECT ?g { { SELECT DISTINCT ?g { GRAPH ?g { ?s ?p ?o } } } }",
                                scope, QueryOptions.defaults());
                        var explicit = (AskQueryResult) engine.execute("ASK { GRAPH <urn:test:extra> { ?s ?p ?o } }",
                                scope, QueryOptions.defaults())) {
                    assertEquals(extraVisible ? 10 : 9, triples.rows().size());
                    assertEquals(extraVisible ? 3 : 2, names.rows().size());
                    assertEquals(extraVisible, explicit.answer());
                }
            }
        }
    }

    private static OntologySourceClassifier supplementary(String iri, String role, String path) {
        String json = """
                {"sources":[{"id":"a","graphIri":"urn:test:a","location":"a/","catalogPath":"catalog.xml",
                "additionalGraphs":[{"graphIri":"%s","role":"%s","resourcePath":"%s"}]},
                {"id":"b","graphIri":"urn:test:b","location":"b/","catalogPath":"catalog.xml"}]}
                """.formatted(iri, role, path);
        return OntologySourceClassifier.fromSources(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void supplementaryImportsRemainOrdinaryTriples() throws Exception {
        try (var resources = fixture()) {
            Files.writeString(directory.resolve("other.ttl"),
                    "<urn:test:extra> <http://www.w3.org/2002/07/owl#imports> <urn:test:missing> .");
            var classifier = supplementary("urn:test:extra", "ASSERTIONS", "other.ttl");
            try (var graph = new KnowledgeGraphBuilder(loader(resources), classifier).build(ROOT)) {
                assertEquals(3, graph.documents().entries().size());
                var counts = graph.statistics().graphs().get("urn:test:extra");
                assertEquals(1, counts.tripleCount());
                assertEquals(0, counts.documentCount());
                assertEquals(GraphRole.ASSERTIONS, counts.descriptor().role());
            }
        }
    }

    @Test
    void rejectsRepeatedAdditionalGraphIdentity() {
        String json = """
                {"sources":[{"id":"a","graphIri":"urn:test:a","location":"a/","catalogPath":"catalog.xml",
                "additionalGraphs":[{"graphIri":"urn:test:e","role":"EVIDENCE","resourcePath":"e.ttl"},
                {"graphIri":"urn:test:e","role":"ASSERTIONS","resourcePath":"a.ttl"}]}]}
                """;
        assertThrows(OntologyClassificationException.class, () -> OntologySourceClassifier.fromSources(
                new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    void rejectsInvalidSupplementaryDeclarations() {
        assertThrows(OntologyClassificationException.class, () -> supplementary("urn:test:b", "EVIDENCE", "e.ttl"));
        assertThrows(IllegalArgumentException.class, () -> supplementary("relative", "ASSERTIONS", "a.ttl"));
        assertThrows(IllegalArgumentException.class, () -> supplementary("urn:test:e", "UNKNOWN", "e.ttl"));
        assertThrows(IllegalArgumentException.class, () -> supplementary("urn:test:e", "ASSERTIONS", "../e.ttl"));
        assertThrows(IllegalArgumentException.class, () -> supplementary("urn:test:e", "ONTOLOGY", "e.ttl"));
    }

    private static OntologySourceClassifier classifier() {
        return new OntologySourceClassifier(List.of(rule("a", "a/"), rule("b", "b/")));
    }

    private OntologyLoader loader(ClassLoader resources) {
        return new OntologyLoader(new OntologyResolver(new OntologyCatalogLoader(resources).load("catalog.xml")),
                new OntologyResourceLoader(resources));
    }

    private KnowledgeGraphBuilder builder(ClassLoader resources) { return new KnowledgeGraphBuilder(loader(resources), classifier()); }

    /** Creates a cycle with two family-A documents and one family-B document. */
    private URLClassLoader fixture() throws Exception {
        Files.createDirectories(directory.resolve("a"));
        Files.createDirectories(directory.resolve("b"));
        Files.writeString(directory.resolve("catalog.xml"), """
                <!-- SPDX-License-Identifier: Apache-2.0 -->
                <catalog xmlns="urn:oasis:names:tc:entity:xmlns:xml:catalog">
                <uri name="https://example.test/root/" uri="a/root.ttl"/>
                <uri name="urn:test:b" uri="b/b.ttl"/><uri name="urn:test:c" uri="a/c.ttl"/>
                </catalog>
                """);
        String header = "# SPDX-License-Identifier: Apache-2.0\n@prefix owl: <http://www.w3.org/2002/07/owl#> .\n";
        Files.writeString(directory.resolve("a/root.ttl"), header + """
                <urn:test:ontology> a owl:Ontology; owl:versionIRI <urn:test:version> .
                <> owl:imports <urn:test:c>, <urn:test:b> .
                <urn:test:s> <urn:test:p> <urn:test:o> .
                """);
        Files.writeString(directory.resolve("a/c.ttl"), header + """
                <urn:test:s> <urn:test:p> <urn:test:o> .
                _:same <urn:test:blank> _:same .
                """);
        Files.writeString(directory.resolve("b/b.ttl"), header + """
                <urn:test:s> <urn:test:p> <urn:test:o> .
                _:same <urn:test:blank> _:same .
                <urn:test:b> owl:imports <urn:test:c>, <https://example.test/root/> .
                """);
        return new URLClassLoader(new URL[] {directory.toUri().toURL()}, null);
    }
}
