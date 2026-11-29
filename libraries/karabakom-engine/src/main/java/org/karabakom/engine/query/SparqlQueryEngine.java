// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import java.util.Objects;
import java.util.List;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.graph.KnowledgeGraph;
import org.karabakom.engine.graph.OntologyDocumentIndex;

/**
 * Lightweight offline ARQ entry point over an existing ontology snapshot. It
 * borrows, never owns or closes, its KnowledgeGraph. Each execution delegates to
 * the snapshot's controlled READ transaction and returns fully detached results.
 * Independent calls may run concurrently; no dataset, cache or mutable query
 * configuration is shared by this facade. Standard SPARQL 1.1 query forms are
 * supported, with SERVICE, dataset descriptions and extension functions prohibited.
 * Runtime Java extensions and process-wide ARQ customization are trusted host
 * code, not an operating-system sandbox boundary.
 *
 * <p>Use try-with-resources for QueryResult when its form is not known beforehand;
 * RDF results require closing, whereas SELECT and ASK close operations are no-ops.
 */
public final class SparqlQueryEngine {
    private final KnowledgeGraph graph;
    /** Borrows a snapshot whose lifecycle remains the caller's responsibility. */
    public SparqlQueryEngine(KnowledgeGraph graph) { this.graph = Objects.requireNonNull(graph); }
    /** Returns immutable family metadata from the same snapshot used for execution. */
    public List<GraphDescriptor> graphs() { return graph.graphs(); }
    /** Returns the existing immutable document index, without duplicating provenance or exposing RDF storage. */
    public OntologyDocumentIndex documents() { return graph.documents(); }
    /** Executes against the ontology union with default finite budgets. */
    public QueryResult execute(String sparql) {
        return execute(sparql, QueryScope.ontologyUnion(), QueryOptions.defaults());
    }
    /** Executes a native query within the exact scope and budgets, returning no partial results. */
    public QueryResult execute(String sparql, QueryScope scope, QueryOptions options) {
        return graph.executeQuery(sparql, scope, options);
    }
}
