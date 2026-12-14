// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpsExchange;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/** Serves an explicitly enabled Flutter Web build from the existing HTTPS REST listener. */
final class StudioAssetsHttp implements HttpHandler {
    private static final long MAX_ASSET = 32L * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"), Map.entry("js", "text/javascript; charset=utf-8"),
            Map.entry("css", "text/css; charset=utf-8"), Map.entry("json", "application/json; charset=utf-8"),
            Map.entry("svg", "image/svg+xml"), Map.entry("png", "image/png"),
            Map.entry("ico", "image/x-icon"), Map.entry("wasm", "application/wasm"),
            Map.entry("frag", "application/octet-stream"),
            Map.entry("symbols", "text/plain; charset=utf-8"),
            Map.entry("bin", "application/octet-stream"), Map.entry("otf", "font/otf"),
            Map.entry("ttf", "font/ttf"), Map.entry("webp", "image/webp"));
    private final Path root;

    StudioAssetsHttp(Path root) { this.root = root; }

    /** Returns no handler when Web Studio is disabled; rejects an incomplete enabled build. */
    static StudioAssetsHttp configured() throws IOException {
        String setting = System.getenv("KARABAKOM_STUDIO_ASSETS");
        if (setting == null || setting.isBlank()) return null;
        Path root = Path.of(setting).toRealPath(LinkOption.NOFOLLOW_LINKS);
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(root.resolve("index.html"), LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(root.resolve("main.dart.js"), LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(root.resolve("auth.html"), LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(root.resolve("auth.js"), LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Enabled Studio Web assets are missing or incomplete");
        return new StudioAssetsHttp(root);
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!(exchange instanceof HttpsExchange) || !exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(404, -1); return;
            }
            String raw = exchange.getRequestURI().getRawPath();
            if (!raw.startsWith("/studio/") || raw.indexOf('%') >= 0 || raw.indexOf('\\') >= 0
                    || raw.contains("//") || raw.contains("..")) {
                exchange.sendResponseHeaders(404, -1); return;
            }
            String name = raw.substring("/studio/".length());
            if (name.isEmpty()) name = "index.html";
            for (String segment : name.split("/")) if (segment.isEmpty() || segment.startsWith(".")) {
                exchange.sendResponseHeaders(404, -1); return;
            }
            Path file = root.resolve(name).normalize();
            String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            if (!file.startsWith(root) || !TYPES.containsKey(extension)
                    || !Files.isRegularFile(file) || !file.toRealPath().startsWith(root)
                    || Files.size(file) > MAX_ASSET) {
                exchange.sendResponseHeaders(404, -1); return;
            }
            byte[] data = Files.readAllBytes(file);
            exchange.getResponseHeaders().set("Content-Type", TYPES.get(extension));
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
            exchange.getResponseHeaders().set("Content-Security-Policy", "default-src 'self'; script-src 'self' 'unsafe-eval'; "
                    + "style-src 'self' 'unsafe-inline'; connect-src 'self' https:; img-src 'self' data: https:; "
                    + "font-src 'self' data:; worker-src 'self' blob:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'");
            exchange.sendResponseHeaders(200, data.length);
            exchange.getResponseBody().write(data);
        } finally { exchange.close(); }
    }
}
