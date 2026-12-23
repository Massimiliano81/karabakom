// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import com.google.gson.JsonParser;
import org.apache.jena.query.Dataset;
import org.apache.jena.rdf.model.Model;
import org.karabakom.setup.AiMaterial;
import org.karabakom.setup.Installation;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.*;

/** Per-owner AI custody. A clean marker is consumed before enabling use and
 * replaced only on orderly close. A mismatch quarantines AI without denying
 * ordinary store ownership or emergency credential removal. */
public final class AiCustody {
    private static final String GRAPH = "urn:karabakom:storage:ai-custody";
    private static final String STATE = "urn:karabakom:storage:ai-providers";
    private Dataset dataset;
    private String installation, epoch, fingerprint;
    private Path root;
    private boolean ready;
    private long allocations;
    private String ledgerDigest;

    AiCustody() {}

    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(); }
    }

    private static String single(Model graph) {
        if (graph.size() != 1) throw locked();
        return graph.listStatements().nextStatement().getString();
    }

    private String stateHash() {
        Model graph = dataset.getNamedModel(STATE);
        return hash((graph.isEmpty() ? "" : single(graph)).getBytes(UTF_8));
    }

    private static byte[] read(Path path, int max) throws Exception {
        AiMaterial.check(path);
        if (!Files.isRegularFile(path) || Files.size(path) > max) throw locked();
        return Files.readAllBytes(path);
    }

    private static byte[] material(String version) throws Exception {
        Path path = AiMaterial.directory("keys").resolve(UUID.fromString(version).toString());
        byte[] key = read(path, 32);
        if (key.length != 32) throw locked();
        return key;
    }

    private byte[] key() throws Exception {
        if (!ready) throw locked();
        byte[] key = material(epoch);
        if (hash(key).equals(fingerprint)) return key;
        Arrays.fill(key, (byte) 0);
        throw locked();
    }

    private static IllegalStateException locked() {
        return new IllegalStateException("AI_CUSTODY_UNAVAILABLE");
    }

    private Path registry() {
        return root.resolve(epoch + ".ivs");
    }

    private byte[] registryBytes() throws Exception {
        byte[] bytes = read(registry(), 12_000_000);
        if (bytes.length % 12 != 0) throw locked();
        return bytes;
    }

    private byte[] burn(Path ledger, long allocations) throws Exception {
        byte[] previous = read(ledger, 12_000_000);
        if ((ledger.equals(registry()) && !hash(previous).equals(ledgerDigest))
                || previous.length != 12 * allocations || allocations >= 999999) throw locked();
        byte[] nonce = AiEnvelope.random(12);
        for (int i = 0; i < previous.length; i += 12)
            if (Arrays.equals(previous, i, i + 12, nonce, 0, 12)) throw locked();
        try (var file = FileChannel.open(ledger, WRITE, APPEND, LinkOption.NOFOLLOW_LINKS)) {
            var bytes = ByteBuffer.wrap(nonce);
            while (bytes.hasRemaining()) file.write(bytes);
            file.force(true);
        }

        if (ledger.equals(registry()))
            ledgerDigest = hash(ByteBuffer.allocate(previous.length + 12).put(previous).put(nonce).array());
        return nonce;
    }

    synchronized void open(Dataset owner) {
        dataset = owner;
        try {
            String checkpoint = dataset.calculateRead(() -> {
                var graph = dataset.getNamedModel(GRAPH);
                var markers = graph.listObjectsOfProperty(graph.createResource(GRAPH), graph.createProperty(GRAPH)).toList();
                if (markers.size() != 1) throw locked();
                String value = markers.getFirst().asLiteral().getString();
                if (!value.endsWith("|" + stateHash())) throw locked();
                return value;
            });
            String[] fields = checkpoint.split("[|]");
            installation = UUID.fromString(fields[0]).toString();
            epoch = UUID.fromString(fields[1]).toString();
            fingerprint = fields[2];
            root = AiMaterial.directory("checkpoints");
            byte[] registry = registryBytes();
            if (!hash(registry).equals(fields[3])) throw locked();
            allocations = registry.length / 12;
            ledgerDigest = hash(registry);
            Path marker = root.resolve("clean");
            if (!MessageDigest.isEqual(read(marker, 1024), checkpoint.getBytes(UTF_8))) throw locked();
            byte[] master = material(epoch);
            try { if (!hash(master).equals(fingerprint)) throw locked(); }
            finally { Arrays.fill(master, (byte) 0); }
            try (var file = FileChannel.open(marker, WRITE, LinkOption.NOFOLLOW_LINKS)) {
                file.truncate(0);
                file.force(true);
            }
            Files.delete(marker);
            AiMaterial.forceDirectory(root);
            ready = true;
        } catch (Exception unavailable) { ready = false; }
    }

    synchronized void seal(Dataset owner) {
        if (!ready || dataset != owner) return;
        ready = false;
        try {
            byte[] registry = registryBytes();
            if (!hash(registry).equals(ledgerDigest) || registry.length != allocations * 12) throw locked();
            String prefix = String.join("|", installation, epoch, fingerprint, hash(registry),
                    HexFormat.of().formatHex(AiEnvelope.random(32)), Instant.now().toString());
            String marker = dataset.calculateWrite(() -> {
                String value = prefix + "|" + stateHash();
                replaceMarker(value);
                return value;
            });
            AiMaterial.publish(root.resolve("clean"), marker.getBytes(UTF_8));
        } catch (Exception unavailable) {
            System.err.println("AI_CUSTODY_SEAL_FAILED");
        }
    }

    private void replaceMarker(String value) {
        var model = dataset.getNamedModel(GRAPH);
        model.removeAll(model.createResource(GRAPH), model.createProperty(GRAPH), null);
        model.add(model.createResource(GRAPH), model.createProperty(GRAPH), value);
    }

    /** Returns the current wrapping epoch only after verifying key availability. */
    public synchronized String epoch() {
        try {
            Arrays.fill(key(), (byte) 0);
            return epoch;
        } catch (Exception unavailable) { throw locked(); }
    }

    /** Burns one nonce before encryption. Caller owns and wipes the input. */
    public synchronized String encrypt(String binding, byte[] secret) {
        try {
            byte[] key = key();
            try {
                String envelope = AiEnvelope.create(key, burn(registry(), allocations), installation, epoch, binding, secret);
                allocations++;
                verify(envelope, key, epoch, binding, secret);
                return envelope;
            } finally { Arrays.fill(key, (byte) 0); }
        } catch (Exception unavailable) { throw locked(); }
    }

    private void verify(String envelope, byte[] key, String version, String binding, byte[] secret) throws Exception {
        byte[] clear = AiEnvelope.read(envelope, key, installation, version, binding);
        try { if (!MessageDigest.isEqual(secret, clear)) throw locked(); }
        finally { Arrays.fill(clear, (byte) 0); }
    }

    /** Resolves only the expected binding. Caller must wipe the result on all exits. */
    public synchronized byte[] decrypt(String binding, String envelope) {
        try {
            byte[] key = key();
            try { return AiEnvelope.read(envelope, key, installation, epoch, binding); }
            finally { Arrays.fill(key, (byte) 0); }
        } catch (Exception unavailable) { throw locked(); }
    }

    /** Finalizes an unused epoch on an exclusively owned installation without AI state. */
    public synchronized void initialize(String version, Path escrow) {
        enroll("initialize", version, escrow);
    }

    private void enroll(String action, String version, Path escrow) {
        try {
            boolean rotate = action.equals("rotate");
            boolean initial = action.equals("initialize");
            if (rotate && !ready || initial && ready) throw locked();
            Path keys = AiMaterial.directory("keys");
            root = AiMaterial.directory("checkpoints");
            if (root.startsWith(keys) || keys.startsWith(root) || escrow.startsWith(keys)
                    || escrow.startsWith(root) || keys.startsWith(escrow.getParent()) || root.startsWith(escrow.getParent())
                    || Files.exists(root.resolve("clean"))) throw locked();
            AiMaterial.check(escrow.getParent());
            byte[] candidate = material(version);
            try {
                byte[] backup = read(escrow, 32);
                try { if (!MessageDigest.isEqual(candidate, backup)) throw locked(); }
                finally { Arrays.fill(backup, (byte) 0); }
                String id = !rotate ? UUID.randomUUID().toString() : installation;
                String next = hash(candidate);
                if (next.equals(fingerprint)) throw locked();
                Path ledger = root.resolve(UUID.fromString(version) + ".ivs");
                AiMaterial.publish(ledger, new byte[0]);
                long count = dataset.calculateWrite(() -> {
                    var history = dataset.getNamedModel(GRAPH);
                    if (history.isEmpty() != initial || history.containsResource(history.createResource(GRAPH + ":" + next)))
                        throw locked();
                    var state = dataset.getNamedModel(STATE);
                    long used = migrate(state, action, version, candidate, ledger);
                    replaceMarker("pending");
                    history.add(history.createResource(GRAPH + ":" + next), history.createProperty(GRAPH + ":audit"),
                            Instant.now() + " operator " + action + " " + id + " " + version);
                    // A failed commit or post-commit ledger read must never seal the old epoch.
                    ready = false;
                    return used;
                });
                ledgerDigest = hash(read(ledger, 12_000_000));
                allocations = count;
                installation = id;
                epoch = version;
                fingerprint = next;
                ready = true;
            } finally { Arrays.fill(candidate, (byte) 0); }
        } catch (Exception failure) { throw locked(); }
    }

    private long migrate(Model model, String action, String version, byte[] candidate, Path ledger) {
        if (model.isEmpty()) return 0;
        var state = JsonParser.parseString(single(model)).getAsJsonObject();
        boolean recover = action.equals("recover");
        boolean rotate = action.equals("rotate");
        long count = 0;
        if (recover) {
            state.remove("active");
            state.addProperty("activeVersion", 0);
            increment(state, "generation");
        }
        for (var item : state.getAsJsonObject("entries").entrySet()) {
            var entry = item.getValue().getAsJsonObject();
            if (recover) {
                entry.remove("envelope");
                entry.remove("grant");
                increment(entry, "version");
                increment(entry, "credentialVersion");
                entry.addProperty("verifiedAt", 0);
            } else if (entry.has("envelope")) {
                if (!rotate || !item.getKey().equals(entry.get("id").getAsString())) throw locked();
                String binding = String.join("|", item.getKey(), entry.get("credentialVersion").getAsString(),
                        "api-key", entry.get("grant").getAsString());
                String original = entry.get("envelope").getAsString();
                try {
                    byte[] prior = key();
                    try {
                        byte[] clear = AiEnvelope.read(original, prior, installation, epoch, binding);
                        try {
                            String replacement = AiEnvelope.rewrap(original, prior, candidate,
                                    burn(ledger, count++), installation, epoch, version, binding);
                            verify(replacement, candidate, version, binding, clear);
                            entry.addProperty("envelope", replacement);
                        } finally { Arrays.fill(clear, (byte) 0); }
                    } finally { Arrays.fill(prior, (byte) 0); }
                } catch (Exception failure) { throw locked(); }
            }
        }
        increment(state, "revision");
        model.removeAll();
        model.add(model.createResource(STATE), model.createProperty(STATE), state.toString());
        return count;
    }

    private static void increment(com.google.gson.JsonObject object, String field) {
        object.addProperty(field, Math.incrementExact(object.get(field).getAsLong()));
    }

    /** Exclusive CLI. Arguments are operation, verified installation, prepared
     * epoch UUID and path of an independently restored protected key copy. */
    public static void main(String[] args) {
        if (args.length != 4 || !Set.of("initialize", "rotate", "recover").contains(args[0])) throw locked();
        try {
            var installation = new Installation(Path.of(args[1]));
            installation.verify();
            try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
                store.custody().enroll(args[0], args[2], Path.of(args[3]));
            }
            if (!Files.isRegularFile(AiMaterial.directory("checkpoints").resolve("clean"))) throw locked();
            System.out.println("AI custody sealed");
        } catch (Exception failure) { throw locked(); }
    }
}
