// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/**
 * Explicit failure of a multi-query exploration budget. Native SPARQL failures
 * propagate unchanged so syntax, scope, execution and timeout causes retain their
 * existing identity. Invalid caller options use IllegalArgumentException. This
 * exception never represents a legitimate empty result or a missing resource.
 */
public final class ConceptExplorerException extends RuntimeException {
    /** Operation-level failure conditions, independent of native per-query limits. */
    public enum Reason { DEADLINE, QUERY_LIMIT, ROW_LIMIT, TRAVERSAL_LIMIT }
    private final Reason reason;
    /** Creates a budget failure without including sensitive search text. */
    public ConceptExplorerException(Reason reason, String message) { super(message); this.reason = reason; }
    /** Returns the exceeded operation-level budget. */
    public Reason reason() { return reason; }
}
