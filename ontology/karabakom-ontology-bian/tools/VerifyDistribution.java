// SPDX-License-Identifier: Apache-2.0
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/** Checks a source or packaged BIAN directory against the reviewed public edition. */
class VerifyDistribution {
    // This external pin covers the decision, notices and every admitted byte.
    private static final String INDEX = "863ab0efbe4d73270d5d0c3e196a477b81b12aca607f7fa7f601df9f1efb494f";

    private static String digest(Path file) throws IOException, NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    /** Verifies each directory supplied by the release build or source publisher. */
    public static void main(String[] directories) throws Exception {
        if (directories.length == 0) throw new IllegalArgumentException("Supply a BIAN directory");
        for (String directory : directories) {
            Path root = Path.of(directory);
            Path index = root.resolve("SHA256SUMS");
            if (!digest(index).equals(INDEX)) throw new IOException("Unreviewed checksum index: " + index);
            Map<String, String> expected = new HashMap<>();
            expected.put("SHA256SUMS", INDEX);
            for (String line : Files.readAllLines(index)) expected.put(line.substring(66), line.substring(0, 64));
            try (var paths = Files.walk(root)) {
                for (Path path : paths.toList()) {
                    if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) continue;
                    String name = root.relativize(path).toString().replace('\\', '/');
                    String hash = expected.remove(name);
                    if (hash == null || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || !hash.equals(digest(path)))
                        throw new IOException("Unexpected or modified resource: " + path);
                }
            }
            if (!expected.isEmpty()) throw new IOException("Missing resources: " + expected.keySet());
        }
    }
}
