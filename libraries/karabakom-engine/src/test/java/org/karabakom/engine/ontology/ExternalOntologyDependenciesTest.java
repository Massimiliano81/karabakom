// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.karabakom.engine.exception.UnknownOntologyIriException;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.apache.jena.atlas.json.JSON;
import org.apache.jena.atlas.json.JsonObject;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.engine.catalog.OntologyCatalogLoader;

/**
 * Verifies the pinned OMG inventory against unchanged local bytes and parsed RDF.
 * Checksums, ontology/version aliases, licenses and import lists are independently
 * checked against the source manifest. A local JAR test exercises the same catalog
 * paths without a parent class loader or network lookup. All models and streams
 * are test-owned and closed; no acquisition is performed by these tests.
 */
class ExternalOntologyDependenciesTest {
    @TempDir
    Path directory;

    @Test
    void verifiesEveryArtifactAndDeclaredAlias() throws Exception {
        var resources = getClass().getClassLoader();
        var catalog = new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml");
        var loader = new OntologyResourceLoader(resources);
        int checked = 0;
        for (var source : sources()) {
            for (var value : source.get("artifacts").getAsArray()) {
                var artifact = value.getAsObject();
                String path = artifact.getString("location");
                try (var input = resources.getResourceAsStream(path)) {
                    assertNotNull(input, path);
                    assertEquals(artifact.getString("sha256"), HexFormat.of().formatHex(
                            MessageDigest.getInstance("SHA-256").digest(input.readAllBytes())), path);
                }
                String iri = artifact.getString("ontologyIri");
                assertEquals(path, catalog.find(iri).orElseThrow().resourcePath());
                var model = loader.load(path, iri);
                try {
                    var ontology = model.createResource(iri);
                    assertTrue(model.contains(ontology, RDF.type, OWL.Ontology), iri);
                    var expectedVersions = new TreeSet<String>();
                    for (var version : artifact.get("versionIris").getAsArray()) {
                        String versionIri = version.getAsString().value();
                        expectedVersions.add(versionIri);
                        assertEquals(path, catalog.find(versionIri).orElseThrow().resourcePath());
                    }
                    var actualVersions = new TreeSet<String>();
                    model.listObjectsOfProperty(ontology, OWL2.versionIRI).toList()
                            .forEach(node -> actualVersions.add(node.asResource().getURI()));
                    assertEquals(expectedVersions, actualVersions, iri);
                    var expectedImports = new TreeSet<String>();
                    artifact.get("dependencies").getAsArray().forEach(dep -> expectedImports.add(dep.getAsString().value()));
                    var actualImports = new TreeSet<String>();
                    model.listObjectsOfProperty(OWL.imports).toList().forEach(node -> {
                        String target = node.asResource().getURI();
                        actualImports.add(target);
                        assertTrue(catalog.contains(target), iri + " -> " + target);
                    });
                    assertEquals(expectedImports, actualImports, iri);
                    var licenses = model.listObjectsOfProperty(ontology,
                            model.createProperty("http://purl.org/dc/terms/license")).toList();
                    assertFalse(licenses.isEmpty(), iri);
                    assertTrue(licenses.stream().allMatch(node -> node.asLiteral().getString()
                            .contains("opensource.org/licenses/MIT")), iri);
                } finally { model.close(); }
                checked++;
            }
        }
        assertEquals(30, checked);
    }

    @Test
    void loadsEntireApplicationClosureFromOneLocalJar() throws Exception {
        var resources = getClass().getClassLoader();
        var catalog = new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml");
        var paths = new TreeSet<>(catalog.sourceCatalogs());
        catalog.entries().values().forEach(entry -> paths.add(entry.resourcePath()));
        Path jar = directory.resolve("complete-ontologies.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String path : paths) {
                output.putNextEntry(new JarEntry(path));
                try (var input = resources.getResourceAsStream(path)) {
                    assertNotNull(input, path);
                    input.transferTo(output);
                }
                output.closeEntry();
            }
        }
        try (var local = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null)) {
            verifyBianAliases(local);
            var resolver = new OntologyResolver(new OntologyCatalogLoader(local).load("catalog/catalog-v001.xml"));
            try (var result = new OntologyLoader(resolver, new OntologyResourceLoader(local))
                    .load("https://karabakom.org/karabakom/ontology/")) {
                assertEquals(202, result.documentCount());
                for (var document : result.documents()) {
                    assertEquals("jar", local.getResource(document.resource().resourcePath()).getProtocol());
                    document.directImports().forEach(iri -> assertTrue(result.imports().containsKey(iri)));
                }
            }
        }
        Files.delete(jar);
        assertFalse(Files.exists(jar), "All local JAR handles must be released");
    }

    @Test
    void resolvesBianAliasesFromApplicationClasspath() {
        verifyBianAliases(getClass().getClassLoader());
    }

    private void verifyBianAliases(ClassLoader resources) {
        String prefix = "https://example.org/independent-banking/ontology/";
        var catalog = new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml");
        var resolver = new OntologyResolver(catalog);
        var loader = new OntologyResourceLoader(resources);
        var documents = Map.of(
                "bian", "bian.ttl", "core", "modules/bian-core.ttl",
                "design", "modules/bian-service-design.ttl",
                "information", "modules/bian-business-information.ttl",
                "interfaces", "modules/bian-interfaces.ttl",
                "landscape", "modules/bian-landscape.ttl",
                "provenance", "modules/bian-provenance.ttl",
                "scenarios", "modules/bian-scenarios.ttl");
        documents.forEach((name, file) -> {
            String stable = prefix + name;
            String version = stable + "/0.3.0";
            for (String iri : List.of(stable, version)) {
                var result = resolver.resolve(iri);
                assertEquals(iri, result.requestedIri());
                assertEquals(iri, result.baseIri());
                assertEquals("external/bian/" + file, result.resourcePath());
                assertEquals("external/bian/catalog/catalog-v001.xml", result.sourceCatalogPath());
                var model = loader.load(result.resourcePath(), result.language().orElseThrow(), result.baseIri());
                try {
                    var ontology = model.createResource(stable);
                    assertTrue(model.contains(ontology, RDF.type, OWL.Ontology), iri);
                    assertTrue(model.contains(ontology, OWL2.versionIRI, model.createResource(version)), iri);
                } finally {
                    model.close();
                }
            }
        });
        assertThrows(UnknownOntologyIriException.class, () -> resolver.resolve(prefix + "unknown"));
    }

    /** Reads only OMG manifest entries; the pre-existing FIBO inventory has no artifact list. */
    private List<JsonObject> sources() throws Exception {
        try (var input = getClass().getClassLoader().getResourceAsStream("catalog/sources.json")) {
            assertNotNull(input);
            return JSON.parse(input).get("sources").getAsArray().stream().map(v -> v.getAsObject())
                    .filter(source -> source.getString("id").startsWith("omg-")).toList();
        }
    }
}
