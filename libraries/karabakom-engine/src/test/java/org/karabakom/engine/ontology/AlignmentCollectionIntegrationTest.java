// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.ontology.PackagedReferenceChecks.digest;
import static org.karabakom.engine.ontology.PackagedReferenceChecks.literal;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import org.apache.jena.atlas.json.JSON;
import org.apache.jena.atlas.json.JsonObject;
import org.apache.jena.query.QueryExecutionFactory;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.query.*;
import org.karabakom.engine.validation.*;

/**
 * Exercises the explicitly selected banking edition through classpath resources.
 * Source verification checks the declared entity in one pinned document, independently
 * of structural validation. Only the scenario snapshot contains a reviewer. None of
 * these checks establishes financial substitutability or authenticates an issuer.
 */
class AlignmentCollectionIntegrationTest {
    private static final String COLLECTION = "https://karabakom.org/karabakom/mappings/banking/";
    private static final String EDITION = COLLECTION + "0.1.0-SNAPSHOT/";
    private static final String BASE = "https://karabakom.org/karabakom/ontology/";
    private static final String CORE = BASE + "core/";
    private static final String MAPPING = BASE + "mapping/";
    private static final String FILE = "mappings/banking.ttl";
    private final OntologyResourceLoader resources = new OntologyResourceLoader();
    private final OntologyResolver resolver = new OntologyResolver(new OntologyCatalogLoader().load("catalog/catalog-v001.xml"));

    private static byte[] bytes(String path) throws Exception {
        try (var stream = Objects.requireNonNull(AlignmentCollectionIntegrationTest.class.getResourceAsStream("/" + path), path)) {
            return stream.readAllBytes();
        }
    }

    private static JsonObject manifest() throws Exception {
        return JSON.parse(new String(bytes("mappings/alignment-manifest.json"), StandardCharsets.UTF_8));
    }

    @Test
    void releaseAndEveryCitationResolveFromPackagedBytes() throws Exception {
        var manifest = manifest();
        var edition = resources.load(FILE);
        try {
            var files = manifest.get("resources").getAsArray();
            assertEquals(1, files.size());
            var file = files.get(0).getAsObject();
            assertEquals(FILE, file.getString("path"));
            assertEquals("text/turtle", file.getString("mediaType"));
            assertEquals(digest(FILE), file.getString("sha256"));
            assertEquals(COLLECTION, manifest.getString("collection"));
            assertEquals(EDITION, manifest.getString("releaseIdentity"));
            assertEquals("unreviewed", manifest.getString("status"));
            assertEquals("0.1.0-SNAPSHOT", manifest.getString("nativeVersion"));
            assertEquals(MAPPING + "0.1.0-SNAPSHOT/", manifest.getString("relationVocabulary"));
            assertEquals(List.of("shapes/karabakom-core-shapes.ttl", "shapes/karabakom-mapping-shapes.ttl",
                    "shapes/karabakom-governance-shapes.ttl"), manifest.get("profiles").getAsArray().stream()
                    .map(p -> p.getAsString().value()).toList());
            var release = edition.getResource(EDITION);
            assertEquals(manifest.getString("release"), literal(release, "versionIdentifier"));
            assertTrue(release.hasProperty(edition.getProperty(CORE + "isVersionOf"), edition.getResource(COLLECTION)));
            var references = edition.listSubjectsWithProperty(RDF.type, edition.getResource(CORE + "SemanticReference")).toSet();
            assertEquals(3, references.size());
            for (var entry : manifest.get("sources").getAsArray()) {
                var pin = entry.getAsObject();
                var ref = edition.getResource(pin.getString("reference"));
                assertTrue(references.remove(ref));
                PackagedReferenceChecks.verify(resolver, resources, ref, pin);
            }
            assertTrue(references.isEmpty());
            assertEquals(2, edition.listSubjectsWithProperty(RDF.type, edition.getResource(MAPPING + "MappingRevision")).toList().size());
            for (var property : List.of(OWL.sameAs, OWL.equivalentProperty, OWL.equivalentClass,
                    RDFS.subPropertyOf, RDFS.subClassOf, OWL.imports, edition.getProperty(MAPPING + "reviewedRevision"))) {
                assertFalse(edition.contains(null, property));
            }
            assertEquals(64, edition.size());
        } finally { edition.close(); }
    }

