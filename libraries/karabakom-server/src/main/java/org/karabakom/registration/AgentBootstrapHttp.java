// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/** Public transport metadata only. Never read a catalog, token, or incoming authority. */
final class AgentBootstrapHttp implements HttpHandler {
    static final String PATH = "/.well-known/karabakom";
    private final byte[] response;

    AgentBootstrapHttp(URI mcpResource) {
        var document = new JsonObject();
        document.addProperty("version", "1");
        document.addProperty("authentication", "/api/v1/auth/configuration");
        var rest = new JsonObject();
        rest.addProperty("method", "POST");
        rest.addProperty("scope", "discovery:read");
        rest.addProperty("choices", "/api/v1/discovery/choices");
        rest.addProperty("search", "/api/v1/discovery/search");
        document.add("rest", rest);
        document.addProperty("instructions", "GET authentication for issuer metadata. With an installation "
                + "bearer token POST {} as application/json to choices. POST composition from choices and "
                + "outputs (an array of objects with meaning set to a selected key from choices.outputs) to search.");
        if (mcpResource != null) document.addProperty("mcp", mcpResource.toASCIIString());
        response = document.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override public void handle(HttpExchange exchange) throws IOException {
        AuthenticationConfigurationHttp.serve(exchange, PATH, response);
    }
}
