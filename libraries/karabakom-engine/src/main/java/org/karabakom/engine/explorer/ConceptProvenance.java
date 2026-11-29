// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.Set;
import org.karabakom.engine.graph.GraphDescriptor;

/**
 * Immutable family-level evidence about a resource. Roles may overlap: declaring
 * a type and merely referencing a resource are not interchangeable. No exact
 * source document is inferred from namespace or family membership. Descriptor
 * versions are configured source metadata, not inferred ontology versions.
 * @param graph existing immutable family descriptor
 * @param roles observed statement roles within this graph
 */
public record ConceptProvenance(GraphDescriptor graph, Set<Role> roles) {
    /** Occurrence categories established by explicit scoped RDF statements. */
    public enum Role { TYPE_DECLARATION, ANNOTATION, OTHER_SUBJECT_STATEMENT, REFERENCE }
    /** Copies roles for safe detached concurrent use. */
    public ConceptProvenance { roles = Set.copyOf(roles); }
}
