// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable identity and purpose of a named graph associated with a configured source.
 * The graph IRI is supplied by configuration, never derived from an importer or
 * vendor-specific engine rule. A source version is descriptive metadata, not a
 * claim of semantic equivalence between releases. Instances own no resources and
 * are thread safe; multiple independent snapshots may use the same descriptor.
 * @param familyId stable nonblank source identifier
 * @param graphIri absolute named graph IRI
 * @param version configured source version, when known
 * @param role purpose assigned by configuration, independent of graph name
 * @param resourcePath explicit classpath target for supplementary graphs
 */
public record GraphDescriptor(String familyId, String graphIri, Optional<String> version, GraphRole role,
        Optional<String> resourcePath) {
    /** Creates an ontology family descriptor with document paths held in the ontology index. */
    public GraphDescriptor(String familyId, String graphIri, Optional<String> version) {
        this(familyId, graphIri, version, GraphRole.ONTOLOGY, Optional.empty());
    }

    /** Validates the configured identity without dereferencing its IRI. */
    public GraphDescriptor {
        if (familyId == null || familyId.isBlank()) { throw new IllegalArgumentException("Family ID is required"); }
        if (graphIri == null || !URI.create(graphIri).isAbsolute()) {
            throw new IllegalArgumentException("Graph IRI must be absolute");
        }
        if (graphIri.startsWith("urn:x-arq:")) {
            throw new IllegalArgumentException("Jena reserved graph IRIs cannot name ontology families");
        }
        Objects.requireNonNull(version);
        Objects.requireNonNull(role);
        if ((role == GraphRole.ONTOLOGY) == resourcePath.isPresent()) {
            throw new IllegalArgumentException("Only supplementary graphs require an explicit resource path");
        }
        resourcePath.ifPresent(path -> OntologySourceClassifier.validatePath(path, false));
    }
}
