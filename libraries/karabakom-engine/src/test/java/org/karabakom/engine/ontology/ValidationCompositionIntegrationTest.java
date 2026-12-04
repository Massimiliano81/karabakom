// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.Set;
import org.apache.jena.atlas.json.JSON;
import org.apache.jena.atlas.json.JsonObject;
import org.apache.jena.query.QueryExecution;
import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.query.QuerySolution;
import org.apache.jena.rdf.model.*;
import org.apache.jena.reasoner.ReasonerRegistry;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.validation.*;

/**
 * Executes the manifest as a test-side recipe for explicitly assembled asserted
 * snapshots. Each layer has its own result. Tests vary the owner, grouping or
 * submission context while keeping the underlying historical participants available.
 * A finding concerns its selected graph and shapes; technical source checks and
 * the interpretation of reviews remain separate from provider conformance.
 */
class ValidationCompositionIntegrationTest {
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String CORE = BASE + "core/";
    private static final String MAP = BASE + "mapping/";
    private static final String CAP = BASE + "capability/";
    private static final String DATA = BASE + "data/";
    private static final String IFACE = BASE + "interface/";
    private static final String TECH = "urn:fixture:interface:";
    private static final String BANK = "urn:fixture:capability:";
    private static final String HIST = "urn:fixture:data:";
    private static final String ED = "https://karabakom.org/karabakom/mappings/banking/0.1.0-SNAPSHOT/";
    private static final List<String> JOINT = List.of("governance/banking.ttl", "capability/banking.ttl",
            "data/banking.ttl", "data/contract-citation.ttl", "interface/bindings.ttl",
            "interface/observations.ttl", "mapping/banking.ttl", "mapping/identifiers.ttl");
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyLoader loader = new OntologyLoader(new OntologyResolver(
            new OntologyCatalogLoader().load("catalog/native.xml")), resources);

    @Test
    void removingOnlyBindingAndOfferingLeavesAnInvalidActiveCorrespondence() throws Exception {
        var model = snapshot("interface", List.of("integration/machine-temperature.ttl",
                "integration/fourth-provider.ttl"));
        try {
            for (String module : List.of("data", "governance")) {
                try (var closure = loader.load(BASE + module + "/")) { model.add(closure.model()); }
            }
            String prefix = "urn:fixture:factory:";
            var binding = model.getResource(prefix + "backupBinding1");
            var offering = model.getResource(prefix + "backupOffer1");
            assertEquals(Set.of(binding), model.listSubjectsWithProperty(
                    model.getProperty(IFACE + "exposesOfferingRevision"), offering).toSet());
            conforms("interface", model);
            binding.removeProperties();
            offering.removeProperties();
            assertFalse(model.contains(null, null, binding));
            assertFalse(model.contains(null, null, offering));
            finding(run("interface", model), prefix + "backupKeyField");
        } finally { model.close(); }
    }

    private JsonObject manifest() throws Exception {
        try (var input = getClass().getResourceAsStream("/shapes/validation-profiles.json")) {
            var result = JSON.parse(input);
            try (var optional = getClass().getResourceAsStream("/shapes/banking-profiles.json")) {
                if (optional != null) {
                    var sector = JSON.parse(optional);
                    for (String field : List.of("shapeResources", "compositions")) {
                        var values = sector.get(field).getAsObject();
                        for (String key : values.keys()) {
                            var entries = result.get(field).getAsObject();
                            if (entries.hasKey(key)) assertEquals(entries.get(key), values.get(key), key);
                            else entries.put(key, values.get(key));
                        }
                    }
                }
            }
            return result;
        }
    }

    private JsonObject composition(String name) throws Exception {
        return manifest().get("compositions").getAsObject().get(name).getAsObject();
    }

    private List<String> strings(JsonObject object, String field) {
        return object.get(field).getAsArray().stream().map(value -> value.getAsString().value()).toList();
    }

    private void add(Model model, String path) {
        var extra = resources.load(path);
        try { model.add(extra); } finally { extra.close(); }
    }

