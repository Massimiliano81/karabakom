// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the compiled contract, real installation verifier and shared TDB2
 * owner. Each identity and grant comes from a signed local fixture. */
class WorkspaceTest {
    @TempDir Path directory;
    private final SyntheticAdapter adapter = new SyntheticAdapter();

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    @ParameterizedTest @ValueSource(strings = {"balance input", "claim", "assembly extension", "native input"})
    void crossDomainNormalization(String document) {
        var result = adapter.normalize(SyntheticAdapter.FORMAT, document);
        assertEquals(result, adapter.normalize(SyntheticAdapter.FORMAT, document));
        assertEquals(document.split(" ")[0], result.candidate().operations().getFirst().key());
        assertEquals(document.endsWith(" input") ? List.of() : List.of(document.endsWith(" extension")
                ? IntegrationAdapter.Severity.UNSUPPORTED : IntegrationAdapter.Severity.MISSING),
                result.diagnostics().stream().map(IntegrationAdapter.Diagnostic::severity).toList());
    }

    @Test void rejectsInvalidOrUnsupportedEvidence() {
        assertNull(adapter.normalize(SyntheticAdapter.FORMAT, "invalid!").candidate());
        assertEquals(IntegrationAdapter.Severity.UNSUPPORTED,
                adapter.normalize(new IntegrationAdapter.Format("other","text/plain","1"), "native")
                        .diagnostics().getFirst().severity());
    }

    static ResourceServer.Principal actor(ResourceServer server, RSAKey key, String client, String scope) throws Exception {
        return actor(server, key, client, scope, false);
    }

    private static ResourceServer.Principal actor(ResourceServer server, RSAKey key, String client, String scope,
                                           boolean machine) throws Exception {
        String audience = machine ? "https://mcp.example.test" : "karabakom";
        long now = Instant.now().getEpochSecond();
        var claims = Map.<String,Object>of("iss", "https://identity.example.org/machines", "aud", audience,
                "sub", client, "client_id", client, "gty", "client_credentials", "exp", now+300, "iat", now, "scope", scope);
        var token = new JWSObject(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID("test").build(), new Payload(claims));
        token.sign(new RSASSASigner(key));
        return machine ? server.machineResource(java.net.URI.create(audience)).authenticate(token.serialize(), UUID.randomUUID())
                : server.authenticate(token.serialize(), UUID.randomUUID());
    }

