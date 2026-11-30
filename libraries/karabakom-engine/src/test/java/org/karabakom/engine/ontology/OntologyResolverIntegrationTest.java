// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.Lang;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.catalog.OntologyCatalogLoader;

/**
 * Checks resolved metadata against real Karabakom and unmodified FIBO documents.
 * Parsing is performed only through the loader's public API, with caller-owned
 * models closed explicitly. Selected dependency loads are individual test actions,
 * not an implementation of recursive import traversal.
 */
class OntologyResolverIntegrationTest {
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String FIBO = "https://spec.edmcouncil.org/fibo/ontology/";
    private static final String VERSION = FIBO + "master/2026Q3/";
    private static final String LOCAL_FIBO = "external/fibo/ontology/master/2026Q3/";
    private final OntologyResolver resolver = new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/catalog-v001.xml"));

    @Test
    void resolvesRootAliasesAndTheActualImportedEntryPoint() {
        var root = resolver.resolve(ROOT);
        var version = resolver.resolve(ROOT + "0.1.0-SNAPSHOT/");
        assertEquals("ontologies/karabakom.ttl", root.resourcePath());
        assertEquals(root.resourcePath(), version.resourcePath());
        assertEquals("catalog/catalog-v001.xml", root.sourceCatalogPath());
        var model = load(root);
        var versionModel = load(version);
        try {
            assertTrue(model.isIsomorphicWith(versionModel));
            var ontology = model.createResource(ROOT);
            assertTrue(model.contains(ontology, RDF.type, OWL.Ontology));
            assertTrue(model.contains(ontology, OWL2.versionIRI, model.createResource(version.requestedIri())));
            var imports = model.listObjectsOfProperty(ontology, OWL.imports).toList();
            assertEquals(9, imports.size());
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/interface/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/mapping/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/governance/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/data/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/capability/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/asset/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://karabakom.org/karabakom/ontology/core/0.1.0-SNAPSHOT/")));
            assertTrue(imports.remove(model.createResource("https://example.org/independent-banking/ontology/bian/0.3.0")));
            String importedIri = imports.getFirst().asResource().getURI();
            assertEquals(VERSION + "AboutFIBOProd/", importedIri);
            var entry = resolver.resolve(importedIri);
            assertEquals(LOCAL_FIBO + "AboutFIBOProd.ttl", entry.resourcePath());
            assertEquals(LOCAL_FIBO + "catalog-v001.xml", entry.sourceCatalogPath());
            var fibo = load(entry);
            try {
                var logical = fibo.createResource(FIBO + "AboutFIBOProd/");
                assertTrue(fibo.contains(logical, RDF.type, OWL.Ontology));
                assertTrue(fibo.contains(logical, OWL2.versionIRI, fibo.createResource(importedIri)));
                assertTrue(fibo.contains(logical, OWL.imports,
                        fibo.createResource(VERSION + "ACTUS/ACTUSContractTerms/")));
                assertFalse(model.contains(logical, RDF.type, OWL.Ontology),
                        "Loading the root must not merge imported ontologies");
            } finally {
                fibo.close();
            }
        } finally {
            model.close();
            versionModel.close();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"AboutFIBOProd", "ACTUS/ACTUSContractTerms", "ACTUS/ACTUSTaxonomy",
            "BE/FunctionalEntities/FunctionalEntities"})
    void resolvesAndLoadsFiboOntologyAndVersionAliases(String name) {
        var stable = resolver.resolve(FIBO + name + "/");
        var version = resolver.resolve(VERSION + name + "/");
        assertEquals(LOCAL_FIBO + name + ".ttl", stable.resourcePath());
        assertEquals(stable.resourcePath(), version.resourcePath());
        assertEquals(Lang.TURTLE, stable.language().orElseThrow());
        assertNotEquals(stable.baseIri(), version.baseIri());
        var stableModel = load(stable);
        var versionModel = load(version);
        try {
            var ontology = stableModel.createResource(stable.requestedIri());
            assertTrue(stableModel.contains(ontology, RDF.type, OWL.Ontology));
            assertTrue(stableModel.contains(ontology, OWL2.versionIRI,
                    stableModel.createResource(version.requestedIri())));
            assertTrue(stableModel.isIsomorphicWith(versionModel),
                    "Explicit document bases must retain semantics across catalog aliases");
        } finally {
            stableModel.close();
            versionModel.close();
        }
    }

    /** Uses only the existing public loader API with the resolver's metadata. */
    private Model load(ResolvedOntologyResource result) {
        return new OntologyResourceLoader().load(result.resourcePath(),
                result.language().orElseThrow(), result.baseIri());
    }
}
