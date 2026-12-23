// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.TechnicalEvidence;
import org.karabakom.engine.matching.LexicalNormalization;
import org.karabakom.engine.matching.SemanticDigest;
import org.karabakom.persistence.MatchingVocabularyAccess;
import org.karabakom.integration.NormalizedTechnicalContract;
import org.karabakom.integration.MatchingSelectorAdapter;
import java.time.Duration;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.karabakom.persistence.EnterpriseKnowledgeStore;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** Registry admission adapter for the installed English-3 index and classifier. The selected
 * active vocabulary must be the same edition that the catalog admission writer expects. */
public final class EnglishCatalogAssessment implements CatalogSemanticAssessment {
    private final ImportStorage imports;
    /** Constructed by trusted Registry composition. */
    public EnglishCatalogAssessment() { this.imports = null; }

    /** Use the explicitly supplied Persistence vocabulary access capability. */
    public EnglishCatalogAssessment(ImportStorage imports) { this.imports = java.util.Objects.requireNonNull(imports); }

    /** Private English-3 decisions for operation and position targets of one technical revision.
     * A match is evidence for an association, never authority to publish it. */
    public record TechnicalAssessment(NormalizedTechnicalContract contract, UUID vocabularySnapshot,
            List<DeterministicMatching.Decision> decisions) {
        public TechnicalAssessment { decisions = List.copyOf(decisions); }
    }

    /** Evaluate supported operation and position targets against caller-authorized vocabulary.
     * Incomplete technical evidence is rejected before any semantic proposal is made. */
    public TechnicalAssessment assessTechnical(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, NormalizedTechnicalContract contract, UUID correlation) {
        return indexed(store, actor, security, contract, correlation, false,
                System.nanoTime() + Duration.ofSeconds(30).toNanos()).assessment();
    }

    /** Bound every index and match operation by the enclosing discovery request. */
    public TechnicalAssessment assessTechnical(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, NormalizedTechnicalContract contract, UUID correlation, long deadline) {
        return indexed(store, actor, security, contract, correlation, false, deadline).assessment();
    }

    /** Assess against the full active enterprise vocabulary. Missing stewardship scope
     * aborts rather than silently filtering a restricted competing candidate. */
    public TechnicalAssessment assessTechnicalUniqueness(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, NormalizedTechnicalContract contract, UUID correlation) {
        return indexed(store, actor, security, contract, correlation, true,
                System.nanoTime() + Duration.ofSeconds(30).toNanos()).assessment();
    }

    /** Bound the complete-scope assessment by the enclosing discovery request. */
    public TechnicalAssessment assessTechnicalUniqueness(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, NormalizedTechnicalContract contract, UUID correlation, long deadline) {
        return indexed(store, actor, security, contract, correlation, true, deadline).assessment();
    }

    /** Local to one authorized evaluation. Never retained in qualification evidence. */
    record IndexedAssessment(TechnicalAssessment assessment, InstalledConceptIndex index) {}

    IndexedAssessment indexed(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, NormalizedTechnicalContract contract, UUID correlation, boolean completeScope,
            long deadline) {
        return indexed(store, actor, security, contract, correlation, completeScope, deadline, null);
    }

    IndexedAssessment indexed(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, NormalizedTechnicalContract contract, UUID correlation, boolean completeScope,
            long deadline, OfferingAssessment offerings) {
        if (contract.completeness() != NormalizedTechnicalContract.Completeness.COMPLETE)
            throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
        security.govern(actor, Operation.READ, Set.of("urn:karabakom:catalog:standard-read"), correlation);
        if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        var grants = new HashSet<String>();
        var index = authorizedIndex(store, actor, security, correlation, deadline, grants, completeScope);
        if (!store.current().id().equals(index.vocabularySnapshot))
            throw new IllegalStateException("STALE_SNAPSHOT");
        var inputs = MatchingSelectorAdapter.inputs(contract);
        if (inputs.size() > 256) throw new IllegalStateException("EXCESSIVE_MATCH_TARGETS");
        List<DeterministicMatching.Decision> decisions;
        if (offerings != null) {
            decisions = offerings.match(index, inputs, grants, deadline);
        } else {
            decisions = new ArrayList<>();
            long[] retrievalNanos = {0};
            for (var input : inputs)
                decisions.add(DeterministicMatching.match(index, input, deadline, retrievalNanos, null));
        }
        if (!store.current().id().equals(index.vocabularySnapshot))
            throw new IllegalStateException("STALE_SNAPSHOT");
        for (String grant : grants) security.govern(actor, Operation.READ, Set.of(grant), correlation);
        return new IndexedAssessment(new TechnicalAssessment(contract, index.vocabularySnapshot, decisions), index);
    }

