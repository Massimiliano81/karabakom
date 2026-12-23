// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.Gson;
import org.karabakom.integration.NormalizedTechnicalContract;
import java.util.*;
import org.karabakom.engine.matching.DeterministicMatching.Decision;
import org.karabakom.engine.matching.DeterministicMatching.Outcome;
import org.karabakom.engine.matching.MatchingInput.Category;
import org.karabakom.persistence.RegistryJournal.OfferingBatch;
import org.karabakom.persistence.RegistryJournal.OfferingLink;

/** Deterministic readiness only. A receipt summary cannot authorize publication. */
final class OfferingQualification {
    private static final Gson JSON = new Gson();
    private record Target(String category, List<String> path, String concept, String edition) {}
    private record Proof(String revision, String assessment, String outcome, String reason, List<Target> targets) {}
    private final Map<String,List<Target>> targets = new HashMap<>();
    private final Map<String,org.karabakom.persistence.RegistryJournal.Correction> manual = new HashMap<>();
    void manual(org.karabakom.persistence.RegistryJournal.Correction change) {
        manual.put(change.selector(),change);
    }
    private final Map<String,String> failures = new HashMap<>();

    // Only adapter diagnostics with a proven local selector can be isolated.
    // Shared or ambiguous failures retain the original incomplete contract.
    static NormalizedTechnicalContract eligible(NormalizedTechnicalContract contract, Set<String> blocked) {
        if (contract.completeness() == NormalizedTechnicalContract.Completeness.COMPLETE
                || contract.diagnostics().isEmpty()) return contract;
        var ids = new HashSet<String>();
        for (var operation : contract.operations()) ids.add(operation.identity());
        var excluded = new HashSet<String>();
        for (var finding : contract.diagnostics()) {
            boolean local = switch (contract.origin()) {
                case OPENAPI -> finding.pointer().startsWith("op-")
                        && "UNSUPPORTED_MEMBER".equals(finding.code());
                case MCP -> "UNSUPPORTED_OUTPUT_SCHEMA".equals(finding.code());
                default -> false;
            };
            if (!local || !ids.contains(finding.pointer())) return contract;
            excluded.add(finding.pointer());
        }
        var remaining = contract.operations().stream().filter(op -> !excluded.contains(op.identity())).toList();
        if (remaining.isEmpty()) return contract;
        var eligible = new NormalizedTechnicalContract(contract.origin(), contract.source(), contract.documentDigest(),
                contract.revision(), contract.technical(), remaining, List.of(),
                NormalizedTechnicalContract.Completeness.COMPLETE);
        blocked.addAll(excluded);
        return eligible;
    }

    void check(List<Decision> decisions, List<Decision> reviewed) {
        if (decisions.size() != reviewed.size()) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
        for (int i = 0; i < decisions.size(); i++) {
            var decision = decisions.get(i);
            var other = reviewed.get(i);
            var selector = decision.selector();
            if (!selector.equals(other.selector())) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
            String op = selector.path().get(1);
            var change = manual.get(OfferingFingerprint.hash(selector.category(),selector.path()));
            if (change != null) {
                if (!SemanticRegistry.accepts(change,other)) failures.put(op,"OVERRIDE_CONFLICT");
                else targets.computeIfAbsent(op, ignored -> new ArrayList<>()).add(
                        new Target(selector.category().name(),selector.path(),change.concept(),change.edition()));
                continue;
            }
            if (!strong(decision)) {
                failures.putIfAbsent(op, "UNRESOLVED_SEMANTIC_TARGET");
                continue;
            }
            var choice = decision.proposals().getFirst();
            if (!strong(other) || !choice.concept().equals(other.proposals().getFirst().concept())
                    || !choice.edition().equals(other.proposals().getFirst().edition())) {
                failures.putIfAbsent(op, "STEWARDSHIP_REQUIRED");
                continue;
            }
            targets.computeIfAbsent(op, ignored -> new ArrayList<>()).add(
                    new Target(selector.category().name(), selector.path(), choice.concept(), choice.edition()));
        }
    }

    private static boolean strong(Decision decision) {
        return decision.outcome() == Outcome.STRONG_EVIDENCE && decision.proposals().size() == 1
                && decision.rejected().isEmpty();
    }

    void block(String operation, String reason) { failures.put(operation, reason); }

    OfferingBatch finish(OfferingBatch batch, Map<String,OfferingFingerprint.Member> members, String shared) {
        var links = new ArrayList<OfferingLink>();
        var evidence = new TreeMap<String,String>();
        for (var link : batch.members()) {
            String reason = shared;
            var selected = new ArrayList<Target>();
            var capabilities = new HashSet<List<String>>();
            for (var op : members.get(link.offeringId()).operations()) {
                if (reason == null) reason = failures.get(op);
                var local = targets.getOrDefault(op,List.of());
                long count = 0;
                for (var target : local) {
                    if (Category.CAPABILITY.name().equals(target.category())) {
                        capabilities.add(List.of(target.concept(), target.edition()));
                        count++;
                    }
                }
                if (reason == null && count != 1) reason = "INCOMPLETE_TARGET_COVERAGE";
                selected.addAll(local);
            }
            if (reason == null && capabilities.size() != 1) reason = "CONFLICTING_BINDINGS";
            if (reason == null && link.assessmentId() == null) reason = "INCOMPLETE_TARGET_COVERAGE";
            var proof = new Proof(link.revisionId(), link.assessmentId(),
                    reason == null ? "ACCEPTANCE" : "TRIAGE", reason, selected);
            String text = JSON.toJson(proof);
            if (text.length() > QualificationWork.TRIAGE_LIMIT) {
                proof = new Proof(link.revisionId(), link.assessmentId(), "TRIAGE", "EVIDENCE_LIMIT", List.of());
                text = JSON.toJson(proof);
            }
            evidence.put(link.offeringId(), text);
            links.add(new OfferingLink(link.offeringId(), link.selector(), link.revisionId(), link.bindings(),
                    link.assessmentId(), link.reused(), proof.outcome(), proof.reason()));
        }
        return new OfferingBatch(batch.providerId(),links,batch.matches(),evidence,Map.of(),batch.selectors(),batch.corrections());
    }

    static String summary(OfferingBatch batch) {
        long ready = batch.members().stream().filter(m -> "ACCEPTANCE".equals(m.outcome())).count();
        return JSON.toJson(new Summary(ready, batch.members().size() - ready,
                OfferingFingerprint.hash("qualification-v1", new TreeMap<>(batch.evidence()))));
    }

    private record Summary(long acceptance, long triage, String digest) {}
}
