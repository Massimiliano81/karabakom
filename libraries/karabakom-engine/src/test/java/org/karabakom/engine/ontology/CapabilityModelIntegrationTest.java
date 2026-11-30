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
 * Checks the native capability closure and inspects immutable references in synthetic
 * contract histories. Validation uses the asserted subclass schema and explicitly
 * selected profiles. Queries enumerate declared commitments across all lifecycle
 * states and make no claim about eligibility, compatibility or actual provider behavior.
 */
class CapabilityModelIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String CAP = BASE + "capability/";
    private static final String RELEASE = "0.1.0-SNAPSHOT/";
    private static final String EX = "urn:fixture:capability:";
    private static final String PREFIX = "PREFIX c: <" + CAP + "> PREFIX k: <" + BASE
            + "core/> PREFIX a: <" + BASE + "asset/> PREFIX ex: <" + EX
            + "> PREFIX xsd: <http://www.w3.org/2001/XMLSchema#> ";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyLoader loader = new OntologyLoader(new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/catalog-v001.xml")), resources);

    @Test
    void exactAliasesVocabularyAndImports() {
        var inventories = Map.of(OWL.Class, "Capability CapabilityOffering CapabilityContract ContractParameter "
                        + "Precondition Effect ParameterDirection OperationKind EffectKind",
                OWL.ObjectProperty, "realizesCapability providerDeclaration commitsToContractRevision hasParameter "
                        + "hasPrecondition hasEffect hasOperationKind direction identifierScheme subjectKind informationRole "
                        + "temporalBasis unit qualifiesParameter hasEffectKind",
                OWL.DatatypeProperty, "minimumCardinality maximumCardinality valueDatatype");
        for (String alias : List.of(CAP, CAP + RELEASE)) {
            try (var closure = loader.load(alias)) {
                var m = closure.model();
                assertEquals(3, closure.documentCount());
                assertEquals(285, m.size());
                assertEquals(Set.of(CAP, BASE + "core/", BASE + "asset/"), m.listSubjectsWithProperty(RDF.type,
                        OWL.Ontology).toList().stream().map(s -> s.getURI()).collect(Collectors.toSet()));
                assertEquals(Set.of(m.getResource(BASE + "core/" + RELEASE), m.getResource(BASE + "asset/" + RELEASE)),
                        m.listObjectsOfProperty(m.getResource(CAP), OWL.imports).toSet());
                assertTrue(m.contains(m.getResource(CAP), OWL2.versionIRI, m.getResource(CAP + RELEASE)));
                inventories.forEach((kind, names) -> assertEquals(Set.copyOf(Arrays.asList(names.split(" "))),
                        m.listSubjectsWithProperty(RDF.type, kind).toList().stream()
                                .filter(s -> CAP.equals(s.getNameSpace())).map(s -> s.getLocalName()).collect(Collectors.toSet())));
            }
        }
    }

    private ValidationResult validate(Model data) {
        var shapes = ShapeSet.load(1000, "shapes/karabakom-core-shapes.ttl", "shapes/karabakom-asset-shapes.ttl",
                "shapes/karabakom-capability-shapes.ttl");
        var result = new ShaclValidationEngine().validate(data, shapes, ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, result.status(), result::toString);
        return result;
    }

    @Test
    void combinedProfileCoversIdentitiesRevisionsAndTheirSlots() {
        var data = resources.load("capability/banking.ttl");
        try (var closure = loader.load(CAP)) {
            for (var target : Map.of("Capability", 4, "CapabilityOffering", 5, "CapabilityContract", 5,
                    "ContractParameter", 19, "Effect", 3, "Precondition", 1).entrySet()) {
                assertEquals(target.getValue().intValue(),
                        data.listSubjectsWithProperty(RDF.type, data.getResource(CAP + target.getKey())).toList().size());
            }
            assertEquals(14, data.listSubjectsWithProperty(RDF.type, data.getResource(BASE + "core/ResourceVersion")).toList().size());
            data.add(closure.model());
            var result = validate(data);
            assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
        } finally { data.close(); }
    }

    @Test
    void combinedProfileReportsExactDefects() {
        var data = resources.load("capability/banking.ttl");
        var invalid = resources.load("capability/invalid.ttl");
        try (var closure = loader.load(CAP)) {
            data.add(closure.model()).add(invalid);
            var result = validate(data);
            var defects = result.findings().stream().map(f -> f.focus().getLocalName() + "/"
                    + f.constraintComponent().getLocalName().replace("ConstraintComponent", "")).sorted().toList();
            var expected = List.of("badNoCapability/MinCount", "badNoRole/MinCount", "badRole/Class", "badPin/Class",
                    "badOfferA/Node", "badOfferB/Node", "badOfferC/Node", "badOfferD/Node",
                    "history/Class", "history/MinCount", "badOfferingOwner/Class", "badContractOwner/Class",
                    "badDetached/MinCount", "badOperation/In", "badDirection/In", "badMinimum/MinInclusive",
                    "badBounds/Or", "badShared/MaxCount", "badCitation/Node");
            assertEquals(expected.stream().sorted().toList(), defects);
        } finally { data.close(); invalid.close(); }
    }

    private void ask(Model m, String pattern) {
        try (var query = QueryExecutionFactory.create(PREFIX + "ASK { " + pattern + " }", m)) {
            assertTrue(query.execAsk(), pattern);
        }
    }

    @Test
    void enumerateAllPrincipalCommitmentsAndRecoverTheirProviders() {
        var data = resources.load("capability/banking.ttl");
        try (var query = QueryExecutionFactory.create(PREFIX + """
                SELECT ?revision ?provider ?contract WHERE {
                  ?revision c:realizesCapability ex:principal ; c:commitsToContractRevision ?contract ;
                      c:providerDeclaration/^a:hasProviderRole/k:isVersionOf ?provider .
                } ORDER BY ?revision
                """, data)) {
            var rows = org.apache.jena.atlas.iterator.Iter.toList(query.execSelect());
            assertEquals(List.of("bankPrincipal1/bank/current1", "historyOffering1/financeAgent/closing1",
                    "historyOffering2/financeAgent/closing2"), rows.stream().map(row ->
                    row.getResource("revision").getLocalName() + "/" + row.getResource("provider").getLocalName()
                    + "/" + row.getResource("contract").getLocalName()).toList());
            ask(data, "ex:bankLoans1 c:providerDeclaration ex:bankRole ; c:realizesCapability ex:customerLoans . "
                    + "ex:historyOffering2 k:supersedesVersion ex:historyOffering1 . ex:closing2 k:supersedesVersion ex:closing1 . "
                    + "ex:closing2 c:hasParameter ex:closing2Book . ex:closing2Book c:direction c:INPUT ; c:minimumCardinality 1");
        } finally { data.close(); }
    }

    @Test
    void inspectParameterSemanticsAndEffects() {
        var data = resources.load("capability/banking.ttl");
        try {
            ask(data, "ex:closing1 c:hasParameter ex:closing1Loan, ex:closing1AsOf, ex:closing1Amount, "
                    + "ex:closing1Currency, ex:closing1Observed ; c:hasPrecondition ex:loanExists . "
                    + "ex:closing1Loan c:direction c:INPUT ; c:identifierScheme ex:bankLoanKeys ; c:qualifiesParameter ex:closing1Amount . "
                    + "ex:closing1Amount c:direction c:OUTPUT ; c:subjectKind ex:loan ; c:informationRole ex:principalAmount ; "
                    + "c:temporalBasis ex:historicalClose ; k:hasSemanticReference ?ref . "
                    + "?ref k:referencedTermKind k:OBJECT_PROPERTY ; k:referencedTermIRI "
                    + "\"https://spec.edmcouncil.org/fibo/ontology/LOAN/LoansGeneral/Loans/hasLoanBalance\"^^xsd:anyURI . "
                    + "ex:closing1Currency c:qualifiesParameter ex:closing1Amount . ex:closing1Observed c:qualifiesParameter ex:closing1Amount . "
                    + "ex:current1Amount c:temporalBasis ex:currentObservation . ex:cutoff c:minimumCardinality 0 ; c:maximumCardinality 1");
            ask(data, "ex:current1 c:hasOperationKind c:READ ; c:hasEffect/c:hasEffectKind c:INFORMATIONAL . "
                    + "ex:create1 c:hasOperationKind c:CREATE ; c:hasEffect/c:hasEffectKind c:STATE_CHANGE . "
                    + "ex:listing1 c:hasOperationKind c:SEARCH ; c:hasEffect/c:hasEffectKind c:UNKNOWN_EFFECT");
        } finally { data.close(); }
    }

    @Test
    void sharedContractPinAndEmptyRevisionHaveDifferentStructuralResults() {
        var data = resources.load("capability/banking.ttl");
        try (var closure = loader.load(CAP)) {
            data.add(closure.model());
            // Two distinct providers may commit to exactly the same historical contract.
            var bankRevision = data.getResource(EX + "bankPrincipal1");
            var pin = data.getProperty(CAP + "commitsToContractRevision");
            bankRevision.removeAll(pin).addProperty(pin, data.getResource(EX + "closing1"));
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(data).outcome());
            // The owner targets its history even after every commitment predicate is missing.
            bankRevision.removeAll(pin).removeAll(data.getProperty(CAP + "realizesCapability"))
                    .removeAll(data.getProperty(CAP + "providerDeclaration"));
            var findings = validate(data).findings();
            assertEquals(1, findings.size());
            assertEquals(EX + "bankPrincipal", findings.getFirst().focus().getURI());
            assertEquals("NodeConstraintComponent", findings.getFirst().constraintComponent().getLocalName());
        } finally { data.close(); }
    }

    @Test
    void explorerAndMicroReasoningPreserveOutcomeBoundaries() {
        var data = resources.load("capability/banking.ttl");
        try (var closure = loader.load(CAP); var engine = SemanticEngine.open()) {
            assertTrue(engine.concepts().findConcept(CAP + "CapabilityContract").isPresent());
            data.add(closure.model());
            var inferred = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), data);
            try {
                ask(inferred, "ex:principal a k:SemanticResource . ex:bank a a:SoftwareSystem . ex:financeAgent a a:SoftwareSystem");
                assertFalse(inferred.contains(data.getResource(EX + "principal"), OWL.sameAs, data.getResource(EX + "exposure")));
                assertFalse(inferred.contains(data.getResource(EX + "current1Amount"), OWL.sameAs, data.getResource(EX + "totalAmount")));
                assertFalse(inferred.contains(data.getResource(EX + "bankRole"), RDF.type, data.getResource(CAP + "CapabilityOffering")));
            } finally { inferred.close(); }
        } finally { data.close(); }
    }
}
