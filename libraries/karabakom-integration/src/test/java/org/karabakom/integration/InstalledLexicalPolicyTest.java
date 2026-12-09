// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;
import org.karabakom.persistence.MatchingVocabularyAccess;

import org.karabakom.engine.matching.InstalledConceptIndex;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies lexical provenance using asserted triples in the shipped sector editions. The same
 * installation distinguishes declared technical symbols from mechanically derived initials. */
class InstalledLexicalPolicyTest {
    @Test void declaredSymbolsSynonymsAndDerivedInitialsRetainDistinctOrigins(@TempDir Path directory)
            throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1, ontologies: {fibo: {}, iof: {}, insurance: {}}}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation = new Installation(directory);
        installation.apply();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var index = new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), System.nanoTime()+Duration.ofSeconds(60).toNanos());
            var iban = lexeme(index,"iban","InternationalBankAccountIdentifier","ABBREVIATION");
            assertEquals("https://www.omg.org/spec/Commons/AnnotationVocabulary/abbreviation",iban.predicate());
            assertEquals("IBAN",iban.value());
            assertEquals("",iban.originalLanguage());
            assertEquals("DECLARED_TECHNICAL_SYMBOL",iban.admission());
            assertEquals("GLN",lexeme(index,"gln","GlobalLocationNumber","ABBREVIATION").value());
            var synonym = lexeme(index,"manufacturing plant","Factory","SYNONYM");
            assertEquals("REVIEWED_IOF_202502_SUPPLY_CHAIN_SYNONYM",synonym.admission());
            assertEquals("",synonym.originalLanguage());
            assertEquals("https://spec.industrialontologies.org/ontology/annotation/synonym",synonym.predicate());
            assertEquals("air route",lexeme(index,"air route","Airway","SYNONYM").value());
            var nca = lexeme(index,"nca","SupervisoryAuthority","DERIVED_INITIALS");
            assertEquals("national competent authority",nca.value());
            assertEquals("PREFERRED_LABEL_INITIALS",nca.admission());
            var business = index.lookup("cross border operation").stream()
                    .filter(t -> t.concept().endsWith("#CrossBorderOperation")).findFirst().orElseThrow();
            assertTrue(business.properties().stream().anyMatch(property -> property.endsWith("#hostCountry")));
            assertFalse(business.properties().stream().anyMatch(property -> property.endsWith("#homeCountry")));
        }
    }

    private static InstalledConceptIndex.Lexeme lexeme(InstalledConceptIndex index,String key,String local,String role) {
        return index.lookup(key).stream().filter(t -> InstalledConceptIndex.local(t.concept()).equals(local))
                .flatMap(term -> term.words().stream()).filter(w -> w.role().equals(role) && w.phrase().equals(key))
                .findFirst().orElseThrow();
    }
}
