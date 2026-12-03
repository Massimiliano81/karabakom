// SPDX-License-Identifier: Apache-2.0
package org.karabakom.setup;

import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.Tag;

/** Version-one installation settings for the optional HTTPS listener. The installation
 * reader validates the complete section even when disabled. This value confers no
 * permission to call application services and holds no credentials or runtime owners. */
public record McpPolicy(boolean enabled, String bind, int port, String endpoint,
                        int requestBytes, int idleMillis, int stopMillis, java.net.URI resourceUri) {
    /** Restrict the endpoint to literal path segments and bound connector resource consumption. */
    public McpPolicy {
        if (bind == null || bind.isBlank() || !bind.equals(bind.strip()) || port < 1 || port > 65535)
            throw new IllegalArgumentException("Invalid mcp bind or port");
        if (endpoint == null || !endpoint.matches("(/[A-Za-z0-9_-]+)+") || endpoint.length() > 256)
            throw new IllegalArgumentException("Invalid mcp endpoint");
        if (enabled && resourceUri == null)
            throw new IllegalArgumentException("Enabled MCP requires resource-uri");
        if (resourceUri != null && (!"https".equals(resourceUri.getScheme()) || resourceUri.getHost() == null
                || resourceUri.getRawUserInfo() != null || resourceUri.getRawQuery() != null
                || resourceUri.getRawFragment() != null || !endpoint.equals(resourceUri.getRawPath())
                || resourceUri.getPort() == 0 || resourceUri.getPort() > 65535
                || resourceUri.getRawAuthority().endsWith(":")))
            throw new IllegalArgumentException("Invalid MCP resource-uri");
        if (requestBytes < 1 || requestBytes > 1048576 || idleMillis < 1 || idleMillis > 60000 ||
                stopMillis < 1 || stopMillis > 30000)
            throw new IllegalArgumentException("Invalid mcp resource limits");
    }

    static McpPolicy parse(Node node) {
        if (node == null) return new McpPolicy(false, "127.0.0.1", 8444, "/mcp", 65536, 15000, 5000, null);
        var fields = Intent.mapping(node, "mcp", "version", "enabled", "bind", "port", "endpoint",
                "request-bytes", "idle-millis", "stop-millis", "resource-uri");
        if (!Intent.scalar(fields.get("version"), Tag.INT, "mcp.version").equals("1"))
            throw new IllegalArgumentException("Unsupported mcp.version");
        var defaults = parse(null);
        java.util.function.BiFunction<String,Integer,Integer> number = (key, fallback) -> fields.containsKey(key)
                ? Integer.parseInt(Intent.scalar(fields.get(key), Tag.INT, "mcp." + key)) : fallback;
        return new McpPolicy(fields.containsKey("enabled") && Intent.bool(fields.get("enabled"), "mcp.enabled"),
                fields.containsKey("bind") ? Intent.scalar(fields.get("bind"), Tag.STR, "mcp.bind") : defaults.bind(),
                number.apply("port", defaults.port()),
                fields.containsKey("endpoint") ? Intent.scalar(fields.get("endpoint"), Tag.STR, "mcp.endpoint") : defaults.endpoint(),
                number.apply("request-bytes", defaults.requestBytes()), number.apply("idle-millis", defaults.idleMillis()),
                number.apply("stop-millis", defaults.stopMillis()), fields.containsKey("resource-uri")
                        ? java.net.URI.create(Intent.scalar(fields.get("resource-uri"), Tag.STR, "mcp.resource-uri")) : null);
    }
}
