// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.RegistryJournal.Qualification;

/**
 * Immutable inputs to one private journal write. Compare decoded evidence for replay,
 * keeping the on-disk encoding out of identity. The store supplies the current row under
 * its writer and remains responsible for authorization, staging and rollback.
 */
record QualificationWrite(UUID expected, UUID registration, String packetDigest, UUID base,
        String policy, String state, String evidence) {

    String encodeEvidence() {
        if (!Set.of("PENDING_CONFIRMATION", "EXCEPTION_TRIAGE", "OFFERING_RESULTS").contains(state) || evidence == null)
            throw new IllegalArgumentException("INVALID_QUALIFICATION");
        return QualificationEvidenceCodec.encode(evidence);
    }

    // A superseded worker cannot claim success even if it submitted identical bytes.
    boolean replay(Optional<Qualification> prior) {
        if (expected != null && prior.filter(q -> q.id().equals(expected)
                && q.state().equals("EXCEPTION_TRIAGE") && q.base().equals(base)
                && q.policy().equals(policy)).isEmpty())
            throw new IllegalStateException("QUALIFICATION_STALE");
        return prior.isPresent() && prior.get().packetDigest().equals(packetDigest)
                && prior.get().base().equals(base) && prior.get().policy().equals(policy)
                && prior.get().state().equals(state) && prior.get().evidence().equals(evidence);
    }

    Qualification newRevision() {
        return new Qualification(UUID.randomUUID(), registration, packetDigest, base, policy,
                state, evidence, Instant.now().toString());
    }
}
