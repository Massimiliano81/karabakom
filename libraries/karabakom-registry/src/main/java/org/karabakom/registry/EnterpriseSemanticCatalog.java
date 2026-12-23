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
import org.karabakom.persistence.ProviderReadBudget;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** Governed provider-free authoring over the installation's immutable enterprise packets.
 * One snapshot is the vocabulary edition; only its active catalog packets are projected.
 * The caller owns the store and verifier. This service owns no store, engine or model. */
public final class EnterpriseSemanticCatalog {
    private static final String GRAPH = "urn:karabakom:enterprise:vocabulary:v-";

    static Set<String> activeVocabulary(EnterpriseKnowledgeStore.Snapshot snapshot) {
        return snapshot.active().stream().filter(graph -> graph.startsWith(GRAPH))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
    private static final String CAPABILITY = "https://karabakom.org/karabakom/ontology/capability/Capability";
    private static final String NATIVE = "https://karabakom.org/karabakom/ontology/";
    private static final String STANDARD_READ = "urn:karabakom:catalog:standard-read";
    private final EnterpriseKnowledgeStore store;
    private final ResourceServer security;
    private final CatalogSemanticAssessment assessment;

    /** Supported authoring kinds with distinct RDF interpretations. */
    public enum Kind { OWL_CLASS, SKOS_CONCEPT, CAPABILITY, DATATYPE_PROPERTY, OBJECT_PROPERTY, STANDARD_TERM }
    /** One type-correct formal relationship. */
    public enum Relation { SUBCLASS, SKOS_BROADER }
    public record Relationship(Relation relation, String target) {}
    /** Typed authoring request; the namespace grant, not the label, controls identity. */
    public record Definition(String namespace, String localName, Kind kind, String label,
            String description, Relation relation, String target, Set<String> alternativeLabels,
            Set<String> synonyms, Set<Relationship> relationships, String domain, String range) {
        public Definition(String namespace, String localName, Kind kind, String label,
                String description, Relation relation, String target, Set<String> alternativeLabels,
                Set<String> synonyms, Set<Relationship> relationships) {
            this(namespace, localName, kind, label, description, relation, target,
                    alternativeLabels, synonyms, relationships, null, null);
        }
        public Definition(String namespace, String localName, Kind kind, String label,
                String description, Relation relation, String target) {
            this(namespace, localName, kind, label, description, relation, target,
                    Set.of(), Set.of(), Set.of(), null, null);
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
            boolean property = kind == Kind.DATATYPE_PROPERTY || kind == Kind.OBJECT_PROPERTY;
            if ((!property && (domain != null || range != null))
                    || domain != null && !absoluteReference(domain)
                    || range != null && !absoluteReference(range))
                throw new IllegalArgumentException("INVALID_PROPERTY_SIGNATURE");
        }
        /** Stable canonical identity, independent of packet and snapshot identifiers. */
        public String iri() { return namespace + localName; }
    }
    private static boolean absoluteReference(String iri) {
        try { return iri != null && !iri.isBlank() && URI.create(iri).isAbsolute(); }
        catch (IllegalArgumentException malformed) { return false; }
    }
    private static void checkLexical(String value) {
        if (value == null || value.isBlank() || value.length() > 160
                || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("INVALID_DEFINITION");
    }
    private static byte[] digest(String value) {
        try { return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)); }
        catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }
    /** Active concept and the exact installation edition that authorized its visibility. */
    public record Entry(String iri, Kind kind, String graph, UUID edition, ConceptDescriptor description) {}

    /** Steward classification. Only equivalence, enrichment, specialization and new meaning
     * can produce an identity or active revision; the remaining states abstain. */
    public enum MeaningDecision { ESTABLISHED_EQUIVALENCE, POTENTIAL_EQUIVALENCE,
        COMPATIBLE_ENRICHMENT, FORMAL_SPECIALIZATION, RELATED_DISTINCT,
        ESTABLISHED_NEW_MEANING, ESTABLISHED_RELATED_DISTINCT, UNRESOLVED, CONTRADICTORY }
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
    /** A governed replacement affects future selections; existing citations remain pinned. */
    public record CanonicalResolution(String source, String sourceRevision, String preferred,
            String preferredRevision, EnterpriseKnowledgeStore.Commit commit,
            CatalogSemanticAssessment.Result comparison, EnterpriseKnowledgeStore.CanonicalImpact impact) {}
    /** Steward account of the business meaning shared by both exact revisions. */
    public record ResolutionMeaning(String purpose, String outcome, String context,
            String distinguishingCharacteristics, String justification) {
        public ResolutionMeaning {
            if (!substantive(purpose) || !substantive(outcome) || !substantive(context)
                    || !substantive(distinguishingCharacteristics) || !substantive(justification))
                throw new IllegalArgumentException("INSUFFICIENT_EQUIVALENCE_EVIDENCE");
        }
    }

