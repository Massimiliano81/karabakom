// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.List;
import org.karabakom.engine.matching.DeterministicMatching;

/** Immutable subset of a failed assessment. No raw exceptions, ranking or source bytes cross Studio. */
record TriageIssue(String code, String contract, List<String> path, String category, List<Meaning> meanings,
        String operation, SemanticClassification.Evidence assistance, String description) {
    TriageIssue(String code, String contract, List<String> path, String category, List<Meaning> meanings, String operation) {
        this(code,contract,path,category,meanings,operation,null,null);
    }
    TriageIssue(String code, String contract, List<String> path, String category, List<Meaning> meanings) {
        this(code, contract, path, category, meanings, "");
    }
    record Meaning(String label, String definition, String grant, String concept, String edition) {}

    static TriageIssue semantic(String binding, DeterministicMatching.Decision decision,
            org.karabakom.integration.NormalizedTechnicalContract contract) {
        var proposals = decision.proposals();
        boolean contradiction = DeterministicMatching.COMPETING_LABELS.equals(decision.reason())
                || proposals.isEmpty() && decision.rejected().stream().flatMap(p -> p.evidence().stream())
                .anyMatch(e -> e.status() == DeterministicMatching.Status.CONTRADICTORY_EVIDENCE);
        String code = contradiction ? "CONTRADICTORY" : switch (decision.outcome()) {
            case STRONG_EVIDENCE -> "UNRESOLVED_SEMANTIC_TARGET";
            case AMBIGUOUS -> "AMBIGUOUS";
            case UNMATCHED -> "UNMATCHED";
        };
        var meanings = proposals.stream().map(p -> {
            String grant = "urn:karabakom:catalog:standard-read";
            if (p.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
                String iri = p.concept();
                int split = Math.max(iri.lastIndexOf('/'), Math.max(iri.lastIndexOf('#'), iri.lastIndexOf(':')));
                grant = EnterpriseSemanticCatalog.namespaceGrant(iri.substring(0, split + 1));
            }
            return new Meaning(p.label(), p.definition(), grant, p.concept(), p.edition());
        }).toList();
        var path = decision.selector().path();
        var operation = contract.operations().stream().filter(op -> op.identity().equals(path.get(1)))
                .findFirst().orElseThrow();
        var attributes = operation.attributes();
        String name = attributes.getOrDefault("operationId", attributes.getOrDefault("advertisedSkillId",
                attributes.getOrDefault("name", operation.identity())));
        return new TriageIssue(code, binding, path, decision.selector().category().name(), meanings, name);
    }
}
