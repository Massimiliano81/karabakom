// SPDX-License-Identifier: Apache-2.0
package org.karabakom.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.function.Consumer;
import org.karabakom.setup.ProviderPolicy;
import org.slf4j.LoggerFactory;

/** Resource-server boundary for one external token issuer and one installation administrator.
 * One instance owns a startup policy and a bounded verification-key cache. Pass
 * authenticated principals explicitly across trusted application calls. Concurrent
 * requests share no identity state. Local Java callers supplying operation and
 * authoritative ownership facts belong to the trusted computing base. */
public final class ResourceServer {
    private final ProviderPolicy policy;
    private final Clock clock;
    private final VerificationKeys keys;
    private final Consumer<AuditEvent> sink;
    private final boolean requireHumanLookup;
    private volatile java.util.function.Function<String,Optional<HumanGrant>> humanLookup;
    private volatile java.util.function.Function<String,Set<ProviderPolicy.Jurisdiction>> humanReviewJurisdictions;
    private volatile java.util.function.Predicate<String> administratorSessions;
    private volatile Set<String> administratorResources = Set.of();
    private static final String ADMIN_ISSUER = "urn:karabakom:installation";
    private static final String ADMIN_ID = "local-administrator";

    /** Immutable installation policy captured by this verifier at activation. */
    public ProviderPolicy installationPolicy() { return policy; }

    /** Current persisted human assignment, obtained afresh for every protected operation. */
    public record HumanGrant(boolean disabled, Set<ApplicationRole> roles, Set<String> directPermissions,
            Set<String> registryResources, Set<String> discoveryResources,
            Map<String,ProviderPolicy.Jurisdiction> reviewRevisions, boolean allowUnavailable,
            String organization, String category, Set<String> mappingReviewRevisions,
            Set<String> managedRegistry, Set<String> managedDiscovery,
            Map<String,ProviderPolicy.Jurisdiction> managedReviews, boolean managedAllowUnavailable,
            String managedOrganization, String managedCategory, Set<String> managedMappingReviews) {
        public HumanGrant(boolean disabled, Set<ApplicationRole> roles, Set<String> directPermissions,
                Set<String> registryResources, Set<String> discoveryResources,
                Map<String,ProviderPolicy.Jurisdiction> reviewRevisions, boolean allowUnavailable,
                String organization, String category, Set<String> mappingReviewRevisions) {
            this(disabled, roles, directPermissions, registryResources, discoveryResources, reviewRevisions,
                    allowUnavailable, organization, category, mappingReviewRevisions,
                    Set.of(), Set.of(), Map.of(), false, null, null, Set.of());
        }
        public HumanGrant {
            roles = Set.copyOf(roles);
            directPermissions = Set.copyOf(directPermissions);
            registryResources = Set.copyOf(registryResources);
            discoveryResources = Set.copyOf(discoveryResources);
            reviewRevisions = Map.copyOf(reviewRevisions);
            mappingReviewRevisions = Set.copyOf(mappingReviewRevisions);
            managedRegistry = Set.copyOf(managedRegistry);
            managedDiscovery = Set.copyOf(managedDiscovery);
            managedReviews = Map.copyOf(managedReviews);
            managedMappingReviews = Set.copyOf(managedMappingReviews);
            if (roles.contains(ApplicationRole.ALL)) throw new IllegalArgumentException("ALL is reserved");
        }
        /** Union of current role operations, before signed scopes and jurisdictions. */
        public Set<String> permissions() {
            var permissions = new HashSet<String>(directPermissions);
            roles.forEach(role -> permissions.addAll(role.permissions()));
            return Set.copyOf(permissions);
        }
        private boolean rolePermission(String permission) {
            return roles.stream().anyMatch(role -> role.permissions().contains(permission));
        }
        private RegistryGrant registry(String permission) {
            if (disabled || !permission.startsWith("registry:")) return null;
            if (rolePermission(permission)) return new RegistryGrant(permissions(), Set.of(), true);
            return directPermissions.contains(permission)
                    ? new RegistryGrant(permissions(), registryResources, false) : null;
        }
        private Map<String,ProviderPolicy.Jurisdiction> reviews(String permission) {
            var revisions = new HashMap<String,ProviderPolicy.Jurisdiction>();
            if (directPermissions.contains(permission)) revisions.putAll(reviewRevisions);
            if (rolePermission(permission)) managedReviews.forEach(revisions::putIfAbsent);
            return Map.copyOf(revisions);
        }
        private ProviderPolicy.ConsumerGrant consumer(String permission) {
            var resources = new HashSet<String>();
            var mappings = new HashSet<String>();
            boolean legacy = directPermissions.contains(permission), role = rolePermission(permission);
            // Consumer attributes and availability travel with the resource assignment.
            // The existing one-grant API cannot represent conflicting attributes safely.
            if (legacy && role && (allowUnavailable != managedAllowUnavailable
                    || !Objects.equals(organization, managedOrganization)
                    || !Objects.equals(category, managedCategory))) role = false;
            if (legacy) { resources.addAll(discoveryResources); mappings.addAll(mappingReviewRevisions); }
            if (role) { resources.addAll(managedDiscovery); mappings.addAll(managedMappingReviews); }
            return new ProviderPolicy.ConsumerGrant(!disabled, permissions(), Set.copyOf(resources),
                    legacy && allowUnavailable || role && managedAllowUnavailable,
                    legacy ? organization : managedOrganization, legacy ? category : managedCategory, Set.copyOf(mappings));
        }
    }

    /** Bind the installation-owned durable lookup before accepting requests. */
    public synchronized void installHumanLookup(java.util.function.Function<String,Optional<HumanGrant>> lookup) {
        if (humanLookup != null) throw new IllegalStateException("Human lookup already installed");
        humanLookup = Objects.requireNonNull(lookup);
    }

    /** Bind current persistent reviewer contexts independently of administrator permissions. */
    public synchronized void installHumanReviewJurisdictions(
            java.util.function.Function<String,Set<ProviderPolicy.Jurisdiction>> lookup) {
        if (humanReviewJurisdictions != null) throw new IllegalStateException("Human jurisdictions already installed");
        humanReviewJurisdictions = Objects.requireNonNull(lookup);
    }

    /** Bind the one process-local session authority and installed resource inventory before listening. */
    public synchronized void installAdministratorSessions(java.util.function.Predicate<String> sessions,
            Set<String> resources) {
        if (administratorSessions != null) throw new IllegalStateException("Administrator sessions already installed");
        administratorResources = Set.copyOf(resources);
        administratorSessions = Objects.requireNonNull(sessions);
    }

    /** Authenticate a session secret through the bound local administrator session authority. */
    public Principal authenticateAdministrator(String session, UUID correlation) {
        var verifier = administratorSessions;
        if (session == null || verifier == null || !verifier.test(session)) {
            audit(correlation, "ADMIN_SESSION_REJECTED", null, null, null);
            throw new SecurityException("Authentication denied");
        }
        var principal = new Principal(ADMIN_ID, ADMIN_ID, "Local Administrator", null,
                Instant.MAX, Set.of(), false, true, session);
        audit(correlation, "AUTHENTICATED", principal, null, null);
        return principal;
    }

