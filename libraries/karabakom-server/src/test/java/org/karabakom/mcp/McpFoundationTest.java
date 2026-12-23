// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import io.modelcontextprotocol.modern.McpSchema.Implementation;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.modern.server.McpRequestManager;
import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.karabakom.security.ResourceServer;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.util.UUID;
import javax.net.ssl.*;
import org.eclipse.jetty.ee11.servlet.ServletContextHandler;
import org.eclipse.jetty.ee11.servlet.ServletHolder;
import org.eclipse.jetty.server.handler.GracefulHandler;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.karabakom.setup.*;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises TLS, request admission and SDK dispatch on loopback. Disposable keys
 * and local grants distinguish authorized identities. Negotiation checks use the
 * production listener and inspect its wire response. Isolated servlets expose
 * concurrent request contexts and response bounds independently of discovery. */
class McpFoundationTest {
    @TempDir static Path directory;
    private static SSLContext identity;
    private static ResourceServer verifier;
    private static RSAKey signing;
    private static HttpClient client;
    private static final String VERSION = "2026-07-28";

    @BeforeAll static void certificates() throws Exception {
        signing = new RSAKeyGenerator(2048).keyID("test")
                .algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).generate();
        Files.writeString(directory.resolve("public-keys.json"),
                new JWKSet(signing.toPublicJWK()).toString());
        var yaml = directory.resolve("karabakom.yaml");
        Files.writeString(yaml, Files.readString(Path.of("../../config/security.example.yaml")) + """
                      consumers:
                        reader:
                          enabled: true
                          permissions: ["discovery:read"]
                          resources: ["urn:fixture:native:y"]
                        machine:
                          enabled: true
                          permissions: ["discovery:read"]
                          resources: ["urn:fixture:native:x"]
                """);
        verifier = ResourceServer.open(yaml);
        String password = UUID.randomUUID().toString();
        Path store = directory.resolve("test.p12");
        var keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
        assertEquals(0, new ProcessBuilder(keytool, "-genkeypair", "-alias", "server", "-storetype", "PKCS12",
                "-keystore", store.toString(), "-storepass", password, "-keyalg", "RSA", "-dname", "CN=localhost",
                "-ext", "SAN=DNS:localhost,IP:127.0.0.1", "-validity", "1")
                .redirectErrorStream(true).redirectOutput(directory.resolve("keytool.log").toFile()).start().waitFor());
        var keys = KeyStore.getInstance(store.toFile(), password.toCharArray());
        var km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(keys, password.toCharArray());
        identity = SSLContext.getInstance("TLS");
        identity.init(km.getKeyManagers(), null, null);
        var trust = KeyStore.getInstance("PKCS12");
        trust.load(null, null);
        trust.setCertificateEntry("test", keys.getCertificate("server"));
        var tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(trust);
        var trusted = SSLContext.getInstance("TLS");
        trusted.init(null, tm.getTrustManagers(), null);
        client = HttpClient.newBuilder().sslContext(trusted).build();
    }

    @AfterAll static void closeClient() { if (client != null) client.close(); }

    private McpPolicy policy(int port) {
        return new McpPolicy(true, "127.0.0.1", port, "/mcp", 4096, 5000, 1000, URI.create("https://127.0.0.1:" + port + "/mcp"));
    }

    private static int freePort() throws IOException {
        try (var socket = new java.net.ServerSocket(0)) { return socket.getLocalPort(); }
    }

    @Test void configuration(@TempDir Path install) throws Exception {
        var config = install.resolve("karabakom.yaml");
        var prefix = "karabakom:\n  setup: {version: 1}\n";
        Files.writeString(config, prefix);
        var installation = new Installation(install);
        assertFalse(installation.mcpPolicy().enabled());
        for (String invalid : new String[]{"port: 0", "endpoint: /api/*", "port: 65536", "bypass: true",
                "enabled: true", "resource-uri: http://host/mcp", "resource-uri: https://host/wrong",
                "resource-uri: https://user@host/mcp", "resource-uri: 'https://host/mcp?q'", "request-bytes: -1", "idle-millis: 0", "stop-millis: -1"}) {
            Files.writeString(config, prefix + "  mcp: {version: 1, " + invalid + "}\n");
            assertThrows(IllegalArgumentException.class, installation::mcpPolicy);
        }
    }

    private static final org.karabakom.registration.RegistrationHttp.DiscoverySearch UNREACHABLE =
            (caller, body, correlation) -> { throw new AssertionError("Anonymous search executed"); };

    @Test void gateAndCleanup() throws Exception {
        var config = policy(freePort());
        assertThrows(NullPointerException.class, () -> McpListener.start(config, null, verifier, UNREACHABLE));
        for (int attempt = 0; attempt < 2; attempt++) {
            try (var stalled = new Socket(); var listener = McpListener.start(config, identity, verifier, UNREACHABLE)) {
                stalled.connect(new InetSocketAddress(config.bind(), config.port()));
                assertThrows(IOException.class, () -> McpListener.start(config, identity, verifier, UNREACHABLE));
                var request = HttpRequest.newBuilder(uri(config)).GET().build();
                assertEquals(401, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
                assertEquals(401, sendRejected(config, "server/discover").statusCode());
                var plain = HttpRequest.newBuilder(URI.create(uri(config).toString().replace("https:", "http:"))).build();
                assertThrows(IOException.class, () -> client.send(plain, HttpResponse.BodyHandlers.discarding()));
            }
        }
        try (var socket = new java.net.ServerSocket(config.port())) { assertTrue(socket.isBound()); }
    }

    private static URI uri(McpPolicy config) {
        return URI.create("https://127.0.0.1:" + config.port() + config.endpoint());
    }

    // Header-only refusals can race a concurrent body write on Windows TLS.
    // Wait for admission before sending bytes. Keep ordinary SDK POSTs unchanged.
    private static HttpResponse<String> sendRejected(McpPolicy config, String method) throws Exception {
        var request = HttpRequest.newBuilder(uri(config)).expectContinue(true)
                .header("Content-Type", "application/json").header("Accept", "application/json, text/event-stream")
                .header("Mcp-Method", method).header("MCP-Protocol-Version", VERSION)
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> send(McpPolicy config, String version, String method, String body) throws Exception {
        var request = HttpRequest.newBuilder(uri(config)).header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream").header("Mcp-Method", method)
                .header("MCP-Protocol-Version", version).POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String credential(McpPolicy config, String clientId) throws Exception {
        var now = java.time.Instant.now();
        var claims = new JWTClaimsSet.Builder().subject(clientId).claim("client_id", clientId)
                .issuer("https://identity.example.org/machines").audience(config.resourceUri().toString())
                .claim("gty", "client_credentials").claim("scope", "discovery:read")
                .issueTime(java.util.Date.from(now)).expirationTime(java.util.Date.from(now.plusSeconds(120))).build();
        var token = new SignedJWT(new JWSHeader.Builder(
                JWSAlgorithm.RS256).type(new JOSEObjectType("at+jwt"))
                .keyID(signing.getKeyID()).build(), claims);
        token.sign(new RSASSASigner(signing));
        return token.serialize();
    }

    static java.util.stream.Stream<Arguments> negotiationCases() {
        return java.util.stream.Stream.of(
                Arguments.of("application/json, text/event-stream", null, 200),
                Arguments.of("application/json;q=1, text/event-stream;q=1", null, 200),
                Arguments.of("application/json;q=1.0, text/event-stream;q=1.0", null, 200),
                Arguments.of("TEXT/EVENT-STREAM;Q=1", "application/json;q=0.001", 200),
                Arguments.of("application/json;q=1", "text/event-stream;q=0", 200),
                Arguments.of("application/*;q=0", "application/json;q=0.5", 200),
                Arguments.of("*/*;q=1", "application/json;q=0", 406),
                Arguments.of("text/event-stream, application/json;q=0", null, 406),
                Arguments.of("application/json;q=0.0001, text/event-stream", null, 406),
                Arguments.of("application/json;q=1;q=0", null, 406));
    }

    @ParameterizedTest
    @MethodSource("negotiationCases")
    void negotiatesAuthorizedList(String first, String second, int status) throws Exception {
        var config = policy(freePort());
        try (var listener = McpListener.start(config, identity, verifier, UNREACHABLE)) {
            var request = HttpRequest.newBuilder(uri(config))
                    .header("Authorization", "Bearer " + credential(config, "machine"))
                    .header("Content-Type", "application/json")
                    .header("Mcp-Method", "tools/list").header("MCP-Protocol-Version", VERSION)
                    .header("Accept", first).expectContinue(status == 406);
            if (second != null) request.header("Accept", second);
            var body = """
                    {"jsonrpc":"2.0","id":1,"method":"tools/list","params":{"_meta":{
                    "io.modelcontextprotocol/protocolVersion":"2026-07-28",
                    "io.modelcontextprotocol/clientInfo":{"name":"fixture","version":"1"},
                    "io.modelcontextprotocol/clientCapabilities":{}}}}
                    """;
            var response = client.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(status, response.statusCode());
            if (status == 200) {
                assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
                assertTrue(response.body().contains("\"semantic_search\""));
            } else {
                assertTrue(response.body().isEmpty());
            }
        }
    }

    @Test void simultaneousConsumerContextsAndCapacity() throws Exception {
        var config = policy(freePort());
        var server = McpListener.httpsServer(config, identity);
        var context = new ServletContextHandler();
        context.setContextPath("/");
        var entered = new CountDownLatch(8);
        var release = new CountDownLatch(1);
        context.addFilter(new org.eclipse.jetty.ee11.servlet.FilterHolder(new McpAdmission(config, verifier)),
                "/*", java.util.EnumSet.allOf(jakarta.servlet.DispatcherType.class));
        // Inspect the precise request attribute consumed by the production SDK extractor.
        context.addServlet(new ServletHolder(new jakarta.servlet.http.HttpServlet() {
            @Override protected void doPost(jakarta.servlet.http.HttpServletRequest req,
                    jakarta.servlet.http.HttpServletResponse res) throws IOException {
                entered.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) throw new IOException("Timeout");
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                    throw new IOException(stopped);
                }
                var caller = (ResourceServer.Principal) req.getAttribute(McpAdmission.CONSUMER);
                res.getWriter().write(caller.client());
            }
        }), config.endpoint());
        server.setHandler(context);
        try {
            server.start();
            var requests = new java.util.ArrayList<CompletableFuture<HttpResponse<String>>>();
            for (int i = 0; i < 8; i++) {
                var request = HttpRequest.newBuilder(uri(config))
                        .header("Authorization", "Bearer " + credential(config, i % 2 == 0 ? "machine" : "reader"))
                        .POST(HttpRequest.BodyPublishers.noBody()).build();
                requests.add(client.sendAsync(request, HttpResponse.BodyHandlers.ofString()));
            }
            assertTrue(entered.await(8, TimeUnit.SECONDS));
            assertEquals(429, sendRejected(config, "server/discover").statusCode());
            release.countDown();
            for (int i = 0; i < requests.size(); i++) {
                var response = requests.get(i).get(5, TimeUnit.SECONDS);
                assertEquals(200, response.statusCode());
                assertEquals(i % 2 == 0 ? "machine" : "reader", response.body());
            }
            assertEquals(401, sendRejected(config, "tools/list").statusCode());
        } finally {
            release.countDown();
            server.setStopTimeout(0);
            server.stop();
            server.destroy();
        }
    }

    @Test void toolDispatchPreservesIdentityAndStrictJson() throws Exception {
        var config = policy(freePort());
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var correlation = new java.util.concurrent.atomic.AtomicReference<UUID>();
        try (var listener = McpListener.start(config, identity, verifier, (caller, bytes, id) -> {
            assertEquals("machine", caller.client());
            assertNotNull(id);
            correlation.set(id);
            calls.incrementAndGet();
            throw new IllegalStateException("private-fixture-detail");
        })) {
            String args = "{\"composition\":\"" + "a".repeat(64) + "\",\"capability\":\"urn:fixture:search\"}";
            String prefix = """
                    {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"semantic_search","_meta":{
                    "io.modelcontextprotocol/protocolVersion":"2026-07-28",
                    "io.modelcontextprotocol/clientInfo":{"name":"test","version":"1"},
                    "io.modelcontextprotocol/clientCapabilities":{}},"arguments":
                    """;
            String token = credential(config, "machine");
            var builder = HttpRequest.newBuilder(uri(config)).header("Authorization", "Bearer " + token)
                    .header("Content-Type","application/json").header("Mcp-Method","tools/call")
                    .header("Mcp-Name","semantic_search").header("MCP-Protocol-Version",VERSION);
            for (String invalid : java.util.List.of("{}", args.replace("\"urn:fixture:search\"", "null"),
                    args.replace("\"capability\":", "\"consumer\":\"reader\",\"capability\":"),
                    args.replace("\"capability\":", "\"outputs\":[{\"meaning\":123}],\"capability\":"))) {
                var response = client.send(builder.POST(HttpRequest.BodyPublishers.ofString(prefix + invalid + "}}")).build(),
                        HttpResponse.BodyHandlers.ofString());
                assertEquals(200, response.statusCode(), response.body());
                assertTrue(response.body().contains("SCHEMA_MISMATCH"), response.body());
            }
            byte[] invalidUtf8 = (prefix + args + "}}").getBytes(java.nio.charset.StandardCharsets.UTF_8);
            invalidUtf8[prefix.indexOf("test")] = (byte) 0xff;
            var badEncoding = client.send(builder.POST(HttpRequest.BodyPublishers.ofByteArray(invalidUtf8)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(400, badEncoding.statusCode());
            var alternate = client.send(builder.copy().expectContinue(true).setHeader("Content-Type", "application/json;charset=UTF-16")
                    .POST(HttpRequest.BodyPublishers.ofString(prefix + args + "}}", java.nio.charset.StandardCharsets.UTF_16))
                    .build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(415, alternate.statusCode());
            String duplicate = args.replace("\"capability\":", "\"capability\":\"urn:other\",\"capability\":");
            var malformed = client.send(builder.POST(HttpRequest.BodyPublishers.ofString(prefix + duplicate + "}}")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(400, malformed.statusCode(), malformed.body());
            assertEquals(0, calls.get());
            var failed = client.send(builder.POST(HttpRequest.BodyPublishers.ofString(prefix + args + "}}")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, failed.statusCode(), failed.body());
            assertTrue(failed.body().contains("DISCOVERY_UNAVAILABLE"), failed.body());
            assertFalse(failed.body().contains("private-fixture-detail"));
            assertNotNull(correlation.get());
            assertEquals(1, calls.get());
        }
    }

    @Test void gracefulCloseRejectsNewRequestsAndWaitsForAcceptedTool() throws Exception {
        var config = policy(freePort());
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var listener = McpListener.start(config, identity, verifier, (caller, bytes, id) -> {
            entered.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Fixture timed out");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Fixture interrupted", interrupted);
            }
            throw new IllegalStateException("Fixture completed");
        });
        try {
            String body = """
                    {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"semantic_search","_meta":{
                    "io.modelcontextprotocol/protocolVersion":"2026-07-28",
                    "io.modelcontextprotocol/clientInfo":{"name":"fixture","version":"1"},
                    "io.modelcontextprotocol/clientCapabilities":{}},"arguments":{
                    "composition":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                    "capability":"urn:fixture:search"}}}
                    """;
            var request = HttpRequest.newBuilder(uri(config))
                    .header("Authorization", "Bearer " + credential(config, "machine"))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("Mcp-Method", "tools/call")
                    .header("Mcp-Name", "semantic_search")
                    .header("MCP-Protocol-Version", VERSION)
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            var accepted = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var closed = CompletableFuture.runAsync(listener::close);
            var metadata = HttpRequest.newBuilder(URI.create("https://127.0.0.1:" + config.port()
                    + "/.well-known/oauth-protected-resource" + config.endpoint())).GET().build();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean denied = false;
            while (System.nanoTime() < deadline) {
                if (client.send(metadata, HttpResponse.BodyHandlers.discarding()).statusCode() == 503) {
                    denied = true;
                    break;
                }
            }
            assertTrue(denied, "MCP graceful admission did not close");
            assertFalse(closed.isDone(), "Listener closed before the accepted handler completed");
            release.countDown();
            assertEquals(200, accepted.get(5, TimeUnit.SECONDS).statusCode());
            closed.get(5, TimeUnit.SECONDS);
            listener.close();
        } finally {
            release.countDown();
            listener.close();
        }
    }

    @Test void jettyGracefulHandlerTracksAsyncResponseCompletion() throws Exception {
        var config = policy(freePort());
        var server = McpListener.httpsServer(config, identity);
        var context = new ServletContextHandler();
        context.setContextPath("/");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        context.addServlet(new ServletHolder(new jakarta.servlet.http.HttpServlet() {
            @Override protected void doGet(jakarta.servlet.http.HttpServletRequest request,
                    jakarta.servlet.http.HttpServletResponse response) {
                var async = request.startAsync();
                async.setTimeout(0);
                async.start(() -> {
                    entered.countDown();
                    try {
                        if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Fixture timed out");
                        response.getWriter().write("complete");
                    } catch (Exception failure) {
                        async.complete();
                        return;
                    }
                    async.complete();
                });
            }
        }), "/mcp");
        var graceful = new GracefulHandler(context);
        server.setHandler(graceful);
        try {
            server.start();
            var request = HttpRequest.newBuilder(uri(config)).GET().build();
            var accepted = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var drained = graceful.shutdown();
            assertFalse(drained.isDone());
            assertEquals(503, client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
            release.countDown();
            assertEquals("complete", accepted.get(5, TimeUnit.SECONDS).body());
            drained.get(5, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            for (var connector : server.getConnectors()) connector.stop();
            server.stop();
            server.destroy();
        }
    }

    @Test void jettyGracefulHandlerRetainsDisconnectedServletWork() throws Exception {
        var config = policy(freePort());
        var server = McpListener.httpsServer(config, identity);
        var context = new ServletContextHandler();
        context.setContextPath("/");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        context.addServlet(new ServletHolder(new jakarta.servlet.http.HttpServlet() {
            @Override protected void doGet(jakarta.servlet.http.HttpServletRequest request,
                    jakarta.servlet.http.HttpServletResponse response) throws IOException {
                entered.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS)) throw new IOException("Fixture timed out");
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Fixture interrupted", interrupted);
                }
                response.getWriter().write("complete");
            }
        }), "/mcp");
        var graceful = new GracefulHandler(context);
        server.setHandler(graceful);
        try {
            server.start();
            var request = HttpRequest.newBuilder(uri(config)).GET().build();
            var abandoned = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            abandoned.cancel(true);
            var drained = graceful.shutdown();
            assertFalse(drained.isDone(), "Disconnect released a still-running servlet");
            release.countDown();
            drained.get(5, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            for (var connector : server.getConnectors()) connector.stop();
            server.stop();
            server.destroy();
        }
    }

    @Test void responseBudgetCountsSerializedUtf8BeforeCommit() throws Exception {
        var config = policy(freePort());
        var server = McpListener.httpsServer(config, identity);
        var context = new ServletContextHandler();
        context.setContextPath("/");
        context.addFilter(new org.eclipse.jetty.ee11.servlet.FilterHolder(new McpAdmission(config, verifier)),
                "/*", java.util.EnumSet.allOf(jakarta.servlet.DispatcherType.class));
        // Exercise the post-serialization boundary independently of semantic test data.
        context.addServlet(new ServletHolder(new jakarta.servlet.http.HttpServlet() {
            @Override protected void doPost(jakarta.servlet.http.HttpServletRequest req,
                    jakarta.servlet.http.HttpServletResponse res) throws IOException {
                res.getWriter().write("\u00e9".repeat(Integer.parseInt(req.getHeader("Test-Count"))));
            }
        }), config.endpoint());
        server.setHandler(context);
        try {
            server.start();
            var builder = HttpRequest.newBuilder(uri(config))
                    .header("Authorization", "Bearer " + credential(config, "machine"))
                    .POST(HttpRequest.BodyPublishers.noBody());
            for (String method : java.util.List.of("tools/list", "tools/call")) {
                int limit = method.equals("tools/call") ? 262144 : 65536;
                builder.setHeader("Mcp-Method", method);
                for (int extra = 0; extra <= 1; extra++) {
                    var request = builder.setHeader("Test-Count", Integer.toString(limit / 2 + extra)).build();
                    var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
                    assertEquals(extra == 0 ? 200 : 503, response.statusCode());
                    assertEquals(extra == 0 ? limit : 0, response.body().length);
                }
            }
        } finally {
            server.setStopTimeout(0);
            server.stop();
            server.destroy();
        }
    }

    @Test void modernServlet() throws Exception {
        var config = policy(freePort());
        var server = McpListener.httpsServer(config, identity);
        var sdk = McpServer.builder().serverInfo(Implementation.builder("fixture", "1").build()).build();
        var context = new ServletContextHandler();
        context.setContextPath("/");
        // Observe the request manager boundary without registering a test tool.
        var observed = new java.util.concurrent.atomic.AtomicReference<Object>();
        var manager = (McpRequestManager) java.lang.reflect.Proxy.newProxyInstance(
                McpRequestManager.class.getClassLoader(), new Class<?>[]{McpRequestManager.class},
                (proxy, method, args) -> {
                    observed.set(((McpTransportContext) args[0]).get("fixture"));
                    return method.invoke(sdk, args);
                });
        var validator = DefaultServerTransportSecurityValidator.builder()
                .allowedHost(uri(config).getAuthority()).allowedOrigin("https://trusted.example").build();
        var transport = HttpServletMcpTransport.builder(manager).endpoint("/mcp").maxRequestSize(4096)
                .httpHeaderValidator(validator)
                .contextExtractor(request -> McpTransportContext.create(java.util.Map.of("fixture", request.getMethod())))
                .build();
        context.addServlet(new ServletHolder(transport), "/mcp");
        server.setHandler(context);
        try {
            server.start();
            String body = """
                    {"jsonrpc":"2.0","id":1,"method":"server/discover","params":{"_meta":{
                    "io.modelcontextprotocol/protocolVersion":"2026-07-28",
                    "io.modelcontextprotocol/clientInfo":{"name":"fixture","version":"1"},
                    "io.modelcontextprotocol/clientCapabilities":{}}}}
                    """;
            for (int i = 0; i < 2; i++) {
                var response = send(config, VERSION, "server/discover", body);
                assertEquals(200, response.statusCode(), response.body());
                assertEquals("POST", observed.get());
                assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));
                assertTrue(response.body().contains("fixture"), response.body());
                assertTrue(response.body().contains(VERSION), response.body());
                assertTrue(response.headers().firstValue("Mcp-Session-Id").isEmpty());
            }
            assertTrue(send(config, VERSION, "tools/list", body).body().contains("-32020"));
            assertTrue(send(config, "1900-01-01", "server/discover",
                    body.replace(VERSION, "1900-01-01")).body().contains("error"));
            assertTrue(send(config, VERSION, "server/discover", "{").statusCode() >= 400);
            var otherHost = URI.create("https://localhost:" + config.port() + "/mcp");
            var hostRequest = HttpRequest.newBuilder(otherHost).expectContinue(true).POST(HttpRequest.BodyPublishers.ofString(body)).build();
            assertEquals(421, client.send(hostRequest, HttpResponse.BodyHandlers.ofString()).statusCode());
            var originRequest = HttpRequest.newBuilder(uri(config)).expectContinue(true).header("Origin", "https://unknown.example")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            assertEquals(403, client.send(originRequest, HttpResponse.BodyHandlers.ofString()).statusCode());
            var wrongType = HttpRequest.newBuilder(uri(config)).expectContinue(true).header("Content-Type", "text/plain")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            assertEquals(415, client.send(wrongType, HttpResponse.BodyHandlers.ofString()).statusCode());
            var delete = HttpRequest.newBuilder(uri(config)).DELETE().build();
            assertEquals(405, client.send(delete, HttpResponse.BodyHandlers.ofString()).statusCode());
        } finally {
            transport.closeGracefully();
            sdk.closeGracefully();
            server.setStopTimeout(0);
            server.stop();
            server.destroy();
        }
    }
}
