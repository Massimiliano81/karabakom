// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.query.QueryScope;

/**
 * Detached identity of an immutable asserted selection. A build UUID distinguishes
 * separately published graphs, including builds with identical content. The ordered
 * descriptors retain source and role metadata. No Jena resources, transaction or
 * document-level derivation evidence is retained by this thread-safe value.
 */
public record ReasoningContext(UUID snapshotId, QueryScope scope, List<GraphDescriptor> graphs,
        ReasoningOptions options, String profile, String provider, String version) {
    /** Freezes the exact graph membership for results that outlive their session. */
    public ReasoningContext {
        Objects.requireNonNull(snapshotId);
        Objects.requireNonNull(scope);
        graphs = List.copyOf(graphs);
        Objects.requireNonNull(options);
        Objects.requireNonNull(profile);
        Objects.requireNonNull(provider);
        Objects.requireNonNull(version);
    }
}
