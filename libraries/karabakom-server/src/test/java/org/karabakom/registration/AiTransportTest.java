// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic in-memory HTTP peers exercise codecs and framing without dialing any network. */
final class AiTransportTest {
    private static AiGrant grant(String id) {
        var p = AiPresets.get(id);
        return new AiGrant(p, URI.create("https://ai.example/v1"), "fixture", null, null, "",
                List.of("fixture"), id.equals("custom") ? "api-key" : p.auth(),
                id.equals("custom") ? "max_tokens" : p.cap(), true, "fixture", "test", null, false);
    }

    private static AiTransport.Result exchange(String wire, boolean list) throws Exception {
        return AiTransport.receive(new ByteArrayInputStream(wire.getBytes(StandardCharsets.US_ASCII)),
                grant("custom"), list, list);
    }

    @Test void semanticEnvelopeRequiresCompleteSingleAnswerAndExactUsage() throws Exception {
        var g = grant("custom");
        String json = """
                {"model":"fixture","usage":{"prompt_tokens":42,"completion_tokens":12},
                 "choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"[]"}}]}
                """;
        try (var credential = AiCredential.decode(AiCredential.encode("fixture-token",null))) {
            assertTrue(AiCodec.reflectsCredential("[{\"explanation\":\"echo fixture-\\u0074oken\"}]",credential));
            assertFalse(AiCodec.reflectsCredential("[{\"explanation\":\"public fact\"}]",credential));
            assertFalse(AiCodec.reflectsCredential("[{\"confidence\":0.95}]",credential));
        }
        assertEquals("[]",AiCodec.semanticReply(g,json.getBytes(StandardCharsets.UTF_8),512).json());
        for (String invalid : List.of(json.replace("stop","length"),json.replace("fixture","unlisted"),
                json.replace("assistant","tool"),json.replace("12","513"),json.replace("42","null"),
                json.replace("\"role\"","\"reasoning\":\"private\",\"role\""),
                json.replace("\"content\"","\"content\":\"x\",\"content\""),json+"{}"))
            assertThrows(IOException.class,() -> AiCodec.semanticReply(g,invalid.getBytes(StandardCharsets.UTF_8),512));
    }

