// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.catalog;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import com.sun.net.httpserver.HttpServer;
import org.apache.jena.riot.Lang;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.exception.OntologyCatalogException;
import org.karabakom.engine.exception.OntologyCatalogNotFoundException;

/**
 * Tests exact catalog semantics, immutable snapshots and the local resource boundary.
 * Temporary directory and JAR classpaths isolate traversal tests. Loopback traps
 * detect accidental network requests without depending on internet availability.
 */
class OntologyCatalogTest {
    private static final String IRI = "https://example.test/ontology";
    private static final String NS = "urn:oasis:names:tc:entity:xmlns:xml:catalog";
    @TempDir
    Path directory;

    @Test
    void loadsClasspathMappingsWithProvenance() {
        var catalog = new OntologyCatalogLoader().load("/catalog/simple.xml");
        var entry = catalog.find(IRI).orElseThrow();
        assertEquals(IRI, entry.iri());
        assertEquals("rdf/valid.ttl", entry.resourcePath());
        assertEquals("catalog/simple.xml", entry.sourceCatalogPath());
        assertEquals(Lang.TURTLE, entry.language().orElseThrow());
        assertEquals(2, catalog.entries().size());
        assertTrue(catalog.contains("https://example.test/version/1"));
        assertFalse(catalog.contains("https://example.test/unknown"));
        assertTrue(catalog.find("https://example.test/unknown").isEmpty());
        assertEquals(List.of("catalog/simple.xml"), catalog.sourceCatalogs());
    }

