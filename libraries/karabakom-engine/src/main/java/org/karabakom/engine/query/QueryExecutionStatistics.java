// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

import java.time.Duration;

/**
 * Immutable successful-execution metadata, safe to retain after snapshot closure.
 * Parsing includes policy validation; execution includes planning and lazy result
 * materialization because ARQ interleaves them. Failed executions return no result
 * and report their status through SparqlQueryException.reason(). No query text or
 * bindings are logged. Counts are zero for result kinds to which they do not apply.
 * @param form native query form name
 * @param scope applied logical visibility
 * @param parsingDuration parser and policy validation time
 * @param executionDuration execution and materialization time, excluding lock waiting
 * @param rowCount SELECT rows, preserving duplicates
 * @param tripleCount distinct triples in an RDF result
 */
public record QueryExecutionStatistics(String form, QueryScope scope, Duration parsingDuration,
        Duration executionDuration, long rowCount, long tripleCount) { }
