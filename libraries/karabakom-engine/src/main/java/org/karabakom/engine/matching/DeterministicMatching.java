// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.util.*;
import static org.karabakom.engine.matching.InstalledConceptIndex.*;

/** Generates bounded private proposals for a single revision-local selector. Retrieval, evidence
 * evaluation, eligibility and classification share no inferred mappings or mutable cross-target state. */
public final class DeterministicMatching {
    private DeterministicMatching() {}
    /** Deterministic English ranking and eligibility policy recorded on every new generation. */
    public static final String POLICY="english-3";
    /** A declaration names two distinct installed meanings. Neither is safe to select. */
    public static final String COMPETING_LABELS="COMPETING_SEMANTIC_LABELS";
    static final Set<String> GENERIC=Set.of("status","type","code","value","name","amount","identifier","reference","id");
    private static final Comparator<Proposal> ORDER=Comparator.comparingInt(Proposal::score).reversed()
            .thenComparing(Proposal::concept).thenComparing(Proposal::edition);

    /** Candidate support classification before governance review. */
    public enum Outcome { STRONG_EVIDENCE, AMBIGUOUS, UNMATCHED }
    /** Originating facet of the technical contract. All transformations of one name share one family. */
    public enum Family { IDENTIFIER, DESCRIPTION, STRUCTURE, CONTEXT, SOURCE_REFERENCE, POLICY }
    /** Distinguishes absent and unsupported evidence from observed disagreement. */
    public enum Status { POSITIVE_EVIDENCE, NEGATIVE_EVIDENCE, CONTRADICTORY_EVIDENCE, MISSING_EVIDENCE, UNSUPPORTED_EVIDENCE }
    /** Attributable observation. Older private records can omit family, status and origin. */
    public record Evidence(String code,String location,String value,int contribution,Family family,Status status,String origin) {
        /** Constructs an observation in the original evidence representation. */
        public Evidence(String code,String location,String value,int contribution) {
            this(code,location,value,contribution,null,null,null);
        }
    }
    /** Proposed concept and its exact installed graph. Scores order proposals within a target. */
    public record Proposal(String concept,String edition,String label,String definition,int score,List<Evidence> evidence,
            UUID vocabularySnapshot) {
        public Proposal(String concept,String edition,String label,String definition,int score,List<Evidence> evidence) {
            this(concept,edition,label,definition,score,evidence,null);
        }
        public Proposal { evidence=List.copyOf(evidence); }
    }
    /** Ranked alternatives, with conflicting proposals retained separately for private diagnostics. */
    public record Decision(MatchingInput selector,Outcome outcome,String reason,List<Proposal> proposals,List<Proposal> rejected) {
        public Decision { proposals=List.copyOf(proposals); rejected=rejected==null?List.of():List.copyOf(rejected); }
        /** Constructs a decision with no conflicting diagnostics, including legacy history. */
        public Decision(MatchingInput selector,Outcome outcome,String reason,List<Proposal> proposals) {
            this(selector,outcome,reason,proposals,List.of());
        }
    }
    /** Counts for the selected revision and observed private conflicts after persistence. */
    public record Summary(int eligible,int strong,int ambiguous,int unmatched,int unsupported,
            int contradictory,int conflictingTargets) {}
    /** Workflow-independent English-3 decisions with the exact evaluated vocabulary snapshot. */
    public record Evaluation(String policy,String composition,int indexedConcepts,UUID vocabularySnapshot,
            List<Decision> decisions) {
        public Evaluation { decisions=List.copyOf(decisions); }
    }

