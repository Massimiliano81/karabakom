// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.util.List;
import java.util.UUID;
import org.karabakom.security.ResourceServer.Principal;

/** Initial triage of up to six immutable draft targets. The caller receives the same private
 * candidate and conflicts as the qualified matcher, together with the decision on whether
 * governed history can contribute. Counts describe this selection at evaluation time. */
public final class MappingWorkflow {
    private MappingWorkflow() {}

    /** Review counts overlap. A proposed target can need both clarification and formal approval.
     * Unsupported and unmatched targets have no proposed association to submit to governance. */
    public record Summary(int eligible, int exactAssociations, int reuseCandidates, int strong,
            int ambiguous, int clarification, int unmatched, int unsupported, int invalidated,
            int conflictingApprovals, int requiringGovernance) {}

    /** The matching receipt preserves the original proposals even when other private submissions
     * conflict. Assessments in selector order explain the current governance capability. */
    public record Result(List<ApprovedMappingReuse.Assessment> reuse, DeterministicMatching.Result matching,
            Summary summary) {
        public Result { reuse = List.copyOf(reuse); }
    }

    /** Evaluate under the workspace's current source and concept grants. Matching can persist
     * validated proposals and retains its ordinary capacity, replay and deadline behavior. */
    public static Result evaluate(ImportWorkspace workspace, Principal actor, UUID source, String artifact,
            List<SemanticMappingManifest.Selector> selectors) {
        var reuse = ApprovedMappingReuse.lookup(workspace, actor, source, artifact, selectors);
        var selection = reuse.stream().map(ApprovedMappingReuse.Assessment::selector).toList();
        var matching = workspace.mappings().match(actor, source, artifact, selection);
        int clarification = 0;
        int governance = 0;
        for (var decision : matching.decisions()) {
            var history = workspace.clarifications().targetHistory(actor, source, artifact, decision.selector());
            var selected = history.stream().map(ClarificationService.Response::answer)
                    .filter(answer -> answer.choice() == ClarificationService.Choice.SELECT)
                    .map(answer -> new SemanticMappingService.Reference(answer.concept(), answer.edition()))
                    .distinct().toList();
            var proposals = workspace.mappings().alternatives(actor, source, artifact, decision.selector()).stream()
                    .filter(candidate -> matching.composition().equals(candidate.manifest().composition())).toList();
            var assertions = proposals.stream()
                    .filter(candidate -> candidate.origin() != SemanticMappingService.Origin.DETERMINISTIC)
                    .flatMap(candidate -> candidate.manifest().entries().stream())
                    .filter(entry -> entry.selector().equals(decision.selector())
                            && entry.meaning() == SemanticMappingManifest.Meaning.DENOTES)
                    .map(entry -> new SemanticMappingService.Reference(entry.concept(), entry.edition()))
                    .distinct().toList();
            boolean rejected = history.stream().anyMatch(response -> response.answer().choice() == ClarificationService.Choice.REJECT_ALL);
            boolean unansweredConflict = history.stream().anyMatch(response ->
                    response.answer().choice() == ClarificationService.Choice.INSUFFICIENT_INFORMATION
                    || response.answer().choice() == ClarificationService.Choice.CORRECT_METADATA);
            boolean competing = !assertions.isEmpty() && (assertions.size() > 1 || decision.proposals().stream()
                    .anyMatch(proposal -> !assertions.contains(new SemanticMappingService.Reference(proposal.concept(), proposal.edition()))));
            boolean answered = selected.size() == 1 && assertions.equals(selected) && !rejected && !unansweredConflict
                    && !(decision.outcome() == DeterministicMatching.Outcome.STRONG_EVIDENCE && competing)
                    && !decision.reason().equals("UNRESOLVED_SOURCE_ALTERNATIVES");
            if (!answered && (competing || rejected || decision.outcome() == DeterministicMatching.Outcome.AMBIGUOUS)) clarification++;
            if (!proposals.isEmpty()) governance++;
        }
        var counts = matching.summary();
        // The current governed endpoint grammar has no private technical-selector approval category.
        var summary = new Summary(counts.eligible(), 0, 0, counts.strong(), counts.ambiguous(), clarification,
                counts.unmatched(), counts.unsupported(), 0, 0, governance);
        return new Result(reuse, matching, summary);
    }
}