    private Model snapshot(String profile, List<String> fixtures) throws Exception {
        var model = ModelFactory.createDefaultModel();
        for (String iri : strings(composition(profile), "ontologyClosure")) {
            try (var closure = loader.load(iri)) { model.add(closure.model()); }
        }
        fixtures.forEach(path -> add(model, path));
        return model;
    }

    private ShapeSet pinnedShapes(JsonObject definition, JsonObject pins) throws Exception {
        var paths = strings(definition, "shapePaths");
        for (String path : paths) {
            if (!PackagedReferenceChecks.digest(path).equals(pins.getString(path))) {
                throw new IllegalArgumentException("Shape digest mismatch for " + path);
            }
        }
        return ShapeSet.load(3000, paths.toArray(String[]::new));
    }

    private ValidationResult run(String name, Model model) throws Exception {
        var definition = composition(name);
        var paths = strings(definition, "shapePaths");
        var shapes = pinnedShapes(definition, manifest().get("shapeResources").getAsObject());
        var result = new ShaclValidationEngine().validate(model, shapes, ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, result.status(), result::toString);
        assertEquals(shapes.id(), result.shapeSetId());
        assertEquals(shapes.digest(), result.shapeDigest());
        assertEquals(paths, result.shapePaths());
        assertEquals(model.size(), result.dataTriples());
        assertTrue(result.snapshotId().isEmpty());
        return result;
    }

    private void conforms(String profile, Model model) throws Exception {
        var result = run(profile, model);
        assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
    }

    private static void finding(ValidationResult result, String focus) {
        assertEquals(ValidationResult.Outcome.NON_CONFORMANT, result.outcome());
        assertTrue(result.findings().stream().anyMatch(f -> f.focus().isURI() && f.focus().getURI().equals(focus)),
                result::toString);
    }

    @Test
    void everyCompositionUsesPinnedResourcesAndContainsItsPrerequisites() throws Exception {
        var manifest = manifest();
        var definitions = manifest.get("compositions").getAsObject();
        var pins = manifest.get("shapeResources").getAsObject();
        assertEquals(Set.of("core", "asset", "capability", "data", "interface", "mapping", "governance",
                "complete-native", "publication", "reviewed-publication", "grouped-publication", "banking-alignment"),
                definitions.keys());
        var used = new java.util.HashSet<String>();
        for (var name : definitions.keys()) {
            var definition = composition(name);
            var paths = strings(definition, "shapePaths");
            assertEquals(paths.size(), Set.copyOf(paths).size());
            assertEquals("https://karabakom.org/karabakom/validation/" + name + "/", definition.getString("identity"));
            assertEquals(manifest.getString("version"), definition.getString("version"));
            pinnedShapes(definition, pins);
            used.addAll(paths);
            for (var required : strings(definition, "prerequisites")) {
                assertTrue(paths.containsAll(strings(composition(required), "shapePaths")));
                assertTrue(strings(definition, "ontologyClosure").containsAll(strings(composition(required), "ontologyClosure")));
            }
        }
        assertEquals(pins.keys(), used);
    }

    @Test
    void corruptedPackagedShapePinRejectsSelection() throws Exception {
        var pins = manifest().get("shapeResources").getAsObject();
        var path = "shapes/karabakom-governance-shapes.ttl";
        pins.put(path, "0".repeat(64));
        var error = assertThrows(IllegalArgumentException.class,
                () -> pinnedShapes(composition("complete-native"), pins));
        assertTrue(error.getMessage().contains(path));
        pinnedShapes(composition("core"), pins);
    }