    private Optional<HumanGrant> humanGrant(Principal caller) {
        var lookup = humanLookup;
        return lookup == null ? Optional.empty() : lookup.apply(caller.subject);
    }

    /** Check the live human assignment independently of broad administrator permissions. */
    public boolean semanticSteward(Principal caller) {
        return caller.human && caller.administratorSession == null && authenticatedContext(caller)
                && humanGrant(caller).filter(grant -> !grant.disabled()
                        && grant.roles().contains(ApplicationRole.SEMANTIC_STEWARD)).isPresent();
    }

    /** Current locally assigned operations usable with this signed interactive token.
     * The target-specific jurisdiction remains mandatory at dispatch. */
    public Set<String> effectiveHumanPermissions(Principal caller) {
        if (authenticatedContext(caller) && caller.administratorSession != null)
            return ApplicationRole.ALL.permissions();
        if (!authenticatedContext(caller) || !caller.human || !policy.humanClient(caller.client)
                || !caller.scopes.contains("openid")
                || !caller.scopes.containsAll(policy.requiredScopes())) return Set.of();
        var managed = humanGrant(caller);
        if (humanLookup == null || managed.isEmpty() || managed.get().disabled()) return Set.of();
        var grant = managed.get();
        var permissions = new HashSet<String>(grant.permissions());
        permissions.retainAll(caller.scopes);
        permissions.removeIf(permission -> permission.startsWith("registry:") && !grant.rolePermission(permission)
                        && grant.registryResources().isEmpty()
                || ProviderPolicy.CONSUMER_PERMISSIONS.contains(permission) && !permission.equals("concepts:read")
                        && grant.consumer(permission).resources().isEmpty()
                || permission.startsWith("mapping:review:") && grant.reviews(permission).isEmpty());
        return Set.copyOf(permissions);
    }

    /** Verified identity and operation scope. Only this verifier can issue a usable
     * instance. External tokens and signatures are discarded; the local administrator
     * retains a session handle for live rechecks. */
    public final class Principal {
        private ResourceServer verifier() { return ResourceServer.this; }
        private final String subject, client, displayName, email;
        private final Instant expires;
        private final boolean providerAudience;
        private final boolean human;
        private final String administratorSession;
        private final Set<String> scopes;
        private Principal(String subject, String client, String displayName, String email, Instant expires, Set<String> scopes,
                boolean providerAudience, boolean human) {
            this(subject, client, displayName, email, expires, scopes, providerAudience, human, null);
        }
        private Principal(String subject, String client, String displayName, String email, Instant expires, Set<String> scopes,
                boolean providerAudience, boolean human, String administratorSession) {
            this.providerAudience = providerAudience;
            this.human = human;
            this.subject = subject;
            this.client = client;
            this.displayName = displayName;
            this.email = email;
            this.expires = expires;
            this.scopes = Set.copyOf(scopes);
            this.administratorSession = administratorSession;
        }
        /** Exact authenticated issuer. */
        public String issuer() { return administratorSession == null ? policy.issuer() : ADMIN_ISSUER; }
        /** Issuer-qualified subject when paired with issuer(). */
        public String subject() { return subject; }
        /** Signed OAuth client identifier. */
        public String client() { return client; }
        /** Optional descriptive claim from the verified token. */
        public String displayName() { return displayName; }
        /** Optional descriptive claim from the verified token. */
        public String email() { return email; }
        /** Exact signed token scopes. */
        public Set<String> scopes() { return scopes; }
        /** Signed interactive grant with a distinct authenticated user subject. */
        public boolean human() { return human; }
        /** True only for a currently valid installation-owned administrator session. */
        public boolean administrator() { return authenticatedContext(this) && administratorSession != null; }

        /** Bind trusted server-side page tokens to this administrator generation. Ordinary
         * callers bind independently to their issuer, client and subject. */
        public String administratorSessionBinding() {
            if (administratorSession == null) return "";
            try {
                return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                        .digest(administratorSession.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
            } catch (java.security.NoSuchAlgorithmException impossible) {
                throw new AssertionError(impossible);
            }
        }
    }

    /** Operations selected by trusted service code after inspecting the write or read target. */
    public enum Operation {
        IMPORT_WRITE("integration:write"), IMPORT_READ("integration:read"),
        CREATE("registration:submit"), MODIFY("registration:submit"), REVISE("registration:submit"),
        READ_RECEIPT("registration:read"), READ_CONTEXT("registration:context:read"),
        REGISTER_INSTANCE("runtime:register"), HEARTBEAT("runtime:heartbeat"), DEREGISTER("runtime:deregister"),
        READ_INSTANCE("runtime:read"), READ("registry:read"), VALIDATE("registry:validate"), APPROVE("registry:approve"),
        PUBLISH("registry:publish"), REJECT("registry:reject"), WITHDRAW("registry:withdraw"), DECLARATION("registry:declaration"),
        AUTHORITY_READ("registry:authority:read"), AUTHORITY_ISSUE("registry:authority:issue"),
        AUTHORITY_PUBLISH("registry:authority:publish"), AUTHORITY_INVALIDATE("registry:authority:invalidate"),
        DISCOVERY_READ("discovery:read"), CONCEPTS_READ("concepts:read"), DESCRIBE_READ("describe:read"),
        MAPPING_REVIEW_READ("mapping:review:read"), MAPPING_REVIEW_APPROVE("mapping:review:approve"),
        MAPPING_REVIEW_REJECT("mapping:review:reject"), MAPPING_REVIEW_REVOKE("mapping:review:revoke");
        private final String permission;
        Operation(String permission) { this.permission = permission; }
    }

    /** Process-local operational events. Expiration can be aggregated across multiple records. */
    public enum RuntimeEvent { REGISTERED, REPLACED, REPLAYED, CONFLICT, EXPIRED, DEREGISTERED, STALE_GENERATION,
        INELIGIBLE, CAPACITY, RENEWAL_DENIED }

    private final EnumMap<RuntimeEvent,Long> runtimeAuditTimes = new EnumMap<>(RuntimeEvent.class);

    /** Deliver at most one lifecycle sample per code per second to the security sink.
     * Operational samples have no effect on semantic governance history. */
    public synchronized void runtimeEvent(RuntimeEvent event,String provider) {
        long now = System.nanoTime();
        Long last = runtimeAuditTimes.get(event);
        if (last == null || now-last >= 1_000_000_000L) {
            runtimeAuditTimes.put(event,now);
            emit(UUID.randomUUID(),"RUNTIME_"+event.name(),null,provider,null,null);
        }
    }

    /** A fact obtained from authoritative storage at the operation base snapshot. */
    public sealed interface Ownership permits Absent, Owned {}
    /** Storage positively confirmed the resource does not exist. */
    public enum Absent implements Ownership { CONFIRMED }
    /** Storage found the stable provider owning this resource or registration receipt. */
    public record Owned(String provider) implements Ownership {}

