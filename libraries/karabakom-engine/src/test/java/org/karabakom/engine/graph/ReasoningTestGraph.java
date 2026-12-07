// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.ReadWrite;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;

/**
 * Builds an immutable test snapshot through the package-private publication boundary.
 * The schema and its individuals occupy separate eligible graphs. An external import,
 * repeated triple, self-referencing blank node and excluded graphs exercise the exact
 * RDF copying contract without any external resolver or mutable test dataset escape.
 */
public final class ReasoningTestGraph {
    private ReasoningTestGraph() {}
    /** Returns a fresh test-owned graph to be closed by the caller. */
    public static KnowledgeGraph create() {
        return create("", "");
    }

    /** Adds isolated Turtle premises to the ontology and assertions fixtures respectively. */
    public static KnowledgeGraph create(String schema, String instances) {
        var dataset = DatasetFactory.createTxnMem();
        var families = new LinkedHashMap<String, KnowledgeGraphStatistics.FamilyStatistics>();
        long quads = 0;
        long ontology = 0;
        dataset.begin(ReadWrite.WRITE);
        try {
            for (GraphRole role : List.of(GraphRole.ONTOLOGY, GraphRole.ASSERTIONS,
                    GraphRole.EVIDENCE, GraphRole.DIAGNOSTICS)) {
                String iri = "urn:graph:" + role;
                var model = dataset.getNamedModel(iri);
                String ttl = switch (role) {
                    case ONTOLOGY -> """
                        :A rdfs:subClassOf :B . :B rdfs:subClassOf :C . :C owl:equivalentClass :D .
                        :p rdfs:subPropertyOf :q . :q rdfs:subPropertyOf :r .
                        :r owl:equivalentProperty :alias ; owl:inverseOf :inv ; rdfs:domain :Dom ; rdfs:range :Ran .
                        :schema owl:imports <https://absent.invalid/import> .
                        :Some owl:equivalentClass [ a owl:Restriction ; owl:onProperty :p ; owl:someValuesFrom :A ] .
                        _:blank :loop _:blank . :shared :label "same" .
                        """;
                    case ASSERTIONS -> """
                        :x a :A ; :p :y ; :number "007"^^xsd:integer . :y a :A .
                        :shared :label "same" . _:blank :loop _:blank .
                        """;
                    default -> ":hidden a :A .";
                };
                if (role == GraphRole.ONTOLOGY) ttl += schema;
                if (role == GraphRole.ASSERTIONS) ttl += instances;
                RDFParser.fromString("""
                    @prefix : <urn:t:> .
                    @prefix owl: <http://www.w3.org/2002/07/owl#> .
                    @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                    @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                    """ + ttl, Lang.TURTLE).parse(model);
                var descriptor = new GraphDescriptor(role.name(), iri, Optional.empty(), role,
                        role == GraphRole.ONTOLOGY ? Optional.empty() : Optional.of("fixture.ttl"));
                families.put(iri, new KnowledgeGraphStatistics.FamilyStatistics(descriptor,
                        role == GraphRole.ONTOLOGY ? 1 : 0, model.size()));
                quads += model.size();
                if (role == GraphRole.ONTOLOGY) ontology = model.size();
            }
            dataset.commit();
        } finally { dataset.end(); }
        var stats = new KnowledgeGraphStatistics(UUID.randomUUID(), Instant.now(), "urn:t:schema",
                1, families, quads, ontology, 0, Duration.ZERO, Duration.ZERO);
        return new KnowledgeGraph(dataset, stats, new OntologyDocumentIndex(List.of()));
    }
}
