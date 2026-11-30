// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;
import java.util.Objects;
import org.apache.jena.graph.Triple;

/**
 * Immutable observation of one oriented ground claim in a scoped discovery session.
 * ASSERTED takes precedence when a claim is also derivable. A missing positive answer
 * under this incomplete rule regime leaves the world open. The result owns no model
 * and can be retained after either the parent graph or the serialized session closes.
 */
public record EntailmentResult(Triple claim, Status status, Origin origin, ReasoningContext context,
        Duration duration, String detail) {
    /** Requires a provenance category exactly when the claim has a positive answer. */
    public EntailmentResult {
        Objects.requireNonNull(claim);
        Objects.requireNonNull(status);
        Objects.requireNonNull(origin);
        Objects.requireNonNull(context);
        Objects.requireNonNull(detail);
        if (duration.isNegative() || ((status == Status.ENTAILED) == (origin == Origin.NONE)))
            throw new IllegalArgumentException("Invalid entailment result duration or origin");
    }
    /** Observable outcomes. Timeout and provider errors carry no logical conclusion. */
    public enum Status { ENTAILED, NOT_ESTABLISHED, UNSUPPORTED, TIMEOUT, EXECUTION_FAILURE }
    /** Membership in the selected asserted graph or a positive derived consequence. */
    public enum Origin { ASSERTED, INFERRED, NONE }
    /** This regime does not perform consistency checks. */
    public enum Consistency { NOT_CHECKED }
    /** Returns the assessment applicable to every result of this profile. */
    public Consistency consistency() { return Consistency.NOT_CHECKED; }
}
