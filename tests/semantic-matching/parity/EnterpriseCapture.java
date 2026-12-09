// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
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
import org.junit.jupiter.api.Test;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Captures actual authorized catalog decisions for isolated parity execution. */
class EnterpriseCaptureTest {
    private static final String NS = "https://example.org/admission/";

    private static String token(RSAKey key, String client) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject(client).claim("client_id", client).claim("gty", "client_credentials")
                        .claim("scope", "registry:read registry:declaration")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String description(int length) {
        String lead = "Governed account application records an active customer balance aB ";
        return lead + "aB".repeat((length - lead.length()) / 2)
                + ((length - lead.length()) % 2 == 0 ? "" : "a");
    }

    @Test void capture() throws Exception {
        var root = Files.createTempDirectory("ar2-enterprise-");
        try {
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
                            no-standard: {permissions: ['registry:read','registry:declaration'], resources: ['%s']}
                          providers: {}
                    """.formatted(EnterpriseSemanticCatalog.namespaceGrant(NS),
                    EnterpriseSemanticCatalog.namespaceGrant(NS)));
            var installation = new Installation(root);
            installation.apply();
            var security = ResourceServer.open(root.resolve("karabakom.yaml"));
            var correlation = UUID.randomUUID();
            var steward = security.authenticate(token(key, "steward"), correlation);
            var noStandard = security.authenticate(token(key, "no-standard"), correlation);
            var output = new JsonArray();
            var gson = new Gson();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                var snapshot = store.current().id();
                var assessment = new EnglishCatalogAssessment();
                for (var kind : List.of(EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                        EnterpriseSemanticCatalog.Kind.SKOS_CONCEPT,
                        EnterpriseSemanticCatalog.Kind.CAPABILITY)) {
                    for (int length : List.of(511, 512, 513, 1024)) {
                        var definition = new EnterpriseSemanticCatalog.Definition(NS,
                                "AccountApplication", kind, "Customer account application",
                                description(length), null, null);
                        var result = assessment.assess(store, steward, security, snapshot,
                                definition, correlation);
                        if (!snapshot.equals(result.snapshot()))
                            throw new AssertionError("Assessment lost the local snapshot");
                        var row = new JsonObject();
                        row.addProperty("id", kind + "-" + length);
                        row.addProperty("localSnapshot", snapshot.toString());
                        row.add("assessment", gson.toJsonTree(result));
                        output.add(row);
                    }
                }
                var denied = new EnterpriseSemanticCatalog.Definition(NS, "DeniedAccount",
                        EnterpriseSemanticCatalog.Kind.OWL_CLASS, "Denied account",
                        "Account restricted by the missing standard vocabulary grant.", null, null);
                try {
                    assessment.assess(store, noStandard, security, snapshot, denied, correlation);
                    throw new AssertionError("Missing standard-read authorization was accepted");
                } catch (SecurityException expected) {
                    var row = new JsonObject();
                    row.addProperty("id", "missing-standard-read");
                    row.addProperty("outcome", "DENIED");
                    row.addProperty("localSnapshot", store.current().id().toString());
                    output.add(row);
                }
                var unavailable = new EnterpriseSemanticCatalog.Definition(NS,
                        "UnboundAccount", EnterpriseSemanticCatalog.Kind.OWL_CLASS,
                        "Unbound account", "An account with an unavailable formal parent.",
                        EnterpriseSemanticCatalog.Relation.SUBCLASS, NS + "MissingParent");
                var unavailableResult = assessment.assess(store, steward, security, snapshot,
                        unavailable, correlation);
                var unavailableRow = new JsonObject();
                unavailableRow.addProperty("id", "unavailable-relationship-target");
                unavailableRow.addProperty("localSnapshot", snapshot.toString());
                unavailableRow.add("assessment", gson.toJsonTree(unavailableResult));
                output.add(unavailableRow);
                try {
                    assessment.assess(store, steward, security, UUID.randomUUID(), denied, correlation);
                    throw new AssertionError("Stale expected snapshot was accepted");
                } catch (IllegalStateException expected) {
                    if (!"STALE_SNAPSHOT".equals(expected.getMessage())) throw expected;
                    var row = new JsonObject();
                    row.addProperty("id", "stale-expected-snapshot");
                    row.addProperty("outcome", expected.getMessage());
                    row.addProperty("localSnapshot", store.current().id().toString());
                    output.add(row);
                }
                if (!snapshot.equals(store.current().id()))
                    throw new AssertionError("Assessment changed catalog state");
            }
            Files.writeString(Path.of(System.getProperty("parity.output")), gson.toJson(output));
        } finally {
            try (var paths = Files.walk(root)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }
    }
}
