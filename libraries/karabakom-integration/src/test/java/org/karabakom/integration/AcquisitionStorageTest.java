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

/** Exercises retained acquisition evidence, source authorization, and TDB2 integrity
 * with signed local identities and exact owner grants. */
class AcquisitionStorageTest {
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

    static ResourceServer.Principal actorWithSubject(ResourceServer server, RSAKey key, String client,
            String subject, String scope) throws Exception {
        long now = Instant.now().getEpochSecond();
        var claims = Map.<String,Object>of("iss", "https://identity.example.org/machines", "aud", "karabakom",
                "sub", subject, "client_id", client, "gty", "client_credentials", "exp", now+300,
                "iat", now, "scope", scope);
        var token = new JWSObject(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID("test").build(), new Payload(claims));
        token.sign(new RSASSASigner(key));
        return server.authenticate(token.serialize(), UUID.randomUUID());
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
        var process = new ProcessBuilder(args).redirectErrorStream(true).start();
        try {
            String output = new String(process.getInputStream().readAllBytes());
            assertTrue(process.waitFor(90, TimeUnit.SECONDS));
            assertEquals(0, process.exitValue(), output);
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

    @Test void authorizedAcquisitionRetainsExactBytesWithoutWorkspace() throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write")
                .replace("registration:read", "integration:read");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var security = ResourceServer.open(yaml, event -> {});
        var owner = actor(security, key, "native-client", "integration:write integration:read");
        var adapter = new SyntheticAdapter();
        var source = new ContractSource(UUID.randomUUID(), "approved", SyntheticAdapter.FORMAT, adapter.identity());
        byte[] original = "bounded original contract".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        UUID attempt = UUID.randomUUID();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var storage = (ImportStorage) store;
            var authority = new AuthorizedAcquisition(storage, security,
                    List.of(new AuthorizedAcquisition.Assignment("native", source)));
            storage.createSource(authority.owner(owner, ResourceServer.Operation.IMPORT_WRITE, source.id()),
                    source.id(), new com.google.gson.Gson().toJson(source));
            var grant = new AcquisitionGrant(source, java.net.URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()), null, null);
            try (var acquisition = new SecureAcquisition(authority, List.of(grant),
                    SecureAcquisition.Limits.defaults(), event -> {})) {
                acquisition.supplied(owner, source.id(), attempt, original);
                assertArrayEquals(original, authority.originalEvidence(owner, source.id(), attempt));
                assertEquals("ATTEMPT_USED", assertThrows(IllegalStateException.class,
                        () -> authority.requireUnusedAttempt(owner, source, attempt)).getMessage());
                assertThrows(IllegalStateException.class, () -> authority.authorizeConfiguredSource(owner,
                        new ContractSource(source.id(), "changed", source.format(), source.adapter())));
            }
        }
    }
}