    @Test
    void nativeRecipesMatchBothCatalogAliasesAndExcludeEnterpriseInstances() throws Exception {
        Map<String, Set<String>> imports = Map.of("core", Set.of(), "asset", Set.of("core"),
                "capability", Set.of("core", "asset"), "data", Set.of("core", "asset"),
                "interface", Set.of("core", "capability"), "mapping", Set.of("core"), "governance", Set.of("core"));
        var nativeModules = imports.keySet();
        var version = manifest().getString("version") + "/";
        assertEquals(nativeModules.stream().map(module -> BASE + module + "/" + version).collect(Collectors.toSet()),
                Set.copyOf(strings(composition("complete-native"), "ontologyClosure")));
        for (String module : nativeModules) {
            String stable = BASE + module + "/";
            var expected = Set.copyOf(strings(composition(module), "ontologyClosure"));
            for (String alias : List.of(stable, stable + version)) {
                try (var closure = loader.load(alias)) {
                    assertEquals(expected, closure.documents().stream()
                            .flatMap(document -> document.versionIris().stream()).collect(Collectors.toSet()), alias);
                    assertEquals(expected.size(), closure.documentCount(), alias);
                    var document = closure.documents().stream().filter(doc -> doc.ontologyIris().contains(stable))
                            .findFirst().orElseThrow();
                    assertEquals(imports.get(module).stream().map(dep -> BASE + dep + "/" + version)
                            .collect(Collectors.toSet()), Set.copyOf(document.directImports()), alias);
                    var schema = closure.model();
                    assertTrue(schema.contains(schema.getResource(CORE + "ACTIVE"), RDF.type,
                            schema.getResource(CORE + "ResourceStatus")));
                    assertTrue(schema.listSubjects().toList().stream().noneMatch(subject ->
                            subject.isURIResource() && subject.getURI().startsWith("urn:fixture:")));
                }
            }
        }
    }

    @Test
    void historicalOfferingJoinsEachBindingToTheReviewedMappingAndGovernedDataset() throws Exception {
        var model = snapshot("complete-native", JOINT);
        try (var input = Objects.requireNonNull(getClass().getResourceAsStream("/integration/historical-offering.rq"))) {
            add(model, "governance/attribution.ttl");
            conforms("complete-native", model);
            var inspection = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            try (var execution = QueryExecutionFactory.create(inspection, model)) {
                var rows = org.apache.jena.atlas.iterator.Iter.toList(execution.execSelect());
                assertEquals(3, rows.size());
                assertEquals(Set.of("REST", "MCP", "A2A"), rows.stream()
                        .map(row -> row.getResource("protocol").getLocalName()).collect(Collectors.toSet()));
                for (var row : rows) {
                    assertEquals(BANK + "financeAgent1", row.getResource("assetRevision").getURI());
                    assertEquals(BANK + "closing1", row.getResource("contract").getURI());
                    assertEquals(HIST + "close1Principal", row.getResource("element").getURI());
                    assertEquals("urn:fixture:mapping:principal1", row.getResource("mapping").getURI());
                    assertEquals("urn:fixture:governance:closingSource", row.getResource("authority").getURI());
                    assertEquals("urn:fixture:governance:archiveDuty", row.getResource("duty").getURI());
                    boolean partial = row.getResource("protocol").getLocalName().equals("A2A");
                    assertEquals(partial, row.contains("unsupported"));
                    assertEquals(!partial, row.contains("correspondence"));
                }
            }
            // A well-formed successor exists, but an unresolved historical pin cannot select it.
            var owner = model.getProperty(MAP + "ownerRevision");
            var endpoint = model.getResource("urn:fixture:mapping:amount1");
            endpoint.removeAll(owner).addProperty(owner, model.getResource(HIST + "absentSchema"));
            finding(run("complete-native", model), endpoint.getURI());
            try (var execution = QueryExecutionFactory.create(inspection, model)) {
                assertFalse(execution.execSelect().hasNext());
            }
        } finally { model.close(); }
    }

