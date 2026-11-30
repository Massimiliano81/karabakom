// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.apache.jena.graph.Triple;
import org.karabakom.engine.reasoning.EntailmentResult;

/**
 * Detached positive evidence for one oriented claim. A path contains actual asserted
 * subclass triples in subject-to-object order, even during subclass exploration.
 * Its length is the edge count. A shortest single edge is represented by ASSERTED_EDGE.
 * Logical support describes a qualified positive answer without a justification.
 * The enclosing observation supplies the exact snapshot, scope, profile and provider.
 * This immutable value has no session lifetime or provider objects.
 */
public record SemanticEvidence(Triple claim, EntailmentResult.Origin origin, List<Triple> path) {
    /** Freezes the path and requires a positive origin. */
    public SemanticEvidence {
        java.util.Objects.requireNonNull(claim);
        java.util.Objects.requireNonNull(origin);
        if (origin == EntailmentResult.Origin.NONE) throw new IllegalArgumentException("Positive origin required");
        path = List.copyOf(path);
    }
    /** Independent forms of support for the same oriented claim. */
    public enum Kind { ASSERTED_EDGE, ASSERTED_PATH, LOGICAL_ENTAILMENT }
    /** Positive entries originate only from an established ground or enumerated relationship. */
    public EntailmentResult.Status entailmentStatus() { return EntailmentResult.Status.ENTAILED; }
    /** Returns all established evidence kinds. Only multi-edge witnesses add ASSERTED_PATH. */
    public Set<Kind> kinds() {
        var kinds = EnumSet.of(Kind.LOGICAL_ENTAILMENT);
        if (origin == EntailmentResult.Origin.ASSERTED) kinds.add(Kind.ASSERTED_EDGE);
        if (path.size() > 1) kinds.add(Kind.ASSERTED_PATH);
        return Set.copyOf(kinds);
    }
    /** Reports RDF term identity independently of logical subsumption and equivalence. */
    public boolean identicalEndpoints() { return claim.getSubject().equals(claim.getObject()); }
}
