// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.karabakom.setup.AdminPolicy;
import org.karabakom.setup.LocalAdministrator;
import org.slf4j.LoggerFactory;

/** Process-local administrative session boundary; it never issues semantic principals. */
final class AdministrativeHttp implements HttpHandler, AutoCloseable {
    private static final String COOKIE = "__Host-karabakom-admin=";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long IDLE = TimeUnit.MINUTES.toNanos(15), ABSOLUTE = TimeUnit.HOURS.toNanos(1);
    private final LocalAdministrator credential;
    private final AdminPolicy policy;
    private final LongSupplier ticks;
    private volatile byte[] generation;
    private final LocalAdministrator.RuntimeGuard guard;
    private final Map<String, Session> sessions = new HashMap<>();
    private long window;
    private int attempts;

    private static final class Session {
        final long created;
        long touched;
        final String csrf = random();
        Session(long created) { this.created = created; this.touched = created; }
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy) throws IOException {
        this(credential, policy, System::nanoTime);
    }

    AdministrativeHttp(LocalAdministrator credential, AdminPolicy policy, LongSupplier ticks) throws IOException {
        credential.validate();
        this.credential = credential;
        this.policy = policy;
        this.ticks = ticks;
        this.window = ticks.getAsLong();
        this.generation = credential.generation();
        this.guard = credential.claimRuntime();
    }

    @Override public void close() throws IOException { guard.close(); }

    @Override public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!(exchange instanceof com.sun.net.httpserver.HttpsExchange)) { reply(exchange, 403, "TLS required"); return; }
            String route = exchange.getRequestURI().getPath();
            if (!route.startsWith("/api/v1/admin/") || exchange.getRequestURI().getRawQuery() != null) {
                reply(exchange, 404, "Not found"); return;
            }
            String method = exchange.getRequestMethod();
            if (!sameGeneration()) { synchronized (this) { sessions.clear(); } reply(exchange, 503, "Administrative restart required"); return; }
            if (route.equals("/api/v1/admin/login") && method.equals("POST")) { login(exchange); return; }
            var session = session(exchange);
            if (session == null) { reply(exchange, 401, "Unauthorized"); return; }
            if (route.equals("/api/v1/admin/status") && method.equals("GET")) {
                reply(exchange, 200, "{\"authenticated\":true,\"bootstrap\":" + policy.bootstrap() + "}");
            } else if (method.equals("POST") && route.equals("/api/v1/admin/logout")) {
                invalidate(exchange); audit("ADMIN_LOGOUT"); reply(exchange, 204, "");
            } else if (method.equals("POST") && route.equals("/api/v1/admin/invalidate")) {
                synchronized (this) { sessions.clear(); }
                audit("ADMIN_SESSIONS_INVALIDATED"); reply(exchange, 204, "");
            } else if (method.equals("POST") && route.equals("/api/v1/admin/rotate")) {
                String old = body(exchange);
                try { rotateSecret(old); }
                catch (SecurityException rejected) { audit("ADMIN_ROTATION_REJECTED"); reply(exchange, 403, "Forbidden"); return; }
                audit("ADMIN_ROTATED"); reply(exchange, 204, "");
            } else reply(exchange, 404, "Not found");
        } catch (IllegalArgumentException rejected) { reply(exchange, 400, "Invalid request"); }
        finally { exchange.close(); }
    }

    private synchronized void login(HttpExchange exchange) throws IOException {
        boolean web = exchange.getRequestHeaders().getFirst("Origin") != null;
        if (web && !allowedWebRequest(exchange)) { reply(exchange, 403, "Forbidden"); return; }
        String secret = body(exchange);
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
            sessions.put(token, session);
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

    private Session session(HttpExchange exchange) {
        String token;
        boolean web = exchange.getRequestHeaders().getFirst("Cookie") != null;
        if (web) {
            if (!allowedWebRequest(exchange)) return null;
            String cookie = exchange.getRequestHeaders().getFirst("Cookie");
            token = null;
            for (String part : cookie.split(";")) {
                String item = part.trim();
                if (item.startsWith(COOKIE)) token = item.substring(COOKIE.length());
            }
        } else {
            if (exchange.getRequestHeaders().getFirst("Origin") != null) return null;
            String header = exchange.getRequestHeaders().getFirst("Authorization");
            token = header != null && header.startsWith("Bearer ") ? header.substring(7) : null;
        }
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) return null;
        synchronized (this) {
            Session result = sessions.get(token);
            if (result == null) return null;
            long now = ticks.getAsLong();
            if (now - result.created >= ABSOLUTE || now - result.touched >= IDLE) {
                sessions.remove(token); return null;
            }
            if (web && !exchange.getRequestMethod().equals("GET") &&
                    !result.csrf.equals(exchange.getRequestHeaders().getFirst("X-CSRF-Token"))) return null;
            result.touched = now;
            return result;
        }
    }

    private boolean allowedOrigin(HttpExchange exchange) {
        return policy.webOrigin().isPresent() && policy.webOrigin().get().equals(exchange.getRequestHeaders().getFirst("Origin"));
    }

    private boolean allowedWebRequest(HttpExchange exchange) {
        if (policy.webOrigin().isEmpty()) return false;
        if (!policy.webOrigin().get().equals("https://" + exchange.getRequestHeaders().getFirst("Host"))) return false;
        return exchange.getRequestMethod().equals("GET") || allowedOrigin(exchange);
    }

    private synchronized void invalidate(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header != null && header.startsWith("Bearer ")) sessions.remove(header.substring(7));
        String cookie = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookie != null) for (String part : cookie.split(";")) {
            String item = part.trim();
            if (item.startsWith(COOKIE)) sessions.remove(item.substring(COOKIE.length()));
        }
        exchange.getResponseHeaders().set("Set-Cookie", "__Host-karabakom-admin=; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age=0");
    }

    private synchronized void prune() {
        long now = ticks.getAsLong();
        sessions.entrySet().removeIf(entry -> now - entry.getValue().created >= ABSOLUTE || now - entry.getValue().touched >= IDLE);
    }

    private static String body(HttpExchange exchange) throws IOException {
        if (!"text/plain".equals(exchange.getRequestHeaders().getFirst("Content-Type"))) throw new IllegalArgumentException();
        byte[] bytes = exchange.getRequestBody().readNBytes(129);
        if (bytes.length > 128) throw new IllegalArgumentException();
        return new String(bytes, StandardCharsets.US_ASCII).strip();
    }

    private static String random() {
        byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static void reply(HttpExchange exchange, int code, String body) throws IOException {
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
