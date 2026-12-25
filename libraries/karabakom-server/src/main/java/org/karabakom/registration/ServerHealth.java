// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.LongFunction;

/** Public, constant responses. Only normal startup enables the bounded store check. */
final class ServerHealth implements HttpHandler {
    private final LongFunction<UUID> currentHead;
    private volatile boolean serving;
    private long checkedAt;
    private boolean sampled;
    private boolean readable;

    ServerHealth(LongFunction<UUID> currentHead) {
        this.currentHead = currentHead;
    }

    void start() { serving = true; }
    void stop() { serving = false; }

    private synchronized boolean ready() {
        if (!serving || currentHead == null) return false;
        long now = System.nanoTime();
        if (!sampled || now - checkedAt >= TimeUnit.SECONDS.toNanos(1)) {
            long deadline = now + TimeUnit.MILLISECONDS.toNanos(500);
            try {
                readable = currentHead.apply(deadline) != null && System.nanoTime() - deadline < 0;
            } catch (RuntimeException unavailable) {
                readable = false;
            }
            sampled = true;
            checkedAt = System.nanoTime();
        }
        return serving && readable;
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var uri = exchange.getRequestURI();
            var headers = exchange.getResponseHeaders();
            headers.set("Cache-Control", "no-store");
            headers.set("Connection", "close");
            boolean live = "/health/live".equals(uri.getRawPath());
            if (uri.getRawQuery() != null || (!live && !"/health/ready".equals(uri.getRawPath()))) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                headers.set("Allow", "GET");
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            boolean ok = live || ready();
            String state = live ? "UP" : ok ? "READY" : "NOT_READY";
            byte[] body = ("{\"status\":\"" + state + "\"}").getBytes(StandardCharsets.US_ASCII);
            headers.set("Content-Type", "application/json");
            exchange.sendResponseHeaders(ok ? 200 : 503, body.length);
            exchange.getResponseBody().write(body);
        }
    }
}