    @Test
    void microInferenceKeepsLifecyclePublicationAndRuntimeObservationsIndependent() throws Exception {
        var model = snapshot("complete-native", JOINT);
        // An independent publisher decision is supplied as a fixture fact. There is
        // no native publication or liveness predicate to populate from an endpoint.
        var published = model.getProperty("urn:fixture:operations:publishedRevision");
        var reachability = model.getProperty("urn:fixture:operations:reachableEndpoint");
        var publisher = model.getResource("urn:fixture:operations:publisher");
        publisher.addProperty(published, model.getResource(TECH + "rest1Binding"));
        var inferred = ModelFactory.createInfModel(ReasonerRegistry.getOWLMicroReasoner(), model);
        try {
            var validity = inferred.validate();
            assertTrue(validity.isValid(), () -> validity.getReports().next().toString());
            assertTrue(inferred.contains(model.getResource(HIST + "archive"), RDF.type,
                    model.getResource(BASE + "asset/DigitalAsset")));
            assertTrue(inferred.contains(model.getResource(BANK + "historyOffering1"),
                    model.getProperty(CORE + "hasStatus"), model.getResource(CORE + "ACTIVE")));
            assertEquals(Set.of(model.getResource(TECH + "rest1Binding")),
                    inferred.listObjectsOfProperty(published).toSet());
            assertTrue(inferred.contains(model.getResource(TECH + "rest1Op"),
                    model.getProperty(IFACE + "usesEndpoint"), model.getResource(TECH + "rest1Endpoint")));
            assertFalse(inferred.contains(null, reachability));
            assertFalse(inferred.contains(model.getResource(BANK + "closing1Amount"), OWL.sameAs,
                    model.getResource(HIST + "close1Principal")));
        } finally { inferred.close(); model.close(); }
    }

    @Test
    void aResolvedDatasetEditionCannotServeAsTheAuthorityPolicyEdition() throws Exception {
        var model = snapshot("complete-native", JOINT);
        try {
            var revision = model.getResource(HIST + "archive1");
            assertTrue(revision.hasProperty(model.getProperty(CORE + "isVersionOf"), model.getResource(HIST + "archive")));
            var policy = model.getProperty(BASE + "governance/policyRevision");
            model.getResource("urn:fixture:governance:reviewAuthority").removeAll(policy).addProperty(policy, revision);
            conforms("mapping", model);
            finding(run("governance", model), revision.getURI());
            finding(run("complete-native", model), revision.getURI());
        } finally { model.close(); }
    }

    private List<QuerySolution> providerSlots(Model snapshot, String capability) throws Exception {
        try (var input = Objects.requireNonNull(getClass().getResourceAsStream("/integration/provider-slots.rq"));
             var execution = QueryExecution.model(snapshot).query(new String(input.readAllBytes(), StandardCharsets.UTF_8))
                     .substitution("capability", snapshot.getResource(capability)).build()) {
            var rows = new ArrayList<QuerySolution>();
            execution.execSelect().forEachRemaining(rows::add);
            return rows;
        }
    }

    private static Map<String, RDFNode> bindings(QuerySolution row) {
        var values = new HashMap<String, RDFNode>();
        row.varNames().forEachRemaining(name -> values.put(name, row.get(name)));
        return values;
    }

    private static Set<String> names(List<QuerySolution> rows, String variable) {
        return rows.stream().filter(row -> row.contains(variable))
                .map(row -> row.getResource(variable).getLocalName()).collect(Collectors.toSet());
    }

