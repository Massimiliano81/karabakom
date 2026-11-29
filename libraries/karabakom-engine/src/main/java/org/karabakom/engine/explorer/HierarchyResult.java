// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

/**
 * Detached hierarchy page. Depth is the shortest discovered asserted path;
 * completeClosure is false if an unvisited successor exists beyond maxDepth.
 * Page continuation is separate from traversal completeness. Budget errors never
 * masquerade as complete results. Anonymous expressions are deliberately excluded.
 * @param page named reachable resources ordered by depth and then IRI
 * @param completeClosure whether the reachable named closure was exhausted
 * @param visitedCount distinct named resources visited, including the origin
 */
public record HierarchyResult(ExplorerPage<Entry> page, boolean completeClosure, int visitedCount) {
    /** Immutable shortest-path observation; depth one means an asserted direct edge. */
    public record Entry(String iri, int depth) { }
}
