// SPDX-License-Identifier: Apache-2.0
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.HttpClientMcpTransport;
import io.modelcontextprotocol.modern.client.transport.McpHttpRequestCustomizer;
import io.modelcontextprotocol.modern.client.transport.McpHttpStatusException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import tools.jackson.databind.json.JsonMapper;

/**
 * Exercises the packaged HTTPS listener through the official MCP Java client.
 * The probe owns its fixture TLS trust and bearer header; it reads and writes
 * only qualification files and never invokes a discovered provider endpoint.
 */
public final class McpSdkProbe {
    private McpSdkProbe() {}

    /** Runs discovery and the requested tool calls, writing their typed SDK results. */
    public static void main(String[] args) throws Exception {
        if (args.length != 4) throw new IllegalArgumentException("URL, certificate, requests file, output file required");
        String bearer = new String(System.in.readAllBytes()).strip();
        var certificate = CertificateFactory.getInstance("X.509");
        var trust = KeyStore.getInstance(KeyStore.getDefaultType());
        trust.load(null);
        try (var input = Files.newInputStream(Path.of(args[1]))) {
            trust.setCertificateEntry("fixture", certificate.generateCertificate(input));
        }
        var managers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        managers.init(trust);
        var tls = SSLContext.getInstance("TLS");
        tls.init(null, managers.getTrustManagers(), null);
        var json = JsonMapper.builder().build();
        var mapper = new JacksonMcpJsonMapper(json);
        var transport = HttpClientMcpTransport.builder(args[0])
                .customizeClient(client -> client.sslContext(tls))
                .jsonMapper(mapper)
                .requestCustomizer(McpHttpRequestCustomizer.fromSync((request, headers, context) ->
                        headers.set("Authorization", "Bearer " + bearer)))
                .build();
        McpSyncClient client = McpClient.sync(transport)
                .jsonMapper(mapper)
                .clientInfo(McpSchema.Implementation.builder("independent-qualification", "1").build())
                .callTimeout(Duration.ofSeconds(15))
                .build();
        try {
            var discovered = client.discover();
            var tools = client.listTools().list().tools();
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> requests = mapper.readValue(Files.readString(Path.of(args[2])), List.class);
            var results = new ArrayList<McpSchema.CallToolResult>();
            for (var request : requests) {
                @SuppressWarnings("unchecked")
                var arguments = (Map<String, Object>) request.get("arguments");
                results.add(client.tool((String) request.get("name")).arguments(arguments).call());
            }
            Files.writeString(Path.of(args[3]), mapper.writeValueAsString(Map.of(
                    "versions", discovered.supportedVersions(), "tools", tools,
                    "results", results)));
        } catch (RuntimeException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof McpHttpStatusException status) {
                    System.err.println("SDK_HTTP_STATUS " + status.statusCode());
                    break;
                }
            }
            throw failure;
        }
    }
}
