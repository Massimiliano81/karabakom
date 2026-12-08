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
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.EnterpriseSemanticCatalog;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Step E production boundary checks for installed ontology replacements. */
class CanonicalResolutionTest {
    @TempDir Path root;
    private static final String NS = "https://example.org/resolution/";
    private static final String APPLICATION =
            "https://karabakom.org/karabakom/ontology/asset/Application";
    private static final String SOFTWARE =
            "https://karabakom.org/karabakom/ontology/asset/SoftwareSystem";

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

    private static String graph(String iri) throws Exception {
        return "urn:karabakom:enterprise:vocabulary:v-" + HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(
                        iri.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test void installedClassCanBePreferredWithoutChangingEitherDefinition() throws Exception {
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
                        noStandard: {permissions: ['registry:read','registry:declaration'], resources: ['%s']}
                      providers: {}
                """.formatted(EnterpriseSemanticCatalog.namespaceGrant(NS),
                        EnterpriseSemanticCatalog.namespaceGrant(NS)));
        var installation = new Installation(root);
        installation.apply();
        var security = ResourceServer.open(root.resolve("karabakom.yaml"));
        var steward = security.authenticate(token(key,"steward"),UUID.randomUUID());
        var noStandard = security.authenticate(token(key,"noStandard"),UUID.randomUUID());
        var meaning = new EnterpriseSemanticCatalog.ResolutionMeaning(
                "Identify a software system with an application purpose.",
                "Select the same application meaning for future associations.",
                "Enterprise software asset interpretation in the installed catalog.",
                "The identity denotes an application rather than a service or agent.",
                "The installed definition and enterprise definition specify the same application meaning.");
        String sourceGraph;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var catalog = new EnterpriseSemanticCatalog(store,security);
            var base = store.current();
            var source = new EnterpriseSemanticCatalog.Definition(NS,"EnterpriseApplication",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"application",
                    "Software system with an identifiable functional purpose.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,SOFTWARE);
            sourceGraph = graph(source.iri());
            var model = ModelFactory.createDefaultModel();
            try {
                var subject = model.createResource(source.iri());
                subject.addProperty(RDF.type,OWL.Class);
                subject.addProperty(RDFS.label,model.createLiteral(source.label(),"en"));
                subject.addProperty(RDFS.comment,model.createLiteral(source.description(),"en"));
                subject.addProperty(RDFS.subClassOf,model.createResource(SOFTWARE));
                var active = new TreeSet<>(base.active());
                active.add(sourceGraph);
                store.commit(base.id(),Map.of(sourceGraph,model),active,base.references());
            } finally { model.close(); }
            String historicalGraph = "urn:karabakom:enterprise:assertions:historical-resolution-reference";
            var historical = ModelFactory.createDefaultModel();
            try {
                historical.createResource("urn:test:historical-reference")
                        .addProperty(RDFS.seeAlso,historical.createResource(source.iri()));
                var previous = store.current();
                var active = new TreeSet<>(previous.active());
                active.add(historicalGraph);
                store.commit(previous.id(),Map.of(historicalGraph,historical),active,previous.references());
                previous = store.current();
                active.remove(historicalGraph);
                var pins = new TreeSet<>(previous.references());
                pins.add(historicalGraph);
                store.commit(previous.id(),Map.of(),active,pins);
            } finally { historical.close(); }
            var expected = store.current().id();
            var target = catalog.findInstalled(steward,expected,APPLICATION,UUID.randomUUID()).orElseThrow();
            var compared = new EnglishCatalogAssessment().assess(store,steward,security,expected,
                    source,UUID.randomUUID());
            var candidate = compared.comparisons().getFirst().candidates().stream()
                    .filter(item -> item.iri().equals(APPLICATION)).findFirst().orElseThrow();
            var support = candidate.evidence().stream().filter(e -> "POSITIVE_EVIDENCE".equals(e.status()))
                    .map(org.karabakom.registry.CatalogSemanticAssessment.Evidence::code)
                    .collect(java.util.stream.Collectors.toSet());
            var failureCorrelation = UUID.randomUUID();
            assertEquals("EVIDENCE_WRITE_FAILED",assertThrows(IllegalStateException.class,
                    () -> store.governedDecision(expected,failureCorrelation,"injected-resolution-evidence",
                            () -> store.advanceCanonicalResolution(expected,() -> {}),
                            ignored -> { throw new IllegalStateException("EVIDENCE_WRITE_FAILED"); },
                            () -> {})).getMessage());
            assertEquals(expected,store.current().id());
            assertTrue(store.stewardDecisions(failureCorrelation).isEmpty());
            assertThrows(SecurityException.class, () -> catalog.resolveCanonical(noStandard,expected,
                    source,sourceGraph,APPLICATION,target.graph(),support,meaning,UUID.randomUUID()));
            var wrongKind = new EnterpriseSemanticCatalog.Definition(NS,"EnterpriseApplication",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"application",source.description(),null,null);
            assertEquals("SEMANTIC_KIND_MISMATCH",assertThrows(IllegalStateException.class,
                    () -> catalog.resolveCanonical(steward,expected,wrongKind,sourceGraph,APPLICATION,
                            target.graph(),support,meaning,UUID.randomUUID())).getMessage());
            var resolved = catalog.resolveCanonical(steward,expected,source,sourceGraph,APPLICATION,
                    target.graph(),support,meaning,UUID.randomUUID());
            assertEquals(APPLICATION,catalog.preferred(steward,source.iri(),UUID.randomUUID()));
            assertEquals(sourceGraph,catalog.find(steward,resolved.commit().snapshot().id(),source.iri(),
                    UUID.randomUUID()).orElseThrow().graph());
            assertEquals(target.graph(),catalog.findInstalled(steward,resolved.commit().snapshot().id(),
                    APPLICATION,UUID.randomUUID()).orElseThrow().graph());
            assertTrue(store.canonicalImpact(source.iri()).references().stream().anyMatch(item ->
                    item.graph().equals(historicalGraph) && !item.active()));
            var incompatible = new EnterpriseSemanticCatalog.Definition(NS,"ApplicationOutcome",
                    EnterpriseSemanticCatalog.Kind.CAPABILITY,"application",source.description(),null,null);
            String incompatibleGraph = graph(incompatible.iri());
            var capabilityPacket = ModelFactory.createDefaultModel();
            try {
                var subject = capabilityPacket.createResource(incompatible.iri());
                subject.addProperty(RDF.type,capabilityPacket.createResource(
                        "https://karabakom.org/karabakom/ontology/capability/Capability"));
                subject.addProperty(RDFS.label,capabilityPacket.createLiteral(incompatible.label(),"en"));
                subject.addProperty(RDFS.comment,capabilityPacket.createLiteral(incompatible.description(),"en"));
                var active = new TreeSet<>(store.current().active());
                active.add(incompatibleGraph);
                store.commit(store.current().id(),Map.of(incompatibleGraph,capabilityPacket),active,
                        store.current().references());
            } finally { capabilityPacket.close(); }
            var beforeDenial = store.current().id();
            assertEquals("SEMANTIC_KIND_MISMATCH",assertThrows(IllegalStateException.class,
                    () -> catalog.resolveCanonical(steward,beforeDenial,incompatible,incompatibleGraph,
                            APPLICATION,target.graph(),support,meaning,UUID.randomUUID())).getMessage());
            assertEquals(beforeDenial,store.current().id());
            assertEquals(1,store.canonicalResolutions().size());
            var different = new EnterpriseSemanticCatalog.Definition(NS,"FormallyDifferentApplication",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"application",source.description(),null,null);
            String differentGraph = graph(different.iri());
            var differentPacket = ModelFactory.createDefaultModel();
            try {
                var subject = differentPacket.createResource(different.iri());
                subject.addProperty(RDF.type,OWL.Class);
                subject.addProperty(RDFS.label,differentPacket.createLiteral(different.label(),"en"));
                subject.addProperty(RDFS.comment,differentPacket.createLiteral(different.description(),"en"));
                var active = new TreeSet<>(store.current().active());
                active.add(differentGraph);
                store.commit(store.current().id(),Map.of(differentGraph,differentPacket),active,
                        store.current().references());
            } finally { differentPacket.close(); }
            var beforeFormalDenial = store.current().id();
            assertEquals("FORMAL_STRUCTURE_MISMATCH",assertThrows(IllegalStateException.class,
                    () -> catalog.resolveCanonical(steward,beforeFormalDenial,different,differentGraph,
                            APPLICATION,target.graph(),support,meaning,UUID.randomUUID())).getMessage());
            assertEquals(beforeFormalDenial,store.current().id());
            var distinct = new EnterpriseSemanticCatalog.Definition(NS,"InsuranceApplicationMeaning",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"application",
                    "Route a regional insurance claim to a qualified claims adjuster.",
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,SOFTWARE);
            String distinctGraph = graph(distinct.iri());
            var distinctPacket = ModelFactory.createDefaultModel();
            try {
                var subject = distinctPacket.createResource(distinct.iri());
                subject.addProperty(RDF.type,OWL.Class);
                subject.addProperty(RDFS.label,distinctPacket.createLiteral(distinct.label(),"en"));
                subject.addProperty(RDFS.comment,distinctPacket.createLiteral(distinct.description(),"en"));
                subject.addProperty(RDFS.subClassOf,distinctPacket.createResource(SOFTWARE));
                var active = new TreeSet<>(store.current().active());
                active.add(distinctGraph);
                store.commit(store.current().id(),Map.of(distinctGraph,distinctPacket),active,
                        store.current().references());
            } finally { distinctPacket.close(); }
            var beforeDistinctDenial = store.current().id();
            assertThrows(IllegalStateException.class, () -> catalog.resolveCanonical(steward,
                    beforeDistinctDenial,distinct,distinctGraph,APPLICATION,target.graph(),support,meaning,
                    UUID.randomUUID()));
            assertEquals(beforeDistinctDenial,store.current().id());
            var ambiguous = new EnterpriseSemanticCatalog.Definition(NS,"AmbiguousApplication",
                    EnterpriseSemanticCatalog.Kind.OWL_CLASS,"application",source.description(),
                    EnterpriseSemanticCatalog.Relation.SUBCLASS,SOFTWARE);
            String ambiguousGraph = graph(ambiguous.iri());
            var ambiguousPacket = ModelFactory.createDefaultModel();
            try {
                var subject = ambiguousPacket.createResource(ambiguous.iri());
                subject.addProperty(RDF.type,OWL.Class);
                subject.addProperty(RDFS.label,ambiguousPacket.createLiteral(ambiguous.label(),"en"));
                subject.addProperty(RDFS.comment,ambiguousPacket.createLiteral(ambiguous.description(),"en"));
                subject.addProperty(RDFS.subClassOf,ambiguousPacket.createResource(SOFTWARE));
                var active = new TreeSet<>(store.current().active());
                active.add(ambiguousGraph);
                store.commit(store.current().id(),Map.of(ambiguousGraph,ambiguousPacket),active,
                        store.current().references());
            } finally { ambiguousPacket.close(); }
            var beforeAmbiguousDenial = store.current().id();
            assertEquals("AMBIGUOUS_SEMANTIC_EVIDENCE",assertThrows(IllegalStateException.class,
                    () -> catalog.resolveCanonical(steward,beforeAmbiguousDenial,ambiguous,
                            ambiguousGraph,APPLICATION,target.graph(),support,meaning,UUID.randomUUID()))
                    .getMessage());
            assertEquals(beforeAmbiguousDenial,store.current().id());
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(APPLICATION,new EnterpriseSemanticCatalog(reopened,security)
                    .preferred(steward,NS + "EnterpriseApplication",UUID.randomUUID()));
            assertEquals(1,reopened.canonicalResolutions().size());
        }
    }
}
