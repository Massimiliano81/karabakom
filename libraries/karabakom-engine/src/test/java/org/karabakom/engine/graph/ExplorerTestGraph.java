// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.ReadWrite;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;

/**
 * Test-only synthetic snapshot factory at the package-private graph construction
 * boundary. Real engine clients still use KnowledgeGraphBuilder. Two independently
 * parsed graphs exercise scope, family provenance and anonymous-node separation;
 * the caller exclusively owns and closes each returned graph. No shared mutable
 * fixture or network resource is used.
 */
public final class ExplorerTestGraph {
    private ExplorerTestGraph() { }
    /** Returns a fresh transactional snapshot containing deliberately adversarial RDF structures. */
    public static KnowledgeGraph create() {
        var dataset = DatasetFactory.createTxnMem();
        String prefix = """
                @prefix t: <urn:test:> .
                @prefix owl: <http://www.w3.org/2002/07/owl#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
                @prefix skos: <http://www.w3.org/2004/02/skos/core#> .
                @prefix dct: <http://purl.org/dc/terms/> .
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                """;
        long a;
        long b;
        long union;
        dataset.begin(ReadWrite.WRITE);
        try {
            RDFParser.fromString(prefix + """
                    t:A a owl:Class, rdfs:Class; rdfs:label "Person"@en, "Persona"@it, "Human"@en-GB;
                      skos:prefLabel "Person preferred"@en; skos:altLabel "Human being"@en;
                      skos:hiddenLabel "Homo"; skos:definition "An individual human"@en;
                      rdfs:comment "Comment"; dct:description "Description"; dct:abstract "Abstract";
                      rdfs:isDefinedBy t:Ontology; rdfs:seeAlso t:Reference;
                      t:custom "Custom annotation"; t:number "007"^^xsd:integer;
                      rdfs:subClassOf t:B, t:C, t:A, [a owl:Restriction; owl:onProperty t:object; owl:someValuesFrom t:C];
                      owl:equivalentClass t:Equivalent; owl:disjointWith t:Disjoint .
                    t:B a owl:Class; rdfs:subClassOf t:D; rdfs:label "Parent B" .
                    t:C a owl:Class; rdfs:subClassOf t:D .
                    t:D a owl:Class; rdfs:subClassOf t:A .
                    t:Leaf a owl:Class; rdfs:subClassOf t:A .
                    t:NoLabel a owl:Class .
                    t:Untyped t:value "untyped" .
                    t:Deprecated a owl:Class; rdfs:label "Person obsolete"; owl:deprecated true; dct:isReplacedBy t:A .
                    t:IllTyped owl:deprecated "not-a-boolean"^^xsd:boolean .
                    t:Neutral rdfs:label "Neutral" .
                    t:French rdfs:label "Français"@fr .
                    t:OnlyBritish rdfs:label "British"@en-GB .
                    t:Multiple a owl:Class, owl:NamedIndividual, skos:Concept .
                    t:Individual a owl:NamedIndividual, t:A, t:B; rdfs:label "An individual"; t:object t:A .
                    t:ImplicitIndividual a t:A .
                    t:ExternalTypeIndividual a t:UndeclaredType .
                    t:Scheme a skos:ConceptScheme .
                    t:Datatype a rdfs:Datatype .
                    t:rdfProperty a rdf:Property .
                    t:object a owl:ObjectProperty, owl:FunctionalProperty, owl:InverseFunctionalProperty,
                      owl:TransitiveProperty, owl:SymmetricProperty, owl:AsymmetricProperty,
                      owl:ReflexiveProperty, owl:IrreflexiveProperty;
                      rdfs:label "Object property"; rdfs:domain t:A, t:B; rdfs:range t:C, [owl:unionOf (t:A t:B)];
                      rdfs:subPropertyOf t:super; owl:inverseOf t:inverse; owl:equivalentProperty t:equivalent .
                    t:sub rdfs:subPropertyOf t:object .
                    t:inverse2 owl:inverseOf t:object .
                    t:data a owl:DatatypeProperty; rdfs:domain t:B; rdfs:range xsd:string .
                    t:anonymousDomain a owl:ObjectProperty; rdfs:domain [owl:unionOf (t:A t:C)] .
                    t:custom a owl:AnnotationProperty .
                    t:number a owl:AnnotationProperty .
                    t:Ontology a owl:Ontology; rdfs:label "Fixture ontology"; owl:versionIRI t:OntologyV1; owl:imports t:Imported .
                    t:IncomingEquivalent owl:equivalentClass t:A .
                    t:Individual owl:sameAs t:OtherIndividual; owl:differentFrom t:Different .
                    t:object owl:propertyDisjointWith t:data .
                    t:Rank1 rdfs:label "needle" .
                    t:Rank2 rdfs:label "needle prefix" .
                    t:Rank3 rdfs:label "a needle inside" .
                    t:Rank4 skos:altLabel "needle alternative" .
                    t:Rank5 skos:definition "needle definition" .
                    t:Unicode rdfs:label "Città 東京"; skos:altLabel "A \\"quote\\" and \\\\ slash" .
                    <urn:test:Trailing/> t:value "slash" .
                    <urn:test:Fragment#> t:value "fragment" .
                    """, Lang.TURTLE).parse(dataset.getNamedModel("urn:test:graph:a"));
            RDFParser.fromString(prefix + """
                    t:A a owl:Class; rdfs:label "Person"@en; t:other "Other subject statement" .
                    t:Referrer t:references t:A .
                    t:Secret a owl:Class; rdfs:label "Secret label" .
                    t:OnlyReferenced t:references t:UnknownReference .
                    t:D rdfs:subClassOf t:RemoteParent .
                    t:RemoteParent a owl:Class; rdfs:label "Remote parent" .
                    t:Imported a owl:Ontology .
                    t:Individual a t:Secret .
                    t:AnnotationTarget t:custom "Annotation declared in the other authorized graph" .
                    t:Lexical t:value "01"^^xsd:integer, "1"^^xsd:integer, "1"^^xsd:string, "1"@it .
                    <https://example.org/Città> rdfs:label "Unicode IRI" .
                    """, Lang.TURTLE).parse(dataset.getNamedModel("urn:test:graph:b"));
            var wide = new StringBuilder(prefix);
            for (int i = 0; i < 120; i++) {
                wide.append("t:WideChild").append(i).append(" a owl:Class; rdfs:subClassOf t:WideRoot; rdfs:label \"Wide child ")
                        .append(i).append("\" .\n");
            }
            for (int i = 0; i < 55; i++) {
                wide.append("t:Deep").append(i).append(" rdfs:subClassOf t:Deep").append(i + 1).append(" .\n");
            }
            RDFParser.fromString(wide.toString(), Lang.TURTLE).parse(dataset.getNamedModel("urn:test:graph:a"));
            a = dataset.getNamedModel("urn:test:graph:a").size();
            b = dataset.getNamedModel("urn:test:graph:b").size();
            union = dataset.getUnionModel().size();
            dataset.commit();
        } catch (RuntimeException | Error e) { dataset.abort(); dataset.close(); throw e; }
        finally { if (dataset.isInTransaction()) { dataset.end(); } }
        var families = Map.of("urn:test:graph:a", new KnowledgeGraphStatistics.FamilyStatistics(
                new GraphDescriptor("a", "urn:test:graph:a", Optional.of("1")), 1, a),
                "urn:test:graph:b", new KnowledgeGraphStatistics.FamilyStatistics(
                new GraphDescriptor("b", "urn:test:graph:b", Optional.empty()), 1, b));
        return new KnowledgeGraph(dataset, new KnowledgeGraphStatistics(UUID.randomUUID(), Instant.now(), "urn:test:Ontology", 2,
                families, a + b, union, 0, Duration.ZERO, Duration.ZERO), new OntologyDocumentIndex(List.of()));
    }
}
