// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.security.*;
import java.util.HexFormat;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.regex.Pattern;

/** Frozen registration-v1 envelope. Safe to share and replay concurrently. Persist the
 * version, composition, key and original bytes together before the first send. Restore
 * using the same constructor, checking the recorded fingerprint before transmission. */
public final class PreparedRegistration {
    /** Fixed protocol version bound into every fingerprint. */
    public static final String VERSION = "1";
    /** Fixed UTF-8 N-Quads media type used by the server fingerprint. */
    public static final String MEDIA = "application/n-quads";
    private static final String UNICODE_ESCAPE = "\\\\(?:u[0-9A-Fa-f]{4}|U[0-9A-Fa-f]{8})";
    private static final String IRI = "<[A-Za-z][A-Za-z0-9+.\\-]*:(?:[^<>\"{}|^\\x60\\\\\\x00-\\x20]++|" + UNICODE_ESCAPE + ")*+>";
    private static final String LITERAL = "\"(?:[^\"\\\\\\r\\n]++|\\\\[tbnrf\"'\\\\]|" + UNICODE_ESCAPE
            + ")*+\"(?:@[A-Za-z]++(?:-[A-Za-z0-9]++)*+|\\^\\^" + IRI + ")?";
    private static final Pattern QUAD = Pattern.compile("[ \\t]*" + IRI + "[ \\t]+" + IRI + "[ \\t]+(?:"
            + IRI + "|" + LITERAL + ")[ \\t]+<urn:registration:(?:assertions|governance)>[ \\t]*\\.[ \\t]*(?:#.*)?");
    private final String composition, key, digest, fingerprint;
    private final byte[] payload;
    private final int quadCount;

    /** Freeze caller-owned N-Quads. The server verifies RDF grammar and semantic admission. */
    public PreparedRegistration(String composition, String key, byte[] document) {
        ProviderConfiguration.checkComposition(composition);
        if (key == null || !key.matches("[A-Za-z0-9_-]{1,96}")) throw new IllegalArgumentException("Invalid key");
        if (document.length == 0 || document.length > 131072) throw new IllegalArgumentException("Invalid payload size");
        this.payload = document.clone();
        try {
            String rdf = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(payload)).toString();
            int count = 0;
            for (String line : rdf.lines().toList()) {
                if (line.length() > 8192) throw new IllegalArgumentException("Excessive line length");
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                if (++count > 512 || !QUAD.matcher(line).matches())
                    throw new IllegalArgumentException("Expected bounded registration N-Quads");
            }
            if (count == 0 || rdf.contains("<<"))
                throw new IllegalArgumentException("Invalid registration document");
            quadCount = count;
        } catch (CharacterCodingException invalid) { throw new IllegalArgumentException("Invalid UTF-8"); }
        this.composition = composition;
        this.key = key;
        this.digest = hash(payload);
        this.fingerprint = hash(String.join("\n", "submit", VERSION, composition, MEDIA, digest)
                .getBytes(StandardCharsets.US_ASCII));
    }
    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    /** Exact installation identity. */
    public String composition() { return composition; }
    /** Caller-assigned retry key. */
    public String key() { return key; }
    /** Independent copy for durable storage or transport. */
    public byte[] payload() { return payload.clone(); }
    /** SHA-256 of exactly the supplied bytes. */
    public String digest() { return digest; }
    /** Server-compatible request fingerprint. */
    public String fingerprint() { return fingerprint; }
    int byteCount() { return payload.length; }
    int quadCount() { return quadCount; }
}
