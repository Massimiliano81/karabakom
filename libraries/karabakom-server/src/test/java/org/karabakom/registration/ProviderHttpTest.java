// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import org.junit.jupiter.api.Test;
import org.karabakom.persistence.ProviderReadBudget;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verifies the JSON byte limit used by all Providers response routes. */
class ProviderHttpTest {
    @Test void responseLimitChargesSerializedUtf8() {
        int maximumBytes = 256 * 1024;
        String exact = "é".repeat((maximumBytes-2)/2);
        assertEquals(maximumBytes,ProviderHttp.encodeResponse(exact,new ProviderReadBudget()).length);
        var over = assertThrows(IllegalArgumentException.class,
                () -> ProviderHttp.encodeResponse(exact+"é",new ProviderReadBudget()));
        assertEquals("PROVIDER_READ_LIMIT",over.getMessage());
    }
}