    /** Redacted internal event. Identifiers are taken only from verified or administrative values. */
    public record AuditEvent(UUID event, Instant timestamp, UUID correlation, String code, String issuer,
                             String subject, String client, String provider, Operation operation, String resource) {}

    /** Load mandatory startup policy and audit successful activation or rejected configuration. */
    public static ResourceServer open(Path yaml) throws IOException {
        return open(yaml, event -> LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                .addKeyValue("event", event.event()).addKeyValue("timestamp", event.timestamp())
                .addKeyValue("correlation", event.correlation()).addKeyValue("code", event.code())
                .addKeyValue("issuer", event.issuer()).addKeyValue("subject", event.subject())
                .addKeyValue("client", event.client())
                .addKeyValue("provider", event.provider()).addKeyValue("operation", event.operation())
                .addKeyValue("resource", event.resource()).log("Provider security decision"));
    }

    /** Supply a trusted thread-safe synchronous audit sink. Delivery errors propagate to the caller. */
    public static ResourceServer open(Path yaml, Consumer<AuditEvent> sink) throws IOException {
        Objects.requireNonNull(sink);
        ResourceServer server;
        try {
            var policy = ProviderPolicy.require(yaml);
            server = new ResourceServer(policy, Clock.systemUTC(), sink, true);
        } catch (IOException | RuntimeException invalid) {
            sink.accept(new AuditEvent(UUID.randomUUID(), Instant.now(), null, "INVALID_CONFIGURATION", null, null, null, null, null, null));
            throw invalid;
        }
        sink.accept(new AuditEvent(UUID.randomUUID(), Instant.now(), null, "POLICY_ACTIVATED",
                server.policy.issuer(), null, null, null, null,
                "policy:sha256:" + server.registryPolicyIdentity(Map.of())));
        return server;
    }

    ResourceServer(ProviderPolicy policy, Clock clock, Consumer<AuditEvent> sink) {
        this(policy, clock, sink, false);
    }

    private ResourceServer(ProviderPolicy policy, Clock clock, Consumer<AuditEvent> sink,
            boolean requireHumanLookup) {
        if (ADMIN_ISSUER.equals(policy.issuer()))
            throw new IllegalArgumentException("External issuer conflicts with installation identity");
        this.sink = sink;
        this.requireHumanLookup = requireHumanLookup;
        this.policy = policy;
        this.clock = clock;
        this.keys = new VerificationKeys(policy.jwks());
    }

    /** Check local verification material before opening a protected network listener. */
    public void requireVerificationKeys() throws IOException {
        try {
            keys.requireAvailable(clock.instant());
        } catch (IOException failure) {
            audit(UUID.randomUUID(), "KEY_SOURCE_UNAVAILABLE", null, null, null);
            throw failure;
        }
    }

    /** Inspect local public key material using the exact production verifier rules. */
    public static Set<String> inspectVerificationKeys(Path path) throws IOException {
        return VerificationKeys.inspect(path);
    }

    /** Verify a compact access token. Correlation IDs are opaque and service-generated.
     * Failure diagnostics are sent only to the internal audit sink. */
    public Principal authenticate(String token, UUID correlation) {
        return authenticate(token,correlation,true);
    }

    /** Authenticate a bounded operational request, optionally suppressing a high-frequency success event. */
    public Principal authenticate(String token, UUID correlation, boolean auditSuccess) {
        return authenticate(token, correlation, auditSuccess, null);
    }

    /** Bind a trusted adapter to a distinct resource before opening its listener.
     * Exact singleton audience and machine identity constraints apply to every call. */
    public final class MachineResource {
        private final String audience;
        private MachineResource(String audience) { this.audience = audience; }
        /** Public AS identifier from the installation trust policy. */
        public String issuer() { return policy.issuer(); }
        /** Verify a request credential for this resource. */
        public Principal authenticate(String token, UUID correlation) {
            return ResourceServer.this.authenticate(token, correlation, true, audience);
        }
    }

    /** Create a verifier bound to an administratively configured resource, distinct from REST. */
    public MachineResource machineResource(java.net.URI resource) {
        String audience = resource.toASCIIString();
        if (policy.audience().equals(audience)) {
            audit(UUID.randomUUID(), "INVALID_CONFIGURATION", null, null, null);
            throw new IllegalArgumentException("MCP requires a distinct audience");
        }
        return new MachineResource(audience);
    }

    /** Signals absence of trusted verification material after the local refresh deadline. */
    public static final class KeySourceUnavailable extends SecurityException {
        private KeySourceUnavailable() { super("Verification material unavailable"); }
    }

    /** Fixed redacted adapter events. No request text enters the audit code. */
    public enum AdmissionEvent { MISSING_TOKEN, MALFORMED_AUTHORIZATION, SCOPE_DENIED, LOCAL_GRANT_DENIED, RATE_LIMITED }

    /** Emit a request admission event correlated with verifier and discovery decisions. */
    public void admissionEvent(UUID correlation, AdmissionEvent event, Principal caller) {
        audit(correlation, event.name(), authenticatedContext(caller) ? caller : null, null, null);
    }

    private Principal authenticate(String token, UUID correlation, boolean auditSuccess, String machineAudience) {
        Principal principal;
        try {
            if (token == null || token.length() > 8192 || !token.matches("[A-Za-z0-9_-]+[.][A-Za-z0-9_-]+[.][A-Za-z0-9_-]+"))
                throw new IllegalArgumentException();
            var jwt = SignedJWT.parse(token);
            var header = jwt.getHeader();
            if (!header.getIncludedParams().equals(Set.of("typ","alg","kid")) ||
                    !JWSAlgorithm.RS256.equals(header.getAlgorithm()) || header.getType() == null ||
                    !"at+jwt".equalsIgnoreCase(header.getType().toString()) ||
                    !identifier(header.getKeyID())) throw new IllegalArgumentException();
            var now = clock.instant();
            var key = keys.resolve(header.getKeyID(), now);
            if (!jwt.verify(new RSASSAVerifier(key))) throw new IllegalArgumentException();
            principal = validateClaims(jwt.getPayload().toJSONObject(), now, machineAudience);
        } catch (Exception invalid) {
            String code = invalid instanceof SecurityException && Set.of("INVALID_ISSUER","INVALID_AUDIENCE","KEY_UNAVAILABLE","KEY_SOURCE_UNAVAILABLE")
                    .contains(Objects.toString(invalid.getMessage(),"")) ? invalid.getMessage() : "INVALID_TOKEN";
            boolean outage = code.equals("KEY_SOURCE_UNAVAILABLE");
            audit(correlation, outage && machineAudience == null ? "KEY_UNAVAILABLE" : code, null, null, null);
            if (outage && machineAudience != null) throw new KeySourceUnavailable();
            throw new SecurityException("Authentication denied");
        }
        if (auditSuccess) audit(correlation, "AUTHENTICATED", principal, null, null);
        return principal;
    }

