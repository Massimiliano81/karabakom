// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import java.io.IOException;
import org.karabakom.registration.ServerApplication;

/** Combined installation entry point. Server owns the store, verifier, REST listener and runtime routes.
 * Both connectors share the installation TLS identity
 * and verifier. Each transport selects its own configured audience before dispatch. */
public final class McpApplication {
    private McpApplication() {}

    /** Starts the installation using the same directory, port and https arguments as discovery. */
    public static void main(String[] args) throws IOException {
        ServerApplication.start(args, ServerApplication.Profile.MCP);
    }
}
