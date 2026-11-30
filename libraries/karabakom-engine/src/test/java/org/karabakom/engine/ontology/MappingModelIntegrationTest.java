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
 * Exercises mapping claims as asserted RDF in explicitly selected offline snapshots.
 * The standalone cases deliberately omit participant ontologies. Joint cases resolve
 * the same pins against their owning modules. Structural conformance and the presence
 * of a review are independent of any decision about authority or substitutability.
 */
class MappingModelIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String NS = BASE + "mapping/";
    private static final String RELEASE = "0.1.0-SNAPSHOT/";
    private static final String EX = "urn:fixture:mapping:";
    private static final String TEST = EX + "test:";
    private static final String PREFIXES = "PREFIX m: <" + NS + "> PREFIX ex: <" + EX + "> "
            + "PREFIX k: <" + BASE + "core/> PREFIX d: <" + BASE + "data/> PREFIX i: <" + BASE + "interface/> "
            + "PREFIX c: <" + BASE + "capability/> PREFIX hist: <urn:fixture:data:> "
            + "PREFIX bank: <urn:fixture:capability:> PREFIX tech: <urn:fixture:interface:> ";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyLoader loader = new OntologyLoader(new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/catalog-v001.xml")), resources);

    private void addFile(Model target, String path) {
        var source = resources.load(path);
        try { target.add(source); } finally { source.close(); }
    }

    private Model descriptions() {
        var model = resources.load("mapping/banking.ttl");
        try (var closure = loader.load(NS)) { model.add(closure.model()); }
        return model;
    }

    private static ShapeSet profiles(boolean joint) {
        var modules = joint ? List.of("core", "mapping", "asset", "capability", "data", "interface")
                : List.of("core", "mapping");
        return ShapeSet.load(2400, modules.stream().map(n -> "shapes/karabakom-" + n + "-shapes.ttl").toArray(String[]::new));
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
    void aliasesExposeExactVocabulary() {
        assertEquals(241, ShapeSet.load(300, "shapes/karabakom-mapping-shapes.ttl").size());
        for (String alias : List.of(NS, NS + RELEASE)) {
            try (var closure = loader.load(alias)) {
                var m = closure.model();
                assertEquals(2, closure.documentCount());
                assertEquals(259, m.size());
                assertEquals(Set.of(m.getResource(BASE + "core/" + RELEASE)),
                        m.listObjectsOfProperty(m.getResource(NS), OWL.imports).toSet());
                assertTrue(m.contains(m.getResource(NS), OWL2.versionIRI, m.getResource(NS + RELEASE)));
                ask(m, "m: <http://purl.org/dc/terms/license> <https://www.apache.org/licenses/LICENSE-2.0.txt>");
                var inventory = Map.of(
                        OWL.Class, "SemanticMapping MappingRevision MappingEndpoint MappingContext MappingRelation MappingReview ReviewOutcome",
                        OWL.ObjectProperty, "source target relation context stableResource resourceRevision ownedElement"
                                + " ownerRevision designation endpointRole businessPurpose observedSubject informationRole"
                                + " identifierScheme namingAuthority unit observationDate observationGrain temporalBasis"
                                + " organization reviewedRevision outcome reviewer evidence policy withdrawsApproval",
                        OWL.DatatypeProperty, "reviewedAt justification validFrom validUntil",
                        m.getResource(NS + "MappingRelation"), "EXACT CLOSE BROADER NARROWER RELATED",
                        m.getResource(NS + "ReviewOutcome"), "APPROVED REJECTED REVOKED");
                inventory.forEach((type, names) -> assertEquals(Set.copyOf(Arrays.asList(names.split(" "))),
                        m.listSubjectsWithProperty(RDF.type, type).toList().stream().filter(r -> NS.equals(r.getNameSpace()))
                                .map(r -> r.getLocalName()).collect(Collectors.toSet())));
            }
        }
    }

    @Test
    void standaloneValidatesClaimsWithoutVendorOrRegistryResolution() {
        var data = descriptions();
        try {
            for (var entry : Map.of("SemanticMapping", 12, "MappingRevision", 13, "MappingEndpoint", 17,
                    "MappingContext", 4, "MappingReview", 4).entrySet()) {
                assertEquals(entry.getValue().intValue(), data.listSubjectsWithProperty(RDF.type,
                        data.getResource(NS + entry.getKey())).toList().size());
            }
            var result = validate(data, profiles(false));
            assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
        } finally { data.close(); }
    }

    @Test
    void jointSnapshotResolvesHistoryAndTechnicalPins() {
        var data = descriptions();
        try (var schema = loader.load(BASE + "data/"); var bindings = loader.load(BASE + "interface/")) {
            data.add(schema.model()).add(bindings.model());
            for (String path : List.of("capability/banking.ttl", "interface/bindings.ttl", "data/banking.ttl",
                    "data/contract-citation.ttl", "interface/observations.ttl", "mapping/identifiers.ttl")) addFile(data, path);
            var report = validate(data, profiles(true));
            assertEquals(ValidationResult.Outcome.CONFORMANT, report.outcome(), report::toString);
            ask(data, """
                    ex:principal1 m:source ex:slot1 ; m:target ex:amount1 ; m:context ex:closing ; m:relation m:EXACT .
                    ex:slot1 m:ownedElement ?slot ; m:ownerRevision ?contract . ?contract c:hasParameter ?slot .
                    ex:amount1 m:ownedElement ?element ; m:ownerRevision ?schema . ?schema d:hasElement ?element .
                    ex:principal2 k:supersedesVersion ex:principal1 ; m:target/m:ownedElement hist:close2Principal .
                    ex:approval m:reviewedRevision ex:principal1 ; m:evidence ex:approvalRecord .
                    FILTER NOT EXISTS { ?review m:reviewedRevision ex:principal2 }
                    ex:technical1 m:source ex:field . ex:field m:ownerRevision ?binding ; m:ownedElement ?field .
                    ?binding i:hasCorrespondence ?field . ?field i:contractSlot ?slot ; i:selector ?selector .
                    ex:proposal1 m:source ex:field . FILTER NOT EXISTS { ?r m:reviewedRevision ex:proposal1 }
                    ex:closing m:observedSubject hist:loan ; m:unit ex:EUR ; m:informationRole hist:principalAmount ;
                        m:observationGrain hist:loanAtClose ; m:temporalBasis hist:historicalClosing .
                    ex:today1 m:relation m:EXACT ; m:context/m:temporalBasis hist:operationalObservation .
                    ex:loanKey m:ownedElement ?a . ex:ledgerKey m:ownedElement ?b .
                    ?a d:logicalDatatype ?type ; ex:sampleValue ?value ; d:identifierScheme/d:namingAuthority hist:loanRegistry .
                    ?b d:logicalDatatype ?type ; ex:sampleValue ?value ; d:identifierScheme/d:namingAuthority hist:ledgerOffice .
                    FILTER NOT EXISTS { ?equal m:source ex:loanKey ; m:target ex:ledgerKey ; m:relation m:EXACT }
                    FILTER NOT EXISTS {
                      ?endpoint m:ownedElement ?member ; m:ownerRevision ?owner .
                      FILTER NOT EXISTS { ?owner (c:hasParameter|d:hasElement|i:hasCorrespondence) ?member }
                    }
                    ex:key1 m:context/m:namingAuthority hist:loanRegistry . ex:book1 m:context/m:namingAuthority hist:ledgerOffice .
                    ex:meaning1 m:target ex:balanceRole . ex:balanceRole m:endpointRole hist:principalAmount ;
                        k:hasSemanticReference/k:referencedTermKind k:OBJECT_PROPERTY .
                    """);
        } finally { data.close(); }
    }

    @Test
    void reasoningPreservesDirectionAndConflictingDeclarations() {
        var data = descriptions();
        try (var engine = SemanticEngine.open()) {
            assertTrue(engine.concepts().findConcept(NS + "MappingRevision").isPresent());
            addFile(data, "data/banking.ttl");
            var inferred = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), data);
            try {
                ask(inferred, """
                        hist:live1Principal <http://www.w3.org/2000/01/rdf-schema#label> ?label ; d:logicalDatatype ?type ;
                            d:elementRole hist:principalAmount .
                        hist:risk1Exposure <http://www.w3.org/2000/01/rdf-schema#label> ?label ; d:logicalDatatype ?type ;
                            d:elementRole hist:exposureIncludingPrincipalInterestFees .
                        ex:principal1 a k:ResourceVersion ; k:hasStatus k:ACTIVE .
                        ex:fieldReview m:outcome m:APPROVED ; m:reviewedRevision ex:technical1 .
                        ex:dispute m:outcome m:REJECTED ; m:reviewedRevision ex:technical1 .
                        ex:withdrawal m:outcome m:REVOKED ; m:reviewedRevision ex:technical1 .
                        ex:general1 m:source ex:financialAmountRole ; m:relation m:BROADER ; m:target ex:principalRole .
                        ex:specific1 m:source ex:closingPrincipalRole ; m:relation m:NARROWER ; m:target ex:principalRole .
                        FILTER NOT EXISTS { ?rev m:source ex:principalRole ; m:target ex:financialAmountRole }
                        FILTER NOT EXISTS { ?rev m:source ex:field ; m:target ex:amount1 ; m:relation m:EXACT }
                        """);
                assertFalse(inferred.contains(inferred.getResource("urn:fixture:data:live1Principal"), OWL.sameAs,
                        inferred.getResource("urn:fixture:data:risk1Exposure")));
            } finally { inferred.close(); }
        } finally { data.close(); }
    }

    @Test
    void verifyCitationsAgainstEachPackagedSourceDocument() {
        var m = resources.load("mapping/banking.ttl");
        try {
            for (var citation : m.listSubjectsWithProperty(RDF.type, m.getResource(BASE + "core/SemanticReference")).toList()) {
                var term = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedTermIRI")).getString();
                var version = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedOntologyVersionIRI")).getString();
                var ontology = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedOntologyIRI")).getString();
                var kind = citation.getRequiredProperty(m.getProperty(BASE + "core/referencedTermKind")).getResource();
                var declarationType = Map.of("CLASS", OWL.Class, "OBJECT_PROPERTY", OWL.ObjectProperty).get(kind.getLocalName());
                assertNotNull(declarationType, term);
                var path = new OntologyResolver(new OntologyCatalogLoader().load("catalog/catalog-v001.xml")).resolve(version);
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
    void eachDefectiveEditProducesItsExactFindings() {
        var base = descriptions();
        var cases = resources.load("mapping/invalid.ttl");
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
                            .map(f -> f.focus().getURI() + "/" + f.constraintComponent().getLocalName().replace("ConstraintComponent", ""))
                            .sorted().toList(), edit::getURI);
                } finally { m.close(); }
            }
        } finally { cases.close(); base.close(); }
    }

}
