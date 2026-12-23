// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.*;
import com.google.gson.stream.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.karabakom.registry.SemanticClassification;

/** Closed non-streaming protocol codecs. Diagnostics keep their fixed prompt and response.
 * Semantic data uses a separate strict chat envelope under independent authority. */
final class AiCodec {
    private static final String TEXT = "Return exactly OK";
    private static final Gson JSON = new Gson();

    static String route(AiGrant g, boolean list) {
        String suffix = list ? "/models" : switch (g.profile().protocol()) {
            case "messages" -> "/messages";
            case "generateContent" -> "/models/" + g.model() + ":generateContent";
            case "ollama" -> "/chat";
            case "chat" -> "/chat/completions";
            default -> throw new IllegalArgumentException();
        };
        return g.base().getRawPath() + suffix;
    }

    static String headers(AiGrant g) {
        return switch (g.auth()) {
            case "bearer" -> "Authorization: Bearer ";
            case "x-api-key" -> "anthropic-version: 2023-06-01\r\nx-api-key: ";
            case "api-key" -> "api-key: ";
            case "x-goog-api-key" -> "x-goog-api-key: ";
            default -> throw new IllegalArgumentException();
        };
    }

    static byte[] body(AiGrant g) {
        var messages = List.of(Map.of("role", "user", "content", TEXT));
        Map<String, ?> request = switch (g.profile().protocol()) {
            case "generateContent" -> Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", TEXT)))),
                    "generationConfig", Map.of(g.cap(), 8));
            case "ollama" -> Map.of("model", g.model(), "messages", messages, "stream", false,
                    "options", Map.of(g.cap(), 8));
            case "chat", "messages" -> Map.of("model", g.model(), "messages", messages, g.cap(), 8, "stream", false);
            default -> throw new IllegalArgumentException();
        };
        return JSON.toJson(request).getBytes(StandardCharsets.UTF_8);
    }

    // Only opaque keys from the registry projection enter the response grammar.
    private static Map<String,Object> semanticSchema(String data) {
        var rows = JsonParser.parseString(data).getAsJsonArray();
        if (rows.isEmpty() || rows.size() > 32) throw new IllegalArgumentException();
        var positions = new ArrayList<Object>();
        for (var element : rows) {
            var row = element.getAsJsonObject();
            String key = "t" + positions.size();
            if (!key.equals(row.get("target").getAsString())) throw new IllegalArgumentException();
            var pool = row.getAsJsonObject("candidates");
            if (pool.size() < 1 || pool.size() > 10) throw new IllegalArgumentException();
            var ids = new ArrayList<String>();
            for (int i = 0; i < pool.size(); i++) {
                String id = key + "c" + i;
                if (!pool.has(id)) throw new IllegalArgumentException();
                ids.add(id);
            }
            positions.add(Map.of("anyOf",List.of(answerShape(key,ids,true),answerShape(key,List.of(""),false))));
        }
        return Map.of("type","array","prefixItems",positions,"items",false,
                "minItems",rows.size(),"maxItems",rows.size());
    }

    private static Map<String,Object> answerShape(String target, List<String> ids, boolean match) {
        var properties = new LinkedHashMap<String,Object>();
        properties.put("target",Map.of("type","string","enum",List.of(target)));
        properties.put("outcome",Map.of("type","string","enum",match ? List.of("MATCH")
                : List.of("AMBIGUOUS","NO_MATCH","INSUFFICIENT_EVIDENCE")));
        properties.put("candidate",Map.of("type","string","enum",ids));
        properties.put("confidence",match ? Map.of("type","number","minimum",0,"maximum",1) : Map.of("type","null"));
        properties.put("explanation",Map.of("type","string","minLength",1,"maxLength",240));
        return Map.of("type","object","additionalProperties",false,"properties",properties,
                "required",List.copyOf(properties.keySet()));
    }

    static byte[] semanticBody(AiGrant g, SemanticClassification.Request request) {
        if (!g.permitsSemantic() || request.maxTokens() < 128
                || request.maxTokens() > 8192 || request.data().length() > 32768
                || request.system().length() > 2048 || System.nanoTime() >= request.deadline())
            throw new IllegalArgumentException();
        var messages = List.of(Map.of("role","system","content",request.system()),
                Map.of("role","user","content",request.data()));
        var schema = semanticSchema(request.data());
        var payload = new LinkedHashMap<String,Object>();
        payload.put("model",g.model());
        payload.put("messages",messages);
        payload.put("stream",false);
        payload.put(g.cap(),request.maxTokens());
        payload.put("temperature",0);
        if (g.anonymousSemantic()) payload.put("chat_template_kwargs",Map.of("enable_thinking",false));
        payload.put("response_format",Map.of("type","json_schema","json_schema",Map.of(
                "name","review","strict",true,"schema",schema)));
        byte[] body = JSON.toJson(payload).getBytes(StandardCharsets.UTF_8);
        if (body.length > 65536) throw new IllegalArgumentException();
        return body;
    }

    static boolean reflectsCredential(String json, AiCredential credential) throws IOException {
        try (var reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            reader.beginArray();
            while (reader.hasNext()) {
                reader.beginObject();
                while (reader.hasNext()) {
                    String field = reader.nextName();
                    if (field.equals("confidence") && reader.peek() == JsonToken.NULL) {
                        reader.nextNull();
                        continue;
                    }
                    if (reader.peek() != JsonToken.STRING
                            && !(field.equals("confidence") && reader.peek() == JsonToken.NUMBER)) return true;
                    if (credential.reflected(reader.nextString())) return true;
                }
                reader.endObject();
            }
            reader.endArray();
            return reader.peek() != JsonToken.END_DOCUMENT;
        } catch (RuntimeException invalid) { throw new IOException(); }
    }

    static SemanticClassification.Reply semanticReply(AiGrant g, byte[] bytes, int limit) throws IOException {
        var utf8 = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
        try (var reader = new JsonReader(new StringReader(utf8.toString()))) {
            reader.setStrictness(Strictness.STRICT);
            var response = parse(reader,0).getAsJsonObject();
            discardNulls(response,"metrics","prompt_logprobs","prompt_token_ids","prompt_text",
                    "kv_transfer_params","ec_transfer_params","service_tier");
            fields(response,"id","object","created","model","choices","usage","system_fingerprint");
            if (reader.peek() != JsonToken.END_DOCUMENT || !new JsonPrimitive(g.responseModel()).equals(response.get("model")))
                throw new IOException();
            var choice = single(response,"choices");
            discardNulls(choice,"routed_experts","weight_versions","stop_reason","token_ids","logprobs");
            fields(choice,"index","message","finish_reason");
            if (!new JsonPrimitive("stop").equals(choice.get("finish_reason"))) throw new IOException();
            var message = choice.getAsJsonObject("message");
            discardNulls(message,"refusal","annotations","reasoning_content","thinking","function_call",
                    "tool_calls","audio","reasoning","images");
            fields(message,"role","content");
            var content = message.getAsJsonPrimitive("content");
            if (!new JsonPrimitive("assistant").equals(message.get("role")) || !content.isString()
                    || content.getAsString().length() > 32768) throw new IOException();
            var usage = response.getAsJsonObject("usage");
            int input = count(usage,"prompt_tokens");
            int output = count(usage,"completion_tokens");
            if (input > 65536 || output > limit || input < 1 || output < 1) throw new IOException();
            return new SemanticClassification.Reply(g.responseModel(),content.getAsString(),true,input,output);
        } catch (RuntimeException invalid) { throw new IOException(); }
    }

    static AiTransport.Result decode(AiGrant g, byte[] bytes, boolean list) throws IOException {
        var utf8 = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
        try (JsonReader reader = new JsonReader(new StringReader(utf8.toString()))) {
            reader.setStrictness(Strictness.STRICT);
            JsonObject response = parse(reader, 0).getAsJsonObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || response.has("error")) throw new IOException();
            if (list) {
                fields(response, "object", "data");
                var ids = new LinkedHashSet<String>();
                var data = response.getAsJsonArray("data");
                if (data.size() > 100) throw new IOException();
                for (var entry : data) {
                    // Display names are metadata. Only exact IDs can match the installation catalog.
                    fields(entry.getAsJsonObject(), "id", "name", "object", "created", "owned_by", "root",
                            "parent", "permission", "max_model_len");
                    var id = entry.getAsJsonObject().getAsJsonPrimitive("id");
                    if (!id.isString() || !AiPresets.modelId(id.getAsString())) throw new IOException();
                    for (String permitted : g.catalog()) if (permitted.equals(id.getAsString())) ids.add(permitted);
                }
                return new AiTransport.Result("OK", List.copyOf(ids));
            }
            JsonElement answer = switch (g.profile().protocol()) {
                case "messages" -> {
                    fields(response, "id", "type", "role", "model", "content", "stop_reason",
                            "stop_sequence", "usage", "container", "context_management");
                    var block = single(response, "content");
                    fields(block, "type", "text", "citations");
                    yield block.get("text");
                }
                case "generateContent" -> {
                    fields(response, "candidates", "usageMetadata", "modelVersion", "responseId",
                            "createTime", "promptFeedback");
                    var candidate = single(response, "candidates");
                    fields(candidate, "content", "finishReason", "index", "safetyRatings", "avgLogprobs");
                    var content = candidate.getAsJsonObject("content");
                    fields(content, "role", "parts");
                    var part = single(content, "parts");
                    fields(part, "text");
                    yield part.get("text");
                }
                case "ollama" -> {
                    fields(response, "model", "created_at", "message", "done", "done_reason",
                            "total_duration", "load_duration", "prompt_eval_count", "prompt_eval_duration",
                            "eval_count", "eval_duration");
                    yield message(response);
                }
                case "chat" -> {
                    // Optional server telemetry placeholders. Never accept populated extensions.
                    discardNulls(response, "metrics", "prompt_logprobs", "prompt_token_ids", "prompt_text",
                            "kv_transfer_params", "ec_transfer_params");
                    fields(response, "id", "object", "created", "model", "choices", "usage", "service_tier",
                            "system_fingerprint", "prompt_filter_results", "x_groq", "usage_breakdown");
                    var choice = single(response, "choices");
                    discardNulls(choice, "routed_experts", "weight_versions");
                    if (choice.has("finish_reason") && !new JsonPrimitive("stop").equals(choice.get("finish_reason")))
                        throw new IOException();
                    fields(choice, "index", "message", "finish_reason", "logprobs", "content_filter_results",
                            "stop_reason", "token_ids");
                    yield message(choice);
                }
                default -> throw new IOException();
            };
            if (!new JsonPrimitive("OK").equals(answer)) throw new IOException();
            return metadata(g, response);
        } catch (RuntimeException ignored) {
            throw new IOException();
        }
    }

    private static AiTransport.Result metadata(AiGrant g, JsonObject response) throws IOException {
        String protocol = g.profile().protocol();
        var label = response.get(protocol.equals("generateContent") ? "modelVersion" : "model");
        // An explicitly mapped deployment must identify itself on every probe.
        boolean matched = label == null ? g.responseModel().equals(g.model())
                : new JsonPrimitive(g.responseModel()).equals(label);
        var usage = switch (protocol) {
            case "ollama" -> response;
            case "generateContent" -> response.get("usageMetadata");
            default -> response.get("usage");
        };
        Integer input = null;
        Integer output = null;
        if (usage != null && !usage.isJsonNull()) {
            var counts = usage.getAsJsonObject();
            input = count(counts, switch (protocol) {
                case "messages" -> "input_tokens";
                case "generateContent" -> "promptTokenCount";
                case "ollama" -> "prompt_eval_count";
                default -> "prompt_tokens";
            });
            output = count(counts, switch (protocol) {
                case "messages" -> "output_tokens";
                case "generateContent" -> "candidatesTokenCount";
                case "ollama" -> "eval_count";
                default -> "completion_tokens";
            });
        }
        boolean exceeded = input != null && input > 4096 || output != null && output > 8;
        return new AiTransport.Result(!matched || exceeded ? "PROTOCOL" : "OK", List.of(),
                !matched || label == null ? null : g.responseModel(), input, output);
    }

    private static Integer count(JsonObject counts, String key) throws IOException {
        var value = counts.get(key);
        if (value == null || value.isJsonNull()) return null;
        if (!value.getAsJsonPrimitive().isNumber()) throw new IOException();
        return value.getAsInt();
    }

    private static JsonElement message(JsonObject parent) throws IOException {
        JsonObject message = parent.getAsJsonObject("message");
        fields(message, "role", "content", "refusal", "annotations", "reasoning_content", "thinking",
                "function_call", "tool_calls", "audio", "reasoning", "images");
        return message.get("content");
    }

    private static void discardNulls(JsonObject object, String... names) {
        for (String name : names) {
            if (object.has(name) && object.get(name).isJsonNull()) object.remove(name);
        }
    }

    private static void fields(JsonObject obj, String... allowed) throws IOException {
        if (!Set.of(allowed).containsAll(obj.keySet())) throw new IOException();
    }

    private static JsonObject single(JsonObject parent, String name) throws IOException {
        JsonArray values = parent.getAsJsonArray(name);
        if (values.size() != 1) throw new IOException();
        return values.get(0).getAsJsonObject();
    }

    private static JsonElement parse(JsonReader reader, int depth) throws IOException {
        if (depth > 16) throw new IOException();
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                JsonObject obj = new JsonObject();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (obj.has(name) || Set.of("tool_calls", "function_call", "functionCall").contains(name)
                            && reader.peek() != JsonToken.NULL) throw new IOException();
                    obj.add(name, parse(reader, depth + 1));
                }
                reader.endObject();
                yield obj;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                JsonArray array = new JsonArray();
                while (reader.hasNext()) array.add(parse(reader, depth + 1));
                reader.endArray();
                yield array;
            }
            case STRING -> new JsonPrimitive(reader.nextString());
            case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
            // Discard scalar values but distinguish non-null metadata from explicit null.
            case NUMBER -> {
                String number = reader.nextString();
                yield number.matches("[0-9]{1,9}") ? new JsonPrimitive(Integer.parseInt(number))
                        : new JsonPrimitive(false);
            }
            case BOOLEAN -> { reader.skipValue(); yield new JsonPrimitive(false); }
            default -> throw new IOException();
        };
    }

    private AiCodec() {}
}
