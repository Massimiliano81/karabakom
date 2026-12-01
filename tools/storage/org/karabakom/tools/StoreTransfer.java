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

/** Offline format-1 store transfer for trusted administrators. Run export on a cold
 * backup copy with the original Jena classpath. Restore writes only a new directory
 * with the destination runtime. All named graphs participate, including the private
 * registration and snapshot indexes. Verify compares the entire dataset up to blank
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

        Path directory = Path.of(args[1]);
        Path archive = Path.of(args[2]);
        Path marker = directory.resolve("karabakom.store");
        Path data = directory.resolve("database");
        if (restore) {
            Files.createDirectory(directory);
            Files.createDirectory(data);
        } else if (!Files.isDirectory(data) || !MARKER.equals(Files.readString(marker))) {
            throw new IOException("Missing format-1 backup");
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
                                checkDigest(args[3], hash);
                            });
                        } else {
                            verify(database, input, args[3], hash);
                        }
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
