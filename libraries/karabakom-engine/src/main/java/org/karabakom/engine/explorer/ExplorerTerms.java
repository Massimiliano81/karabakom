// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.net.URI;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.riot.out.NodeFmtLib;

/**
 * Package-local vocabulary and native RDF-term serialization shared by query
 * templates. No caller input is accepted as syntax. Identity is validated without
 * normalization, dereferencing, stripping fragments or modifying trailing slashes.
 */
final class ExplorerTerms {
    static final String RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
    static final String RDFS = "http://www.w3.org/2000/01/rdf-schema#";
    static final String OWL = "http://www.w3.org/2002/07/owl#";
    static final String SKOS = "http://www.w3.org/2004/02/skos/core#";
    static final String DCT = "http://purl.org/dc/terms/";
    static final String TYPE = RDF + "type";
    static final String SUBCLASS = RDFS + "subClassOf";
    static final Map<ConceptType, String> TYPES = Map.ofEntries(
            Map.entry(ConceptType.OWL_CLASS, OWL + "Class"), Map.entry(ConceptType.RDFS_CLASS, RDFS + "Class"),
            Map.entry(ConceptType.RDF_PROPERTY, RDF + "Property"), Map.entry(ConceptType.OBJECT_PROPERTY, OWL + "ObjectProperty"),
            Map.entry(ConceptType.DATATYPE_PROPERTY, OWL + "DatatypeProperty"), Map.entry(ConceptType.ANNOTATION_PROPERTY, OWL + "AnnotationProperty"),
            Map.entry(ConceptType.NAMED_INDIVIDUAL, OWL + "NamedIndividual"), Map.entry(ConceptType.ONTOLOGY, OWL + "Ontology"),
            Map.entry(ConceptType.SKOS_CONCEPT, SKOS + "Concept"), Map.entry(ConceptType.CONCEPT_SCHEME, SKOS + "ConceptScheme"),
            Map.entry(ConceptType.DATATYPE, RDFS + "Datatype"));
    private ExplorerTerms() { }
    /** Validates an absolute IRI and delegates escaping to Jena's RDF serializer. */
    static String iri(String iri) {
        if (iri == null) { throw new IllegalArgumentException("Resource IRI must not be null"); }
        try { if (!URI.create(iri).isAbsolute()) { throw new IllegalArgumentException("Resource IRI must be absolute"); } }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Invalid absolute resource IRI", e); }
        return NodeFmtLib.strNT(NodeFactory.createURI(iri));
    }
    static String literal(String value) { return NodeFmtLib.strNT(NodeFactory.createLiteralString(value)); }
    static String iris(Collection<String> values) { return values.stream().map(ExplorerTerms::iri).collect(Collectors.joining(" ")); }
    static String local(String iri) {
        int split = Math.max(iri.lastIndexOf('/'), Math.max(iri.lastIndexOf('#'), iri.lastIndexOf(':')));
        return iri.substring(split + 1);
    }
    static String page(PageRequest page) { return " LIMIT " + (page.size() + 1) + " OFFSET " + page.offset(); }
    /** Tests asserted membership in an explicitly declared class without consulting a reasoner. */
    static String member(String variable) {
        return "EXISTS { " + variable + " a ?memberType . FILTER(?memberType = " + iri(OWL + "Thing")
                + " || EXISTS { ?memberType a ?classKind . VALUES ?classKind { " + iri(OWL + "Class") + " " + iri(RDFS + "Class") + " } }) }";
    }
}
