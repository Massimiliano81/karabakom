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

/** Isolate schema evidence from clinical terminology. */
class HealthcarePackTest {
    private static final String ROOT = "https://karabakom.org/projection/fhir-r5/";
    @TempDir Path directory;

    @Test void previewIsIsolatedAndSelectionIsPinned() throws Exception {
        var setup = new Installation(directory);
        var config = directory.resolve("karabakom.yaml");
        Files.writeString(config,"karabakom:\n  setup: {version: 1}\n");
        var before = setup.apply();
        try (var loaded = setup.startup()) {
            var inventory = new OntologyInventory(loaded);
            var review = inventory.preview(directory,"fhir","default");
            assertEquals(ROOT+"fhir/",review.edition().ontologyIri());
            assertEquals("5.0.0",review.edition().coordinates().get("release"));
            assertFalse(review.edition().active());
            assertTrue(review.dependencies().isEmpty());
            assertEquals(10,review.documents());
            assertTrue(loaded.installedSectors().isEmpty());
            assertEquals(8,loaded.engine().statistics().graph().documentCount());
            assertEquals(before,setup.show());
        }
        Files.writeString(config,"karabakom:\n  setup: {version: 1, ontologies: {fhir: {release: '1.15'}}}\n");
        var rejected = assertThrows(IllegalArgumentException.class,setup::apply);
        assertTrue(rejected.getMessage().contains("fhir.release"));
        assertEquals(before,setup.show());
    }

    @Test void selectedEditionSuppliesHealthcareEvidence() throws Exception {
        var recipe = Files.readString(Path.of("../../config/healthcare.yaml"));
        Files.writeString(directory.resolve("karabakom.yaml"),recipe+
                "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var setup = new Installation(directory);
        setup.apply();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(setup)) {
            assertEquals(List.of(Installation.Sector.HEALTHCARE),store.installedSectors());
            var roots = store.sectorOntologyRoots().get(Installation.Sector.HEALTHCARE);
            assertEquals(Set.of(ROOT+"fhir/",ROOT+"w5/"),roots.keySet());
            long end = System.nanoTime()+Duration.ofSeconds(60).toNanos();
            var index = new InstalledConceptIndex(new MatchingVocabularyAccess(store,ignored -> false),end);
            String ns = "http://hl7.org/fhir/";
            var patients = index.lookup("patient").stream().map(InstalledConceptIndex.Term::concept).toList();
            assertTrue(patients.containsAll(List.of(ns+"Patient",ns+"patient")));
            var observation = index.lookup("observation").stream()
                    .filter(t -> t.concept().equals(ns+"Observation")).findFirst().orElseThrow();
            assertEquals(roots.get(ROOT+"fhir/"),observation.edition());
            assertTrue(observation.parents().containsAll(List.of(ns+"DomainResource",ns+"w5#clinical.diagnostics")));
            assertTrue(observation.words().stream().anyMatch(w -> w.role().equals("LABEL")
                    && w.originalLanguage().isEmpty() && w.admission().equals("IDENTIFIER_CORROBORATED_LABEL")));
            var decisions = DeterministicMatching.evaluate(index,List.of(
                    schema("medication request"),schema("zzunrelatedtoken")),end).decisions();
            assertEquals(ns+"MedicationRequest",decisions.getFirst().proposals().getFirst().concept());
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,decisions.getLast().outcome());
        }
    }

    private static MatchingInput schema(String query) {
        return new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schema",query),
                new TechnicalEvidence(query,"","","","","","","","","",Map.of(),List.of(),false,false));
    }
}
