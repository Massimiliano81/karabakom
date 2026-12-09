// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.Set;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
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
            assertThrows(UnsupportedOperationException.class, () -> index.lookup("invoice").clear());
            assertThrows(UnsupportedOperationException.class,
                    () -> index.annotated(SemanticDigest.digest(iri)).clear());
            assertThrows(UnsupportedOperationException.class, () -> term.words().clear());
            var denied = new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit(term.edition(), model,
                        (edition, graph) -> visitor.accept(edition, graph, snapshot, candidates -> Set.of()));
                return new VocabularyAccess.Identity("composition-1", snapshot);
            }, System.nanoTime() + 30_000_000_000L);
            assertTrue(denied.lookup("invoice").isEmpty());
        } finally { model.close(); }
    }

    @Test void inconsistentEnterpriseProjectionIsRejected() {
        var first="urn:test:First";
        var second="urn:test:Second";
        var model=ModelFactory.createDefaultModel();
        model.createResource(first).addProperty(RDF.type,OWL.Class);
        model.createResource(second).addProperty(RDF.type,OWL.Class);
        var snapshot=UUID.randomUUID();
        VocabularyAccess source=visitor -> {
            for (var iri : List.of(first,second)) {
                UUID observed=iri.equals(first)?snapshot:UUID.randomUUID();
                OntologyGraphView.visit("urn:karabakom:enterprise:vocabulary:v-"+SemanticDigest.digest(iri),
                        model,(edition,graph)->visitor.accept(edition,graph,observed,candidates->Set.of(iri)));
            }
            return new VocabularyAccess.Identity("composition-1",snapshot);
        };
        try {
            var error=assertThrows(IllegalStateException.class,()->new InstalledConceptIndex(source,
                    System.nanoTime()+30_000_000_000L));
            assertEquals("INCONSISTENT_VOCABULARY_SNAPSHOT",error.getMessage());
        } finally { model.close(); }
    }

    @Test void detachedTermAndLookupRemainImmutableAfterSourceCloses() {
        var model=ModelFactory.createDefaultModel();
        var iri="urn:test:Detached";
        model.createResource(iri).addProperty(RDF.type,OWL.Class)
                .addProperty(RDFS.label,model.createLiteral("Detached","en"));
        VocabularyAccess source=visitor -> {
            OntologyGraphView.visit("urn:karabakom:graph:ontology:test",model,
                    (edition,graph)->visitor.accept(edition,graph,null,candidates->candidates));
            return new VocabularyAccess.Identity("composition-ontology",null);
        };
        var index=new InstalledConceptIndex(source,System.nanoTime()+30_000_000_000L);
        model.close();
        assertNull(index.vocabularySnapshot);
        var term=index.lookup("detached").getFirst();
        assertEquals(iri,term.concept());
        assertThrows(UnsupportedOperationException.class,()->index.lookup("detached").add(term));
        assertThrows(UnsupportedOperationException.class,()->term.types().clear());
        var mutable=new ArrayList<>(List.of("OWL_CLASS"));
        var copied=new InstalledConceptIndex.Term(iri,"urn:test",mutable,List.of(),List.of(),List.of(),
                List.of(),List.of(),List.of());
        mutable.clear();
        assertEquals(List.of("OWL_CLASS"),copied.types());
    }
}
