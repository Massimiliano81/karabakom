// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.query.AskQueryResult;
import org.karabakom.engine.validation.*;

/**
 * Checks the Core document through the catalog and exercises its structural profile
 * on detached synthetic descriptions. Counts of explicitly typed targets make an
 * empty positive report meaningful for these fixtures. The full-root check resolves
 * a literal citation separately, without adding ontology axioms to the fixture.
 */
class CoreModelIntegrationTest {
    private static final String CORE = "https://karabakom.org/karabakom/ontology/core/";
    private static final String EX = "urn:fixture:core:";
    private static final String PROFILE = "shapes/karabakom-core-shapes.ttl";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();

    @Test
    void standaloneAliasesLoadOnlyCore() {
        var catalog = new OntologyCatalogLoader().load("catalog/catalog-v001.xml");
        var loader = new OntologyLoader(new OntologyResolver(catalog), resources);
        String version = CORE + "0.1.0-SNAPSHOT/";
        for (String alias : List.of(CORE, version)) {
            try (var closure = loader.load(alias)) {
                var model = closure.model();
                var ontology = model.createResource(CORE);
                assertEquals(1, closure.documentCount());
                assertTrue(model.contains(ontology, RDF.type, OWL.Ontology));
                assertTrue(model.contains(ontology, OWL2.versionIRI, model.createResource(version)));
                for (var predicate : List.of(OWL.imports, OWL.sameAs, OWL.equivalentClass, OWL.equivalentProperty)) {
                    assertFalse(model.contains(null, predicate));
                }
                assertEquals(Set.of("ACTIVE", "DRAFT", "DEPRECATED", "RETIRED"), members(model, "ResourceStatus"));
                assertEquals(Set.of("CLASS", "SKOS_CONCEPT", "CAPABILITY", "OBJECT_PROPERTY",
                        "DATATYPE_PROPERTY", "ANNOTATION_PROPERTY", "NAMED_INDIVIDUAL", "DATATYPE"),
                        members(model, "OntologyTermKind"));
            }
        }
    }

    private Set<String> members(Model model, String type) {
        return model.listSubjectsWithProperty(RDF.type, model.createResource(CORE + type)).toList().stream()
                .map(r -> r.getURI().substring(CORE.length())).collect(Collectors.toSet());
    }

    @Test
    void historyConformsWithKnownFocusCoverage() {
        var data = resources.load("core/history.ttl");
        try {
            for (var entry : Map.of("SemanticResource", 1, "ResourceVersion", 2, "SemanticReference", 1).entrySet()) {
                assertEquals(entry.getValue().intValue(),
                        data.listSubjectsWithProperty(RDF.type, data.createResource(CORE + entry.getKey())).toList().size());
            }
            var result = validate(data);
            assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
            assertEquals(List.of(PROFILE), result.shapePaths());
            var rows = """
                    SELECT ?v WHERE {
                      ?v k:isVersionOf <urn:fixture:core:resource> ; k:hasStatus k:ACTIVE ; k:effectiveFrom ?start .
                      OPTIONAL { ?v k:effectiveUntil ?end }
                      BIND("2026-01-01T00:00:00Z"^^xsd:dateTimeStamp AS ?t)
                      FILTER (?start <= ?t && (!BOUND(?end) || ?t < ?end))
                    }
                    """;
            try (var q = QueryExecutionFactory.create("PREFIX k: <" + CORE
                    + "> PREFIX xsd: <http://www.w3.org/2001/XMLSchema#> " + rows, data)) {
                var answers = q.execSelect();
                assertEquals(EX + "second", answers.next().getResource("v").getURI());
                assertFalse(answers.hasNext());
            }
            assertTrue(data.contains(data.createResource(EX + "second"), data.createProperty(CORE + "supersedesVersion"),
                    data.createResource(EX + "first")));
        } finally { data.close(); }
    }

    private ValidationResult validate(Model data) {
        var result = new ShaclValidationEngine().validate(data, ShapeSet.load(500, PROFILE), ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, result.status(), result::toString);
        return result;
    }

    @Test
    void violationsIdentifyEachDefectiveDescription() {
        var data = resources.load("core/invalid.ttl");
        try {
            var result = validate(data);
            assertEquals(ValidationResult.Outcome.NON_CONFORMANT, result.outcome());
            var components = result.findings().stream().collect(Collectors.toMap(
                    f -> f.focus().getURI().substring(EX.length()), f -> f.constraintComponent().getLocalName()));
            assertEquals(Map.of("orphan", "MinCountConstraintComponent", "badStatus", "InConstraintComponent",
                    "noTarget", "MinCountConstraintComponent", "relative", "NodeConstraintComponent",
                    "badKind", "InConstraintComponent", "interval", "LessThanConstraintComponent",
                    "cycle", "SPARQLConstraintComponent", "cross", "SPARQLConstraintComponent",
                    "wrongRepresentation", "NodeConstraintComponent", "emptyInterval", "LessThanConstraintComponent"), components);
        } finally { data.close(); }
    }

    @Test
    void citationResolvesOnlyAgainstSelectedOntologySnapshot() {
        var data = resources.load("core/history.ttl");
        try (var engine = SemanticEngine.open(org.karabakom.engine.SemanticEngineConfiguration.banking())) {
            var literal = data.getResource(EX + "citation").getRequiredProperty(
                    data.createProperty(CORE + "referencedTermIRI")).getLiteral();
            assertEquals("http://www.w3.org/2001/XMLSchema#anyURI", literal.getDatatypeURI());
            String target = literal.getLexicalForm();
            assertFalse(data.containsResource(data.createResource(target)));
            assertTrue(data.contains(data.getResource(EX + "citation"), data.createProperty(CORE + "referencedTermKind"),
                    data.getResource(CORE + "OBJECT_PROPERTY")));
            var ask = "ASK { <" + target + "> a <" + OWL.ObjectProperty.getURI() + "> }";
            assertTrue(((AskQueryResult) engine.sparql().execute(ask)).answer());
            assertTrue(engine.concepts().findConcept(CORE + "ResourceVersion").isPresent());
        } finally { data.close(); }
    }
}
