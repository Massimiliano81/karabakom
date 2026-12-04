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
    @TempDir Path directory;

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
        String composition = oracle.get("composition").getAsString();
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
            assertEquals(initial,store.current().id());
            validated = (RegistryJournal.Decision)registry.execute(reviewer,Operation.VALIDATE,registration,null,correlation);
            assertEquals("VALIDATED",validated.state());
            assertThrows(SecurityException.class, () -> registry.execute(owner,Operation.APPROVE,registration,validated.plan(),correlation));
            assertThrows(NoSuchElementException.class, () -> registry.execute(publisher,Operation.PUBLISH,registration,validated.plan(),correlation));
            registry.execute(reviewer,Operation.APPROVE,registration,validated.plan(),correlation);
            var limited = WorkspaceTest.actor(auth,key,"no-binding","registry:publish");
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
                String composition = oracle.get("composition").getAsString();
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
                    ImportPublication.attach(service,assignments,List.of(adapter));
                    var registry = service.attach(SemanticRegistry::new);
                    var publisher = WorkspaceTest.actor(auth,key,"publisher",PUBLISH);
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
