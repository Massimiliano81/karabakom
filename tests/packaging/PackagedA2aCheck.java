// SPDX-License-Identifier: Apache-2.0
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.net.*;
import java.net.http.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import com.google.gson.*;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.karabakom.integration.*;
import org.karabakom.registry.*;
import org.karabakom.registration.RegistrationService;
import org.karabakom.persistence.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.discovery.DiscoveryService;

/** Packaged A2A admission and reopened human-confirmation checkpoint. */
public class PackagedA2aCheck {
    private static final String SOURCE = "urn:fixture:a2a:source";
    private static final String CAPABILITY = "urn:fixture:work:OrchestrateInternalWork";
    private static final String OUTPUT = "urn:fixture:work:WorkReceipt";
    private static final String INPUT = "https://karabakom.org/karabakom/ontology/capability/minimumCardinality";
    private static final UUID SOURCE_ID = UUID.nameUUIDFromBytes("a2a-startup-source".getBytes(StandardCharsets.UTF_8));
    private static final ContractSource CONTRACT_SOURCE = new ContractSource(SOURCE_ID,"https://agent.example/a2a",
            new IntegrationAdapter.Format("a2a","application/json","1.0.1"),
            new IntegrationAdapter.Identity("a2a","1"));
    private static final String DOCUMENT = """
            {"name":"Agent","description":"Coordinate governed work","version":"7","capabilities":{},
            "securitySchemes":{"bearer":{"type":"http","scheme":"bearer"}},
            "securityRequirements":[{"schemes":{"bearer":{"list":[]}}}],
            "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"JSONRPC","protocolVersion":"1.0"}],
            "defaultInputModes":["application/json"],"defaultOutputModes":["application/json"],
            "skills":[{"id":"OrchestrateInternalWork","name":"Orchestrate internal work",
            "description":"Coordinate a governed internal work sequence.","tags":[]}]}
            """;
    private static final String SUPPLEMENT = """
            {"skillId":"OrchestrateInternalWork","schemaDialect":"json-schema-2020-12",
            "inputSchema":{"type":"object","properties":{"minimumCardinality":{"type":"integer",
            "title":"minimum cardinality","description":"Specifies the least number of occurrences of this slot in a conforming exchange."}},
            "required":["minimumCardinality"],"additionalProperties":false},
            "outputSchema":{"type":"object","properties":{"workReceipt":{"type":"object",
            "title":"work receipt","description":"Recorded completion of governed internal work.",
            "additionalProperties":false}},"required":["workReceipt"],"additionalProperties":false}}
            """;

    private static String addResources(String yaml, String operator, Collection<String> additions) {
        String marker = "        " + operator + ": {";
        int start = yaml.indexOf(marker);
        if (start < 0) throw new IllegalStateException("Missing authority " + operator);
        int end = yaml.indexOf('\n',start);
        String line = yaml.substring(start,end);
        int left = line.indexOf('[',line.indexOf("resources:"));
        int right = line.indexOf(']',left);
        var resources = new TreeSet<String>();
        for (var entry : new Gson().fromJson(line.substring(left,right+1),String[].class)) resources.add(entry);
        resources.addAll(additions);
        return yaml.substring(0,start) + line.substring(0,left) + new Gson().toJson(resources)
                + line.substring(right+1) + yaml.substring(end);
    }

