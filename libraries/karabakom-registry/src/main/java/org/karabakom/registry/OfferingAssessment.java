// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.Gson;
import java.util.*;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.engine.matching.DeterministicMatching.Decision;
import org.karabakom.engine.matching.DeterministicMatching.Proposal;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.persistence.RegistrationInbox.Envelope;
import org.karabakom.persistence.RegistryJournal;
import org.karabakom.persistence.RegistryJournal.OfferingBatch;
import org.karabakom.persistence.RegistryJournal.OfferingLink;
import static org.karabakom.registry.OfferingFingerprint.hash;

/**
 * Short-lived English-3 evaluation for one authenticated submission. Reuse is limited to
 * detached matcher decisions, never grants, AI answers, approvals or compiled publications.
 * Every current target still passes Registry coverage and canonical validation.
 */
final class OfferingAssessment {
    private static final Gson JSON = new Gson();
    private final RegistryJournal journal;
    private final String provider;
    private final String scope;
    private final Map<String,OfferingFingerprint.Member> byOperation = new HashMap<>();
    private final SortedMap<String,OfferingFingerprint.Member> members = new TreeMap<>();
    private final Map<String,List<MatchingInput>> selectors = new HashMap<>();
    private final Map<String,RegistryJournal.Correction> corrections;
    private final Map<String,String> ids = new HashMap<>();
    private final Map<String,String> results = new HashMap<>();
    private final Map<String,String> newEvidence = new HashMap<>();
    private final Set<String> reused = new HashSet<>();
    private int retainedChars;

    OfferingAssessment(RegistryJournal journal, Envelope receipt, List<OfferingFingerprint.Member> groups,
            String policy, String matcher, Set<String> active) {
        this.journal = journal;
        provider = OfferingFingerprint.provider(receipt);
        // Immutable vocabulary graph names identify their content. A publication that only
        // changes offering graphs must not invalidate an unchanged lexical assessment.
        var editions = active.stream().filter(s -> s.startsWith("urn:karabakom:enterprise:vocabulary:v-"))
                .sorted().toList();
        scope = hash("english-evidence-v1", receipt.composition(), receipt.client(), receipt.subject(),
                policy, matcher, editions);
        for (var member : groups) {
            String id = OfferingFingerprint.offering(receipt, member.selector());
            if (members.putIfAbsent(id, member) != null)
                throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
            for (String op : member.operations()) ids.put(op,id);
            for (String op : member.operations())
                if (byOperation.putIfAbsent(op, member) != null)
                    throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
        }
        corrections = journal.corrections(members.keySet());
    }

    RegistryJournal.Correction correction(String op,String selector) {
        var change = corrections.get(RegistryJournal.correctionKey(ids.get(op),selector));
        return change == null || change.retired() ? null : change;
    }

    List<Decision> match(InstalledConceptIndex index, List<MatchingInput> inputs, Set<String> grants,
            long deadline) {
        var groups = new LinkedHashMap<String,List<MatchingInput>>();
        for (var input : inputs)
            groups.computeIfAbsent(input.path().get(1), ignored -> new ArrayList<>()).add(input);
        selectors.putAll(groups);
        var keys = new LinkedHashMap<String,String>();
        var dependencies = hash(scope, index.composition, new TreeSet<>(grants));
        groups.forEach((op, targets) -> {
            var member = byOperation.get(op);
            if (member == null) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
            keys.put(op, hash("match-v1", member.revision(), op, dependencies, targets));
        });
        var prior = journal.matchingEvidence(Set.copyOf(keys.values()));
        var decisions = new ArrayList<Decision>();
        long[] retrievalNanos = {0};
        for (var entry : groups.entrySet()) {
            if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            String op = entry.getKey();
            String key = keys.get(op);
            var targets = entry.getValue();
            String text = prior.get(key);
            if (text == null) {
                var computed = new ArrayList<Decision>();
                for (var input : targets) {
                    var decision = DeterministicMatching.match(index, input, deadline, retrievalNanos, null);
                    computed.add(snapshot(decision, null));
                    decisions.add(decision);
                }
                text = JSON.toJson(computed);
                // An oversized private trace is evaluated normally but is not cached.
                // Keep the memoized payload within the existing expanded evidence budget.
                if (text.length() <= 1048576 - retainedChars) {
                    newEvidence.put(key, text);
                    retainedChars += text.length();
                }
            } else {
                var cached = JSON.fromJson(text, Decision[].class);
                if (cached.length != targets.size()) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
                for (int i = 0; i < cached.length; i++) {
                    if (!targets.get(i).equals(cached[i].selector()))
                        throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
                    decisions.add(snapshot(cached[i], index.vocabularySnapshot));
                }
                reused.add(op);
            }
            results.put(op, hash(key, text));
        }
        return decisions;
    }

    // Enterprise proposals are pinned to the current authorized snapshot after checking
    // the complete edition and grant scope. Standard ontology proposals carry no head.
    private static Decision snapshot(Decision decision, UUID head) {
        return new Decision(decision.selector(), decision.outcome(), decision.reason(),
                proposals(decision.proposals(), head), proposals(decision.rejected(), head));
    }

    private static List<Proposal> proposals(List<Proposal> values, UUID head) {
        return values.stream().map(p -> new Proposal(p.concept(), p.edition(), p.label(), p.definition(),
                p.score(), p.evidence(), p.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")
                        ? head : null)).toList();
    }

    boolean multiple() { return members.size() > 1; }

    OfferingBatch qualify(OfferingQualification checks, String shared) {
        return checks.finish(batch(), members, shared);
    }

    OfferingBatch batch() {
        if (members.isEmpty()) return null;
        var links = new ArrayList<OfferingLink>();
        var inputs = new TreeMap<String,String>();
        members.forEach((id, member) -> {
            String text = JSON.toJson(member.operations().stream().flatMap(op ->
                    selectors.getOrDefault(op,List.of()).stream()).toList());
            if (text.length() <= 131072) inputs.put(id,text);
            boolean complete = results.keySet().containsAll(member.operations());
            String assessment = complete ? hash("assessment-v1", member.revision(),
                    member.operations().stream().map(results::get).toList()) : null;
            if (assessment != null && !corrections.isEmpty()) {
                var versions = corrections.values().stream().filter(c -> id.equals(c.pin().offering()))
                        .map(RegistryJournal.Correction::id).sorted().toList();
                if (!versions.isEmpty()) assessment = hash("correction-v1",assessment,versions);
            }
            links.add(new OfferingLink(id, member.selector(), member.revision(), member.operations().size(),
                    assessment, complete && reused.containsAll(member.operations())));
        });
        return new OfferingBatch(provider,links,newEvidence,Map.of(),Map.of(),inputs,corrections);
    }
}
