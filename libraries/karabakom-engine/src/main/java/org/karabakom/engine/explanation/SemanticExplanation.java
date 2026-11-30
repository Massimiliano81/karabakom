// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explanation;

import java.util.*;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.ValidationResult;

/**
 * Detached, typed account of one operation or an explicitly associated pair. Each
 * observation owns its own summary, source status, selection and evidence inventory.
 * The summary survives evidence limits. Selected graphs identify inputs, while an
 * asserted witness describes RDF terms actually observed. Neither supplies a logical
 * proof or identifies source documents. Immutable records may be retained after
 * graph and session closure and shared between readers.
 */
public record SemanticExplanation(List<Observation> observations, Optional<Association> association) {
    /** Freezes observations in presentation order (match first in a pair). */
    public SemanticExplanation { observations = List.copyOf(observations); }

    /** A source summary with a bounded prefix of its supplementary evidence. */
    public record Observation(Summary summary, List<Evidence> evidence, int availableEvidence,
            List<String> limitations) {
        /** Detaches both inventories from their builders. */
        public Observation { evidence = List.copyOf(evidence); limitations = List.copyOf(limitations); }
        /** True when item or shape-definition limits reduced this explanation. */
        public boolean truncated() {
            return evidence.size() < availableEvidence || evidence.stream().anyMatch(
                    e -> e instanceof Finding f && (f.definitionTruncated() || f.detailTruncated()));
        }
    }

    /** Closed set of operation-specific conclusions. Status strings retain the upstream vocabulary. */
    public sealed interface Summary permits Ground, Inventory, Match, Validation, Relationship {
        /** Original execution or observation status. */
        String status();
    }
    /** Original claim, origin, profile, consistency assessment and source detail. */
    public record Ground(EntailmentResult result) implements Summary {
        /** Original ground status. */
        public String status() { return result.status().name(); }
    }
    /** Inventory coverage and independent enrichment phases. Entries live in the evidence list. */
    public record Inventory(EnumerationResult.Operation operation, Node resource, EnumerationOptions options,
            ReasoningContext context, EnumerationResult.Status enumerationStatus, String detail, int entries,
            Optional<SemanticExplorationOptions> enrichmentOptions, Optional<ConceptDescriptor> descriptor,
            Optional<SemanticExplorationResult.Phase> paths, Optional<SemanticExplorationResult.Phase> metadata,
            boolean deadlineExceeded, boolean sourceComplete, EntailmentResult.Consistency consistency) implements Summary {
        /** Preserves enumeration completion independently of optional enrichment. */
        public String status() { return enumerationStatus.name(); }
    }
    /** Ordered endpoints, independent directions, and original ground checks including failed checks. */
    public record Match(SemanticMatchRequest request, UUID snapshotId, List<GraphDescriptor> graphs,
            Optional<ReasoningContext> context, List<SemanticMatchResult.Relation> relationships,
            SemanticMatchResult.Assessment forward, SemanticMatchResult.Assessment reverse,
            SemanticMatchResult.Availability offeredAvailability, SemanticMatchResult.Availability requiredAvailability,
            SemanticMatchResult.Completion completion, List<EntailmentResult> checks,
            EntailmentResult.Consistency consistency, boolean witnessedMutualSubsumption) implements Summary {
        /** Freezes classifications and checks, preserving original check order. */
        public Match { graphs = List.copyOf(graphs); relationships = List.copyOf(relationships); checks = List.copyOf(checks); }
        /** Original aggregate matcher completion. */
        public String status() { return completion.name(); }
    }
    /** Provider decision and report counts before explanation limits, with the original shape identity. */
    public record Validation(ValidationResult.Status execution, ValidationResult.Outcome outcome,
            Optional<QueryScope> scope, Optional<UUID> snapshotId, List<GraphDescriptor> graphs,
            UUID shapeSetId, String digest, List<String> shapePaths, String provider, int totalFindings,
            int returnedFindings, int dataTriples, int shapeTriples, boolean standardReportAvailable) implements Summary {
        /** Freezes the graph selection and resource paths. */
        public Validation { graphs = List.copyOf(graphs); shapePaths = List.copyOf(shapePaths); }
        /** Original validation status. */
        public String status() { return execution.name(); }
        /** True when the upstream report retained fewer finding entries than the provider counted. */
        public boolean findingsTruncated() { return returnedFindings < totalFindings; }
    }
    /** One asserted explorer row. Exact membership is available only when the row includes it. */
    public record Relationship(ConceptRelationship row) implements Summary {
        /** A detached row carries no aggregate page status. */
        public String status() { return "ASSERTED_ROW"; }
    }

    /** Claims, identity and report findings have distinct semantics. Context comes from the enclosing summary. */
    public sealed interface Evidence permits Claim, Identity, Finding {}
    /** An oriented claim with independent support kinds. Edges follow subject-to-object order.
     * An asserted path can support a claim whose direct membership was never tested. */
    public record Claim(Triple triple, List<SemanticEvidence.Kind> kinds, Optional<EntailmentResult.Origin> origin,
            List<Triple> edges) implements Evidence {
        /** Preserves path order and freezes the kinds of support. */
        public Claim { kinds = List.copyOf(kinds); edges = List.copyOf(edges); }
    }
    /** Equality of the offered and required RDF terms, independent of resource availability. */
    public record Identity(Node term) implements Evidence {}
    /** Original report entry and optional outgoing statements of its captured source shape.
     * Definitions stop at one hop. The structured result path remains available on the entry. */
    public record Finding(ValidationResult.Finding entry, List<Triple> definition, boolean definitionTruncated,
            List<Triple> detailStatements, boolean detailTruncated)
            implements Evidence {
        /** Freezes the selected definition statements. */
        public Finding { definition = List.copyOf(definition); detailStatements = List.copyOf(detailStatements); }
    }
    /** Explicit scenario association. Type evidence is supplied independently by the caller.
     * An observed focus ties a returned finding to the subject. Without it the validation
     * decision concerns only the entire data input. */
    public record Association(Node candidate, Node subject, Optional<Triple> callerType, boolean observedFocus) {}
}
