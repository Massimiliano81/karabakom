// SPDX-License-Identifier: Apache-2.0
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Checks immutable acquisition bytes across historical export, reopen and restore. */
class AcquisitionCompatibilityCheck {
    private static final UUID SOURCE = UUID.fromString("d84bc2b9-d953-4ed8-9725-7abb4d10f658");
    private static final UUID ATTEMPT = UUID.fromString("199eb920-263f-4de5-b498-5d8a214e0370");
    private static final byte[] EVIDENCE = "AR.4 immutable acquisition fixture".getBytes(StandardCharsets.UTF_8);

    public static void main(String[] args) throws Exception {
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(EVIDENCE));
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(new Installation(Path.of(args[1])))) {
            if (args[0].equals("seed")) {
                store.createSource(() -> "compatibility-owner", SOURCE, "ar4-compatibility");
                store.recordAcquisition(() -> "compatibility-owner", SOURCE, "ar4-compatibility",
                        ATTEMPT, "ar4-immutable-receipt", digest, EVIDENCE.clone());
            } else if (!args[0].equals("verify")) {
                throw new IllegalArgumentException("Expected seed or verify");
            }
            if (!Arrays.equals(EVIDENCE,
                    store.readEvidence(() -> "compatibility-owner", SOURCE, ATTEMPT, digest))) {
                throw new AssertionError("Historical immutable acquisition bytes changed");
            }
        }
    }
}
