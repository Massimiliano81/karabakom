// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.Set;
import java.util.UUID;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.OntologyGraphView;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the detached index without an application store or persistence module. */
class InstalledConceptIndexTest {
    @Test void borrowedVocabularyRetainsEditionCompositionAndSnapshot() {
        var model = ModelFactory.createDefaultModel();
        var iri = "urn:test:Invoice";
        model.createResource(iri).addProperty(RDF.type, OWL.Class)
                .addProperty(RDFS.label, model.createLiteral("Invoice", "en"));
        var snapshot = UUID.randomUUID();
        try {
            VocabularyAccess source = visitor -> {
                OntologyGraphView.visit("urn:karabakom:enterprise:vocabulary:v-" + SemanticDigest.digest(iri),
                        model, (edition, graph) -> visitor.accept(edition, graph, snapshot, candidates -> Set.of(iri)));
                return new VocabularyAccess.Identity("composition-1", snapshot);
            };
            var index = new InstalledConceptIndex(source, System.nanoTime() + 30_000_000_000L);
            var term = index.lookup("invoice").getFirst();
            assertEquals(iri, term.concept());
            assertEquals(snapshot, term.vocabularySnapshot());
            assertEquals(index.vocabularySnapshot, snapshot);
            assertEquals("composition-1", index.composition);
            assertEquals("en", term.words().stream().filter(w -> w.role().equals("LABEL"))
                    .findFirst().orElseThrow().originalLanguage());
            assertEquals(1, index.annotated(SemanticDigest.digest(iri)).size());
            var denied = new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit(term.edition(), model,
                        (edition, graph) -> visitor.accept(edition, graph, snapshot, candidates -> Set.of()));
                return new VocabularyAccess.Identity("composition-1", snapshot);
            }, System.nanoTime() + 30_000_000_000L);
            assertTrue(denied.lookup("invoice").isEmpty());
        } finally { model.close(); }
    }
}
