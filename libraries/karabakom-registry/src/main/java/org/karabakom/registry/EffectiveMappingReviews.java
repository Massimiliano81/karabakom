// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.karabakom.persistence.RegistryJournal.ReviewState;
import org.karabakom.security.ResourceServer.Principal;

/** Trusted read-only projection of an exact published mapping under the active
 * administrative review jurisdiction. Evaluation names the directed revision and its exact mapping context.
 * Visible issuance records include their verified principals and publication snapshots. */
public interface EffectiveMappingReviews {
    /** One consistent head and outcome with only the records covered by the caller's inspection grant. */
    record Result(UUID snapshot, String outcome, List<ReviewState> history) {
        public Result { history = List.copyOf(history); }
    }

    /** Public evidence of a surviving approval. Private client and token information never enters Discovery. */
    record Approval(String mapping, String revision, String context, String relation, String digest,
            String composition, UUID snapshot, String review, String reviewer, String policy, List<String> evidence,
            String from, String until, UUID publication) {
        public Approval { evidence = List.copyOf(evidence); }
    }

    /** Project an applicable approval at the Discovery head and instant. The exact public review projection
     * and ordinary Discovery resource grants apply. Implementations without a projection conservatively provide no witness. */
    default java.util.Optional<Approval> approval(Principal caller, String revision, String context, UUID snapshot,
            java.time.Instant at, UUID correlation) { return java.util.Optional.empty(); }

    /** A published Native offering remains visible only while its confirmed association is current. */
    default boolean nativePublicationEligible(String offering, UUID snapshot) { return true; }

    /** Evaluate eligibility within the enclosing discovery request's monotonic deadline. */
    default boolean nativePublicationEligible(String offering, UUID snapshot, long deadline) {
        return System.nanoTime() < deadline && nativePublicationEligible(offering, snapshot)
                && System.nanoTime() < deadline;
    }

    /** Trusted published compiler subjects under explicitly granted source identities. */
    default Set<String> publishedGeneratedResources(Set<String> sources, UUID snapshot, long deadline) {
        return Set.of();
    }

    /** Evaluate at the current server instant, checking read scope before resolving private state. */
    Result lookup(Principal caller, String revision, String context);
}
