// SPDX-License-Identifier: Apache-2.0
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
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

/** Isolated packaged consumer. A fixture author provisions exact synthetic identities
 * before starting the listener. Only the public key reaches disk. Each selected domain
 * sends the same N-Quads contract over loopback HTTP to the independently owned store. */
class RegistrationCheck {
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
        boolean replay = args[0].equals("--replay");
        boolean extend = args[0].equals("--extend");
        if (replay || extend) args = Arrays.copyOfRange(args,1,args.length);
        Path directory = Path.of(args[0]);
        var installation = new Installation(directory);
        var config = directory.resolve("karabakom.yaml");
        var domains = List.of(Arrays.copyOfRange(args,1,args.length));
        var bodies = new LinkedHashMap<String,String>();
        var owners = new StringBuilder(extend ? "" : "  registration:\n    version: 1\n    assignments:\n");
        for (String domain : domains) {
            if (replay) continue;
            var ids = new TreeSet<String>();
            bodies.put(domain,body(domain,ids));
            ids.forEach(id -> owners.append("      '").append(id).append("': ").append(domain).append("\n"));
        }
        if (!replay) Files.writeString(config,owners,StandardOpenOption.APPEND);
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
                String.valueOf(port),"local-reference").redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        var http = HttpClient.newHttpClient();
        var origin = URI.create("http://127.0.0.1:"+port);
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
                var now = Instant.now();
                var claims = new JWTClaimsSet.Builder().issuer("https://identity.example.org/machines").audience("karabakom")
                        .subject(domain).claim("client_id",domain+"-client").claim("gty","client_credentials")
                        .claim("scope","registration:submit registration:read").issueTime(Date.from(now))
                        .expirationTime(Date.from(now.plusSeconds(600))).build();
                var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                        .keyID(key.getKeyID()).build(),claims);
                jwt.sign(new RSASSASigner(key));
                var request = HttpRequest.newBuilder(origin.resolve("/api/v1/registrations"))
                        .timeout(Duration.ofSeconds(115)).header("Authorization","Bearer "+jwt.serialize())
                        .header("Content-Type","application/n-quads").header("Ontology-Composition",base.metadata().composition())
                        .header("Registration-Version","1").header("Idempotency-Key","packaged")
                        .POST(HttpRequest.BodyPublishers.ofString(bodies.get(domain))).build();
                var response=http.send(request,HttpResponse.BodyHandlers.ofString());
                if (response.statusCode()!=(replay ? 200 : 202)) throw new AssertionError(domain+" "+response.statusCode()+" "+response.body());
                var receipt=JsonParser.parseString(response.body()).getAsJsonObject();
                if (!domain.equals(receipt.get("provider").getAsString())) throw new AssertionError("Receipt owner");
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
}
