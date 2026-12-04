// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Cross-version qualification on a disposable Native benchmark store created by english-1.
 * Reopen, read the old receipt, evaluate the same revision and compare the stored old bytes. */
class HistoricalReceiptBenchmark {
    @Test void previousPolicyReceiptSurvivesReevaluation() throws Exception {
        Path directory=Path.of(System.getProperty("legacy.store"));
        var old=new Gson().fromJson(Files.readString(directory.resolve("historical-receipt.json")),
                SemanticMappingService.Candidate.class);
        assertEquals("english-1",old.generation().policy());
        var key=new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256)
                .keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var auth=ResourceServer.open(directory.resolve("karabakom.yaml"),event -> {});
        var owner=WorkspaceTest.actor(auth,key,"native-client","integration:write integration:read concepts:read");
        var adapter=new OpenApiAdapter(true);
        var source=new ImportWorkspace.Source(UUID.nameUUIDFromBytes("native".getBytes(StandardCharsets.UTF_8)),
                "mapping-fixture",new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        try (var store=Tdb2KnowledgeStore.open(new Installation(directory))) {
            var storage=(ImportStorage)store;
            var workspace=new ImportWorkspace(storage,auth,List.of(new ImportWorkspace.Assignment("native",source)),List.of(adapter));
            var service=workspace.mappings();
            var manifest=old.manifest();
            var grant=workspace.owner(owner,ResourceServer.Operation.IMPORT_READ,source.id());
            String before=storage.readCandidate(grant,source.id(),manifest.id(),manifest.revision());
            assertEquals(old,service.read(owner,source.id(),manifest.id(),manifest.revision()));
            var selector=old.generation().decisions().getFirst().selector();
            var history=service.alternatives(owner,source.id(),manifest.artifact(),selector);
            var priorPayloads=new java.util.HashMap<UUID,String>();
            var policies=new java.util.HashSet<String>();
            for (var candidate:history) {
                var previous=candidate.manifest();
                policies.add(candidate.generation().policy());
                priorPayloads.put(previous.id(),storage.readCandidate(grant,source.id(),previous.id(),previous.revision()));
            }
            assertTrue(policies.containsAll(List.of(System.getProperty("legacy.policies","english-1").split(","))));
            var result=service.match(owner,source.id(),manifest.artifact(),
                    List.of(old.generation().decisions().getFirst().selector()));
            assertEquals(DeterministicMatching.POLICY,result.policy());
            assertNotNull(result.artifact());
            assertNotEquals(manifest.id(),result.artifact().manifest().id());
            for (var candidate:history) {
                var previous=candidate.manifest();
                assertEquals(priorPayloads.get(previous.id()),
                        storage.readCandidate(grant,source.id(),previous.id(),previous.revision()));
                assertEquals(candidate,service.read(owner,source.id(),previous.id(),previous.revision()));
            }
            assertEquals(before,storage.readCandidate(grant,source.id(),manifest.id(),manifest.revision()));
            assertEquals(old,service.read(owner,source.id(),manifest.id(),manifest.revision()));
        }
    }
}