    @Test
    void principalInspectionRetainsDifferentContractsAndThreeStatesOfSlotSupport() throws Exception {
        var model = snapshot("complete-native", JOINT);
        try {
            var rows = providerSlots(model, BANK + "principal");
            assertEquals(Set.of("bank", "financeAgent"), names(rows, "asset"));
            assertEquals(Set.of("current1", "closing1", "closing2"), names(rows, "contract"));
            assertEquals(Set.of("REST", "MCP", "A2A"), names(rows, "protocol"));
            var agent = rows.stream().filter(row -> row.contains("binding")
                    && row.getResource("binding").getURI().equals(TECH + "agent1Binding")).toList();
            assertTrue(agent.stream().anyMatch(row -> row.getResource("slot").getURI().equals(BANK + "closing1Currency")
                    && row.getLiteral("support").getString().equals("unsupported")));
            assertTrue(agent.stream().anyMatch(row -> row.getResource("slot").getURI().equals(BANK + "closing1Amount")
                    && row.getLiteral("support").getString().equals("unknown")));
            var money = rows.stream().filter(row -> row.contains("meaning")
                    && row.getResource("meaning").getURI().equals(BANK + "principalAmount")).toList();
            assertEquals(Set.of("currentObservation", "historicalClose"), names(money, "basis"));
            assertTrue(money.stream().anyMatch(row -> row.contains("field") && row.contains("term")
                    && row.getLiteral("term").getString().endsWith("/hasLoanBalance")));
            assertTrue(rows.stream().anyMatch(row -> row.contains("scheme") && row.getLiteral("minimum").getInt() == 1
                    && row.getResource("scheme").getURI().equals(BANK + "bankLoanKeys")));
        } finally { model.close(); }
    }

    @Test
    void machineTemperatureDescriptionsSurviveAnIndependentFourthProviderAddition() throws Exception {
        String factory = "urn:fixture:factory:";
        var original = snapshot("interface", List.of());
        var expanded = ModelFactory.createDefaultModel();
        try {
            for (String module : List.of("data", "governance")) {
                try (var closure = loader.load(BASE + module + "/")) { original.add(closure.model()); }
            }
            assertEquals(6, original.listSubjectsWithProperty(RDF.type, OWL.Ontology).toSet().size());
            add(original, "integration/machine-temperature.ttl");
            expanded.add(original);
            add(expanded, "integration/fourth-provider.ttl");
            assertTrue(expanded.containsAll(original));
            assertEquals(original.listSubjectsWithProperty(RDF.type, OWL.Ontology).toSet(),
                    expanded.listSubjectsWithProperty(RDF.type, OWL.Ontology).toSet());
            for (var profile : List.of("interface", "data", "governance")) {
                conforms(profile, original);
                conforms(profile, expanded);
            }

            var capability = factory + "temperature";
            var before = providerSlots(original, capability);
            var after = providerSlots(expanded, capability);
            assertEquals(Set.of("panel", "historian", "observer"), names(before, "asset"));
            assertEquals(Set.of("panel", "historian", "observer", "backup"), names(after, "asset"));
            assertEquals(Set.of("Application", "SoftwareService", "AIAgent"), names(before, "kind"));
            assertEquals(Set.of("MCP", "A2A", "REST"), names(before, "protocol"));
            assertEquals(Set.of("oneMachineHourlyMean", "oneMachineAtInstant"), names(before, "grain"));
            assertEquals(Set.of("windowEnd", "sampleTime"), names(before, "basis"));
            assertEquals(Set.of("degreeCelsius"), names(before, "unit"));
            assertEquals(Set.of("plantMachineKeys"), names(before, "scheme"));
            assertEquals(9, before.size());
            assertEquals(12, after.size());
            for (var row : after) {
                var slot = row.getResource("slot").getLocalName();
                String expected = "represented";
                if (slot.endsWith("Time")) {
                    expected = "unknown";
                } else if (slot.endsWith("Value") && row.getResource("asset").getURI().equals(factory + "backup")) {
                    expected = "unsupported";
                }
                assertEquals(expected, row.getLiteral("support").getString());
                assertEquals(slot.endsWith("Time") ? 0 : 1, row.getLiteral("minimum").getInt());
            }
            var aggregate = before.stream().filter(row -> row.getResource("slot").getURI().equals(factory + "meanValue"))
                    .findFirst().orElseThrow();
            assertEquals(factory + "historian", aggregate.getResource("asset").getURI());
            assertEquals(factory + "oneMachineHourlyMean", aggregate.getResource("grain").getURI());
            assertEquals(factory + "windowEnd", aggregate.getResource("basis").getURI());
            var replay = providerSlots(original, capability);
            // Compare complete ordered solution bindings, including absent optional values.
            var bindings = before.stream().map(ValidationCompositionIntegrationTest::bindings).toList();
            assertEquals(bindings, replay.stream().map(ValidationCompositionIntegrationTest::bindings).toList());
            assertEquals(bindings, after.stream().filter(row -> !row.getResource("asset").getURI().equals(factory + "backup"))
                    .map(ValidationCompositionIntegrationTest::bindings).toList());
            var mandate = expanded.getResource(factory + "maintenanceAuthority");
            var actor = expanded.getProperty(BASE + "governance/actor");
            assertTrue(mandate.hasProperty(actor, expanded.getResource(factory + "panel")));
            assertTrue(mandate.hasProperty(expanded.getProperty(BASE + "governance/purpose"), expanded.getResource(factory + "maintenance")));
            assertFalse(expanded.contains(null, actor, expanded.getResource(factory + "backup")));
            assertFalse(expanded.contains(null, expanded.getProperty(MAP + "reviewedRevision"),
                    expanded.getResource(factory + "backupOffer1")));

            // Removing the required input's direction leaves an incomplete slot description.
            expanded.getResource(factory + "sampleKey").removeAll(expanded.getProperty(CAP + "direction"));
            finding(run("interface", expanded), factory + "sampleKey");
            conforms("interface", original);
        } finally { expanded.close(); original.close(); }
    }

