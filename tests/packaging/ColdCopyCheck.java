// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import org.karabakom.persistence.Tdb2KnowledgeStore;

/** Run from repository root with a disposable private work directory. */
public final class ColdCopyCheck {
    private static void refuse(Path src, Path dest, String digest) throws Exception {
        try {
            ColdCopy.copy(src, dest, digest);
            throw new AssertionError("Unexpected success");
        } catch (IOException | java.nio.channels.OverlappingFileLockException expected) {
            // Expected refusal.
        }
    }

    public static void main(String[] args) throws Exception {
        Path work = Path.of(args[0]);
        Path source = Files.createDirectory(work.resolve("source"));
        Path backup = Files.createDirectory(work.resolve("backup"));
        Path recovered = Files.createDirectory(work.resolve("recovered"));
        Files.writeString(source.resolve("karabakom.yaml"), Files.readString(Path.of("config/security.example.yaml"))
                + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(source);
        installation.apply();
        String issuer = "https://identity.example.org/machines";
        var now = Instant.parse("2026-01-01T10:00:00Z");
        String identity;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            identity = store.registerHuman(issuer, "fixture", "Test", "test@example.org", now).id().toString();
            refuse(source, backup, null);
        }
        var pending = Files.createFile(source.resolve("initial-admin-secret.txt"));
        refuse(source, backup, null);
        Files.delete(pending);
        var link = Files.createSymbolicLink(source.resolve("outside"), work);
        refuse(source, backup, null);
        Files.delete(link);
        var alias = Files.createLink(source.resolve("alias"), source.resolve("karabakom.yaml"));
        refuse(source, backup, null);
        Files.delete(alias);
        String digest = ColdCopy.copy(source, backup, null);
        refuse(source, backup, null);
        refuse(backup, recovered, "0".repeat(64));
        var lock = backup.resolve("karabakom.lock.json");
        var bytes = Files.readAllBytes(lock);
        Files.writeString(lock, "changed");
        refuse(backup, recovered, digest);
        try (var entries = Files.list(recovered)) {
            if (entries.findAny().isPresent()) throw new AssertionError("Wrote before verification");
        }
        Files.write(lock, bytes);
        if (!ColdCopy.copy(backup, recovered, digest).equals(digest)) throw new AssertionError();
        refuse(backup, recovered, digest);
        try (var store = Tdb2KnowledgeStore.openOwned(new Installation(recovered))) {
            var user = store.humanUser(issuer, "fixture").orElseThrow();
            if (!identity.equals(user.id().toString()) || !now.equals(user.registeredAt())) throw new AssertionError();
        }
        System.out.println("Cold copy, refusal checks and persisted identity passed");
    }
}
