// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.nio.file.*;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.AiCustody;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.AiMaterial;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises a disposable populated store across actual close/open boundaries,
 * including independent marker, key and ledger failures. */
class AiCustodyTest {
    @TempDir Path temp;

    @Test void sealedRestartAndRepair() throws Exception {
        try (var fixture = new AiFixture(temp)) {
            var directory = fixture.installation;
            Files.writeString(directory.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(directory);
            installation.apply();
            Tdb2KnowledgeStore.create(installation).close();
            String envelope;
            String epoch;
            byte[] secret = "synthetic-only-token".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                var custody = store.custody();
                assertThrows(IllegalStateException.class, custody::epoch);
                fixture.initialize(store);
                epoch = custody.epoch();
                envelope = custody.encrypt("grant1", secret);
                assertNotEquals(envelope, custody.encrypt("grant1", secret));
                assertThrows(IllegalStateException.class, () -> custody.decrypt("grant2", envelope));
                byte[] damaged = Base64.getDecoder().decode(envelope);
                damaged[damaged.length - 1] ^= 1;
                assertThrows(IllegalStateException.class, () ->
                        custody.decrypt("grant1", Base64.getEncoder().encodeToString(damaged)));
            }
            Path marker = fixture.checkpoints.resolve("clean");
            byte[] snapshot = Files.readAllBytes(marker);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertFalse(Files.exists(marker));
                assertArrayEquals(secret, store.custody().decrypt("grant1", envelope));
            }
            Path key = fixture.keys.resolve(epoch);
            Files.write(key, new byte[32]);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertThrows(IllegalStateException.class, store.custody()::epoch);
            }
            Files.delete(key);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertThrows(IllegalStateException.class, store.custody()::epoch);
                assertFalse(Files.exists(key));
            }
            AiMaterial.publish(key, Files.readAllBytes(fixture.escrow.resolve(epoch)));
            Files.write(marker, snapshot);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertThrows(IllegalStateException.class, store.custody()::epoch);
            }
            Files.delete(marker);
            String next = AiMaterial.prepare(directory);
            Path copy = fixture.escrow.resolve(next);
            AiMaterial.publish(copy, Files.readAllBytes(fixture.keys.resolve(next)));
            AiCustody.main(new String[] {"recover", directory.toString(), next, copy.toString()});
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertEquals(next, store.custody().epoch());
                assertThrows(IllegalStateException.class, () -> store.custody().decrypt("grant1", envelope));
                store.custody().encrypt("grant1", secret);
                Files.write(fixture.checkpoints.resolve(next + ".ivs"), new byte[12]);
                assertThrows(IllegalStateException.class, () -> store.custody().encrypt("grant1", secret));
            }
            assertFalse(Files.exists(marker));
        }
    }

    @Test void rotateThenRecoverWithExistingActiveBinding() throws Exception {
        try (var fixture = new AiFixture(temp)) {
            var directory = fixture.installation;
            Files.writeString(directory.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(directory);
            installation.apply();
            Tdb2KnowledgeStore.create(installation).close();
            String id = java.util.UUID.randomUUID().toString();
            String binding = id + "|1|api-key|grant";
            byte[] secret = "synthetic-rotation-key".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                fixture.initialize(store);
                String envelope = store.custody().encrypt(binding, secret);
                store.aiWrite(previous -> """
                    {"revision":2,"generation":1,"active":"%1$s","activeVersion":2,
                     "entries":{"%1$s":{"id":"%1$s","version":2,"credentialVersion":1,
                     "envelope":"%2$s","grant":"grant","verifiedAt":123}}}
                    """.formatted(id, envelope));
            }
            for (String action : java.util.List.of("rotate", "recover")) {
                String epoch = AiMaterial.prepare(directory);
                Path copy = fixture.escrow.resolve(epoch);
                AiMaterial.publish(copy, Files.readAllBytes(fixture.keys.resolve(epoch)));
                AiCustody.main(new String[] {action, directory.toString(), epoch, copy.toString()});
                try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                    assertEquals(epoch, store.custody().epoch());
                    store.aiWrite(previous -> {
                        var state = com.google.gson.JsonParser.parseString(previous).getAsJsonObject();
                        var entry = state.getAsJsonObject("entries").getAsJsonObject(id);
                        if (action.equals("rotate")) {
                            assertEquals(id, state.get("active").getAsString());
                            assertArrayEquals(secret, store.custody().decrypt(binding, entry.get("envelope").getAsString()));
                        } else {
                            assertFalse(state.has("active"));
                            assertEquals(0, state.get("activeVersion").getAsInt());
                            assertFalse(entry.has("grant"));
                            assertFalse(entry.has("envelope"));
                            assertEquals(0, entry.get("verifiedAt").getAsInt());
                        }
                        return previous;
                    });
                }
            }
        }
    }
}
