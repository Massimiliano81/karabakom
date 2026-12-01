// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import com.sun.net.httpserver.HttpServer;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.vocabulary.OWL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.exception.OntologyLoadException;
import org.karabakom.engine.exception.OntologyResourceException;
import org.karabakom.engine.exception.OntologyResourceNotFoundException;
import org.karabakom.engine.exception.UnknownOntologyIriException;
import org.karabakom.engine.exception.UnsupportedRdfFormatException;

/**
 * Verifies traversal semantics, document identity and ownership using isolated
 * local catalogs. Public services perform ordinary parsing; a package-private
 * ownership seam supplies observable models for failure cleanup and deliberately
 * colliding blank-node labels. Fixtures and models belong to individual tests.
 */
class OntologyLoaderTest {
    private static final String ROOT = "https://example.test/root/";
    private static final String HEADER = "# SPDX-License-Identifier: Apache-2.0\n"
            + "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n";
    @TempDir
    Path directory;
    private final Map<String, String> mappings = new LinkedHashMap<>();

    @Test
    void loadsSingleDocumentAndOwnsMutableAggregate() throws Exception {
        document(ROOT, "root.ttl", "<> a owl:Ontology; owl:versionIRI <urn:test:v1> .");
        try (var resources = resources()) {
            var result = loader(resources).load(ROOT);
            Model model = result.model();
            assertEquals(ROOT, result.rootIri());
            assertEquals(1, result.documentCount());
            assertEquals(2, result.tripleCount());
            var metadata = result.documents().getFirst();
            assertEquals(List.of(ROOT), metadata.ontologyIris());
            assertEquals(List.of("urn:test:v1"), metadata.versionIris());
            assertEquals("catalog.xml", metadata.resource().sourceCatalogPath());
            assertEquals(Lang.TURTLE, metadata.resource().language().orElseThrow());
            assertEquals(ROOT, metadata.resource().baseIri());
            assertEquals(2, metadata.tripleCount());
            assertEquals(List.of(), result.imports().get(ROOT));
            assertFalse(result.duration().isNegative());
            assertThrows(UnsupportedOperationException.class, () -> result.documents().clear());
            assertThrows(UnsupportedOperationException.class, () -> result.imports().clear());
            assertThrows(UnsupportedOperationException.class, () -> metadata.ontologyIris().clear());
            assertThrows(UnsupportedOperationException.class, () -> metadata.directImports().clear());
            model.removeAll();
            assertEquals(2, result.tripleCount(), "Counts are completion snapshots");
            result.close();
            result.close();
            assertTrue(model.isClosed());
            assertThrows(IllegalStateException.class, result::model);
            assertEquals(1, result.documentCount());
        }
    }

    @Test
    void traversesSortedDiamondAndDeduplicatesImportsAndTriples() throws Exception {
        document(ROOT, "root.ttl", "<> owl:imports <urn:test:b>, <urn:test:a>, <urn:test:a> .");
        document("urn:test:a", "a.ttl", "<urn:test:a> owl:imports <urn:test:c> . <urn:test:s> <urn:test:p> <urn:test:o> .");
        document("urn:test:b", "b.ttl", "<urn:test:b> owl:imports <urn:test:c> . <urn:test:s> <urn:test:p> <urn:test:o> .");
        document("urn:test:c", "c.ttl", "<urn:test:s> <urn:test:p> <urn:test:o> .");
        try (var resources = resources()) {
            var reads = new AtomicInteger();
            var counting = new ClassLoader(resources) {
                @Override
                public URL getResource(String name) {
                    if (name.endsWith(".ttl")) { reads.incrementAndGet(); }
                    return super.getResource(name);
                }
            };
            var loader = loader(counting);
            try (var result = loader.load(ROOT); var repeat = loader.load(ROOT)) {
                assertEquals(List.of(ROOT, "urn:test:a", "urn:test:b", "urn:test:c"),
                        result.documents().stream().map(d -> d.resource().requestedIri()).toList());
                assertEquals(result.documents(), repeat.documents());
                assertEquals(8, reads.get(), "Each requested document is parsed once per load");
                assertEquals(List.of("urn:test:a", "urn:test:b"), result.imports().get(ROOT));
                assertEquals(List.of("urn:test:c"), result.imports().get("urn:test:a"));
                assertEquals(List.of("urn:test:c"), result.imports().get("urn:test:b"));
                assertEquals(5, result.tripleCount(), "Identical ground triples merge");
                assertTrue(result.model().isIsomorphicWith(repeat.model()));
            }
        }
    }

