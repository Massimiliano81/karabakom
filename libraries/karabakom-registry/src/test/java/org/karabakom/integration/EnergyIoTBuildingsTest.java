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
import org.karabakom.setup.Installation.Sector;
import org.karabakom.setup.OntologyInventory;
import static org.junit.jupiter.api.Assertions.*;

class EnergyIoTBuildingsTest {
    private static final String ETSI = "https://saref.etsi.org/";
    private static final String ENER = ETSI+"saref4ener/";
    private static final String GRID = ETSI+"saref4grid/";
    private static final String BLDG = ETSI+"saref4bldg/";
    private static final String SOSA = "http://www.w3.org/ns/sosa/";
    private static final String SSN = "http://www.w3.org/ns/ssn/";
    @TempDir Path directory;

    @Test void energyRootsNeedCoreButDoNotSelectManufacturingOrBuildings() throws Exception {
        var setup = new Installation(directory);
        var config = directory.resolve("karabakom.yaml");
        Files.writeString(config,"karabakom:\n  setup: {version: 1}\n");
        var before = setup.apply();
        try (var loaded = setup.startup()) {
            var inventory = new OntologyInventory(loaded);
            for (var id : List.of("saref4ener","saref4grid")) {
                var preview = inventory.preview(directory,id,"default");
                assertEquals(ETSI+id+"/v2.1.1/",preview.edition().versionIri());
                assertEquals(List.of("saref"),preview.dependencies());
                assertEquals(10,preview.documents());
            }
            assertTrue(loaded.installedSectors().isEmpty());
            assertEquals(before,setup.show());
        }
        Files.writeString(config,"karabakom:\n  setup: {version: 1, ontologies: {saref4ener: {}, saref: {enabled: false}}}\n");
        assertThrows(IllegalArgumentException.class,setup::apply);
        assertEquals(before,setup.show());
        for (var id : List.of("saref4ener","saref4grid")) {
            Files.writeString(config,"karabakom:\n  setup: {version: 1, ontologies: {"+id+": {}}}\n");
            setup.apply();
            try (var loaded = setup.startup()) {
                assertEquals(List.of(Sector.ENERGY),loaded.installedSectors());
                assertEquals(Set.of(ETSI+id+"/"),loaded.sectorOntologyRoots().get(Sector.ENERGY).keySet());
            }
        }
    }

    @Test void sensorAndBuildingRootsAreIndependent() throws Exception {
        var setup = new Installation(directory);
        for (var entry : Map.of("ssn: {entry: sosa}",Set.of(SOSA),"ssn: {}",Set.of(SSN,SOSA),
                "saref: {entry: saref4bldg}",Set.of(BLDG)).entrySet()) {
            Files.writeString(directory.resolve("karabakom.yaml"),
                    "karabakom:\n  setup: {version: 1, ontologies: {"+entry.getKey()+"}}\n");
            setup.apply();
            try (var loaded = setup.startup()) {
                var sector = entry.getValue().contains(BLDG) ? Sector.SMART_BUILDINGS : Sector.IOT;
                assertEquals(List.of(sector),loaded.installedSectors());
                assertEquals(entry.getValue(),loaded.sectorOntologyRoots().get(sector).keySet());
            }
        }
    }

    @Test void mixedRecipeRetainsSourcesAndDoesNotGuessWhichMeter() throws Exception {
        var config = Files.readString(Path.of("../../config/energy-iot-buildings.yaml"));
        Files.writeString(directory.resolve("karabakom.yaml"),config+
                "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var setup = new Installation(directory);
        setup.apply();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(setup)) {
            assertEquals(List.of(Sector.ENERGY,Sector.IOT,Sector.SMART_BUILDINGS),store.installedSectors());
            var roots = store.sectorOntologyRoots();
            assertEquals(Set.of(ENER,GRID),roots.get(Sector.ENERGY).keySet());
            assertEquals(Set.of(BLDG),roots.get(Sector.SMART_BUILDINGS).keySet());
            assertEquals(Set.of(SOSA,SSN),roots.get(Sector.IOT).keySet());
            long end = System.nanoTime()+Duration.ofSeconds(60).toNanos();
            var index = new InstalledConceptIndex(new MatchingVocabularyAccess(store,ignored -> false),end);
            var expected = Map.of("contractual power limit",ENER+"ContractualPowerLimit",
                    "activity calendar",GRID+"ActivityCalendar","boiler",BLDG+"Boiler",
                    "observation",SOSA+"Observation","deployment",SSN+"Deployment");
            expected.forEach((label,iri) -> {
                var term = index.lookup(label).stream().filter(t -> t.concept().equals(iri)).findFirst().orElseThrow();
                assertEquals(roots.values().stream().flatMap(m -> m.entrySet().stream())
                        .filter(e -> iri.startsWith(e.getKey())).findFirst().orElseThrow().getValue(),term.edition());
                assertTrue(term.words().stream().anyMatch(w -> w.role().equals("LABEL") &&
                        w.language().equals("en") && w.phrase().equals(label)));
            });
            var meters = index.lookup("meter").stream().map(InstalledConceptIndex.Term::concept).toList();
            assertTrue(meters.containsAll(List.of(ETSI+"core/Meter",GRID+"GridMeter")));
            var decisions = DeterministicMatching.evaluate(index,List.of(
                    schema("contractual power limit"),schema("activity calendar"),schema("meter")),end).decisions();
            assertEquals(ENER+"ContractualPowerLimit",decisions.get(0).proposals().getFirst().concept());
            assertEquals(GRID+"ActivityCalendar",decisions.get(1).proposals().getFirst().concept());
            assertEquals(DeterministicMatching.Outcome.AMBIGUOUS,decisions.get(2).outcome());
        }
    }

    private static MatchingInput schema(String query) {
        return new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schema",query),
                new TechnicalEvidence(query,"","","","","","","","","",Map.of(),List.of(),false,false));
    }
}
