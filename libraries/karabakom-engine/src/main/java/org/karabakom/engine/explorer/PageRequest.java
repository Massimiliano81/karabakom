// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

/**
 * Immutable offset pagination over a stable ontology snapshot. One additional
 * row is requested to detect continuation; no total-count query is required.
 * Large offsets can still require substantial ARQ work. Limits bound returned
 * data, not query planner memory or CPU.
 * @param size requested items, from 1 through 500
 * @param offset nonnegative number of items to skip
 */
public record PageRequest(int size, int offset) {
    /** Rejects invalid sizes and offsets rather than silently clamping them. */
    public PageRequest {
        if (size < 1 || size > 500 || offset < 0) {
            throw new IllegalArgumentException("Page size must be 1..500 and offset must be nonnegative");
        }
    }
    /** Returns the first page of fifty items. */
    public static PageRequest defaults() { return new PageRequest(50, 0); }
}
