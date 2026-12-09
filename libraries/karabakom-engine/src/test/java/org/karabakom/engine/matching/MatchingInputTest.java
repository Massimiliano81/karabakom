// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Checks that protocol adapters cannot mutate a detached matching observation. */
class MatchingInputTest {
    @Test void detachedValuesRetainOrderAndOriginalKeys() {
        var properties = new LinkedHashMap<String,String>();
        properties.put("posting date", "Posting_Date");
        properties.put("amount", "Amount");
        var references = new ArrayList<>(List.of("first", "second"));
        var path = new ArrayList<>(List.of("schemas", "Ledger"));
        var evidence = new TechnicalEvidence("ledger", "title", "description", "summary", "parent",
                "parent description", "context", "object", "date", "schema/", properties,
                references, true, false);
        var input = new MatchingInput(MatchingInput.Category.SCHEMA, path, evidence);
        properties.clear();
        references.clear();
        path.clear();
        assertEquals(List.of("posting date", "amount"), List.copyOf(evidence.properties().keySet()));
        assertEquals("Posting_Date", evidence.properties().get("posting date"));
        assertEquals(List.of("first", "second"), evidence.references());
        assertEquals(List.of("schemas", "Ledger"), input.path());
        assertEquals(List.of("ledger", "title", "summary", "description", "parent ledger"),
                evidence.retrievalPhrases());
        assertThrows(UnsupportedOperationException.class, () -> evidence.properties().put("x", "x"));
    }
}
