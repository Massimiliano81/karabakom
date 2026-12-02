// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.UUID;
import org.karabakom.security.ResourceServer.Principal;

/** Read-only authority provenance for one visible declaration and one captured head.
 * The caller evaluates business scope and declaration validity. Only the registry
 * can return an endorsement, after checking the private journal and current grants. */
public interface EffectiveAuthority {
    /** Public endorsement identifiers. Private machine identities remain in the journal. */
    record Result(String status,UUID attestation,String issuer,UUID publication) {}

    /** Inspect at the expected head under the authenticated consumer's current projection. */
    Result authority(Principal caller,UUID snapshot,String assertion,String requiredIssuer,UUID correlation);
}
