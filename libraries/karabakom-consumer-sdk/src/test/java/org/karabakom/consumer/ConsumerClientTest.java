// SPDX-License-Identifier: Apache-2.0
package org.karabakom.consumer;

import com.google.gson.Gson;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.karabakom.consumer.Models.*;
import static org.junit.jupiter.api.Assertions.*;

class ConsumerClientTest {
    private static final Gson JSON = new Gson();
    private static final URI ORIGIN = URI.create("https://example.test");
    private static final Duration TIMEOUT = Duration.ofSeconds(2);
    private static final String EMPTY = """
            {"composition":"c","snapshot":"s","evaluatedAt":"t","truncated":false,
             "compatible":[],"conditional":[],"rejected":[]}
            """;

    private Response read(int status, String body) throws ConsumerException {
        return ConsumerClient.decode(status, "application/json", body.getBytes(StandardCharsets.UTF_8), null, Response.class);
    }

    @Test void bootstrapPinsRestAndPreservesAuthorizedChoices() throws Exception {
        String index = """
                {"version":"1","authentication":"/api/v1/auth/configuration","rest":{"method":"POST",
                 "scope":"discovery:read","choices":"/api/v1/discovery/choices","search":"/api/v1/discovery/search"}}
                """;
        var type = ConsumerClient.Bootstrap.class;
        var metadata = ConsumerClient.decode(200, "application/json", index.getBytes(StandardCharsets.UTF_8), null, type);
        assertEquals("/api/v1/discovery/choices", metadata.rest().choices());
        for (String invalid : List.of(index.replace("/api/v1/discovery/choices", "https://other.invalid"),
                index.replace("1", "2")))
            assertThrows(ConsumerException.class, () -> ConsumerClient.decode(200, "application/json",
                    invalid.getBytes(StandardCharsets.UTF_8), null, type));
        String choices = """
                {"composition":"%s","snapshot":"s","maxResults":10,"inputs":{},"outputs":{"urn:one":"One"}}
                """.formatted("a".repeat(64));
        var result = ConsumerClient.decode(200, "application/json", choices.getBytes(StandardCharsets.UTF_8),
                null, ConsumerClient.Choices.class);
        assertEquals(Map.of("urn:one", "One"), result.outputs());
        try (var client = ConsumerClient.mcp(ORIGIN, () -> fail("unexpected token"), TIMEOUT)) {
            assertThrows(IllegalStateException.class, client::choices);
        }
    }

    @Test void originAndTimeout() {
        for (var origin : List.of("http://x", "https://x?y", "https://x#y", "https://x/y",
                "https://user@x", "https://x:0", "https://x:65536"))
            assertThrows(IllegalArgumentException.class,
                    () -> ConsumerClient.rest(URI.create(origin), () -> "fixture", TIMEOUT));
        assertThrows(IllegalArgumentException.class, () -> ConsumerClient.mcp(ORIGIN, () -> "x", Duration.ZERO));
    }

    @Test void omittedFalseAndTrueRemainDistinct() {
        var builder = Search.builder().composition("c").capability("urn:cap");
        assertEquals(2, JSON.toJsonTree(builder.build()).getAsJsonObject().size());
        for (boolean input : List.of(false, true)) for (boolean output : List.of(false, true)) {
            var query = builder.requireInputSchema(input).requireOutputSchema(output).includeUnavailable(false).build();
            var wire = JSON.toJsonTree(query).getAsJsonObject();
            assertEquals(input, wire.get("requireInputSchema").getAsBoolean());
            assertEquals(output, wire.get("requireOutputSchema").getAsBoolean());
            assertFalse(wire.get("includeUnavailable").getAsBoolean());
        }
    }

    @Test void listIsolationAndOptionalFields() {
        var fields = new ArrayList<>(List.of(Field.builder().meaning("urn:example").build()));
        var query = Search.builder().composition("c").outputs(fields).inputs(List.of()).build();
        fields.clear();
        assertEquals("urn:example", query.outputs().getFirst().meaning());
        assertTrue(query.inputs().isEmpty());
        assertNull(query.capability());
        assertThrows(UnsupportedOperationException.class, () -> query.outputs().clear());
    }

    @Test void errorsNeverBecomeEmptyResults() {
        for (int status : List.of(302, 401, 403, 429, 503)) {
            var ex = assertThrows(ConsumerException.class,
                    () -> read(status, "{\"code\":\"DENIED\",\"message\":\"private\"}"));
            assertEquals(status, ex.status());
            assertEquals("DENIED", ex.code());
            assertFalse(ex.getMessage().contains("private"));
        }
        assertEquals("HTTP_ERROR", assertThrows(ConsumerException.class, () -> read(503, "private")).code());
    }

    @Test void malformedAndIncompleteResults() throws Exception {
        assertTrue(read(200, EMPTY).compatible().isEmpty());
        for (var body : List.of("{}", "null", "{", EMPTY.replace("false", "\"false\""),
                EMPTY.replace("[]", "[{}]"), EMPTY.replace("[]", "[null]"), EMPTY.replace("[]", "null")))
            assertEquals("INVALID_RESPONSE", assertThrows(ConsumerException.class, () -> read(200, body)).code());
    }

    @Test void rpcCorrelationAndToolFailure() {
        var rpc = """
                {"id":"id","jsonrpc":"2.0","result":{"isError":true,"content":[{"text":"RATE_LIMITED"}]}}
                """.getBytes(StandardCharsets.UTF_8);
        assertEquals("INVALID_RESPONSE", assertThrows(ConsumerException.class, () ->
                ConsumerClient.decode(200, "application/json", rpc, "other", Response.class)).code());
        assertEquals("RATE_LIMITED", assertThrows(ConsumerException.class, () ->
                ConsumerClient.decode(200, "application/json", rpc, "id", Response.class)).code());
    }

    @Test void restDoesNotBorrowMcpCredentials() {
        var count = new AtomicInteger();
        try (var client = ConsumerClient.rest(ORIGIN, () -> { count.incrementAndGet(); return "token"; }, TIMEOUT)) {
            assertThrows(IllegalStateException.class, () -> client.describe(new DetailInput(Kind.CONTRACT, "urn:x")));
            assertEquals(0, count.get());
        }
    }

    @Test void invalidCredentialsBeforeSend() {
        try (var client = ConsumerClient.rest(ORIGIN, () -> "private\r\nheader", TIMEOUT)) {
            var ex = assertThrows(IllegalArgumentException.class, () ->
                    client.search(Search.builder().composition("c").capability("urn:x").build()));
            assertFalse(ex.getMessage().contains("private"));
        }
    }
}
