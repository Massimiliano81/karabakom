// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.Objects;

/**
 * Bounds breadth-first traversal of asserted named rdfs:subClassOf edges. Depth
 * counts edges, not entailments. The origin is visited but never returned, even
 * for cycles or self-references. Budget exhaustion throws; reaching maxDepth is
 * reported explicitly by HierarchyResult when further unvisited nodes exist.
 * @param maxDepth maximum distance, from 1 through 50
 * @param maxVisited maximum distinct visited named resources, including origin
 * @param maxResults maximum discovered resources before pagination
 * @param page deterministic depth-then-IRI page
 */
public record HierarchyOptions(int maxDepth, int maxVisited, int maxResults, PageRequest page) {
    /** Validates all traversal bounds. */
    public HierarchyOptions {
        Objects.requireNonNull(page);
        if (maxDepth < 1 || maxDepth > 50 || maxVisited < 1 || maxResults < 1) {
            throw new IllegalArgumentException("Hierarchy depth must be 1..50 and resource budgets must be positive");
        }
    }
    /** Returns depth ten and at most 10,000 visited and returned resources. */
    public static HierarchyOptions defaults() { return new HierarchyOptions(10, 10_000, 10_000, PageRequest.defaults()); }
}
