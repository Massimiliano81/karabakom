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
import static org.junit.jupiter.api.Assertions.*;

/** Integration across large sector catalogs, including identity and validation limits. */
class IntegratedSectorsTest {
    @TempDir Path directory;

    @Test void expandedIndustrialCatalogValidatesEnterpriseChanges() throws Exception {
        var recipe = Files.readString(Path.of("../../tests/packaging/industrial.yaml"))
                .replace("    version: 1", "    version: 1\n    max-data-triples: 250000")
                .replace("    alignments:", "      fhir: {release: \"5.0.0\"}\n    alignments:");
        Files.writeString(directory.resolve("karabakom.yaml"), recipe +
                "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var graph = "urn:karabakom:enterprise:assertions:test";
        var packet = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            packet.createResource("urn:test:asset").addProperty(org.apache.jena.vocabulary.RDFS.label, "Asset");
            var snapshot = store.commit(store.currentHead(), Map.of(graph,packet), Set.of(graph), Set.of()).snapshot();
            assertEquals(snapshot.id(), store.currentHead());
            assertTrue(snapshot.active().contains(graph));
        } finally { packet.close(); }
        try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(250000, reopened.validationOptions().maxDataTriples());
            assertTrue(reopened.current().active().contains(graph));
            assertTrue(reopened.installedSectors().containsAll(List.of(Sector.MANUFACTURING, Sector.HEALTHCARE)));
        }
    }

    @Test void observationRemainsAmbiguousAcrossHealthcareAndIoT() throws Exception {
        var recipe = Files.readString(Path.of("../../tests/packaging/connected.yaml"));
        Files.writeString(directory.resolve("karabakom.yaml"),recipe+
                "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var setup = new Installation(directory);
        setup.apply();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(setup)) {
            long end = System.nanoTime()+Duration.ofSeconds(90).toNanos();
            var index = new InstalledConceptIndex(new MatchingVocabularyAccess(store,ignored -> false),end);
            var roots = store.sectorOntologyRoots();
            var identities = Map.of(
                    "http://hl7.org/fhir/Observation",roots.get(Sector.HEALTHCARE)
                            .get("https://karabakom.org/projection/fhir-r5/fhir/"),
                    "http://www.w3.org/ns/sosa/Observation",roots.get(Sector.IOT).get("http://www.w3.org/ns/sosa/"));
            assertEquals(2,Set.copyOf(identities.values()).size());
            identities.forEach((iri,edition) -> assertTrue(index.lookup("observation").stream()
                    .anyMatch(t -> t.concept().equals(iri) && t.edition().equals(edition)),iri));
            var decisions = DeterministicMatching.evaluate(index,List.of(schema("observation"),
                    schema("medication request"),schema("contractual power limit"),schema("zzunrelatedtoken")),end)
                    .decisions();
            assertEquals(DeterministicMatching.Outcome.AMBIGUOUS,decisions.get(0).outcome());
            assertEquals("http://hl7.org/fhir/MedicationRequest",decisions.get(1).proposals().getFirst().concept());
            assertEquals("https://saref.etsi.org/saref4ener/ContractualPowerLimit",
                    decisions.get(2).proposals().getFirst().concept());
            assertEquals(DeterministicMatching.Outcome.UNMATCHED,decisions.get(3).outcome());
        }
    }

    private static MatchingInput schema(String query) {
        return new MatchingInput(MatchingInput.Category.SCHEMA,List.of("schema",query),
                new TechnicalEvidence(query,"","","","","","","","","",Map.of(),List.of(),false,false));
    }
}