    private Principal validateClaims(Map<String, Object> claims, Instant now, String machineAudience) {
        if (!policy.issuer().equals(claims.get("iss"))) throw new SecurityException("INVALID_ISSUER");
        if ("application-approver".equals(claims.get("client_id"))) throw new SecurityException("RESOURCE_DENIED");
        var aud = claims.get("aud");
        if (machineAudience != null) {
            if (!(machineAudience.equals(aud) || List.of(machineAudience).equals(aud)))
                throw new SecurityException("INVALID_AUDIENCE");
            if (!Objects.equals(claims.get("sub"), claims.get("client_id"))
                    || claims.containsKey("azp") && !Objects.equals(claims.get("azp"), claims.get("client_id"))
                    || claims.containsKey("scp")) throw new IllegalArgumentException();
        } else if (!(policy.audience().equals(aud) || aud instanceof List<?> list && list.stream().allMatch(String.class::isInstance)
                && list.contains(policy.audience()))) throw new SecurityException("INVALID_AUDIENCE");
        var issued = date(claims.get("iat"));
        var expires = date(claims.get("exp"));
        Instant latestStart = now.plusSeconds(policy.skewSeconds());
        if (issued.isAfter(latestStart) || !expires.isAfter(now) || !expires.isAfter(issued)
                || expires.isAfter(issued.plusSeconds(900))
                || claims.containsKey("nbf") && date(claims.get("nbf")).isAfter(latestStart))
            throw new IllegalArgumentException();
        if (!identifier(claims.get("client_id")) || !identifier(claims.get("sub")))
            throw new IllegalArgumentException();
        boolean human = "authorization_code".equals(claims.get("gty")) && machineAudience == null
                && !claims.get("sub").equals(claims.get("client_id"))
                && claims.get("client_id").equals(claims.get("azp"));
        if (!human && !"client_credentials".equals(claims.get("gty"))) throw new IllegalArgumentException();
        Object rawScope = claims.getOrDefault("scope", "");
        if (!(rawScope instanceof String scope))
            throw new IllegalArgumentException();
        var scopes = scope.isEmpty() ? List.<String>of() : List.of(scope.split(" ", -1));
        if (scopes.stream().anyMatch(s -> !s.matches("[A-Za-z0-9:_-]+"))) throw new IllegalArgumentException();
        return new Principal((String)claims.get("sub"), (String)claims.get("client_id"),
                human ? profileName(claims) : null,
                human ? descriptive(claims.get("email"), 254) : null, expires,
                Set.copyOf(scopes), machineAudience == null && (policy.audience().equals(aud) || List.of(policy.audience()).equals(aud)),
                human);
    }

    private static String profileName(Map<String,?> claims) {
        String name = descriptive(claims.get("name"),160);
        if (name != null) return name;
        String given = descriptive(claims.get("given_name"),160);
        String family = descriptive(claims.get("family_name"),160);
        if (given != null && family != null && given.length()+family.length()<160)
            return given + " " + family;
        return descriptive(claims.get("preferred_username"),160);
    }

    private static String descriptive(Object claim, int limit) {
        return claim instanceof String value && !value.isBlank() && value.length() <= limit
                && value.chars().noneMatch(Character::isISOControl) ? value : null;
    }

    private static boolean identifier(Object value) {
        return value instanceof String s && s.matches("[A-Za-z0-9_-]{1,128}");
    }

    private static Instant date(Object value) {
        if (!(value instanceof Long || value instanceof Integer)) throw new IllegalArgumentException();
        return Instant.ofEpochSecond(((Number)value).longValue());
    }

    /** Authorize one affected identifier. CREATE requires trusted confirmation of absence.
     * Every other operation requires the authoritative owner of the resource or receipt.
     * An unresolved lookup must stop the adapter before invocation. Returns the local
     * provider on success. Never derive operation or owner from submitted RDF. */
    public Optional<String> authorize(Principal principal, Operation operation, String resource, Ownership owner, UUID correlation) {
        String code = permission(principal, operation);
        if (!"AUTHORIZED".equals(code)) {
            return decision(principal, operation, correlation, code, null);
        }
        var grant = policy.providers().get(principal.client);
        if (resource == null || resource.length() > 512 || !resource.matches("urn:[a-z0-9][a-z0-9-]{0,30}[a-z0-9]:(?:[A-Za-z0-9_-]+:)*[A-Za-z0-9_-]+")
                || grant.namespaces().stream().noneMatch(resource::startsWith)) code = "INVALID_RESOURCE_SCOPE";
        else if (!matchesOwnership(operation, owner, grant.provider())) code = "OWNERSHIP_DENIED";
        else code = "AUTHORIZED";
        return decision(principal, operation, correlation, code, resource);
    }

    /** Resolve an operation grant for service entry or provider-scoped reads.
     * Resource-changing operations additionally require authorize for each affected identity. */
    public Optional<String> provider(Principal principal, Operation operation, UUID correlation) {
        return decision(principal, operation, correlation, permission(principal, operation), null);
    }

    /** Confirm that this instance authenticated a still-live principal, independently of local grants. */
    public boolean authenticatedContext(Principal principal) {
        if (principal == null || principal.verifier() != this || !clock.instant().isBefore(principal.expires)) return false;
        if (principal.administratorSession == null) return true;
        var sessions = administratorSessions;
        return sessions != null && sessions.test(principal.administratorSession);
    }

    private static boolean administratorIdentity(String issuer, String client, String subject) {
        return ADMIN_ISSUER.equals(issuer) && ADMIN_ID.equals(client) && ADMIN_ID.equals(subject);
    }

    private boolean administratorPermission(Principal caller, String permission) {
        return caller != null && caller.administratorSession != null && authenticatedContext(caller)
                && ApplicationRole.ALL.permissions().contains(permission);
    }

    private record RegistryGrant(Set<String> permissions, Set<String> resources, boolean entireRegistry) {
        static RegistryGrant exact(ProviderPolicy.Operator operator) {
            return operator == null ? null : new RegistryGrant(operator.permissions(), operator.resources(), false);
        }

        boolean covers(Set<String> required, Map<String,String> generated) {
            return entireRegistry || scopedResources(resources, required, generated);
        }
    }

    private RegistryGrant operator(Principal caller, String permission) {
        if (caller.administratorSession != null) return administratorPermission(caller, permission)
                ? new RegistryGrant(ApplicationRole.ALL.permissions(), administratorResources, true) : null;
        if (caller.human) {
            if (!policy.humanClient(caller.client) || !caller.scopes.contains("openid")
                    || !caller.scopes.containsAll(policy.requiredScopes())) return null;
            var managed = humanGrant(caller);
            if (humanLookup != null || requireHumanLookup) {
                if (managed.isEmpty()) return null;
                var grant = managed.get();
                return grant.registry(permission);
            }
            return RegistryGrant.exact(policy.humanOperators().get(caller.subject));
        }
        return policy.humanClient(caller.client) ? null : RegistryGrant.exact(policy.operators().get(caller.client));
    }

