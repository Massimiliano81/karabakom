// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/**
 * Reports a missing root or referenced classpath catalog. Ontology resource existence is checked by the future resolver.
 * The diagnostic identifies the catalog involved; underlying parser and I/O
 * exceptions are retained as causes when available.
 */
public class OntologyCatalogNotFoundException extends OntologyCatalogException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates a catalog failure.
     * @param message diagnostic describing the failed operation
     */
    public OntologyCatalogNotFoundException(String message) {
        super(message);
    }

    /**
     * Creates a catalog failure retaining its cause.
     * @param message diagnostic describing the failed operation
     * @param cause original failure
     */
    public OntologyCatalogNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
