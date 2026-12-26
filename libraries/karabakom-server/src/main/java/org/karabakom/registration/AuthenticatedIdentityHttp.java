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
import org.karabakom.persistence.Tdb2KnowledgeStore;
import java.time.Instant;

/** Confirms an interactive access token through the existing REST verifier without granting an operation. */
final class AuthenticatedIdentityHttp implements HttpHandler {
    private final ResourceServer security;
    private final ProviderPolicy policy;
    private final Tdb2KnowledgeStore store;
    private final boolean discoveryEnabled;
    AuthenticatedIdentityHttp(ResourceServer security, ProviderPolicy policy, Tdb2KnowledgeStore store,
                              boolean discoveryEnabled) {
        this.discoveryEnabled = discoveryEnabled;
        this.security = security; this.policy = policy; this.store = store;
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
            if (!principal.human() || !policy.humanClient(principal.client())
                    || !principal.scopes().contains("openid")
                    || !principal.scopes().containsAll(policy.requiredScopes())) {
                exchange.sendResponseHeaders(403, -1); return;
            }
            var registration = store.registerHumanWithOutcome(principal.issuer(), principal.subject(),
                    principal.displayName(), principal.email(), Instant.now());
            var user = registration.user();
            org.slf4j.LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                    .addKeyValue("code", registration.created() ? "USER_REGISTERED" : "HUMAN_AUTH_SUCCESS")
                    .addKeyValue("issuer", principal.issuer()).addKeyValue("subject", principal.subject())
                    .addKeyValue("user", user.id()).log("Interactive account authentication");
            JsonObject identity = new JsonObject();
            identity.addProperty("issuer", principal.issuer());
            identity.addProperty("subject", principal.subject());
            identity.addProperty("id", user.id().toString());
            identity.addProperty("state", user.state());
            var roles = new com.google.gson.JsonArray();
            user.roles().stream().sorted().forEach(roles::add);
            identity.add("roles", roles);
            var permissions = new java.util.HashSet<>(security.effectiveHumanPermissions(principal));
            if (!discoveryEnabled) {
                permissions.removeAll(ProviderPolicy.CONSUMER_PERMISSIONS);
                permissions.remove("statistics:read");
            }
            var effective = new com.google.gson.JsonArray();
            permissions.stream().sorted().forEach(effective::add);
            identity.add("effectivePermissions", effective);
            identity.addProperty("registryRead", permissions.contains("registry:read"));
            byte[] body = identity.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        } finally { exchange.close(); }
    }
}
