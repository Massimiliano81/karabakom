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

    /** Evaluate a bounded candidate set with one final snapshot check where supported. */
    default java.util.Map<String,Boolean> publicationEligibilityBatch(Set<String> offerings,UUID snapshot,long deadline) {
        var result = new java.util.HashMap<String,Boolean>();
        for (var offering : offerings)
            result.put(offering,nativePublicationEligible(offering,snapshot,deadline));
        return java.util.Map.copyOf(result);
    }

    /** Registration identities come from the trusted publication source index, never a request. */
    default java.util.Map<String,Boolean> publicationEligibilityBatch(Set<String> offerings,
            java.util.Map<String,UUID> registrations,UUID snapshot,long deadline) {
        return publicationEligibilityBatch(offerings,snapshot,deadline);
    }

    /** Native evidence is keyed by binding revision, generated evidence by operation within the publication. */
    record SchemaDeclaration(String nativeBinding, String operation, boolean input, boolean output) {
        /** Both requested directions must belong to this same visible target. */
        public boolean matches(String binding, String identifier, boolean requireInput, boolean requireOutput) {
            return (nativeBinding != null ? nativeBinding.equals(binding) : operation.equals(identifier))
                    && (!requireInput || input) && (!requireOutput || output);
        }
    }

    /** Collect declarations during eligibility verification. Implementations without evidence supply none. */
    default java.util.Map<String,Boolean> publicationEligibilityBatch(Set<String> offerings,
            java.util.Map<String,UUID> registrations,UUID snapshot,long deadline,
            java.util.Map<String,Set<SchemaDeclaration>> declarations) {
        return publicationEligibilityBatch(offerings,registrations,snapshot,deadline);
    }

    /** Trusted published compiler subjects under explicitly granted source identities. */
    default Set<String> publishedGeneratedResources(Set<String> sources, UUID snapshot, long deadline) {
        return Set.of();
    }

    /** Bounded published revision groups selected from trusted source-index evidence.
     * A caller must still check its grant, current membership and semantic eligibility. */
    default List<Set<String>> candidatePublicationResources(Set<String> sources, String capability,
            String exactResource, UUID snapshot, long deadline) {
        var resources = publishedGeneratedResources(sources,snapshot,deadline);
        return resources.isEmpty() || exactResource!=null && !resources.contains(exactResource)
                ? List.of() : List.of(resources);
    }

    /** A publication's own offerings and the authorized subjects needed to evaluate them. */
    record PublicationGroup(Set<String> offerings,Set<String> resources,java.util.Map<String,UUID> registrations) {
        public PublicationGroup { offerings=Set.copyOf(offerings); resources=Set.copyOf(resources);
            registrations=java.util.Map.copyOf(registrations); }
        public PublicationGroup(Set<String> offerings,Set<String> resources) { this(offerings,resources,java.util.Map.of()); }
    }

    default List<PublicationGroup> candidatePublicationGroups(Set<String> sources,String capability,
            String exactResource,UUID snapshot,long deadline) {
        return candidatePublicationResources(sources,capability,exactResource,snapshot,deadline).stream()
                .map(group -> new PublicationGroup(group,group)).toList();
    }

    /** Includes published Native member references when projecting installation administrator resources. */
    default List<PublicationGroup> candidatePublicationGroups(Set<String> sources, String capability,
            String exactResource, UUID snapshot, long deadline, boolean includeNativeMembers) {
        return candidatePublicationGroups(sources, capability, exactResource, snapshot, deadline);
    }

    /** Evaluate at the current server instant, checking read scope before resolving private state. */
    Result lookup(Principal caller, String revision, String context);
}
