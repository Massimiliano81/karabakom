// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import org.apache.jena.rdf.model.Model;

/**
 * Independently owned CONSTRUCT or DESCRIBE graph. The Model is mutable and is
 * not advertised as thread-safe: callers coordinate access and close this result
 * (or its model) when finished. Its triples never alias mutable dataset storage.
 * DESCRIBE composition follows Jena's native implementation, not a portable
 * application-defined description algorithm. Metadata records completion counts,
 * even if a caller subsequently changes the model.
 * @param model detached caller-owned graph
 * @param statistics successful completion metadata
 */
public record RdfQueryResult(Model model, QueryExecutionStatistics statistics) implements QueryResult {
    /** Closes the detached model without affecting the source snapshot. */
    @Override public void close() { model.close(); }
}
