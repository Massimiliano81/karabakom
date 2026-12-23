// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.provider.SemanticDescriptionBuilder.Graph.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import com.sun.net.httpserver.*;
import com.google.gson.JsonObject;
import javax.net.ssl.*;
import java.security.*;
import java.net.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Exercises actual TLS and credential boundaries with a disposable loopback endpoint.
 * Only public certificate material is trusted. The fixture records synthetic request
 * values within the test process and restores the JVM default context at shutdown. */
class ProviderSdkTest {
    @TempDir static Path directory;
    static final String COMPOSITION = "a".repeat(64);
    static final UUID ID = UUID.randomUUID();
    static HttpsServer server;
    static SSLContext original, trust;
    static URI origin;
    interface Handler { void handle(HttpExchange exchange) throws Exception; }
    static volatile Handler handler;
    static final AtomicInteger hits = new AtomicInteger();

    @Test void aggregationWindowKeepsProviderLexicalEvidence() {
        var builder=new SemanticDescriptionBuilder().type(ASSERTIONS,"urn:test:schema","data/DataSchema")
                .type(ASSERTIONS,"urn:test:rev","core/ResourceVersion")
                .link(ASSERTIONS,"urn:test:rev","core/isVersionOf","urn:test:schema");
        builder.aggregationDuration("urn:test:rev","PT60M");
        assertThrows(IllegalArgumentException.class,() -> builder.literal(ASSERTIONS,"urn:test:rev",
                "data/aggregationDuration","PT60M","string"));
        assertThrows(IllegalArgumentException.class,() -> builder.literal(ASSERTIONS,"urn:test:rev",
                "data/aggregationDuration","PT0S","dayTimeDuration"));
        assertTrue(new String(builder.prepare(COMPOSITION,"duration").payload(),StandardCharsets.UTF_8).contains("PT60M"));
    }

