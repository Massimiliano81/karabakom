// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;
import org.karabakom.persistence.MatchingVocabularyAccess;

import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.MatchingTestAccess;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.matching.DeterministicMatching.*;
import static org.karabakom.engine.matching.InstalledConceptIndex.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Checks comparative eligibility against installed identities and detached synthetic
 * assertions. Synthetic terms isolate the source observation from documentation density. */
class ComparativeDiscriminationTest {
    private static InstalledConceptIndex index;
    private static final java.util.SortedMap<String,String> BASELINE = new java.util.TreeMap<>();

    // Preserve the frozen selector spelling while comparing the neutral Engine decision fields.
    private static String capture(Decision decision) {
        return "Decision[selector=Selector[target=" + decision.selector().category() + ", path="
                + decision.selector().path() + "], outcome=" + decision.outcome() + ", reason="
                + decision.reason() + ", proposals=" + decision.proposals() + ", rejected="
                + decision.rejected() + "]";
    }

    @AfterAll static void captureBeforeRefactoring() throws Exception {
        var output = Path.of("target", "ar2-before-comparative-decisions.txt");
        String decisions = BASELINE.entrySet().stream()
                .map(entry -> entry.getKey() + "\n" + entry.getValue() + "\n")
                .collect(java.util.stream.Collectors.joining());
        Files.writeString(output, decisions);
        assertEquals(Files.readString(Path.of("src", "test", "resources",
                "ar2-before-comparative-decisions.txt")), decisions);
    }

