// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.Objects;
import org.apache.jena.graph.Node;

/**
 * Immutable pair of named RDF terms in offered-to-required order. The objective controls
 * reverse work. Identity is meaningful even for absent terms. All ontology claims require
 * evidence in the selection carried by the explorer policy. Requests can be shared across
 * threads and own no graph, transaction or provider. Individual classification uses the
 * separate reasoning session API.
 */
public record SemanticMatchRequest(Node offered, Node required, Kind kind, Objective objective, Options options) {
    /** Validates absolute IRIs before either term reaches a query template. */
    public SemanticMatchRequest {
        for (Node n : java.util.List.of(offered, required)) {
            if (!n.isURI()) throw new IllegalArgumentException("Expected named RDF resource");
            ExplorerTerms.iri(n.getURI());
        }
        Objects.requireNonNull(kind);
        Objects.requireNonNull(objective);
        Objects.requireNonNull(options);
    }
    /** Expected scoped schema role for both endpoints. */
    public enum Kind { CLASS, OBJECT_PROPERTY, DATATYPE_PROPERTY }
    /** Directional requests stop when forward compatibility is established. */
    public enum Objective { DIRECTIONAL, BOTH }
    /** Controls admission of ground entailment operations. */
    public enum Strategy { ASSERTED_ONLY, REASONING_ON_DEMAND, REASONING_ALWAYS }
    /** Aggregate asserted query, row and time policy, hierarchy search depth and ground-call allowance.
     * A zero depth requests only exact asserted edges before reasoning.
     */
    public record Options(Strategy strategy, ExplorerOptions explorer, int pathDepth, int maxReasoningCalls) {
        /** Requires a bounded depth and a nonnegative reasoning allowance. */
        public Options {
            Objects.requireNonNull(strategy);
            Objects.requireNonNull(explorer);
            if (pathDepth < 0 || pathDepth > 50 || maxReasoningCalls < 0)
                throw new IllegalArgumentException("Invalid matcher bounds");
        }
    }
}
