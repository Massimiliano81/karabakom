// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.nio.file.Path;
import org.karabakom.setup.Installation;

/** Initializes the single-writer TDB2 store for an already accepted installation.
 * This explicit offline operation refuses an existing or nonempty store directory.
 * Normal Server startup always opens an existing store and never creates one. */
public final class StoreInitialization {
    private StoreInitialization() {}

    /** Creates and closes the initial store for one verified installation directory. */
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected installation directory");
        var installation = new Installation(Path.of(args[0]));
        installation.verify();
        if (!installation.hasSecurityPolicy()
                || installation.administrationPolicy().map(policy -> policy.bootstrap()).orElse(false))
            throw new IllegalStateException("Store initialization requires normal security configuration");
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            System.out.println("Store initialized");
        }
    }
}
