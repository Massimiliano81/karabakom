// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.persistence.MatchingVocabularyAccess;

import org.karabakom.engine.matching.InstalledConceptIndex;

import java.text.Normalizer;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises lexical eligibility and normalization independently of the sector benchmark. */
class MatchingProfileTest {
    @ParameterizedTest
    @CsvSource({"PaymentRecords,payment record","HTTPHeaders,http header","policies,policy",
            "claim_status,claim status","pump-rates,pump rate","status,status","value/code,value/code"})
    void identifierForms(String input,String expected) {
        assertEquals(expected,InstalledConceptIndex.phrase(input));
    }

    @ParameterizedTest
    @CsvSource({"en,true","en-us,true","en-gb,true","fr,false","de,false","enough,false"})
    void admittedLanguage(String language,boolean expected) {
        assertEquals(expected,InstalledConceptIndex.eligible(language,"SYNONYM","record","Document"));
    }

    @Test void untaggedLabelMustRepeatIdentifier() {
        assertTrue(InstalledConceptIndex.eligible("","LABEL","payment record","PaymentRecord"));
        assertFalse(InstalledConceptIndex.eligible("","LABEL","ledger","PaymentRecord"));
        assertFalse(InstalledConceptIndex.eligible("","SYNONYM","payment record","PaymentRecord"));
    }

    @Test void normalizationUsesFixedLocaleAndPreservesCanonicalAccents() {
        Locale previous=Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            assertEquals("invoice",InstalledConceptIndex.phrase("Invoice"));
            String accent="caf"+(char)233;
            assertEquals(accent,InstalledConceptIndex.phrase(Normalizer.normalize(accent,Normalizer.Form.NFD)));
        } finally { Locale.setDefault(previous); }
    }

    @Test void installedEditionIndexesRegionalSynonymAndAssertedHierarchy(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        java.nio.file.Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1, ontologies: {iof: {}}}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation=new org.karabakom.setup.Installation(directory);
        installation.apply();
        try (var store=org.karabakom.persistence.Tdb2KnowledgeStore.create(installation)) {
            var index=new InstalledConceptIndex(new MatchingVocabularyAccess((org.karabakom.persistence.ImportStorage) store, ignored -> true),
                    System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
            assertEquals(store.current().metadata().composition(),index.composition);
            var term=index.lookup("stasis").stream().filter(t -> t.words().stream().anyMatch(w ->
                    w.role().equals("SYNONYM") && w.language().equals("en-us") && w.value().equals("stasis"))).findFirst().orElseThrow();
            assertEquals("urn:karabakom:graph:ontology:iof",term.edition());
            assertTrue(term.types().contains("OWL_CLASS"));
            assertFalse(term.parents().isEmpty());
            assertTrue(index.lookup("stasis").size()<=128);
            assertTrue(index.annotated(SemanticMappingManifest.digest(
                    "https://gov.tesseract.academy/def/insurance#InsuranceUndertaking")).isEmpty());
            var contract=com.google.gson.JsonParser.parseString("""
                    {"schemas":{"root#/components/schemas/Stasis":{"type":"object"}}}
                    """);
            var selector=new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.SCHEMA,
                    java.util.List.of("schemas","root#/components/schemas/Stasis"));
            var decision=MatchingSelectorAdapter.decide(index,contract,selector,System.nanoTime()+1000000000L,new long[1]);
            assertTrue(decision.proposals().stream().anyMatch(p -> p.concept().equals(term.concept())
                    && p.evidence().getFirst().code().equals("SYNONYM")));
        }
    }

    @Test void cancellationAndDeadlineStopCooperativeWork() {
        assertThrows(IllegalStateException.class,()->InstalledConceptIndex.check(System.nanoTime()-1));
        var model=org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try {
            assertEquals("MATCH_INTERRUPTED_OR_EXPIRED",assertThrows(IllegalStateException.class,
                    ()->new InstalledConceptIndex(visitor -> {
                        throw new AssertionError("expired index should not visit vocabulary");
                    },System.nanoTime()-1)).getMessage());
            var index=new InstalledConceptIndex(visitor -> {
                org.karabakom.engine.graph.OntologyGraphView.visit("urn:karabakom:graph:ontology:empty",model,
                        (edition,graph)->visitor.accept(edition,graph,null,candidates->candidates));
                return new org.karabakom.engine.matching.VocabularyAccess.Identity("empty",null);
            },System.nanoTime()+30_000_000_000L);
            var contract=com.google.gson.JsonParser.parseString("{\"schemas\":{\"One\":{\"title\":\"one\"},\"Two\":{\"title\":\"two\"}}}");
            var first=new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.SCHEMA,
                    java.util.List.of("schemas","One"));
            var second=new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.SCHEMA,
                    java.util.List.of("schemas","Two"));
            long end=System.nanoTime()+100_000_000L;
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,
                    MatchingSelectorAdapter.decide(index,contract,first,end,new long[1]).outcome());
            while (System.nanoTime() <= end) Thread.onSpinWait();
            assertEquals("MATCH_INTERRUPTED_OR_EXPIRED",assertThrows(IllegalStateException.class,
                    ()->MatchingSelectorAdapter.decide(index,contract,second,end,new long[1]))
                    .getMessage());
        } finally { model.close(); }
        Thread.currentThread().interrupt();
        try { assertThrows(IllegalStateException.class,()->InstalledConceptIndex.check(System.nanoTime()+1000000000)); }
        finally { Thread.interrupted(); }
    }
}
