// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.matching.DeterministicMatching.Trace;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.persistence.*;
import org.karabakom.setup.Installation;

/** Captures actual adapter normalization followed by matching over its returned contract. */
class ProtocolCaptureTest {
    private static String fixture(Class<?> type, String field) throws Exception {
        Field f = type.getDeclaredField(field); f.setAccessible(true);
        return (String) f.get(null);
    }

    private static String mcpPage(String tool) throws Exception {
        Method m = McpCatalogAdapterTest.class.getDeclaredMethod("page", String.class, String.class);
        m.setAccessible(true);
        return (String) m.invoke(null, tool, null);
    }

    @Test void capture() throws Exception {
        var gson = new Gson();
        var root = Files.createTempDirectory("ar2-protocol-");
        var rows = new JsonArray();
        try {
            String config = Files.readString(Path.of(System.getProperty("parity.config"), "karabakom.example.yaml"));
            Files.writeString(root.resolve("karabakom.yaml"), config + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
            var installation = new Installation(root); installation.apply();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                long end = System.nanoTime() + Duration.ofMinutes(5).toNanos();
                var index = new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), end);
                var openapi = new OpenApiAdapter();
                var openapiFormat = new IntegrationAdapter.Format("openapi", "application/json", "3.1.1");
                String schema = OpenApiAdapterTest.SCHEMA;
                String openapiDocument = OpenApiAdapterTest.fixture("3.1.1", "Accounts", schema);
                record(openapi, openapiFormat, openapiDocument, "openapi", index, rows, gson);

                var mcp = new McpCatalogAdapter();
                var bundle = new JsonObject();
                bundle.addProperty("discover", fixture(McpCatalogAdapterTest.class, "DISCOVER"));
                bundle.addProperty("page0", mcpPage(fixture(McpCatalogAdapterTest.class, "TOOL")));
                record(mcp, McpCatalogAdapter.FORMAT, bundle.toString(), "mcp", index, rows, gson);

                var a2a = new A2aCardAdapter();
                record(a2a, A2aCardAdapter.FORMAT, fixture(A2aCardAdapterTest.class, "CARD"),
                        "a2a", index, rows, gson);
            }
            Files.writeString(Path.of(System.getProperty("parity.output")), gson.toJson(rows));
        } finally {
            try (var paths = Files.walk(root)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }
    }

    private static void record(IntegrationAdapter adapter, IntegrationAdapter.Format format, String document,
            String id, InstalledConceptIndex index, JsonArray rows, Gson gson) {
        var normalized = adapter.normalize(format, document);
        var row = new JsonObject();
        row.addProperty("id", id);
        row.add("identity", gson.toJsonTree(adapter.identity()));
        row.add("format", gson.toJsonTree(format));
        row.add("supportedFormats", gson.toJsonTree(adapter.formats().stream()
                .sorted(Comparator.comparing(IntegrationAdapter.Format::sourceType)
                        .thenComparing(IntegrationAdapter.Format::mediaType)
                        .thenComparing(IntegrationAdapter.Format::version)).toList()));
        row.add("metadata", gson.toJsonTree(normalized.candidate()));
        row.add("diagnostics", gson.toJsonTree(normalized.diagnostics()));
        var matched = new JsonArray();
        if (normalized.candidate() != null) {
            var contract = JsonParser.parseString(normalized.candidate().contractJson());
            var supported = new ArrayList<String>();
            selectors(contract, contract, new ArrayList<>(), supported);
            Collections.sort(supported);
            row.add("supportedSelectors", gson.toJsonTree(supported));
            var operations = contract.getAsJsonObject().getAsJsonObject("operations");
            String key = operations.keySet().iterator().next();
            var paths = new ArrayList<List<String>>();
            paths.add(List.of("operations", key));
            if (id.equals("mcp")) {
                paths.add(List.of("operations", key, "inputSchema", "properties", "accountId"));
                paths.add(List.of("operations", key, "outputSchema", "properties", "accountName"));
            } else if (id.equals("openapi")) {
                var op = operations.getAsJsonObject(key);
                if (op.has("responses")) paths.add(List.of("operations", key, "responses", "200", "content", "application/json", "schema"));
            }
            for (var path : paths) {
                var category = MappingTarget.category(path);
                var selector = new SemanticMappingManifest.Selector(category, path);
                var trace = new Trace();
                var decision = MatchingSelectorAdapter.decide(index, contract, selector,
                        System.nanoTime() + Duration.ofSeconds(30).toNanos(), new long[1], trace);
                var item = new JsonObject();
                item.add("selector", gson.toJsonTree(selector));
                item.addProperty("outcome", decision.outcome().name());
                item.addProperty("reason", decision.reason());
                item.add("proposals", gson.toJsonTree(decision.proposals()));
                item.add("rejected", gson.toJsonTree(decision.rejected()));
                item.add("retrieved", gson.toJsonTree(trace.retrieved()));
                item.add("reviewable", gson.toJsonTree(trace.reviewable()));
                item.add("strongEligible", gson.toJsonTree(trace.strongEligible()));
                item.add("additional", gson.toJsonTree(trace.additional()));
                item.addProperty("omitted", trace.omitted());
                item.addProperty("omittedContradictory", trace.omittedContradictory());
                item.addProperty("evaluationLimited", trace.evaluationLimited());
                matched.add(item);
            }
        }
        row.add("matching", matched);
        rows.add(row);
    }

    private static void selectors(JsonElement contract, JsonElement element, ArrayList<String> path, List<String> supported) {
        if (!element.isJsonObject() || path.size() >= 24) return;
        for (var entry : element.getAsJsonObject().entrySet()) {
            path.add(entry.getKey());
            if (path.size() >= 2) {
                try {
                    var category = MappingTarget.category(path);
                    var selector = new SemanticMappingManifest.Selector(category, path);
                    MappingTarget.resolve(contract, selector);
                    supported.add(category.name() + ":" + new Gson().toJson(path));
                } catch (IllegalArgumentException ignored) { }
            }
            selectors(contract, entry.getValue(), path, supported);
            path.removeLast();
        }
    }
}