    /** Evaluate a batch under the caller's absolute monotonic deadline, including index work. */
    public static Evaluation evaluate(InstalledConceptIndex index,List<MatchingInput> targets,long end) {
        Objects.requireNonNull(index);
        var selected=List.copyOf(targets);
        var identities=new HashSet<List<?>>();
        if (selected.isEmpty() || selected.size()>6 || selected.stream().anyMatch(
                target -> !identities.add(List.of(target.category(),target.path()))))
            throw new IllegalArgumentException("INVALID_MATCH_TARGETS");
        check(end);
        long[] retrievalNanos={0};
        var decisions=new ArrayList<Decision>();
        for (var target:selected) decisions.add(decide(index,target,end,retrievalNanos));
        return new Evaluation(POLICY,index.composition,index.count,index.vocabularySnapshot,decisions);
    }
    /** Match one target within an existing absolute monotonic deadline. */
    public static Decision match(InstalledConceptIndex index,MatchingInput target,long end,Trace trace) {
        return match(index,target,end,new long[1],trace);
    }
    /** Match within the caller's deadline and accumulate retrieval measurement when requested. */
    public static Decision match(InstalledConceptIndex index,MatchingInput target,long end,long[] retrievalNanos,Trace trace) {
        check(end);
        return decide(index,target,end,retrievalNanos,trace);
    }
    /** A detached term accompanies its evidence only during comparison. */
    record Evaluated(Term term,Proposal proposal) {}
    public record Reference(String concept,String edition) {}
    /** Optional per-call measurements; never used as inputs to a decision or serialized in a manifest. */
    public static final class Trace {
        private final List<Proposal> additional = new ArrayList<>();
        private int omitted;
        private int omittedContradictory;
        private boolean evaluationLimited;
        private final Set<Reference> retrieved=new LinkedHashSet<>();
        private final Set<Reference> reviewable=new LinkedHashSet<>();
        private final Set<Reference> strongEligible=new LinkedHashSet<>();
        public List<Proposal> additional() { return List.copyOf(additional); }
        public int omitted() { return omitted; }
        public int omittedContradictory() { return omittedContradictory; }
        public boolean evaluationLimited() { return evaluationLimited; }
        public Set<Reference> retrieved() { return Collections.unmodifiableSet(new LinkedHashSet<>(retrieved)); }
        public Set<Reference> reviewable() { return Collections.unmodifiableSet(new LinkedHashSet<>(reviewable)); }
        public Set<Reference> strongEligible() { return Collections.unmodifiableSet(new LinkedHashSet<>(strongEligible)); }
    }

    static Decision decide(InstalledConceptIndex index,MatchingInput selector,long end,long[] retrievalNanos) {
        return decide(index,selector,end,retrievalNanos,null);
    }

    /** Check asserted type and format contradictions without lexical corroboration. */
    public static boolean structurallyCompatible(MatchingInput input, Term term) {
        if (input.category() == MatchingInput.Category.CAPABILITY && !term.types().contains("CAPABILITY"))
            return false;
        if (input.technical().type().equals("array") && term.types().contains("DATATYPE_PROPERTY")) return false;
        if (!compatible(input,term.types())) return false;
        var evidence = new ArrayList<Evidence>();
        MatchingEvidence.structural(input.technical(),term,evidence);
        return evidence.stream().noneMatch(item -> item.status() == Status.CONTRADICTORY_EVIDENCE);
    }

    /** Recheck a proposed meaning even when it fell outside the displayed rejection list. */
    public static boolean explicitlyNegated(MatchingInput input,Term term) {
        var observation=MatchingEvidence.description(input.technical(),term);
        return observation!=null && observation.status()==Status.CONTRADICTORY_EVIDENCE;
    }

    /** Check selector role independently of lexical scoring. */
    static boolean compatible(MatchingInput entry,List<String> types) {
        boolean scalarField=entry.scalarOutputProperty();
        if (entry.category()!=MatchingInput.Category.PROPERTY
                && entry.category()!=MatchingInput.Category.PARAMETER && !scalarField)
            return types.stream().anyMatch(Set.of("OWL_CLASS","RDFS_CLASS","SKOS_CONCEPT")::contains)
                    || entry.category()==MatchingInput.Category.CAPABILITY && types.contains("CAPABILITY")
                    || entry.category()==MatchingInput.Category.SCHEMA && types.contains("DATATYPE");
        return types.stream().anyMatch(Set.of("OBJECT_PROPERTY","DATATYPE_PROPERTY","DATATYPE")::contains)
                || scalarField && types.stream().anyMatch(Set.of("OWL_CLASS","RDFS_CLASS","SKOS_CONCEPT")::contains);
    }

