// SPDX-License-Identifier: Apache-2.0
package org.karabakom.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Resolves only public RSA verification keys from a regular local file beside
 * the trusted installation configuration. A single synchronized refresh replaces
 * the entire key set. Unknown identifiers never trigger reads within a cache
 * interval and a failed refresh publishes an empty set for the same interval. */
final class VerificationKeys {
    private final Path file;
    private boolean unavailable;
    private Instant refresh = Instant.MIN;
    private Map<String,RSAKey> keys = Map.of();

    VerificationKeys(Path file) { this.file = file; }

    synchronized RSAKey resolve(String kid, Instant now) {
        if (!now.isBefore(refresh)) {
            keys = Map.of();
            refresh = now.plusSeconds(30);
            try {
                keys = read();
                unavailable = keys.isEmpty();
            } catch (Exception invalid) {
                unavailable = true;
                // All failures share the empty cache and retry deadline.
            }
        }
        var key = keys.get(kid);
        if (unavailable) throw new SecurityException("KEY_SOURCE_UNAVAILABLE");
        if (key == null) throw new SecurityException("KEY_UNAVAILABLE");
        return key;
    }

    synchronized void requireAvailable(Instant now) throws java.io.IOException {
        try {
            keys = read();
            unavailable = keys.isEmpty();
            if (keys.isEmpty()) throw new IllegalArgumentException();
            refresh = now.plusSeconds(30);
        } catch (Exception invalid) {
            keys = Map.of();
            unavailable = true;
            throw new java.io.IOException("No usable local verification keys");
        }
    }

    static Set<String> inspect(Path path) throws java.io.IOException {
        try {
            var result = new VerificationKeys(path).read();
            if (result.isEmpty()) throw new IllegalArgumentException();
            return Set.copyOf(result.keySet());
        } catch (Exception invalid) { throw new java.io.IOException("No usable local verification keys"); }
    }

    private Map<String,RSAKey> read() throws Exception {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IllegalArgumentException();
        byte[] bytes;
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) { bytes = input.readNBytes(65537); }
        if (bytes.length > 65536) throw new IllegalArgumentException();
        var document = com.nimbusds.jose.util.JSONObjectUtils.parse(new String(bytes, StandardCharsets.UTF_8));
        if (!(document.get("keys") instanceof List<?> entries) || entries.size() > 32)
            throw new IllegalArgumentException();
        Map<String,RSAKey> result = new HashMap<>();
        for (var entry : entries) {
            if (!(entry instanceof Map<?,?> object) || !Set.of("n","e","kid","kty","alg","use","key_ops").containsAll(object.keySet()))
                throw new IllegalArgumentException();
            Map<String,Object> fields = new HashMap<>();
            object.forEach((k,v) -> fields.put((String) k,v));
            var parsed = JWK.parse(fields);
            if (!(parsed instanceof RSAKey key) || key.isPrivate() || key.size() < 2048 || key.size() > 4096
                    || !JWSAlgorithm.RS256.equals(key.getAlgorithm()) || !KeyUse.SIGNATURE.equals(key.getKeyUse())
                    || (key.getKeyOperations() != null && !Set.of(KeyOperation.VERIFY).equals(key.getKeyOperations()))
                    || key.getKeyID() == null || !key.getKeyID().matches("[A-Za-z0-9_-]{1,128}")
                    || result.put(key.getKeyID(), key) != null)
                throw new IllegalArgumentException();
        }
        return Map.copyOf(result);
    }

}
