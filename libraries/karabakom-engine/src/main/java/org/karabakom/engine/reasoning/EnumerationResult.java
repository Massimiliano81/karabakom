// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;
import java.util.List;
import org.apache.jena.graph.Node;

/**
 * Detached page of positive relationships observed in one selected OWL Micro input.
 * Operation specifies the claim direction. Each entry owns an immutable named RDF term
 * and the exact oriented claim's origin. COMPLETE with no entries leaves the world open.
 * Only RESULT_LIMIT carries a truncated prefix. Work exhaustion discards every entry,
 * including provisional directness decisions. No provider cursor survives the request.
 */
public record EnumerationResult(Operation operation, Node resource, EnumerationOptions options,
        List<Entry> entities, ReasoningContext context, Duration duration, int examinedCandidates,
        int comparisons, Status status, String detail) {
    /** Freezes the ordered entries for consumers across threads and after session close. */
    public EnumerationResult { entities = List.copyOf(entities); }

    /** SUPER_CLASSES, TYPES and EQUIVALENT_CLASSES use the request as subject. SUB_CLASSES reverses it. */
    public enum Operation { SUPER_CLASSES, SUB_CLASSES, EQUIVALENT_CLASSES, TYPES }
    /** Resource availability and work limits carry no negative logical conclusions. */
    public enum Status { COMPLETE, RESULT_LIMIT, CANDIDATE_LIMIT, COMPARISON_LIMIT, UNKNOWN_RESOURCE,
        UNSUPPORTED, TIMEOUT, EXECUTION_FAILURE }
    /** A named endpoint and membership of its oriented claim in the detached asserted input. */
    public record Entry(Node entity, EntailmentResult.Origin origin) {}
    /** The discovery profile does not assess consistency. */
    public EntailmentResult.Consistency consistency() { return EntailmentResult.Consistency.NOT_CHECKED; }
}
