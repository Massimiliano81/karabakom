// SPDX-License-Identifier: Apache-2.0
package org.karabakom.security;

import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.setup.ProviderPolicy;
import static org.junit.jupiter.api.Assertions.*;

/** Optional real-issuer proof. The caller supplies ephemeral tokens and a local
 * public JWKS through process environment; no credential or token is persisted. */
class KeycloakCompatibilityTest {
    @TempDir Path directory;
    @Test void realMachineAndHumanTokensCrossProductionVerifierAndLocalGrants() throws Exception {
        String machine = System.getenv("R11D_MACHINE_TOKEN");
        String consumerToken = System.getenv("R11D_CONSUMER_TOKEN");
        String human = System.getenv("R11D_HUMAN_TOKEN");
        String desktop = System.getenv("R11D_DESKTOP_TOKEN");
        String subject = System.getenv("R11D_HUMAN_SUBJECT");
        String keyFile = System.getenv("R11D_PUBLIC_JWKS");
        String issuer = System.getenv("R11D_ISSUER");
        Assumptions.assumeTrue(machine != null && consumerToken != null && human != null && desktop != null
                && subject != null && keyFile != null && issuer != null);
        assertTrue(subject.matches("[A-Za-z0-9_-]{1,128}"));
        var policy = policy(issuer,Path.of(keyFile),subject);
        var events = new ArrayList<ResourceServer.AuditEvent>();
        Files.copy(Path.of(keyFile),directory.resolve("public-keys.json"));
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml,"""
                karabakom:
                  setup: {version: 1}
                  security:
                    version: 1
                    authentication: {type: oauth2-jwt, issuer-uri: %s, audience: karabakom, principal-claim: client_id, jwks-file: public-keys.json, web-public-client-id: karabakom-studio-web, desktop-public-client-id: karabakom-studio-desktop, required-scopes: [openid]}
                    authorization:
                      providers:
                        demo: {principal: karabakom-demo-machine, enabled: true, permissions: ['registration:submit'], allowed-resource-namespaces: ['urn:fixture:native:']}
                      consumers:
                        karabakom-demo-consumer: {enabled: true, permissions: ['discovery:read'], resources: ['urn:fixture:native:x']}
                      human-operators:
                        %s: {permissions: ['registry:read','registry:validate'], resources: ['urn:fixture:native:x']}
                """.formatted(issuer,subject));
        var server = ResourceServer.open(yaml,events::add);
        server.requireVerificationKeys();
        var parsedMachine = SignedJWT.parse(machine);
        assertEquals(Set.of("alg","typ","kid"),parsedMachine.getHeader().getIncludedParams());
        assertEquals("at+jwt",parsedMachine.getHeader().getType().toString());
        assertEquals("client_credentials",parsedMachine.getJWTClaimsSet().getClaim("gty"));
        assertEquals(issuer,parsedMachine.getJWTClaimsSet().getIssuer());
        assertTrue(parsedMachine.getJWTClaimsSet().getAudience().contains("karabakom"));
        assertEquals(300,parsedMachine.getJWTClaimsSet().getExpirationTime().toInstant().getEpochSecond()
                - parsedMachine.getJWTClaimsSet().getIssueTime().toInstant().getEpochSecond());
        var verificationKey = new VerificationKeys(Path.of(keyFile))
                .resolve(parsedMachine.getHeader().getKeyID(),Clock.systemUTC().instant());
        assertTrue(parsedMachine.verify(new RSASSAVerifier(verificationKey)));
        ResourceServer.Principal machinePrincipal;
        try { machinePrincipal = server.authenticate(machine,UUID.randomUUID()); }
        catch (SecurityException invalid) { throw new AssertionError("Machine token rejected: " + events.getLast().code(),invalid); }
        assertFalse(machinePrincipal.human());
        assertEquals("karabakom-demo-machine",machinePrincipal.client());
        assertEquals("karabakom-demo-machine",machinePrincipal.subject());
        assertEquals(Optional.of("demo"),server.authorize(machinePrincipal,ResourceServer.Operation.CREATE,
                "urn:fixture:native:x",ResourceServer.Absent.CONFIRMED,UUID.randomUUID()));
        var consumerPrincipal = server.authenticate(consumerToken,UUID.randomUUID());
        assertFalse(consumerPrincipal.human());
        assertEquals("karabakom-demo-consumer",consumerPrincipal.client());
        assertEquals("karabakom-demo-consumer",consumerPrincipal.subject());
        assertEquals(Set.of("urn:fixture:native:x"),server.discoveryResources(consumerPrincipal,UUID.randomUUID()));
        assertTrue(server.provider(consumerPrincipal,ResourceServer.Operation.CREATE,UUID.randomUUID()).isEmpty());
        ResourceServer.Principal humanPrincipal;
        var parsedHuman = SignedJWT.parse(human);
        assertEquals("at+jwt",parsedHuman.getHeader().getType().toString());
        assertEquals("authorization_code",parsedHuman.getJWTClaimsSet().getClaim("gty"));
        assertEquals(issuer,parsedHuman.getJWTClaimsSet().getIssuer());
        assertTrue(parsedHuman.getJWTClaimsSet().getAudience().contains("karabakom"));
        assertEquals(300,parsedHuman.getJWTClaimsSet().getExpirationTime().toInstant().getEpochSecond()
                - parsedHuman.getJWTClaimsSet().getIssueTime().toInstant().getEpochSecond());
        assertTrue(List.of(((String)parsedHuman.getJWTClaimsSet().getClaim("scope")).split(" ")).contains("openid"));
        try { humanPrincipal = server.authenticate(human,UUID.randomUUID()); }
        catch (SecurityException invalid) { throw new AssertionError("Human token rejected: " + events.getLast().code(),invalid); }
        assertTrue(humanPrincipal.human());
        assertEquals(subject,humanPrincipal.subject());
        assertEquals("karabakom-studio-web",humanPrincipal.client());
        // A server opened from an installation requires a live local grant lookup.
        assertThrows(SecurityException.class, () -> server.govern(humanPrincipal,ResourceServer.Operation.READ,
                Set.of("urn:fixture:native:x"),UUID.randomUUID()));
        server.installHumanLookup(id -> subject.equals(id) ? Optional.of(new ResourceServer.HumanGrant(
                false,Set.of(),Set.of("registry:read","registry:validate"),Set.of("urn:fixture:native:x"),
                Set.of(),Map.of(),false,null,null,Set.of())) : Optional.empty());
        server.govern(humanPrincipal,ResourceServer.Operation.READ,Set.of("urn:fixture:native:x"),UUID.randomUUID());
        assertThrows(SecurityException.class, () -> server.govern(humanPrincipal,ResourceServer.Operation.VALIDATE,
                Set.of("urn:fixture:native:x"),UUID.randomUUID()));
        var desktopPrincipal = server.authenticate(desktop,UUID.randomUUID());
        assertTrue(desktopPrincipal.human());
        assertEquals(subject,desktopPrincipal.subject());
        assertEquals("karabakom-studio-desktop",desktopPrincipal.client());
        server.govern(desktopPrincipal,ResourceServer.Operation.READ,Set.of("urn:fixture:native:x"),UUID.randomUUID());
        var ungranted = new ResourceServer(policy(issuer,Path.of(keyFile),"some-other-subject"),Clock.systemUTC(),events::add);
        var sameHumanWithoutGrant = ungranted.authenticate(human,UUID.randomUUID());
        assertThrows(SecurityException.class, () -> ungranted.govern(sameHumanWithoutGrant,
                ResourceServer.Operation.READ,Set.of("urn:fixture:native:x"),UUID.randomUUID()));
        assertTrue(server.sameActor(humanPrincipal.issuer(),humanPrincipal.client(),humanPrincipal.subject(),
                desktopPrincipal.issuer(),desktopPrincipal.client(),desktopPrincipal.subject()));
        assertTrue(server.provider(humanPrincipal,ResourceServer.Operation.CREATE,UUID.randomUUID()).isEmpty());
        assertTrue(events.stream().anyMatch(event -> "AUTHORIZED".equals(event.code())
                && subject.equals(event.subject()) && issuer.equals(event.issuer())
                && "karabakom-studio-web".equals(event.client()) && event.operation()==ResourceServer.Operation.READ));

