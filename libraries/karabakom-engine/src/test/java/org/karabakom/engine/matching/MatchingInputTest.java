// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.engine.graph.OntologyGraphView;
import static org.junit.jupiter.api.Assertions.*;

/** Checks that protocol adapters cannot mutate a detached matching observation. */
class MatchingInputTest {
    @Test void emptyEnterpriseResultRetainsExactSnapshot() {
        var model=ModelFactory.createDefaultModel();
        var snapshot=UUID.randomUUID();
        try {
            long end=System.nanoTime()+30_000_000_000L;
            var index=new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("urn:karabakom:enterprise:vocabulary:v-empty",model,
                        (edition,graph)->visitor.accept(edition,graph,snapshot,candidates->candidates));
                return new VocabularyAccess.Identity("enterprise-empty",snapshot);
            },end);
            var evidence=new TechnicalEvidence("absent","","","","","","","","","",
                    java.util.Map.of(),List.of(),false,false);
            var input=new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Absent"),evidence);
            var result=DeterministicMatching.evaluate(index,List.of(input),end);
            assertEquals(snapshot,result.vocabularySnapshot());
            assertTrue(result.decisions().getFirst().proposals().isEmpty());
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,result.decisions().getFirst().outcome());
        } finally { model.close(); }
    }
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
            long end=System.nanoTime()+30_000_000_000L;
            var index=new InstalledConceptIndex(visitor -> {
                OntologyGraphView.visit("urn:karabakom:graph:ontology:empty",model,
                        (edition,graph)->visitor.accept(edition,graph,null,candidates->candidates));
                return new VocabularyAccess.Identity("empty",null);
            },end);
            var evidence=new TechnicalEvidence("invoice","","","","","","","","","",
                    java.util.Map.of(),List.of(),false,false);
            var input=new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Invoice"),evidence);
            var result=DeterministicMatching.evaluate(index,List.of(input),end);
            assertEquals("english-3",result.policy());
            assertEquals(input,result.decisions().getFirst().selector());
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,result.decisions().getFirst().outcome());
            assertThrows(UnsupportedOperationException.class,()->result.decisions().clear());
            var trace=new DeterministicMatching.Trace();
            DeterministicMatching.match(index,input,end,trace);
            assertThrows(UnsupportedOperationException.class,
                    ()->trace.retrieved().add(new DeterministicMatching.Reference("urn:test","urn:edition")));
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,List.of(input,input),end));
            var changedEvidence=new TechnicalEvidence("different","","","","","","","","","",
                    java.util.Map.of(),List.of(),false,false);
            var sameIdentity=new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Invoice"),changedEvidence);
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,List.of(input,sameIdentity),end));
            var second=new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Other"),evidence);
            assertEquals(List.of(input,second),DeterministicMatching.evaluate(index,List.of(input,second),end)
                    .decisions().stream().map(DeterministicMatching.Decision::selector).toList());
            long expired=System.nanoTime()-1;
            assertEquals("MATCH_INTERRUPTED_OR_EXPIRED",assertThrows(IllegalStateException.class,
                    ()->DeterministicMatching.evaluate(index,List.of(input,second),expired)).getMessage());
            assertEquals("MATCH_INTERRUPTED_OR_EXPIRED",assertThrows(IllegalStateException.class,
                    ()->DeterministicMatching.match(index,second,expired,new DeterministicMatching.Trace())).getMessage());
            var tooMany=java.util.stream.IntStream.range(0,7)
                    .mapToObj(number -> new MatchingInput(MatchingInput.Category.SCHEMA,
                            List.of("schemas","Invoice"+number),evidence)).toList();
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,tooMany,end));
            assertThrows(IllegalArgumentException.class,
                    ()->DeterministicMatching.evaluate(index,List.of(),end));
            assertThrows(IllegalArgumentException.class,
                    ()->new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas"),evidence));
            assertThrows(IllegalArgumentException.class,
                    ()->new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schemas","Invoice"),evidence,true));
        } finally { model.close(); }
    }

    @Test void neutralEvidenceRetainsSourceBoundaries() {
        var properties=new LinkedHashMap<String,String>();
        for (int i=0;i<32;i++) properties.put("property"+i,"Original"+i);
        var refs=java.util.Collections.nCopies(8,"a".repeat(64));
        var boundary=new TechnicalEvidence("n".repeat(1024),"t".repeat(1024),
                "d".repeat(1024),"s".repeat(1024),"p".repeat(1024),"d".repeat(2048),
                "c".repeat(4096),"t".repeat(512),"f".repeat(512),"schema/",properties,refs,true,false);
        assertEquals(32,boundary.properties().size());
        assertEquals(8,boundary.references().size());
        assertThrows(IllegalArgumentException.class,()->new TechnicalEvidence("n".repeat(1025),"","","",
                "","","","","","",java.util.Map.of(),List.of(),false,false));
        assertThrows(IllegalArgumentException.class,()->new TechnicalEvidence("","","","",
                "","","","","","",properties,java.util.Collections.nCopies(9,"a"),true,false));
        var oversized=new LinkedHashMap<>(properties);
        oversized.put("extra","Extra");
        assertThrows(IllegalArgumentException.class,()->new TechnicalEvidence("","","","",
                "","","","","","",oversized,List.of(),false,false));
        assertThrows(IllegalArgumentException.class,()->new TechnicalEvidence("","","","",
                "","","","","","",java.util.Map.of(),List.of("a"),false,false));
        assertThrows(IllegalArgumentException.class,()->new TechnicalEvidence("","","","",
                "","","","","","",java.util.Map.of("x".repeat(262145),"x"),List.of(),false,false));
        var overDocument=new LinkedHashMap<String,String>();
        for (int i=0;i<32;i++) overDocument.put("key"+i,"v".repeat(20000));
        assertThrows(IllegalArgumentException.class,()->new TechnicalEvidence("","","","",
                "","","","","","",overDocument,List.of(),false,false));
    }
}
