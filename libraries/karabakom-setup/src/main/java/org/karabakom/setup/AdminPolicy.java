// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.net.URI;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.yaml.snakeyaml.nodes.SequenceNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.Tag;

/** Versioned, non-secret local administration policy read from installation YAML. */
public record AdminPolicy(boolean bootstrap, String verifierFile, Optional<String> webOrigin, Set<String> oidcTestHosts) {
    /** Preserve construction for existing installations and tests. */
    public AdminPolicy(boolean bootstrap, String verifierFile, Optional<String> webOrigin) {
        this(bootstrap, verifierFile, webOrigin, Set.of());
    }

    public AdminPolicy { oidcTestHosts = Set.copyOf(oidcTestHosts); }

    static AdminPolicy parse(Node node) {
        var fields = Intent.mapping(node, "administration", "version", "bootstrap", "verifier-file", "web-origin", "oidc-test-hosts");
        if (!"1".equals(Intent.scalar(fields.get("version"), Tag.INT, "administration.version")))
            throw new IllegalArgumentException("Unsupported administration.version");
        boolean bootstrap = Intent.bool(fields.get("bootstrap"), "administration.bootstrap");
        String file = Intent.scalar(fields.get("verifier-file"), Tag.STR, "administration.verifier-file");
        if (!file.matches("[A-Za-z0-9_-]+[.]json")) throw new IllegalArgumentException("Invalid verifier filename");
        Optional<String> origin = Optional.ofNullable(fields.get("web-origin"))
                .map(value -> Intent.scalar(value, Tag.STR, "administration.web-origin"));
        origin.ifPresent(value -> {
            var uri = URI.create(value);
            if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getRawQuery() != null || uri.getFragment() != null || !"".equals(uri.getPath()))
                throw new IllegalArgumentException("Invalid administration.web-origin");
        });
        var hosts = new TreeSet<String>();
        if (fields.containsKey("oidc-test-hosts")) {
            if (!(fields.get("oidc-test-hosts") instanceof SequenceNode sequence) || sequence.getValue().size() > 16)
                throw new IllegalArgumentException("Invalid OIDC test host allowlist");
            for (Node entry : sequence.getValue()) {
                String host = Intent.scalar(entry, Tag.STR, "oidc-test-hosts");
                if (!host.equals(host.toLowerCase(java.util.Locale.ROOT)) || host.length() > 259
                        || !host.matches("[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?(?::[0-9]{1,5})?") || host.contains("..")
                        || !hosts.add(host)) throw new IllegalArgumentException("Invalid OIDC test host allowlist");
                int separator = host.lastIndexOf(':');
                if (separator >= 0 && (Integer.parseInt(host.substring(separator + 1)) < 1
                        || Integer.parseInt(host.substring(separator + 1)) > 65535))
                    throw new IllegalArgumentException("Invalid OIDC test port");
            }
        }
        return new AdminPolicy(bootstrap, file, origin, hosts);
    }
}
