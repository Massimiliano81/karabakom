// SPDX-License-Identifier: Apache-2.0
import com.nimbusds.jose.jwk.JWKSet;
import java.nio.file.*;
import java.util.*;
import org.karabakom.discovery.DiscoveryService;
import org.karabakom.persistence.*;
import org.karabakom.registry.*;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Keep synthetic query saturation separate from the durable offering counts. */
public final class PackagedDiscoveryBounds {
    private static final String CAPABILITY = "urn:fixture:work:OrchestrateInternalWork";

    private static PublishedDescription projected(Tdb2KnowledgeStore store,int tuples,boolean delay) {
        return new PublishedDescription() {
            public void prepareDiscoveryReasoning() { store.prepareDiscoveryReasoning(); }
            public org.karabakom.engine.explorer.SemanticMatchResult compareOutputClasses(String a,String b,long end) {
                return store.compareOutputClasses(a,b,end);
            }
            public Description describe(Set<String> subjects,int maximum,long end) {
                var view = store.describe(subjects,maximum,end);
                if (subjects.isEmpty()) return view;
                var model = view.model();
                var role = model.createProperty("https://karabakom.org/karabakom/ontology/asset/hasProviderRole");
                var roles = model.listObjectsOfProperty(role).toList();
                if (roles.size()!=1) throw new AssertionError("Expected a single granted Native role");
                // Each additional asset creates a distinct join but has no consumer grant.
                for (int i=1;i<tuples;i++)
                    model.createResource("urn:fixture:extra:"+i).addProperty(role,roles.getFirst());
                if (delay) {
                    while (System.nanoTime()<end)
                        java.util.concurrent.locks.LockSupport.parkNanos(Math.max(1,end-System.nanoTime()));
                }
                return view;
            }
        };
    }

    private static void measure(String label,ProviderReadBudget budget,int rows) {
        if (budget.expired() || rows<1 || rows>16) throw new AssertionError(label+" rows="+rows);
        System.out.println("F2 PROJECTION "+label+" rows="+rows+" work="+budget.examined());
    }