    @Test
    void terminatesCyclesAndSelfImports() throws Exception {
        document(ROOT, "root.ttl", "<> owl:imports <" + ROOT + ">, <urn:test:child> .");
        document("urn:test:child", "child.ttl", "<urn:test:child> owl:imports <" + ROOT + "> .");
        try (var resources = resources(); var result = loader(resources).load(ROOT)) {
            assertEquals(2, result.documentCount());
            assertEquals(3, result.tripleCount());
            assertTrue(result.imports().get(ROOT).contains(ROOT));
            assertEquals(List.of(ROOT), result.imports().get("urn:test:child"));
        }
    }

    @Test
    void visitsDeepChainsWithoutRecursiveCalls() throws Exception {
        int depth = 400;
        for (int i = 0; i < depth; i++) {
            document("urn:chain:" + i, i + ".ttl", i + 1 == depth ? "<urn:test:last> a owl:Ontology ."
                    : "<urn:chain:" + i + "> owl:imports <urn:chain:" + (i + 1) + "> .");
        }
        try (var resources = resources(); var result = loader(resources).load("urn:chain:0")) {
            assertEquals(depth, result.documentCount());
            assertEquals(depth, result.tripleCount());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"implicit", "explicit"})
    void aliasesKeepDistinctParsingBases(String mode) throws Exception {
        String alias = "https://example.test/version/";
        document(ROOT, "root.ttl", "<> owl:imports <" + alias + "> .");
        String base = mode.equals("explicit") ? "@base <https://document.test/> . " : "";
        document("https://example.test/stable/", "shared.ttl", base
                + "<> a owl:Ontology; owl:versionIRI <" + alias + "> . <term> <urn:test:p> <value> .");
        mappings.put(alias, "shared.ttl");
        Files.writeString(directory.resolve("root.ttl"), HEADER + "<> owl:imports <" + alias
                + ">, <https://example.test/stable/> .");
        try (var resources = resources(); var result = loader(resources).load(ROOT)) {
            assertEquals(3, result.documentCount());
            assertEquals(2, result.documents().stream().map(d -> d.resource().resourcePath()).distinct().count());
            var model = result.model();
            if (mode.equals("implicit")) {
                assertTrue(model.containsResource(model.createResource("https://example.test/stable/term")));
                assertTrue(model.containsResource(model.createResource(alias + "term")));
                assertEquals(8, result.tripleCount());
            } else {
                assertTrue(model.containsResource(model.createResource("https://document.test/term")));
                assertEquals(5, result.tripleCount());
            }
        }
    }

