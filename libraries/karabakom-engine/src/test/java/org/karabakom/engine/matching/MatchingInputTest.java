// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.engine.graph.OntologyGraphView;
import static org.junit.jupiter.api.Assertions.*;

/** Checks that protocol adapters cannot mutate a detached matching observation. */
class MatchingInputTest {
    @Test void detachedValuesRetainOrderAndOriginalKeys() {
        var properties = new LinkedHashMap<String,String>();
        properties.put("posting date", "Posting_Date");
        properties.put("amount", "Amount");
        var references = new ArrayList<>(List.of("first", "second"));
        var path = new ArrayList<>(List.of("schemas", "Ledger"));
        var evidence = new TechnicalEvidence("ledger", "title", "description", "summary", "parent",
                "parent description", "context", "object", "date", "schema/", properties,
                references, true, false);
        var input = new MatchingInput(MatchingInput.Category.SCHEMA, path, evidence);
        properties.clear();
        references.clear();
        path.clear();
        assertEquals(List.of("posting date", "amount"), List.copyOf(evidence.properties().keySet()));
        assertEquals("Posting_Date", evidence.properties().get("posting date"));
        assertEquals(List.of("first", "second"), evidence.references());
        assertEquals(List.of("schemas", "Ledger"), input.path());
        assertEquals(List.of("ledger", "title", "summary", "description", "parent ledger"),
                evidence.retrievalPhrases());
        assertThrows(UnsupportedOperationException.class, () -> evidence.properties().put("x", "x"));
    }

    @Test void neutralEntryPointRetainsTargetAndEnforcesBatchLimit() {
        var model=ModelFactory.createDefaultModel();
        try {
            var index=new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("urn:karabakom:graph:ontology:empty",model,
                        (edition,graph)->visitor.accept(edition,graph,null,candidates->candidates));
                return new VocabularyAccess.Identity("empty",null);
            },System.nanoTime()+30_000_000_000L);
            var evidence=new TechnicalEvidence("invoice","","","","","","","","","",
                    java.util.Map.of(),List.of(),false,false);
            var input=new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Invoice"),evidence);
            var result=DeterministicMatching.evaluate(index,List.of(input));
            assertEquals("english-3",result.policy());
            assertEquals(input,result.decisions().getFirst().selector());
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,result.decisions().getFirst().outcome());
            assertThrows(UnsupportedOperationException.class,()->result.decisions().clear());
            var trace=new DeterministicMatching.Trace();
            DeterministicMatching.match(index,input,trace);
            assertThrows(UnsupportedOperationException.class,
                    ()->trace.retrieved().add(new DeterministicMatching.Reference("urn:test","urn:edition")));
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,List.of(input,input)));
            var tooMany=java.util.stream.IntStream.range(0,7)
                    .mapToObj(number -> new MatchingInput(MatchingInput.Category.SCHEMA,
                            List.of("schemas","Invoice"+number),evidence)).toList();
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,tooMany));
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,List.of()));
            assertThrows(IllegalArgumentException.class,
                    ()->new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas"),evidence));
            assertThrows(IllegalArgumentException.class,
                    ()->new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Invoice"),evidence,true));
        } finally { model.close(); }
    }
}