    @Test void ownerCapacityAndLateDenialRollBackEntireDraftWrite() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  registration: {version: 1, assignments: {}, max-pending: 3}
                """);
        var installation = new Installation(directory);
        installation.apply();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var storage = (ImportStorage)store;
            var id = UUID.randomUUID();
            var attempt = UUID.randomUUID();
            String revision = "a".repeat(64);
            storage.createSource(() -> "owner", id, "config");
            var checks = new AtomicInteger();
            assertThrows(SecurityException.class, () -> storage.recordAttempt(() -> {
                if (checks.incrementAndGet() == 2) throw new SecurityException();
                return "owner";
            }, id, "config", null, revision, "candidate", attempt, "receipt"));
            assertNull(storage.sourceState(() -> "owner", id).head());
            assertThrows(NoSuchElementException.class, () -> storage.readReceipt(() -> "owner", id, attempt));
            assertEquals("candidate", storage.recordAttempt(() -> "owner", id, "config", null,
                    revision, "candidate", attempt, "receipt"));
            assertEquals("candidate", storage.recordAttempt(() -> "owner", id, "config", null,
                    revision, "candidate", attempt, "receipt"));
            assertThrows(IllegalStateException.class, () -> storage.recordAttempt(() -> "owner", id, "config", revision,
                    "b".repeat(64), "second", UUID.randomUUID(), "second receipt"));
            assertEquals(revision, storage.sourceState(() -> "owner", id).head());
            assertThrows(NoSuchElementException.class, () -> storage.readDraft(() -> "other", id, revision));
            assertDoesNotThrow(() -> storage.createSource(() -> "other", id, "own configuration"));
        }
    }

    static void transfer(String operation, Path store, Path archive, String digest) throws Exception {
        var args = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), "../../tools/storage/org/karabakom/tools/StoreTransfer.java",
                operation, store.toString(), archive.toString()));
        if (digest != null) args.add(digest);
        var process = new ProcessBuilder(args).inheritIO().start();
        try {
            assertTrue(process.waitFor(90, TimeUnit.SECONDS));
            assertEquals(0, process.exitValue());
        } finally { process.destroyForcibly(); }
    }

    @Test void retainedEvidenceIsAtomicImmutableAndHistoricalReceiptsRemainReadable() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  registration: {version: 1, assignments: {}, max-pending: 8}
                """);
        var installation = new Installation(directory);
        installation.apply();
        UUID source = UUID.randomUUID(), historical = UUID.randomUUID(), attempt = UUID.randomUUID();
        byte[] fixture = "{ \"é\": 1 }\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String hash = OpenApiAdapter.fingerprint(fixture);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            ImportStorage storage = (ImportStorage) store;
            storage.createSource(() -> "owner", source, "config");
            storage.recordAttempt(() -> "owner", source, "config", null, null, "", historical, "old receipt");
            assertEquals("old receipt", storage.readReceipt(() -> "owner", source, historical));
            assertThrows(NoSuchElementException.class, () -> storage.readEvidence(() -> "owner", source, historical, hash));
            assertThrows(IllegalStateException.class, () -> storage.recordAcquisition(() -> "owner", source,
                    "config", historical, "new receipt", hash, fixture));
            assertEquals("old receipt", storage.readReceipt(() -> "owner", source, historical));
            assertThrows(NoSuchElementException.class, () -> storage.readEvidence(() -> "owner", source, historical, hash));
            assertThrows(IllegalArgumentException.class, () -> storage.recordAcquisition(() -> "owner", source,
                    "config", attempt, "receipt", "0".repeat(64), fixture));
            assertThrows(NoSuchElementException.class, () -> storage.readReceipt(() -> "owner", source, attempt));
            var calls = new AtomicInteger();
            assertThrows(SecurityException.class, () -> storage.recordAcquisition(() -> {
                if (calls.incrementAndGet() == 2) throw new SecurityException("RESOURCE_DENIED");
                return "owner";
            }, source, "config", attempt, "receipt", hash, fixture));
            assertThrows(NoSuchElementException.class, () -> storage.readReceipt(() -> "owner", source, attempt));
            assertThrows(NoSuchElementException.class, () -> storage.readEvidence(() -> "owner", source, attempt, hash));
            UUID cancelled = UUID.randomUUID();
            var cancellationChecks = new AtomicInteger();
            assertThrows(CancellationException.class, () -> storage.recordAcquisition(() -> {
                if (cancellationChecks.incrementAndGet() == 2) {
                    // Cancellation is delivered as an exception after consuming the interrupt signal.
                    Thread.currentThread().interrupt();
                    if (Thread.interrupted()) throw new CancellationException("writer interrupted");
                }
                return "owner";
            }, source, "config", cancelled, "cancelled receipt", hash, fixture));
            assertThrows(NoSuchElementException.class, () -> storage.readReceipt(() -> "owner", source, cancelled));
            assertThrows(NoSuchElementException.class, () -> storage.readEvidence(() -> "owner", source, cancelled, hash));
            storage.recordAcquisition(() -> "owner", source, "config", attempt, "receipt", hash, fixture);
            fixture[0] = 0;
            byte[] expected = "{ \"é\": 1 }\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            assertArrayEquals(expected, storage.readEvidence(() -> "owner", source, attempt, hash));
            byte[] returned = storage.readEvidence(() -> "owner", source, attempt, hash);
            returned[0] = 0;
            assertArrayEquals(expected, storage.readEvidence(() -> "owner", source, attempt, hash));
            storage.recordAcquisition(() -> "owner", source, "config", attempt, "receipt", hash, expected);
            assertThrows(IllegalStateException.class, () -> storage.recordAcquisition(() -> "owner", source,
                    "config", attempt, "changed", hash, expected));
            byte[] alternate = "different original".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            String alternateHash = sha256(alternate);
            assertThrows(IllegalStateException.class, () -> storage.recordAcquisition(() -> "owner", source,
                    "config", attempt, "receipt", alternateHash, alternate));
            assertEquals("receipt", storage.readReceipt(() -> "owner", source, attempt));
            assertArrayEquals(expected, storage.readEvidence(() -> "owner", source, attempt, hash));
            UUID competing = UUID.randomUUID();
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var first = pool.submit(() -> {
                    start.await();
                    storage.recordAcquisition(() -> "owner", source, "config", competing, "first", hash, expected);
                    return true;
                });
                var second = pool.submit(() -> {
                    start.await();
                    storage.recordAcquisition(() -> "owner", source, "config", competing, "second", alternateHash, alternate);
                    return true;
                });
                start.countDown();
                int successes = 0, conflicts = 0;
                for (var result : List.of(first, second)) {
                    try { assertTrue(result.get(10, TimeUnit.SECONDS)); successes++; }
                    catch (ExecutionException failed) {
                        assertEquals("IDEMPOTENCY_CONFLICT", failed.getCause().getMessage());
                        conflicts++;
                    }
                }
                assertEquals(1, successes);
                assertEquals(1, conflicts);
            }
            String winner = storage.readReceipt(() -> "owner", source, competing);
            assertArrayEquals(winner.equals("first") ? expected : alternate,
                    storage.readEvidence(() -> "owner", source, competing,
                            winner.equals("first") ? hash : alternateHash));
            UUID anotherSource = UUID.randomUUID();
            storage.createSource(() -> "owner", anotherSource, "other config");
            storage.createSource(() -> "other", source, "other config");
            storage.recordAcquisition(() -> "owner", anotherSource, "other config", attempt,
                    "other source", alternateHash, alternate);
            storage.recordAcquisition(() -> "other", source, "other config", attempt,
                    "other owner", alternateHash, alternate);
            assertEquals("receipt", storage.readReceipt(() -> "owner", source, attempt));
            assertArrayEquals(expected, storage.readEvidence(() -> "owner", source, attempt, hash));
            assertEquals("other source", storage.readReceipt(() -> "owner", anotherSource, attempt));
            assertEquals("other owner", storage.readReceipt(() -> "other", source, attempt));
            assertThrows(IllegalStateException.class, () -> storage.recordAcquisition(() -> "other", source,
                    "other config", attempt, "receipt", hash, expected));
            assertThrows(IllegalStateException.class, () -> storage.readEvidence(() -> "other", source, attempt, hash));
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var storage = (ImportStorage) reopened;
            assertEquals("old receipt", storage.readReceipt(() -> "owner", source, historical));
            assertThrows(NoSuchElementException.class, () -> storage.readEvidence(() -> "owner", source, historical, hash));
            assertEquals("receipt", storage.readReceipt(() -> "owner", source, attempt));
            assertArrayEquals("{ \"é\": 1 }\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    storage.readEvidence(() -> "owner", source, attempt, hash));
            var field = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            field.setAccessible(true);
            var dataset = (org.apache.jena.query.Dataset) field.get(reopened);
            org.apache.jena.system.Txn.executeWrite(dataset, () -> {
                var model = dataset.getNamedModel("urn:karabakom:storage:import-v1");
                var key = model.getProperty("urn:karabakom:storage:workspaceKey");
                var evidence = model.getProperty("urn:karabakom:storage:originalEvidence");
                var records = model.listResourcesWithProperty(key);
                try {
                    while (records.hasNext()) {
                        var record = records.next();
                        if (record.getProperty(key).getString().equals("owner/" + source + "/attempt/" + attempt)) {
                            record.removeAll(evidence).addProperty(evidence,
                                    Base64.getEncoder().encodeToString("corrupt".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                            return;
                        }
                    }
                    fail("Acquisition record missing from disposable store");
                } finally { records.close(); }
            });
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertEquals("EVIDENCE_INTEGRITY_FAILURE", assertThrows(IllegalStateException.class,
                    () -> ((ImportStorage) reopened).readEvidence(() -> "owner", source, attempt, hash)).getMessage());
        }
    }

    @Test void acquiredA2aCardRemainsPrivateAndReopensWithReceipt() throws Exception {
        String config=Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit","integration:write").replace("registration:read","integration:read");
        String second=config.substring(config.indexOf("        native:")).replace("native","other");
        Path yaml=directory.resolve("karabakom.yaml");
        Files.writeString(yaml,config.stripTrailing()+"\n"+second.stripTrailing()
                +"\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation=new Installation(directory);
        installation.apply();
        var key=new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var security=ResourceServer.open(yaml,event->{});
        var owner=actor(security,key,"native-client","integration:write integration:read");
        var foreign=actor(security,key,"other-client","integration:write integration:read");
        var adapter=new A2aCardAdapter();
        var source=new ImportWorkspace.Source(UUID.randomUUID(),"public-card",A2aCardAdapter.FORMAT,adapter.identity());
        var assignments=List.of(new ImportWorkspace.Assignment("native",source));
        var address=AcquisitionTest.fixtureAddress();
        var fixture=AcquisitionTest.tlsFixture(directory,false);
        String card="""
                {"name":"Banking Agent","description":"Café account lookup","version":"1.0",
                 "supportedInterfaces":[{"url":"https://untrusted.example/execute","protocolBinding":"JSONRPC",
                                         "protocolVersion":"1.0"}],"capabilities":{},
                 "defaultInputModes":["text/plain"],"defaultOutputModes":["application/json"],"x-original":"Étage",
                 "skills":[{"id":"account.lookup","name":"Lookup","description":"Account balance",
                            "tags":["banking"]}]}
                """.replace("\n","\r\n");
        String revision;
        UUID cardAttempt = UUID.randomUUID();
        UUID[] cardReceipt = new UUID[1];
        try (var store=Tdb2KnowledgeStore.create(installation);
             var listener=(javax.net.ssl.SSLServerSocket)fixture.context().getServerSocketFactory()
                     .createServerSocket(0,1,address)) {
            listener.setSoTimeout(10000);
            var baseline=store.current().id();
            var workspace=new ImportWorkspace((ImportStorage)store,security,assignments,List.of(adapter));
            workspace.create(owner,source);
            var grant=new AcquisitionGrant(source,java.net.URI.create("https://fixture.test:"+listener.getLocalPort()+
                    "/.well-known/agent-card.json"),Set.of(address),null,fixture.trust());
            var served=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
            try (served; var acquisition=new SecureAcquisition(workspace,List.of(grant),
                    SecureAcquisition.Limits.defaults(),event->{},host->new java.net.InetAddress[]{address})) {
                var server=served.submit(()->{
                    try (var peer=listener.accept()) {
                        peer.setSoTimeout(5000);
                        var reader=new java.io.BufferedReader(new java.io.InputStreamReader(peer.getInputStream(),
                                java.nio.charset.StandardCharsets.US_ASCII));
                        assertEquals("GET /.well-known/agent-card.json HTTP/1.1",reader.readLine());
                        for (String line;(line=reader.readLine())!=null && !line.isEmpty();) {
                            assertFalse(line.startsWith("Authorization:"));
                        }
                        byte[] bytes=card.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                                +bytes.length+"\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                        peer.getOutputStream().write(bytes);
                    }
                    return null;
                });
                var draft=new A2aCardAcquisition(acquisition,workspace).acquire(owner,source,null,cardAttempt);
                cardReceipt[0] = workspace.receipt(owner,source.id(),cardAttempt).acquisitionAttempts().get("card");
                assertEquals(sha256(card.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                        workspace.receipt(owner,source.id(),cardReceipt[0]).acquisition().evidence().sha256());
                assertArrayEquals(card.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        workspace.originalEvidence(owner,source.id(),cardReceipt[0]));
                server.get(10,TimeUnit.SECONDS);
                revision=draft.revision();
                assertEquals(revision,workspace.state(owner,source.id()).head());
                assertEquals(1,draft.result().candidate().operations().size());
                assertTrue(draft.result().diagnostics().stream().anyMatch(d->d.code().equals("MISSING_STRUCTURED_CONTRACT")));
                assertThrows(SecurityException.class,()->workspace.read(foreign,source.id(),revision));
                assertThrows(SecurityException.class,()->workspace.submit(owner,source,revision,UUID.randomUUID(),card));
                assertEquals(baseline,store.current().id());
            }
            var signed=new AcquisitionGrant(source,grant.destination.uri,Set.of(address),null,fixture.trust(),true);
            try (var required=new SecureAcquisition(workspace,List.of(signed),
                    SecureAcquisition.Limits.defaults(),event->{},host->new java.net.InetAddress[]{address})) {
                assertEquals("SIGNATURE_REQUIRED",assertThrows(IllegalStateException.class,
                        ()->required.fetch(owner,source.id(),UUID.randomUUID())).getMessage());
            }
        }
        try (var reopened=Tdb2KnowledgeStore.open(installation)) {
            var workspace=new ImportWorkspace((ImportStorage)reopened,security,assignments,List.of(adapter));
            assertEquals(revision,workspace.read(owner,source.id(),revision).revision());
            assertArrayEquals(card.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    workspace.originalEvidence(owner,source.id(),cardReceipt[0]));
        }
        Path archive=directory.resolve("a2a-cold.nq");
        Path restored=directory.resolve("a2a-restored");
        Files.createDirectory(restored);
        try (var files=Files.list(directory)) {
            for (var file:files.toList()) if (Files.isRegularFile(file) && !file.equals(archive))
                Files.copy(file,restored.resolve(file.getFileName()));
        }
        var transfer=Path.of("../../tools/storage/org/karabakom/tools/StoreTransfer.java").toAbsolutePath();
        var javaExecutable=Path.of(System.getProperty("java.home"),"bin","java").toString();
        var classpath=System.getProperty("java.class.path");
        var export=new ProcessBuilder(javaExecutable,"-cp",classpath,transfer.toString(),"export",
                directory.resolve("db").toString(),archive.toString()).redirectErrorStream(true).start();
        String exportOutput=new String(export.getInputStream().readAllBytes()).trim();
        String digest=exportOutput.substring(exportOutput.lastIndexOf('\n')+1).trim();
        assertEquals(0,export.waitFor(),digest);
        for (String operation:List.of("restore","verify")) {
            var process=new ProcessBuilder(javaExecutable,"-cp",classpath,transfer.toString(),operation,
                    restored.resolve("db").toString(),archive.toString(),digest).redirectErrorStream(true).start();
            String output=new String(process.getInputStream().readAllBytes());
            assertEquals(0,process.waitFor(),output);
        }
        try (var cold=Tdb2KnowledgeStore.open(new Installation(restored))) {
            var workspace=new ImportWorkspace((ImportStorage)cold,security,assignments,List.of(adapter));
            var receipt=workspace.receipt(owner,source.id(),cardAttempt);
            assertEquals(cardReceipt[0],receipt.acquisitionAttempts().get("card"));
            byte[] original=workspace.originalEvidence(owner,source.id(),cardReceipt[0]);
            assertArrayEquals(card.getBytes(java.nio.charset.StandardCharsets.UTF_8),original);
            assertEquals(sha256(original),workspace.receipt(owner,source.id(),cardReceipt[0])
                    .acquisition().evidence().sha256());
        }
    }

    @ParameterizedTest @ValueSource(strings = {"application/json","application/yaml"})
    void acquiredOpenApiRepresentationRetainsOriginalBytes(String representation) throws Exception {
        String config=Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit","integration:write").replace("registration:read","integration:read");
        Path yaml=directory.resolve("karabakom.yaml");
        Files.writeString(yaml,config.stripTrailing()+"\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation=new Installation(directory);
        installation.apply();
        var key=new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var security=ResourceServer.open(yaml,event->{});
        var owner=actor(security,key,"native-client","integration:write integration:read");
        var adapter=new OpenApiAdapter();
        var source=new ImportWorkspace.Source(UUID.randomUUID(),"openapi-fixture",
                new IntegrationAdapter.Format("openapi",representation,"3.2.0"),adapter.identity());
        var assignments=List.of(new ImportWorkspace.Assignment("native",source));
        String original=representation.equals("application/yaml")
                ? "openapi: 3.2.0\r\ninfo: {title: 'Café Équipement', version: '1'}\r\n"
                +"paths:\r\n  /items:\r\n    get:\r\n      responses:\r\n        '200': {description: Found}\r\n"
                : OpenApiAdapterTest.fixture("3.2.0","Café Équipement",OpenApiAdapterTest.SCHEMA)
                        .replace("\n","\r\n");
        byte[] expected=original
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        UUID member=UUID.randomUUID();
        var address=AcquisitionTest.fixtureAddress();
        var fixture=AcquisitionTest.tlsFixture(directory,false);
        try (var store=Tdb2KnowledgeStore.create(installation);
             var listener=(javax.net.ssl.SSLServerSocket)fixture.context().getServerSocketFactory()
                     .createServerSocket(0,1,address)) {
            var workspace=new ImportWorkspace((ImportStorage)store,security,assignments,List.of(adapter));
            workspace.create(owner,source);
            var grant=new AcquisitionGrant(source,java.net.URI.create("https://fixture.test:"+listener.getLocalPort()+"/doc"),
                    Set.of(address),null,fixture.trust());
            var served=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
            try (served; var service=new SecureAcquisition(workspace,List.of(grant),
                    SecureAcquisition.Limits.defaults(),event->{},host->new java.net.InetAddress[]{address})) {
                var server=served.submit(()->{
                    try (var peer=listener.accept()) {
                        peer.setSoTimeout(5000);
                        var reader=new java.io.BufferedReader(new java.io.InputStreamReader(peer.getInputStream(),
                                java.nio.charset.StandardCharsets.US_ASCII));
                        assertEquals("GET /doc HTTP/1.1",reader.readLine());
                        for (String line;(line=reader.readLine())!=null && !line.isEmpty();) assertFalse(line.startsWith("Authorization:"));
                        peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: "+representation+"\r\nContent-Length: "
                                +expected.length+"\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                        peer.getOutputStream().write(expected);
                    }
                    return null;
                });
                var input=service.fetch(owner,source.id(),member);
                server.get(10,TimeUnit.SECONDS);
                assertEquals(sha256(expected),input.evidence().sha256());
                assertEquals(sha256(expected),workspace.receipt(owner,source.id(),member).acquisition().evidence().sha256());
                var draft=workspace.submitAcquired(owner,source,null,UUID.randomUUID(),"root",
                        Map.of("root",member),Map.of("root",input));
                assertNotNull(draft.result().candidate());
                assertArrayEquals(expected,workspace.originalEvidence(owner,source.id(),member));
            }
        }
    }

    @Test void acquiredOpenApiDraftIsPrivateAtomicAndReplayable() throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write").replace("registration:read", "integration:read");
        String second = config.substring(config.indexOf("        native:")).replace("native", "other");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config.stripTrailing() + "\n" + second.stripTrailing()
                + "\n      consumers:\n        investigator:\n          enabled: true\n"
                + "          permissions: ['discovery:read']\n          resources: ['urn:fixture:native:read']"
                + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var security = ResourceServer.open(yaml, event -> {});
        var owner = actor(security, key, "native-client", "integration:write integration:read");
        var stranger = actor(security, key, "other-client", "integration:write integration:read");
        var reader = actor(security, key, "native-client", "integration:read");
        var openapi = new OpenApiAdapter();
        var source = new ImportWorkspace.Source(UUID.randomUUID(), "openapi-fixture",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),openapi.identity());
        var assignments = List.of(new ImportWorkspace.Assignment("native",source));
        String document=OpenApiAdapterTest.fixture("3.2.0","Accounts",OpenApiAdapterTest.SCHEMA);
        String revision;
        UUID retainedAttempt = UUID.randomUUID();
        var consumer = actor(security,key,"investigator","discovery:read");
        var runtimePolicy = new org.karabakom.setup.RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60);
        var discoveryPolicy = new org.karabakom.setup.DiscoveryPolicy(true,4096,16,256,32,65536,1,2000);
        try (var store = Tdb2KnowledgeStore.create(installation);
             var runtime = new org.karabakom.runtime.RuntimeRegistry((PublishedMembership)store,security,Map.of(),runtimePolicy)) {
            var discovery = new org.karabakom.discovery.DiscoveryService((PublishedDescription)store,security,runtime,Map.of(),discoveryPolicy);
            var search = new org.karabakom.discovery.DiscoveryService.Request(store.current().metadata().composition(),
                    "urn:fixture:native:read",1);
            discovery.search(consumer,search,UUID.randomUUID());
            var workspace=new ImportWorkspace((ImportStorage)store,security,assignments,List.of(openapi));
            workspace.create(owner,source);
            var baseline=store.current().id();
            var grant=new AcquisitionGrant(source,java.net.URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()),null,null);
            try (var service=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),event->{})) {
                var member=retainedAttempt;
                var input=service.supplied(owner,source.id(),member,document.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                assertEquals(sha256(document.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                        workspace.receipt(owner,source.id(),member).acquisition().evidence().sha256());
                assertArrayEquals(document.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        workspace.originalEvidence(reader,source.id(),member));
                assertThrows(SecurityException.class, () -> workspace.originalEvidence(stranger,source.id(),member));
                var members=Map.of("root",member);
                var docs=Map.of("root",input);
                var attempt=UUID.randomUUID();
                assertThrows(SecurityException.class,()->workspace.submit(owner,source,null,attempt,document));
                assertThrows(SecurityException.class,()->workspace.submitAcquired(stranger,source,null,attempt,"root",members,docs));
                var draft=workspace.submitAcquired(owner,source,null,attempt,"root",members,docs);
                revision=draft.revision();
                assertEquals(draft,workspace.submitAcquired(owner,source,null,attempt,"root",members,docs));
                var bad=UUID.randomUUID();
                var broken=service.supplied(owner,source.id(),bad,new byte[]{123});
                assertThrows(SecurityException.class,()->workspace.submitAcquired(owner,source,revision,UUID.randomUUID(),
                        "root",members,Map.of("root",broken)));
                assertEquals(revision,workspace.state(reader,source.id()).head());
                var rejection=UUID.randomUUID();
                assertThrows(ImportWorkspace.Rejected.class,()->workspace.submitAcquired(owner,source,revision,rejection,
                        "root",Map.of("root",bad),Map.of("root",broken)));
                assertNull(workspace.receipt(reader,source.id(),rejection).revision());
                assertEquals(revision,workspace.state(reader,source.id()).head());
                assertEquals(input.evidence().sha256(),workspace.receipt(reader,source.id(),attempt).members().get("root"));
                assertEquals(member,workspace.receipt(reader,source.id(),attempt).acquisitionAttempts().get("root"));
                assertFalse(workspace.receipt(reader,source.id(),attempt).toString().contains("synthetic-private-example"));
                assertFalse(draft.result().candidate().contractJson().contains("synthetic-private-example"));
                assertEquals(baseline,store.current().id());
                var stop=new java.util.concurrent.atomic.AtomicBoolean();
                var parsed=new CountDownLatch(1);
                var workload=new FutureTask<Void>(() -> {
                    while (!stop.get()) {
                        assertNotNull(openapi.normalize(source.format(),document).candidate());
                        parsed.countDown();
                    }
                    return null;
                });
                Thread.ofVirtual().start(workload);
                try {
                    assertTrue(parsed.await(3,TimeUnit.SECONDS));
                    long began=System.nanoTime();
                    var found=discovery.search(consumer,search,UUID.randomUUID());
                    assertTrue(System.nanoTime()-began<TimeUnit.SECONDS.toNanos(2));
                    assertEquals(baseline,found.snapshot());
                    assertTrue(found.compatible().isEmpty());
                } finally { stop.set(true); workload.get(3,TimeUnit.SECONDS); }

                assertThrows(SecurityException.class,()->workspace.read(stranger,source.id(),revision));
            }
        }
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            var workspace=new ImportWorkspace((ImportStorage)store,security,assignments,List.of(openapi));
            assertEquals(revision,workspace.read(reader,source.id(),revision).revision());
            assertArrayEquals(document.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    workspace.originalEvidence(reader,source.id(),retainedAttempt));
        }
    }

    @Test void acquisitionChecksOwnershipCommitsOnlyEvidenceAndBoundsStalledWork() throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write").replace("registration:read", "integration:read");
        String second = config.substring(config.indexOf("        native:")).replace("native", "other");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config.stripTrailing() + "\n" + second.stripTrailing()
                + "\n      consumers:\n        investigator:\n          enabled: true\n"
                + "          permissions: ['discovery:read']\n          resources: ['urn:fixture:native:read']"
                + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var security = ResourceServer.open(yaml, event -> {});
        var owner = actor(security, key, "native-client", "integration:write integration:read");
        var stranger = actor(security, key, "other-client", "integration:write integration:read");
        var reader = actor(security, key, "native-client", "integration:read");
        var source = new ImportWorkspace.Source(UUID.randomUUID(), "config-1", SyntheticAdapter.FORMAT, adapter.identity());
        var grants = List.of(new ImportWorkspace.Assignment("native", source));
        UUID acquiredAttempt = UUID.randomUUID();
        String bearer = "fixture-" + UUID.randomUUID();
        Files.writeString(directory.resolve("acquisition-key"),bearer);
        var consumer = actor(security,key,"investigator","discovery:read");
        var runtimePolicy = new org.karabakom.setup.RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60);
        var discoveryPolicy = new org.karabakom.setup.DiscoveryPolicy(true,4096,16,256,32,65536,1,2000);
        try (var store = Tdb2KnowledgeStore.create(installation);
             var runtime = new org.karabakom.runtime.RuntimeRegistry((PublishedMembership)store,security,Map.of(),runtimePolicy)) {
            var discovery = new org.karabakom.discovery.DiscoveryService((PublishedDescription)store,security,runtime,Map.of(),discoveryPolicy);
            var search = new org.karabakom.discovery.DiscoveryService.Request(store.current().metadata().composition(),
                    "urn:fixture:native:read",1);
            discovery.search(consumer,search,UUID.randomUUID());
            var workspace = new ImportWorkspace((ImportStorage)store,security,grants,List.of(adapter));
            workspace.create(owner,source);
            var baseline = store.current().id();
            var localAddress = AcquisitionTest.fixtureAddress();
            var grant = new AcquisitionGrant(source,java.net.URI.create("https://fixture.test/doc"),Set.of(localAddress),null,null);
            var events = new CopyOnWriteArrayList<SecureAcquisition.Event>();
            var tls = AcquisitionTest.tlsFixture(directory,false);
            try (var server = tls.context().getServerSocketFactory().createServerSocket(0,1,localAddress)) {
                var endpoint = java.net.URI.create("https://fixture.test:"+server.getLocalPort()+"/doc");
                var tlsGrant = new AcquisitionGrant(source,endpoint,Set.of(localAddress),
                        new CredentialReference.Mounted(directory,"acquisition-key"),tls.trust());
                var resolutions = new AtomicInteger();
                var peer = new FutureTask<Void>(() -> {
                    try (var socket = server.accept()) {
                        assertEquals(localAddress,socket.getInetAddress());
                        socket.setSoTimeout(3000);
                        var input = new java.io.BufferedReader(new java.io.InputStreamReader(socket.getInputStream(),
                                java.nio.charset.StandardCharsets.US_ASCII));
                        boolean authorized = false;
                        for (String line; (line=input.readLine())!=null && !line.isEmpty();)
                            authorized |= line.equals("Authorization: Bearer "+bearer);
                        assertTrue(authorized,"Missing scoped bearer");
                        socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\nok"
                                .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                    }
                    return null;
                });
                Thread.ofVirtual().start(peer);
                try (var secure = new SecureAcquisition(workspace,List.of(tlsGrant),SecureAcquisition.Limits.defaults(),
                        events::add,host -> new java.net.InetAddress[]{resolutions.incrementAndGet()==1 ? localAddress
                                : java.net.InetAddress.ofLiteral("169.254.169.254")})) {
                    var result = secure.fetch(owner,source.id(),acquiredAttempt);
                    assertArrayEquals(new byte[]{111,107},result.bytes());
                    assertEquals(result.evidence(),workspace.receipt(reader,source.id(),acquiredAttempt).acquisition().evidence());
                    assertEquals("DNS_DENIED",assertThrows(IllegalStateException.class,
                            ()->secure.fetch(owner,source.id(),UUID.randomUUID())).getMessage());
                    assertEquals(2,resolutions.get());
                    peer.get(3,TimeUnit.SECONDS);
                }
            }
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var limits = new SecureAcquisition.Limits(5000,100,100,100,3000,128,1024,64,1);
            try (var service = new SecureAcquisition(workspace,List.of(grant),limits,events::add,host -> {
                entered.countDown();
                try { release.await(); } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                return new java.net.InetAddress[]{localAddress};
            })) {
                var attempt = UUID.randomUUID();
                var input = "synthetic-private-document".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                var document = service.supplied(owner,source.id(),attempt,input);
                assertArrayEquals(input,document.bytes());
                assertEquals(document.evidence(),workspace.receipt(reader,source.id(),attempt).acquisition().evidence());
                assertFalse(workspace.receipt(reader,source.id(),attempt).toString().contains("synthetic-private-document"));
                assertThrows(SecurityException.class,()->workspace.receipt(stranger,source.id(),attempt));
                assertEquals("ATTEMPT_USED",assertThrows(IllegalStateException.class,
                        ()->service.supplied(owner,source.id(),attempt,input)).getMessage());
                for (var denied : List.of(reader,stranger)) {
                    assertEquals("RESOURCE_DENIED",assertThrows(IllegalStateException.class,
                            ()->service.fetch(denied,source.id(),UUID.randomUUID())).getMessage());
                }
                assertEquals("DOCUMENT_LIMIT",assertThrows(IllegalStateException.class,
                        ()->service.supplied(owner,source.id(),UUID.randomUUID(),new byte[129])).getMessage());
                var failed = UUID.randomUUID();
                var pending = new FutureTask<>(()->service.fetch(owner,source.id(),failed));
                Thread.ofVirtual().start(pending);
                try {
                    assertTrue(entered.await(3,TimeUnit.SECONDS));
                    assertEquals("BUSY",assertThrows(IllegalStateException.class,
                            ()->service.fetch(owner,source.id(),UUID.randomUUID())).getMessage());
                    long started = System.nanoTime();
                    var found = discovery.search(consumer,search,UUID.randomUUID());
                    assertEquals(baseline,found.snapshot());
                    assertTrue(found.compatible().isEmpty());
                    assertTrue(System.nanoTime()-started < TimeUnit.MILLISECONDS.toNanos(2000));
                    try (var view = ((PublishedDescription)store).describe(Set.of("urn:karabakom:storage:import-v1"),
                            16,System.nanoTime()+2_000_000_000L)) {
                        assertEquals(baseline,view.snapshot());
                        assertTrue(view.model().isEmpty());
                    }
                    var timeout = assertThrows(ExecutionException.class,()->pending.get(6,TimeUnit.SECONDS));
                    assertEquals("TIMEOUT",timeout.getCause().getMessage());
                } finally { release.countDown(); }
                assertThrows(NoSuchElementException.class,()->workspace.receipt(owner,source.id(),failed));
                assertNull(workspace.state(reader,source.id()).head());
                assertEquals(baseline,store.current().id());
                assertFalse(events.toString().contains("synthetic-private-document"));
                assertFalse(events.toString().contains(bearer));
                var blocking = new CountDownLatch(1);
                var cancelled = new CountDownLatch(1);
                try (var cancellable = new SecureAcquisition(workspace,List.of(grant),limits,events::add,host -> {
                    blocking.countDown();
                    try { cancelled.await(); } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                    finally { cancelled.countDown(); }
                    return new java.net.InetAddress[]{localAddress};
                })) {
                    var job = new FutureTask<>(()->cancellable.fetch(owner,source.id(),UUID.randomUUID()));
                    Thread caller = Thread.ofVirtual().start(job);
                    assertTrue(blocking.await(3,TimeUnit.SECONDS));
                    caller.interrupt();
                    var stopped = assertThrows(ExecutionException.class,()->job.get(3,TimeUnit.SECONDS));
                    assertEquals("CANCELLED",stopped.getCause().getMessage());
                    assertTrue(cancelled.await(2,TimeUnit.SECONDS));
                } finally { cancelled.countDown(); }
            }
        }
        Path archive = directory.resolve("acquired.nq");
        transfer("export",directory.resolve("db"),archive,null);
        String serialized = Files.readString(archive);
        assertTrue(serialized.contains(acquiredAttempt.toString()));
        assertFalse(serialized.contains(bearer));
        assertFalse(serialized.contains("synthetic-private-document"));
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var service = new ImportWorkspace((ImportStorage)reopened,security,grants,List.of(adapter));
            assertEquals(200,service.receipt(owner,source.id(),acquiredAttempt).acquisition().evidence().status());
            assertThrows(SecurityException.class,()->service.receipt(stranger,source.id(),acquiredAttempt));
        }
    }

    @Test void privateDraftSurvivesConcurrentReplayRollbackAndColdRestore() throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write").replace("registration:read", "integration:read");
        String second = config.substring(config.indexOf("        native:")).replace("native", "other");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config.stripTrailing() + "\n" + second.stripTrailing()
                + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var security = ResourceServer.open(yaml, event -> {});
        var owner = actor(security, key, "native-client", "integration:write integration:read");
        var stranger = actor(security, key, "other-client", "integration:write integration:read");
        var reader = actor(security, key, "native-client", "integration:read");
        var source = new ImportWorkspace.Source(UUID.randomUUID(), "config-1", SyntheticAdapter.FORMAT, adapter.identity());
        var grants = List.of(new ImportWorkspace.Assignment("native", source));
        ImportWorkspace.Draft first;
        UUID head;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var storage = (ImportStorage)store;
            var workspace = new ImportWorkspace(storage, security, grants, List.of(adapter));
            head = store.current().id();
            var otherAudience = actor(security, key, "native-client", "integration:write", true);
            assertThrows(SecurityException.class, () -> workspace.create(otherAudience, source));
            assertThrows(SecurityException.class, () -> workspace.create(reader, source));
            assertEquals(workspace.create(owner, source), workspace.create(owner, source));
            assertThrows(IllegalStateException.class, () -> workspace.create(owner,
                    new ImportWorkspace.Source(source.id(), "different", source.format(), adapter.identity())));
            try (var pool = Executors.newFixedThreadPool(3)) {
                Callable<ImportWorkspace.Draft> submit = () -> workspace.submit(owner, source, null, UUID.randomUUID(), "native input");
                var projection = pool.submit(() -> {
                    for (int n = 0; n < 8; n++) {
                        try (var observed = ((PublishedDescription)store).describe(Set.of("urn:karabakom:storage:import-v1"),
                                16, System.nanoTime() + 2_000_000_000L)) {
                            assertTrue(observed.model().isEmpty() && observed.references().isEmpty());
                            assertEquals(head, observed.snapshot());
                        }
                    }
                    return true;
                });
                var futures = pool.invokeAll(List.of(submit, submit));
                assertTrue(projection.get());
                first = futures.getFirst().get();
                assertEquals(first, futures.getLast().get());
            }
            assertEquals(first.revision(), workspace.state(reader, source.id()).head());
            assertEquals(first, workspace.read(reader, source.id(), first.revision()));
            assertThrows(SecurityException.class, () -> workspace.read(stranger, source.id(), first.revision()));
            assertThrows(SecurityException.class, () -> workspace.submit(stranger, source, null, UUID.randomUUID(), "native input"));
            UUID rejected = UUID.randomUUID();
            assertThrows(ImportWorkspace.Rejected.class, () -> workspace.submit(owner, source, first.revision(), rejected, "!"));
            assertNull(workspace.receipt(owner, source.id(), rejected).revision());
            assertThrows(IllegalStateException.class, () -> workspace.submit(owner, source, first.revision(), rejected, "native"));
            assertThrows(ConcurrentModificationException.class, () -> workspace.submit(owner, source, null, UUID.randomUUID(), "claim"));
            workspace.submit(owner, source, first.revision(), UUID.randomUUID(), "claim");
            String privateGraph = "urn:karabakom:storage:import-v1";
            assertThrows(IllegalArgumentException.class, () -> store.commit(head, Map.of(), Set.of(privateGraph), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.commit(head, Map.of(), Set.of(), Set.of(privateGraph)));
            assertEquals(head, store.current().id());
            try (var view = store.view(head, true)) {
                try (var result = view.sparql().execute("ASK { ?s <urn:karabakom:storage:document> ?o }",
                        org.karabakom.engine.query.QueryScope.semanticUnion(), org.karabakom.engine.query.QueryOptions.defaults())) {
                    assertFalse(((org.karabakom.engine.query.AskQueryResult)result).answer());
                }
                assertTrue(view.sparql().graphs().stream().noneMatch(g -> g.graphIri().equals(privateGraph)));
            }
            var checks = new AtomicInteger();
            UUID rollback = UUID.randomUUID();
            assertThrows(SecurityException.class, () -> storage.createSource(() -> {
                if (checks.incrementAndGet() == 2) throw new SecurityException();
                return "owner";
            }, rollback, "original"));
            assertDoesNotThrow(() -> storage.createSource(() -> "owner", rollback, "different"));
        }
        Path restored = Files.createDirectory(directory.resolve("restored"));
        try (var files = Files.walk(directory.resolve("db"))) {
            for (Path path : files.toList())
                Files.copy(path, restored.resolve(directory.relativize(path)));
        }
        Path archive = directory.resolve("backup.nq");
        transfer("export", directory.resolve("db"), archive, null);
        String digest = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(archive)));
        Path imported = Files.createDirectory(directory.resolve("imported"));
        transfer("restore", imported.resolve("db"), archive, digest);
        transfer("verify", imported.resolve("db"), archive, digest);
        for (Path destination : List.of(restored, imported)) {
            for (String file : List.of("karabakom.yaml", "public-keys.json"))
                Files.copy(directory.resolve(file), destination.resolve(file));
        }
        var reloaded = new Installation(imported);
        reloaded.apply();
        var recovered = new Installation(restored);
        recovered.apply();
        for (var selected : List.of(installation, recovered, reloaded)) {
            try (var store = Tdb2KnowledgeStore.open(selected)) {
                assertEquals(head, store.current().id());
                var service = new ImportWorkspace((ImportStorage)store, security, grants, List.of(adapter));
                assertEquals(first, service.read(owner, source.id(), first.revision()));
                assertThrows(SecurityException.class, () -> service.read(stranger, source.id(), first.revision()));
            }
        }
    }
}
