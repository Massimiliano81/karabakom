// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the common private projection against retained production adapters. */
class NormalizedTechnicalContractTest {
    private static NormalizedTechnicalContract project(IntegrationAdapter adapter,
            IntegrationAdapter.Format format, String document) {
        byte[] bytes = document.getBytes(StandardCharsets.UTF_8);
        var source = new ContractSource(UUID.randomUUID(), "approved", format, adapter.identity());
        return adapter.normalizeContract(source, "revision-1", bytes);
    }

    @Test void openApiPreservesOutputPositionAndExplicitEmptyInput() {
        var contract = project(new OpenApiAdapter(), new IntegrationAdapter.Format("openapi",
                "application/json", "3.1.1"), OpenApiAdapterTest.fixture("3.1.1", "Accounts",
                OpenApiAdapterTest.SCHEMA));
        assertEquals(NormalizedTechnicalContract.Origin.OPENAPI, contract.origin());
        assertEquals(NormalizedTechnicalContract.Completeness.EMPTY,
                contract.operations().getFirst().input().completeness());
        assertNotEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        assertTrue(contract.operations().getFirst().output().positions().getFirst().identity().endsWith("/lines"));
        assertTrue(contract.operations().getFirst().output().positions().getFirst().required());
    }

    @Test void mcpMissingOutputCannotBeCompleteAndEmptyOutputIsExplicit() {
        String discover = """
                {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                """;
        String tool = """
                {"name":"lookup","description":"Lookup","inputSchema":{"type":"object",
                "properties":{"requiredId":{"type":"string"},"optionalId":{"type":"integer"}},
                "required":["requiredId"],"additionalProperties":false},"outputSchema":{"type":"object","properties":{},"additionalProperties":false}}
                """;
        var bundle = new JsonObject();
        bundle.addProperty("discover", discover);
        bundle.addProperty("page0", "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"tools\":[" + tool +
                "],\"ttlMs\":0,\"cacheScope\":\"private\"}}");
        var adapter = new McpCatalogAdapter();
        var complete = project(adapter, McpCatalogAdapter.FORMAT, bundle.toString());
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, complete.completeness());
        assertEquals(NormalizedTechnicalContract.Completeness.EMPTY,
                complete.operations().getFirst().output().completeness());
        assertTrue(complete.operations().getFirst().input().positions().stream()
                .filter(p -> p.identity().equals("requiredId")).findFirst().orElseThrow().required());
        assertFalse(complete.operations().getFirst().input().positions().stream()
                .filter(p -> p.identity().equals("optionalId")).findFirst().orElseThrow().required());
        bundle.addProperty("page0", bundle.get("page0").getAsString()
                .replace(",\"outputSchema\":{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}", ""));
        var missing = project(adapter, McpCatalogAdapter.FORMAT, bundle.toString());
        assertEquals(NormalizedTechnicalContract.Completeness.MISSING, missing.completeness());
    }

    @Test void openApiResolvedReferenceRetainsSourceSelector() {
        String document = OpenApiAdapterTest.fixture("3.1.1", "Accounts",
                "{\"$ref\":\"#/components/schemas/Item\"}").replace("\"paths\":",
                "\"components\":{\"schemas\":{\"Item\":{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}}},\"paths\":");
        var contract = project(new OpenApiAdapter(), new IntegrationAdapter.Format("openapi",
                "application/json", "3.1.1"), document);
        assertNotEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        var position = contract.operations().getFirst().output().positions().getFirst();
        assertTrue(position.sourceSelector().contains("#/components/schemas/Item"));
        assertEquals("string", position.dataType());
        assertEquals("3.1.1", position.schemaDialect());
    }

    @Test void a2aCardProseNeverEstablishesStructuredPositions() {
        String card = """
                {"name":"Agent","description":"Metadata only","version":"1",
                "capabilities":{},"supportedInterfaces":[{"url":"https://agent.example/a2a",
                "protocolBinding":"JSONRPC","protocolVersion":"1.0"}],
                "defaultInputModes":["text/plain"],"defaultOutputModes":["text/plain"],
                "skills":[{"id":"lookup","name":"Lookup","description":"Look up item","tags":[]}]}
                """;
        var contract = project(new A2aCardAdapter(), A2aCardAdapter.FORMAT, card);
        assertEquals(NormalizedTechnicalContract.Completeness.MISSING, contract.completeness());
        assertTrue(contract.diagnostics().stream().anyMatch(d -> d.code().equals("MISSING_STRUCTURED_CONTRACT")));
        assertTrue(contract.operations().getFirst().input().positions().isEmpty());
    }

    @Test void nativeRequiresExplicitStructureAndDigestVerification() {
        var adapter = new SyntheticAdapter();
        var source = new ContractSource(UUID.randomUUID(), "native", new IntegrationAdapter.Format("native",
                "text/plain", "1"), adapter.identity());
        var output = new NormalizedTechnicalContract.Position(NormalizedTechnicalContract.Direction.OUTPUT,
                "receipt", true, "1..1", "string", "", "operations/send/output/receipt", "",
                "native", java.util.Map.of());
        var operation = new NormalizedTechnicalContract.Operation("send", "Send", "local",
                java.util.Map.of(), new NormalizedTechnicalContract.DirectionEvidence(
                        NormalizedTechnicalContract.Completeness.EMPTY, List.of()),
                new NormalizedTechnicalContract.DirectionEvidence(
                        NormalizedTechnicalContract.Completeness.COMPLETE, List.of(output)));
        var contract = NormalizedTechnicalContract.nativeDeclaration(source, "original".getBytes(StandardCharsets.UTF_8),
                "revision-1", new TechnicalMetadata("", "", List.of()), List.of(operation));
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        assertThrows(IllegalArgumentException.class, () -> NormalizedTechnicalContract.from(
                new ContractRevision(source, "revision-1", "bad", adapter.identity(), "", adapter.normalize(
                        SyntheticAdapter.FORMAT, "native input")), "original".getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class, () -> new McpCatalogAdapter().normalizeContract(
                new ContractSource(UUID.randomUUID(), "mcp", McpCatalogAdapter.FORMAT,
                        new McpCatalogAdapter().identity()), "r", new byte[] {(byte) 0xff}));
    }

    @Test void unknownAndContradictorySchemasNeverBecomeEmptyOrComplete() {
        var format = McpCatalogAdapter.FORMAT;
        var source = new ContractSource(UUID.randomUUID(), "approved", format,
                new McpCatalogAdapter().identity());
        byte[] bytes = "exact acquired evidence".getBytes(StandardCharsets.UTF_8);
        var legacy = new TechnicalMetadata.Operation("tool", "", List.of(), List.of(),
                List.of("MCP"), List.of(), List.of());
        var unknown = new TechnicalMetadata("", "", List.of(legacy), """
                {"operations":{"tool":{"name":"tool","inputSchema":{"type":"object",
                "properties":{"value":{"description":"Unstructured"}}},
                "outputSchema":{"type":"object","properties":{},"additionalProperties":false}}}}
                """);
        var projected = NormalizedTechnicalContract.from(new ContractRevision(source, "r1",
                OpenApiAdapter.fingerprint(bytes), source.adapter(), "", new IntegrationAdapter.Result(
                        unknown, List.of())), bytes);
        assertEquals(NormalizedTechnicalContract.Completeness.UNKNOWN, projected.completeness());
        assertEquals(NormalizedTechnicalContract.Completeness.EMPTY,
                projected.operations().getFirst().output().completeness());

        var contradictory = new TechnicalMetadata("", "", List.of(legacy), """
                {"operations":{"tool":{"name":"tool","inputSchema":{"type":"object",
                "properties":{},"required":["absent"]},
                "outputSchema":{"type":"object","properties":{},"additionalProperties":false}}}}
                """);
        var conflict = NormalizedTechnicalContract.from(new ContractRevision(source, "r2",
                OpenApiAdapter.fingerprint(bytes), source.adapter(), "", new IntegrationAdapter.Result(
                        contradictory, List.of())), bytes);
        assertEquals(NormalizedTechnicalContract.Completeness.CONTRADICTORY, conflict.completeness());
    }

    @Test void openObjectAndNestedArrayCannotBeClaimedComplete() {
        String base = OpenApiAdapterTest.fixture("3.1.1", "Accounts", "%s")
                .replace("\"default\":{\"description\":\"Unavailable\"}",
                        "\"204\":{\"description\":\"No content\"}");
        var adapter = new OpenApiAdapter();
        var format = new IntegrationAdapter.Format("openapi", "application/json", "3.1.1");
        var open = project(adapter, format, base.formatted(
                "{\"type\":\"object\",\"properties\":{\"id\":{\"type\":\"string\"}}}"));
        assertEquals(NormalizedTechnicalContract.Completeness.UNKNOWN,
                open.operations().getFirst().output().completeness());
        var nested = project(adapter, format, base.formatted(
                "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"items\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}}}"));
        assertEquals(NormalizedTechnicalContract.Completeness.UNSUPPORTED,
                nested.operations().getFirst().output().completeness());
    }
}
