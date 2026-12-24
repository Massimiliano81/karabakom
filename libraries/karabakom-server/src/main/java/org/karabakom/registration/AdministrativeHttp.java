// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.karabakom.setup.AdminPolicy;
import org.karabakom.setup.LocalAdministrator;
import org.karabakom.security.ApplicationRole;
import org.slf4j.LoggerFactory;

/** Process-local administrative session boundary shared by administration and human application routes. */
final class AdministrativeHttp implements HttpHandler, AutoCloseable {
    private static final String COOKIE = "__Host-karabakom-admin=";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long IDLE = TimeUnit.MINUTES.toNanos(15), ABSOLUTE = TimeUnit.HOURS.toNanos(1);
    private final LocalAdministrator credential;
    private final AdminPolicy policy;
    private final IdentityProviderAdministration identityProvider;
    private final AdministrativeUsersHttp users;
    private final OntologyAdministration ontologies;
    private final AiProvidersHttp ai;
    private volatile Set<String> applicationPermissions = Set.of();
    private final LongSupplier ticks;
    private volatile byte[] generation;
    private final LocalAdministrator.RuntimeGuard guard;
    private final Map<String, Session> sessions = new HashMap<>();
    private final byte[] sessionKey = new byte[32];
    private long window;
    private int attempts;

    private static final class Session {
        final long created;
        long touched;
        final String csrf = random();
        final AiProvidersHttp.Intent intent = new AiProvidersHttp.Intent();
        Session(long created) { this.created = created; this.touched = created; }
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy) throws IOException {
        this(credential, policy, System::nanoTime, null);
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy, LongSupplier ticks) throws IOException {
        this(credential, policy, ticks, null);
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy, java.nio.file.Path directory) throws IOException {
        this(credential, policy, System::nanoTime, directory);
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy, java.nio.file.Path directory,
            org.karabakom.persistence.Tdb2KnowledgeStore store) throws IOException {
        this(credential, policy, System::nanoTime, directory, store);
    }

