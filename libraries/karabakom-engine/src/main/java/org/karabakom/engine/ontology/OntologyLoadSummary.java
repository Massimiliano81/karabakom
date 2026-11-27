// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Immutable completion metadata for progressive ontology loading.
 * No models are retained or owned. The caller owns destination models and their
 * transaction. Duration includes resolution, parsing and destination insertion;
 * it must not be added to an enclosing builder's total initialization duration.
 * Instances and their document lists can be shared between threads.
 * @param rootIri exact requested root identifier
 * @param documents document metadata in breadth-first discovery order
 * @param duration elapsed time of the complete traversal
 */
public record OntologyLoadSummary(String rootIri, List<LoadedOntology> documents, Duration duration) {
    /** Creates an immutable snapshot without taking ownership of destination models. */
    public OntologyLoadSummary {
        Objects.requireNonNull(rootIri);
        documents = List.copyOf(documents);
        Objects.requireNonNull(duration);
    }
}
