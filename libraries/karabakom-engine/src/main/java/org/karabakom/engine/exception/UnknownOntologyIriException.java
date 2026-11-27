// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/**
 * Reports an absolute ontology identifier absent from the local catalog closure.
 *
 * <p>This resolution failure is distinct from invalid input, catalog loading
 * errors and a mapped resource missing at load time. It never triggers remote
 * lookup. The diagnostic preserves the requested identifier for callers; no
 * resources or mutable resolution state are retained.
 */
public class UnknownOntologyIriException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates an unknown-identifier failure.
     * @param message diagnostic identifying the unresolved IRI
     */
    public UnknownOntologyIriException(String message) {
        super(message);
    }
}
