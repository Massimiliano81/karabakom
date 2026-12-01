// SPDX-License-Identifier: Apache-2.0
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import javax.net.ssl.*;
import com.sun.net.httpserver.*;
import com.google.gson.JsonParser;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.karabakom.setup.Installation;
import org.karabakom.persistence.*;

/** Controller for synthetic packaged registration and authenticated replay. It provisions
 * exact identities, starts the listener under a separate store owner, and launches SDK
 * consumers on a provider-only classpath. SDK verification uses direct loopback TLS.
 * The legacy recovery path retains its original local-reference transport. */
class RegistrationCheck {
    static String token(RSAKey key, String client, String subject, String scopes) throws Exception {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines").audience("karabakom")
                .subject(subject).claim("client_id",client).claim("gty","client_credentials").claim("scope",scopes)
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(600))).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(key.getKeyID()).build(),claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static HttpsServer localTlsListener() throws Exception {
        var password = Files.readString(Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))).toCharArray();
        var keys = java.security.KeyStore.getInstance(new File(System.getenv("KARABAKOM_TLS_KEYSTORE")),password);
        var factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        factory.init(keys,password);
        Arrays.fill(password,'\0');
        var tls = SSLContext.getInstance("TLS");
        tls.init(factory.getKeyManagers(),null,null);
        var endpoint = HttpsServer.create(new InetSocketAddress("127.0.0.1",0),1);
        endpoint.setHttpsConfigurator(new HttpsConfigurator(tls));
        return endpoint;
    }

    /** A disposable token endpoint returns one preissued synthetic access token only to
     * the assigned machine client. Its key and listener live outside the SDK process. */
    private static HttpsServer tokenEndpoint(String client, String secret, String token) throws Exception {
        var endpoint = localTlsListener();
        String basic = "Basic "+Base64.getEncoder().encodeToString((client+":"+secret).getBytes(StandardCharsets.US_ASCII));
        endpoint.createContext("/token", exchange -> {
            try (exchange) {
                if (!basic.equals(exchange.getRequestHeaders().getFirst("Authorization")) ||
                        !"POST".equals(exchange.getRequestMethod()) ||
                        !new String(exchange.getRequestBody().readNBytes(1024),StandardCharsets.US_ASCII).equals(
                        "grant_type=client_credentials&scope=registration%3Asubmit+registration%3Aread+registration%3Acontext%3Aread")) {
                    exchange.sendResponseHeaders(401,-1);
                    return;
                }
                byte[] body = ("{\"token_type\":\"Bearer\",\"expires_in\":180,\"access_token\":\""+token+"\"}")
                        .getBytes(StandardCharsets.US_ASCII);
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(200,body.length);
                exchange.getResponseBody().write(body);
            }
        });
        endpoint.start();
        return endpoint;
    }

    /** Return the durable commit to the controller but close the provider connection once.
     * This fixture forwards only the three registration routes to its own loopback server. */
    private static HttpsServer lostReply(URI origin, HttpClient http, List<UUID> commits) throws Exception {
        var listener = localTlsListener();
        listener.createContext("/api/v1/", exchange -> {
            try (exchange) {
                String path = exchange.getRequestURI().getPath();
                if (!path.matches("/api/v1/(registration-context|registrations(/[a-f0-9-]{36})?)")) {
                    exchange.sendResponseHeaders(404,-1);
                    return;
                }
                var request = HttpRequest.newBuilder(origin.resolve(path));
                for (String name : List.of("Authorization","Idempotency-Key","Registration-Version","Ontology-Composition","Content-Type")) {
                    String value = exchange.getRequestHeaders().getFirst(name);
                    if (value != null) request.header(name,value);
                }
                boolean post = exchange.getRequestMethod().equals("POST");
                if (post) request.POST(HttpRequest.BodyPublishers.ofByteArray(exchange.getRequestBody().readNBytes(131073)));
                var response = http.send(request.build(),HttpResponse.BodyHandlers.ofByteArray());
                if (post && Set.of(200,202).contains(response.statusCode())) {
                    var receipt = JsonParser.parseString(new String(response.body(),StandardCharsets.UTF_8)).getAsJsonObject();
                    commits.add(UUID.fromString(receipt.get("registrationId").getAsString()));
                    if (commits.size()==1 && response.statusCode()==202) return;
                }
                exchange.getResponseHeaders().set("Content-Type","application/json");
                exchange.sendResponseHeaders(response.statusCode(),response.body().length);
                exchange.getResponseBody().write(response.body());
            } catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
        });
        listener.start();
        return listener;
    }

    private static String body(String domain, Set<String> assignments) throws IOException {
        var model = ModelFactory.createDefaultModel();
        var integration = Path.of("libraries/karabakom-engine/src/test/resources/integration");
        var packets = Path.of("tests/packaging");
        var files = new ArrayList<Path>();
        if (Set.of("banking","closing","operational").contains(domain)) files.add(packets.resolve("banking-registration.ttl"));
        else {
            if (!domain.equals("insurance")) files.add(integration.resolve("machine-temperature.ttl"));
            if (Set.of("manufacturing","insurance").contains(domain)) {
                files.add(integration.resolve(domain+"-providers.ttl"));
                files.add(packets.resolve(domain+"-persistence.ttl"));
            }
        }
        var dataset = DatasetFactory.create();
        try {
            for (var file : files) RDFDataMgr.read(model,file.toUri().toString());
            if (System.getenv("SDK_CHECK_CP") != null && Set.of("banking","closing","operational").contains(domain)) {
                var value = model.getResource("urn:fixture:banking:value");
                String capability = "https://karabakom.org/karabakom/ontology/capability/";
                value.addProperty(model.getProperty(capability+"unit"),model.getResource("urn:fixture:banking:loanCurrency"));
                if (domain.equals("banking"))
                    value.addProperty(model.getProperty(capability+"temporalBasis"),model.getResource("urn:fixture:banking:asOf"));
            }
            if (Set.of("closing","operational").contains(domain)) {
                boolean historical = domain.equals("closing");
                String root = "https://karabakom.org/karabakom/ontology/";
                var protocol = model.getProperty(root + "interface/protocol");
                model.getResource("urn:fixture:banking:read").removeAll(protocol)
                        .addProperty(protocol,model.getResource(root + "interface/" + (historical ? "MCP" : "A2A")));
                model.getResource("urn:fixture:banking:value").addProperty(model.getProperty(root + "capability/temporalBasis"),
                        model.getResource("urn:fixture:banking:" + (historical ? "historicalClosing" : "operational")));
            }
            dataset.addNamedModel("urn:registration:assertions",model);
            var output = new ByteArrayOutputStream();
            RDFDataMgr.write(output,dataset,Lang.NQUADS);
            // Give the synthetic descriptions fresh identities relative to the already published examples.
            // Rebase the local citation literals along with the named resources when authoring this fixture.
            String prefix = "urn:fixture:"+domain+":intake:";
            for (var row : model.listStatements().toList()) {
                for (var node : List.of(row.getSubject(),row.getObject()))
                    if (node.isURIResource() && node.asResource().getURI().startsWith("urn:fixture:"))
                        assignments.add(node.asResource().getURI().replace("urn:fixture:",prefix));
            }
            return output.toString(StandardCharsets.UTF_8).replace("urn:fixture:",prefix);
        } finally { dataset.close(); model.close(); }
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("--serve")) {
            org.karabakom.registration.RegistrationHttp.main(Arrays.copyOfRange(args,1,args.length));
            // The parent's private pipe closes after the last response. Normal JVM shutdown
            // runs the production listener and TDB2 shutdown hook on Windows as well.
            System.in.transferTo(OutputStream.nullOutputStream());
            System.exit(0);
        }
        boolean observed = args[0].startsWith("--sdk-");
        String expectedState = observed ? args[0].substring(6).toUpperCase(Locale.ROOT) : "ADMITTED";
        boolean staged = args[0].equals("--stage");
        boolean disabled = args[0].equals("--disabled-replay");
        boolean replay = disabled || observed || args[0].equals("--replay");
        boolean sdk = System.getenv("SDK_CHECK_CP") != null;
        boolean extend = args[0].equals("--extend");
        if (replay || extend || staged) args = Arrays.copyOfRange(args,1,args.length);
        Path directory = Path.of(args[0]);
        var installation = new Installation(directory);
        var config = directory.resolve("karabakom.yaml");
        var domains = List.of(Arrays.copyOfRange(args,1,args.length));
        var bodies = new LinkedHashMap<String,String>();
        var owners = new StringBuilder(extend ? "" : "  registration:\n    version: 1\n    assignments:\n");
        for (String domain : domains) {
            if (replay) continue;
            if (staged) {
                bodies.put(domain,Files.readString(directory.resolve(domain+".nq")));
                continue;
            }
            var ids = new TreeSet<String>();
            bodies.put(domain,body(domain,ids));
            ids.forEach(id -> owners.append("      '").append(id).append("': ").append(domain).append("\n"));
        }
        if (!replay && !staged) Files.writeString(config,owners,StandardOpenOption.APPEND);
        var key = new RSAKeyGenerator(2048).keyID("registration").algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),new JWKSet(key.toPublicJWK()).toString());
        EnterpriseKnowledgeStore.Snapshot base;
        var previousIds = new HashMap<String,UUID>();
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            base=store.current();
            if (replay) for (String domain : domains) {
                var old=((RegistrationInbox)store).retry("https://identity.example.org/machines",domain,"packaged").orElseThrow();
                byte[] original=Base64.getDecoder().decode(old.packet().payloadBase64());
                if (!HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(original))
                        .equals(old.packet().digest())) throw new AssertionError("Original payload digest changed");
                previousIds.put(domain,old.id());
                bodies.put(domain,new String(original,StandardCharsets.UTF_8));
            }
        }
        int port;
        try (var socket = new ServerSocket(0,1,InetAddress.getLoopbackAddress())) { port=socket.getLocalPort(); }
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-Xmx3g",
                "-cp",System.getProperty("java.class.path"),"tests/packaging/RegistrationCheck.java","--serve",directory.toString(),
                String.valueOf(port),sdk ? "https" : "local-reference").redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        if (sdk) System.setProperty("javax.net.ssl.trustStore", System.getenv("SDK_CHECK_TRUST"));
        if (sdk) System.setProperty("javax.net.ssl.trustStorePassword", Files.readString(Path.of(System.getenv("KARABAKOM_TLS_PASSWORD_FILE"))));
        var http = HttpClient.newHttpClient();
        var origin = URI.create((sdk ? "https" : "http")+"://127.0.0.1:"+port);
        try {
            boolean ready = false;
            for (int attempt=0; attempt<1200 && process.isAlive(); attempt++) {
                try {
                    var r=http.send(HttpRequest.newBuilder(origin.resolve("/api/v1/registration-context")).GET().build(),
                            HttpResponse.BodyHandlers.discarding());
                    if (r.statusCode()==401) { ready=true; break; }
                } catch (IOException starting) { Thread.sleep(100); }
            }
            if (!ready) throw new AssertionError("Listener unavailable");
            for (String domain : domains) {
                String scopes = "registration:submit registration:read registration:context:read";
                String jwt = token(key,domain+"-client",domain,scopes);
                UUID sdkId = null;
                if (sdk) {
                    Path document = Files.createTempFile("provider-example-", ".nq");
                    String secret = UUID.randomUUID().toString();
                    var endpoint = tokenEndpoint(domain+"-client",secret,jwt);
                    var commits = new java.util.concurrent.CopyOnWriteArrayList<UUID>();
                    var loss = staged && domain.equals("one") ? lostReply(origin,http,commits) : null;
                    try {
                        Files.writeString(document,bodies.get(domain));
                        var consumer = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                                "-Djavax.net.ssl.trustStore="+System.getenv("SDK_CHECK_TRUST"),
                                "-cp",System.getenv("SDK_CHECK_CP"),"examples/provider-sdk/RegisterProvider.java",
                                loss == null ? origin.toString() : "https://127.0.0.1:"+loss.getAddress().getPort(),
                                base.metadata().composition(),"packaged",document.toString(),domain)
                                .redirectError(ProcessBuilder.Redirect.INHERIT);
                        consumer.environment().remove("PROVIDER_ACCESS_TOKEN");
                        consumer.environment().put("PROVIDER_TOKEN_ENDPOINT","https://127.0.0.1:"+endpoint.getAddress().getPort()+"/token");
                        consumer.environment().put("PROVIDER_CLIENT_ID",domain+"-client");
                        consumer.environment().put("PROVIDER_CLIENT_SECRET",secret);
                        consumer.environment().remove("KARABAKOM_TLS_PASSWORD_FILE");
                        consumer.environment().remove("KARABAKOM_TLS_KEYSTORE");
                        if (disabled) {
                            accessCheck(consumer,document,previousIds.get(domain),"DISABLED",key,domain,scopes);
                            continue;
                        }
                        sdkId = observedReceipt(consumer,expectedState);
                        if (loss != null && !commits.equals(List.of(sdkId,sdkId)))
                            throw new AssertionError("Ambiguous commit replay failed");
                        if (staged && domain.equals("one") && !sdkId.equals(observedReceipt(consumer,expectedState)))
                            throw new AssertionError("Provider process restart changed the intake receipt");
                        if (staged && domain.equals("one"))
                            accessCheck(consumer,document,sdkId,"OWNER,FOREIGN,UNKNOWN,SCOPE,LOCAL",key,domain,scopes);
                        if (staged && domain.equals("four"))
                            accessCheck(consumer,document,sdkId,"CAPACITY",key,domain,scopes);
                    } finally {
                        if (loss != null) loss.stop(0);
                        endpoint.stop(0);
                        Files.deleteIfExists(document);
                    }
                }
                var request = HttpRequest.newBuilder(origin.resolve("/api/v1/registrations"))
                        .timeout(Duration.ofSeconds(115)).header("Authorization","Bearer "+jwt)
                        .header("Content-Type","application/n-quads").header("Ontology-Composition",base.metadata().composition())
                        .header("Registration-Version","1").header("Idempotency-Key","packaged")
                        .POST(HttpRequest.BodyPublishers.ofString(bodies.get(domain))).build();
                var response=http.send(request,HttpResponse.BodyHandlers.ofString());
                if (response.statusCode()!=(replay || sdk ? 200 : 202)) throw new AssertionError(domain+" "+response.statusCode()+" "+response.body());
                var receipt=JsonParser.parseString(response.body()).getAsJsonObject();
                if (!domain.equals(receipt.get("provider").getAsString())) throw new AssertionError("Receipt owner");
                if (sdk && !sdkId.toString().equals(receipt.get("registrationId").getAsString()))
                    throw new AssertionError("SDK and independent replay disagree");
                if (replay && !previousIds.get(domain).toString().equals(receipt.get("registrationId").getAsString()))
                    throw new AssertionError("Replay returned a different registration");
                System.out.println("REGISTRATION verified "+domain+" "+receipt.get("registrationId"));
            }
        } finally {
            process.getOutputStream().close();
            if (!process.waitFor(45,java.util.concurrent.TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor();
                throw new AssertionError("Listener did not shut down cleanly");
            }
            if (process.exitValue()!=0) throw new AssertionError("Listener failed during startup or shutdown");
        }
        try (var store=Tdb2KnowledgeStore.open(installation)) {
            if (!base.equals(store.current())) throw new AssertionError("Published membership changed");
            for (String domain : domains) {
                var saved=((RegistrationInbox)store).retry("https://identity.example.org/machines",domain,"packaged").orElseThrow();
                if (!bodies.get(domain).equals(new String(Base64.getDecoder().decode(saved.packet().payloadBase64()),
                        StandardCharsets.UTF_8))) throw new AssertionError("Payload changed");
            }
        }
    }

    private static UUID observedReceipt(ProcessBuilder consumer, String expectedState) throws Exception {
        var child = consumer.start();
        String result = new String(child.getInputStream().readAllBytes(),StandardCharsets.UTF_8).strip();
        if (child.waitFor()!=0 || !result.endsWith(" "+expectedState))
            throw new AssertionError("Unexpected SDK workflow result");
        return UUID.fromString(result.split(" ")[0]);
    }

    private static void accessCheck(ProcessBuilder consumer, Path document, UUID id, String cases, RSAKey key,
            String domain, String scopes) throws Exception {
        var command = consumer.command();
        int source = command.indexOf("examples/provider-sdk/RegisterProvider.java");
        command.set(source,"tests/packaging/SdkAccessCheck.java");
        command.set(source+3,document.toString());
        command.set(source+4,id.toString());
        command.set(source+5,cases);
        for (String identity : cases.split(",")) {
            String client = switch (identity) {
                case "FOREIGN" -> "two-client";
                case "UNKNOWN" -> "unknown-client";
                case "LOCAL" -> "reader-client";
                default -> domain+"-client";
            };
            consumer.environment().put("SDK_TOKEN_"+identity,token(key,client,domain,
                    identity.equals("SCOPE") ? "registration:read" : scopes));
        }
        if (consumer.inheritIO().start().waitFor()!=0) throw new AssertionError("SDK access check failed");
    }
}