    static Decision decide(InstalledConceptIndex index,MatchingInput selector,long end,long[] retrievalNanos,Trace trace) {
        check(end);
        var target=selector.technical();
        long start=System.nanoTime();
        var explicit=new LinkedHashSet<Term>();
        target.references().forEach(d -> explicit.addAll(index.annotated(d)));
        var hits=new LinkedHashSet<>(explicit);
        boolean incomplete=false;
        for (String phrase:target.retrievalPhrases()) {
            check(end);
            hits.addAll(index.lookup(phrase));
            incomplete|=index.incomplete(phrase);
            for (String token:MatchingEvidence.tokens(phrase).stream()
                    .filter(w->w.length()>2 && !GENERIC.contains(w)).limit(12).toList()) {
                hits.addAll(index.lookup(token));
                incomplete|=index.incomplete(token);
            }
        }
        incomplete|=index.addQualifiedSuffixes(target.name(),hits);
        incomplete|=index.addQualifiedSuffixes(target.title(),hits);
        incomplete|=recoverSaturatedAliases(index,target,hits,end);
        retrievalNanos[0]+=System.nanoTime()-start;
        Collection<Term> evaluate=hits;
        if (hits.size()>2048) {
            incomplete=true;
            evaluate=hits.stream().sorted(Comparator.comparing(Term::concept).thenComparing(Term::edition))
                    .limit(2048).toList();
        }
        var ranked=new ArrayList<Evaluated>();
        var rejected=new ArrayList<Proposal>();
        for (var term:evaluate) {
            check(end);
            var ref=new Reference(term.concept(),term.edition());
            if (trace!=null) trace.retrieved.add(ref);
            if (!compatible(selector,term.types())) continue;
            var proposal=MatchingEvidence.evaluate(index,target,term,explicit.contains(term));
            if (proposal==null) continue;
            if (proposal.evidence().stream().anyMatch(e -> e.status()==Status.CONTRADICTORY_EVIDENCE)) {
                rejected.add(proposal);
            } else {
                ranked.add(new Evaluated(term,proposal));
                if (trace!=null) {
                    trace.reviewable.add(ref);
                    if (eligible(proposal)) trace.strongEligible.add(ref);
                }
            }
        }
        boolean conflictingReference=target.hasReferences() && (explicit.size()!=1 || target.references().size()!=1);
        if (target.hasReferences() && ranked.stream().noneMatch(p->p.proposal().evidence().stream()
                .anyMatch(e->e.family()==Family.SOURCE_REFERENCE))) conflictingReference=true;
        var decision=classify(selector,ranked,rejected,conflictingReference,incomplete,end,trace);
        if (!competingLabels(index,selector)) return decision;
        return new Decision(selector,Outcome.AMBIGUOUS,COMPETING_LABELS,decision.proposals(),decision.rejected());
    }

    // Only whole admitted labels establish a competing reading. An alias can disprove
    // uniqueness but a generated identifier, prose fragment or initials cannot prove it.
    private static Term uniqueLabel(InstalledConceptIndex index,MatchingInput input,String phrase) {
        if (index.incomplete(phrase)) return null;
        Term found=null;
        for (var term:index.lookup(phrase)) {
            boolean label=false,alias=false;
            for (var word:term.words()) {
                if (!phrase.equals(word.phrase())) continue;
                label|=word.role().equals("LABEL");
                alias|=switch (word.role()) {
                    case "ALTERNATIVE","SYNONYM","ACRONYM","ABBREVIATION" -> true;
                    default -> false;
                };
            }
            if (!label && !alias || !structurallyCompatible(input,term)) continue;
            if (!label || found!=null || index.annotated(SemanticDigest.digest(term.concept())).size()!=1) return null;
            found=term;
        }
        return found;
    }

    private static boolean competingLabels(InstalledConceptIndex index,MatchingInput input) {
        var t=input.technical();
        if (t.name().isBlank() || t.description().isBlank() || t.name().equals(t.description())) return false;
        var described=uniqueLabel(index,input,t.description());
        if (described==null) return false;
        var named=uniqueLabel(index,input,t.name());
        return named!=null && !equivalent(named,described);
    }

    // A broad token posting is not a semantic anchor. Recover complete source phrases
    // containing that token, including aliases a truncated token lookup could have hidden.
    private static boolean recoverSaturatedAliases(InstalledConceptIndex index,TechnicalEvidence target,
                                                  Set<Term> hits,long end) {
        int probes=0;
        boolean incomplete=false;
        for (String source:List.of(target.name(),target.title(),target.description(),target.summary())) {
            var words=source.split(" ");
            if (Arrays.stream(words).noneMatch(index::saturated)) continue;
            for (int first=0;first<words.length;first++) {
                check(end);
                boolean saturated=false;
                var phrase=new StringBuilder();
                for (int last=first;last<words.length;last++) {
                    if (++probes>1024) return true;
                    if (last!=first) phrase.append(' ');
                    phrase.append(words[last]);
                    saturated|=index.saturated(words[last]);
                    if (!saturated) continue;
                    String key=phrase.toString();
                    hits.addAll(index.lookup(key));
                    if (hits.size()>2048) return true;
                    incomplete|=index.incomplete(key);
                }
            }
        }
        return incomplete;
    }

