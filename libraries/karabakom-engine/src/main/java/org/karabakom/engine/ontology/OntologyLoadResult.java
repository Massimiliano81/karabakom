// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.jena.rdf.model.Model;

/**
 * Owns a successfully loaded import closure and its immutable descriptive snapshot.
 *
 * <p>The caller must close this result, preferably with try-with-resources. The
 * aggregate model is mutable and borrowed from this result; callers must not use
 * it after closing the result. Counts describe completion time and do not change
 * if callers subsequently edit the model. Metadata remains accessible after close.
 * No separate document models are retained. This class and its model require
 * external synchronization when shared; metadata collections alone are immutable.
 */
public final class OntologyLoadResult implements AutoCloseable {
    private final String rootIri;
    private final Model model;
    private final List<LoadedOntology> documents;
    private final Map<String, List<String>> imports;
    private final long tripleCount;
    private final Duration duration;
    private boolean closed;

    OntologyLoadResult(String rootIri, Model model, List<LoadedOntology> documents, Duration duration) {
        this.rootIri = rootIri;
        this.model = model;
        this.documents = List.copyOf(documents);
        var edges = new LinkedHashMap<String, List<String>>();
        documents.forEach(document -> edges.put(document.resource().requestedIri(), document.directImports()));
        this.imports = Collections.unmodifiableMap(edges);
        this.tripleCount = model.size();
        this.duration = duration;
    }

    /** @return exact requested root identifier */
    public String rootIri() { return rootIri; }

    /**
     * Returns the owned, mutable aggregate for use while this result is open.
     * @return borrowed aggregate model
     * @throws IllegalStateException if this result has been closed
     */
    public Model model() {
        if (closed) { throw new IllegalStateException("Ontology load result is closed"); }
        return model;
    }

    /** @return immutable document snapshots in deterministic breadth-first order */
    public List<LoadedOntology> documents() { return documents; }

    /** @return number of parsing operations, including distinct requested aliases */
    public int documentCount() { return documents.size(); }

    /** @return distinct aggregate triple count at successful completion */
    public long tripleCount() { return tripleCount; }

    /** @return immutable adjacency map from requested document IRI to sorted imports */
    public Map<String, List<String>> imports() { return imports; }

    /** @return elapsed loading time measured using a monotonic clock */
    public Duration duration() { return duration; }

    /** Closes the owned aggregate once; metadata remains available afterwards. */
    @Override
    public void close() {
        if (!closed) {
            closed = true;
            model.close();
        }
    }
}
