// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises independent catalog approval against an actual store and signed human identities. */
class RelatedDistinctApprovalTest {
    @TempDir Path root;
    private static final String NS = "https://example.org/banking/";

    private static String token(RSAKey key, String subject, String scopes) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject(subject).claim("client_id", "studio-web").claim("azp", "studio-web")
                        .claim("gty", "authorization_code").claim("scope", scopes)
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static EnterpriseSemanticCatalog.Adjudication distinct(UUID head,
            EnterpriseSemanticCatalog.Definition definition, String candidate, String revision) {
        return new EnterpriseSemanticCatalog.Adjudication(
                EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_RELATED_DISTINCT,
                candidate, revision, Set.of("RELATED_DESCRIPTION"),
                "A month-end observation has a distinct temporal meaning from the current balance.",
                new EnterpriseSemanticCatalog.NoveltyEvidence(head, definition,
                        "Represent a closed month-end account balance.",
                        "Retain the amount observed at the prior month close.",
                        "Banking account balance reporting across observation periods.",
                        "Current balances change with postings; a closed month-end amount does not.",
                        Set.of(), Set.of(), Set.of("Closed month-end")));
    }

    @Test void relatedDistinctRequiresFreshIndependentHumanApproval() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(root.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        String grant = EnterpriseSemanticCatalog.namespaceGrant(NS);
        String additionalGrant = EnterpriseSemanticCatalog.namespaceGrant("urn:fixture:insurance:");
        Files.writeString(root.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json, web-public-client-id: studio-web, required-scopes: [openid]}
                    authorization:
                      human-operators:
                        steward: {permissions: ['registry:read','registry:declaration','registry:approve'], resources: ['%s']}
                        approver: {permissions: ['registry:read','registry:declaration','registry:approve'], resources: ['%s']}
                        reader: {permissions: ['registry:read'], resources: ['%s']}
                      providers: {}
                """.formatted(grant, grant+"', '"+additionalGrant, grant));
        var installation = new Installation(root);
        installation.apply();
        var security = ResourceServer.open(root.resolve("karabakom.yaml"));
        security.installHumanLookup(subject -> java.util.Optional.of(new ResourceServer.HumanGrant(
                false, Set.of(), subject.equals("reader") ? Set.of("registry:read")
                        : Set.of("registry:read", "registry:declaration", "registry:approve"),
                subject.equals("approver") ? Set.of(grant,additionalGrant) : Set.of(grant),
                Set.of(), java.util.Map.of(), false, null, null, Set.of())));
        var request = UUID.randomUUID();
        var steward = security.authenticate(token(key, "steward",
                "openid registry:read registry:declaration registry:approve"), request);
        var approver = security.authenticate(token(key, "approver",
                "openid registry:read registry:declaration registry:approve"), request);
        var reader = security.authenticate(token(key, "reader", "openid registry:read"), request);
        var current = new EnterpriseSemanticCatalog.Definition(NS, "CurrentBalance",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Banking account balance",
                "The account balance calculated from transactions posted at the present time.", null, null);
        var historical = new EnterpriseSemanticCatalog.Definition(NS, "MonthEndBalance",
                EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Banking account balance",
                "The account balance captured at a closed month-end observation.", null, null);
        var revision = new AtomicReference<String>();
        var evidenceChanged = new AtomicBoolean();
        CatalogSemanticAssessment assessment = (store, actor, authority, head, definition, correlation) -> {
            if (!definition.equals(historical)) return new CatalogSemanticAssessment.Result(head, definition,
                    actor, CatalogSemanticAssessment.Outcome.UNMATCHED,
                    actor.subject().equals("approver") ? Set.of(grant,additionalGrant) : Set.of(grant),
                    List.of(new CatalogSemanticAssessment.Comparison(definition.label(), "NO_MATCH", "",
                            List.of(), List.of(), List.of(), 0, 0, false)), 1, true, "");
            var candidate = new CatalogSemanticAssessment.Candidate(current.iri(), revision.get(), head,
                    current.kind().name(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    current.label(), current.description(), evidenceChanged.get() ? 84 : 85,
                    List.of(new CatalogSemanticAssessment.Evidence("RELATED_DESCRIPTION", "description", "related",
                            25, "DESCRIPTION", "POSITIVE_EVIDENCE", "catalog")));
            return new CatalogSemanticAssessment.Result(head, definition, actor,
                    CatalogSemanticAssessment.Outcome.COMPETING,
                    actor.subject().equals("approver") ? Set.of(grant,additionalGrant) : Set.of(grant),
                    List.of(new CatalogSemanticAssessment.Comparison(definition.label(), "STRONG_EVIDENCE", "",
                            List.of(candidate), List.of(), List.of(candidate), 0, 0, false)), 1, true, "");
        };
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store, security, assessment);
            var base = store.current().id();
            var created = catalog.resolve(steward, base, current,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                            null, null, Set.of(), "The current balance is a distinct banking observation.",
                            new EnterpriseSemanticCatalog.NoveltyEvidence(base, current,
                                    "Represent the current account balance.", "Show the presently posted amount.",
                                    "Current banking transaction reporting.",
                                    "This meaning describes only the current posted balance.",
                                    Set.of(), Set.of(), Set.of())), null, UUID.randomUUID());
            var head = created.snapshot();
            revision.set(created.graph());
            var proposalId = UUID.randomUUID();
            var proposal = catalog.resolve(steward, head, historical,
                    distinct(head, historical, current.iri(), revision.get()), null, proposalId);
            assertNull(proposal.commit());
            assertEquals(head, store.current().id());
            assertTrue(catalog.find(steward, head, historical.iri(), request).isEmpty());
            assertThrows(SecurityException.class, () -> catalog.approveRelatedDistinct(steward, NS, head,
                    proposalId, UUID.randomUUID()));
            assertThrows(SecurityException.class, () -> catalog.approveRelatedDistinct(reader, NS, head,
                    proposalId, UUID.randomUUID()));
            var concurrent = new EnterpriseSemanticCatalog.Definition(NS, "InsuranceReserve",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Insurance claim reserve",
                    "An insurer's estimate of funds reserved for a reported claim.", null, null);
            var changed = catalog.resolve(steward, head, concurrent,
                    new EnterpriseSemanticCatalog.Adjudication(
                            EnterpriseSemanticCatalog.MeaningDecision.ESTABLISHED_NEW_MEANING,
                            null, null, Set.of(), "The claim reserve is a distinct insurance accounting meaning.",
                            new EnterpriseSemanticCatalog.NoveltyEvidence(head, concurrent,
                                    "Represent a reserve for an insurance claim.",
                                    "Track the amount allocated to a reported claim.",
                                    "Insurance claim reserve accounting context.",
                                    "This describes a claim estimate rather than a banking account balance.",
                                    Set.of(), Set.of(), Set.of())), null, UUID.randomUUID());
            var currentHead = changed.snapshot();
            assertThrows(IllegalStateException.class, () -> catalog.approveRelatedDistinct(approver, NS, head,
                    proposalId, UUID.randomUUID()));
            var currentProposal = UUID.randomUUID();
            assertNull(catalog.resolve(steward, currentHead, historical,
                    distinct(currentHead, historical, current.iri(), revision.get()),
                    null, currentProposal).commit());
            evidenceChanged.set(true);
            assertEquals("STALE_SEMANTIC_ASSESSMENT", assertThrows(IllegalStateException.class,
                    () -> catalog.approveRelatedDistinct(approver, NS, currentHead,
                            currentProposal, UUID.randomUUID())).getMessage());
            evidenceChanged.set(false);
            var approved = catalog.approveRelatedDistinct(approver, NS, currentHead,
                    currentProposal, UUID.randomUUID());
            assertNotNull(approved.commit());
            assertNotEquals(currentHead, approved.snapshot());
            assertTrue(catalog.find(steward, approved.snapshot(), historical.iri(), request).isPresent());
            assertEquals(current.iri(), catalog.find(steward, approved.snapshot(), current.iri(), request)
                    .orElseThrow().iri());
            assertThrows(IllegalStateException.class, () -> catalog.approveRelatedDistinct(approver, NS, head,
                    proposalId, UUID.randomUUID()));
        }
    }
}