    /** Bind this service to one installed enterprise store and its current authorization policy. */
    public EnterpriseSemanticCatalog(EnterpriseKnowledgeStore store, ResourceServer security) {
        this(store, security, new EnglishCatalogAssessment());
    }

    /** Trusted composition may supply an assessment for focused admission verification. */
    EnterpriseSemanticCatalog(EnterpriseKnowledgeStore store, ResourceServer security,
            CatalogSemanticAssessment assessment) {
        this.store = Objects.requireNonNull(store);
        this.security = Objects.requireNonNull(security);
        this.assessment = assessment;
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
        if (adjudication.decision() == MeaningDecision.ESTABLISHED_RELATED_DISTINCT && !actor.human())
            throw new SecurityException("HUMAN_STEWARD_REQUIRED");
        security.govern(actor, Operation.DECLARATION,
                Set.of(namespaceGrant(proposal.namespace())), correlation);
        String fingerprint = UUID.nameUUIDFromBytes(new com.google.gson.Gson().toJson(
                java.util.Arrays.asList(actor.issuer(), actor.subject(), actor.client(), expected,
                        correlation, requestIdentity(proposal), adjudication.decision(),
                        adjudication.candidateIri(), adjudication.candidateRevision(),
                        new TreeSet<>(adjudication.supportCodes()), adjudication.justification(),
                        adjudication.novelty() == null ? null : java.util.Arrays.asList(
                                adjudication.novelty().snapshot(), requestIdentity(adjudication.novelty().definition()),
                                adjudication.novelty().purpose(), adjudication.novelty().expectedOutcome(),
                                adjudication.novelty().context(), adjudication.novelty().distinguishingCharacteristics(),
                                new TreeSet<>(adjudication.novelty().semanticInputs()),
                                new TreeSet<>(adjudication.novelty().semanticOutputs()),
                                new TreeSet<>(adjudication.novelty().constraints())),
                        successor == null ? null : requestIdentity(successor)))
                .getBytes(StandardCharsets.UTF_8)).toString();
        return store.governedDecision(expected, correlation, fingerprint,
                () -> resolveChecked(actor, expected, proposal, adjudication, successor, correlation, false, null),
                resolution -> new EnterpriseKnowledgeStore.StewardDecision(correlation, null, expected,
                        store.current().id(), actor.issuer(), actor.subject(), actor.client(),
                        proposal.namespace(), resolution.decision().name(), resolution.canonicalIri(),
                        resolution.graph(), decisionJson(actor, store.snapshot(expected), proposal, successor, resolution)),
                () -> {
                    security.govern(actor, Operation.DECLARATION,
                            Set.of(namespaceGrant(proposal.namespace())), correlation);
                    if (adjudication.decision() == MeaningDecision.ESTABLISHED_RELATED_DISTINCT
                            && adjudication.candidateIri() != null)
                        security.govern(actor, Operation.READ,
                                Set.of(candidateReadGrant(expected,adjudication.candidateIri())),correlation);
                });
    }

    /** Independently approve one exact, nonactivating related-distinct steward decision.
     * The current catalog and semantic evidence are rechecked in the activation writer. */
    public Resolution approveRelatedDistinct(ResourceServer.Principal approver, String namespace, UUID expected,
            UUID proposalCorrelation, UUID approvalCorrelation) {
        Objects.requireNonNull(approver);
        String grant = namespaceGrant(namespace);
        Objects.requireNonNull(proposalCorrelation);
        Objects.requireNonNull(approvalCorrelation);
        if (!approver.human()) throw new SecurityException("HUMAN_APPROVER_REQUIRED");
        security.govern(approver, Operation.APPROVE, Set.of(grant), approvalCorrelation);
        security.govern(approver, Operation.READ, Set.of(grant), approvalCorrelation);
        var proposals = store.stewardDecisions(proposalCorrelation);
        if (proposals.size() != 1 || !namespace.equals(proposals.getFirst().namespace()))
            throw new IllegalArgumentException("UNKNOWN_RELATED_DISTINCT_PROPOSAL");
        var prior = proposals.getFirst();
        if (!MeaningDecision.ESTABLISHED_RELATED_DISTINCT.name().equals(prior.outcome())
                || !expected.equals(prior.base()) || !expected.equals(prior.result()))
            throw new IllegalStateException("STALE_RELATED_DISTINCT_PROPOSAL");
        if (approver.issuer().equals(prior.issuer()) && approver.subject().equals(prior.subject()))
            throw new SecurityException("SELF_APPROVAL");
        var evidence = com.google.gson.JsonParser.parseString(prior.evidence()).getAsJsonObject();
        var gson = new com.google.gson.Gson();
        var proposal = gson.fromJson(evidence.get("proposal"), Definition.class);
        var adjudication = gson.fromJson(evidence.get("adjudication"), Adjudication.class);
        if (proposal == null || adjudication == null || adjudication.decision()
                != MeaningDecision.ESTABLISHED_RELATED_DISTINCT
                || !proposal.namespace().equals(prior.namespace())
                || !proposal.iri().equals(prior.canonicalIri()))
            throw new IllegalStateException("INVALID_RELATED_DISTINCT_PROPOSAL");
        Runnable authorize = () -> {
            security.govern(approver, Operation.APPROVE, Set.of(grant), approvalCorrelation);
            security.govern(approver, Operation.DECLARATION, Set.of(grant), approvalCorrelation);
            security.govern(approver, Operation.READ,
                    Set.of(candidateReadGrant(expected, adjudication.candidateIri())), approvalCorrelation);
        };
        authorize.run();
        String fingerprint = UUID.nameUUIDFromBytes((proposalCorrelation + "|" + approvalCorrelation
                + "|" + approver.issuer() + "|" + approver.subject()).getBytes(StandardCharsets.UTF_8)).toString();
        return store.governedDecision(expected, approvalCorrelation, fingerprint,
                () -> resolveChecked(approver, expected, proposal, adjudication, null,
                        approvalCorrelation, true, evidence.get("trustedComparison")),
                result -> new EnterpriseKnowledgeStore.StewardDecision(approvalCorrelation, null, expected,
                        store.current().id(), approver.issuer(), approver.subject(), approver.client(),
                        proposal.namespace(), "RELATED_DISTINCT_APPROVED", result.canonicalIri(),
                        result.graph(), gson.toJson(Map.of("proposalCorrelation", proposalCorrelation,
                                "proposalEvidenceSha256", HexFormat.of().formatHex(digest(prior.evidence())),
                                "approvalEvidence",
                                decisionJson(approver, store.snapshot(expected), proposal, null, result)))),
                authorize);
    }