    @Test
    void resolvesRelativeImportsAgainstDocumentBase() throws Exception {
        document(ROOT, "root.ttl", "@base <https://document.test/> . <> owl:imports <child> .");
        document("https://document.test/child", "child.ttl", "<> a owl:Ontology .");
        try (var resources = resources(); var result = loader(resources).load(ROOT)) {
            assertEquals(List.of("https://document.test/child"), result.imports().get(ROOT));
            assertEquals(ROOT, result.documents().getFirst().resource().baseIri());
            assertEquals(List.of("https://document.test/child"), result.documents().getLast().ontologyIris());
        }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"relative", "https://bad host/"})
    void rejectsInvalidRoots(String iri) throws Exception {
        try (var resources = resources()) {
            assertThrows(IllegalArgumentException.class, () -> loader(resources).load(iri));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"unknown", "missing", "malformed", "literal", "blank", "format"})
    void failsWithOriginalCauseAndImportPath(String failure) throws Exception {
        String child = "urn:test:child";
        document(ROOT, "root.ttl", "<> owl:imports <" + child + "> .");
        switch (failure) {
            case "missing" -> mappings.put(child, "missing.ttl");
            case "malformed" -> document(child, "child.ttl", "not valid turtle [");
            case "literal" -> document(child, "child.ttl", "<urn:test:child> owl:imports \"not an IRI\" .");
            case "blank" -> document(child, "child.ttl", "<urn:test:child> owl:imports [] .");
            case "format" -> document(child, "child.data", "<urn:test:s> <urn:test:p> <urn:test:o> .");
            default -> { }
        }
        try (var resources = resources()) {
            var error = assertThrows(OntologyLoadException.class, () -> loader(resources).load(ROOT));
            assertEquals(List.of(ROOT, child), error.importPath());
            assertEquals(child, error.failedIri());
            Class<? extends Throwable> cause = switch (failure) {
                case "unknown" -> UnknownOntologyIriException.class;
                case "missing" -> OntologyResourceNotFoundException.class;
                case "malformed" -> OntologyResourceException.class;
                case "format" -> UnsupportedRdfFormatException.class;
                default -> IllegalArgumentException.class;
            };
            assertInstanceOf(cause, error.getCause());
            assertTrue(error.getMessage().contains(ROOT + " -> " + child));
        }
    }

    @Test
    void unknownRootRetainsResolutionCause() throws Exception {
        try (var resources = resources()) {
            var error = assertThrows(OntologyLoadException.class, () -> loader(resources).load(ROOT));
            assertEquals(List.of(ROOT), error.importPath());
            assertInstanceOf(UnknownOntologyIriException.class, error.getCause());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"success", "parseFailure", "invalidImport", "limit"})
    void closesTemporaryAndPartialModels(String outcome) throws Exception {
        document(ROOT, "root.ttl", "<> owl:imports <urn:test:child> .");
        document("urn:test:child", "child.ttl", "<urn:test:child> a owl:Ontology .");
        try (var resources = resources()) {
            var aggregate = ModelFactory.createDefaultModel();
            var temporaries = new ArrayList<Model>();
            var original = new IllegalStateException("Simulated parser failure");
            var resourceLoader = new OntologyResourceLoader(resources);
            var loader = new OntologyLoader(resolver(resources), r -> {
                if (!r.requestedIri().equals(ROOT) && outcome.equals("parseFailure")) { throw original; }
                var model = resourceLoader.load(r.resourcePath(), r.language().orElseThrow(), r.baseIri());
                temporaries.add(model);
                if (outcome.equals("invalidImport")) {
                    model.add(model.createResource(ROOT), OWL.imports, "invalid");
                }
                return model;
            }, () -> aggregate, outcome.equals("limit") ? 1 : 10);
            if (outcome.equals("success")) {
                try (var result = loader.load(ROOT)) {
                    assertFalse(aggregate.isClosed());
                    assertEquals(2, result.documentCount());
                    assertTrue(temporaries.stream().allMatch(Model::isClosed));
                }
            } else {
                var error = assertThrows(OntologyLoadException.class, () -> loader.load(ROOT));
                if (outcome.equals("parseFailure")) { assertSame(original, error.getCause()); }
                if (outcome.equals("limit")) { assertEquals(List.of(ROOT, "urn:test:child"), error.importPath()); }
            }
            assertTrue(aggregate.isClosed());
            assertFalse(temporaries.isEmpty());
            assertTrue(temporaries.stream().allMatch(Model::isClosed));
        }
    }

    @Test
    void separatesCollidingBlankNodesButPreservesInternalLinks() throws Exception {
        document(ROOT, "root.ttl", "<> owl:imports <urn:test:child> .");
        document("urn:test:child", "child.ttl", "<urn:test:child> a owl:Ontology .");
        try (var resources = resources()) {
            var loader = new OntologyLoader(resolver(resources), r -> {
                var model = ModelFactory.createDefaultModel();
                var blank = NodeFactory.createBlankNode("same-label");
                var predicate = NodeFactory.createURI("urn:test:link");
                model.getGraph().add(Triple.create(blank, predicate, blank));
                model.getGraph().add(Triple.create(blank, NodeFactory.createURI("urn:test:source"),
                        NodeFactory.createURI(r.requestedIri())));
                if (r.requestedIri().equals(ROOT)) {
                    model.add(model.createResource(ROOT), OWL.imports, model.createResource("urn:test:child"));
                }
                return model;
            }, ModelFactory::createDefaultModel, 10);
            try (var result = loader.load(ROOT)) {
                assertEquals(5, result.tripleCount());
                var links = result.model().listStatements(null, result.model().createProperty("urn:test:link"),
                        (org.apache.jena.rdf.model.RDFNode) null).toList();
                assertEquals(2, links.size());
                assertNotEquals(links.get(0).getSubject(), links.get(1).getSubject());
                links.forEach(link -> assertEquals(link.getSubject(), link.getObject()));
            }
        }
    }

    @Test
    void rejectsInvalidConfiguration() throws Exception {
        try (var resources = resources()) {
            assertThrows(IllegalArgumentException.class,
                    () -> new OntologyLoader(resolver(resources), new OntologyResourceLoader(resources), 0));
            assertThrows(NullPointerException.class, () -> new OntologyLoader(null, new OntologyResourceLoader()));
            assertThrows(NullPointerException.class, () -> new OntologyLoader(resolver(resources), null));
        }
    }

    @Test
    void loadsImportsFromLocalJarAndReleasesHandles() throws Exception {
        document(ROOT, "root.ttl", "<> owl:imports <urn:test:child> .");
        document("urn:test:child", "child.ttl", "<urn:test:child> a owl:Ontology .");
        writeCatalog();
        Path jar = directory.resolve("local.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String file : List.of("catalog.xml", "root.ttl", "child.ttl")) {
                output.putNextEntry(new JarEntry(file));
                output.write(Files.readAllBytes(directory.resolve(file)));
                output.closeEntry();
            }
        }
        try (var resources = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null);
                var result = loader(resources).load(ROOT)) {
            assertEquals(2, result.documentCount());
            assertEquals(2, result.tripleCount());
        }
        Files.delete(jar);
        assertFalse(Files.exists(jar));
    }

    @Test
    void neverDereferencesKnownOrUnknownHttpImports() throws Exception {
        var requests = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            String child = "http://127.0.0.1:" + server.getAddress().getPort() + "/child";
            document(ROOT, "root.ttl", "<> owl:imports <" + child + "> .");
            document(child, "child.ttl", "<> a owl:Ontology .");
            try (var resources = resources(); var result = loader(resources).load(ROOT)) {
                assertEquals(2, result.documentCount());
            }
            mappings.remove(child);
            try (var resources = resources()) {
                assertThrows(OntologyLoadException.class, () -> loader(resources).load(ROOT));
            }
            assertEquals(0, requests.get());
        } finally { server.stop(0); }
    }

    @ParameterizedTest
    @ValueSource(strings = {"success", "callbackFailure", "nullDestination"})
    void progressiveLoadingAvoidsAggregateAndClosesOnlyTemporaryModels(String outcome) throws Exception {
        document(ROOT, "root.ttl", "<> owl:imports <urn:test:child> .");
        document("urn:test:child", "child.ttl", "<urn:test:child> a owl:Ontology .");
        try (var resources = resources()) {
            var temporaryModels = new ArrayList<Model>();
            var resourceLoader = new OntologyResourceLoader(resources);
            var loader = new OntologyLoader(resolver(resources), resource -> {
                var model = resourceLoader.load(resource.resourcePath(), resource.language().orElseThrow(), resource.baseIri());
                temporaryModels.add(model);
                return model;
            }, () -> { throw new AssertionError("Progressive loading must not allocate an aggregate"); }, 10);
            var destination = ModelFactory.createDefaultModel();
            try {
                if (outcome.equals("success")) {
                    var summary = loader.loadInto(ROOT, document -> destination);
                    assertEquals(2, summary.documents().size());
                    assertEquals(ROOT, summary.rootIri());
                    assertEquals(2, destination.size());
                    assertThrows(UnsupportedOperationException.class, () -> summary.documents().clear());
                } else {
                    var failure = new IllegalStateException("Destination failure");
                    var error = assertThrows(OntologyLoadException.class, () -> loader.loadInto(ROOT, document -> {
                        if (outcome.equals("nullDestination")) { return null; }
                        throw failure;
                    }));
                    assertEquals(List.of(ROOT), error.importPath());
                    if (outcome.equals("callbackFailure")) { assertSame(failure, error.getCause()); }
                }
                assertFalse(destination.isClosed(), "Destinations remain caller-owned");
                assertFalse(temporaryModels.isEmpty());
                assertTrue(temporaryModels.stream().allMatch(Model::isClosed));
            } finally { destination.close(); }
        }
    }

    @Test
    void twoDocumentsCannotClaimOneOntologyIdentity() throws Exception {
        document(ROOT, "root.ttl", "<urn:test:shared> a owl:Ontology; owl:imports <urn:test:second> .");
        document("urn:test:second", "second.ttl", "<urn:test:shared> a owl:Ontology .");
        try (var local = resources()) {
            var failure = assertThrows(OntologyLoadException.class, () -> loader(local).load(ROOT));
            assertTrue(failure.getCause().getMessage().contains("Conflicting ontology identity urn:test:shared"));
        }
    }

    @Test
    void catalogCannotBorrowMissingDocumentFromAnotherArtifact() throws Exception {
        mappings.put(ROOT, "root.ttl");
        writeCatalog();
        Path other = Files.createDirectory(directory.resolve("other"));
        Files.writeString(other.resolve("root.ttl"), HEADER + "<> a owl:Ontology .");
        try (var local = new URLClassLoader(new URL[] {other.toUri().toURL(), directory.toUri().toURL()}, null)) {
            var failure = assertThrows(OntologyLoadException.class, () -> loader(local).load(ROOT));
            assertInstanceOf(org.karabakom.engine.exception.OntologyResourceNotFoundException.class, failure.getCause());
        }
    }

    private OntologyResolver resolver(ClassLoader resources) {
        return new OntologyResolver(new OntologyCatalogLoader(resources).load("catalog.xml"));
    }

    private OntologyLoader loader(ClassLoader resources) {
        return new OntologyLoader(resolver(resources), new OntologyResourceLoader(resources));
    }

    private void document(String iri, String file, String rdf) throws Exception {
        mappings.put(iri, file);
        Files.writeString(directory.resolve(file), HEADER + rdf, StandardCharsets.UTF_8);
    }

    private void writeCatalog() throws Exception {
        var xml = new StringBuilder("<!-- SPDX-License-Identifier: Apache-2.0 -->\n"
                + "<catalog xmlns='urn:oasis:names:tc:entity:xmlns:xml:catalog'>");
        mappings.forEach((iri, file) -> xml.append("<uri name='").append(iri).append("' uri='").append(file).append("'/>"));
        Files.writeString(directory.resolve("catalog.xml"), xml.append("</catalog>"));
    }

    private URLClassLoader resources() throws Exception {
        writeCatalog();
        return new URLClassLoader(new URL[] {directory.toUri().toURL()}, null);
    }
}
