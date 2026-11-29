// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

/**
 * Nonexclusive classifications based on asserted RDF. CLASS_MEMBER requires an
 * asserted type that is itself explicitly an OWL/RDFS class, or owl:Thing; it is
 * distinct from explicit owl:NamedIndividual. OTHER means no recognized category,
 * not absence from the graph. No namespace-based or OWL inference is performed.
 */
public enum ConceptType {
    OWL_CLASS, RDFS_CLASS, RDF_PROPERTY, OBJECT_PROPERTY, DATATYPE_PROPERTY,
    ANNOTATION_PROPERTY, NAMED_INDIVIDUAL, CLASS_MEMBER, ONTOLOGY, SKOS_CONCEPT,
    CONCEPT_SCHEME, DATATYPE, OTHER
}
