// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import java.net.URI;
import java.util.Optional;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.Tag;

/** Versioned, non-secret local administration policy read from installation YAML. */
public record AdminPolicy(boolean bootstrap, String verifierFile, Optional<String> webOrigin) {
    static AdminPolicy parse(Node node) {
        var fields = Intent.mapping(node, "administration", "version", "bootstrap", "verifier-file", "web-origin");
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
        return new AdminPolicy(bootstrap, file, origin);
    }
}
