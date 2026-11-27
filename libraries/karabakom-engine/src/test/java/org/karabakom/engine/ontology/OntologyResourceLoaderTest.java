// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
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
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.Lang;
import org.apache.jena.vocabulary.OWL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.exception.OntologyResourceException;
import org.karabakom.engine.exception.OntologyResourceNotFoundException;
import org.karabakom.engine.exception.UnsupportedRdfFormatException;

/**
 * Exercises document parsing, validation, lifecycle and the offline boundary.
 * Loopback HTTP traps count attempted dereferences without relying on internet
 * connectivity, timeouts or JVM-wide URL handler changes.
 */
class OntologyResourceLoaderTest {
    private final OntologyResourceLoader loader = new OntologyResourceLoader();
    @TempDir
    Path directory;

    @ParameterizedTest
    @ValueSource(strings = {"rdf/valid.ttl", "/rdf/valid.rdf", "rdf/valid.nt"})
    void detectsAndLoadsSupportedFormats(String path) {
        Model model = loader.load(path);
        try {
            assertValue(model);
        } finally {
            model.close();
        }
    }

    @Test
    void explicitFormatOverridesExtension() {
        Model model = loader.load("rdf/explicit.data", Lang.TURTLE);
        try {
            assertValue(model);
        } finally {
            model.close();
        }
    }

    @Test
    void resolvesRelativeIrisWithExplicitBase() {
        Model model = loader.load("rdf/relative.ttl", Lang.TURTLE, "https://example.test/base/");
        try {
            assertTrue(model.contains(model.createResource("https://example.test/base/subject"),
                    model.createProperty("https://example.test/base/predicate"),
                    model.createResource("https://example.test/base/object")));
        } finally {
            model.close();
        }
    }

    @Test
    void detectsFormatWithExplicitBase() {
        Model model = loader.load("rdf/relative.ttl", "https://example.test/base/");
        try {
            assertTrue(model.containsResource(model.createResource("https://example.test/base/subject")));
        } finally {
            model.close();
        }
    }

    @Test
    void usesStableDefaultBase() {
        Model model = loader.load("rdf/relative.ttl");
        try {
            assertTrue(model.containsResource(model.createResource("https://classpath.invalid/rdf/subject")));
        } finally {
            model.close();
        }
    }

    @Test
    void reportsMissingResource() {
        var error = assertThrows(OntologyResourceNotFoundException.class, () -> loader.load("rdf/missing.ttl"));
        assertTrue(error.getMessage().contains("rdf/missing.ttl"));
    }

    @Test
    void preservesParseFailureCause() {
        var error = assertThrows(OntologyResourceException.class, () -> loader.load("rdf/invalid.ttl"));
        assertNotNull(error.getCause());
        assertTrue(error.getMessage().contains("rdf/invalid.ttl"));
    }