    private RegistryGrant retainedOperator(String issuer, String client, String subject, String permission) {
        if (administratorIdentity(issuer, client, subject)) return administratorSessions != null
                && ApplicationRole.ALL.permissions().contains(permission)
                ? new RegistryGrant(ApplicationRole.ALL.permissions(), administratorResources, true) : null;
        if (!policy.issuer().equals(issuer)) return null;
        if (policy.humanClient(client)) {
            if (client.equals(subject)) return null;
            var lookup = humanLookup;
            var managed = lookup == null ? Optional.<HumanGrant>empty() : lookup.apply(subject);
            if (lookup != null || requireHumanLookup) {
                if (managed.isEmpty()) return null;
                var grant = managed.get();
                return grant.registry(permission);
            }
            return RegistryGrant.exact(policy.humanOperators().get(subject));
        }
        return RegistryGrant.exact(policy.operators().get(client));
    }

    private ProviderPolicy.Reviewer reviewer(Principal caller, String permission) {
        if (caller.administratorSession != null) return null; // No caller-supplied revision jurisdiction.
        if (caller.human) {
            if (!policy.humanClient(caller.client) || !caller.scopes.contains("openid")
                    || !caller.scopes.containsAll(policy.requiredScopes())) return null;
            var managed = humanGrant(caller);
            if (humanLookup != null || requireHumanLookup) {
                if (managed.isEmpty()) return null;
                var grant = managed.get();
                return new ProviderPolicy.Reviewer(!grant.disabled(), grant.permissions(), grant.reviews(permission));
            }
            return policy.humanReviewers().get(caller.subject);
        }
        return policy.humanClient(caller.client) ? null : policy.reviewers().get(caller.client);
    }

    private ProviderPolicy.ConsumerGrant consumer(Principal caller, String permission) {
        if (caller.administratorSession != null) return administratorPermission(caller, permission)
                ? new ProviderPolicy.ConsumerGrant(true, ApplicationRole.ALL.permissions(), administratorResources,
                        true, null, null, Set.of()) : null;
        if (caller.human) {
            if (!policy.humanClient(caller.client) || !caller.scopes.contains("openid")
                    || !caller.scopes.containsAll(policy.requiredScopes())) return null;
            var managed = humanGrant(caller);
            if (humanLookup != null || requireHumanLookup) {
                if (managed.isEmpty()) return null;
                var grant = managed.get();
                return grant.consumer(permission);
            }
            return policy.humanConsumers().get(caller.subject);
        }
        return policy.humanClient(caller.client) ? null : policy.consumers().get(caller.client);
    }

    /** Compare retained actors without treating a public OAuth client as a person. */
    public boolean sameActor(String issuer, String client, String subject,
            String otherIssuer, String otherClient, String otherSubject) {
        if (!issuer.equals(otherIssuer)) return false;
        if (subject.equals(otherSubject)) return true;
        return !(policy.humanClient(client) && policy.humanClient(otherClient)) && client.equals(otherClient);
    }

    /** Internal only. No provider, interactive or publishing authority is inherited. */
    public Principal applicationApprover() {
        var client = "application-approver";
        var grant = policy.operators().get(client);
        var required = Set.of(Operation.READ.permission, Operation.APPROVE.permission);
        if (grant == null || !grant.permissions().equals(required) || policy.humanClient(client)
                || policy.providers().containsKey(client)) throw new SecurityException("RESOURCE_DENIED");
        return new Principal("system-automatic-approval",client,null,null,clock.instant().plusSeconds(30),
                required,false,false);
    }

    /** Issue a short-lived internal publisher identity only from an explicit local operator grant.
     * Declaration authority is included only when separately granted to that operator.
     * The registry still checks exact resource jurisdiction at publication. */
    public Principal applicationPublisher() {
        var client = "application-publisher";
        var grant = policy.operators().get(client);
        if (grant == null || !grant.permissions().contains(Operation.PUBLISH.permission))
            throw new SecurityException("RESOURCE_DENIED");
        var permissions = new HashSet<String>();
        permissions.add(Operation.PUBLISH.permission);
        if (grant.permissions().contains(Operation.DECLARATION.permission))
            permissions.add(Operation.DECLARATION.permission);
        return new Principal("system-automatic-publication",client,null,null,clock.instant().plusSeconds(30),
                Set.copyOf(permissions),false,false);
    }

    /** Issue a short-lived internal qualification identity only when the installation explicitly
     * grants both validation and authorized vocabulary reading to this separate operator. */
    public Principal applicationAssessor() {
        var client = "application-assessor";
        var grant = policy.operators().get(client);
        if (grant == null || !grant.permissions().containsAll(Set.of(
                Operation.VALIDATE.permission, Operation.READ.permission)))
            throw new SecurityException("RESOURCE_DENIED");
        return new Principal("system-automatic-qualification", client, null, null, clock.instant().plusSeconds(30),
                Set.of(Operation.VALIDATE.permission, Operation.READ.permission), false, false);
    }

    /** Separate catalog-wide comparison authority. Every active enterprise candidate must
     * pass its live namespace grant or uniqueness evaluation fails closed. */
    public Principal applicationUniqueness() {
        var client = "application-uniqueness";
        var grant = policy.operators().get(client);
        if (grant == null || !grant.permissions().contains(Operation.READ.permission))
            throw new SecurityException("RESOURCE_DENIED");
        return new Principal("system-canonical-uniqueness", client, null, null, clock.instant().plusSeconds(30),
                Set.of(Operation.READ.permission), false, false);
    }

    /** Check the current verifier, token lifetime, signed scope and exact administrative jurisdiction. */
    public void govern(Principal caller, Operation operation, Set<String> resources, UUID correlation) {
        govern(caller, operation, resources, Map.of(), correlation);
    }

    /** Return the live exact Registry read jurisdiction for trusted query planning.
     * An empty optional means unrestricted Registry reads, never administrative identity. */
    public Optional<Set<String>> registryReadResources(Principal caller,UUID correlation) {
        govern(caller,Operation.READ,Set.of(),correlation);
        if (administratorPermission(caller,Operation.READ.permission)) return Optional.empty();
        var grant = operator(caller,Operation.READ.permission);
        if (grant == null) throw new SecurityException("RESOURCE_DENIED");
        return grant.entireRegistry() ? Optional.empty() : Optional.of(grant.resources());
    }

    /** A single request's initial Registry jurisdiction. Every tentative decision
     * still checks token validity and exact resources; projection release performs
     * an independent live grant recheck. */
    public RegistryReadAuthority registryReadAuthority(Principal caller,UUID correlation) {
        govern(caller,Operation.READ,Set.of(),correlation);
        boolean administrator = administratorPermission(caller,Operation.READ.permission);
        var grant = operator(caller,Operation.READ.permission);
        if (grant == null) throw new SecurityException("RESOURCE_DENIED");
        return new RegistryReadAuthority(caller,grant,administrator);
    }

