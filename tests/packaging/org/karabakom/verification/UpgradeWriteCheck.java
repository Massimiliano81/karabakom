// SPDX-License-Identifier: Apache-2.0
package org.karabakom.verification;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.karabakom.engine.query.AskQueryResult;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.persistence.RegistrationInbox;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/** Qualifies writes only on disposable restored stores under exclusive test ownership.
 * The old receipt supplies a real admitted description and reference snapshot. A
 * deliberately failed final authorization exercises abort after staging, then a
 * successful enterprise commit extends the original lineage with the same membership.
 * A subsequent independent JVM verifies the new head and surviving receipt. */
final class UpgradeWriteCheck {
    public static void main(String[] args) throws Exception {
        try (var store = Tdb2KnowledgeStore.open(new Installation(Path.of(args[0])))) {
            var inbox = (RegistrationInbox) store;
            var saved = inbox.retry("https://identity.example.org/machines",args[1],"packaged").orElseThrow();
            var old = saved.packet();
            var base = store.current();
            if (inbox.retry(old.issuer(),old.provider(),"rollback").isPresent()) throw new AssertionError("Partial key");
            if (args.length == 3) {
                if (store.snapshots().size()!=4 || !base.parent().orElseThrow().equals(old.base()))
                    throw new AssertionError("Lost committed snapshot");
                var admitted = inbox.retry(old.issuer(),old.provider(),"after-reload").orElseThrow();
                if (admitted.id().equals(saved.id()) || !admitted.packet().digest().equals(old.digest()))
                    throw new AssertionError("New receipt missing or replaced the original");
                return;
            }
            var packet = new RegistrationInbox.Packet(old.issuer(),old.client(),old.subject(),old.provider(),
                    old.version(),old.composition(),"rollback",old.fingerprint(),old.digest(),old.payloadBase64(),
                    UUID.randomUUID(),base.id());
            var data = DatasetFactory.create();
            try {
                RDFDataMgr.read(data,new ByteArrayInputStream(Base64.getDecoder().decode(old.payloadBase64())),Lang.NQUADS);
                var assertions = data.getNamedModel("urn:registration:assertions");
                var subject = assertions.listSubjects().filterKeep(resource -> resource.isURIResource()
                        && resource.getURI().startsWith("urn:fixture:"+old.provider()+":intake:")).next();
                String term = org.apache.jena.riot.out.NodeFmtLib.strNT(subject.asNode());
                try (var view = store.view(base.id(),true);
                     var result = view.sparql().execute("ASK { "+term+" ?p ?o }",QueryScope.semanticUnion(),QueryOptions.defaults())) {
                    if (((AskQueryResult) result).answer()) throw new AssertionError("Pending definition visible");
                }
                try {
                    inbox.admit(packet,assertions,() -> { throw new SecurityException(); });
                    throw new AssertionError("Staged write committed");
                } catch (SecurityException expected) {
                    if (inbox.retry(old.issuer(),old.provider(),packet.key()).isPresent()
                            || !saved.equals(inbox.pending(saved.id()).orElseThrow()) || !base.equals(store.current()))
                        throw new AssertionError("Rollback changed durable state");
                }
                var fresh = new RegistrationInbox.Packet(old.issuer(),old.client(),old.subject(),old.provider(),
                        old.version(),old.composition(),"after-reload",old.fingerprint(),old.digest(),old.payloadBase64(),
                        UUID.randomUUID(),base.id());
                if (!inbox.admit(fresh,assertions,() -> {}).created() || !base.equals(store.current()))
                    throw new AssertionError("First new intake changed the published snapshot");
            } finally { data.close(); }
            store.commit(base.id(), Map.of(), base.active(), base.references());
        }
    }
}
