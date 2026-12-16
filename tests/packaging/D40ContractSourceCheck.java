// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.karabakom.integration.A2aCardAdapter;
import org.karabakom.integration.ContractSource;
import org.karabakom.integration.IntegrationAdapter;
import org.karabakom.integration.McpCatalogAdapter;
import org.karabakom.integration.OpenApiAdapter;
import org.karabakom.integration.StructuredSchemaSupplement;

/** Checks that the synthetic D40 documents fit the already supported acquisition adapters. */
public final class D40ContractSourceCheck {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        var openapi = new OpenApiAdapter(true).normalize(
                new IntegrationAdapter.Format("openapi","application/json","3.1.1"),
                Files.readString(root.resolve("maintenance-management-openapi.json")));
        if (openapi.candidate() == null || openapi.candidate().operations().size() != 2)
            throw new AssertionError("D40 OpenAPI source rejected: " + openapi.diagnostics());
        String listing = Files.readString(root.resolve("equipment-diagnostics-tools.json"));
        String discover = """
                {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
                "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
                """;
        var mcp = new McpCatalogAdapter().normalize(
                new IntegrationAdapter.Format("mcp","application/json","2026-07-28"),
                new Gson().toJson(Map.of("discover",discover,"page0",listing)));
        if (mcp.candidate() == null || mcp.candidate().operations().size() != 2)
            throw new AssertionError("D40 MCP source rejected: " + mcp.diagnostics());
        var a2a = new A2aCardAdapter().normalize(
                new IntegrationAdapter.Format("a2a","application/json","1.0.1"),
                Files.readString(root.resolve("maintenance-planning-agent.json")));
        if (a2a.candidate() == null || a2a.candidate().operations().size() != 2)
            throw new AssertionError("D40 A2A source rejected: " + a2a.diagnostics());
        var source = new ContractSource(UUID.nameUUIDFromBytes("d40-a2a".getBytes()),
                "https://planning.example.invalid/a2a",
                new IntegrationAdapter.Format("a2a","application/json","1.0.1"),
                new IntegrationAdapter.Identity("a2a","1"));
        byte[] card = Files.readAllBytes(root.resolve("maintenance-planning-agent.json"));
        var supplemented = StructuredSchemaSupplement.normalizeAll(source,"1",card,Map.of(
                "planPreventiveMaintenance",Files.readAllBytes(root.resolve("plan-preventive-maintenance-supplement.json")),
                "coordinateCorrectiveMaintenance",Files.readAllBytes(root.resolve("coordinate-corrective-maintenance-supplement.json"))));
        if (supplemented.operations().size() != 2 || supplemented.operations().stream().anyMatch(
                operation -> operation.input().positions().isEmpty() || operation.output().positions().isEmpty()))
            throw new AssertionError("D40 A2A supplemental schemas unavailable");
        System.out.println("D40_SOURCE_ADAPTERS openapi=2 mcp=2 a2a=2 supplements=2");
    }
}
