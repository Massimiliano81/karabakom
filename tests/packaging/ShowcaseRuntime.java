// SPDX-License-Identifier: Apache-2.0
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import com.google.gson.Gson;
import com.nimbusds.jose.jwk.JWKSet;
import org.karabakom.discovery.DiscoveryService;
import org.karabakom.persistence.HumanUser;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.HumanAuthorizationBinding;
import org.karabakom.registration.ServerApplication;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Read the published revisions in the disposable showcase before switching to Studio SSO. */
public final class ShowcaseRuntime {
    private static final List<String> PROVIDERS = List.of("industrial-asset-service",
            "equipment-diagnostics","maintenance-planning-agent","maintenance-management-api");

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
        var installation = new Installation(dir);
        boolean studio = args.length == 3 && args[2].equals("studio");
        if (studio) installation.apply();
        String subject = UUID.randomUUID().toString();
        var pins = new TreeMap<String,List<Map<String,String>>>();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            while (!store.backfillJournalEffects(256)) { /* bounded startup batches */ }
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            HumanAuthorizationBinding.bind(security,store);
            if (studio) {
                var now = java.time.Instant.now();
                var user = store.registerHuman(RegistrationCheck.ISSUER,subject,null,null,now);
                var resources = installation.registrationAssignments().keySet();
                store.updateHuman(new HumanUser(user.id(),user.issuer(),subject,null,null,false,
                        Set.of("REGISTRY_OPERATOR","SEMANTIC_CONSUMER"),Set.of(),Set.of(),Set.of(),
                        Map.of(),false,null,null,Set.of(),now,now,now,"studio-check",1,
                        new HumanUser.ManagedJurisdiction(Set.of(),resources,Map.of(),false,null,null,Set.of())),0);
            } else {
                var consumer = security.authenticate(RegistrationCheck.token(key,"search","search",
                        "discovery:read describe:read"),UUID.randomUUID());
                var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
                var composition = store.current().metadata().composition();
                var catalog = com.google.gson.JsonParser.parseString(Files.readString(
                        Path.of("demo/manufacturing/catalog.json"))).getAsJsonObject();
                try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                        installation.runtimePolicy().orElseThrow(),registry)) {
                    var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                            installation.discoveryPolicy().orElseThrow(),registry);
                    for (var entry : catalog.getAsJsonArray("concepts")) {
                        var term = entry.getAsJsonObject();
                        if (!"CAPABILITY".equals(term.get("kind").getAsString())) continue;
                        String iri = "urn:fixture:work:"+term.get("local").getAsString();
                        var page = discovery.search(consumer,new DiscoveryService.Request(composition,iri,
                                16,List.of(),List.of(),Set.of(),true,null),UUID.randomUUID());
                        var matches = new ArrayList<>(page.compatible());
                        matches.addAll(page.conditional());
                        if (matches.size()!=1) throw new AssertionError("Expected one catalog match for "+iri);
                        var match = matches.getFirst();
                        if (!iri.equals(match.capability()) || match.binding()==null || !"NO_ACTIVE_INSTANCE".equals(match.availability()))
                            throw new AssertionError("Expected an exact offline offering and binding for "+iri);
                        pins.computeIfAbsent(match.provider(),k -> new ArrayList<>()).add(Map.of(
                                "asset",match.asset(),"offering",match.offering(),"capability",iri,"binding",match.binding()));
                    }
                }
                Files.writeString(dir.getParent().resolve("showcase-pins.json"),new Gson().toJson(
                        Map.of("composition",store.current().metadata().composition(),"providers",pins,
                                "discoveryResources",new TreeSet<>(installation.registrationAssignments().keySet()))));
            }
        }

        if (!"127.0.0.1".equals(System.getenv("KARABAKOM_TLS_BIND")))
            throw new IllegalStateException("Showcase check requires loopback TLS");
        int port;
        try (var socket = new java.net.ServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1"))) {
            port = socket.getLocalPort();
        }
        ServerApplication.start(new String[]{dir.toString(),Integer.toString(port),"https"},
                ServerApplication.Profile.DISCOVERY);
        int status = 1;
        try {
            var tokens = new TreeMap<String,String>();
            for (String id : PROVIDERS)
                tokens.put(id,RegistrationCheck.token(key,id+"-client",id,
                        "runtime:register runtime:heartbeat runtime:deregister"));
            if (studio) tokens.put("studio",D40IndustrialFixture.studioToken(key,"karabakom-studio-web",subject,
                    "openid registry:read discovery:read concepts:read statistics:read"));
            else tokens.put("search",RegistrationCheck.token(key,"search","search","discovery:read describe:read"));
            // Only the disposable check receives these short-lived tokens through a private pipe.
            var child = new ProcessBuilder(args[1],"-B","tests/studio_demo/check_runtime.py",
                    dir.getParent().toString(),"https://127.0.0.1:"+port)
                    .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            try {
                try (var input = child.outputWriter()) { new Gson().toJson(tokens,input); }
                if (!child.waitFor(150,java.util.concurrent.TimeUnit.SECONDS))
                    throw new IllegalStateException("Showcase runtime check timed out");
                status = child.exitValue();
            } finally { if (child.isAlive()) child.destroyForcibly(); }
        } catch (Exception failure) {
            failure.printStackTrace();
        }
        // The packaged server owns non-daemon threads and closes via its shutdown hook.
        System.exit(status);
    }
}
