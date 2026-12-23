// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Pins the two Registry character limits independently of the persistence byte codec. */
class QualificationWorkTest {
    @Test void queuedTriageKeepsExactBoundaryAndNeverDispatchesOverflow() {
        var retained = "x".repeat(131072);
        var exact = QualificationWork.bounded("EXCEPTION_TRIAGE", retained, true, false);
        assertEquals(retained, exact.evidence());
        assertTrue(exact.schedule());

        var overflow = QualificationWork.bounded("EXCEPTION_TRIAGE", retained + "x", true, false);
        assertFalse(overflow.schedule());
        assertEquals("EXCEPTION_TRIAGE", overflow.state());
        assertEquals("{\"diagnostic\":\"EVIDENCE_LIMIT\",\"requiredChars\":131073,\"maxChars\":131072}",
                overflow.evidence());
    }

    @Test void oversizedProposalPreservesUncertainDeliveryInPrivateTriage() {
        var retained = "x".repeat(1048576);
        var exact = QualificationWork.bounded("PENDING_CONFIRMATION", retained, false, false);
        assertEquals("PENDING_CONFIRMATION", exact.state());
        assertEquals(retained, exact.evidence());

        var overflow = QualificationWork.bounded("PENDING_CONFIRMATION", retained + "x", false, true);
        assertEquals("EXCEPTION_TRIAGE", overflow.state());
        assertFalse(overflow.schedule());
        assertEquals("{\"diagnostic\":\"EVIDENCE_LIMIT\",\"requiredChars\":1048577,\"maxChars\":1048576,"
                + "\"work\":\"DELIVERY_UNKNOWN\"}", overflow.evidence());
        assertTrue(QualificationWork.unknownDelivery(overflow.evidence()));
    }
}
