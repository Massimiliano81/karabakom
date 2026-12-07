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
import org.apache.jena.vocabulary.RDFS;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.validation.*;

/**
 * Checks publication of the descriptive Governance vocabulary and the boundaries of
 * its offline validation profile. Standalone cases use explicit Core summaries.
 * Composed cases replace those summaries with the publishers' actual asserted graphs
 * before inspecting exact policy, offering and review pins. Each mutation acts on a
 * fresh model. The detached findings describe structure within that snapshot and
 * confer no authority, resource-level validation guarantee or current permission.
 */
class GovernanceModelIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String NS = BASE + "governance/";
    private static final String EX = "urn:fixture:governance:";
    private static final String TEST = EX + "test:";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyLoader loader = new OntologyLoader(new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/catalog-v001.xml")), resources);

    private void addFile(Model target, String path) {
        var source = resources.load(path);
        try { target.add(source); } finally { source.close(); }
    }

    private Model descriptions(boolean joint) {
        var data = resources.load("governance/banking.ttl");
        try (var closure = loader.load(NS)) { data.add(closure.model()); }
        if (joint) {
            for (var module : List.of("mapping", "interface", "data")) {
                try (var closure = loader.load(BASE + module + "/")) { data.add(closure.model()); }
            }
            for (var path : List.of("capability/banking", "data/banking", "data/contract-citation",
                    "interface/bindings", "interface/observations", "mapping/banking", "mapping/identifiers")) {
                addFile(data, path + ".ttl");
            }
        } else {
            addFile(data, "governance/participant-summaries.ttl");
        }
        return data;
    }

    private static ShapeSet profiles(boolean joint) {
        var names = joint ? List.of("core", "asset", "capability", "data", "interface", "mapping", "governance")
                : List.of("core", "governance");
        return ShapeSet.load(2400, names.stream().map(n -> "shapes/karabakom-" + n + "-shapes.ttl").toArray(String[]::new));
    }

    private static ValidationResult validate(Model m, ShapeSet shapes) {
        var report = new ShaclValidationEngine().validate(m, shapes, ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, report.status(), report::toString);
        return report;
    }

    @Test
    void aliasesExposeExactlyTheCoreAndGovernanceVocabulary() {
        var shapeModel = resources.load("shapes/karabakom-governance-shapes.ttl");
        try {
            var named = shapeModel.listSubjectsWithProperty(RDF.type,
                    shapeModel.getResource("http://www.w3.org/ns/shacl#NodeShape")).toList();
            assertEquals(17, named.size());
            assertTrue(named.stream().allMatch(node -> node.isURIResource()));
        } finally { shapeModel.close(); }
        for (var alias : List.of(NS, NS + "0.1.0-SNAPSHOT/")) {
            try (var closure = loader.load(alias)) {
                var m = closure.model();
                var header = m.getResource(NS);
                assertEquals(2, closure.documentCount());
                assertEquals(296, m.size());
                assertEquals(Set.of(header, m.getResource(BASE + "core/")), m.listSubjectsWithProperty(RDF.type, OWL.Ontology).toSet());
                assertEquals(Set.of(m.getResource(BASE + "core/0.1.0-SNAPSHOT/")), m.listObjectsOfProperty(header, OWL.imports).toSet());
                assertTrue(header.hasProperty(OWL2.versionIRI, m.getResource(NS + "0.1.0-SNAPSHOT/")));
                assertTrue(header.hasProperty(m.getProperty("http://purl.org/dc/terms/license"),
                        m.getResource("https://www.apache.org/licenses/LICENSE-2.0.txt")));
                var inventory = Map.of(
                        OWL.Class, "GovernancePolicy GovernanceDeclaration ResponsibilityAssignment AuthorityAssertion"
                                + " AuthorityWithdrawal AccessRequirement UsageConstraint ClassificationAssignment"
                                + " EvidenceReference ValidationObservation FreshnessRequirement",
                        OWL.ObjectProperty, "aboutResource aboutRevision policyRevision actor issuer scope evidence"
                                + " responsibilityRole authorityRole withdrawsAuthority securityScheme requiredPermission"
                                + " consumerCategory purpose organization classificationScheme classification"
                                + " representation sourceRevision dataCapture shapeCapture reportEvidence",
                        OWL.DatatypeProperty, "declaredAt validFrom validUntil observedAt sha256 mediaType validatedAt shapeDigest"
                                + " shapeSource provider providerVersion executionStatus conformanceOutcome"
                                + " returnedFindings totalFindings maximumAgeSeconds assessedAt");
                inventory.forEach((type, names) -> {
                    var terms = m.listSubjectsWithProperty(RDF.type, type).toList().stream()
                            .filter(r -> NS.equals(r.getNameSpace())).toList();
                    assertEquals(Set.of(names.split(" ")), terms.stream().map(r -> r.getLocalName()).collect(Collectors.toSet()));
                    for (var term : terms) {
                        for (var property : List.of(RDFS.label, RDFS.comment)) {
                            var literal = term.getRequiredProperty(property).getLiteral();
                            assertEquals("en", literal.getLanguage());
                            assertFalse(literal.getString().isBlank());
                        }
                    }
                });
            }
        }
    }

    @Test
    void bothExplicitProfileSelectionsConformWithKnownFocusPopulations() {
        for (boolean joint : List.of(false, true)) {
            var data = descriptions(joint);
            try {
                var counts = Map.of("ResponsibilityAssignment", 5, "AuthorityAssertion", 1, "AuthorityWithdrawal", 1,
                        "AccessRequirement", 2, "ClassificationAssignment", 2, "UsageConstraint", 2,
                        "FreshnessRequirement", 2, "EvidenceReference", 4, "ValidationObservation", 4, "GovernancePolicy", 1);
                counts.forEach((name, count) -> assertEquals(count.intValue(),
                        data.listSubjectsWithProperty(RDF.type, data.getResource(NS + name)).toList().size(), name));
                var report = validate(data, profiles(joint));
                assertEquals(ValidationResult.Outcome.CONFORMANT, report.outcome(), report::toString);
            } finally { data.close(); }
        }
    }

    @Test
    void limitedReportExportAndAnUnobservedFreshnessRequirementRemainDescribable() {
        var data = descriptions(false);
        try {
            // A completed provider operation can exceed the export budget even with zero findings.
            var result = data.getResource(EX + "conforms");
            var status = data.getProperty(NS + "executionStatus");
            result.removeAll(status).addLiteral(status, "RESULT_LIMIT");
            result.removeAll(data.getProperty(NS + "reportEvidence"));
            data.getResource(EX + "archiveAge").removeAll(data.getProperty(NS + "evidence"));
            var report = validate(data, profiles(false));
            assertEquals(ValidationResult.Outcome.CONFORMANT, report.outcome(), report::toString);
        } finally { data.close(); }
    }

    private String query(String name) throws java.io.IOException {
        try (var stream = getClass().getResourceAsStream("/governance/" + name + ".rq")) {
            return new String(java.util.Objects.requireNonNull(stream).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    @Test
    void documentedInspectionsRetainHistoricalParticipantsAndMissingInformation() throws Exception {
        var data = descriptions(true);
        try (var engine = SemanticEngine.open()) {
            assertTrue(engine.concepts().findConcept(NS + "AuthorityAssertion").isPresent());
            var counts = Map.of("declarations", 18, "review-context", 1, "history", 1, "conditions", 4, "observations", 6);
            for (var entry : counts.entrySet()) {
                var sparql = query(entry.getKey());
                // The production ontology union contains the vocabulary alone. Its query guard
                // independently admits the same SELECT used on the explicitly assembled fixture.
                try (var empty = (org.karabakom.engine.query.SelectQueryResult) engine.sparql().execute(sparql)) {
                    assertTrue(empty.rows().isEmpty());
                }
                try (var exec = QueryExecutionFactory.create(sparql, data)) {
                    var rows = org.apache.jena.atlas.iterator.Iter.toList(exec.execSelect());
                    assertEquals(entry.getValue().intValue(), rows.size(), entry.getKey());
                    switch (entry.getKey()) {
                        case "declarations" -> assertTrue(rows.stream().anyMatch(row ->
                                row.getResource("record").getURI().equals(EX + "owner") && !row.contains("issuer") && !row.contains("policy")));
                        case "history" -> {
                            assertEquals("urn:fixture:capability:historyOffering1", rows.getFirst().getResource("priorSubject").getURI());
                            assertEquals(EX + "policy2", rows.getFirst().getResource("nextPolicy").getURI());
                        }
                        case "review-context" -> {
                            var row = rows.getFirst();
                            assertEquals("urn:fixture:mapping:approval", row.getResource("review").getURI());
                            assertEquals(EX + "withdrawal", row.getResource("withdrawal").getURI());
                            var at = java.time.Instant.parse(row.getLiteral("at").getLexicalForm());
                            assertFalse(at.isBefore(java.time.Instant.parse(row.getLiteral("start").getLexicalForm())));
                            assertTrue(at.isBefore(java.time.Instant.parse(row.getLiteral("end").getLexicalForm())));
                        }
                        case "conditions" -> assertEquals(Set.of("readPrincipal", "readRisk"), rows.stream()
                                .filter(row -> row.contains("permission")).map(row -> row.getResource("permission").getLocalName())
                                .collect(Collectors.toSet()));
                        case "observations" -> assertTrue(rows.stream().anyMatch(row -> row.contains("age")
                                && row.getLiteral("age").getInt() == 86400 && !row.contains("assessment")));
                        default -> fail(entry.getKey());
                    }
                }
            }
            // A different, well-formed pin passes structural checks but no longer joins this review.
            var pin = data.getProperty(NS + "aboutRevision");
            data.getResource(EX + "reviewAuthority").removeAll(pin).addProperty(pin, data.getResource("urn:fixture:mapping:principal2"));
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(data, profiles(true)).outcome());
            try (var exec = QueryExecutionFactory.create(query("review-context"), data)) {
                assertFalse(exec.execSelect().hasNext());
            }
        } finally { data.close(); }
    }

    @Test
    void datasetDutyAndSourceDeclarationsRetainTheirOwnContext() throws Exception {
        for (boolean joint : List.of(false, true)) {
            var data = descriptions(joint);
            try {
                addFile(data, "governance/attribution.ttl");
                try (var exec = QueryExecutionFactory.create(query("dataset-duty"), data)) {
                    var duties = org.apache.jena.atlas.iterator.Iter.toList(exec.execSelect());
                    assertEquals(2, duties.size());
                    var evidence = duties.stream().map(row -> row.getResource("evidence").getURI())
                            .collect(Collectors.toSet());
                    assertEquals(Set.of(EX + "closingExtract", EX + "runRecord"), evidence);
                    for (var duty : duties) {
                        assertEquals(EX + "archive", duty.getResource("actor").getURI());
                        assertEquals(duty.get("actor"), duty.get("issuer"));
                        assertEquals(EX + "stewardRole", duty.getResource("role").getURI());
                        assertFalse(duty.contains("end"));
                    }
                }
                var run = data.getResource(EX + "runRecord")
                        .getRequiredProperty(data.getProperty(NS + "representation")).getResource();
                assertEquals("classpath:/governance/run.ttl", run.getURI());
                addFile(data, java.net.URI.create(run.getURI()).getPath().substring(1));
                var report = validate(data, profiles(joint));
                assertEquals(ValidationResult.Outcome.CONFORMANT, report.outcome(), report::toString);
                assertTrue(report.findings().isEmpty());
                try (var exec = QueryExecutionFactory.create(query("run-evidence"), data)) {
                    var rows = org.apache.jena.atlas.iterator.Iter.toList(exec.execSelect());
                    assertEquals(1, rows.size());
                    var row = rows.getFirst();
                    assertEquals(EX + "archiveSnapshot1", row.getResource("snapshot").getURI());
                    assertEquals(EX + "coreGovernanceCapture1", row.getResource("shapes").getURI());
                    assertEquals("0.1.0-SNAPSHOT", row.getLiteral("version").getString());
                    assertEquals("COMPLETE", row.getLiteral("status").getString());
                    assertEquals("CONFORMANT", row.getLiteral("outcome").getString());
                    assertEquals(EX + "archiveReport1", row.getResource("report").getURI());
                }
                try (var exec = QueryExecutionFactory.create(query("source-purpose"), data)) {
                    var rows = org.apache.jena.atlas.iterator.Iter.toList(exec.execSelect());
                    assertEquals(5, rows.size());
                    var applicable = rows.stream().filter(row -> row.getLiteral("inInterval").getBoolean()).toList();
                    assertEquals(Set.of("closingSource", "servicingSource", "competingSource"), applicable.stream()
                            .map(row -> row.getResource("record").getLocalName()).collect(Collectors.toSet()));
                    assertEquals(Set.of("servicing", "closingReport"), applicable.stream()
                            .map(row -> row.getResource("purpose").getLocalName()).collect(Collectors.toSet()));
                    assertTrue(applicable.stream().allMatch(row -> row.getResource("scope").getURI().equals(EX + "closingLedger")));
                    assertEquals(1, applicable.stream().filter(row -> row.contains("evidence")).count());
                    assertTrue(rows.stream().anyMatch(row -> !row.contains("record")
                            && row.getResource("revision").getURI().equals("urn:fixture:data:archive2")));
                }
                assertFalse(data.getResource(EX + "owner").hasProperty(data.getProperty(NS + "issuer")));
                assertFalse(data.getResource(EX + "reviewAuthority").hasProperty(data.getProperty(NS + "purpose")));
            } finally { data.close(); }
        }
    }

    @Test
    void authorityDimensionsCanChangeIndependently() throws Exception {
        var data = descriptions(false);
        try {
            addFile(data, "governance/attribution.ttl");
            var record = data.getResource(EX + "closingSource");
            var replacements = Map.of("actor", EX + "operations", "issuer", EX + "dataOffice",
                    "purpose", EX + "servicing", "scope", EX + "regionalLedger", "policyRevision", EX + "policy2");
            var shapes = profiles(false);
            for (var entry : replacements.entrySet()) {
                var property = data.getProperty(NS + entry.getKey());
                var original = record.getRequiredProperty(property);
                record.removeAll(property).addProperty(property, data.getResource(entry.getValue()));
                assertEquals(ValidationResult.Outcome.CONFORMANT, validate(data, shapes).outcome(), entry.getKey());
                try (var exec = QueryExecutionFactory.create(query("source-purpose"), data)) {
                    var row = org.apache.jena.atlas.iterator.Iter.toList(exec.execSelect()).stream()
                            .filter(r -> record.equals(r.get("record"))).findFirst().orElseThrow();
                    var variable = entry.getKey().equals("policyRevision") ? "policy" : entry.getKey();
                    assertEquals(entry.getValue(), row.getResource(variable).getURI());
                }
                record.removeAll(property);
                data.add(original);
            }
            // Only the interval changes. The same source falls outside the fixed evaluation instant.
            record.removeAll(data.getProperty(NS + "validFrom"));
            record.addProperty(data.getProperty(NS + "validUntil"), data.getResource(EX + "previousSource")
                    .getRequiredProperty(data.getProperty(NS + "validUntil")).getObject());
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(data, shapes).outcome());
            try (var exec = QueryExecutionFactory.create(query("source-purpose"), data)) {
                var row = org.apache.jena.atlas.iterator.Iter.toList(exec.execSelect()).stream()
                        .filter(r -> record.equals(r.get("record"))).findFirst().orElseThrow();
                assertFalse(row.getLiteral("inInterval").getBoolean());
            }
        } finally { data.close(); }
    }

    @Test
    void participantIdentityAndAnEarlierApprovalSupplyNoSuccessorMandate() {
        var data = descriptions(true);
        var inferred = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), data);
        try {
            var assertion = inferred.getResource(NS + "AuthorityAssertion");
            var actors = inferred.listSubjectsWithProperty(RDF.type, assertion).toList().stream()
                    .flatMap(record -> record.listProperties(inferred.getProperty(NS + "actor")).toList().stream())
                    .map(statement -> statement.getResource().getURI()).collect(Collectors.toSet());
            assertEquals(Set.of("urn:fixture:mapping:approvalReviewer"), actors);
            for (var predicate : List.of("capability/providerDeclaration", "mapping/ownerRevision", "data/namingAuthority")) {
                assertTrue(inferred.contains(null, inferred.getProperty(BASE + predicate)));
            }
            var successor = inferred.getResource("urn:fixture:mapping:principal2");
            assertFalse(inferred.contains(null, inferred.getProperty(NS + "aboutRevision"), successor));
            assertFalse(inferred.contains(null, inferred.getProperty(BASE + "mapping/reviewedRevision"), successor));
            var approval = inferred.getResource("urn:fixture:mapping:approval");
            assertTrue(approval.hasProperty(inferred.getProperty(BASE + "mapping/outcome"),
                    inferred.getResource(BASE + "mapping/APPROVED")));
            assertTrue(inferred.getResource(EX + "withdrawal").hasProperty(inferred.getProperty(NS + "withdrawsAuthority"),
                    inferred.getResource(EX + "reviewAuthority")));
        } finally { inferred.close(); data.close(); }
    }

    @Test
    void ownershipAndClassificationConferNoAuthorityUnderOwlMicro() {
        var data = descriptions(false);
        var inferred = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), data);
        try {
            var owner = inferred.getResource(EX + "owner");
            assertTrue(owner.hasProperty(RDF.type, inferred.getResource(NS + "GovernanceDeclaration")));
            assertFalse(owner.hasProperty(RDF.type, inferred.getResource(NS + "AuthorityAssertion")));
            assertFalse(inferred.getResource(EX + "archiveClass").hasProperty(RDF.type, inferred.getResource(NS + "AccessRequirement")));
            assertFalse(inferred.contains(inferred.getResource(EX + "dataOffice"), OWL.sameAs, inferred.getResource(EX + "lending")));
        } finally { inferred.close(); data.close(); }
    }

    @Test
    void eachDefectiveEditProducesItsExactFindings() {
        var base = descriptions(false);
        var cases = resources.load("governance/invalid.ttl");
        try {
            var shapes = profiles(false);
            var subject = cases.getProperty(TEST + "subject");
            var edits = cases.listSubjectsWithProperty(subject).toList();
            assertEquals(19, edits.size());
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
