// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

/**
 * Reports missing, ambiguous or conflicting document-family configuration.
 * Classification never guesses a default family. During a build this failure is
 * retained as the cause of the loader's import-path diagnostic and triggers the
 * builder's transaction rollback. No mutable graph or partial result is retained.
 */
public class OntologyClassificationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** @param message diagnostic identifying the conflicting rule or document */
    public OntologyClassificationException(String message) { super(message); }
}
