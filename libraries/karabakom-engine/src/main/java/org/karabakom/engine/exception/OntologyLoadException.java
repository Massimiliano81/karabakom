// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.exception;

import java.util.List;

/**
 * Fail-fast import-closure failure retaining the original cause and discovery path.
 *
 * <p>The immutable path starts at the root and ends at the failing identifier.
 * For an invalid non-IRI import value, it ends at the document declaring that
 * value; the cause describes the invalid statement. No partial model escapes
 * with this exception. It retains only diagnostics, never RDF models or streams.
 */
public class OntologyLoadException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final List<String> importPath;

    /**
     * Creates a failure preserving the dependency path and original cause.
     * @param importPath nonempty root-to-failure path
     * @param cause original resolution, parsing or interpretation failure
     */
    public OntologyLoadException(List<String> importPath, Throwable cause) {
        super("Failed to load ontology via " + String.join(" -> ", importPath) + ": " + cause.getMessage(), cause);
        this.importPath = List.copyOf(importPath);
        if (importPath.isEmpty()) { throw new IllegalArgumentException("Import path must not be empty"); }
    }

    /** @return immutable root-to-failure dependency path */
    public List<String> importPath() { return importPath; }

    /** @return identifier whose resolution, loading or interpretation failed */
    public String failedIri() { return importPath.getLast(); }
}
