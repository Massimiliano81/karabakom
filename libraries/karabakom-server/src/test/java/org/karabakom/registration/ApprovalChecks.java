// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.lang.reflect.InvocationTargetException;
import java.net.*;
import java.net.http.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.karabakom.persistence.*;
import org.karabakom.registry.*;
import org.karabakom.security.ResourceServer;
import static org.junit.jupiter.api.Assertions.*;

/** Exercise the real writer and HTTP handler over one disposable mixed receipt. */
public final class ApprovalChecks {
    private ApprovalChecks() {}

    public record Outcome(RegistryJournal.Confirmation winner, RegistryJournal.Decision publication,
            UUID blocked, UUID untouched) {
        public void verifyReopened(RegistryJournal journal) {
            assertFalse(journal.approvalPolicy().automaticApprovals());
            var id = winner.registration();
            assertEquals(winner,journal.confirmation(id).orElseThrow());
            var history = journal.inspect(id);
            assertEquals(publication,history.latest().orElseThrow());
            var confirmations = history.recent().stream().filter(d -> d.state().equals("CONFIRMED")).toList();
            assertEquals(1,confirmations.size());
            assertEquals(winner.reviewerIssuer()+" "+winner.reviewerClient()+" "+winner.reviewerSubject(),
                    confirmations.getFirst().actor());
            assertEquals(1,history.recent().stream().filter(d -> d.state().equals("PUBLISHED")).count());
            assertEquals("CONFIRMED",journal.latest(blocked).orElseThrow().state());
            assertTrue(journal.inspect(blocked).recent().stream().noneMatch(d -> d.state().equals("PUBLISHED")));
            assertTrue(journal.confirmation(untouched).isEmpty());
            assertTrue(journal.latest(untouched).isEmpty());
        }
    }

    public static Outcome run(RegistrationService service, ResourceServer.Principal provider, UUID receipt,
            EnterpriseSemanticCatalog.Definition concept, String edition, String incompatible, String otherEdition,
            String web, String desktop, String temporary, String second, String steward) throws Exception {
        var ref = new AtomicReference<Tdb2KnowledgeStore>();
        var registry = (SemanticRegistry)service.attach((RegistrationService.ManagementFactory)(security,storage,owners) -> {
            ref.set((Tdb2KnowledgeStore)storage);
            return SemanticRegistry.fromStorage(security,storage,owners);
        });
        var store = ref.get();
        var before = registry.approvalPolicy();
        assertTrue(before.automaticApprovals());
        var atWrite = intercept(service,"recordOfferings",() -> {
            var off = registry.configureApprovals(before.revision(),false,UUID.randomUUID(),() -> {});
            registry.configureApprovals(off.revision(),true,UUID.randomUUID(),() -> {});
        });
        assertEquals("OFFERING_RESULTS",atWrite.qualifyTechnical(provider,receipt,UUID.randomUUID()));
        var current = registry.approvalPolicy();
        assertNotEquals(before.revision(),current.revision());
        var tasks = store.automaticTasks(8);
        assertEquals(4,tasks.size());
        assertTrue(tasks.stream().allMatch(task -> task.revision().equals(current.revision())));
        var worker = intercept(service,"confirmDecision",() ->
                registry.configureApprovals(current.revision(),false,UUID.randomUUID(),() -> {}));
        assertEquals(0,worker.processApprovals(1));
        assertFalse(registry.approvalPolicy().automaticApprovals());
        for (var task : tasks) {
            assertTrue(store.confirmation(task.registration()).isEmpty());
            assertTrue(store.latest(task.registration()).isEmpty());
        }

        var candidate = tasks.get(0).registration();
        var reviewer = service.authenticate(second,UUID.randomUUID());
        var denied = intercept(service,"confirmDecision",() -> revoke(store,reviewer));
        assertThrows(SecurityException.class,() -> confirm(denied,store,reviewer,candidate));
        assertTrue(store.confirmation(candidate).isEmpty());
        assertTrue(store.latest(candidate).isEmpty());
        assertTrue(store.inspect(candidate).recent().isEmpty());
        compete(service,store,candidate,web,desktop);

        var outcome = new Outcome(store.confirmation(candidate).orElseThrow(),store.latest(candidate).orElseThrow(),
                tasks.get(1).registration(),tasks.get(2).registration());
        var publication = outcome.blocked();
        var actor = service.authenticate(temporary,UUID.randomUUID());
        var blocked = intercept(service,"publishConfirmedNative",() -> revoke(store,actor));
        assertThrows(SecurityException.class,() -> confirm(blocked,store,actor,publication));
        assertTrue(store.confirmation(publication).isPresent());
        assertEquals("CONFIRMED",store.latest(publication).orElseThrow().state());
        var page = service.offerings(provider,receipt,null,0,UUID.randomUUID());
        checkSearch(service,registry,store,page,concept,edition,incompatible,otherEdition,web,desktop,steward);
        return outcome;
    }