    @Test
    void standaloneProfilesExerciseTheirAcceptedPopulations() throws Exception {
        for (String name : List.of("core", "asset", "capability", "data", "interface", "mapping", "governance")) {
            var files = switch (name) {
                case "core" -> List.of("core/history.ttl");
                case "interface" -> List.of("interface/bindings.ttl", "capability/banking.ttl");
                case "governance" -> List.of("governance/banking.ttl", "governance/participant-summaries.ttl");
                default -> List.of(name + "/banking.ttl");
            };
            var model = snapshot(name, files);
            try { conforms(name, model); } finally { model.close(); }
        }
    }

    @Test
    void historicalOwnerIsCheckedOnlyInTheJointContext() throws Exception {
        var model = snapshot("complete-native", JOINT);
        try {
            conforms("complete-native", model);
            var endpoint = model.getResource("urn:fixture:mapping:amount1");
            var owner = model.getProperty(MAP + "ownerRevision");
            endpoint.removeAll(owner).addProperty(owner, model.getResource(HIST + "close2"));
            conforms("mapping", model);
            finding(run("complete-native", model), endpoint.getURI());
            endpoint.removeAll(owner).addProperty(owner, model.getResource(HIST + "close1"));
            var revision = model.getResource("urn:fixture:mapping:schema");
            revision.removeAll(model.getProperty(MAP + "resourceRevision"))
                    .addProperty(model.getProperty(MAP + "resourceRevision"), model.getResource(HIST + "archiveSchema"));
            conforms("mapping", model);
            finding(run("complete-native", model), revision.getURI());
        } finally { model.close(); }
    }

    @Test
    void explicitUnsupportedAndUnknownMandatorySlotsBothRemainIncomplete() throws Exception {
        var model = snapshot("complete-native", JOINT);
        try {
            var result = run("publication", model);
            var values = result.findings().stream().filter(f -> f.focus().getURI().equals(TECH + "agent1Binding"))
                    .flatMap(f -> f.value().stream()).map(n -> n.getURI()).toList();
            assertTrue(values.contains(BANK + "closing1Currency")); // explicitly unsupported
            assertTrue(values.contains(BANK + "closing1Amount"));   // no correspondence
            assertFalse(result.findings().stream().anyMatch(f -> f.focus().getURI().equals(TECH + "rest1Binding")));
        } finally { model.close(); }
    }

