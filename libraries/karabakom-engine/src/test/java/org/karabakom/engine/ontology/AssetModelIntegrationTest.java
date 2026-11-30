// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.validation.*;

/**
 * Exercises the asset vocabulary in isolation and through the default composition.
 * The validation data includes the native subclass axioms so SHACL can recognize
 * application and agent identities without materializing inferred RDF types.
 * Fixtures describe one snapshot and cannot demonstrate durable revision retention.
 */
class AssetModelIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String ASSET = BASE + "asset/";
    private static final String CORE = BASE + "core/";
    private static final String RELEASE = "0.1.0-SNAPSHOT/";
    private static final String EX = "urn:fixture:asset:";
    private static final String PREFIXES = "PREFIX a: <" + ASSET + "> PREFIX k: <" + CORE
            + "> PREFIX ex: <" + EX + "> PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#> ";
    private static final String PROFILE = "shapes/karabakom-asset-shapes.ttl";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyLoader loader = new OntologyLoader(new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/catalog-v001.xml")), resources);

    @Test
    void aliasesResolveExactNativeVocabulary() {
        for (String alias : List.of(ASSET, ASSET + RELEASE)) {
            try (var closure = loader.load(alias)) {
                var model = closure.model();
                var ontology = model.getResource(ASSET);
                assertEquals(2, closure.documentCount());
                assertEquals(154, model.size());
                assertEquals(List.of(model.getResource(CORE + RELEASE)),
                        model.listObjectsOfProperty(OWL.imports).toList());
                assertTrue(model.contains(ontology, OWL2.versionIRI, model.getResource(ASSET + RELEASE)));
                for (var entry : Map.of(OWL.Class, Set.of("DigitalAsset", "SoftwareSystem", "AIAgent",
                        "SoftwareService", "Application", "ProviderRole"), OWL.ObjectProperty,
                        Set.of("hasProviderRole", "dependsOnAsset", "hasComponent")).entrySet()) {
                    assertEquals(entry.getValue(), model.listSubjectsWithProperty(RDF.type, entry.getKey())
                            .toList().stream().filter(s -> ASSET.equals(s.getNameSpace()))
                            .map(s -> s.getLocalName()).collect(Collectors.toSet()));
                }
            }
        }
    }

    private ValidationResult validate(Model data) {
        var profiles = ShapeSet.load(500, "shapes/karabakom-core-shapes.ttl", PROFILE);
        var result = new ShaclValidationEngine().validate(data, profiles, ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, result.status(), result::toString);
        return result;
    }

    private boolean ask(Model model, String pattern) {
        try (var query = QueryExecutionFactory.create(PREFIXES + "ASK { " + pattern + " }", model)) {
            return query.execAsk();
        }
    }

    @Test
    void revisionScopedBankingDescriptionsConform() {
        var data = resources.load("asset/banking.ttl");
        try (var closure = loader.load(ASSET)) {
            data.add(closure.model());
            assertTrue(ask(data, "ex:bank2 k:supersedesVersion ex:bank1 ; k:isVersionOf ex:bank ; "
                    + "a:hasComponent ex:ledger ; a:hasProviderRole ex:bankProvider . ex:bank1 k:isVersionOf ex:bank . "
                    + "ex:risk1 k:isVersionOf ex:risk ; a:dependsOnAsset ex:ledger ; a:hasProviderRole ex:riskProvider . "
                    + "ex:risk a a:AIAgent, a:Application . ex:ledger a a:SoftwareService . "
                    + "FILTER NOT EXISTS { ex:bank1 a:hasComponent ?c }"));
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(data).outcome());
            try (var query = QueryExecutionFactory.create(PREFIXES
                    + "SELECT DISTINCT ?s WHERE { ?s a/rdfs:subClassOf* k:SemanticResource }", data)) {
                assertEquals(Set.of("bank", "risk", "ledger"), org.apache.jena.atlas.iterator.Iter.toList(query.execSelect()).stream()
                        .map(row -> row.getResource("s").getLocalName()).collect(Collectors.toSet()));
            }
            assertEquals(3, data.listSubjectsWithProperty(RDF.type, data.getResource(CORE + "ResourceVersion")).toList().size());
            assertEquals(2, data.listSubjectsWithProperty(RDF.type, data.getResource(ASSET + "ProviderRole")).toList().size());
        } finally { data.close(); }
    }

    @Test
    void combinedProfilesIdentifyExactDefects() {
        var data = resources.load("asset/invalid.ttl");
        try (var closure = loader.load(ASSET)) {
            data.add(closure.model());
            var result = validate(data);
            var counts = result.findings().stream().collect(Collectors.groupingBy(f ->
                    (f.focus().isBlank() ? "anonymous" : f.focus().getLocalName()) + "/"
                            + f.constraintComponent().getLocalName(), Collectors.counting()));
            assertEquals(Map.of("anonymous/NodeKindConstraintComponent", 2L, "self/SPARQLConstraintComponent", 1L,
                    "component/ClassConstraintComponent", 1L, "provider/ClassConstraintComponent", 1L,
                    "orphan/MinCountConstraintComponent", 1L, "untyped/ClassConstraintComponent", 1L,
                    "detached/MinCountConstraintComponent", 1L, "wrongOwner/ClassConstraintComponent", 1L), counts, result::toString);
        } finally { data.close(); }
    }

    @Test
    void softwareKindsShareOnlyTheDeclaredAssetSemantics() {
        var data = resources.load("asset/banking.ttl");
        try (var closure = loader.load(ASSET); var engine = SemanticEngine.open()) {
            data.add(closure.model());
            var inferred = ModelFactory.createInfModel(org.apache.jena.reasoner.ReasonerRegistry.getOWLMicroReasoner(), data);
            try {
                for (String name : List.of("bank", "risk", "ledger")) {
                    assertTrue(ask(inferred, "ex:" + name + " a a:SoftwareSystem, k:SemanticResource"));
                }
                assertFalse(ask(inferred, "ex:risk1 a:hasComponent ex:ledger"));
                assertFalse(ask(inferred, "ex:bank1 a:hasProviderRole ?role"));
                assertFalse(ask(inferred, "?s ?p ?o FILTER (STRSTARTS(STR(?p), '" + BASE + "capability/') || "
                        + "STRSTARTS(STR(?p), '" + BASE + "governance/') || STRSTARTS(STR(?p), '" + BASE + "interface/'))"));
            } finally { inferred.close(); }
            assertTrue(engine.concepts().findConcept(ASSET + "SoftwareService").isPresent());
        } finally { data.close(); }
    }
}
