// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;
import org.karabakom.persistence.MatchingVocabularyAccess;

import org.karabakom.engine.matching.InstalledConceptIndex;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.matching.DeterministicMatching.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Exercises english-2 eligibility with detached assertions from shipped enterprise ontologies.
 * All technical records are synthetic. Classification is tested independently of governance. */
class MatchingEligibilityTest {
    private static InstalledConceptIndex index;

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

    private static Decision run(String name,String json,String...property) {
        var schemas=new JsonObject();
        String key="root#/components/schemas/"+name;
        schemas.add(key,JsonParser.parseString(json));
        var contract=new JsonObject();
        contract.add("schemas",schemas);
        var path=new ArrayList<>(List.of("schemas",key));
        for (String p:property) path.addAll(List.of("properties",p));
        return MatchingSelectorAdapter.decide(index,contract,new Selector(property.length==0?Target.SCHEMA:Target.PROPERTY,path),deadline(),new long[1]);
    }

    @Test void retainedPostingDateCannotBeStrongFromGenericShape() {
        var result=run("PostingDate","""
                {"type":"object","description":"Legacy field name. This object stores a screen theme preference.",
                 "properties":{"accentColor":{"type":"string"},"themeId":{"type":"string"}}}
                """);
        assertNotEquals(Outcome.STRONG_EVIDENCE,result.outcome());
        assertTrue(result.proposals().stream().anyMatch(p->p.concept().endsWith("/PostingDate") && !eligible(p)));
    }

    @ParameterizedTest @ValueSource(strings={"Factory","InsuranceUndertaking","AccountHolder"})
    void unrelatedDescriptiveContextCannotSupportAnExactName(String name) {
        var result=run(name,"""
                {"type":"object","description":"Labels selected by an operator for a keyboard shortcut palette.",
                "properties":{"layoutVariant":{"type":"string"}}}
                """);
        assertNotEquals(Outcome.STRONG_EVIDENCE,result.outcome());
    }

    @ParameterizedTest @ValueSource(strings={"{}","{\"type\":\"object\"}",
            "{\"type\":\"object\",\"title\":\"Insurance Undertaking\",\"description\":\"Insurance undertaking record for audit.\"}"})
    void identifierTransformsAndGenericShapeCannotCorroborate(String json) {
        assertNotEquals(Outcome.STRONG_EVIDENCE,run("InsuranceUndertaking",json).outcome());
    }

    @Test void repeatingAChildNameCannotCorroborateThroughItsParent() {
        var result=run("ArrivalProcess","{\"description\":\"Arrival process.\",\"type\":\"object\"}");
        assertNotEquals(Outcome.STRONG_EVIDENCE,result.outcome());
    }

    @Test void independentlyAssertedPropertyRangeCanCorroborate() {
        var result=run("Opaque","""
                {"properties":{"checksumValid":{"type":"boolean"}}}
                ""","checksumValid");
        assertEquals(Outcome.STRONG_EVIDENCE,result.outcome());
        assertEquals("https://gov.tesseract.academy/def/insurance#checksumValid",result.proposals().getFirst().concept());
    }

    @Test void incompatibleDatatypeIsExcludedRegardlessOfDomainAndName() {
        var result=run("Identifier","""
                {"properties":{"checksumValid":{"type":"string"}}}
                ""","checksumValid");
        assertTrue(result.rejected().stream().anyMatch(p -> p.concept().endsWith("#checksumValid")
                && p.evidence().stream().anyMatch(e -> e.code().equals("CONTRADICTORY_RANGE"))));
        assertTrue(result.proposals().stream().noneMatch(p->p.concept().endsWith("#checksumValid")));
    }

    @Test void explicitDateTimeCannotCorroborateDate() {
        var result=run("Opaque","""
                {"properties":{"registrationStart":{"type":"string","format":"date-time"}}}
                ""","registrationStart");
        assertTrue(result.rejected().stream().anyMatch(p -> p.concept().endsWith("#registrationStart")));
    }

    @Test void negativeDescriptionVetoesOtherwiseSupportedConcept() {
        var result=run("CrossBorderOperation","""
                {"type":"object","description":"Not a cross-border operation.","properties":{"operationMode":{"type":"string"}}}
                """);
        assertTrue(result.rejected().stream().anyMatch(p -> p.concept().endsWith("#CrossBorderOperation")
                && p.evidence().stream().anyMatch(e -> e.code().equals("EXPLICIT_NEGATION"))));
    }

    @Test void namedDomainPropertyIndependentlyCorroboratesSchema() {
        var result=run("CrossBorderOperation","""
                {"type":"object","properties":{"operationMode":{"type":"object"}}}
                """);
        assertEquals(Outcome.STRONG_EVIDENCE,result.outcome());
    }

    @Test void unresolvedQualifiedRolesRemainAlternatives() {
        var result=run("Dossier","""
                {"properties":{"country":{"type":"object"}}}
                ""","country");
        assertEquals(Outcome.AMBIGUOUS,result.outcome());
        for (String role:List.of("homeCountry","hostCountry"))
            assertTrue(result.proposals().stream().anyMatch(p->p.concept().endsWith("#"+role)));
    }

    @Test void competingQualifierBlocksAnOtherwisePlausibleExactRole() {
        var result=run("InsuranceUndertaking","""
                {"properties":{"homeCountry":{"type":"object","description":"The host country."}}}
                ""","homeCountry");
        assertNotEquals(Outcome.STRONG_EVIDENCE,result.outcome());
    }

    @Test void nestedPropertyDoesNotInheritTheOuterDomain() {
        var result=run("InsuranceUndertaking","""
                {"properties":{"nested":{"properties":{"homeCountry":{"type":"object"}}}}}
                ""","nested","homeCountry");
        assertNotEquals(Outcome.STRONG_EVIDENCE,result.outcome());
    }

    @Test void competingInstalledQualifiersAlsoLowerBankingAndManufacturingConfidence() {
        for (String[] pair:List.of(new String[]{"BrokerageAccount","deposit account"},
                new String[]{"MaterialState","shipment state"})) {
            var result=run(pair[0],"{\"type\":\"object\",\"description\":\"The "+pair[1]+".\"}");
            assertNotEquals(Outcome.STRONG_EVIDENCE,result.outcome());
            assertTrue(result.proposals().stream().flatMap(p->p.evidence().stream())
                    .anyMatch(e->e.code().equals("COMPETING_QUALIFIER")),pair[0]);
        }
    }

    @Test void sharedAuthoritativeInitialsRequireIndependentDisambiguation() {
        // Find an installed three-letter collision, independent of graph iteration order.
        for (char a='a';a<='z';a++) for (char b='a';b<='z';b++) for (char c='a';c<='z';c++) {
            String initials=""+a+b+c;
            long options=index.lookup(initials).stream().filter(t->t.types().contains("OWL_CLASS")
                    && t.words().stream().anyMatch(w->w.role().equals("DERIVED_INITIALS") && w.phrase().equals(initials))).count();
            if (options<2) continue;
            var decision=run(initials.toUpperCase(java.util.Locale.ROOT),"{\"type\":\"object\"}");
            assertEquals(Outcome.AMBIGUOUS,decision.outcome());
            assertTrue(decision.proposals().size()>=2);
            return;
        }
        fail("No collision found among installed authoritative phrases");
    }
}
