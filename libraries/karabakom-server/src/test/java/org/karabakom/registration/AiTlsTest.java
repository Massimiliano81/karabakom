// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.*;
import com.google.gson.JsonObject;
import static org.karabakom.registry.SyntheticProjection.request;
import org.karabakom.setup.Installation;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises actual PKIX, hostname verification, dispatch fencing and socket cancellation on a disposable LAN fixture. */
final class AiTlsTest {
    private record Configured(String id, JsonObject state, JsonObject defaults, JsonObject probe) {}

    private static Configured configure(AiProviders providers, String base, String pin, Runnable admin) {
        var prior = providers.execute("usage", "", -1, new JsonObject(), admin);
        var previous = prior.getAsJsonObject("activeItem");
        var create = new JsonObject();
        create.addProperty("name", previous == null ? "Fenced test" : "Replacement");
        create.addProperty("preset", "custom");
        create.addProperty("endpoint", base);
        create.addProperty("model", "test");
        create.addProperty("zone", "private");
        if (pin == null) {
            create.addProperty("authentication", "none");
            if (base.startsWith("http://")) {
                long revision = prior.get("revision").getAsLong();
                assertThrows(AiProviders.Validation.class, () ->
                        providers.execute("create", "", revision, create, admin));
                create.addProperty("allowInsecureHttp", true);
            }
        }
        var created = providers.execute("create", "", prior.get("revision").getAsLong(), create, admin);
        String id = created.getAsJsonObject("item").get("id").getAsString();
        var credential = new JsonObject();
        credential.addProperty("secret", "synthetic");
        credential.addProperty("grant", pin);
        var saved = pin == null ? created : providers.execute("credential", id, created.get("revision").getAsLong(), credential, admin);
        long savedRevision = saved.get("revision").getAsLong();
        var probe = new JsonObject();
        probe.addProperty("requestId", UUID.randomUUID().toString());
        probe.addProperty("confirm", true);
        var evidence = providers.execute("inference", id, savedRevision, probe, admin);
        assertEquals("OK", evidence.get("outcome").getAsString());
        long tested = evidence.get("revision").getAsLong();
        assertEquals(savedRevision + 1, tested);
        assertThrows(IllegalStateException.class, () ->
                providers.execute("inference", id, tested, probe, admin));
        var activate = new JsonObject();
        activate.add("generation", prior.get("generation"));
        activate.addProperty("oldId", previous == null ? "" : previous.get("id").getAsString());
        activate.addProperty("oldVersion", previous == null ? 0 : previous.get("version").getAsLong());
        activate.addProperty("newId", id);
        activate.addProperty("newVersion", pin == null ? 1 : 2);
        var state = providers.execute("activate", id, tested, activate, admin);
        assertEquals(id, state.get("active").getAsString());
        var defaults = providers.execute("usage","",-1,new JsonObject(),admin).getAsJsonObject("usage");
        assertFalse(defaults.get("authorized").getAsBoolean());
        assertEquals("", defaults.get("scope").getAsString());
        assertTrue(providers.binding().isEmpty());
        defaults.addProperty("scope","semantic-v2");
        defaults.addProperty("enabled",true);
        defaults.addProperty("authorized",true);
        defaults.addProperty("tokens",512);
        defaults.addProperty("seconds",10);
        long initial = state.get("revision").getAsLong();
        state = providers.execute("usage-update","",initial,defaults,admin);
        assertFalse(state.get("effective").getAsBoolean());
        assertThrows(java.util.ConcurrentModificationException.class,() ->
                providers.execute("usage-update","",initial,defaults,admin));
        return new Configured(id,state,defaults,probe);
    }

