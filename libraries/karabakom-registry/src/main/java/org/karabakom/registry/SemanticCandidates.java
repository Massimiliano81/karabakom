// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import org.karabakom.engine.matching.*;
import org.karabakom.engine.matching.InstalledConceptIndex.Term;
import org.karabakom.engine.matching.DeterministicMatching.Decision;

/** Bounded contextual ranking over an authorized edition snapshot. Scores determine
 * shortlist order only. Revalidation uses exact identity and structural checks. */
final class SemanticCandidates {
    record Candidate(String iri, String edition, String label, String definition,
                     List<String> synonyms, String description, List<String> types) {
        Candidate(String iri, String edition, String label, String definition) {
            this(iri,edition,label,definition,List.of(),"",List.of());
        }
        Candidate {
            // Earlier journal entries contain only the original four fields.
            synonyms = synonyms == null ? List.of() : List.copyOf(synonyms);
            description = Objects.toString(description,"");
            types = types == null ? List.of() : List.copyOf(types);
        }

        List<String> metadata() {
            var fields = new ArrayList<>(List.of(label,definition));
            if (!description.isEmpty()) fields.add(description);
            fields.addAll(synonyms);
            fields.addAll(types);
            return fields;
        }
    }
    record Gap(String binding, MatchingInput input, String purpose, List<String> siblings,
               List<Candidate> pool, String origin) {
        Gap(String binding, MatchingInput input, String purpose, List<String> siblings, List<Candidate> pool) {
            this(binding,input,purpose,siblings,pool,"");
        }
        Gap withOrigin(String origin) {
            return new Gap(binding,input,purpose,siblings,pool,origin);
        }
        Gap {
            Objects.requireNonNull(origin);
            siblings = List.copyOf(siblings);
            pool = List.copyOf(pool);
        }
    }

    static boolean resolved(Decision d) {
        return d.outcome() == DeterministicMatching.Outcome.STRONG_EVIDENCE
                && d.proposals().size() == 1 && d.rejected().isEmpty();
    }

    static boolean eligible(Decision d) {
        // An incompatible alternative is no reason to drop a different compatible term.
        // Preserve source references, positive authoritative decisions and prose conflicts.
        return d.outcome() != DeterministicMatching.Outcome.STRONG_EVIDENCE && supported(d)
                && d.rejected().stream().flatMap(p -> p.evidence().stream()).noneMatch(e ->
                        e.status() == DeterministicMatching.Status.CONTRADICTORY_EVIDENCE
                        && e.family() != DeterministicMatching.Family.STRUCTURE);
    }

    private static boolean supported(Decision d) {
        return !DeterministicMatching.COMPETING_LABELS.equals(d.reason())
                && !d.selector().technical().unsupported()
                && !d.selector().technical().hasReferences() && d.selector().technical().references().isEmpty();
    }

    static boolean compatible(MatchingInput input, Term term) {
        return DeterministicMatching.structurallyCompatible(input,term);
    }

    static void validate(InstalledConceptIndex index, Decision decision, SemanticClassification.Evidence proof) {
        var candidate = proof.selected();
        if (!supported(decision) || proof.outcome() != SemanticClassification.Outcome.MATCH
                || candidate == null || !proof.alternatives().contains(candidate))
            throw new IllegalStateException("QUALIFICATION_STALE");
        // Review discloses the whole pool. Every retained alternative must still
        // refer to the same unambiguous term in the authorized catalog.
        if (proof.alternatives().size() > 10) throw new IllegalStateException("QUALIFICATION_STALE");
        var seen = new HashSet<String>();
        for (var alternative : proof.alternatives()) {
            var terms = index.annotated(SemanticDigest.digest(alternative.iri()));
            if (!seen.add(alternative.iri()) || terms.size() != 1
                    || !terms.getFirst().concept().equals(alternative.iri())
                    || !terms.getFirst().edition().equals(alternative.edition())
                    || !compatible(decision.selector(),terms.getFirst())
                    || alternative.equals(candidate) && DeterministicMatching.explicitlyNegated(
                            decision.selector(),terms.getFirst()))
                throw new IllegalStateException("QUALIFICATION_STALE");
        }
    }

    private static Set<String> tokens(String text) {
        var result = new HashSet<>(Arrays.asList(LexicalNormalization.normalize(text).split(" ")));
        result.remove("");
        return result;
    }

    private record Ranked(int score, Term term) {}
    private static final Comparator<Ranked> ORDER = Comparator.comparingInt(Ranked::score).reversed()
            .thenComparing(r -> r.term().concept()).thenComparing(r -> r.term().edition());

    static Gap retrieve(String binding, Decision decision, List<Decision> operation,
            InstalledConceptIndex index, int limit, long deadline) {
        var input = decision.selector();
        var tech = input.technical();
        var purpose = operation.stream().map(Decision::selector)
                .filter(i -> i.category() == MatchingInput.Category.CAPABILITY)
                .map(i -> i.technical().name()+" "+i.technical().description()+" "+i.technical().summary())
                .findFirst().orElse("");
        var siblings = operation.stream().map(Decision::selector).filter(i -> !i.equals(input))
                .map(i -> i.technical().name()).distinct().limit(12).toList();
        var anchors = new HashSet<String>();
        operation.stream().filter(SemanticCandidates::resolved)
                .forEach(d -> anchors.add(d.proposals().getFirst().concept()));
        var primary = tokens(String.join(" ",tech.name(),tech.description(),tech.title(),tech.summary(),tech.format()));
        var context = tokens(String.join(" ",purpose,tech.parentName(),tech.parentDescription(),
                tech.parentContext(),String.join(" ",siblings)));
        var best = new PriorityQueue<>(ORDER.reversed());
        index.uniqueTerms().forEach(term -> {
            if (System.nanoTime() >= deadline || Thread.currentThread().isInterrupted())
                throw new IllegalStateException("RETRIEVAL_TIMEOUT");
            if (!compatible(input,term)) return;
            int score = 0;
            for (var edge : List.of(term.parents(),term.domains(),term.ranges(),term.properties(),term.equivalents()))
                if (!Collections.disjoint(edge,anchors)) score += 6;
            for (var word : term.words()) {
                for (String token : word.phrase().split(" ")) {
                    if (primary.contains(token)) score += word.role().equals("LABEL") ? 5 : 2;
                    if (context.contains(token)) score++;
                }
            }
            if (score > 0) {
                best.add(new Ranked(score,term));
                if (best.size() > limit) best.remove();
            }
        });
        return new Gap(binding,input,purpose,siblings,best.stream().sorted(ORDER).map(r -> {
            var term = r.term();
            var aliases = term.words().stream()
                    .filter(w -> w.role().equals("ALTERNATIVE") || w.role().equals("SYNONYM"))
                    .map(InstalledConceptIndex.Lexeme::value).distinct().limit(3).toList();
            var definition = word(term,"DEFINITION");
            var description = word(term,"DESCRIPTION");
            return new Candidate(term.concept(),term.edition(),word(term,"LABEL"),
                    definition.isEmpty() ? description : definition,aliases,
                    definition.isEmpty() || definition.equals(description) ? "" : description,term.types());
        }).toList());
    }

    private static String word(Term term, String... roles) {
        return term.words().stream().filter(w -> List.of(roles).contains(w.role()))
                .map(InstalledConceptIndex.Lexeme::value).findFirst().orElse("");
    }
}
