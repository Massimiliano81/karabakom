// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.integration.SemanticMappingManifest.*;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the current bootstrap boundary with signed callers, a real private
 * candidate and a source assignment distinct from its external source document. */
class ApprovedMappingReuseTest {
    @Test void privateAnnotationCannotEstablishApprovalOrRevealAnotherSource(@TempDir Path directory) throws Exception {
        Path config = directory.resolve("karabakom.yaml");
        var policy = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit", "integration:write").replace("registration:read", "integration:read");
        Files.writeString(config, policy + "\n      consumers:\n"
                + "        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:native:read']}\n"
                + "  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(config, event -> {});
        var owner = WorkspaceTest.actor(auth, key, "native-client", "integration:read integration:write concepts:read");
        var reader = WorkspaceTest.actor(auth, key, "native-client", "integration:read");
        var outsider = WorkspaceTest.actor(auth, key, "other-client", "integration:read concepts:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(UUID.randomUUID(), "reuse-test",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"), adapter.identity());
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var ws = new ImportWorkspace((ImportStorage)store, auth, List.of(new ImportWorkspace.Assignment("native",source)), List.of(adapter));
            ws.create(owner,source);
            var grant = new AcquisitionGrant(source, URI.create("https://fixture.test/doc"), Set.of(AcquisitionTest.fixtureAddress()), null, null);
            try (var acq = new SecureAcquisition(ws,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                var member = UUID.randomUUID();
                var doc = OpenApiAdapterTest.fixture("3.2.0","Native","{}");
                var supplied = acq.supplied(owner,source.id(),member,doc.getBytes(StandardCharsets.UTF_8));
                var draft = ws.submitAcquired(owner,source,null,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",supplied));
                var selector = new Selector(Target.CAPABILITY,List.of("operations",draft.result().candidate().operations().getFirst().key()));
                var absent = new Selector(Target.CAPABILITY,List.of("operations","absent"));
                var before = ApprovedMappingReuse.lookup(ws,owner,source.id(),draft.revision(),List.of(selector,absent));
                assertEquals(ApprovedMappingReuse.Outcome.NO_GOVERNED_TECHNICAL_BINDING,before.getFirst().outcome());
                assertEquals(ApprovedMappingReuse.Outcome.UNSUPPORTED_TARGET,before.getLast().outcome());
                var snapshot = store.current();
                var entry = new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,
                        "https://karabakom.org/karabakom/ontology/capability/Capability","urn:karabakom:graph:ontology:karabakom-capability");
                ws.mappings().manual(owner,new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),snapshot.metadata().composition(),List.of(entry)));
                assertEquals(before,ApprovedMappingReuse.lookup(ws,owner,source.id(),draft.revision(),List.of(selector,absent)));
                assertEquals(snapshot.id(),store.current().id());
                assertThrows(SecurityException.class,() -> ApprovedMappingReuse.lookup(ws,reader,source.id(),draft.revision(),List.of(selector)));
                String existing = assertThrows(SecurityException.class,() -> ApprovedMappingReuse.lookup(ws,outsider,source.id(),
                        draft.revision(),List.of(selector))).getMessage();
                assertEquals(existing,assertThrows(SecurityException.class,() -> ApprovedMappingReuse.lookup(ws,outsider,
                        UUID.randomUUID(),draft.revision(),List.of(selector))).getMessage());
            }
        }
    }
}
