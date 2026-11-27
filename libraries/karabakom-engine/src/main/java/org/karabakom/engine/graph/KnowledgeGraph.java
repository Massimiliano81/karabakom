// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Function;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.ReadWrite;

/**
 * Owns an immutable-after-build transactional in-memory ontology dataset.
 * Family graphs are published only after a successful builder commit. No mutable
 * dataset or model is exposed. Each read callback runs in an explicit read
 * transaction and receives a scope-checked view; only detached values should be
 * returned. The default graph stays empty; the union is obtained explicitly from
 * DatasetGraph.getUnionGraph(), never stored as a second permanent copy.
 *
 * <p>Independent read transactions may run concurrently. Close waits for existing
 * readers and prevents new reads; closing from one's own read callback and nested
 * reads on the same snapshot/thread are rejected to avoid lock/transaction misuse.
 * Callers must not wait inside a callback for another thread to close this graph.
 * Metadata remains available after close. The dataset belongs solely to this
 * AutoCloseable instance and is never shared with other application snapshots.
 */
public final class KnowledgeGraph implements AutoCloseable {
    private final Dataset dataset;
    private final KnowledgeGraphStatistics statistics;
    private final OntologyDocumentIndex documents;
    private final ReentrantReadWriteLock lifecycle = new ReentrantReadWriteLock(true);
    private boolean closed;

    KnowledgeGraph(Dataset dataset, KnowledgeGraphStatistics statistics, OntologyDocumentIndex documents) {
        this.dataset = dataset;
        this.statistics = statistics;
        this.documents = documents;
    }

    /** @return immutable family descriptors in deterministic discovery order */
    public List<GraphDescriptor> graphs() {
        return statistics.graphs().values().stream().map(KnowledgeGraphStatistics.FamilyStatistics::descriptor).toList();
    }

    /** @return immutable document provenance index */
    public OntologyDocumentIndex documents() { return documents; }

    /** @return immutable completion counts, versions, timing and snapshot identity */
    public KnowledgeGraphStatistics statistics() { return statistics; }

    /**
     * Reads one configured family without exposing its mutable model.
     * @param graphIri exact graph identifier returned by graphs()
     * @param operation synchronous callback returning detached values
     * @param <T> caller's result type
     * @return callback result
     * @throws IllegalArgumentException if this snapshot has no such family
     * @throws IllegalStateException if closed or called inside an existing read
     */
    public <T> T readGraph(String graphIri, Function<OntologyGraphView, T> operation) {
        if (!statistics.graphs().containsKey(graphIri)) { throw new IllegalArgumentException("Unknown named graph: " + graphIri); }
        return read(graphIri, operation);
    }

    /**
     * Reads the distinct union of all ontology family graphs in one transaction.
     * @param operation synchronous callback returning detached values
     * @param <T> caller's result type
     * @return callback result
     * @throws IllegalStateException if closed or called inside an existing read
     */
    public <T> T readUnion(Function<OntologyGraphView, T> operation) { return read(null, operation); }

    /** Guards lifecycle and transaction ownership; invalidates the view before ending the transaction. */
    private <T> T read(String graphIri, Function<OntologyGraphView, T> operation) {
        Objects.requireNonNull(operation);
        if (lifecycle.getReadHoldCount() > 0) { throw new IllegalStateException("Nested reads are not supported"); }
        lifecycle.readLock().lock();
        try {
            if (closed) { throw new IllegalStateException("Knowledge graph is closed"); }
            dataset.begin(ReadWrite.READ);
            OntologyGraphView view = null;
            try {
                view = new OntologyGraphView(graphIri == null ? dataset.asDatasetGraph().getUnionGraph()
                        : dataset.getNamedModel(graphIri).getGraph(), graphIri == null ? statistics.unionTripleCount()
                        : statistics.graphs().get(graphIri).tripleCount());
                return operation.apply(view);
            } finally {
                if (view != null) { view.invalidate(); }
                dataset.end();
            }
        } finally { lifecycle.readLock().unlock(); }
    }

    /** Closes the owned dataset once, waiting for active readers on other threads. */
    @Override
    public void close() {
        if (lifecycle.getReadHoldCount() > 0) { throw new IllegalStateException("Cannot close from a read callback"); }
        lifecycle.writeLock().lock();
        try {
            if (!closed) { closed = true; dataset.close(); }
        } finally { lifecycle.writeLock().unlock(); }
    }
}
