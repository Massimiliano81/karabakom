// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import org.apache.jena.rdf.model.ModelFactory;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.discovery.DiscoveryService;
import org.karabakom.persistence.*;
import org.karabakom.registration.RegistrationService;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.runtime.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.setup.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Publishes a real owner-selected OpenAPI operation on each installed sector composition.
 * The expected graphs and private member positions are supplied by an independent oracle. */
class ImportPublicationTest {
    private static final Gson JSON = new Gson();
    private static final String PROVIDER = "native";
    private static final String OWNER = "native-client";
    private static final String OWNER_PERMISSIONS = "integration:read integration:write registration:submit registration:read runtime:register";
    private static final String REVIEW = "registry:read registry:validate registry:approve";
    private static final String PUBLISH = "registry:publish registry:withdraw";
    // Delta for the two citation predicates and two term kinds in Core. Historical
    // oracle files remain frozen at their original installed compositions.
    private static String currentComposition(String original) {
        return switch (original) {
            case "69613941fed0aeee5b12d3e73750d74ca4f7123f1a6a752f13ae73014977c8ed" ->
                    "25357d15759497189d4d9a067627f88709b6004ee991bda5e02bd0c6eed27e62";
            case "62bf4888e406c508e6e38166d0212142e0a2e5565cfbbfd9b709afeea1fe2772" ->
                    "c41739d76b8badb626dbf1a06eb4fea6ddde3d2ef8bfe99a89b7718f3ba4c481";
            case "66fe2cf6f0fd5386e437a9fd5257d82378566febbfe0ec8bc0c525a70d03a8c6" ->
                    "13e2a4c68cd44aa0b7b0c3fc51fb31088e0ea81c6f0ecbba87bd21bf45c864bc";
            default -> throw new IllegalArgumentException("Unknown frozen composition");
        };
    }
    @TempDir Path directory;