        int signatureStart = human.lastIndexOf('.') + 1;
        String invalidSignature = human.substring(0,signatureStart)
                + (human.charAt(signatureStart)=='A' ? 'B' : 'A') + human.substring(signatureStart+1);
        assertThrows(SecurityException.class, () -> server.authenticate(invalidSignature,UUID.randomUUID()));
        assertThrows(SecurityException.class, () -> new ResourceServer(policy("https://other.example",Path.of(keyFile),subject),
                Clock.systemUTC(),events::add).authenticate(human,UUID.randomUUID()));
        var wrongAudience = new ProviderPolicy(issuer,"another-api",0,Path.of(keyFile),policy.providers(),
                policy.operators(),policy.automatic(),policy.consumers(),policy.reviewers(),policy.webClient(),
                policy.desktopClient(),policy.requiredScopes(),policy.displayName(),policy.humanOperators(),
                policy.humanConsumers(),policy.humanReviewers());
        assertThrows(SecurityException.class, () -> new ResourceServer(wrongAudience,Clock.systemUTC(),events::add)
                .authenticate(human,UUID.randomUUID()));
        Instant expiredAt = SignedJWT.parse(human).getJWTClaimsSet().getExpirationTime().toInstant().plusSeconds(1);
        assertThrows(SecurityException.class, () -> new ResourceServer(policy,Clock.fixed(expiredAt,ZoneOffset.UTC),events::add)
                .authenticate(human,UUID.randomUUID()));
        String idToken = System.getenv("R11D_ID_TOKEN");
        if (idToken != null) assertThrows(SecurityException.class, () -> server.authenticate(idToken,UUID.randomUUID()));
    }

    private static ProviderPolicy policy(String issuer, Path jwks, String subject) {
        return new ProviderPolicy(issuer,"karabakom",0,jwks,
                Map.of("karabakom-demo-machine",new ProviderPolicy.Grant("demo",true,
                        Set.of("registration:submit"),Set.of("urn:fixture:native:"))),Map.of(),Optional.empty(),
                Map.of(),Map.of(),Optional.of("karabakom-studio-web"),Optional.of("karabakom-studio-desktop"),
                Set.of("openid"),Optional.empty(),Map.of(subject,new ProviderPolicy.Operator(
                        Set.of("registry:read"),Set.of("urn:fixture:native:x"))),Map.of(),Map.of());
    }
}
