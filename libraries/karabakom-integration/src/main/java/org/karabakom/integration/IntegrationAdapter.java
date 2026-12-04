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

    /** Validate a bounded structural identifier before using it as provenance. */
    static String token(String value) {
        if (value == null || !value.matches("[a-zA-Z0-9._/+:#-]{1,128}"))
            throw new IllegalArgumentException("Invalid technical identifier");
        return value;
    }
}
