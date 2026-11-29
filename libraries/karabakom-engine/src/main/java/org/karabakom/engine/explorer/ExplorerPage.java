// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.List;

/**
 * Detached immutable page in deterministic order. Continuation refers to the
 * unchanged snapshot and the same options; it does not promise an exact total.
 * Elements supplied by ConceptExplorer are immutable and own no RDF resources.
 * @param items returned items
 * @param offset requested offset
 * @param hasMore whether at least one additional matching item was observed
 * @param <T> immutable exploration value
 */
public record ExplorerPage<T>(List<T> items, int offset, boolean hasMore) {
    /** Copies the collection; immutable RDF terms are shared safely. */
    public ExplorerPage { items = List.copyOf(items); }
}
