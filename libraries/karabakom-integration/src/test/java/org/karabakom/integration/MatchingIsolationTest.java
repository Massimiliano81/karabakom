// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;

import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Checks authenticated matching and discovery over a shared nonempty native store under overlapping work. */
class MatchingIsolationTest {
    @TempDir Path directory;

    @Test void concurrentPrivateCandidatesAndPublicDiscovery() throws Exception {
        mixedLoad(false);
    }

    @Test void concurrentWorkflowAndPublicDiscovery() throws Exception {
        mixedLoad(true);
    }

    private void mixedLoad(boolean workflow) throws Exception {
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit","integration:write").replace("registration:read","integration:read");
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n      consumers:\n        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:native:read']}\n        investigator:\n          enabled: true\n"
                + "          permissions: ['discovery:read']\n          resources: ['urn:fixture:factory:backupOffer1']\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        var owner = WorkspaceTest.actor(auth,key,"native-client","integration:write integration:read concepts:read");
        var reader = WorkspaceTest.actor(auth,key,"native-client","integration:read concepts:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(UUID.randomUUID(),"mapping-fixture",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        var assignments = List.of(new ImportWorkspace.Assignment("native",source));


        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var ws=new ImportWorkspace((ImportStorage)store,auth,assignments,List.of(adapter));
            ws.create(owner,source);
            var grant=new AcquisitionGrant(source,java.net.URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()),null,null);
            String artifact;
            var selector=new Selector(Target.SCHEMA,List.of("schemas","root#/components/schemas/Capability"));
            try (var acquisition=new SecureAcquisition(ws,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                String doc=OpenApiAdapterTest.fixture("3.2.0","Native","{}").replace("\"paths\":",
                        "\"components\":{\"schemas\":{\"Capability\":{\"type\":\"object\"}}},\"paths\":");
                doc=doc.replace("\"Capability\":{\"type\":", "\"Capability\":{\"x-karabakom\":["
                        + "\"https://karabakom.org/karabakom/ontology/capability/Capability\",\"urn:missing:competing\"],\"type\":");
                var member=UUID.randomUUID();
                var input=acquisition.supplied(owner,source.id(),member,doc.getBytes(StandardCharsets.UTF_8));
                artifact=ws.submitAcquired(owner,source,null,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",input)).revision();
            }
            var mappings=ws.mappings();
            for (var denied:List.of(reader,WorkspaceTest.actor(auth,key,"native-client","integration:read integration:write"),WorkspaceTest.actor(auth,key,"native-client","integration:write"),
                    WorkspaceTest.actor(auth,key,"other-client","integration:write integration:read"))) {
                assertThrows(SecurityException.class,()->mappings.match(denied,source.id(),artifact,List.of(selector)));
            }
            assertThrows(IllegalArgumentException.class,()->mappings.match(owner,source.id(),artifact,Collections.nCopies(7,selector)));
            String graph="urn:karabakom:enterprise:assertions:synthetic";
            var model=org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
            for (String fixture:List.of("machine-temperature.ttl","fourth-provider.ttl"))
            try (var input=Files.newInputStream(Path.of("../karabakom-engine/src/test/resources/integration",fixture))) {
                org.apache.jena.riot.RDFDataMgr.read(model,input,org.apache.jena.riot.Lang.TURTLE);
            }
            var snapshot=store.commit(store.current().id(),Map.of(graph,model),Set.of(graph),Set.of()).snapshot();
            ((PublishedDescription)store).prepareDiscoveryReasoning();
            var runtimePolicy=new org.karabakom.setup.RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60);
            var discoveryPolicy=new org.karabakom.setup.DiscoveryPolicy(true,4096,16,256,32,65536,1,2000);
            try (var runtime=new org.karabakom.runtime.RuntimeRegistry((PublishedMembership)store,auth,Map.of(),runtimePolicy);
                    var workers=Executors.newFixedThreadPool(3)) {
                var discovery=new org.karabakom.discovery.DiscoveryService((PublishedDescription)store,auth,runtime,Map.of(),discoveryPolicy);
                var consumer=WorkspaceTest.actor(auth,key,"investigator","discovery:read");
                var request=new org.karabakom.discovery.DiscoveryService.Request(snapshot.metadata().composition(),"urn:fixture:factory:temperature",1);
                var barrier=new CyclicBarrier(3);
                Callable<Integer> matching=()->{
                    barrier.await();
                    int busy=0;
                    for (int i=0;i<6;i++) {
                        try {
                            DeterministicMatching.Result result;
                            if (workflow) {
                                var evaluated=MappingWorkflow.evaluate(ws,owner,source.id(),artifact,List.of(selector));
                                assertEquals(1,evaluated.summary().clarification());
                                assertEquals(1,evaluated.summary().requiringGovernance());
                                assertEquals(0,evaluated.summary().reuseCandidates());
                                result=evaluated.matching();
                                var service=ws.clarifications();
                                var question=service.request(owner,source.id(),artifact,selector);
                                var answer=new ClarificationService.Answer(
                                        ClarificationService.Choice.LEAVE_UNRESOLVED,null,null,null);
                                assertNull(service.submit(owner,source.id(),question.id(),question.revision(),answer).candidate());
                            } else {
                                result=mappings.match(owner,source.id(),artifact,List.of(selector));
                            }
                            assertNotNull(result.artifact());
                            assertEquals(DeterministicMatching.Outcome.AMBIGUOUS,result.decisions().getFirst().outcome());
                            assertEquals("UNRESOLVED_SOURCE_ALTERNATIVES",result.decisions().getFirst().reason());
                        } catch (IllegalStateException denied) {
                            assertEquals("MATCH_BUSY",denied.getMessage()); busy++;
                        }
                    }
                    return busy;
                };
                var first=workers.submit(matching);
                var second=workers.submit(matching);
                var requests=workers.submit(()->{
                    barrier.await();
                    long max=0;
                    for (int i=0;i<8;i++) {
                        long start=System.nanoTime();
                        assertEquals(snapshot.id(),discovery.search(consumer,request,UUID.randomUUID()).snapshot());
                        max=Math.max(max,System.nanoTime()-start);
                    }
                    return max;
                });
                int busy=first.get()+second.get();
                long maximum=requests.get();
                assertTrue(busy<12);
                assertTrue(maximum<2000000000L);
                assertEquals(snapshot.id(),store.current().id());
                Files.writeString(Path.of(workflow ? "target/workflow-load.json" : "target/matching-load.json"),
                        "{\"discoveryMaxNanos\":"+maximum+",\"busy\":"+busy+",\"triples\":"+model.size()+"}");
            }
        }
    }
}
