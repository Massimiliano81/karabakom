// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.ConcurrentModificationException;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises actual private TDB2 state, installation custody and competing administrators without egress. */
class AiProvidersTest {
    @TempDir Path temp;
    private static final String SECRET = "synthetic-interface-key";
    @Test void optionalAssistance() throws Exception {
        String property = "karabakom.ai.grants";
        String prior = System.getProperty(property);
        try (var fixture = new AiFixture(temp)) {
            var grants = temp.resolve("grants");
            String row = "custom https://ai.example/v1 test private 10.1.2.3 "
                    + "0".repeat(64) + " test bearer max_tokens allow";
            Files.writeString(grants,row);
            System.setProperty(property,grants.toString());
            var yaml = fixture.installation.resolve("karabakom.yaml");
            var key = new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048).keyID("test")
                    .algorithm(com.nimbusds.jose.JWSAlgorithm.RS256)
                    .keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE).generate();
            Files.writeString(fixture.installation.resolve("keys.json"),
                    new com.nimbusds.jose.jwk.JWKSet(key.toPublicJWK()).toString());
            Files.writeString(yaml, """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                      security:
                        version: 1
                        authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                        authorization:
                          providers:
                            example: {principal: example, enabled: true, permissions: ['registration:submit','registration:read'], allowed-resource-namespaces: ['urn:fixture:example:']}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            Tdb2KnowledgeStore.create(installation).close();
            var security = org.karabakom.security.ResourceServer.open(yaml);
            JsonObject usage;
            try (var store = Tdb2KnowledgeStore.openOwned(installation);
                 var service = new AiProviders(store,temp)) {
                fixture.initialize(store);
                var registry = org.karabakom.registry.SemanticRegistry.fromStorage(security,store,java.util.Map.of());
                new AiProvidersHttp(service,System::nanoTime).attach(registry);
                var fresh = call(service,"usage","",0,"{}");
                assertFalse(fresh.get("effective").getAsBoolean());
                usage = fresh.getAsJsonObject("usage");
                assertFalse(usage.get("enabled").getAsBoolean());
                String id = call(service,"create","",1,target("A")).getAsJsonObject("item").get("id").getAsString();
                bind(service,id,2);
                // Synthetic verification evidence. No connection or registration in this test.
                store.aiWrite(raw -> {
                    var state = JsonParser.parseString(raw).getAsJsonObject();
                    state.getAsJsonObject("entries").getAsJsonObject(id)
                            .addProperty("verifiedAt",java.time.Instant.now().getEpochSecond());
                    return state.toString();
                });
                call(service,"activate",id,3,switchTo(id,2));
                usage.addProperty("enabled",true);
                usage.addProperty("authorized",true);
                usage.addProperty("scope","semantic-v2");
                assertFalse(call(service,"usage-update","",4,usage.toString()).get("effective").getAsBoolean());
                // Only the isolated fixture attaches directly. A locked draft cannot start a worker.
                service.attach(registry);
                var draft = call(service,"usage","",0,"{}");
                assertFalse(draft.get("effective").getAsBoolean());
                assertFalse(draft.getAsJsonObject("usage").get("authorized").getAsBoolean());
                var saved = call(service,"usage-update","",draft.get("revision").getAsLong(),usage.toString());
                assertTrue(saved.get("effective").getAsBoolean());
                var stale = service.binding().orElseThrow();
                usage.addProperty("enabled",false);
                var off = call(service,"usage-update","",saved.get("revision").getAsLong(),usage.toString());
                assertFalse(off.get("effective").getAsBoolean());
                assertThrows(SecurityException.class,stale.fence()::run);
                usage.addProperty("enabled",true);
                assertTrue(call(service,"usage-update","",off.get("revision").getAsLong(),usage.toString())
                        .get("effective").getAsBoolean());
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation);
                 var service = new AiProviders(store,temp)) {
                service.attach(org.karabakom.registry.SemanticRegistry.fromStorage(security,store,java.util.Map.of()));
                assertTrue(call(service,"usage","",0,"{}").get("effective").getAsBoolean());
                var stale = service.binding().orElseThrow();
                Files.delete(grants);
                assertThrows(SecurityException.class,stale.fence()::run);
                var denied = call(service,"usage","",0,"{}");
                assertFalse(denied.get("effective").getAsBoolean());
                assertFalse(denied.getAsJsonObject("usage").get("authorized").getAsBoolean());
                Files.writeString(grants,row);
                assertTrue(service.binding().isEmpty());
            }
        } finally {
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property,prior);
        }
    }


    static JsonObject call(AiProviders service, String op, String id, long revision, String body) {
        return service.execute(op, id, revision, JsonParser.parseString(body).getAsJsonObject(), () -> {});
    }

    static String target(String name) {
        return """
                {"name":"%s","preset":"custom","endpoint":"https://ai.example/v1","model":"test","zone":"private"}
                """.formatted(name);
    }

    static void bind(AiProviders service, String id, long revision) {
        var intent = call(service, "credential-intent", id, revision, "{}");
        var result = call(service, "credential", id, revision,
                "{\"grant\":" + intent.get("grant") + ",\"secret\":\"" + SECRET + revision + "\"}");
        assertFalse(result.toString().contains(SECRET));
    }

    static String switchTo(String id, long version) {
        return """
                {"oldId":"","oldVersion":0,"newId":"%s","newVersion":%d,"generation":0}
                """.formatted(id, version);
    }

    private static boolean compete(AiProviders service, String id, long version) {
        try {
            call(service, "activate", id, 6, switchTo(id, version));
            return true;
        } catch (ConcurrentModificationException expected) { return false; }
    }

    @Test void usageUpgradeAndConcurrentReplacement() throws Exception {
        try (var fixture = new AiFixture(temp)) {
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
                // Older populated state has no usage member. Keep its noninitial revision.
                store.aiWrite(raw -> "{\"revision\":11,\"entries\":{}}");
            }
            JsonObject winner;
            try (var store = Tdb2KnowledgeStore.openOwned(installation);
                 var service = new AiProviders(store,temp);
                 var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                var policy = call(service,"usage","",0,"{}").getAsJsonObject("usage");
                assertFalse(policy.get("enabled").getAsBoolean());
                assertFalse(policy.get("authorized").getAsBoolean());
                assertEquals(2,policy.get("concurrency").getAsInt());
                assertEquals(50,policy.get("queueCapacity").getAsInt());
                assertEquals("",policy.get("scope").getAsString());
                assertEquals("0.95",policy.get("confidenceThreshold").getAsString());
                for (String invalid : java.util.List.of("null","-0.01","0","0.94999999999999999999","1.01","\"95%\"","\"0.95\"","true")) {
                    var bad = policy.deepCopy();
                    bad.add("confidenceThreshold",com.google.gson.JsonParser.parseString(invalid));
                    assertThrows(IllegalArgumentException.class,() -> call(service,"usage-update","",11,bad.toString()));
                }
                policy.addProperty("confidenceThreshold",new java.math.BigDecimal("0.98"));
                var legacy = policy.deepCopy();
                legacy.remove("scope");
                legacy.addProperty("disclosures","a".repeat(64));
                legacy.addProperty("authorized",true);
                assertThrows(IllegalArgumentException.class,() ->
                        call(service,"usage-update","",11,legacy.toString()));
                var grant = policy.deepCopy();
                grant.addProperty("authorized",true);
                for (String invalid : java.util.List.of("","*","semantic-v1","semantic-v3","a".repeat(64))) {
                    grant.addProperty("scope",invalid);
                    assertThrows(IllegalArgumentException.class,() ->
                            call(service,"usage-update","",11,grant.toString()));
                }
                grant.addProperty("scope","semantic-v2");
                assertThrows(IllegalStateException.class,() ->
                        call(service,"usage-update","",11,grant.toString()));
                for (String invalid : java.util.List.of("adaptive","passes","tokens","shortlist","concurrency",
                        "seconds","queueCapacity","retries","strategy","enabled")) {
                    var value = policy.deepCopy();
                    value.addProperty(invalid,invalid.equals("retries") ? 3 : 0);
                    assertThrows(IllegalArgumentException.class,() ->
                            call(service,"usage-update","",11,value.toString()));
                }
                var adaptive = policy.deepCopy();
                adaptive.addProperty("adaptive",true);
                adaptive.addProperty("passes",2);
                assertThrows(IllegalArgumentException.class,() ->
                        call(service,"usage-update","",11,adaptive.toString()));
                var gate = new CyclicBarrier(2);
                var edits = new java.util.ArrayList<Future<JsonObject>>();
                for (int limit : new int[]{3,6}) edits.add(pool.submit(() -> {
                    var proposed = policy.deepCopy();
                    proposed.addProperty("shortlist",limit);
                    gate.await(10,TimeUnit.SECONDS);
                    try { return call(service,"usage-update","",11,proposed.toString()); }
                    catch (ConcurrentModificationException stale) { return null; }
                }));
                var first = edits.getFirst().get();
                var second = edits.getLast().get();
                assertNotEquals(first == null,second == null);
                winner = first == null ? second : first;
                assertFalse(winner.get("adaptiveAvailable").getAsBoolean());
                assertEquals("B",winner.get("strategy").getAsString());
                assertEquals(12,winner.get("revision").getAsLong());
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation);
                 var service = new AiProviders(store,temp)) {
                assertEquals(winner,call(service,"usage","",0,"{}"));
                assertTrue(service.binding().isEmpty());
            }
        }
    }

    @Test void anonymousWithoutCustody() throws Exception {
        String property = "karabakom.ai.grants";
        String prior = System.getProperty(property);
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var substitute = new java.util.concurrent.atomic.AtomicBoolean();
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readNBytes(1024);
                byte[] reply = """
                        {"model":"operator/alias","usage":{"prompt_tokens":26,"completion_tokens":2},
                         "choices":[{"message":{"content":"OK"}}]}
                        """.replace("operator/alias", substitute.get() ? "other" : "operator/alias")
                        .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, reply.length);
                exchange.getResponseBody().write(reply);
            }
        });
        server.start();
        try (var fixture = new AiFixture(temp)) {
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                 var service = new AiProviders(store, temp)) {
                String base = "http://localhost:" + server.getAddress().getPort() + "/v1";
                String body = """
                        {"name":"Fixture","preset":"custom","endpoint":"%s","model":"test","zone":"local",
                         "authentication":"none","allowInsecureHttp":true}
                        """.formatted(base);
                Path file = temp.resolve("grants");
                System.setProperty(property, file.toString());
                String row = "custom " + base + " test local 127.0.0.1 - test none max_tokens allow=operator/alias";
                assertThrows(AiProviders.Validation.class, () -> call(service, "create", "", 1, body));
                Files.writeString(file, row.replace("127.0.0.1", "10.1.1.1"));
                assertThrows(AiProviders.Validation.class, () -> call(service, "create", "", 1, body));
                Files.writeString(file, row);
                for (String invalid : java.util.List.of(body.replace("true", "false"), body.replace("none", "credential"),
                        body.replace("\"local\"", "\"public\""), body.replace("custom", "openai")))
                    assertThrows(AiProviders.Validation.class, () -> call(service, "create", "", 1, invalid));
                assertThrows(SecurityException.class, () -> service.execute("create", "", 1,
                        JsonParser.parseString(body).getAsJsonObject(), () -> { throw new SecurityException(); }));
                var item = call(service, "create", "", 1, body).getAsJsonObject("item");
                String id = item.get("id").getAsString();
                assertTrue(item.get("allowInsecureHttp").getAsBoolean());
                assertFalse(item.get("credentialPresent").getAsBoolean());
                assertThrows(IllegalStateException.class, () -> call(service, "credential-intent", id, 2, "{}"));
                String request = """
                        {"requestId":"%s","confirm":true}
                        """.formatted(java.util.UUID.randomUUID());
                assertEquals("OK", call(service, "inference", id, 2, request).get("outcome").getAsString());
                assertThrows(IllegalStateException.class, () -> call(service, "activate", id, 3, switchTo(id, 1)));
                var history = call(service, "audit", "", 3, "{}").toString();
                assertTrue(history.contains("RESERVED"));
                assertTrue(history.contains("operator/alias"));
                assertTrue(history.contains("\"inputTokens\":26"));
                assertTrue(history.contains("\"outputTokens\":2"));
                for (int i = 1; i < 9; i++) {
                    String next = request.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString());
                    assertEquals("OK", call(service, "inference", id, 3, next).get("outcome").getAsString());
                }
                substitute.set(true);
                String retry = request.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString());
                assertEquals("PROTOCOL", call(service, "inference", id, 3, retry).get("outcome").getAsString());
                assertFalse(call(service, "get", id, 4, "{}").getAsJsonObject("item").get("verified").getAsBoolean());
                String excess = request.replaceFirst("[0-9a-f-]{36}", java.util.UUID.randomUUID().toString());
                assertThrows(IllegalStateException.class, () -> call(service, "inference", id, 4, excess));
                Files.writeString(file, row.replace(" allow=operator/alias", " deny"));
                var blocked = call(service, "get", id, 4, "{}").getAsJsonObject("item");
                assertTrue(blocked.get("policyBlocked").getAsBoolean());
                assertFalse(blocked.get("allowInsecureHttp").getAsBoolean());
                Files.writeString(file, row);
                assertThrows(IllegalStateException.class, () -> call(service, "inference", id, 5, request));
            }
        } finally {
            server.stop(0);
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property, prior);
        }
    }

    @Test void auditUnavailable() throws Exception {
        try (var fixture = new AiFixture(temp)) {
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                 var service = new AiProviders(store, temp)) {
                var bedrock = call(service, "create", "", 1, target("A").replace("custom", "bedrock")
                        .replace("ai.example/v1", "bedrock-runtime.us-east-1.amazonaws.com")
                        .replace("private", "public")).getAsJsonObject("item");
                assertFalse(bedrock.get("implemented").getAsBoolean());
                String id = bedrock.get("id").getAsString();
                for (String op : java.util.List.of("credential-intent", "credential", "inference"))
                    assertThrows(IllegalStateException.class, () -> call(service, op, id, 2, "{}"));
                assertThrows(IllegalStateException.class, () -> call(service, "activate", id, 2, switchTo(id, 1)));
                for (int sequence : new int[]{0, 7}) {
                    store.aiWrite(raw -> {
                        var state = JsonParser.parseString(raw).getAsJsonObject();
                        state.addProperty("sequence", sequence);
                        return state.toString();
                    });
                    var failure = assertThrows(IllegalStateException.class, () ->
                            call(service, "create", "", 2, target("B")));
                    assertEquals("AI_SEQUENCE", failure.getMessage());
                }
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                store.aiWrite(raw -> {
                    var state = JsonParser.parseString(raw).getAsJsonObject();
                    assertEquals(2, state.get("revision").getAsLong());
                    assertEquals(1, state.getAsJsonObject("entries").size());
                    assertTrue(store.aiEvent(1).contains("OK"));
                    for (int i = 2; i <= 5; i++) assertTrue(store.aiEvent(i).contains("REJECTED"));
                    assertThrows(RuntimeException.class, () -> store.aiEvent(6));
                    return raw;
                });
            }
        }
    }

    @Test void lifecycle() throws Exception {
        String before = System.getProperty("karabakom.ai.grants");
        try (var fixture = new AiFixture(temp)) {
            Path grant = temp.resolve("grants");
            Files.writeString(grant, "custom https://ai.example/v1 test private 10.1.2.3 "
                    + "0".repeat(64) + " test bearer max_tokens allow");
            System.setProperty("karabakom.ai.grants", grant.toString());
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            String winner, loser;
            try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                 var service = new AiProviders(store, temp)) {
                fixture.initialize(store);
                assertTrue(call(service, "list", "", 0, "{}").get("active").isJsonNull());
                String a = call(service, "create", "", 1, target("A")).getAsJsonObject("item").get("id").getAsString();
                bind(service, a, 2);
                // Invalidate the actor after encryption but before commit. The wrap IV stays spent.
                Path ledger = fixture.checkpoints.resolve(store.custody().epoch() + ".ivs");
                long allocated = Files.size(ledger);
                var aborted = new JsonObject();
                aborted.addProperty("secret", "synthetic-aborted");
                aborted.add("grant", call(service, "credential-intent", a, 3, "{}").get("grant"));
                var checks = new java.util.concurrent.atomic.AtomicInteger();
                assertThrows(SecurityException.class, () -> service.execute("credential", a, 3, aborted, () -> {
                    if (checks.incrementAndGet() > 1) throw new SecurityException();
                }));
                assertEquals(allocated + 12, Files.size(ledger));
                assertEquals(3, call(service, "get", a, 0, "{}").get("revision").getAsLong());
                bind(service, a, 3);
                var copy = call(service, "duplicate", a, 4, "{\"name\":\"B\"}").getAsJsonObject("item");
                assertFalse(copy.get("credentialPresent").getAsBoolean());
                String b = copy.get("id").getAsString();
                assertThrows(IllegalStateException.class, () -> call(service, "activate", b, 5, switchTo(b, 1)));
                bind(service, b, 5);
                assertThrows(IllegalStateException.class, () -> call(service, "activate", b, 6, switchTo(b, 2)));
                // Supply the evidence fixture locally. AiTlsTest exercises acquisition over TLS.
                store.aiWrite(raw -> {
                    var state = JsonParser.parseString(raw).getAsJsonObject();
                    state.getAsJsonObject("entries").entrySet().forEach(pair ->
                            pair.getValue().getAsJsonObject().addProperty("verifiedAt", java.time.Instant.now().getEpochSecond()));
                    return state.toString();
                });
                try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                    var first = pool.submit(() -> compete(service, a, 3));
                    var second = pool.submit(() -> compete(service, b, 2));
                    assertNotEquals(first.get(), second.get());
                    winner = first.get() ? a : b;
                    loser = first.get() ? b : a;
                }
                var usage = new org.karabakom.registry.SemanticClassification.Policy(true,true,false,1,10,30,512,1);
                var denied = new org.karabakom.registry.SemanticClassification.Policy(true,false,false,1,10,30,512,1);
                assertTrue(service.semanticTarget(denied,() -> fail()).isEmpty());
                assertThrows(SecurityException.class,() -> service.semanticTarget(usage,() -> { throw new SecurityException(); }));
                var active = service.semanticTarget(usage,() -> {}).orElseThrow();
                assertEquals(winner,active.id().toString());
                assertEquals("test",active.model());
                assertThrows(IllegalStateException.class, () -> call(service, "delete", winner, 7, "{}"));
                assertThrows(ConcurrentModificationException.class, () -> call(service, "activate", loser, 7, switchTo(loser, 1)));
                call(service, "update", loser, 7, target("C").replace("ai.example", "other.example"));
                assertFalse(call(service, "get", loser, 0, "{}").getAsJsonObject("item").get("credentialPresent").getAsBoolean());
                store.aiWrite(raw -> {
                    assertFalse(raw.contains(SECRET));
                    return raw;
                });
            }
            try (var store = Tdb2KnowledgeStore.openOwned(installation);
                 var service = new AiProviders(store, temp)) {
                store.custody().epoch();
                assertEquals(winner, call(service, "list", "", 0, "{}").get("active").getAsString());
                // Force the active revocation audit append to collide. Neither the active
                // reference nor the ciphertext may change. Repair only the injected fault.
                var snapshots = new String[2];
                store.aiWrite(raw -> {
                    snapshots[0] = raw;
                    var state = JsonParser.parseString(raw).getAsJsonObject();
                    state.addProperty("sequence", 0);
                    return snapshots[1] = state.toString();
                });
                var conflict = assertThrows(IllegalStateException.class, () -> call(service, "revoke", winner, 8, "{}"));
                assertEquals("AI_SEQUENCE", conflict.getMessage());
                store.aiWrite(raw -> {
                    assertTrue(raw.equals(snapshots[1]));
                    return snapshots[0];
                });
                assertTrue(call(service, "revoke", winner, 8, "{}").get("active").isJsonNull());
                bind(service, winner, 9);
                String original = Files.readString(grant);
                Files.writeString(grant, "");
                assertThrows(ConcurrentModificationException.class, () ->
                        call(service, "credential-intent", winner, 10, "{}"));
                Files.writeString(grant, original);
                assertTrue(call(service, "get", winner, 0, "{}").getAsJsonObject("item").get("policyBlocked").getAsBoolean());
                call(service, "delete", winner, 11, "{}");
                call(service, "delete", loser, 12, "{}");
                String race = call(service, "create", "", 13, target("Race"))
                        .getAsJsonObject("item").get("id").getAsString();
                bind(service, race, 14);
                try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                    var results = pool.invokeAll(java.util.stream.IntStream.range(0, 3)
                            .mapToObj(index -> (Callable<Boolean>) () -> {
                                try {
                                    if (index == 2) call(service, "revoke", race, 15, "{}");
                                    else bind(service, race, 15);
                                    return true;
                                } catch (ConcurrentModificationException stale) { return false; }
                            }).toList());
                    int committed = 0;
                    for (var result : results) if (result.get()) committed++;
                    assertEquals(1, committed);
                }
                assertEquals(16, call(service, "get", race, 0, "{}").get("revision").getAsLong());
                var audit = call(service, "audit", "", 0, "{\"limit\":100}");
                assertFalse(audit.toString().contains(SECRET));
                assertTrue(audit.toString().contains("revoke"));
                assertEquals(2, call(service, "audit", "", 0, "{\"offset\":1,\"limit\":1}")
                        .getAsJsonArray("items").get(0).getAsJsonObject().get("sequence").getAsInt());
            }
        } finally {
            if (before == null) System.clearProperty("karabakom.ai.grants");
            else System.setProperty("karabakom.ai.grants", before);
        }
    }
}
