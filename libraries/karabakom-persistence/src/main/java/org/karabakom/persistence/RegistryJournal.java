// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.*;
import org.apache.jena.rdf.model.Model;

/** Trusted persistence capability for publication of an admitted packet. Decisions are
 * append-only and tied to the expected head and plan. The registry authenticates callers
 * before invoking this interface. The store serializes transitions with enterprise commits
 * and calls the final authorization check after staging all writes. */
public interface RegistryJournal {
    /** Server-generated evidence of a workflow transition. */
    record Decision(UUID id, UUID registration, String state, UUID base, UUID snapshot, String plan,
            String actor, String policy, String evidence, String time) {}

    /** Read the most recent decision without projecting the payload into enterprise knowledge. */
    Optional<Decision> latest(UUID registration);

    /** Consistent workflow head, exact supporting decisions and recent event history at one snapshot. */
    record Inspection(UUID head, Optional<Decision> latest, Optional<Decision> validation,
            Optional<Decision> approval, List<Decision> recent) {
        /** Project the durable outcome and any conservative invalidation at this inspection head. */
        public String state(String currentPolicy) {
            return latest.map(d -> Set.of("VALIDATED","APPROVED").contains(d.state()) &&
                    (!d.base().equals(head) || !d.policy().equals(currentPolicy)) ? "STALE" : d.state()).orElse("ADMITTED");
        }
    }

    /** Read the bounded decision chain and its publication base in one transaction. */
    Inspection inspect(UUID registration);

    /** Select up to sixteen authorized receipt identifiers in ascending UUID order.
     * The predicate inspects immutable intake within the read transaction and must not reenter storage. */
    List<UUID> list(Optional<UUID> after, java.util.function.Predicate<RegistrationInbox.Pending> visible);

    /** Remove current offering revision graphs while retaining all historical definitions. */
    Decision withdraw(UUID registration, UUID base, String packetGraph, String offering, String actor, String policy,
            String reason, Runnable authorize);

    /** Append a security denial independently of business state. The target may be absent. */
    void recordDenial(UUID correlation, UUID target, String actor, String operation, String policy);

    /** Record a failed scoped operation without replacing an applicable decision or publication outcome. */
    void recordFailure(UUID registration, UUID base, String actor, String policy, String operation, String diagnostic);

    /** Check subject equivalence and resolve each existing definition to its immutable graph, including legacy packets. */
    Map<String,String> existingGraphs(UUID base, Set<String> affected, Model assertions);

    /** Validate and record a publication effect for an admitted packet. */
    Decision validate(UUID registration, UUID base, String plan, String actor, String policy, String description, Model proposed, Map<String,Model> additions,
            Runnable authorize);

    /** Record explicit approval for the exact valid plan. */
    Decision approve(UUID registration, UUID base, String plan, String actor, String policy, Runnable authorize);

    /** Terminate an unpublished workflow while preserving the original intake facts. */
    Decision reject(UUID registration, UUID base, String actor, String policy, Runnable authorize);

    /** Commit immutable packets, snapshot membership and the outcome under one writer. */
    Decision publishApproved(UUID registration, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, Runnable authorize);
}
