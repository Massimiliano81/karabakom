// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/**
 * Explicit failed-query outcome. A reason distinguishes input/policy failures,
 * unknown scopes, cooperative cancellation, output-budget violations and ARQ
 * execution failures without requiring clients to parse messages. Original causes
 * are preserved, but messages deliberately omit query text and result values.
 * Closed snapshots continue to use KnowledgeGraph's IllegalStateException contract.
 */
public final class SparqlQueryException extends RuntimeException {
    /** Stable categories for unsuccessful executions; no partial result is returned. */
    public enum Reason { SYNTAX, UNSUPPORTED, PROHIBITED, SCOPE, TIMEOUT, LIMIT, EXECUTION }
    private final Reason reason;
    /** Creates a failure with a machine-readable reason and optional original cause. */
    public SparqlQueryException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }
    /** @return the failure category */
    public Reason reason() { return reason; }
}
