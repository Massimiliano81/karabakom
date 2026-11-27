// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.exception.OntologyResourceNotFoundException;
import org.karabakom.engine.exception.UnknownOntologyIriException;

/**
 * Exercises the resolver as a catalog adapter and the loader as the I/O boundary.
 * Isolated local classpaths and JARs make precedence and base handling observable;
 * a loopback HTTP trap checks that logical identifiers are never dereferenced.
 * Each test owns and closes its class loaders, models and network trap.
 */
class OntologyResolverTest {
    private static final String IRI = "https://example.test/ontology";
    @TempDir
    Path directory;

    @Test
    void preservesRequestedIdentifierAndCatalogMetadata() {
        var resolver = simpleResolver();
        var result = resolver.resolve(IRI);
        assertEquals(IRI, result.requestedIri());
        assertEquals(IRI, result.baseIri());
        assertEquals("rdf/valid.ttl", result.resourcePath());
        assertNotEquals(result.requestedIri(), result.resourcePath());
        assertEquals(Lang.TURTLE, result.language().orElseThrow());
        assertEquals("catalog/simple.xml", result.sourceCatalogPath());
        assertEquals(result, resolver.resolve(IRI));
        var version = resolver.resolve("https://example.test/version/1");
        assertEquals(result.resourcePath(), version.resourcePath());
        assertEquals("https://example.test/version/1", version.requestedIri());
        assertEquals(version.requestedIri(), version.baseIri());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "relative", "/absolute/path", "https://bad host/", "https://example.test/%ZZ", "#fragment"})
    void rejectsInvalidIris(String iri) {
        assertThrows(IllegalArgumentException.class, () -> simpleResolver().resolve(iri));
    }

    @Test
    void rejectsNullCatalog() {
        assertThrows(IllegalArgumentException.class, () -> new OntologyResolver(null));
    }

    @Test
    void reportsUnknownIdentifierWithoutFallback() {
        String unknown = "https://example.test/missing";
        var error = assertThrows(UnknownOntologyIriException.class, () -> simpleResolver().resolve(unknown));
        assertTrue(error.getMessage().contains(unknown));
    }

    @Test
    void preservesSlashFragmentAndUnicodeIdentity() throws Exception {
        write("catalog.xml", catalog("""
                <uri name="https://example.test/ontology" uri="plain.ttl"/>
                <uri name="https://example.test/ontology/" uri="slash.ttl"/>
                <uri name="https://example.test/ontology#part" uri="fragment.ttl"/>
                <uri name="https://example.test/ontología" uri="unicode.ttl"/>
                """));
        try (var resources = resources()) {
            var resolver = resolver(resources);
            assertEquals("plain.ttl", resolver.resolve(IRI).resourcePath());
            assertEquals("slash.ttl", resolver.resolve(IRI + "/").resourcePath());
            var fragment = resolver.resolve(IRI + "#part");
            assertEquals("fragment.ttl", fragment.resourcePath());
            assertEquals(IRI + "#part", fragment.requestedIri());
            assertEquals(fragment.requestedIri(), fragment.baseIri());
            assertEquals("unicode.ttl", resolver.resolve("https://example.test/ontología").resourcePath());
            assertThrows(UnknownOntologyIriException.class, () -> resolver.resolve(IRI + "#other"));
        }
    }

    @Test
    void delegatesPrecedenceAndXmlBaseAcrossMultipleCatalogs() throws Exception {
        write("catalog.xml", catalog("""
                <nextCatalog catalog="first.xml"/>
                <nextCatalog catalog="second.xml"/>
                <uri name="urn:test:root" xml:base="rdf/" uri="../winner.ttl"/>
                <uri name="urn:test:root" uri="duplicate.ttl"/>
                """));
        write("first.xml", catalog("""
                <uri name="urn:test:root" uri="shadowed.ttl"/>
                <uri name="urn:test:alternative" uri="first.ttl"/>
                """));
        write("second.xml", catalog("""
                <uri name="urn:test:alternative" uri="second.ttl"/>
                <uri name="urn:test:last" uri="last.ttl"/>
                """));
        try (var resources = resources()) {
            var resolver = resolver(resources);
            assertEquals("winner.ttl", resolver.resolve("urn:test:root").resourcePath());
            var alternative = resolver.resolve("urn:test:alternative");
            assertEquals("first.ttl", alternative.resourcePath());
            assertEquals("first.xml", alternative.sourceCatalogPath());
            assertEquals("second.xml", resolver.resolve("urn:test:last").sourceCatalogPath());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"ttl", "TTL", "rdf", "owl", "xml", "nt", "data"})
    void retainsCatalogSyntaxHints(String extension) throws Exception {
        write("catalog.xml", catalog("<uri name='urn:test:format' uri='document." + extension + "'/>"));
        try (var resources = resources()) {
            var hint = resolver(resources).resolve("urn:test:format").language();
            switch (extension) {
                case "ttl", "TTL" -> assertEquals(Lang.TURTLE, hint.orElseThrow());
                case "nt" -> assertEquals(Lang.NTRIPLES, hint.orElseThrow());
                case "data" -> assertTrue(hint.isEmpty());
                default -> assertEquals(Lang.RDFXML, hint.orElseThrow());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"implicit", "turtle", "xml"})
    void loaderAppliesInitialAndDocumentBases(String kind) throws Exception {
        String path = kind.equals("xml") ? "document.rdf" : "document.ttl";
        write("catalog.xml", catalog("<uri name='https://example.test/retrieved/' uri='" + path + "'/>"));
        String document = switch (kind) {
            case "turtle" -> "@base <https://document.test/base/> . <subject> <urn:test:p> <object> .";
            case "xml" -> """
                    <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
                             xmlns:t="urn:test:" xml:base="https://document.test/base/">
                      <rdf:Description rdf:about="subject"><t:p rdf:resource="object"/></rdf:Description>
                    </rdf:RDF>
                    """;
            default -> "<subject> <urn:test:p> <object> .";
        };
        write(path, document);
        try (var resources = resources()) {
            var result = resolver(resources).resolve("https://example.test/retrieved/");
            assertEquals("https://example.test/retrieved/", result.baseIri());
            var model = new OntologyResourceLoader(resources).load(result.resourcePath(),
                    result.language().orElseThrow(), result.baseIri());
            try {
                String base = kind.equals("implicit") ? result.baseIri() : "https://document.test/base/";
                assertEquals(1, model.size());
                assertTrue(model.contains(model.createResource(base + "subject"),
                        model.createProperty("urn:test:p"), model.createResource(base + "object")));
            } finally {
                model.close();
            }
        }
    }

    @Test
    void leavesResourceExistenceToLoader() throws Exception {
        write("catalog.xml", catalog("<uri name='urn:test:missing' uri='missing.ttl'/>"));
        try (var resources = resources()) {
            var result = resolver(resources).resolve("urn:test:missing");
            assertEquals("missing.ttl", result.resourcePath());
            assertThrows(OntologyResourceNotFoundException.class,
                    () -> new OntologyResourceLoader(resources).load(result.resourcePath(),
                            result.language().orElseThrow(), result.baseIri()));
        }
    }

    @Test
    void resolvesAndLoadsFromLocalJar() throws Exception {
        Path jar = directory.resolve("ontologies.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            put(output, "catalog.xml", catalog("<uri name='https://example.test/jar/' uri='rdf/document.ttl'/>"));
            put(output, "rdf/document.ttl", "<subject> <urn:test:p> <object> .");
        }
        try (var resources = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            var result = resolver(resources).resolve("https://example.test/jar/");
            assertEquals("rdf/document.ttl", result.resourcePath());
            assertEquals("jar", resources.getResource(result.resourcePath()).getProtocol());
            var model = new OntologyResourceLoader(resources).load(result.resourcePath(),
                    result.language().orElseThrow(), result.baseIri());
            try {
                assertTrue(model.contains(model.createResource("https://example.test/jar/subject"),
                        model.createProperty("urn:test:p"), model.createResource("https://example.test/jar/object")));
            } finally {
                model.close();
            }
        }
    }

    @Test
    void performsNoLookupOrNetworkAccessAfterCatalogLoad() throws Exception {
        var requests = new AtomicInteger();
        var lookups = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            String iri = "http://127.0.0.1:" + server.getAddress().getPort() + "/ontology/";
            write("catalog.xml", catalog("<uri name='" + iri + "' uri='document.ttl'/>"));
            write("document.ttl", "<> <http://www.w3.org/2002/07/owl#imports> <" + iri + "import/> .");
            try (var resources = resources()) {
                var counting = new ClassLoader(null) {
                    @Override
                    public URL getResource(String name) {
                        lookups.incrementAndGet();
                        return resources.getResource(name);
                    }
                };
                var resolver = resolver(counting);
                int initial = lookups.get();
                var result = resolver.resolve(iri);
                assertEquals(result, resolver.resolve(iri));
                assertThrows(UnknownOntologyIriException.class, () -> resolver.resolve(iri + "missing"));
                assertEquals(initial, lookups.get(), "Resolution must not consult the class loader");
                var model = new OntologyResourceLoader(resources).load(result.resourcePath(),
                        result.language().orElseThrow(), result.baseIri());
                try {
                    assertEquals(1, model.size(), "Imports must remain data");
                } finally {
                    model.close();
                }
                assertEquals(0, requests.get(), "Neither identifiers nor imports may be dereferenced");
            }
        } finally {
            server.stop(0);
        }
    }

    private OntologyResolver simpleResolver() {
        return new OntologyResolver(new OntologyCatalogLoader().load("catalog/simple.xml"));
    }

    private OntologyResolver resolver(ClassLoader resources) {
        return new OntologyResolver(new OntologyCatalogLoader(resources).load("catalog.xml"));
    }

    private URLClassLoader resources() throws Exception {
        return new URLClassLoader(new URL[] {directory.toUri().toURL()}, null);
    }

    private void write(String path, String contents) throws Exception {
        Files.writeString(directory.resolve(path), contents, StandardCharsets.UTF_8);
    }

    private static String catalog(String entries) {
        return "<catalog xmlns='urn:oasis:names:tc:entity:xmlns:xml:catalog'>" + entries + "</catalog>";
    }

    private static void put(JarOutputStream output, String path, String contents) throws Exception {
        output.putNextEntry(new JarEntry(path));
        output.write(contents.getBytes(StandardCharsets.UTF_8));
        output.closeEntry();
    }
}