    @Test
    void rejectsUnsupportedSyntaxAndUnknownExtension() {
        assertThrows(UnsupportedRdfFormatException.class, () -> loader.load("rdf/explicit.data"));
        assertThrows(UnsupportedRdfFormatException.class, () -> loader.load("rdf/valid.ttl", Lang.JSONLD));
        assertThrows(UnsupportedRdfFormatException.class, () -> loader.load("rdf/valid.ttl", Lang.TRIG));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "/ тtl ", "/", "../valid.ttl", "rdf/../valid.ttl", "rdf//valid.ttl",
            "http://example.test/a.ttl", "rdf/valid.ttl?x", "rdf/valid.ttl#x", "rdf/./valid.ttl",
            "rdf\\valid.ttl", "//rdf/valid.ttl"})
    void rejectsInvalidPaths(String path) {
        assertThrows(IllegalArgumentException.class, () -> loader.load(path));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "relative/path", "https://invalid host/"})
    void rejectsInvalidBases(String base) {
        assertThrows(IllegalArgumentException.class, () -> loader.load("rdf/valid.ttl", Lang.TURTLE, base));
    }

    @Test
    void rejectsNullDependenciesAndLanguage() {
        assertThrows(IllegalArgumentException.class, () -> new OntologyResourceLoader(null));
        assertThrows(IllegalArgumentException.class, () -> loader.load("rdf/valid.ttl", (Lang) null));
    }

    @Test
    void returnsIndependentCallerOwnedModels() {
        Model first = loader.load("rdf/valid.ttl");
        Model second = loader.load("rdf/valid.ttl");
        try {
            assertFalse(first.isClosed());
            first.removeAll();
            first.close();
            assertValue(second);
        } finally {
            first.close();
            second.close();
        }
    }

    @Test
    void loadsFromRealJarAndReleasesIt() throws Exception {
        Path jar = directory.resolve("documents.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("inside/document.ttl"));
            output.write("<https://example.test/s> <https://example.test/p> \"value\" ."
                    .getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        try (var resources = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            assertEquals("jar", resources.getResource("inside/document.ttl").getProtocol());
            Model model = new OntologyResourceLoader(resources).load("inside/document.ttl");
            try {
                assertValue(model);
            } finally {
                model.close();
            }
        }
        Files.delete(jar);
        assertFalse(Files.exists(jar));
    }

    @Test
    void doesNotDereferenceImportsOrXmlSchemaLocations() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = startTrap(requests);
        try {
            String endpoint = endpoint(server);
            Files.writeString(directory.resolve("imports.ttl"), """
                    @prefix owl: <http://www.w3.org/2002/07/owl#> .
                    <https://example.test/ontology> a owl:Ontology ; owl:imports <%s> .
                    """.formatted(endpoint));
            Files.writeString(directory.resolve("schema.rdf"), """
                    <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
                        xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                        xsi:schemaLocation="https://example.test/ %s">
                      <rdf:Description rdf:about="https://example.test/s"/>
                    </rdf:RDF>
                    """.formatted(endpoint));
            try (var resources = localResources()) {
                var local = new OntologyResourceLoader(resources);
                Model model = local.load("imports.ttl", endpoint);
                try {
                    assertEquals(2, model.size());
                    assertTrue(model.contains(null, OWL.imports, model.createResource(endpoint)));
                } finally {
                    model.close();
                }
                Model xml = local.load("schema.rdf");
                try {
                    assertEquals(0, xml.size());
                } finally {
                    xml.close();
                }
            }
            assertEquals(0, requests.get(), "Loading must not dereference RDF or XML references");
        } finally {
            server.stop(0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"externalDtd", "generalEntity", "parameterEntity", "internalDtd"})
    void rejectsXmlDtdsWithoutNetworkAccess(String kind) throws Exception {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = startTrap(requests);
        try {
            String endpoint = endpoint(server);
            String declaration = switch (kind) {
                case "externalDtd" -> "<!DOCTYPE rdf:RDF SYSTEM '" + endpoint + "'>";
                case "generalEntity" -> "<!DOCTYPE rdf:RDF [<!ENTITY remote SYSTEM '" + endpoint + "'>]>";
                case "parameterEntity" -> "<!DOCTYPE rdf:RDF [<!ENTITY % remote SYSTEM '" + endpoint + "'>%remote;]>";
                default -> "<!DOCTYPE rdf:RDF [<!ENTITY remote 'internal'>]>";
            };
            Files.writeString(directory.resolve("unsafe.rdf"), declaration + """
                    <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
                      xmlns:e="https://example.test/">
                      <rdf:Description rdf:about="https://example.test/s"><e:p>&remote;</e:p></rdf:Description>
                    </rdf:RDF>
                    """);
            try (var resources = localResources()) {
                var error = assertThrows(OntologyResourceException.class,
                        () -> new OntologyResourceLoader(resources).load("unsafe.rdf"));
                assertInstanceOf(org.xml.sax.SAXParseException.class, error.getCause());
            }
            assertEquals(0, requests.get(), "DTD rejection must precede any network access");
        } finally {
            server.stop(0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"http", "jar"})
    void rejectsRemoteResourceLocationsBeforeOpening(String kind) throws Exception {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = startTrap(requests);
        try {
            URL url = java.net.URI.create(kind.equals("http") ? endpoint(server)
                    : "jar:" + endpoint(server) + "!/document.ttl").toURL();
            ClassLoader resources = new ClassLoader(null) {
                @Override
                public URL getResource(String name) {
                    return url;
                }
            };
            assertThrows(OntologyResourceException.class,
                    () -> new OntologyResourceLoader(resources).load("document.ttl"));
            assertEquals(0, requests.get());
        } finally {
            server.stop(0);
        }
    }

    private URLClassLoader localResources() throws IOException {
        return new URLClassLoader(new URL[] {directory.toUri().toURL()}, null);
    }

    @Test
    void releasesJarAfterParseFailure() throws Exception {
        Path jar = directory.resolve("broken.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("broken.ttl"));
            output.write("invalid turtle".getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
        try (var resources = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            var error = assertThrows(OntologyResourceException.class,
                    () -> new OntologyResourceLoader(resources).load("broken.ttl"));
            assertNotNull(error.getCause());
        }
        // On Windows an outstanding file handle would prevent deletion.
        Files.delete(jar);
        assertFalse(Files.exists(jar));
    }
    @Test
    void rejectsEncodedXmlDoctype() throws Exception {
        Files.write(directory.resolve("encoded.rdf"), """
                <?xml version="1.0" encoding="UTF-16"?>
                <!DOCTYPE rdf:RDF [<!ENTITY value "test">]>
                <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"/>
                """.getBytes(StandardCharsets.UTF_16));
        try (var resources = localResources()) {
            var error = assertThrows(OntologyResourceException.class,
                    () -> new OntologyResourceLoader(resources).load("encoded.rdf"));
            assertInstanceOf(org.xml.sax.SAXParseException.class, error.getCause());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"rdf", "nt"})
    void rejectsMalformedXmlAndNTriples(String extension) throws Exception {
        Files.writeString(directory.resolve("broken." + extension), extension.equals("rdf")
                ? "<rdf:RDF" : "<https://example.test/s> <https://example.test/p> .");
        try (var resources = localResources()) {
            var error = assertThrows(OntologyResourceException.class,
                    () -> new OntologyResourceLoader(resources).load("broken." + extension));
            assertNotNull(error.getCause());
        }
    }

    /** Starts a responsive loopback trap so accidental requests cannot hang the test. */
    private static HttpServer startTrap(AtomicInteger requests) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        return server;
    }

    private static String endpoint(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/external";
    }

    private static void assertValue(Model model) {
        assertEquals(1, model.size());
        assertTrue(model.contains(model.createResource("https://example.test/s"),
                model.createProperty("https://example.test/p"), "value"));
    }
}
