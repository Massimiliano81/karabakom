// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the closed versioned transport grammar including duplicate-key and query rejection. */
class DiscoveryRequestTest {
    private final String base = "{\"composition\":\"" + "a".repeat(64) + "\",\"capability\":\"urn:fixture:temperature\"";
    private DiscoveryService.Request parse(String text) {
        return DiscoveryHttp.parse(text.getBytes(StandardCharsets.UTF_8));
    }
    @Test void schemaRequirementsAreIndependentStrictBooleans() {
        var original = parse(base+"}");
        assertFalse(original.requireInputSchema());
        assertFalse(original.requireOutputSchema());
        for (boolean input : List.of(false,true)) for (boolean output : List.of(false,true)) {
            var request = parse(base+",\"requireInputSchema\":"+input+",\"requireOutputSchema\":"+output+"}");
            assertEquals(input,request.requireInputSchema());
            assertEquals(output,request.requireOutputSchema());
        }
        for (String key : List.of("requireInputSchema","requireOutputSchema")) {
            String prefix = ",\""+key+"\":";
            for (String invalid : List.of("null","1","\"true\"","true"+prefix+"false"))
                assertThrows(IllegalArgumentException.class,() -> parse(base+prefix+invalid+"}"));
        }
    }

    @Test void defaultsAndBounds() {
        assertEquals(16,parse(base+"}").maxResults());
        assertEquals(32,parse(base+",\"maxResults\":32}").maxResults());
        assertEquals("https://example.org/capability/BankingLookup",
                parse(base.replace("urn:fixture:temperature",
                        "https://example.org/capability/BankingLookup") + "}").capability());
        assertEquals("https://example.org/a+path/Lookup",
                parse(base.replace("urn:fixture:temperature",
                        "https://example.org/a+path/Lookup") + "}").capability());
        assertThrows(IllegalArgumentException.class,() -> parse(base+",\"maxResults\":33}"));
    }
    @Test void combinedFieldBudgetIncludesBothDirections() {
        String field = "{\"meaning\":\"urn:fixture:value\"}";
        String eight = String.join(",", java.util.Collections.nCopies(8, field));
        String request = base + ",\"inputs\":[" + eight + "],\"outputs\":[" + eight;
        assertEquals(8, parse(request + "]}").outputs().size());
        var invalid = assertThrows(IllegalArgumentException.class, () -> parse(request + "," + field + "]}"));
        assertEquals("DISCOVERY_LIMIT", invalid.getMessage());
    }

    @Test void rejectsAmbiguousAndExecutableRequests() {
        for (String suffix : new String[]{",\"capability\":\"urn:test:again\"}",",\"sparql\":\"ASK {}\"}","} {}",
                ",\"maxResults\":\"1\"}",",\"maxResults\":1.5}"})
            assertThrows(IllegalArgumentException.class,() -> parse(base+suffix));
        assertThrows(IllegalArgumentException.class,() -> parse(base.replace("urn:fixture:temperature","SELECT * WHERE {}")+"}"));
    }
}
