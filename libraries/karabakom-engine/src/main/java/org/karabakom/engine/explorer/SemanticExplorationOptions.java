// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.Objects;
import org.karabakom.engine.reasoning.EnumerationOptions;

/**
 * Immutable aggregate policy for one admitted exploration. Enumeration runs once.
 * Its budget also caps elapsed integration time after admission. Asserted metadata
 * and one optional breadth-first search share a scoped ARQ query and row allowance.
 * No policy extends a session's reasoning limits or gives Jena hard cancellation.
 */
public record SemanticExplorationOptions(EnumerationOptions enumeration, int maxQueries, int maxRows,
        int pathDepth, boolean describeResource) {
    /** A depth of zero disables path collection. Other bounds are inclusive. */
    public SemanticExplorationOptions {
        Objects.requireNonNull(enumeration);
        if (maxQueries < 1 || maxQueries > 128 || maxRows < 1 || maxRows > 50000 || pathDepth < 0 || pathDepth > 50)
            throw new IllegalArgumentException("Invalid asserted exploration allowance");
    }
    /** Interactive policy with one hierarchy search and optional metadata disabled. */
    public static SemanticExplorationOptions defaults() {
        var e = EnumerationOptions.defaults();
        return new SemanticExplorationOptions(new EnumerationOptions(e.maxResults(), e.maxCandidates(), e.maxComparisons(),
                e.budget(), e.mode(), false, false, false, EnumerationOptions.TypeCoverage.LOCAL_PREMISES), 32, 4096, 8, false);
    }
}
