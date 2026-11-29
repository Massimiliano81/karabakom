// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import java.net.URI;
import java.util.List;
import java.util.Objects;

/**
 * Immutable logical dataset selection. Union scopes expose distinct triples as
 * the default graph while preserving selected named graph membership. DATASET
 * preserves the snapshot's ordinary (empty) default graph. These boundaries are
 * query visibility controls, not application authentication or multi-tenancy.
 * Graph identifiers are exact: no normalization or fallback is performed.
 * @param kind selection semantics
 * @param graphIris explicit graph names for NAMED_GRAPH and SELECTED_GRAPHS
 */
public record QueryScope(Kind kind, List<String> graphIris) {
    /** Supported default-graph and named-graph visibility policies. */
    public enum Kind { ONTOLOGY_UNION, NAMED_GRAPH, SELECTED_GRAPHS, DATASET, SEMANTIC_UNION }

    /** Validates the shape and absolute identifiers of this immutable selection. */
    public QueryScope {
        Objects.requireNonNull(kind);
        graphIris = List.copyOf(graphIris);
        for (String iri : graphIris) {
            if (!URI.create(iri).isAbsolute() || iri.startsWith("urn:x-arq:")) {
                throw new IllegalArgumentException("Invalid graph identifier: " + iri);
            }
        }
        if (graphIris.stream().distinct().count() != graphIris.size()
                || (kind == Kind.NAMED_GRAPH && graphIris.size() != 1)
                || (kind == Kind.SELECTED_GRAPHS && graphIris.isEmpty())
                || ((kind == Kind.ONTOLOGY_UNION || kind == Kind.SEMANTIC_UNION || kind == Kind.DATASET) && !graphIris.isEmpty())) {
            throw new IllegalArgumentException("Graph selection does not match scope kind");
        }
    }

    /** @return the default union of all ontology families */
    public static QueryScope ontologyUnion() { return new QueryScope(Kind.ONTOLOGY_UNION, List.of()); }
    /** Returns the distinct union and named graphs of configured ontology and assertion sources. */
    public static QueryScope semanticUnion() { return new QueryScope(Kind.SEMANTIC_UNION, List.of()); }

    /** @return the standard dataset view of all named graphs with an empty default graph */
    public static QueryScope dataset() { return new QueryScope(Kind.DATASET, List.of()); }
    /** @return a view containing only the exact named graph */
    public static QueryScope namedGraph(String iri) { return new QueryScope(Kind.NAMED_GRAPH, List.of(iri)); }
    /** @return a union view containing only the supplied graph identifiers */
    public static QueryScope selectedGraphs(List<String> iris) { return new QueryScope(Kind.SELECTED_GRAPHS, iris); }
}