    @ParameterizedTest
    @ValueSource(strings = {"banking", "insurance", "manufacturing",
            "banking:multi", "insurance:multi", "manufacturing:multi"})
    void acquiredA2aSkillUsesGovernedPublication(String scenario) throws Exception {
        boolean multi=scenario.endsWith(":multi");
        String sector=scenario.replace(":multi","");
        String inputName=multi ? switch (sector) { case "banking" -> "transactionDescription"; case "insurance" -> "legalName"; default -> "requestedQuantity"; }
                : switch (sector) { case "banking" -> "loanId"; case "insurance" -> "policyId"; default -> "orderId"; };
        String dateName=multi ? switch (sector) { case "banking" -> "recordStatus"; case "insurance" -> "registrationStart"; default -> "requestedAt"; }
                : switch (sector) { case "banking" -> "referenceDate"; case "insurance" -> "effectiveDate"; default -> "asOfDate"; };
        String outputName=multi ? switch (sector) { case "banking" -> "transactionDescription"; case "insurance" -> "internationalName"; default -> "availableQuantity"; }
                : switch (sector) { case "banking" -> "balance"; case "insurance" -> "premium"; default -> "quantity"; };
        String unitName=multi ? switch (sector) { case "banking" -> "recordStatus"; case "insurance" -> "registrationEnd"; default -> "measuredAt"; }
                : sector.equals("manufacturing") ? "unit" : "currency";
        JsonObject oracle=JsonParser.parseString(Files.readString(Path.of("../../tests/governed-import-publication",
                sector,"oracle.json"))).getAsJsonObject();
        Map<String,String> ids=new TreeMap<>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e->ids.put(e.getKey(),e.getValue().getAsString()));
        if (multi) for (String role:List.of("key2","key2Field","key2Ref","value2","value2Field","value2Ref"))
            ids.put(role,"urn:fixture:import:"+sector+":"+role);
        var adapter=new A2aCardAdapter();
        var source=new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"a2a",
                A2aCardAdapter.FORMAT,adapter.identity());
        String composition=currentComposition(oracle.get("composition").getAsString());
        var assignments=List.of(new ImportWorkspace.Assignment(PROVIDER,source));
        var key=new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        configure(switch(sector) { case "banking" -> "fibo"; case "manufacturing" -> "iof"; default -> sector; },ids,source.id());
        var installation=new Installation(directory);
        installation.apply();
        try (var initialized=Tdb2KnowledgeStore.create(installation)) {
            assertNotNull(initialized.current());
            assertEquals(composition,initialized.current().metadata().composition());
        }
        var address=AcquisitionTest.fixtureAddress();
        var fixture=AcquisitionTest.tlsFixture(directory,false);
        String endpoint="https://provider.example/"+sector+"/a2a";
        String card="""
                {"name":"Sector Agent","description":"Semantic capability provider","version":"1.0",
                 "supportedInterfaces":[{"url":"%s","protocolBinding":"JSONRPC","protocolVersion":"1.0"}],
                 "securitySchemes":{"bearer":{"httpAuthSecurityScheme":{"scheme":"Bearer"}}},
                 "securityRequirements":[{"schemes":{"bearer":{"list":[]}}}],
                 "capabilities":{},"defaultInputModes":["application/json"],
                 "defaultOutputModes":["application/json"],
                 "skills":[{"id":"lookupEntity","name":"Lookup Entity","description":"Sector capability",
                            "tags":["lookup"]}]}
                """.formatted(endpoint);
        byte[] original=card.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        try (var service=RegistrationService.open(directory);
             var listener=(javax.net.ssl.SSLServerSocket)fixture.context().getServerSocketFactory()
                     .createServerSocket(0,1,address)) {
            listener.setSoTimeout(10000);
            var auth=service.attachImportWorkspace((security,storage)->security);
            var store=service.attachImportWorkspace((security,storage)->(EnterpriseKnowledgeStore)storage);
            var registry=service.attach(SemanticRegistry::new);
            var handoff=ImportPublication.attach(service,assignments,List.of(adapter));
            var workspace=handoff.workspace();
            var owner=WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read "+REVIEW);
            var reviewer=WorkspaceTest.actor(auth,key,"reviewer",REVIEW);
            var publisher=WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
            var foreign=WorkspaceTest.actor(auth,key,"other-client",OWNER_PERMISSIONS+" concepts:read");
            workspace.create(owner,source);
            var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+
                    "/.well-known/agent-card.json"),Set.of(address),null,fixture.trust());
            UUID acquisitionAttempt=UUID.randomUUID();
            ImportWorkspace.Draft draft;
            try (var served=Executors.newVirtualThreadPerTaskExecutor();
                 var secure=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),
                         event->{},host->new java.net.InetAddress[]{address})) {
                var server=served.submit(()->{
                    try (var peer=listener.accept()) {
                        peer.setSoTimeout(5000);
                        var reader=new java.io.BufferedReader(new java.io.InputStreamReader(peer.getInputStream(),
                                java.nio.charset.StandardCharsets.US_ASCII));
                        assertEquals("GET /.well-known/agent-card.json HTTP/1.1",reader.readLine());
                        for (String line;(line=reader.readLine())!=null && !line.isEmpty();)
                            assertFalse(line.startsWith("Authorization:"));
                        peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                                +original.length+"\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                        peer.getOutputStream().write(original);
                    }
                    return null;
                });
                draft=new A2aCardAcquisition(secure,workspace).acquire(owner,source,null,acquisitionAttempt);
                server.get(10,TimeUnit.SECONDS);
            }
            var rootReceipt=workspace.receipt(owner,source.id(),acquisitionAttempt);
            assertEquals(grant.destination.uri.toString(),workspace.receipt(owner,source.id(),
                    rootReceipt.acquisitionAttempts().get("card")).acquisition().sourceUrl());
            var owners=new HashMap<String,String>();
            ids.values().forEach(id->owners.put(id,PROVIDER));
            try (var runtime=new RuntimeRegistry((PublishedMembership)store,auth,owners,
                    new RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60))) {
                var discovery=new DiscoveryService((PublishedDescription)store,auth,runtime,owners,
                        new DiscoveryPolicy(true,4096,16,256,32,65536,1,2000));
                var consumer=WorkspaceTest.actor(auth,key,"consumer","discovery:read");
                var request=new DiscoveryService.Request(composition,ids.get("cap"),4,List.of(),List.of(),
                        Set.of("A2A"),true,null);
                assertTrue(discovery.search(consumer,request,UUID.randomUUID()).compatible().isEmpty());
                String skill=draft.result().candidate().operations().getFirst().key();
                String declaration=multi ? """
                        {"interfaceSelector":"supportedInterfaces.0",
                         "inputSchema":{"type":"object","properties":{"value":{"type":"string"},"referenceDate":{"type":"string","format":"date"}},"required":["value"]},
                         "outputSchema":{"type":"object","properties":{"entity":{"type":"number"},"currency":{"type":"string"}},"required":["entity","currency"]},
                         "requestSelectors":{"value":"/params/message/parts/0/data/value","referenceDate":"/params/message/parts/0/data/referenceDate"},
                         "responseSelectors":{"entity":"/result/message/parts/0/data/entity","currency":"/result/message/parts/0/data/currency"}}
                        """ : """
                        {"interfaceSelector":"supportedInterfaces.0",
                         "inputSchema":{"type":"object","properties":{"value":{"type":"string"}},"required":["value"]},
                         "outputSchema":{"type":"object","properties":{"entity":{"type":"string"}},"required":["entity"]},
                         "requestSelector":"/params/message/parts/0/data/value",
                         "responseSelector":"/result/message/parts/0/data/entity"}
                        """;
                if (multi) {
                    declaration=declaration.replace("value",inputName).replace("referenceDate",dateName)
                            .replace("entity",outputName).replace("currency",unitName);
                    if (sector.equals("banking")) declaration=declaration.replace(",\"format\":\"date\"","")
                            .replace("\"type\":\"number\"","\"type\":\"string\"");
                    if (sector.equals("insurance")) declaration=declaration.replace("\"type\":\"number\"","\"type\":\"string\"")
                            .replace("\""+unitName+"\":{\"type\":\"string\"}","\""+unitName+"\":{\"type\":\"string\",\"format\":\"date\"}");
                    if (sector.equals("manufacturing")) declaration=declaration.replace("\""+inputName+"\":{\"type\":\"string\"}","\""+inputName+"\":{\"type\":\"number\"}")
                            .replace("\"format\":\"date\"","\"format\":\"date-time\"")
                            .replace("\""+unitName+"\":{\"type\":\"string\"}","\""+unitName+"\":{\"type\":\"string\",\"format\":\"date-time\"}");
                }
                var supplement=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,skill,declaration);
                var selectors=new ArrayList<>(List.of(new Selector(Target.CAPABILITY,List.of("operations",skill)),
                        new Selector(Target.PARAMETER,List.of("operations",skill,"inputSchema","properties",multi ? inputName : "value")),
                        new Selector(Target.OUTPUT,List.of("operations",skill,"outputSchema","properties",multi ? outputName : "entity"))));
                if (multi) {
                    selectors.add(new Selector(Target.PARAMETER,List.of("operations",skill,"inputSchema","properties",dateName)));
                    selectors.add(new Selector(Target.OUTPUT,List.of("operations",skill,"outputSchema","properties",unitName)));
                }
                assertThrows(SecurityException.class,()->workspace.mappings().match(foreign,source.id(),draft.revision(),selectors,supplement));
                var matching=workspace.mappings().match(owner,source.id(),draft.revision(),selectors,supplement);
                assertEquals(DeterministicMatching.POLICY,matching.policy());
                assertEquals(selectors.size(),matching.decisions().size());
                assertTrue(matching.decisions().stream().anyMatch(d ->
                        d.outcome()==DeterministicMatching.Outcome.AMBIGUOUS
                                && !d.reason().isBlank()));
                var entries=new ArrayList<Entry>();
                var declarations=new EnumMap<Target,ImportPublication.Declaration>(Target.class);
                for (int i=0;i<selectors.size();i++) {
                    var row=oracle.getAsJsonArray("positions").get(i<3 ? i : i==3 ? 1 : 2).getAsJsonObject();
                    entries.add(new Entry(UUID.randomUUID(),selectors.get(i),Meaning.DENOTES,
                            multi && i==0 && sector.equals("banking")
                                    ? "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/TransactionRecord"
                                    : multi && i==0 && sector.equals("manufacturing")
                                    ? "https://spec.industrialontologies.org/ontology/construct/ValueExpression"
                                    : multi && i==1 && sector.equals("manufacturing")
                                    ? "https://spec.industrialontologies.org/ontology/construct/hasSimpleExpressionValue"
                                    : multi && i==2 && sector.equals("banking")
                                    ? "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/hasTransactionDescription"
                                    : multi && i==2 && sector.equals("insurance")
                                    ? "https://gov.tesseract.academy/def/insurance#internationalName"
                                    : multi && i==2 && sector.equals("manufacturing")
                                    ? "https://spec.industrialontologies.org/ontology/construct/hasSimpleExpressionValue"
                                    : i==3 && sector.equals("banking")
                                    ? "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/hasTransactionRecordStatus"
                                    : i==3 && sector.equals("insurance")
                                    ? "https://gov.tesseract.academy/def/insurance#registrationStart"
                                    : i==3 && sector.equals("manufacturing")
                                    ? "https://spec.industrialontologies.org/ontology/construct/hasDateTimeInstantValue"
                                    : i==4 && sector.equals("banking")
                                    ? "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/ClientsAndAccounts/hasTransactionRecordStatus"
                                    : i==4 && sector.equals("insurance")
                                    ? "https://gov.tesseract.academy/def/insurance#registrationEnd"
                                    : i==4 && sector.equals("manufacturing")
                                    ? "https://spec.industrialontologies.org/ontology/construct/hasDateTimeInstantValue"
                                    : row.get("concept").getAsString(),row.get("edition").getAsString()));
                    if (multi && sector.equals("manufacturing") && selectors.get(i).target()!=Target.CAPABILITY) {
                        var core=oracle.getAsJsonArray("positions").get(0).getAsJsonObject();
                        declarations.put(selectors.get(i).target(),new ImportPublication.Declaration("DATATYPE_PROPERTY",
                                core.get("ontology").getAsString(),core.get("sourceDocumentDigest").getAsString()));
                    } else if (multi && selectors.get(i).target()==Target.OUTPUT)
                        declarations.put(Target.OUTPUT,JSON.fromJson(oracle.getAsJsonArray("positions").get(1),ImportPublication.Declaration.class));
                    else declarations.put(selectors.get(i).target(),JSON.fromJson(row,ImportPublication.Declaration.class));
                }
                var manifest=new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,entries);
                var assertion=workspace.mappings().manual(owner,manifest,supplement);
                var selections=entries.stream().map(e->new SemanticMappingService.Selection(
                        new SemanticMappingService.Citation(manifest.id(),1,e.id()),assertion.fingerprint())).toList();
                var contract=new ImportPublication.Contract("REQUEST_RESPONSE","READ","1.0",true,endpoint,
                        "AIAgent","1","Lookup key","Entity");
                String intent=handoff.prepare(owner,source.id(),draft.revision(),store.current().id(),composition,
                        skill,selections,ids,contract,declarations);
                var prepared=((RegistrationInbox)store).importIntent(owner.issuer(),PROVIDER,intent);
                assertEquals(supplement.fingerprint(),JsonParser.parseString(prepared.evidence()).getAsJsonObject()
                        .getAsJsonObject("supplement").get("fingerprint").getAsString());
                var pending=handoff.submit(owner,source.id(),intent).receipt();
                assertArrayEquals(original,handoff.reviewEvidence(reviewer,pending.registrationId(),"card"));
                assertEquals(supplement.fingerprint(),JsonParser.parseString(handoff.reviewA2aDeclaration(
                        reviewer,pending.registrationId())).getAsJsonObject().getAsJsonObject("supplement")
                        .get("fingerprint").getAsString());
                assertThrows(SecurityException.class,()->handoff.reviewEvidence(owner,pending.registrationId(),"card"));
                assertThrows(SecurityException.class,()->handoff.reviewA2aDeclaration(owner,pending.registrationId()));
                var validated=(RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,
                        pending.registrationId(),null,UUID.randomUUID());
                assertThrows(SecurityException.class,()->registry.execute(owner,Operation.APPROVE,
                        pending.registrationId(),validated.plan(),UUID.randomUUID()));
                registry.execute(reviewer,Operation.APPROVE,pending.registrationId(),validated.plan(),UUID.randomUUID());
                var published=(RegistryJournal.Decision)registry.execute(publisher,Operation.PUBLISH,
                        pending.registrationId(),validated.plan(),UUID.randomUUID());
                assertEquals("PUBLISHED",published.state());
                var found=discovery.search(consumer,request,UUID.randomUUID());
                var match=Stream.concat(found.conditional().stream(),found.compatible().stream()).findFirst().orElseThrow();
                assertEquals(ids.get("binding1"),match.binding());
                assertEquals("SendMessage",match.technical().operationIdentifier());
                assertEquals("lookupEntity",match.technical().advertisedSkill());
                assertEquals("Sector Agent",match.technical().advertisedAgent());
                assertEquals(endpoint,match.technical().endpoint());
                assertEquals("HTTPS JSON-RPC",match.technical().transport());
                assertEquals("PUBLISHED_DECLARATION_UNVERIFIED",match.technical().declarationStatus());
                assertEquals("Bearer",JsonParser.parseString(match.technical().securityMetadata()).getAsJsonObject()
                        .getAsJsonObject("schemes").getAsJsonObject("bearer")
                        .getAsJsonObject("httpAuthSecurityScheme").get("scheme").getAsString());
                assertEquals(multi ? Set.of("/params/message/parts/0/data/"+inputName,"/params/message/parts/0/data/"+dateName,
                                "/result/message/parts/0/data/"+outputName,"/result/message/parts/0/data/"+unitName)
                                : Set.of("/params/message/parts/0/data/value","/result/message/parts/0/data/entity"),
                        match.technical().fields().stream().map(org.karabakom.discovery.TechnicalBinding.Field::selector)
                                .collect(java.util.stream.Collectors.toSet()));
                assertTrue(runtime.lookup(PROVIDER,ids.get("app1"),ids.get("offer1"),ids.get("binding1")).isEmpty());
                var removal=new HashSet<>(Set.of(ids.get("offer1"),ids.get("binding1"),ids.get("keyField"),ids.get("valueField")));
                if (multi) removal.addAll(Set.of(ids.get("key2Field"),ids.get("value2Field")));
                var withdrawn=(RegistryJournal.Decision)registry.withdrawImported(publisher,pending.registrationId(),
                        published.snapshot(),removal,"retired",UUID.randomUUID());
                assertTrue(discovery.search(consumer,request,UUID.randomUUID()).compatible().isEmpty());
                assertEquals("PUBLISHED",((RegistryJournal.Decision)registry.execute(publisher,Operation.PUBLISH,
                        pending.registrationId(),validated.plan(),UUID.randomUUID())).state());
                assertEquals(withdrawn.snapshot(),store.current().id());
                var changed=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,skill,
                        multi ? declaration.replace("\"required\":[", "\"description\":\"Revised owner declaration\",\"required\":[")
                                : declaration.replace("\"type\":\"string\"}}", "\"type\":\"string\",\"description\":\"Revised owner declaration\"}}"));
                assertNotEquals(supplement.fingerprint(),changed.fingerprint());
                var changedManifest=new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,entries);
                var changedAssertion=workspace.mappings().manual(owner,changedManifest,changed);
                var changedSelections=entries.stream().map(e->new SemanticMappingService.Selection(
                        new SemanticMappingService.Citation(changedManifest.id(),1,e.id()),changedAssertion.fingerprint())).toList();
                assertThrows(IllegalArgumentException.class,()->handoff.prepare(owner,source.id(),draft.revision(),
                        store.current().id(),composition,skill,List.of(selections.get(0),selections.get(1),
                                changedSelections.get(2)),ids,contract,declarations));
                String changedIntent=handoff.prepare(owner,source.id(),draft.revision(),store.current().id(),
                        composition,skill,changedSelections,ids,contract,declarations);
                assertNotEquals(intent,changedIntent);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"banking", "insurance", "manufacturing"})
    void acquiredMcpToolUsesGovernedPublication(String sector) throws Exception {
        JsonObject oracle = JsonParser.parseString(Files.readString(Path.of("../../tests/governed-import-publication",
                sector,"oracle.json"))).getAsJsonObject();
        Map<String,String> ids=new TreeMap<>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e->ids.put(e.getKey(),e.getValue().getAsString()));
        var adapter=new McpCatalogAdapter();
        var source=new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"mcp",
                McpCatalogAdapter.FORMAT,adapter.identity());
        var assignments=List.of(new ImportWorkspace.Assignment(PROVIDER,source));
        UUID acquisitionAttempt=UUID.randomUUID();
        String[] historicalRevision=new String[1];
        UUID[] historicalRegistration=new UUID[1];
        String[] historicalPlan=new String[1];
        String[] historicalIntent=new String[1];
        UUID[] withdrawnSnapshot=new UUID[1];
        String[] supplementFingerprint=new String[1];
        UUID[] supplementId=new UUID[1];
        String composition=currentComposition(oracle.get("composition").getAsString());
        var key=new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        configure(switch (sector) { case "banking" -> "fibo"; case "manufacturing" -> "iof"; default -> sector; },
                ids,source.id());
        var installation=new Installation(directory);
        installation.apply();
        try (var initialized=Tdb2KnowledgeStore.create(installation)) {
            assertNotNull(initialized.current());
        }
        var fixture=AcquisitionTest.tlsFixture(directory,false);
        var address=AcquisitionTest.fixtureAddress();
        Files.writeString(directory.resolve("mcp-secret"),"fixture-metadata-only");
        String tool="""
                {"name":"lookupEntity","description":"Look up a sector entity – café",
                 "inputSchema":{"type":"object","properties":{"value":{"type":"string"}},"required":["value"]},
                 "outputSchema":{"type":"object","properties":{"entity":{"type":"string"}},"required":["entity"]}}
                """;
        if (sector.equals("banking")) {
            var schemaLess=JsonParser.parseString(tool).getAsJsonObject();
            schemaLess.remove("outputSchema");
            tool=schemaLess.toString();
        }
        String discover="""
                {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                 "capabilities":{"tools":{}},"note":"Découverte","ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                """;
        String listing="{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"tools\":["+tool+
                "],\"ttlMs\":0,\"cacheScope\":\"private\",\"resultType\":\"complete\"}}";
        String firstPage="""
                {"jsonrpc":"2.0","id":1,"result":{"tools":[],"nextCursor":"next-page",
                 "ttlMs":0,"cacheScope":"private","note":"Première page","resultType":"complete"}}
                """.replace("\n","\r\n");
        try (var service=RegistrationService.open(directory);
             var listener=(javax.net.ssl.SSLServerSocket)fixture.context().getServerSocketFactory()
                     .createServerSocket(0,2,address)) {
            var auth=service.attachImportWorkspace((security,storage)->security);
            var store=service.attachImportWorkspace((security,storage)->(EnterpriseKnowledgeStore)storage);
            var registry=service.attach(SemanticRegistry::new);
            var handoff=ImportPublication.attach(service,assignments,List.of(adapter));
            var workspace=handoff.workspace();
            var owner=WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read "+REVIEW);
            var reviewer=WorkspaceTest.actor(auth,key,"reviewer",REVIEW);
            var publisher=WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
            workspace.create(owner,source);
            var grant=new AcquisitionGrant(source,URI.create("https://fixture.test:"+listener.getLocalPort()+"/mcp"),
                    Set.of(address),new CredentialReference.Mounted(directory,"mcp-secret"),fixture.trust());
            var served=java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor();
            try {
                var server=served.submit(()->{
                    var responses=new ArrayList<>(List.of(discover,firstPage,listing));
                    if (sector.equals("banking")) responses.addAll(List.of(discover,firstPage,
                            listing.replace("Look up a sector entity","Look up a changed sector entity")));
                    for (String response:responses) {
                        try (var peer=listener.accept()) {
                            peer.setSoTimeout(5000);
                            var reader=new java.io.BufferedReader(new java.io.InputStreamReader(peer.getInputStream(),
                                    java.nio.charset.StandardCharsets.US_ASCII));
                            var headers=new ArrayList<String>();
                            for (String line;(line=reader.readLine())!=null && !line.isEmpty();) headers.add(line);
                            assertTrue(headers.contains("Authorization: Bearer fixture-metadata-only"));
                            assertTrue(headers.contains("Mcp-Method: "+(response==discover?"server/discover":"tools/list")));
                            int length=headers.stream().filter(h->h.startsWith("Content-Length: "))
                                    .mapToInt(h->Integer.parseInt(h.substring(16))).findFirst().orElseThrow();
                            char[] body=new char[length];
                            for (int count=0;count<length;) {
                                int n=reader.read(body,count,length-count);
                                if (n<0) throw new java.io.EOFException();
                                count+=n;
                            }
                            String request=new String(body);
                            assertFalse(request.contains("tools/call"));
                            assertTrue(request.contains(response==discover?"server/discover":"tools/list"));
                            if (response==listing) assertTrue(request.contains("\"cursor\":\"next-page\""));
                            byte[] bytes=response.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                            peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
                                    +"Content-Length: "+bytes.length+"\r\n\r\n")
                                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                            peer.getOutputStream().write(bytes);
                        }
                    }
                    return null;
                });
                ImportWorkspace.Draft draft;
                try (var secure=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),
                        event->{},host->new java.net.InetAddress[]{address})) {
                    draft=new McpCatalogAcquisition(secure,workspace).acquire(owner,source,null,acquisitionAttempt);
                }
                if (!sector.equals("banking")) server.get(10,TimeUnit.SECONDS);
                historicalRevision[0]=draft.revision();
                var acquisitionReceipt=workspace.receipt(owner,source.id(),acquisitionAttempt);
                assertEquals(source,acquisitionReceipt.source());
                assertEquals(Set.of("discover","page0","page1"),acquisitionReceipt.acquisitionAttempts().keySet());
                var expectedResponses=Map.of("discover",discover,"page0",firstPage,"page1",listing);
                for (var entry:expectedResponses.entrySet()) {
                    byte[] expected=entry.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    UUID responseAttempt=acquisitionReceipt.acquisitionAttempts().get(entry.getKey());
                    String digest=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(expected));
                    assertEquals(digest,workspace.receipt(owner,source.id(),responseAttempt).acquisition().evidence().sha256());
                    assertEquals(digest,acquisitionReceipt.members().get(entry.getKey()));
                    assertArrayEquals(expected,workspace.originalEvidence(owner,source.id(),responseAttempt));
                }
                assertNotEquals(acquisitionReceipt.acquisitionAttempts().get("page0"),
                        acquisitionReceipt.acquisitionAttempts().get("page1"));
                if (sector.equals("insurance")) {
                    var rejected=UUID.randomUUID();
                    try (var denied=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),
                            event->{},host->new java.net.InetAddress[]{java.net.InetAddress.ofLiteral("10.0.0.1")})) {
                        assertEquals("DNS_DENIED",assertThrows(IllegalStateException.class,()->
                                new McpCatalogAcquisition(denied,workspace).acquire(owner,source,draft.revision(),rejected))
                                .getMessage());
                    }
                    assertEquals(draft.revision(),workspace.state(owner,source.id()).head());
                    assertThrows(NoSuchElementException.class,()->workspace.receipt(owner,source.id(),rejected));
                    var entered=new CountDownLatch(1);
                    var blocked=new SecureAcquisition.Limits(100,100,100,100,200,65536,8192,4096,1);
                    try (var timeout=new SecureAcquisition(workspace,List.of(grant),blocked,event->{},host->{
                        entered.countDown();
                        try { Thread.sleep(1000); } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                        return new java.net.InetAddress[]{address};
                    })) {
                        var timed=UUID.randomUUID();
                        assertEquals("TIMEOUT",assertThrows(IllegalStateException.class,()->
                                new McpCatalogAcquisition(timeout,workspace).acquire(owner,source,draft.revision(),timed))
                                .getMessage());
                        assertEquals(draft.revision(),workspace.state(owner,source.id()).head());
                        assertThrows(NoSuchElementException.class,()->workspace.receipt(owner,source.id(),timed));
                    }
                    var interruptEntered=new CountDownLatch(1);
                    try (var interrupted=new SecureAcquisition(workspace,List.of(grant),
                            SecureAcquisition.Limits.defaults(),event->{},host->{
                                interruptEntered.countDown();
                                try { Thread.sleep(10000); } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                                return new java.net.InetAddress[]{address};
                            })) {
                        var stoppedAttempt=UUID.randomUUID();
                        var job=new FutureTask<ImportWorkspace.Draft>(()->new McpCatalogAcquisition(interrupted,workspace)
                                .acquire(owner,source,draft.revision(),stoppedAttempt));
                        var caller=Thread.ofVirtual().start(job);
                        assertTrue(interruptEntered.await(3,TimeUnit.SECONDS));
                        caller.interrupt();
                        assertEquals("CANCELLED",assertThrows(ExecutionException.class,()->job.get(3,TimeUnit.SECONDS))
                                .getCause().getMessage());
                        assertEquals(draft.revision(),workspace.state(owner,source.id()).head());
                        assertThrows(NoSuchElementException.class,()->workspace.receipt(owner,source.id(),stoppedAttempt));
                    }
                    String acceptedHead=workspace.state(owner,source.id()).head();
                    String acceptedFingerprint=workspace.read(owner,source.id(),acceptedHead).contentFingerprint();
                    String acceptedCatalog=workspace.read(owner,source.id(),acceptedHead).result().candidate().contractJson();
                    UUID acceptedSnapshot=store.current().id();
                    var oversizedAttempt=UUID.randomUUID();
                    var largePages=new ArrayList<String>();
                    for (int page=0;page<3;page++) {
                        var pageTools=new ArrayList<String>();
                        for (int item=0;item<13;item++)
                            pageTools.add(tool.replace("lookupEntity","largeTool"+page+"_"+item)
                                    .replace("Look up a sector entity","x".repeat(3900)));
                        String next=page==2?"":",\"nextCursor\":\"page"+(page+1)+"\"";
                        largePages.add("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"tools\":["+String.join(",",pageTools)+"]"
                                +next+",\"ttlMs\":0,\"cacheScope\":\"private\",\"resultType\":\"complete\"}}");
                    }
                    assertTrue(discover.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                            +largePages.stream().mapToInt(p->p.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).sum()>131072);
                    for (String page:largePages)
                        assertTrue(page.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<65536);
                    var aggregateServer=served.submit(()->{
                        var responses=new ArrayList<String>();
                        responses.add(discover);
                        responses.addAll(largePages);
                        for (int index=0;index<responses.size();index++) {
                            try (var peer=listener.accept()) {
                                peer.setSoTimeout(5000);
                                var reader=new java.io.BufferedReader(new java.io.InputStreamReader(peer.getInputStream(),
                                        java.nio.charset.StandardCharsets.US_ASCII));
                                var headers=new ArrayList<String>();
                                for (String line;(line=reader.readLine())!=null && !line.isEmpty();) headers.add(line);
                                assertEquals("POST /mcp HTTP/1.1",headers.getFirst());
                                assertTrue(headers.contains("Authorization: Bearer fixture-metadata-only"));
                                String method=index==0?"server/discover":"tools/list";
                                assertTrue(headers.contains("Mcp-Method: "+method));
                                int length=headers.stream().filter(h->h.startsWith("Content-Length: "))
                                        .mapToInt(h->Integer.parseInt(h.substring(16))).findFirst().orElseThrow();
                                char[] request=new char[length];
                                for (int read=0;read<length;) {
                                    int count=reader.read(request,read,length-read);
                                    if (count<0) throw new java.io.EOFException();
                                    read+=count;
                                }
                                String body=new String(request);
                                assertTrue(body.contains("\"method\":\""+method+"\""));
                                assertFalse(body.contains("tools/call"));
                                if (index>1) assertTrue(body.contains("\"cursor\":\"page"+(index-1)+"\""));
                                byte[] response=responses.get(index).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                                peer.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n"
                                        +"Content-Length: "+response.length+"\r\n\r\n")
                                        .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                                peer.getOutputStream().write(response);
                            }
                        }
                        return null;
                    });
                    try (var aggregate=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),
                            event->{},host->new java.net.InetAddress[]{address})) {
                        assertEquals("CATALOG_LIMIT",assertThrows(IllegalStateException.class,()->
                                new McpCatalogAcquisition(aggregate,workspace).acquire(owner,source,acceptedHead,oversizedAttempt))
                                .getMessage());
                    }
                    aggregateServer.get(10,TimeUnit.SECONDS);
                    assertEquals(acceptedHead,workspace.state(owner,source.id()).head());
                    var retained=workspace.read(owner,source.id(),acceptedHead);
                    assertEquals(draft.revision(),retained.revision());
                    assertEquals(acceptedFingerprint,retained.contentFingerprint());
                    assertEquals(acceptedCatalog,retained.result().candidate().contractJson());
                    assertThrows(NoSuchElementException.class,()->workspace.receipt(owner,source.id(),oversizedAttempt));
                    assertEquals(acceptedSnapshot,store.current().id());
                }
                assertEquals("lookupEntity",draft.result().candidate().operations().getFirst().key());
                if (sector.equals("banking")) assertEquals("MISSING_OUTPUT_SCHEMA",draft.result().diagnostics().getFirst().code());
                var entries=new ArrayList<Entry>();
                var declarations=new EnumMap<Target,ImportPublication.Declaration>(Target.class);
                var selectors=List.of(new Selector(Target.CAPABILITY,List.of("operations","lookupEntity")),
                        new Selector(Target.PARAMETER,List.of("operations","lookupEntity","inputSchema","properties","value")),
                        new Selector(Target.OUTPUT,List.of("operations","lookupEntity","outputSchema","properties","entity")));
                if (!sector.equals("banking")) {
                    var matching=MappingWorkflow.evaluate(workspace,owner,source.id(),draft.revision(),selectors);
                    assertEquals(DeterministicMatching.POLICY,matching.matching().policy());
                    assertEquals(3,matching.matching().decisions().size());
                }
                for (int i=0;i<3;i++) {
                    var row=oracle.getAsJsonArray("positions").get(i).getAsJsonObject();
                    var selector=selectors.get(i);
                    entries.add(new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,
                            row.get("concept").getAsString(),row.get("edition").getAsString()));
                    declarations.put(selector.target(),JSON.fromJson(row,ImportPublication.Declaration.class));
                }
                var manifest=new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,entries);
                SemanticMappingService.OutputSupplement supplement=null;
                if (sector.equals("banking")) {
                    String schema="{\"type\":\"object\",\"properties\":{\"entity\":{\"type\":\"string\"}},\"required\":[\"entity\"]}";
                    supplement=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),draft.revision(),
                            draft.contentFingerprint(),composition,"lookupEntity",schema);
                    var stale=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),"0".repeat(64),
                            draft.contentFingerprint(),composition,"lookupEntity",schema);
                    assertThrows(IllegalArgumentException.class,()->workspace.mappings().manual(owner,manifest,stale));
                    var incomplete=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),draft.revision(),
                            draft.contentFingerprint(),composition,"lookupEntity","{\"type\":\"object\"}");
                    assertThrows(IllegalArgumentException.class,()->workspace.mappings().manual(owner,manifest,incomplete));
                    var unsupported=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),draft.revision(),
                            draft.contentFingerprint(),composition,"lookupEntity",schema.replace("\"string\"","\"integer\""));
                    assertThrows(IllegalArgumentException.class,()->workspace.mappings().manual(owner,manifest,unsupported));
                    var unauthorized=supplement;
                    assertThrows(SecurityException.class,()->workspace.mappings().manual(reviewer,manifest,unauthorized));
                } else {
                    var contradictory=new SemanticMappingService.OutputSupplement(UUID.randomUUID(),source.id(),
                            draft.revision(),draft.contentFingerprint(),composition,"lookupEntity",
                            "{\"type\":\"object\",\"properties\":{\"entity\":{\"type\":\"string\"}},\"required\":[\"entity\"]}");
                    assertThrows(IllegalArgumentException.class,
                            ()->workspace.mappings().manual(owner,manifest,contradictory));
                }
                var assertion=supplement==null?workspace.mappings().manual(owner,manifest)
                        :workspace.mappings().manual(owner,manifest,supplement);
                var selections=entries.stream().map(e->new SemanticMappingService.Selection(
                        new SemanticMappingService.Citation(manifest.id(),1,e.id()),assertion.fingerprint())).toList();
                if (supplement!=null) {
                    var otherOwner=WorkspaceTest.actor(auth,key,"other-owner",OWNER_PERMISSIONS+" concepts:read "+REVIEW);
                    assertThrows(SecurityException.class,()->workspace.mappings().resolveSelection(otherOwner,
                            source.id(),draft.revision(),composition,selections));
                }
                var contract=new ImportPublication.Contract("REQUEST_RESPONSE","READ","2026-07-28",true,
                        "https://provider.example/mcp","Application","1","Lookup key","Entity");
                UUID initial=store.current().id();
                String intent=handoff.prepare(owner,source.id(),draft.revision(),initial,composition,"lookupEntity",
                        selections,ids,contract,declarations);
                historicalIntent[0]=intent;
                if (supplement!=null) {
                    var prepared=((RegistrationInbox)store).importIntent(owner.issuer(),PROVIDER,intent);
                    var evidence=JsonParser.parseString(prepared.evidence()).getAsJsonObject()
                            .getAsJsonObject("supplement");
                    assertEquals(supplement.id().toString(),evidence.get("id").getAsString());
                    assertEquals(supplement.fingerprint(),evidence.get("fingerprint").getAsString());
                    supplementFingerprint[0]=supplement.fingerprint();
                    supplementId[0]=supplement.id();
                    assertEquals(owner.subject(),evidence.get("subject").getAsString());
                    assertEquals(composition,evidence.get("composition").getAsString());
                    var original=workspace.read(owner,source.id(),draft.revision());
                    assertEquals(draft.contentFingerprint(),original.contentFingerprint());
                    assertEquals("MISSING_OUTPUT_SCHEMA",original.result().diagnostics().getFirst().code());
                    assertFalse(original.result().candidate().contractJson().contains("outputSchema"));
                    var receipt=workspace.receipt(owner,source.id(),acquisitionAttempt);
                    assertEquals(draft.revision(),receipt.revision());
                    assertEquals("MISSING_OUTPUT_SCHEMA",receipt.diagnostics().getFirst().code());
                }
                var pending=handoff.submit(owner,source.id(),intent).receipt();
                assertArrayEquals(discover.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        handoff.reviewEvidence(reviewer,pending.registrationId(),"discover"));
                assertArrayEquals(listing.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        handoff.reviewEvidence(reviewer,pending.registrationId(),"page1"));
                assertThrows(SecurityException.class, () -> handoff.reviewEvidence(reviewer,pending.registrationId(),"page0"));
                historicalRegistration[0]=pending.registrationId();
                assertEquals(initial,store.current().id());
                var validated=(RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,
                        pending.registrationId(),null,UUID.randomUUID());
                assertThrows(SecurityException.class,()->registry.execute(owner,Operation.APPROVE,
                        pending.registrationId(),validated.plan(),UUID.randomUUID()));
                registry.execute(reviewer,Operation.APPROVE,pending.registrationId(),validated.plan(),UUID.randomUUID());
                var published=(RegistryJournal.Decision)registry.execute(publisher,Operation.PUBLISH,
                        pending.registrationId(),validated.plan(),UUID.randomUUID());
                historicalPlan[0]=validated.plan();
                assertEquals("PUBLISHED",published.state());
                var owners=new HashMap<String,String>();
                ids.values().forEach(id->owners.put(id,PROVIDER));
                var policy=new RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60);
                try (var runtime=new RuntimeRegistry((PublishedMembership)store,auth,owners,policy)) {
                    var discovery=new DiscoveryService((PublishedDescription)store,auth,runtime,owners,
                            new DiscoveryPolicy(true,4096,16,256,32,65536,1,2000));
                    var consumer=WorkspaceTest.actor(auth,key,"consumer","discovery:read");
                    var request=new DiscoveryService.Request(composition,ids.get("cap"),4,List.of(),List.of(),
                            Set.of("MCP"),true,null);
                    var found=discovery.search(consumer,request,UUID.randomUUID());
                    var match=Stream.concat(found.conditional().stream(),found.compatible().stream())
                            .findFirst().orElseThrow();
                    assertEquals(ids.get("binding1"),match.binding());
                    assertTrue(runtime.lookup(PROVIDER,ids.get("app1"),ids.get("offer1"),ids.get("binding1")).isEmpty());
                    var removal=Set.of(ids.get("offer1"),ids.get("binding1"),ids.get("keyField"),ids.get("valueField"));
                    assertThrows(IllegalArgumentException.class,()->registry.withdrawImported(publisher,
                            pending.registrationId(),published.snapshot(),Set.of(ids.get("offer1"),ids.get("binding1")),
                            "incomplete",UUID.randomUUID()));
                    var withdrawn=(RegistryJournal.Decision)registry.withdrawImported(publisher,pending.registrationId(),
                            published.snapshot(),removal,"retired",UUID.randomUUID());
                    withdrawnSnapshot[0]=withdrawn.snapshot();
                    assertEquals("WITHDRAWN",withdrawn.state());
                    assertTrue(discovery.search(consumer,request,UUID.randomUUID()).compatible().isEmpty());
                }
                if (supplement!=null) {
                    ImportWorkspace.Draft successor;
                    try (var secure=new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),
                            event->{},host->new java.net.InetAddress[]{address})) {
                        successor=new McpCatalogAcquisition(secure,workspace).acquire(owner,source,draft.revision(),UUID.randomUUID());
                    }
                    assertNotEquals(draft.revision(),successor.revision());
                    var oldSupplement=supplement;
                    assertThrows(IllegalArgumentException.class,
                            ()->workspace.mappings().manual(owner,manifest,oldSupplement));
                    server.get(10,TimeUnit.SECONDS);
                }
            } finally { served.shutdownNow(); }
        }
        var archive=directory.resolve("mcp-history.nq");
        WorkspaceTest.transfer("export",directory.resolve("db"),archive,null);
        var restoredDirectory=Files.createDirectory(directory.resolve("cold-restored"));
        String archiveDigest=OpenApiAdapter.fingerprint(Files.readAllBytes(archive));
        WorkspaceTest.transfer("restore",restoredDirectory.resolve("db"),archive,archiveDigest);
        WorkspaceTest.transfer("verify",restoredDirectory.resolve("db"),archive,archiveDigest);
        Files.copy(directory.resolve("karabakom.yaml"),restoredDirectory.resolve("karabakom.yaml"));
        Files.copy(directory.resolve("public-keys.json"),restoredDirectory.resolve("public-keys.json"));
        new Installation(restoredDirectory).apply();
        for (Path context:List.of(directory,restoredDirectory)) try (var reopened=RegistrationService.open(context)) {
            var auth=reopened.attachImportWorkspace((security,storage)->security);
            var store=reopened.attachImportWorkspace((security,storage)->(EnterpriseKnowledgeStore)storage);
            var restoredHandoff=ImportPublication.attach(reopened,assignments,List.of(adapter));
            var workspace=restoredHandoff.workspace();
            var owner=WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read "+REVIEW);
            var restored=workspace.read(owner,source.id(),historicalRevision[0]);
            assertEquals("lookupEntity",restored.result().candidate().operations().getFirst().key());
            assertEquals(historicalRevision[0],workspace.receipt(owner,source.id(),acquisitionAttempt).revision());
            if (sector.equals("banking")) assertEquals("MISSING_OUTPUT_SCHEMA",
                    workspace.receipt(owner,source.id(),acquisitionAttempt).diagnostics().getFirst().code());
            assertEquals(withdrawnSnapshot[0],store.current().id());
            var foreign=WorkspaceTest.actor(auth,key,"other-owner",OWNER_PERMISSIONS+" concepts:read");
            assertThrows(SecurityException.class,()->workspace.read(foreign,source.id(),historicalRevision[0]));
            assertTrue(restoredHandoff.status(
                    owner,source.id(),historicalIntent[0]).isPresent());
            var history=((RegistryJournal)store).inspect(historicalRegistration[0]);
            assertTrue(history.recent().stream().anyMatch(d->d.state().equals("PUBLISHED")));
            assertTrue(history.recent().stream().anyMatch(d->d.state().equals("WITHDRAWN")));
            var publisher=WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
            assertEquals("PUBLISHED",((RegistryJournal.Decision)reopened.attach(SemanticRegistry::new).execute(
                    publisher,Operation.PUBLISH,historicalRegistration[0],historicalPlan[0],UUID.randomUUID())).state());
            assertEquals(withdrawnSnapshot[0],store.current().id());
            if (sector.equals("banking")) {
                assertFalse(restored.result().candidate().contractJson().contains("outputSchema"));
                var evidence=JsonParser.parseString(((RegistrationInbox)store).importIntent(
                        owner.issuer(),PROVIDER,historicalIntent[0]).evidence()).getAsJsonObject()
                        .getAsJsonObject("supplement");
                assertEquals(supplementId[0].toString(),evidence.get("id").getAsString());
                assertEquals(supplementFingerprint[0],evidence.get("fingerprint").getAsString());
                assertEquals(owner.subject(),evidence.get("subject").getAsString());
                assertEquals(composition,evidence.get("composition").getAsString());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"banking", "insurance", "manufacturing"})
    void importedOperationSurvivesReviewWithdrawalAndRestart(String sector) throws Exception {
        Path fixture = Path.of("../../tests/governed-import-publication", sector);
        JsonObject oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
        Map<String,String> ids = new TreeMap<>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(), e.getValue().getAsString()));
        var adapter = new OpenApiAdapter(true);
        var source = new ImportWorkspace.Source(UUID.fromString(oracle.get("source").getAsString()),"operation",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        var assignments = List.of(new ImportWorkspace.Assignment(PROVIDER, source));
        String composition = currentComposition(oracle.get("composition").getAsString());
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"), new JWKSet(key.toPublicJWK()).toString());
        String family = switch (sector) { case "banking" -> "fibo"; case "manufacturing" -> "iof"; default -> sector; };
        configure(family, ids, source.id());
        var installation = new Installation(directory);
        installation.apply();
        UUID initial;
        try (var store = Tdb2KnowledgeStore.create(installation)) { initial = store.current().id(); }
        String intent;
        UUID registration;
        UUID[] originalAttempt = new UUID[1];
        RegistryJournal.Decision validated;
        RegistryJournal.Decision published;
        RegistryJournal.Decision withdrawn;
        var correlation = UUID.randomUUID();
        try (var service = RegistrationService.open(directory)) {
            var auth = service.attachImportWorkspace((security, storage) -> security);
            var store = service.attachImportWorkspace((security, storage) -> (EnterpriseKnowledgeStore)storage);
            var inbox = (RegistrationInbox)store;
            var registry = service.attach(SemanticRegistry::new);
            var handoff = ImportPublication.attach(service, assignments, List.of(adapter));
            var workspace = handoff.workspace();
            var owner = WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read "+REVIEW);
            var reviewer = WorkspaceTest.actor(auth,key,"reviewer",REVIEW);
            var publisher = WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
            workspace.create(owner,source);
            var grant = new AcquisitionGrant(source,URI.create("https://fixture.test/doc"),
                    Set.of(AcquisitionTest.fixtureAddress()),null,null);
            ImportWorkspace.Draft draft;
            try (var intake = new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                var member = UUID.randomUUID();
                originalAttempt[0] = member;
                var input = intake.supplied(owner,source.id(),member,Files.readAllBytes(fixture.resolve("openapi.json")));
                draft = workspace.submitAcquired(owner,source,null,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",input));
            }
            var entries = new ArrayList<Entry>();
            var declarations = new EnumMap<Target,ImportPublication.Declaration>(Target.class);
            for (var item : oracle.getAsJsonArray("positions")) {
                var row = item.getAsJsonObject();
                var selector = JSON.fromJson(row.get("selector"),Selector.class);
                entries.add(new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,
                        row.get("concept").getAsString(),row.get("edition").getAsString()));
                declarations.put(selector.target(),JSON.fromJson(row,ImportPublication.Declaration.class));
            }
            var manifest = new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                    draft.contentFingerprint(),composition,entries);
            var assertion = workspace.mappings().manual(owner,manifest);
            var selections = entries.stream().map(e -> new SemanticMappingService.Selection(
                    new SemanticMappingService.Citation(manifest.id(),1,e.id()),assertion.fingerprint())).toList();
            var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                    oracle.getAsJsonObject("supplements").get("artifactLocation").getAsString(),"Application","1","lookup value","entity IRI");
            String op = oracle.get("operationKey").getAsString();
            intent = handoff.prepare(owner,source.id(),draft.revision(),initial,composition,op,selections,ids,contract,declarations);
            assertEquals(intent,handoff.prepare(owner,source.id(),draft.revision(),initial,composition,op,selections,ids,contract,declarations));
            var prepared = inbox.importIntent(owner.issuer(),PROVIDER,intent);
            byte[] expected = Files.readAllBytes(fixture.resolve("packet.nq"));
            assertArrayEquals(expected,Base64.getDecoder().decode(prepared.payloadBase64()));
            compareRows(oracle,prepared.evidence());
            assertTrue(handoff.status(owner,source.id(),intent).isEmpty());
            assertThrows(SecurityException.class, () -> service.submit(owner,"1",composition,"sdk",expected,correlation));
            var foreign = WorkspaceTest.actor(auth,key,"other-client",OWNER_PERMISSIONS);
            assertThrows(SecurityException.class, () -> handoff.submit(foreign,source.id(),intent));
            assertThrows(SecurityException.class, () -> handoff.status(foreign,source.id(),intent));
            var pending = handoff.submit(owner,source.id(),intent);
            assertTrue(pending.created());
            registration = pending.receipt().registrationId();
            assertFalse(handoff.submit(owner,source.id(),intent).created());
            assertEquals("IDEMPOTENCY_CONFLICT",assertThrows(IllegalArgumentException.class, () -> service.submit(
                    owner,"1",composition,"import-"+intent,expected,correlation)).getMessage());
            assertEquals(registration,handoff.status(owner,source.id(),intent).orElseThrow().registrationId());
            assertArrayEquals(Files.readAllBytes(fixture.resolve("openapi.json")),
                    handoff.reviewEvidence(reviewer, registration, "root"));
            String savedEvidence = changeAcquisitionField(store, originalAttempt[0], "originalEvidence",
                    Base64.getEncoder().encodeToString("altered acquisition".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            try {
                assertEquals("EVIDENCE_INTEGRITY_FAILURE", assertThrows(IllegalStateException.class,
                        () -> handoff.reviewEvidence(reviewer, registration, "root")).getMessage());
            } finally { changeAcquisitionField(store, originalAttempt[0], "originalEvidence", savedEvidence); }
            changeAcquisitionField(store, originalAttempt[0], "originalEvidence", null);
            try {
                assertEquals("EVIDENCE_INTEGRITY_FAILURE", assertThrows(IllegalStateException.class,
                        () -> handoff.reviewEvidence(reviewer, registration, "root")).getMessage());
            } finally { changeAcquisitionField(store, originalAttempt[0], "originalEvidence", savedEvidence); }
            String savedReceipt = ((ImportStorage) store).readReceipt(() ->
                    JSON.toJson(List.of(owner.issuer(),PROVIDER)), source.id(), originalAttempt[0]);
            var oldReceipt = JsonParser.parseString(savedReceipt).getAsJsonObject();
            oldReceipt.remove("originalRetained");
            UUID unrelatedAttempt = UUID.randomUUID();
            byte[] currentBytes = "C-GATE-UNRELATED-ACQUISITION".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            try (var intake = new SecureAcquisition(workspace,List.of(grant),SecureAcquisition.Limits.defaults(),event -> {})) {
                intake.supplied(owner,source.id(),unrelatedAttempt,currentBytes);
            }
            changeAcquisitionField(store, originalAttempt[0], "originalEvidence", null);
            changeAcquisitionField(store, originalAttempt[0], "receipt", oldReceipt.toString());
            try {
                assertEquals("ORIGINAL_EVIDENCE_UNAVAILABLE", assertThrows(NoSuchElementException.class,
                        () -> handoff.reviewEvidence(reviewer, registration, "root")).getMessage());
                assertArrayEquals(currentBytes,workspace.originalEvidence(owner,source.id(),unrelatedAttempt));
                assertEquals(HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(currentBytes)),
                        workspace.receipt(owner,source.id(),unrelatedAttempt)
                        .acquisition().evidence().sha256());
                assertThrows(SecurityException.class, () -> handoff.reviewEvidence(foreign, registration, "root"));
            } finally {
                changeAcquisitionField(store, originalAttempt[0], "receipt", savedReceipt);
                changeAcquisitionField(store, originalAttempt[0], "originalEvidence", savedEvidence);
            }
            var wrongSource = JsonParser.parseString(savedReceipt).getAsJsonObject();
            wrongSource.getAsJsonObject("source").addProperty("id", UUID.randomUUID().toString());
            changeAcquisitionField(store, originalAttempt[0], "receipt", wrongSource.toString());
            try { assertThrows(SecurityException.class, () -> handoff.reviewEvidence(reviewer, registration, "root")); }
            finally { changeAcquisitionField(store, originalAttempt[0], "receipt", savedReceipt); }
            String ownerKey = JSON.toJson(List.of(owner.issuer(),PROVIDER));
            String savedBundle = ((ImportStorage) store).acquisitionBundle(() -> ownerKey, source.id(), draft.revision());
            UUID bundleAttempt = UUID.fromString(JsonParser.parseString(savedBundle).getAsJsonObject().get("attempt").getAsString());
            var wrongRevision = JsonParser.parseString(savedBundle).getAsJsonObject();
            wrongRevision.addProperty("revision", "0".repeat(64));
            changeAcquisitionField(store, bundleAttempt, "receipt", wrongRevision.toString());
            try { assertThrows(NoSuchElementException.class, () -> handoff.reviewEvidence(reviewer, registration, "root")); }
            finally { changeAcquisitionField(store, bundleAttempt, "receipt", savedBundle); }
            var wrongAttempt = JsonParser.parseString(savedBundle).getAsJsonObject();
            wrongAttempt.getAsJsonObject("acquisitionAttempts").addProperty("root", UUID.randomUUID().toString());
            changeAcquisitionField(store, bundleAttempt, "receipt", wrongAttempt.toString());
            try { assertThrows(NoSuchElementException.class, () -> handoff.reviewEvidence(reviewer, registration, "root")); }
            finally { changeAcquisitionField(store, bundleAttempt, "receipt", savedBundle); }
            String unrelatedEvidence = changeAcquisitionField(store, unrelatedAttempt, "originalEvidence", null);
            changeAcquisitionField(store, unrelatedAttempt, "originalEvidence", unrelatedEvidence);
            changeAcquisitionField(store, originalAttempt[0], "originalEvidence", unrelatedEvidence);
            try {
                assertEquals("EVIDENCE_INTEGRITY_FAILURE", assertThrows(IllegalStateException.class,
                        () -> handoff.reviewEvidence(reviewer, registration, "root")).getMessage());
            } finally { changeAcquisitionField(store, originalAttempt[0], "originalEvidence", savedEvidence); }
            assertThrows(SecurityException.class, () -> handoff.reviewEvidence(owner, registration, "root"));
            assertThrows(SecurityException.class, () -> handoff.reviewEvidence(foreign, registration, "root"));
            assertThrows(SecurityException.class, () -> handoff.reviewEvidence(reviewer, registration, "page0"));
            assertThrows(SecurityException.class, () -> handoff.reviewEvidence(reviewer, UUID.randomUUID(), "root"));
            assertThrows(SecurityException.class, () -> workspace.originalEvidence(reviewer, source.id(), UUID.randomUUID()));
            assertEquals(initial,store.current().id());
            validated = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,registration,null,correlation);
            assertEquals("VALIDATED",validated.state());
            assertThrows(SecurityException.class, () -> registry.execute(owner,Operation.APPROVE,registration,validated.plan(),correlation));
            assertThrows(NoSuchElementException.class, () -> registry.execute(publisher,Operation.PUBLISH,registration,validated.plan(),correlation));
            registry.execute(reviewer,Operation.APPROVE,registration,validated.plan(),correlation);
            var limited = WorkspaceTest.actor(auth,key,"no-binding","registry:publish");
            assertThrows(SecurityException.class, () -> handoff.reviewEvidence(limited,registration,"root"));
            assertThrows(NoSuchElementException.class, () -> registry.execute(limited,Operation.PUBLISH,registration,validated.plan(),correlation));
        }
        if (sector.equals("insurance")) verifyRevocations(assignments,adapter,key,registration,validated);
        try (var service = RegistrationService.open(directory)) {
            var auth = service.attachImportWorkspace((security,storage) -> security);
            var store = service.attachImportWorkspace((security,storage) -> (EnterpriseKnowledgeStore)storage);
            ImportPublication.attach(service,assignments,List.of(adapter));
            var registry = service.attach(SemanticRegistry::new);
            var owner = WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read");
            var publisher = WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
            published = (RegistryJournal.Decision)registry.execute(publisher,Operation.PUBLISH,registration,validated.plan(),correlation);
            assertEquals("PUBLISHED",published.state());
            String successor = "<"+ids.get("binding")+"2> ";
            String graph = " <urn:registration:assertions> .\n";
            String core = "https://karabakom.org/karabakom/ontology/core/";
            String newRevision = successor+"<http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <"+core+"ResourceVersion>"+graph
                    +successor+"<"+core+"isVersionOf> <"+ids.get("binding")+">"+graph
                    +successor+"<"+core+"versionIdentifier> \"2\""+graph;
            assertEquals("IMPORT_REQUIRED",assertThrows(SecurityException.class, () -> service.submit(owner,"1",composition,
                    "native-successor",newRevision.getBytes(java.nio.charset.StandardCharsets.UTF_8),correlation)).getMessage());
            Set<String> removal = Set.of(ids.get("offer1"),ids.get("binding1"),ids.get("keyField"),ids.get("valueField"));
            var journal = (RegistryJournal)store;
            Map<String,String> owners = new HashMap<>();
            ids.values().forEach(id -> owners.put(id,PROVIDER));
            var runtimePolicy = new RuntimePolicy(true,90,30,10,5,16,32,64,8192,10,60);
            try (var runtime = new RuntimeRegistry((PublishedMembership)store,auth,owners,runtimePolicy)) {
                var discovery = new DiscoveryService((PublishedDescription)store,auth,runtime,owners,new DiscoveryPolicy(true,4096,16,256,32,65536,1,2000));
                var caller = WorkspaceTest.actor(auth,key,"consumer","discovery:read");
                var request = new DiscoveryService.Request(composition,ids.get("cap"),4,List.of(),List.of(),Set.of("REST"),true,null);
                var catalog = discovery.search(caller,request,correlation);
                var result = Stream.concat(catalog.conditional().stream(),catalog.compatible().stream()).findFirst().orElseThrow();
                assertEquals(ids.get("binding1"),result.binding());
                assertEquals(ids.get("offer1"),result.offering());
                assertEquals(ids.get("contract1"),result.contract());
                var instance = new RuntimeInstance("import-test",composition,ids.get("app1"),Set.of(ids.get("offer1")),Set.of(ids.get("binding1")));
                assertTrue(runtime.lookup(PROVIDER,instance.asset(),result.offering(),result.binding()).isEmpty());
                runtime.register(owner,instance,correlation);
                assertEquals(1,runtime.lookup(PROVIDER,instance.asset(),result.offering(),result.binding()).size());
                assertThrows(IllegalArgumentException.class, () -> registry.withdraw(publisher,registration,result.offering(),"offering only",correlation));
                for (String limited : List.of("no-offer","no-binding","no-field")) {
                    var partial = WorkspaceTest.actor(auth,key,limited,"registry:withdraw");
                    assertThrows(SecurityException.class, () -> registry.withdrawImported(partial,registration,published.snapshot(),removal,"incomplete grant",correlation));
                }
                assertThrows(IllegalArgumentException.class, () -> registry.withdrawImported(publisher,registration,published.snapshot(),
                        Set.of(result.offering(),result.binding()),"incomplete set",correlation));
                assertThrows(ConcurrentModificationException.class, () -> registry.withdrawImported(publisher,registration,initial,removal,"stale",correlation));
                var checks = new java.util.concurrent.atomic.AtomicInteger();
                assertThrows(SecurityException.class, () -> journal.withdrawImported(registration,published.snapshot(),removal,
                        published.actor(),published.policy(),"late denial",() -> {
                            if (checks.incrementAndGet() == 2) throw new SecurityException("late denial");
                        }));
                assertEquals(2,checks.get());
                assertEquals(published.snapshot(),store.current().id());
                assertTrue(journal.inspect(registration).recent().stream().noneMatch(d -> d.state().equals("WITHDRAWN")));
                UUID withdrawalBase = checkExternalDependency(store,registry,registration,publisher,published.snapshot(),removal,result.offering());
                var rival = service.attach(SemanticRegistry::new);
                var ready = new CyclicBarrier(2);
                try (var workers = Executors.newFixedThreadPool(2)) {
                    var attempts = List.of(registry,rival).stream().map(endpoint -> workers.submit(() -> {
                        ready.await(10,TimeUnit.SECONDS);
                        try {
                            return (RegistryJournal.Decision)endpoint.withdrawImported(publisher,registration,
                                    withdrawalBase,removal,"retired",UUID.randomUUID());
                        } catch (ConcurrentModificationException stale) { return null; }
                    })).toList();
                    var outcomes = new ArrayList<RegistryJournal.Decision>();
                    for (var attempt : attempts) {
                        var resultOfAttempt = attempt.get(20,TimeUnit.SECONDS);
                        if (resultOfAttempt != null) outcomes.add(resultOfAttempt);
                    }
                    assertEquals(1,outcomes.size());
                    withdrawn = outcomes.getFirst();
                }
                assertEquals("WITHDRAWN",withdrawn.state());
                assertTrue(runtime.lookup(PROVIDER,instance.asset(),result.offering(),result.binding()).isEmpty());
                var after = discovery.search(caller,request,correlation);
                assertEquals(withdrawn.snapshot(),after.snapshot());
                assertTrue(after.conditional().isEmpty() && after.compatible().isEmpty() && after.rejected().isEmpty());
            }
        }
        var contexts = new ArrayList<>(List.of(directory));
        if (sector.equals("insurance")) {
            var archive = directory.resolve("withdrawn-history.nq");
            WorkspaceTest.transfer("export",directory.resolve("db"),archive,null);
            var restored = Files.createDirectory(directory.resolve("restored"));
            WorkspaceTest.transfer("restore",restored.resolve("db"),archive,OpenApiAdapter.fingerprint(Files.readAllBytes(archive)));
            Files.copy(directory.resolve("karabakom.yaml"),restored.resolve("karabakom.yaml"));
            Files.copy(directory.resolve("public-keys.json"),restored.resolve("public-keys.json"));
            new Installation(restored).apply();
            contexts.add(restored);
        }
        for (Path context : contexts) try (var service = RegistrationService.open(context)) {
            var auth = service.attachImportWorkspace((security,storage) -> security);
            var store = service.attachImportWorkspace((security,storage) -> (EnterpriseKnowledgeStore)storage);
            var registry = service.attach(SemanticRegistry::new);
            var handoff = ImportPublication.attach(service,assignments,List.of(adapter));
            var owner = WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read");
            var publisher = WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
            assertEquals(registration,handoff.status(owner,source.id(),intent).orElseThrow().registrationId());
            assertEquals(registration,handoff.submit(owner,source.id(),intent).receipt().registrationId());
            assertEquals(published,registry.execute(publisher,Operation.PUBLISH,registration,published.plan(),correlation));
            assertEquals(withdrawn.snapshot(),store.current().id());
            assertEquals(23,store.snapshot(published.snapshot()).active().size());
            assertEquals(19,store.current().active().size());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true,false})
    void groupedImportRequiresCurrentSourceAndExactMemberScope(boolean advanceSource) throws Exception {
        Path fixture = Path.of("../../tests/governed-import-publication/insurance");
        var oracle = JsonParser.parseString(Files.readString(fixture.resolve("oracle.json"))).getAsJsonObject();
        var input = JsonParser.parseString(Files.readString(fixture.resolve("openapi.json"))).getAsJsonObject();
        var output = input.getAsJsonObject("paths").getAsJsonObject("/lookup").getAsJsonObject("get")
                .getAsJsonObject("responses").getAsJsonObject("200");
        output.addProperty("description","Required JSON array of matching insurance undertakings and their legal name.");
        output.getAsJsonObject("content").getAsJsonObject("application/json")
                .add("schema",JsonParser.parseString("{\"$ref\":\"#/components/schemas/Rows\"}"));
        input.add("components",JsonParser.parseString("""
                {"schemas":{"Rows":{"type":"array","items":{"type":"object","properties":{"name":{"type":"string"}}}}}}
                """));
        Map<String,String> ids = new TreeMap<>();
        oracle.getAsJsonObject("assignments").entrySet().forEach(e -> ids.put(e.getKey(),e.getValue().getAsString()));
        for (String role : List.of("schema","schema1","element","container","schemaPin","elementPin","schema1Ref","elementRef"))
            ids.put(role,"urn:fixture:import:insurance:"+role);
        var adapter = new OpenApiAdapter();
        var source = new ImportWorkspace.Source(UUID.randomUUID(),"groups",
                new IntegrationAdapter.Format("openapi","application/json","3.2.0"),adapter.identity());
        configure("insurance",ids,source.id());
        var key = new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        var installation = new Installation(directory);
        installation.apply();
        UUID base;
        try (var store = Tdb2KnowledgeStore.create(installation)) { base = store.current().id(); }
        try (var service = RegistrationService.open(directory)) {
            var auth = service.attachImportWorkspace((security,storage) -> security);
            var store = service.attachImportWorkspace((security,storage) -> (EnterpriseKnowledgeStore)storage);
            var owner = WorkspaceTest.actor(auth,key,OWNER,OWNER_PERMISSIONS+" concepts:read");
            var operator = WorkspaceTest.actor(auth,key,"independent",REVIEW+" "+PUBLISH);
            var management = service.attach(SemanticRegistry::new);
            var handoff = ImportPublication.attach(service,List.of(new ImportWorkspace.Assignment(PROVIDER,source)),List.of(adapter));
            handoff.workspace().create(owner,source);
            var grant = new AcquisitionGrant(source,URI.create("https://fixture.test/doc"),Set.of(AcquisitionTest.fixtureAddress()),null,null);
            try (var acquisition = new SecureAcquisition(handoff.workspace(),List.of(grant),SecureAcquisition.Limits.defaults(),event -> {});
                    var workers = Executors.newFixedThreadPool(2)) {
                var draft = acquire(handoff.workspace(),acquisition,owner,source,null,input);
                var entries = new ArrayList<Entry>();
                var declarations = new EnumMap<Target,ImportPublication.Declaration>(Target.class);
                for (var item : oracle.getAsJsonArray("positions")) {
                    var row = item.getAsJsonObject();
                    var selector = JSON.fromJson(row.get("selector"),Selector.class);
                    addGroupedPosition(entries,declarations,row,selector);
                    var shared = "root#/components/schemas/Rows";
                    if (selector.target() == Target.CAPABILITY) addGroupedPosition(entries,declarations,row,
                            new Selector(Target.SCHEMA,List.of("schemas",shared,"items")));
                    if (selector.target() == Target.PARAMETER) addGroupedPosition(entries,declarations,row,
                            new Selector(Target.PROPERTY,List.of("schemas",shared,"items","properties","name")));
                }
                String composition = currentComposition(oracle.get("composition").getAsString());
                var manifest = new SemanticMappingManifest("1",UUID.randomUUID(),1,source.id(),draft.revision(),
                        draft.contentFingerprint(),composition,entries);
                var asserted = handoff.workspace().mappings().manual(owner,manifest);
                var selections = entries.stream().map(e -> new SemanticMappingService.Selection(
                        new SemanticMappingService.Citation(manifest.id(),1,e.id()),asserted.fingerprint())).toList();
                var decisions = new ArrayList<RegistryJournal.Decision>();
                var digests = new HashSet<String>();
                for (String label : List.of("matched undertakings","matching organizations")) {
                    var contract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                            "https://provider.example/openapi","Application","1","lookup value",label,
                            new ImportPublication.Observation("urn:fixture:undertaking","urn:fixture:oneUndertaking","urn:fixture:name"));
                    String intent = handoff.prepare(owner,source.id(),draft.revision(),base,composition,oracle.get("operationKey").getAsString(),
                            selections,ids,contract,declarations);
                    assertTrue(digests.add(intent));
                    if (digests.size() == 1) assertAdmissionRollsBack(store,owner,intent);
                    var ready = new CyclicBarrier(2);
                    Callable<RegistrationService.Submission> admit = () -> {
                        ready.await(10,TimeUnit.SECONDS);
                        return handoff.submit(owner,source.id(),intent);
                    };
                    var first = workers.submit(admit);
                    var second = workers.submit(admit);
                    var accepted = first.get(20,TimeUnit.SECONDS);
                    var replay = second.get(20,TimeUnit.SECONDS);
                    assertEquals(accepted.receipt(),replay.receipt());
                    assertNotEquals(accepted.created(),replay.created());
                    UUID id = accepted.receipt().registrationId();
                    var foreign = WorkspaceTest.actor(auth,key,"other-client",OWNER_PERMISSIONS);
                    assertTrue(service.status(foreign,id,UUID.randomUUID()).isEmpty());
                    assertPrivateGraphsExcluded(store,base,ids.get("binding1"),false);
                    var plan = (RegistryJournal.Decision)management.execute(operator,Operation.VALIDATE,id,null,UUID.randomUUID());
                    var impersonatingSubject = sameOwnerSubject(auth,key);
                    assertThrows(SecurityException.class, () -> management.execute(impersonatingSubject,Operation.APPROVE,id,plan.plan(),UUID.randomUUID()));
                    decisions.add((RegistryJournal.Decision)management.execute(operator,Operation.APPROVE,id,plan.plan(),UUID.randomUUID()));
                }
                assertNotEquals(decisions.get(0).registration(),decisions.get(1).registration());
                if (advanceSource) {
                    input.getAsJsonObject("info").addProperty("version","2");
                    acquire(handoff.workspace(),acquisition,owner,source,draft.revision(),input);
                    for (var decision : decisions) assertThrows(ConcurrentModificationException.class, () -> management.execute(operator,
                            Operation.PUBLISH,decision.registration(),decision.plan(),UUID.randomUUID()));
                    assertEquals(base,store.current().id());
                    return;
                }
                assertStagedPublicationRollsBack(store,decisions.getFirst());
                var ready = new CyclicBarrier(2);
                var attempts = decisions.stream().map(approval -> {
                    var endpoint = service.attach(SemanticRegistry::new);
                    return workers.submit(() -> {
                        ready.await(10,TimeUnit.SECONDS);
                        try { return (RegistryJournal.Decision)endpoint.execute(operator,Operation.PUBLISH,
                                approval.registration(),approval.plan(),UUID.randomUUID()); }
                        catch (ConcurrentModificationException stale) { return null; }
                        catch (IllegalArgumentException conflicting) {
                            assertEquals("IMMUTABLE_REVISION_CONFLICT",conflicting.getMessage());
                            return null;
                        }
                    });
                }).toList();
                var committed = new ArrayList<RegistryJournal.Decision>();
                for (var attempt : attempts) {
                    var outcome = attempt.get(20,TimeUnit.SECONDS);
                    if (outcome != null) committed.add(outcome);
                }
                assertEquals(1,committed.size());
                var published = committed.getFirst();
                assertPrivateGraphsExcluded(store,published.snapshot(),ids.get("binding1"),true);
                var removal = Set.of(ids.get("binding1"),ids.get("offer1"),ids.get("keyField"),ids.get("valueField"),ids.get("container"));
                var missing = new HashSet<>(removal);
                missing.remove(ids.get("container"));
                assertEquals("WITHDRAWAL_SET_MISMATCH",assertThrows(IllegalArgumentException.class, () -> management.withdrawImported(
                        operator,published.registration(),published.snapshot(),missing,"missing container",UUID.randomUUID())).getMessage());
                var limited = WorkspaceTest.actor(auth,key,"no-container",PUBLISH);
                assertThrows(SecurityException.class, () -> management.withdrawImported(limited,published.registration(),
                        published.snapshot(),removal,"unauthorized container",UUID.randomUUID()));
                var extra = new TreeSet<>(removal);
                extra.add(ids.get("schema1"));
                assertEquals("WITHDRAWAL_SET_MISMATCH",assertThrows(IllegalArgumentException.class, () -> management.withdrawImported(
                        operator,published.registration(),published.snapshot(),extra,"added schema",UUID.randomUUID())).getMessage());
                assertEquals(published.snapshot(),store.current().id());
                var secondIds = secondOffering(ids);
                String originalLabel = published.registration().equals(decisions.getFirst().registration())
                        ? "matched undertakings" : "matching organizations";
                var sameContract = new ImportPublication.Contract("REQUEST_RESPONSE","READ","HTTP/1.1",true,
                        "https://provider.example/openapi","Application","1","lookup value",originalLabel,
                        new ImportPublication.Observation("urn:fixture:undertaking","urn:fixture:oneUndertaking","urn:fixture:name"));
                String secondIntent = handoff.prepare(owner,source.id(),draft.revision(),published.snapshot(),composition,
                        oracle.get("operationKey").getAsString(),selections,secondIds,sameContract,declarations);
                var secondReceipt = handoff.submit(owner,source.id(),secondIntent).receipt();
                var secondPlan = (RegistryJournal.Decision)management.execute(operator,Operation.VALIDATE,
                        secondReceipt.registrationId(),null,UUID.randomUUID());
                var secondApproval = (RegistryJournal.Decision)management.execute(operator,Operation.APPROVE,
                        secondReceipt.registrationId(),secondPlan.plan(),UUID.randomUUID());
                var distinctSubjects = new TreeSet<>(secondIds.values());
                distinctSubjects.removeAll(ids.values());
                racePublicationWithWithdrawal(service,store,operator,published,secondApproval,removal,distinctSubjects,workers);
                assertPrivateGraphsExcluded(store,store.current().id(),ids.get("binding1"),false);
                var membership = (PublishedMembership)store;
                var retained = membership.publishedFacts(Set.of(ids.get("schema1"),ids.get("element")));
                assertEquals(Set.of(ids.get("element")),retained.subjects().get(ids.get("schema1"))
                        .get("https://karabakom.org/karabakom/ontology/data/hasElement"));
                assertTrue(retained.subjects().get(ids.get("element")).get("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
                        .contains("https://karabakom.org/karabakom/ontology/data/DataElement"));
            }
        }
    }

    private static Map<String,String> secondOffering(Map<String,String> first) {
        var result = new TreeMap<>(first);
        for (String role : List.of("binding","binding1","offer","offer1","keyField","valueField","container"))
            result.put(role,first.get(role)+"Alternate");
        return result;
    }

    private static void racePublicationWithWithdrawal(RegistrationService service, EnterpriseKnowledgeStore store,
            ResourceServer.Principal actor, RegistryJournal.Decision original, RegistryJournal.Decision approved,
            Set<String> removal, Set<String> newSubjects, ExecutorService workers) throws Exception {
        var publication = service.attach(SemanticRegistry::new);
        var withdrawal = service.attach(SemanticRegistry::new);
        var barrier = new CyclicBarrier(2);
        var put = workers.submit(() -> {
            barrier.await(10,TimeUnit.SECONDS);
            try { return (RegistryJournal.Decision)publication.execute(actor,Operation.PUBLISH,
                    approved.registration(),approved.plan(),UUID.randomUUID()); }
            catch (ConcurrentModificationException lost) { return null; }
        });
        var remove = workers.submit(() -> {
            barrier.await(10,TimeUnit.SECONDS);
            try { return (RegistryJournal.Decision)withdrawal.withdrawImported(actor,original.registration(),
                    original.snapshot(),removal,"retired",UUID.randomUUID()); }
            catch (ConcurrentModificationException lost) { return null; }
        });
        var added = put.get(30,TimeUnit.SECONDS);
        var removed = remove.get(30,TimeUnit.SECONDS);
        assertNotEquals(added == null,removed == null);
        assertEquals(Optional.of(original.snapshot()),store.current().parent());
        var membership = (PublishedMembership)store;
        var newFacts = membership.publishedFacts(newSubjects).subjects();
        for (String subject : newSubjects) assertEquals(added == null,newFacts.get(subject).isEmpty(),subject);
        var firstFacts = membership.publishedFacts(removal).subjects();
        for (String subject : removal) assertEquals(removed != null,firstFacts.get(subject).isEmpty(),subject);
        var journal = (RegistryJournal)store;
        if (added != null) {
            assertFalse(journal.inspect(original.registration()).recent().stream().anyMatch(d -> d.state().equals("WITHDRAWN")));
            removed = (RegistryJournal.Decision)withdrawal.withdrawImported(actor,original.registration(),
                    added.snapshot(),removal,"retired",UUID.randomUUID());
        } else {
            assertEquals(approved,journal.latest(approved.registration()).orElseThrow());
        }
        assertEquals(original,publication.execute(actor,Operation.PUBLISH,original.registration(),original.plan(),UUID.randomUUID()));
        assertEquals(removed.snapshot(),store.current().id());
    }

    private static void assertAdmissionRollsBack(EnterpriseKnowledgeStore store, ResourceServer.Principal actor, String digest) {
        var inbox = (RegistrationInbox)store;
        var intent = inbox.importIntent(actor.issuer(),PROVIDER,digest);
        var packet = new RegistrationInbox.Packet(actor.issuer(),actor.client(),actor.subject(),PROVIDER,intent.version(),
                intent.composition(),"import-"+digest,intent.fingerprint(),intent.packetDigest(),intent.payloadBase64(),
                UUID.randomUUID(),intent.base(),digest);
        var model = ModelFactory.createDefaultModel();
        try {
            new org.karabakom.registration.SubmissionPolicy().parse(Base64.getDecoder().decode(packet.payloadBase64()),model);
            assertEquals("simulated intake denial",assertThrows(SecurityException.class, () -> inbox.admit(packet,model,
                    () -> { throw new SecurityException("simulated intake denial"); })).getMessage());
            assertEquals(intent.base(),store.current().id());
            assertTrue(inbox.retry(actor.issuer(),PROVIDER,packet.key()).isEmpty());
            assertEquals(intent,inbox.importIntent(actor.issuer(),PROVIDER,digest));
        } finally { model.close(); }
    }

    /** Mutate only one disposable acquisition record to exercise the real reviewer read path. */
    private static String changeAcquisitionField(EnterpriseKnowledgeStore store, UUID attempt,
            String name, String replacement) throws Exception {
        var field = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
        field.setAccessible(true);
        var dataset = (org.apache.jena.query.Dataset) field.get(store);
        var previous = new java.util.concurrent.atomic.AtomicReference<String>();
        org.apache.jena.system.Txn.executeWrite(dataset, () -> {
            var model = dataset.getNamedModel("urn:karabakom:storage:import-v1");
            var key = model.getProperty("urn:karabakom:storage:workspaceKey");
            var property = model.getProperty("urn:karabakom:storage:" + name);
            var records = model.listResourcesWithProperty(key);
            org.apache.jena.rdf.model.Resource target = null;
            try {
                while (records.hasNext()) {
                    var candidate = records.next();
                    if (candidate.getProperty(key).getString().endsWith("/attempt/" + attempt)) {
                        target = candidate;
                        break;
                    }
                }
            } finally { records.close(); }
            assertNotNull(target);
            if (target.hasProperty(property)) previous.set(target.getProperty(property).getString());
            target.removeAll(property);
            if (replacement != null) target.addProperty(property, replacement);
        });
        return previous.get();
    }

    private static void assertPrivateGraphsExcluded(EnterpriseKnowledgeStore store, UUID snapshot, String binding, boolean present) {
        try (var view = store.view(snapshot,false)) {
            var scope = org.karabakom.engine.query.QueryScope.dataset();
            var options = org.karabakom.engine.query.QueryOptions.defaults();
            String privateTriples = "VALUES ?g { <urn:karabakom:storage:registration-inbox> <urn:karabakom:storage:import-v1> } GRAPH ?g { ?s ?p ?o }";
            try (var answer = (org.karabakom.engine.query.AskQueryResult)view.sparql().execute(
                    "ASK { "+privateTriples+" }",scope,options);
                    var export = (org.karabakom.engine.query.RdfQueryResult)view.sparql().execute(
                            "CONSTRUCT { ?s ?p ?o } WHERE { "+privateTriples+" }",scope,options);
                    var active = (org.karabakom.engine.query.AskQueryResult)view.sparql().execute(
                            "ASK { GRAPH ?g { <"+binding+"> ?p ?o } }",scope,options)) {
                assertFalse(answer.answer());
                assertTrue(export.model().isEmpty());
                assertEquals(present,active.answer());
            }
        }
    }

    private static void assertStagedPublicationRollsBack(EnterpriseKnowledgeStore store, RegistryJournal.Decision approval) {
        var journal = (RegistryJournal)store;
        var inbox = (RegistrationInbox)store;
        var packet = inbox.pending(approval.registration()).orElseThrow().packet();
        var model = ModelFactory.createDefaultModel();
        var graphs = new TreeMap<String,org.apache.jena.rdf.model.Model>();
        try {
            new org.karabakom.registration.SubmissionPolicy().parse(Base64.getDecoder().decode(packet.payloadBase64()),model);
            for (var subject : model.listSubjects().toList()) {
                var definition = ModelFactory.createDefaultModel();
                definition.add(subject.listProperties());
                String digest = OpenApiAdapter.fingerprint(subject.getURI().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                graphs.put("urn:karabakom:enterprise:assertions:r-"+digest,definition);
            }
            assertEquals("simulated commit denial",assertThrows(SecurityException.class, () -> journal.publishApproved(
                    approval.registration(),approval.base(),approval.plan(),approval.actor(),approval.policy(),graphs,approval.id(),
                    () -> { throw new SecurityException("simulated commit denial"); })).getMessage());
            assertEquals(approval, journal.latest(approval.registration()).orElseThrow());
            assertEquals(approval.base(),store.current().id());
            assertTrue(inbox.existing(approval.base(),model.listSubjects().mapWith(s -> s.getURI()).toSet(),model).isEmpty());
        } finally {
            graphs.values().forEach(org.apache.jena.rdf.model.Model::close);
            model.close();
        }
    }

    private static void addGroupedPosition(List<Entry> entries, Map<Target,ImportPublication.Declaration> declarations,
            JsonObject row, Selector selector) {
        entries.add(new Entry(UUID.randomUUID(),selector,Meaning.DENOTES,row.get("concept").getAsString(),row.get("edition").getAsString()));
        declarations.put(selector.target(),JSON.fromJson(row,ImportPublication.Declaration.class));
    }

    private static ImportWorkspace.Draft acquire(ImportWorkspace workspace, SecureAcquisition acquisition,
            ResourceServer.Principal owner, ImportWorkspace.Source source, String previous, JsonObject input) {
        UUID member = UUID.randomUUID();
        var document = acquisition.supplied(owner,source.id(),member,input.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return workspace.submitAcquired(owner,source,previous,UUID.randomUUID(),"root",Map.of("root",member),Map.of("root",document));
    }

    private static ResourceServer.Principal sameOwnerSubject(ResourceServer server,RSAKey key) throws Exception {
        long now = java.time.Instant.now().getEpochSecond();
        var token = new com.nimbusds.jose.JWSObject(new com.nimbusds.jose.JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new com.nimbusds.jose.JOSEObjectType("at+jwt")).keyID("test").build(),
                new com.nimbusds.jose.Payload(Map.of("iss","https://identity.example.org/machines","aud","karabakom",
                        "sub",OWNER,"client_id","independent","gty","client_credentials","exp",now+300,"iat",now,"scope",REVIEW)));
        token.sign(new com.nimbusds.jose.crypto.RSASSASigner(key));
        return server.authenticate(token.serialize(),UUID.randomUUID());
    }

    private void verifyRevocations(List<ImportWorkspace.Assignment> assignments, OpenApiAdapter adapter, RSAKey key,
            UUID registration, RegistryJournal.Decision validated) throws Exception {
        Path config = directory.resolve("karabakom.yaml");
        String original = Files.readString(config);
        try {
            for (String revised : List.of(original.replace("principal: native-client\n          enabled: true",
                    "principal: native-client\n          enabled: false"),
                    original.replace("        reviewer:","        replacement-reviewer:"))) {
                assertNotEquals(original,revised);
                Files.writeString(config,revised);
                try (var service = RegistrationService.open(directory)) {
                    var auth = service.attachImportWorkspace((security,storage) -> security);
                    var handoff = ImportPublication.attach(service,assignments,List.of(adapter));
                    var registry = service.attach(SemanticRegistry::new);
                    var publisher = WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
                    var reviewer = WorkspaceTest.actor(auth,key,"reviewer",REVIEW);
                    assertThrows(SecurityException.class, () -> handoff.reviewEvidence(reviewer,registration,"root"));
                    assertThrows(SecurityException.class, () -> registry.execute(publisher,Operation.PUBLISH,registration,
                            validated.plan(),UUID.randomUUID()));
                    var store = service.attachImportWorkspace((security,storage) -> (EnterpriseKnowledgeStore)storage);
                    assertEquals(validated.base(),store.current().id());
                }
            }
        } finally { Files.writeString(config,original); }
    }

    private static UUID checkExternalDependency(EnterpriseKnowledgeStore store, RegistrationService.Management registry,
            UUID registration, ResourceServer.Principal publisher, UUID base, Set<String> removal, String offering) {
        var reference = ModelFactory.createDefaultModel();
        try {
            String core = "https://karabakom.org/karabakom/ontology/core/";
            var ref = reference.createResource("urn:fixture:dependency:ref",reference.createResource(core+"SemanticReference"));
            ref.addProperty(reference.createProperty(core+"referencedTermKind"),reference.createResource(core+"NAMED_INDIVIDUAL"));
            ref.addProperty(reference.createProperty(core+"referencedTermIRI"),reference.createTypedLiteral(offering,
                    org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
            String graph = "urn:karabakom:enterprise:assertions:externalReference";
            var active = store.snapshot(base).active();
            var withGraph = new TreeSet<>(active);
            withGraph.add(graph);
            var linked = store.commit(base,Map.of(graph,reference),withGraph,Set.of()).snapshot();
            assertEquals("REQUIRED_CURRENT_DEPENDENCY",assertThrows(IllegalArgumentException.class, () -> registry.withdrawImported(
                    publisher,registration,linked.id(),removal,"dependency",UUID.randomUUID())).getMessage());
            assertEquals(linked.id(),store.current().id());
            return store.commit(linked.id(),Map.of(),active,Set.of()).snapshot().id();
        } finally { reference.close(); }
    }

    private static void compareRows(JsonObject oracle, String evidence) {
        var actual = JsonParser.parseString(evidence).getAsJsonObject().getAsJsonArray("rows");
        var expected = oracle.getAsJsonArray("positions");
        assertEquals(expected.size(),actual.size());
        for (int i = 0; i < actual.size(); i++) {
            var row = actual.get(i).getAsJsonObject();
            var position = expected.get(i).getAsJsonObject();
            for (String field : List.of("member","enclosing","reference")) assertEquals(position.get(field),row.get(field));
            if (position.get("correspondence").isJsonNull()) assertFalse(row.has("correspondence"));
            else assertEquals(position.get("correspondence"),row.get("correspondence"));
            var assertion = row.getAsJsonObject("assertion").getAsJsonObject("entry");
            for (String field : List.of("meaning","concept","edition","selector")) assertEquals(position.get(field),assertion.get(field));
        }
    }

    private void configure(String family, Map<String,String> ids, UUID source) throws Exception {
        String setup = Files.readString(Path.of("../../config/security.example.yaml"))
                .replace("setup: {version: 1}", "setup: {version: 1, ontologies: {"+family+": {}}}")
                .replace("urn:fixture:native:",ids.get("cap").replaceFirst("cap$",""))
                .replace("[\"registration:submit\", \"registration:read\", \"registration:context:read\"]",scopes(OWNER_PERMISSIONS));
        var yaml = new StringBuilder(setup.stripTrailing()).append("\n        other: {principal: other-client, enabled: true, permissions: ")
                .append(scopes(OWNER_PERMISSIONS)).append(", allowed-resource-namespaces: ['urn:fixture:other:']}\n      operators:\n");
        operator(yaml,"reviewer",REVIEW,ids.values());
        operator(yaml,"publisher",PUBLISH,ids.values());
        var installed = new TreeSet<>(ids.values());
        if (ids.containsKey("container")) {
            installed.addAll(secondOffering(ids).values());
            operator(yaml,"independent",REVIEW+" "+PUBLISH,installed);
            var withoutContainer = new TreeSet<>(ids.values());
            withoutContainer.remove(ids.get("container"));
            operator(yaml,"no-container",PUBLISH,withoutContainer);
        }
        for (var omit : Map.of("no-offer","offer1","no-binding","binding1","no-field","valueField").entrySet()) {
            var allowed = new TreeSet<>(ids.values());
            allowed.remove(ids.get(omit.getValue()));
            operator(yaml,omit.getKey(),PUBLISH,allowed);
        }
        yaml.append("      consumers:\n        native-client: {enabled: true, permissions: ['concepts:read'], resources: ['")
                .append(ids.get("cap")).append("']}\n        consumer: {enabled: true, permissions: ['discovery:read'], allow-unavailable: true, resources: ['")
                .append(String.join("','",ids.values())).append("']}\n  persistence: {version: 1, type: tdb2, directory: db}\n")
                .append("  registration:\n    version: 1\n    assignments:\n");
        installed.forEach(id -> yaml.append("      '").append(id).append("': native\n"));
        yaml.append("      '").append(ids.get("binding")).append("2': native\n");
        yaml.append("    import-sources:\n");
        for (String role : List.of("binding","binding1","offer","offer1")) {
            yaml.append("      '").append(ids.get(role)).append("': '").append(source).append("'\n");
            if (ids.containsKey("container")) yaml.append("      '").append(secondOffering(ids).get(role))
                    .append("': '").append(source).append("'\n");
        }
        Files.writeString(directory.resolve("karabakom.yaml"),yaml.toString().replace("\r\n","\n"));
    }

    private static void operator(StringBuilder yaml,String name,String permissions,Collection<String> resources) {
        yaml.append("        ").append(name).append(": {permissions: ").append(scopes(permissions))
                .append(", resources: ['").append(String.join("','",resources)).append("']}\n");
    }

    private static String scopes(String grants) { return "['"+grants.replace(" ","','")+"']"; }
}
