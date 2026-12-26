// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JOSEObjectType;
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
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.persistence.HumanUser;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ApplicationRole;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import org.karabakom.setup.ProviderPolicy;
import static org.junit.jupiter.api.Assertions.*;

/** Proves live authorization against the same embedded store owner used by Server. */
class HumanAuthorizationIntegrationTest {
    @TempDir Path directory;

    @Test void studioReadRolesStaySeparateFromDiscoveryAndAdministration() {
        for (var role : ApplicationRole.values()) {
            assertTrue(role.permissions().contains("concepts:read"), role.name());
            assertEquals(role != ApplicationRole.SEMANTIC_CONSUMER,
                    role.permissions().contains("statistics:read"), role.name());
        }
        assertEquals(Set.of("concepts:read", "statistics:read"), ApplicationRole.AUDITOR.permissions());
    }

    @Test void existingVerifiedSessionUsesCurrentPersistentAssignment() throws Exception {
        var key = new RSAKeyGenerator(2048).keyID("human-test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("keys.json"), new JWKSet(key.toPublicJWK()).toString());
        Files.writeString(directory.resolve("karabakom.yaml"), """
                karabakom:
                  setup: {version: 1}
                  persistence: {version: 1, type: tdb2, directory: db}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: https://issuer.example, audience: test, principal-claim: client_id, jwks-file: keys.json, web-public-client-id: studio-web, required-scopes: [openid]}
                    authorization:
                      providers: {}
                """);
        var installation = new Installation(directory);
        installation.apply();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var policy = ProviderPolicy.require(directory.resolve("karabakom.yaml"));
            assertEquals(0, store.migrateHumanGrants(policy));
            var security = ResourceServer.open(directory.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            security.installAdministratorSessions(session -> session.equals("live"),Set.of());
            var administrator = security.authenticateAdministrator("live",UUID.randomUUID());
            var caller = security.authenticate(token(key, " concepts:read statistics:read"), UUID.randomUUID());
            var limited = security.authenticate(token(key, ""), UUID.randomUUID());
            assertTrue(security.effectiveHumanPermissions(administrator).contains("statistics:read"));
            var now = Instant.now();
            var pending = store.registerHuman(caller.issuer(), caller.subject(), null, null, now);
            assertEquals("PENDING", pending.state());
            assertTrue(security.effectiveHumanPermissions(caller).isEmpty());
            assertThrows(SecurityException.class, () -> security.govern(caller,
                    ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID()));
            var active = replace(pending, Set.of("REGISTRY_OPERATOR", "SEMANTIC_CONSUMER"), false, 1);
            store.updateHuman(active, 0);
            security.govern(caller, ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID());
            assertEquals(Set.of("urn:test:asset"), security.discoveryResources(caller, UUID.randomUUID()));
            security.govern(caller, ResourceServer.Operation.READ, Set.of("urn:test:other"), UUID.randomUUID());
            assertTrue(security.effectiveHumanPermissions(caller).containsAll(Set.of("registry:read", "statistics:read", "concepts:read")));
            assertFalse(security.effectiveHumanPermissions(limited).contains("statistics:read"));
            assertFalse(security.permitsConsumer(limited, "concepts:read"));
            assertThrows(SecurityException.class, () -> security.govern(caller,
                    ResourceServer.Operation.VALIDATE, Set.of("urn:test:other"), UUID.randomUUID()));
            var scope = new ProviderPolicy.Jurisdiction("urn:test:mapping", "urn:test:revision", "owner",
                    "urn:test:source", "urn:test:target", "absent", "absent", "urn:test:context", "urn:test:policy");
            var steward = new HumanUser(active.id(), active.issuer(), active.subject(), null, null, false,
                    Set.of("SEMANTIC_STEWARD", "SEMANTIC_REVIEWER", "SEMANTIC_CONSUMER"), Set.of(),
                    active.registryResources(), active.discoveryResources(), active.reviewRevisions(), false,
                    null, null, Set.of(), active.registeredAt(), active.lastLoginAt(), Instant.now(), "admin", 2,
                    new HumanUser.ManagedJurisdiction(Set.of(), Set.of("urn:test:asset"),
                            Map.of(scope.revision(), scope), false, null, null, Set.of()));
            store.updateHuman(steward, 1);
            assertEquals(scope,security.administratorReviewScope(administrator,"mapping:review:approve",
                    scope.revision(),UUID.randomUUID()));
            assertTrue(security.eligibleReviewer(administrator.issuer(),administrator.client(),administrator.subject(),
                    "mapping:review:approve",scope,caller.issuer(),caller.client(),caller.subject()));
            assertTrue(security.eligibleAuthorityIssuer(caller.issuer(), caller.client(), caller.subject(),
                    Set.of("urn:test:asset")));
            assertTrue(security.eligibleReviewer(caller.issuer(), caller.client(), caller.subject(),
                    "mapping:review:approve", scope, caller.issuer(), caller.client(), "proposer"));
            assertFalse(security.eligibleReviewer(caller.issuer(), caller.client(), caller.subject(),
                    "mapping:review:approve", scope, caller.issuer(), caller.client(), caller.subject()));
            var revoked = replace(steward, Set.of("SEMANTIC_CONSUMER"), false, 3);
            store.updateHuman(revoked, 2);
            assertFalse(security.effectiveHumanPermissions(caller).contains("statistics:read"));
            assertTrue(security.permitsConsumer(caller, "concepts:read"));
            assertEquals("MAPPING_POLICY_BINDING_MISSING", assertThrows(SecurityException.class,
                    () -> security.administratorReviewScope(administrator,"mapping:review:approve",
                            scope.revision(),UUID.randomUUID())).getMessage());
            assertFalse(security.eligibleReviewer(administrator.issuer(),administrator.client(),administrator.subject(),
                    "mapping:review:approve",scope,caller.issuer(),caller.client(),caller.subject()));
            assertFalse(security.eligibleAuthorityIssuer(caller.issuer(), caller.client(), caller.subject(),
                    Set.of("urn:test:asset")));
            assertFalse(security.eligibleReviewer(caller.issuer(), caller.client(), caller.subject(),
                    "mapping:review:approve", scope, caller.issuer(), caller.client(), "proposer"));
            assertThrows(SecurityException.class, () -> security.govern(caller,
                    ResourceServer.Operation.READ, Set.of("urn:test:asset"), UUID.randomUUID()));
            var disabled = replace(revoked, revoked.roles(), true, 4);
            store.updateHuman(disabled, 3);
            assertTrue(security.effectiveHumanPermissions(caller).isEmpty());
            assertFalse(security.permitsConsumer(caller, "concepts:read"));
            var auditor = new HumanUser(active.id(), active.issuer(), active.subject(), null, null, false,
                    Set.of("AUDITOR"), Set.of(), Set.of(), Set.of(), Map.of(), false, null, null, Set.of(),
                    active.registeredAt(), active.lastLoginAt(), Instant.now(), "admin", 5);
            store.updateHuman(auditor, 4);
            assertEquals(Set.of("concepts:read","statistics:read"), security.effectiveHumanPermissions(caller));
            assertTrue(security.permitsConsumer(caller, "concepts:read"));
            assertFalse(caller.administrator());
            assertThrows(SecurityException.class, () -> security.discoveryResources(caller, UUID.randomUUID()));
        }
    }

    private static HumanUser replace(HumanUser old, Set<String> roles, boolean disabled, long version) {
        return new HumanUser(old.id(), old.issuer(), old.subject(), null, null, disabled, roles, Set.of(),
                Set.of(), Set.of(), Map.of(), false,
                null, null, Set.of(), old.registeredAt(), old.lastLoginAt(), Instant.now(), "admin", version,
                new HumanUser.ManagedJurisdiction(Set.of(), Set.of("urn:test:asset"),
                        Map.of(), false, null, null, Set.of()));
    }

    private static String token(RSAKey key, String extra) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://issuer.example").audience("test")
                        .subject("person-one").claim("client_id", "studio-web").claim("azp", "studio-web")
                        .claim("gty", "authorization_code")
                        .claim("scope", "openid registry:read discovery:read" + extra)
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
