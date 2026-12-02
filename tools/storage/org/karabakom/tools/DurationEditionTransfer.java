// SPDX-License-Identifier: Apache-2.0
package org.karabakom.tools;

import java.nio.file.Path;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Verified offline adoption of the additive duration edition. Resolves the new installation's
 * own lock before restoring the complete cold archive into a fresh directory. Only explicitly
 * qualified composition pairs are supported. Reopening checks the destination's head and graph
 * inventory. The original installation, historical receipts and schema revisions stay intact. */
public final class DurationEditionTransfer {
    private DurationEditionTransfer() {}

    /** Arguments identify a fresh verified installation, the cold archive and its export SHA-256. */
    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("Expected destination installation, archive and digest");
        var installation = new Installation(Path.of(args[0]));
        var configuration = installation.configuredStorage();
        try (var ontology = configuration.ontology()) {
            StoreTransfer.upgrade(configuration.directory(), Path.of(args[1]), args[2], ontology.identity());
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            var head = store.current();
            if (head.metadata().composition().equals(store.snapshot(head.parent().orElseThrow()).metadata().composition()))
                throw new IllegalStateException("Missing edition boundary");
            System.out.println(head.id());
        }
    }
}
