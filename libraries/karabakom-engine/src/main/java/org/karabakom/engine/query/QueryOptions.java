// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import java.time.Duration;
import java.util.Objects;

/**
 * Immutable per-execution budgets. Limits fail explicitly rather than truncating
 * results. Timeout covers execution and consumption, not parsing or lock waiting;
 * it is cooperative and is not a hard CPU/memory quota. Intermediate ARQ query
 * computation can exceed the size of the final result. Input length is measured
 * in Java UTF-16 code units before parsing, avoiding an extra encoded copy.
 * @param timeout positive overall execution timeout, at least one millisecond
 * @param maxSelectRows maximum materialized SELECT rows
 * @param maxRdfTriples maximum distinct CONSTRUCT or DESCRIBE triples
 * @param maxQueryLength maximum input UTF-16 code units
 */
public record QueryOptions(Duration timeout, int maxSelectRows, int maxRdfTriples, int maxQueryLength) {
    /** Validates finite positive limits without silently clamping them. */
    public QueryOptions {
        Objects.requireNonNull(timeout);
        if (timeout.toMillis() < 1 || maxSelectRows < 1 || maxRdfTriples < 1 || maxQueryLength < 1) {
            throw new IllegalArgumentException("Query budgets must be positive; timeout must be at least one millisecond");
        }
        timeout.toNanos(); // Reject durations that cannot be represented by the monotonic deadline.
    }
    /** @return 30 seconds, 10,000 rows, 100,000 triples and 65,536 input characters */
    public static QueryOptions defaults() { return new QueryOptions(Duration.ofSeconds(30), 10_000, 100_000, 65_536); }
}
