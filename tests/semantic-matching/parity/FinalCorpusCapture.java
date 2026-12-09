// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.matching.DeterministicMatching.Trace;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.persistence.*;
import org.karabakom.setup.Installation;

/** Test-only final adapter for retained normalized schema fixtures. */
class CorpusCaptureTest {
    @Test void capture() throws Exception {
        var gson = new Gson();
        var input = JsonParser.parseString(Files.readString(Path.of(System.getProperty("parity.input")))).getAsJsonArray();
        var output = new JsonArray();
        var roots = new ArrayList<Path>();
        try {
            for (String profile : List.of("Native", "Banking", "Insurance", "Manufacturing", "Combined")) {
                var root = Files.createTempDirectory("ar2-parity-"); roots.add(root);
                String config = switch (profile) {
                    case "Combined" -> "karabakom:\n  setup: {version: 1, ontologies: {iof: {}, saref: {}, ssn: {}, insurance: {}, fibo: {}}}\n";
                    case "Native" -> Files.readString(Path.of(System.getProperty("parity.config"), "karabakom.example.yaml"));
                    default -> Files.readString(Path.of(System.getProperty("parity.config"), profile.toLowerCase(Locale.ROOT) + ".yaml"));
                };
                Files.writeString(root.resolve("karabakom.yaml"), config + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
                var installation = new Installation(root); installation.apply();
                Files.copy(root.resolve("karabakom.lock.json"), Path.of(System.getProperty("parity.output") + "-" + profile + ".lock.json"), StandardCopyOption.REPLACE_EXISTING);
                try (var store = Tdb2KnowledgeStore.create(installation)) {
                    long end = System.nanoTime() + Duration.ofMinutes(5).toNanos();
                    var index = new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), end);
                    for (var item : input) {
                        var row = item.getAsJsonObject();
                        if (!profile.equals(row.get("profile").getAsString())) continue;
                        var selectorJson = row.getAsJsonObject("selector");
                        var path = new ArrayList<String>();
                        selectorJson.getAsJsonArray("path").forEach(segment -> path.add(segment.getAsString()));
                        var selector = new SemanticMappingManifest.Selector(
                                SemanticMappingManifest.Target.valueOf(selectorJson.get("target").getAsString()), path);
                        var schemas = new JsonObject();
                        row.getAsJsonObject("schemas").entrySet().forEach(entry ->
                                schemas.add("root#/components/schemas/" + entry.getKey(), entry.getValue()));
                        var contract = new JsonObject(); contract.add("schemas", schemas);
                        if (row.has("operations")) contract.add("operations", row.get("operations"));
                        var trace = new Trace();
                        var decision = MatchingSelectorAdapter.decide(index, contract, selector,
                                System.nanoTime() + Duration.ofSeconds(30).toNanos(), new long[1], trace);
                        var result = new JsonObject();
                        result.addProperty("id", row.get("id").getAsString());
                        result.addProperty("profile", profile);
                        result.addProperty("composition", index.composition);
                        result.add("selector", gson.toJsonTree(selector));
                        if (row.has("operations")) {
                            try {
                                var node = MappingTarget.resolve(contract, selector);
                                if (node.isJsonObject()) {
                                    var matchingInput = TechnicalMatchingInput.extract(contract, node.getAsJsonObject(), selector);
                                    result.add("technical", gson.toJsonTree(matchingInput.technical()));
                                    result.addProperty("scalarOutputProperty", matchingInput.scalarOutputProperty());
                                }
                            } catch (IllegalArgumentException ignored) {
                                // Unsupported selectors have no extracted technical observation.
                            }
                        }
                        result.addProperty("outcome", decision.outcome().name());
                        result.addProperty("reason", decision.reason());
                        result.add("proposals", gson.toJsonTree(decision.proposals()));
                        result.add("rejected", gson.toJsonTree(decision.rejected()));
                        result.add("retrieved", gson.toJsonTree(trace.retrieved()));
                        result.add("reviewable", gson.toJsonTree(trace.reviewable()));
                        result.add("strongEligible", gson.toJsonTree(trace.strongEligible()));
                        result.add("additional", gson.toJsonTree(trace.additional()));
                        result.addProperty("omitted", trace.omitted());
                        result.addProperty("omittedContradictory", trace.omittedContradictory());
                        result.addProperty("evaluationLimited", trace.evaluationLimited());
                        output.add(result);
                    }
                }
            }
            Files.writeString(Path.of(System.getProperty("parity.output")), gson.toJson(output));
        } finally {
            for (var root : roots) {
                try (var paths = Files.walk(root)) {
                    paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                        try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                    });
                }
            }
        }
    }
}
