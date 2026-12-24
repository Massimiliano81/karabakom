// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import org.karabakom.engine.exception.SparqlQueryException;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryResult;
import org.karabakom.engine.query.QueryScope;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.sparql.graph.GraphUnionRead;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.ReadWrite;

/**
 * Owns an immutable-after-build transactional in-memory ontology dataset.
 * Family graphs are published only after a successful builder commit. No mutable
 * dataset or model is exposed. Each read callback runs in an explicit read
 * transaction and receives a scope-checked view; only detached values should be
 * returned. The default graph stays empty. Ontology union reads borrow only ONTOLOGY graphs.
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
    private volatile boolean closed;

    /** Indicates whether close has invalidated this snapshot, including detached reasoning sessions. */
    public boolean isClosed() { return closed; }

    KnowledgeGraph(Dataset dataset, KnowledgeGraphStatistics statistics, OntologyDocumentIndex documents) {
        this.dataset = dataset;
        this.statistics = statistics;
        this.documents = documents;
    }

    /** @return immutable named graph descriptors in deterministic discovery order */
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

    /**
     * Executes a validated offline SPARQL query without exposing the backing Dataset.
     * Parsing precedes the READ transaction; results are fully detached before it
     * ends. RDF results are owned and closed by the caller. This method is the
     * narrow integration boundary used by SparqlQueryEngine; existing callback,
     * concurrent-read and close guarantees apply unchanged.
     * @param sparql SPARQL 1.1 query text
     * @param scope explicit graph visibility
     * @param options finite execution and result budgets
     * @return independently owned result, never a live iterator or dataset view
     */
    public QueryResult executeQuery(String sparql, QueryScope scope, QueryOptions options) {
        var prepared = SparqlExecution.prepare(sparql, scope, options);
        return inRead(() -> {
            List<GraphDescriptor> selected;
            try { selected = select(scope); }
            catch (IllegalArgumentException e) {
                throw new SparqlQueryException(SparqlQueryException.Reason.SCOPE, e.getMessage(), e);
            }
            return SparqlExecution.execute(dataset, selected.stream().map(GraphDescriptor::graphIri).toList(), prepared);
        });
    }

    private List<GraphDescriptor> select(QueryScope scope) {
        return switch (scope.kind()) {
            case DATASET -> graphs();
            case ONTOLOGY_UNION -> graphs().stream().filter(g -> g.role() == GraphRole.ONTOLOGY).toList();
            case SEMANTIC_UNION -> graphs().stream().filter(KnowledgeGraph::reasoningEligible).toList();
            case NAMED_GRAPH, SELECTED_GRAPHS -> scope.graphIris().stream().map(iri -> {
                var graph = statistics.graphs().get(iri);
                if (graph == null) throw new IllegalArgumentException("Unknown named graph: " + iri);
                return graph.descriptor();
            }).toList();
        };
    }

    private static boolean reasoningEligible(GraphDescriptor graph) {
        return graph.role() == GraphRole.ONTOLOGY || graph.role() == GraphRole.VOCABULARY
                || graph.role() == GraphRole.ASSERTIONS;
    }

    /**
     * Supplies the exact eligible distinct union and its descriptors inside one read transaction.
     * The synchronous consumer may copy RDF nodes for a detached session. The view expires
     * before the transaction ends. Explicit selections are validated as a whole before copying.
     * This method performs no inference or import resolution.
     */
    public <T> T readReasoningInput(QueryScope scope, BiFunction<List<GraphDescriptor>, OntologyGraphView, T> copy) {
        Objects.requireNonNull(copy);
        return readScopedInput(scope, (selected, view) -> {
            if (!selected.stream().allMatch(KnowledgeGraph::reasoningEligible))
                throw new IllegalArgumentException("Reasoning requires ontology, vocabulary or assertion graphs");
            return copy.apply(selected, view);
        });
    }

    /** Borrows the distinct asserted union in one lifecycle-protected READ transaction.
     * Explicit selections may include evidence and diagnostic graphs. Consumers copy
     * needed terms before returning. DATASET has no implicit default union. */
    public <T> T readScopedInput(QueryScope scope, BiFunction<List<GraphDescriptor>, OntologyGraphView, T> copy) {
        Objects.requireNonNull(copy);
        return inRead(() -> {
            if (scope.kind() == QueryScope.Kind.DATASET) throw new IllegalArgumentException("DATASET is not a graph union");
            var selected = select(scope);
            var names = selected.stream().map(g -> NodeFactory.createURI(g.graphIri())).toList();
            var view = new OntologyGraphView(new GraphUnionRead(dataset.asDatasetGraph(), names), -1);
            try { return copy.apply(selected, view); }
            finally { view.invalidate(); }
        });
    }

    /** Copies this immutable dataset and adds explicitly named graphs in a separate memory transaction.
     * The resulting graph shares only immutable document provenance with the source. */
    public KnowledgeGraph withAssertions(java.util.Map<GraphDescriptor, org.apache.jena.rdf.model.Model> assertions) {
        return detached(assertions,List.of());
    }

    /** Build an isolated verified customer composition. Each named graph has one pinned document. */
    public KnowledgeGraph withCustomerOntologies(java.util.Map<OntologyDocumentIndex.Entry,org.apache.jena.rdf.model.Model> sources) {
        var models = new java.util.LinkedHashMap<GraphDescriptor,org.apache.jena.rdf.model.Model>();
        for (var item : sources.entrySet()) {
            var entry = item.getKey();
            if (entry.graph().role()!=GraphRole.ONTOLOGY || entry.sha256().isEmpty()
                    || !entry.graph().graphIri().matches("urn:karabakom:customer:[a-f0-9]{64}")
                    || models.put(entry.graph(),item.getValue())!=null)
                throw new IllegalArgumentException("Invalid customer graph");
        }
        return detached(models,List.copyOf(sources.keySet()));
    }

    private KnowledgeGraph detached(java.util.Map<GraphDescriptor,org.apache.jena.rdf.model.Model> assertions,
                                    List<OntologyDocumentIndex.Entry> additions) {
        return inRead(() -> {
            long start = System.nanoTime();
            var copy = org.apache.jena.query.DatasetFactory.createTxnMem();
            var counts = new java.util.LinkedHashMap<>(statistics.graphs());
            try {
                org.apache.jena.system.Txn.executeWrite(copy, () -> {
                    dataset.asDatasetGraph().find().forEachRemaining(copy.asDatasetGraph()::add);
                    assertions.forEach((g, model) -> {
                        if ((g.role() == GraphRole.ONTOLOGY && additions.isEmpty()) || counts.containsKey(g.graphIri()))
                            throw new IllegalArgumentException("Reserved graph " + g.graphIri());
                        for (var subject : model.listSubjects().toList()) {
                            if (subject.isURIResource() && dataset.asDatasetGraph().contains(org.apache.jena.graph.Node.ANY,
                                    subject.asNode(), org.apache.jena.graph.Node.ANY, org.apache.jena.graph.Node.ANY))
                                throw new IllegalArgumentException("Assertion redefines packaged subject " + subject);
                        }
                        copy.getNamedModel(g.graphIri()).add(model);
                        counts.put(g.graphIri(), new KnowledgeGraphStatistics.FamilyStatistics(g, additions.isEmpty() ? 0 : 1, model.size()));
                    });
                });
                var documentsAfter = documents;
                long added = 0;
                if (!additions.isEmpty()) {
                    var all = new java.util.ArrayList<>(documents.entries().values());
                    all.addAll(additions);
                    documentsAfter = new OntologyDocumentIndex(all);
                    added = additions.stream().mapToLong(e -> e.document().tripleCount()).sum();
                }
                var info = new KnowledgeGraphStatistics(java.util.UUID.randomUUID(), java.time.Instant.now(),
                        statistics.rootIri(), statistics.documentCount()+additions.size(), counts,
                        counts.values().stream().mapToLong(KnowledgeGraphStatistics.FamilyStatistics::tripleCount).sum(),
                        statistics.unionTripleCount()+added, 0, java.time.Duration.ZERO, java.time.Duration.ofNanos(System.nanoTime() - start));
                return new KnowledgeGraph(copy, info, documentsAfter);
            } catch (RuntimeException | Error failure) {
                copy.close();
                throw failure;
            }
        });
    }

    /** Guards lifecycle and transaction ownership; invalidates the view before ending the transaction. */
    private <T> T read(String graphIri, Function<OntologyGraphView, T> operation) {
        Objects.requireNonNull(operation);
        return inRead(() -> {
            var view = new OntologyGraphView(graphIri == null ? new GraphUnionRead(dataset.asDatasetGraph(),
                    graphs().stream().filter(graph -> graph.role() == GraphRole.ONTOLOGY)
                            .map(graph -> NodeFactory.createURI(graph.graphIri())).toList())
                    : dataset.getNamedModel(graphIri).getGraph(), graphIri == null ? statistics.unionTripleCount()
                    : statistics.graphs().get(graphIri).tripleCount());
            try { return operation.apply(view); }
            finally { view.invalidate(); }
        });
    }

    /** Shares one lifecycle/transaction boundary between scoped graph reads and detached queries. */
    private <T> T inRead(Supplier<T> operation) {
        if (lifecycle.getReadHoldCount() > 0) { throw new IllegalStateException("Nested reads are not supported"); }
        lifecycle.readLock().lock();
        try {
            if (closed) { throw new IllegalStateException("Knowledge graph is closed"); }
            dataset.begin(ReadWrite.READ);
            try {
                return operation.get();
            } finally {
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