    /** Read one recorded decision under its original namespace's current read policy. */
    public List<EnterpriseKnowledgeStore.StewardDecision> decisions(
            ResourceServer.Principal actor, String namespace, UUID correlation) {
        security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace)), correlation);
        var recorded = store.stewardDecisions(correlation);
        return recorded.stream().filter(value -> namespace.equals(value.namespace()))
                .map(EnterpriseSemanticCatalog::publicDecision).toList();
    }

    /** Select a preferred active identity after comparing the source's exact immutable meaning.
     * Both namespace grants are checked again by the transactional writer. */
    public CanonicalResolution resolveCanonical(ResourceServer.Principal actor, UUID expected,
            Definition source, String sourceRevision, String preferred, String preferredRevision,
            Set<String> supportCodes, ResolutionMeaning meaning, UUID correlation) {
        Objects.requireNonNull(source);
        Objects.requireNonNull(sourceRevision);
        Objects.requireNonNull(preferredRevision);
        Objects.requireNonNull(supportCodes);
        Objects.requireNonNull(meaning);
        Objects.requireNonNull(correlation);
        String targetNamespace = namespace(preferred);
        if (source.iri().equals(preferred)) throw new IllegalArgumentException("SELF_RESOLUTION");
        security.govern(actor, Operation.DECLARATION,
                Set.of(namespaceGrant(source.namespace())), correlation);
        var inspected = store.snapshot(expected);
        boolean installedTarget = activeGraph(inspected, preferred).isEmpty()
                && findInstalled(actor, expected, preferred, correlation).isPresent();
        String targetGrant = installedTarget ? STANDARD_READ : namespaceGrant(targetNamespace);
        Runnable authorize = () -> {
            security.govern(actor, Operation.DECLARATION,
                    Set.of(namespaceGrant(source.namespace())), correlation);
            security.govern(actor, Operation.READ,
                    new TreeSet<>(List.of(namespaceGrant(source.namespace()), targetGrant)), correlation);
            if (!installedTarget) security.govern(actor, Operation.DECLARATION,
                    Set.of(targetGrant), correlation);
        };
        authorize.run();
        String fingerprint = UUID.nameUUIDFromBytes(new com.google.gson.Gson().toJson(List.of(
                actor.issuer(), actor.subject(), actor.client(), expected, correlation,
                requestIdentity(source), sourceRevision, preferred, preferredRevision,
                new TreeSet<>(supportCodes), meaning)).getBytes(StandardCharsets.UTF_8)).toString();
        var recorded = store.governedDecision(expected, correlation, fingerprint, () -> {
            var base = store.current();
            if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
            if (!sourceRevision.equals(activeGraph(base, source.iri()).orElse(null))
                    || installedTarget == activeGraph(base, preferred).isPresent())
                throw new IllegalStateException("STALE_CANONICAL_REVISION");
            if (installedTarget) {
                var target = findInstalled(actor, expected, preferred, correlation).orElseThrow(() ->
                        new IllegalStateException("STALE_CANONICAL_REVISION"));
                if (!preferredRevision.equals(target.graph()))
                    throw new IllegalStateException("STALE_CANONICAL_REVISION");
                if (source.kind() != target.kind()) throw new IllegalStateException("SEMANTIC_KIND_MISMATCH");
            } else if (!preferredRevision.equals(activeGraph(base, preferred).orElse(null)))
                throw new IllegalStateException("STALE_CANONICAL_REVISION");
            else if (find(actor, expected, preferred, correlation).map(Entry::kind)
                    .filter(source.kind()::equals).isEmpty())
                throw new IllegalStateException("SEMANTIC_KIND_MISMATCH");
            var actual = store.definition(sourceRevision);
            var submitted = model(source);
            try {
                if (!actual.isIsomorphicWith(submitted))
                    throw new IllegalArgumentException("SOURCE_DEFINITION_MISMATCH");
            } finally { actual.close(); submitted.close(); }
            for (var prior : store.canonicalResolutions()) {
                var previous = com.google.gson.JsonParser.parseString(prior.evidence()).getAsJsonObject();
                String previousSource = previous.get("source").getAsString();
                if (previousSource.equals(source.iri())) throw new IllegalStateException("SOURCE_ALREADY_RESOLVED");
                if (previousSource.equals(preferred) || prior.canonicalIri().equals(source.iri()))
                    throw new IllegalStateException("RESOLUTION_CHAIN");
            }
            if (assessment == null) throw new IllegalStateException("SEMANTIC_ASSESSMENT_UNAVAILABLE");
            CatalogSemanticAssessment.Result compared;
            try { compared = assessment.assess(store, actor, security, expected, source, correlation); }
            catch (RuntimeException failure) {
                throw new IllegalStateException("SEMANTIC_ASSESSMENT_UNAVAILABLE", failure);
            }
            if (compared == null || !expected.equals(compared.snapshot())
                    || !source.equals(compared.definition()) || !actor.equals(compared.actor()))
                throw new IllegalStateException("SEMANTIC_ASSESSMENT_INSUFFICIENT");
            var targets = compared.comparisons().stream().flatMap(c -> c.candidates().stream())
                    .filter(candidate -> candidate.iri().equals(preferred)
                            && candidate.revision().equals(preferredRevision)).toList();
                if (targets.stream().anyMatch(candidate -> !candidate.kind().equals(source.kind().name())
                    || !source.description().equals(candidate.description())
                    || !Set.copyOf(candidate.parents()).equals(edges(source).stream()
                            .map(Relationship::target).collect(java.util.stream.Collectors.toSet()))
                    || !candidate.domains().equals(source.domain() == null ? List.of() : List.of(source.domain()))
                    || !candidate.ranges().equals(source.range() == null ? List.of() : List.of(source.range()))
                    || !candidate.properties().isEmpty() || !candidate.equivalents().isEmpty()))
                throw new IllegalStateException("FORMAL_STRUCTURE_MISMATCH");
            if (compared.comparisons().size() != compared.proposedLabels()
                    || compared.comparisons().stream().anyMatch(c -> c.evaluationLimited()
                            || c.omittedAlternatives() > 0 || c.omittedContradictory() > 0
                            || !c.contradictory().isEmpty()
                            || c.candidates().stream().anyMatch(candidate ->
                                    candidate.kind().equals(source.kind().name())
                                            && !candidate.iri().equals(source.iri())
                                            && !candidate.iri().equals(preferred))))
                throw new IllegalStateException("AMBIGUOUS_SEMANTIC_EVIDENCE");
            if (targets.isEmpty() || targets.size() != compared.comparisons().size()
                    || targets.stream().anyMatch(candidate -> supportCodes.isEmpty()
                            || !supportCodes.stream().allMatch(code -> candidate.evidence().stream().anyMatch(e ->
                                    code.equals(e.code()) && "POSITIVE_EVIDENCE".equals(e.status())))
                            || candidate.evidence().stream().filter(e -> supportCodes.contains(e.code())
                                    && "POSITIVE_EVIDENCE".equals(e.status()))
                                    .map(CatalogSemanticAssessment.Evidence::family).distinct().count() < 2
                            || candidate.evidence().stream().noneMatch(e -> supportCodes.contains(e.code())
                                    && e.contribution() >= 18 && ("DESCRIPTION".equals(e.family())
                                            || "STRUCTURE".equals(e.family())))))
                throw new IllegalStateException("EQUIVALENCE_EVIDENCE_INSUFFICIENT");
            var impact = store.canonicalImpact(source.iri());
            var commit = store.advanceCanonicalResolution(expected, authorize);
            return new CanonicalResolution(source.iri(), sourceRevision, preferred,
                    preferredRevision, commit, compared, impact);
        }, result -> {
            var evidence = new java.util.LinkedHashMap<String,Object>();
            evidence.put("source", result.source());
            evidence.put("sourceRevision", result.sourceRevision());
            evidence.put("preferred", result.preferred());
            evidence.put("preferredRevision", result.preferredRevision());
            evidence.put("supportCodes", new TreeSet<>(supportCodes));
            evidence.put("meaning", meaning);
            evidence.put("comparison", comparisonJson(result.comparison()));
            evidence.put("impact", result.impact());
            evidence.put("authorization", Map.of("issuer", actor.issuer(), "subject", actor.subject(),
                    "client", actor.client(), "sourceGrant", namespaceGrant(source.namespace()),
                    "targetGrant", targetGrant, "tokenScopes", new TreeSet<>(actor.scopes()),
                    "catalogComposition", store.snapshot(expected).metadata().composition()));
            return new EnterpriseKnowledgeStore.StewardDecision(correlation, null, expected,
                    result.commit().snapshot().id(), actor.issuer(), actor.subject(), actor.client(),
                    source.namespace(), "CANONICAL_RESOLUTION", preferred, preferredRevision,
                    new com.google.gson.Gson().toJson(evidence));
        }, authorize);
        return new CanonicalResolution(recorded.source(), recorded.sourceRevision(),
                recorded.preferred(), recorded.preferredRevision(), recorded.commit(),
                recorded.comparison(), new EnterpriseKnowledgeStore.CanonicalImpact(List.of(), List.of()));
    }

    /** Resolve the future association identity under current read grants for every hop. */
    public String preferred(ResourceServer.Principal actor, String iri, UUID correlation) {
        security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace(iri))), correlation);
        String selected = store.preferredCanonical(iri);
        String grant = activeGraph(store.current(), selected).isPresent()
                ? namespaceGrant(namespace(selected)) : STANDARD_READ;
        security.govern(actor, Operation.READ, Set.of(grant), correlation);
        return selected;
    }

    private static EnterpriseKnowledgeStore.StewardDecision publicDecision(
            EnterpriseKnowledgeStore.StewardDecision decision) {
        if (!"CANONICAL_RESOLUTION".equals(decision.outcome())) return decision;
        var evidence = com.google.gson.JsonParser.parseString(decision.evidence()).getAsJsonObject();
        var impact = evidence.remove("impact").getAsJsonObject();
        evidence.add("impactSummary", new com.google.gson.Gson().toJsonTree(Map.of(
                "references", impact.getAsJsonArray("references").size())));
        return new EnterpriseKnowledgeStore.StewardDecision(decision.correlation(), decision.timestamp(),
                decision.base(), decision.result(), decision.issuer(), decision.subject(), decision.client(),
                decision.namespace(), decision.outcome(), decision.canonicalIri(), decision.revision(),
                evidence.toString());
    }


    private static Object requestIdentity(Definition definition) {
        return java.util.Arrays.asList(definition.namespace(), definition.localName(), definition.kind(),
                definition.label(), definition.description(), definition.relation(), definition.target(),
                new TreeSet<>(definition.alternativeLabels()), new TreeSet<>(definition.synonyms()),
                definition.relationships().stream().map(edge -> edge.relation() + "|" + edge.target())
                        .sorted().toList(), definition.domain(), definition.range());
    }

    private static String decisionJson(ResourceServer.Principal actor,
            EnterpriseKnowledgeStore.Snapshot base, Definition proposal, Definition successor, Resolution resolution) {
        var fields = new java.util.LinkedHashMap<String, Object>();
        fields.put("authorization", Map.of("issuer", actor.issuer(), "subject", actor.subject(),
                "client", actor.client(), "tokenScopes", new TreeSet<>(actor.scopes()),
                "declarationGrant", namespaceGrant(proposal.namespace()),
                "catalogComposition", base.metadata().composition()));
        fields.put("proposal", proposal);
        fields.put("successor", successor);
        fields.put("adjudication", resolution.adjudication());
        fields.put("trustedComparison", comparisonJson(resolution.assessment()));
        fields.put("trustedSuccessorComparison", comparisonJson(resolution.successorAssessment()));
        return new com.google.gson.Gson().toJson(fields);
    }

    private static Object comparisonJson(CatalogSemanticAssessment.Result assessment) {
        if (assessment == null) return null;
        var fields = new java.util.LinkedHashMap<String, Object>();
        fields.put("snapshot", assessment.snapshot());
        fields.put("definition", assessment.definition());
        fields.put("outcome", assessment.outcome());
        fields.put("authorizedGrants", assessment.authorizedGrants());
        fields.put("comparisons", assessment.comparisons());
        fields.put("proposedLabels", assessment.proposedLabels());
        fields.put("boundedSearch", assessment.boundedSearch());
        fields.put("limitation", assessment.limitation());
        return fields;
    }

    private Resolution resolveChecked(ResourceServer.Principal actor, UUID expected, Definition proposal,
            Adjudication adjudication, Definition successor, UUID correlation, boolean approved,
            com.google.gson.JsonElement expectedComparison) {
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
        if (expectedComparison != null) {
            var prior = expectedComparison.getAsJsonObject().deepCopy();
            var grants = prior.remove("authorizedGrants");
            if (grants == null || !grants.isJsonArray())
                throw new IllegalStateException("STALE_SEMANTIC_ASSESSMENT");
            for (var grant : grants.getAsJsonArray())
                if (!grant.isJsonPrimitive() || !compared.authorizedGrants().contains(grant.getAsString()))
                    throw new IllegalStateException("STALE_SEMANTIC_ASSESSMENT");
            var fresh = new com.google.gson.Gson().toJsonTree(comparisonJson(compared)).getAsJsonObject();
            fresh.remove("authorizedGrants");
            if (!prior.equals(fresh)) throw new IllegalStateException("STALE_SEMANTIC_ASSESSMENT");
        }
        var selected = compared.comparisons().stream().flatMap(c -> c.candidates().stream())
                .filter(c -> c.iri().equals(adjudication.candidateIri())
                        && c.revision().equals(adjudication.candidateRevision())).findFirst().orElse(null);
        boolean contradiction = compared.comparisons().stream().anyMatch(c -> !c.contradictory().isEmpty()
                || c.omittedContradictory() > 0);
        if (contradiction && !Set.of(MeaningDecision.CONTRADICTORY, MeaningDecision.UNRESOLVED)
                .contains(adjudication.decision()))
            throw new IllegalStateException("CONTRADICTORY_SEMANTIC_EVIDENCE");
        if (Set.of(MeaningDecision.ESTABLISHED_EQUIVALENCE, MeaningDecision.COMPATIBLE_ENRICHMENT,
                MeaningDecision.FORMAL_SPECIALIZATION, MeaningDecision.ESTABLISHED_NEW_MEANING,
                MeaningDecision.ESTABLISHED_RELATED_DISTINCT)
                .contains(adjudication.decision()) && (compared.comparisons().size() != compared.proposedLabels()
                || compared.comparisons().stream().anyMatch(c -> c.evaluationLimited()
                        || c.omittedAlternatives() > 0 || c.omittedContradictory() > 0)))
            throw new IllegalStateException("SEMANTIC_ASSESSMENT_INCOMPLETE");
        if (Set.of(MeaningDecision.POTENTIAL_EQUIVALENCE, MeaningDecision.RELATED_DISTINCT,
                MeaningDecision.UNRESOLVED, MeaningDecision.CONTRADICTORY).contains(adjudication.decision()))
            return new Resolution(adjudication.decision(), null, null, expected, null,
                    adjudication, compared, null);
        if (selected != null && adjudication.decision() != MeaningDecision.ESTABLISHED_RELATED_DISTINCT
                && !selected.kind().equals(proposal.kind().name()))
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
            case FORMAL_SPECIALIZATION, ESTABLISHED_NEW_MEANING, ESTABLISHED_RELATED_DISTINCT -> {
                if (successor != null
                        || adjudication.decision() == MeaningDecision.FORMAL_SPECIALIZATION
                                && (proposal.relation() == null
                                        || !proposal.target().equals(adjudication.candidateIri()))
                        || adjudication.decision() == MeaningDecision.ESTABLISHED_NEW_MEANING
                                && !noveltySupported(proposal, adjudication, compared, selected)
                        || adjudication.decision() == MeaningDecision.ESTABLISHED_RELATED_DISTINCT
                                && !relatedDistinctSupported(proposal,adjudication,compared,selected))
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
                if (selected != null && Set.of(MeaningDecision.ESTABLISHED_NEW_MEANING,
                        MeaningDecision.ESTABLISHED_RELATED_DISTINCT).contains(adjudication.decision()))
                    verifyCandidate(actor, base, selected, correlation);
                if (adjudication.decision() == MeaningDecision.ESTABLISHED_RELATED_DISTINCT && !approved)
                    return new Resolution(adjudication.decision(), proposal.iri(), null, expected,
                            null, adjudication, compared, null);
                String relatedGrant = adjudication.decision() == MeaningDecision.ESTABLISHED_RELATED_DISTINCT
                        ? candidateReadGrant(expected,selected.iri()) : null;
                var commit = authorInternal(actor, expected, proposal, correlation, compared,
                        adjudication.decision() == MeaningDecision.FORMAL_SPECIALIZATION || selected != null
                                || proposal.kind() == Kind.CAPABILITY
                                        && compared.outcome() == CatalogSemanticAssessment.Outcome.COMPETING,
                        relatedGrant);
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
            return (compared.outcome() == CatalogSemanticAssessment.Outcome.UNMATCHED
                    && compared.comparisons().stream().allMatch(c -> c.candidates().isEmpty())
                    || proposal.kind() == Kind.CAPABILITY
                            && compared.outcome() == CatalogSemanticAssessment.Outcome.COMPETING
                            && compared.comparisons().stream().anyMatch(c -> !c.candidates().isEmpty())
                            && compared.comparisons().stream().allMatch(c -> c.candidates().stream()
                                    .noneMatch(candidate -> candidate.kind().equals(Kind.CAPABILITY.name()))))
                    && (proposal.relation() == null
                            ? adjudication.candidateIri() == null && adjudication.candidateRevision() == null
                            : proposal.target().equals(adjudication.candidateIri())
                                    && adjudication.candidateRevision() != null);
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

    /** Admit a distinct meaning only after one exact, visible, non-contradictory candidate
     * was considered and the steward supplied affirmative contextual differentiation. */
    private static boolean relatedDistinctSupported(Definition proposal, Adjudication adjudication,
            CatalogSemanticAssessment.Result compared, CatalogSemanticAssessment.Candidate selected) {
        var evidence = adjudication.novelty();
        if (selected == null || evidence == null || proposal.relation() != null
                || !compared.snapshot().equals(evidence.snapshot()) || !proposal.equals(evidence.definition())
                || !substantive(evidence.context()) || !substantive(evidence.distinguishingCharacteristics())
                || !substantive(evidence.purpose()) || !substantive(evidence.expectedOutcome())
                || !substantive(selected.description())
                || proposal.description().equals(selected.description())
                || compared.outcome() != CatalogSemanticAssessment.Outcome.COMPETING
                || adjudication.supportCodes().isEmpty()
                || compared.comparisons().stream().anyMatch(c -> c.evaluationLimited()
                        || c.omittedAlternatives() > 0 || c.omittedContradictory() > 0
                        || !c.contradictory().isEmpty() || c.candidates().size() != 1
                        || !c.candidates().getFirst().equals(selected))) return false;
        return adjudication.supportCodes().stream().allMatch(code -> selected.evidence().stream()
                .anyMatch(observation -> code.equals(observation.code())
                        && "POSITIVE_EVIDENCE".equals(observation.status())));
    }

    private static boolean substantive(String value) {
        return value != null && value.strip().length() >= 12 && value.length() <= 1024
                && value.chars().noneMatch(Character::isISOControl);
    }

    private String candidateReadGrant(UUID snapshot,String iri) {
        return activeGraph(store.snapshot(snapshot),iri).isPresent()
                ? namespaceGrant(namespace(iri)) : STANDARD_READ;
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
            boolean specialization,String relatedGrant) {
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
                    () -> {
                        security.govern(actor, Operation.DECLARATION,
                                Set.of(namespaceGrant(definition.namespace())), correlation);
                        authorizePropertyTargets(actor, base, definition, correlation);
                        if (relatedGrant != null)
                            security.govern(actor,Operation.READ,Set.of(relatedGrant),correlation);
                    });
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
        if (definition.domain() != null)
            checkClassReference(actor, base, definition.domain(), correlation, view);
        if (definition.range() != null) {
            if (definition.kind() == Kind.OBJECT_PROPERTY)
                checkClassReference(actor, base, definition.range(), correlation, view);
            else {
                security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
                if (!supportedDatatype(definition.range()))
                    throw new IllegalArgumentException("PROPERTY_RANGE_TYPE_MISMATCH");
            }
        }
    }

    private void checkClassReference(ResourceServer.Principal actor, EnterpriseKnowledgeStore.Snapshot base,
            String iri, UUID correlation, org.karabakom.engine.SemanticEngine view) {
        if (activeGraph(base, iri).isPresent())
            security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace(iri))), correlation);
        else security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
        var target = view.concepts().findConcept(iri, ExplorerOptions.defaults()
                .withScope(catalogScope(view, base))).orElseThrow(() ->
                        new IllegalArgumentException("UNKNOWN_PROPERTY_TARGET"));
        if (target.types().stream().map(Node::getURI).noneMatch(type ->
                OWL.Class.getURI().equals(type) || RDFS.Class.getURI().equals(type)))
            throw new IllegalArgumentException("PROPERTY_TARGET_TYPE_MISMATCH");
    }

    private void authorizePropertyTargets(ResourceServer.Principal actor,
            EnterpriseKnowledgeStore.Snapshot base, Definition definition, UUID correlation) {
        if (definition.domain() != null)
            security.govern(actor, Operation.READ, Set.of(propertyTargetGrant(base, definition.domain())), correlation);
        if (definition.range() != null)
            security.govern(actor, Operation.READ, Set.of(definition.kind() == Kind.DATATYPE_PROPERTY
                    ? STANDARD_READ : propertyTargetGrant(base, definition.range())), correlation);
    }

    private static String propertyTargetGrant(EnterpriseKnowledgeStore.Snapshot base, String iri) {
        return activeGraph(base, iri).isPresent() ? namespaceGrant(namespace(iri)) : STANDARD_READ;
    }

    private static boolean supportedDatatype(String iri) {
        if (!iri.startsWith("http://www.w3.org/2001/XMLSchema#")) return false;
        return org.apache.jena.datatypes.TypeMapper.getInstance().getTypeByName(iri) != null
                && Set.of("string", "boolean", "decimal", "integer", "float", "double", "date", "dateTime",
                "dateTimeStamp", "time", "duration", "anyURI", "base64Binary", "hexBinary", "long", "int",
                "short", "byte", "nonNegativeInteger", "positiveInteger", "nonPositiveInteger",
                "negativeInteger", "unsignedLong", "unsignedInt", "unsignedShort", "unsignedByte")
                .contains(iri.substring("http://www.w3.org/2001/XMLSchema#".length()));
    }

    private static List<Relationship> edges(Definition definition) {
        var result = new ArrayList<Relationship>(definition.relationships());
        if (definition.relation() != null) result.add(new Relationship(definition.relation(), definition.target()));
        return result;
    }

    static org.apache.jena.rdf.model.Model model(Definition definition) {
        var model = ModelFactory.createDefaultModel();
        var subject = model.createResource(definition.iri());
        subject.addProperty(RDF.type, model.createResource(switch (definition.kind()) {
            case OWL_CLASS -> OWL.Class.getURI();
            case SKOS_CONCEPT -> "http://www.w3.org/2004/02/skos/core#Concept";
            case CAPABILITY -> CAPABILITY;
            case DATATYPE_PROPERTY -> OWL.DatatypeProperty.getURI();
            case OBJECT_PROPERTY -> OWL.ObjectProperty.getURI();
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
        if (definition.domain() != null) subject.addProperty(RDFS.domain, model.createResource(definition.domain()));
        if (definition.range() != null) subject.addProperty(RDFS.range, model.createResource(definition.range()));
        return model;
    }

    /** Publish a compatible immutable successor while preserving the canonical IRI. */
    public EnterpriseKnowledgeStore.Commit revise(ResourceServer.Principal actor, UUID expected,
            String predecessor, Definition definition, UUID correlation) {
        return revise(actor,expected,predecessor,definition,correlation,() -> {});
    }

    EnterpriseKnowledgeStore.Commit revise(ResourceServer.Principal actor, UUID expected,
            String predecessor, Definition definition, UUID correlation, Runnable impactGuard) {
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
                        case DATATYPE_PROPERTY -> OWL.DatatypeProperty.getURI();
                        case OBJECT_PROPERTY -> OWL.ObjectProperty.getURI();
                        case STANDARD_TERM -> throw new IllegalArgumentException("READ_ONLY_STANDARD_TERM");
                    }))) throw new IllegalArgumentException("INCOMPATIBLE_REVISION_KIND");
            for (String predicate : List.of(RDFS.subClassOf.getURI(), RDFS.domain.getURI(),
                    RDFS.range.getURI(), "http://www.w3.org/2004/02/skos/core#broader")) {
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
                        () -> {
                            security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation);
                            authorizePropertyTargets(actor, base, definition, correlation);
                        });
            String successor = graph(definition.iri()) + "-r-" + UUID.randomUUID();
            return store.revise(expected, predecessor, successor, proposed,
                    () -> {
                        impactGuard.run();
                        security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation);
                        authorizePropertyTargets(actor, base, definition, correlation);
                    });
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

    /** Approvals needs only the canonical kind and exact active revision. Avoid
     * materializing the full knowledge view for every capability on a changed head. */
    boolean activeCapability(ResourceServer.Principal actor, UUID edition, String iri, String expectedGraph,
            UUID correlation, ProviderReadBudget budget) {
        if (budget == null || !(store instanceof Tdb2KnowledgeStore bounded))
            return find(actor,edition,iri,correlation)
                    .filter(entry -> entry.kind() == Kind.CAPABILITY && entry.graph().equals(expectedGraph)).isPresent();
        security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace(iri))), correlation);
        budget.examine();
        if (activeGraph(store.snapshot(edition),iri).filter(expectedGraph::equals).isEmpty()) return false;
        budget.checkpoint();
        var result = bounded.enterpriseConcept(iri,expectedGraph,edition,
                java.time.Duration.ofNanos(Math.max(0,budget.deadline()-System.nanoTime())));
        budget.checkpoint();
        return result.concepts().stream().anyMatch(c -> c.iri().equals(iri) && c.types().contains("CAPABILITY")
                && !c.types().contains("OWL_CLASS") && !c.types().contains("SKOS_CONCEPT"));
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
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.DatatypeProperty.getURI()::equals))
            return Kind.DATATYPE_PROPERTY;
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.ObjectProperty.getURI()::equals))
            return Kind.OBJECT_PROPERTY;
        throw new IllegalStateException("INVALID_CATALOG_DEFINITION");
    }

    private static Kind standardKind(ConceptDescriptor description) {
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.Class.getURI()::equals)) return Kind.OWL_CLASS;
        if (description.types().stream().map(Node::getURI).anyMatch(
                "http://www.w3.org/2004/02/skos/core#Concept"::equals)) return Kind.SKOS_CONCEPT;
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.DatatypeProperty.getURI()::equals))
            return Kind.DATATYPE_PROPERTY;
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.ObjectProperty.getURI()::equals))
            return Kind.OBJECT_PROPERTY;
        return Kind.STANDARD_TERM;
    }

    static String namespace(String iri) {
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
