// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/** Indicates an unknown extension or an RDF syntax outside the loader's supported formats. */
public class UnsupportedRdfFormatException extends OntologyResourceException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception describing the failure.
     *
     * @param message the diagnostic message
     */
    public UnsupportedRdfFormatException(String message) {
        super(message);
    }

    /**
     * Creates an exception preserving the underlying failure.
     *
     * @param message the diagnostic message
     * @param cause the original failure
     */
    public UnsupportedRdfFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
