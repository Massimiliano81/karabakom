// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.graph.OntologyGraphView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.setup.Installation;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** A selected edition can contain multiple ontology documents and one exact term source. */
class SemanticOntologySourceTest {
    @TempDir Path directory;

    @Test void conflictingVerifiedDocumentDeclarationsRemainUnclassified() throws Exception {
        String edition="urn:example:edition";
        String term="https://example.org/shared/Term";
        var entries=new java.util.ArrayList<org.karabakom.engine.graph.OntologyDocumentIndex.Entry>();
        for (String source:java.util.List.of("https://example.org/one","https://example.org/two")) {
            var resource=new org.karabakom.engine.ontology.ResolvedOntologyResource(source,source,
                    java.util.Optional.empty(),source,"catalog.xml");
            var document=new org.karabakom.engine.ontology.LoadedOntology(resource,
                    java.util.List.of(source),java.util.List.of(),java.util.List.of(),java.util.List.of(term),1);
            var graph=new org.karabakom.engine.graph.GraphDescriptor("example",edition,
                    java.util.Optional.empty(),org.karabakom.engine.graph.GraphRole.ONTOLOGY,
                    java.util.Optional.empty());
            entries.add(new org.karabakom.engine.graph.OntologyDocumentIndex.Entry(document,graph,
                    java.util.Optional.empty()));
        }
        var constructor=org.karabakom.engine.graph.OntologyDocumentIndex.class.getDeclaredConstructor(java.util.List.class);
        constructor.setAccessible(true);
        var index=constructor.newInstance(entries);
        var model=ModelFactory.createDefaultModel();
        try {
            for (var entry:entries) model.createResource(entry.document().ontologyIris().getFirst())
                    .addProperty(RDF.type,OWL.Ontology);
            model.createResource(term).addProperty(RDF.type,OWL.Class);
            OntologyGraphView.visit(edition,model,(selected,graph) -> assertThrows(IllegalStateException.class,
                    () -> SemanticRegistry.ontologySource(graph,term,selected,index)));
        } finally { model.close(); }
    }

    @Test void verifiedImportedBankingModuleHasExactTermProvenance() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), Files.readString(Path.of("../../config/banking.yaml")));
        var installation = new Installation(directory);
        installation.apply();
        try (var loaded = installation.startup()) {
            String graphIri = "urn:bian:available-1:vocabulary";
            String source = "https://example.org/independent-banking/ontology/scenarios";
            String term = "https://example.org/independent-banking/vocab/BusinessScenario";
            assertEquals(graphIri,loaded.sectorOntologyRoots().get(Installation.Sector.BANKING).get(source));
            assertFalse(loaded.sectorOntologyRoots().get(Installation.Sector.BANKING).containsKey(
                    "https://spec.edmcouncil.org/fibo/ontology/FND/Agreements/Agreements"));
            var actual = new java.util.ArrayList<String>();
            loaded.engine().visitOntologyGraphs((edition,graph) -> {
                if (edition.equals(graphIri)) {
                    actual.add(SemanticRegistry.ontologySource(graph,term,edition,
                            loaded.engine().sparql().documents()));
                    assertThrows(IllegalStateException.class, () -> SemanticRegistry.ontologySource(graph,
                            "https://example.org/independent-banking/vocab/UnavailableTerm",edition,
                            loaded.engine().sparql().documents()));
                }
            });
            assertEquals(java.util.List.of(source),actual);
        }
    }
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
