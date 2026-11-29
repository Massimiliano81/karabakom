// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.jena.graph.Node;

/**
 * Detached immutable description of a named RDF resource, including untyped or
 * reference-only resources. A display label is a presentation choice; original
 * language, datatype and lexical form remain in Node values. No relationships or
 * hierarchy closures are eagerly loaded. Membership means occurrence in a family
 * graph, not authorship; getProvenance distinguishes occurrence roles. Collections
 * are deeply copied and safe for concurrent reads after snapshot closure.
 * @param iri exact resource identity
 * @param localName suffix after the last slash, hash or colon (possibly empty)
 * @param displayLabel chosen literal lexical form, local name or full IRI
 * @param preferredLabel chosen literal, absent when the display is an IRI fallback
 * @param annotations values grouped by configured presentation role
 * @param metadata original annotation predicates and values
 * @param types asserted rdf:type objects, including anonymous references
 * @param classifications nonexclusive asserted categories
 * @param deprecated whether a configured deprecation predicate has boolean true
 * @param graphIris family graphs in which this resource occurs
 */
public record ConceptDescriptor(String iri, String localName, String displayLabel, Optional<Node> preferredLabel,
        Map<AnnotationVocabulary.Role, List<Node>> annotations, Map<String, List<Node>> metadata,
        List<Node> types, Set<ConceptType> classifications, boolean deprecated, List<String> graphIris) {
    /** Copies collections without converting or copying immutable RDF terms. */
    public ConceptDescriptor {
        annotations = annotations.entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
        metadata = metadata.entrySet().stream().collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> List.copyOf(e.getValue())));
        types = List.copyOf(types);
        classifications = Set.copyOf(classifications);
        graphIris = List.copyOf(graphIris);
    }
    /** Returns all values for a role; an absent annotation is a legitimate empty list. */
    public List<Node> values(AnnotationVocabulary.Role role) { return annotations.getOrDefault(role, List.of()); }
}
