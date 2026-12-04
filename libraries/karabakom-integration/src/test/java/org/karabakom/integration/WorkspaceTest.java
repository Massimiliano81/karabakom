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

    private ResourceServer.Principal actor(ResourceServer server, RSAKey key, String client, String scope) throws Exception {
        return actor(server, key, client, scope, false);
    }

    private ResourceServer.Principal actor(ResourceServer server, RSAKey key, String client, String scope,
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

    private static void transfer(String operation, Path store, Path archive, String digest) throws Exception {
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
