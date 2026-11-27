// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/** Reports an I/O, resource policy, or parsing failure while loading an ontology document. */
public class OntologyResourceException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception describing the failure.
     *
     * @param message the diagnostic message
     */
    public OntologyResourceException(String message) {
        super(message);
    }

    /**
     * Creates an exception preserving the underlying failure.
     *
     * @param message the diagnostic message
     * @param cause the original failure
     */
    public OntologyResourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
