// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.TechnicalEvidence;
import org.karabakom.persistence.MatchingVocabularyAccess;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import org.karabakom.setup.OntologyInventory;
import static org.junit.jupiter.api.Assertions.*;

/** GS1 is optional. Its commerce terms must retain their exact declared identities. */
class RetailPackTest {
    private static final String GS1 = "https://ref.gs1.org/voc/";
    @TempDir Path directory;

    @Test void previewIsIsolatedAndSelectionIsPinned() throws Exception {
        var setup = new Installation(directory);
        var config = directory.resolve("karabakom.yaml");
        Files.writeString(config,"karabakom:\n  setup: {version: 1}\n");
        var before = setup.apply();
        try (var loaded = setup.startup()) {
            var inventory = new OntologyInventory(loaded);
            var review = inventory.preview(directory,"gs1","default");
            assertEquals(GS1,review.edition().ontologyIri());
            assertEquals("1.19.0",review.edition().coordinates().get("release"));
            assertFalse(review.edition().active());
            assertTrue(review.dependencies().isEmpty());
            assertEquals(9,review.documents());
            assertTrue(loaded.installedSectors().isEmpty());
            assertEquals(8,loaded.engine().statistics().graph().documentCount());
            assertEquals(before,setup.show());
        }
        Files.writeString(config,"karabakom:\n  setup: {version: 1, ontologies: {gs1: {release: '1.15'}}}\n");
        var rejected = assertThrows(IllegalArgumentException.class,setup::apply);
        assertTrue(rejected.getMessage().contains("gs1.release"));
        assertEquals(before,setup.show());
    }

    @Test void eachDistributionIsIndependentlySelectable() throws Exception {
        var setup = new Installation(directory);
        for (var root : Map.of("gs1",GS1,"goodrelations","http://purl.org/goodrelations/v1").entrySet()) {
            Files.writeString(directory.resolve("karabakom.yaml"),
                    "karabakom:\n  setup: {version: 1, ontologies: {" + root.getKey() + ": {}}}\n");
            setup.apply();
            try (var loaded = setup.startup()) {
                assertEquals(List.of(Installation.Sector.RETAIL),loaded.installedSectors());
                assertEquals(Set.of(root.getValue()),loaded.sectorOntologyRoots().get(Installation.Sector.RETAIL).keySet());
                assertEquals(9,loaded.engine().statistics().graph().documentCount());
            }
        }
    }

    @Test void selectedEditionSuppliesRetailEvidence() throws Exception {
        var recipe = Files.readString(Path.of("../../config/retail.yaml"));
        Files.writeString(directory.resolve("karabakom.yaml"),recipe+
                "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var setup = new Installation(directory);
        setup.apply();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(setup)) {
            assertEquals(List.of(Installation.Sector.RETAIL),store.installedSectors());
            var roots = store.sectorOntologyRoots().get(Installation.Sector.RETAIL);
            assertEquals(Set.of(GS1,"http://purl.org/goodrelations/v1"),roots.keySet());
            long end = System.nanoTime()+Duration.ofSeconds(60).toNanos();
            var index = new InstalledConceptIndex(new MatchingVocabularyAccess(store,ignored -> false),end);
            var price = index.lookup("has price specification").stream()
                    .filter(t -> t.concept().equals("http://purl.org/goodrelations/v1#hasPriceSpecification"))
                    .findFirst().orElseThrow();
            assertTrue(price.ranges().contains("http://purl.org/goodrelations/v1#PriceSpecification"));
            assertFalse(price.ranges().contains(GS1+"PriceSpecification"));
            var item = term(index,"item offered","itemOffered");
            assertEquals(roots.get(GS1),item.edition());
            assertTrue(item.domains().contains(GS1+"Offer"));
            assertTrue(item.ranges().contains(GS1+"Product"));
            assertFalse(item.ranges().contains(GS1+"Offer"));
            assertTrue(term(index,"gtin","gtin").domains().contains(GS1+"Product"));
            assertTrue(term(index,"offer discount","offerDiscount").ranges().contains(GS1+"Discount"));
            var decisions = DeterministicMatching.evaluate(index,List.of(
                    property("price value"),property("price currency"),property("zzunrelatedtoken")),end).decisions();
            assertEquals(GS1+"price",decisions.get(0).proposals().getFirst().concept());
            assertEquals(GS1+"priceCurrency",decisions.get(1).proposals().getFirst().concept());
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,decisions.get(2).outcome());
        }
    }

    private static InstalledConceptIndex.Term term(InstalledConceptIndex index,String label,String local) {
        var term = index.lookup(label).stream().filter(t -> t.concept().equals(GS1+local)).findFirst().orElseThrow();
        assertTrue(term.words().stream().anyMatch(w -> w.role().equals("LABEL") &&
                w.language().equals("en") && w.phrase().equals(label)));
        return term;
    }

    private static MatchingInput property(String query) {
        return new MatchingInput(MatchingInput.Category.PROPERTY,List.of("offer",query),
                new TechnicalEvidence(query,"","","","","","","","","",Map.of(),List.of(),false,false));
    }
}
