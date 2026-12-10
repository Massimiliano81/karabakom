// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonElement;
import java.util.List;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Resolves literal member keys in a sanitized contract. No reference traversal, query language,
 * operation name lookup or access to raw source documents is available here. */
final class MappingTarget {
    private MappingTarget() {}

    static JsonElement resolve(JsonElement contract, Selector selector) {
        List<String> path = selector.path();
        if (category(path) != selector.target()) throw invalid("SELECTOR_CATEGORY");
        var node = contract;
        for (String key : path) {
            if (node == null || !node.isJsonObject()) throw invalid("UNRESOLVED_SELECTOR");
            node = node.getAsJsonObject().get(key);
        }
        if (node == null || node.isJsonNull()) throw invalid("UNRESOLVED_SELECTOR");
        return node;
    }

    static Target category(List<String> p) {
        int i = 2;
        Target result = Target.SCHEMA;
        if (p.getFirst().equals("operations")) {
            if (p.size() == i) return Target.CAPABILITY;
            if (p.size() >= 5 && (p.get(2).equals("inputSchema") || p.get(2).equals("outputSchema"))) {
                boolean output = p.get(2).equals("outputSchema");
                if (!p.get(3).equals("properties")) throw invalid("INVALID_SELECTOR");
                int next = 5;
                while (next < p.size()) {
                    if (p.get(next).equals("items")) next++;
                    if (next >= p.size() || !p.get(next++).equals("properties") || next >= p.size())
                        throw invalid("INVALID_SELECTOR");
                    next++;
                }
                return output ? Target.OUTPUT : Target.PARAMETER;
            }
            switch (p.get(i++)) {
                case "parameters" -> {
                    result = Target.PARAMETER;
                    i++;
                    if (p.size() < i) throw invalid("INVALID_SELECTOR");
                    if (p.size() == i) return Target.PARAMETER;
                }
                case "responses", "requestBody" -> {
                    boolean output = p.get(2).equals("responses");
                    result = output ? Target.OUTPUT : Target.INPUT;
                    if (output) i++;
                    if (p.size() < i) throw invalid("INVALID_SELECTOR");
                    if (p.size() == i) return output ? Target.OUTPUT : Target.INPUT;
                    if (!p.get(i).equals("content") || p.size() <= i + 2) throw invalid("INVALID_SELECTOR");
                    i += 2;
                }
                default -> throw invalid("INVALID_SELECTOR");
            }
            if (!p.get(i++).equals("schema")) throw invalid("INVALID_SELECTOR");
        } else if (!p.getFirst().equals("schemas")) throw invalid("INVALID_SELECTOR");
        while (i < p.size()) {
            switch (p.get(i++)) {
                case "properties" -> {
                    if (i++ == p.size()) throw invalid("INVALID_SELECTOR");
                    if (result == Target.SCHEMA) result = Target.PROPERTY;
                    else if (result == Target.INPUT) result = Target.PARAMETER;
                }
                case "items" -> {
                    if (result == Target.PROPERTY || result == Target.SCHEMA) result = Target.SCHEMA;
                }
                default -> throw invalid("INVALID_SELECTOR");
            }
        }
        return result;
    }
}
