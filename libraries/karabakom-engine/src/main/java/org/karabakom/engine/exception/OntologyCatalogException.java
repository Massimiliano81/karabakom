// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/**
 * Reports a catalog syntax, policy, cycle or I/O failure. No partial catalog is returned on failure.
 * The diagnostic identifies the catalog involved; underlying parser and I/O
 * exceptions are retained as causes when available.
 */
public class OntologyCatalogException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates a catalog failure.
     * @param message diagnostic describing the failed operation
     */
    public OntologyCatalogException(String message) {
        super(message);
    }

    /**
     * Creates a catalog failure retaining its cause.
     * @param message diagnostic describing the failed operation
     * @param cause original failure
     */
    public OntologyCatalogException(String message, Throwable cause) {
        super(message, cause);
    }
}
