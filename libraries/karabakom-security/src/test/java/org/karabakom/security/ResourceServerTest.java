// SPDX-License-Identifier: Apache-2.0
package org.karabakom.security;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.setup.ProviderPolicy;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.security.ResourceServer.Operation.*;

/** Exercises real JWS verification with ephemeral process-local keys. The clock
 * and temporary installation isolate expiry, refresh and policy activation from
 * wall time and network availability. Each case starts with a fresh verifier. */
class ResourceServerTest {
    static final Instant START = Instant.ofEpochSecond(1800000000);
    static final String ISSUER = "https://identity.example.org/machines";
    static final String ID = "urn:fixture:native:x";
    static final UUID REQUEST = UUID.randomUUID();
    static RSAKey first, next;
    @TempDir Path temp;
    Path yaml, keys;
    String config;
    ResourceServer server;
    Instant now = START;
    List<ResourceServer.AuditEvent> events = new ArrayList<>();
    static RSAKey generate(String kid) throws Exception {
        return new RSAKeyGenerator(2048).keyID(kid).algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
    }
    @BeforeAll static void credentials() throws Exception { first = generate("first"); next = generate("next"); }

    @BeforeEach void setup() throws Exception {
        config = Files.readString(Path.of("../../config/security.example.yaml")).replace("\r\n", "\n");
        yaml = temp.resolve("karabakom.yaml");
        keys = temp.resolve("public-keys.json");
        Files.writeString(yaml, config);
        publish(first);
        server = restart();
    }

    ResourceServer restart() throws Exception {
        return new ResourceServer(ProviderPolicy.require(yaml), new Clock() {
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
            public Instant instant() { return now; }
        }, events::add);
    }

    void publish(RSAKey key) throws Exception { Files.writeString(keys, new JWKSet(key.toPublicJWK()).toString()); }
    Map<String,Object> claims() {
        return new HashMap<>(Map.of("iss",ISSUER,"aud","karabakom","sub","machine","gty","client_credentials",
                "client_id","native-client","exp",START.getEpochSecond()+300,"iat",START.getEpochSecond(),
                "scope","registration:submit registration:read"));
    }

