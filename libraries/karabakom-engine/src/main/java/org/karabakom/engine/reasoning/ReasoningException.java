// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

/**
 * Reports why a synchronous session open failed. No partially prepared session is
 * published. Input and lifecycle errors keep their existing argument/state contracts;
 * these categories distinguish budget enforcement from provider initialization failure.
 */
public final class ReasoningException extends IllegalStateException {
    /** Failures during copy or preparation, before ground requests are admitted. */
    public enum Reason { INPUT_LIMIT, PREPARATION_TIMEOUT, PROVIDER_FAILURE }
    private final Reason reason;

    ReasoningException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    /** Returns the failed condition without requiring callers to parse error text. */
    public Reason reason() { return reason; }
}
