// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.validation;

import java.time.Duration;
import java.util.*;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.query.QueryScope;

/** Detached observation over asserted data and one immutable shape capture. The
 * provider determines conformance before inventory truncation. A failed operation
 * supplies no conformance decision. Snapshot identity and scope are absent for
 * independent data. Counters describe captured input and completed provider findings.
 * Instances contain no mutable models, provider reports, or transaction state. */
public record ValidationResult(Status status, Outcome outcome, Optional<QueryScope> scope,
        Optional<UUID> snapshotId, List<GraphDescriptor> graphs, UUID shapeSetId, String shapeDigest, List<String> shapePaths,
        String provider, Duration duration, int dataTriples, int shapeTriples, int totalFindings,
        List<Finding> findings, Optional<List<Triple>> reportTriples, Optional<String> limitation) {
    /** Freezes membership and report inventories. */
    public ValidationResult {
        graphs = List.copyOf(graphs);
        shapePaths = List.copyOf(shapePaths);
        findings = List.copyOf(findings);
        reportTriples = reportTriples.map(List::copyOf);
    }
    /** Completion describes execution, separately from the provider's decision. */
    public enum Status { COMPLETE, RESULT_LIMIT, INPUT_LIMIT, UNSUPPORTED, INVALID_SHAPES, TIMEOUT, EXECUTION_FAILURE }
    /** Only a completed provider operation can determine conformance. */
    public enum Outcome { CONFORMANT, NON_CONFORMANT, UNDETERMINED }
    /** RDF terms retain datatype, language and local blank identities. The path uses
     * fully expanded SPARQL property-path syntax. Detail retains Jena's optional
     * reference. Messages come exclusively from the provider. */
    public record Finding(Node focus, Optional<String> path, Optional<Node> value, Optional<Node> sourceShape,
            Optional<Node> sourceConstraint, Node constraintComponent, Node severity, List<Node> messages,
            Optional<Node> detail) {
        /** Freezes the provider messages after detachment. */
        public Finding { messages = List.copyOf(messages); }
    }
}
