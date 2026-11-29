// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable completion statistics identifying one independently built snapshot.
 * Quad count sums all named graphs. Ontology union count deduplicates triples shared
 * across families. Blank nodes from distinct documents are not conflated. Timing
 * is monotonic elapsed time: loading includes insertion and datasetBuildDuration
 * is the enclosing total through commit, so the two durations are not additive.
 * The UUID identifies this build, not content equality or a persistent version.
 * No models or datasets are retained; snapshots are safe for concurrent readers.
 * @param snapshotId unique build identity
 * @param createdAt wall-clock snapshot creation time
 * @param rootIri exact requested root
 * @param documentCount loaded document parsing operations
 * @param graphs graph statistics keyed by named graph IRI
 * @param quadCount stored named-graph quadruples (default graph is empty)
 * @param unionTripleCount distinct triples across ONTOLOGY graphs
 * @param unresolvedImportCount zero for successful fail-fast builds
 * @param loadDuration traversal including document insertion
 * @param datasetBuildDuration total build time through successful commit
 */
public record KnowledgeGraphStatistics(UUID snapshotId, Instant createdAt, String rootIri,
        int documentCount, Map<String, FamilyStatistics> graphs, long quadCount, long unionTripleCount,
        int unresolvedImportCount, Duration loadDuration, Duration datasetBuildDuration) {
    /** Copies graph statistics so callers cannot mutate snapshot metadata. */
    public KnowledgeGraphStatistics {
        graphs = Collections.unmodifiableMap(new LinkedHashMap<>(graphs));
    }

    /** @return number of configured graphs in this snapshot, including supplementary graphs */
    public int namedGraphCount() { return graphs.size(); }

    /**
     * Immutable counts and source version for one family.
     * @param descriptor stable family identity, graph IRI and optional source version
     * @param documentCount ontology documents assigned to the graph, zero for supplementary graphs
     * @param tripleCount distinct triples stored in its named graph
     */
    public record FamilyStatistics(GraphDescriptor descriptor, int documentCount, long tripleCount) { }
}
