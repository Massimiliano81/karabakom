// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.nio.file.*;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.registry.CatalogSemanticAssessment;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import org.karabakom.integration.ContractSource;
import org.karabakom.integration.IntegrationAdapter;
import org.karabakom.integration.NormalizedTechnicalContract;
import org.karabakom.integration.TechnicalMetadata;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the actual catalog admission boundary with the installed English-3 provider. */
class EnglishCatalogAssessmentTest {
    @Test void nativeAssessmentPreservesNormalizedEvidenceAndStructuralFacts() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(root.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(root.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                    authorization:
                      operators:
                        steward: {permissions: ['registry:read'], resources: ['urn:karabakom:catalog:standard-read']}
                      providers: {}
                """);
        var installation = new Installation(root);
        installation.apply();
        var security = ResourceServer.open(root.resolve("karabakom.yaml"));
        var correlation = UUID.randomUUID();
        var steward = security.authenticate(token(key,"steward"),correlation);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var assessment = new EnglishCatalogAssessment();
            for (var origin : List.of(NormalizedTechnicalContract.Origin.NATIVE)) {
                var adapter = new IntegrationAdapter.Identity(origin.name().toLowerCase(), "1");
                var source = new ContractSource(UUID.randomUUID(), "test",
                        new IntegrationAdapter.Format(origin.name().toLowerCase(), "application/json", "1"), adapter);
                var empty = new NormalizedTechnicalContract.DirectionEvidence(
                        NormalizedTechnicalContract.Completeness.EMPTY, List.of());
                var input = new NormalizedTechnicalContract.DirectionEvidence(
                        NormalizedTechnicalContract.Completeness.COMPLETE, List.of(
                                new NormalizedTechnicalContract.Position(
                                        NormalizedTechnicalContract.Direction.INPUT, "caseId", true, "1..1",
                                        "string", "", List.of("operations", "orchestrateWork", "inputSchema",
                                                "properties", "caseId"), "/caseId", "", "json-schema", Map.of())));
                var operation = new NormalizedTechnicalContract.Operation("orchestrateWork", "Coordinate work",
                        "urn:binding", Map.of(), input, empty);
                var document = new com.google.gson.JsonObject();
                var operations = new com.google.gson.JsonObject();
                var node = new com.google.gson.JsonObject();
                node.addProperty("name", "Coordinate work");
                node.addProperty("description", "Coordinate a governed work sequence");
                var schema = new com.google.gson.JsonObject();
                var properties = new com.google.gson.JsonObject();
                var caseId = new com.google.gson.JsonObject();
                caseId.addProperty("type", "string");
                caseId.addProperty("description", "Case identifier");
                properties.add("caseId", caseId);
                schema.add("properties", properties);
                node.add("inputSchema", schema);
                operations.add(operation.identity(), node);
                document.add("operations", operations);
                var complete = new NormalizedTechnicalContract(origin, source, "a".repeat(64), "revision-1",
                        new TechnicalMetadata("", "", List.of(), document.toString()), List.of(operation), List.of(),
                        NormalizedTechnicalContract.Completeness.COMPLETE);
                var result = assessment.assessTechnical(store, steward, security, complete, correlation);
                assertEquals(store.current().id(), result.vocabularySnapshot());
                assertEquals("revision-1", result.contract().revision());
                assertEquals(2, result.decisions().size());
                assertEquals("orchestrateWork", result.decisions().getFirst().selector().path().getLast());
                assertEquals("coordinate work", result.decisions().getFirst().selector().technical().name());
                assertEquals("coordinate a governed work sequence",
                        result.decisions().getFirst().selector().technical().description());
                assertEquals("caseId", result.decisions().get(1).selector().path().getLast());
                assertEquals("case identifier", result.decisions().get(1).selector().technical().description());
                assertEquals("1..1", result.contract().operations().getFirst().input().positions()
                        .getFirst().cardinality());
                var incomplete = new NormalizedTechnicalContract(origin, source, "a".repeat(64), "revision-1",
                        complete.technical(), List.of(operation), List.of(),
                        NormalizedTechnicalContract.Completeness.UNKNOWN);
                assertEquals("INCOMPLETE_TECHNICAL_CONTRACT", assertThrows(IllegalStateException.class,
                        () -> assessment.assessTechnical(store, steward, security, incomplete, correlation))
                        .getMessage());
            }
        }
    }
    @Test void catalogDescriptionUsesOriginalRawFieldLimitBeforeNormalization() {
        for (int length : List.of(511, 512, 513, 1024)) {
            String description = "aB".repeat(length / 2) + (length % 2 == 0 ? "" : "a");
            var definition = new EnterpriseSemanticCatalog.Definition(NS, "LocalSchema",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Compared label", description, null, null);
            var input = EnglishCatalogAssessment.catalogInput(definition, "Compared label");
            String expected = length > 512 ? "" :
                    org.karabakom.engine.matching.LexicalNormalization.normalize(description);
            assertEquals(expected, input.technical().description(), "raw length " + length);
            if (length <= 512) assertTrue(input.technical().description().length() > length,
                    "normalization expands the accepted raw field");
            assertEquals("local schema", input.technical().name());
            assertEquals("compared label", input.technical().title());
            assertEquals(List.of("schemas", "catalog#/components/schemas/LocalSchema"), input.path());
        }
    }
    @Test void neutralCatalogInputPreservesIdentifierAndLabelRoles() {
        var schema=new EnterpriseSemanticCatalog.Definition(NS,"LocalSchema",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Compared label","Meaning description",null,null);
        var schemaInput=EnglishCatalogAssessment.catalogInput(schema,"Alternative label");
        assertEquals(org.karabakom.engine.matching.MatchingInput.Category.SCHEMA,schemaInput.category());
        assertEquals(List.of("schemas","catalog#/components/schemas/LocalSchema"),schemaInput.path());
        assertEquals("local schema",schemaInput.technical().name());
        assertEquals("alternative label",schemaInput.technical().title());
        assertEquals("meaning description",schemaInput.technical().description());
        var capability=new EnterpriseSemanticCatalog.Definition(NS,"LocalCapability",
                EnterpriseSemanticCatalog.Kind.CAPABILITY,"Compared capability","Meaning description",null,null);
        var capabilityInput=EnglishCatalogAssessment.catalogInput(capability,"Synonym label");
        assertEquals(org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY,capabilityInput.category());
        assertEquals("synonym label",capabilityInput.technical().name());
        assertEquals(List.of("operations","catalog#/components/schemas/LocalCapability"),capabilityInput.path());
    }
    @TempDir Path root;
    private static final String NS = "https://example.org/admission/";
    private static final String HIDDEN_NS = "https://example.org/hidden/";

    private static String token(RSAKey key, String client) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(), new JWTClaimsSet.Builder().issuer("https://issuer.example")
                .audience("test").subject(client).claim("client_id", client).claim("gty", "client_credentials")
                .claim("scope", "registry:read registry:declaration")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static org.karabakom.persistence.EnterpriseKnowledgeStore.Commit admit(
            EnterpriseSemanticCatalog catalog, ResourceServer.Principal actor, UUID expected,
            EnterpriseSemanticCatalog.Definition definition, UUID correlation) {
        String target = definition.target();
        String revision = target == null ? null : catalog.findInstalled(actor, expected, target, correlation)
                .or(() -> catalog.find(actor, expected, target, correlation))
                .map(EnterpriseSemanticCatalog.Entry::graph).orElse(null);
        return catalog.resolve(actor, expected, definition,
                new EnterpriseSemanticCatalog.Adjudication(
                        EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                        target, revision, Set.of(),
                        "The steward affirms this definition as a distinct business meaning after comparison.",
                        new EnterpriseSemanticCatalog.NoveltyEvidence(expected, definition,
                                "Define " + definition.label() + " as a business meaning.",
                                "Produce the outcome described as " + definition.description(),
                                "Enterprise installation context for this governed namespace.",
                                "The described meaning has a distinct business scope and purpose.",
                                Set.of(), Set.of(), Set.of())), null, correlation).commit();
    }

    @Test void catalogRequiresTrustedAssessmentAndAffirmativeStewardship() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(root.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(root.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                    authorization:
                      operators:
                        steward: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                        hidden: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                        outsider: {permissions: ['registry:read','registry:declaration'], resources: ['urn:other:namespace']}
                      providers: {}
                """.formatted(EnterpriseSemanticCatalog.namespaceGrant(NS),
                        EnterpriseSemanticCatalog.namespaceGrant(HIDDEN_NS)));
        var installation = new Installation(root);
        installation.apply();
        var security = ResourceServer.open(root.resolve("karabakom.yaml"));
        var correlation = UUID.randomUUID();
        var steward = security.authenticate(token(key,"steward"),correlation);
        var outsider = security.authenticate(token(key,"outsider"),correlation);
        var hiddenSteward = security.authenticate(token(key,"hidden"),correlation);
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store, security);
            var base = store.current().id();
            var novel = new EnterpriseSemanticCatalog.Definition(NS,"DistinctInternalProcess",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Distinct internal process",
                    "A steward-defined internal process with a distinct business meaning.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,
                    "https://karabakom.org/karabakom/ontology/asset/Application");
            assertEquals("SEMANTIC_ASSESSMENT_UNAVAILABLE",assertThrows(IllegalStateException.class,
                    () -> admit(new EnterpriseSemanticCatalog(store, security, null),steward,base,novel,correlation))
                    .getMessage());
            assertTrue(ServiceLoader.load(CatalogSemanticAssessment.class,
                    EnterpriseSemanticCatalog.class.getClassLoader()).findFirst().isEmpty());
            assertTrue(Arrays.stream(EnterpriseSemanticCatalog.class.getMethods())
                    .filter(method -> method.getName().equals("author"))
                    .noneMatch(method -> Arrays.asList(method.getParameterTypes())
                            .contains(CatalogSemanticAssessment.Result.class)));
            assertThrows(IllegalStateException.class, () -> new EnglishCatalogAssessment().assess(
                    store, steward, security, UUID.randomUUID(), novel, correlation));
            assertThrows(SecurityException.class, () -> catalog.author(outsider,base,novel,correlation,"Steward reviewed"));
            assertThrows(IllegalStateException.class, () -> catalog.author(steward,base,novel,correlation));
            assertThrows(IllegalStateException.class, () -> catalog.author(steward,base,novel,correlation,""));
            assertEquals("GOVERNED_DECISION_REQUIRED",assertThrows(IllegalStateException.class,
                    () -> catalog.author(steward,base,novel,correlation,"A reason alone cannot prove novelty.")).getMessage());
            assertEquals("AFFIRMATIVE_SEMANTIC_EVIDENCE_REQUIRED",assertThrows(IllegalStateException.class,
                    () -> catalog.resolve(steward,base,novel,
                            new EnterpriseSemanticCatalog.Adjudication(
                                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                                    novel.target(),null,Set.of(),"Unsupported novelty claim without meaning facts."),
                            null,correlation)).getMessage());
            assertEquals("AFFIRMATIVE_SEMANTIC_EVIDENCE_REQUIRED",assertThrows(IllegalStateException.class,
                    () -> catalog.resolve(steward,base,novel,
                            new EnterpriseSemanticCatalog.Adjudication(
                                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                                    null,null,Set.of(),"A stale meaning record cannot authorize admission.",
                                    new EnterpriseSemanticCatalog.NoveltyEvidence(UUID.randomUUID(),novel,
                                            "Define an internal processing meaning.",
                                            "Support internal process outcomes.",
                                            "Enterprise installation processing context.",
                                            "This process has a distinct processing purpose.",
                                            Set.of(),Set.of(),Set.of())),null,correlation)).getMessage());
            assertEquals(base,store.current().id());
            var failedCorrelation = UUID.randomUUID();
            var authorizationChecks = new java.util.concurrent.atomic.AtomicInteger();
            assertThrows(IllegalStateException.class, () -> store.governedDecision(base,
                    failedCorrelation, "injected-evidence-failure", () -> admit(catalog,steward,base,novel,
                            failedCorrelation), result -> new org.karabakom.persistence.EnterpriseKnowledgeStore
                            .StewardDecision(failedCorrelation,null,base,result.snapshot().id(),steward.issuer(),
                                    steward.subject(),steward.client(),NS,"ESTABLISHED_NEW_MEANING",
                                    novel.iri(),null,"{}"),
                    () -> { if (authorizationChecks.incrementAndGet() == 2)
                        throw new IllegalStateException("EVIDENCE_WRITE_FAILED"); }));
            assertEquals(base,store.current().id());
            assertTrue(catalog.decisions(steward,NS,failedCorrelation).isEmpty());
            var committed = admit(catalog,steward,base,novel,correlation);
            assertNotEquals(base,committed.snapshot().id());
            var noveltyRecord = catalog.decisions(steward,NS,correlation).getLast();
            assertEquals("steward",noveltyRecord.subject());
            assertEquals(base,noveltyRecord.base());
            assertEquals(committed.snapshot().id(),noveltyRecord.result());
            assertEquals("ESTABLISHED_NEW_MEANING",noveltyRecord.outcome());
            assertTrue(noveltyRecord.evidence().contains(novel.description()));
            assertTrue(noveltyRecord.evidence().contains("trustedComparison"));
            assertTrue(noveltyRecord.evidence().contains("declarationGrant"));
            assertTrue(noveltyRecord.evidence().contains(EnterpriseSemanticCatalog.namespaceGrant(NS)));
            assertThrows(SecurityException.class, () -> catalog.decisions(outsider,NS,correlation));
            assertTrue(catalog.find(steward,committed.snapshot().id(),novel.iri(),correlation).isPresent());
            assertThrows(IllegalStateException.class, () -> catalog.author(steward,base,
                    new EnterpriseSemanticCatalog.Definition(NS,"SecondProcess",
                            EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Second process",
                            "A distinct internal process.",null,null),correlation,"Reviewed"));
            var specialized = new EnterpriseSemanticCatalog.Definition(NS,"InsuranceSpecializedProcess",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Insurance specialized process",
                    "A formally narrower insurance process.",EnterpriseSemanticCatalog.Relation.SUBCLASS,
                    novel.iri());
            var special = catalog.resolve(steward,committed.snapshot().id(),specialized,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.FORMAL_SPECIALIZATION,
                            novel.iri(),catalog.find(steward,committed.snapshot().id(),novel.iri(),correlation)
                                    .orElseThrow().graph(),Set.of(),
                            "The asserted subclass edge establishes a narrower insurance meaning."),
                    null,correlation);
            assertEquals(specialized.iri(),special.canonicalIri());
            assertTrue(catalog.decisions(steward,NS,correlation).stream().anyMatch(record ->
                    record.outcome().equals("FORMAL_SPECIALIZATION")
                            && record.revision().equals(special.graph())));
            assertNotEquals(novel.iri(),special.canonicalIri());
            var capability = new EnterpriseSemanticCatalog.Definition(NS,"OrchestrateWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                    "Coordinate a governed internal work sequence.",null,null);
            var capabilityHead = admit(catalog,steward,special.snapshot(),capability,correlation)
                    .snapshot().id();
            var duplicateCapability = new EnterpriseSemanticCatalog.Definition(NS,"CoordinateWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                    "Coordinate a governed internal work sequence.",null,null);
            var assessment = new EnglishCatalogAssessment();
            var compared = assessment.assess(store, steward, security, capabilityHead, duplicateCapability, correlation);
            assertEquals(CatalogSemanticAssessment.Outcome.COMPETING, compared.outcome());
            assertEquals(duplicateCapability, compared.definition());
            assertSame(steward, compared.actor());
            assertEquals(capabilityHead, compared.snapshot());
            assertTrue(compared.authorizedGrants().contains(EnterpriseSemanticCatalog.namespaceGrant(NS)));
            assertTrue(compared.boundedSearch());
            assertEquals("BOUNDED_NON_EXHAUSTIVE_SEARCH", compared.limitation());
            assertEquals(1, compared.proposedLabels());
            var comparison = compared.comparisons().getFirst();
            var equivalentCandidate = comparison.candidates().stream()
                    .filter(candidate -> candidate.iri().equals(capability.iri()))
                    .findFirst().orElseThrow();
            var supportCodes = equivalentCandidate.evidence().stream()
                    .filter(e -> "POSITIVE_EVIDENCE".equals(e.status()) && e.family() != null)
                    .collect(java.util.stream.Collectors.toMap(CatalogSemanticAssessment.Evidence::family,
                            CatalogSemanticAssessment.Evidence::code, (first, ignored) -> first))
                    .values().stream().collect(java.util.stream.Collectors.toSet());
            assertTrue(supportCodes.size() >= 2);
            var reuse = catalog.resolve(steward,capabilityHead,duplicateCapability,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_EQUIVALENCE,
                            capability.iri(),equivalentCandidate.revision(),supportCodes,
                            "The two descriptions specify the same internal orchestration meaning."),
                    null,correlation);
            assertEquals(capability.iri(),reuse.canonicalIri());
            assertNull(reuse.commit());
            assertEquals(capabilityHead,store.current().id());
            assertTrue(catalog.decisions(steward,NS,correlation).stream().anyMatch(record ->
                    record.outcome().equals("ESTABLISHED_EQUIVALENCE")
                            && record.result().equals(capabilityHead)
                            && record.revision().equals(equivalentCandidate.revision())
                            && record.evidence().contains("trustedComparison")));
            assertEquals("DECISION_ALREADY_RECORDED", assertThrows(IllegalStateException.class,
                    () -> catalog.resolve(steward,capabilityHead,duplicateCapability,reuse.adjudication(),
                            null,correlation)).getMessage());
            assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,capabilityHead,
                    duplicateCapability,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_EQUIVALENCE,
                            capability.iri(),equivalentCandidate.revision(),Set.of("FABRICATED_SUPPORT"),
                            "A fabricated matcher observation cannot establish equivalence."),
                    null,correlation));
            assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,capabilityHead,
                    duplicateCapability,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                            null,null,Set.of(),"This duplicate must not activate."),null,correlation));
            var potential = catalog.resolve(steward,capabilityHead,duplicateCapability,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.POTENTIAL_EQUIVALENCE,
                            capability.iri(),equivalentCandidate.revision(),Set.of(),
                            "The comparison warrants further steward review."),null,correlation);
            assertNull(potential.canonicalIri());
            assertEquals(capabilityHead,store.current().id());
            assertTrue(comparison.candidates().stream().anyMatch(candidate ->
                    candidate.iri().equals(capability.iri()) && candidate.revision().equals(
                            catalog.find(steward, capabilityHead, capability.iri(), correlation).orElseThrow().graph())
                            && candidate.kind().equals("CAPABILITY") && candidate.score() != null
                            && !candidate.evidence().isEmpty()));
            assertTrue(comparison.evaluated().stream().anyMatch(candidate ->
                    candidate.iri().equals(capability.iri()) && candidate.score() == null));
            assertEquals(compared.comparisons(), assessment.assess(store, steward, security,
                    capabilityHead, duplicateCapability, correlation).comparisons());
            var contradicted = new EnterpriseSemanticCatalog.Definition(NS,"ContradictedWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                    "Not orchestrate internal work; this denotes a different activity.",null,null);
            var contrary = assessment.assess(store, steward, security, capabilityHead, contradicted, correlation);
            assertTrue(contrary.comparisons().stream().flatMap(c -> c.contradictory().stream())
                    .flatMap(c -> c.evidence().stream())
                    .anyMatch(e -> e.status().equals("CONTRADICTORY_EVIDENCE")));
            assertEquals(CatalogSemanticAssessment.Outcome.INSUFFICIENT, contrary.outcome());
            assertThrows(IllegalStateException.class, () -> admit(catalog,steward,capabilityHead,
                    contradicted,correlation));
            var contradictionDecision = catalog.resolve(steward,capabilityHead,contradicted,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.CONTRADICTORY,
                            null,null,Set.of(),"The matcher observed explicit contradictory prose."),
                    null,correlation);
            assertNull(contradictionDecision.commit());
            assertEquals(capabilityHead,store.current().id());
            var unseen = new EnterpriseSemanticCatalog.Definition(NS,"QzxvUnseenProcess",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Qzxv unseen process",
                    "An internal qzxv activity without known catalog evidence.",null,null);
            var unmatched = assessment.assess(store, steward, security, capabilityHead, unseen, correlation);
            assertEquals(CatalogSemanticAssessment.Outcome.UNMATCHED, unmatched.outcome());
            assertEquals("UNMATCHED", unmatched.comparisons().getFirst().disposition());
            assertEquals("BOUNDED_NON_EXHAUSTIVE_SEARCH", unmatched.limitation());
            var unknownParent = new EnterpriseSemanticCatalog.Definition(NS,"UnknownParentProcess",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Unknown parent process",
                    "An internal process with an unavailable parent.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS, NS + "MissingParent");
            var incomplete = assessment.assess(store,steward,security,capabilityHead,unknownParent,correlation);
            assertEquals(CatalogSemanticAssessment.Outcome.INSUFFICIENT,incomplete.outcome());
            assertEquals(1,incomplete.proposedLabels());
            assertTrue(incomplete.comparisons().isEmpty());
            assertEquals("RELATIONSHIP_TARGET_UNAVAILABLE",incomplete.limitation());
            assertThrows(IllegalStateException.class, () -> assessment.assess(store, steward, security,
                    UUID.randomUUID(), duplicateCapability, correlation));
            var privateStore = (ImportStorage) store;
            var privateSource = UUID.randomUUID();
            privateStore.createSource(() -> "private-owner", privateSource, "private-config");
            var privateIri = NS + "PrivateMeaning";
            privateStore.recordAttempt(() -> "private-owner", privateSource, "private-config", null,
                    "a".repeat(64), "<" + privateIri + "> a <http://www.w3.org/2002/07/owl#Class> .",
                    UUID.randomUUID(), "private-receipt");
            assertTrue(assessment.assess(store, steward, security, capabilityHead, duplicateCapability, correlation)
                    .comparisons().stream().flatMap(c -> c.evaluated().stream())
                    .noneMatch(c -> c.iri().equals(privateIri)));
            assertThrows(IllegalStateException.class, () -> catalog.author(steward,capabilityHead,
                    duplicateCapability,correlation,"I affirm it is distinct"));
            var synonymDuplicate = new EnterpriseSemanticCatalog.Definition(NS,"AlternateProcess",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Unrelated heading",
                    "A steward-defined internal process with a distinct business meaning.",null,null,
                    Set.of(),Set.of("Distinct internal process"),Set.of());
            assertThrows(IllegalStateException.class, () -> catalog.author(steward,capabilityHead,
                    synonymDuplicate,correlation,"I affirm it is distinct"));
            assertEquals(capabilityHead,store.current().id());
            var hidden = new EnterpriseSemanticCatalog.Definition(HIDDEN_NS,"HiddenFactoryDispatch",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Hidden factory dispatch",
                    "Coordinate a hidden factory work sequence.",null,null);
            var hiddenHead = admit(catalog,hiddenSteward,capabilityHead,hidden,correlation).snapshot().id();
            var hiddenProbe = new EnterpriseSemanticCatalog.Definition(NS,"FactoryDispatchProbe",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Hidden factory dispatch",
                    "Coordinate a hidden factory work sequence.",null,null);
            var scoped = assessment.assess(store, steward, security, hiddenHead, hiddenProbe, correlation);
            assertFalse(scoped.authorizedGrants().contains(EnterpriseSemanticCatalog.namespaceGrant(HIDDEN_NS)));
            assertTrue(scoped.comparisons().stream().flatMap(c -> c.evaluated().stream())
                    .noneMatch(c -> c.iri().equals(hidden.iri())));
            var predecessor = catalog.find(steward, hiddenHead, capability.iri(), correlation).orElseThrow().graph();
            var successorDefinition = new EnterpriseSemanticCatalog.Definition(NS,"OrchestrateWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                    "Coordinate a governed internal work sequence.",null,null,
                    Set.of(),Set.of("Governed internal orchestration"),Set.of());
            var revised = catalog.revise(steward,hiddenHead,predecessor,successorDefinition,correlation).snapshot().id();
            var successor = catalog.find(steward,revised,capability.iri(),correlation).orElseThrow().graph();
            assertNotEquals(predecessor,successor);
            var current = assessment.assess(store,steward,security,revised,duplicateCapability,correlation);
            assertTrue(current.comparisons().stream().flatMap(c -> c.evaluated().stream())
                    .anyMatch(c -> c.iri().equals(capability.iri()) && c.revision().equals(successor)));
            assertTrue(current.comparisons().stream().flatMap(c -> c.evaluated().stream())
                    .noneMatch(c -> c.revision().equals(predecessor)));
            var enrichmentCandidate = current.comparisons().getFirst().candidates().stream()
                    .filter(c -> c.iri().equals(capability.iri())).findFirst().orElseThrow();
            var enrichmentCodes = enrichmentCandidate.evidence().stream()
                    .filter(e -> "POSITIVE_EVIDENCE".equals(e.status()))
                    .map(CatalogSemanticAssessment.Evidence::code).collect(java.util.stream.Collectors.toSet());
            var enrichedDefinition = new EnterpriseSemanticCatalog.Definition(NS,"OrchestrateWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                    "Coordinate a governed internal work sequence.",null,null,
                    Set.of(),Set.of("Governed internal orchestration","Orchestrate internal work sequence"),Set.of());
            var poison = new EnterpriseSemanticCatalog.Definition(NS,"OrchestrateWork",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"Orchestrate internal work",
                    "Coordinate a governed internal work sequence. Not orchestrate internal work.",null,null,
                    Set.of(),Set.of("Governed internal orchestration"),Set.of());
            assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,revised,
                    duplicateCapability,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.COMPATIBLE_ENRICHMENT,
                            capability.iri(),successor,enrichmentCodes,
                            "Contradictory successor prose must not be activated."),poison,correlation));
            assertThrows(SecurityException.class, () -> catalog.resolve(outsider,revised,duplicateCapability,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.COMPATIBLE_ENRICHMENT,
                            capability.iri(),successor,enrichmentCodes,
                            "Preserve the definition and add an approved insurance synonym."),
                    enrichedDefinition,correlation));
            assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,hiddenHead,
                    duplicateCapability,new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.COMPATIBLE_ENRICHMENT,
                            capability.iri(),successor,enrichmentCodes,
                            "This stale comparison must be rejected."),enrichedDefinition,correlation));
            var enriched = catalog.resolve(steward,revised,duplicateCapability,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.COMPATIBLE_ENRICHMENT,
                            capability.iri(),successor,enrichmentCodes,
                            "Preserve the definition and add an approved insurance synonym."),
                    enrichedDefinition,correlation);
            assertEquals(capability.iri(),enriched.canonicalIri());
            assertEquals(duplicateCapability,enriched.assessment().definition());
            assertEquals(enrichedDefinition,enriched.successorAssessment().definition());
            assertEquals(revised,enriched.successorAssessment().snapshot());
            assertNotEquals(successor,enriched.graph());
            assertEquals(successor,catalog.find(steward,revised,capability.iri(),correlation).orElseThrow().graph());
            var enrichedHead = enriched.snapshot();
            // A direct store fixture gives English-3 two active meanings with the same
            // lexical support, without asking the guarded catalog to admit a duplicate.
            String rivalIri = NS + "CoordinateWork";
            String rivalGraph = "urn:karabakom:enterprise:vocabulary:v-" + HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(rivalIri.getBytes(StandardCharsets.UTF_8)));
            var rival = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                var subject = rival.createResource(rivalIri);
                subject.addProperty(org.apache.jena.vocabulary.RDF.type, rival.createResource(
                        "https://karabakom.org/karabakom/ontology/capability/Capability"));
                subject.addProperty(org.apache.jena.vocabulary.RDFS.label,
                        rival.createLiteral("Orchestrate internal work", "en"));
                subject.addProperty(org.apache.jena.vocabulary.RDFS.comment,
                        rival.createLiteral("Coordinate a governed internal work sequence.", "en"));
                var active = new TreeSet<>(store.current().active());
                active.add(rivalGraph);
                var ambiguousHead = store.commit(enrichedHead,Map.of(rivalGraph,rival),active,
                        store.current().references()).snapshot().id();
                var ambiguous = assessment.assess(store,steward,security,ambiguousHead,
                        duplicateCapability,correlation);
                assertEquals("AMBIGUOUS",ambiguous.comparisons().getFirst().disposition());
                assertTrue(ambiguous.comparisons().getFirst().candidates().stream()
                        .anyMatch(c -> c.iri().equals(capability.iri())));
                assertTrue(ambiguous.comparisons().getFirst().candidates().stream()
                        .anyMatch(c -> c.iri().equals(rivalIri) && c.revision().equals(rivalGraph)));
                var distinct = catalog.resolve(steward,ambiguousHead,duplicateCapability,
                        new EnterpriseSemanticCatalog.Adjudication(
                                EnterpriseSemanticCatalog.MeaningDecision.RELATED_DISTINCT,
                                rivalIri,rivalGraph,Set.of(),
                                "The shared label leaves two distinct active identities unresolved."),
                        null,correlation);
                assertNull(distinct.commit());
                assertEquals(ambiguousHead,store.current().id());
                assertTrue(catalog.decisions(steward,NS,correlation).stream().anyMatch(record ->
                        record.outcome().equals("RELATED_DISTINCT") && record.result().equals(ambiguousHead)));
                assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,ambiguousHead,
                        duplicateCapability,new EnterpriseSemanticCatalog.Adjudication(
                                EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_EQUIVALENCE,
                                rivalIri,rivalGraph,Set.of("LABEL","DESCRIPTION_AGREEMENT"),
                                "The label alone cannot resolve the competing readings."),null,correlation));
                UUID domainHead = ambiguousHead;
                for (var domain : List.of(
                        new String[] {"BankingLoanBucketReview", "Review regional loan delinquency buckets",
                                "Determine which regional loan delinquency buckets require manual review."},
                        new String[] {"InsuranceClaimExceptionRouting", "Route claim exception assessments",
                                "Assign claim exception assessments to the appropriate regional adjuster."},
                        new String[] {"ManufacturingKilnSampleSchedule", "Schedule kiln batch quality sampling",
                                "Determine when each kiln batch requires a quality sample."})) {
                    var domainDefinition = new EnterpriseSemanticCatalog.Definition(NS,domain[0],
                            EnterpriseSemanticCatalog.Kind.CAPABILITY,domain[1],domain[2],null,null);
                    domainHead = admit(catalog,steward,domainHead,domainDefinition,correlation).snapshot().id();
                    assertEquals(domainDefinition.iri(),catalog.find(steward,domainHead,
                            domainDefinition.iri(),correlation).orElseThrow().iri());
                }
                var bankingParent = new EnterpriseSemanticCatalog.Definition(NS,"BankingBalanceObservation",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Banking balance observation",
                        "An observation of a monetary balance for an enterprise account.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS,novel.iri());
                domainHead = admit(catalog,steward,domainHead,bankingParent,correlation).snapshot().id();
                var currentBalance = new EnterpriseSemanticCatalog.Definition(NS,"CurrentBankingBalance",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Banking account balance",
                        "The account balance calculated from transactions posted at the present processing time.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS,bankingParent.iri());
                domainHead = admit(catalog,steward,domainHead,currentBalance,correlation).snapshot().id();
                var historicalBalance = new EnterpriseSemanticCatalog.Definition(NS,"HistoricalBankingBalance",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS,"Banking account balance",
                        "The account balance captured at a closed month-end observation.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS,bankingParent.iri());
                var historicalComparison = assessment.assess(store,steward,security,domainHead,
                        historicalBalance,correlation);
                var currentCandidate = historicalComparison.comparisons().getFirst().candidates().stream()
                        .filter(c -> c.iri().equals(currentBalance.iri())).findFirst().orElseThrow();
                var currentSupport = currentCandidate.evidence().stream()
                        .filter(e -> "POSITIVE_EVIDENCE".equals(e.status()))
                        .map(CatalogSemanticAssessment.Evidence::code)
                        .collect(java.util.stream.Collectors.toSet());
                var historicalHead = domainHead;
                assertEquals("AMBIGUOUS",historicalComparison.comparisons().getFirst().disposition());
                assertThrows(IllegalStateException.class, () -> catalog.resolve(steward,historicalHead,
                        historicalBalance,
                        new EnterpriseSemanticCatalog.Adjudication(
                                EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                                currentBalance.iri(),currentCandidate.revision(),currentSupport,
                                "The historical observation has a different temporal basis from the current balance.",
                                new EnterpriseSemanticCatalog.NoveltyEvidence(historicalHead,historicalBalance,
                                        "Represent a closed month-end balance observation.",
                                        "Preserve the amount as measured at the prior month close.",
                                        "Banking account balances with a historical observation window.",
                                        "The current balance changes with posted transactions; this value is fixed at month close.",
                                        Set.of(),Set.of(),Set.of("Closed month-end observation"))),
                        null,correlation));
                assertEquals(historicalHead,store.current().id());
                var qualifiedHistorical = new EnterpriseSemanticCatalog.Definition(NS,
                        "ClosedMonthEndBankingBalance",EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                        "Closed month-end banking balance",
                        "The account balance captured at a closed month-end observation.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS,bankingParent.iri());
                var distinctHistorical = admit(catalog,steward,historicalHead,
                        qualifiedHistorical,correlation);
                assertNotEquals(currentBalance.iri(),qualifiedHistorical.iri());
                assertEquals(currentBalance.iri(),catalog.find(steward,historicalHead,currentBalance.iri(),correlation)
                        .orElseThrow().iri());
                assertEquals(qualifiedHistorical.iri(),catalog.find(steward,distinctHistorical.snapshot().id(),
                        qualifiedHistorical.iri(),correlation).orElseThrow().iri());
            } finally { rival.close(); }
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var history = new EnterpriseSemanticCatalog(reopened,security).decisions(steward,NS,correlation);
            assertTrue(history.stream().anyMatch(record -> record.outcome().equals("ESTABLISHED_NEW_MEANING")
                    && record.canonicalIri().equals(NS + "DistinctInternalProcess")));
            assertTrue(history.stream().anyMatch(record -> record.outcome().equals("COMPATIBLE_ENRICHMENT")
                    && record.evidence().contains("trustedSuccessorComparison")));
            assertThrows(SecurityException.class,
                    () -> new EnterpriseSemanticCatalog(reopened,security).decisions(outsider,NS,correlation));
        }
    }
}
