// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.UUID;
import org.karabakom.security.ResourceServer.Principal;

/** Host controls for authorized acquisition and immutable receipt retention.
 * An implementation must enforce current source ownership and attempt uniqueness atomically. */
public interface AcquisitionAuthority {
    /** Verify that the actor may acquire metadata for the source. */
    void requireAcquisitionOwner(Principal actor,UUID source);
    /** Recheck the actor against the pinned source configuration. */
    void authorizeConfiguredSource(Principal actor,ContractSource source);
    /** Reject a replayed attempt before network or supplied-document processing. */
    void requireUnusedAttempt(Principal actor,ContractSource source,UUID attempt);
    /** Persist the exact bounded bytes and their acquisition evidence under current authorization. */
    void recordAcquisition(Principal actor,ContractSource source,UUID attempt,
            SecureAcquisition.Acquisition evidence,byte[] bytes);
}
