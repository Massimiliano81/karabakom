// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.schema.JsonSchemaValidator.ValidationResponse;
import io.modelcontextprotocol.modern.McpSchema.*;
import io.modelcontextprotocol.modern.server.McpRequestContext;
import io.modelcontextprotocol.modern.server.McpSyncResponse;
import io.modelcontextprotocol.modern.server.feature.*;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.karabakom.registration.RegistrationHttp.DiscoverySearch;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Principal;
import org.slf4j.LoggerFactory;

/**
 * Fixed read-only catalog for the installation's semantic operations. A request sees
 * the intersection of verified token scopes and enabled local consumer permissions.
 * Dispatch checks the same policy before schema validation and propagates only the
 * verifier-bound principal and server correlation to the bounded application route.
 * Structured and text representations derive from one authorized result. Diagnostics
 * and audit events omit payloads and internal exception messages.
 */
final class SemanticTools implements McpSyncToolRepository {
    private final DiscoverySearch search;
    private final McpJsonMapper mapper;
    private final ResourceServer verifier;
    private final Map<String, McpSyncTool> catalog = new java.util.LinkedHashMap<>();

    private SemanticTools(DiscoverySearch search, McpJsonMapper mapper, ResourceServer verifier) throws IOException {
        this.search = Objects.requireNonNull(search);
        this.mapper = mapper;
        this.verifier = verifier;
        var schemas = new SearchSchemas();
        var definition = Tool.builder("semantic_search", schemas.bundle("Search"))
                .title("Search enterprise capabilities")
                .description("Search registered enterprise capabilities using structured semantic requirements. "
                        + "Returns authorized candidates and explains compatible, conditional and rejected outcomes. "
                        + "Does not interpret natural language, execute provider operations or retrieve business or customer data.")
                .outputSchema(schemas.bundle("Response"))
                .annotations(ToolAnnotations.builder().readOnlyHint(true).openWorldHint(false).build()).build();
        catalog.put(definition.name(), McpSyncTool.of(definition, this::call));
        register("semantic_concepts", "Look up ontology concepts", "Inspect installed ontology labels and directly asserted named relationships.", "Concept");
        register("semantic_describe", "Describe a published resource", "Inspect a granted current offering, contract or binding revision.", "Detail");
    }

    private void register(String name, String title, String description, String schema) throws IOException {
        var schemas = new SearchSchemas("/exploration-v1.yaml");
        var definition = Tool.builder(name, schemas.bundle(schema + "Input")).title(title).description(description)
                .outputSchema(schemas.bundle(schema + "Output"))
                .annotations(ToolAnnotations.builder().readOnlyHint(true).openWorldHint(false).build()).build();
        catalog.put(name, McpSyncTool.of(definition, this::call));
    }

    static ToolsFeature feature(DiscoverySearch search, McpJsonMapper mapper, ResourceServer verifier) throws IOException {
        var validator = McpJsonDefaults.getSchemaValidator();
        // SDK validation diagnostics can include instance values. Keep those local.
        return ToolsFeature.ofSync(new SemanticTools(search, mapper, verifier), mapper, (schema, value) -> {
            var result = validator.validate(schema, value);
            return result.valid() ? result : ValidationResponse.asInvalid("SCHEMA_MISMATCH");
        }, 0, CacheScope.PRIVATE);
    }

    @Override public ToolsPage list(McpRequestContext context, String cursor) {
        return new ToolsPage(catalog.values().stream().filter(t -> allowed(context, t.definition().name())).map(McpSyncTool::definition).toList(), null, 0L, CacheScope.PRIVATE);
    }