    public final class RegistryReadAuthority {
        private final Principal caller;
        private final RegistryGrant grant;
        private final boolean administrator;
        private RegistryReadAuthority(Principal caller,RegistryGrant grant,boolean administrator) {
            this.caller=caller;
            this.grant=grant;
            this.administrator=administrator;
        }
        public boolean administrator() { return administrator; }
        public Optional<Set<String>> resources() {
            return grant.entireRegistry() ? Optional.empty() : Optional.of(grant.resources());
        }
        public void govern(Set<String> resources,Map<String,String> generatedSources,UUID correlation) {
            boolean allowed = authenticatedContext(caller) && (administrator
                    || caller.scopes.contains(Operation.READ.permission)
                    && grant.permissions().contains(Operation.READ.permission)
                    && grant.covers(resources,generatedSources));
            emit(correlation,allowed ? "AUTHORIZED" : "RESOURCE_DENIED",allowed ? caller : null,
                    null,Operation.READ,allowed && resources.size()==1 ? resources.iterator().next() : null);
            if (!allowed) throw new SecurityException("RESOURCE_DENIED");
        }
    }

    /** A trusted compiler may identify generated subjects by their exactly assigned source.
     * The source itself must be granted; arbitrary URI spelling supplies no jurisdiction. */
    public void govern(Principal caller, Operation operation, Set<String> resources,
            Map<String,String> generatedSources, UUID correlation) {
        boolean valid = authenticatedContext(caller);
        // The live administrator session was verified above for this decision.
        // Rechecking it through operator and administratorPermission would read
        // the protected verifier twice more for every resource in a Providers view.
        boolean administrator = valid && caller.administratorSession != null
                && ApplicationRole.ALL.permissions().contains(operation.permission);
        var grant = !valid ? null : caller.administratorSession != null
                ? administrator ? new RegistryGrant(ApplicationRole.ALL.permissions(), administratorResources, true) : null
                : operator(caller, operation.permission);
        boolean allowed = grant != null && operation.permission.startsWith("registry:")
                && (administrator
                    || caller.scopes.contains(operation.permission) && grant.permissions().contains(operation.permission)
                    && grant.covers(resources, generatedSources));
        emit(correlation, allowed ? "AUTHORIZED" : "RESOURCE_DENIED", valid ? caller : null, null, operation,
                allowed && resources.size() == 1 ? resources.iterator().next() : null);
        if (!allowed) throw new SecurityException("RESOURCE_DENIED");
    }

    /** Revalidate a request-local administrator projection and audit each exact
     * contributing resource set. A single live session check covers this batch;
     * callers must use it only after an initial governed administrator read. */
    public void governAdministratorProjection(Principal caller, Operation operation,
            Collection<Set<String>> resourceSets, UUID correlation) {
        boolean allowed = authenticatedContext(caller) && caller.administratorSession != null
                && operation.permission.startsWith("registry:")
                && ApplicationRole.ALL.permissions().contains(operation.permission);
        if (!allowed) {
            emit(correlation,"RESOURCE_DENIED",null,null,operation,null);
            throw new SecurityException("RESOURCE_DENIED");
        }
        for (var resources : resourceSets) {
            emit(correlation,"AUTHORIZED",caller,null,operation,
                    resources.size() == 1 ? resources.iterator().next() : null);
        }
    }

    /** Recheck a Registry projection against one live grant, then confirm that the
     * grant is still current before releasing the result. Each contributing scope
     * retains its own authorization decision and audit event. */
    public void governRegistryProjection(Principal caller, Operation operation,
            Collection<RegistryProjectionGrant> resourceSets, UUID correlation) {
        if (!operation.permission.startsWith("registry:")) throw new IllegalArgumentException("Registry operation required");
        boolean valid = authenticatedContext(caller);
        var grant = valid ? operator(caller, operation.permission) : null;
        boolean administrator = valid && caller.administratorSession != null
                && ApplicationRole.ALL.permissions().contains(operation.permission);
        for (var resources : resourceSets) {
            boolean allowed = authenticatedContext(caller) && grant != null
                    && (administrator || caller.scopes.contains(operation.permission)
                    && grant.permissions().contains(operation.permission)
                    && grant.covers(resources.resources(), resources.generatedSources()));
            emit(correlation, allowed ? "AUTHORIZED" : "RESOURCE_DENIED", allowed ? caller : null,
                    null, operation, allowed && resources.resources().size() == 1
                            ? resources.resources().iterator().next() : null);
            if (!allowed) throw new SecurityException("RESOURCE_DENIED");
        }
        if (grant == null || !authenticatedContext(caller)
                || !grant.equals(operator(caller, operation.permission))) {
            emit(correlation,"RESOURCE_DENIED",null,null,operation,null);
            throw new SecurityException("RESOURCE_DENIED");
        }
    }

    public record RegistryProjectionGrant(Set<String> resources, Map<String,String> generatedSources) {
        public RegistryProjectionGrant {
            resources = Set.copyOf(resources);
            generatedSources = Map.copyOf(generatedSources);
        }
    }

    /** Recheck a retained business attestation under the issuer and exact local resource grants active now. */
    public boolean eligibleAuthorityIssuer(String issuer,String client,String subject,Set<String> resources) {
        var operator=retainedOperator(issuer,client,subject,Operation.AUTHORITY_ISSUE.permission);
        return (policy.issuer().equals(issuer) || administratorIdentity(issuer,client,subject))
                && operator!=null && !policy.providers().containsKey(client)
                && operator.permissions().contains(Operation.AUTHORITY_ISSUE.permission)
                && (administratorIdentity(issuer,client,subject) || operator.covers(resources,Map.of()));
    }

    /** Require a live reviewer and exact local and signed permission before resolving private state. */
    public ProviderPolicy.Jurisdiction reviewScope(Principal caller, String permission, String revision) {
        return reviewScope(caller,permission,revision,null);
    }

    /** Audit the exact signed and local mapping-review permission. */
    public ProviderPolicy.Jurisdiction reviewScope(Principal caller, String permission, String revision, UUID correlation) {
        var reviewer = authenticatedContext(caller) ? reviewer(caller, permission) : null;
        boolean allowed = reviewer != null && reviewer.enabled() && caller.scopes.contains(permission)
                && reviewer.permissions().contains(permission) && reviewer.revisions().containsKey(revision);
        Operation operation = Arrays.stream(Operation.values()).filter(item -> item.permission.equals(permission))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Invalid review operation"));
        audit(correlation, allowed ? "AUTHORIZED" : "RESOURCE_DENIED",
                authenticatedContext(caller) ? caller : null, null, operation);
        if (!allowed)
            throw new SecurityException("RESOURCE_DENIED");
        return reviewer.revisions().get(revision);
    }

