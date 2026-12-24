// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.nio.file.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.IdentityProviderConfiguration;
import org.karabakom.setup.ProviderPolicy;

/** Offline activation of a staged Identity Provider candidate.
 * The server must be stopped; this command never initializes semantic storage. */
public final class IdentityProviderActivation {
    private IdentityProviderActivation() {}

    /** Validate trusted local keys, activate YAML and setup lock, then require explicit store initialization if new. */
    public static void main(String[] args) throws Exception {
        boolean mcp = args.length == 2 && "--mcp".equals(args[1]);
        if (args.length != 1 && !mcp) throw new IllegalArgumentException("Usage: IdentityProviderActivation DIR [--mcp]");
        Path directory = Path.of(args[0]).toAbsolutePath().normalize();
        var configuration = new IdentityProviderConfiguration(directory);
        try (var guard = configuration.claimRuntime()) {
            var state = configuration.read();
            if (state.pending() == null || state.conflict() || state.cleanupRequired())
                throw new IllegalArgumentException("No current pending configuration");
            if (mcp) {
                var blockers = configuration.mcpBlockers(true);
                if (!blockers.isEmpty()) throw new IllegalArgumentException(
                        "MCP activation blocked: " + String.join(", ",blockers));
            }
            Path pending = directory.resolve("karabakom.pending.yaml");
            ProviderPolicy proposed = ProviderPolicy.require(pending);
            Path target = proposed.jwks();
            Path staged = directory.resolve("karabakom.pending-jwks.json");
            boolean installed = false;
            if (Files.exists(staged, LinkOption.NOFOLLOW_LINKS)) {
                if (Files.exists(target, LinkOption.NOFOLLOW_LINKS))
                    throw new IllegalArgumentException("Trusted key file already exists; rotate it through the controlled key procedure");
                ResourceServer.inspectVerificationKeys(staged);
                Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE);
                installed = true;
            }
            try {
                ResourceServer.inspectVerificationKeys(target);
                configuration.activateWithLock(guard);
                System.err.println(java.time.Instant.now() + " code=IDP_ACTIVATION_SUCCESS");
                System.out.println("Identity Provider configuration activated. If this is a new installation, run StoreInitialization explicitly before normal server startup.");
            } catch (Exception failure) {
                System.err.println(java.time.Instant.now() + " code=IDP_ACTIVATION_REJECTED");
                if (installed) {
                    try {
                        if (configuration.read().bootstrap())
                            Files.move(target, staged, StandardCopyOption.ATOMIC_MOVE);
                    } catch (Exception uncertain) { failure.addSuppressed(uncertain); }
                }
                throw failure;
            }
        }
    }
}
