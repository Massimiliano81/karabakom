// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.catalog;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import javax.xml.catalog.CatalogFeatures;
import javax.xml.catalog.CatalogManager;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/**
 * Verifies real catalog inventories and their agreement with bundled ontology
 * metadata. Every vendor catalog is also compared with the JDK Catalog API.
 * RDF loading is explicit and limited to individual documents, never imports.
 */
class OntologyCatalogIntegrationTest {
    private static final String FIBO = "external/fibo/ontology/master/2026Q3/";
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";

    @Test
    void applicationCatalogMatchesRootAndItsVersion() {
        var catalog = new OntologyCatalogLoader().load("catalog/catalog-v001.xml");
        assertEquals(404, catalog.entries().size());
        assertEquals(404, catalog.declarations().size());
        assertEquals(6, catalog.sourceCatalogs().size());
        var rootEntry = catalog.find(ROOT).orElseThrow();
        var versionEntry = catalog.find(ROOT + "0.1.0-SNAPSHOT/").orElseThrow();
        assertEquals("ontologies/karabakom.ttl", rootEntry.resourcePath());
        assertEquals(rootEntry.resourcePath(), versionEntry.resourcePath());
        assertEquals("catalog/catalog-v001.xml", rootEntry.sourceCatalogPath());
        assertFalse(catalog.contains("https://example.org/karabakom/ontology/"));
        var model = new OntologyResourceLoader().load(rootEntry.resourcePath());
        try {
            var root = model.createResource(rootEntry.iri());
            assertTrue(model.contains(root, RDF.type, OWL.Ontology));
            assertTrue(model.contains(root, OWL2.versionIRI, model.createResource(versionEntry.iri())));
            assertTrue(model.contains(root, OWL.versionInfo, "0.1.0-SNAPSHOT"));
            var imported = model.listObjectsOfProperty(root, OWL.imports).toList();
            assertEquals(9, imported.size());
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/interface/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/mapping/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/governance/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/data/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/capability/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/asset/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://karabakom.org/karabakom/ontology/core/0.1.0-SNAPSHOT/")));
            assertTrue(imported.remove(model.createResource("https://example.org/independent-banking/ontology/bian/0.3.0")));
            var importedEntry = catalog.find(imported.getFirst().asResource().getURI()).orElseThrow();
            assertEquals(FIBO + "AboutFIBOProd.ttl", importedEntry.resourcePath());
        } finally {
            model.close();
        }
    }

    @Test
    void fiboEntryPointAliasesLoadTheDeclaredOntology() {
        var catalog = new OntologyCatalogLoader().load(FIBO + "catalog-v001.xml");
        var stable = catalog.find("https://spec.edmcouncil.org/fibo/ontology/AboutFIBOProd/").orElseThrow();
        var version = catalog.find("https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/AboutFIBOProd/").orElseThrow();
        assertEquals(FIBO + "AboutFIBOProd.ttl", stable.resourcePath());
        assertEquals(stable.resourcePath(), version.resourcePath());
        var model = new OntologyResourceLoader().load(stable.resourcePath());
        try {
            var ontology = model.createResource(stable.iri());
            assertTrue(model.contains(ontology, RDF.type, OWL.Ontology));
            assertTrue(model.contains(ontology, OWL2.versionIRI, model.createResource(version.iri())));
        } finally {
            model.close();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ACTUS/", "BE/", "CAE/", "DER/", "EXMP/", "FBC/", "FND/", "IND/", "LOAN/", "SEC/"})
    void allVendorCatalogsAgreeWithStandardJavaMatching(String domain) throws Exception {
        String path = FIBO + domain + "catalog-v001.xml";
        var catalog = new OntologyCatalogLoader().load(path);
        var resources = getClass().getClassLoader();
        var standard = CatalogManager.catalog(CatalogFeatures.defaults(), resources.getResource(path).toURI());
        assertEquals(312, catalog.entries().size());
        assertEquals(156, catalog.entries().values().stream().map(OntologyCatalogEntry::resourcePath).distinct().count());
        for (var entry : catalog.entries().values()) {
            assertEquals(path, entry.sourceCatalogPath());
            var target = resources.getResource(entry.resourcePath());
            assertNotNull(target, entry.resourcePath());
            assertEquals(target.toURI().normalize(), URI.create(standard.matchURI(entry.iri())).normalize(), entry.iri());
        }
    }
}
