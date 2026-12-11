// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.time.Instant;
import java.util.UUID;

/** Immutable provider-visible intake or workflow projection. A submit response
 * identifies the original durable intake and may report its current private
 * qualification or publication state. Consumers may store receipts independently
 * of live clients and tokens. */
public record RegistrationReceipt(UUID registrationId, Status status, String provider,
        String composition, String digest, Instant received, String location) {
    /** Exact provider-visible states of the v1 registry. */
    public enum Status { ADMITTED, PRIVATE_QUALIFICATION, VALIDATED, APPROVED, PUBLISHED, REJECTED, STALE }
}
