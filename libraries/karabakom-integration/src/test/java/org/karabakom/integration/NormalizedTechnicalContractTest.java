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
    @Test void publishedMcpEndpointUsesAcquisitionUriProfile() {
        assertDoesNotThrow(() -> AcquisitionGrant.requireEndpoint(java.net.URI.create("https://provider.example/mcp")));
        assertThrows(IllegalArgumentException.class, () -> AcquisitionGrant.requireEndpoint(
                java.net.URI.create("https://user:secret@provider.example/mcp")));
        assertThrows(IllegalArgumentException.class, () -> AcquisitionGrant.requireEndpoint(
                java.net.URI.create("https://provider.example/mcp?token=secret")));
    }

    private static NormalizedTechnicalContract project(IntegrationAdapter adapter,
            IntegrationAdapter.Format format, String document) {
        byte[] bytes = document.getBytes(StandardCharsets.UTF_8);
        var source = new ContractSource(UUID.randomUUID(), "approved", format, adapter.identity());
        return adapter.normalizeContract(source, "revision-1", bytes);
    }

    @Test void mcpAndSupplementedA2aExposeCompleteMeaningSelectors() {
        String catalog = new com.google.gson.Gson().toJson(java.util.Map.of(
                "discover", """
                        {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                        "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                        """,
                "page0", """
                        {"jsonrpc":"2.0","id":1,"result":{"tools":[{"name":"lookup",
                        "description":"Look up an account","inputSchema":{"type":"object",
                        "properties":{"accountId":{"type":"string"}},"required":["accountId"],"additionalProperties":false},
                        "outputSchema":{"type":"object","properties":{"accountName":{"type":"string"}},
                        "required":["accountName"],"additionalProperties":false}}],"ttlMs":0,"cacheScope":"private"}}
                        """));
        var mcp = project(new McpCatalogAdapter(), McpCatalogAdapter.FORMAT, catalog);
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, mcp.completeness());
        assertEquals(3, MatchingSelectorAdapter.inputs(mcp).size());

        String card = """
                {"name":"Agent","description":"Look up accounts","version":"7","capabilities":{},
                 "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"JSONRPC","protocolVersion":"1.0"}],
                 "defaultInputModes":["application/json"],"defaultOutputModes":["application/json"],
                 "skills":[{"id":"lookup","name":"Lookup","description":"Look up an account","tags":[]}]}
                """;
        String supplement = """
                {"skillId":"lookup","schemaDialect":"json-schema-2020-12",
                 "inputSchema":{"type":"object","properties":{"accountId":{"type":"string"}},"required":["accountId"],"additionalProperties":false},
                 "outputSchema":{"type":"object","properties":{"accountName":{"type":"string"}},"required":["accountName"],"additionalProperties":false}}
                """;
        var adapter = new A2aCardAdapter();
        var source = new ContractSource(UUID.randomUUID(), "approved", A2aCardAdapter.FORMAT, adapter.identity());
        var a2a = StructuredSchemaSupplement.normalizeAll(source, "7", card.getBytes(StandardCharsets.UTF_8),
                java.util.Map.of("lookup", supplement.getBytes(StandardCharsets.UTF_8)));
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, a2a.completeness());
        assertEquals(3, MatchingSelectorAdapter.inputs(a2a).size());
    }

    @Test void openApiPreservesOutputPositionAndExplicitEmptyInput() {
        var contract = project(new OpenApiAdapter(), new IntegrationAdapter.Format("openapi",
                "application/json", "3.1.1"), OpenApiAdapterTest.fixture("3.1.1", "Accounts",
                OpenApiAdapterTest.SCHEMA.replace("\"type\":\"object\"", "\"type\":\"object\",\"additionalProperties\":false"))
                .replace("\"default\":{\"description\":\"Unavailable\"}", "\"204\":{\"description\":\"No content\"}"));
        assertEquals(NormalizedTechnicalContract.Origin.OPENAPI, contract.origin());
        assertFalse(contract.declaresSchema(contract.operations().getFirst(),true));
        assertTrue(contract.declaresSchema(contract.operations().getFirst(),false));
        assertEquals(NormalizedTechnicalContract.Completeness.EMPTY,
                contract.operations().getFirst().input().completeness());
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        assertTrue(contract.operations().getFirst().output().positions().getFirst().identity().endsWith("/lines"));
        assertTrue(contract.operations().getFirst().output().positions().getFirst().required());
        assertEquals("array", contract.operations().getFirst().output().positions().getFirst().dataType());
    }

    @Test void mcpUndeclaredOutputDiffersFromExplicitEmpty() {
        String discover = """
                {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                """;
        String tool = """
                {"name":"lookup","description":"Lookup","inputSchema":{"type":"object",
                "properties":{"requiredId":{"type":"string"},"optionalId":{"type":"integer"},
                "rows":{"type":"array","items":{"type":"object","properties":{"code":{"type":"string"}},
                "required":["code"],"additionalProperties":false}}},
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
        assertEquals("array", complete.operations().getFirst().input().positions().stream()
                .filter(p -> p.identity().equals("rows")).findFirst().orElseThrow().dataType());
        bundle.addProperty("page0", bundle.get("page0").getAsString()
                .replace(",\"outputSchema\":{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}", ""));
        var missing = project(adapter, McpCatalogAdapter.FORMAT, bundle.toString());
        assertTrue(complete.declaresSchema(complete.operations().getFirst(),false));
        assertFalse(missing.declaresSchema(missing.operations().getFirst(),false));
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, missing.completeness());
        assertEquals(NormalizedTechnicalContract.Completeness.UNDECLARED,
                missing.operations().getFirst().output().completeness());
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
        assertEquals(List.of("operations", contract.operations().getFirst().identity(), "responses", "200",
                "content", "application/json", "schema", "properties", "id"), position.selectorPath());
        assertEquals("string", position.dataType());
        assertEquals("3.1.1", position.schemaDialect());
    }

    @Test void openApiRetainsRequestAndResponseAlternatives() {
        String document = """
                {"openapi":"3.1.1","info":{"title":"Alternatives","version":"1"},
                "paths":{"/submit":{"post":{"parameters":[{"name":"requestId","in":"query","required":true,
                "schema":{"type":"string"}}],"requestBody":{"required":true,"content":{
                "application/json":{"schema":{"type":"object","additionalProperties":false,
                "properties":{"rows":{"type":"array","minItems":1,"items":{"type":"object",
                "properties":{"code":{"type":"string"}},"required":["code"],"additionalProperties":false}}},"required":["rows"]}},
                "application/xml":{"schema":{"type":"string"}}}},
                "responses":{"200":{"description":"Accepted","content":{"application/json":{"schema":{"type":"integer"}}}},
                "201":{"description":"Created","content":{"application/json":{"schema":{"type":"string"}}}}}}}}}
                """;
        var contract = project(new OpenApiAdapter(), new IntegrationAdapter.Format("openapi",
                "application/json", "3.1.1"), document);
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        var op = contract.operations().getFirst();
        assertEquals(3, op.input().positions().size());
        assertTrue(op.input().positions().stream().anyMatch(p -> p.identity().endsWith("/rows")
                && p.constraints().get("minItems").equals("1")));
        assertEquals(2, op.output().positions().size());
        assertTrue(op.output().positions().stream().anyMatch(p -> p.identity().startsWith("201/")));
        var targets = MatchingSelectorAdapter.inputs(contract);
        String identity = op.identity();
        assertTrue(targets.stream().anyMatch(target -> target.path().equals(List.of("operations", identity))));
        assertTrue(targets.stream().anyMatch(target -> target.path().equals(List.of("operations", identity,
                "parameters", "query/requestId", "schema"))));
        assertTrue(targets.stream().anyMatch(target -> target.path().equals(List.of("operations", identity,
                "requestBody", "content", "application/json", "schema", "properties", "rows", "items",
                "properties", "code"))));
        assertTrue(targets.stream().anyMatch(target -> target.path().equals(List.of("operations", identity,
                "responses", "201", "content", "application/json", "schema"))));
        assertTrue(op.output().positions().stream().anyMatch(position -> position.selectorPath().equals(
                List.of("operations", identity, "responses", "201", "content", "application/json", "schema"))));
        assertEquals(2, op.output().positions().stream().map(NormalizedTechnicalContract.Position::selectorPath)
                .distinct().count());
    }

    @Test void referencedOpenApiMemberKeepsOperationSelectorAndOriginalReference() {
        String document = """
                {"openapi":"3.1.1","info":{"title":"Reference","version":"1"},
                "components":{"schemas":{"Item":{"type":"object","additionalProperties":false,
                "properties":{"id":{"type":"string"}},"required":["id"]}}},
                "paths":{"/items":{"get":{"responses":{"200":{"description":"Found",
                "content":{"application/json":{"schema":{"$ref":"#/components/schemas/Item"}}}}}}}}}
                """;
        var contract = project(new OpenApiAdapter(), new IntegrationAdapter.Format("openapi",
                "application/json", "3.1.1"), document);
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        var position = contract.operations().getFirst().output().positions().getFirst();
        assertTrue(position.sourceSelector().contains("#/components/schemas/Item"));
        assertEquals(List.of("operations", contract.operations().getFirst().identity(), "responses", "200",
                "content", "application/json", "schema", "properties", "id"), position.selectorPath());
        assertTrue(MatchingSelectorAdapter.inputs(contract).stream().anyMatch(input ->
                input.path().equals(position.selectorPath())));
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
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        assertEquals(1, MatchingSelectorAdapter.inputs(contract).size());
        assertEquals(NormalizedTechnicalContract.Completeness.UNDECLARED,
                contract.operations().getFirst().input().completeness());
        assertTrue(contract.operations().getFirst().input().positions().isEmpty());
    }

    @Test void supplementDoesNotSuppressUnrelatedCardDiagnostics() {
        String card = """
                {"name":"Agent","description":"Metadata only","version":"7","capabilities":{},
                "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"GRPC","protocolVersion":"1.0"}],
                "defaultInputModes":["text/plain"],"defaultOutputModes":["text/plain"],
                "skills":[{"id":"lookup","name":"Lookup","description":"Look up item","tags":[]}]}
                """;
        String supplement = """
                {"skillId":"lookup","schemaDialect":"json-schema-2020-12",
                "inputSchema":{"type":"object","properties":{},"additionalProperties":false},
                "outputSchema":{"type":"object","properties":{"id":{"type":"string"}},"required":["id"],"additionalProperties":false}}
                """;
        var source = new ContractSource(UUID.randomUUID(),"approved", A2aCardAdapter.FORMAT,
                new A2aCardAdapter().identity());
        var result = StructuredSchemaSupplement.normalize(source,"7",
                card.getBytes(StandardCharsets.UTF_8),"lookup",supplement.getBytes(StandardCharsets.UTF_8));
        assertEquals(NormalizedTechnicalContract.Completeness.UNSUPPORTED, result.completeness());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("UNSUPPORTED_INTERFACE")));
    }

    @Test void nativeWithoutDeclarationEvidenceRemainsIncompleteAndChecksDigest() {
        var adapter = new SyntheticAdapter();
        var source = new ContractSource(UUID.randomUUID(), "native", new IntegrationAdapter.Format("native",
                "text/plain", "1"), adapter.identity());
        byte[] bytes = "original".getBytes(StandardCharsets.UTF_8);
        var metadata = new TechnicalMetadata("", "", List.of(new TechnicalMetadata.Operation("send", "",
                List.of(), List.of(), List.of("NATIVE"), List.of(), List.of())));
        var contract = NormalizedTechnicalContract.from(new ContractRevision(source, "revision-1",
                OpenApiAdapter.fingerprint(bytes), adapter.identity(), "", new IntegrationAdapter.Result(metadata, List.of())), bytes);
        assertEquals(NormalizedTechnicalContract.Completeness.UNKNOWN, contract.completeness());
        assertThrows(IllegalArgumentException.class, () -> NormalizedTechnicalContract.from(
                new ContractRevision(source, "revision-1", "bad", adapter.identity(), "", adapter.normalize(
                        SyntheticAdapter.FORMAT, "native input")), "original".getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class, () -> new McpCatalogAdapter().normalizeContract(
                new ContractSource(UUID.randomUUID(), "mcp", McpCatalogAdapter.FORMAT,
                        new McpCatalogAdapter().identity()), "r", new byte[] {(byte) 0xff}));
    }

    @Test void nativeProjectedSchemasPreserveTechnicalTypesAndExplicitEmptyDirection() {
        byte[] bytes = "retained RDF".getBytes(StandardCharsets.UTF_8);
        var source = new ContractSource(UUID.randomUUID(), "native", new IntegrationAdapter.Format("native",
                "application/n-quads", "1"), new IntegrationAdapter.Identity("native", "1"));
        var metadata = new TechnicalMetadata("", "", List.of(new TechnicalMetadata.Operation("send", "",
                List.of(), List.of(), List.of("NATIVE"), List.of(), List.of())), """
                {"operations":{"send":{"schemaDialect":"json-schema-2020-12","emptyInput":true,
                "outputSchema":{"type":"object","additionalProperties":false,"properties":{
                "receipt":{"type":"string"},"count":{"type":"integer"}},"required":["receipt"]}}}}
                """);
        var contract = NormalizedTechnicalContract.from(new ContractRevision(source, "v1",
                OpenApiAdapter.fingerprint(bytes), source.adapter(), "", new IntegrationAdapter.Result(metadata, List.of())), bytes);
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        assertEquals(NormalizedTechnicalContract.Completeness.EMPTY, contract.operations().getFirst().input().completeness());
        assertFalse(contract.declaresSchema(contract.operations().getFirst(),true));
        assertTrue(contract.declaresSchema(contract.operations().getFirst(),false));
        var positions = contract.operations().getFirst().output().positions();
        assertEquals("string", positions.getFirst().dataType());
        assertTrue(positions.getFirst().required());
        assertEquals("integer", positions.get(1).dataType());
        assertFalse(positions.get(1).required());
    }

    @Test void nativeNestedScalarOutputRetainsPropertyMatchingEligibility() {
        byte[] bytes = "retained Native packet".getBytes(StandardCharsets.UTF_8);
        var source = new ContractSource(UUID.randomUUID(), "native", new IntegrationAdapter.Format("native",
                "application/n-quads", "1"), new IntegrationAdapter.Identity("native", "1"));
        var metadata = new TechnicalMetadata("", "", List.of(new TechnicalMetadata.Operation("read", "",
                List.of(), List.of(), List.of("NATIVE"), List.of(), List.of())), """
                {"operations":{"read":{"name":"read","emptyInput":true,"schemaDialect":"json-schema-2020-12",
                "outputSchema":{"type":"object","additionalProperties":false,"properties":{
                "rows":{"type":"array","items":{"type":"object","additionalProperties":false,
                "properties":{"volume":{"type":"number","title":"window volume"}}}}}}}}}
                """);
        var contract = NormalizedTechnicalContract.from(new ContractRevision(source, "v1",
                OpenApiAdapter.fingerprint(bytes), source.adapter(), "",
                new IntegrationAdapter.Result(metadata, List.of())), bytes);
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE, contract.completeness());
        var nested = MatchingSelectorAdapter.inputs(contract).stream()
                .filter(input -> input.path().equals(List.of("operations", "read", "outputSchema", "properties",
                        "rows", "items", "properties", "volume"))).findFirst().orElseThrow();
        assertTrue(nested.scalarOutputProperty());
    }

    @Test void admittedSourceAnnotationDigestSurvivesSchemaValidation() {
        byte[] bytes="retained Native evidence".getBytes(StandardCharsets.UTF_8);
        var source=new ContractSource(UUID.randomUUID(),"native",new IntegrationAdapter.Format("native",
                "application/n-quads","1"),new IntegrationAdapter.Identity("native","1"));
        String digest="a".repeat(64);
        String document="""
                {"operations":{"read":{"name":"read","emptyInput":true,"schemaDialect":"json-schema-2020-12",
                "outputSchema":{"type":"object","additionalProperties":false,"properties":{
                "batch":{"type":"object","additionalProperties":false,"title":"item batch",
                "annotationDigests":["DIGEST"]}}}}}}
                """.replace("DIGEST",digest);
        var operation=new TechnicalMetadata.Operation("read","",List.of(),List.of(),List.of("NATIVE"),
                List.of(),List.of());
        var metadata=new TechnicalMetadata("","",List.of(operation),document);
        var revision=new ContractRevision(source,"v1",OpenApiAdapter.fingerprint(bytes),source.adapter(),"",
                new IntegrationAdapter.Result(metadata,List.of()));
        var contract=NormalizedTechnicalContract.from(revision,bytes);
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE,contract.completeness());
        assertEquals(List.of(digest),MatchingSelectorAdapter.inputs(contract).stream()
                .filter(input -> input.path().getLast().equals("batch"))
                .findFirst().orElseThrow().technical().references());
        var malformed=new TechnicalMetadata("","",List.of(operation),document.replace(digest,"not-a-digest"));
        assertEquals(NormalizedTechnicalContract.Completeness.UNSUPPORTED,
                NormalizedTechnicalContract.from(new ContractRevision(source,"v1",OpenApiAdapter.fingerprint(bytes),
                        source.adapter(),"",new IntegrationAdapter.Result(malformed,List.of())),bytes).completeness());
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

    @Test void openObjectRemainsUnknownButTypedArrayIsComplete() {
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
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE,
                nested.operations().getFirst().output().completeness());
        var array = nested.operations().getFirst().output().positions().getFirst();
        assertEquals("array", array.dataType());
        assertEquals("{\"type\":\"string\"}", array.constraints().get("items"));
        assertTrue(array.constraints().get("parent").contains("additionalProperties"));
        assertThrows(IllegalArgumentException.class, () -> project(adapter, format, base.formatted(
                "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"items\":{\"type\":\"array\"}}")));
        var structured = project(adapter, format, base.formatted(
                "{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"items\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"additionalProperties\":false,\"properties\":{\"id\":{\"type\":\"string\"}},\"required\":[\"id\"]}}}}"));
        assertEquals(NormalizedTechnicalContract.Completeness.COMPLETE,
                structured.operations().getFirst().output().completeness());
    }
}
