// SPDX-License-Identifier: Apache-2.0
package org.karabakom.consumer;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;
import javax.net.ssl.*;
import org.karabakom.consumer.Models.*;

/** Authenticated read-only client. Use one fixed endpoint and audience per client.
 * Supply a current access token on each call and close the client after use. */
public final class ConsumerClient implements AutoCloseable {
    private static final String VERSION = "2026-07-28";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final URI endpoint;
    private final Supplier<String> tokens;
    private final Duration timeout;
    private final boolean mcp;
    private final HttpClient http;

    /** Connect to an exact MCP resource for search, descriptions and concepts. */
    public static ConsumerClient mcp(URI resource, Supplier<String> tokens, Duration timeout) {
        return new ConsumerClient(resource, tokens, timeout, true);
    }

    /** Connect to an HTTPS REST origin for search using an installation-audience token. */
    public static ConsumerClient rest(URI origin, Supplier<String> tokens, Duration timeout) {
        return new ConsumerClient(origin, tokens, timeout, false);
    }

    private ConsumerClient(URI uri, Supplier<String> tokens, Duration timeout, boolean mcp) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535
                || (!mcp && !Set.of("", "/").contains(uri.getRawPath())))
            throw new IllegalArgumentException("Expected an HTTPS MCP resource or REST origin");
        this.endpoint = mcp ? uri : uri.resolve("/api/v1/discovery/search");
        this.tokens = Objects.requireNonNull(tokens);
        this.timeout = timeout;
        this.mcp = mcp;
        var tls = new SSLParameters();
        tls.setEndpointIdentificationAlgorithm("HTTPS");
        http = HttpClient.newBuilder().connectTimeout(timeout).sslParameters(tls)
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    /** Preserve server order and visibility in all three result groups. */
    public Response search(Search request) throws ConsumerException, InterruptedException {
        var result = call("semantic_search", request, Response.class);
        if (!request.composition().equals(result.composition())) throw invalid();
        return result;
    }

    /** Read one exact revision using MCP and describe:read. */
    public DetailOutput describe(DetailInput request) throws ConsumerException, InterruptedException {
        var result = call("semantic_describe", request, DetailOutput.class);
        if (result.kind() != request.kind() || !result.iri().equals(request.iri())) throw invalid();
        return result;
    }

    /** Resolve concepts and composition using MCP and concepts:read. */
    public ConceptOutput concepts(ConceptInput request) throws ConsumerException, InterruptedException {
        return call("semantic_concepts", request, ConceptOutput.class);
    }

    private <T> T call(String tool, Object input, Class<T> type) throws ConsumerException, InterruptedException {
        Objects.requireNonNull(input);
        if (!mcp && type != Response.class) throw new IllegalStateException("Operation requires MCP");
        var builder = HttpRequest.newBuilder(endpoint).timeout(timeout).header("Content-Type", "application/json");
        String id = UUID.randomUUID().toString();
        Object body = input;
        if (mcp) {
            var meta = Map.of("io.modelcontextprotocol/protocolVersion", VERSION,
                    "io.modelcontextprotocol/clientInfo", Map.of("name", "karabakom-consumer-sdk", "version", "0.1.0-SNAPSHOT"),
                    "io.modelcontextprotocol/clientCapabilities", Map.of());
            body = Map.of("jsonrpc", "2.0", "id", id, "method", "tools/call",
                    "params", Map.of("name", tool, "arguments", input, "_meta", meta));
            builder.header("Mcp-Method", "tools/call").header("Mcp-Name", tool)
                    .header("MCP-Protocol-Version", VERSION).header("Accept", "application/json, text/event-stream");
        } else builder.header("Accept", "application/json");
        String token = tokens.get();
        if (token == null || !token.matches("[A-Za-z0-9._~+/-]+=*"))
            throw new IllegalArgumentException("Expected a bearer token");
        var request = builder.header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body))).build();
        try {
            var reply = http.send(request, HttpResponse.BodyHandlers.limiting(
                    HttpResponse.BodyHandlers.ofByteArray(), 4L * 1024 * 1024));
            return decode(reply.statusCode(), reply.headers().firstValue("Content-Type").orElse(""),
                    reply.body(), mcp ? id : null, type);
        } catch (ConsumerException failure) {
            throw failure;
        } catch (HttpTimeoutException failure) {
            throw new ConsumerException("TIMEOUT", 0);
        } catch (SSLException failure) {
            throw new ConsumerException("TLS_ERROR", 0);
        } catch (IOException failure) {
            throw new ConsumerException("TRANSPORT_ERROR", 0);
        }
    }

    static <T> T decode(int status, String media, byte[] bytes, String id, Class<T> type) throws ConsumerException {
        JsonObject envelope;
        try {
            if (!media.split(";", 2)[0].strip().equalsIgnoreCase("application/json"))
                throw new IllegalArgumentException();
            var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
            envelope = Objects.requireNonNull(JSON.fromJson(text.toString(), JsonObject.class));
        } catch (RuntimeException | java.nio.charset.CharacterCodingException failure) {
            throw new ConsumerException(status == 200 ? "INVALID_RESPONSE" : "HTTP_ERROR", status);
        }
        if (status != 200) throw new ConsumerException(code(envelope.get("code"), "HTTP_ERROR"), status);
        try {
            if (id != null) {
                if (!new JsonPrimitive(id).equals(envelope.get("id"))
                        || !new JsonPrimitive("2.0").equals(envelope.get("jsonrpc"))) throw invalid();
                if (envelope.has("error")) throw new ConsumerException("RPC_ERROR", status);
                var result = envelope.getAsJsonObject("result");
                if (result.has("isError") && !new JsonPrimitive(false).equals(result.get("isError"))) {
                    var first = result.getAsJsonArray("content").get(0).getAsJsonObject();
                    throw new ConsumerException(code(first.get("text"), "TOOL_ERROR"), status);
                }
                envelope = result.getAsJsonObject("structuredContent");
            }
            var value = Objects.requireNonNull(JSON.fromJson(envelope, type));
            // Reject coercion, lost evidence and unknown enum values instead of returning partial results.
            if (!JSON.toJsonTree(value).equals(envelope)) throw invalid();
            return value;
        } catch (RuntimeException failure) {
            throw invalid();
        }
    }

    private static String code(JsonElement field, String fallback) {
        if (field instanceof JsonPrimitive p && p.isString() && p.getAsString().matches("[A-Z][A-Z0-9_]{0,80}"))
            return p.getAsString();
        return fallback;
    }

    private static ConsumerException invalid() { return new ConsumerException("INVALID_RESPONSE", 200); }

    @Override public void close() { http.close(); }
}