    // Pause just before the real transaction. Only the first invocation performs the change.
    private static SemanticRegistry intercept(RegistrationService service,String point,Runnable action) {
        return intercept(service,point,action,Boundary.ENTRY);
    }

    private enum Boundary { ENTRY, TRANSACTION, RESPONSE }
    public static final class InterruptedWrite extends RuntimeException {}

    public static SemanticRegistry interrupt(RegistrationService service,String point,boolean committed) {
        return intercept(service,point,() -> { throw new InterruptedWrite(); },
                committed ? Boundary.RESPONSE : Boundary.TRANSACTION);
    }

    private static SemanticRegistry intercept(RegistrationService service,String point,Runnable action,Boundary boundary) {
        var first = new AtomicBoolean(true);
        return (SemanticRegistry)service.attach((RegistrationService.ManagementFactory)(security,storage,owners) -> {
            var store = (Tdb2KnowledgeStore)storage;
            var journal = (RegistryJournal)java.lang.reflect.Proxy.newProxyInstance(RegistryJournal.class.getClassLoader(),
                    new Class<?>[]{RegistryJournal.class},(proxy,method,args) -> {
                        boolean hit = point.equals(method.getName()) && first.compareAndSet(true,false);
                        if (hit && boundary == Boundary.ENTRY) action.run();
                        if (hit && boundary == Boundary.TRANSACTION) {
                            // Fail after the real authorization check inside the writer transaction.
                            var authorize = (Runnable)args[args.length-1];
                            args[args.length-1] = (Runnable)() -> { authorize.run(); action.run(); };
                        }
                        try {
                            var result = method.invoke(store,args);
                            if (hit && boundary == Boundary.RESPONSE) action.run();
                            return result;
                        }
                        catch (InvocationTargetException wrapped) { throw wrapped.getCause(); }
                    });
            return new SemanticRegistry(security,store,store,journal,store,store,owners);
        });
    }

    private static void revoke(Tdb2KnowledgeStore store,ResourceServer.Principal actor) {
        var user = store.humanUser(actor.issuer(),actor.subject()).orElseThrow();
        var resources = new HashSet<>(user.registryResources());
        assertTrue(resources.remove(EnterpriseSemanticCatalog.namespaceGrant("urn:fixture:work:")));
        store.updateHuman(new HumanUser(user.id(),user.issuer(),user.subject(),null,null,false,
                user.roles(),user.directPermissions(),resources,user.discoveryResources(),user.reviewRevisions(),
                user.allowUnavailable(),null,null,user.mappingReviewRevisions(),user.registeredAt(),user.lastLoginAt(),
                Instant.now(),"fixture",user.version()+1,user.managed()),user.version());
    }

    private static RegistryJournal.Decision confirm(SemanticRegistry registry, RegistryJournal store,
            ResourceServer.Principal reviewer, UUID id) {
        var q = store.qualification(id).orElseThrow();
        var digest = JsonParser.parseString(q.evidence()).getAsJsonObject().get("digest").getAsString();
        return (RegistryJournal.Decision)registry.confirmNative(reviewer,id,q.id(),digest,UUID.randomUUID());
    }

