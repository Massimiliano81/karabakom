// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.List;
import org.apache.jena.graph.Node;

/**
 * Immutable asserted property structure. Multiple domains/ranges are separate
 * RDF assertions, not alternatives or validation rules. Anonymous expressions
 * remain Node references; this component does not parse arbitrary OWL expressions.
 * Inverse/equivalent links are returned from either orientation without calculating
 * closure. Characteristics are explicit RDF types, never reasoner output.
 * @param concept general labels, types and annotations
 * @param domains asserted rdfs:domain values
 * @param ranges asserted rdfs:range values
 * @param superProperties outgoing rdfs:subPropertyOf values
 * @param subProperties incoming rdfs:subPropertyOf subjects
 * @param equivalentProperties explicit owl:equivalentProperty neighbors
 * @param inverseProperties explicit owl:inverseOf neighbors
 * @param characteristics explicitly asserted OWL property characteristics
 */
public record PropertyDescriptor(ConceptDescriptor concept, List<Node> domains, List<Node> ranges,
        List<Node> superProperties, List<Node> subProperties, List<Node> equivalentProperties,
        List<Node> inverseProperties, List<Node> characteristics) {
    /** Copies all structure lists; the source model and query transaction are not retained. */
    public PropertyDescriptor {
        domains = List.copyOf(domains); ranges = List.copyOf(ranges);
        superProperties = List.copyOf(superProperties); subProperties = List.copyOf(subProperties);
        equivalentProperties = List.copyOf(equivalentProperties); inverseProperties = List.copyOf(inverseProperties);
        characteristics = List.copyOf(characteristics);
    }
}
