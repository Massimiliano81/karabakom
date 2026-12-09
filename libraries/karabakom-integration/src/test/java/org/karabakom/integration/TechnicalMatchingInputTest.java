// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.matching.MatchingInput;
import static org.junit.jupiter.api.Assertions.*;

/** Checks the bounded JSON extraction boundary and retained evidence positions. */
class TechnicalMatchingInputTest {
    @Test void extractsNestedShapeAndOriginalPropertyLocation() {
        var contract = JsonParser.parseString("""
                {"schemas":{"Ledger":{"description":"Ledger context","properties":{"Posting_Date":{
                  "schema":{"type":"string","format":"date","properties":{"Posting_Date":{},"Amount":{}},"oneOf":[]},
                  "annotationDigests":["a","b"]}}}}}
                """);
        var selector = new SemanticMappingManifest.Selector(SemanticMappingManifest.Target.PROPERTY,
                List.of("schemas", "Ledger", "properties", "Posting_Date"));
        var node = MappingTarget.resolve(contract, selector).getAsJsonObject();
        var input = TechnicalMatchingInput.extract(contract, node, selector);
        assertEquals(MatchingInput.Category.PROPERTY, input.category());
        assertEquals("posting date", input.technical().name());
        assertEquals("ledger", input.technical().parentName());
        assertEquals("ledger context", input.technical().parentDescription());
        assertEquals("schema/", input.technical().shapePath());
        assertEquals("Posting_Date", input.technical().properties().get("posting date"));
        assertEquals(List.of("a", "b"), input.technical().references());
        assertTrue(input.technical().hasReferences());
        assertTrue(input.technical().unsupported());
    }
}
