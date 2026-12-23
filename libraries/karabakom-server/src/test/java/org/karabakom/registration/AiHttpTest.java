// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.jupiter.api.Assertions.*;

/** Disposable HTTP listener checks the actual wire contract without external DNS or providers. */
final class AiHttpTest {
    @Test void inferenceRequiresExplicitMigration(@TempDir Path temp) throws Exception {
        String base = "http://gateway.example:8000/v1";
        String row = "custom " + base + " qwen4 local 127.0.0.1 - qwen4 none max_tokens";
        Path file = temp.resolve("grants");
        String property = "karabakom.ai.grants";
        String prior = System.setProperty(property, file.toString());
        try {
            for (String suffix : List.of("", " deny", " 0", " 1", " 100000")) {
                Files.writeString(file, row + suffix);
                var legacy = AiGrant.read("custom", base, "qwen4", "local");
                assertFalse(legacy.inferenceAllowed());
                assertEquals("POLICY", new AiTransport().run("inference", "custom", base, "qwen4", "local",
                        legacy.fingerprint(), new byte[0], () -> fail("Denied before transmission")).outcome());
                Files.writeString(file, row + " allow=org/model");
                var migrated = AiGrant.read("custom", base, "qwen4", "local");
                assertTrue(migrated.inferenceAllowed());
                assertEquals("org/model", migrated.responseModel());
                assertEquals(List.of("qwen4"), migrated.catalog());
                assertNotEquals(legacy.fingerprint(), migrated.fingerprint());
                assertEquals("POLICY", new AiTransport().run("inference", "custom", base, "qwen4", "local",
                        legacy.fingerprint(), new byte[0], () -> fail("Stale binding")).outcome());
            }
            for (String invalid : List.of("allow=", "allow=*", "allow=a,b", "allow=../x", "true", "-1", "100001")) {
                Files.writeString(file, row + " " + invalid);
                assertThrows(IllegalArgumentException.class, () -> AiGrant.read("custom", base, "qwen4", "local"));
            }
        } finally {
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property, prior);
        }
    }

    @Test void catalog(@TempDir Path temp) throws Exception {
        String catalog = """
                {
                  "object": "list",
                  "data": [
                    {
                      "id": "qwen4",
                      "name": "qwen4",
                      "object": "model",
                      "created": 1797870908,
                      "owned_by": "RadixArk"
                    },
                    {
                      "id": "BAAI/bge-m3",
                      "name": "BAAI/bge-m3",
                      "object": "model",
                      "created": 1797870908,
                      "owned_by": "BAAI"
                    }
                  ]
                }
                """;
        var address = InetAddress.ofLiteral("127.0.0.1");
        var server = HttpServer.create(new InetSocketAddress(address, 0), 0);
        String authority = "gateway.example:" + server.getAddress().getPort();
        String base = "http://" + authority + "/v1";
        var responses = new ArrayDeque<String>();
        responses.add(catalog);
        responses.add(catalog);
        responses.add(catalog.replace("\"id\": \"qwen4\"", "\"id\": \"other\""));
        responses.add(catalog.replace("BAAI/bge-m3", "../bad"));
        server.createContext("/", exchange -> {
            try (exchange) {
                var headers = exchange.getRequestHeaders();
                var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                names.addAll(headers.keySet());
                if (!names.equals(Set.of("Host", "Accept", "Connection"))
                        || !authority.equals(headers.getFirst("Host"))
                        || !exchange.getRequestURI().toString().equals("/v1/models")
                        || !exchange.getRequestMethod().equals("GET")) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }
                byte[] reply = responses.remove().getBytes(US_ASCII);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, reply.length);
                exchange.getResponseBody().write(reply);
            }
        });
        String property = "karabakom.ai.grants";
        Path grants = temp.resolve("grants");
        Files.writeString(grants, "custom " + base + " qwen4 local 127.0.0.1 - qwen4 none max_tokens deny");
        String prior = System.setProperty(property, grants.toString());
        server.start();
        try {
            String fingerprint = AiTransport.binding("custom", base, "qwen4", "local");
            var results = new ArrayList<AiTransport.Result>();
            for (String op : List.of("connection", "models", "models", "models")) {
                var result = new AiTransport().run(op, "custom", base, "qwen4", "local",
                        fingerprint, new byte[0], () -> true);
                results.add(result);
            }
            assertEquals(List.of(
                    new AiTransport.Result("OK", List.of()),
                    new AiTransport.Result("OK", List.of("qwen4")),
                    new AiTransport.Result("OK", List.of()),
                    new AiTransport.Result("CATALOG_INVALID", List.of())), results);
        } finally {
            server.stop(0);
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property, prior);
        }
    }

    @Test void loopback(@TempDir Path temp) throws Exception {
        probe(temp, InetAddress.ofLiteral("127.0.0.1"), "local");
    }

    @Test void privateGateway(@TempDir Path temp) throws Exception {
        var address = NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(ip -> ip instanceof Inet4Address && ip.isSiteLocalAddress()).findFirst().orElse(null);
        Assumptions.assumeTrue(address != null, "Needs a local private interface");
        probe(temp, address, "private");
    }

    private static void probe(Path temp, InetAddress address, String zone) throws Exception {
        var requests = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress(address, 0), 0);
        String authority = "ai.example:" + server.getAddress().getPort();
        String base = "http://" + authority + "/v1";
        server.createContext("/", exchange -> {
            try (exchange) {
                var headers = exchange.getRequestHeaders();
                int count = requests.incrementAndGet();
                var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                names.addAll(headers.keySet());
                if (!names.equals(Set.of("Host", "Accept", "Connection", "Content-Type", "Content-Length"))
                        || !authority.equals(headers.getFirst("Host"))
                        || !exchange.getRequestURI().toString().equals("/v1/chat/completions")
                        || !exchange.getRequestMethod().equals("POST")
                        || !new String(exchange.getRequestBody().readNBytes(512), US_ASCII).contains("Return exactly OK")) {
                    exchange.sendResponseHeaders(401, -1);
                } else if (count == 2) {
                    exchange.getResponseHeaders().set("Location", "/redirect");
                    exchange.sendResponseHeaders(307, -1);
                } else {
                    byte[] reply = "{\"choices\":[{\"message\":{\"content\":\"OK\"}}]}".getBytes(US_ASCII);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, reply.length);
                    exchange.getResponseBody().write(reply);
                }
            }
        });
        Path grants = temp.resolve("grants");
        String rule = address.isLoopbackAddress() ? "127.0.0.1" : "dns:" + address.getHostAddress() + "/32";
        String row = "custom " + base + " fixture " + zone + " " + rule + " - fixture none max_tokens allow";
        String property = "karabakom.ai.grants";
        String prior = System.setProperty(property, grants.toString());
        server.start();
        try {
            for (String invalid : List.of("", row.replace(" none ", " bearer "), row + " " + "0".repeat(64),
                    row.replace(rule, "169.254.169.254"), row.replace(rule, "8.8.8.8"))) {
                Files.writeString(grants, invalid);
                assertThrows(IllegalArgumentException.class, () -> AiTransport.binding("custom", base, "fixture", zone));
            }
            Files.writeString(grants, row);
            String fingerprint = AiTransport.binding("custom", base, "fixture", zone);
            AiDestination.Resolver resolver = host -> new InetAddress[]{address};
            assertEquals("POLICY", new AiTransport(resolver).run("inference", "custom", base, "fixture", zone,
                    fingerprint, new byte[]{42}, () -> true).outcome());
            for (String outcome : List.of("OK", "REJECTED"))
                assertEquals(outcome, new AiTransport(resolver).run("inference", "custom", base, "fixture", zone,
                        fingerprint, new byte[0], () -> true).outcome());
            if (!address.isLoopbackAddress()) {
                var rebound = new AiTransport(host -> new InetAddress[]{address, InetAddress.ofLiteral("8.8.8.8")});
                assertEquals("POLICY", rebound.run("inference", "custom", base, "fixture", zone, fingerprint,
                        new byte[0], () -> true).outcome());
            }
            Files.writeString(grants, row.replace(" allow", " deny"));
            assertEquals("POLICY", new AiTransport(resolver).run("inference", "custom", base, "fixture", zone,
                    fingerprint, new byte[0], () -> true).outcome());
            assertEquals(2, requests.get());
        } finally {
            server.stop(0);
            if (prior == null) System.clearProperty(property);
            else System.setProperty(property, prior);
        }
    }
}
