// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/** Indicates that a validated classpath resource name could not be located. */
public class OntologyResourceNotFoundException extends OntologyResourceException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception describing the failure.
     *
     * @param message the diagnostic message
     */
    public OntologyResourceNotFoundException(String message) {
        super(message);
    }

    /**
     * Creates an exception preserving the underlying failure.
     *
     * @param message the diagnostic message
     * @param cause the original failure
     */
    public OntologyResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
