// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpsExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.karabakom.setup.ProviderPolicy;

/** Publishes only the non-secret, active public-client facts needed to start Studio authentication. */
final class AuthenticationConfigurationHttp implements HttpHandler {
    private final byte[] response;

    AuthenticationConfigurationHttp(ProviderPolicy policy) {
        JsonObject configuration = new JsonObject();
        configuration.addProperty("bootstrap", policy == null);
        if (policy != null) {
            configuration.addProperty("issuer", policy.issuer());
            policy.webClient().ifPresent(client -> configuration.addProperty("webClient", client));
            policy.desktopClient().ifPresent(client -> configuration.addProperty("desktopClient", client));
            JsonArray scopes = new JsonArray();
            policy.requiredScopes().stream().sorted().forEach(scopes::add);
            configuration.add("scopes", scopes);
        }
        response = configuration.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        serve(exchange, "/api/v1/auth/configuration", response);
    }

    static void serve(HttpExchange exchange, String path, byte[] response) throws IOException {
        try {
            if (!(exchange instanceof HttpsExchange) || !Objects.equals(exchange.getRequestMethod(), "GET")
                    || !Objects.equals(exchange.getRequestURI().getRawPath(), path)
                    || exchange.getRequestURI().getRawQuery() != null) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
        } finally { exchange.close(); }
    }
}