    @Test void structuredSemanticChatUsesBoundedScoresAndIgnoresOnlyNullExtensions() throws Exception {
        var g = grant("custom");
        var request = new org.karabakom.registry.SemanticClassification.Request("fixed","""
                [{"target":"t0","candidates":{"t0c0":[],"t0c1":[]}},{"target":"t1","candidates":{"t1c0":[]}}]
                """,512,Long.MAX_VALUE);
        var body = com.google.gson.JsonParser.parseString(new String(AiCodec.semanticBody(g,request),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertFalse(body.has("chat_template_kwargs"));
        assertEquals(512,body.get("max_tokens").getAsInt());
        var format = body.getAsJsonObject("response_format").getAsJsonObject("json_schema");
        assertTrue(format.get("strict").getAsBoolean());
        var schema = format.getAsJsonObject("schema");
        assertFalse(schema.get("items").getAsBoolean());
        assertEquals(2,schema.get("minItems").getAsInt());
        assertEquals(2,schema.get("maxItems").getAsInt());
        var positions = schema.getAsJsonArray("prefixItems");
        assertEquals(2,positions.size());
        var choices = positions.get(0).getAsJsonObject().getAsJsonArray("anyOf");
        var item = choices.get(0).getAsJsonObject();
        var props = item.getAsJsonObject("properties");
        assertEquals("[\"t0c0\",\"t0c1\"]",props.getAsJsonObject("candidate").get("enum").toString());
        assertEquals("[\"t0\"]",props.getAsJsonObject("target").get("enum").toString());
        assertFalse(positions.get(1).toString().contains("t0c"));
        assertTrue(positions.get(1).toString().contains("t1c0"));
        var abstain = choices.get(1).getAsJsonObject().getAsJsonObject("properties");
        assertEquals("[\"\"]",abstain.getAsJsonObject("candidate").get("enum").toString());
        assertEquals("null",abstain.getAsJsonObject("confidence").get("type").getAsString());
        assertFalse(item.get("additionalProperties").getAsBoolean());
        assertTrue(item.getAsJsonArray("required").contains(new com.google.gson.JsonPrimitive("confidence")));
        var score = item.getAsJsonObject("properties").getAsJsonObject("confidence");
        assertEquals(0,score.get("minimum").getAsInt());
        assertEquals(1,score.get("maximum").getAsInt());
        String valid = """
                {"model":"fixture","usage":{"prompt_tokens":42,"completion_tokens":12},"metrics":null,
                 "choices":[{"finish_reason":"stop","weight_versions":null,"logprobs":null,
                 "message":{"role":"assistant","content":"[]","reasoning":null}}]}
                """;
        assertEquals("[]",AiCodec.semanticReply(g,valid.getBytes(StandardCharsets.UTF_8),512).json());
        for (String key : List.of("reasoning","metrics","weight_versions","logprobs")) {
            String bad = valid.replace(key+"\":null",key+"\":1");
            assertThrows(IOException.class,() -> AiCodec.semanticReply(g,bad.getBytes(StandardCharsets.UTF_8),512));
        }
    }

    @Test void chatAllowsOnlyNullTelemetryAndRejectsTruncation() throws Exception {
        String json = """
                {"metrics":null,"prompt_logprobs":null,"prompt_token_ids":null,"prompt_text":null,
                 "kv_transfer_params":null,"ec_transfer_params":null,"choices":[{"routed_experts":null,
                 "weight_versions":null,"finish_reason":"stop","message":{"content":"OK","reasoning":null}}]}
                """;
        var g = grant("custom");
        assertTrue(AiCodec.decode(g, json.getBytes(StandardCharsets.UTF_8), false).models().isEmpty());
        for (String invalid : List.of(json.replace("stop", "length"), json.replace("OK", ""),
                json.replace("routed_experts\":null", "routed_experts\":0"),
                json.replace("metrics", "unknown"), json.replace("null", "false"), json.replace("null", "0"),
                json.replace("null", "[]"), json.replace("null", "{}"), json.replace("null", "\"text\""))) {
            assertThrows(IOException.class, () -> AiCodec.decode(g, invalid.getBytes(StandardCharsets.UTF_8), false));
        }
    }

    @Test void responseIdentityAndTokenBounds() throws Exception {
        var g = grant("custom");
        String json = """
                {"model":"fixture","usage":{"prompt_tokens":4096,"completion_tokens":8},
                 "choices":[{"message":{"content":"OK"}}]}
                """;
        var result = AiCodec.decode(g, json.getBytes(StandardCharsets.UTF_8), false);
        assertEquals("fixture", result.responseModel());
        assertEquals(4096, result.inputTokens());
        assertEquals(8, result.outputTokens());
        var mismatch = AiCodec.decode(g, json.replace("fixture", "different").getBytes(StandardCharsets.UTF_8), false);
        assertEquals("PROTOCOL", mismatch.outcome());
        assertNull(mismatch.responseModel());
        assertEquals(8, mismatch.outputTokens());
        for (String invalid : List.of(json.replace("4096", "-1"),
                json.replace("4096", "false"), json.replace("4096", "\"1\""))) {
            assertThrows(IOException.class, () -> AiCodec.decode(g, invalid.getBytes(StandardCharsets.UTF_8), false));
        }
        for (String excessive : List.of(json.replace("4096", "4097"), json.replace(":8", ":9")))
            assertEquals("PROTOCOL", AiCodec.decode(g, excessive.getBytes(StandardCharsets.UTF_8), false).outcome());
    }

    @Test void boundedFixedMessagesAcrossProfiles() throws Exception {
        assertEquals(12, AiPresets.all().size());
        for (var profile : AiPresets.all()) {
            var g = grant(profile.id());
            if (!profile.implemented()) {
                assertEquals("bedrock", profile.id());
                assertThrows(IllegalArgumentException.class, () -> AiCodec.body(g));
                continue;
            }
            var output = new ByteArrayOutputStream();
            AiTransport.send(output, g, false, "synthetic".getBytes(StandardCharsets.US_ASCII));
            String wire = output.toString(StandardCharsets.US_ASCII);
            assertTrue(wire.contains("Return exactly OK"));
            assertTrue(wire.contains("\"" + g.cap() + "\":8"));
            String header = switch (profile.id()) {
                case "azure", "custom" -> "api-key: ";
                case "anthropic" -> "anthropic-version: 2023-06-01\r\nx-api-key: ";
                case "gemini" -> "x-goog-api-key: ";
                default -> "Authorization: Bearer ";
            };
            assertTrue(wire.contains("\r\n" + header + "synthetic\r\n\r\n"));
            String path = switch (profile.id()) {
                case "anthropic" -> "messages";
                case "gemini" -> "models/fixture:generateContent";
                case "ollama" -> "chat";
                default -> "chat/completions";
            };
            assertTrue(wire.startsWith("POST /v1/" + path + " HTTP/1.1\r\n"));
            String json = switch (profile.id()) {
                case "anthropic" -> "{\"content\":[{\"text\":\"OK\"}]}";
                case "gemini" -> "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"OK\"}]}}]}";
                case "ollama" -> "{\"message\":{\"content\":\"OK\"}}";
                default -> "{\"choices\":[{\"message\":{\"content\":\"OK\"}}]}";
            };
            assertTrue(AiCodec.decode(g, json.getBytes(StandardCharsets.UTF_8), false).models().isEmpty());
            assertThrows(IOException.class, () -> AiCodec.decode(g,
                    json.replace("OK", "synthetic").getBytes(StandardCharsets.UTF_8), false));
            if (profile.discovery()) {
                output.reset();
                AiTransport.send(output, g, true, "synthetic".getBytes(StandardCharsets.US_ASCII));
                assertTrue(output.toString(StandardCharsets.US_ASCII).startsWith("GET /v1/models HTTP/1.1"));
            }
        }
    }

    @Test void rejectsUntrustedHeadersAddressesAndBases() {
        for (String address : List.of("127.0.0.1", "169.254.169.254", "168.63.129.16", "100.100.100.200",
                "::ffff:127.0.0.1", "198.18.0.1", "224.1.1.1", "0.0.0.0", "10.1.2.3"))
            assertThrows(IllegalArgumentException.class, () -> AiGrant.address(address, "public"));
        assertEquals("10.1.2.3", AiGrant.address("10.1.2.3", "private").getHostAddress());
        assertThrows(IllegalArgumentException.class,
                () -> AiPresets.validate("custom", "http://ai.example", "test", "public"));
        for (String base : List.of("https://127.0.0.1", "https://a@ai.example",
                "https://ai.example/../v1", "https://ai.example/%2f", "https://ai.example?x=y",
                "https://metadata.google.internal", "https://ai.example:0", "https://ai.example#f"))
            assertThrows(IllegalArgumentException.class, () -> AiPresets.validate("custom", base, "test", "private"));
        assertThrows(IllegalArgumentException.class, () -> AiTransport.send(new ByteArrayOutputStream(),
                grant("azure"), false, "invalid\r\n".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test void filtersReflectionAndRejectsBadFraming() throws Exception {
        String head = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n";
        String json = "{\"data\":[{\"id\":\"synthetic\"},{\"id\":\"fixture\"}]}";
        String wire = head + "Transfer-Encoding: chunked\r\n\r\n" + Integer.toHexString(json.length())
                + "\r\n" + json + "\r\n0\r\n\r\n";
        assertEquals(List.of("fixture"), exchange(wire, true).models());
        assertEquals("PROTOCOL", exchange(head + "Content-Length: 262145\r\n\r\n", true).outcome());
        assertEquals("PROTOCOL", exchange(wire.replace("Transfer", "Content-Length: 1\r\nTransfer"), true).outcome());
        assertEquals("PROTOCOL", exchange(wire.replace("Transfer", "Content-Encoding: gzip\r\nTransfer"), true).outcome());
        assertEquals("REJECTED", exchange("HTTP/1.1 302 Found\r\n", false).outcome());
        assertEquals("AUTHENTICATION", exchange("HTTP/1.1 401 Error\r\n", false).outcome());
        assertEquals("RATE_LIMIT", exchange("HTTP/1.1 429 Error\r\n", false).outcome());
        assertEquals("UNAVAILABLE", exchange("HTTP/1.1 503 Error\r\n", false).outcome());
        assertEquals("TIMEOUT", exchange("HTTP/1.1 504 Error\r\n", false).outcome());
        assertThrows(IOException.class, () -> AiCodec.decode(grant("openai"),
                "{\"data\":[],\"data\":[]}".getBytes(StandardCharsets.UTF_8), true));
        assertThrows(IOException.class, () -> AiCodec.decode(grant("openai"),
                "{\"data\":[],\"additional\":[]}".getBytes(StandardCharsets.UTF_8), true));
    }
}
