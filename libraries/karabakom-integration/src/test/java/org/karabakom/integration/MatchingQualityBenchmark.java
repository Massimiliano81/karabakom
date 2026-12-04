// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.google.gson.*;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Standalone benchmark driver. Source fixtures pass through acquisition and normalization.
 * The evaluator receives predictions separately and owns the frozen expectations. */
class MatchingQualityBenchmark {
    @TempDir Path directory;
    private static final Gson JSON=new Gson();
    private static UUID id(String s) { return UUID.nameUUIDFromBytes(s.getBytes(StandardCharsets.UTF_8)); }

    @ParameterizedTest
    @ValueSource(strings={"Native","Banking","Insurance","Manufacturing","Combined"})
    void evaluate(String profile) throws Exception {
        String split=System.getProperty("matching.split","development");
        String fixture=switch (split) {
            case "development", "held-out" -> split;
            case "independent" -> "hardening/independent";
            case "comparative" -> "comparative/independent";
            default -> throw new IllegalArgumentException("Unknown benchmark split");
        };
        var rows=JsonParser.parseString(Files.readString(Path.of("../../tests/semantic-matching/"+fixture+".json"))).getAsJsonArray();
        String domain=switch(profile) {
            case "Banking" -> "fibo";
            case "Manufacturing" -> "iof";
            default -> profile.toLowerCase(Locale.ROOT);
        };
        String config = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("registration:submit","integration:write").replace("registration:read","integration:read");
        if (profile.equals("Combined")) {
            config=config.replace("setup: {version: 1}", "setup: {version: 1, ontologies: {iof: {}, saref: {}, ssn: {}, insurance: {}, fibo: {}}}");
        } else if (!profile.equals("Native")) {
            String pack=Files.readString(Path.of("../../config",profile.toLowerCase(Locale.ROOT)+".yaml"));
            config=pack.stripTrailing()+"\n"+config.substring(config.indexOf("  security:"));
        }
        Path yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, config + "\n      consumers:\n        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['urn:fixture:native:read']}\n        investigator:\n          enabled: true\n"
                + "          permissions: ['discovery:read']\n          resources: ['urn:fixture:native:read']\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var auth = ResourceServer.open(yaml, event -> {});
        var owner = WorkspaceTest.actor(auth,key,"native-client","integration:write integration:read concepts:read");
        var reader = WorkspaceTest.actor(auth,key,"native-client","integration:read concepts:read");
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(id(domain),"mapping-fixture",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        var assignments = List.of(new ImportWorkspace.Assignment("native",source));

        var revisions=new HashMap<String,String>();
        for (boolean reopen:List.of(false,true)) {
            try (var store=reopen?Tdb2KnowledgeStore.open(installation):Tdb2KnowledgeStore.create(installation)) {
                var ws=new ImportWorkspace((ImportStorage)store,auth,assignments,List.of(adapter));
                ws.create(owner,source);
                var grant=new AcquisitionGrant(source,java.net.URI.create("https://fixture.test/doc"),
                        Set.of(AcquisitionTest.fixtureAddress()),null,null);
                try (var acq=new SecureAcquisition(ws,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                    String head=null;
                    var outputs=new ArrayList<Map<String,Object>>();
                    for (var item:rows) {
                        var row=item.getAsJsonObject();
                        if (!profile.equals(row.get("profile").getAsString())) continue;
                        String keyId=row.get("id").getAsString();
                        if (!reopen) {
                            var doc=JsonParser.parseString(OpenApiAdapterTest.fixture("3.2.0",keyId,"{}")).getAsJsonObject();
                            var components=new JsonObject();
                            components.add("schemas",row.get("schemas"));
                            doc.add("components",components);
                            var member=id(keyId+"member");
                            var supplied=acq.supplied(owner,source.id(),member,JSON.toJson(doc).getBytes(StandardCharsets.UTF_8));
                            ImportWorkspace.Draft draft;
                            try { draft=ws.submitAcquired(owner,source,head,id(keyId+"draft"),"root",Map.of("root",member),Map.of("root",supplied)); }
                            catch (ImportWorkspace.Rejected e) { throw new AssertionError(keyId+e.diagnostics(),e); }
                            revisions.put(keyId,draft.revision());
                        }
                        head=revisions.get(keyId);
                        var selector=JSON.fromJson(row.get("selector"),Selector.class);
                        long start=System.nanoTime();
                        var trace=new DeterministicMatching.Trace();
                        var result=ws.mappings().match(owner,source.id(),head,List.of(selector),trace);
                        long elapsed=System.nanoTime()-start;
                        var decision=result.decisions().getFirst();
                        var repeat=ws.mappings().match(owner,source.id(),head,List.of(selector));
                        assertEquals(result.decisions(),repeat.decisions());
                        assertEquals(result.artifact(),repeat.artifact());
                        if (result.artifact()!=null) {
                            var manifest=result.artifact().manifest();
                            assertEquals(result.artifact(),ws.mappings().read(reader,source.id(),manifest.id(),1));
                            assertEquals(head,manifest.artifact());
                            assertEquals(store.current().metadata().composition(),manifest.composition());
                        }
                        var output=new LinkedHashMap<String,Object>();
                        output.put("id",keyId);
                        output.put("outcome",decision.reason().equals("UNSUPPORTED_TARGET")?"UNSUPPORTED":decision.outcome().name());
                        output.put("candidates",decision.proposals());
                        output.put("matchingNanos",elapsed);
                        output.put("retrievalNanos",result.retrievalNanos());
                        output.put("reason",decision.reason());
                        output.put("rejected",decision.rejected());
                        output.put("retrieved",trace.retrieved);
                        output.put("reviewable",trace.reviewable);
                        output.put("strongEligible",trace.strongEligible);
                        output.put("composition",result.composition());
                        output.put("indexNanos",result.constructionNanos());
                        output.put("concepts",result.indexedConcepts());
                        output.put("annotated",result.annotatedConcepts());
                        output.put("annotations",result.annotations());
                        outputs.add(output);
                    }
                    Files.writeString(Path.of("target",split+"-"+profile+(reopen?"-repeat":"")+".json"),JSON.toJson(outputs));
                }
            }
        }
    }
}
