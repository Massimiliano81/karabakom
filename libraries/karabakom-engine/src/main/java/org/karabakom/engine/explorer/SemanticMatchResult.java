// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.time.Duration;
import java.util.*;
import org.apache.jena.graph.Triple;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.reasoning.*;

/**
 * Detached observations for one scoped comparison. The request retains the term order,
 * policy and exact selection. Raw provider observations preserve timing, failures and
 * orientation even when another witness establishes compatibility. UNKNOWN records an
 * absence of positive support. No conclusion about disjointness, consistency, strictness
 * or service contracts follows. Immutable collections remain usable after graph closure.
 */
public record SemanticMatchResult(SemanticMatchRequest request, UUID snapshotId, List<GraphDescriptor> graphs,
        Optional<ReasoningContext> context, Set<Relation> relationships, Assessment forward, Assessment reverse,
        Availability offeredAvailability, Availability requiredAvailability, List<Witness> evidence,
        List<EntailmentResult> checks, Completion completion, List<String> limitations, int assertedQueries,
        int assertedRows, Duration duration) {
    /** Detaches all collection components from the operation. */
    public SemanticMatchResult {
        graphs = List.copyOf(graphs);
        relationships = Set.copyOf(relationships);
        evidence = List.copyOf(evidence);
        checks = List.copyOf(checks);
        limitations = List.copyOf(limitations);
    }
    /** Independent positives, or UNKNOWN when none were established. */
    public enum Relation { EXACT_IDENTITY, EQUIVALENT, OFFERED_SUBSUMED_BY_REQUIRED, REQUIRED_SUBSUMED_BY_OFFERED, UNKNOWN }
    /** Directional summary. Details of incomplete ground operations remain in checks. */
    public enum Assessment { ESTABLISHED, NOT_ESTABLISHED, NOT_EVALUATED, INCOMPLETE }
    /** Asserted occurrence and expected schema role, independent of identity. */
    public enum Availability { EXPECTED_KIND, ABSENT, OTHER_KIND, UNCHECKED }
    /** Aggregate execution outcome, independent of the existence of positive witnesses. */
    public enum Completion { COMPLETE, PARTIAL, TIMEOUT, EXECUTION_FAILURE, UNSUPPORTED }
    /** An exact oriented claim with its observed form of support. Paths retain each actual
     * asserted edge. Ground observations also appear in checks with their provider origin.
     */
    public record Witness(Triple claim, SemanticEvidence.Kind kind, List<Triple> path) {
        /** Copies the ordered RDF triples. */
        public Witness { path = List.copyOf(path); }
    }
    /** OWL Micro discovery does not check consistency. */
    public EntailmentResult.Consistency consistency() { return EntailmentResult.Consistency.NOT_CHECKED; }
}
