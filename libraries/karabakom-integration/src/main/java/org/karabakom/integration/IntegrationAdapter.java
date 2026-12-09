// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Compiled translator for sanitized, bounded local evidence. Implementations must be
 * deterministic and side-effect free. They receive neither credentials nor service handles. */
public interface IntegrationAdapter {
    /** Stable implementation identity and normalization version. */
    record Identity(String id, String version) {
        public Identity { id = token(id); version = token(version); }
    }

    /** Exact source type, metadata format and dialect accepted together. */
    record Format(String sourceType, String mediaType, String version) {
        public Format { sourceType = token(sourceType); mediaType = token(mediaType); version = token(version); }
    }

    /** Machine-readable finding. Pointers are source-local structural identifiers. */
    record Diagnostic(Severity severity, String code, String pointer, boolean retryable,
                      String document, String section, String remediation) {
        /** Legacy findings carry their original structural pointer and code. */
        public Diagnostic(Severity severity,String code,String pointer,boolean retryable) {
            this(severity,code,pointer,retryable,null,null,null);
        }
        public Diagnostic { Objects.requireNonNull(severity); code = token(code); pointer = token(pointer); }
    }
    /** Distinguishes loss of fidelity from an input that cannot produce a draft. */
    enum Severity { MISSING, UNSUPPORTED, INVALID }

    /** A null candidate represents rejection. Loss of fidelity must be reported explicitly. */
    record Result(TechnicalMetadata candidate, List<Diagnostic> diagnostics) {
        public Result {
            diagnostics = List.copyOf(diagnostics);
            if (diagnostics.size() > 128 || candidate == null && diagnostics.isEmpty()
                    || candidate != null && diagnostics.stream().anyMatch(d -> d.severity() == Severity.INVALID))
                throw new IllegalArgumentException("Invalid normalization result");
        }
    }

    /** Identifies the code that produced a technical revision. */
    Identity identity();
    /** Declares exact supported input profiles. */
    Set<Format> formats();
    /** Translates a bounded local document. Never resolve external references. */
    Result normalize(Format format, String document);

    /** Normalize exact acquired UTF-8 bytes as private technical evidence. The caller must
     * authorize and pin the source before invoking this method. No governed write occurs. */
    default NormalizedTechnicalContract normalizeContract(ContractSource source, String revision,
            byte[] acquiredBytes) {
        Objects.requireNonNull(source); Objects.requireNonNull(acquiredBytes);
        if (!source.adapter().equals(identity()) || !formats().contains(source.format()))
            throw new IllegalArgumentException("SOURCE_ADAPTER_CONFLICT");
        String document;
        try {
            document = java.nio.charset.StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(acquiredBytes)).toString();
        } catch (java.nio.charset.CharacterCodingException invalid) {
            throw new IllegalArgumentException("INVALID_UTF8_DOCUMENT", invalid);
        }
        String digest = NormalizedTechnicalContract.sha256(acquiredBytes);
        return NormalizedTechnicalContract.from(new ContractRevision(source, revision, digest,
                identity(), "", normalize(source.format(), document)), acquiredBytes);
    }

    /** Validate a bounded structural identifier before using it as provenance. */
    static String token(String value) {
        if (value == null || !value.matches("[a-zA-Z0-9._/+:#-]{1,128}"))
            throw new IllegalArgumentException("Invalid technical identifier");
        return value;
    }
}
