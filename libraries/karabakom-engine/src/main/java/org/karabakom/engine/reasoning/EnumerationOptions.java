// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;
import java.util.Objects;

/**
 * Immutable per-request limits for trusted exploration on a serialized session.
 * Candidate limits count provider rows before filtering or deduplication. Comparisons
 * count ground subsumption probes during equivalence and directness processing.
 * Both the session deadline and the request deadline apply after admission.
 * Provider calls can overrun either deadline before returning control.
 */
public record EnumerationOptions(int maxResults, int maxCandidates, int maxComparisons, Duration budget,
        Mode mode, boolean includeSelf, boolean includeThing, boolean includeNothing, TypeCoverage typeCoverage) {
    /** EVERY_CLASS probes every scoped class. LOCAL_PREMISES explores asserted types and property signatures. */
    public enum TypeCoverage { EVERY_CLASS, LOCAL_PREMISES }

    /** Uses the full scoped named-class inventory for type requests. */
    public EnumerationOptions(int maxResults, int maxCandidates, int maxComparisons, Duration budget,
            Mode mode, boolean includeSelf, boolean includeThing, boolean includeNothing) {
        this(maxResults, maxCandidates, maxComparisons, budget, mode, includeSelf, includeThing, includeNothing,
                TypeCoverage.EVERY_CLASS);
    }
    /** ALL returns observed consequences. DIRECT retains the nearest observed class groups. */
    public enum Mode { ALL, DIRECT }

    /** Rejects empty, negative or excessively large work allowances. */
    public EnumerationOptions {
        Objects.requireNonNull(mode);
        Objects.requireNonNull(typeCoverage);
        if (maxResults < 1 || maxResults > 4096 || maxCandidates < 1 || maxCandidates > 65536
                || maxComparisons < 1 || maxComparisons > 262144 || budget.isNegative()
                || budget.isZero() || budget.compareTo(Duration.ofMinutes(1)) > 0)
            throw new IllegalArgumentException("Enumeration limits outside supported range");
    }

    /** Returns limits for interactive exploration with special classes and self excluded. */
    public static EnumerationOptions defaults() {
        return new EnumerationOptions(128, 4096, 16384, Duration.ofSeconds(5), Mode.ALL, false, false, false);
    }
}