    /** Resolve semantic jurisdiction for ALL from current assignments, never from administrator grants. */
    public ProviderPolicy.Jurisdiction administratorReviewScope(Principal caller, String permission, String revision,
            UUID correlation) {
        if (!administratorPermission(caller, permission)) throw new SecurityException("RESOURCE_DENIED");
        var candidates = configuredJurisdictions(revision);
        boolean allowed = candidates.size() == 1;
        audit(correlation, allowed ? "AUTHORIZED" : "RESOURCE_DENIED", caller, null,
                Arrays.stream(Operation.values()).filter(item -> item.permission.equals(permission)).findFirst().orElseThrow());
        if (!allowed) throw new SecurityException(candidates.isEmpty() ? "MAPPING_POLICY_BINDING_MISSING"
                : "MAPPING_POLICY_BINDING_AMBIGUOUS");
        return candidates.iterator().next();
    }

    private Set<ProviderPolicy.Jurisdiction> configuredJurisdictions(String revision) {
        var candidates = new HashSet<ProviderPolicy.Jurisdiction>();
        var persisted = humanReviewJurisdictions;
        if (persisted != null) candidates.addAll(persisted.apply(revision));
        for (var reviewer : policy.reviewers().values())
            if (reviewer.enabled()) {
                var scope = reviewer.revisions().get(revision);
                if (scope != null) candidates.add(scope);
            }
        if (humanLookup == null && !requireHumanLookup)
            for (var reviewer : policy.humanReviewers().values())
                if (reviewer.enabled()) {
                    var scope = reviewer.revisions().get(revision);
                    if (scope != null) candidates.add(scope);
                }
        return candidates;
    }

    /** Recheck a durable issuer-qualified decision against current independence and restart-activated policy. */
    public boolean eligibleReviewer(String issuer, String client, String subject, String permission,
            ProviderPolicy.Jurisdiction scope, String proposerIssuer, String proposerClient, String proposerSubject) {
        if (administratorIdentity(issuer,client,subject)) return administratorSessions != null
                && ApplicationRole.ALL.permissions().contains(permission)
                && configuredJurisdictions(scope.revision()).equals(Set.of(scope))
                && !sameActor(issuer,client,subject,proposerIssuer,proposerClient,proposerSubject);
        ProviderPolicy.Reviewer reviewer;
        if (policy.humanClient(client) && !client.equals(subject)) {
            var lookup = humanLookup;
            var managed = lookup == null ? Optional.<HumanGrant>empty() : lookup.apply(subject);
            if (lookup != null || requireHumanLookup) {
                if (managed.isEmpty()) return false;
                var grant = managed.get();
                reviewer = new ProviderPolicy.Reviewer(!grant.disabled(), grant.permissions(), grant.reviews(permission));
            } else reviewer = policy.humanReviewers().get(subject);
        } else reviewer = policy.humanClient(client) ? null : policy.reviewers().get(client);
        var provider = policy.providers().get(client);
        return policy.issuer().equals(issuer) && reviewer != null && reviewer.enabled()
                && reviewer.permissions().contains(permission) && scope.equals(reviewer.revisions().get(scope.revision()))
                && (provider == null || !scope.owner().equals(provider.provider()))
                && !sameActor(issuer,client,subject,proposerIssuer,proposerClient,proposerSubject);
    }

    /** Return the exact discovery jurisdiction of a live consumer. The authenticated client can
     * also have a provider role, but its provider namespaces never contribute discovery rights. */
    public Set<String> discoveryResources(Principal caller, UUID correlation) {
        return discoveryResources(caller,false,correlation);
    }

    /** Catalog access additionally requires the explicit administrative availability override. */
    public Set<String> discoveryResources(Principal caller, boolean includeUnavailable, UUID correlation) {
        return discoveryGrant(caller,includeUnavailable,correlation).resources();
    }

    /** Return the authenticated consumer's startup grant, including locally attested usage attributes. */
    public ProviderPolicy.ConsumerGrant discoveryGrant(Principal caller, boolean includeUnavailable, UUID correlation) {
        return consumerGrant(caller, "discovery:read", includeUnavailable, correlation);
    }

    /** Test one verified operation for private catalog selection without accessing resources. */
    public boolean permitsConsumer(Principal caller, String permission) {
        return administratorPermission(caller, permission)
                || caller != null && caller.scopes.contains(permission) && hasLocalConsumerPermission(caller, permission);
    }

    /**
     * Determines whether the verified identity has an enabled local operation grant.
     * The MCP transport uses this local decision to distinguish a missing token scope
     * from a local denial when constructing a challenge. Execution also requires
     * the corresponding signed scope through permitsConsumer or consumerGrant.
     */
    public boolean hasLocalConsumerPermission(Principal caller, String permission) {
        if (!ProviderPolicy.CONSUMER_PERMISSIONS.contains(permission) || !authenticatedContext(caller)) return false;
        var grant = consumer(caller, permission);
        return grant != null && grant.enabled() && grant.permissions().contains(permission);
    }

    /** Require the same signed and locally assigned permission at application dispatch. */
    public ProviderPolicy.ConsumerGrant consumerGrant(Principal caller, String permission, boolean includeUnavailable, UUID correlation) {
        if (!ProviderPolicy.CONSUMER_PERMISSIONS.contains(permission)) throw new IllegalArgumentException("Invalid consumer operation");
        boolean valid = authenticatedContext(caller);
        var grant = valid ? consumer(caller, permission) : null;
        if (valid && grant == null) audit(correlation, "UNKNOWN_CONSUMER", caller, null, null);
        boolean allowed = grant != null && grant.enabled() && (administratorPermission(caller, permission)
                || caller.scopes.contains(permission))
                && grant.permissions().contains(permission) && (!includeUnavailable || grant.allowUnavailable());
        audit(correlation, permission.substring(0, permission.indexOf(':')).toUpperCase(java.util.Locale.ROOT)
                + (allowed ? "_AUTHORIZED" : "_DENIED"), valid ? caller : null, null,
                Arrays.stream(Operation.values()).filter(item -> item.permission.equals(permission)).findFirst().orElseThrow());
        if (!allowed) throw new SecurityException("RESOURCE_DENIED");
        return grant;
    }

    /** Stable representation of active local grants for conservative approval invalidation. */
    public String registryPolicyIdentity(Map<String,String> owners) {
        return registryPolicyIdentity(owners, null);
    }

    /** Identity for one publication's provider and shared application authorities. */
    public String registryPublicationPolicyIdentity(Map<String,String> owners, String providerClient) {
        return registryPolicyIdentity(owners, java.util.Objects.requireNonNull(providerClient));
    }