    @Test
    void exposesOnlyImmutableCollections() {
        var catalog = new OntologyCatalogLoader().load("catalog/simple.xml");
        assertThrows(UnsupportedOperationException.class, () -> catalog.entries().clear());
        assertThrows(UnsupportedOperationException.class, () -> catalog.declarations().clear());
        assertThrows(UnsupportedOperationException.class, () -> catalog.sourceCatalogs().clear());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "../catalog.xml", "a/../b.xml", "//a.xml", "a//b.xml",
            "http://example.test/catalog.xml", "a.xml#fragment", "a.xml?q", "a%20b.xml", "a\\b.xml"})
    void rejectsInvalidInputPaths(String path) {
        assertThrows(IllegalArgumentException.class, () -> new OntologyCatalogLoader().load(path));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "relative", "https://bad host/"})
    void rejectsInvalidLookupIdentifiers(String iri) {
        var catalog = new OntologyCatalogLoader().load("catalog/simple.xml");
        assertThrows(IllegalArgumentException.class, () -> catalog.find(iri));
        assertThrows(IllegalArgumentException.class, () -> catalog.contains(iri));
    }

    @Test
    void rejectsNullClassLoader() {
        assertThrows(IllegalArgumentException.class, () -> new OntologyCatalogLoader(null));
    }

    @Test
    void reportsMissingRootAndAlternativeCatalogs() throws Exception {
        assertThrows(OntologyCatalogNotFoundException.class,
                () -> new OntologyCatalogLoader().load("missing.xml"));
        write("root.xml", wrap("<nextCatalog catalog='missing.xml'/>"));
        try (var resources = resources()) {
            var error = assertThrows(OntologyCatalogNotFoundException.class,
                    () -> new OntologyCatalogLoader(resources).load("root.xml"));
            assertTrue(error.getMessage().contains("missing.xml"));
        }
    }

    @Test
    void rejectsConflictingDeclarationsAcrossCatalogs() throws Exception {
        write("root.xml", wrap("""
                <nextCatalog catalog="sub/first.xml"/>
                <uri name="%s" uri="winner.ttl"/>
                <uri name="%s" uri="winner.ttl"/>
                <uri name="%s" uri="shadowed.ttl"/>
                <nextCatalog catalog="second.xml"/>
                """.formatted(IRI, IRI, IRI)));
        write("sub/first.xml", wrap("""
                <uri name="%s" uri="loser.ttl"/>
                <uri name="https://example.test/alternative" uri="../first.ttl"/>
                <nextCatalog catalog="../shared.xml"/>
                """.formatted(IRI)));
        write("second.xml", wrap("""
                <uri name="https://example.test/alternative" uri="second.ttl"/>
                <nextCatalog catalog="shared.xml"/>
                """));
        write("shared.xml", wrap("<uri name='https://example.test/shared' uri='shared.nt'/>"));
        try (var resources = resources()) {
            assertThrows(OntologyCatalogException.class, () -> new OntologyCatalogLoader(resources).load("root.xml"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"self", "indirect", "encoded"})
    void rejectsCyclesButNotSharedDescendants(String kind) throws Exception {
        write("root.xml", wrap("<nextCatalog catalog='" + (kind.equals("self") ? "./root.xml" : "sub/other.xml") + "'/>"));
        write("sub/other.xml", wrap("<nextCatalog catalog='" +
                (kind.equals("encoded") ? "%2e%2e/root.xml" : "../root.xml") + "'/>"));
        try (var resources = resources()) {
            var error = assertThrows(OntologyCatalogException.class,
                    () -> new OntologyCatalogLoader(resources).load("root.xml"));
            assertTrue(error.getMessage().contains("Cyclic"));
            assertTrue(error.getMessage().contains("root.xml"));
        }
    }

    @Test
    void resolvesXmlBaseAndEncodedSpaces() throws Exception {
        write("catalog/root.xml", """
                <catalog xmlns="%s" xml:base="../assets/">
                  <uri xml:base="rdf/" name="%s" uri="with%%20space.ttl"/>
                  <nextCatalog xml:base="../catalog/" catalog="child.xml"/>
                </catalog>
                """.formatted(NS, IRI));
        write("catalog/child.xml", wrap("<uri name='https://example.test/child' uri='../assets/child.rdf'/>"));
        try (var resources = resources()) {
            var catalog = new OntologyCatalogLoader(resources).load("catalog/root.xml");
            assertEquals("assets/rdf/with space.ttl", catalog.find(IRI).orElseThrow().resourcePath());
            assertEquals("assets/child.rdf", catalog.find("https://example.test/child").orElseThrow().resourcePath());
            assertEquals(Lang.RDFXML, catalog.find("https://example.test/child").orElseThrow().language().orElseThrow());
        }
    }

    @Test
    void emptyXmlBasePreservesInheritedDocumentLocation() throws Exception {
        write("catalog/root.xml", """
                <catalog xmlns="%s" xml:base="../assets/document.xml">
                  <uri xml:base="" name="%s" uri="model.ttl"/>
                </catalog>
                """.formatted(NS, IRI));
        try (var resources = resources()) {
            var entry = new OntologyCatalogLoader(resources).load("catalog/root.xml").find(IRI).orElseThrow();
            assertEquals("assets/model.ttl", entry.resourcePath());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rdf", "owl", "xml", "nt", "ttl", "TTL", "data"})
    void infersOnlyKnownFormatsWithoutOpeningTargets(String extension) throws Exception {
        write("root.xml", wrap("<uri name='" + IRI + "' uri='missing." + extension + "'/>"));
        try (var resources = resources()) {
            var entry = new OntologyCatalogLoader(resources).load("root.xml").find(IRI).orElseThrow();
            var expected = switch (extension) {
                case "rdf", "owl", "xml" -> java.util.Optional.of(Lang.RDFXML);
                case "nt" -> java.util.Optional.of(Lang.NTRIPLES);
                case "ttl", "TTL" -> java.util.Optional.of(Lang.TURTLE);
                default -> java.util.Optional.empty();
            };
            assertEquals(expected, entry.language());
            assertFalse(Files.exists(directory.resolve(entry.resourcePath())));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<uri uri='x.ttl'/>",
            "<uri name='relative' uri='x.ttl'/>",
            "<uri name='https://example.test/x'/>",
            "<nextCatalog/>",
            "<rewriteURI uriStartString='https://example.test/' rewritePrefix='rdf/'/>",
            "<delegateURI uriStartString='https://example.test/' catalog='other.xml'/>",
            "<group/>",
            "<uri xmlns='urn:wrong' name='https://example.test/x' uri='x.ttl'/>",
            "<uri name='https://example.test/x' uri='x.ttl' typo='true'/>",
            "<uri name='https://example.test/x' uri='x.ttl'><nextCatalog catalog='x'/></uri>",
            "unexpected text",
            "<?unsupported instruction?>"
    })
    void rejectsInvalidOrUnsupportedContent(String content) throws Exception {
        write("root.xml", wrap(content));
        try (var resources = resources()) {
            assertThrows(OntologyCatalogException.class, () -> new OntologyCatalogLoader(resources).load("root.xml"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"<catalog", "<catalog/>", "<wrong xmlns='urn:oasis:names:tc:entity:xmlns:xml:catalog'/>",
            "<catalog xmlns='urn:oasis:names:tc:entity:xmlns:xml:catalog' prefer='invalid'/>",
            "{\"sources\":[]}"})
    void rejectsMalformedOrNonCatalogDocuments(String content) throws Exception {
        write("root.xml", content);
        try (var resources = resources()) {
            assertThrows(OntologyCatalogException.class, () -> new OntologyCatalogLoader(resources).load("root.xml"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"../outside.xml", "%2e%2e/outside.xml", "/absolute.xml", "//server/share.xml",
            "file:/outside.xml", "https://example.test/x.xml", "jar:file:/outside.jar!/x.xml",
            "x.xml?q", "x.xml#fragment", "%5c%5cserver/share.xml", "%252e%252e/x.xml"})
    void rejectsUnsafeReferences(String reference) throws Exception {
        write("root.xml", wrap("<nextCatalog catalog='" + reference + "'/>"));
        try (var resources = resources()) {
            assertThrows(OntologyCatalogException.class, () -> new OntologyCatalogLoader(resources).load("root.xml"));
        }
    }

    @Test
    void loadsCatalogClosureFromJarAndReleasesHandles() throws Exception {
        Path jar = directory.resolve("catalogs.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            jarEntry(output, "catalog/root.xml", wrap("<nextCatalog catalog='../vendor/child.xml'/>"));
            jarEntry(output, "vendor/child.xml", wrap("<uri name='" + IRI + "' uri='../rdf/model.ttl'/>"));
        }
        try (var resources = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            assertEquals("jar", resources.getResource("catalog/root.xml").getProtocol());
            var entry = new OntologyCatalogLoader(resources).load("catalog/root.xml").find(IRI).orElseThrow();
            assertEquals("rdf/model.ttl", entry.resourcePath());
            assertEquals("vendor/child.xml", entry.sourceCatalogPath());
        }
        Files.delete(jar);
        assertFalse(Files.exists(jar));
    }

    @Test
    void releasesJarOnMalformedCatalog() throws Exception {
        Path jar = directory.resolve("broken.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            jarEntry(output, "root.xml", "<catalog");
        }
        try (var resources = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            assertThrows(OntologyCatalogException.class, () -> new OntologyCatalogLoader(resources).load("root.xml"));
        }
        Files.delete(jar);
        assertFalse(Files.exists(jar));
    }

    @ParameterizedTest
    @ValueSource(strings = {"dtd", "entity", "parameter", "nextCatalog", "target", "base", "schema", "xinclude"})
    void blocksExternalResourcesWithoutNetworkRequests(String kind) throws Exception {
        AtomicInteger requests = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/external";
            String xml = switch (kind) {
                case "dtd" -> "<!DOCTYPE catalog SYSTEM '" + url + "'>" + wrap("");
                case "entity" -> "<!DOCTYPE catalog [<!ENTITY x SYSTEM '" + url + "'>]>" + wrap("&x;");
                case "parameter" -> "<!DOCTYPE catalog [<!ENTITY % x SYSTEM '" + url + "'>%x;]>" + wrap("");
                case "nextCatalog" -> wrap("<nextCatalog catalog='" + url + "'/>");
                case "target" -> wrap("<uri name='" + IRI + "' uri='" + url + "'/>");
                case "base" -> "<catalog xmlns='" + NS + "' xml:base='" + url + "'/>";
                case "schema" -> "<catalog xmlns='" + NS + "' xmlns:xsi='http://www.w3.org/2001/XMLSchema-instance' xsi:schemaLocation='" + NS + " " + url + "'/>";
                default -> wrap("<xi:include xmlns:xi='http://www.w3.org/2001/XInclude' href='" + url + "'/>");
            };
            write("root.xml", xml);
            try (var resources = resources()) {
                assertThrows(OntologyCatalogException.class, () -> new OntologyCatalogLoader(resources).load("root.xml"));
            }
            assertEquals(0, requests.get(), "Catalog loading must not access external resources");
        } finally {
            server.stop(0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://127.0.0.1:1/catalog.xml", "jar:http://127.0.0.1:1/catalog.jar!/catalog.xml",
            "file://server/share/catalog.xml"})
    void rejectsRemoteClasspathLocationsBeforeOpening(String location) throws Exception {
        URL url = URI.create(location).toURL();
        var loader = new OntologyCatalogLoader(new ClassLoader(null) {
            @Override
            public URL getResource(String name) {
                return url;
            }
        });
        var error = assertThrows(OntologyCatalogException.class, () -> loader.load("root.xml"));
        assertTrue(error.getMessage().contains("local"));
        assertNull(error.getCause(), "Rejection must precede connection attempts");
    }

    private static String wrap(String content) {
        return "<catalog xmlns='" + NS + "'>" + content + "</catalog>";
    }

    private void write(String path, String content) throws Exception {
        Path file = directory.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    void independentArtifactsRejectAmbiguousLocationsAndConflictsInEitherOrder() throws Exception {
        for (String artifact : List.of("one", "two")) {
            write(artifact + "/" + artifact + ".xml", wrap("<uri name='" + IRI + "' uri='doc.ttl'/>"));
            write(artifact + "/ambiguous.xml", wrap(""));
        }
        String diagnostic = null;
        for (var order : List.of(List.of("one", "two"), List.of("two", "one"))) {
            URL[] urls = {directory.resolve(order.getFirst()).toUri().toURL(),
                    directory.resolve(order.getLast()).toUri().toURL()};
            try (var resources = new URLClassLoader(urls, null)) {
                var loader = new OntologyCatalogLoader(resources);
                var conflict = assertThrows(OntologyCatalogException.class,
                        () -> loader.loadSelected(order.stream().map(name -> name + ".xml").toList()));
                if (diagnostic != null) assertEquals(diagnostic, conflict.getMessage());
                diagnostic = conflict.getMessage();
                assertTrue(diagnostic.contains(IRI));
                assertTrue(assertThrows(OntologyCatalogException.class,
                        () -> loader.load("ambiguous.xml")).getMessage().contains("Ambiguous"));
                assertTrue(loader.load("one.xml").contains(IRI));
            }
        }
    }

    private URLClassLoader resources() throws Exception {
        return new URLClassLoader(new URL[] {directory.toUri().toURL()}, null);
    }

    private static void jarEntry(JarOutputStream output, String name, String content) throws Exception {
        output.putNextEntry(new JarEntry(name));
        output.write(content.getBytes(StandardCharsets.UTF_8));
        output.closeEntry();
    }
}
