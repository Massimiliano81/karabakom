// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import java.io.IOException;
import java.nio.file.Path;
import org.karabakom.discovery.DiscoveryHttp;
import org.karabakom.integration.IntegrationManagement;
import org.karabakom.integration.IntegrationProfile;
import org.karabakom.registration.RegistrationHttp;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.setup.Installation;

/** Combined installation entry point. Registration retains sole ownership of the store,
 * verifier, REST listener and runtime routes. Both connectors share the installation TLS identity
 * and verifier. Each transport selects its own configured audience before dispatch. */
public final class McpApplication {
    private McpApplication() {}

    /** Starts the installation using the same directory, port and https arguments as discovery. */
    public static void main(String[] args) throws IOException {
        if (args.length != 3 || !"https".equals(args[2]))
            throw new IllegalArgumentException("Expected installation, port and https");
        var installation = new Installation(Path.of(args[0]));
        org.karabakom.setup.McpPolicy policy;
        try {
            policy = installation.mcpPolicy();
        } catch (IOException | RuntimeException invalid) {
            org.slf4j.LoggerFactory.getLogger("org.karabakom.security.audit").atError()
                    .addKeyValue("code", "INVALID_CONFIGURATION").log("MCP configuration rejected");
            throw new IOException("Invalid installation security configuration");
        }
        if (policy.enabled() && policy.port() == Integer.parseInt(args[1]))
            throw new IllegalArgumentException("MCP and REST require separate ports");
        var profile = IntegrationProfile.load(Path.of(args[0]));
        RegistrationHttp.startDiscovery(args, SemanticRegistry::new, DiscoveryHttp.routes(installation),
                policy.enabled() ? (tls, verifier, search) -> McpListener.start(policy, tls, verifier, search)::close : null,
                profile == null ? null : service -> IntegrationManagement.attach(service,profile));
    }
}
