// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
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
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.validation.*;

/**
 * Inspects descriptive access commitments in local native closures. The positive graph
 * reuses the accepted contract histories and adds synthetic protocol metadata. Each
 * negative case changes one predicate on a fresh copy so overlapping shape targets
 * have predictable focus nodes. The optional Data join resolves exact literal citations.
 * These tests never interpret selectors, fetch artifacts or contact providers.
 */
class InterfaceModelIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String NS = BASE + "interface/";
    private static final String RELEASE = "0.1.0-SNAPSHOT/";
    private static final String EX = "urn:fixture:interface:";
    private static final String TEST = EX + "test:";
    private static final String PREFIXES = "PREFIX i: <" + NS + "> PREFIX c: <" + BASE + "capability/> PREFIX k: <"
            + BASE + "core/> PREFIX a: <" + BASE + "asset/> PREFIX ex: <" + EX + "> PREFIX bank: <urn:fixture:capability:> "
            + "PREFIX d: <" + BASE + "data/> PREFIX hist: <urn:fixture:data:> ";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyLoader loader = new OntologyLoader(new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/catalog-v001.xml")), resources);

    private void addFile(Model target, String path) {
        var source = resources.load(path);
        try { target.add(source); } finally { source.close(); }
    }

    private Model descriptions() {
        var data = resources.load("interface/bindings.ttl");
        addFile(data, "capability/banking.ttl");
        try (var closure = loader.load(NS)) { data.add(closure.model()); }
        return data;
    }

    private static ShapeSet profiles(boolean withData) {
        var names = new java.util.ArrayList<>(List.of("core", "asset", "capability", "interface"));
        if (withData) names.add("data");
        return ShapeSet.load(1500, names.stream().map(n -> "shapes/karabakom-" + n + "-shapes.ttl").toArray(String[]::new));
    }

    private static ValidationResult validate(Model m, ShapeSet shapes) {
        var report = new ShaclValidationEngine().validate(m, shapes, ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, report.status(), report::toString);
        return report;
    }

    private static void ask(Model model, String pattern) {
        try (var q = QueryExecutionFactory.create(PREFIXES + "ASK { " + pattern + " }", model)) {
            assertTrue(q.execAsk(), pattern);
        }
    }

    @Test
    void bothAliasesResolveTheExactNativeVocabulary() {
        for (String alias : List.of(NS, NS + RELEASE)) {
            try (var closure = loader.load(alias)) {
                var m = closure.model();
                var header = m.getResource(NS);
                assertEquals(4, closure.documentCount());
                assertEquals(486, m.size());
                assertEquals(Set.of(header, m.getResource(BASE + "core/"), m.getResource(BASE + "asset/"),
                        m.getResource(BASE + "capability/")), m.listSubjectsWithProperty(RDF.type, OWL.Ontology).toSet());
                assertEquals(Set.of(m.getResource(BASE + "core/" + RELEASE), m.getResource(BASE + "capability/" + RELEASE)),
                        m.listObjectsOfProperty(header, OWL.imports).toSet());
                assertTrue(m.contains(header, OWL2.versionIRI, m.getResource(NS + RELEASE)));
                ask(m, "i: <http://purl.org/dc/terms/license> <https://www.apache.org/licenses/LICENSE-2.0.txt>");
                var inventory = Map.of(
                        OWL.Class, "TechnicalInterface InterfaceOperation Endpoint InterfaceSpecification ProtocolBinding "
                                + "ParameterCorrespondence ObservationContainer ProtocolKind InteractionMode "
                                + "ParameterLocation",
                        OWL.ObjectProperty, "hasOperation usesEndpoint specifiedBy protocol exposesOfferingRevision "
                                + "implementsContractRevision usesOperation interactionMode hasCorrespondence "
                                + "hasContainer unsupportedSlot contractSlot withinContainer location",
                        OWL.DatatypeProperty, "operationIdentifier protocolVersion httpMethod routeTemplate advertisedSkill securityMetadata "
                                + "inputMediaType outputMediaType accessLocation transport artifactLocation artifactKind "
                                + "dialectVersion artifactDigest selector selectorNotation technicalSchemaDialect "
                                + "technicalInputSchema technicalOutputSchema emptyTechnicalInput emptyTechnicalOutput");
                inventory.forEach((type, names) -> assertEquals(Set.copyOf(Arrays.asList(names.split(" "))),
                        m.listSubjectsWithProperty(RDF.type, type).toList().stream().filter(r -> NS.equals(r.getNameSpace()))
                                .map(r -> r.getLocalName()).collect(Collectors.toSet())));
            }
        }
    }

    @Test
    void declaredBindingsConformWithKnownFocusPopulations() {
        var data = descriptions();
        try {
            var operation=data.getResource(EX+"agent1Op");
            var security=data.getProperty(NS+"securityMetadata");
            operation.addLiteral(security,"{\"requirements\":[{\"schemes\":{}}],\"schemes\":{}}");
            var types = Map.of("TechnicalInterface", 3, "ProtocolBinding", 4, "InterfaceOperation", 5, "Endpoint", 4,
                    "InterfaceSpecification", 3, "ParameterCorrespondence", 20, "ObservationContainer", 1);
            types.forEach((type, count) -> assertEquals(count.intValue(),
                    data.listSubjectsWithProperty(RDF.type, data.getResource(NS + type)).toList().size(), type));
            assertEquals(5, data.listSubjectsWithProperty(data.getProperty(NS + "exposesOfferingRevision")).toList().size());
            var result = validate(data, profiles(false));
            assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
            var malformed=ModelFactory.createDefaultModel();
            try {
                malformed.add(data);
                malformed.removeAll(operation,security,null);
                malformed.add(operation,security,malformed.createTypedLiteral(7));
                assertEquals(ValidationResult.Outcome.NON_CONFORMANT,
                        validate(malformed,profiles(false)).outcome());
            } finally { malformed.close(); }
        } finally { data.close(); }
    }

    @Test
    void revisionPinsExposeOperationArtifactAndProviderWithoutInvokingThem() {
        var data = descriptions();
        try (var q = QueryExecutionFactory.create(PREFIXES + """
                SELECT ?binding ?protocol ?mode WHERE {
                  ?binding i:exposesOfferingRevision bank:historyOffering1 ;
                           i:implementsContractRevision bank:closing1 ; i:interactionMode ?mode ;
                           i:usesOperation/i:protocol ?protocol .
                  bank:historyOffering1 c:providerDeclaration/^a:hasProviderRole/k:isVersionOf bank:financeAgent .
                }
                """, data)) {
            assertEquals(Set.of("rest1Binding/REST/REQUEST_RESPONSE", "tool1Binding/MCP/REQUEST_RESPONSE",
                    "agent1Binding/A2A/TASK", "agent1Binding/A2A/STREAM"),
                    org.apache.jena.atlas.iterator.Iter.toList(q.execSelect()).stream().map(row ->
                            row.getResource("binding").getLocalName() + "/" + row.getResource("protocol").getLocalName()
                            + "/" + row.getResource("mode").getLocalName()).collect(Collectors.toSet()));
            ask(data, "ex:rest2Binding k:supersedesVersion ex:rest1Binding ; i:usesOperation ex:rest2Op ; "
                    + "i:exposesOfferingRevision bank:historyOffering2 ; i:implementsContractRevision bank:closing2 . "
                    + "ex:rest1 i:hasOperation ex:rest1Op . ex:rest2 i:hasOperation ex:rest2Op . "
                    + "ex:rest1Op i:usesEndpoint ex:rest1Endpoint ; i:specifiedBy ex:rest1Doc ; i:httpMethod 'GET' . "
                    + "ex:rest2Op i:usesEndpoint ex:rest2Endpoint ; i:specifiedBy ex:rest2Doc . "
                    + "ex:rest1Doc k:isVersionOf ex:restDoc ; k:versionIdentifier '1' ; i:artifactLocation ?artifact . "
                    + "ex:rest1Endpoint i:accessLocation ?address . ex:rest1Loan i:selector 'loan' ; i:location i:PATH . "
                    + "ex:tool1Loan i:selector 'account_key' ; i:location i:ARGUMENT . "
                    + "ex:agent1Op i:advertisedSkill 'loan-history' ; i:operationIdentifier 'submitMessage' . "
                    + "ex:agent1Binding i:unsupportedSlot bank:closing1Currency . FILTER NOT EXISTS { ex:agent1Binding i:hasCorrespondence ?field }");
        } finally { data.close(); }
    }

    @Test
    void groupedSelectorsRetainTheirOriginalObservationAndElementCitations() {
        var data = descriptions();
        try (var closure = loader.load(BASE + "data/")) {
            data.add(closure.model());
            addFile(data, "data/banking.ttl");
            addFile(data, "data/contract-citation.ttl");
            addFile(data, "interface/observations.ttl");
            var result = validate(data, profiles(true));
            assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
            try (var query = QueryExecutionFactory.create(PREFIXES + """
                    SELECT ?selector ?element WHERE {
                      ex:batch1 i:hasContainer ex:rows ; i:hasCorrespondence ?field .
                      ?field i:withinContainer ex:rows ; i:contractSlot ex:observations ; i:selector ?selector ;
                             k:hasSemanticReference/k:referencedTermIRI ?iri .
                      hist:close1 d:hasElement ?element . FILTER (STR(?element) = STR(?iri))
                    }
                    """, data)) {
                assertEquals(Set.of("/loan/close1Loan", "/amount/close1Principal", "/currency/close1Currency", "/date/close1Date"),
                        org.apache.jena.atlas.iterator.Iter.toList(query.execSelect()).stream().map(row ->
                                row.getLiteral("selector").getString() + "/" + row.getResource("element").getLocalName()).collect(Collectors.toSet()));
            }
            ask(data, "ex:rest1Binding i:hasCorrespondence/i:contractSlot bank:closing1Amount . "
                    + "bank:closing1Amount k:hasSemanticReference/k:referencedTermIRI ?iri . "
                    + "ex:rowAmount k:hasSemanticReference/k:referencedTermIRI ?iri . "
                    + "ex:rows k:hasSemanticReference/k:referencedTermIRI ?schema . FILTER (str(?schema) = str(hist:close1)) "
                    + "hist:close2 k:supersedesVersion hist:close1 . FILTER NOT EXISTS { hist:close2 d:hasElement hist:close1Principal }");
        } finally { data.close(); }
    }

    @Test
    void eachDefectiveEditProducesItsExactFindings() {
        var base = descriptions();
        var cases = resources.load("interface/invalid.ttl");
        try {
            var shapes = profiles(false);
            var subject = cases.getProperty(TEST + "subject");
            var edits = cases.listSubjectsWithProperty(subject).toList();
            assertEquals(16, edits.size());
            for (var edit : edits) {
                var m = ModelFactory.createDefaultModel();
                try {
                    m.add(base);
                    var focus = edit.getRequiredProperty(subject).getResource();
                    var predicate = m.getProperty(edit.getRequiredProperty(cases.getProperty(TEST + "predicate")).getResource().getURI());
                    if (!edit.hasProperty(cases.getProperty(TEST + "keep"))) m.removeAll(focus, predicate, null);
                    var value = edit.getProperty(cases.getProperty(TEST + "value"));
                    if (value != null) m.add(focus, predicate, value.getObject());
                    var expected = edit.getRequiredProperty(cases.getProperty(TEST + "expected")).getString().split(" ");
                    var report = validate(m, shapes);
                    assertEquals(Arrays.stream(expected).sorted().toList(), report.findings().stream()
                            .map(f -> f.focus().getLocalName() + "/" + f.constraintComponent().getLocalName().replace("ConstraintComponent", ""))
                            .sorted().toList(), edit::getURI);
                } finally { m.close(); }
            }
        } finally { cases.close(); base.close(); }
    }

    @Test
    void explorerAndMicroClassificationKeepTechnicalIdentitySeparate() {
        var data = descriptions();
        try (var engine = SemanticEngine.open()) {
            assertTrue(engine.concepts().findConcept(NS + "ProtocolBinding").isPresent());
            var m = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), data);
            try {
                ask(m, "ex:rest a k:SemanticResource . ex:restBinding a k:SemanticResource . ex:toolBinding a k:SemanticResource");
                assertFalse(m.contains(m.getResource(EX + "restBinding"), OWL.sameAs, m.getResource(EX + "toolBinding")));
                assertFalse(m.contains(m.getResource(EX + "rest1Op"), RDF.type, m.getResource(BASE + "capability/Capability")));
            } finally { m.close(); }
        } finally { data.close(); }
    }
}
