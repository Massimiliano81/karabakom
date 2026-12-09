// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.persistence.*;
import org.karabakom.setup.Installation;

/** Paired operational bounds at the original and neutral matching boundaries. */
class OperationalCaptureTest {
    private static String outcome(Runnable action) {
        try { action.run(); return "PASS"; }
        catch (RuntimeException ex) { return ex.getClass().getSimpleName() + ":" + ex.getMessage(); }
    }

    @Test void capture() throws Exception {
        var gson = new Gson();
        var result = new JsonObject();
        var root = Files.createTempDirectory("ar2-operational-");
        try {
            String config = Files.readString(Path.of(System.getProperty("parity.config"), "karabakom.example.yaml"));
            Files.writeString(root.resolve("karabakom.yaml"), config + "\n  persistence: {version: 1, type: tdb2, directory: db}\n");
            var installation = new Installation(root); installation.apply();
            try (var store = Tdb2KnowledgeStore.create(installation)) {
                long end = System.nanoTime() + Duration.ofMinutes(5).toNanos();
                var index = new InstalledConceptIndex(new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), end);
                var contract = new JsonObject();
                var schemas = new JsonObject();
                for (int i = 0; i < 7; i++) {
                    var node = new JsonObject(); node.addProperty("type", "object"); node.addProperty("description", "Account record");
                    schemas.add("S" + i, node);
                }
                contract.add("schemas", schemas);
                var selectors = new ArrayList<SemanticMappingManifest.Selector>();
                for (int i = 0; i < 7; i++) selectors.add(new SemanticMappingManifest.Selector(
                        SemanticMappingManifest.Target.SCHEMA, List.of("schemas", "S" + i)));
                result.addProperty("batchOne", outcome(() -> evaluate((ImportStorage) store, index, contract, selectors.subList(0, 1), end)));
                result.addProperty("batchSix", outcome(() -> evaluate((ImportStorage) store, index, contract, selectors.subList(0, 6), end)));
                result.addProperty("batchOneDecisions", evaluate((ImportStorage) store, index, contract, selectors.subList(0, 1), end));
                result.addProperty("batchSixDecisions", evaluate((ImportStorage) store, index, contract, selectors.subList(0, 6), end));
                result.addProperty("batchEmpty", outcome(() -> evaluate((ImportStorage) store, index, contract, List.of(), end)));
                result.addProperty("batchSeven", outcome(() -> evaluate((ImportStorage) store, index, contract, selectors, end)));
                result.addProperty("batchDuplicate", outcome(() -> evaluate((ImportStorage) store, index, contract,
                        List.of(selectors.getFirst(), selectors.getFirst()), end)));
                result.addProperty("constructExpired", outcome(() -> new InstalledConceptIndex(
                        new MatchingVocabularyAccess((ImportStorage) store, ignored -> true), System.nanoTime() - 1)));
                result.addProperty("expired", outcome(() -> match(index, contract, selectors.getFirst(), System.nanoTime() - 1)));
                Thread.currentThread().interrupt();
                try { result.addProperty("interrupted", outcome(() -> match(index, contract, selectors.getFirst(), end))); }
                finally { Thread.interrupted(); }

                var selectorCases = new JsonObject();
                selectorCases.addProperty("minimum", outcome(() -> new SemanticMappingManifest.Selector(
                        SemanticMappingManifest.Target.SCHEMA, List.of("schemas", "S0"))));
                var maximum = new ArrayList<>(List.of("schemas", "S0"));
                for (int i = 0; i < 11; i++) { maximum.add("properties"); maximum.add("p" + i); }
                selectorCases.addProperty("maximum", outcome(() -> {
                    MappingTarget.category(maximum);
                    new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.PROPERTY, maximum);
                }));
                selectorCases.addProperty("literal256", outcome(() -> new SemanticMappingManifest.Selector(
                        SemanticMappingManifest.Target.SCHEMA, List.of("schemas", "x".repeat(256)))));
                selectorCases.addProperty("literal257", outcome(() -> new SemanticMappingManifest.Selector(
                        SemanticMappingManifest.Target.SCHEMA, List.of("schemas", "x".repeat(257)))));
                selectorCases.addProperty("tooShort", outcome(() -> new SemanticMappingManifest.Selector(
                        SemanticMappingManifest.Target.SCHEMA, List.of("schemas"))));
                selectorCases.addProperty("tooLong", outcome(() -> new SemanticMappingManifest.Selector(
                        SemanticMappingManifest.Target.PROPERTY, new ArrayList<>(Collections.nCopies(25, "x")))));
                selectorCases.addProperty("malformed", outcome(() -> MappingTarget.category(List.of("schemas", "S0", "bad"))));
                result.add("selectors", selectorCases);

                var evidence = new JsonObject();
                evidence.addProperty("raw512Expansion", technical(gson, "aB".repeat(256), "", 0, 0));
                evidence.addProperty("raw513Ignored", technical(gson, "x".repeat(513), "", 0, 0));
                evidence.addProperty("combinedParent", technicalCombinedParent(gson));
                evidence.addProperty("properties32", technical(gson, "Account", "", 32, 0));
                evidence.addProperty("properties33", technical(gson, "Account", "", 33, 0));
                evidence.addProperty("references8", technical(gson, "Account", "", 0, 8));
                evidence.addProperty("largePropertyNames", technical(gson, "Account", "", 32, 0, 3000));
                evidence.addProperty("documentNearBudget", technical(gson, "Account", "", 32, 0, 3900));
                result.add("technical", evidence);
            }
            Files.writeString(Path.of(System.getProperty("parity.output")), gson.toJson(result));
        } finally {
            try (var paths = Files.walk(root)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); } catch (Exception ignored) { }
                });
            }
        }
    }

    private static String technical(Gson gson, String title, String parent, int count, int refs) {
        return technical(gson, title, parent, count, refs, 0);
    }

    private static String technicalCombinedParent(Gson gson) {
        try {
            var contract = new JsonObject(); var operations = new JsonObject(); var operation = new JsonObject();
            operation.addProperty("operationId", "findAccount");
            operation.addProperty("description", "aB".repeat(256));
            operation.addProperty("summary", "aB".repeat(256));
            var property = new JsonObject(); property.addProperty("type", "string");
            var properties = new JsonObject(); properties.add("accountId", property);
            var input = new JsonObject(); input.add("properties", properties);
            operation.add("inputSchema", input); operations.add("findAccount", operation);
            contract.add("operations", operations);
            new TechnicalMetadata("", "", List.of(), contract.toString());
            var selector = new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.PARAMETER,
                    List.of("operations", "findAccount", "inputSchema", "properties", "accountId"));
            return gson.toJson(extract(contract, MappingTarget.resolve(contract, selector).getAsJsonObject(), selector));
        } catch (RuntimeException ex) { return ex.getClass().getSimpleName() + ":" + ex.getMessage(); }
    }

    private static String technical(Gson gson, String title, String parent, int count, int refs, int keyLength) {
        try {
            var contract = new JsonObject(); var schemas = new JsonObject(); var node = new JsonObject();
            node.addProperty("type", "object"); node.addProperty("title", title);
            node.addProperty("description", parent); node.addProperty("summary", parent);
            var properties = new JsonObject();
            for (int i = 0; i < count; i++) properties.add("p" + i + "x".repeat(keyLength), new JsonObject());
            node.add("properties", properties);
            if (refs > 0) { var references = new JsonArray(); for (int i = 0; i < refs; i++) references.add("a".repeat(64)); node.add("annotationDigests", references); }
            schemas.add("S", node); contract.add("schemas", schemas);
            new TechnicalMetadata("", "", List.of(), contract.toString());
            var selector = new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.SCHEMA, List.of("schemas", "S"));
            var observed = extract(contract, node, selector);
            return gson.toJson(observed);
        } catch (RuntimeException ex) { return ex.getClass().getSimpleName() + ":" + ex.getMessage(); }
    }

    private static String evaluate(ImportStorage store, InstalledConceptIndex index, JsonObject contract,
            List<SemanticMappingManifest.Selector> selectors, long end) {
        var inputs = selectors.stream().map(s -> TechnicalMatchingInput.extract(contract,
                MappingTarget.resolve(contract, s).getAsJsonObject(), s)).toList();
        var evaluated = org.karabakom.engine.matching.DeterministicMatching.evaluate(index, inputs, end);
        return evaluated.decisions().stream().map(d -> d.outcome().name() + ":" + d.reason()
                + ":" + d.proposals().size() + ":" + d.rejected().size()).toList().toString();
    }

    private static void match(InstalledConceptIndex index, JsonObject contract,
            SemanticMappingManifest.Selector selector, long end) {
        MatchingSelectorAdapter.decide(index, contract, selector, end, new long[1]);
    }

    private static Object extract(JsonObject contract, JsonObject node, SemanticMappingManifest.Selector selector) {
        return TechnicalMatchingInput.extract(contract, node, selector).technical();
    }
}
