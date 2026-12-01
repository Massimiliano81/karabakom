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
        Map<String, Operator> operators, Optional<Automatic> automatic) {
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
    public ProviderPolicy { providers = Map.copyOf(providers); operators = Map.copyOf(operators); }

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
                "principal-claim", "jwks-file", "clock-skew-seconds");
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
        var acl = mapping(policy.get("authorization"), "authorization", "providers", "operators", "automatic-application-v1");
        Map<String, Grant> providers = new HashMap<>();
        Set<String> allocated = new HashSet<>();
        mapping(acl.get("providers"), "providers").forEach((id, config) -> {
            var grant = mapping(config, "provider", "principal", "enabled", "permissions", "allowed-resource-namespaces");
            String principal = field(grant, "principal");
            if (!identifier(id) || !identifier(principal)) throw new IllegalArgumentException("Invalid provider or principal");
            var permissions = strings(grant, "permissions");
            if (!Set.of("registration:submit","registration:read","registration:context:read").containsAll(permissions))
                throw new IllegalArgumentException("Unknown registration permission");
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
                    "registry:reject", "registry:withdraw", "registry:declaration").containsAll(permissions)) throw new IllegalArgumentException("Unknown registry permission");
            var resources = exactResources(grant);
            operators.put(client, new Operator(permissions, resources));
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
        return new ProviderPolicy(issuer, audience, Integer.parseInt(skew), yaml.toAbsolutePath().resolveSibling(file), providers, operators, automatic);
    }

    private static Set<String> exactResources(Map<String,Node> config) {
        var resources = strings(config, "resources");
        if (resources.isEmpty() || resources.stream().anyMatch(id -> !id.matches("urn:[A-Za-z0-9:_-]+") || id.length() > 512))
            throw new IllegalArgumentException("Invalid registry resource scope");
        return resources;
    }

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
