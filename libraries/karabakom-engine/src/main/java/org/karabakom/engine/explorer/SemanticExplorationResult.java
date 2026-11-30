// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.karabakom.engine.reasoning.EnumerationResult;

/**
 * Immutable combined observation. The underlying enumeration preserves orientation,
 * context, consistency, budgets, coverage and provider status even when asserted
 * enrichment fails. Phase outcomes distinguish work that was unnecessary or disabled
 * from an incomplete traversal. Partial positive evidence remains usable after close.
 * Counters describe this request alone. No result claims exact proof provenance.
 */
public record SemanticExplorationResult(EnumerationResult enumeration, SemanticExplorationOptions options,
        List<SemanticEvidence> evidence, Optional<ConceptDescriptor> descriptor, Phase paths, Phase metadata,
        int queries, int rows, Duration assertedDuration, Duration traversalDuration, Duration witnessDuration,
        Duration combinationDuration, Duration duration,
        boolean deadlineExceeded) {
    /** Freezes entries in the underlying enumeration's deterministic order. */
    public SemanticExplorationResult { evidence = List.copyOf(evidence); }
    /** Source-specific status, with native exception reason retained in detail on failure. */
    public record Phase(Status status, String detail) {}
    /** SKIPPED means the source was disabled or inapplicable to the returned inventory. */
    public enum Status { COMPLETE, SKIPPED, DEPTH_LIMIT, EXPLORER_FAILURE, QUERY_FAILURE, PARENT_CLOSED, DEADLINE }
    /** True only when all applicable requested phases and the inventory completed on time. */
    public boolean complete() {
        return !deadlineExceeded && enumeration.status() == EnumerationResult.Status.COMPLETE
                && finished(paths) && finished(metadata);
    }
    private static boolean finished(Phase phase) { return phase.status == Status.COMPLETE || phase.status == Status.SKIPPED; }
}
