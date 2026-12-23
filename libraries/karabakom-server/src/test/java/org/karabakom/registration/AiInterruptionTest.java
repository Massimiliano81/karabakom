// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.persistence.AiCustody;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.AiMaterial;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.registration.AiProvidersTest.*;

/** Stops a separate JVM inside real writer transactions, then checks durable state and offline recovery. */
class AiInterruptionTest {
    @TempDir Path temp;

    @ParameterizedTest
    @ValueSource(strings = {"prepare", "initialize", "credential", "activate", "update", "usage-update", "ack"})
    void restart(String op) throws Exception {
        // Both JVMs must use the same canonical root, including on Windows with 8.3 aliases.
        temp = temp.toRealPath();
        try (var fixture = new AiFixture(temp)) {
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            Tdb2KnowledgeStore.create(installation).close();
            Path args = temp.resolve("jvm.args");
            String cp = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
            Files.writeString(args, "-cp \"" + cp.replace('\\', '/') + "\"");
            var child = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "@" + args, AiInterruptionTest.class.getName(), temp.toString(), op).inheritIO().start();
            try {
                assertTrue(child.waitFor(90, TimeUnit.SECONDS));
                assertEquals(73, child.exitValue());
            } finally { child.destroyForcibly(); }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertThrows(IllegalStateException.class, store.custody()::epoch);
                if (op.equals("prepare")) {
                    // A published but unenrolled key must never be selected automatically.
                    try (var files = Files.list(fixture.keys)) {
                        assertEquals(1, files.count());
                    }
                    fixture.initialize(store);
                    store.custody().epoch();
                    return;
                }
                if (!op.equals("initialize")) store.aiWrite(raw -> {
                    assertTrue(raw.equals(readSnapshot(temp)));
                    assertFalse(raw.contains("synthetic"));
                    var state = JsonParser.parseString(raw).getAsJsonObject();
                    long sequence = state.get("sequence").getAsLong();
                    for (int i = 1; i <= sequence; i++) assertFalse(store.aiEvent(i).contains("synthetic"));
                    assertThrows(RuntimeException.class, () -> store.aiEvent(sequence + 1));
                    assertEquals(1, state.get("generation").getAsLong());
                    assertEquals(op.equals("ack") ? 8 : 7, state.get("revision").getAsLong());
                    return raw;
                });
            }
            String epoch = AiMaterial.prepare(fixture.installation);
            Path copy = fixture.escrow.resolve(epoch);
            String[] recovery = {"recover", fixture.installation.toString(), epoch, copy.toString()};
            AiMaterial.publish(copy, new byte[32]);
            assertThrows(IllegalStateException.class, () -> AiCustody.main(recovery));
            Files.write(copy, Files.readAllBytes(fixture.keys.resolve(epoch)));
            AiCustody.main(recovery);
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                assertEquals(epoch, store.custody().epoch());
                store.aiWrite(raw -> {
                    if (raw != null) {
                        var state = JsonParser.parseString(raw).getAsJsonObject();
                        assertFalse(state.has("active"));
                        assertFalse(raw.contains("envelope"));
                    }
                    return raw;
                });
            }
        }
    }

    private static String readSnapshot(Path root) {
        try { return Files.readString(root.resolve("before")); }
        catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }

    /** Child-only fixture. Halt after enrollment or after staging audit, before writer commit. */
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        String op = args[1];
        Path grants = root.resolve("grants");
        Files.writeString(grants, "custom https://ai.example/v1 test private 10.1.2.3 "
                + "0".repeat(64) + " test bearer max_tokens allow");
        System.setProperty("karabakom.ai.grants", grants.toString());
        System.setProperty("karabakom.ai.keys", root.resolve("keys").toString());
        System.setProperty("karabakom.ai.checkpoints", root.resolve("checkpoints").toString());
        Path dir = root.resolve("config-ai");
        try (var store = Tdb2KnowledgeStore.openOwned(new Installation(dir));
             var service = new AiProviders(store, root)) {
            String epoch = AiMaterial.prepare(dir);
            if (op.equals("prepare")) Runtime.getRuntime().halt(73);
            Path escrow = root.resolve("escrow").resolve(epoch);
            AiMaterial.publish(escrow, Files.readAllBytes(root.resolve("keys").resolve(epoch)));
            store.custody().initialize(epoch, escrow);
            if (op.equals("initialize")) Runtime.getRuntime().halt(73);
            String a = call(service, "create", "", 1, target("A")).getAsJsonObject("item").get("id").getAsString();
            bind(service, a, 2);
            String b = call(service, "create", "", 3, target("B")).getAsJsonObject("item").get("id").getAsString();
            bind(service, b, 4);
            store.aiWrite(raw -> {
                var state = JsonParser.parseString(raw).getAsJsonObject();
                state.getAsJsonObject("entries").entrySet().forEach(pair ->
                        pair.getValue().getAsJsonObject().addProperty("verifiedAt", 123));
                return state.toString();
            });
            call(service, "activate", a, 5, switchTo(a, 2));
            call(service, "create", "", 6, target("C"));
            var body = JsonParser.parseString(target("Changed")).getAsJsonObject();
            if (op.equals("credential")) {
                body = new JsonObject();
                body.add("grant", call(service, "credential-intent", b, 7, "{}").get("grant"));
                body.addProperty("secret", "synthetic-new");
            } else if (op.equals("activate")) {
                body = JsonParser.parseString(switchTo(b, 2)).getAsJsonObject();
                body.addProperty("oldId", a);
                body.addProperty("oldVersion", 2);
                body.addProperty("generation", 1);
            }
            if (op.equals("usage-update")) {
                body = call(service,"usage","",7,"{}").getAsJsonObject("usage");
                body.addProperty("enabled",true);
                body.addProperty("authorized",true);
                body.addProperty("scope","semantic-v2");
            }
            var checks = new AtomicInteger();
            if (op.equals("ack")) {
                assertThrows(IllegalStateException.class, () -> service.execute("update", b, 7,
                        JsonParser.parseString(target("Committed")).getAsJsonObject(), () -> {
                            if (checks.incrementAndGet() == 3) throw new IllegalStateException();
                        }));
            }
            String[] snapshot = new String[1];
            store.aiWrite(raw -> {
                snapshot[0] = raw;
                var state = JsonParser.parseString(raw).getAsJsonObject();
                assertEquals(a, state.get("active").getAsString());
                long seq = state.get("sequence").getAsLong();
                assertTrue(store.aiEvent(seq).contains("OK"));
                return raw;
            });
            Files.writeString(root.resolve("before"), snapshot[0]);
            if (op.equals("ack")) Runtime.getRuntime().halt(73);
            service.execute(op, op.equals("usage-update") ? "" : b, 7, body, () -> {
                if (checks.incrementAndGet() == 2) Runtime.getRuntime().halt(73);
            });
        }
    }
}
