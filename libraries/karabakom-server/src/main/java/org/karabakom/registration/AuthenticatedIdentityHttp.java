// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpsExchange;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.ProviderPolicy;

/** Confirms an interactive access token through the existing REST verifier without granting an operation. */
final class AuthenticatedIdentityHttp implements HttpHandler {
    private final ResourceServer security;
    private final ProviderPolicy policy;
    AuthenticatedIdentityHttp(ResourceServer security, ProviderPolicy policy) {
        this.security = security; this.policy = policy;
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!(exchange instanceof HttpsExchange) || !exchange.getRequestMethod().equals("GET")
                    || !exchange.getRequestURI().getRawPath().equals("/api/v1/auth/session")
                    || exchange.getRequestURI().getRawQuery() != null) {
                exchange.sendResponseHeaders(404, -1); return;
            }
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            String header = exchange.getRequestHeaders().getFirst("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                exchange.sendResponseHeaders(401, -1); return;
            }
            ResourceServer.Principal principal;
            try { principal = security.authenticate(header.substring(7), UUID.randomUUID()); }
            catch (SecurityException invalid) { exchange.sendResponseHeaders(401, -1); return; }
            String subject = principal.subject();
            var operator = policy.humanOperators().get(subject);
            var consumer = policy.humanConsumers().get(subject);
            var reviewer = policy.humanReviewers().get(subject);
            boolean granted = operator != null && !operator.permissions().isEmpty()
                    || consumer != null && consumer.enabled() && !consumer.permissions().isEmpty()
                    || reviewer != null && reviewer.enabled() && !reviewer.permissions().isEmpty();
            if (!principal.human() || !policy.humanClient(principal.client())
                    || !principal.scopes().containsAll(policy.requiredScopes()) || !granted) {
                exchange.sendResponseHeaders(403, -1); return;
            }
            JsonObject identity = new JsonObject();
            identity.addProperty("issuer", principal.issuer());
            identity.addProperty("subject", principal.subject());
            // Navigation hint only. Protected Registry operations enforce their own grants.
            identity.addProperty("registryRead", operator != null && operator.permissions().contains("registry:read"));
            byte[] body = identity.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        } finally { exchange.close(); }
    }
}
