// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.TechnicalEvidence;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.engine.matching.DeterministicMatching.Decision;
import org.karabakom.engine.matching.DeterministicMatching.Outcome;
import org.karabakom.engine.matching.DeterministicMatching.Trace;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Resolves protocol selectors and supplies detached input to the neutral Engine matcher. */
public final class MatchingSelectorAdapter {
    private MatchingSelectorAdapter() {}

    /** Extract Native or OpenAPI English-3 observations from the retained normalized document.
     * The caller retains the full contract for requiredness, cardinality and constraints. */
    public static List<MatchingInput> inputs(NormalizedTechnicalContract contract) {
        if (contract.origin() != NormalizedTechnicalContract.Origin.NATIVE
                && contract.origin() != NormalizedTechnicalContract.Origin.OPENAPI)
            throw new IllegalStateException("TARGET_EXTRACTION_UNAVAILABLE");
        if (contract.completeness() != NormalizedTechnicalContract.Completeness.COMPLETE
                || contract.technical().contractJson() == null)
            throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
        var document = JsonParser.parseString(contract.technical().contractJson());
        var selected = new ArrayList<MatchingInput>();
        for (var operation : contract.operations()) {
            var base = List.of("operations", operation.identity());
            selected.add(input(document, new Selector(Target.CAPABILITY, base)));
            var node = document.getAsJsonObject().getAsJsonObject("operations")
                    .getAsJsonObject(operation.identity());
            if (contract.origin() == NormalizedTechnicalContract.Origin.OPENAPI) {
                if (node.has("parameters"))
                    for (var entry : node.getAsJsonObject("parameters").entrySet()) {
                        var parameter = entry.getValue().getAsJsonObject();
                        if (!parameter.has("schema")) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                        var path = List.of("operations", operation.identity(), "parameters", entry.getKey(), "schema");
                        var schema = parameter.getAsJsonObject("schema");
                        if (!schema.has("properties")) selected.add(input(document, new Selector(Target.PARAMETER, path)));
                        collect(document, schema, path, Target.PARAMETER, selected, 0);
                    }
                if (node.has("requestBody"))
                    for (var entry : node.getAsJsonObject("requestBody").getAsJsonObject("content").entrySet()) {
                        var media = entry.getValue().getAsJsonObject();
                        if (!media.has("schema")) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                        var path = List.of("operations", operation.identity(), "requestBody", "content", entry.getKey(), "schema");
                        var schema = media.getAsJsonObject("schema");
                        if (!schema.has("properties")) selected.add(input(document, new Selector(Target.INPUT, path)));
                        collect(document, schema, path, Target.PARAMETER, selected, 0);
                    }
                if (node.has("responses"))
                    for (var response : node.getAsJsonObject("responses").entrySet()) {
                        var value = response.getValue().getAsJsonObject();
                        if (!value.has("content")) continue;
                        for (var media : value.getAsJsonObject("content").entrySet()) {
                            var body = media.getValue().getAsJsonObject();
                            if (!body.has("schema")) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                            var path = List.of("operations", operation.identity(), "responses", response.getKey(),
                                    "content", media.getKey(), "schema");
                            var schema = body.getAsJsonObject("schema");
                            if (!schema.has("properties")) selected.add(input(document, new Selector(Target.OUTPUT, path)));
                            collect(document, schema, path, Target.OUTPUT, selected, 0);
                        }
                    }
                continue;
            }
            for (var direction : List.of("inputSchema", "outputSchema")) {
                if (!node.has(direction) || !node.get(direction).isJsonObject()) continue;
                var schema = node.getAsJsonObject(direction);
                collect(document, schema, List.of("operations", operation.identity(), direction),
                        direction.equals("inputSchema") ? Target.PARAMETER : Target.OUTPUT, selected, 0);
            }
        }
        return List.copyOf(selected);
    }

    private static void collect(JsonElement document, com.google.gson.JsonObject schema, List<String> parent,
            Target target, List<MatchingInput> selected, int depth) {
        if (depth > 8 || selected.size() > 256) throw new IllegalStateException("EXCESSIVE_MATCH_TARGETS");
        if (schema.has("$ref")) {
            var definitions = document.getAsJsonObject().getAsJsonObject("schemas");
            String reference = schema.get("$ref").getAsString();
            if (definitions == null || !definitions.has(reference)
                    || !definitions.get(reference).isJsonObject())
                throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + reference);
            schema = definitions.getAsJsonObject(reference);
        }
        if (!schema.has("properties") || !schema.get("properties").isJsonObject()) return;
        for (var entry : schema.getAsJsonObject("properties").entrySet()) {
            var path = new ArrayList<>(parent);
            path.add("properties");
            path.add(entry.getKey());
            var selector = new Selector(target, path);
            selected.add(TechnicalMatchingInput.extract(document, entry.getValue().getAsJsonObject(), selector));
            if (!entry.getValue().isJsonObject()) continue;
            var property = entry.getValue().getAsJsonObject();
            if (property.has("items") && property.get("items").isJsonObject()) {
                path.add("items");
                collect(document, property.getAsJsonObject("items"), path, target, selected, depth + 1);
            } else collect(document, property, path, target, selected, depth + 1);
        }
    }

    private static MatchingInput input(JsonElement document, Selector selector) {
        var node = MappingTarget.resolve(document, selector);
        if (!node.isJsonObject()) throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
        return TechnicalMatchingInput.extract(document, node.getAsJsonObject(), selector);
    }

    static Decision decide(InstalledConceptIndex index,JsonElement contract,Selector selector,long end,long[] retrievalNanos) {
        return decide(index,contract,selector,end,retrievalNanos,null);
    }

    static Decision decide(InstalledConceptIndex index,JsonElement contract,Selector selector,long end,
            long[] retrievalNanos,Trace trace) {
        InstalledConceptIndex.check(end);
        JsonElement element;
        try { element=MappingTarget.resolve(contract,selector); }
        catch (IllegalArgumentException ex) { InstalledConceptIndex.check(end); return unmatched(selector,"UNSUPPORTED_TARGET"); }
        if (!element.isJsonObject()) { InstalledConceptIndex.check(end); return unmatched(selector,"UNSUPPORTED_STRUCTURE"); }
        var input=TechnicalMatchingInput.extract(contract,element.getAsJsonObject(),selector);
        return org.karabakom.engine.matching.DeterministicMatching.match(index,input,end,retrievalNanos,trace);
    }

    private static Decision unmatched(Selector selector,String reason) {
        return new Decision(identity(selector),Outcome.UNMATCHED,reason,List.of());
    }

    private static MatchingInput identity(Selector selector) {
        return new MatchingInput(MatchingInput.Category.valueOf(selector.target().name()),selector.path(),
                new TechnicalEvidence("","","","","","","","","","",java.util.Map.of(),List.of(),false,false));
    }
}