    InstalledConceptIndex assistanceIndex(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, UUID snapshot, UUID correlation, long deadline, boolean complete) {
        security.govern(actor, Operation.READ, Set.of("urn:karabakom:catalog:standard-read"), correlation);
        var grants = new HashSet<String>();
        var index = authorizedIndex(store, actor, security, correlation, deadline, grants, complete);
        for (String grant : grants) security.govern(actor, Operation.READ, Set.of(grant), correlation);
        if (!snapshot.equals(index.vocabularySnapshot) || !snapshot.equals(store.current().id()))
            throw new IllegalStateException("STALE_SNAPSHOT");
        return index;
    }

    private InstalledConceptIndex authorizedIndex(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, UUID correlation, long deadline, Set<String> grants) {
        return authorizedIndex(store, actor, security, correlation, deadline, grants, false);
    }

    private InstalledConceptIndex authorizedIndex(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, UUID correlation, long deadline, Set<String> grants, boolean completeScope) {
        grants.add("urn:karabakom:catalog:standard-read");
        return new InstalledConceptIndex(new MatchingVocabularyAccess(imports != null ? imports : (ImportStorage)store,
                iri -> {
                    try {
                        int split = Math.max(iri.lastIndexOf('/'), Math.max(iri.lastIndexOf('#'), iri.lastIndexOf(':')));
                        String grant = EnterpriseSemanticCatalog.namespaceGrant(iri.substring(0, split + 1));
                        security.govern(actor, Operation.READ, Set.of(grant), correlation);
                        grants.add(grant);
                        return true;
                    } catch (SecurityException denied) {
                        if (completeScope) throw denied;
                        return false;
                    }
                }), deadline);
    }

    @Override public Result assess(EnterpriseKnowledgeStore store, ResourceServer.Principal actor,
            ResourceServer security, UUID snapshot, EnterpriseSemanticCatalog.Definition definition,
            UUID correlation) {
        security.govern(actor, Operation.READ, java.util.Set.of("urn:karabakom:catalog:standard-read"), correlation);
        var grants = new HashSet<String>();
        grants.add("urn:karabakom:catalog:standard-read");
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        var index = authorizedIndex(store, actor, security, correlation, deadline, grants);
        if (!snapshot.equals(index.vocabularySnapshot))
            throw new IllegalStateException("STALE_SNAPSHOT");
        var labels = new TreeSet<String>();
        labels.add(definition.label());
        labels.addAll(definition.alternativeLabels());
        labels.addAll(definition.synonyms());
        var edges = new java.util.ArrayList<EnterpriseSemanticCatalog.Relationship>(definition.relationships());
        if (definition.relation() != null)
            edges.add(new EnterpriseSemanticCatalog.Relationship(definition.relation(), definition.target()));
        for (var edge : edges) {
            String required = edge.relation() == EnterpriseSemanticCatalog.Relation.SUBCLASS
                    ? "OWL_CLASS" : "SKOS_CONCEPT";
            if (index.annotated(SemanticDigest.digest(edge.target())).stream().noneMatch(term ->
                    term.concept().equals(edge.target()) && (term.types().contains(required)
                            || required.equals("OWL_CLASS") && term.types().contains("RDFS_CLASS"))))
                return new Result(index.vocabularySnapshot, definition, actor, Outcome.INSUFFICIENT,
                        grants, List.of(), labels.size(), true, "RELATIONSHIP_TARGET_UNAVAILABLE");
        }
        Outcome outcome = Outcome.UNMATCHED;
        var comparisons = new ArrayList<Comparison>();
        for (String label : labels) {
            var input = catalogInput(definition, label);
            var trace = new DeterministicMatching.Trace();
            var decision = DeterministicMatching.match(index, input, deadline, new long[1], trace);
            var evaluated = trace.retrieved().stream().map(ref -> candidate(index, ref.concept(),
                    ref.edition(), null)).toList();
            comparisons.add(new Comparison(label, decision.outcome().name(), decision.reason(),
                    decision.proposals().stream().map(p -> candidate(index, p.concept(), p.edition(), p)).toList(),
                    decision.rejected().stream().map(p -> candidate(index, p.concept(), p.edition(), p)).toList(),
                    evaluated, trace.omitted(), trace.omittedContradictory(), trace.evaluationLimited()));
            if (decision.outcome() != DeterministicMatching.Outcome.UNMATCHED)
                outcome = outcome == Outcome.INSUFFICIENT ? outcome : Outcome.COMPETING;
            else if (!"INSUFFICIENT_INSTALLED_EVIDENCE".equals(decision.reason())
                    || !decision.rejected().isEmpty())
                outcome = Outcome.INSUFFICIENT;
        }
        String limitation = comparisons.stream().anyMatch(Comparison::evaluationLimited)
                ? "COMPARATIVE_BUDGET_EXHAUSTED"
                : "BOUNDED_NON_EXHAUSTIVE_SEARCH";
        return new Result(index.vocabularySnapshot, definition, actor, outcome, grants,
                comparisons, labels.size(), true, limitation);
    }