    @BeforeAll static void start() throws Exception {
        Path keys = directory.resolve("test.p12"), password = directory.resolve("password");
        Files.writeString(password,UUID.randomUUID().toString());
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","keytool").toString(),
                "-genkeypair","-alias","local","-keyalg","RSA","-dname","CN=fixture.invalid","-ext","SAN=ip:127.0.0.1",
                "-keystore",keys.toString(),"-storepass:file",password.toString()).redirectErrorStream(true).start();
        process.getInputStream().transferTo(OutputStream.nullOutputStream());
        assertEquals(0,process.waitFor());
        char[] secret = Files.readString(password).toCharArray();
        var store = KeyStore.getInstance(keys.toFile(),secret);
        var km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(store,secret);
        var tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(store);
        var tls = SSLContext.getInstance("TLS");
        tls.init(km.getKeyManagers(),null,null);
        server = HttpsServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        server.createContext("/", e -> {
            hits.incrementAndGet();
            try { handler.handle(e); }
            catch (Exception failure) { throw new IOException("Fixture handler failed"); }
            finally { e.close(); }
        });
        server.start();
        origin = URI.create("https://127.0.0.1:"+server.getAddress().getPort());
        trust = SSLContext.getInstance("TLS");
        trust.init(null,tm.getTrustManagers(),null);
        original = SSLContext.getDefault();
        SSLContext.setDefault(trust);
    }
    @AfterAll static void stop() { if (server != null) server.stop(0); if (original != null) SSLContext.setDefault(original); }
    @BeforeEach void reset() { hits.set(0); }
    static void reply(HttpExchange e, int status, String body) throws IOException {
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().set("Content-Type","application/json");
        e.sendResponseHeaders(status,bytes.length);
        e.getResponseBody().write(bytes);
    }
    static SemanticDescriptionBuilder application() {
        var b = new SemanticDescriptionBuilder();
        return b.type(ASSERTIONS,"urn:test:app","asset/Application")
                .type(ASSERTIONS,"urn:test:rev","core/ResourceVersion")
                .link(ASSERTIONS,"urn:test:rev","core/isVersionOf","urn:test:app")
                .literal(ASSERTIONS,"urn:test:rev","core/versionIdentifier","1","string");
    }
    static PreparedRegistration packet() { return application().prepare(COMPOSITION,"test-key"); }
    static ProviderClient client() {
        return new ProviderClient(new ProviderConfiguration(origin,COMPOSITION),(old,budget) -> "synthetic");
    }
    static String receipt(String state) {
        var json = new JsonObject();
        json.addProperty("status",state);
        json.addProperty("composition",COMPOSITION);
        json.addProperty("registrationId",ID.toString());
        json.addProperty("digest",packet().digest());
        json.addProperty("provider","test");
        json.addProperty("received",Instant.EPOCH.toString());
        json.addProperty("location","/api/v1/registrations/"+ID);
        return json.toString();
    }

    @Test void runtimeReceiptsAndRejectionsRemainBounded() throws Exception {
        var instance = new ProviderClient.Instance("replica",COMPOSITION,"urn:test:asset1",Set.of(),Set.of());
        var json = new JsonObject();
        json.add("instance",Wire.JSON.toJsonTree(instance));
        json.addProperty("provider","test");
        json.addProperty("state","ACTIVE");
        json.addProperty("snapshot",UUID.randomUUID().toString());
        json.addProperty("expires",Instant.now().plusSeconds(90).toString());
        json.addProperty("registered",Instant.now().toString());
        json.addProperty("heartbeat",Instant.now().toString());
        json.addProperty("heartbeatSeconds",30);
        json.addProperty("generation",UUID.randomUUID().toString());
        try (var client = client()) {
            handler = e -> reply(e,200,json.toString());
            var lease = client.registerInstance(instance);
            assertFalse(lease.toString().contains(lease.generation().toString()));
            json.addProperty("generation",UUID.randomUUID().toString());
            assertEquals("INVALID_RESPONSE",assertThrows(ProviderException.class,()->client.heartbeat(lease)).code());
            json.addProperty("state","EXPIRED");
            assertEquals("INVALID_RESPONSE",assertThrows(ProviderException.class,()->client.registerInstance(instance)).code());
            hits.set(0);
            handler = e -> reply(e,403,"private server diagnostic");
            assertEquals(403,assertThrows(ProviderException.class,()->client.heartbeat(lease)).status());
            assertEquals(1,hits.get());
            handler = e -> reply(e,401,"sensitive-token");
            var denied = assertThrows(ProviderException.class,()->client.registerInstance(instance));
            assertEquals(401,denied.status());
            assertFalse(denied.toString().contains("sensitive-token"));
            assertEquals(3,hits.get());
        }
    }

    @Test void runtimeRequestsStopAtTransportDeadline() throws Exception {
        var instance = new ProviderClient.Instance("replica",COMPOSITION,"urn:test:asset1",Set.of(),Set.of());
        try (var socket = new java.net.ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            var stalled = new ProviderConfiguration(URI.create("https://127.0.0.1:"+socket.getLocalPort()),COMPOSITION,
                    Duration.ofMillis(120),Duration.ofSeconds(2),Duration.ofSeconds(3),1);
            try (var client = new ProviderClient(stalled,(old,budget)->"token")) {
                assertThrows(ProviderException.class,() -> client.registerInstance(instance));
            }
        }
        var config = new ProviderConfiguration(origin,COMPOSITION,Duration.ofSeconds(1),
                Duration.ofMillis(150),Duration.ofSeconds(1),1);
        handler = e -> { Thread.sleep(500); reply(e,200,"{}"); };
        var lease = new ProviderClient.Lease(new ProviderClient.RuntimeStatus(instance,"provider",
                Instant.now().plusSeconds(90),UUID.randomUUID()),UUID.randomUUID(),30);
        try (var client = new ProviderClient(config,(old,budget)->"token")) {
            assertThrows(ProviderException.class,() -> client.heartbeat(lease));
        }
    }

    @Test void boundedEnvelopeAndEscaping() {
        String text = new String(application().label(ASSERTIONS,"urn:test:app","\"\\\r\n\tÃ°Å¸Ëœâ‚¬","it")
                .prepare(COMPOSITION,"label").payload(),StandardCharsets.UTF_8);
        assertTrue(text.contains("\"\\\"\\\\\\r\\n\\tÃ°Å¸Ëœâ‚¬\"@it"));
        assertThrows(IllegalArgumentException.class, () -> application().type(ASSERTIONS,"relative","asset/Application"));
        assertThrows(IllegalArgumentException.class, () -> application().type(GOVERNANCE,"urn:test:app","asset/Application"));
        assertThrows(IllegalArgumentException.class, () -> application().link(ASSERTIONS,"urn:test:rev","core/isVersionOf","urn:test:other"));
        assertThrows(IllegalArgumentException.class, () -> application().link(ASSERTIONS,"urn:test:app","owl/sameAs","urn:test:other"));
        assertThrows(IllegalArgumentException.class, () -> application().literal(ASSERTIONS,"urn:test:app","core/versionIdentifier","bad","decimal"));
        assertThrows(IllegalArgumentException.class, () -> application().label(ASSERTIONS,"urn:test:app","\ud800",""));
        assertThrows(IllegalArgumentException.class, () -> new PreparedRegistration(COMPOSITION,"key",new byte[131073]));
        assertThrows(IllegalArgumentException.class, () -> new PreparedRegistration(COMPOSITION,"key",new byte[]{(byte)0xff}));
    }
    @Test void immutableRestartAndAmbiguousCommit() throws Exception {
        var p = packet();
        var data = p.payload();
        var restore = new PreparedRegistration(p.composition(),p.key(),data);
        data[0] = 0;
        assertEquals(p.fingerprint(),restore.fingerprint());
        handler = e -> {
            assertArrayEquals(p.payload(),e.getRequestBody().readAllBytes());
            assertEquals(p.key(),e.getRequestHeaders().getFirst("Idempotency-Key"));
            if (hits.get()>1) reply(e,200,receipt("ADMITTED"));
        };
        try (var client = client()) { assertEquals(ID,client.submit(restore).registrationId()); }
        assertEquals(2,hits.get());
    }
    @Test void explicitLifecycleAndOriginValidation() throws Exception {
        for (String endpoint : List.of("http://x","https://x/path","https://user@x","https://x?q","relative"))
            assertThrows(IllegalArgumentException.class, () -> new ProviderConfiguration(URI.create(endpoint),COMPOSITION));
        try (var client = client()) {
            assertEquals(0,hits.get());
            assertThrows(ProviderException.class, () -> client.submit(new PreparedRegistration("b".repeat(64),"key",packet().payload())));
            client.close();
            assertThrows(IllegalStateException.class,client::context);
        }
        assertEquals(0,hits.get());
    }
    @Test void offeringPagesPinGenerationAndRemediation() throws Exception {
        var generation = UUID.randomUUID();
        var page = new JsonObject();
        page.addProperty("registrationId",ID.toString());
        page.addProperty("generation",generation.toString());
        page.addProperty("providerId","c".repeat(64));
        page.addProperty("total",26);
        page.addProperty("nextOffset",25);
        var items = new com.google.gson.JsonArray();
        for (int i=0; i<26; i++) {
            var item = new JsonObject();
            item.addProperty("offeringId","%064x".formatted(i));
            item.addProperty("selector","tool-" + i);
            item.addProperty("revisionId","b".repeat(64));
            item.addProperty("bindings",1);
            item.addProperty("reused",true);
            item.addProperty("outcome","TRIAGE");
            item.addProperty("reason","INCOMPLETE_TARGET_COVERAGE");
            items.add(item);
        }
        var last = items.remove(25);
        page.add("items",items);
        String path = "/api/v1/registrations/" + ID;
        try (var client = client()) {
            handler = e -> reply(e,e.getRequestURI().getPath().equals(path+"/offerings") ? 200 : 400,page.toString());
            var first = client.offerings(ID);
            assertEquals(25,first.items().size());
            assertThrows(IllegalArgumentException.class,() -> client.remediation(first,"../other"));
            assertEquals(1,hits.get());
            page.addProperty("providerId","not-an-identifier");
            assertThrows(ProviderException.class,() -> client.offerings(ID));
            page.addProperty("providerId","c".repeat(64));
            var tail = new com.google.gson.JsonArray();
            tail.add(last);
            page.add("items",tail);
            page.remove("nextOffset");
            handler = e -> reply(e,e.getRequestURI().getPath().equals(path+"/offerings/"+generation+"/25") ? 200 : 400,page.toString());
            var second = client.nextOfferings(first);
            assertNull(second.nextOffset());
            assertThrows(IllegalArgumentException.class,() -> client.nextOfferings(second));
            page.addProperty("generation",UUID.randomUUID().toString());
            assertThrows(ProviderException.class,() -> client.nextOfferings(first));
            String key = second.items().getFirst().offeringId();
            String body = """
                    {"request":"%s","reason":"update source","state":"WAITING_FOR_RESUBMISSION"}
                    """.formatted(UUID.randomUUID());
            handler = e -> reply(e,e.getRequestURI().getPath().equals(path+"/remediation/"+generation+"/25/"+key) ? 200 : 400,body);
            assertEquals("update source",client.remediation(second,key).reason());
            handler = e -> reply(e,200,body.replace("WAITING_FOR_RESUBMISSION","RESUBMITTED"));
            assertThrows(ProviderException.class,() -> client.remediation(second,key));
        }
    }
    @Test void workflowStatesAndReceiptLink() throws Exception {
        try (var client = client()) {
            for (var state : RegistrationReceipt.Status.values()) {
                handler = e -> reply(e,200,receipt(state.name()));
                assertEquals(state,client.status(ID).status());
                assertEquals(state,client.submit(packet()).status());
            }
            handler = e -> reply(e,200,receipt("ADMITTED").replace("/api/v1/registrations/","https://elsewhere.invalid/"));
            assertThrows(ProviderException.class, () -> client.status(ID));
        }
    }
    @Test void permanentDiagnosticsAndRedirects() throws Exception {
        try (var client = client()) {
            for (int status : List.of(403,409,415,422,507,302)) {
                handler = e -> {
                    e.getResponseHeaders().set("Location","http://127.0.0.1/");
                    reply(e,status,"{\"code\":\"INBOX_CAPACITY\"}");
                };
                int before = hits.get();
                assertEquals(status,assertThrows(ProviderException.class, () -> client.submit(packet())).status());
                assertEquals(before+1,hits.get());
            }
        }
    }
    @Test void temporaryFailuresAndOneRenewal() throws Exception {
        var rejected = new AtomicInteger();
        try (var client = new ProviderClient(new ProviderConfiguration(origin,COMPOSITION),(old,budget) -> {
            if (old != null) rejected.incrementAndGet();
            return "token";
        })) {
            for (int status : List.of(429,503,401)) {
                hits.set(0);
                handler = e -> {
                    e.getResponseHeaders().set("Retry-After","0");
                    reply(e,hits.get()==1 ? status : 200,hits.get()==1 ? "{}" : receipt("ADMITTED"));
                };
                assertEquals(ID,client.submit(packet()).registrationId());
                assertEquals(2,hits.get());
            }
            assertEquals(1,rejected.get());
            handler = e -> reply(e,401,"{}");
            assertEquals(401,assertThrows(ProviderException.class,client::context).status());
            assertEquals(2,rejected.get());
        }
    }
    @Test void malformedAndOversizedResponses() throws Exception {
        try (var client = client()) {
            for (String body : List.of("{","null","[]"," ".repeat(65537))) {
                handler = e -> reply(e,200,body);
                assertThrows(ProviderException.class,client::context);
            }
        }
    }
    @Test void verifyCertificateAndHostname() throws Exception {
        SSLContext.setDefault(original);
        try (var client = client()) { assertEquals("TLS_FAILURE",assertThrows(ProviderException.class,client::context).code()); }
        finally { SSLContext.setDefault(trust); }
        var wrong = URI.create(origin.toString().replace("127.0.0.1","localhost"));
        try (var client = new ProviderClient(new ProviderConfiguration(wrong,COMPOSITION),(old,budget)->"token")) {
            assertEquals("TLS_FAILURE",assertThrows(ProviderException.class,client::context).code());
        }
        assertEquals(0,hits.get());
    }
    static ClientCredentials credentials() {
        return new ClientCredentials(origin.resolve("/token"),"user:one",List.of("registration:submit"),
                () -> "secret value".toCharArray());
    }
    @Test void concurrentTokenAcquisitionAndExpiry() throws Exception {
        handler = e -> {
            assertEquals("Basic "+Base64.getEncoder().encodeToString("user%3Aone:secret+value".getBytes(StandardCharsets.US_ASCII)),
                    e.getRequestHeaders().getFirst("Authorization"));
            assertEquals("grant_type=client_credentials&scope=registration%3Asubmit",
                    new String(e.getRequestBody().readAllBytes(),StandardCharsets.US_ASCII));
            reply(e,200,"{\"access_token\":\"synthetic"+hits.get()+"\",\"token_type\":\"Bearer\",\"expires_in\":1}");
        };
        try (var oauth = credentials(); var workers = Executors.newFixedThreadPool(4)) {
            var results = new ArrayList<Future<String>>();
            for (int i=0;i<8;i++) results.add(workers.submit(()->oauth.acquire(null,Duration.ofSeconds(5))));
            for (var result : results) assertEquals("synthetic1",result.get());
            Thread.sleep(1000);
            assertEquals("synthetic2",oauth.acquire(null,Duration.ofSeconds(2)));
            assertEquals("synthetic3",oauth.acquire("synthetic2",Duration.ofSeconds(2)));
        }
    }
    @Test void tokenFailuresAreRedactedAndBounded() throws Exception {
        try (var oauth = credentials()) {
            for (int status : List.of(401,200,302)) {
                handler = e -> reply(e,status,"secret value");
                var failure = assertThrows(ProviderException.class,()->oauth.acquire(null,Duration.ofSeconds(2)));
                assertFalse(failure.toString().contains("secret value"));
                assertEquals(status,failure.status());
            }
            handler = e -> { Thread.sleep(500); reply(e,200,"{}"); };
            assertThrows(ProviderException.class,()->oauth.acquire(null,Duration.ofMillis(100)));
        }
    }

    @Test void restrictiveWireGrammarAndResourceLimits() {
        var good = new String(packet().payload(),StandardCharsets.UTF_8);
        for (String invalid : List.of("not RDF",good.replace("urn:registration:assertions","urn:another"),
                good.replace("urn:test:app","relative"),good.repeat(129),good.replace(" ."," ;"))) {
            assertThrows(IllegalArgumentException.class,()->new PreparedRegistration(COMPOSITION,"test",
                    invalid.getBytes(StandardCharsets.UTF_8)));
        }
        assertThrows(IllegalArgumentException.class,()->application().literal(ASSERTIONS,"urn:test:app",
                "core/versionIdentifier","2026-12-01T00:00Z","dateTimeStamp"));
    }

    @Test void stalledConnectionAndResponseObeyTimeouts() throws Exception {
        try (var socket = new java.net.ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            var config = new ProviderConfiguration(URI.create("https://127.0.0.1:"+socket.getLocalPort()),COMPOSITION,
                    Duration.ofMillis(120),Duration.ofSeconds(2),Duration.ofSeconds(3),1);
            try (var client = new ProviderClient(config,(old,budget)->"token")) {
                assertThrows(ProviderException.class,client::context);
            }
        }
        handler = e -> { Thread.sleep(500); reply(e,200,"{}"); };
        var config = new ProviderConfiguration(origin,COMPOSITION,Duration.ofSeconds(1),
                Duration.ofMillis(150),Duration.ofSeconds(1),1);
        try (var client = new ProviderClient(config,(old,budget)->"token")) {
            assertThrows(ProviderException.class,client::context);
        }
    }

    @Test void missingSecretAndInterruptedAcquisition() throws Exception {
        try (var oauth = new ClientCredentials(origin,"test",List.of("registration:submit"),()->null)) {
            assertEquals("SECRET_UNAVAILABLE",assertThrows(ProviderException.class,
                    ()->oauth.acquire(null,Duration.ofSeconds(1))).code());
        }
        try (var client = new ProviderClient(new ProviderConfiguration(origin,COMPOSITION),
                (old,budget)->{ throw new InterruptedException(); })) {
            assertThrows(InterruptedException.class,client::context);
        }
        assertEquals(0,hits.get());
    }

    @Test void staleSnapshotAndRetryAfterRespectOperationBudget() throws Exception {
        try (var client = client()) {
            handler = e -> {
                if (hits.get()==1) reply(e,409,"{\"code\":\"STALE_SNAPSHOT\"}");
                else reply(e,200,receipt("ADMITTED"));
            };
            assertEquals(ID,client.submit(packet()).registrationId());
            handler = e -> {
                e.getResponseHeaders().set("Retry-After","999999999999999999999999");
                reply(e,429,"{\"code\":\"RATE_LIMITED\"}");
            };
            assertEquals("RATE_LIMITED",assertThrows(ProviderException.class,()->client.submit(packet())).code());
            assertEquals(3,hits.get());
        }
    }

    @Test void exactContextAndExplicitReadPermission() throws Exception {
        try (var client = client()) {
            var context = new RegistrationContext("1",COMPOSITION,List.of("urn:example:ontology"),
                    Map.of("native",Map.of("version","1")),PreparedRegistration.MEDIA,131072,512,"Closed instance vocabulary");
            String json = Wire.JSON.toJson(context);
            handler = e -> reply(e,200,json);
            assertEquals(context,client.context());
            handler = e -> reply(e,200,json.replace(COMPOSITION,"b".repeat(64)));
            assertEquals("INCOMPATIBLE_CONTEXT",assertThrows(ProviderException.class,()->client.bootstrap(packet(),true)).code());
            handler = e -> reply(e,403,"{\"code\":\"INSUFFICIENT_PERMISSION\"}");
            assertEquals(403,assertThrows(ProviderException.class,()->client.bootstrap(packet(),true)).status());
            assertEquals(3,hits.get());
        }
    }

    @Test void redirectsNeverReachAnotherCredentialRecipient() throws Exception {
        var other = HttpServer.create(new InetSocketAddress("127.0.0.1",0),1);
        var forwarded = new AtomicInteger();
        other.createContext("/",e -> { forwarded.incrementAndGet(); e.sendResponseHeaders(401,-1); e.close(); });
        other.start();
        try (var client = client(); var oauth = credentials()) {
            handler = e -> {
                e.getResponseHeaders().set("Location","http://127.0.0.1:"+other.getAddress().getPort()+"/");
                reply(e,307,"{}");
            };
            assertEquals(307,assertThrows(ProviderException.class,()->client.submit(packet())).status());
            assertEquals(307,assertThrows(ProviderException.class,()->oauth.acquire(null,Duration.ofSeconds(2))).status());
            assertEquals(0,forwarded.get());
        } finally { other.stop(0); }
    }
}