    private String registryPolicyIdentity(Map<String,String> owners, String providerClient) {
        var facts = new ArrayList<List<String>>();
        facts.add(List.of("issuer", policy.issuer(), policy.audience()));
        if (providerClient == null && (policy.webClient().isPresent() || policy.desktopClient().isPresent()))
            facts.add(List.of("interactive-clients-v1",
                policy.webClient().orElse(""), policy.desktopClient().orElse("")));
        new TreeMap<>(policy.providers()).forEach((client, grant) -> {
            if (providerClient != null && !providerClient.equals(client)) return;
            facts.add(List.of("provider", client, grant.provider(), Boolean.toString(grant.enabled())));
            facts.add(List.copyOf(new TreeSet<>(grant.permissions())));
            facts.add(List.copyOf(new TreeSet<>(grant.namespaces())));
        });
        new TreeMap<>(policy.operators()).forEach((client, grant) -> {
            if (providerClient != null && !Set.of("application-assessor", "application-publisher",
                    "application-uniqueness").contains(client)) return;
            facts.add(List.of("operator", client));
            facts.add(List.copyOf(new TreeSet<>(grant.permissions())));
            facts.add(List.copyOf(new TreeSet<>(grant.resources())));
        });
        policy.automatic().ifPresent(rule -> {
            facts.add(List.of("automatic-application-v1", Boolean.toString(rule.enabled()), rule.provider(), rule.composition()));
            facts.add(List.copyOf(new TreeSet<>(rule.resources())));
        });
        String scopedProvider = providerClient == null ? null : java.util.Optional.ofNullable(
                policy.providers().get(providerClient)).map(ProviderPolicy.Grant::provider).orElse("");
        new TreeMap<>(owners).forEach((resource, provider) -> {
            if (scopedProvider == null || scopedProvider.equals(provider))
                facts.add(List.of("owner", resource, provider));
        });
        var canonical = new StringBuilder("manual-additions-v1:");
        for (var fact : facts) {
            canonical.append(fact.size()).append(':');
            for (String value : fact) canonical.append(value.length()).append(':').append(value);
        }
        try {
            return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    /** Check administrative scope for the fixed, conformant initial-application approval rule. */
    public boolean permitsAutomaticApplication(String provider, String composition, Set<String> affected) {
        return policy.automatic().filter(rule -> rule.enabled() && rule.provider().equals(provider)
                && rule.composition().equals(composition) && rule.resources().containsAll(affected)).isPresent();
    }

    /** Recheck a historical intake client against the active startup policy without reviving its token. */
    public void requireSubmitter(String issuer, String client, String provider, Set<String> affected) {
        var grant = policy.providers().get(client);
        if (!policy.issuer().equals(issuer) || policy.humanClient(client) || grant == null || !grant.enabled() || !grant.provider().equals(provider)
                || !grant.permissions().contains("registration:submit") || affected.stream().anyMatch(
                    id -> grant.namespaces().stream().noneMatch(id::startsWith)))
            throw new SecurityException("RESOURCE_DENIED");
    }

    /** Recheck a retained import owner or submitter under the active installation policy. */
    public void requireImporter(String issuer, String client, String provider, Set<String> resources) {
        requireSubmitter(issuer,client,provider,resources);
        if (!policy.providers().get(client).permissions().containsAll(Set.of("integration:read","integration:write")))
            throw new SecurityException("RESOURCE_DENIED");
    }

    /** Recheck the asserting owner's concept lookup entitlement independently of the submitter. */
    public void requireAssertionReader(String client) {
        var consumer = policy.consumers().get(client);
        if (consumer == null || !consumer.enabled() || !consumer.permissions().contains("concepts:read"))
            throw new SecurityException("RESOURCE_DENIED");
    }

    /** Verify exact current review jurisdiction and independence of both signed actor identities. */
    public void requireImportOperator(String issuer, String client, String subject, Operation operation,
            Set<String> resources, String owner, Set<String> ownerClients, Set<String> ownerSubjects) {
        requireImportOperator(issuer, client, subject, operation, resources, Map.of(), owner,
                ownerClients, ownerSubjects);
    }

    /** Recheck a retained reviewer against source-scoped compiler subjects and independence. */
    public void requireImportOperator(String issuer, String client, String subject, Operation operation,
            Set<String> resources, Map<String,String> generatedSources, String owner,
            Set<String> ownerClients, Set<String> ownerSubjects) {
        if ("application-approver".equals(client)
                && !applicationApprover().subject().equals(subject)) throw new SecurityException("RESOURCE_DENIED");
        var operator = retainedOperator(issuer,client,subject,operation.permission);
        var provider = policy.providers().get(client);
        boolean administrator = administratorIdentity(issuer,client,subject);
        if (!(issuer.equals(policy.issuer()) || administrator) || operator == null || !operator.permissions().contains(operation.permission)
                || !administrator && !operator.covers(resources, generatedSources)
                || (!policy.humanClient(client) && ownerClients.contains(client)) || ownerSubjects.contains(subject)
                || provider != null && owner.equals(provider.provider())) throw new SecurityException("RESOURCE_DENIED");
    }

    private static boolean scopedResources(Set<String> grants, Set<String> resources,
            Map<String,String> generatedSources) {
        return resources.stream().allMatch(resource -> grants.contains(resource)
                || generatedSources.containsKey(resource)
                && resource.startsWith(generatedSources.get(resource) + ":published:")
                && grants.contains(generatedSources.get(resource)));
    }

    private String permission(Principal principal, Operation operation) {
        if (!authenticatedContext(principal)) {
            return "INVALID_CONTEXT";
        }
        var grant = principal.human || policy.humanClient(principal.client) ? null : policy.providers().get(principal.client);
        String code;
        if (grant == null) code = "UNKNOWN_PROVIDER";
        else if (!grant.enabled()) code = "DISABLED_PROVIDER";
        else if ((operation == Operation.IMPORT_READ || operation == Operation.IMPORT_WRITE) && !principal.providerAudience)
            code = "INVALID_CONTEXT";
        else if (operation == null || !principal.scopes.contains(operation.permission) ||
                !grant.permissions().contains(operation.permission)) code = "INSUFFICIENT_PERMISSION";
        else code = "AUTHORIZED";
        return code;
    }

    private Optional<String> decision(Principal principal, Operation operation, UUID correlation, String code, String resource) {
        if ("INVALID_CONTEXT".equals(code)) principal = null;
        var grant = principal == null || principal.human || policy.humanClient(principal.client)
                ? null : policy.providers().get(principal.client);
        String provider = grant == null ? null : grant.provider();
        if (operation != Operation.HEARTBEAT) {
            emit(correlation, code, principal, provider, operation, "AUTHORIZED".equals(code) ? resource : null);
        } else if (!"AUTHORIZED".equals(code)) runtimeEvent(RuntimeEvent.RENEWAL_DENIED,provider);
        return "AUTHORIZED".equals(code) ? Optional.of(provider) : Optional.empty();
    }

    private static boolean matchesOwnership(Operation operation, Ownership owner, String provider) {
        if (operation == Operation.CREATE) return owner == Absent.CONFIRMED;
        return owner instanceof Owned existing && provider.equals(existing.provider());
    }

    private void audit(UUID correlation, String code, Principal principal, String provider, Operation operation) {
        emit(correlation, code, principal, provider, operation, null);
    }

    private void emit(UUID correlation, String code, Principal principal, String provider, Operation operation, String resource) {
        sink.accept(new AuditEvent(UUID.randomUUID(), clock.instant(), correlation, code,
                principal == null ? null : principal.issuer(), principal == null ? null : principal.subject,
                principal == null ? null : principal.client,
                provider, operation, resource));
    }
}
