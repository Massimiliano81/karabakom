// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.*;
import org.karabakom.engine.SemanticEngine;

/** File-based installation service. Each operation reads fresh intent from its
 * explicit directory. Apply publishes a fully validated candidate in one atomic
 * move. Startup owns an independent engine snapshot until the caller closes it.
 * The local classpath must remain stable during an operation. */
public final class Installation {
    private final Path yaml;
    private final Path lock;

    /** Binds this service to an existing administrator-owned directory. */
    public Installation(Path directory) {
        yaml = directory.resolve("karabakom.yaml");
        lock = directory.resolve("karabakom.lock.json");
    }

    /** Returns advertised local metadata without opening an ontology. */
    public String list() throws IOException {
        return Inventory.JSON.toJson(Inventory.advertised());
    }

    /** Resolves and validates the proposed composition without writing either file. */
    public String plan() throws IOException {
        try (var loaded = new Composition(Intent.read(yaml)).open()) { return loaded.lockJson(); }
    }

    /** Returns the accepted lock after checking its format. */
    public String show() throws IOException {
        if (!Files.exists(lock)) throw new IOException("Missing " + lock + ". Apply the setup configuration first.");
        String text = Files.readString(lock);
        var object = JsonParser.parseString(text).getAsJsonObject();
        if (!object.has("lockVersion") || !object.get("lockVersion").toString().equals("1"))
            throw new IOException("Unsupported lock format in " + lock);
        return text;
    }

    /** Replaces the lock only after a same-directory candidate round trip. */
    public String apply() throws IOException {
        String candidate = plan();
        Path temp = Files.createTempFile(lock.toAbsolutePath().getParent(), "karabakom-lock-", ".tmp");
        try {
            Files.writeString(temp, candidate);
            String read = Files.readString(temp);
            if (!candidate.equals(read) || !JsonParser.parseString(read).getAsJsonObject().has("compositionIdentity"))
                throw new IOException("Incomplete candidate lock");
            Files.move(temp, lock, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return candidate;
        } finally { Files.deleteIfExists(temp); }
    }

    /** Verifies all pinned inputs and returns the verified composition identity. */
    public String verify() throws IOException {
        try (var result = startup()) { return result.identity(); }
    }

    /** Opens the accepted snapshot, failing closed on stale intent or resources. */
    public Loaded startup() throws IOException {
        String accepted = show();
        var metadata = JsonParser.parseString(accepted).getAsJsonObject();
        var intent = Intent.read(yaml);
        if (!metadata.has("configurationDigest") || !metadata.get("configurationDigest").getAsString()
                .equals(Composition.identity(Inventory.JSON.toJsonTree(intent))))
            throw new IOException("YAML differs from accepted intent. Apply the desired configuration first.");
        var loaded = new Composition(intent).open();
        if (accepted.equals(loaded.lockJson())) return loaded;
        loaded.close();
        var pinned = metadata.getAsJsonObject("resources");
        var current = JsonParser.parseString(loaded.lockJson()).getAsJsonObject().getAsJsonObject("resources");
        if (pinned != null) {
            for (var entry : pinned.entrySet())
                if (!entry.getValue().equals(current.get(entry.getKey())))
                    throw new IOException(entry.getKey() + " differs from accepted resource digest");
        }
        throw new IOException("Composition differs from accepted lock. Restore pinned resources or explicitly apply the desired configuration.");
    }

    /** Owns the engine produced by verification and its deterministic composition
     * identity. Closing this handle releases the underlying Knowledge Graph. */
    public record Loaded(SemanticEngine engine, String identity, String lockJson) implements AutoCloseable {
        /** Releases the engine snapshot. */
        @Override public void close() { engine.close(); }
    }
}
