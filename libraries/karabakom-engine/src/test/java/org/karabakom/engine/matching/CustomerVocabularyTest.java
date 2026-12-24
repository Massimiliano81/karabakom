// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.OntologyGraphView;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.matching.InstalledConceptIndex.*;

class CustomerVocabularyTest {
    private static final String PUMP = "https://factory.example/machines#Pump";
    private static final String PIN = "a".repeat(64);
    private static final VocabularyAccess EMPTY = visitor -> new VocabularyAccess.Identity("native",null);

    private static long end() { return System.nanoTime()+10_000_000_000L; }

    private static Resource concept(Model model,String iri) {
        return model.createResource(iri).addProperty(model.createProperty(TYPE),model.createResource(OWL+"Class"));
    }

    private static MatchingInput schema(String value) {
        return new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","probe"),
                new TechnicalEvidence(value,"","","","","","","","","",Map.of(),List.of(),false,false));
    }

    @Test void declarationAppliesOnlyToReviewedLabelsAndCannotOverrideExplicitTags() {
        var model = ModelFactory.createDefaultModel();
        try {
            var pump = concept(model,PUMP);
            pump.addProperty(model.createProperty(RDFS+"label"),"Pump");
            pump.addProperty(model.createProperty(SKOS+"altLabel"),"Water pump");
            pump.addProperty(model.createProperty(SKOS+"hiddenLabel"),"Hydraulic pump","en-GB");
            pump.addProperty(model.createProperty(SKOS+"definition"),"Outside reviewed scope");
            pump.addProperty(model.createProperty(SKOS+"prefLabel"),"Pompa","it");
            concept(model,PUMP+"Foreign").addProperty(model.createProperty(RDFS+"label"),"Pressa","it");
            model.createResource(PUMP+"Untyped").addProperty(model.createProperty(RDFS+"label"),"Untyped","en");
            var tagged = new CustomerVocabulary(EMPTY,model,PIN,false,end());
            assertEquals(1,tagged.concepts());
            assertEquals(List.of("Hydraulic pump"),tagged.evidence().stream().map(row -> row.word().value()).toList());
            var reviewed = new CustomerVocabulary(EMPTY,model,PIN,true,end());
            assertEquals(3,reviewed.evidence().size());
            assertEquals(2,reviewed.evidence().stream().filter(row -> row.word().admission()
                    .equals("ADMIN_CONFIRMED_ENGLISH") && row.word().originalLanguage().isEmpty()).count());
            var inputs = List.of(schema("water pump"));
            var result = reviewed.evaluate(inputs,end());
            assertEquals(result,reviewed.evaluate(inputs,end()));
            assertEquals("english-3",result.policy());
            var proposal = result.decisions().getFirst().proposals().getFirst();
            assertEquals(PUMP,proposal.concept());
            assertEquals(reviewed.edition(),proposal.edition());
            assertTrue(reviewed.evaluate(List.of(schema("pompa")),end()).decisions().getFirst().proposals().isEmpty());
            assertThrows(IllegalStateException.class,() -> new CustomerVocabulary(EMPTY,model,PIN,true,System.nanoTime()));
        } finally { model.close(); }
    }

    @Test void assertedIdentityLinksCannotMergeCustomerAndInstalledMeanings() {
        var model = ModelFactory.createDefaultModel();
        try {
            var pump = concept(model,PUMP);
            pump.addProperty(model.createProperty(OWL+"equivalentClass"),model.createResource("urn:installed:Other"));
            var error = assertThrows(IllegalStateException.class,
                    () -> new CustomerVocabulary(EMPTY,model,PIN,false,end()));
            assertEquals("CANONICAL_REVIEW_REQUIRED",error.getMessage());
        } finally { model.close(); }
    }

    @Test void sharedLabelsNeedReviewAndExactIdentityCannotShadowAnAuthorizedPacket() {
        var model = ModelFactory.createDefaultModel();
        var enterprise = ModelFactory.createDefaultModel();
        try {
            String second = PUMP+"Second";
            for (var iri : List.of(PUMP,second))
                concept(model,iri).addProperty(model.createProperty(RDFS+"label"),"Water pump","en");
            var customer = new CustomerVocabulary(EMPTY,model,PIN,false,end());
            assertEquals(2,customer.concepts());
            assertTrue(customer.evidence().stream().allMatch(CustomerVocabulary.Evidence::reviewRequired));
            assertEquals(Set.of(PUMP,second),new HashSet<>(customer.evidence().stream()
                    .map(CustomerVocabulary.Evidence::concept).toList()));
            concept(enterprise,PUMP).addProperty(enterprise.createProperty(RDFS+"label"),"Private device","en");
            UUID head = UUID.randomUUID();
            for (boolean granted : List.of(false,true)) {
                VocabularyAccess scoped = visitor -> {
                    OntologyGraphView.visit(VOCABULARY_GRAPH+SemanticDigest.digest(PUMP),enterprise,
                            (id,graph) -> visitor.accept(id,graph,head,iris -> granted ? iris : Set.of()));
                    return new VocabularyAccess.Identity("native",head);
                };
                if (granted) {
                    var error = assertThrows(IllegalStateException.class,
                            () -> new CustomerVocabulary(scoped,model,PIN,false,end()));
                    assertEquals("CANONICAL_IDENTITY_CONFLICT",error.getMessage());
                } else {
                    var candidate = new CustomerVocabulary(scoped,model,PIN,false,end());
                    var result = candidate.evaluate(List.of(schema("private device")),end());
                    assertEquals(head,result.vocabularySnapshot());
                    assertTrue(result.decisions().getFirst().proposals().isEmpty());
                }
            }
        } finally { model.close(); enterprise.close(); }
    }
}