    @BeforeAll static void install(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("karabakom.yaml"),"""
                karabakom:
                  setup: {version: 1, ontologies: {iof: {}, insurance: {}, fibo: {}}}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation=new Installation(root);
        installation.apply();
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            index=new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true),deadline());
        }
    }

    private static long deadline() { return System.nanoTime()+Duration.ofSeconds(30).toNanos(); }

    private static Lexeme word(String role,String value) {
        return new Lexeme(role,value,"en",phrase(value),SKOS+"synthetic","ENGLISH_TAG");
    }

    private static Term term(String edition,String iri,List<String> equivalents,List<String> parents,Lexeme...lexemes) {
        var words=new ArrayList<>(List.of(word("IDENTIFIER",local(iri))));
        words.addAll(List.of(lexemes));
        return new Term(iri,edition,List.of("OWL_CLASS"),words,parents,List.of(),List.of(),List.of(),equivalents);
    }

    private static Decision run(String name,String json,List<Term> synthetic) {
        String key="root#/components/schemas/"+name;
        var schema=JsonParser.parseString(json).getAsJsonObject();
        var schemas=new JsonObject();
        schemas.add(key,schema);
        var contract=new JsonObject();
        contract.add("schemas",schemas);
        var selector=new Selector(Target.SCHEMA,List.of("schemas",key));
        if (synthetic.isEmpty()) {
            var trace = new Trace();
            var decision = MatchingSelectorAdapter.decide(index,contract,selector,deadline(),new long[1],trace);
            BASELINE.put(name + "|" + json + "|installed", capture(decision) + "\n"
                    + "retrieved=" + trace.retrieved() + ";reviewable=" + trace.reviewable()
                    + ";strongEligible=" + trace.strongEligible() + ";additional=" + trace.additional()
                    + ";omitted=" + trace.omitted() + ";omittedContradictory="
                    + trace.omittedContradictory() + ";evaluationLimited=" + trace.evaluationLimited());
            return decision;
        }
        var input=TechnicalMatchingInput.extract(contract,schema,selector);
        var decision=MatchingTestAccess.classify(index,input,synthetic,deadline());
        BASELINE.put(name + "|" + json + "|" + synthetic.stream()
                .map(term -> term.concept() + "@" + term.edition()).sorted().toList(), capture(decision));
        return decision;
    }

    @Test void historicalCombinedAgreementNeedsDiscriminativeContext() {
        var decision=run("Agreement","""
                {"type":"object","description":"A mutual commitment between parties. The export combined procurement and financial records without preserving which model was used."}
                """,List.of());
        assertEquals(Outcome.AMBIGUOUS,decision.outcome());
        assertEquals("INSUFFICIENT_DISCRIMINATIVE_EVIDENCE",decision.reason());
        for (String iri:List.of("https://spec.edmcouncil.org/fibo/ontology/FND/Agreements/Agreements/Agreement",
                "https://spec.industrialontologies.org/ontology/construct/Agreement"))
            assertTrue(decision.proposals().stream().anyMatch(p->iri.equals(p.concept())));
    }

    @Test void moreDefinitionsAndSynonymsNeverResolveASharedObservation() {
        var rich=term("urn:e","urn:Stock",List.of(),List.of(),word("SYNONYM","Reserve"),
                word("ALTERNATIVE","Reserve"),word("DEFINITION","Inventory retained for seasonal deliveries."),
                word("DEFINITION","Inventory retained for future transfers and seasonal deliveries."));
        var sparse=term("urn:e","urn:Fund",List.of(),List.of(),word("SYNONYM","Reserve"));
        String schema="""
                {"type":"object","description":"Inventory retained for seasonal deliveries."}
                """;
        var first=run("Reserve",schema,List.of(rich,sparse));
        assertEquals(first,run("Reserve",schema,List.of(sparse,rich)));
        assertEquals(Outcome.AMBIGUOUS,first.outcome());
        assertEquals(2,first.proposals().size());
        assertEquals(94,first.proposals().getFirst().score());
        assertEquals(70,first.proposals().getLast().score());
    }

    @Test void explicitSourceIdentityCanResolveSharedSynonyms() {
        var a=term("urn:a","urn:Allowance",List.of(),List.of(),word("SYNONYM","Credit"));
        var b=term("urn:b","urn:Rebate",List.of(),List.of(),word("SYNONYM","Credit"));
        var result=run("Credit","{\"annotationDigests\":[\""+digest(a.concept())+"\"]}",List.of(b,a));
        assertEquals(Outcome.STRONG_EVIDENCE,result.outcome());
        assertEquals("DISTINCT_SOURCE_REFERENCE",result.reason());
        assertEquals(a.concept(),result.proposals().getFirst().concept());
    }

    @Test void narrowerRelationDoesNotEstablishEquivalence() {
        var a=term("urn:e","urn:Drawing",List.of(),List.of(),word("LABEL","Plan"));
        var b=term("urn:e","urn:Detail",List.of(),List.of(a.concept()),word("LABEL","Plan"));
        var result=run("Plan","{}",List.of(a,b));
        assertEquals("COMPETING_CONCEPT_NOT_RESOLVED",result.proposals().getLast().evidence().getLast().code());
    }

    @Test void directEquivalenceRetainsBothIdentitiesForSelection() {
        var a=term("urn:e","urn:Freight",List.of("urn:Consignment"),List.of(),word("LABEL","Cargo"));
        var b=term("urn:e","urn:Consignment",List.of(),List.of(),word("LABEL","Cargo"));
        var result=run("Cargo","{}",List.of(a,b));
        assertEquals(Outcome.AMBIGUOUS,result.outcome());
        assertEquals("EQUIVALENT_IDENTITIES",result.proposals().getLast().evidence().getLast().code());
    }

    @Test void descriptiveMentionOfRelatedObjectIsNotASecondTargetAnchor() {
        var lead=term("urn:e","urn:GateInspection",List.of(),List.of(),
                word("DEFINITION","Inspection recording observed latch corrosion."));
        var incidental=term("urn:e","urn:RepairOrder",List.of(),List.of());
        var result=run("GateInspection","""
                {"description":"Inspection recording observed latch corrosion for a later repair order."}
                """,List.of(lead,incidental));
        assertEquals(Outcome.STRONG_EVIDENCE,result.outcome());
        assertEquals(lead.concept(),result.proposals().getFirst().concept());
    }

    @Test void observedQualifiedNameAndFormalChildPropertyDistinguishSpecificSubtype() {
        var general=term("urn:e","urn:Valve",List.of(),List.of());
        var specific=new Term("urn:ReliefValve","urn:e",List.of("OWL_CLASS"),
                List.of(word("IDENTIFIER","ReliefValve")),List.of(general.concept()),
                List.of(),List.of(),List.of("urn:openingPressure"),List.of());
        var broader=new Term(general.concept(),general.edition(),general.types(),general.words(),general.parents(),
                List.of(),List.of(),List.of("urn:serialPlate"),List.of());
        var result=run("ReliefValve","""
                {"properties":{"serialPlate":{},"openingPressure":{}}}
                """,List.of(broader,specific));
        assertEquals(Outcome.STRONG_EVIDENCE,result.outcome());
        assertEquals("DISTINCT_ASSERTED_SUBTYPE",result.reason());
        assertTrue(result.proposals().getFirst().evidence().stream().anyMatch(e ->
                e.code().equals("DISTINCT_ASSERTED_SUBTYPE") && e.value().equals(general.concept())
                        && e.origin().equals(general.edition())));
    }

    @Test void saturatedPostingsPreserveExactAliasesAndSignalIncompletePhraseRecovery() {
        String token=List.of("financial","account","entity","organization","security","agreement","process",
                        "product","instrument","service","party","information","rate","interest","has","is","of")
                .stream().filter(value -> MatchingTestAccess.saturated(index,value)).findFirst().orElseThrow();
        for (var term:index.lookup(token)) assertTrue(term.words().stream().anyMatch(w->w.phrase().equals(token)));
        // A 512-character source can contain more candidate spans than the recovery
        // budget even when only one common token actually supplies the lexical hits.
        String description=token+" "+"ax ".repeat(70);
        var decision=run("Agreement","{\"description\":\""+description+"\"}",List.of());
        assertEquals(Outcome.AMBIGUOUS,decision.outcome());
        assertEquals("COMPARATIVE_BUDGET_EXHAUSTED",decision.reason());
    }

    @Test void boundedPresentationCannotSuppressACompetitionDecision() {
        var terms=IntStream.range(0,7).mapToObj(i->term("urn:e","urn:T"+i,List.of(),List.of(),word("LABEL","Route"))).toList();
        var result=run("Route","{}",terms);
        assertEquals(5,result.proposals().size());
        assertEquals("ADDITIONAL_PLAUSIBLE_ALTERNATIVES",result.reason());
        assertEquals(Outcome.AMBIGUOUS,result.outcome());
    }

    @Test void exceededComparisonBudgetIsExplicitAndOrderIndependent() {
        var terms=new ArrayList<>(IntStream.range(0,135).mapToObj(i->term("urn:e","urn:T"+i,List.of(),List.of(),
                word("LABEL","Outline"))).toList());
        var first=run("Outline","{}",terms);
        assertEquals("COMPARATIVE_BUDGET_EXHAUSTED",first.reason());
        assertEquals(Outcome.AMBIGUOUS,first.outcome());
        Collections.reverse(terms);
        assertEquals(first,run("Outline","{}",terms));
    }
}