    public static boolean eligible(Proposal p) {
        var families=EnumSet.noneOf(Family.class);
        boolean anchor=false;
        for (var e:p.evidence()) {
            if (e.status()==Status.CONTRADICTORY_EVIDENCE || e.status()==Status.UNSUPPORTED_EVIDENCE
                    || e.status()==Status.NEGATIVE_EVIDENCE) return false;
            if (e.contribution()>=18 && e.family()!=Family.POLICY) families.add(e.family());
            anchor|=e.contribution()>=48;
        }
        return anchor && families.size()>=2;
    }

    private static Evidence anchor(Proposal proposal) {
        return proposal.evidence().stream().filter(e -> e.family()==Family.SOURCE_REFERENCE
                || e.family()==Family.IDENTIFIER && e.contribution()>0
                || e.family()==Family.DESCRIPTION && e.contribution()>=28).findFirst().orElse(null);
    }

    private static boolean material(Proposal top,Proposal other) {
        var rival=anchor(other);
        if (rival==null) return false;
        var lead=anchor(top);
        // A contained phrase in prose can name a participant or related object. With a
        // specific name anchor on the leader, that incidental mention alone does not
        // establish a competing interpretation of the named target.
        boolean incidental=lead!=null && lead.family()==Family.IDENTIFIER && lead.contribution()>=48
                && rival.family()==Family.DESCRIPTION && rival.contribution()<60;
        if (explicit(other) || top.score()-other.score()<15
                || !incidental && rival.contribution()>=48) return true;
        // Shared weak aliases are material when they match the same source observation.
        if (lead!=null && lead.location().equals(rival.location())
                && phrase(lead.value()).equals(phrase(rival.value()))) return true;
        return other.evidence().stream().anyMatch(e -> e.contribution()>=18
                && (e.family()==Family.CONTEXT || e.family()==Family.STRUCTURE));
    }

    private static boolean explicit(Proposal p) {
        return p.evidence().stream().anyMatch(e->e.family()==Family.SOURCE_REFERENCE);
    }

    private static boolean equivalent(Evaluated a,Evaluated b) {
        return equivalent(a.term(),b.term());
    }

    private static boolean equivalent(Term a,Term b) {
        if (a.concept().equals(b.concept())) return true;
        if (Collections.disjoint(a.types(),b.types())) return false;
        return a.equivalents().contains(b.concept())
                || b.equivalents().contains(a.concept());
    }

    // Only positive source facts may resolve a live rivalry. An asserted type/range
    // contradiction was already evaluated for every retrieved concept before this stage.
    private static String discriminator(Evaluated top,Evaluated other) {
        if (explicit(top.proposal()) && !explicit(other.proposal())) return "DISTINCT_SOURCE_REFERENCE";
        var lead=anchor(top.proposal());
        var rival=anchor(other.proposal());
        if (lead==null || rival==null || lead.family()!=Family.IDENTIFIER || lead.contribution()!=70
                || rival.family()==Family.IDENTIFIER && rival.contribution()>=58) return null;
        if (top.term().parents().contains(other.term().concept()) && top.proposal().evidence().stream()
                .anyMatch(e -> e.code().equals("DOMAIN_PROPERTY") && e.contribution()>=18))
            return "DISTINCT_ASSERTED_SUBTYPE";
        if (rival.family()!=Family.IDENTIFIER || !lead.location().equals(rival.location())) return null;
        String observed=phrase(lead.value()),alternative=phrase(rival.value());
        // A more specific observed phrase than the competitor's contained alias.
        // Tied full aliases, including synonyms of differently named terms, cannot discriminate.
        if (observed.contains(" ") && alternative.length()>2 && !GENERIC.contains(alternative)
                && (" "+observed+" ").contains(" "+alternative+" ")
                && !observed.equals(alternative) && observed.equals(phrase(local(top.term().concept()))))
            return "DISTINCT_SOURCE_QUALIFIER";
        return null;
    }

    private static Proposal note(Proposal proposal,String code,String location,String explanation,Status status) {
        var evidence=new ArrayList<>(proposal.evidence());
        evidence.add(new Evidence(code,location,explanation,0,Family.POLICY,status,POLICY));
        return new Proposal(proposal.concept(),proposal.edition(),proposal.label(),proposal.definition(),
                proposal.score(),evidence,proposal.vocabularySnapshot());
    }

    static Decision classify(MatchingInput selector,List<Evaluated> ranked,List<Proposal> rejected,
                             boolean conflictingReference,boolean incomplete,long end) {
        return classify(selector,ranked,rejected,conflictingReference,incomplete,end,null);
    }