    @Test
    void theBankingEditionUsesItsOwnContextAndDirectionRules() throws Exception {
        var model = snapshot("banking-alignment", List.of("mappings/banking.ttl"));
        try {
            conforms("banking-alignment", model);
            var revision = model.getResource(ED + "principalRevision");
            revision.removeAll(model.getProperty(MAP + "context")).removeAll(model.getProperty(MAP + "relation"))
                    .addProperty(model.getProperty(MAP + "relation"), model.getResource(MAP + "EXACT"));
            conforms("mapping", model);
            finding(run("banking-alignment", model), revision.getURI());
            revision.addProperty(model.getProperty(MAP + "context"), model.getResource(ED + "closing"));
            finding(run("banking-alignment", model), revision.getURI());
        } finally { model.close(); }
    }

    private void selectSubjects(Model packet, String fixture, String namespace, String names) {
        var source = resources.load(fixture);
        try {
            for (String name : names.split(" ")) {
                var statements = source.listStatements(source.getResource(namespace + name), null, (RDFNode)null);
                try { packet.add(statements); } finally { statements.close(); }
            }
        } finally { source.close(); }
    }

    @Test
    void submittedReviewNeedsEvidenceForItsExactRevision() throws Exception {
        var model = snapshot("reviewed-publication", List.of("mappings/banking.ttl"));
        try {
            conforms("publication", model);
            finding(run("reviewed-publication", model), ED + "principalRevision");
            selectSubjects(model, "alignment/banking.ttl", "urn:fixture:alignment:", "review policy policy1 note");
            var reviewed = run("reviewed-publication", model);
            finding(reviewed, ED + "domainRevision");
            assertTrue(reviewed.findings().stream().allMatch(f -> f.focus().getURI().equals(ED + "domainRevision")));
            // Select a packet containing the reviewed revision only.
            model.removeAll(model.getResource(ED + "domainRevision"), null, null);
            conforms("reviewed-publication", model);
        } finally { model.close(); }
    }

    private Resource localTarget(Model model, Resource participant) {
        // This banking packet expects a single local participant citation at each
        // selector. External citations may coexist without selecting the local member.
        var candidates = model.listObjectsOfProperty(participant, model.getProperty(CORE + "hasSemanticReference"))
                .toList().stream().map(RDFNode::asResource)
                .filter(ref -> ref.hasProperty(model.getProperty(CORE + "referencedTermKind"), model.getResource(CORE + "NAMED_INDIVIDUAL")))
                .filter(ref -> !ref.hasProperty(model.getProperty(CORE + "referencedOntologyIRI"))).toList();
        assertEquals(1, candidates.size(), participant::toString);
        return model.getResource(PackagedReferenceChecks.literal(candidates.getFirst(), "referencedTermIRI"));
    }

    private Resource resolveMember(Model model, Resource participant, Resource owner) {
        Resource member = localTarget(model, participant);
        if (!member.hasProperty(RDF.type, model.getResource(DATA + "DataElement"))
                || !owner.hasProperty(model.getProperty(DATA + "hasElement"), member)) {
            throw new IllegalArgumentException("Unresolved schema member " + member + " in " + owner);
        }
        return member;
    }

