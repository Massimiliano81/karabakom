// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.util.Objects;
import java.util.function.Consumer;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.Model;

/**
 * Read-only, transaction-scoped operations over a family graph or the logical union.
 * This deliberately is not a Jena Model or Graph wrapper: no mutation, backing
 * dataset, prefix-map or iterator escape hatch is exposed. Immutable triples may
 * be retained by consumers, but this view cannot be reused after its callback or
 * on another thread. Iteration closes internally even if the consumer throws.
 * Union iteration uses Jena's non-materialized union and RDF set semantics.
 */
public final class OntologyGraphView {
    /** Visit a store-owned named packet without allowing the graph view to escape. */
    public static void visit(String edition, Model packet,
            java.util.function.BiConsumer<String, OntologyGraphView> visitor) {
        var view = new OntologyGraphView(packet.getGraph());
        try { visitor.accept(edition, view); }
        finally { view.invalidate(); }
    }
    private final Graph graph;
    private final long knownSize;
    private final Thread owner = Thread.currentThread();
    private boolean active = true;

    OntologyGraphView(Graph graph) { this(graph, -1); }

    OntologyGraphView(Graph graph, long knownSize) {
        this.graph = graph;
        this.knownSize = knownSize;
    }

    /** @return exact distinct triple count, reusing completion statistics for published snapshots */
    public long size() {
        checkActive();
        if (knownSize >= 0) { return knownSize; }
        long count = 0;
        var triples = graph.find();
        try { while (triples.hasNext()) { triples.next(); count++; } }
        finally { triples.close(); }
        return count;
    }

    /**
     * Tests a triple pattern within the active transaction.
     * @param subject RDF subject or Node.ANY
     * @param predicate RDF predicate or Node.ANY
     * @param object RDF object or Node.ANY
     * @return whether a matching triple exists
     */
    public boolean contains(Node subject, Node predicate, Node object) {
        checkActive();
        return graph.contains(subject, predicate, object);
    }

    /**
     * Visits matching immutable triples synchronously without exposing an iterator.
     * Ordering is unspecified; callers may collect detached values if needed.
     * @param subject RDF subject or Node.ANY
     * @param predicate RDF predicate or Node.ANY
     * @param object RDF object or Node.ANY
     * @param consumer synchronous callback, never supplied mutable graph state
     */
    public void forEach(Node subject, Node predicate, Node object, Consumer<Triple> consumer) {
        checkActive();
        Objects.requireNonNull(consumer);
        var triples = graph.find(subject, predicate, object);
        try { while (triples.hasNext()) { consumer.accept(triples.next()); } }
        finally { triples.close(); }
    }

    void invalidate() { active = false; }

    /** Rejects escaped views and cross-thread use before touching transaction state. */
    private void checkActive() {
        if (Thread.currentThread() != owner || !active) {
            throw new IllegalStateException("Ontology view is valid only inside its owning read callback");
        }
    }
}
