// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.query;

/**
 * Immutable detached ASK answer and successful execution metadata. This value
 * owns no resources, is safe to share between threads and remains valid after
 * its KnowledgeGraph closes.
 * @param answer whether the query had a solution
 * @param statistics successful completion metadata
 */
public record AskQueryResult(boolean answer, QueryExecutionStatistics statistics) implements QueryResult { }
