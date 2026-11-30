// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;

/** Verifies real resources supplied by the ontology module on the reactor classpath. */
class OntologyResourceLoaderIntegrationTest {
    private final OntologyResourceLoader loader = new OntologyResourceLoader();

    @Test
    void loadsRootMetadataWithoutFollowingImports() {
        Model model = loader.load("ontologies/karabakom.ttl");
        try {
            var root = model.createResource("https://karabakom.org/karabakom/ontology/");
            assertTrue(model.contains(root, RDF.type, OWL.Ontology));
            assertTrue(model.contains(root, OWL.versionInfo, "0.1.0-SNAPSHOT"));
            assertTrue(model.contains(root, OWL2.versionIRI,
                    model.createResource("https://karabakom.org/karabakom/ontology/0.1.0-SNAPSHOT/")));
            assertTrue(model.contains(root, OWL.imports, model.createResource(
                    "https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/AboutFIBOProd/")));
            assertEquals(1, model.listSubjectsWithProperty(RDF.type, OWL.Ontology).toList().size());
            assertEquals(16, model.size(), "Only the root document must be loaded");
        } finally {
            model.close();
        }
    }

    @Test
    void loadsRealFiboDocument() {
        Model model = loader.load("external/fibo/ontology/master/2026Q3/AboutFIBOProd.ttl");
        try {
            var ontology = model.createResource("https://spec.edmcouncil.org/fibo/ontology/AboutFIBOProd/");
            assertTrue(model.contains(ontology, RDF.type, OWL.Ontology));
            assertTrue(model.contains(ontology, OWL2.versionIRI,
                    model.createResource("https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/AboutFIBOProd/")));
            assertTrue(model.listObjectsOfProperty(ontology, OWL.imports).toList().size() > 100);
            assertEquals(1, model.listSubjectsWithProperty(RDF.type, OWL.Ontology).toList().size());
        } finally {
            model.close();
        }
    }
}
