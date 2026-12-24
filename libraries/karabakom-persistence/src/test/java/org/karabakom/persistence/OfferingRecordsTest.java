// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.junit.jupiter.api.Test;
import org.karabakom.persistence.RegistryJournal.*;
import static org.junit.jupiter.api.Assertions.*;

class OfferingRecordsTest {
    @Test void onlyCompleteReplacementArchivesRemovedSelector() throws Exception {
        var model = ModelFactory.createDefaultModel();
        try {
            var records = new OfferingRecords(model);
            var ids = Set.of("offer");
            String path = "[\"operations\",\"work\",\"outputSchema\",\"properties\",\"receipt\"]";
            String key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(("[\"OUTPUT\"," + path + "]").getBytes(StandardCharsets.UTF_8)));
            String keep = "{\"category\":\"CAPABILITY\",\"path\":[\"operations\",\"work\"]}";
            String full = "[" + keep + ",{\"category\":\"OUTPUT\",\"path\":" + path + "}]";
            UUID correction = UUID.randomUUID();
            for (int step = 0; step < 5; step++) {
                UUID receipt = UUID.randomUUID();
                var workflow = model.createResource("urn:test:" + receipt);
                var parent = new Qualification(UUID.randomUUID(),receipt,"packet",UUID.randomUUID(),
                        "policy","OFFERING_RESULTS","{}","time");
                String assessment = step == 1 ? null : "assessment";
                String selectors = switch (step) {
                    case 1, 3 -> "[" + keep + "]";
                    case 2 -> "[]";
                    default -> full;
                };
                var link = new OfferingLink("offer","work","rev"+step,1,assessment,false,"TRIAGE","missing");
                records.append(workflow,parent,new OfferingBatch("provider",List.of(link),Map.of(),
                        Map.of("offer","{}"),Map.of(),Map.of("offer",selectors),records.corrections(ids)));
                if (step == 0) {
                    var page = records.page(workflow,receipt,null,0);
                    var pin = new TriagePin(receipt,page.generation(),0,"offer","rev0",assessment);
                    records.correct(workflow,new Correction(correction,null,pin,"context",key,"concept",
                            "edition","issuer","client","subject","reason","time",UUID.randomUUID(),false));
                }
                if (step < 3) {
                    assertEquals(correction,records.corrections(ids).get(RegistryJournal.correctionKey("offer",key)).id());
                } else {
                    assertTrue(records.corrections(ids).isEmpty());
                    var archive = model.listStatements(null,model.createProperty(Tdb2KnowledgeStore.INTERNAL
                            + "archivedCorrection"),(org.apache.jena.rdf.model.RDFNode)null).toList();
                    assertEquals(1,archive.size());
                    var row = archive.getFirst().getResource();
                    assertTrue(row.getURI().endsWith(correction.toString()));
                    if (step == 3) assertTrue(row.hasProperty(model.createProperty(Tdb2KnowledgeStore.INTERNAL
                            + "removedBy"),receipt.toString()));
                }
            }
        } finally {
            model.close();
        }
    }
}