    @Test
    void invalidReferencesFailTechnicalVerification() throws Exception {
        for (String defect : List.of("term", "kind", "version", "release", "sha256")) {
            var edition = resources.load(FILE);
            try {
                var pin = manifest().get("sources").getAsArray().get(0).getAsObject();
                var ref = edition.getResource(pin.getString("reference"));
                switch (defect) {
                    case "term" -> {
                        pin.put("term", "urn:fixture:unknown");
                        var property = edition.getProperty(CORE + "referencedTermIRI");
                        ref.removeAll(property).addLiteral(property, edition.createTypedLiteral("urn:fixture:unknown",
                                org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    }
                    case "kind" -> {
                        pin.put("kind", "CLASS");
                        var property = edition.getProperty(CORE + "referencedTermKind");
                        ref.removeAll(property).addProperty(property, edition.getResource(CORE + "CLASS"));
                    }
                    case "version" -> {
                        // A stable alias resolves to these bytes but is not their version IRI.
                        String alias = pin.getString("ontology");
                        pin.put("version", alias);
                        ref.removeAll(edition.getProperty(CORE + "referencedOntologyVersionIRI"))
                                .addLiteral(edition.getProperty(CORE + "referencedOntologyVersionIRI"),
                                        edition.createTypedLiteral(alias, org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                    }
                    case "release" -> {
                        pin.put("release", "0.0.0");
                        var release = edition.getProperty(CORE + "referencedOntologyRelease");
                        ref.removeAll(release).addProperty(release, "0.0.0");
                    }
                    case "sha256" -> pin.put("sha256", "0".repeat(64));
                }
                assertThrows(IllegalArgumentException.class, () -> PackagedReferenceChecks.verify(resolver, resources, ref, pin), defect);
            } finally { edition.close(); }
        }
    }

    private void add(Model model, String path) {
        var extra = resources.load(path);
        try { model.add(extra); } finally { extra.close(); }
    }

    private ValidationResult.Outcome validate(Model model) throws Exception {
        var profiles = manifest().get("profiles").getAsArray().stream().map(p -> p.getAsString().value()).toArray(String[]::new);
        var report = new ShaclValidationEngine().validate(model, ShapeSet.load(1200, profiles), ValidationOptions.defaults());
        assertEquals(ValidationResult.Status.COMPLETE, report.status(), report::toString);
        return report.outcome();
    }

    @Test
    void selectedEditionAndSyntheticReviewConformSeparately() throws Exception {
        var model = resources.load(FILE);
        try (var mapping = new OntologyLoader(resolver, resources).load(MAPPING);
             var governance = new OntologyLoader(resolver, resources).load(BASE + "governance/")) {
            model.add(mapping.model()).add(governance.model());
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(model));
            try (var data = new OntologyLoader(resolver, resources).load(BASE + "data/")) {
                model.add(data.model());
            }
            add(model, "data/banking.ttl");
            add(model, "alignment/banking.ttl");
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(model));
            var revision = model.getResource(EDITION + "principalRevision");
            var target = model.getProperty(MAPPING + "target");
            revision.addProperty(target, model.getResource(EDITION + "closingMeaning"));
            assertEquals(ValidationResult.Outcome.NON_CONFORMANT, validate(model));
            model.remove(revision, target, model.getResource(EDITION + "closingMeaning"));
            model.getResource(EDITION + "closing").removeAll(model.getProperty(MAPPING + "businessPurpose"));
            assertEquals(ValidationResult.Outcome.NON_CONFORMANT, validate(model));
        } finally { model.close(); }
    }

    @Test
    void structuralConformanceDoesNotEstablishFinancialMeaning() throws Exception {
        var model = resources.load(FILE);
        try (var closure = new OntologyLoader(resolver, resources).load(MAPPING)) {
            model.add(closure.model());
            var revision = model.getResource(EDITION + "principalRevision");
            var relation = model.getProperty(MAPPING + "relation");
            var context = model.getProperty(MAPPING + "context");
            assertTrue(revision.hasProperty(context, model.getResource(EDITION + "closing")));
            assertTrue(revision.hasProperty(relation, model.getResource(MAPPING + "RELATED")));
            // EXACT is in the structural vocabulary. Dropping closing context also
            // remains structurally legal. Neither edit is supported by this release.
            revision.removeAll(context).removeAll(relation).addProperty(relation, model.getResource(MAPPING + "EXACT"));
            assertEquals(ValidationResult.Outcome.CONFORMANT, validate(model));
            assertFalse(revision.hasProperty(context));
        } finally { model.close(); }
    }

    @Test
    void inspectBankingSnapshotAndHistoricalPins() throws Exception {
        var model = resources.load(FILE);
        try {
            for (String path : List.of("capability/banking.ttl", "data/banking.ttl", "mapping/banking.ttl",
                    "alignment/banking.ttl", "external/bian/data/assertions.ttl")) add(model, path);
            String inspection = new String(bytes("alignment/inspect.rq"), StandardCharsets.UTF_8);
            try (var query = QueryExecutionFactory.create(inspection, model)) {
                assertTrue(query.execAsk());
            }
        } finally { model.close(); }
    }

    @Test
    void microReasoningPreservesIndependentDirectionalClaims() {
        var model = resources.load(FILE);
        try (var vocabulary = new OntologyLoader(resolver, resources).load(MAPPING)) {
            model.add(vocabulary.model());
            // Supply a second edge to make the transitive counterexample non-vacuous.
            var source = model.getProperty(MAPPING + "source");
            var target = model.getProperty(MAPPING + "target");
            var first = model.getResource(EDITION + "closingMeaning");
            var middle = model.getResource(EDITION + "balanceRole");
            var last = model.getResource(EDITION + "function");
            model.createResource("urn:fixture:alignment:association")
                    .addProperty(RDF.type, model.getResource(MAPPING + "MappingRevision"))
                    .addProperty(source, middle).addProperty(target, last)
                    .addProperty(model.getProperty(MAPPING + "relation"), model.getResource(MAPPING + "RELATED"));
            var inferred = org.apache.jena.rdf.model.ModelFactory.createInfModel(
                    org.apache.jena.reasoner.ReasonerRegistry.getOWLMicroReasoner(), model);
            try {
                assertFalse(inferred.listSubjectsWithProperty(source, first).toList().stream()
                        .anyMatch(claim -> claim.hasProperty(target, last)));
                assertFalse(inferred.listSubjectsWithProperty(source, middle).toList().stream()
                        .anyMatch(claim -> claim.hasProperty(target, first)));
                assertFalse(inferred.contains(first, OWL.sameAs, middle));
            } finally { inferred.close(); }
        } finally { model.close(); }
    }

    @Test
    void defaultUnionExcludesTheOptionalCollection() {
        try (var engine = SemanticEngine.open(org.karabakom.engine.SemanticEngineConfiguration.banking())) {
            String query = "ASK { ?s ?p ?o FILTER(STRSTARTS(STR(?s), '" + COLLECTION + "')) }";
            var result = (AskQueryResult)engine.sparql().execute(query, QueryScope.semanticUnion(), QueryOptions.defaults());
            assertFalse(result.answer());
        }
    }
}