    private static Decision classify(MatchingInput selector,List<Evaluated> ranked,List<Proposal> rejected,
            boolean conflictingReference,boolean incomplete,long end,Trace trace) {
        rejected.sort(ORDER);
        if (trace!=null) trace.omittedContradictory=Math.max(0,rejected.size()-5);
        var conflicts=rejected.stream().limit(5).toList();
        if (trace!=null) trace.evaluationLimited=incomplete;
        check(end);
        if (ranked.isEmpty()) return new Decision(selector,Outcome.UNMATCHED,
                incomplete?"COMPARATIVE_BUDGET_EXHAUSTED":conflicts.isEmpty()
                        ?"INSUFFICIENT_INSTALLED_EVIDENCE":"CONTRADICTORY_EVIDENCE",List.of(),conflicts);
        ranked.sort(Comparator.comparing(Evaluated::proposal,ORDER));
        var lead=ranked.getFirst();
        var top=lead.proposal();
        var alternatives=new ArrayList<Proposal>();
        int compared=0,unresolved=0;
        var distinctions=new ArrayList<Evidence>();
        boolean onlyEquivalent=true;
        String reason="INSUFFICIENT_CORROBORATION";
        for (int i=1;i<ranked.size();i++) {
            check(end);
            var rival=ranked.get(i);
            boolean same=equivalent(lead,rival);
            if (!same && !material(top,rival.proposal())) continue;
            if (++compared>128) { incomplete=true; break; }
            String distinction=conflictingReference || same && !explicit(top)?null:discriminator(lead,rival);
            if (distinction!=null) {
                if (distinctions.size()<5) {
                    var witness=distinction.equals("DISTINCT_SOURCE_REFERENCE")?"annotationDigests":anchor(top).location();
                    distinctions.add(new Evidence(distinction,witness,rival.proposal().concept(),0,Family.POLICY,
                            Status.POSITIVE_EVIDENCE,rival.proposal().edition()));
                }
                continue;
            }
            unresolved++;
            onlyEquivalent&=same;
            if (trace!=null && alternatives.size()==4) {
                trace.omitted++;
                if (trace.additional.size()<5) trace.additional.add(rival.proposal());
            }
            if (alternatives.size()<4) alternatives.add(note(rival.proposal(),
                    same?"EQUIVALENT_IDENTITIES":"COMPETING_CONCEPT_NOT_RESOLVED",
                    rival.proposal().concept(),same?"Equivalent interpretations retain separate installed identities."
                            :"Source observations do not distinguish this alternative from the leading concept.",Status.MISSING_EVIDENCE));
            if (explicit(rival.proposal())) conflictingReference=true;
        }
        if (trace!=null) trace.evaluationLimited=incomplete;
        boolean strong=eligible(top) && !conflictingReference && !incomplete && unresolved==0;
        if (incomplete) reason="COMPARATIVE_BUDGET_EXHAUSTED";
        else if (conflictingReference) reason="UNRESOLVED_SOURCE_ALTERNATIVES";
        else if (unresolved>4) reason="ADDITIONAL_PLAUSIBLE_ALTERNATIVES";
        else if (unresolved>0 && onlyEquivalent) reason="EQUIVALENT_IDENTITIES_REQUIRE_SELECTION";
        else if (unresolved>0) reason="INSUFFICIENT_DISCRIMINATIVE_EVIDENCE";
        else if (strong) reason=distinctions.isEmpty()?"INDEPENDENT_CORROBORATION":distinctions.getFirst().code();
        if (!distinctions.isEmpty()) {
            var evidence=new ArrayList<>(top.evidence());
            evidence.addAll(distinctions);
            top=new Proposal(top.concept(),top.edition(),top.label(),top.definition(),top.score(),evidence,
                    top.vocabularySnapshot());
        }
        if (unresolved>0 || incomplete) top=note(top,reason,"comparative assessment",incomplete
                ?"The bounded comparison could not account for all alternatives."
                :onlyEquivalent?"Equivalent readings have distinct installed identities. The contract does not select one."
                :"Shared support and score differences do not establish which meaning was intended.",Status.MISSING_EVIDENCE);
        if (unresolved>4 && !reason.equals("ADDITIONAL_PLAUSIBLE_ALTERNATIVES"))
            top=note(top,"ADDITIONAL_PLAUSIBLE_ALTERNATIVES","comparative assessment",
                    "Additional unresolved alternatives exceed the five-candidate display limit.",Status.MISSING_EVIDENCE);
        alternatives.addFirst(top);
        return new Decision(selector,strong?Outcome.STRONG_EVIDENCE:Outcome.AMBIGUOUS,reason,alternatives,conflicts);
    }

    static Decision unmatched(MatchingInput selector,String code) {
        return new Decision(selector,Outcome.UNMATCHED,code,List.of());
    }
}
