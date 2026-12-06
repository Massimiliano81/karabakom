// SPDX-License-Identifier: Apache-2.0
package org.karabakom.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Verified offline adoption of an explicitly allowed additive composition edition. Resolves the
 * destination lock before restoring the complete cold archive into a fresh directory. Reopening
 * checks the successor head and graph inventory. The original installation and historical records
 * stay intact. The legacy class name remains the supported transfer entry point. */
public final class DurationEditionTransfer {
    private DurationEditionTransfer() {}

    /** Arguments identify a fresh verified installation, the cold archive and its export SHA-256. */
    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("Expected destination installation, archive and digest");
        var installation = new Installation(Path.of(args[0]));
        var configuration = installation.configuredStorage();
        if (Files.exists(configuration.directory())) {
            configuration.ontology().close();
            throw new IllegalStateException("Destination store must be fresh");
        }
        try {
            try (var ontology = configuration.ontology()) {
                StoreTransfer.upgrade(configuration.directory(), Path.of(args[1]), args[2], ontology.identity());
            }
            try (var store = Tdb2KnowledgeStore.open(installation)) {
                var head = store.current();
                if (head.metadata().composition().equals(store.snapshot(head.parent().orElseThrow()).metadata().composition()))
                    throw new IllegalStateException("Missing edition boundary");
                System.out.println(head.id());
            }
        } catch (Exception | Error failure) {
            Files.deleteIfExists(configuration.directory().resolve("karabakom.store"));
            throw failure;
        }
    }
}
