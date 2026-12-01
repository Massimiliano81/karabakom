// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.time.Instant;
import java.util.UUID;

/** Immutable provider-visible intake or workflow projection. A submit response always
 * describes the original durable intake. Read by registration ID for later governance
 * decisions. Consumers may store receipts independently of live clients and tokens. */
public record RegistrationReceipt(UUID registrationId, Status status, String provider,
        String composition, String digest, Instant received, String location) {
    /** Exact provider-visible states of the v1 registry. */
    public enum Status { ADMITTED, VALIDATED, APPROVED, PUBLISHED, REJECTED, STALE }
}
