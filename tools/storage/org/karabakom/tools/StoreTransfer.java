// SPDX-License-Identifier: Apache-2.0
package org.karabakom.tools;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import org.apache.jena.query.*;
import org.apache.jena.riot.*;
import org.apache.jena.sparql.util.IsoMatcher;
import org.apache.jena.system.Txn;
import org.apache.jena.tdb2.TDB2Factory;

/** Offline transfer of Karabakom TDB2 directories for trusted administrators. Run export on a cold
 * backup copy with the original Jena classpath. Restore writes only a new directory
 * with the destination runtime. All named graphs participate, including the private
 * workspace, registration and snapshot indexes. Verify compares the entire dataset up to blank
 * node renaming and requires memory for the trusted archive. Never run on live data. */
public final class StoreTransfer {
    private static final String MARKER = "Karabakom TDB2 store 1\n";

    /** Arguments are export|restore|verify, store directory, archive path, and for
     * restore/verify the expected SHA-256 printed by export. A failed transfer must
     * be investigated before reattempting in another fresh destination. */
    public static void main(String[] args) throws Exception {
        if (args.length < 3) throw new IllegalArgumentException("Expected operation, store directory and archive");
        String operation = args[0];
        boolean restore = operation.equals("restore");
        boolean export = operation.equals("export");
        if ((!export && !restore && !operation.equals("verify")) || args.length != (export ? 3 : 4))
            throw new IllegalArgumentException("Invalid transfer arguments");
        transfer(Path.of(args[1]), Path.of(args[2]), export ? null : args[3], restore, export, null);
    }

    /** Restore exclusively into a fresh configured directory after verifying the destination installation. */
    static void upgrade(Path directory, Path archive, String digest, String target) throws Exception {
        transfer(directory, archive, digest, true, false, target);
    }

    private static void transfer(Path directory, Path archive, String digest, boolean restore,
            boolean export, String target) throws Exception {
        Path marker = directory.resolve("karabakom.store");
        Path data = directory.resolve("database");
        if (restore) {
            Files.createDirectory(directory);
            Files.createDirectory(data);
        } else if (!Files.isDirectory(data) || !MARKER.equals(Files.readString(marker))) {
            throw new IOException("Missing Karabakom TDB2 backup");
        }

        try (var channel = FileChannel.open(marker, restore ? StandardOpenOption.CREATE_NEW : StandardOpenOption.READ,
                     StandardOpenOption.WRITE); var lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Store already owned");
            var database = TDB2Factory.connectDataset(data.toString());
            try {
                var hash = MessageDigest.getInstance("SHA-256");
                if (export) {
                    try (var output = new DigestOutputStream(Files.newOutputStream(archive, StandardOpenOption.CREATE_NEW), hash)) {
                        Txn.executeRead(database, () -> RDFDataMgr.write(output, database, Lang.NQUADS));
                    }
                    System.out.println(HexFormat.of().formatHex(hash.digest()));
                } else {
                    try (var input = new DigestInputStream(Files.newInputStream(archive), hash)) {
                        if (restore) {
                            Txn.executeWrite(database, () -> {
                                RDFDataMgr.read(database, input, Lang.NQUADS);
                                checkDigest(digest, hash);
                            });
                        } else {
                            verify(database, input, digest, hash);
                        }
                    }
                    if (target != null) {
                        try (var input = new DigestInputStream(Files.newInputStream(archive), hash)) {
                            verify(database, input, digest, hash);
                        }
                        var duration = transitions("/META-INF/karabakom/aggregation-duration-upgrades.properties");
                        var currentDuration = transitions("/META-INF/karabakom/aggregation-duration-current-upgrades.properties");
                        var ontology = transitions("/META-INF/karabakom/interface-extension-upgrades.properties");
                        if (duration.isEmpty() && currentDuration.isEmpty() && ontology.isEmpty())
                            throw new IOException("Missing edition upgrade inventory");
                        Txn.executeWrite(database, () -> adoptEdition(database, duration, currentDuration, ontology, target));
                    }
                }
            } finally { database.close(); }
            // An incomplete restore must never acquire a valid application marker.
            if (restore) {
                var bytes = java.nio.charset.StandardCharsets.US_ASCII.encode(MARKER);
                while (bytes.hasRemaining()) channel.write(bytes);
                channel.force(true);
            }
        }
    }

    /** Establish the new edition only in the verified, freshly restored destination. Old
     * snapshot records keep their original bytes. The new head inherits membership from
     * the previous head, and its own composition distinguishes it from the historical lineage. */
    private static java.util.Properties transitions(String resource) throws IOException {
        var result = new java.util.Properties();
        try (var input = StoreTransfer.class.getResourceAsStream(resource)) {
            if (input != null) result.load(input);
        }
        return result;
    }

    private static void adoptEdition(Dataset database, java.util.Properties duration,
            java.util.Properties currentDuration, java.util.Properties ontology, String target) {
        String ns = "urn:karabakom:storage:";
        var index = database.getNamedModel(ns + "index");
        var root = index.getResource(ns + "store");
        var composition = index.getProperty(ns + "composition");
        var previous = index.getProperty(ns + "previousComposition");
        var current = index.getProperty(ns + "current");
        var bindings = root.listProperties(composition).toList();
        if (bindings.size() != 1 || root.hasProperty(previous))
            throw new IllegalStateException("Expected an original store composition");
        String source = bindings.getFirst().getString();
        if (!target.equals(duration.getProperty(source)) && !target.equals(currentDuration.getProperty(source))
                && !target.equals(ontology.getProperty(source)))
            throw new IllegalStateException("Unqualified composition transition");
        String parent = root.getRequiredProperty(current).getString();
        var original = index.getResource(ns + java.util.UUID.fromString(parent));
        original.getRequiredProperty(index.getProperty(ns + "created"));
        var id = java.util.UUID.randomUUID();
        var head = index.getResource(ns + id);
        head.addProperty(index.getProperty(ns + "parent"), parent)
                .addProperty(index.getProperty(ns + "created"), java.time.Instant.now().toString())
                .addProperty(composition, target);
        for (String name : java.util.List.of("active", "reference")) {
            var property = index.getProperty(ns + name);
            for (var member : original.listProperties(property).toList()) head.addProperty(property, member.getObject());
        }
        root.removeAll(current).addProperty(current, id.toString());
        root.removeAll(composition).addProperty(composition, target).addProperty(previous, source);
    }

    private static void verify(Dataset database, InputStream input, String digest, MessageDigest hash) throws IOException {
        var expected = DatasetFactory.create();
        try {
            RDFDataMgr.read(expected, input, Lang.NQUADS);
            checkDigest(digest, hash);
            if (!Txn.calculateRead(database, () -> IsoMatcher.isomorphic(database.asDatasetGraph(), expected.asDatasetGraph())))
                throw new IOException("Stored dataset differs from archive");
        } finally { expected.close(); }
    }

    private static void checkDigest(String expected, MessageDigest hash) {
        if (!HexFormat.of().formatHex(hash.digest()).equals(expected)) throw new IllegalArgumentException("Archive digest mismatch");
    }
}
