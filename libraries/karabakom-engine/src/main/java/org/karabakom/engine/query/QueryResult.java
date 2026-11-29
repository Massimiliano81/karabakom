// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

/**
 * Detached result of a completed read transaction. SELECT and ASK results are
 * immutable; RDF results own a mutable, independent Model that the caller must
 * close. Closing a result never closes the supplied KnowledgeGraph. Implementations
 * do not retain query executions, dataset views or transaction-dependent iterators.
 */
public sealed interface QueryResult extends AutoCloseable permits SelectQueryResult, AskQueryResult, RdfQueryResult {
    /** @return successful execution counts and timings */
    QueryExecutionStatistics statistics();
    /** Releases owned result resources; SELECT and ASK have none. */
    @Override default void close() { }
}
