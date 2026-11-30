// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;

/**
 * Immutable per-session budgets for trusted in-process work. The distinct asserted input
 * limit applies before adding a triple. Preparation includes the transaction-bound copy.
 * Operation time starts after admission to the serialized session. Jena calls can overrun
 * either duration; a late answer is discarded. No background cancellation thread is used.
 */
public record ReasoningOptions(long maxAssertedTriples, Duration preparationBudget, Duration operationBudget) {
    /** Requires positive finite budgets representable by the monotonic nanosecond clock. */
    public ReasoningOptions {
        if (maxAssertedTriples < 1) throw new IllegalArgumentException("Positive triple limit required");
        for (var duration : java.util.List.of(preparationBudget, operationBudget)) {
            if (duration.isZero() || duration.isNegative()) throw new IllegalArgumentException("Positive duration required");
            duration.toNanos();
        }
    }

    /** Returns discovery defaults for a single trusted caller. */
    public static ReasoningOptions defaults() {
        return new ReasoningOptions(250_000, Duration.ofMinutes(2), Duration.ofSeconds(10));
    }

    /** Explicitly refuses callers whose execution contract requires preemptive cancellation. */
    public ReasoningOptions requireHardDeadline() {
        throw new UnsupportedOperationException("In-process OWL Micro supports observational deadlines only");
    }
}
