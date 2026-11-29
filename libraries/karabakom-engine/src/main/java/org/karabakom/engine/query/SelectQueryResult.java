// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import java.util.List;
import java.util.Map;
import org.apache.jena.graph.Node;

/**
 * Immutable ordered SELECT rows using native immutable Jena RDF terms. Missing
 * map keys represent unbound variables; keys have no leading question mark.
 * Variable order follows projection order, rows preserve ARQ ordering and
 * duplicates. Nodes retain lexical forms, datatype, language and blank identity.
 * No Model, ResultSet or live transaction is retained; concurrent reads are safe.
 * @param variables ordered projected names
 * @param rows ordered immutable bindings
 * @param statistics successful completion metadata
 */
public record SelectQueryResult(List<String> variables, List<Map<String, Node>> rows,
        QueryExecutionStatistics statistics) implements QueryResult {
    /** Defensively copies both collection levels without copying immutable RDF terms. */
    public SelectQueryResult {
        variables = List.copyOf(variables);
        rows = rows.stream().map(Map::copyOf).toList();
    }
}
