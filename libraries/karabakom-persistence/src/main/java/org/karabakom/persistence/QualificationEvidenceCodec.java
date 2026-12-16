// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Transparent, bounded encoding of the existing immutable qualification evidence text. */
final class QualificationEvidenceCodec {
    static final int STORED_LIMIT = 131072;
    static final int EXPANDED_LIMIT = 1048576;
    private static final String PREFIX = "gzip+base64:v1:";
    private QualificationEvidenceCodec() {}

    static String encode(String evidence) {
        if (evidence == null || evidence.length() > EXPANDED_LIMIT)
            throw new IllegalArgumentException("INVALID_QUALIFICATION");
        if (evidence.length() <= STORED_LIMIT) return evidence;
        byte[] source = evidence.getBytes(StandardCharsets.UTF_8);
        if (source.length > EXPANDED_LIMIT) throw new IllegalArgumentException("INVALID_QUALIFICATION");
        try {
            var bytes = new ByteArrayOutputStream();
            try (var gzip = new GZIPOutputStream(bytes)) { gzip.write(source); }
            String encoded = PREFIX + source.length + ":" + digest(source) + ":"
                    + Base64.getEncoder().encodeToString(bytes.toByteArray());
            if (encoded.length() > STORED_LIMIT) throw new IllegalArgumentException("INVALID_QUALIFICATION");
            return encoded;
        } catch (IOException failure) { throw new IllegalStateException("QUALIFICATION_ENCODING_UNAVAILABLE",failure); }
    }

    static String decode(String stored) {
        if (stored == null || stored.length() > STORED_LIMIT)
            throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        if (!stored.startsWith(PREFIX)) {
            if (stored.startsWith("gzip+base64:"))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            return stored;
        }
        try {
            int first = stored.indexOf(':',PREFIX.length());
            int second = stored.indexOf(':',first+1);
            if (first < 0 || second < 0) throw new IllegalArgumentException();
            String size = stored.substring(PREFIX.length(),first);
            if (!size.matches("[1-9][0-9]{0,6}")) throw new IllegalArgumentException();
            int expected = Integer.parseInt(size);
            if (expected <= STORED_LIMIT || expected > EXPANDED_LIMIT) throw new IllegalArgumentException();
            String expectedDigest = stored.substring(first+1,second);
            if (!expectedDigest.matches("[0-9a-f]{64}")) throw new IllegalArgumentException();
            String payload = stored.substring(second+1);
            byte[] compressed = Base64.getDecoder().decode(payload);
            if (!Base64.getEncoder().encodeToString(compressed).equals(payload))
                throw new IllegalArgumentException();
            if (compressed.length == 0 || compressed.length > STORED_LIMIT)
                throw new IllegalArgumentException();
            var output = new ByteArrayOutputStream(Math.min(expected,8192));
            try (var gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = gzip.read(buffer)) != -1) {
                    if (output.size() + count > expected || output.size() + count > EXPANDED_LIMIT)
                        throw new IllegalArgumentException();
                    output.write(buffer,0,count);
                }
            }
            byte[] original = output.toByteArray();
            if (original.length != expected || !digest(original).equals(expectedDigest))
                throw new IllegalArgumentException();
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(original)).toString();
        } catch (IOException | IllegalArgumentException failure) {
            throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE",failure);
        }
    }

    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
