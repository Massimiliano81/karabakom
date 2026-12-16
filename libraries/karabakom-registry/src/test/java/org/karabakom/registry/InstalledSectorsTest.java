// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.nio.file.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.setup.Installation;
import org.karabakom.setup.Installation.Sector;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Qualifies sector projection against verified installations using the existing
 * sector distribution dependencies of the Registry test module. */
class InstalledSectorsTest {
    @TempDir Path directory;

    @Test void sectorsFollowVerifiedRootsAndAlignmentSelection() throws Exception {
        var installation = new Installation(directory);
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml,"karabakom:\n  setup: {version: 1}\n");
        assertSectors(installation,List.of());
        Files.copy(Path.of("../../config/insurance.yaml"),yaml,StandardCopyOption.REPLACE_EXISTING);
        assertSectors(installation,List.of(Sector.INSURANCE));
        Files.writeString(yaml, """
                karabakom:
                  setup:
                    version: 1
                    ontologies:
                      fibo: {release: "2026Q3"}
                      bian: {release: "14.0.0", edition: available-1}
                      insurance: {entry: iro-core, release: "0.1.0"}
                      iof: {entry: supplychain, release: "202502"}
                      saref: {entry: saref4inma, release: "2.1.1"}
                      ssn: {entry: ssn, release: "2017-10-19"}
                    alignments:
                      banking: {edition: "0.1.0-SNAPSHOT"}
                    profiles: [banking-alignment]
                """);
        assertSectors(installation,List.of(Sector.BANKING,Sector.INSURANCE,Sector.MANUFACTURING));
    }

    private static void assertSectors(Installation installation, List<Sector> expected) throws Exception {
        installation.apply();
        try (var loaded = installation.startup()) {
            assertEquals(expected,loaded.installedSectors());
            var witnesses = loaded.sectorOntologyRoots();
            assertEquals(Set.copyOf(expected),witnesses.keySet());
            if (expected.contains(Sector.INSURANCE))
                assertEquals(Set.of("https://gov.tesseract.academy/def/insurance"),
                        witnesses.get(Sector.INSURANCE).keySet());
            if (expected.contains(Sector.BANKING))
                assertEquals(Set.of(
                        "https://example.org/independent-banking/ontology/bian",
                        "https://example.org/independent-banking/ontology/information",
                        "https://example.org/independent-banking/ontology/provenance",
                        "https://example.org/independent-banking/ontology/core",
                        "https://example.org/independent-banking/ontology/landscape",
                        "https://example.org/independent-banking/ontology/design",
                        "https://example.org/independent-banking/ontology/interfaces",
                        "https://example.org/independent-banking/ontology/scenarios"),
                        witnesses.get(Sector.BANKING).keySet());
            if (expected.contains(Sector.MANUFACTURING))
                assertEquals(Set.of("https://spec.industrialontologies.org/ontology/supplychain/SupplyChain/",
                        "https://spec.industrialontologies.org/ontology/core/Core/",
                        "https://spec.industrialontologies.org/ontology/core/meta/AnnotationVocabulary/",
                        "https://saref.etsi.org/core/",
                        "https://saref.etsi.org/saref4bldg/",
                        "https://saref.etsi.org/saref4inma/"),witnesses.get(Sector.MANUFACTURING).keySet());
        }
    }
}