    public static void main(String[] args) throws Exception {
        var dir = Path.of(args[0]);
        var install = new Installation(dir);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        try (var store = Tdb2KnowledgeStore.openOwned(install)) {
            while (!store.backfillJournalEffects(256)) { /* complete startup indexing */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            org.karabakom.registration.HumanAuthorizationBinding.bind(security,store);
            var owners = install.registrationAssignments();
            var registry = SemanticRegistry.fromStorage(security,store,owners);
            if ("industrial".equals(args[1])) {
                var reviewer = security.authenticate(D40IndustrialFixture.reviewerToken(key),UUID.randomUUID());
                var reader = new ProviderRegistry(store,registry,security,owners,null);
                var name = "maintenance-management-api";
                var head = store.current().id();
                var budget = new ProviderReadBudget();
                var summary = reader.summary(reviewer,name,false,UUID.randomUUID(),budget);
                measure("summary",budget,summary.providers().size());
                var provider = summary.providers().get(name);
                if (provider.contracts().size()!=2 || !provider.history().isEmpty()
                        || provider.contracts().stream().anyMatch(c -> !"2.1.0".equals(c.sourceRevision())))
                    throw new AssertionError("Unexpected baseline contracts");
                budget = new ProviderReadBudget();
                var capabilities = reader.lightCapabilityPage(reviewer,name,null,16,head,UUID.randomUUID(),budget);
                measure("capabilities",budget,capabilities.items().size());
                budget = new ProviderReadBudget();
                var history = reader.lightHistoryPage(reviewer,name,null,16,head,UUID.randomUUID(),budget);
                measure("history",budget,history.items().size());
                if (capabilities.items().size()!=2 || history.items().size()!=2 || history.next()!=null
                        || capabilities.next()!=null) throw new AssertionError("Expected two published operations");
                budget = new ProviderReadBudget();
                var event = history.items().getFirst().eventId();
                reader.lightHistoryDetail(reviewer,name,event,head,UUID.randomUUID(),budget);
                measure("history-detail",budget,1);
                return;
            }
            var actor = security.authenticate(RegistrationCheck.token(key,"restricted","restricted",
                    "discovery:read"),UUID.randomUUID());
            var policy = install.discoveryPolicy().orElseThrow();
            if (policy.candidates()!=256 || policy.results()!=32 || policy.deadlineMillis()!=2000)
                throw new AssertionError("Unexpected discovery policy");
            var request = new DiscoveryService.Request(store.current().metadata().composition(),
                    CAPABILITY,32,List.of(),List.of(),Set.of(),true,null);
            try (var runtime = new RuntimeRegistry(store,security,owners,install.runtimePolicy().orElseThrow(),registry)) {
                if ("page".equals(args[1])) {
                    var all = security.authenticate(RegistrationCheck.token(key,"search","search",
                            "discovery:read"),UUID.randomUUID());
                    var service = new DiscoveryService(store,security,runtime,owners,policy,registry);
                    var page = service.search(all,request,UUID.randomUUID());
                    int bytes = new com.google.gson.Gson().toJson(page).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
                    if (!page.truncated() || page.conditional().size()!=32 || bytes<=policy.explanationBytes()
                            || page.conditional().stream().map(DiscoveryService.Candidate::offering).distinct().count()!=32)
                        throw new AssertionError("Expected 32 distinct rows over the response budget");
                    try {
                        new DiscoveryService.Request(request.composition(),CAPABILITY,33);
                        throw new AssertionError("33 results accepted");
                    } catch (IllegalArgumentException expected) {
                        if (!"DISCOVERY_LIMIT".equals(expected.getMessage())) throw expected;
                    }
                    var reviewer = security.authenticate(D40IndustrialFixture.reviewerToken(key),UUID.randomUUID());
                    var reader = new ProviderRegistry(store,registry,security,owners,null);
                    var head = page.snapshot();
                    ProviderRegistry.LightCapabilityCursor cursor = null;
                    var ids = new HashSet<String>();
                    do {
                        var budget = new ProviderReadBudget();
                        var part = reader.lightCapabilityPage(reviewer,"api",cursor,8,head,UUID.randomUUID(),budget);
                        measure("scaled-capabilities",budget,part.items().size());
                        for (var item : part.items())
                            if (!ids.add(item.offeringRevisionIri())) throw new AssertionError("Repeated revision");
                        cursor = part.next();
                    } while (cursor!=null);
                    if (ids.size()!=11) throw new AssertionError("Expected 11 OpenAPI revisions, got "+ids.size());
                    var events = new HashSet<UUID>();
                    String after = null;
                    do {
                        var budget = new ProviderReadBudget();
                        var part = reader.lightHistoryPage(reviewer,"api",after,8,head,UUID.randomUUID(),budget);
                        measure("scaled-history",budget,part.items().size());
                        for (var item : part.items())
                            if (!events.add(item.eventId())) throw new AssertionError("Repeated history");
                        after = part.next();
                    } while (after!=null);
                    if (events.size()!=ids.size()) throw new AssertionError("History count "+events.size());
                    System.out.println("F2 PAGE rows=32 bytes="+bytes+" limit="+policy.explanationBytes());
                    return;
                }
                for (int size : List.of(1,256,257,0)) {
                    var service = new DiscoveryService(projected(store,size,size==0),security,runtime,owners,policy,registry);
                    long start = System.nanoTime();
                    try {
                        var result = service.search(actor,request,UUID.randomUUID());
                        if (size==0 || size>256 || result.conditional().size()!=1 || result.truncated()
                                || !"native".equals(result.conditional().getFirst().provider()))
                            throw new AssertionError("Unexpected result at "+size);
                        System.out.println("F2 JOIN tuples="+size+" visible=1");
                    } catch (IllegalStateException failure) {
                        var expected = size==0 ? "DISCOVERY_TIMEOUT" : size==257 ? "DISCOVERY_LIMIT" : "";
                        if (!expected.equals(failure.getMessage())) throw failure;
                        System.out.println("F2 REJECT "+expected+" ms="+(System.nanoTime()-start)/1_000_000);
                    }
                }
            }
        }
    }
}