    private AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy, LongSupplier ticks,
            java.nio.file.Path directory) throws IOException {
        this(credential, policy, ticks, directory, null);
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy, LongSupplier ticks,
            java.nio.file.Path directory, org.karabakom.persistence.Tdb2KnowledgeStore store) throws IOException {
        credential.validate();
        this.credential = credential;
        this.policy = policy;
        this.identityProvider = directory == null ? null : new IdentityProviderAdministration(directory, policy);
        this.users = store == null ? null : new AdministrativeUsersHttp(store);
        this.ontologies = store == null || directory == null || policy.bootstrap() ? null
                : new OntologyAdministration(directory,store);
        this.ticks = ticks;
        this.window = ticks.getAsLong();
        this.generation = credential.generation();
        RANDOM.nextBytes(sessionKey);
        this.guard = credential.claimRuntime();
        try {
            ai = store == null || policy.bootstrap() ? null
                    : new AiProvidersHttp(new AiProviders(store, directory), ticks);
        } catch (Exception failure) {
            guard.close();
            throw new IOException("Cannot initialize provider administration", failure);
        }
    }

    private org.karabakom.registry.SemanticRegistry registry;

    void attach(org.karabakom.registry.SemanticRegistry registry) {
        this.registry = registry;
        if (ai != null) ai.attach(registry);
    }

    @Override public void close() throws IOException {
        synchronized (this) { sessions.clear(); Arrays.fill(sessionKey, (byte) 0); }
        try { if (ai != null) ai.close(); }
        finally { guard.close(); }
    }

    /** Publish only routes initialized in this process to authenticated shell clients. */
    void applicationPermissions(Set<String> permissions) {
        applicationPermissions = Set.copyOf(permissions);
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!(exchange instanceof com.sun.net.httpserver.HttpsExchange)) { reply(exchange, 403, "TLS required"); return; }
            String route = exchange.getRequestURI().getPath();
            if (AiProvidersHttp.matches(route)) {
                providers(exchange);
                return;
            }
            if (!route.startsWith("/api/v1/admin/") || exchange.getRequestURI().getRawQuery() != null
                    && !route.equals("/api/v1/admin/users")) {
                reply(exchange, 404, "Not found"); return;
            }
            String method = exchange.getRequestMethod();
            if (!sameGeneration()) { synchronized (this) { sessions.clear(); } reply(exchange, 503, "Administrative restart required"); return; }
            if (route.equals("/api/v1/admin/login") && method.equals("POST")) { login(exchange); return; }
            String token = sessionToken(exchange);
            var session = session(exchange, token, !route.equals("/api/v1/admin/check"));
            if (session == null) { audit("ADMIN_SESSION_REJECTED"); reply(exchange, 401, "Unauthorized"); return; }
            if (route.equals("/api/v1/admin/ontologies") || route.startsWith("/api/v1/admin/ontologies/")) {
                var headers = exchange.getRequestHeaders();
                if (ontologies == null || !route.equals(exchange.getRequestURI().getRawPath())
                        || headers.containsKey("Host") && headers.get("Host").size() != 1
                        || headers.containsKey("Origin") && headers.get("Origin").size() != 1
                        || headers.containsKey("X-CSRF-Token") && headers.get("X-CSRF-Token").size() != 1) {
                    reply(exchange,403,"Forbidden");
                    return;
                }
                ontologies.handle(exchange,route,() -> {
                    if (!validApplicationSession(token)) throw new SecurityException();
                });
                return;
            }
            if (users != null && (route.equals("/api/v1/admin/users")
                    || route.startsWith("/api/v1/admin/users/") || route.equals("/api/v1/admin/roles"))) {
                users.handle(exchange); return;
            }
            if (registry != null && route.equals("/api/v1/admin/automatic-approvals")
                    && (method.equals("GET") || method.equals("POST"))) {
                try {
                    var policy = registry.approvalPolicy();
                    if (method.equals("POST")) {
                        var input = jsonBody(exchange);
                        if (!input.keySet().equals(Set.of("revision","automaticApprovals"))
                                || !input.get("automaticApprovals").isJsonPrimitive()
                                || !input.getAsJsonPrimitive("automaticApprovals").isBoolean()
                                || !input.get("revision").isJsonPrimitive()
                                || !input.getAsJsonPrimitive("revision").isString())
                            throw new IllegalArgumentException();
                        var expected = java.util.UUID.fromString(input.get("revision").getAsString());
                        policy = registry.configureApprovals(expected,input.get("automaticApprovals").getAsBoolean(),
                                java.util.UUID.randomUUID(),() -> {
                                    if (!validApplicationSession(token)) throw new SecurityException();
                                });
                        audit("APPROVAL_POLICY_SAVED");
                    }
                    reply(exchange,200,new com.google.gson.Gson().toJson(policy));
                } catch (java.util.ConcurrentModificationException stale) {
                    reply(exchange,409,"Configuration changed");
                } catch (SecurityException denied) {
                    reply(exchange,403,"Forbidden");
                } catch (IllegalArgumentException invalid) {
                    reply(exchange,400,"Invalid request");
                } catch (RuntimeException unavailable) {
                    reply(exchange,503,"Configuration operation unavailable");
                }
                return;
            }
            if (route.equals("/api/v1/admin/status") && method.equals("GET")) {
                reply(exchange, 200, new com.google.gson.Gson().toJson(Map.of(
                        "authenticated", true, "bootstrap", policy.bootstrap(),
                        "roles", List.of(ApplicationRole.ALL.name()),
                        "permissions", applicationPermissions,
                        "navigationPermissions", policy.bootstrap() ? Set.of("installation")
                                : applicationPermissions.contains("discovery:read")
                                ? Set.of("administration", "registry", "discovery")
                                : Set.of("administration", "registry"))));
            } else if (route.equals("/api/v1/admin/check") && method.equals("GET")) {
                reply(exchange, 204, "");
            } else if (method.equals("POST") && route.equals("/api/v1/admin/logout")) {
                invalidate(exchange, token); audit("ADMIN_LOGOUT"); reply(exchange, 204, "");
            } else if (method.equals("POST") && route.equals("/api/v1/admin/invalidate")) {
                synchronized (this) { sessions.clear(); }
                audit("ADMIN_SESSIONS_INVALIDATED"); reply(exchange, 204, "");
            } else if (method.equals("POST") && route.equals("/api/v1/admin/rotate")) {
                String old = body(exchange, "currentSecret");
                try { rotateSecret(old); }
                catch (SecurityException rejected) { audit("ADMIN_ROTATION_REJECTED"); reply(exchange, 403, "Forbidden"); return; }
                audit("ADMIN_ROTATED"); reply(exchange, 204, "");
            } else if (identityProvider != null && route.equals("/api/v1/admin/identity-provider") && method.equals("GET")) {
                audit("IDP_CONFIGURATION_INSPECTED");
                reply(exchange, 200, identityProvider.inspect().toString());
            } else if (identityProvider != null && route.equals("/api/v1/admin/identity-provider/test") && method.equals("POST")) {
                var result = identityProvider.test(jsonBody(exchange));
                audit("IDP_CONFIGURATION_TESTED");
                reply(exchange, 200, result.toString());
            } else if (identityProvider != null && route.equals("/api/v1/admin/identity-provider/save") && method.equals("POST")) {
                var result = identityProvider.save(jsonBody(exchange));
                audit("IDP_CONFIGURATION_PENDING");
                reply(exchange, 200, result.toString());
            } else if (identityProvider != null && route.equals("/api/v1/admin/identity-provider/keys") && method.equals("POST")) {
                var result = identityProvider.importKeys(jsonBody(exchange));
                audit("IDP_PUBLIC_KEYS_STAGED");
                reply(exchange, 200, result.toString());
            } else reply(exchange, 404, "Not found");
        } catch (java.util.ConcurrentModificationException rejected) {
            audit("IDP_CONFIGURATION_CONFLICT"); reply(exchange, 409, "Configuration changed");
        } catch (java.nio.file.AccessDeniedException rejected) {
            audit("IDP_CONFIGURATION_READ_ONLY"); reply(exchange, 403, "Configuration read-only");
        } catch (IllegalArgumentException rejected) {
            audit("IDP_CONFIGURATION_REJECTED"); reply(exchange, 400, "Invalid request");
        } catch (IOException rejected) {
            audit("IDP_CONFIGURATION_REJECTED"); reply(exchange, 503, "Configuration operation unavailable");
        }
        finally { exchange.close(); }
    }

    private void providers(HttpExchange exchange) throws IOException {
        var headers = exchange.getRequestHeaders();
        String token = sessionToken(exchange);
        var current = session(exchange, token, false);
        if (current == null || !validApplicationSession(token)) {
            audit("AI_SESSION_REJECTED");
            if (ai != null) ai.denied();
            AiProvidersHttp.error(exchange, 401, "unauthorized");
            return;
        }
        if (ai == null || policy.bootstrap() || policy.webOrigin().isEmpty()
                || !policy.webOrigin().get().equals("https://" + headers.getFirst("Host"))
                || headers.get("Host").size() != 1
                || headers.containsKey("Origin") && (headers.get("Origin").size() != 1 || !allowedOrigin(exchange))
                || headers.containsKey("X-CSRF-Token") && headers.get("X-CSRF-Token").size() != 1) {
            audit("AI_CONTEXT_REJECTED");
            if (ai != null) ai.denied();
            AiProvidersHttp.error(exchange, 403, "forbidden");
            return;
        }
        if (session(exchange, token, true) != current) {
            ai.denied();
            AiProvidersHttp.error(exchange, 401, "unauthorized");
            return;
        }
        ai.handle(exchange, current.intent, () -> {
            if (!validApplicationSession(token)) throw new SecurityException();
        });
    }

    private static com.google.gson.JsonObject jsonBody(HttpExchange exchange) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !type.toLowerCase(Locale.ROOT).matches("application/json(?:;[ \\t]*charset=utf-8)?"))
            throw new IllegalArgumentException("Expected JSON");
        byte[] bytes = exchange.getRequestBody().readNBytes(70001);
        if (bytes.length > 70000) throw new IllegalArgumentException("Request too large");
        try { return com.google.gson.JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject(); }
        catch (RuntimeException invalid) { throw new IllegalArgumentException("Invalid JSON"); }
    }

    private synchronized void login(HttpExchange exchange) throws IOException {
        boolean web = exchange.getRequestHeaders().getFirst("Origin") != null;
        if (web && !allowedWebRequest(exchange)) { reply(exchange, 403, "Forbidden"); return; }
        String secret = body(exchange, "secret");
        synchronized (this) {
            long now = ticks.getAsLong();
            if (now - window >= TimeUnit.MINUTES.toNanos(1)) { window = now; attempts = 0; }
            if (++attempts > 10) { audit("ADMIN_RATE_LIMIT"); reply(exchange, 429, "Rate limited"); return; }
        }
        if (!credential.verify(secret)) { audit("ADMIN_AUTH_REJECTED"); reply(exchange, 401, "Unauthorized"); return; }
        String token = random();
        Session session = new Session(ticks.getAsLong());
        synchronized (this) {
            prune();
            if (sessions.size() >= 64) { reply(exchange, 503, "Session capacity reached"); return; }
            sessions.put(sessionDigest(token), session);
        }
        audit("ADMIN_AUTH_SUCCESS");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        if (web) {
            exchange.getResponseHeaders().set("Set-Cookie", COOKIE + token + "; Path=/; Secure; HttpOnly; SameSite=Strict");
            exchange.getResponseHeaders().set("X-CSRF-Token", session.csrf);
            reply(exchange, 204, "");
        } else reply(exchange, 200, "{\"session\":\"" + token + "\"}");
    }

    private boolean sameGeneration() throws IOException {
        return java.security.MessageDigest.isEqual(generation, credential.generation());
    }

    private synchronized void rotateSecret(String old) throws IOException {
        credential.rotate(old);
        sessions.clear();
        generation = credential.generation();
    }

    private String sessionToken(HttpExchange exchange) {
        var cookies = exchange.getRequestHeaders().get("Cookie");
        if (cookies != null) {
            if (cookies.size() != 1 || exchange.getRequestHeaders().containsKey("Authorization")) return null;
            if (!allowedWebRequest(exchange)) return null;
            String token = null;
            for (String part : cookies.getFirst().split(";")) {
                String item = part.trim();
                if (item.startsWith(COOKIE)) {
                    if (token != null) return null;
                    token = item.substring(COOKIE.length());
                }
            }
            return token;
        }
        if (exchange.getRequestHeaders().containsKey("Origin")) return null;
        var headers = exchange.getRequestHeaders().get("Authorization");
        if (headers == null || headers.size() != 1) return null;
        String header = headers.getFirst();
        return header.startsWith("Bearer ") ? header.substring(7) : null;
    }

    private Session session(HttpExchange exchange, String token, boolean touch) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return null;
        boolean web = exchange.getRequestHeaders().containsKey("Cookie");
        synchronized (this) {
            String digest = sessionDigest(token);
            Session result = sessions.get(digest);
            if (result == null) return null;
            long now = ticks.getAsLong();
            if (now - result.created >= ABSOLUTE || now - result.touched >= IDLE) {
                sessions.remove(digest); return null;
            }
            if (web && !exchange.getRequestMethod().equals("GET") &&
                    !result.csrf.equals(exchange.getRequestHeaders().getFirst("X-CSRF-Token"))) return null;
            if (touch) result.touched = now;
            return result;
        }
    }

    /** Verify the same session and transport controls, with optional renewal of idle time. */
    String applicationSession(HttpExchange exchange, boolean touch) {
        if (!(exchange instanceof com.sun.net.httpserver.HttpsExchange)) return null;
        try { if (!sameGeneration()) return null; }
        catch (IOException unavailable) { return null; }
        String token = sessionToken(exchange);
        return session(exchange, token, touch) == null ? null : token;
    }

    /** Recheck a principal against the exact live session, including expiration and rotation. */
    synchronized boolean validApplicationSession(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return false;
        try { if (!sameGeneration()) return false; }
        catch (IOException unavailable) { return false; }
        var found = sessions.get(sessionDigest(token));
        long now = ticks.getAsLong();
        return found != null && now - found.created < ABSOLUTE && now - found.touched < IDLE;
    }

    private boolean allowedOrigin(HttpExchange exchange) {
        return policy.webOrigin().isPresent() && policy.webOrigin().get().equals(exchange.getRequestHeaders().getFirst("Origin"));
    }

    private boolean allowedWebRequest(HttpExchange exchange) {
        if (policy.webOrigin().isEmpty()) return false;
        if (!policy.webOrigin().get().equals("https://" + exchange.getRequestHeaders().getFirst("Host"))) return false;
        return exchange.getRequestMethod().equals("GET") || allowedOrigin(exchange);
    }

    private synchronized void invalidate(HttpExchange exchange, String token) {
        sessions.remove(sessionDigest(token));
        exchange.getResponseHeaders().set("Set-Cookie", "__Host-karabakom-admin=; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=0");
    }

    private synchronized void prune() {
        long now = ticks.getAsLong();
        sessions.entrySet().removeIf(entry -> now - entry.getValue().created >= ABSOLUTE || now - entry.getValue().touched >= IDLE);
    }

    private static String body(HttpExchange exchange, String member) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        boolean json = type != null && type.toLowerCase(Locale.ROOT).matches("application/json(?:;[ \\t]*charset=utf-8)?");
        int limit = json ? 256 : 128;
        if (!json && !"text/plain".equals(type)) throw new IllegalArgumentException();
        byte[] bytes = exchange.getRequestBody().readNBytes(limit + 1);
        if (bytes.length > limit) throw new IllegalArgumentException();
        String value;
        if (json) {
            try {
                var object = com.google.gson.JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
                if (object.size() != 1 || !object.has(member) || !object.get(member).isJsonPrimitive()
                        || !object.get(member).getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
                value = object.get(member).getAsString();
            } catch (RuntimeException invalid) { throw new IllegalArgumentException("Invalid administrative JSON"); }
        } else value = new String(bytes, StandardCharsets.US_ASCII).strip();
        if (value.length() > 128 || !StandardCharsets.US_ASCII.newEncoder().canEncode(value))
            throw new IllegalArgumentException();
        return value;
    }

    private static String random() {
        byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sessionDigest(String token) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(sessionKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.GeneralSecurityException impossible) { throw new AssertionError(impossible); }
    }

    static void reply(HttpExchange exchange, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        if (code == 204) exchange.sendResponseHeaders(code, -1);
        else {
            exchange.getResponseHeaders().set("Content-Type", body.startsWith("{") ? "application/json; charset=utf-8" : "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(code, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    private static void audit(String code) {
        LoggerFactory.getLogger("org.karabakom.security.audit").atInfo().addKeyValue("code", code).log("Local administration decision");
    }
}
