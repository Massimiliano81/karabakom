// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.slf4j.LoggerFactory;

/** Local Administrator only. Parse the bounded command after authentication and enforce one-use intent. */
final class AiProvidersHttp {
    private static final String BASE = "/api/v1/admin/ai-providers";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final AiProviders providers;
    private final LongSupplier ticks;
    private long window;
    private int credentials;
    private int denials;

    AiProvidersHttp(AiProviders providers, LongSupplier ticks) {
        this.providers = providers;
        this.ticks = ticks;
        window = ticks.getAsLong();
    }

    void attach(org.karabakom.registry.SemanticRegistry registry) { providers.attach(registry); }

    void close() throws IOException { providers.close(); }

    static boolean matches(String path) {
        return path.equals(BASE) || path.startsWith(BASE + "/");
    }

    /** One outstanding challenge per session, implicitly invalidated on session destruction. */
    static final class Intent {
        private byte[] digest;
        private long issued;
        private String grant;

        synchronized String issue(long now, String id, long revision, String binding) {
            byte[] random = new byte[32];
            RANDOM.nextBytes(random);
            String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            Arrays.fill(random, (byte) 0);
            digest = hash(id, revision, challenge);
            grant = binding;
            issued = now;
            return challenge;
        }

        synchronized String consume(long now, String id, long revision, String challenge) {
            var expected = digest;
            digest = null;
            if (expected == null || now - issued >= TimeUnit.MINUTES.toNanos(10)
                    || !MessageDigest.isEqual(expected, hash(id, revision, challenge))) throw new SecurityException();
            return grant;
        }

        private static byte[] hash(String id, long revision, String challenge) {
            try {
                return MessageDigest.getInstance("SHA-256").digest(
                        (id + ":" + revision + ":" + challenge).getBytes(StandardCharsets.UTF_8));
            } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        }
    }

    private synchronized boolean admit(boolean denial) {
        long now = ticks.getAsLong();
        if (now - window >= TimeUnit.MINUTES.toNanos(1)) {
            window = now;
            credentials = denials = 0;
        }
        return denial ? ++denials <= 30 : ++credentials <= 20;
    }

    void denied() {
        try {
            if (admit(true)) providers.denied();
        } catch (Exception unavailable) {
            LoggerFactory.getLogger("org.karabakom.security.audit").error("AI_DENIAL_AUDIT_UNAVAILABLE");
        }
    }

    static void error(HttpExchange exchange, int status, String code) throws IOException {
        var result = new JsonObject();
        result.addProperty("code", code);
        result.addProperty("correlation", UUID.randomUUID().toString());
        AdministrativeHttp.reply(exchange, status, result.toString());
    }

    void handle(HttpExchange exchange, Intent intent, Runnable authorize) throws IOException {
        try {
            route(exchange, intent, authorize);
        } catch (SecurityException forbidden) {
            denied();
            error(exchange, 403, "forbidden");
        } catch (NoSuchElementException missing) {
            error(exchange, 404, "not_found");
        } catch (ConcurrentModificationException stale) {
            error(exchange, 412, "stale");
        } catch (AiProviders.Validation invalid) {
            error(exchange, 400, invalid.getMessage());
        } catch (IllegalArgumentException invalid) {
            error(exchange, 400, "invalid_request");
        } catch (IllegalStateException conflict) {
            error(exchange, 409, "conflict");
        } catch (Exception unavailable) {
            if (exchange.getResponseCode() <= 0) error(exchange, 503, "unavailable");
        }
    }

