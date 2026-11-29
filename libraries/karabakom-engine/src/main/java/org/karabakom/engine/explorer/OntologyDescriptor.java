// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.List;
import org.apache.jena.graph.Node;
import org.karabakom.engine.graph.OntologyDocumentIndex;

/**
 * Detached ontology header and existing loader metadata. Documents are linked
 * only by an explicitly recorded ontology identity and an authorized family, not
 * by namespace inference. Document metadata describes the entire document; it is
 * not a claim of exact document-level provenance for family-aggregated triples.
 * @param concept header labels and annotations
 * @param versionIris asserted owl:versionIRI objects
 * @param imports asserted owl:imports objects
 * @param documents matching existing immutable document-index entries
 */
public record OntologyDescriptor(ConceptDescriptor concept, List<Node> versionIris,
        List<Node> imports, List<OntologyDocumentIndex.Entry> documents) {
    /** Copies lists while reusing immutable document metadata. */
    public OntologyDescriptor { versionIris = List.copyOf(versionIris); imports = List.copyOf(imports); documents = List.copyOf(documents); }
}
