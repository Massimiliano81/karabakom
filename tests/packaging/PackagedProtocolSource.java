// SPDX-License-Identifier: Apache-2.0
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

/** Independent, bounded fixture serving actual HTTPS OpenAPI, MCP and A2A metadata. */
public final class PackagedProtocolSource {
    private PackagedProtocolSource() {}

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        var address = InetAddress.ofLiteral(args[1]);
        int port = Integer.parseInt(args[2]);
        char[] password = Files.readString(directory.resolve("source-password")).toCharArray();
        var store = KeyStore.getInstance(directory.resolve("source.p12").toFile(), password);
        var managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        managers.init(store, password);
        var tls = SSLContext.getInstance("TLS");
        tls.init(managers.getKeyManagers(), null, null);
        var server = HttpsServer.create(new InetSocketAddress(address, port), 8);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        server.createContext("/openapi", exchange -> {
            if (!"GET".equals(exchange.getRequestMethod()) || !(
                    "Bearer " + System.getenv("CP6_SOURCE_TOKEN")).equals(
                    exchange.getRequestHeaders().getFirst("Authorization"))) {
                exchange.sendResponseHeaders(401, -1);
                exchange.close();
                return;
            }
            reply(exchange, Files.readAllBytes(directory.resolve("openapi.json")));
            System.out.println("SOURCE OpenAPI GET");
        });
        server.createContext("/.well-known/agent-card.json", exchange -> {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }
            reply(exchange, Files.readAllBytes(directory.resolve("a2a.json")));
            System.out.println("SOURCE A2A GET");
        });
        server.createContext("/mcp", exchange -> {
            if (!"POST".equals(exchange.getRequestMethod())
                    || !"2026-07-28".equals(exchange.getRequestHeaders().getFirst("MCP-Protocol-Version"))) {
                exchange.sendResponseHeaders(400, -1);
                exchange.close();
                return;
            }
            var request = JsonParser.parseString(new String(exchange.getRequestBody().readNBytes(8193),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            var method = request.get("method").getAsString();
            var catalog = JsonParser.parseString(Files.readString(directory.resolve("mcp.json"))).getAsJsonObject();
            String page = switch (method) {
                case "server/discover" -> "discover";
                case "tools/list" -> request.getAsJsonObject("params").has("cursor")
                        ? "page1" : "page0";
                default -> throw new IllegalArgumentException("Unsupported fixture MCP method");
            };
            reply(exchange, catalog.get(page).getAsString().getBytes(StandardCharsets.UTF_8));
            System.out.println("SOURCE MCP " + method);
        });
        server.start();
        System.out.println("SOURCE READY");
    }

    private static void reply(com.sun.net.httpserver.HttpExchange exchange, byte[] body) throws java.io.IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        try (var output = exchange.getResponseBody()) { output.write(body); }
    }
}
