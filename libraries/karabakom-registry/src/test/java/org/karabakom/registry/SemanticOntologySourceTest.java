// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.graph.OntologyGraphView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A selected edition can contain multiple ontology documents and one exact term source. */
class SemanticOntologySourceTest {
    @Test void selectedDefinitionMustBelongToAnOntologyInTheSameEdition() {
        var model=ModelFactory.createDefaultModel();
        try {
            var core=model.createResource("https://example.org/core/");
            var annotations=model.createResource("https://example.org/annotations/");
            var supply=model.createResource("https://example.org/supply/");
            for (var source:new org.apache.jena.rdf.model.Resource[]{core,annotations,supply})
                source.addProperty(RDF.type,OWL.Ontology);
            var term=model.createResource("https://example.org/construct/Cargo");
            term.addLiteral(RDFS.isDefinedBy,model.createTypedLiteral(supply.getURI(),
                    "http://www.w3.org/2001/XMLSchema#anyURI"));
            OntologyGraphView.visit("edition",model,(edition,graph) ->
                    assertEquals(supply.getURI(),SemanticRegistry.ontologySource(graph,term.getURI())));
            term.removeAll(RDFS.isDefinedBy);
            OntologyGraphView.visit("edition",model,(edition,graph) -> assertThrows(IllegalStateException.class,
                    () -> SemanticRegistry.ontologySource(graph,term.getURI())));
            term.addProperty(RDFS.isDefinedBy,model.createResource("https://example.org/foreign/"));
            OntologyGraphView.visit("edition",model,(edition,graph) -> assertThrows(IllegalStateException.class,
                    () -> SemanticRegistry.ontologySource(graph,term.getURI())));
            term.removeAll(RDFS.isDefinedBy);
            core.removeAll(RDF.type);
            annotations.removeAll(RDF.type);
            OntologyGraphView.visit("edition",model,(edition,graph) ->
                    assertEquals(supply.getURI(),SemanticRegistry.ontologySource(graph,term.getURI())));
        } finally { model.close(); }
    }
}
