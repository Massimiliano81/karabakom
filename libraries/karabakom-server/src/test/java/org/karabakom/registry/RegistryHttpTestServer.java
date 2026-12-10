// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.io.IOException;
import org.karabakom.registration.RegistrationHttp;

/** Starts the compatibility governance listener for the Registry HTTP boundary test. */
public final class RegistryHttpTestServer {
    private RegistryHttpTestServer() {}

    /** Opens the test installation with governance routes on the shared REST listener. */
    public static void main(String[] args) throws IOException {
        RegistrationHttp.start(args, SemanticRegistry::new);
    }
}
