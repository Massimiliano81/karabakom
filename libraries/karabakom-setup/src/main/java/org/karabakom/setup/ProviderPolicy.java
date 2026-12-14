// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import org.yaml.snakeyaml.nodes.*;
import static org.karabakom.setup.Intent.*;

/** Installation-time projection of security version 1. Parsing shares the setup
 * reader so a malformed policy also fails installation inspection. These values
 * describe administrative intent and contain neither credentials nor authenticated
 * identities. Parsed collections are immutable and may be shared across requests. */
public record ProviderPolicy(String issuer, String audience, int skewSeconds, Path jwks, Map<String, Grant> providers,
        Map<String, Operator> operators, Optional<Automatic> automatic, Map<String, ConsumerGrant> consumers,
        Map<String, Reviewer> reviewers) {
    /** Operations assignable to a machine consumer by an installation administrator. */
    public static final Set<String> CONSUMER_PERMISSIONS = Set.of("discovery:read", "concepts:read", "describe:read");

    /** Retain the constructor used by installations without mapping review. */
    public ProviderPolicy(String issuer, String audience, int skewSeconds, Path jwks, Map<String, Grant> providers,
            Map<String, Operator> operators, Optional<Automatic> automatic, Map<String, ConsumerGrant> consumers) {
        this(issuer, audience, skewSeconds, jwks, providers, operators, automatic, consumers, Map.of());
    }

    /** Exact directed jurisdiction. The literal absent denotes an endpoint without a role. */
    public record Jurisdiction(String mapping, String revision, String owner, String source, String target,
            String sourceRole, String targetRole, String context, String policy, Set<String> dependencies) {
        public Jurisdiction {
            dependencies = dependencies == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(dependencies));
            if (dependencies.size() > 64 || dependencies.stream().anyMatch(id -> !resourceId(id)))
                throw new IllegalArgumentException("Invalid review dependencies");
        }
        /** Original designation-only jurisdiction. */
        public Jurisdiction(String mapping, String revision, String owner, String source, String target,
                String sourceRole, String targetRole, String context, String policy) {
            this(mapping,revision,owner,source,target,sourceRole,targetRole,context,policy,Set.of());
        }
    }

    /** One exact jurisdiction per revision and authenticated local client. */
    public record Reviewer(boolean enabled, Set<String> permissions, Map<String,Jurisdiction> revisions) {
        public Reviewer { permissions = Set.copyOf(permissions); revisions = Map.copyOf(revisions); }
    }

    /** Consumer grants name every enterprise resource whose identity may be projected.
     * Principals are resolved under the configured issuer at service startup. */
    public record ConsumerGrant(boolean enabled, Set<String> permissions, Set<String> resources, boolean allowUnavailable,
                                String organization,String category,Set<String> mappingReviewRevisions) {
        /** Legacy consumers have no public review projection. */
        public ConsumerGrant(boolean enabled,Set<String> permissions,Set<String> resources,boolean allowUnavailable,
                String organization,String category) {
            this(enabled,permissions,resources,allowUnavailable,organization,category,Set.of());
        }
        /** Construct a consumer without any attested usage attributes. */
        public ConsumerGrant(boolean enabled,Set<String> permissions,Set<String> resources,boolean allowUnavailable) {
            this(enabled,permissions,resources,allowUnavailable,null,null);
        }
        public ConsumerGrant {
            mappingReviewRevisions=Set.copyOf(mappingReviewRevisions);
            if (!resources.containsAll(mappingReviewRevisions) || mappingReviewRevisions.size()>16)
                throw new IllegalArgumentException("Invalid consumer mapping review scope");
            permissions = Set.copyOf(permissions);
            resources = Set.copyOf(resources);
            for (String id : new String[]{organization,category})
                if (id!=null && (id.length()>512 || !id.matches("urn:[A-Za-z0-9:_-]+")))
                    throw new IllegalArgumentException("Invalid consumer usage designation");
        }
    }

    /** Retains the existing provider and operator policy construction contract. */
    public ProviderPolicy(String issuer, String audience, int skewSeconds, Path jwks, Map<String, Grant> providers,
            Map<String, Operator> operators, Optional<Automatic> automatic) {
        this(issuer, audience, skewSeconds, jwks, providers, operators, automatic, Map.of());
    }
    /** Version-one automatic policy permits only an initial application and its first revision. */
    public record Automatic(boolean enabled, String provider, String composition, Set<String> resources) {
        public Automatic { resources = Set.copyOf(resources); }
    }
    /** Grants to a machine reviewer for exact resources and operation names. */
    public record Operator(Set<String> permissions, Set<String> resources) {
        public Operator { permissions = Set.copyOf(permissions); resources = Set.copyOf(resources); }
    }

    /** Existing provider-only configurations use the manual, deny-by-default registry. */
    public ProviderPolicy(String issuer, String audience, int skewSeconds, Path jwks, Map<String, Grant> providers) {
        this(issuer, audience, skewSeconds, jwks, providers, Map.of(), Optional.empty());
    }
    /** Explicit local grants indexed by the authenticated client within the installation issuer. */
    public record Grant(String provider, boolean enabled, Set<String> permissions, Set<String> namespaces) {
        /** Freeze administrator grants. */
        public Grant { permissions = Set.copyOf(permissions); namespaces = Set.copyOf(namespaces); }
    }

    /** Freeze the principal index. */
    public ProviderPolicy { providers = Map.copyOf(providers); operators = Map.copyOf(operators); consumers = Map.copyOf(consumers); reviewers = Map.copyOf(reviewers); }

    /** Read a protected installation, rejecting absent security configuration. */
    public static ProviderPolicy require(Path yaml) throws IOException {
        try {
            return Intent.configuration(yaml).security().orElseThrow(() -> new IllegalArgumentException("Missing security"));
        } catch (org.yaml.snakeyaml.error.YAMLException invalid) {
            // YAML diagnostics can contain a source excerpt, including rejected credentials.
            throw new IllegalArgumentException("Invalid YAML syntax or disallowed tag in installation configuration");
        }
    }

    static ProviderPolicy parse(Node node, Path yaml) {
        var policy = mapping(node, "security", "version", "authentication", "authorization");
        if (!"1".equals(scalar(policy.get("version"), Tag.INT, "security.version")))
            throw new IllegalArgumentException("Unsupported security.version");
        var auth = mapping(policy.get("authentication"), "authentication", "type", "issuer-uri", "audience",
                "principal-claim", "jwks-file", "clock-skew-seconds", "web-public-client-id", "desktop-public-client-id");
        for (String client : List.of("web-public-client-id", "desktop-public-client-id"))
            if (auth.containsKey(client) && !field(auth, client).matches("[A-Za-z0-9._~-]{1,128}"))
                throw new IllegalArgumentException("Invalid public client identifier");
        if (!field(auth,"type").equals("oauth2-jwt") || !field(auth,"principal-claim").equals("client_id"))
            throw new IllegalArgumentException("Expected oauth2-jwt and client_id");
        String issuer = field(auth,"issuer-uri");
        var uri = URI.create(issuer);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getRawQuery() != null || uri.getFragment() != null)
            throw new IllegalArgumentException("Expected HTTPS issuer-uri");
        String skew = auth.containsKey("clock-skew-seconds")
                ? scalar(auth.get("clock-skew-seconds"), Tag.INT, "clock-skew-seconds") : "0";
        if (!skew.matches("[0-9]|[12][0-9]|30"))
            throw new IllegalArgumentException("Expected clock-skew-seconds between 0 and 30");
        String file = field(auth,"jwks-file");
        if (!file.matches("[A-Za-z0-9_-]+[.]json")) throw new IllegalArgumentException("Expected local JWKS filename");
        String audience = field(auth,"audience");
        if (!audience.matches("[!-~]{1,256}")) throw new IllegalArgumentException("Invalid audience");
        var acl = mapping(policy.get("authorization"), "authorization", "providers", "operators", "reviewers", "consumers", "automatic-application-v1");
        Map<String, Grant> providers = new HashMap<>();
        Set<String> allocated = new HashSet<>();
        mapping(acl.get("providers"), "providers").forEach((id, config) -> {
            var grant = mapping(config, "provider", "principal", "enabled", "permissions", "allowed-resource-namespaces");
            String principal = field(grant, "principal");
            if (!identifier(id) || !identifier(principal)) throw new IllegalArgumentException("Invalid provider or principal");
            var permissions = strings(grant, "permissions");
            if (!Set.of("integration:read","integration:write","registration:submit","registration:read","registration:context:read",
                    "runtime:register","runtime:heartbeat","runtime:deregister","runtime:read").containsAll(permissions))
                throw new IllegalArgumentException("Unknown provider permission");
            var namespaces = strings(grant, "allowed-resource-namespaces");
            for (String ns : namespaces) {
                if (ns.length() > 511 || !ns.matches("urn:[a-z0-9][a-z0-9-]{0,30}[a-z0-9]:(?:[A-Za-z0-9_-]+:)*") ||
                        allocated.stream().anyMatch(old -> old.startsWith(ns) || ns.startsWith(old)))
                    throw new IllegalArgumentException("Invalid or overlapping provider namespace");
                allocated.add(ns);
            }
            if (providers.put(principal, new Grant(id, bool(grant.get("enabled"), "enabled"), permissions, namespaces)) != null)
                throw new IllegalArgumentException("Ambiguous principal mapping");
        });
        Map<String,Operator> operators = new HashMap<>();
        if (acl.containsKey("operators")) mapping(acl.get("operators"), "operators").forEach((client, config) -> {
            if (!identifier(client) || providers.containsKey(client)) throw new IllegalArgumentException("Ambiguous operator");
            var grant = mapping(config, "operator", "permissions", "resources");
            var permissions = strings(grant, "permissions");
            if (!Set.of("registry:read", "registry:validate", "registry:approve", "registry:publish",
                    "registry:reject", "registry:withdraw", "registry:declaration", "registry:authority:read", "registry:authority:issue",
                    "registry:authority:publish", "registry:authority:invalidate").containsAll(permissions)) throw new IllegalArgumentException("Unknown registry permission");
            var resources = exactResources(grant);
            operators.put(client, new Operator(permissions, resources));
        });
        Map<String,ConsumerGrant> consumers = new HashMap<>();
        if (acl.containsKey("consumers")) mapping(acl.get("consumers"), "consumers").forEach((client, config) -> {
            if (!identifier(client)) throw new IllegalArgumentException("Invalid consumer principal");
            var grant = mapping(config, "consumer", "enabled", "permissions", "resources", "allow-unavailable","organization","consumer-category","mapping-review-revisions");
            var permissions = strings(grant, "permissions");
            if (!CONSUMER_PERMISSIONS.containsAll(permissions)) throw new IllegalArgumentException("Unknown consumer permission");
            var resources = exactResources(grant);
            if (resources.size() > 256) throw new IllegalArgumentException("Discovery resource limit");
            consumers.put(client, new ConsumerGrant(bool(grant.get("enabled"), "enabled"), permissions, resources,
                    grant.containsKey("allow-unavailable") && bool(grant.get("allow-unavailable"),"allow-unavailable"),
                    grant.containsKey("organization") ? field(grant,"organization") : null,
                    grant.containsKey("consumer-category") ? field(grant,"consumer-category") : null,
                    grant.containsKey("mapping-review-revisions") ? strings(grant,"mapping-review-revisions") : Set.of()));
        });
        Optional<Automatic> automatic = Optional.empty();
        if (acl.containsKey("automatic-application-v1")) {
            var rule = mapping(acl.get("automatic-application-v1"), "automatic-application-v1",
                    "enabled", "provider", "composition", "resources");
            String provider = field(rule, "provider");
            String composition = field(rule, "composition");
            if (!identifier(provider) || !composition.matches("[a-f0-9]{64}"))
                throw new IllegalArgumentException("Invalid automatic approval policy");
            automatic = Optional.of(new Automatic(bool(rule.get("enabled"), "enabled"), provider, composition,
                    exactResources(rule)));
        }
        Map<String,Reviewer> reviewers = new HashMap<>();
        if (acl.containsKey("reviewers")) mapping(acl.get("reviewers"), "reviewers").forEach((client, config) -> {
            if (!identifier(client)) throw new IllegalArgumentException("Invalid reviewer principal");
            var grant = mapping(config, "reviewer", "enabled", "permissions", "revisions");
            var permissions = strings(grant, "permissions");
            if (!Set.of("mapping:review:read","mapping:review:approve","mapping:review:reject","mapping:review:revoke")
                    .containsAll(permissions)) throw new IllegalArgumentException("Unknown review permission");
            var revisions = new HashMap<String,Jurisdiction>();
            mapping(grant.get("revisions"), "revisions").forEach((revision, nodeValue) -> {
                var j = mapping(nodeValue,"review jurisdiction","mapping","owner","source","target","source-role",
                        "target-role","context","policy","dependencies");
                var scope = new Jurisdiction(field(j,"mapping"), revision, field(j,"owner"), field(j,"source"),
                        field(j,"target"), field(j,"source-role"), field(j,"target-role"), field(j,"context"), field(j,"policy"),
                        j.containsKey("dependencies") ? strings(j,"dependencies") : Set.of());
                if (!identifier(scope.owner()) || List.of(scope.mapping(),revision,scope.source(),scope.target(),scope.context(),
                        scope.policy()).stream().anyMatch(s -> !resourceId(s)) || List.of(scope.sourceRole(),scope.targetRole())
                        .stream().anyMatch(s -> !s.equals("absent") && !resourceId(s)))
                    throw new IllegalArgumentException("Invalid exact review jurisdiction");
                revisions.put(revision,scope);
            });
            reviewers.put(client,new Reviewer(bool(grant.get("enabled"),"enabled"),permissions,revisions));
        });
        // The policy governing a revision is an installation fact shared by all reviewer grants.
        var policies = new HashMap<String,String>();
        for (var reviewer : reviewers.values()) {
            for (var scope : reviewer.revisions().values()) {
                String prior = policies.putIfAbsent(scope.revision(),scope.policy());
                if (prior != null && !prior.equals(scope.policy()))
                    throw new IllegalArgumentException("Ambiguous mapping review policy");
            }
        }
        return new ProviderPolicy(issuer, audience, Integer.parseInt(skew), yaml.toAbsolutePath().resolveSibling(file), providers, operators, automatic, consumers, reviewers);
    }

    private static Set<String> exactResources(Map<String,Node> config) {
        var resources = strings(config, "resources");
        if (resources.isEmpty() || resources.stream().anyMatch(id -> !id.matches("urn:[A-Za-z0-9:_-]+") || id.length() > 512))
            throw new IllegalArgumentException("Invalid registry resource scope");
        return resources;
    }

    private static boolean resourceId(String id) { return id.length() <= 512 && id.matches("urn:[A-Za-z0-9:_-]+"); }

    private static boolean identifier(String value) { return value.matches("[A-Za-z0-9_-]{1,128}"); }

    private static String field(Map<String,Node> map, String key) { return scalar(map.get(key), Tag.STR, key); }

    private static Set<String> strings(Map<String,Node> map, String key) {
        if (!(map.get(key) instanceof SequenceNode list) || !Tag.SEQ.equals(list.getTag()))
            throw new IllegalArgumentException("Expected sequence for " + key);
        var values = new HashSet<String>();
        for (var item : list.getValue())
            if (!values.add(scalar(item, Tag.STR, key))) throw new IllegalArgumentException("Duplicate " + key);
        return values;
    }
}
