// SPDX-License-Identifier: Apache-2.0
package org.karabakom.verification;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Map;
import org.karabakom.engine.query.AskQueryResult;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.query.SelectQueryResult;
import org.karabakom.persistence.RegistrationInbox;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Reads historical and successor semantic knowledge after a verified offline transfer.
 * A same-membership commit exercises new writes under the target composition, then an
 * independent reopen checks the new head and the unchanged original receipt. */
final class OntologyUpgradeCheck {
    public static void main(String[] args) throws Exception {
        if (args.length != 5) throw new IllegalArgumentException("Expected installation, provider, compositions and fixtures");
        var installation = new Installation(Path.of(args[0]));
        java.util.UUID receiptId;
        String receiptDigest;
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            var history = store.snapshots();
            var head = store.current();
            var previous = store.snapshot(head.parent().orElseThrow());
            if (history.size() != 4 || !previous.metadata().composition().equals(args[2])
                    || !head.metadata().composition().equals(args[3]))
                throw new AssertionError("Historical snapshot boundary changed");
            var inbox = (RegistrationInbox) store;
            var receipt = inbox.retry("https://identity.example.org/machines", args[1], "packaged").orElseThrow();
            receiptId = receipt.id();
            receiptDigest = receipt.packet().digest();
            if (receipt.packet().payloadBase64().isBlank()) throw new AssertionError("Original receipt evidence missing");
            String discovery = Files.readString(Path.of(args[4], "integration/provider-slots.rq"));
            for (var snapshot : java.util.List.of(previous, head)) {
                try (var view = store.view(snapshot.id(), true);
                     var result = view.sparql().execute("ASK { ?s ?p ?o }",
                             QueryScope.namedGraph("urn:karabakom:enterprise:assertions:providers"), QueryOptions.defaults())) {
                    if (!((AskQueryResult) result).answer()) throw new AssertionError("Historical assertion unavailable");
                }
                try (var view = store.view(snapshot.id(), true);
                     var result = view.sparql().execute(discovery, QueryScope.semanticUnion(), QueryOptions.defaults())) {
                    if (((SelectQueryResult) result).rows().isEmpty()) throw new AssertionError("Historical discovery unavailable");
                }
            }
            var committed = store.commit(head.id(), Map.of(), head.active(), head.references()).snapshot();
            if (!committed.parent().orElseThrow().equals(head.id())
                    || !committed.metadata().composition().equals(args[3]))
                throw new AssertionError("Target composition write failed");
            if (!receipt.equals(inbox.retry("https://identity.example.org/machines", args[1], "packaged").orElseThrow()))
                throw new AssertionError("Historical receipt replay changed");
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            var replay = ((RegistrationInbox) reopened).retry(
                    "https://identity.example.org/machines", args[1], "packaged").orElseThrow();
            if (reopened.snapshots().size() != 5 || !reopened.current().metadata().composition().equals(args[3])
                    || !replay.id().equals(receiptId) || !replay.packet().digest().equals(receiptDigest))
                throw new AssertionError("Upgrade reopen lost history or receipt");
        }
        System.out.println("ONTOLOGY_UPGRADE_KNOWLEDGE " + args[1] + " preserved, wrote and reopened");
    }
}