    String sign(RSAKey key, Map<String,Object> claims, JWSHeader header) throws Exception {
        var jws = new JWSObject(header, new Payload(claims));
        jws.sign(new RSASSASigner(key));
        return jws.serialize();
    }
    JWSHeader.Builder header(RSAKey key) {
        return new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID());
    }
    String token(RSAKey key, Map<String,Object> claims) throws Exception { return sign(key, claims, header(key).build()); }
    ResourceServer.Principal authenticate() throws Exception { return server.authenticate(token(first,claims()),REQUEST); }
    void rejected(String jwt) { assertThrows(SecurityException.class, () -> server.authenticate(jwt, REQUEST)); }

    @Test void installationAdministratorIsSessionBoundAndDistinctFromMachineAndOidc() throws Exception {
        var live = new java.util.concurrent.atomic.AtomicBoolean(true);
        server.installAdministratorSessions(secret -> secret.equals("verified-session") && live.get(),
                Set.of(ID,"urn:fixture:other:resource"));
        assertThrows(SecurityException.class, () -> server.authenticateAdministrator("forged", REQUEST));
        var admin = server.authenticateAdministrator("verified-session", REQUEST);
        assertTrue(admin.administrator());
        assertTrue(admin.human());
        assertEquals("urn:karabakom:installation", admin.issuer());
        assertEquals("local-administrator", admin.subject());
        assertTrue(admin.scopes().isEmpty());
        server.govern(admin, READ, Set.of(ID), REQUEST);
        assertEquals(Set.of(ID,"urn:fixture:other:resource"), server.discoveryResources(admin, REQUEST));
        assertTrue(server.sameActor(admin.issuer(), admin.client(), admin.subject(),
                admin.issuer(), admin.client(), admin.subject()));
        assertFalse(server.sameActor(admin.issuer(), admin.client(), admin.subject(),
                ISSUER, "studio-web", admin.subject()));
        assertTrue(server.provider(admin, CREATE, REQUEST).isEmpty());
        var machine = authenticate();
        assertThrows(SecurityException.class, () -> server.govern(machine, READ, Set.of(ID), REQUEST));
        live.set(false);
        assertFalse(admin.administrator());
        assertThrows(SecurityException.class, () -> server.govern(admin, READ, Set.of(ID), REQUEST));
        assertThrows(SecurityException.class, () -> server.discoveryResources(admin, REQUEST));
    }

    @Test void concurrentAdministratorSessionInvalidationDeniesTheNextResourceDecision() throws Exception {
        var live = new java.util.concurrent.atomic.AtomicBoolean(true);
        var entered = new java.util.concurrent.CountDownLatch(1);
        var resume = new java.util.concurrent.CountDownLatch(1);
        var checks = new java.util.concurrent.atomic.AtomicInteger();
        server.installAdministratorSessions(secret -> {
            if (!secret.equals("verified-session")) return false;
            if (checks.incrementAndGet() == 2) {
                entered.countDown();
                try { resume.await(); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return false; }
            }
            return live.get();
        }, Set.of(ID));
        var admin = server.authenticateAdministrator("verified-session", REQUEST);
        try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var decision = pool.submit(() -> assertThrows(SecurityException.class,
                    () -> server.govern(admin, READ, Set.of(ID), REQUEST)));
            try {
                assertTrue(entered.await(5, java.util.concurrent.TimeUnit.SECONDS));
                live.set(false);
            } finally { resume.countDown(); }
            assertEquals("RESOURCE_DENIED", decision.get(5, java.util.concurrent.TimeUnit.SECONDS).getMessage());
        }
        assertEquals("RESOURCE_DENIED", events.getLast().code());
    }

    @Test void administratorProjectionBatchRevalidatesAndAuditsEachResource() throws Exception {
        var live = new java.util.concurrent.atomic.AtomicBoolean(true);
        server.installAdministratorSessions(secret -> secret.equals("verified-session") && live.get(),Set.of(ID));
        var admin = server.authenticateAdministrator("verified-session",REQUEST);
        server.govern(admin,READ,Set.of(),REQUEST);
        server.governAdministratorProjection(admin,READ,List.of(Set.of(ID),Set.of("urn:fixture:other")),REQUEST);
        assertEquals("AUTHORIZED",events.getLast().code());
        live.set(false);
        assertThrows(SecurityException.class,() -> server.governAdministratorProjection(admin,READ,
                List.of(Set.of(ID)),REQUEST));
        assertEquals("RESOURCE_DENIED",events.getLast().code());
    }

    @ParameterizedTest @ValueSource(strings={"iss","aud","iat","exp","client_id","sub","gty"})
    void mandatory(String name) throws Exception {
        var c = claims(); c.remove(name); rejected(token(first,c));
    }

    @Test void interactiveReviewerRequiresDistinctVerifiedSubjectAndAuthorizedClient() throws Exception {
        assertThrows(SecurityException.class, () -> server.applicationPublisher());
        var c = claims();
        c.put("gty","authorization_code");
        c.put("sub","reviewer-one");
        c.put("azp","native-client");
        var reviewer = server.authenticate(token(first,c),REQUEST);
        assertTrue(reviewer.human());
        assertEquals("reviewer-one",reviewer.subject());
        c.put("azp","other-client");
        rejected(token(first,c));
        c.put("azp","native-client");
        c.put("sub","native-client");
        rejected(token(first,c));
        c.put("sub","reviewer-one");
        c.remove("azp");
        rejected(token(first,c));
        assertFalse(authenticate().human());
    }

    @ParameterizedTest @ValueSource(strings={"iss","aud","iat","exp","client_id","sub","gty","scope","nbf"})
    void typedClaims(String name) throws Exception {
        var c = claims(); c.put(name, List.of(17)); rejected(token(first,c));
    }

    @Test void consumerAuthorizationUsesIndependentExactResources() throws Exception {
        var c = claims();
        c.put("client_id","consumer");
        c.put("scope","discovery:read");
        String jwt = token(first,c);
        var original = server.authenticate(jwt,REQUEST);
        assertThrows(SecurityException.class, () -> server.discoveryResources(original,REQUEST));
        String grants = """
                      consumers:
                        consumer:
                          enabled: true
                          permissions: ["discovery:read"]
                          resources: ["urn:fixture:native:x"]
                """;
        Files.writeString(yaml, config + grants);
        server = restart();
        assertThrows(SecurityException.class, () -> server.discoveryResources(original,REQUEST));
        var authorized = server.authenticate(jwt,REQUEST);
        assertEquals(Set.of(ID),server.discoveryResources(authorized,REQUEST));
        assertTrue(server.provider(authorized,CREATE,REQUEST).isEmpty());
        c.put("scope","registration:read");
        var wrongScope = server.authenticate(token(first,c),REQUEST);
        assertThrows(SecurityException.class, () -> server.discoveryResources(wrongScope,REQUEST));
        for (String invalid : List.of(grants.replace("true","false"),grants.replace("\"discovery:read\"",""))) {
            Files.writeString(yaml,config + invalid);
            server = restart();
            var denied = server.authenticate(jwt,REQUEST);
            assertThrows(SecurityException.class, () -> server.discoveryResources(denied,REQUEST));
        }
    }

    @Test void sharedPublicClientUsesIndividualHumanGrantsAndAuditSubject() throws Exception {
        String scopeA = "urn:fixture:native:x", scopeB = "urn:fixture:native:y";
        String namespaceA = "urn:karabakom:catalog:namespace:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest("urn:fixture:semantic:a:".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        String namespaceB = "urn:karabakom:catalog:namespace:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest("urn:fixture:semantic:b:".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        String oldPolicy = server.registryPolicyIdentity(Map.of());
        Files.writeString(yaml, config.replace("jwks-file: public-keys.json",
                "jwks-file: public-keys.json\n      web-public-client-id: studio-web"
                + "\n      desktop-public-client-id: studio-desktop"
                + "\n      required-scopes: [\"openid\", \"registry:read\"]"
                + "\n      provider-display-name: Demo Identity") + """
                      human-operators:
                        alice:
                           permissions: ["registry:read", "registry:declaration", "registry:authority:issue"]
                           resources: ["urn:fixture:native:x", "%s"]
                        bob:
                           permissions: ["registry:read", "registry:declaration"]
                           resources: ["urn:fixture:native:y", "%s"]
                      human-consumers:
                        alice:
                          enabled: true
                          permissions: ["discovery:read"]
                          resources: ["urn:fixture:native:x"]
                        bob:
                          enabled: true
                          permissions: ["discovery:read"]
                          resources: ["urn:fixture:native:y"]
                """.formatted(namespaceA,namespaceB));
        server = restart();
        assertNotEquals(oldPolicy, server.registryPolicyIdentity(Map.of()));
        var c = claims();
        c.put("client_id", "studio-web"); c.put("azp", "studio-web");
        c.put("gty", "authorization_code"); c.put("scope", "openid registry:read registry:declaration discovery:read");
        c.put("sub", "alice");
        var alice = server.authenticate(token(first,c),REQUEST);
        var productionWithoutLookup = ResourceServer.open(yaml, events::add);
        var productionClaims = new HashMap<>(c);
        var productionNow = Instant.now();
        productionClaims.put("iat", productionNow.getEpochSecond());
        productionClaims.put("exp", productionNow.plusSeconds(300).getEpochSecond());
        var productionAlice = productionWithoutLookup.authenticate(token(first,productionClaims), REQUEST);
        assertThrows(SecurityException.class, () -> productionWithoutLookup.govern(productionAlice,
                READ, Set.of(scopeA), REQUEST));
        var machineClaims = claims();
        machineClaims.put("iat", productionNow.getEpochSecond());
        machineClaims.put("exp", productionNow.plusSeconds(300).getEpochSecond());
        var productionMachine = productionWithoutLookup.authenticate(token(first, machineClaims), REQUEST);
        assertTrue(productionWithoutLookup.provider(productionMachine, CREATE, REQUEST).isPresent());
        c.put("sub", "bob");
        var bob = server.authenticate(token(first,c),REQUEST);
        c.put("sub", "eve");
        var eve = server.authenticate(token(first,c),REQUEST);
        server.govern(alice, READ, Set.of(scopeA), REQUEST);
        server.govern(bob, READ, Set.of(scopeB), REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(alice, READ, Set.of(scopeB), REQUEST));
        assertThrows(SecurityException.class, () -> server.govern(bob, READ, Set.of(scopeA), REQUEST));
        server.govern(alice, DECLARATION, Set.of(namespaceA), REQUEST);
        server.govern(bob, DECLARATION, Set.of(namespaceB), REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(alice, DECLARATION, Set.of(namespaceB), REQUEST));
        assertThrows(SecurityException.class, () -> server.govern(bob, DECLARATION, Set.of(namespaceA), REQUEST));
        assertThrows(SecurityException.class, () -> server.govern(eve, READ, Set.of(scopeA), REQUEST));
        assertEquals(Set.of(scopeA), server.discoveryResources(alice,REQUEST));
        assertEquals(Set.of(scopeB), server.discoveryResources(bob,REQUEST));
        assertThrows(SecurityException.class, () -> server.discoveryResources(eve,REQUEST));
        c.put("sub", "alice"); c.put("scope", "registry:read discovery:read");
        var noOpenid = server.authenticate(token(first,c),REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(noOpenid, READ, Set.of(scopeA), REQUEST));
        c.put("scope", "openid registry:read discovery:read");
        assertFalse(server.sameActor(ISSUER,"studio-web","alice",ISSUER,"studio-web","bob"));
        assertTrue(server.sameActor(ISSUER,"studio-web","alice",ISSUER,"studio-desktop","alice"));
        assertTrue(server.eligibleAuthorityIssuer(ISSUER,"studio-web","alice",Set.of(scopeA)));
        assertFalse(server.eligibleAuthorityIssuer(ISSUER,"studio-web","bob",Set.of(scopeA)));
        server.requireImportOperator(ISSUER,"studio-web","alice",READ,Set.of(scopeA),"provider",
                Set.of("studio-web"),Set.of("bob"));
        assertThrows(SecurityException.class, () -> server.requireImportOperator(ISSUER,"studio-web","alice",
                READ,Set.of(scopeA),"provider",Set.of("studio-web"),Set.of("alice")));
        assertEquals("alice", events.stream().filter(e -> "AUTHORIZED".equals(e.code())
                && "alice".equals(e.subject())).findFirst().orElseThrow().subject());
        assertTrue(events.stream().anyMatch(e -> "RESOURCE_DENIED".equals(e.code())
                && "eve".equals(e.subject()) && "studio-web".equals(e.client())));
        c.put("gty", "client_credentials"); c.remove("azp"); c.put("sub", "studio-web");
        var machineOnPublicClient = server.authenticate(token(first,c),REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(machineOnPublicClient,READ,Set.of(scopeA),REQUEST));
        assertThrows(SecurityException.class, () -> server.discoveryResources(machineOnPublicClient,REQUEST));
        String decisionPolicy = server.registryPolicyIdentity(Map.of());
        Files.writeString(yaml,Files.readString(yaml).replace(", \"registry:authority:issue\"", ""));
        server = restart();
        assertEquals(decisionPolicy,server.registryPolicyIdentity(Map.of()));
        assertFalse(server.eligibleAuthorityIssuer(ISSUER,"studio-web","alice",Set.of(scopeA)));
    }

    @Test void registryRolesCoverFutureResourcesButRespectOperationAndDiscoveryLimits() throws Exception {
        Files.writeString(yaml, config.replace("jwks-file: public-keys.json",
                "jwks-file: public-keys.json\n      web-public-client-id: studio-web"
                + "\n      required-scopes: [\"openid\"]"));
        server = restart();
        var assignment = new java.util.concurrent.atomic.AtomicReference<ResourceServer.HumanGrant>();
        server.installHumanLookup(subject -> "alice".equals(subject) ? Optional.ofNullable(assignment.get()) : Optional.empty());
        var c = claims();
        c.put("client_id", "studio-web"); c.put("azp", "studio-web");
        c.put("gty", "authorization_code"); c.put("sub", "alice");
        c.put("scope", "openid registry:read registry:validate registry:approve discovery:read");
        var alice = server.authenticate(token(first,c),REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(alice, READ, Set.of(ID), REQUEST));
        assignment.set(new ResourceServer.HumanGrant(false, Set.of(ApplicationRole.REGISTRY_OPERATOR,
                ApplicationRole.SEMANTIC_CONSUMER), Set.of(), Set.of(), Set.of(), Map.of(),
                false, null, null, Set.of(), Set.of(ID), Set.of(ID), Map.of(), false, null, null, Set.of()));
        server.govern(alice, READ, Set.of(ID), REQUEST);
        assertEquals(Set.of(ID), server.discoveryResources(alice, REQUEST));
        server.govern(alice, READ, Set.of("urn:fixture:native:y"), REQUEST);
        assertTrue(server.registryReadResources(alice, REQUEST).isEmpty());
        var authority = server.registryReadAuthority(alice, REQUEST);
        assertFalse(authority.administrator());
        assertTrue(authority.resources().isEmpty());
        authority.govern(Set.of("urn:future"), Map.of(), REQUEST);
        assertThrows(SecurityException.class, () -> server.governAdministratorProjection(
                alice, READ, java.util.List.of(Set.of(ID)), REQUEST));
        server.govern(alice, VALIDATE, Set.of(ID), REQUEST);
        assignment.set(new ResourceServer.HumanGrant(false, Set.of(ApplicationRole.REGISTRY_OPERATOR),
                Set.of("registry:read"), Set.of(ID), Set.of(), Map.of(), false, null, null, Set.of(),
                Set.of("urn:fixture:native:y"), Set.of(), Map.of(), false, null, null, Set.of()));
        server.govern(alice, VALIDATE, Set.of(ID), REQUEST);
        server.govern(alice, VALIDATE, Set.of("urn:fixture:native:y"), REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(alice, ResourceServer.Operation.APPROVE, Set.of(ID), REQUEST));
        assignment.set(new ResourceServer.HumanGrant(false, Set.of(ApplicationRole.REGISTRY_OPERATOR),
                Set.of("registry:approve"), Set.of(ID), Set.of(), Map.of(), false, null, null, Set.of()));
        server.govern(alice, ResourceServer.Operation.APPROVE, Set.of(ID), REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(alice, ResourceServer.Operation.APPROVE, Set.of("urn:future"), REQUEST));
        server.governRegistryProjection(alice, READ, java.util.List.of(
                new ResourceServer.RegistryProjectionGrant(Set.of("urn:future"), Map.of())), REQUEST);
        assignment.set(new ResourceServer.HumanGrant(false, Set.of(ApplicationRole.SEMANTIC_CONSUMER),
                Set.of(), Set.of(), Set.of(), Map.of(), false, null, null, Set.of(),
                Set.of(ID), Set.of(ID), Map.of(), false, null, null, Set.of()));
        assertThrows(SecurityException.class, () -> server.govern(alice, READ, Set.of(ID), REQUEST));
        assignment.set(new ResourceServer.HumanGrant(true, Set.of(ApplicationRole.SEMANTIC_CONSUMER),
                Set.of(), Set.of(), Set.of(), Map.of(), false, null, null, Set.of(),
                Set.of(ID), Set.of(ID), Map.of(), false, null, null, Set.of()));
        assertThrows(SecurityException.class, () -> server.discoveryResources(alice, REQUEST));
        assertThrows(IllegalArgumentException.class, () -> new ResourceServer.HumanGrant(false,
                Set.of(ApplicationRole.ALL), Set.of(), Set.of(), Set.of(), Map.of(), false, null, null, Set.of()));
    }

    @Test void requestRegistryAuthorityRechecksLiveGrantAndGeneratedSourceAtRelease() throws Exception {
        Files.writeString(yaml, config.replace("jwks-file: public-keys.json",
                "jwks-file: public-keys.json\n      web-public-client-id: studio-web"
                + "\n      required-scopes: [\"openid\"]"));
        server = restart();
        String source = "urn:fixture:openapi:source";
        String generated = source + ":published:operation";
        var assignment = new java.util.concurrent.atomic.AtomicReference<ResourceServer.HumanGrant>();
        assignment.set(new ResourceServer.HumanGrant(false,Set.of(),Set.of("registry:read"),
                Set.of(source),Set.of(),Map.of(),false,null,null,Set.of()));
        server.installHumanLookup(subject -> "alice".equals(subject)
                ? Optional.ofNullable(assignment.get()) : Optional.empty());
        var claims = claims();
        claims.put("client_id","studio-web"); claims.put("azp","studio-web");
        claims.put("gty","authorization_code"); claims.put("sub","alice");
        claims.put("scope","openid registry:read");
        var alice = server.authenticate(token(first,claims),REQUEST);
        var authority = server.registryReadAuthority(alice,REQUEST);
        assertEquals(Optional.of(Set.of(source)),authority.resources());
        authority.govern(Set.of(generated),Map.of(generated,source),REQUEST);
        assertThrows(SecurityException.class,() -> authority.govern(Set.of("urn:fixture:field-owner"),
                Map.of(),REQUEST));
        var selected = List.of(new ResourceServer.RegistryProjectionGrant(Set.of(generated),
                Map.of(generated,source)));
        server.governRegistryProjection(alice,READ,selected,REQUEST);
        long deniedBefore = events.stream().filter(event -> "RESOURCE_DENIED".equals(event.code())).count();
        assignment.set(new ResourceServer.HumanGrant(false,Set.of(),Set.of("registry:read"),
                Set.of(),Set.of(),Map.of(),false,null,null,Set.of()));
        assertThrows(SecurityException.class,() -> server.governRegistryProjection(alice,READ,selected,REQUEST));
        assertTrue(events.stream().filter(event -> "RESOURCE_DENIED".equals(event.code())).count()>deniedBefore);
        claims.put("sub","bob");
        var bob = server.authenticate(token(first,claims),REQUEST);
        assertThrows(SecurityException.class,() -> server.registryReadAuthority(bob,REQUEST));
    }

    @Test void generatedJurisdictionRequiresExactSourceAndIndependentOperator() throws Exception {
        Files.writeString(yaml, config.replace("jwks-file: public-keys.json",
                "jwks-file: public-keys.json\n      web-public-client-id: reviewer"
                + "\n      desktop-public-client-id: reviewer-desktop"
                + "\n      required-scopes: [\"openid\"]") + """
                      operators:
                        application-publisher:
                          permissions: ["registry:publish"]
                          resources: ["urn:fixture:openapi:source"]
                      human-operators:
                        reviewer-human:
                          permissions: ["registry:read", "registry:approve"]
                          resources: ["urn:fixture:openapi:source"]
                """);
        server = restart();
        var claims = claims();
        claims.put("client_id", "reviewer");
        claims.put("sub", "reviewer-human");
        claims.put("azp", "reviewer");
        claims.put("gty", "authorization_code");
        claims.put("scope", "openid registry:read registry:approve");
        var reviewer = server.authenticate(token(first, claims), REQUEST);
        String generated = "urn:fixture:openapi:source:published:offering";
        var subjects = Set.of(generated);
        var provenance = Map.of(generated, "urn:fixture:openapi:source");
        server.govern(reviewer, APPROVE, subjects, provenance, REQUEST);
        server.requireImportOperator(ISSUER, "reviewer", "reviewer-human", APPROVE,
                subjects, provenance, "api", Set.of("api-client"), Set.of("api-client"));
        assertThrows(SecurityException.class, () -> server.govern(reviewer, APPROVE, subjects, REQUEST));
        assertThrows(SecurityException.class, () -> server.govern(reviewer, APPROVE, subjects,
                Map.of(generated, "urn:fixture:other:source"), REQUEST));
        assertThrows(SecurityException.class, () -> server.requireImportOperator(ISSUER,
                "reviewer", "reviewer-human", APPROVE, subjects, Map.of(), "api",
                Set.of("api-client"), Set.of("api-client")));
        assertThrows(SecurityException.class, () -> server.requireImportOperator(ISSUER,
                "reviewer", "api-client", APPROVE, subjects, provenance, "api",
                Set.of("api-client"), Set.of("api-client")));
        assertThrows(SecurityException.class, () -> server.govern(reviewer, PUBLISH, subjects,
                provenance, REQUEST));
        server.govern(server.applicationPublisher(), PUBLISH, subjects, provenance, REQUEST);
        String originalPolicy = server.registryPolicyIdentity(Map.of("urn:fixture:openapi:source", "api"));
        Files.writeString(yaml, Files.readString(yaml).replace(
                "resources: [\"urn:fixture:openapi:source\"]",
                "resources: [\"urn:fixture:openapi:source\", \"urn:fixture:openapi:other\"]"));
        server = restart();
        assertNotEquals(originalPolicy, server.registryPolicyIdentity(Map.of("urn:fixture:openapi:source", "api")));
    }

    @Test void sharedClientReviewersKeepDistinctRevisionJurisdictionAndIndependence() throws Exception {
        String revision = "urn:fixture:revision:a";
        Files.writeString(yaml, config.replace("jwks-file: public-keys.json",
                "jwks-file: public-keys.json\n      web-public-client-id: studio-web"
                + "\n      desktop-public-client-id: studio-desktop"
                + "\n      required-scopes: [\"openid\"]") + """
                      human-reviewers:
                        alice:
                          enabled: true
                          permissions: ["mapping:review:approve"]
                          revisions:
                            urn:fixture:revision:a:
                              mapping: urn:fixture:mapping:m
                              owner: native
                              source: urn:fixture:native:x
                              target: urn:fixture:native:y
                              source-role: absent
                              target-role: absent
                              context: urn:fixture:context:c
                              policy: urn:fixture:policy:p
                        bob:
                          enabled: true
                          permissions: ["mapping:review:approve"]
                          revisions:
                            urn:fixture:revision:b:
                              mapping: urn:fixture:mapping:m
                              owner: native
                              source: urn:fixture:native:x
                              target: urn:fixture:native:y
                              source-role: absent
                              target-role: absent
                              context: urn:fixture:context:c
                              policy: urn:fixture:policy:p
                """);
        server = restart();
        var claims = claims();
        claims.put("client_id","studio-web"); claims.put("azp","studio-web");
        claims.put("gty","authorization_code"); claims.put("scope","openid mapping:review:approve");
        claims.put("sub","alice");
        var alice = server.authenticate(token(first,claims),REQUEST);
        claims.put("sub","bob");
        var bob = server.authenticate(token(first,claims),REQUEST);
        var jurisdiction = server.reviewScope(alice,"mapping:review:approve",revision,REQUEST);
        server.installAdministratorSessions(session -> session.equals("live"), Set.of());
        var administrator = server.authenticateAdministrator("live",REQUEST);
        assertEquals(jurisdiction, server.administratorReviewScope(administrator,"mapping:review:approve",
                revision,REQUEST));
        assertEquals("MAPPING_POLICY_BINDING_MISSING", assertThrows(SecurityException.class,
                () -> server.administratorReviewScope(administrator,"mapping:review:approve",
                        "urn:fixture:revision:missing",REQUEST)).getMessage());
        assertTrue(server.eligibleReviewer(administrator.issuer(),administrator.client(),administrator.subject(),
                "mapping:review:approve",jurisdiction,ISSUER,"native","proposer"));
        var competing = new org.karabakom.setup.ProviderPolicy.Jurisdiction(jurisdiction.mapping(),revision,
                jurisdiction.owner(),jurisdiction.source(),jurisdiction.target(),jurisdiction.sourceRole(),
                jurisdiction.targetRole(),jurisdiction.context(),"urn:fixture:policy:other");
        server.installHumanReviewJurisdictions(candidate -> candidate.equals(revision) ? Set.of(competing) : Set.of());
        assertEquals("MAPPING_POLICY_BINDING_AMBIGUOUS", assertThrows(SecurityException.class,
                () -> server.administratorReviewScope(administrator,"mapping:review:read",
                        revision,REQUEST)).getMessage());
        assertFalse(server.eligibleReviewer(administrator.issuer(),administrator.client(),administrator.subject(),
                "mapping:review:approve",jurisdiction,ISSUER,"native","proposer"));
        assertFalse(server.eligibleReviewer(administrator.issuer(),administrator.client(),administrator.subject(),
                "mapping:review:approve",jurisdiction,administrator.issuer(),administrator.client(),administrator.subject()));
        Files.writeString(yaml,Files.readString(yaml).replace("urn:fixture:policy:p", "urn:fixture:policy:changed"));
        var changed = restart();
        changed.installAdministratorSessions(session -> true,Set.of());
        assertFalse(changed.eligibleReviewer(administrator.issuer(),administrator.client(),administrator.subject(),
                "mapping:review:approve",jurisdiction,ISSUER,"native","proposer"));
        assertThrows(SecurityException.class, () -> server.reviewScope(bob,"mapping:review:approve",revision,REQUEST));
        assertTrue(server.eligibleReviewer(ISSUER,"studio-web","alice","mapping:review:approve",jurisdiction,
                ISSUER,"studio-web","bob"));
        assertFalse(server.eligibleReviewer(ISSUER,"studio-web","alice","mapping:review:approve",jurisdiction,
                ISSUER,"studio-desktop","alice"));
        assertTrue(events.stream().anyMatch(event -> "RESOURCE_DENIED".equals(event.code())
                && "bob".equals(event.subject()) && REQUEST.equals(event.correlation())
                && event.operation()==ResourceServer.Operation.MAPPING_REVIEW_APPROVE));
    }

    @Test void applicationPublisherNeedsExplicitDeclarationGrant() throws Exception {
        String scope = "urn:fixture:openapi:source";
        String policy = """
                      operators:
                        application-publisher:
                          permissions: ["registry:publish"]
                          resources: ["urn:fixture:openapi:source"]
                """;
        Files.writeString(yaml,config+policy);
        server=restart();
        assertThrows(SecurityException.class, () -> server.govern(server.applicationPublisher(),DECLARATION,
                Set.of(scope),REQUEST));
        Files.writeString(yaml,config+policy.replace("[\"registry:publish\"]",
                "[\"registry:publish\", \"registry:declaration\"]"));
        server=restart();
        server.govern(server.applicationPublisher(),DECLARATION,Set.of(scope),REQUEST);
        assertThrows(SecurityException.class, () -> server.govern(server.applicationPublisher(),DECLARATION,
                Set.of("urn:fixture:openapi:other"),REQUEST));
    }

    @Test void machineResourceUsesOnlyItsOwnAudienceAndIdentityConvention() throws Exception {
        var uri = java.net.URI.create("https://discovery.example/mcp");
        var machine = server.machineResource(uri);
        var c = claims();
        c.put("sub", c.get("client_id"));
        var rest = token(first, c);
        assertThrows(SecurityException.class, () -> machine.authenticate(rest, REQUEST));
        c.put("aud", List.of(uri.toString()));
        var mcp = token(first, c);
        assertEquals("native-client", machine.authenticate(mcp, REQUEST).client());
        rejected(mcp);
        for (var entry : Map.of("aud", List.of(uri.toString(), "karabakom"), "azp", "different",
                "scp", "discovery:read", "sub", "different", "iss", "https://other.example").entrySet()) {
            var changed = new HashMap<>(c);
            changed.put(entry.getKey(), entry.getValue());
            String invalid = token(first, changed);
            assertThrows(SecurityException.class, () -> machine.authenticate(invalid, REQUEST));
        }
    }

    @Test void machineResourceRejectsUnavailableKeysAfterRefresh() throws Exception {
        var uri = java.net.URI.create("https://discovery.example/mcp");
        var machine = server.machineResource(uri);
        var c = claims();
        c.put("aud", uri.toString());
        c.put("sub", c.get("client_id"));
        var jwt = token(first, c);
        assertEquals("native-client", machine.authenticate(jwt, REQUEST).client());
        Files.delete(keys);
        now = now.plusSeconds(31);
        assertThrows(ResourceServer.KeySourceUnavailable.class, () -> machine.authenticate(jwt, REQUEST));
        assertEquals("KEY_SOURCE_UNAVAILABLE", events.getLast().code());
    }

    @Test void timeAndTrust() throws Exception {
        for (var pair : Map.of("iss","https://other.example","aud","other","iat",START.getEpochSecond()+1,
                "exp",START.getEpochSecond(),"nbf",START.getEpochSecond()+1,"gty","password").entrySet()) {
            var c = claims(); c.put(pair.getKey(),pair.getValue()); rejected(token(first,c));
        }
        var c = claims(); c.put("exp",START.getEpochSecond()+901); rejected(token(first,c));
    }

    @Test void joseBoundary() throws Exception {
        rejected(null); rejected(""); rejected("a.b.c"); rejected("x".repeat(8193));
        rejected(new PlainJWT(new JWTClaimsSet.Builder().subject("none").build()).serialize());
        rejected(sign(next, claims(),header(first).build()));
        rejected(sign(first,claims(),header(first).type(new JOSEObjectType("JWT")).build()));
        rejected(sign(first,claims(),header(first).jwk(next.toPublicJWK()).build()));
        rejected(sign(first,claims(),header(first).jwkURL(java.net.URI.create("https://example.invalid")).build()));
        rejected(sign(first,claims(),header(first).x509CertURL(java.net.URI.create("https://example.invalid")).build()));
        rejected(sign(first,claims(),new JWSHeader.Builder(JWSAlgorithm.RS384).type(new JOSEObjectType("at+jwt")).keyID("first").build()));
        var symmetric = new JWSObject(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("first")
                .type(new JOSEObjectType("at+jwt")).build(), new Payload(claims()));
        symmetric.sign(new MACSigner(first.toRSAPublicKey().getEncoded())); rejected(symmetric.serialize());
    }

    @Test void rotationAndOutage() throws Exception {
        var old = token(first,claims()); var replacement = token(next,claims());
        server.authenticate(old,REQUEST); publish(next);
        for (int i=0;i<20;i++) rejected(replacement);
        server.authenticate(old,REQUEST);
        now = now.plusSeconds(30); server.authenticate(replacement,REQUEST); rejected(old);
        Files.delete(keys); now = now.plusSeconds(29); server.authenticate(replacement,REQUEST);
        now = now.plusSeconds(1); rejected(replacement); publish(next); rejected(replacement);
        now = now.plusSeconds(30); server.authenticate(replacement,REQUEST);
    }

    @Test void invalidKeySets() throws Exception {
        String key = first.toPublicJWK().toJSONString();
        for (String invalid : List.of("bad"," ".repeat(65537),"{\"keys\":["+key+","+key+"]}",
                "{\"keys\":[{\"kty\":\"oct\",\"k\":\"AQAB\"}]}",new JWKSet(first).toString(false))) {
            Files.writeString(keys,invalid); server = restart(); rejected(token(first,claims()));
        }
    }

    @Test void ownershipAndLifecycle() throws Exception {
        var p = authenticate(); var mine = new ResourceServer.Owned("native"); var foreign = new ResourceServer.Owned("other");
        assertEquals(Optional.of("native"),server.authorize(p,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST));
        for (var op : List.of(MODIFY,REVISE,READ_RECEIPT)) {
            assertTrue(server.authorize(p,op,ID,mine,REQUEST).isPresent());
            assertTrue(server.authorize(p,op,ID,foreign,REQUEST).isEmpty());
            assertTrue(server.authorize(p,op,ID,null,REQUEST).isEmpty());
        }
        assertTrue(server.authorize(p,CREATE,ID,null,REQUEST).isEmpty());
        assertTrue(server.authorize(p,CREATE,ID,mine,REQUEST).isEmpty());
        for (String id : List.of("urn:fixture:native-evil:x",ID+"%2f",ID+"/../x",ID+"\nsecret","urn:fixture:native:"))
            assertTrue(server.authorize(p,MODIFY,id,mine,REQUEST).isEmpty());
        assertTrue(server.authorize(p,READ_CONTEXT,ID,mine,REQUEST).isEmpty());
        now = now.plusSeconds(300); assertTrue(server.authorize(p,MODIFY,ID,mine,REQUEST).isEmpty());
    }

    @Test void localRevocationAndUnmappedIdentities() throws Exception {
        var jwt = token(first,claims()); var p = server.authenticate(jwt,REQUEST);
        Files.writeString(yaml, config.replace("enabled: true","enabled: false"));
        server = restart(); assertTrue(server.authorize(p,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
        assertTrue(server.authorize(server.authenticate(jwt,REQUEST),CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
        assertEquals("DISABLED_PROVIDER",events.getLast().code());
        Files.writeString(yaml, config.replace("\"registration:submit\", ","")); server = restart();
        assertTrue(server.authorize(server.authenticate(jwt,REQUEST),CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
        var c = claims(); c.put("client_id","agent"); c.put("provider","native");
        var agent = server.authenticate(token(first,c),REQUEST);
        assertTrue(server.authorize(agent,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
        assertEquals("UNKNOWN_PROVIDER",events.getLast().code());
    }

    @Test void parallelPrincipalsStayIsolated() throws Exception {
        server = new ResourceServer(ProviderPolicy.require(yaml), Clock.fixed(START,ZoneOffset.UTC), event -> {});
        String permitted = token(first,claims());
        var c = claims();
        c.put("client_id","unprovisioned");
        String unknown = token(first,c);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            var results = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (int i = 0; i < 32; i++) {
                boolean expected = i % 2 == 0;
                results.add(pool.submit(() -> {
                    var p = server.authenticate(expected ? permitted : unknown, UUID.randomUUID());
                    return expected == server.authorize(p,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isPresent();
                }));
            }
            for (var result : results) assertTrue(result.get());
        }
    }

    @Test void exactPermissionAndThirdPartyReference() throws Exception {
        var c = claims();
        c.put("scope", "registration:submit-extra");
        var p = server.authenticate(token(first,c),REQUEST);
        assertTrue(server.authorize(p,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
        // Trusted adapter has classified one statement's subject as affected and its object as a reference.
        String subject = ID;
        String object = "urn:fixture:insurance:policy";
        p = authenticate();
        assertTrue(server.authorize(p,CREATE,subject,ResourceServer.Absent.CONFIRMED,REQUEST).isPresent());
        assertTrue(server.authorize(p,MODIFY,object,new ResourceServer.Owned("insurance"),REQUEST).isEmpty());
    }

    @Test void issuerBindingAndRequestIsolation() throws Exception {
        var principal = authenticate();
        Files.writeString(yaml, config.replace(ISSUER, "https://second.example.org/machines"));
        var second = restart();
        var c = claims();
        c.put("iss", "https://second.example.org/machines");
        var token = token(first,c);
        var other = second.authenticate(token,REQUEST);
        assertEquals(principal.client(),other.client());
        assertNotEquals(principal.issuer(),other.issuer());
        rejected(token);
        assertTrue(server.authorize(other,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
        assertTrue(second.authorize(principal,CREATE,ID,ResourceServer.Absent.CONFIRMED,REQUEST).isEmpty());
    }

    @Test void boundedSkewAndAudienceList() throws Exception {
        Files.writeString(yaml, config.replace("      audience:", "      clock-skew-seconds: 10\n      audience:"));
        server = restart();
        var c = claims();
        c.put("nbf", START.getEpochSecond()+10);
        c.put("aud", List.of("other","karabakom"));
        server.authenticate(token(first,c),REQUEST);
        c.put("nbf", START.getEpochSecond()+11);
        rejected(token(first,c));
    }

    @Test void auditRedaction() throws Exception {
        var jwt = token(first,claims()); var p = server.authenticate(jwt,REQUEST);
        server.authorize(p,MODIFY,"secret\nforged",new ResourceServer.Owned("secret"),REQUEST);
        rejected("secret\nforged");
        assertNull(events.getLast().client()); assertEquals(REQUEST,events.getLast().correlation());
        assertFalse(events.toString().contains(jwt)); assertFalse(events.toString().contains("secret"));
    }

    @Test void invalidConfiguration() throws Exception {
        for (var altered : List.of("karabakom: {setup: {version: 1}}",config.replace("version: 1\n","version: 2\n"),
                config.replace("type: oauth2-jwt","type: oauth2-jwt\n      type: oauth2-jwt"),
                config.replace("type: oauth2-jwt","password: secret"),config.replace("issuer-uri: https","issuer-uri: http"),
                config.replace("karabakom\n","''\n"),config.replace("public-keys.json","https://example.invalid/jwks"),
                 config.replace("jwks-file: public-keys.json", "jwks-file: public-keys.json\n      web-public-client-id: dotted.client"),
                 config.replace("jwks-file: public-keys.json", "jwks-file: public-keys.json\n      web-public-client-id: native-client\n      required-scopes: [openid]"),
                config.replace("native-client","!!java/object native-client"),
                config + config.substring(config.indexOf("        native:")).replace("native:", "other:"),
                config + config.substring(config.indexOf("        native:")).replaceFirst("native:", "other:").replace("native-client","other-client"))) {
            assertNotEquals(config, altered, "Invalid configuration fixture did not change");
            Files.writeString(yaml,altered);
            assertThrows(IllegalArgumentException.class, () -> ResourceServer.open(yaml,events::add));
            assertEquals("INVALID_CONFIGURATION",events.getLast().code());
        }
    }
}
