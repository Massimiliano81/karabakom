// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.apache.jena.graph.Node;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.explorer.ConceptDescriptor;
import org.karabakom.engine.explorer.ExplorerOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.persistence.EnterpriseKnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** Governed provider-free authoring over the installation's immutable enterprise packets.
 * One snapshot is the vocabulary edition; only its active catalog packets are projected.
 * The caller owns the store and verifier. This service owns no store, engine or model. */
public final class EnterpriseSemanticCatalog {
    private static final String GRAPH = "urn:karabakom:enterprise:vocabulary:v-";
    private static final String CAPABILITY = "https://karabakom.org/karabakom/ontology/capability/Capability";
    private static final String NATIVE = "https://karabakom.org/karabakom/ontology/";
    private static final String STANDARD_READ = "urn:karabakom:catalog:standard-read";
    private final EnterpriseKnowledgeStore store;
    private final ResourceServer security;
    private final CatalogSemanticAssessment assessment;

    /** Supported authoring kinds with distinct RDF interpretations. */
    public enum Kind { OWL_CLASS, SKOS_CONCEPT, CAPABILITY, STANDARD_TERM }
    /** One type-correct formal relationship. */
    public enum Relation { SUBCLASS, SKOS_BROADER }
    public record Relationship(Relation relation, String target) {}
    /** Typed authoring request; the namespace grant, not the label, controls identity. */
    public record Definition(String namespace, String localName, Kind kind, String label,
            String description, Relation relation, String target, Set<String> alternativeLabels,
            Set<String> synonyms, Set<Relationship> relationships) {
        public Definition(String namespace, String localName, Kind kind, String label,
                String description, Relation relation, String target) {
            this(namespace, localName, kind, label, description, relation, target, Set.of(), Set.of(), Set.of());
        }
        /** Reject malformed or incomplete requests before any store operation. */
        public Definition {
            Objects.requireNonNull(kind);
            if (namespace == null || !URI.create(namespace).isAbsolute()
                    || !(namespace.endsWith("/") || namespace.endsWith("#") || namespace.endsWith(":"))
                    || namespace.startsWith(NATIVE) || namespace.startsWith("urn:karabakom:")
                    || namespace.startsWith("http://www.w3.org/")
                    || namespace.startsWith("https://www.w3.org/"))
                throw new IllegalArgumentException("INVALID_NAMESPACE");
            if (localName == null || !localName.matches("[A-Za-z][A-Za-z0-9_-]{0,63}"))
                throw new IllegalArgumentException("INVALID_LOCAL_NAME");
            if (label == null || label.isBlank() || label.length() > 160 || label.chars().anyMatch(Character::isISOControl)
                    || description == null || description.isBlank() || description.length() > 1024
                    || description.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("INVALID_DEFINITION");
            if (kind == Kind.STANDARD_TERM || relation == null && target != null
                    || relation != null && (target == null || !URI.create(target).isAbsolute()
                            || relation == Relation.SUBCLASS && kind != Kind.OWL_CLASS
                            || relation == Relation.SKOS_BROADER && kind != Kind.SKOS_CONCEPT))
                throw new IllegalArgumentException("INVALID_RELATIONSHIP");
            alternativeLabels = Set.copyOf(alternativeLabels);
            synonyms = Set.copyOf(synonyms);
            relationships = Set.copyOf(relationships);
            for (String value : alternativeLabels) checkLexical(value);
            for (String value : synonyms) checkLexical(value);
            for (Relationship edge : relationships) {
                if (edge == null || edge.relation() == null || edge.target() == null
                        || !URI.create(edge.target()).isAbsolute()
                        || edge.relation() == Relation.SUBCLASS && kind != Kind.OWL_CLASS
                        || edge.relation() == Relation.SKOS_BROADER && kind != Kind.SKOS_CONCEPT)
                    throw new IllegalArgumentException("INVALID_RELATIONSHIP");
            }
        }
        /** Stable canonical identity, independent of packet and snapshot identifiers. */
        public String iri() { return namespace + localName; }
    }
    private static void checkLexical(String value) {
        if (value == null || value.isBlank() || value.length() > 160
                || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("INVALID_DEFINITION");
    }
    /** Active concept and the exact installation edition that authorized its visibility. */
    public record Entry(String iri, Kind kind, String graph, UUID edition, ConceptDescriptor description) {}

    /** Steward classification. Only equivalence, enrichment, specialization and new meaning
     * can produce an identity or active revision; the remaining states abstain. */
    public enum MeaningDecision { ESTABLISHED_EQUIVALENCE, POTENTIAL_EQUIVALENCE,
        COMPATIBLE_ENRICHMENT, FORMAL_SPECIALIZATION, RELATED_DISTINCT,
        ESTABLISHED_NEW_MEANING, UNRESOLVED, CONTRADICTORY }
    /** Steward-authored, type-appropriate meaning facts. These are human assertions bound to
     * a trusted comparison, not a machine proof or durable audit record. */
    public record NoveltyEvidence(UUID snapshot, Definition definition,
            String purpose, String expectedOutcome, String context,
            String distinguishingCharacteristics, Set<String> semanticInputs,
            Set<String> semanticOutputs, Set<String> constraints) {
        public NoveltyEvidence {
            Objects.requireNonNull(snapshot);
            Objects.requireNonNull(definition);
            semanticInputs = Set.copyOf(semanticInputs);
            semanticOutputs = Set.copyOf(semanticOutputs);
            constraints = Set.copyOf(constraints);
        }
    }
    /** A steward selects an exact compared candidate and supporting matcher observations.
     * These fields are requests, never authoritative assessment results. */
    public record Adjudication(MeaningDecision decision, String candidateIri,
            String candidateRevision, Set<String> supportCodes, String justification,
            NoveltyEvidence novelty) {
        public Adjudication(MeaningDecision decision, String candidateIri,
                String candidateRevision, Set<String> supportCodes, String justification) {
            this(decision, candidateIri, candidateRevision, supportCodes, justification, null);
        }
        public Adjudication {
            Objects.requireNonNull(decision);
            supportCodes = Set.copyOf(supportCodes);
            if (justification == null || justification.isBlank() || justification.length() > 1024)
                throw new IllegalArgumentException("INVALID_JUSTIFICATION");
        }
    }
    /** A no-write canonical reuse or the result of one governed activation. */
    public record Resolution(MeaningDecision decision, String canonicalIri, String graph,
            UUID snapshot, EnterpriseKnowledgeStore.Commit commit, Adjudication adjudication,
            CatalogSemanticAssessment.Result assessment,
            CatalogSemanticAssessment.Result successorAssessment) {}

    /** Bind this service to one installed enterprise store and its current authorization policy. */
    public EnterpriseSemanticCatalog(EnterpriseKnowledgeStore store, ResourceServer security) {
        this.store = Objects.requireNonNull(store);
        this.security = Objects.requireNonNull(security);
        var providers = ServiceLoader.load(CatalogSemanticAssessment.class,
                EnterpriseSemanticCatalog.class.getClassLoader()).stream()
                .filter(p -> p.type().getName().equals("org.karabakom.integration.EnglishCatalogAssessment"))
                .toList();
        this.assessment = providers.size() == 1 ? providers.getFirst().get() : null;
    }

    /** Atomically author and activate one new canonical definition at the expected head.
     * Requires a current registry declaration grant over the exact namespace. */
    public EnterpriseKnowledgeStore.Commit author(ResourceServer.Principal actor, UUID expected,
            Definition definition, UUID correlation) {
        return author(actor, expected, definition, correlation, null);
    }

    /** A free-text reason cannot establish novelty. Use the structured governed decision. */
    public EnterpriseKnowledgeStore.Commit author(ResourceServer.Principal actor, UUID expected,
            Definition definition, UUID correlation, String stewardshipReason) {
        security.govern(actor, Operation.DECLARATION, Set.of(namespaceGrant(definition.namespace())), correlation);
        throw new IllegalStateException("GOVERNED_DECISION_REQUIRED");
    }

    /** Resolve one exact proposal through a fresh trusted comparison. A caller cannot supply
     * comparison results; every activating branch rechecks the expected head in the writer. */
    public Resolution resolve(ResourceServer.Principal actor, UUID expected, Definition proposal,
            Adjudication adjudication, Definition successor, UUID correlation) {
        Objects.requireNonNull(proposal);
        Objects.requireNonNull(adjudication);
        security.govern(actor, Operation.DECLARATION,
                Set.of(namespaceGrant(proposal.namespace())), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        if (Set.of(MeaningDecision.FORMAL_SPECIALIZATION, MeaningDecision.ESTABLISHED_NEW_MEANING)
                .contains(adjudication.decision())) {
            if (activeGraph(base, proposal.iri()).isPresent())
                throw new IllegalArgumentException("DUPLICATE_IDENTITY");
            try (var view = store.view(expected, false)) {
                if (view.concepts().findConcept(proposal.iri(), ExplorerOptions.defaults()
                        .withScope(QueryScope.semanticUnion())).isPresent())
                    throw new IllegalArgumentException("DUPLICATE_IDENTITY");
                checkTargets(actor, base, proposal, correlation, view);
            }
        }
        if (assessment == null) throw new IllegalStateException("SEMANTIC_ASSESSMENT_UNAVAILABLE");
        CatalogSemanticAssessment.Result compared;
        try { compared = assessment.assess(store, actor, security, expected, proposal, correlation); }
        catch (RuntimeException failure) { throw new IllegalStateException("SEMANTIC_ASSESSMENT_UNAVAILABLE", failure); }
        if (compared == null || !expected.equals(compared.snapshot())
                || !proposal.equals(compared.definition()) || !actor.equals(compared.actor()))
            throw new IllegalStateException("SEMANTIC_ASSESSMENT_INSUFFICIENT");
        var selected = compared.comparisons().stream().flatMap(c -> c.candidates().stream())
                .filter(c -> c.iri().equals(adjudication.candidateIri())
                        && c.revision().equals(adjudication.candidateRevision())).findFirst().orElse(null);
        boolean contradiction = compared.comparisons().stream().anyMatch(c -> !c.contradictory().isEmpty()
                || c.omittedContradictory() > 0);
        if (contradiction && !Set.of(MeaningDecision.CONTRADICTORY, MeaningDecision.UNRESOLVED)
                .contains(adjudication.decision()))
            throw new IllegalStateException("CONTRADICTORY_SEMANTIC_EVIDENCE");
        if (Set.of(MeaningDecision.ESTABLISHED_EQUIVALENCE, MeaningDecision.COMPATIBLE_ENRICHMENT,
                MeaningDecision.FORMAL_SPECIALIZATION, MeaningDecision.ESTABLISHED_NEW_MEANING)
                .contains(adjudication.decision()) && (compared.comparisons().size() != compared.proposedLabels()
                || compared.comparisons().stream().anyMatch(c -> c.evaluationLimited()
                        || c.omittedAlternatives() > 0 || c.omittedContradictory() > 0)))
            throw new IllegalStateException("SEMANTIC_ASSESSMENT_INCOMPLETE");
        if (Set.of(MeaningDecision.POTENTIAL_EQUIVALENCE, MeaningDecision.RELATED_DISTINCT,
                MeaningDecision.UNRESOLVED, MeaningDecision.CONTRADICTORY).contains(adjudication.decision()))
            return new Resolution(adjudication.decision(), null, null, expected, null,
                    adjudication, compared, null);
        if (selected != null && !selected.kind().equals(proposal.kind().name()))
            throw new IllegalStateException("SEMANTIC_KIND_MISMATCH");
        switch (adjudication.decision()) {
            case ESTABLISHED_EQUIVALENCE -> {
                var support = selected == null ? List.<CatalogSemanticAssessment.Evidence>of()
                        : selected.evidence().stream().filter(e -> adjudication.supportCodes().contains(e.code())
                                && "POSITIVE_EVIDENCE".equals(e.status())).toList();
                if (successor != null || selected == null || !adjudication.supportCodes().stream()
                        .allMatch(code -> selected.evidence().stream().anyMatch(e -> code.equals(e.code())
                                && "POSITIVE_EVIDENCE".equals(e.status())))
                        || support.stream().map(CatalogSemanticAssessment.Evidence::family).distinct().count() < 2
                        || support.stream().noneMatch(e -> e.contribution() >= 18
                                && ("DESCRIPTION".equals(e.family()) || "STRUCTURE".equals(e.family())))
                        || !proposal.description().equals(selected.description())
                        || !selected.parents().containsAll(edges(proposal).stream()
                                .map(Relationship::target).toList())
                        || compared.comparisons().stream().noneMatch(c -> "STRONG_EVIDENCE".equals(c.disposition())
                                && c.candidates().contains(selected)))
                    throw new IllegalStateException("EQUIVALENCE_EVIDENCE_INSUFFICIENT");
                verifyCandidate(actor, base, selected, correlation);
                if (!store.current().id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
                return new Resolution(adjudication.decision(), selected.iri(), selected.revision(), expected,
                        null, adjudication, compared, null);
            }
            case COMPATIBLE_ENRICHMENT -> {
                if (selected == null || successor == null || !successor.iri().equals(selected.iri())
                        || !successor.kind().name().equals(selected.kind())
                        || !successor.label().equals(selected.label())
                        || !successor.description().startsWith(selected.description())
                        || !proposal.description().equals(selected.description())
                        || compared.comparisons().stream().noneMatch(c -> "STRONG_EVIDENCE".equals(c.disposition())
                                && c.candidates().contains(selected))
                        || adjudication.supportCodes().isEmpty()
                        || !adjudication.supportCodes().stream().allMatch(code -> selected.evidence().stream()
                                .anyMatch(e -> code.equals(e.code()) && "POSITIVE_EVIDENCE".equals(e.status()))))
                    throw new IllegalStateException("ENRICHMENT_EVIDENCE_INSUFFICIENT");
                verifyCandidate(actor, base, selected, correlation);
                if (activeGraph(base, selected.iri()).isEmpty())
                    throw new IllegalArgumentException("READ_ONLY_STANDARD_TERM");
                var previous = store.definition(selected.revision());
                try {
                    var next = model(successor);
                    try {
                        var subject = next.createResource(selected.iri());
                        for (String predicate : List.of(RDFS.subClassOf.getURI(),
                                "http://www.w3.org/2004/02/skos/core#broader",
                                "http://www.w3.org/2004/02/skos/core#altLabel",
                                "http://www.w3.org/2004/02/skos/core#hiddenLabel")) {
                            var property = next.createProperty(predicate);
                            for (var statement : previous.listStatements(previous.getResource(selected.iri()),
                                    property, (org.apache.jena.rdf.model.RDFNode)null).toList())
                                if (!next.contains(subject, property, statement.getObject()))
                                    throw new IllegalStateException("ENRICHMENT_REMOVES_EVIDENCE");
                            if ((predicate.equals(RDFS.subClassOf.getURI())
                                    || predicate.endsWith("#broader"))
                                    && next.listStatements(subject, property,
                                            (org.apache.jena.rdf.model.RDFNode)null).toList().stream()
                                            .anyMatch(statement -> !previous.contains(previous.getResource(selected.iri()),
                                                    property, statement.getObject())))
                                throw new IllegalStateException("ENRICHMENT_CHANGES_FORMAL_MEANING");
                        }
                    } finally { next.close(); }
                } finally { previous.close(); }
                CatalogSemanticAssessment.Result enrichedAssessment;
                try { enrichedAssessment = assessment.assess(store, actor, security, expected,
                        successor, correlation); }
                catch (RuntimeException failure) {
                    throw new IllegalStateException("SEMANTIC_ASSESSMENT_UNAVAILABLE", failure);
                }
                if (enrichedAssessment == null || !expected.equals(enrichedAssessment.snapshot())
                        || !successor.equals(enrichedAssessment.definition())
                        || !actor.equals(enrichedAssessment.actor())
                        || enrichedAssessment.comparisons().size() != enrichedAssessment.proposedLabels()
                        || enrichedAssessment.comparisons().stream().anyMatch(c -> c.evaluationLimited()
                                || c.omittedAlternatives() > 0 || c.omittedContradictory() > 0
                                || !c.contradictory().isEmpty()
                                || !"STRONG_EVIDENCE".equals(c.disposition())
                                || c.candidates().size() != 1
                                || !c.candidates().getFirst().iri().equals(selected.iri())
                                || !c.candidates().getFirst().revision().equals(selected.revision())))
                    throw new IllegalStateException("ENRICHMENT_EVIDENCE_INSUFFICIENT");
                var commit = revise(actor, expected, selected.revision(), successor, correlation);
                return new Resolution(adjudication.decision(), selected.iri(),
                        activeGraph(commit.snapshot(), selected.iri()).orElseThrow(), commit.snapshot().id(),
                        commit, adjudication, compared, enrichedAssessment);
            }
            case FORMAL_SPECIALIZATION, ESTABLISHED_NEW_MEANING -> {
                if (successor != null
                        || adjudication.decision() == MeaningDecision.FORMAL_SPECIALIZATION
                                && (proposal.relation() == null
                                        || !proposal.target().equals(adjudication.candidateIri()))
                        || adjudication.decision() == MeaningDecision.ESTABLISHED_NEW_MEANING
                                && !noveltySupported(proposal, adjudication, compared, selected))
                    throw new IllegalStateException("AFFIRMATIVE_SEMANTIC_EVIDENCE_REQUIRED");
                if (proposal.relation() != null) {
                    String targetGraph = activeGraph(base, proposal.target()).orElse(null);
                    if (targetGraph == null) {
                        var installed = findInstalled(actor,expected,proposal.target(),correlation)
                                .orElseThrow(() -> new IllegalStateException("SPECIALIZATION_TARGET_UNAVAILABLE"));
                        targetGraph = installed.graph();
                    } else security.govern(actor, Operation.READ,
                            Set.of(namespaceGrant(namespace(proposal.target()))), correlation);
                    if (!targetGraph.equals(adjudication.candidateRevision()))
                        throw new IllegalStateException("STALE_CANDIDATE");
                }
                if (selected != null && adjudication.decision() == MeaningDecision.ESTABLISHED_NEW_MEANING)
                    verifyCandidate(actor, base, selected, correlation);
                var commit = authorInternal(actor, expected, proposal, correlation, compared,
                        adjudication.decision() == MeaningDecision.FORMAL_SPECIALIZATION || selected != null);
                return new Resolution(adjudication.decision(), proposal.iri(),
                        activeGraph(commit.snapshot(), proposal.iri()).orElseThrow(), commit.snapshot().id(),
                        commit, adjudication, compared, null);
            }
            default -> throw new IllegalStateException("UNRESOLVED_SEMANTIC_DECISION");
        }
    }

    private static boolean noveltySupported(Definition proposal, Adjudication adjudication,
            CatalogSemanticAssessment.Result compared, CatalogSemanticAssessment.Candidate selected) {
        var evidence = adjudication.novelty();
        if (evidence == null || !compared.snapshot().equals(evidence.snapshot())
                || !proposal.equals(evidence.definition())
                || !substantive(evidence.context())
                || !substantive(evidence.distinguishingCharacteristics())
                || proposal.kind() == Kind.CAPABILITY
                        && (!substantive(evidence.purpose()) || !substantive(evidence.expectedOutcome())))
            return false;
        if (selected == null)
            return compared.outcome() == CatalogSemanticAssessment.Outcome.UNMATCHED
                    && (proposal.relation() == null
                            ? adjudication.candidateIri() == null && adjudication.candidateRevision() == null
                            : proposal.target().equals(adjudication.candidateIri())
                                    && adjudication.candidateRevision() != null)
                    && compared.comparisons().stream().allMatch(c -> c.candidates().isEmpty());
        return compared.outcome() == CatalogSemanticAssessment.Outcome.COMPETING
                && substantive(selected.description())
                && !proposal.description().equals(selected.description())
                && compared.comparisons().stream().allMatch(c -> "STRONG_EVIDENCE".equals(c.disposition())
                        && c.candidates().size() == 1 && c.candidates().getFirst().equals(selected))
                && !adjudication.supportCodes().isEmpty()
                && adjudication.supportCodes().stream().allMatch(code -> selected.evidence().stream()
                        .anyMatch(observation -> code.equals(observation.code())
                                && "POSITIVE_EVIDENCE".equals(observation.status())));
    }

    private static boolean substantive(String value) {
        return value != null && value.strip().length() >= 12 && value.length() <= 1024
                && value.chars().noneMatch(Character::isISOControl);
    }

    private void verifyCandidate(ResourceServer.Principal actor, EnterpriseKnowledgeStore.Snapshot base,
            CatalogSemanticAssessment.Candidate candidate, UUID correlation) {
        var current = activeGraph(base, candidate.iri());
        if (current.isPresent()) {
            security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace(candidate.iri()))), correlation);
            if (!current.get().equals(candidate.revision())) throw new IllegalStateException("STALE_CANDIDATE");
        } else {
            security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
            if (!findInstalled(actor, base.id(), candidate.iri(), correlation).map(Entry::graph)
                    .filter(candidate.revision()::equals).isPresent())
                throw new IllegalStateException("STALE_CANDIDATE");
        }
    }

    private EnterpriseKnowledgeStore.Commit authorInternal(ResourceServer.Principal actor, UUID expected,
            Definition definition, UUID correlation, CatalogSemanticAssessment.Result result,
            boolean specialization) {
        Objects.requireNonNull(definition);
        security.govern(actor, Operation.DECLARATION, Set.of(namespaceGrant(definition.namespace())), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        String iri = definition.iri();
        String graph = graph(iri);
        if (base.active().contains(graph) || base.references().contains(graph)
                || base.active().stream().anyMatch(g -> g.startsWith(graph + "-r-"))
                || base.references().stream().anyMatch(g -> g.startsWith(graph + "-r-")))
            throw new IllegalArgumentException("DUPLICATE_IDENTITY");
        try (var view = store.view(base.id(), false)) {
            if (view.concepts().findConcept(iri, ExplorerOptions.defaults()
                    .withScope(QueryScope.semanticUnion())).isPresent())
                throw new IllegalArgumentException("DUPLICATE_IDENTITY");
            checkTargets(actor, base, definition, correlation, view);
        }
        if (result == null || !base.id().equals(result.snapshot())
                || !definition.equals(result.definition()) || !actor.equals(result.actor())
                || !specialization && result.outcome() != CatalogSemanticAssessment.Outcome.UNMATCHED)
            throw new IllegalStateException("SEMANTIC_ASSESSMENT_INSUFFICIENT");
        var model = model(definition);
        try {
            var active = new TreeSet<>(base.active());
            active.add(graph);
            return store.commit(expected, Map.of(graph, model), active, base.references(),
                    () -> security.govern(actor, Operation.DECLARATION,
                            Set.of(namespaceGrant(definition.namespace())), correlation));
        } finally { model.close(); }
    }

    private void checkTargets(ResourceServer.Principal actor, EnterpriseKnowledgeStore.Snapshot base,
            Definition definition, UUID correlation, org.karabakom.engine.SemanticEngine view) {
        for (Relationship edge : edges(definition)) {
                if (activeGraph(base, edge.target()).isPresent())
                    security.govern(actor, Operation.READ,
                            Set.of(namespaceGrant(namespace(edge.target()))), correlation);
                else security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
                var target = view.concepts().findConcept(edge.target(), ExplorerOptions.defaults()
                        .withScope(catalogScope(view, base))).orElseThrow(() ->
                                new IllegalArgumentException("UNKNOWN_RELATIONSHIP_TARGET"));
                String required = edge.relation() == Relation.SUBCLASS ? OWL.Class.getURI()
                        : "http://www.w3.org/2004/02/skos/core#Concept";
                if (target.types().stream().map(Node::getURI).noneMatch(type -> required.equals(type)
                        || edge.relation() == Relation.SUBCLASS && RDFS.Class.getURI().equals(type)))
                    throw new IllegalArgumentException("RELATIONSHIP_TYPE_MISMATCH");
        }
    }

    private static List<Relationship> edges(Definition definition) {
        var result = new ArrayList<Relationship>(definition.relationships());
        if (definition.relation() != null) result.add(new Relationship(definition.relation(), definition.target()));
        return result;
    }

    private static org.apache.jena.rdf.model.Model model(Definition definition) {
        var model = ModelFactory.createDefaultModel();
        var subject = model.createResource(definition.iri());
        subject.addProperty(RDF.type, model.createResource(switch (definition.kind()) {
            case OWL_CLASS -> OWL.Class.getURI();
            case SKOS_CONCEPT -> "http://www.w3.org/2004/02/skos/core#Concept";
            case CAPABILITY -> CAPABILITY;
            case STANDARD_TERM -> throw new IllegalArgumentException("READ_ONLY_STANDARD_TERM");
        }));
        subject.addProperty(RDFS.label, model.createLiteral(definition.label(), "en"));
        subject.addProperty(RDFS.comment, model.createLiteral(definition.description(), "en"));
        for (String value : definition.alternativeLabels())
            subject.addProperty(model.createProperty("http://www.w3.org/2004/02/skos/core#altLabel"),
                    model.createLiteral(value, "en"));
        for (String value : definition.synonyms())
            subject.addProperty(model.createProperty("http://www.w3.org/2004/02/skos/core#hiddenLabel"),
                    model.createLiteral(value, "en"));
        for (Relationship edge : edges(definition)) subject.addProperty(model.createProperty(
                edge.relation() == Relation.SUBCLASS ? RDFS.subClassOf.getURI()
                        : "http://www.w3.org/2004/02/skos/core#broader"), model.createResource(edge.target()));
        return model;
    }

    /** Publish a compatible immutable successor while preserving the canonical IRI. */
    public EnterpriseKnowledgeStore.Commit revise(ResourceServer.Principal actor, UUID expected,
            String predecessor, Definition definition, UUID correlation) {
        Objects.requireNonNull(definition);
        String grant = namespaceGrant(definition.namespace());
        security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        String current = activeGraph(base, definition.iri()).orElseThrow(() ->
                new IllegalArgumentException("INACTIVE_DEFINITION"));
        if (!current.equals(predecessor)) throw new IllegalArgumentException("STALE_PREDECESSOR");
        var proposed = model(definition);
        var previous = store.definition(current);
        try {
            if (!previous.contains(proposed.createResource(definition.iri()), RDF.type,
                    proposed.getResource(switch (definition.kind()) {
                        case OWL_CLASS -> OWL.Class.getURI();
                        case SKOS_CONCEPT -> "http://www.w3.org/2004/02/skos/core#Concept";
                        case CAPABILITY -> CAPABILITY;
                        case STANDARD_TERM -> throw new IllegalArgumentException("READ_ONLY_STANDARD_TERM");
                    }))) throw new IllegalArgumentException("INCOMPATIBLE_REVISION_KIND");
            for (String predicate : List.of(RDFS.subClassOf.getURI(),
                    "http://www.w3.org/2004/02/skos/core#broader")) {
                var property = previous.createProperty(predicate);
                for (var edge : previous.listStatements(null, property, (org.apache.jena.rdf.model.RDFNode)null).toList())
                    if (!proposed.contains(proposed.createResource(definition.iri()), property, edge.getObject()))
                        throw new IllegalArgumentException("REMOVED_FORMAL_RELATIONSHIP");
            }
            try (var view = store.view(base.id(), false)) {
                checkTargets(actor, base, definition, correlation, view);
            }
            if (previous.isIsomorphicWith(proposed))
                return store.reaffirm(expected,
                        () -> security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation));
            String successor = graph(definition.iri()) + "-r-" + UUID.randomUUID();
            return store.revise(expected, predecessor, successor, proposed,
                    () -> security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation));
        } finally { previous.close(); proposed.close(); }
    }