    private void route(HttpExchange exchange, Intent intent, Runnable authorize) throws IOException {
        String path = exchange.getRequestURI().getRawPath();
        if (!matches(path) || path.length() > BASE.length() + 80) throw new IllegalArgumentException();
        String suffix = path.substring(BASE.length());
        String method = exchange.getRequestMethod();
        String id = "";
        String operation = switch (method + " " + suffix) {
            case "GET /usage" -> "usage";
            case "PUT /usage" -> "usage-update";
            case "GET " -> "list";
            case "GET /presets", "GET /capabilities" -> "presets";
            case "GET /audit" -> "audit";
            case "POST " -> "create";
            case "PUT /activation" -> "transition";
            default -> null;
        };
        if (operation == null) {
            String[] parts = suffix.split("/", -1);
            if (parts.length == 4 && method.equals("GET") && parts[1].equals("presets")
                    && parts[3].equals("fields") && parts[2].matches("[a-z0-9-]{1,32}")) {
                id = parts[2];
                operation = "fields";
            } else {
                if (parts.length < 2 || parts.length > 3 || !UUID.fromString(parts[1]).toString().equals(parts[1]))
                    throw new IllegalArgumentException();
                id = parts[1];
                operation = switch (method + (parts.length == 2 ? "" : "/" + parts[2])) {
                    case "GET" -> "get";
                    case "PATCH" -> "update";
                    case "DELETE" -> "delete";
                    case "PUT/credential" -> "credential";
                    case "DELETE/credential" -> "revoke";
                    case "POST/credential-intent", "POST/duplicate", "POST/connection",
                            "POST/models", "POST/inference" -> parts[2];
                    default -> throw new NoSuchElementException();
                };
            }
        }
        String query = exchange.getRequestURI().getRawQuery();
        JsonObject body = new JsonObject();
        if (query != null) {
            if (!(operation.equals("list") || operation.equals("audit")) || query.length() > 300)
                throw new IllegalArgumentException();
            for (String pair : query.split("&", -1)) {
                if (operation.equals("audit") && pair.startsWith("id=") && !body.has("id")) {
                    String filter = pair.substring(3);
                    if (!UUID.fromString(filter).toString().equals(filter)) throw new IllegalArgumentException();
                    body.addProperty("id", filter);
                    continue;
                }
                if (operation.equals("list") && pair.startsWith("search=") && !body.has("search")) {
                    String search = java.net.URLDecoder.decode(pair.substring(7), StandardCharsets.UTF_8);
                    if (!search.matches("[a-zA-Z0-9 ._-]{1,80}")) throw new IllegalArgumentException();
                    body.addProperty("search", search);
                    continue;
                }
                if (!pair.matches("(offset|limit)=[0-9]{1,9}")) throw new IllegalArgumentException();
                String key = pair.substring(0, pair.indexOf('='));
                if (body.has(key)) throw new IllegalArgumentException();
                int value = Integer.parseInt(pair.substring(key.length() + 1));
                if (key.equals("limit") && (value < 1 || value > 100)) throw new IllegalArgumentException();
                body.addProperty(key, value);
            }
        }
        long revision = -1;
        if (!method.equals("GET")) {
            var tags = exchange.getRequestHeaders().get("If-Match");
            if (tags == null) { error(exchange, 428, "if_match_required"); return; }
            if (tags.size() != 1 || !tags.getFirst().matches("\"(0|[1-9][0-9]{0,18})\""))
                throw new IllegalArgumentException();
            revision = Long.parseLong(tags.getFirst().replace("\"", ""));
            if (operation.startsWith("credential") && !admit(false)) {
                error(exchange, 429, "rate_limited");
                return;
            }
        }
        if (method.equals("GET") || method.equals("DELETE")) {
            if (exchange.getRequestBody().read() != -1) throw new IllegalArgumentException();
        } else body = parse(exchange);
        if (operation.equals("transition")) {
            if (!body.has("newId")) throw new IllegalArgumentException();
            id = body.get("newId").getAsString();
            operation = id.isEmpty() ? "deactivate" : "activate";
        }
        if (operation.equals("credential")) {
            if (!(body.keySet().equals(Set.of("intent", "secret"))
                    || body.keySet().equals(Set.of("intent", "secret", "clientPassword")))
                    || !body.getAsJsonPrimitive("intent").isString()
                    || !body.getAsJsonPrimitive("secret").isString()) throw new IllegalArgumentException();
            body.addProperty("grant", intent.consume(ticks.getAsLong(), id, revision, body.remove("intent").getAsString()));
        }
        var result = providers.execute(operation, id, revision, body, authorize);
        authorize.run();
        long updated = result.get("revision").getAsLong();
        if (operation.equals("credential-intent")) {
            String binding = result.remove("grant").getAsString();
            result.addProperty("intent", intent.issue(ticks.getAsLong(), id, updated, binding));
        }
        exchange.getResponseHeaders().set("ETag", "\"" + updated + "\"");
        int status = switch (operation) {
            case "create", "duplicate" -> 201;
            case "delete", "credential", "revoke" -> 204;
            default -> 200;
        };
        if (result.has("outcome")) {
            String outcome = result.get("outcome").getAsString();
            if (!outcome.equals("OK") && !outcome.equals("TLS_ONLY")) {
                error(exchange, switch (outcome) {
                    case "TIMEOUT" -> 504;
                    case "RATE_LIMIT", "BUSY" -> 429;
                    case "STALE" -> 412;
                    case "POLICY", "UNSUPPORTED" -> 409;
                    default -> 502;
                }, outcome);
                return;
            }
        }
        AdministrativeHttp.reply(exchange, status, status == 204 ? "" : result.toString());
    }

    private static JsonObject parse(HttpExchange exchange) throws IOException {
        var types = exchange.getRequestHeaders().get("Content-Type");
        if (types == null || types.size() != 1
                || !types.getFirst().toLowerCase(Locale.ROOT).matches("application/json(?:;[ \\t]*charset=utf-8)?")
                || exchange.getRequestHeaders().containsKey("Content-Encoding")) throw new IllegalArgumentException();
        byte[] bytes = exchange.getRequestBody().readNBytes(8193);
        try (var reader = new JsonReader(new StringReader(
                StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()))) {
            if (bytes.length > 8192) throw new IllegalArgumentException();
            reader.setStrictness(Strictness.STRICT);
            reader.beginObject();
            var body = new JsonObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (body.has(key) || !key.matches("[a-zA-Z]{1,32}")) throw new IllegalArgumentException();
                switch (reader.peek()) {
                    case STRING -> body.addProperty(key, reader.nextString());
                    case NUMBER -> {
                        String number = reader.nextString();
                        if (key.equals("confidenceThreshold") && number.length() <= 64)
                            body.addProperty(key,new java.math.BigDecimal(number));
                        else body.addProperty(key,Long.parseLong(number));
                    }
                    case BOOLEAN -> body.addProperty(key, reader.nextBoolean());
                    default -> throw new IllegalArgumentException();
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new IllegalArgumentException();
            return body;
        } catch (IOException | RuntimeException invalid) {
            throw new IllegalArgumentException();
        } finally { Arrays.fill(bytes, (byte) 0); }
    }
}
