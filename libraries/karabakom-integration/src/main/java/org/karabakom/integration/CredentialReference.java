// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;

/** Installation-owned bearer reference. Only a granted acquisition can resolve it.
 * Mounted roots and their parent directories must be writable only by trusted secret provisioners. */
public sealed interface CredentialReference {
    /** Exact environment key selected at installation. */
    record Environment(String name) implements CredentialReference {
        public Environment {
            if (name == null || !name.matches("[A-Z_][A-Z0-9_]{0,127}"))
                throw new IllegalArgumentException("INVALID_REFERENCE");
        }
    }

    /** Single named file under a dedicated trusted mount. Projection symlinks may resolve inside that mount. */
    record Mounted(Path root, String key) implements CredentialReference {
        public Mounted {
            if (root == null || !root.isAbsolute() || key == null || !key.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,127}"))
                throw new IllegalArgumentException("INVALID_REFERENCE");
            root = root.normalize();
        }
    }
}

/** Resolves only the reference bound to a verified connection. The transport clears the returned bytes. */
final class CredentialResolver {
    private CredentialResolver() {}

    static byte[] bearer(CredentialReference reference, int limit) throws IOException {
        byte[] bytes;
        if (reference instanceof CredentialReference.Environment env) {
            String value = System.getenv(env.name());
            if (value == null) throw new IOException("CREDENTIAL_MISSING");
            if (value.length() > limit || !StandardCharsets.US_ASCII.newEncoder().canEncode(value))
                throw new IOException("CREDENTIAL_INVALID");
            bytes = value.getBytes(StandardCharsets.US_ASCII);
        } else {
            var mounted = (CredentialReference.Mounted) reference;
            try {
                Path root = mounted.root().toRealPath();
                Path file = root.resolve(mounted.key()).toRealPath();
                if (!file.startsWith(root) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                    throw new IOException();
                try (var stream = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                    bytes = stream.readNBytes(limit + 1);
                }
            } catch (NoSuchFileException missing) { throw new IOException("CREDENTIAL_MISSING"); }
            catch (IOException | SecurityException invalid) { throw new IOException("CREDENTIAL_INVALID"); }
        }
        boolean valid = bytes.length > 0 && bytes.length <= limit;
        for (byte b : bytes) valid &= b > 32 && b < 127;
        if (!valid) {
            Arrays.fill(bytes, (byte) 0);
            throw new IOException("CREDENTIAL_INVALID");
        }
        return bytes;
    }
}