    private static String human(RSAKey key) throws Exception {
        var now = Instant.now();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("at+jwt")).keyID(key.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines")
                        .audience("karabakom").subject("independent-reviewer")
                        .claim("client_id","reviewer").claim("azp","reviewer")
                        .claim("gty","authorization_code")
                        .claim("scope","registry:read registry:approve")
                        .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static void requireTarget(JsonArray targets, String category, String canonical,
            List<String> selector) {
        if (targets.asList().stream().noneMatch(entry -> {
            var target = entry.getAsJsonObject();
            return category.equals(target.get("category").getAsString())
                    && canonical.equals(target.get("canonical").getAsString())
                    && selector.equals(target.getAsJsonArray("selector").asList().stream()
                            .map(JsonElement::getAsString).toList());
        })) throw new AssertionError("Missing exact A2A target "+category+" "+selector+": "+targets);
    }

    public static void main(String[] args) throws Exception {
        String stage = args[0];
        Path dir = Path.of(args[1]);
        if (stage.equals("prepare-source")) {
            Files.writeString(dir.resolve("a2a.json"),DOCUMENT);
            Files.writeString(dir.resolve("a2a-supplement.json"),SUPPLEMENT);
            Files.writeString(dir.resolve("a2a-source.json"),new Gson().toJson(CONTRACT_SOURCE));
            return;
        }
        if (stage.equals("prepare")) {
            PackagedNativeCheck.main(new String[]{"prepare",dir.toString()});
            String sourceJson = new Gson().toJson(CONTRACT_SOURCE);
            String pin = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(sourceJson.getBytes(StandardCharsets.UTF_8)));
            String yaml = Files.readString(dir.resolve("karabakom.yaml"));
            yaml = yaml.replace("        native: {principal:",
                    "        a2a: {principal: a2a-client, enabled: true, permissions: ['registration:submit','registration:read','integration:write','integration:read'], allowed-resource-namespaces: ['urn:fixture:a2a:']}\n"
                    + "        native: {principal:");
            yaml = yaml.replace("  registration:\n    version: 1\n    assignments:\n",
                    "  registration:\n    version: 1\n    import-sources: {'"+SOURCE+"': '"+SOURCE_ID+"'}\n"
                    + "    import-configurations: {'"+SOURCE_ID+"': '"+pin+"'}\n"
                    + "    assignments:\n      '"+SOURCE+"': a2a\n");
            for (String operator : List.of("application-assessor","application-publisher","reviewer","search"))
                yaml = addResources(yaml,operator,List.of(SOURCE));
            Files.writeString(dir.resolve("karabakom.yaml"),yaml);
            var key = new RSAKeyGenerator(2048).keyID("a2a-packaged").algorithm(JWSAlgorithm.RS256)
                    .keyUse(KeyUse.SIGNATURE).generate();
            Files.writeString(dir.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
            Files.writeString(dir.resolve("reviewer-key.json"),new JWKSet(key).toString(false));
            Files.writeString(dir.resolve("a2a.json"),DOCUMENT);
            Files.writeString(dir.resolve("a2a-supplement.json"),SUPPLEMENT);
            Files.writeString(dir.resolve("a2a-source.json"),sourceJson);
            System.out.println("A2A catalog, source and authorities prepared");
            return;
        }
        if (stage.equals("submit") || stage.equals("acquire")) {
            int port;
            try (var socket = new java.net.ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
                port = socket.getLocalPort();
            }
            var server = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                    "-Xmx3g","-cp",System.getProperty("java.class.path"),"RegistrationCheck","--serve",
                    dir.toString(),Integer.toString(port),"https")
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
            try {
                System.setProperty("javax.net.ssl.trustStore",System.getenv("A2A_TRUST_STORE"));
                System.setProperty("javax.net.ssl.trustStorePassword",Files.readString(
                        Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
                var client = HttpClient.newHttpClient();
                var base = URI.create("https://127.0.0.1:"+port);
                boolean ready = false;
                for (int attempt=0;attempt<1200 && server.isAlive();attempt++) {
                    try {
                        var response = client.send(HttpRequest.newBuilder(base.resolve("/api/v1/registration-context"))
                                .GET().build(),HttpResponse.BodyHandlers.discarding());
                        if (response.statusCode()==401) { ready=true; break; }
                    } catch (java.io.IOException starting) { Thread.sleep(100); }
                }
                if (!ready) throw new AssertionError("Packaged Server unavailable");
                var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
                var provider = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                        "-Djavax.net.ssl.trustStore="+System.getenv("A2A_TRUST_STORE"),
                        "-Djavax.net.ssl.trustStorePassword="+Files.readString(
                                Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))),
                        "-cp",System.getenv("A2A_PROVIDER_CP"),"PackagedA2aProvider",
                        base.resolve("/api/v1/registrations/a2a" + (stage.equals("acquire") ? "/acquire" : "")).toString(),
                        dir.resolve("a2a-source.json").toString(),dir.resolve("a2a.json").toString(),
                        dir.resolve("a2a-supplement.json").toString(), stage)
                        .redirectError(ProcessBuilder.Redirect.INHERIT)
                        .redirectOutput(ProcessBuilder.Redirect.INHERIT);
                provider.environment().put("A2A_PROVIDER_TOKEN",RegistrationCheck.token(key,"a2a-client","a2a",
                        "registration:submit registration:read integration:write integration:read"));
                if (provider.start().waitFor()!=0) throw new AssertionError("A2A provider submission failed");
            } finally {
                server.destroy();
                if (!server.waitFor(15,java.util.concurrent.TimeUnit.SECONDS)) server.destroyForcibly();
            }
            return;
        }
        if (stage.equals("refresh")) {
            var registration = UUID.fromString(Files.readString(dir.resolve("registration-id")));
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            try (var service = RegistrationService.open(dir)) {
                var provider = service.authenticate(RegistrationCheck.token(key,"a2a-client","a2a",
                        "registration:submit registration:read integration:write integration:read"),UUID.randomUUID());
                var registry = service.attach(SemanticRegistry::new);
                String state = registry.qualifyTechnical(provider,registration,UUID.randomUUID());
                if (!"PENDING_CONFIRMATION".equals(state)) throw new AssertionError("A2A refreshed " + state);
            }
            System.out.println("A2A refreshed qualification under publication grants");
            return;
        }
        var installation = new Installation(dir);
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            var journal = (RegistryJournal)store;
            var registrations = journal.list(Optional.empty(),envelope -> true);
            if (registrations.size()!=1) throw new AssertionError("Expected one A2A registration: "+registrations);
            UUID registration = registrations.getFirst();
            var qualification = journal.qualification(registration).orElseThrow();
            if (!"PENDING_CONFIRMATION".equals(qualification.state()))
                throw new AssertionError("A2A qualification " + qualification.state() + " " + qualification.evidence());
            JsonObject evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            var targets = evidence.getAsJsonObject("identity").getAsJsonArray("targets");
            if (targets.size()!=3) throw new AssertionError("A2A target count: " + targets);
            var operation = targets.asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(target -> "CAPABILITY".equals(target.get("category").getAsString()))
                    .map(target -> target.getAsJsonArray("selector").get(1).getAsString())
                    .findFirst().orElseThrow();
            if (!operation.matches("skill-[0-9a-f]{64}"))
                throw new AssertionError("Unexpected A2A skill identity: " + operation);
            requireTarget(targets,"CAPABILITY",CAPABILITY,List.of("operations",operation));
            requireTarget(targets,"PARAMETER",INPUT,List.of("operations",operation,
                    "inputSchema","properties","minimumCardinality"));
            requireTarget(targets,"OUTPUT",OUTPUT,List.of("operations",operation,
                    "outputSchema","properties","workReceipt"));
            System.out.println("A2A ASSOCIATIONS " + targets);
            var security = ResourceServer.open(dir.resolve("karabakom.yaml"));
            var registry = SemanticRegistry.fromStorage(security,store,installation.registrationAssignments());
            var key = JWKSet.parse(Files.readString(dir.resolve("reviewer-key.json"))).getKeys().getFirst().toRSAKey();
            var search = security.authenticate(RegistrationCheck.token(key,"search","search",
                    "discovery:read describe:read"),UUID.randomUUID());
            try (var runtime = new RuntimeRegistry(store,security,installation.registrationAssignments(),
                    new org.karabakom.setup.RuntimePolicy(true,90,30,16,16,8,8,64,4096,10,60))) {
                var discovery = new DiscoveryService(store,security,runtime,installation.registrationAssignments(),
                        installation.discoveryPolicy().orElseThrow(),registry);
                var request = new DiscoveryService.Request(store.current().metadata().composition(),
                        CAPABILITY,16,List.of(),List.of(),Set.of(),true,null);
                if (stage.equals("pending")) {
                    if (!discovery.search(search,request,UUID.randomUUID()).conditional().isEmpty())
                        throw new AssertionError("Pending A2A offering is discoverable");
                    String triples = evidence.getAsJsonObject("publication").get("triples").getAsString();
                    var generated = new TreeSet<String>();
                    triples.lines().filter(line -> line.startsWith("<"))
                            .forEach(line -> generated.add(line.substring(1,line.indexOf('>'))));
                    String yaml = Files.readString(dir.resolve("karabakom.yaml"));
                    for (String operator : List.of("application-publisher","reviewer","search"))
                        yaml = addResources(yaml,operator,generated);
                    Files.writeString(dir.resolve("karabakom.yaml"),yaml);
                    Files.writeString(dir.resolve("registration-id"),registration.toString());
                    System.out.println("A2A durable PENDING_CONFIRMATION registration="+registration
                            +" qualification="+qualification.id()+" digest="+evidence.get("digest").getAsString());
                    return;
                }
                if (!discovery.search(search,request,UUID.randomUUID()).conditional().isEmpty())
                    throw new AssertionError("Refreshed pending A2A offering is discoverable");
                System.out.println("A2A confirm qualification="+qualification.id()
                        +" digest="+evidence.get("digest").getAsString());
                var reviewer = security.authenticate(human(key),UUID.randomUUID());
                var result = (RegistryJournal.Decision)registry.confirmNative(reviewer,registration,
                        qualification.id(),evidence.get("digest").getAsString(),UUID.randomUUID());
                if (!"PUBLISHED".equals(result.state())) throw new AssertionError("A2A not published: " + result);
                var published = discovery.search(search,request,UUID.randomUUID()).conditional().stream()
                        .filter(c -> c.capability().equals(CAPABILITY) && c.offering().startsWith(SOURCE+":published:"))
                        .findFirst().orElseThrow();
                if (!published.offering().equals(discovery.describe(search,DiscoveryService.Kind.OFFERING,
                        published.offering(),UUID.randomUUID()).iri()))
                    throw new AssertionError("A2A Describe missing offering");
                System.out.println("A2A PUBLISHED and DISCOVERED registration="+registration
                        +" receipt="+result.id()+" offering="+published.offering());
            }
        }
    }
}