    @Test
    void referenceResolutionIsIndependentOfStructuralConformance() throws Exception {
        var model = snapshot("complete-native", JOINT);
        try {
            var slot = model.getResource(BANK + "closing1Amount");
            // This slot also cites external semantics. Select the local citation by identity.
            var citation = model.getResource(HIST + "elementCitation");
            assertTrue(slot.hasProperty(model.getProperty(CORE + "hasSemanticReference"), citation));
            var owner = model.getResource(HIST + "close1");
            var field = model.getResource(TECH + "rowAmount");
            assertEquals(PackagedReferenceChecks.literal(citation, "referencedTermIRI"), resolveMember(model, field, owner).getURI());
            var target = model.getResource(TECH + "rowAmountCitation");
            var term = model.getProperty(CORE + "referencedTermIRI");
            for (String id : List.of("close2Principal", "missingElement")) {
                target.removeAll(term).addLiteral(term, model.createTypedLiteral(HIST + id,
                        org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                conforms("complete-native", model);
                assertThrows(IllegalArgumentException.class, () -> resolveMember(model, field, owner));
            }
        } finally { model.close(); }
    }

    @Test
    void detachedReportPreservesDecisionWhenFindingRetentionIsLimited() throws Exception {
        var model = snapshot("banking-alignment", List.of());
        var paths = strings(composition("banking-alignment"), "shapePaths");
        var shapes = pinnedShapes(composition("banking-alignment"), manifest().get("shapeResources").getAsObject());
        var defaults = ValidationOptions.defaults();
        var limited = new ValidationOptions(defaults.maxDataTriples(), defaults.maxShapeTriples(), 0,
                defaults.preparationBudget(), defaults.validationBudget());
        ValidationResult result;
        try {
            result = new ShaclValidationEngine().validate(model, shapes, limited);
            var noInput = new ValidationOptions(0, defaults.maxShapeTriples(), 0,
                    defaults.preparationBudget(), defaults.validationBudget());
            var incomplete = new ShaclValidationEngine().validate(model, shapes, noInput);
            assertEquals(ValidationResult.Status.INPUT_LIMIT, incomplete.status());
            assertEquals(ValidationResult.Outcome.UNDETERMINED, incomplete.outcome());
        } finally { model.close(); }
        assertEquals(ValidationResult.Status.RESULT_LIMIT, result.status());
        assertEquals(ValidationResult.Outcome.NON_CONFORMANT, result.outcome());
        assertTrue(result.totalFindings() > 0);
        assertTrue(result.findings().isEmpty());
        assertEquals(shapes.id(), result.shapeSetId());
        assertEquals(shapes.digest(), result.shapeDigest());
        assertEquals(paths, result.shapePaths());
        assertTrue(result.provider().contains(org.apache.jena.Jena.VERSION));
    }

    @Test
    void repeatedFieldsResolveInsideOnePinnedObservationSchema() throws Exception {
        var packet = snapshot("grouped-publication", List.of("interface/observations.ttl", "data/banking.ttl"));
        try {
            selectSubjects(packet, "capability/banking.ttl", BANK, "bank bank1 bankRole");
            selectSubjects(packet, "interface/bindings.ttl", TECH, "rest rest1 rest1Op restDoc rest1Doc rest1Endpoint batchOp "
                    + "batchBinding batch1 batchOffer batchOffer1 batchOutcome batchContract batchContract1 observations "
                    + "rows rowLoan rowAmount rowCurrency rowDate");
            packet.getResource(TECH + "batchContract1").addProperty(packet.getProperty(CAP + "hasOperationKind"), packet.getResource(CAP + "READ"));
            conforms("grouped-publication", packet);
            var group = packet.getResource(TECH + "rows");
            var schema = localTarget(packet, group);
            assertEquals(HIST + "close1", schema.getURI());
            var amount = localTarget(packet, packet.getResource(TECH + "rowAmount"));
            assertTrue(schema.hasProperty(packet.getProperty(DATA + "hasElement"), amount));
            assertTrue(amount.hasProperty(packet.getProperty(DATA + "elementRole"), packet.getResource(HIST + "principalAmount")));
            var roles = java.util.Map.of("rowLoan", "loanIdentifier", "rowCurrency", "currencyCode", "rowDate", "closingDate");
            for (var field : roles.entrySet()) {
                var member = packet.getResource(TECH + field.getKey());
                assertTrue(member.hasProperty(packet.getProperty(IFACE + "withinContainer"), group));
                var target = resolveMember(packet, member, schema);
                assertTrue(target.hasProperty(packet.getProperty(DATA + "elementRole"), packet.getResource(HIST + field.getValue())));
                assertTrue(target.hasProperty(packet.getProperty(DATA + "qualifiesElement"), amount));
            }
            packet.getResource(TECH + "rowDate").removeAll(packet.getProperty(IFACE + "withinContainer"));
            conforms("publication", packet);
            finding(run("grouped-publication", packet), TECH + "batch1");
        } finally { packet.close(); }
    }
}