    /** Reproduce the original catalog selector identity and normalized observations without protocol JSON. */
    static MatchingInput catalogInput(EnterpriseSemanticCatalog.Definition definition, String label) {
        String key = "catalog#/components/schemas/" + definition.localName();
        boolean capability = definition.kind() == EnterpriseSemanticCatalog.Kind.CAPABILITY;
        boolean property = definition.kind() == EnterpriseSemanticCatalog.Kind.DATATYPE_PROPERTY
                || definition.kind() == EnterpriseSemanticCatalog.Kind.OBJECT_PROPERTY;
        return new MatchingInput(capability ? MatchingInput.Category.CAPABILITY
                : property ? MatchingInput.Category.PROPERTY : MatchingInput.Category.SCHEMA,
                List.of(capability ? "operations" : property ? "properties" : "schemas", key),
                new TechnicalEvidence(LexicalNormalization.normalize(capability ? label : definition.localName()),
                        LexicalNormalization.normalize(label), LexicalNormalization.normalize(
                                definition.description().length() > 512 ? "" : definition.description()),
                        "", "", "", "", "", "", "", java.util.Map.of(), List.of(), false, false));
    }

    private static Candidate candidate(InstalledConceptIndex index, String iri, String revision,
            DeterministicMatching.Proposal proposal) {
        var term = index.annotated(SemanticDigest.digest(iri)).stream()
                .filter(item -> item.concept().equals(iri) && item.edition().equals(revision))
                .findFirst().orElseThrow(() -> new IllegalStateException("MATCHER_CANDIDATE_UNAVAILABLE"));
        String kind = term.types().contains("CAPABILITY") ? "CAPABILITY"
                : term.types().contains("SKOS_CONCEPT") ? "SKOS_CONCEPT"
                : term.types().contains("DATATYPE_PROPERTY") ? "DATATYPE_PROPERTY"
                : term.types().contains("OBJECT_PROPERTY") ? "OBJECT_PROPERTY"
                : term.types().contains("OWL_CLASS") || term.types().contains("RDFS_CLASS")
                        ? "OWL_CLASS" : "STANDARD_TERM";
        String definition = term.words().stream().filter(word -> word.role().equals("DEFINITION")
                || word.role().equals("DESCRIPTION")).map(InstalledConceptIndex.Lexeme::value)
                .sorted().findFirst().orElse(null);
        return new Candidate(iri, revision, term.vocabularySnapshot(), kind, term.types(),
                term.parents(), term.domains(), term.ranges(), term.properties(), term.equivalents(),
                proposal == null ? null : proposal.label(), proposal == null ? null : definition,
                proposal == null ? null : proposal.score(), proposal == null ? List.of()
                        : proposal.evidence().stream().map(e -> new Evidence(e.code(), e.location(), e.value(),
                                e.contribution(), e.family() == null ? null : e.family().name(),
                                e.status() == null ? null : e.status().name(), e.origin())).toList());
    }
}
