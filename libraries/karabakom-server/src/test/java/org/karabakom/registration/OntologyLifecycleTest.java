// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.OntologyLifecycle;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.ExternalOntology;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.persistence.OntologyLifecycle.Action.*;

class OntologyLifecycleTest {
    @TempDir Path directory;

    private UUID install(Tdb2KnowledgeStore store,int version) throws Exception {
        var inventory = store.ontologyInventory();
        byte[] source = """
                <https://factory.example/assets> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Ontology> .
                <https://factory.example/assets> <http://www.w3.org/2002/07/owl#versionIRI> <https://factory.example/assets/%d> .
                <https://factory.example/assets#Press> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/2002/07/owl#Class> .
                <https://factory.example/assets#Press> <http://www.w3.org/2000/01/rdf-schema#label> "Mechanical press"@en .
                """.formatted(version).getBytes(StandardCharsets.UTF_8);
        var preview = ExternalOntology.inspect(inventory,directory,source,"Assets","Internal","TAGGED");
        return store.stageOntology(store.ontologyReceipts(),inventory.identity(),preview,source,true,false,() -> {}).id();
    }

    private OntologyLifecycle.Plan request(Tdb2KnowledgeStore store,OntologyLifecycle.Action action,UUID target)
            throws Exception {
        var state = store.ontologyState();
        var receipts = store.ontologyReceipts();
        var plan = store.planOntology(directory,state,receipts,"review",action,target,"Replace asset vocabulary");
        store.decideOntology(state,receipts,plan,false,() -> {});
        return plan;
    }

    @Test void switchRetainsTheOriginalEditionAndRestoresBaselineWithoutEditingSetup() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"),"""
                karabakom:
                  setup: {version: 1, max-data-triples: 250000}
                  persistence: {version: 1, type: tdb2, directory: db}
                """);
        var installation = new Installation(directory);
        var lock = installation.apply();
        UUID first, second, prior;
        String old;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            first = install(store,1);
            second = install(store,2);
            var cancelled = request(store,ACTIVATE,first);
            assertEquals(OntologyLifecycle.Outcome.CANCELLED,store.decideOntology(store.ontologyState(),
                    store.ontologyReceipts(),cancelled,true,() -> {}).outcome());
            assertNull(store.ontologyState().pending());
            request(store,ACTIVATE,first);
            assertEquals(installation.verify(),store.current().metadata().composition());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(250000, store.validationOptions().maxDataTriples());
            prior = store.currentHead();
            old = store.current().metadata().composition();
            assertTrue(store.ontologyState().active().contains(first));
            assertEquals("INVALID_TRANSITION",assertThrows(IllegalStateException.class,
                    () -> request(store,ACTIVATE,second)).getMessage());
            request(store,UPGRADE,second);
            assertTrue(store.ontologyState().retired().isEmpty());
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(old,store.snapshot(prior).metadata().composition());
            assertNotEquals(old,store.current().metadata().composition());
            assertTrue(store.ontologyState().active().contains(second));
            assertTrue(store.ontologyState().retired().contains(first));
            assertEquals("https://factory.example/assets/2",store.ontologyDocuments()
                    .find("https://factory.example/assets").orElseThrow().document().versionIris().getFirst());
            request(store,DEACTIVATE,second);
        }
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(installation.verify(),store.current().metadata().composition());
            assertTrue(store.ontologyDocuments().find("https://factory.example/assets").isEmpty());
            request(store,RETIRE,second);
            assertEquals("RETIRED_EDITION",assertThrows(IllegalStateException.class,
                    () -> request(store,ACTIVATE,first)).getMessage());
            assertEquals(2,store.ontologyReceipts().size());
            assertEquals(9,store.ontologyEvents().size());
            assertEquals(lock,installation.show());
        }
    }
}
