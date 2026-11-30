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
import org.apache.jena.reasoner.ReasonerRegistry;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.validation.*;

/**
 * Checks logical observation structure and explicit schema pins in synthetic metadata.
 * Tests inspect asserted descriptions with independently selected profiles. The citation
 * test resolves literal targets in a separate document, keeping vendor imports and
 * relationship inference out of standalone validation. No fixture contains financial
 * observations or supplies evidence of operational freshness.
 */
class DataModelIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String DATA = BASE + "data/";
    private static final String RELEASE = "0.1.0-SNAPSHOT/";
    private static final String EX = "urn:fixture:data:";
    private static final String PREFIX = "PREFIX d: <" + DATA + "> PREFIX k: <" + BASE + "core/> "
            + "PREFIX a: <" + BASE + "asset/> PREFIX ex: <" + EX + "> "
            + "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#> PREFIX xsd: <http://www.w3.org/2001/XMLSchema#> ";
    private static final String CORE_SHAPES = "shapes/karabakom-core-shapes.ttl";
    private static final String ASSET_SHAPES = "shapes/karabakom-asset-shapes.ttl";
    private static final String DATA_SHAPES = "shapes/karabakom-data-shapes.ttl";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyResolver resolver = new OntologyResolver(new OntologyCatalogLoader().load("catalog/catalog-v001.xml"));
    private final OntologyLoader loader = new OntologyLoader(resolver, resources);

    private static boolean ask(Model m, String pattern) {
        try (var q = QueryExecutionFactory.create(PREFIX + "ASK { " + pattern + " }", m)) {
            return q.execAsk();
        }
    }

    private static ValidationResult validate(Model m, String... profiles) {
        var report = new ShaclValidationEngine().validate(m, ShapeSet.load(1000, profiles), ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, report.status(), report::toString);
        return report;
    }

    @Test
    void aliasesLoadOnlyDataAssetAndCore() {
        for (String alias : List.of(DATA, DATA + RELEASE)) {
            try (var closure = loader.load(alias)) {
                assertEquals(3, closure.documentCount());
                var m = closure.model();
                assertEquals(212, m.size());
                var ontology = m.getResource(DATA);
                assertEquals(Set.of(ontology, m.getResource(BASE + "core/"), m.getResource(BASE + "asset/")),
                        m.listSubjectsWithProperty(RDF.type, OWL.Ontology).toSet());
                assertEquals(Set.of(m.getResource(BASE + "core/" + RELEASE), m.getResource(BASE + "asset/" + RELEASE)),
                        m.listObjectsOfProperty(ontology, OWL.imports).toSet());
                assertTrue(m.contains(ontology, OWL2.versionIRI, m.getResource(DATA + RELEASE)));
                assertTrue(ask(m, "d:Dataset rdfs:subClassOf a:DigitalAsset . d:DataSchema rdfs:subClassOf k:SemanticResource . "
                        + "d: a <http://www.w3.org/2002/07/owl#Ontology> ; <http://purl.org/dc/terms/license> "
                        + "<https://www.apache.org/licenses/LICENSE-2.0.txt>"));
            }
        }
    }

    @Test
    void completeDataFixtureHasNonemptyFocusCoverage() {
        var data = resources.load("data/banking.ttl");
        try (var closure = loader.load(DATA)) {
            for (var entry : Map.of("Dataset", 3, "DataSchema", 3, "DataElement", 21).entrySet()) {
                assertEquals(entry.getValue().intValue(), data.listSubjectsWithProperty(RDF.type,
                        data.getResource(DATA + entry.getKey())).toList().size());
            }
            assertEquals(8, data.listSubjectsWithProperty(RDF.type, data.getResource(BASE + "core/ResourceVersion")).toList().size());
            data.add(closure.model());
            var report = validate(data, CORE_SHAPES, ASSET_SHAPES, DATA_SHAPES);
            assertEquals(ValidationResult.Outcome.CONFORMANT, report.outcome(), report::toString);
        } finally { data.close(); }
    }

    @Test
    void inspectTheRepeatableUnitAndItsHistoricalCommitment() {
        var m = resources.load("data/banking.ttl");
        try (var q = QueryExecutionFactory.create(PREFIX + """
                SELECT ?qualifier WHERE {
                  ex:archive1 d:describedBySchemaRevision ?schema .
                  ?schema d:observationGrain ex:loanAtClose ; d:observedSubject ex:loan ;
                          d:temporalBasis ex:historicalClosing ; d:hasElement ?qualifier, ex:close1Principal .
                  ?qualifier d:qualifiesElement ex:close1Principal ; d:maximumOccurrences 1 .
                }
                """, m)) {
            assertEquals(Set.of("close1Loan", "close1Currency", "close1Date"),
                    org.apache.jena.atlas.iterator.Iter.toList(q.execSelect()).stream()
                            .map(row -> row.getResource("qualifier").getLocalName()).collect(Collectors.toSet()));
            assertTrue(ask(m, "ex:operations1 d:describedBySchemaRevision/d:temporalBasis ex:operationalObservation . "
                    + "ex:archive2 d:describedBySchemaRevision ex:close2 ; k:supersedesVersion ex:archive1 . "
                    + "ex:close2 k:supersedesVersion ex:close1 ; d:hasElement ex:close2Book . "
                    + "ex:close2Book d:minimumOccurrences 1 ; d:identifierScheme/d:namingAuthority ex:ledgerOffice . "
                    + "ex:close1Loan d:identifierScheme/d:namingAuthority ex:loanRegistry . "
                    + "FILTER NOT EXISTS { ex:archive1 d:describedBySchemaRevision ex:close2 } "
                    + "FILTER NOT EXISTS { ex:close1 d:hasElement ex:close2Book }"));
        } finally { m.close(); }
    }

    @Test
    void sharedDecimalAndLabelPreserveDistinctInformationRoles() {
        var data = resources.load("data/banking.ttl");
        try (var closure = loader.load(DATA)) {
            data.add(closure.model());
            var m = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), data);
            try {
                assertTrue(ask(m, "ex:operations a a:DigitalAsset, k:SemanticResource . ex:archiveSchema a k:SemanticResource . "
                        + "ex:live1Principal rdfs:label ?label ; d:logicalDatatype ?decimal ; d:elementRole ex:principalAmount . "
                        + "ex:risk1Exposure rdfs:label ?label ; d:logicalDatatype ?decimal ; d:elementRole ex:exposureIncludingPrincipalInterestFees . "
                        + "ex:risk1 d:hasElement ex:risk1PrincipalPart, ex:risk1Interest, ex:risk1Fees ."));
                assertFalse(m.contains(m.getResource(EX + "live1Principal"), OWL.sameAs, m.getResource(EX + "risk1Exposure")));
            } finally { m.close(); }
        } finally { data.close(); }
    }

    @Test
    void contractCitesOriginalElementAcrossSchemaEvolution() {
        var data = resources.load("data/banking.ttl");
        var contracts = resources.load("capability/banking.ttl");
        var links = resources.load("data/contract-citation.ttl");
        try (var schema = loader.load(DATA); var capability = loader.load(BASE + "capability/")) {
            data.add(contracts).add(links).add(schema.model()).add(capability.model());
            var report = validate(data, CORE_SHAPES, ASSET_SHAPES, DATA_SHAPES, "shapes/karabakom-capability-shapes.ttl");
            assertEquals(ValidationResult.Outcome.CONFORMANT, report.outcome(), report::toString);
            assertTrue(ask(data, "<urn:fixture:capability:closing1Amount> k:hasSemanticReference ex:elementCitation . "
                    + "ex:elementCitation k:referencedTermKind k:NAMED_INDIVIDUAL ; k:referencedTermIRI ?iri . "
                    + "ex:close1 d:hasElement ?target . FILTER (STR(?target) = STR(?iri) && datatype(?iri) = xsd:anyURI) "
                    + "FILTER NOT EXISTS { ex:close2 d:hasElement ?target }"));
        } finally { data.close(); contracts.close(); links.close(); }
    }

    @Test
    void verifyCitationsAgainstEachPackagedSourceDocument() {
        var m = resources.load("data/banking.ttl");
        try {
            for (var citation : m.listSubjectsWithProperty(RDF.type, m.getResource(BASE + "core/SemanticReference")).toList()) {
                var term = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedTermIRI")).getString();
                var version = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedOntologyVersionIRI")).getString();
                var ontology = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedOntologyIRI")).getString();
                var kind = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedTermKind")).getResource();
                var declarationType = Map.of("CLASS", OWL.Class, "OBJECT_PROPERTY", OWL.ObjectProperty).get(kind.getLocalName());
                assertNotNull(declarationType, term);
                var path = resolver.resolve(version);
                var declared = resources.load(path.resourcePath(), path.language().orElseThrow(), version);
                try {
                    assertTrue(declared.contains(declared.getResource(ontology), OWL2.versionIRI, declared.getResource(version)));
                    assertTrue(declared.contains(declared.getResource(term), RDF.type,
                            declarationType), term);
                } finally { declared.close(); }
            }
            assertEquals(3, m.listSubjectsWithProperty(RDF.type, m.getResource(BASE + "core/SemanticReference")).toList().size());
        } finally { m.close(); }
    }

    @Test
    void combinedProfilesReportExactDefects() {
        var data = resources.load("data/banking.ttl");
        var invalid = resources.load("data/invalid.ttl");
        try (var closure = loader.load(DATA)) {
            data.add(closure.model()).add(invalid);
            var findings = validate(data, CORE_SHAPES, ASSET_SHAPES, DATA_SHAPES).findings().stream()
                    .map(f -> f.focus().getLocalName() + "/" + f.constraintComponent().getLocalName().replace("ConstraintComponent", ""))
                    .sorted().toList();
            var expected = List.of("emptyData/Node", "emptySchema/Node", "badData/Node", "identityPin/Class",
                    "emptySchema/Class", "emptySchema/MinCount", "emptySchema/MinCount", "emptySchema/MinCount", "emptySchema/MinCount",
                    "live1Currency/SPARQL", "risk1Domains/HasValue", "close1Loan/MaxCount", "close1Loan/SPARQL",
                    "orphan/MinCount", "orphan/Node", "orphan/Or", "untyped/Class", "untyped/MinCount", "untyped/MinInclusive",
                    "ledgerKeys/MaxCount", "badCitation/Node");
            assertEquals(expected.stream().sorted().toList(), findings);
        } finally { data.close(); invalid.close(); }
    }
}
