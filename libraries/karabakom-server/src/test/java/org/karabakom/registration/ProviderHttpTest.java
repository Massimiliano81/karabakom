// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import org.junit.jupiter.api.Test;
import org.karabakom.persistence.ProviderReadBudget;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies the JSON byte limit used by all Providers response routes. */
class ProviderHttpTest {
    @Test void manufacturingConsultationWorkDoesNotRejectSmallResponses() {
        // The populated Manufacturing Registry and instance reads examined more
        // than the former 10,000-unit ceiling while returning small responses.
        for (int observedWork : new int[] {25_636, 32_498}) {
            var budget = new ProviderReadBudget();
            for (int i = 0; i < observedWork; i++) budget.examine();
            assertEquals(observedWork,budget.examined());
            assertEquals(2_209,ProviderHttp.encodeResponse("x".repeat(2_207),budget).length);
        }
    }

    @Test void responseLimitChargesSerializedUtf8() {
        int maximumBytes = 256 * 1024;
        String exact = "é".repeat((maximumBytes-2)/2);
        assertEquals(maximumBytes,ProviderHttp.encodeResponse(exact,new ProviderReadBudget()).length);
        var over = assertThrows(IllegalArgumentException.class,
                () -> ProviderHttp.encodeResponse(exact+"é",new ProviderReadBudget()));
        assertEquals("PROVIDER_READ_LIMIT",over.getMessage());
    }
}
