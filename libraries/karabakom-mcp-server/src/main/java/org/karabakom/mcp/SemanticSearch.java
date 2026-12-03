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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.karabakom.registration.RegistrationHttp.DiscoverySearch;
import org.karabakom.security.ResourceServer.Principal;
import org.slf4j.LoggerFactory;

/** Fixed SDK catalog exposing the installation's existing consumer discovery operation.
 * The servlet authenticates before reaching the catalog. Only its request-local principal
 * and correlation identifier identify the caller. The shared route owns validation,
 * visibility, workload admission and matching. Results are the authorized REST JSON
 * projection, with protocol envelopes supplied by the SDK. No provider is contacted.
 * Errors and audit events omit caller-supplied payloads and internal exception details. */
final class SemanticSearch implements McpSyncToolRepository {
    private final DiscoverySearch search;
    private final McpJsonMapper mapper;
    private final McpSyncTool tool;

    private SemanticSearch(DiscoverySearch search, McpJsonMapper mapper) throws IOException {
        this.search = Objects.requireNonNull(search);
        this.mapper = mapper;
        var schemas = new SearchSchemas();
        var definition = Tool.builder("semantic_search", schemas.bundle("Search"))
                .title("Search enterprise capabilities")
                .description("Search registered enterprise capabilities using structured semantic requirements. "
                        + "Returns authorized candidates and explains compatible, conditional and rejected outcomes. "
                        + "Does not interpret natural language, execute provider operations or retrieve business or customer data.")
                .outputSchema(schemas.bundle("Response"))
                .annotations(ToolAnnotations.builder().readOnlyHint(true).openWorldHint(false).build()).build();
        tool = McpSyncTool.of(definition, this::call);
    }

    static ToolsFeature feature(DiscoverySearch search, McpJsonMapper mapper) throws IOException {
        var validator = McpJsonDefaults.getSchemaValidator();
        // SDK validation diagnostics can include instance values. Keep those local.
        return ToolsFeature.ofSync(new SemanticSearch(search, mapper), mapper, (schema, value) -> {
            var result = validator.validate(schema, value);
            return result.valid() ? result : ValidationResponse.asInvalid("SCHEMA_MISMATCH");
        }, 0, CacheScope.PRIVATE);
    }

    @Override public ToolsPage list(McpRequestContext context, String cursor) {
        return new ToolsPage(List.of(tool.definition()), null, 0L, CacheScope.PRIVATE);
    }

    @Override public McpSyncTool find(McpRequestContext context, String name) {
        return tool.definition().name().equals(name) ? tool : null;
    }

    private McpSyncResponse<CallToolOutcome> call(McpRequestContext context, CallToolRequest request) {
        var principal = (Principal) context.transportContext().get(McpAdmission.CONSUMER);
        var correlation = (UUID) context.transportContext().get(McpAdmission.CORRELATION);
        String code = "DISCOVERY_UNAVAILABLE";
        try {
            if (principal == null || correlation == null) throw new SecurityException();
            byte[] arguments = mapper.writeValueAsBytes(request.arguments());
            String result = search.search(principal, arguments, correlation);
            var structured = mapper.readValue(result, Map.class);
            code = "DISCOVERY_SEARCH";
            return McpSyncResponse.result(CallToolResult.builder().structuredContent(structured)
                    .addContent(TextContent.builder(result).build()).isError(false).build());
        } catch (SecurityException denied) {
            code = "RESOURCE_DENIED";
        } catch (RuntimeException failure) {
            code = switch (Objects.toString(failure.getMessage(), "")) {
                case "RATE_LIMITED", "BODY_TOO_LARGE", "DISCOVERY_LIMIT", "COMPOSITION_MISMATCH", "STALE_SNAPSHOT",
                        "DISCOVERY_TIMEOUT", "INVALID_REFERENCE", "UNSUPPORTED_CRITERION", "AGGREGATION_DURATION_UNSUPPORTED",
                        "MALFORMED_REQUEST" -> failure.getMessage();
                default -> failure instanceof IllegalArgumentException ? "INVALID_REQUIREMENT" : "DISCOVERY_UNAVAILABLE";
            };
        } catch (IOException failure) {
            code = "DISCOVERY_UNAVAILABLE";
        } finally {
            LoggerFactory.getLogger("org.karabakom.security.audit").atInfo()
                    .addKeyValue("correlation", correlation).addKeyValue("operation", "semantic_search")
                    .addKeyValue("client", principal == null ? null : principal.client())
                    .addKeyValue("code", code).log("MCP discovery decision");
        }
        return McpSyncResponse.result(CallToolResult.builder().isError(true)
                .addContent(TextContent.builder(code).build()).build());
    }
}