    private static void compete(RegistrationService service,RegistryJournal store,UUID id,String... tokens) throws Exception {
        var barrier = new CyclicBarrier(2);
        var winners = new ArrayList<String>();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var calls = new ArrayList<Future<String>>();
            for (var token : tokens) {
                var actor = service.authenticate(token,UUID.randomUUID());
                var registry = intercept(service,"confirmDecision",() -> {
                    try { barrier.await(20,TimeUnit.SECONDS); }
                    catch (Exception failure) { throw new AssertionError(failure); }
                });
                calls.add(pool.submit(() -> {
                    try {
                        assertEquals("PUBLISHED",confirm(registry,store,actor,id).state());
                        return actor.subject();
                    } catch (IllegalStateException conflict) {
                        assertEquals("CONFIRMATION_CONFLICT",conflict.getMessage());
                        return null;
                    }
                }));
            }
            for (var call : calls) {
                var winner = call.get(40,TimeUnit.SECONDS);
                if (winner != null) winners.add(winner);
            }
        }
        var decision = store.confirmation(id).orElseThrow();
        assertEquals(List.of(decision.reviewerSubject()),winners);
        assertEquals("HUMAN",decision.audit().mode());
        var latest = store.latest(id).orElseThrow();
        assertTrue(store.activePredecessor(id,latest.id()));
    }

    private static void checkSearch(RegistrationService service,SemanticRegistry registry,Tdb2KnowledgeStore store,
            RegistryJournal.OfferingPage page,EnterpriseSemanticCatalog.Definition concept,String edition,
            String incompatible,String otherEdition,String web,String desktop,String steward) throws Exception {
        var item = page.items().stream().filter(i -> "UNRESOLVED_SEMANTIC_TARGET".equals(i.reason()))
                .findFirst().orElseThrow();
        var fields = new HashMap<>(Map.of("action","TARGETS","generation",page.generation().toString(),
                "offset","0","offering",item.offeringId(),"revision",item.revisionId(),"assessment",item.assessmentId()));
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),8);
        try (var client = HttpClient.newHttpClient()) {
            server.createContext("/",new RegistrationHttp(service,registry,null)::handle);
            server.start();
            var uri = URI.create("http://127.0.0.1:"+server.getAddress().getPort()
                    +"/api/v1/registry/registrations/"+page.registrationId()+"/triage");
            var targets = send(client,uri,web,fields,200).getAsJsonArray("targets");
            fields.put("selector",targets.get(0).getAsJsonObject().get("selector").getAsString());
            fields.put("action","SEARCH");
            fields.put("query","work");
            for (String token : List.of(web,desktop)) {
                var found = send(client,uri,token,fields,200).getAsJsonArray("items");
                assertEquals(1,found.size());
                assertEquals(concept.iri(),found.get(0).getAsJsonObject().get("concept").getAsString());
                assertEquals(edition,found.get(0).getAsJsonObject().get("edition").getAsString());
            }
            var save = new HashMap<>(fields);
            save.remove("query");
            save.putAll(Map.of("action","SET_OVERRIDE","version","NONE","reason","Reviewed fixture",
                    "concept",incompatible,"edition",otherEdition));
            send(client,uri,desktop,save,409);
            save.put("concept",concept.iri());
            save.put("edition",edition);
            revoke(store,service.authenticate(web,UUID.randomUUID()));
            assertTrue(send(client,uri,web,fields,200).getAsJsonArray("items").isEmpty());
            send(client,uri,web,save,403);
            var revised = new EnterpriseSemanticCatalog.Definition(concept.namespace(),concept.localName(),concept.kind(),
                    concept.label(),concept.description()+" Revised.",null,null);
            registry.catalog().revise(service.authenticate(steward,UUID.randomUUID()),store.current().id(),
                    edition,revised,UUID.randomUUID());
            send(client,uri,desktop,save,409);
            var latest = send(client,uri,desktop,fields,200).getAsJsonArray("items");
            assertEquals(1,latest.size());
            assertNotEquals(edition,latest.get(0).getAsJsonObject().get("edition").getAsString());
            assertTrue(store.corrections(Set.of(item.offeringId())).isEmpty());
            assertEquals(page.generation(),store.offeringPage(page.registrationId(),null,0).generation());
            save.put("edition",latest.get(0).getAsJsonObject().get("edition").getAsString());
            send(client,uri,desktop,save,200);
            assertEquals(1,store.corrections(Set.of(item.offeringId())).size());
            assertNotEquals(page.generation(),store.offeringPage(page.registrationId(),null,0).generation());
            send(client,uri,desktop,save,409);
        } finally { server.stop(0); }
    }

    private static com.google.gson.JsonObject send(HttpClient client,URI uri,String token,
            Map<String,String> request,int status) throws Exception {
        var response = client.send(HttpRequest.newBuilder(uri).timeout(java.time.Duration.ofSeconds(30))
                .header("Authorization","Bearer "+token).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(new Gson().toJson(request))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(status,response.statusCode(),request.get("action"));
        if (status != 200) assertFalse(response.body().contains("urn:fixture:work:"));
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