    private static java.util.Optional<String> activeGraph(EnterpriseKnowledgeStore.Snapshot snapshot, String iri) {
        String root = graph(iri);
        var matches = snapshot.active().stream().filter(g -> g.equals(root) || g.startsWith(root + "-r-")).toList();
        if (matches.size() > 1) throw new IllegalStateException("DUPLICATE_ACTIVE_REVISION");
        return matches.stream().findFirst();
    }

    /** Read one catalog identity at a pinned snapshot, excluding private and historical packets.
     * A current read grant over its namespace is required even for historical snapshots. */
    public java.util.Optional<Entry> find(ResourceServer.Principal actor, UUID edition, String iri, UUID correlation) {
        String namespace = namespace(iri);
        security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace)), correlation);
        var selected = store.snapshot(edition);
        String graph = activeGraph(selected, iri).orElse(null);
        if (graph == null) return java.util.Optional.empty();
        try (var view = store.view(edition, false)) {
            return view.concepts().findConcept(iri, ExplorerOptions.defaults()
                    .withScope(QueryScope.namedGraph(graph)))
                    .map(description -> new Entry(iri, kind(description), graph, edition, description));
        }
    }

    /** Read one immutable installed standard definition at the same pinned snapshot.
     * The separate standard catalog grant is checked before snapshot access. */
    public java.util.Optional<Entry> findInstalled(ResourceServer.Principal actor, UUID edition,
            String iri, UUID correlation) {
        namespace(iri);
        security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
        store.snapshot(edition);
        try (var view = store.view(edition, false)) {
            return view.concepts().findConcept(iri, ExplorerOptions.defaults())
                    .map(description -> new Entry(iri, standardKind(description),
                            description.graphIris().getFirst(), edition, description));
        }
    }

    /** Atomically remove current membership while retaining its immutable packet as history. */
    public EnterpriseKnowledgeStore.Commit retire(ResourceServer.Principal actor, UUID expected,
            String iri, UUID correlation) {
        String grant = namespaceGrant(namespace(iri));
        security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        String graph = activeGraph(base, iri).orElseThrow(() ->
                new IllegalArgumentException("INACTIVE_DEFINITION"));
        var active = new TreeSet<>(base.active());
        active.remove(graph);
        var history = new TreeSet<>(base.references());
        history.add(graph);
        return store.commit(expected, Map.of(), active, history,
                () -> security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation));
    }

    private static QueryScope catalogScope(org.karabakom.engine.SemanticEngine view,
            EnterpriseKnowledgeStore.Snapshot snapshot) {
        var graphs = new ArrayList<String>();
        view.sparql().graphs().stream().filter(g -> g.role() == org.karabakom.engine.graph.GraphRole.ONTOLOGY)
                .forEach(g -> graphs.add(g.graphIri()));
        snapshot.active().stream().filter(g -> g.startsWith(GRAPH)).forEach(graphs::add);
        return QueryScope.selectedGraphs(graphs);
    }

    private static Kind kind(ConceptDescriptor description) {
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.Class.getURI()::equals)) return Kind.OWL_CLASS;
        if (description.types().stream().map(Node::getURI).anyMatch(
                "http://www.w3.org/2004/02/skos/core#Concept"::equals)) return Kind.SKOS_CONCEPT;
        if (description.types().stream().map(Node::getURI).anyMatch(CAPABILITY::equals)) return Kind.CAPABILITY;
        throw new IllegalStateException("INVALID_CATALOG_DEFINITION");
    }

    private static Kind standardKind(ConceptDescriptor description) {
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.Class.getURI()::equals)) return Kind.OWL_CLASS;
        if (description.types().stream().map(Node::getURI).anyMatch(
                "http://www.w3.org/2004/02/skos/core#Concept"::equals)) return Kind.SKOS_CONCEPT;
        return Kind.STANDARD_TERM;
    }

    private static String namespace(String iri) {
        if (iri == null || !URI.create(iri).isAbsolute()) throw new IllegalArgumentException("INVALID_IDENTITY");
        int split = Math.max(iri.lastIndexOf('/'), Math.max(iri.lastIndexOf('#'), iri.lastIndexOf(':')));
        if (split < 0 || split == iri.length() - 1) throw new IllegalArgumentException("INVALID_IDENTITY");
        return iri.substring(0, split + 1);
    }

    /** Exact administrator grant key for an HTTPS or URN namespace. */
    public static String namespaceGrant(String namespace) {
        if (namespace == null || !URI.create(namespace).isAbsolute()
                || !(namespace.endsWith("/") || namespace.endsWith("#") || namespace.endsWith(":")))
            throw new IllegalArgumentException("INVALID_NAMESPACE");
        return "urn:karabakom:catalog:namespace:" + hash(namespace);
    }

    private static String graph(String iri) {
        return GRAPH + hash(iri);
    }

    private static String hash(String iri) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(iri.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