    @Override public McpSyncTool find(McpRequestContext context, String name) {
        if (!catalog.containsKey(name)) return null;
        var principal = (Principal) context.transportContext().get(McpAdmission.CONSUMER);
        String required = permission(name);
        if (verifier.permitsConsumer(principal, required)) {
            verifier.consumerGrant(principal, required, false, (UUID) context.transportContext().get(McpAdmission.CORRELATION));
            return catalog.get(name);
        }
        if (!principal.scopes().contains(required) && verifier.hasLocalConsumerPermission(principal, required)) {
            var stepUp = (McpAdmission.ScopeChallenge) context.transportContext().get(McpAdmission.STEP_UP);
            stepUp.required = required;
        }
        LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                .addKeyValue("correlation", context.transportContext().get(McpAdmission.CORRELATION))
                .addKeyValue("operation", name).addKeyValue("client", principal.client())
                .addKeyValue("code", principal.scopes().contains(required) ? "RESOURCE_DENIED" : "SCOPE_DENIED")
                .log("MCP tool access denied");
        return null;
    }

    private boolean allowed(McpRequestContext context, String name) {
        var principal = (Principal) context.transportContext().get(McpAdmission.CONSUMER);
        return verifier.permitsConsumer(principal, permission(name));
    }

    static String permission(String name) {
        return switch (name) {
            case "semantic_search" -> "discovery:read";
            case "semantic_concepts" -> "concepts:read";
            case "semantic_describe" -> "describe:read";
            default -> null;
        };
    }

    private McpSyncResponse<CallToolOutcome> call(McpRequestContext context, CallToolRequest request) {
        var principal = (Principal) context.transportContext().get(McpAdmission.CONSUMER);
        var correlation = (UUID) context.transportContext().get(McpAdmission.CORRELATION);
        String code = "DISCOVERY_UNAVAILABLE";
        try {
            if (principal == null || correlation == null) throw new SecurityException();
            byte[] arguments = mapper.writeValueAsBytes(request.arguments());
            String result = switch (request.name()) {
                case "semantic_search" -> search.search(principal, arguments, correlation);
                case "semantic_concepts" -> search.explore("concepts", principal, arguments, correlation);
                case "semantic_describe" -> search.explore("describe", principal, arguments, correlation);
                default -> throw new SecurityException();
            };
            var structured = mapper.readValue(result, Map.class);
            code = request.name().equals("semantic_search") ? "DISCOVERY_SEARCH" : "SUCCESS";
            return McpSyncResponse.result(CallToolResult.builder().structuredContent(structured)
                    .addContent(TextContent.builder(result).build()).isError(false).build());
        } catch (SecurityException denied) {
            code = "RESOURCE_DENIED";
        } catch (RuntimeException failure) {
            code = switch (Objects.toString(failure.getMessage(), "")) {
                case "RESOURCE_NOT_AVAILABLE", "RATE_LIMITED", "BODY_TOO_LARGE", "DISCOVERY_LIMIT", "COMPOSITION_MISMATCH", "STALE_SNAPSHOT",
                        "DISCOVERY_TIMEOUT", "INVALID_REFERENCE", "UNSUPPORTED_CRITERION", "AGGREGATION_DURATION_UNSUPPORTED",
                        "MALFORMED_REQUEST" -> failure.getMessage();
                default -> failure instanceof IllegalArgumentException ? "INVALID_REQUIREMENT" : "DISCOVERY_UNAVAILABLE";
            };
        } catch (IOException failure) {
            code = "DISCOVERY_UNAVAILABLE";
        } finally {
            var events = LoggerFactory.getLogger("org.karabakom.application.mcp");
            var event = switch (code) {
                case "SUCCESS" -> events.atDebug();
                case "DISCOVERY_SEARCH" -> events.atInfo();
                case "DISCOVERY_UNAVAILABLE", "DISCOVERY_TIMEOUT" -> events.atError();
                default -> events.atWarn();
            };
            event.addKeyValue("correlation", correlation).log(code);
            LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                    .addKeyValue("correlation", correlation).addKeyValue("operation", request.name())
                    .addKeyValue("client", principal == null ? null : principal.client())
                    .addKeyValue("code", code).log("MCP discovery decision");
        }
        return McpSyncResponse.result(CallToolResult.builder().isError(true)
                .addContent(TextContent.builder(code).build()).build());
    }
}
