// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Step C: abstract outcome identity at the production catalog and persistent writer boundaries. */
class CapabilityUniquenessTest {
    @TempDir Path root;
    private static final String NS = "https://example.org/capability/";

    private static String token(RSAKey key, String client) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject(client).claim("client_id",client).claim("gty","client_credentials")
                        .claim("scope","registry:read registry:declaration")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static EnterpriseSemanticCatalog.Definition capability(String name, String label, String meaning) {
        return new EnterpriseSemanticCatalog.Definition(NS,name,EnterpriseSemanticCatalog.Kind.CAPABILITY,
                label,meaning,null,null);
    }

    private static EnterpriseSemanticCatalog.Adjudication novel(UUID base,
            EnterpriseSemanticCatalog.Definition definition) {
        return new EnterpriseSemanticCatalog.Adjudication(
                EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),
                "The steward establishes this provider-independent business outcome after comparison.",
                new EnterpriseSemanticCatalog.NoveltyEvidence(base,definition,
                        "Define the business purpose of " + definition.label() + ".",
                        "Produce the business outcome: " + definition.description(),
                        "Enterprise banking, insurance or manufacturing outcome context.",
                        "This outcome has the stated business scope and temporal interpretation.",
                        Set.of(),Set.of(),Set.of()));
    }

    private static void resolveHistoricalDuplicate(org.karabakom.persistence.EnterpriseKnowledgeStore store,
            EnterpriseSemanticCatalog catalog, ResourceServer security, ResourceServer.Principal actor,
            EnterpriseSemanticCatalog.Definition preferred, String duplicateName) throws Exception {
        var source = capability(duplicateName,preferred.label(),preferred.description());
        String graph = "urn:karabakom:enterprise:vocabulary:v-" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(source.iri().getBytes(
                        java.nio.charset.StandardCharsets.UTF_8)));
        var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try {
            var subject = model.createResource(source.iri());
            subject.addProperty(org.apache.jena.vocabulary.RDF.type,model.createResource(
                    "https://karabakom.org/karabakom/ontology/capability/Capability"));
            subject.addProperty(org.apache.jena.vocabulary.RDFS.label,model.createLiteral(source.label(),"en"));
            subject.addProperty(org.apache.jena.vocabulary.RDFS.comment,
                    model.createLiteral(source.description(),"en"));
            var active = new TreeSet<>(store.current().active());
            active.add(graph);
            store.commit(store.current().id(),Map.of(graph,model),active,store.current().references());
        } finally { model.close(); }
        var base = store.current().id();
        String preferredRevision = catalog.find(actor,base,preferred.iri(),UUID.randomUUID())
                .orElseThrow().graph();
        var comparison = new EnglishCatalogAssessment().assess(store,actor,security,base,source,UUID.randomUUID());
        var candidate = comparison.comparisons().getFirst().candidates().stream()
                .filter(item -> item.iri().equals(preferred.iri())).findFirst().orElseThrow();
        var support = candidate.evidence().stream().filter(item -> "POSITIVE_EVIDENCE".equals(item.status()))
                .map(org.karabakom.registry.CatalogSemanticAssessment.Evidence::code)
                .collect(java.util.stream.Collectors.toSet());
        catalog.resolveCanonical(actor,base,source,graph,preferred.iri(),preferredRevision,support,
                new EnterpriseSemanticCatalog.ResolutionMeaning(
                        "Resolve the existing domain outcome described by the canonical meaning.",
                        "Select the same result for future semantic associations.",
                        "The provider-independent domain and temporal scope are shared.",
                        "The two identities have the same kind, formal structure and definition.",
                        "The independent source meanings are equivalent after trusted comparison."),
                UUID.randomUUID());
        assertEquals(preferred.iri(),catalog.preferred(actor,source.iri(),UUID.randomUUID()));
    }

    @Test void canonicalOutcomesRemainProviderIndependentConcurrentAndDurable() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(root.resolve("keys.json"),new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(root.resolve("karabakom.yaml"),"""
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json}
                    authorization:
                      operators:
                        steward: {permissions: ['registry:read','registry:declaration'], resources: ['%s','urn:karabakom:catalog:standard-read']}
                        outsider: {permissions: ['registry:read','registry:declaration'], resources: ['urn:other:namespace']}
                      providers: {}
                """.formatted(EnterpriseSemanticCatalog.namespaceGrant(NS)));
        var installation = new Installation(root);
        installation.apply();
        var security = ResourceServer.open(root.resolve("karabakom.yaml"));
        var actor = security.authenticate(token(key,"steward"),UUID.randomUUID());
        var outsider = security.authenticate(token(key,"outsider"),UUID.randomUUID());
        var banking = capability("CurrentLoanReview","Review current loan balance",
                "Determine the present outstanding principal for an active loan account.");
        UUID initial;
        String bankingRevision;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security);
            initial = store.current().id();
            assertThrows(SecurityException.class, () -> catalog.resolve(outsider,initial,banking,
                    novel(initial,banking),null,UUID.randomUUID()));
            var bankCorrelation = UUID.randomUUID();
            var created = catalog.resolve(actor,initial,banking,novel(initial,banking),null,bankCorrelation);
            assertEquals(banking.iri(),created.canonicalIri());
            assertTrue(created.commit().snapshot().active().contains(created.graph()));
            bankingRevision = created.graph();
            assertEquals(1,catalog.decisions(actor,NS,bankCorrelation).size());
            assertThrows(SecurityException.class,() -> catalog.decisions(outsider,NS,bankCorrelation));
            var staleProbe = capability("StaleBankingReview","Stale banking review",
                    "Determine whether a loan account requires a separate business review.");
            assertThrows(IllegalStateException.class,() -> catalog.resolve(actor,initial,staleProbe,
                    novel(initial,staleProbe),null,UUID.randomUUID()));

            var equivalent = capability("LoanPrincipalService","Review current loan balance",
                    banking.description());
            var compared = new EnglishCatalogAssessment().assess(store,actor,security,created.snapshot(),
                    equivalent,UUID.randomUUID());
            var candidate = compared.comparisons().getFirst().candidates().stream()
                    .filter(item -> item.iri().equals(banking.iri())).findFirst().orElseThrow();
            var support = candidate.evidence().stream().filter(e -> "POSITIVE_EVIDENCE".equals(e.status()))
                    .map(org.karabakom.registry.CatalogSemanticAssessment.Evidence::code)
                    .collect(java.util.stream.Collectors.toSet());
            var reuseCorrelation = UUID.randomUUID();
            var adjudication = new EnterpriseSemanticCatalog.Adjudication(
                    EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_EQUIVALENCE,
                    banking.iri(),candidate.revision(),support,
                    "The same current principal outcome is exposed by a different technical operation.");
            var reused = catalog.resolve(actor,created.snapshot(),equivalent,adjudication,null,reuseCorrelation);
            assertEquals(banking.iri(),reused.canonicalIri());
            assertNull(reused.commit());
            assertEquals(created.snapshot(),store.current().id());
            assertEquals(bankingRevision,catalog.decisions(actor,NS,reuseCorrelation).getFirst().revision());
            assertThrows(IllegalStateException.class,() -> catalog.resolve(actor,created.snapshot(),equivalent,
                    adjudication,null,reuseCorrelation));
            assertEquals(1,catalog.decisions(actor,NS,reuseCorrelation).size());
            assertThrows(IllegalStateException.class,() -> catalog.resolve(actor,created.snapshot(),equivalent,
                    novel(created.snapshot(),equivalent),null,UUID.randomUUID()));

            var historical = capability("ClosedMonthLoanReview","Review closed month loan balance",
                    "Determine outstanding principal as recorded at a closed month-end observation.");
            assertTrue(banking.label().startsWith("Review ") && historical.label().startsWith("Review "));
            assertNotEquals(banking.description(),historical.description());
            var history = catalog.resolve(actor,store.current().id(),historical,
                    novel(store.current().id(),historical),null,UUID.randomUUID());
            assertNotEquals(banking.iri(),history.canonicalIri());
            var insurance = capability("ClaimRouting","Review claim exception routing",
                    "Assign an insurance claim exception to a qualified regional adjuster.");
            var insurer = catalog.resolve(actor,history.snapshot(),insurance,
                    novel(history.snapshot(),insurance),null,UUID.randomUUID());
            var ambiguous = capability("AmbiguousClaimRouting","Review claim exception routing",
                    "Assign an insurance claim exception to a qualified regional adjuster.");
            var abstained = catalog.resolve(actor,insurer.snapshot(),ambiguous,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.POTENTIAL_EQUIVALENCE,null,null,Set.of(),
                            "The comparison requires further human review before identity selection."),
                    null,UUID.randomUUID());
            assertNull(abstained.commit());
            assertEquals(insurer.snapshot(),store.current().id());

            var raceBase = store.current().id();
            var a = capability("KilnReviewA","Review kiln sample quality",
                    "Determine whether a kiln batch sample meets approved quality criteria.");
            var b = capability("KilnReviewB","Review kiln sample quality",a.description());
            var gate = new CountDownLatch(1);
            try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
                var first = workers.submit(() -> { gate.await(); return catalog.resolve(actor,raceBase,a,
                        novel(raceBase,a),null,UUID.randomUUID()); });
                var second = workers.submit(() -> { gate.await(); return catalog.resolve(actor,raceBase,b,
                        novel(raceBase,b),null,UUID.randomUUID()); });
                gate.countDown();
                int winners = 0;
                for (var result : List.of(first,second)) {
                    try { result.get(); winners++; }
                    catch (ExecutionException rejected) {
                        assertTrue(rejected.getCause() instanceof IllegalStateException);
                    }
                }
                assertEquals(1,winners);
            }
            var rivalIri = NS + "SecondCurrentLoanReview";
            var rivalGraph = "urn:karabakom:enterprise:vocabulary:v-" + java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(rivalIri.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8)));
            var rival = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            try {
                var subject = rival.createResource(rivalIri);
                subject.addProperty(org.apache.jena.vocabulary.RDF.type,rival.createResource(
                        "https://karabakom.org/karabakom/ontology/capability/Capability"));
                subject.addProperty(org.apache.jena.vocabulary.RDFS.label,
                        rival.createLiteral(banking.label(),"en"));
                subject.addProperty(org.apache.jena.vocabulary.RDFS.comment,
                        rival.createLiteral(banking.description(),"en"));
                var current = store.current();
                var active = new TreeSet<>(current.active());
                active.add(rivalGraph);
                var ambiguousHead = store.commit(current.id(),Map.of(rivalGraph,rival),active,
                        current.references()).snapshot().id();
                var probe = capability("UnresolvedCurrentLoanReview",banking.label(),banking.description());
                var rivalComparison = new EnglishCatalogAssessment().assess(store,actor,security,ambiguousHead,
                        probe,UUID.randomUUID());
                assertEquals("AMBIGUOUS",rivalComparison.comparisons().getFirst().disposition());
                var rivalAbstention = catalog.resolve(actor,ambiguousHead,probe,
                        new EnterpriseSemanticCatalog.Adjudication(
                                EnterpriseSemanticCatalog.MeaningDecision.POTENTIAL_EQUIVALENCE,
                                null,null,Set.of(),"Two current canonical capabilities compete for this meaning."),
                        null,UUID.randomUUID());
                assertNull(rivalAbstention.commit());
                assertEquals(ambiguousHead,store.current().id());
                var existing = capability("SecondCurrentLoanReview",banking.label(),banking.description());
                var exact = new EnglishCatalogAssessment().assess(store,actor,security,ambiguousHead,
                        existing,UUID.randomUUID());
                var target = exact.comparisons().getFirst().candidates().stream()
                        .filter(item -> item.iri().equals(banking.iri())).findFirst().orElseThrow();
                var supported = target.evidence().stream().filter(e -> "POSITIVE_EVIDENCE".equals(e.status()))
                        .map(org.karabakom.registry.CatalogSemanticAssessment.Evidence::code)
                        .collect(java.util.stream.Collectors.toSet());
                var meaning = new EnterpriseSemanticCatalog.ResolutionMeaning(
                        "Determine present outstanding principal for an active loan account.",
                        "Return the same current principal business outcome to qualified consumers.",
                        "The banking account and temporal scope are identical for both identities.",
                        "Both meanings exclude closed month-end observations and insurance claims.",
                        "The original duplicate identities have the same business meaning.");
                assertThrows(IllegalArgumentException.class, () -> catalog.resolveCanonical(actor,
                        ambiguousHead,existing,rivalGraph,existing.iri(),rivalGraph,supported,
                        meaning,UUID.randomUUID()));
                assertThrows(SecurityException.class, () -> catalog.resolveCanonical(outsider,
                        ambiguousHead,existing,rivalGraph,banking.iri(),bankingRevision,supported,
                        meaning,UUID.randomUUID()));
                assertThrows(SecurityException.class, () -> catalog.resolveCanonical(actor,
                        ambiguousHead,existing,rivalGraph,"https://insurance.example/ClaimReview",
                        bankingRevision,supported,meaning,UUID.randomUUID()));
                assertThrows(IllegalArgumentException.class, () -> catalog.resolveCanonical(actor,
                        ambiguousHead,capability("SecondCurrentLoanReview",banking.label(),
                                "Determine a materially different insurance claim outcome."),rivalGraph,
                        banking.iri(),bankingRevision,supported,meaning,UUID.randomUUID()));
                var failedCorrelation = UUID.randomUUID();
                assertThrows(IllegalStateException.class, () -> catalog.resolveCanonical(actor,
                        ambiguousHead,existing,rivalGraph,banking.iri(),bankingRevision,Set.of("UNTRUSTED"),
                        meaning,failedCorrelation));
                assertEquals(ambiguousHead,store.current().id());
                assertTrue(catalog.decisions(actor,NS,failedCorrelation).isEmpty());
                var privateId = UUID.randomUUID();
                store.appendSemanticProposal(ambiguousHead,privateId,NS,"fixture-owner",
                        "{\"definition\":{\"namespace\":\"" + NS
                                + "\",\"localName\":\"SecondCurrentLoanReview\"}}",() -> {});
                var pendingModel = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
                var pendingSubject = pendingModel.createResource("urn:test:pending-resolution-publication");
                pendingSubject.addProperty(org.apache.jena.vocabulary.RDFS.label,"pending");
                pendingSubject.addProperty(pendingModel.createProperty(
                        "https://karabakom.org/karabakom/ontology/core/referencedTermIRI"),
                        pendingModel.createTypedLiteral(existing.iri(),
                                org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                var pendingPacket = new org.karabakom.persistence.RegistrationInbox.Packet(
                        "issuer","client","subject","provider","1",store.current().metadata().composition(),
                        "pending-resolution","fingerprint","digest","",UUID.randomUUID(),ambiguousHead);
                var pendingId = ((org.karabakom.persistence.RegistrationInbox)store)
                        .admit(pendingPacket,pendingModel,() -> {}).pending().id();
                var journal = (org.karabakom.persistence.RegistryJournal)store;
                String pendingGraph = "urn:karabakom:enterprise:assertions:pending-resolution";
                journal.validate(pendingId,ambiguousHead,"plan","reviewer","policy","pending",
                        pendingModel,Map.of(pendingGraph,pendingModel),() -> {});
                var pendingApproval = journal.approve(pendingId,ambiguousHead,"plan","reviewer","policy",() -> {});
                EnterpriseSemanticCatalog.CanonicalResolution resolved;
                var resolutionGate = new CountDownLatch(1);
                try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
                    var first = workers.submit(() -> { resolutionGate.await(); return catalog.resolveCanonical(
                            actor,ambiguousHead,existing,rivalGraph,banking.iri(),bankingRevision,
                            supported,meaning,UUID.randomUUID()); });
                    var second = workers.submit(() -> { resolutionGate.await(); return catalog.resolveCanonical(
                            actor,ambiguousHead,existing,rivalGraph,banking.iri(),bankingRevision,
                            supported,new EnterpriseSemanticCatalog.ResolutionMeaning(meaning.purpose(),
                                    meaning.outcome(),meaning.context(),meaning.distinguishingCharacteristics(),
                                    "A separately recorded competing steward decision for the same source."),
                            UUID.randomUUID()); });
                    resolutionGate.countDown();
                    var successes = new ArrayList<EnterpriseSemanticCatalog.CanonicalResolution>();
                    int stale = 0;
                    for (var attempt : List.of(first,second)) {
                        try { successes.add(attempt.get()); }
                        catch (ExecutionException rejected) {
                            assertTrue(rejected.getCause() instanceof IllegalStateException);
                            stale++;
                        }
                    }
                    assertEquals(1,stale);
                    assertEquals(1,successes.size());
                    resolved = successes.getFirst();
                }
                assertEquals(banking.iri(),catalog.preferred(actor,existing.iri(),UUID.randomUUID()));
                assertEquals(1,store.canonicalResolutions().size());
                assertTrue(store.canonicalImpact(existing.iri()).privateProposals().contains(privateId));
                assertTrue(resolved.impact().privateProposals().isEmpty());
                var publicEvidence = catalog.decisions(actor,NS,store.canonicalResolutions().getFirst()
                        .correlation()).getFirst().evidence();
                assertFalse(publicEvidence.contains(privateId.toString()));
                assertTrue(publicEvidence.contains("impactSummary"));
                assertNotEquals(ambiguousHead,resolved.commit().snapshot().id());
                assertEquals("STALE_SNAPSHOT",assertThrows(ConcurrentModificationException.class,
                        () -> journal.publishApproved(pendingId,ambiguousHead,"plan","publisher","policy",
                                Map.of(pendingGraph,pendingModel),() -> {})).getMessage());
                assertEquals(pendingApproval,journal.latest(pendingId).orElseThrow());
                assertFalse(store.current().active().contains(pendingGraph));
                pendingModel.close();
                assertEquals(rivalGraph,catalog.find(actor,resolved.commit().snapshot().id(),
                        existing.iri(),UUID.randomUUID()).orElseThrow().graph());
                assertEquals(bankingRevision,catalog.find(actor,resolved.commit().snapshot().id(),
                        banking.iri(),UUID.randomUUID()).orElseThrow().graph());
                assertThrows(IllegalStateException.class, () -> catalog.resolveCanonical(actor,
                        ambiguousHead,existing,rivalGraph,banking.iri(),bankingRevision,supported,
                        meaning,UUID.randomUUID()));
                assertThrows(IllegalStateException.class, () -> catalog.resolveCanonical(actor,
                        resolved.commit().snapshot().id(),banking,bankingRevision,existing.iri(),rivalGraph,supported,
                        meaning,UUID.randomUUID()));
                resolveHistoricalDuplicate(store,catalog,security,actor,insurance,"SecondClaimRouting");
                var manufacturing = catalog.find(actor,store.current().id(),a.iri(),UUID.randomUUID())
                        .isPresent() ? a : b;
                resolveHistoricalDuplicate(store,catalog,security,actor,manufacturing,
                        "SecondKilnReview");
            } finally { rival.close(); }
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var catalog = new EnterpriseSemanticCatalog(reopened,security);
            assertEquals(bankingRevision,catalog.find(actor,reopened.current().id(),banking.iri(),
                    UUID.randomUUID()).orElseThrow().graph());
            assertTrue(catalog.find(actor,initial,banking.iri(),UUID.randomUUID()).isEmpty());
            assertEquals(banking.iri(),catalog.preferred(actor,NS + "SecondCurrentLoanReview",UUID.randomUUID()));
            var enriched = new EnterpriseSemanticCatalog.Definition(NS,banking.localName(),banking.kind(),
                    banking.label(),banking.description(),null,null,Set.of(),Set.of("current loan principal"),Set.of());
            catalog.revise(actor,reopened.current().id(),bankingRevision,enriched,UUID.randomUUID());
            assertEquals("STALE_CANONICAL_RESOLUTION",assertThrows(IllegalStateException.class,
                    () -> catalog.preferred(actor,NS + "SecondCurrentLoanReview",UUID.randomUUID())).getMessage());
        }
    }
}
