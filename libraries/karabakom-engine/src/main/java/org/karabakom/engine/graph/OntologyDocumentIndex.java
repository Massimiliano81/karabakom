// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.karabakom.engine.ontology.LoadedOntology;

/**
 * Immutable lookup of requested document identifiers and their family provenance.
 * Reuses the loader's complete metadata without retaining document models or
 * individual triples. Exact typed-term declarations retain document provenance.
 * Aliases remain separate entries even when they
 * share a physical path. A checksum, when present, comes from the source manifest
 * and describes original bytes; it is not computed from an RDF serialization.
 * This index is thread safe and remains usable after its graph snapshot closes.
 */
public final class OntologyDocumentIndex {
    private final Map<String, Entry> entries;

    /**
     * Immutable association of document metadata with a configured graph.
     * @param document loader metadata, including imports, syntax, identities and base
     * @param graph configured family and named graph
     * @param sha256 original-byte checksum recorded in the manifest, if available
     */
    public record Entry(LoadedOntology document, GraphDescriptor graph, Optional<String> sha256) {
        /** Validates required components; no RDF resources are retained. */
        public Entry {
            Objects.requireNonNull(document);
            Objects.requireNonNull(graph);
            Objects.requireNonNull(sha256);
        }
    }

    OntologyDocumentIndex(List<Entry> documents) {
        var values = new LinkedHashMap<String, Entry>();
        for (var entry : documents) {
            if (values.putIfAbsent(entry.document().resource().requestedIri(), entry) != null) {
                throw new IllegalArgumentException("Duplicate requested document IRI");
            }
        }
        entries = Collections.unmodifiableMap(values);
    }

    /** @return immutable entries keyed by exact requested IRI in discovery order */
    public Map<String, Entry> entries() { return entries; }

    /**
     * Finds a document without normalizing its logical identifier.
     * @param requestedIri exact requested identifier
     * @return its metadata, if loaded
     */
    public Optional<Entry> find(String requestedIri) { return Optional.ofNullable(entries.get(requestedIri)); }
}