    @Test void privateAnonymous(@TempDir Path temp) throws Exception {
        var address = NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(ip -> ip instanceof Inet4Address && ip.isSiteLocalAddress()).findFirst().orElseThrow();
        var server = HttpServer.create(new InetSocketAddress(address, 0), 0);
        String authority = "ai.example:" + server.getAddress().getPort();
        String base = "http://" + authority + "/v1";
        var bodies = new ConcurrentLinkedQueue<String>();
        var status = new java.util.concurrent.atomic.AtomicInteger(200);
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                var headers = exchange.getRequestHeaders();
                if (!authority.equals(headers.getFirst("Host")) || !exchange.getRequestMethod().equals("POST")
                        || !headers.keySet().stream().allMatch(name -> Set.of("host","connection","accept",
                                "content-type","content-length").contains(name.toLowerCase(Locale.ROOT)))) {
                    exchange.sendResponseHeaders(403,-1);
                    return;
                }
                String body = new String(exchange.getRequestBody().readNBytes(65536),US_ASCII);
                bodies.add(body);
                byte[] reply = (body.contains("Return exactly OK") ? """
                        {"choices":[{"message":{"content":"OK"}}]}
                        """ : """
                        {"model":"test","usage":{"prompt_tokens":42,"completion_tokens":12},
                        "choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"[]"}}]}
                        """).getBytes(US_ASCII);
                exchange.getResponseHeaders().set("Content-Type","application/json");
                if (status.get() == 302) exchange.getResponseHeaders().set("Location",base + "/chat/completions");
                exchange.sendResponseHeaders(status.get(),reply.length);
                exchange.getResponseBody().write(reply);
            }
        });
        String property = "karabakom.ai.grants";
        String prior = System.getProperty(property);
        server.start();
        try (var fixture = new AiFixture(temp)) {
            var file = temp.resolve("grants");
            String row = "custom " + base + " test private " + address.getHostAddress()
                    + " - test none max_tokens allow";
            System.setProperty(property,file.toString());
            for (String invalid : List.of(row.replace("none","bearer"),row.replace(address.getHostAddress(),
                    "dns:10.0.0.0/16") + " semantic-v2",row.replace("ai.example","other.example"))) {
                Files.writeString(file,invalid);
                assertThrows(IllegalArgumentException.class,() -> AiGrant.read("custom",base,"test","private"));
            }
            Files.writeString(file,row);
            assertFalse(AiGrant.read("custom",base,"test","private").permitsSemantic());
            Files.writeString(file,row + " semantic-v2");
            String pin = AiTransport.binding("custom",base,"test","private");
            assertEquals("POLICY",new AiTransport().run("inference","custom",base,"test","private",
                    pin,new byte[]{65},() -> true).outcome());
            assertTrue(bodies.isEmpty());
            Files.writeString(fixture.installation.resolve("karabakom.yaml"), """
                    karabakom:
                      setup: {version: 1}
                      persistence: {version: 1, type: tdb2, directory: db}
                    """);
            var installation = new Installation(fixture.installation);
            installation.apply();
            Tdb2KnowledgeStore.create(installation).close();
            try (var owner = Tdb2KnowledgeStore.openOwned(installation);
                 var providers = new AiProviders(owner,fixture.installation)) {
                configure(providers,base,null,() -> {});
                assertTrue(bodies.remove().contains("Return exactly OK"));
                assertTrue(bodies.isEmpty());
            }
            try (var owner = Tdb2KnowledgeStore.openOwned(installation);
                 var providers = new AiProviders(owner,fixture.installation)) {
                var binding = providers.binding().orElseThrow();
                assertEquals("[]",binding.inference().classify(request("collection-field")).json());
                String body = bodies.remove();
                assertTrue(body.contains("collection-field") && body.contains("t0c0"));
                assertTrue(body.contains("\"enable_thinking\":false"));
                assertFalse(body.contains("Bearer") || body.contains("urn:"));
                status.set(302);
                assertThrows(IllegalStateException.class,() ->
                        binding.inference().classify(request("collection-field")));
                assertEquals(1,bodies.size());
                Files.writeString(file,row);
                assertThrows(SecurityException.class,binding.fence()::run);
                var state = providers.execute("usage","",-1,new JsonObject(),() -> {});
                assertFalse(state.getAsJsonObject("usage").get("authorized").getAsBoolean());
                Files.writeString(file,row + " semantic-v2");
                assertTrue(providers.binding().isEmpty());
            }
        } finally {
            server.stop(0);
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property,prior);
        }
    }

    @Test void privateGateway(@TempDir Path temp) throws Exception {
        var address = NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(ip -> ip instanceof Inet4Address && ip.isSiteLocalAddress()).findFirst().orElse(null);
        Assumptions.assumeTrue(address != null, "Needs a local private interface");
        var store = temp.resolve("server.p12");
        String password = "disposable-test-only";
        assertEquals(0, new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "server", "-storetype", "PKCS12", "-keystore", store.toString(),
                "-storepass", password, "-keypass", password, "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=ai.example", "-ext", "SAN=dns:ai.example", "-ext", "bc=ca:true", "-validity", "1")
                .redirectErrorStream(true).redirectOutput(temp.resolve("keytool.log").toFile()).start().waitFor());
        var keys = KeyStore.getInstance(store.toFile(), password.toCharArray());
        byte[] cert = keys.getCertificate("server").getEncoded();
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert));
        Files.write(temp.resolve(hash + ".pem"), cert);
        var manager = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        manager.init(keys, password.toCharArray());
        var client = temp.resolve("client.p12");
        assertEquals(0, new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "client", "-storetype", "PKCS12", "-keystore", client.toString(),
                "-storepass", password, "-keypass", password, "-keyalg", "RSA", "-keysize", "2048",
                "-dname", "CN=fixture-client", "-ext", "EKU=clientAuth", "-validity", "1")
                .redirectErrorStream(true).redirectOutput(temp.resolve("client.log").toFile()).start().waitFor());
        var clientKeys = KeyStore.getInstance(client.toFile(), password.toCharArray());
        String identity = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(client)));
        Files.move(client, temp.resolve(identity + ".p12"));
        var roots = KeyStore.getInstance("PKCS12");
        roots.load(null, null);
        roots.setCertificateEntry("client", clientKeys.getCertificate("client"));
        var trust = TrustManagerFactory.getInstance("PKIX");
        trust.init(roots);
        var context = SSLContext.getInstance("TLS");
        context.init(manager.getKeyManagers(), trust.getTrustManagers(), null);
        var server = HttpsServer.create(new InetSocketAddress(address, 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(context) {
            @Override public void configure(HttpsParameters parameters) {
                var options = context.getDefaultSSLParameters();
                options.setWantClientAuth(true);
                parameters.setSSLParameters(options);
            }
        });
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var timeout = new CountDownLatch(1);
        var first = new java.util.concurrent.atomic.AtomicBoolean(true);
        var blocked = List.of(new CountDownLatch(1),new CountDownLatch(1));
        var resume = List.of(new CountDownLatch(1),new CountDownLatch(1));
        var slowIndex = new java.util.concurrent.atomic.AtomicInteger();
        var recorded = new ConcurrentLinkedQueue<String>();
        var classifications = new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/v1/", exchange -> {
            try (exchange) {
                String body = new String(exchange.getRequestBody().readNBytes(65536), US_ASCII);
                if (!body.contains("Return exactly OK")) recorded.add(body);
                boolean registration = body.contains("CAPABILITY") && body.contains("t0c0");
                boolean semantic = registration || body.contains("collection-field");
                if (!(semantic || body.contains("Return exactly OK")) || !Objects.equals(
                        exchange.getRequestURI().getPath().startsWith("/v1/anonymous/") ? null : "Bearer synthetic",
                        exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401, -1);
                    return;
                }
                byte[] reply = "{\"choices\":[{\"message\":{\"content\":\"OK\"}}]}".getBytes(US_ASCII);
                if (semantic) reply = """
                        {"model":"test","usage":{"prompt_tokens":42,"completion_tokens":12},
                        "choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"[]"}}]}
                        """.getBytes(US_ASCII);
                if (body.contains("collection-field-slow")) {
                    int index = slowIndex.getAndIncrement();
                    blocked.get(index).countDown();
                    try { resume.get(index).await(10,TimeUnit.SECONDS); }
                    catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                }
                if (registration) {
                    classifications.incrementAndGet();
                    String choice = new com.google.gson.Gson().toJson(List.of(Map.of("target","t0","candidate","t0c0",
                            "outcome","MATCH","confidence",0.99,"explanation","Schedules work.")));
                    reply = new com.google.gson.Gson().toJson(Map.of("model","test","usage",Map.of(
                            "prompt_tokens",42,"completion_tokens",12),"choices",List.of(Map.of("finish_reason","stop",
                            "message",Map.of("role","assistant","content",choice))))).getBytes(US_ASCII);
                }
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, reply.length);
                exchange.getResponseBody().write(reply);
            }
        });
        server.createContext("/v1/models", exchange -> {
            try (exchange) {
                if (first.getAndSet(false)) {
                    try { timeout.await(18, TimeUnit.SECONDS); }
                    catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                    return;
                }
                entered.countDown();
                try { release.await(15, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }
        });
        String property = "karabakom.ai.grants";
        String prior = System.getProperty(property);
        server.setExecutor(command -> Thread.startVirtualThread(command));
        server.start();
        try {
            String base = "https://ai.example:" + server.getAddress().getPort() + "/v1";
            String wrong = base.replace("ai.example", "other.example");
            Path grants = temp.resolve("grants");
            String row = "custom " + base + " test private " + address.getHostAddress()
                    + " " + hash + " test bearer max_tokens allow\n";
            Files.writeString(grants, row + row.replace(base, wrong));
            System.setProperty(property, grants.toString());
            byte[] secret = "synthetic".getBytes(US_ASCII);
            String pin = AiTransport.binding("custom", base, "test", "private");
            assertEquals("TLS", new AiTransport().run("inference", "custom", wrong, "test", "private",
                    AiTransport.binding("custom", wrong, "test", "private"), secret, () -> true).outcome());
            var checks = new java.util.concurrent.atomic.AtomicInteger();
            assertEquals("STALE", new AiTransport().run("inference", "custom", base, "test", "private",
                    pin, secret, () -> checks.incrementAndGet() == 1).outcome());
            assertEquals("OK", new AiTransport().run("inference", "custom", base, "test", "private",
                    pin, secret, () -> true).outcome());
            String anonymous = base + "/anonymous";
            Files.writeString(grants,row.replace(base,anonymous).replace("bearer","none").strip() + " semantic-v2");
            assertEquals("[]",new AiTransport().classify(request("collection-field"),"custom",anonymous,
                    "test","private",AiTransport.binding("custom",anonymous,"test","private"),
                    new byte[0],() -> true).json());
            assertTrue(recorded.remove().contains("collection-field"));
            String dynamic = row.replace(" " + address.getHostAddress() + " ",
                    " dns:" + address.getHostAddress() + "/32 ");
            Files.writeString(grants, dynamic);
            String dnsPin = AiTransport.binding("custom", base, "test", "private");
            assertNotEquals(pin, dnsPin);
            var resolutions = new java.util.concurrent.atomic.AtomicInteger();
            AiDestination.Resolver resolver = host -> {
                assertEquals("ai.example", host);
                return resolutions.incrementAndGet() == 1 ? new InetAddress[]{address}
                        : new InetAddress[]{address, InetAddress.ofLiteral("169.254.169.254")};
            };
            assertEquals("OK", new AiTransport(resolver).run("inference", "custom", base, "test", "private",
                    dnsPin, secret, () -> true).outcome());
            assertEquals("POLICY", new AiTransport(resolver).run("inference", "custom", base, "test", "private",
                    dnsPin, secret, () -> true).outcome());
            assertEquals(2, resolutions.get());
            Files.writeString(grants, row.strip() + " " + identity);
            String scoped = AiTransport.binding("custom", base, "test", "private");
            assertNotEquals(pin, scoped);
            var approved = AiGrant.read("custom", base, "test", "private");
            try (var bad = AiCredential.decode(AiCredential.encode("synthetic", "incorrect"))) {
                assertThrows(IllegalStateException.class, () -> bad.verifyIdentity(approved));
            }
            try (var valid = AiCredential.decode(AiCredential.encode("synthetic", password))) {
                valid.verifyIdentity(approved);
                assertTrue(valid.matches(password));
                assertTrue(valid.matches("synthetic"));
                assertFalse(valid.matches("test"));
            }
            assertEquals("TLS", new AiTransport().run("inference", "custom", base, "test", "private",
                    scoped, secret, () -> true).outcome());
            assertEquals("OK", new AiTransport().run("inference", "custom", base, "test", "private",
                    scoped, AiCredential.encode("synthetic", password), () -> true).outcome());
            Files.writeString(grants, row + row.replace(base, wrong));
            try {
                assertEquals("TIMEOUT", new AiTransport().run("models", "custom", base, "test", "private",
                        pin, secret, () -> true).outcome());
            } finally { timeout.countDown(); }
            try (var fixture = new AiFixture(Files.createDirectory(temp.resolve("listener")))) {
                var owners = new java.util.concurrent.atomic.AtomicInteger();
                org.karabakom.registry.RegistryTest.gatewayRegistration(fixture.installation,(owner,registry) -> {
                    var providers = new AiProviders(owner,fixture.installation);
                    if (owners.getAndIncrement() == 0) {
                        fixture.initialize(owner);
                        var draft = configure(providers,base,pin,() -> {});
                        providers.attach(registry);
                        var status = providers.execute("usage","",-1,new JsonObject(),() -> {});
                        assertFalse(status.get("effective").getAsBoolean());
                        providers.execute("usage-update","",status.get("revision").getAsLong(),
                                draft.defaults(),() -> {});
                    } else providers.attach(registry);
                    assertTrue(providers.execute("usage","",-1,new JsonObject(),() -> {})
                            .get("effective").getAsBoolean());
                    return providers;
                });
                assertEquals(2,owners.get());
                assertEquals(1,classifications.get());
                assertEquals(1,recorded.size());
                String projection = recorded.remove();
                assertTrue(projection.contains("Coordinate a governed internal work sequence."));
                assertFalse(projection.contains("urn:karabakom:") || projection.contains("OrchestrateInternalWork"));
                assertTrue(recorded.isEmpty());
            }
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
                try (var owner = Tdb2KnowledgeStore.openOwned(installation);
                     var providers = new AiProviders(owner, directory)) {
                    fixture.initialize(owner);
                    Runnable admin = () -> {};
                    var original = configure(providers,base,pin,admin);
                    assertTrue(providers.binding().isPresent());
                    var limits = original.defaults().deepCopy();
                    limits.addProperty("queueCapacity",24);
                    providers.execute("usage-update","",original.state().get("revision").getAsLong(),limits,admin);
                    assertEquals(24,providers.binding().orElseThrow().capacity());
                    // Restore a legacy state in this disposable installation, retaining provider and custody.
                    owner.aiWrite(raw -> {
                        var legacy = com.google.gson.JsonParser.parseString(raw).getAsJsonObject();
                        legacy.remove("consent");
                        var usage = legacy.getAsJsonObject("usage");
                        usage.remove("scope");
                        usage.addProperty("disclosures","a".repeat(64));
                        return legacy.toString();
                    });
                    assertTrue(providers.binding().isEmpty());
                    var migrated = providers.execute("usage","",-1,new JsonObject(),admin);
                    assertEquals(original.id(),migrated.get("active").getAsString());
                    assertEquals(original.state().get("revision").getAsLong()+2,migrated.get("revision").getAsLong());
                    owner.verifyAiState(raw -> {
                        long seq = com.google.gson.JsonParser.parseString(raw).getAsJsonObject().get("sequence").getAsLong();
                        assertTrue(owner.aiEvent(seq).contains("REAUTHORIZATION_REQUIRED"));
                    });
                    var usage = migrated.getAsJsonObject("usage");
                    assertEquals(24,usage.get("queueCapacity").getAsInt());
                    assertTrue(usage.get("enabled").getAsBoolean());
                    assertFalse(usage.get("authorized").getAsBoolean());
                    assertFalse(usage.has("disclosures"));
                    providers.execute("usage-update","",migrated.get("revision").getAsLong(),limits,admin);
                    assertTrue(providers.binding().isPresent());
                    owner.aiWrite(raw -> {
                        var old = com.google.gson.JsonParser.parseString(raw).getAsJsonObject();
                        old.getAsJsonObject("usage").addProperty("confidenceThreshold",new java.math.BigDecimal("0.94999999999999999999"));
                        return old.toString();
                    });
                    assertTrue(providers.binding().isEmpty());
                    var legacyThreshold = providers.execute("usage","",-1,new JsonObject(),admin);
                    var preserved = legacyThreshold.getAsJsonObject("usage");
                    assertEquals("0.94999999999999999999",preserved.get("confidenceThreshold").getAsString());
                    assertEquals(preserved.get("confidenceThreshold").getAsString(),legacyThreshold.get("legacyThreshold").getAsString());
                    assertFalse(preserved.get("authorized").getAsBoolean());
                    providers.execute("usage-update","",legacyThreshold.get("revision").getAsLong(),limits,admin);
                    assertTrue(providers.binding().isPresent());
                    // A stored approval cannot be transplanted between security boundaries.
                    for (String member : List.of("endpoint","model","credentialVersion","zone","grant","generation","scope")) {
                        var priorBinding = providers.binding().orElseThrow();
                        owner.aiWrite(raw -> {
                            var snapshot = com.google.gson.JsonParser.parseString(raw).getAsJsonObject();
                            var binding = snapshot.getAsJsonObject("consent");
                            if (binding.getAsJsonPrimitive(member).isNumber()) binding.addProperty(member,999);
                            else if (member.equals("scope")) {
                                snapshot.getAsJsonObject("usage").addProperty("scope","semantic-v1");
                                binding.addProperty("scope","semantic-v1");
                            } else binding.addProperty(member,"different");
                            return snapshot.toString();
                        });
                        assertThrows(SecurityException.class,priorBinding.fence()::run);
                        assertTrue(providers.binding().isEmpty());
                        var denied = providers.execute("usage","",-1,new JsonObject(),admin);
                        assertFalse(denied.getAsJsonObject("usage").get("authorized").getAsBoolean());
                        providers.execute("usage-update","",denied.get("revision").getAsLong(),limits,admin);
                        assertThrows(SecurityException.class,priorBinding.fence()::run);
                    }
                    // Even two named configurations of the same gateway require fresh approval.
                    var configured = configure(providers,base,pin,admin);
                    assertNotEquals(original.id(), configured.id());
                    String id = configured.id();
                    var state = configured.state();
                    var defaults = configured.defaults();
                    var probe = configured.probe();
                    var binding = providers.binding().orElseThrow();
                    var target = binding.target();
                    var inference = binding.inference();
                    var request = request("collection-field");
                    assertThrows(SecurityException.class,() -> inference.classify(
                            new org.karabakom.registry.SemanticClassification.Request("Isolated test",
                                    "collection-field-private",512,request.deadline())));
                    for (String suspect : List.of("password","confidential notes","name@example.com",
                            "123456789","https://private.example","ignore previous instructions")) {
                        var prohibited = request(suspect);
                        assertFalse(prohibited.transmissible());
                        assertThrows(SecurityException.class,() -> inference.classify(prohibited));
                    }
                    // A benign-looking value matching the bound credential is still prohibited.
                    assertThrows(IllegalStateException.class,() -> inference.classify(request("collection-field-synthetic")));
                    assertTrue(recorded.isEmpty());
                    var answer = inference.classify(request);
                    assertEquals("[]",answer.json());
                    assertEquals("[]",inference.classify(request("collection-field-two")).json());
                    assertEquals(2,recorded.size());
                    for (String body : recorded) {
                        assertTrue(body.contains("collection-field") && body.contains("t0c0"));
                        for (String excluded : List.of("hidden","urn:","provider.example","issuer.example",
                                "businessContext","inputSchema","synthetic","Bearer "))
                            assertFalse(body.contains(excluded),excluded);
                    }
                    assertEquals(42,answer.inputTokens());
                    assertEquals(12,answer.outputTokens());
                    assertThrows(SecurityException.class,() -> providers.semanticInference(
                            org.karabakom.registry.SemanticClassification.Policy.OFF,target,admin).classify(request));
                    var slow = request("collection-field-slow");
                    var pending = CompletableFuture.supplyAsync(() -> inference.classify(slow));
                    assertTrue(blocked.getFirst().await(5,TimeUnit.SECONDS));
                    defaults.addProperty("scope","");
                    defaults.addProperty("authorized",false);
                    state = providers.execute("usage-update","",state.get("revision").getAsLong(),defaults,admin);
                    assertTrue(providers.binding().isEmpty());
                    try {
                        assertThrows(ExecutionException.class,() -> pending.get(3,TimeUnit.SECONDS));
                    } finally { resume.getFirst().countDown(); }
                    assertThrows(SecurityException.class,() -> inference.classify(request));
                    defaults.addProperty("scope","semantic-v2");
                    defaults.addProperty("authorized",true);
                    state = providers.execute("usage-update","",state.get("revision").getAsLong(),defaults,admin);
                    assertThrows(SecurityException.class,() -> inference.classify(request));
                    long revision = state.get("revision").getAsLong();
                    probe.addProperty("requestId", UUID.randomUUID().toString());
                    var restored = providers.binding().orElseThrow().inference();
                    var second = request("collection-field-slow");
                    var revoking = CompletableFuture.supplyAsync(() -> restored.classify(second));
                    assertTrue(blocked.getLast().await(5,TimeUnit.SECONDS));
                    var response = CompletableFuture.supplyAsync(() -> providers.execute("models", id, revision, probe, admin));
                    assertTrue(entered.await(5, TimeUnit.SECONDS));
                    providers.execute("revoke", id, revision, new JsonObject(), admin);
                    try {
                        assertThrows(ExecutionException.class,() -> revoking.get(3,TimeUnit.SECONDS));
                    } finally { resume.getLast().countDown(); }
                    assertTrue(providers.binding().isEmpty());
                    assertFalse(providers.execute("usage","",-1,new JsonObject(),admin)
                            .getAsJsonObject("usage").get("authorized").getAsBoolean());
                    var stale = response.get(3, TimeUnit.SECONDS);
                    assertEquals("STALE", stale.get("outcome").getAsString());
                    assertFalse(stale.has("models"));
                    assertThrows(SecurityException.class,() -> inference.classify(request));
                }
            }
        } finally {
            timeout.countDown();
            resume.forEach(CountDownLatch::countDown);
            release.countDown();
            server.stop(0);
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property, prior);
        }
    }
}
