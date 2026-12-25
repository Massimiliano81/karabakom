// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.karabakom.engine.matching.DeterministicMatching;
import org.karabakom.engine.matching.MatchingInput;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.apache.jena.rdf.model.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.karabakom.integration.*;
import org.karabakom.persistence.*;
import org.karabakom.registration.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** Coordinates explicit machine-operator review of immutable admitted descriptions. Each
 * request reconstructs the effect from retained bytes and a selected head. The digest
 * binds approvals to that effect and to restart-activated administrative policy. The store
 * checks the head and preceding decision again under its writer. Only additive publication
 * is supported. Provider declarations cannot establish governance jurisdiction. */
public final class SemanticRegistry implements RegistrationService.Management, EffectiveMappingReviews, EffectiveAuthority {
    private static final com.google.gson.Gson REVIEW_JSON = new com.google.gson.Gson();
    private static final String GOVERNANCE = "https://karabakom.org/karabakom/ontology/governance/";
    private static final Set<String> DECLARATION_TERMS = Set.of("GovernancePolicy","GovernanceDeclaration",
            "ResponsibilityAssignment","AuthorityAssertion","AccessRequirement","UsageConstraint",
            "ClassificationAssignment","FreshnessRequirement","EvidenceReference");
    private static final Set<String> DECLARATION_FIELDS = Set.of("aboutResource","aboutRevision","policyRevision",
            "actor","issuer","scope","responsibilityRole","authorityRole","securityScheme","requiredPermission",
            "consumerCategory","purpose","organization","classificationScheme","classification","representation",
            "declaredAt","validFrom","validUntil","maximumAgeSeconds","evidence","observedAt","sourceRevision","sha256","mediaType");
    private final ResourceServer security;
    private volatile SemanticJobs assistance;

    /** Install a bounded Strategy B worker for this installation. The owner must close
     * the returned handle before closing persistence. The authority check must support both
     * the review snapshot and the journal writer without promoting a read to a write. */
    public synchronized AutoCloseable bindAssistance(SemanticClassification.Policy policy,
            SemanticClassification.Provider target, SemanticClassification.Inference inference,
            java.util.function.Supplier<Optional<SemanticClassification.Provider>> current,
            int capacity, long usageRevision, Runnable writerCheck) {
        if (usageRevision < 1 || policy.adaptive() || policy.passes() != 1 || capacity < 1 || capacity > 64)
            throw new IllegalArgumentException();
        var jobs = new SemanticJobs(policy,target,inference,current,capacity,usageRevision,writerCheck);
        isolatedAssistance(jobs);
        return () -> {
            synchronized (this) { if (assistance == jobs) assistance = null; }
            jobs.close();
        };
    }

    /** Isolated installation hook. Public factories deliberately have no live inference binding. */
    synchronized void isolatedAssistance(SemanticJobs jobs) {
        if (assistance != null) throw new IllegalStateException();
        jobs.watch(() -> store.currentHead(System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(1)));
        assistance = Objects.requireNonNull(jobs);
    }

    private record Completion(UUID revision, List<SemanticClassification.Evidence> answers,
            Map<String,EnglishCatalogAssessment.TechnicalAssessment> original) {}
    private final EnterpriseKnowledgeStore store;
    private final RegistryJournal journal;
    private final RegistrationInbox inbox;
    private final Map<String,String> owners;
    private final SubmissionPolicy grammar = new SubmissionPolicy();
    private final String policy;
    private final MappingReviews reviews;
    private final EnterpriseSemanticCatalog catalog;
    private final EnglishCatalogAssessment technicalAssessment;
    private final AuthorityAttestations attestations;
    private final java.util.function.Consumer<Model> modelObserver;
    private final Map<UUID,EnterpriseKnowledgeStore.Snapshot> discoverySnapshots =
            Collections.synchronizedMap(new LinkedHashMap<UUID,EnterpriseKnowledgeStore.Snapshot>(256,0.75f,true) {
                @Override protected boolean removeEldestEntry(Map.Entry<UUID,EnterpriseKnowledgeStore.Snapshot> eldest) {
                    return size()>256;
                }
            });

    private EnterpriseKnowledgeStore.Snapshot discoverySnapshot(UUID id) {
        var cached = discoverySnapshots.get(id);
        if (cached != null) return cached;
        var loaded = store.snapshot(id);
        synchronized (discoverySnapshots) {
            return discoverySnapshots.computeIfAbsent(id,ignored -> loaded);
        }
    }

    /** Assemble within the trusted process that owns the open enterprise store. */
    public SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore store, Map<String,String> owners) {
        this(security, store, owners, null);
    }

    /** Assemble application use cases with capabilities supplied by the Persistence owner. */
    public SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore store, RegistrationInbox inbox,
            RegistryJournal journal, ImportStorage imports, PublishedDescription descriptions,
            Map<String,String> owners) {
        this(security,store,inbox,journal,Objects.requireNonNull(imports),
                Objects.requireNonNull(descriptions),owners,null);
    }

    /** Wire the current Persistence owner into explicit Registry capabilities at the listener boundary. */
    public static SemanticRegistry fromStorage(ResourceServer security, EnterpriseKnowledgeStore store,
            Map<String,String> owners) {
        return new SemanticRegistry(security,store,(RegistrationInbox)store,(RegistryJournal)store,
                (ImportStorage)store,(PublishedDescription)store,owners);
    }

    // Per-instance test observation of request-local model creation.
    SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore store, Map<String,String> owners,
            java.util.function.Consumer<Model> modelObserver) {
        this(security,store,(RegistrationInbox)store,(RegistryJournal)store,null,null,owners,modelObserver);
    }

    private SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore store, RegistrationInbox inbox,
            RegistryJournal journal, ImportStorage imports, PublishedDescription descriptions,
            Map<String,String> owners, java.util.function.Consumer<Model> modelObserver) {
        this.security = security;
        this.store = store;
        this.journal = Objects.requireNonNull(journal);
        this.inbox = Objects.requireNonNull(inbox);
        this.owners = Map.copyOf(owners);
        this.policy = RegistrationService.installationPolicyIdentity(security, owners, store.validationOptions());
        this.attestations=new AuthorityAttestations(store,journal,inbox,security,this.owners,policy,grammar);
        this.reviews = new MappingReviews(security,store,journal,inbox,descriptions,this.owners,policy,grammar);
        this.technicalAssessment = imports == null ? new EnglishCatalogAssessment()
                : new EnglishCatalogAssessment(imports);
        this.catalog = new EnterpriseSemanticCatalog(store, security, technicalAssessment);
        this.modelObserver = modelObserver;
    }

    /** Access the governed provider-independent catalog on this registry owner. */
    public EnterpriseSemanticCatalog catalog() { return catalog; }

    private String qualificationPolicy(RegistrationInbox.Envelope admitted) {
        return RegistrationService.publicationPolicyIdentity(security, owners, admitted.client(), store.validationOptions());
    }

    private boolean currentPolicy(RegistrationInbox.Envelope admitted, String retained) {
        // Historical global digests remain valid only while that complete policy is unchanged.
        return retained.equals(qualificationPolicy(admitted)) || retained.equals(policy);
    }

    /** Resolve a candidate generated owner through an exact source assignment. The
     * URI pattern alone is not publication provenance; authorization also requires
     * a subject in trusted compiler evidence or the published source index. */
    public static String ownerOf(Map<String,String> assignments, String resource) {
        return ownerOf(assignments, resource, null);
    }

    /** Resolve an exact or generated owner with the Providers work allowance. */
    public static String ownerOf(Map<String,String> assignments, String resource, ProviderReadBudget budget) {
        if (budget != null) budget.examine();
        String exact = assignments.get(resource);
        if (exact != null) return exact;
        // Check the longest generated source prefix first, without walking unrelated assignments.
        for (int separator = resource.lastIndexOf(":published:"); separator >= 0;
                separator = resource.lastIndexOf(":published:",separator - 1)) {
            if (budget != null) budget.examine();
            String owner = assignments.get(resource.substring(0,separator));
            if (owner != null) return owner;
        }
        return null;
    }

    private void requirePublicationOwnership(RegistrationInbox.Envelope admitted, Model assertions) {
        for (var subject : assertions.listSubjects().toList())
            if (subject.getURI() == null || !admitted.provider().equals(ownerOf(owners, subject.getURI())))
                throw new SecurityException("RESOURCE_DENIED");
    }

    private Map<String,String> generatedSources(RegistrationInbox.Envelope admitted, Model assertions) {
        return generatedSources(admitted, assertions, false);
    }

    private Map<String,String> generatedSources(RegistrationInbox.Envelope admitted, Model assertions,
            boolean includeNativeMembers) {
        if (admitted.origin().equals("NATIVE")) {
            var originals = registrationResources(admitted);
            var generated = new HashMap<String,String>();
            for (var subject : assertions.listSubjects().toList()) {
                var iri = subject.getURI();
                var original = nativeReferenceSource(iri, includeNativeMembers);
                if (original != null && originals.contains(original) && admitted.provider().equals(owners.get(original)))
                    generated.put(iri,original);
            }
            return Map.copyOf(generated);
        }
        var source = inbox.requireTechnical(admitted.id()).registration().resource();
        if (!admitted.provider().equals(owners.get(source))) throw new SecurityException("RESOURCE_DENIED");
        var generated = new HashMap<String,String>();
        for (var subject : assertions.listSubjects().toList()) {
            var iri = subject.getURI();
            if (iri != null && iri.startsWith(source + ":published:")
                    && admitted.provider().equals(ownerOf(owners, iri))) generated.put(iri, source);
        }
        return Map.copyOf(generated);
    }

    static String nativeReferenceSource(String iri, boolean includeNativeMembers) {
        if (iri == null) return null;
        String marker = ":published:meaning";
        int suffix = iri.lastIndexOf(marker);
        if (suffix < 0) return null;
        String member = iri.substring(suffix + marker.length());
        return member.isEmpty() || includeNativeMembers && member.matches(":[0-9a-f]{64}")
                ? iri.substring(0, suffix) : null;
    }

    @Override public Set<String> publishedGeneratedResources(Set<String> sources, UUID snapshot, long deadline) {
        var resources = new HashSet<String>();
        for (var group : candidatePublicationResources(sources,null,null,snapshot,deadline)) {
            resources.addAll(group);
            if (resources.size() > 256) throw new IllegalStateException("DISCOVERY_LIMIT");
        }
        return Set.copyOf(resources);
    }

    @Override public List<Set<String>> candidatePublicationResources(Set<String> sources,String capability,
            String exactResource,UUID snapshot,long deadline) {
        return candidatePublicationGroups(sources,capability,exactResource,snapshot,deadline).stream()
                .map(EffectiveMappingReviews.PublicationGroup::resources).toList();
    }

    private record IndexedPublication(UUID registration,Set<String> offerings,Set<String> resources,Set<String> references,
            boolean relevant) {}

    private static Set<String> dependencyClosure(Set<String> initial,Set<String> references,
            Map<String,List<IndexedPublication>> indexed,long deadline) {
        var resources = new HashSet<String>(initial);
        var pending = new ArrayDeque<String>(references);
        var visited = Collections.newSetFromMap(new IdentityHashMap<IndexedPublication,Boolean>());
        while (!pending.isEmpty()) {
            if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            for (var dependency : indexed.getOrDefault(pending.removeFirst(),List.of()))
                if (visited.add(dependency)) {
                    resources.addAll(dependency.resources());
                    pending.addAll(dependency.references());
                }
        }
        return Set.copyOf(resources);
    }

    @Override public List<EffectiveMappingReviews.PublicationGroup> candidatePublicationGroups(Set<String> sources,
            String capability,String exactResource,UUID snapshot,long deadline) {
        return candidatePublicationGroups(sources, capability, exactResource, snapshot, deadline, false);
    }

    @Override public List<EffectiveMappingReviews.PublicationGroup> candidatePublicationGroups(Set<String> sources,
            String capability, String exactResource, UUID snapshot, long deadline, boolean includeNativeMembers) {
        if (sources.isEmpty()) return List.of();
        var indexed = new ArrayList<IndexedPublication>();
        var nativeSources = new HashMap<UUID,Set<String>>();
        for (var source : sources)
            journal.nativeOfferingRegistration(source).ifPresent(id ->
                    inbox.envelope(id).filter(envelope -> envelope.origin().equals("NATIVE"))
                            .ifPresent(envelope -> nativeSources.computeIfAbsent(id,
                                    ignored -> new HashSet<>()).add(source)));
        java.util.function.Consumer<UUID> index = id -> {
            if (System.nanoTime() >= deadline)
                throw new IllegalStateException("DISCOVERY_TIMEOUT");
            var admitted = inbox.envelope(id).orElseThrow();
            String source;
            try { source = nativeSources.containsKey(id) ? nativeSources.get(id).stream().sorted().findFirst().orElseThrow()
                    : inbox.requireTechnical(id).registration().resource(); }
            catch (IllegalArgumentException | IllegalStateException stale) {
                if (Set.of("INVALID_TECHNICAL_REGISTRATION", "STALE_IMPORT_CONTEXT")
                        .contains(stale.getMessage())) return;
                throw stale;
            }
            if (!sources.contains(source) || !admitted.provider().equals(owners.get(source))) return;
            var q = journal.qualification(id).filter(value -> value.state().equals("PENDING_CONFIRMATION")
                    && value.packetDigest().equals(admitted.digest()));
            if (q.isEmpty() || journal.confirmation(id).filter(value -> value.qualification().equals(q.get().id())).isEmpty())
                return;
            var retained = new com.google.gson.Gson().fromJson(q.get().evidence(), QualificationEvidence.class);
            if (retained == null || retained.publication() == null || retained.publication().triples() == null
                    || !retained.publication().digest().equals(digest(retained.publication().triples()
                            .getBytes(StandardCharsets.UTF_8)))) return;
            var model = ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(model, new java.io.ByteArrayInputStream(
                        retained.publication().triples().getBytes(StandardCharsets.UTF_8)),
                        org.apache.jena.riot.Lang.NTRIPLES);
                boolean relevant = capability == null || model.contains(null,model.getProperty(
                        "https://karabakom.org/karabakom/ontology/capability/realizesCapability"),
                        model.getResource(capability));
                // This is a trusted candidate superset. Current active membership and
                // exact publication pins are checked by Discovery before disclosure.
                var group = new HashSet<>(generatedSources(admitted, model, includeNativeMembers).keySet());
                if (group.isEmpty()) return;
                if (admitted.origin().equals("NATIVE"))
                    for (var offering : nativeSources.getOrDefault(id,Set.of()))
                        if (admitted.provider().equals(owners.get(offering))) group.add(offering);
                var realization = model.getProperty(
                        "https://karabakom.org/karabakom/ontology/capability/realizesCapability");
                var offerings = new HashSet<String>();
                for (var offering : model.listSubjectsWithProperty(realization).toList())
                    if (group.contains(offering.getURI())) offerings.add(offering.getURI());
                var references = new HashSet<String>();
                for (var statement : model.listStatements().toList())
                    if (statement.getSubject().isURIResource()
                            && group.contains(statement.getSubject().getURI())
                            && statement.getObject().isURIResource()
                            && !group.contains(statement.getObject().asResource().getURI()))
                        references.add(statement.getObject().asResource().getURI());
                indexed.add(new IndexedPublication(id,Set.copyOf(offerings),Set.copyOf(group),
                        Set.copyOf(references),relevant));
            } finally { model.close(); }
        };
        journal.visitPublishedTechnicalRegistrations(sources,deadline,index);
        nativeSources.keySet().forEach(index);
        if (!store.currentHead(deadline).equals(snapshot)) throw new IllegalStateException("STALE_SNAPSHOT");
        var byResource = new HashMap<String,List<IndexedPublication>>();
        for (var publication : indexed)
            for (var resource : publication.resources())
                byResource.computeIfAbsent(resource,ignored -> new ArrayList<>()).add(publication);
        var groups = new ArrayList<EffectiveMappingReviews.PublicationGroup>();
        if (exactResource == null || sources.contains(exactResource)) {
            var pins = exactResource == null ? sources : Set.of(exactResource);
            if (!(store instanceof org.karabakom.persistence.PublishedMembership membership))
                throw new IllegalStateException("DISCOVERY_UNAVAILABLE");
            var facts = membership.publishedFacts(pins);
            if (!snapshot.equals(facts.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
            var references = new HashSet<String>();
            for (var values : facts.subjects().values())
                for (var targets : values.values())
                    for (var target : targets)
                        if (!pins.contains(target) && byResource.containsKey(target)) references.add(target);
            if (!references.isEmpty()) groups.add(new EffectiveMappingReviews.PublicationGroup(Set.of(),
                    dependencyClosure(Set.of(),references,byResource,deadline)));
        }
        for (var publication : indexed)
            if (publication.relevant() && (exactResource == null || publication.resources().contains(exactResource)))
                groups.add(new EffectiveMappingReviews.PublicationGroup(publication.offerings(),
                        dependencyClosure(publication.resources(),publication.references(),byResource,deadline),
                        publication.offerings().stream().collect(java.util.stream.Collectors.toMap(
                                java.util.function.Function.identity(),ignored -> publication.registration()))));
        return List.copyOf(groups);
    }

    private record AssociationTarget(String category, List<String> selector, String canonical, String edition,
            SemanticClassification.Evidence assistance, RegistryJournal.Correction manual) {
        AssociationTarget(String category, List<String> selector, String canonical, String edition,
                SemanticClassification.Evidence assistance) {
            this(category,selector,canonical,edition,assistance,null);
        }
        AssociationTarget(String category, List<String> selector, String canonical, String edition) {
            this(category,selector,canonical,edition,null);
        }
        AssociationTarget { selector = List.copyOf(selector); }
    }

    private record TechnicalPin(String binding, String revision, String documentDigest) {}

    /** One exact association basis. The evaluation head is historical evidence; current
     * validity is assessed separately against live authority and vocabulary. */
    private record AssociationIdentity(int version, String provider, String packetDigest, String composition,
            String policy, String matchingPolicy, UUID evaluatedHead, List<String> scope,
            List<TechnicalPin> contracts, List<AssociationTarget> targets, String authorityPin) {
        AssociationIdentity {
            scope = List.copyOf(scope);
            contracts = List.copyOf(contracts);
            targets = List.copyOf(targets);
        }
    }

    private record CompiledPublication(String digest, String triples) {}

    private record QualificationEvidence(AssociationIdentity identity, String digest,
            Map<String,EnglishCatalogAssessment.TechnicalAssessment> assessments, CompiledPublication publication) {
        QualificationEvidence { assessments = Map.copyOf(assessments); }
    }

    private record NativePublication(Model assertions, Map<String,Model> definitions)
            implements AutoCloseable {
        @Override public void close() {
            definitions.values().forEach(Model::close);
            assertions.close();
        }
    }

    /** One internal compiler for qualified technical origins and their governed semantic effect. */
    private final class SemanticPublicationCompiler {
        /** Convert the retained provider assertion into its confirmed canonical publication form.
         * The unmodified submitted bytes remain in the private inbox. */
        private NativePublication nativePublication(RegistrationInbox.Packet packet, QualificationEvidence qualified, boolean scoped) {
            var assertions = ModelFactory.createDefaultModel();
            var definitions = new TreeMap<String,Model>();
            try {
                grammar.parse(Base64.getDecoder().decode(packet.payloadBase64()), assertions);
                if (containsGovernance(assertions))
                    throw new IllegalStateException("UNTRUSTED_GOVERNANCE_ASSERTION");
                var published = ModelFactory.createDefaultModel();
                if (scoped) {
                    var selectedBindings = qualified.identity().contracts().stream().map(TechnicalPin::binding).toList();
                    try {
                        OfferingFingerprint.nativeClosure(assertions,selectedBindings,published::add);
                        String ns = "https://karabakom.org/karabakom/ontology/";
                        var uses = published.getProperty(ns + "interface/usesOperation");
                        var operations = published.listObjectsOfProperty(uses).toSet();
                        var roles = published.listObjectsOfProperty(published.getProperty(ns + "capability/providerDeclaration")).toSet();
                        if (published.listSubjectsWithProperty(uses).toList().stream().anyMatch(b ->
                                !selectedBindings.contains(b.getURI()))
                                || !operations.containsAll(published.listObjectsOfProperty(
                                        published.getProperty(ns + "interface/hasOperation")).toSet())
                                || !roles.containsAll(published.listObjectsOfProperty(
                                        published.getProperty(ns + "asset/hasProviderRole")).toSet()))
                            throw new IllegalStateException("INSEPARABLE_BINDING");
                    } catch (RuntimeException failure) {
                        published.close();
                        throw failure;
                    }
                } else published.add(assertions);
                assertions.close();
                assertions = published;
                String root = "https://karabakom.org/karabakom/ontology/";
                var realization = assertions.getProperty(root + "capability/realizesCapability");
                var offeringTargets = new TreeMap<String,AssociationTarget>();
                var localConcepts = new TreeSet<String>();
                for (var target : qualified.identity().targets()) {
                    if (!target.category().equals("CAPABILITY")) continue;
                    if (target.selector().size() != 2 || !target.selector().getFirst().equals("operations"))
                        throw new IllegalStateException("INVALID_ASSOCIATION");
                    var binding = assertions.getResource(target.selector().get(1));
                    var offering = nativeResource(binding, root + "interface/exposesOfferingRevision");
                    var existingTarget=offeringTargets.putIfAbsent(offering.getURI(),target);
                    if (existingTarget!=null) {
                        if (!existingTarget.canonical().equals(target.canonical())
                                || !existingTarget.edition().equals(target.edition()))
                            throw new IllegalStateException("AMBIGUOUS_CANONICAL_ASSOCIATION");
                        continue;
                    }
                    var local = nativeResource(offering, realization.getURI());
                    localConcepts.add(local.getURI());
                    assertions.remove(offering, realization, local);
                    assertions.add(offering, realization, assertions.getResource(target.canonical()));
                    semanticReference(assertions, offering, assertions.createResource(
                            offering.getURI() + ":published:meaning"), target, "CAPABILITY");
                }
                if (offeringTargets.isEmpty()) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                for (String local : localConcepts) {
                    var subject = assertions.getResource(local);
                    if (!subject.hasProperty(org.apache.jena.vocabulary.RDF.type,
                            assertions.getResource(root + "capability/Capability")))
                        throw new IllegalStateException("INVALID_LOCAL_CAPABILITY");
                    assertions.removeAll(subject, null, null);
                    if (assertions.contains(null, null, subject))
                        throw new IllegalStateException("UNRESOLVED_LOCAL_CAPABILITY");
                }
                for (var target : qualified.identity().targets()) {
                    if (target.category().equals("CAPABILITY")) continue;
                    if (target.selector().size() < 5 || !target.selector().getFirst().equals("operations"))
                        throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
                    var binding = assertions.getResource(target.selector().get(1));
                    var owner = nativeAssociationOwner(assertions, binding, target.selector());
                    semanticReference(assertions, owner, assertions.createResource(
                            owner.getURI() + ":published:meaning" + (target.selector().size() > 5
                                    ? ":" + digest(String.join("\u0000", target.selector()).getBytes(StandardCharsets.UTF_8)) : "")), target,
                            semanticKind(target));
                }
                for (var subject : assertions.listSubjects().toList()) {
                    String iri = subject.getURI();
                    var definition = ModelFactory.createDefaultModel();
                    definition.add(subject.listProperties());
                    definitions.put(graphFor(iri), definition);
                }
                return new NativePublication(assertions, Map.copyOf(definitions));
            } catch (RuntimeException failure) {
                definitions.values().forEach(Model::close);
                assertions.close();
                throw failure;
            }
        }

        private NativePublication compile(RegistrationInbox.Envelope admitted, QualificationEvidence qualified) {
            return compile(admitted,qualified,null);
        }

        private NativePublication compile(RegistrationInbox.Envelope admitted, QualificationEvidence qualified,
                String localRevision) {
            if (admitted.origin().equals("NATIVE"))
                return nativePublication(inbox.pending(admitted.id()).orElseThrow().packet(), qualified, localRevision != null);
            if (!Set.of("OPENAPI", "MCP", "A2A").contains(admitted.origin()))
                throw new IllegalStateException("UNSUPPORTED_ORIGIN");
            var source = inbox.requireTechnical(admitted.id()).registration();
            var assertions = ModelFactory.createDefaultModel();
            var definitions = new TreeMap<String,Model>();
            try {
                String root = "https://karabakom.org/karabakom/ontology/";
                String base = source.resource() + ":published:";
                for (var pin : qualified.identity().contracts()) {
                    var contract = qualified.assessments().get(pin.binding()).contract();
                    for (var operation : contract.operations()) {
                        var capability = association(qualified, "CAPABILITY", List.of("operations", operation.identity()));
                        String stable = base + digest(operation.identity().getBytes(StandardCharsets.UTF_8)).substring(0, 24);
                        // The original digest alone cannot distinguish revision-bound supplements.
                        // The normalized document includes their digests and the resulting structure.
                        String revision = stable + ":revision:" + digest(((localRevision == null
                                ? contract.documentDigest() + "\n" + contract.technical().contractJson() : localRevision) + "\n"
                                + new com.google.gson.Gson().toJson(qualified.identity().targets().stream()
                                        .map(t -> new AssociationTarget(t.category(),t.selector(),t.canonical(),t.edition()))
                                        .toList()))
                                .getBytes(StandardCharsets.UTF_8));
                        String version = contract.revision() + "+sha256." + revision.substring(revision.lastIndexOf(':') + 1);
                        var asset = assertions.createResource(stable + ":asset");
                        var assetRevision = assertions.createResource(revision + ":asset");
                        var role = assertions.createResource(revision + ":role");
                        var offering = assertions.createResource(stable + ":offering");
                        var offeringRevision = assertions.createResource(revision + ":offering");
                        var semanticContract = assertions.createResource(stable + ":contract");
                        var contractRevision = assertions.createResource(revision + ":contract");
                        var iface = assertions.createResource(stable + ":interface");
                        var ifaceRevision = assertions.createResource(revision + ":interface");
                        var spec = assertions.createResource(stable + ":specification");
                        var specRevision = assertions.createResource(revision + ":specification");
                        var binding = assertions.createResource(stable + ":binding");
                        var bindingRevision = assertions.createResource(revision + ":binding");
                        var entry = assertions.createResource(revision + ":operation");
                        var endpoint = assertions.createResource(revision + ":endpoint");
                        revision(assertions, asset, assetRevision, root + "asset/DigitalAsset", version);
                        revision(assertions, offering, offeringRevision, root + "capability/CapabilityOffering", version);
                        revision(assertions, semanticContract, contractRevision, root + "capability/CapabilityContract", version);
                        revision(assertions, iface, ifaceRevision, root + "interface/TechnicalInterface", version);
                        revision(assertions, spec, specRevision, root + "interface/InterfaceSpecification", version);
                        revision(assertions, binding, bindingRevision, root + "interface/ProtocolBinding", version);
                        type(assertions, role, root + "asset/ProviderRole");
                        link(assertions, assetRevision, root + "asset/hasProviderRole", role);
                        link(assertions, offeringRevision, root + "capability/providerDeclaration", role);
                        link(assertions, offeringRevision, root + "capability/realizesCapability",
                                assertions.createResource(capability.canonical()));
                        semanticReference(assertions, offeringRevision,
                                assertions.createResource(revision + ":capability-meaning"), capability,
                                "CAPABILITY");
                        link(assertions, offeringRevision, root + "capability/commitsToContractRevision", contractRevision);
                        link(assertions, contractRevision, root + "capability/hasOperationKind",
                                assertions.createResource(root + "capability/UNKNOWN"));
                        type(assertions, entry, root + "interface/InterfaceOperation");
                        type(assertions, endpoint, root + "interface/Endpoint");
                        link(assertions, ifaceRevision, root + "interface/hasOperation", entry);
                        link(assertions, entry, root + "interface/usesEndpoint", endpoint);
                        link(assertions, entry, root + "interface/specifiedBy", specRevision);
                        link(assertions, entry, root + "interface/protocol", assertions.createResource(root
                                + "interface/" + (admitted.origin().equals("OPENAPI") ? "REST" : admitted.origin())));
                        literal(assertions, entry, root + "interface/operationIdentifier", operation.identity());
                        var normalizedDocument = JsonParser.parseString(contract.technical().contractJson()).getAsJsonObject();
                        var normalized = normalizedDocument.getAsJsonObject("operations")
                                .getAsJsonObject(operation.identity());
                        String serverUrl;
                        String scheme;
                        String protocolVersion = contract.source().format().version();
                        if (admitted.origin().equals("OPENAPI")) {
                            String method = operation.attributes().get("method");
                            String path = operation.attributes().get("path");
                            if (method == null || path == null)
                                throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
                            literal(assertions, entry, root + "interface/httpMethod", method.toUpperCase(Locale.ROOT));
                            literal(assertions, entry, root + "interface/routeTemplate", path);
                            var servers = normalized.getAsJsonArray("servers");
                            if (servers == null || servers.size() != 1 || !servers.get(0).getAsJsonObject().has("url"))
                                throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
                            serverUrl = servers.get(0).getAsJsonObject().get("url").getAsString();
                            scheme = java.net.URI.create(serverUrl).getScheme();
                        } else if (admitted.origin().equals("MCP")) {
                            serverUrl = contract.source().configuration();
                            var endpointUri = java.net.URI.create(serverUrl);
                            org.karabakom.integration.AcquisitionGrant.requireEndpoint(endpointUri);
                            scheme = endpointUri.getScheme();
                        } else {
                            var interfaces = normalizedDocument.getAsJsonArray("supportedInterfaces");
                            if (interfaces == null || interfaces.isEmpty())
                                throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
                            var selected = interfaces.get(0).getAsJsonObject();
                            serverUrl = selected.get("url").getAsString();
                            scheme = selected.get("protocolBinding").getAsString();
                            protocolVersion = selected.get("protocolVersion").getAsString();
                            literal(assertions, entry, root + "interface/advertisedSkill",
                                    operation.attributes().get("advertisedSkillId"));
                            var securityEvidence = new com.google.gson.JsonObject();
                            if (normalizedDocument.has("securitySchemes"))
                                securityEvidence.add("securitySchemes",
                                        normalizedDocument.get("securitySchemes").deepCopy());
                            if (normalized.has("securityRequirements"))
                                securityEvidence.add("securityRequirements",
                                        normalized.get("securityRequirements").deepCopy());
                            else if (normalizedDocument.has("securityRequirements"))
                                securityEvidence.add("securityRequirements",
                                        normalizedDocument.get("securityRequirements").deepCopy());
                            if (!securityEvidence.isEmpty())
                                literal(assertions, entry, root + "interface/securityMetadata",
                                        securityEvidence.toString());
                            for (var mode : normalized.getAsJsonArray("effectiveInputModes"))
                                literal(assertions, entry, root + "interface/inputMediaType", mode.getAsString());
                            for (var mode : normalized.getAsJsonArray("effectiveOutputModes"))
                                literal(assertions, entry, root + "interface/outputMediaType", mode.getAsString());
                        }
                        if (scheme == null || serverUrl == null || !serverUrl.startsWith("https://"))
                            throw new IllegalStateException("INVALID_TECHNICAL_REFERENCE");
                        literal(assertions, entry, root + "interface/protocolVersion", protocolVersion);
                        uri(assertions, endpoint, root + "interface/accessLocation", serverUrl);
                        literal(assertions, endpoint, root + "interface/transport", scheme.toUpperCase(Locale.ROOT));
                        uri(assertions, specRevision, root + "interface/artifactLocation",
                                "urn:karabakom:source:" + source.source() + ":sha256:" + contract.documentDigest());
                        literal(assertions, specRevision, root + "interface/artifactKind", admitted.origin());
                        literal(assertions, specRevision, root + "interface/dialectVersion", contract.source().format().version());
                        literal(assertions, specRevision, root + "interface/artifactDigest", contract.documentDigest());
                        link(assertions, bindingRevision, root + "interface/usesOperation", entry);
                        link(assertions, bindingRevision, root + "interface/implementsContractRevision", contractRevision);
                        link(assertions, bindingRevision, root + "interface/exposesOfferingRevision", offeringRevision);
                        link(assertions, bindingRevision, root + "interface/interactionMode",
                                assertions.createResource(root + "interface/"
                                        + (admitted.origin().equals("A2A") ? "TASK" : "REQUEST_RESPONSE")));
                        int slotIndex = 0;
                        for (var direction : List.of(operation.input(), operation.output()))
                            for (var position : direction.positions()) {
                                String category = position.direction() == NormalizedTechnicalContract.Direction.OUTPUT
                                        ? "OUTPUT" : position.selectorPath().contains("properties")
                                        || position.selectorPath().contains("parameters") ? "PARAMETER" : "INPUT";
                                var meaning = association(qualified, category, position.selectorPath());
                                String member = revision + ":slot:" + slotIndex++;
                                var slot = assertions.createResource(member);
                                var field = assertions.createResource(member + ":field");
                                type(assertions, slot, root + "capability/ContractParameter");
                                type(assertions, field, root + "interface/ParameterCorrespondence");
                                link(assertions, contractRevision, root + "capability/hasParameter", slot);
                                link(assertions, bindingRevision, root + "interface/hasCorrespondence", field);
                                link(assertions, field, root + "interface/contractSlot", slot);
                                boolean output = position.direction() == NormalizedTechnicalContract.Direction.OUTPUT;
                                link(assertions, slot, root + "capability/direction",
                                        assertions.createResource(root + "capability/" + (output ? "OUTPUT" : "INPUT")));
                                slot.addLiteral(org.apache.jena.vocabulary.RDFS.label, position.identity());
                                slot.addLiteral(assertions.createProperty(root + "capability/minimumCardinality"),
                                        assertions.createTypedLiteral(position.required() ? "1" : "0",
                                                org.apache.jena.datatypes.xsd.XSDDatatype.XSDinteger));
                                String maximum = position.cardinality();
                                if (maximum != null && maximum.matches("[01]\\.\\.[0-9]+"))
                                    slot.addLiteral(assertions.createProperty(root + "capability/maximumCardinality"),
                                            assertions.createTypedLiteral(maximum.substring(3),
                                                    org.apache.jena.datatypes.xsd.XSDDatatype.XSDinteger));
                                String kind = semanticKind(meaning);
                                semanticReference(assertions, slot, assertions.createResource(member + ":meaning"),
                                        meaning, kind);
                                link(assertions, field, root + "interface/location", assertions.createResource(root
                                        + "interface/" + (output ? "RESULT" : "ARGUMENT")));
                                literal(assertions, field, root + "interface/selectorNotation", "JSON Pointer");
                                literal(assertions, field, root + "interface/selector", jsonPointer(position.selectorPath()));
                                literal(assertions, field, "http://purl.org/dc/terms/source", position.sourceSelector());
                            }
                        if (admitted.origin().equals("A2A")) {
                            var alternatives = normalizedDocument.getAsJsonArray("supportedInterfaces");
                            var seen = new HashSet<String>();
                            for (int index = 0; index < alternatives.size(); index++) {
                                var alternative = alternatives.get(index).getAsJsonObject();
                                String location = alternative.get("url").getAsString();
                                String transport = alternative.get("protocolBinding").getAsString();
                                String alternativeVersion = alternative.get("protocolVersion").getAsString();
                                if (!location.startsWith("https://") || !seen.add(location + "\n" + transport
                                        + "\n" + alternativeVersion))
                                    throw new IllegalStateException("INVALID_TECHNICAL_REFERENCE");
                                if (index == 0) continue;
                                String suffix = ":alternative:" + index;
                                var alternateInterface = assertions.createResource(stable + suffix + ":interface");
                                var alternateRevision = assertions.createResource(revision + suffix + ":interface");
                                var alternateBinding = assertions.createResource(stable + suffix + ":binding");
                                var alternateBindingRevision = assertions.createResource(revision + suffix + ":binding");
                                var alternateOperation = assertions.createResource(revision + suffix + ":operation");
                                var alternateEndpoint = assertions.createResource(revision + suffix + ":endpoint");
                                revision(assertions, alternateInterface, alternateRevision,
                                        root + "interface/TechnicalInterface", version);
                                revision(assertions, alternateBinding, alternateBindingRevision,
                                        root + "interface/ProtocolBinding", version);
                                type(assertions, alternateOperation, root + "interface/InterfaceOperation");
                                type(assertions, alternateEndpoint, root + "interface/Endpoint");
                                link(assertions, alternateRevision, root + "interface/hasOperation", alternateOperation);
                                link(assertions, alternateOperation, root + "interface/usesEndpoint", alternateEndpoint);
                                for (var statement : entry.listProperties().toList())
                                    if (!statement.getPredicate().getURI().endsWith("usesEndpoint")
                                            && !statement.getPredicate().getURI().endsWith("protocolVersion"))
                                        assertions.add(alternateOperation, statement.getPredicate(), statement.getObject());
                                literal(assertions, alternateOperation, root + "interface/protocolVersion", alternativeVersion);
                                uri(assertions, alternateEndpoint, root + "interface/accessLocation", location);
                                literal(assertions, alternateEndpoint, root + "interface/transport", transport);
                                link(assertions, alternateBindingRevision, root + "interface/usesOperation", alternateOperation);
                                link(assertions, alternateBindingRevision, root + "interface/implementsContractRevision", contractRevision);
                                link(assertions, alternateBindingRevision, root + "interface/exposesOfferingRevision", offeringRevision);
                                link(assertions, alternateBindingRevision, root + "interface/interactionMode",
                                        assertions.createResource(root + "interface/TASK"));
                                for (var statement : bindingRevision.listProperties(
                                        assertions.getProperty(root + "interface/hasCorrespondence")).toList()) {
                                    var originalField = statement.getResource();
                                    var alternateField = assertions.createResource(originalField.getURI() + suffix);
                                    type(assertions, alternateField, root + "interface/ParameterCorrespondence");
                                    for (var property : originalField.listProperties().toList())
                                        assertions.add(alternateField, property.getPredicate(), property.getObject());
                                    link(assertions, alternateBindingRevision, root + "interface/hasCorrespondence", alternateField);
                                }
                            }
                        }
                    }
                }
                for (var subject : assertions.listSubjects().toList()) {
                    var definition = ModelFactory.createDefaultModel();
                    definition.add(subject.listProperties());
                    definitions.put(graphFor(subject.getURI()), definition);
                }
                return new NativePublication(assertions, Map.copyOf(definitions));
            } catch (RuntimeException failure) {
                definitions.values().forEach(Model::close);
                assertions.close();
                throw failure;
            }
        }
    }

    /** Resolve a qualified Native schema position to its declared RDF owner.
     * Nested positions must stay within the exact observation container. */
    static Resource nativeAssociationOwner(Model model, Resource binding, List<String> path) {
        String base = "https://karabakom.org/karabakom/ontology/interface/";
        String missing = "INCOMPLETE_TARGET_COVERAGE:" + String.join("/", path);
        if (path.size() < 5 || !path.getFirst().equals("operations")
                || !path.get(1).equals(binding.getURI())
                || !Set.of("inputSchema", "outputSchema").contains(path.get(2))
                || !path.get(3).equals("properties"))
            throw new IllegalStateException(missing);
        var selector = model.getProperty(base + "selector");
        var within = model.getProperty(base + "withinContainer");
        var location = model.getProperty(base + "location");
        var directions = path.get(2).equals("inputSchema")
                ? Set.of("PATH", "QUERY", "ARGUMENT", "MESSAGE_INPUT")
                : Set.of("RESULT", "MESSAGE_OUTPUT");
        java.util.function.Predicate<Resource> inDirection = row -> directions.stream()
                .anyMatch(kind -> row.hasProperty(location, model.getResource(base + kind)));
        var correspondences = binding.listProperties(model.getProperty(base + "hasCorrespondence"))
                .toList().stream().map(Statement::getResource).filter(inDirection).toList();
        var containers = binding.listProperties(model.getProperty(base + "hasContainer"))
                .toList().stream().map(Statement::getResource).filter(inDirection).toList();
        Resource container = null;
        if (path.size() > 5) {
            if (path.size() < 8 || !path.get(5).equals("items") || !path.get(6).equals("properties"))
                throw new IllegalStateException(missing);
            var matches = containers.stream().filter(row -> row.hasProperty(selector, "/" + path.get(4))).toList();
            if (matches.size() != 1) throw new IllegalStateException(missing);
            container = matches.getFirst();
        }
        var parent = container;
        String pointer;
        if (parent == null) pointer = "/" + path.getLast();
        else {
            var relative = new StringBuilder();
            for (int index = 7; index < path.size(); index += 2) {
                if (index > 7 && !path.get(index - 1).equals("properties"))
                    throw new IllegalStateException(missing);
                relative.append('/').append(path.get(index));
            }
            pointer = relative.toString();
        }
        var matches = correspondences.stream().filter(row -> row.hasProperty(selector, pointer)
                && (parent == null ? !row.hasProperty(within) : row.hasProperty(within, parent))).toList();
        if (matches.size() == 1) return parent == null
                ? nativeResource(matches.getFirst(), base + "contractSlot") : matches.getFirst();
        if (!matches.isEmpty()) throw new IllegalStateException(missing);
        if (parent != null) {
            if (path.size() == 8) {
                try {
                    var schema = JsonParser.parseString(nativeLiteral(binding, base
                            + (path.get(2).equals("inputSchema") ? "technicalInputSchema" : "technicalOutputSchema")))
                            .getAsJsonObject();
                    var member = schema.getAsJsonObject("properties").getAsJsonObject(path.get(4))
                            .getAsJsonObject("items").getAsJsonObject("properties").getAsJsonObject(path.get(7));
                    if (member.get("type").getAsString().equals("object")) return parent;
                } catch (RuntimeException ignored) {
                    // A missing or malformed schema cannot establish a structural owner.
                }
            }
            throw new IllegalStateException(missing);
        }
        var groups = containers.stream().filter(row -> row.hasProperty(selector, "/" + path.getLast())).toList();
        if (groups.size() != 1) throw new IllegalStateException(missing);
        return groups.getFirst();
    }

    private Model publicationAssertions(RegistrationInbox.Envelope admitted, QualificationEvidence qualified) {
        var retained = qualified.publication();
        if (retained == null || !retained.digest().equals(digest(retained.triples().getBytes(StandardCharsets.UTF_8))))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var assertions = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(assertions,
                    new java.io.ByteArrayInputStream(retained.triples().getBytes(StandardCharsets.UTF_8)),
                    org.apache.jena.riot.Lang.NTRIPLES);
            if (admitted.origin().equals("NATIVE") && containsGovernance(assertions))
                throw new IllegalStateException("UNTRUSTED_GOVERNANCE_ASSERTION");
            requirePublicationOwnership(admitted, assertions);
            return assertions;
        } catch (RuntimeException failure) {
            assertions.close();
            throw failure;
        }
    }

    private NativePublication publication(RegistrationInbox.Envelope admitted, QualificationEvidence qualified) {
        var assertions = publicationAssertions(admitted, qualified);
        var definitions = new TreeMap<String,Model>();
        try {
            for (var subject : assertions.listSubjects().toList()) {
                var definition = ModelFactory.createDefaultModel();
                definition.add(subject.listProperties());
                definitions.put(graphFor(subject.getURI()), definition);
            }
            return new NativePublication(assertions, Map.copyOf(definitions));
        } catch (RuntimeException failure) {
            definitions.values().forEach(Model::close);
            assertions.close();
            throw failure;
        }
    }

    private static CompiledPublication retainedPublication(Model assertions) {
        var bytes = new java.io.ByteArrayOutputStream();
        org.apache.jena.riot.RDFDataMgr.write(bytes, assertions, org.apache.jena.riot.Lang.NTRIPLES);
        var lines = Arrays.stream(bytes.toString(StandardCharsets.UTF_8).split("\\R"))
                .filter(line -> !line.isBlank()).sorted().toList();
        String triples = String.join("\n", lines) + "\n";
        return new CompiledPublication(digest(triples.getBytes(StandardCharsets.UTF_8)), triples);
    }

    private static boolean containsGovernance(Model assertions) {
        return assertions.listStatements().toList().stream().anyMatch(row ->
                row.getSubject().isURIResource() && row.getSubject().getURI().startsWith(GOVERNANCE)
                        || row.getPredicate().getURI().startsWith(GOVERNANCE)
                        || row.getObject().isURIResource()
                        && row.getResource().getURI().startsWith(GOVERNANCE));
    }

    private static boolean retainedContainsGovernance(String triples) {
        if (!triples.contains("<" + GOVERNANCE)) return false;
        var assertions = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(assertions,
                    new java.io.ByteArrayInputStream(triples.getBytes(StandardCharsets.UTF_8)),
                    org.apache.jena.riot.Lang.NTRIPLES);
            return containsGovernance(assertions);
        } finally { assertions.close(); }
    }

    private String authorityPin() {
        var worker = assistance;
        if (worker == null) throw new IllegalStateException("QUALIFICATION_STALE");
        return authorityPin(worker);
    }

    private static String authorityPin(SemanticJobs worker) {
        var authority = worker.authority();
        return authority == null ? null : digest(authority.getBytes(StandardCharsets.UTF_8));
    }

    private void verifyAuthority(AssociationIdentity identity) {
        var worker = assistance;
        if (identity.authorityPin() == null) {
            if (worker != null && worker.authority() != null) throw new IllegalStateException("QUALIFICATION_STALE");
            return;
        }
        if (worker == null || !identity.authorityPin().equals(authorityPin()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        try { worker.verifyAuthority(); }
        catch (SecurityException | IllegalArgumentException revoked) {
            // A revoked binding removes this pending item from the eligible set.
            // Other registrations on the same authorized page remain readable.
            throw new IllegalStateException("QUALIFICATION_STALE",revoked);
        }
    }

    private static boolean assisted(QualificationEvidence evidence) {
        return evidence.identity().targets().stream().anyMatch(t -> t.assistance() != null);
    }

    private static AssociationTarget association(QualificationEvidence qualified, String category, List<String> selector) {
        var matches = qualified.identity().targets().stream().filter(target -> target.category().equals(category)
                && target.selector().equals(selector)).toList();
        if (matches.size() != 1) throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE");
        return matches.getFirst();
    }

    private static void revision(Model model, Resource stable, Resource current, String kind, String version) {
        type(model, stable, kind);
        type(model, current, "https://karabakom.org/karabakom/ontology/core/ResourceVersion");
        link(model, current, "https://karabakom.org/karabakom/ontology/core/isVersionOf", stable);
        literal(model, current, "https://karabakom.org/karabakom/ontology/core/versionIdentifier", version);
    }

    private static void type(Model model, Resource subject, String iri) {
        link(model, subject, org.apache.jena.vocabulary.RDF.type.getURI(), model.createResource(iri));
    }

    private static void link(Model model, Resource subject, String predicate, Resource object) {
        model.add(subject, model.createProperty(predicate), object);
    }

    private static void literal(Model model, Resource subject, String predicate, String value) {
        model.add(subject, model.createProperty(predicate), value);
    }

    private static String jsonPointer(List<String> segments) {
        return segments.stream().map(part -> part.replace("~", "~0").replace("/", "~1"))
                .collect(java.util.stream.Collectors.joining("/", "/", ""));
    }

    private static void uri(Model model, Resource subject, String predicate, String value) {
        if (!java.net.URI.create(value).isAbsolute()) throw new IllegalStateException("INVALID_TECHNICAL_REFERENCE");
        model.add(subject, model.createProperty(predicate), model.createTypedLiteral(value,
                org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
    }

    private void semanticReference(Model model, Resource owner, Resource reference,
            AssociationTarget meaning, String kind) {
        String root = "https://karabakom.org/karabakom/ontology/core/";
        link(model, owner, root + "hasSemanticReference", reference);
        type(model, reference, root + "SemanticReference");
        link(model, reference, root + "referencedTermKind", model.createResource(root + kind));
        uri(model, reference, root + "referencedTermIRI", meaning.canonical());
        if (meaning.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
            uri(model, reference, root + "referencedVocabularyGraphIRI", meaning.edition());
            // A revision cites the edition's first durable snapshot, not an unrelated
            // later enterprise head reached by an identical acquisition attempt.
            UUID editionSnapshot = null;
            for (var historical : store.snapshots()) {
                if (historical.active().contains(meaning.edition())) editionSnapshot = historical.id();
                else if (editionSnapshot != null) break;
            }
            if (editionSnapshot == null) throw new IllegalStateException("CANONICAL_EDITION_UNAVAILABLE");
            uri(model, reference, root + "referencedVocabularySnapshotIRI",
                    "urn:karabakom:enterprise:snapshot:" + editionSnapshot);
        } else {
            var sources = new TreeSet<String>();
            ((ImportStorage) store).visitOntology((edition, graph) -> {
                if (!edition.equals(meaning.edition())) return;
                sources.add(ontologySource(graph,meaning.canonical(),edition,((ImportStorage) store).ontologyDocuments()));
            });
            if (sources.size() != 1) throw new IllegalStateException("UNRESOLVED_SEMANTIC_SOURCE");
            uri(model, reference, root + "referencedOntologyIRI", sources.first());
        }
    }

    /** A combined edition can declare several ontologies. An asserted defining source
     * must name one declaration; otherwise one verified source document must declare
     * the exact typed term and one ontology in the selected graph. */
    static String ontologySource(org.karabakom.engine.graph.OntologyGraphView graph, String concept) {
        return ontologySource(graph,concept,null,null);
    }

    static String ontologySource(org.karabakom.engine.graph.OntologyGraphView graph, String concept,
            String edition, org.karabakom.engine.graph.OntologyDocumentIndex documents) {
        var declarations=new TreeSet<String>();
        graph.forEach(org.apache.jena.graph.Node.ANY,org.apache.jena.vocabulary.RDF.type.asNode(),
                org.apache.jena.vocabulary.OWL.Ontology.asNode(), triple -> {
                    if (triple.getSubject().isURI()) declarations.add(triple.getSubject().getURI());
                });
        var definedBy=new TreeSet<String>();
        graph.forEach(org.apache.jena.graph.NodeFactory.createURI(concept),
                org.apache.jena.vocabulary.RDFS.isDefinedBy.asNode(),org.apache.jena.graph.Node.ANY, triple -> {
                    var value=triple.getObject();
                    if (value.isURI()) definedBy.add(value.getURI());
                    else if (value.isLiteral()) definedBy.add(value.getLiteralLexicalForm());
                });
        if (definedBy.size()==1 && declarations.contains(definedBy.first())) return definedBy.first();
        if (definedBy.isEmpty() && declarations.size()==1) return declarations.first();
        if (definedBy.isEmpty() && documents != null) {
            var sources = new TreeSet<String>();
            for (var entry : documents.entries().values()) {
                if (!entry.graph().graphIri().equals(edition)
                        || !entry.document().definedTerms().contains(concept)) continue;
                if (entry.document().ontologyIris().size() != 1)
                    throw new IllegalStateException("UNRESOLVED_SEMANTIC_SOURCE");
                sources.add(entry.document().ontologyIris().getFirst());
            }
            if (sources.size() == 1 && declarations.contains(sources.first())) return sources.first();
        }
        throw new IllegalStateException("UNRESOLVED_SEMANTIC_SOURCE");
    }

    private String semanticKind(AssociationTarget meaning) {
        var types = new HashSet<String>();
        if (meaning.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
            var definition = store.definition(meaning.edition());
            try {
                definition.getResource(meaning.canonical()).listProperties(org.apache.jena.vocabulary.RDF.type)
                        .toList().stream().filter(statement -> statement.getObject().isResource())
                        .map(statement -> statement.getResource().getURI()).forEach(types::add);
            } finally { definition.close(); }
        } else {
            ((ImportStorage)store).visitOntology((edition, graph) -> {
                if (!edition.equals(meaning.edition())) return;
                graph.forEach(org.apache.jena.graph.NodeFactory.createURI(meaning.canonical()),
                        org.apache.jena.vocabulary.RDF.type.asNode(), org.apache.jena.graph.Node.ANY,
                        triple -> { if (triple.getObject().isURI()) types.add(triple.getObject().getURI()); });
            });
        }
        String root = "https://karabakom.org/karabakom/ontology/";
        if (types.contains(root + "capability/Capability")) return "CAPABILITY";
        if (types.contains(org.apache.jena.vocabulary.OWL.Class.getURI())) return "CLASS";
        if (types.contains("http://www.w3.org/2004/02/skos/core#Concept")) return "SKOS_CONCEPT";
        if (types.contains(org.apache.jena.vocabulary.OWL.ObjectProperty.getURI())) return "OBJECT_PROPERTY";
        if (types.contains(org.apache.jena.vocabulary.OWL.DatatypeProperty.getURI())) return "DATATYPE_PROPERTY";
        if (types.contains(org.apache.jena.vocabulary.OWL.AnnotationProperty.getURI())) return "ANNOTATION_PROPERTY";
        if (types.contains(org.apache.jena.vocabulary.OWL.NamedIndividual.getURI())) return "NAMED_INDIVIDUAL";
        if (types.contains(org.apache.jena.vocabulary.RDFS.Datatype.getURI())) return "DATATYPE";
        throw new IllegalStateException("UNRESOLVED_SEMANTIC_TYPE:" + meaning.canonical());
    }

    /** Qualify an admitted Native packet without granting the provider review or publication authority.
     * The journal stores a private exact-revision result; no enterprise membership changes here. */
    /** Retry only a durable, undispatched claim on an authenticated Native replay. */
    @Override public synchronized void resumeNative(ResourceServer.Principal provider, UUID receipt, UUID correlation) {
        if (assistance == null || !assistance.enabled() || assistance.active(receipt)) return;
        journal.qualification(receipt).filter(q -> q.state().equals("EXCEPTION_TRIAGE"))
                .map(q -> JsonParser.parseString(q.evidence()).getAsJsonObject())
                .filter(data -> data.has("work") && data.get("work").getAsString().equals("QUEUED"))
                .ifPresent(data -> qualifyNative(provider,receipt,correlation));
    }

    @Override public synchronized String qualifyNative(ResourceServer.Principal provider, UUID receipt, UUID correlation) {
        return qualifyNative(provider,receipt,correlation,null);
    }

    private String qualifyNative(ResourceServer.Principal provider, UUID receipt, UUID correlation, Completion completion) {
        var packet = inbox.pending(receipt).orElseThrow().packet();
        String owner = security.provider(provider, Operation.CREATE, correlation).orElseThrow();
        if (!packet.provider().equals(owner) || !packet.issuer().equals(provider.issuer())
                || !packet.client().equals(provider.client()) || !packet.subject().equals(provider.subject()))
            throw new NoSuchElementException();
        var model = ModelFactory.createDefaultModel();
        try {
            var affected = grammar.parse(Base64.getDecoder().decode(packet.payloadBase64()), model);
            String root = "https://karabakom.org/karabakom/ontology/";
            var bindings = model.listSubjectsWithProperty(model.getProperty(root + "interface/usesOperation"))
                    .toList().stream().filter(subject -> subject.hasProperty(org.apache.jena.vocabulary.RDF.type,
                            model.getResource(root + "core/ResourceVersion")))
                    .map(Resource::getURI).sorted().toList();
            if (bindings.isEmpty()) return "ADMITTED";
            return qualifyCommon(provider, receipt, packet.provider(), packet.digest(), packet.composition(),
                    affected, bindings, binding -> nativeTechnical(provider, receipt, binding, correlation, Operation.CREATE),
                    () -> {
                        if (journal.activeNativeOriginal(store.current().id(), affected, model,
                                packet.digest()).isPresent()) {
                            journal.validateEquivalentNative(receipt, store.current().id(), affected, model,
                                    actor(security.applicationAssessor()), policy,
                                    () -> security.govern(security.applicationAssessor(), Operation.VALIDATE,
                                            affected, correlation));
                            return;
                        }
                        var inspected = journal.inspect(receipt);
                        if (inspected.validation().isEmpty() || !inspected.state(policy).equals("VALIDATED"))
                            handle(security.applicationAssessor(), Operation.VALIDATE, receipt, null, null,
                                    correlation, true);
                    }, () -> {}, () -> {}, packet, model, correlation, completion, null);
        } finally { model.close(); }
    }

    /** Resume an authenticated acquired registration from its immutable original source bytes. */
    @Override public synchronized String qualifyTechnical(ResourceServer.Principal provider, UUID receipt,
            UUID correlation) {
        return qualifyTechnical(provider,receipt,correlation,null);
    }

    private String qualifyTechnical(ResourceServer.Principal provider, UUID receipt, UUID correlation, Completion completion) {
        var admitted = inbox.requireTechnical(receipt).registration();
        String owner = security.provider(provider, Operation.CREATE, correlation).orElseThrow();
        if (!owner.equals(admitted.provider()) || !provider.issuer().equals(admitted.issuer())
                || !provider.client().equals(admitted.client()) || !provider.subject().equals(admitted.subject())
                || !owner.equals(owners.get(admitted.resource()))) throw new NoSuchElementException();
        if (!Set.of("OPENAPI", "MCP", "A2A").contains(admitted.origin()))
            throw new IllegalArgumentException("UNSUPPORTED_ORIGIN");
        var source = new com.google.gson.Gson().fromJson(admitted.configuration(), ContractSource.class);
        if (!source.id().equals(admitted.source())
                || !admitted.origin().equals(source.format().sourceType().toUpperCase(Locale.ROOT)))
            throw new IllegalStateException("SOURCE_CONFLICT");
        var authority = new org.karabakom.registry.acquisition.AuthorizedAcquisition((ImportStorage)store, security,
                List.of(new org.karabakom.registry.acquisition.AuthorizedAcquisition.Assignment(owner, source)));
        Runnable sourceAuthorize = () -> {
            security.requireImporter(provider.issuer(), provider.client(), owner, Set.of(admitted.resource()));
            security.provider(provider, Operation.IMPORT_READ, correlation).filter(owner::equals)
                    .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
            if (!owner.equals(owners.get(admitted.resource()))) throw new SecurityException("RESOURCE_DENIED");
            authority.requireConfiguration(source);
            ((ImportStorage)store).requireConfiguration(authority.owner(provider, Operation.IMPORT_READ, source.id()),
                    source.id(), admitted.configuration());
        };
        sourceAuthorize.run();
        byte[] bytes = authority.originalEvidence(provider, source.id(), admitted.attempt());
        if (!admitted.digest().equals(digest(bytes))) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        org.karabakom.integration.IntegrationAdapter adapter = switch (admitted.origin()) {
            case "OPENAPI" -> new OpenApiAdapter("2".equals(source.adapter().version()));
            case "MCP" -> new org.karabakom.integration.McpCatalogAdapter();
            case "A2A" -> new org.karabakom.integration.A2aCardAdapter();
            default -> throw new IllegalStateException("UNSUPPORTED_ORIGIN");
        };
        var contract = Set.of("A2A", "MCP").contains(admitted.origin())
                ? authority.supplementedCard(provider, source, admitted.attempt(), admitted.revision())
                : adapter.normalizeContract(source, admitted.revision(), bytes);
        if (admitted.origin().equals("OPENAPI")) {
            var declared = JsonParser.parseString(contract.technical().contractJson()).getAsJsonObject()
                    .getAsJsonObject("info").get("version").getAsString();
            if (!admitted.revision().equals(declared)) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        }
        String binding = source.id() + "/" + admitted.revision();
        return qualifyCommon(provider, receipt, owner, admitted.digest(), admitted.composition(),
                Set.of(admitted.resource()), List.of(binding), ignored -> contract, () -> {}, sourceAuthorize,
                () -> {
                    // A concurrent first companion changes evidence without advancing the enterprise snapshot.
                    if (!admitted.origin().equals("OPENAPI") && !contract.equals(authority.supplementedCard(
                            provider, source, admitted.attempt(), admitted.revision())))
                        throw new IllegalStateException("QUALIFICATION_STALE");
                }, null, null,
                correlation, completion, null);
    }

    private static String contractPin(List<NormalizedTechnicalContract> ordered) {
        return digest(new com.google.gson.Gson().toJson(ordered).getBytes(StandardCharsets.UTF_8));
    }

    /** Shared private qualification mechanism for every admitted technical origin. */
    private String qualifyCommon(ResourceServer.Principal provider, UUID receipt, String owner,
            String originalDigest, String composition, Set<String> affected, List<String> bindings,
            java.util.function.Function<String,NormalizedTechnicalContract> technical,
            Runnable validate, Runnable sourceAuthorize, Runnable verifyEvidence, RegistrationInbox.Packet nativePacket, Model nativeModel,
            UUID correlation, Completion completion, Runnable reassessment) {
            if (completion != null && !completion.original().keySet().equals(Set.copyOf(bindings)))
                throw new IllegalStateException("QUALIFICATION_STALE");
            var admitted = inbox.envelope(receipt).orElseThrow();
            String qualificationPolicy = qualificationPolicy(admitted);
            if (!admitted.provider().equals(owner) || !admitted.digest().equals(originalDigest)
                    || !admitted.composition().equals(composition)
                    || !admitted.issuer().equals(provider.issuer())
                    || !"AUTHORIZED".equals(admitted.authorization())
                    || (nativePacket == null ? !Set.of("OPENAPI", "MCP", "A2A").contains(admitted.origin())
                            : !"NATIVE".equals(admitted.origin())))
                throw new IllegalStateException("QUALIFICATION_STALE");
            var assessor = security.applicationAssessor();
            var semanticGrants = new HashSet<String>();
            Runnable authorize = () -> {
                if (reassessment != null) {
                    reassessment.run();
                    security.requireSubmitter(admitted.issuer(),admitted.client(),owner,affected);
                } else security.provider(provider, Operation.CREATE, correlation).filter(owner::equals)
                        .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
                if (!affected.isEmpty()) security.govern(assessor, Operation.VALIDATE, affected, correlation);
                sourceAuthorize.run();
                security.govern(assessor, Operation.READ,
                        Set.of("urn:karabakom:catalog:standard-read"), correlation);
                for (String grant : semanticGrants)
                    security.govern(assessor, Operation.READ, Set.of(grant), correlation);
            };
            authorize.run();
            UUID base = store.current().id();
            if (journal.latest(receipt).filter(d -> d.state().equals("REJECTED")).isPresent()) return "REJECTED";
            var previous = journal.qualification(receipt);
            if (completion != null && (previous.isEmpty() || !previous.get().id().equals(completion.revision())
                    || !previous.get().base().equals(base) || !previous.get().policy().equals(qualificationPolicy)
                    || !previous.get().state().equals("EXCEPTION_TRIAGE")))
                throw new IllegalStateException("QUALIFICATION_STALE");
            if (reassessment == null && previous.isPresent() && previous.get().state().equals("PENDING_CONFIRMATION")) {
                QualificationEvidence qualified;
                try {
                    qualified = currentQualification(previous.get(), admitted, affected, base, correlation,
                            System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos(), null,
                            previous.get().policy().equals(qualificationPolicy));
                } catch (IllegalStateException invalidated) {
                    // Retain historical evidence and assess a new private revision below.
                    qualified = null;
                }
                if (qualified != null) {
                    if (journal.confirmation(receipt).isEmpty() && journal.previouslyRejected(previous.get(), new ProviderReadBudget())) return "REJECTED_DUPLICATE";
                    if (reuseTechnicalPublication(admitted, qualified, authorize, correlation))
                        return "PUBLISHED";
                    var confirmed = journal.confirmation(receipt);
                    if (confirmed.isPresent() && confirmed.get().qualification().equals(previous.get().id())) {
                        publishNative(admitted, previous.get(), qualified, confirmed.get(), affected, correlation);
                        return "PUBLISHED";
                    }
                    return "PENDING_CONFIRMATION";
                }
            } else if (reassessment == null && completion == null && nativePacket != null && (assistance == null || !assistance.enabled())
                    && previous.isPresent() && previous.get().state().equals("EXCEPTION_TRIAGE")
                    && previous.get().packetDigest().equals(originalDigest)
                    && previous.get().base().equals(base) && previous.get().policy().equals(qualificationPolicy)) {
                return "EXCEPTION_TRIAGE";
            }
            String state = "PENDING_CONFIRMATION";
            String diagnostic = "";
            String diagnosticTarget = "";
            var issues = new ArrayList<TriageIssue>();
            var association = new ArrayList<AssociationTarget>();
            var pins = new ArrayList<TechnicalPin>();
            var evidence = new TreeMap<String,EnglishCatalogAssessment.TechnicalAssessment>();
            boolean firstContractMissing = false;
            String currentBinding = "";
            boolean deterministic = completion == null && (reassessment != null || assistance == null || !assistance.enabled())
                    && previous.stream().noneMatch(q -> QualificationWork.unknownDelivery(q.evidence()));
            var conflicts = new HashSet<String>();
            var blocked = new HashSet<String>();
            OfferingAssessment offerings = null;
            try {
                validate.run();
                // A retry can arrive while the worker is rebuilding the authorized vocabulary.
                // Re-read the exact contracts, without starting a second catalog assessment.
                if (completion == null && assistance != null && assistance.active(receipt)
                        && previous.isPresent() && previous.get().state().equals("EXCEPTION_TRIAGE")
                        && previous.get().packetDigest().equals(originalDigest)
                        && previous.get().base().equals(base) && previous.get().policy().equals(qualificationPolicy)) {
                    var prior = JsonParser.parseString(previous.get().evidence()).getAsJsonObject();
                    if (prior.has("work") && Set.of("QUEUED","DISPATCHED").contains(prior.get("work").getAsString())
                            && prior.has("contractPin") && Objects.equals(authorityPin(),
                                    prior.has("authorityPin") ? prior.get("authorityPin").getAsString() : null)
                            && prior.get("contractPin").getAsString().equals(contractPin(
                                    bindings.stream().sorted().map(technical).toList()))) {
                        verifyEvidence.run();
                        authorize.run();
                        assistance.verifyAuthority();
                        if (base.equals(store.currentHead()) && assistance.active(receipt)
                                && journal.qualification(receipt).filter(q -> q.id().equals(previous.get().id())).isPresent())
                            return "EXCEPTION_TRIAGE";
                    }
                }
                var snapshot = store.current();
                if (!base.equals(snapshot.id())) throw new IllegalStateException("STALE_SNAPSHOT");
                if (nativeModel != null)
                    offerings = new OfferingAssessment(journal, admitted,
                            OfferingFingerprint.nativeMembers(admitted, nativeModel, bindings),
                            qualificationPolicy, MATCHING_REVISION, snapshot.active());
                for (String binding : bindings) {
                    currentBinding = binding;
                    var contract = technical.apply(binding);
                    if (nativeModel == null && contract.technical().contractJson() != null)
                        offerings = new OfferingAssessment(journal, admitted,
                                OfferingFingerprint.acquired(admitted, contract),
                                qualificationPolicy, MATCHING_REVISION, snapshot.active());
                    if (completion != null && (!completion.original().containsKey(binding)
                            || !contract.equals(completion.original().get(binding).contract())))
                        throw new java.util.ConcurrentModificationException("QUALIFICATION_STALE");
                    // A receipt-level worker cannot settle individual offering revisions.
                    // Preserve independent deterministic results until scoped work exists.
                    if (offerings != null && offerings.multiple()) {
                        if (completion != null) throw new java.util.ConcurrentModificationException("QUALIFICATION_STALE");
                        deterministic = previous.stream().noneMatch(q -> QualificationWork.unknownDelivery(q.evidence()));
                    }
                    if (deterministic && offerings != null && offerings.multiple())
                        contract = OfferingQualification.eligible(contract, blocked);
                    int before = issues.size();
                    for (var finding : contract.diagnostics()) {
                        if ("UNSUPPORTED_OUTPUT_SCHEMA".equals(finding.code()))
                            issues.add(new TriageIssue(finding.code(), binding, List.of(finding.pointer()), "OUTPUT", List.of()));
                    }
                    if (contract.completeness() != NormalizedTechnicalContract.Completeness.COMPLETE
                            && before == issues.size())
                        issues.add(new TriageIssue("INCOMPLETE_TECHNICAL_CONTRACT", binding, List.of(), "", List.of()));
                    if (contract.completeness() != NormalizedTechnicalContract.Completeness.COMPLETE) {
                        firstContractMissing = evidence.isEmpty();
                        throw new IllegalStateException("INCOMPLETE_TECHNICAL_CONTRACT");
                    }
                    var evaluated = technicalAssessment.indexed(store, assessor, security, contract,
                            correlation, false, System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos(), offerings);
                    var assessment = evaluated.assessment();
                    if (!assessment.vocabularySnapshot().equals(base))
                        throw new IllegalStateException("STALE_SNAPSHOT");
                    var targets = MatchingSelectorAdapter.inputs(contract);
                    if (assessment.decisions().size() != targets.size()
                            || targets.stream().map(input -> List.of(input.category().name(), input.path()))
                                    .distinct().count() != targets.size())
                        throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + binding);
                    for (int index = 0; index < targets.size(); index++)
                        if (assessment.decisions().get(index).selector().category() != targets.get(index).category()
                                || !assessment.decisions().get(index).selector().path().equals(targets.get(index).path()))
                            throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + binding);
                    for (var operation : contract.operations()) {
                        requireUniquePositionSelectors(operation);
                        if (!covered(assessment, org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY,
                                List.of("operations", operation.identity())))
                            throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + operation.identity());
                        if (contract.origin() != NormalizedTechnicalContract.Origin.NATIVE) {
                            for (var position : operation.input().positions())
                                requirePositionCoverage(assessment, operation.identity(), position);
                            for (var position : operation.output().positions())
                                requirePositionCoverage(assessment, operation.identity(), position);
                            continue;
                        }
                        for (var position : operation.input().positions())
                            if (!covered(assessment, org.karabakom.engine.matching.MatchingInput.Category.PARAMETER,
                                    List.of("operations", operation.identity(), "inputSchema", "properties", position.identity())))
                                throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + position.identity());
                        for (var position : operation.output().positions())
                            if (!covered(assessment, org.karabakom.engine.matching.MatchingInput.Category.OUTPUT,
                                    List.of("operations", operation.identity(), "outputSchema", "properties", position.identity())))
                                throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + position.identity());
                    }
                    var indexForAnswers = completion == null ? null : evaluated.index();
                    for (var decision : assessment.decisions()) {
                        var input = decision.selector();
                        var op = input.path().get(1);
                        var change = offerings == null ? null : offerings.correction(op,selectorId(input));
                        if (change != null && change.selector().equals(selectorId(input))) {
                            try {
                                validateCorrection(change,decision,evaluated.index(),admitted,affected,correlation);
                                association.add(manualTarget(input,change));
                                semanticGrants.add(targetGrant(change.concept(),change.edition()));
                            } catch (IllegalStateException | SecurityException conflict) {
                                conflicts.add(op);
                                issues.add(new TriageIssue("OVERRIDE_CONFLICT",binding,input.path(),input.category().name(),List.of()));
                            }
                            continue;
                        }
                        var answer = completion == null ? null : completion.answers().stream()
                                .filter(a -> a.matches(binding,decision.selector())).findFirst().orElse(null);
                        if (answer != null && answer.outcome() == SemanticClassification.Outcome.MATCH) {
                            if (!SemanticCandidates.eligible(decision))
                                throw new IllegalStateException("QUALIFICATION_STALE");
                            SemanticCandidates.validate(indexForAnswers,decision,answer);
                            for (var alternative : answer.alternatives()) semanticGrants.add(grant(alternative));
                            var selected = answer.selected();
                            if (answer.category() == org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY
                                    && !catalog.activeCapability(assessor,base,selected.iri(),selected.edition(),
                                            correlation,new ProviderReadBudget()))
                                throw new IllegalStateException("CANONICAL_CAPABILITY_UNAVAILABLE");
                            // Bound workers have no independently calibrated model in this release.
                            // Only isolated, unbound fixtures can exercise the historical review path.
                            if (!answer.ready() || authorityPin() != null) {
                                var issue = TriageIssue.semantic(binding,decision,contract);
                                issues.add(new TriageIssue(answer.confidence() == null
                                        ? "CONFIDENCE_UNAVAILABLE" : answer.ready() ? "CALIBRATION_UNAVAILABLE"
                                        : "LOW_CONFIDENCE",binding,answer.path(),
                                        answer.category().name(),List.of(new TriageIssue.Meaning(selected.label(),
                                        selected.definition(),grant(selected),selected.iri(),selected.edition())),
                                        issue.operation(),answer,decision.selector().technical().description()));
                                continue;
                            }
                            association.add(new AssociationTarget(answer.category().name(),answer.path(),
                                    selected.iri(),selected.edition(),answer));
                            continue;
                        }
                        if (decision.outcome() != org.karabakom.engine.matching.DeterministicMatching.Outcome.STRONG_EVIDENCE
                                || decision.proposals().size() != 1 || !decision.rejected().isEmpty()) {
                            var issue = TriageIssue.semantic(binding, decision, contract);
                            if (answer != null) {
                                issue = new TriageIssue(answer.outcome().name(),binding,answer.path(),
                                        answer.category().name(),answer.alternatives().stream().map(c ->
                                        new TriageIssue.Meaning(c.label(),c.definition(),grant(c),c.iri(),c.edition()))
                                        .toList(),issue.operation(),answer,decision.selector().technical().description());
                            }
                            issue.meanings().forEach(m -> semanticGrants.add(m.grant()));
                            issues.add(issue);
                            continue;
                        }
                        var candidate = decision.proposals().getFirst();
                        if (candidate.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
                            String iri = candidate.concept();
                            int split = Math.max(iri.lastIndexOf('/'), Math.max(iri.lastIndexOf('#'), iri.lastIndexOf(':')));
                            semanticGrants.add(EnterpriseSemanticCatalog.namespaceGrant(iri.substring(0, split + 1)));
                        }
                        if (decision.selector().category() == org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY
                                && catalog.find(assessor, assessment.vocabularySnapshot(), candidate.concept(),
                                        correlation).filter(entry -> entry.kind() == EnterpriseSemanticCatalog.Kind.CAPABILITY
                                                && entry.graph().equals(candidate.edition())).isEmpty())
                            issues.add(new TriageIssue("CANONICAL_CAPABILITY_UNAVAILABLE", binding,
                                    decision.selector().path(), "CAPABILITY", List.of()));
                        association.add(new AssociationTarget(decision.selector().category().name(),
                                decision.selector().path(), candidate.concept(), candidate.edition()));
                    }
                    pins.add(new TechnicalPin(binding, contract.revision(), contract.documentDigest()));
                    evidence.put(binding, assessment);
                }
                if (!issues.isEmpty()) {
                    var first = issues.getFirst();
                    throw new IllegalStateException((first.code().equals("CANONICAL_CAPABILITY_UNAVAILABLE")
                            ? first.code() : "UNRESOLVED_SEMANTIC_TARGET") + ":" + String.join("/", first.path()));
                }
            } catch (IllegalArgumentException | IllegalStateException unresolved) {
                state = "EXCEPTION_TRIAGE";
                String[] parts = String.valueOf(unresolved.getMessage()).split(":", 2);
                diagnostic = Set.of("INCOMPLETE_TECHNICAL_CONTRACT", "INCOMPLETE_TARGET_COVERAGE",
                        "UNRESOLVED_SEMANTIC_TARGET", "CANONICAL_CAPABILITY_UNAVAILABLE",
                        "TARGET_EXTRACTION_UNAVAILABLE").contains(parts[0])
                        ? parts[0] : "QUALIFICATION_FAILED";
                diagnosticTarget = parts.length == 2 ? parts[1] : currentBinding;
            }
            association.sort(Comparator.comparing(AssociationTarget::category)
                    .thenComparing(target -> new com.google.gson.Gson().toJson(target.selector())));
            String retained;
            RegistryJournal.OfferingBatch batch = offerings == null ? null : offerings.batch();
            if (deterministic && offerings != null && offerings.multiple()
                    && evidence.size() == bindings.size() && (diagnostic.isEmpty()
                    || diagnostic.equals("UNRESOLVED_SEMANTIC_TARGET")
                    || diagnostic.equals("CANONICAL_CAPABILITY_UNAVAILABLE"))) {
                var checks = new OfferingQualification();
                for (var target : association) if (target.manual() != null) checks.manual(target.manual());
                String shared = null;
                try {
                    var steward = security.applicationUniqueness();
                    long deadline = System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos();
                    for (var item : evidence.values()) {
                        var reviewed = technicalAssessment.indexed(store, steward, security, item.contract(),
                                correlation, true, deadline).assessment();
                        if (!base.equals(reviewed.vocabularySnapshot()))
                            throw new IllegalStateException("STALE_SNAPSHOT");
                        checks.check(item.decisions(), reviewed.decisions());
                    }
                } catch (SecurityException | IllegalStateException unavailable) {
                    shared = "STEWARDSHIP_REQUIRED";
                }
                for (var issue : issues) {
                    if (issue.path().size() < 2) shared = "INCOMPLETE_TARGET_COVERAGE";
                    else if (issue.code().equals("CANONICAL_CAPABILITY_UNAVAILABLE"))
                        checks.block(issue.path().get(1), issue.code());
                }
                for (String op : blocked) checks.block(op, "INCOMPLETE_TECHNICAL_CONTRACT");
                for (String op : conflicts) checks.block(op,"OVERRIDE_CONFLICT");
                batch = offerings.qualify(checks, shared);
                batch = prepareReviews(batch,admitted,base,qualificationPolicy,semanticGrants,pins,association,
                        evidence,nativeModel,bindings);
                state = batch.members().stream().anyMatch(m -> "ACCEPTANCE".equals(m.outcome()))
                        ? "OFFERING_RESULTS" : "EXCEPTION_TRIAGE";
                retained = OfferingQualification.summary(batch);
                if (state.equals("EXCEPTION_TRIAGE")) {
                    diagnostic = shared == null ? "OFFERING_TRIAGE" : shared;
                    var summary = JsonParser.parseString(retained).getAsJsonObject();
                    summary.addProperty("diagnostic", diagnostic);
                    retained = summary.toString();
                }
            } else if (state.equals("PENDING_CONFIRMATION")) {
                var identity = new AssociationIdentity(2, owner, originalDigest, composition,
                        qualificationPolicy, MATCHING_REVISION, base,
                        List.copyOf(new TreeSet<>(semanticGrants)), pins, association,
                        completion == null ? null : authorityPin());
                var qualified = new QualificationEvidence(identity,
                        digest(new com.google.gson.Gson().toJson(identity).getBytes(StandardCharsets.UTF_8)), evidence, null);
                try { requireCanonicalUniqueness(qualified, base, correlation); }
                catch (SecurityException | IllegalStateException incomplete) {
                    state = "EXCEPTION_TRIAGE";
                    diagnostic = "STEWARDSHIP_REQUIRED";
                }
                if (state.equals("PENDING_CONFIRMATION")) {
                    try (var compiled = new SemanticPublicationCompiler().compile(admitted, qualified)) {
                        requirePublicationOwnership(admitted, compiled.assertions());
                        journal.validateCompiled(receipt, base, compiled.assertions(), compiled.definitions(), authorize);
                        qualified = new QualificationEvidence(identity, qualified.digest(), evidence,
                                retainedPublication(compiled.assertions()));
                    } catch (RuntimeException invalid) {
                        state = "EXCEPTION_TRIAGE";
                        diagnostic = "PUBLICATION_VALIDATION_FAILED";
                        diagnosticTarget = Objects.toString(invalid.getMessage(), "");
                    }
                }
                retained = state.equals("PENDING_CONFIRMATION") ? new com.google.gson.Gson().toJson(qualified)
                        : new com.google.gson.Gson().toJson(Map.of("diagnostic", diagnostic,
                                "target", diagnosticTarget, "bindings", bindings));
            } else {
                if (issues.isEmpty() || !Set.of("UNRESOLVED_SEMANTIC_TARGET", "CANONICAL_CAPABILITY_UNAVAILABLE",
                        "INCOMPLETE_TECHNICAL_CONTRACT").contains(diagnostic))
                    issues.add(new TriageIssue(diagnostic, currentBinding, List.of(), "", List.of()));
                retained = new com.google.gson.Gson().toJson(Map.of("diagnostic", diagnostic,
                        "target", diagnosticTarget, "bindings", bindings, "issues", issues));
            }
            // Preserve possible delivery through policy changes, evidence limits and
            // intermediate deterministic proposals. Only the exact worker may settle it.
            boolean uncertain = completion == null && previous.isPresent()
                    && QualificationWork.unknownDelivery(previous.get().evidence());
            if (completion == null && previous.isPresent() && state.equals("EXCEPTION_TRIAGE")
                    && previous.get().state().equals(state) && previous.get().packetDigest().equals(originalDigest)
                    && previous.get().base().equals(base) && previous.get().policy().equals(qualificationPolicy)) {
                var old = JsonParser.parseString(previous.get().evidence()).getAsJsonObject();
                if ((uncertain || old.has("work") && "CLASSIFIED".equals(old.get("work").getAsString()))
                        && old.has("contractPin") && old.get("contractPin").getAsString().equals(
                        contractPin(evidence.values().stream().map(a -> a.contract()).toList()))) return state;
            }
            boolean schedule = (offerings == null || !offerings.multiple())
                    && reassessment == null && !uncertain && assistance != null && assistance.enabled() && completion == null
                    && diagnostic.equals("UNRESOLVED_SEMANTIC_TARGET") && evidence.size() == bindings.size()
                    && evidence.values().stream().flatMap(a -> a.decisions().stream()).anyMatch(SemanticCandidates::eligible);
            if (state.equals("EXCEPTION_TRIAGE") && retained.length() <= QualificationWork.TRIAGE_LIMIT) {
                var failure = JsonParser.parseString(retained).getAsJsonObject();
                if (schedule || completion != null) {
                    String fingerprint = contractPin(evidence.values().stream().map(a -> a.contract()).toList());
                    if (schedule && previous.isPresent() && previous.get().base().equals(base)
                            && previous.get().policy().equals(qualificationPolicy)
                            && previous.get().state().equals("EXCEPTION_TRIAGE")) {
                        var old = JsonParser.parseString(previous.get().evidence()).getAsJsonObject();
                        if (old.has("work") && old.has("contractPin") && old.get("contractPin").getAsString().equals(fingerprint)) {
                            if (old.get("work").getAsString().equals("QUEUED")
                                    && Objects.equals(authorityPin(),old.has("authorityPin")
                                            ? old.get("authorityPin").getAsString() : null)) {
                                schedule(provider,previous.get(),Map.copyOf(evidence),correlation,() -> {
                                    authorize.run();
                                    verifyEvidence.run();
                                });
                            }
                            return state;
                        }
                    }
                    if (schedule && authorityPin() != null) failure.addProperty("authorityPin",authorityPin());
                    failure.addProperty("contractPin",fingerprint);
                    failure.addProperty("work",schedule ? "QUEUED" : "CLASSIFIED");
                    retained = failure.toString();
                }
                if (completion != null) {
                    var gson = new com.google.gson.Gson();
                    failure.add("assistedScope",gson.toJsonTree(new TreeSet<>(semanticGrants)));
                    failure.add("associations",gson.toJsonTree(association));
                    retained = failure.toString();
                }
                failure.add("checks",new com.google.gson.Gson().toJsonTree(
                        QualificationChecks.failed(diagnostic,issues,firstContractMissing)));
                // Preserve the full diagnostic inventory at the existing storage boundary.
                String detailed = failure.toString();
                if (detailed.length() <= QualificationWork.TRIAGE_LIMIT) retained = detailed;
            }
            if (uncertain) {
                var carried = JsonParser.parseString(retained).getAsJsonObject();
                carried.addProperty("work","DELIVERY_UNKNOWN");
                carried.addProperty("contractPin",contractPin(evidence.values().stream().map(a -> a.contract()).toList()));
                retained = carried.toString();
            }
            var work = QualificationWork.bounded(state, retained, schedule, uncertain);
            if (deterministic && batch != null && batch.evidence().isEmpty()) {
                var checks = new OfferingQualification();
                boolean ready = work.state().equals("PENDING_CONFIRMATION");
                for (var target : association) if (target.manual() != null) checks.manual(target.manual());
                if (ready) for (var item : evidence.values())
                    checks.check(item.decisions(), item.decisions());
                batch = offerings.qualify(checks, ready ? null :
                        JsonParser.parseString(work.evidence()).getAsJsonObject().get("diagnostic").getAsString());
            }
            authorize.run();
            Runnable verify = () -> {
                authorize.run();
                verifyEvidence.run();
                if (completion != null) {
                    if (!assistance.permitted(receipt)) throw new IllegalStateException("QUALIFICATION_STALE");
                    assistance.verifyAuthority();
                }
            };
            if (completion != null && !assistance.current()) throw new IllegalStateException("QUALIFICATION_STALE");
            var recorded = work.write(journal, receipt, originalDigest, base, qualificationPolicy,
                    completion == null ? null : completion.revision(), batch, verify);
            if (completion == null && assistance != null && previous.isPresent()
                    && !previous.get().id().equals(recorded.id())) assistance.cancel(receipt);
            if (work.schedule()) {
                schedule(provider,recorded,Map.copyOf(evidence),correlation,verify);
            }
            if (work.state().equals("PENDING_CONFIRMATION")) {
                if (journal.previouslyRejected(recorded, new ProviderReadBudget())) return "REJECTED_DUPLICATE";
                var qualified = new com.google.gson.Gson().fromJson(work.evidence(), QualificationEvidence.class);
                if (reuseTechnicalPublication(admitted, qualified, authorize, correlation))
                    return "PUBLISHED";
            }
            return work.state();
    }

    private static String grant(SemanticCandidates.Candidate candidate) {
        if (!candidate.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-"))
            return "urn:karabakom:catalog:standard-read";
        String iri = candidate.iri();
        int split = Math.max(iri.lastIndexOf('/'),Math.max(iri.lastIndexOf('#'),iri.lastIndexOf(':')));
        return EnterpriseSemanticCatalog.namespaceGrant(iri.substring(0,split+1));
    }

    private void schedule(ResourceServer.Principal provider, RegistryJournal.Qualification revision,
            Map<String,EnglishCatalogAssessment.TechnicalAssessment> assessments, UUID correlation, Runnable verify) {
        var receipt = revision.registration();
        var registration = inbox.envelope(receipt).orElseThrow();
        var actor = security.applicationAssessor();
        var grants = new HashSet<String>();
        var claim = new java.util.concurrent.atomic.AtomicReference<>(revision);
        var jobs = assistance;
        jobs.submit(receipt, revision.base(), () -> {
            verify.run();
            for (String grant : grants) security.govern(actor,Operation.READ,Set.of(grant),correlation);
            return security.provider(provider,Operation.CREATE,correlation).isPresent()
                    && store.currentHead().equals(revision.base())
                    && journal.qualification(receipt).filter(q -> q.id().equals(claim.get().id())).isPresent()
                    && journal.latest(receipt).filter(d -> Set.of("PUBLISHED","REJECTED").contains(d.state())).isEmpty();
        }, deadline -> {
            var index = technicalAssessment.assistanceIndex(store,actor,security,revision.base(),correlation,deadline,false);
            var batches = new ArrayList<List<SemanticCandidates.Gap>>();
            for (var entry : new TreeMap<>(assessments).entrySet()) {
                var operations = entry.getValue().decisions().stream().collect(java.util.stream.Collectors.groupingBy(
                        d -> d.selector().path().get(1), TreeMap::new, java.util.stream.Collectors.toList()));
                for (var operation : operations.values()) {
                    var batch = new ArrayList<SemanticCandidates.Gap>();
                    for (var decision : operation) {
                        if (!SemanticCandidates.eligible(decision)) continue;
                        var gap = SemanticCandidates.retrieve(entry.getKey(),decision,operation,index,
                                jobs.shortlist(),deadline);
                        if (!gap.pool().isEmpty()) {
                            gap.pool().forEach(c -> grants.add(grant(c)));
                            batch.add(gap.withOrigin(registration.origin()));
                        }
                    }
                    if (!batch.isEmpty()) batches.add(batch);
                }
            }
            if (jobs.authority() != null && batches.stream().flatMap(List::stream).anyMatch(gap -> !SemanticClassification.permitted(gap))) {
                claim.set(progress(revision,"METADATA_RESTRICTED",verify));
                return List.of();
            }
            claim.set(progress(revision,batches.isEmpty() ? "NO_CANDIDATES" : "DISPATCHED",verify));
            return batches;
        }, answers -> {
            synchronized (this) {
                if (assistance != jobs || !jobs.permitted(receipt) || !jobs.current()) return;
                var completion = new Completion(claim.get().id(),answers,assessments);
                if (inbox.pending(receipt).isPresent()) qualifyNative(provider,receipt,correlation,completion);
                else qualifyTechnical(provider,receipt,correlation,completion);
            }
        }, () -> progress(claim.get(),"INFRASTRUCTURE_FAILURE",verify));
    }

    // Serialize the short durable transition with intake, never the transport call.
    private synchronized RegistryJournal.Qualification progress(RegistryJournal.Qualification previous, String status,
            Runnable verify) {
        return QualificationWork.progress(journal, previous, status, verify);
    }

    private boolean reuseTechnicalPublication(RegistrationInbox.Envelope admitted,
            QualificationEvidence qualified, Runnable authorize, UUID correlation) {
        if (qualified.publication() == null || assisted(qualified)) return false;
        UUID expectedHead = store.current().id();
        var assertions = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(assertions, new java.io.ByteArrayInputStream(
                    qualified.publication().triples().getBytes(StandardCharsets.UTF_8)),
                    org.apache.jena.riot.Lang.NTRIPLES);
            var realization = assertions.getProperty(
                    "https://karabakom.org/karabakom/ontology/capability/realizesCapability");
            var offerings = assertions.listSubjectsWithProperty(realization).toList();
            if (offerings.isEmpty()) return false;
            UUID original = null;
            for (var offering : offerings) {
                var indexed = journal.nativeOfferingRegistration(offering.getURI());
                if (indexed.isEmpty() || indexed.get().equals(admitted.id())
                        || original != null && !original.equals(indexed.get())
                        || !nativePublicationEligible(offering.getURI(), expectedHead)) return false;
                original = indexed.get();
            }
            var originalAdmitted = inbox.envelope(original).orElseThrow();
            var old = journal.qualification(original).orElseThrow();
            var retained = currentQualification(old, originalAdmitted, registrationResources(originalAdmitted),
                    expectedHead, correlation);
            if (!qualified.identity().targets().equals(retained.identity().targets())
                    || !qualified.identity().contracts().equals(retained.identity().contracts())
                    || !qualified.identity().scope().equals(retained.identity().scope())
                    || !qualified.publication().digest().equals(retained.publication().digest())) return false;
            var oldConfirmation = journal.confirmation(original).orElseThrow();
            Runnable reuseAuthorize = () -> {
                authorize.run();
                requireReviewer(oldConfirmation.reviewerIssuer(), oldConfirmation.reviewerClient(),
                        oldConfirmation.reviewerSubject(), originalAdmitted,
                        registrationResources(originalAdmitted), retained.identity().scope(), correlation, null);
                security.govern(security.applicationPublisher(), Operation.PUBLISH,
                        registrationResources(originalAdmitted), correlation);
            };
            journal.reusePublishedTechnical(admitted.id(), original, expectedHead, reuseAuthorize);
            return true;
        } catch (IllegalStateException unavailable) { return false; }
        finally { assertions.close(); }
    }

    private static boolean covered(EnglishCatalogAssessment.TechnicalAssessment assessment,
            org.karabakom.engine.matching.MatchingInput.Category category, List<String> path) {
        return assessment.decisions().stream().anyMatch(decision ->
                decision.selector().category() == category && decision.selector().path().equals(path));
    }

    static void requireUniquePositionSelectors(NormalizedTechnicalContract.Operation operation) {
        var positions = java.util.stream.Stream.concat(operation.input().positions().stream(),
                operation.output().positions().stream()).toList();
        if (positions.stream().map(position -> List.of(position.direction().name(), position.selectorPath()))
                .distinct().count() != positions.size())
            throw new IllegalStateException("AMBIGUOUS_SELECTOR:" + operation.identity());
    }

    /** Compare selector components, category, direction and the retained source reference. */
    private static void requirePositionCoverage(EnglishCatalogAssessment.TechnicalAssessment assessment,
            String operation, NormalizedTechnicalContract.Position position) {
        String source = position.sourceSelector();
        var path = position.selectorPath();
        if (path.size() < 4 || !path.getFirst().equals("operations") || !path.get(1).equals(operation))
            throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + source);
        var category = position.direction() == NormalizedTechnicalContract.Direction.OUTPUT
                ? org.karabakom.engine.matching.MatchingInput.Category.OUTPUT
                : path.get(2).equals("parameters") || path.contains("properties")
                        ? org.karabakom.engine.matching.MatchingInput.Category.PARAMETER
                        : org.karabakom.engine.matching.MatchingInput.Category.INPUT;
        if (assessment.decisions().stream().noneMatch(decision ->
                decision.selector().path().equals(path) && decision.selector().category() == category))
            throw new IllegalStateException("INCOMPLETE_TARGET_COVERAGE:" + source);
    }

    /** Recheck a historical proposal against live ownership, authority and bounded candidate
     * competition. A changed global head alone does not invalidate an unchanged meaning. */
    private QualificationEvidence currentNativeQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Packet packet, Set<String> affected, UUID expectedHead, UUID correlation) {
        return currentQualification(qualification, inbox.envelope(qualification.registration()).orElseThrow(), affected, expectedHead, correlation,
                System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos());
    }

    private QualificationEvidence currentNativeQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Packet packet, Set<String> affected, UUID expectedHead, UUID correlation,
            long deadline) {
        return currentQualification(qualification, inbox.envelope(qualification.registration()).orElseThrow(), affected,
                expectedHead, correlation, deadline);
    }

    private QualificationEvidence currentQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Envelope admitted, Set<String> affected, UUID expectedHead, UUID correlation) {
        return currentQualification(qualification, admitted, affected, expectedHead, correlation,
                System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos());
    }

    private QualificationEvidence currentQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Envelope admitted, Set<String> affected, UUID expectedHead, UUID correlation,
            long deadline) {
        return currentQualification(qualification,admitted,affected,expectedHead,correlation,deadline,null);
    }

    private QualificationEvidence currentQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Envelope admitted, Set<String> affected, UUID expectedHead, UUID correlation,
            long deadline, ProviderReadBudget budget) {
        return currentQualification(qualification, admitted, affected, expectedHead, correlation,
                deadline, budget, false);
    }

    private QualificationEvidence currentQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Envelope admitted, Set<String> affected, UUID expectedHead, UUID correlation,
            long deadline, ProviderReadBudget budget, boolean intakeReplay) {
        return currentQualification(qualification, admitted, affected, expectedHead, correlation,
                deadline, budget, intakeReplay, null);
    }

    private QualificationEvidence currentQualification(RegistryJournal.Qualification qualification,
            RegistrationInbox.Envelope admitted, Set<String> affected, UUID expectedHead, UUID correlation,
            long deadline, ProviderReadBudget budget, boolean intakeReplay, PageContract page) {
        if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        if (!store.current().id().equals(expectedHead)) throw new IllegalStateException("STALE_SNAPSHOT");
        if (!qualification.state().equals("PENDING_CONFIRMATION")
                || !qualification.packetDigest().equals(admitted.digest())
                || !admitted.composition().equals(store.current().metadata().composition())
                || !currentPolicy(admitted, qualification.policy()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var historical = JsonParser.parseString(qualification.evidence());
        if (legacyPosition(historical)) throw new IllegalStateException("QUALIFICATION_STALE");
        QualificationEvidence retained;
        try { retained = REVIEW_JSON.fromJson(historical, QualificationEvidence.class); }
        catch (RuntimeException incompatible) { throw new IllegalStateException("QUALIFICATION_STALE", incompatible); }
        if (retained == null || retained.identity() == null || retained.identity().version() != 2
                || retained.publication() == null || retained.publication().triples() == null
                || !Objects.equals(retained.publication().digest(), digest(
                        retained.publication().triples().getBytes(StandardCharsets.UTF_8)))
                || retained.assessments() == null || retained.identity().targets() == null
                || !retained.identity().provider().equals(admitted.provider())
                || !retained.identity().packetDigest().equals(admitted.digest())
                || !retained.identity().composition().equals(admitted.composition())
                || !retained.identity().policy().equals(qualification.policy())
                || !retained.identity().evaluatedHead().equals(qualification.base())
                || !knownMatchingRevision(retained.identity().matchingPolicy())
                || !digest(REVIEW_JSON.toJson(retained.identity()).getBytes(StandardCharsets.UTF_8))
                        .equals(retained.digest()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        checkCorrectionAuthors(retained,admitted,affected,correlation);
        boolean pendingAssisted = assisted(retained) && journal.confirmation(admitted.id()).isEmpty();
        if (pendingAssisted) {
            verifyAuthority(retained.identity());
            if (retained.identity().authorityPin() != null) throw new IllegalStateException("QUALIFICATION_STALE");
            if (retained.identity().targets().stream().anyMatch(t -> t.assistance() != null && !t.assistance().ready()))
                throw new IllegalStateException("QUALIFICATION_STALE");
        }
        if (admitted.origin().equals("NATIVE")
                && retainedContainsGovernance(retained.publication().triples()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        security.requireSubmitter(admitted.issuer(), admitted.client(), admitted.provider(), affected);
        if (affected.stream().anyMatch(resource -> !admitted.provider().equals(owners.get(resource))))
            throw new SecurityException("RESOURCE_DENIED");
        var assessor = security.applicationAssessor();
        security.govern(assessor, Operation.VALIDATE, affected, correlation);
        for (String grant : retained.identity().scope())
            security.govern(assessor, Operation.READ, Set.of(grant), correlation);
        if (retained.identity().contracts().size() != retained.assessments().size())
            throw new IllegalStateException("QUALIFICATION_STALE");
        // A publication was fully reassessed before commit. Only its exact committed
        // snapshot can substitute for the original evaluation on a confirmed retry.
        // New decisions and interrupted first publication still require full assessment.
        var confirmation = intakeReplay ? journal.confirmation(admitted.id()) : Optional.<RegistryJournal.Confirmation>empty();
        boolean publishedReplay = confirmation.isPresent()
                && publishedAt(qualification,confirmation.get(),expectedHead);
        boolean pendingReplay = intakeReplay && confirmation.isEmpty();
        boolean unchanged = publishedReplay || MATCHING_REVISION.equals(retained.identity().matchingPolicy())
                && qualification.base().equals(expectedHead)
                && (pendingReplay || budget != null && !assisted(retained));
        var current = new ArrayList<AssociationTarget>();
        for (var pin : retained.identity().contracts()) {
            var old = retained.assessments().get(pin.binding());
            if (old == null || old.contract().completeness() != NormalizedTechnicalContract.Completeness.COMPLETE
                    || !old.contract().revision().equals(pin.revision())
                    || !old.contract().documentDigest().equals(pin.documentDigest())
                    || !pin.documentDigest().equals(admitted.digest()))
                throw new IllegalStateException("QUALIFICATION_STALE");
            if (old.contract().operations().stream()
                    .flatMap(op -> java.util.stream.Stream.concat(op.input().positions().stream(),
                            op.output().positions().stream()))
                    .anyMatch(position -> position.selectorPath() == null))
                throw new IllegalStateException("QUALIFICATION_STALE");
            old.contract().operations().forEach(SemanticRegistry::requireUniquePositionSelectors);
            var currentContract = currentContract(admitted, pin, affected, old.contract(), page);
            if (!currentContract.equals(old.contract()))
                throw new IllegalStateException("QUALIFICATION_STALE");
            if (unchanged) {
                if (budget != null) budget.examine();
                continue;
            }
            var evaluated = technicalAssessment.indexed(store, assessor, security, currentContract,
                    correlation, false, deadline);
            var assessment = evaluated.assessment();
            if (!assessment.vocabularySnapshot().equals(expectedHead))
                throw new IllegalStateException("STALE_SNAPSHOT");
            if (assessment.decisions().size() != MatchingSelectorAdapter.inputs(old.contract()).size())
                throw new IllegalStateException("QUALIFICATION_STALE");
            var assistedIndex = assisted(retained) ? evaluated.index() : null;
            for (var decision : assessment.decisions()) {
                var manual = manualFor(retained,decision.selector());
                if (manual != null) {
                    validateCorrection(manual.manual(),decision,evaluated.index(),admitted,affected,correlation);
                    current.add(manual);
                    continue;
                }
                if (assistedIndex != null) {
                    var assistedTarget = retained.identity().targets().stream().filter(t -> t.assistance() != null
                            && t.assistance().matches(pin.binding(),decision.selector())).findFirst().orElse(null);
                    if (assistedTarget != null) {
                        var proof = assistedTarget.assistance();
                        if (pendingAssisted && !SemanticCandidates.eligible(decision))
                            throw new IllegalStateException("QUALIFICATION_STALE");
                        SemanticCandidates.validate(assistedIndex,decision,proof);
                        if (!proof.selected().iri().equals(assistedTarget.canonical())
                                || !proof.selected().edition().equals(assistedTarget.edition()))
                            throw new IllegalStateException("QUALIFICATION_STALE");
                        if (assistedTarget.category().equals("CAPABILITY")
                                && !catalog.activeCapability(assessor,expectedHead,assistedTarget.canonical(),
                                        assistedTarget.edition(),correlation,budget))
                            throw new IllegalStateException("QUALIFICATION_STALE");
                        current.add(assistedTarget);
                        continue;
                    }
                }
                if (decision.outcome() != org.karabakom.engine.matching.DeterministicMatching.Outcome.STRONG_EVIDENCE
                        || decision.proposals().size() != 1 || !decision.rejected().isEmpty())
                    throw new IllegalStateException("QUALIFICATION_STALE");
                var candidate = decision.proposals().getFirst();
                if (decision.selector().category() == org.karabakom.engine.matching.MatchingInput.Category.CAPABILITY
                        && !catalog.activeCapability(assessor, expectedHead, candidate.concept(),
                                candidate.edition(), correlation, budget))
                    throw new IllegalStateException("QUALIFICATION_STALE");
                current.add(new AssociationTarget(decision.selector().category().name(),
                        decision.selector().path(), candidate.concept(), candidate.edition()));
            }
        }
        if (unchanged) {
            if (intakeReplay && (!store.currentHead(deadline).equals(expectedHead)
                    || pendingReplay && journal.confirmation(admitted.id()).isPresent()))
                throw new IllegalStateException("STALE_SNAPSHOT");
            return retained;
        }
        current.sort(Comparator.comparing(AssociationTarget::category)
                .thenComparing(target -> REVIEW_JSON.toJson(target.selector())));
        if (!current.equals(retained.identity().targets()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        try { requireCanonicalUniqueness(retained, expectedHead, correlation, deadline); }
        catch (IllegalStateException raced) {
            String code = Objects.toString(raced.getMessage(),"");
            if (code.equals("STALE_SNAPSHOT") || code.startsWith("PERSISTENCE_")
                    || code.startsWith("DISCOVERY_") || code.equals("SERVICE_SHUTDOWN")
                    || code.equals("AUDIT_UNAVAILABLE")) throw raced;
            throw new IllegalStateException("QUALIFICATION_STALE", raced);
        } catch (SecurityException incomplete) {
            if ("AUDIT_UNAVAILABLE".equals(incomplete.getMessage())) throw incomplete;
            throw new IllegalStateException("QUALIFICATION_STALE", incomplete);
        }
        if (!store.currentHead(deadline).equals(expectedHead)) throw new IllegalStateException("STALE_SNAPSHOT");
        return retained;
    }

    static boolean legacyPosition(com.google.gson.JsonElement element) {
        if (element == null || element.isJsonNull()) return false;
        if (element.isJsonArray()) {
            for (var member : element.getAsJsonArray()) if (legacyPosition(member)) return true;
        } else if (element.isJsonObject()) {
            var object = element.getAsJsonObject();
            if (object.has("sourceSelector") && object.has("direction") && object.has("identity")
                    && (!object.has("selectorPath") || !object.get("selectorPath").isJsonArray())) return true;
            for (var member : object.entrySet()) if (legacyPosition(member.getValue())) return true;
        }
        return false;
    }

    // Compile one closed review packet per offering. Original bytes stay on the
    // admission. Current evidence must reproduce the same projection before approval.
    private RegistryJournal.OfferingBatch prepareReviews(RegistryJournal.OfferingBatch batch,
            RegistrationInbox.Envelope admitted, UUID base, String policyId, Set<String> grants,
            List<TechnicalPin> pins, List<AssociationTarget> targets,
            Map<String,EnglishCatalogAssessment.TechnicalAssessment> evidence, Model nativeModel,
            List<String> bindings) {
        var proposals = new HashMap<UUID,String>();
        var links = new ArrayList<RegistryJournal.OfferingLink>();
        var proofs = new TreeMap<>(batch.evidence());
        var nativeGroups = new HashMap<String,List<String>>();
        if (nativeModel != null)
            for (var member : OfferingFingerprint.nativeMembers(admitted,nativeModel,bindings))
                nativeGroups.put(member.selector(),member.operations());
        var gson = new com.google.gson.Gson();
        for (var link : batch.members()) {
            if (!"ACCEPTANCE".equals(link.outcome())) { links.add(link); continue; }
            var operations = nativeModel == null ? List.of(link.selector()) : nativeGroups.get(link.selector());
            var selected = targets.stream().filter(t -> operations.contains(t.selector().get(1))).toList();
            var local = new TreeMap<String,EnglishCatalogAssessment.TechnicalAssessment>();
            var contracts = new ArrayList<TechnicalPin>();
            for (var pin : pins) {
                if (nativeModel != null && !operations.contains(pin.binding())) continue;
                contracts.add(pin);
                var item = evidence.get(pin.binding());
                local.put(pin.binding(),new EnglishCatalogAssessment.TechnicalAssessment(
                        nativeModel == null ? selectedContract(item.contract(),link.selector()) : item.contract(),
                        base,item.decisions().stream().filter(d -> operations.contains(d.selector().path().get(1))).toList()));
            }
            var identity = new AssociationIdentity(2,admitted.provider(),admitted.digest(),admitted.composition(),
                    policyId,MATCHING_REVISION,base,List.copyOf(new TreeSet<>(grants)),contracts,selected,null);
            String digest = digest(gson.toJson(identity).getBytes(StandardCharsets.UTF_8));
            var candidate = new QualificationEvidence(identity,digest,local,null);
            String key = OfferingFingerprint.hash("review-v1",link.offeringId(),link.revisionId(),link.assessmentId(),
                    admitted.client(),admitted.subject(),policyId,selected);
            var bytes = java.nio.ByteBuffer.wrap(HexFormat.of().parseHex(key));
            UUID review = new UUID(bytes.getLong(),bytes.getLong());
            if (journal.qualification(review).isEmpty()) {
                try (var compiled = new SemanticPublicationCompiler().compile(admitted,candidate,link.revisionId())) {
                    requirePublicationOwnership(admitted,compiled.assertions());
                    var retained = new QualificationEvidence(identity,digest,local,retainedPublication(compiled.assertions()));
                    String json = gson.toJson(retained);
                    if (json.length() > 1048576) throw new IllegalStateException("EVIDENCE_LIMIT");
                    proposals.put(review,json);
                } catch (IllegalArgumentException | IllegalStateException invalid) {
                    String reason = "EVIDENCE_LIMIT".equals(invalid.getMessage()) ? "EVIDENCE_LIMIT" : "PUBLICATION_VALIDATION_FAILED";
                    var proof = JsonParser.parseString(proofs.get(link.offeringId())).getAsJsonObject();
                    proof.addProperty("outcome","TRIAGE");
                    proof.addProperty("reason",reason);
                    proofs.put(link.offeringId(),proof.toString());
                    links.add(new RegistryJournal.OfferingLink(link.offeringId(),link.selector(),link.revisionId(),
                            link.bindings(),link.assessmentId(),link.reused(),"TRIAGE",reason));
                    continue;
                }
            }
            links.add(new RegistryJournal.OfferingLink(link.offeringId(),link.selector(),link.revisionId(),
                    link.bindings(),link.assessmentId(),link.reused(),link.outcome(),null,review));
        }
        return new RegistryJournal.OfferingBatch(batch.providerId(),links,batch.matches(),proofs,proposals,batch.selectors(),batch.corrections());
    }

    private static NormalizedTechnicalContract selectedContract(NormalizedTechnicalContract full, String selector) {
        var contract = OfferingQualification.eligible(full,new HashSet<>());
        if (contract.completeness() != NormalizedTechnicalContract.Completeness.COMPLETE)
            throw new IllegalStateException("QUALIFICATION_STALE");
        var selected = contract.operations().stream().filter(op -> op.identity().equals(selector)).toList();
        if (selected.size() != 1) throw new IllegalStateException("QUALIFICATION_STALE");
        var metadata = contract.technical();
        var document = JsonParser.parseString(metadata.contractJson()).getAsJsonObject();
        document.getAsJsonObject("operations").keySet().removeIf(key -> !key.equals(selector));
        var scoped = new TechnicalMetadata(metadata.description(),metadata.providerDescription(),
                metadata.operations().stream().filter(op -> op.key().equals(selector)).toList(),document.toString());
        return new NormalizedTechnicalContract(contract.origin(),contract.source(),contract.documentDigest(),
                contract.revision(),scoped,selected,List.of(),contract.completeness());
    }

    // One immutable parse per repeated OpenAPI document, scoped to a single list read.
    // No grants, selected operations or qualification decisions are reused.
    private static final class PageContract {
        private NormalizedTechnicalContract parsed;

        NormalizedTechnicalContract normalize(IntegrationAdapter adapter, ContractSource source,
                RegistrationInbox.Envelope admitted, byte[] verified) {
            if (parsed == null || !source.equals(parsed.source()) || !admitted.revision().equals(parsed.revision())
                    || !admitted.digest().equals(parsed.documentDigest()))
                parsed = adapter.normalizeContract(source, admitted.revision(), verified);
            return parsed;
        }
    }

    private NormalizedTechnicalContract currentContract(RegistrationInbox.Envelope admitted, TechnicalPin pin,
            Set<String> affected, NormalizedTechnicalContract retained) {
        return currentContract(admitted, pin, affected, retained, null);
    }

    private NormalizedTechnicalContract currentContract(RegistrationInbox.Envelope admitted, TechnicalPin pin,
            Set<String> affected, NormalizedTechnicalContract retained, PageContract page) {
        if (admitted.origin().equals("NATIVE")) {
            var packet = inbox.pending(admitted.id()).orElseThrow().packet();
            if (!digest(Base64.getDecoder().decode(packet.payloadBase64())).equals(admitted.digest()))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            return retained;
        }
        if (!Set.of("OPENAPI", "MCP", "A2A").contains(admitted.origin()))
            throw new IllegalStateException("UNSUPPORTED_ORIGIN");
        var registration = inbox.requireTechnical(admitted.id()).registration();
        if (!affected.equals(Set.of(registration.resource()))
                || !registration.source().toString().equals(admitted.source()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var source = REVIEW_JSON.fromJson(registration.configuration(), ContractSource.class);
        var grant = (java.util.function.Supplier<String>) () -> {
            security.requireImporter(admitted.issuer(), admitted.client(), admitted.provider(), affected);
            if (!admitted.provider().equals(owners.get(registration.resource())))
                throw new SecurityException("RESOURCE_DENIED");
            return REVIEW_JSON.toJson(List.of(admitted.issuer(), admitted.provider()));
        };
        var imports = (ImportStorage) store;
        imports.requireConfiguration(grant, source.id(), registration.configuration());
        var acquisition = new org.karabakom.registry.acquisition.AuthorizedAcquisition(imports, security,
                List.of(new org.karabakom.registry.acquisition.AuthorizedAcquisition.Assignment(
                        admitted.provider(), source)));
        byte[] bytes = acquisition.verifiedOriginal(grant, source, registration.attempt(), admitted.digest());
        if (!digest(bytes).equals(admitted.digest())) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        org.karabakom.integration.IntegrationAdapter adapter = switch (admitted.origin()) {
            case "OPENAPI" -> new OpenApiAdapter("2".equals(source.adapter().version()));
            case "MCP" -> new org.karabakom.integration.McpCatalogAdapter();
            case "A2A" -> new org.karabakom.integration.A2aCardAdapter();
            default -> throw new IllegalStateException("UNSUPPORTED_ORIGIN");
        };
        var contract = Set.of("A2A", "MCP").contains(admitted.origin())
                ? acquisition.supplementedCard(grant, source,
                        registration.attempt(), admitted.revision(), admitted.digest())
                : page == null ? adapter.normalizeContract(source, admitted.revision(), bytes)
                : page.normalize(adapter, source, admitted, bytes);
        if (!pin.binding().equals(source.id() + "/" + admitted.revision())
                || !pin.revision().equals(contract.revision())
                || !pin.documentDigest().equals(contract.documentDigest()))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var selector = journal.reviewSelector(admitted.id());
        return selector.isEmpty() ? contract : selectedContract(contract,selector.get());
    }

    // Earlier assisted evidence recorded enterprise grants but could omit the standard
    // vocabulary used by deterministic positions in the same complete proposal.
    private static List<String> reviewerScope(QualificationEvidence evidence) {
        var scope = evidence.identity().scope();
        String standard = "urn:karabakom:catalog:standard-read";
        if (!assisted(evidence) || scope.contains(standard)) return scope;
        var complete = new ArrayList<>(scope);
        complete.add(standard);
        return complete;
    }

    private record PendingReview(RegistrationInbox.Envelope admitted, RegistryJournal.Qualification qualification,
            QualificationEvidence evidence, java.util.function.Consumer<Operation> authorize, String received) {
        void release() { authorize.accept(Operation.READ); }
    }

    private PendingReview pendingReview(ResourceServer.Principal caller, UUID id, UUID head, UUID correlation,
            ProviderReadBudget budget, PageContract page) {
        budget.examine();
        var admitted = inbox.envelope(id).orElseThrow();
        var affected = registrationResources(admitted, budget);
        security.govern(caller, Operation.READ, affected, correlation);
        var q = journal.qualification(id).filter(v -> "PENDING_CONFIRMATION".equals(v.state())).orElseThrow();
        if (journal.confirmation(id).isPresent()
                || journal.latest(id).filter(d -> Set.of("PUBLISHED","REJECTED").contains(d.state())).isPresent()
                || journal.previouslyRejected(q, budget) || journal.needsIntent(id, budget))
            throw new NoSuchElementException();
        var evidence = currentQualification(q, admitted, affected, head, correlation, budget.deadline(), budget, false, page);
        var read = reviewAccess(caller, admitted, affected, evidence, correlation);
        var intent = journal.intent(id).orElse(null);
        if (intent != null && intent.predecessorRegistration() != null
                && !journal.activePredecessor(intent.predecessorRegistration(),intent.predecessorPublication()))
            throw new NoSuchElementException();
        var prior = comparisonAccess(caller,id,correlation,null);
        java.util.function.Consumer<Operation> authorize = action -> {
            if (assisted(evidence)) verifyAuthority(evidence.identity());
            read.accept(action);
            prior.accept(action);
        };
        authorize.accept(Operation.READ);
        var received = admitted.origin().equals("NATIVE") ? inbox.pending(id).orElseThrow().received()
                : inbox.technical(id).orElseThrow().received();
        return new PendingReview(admitted,q,evidence,authorize,received.toString());
    }

    private Map<String,Object> summary(PendingReview review) {
        var admitted = review.admitted();
        var result = new LinkedHashMap<String,Object>();
        result.put("registration",admitted.id());
        result.put("qualificationRevision",review.qualification().id());
        result.put("associationDigest",review.evidence().digest());
        journal.reviewSelector(admitted.id()).ifPresent(selector -> result.put("offeringSelector",selector));
        var targets = review.evidence().identity().targets();
        long count = targets.stream().filter(target -> target.assistance() != null).count();
        if (count > 0) result.put("assisted",true);
        result.put("assistedCount",count);
        long manual = targets.stream().filter(t -> t.manual() != null).count();
        if (manual > 0) result.put("manualCount",manual);
        result.put("deterministicCount",targets.size()-count-manual);
        result.put("provider",admitted.provider());
        result.put("origin",admitted.origin());
        result.put("received",review.received());
        result.put("effect",journal.intent(admitted.id()).map(RegistryJournal.Intent::effect).orElse("FIRST"));
        if (!admitted.origin().equals("NATIVE")) result.put("revision",admitted.revision());
        return result;
    }

    private static int bounded(String value, int minimum, int maximum) {
        if (!value.matches("[0-9]{1,7}")) throw new IllegalArgumentException("INVALID_FILTER");
        int parsed = Integer.parseInt(value);
        if (parsed < minimum || parsed > maximum) throw new IllegalArgumentException("INVALID_FILTER");
        return parsed;
    }

    private record ExceptionReview(Map<String,Object> summary, Runnable release, List<String> codes,
            com.google.gson.JsonArray issues, String diagnostic, JsonObject checks) {}

    private ExceptionReview exceptionReview(ResourceServer.Principal caller, UUID id, UUID correlation,
            ProviderReadBudget budget, boolean detail) {
        var q = journal.qualification(id).filter(v -> Set.of("EXCEPTION_TRIAGE","OFFERING_RESULTS")
                .contains(v.state())).orElseThrow();
        var admitted = inbox.envelope(id).orElseThrow();
        var scope = new HashSet<>(registrationResources(admitted, budget));
        if (scope.isEmpty() || caller.administrator()) throw new NoSuchElementException();
        scope.add("urn:karabakom:catalog:standard-read");
        Runnable release = () -> security.govern(caller, Operation.READ, scope, correlation);
        release.run();
        if (!admitted.composition().equals(store.current().metadata().composition())
                || !admitted.digest().equals(q.packetDigest()) || journal.confirmation(id).isPresent()
                || journal.latest(id).filter(d -> Set.of("PUBLISHED","REJECTED").contains(d.state())).isPresent())
            throw new NoSuchElementException();
        var evidence = JsonParser.parseString(q.evidence()).getAsJsonObject();
        if (evidence.has("assistedScope"))
            for (var grant : evidence.getAsJsonArray("assistedScope")) scope.add(grant.getAsString());
        boolean mixed = "OFFERING_RESULTS".equals(q.state());
        if (mixed && (!evidence.has("triage") || evidence.get("triage").getAsInt() <= 0))
            throw new NoSuchElementException();
        String diagnostic = mixed ? "OFFERING_TRIAGE" : evidence.get("diagnostic").getAsString();
        var codes = new ArrayList<String>();
        var issues = evidence.has("issues") ? evidence.getAsJsonArray("issues") : new com.google.gson.JsonArray();
        for (var element : issues) {
            budget.examine();
            var issue = element.getAsJsonObject();
            codes.add(issue.get("code").getAsString());
            for (var meaning : issue.getAsJsonArray("meanings")) {
                budget.examine();
                scope.add(meaning.getAsJsonObject().get("grant").getAsString());
            }
        }
        release.run();
        boolean nativeOrigin = admitted.origin().equals("NATIVE");
        var summary = new LinkedHashMap<String,Object>();
        summary.put("registration", id);
        summary.put("qualificationRevision", q.id());
        summary.put("provider", admitted.provider());
        summary.put("origin", admitted.origin());
        if (!nativeOrigin) summary.put("revision", admitted.revision());
        summary.put("received", nativeOrigin ? inbox.pending(id).orElseThrow().received().toString()
                : inbox.technical(id).orElseThrow().received().toString());
        if (!issues.isEmpty()) summary.put("count",issues.size());
        else codes.add(diagnostic);
        summary.put("category",codes.getFirst());
        summary.put("severity","BLOCKING");
        if (evidence.has("triage") && evidence.has("acceptance")) {
            summary.put("triageCount",evidence.get("triage").getAsInt());
            summary.put("acceptanceCount",evidence.get("acceptance").getAsInt());
        }
        if (detail && !summary.containsKey("triageCount")) {
            try {
                budget.examine();
                var first = journal.offeringPage(id,null,0);
                if (first.total() == 1 && "TRIAGE".equals(first.items().getFirst().outcome())) {
                    summary.put("triageCount",1);
                    summary.put("acceptanceCount",0);
                }
            } catch (NoSuchElementException missing) {
                // Older receipts and failures before extraction have no offering view.
            }
        }
        if (detail && caller.human() && summary.containsKey("triageCount")) {
            try {
                Runnable manage = () -> requireReviewer(caller.issuer(),caller.client(),caller.subject(),admitted,
                        scope,List.of(),correlation,caller);
                manage.run();
                summary.put("canManageOfferings",true);
                release = manage;
            } catch (SecurityException denied) {
                if ("AUDIT_UNAVAILABLE".equals(denied.getMessage())) throw denied;
            }
        }
        if (evidence.has("work")) {
            String work = evidence.get("work").getAsString();
            var worker = assistance;
            if (worker == null || !worker.active(id)) {
                if (work.equals("DISPATCHED")) work = "DELIVERY_UNKNOWN";
                if (work.equals("QUEUED")) {
                    String pin = evidence.has("authorityPin") ? evidence.get("authorityPin").getAsString() : null;
                    work = worker != null && worker.enabled() && Objects.equals(pin,authorityPin(worker))
                            ? "AWAITING_REPLAY" : "AUTHORIZATION_REQUIRED";
                }
            }
            summary.put("assistanceStatus",work);
            summary.put("recoverable",Set.of("INFRASTRUCTURE_FAILURE","AWAITING_REPLAY").contains(work));
        }
        summary.put("group",switch (Objects.toString(summary.get("assistanceStatus"),"")) {
            case "QUEUED","DISPATCHED" -> "PROGRESS";
            case "METADATA_RESTRICTED","INFRASTRUCTURE_FAILURE","AWAITING_REPLAY","DELIVERY_UNKNOWN","AUTHORIZATION_REQUIRED" -> "SERVICE";
            default -> "BUSINESS";
        });
        return new ExceptionReview(summary,release,codes,issues,diagnostic,evidence.getAsJsonObject("checks"));
    }

    // English-3 may supply a label only. Read comments from the exact authorized
    // enterprise graph on demand, never by label or from a newer catalog edition.
    private List<String> meaning(TriageIssue.Meaning candidate, ProviderReadBudget budget) {
        budget.examine();
        String definition = Objects.toString(candidate.definition(),"");
        if (definition.isBlank() && candidate.edition() != null
                && candidate.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
            var graph = store.definition(candidate.edition());
            try {
                var comment = graph.getResource(candidate.concept()).getProperty(org.apache.jena.vocabulary.RDFS.comment);
                if (comment != null && comment.getObject().isLiteral()) definition = comment.getString();
            } finally { graph.close(); }
        }
        return List.of(Objects.toString(candidate.label(),""),definition);
    }

    private Map<String,Object> exceptionSection(ResourceServer.Principal caller, UUID head, Map<String,String> request,
            UUID correlation, ProviderReadBudget budget, List<Runnable> releaseChecks, int size) {
        ExceptionReview review;
        try {
            review = exceptionReview(caller,UUID.fromString(request.get("registration")),correlation,budget,true);
        } catch (SecurityException | NoSuchElementException denied) {
            if ("AUDIT_UNAVAILABLE".equals(denied.getMessage())) throw denied;
            throw new SecurityException("RESOURCE_DENIED");
        }
        if (!review.summary().get("qualificationRevision").toString().equals(request.get("qualificationRevision")))
            throw new IllegalStateException("QUALIFICATION_STALE");
        releaseChecks.add(review.release());
        var result = new LinkedHashMap<>(review.summary());
        result.put("head",head);
        if ("validation".equals(request.get("section"))) {
            var checks = QualificationChecks.exception(review.diagnostic(),review.codes(),!review.issues().isEmpty());
            if (review.checks() != null) {
                for (String gate : List.of("coverage","matching","dependencies"))
                    if (new com.google.gson.JsonPrimitive("NOT_EXECUTED").equals(review.checks().get(gate)))
                        checks.putIfAbsent(gate,"NOT_EXECUTED");
            }
            result.put("checks",checks);
        } else {
            int count = review.codes().size();
            int offset = bounded(request.getOrDefault("offset","0"),0,count);
            int end = Math.min(offset + size,count);
            var items = new ArrayList<Map<String,?>>();
            var gson = new com.google.gson.Gson();
            for (int index = offset; index < end; index++) {
                budget.examine();
                var issue = review.issues().isEmpty()
                        ? new TriageIssue(review.diagnostic(),"",List.of(),"",List.of())
                        : gson.fromJson(review.issues().get(index),TriageIssue.class);
                var item = new LinkedHashMap<String,Object>(Map.of("code",issue.code(),"contract",issue.contract(),"path",issue.path(),
                        "category",issue.category(),"operation",Objects.toString(issue.operation(),""),"meanings",issue.meanings().stream()
                                .map(m -> meaning(m,budget)).toList()));
                if (issue.assistance() != null) {
                    item.put("matchingSource","AI");
                    item.put("assistance",issue.assistance());
                    item.put("description",issue.description());
                }
                items.add(item);
            }
            result.put("items",items);
            result.put("more",end < count);
        }
        return result;
    }

    @Override public Object approvals(ResourceServer.Principal caller, Map<String,String> request, UUID correlation,
            ProviderReadBudget budget) {
        if (!caller.human()) throw new SecurityException("RESOURCE_DENIED");
        security.govern(caller,Operation.READ,Set.of(),correlation);
        int size = bounded(request.getOrDefault("pageSize","16"),1,64);
        try {
            var releaseChecks = new ArrayList<Runnable>();
            Map<String,?> page = journal.readApprovals(budget, () -> {
                UUID head = store.currentHead(budget.deadline());
                if (request.containsKey("head") && !head.toString().equals(request.get("head")))
                    throw new IllegalStateException("STALE_SNAPSHOT");
                boolean triage = "triage".equals(request.get("queue"));
                var source = request.get("matchSource");
                var group = request.get("group");
                if (source != null && (triage || !Set.of("AUTOMATIC","ASSISTED","MIXED","MANUAL").contains(source))
                        || group != null && (!triage || !Set.of("BUSINESS","SERVICE","PROGRESS").contains(group))
                        || (source != null || group != null) && request.containsKey("registration"))
                    throw new IllegalArgumentException("INVALID_FILTER");
                if (request.containsKey("registration")) {
                    if (triage) return exceptionSection(caller,head,request,correlation,budget,releaseChecks,size);
                    var review = pendingReview(caller, UUID.fromString(request.get("registration")), head, correlation, budget, null);
                    if (!review.qualification().id().toString().equals(request.get("qualificationRevision"))
                            || !review.evidence().digest().equals(request.get("associationDigest")))
                        throw new IllegalStateException("QUALIFICATION_STALE");
                    var result = reviewSection(caller, review, request, size, correlation, budget, head);
                    result.put("head",head);
                    releaseChecks.add(() -> {
                        review.release();
                        // Action grants may change independently of READ and the semantic head.
                        if (Boolean.TRUE.equals(result.get("canApprove"))
                                || Boolean.TRUE.equals(result.get("canConfirmAssisted")))
                            review.authorize().accept(Operation.APPROVE);
                        if (Boolean.TRUE.equals(result.get("canReject")))
                            review.authorize().accept(Operation.REJECT);
                    });
                    budget.checkpoint();
                    return result;
                }
                var query = request.getOrDefault("query","").strip().toLowerCase(Locale.ROOT);
                var origin = request.get("origin");
                var after = request.containsKey("after") ? UUID.fromString(request.get("after")) : null;
                var from = java.time.Instant.parse(request.getOrDefault("from","0001-01-01T00:00:00Z"));
                var until = java.time.Instant.parse(request.getOrDefault("until","9999-12-31T00:00:00Z"));
                if (query.length() > 128 || !until.isAfter(from)
                        || origin != null && !Set.of("NATIVE","OPENAPI","MCP","A2A").contains(origin))
                    throw new IllegalArgumentException("INVALID_FILTER");
                record Candidate(Map<String,Object> summary, Runnable release) {}
                var selected = new TreeMap<UUID,Candidate>();
                var contract = new PageContract();
                var ids = journal.pendingPage(triage ? "TRIAGE_QUEUE" : "PENDING_CONFIRMATION", after,size+1,id -> {
                    var entry = inbox.envelope(id).orElseThrow();
                    if (origin != null && !origin.equals(entry.origin())
                            || !entry.provider().toLowerCase(Locale.ROOT).contains(query)) return false;
                    if (request.containsKey("from") || request.containsKey("until")) {
                        var received = entry.origin().equals("NATIVE") ? inbox.pending(id).orElseThrow().received()
                                : inbox.technical(id).orElseThrow().received();
                        if (received.isBefore(from) || !received.isBefore(until)) return false;
                    }
                    try {
                        if (triage) {
                            var failure = exceptionReview(caller,id,correlation,budget,false);
                            if (group != null && !group.equals(failure.summary().get("group"))
                                    || !"BLOCKING".equals(request.getOrDefault("severity","BLOCKING"))
                                    || request.containsKey("category") && !failure.codes().contains(request.get("category"))) return false;
                            selected.put(id,new Candidate(failure.summary(),failure.release()));
                            if (selected.size() > size + 1) selected.pollLastEntry();
                            return true;
                        }
                        var review = pendingReview(caller,id,head,correlation,budget,contract);
                        var row = summary(review);
                        if (source != null) {
                            boolean automatic = ((Number)row.get("deterministicCount")).longValue() > 0;
                            boolean assisted = ((Number)row.get("assistedCount")).longValue() > 0;
                            if (!source.equals(row.containsKey("manualCount") ? "MANUAL" : automatic ? assisted ? "MIXED" : "AUTOMATIC" : assisted ? "ASSISTED" : ""))
                                return false;
                        }
                        selected.put(id,new Candidate(row, review::release));
                        if (selected.size() > size + 1) selected.pollLastEntry();
                        return true;
                    } catch (NoSuchElementException absent) { return false; }
                    catch (SecurityException | IllegalStateException unavailable) {
                        if (Set.of("QUALIFICATION_STALE","RESOURCE_DENIED","INSUFFICIENT_PERMISSION",
                                "STALE_REVISION","STALE_IMPORT_CONTEXT").contains(Objects.toString(unavailable.getMessage(),"")))
                            return false;
                        throw unavailable;
                    }
                }, budget);
                var items = new ArrayList<Map<String,Object>>();
                for (var review : selected.values()) {
                    budget.examine();
                    releaseChecks.add(review.release());
                    if (items.size() < size) items.add(review.summary());
                }
                security.govern(caller,Operation.READ,Set.of(),correlation);
                return Map.of("items",items,"head",head,"more",ids.size()>size);
            });
            // A live grant can change without advancing the semantic head. Release outside the read snapshot.
            for (var check : releaseChecks) {
                budget.checkpoint();
                check.run();
            }
            security.govern(caller,Operation.READ,Set.of(),correlation);
            if (!store.currentHead(budget.deadline()).equals(page.get("head")))
                throw new IllegalStateException("STALE_SNAPSHOT");
            budget.checkpoint();
            return page;
        } catch (java.time.format.DateTimeParseException invalid) {
            throw new IllegalArgumentException("INVALID_FILTER");
        } catch (IllegalStateException failure) {
            if ("DISCOVERY_TIMEOUT".equals(failure.getMessage())) throw new IllegalStateException("PROVIDER_READ_TIMEOUT");
            throw failure;
        }
    }

    private boolean permitted(PendingReview review, Operation action) {
        try {
            review.authorize().accept(action);
            return true;
        } catch (SecurityException denied) {
            if ("AUDIT_UNAVAILABLE".equals(denied.getMessage())) throw denied;
            return false;
        }
    }

    private record ReviewItem(String category, List<String> selector, String description, String direction,
            NormalizedTechnicalContract.Position position, String canonical, String edition,
            String binding, String revision, String documentDigest, String invocation,
            Map<String,String> attributes, SemanticClassification.Evidence assistance,
            String label, String definition, String providerDescription, UUID overrideVersion) {}

    private static Map<List<String>,ReviewItem> reviewItems(QualificationEvidence evidence, ProviderReadBudget budget) {
        var rows = new LinkedHashMap<List<String>,ReviewItem>();
        for (var pin : evidence.identity().contracts()) {
            var assessment = evidence.assessments().get(pin.binding());
            var operations = new HashMap<String,NormalizedTechnicalContract.Operation>();
            var positions = new HashMap<List<String>,NormalizedTechnicalContract.Position>();
            for (var op : assessment.contract().operations()) {
                budget.examine();
                operations.put(op.identity(),op);
                for (var side : List.of(op.input(),op.output())) for (var position : side.positions()) {
                    budget.examine();
                    positions.put(position.selectorPath(),position);
                }
            }
            for (var decision : assessment.decisions()) {
                budget.examine();
                var selector = decision.selector().path();
                AssociationTarget concept;
                var override = manualFor(evidence,decision.selector());
                if (override != null) concept = override;
                else if (SemanticCandidates.resolved(decision)) {
                    var proposal = decision.proposals().getFirst();
                    concept = new AssociationTarget(decision.selector().category().name(),selector,
                            proposal.concept(),proposal.edition());
                } else {
                    concept = evidence.identity().targets().stream().filter(target -> target.assistance() != null
                            && target.assistance().matches(pin.binding(),decision.selector())).findFirst().orElseThrow();
                }
                var position = positions.get(selector);
                var category = decision.selector().category().name();
                var key = new ArrayList<String>();
                var operation = operations.get(selector.get(1));
                key.add(assessment.contract().origin().name());
                key.add(operation.attributes().getOrDefault("stableBinding",operation.identity()));
                key.add(category);
                key.addAll(selector.subList(2,selector.size()));
                var item = new ReviewItem(category,selector,operation.description(),
                        position == null ? category : position.direction().name(),position,concept.canonical(),
                        concept.edition(),pin.binding(),pin.revision(),pin.documentDigest(),
                        operation.invocationBinding(),operation.attributes(),concept.assistance(),
                        override == null && concept.assistance() == null ? decision.proposals().getFirst().label() : null,
                        override == null && concept.assistance() == null ? decision.proposals().getFirst().definition() : null,
                        position == null ? operation.description() : decision.selector().technical().description(),
                        override == null ? null : override.manual().id());
                if (rows.put(key,item) != null) throw new IllegalStateException("QUALIFICATION_STALE");
            }
        }
        return rows;
    }

    private Map<String,Object> describeItem(ReviewItem item, ProviderReadBudget budget) {
        budget.examine();
        var result = new LinkedHashMap<String,Object>();
        result.put("contract",item);
        result.put("matchingSource",item.overrideVersion() != null ? "MANUAL" : item.assistance() == null ? "ENGLISH_3" : "AI");
        if (item.label() != null) result.put("label",item.label());
        if (item.definition() != null) result.put("definition",item.definition());
        if (item.assistance() != null) {
            result.put("label",item.assistance().selected().label());
            result.put("definition",item.assistance().selected().definition());
        }
        if (!item.category().equals("CAPABILITY")) {
            var name = item.attributes().getOrDefault("name",item.attributes().get("operationId"));
            if (name != null) result.put("operation", name);
        }
        if (item.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
            var definition = store.definition(item.edition());
            try {
                var concept = definition.getResource(item.canonical());
                var label = concept.getProperty(org.apache.jena.vocabulary.RDFS.label);
                var comment = concept.getProperty(org.apache.jena.vocabulary.RDFS.comment);
                if (label != null) result.put("label",label.getString());
                if (comment != null) result.put("definition",comment.getString());
            } finally { definition.close(); }
        }
        return result;
    }

    // A receipt binds the reviewer and proposal snapshot. It proves neither traversal nor continuing authority.
    // Losing an ephemeral receipt only requires restarting the review.
    private volatile boolean assistedReview;

    /** Isolated qualification only. No production factory may issue inspection
     * receipts until the reviewer interface and integrated gates are accepted. */
    void isolatedAssistedReview() { assistedReview = true; }

    private record Inspection(String issuer, String client, String subject, UUID registration,
            UUID revision, String digest, UUID head, int next) {
        Inspection atOffset(int offset) {
            return new Inspection(issuer,client,subject,registration,revision,digest,head,offset);
        }
    }
    private record Receipt(Inspection pin, long issued) {}
    private final LinkedHashMap<UUID,Receipt> inspections = new LinkedHashMap<>();

    private static Inspection inspection(ResourceServer.Principal caller, UUID registration,
            UUID revision, String digest, UUID head, int next) {
        return new Inspection(caller.issuer(),caller.client(),caller.subject(),registration,revision,digest,head,next);
    }

    private UUID advanceInspection(UUID token, Inspection expected, Inspection next) {
        synchronized (inspections) {
            long now = System.nanoTime();
            if (expected != null) {
                var receipt = inspections.get(token);
                // Paging checks the cursor. Confirmation binds the full revision regardless of cursor.
                if (receipt == null || !expected.equals(next == null
                        ? receipt.pin().atOffset(expected.next()) : receipt.pin())
                        || now-receipt.issued() >= java.util.concurrent.TimeUnit.MINUTES.toNanos(15))
                    throw new IllegalStateException("QUALIFICATION_STALE");
                inspections.remove(token);
            }
            if (next == null) return null;
            if (inspections.size() >= 256) inspections.pollFirstEntry();
            var issued = UUID.randomUUID();
            inspections.put(issued,new Receipt(next,now));
            return issued;
        }
    }

    private Map<String,Object> reviewSection(ResourceServer.Principal caller, PendingReview review,
            Map<String,String> request, int size, UUID correlation, ProviderReadBudget budget, UUID head) {
        var result = summary(review);
        var evidence = review.evidence();
        var intent = journal.intent(review.admitted().id()).orElse(null);
        var section = request.getOrDefault("section","overview");
        if (!Set.of("overview","proposal","changes","evidence","validation").contains(section))
            throw new IllegalArgumentException("INVALID_FILTER");
        boolean assisted = assisted(evidence);
        boolean eligible = (!assisted || assistedReview) && permitted(review,Operation.APPROVE)
                && evidence.identity().targets().stream().map(AssociationTarget::manual).filter(Objects::nonNull)
                .noneMatch(author -> security.sameActor(author.issuer(),author.client(),author.subject(),
                        caller.issuer(),caller.client(),caller.subject()));
        boolean approve = !assisted && eligible;
        if (assisted) result.put("canConfirmAssisted",eligible);
        QualificationEvidence previous = null;
        if (intent != null) {
            if (intent.predecessorRegistration() != null) {
                result.put("predecessorRegistration",intent.predecessorRegistration());
                result.put("predecessorPublication",intent.predecessorPublication());
                var prior = inbox.envelope(intent.predecessorRegistration()).orElseThrow();
                if (!prior.origin().equals("NATIVE")) result.put("predecessorRevision",prior.revision());
            }
            UUID old = intent.correctionOf() != null ? intent.correctionOf() : intent.predecessorRegistration();
            if (old != null) {
                var prior = inbox.envelope(old).orElseThrow();
                var q = journal.qualification(old).orElseThrow();
                previous = new com.google.gson.Gson().fromJson(q.evidence(),QualificationEvidence.class);
                if (!prior.origin().equals("NATIVE")) result.put("comparisonRevision",prior.revision());
                result.put("comparison",old);
                result.put("previousQualification",q.id());
                journal.remediation(old).ifPresent(reason -> result.put("reason",reason));
            }
        }
        result.put("canApprove",approve);
        result.put("canReject",permitted(review,Operation.REJECT));
        if (section.equals("validation")) {
            result.put("checks",QualificationChecks.compiled());
        } else if (section.equals("evidence")) {
            result.put("policy",evidence.identity().policy());
            result.put("matchingPolicy",evidence.identity().matchingPolicy());
            result.put("evaluatedHead",evidence.identity().evaluatedHead());
            result.put("packetDigest",evidence.identity().packetDigest());
            result.put("composition",evidence.identity().composition());
        } else if (!section.equals("overview")) {
            var proposal = reviewItems(evidence,budget);
            boolean compare = section.equals("changes");
            if (compare && previous == null) throw new IllegalArgumentException("INVALID_FILTER");
            var original = compare ? reviewItems(previous,budget) : Map.<List<String>,ReviewItem>of();
            var keys = new LinkedHashSet<>(proposal.keySet());
            keys.addAll(original.keySet());
            int offset = bounded(request.getOrDefault("offset","0"),0,1048576);
            var items = new ArrayList<Map<String,Object>>();
            for (var key : keys) {
                budget.examine();
                if (offset-- > 0) continue;
                if (items.size() == size) break;
                var now = proposal.get(key);
                var then = original.get(key);
                var row = new LinkedHashMap<String,Object>();
                if (now != null) row.put("current",describeItem(now,budget));
                if (then != null) row.put("previous",describeItem(then,budget));
                if (compare) row.put("change",now == null ? "REMOVED" : then == null ? "ADDED"
                        : !now.canonical().equals(then.canonical()) || !now.edition().equals(then.edition())
                        ? "ASSOCIATION" : !Objects.equals(now.position(),then.position())
                        || !Objects.equals(now.providerDescription(),then.providerDescription())
                        || !Objects.equals(now.overrideVersion(),then.overrideVersion())
                        || (now.assistance() == null) != (then.assistance() == null)
                        || now.category().equals("CAPABILITY") && (!Objects.equals(now.description(),then.description())
                        || !now.invocation().equals(then.invocation()) || !now.attributes().equals(then.attributes())
                        || !now.documentDigest().equals(then.documentDigest()) || !now.revision().equals(then.revision()))
                        ? "MODIFIED" : "UNCHANGED");
                items.add(row);
            }
            result.put("items",items);
            int start = bounded(request.getOrDefault("offset","0"),0,1048576);
            boolean more = keys.size() > size + start;
            result.put("more",more);
            if (assisted && eligible && !compare && !items.isEmpty()
                    && (start == 0 || request.containsKey("inspection"))) {
                UUID id = review.admitted().id();
                UUID revision = review.qualification().id();
                var previousToken = start == 0 ? null : UUID.fromString(request.get("inspection"));
                var expected = start == 0 ? null : inspection(caller,id,revision,evidence.digest(),head,start);
                var next = inspection(caller,id,revision,evidence.digest(),head,more ? start + items.size() : -1);
                result.put("inspection",advanceInspection(previousToken,expected,next));
            }
        }
        return result;
    }

    private java.util.function.Consumer<Operation> comparisonAccess(ResourceServer.Principal caller,
            UUID registration, UUID correlation, RegistryJournal.Confirmation retained) {
        var access = new ArrayList<java.util.function.Consumer<Operation>>();
        journal.intent(registration).ifPresent(intent -> {
            for (var id : java.util.stream.Stream.of(intent.predecessorRegistration(),intent.correctionOf())
                    .filter(Objects::nonNull).distinct().toList()) {
                var prior = inbox.envelope(id).orElseThrow();
                var q = journal.qualification(id).orElseThrow();
                var evidence = new com.google.gson.Gson().fromJson(q.evidence(),QualificationEvidence.class);
                var resources = registrationResources(prior);
                if (retained == null) {
                    access.add(reviewAccess(caller,prior,resources,evidence,correlation));
                } else {
                    var assertions = publicationAssertions(prior,evidence);
                    try {
                        var generated = generatedSources(prior,assertions);
                        access.add(action -> {
                            requireReviewer(retained.reviewerIssuer(),retained.reviewerClient(),retained.reviewerSubject(),
                                    prior,resources,reviewerScope(evidence),correlation,null);
                            requireReviewer(retained.reviewerIssuer(),retained.reviewerClient(),retained.reviewerSubject(),
                                    prior,generated.keySet(),generated,correlation,null);
                        });
                    } finally { assertions.close(); }
                }
            }
        });
        return action -> access.forEach(check -> check.accept(action));
    }

    private java.util.function.Consumer<Operation> reviewAccess(ResourceServer.Principal caller, RegistrationInbox.Envelope admitted,
            Set<String> resources, QualificationEvidence evidence, UUID correlation) {
        var scope = new HashSet<>(resources);
        scope.addAll(reviewerScope(evidence));
        Map<String,String> generated;
        var assertions = publicationAssertions(admitted, evidence);
        try { generated = generatedSources(admitted, assertions); }
        finally { assertions.close(); }
        scope.addAll(generated.keySet());
        return action -> {
            if (!caller.human() && !"application-approver".equals(caller.client()))
                throw new SecurityException("RESOURCE_DENIED");
            security.govern(caller, Operation.READ, scope, generated, correlation);
            if (action != Operation.READ) {
                if (caller.administrator()) throw new SecurityException("RESOURCE_DENIED");
                for (var operation : List.of(Operation.READ, action)) {
                    security.requireImportOperator(caller.issuer(), caller.client(), caller.subject(), operation,
                            scope, generated, admitted.provider(), Set.of(admitted.client()), Set.of(admitted.subject()));
                }
                security.govern(caller, action, scope, generated, correlation);
            }
        };
    }

    private static String selectorId(MatchingInput input) {
        return OfferingFingerprint.hash(input.category(),input.path());
    }

    private static String targetGrant(String iri,String edition) {
        if (!edition.startsWith("urn:karabakom:enterprise:vocabulary:v-"))
            return "urn:karabakom:catalog:standard-read";
        int split = Math.max(iri.lastIndexOf('/'),Math.max(iri.lastIndexOf('#'),iri.lastIndexOf(':')));
        return EnterpriseSemanticCatalog.namespaceGrant(iri.substring(0,split+1));
    }

    static boolean accepts(RegistryJournal.Correction change, DeterministicMatching.Decision decision) {
        if (!change.context().equals(OfferingFingerprint.hash(decision.selector()))) return false;
        return permitsConcept(decision,change.concept(),change.edition());
    }

    private static boolean permitsConcept(DeterministicMatching.Decision decision, String concept, String edition) {
        if (!SemanticCandidates.resolved(decision)) return SemanticCandidates.eligible(decision)
                && decision.rejected().isEmpty() && decision.proposals().stream()
                        .allMatch(p -> p.concept().equals(concept) && p.edition().equals(edition));
        var chosen = decision.proposals().getFirst();
        return chosen.concept().equals(concept) && chosen.edition().equals(edition);
    }

    private static AssociationTarget manualTarget(MatchingInput input, RegistryJournal.Correction change) {
        return new AssociationTarget(input.category().name(),input.path(),change.concept(),change.edition(),null,change);
    }

    private void validateCorrection(RegistryJournal.Correction change, DeterministicMatching.Decision decision,
            InstalledConceptIndex index, RegistrationInbox.Envelope admitted, Set<String> resources, UUID correlation) {
        var input = decision.selector();
        if (!accepts(change,decision) || !change.selector().equals(selectorId(input)) || change.retired())
            throw new IllegalStateException("OVERRIDE_CONFLICT");
        var term = index.uniqueTerms().filter(t -> t.concept().equals(change.concept())
                && t.edition().equals(change.edition())).findFirst()
                .orElseThrow(() -> new IllegalStateException("OVERRIDE_CONFLICT"));
        if (!SemanticCandidates.compatible(input,term) || DeterministicMatching.explicitlyNegated(input,term))
            throw new IllegalStateException("OVERRIDE_CONFLICT");
        requireReviewer(change.issuer(),change.client(),change.subject(),admitted,resources,
                List.of(targetGrant(change.concept(),change.edition())),correlation,null);
    }

    private void checkCorrectionAuthors(QualificationEvidence evidence, RegistrationInbox.Envelope admitted,
            Set<String> resources,UUID correlation) {
        for (var target : evidence.identity().targets()) {
            var change = target.manual();
            if (change != null) requireReviewer(change.issuer(),change.client(),change.subject(),admitted,resources,
                    List.of(targetGrant(change.concept(),change.edition())),correlation,null);
        }
    }

    private static AssociationTarget manualFor(QualificationEvidence evidence, MatchingInput input) {
        return evidence.identity().targets().stream().filter(t -> t.manual() != null
                && t.category().equals(input.category().name()) && t.selector().equals(input.path()))
                .findFirst().orElse(null);
    }

    // Reuse the two queue checks. A shared assessment candidate is a reason to
    // compare private records, never authority to merge or publish either one.
    SemanticQuality.Evidence qualityEvidence(ResourceServer.Principal actor,UUID head,UUID correlation,
            ProviderReadBudget budget,Map<String,String> editions,boolean steward,List<Runnable> release) {
        var result = new SemanticQuality.Evidence();
        if (!actor.human() || actor.administrator()) return result;
        return journal.readApprovals(budget,() -> {
            for (String queue : List.of("PENDING_CONFIRMATION","TRIAGE_QUEUE")) {
                var ids = journal.pendingPage(queue,null,65,id -> {
                    budget.examine();
                    try {
                        if (queue.equals("PENDING_CONFIRMATION")) {
                            var pending = pendingReview(actor,id,head,correlation,budget,null);
                            var targets = pending.evidence().identity().targets().stream()
                                    .filter(t -> t.category().equals("CAPABILITY") && t.edition()!=null
                                            && t.edition().equals(editions.get(t.canonical()))).toList();
                            if (targets.isEmpty()) return false;
                            release.add(pending::release);
                            targets.forEach(t -> result.waiting.add(t.canonical()));
                            return true;
                        }
                        if (!steward) return false;
                        var review = exceptionReview(actor,id,correlation,budget,true);
                        var admitted = inbox.envelope(id).orElseThrow();
                        boolean used = false;
                        for (var raw : review.issues()) {
                            budget.examine();
                            var issue = new com.google.gson.Gson().fromJson(raw,TriageIssue.class);
                            if (!"CAPABILITY".equals(issue.category())) continue;
                            for (var candidate : issue.meanings()) {
                                budget.examine();
                                if (candidate.edition()==null || !candidate.edition().equals(editions.get(candidate.concept())))
                                    continue;
                                used = true;
                                var pin = OfferingFingerprint.hash(id,review.summary().get("qualificationRevision"),
                                        admitted.revision(),issue.contract(),issue.path());
                                result.add(candidate.concept(),pin,new SemanticQuality.Proposal(
                                        admitted.provider(),Objects.toString(issue.operation(),""),
                                        Objects.toString(issue.description(),""),issue.code()));
                            }
                        }
                        if (used) release.add(review.release());
                        return used;
                    } catch (NoSuchElementException missing) { return false; }
                    catch (SecurityException denied) {
                        if (!Set.of("RESOURCE_DENIED","INSUFFICIENT_PERMISSION").contains(
                                Objects.toString(denied.getMessage(),""))) throw denied;
                        return false;
                    }
                },budget);
                if (ids.size()>64) throw new IllegalStateException("PROVIDER_READ_LIMIT");
            }
            return result;
        });
    }

    @Override public Object editCatalog(ResourceServer.Principal caller, Map<String,String> request, UUID correlation) {
        return new CatalogEditor(store,catalog,technicalAssessment,security,caller,correlation).execute(request,
                fields -> SynonymImpact.execute(store,journal,catalog,security,caller,fields,correlation,
                        id -> registrationResources(inbox.envelope(id).orElseThrow(),new ProviderReadBudget()),true));
    }

    @Override public Object synonyms(ResourceServer.Principal caller, Map<String,String> request, UUID correlation) {
        return SynonymImpact.execute(store,journal,catalog,security,caller,request,correlation,
                id -> registrationResources(inbox.envelope(id).orElseThrow(),new ProviderReadBudget()));
    }

    /** Rebuild from immutable admission under both live submitter and operator grants. */
    private String reassess(ResourceServer.Principal actor,RegistrationInbox.Envelope admitted,UUID correlation,
            Runnable authorize) {
        UUID id = admitted.id();
        var affected = registrationResources(admitted);
        if (!"NATIVE".equals(admitted.origin())) {
            var registration = inbox.requireTechnical(id).registration();
            var pin = new TechnicalPin(registration.source() + "/" + registration.revision(),
                    registration.revision(),registration.digest());
            var contract = currentContract(admitted,pin,affected,null);
            return qualifyCommon(actor,id,admitted.provider(),admitted.digest(),admitted.composition(),affected,
                    List.of(pin.binding()),ignored -> contract,() -> {},
                    () -> security.requireImporter(admitted.issuer(),admitted.client(),admitted.provider(),affected),
                    () -> {
                        if (!contract.equals(currentContract(admitted,pin,affected,null)))
                            throw new IllegalStateException("QUALIFICATION_STALE");
                    },null,null,correlation,null,authorize);
        }
        var packet = inbox.pending(id).orElseThrow().packet();
        byte[] bytes = Base64.getDecoder().decode(packet.payloadBase64());
        if (packet.intent() != null || !digest(bytes).equals(admitted.digest())
                || journal.inspect(id).validation().isEmpty()) throw new IllegalStateException("QUALIFICATION_STALE");
        var model = ModelFactory.createDefaultModel();
        try {
            grammar.parse(bytes,model);
            String root = "https://karabakom.org/karabakom/ontology/";
            var bindings = model.listSubjectsWithProperty(model.getProperty(root + "interface/usesOperation"))
                    .toList().stream().filter(subject -> subject.hasProperty(org.apache.jena.vocabulary.RDF.type,
                            model.getResource(root + "core/ResourceVersion")))
                    .map(Resource::getURI).sorted().toList();
            return qualifyCommon(actor,id,packet.provider(),packet.digest(),packet.composition(),affected,bindings,
                    binding -> nativeProjection(packet,bytes,model,binding),() -> {},() -> {},() -> {},
                    packet,model,correlation,null,authorize);
        } finally { model.close(); }
    }

    @Override public synchronized Object triage(ResourceServer.Principal caller, UUID receipt, Map<String,String> request,
            UUID correlation) {
        if (!caller.human() || caller.administrator()) throw new SecurityException("RESOURCE_DENIED");
        var admitted = inbox.envelope(receipt).orElseThrow();
        var scope = new TreeSet<>(registrationResources(admitted,new ProviderReadBudget()));
        if (scope.isEmpty()) throw new NoSuchElementException();
        scope.add("urn:karabakom:catalog:standard-read");
        Runnable authorize = () -> requireReviewer(caller.issuer(),caller.client(),caller.subject(),admitted,
                scope,List.of(),correlation,caller);
        authorize.run();
        var action = request.get("action");
        if (action == null || !request.containsKey("offset") || !request.get("offset").matches("0|[1-9][0-9]{0,3}"))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        int offset = Integer.parseInt(request.get("offset"));
        UUID generation;
        try { generation = request.containsKey("generation") ? UUID.fromString(request.get("generation")) : null; }
        catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
        if ("LIST".equals(action)) {
            var page = journal.offeringPage(receipt,generation,offset);
            authorize.run();
            return page;
        }
        var pin = new RegistryJournal.TriagePin(receipt,generation,offset,request.get("offering"),
                request.get("revision"),request.get("assessment"));
        if (("TARGETS".equals(action) || "SEARCH".equals(action)) && generation != null) {
            if (journal.confirmation(receipt).isPresent()) throw new IllegalStateException("TERMINAL_REGISTRATION");
            var evidence = journal.selectors(pin);
            var active = journal.corrections(Set.of(pin.offering()));
            var inputs = new com.google.gson.Gson().fromJson(evidence.selectors(),MatchingInput[].class);
            if ("SEARCH".equals(action)) {
                var query = request.getOrDefault("query","").strip();
                if (query.length() < 2 || query.length() > 100 || query.codePoints().anyMatch(Character::isISOControl))
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
                var input = Arrays.stream(inputs).filter(i -> selectorId(i).equals(request.get("selector")))
                        .findFirst().orElseThrow();
                var head = store.current().id();
                long end = System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos();
                var index = technicalAssessment.assistanceIndex(store,security.applicationUniqueness(),security,
                        head,correlation,end,true);
                var decision = DeterministicMatching.match(index,input,end,null);
                var allowed = new HashMap<String,Boolean>();
                var results = new TreeMap<String,Map<String,String>>();
                var words = query.toLowerCase(Locale.ROOT).split("\\s+");
                var terms = index.uniqueTerms().iterator();
                while (terms.hasNext()) {
                    if (System.nanoTime() >= end) throw new IllegalStateException("QUALIFICATION_STALE");
                    var term = terms.next();
                    if (!term.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")
                            || !permitsConcept(decision,term.concept(),term.edition())) continue;
                    var label = SemanticCandidates.word(term,"LABEL");
                    var description = SemanticCandidates.word(term,"DEFINITION","DESCRIPTION");
                    var searchable = (label+" "+description).toLowerCase(Locale.ROOT);
                    if (label.isBlank() || !Arrays.stream(words).allMatch(searchable::contains)
                            || !SemanticCandidates.compatible(input,term)
                            || DeterministicMatching.explicitlyNegated(input,term)) continue;
                    var grant = targetGrant(term.concept(),term.edition());
                    if (!allowed.computeIfAbsent(grant, key -> {
                        try {
                            requireReviewer(caller.issuer(),caller.client(),caller.subject(),admitted,
                                    scope,List.of(key),correlation,caller);
                            return true;
                        } catch (SecurityException denied) { return false; }
                    })) continue;
                    results.put(label+"\n"+term.concept(),Map.of("label",label,"description",
                            description.substring(0,description.offsetByCodePoints(0,
                                    Math.min(256,description.codePointCount(0,description.length())))),
                            "concept",term.concept(),"edition",term.edition()));
                    if (results.size() > 21) results.pollLastEntry();
                }
                var matches = results.values().stream().limit(20).toList();
                for (var match : matches) scope.add(targetGrant(match.get("concept"),match.get("edition")));
                authorize.run();
                if (!head.equals(store.current().id())) throw new IllegalStateException("QUALIFICATION_STALE");
                return Map.of("items",matches,"more",results.size()>20);
            }
            var targets = Arrays.stream(inputs).map(i -> Map.of("selector",selectorId(i),
                    "name",i.technical().name(),"summary",i.technical().summary(),
                    "category",i.category().name(),"path",i.path())).toList();
            var versions = new TreeMap<String,UUID>();
            var corrections = new TreeMap<String,RegistryJournal.Correction>();
            for (var c : active.values()) {
                scope.add(targetGrant(c.concept(),c.edition()));
                versions.put(c.selector(),c.id());
                corrections.put(c.selector(),c);
            }
            var detail = new LinkedHashMap<String,Object>();
            detail.put("targets",targets);
            detail.put("versions",versions);
            detail.put("corrections",corrections);
            journal.changeRequest(pin).ifPresent(r -> detail.put("remediation",r));
            authorize.run();
            return detail;
        }
        var reason = request.get("reason");
        if (generation == null || reason == null || reason.isBlank() || reason.length() > 512
                || reason.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)
                || !request.getOrDefault("offering","").matches("[a-f0-9]{64}")
                || !request.getOrDefault("revision","").matches("[a-f0-9]{64}"))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        if ("REASSESS".equals(action)) {
            journal.selectors(pin);
            if (assistance != null && assistance.active(receipt)) throw new IllegalStateException("QUALIFICATION_STALE");
            return Map.of("state",reassess(caller,admitted,correlation,authorize));
        }
        if ("REQUEST_RESUBMISSION".equals(action))
            return journal.requestChanges(pin,reason,actor(caller),correlation,authorize);
        if (Set.of("SET_OVERRIDE","RETIRE_OVERRIDE").contains(action)) {
            var evidence = journal.selectors(pin);
            var previous = journal.corrections(Set.of(pin.offering())).get(
                    RegistryJournal.correctionKey(pin.offering(),request.get("selector")));
            if (!Objects.equals(request.get("version"),previous == null ? "NONE" : previous.id().toString()))
                throw new IllegalStateException("QUALIFICATION_STALE");
            boolean retire = action.equals("RETIRE_OVERRIDE");
            if (retire && (previous == null || previous.retired())) throw new IllegalStateException("QUALIFICATION_STALE");
            var head = store.current().id();
            var selector = retire ? previous.selector() : request.get("selector");
            var concept = retire ? previous.concept() : request.get("concept");
            var edition = retire ? previous.edition() : request.get("edition");
            if (selector == null || concept == null || edition == null) throw new IllegalArgumentException("MALFORMED_REQUEST");
            scope.add(targetGrant(concept,edition));
            authorize.run();
            var inputs = new com.google.gson.Gson().fromJson(evidence.selectors(),MatchingInput[].class);
            var input = retire ? null : Arrays.stream(inputs).filter(i -> selectorId(i).equals(selector))
                    .findFirst().orElseThrow();
            var change = new RegistryJournal.Correction(UUID.randomUUID(),previous == null ? null : previous.id(),
                    pin,retire ? previous.context() : OfferingFingerprint.hash(input),selector,concept,edition,
                    caller.issuer(),caller.client(),caller.subject(),reason,java.time.Instant.now().toString(),correlation,retire);
            if (!retire) {
                long end = System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos();
                var index = technicalAssessment.assistanceIndex(store,security.applicationUniqueness(),security,
                        head,correlation,end,true);
                validateCorrection(change,DeterministicMatching.match(index,input,end,null),index,admitted,scope,correlation);
            }
            if (assistance != null && assistance.active(receipt)) throw new IllegalStateException("QUALIFICATION_STALE");
            var committed = journal.correct(change,head,authorize);
            reassess(caller,admitted,correlation,authorize);
            return committed;
        }
        throw new IllegalArgumentException("MALFORMED_REQUEST");
    }

    @Override public synchronized Object rejectQualification(ResourceServer.Principal caller, UUID registration,
            UUID revision, String digest, String reason, UUID correlation) {
        if (!caller.human() || caller.administrator()) throw new SecurityException("RESOURCE_DENIED");
        var admitted = inbox.envelope(registration).orElseThrow();
        var affected = registrationResources(admitted);
        security.govern(caller, Operation.READ, affected, correlation);
        security.govern(caller, Operation.REJECT, affected, correlation);
        var q = journal.qualification(registration).orElseThrow();
        if (!q.id().equals(revision)) throw new IllegalStateException("QUALIFICATION_STALE");
        var head = store.current().id();
        var evidence = currentQualification(q, admitted, affected, head, correlation);
        var current = reviewAccess(caller, admitted, affected, evidence, correlation);
        var comparisons = comparisonAccess(caller,registration,correlation,null);
        Runnable authorize = () -> { current.accept(Operation.REJECT); comparisons.accept(Operation.REJECT); };
        authorize.run();
        if (!evidence.digest().equals(digest)) throw new IllegalStateException("ASSOCIATION_CHANGED");
        var rejected = journal.rejectQualification(registration, revision, digest, head, actor(caller), reason, authorize);
        if (assistance != null) assistance.cancel(registration);
        return rejected;
    }

    /** Confirm the complete association, then invoke a separate application publisher. The
     * confirmation is committed first and remains recoverable if publication is interrupted. */
    @Override public synchronized Object confirmNative(ResourceServer.Principal reviewer, UUID registration,
            UUID qualificationRevision, String associationDigest, UUID correlation) {
        return confirmReplacing(reviewer, registration, qualificationRevision, associationDigest,
                null, null, correlation);
    }

    @Override public synchronized Object confirmReplacing(ResourceServer.Principal reviewer, UUID registration,
            UUID qualificationRevision, String associationDigest, UUID predecessorRegistration,
            UUID predecessorPublication, UUID correlation) {
        return confirm(reviewer,registration,qualificationRevision,associationDigest,
                predecessorRegistration,predecessorPublication,null,correlation,null);
    }

    @Override public synchronized Object confirmAssisted(ResourceServer.Principal reviewer, UUID registration,
            UUID qualificationRevision, String associationDigest, UUID predecessorRegistration,
            UUID predecessorPublication, UUID inspection, UUID correlation) {
        return confirm(reviewer,registration,qualificationRevision,associationDigest,
                predecessorRegistration,predecessorPublication,Objects.requireNonNull(inspection),correlation,null);
    }

    public RegistryJournal.ApprovalPolicy approvalPolicy() { return journal.approvalPolicy(); }

    public RegistryJournal.ApprovalPolicy configureApprovals(UUID expected, boolean enabled,
            UUID correlation, Runnable checkAdministrator) {
        return journal.configureApprovals(expected,enabled,correlation,checkAdministrator);
    }

    // Require a one-to-one match with the positive English-3 decisions. A correction
    // cannot supply a missing decision or substitute a different target.
    private static boolean deterministicTargets(QualificationEvidence evidence) {
        var remaining = new ArrayList<>(evidence.identity().targets());
        if (remaining.isEmpty()) return false;
        for (var assessment : evidence.assessments().values()) {
            for (var decision : assessment.decisions()) {
                if (decision.outcome() != org.karabakom.engine.matching.DeterministicMatching.Outcome.STRONG_EVIDENCE
                        || decision.proposals().size() != 1 || !decision.rejected().isEmpty()) return false;
                var candidate = decision.proposals().getFirst();
                if (!remaining.remove(new AssociationTarget(decision.selector().category().name(),
                        decision.selector().path(),candidate.concept(),candidate.edition()))) return false;
            }
        }
        return remaining.isEmpty();
    }

    static boolean automaticEvidence(boolean assisted, boolean manual, boolean complete) {
        return complete && !assisted && !manual;
    }

    public int processApprovals(int limit) {
        int published = 0;
        for (var task : journal.automaticTasks(limit)) {
            try {
                var id = task.registration();
                var q = journal.qualification(id).orElseThrow();
                if (!q.id().equals(task.qualification())) continue;
                var evidence = new com.google.gson.Gson().fromJson(q.evidence(),QualificationEvidence.class);
                var prior = journal.intent(id).filter(i -> "REPLACE".equals(i.effect())).orElse(null);
                confirm(security.applicationApprover(),id,q.id(),evidence.digest(),
                        prior == null ? null : prior.predecessorRegistration(),
                        prior == null ? null : prior.predecessorPublication(),null,UUID.randomUUID(),task.revision());
                published++;
            } catch (RuntimeException unavailable) {
                // A missing grant, stale proposal or absent intent must not block other offerings.
                // A committed confirmation has already left the queue and is recoverable separately.
                journal.deferToHuman(task);
            }
        }
        return published;
    }

    private Object confirm(ResourceServer.Principal reviewer, UUID registration,
            UUID qualificationRevision, String associationDigest, UUID predecessorRegistration,
            UUID predecessorPublication, UUID token, UUID correlation, UUID automaticRevision) {
        boolean automatic = automaticRevision != null;
        if (automatic ? !"application-approver".equals(reviewer.client())
                : !reviewer.human() || reviewer.administrator()) throw new SecurityException("HUMAN_CONFIRMATION_REQUIRED");
        var admitted = inbox.envelope(registration).orElseThrow();
        var affected = registrationResources(admitted);
        requireReviewer(reviewer.issuer(), reviewer.client(), reviewer.subject(), admitted,
                affected, List.of(), correlation, reviewer);
        RegistrationInbox.Envelope prior = null;
        Set<String> priorAffected = Set.of();
        if (predecessorRegistration != null) {
            try {
                prior = inbox.envelope(predecessorRegistration).orElseThrow();
                priorAffected = registrationResources(prior);
                requireReviewer(reviewer.issuer(), reviewer.client(), reviewer.subject(), prior,
                        priorAffected, List.of(), correlation, reviewer);
            } catch (RuntimeException denied) {
                throw new SecurityException("APPROVAL_DENIED");
            }
        }
        final var predecessorEnvelope = prior;
        final var predecessorAffected = priorAffected;
            var q = journal.qualification(registration).orElseThrow();
            if (!q.id().equals(qualificationRevision)) throw new IllegalStateException("QUALIFICATION_STALE");
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    UUID evaluationHead = store.current().id();
                    var qualified = currentQualification(q, admitted, affected, evaluationHead, correlation);
                    for (var target : qualified.identity().targets()) {
                        var author = target.manual();
                        if (author != null && (automatic || security.sameActor(author.issuer(),author.client(),author.subject(),
                                reviewer.issuer(),reviewer.client(),reviewer.subject())))
                            throw new SecurityException("APPROVAL_DENIED");
                    }
                    if (automatic && !automaticEvidence(assisted(qualified) || qualified.identity().authorityPin() != null,
                            !deterministicTargets(qualified),qualified.publication() != null))
                        throw new IllegalStateException("INDEPENDENT_REVIEW_REQUIRED");
                    if (assisted(qualified) != (token != null))
                        throw new IllegalStateException("ASSISTED_REVIEW_REQUIRED");
                    if (token != null) advanceInspection(token,inspection(reviewer,registration,
                            qualificationRevision,associationDigest,evaluationHead,-1),null);
                    if (!qualified.digest().equals(associationDigest))
                        throw new IllegalStateException("ASSOCIATION_CHANGED");
                    requireReviewer(reviewer.issuer(), reviewer.client(), reviewer.subject(), admitted,
                            affected, reviewerScope(qualified), correlation, reviewer);
                    var comparisons = comparisonAccess(reviewer,registration,correlation,null);
                    comparisons.accept(Operation.APPROVE);
                    try (var publication = publication(admitted, qualified)) {
                        var generated = generatedSources(admitted, publication.assertions());
                        requireReviewer(reviewer.issuer(), reviewer.client(), reviewer.subject(), admitted,
                                generated.keySet(), generated, correlation, reviewer);
                        Runnable authorize = () -> {
                            checkCorrectionAuthors(qualified,admitted,affected,correlation);
                            if (token != null) verifyAuthority(qualified.identity());
                            requireReviewer(reviewer.issuer(), reviewer.client(), reviewer.subject(),
                                    admitted, affected, reviewerScope(qualified), correlation, reviewer);
                            requireReviewer(reviewer.issuer(), reviewer.client(), reviewer.subject(),
                                    admitted, generated.keySet(), generated, correlation, reviewer);
                            comparisons.accept(Operation.APPROVE);
                            if (predecessorEnvelope != null) requireReviewer(reviewer.issuer(), reviewer.client(),
                                    reviewer.subject(), predecessorEnvelope, predecessorAffected, List.of(),
                                    correlation, reviewer);
                        };
                        var resources = new TreeSet<>(affected);
                        resources.addAll(generated.keySet());
                        resources.addAll(reviewerScope(qualified));
                        resources.addAll(predecessorAffected);
                        var audit = new RegistryJournal.ApprovalAudit(automatic ? "AUTOMATIC" : "HUMAN",
                                automatic ? automaticRevision : journal.approvalPolicy().revision(),correlation,
                                automatic ? "DETERMINISTIC_COMPLETE" : "INDEPENDENT_CONFIRMATION",
                                List.copyOf(resources),journal.intent(registration).orElse(null));
                        var confirmed = journal.confirmDecision(registration,q.id(),qualified.digest(),admitted.digest(),
                                admitted.composition(),q.policy(),evaluationHead,reviewer.issuer(),reviewer.client(),
                                reviewer.subject(),predecessorRegistration,predecessorPublication,audit,
                                publication.assertions(),publication.definitions(),authorize);
                        return publishNative(admitted, q, qualified, confirmed, affected, correlation);
                    }
                } catch (IllegalStateException raced) {
                    if (attempt == 2 || !"STALE_SNAPSHOT".equals(raced.getMessage())) throw raced;
                }
            }
            throw new IllegalStateException("STALE_SNAPSHOT");
    }

    private void requireReviewer(String issuer, String client, String subject,
            RegistrationInbox.Envelope admitted, Set<String> affected, List<String> scope, UUID correlation,
            ResourceServer.Principal active) {
        if (active != null && !active.human() && !"application-approver".equals(active.client()))
            throw new SecurityException("HUMAN_CONFIRMATION_REQUIRED");
        var jurisdiction = new HashSet<>(affected);
        jurisdiction.addAll(scope);
        security.requireImportOperator(issuer, client, subject, Operation.APPROVE,
                jurisdiction, admitted.provider(), Set.of(admitted.client()), Set.of(admitted.subject()));
        security.requireImportOperator(issuer, client, subject, Operation.READ,
                jurisdiction, admitted.provider(), Set.of(admitted.client()), Set.of(admitted.subject()));
        if (active != null) {
            security.govern(active, Operation.APPROVE, jurisdiction, correlation);
            security.govern(active, Operation.READ, jurisdiction, correlation);
        }
    }

    private void requireReviewer(String issuer, String client, String subject,
            RegistrationInbox.Envelope admitted, Set<String> generated, Map<String,String> sources,
            UUID correlation, ResourceServer.Principal active) {
        security.requireImportOperator(issuer, client, subject, Operation.APPROVE, generated,
                sources, admitted.provider(), Set.of(admitted.client()), Set.of(admitted.subject()));
        security.requireImportOperator(issuer, client, subject, Operation.READ, generated,
                sources, admitted.provider(), Set.of(admitted.client()), Set.of(admitted.subject()));
        if (active != null) {
            security.govern(active, Operation.APPROVE, generated, sources, correlation);
            security.govern(active, Operation.READ, generated, sources, correlation);
        }
    }

    private void requireReviewer(String issuer, String client, String subject,
            RegistrationInbox.Packet packet, Set<String> affected, List<String> scope, UUID correlation,
            ResourceServer.Principal active) {
        requireReviewer(issuer, client, subject, new RegistrationInbox.Envelope(null, packet.issuer(),
                packet.client(), packet.subject(), packet.provider(), "NATIVE", packet.provider(),
                packet.digest(), packet.digest(), "", packet.composition(), packet.key(), packet.fingerprint(),
                "", ""), affected, scope, correlation, active);
    }

    private boolean publishedAt(RegistryJournal.Qualification qualification,
            RegistryJournal.Confirmation confirmation, UUID head) {
        return confirmation.qualification().equals(qualification.id())
                && journal.latest(qualification.registration()).filter(d -> d.state().equals("PUBLISHED")
                        && head.equals(d.snapshot()) && confirmation.id().toString().equals(d.evidence())).isPresent();
    }

    private RegistryJournal.Decision publishNative(RegistrationInbox.Envelope admitted, RegistryJournal.Qualification q,
            QualificationEvidence qualified, RegistryJournal.Confirmation confirmed,
            Set<String> affected, UUID correlation) {
        if (!confirmed.qualification().equals(q.id()) || !confirmed.associationDigest().equals(qualified.digest()))
            throw new IllegalStateException("CONFIRMATION_STALE");
        var publisher = security.applicationPublisher();
        if (publisher.client().equals(confirmed.reviewerClient()) || publisher.client().equals(admitted.client()))
            throw new SecurityException("RESOURCE_DENIED");
        var retry = digest((admitted.provider() + "\n" + qualified.identity().contracts() + "\n"
                + qualified.digest() + "\n" + confirmed.id() + "\n" + admitted.digest() + "\n"
                + admitted.composition()).getBytes(StandardCharsets.UTF_8));
        try (var publication = publication(admitted, qualified)) {
            var generated = generatedSources(admitted, publication.assertions());
            var retainedAccess = comparisonAccess(null,admitted.id(),correlation,confirmed);
            var predecessorEnvelope = confirmed.replacesRegistration() == null ? null
                    : inbox.envelope(confirmed.replacesRegistration()).orElseThrow();
            var predecessorAffected = predecessorEnvelope == null ? Set.<String>of()
                    : registrationResources(predecessorEnvelope);
            for (int attempt = 0; attempt < 3; attempt++) {
                try {
                    UUID evaluationHead = store.current().id();
                    boolean replay = publishedAt(q,confirmed,evaluationHead)
                            && q.policy().equals(qualificationPolicy(admitted));
                    currentQualification(q,admitted,affected,evaluationHead,correlation,
                            System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos(),null,replay);
                    Runnable authorize = () -> {
                        if (replay && !evaluationHead.equals(store.currentHead()))
                            throw new IllegalStateException("STALE_SNAPSHOT");
                        retainedAccess.accept(Operation.APPROVE);
                        requirePublicationOwnership(admitted, publication.assertions());
                        security.requireSubmitter(admitted.issuer(), admitted.client(), admitted.provider(), affected);
                        if (affected.stream().anyMatch(resource -> !admitted.provider().equals(owners.get(resource))))
                            throw new SecurityException("RESOURCE_DENIED");
                        checkCorrectionAuthors(qualified,admitted,affected,correlation);
                        requireReviewer(confirmed.reviewerIssuer(), confirmed.reviewerClient(), confirmed.reviewerSubject(),
                                admitted, affected, reviewerScope(qualified), correlation, null);
                        requireReviewer(confirmed.reviewerIssuer(), confirmed.reviewerClient(), confirmed.reviewerSubject(),
                                admitted, generated.keySet(), generated, correlation, null);
                        if (predecessorEnvelope != null) {
                            requireReviewer(confirmed.reviewerIssuer(), confirmed.reviewerClient(),
                                    confirmed.reviewerSubject(), predecessorEnvelope, predecessorAffected,
                                    List.of(), correlation, null);
                            security.govern(publisher, Operation.PUBLISH, predecessorAffected, correlation);
                        }
                        security.govern(publisher, Operation.PUBLISH, affected, correlation);
                        security.govern(publisher, Operation.PUBLISH, generated.keySet(), generated, correlation);
                    };
                    authorize.run();
                    return journal.publishConfirmedNative(confirmed.registration(), confirmed.id(), evaluationHead,
                            retry, actor(publisher), q.policy(), publication.assertions(), publication.definitions(), authorize);
                } catch (RuntimeException raced) {
                    if (attempt == 2 || !"STALE_SNAPSHOT".equals(raced.getMessage())) throw raced;
                }
            }
            throw new IllegalStateException("STALE_SNAPSHOT");
        }
    }

    /** Bounded restart repair through the same idempotent publication transaction. A stale
     * or unauthorized confirmation stays private and cannot become discovery membership. */
    public synchronized int reconcileNative(int limit) {
        int published = 0;
        for (UUID registration : journal.unpublishedNativeConfirmations(limit)) {
            try {
                var admitted = inbox.envelope(registration).orElseThrow();
                var affected = registrationResources(admitted);
                var q = journal.qualification(registration).orElseThrow();
                var confirmed = journal.confirmation(registration).orElseThrow();
                var qualified = currentQualification(q, admitted, affected, store.current().id(), UUID.randomUUID());
                publishNative(admitted, q, qualified, confirmed, affected, UUID.randomUUID());
                published++;
            } catch (RuntimeException unavailable) {
                // Preserve the durable confirmation for a later bounded attempt after correction.
            }
        }
        return published;
    }

    /** Discovery checks the live authority and exact semantic pins behind Native membership.
     * The private registration identity and failure reason never enter the response. */
    @Override public boolean nativePublicationEligible(String offering, UUID snapshot) {
        return nativePublicationEligible(offering, snapshot,
                System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos());
    }

    @Override public boolean nativePublicationEligible(String offering, UUID snapshot, long deadline) {
        try {
            boolean eligible = journal.readPublishedRegistration(deadline,
                    () -> nativePublicationEligibleRead(offering,snapshot,deadline));
            return eligible && System.nanoTime()<deadline && store.currentHead(deadline).equals(snapshot);
        } catch (RuntimeException unavailable) { return false; }
    }

    @Override public Map<String,Boolean> publicationEligibilityBatch(Set<String> offerings,UUID snapshot,long deadline) {
        return publicationEligibilityBatch(offerings,Map.of(),snapshot,deadline);
    }

    @Override public Map<String,Boolean> publicationEligibilityBatch(Set<String> offerings,
            Map<String,UUID> registrations,UUID snapshot,long deadline) {
        return publicationEligibilityBatch(offerings,registrations,snapshot,deadline,null);
    }

    @Override public Map<String,Boolean> publicationEligibilityBatch(Set<String> offerings,
            Map<String,UUID> registrations,UUID snapshot,long deadline,Map<String,Set<SchemaDeclaration>> declarations) {
        var result = new HashMap<String,Boolean>();
        for (var offering : offerings) {
            if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            try {
                result.put(offering,journal.readPublishedRegistration(deadline,
                        () -> nativePublicationEligibleRead(offering,registrations.get(offering),snapshot,deadline,null,declarations)));
            } catch (SecurityException denied) {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT",denied);
                if ("AUDIT_UNAVAILABLE".equals(denied.getMessage()))
                    throw new IllegalStateException("DISCOVERY_UNAVAILABLE",denied);
                result.put(offering,false);
            } catch (IllegalArgumentException | NoSuchElementException ineligible) {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT",ineligible);
                result.put(offering,false);
            } catch (RuntimeException unavailable) {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT",unavailable);
                if (Set.of("QUALIFICATION_STALE","STEWARDSHIP_REQUIRED","STALE_IMPORT_CONTEXT",
                        "INVALID_TECHNICAL_REGISTRATION","AMBIGUOUS_SKILL_SUPPLEMENT")
                        .contains(unavailable.getMessage()))
                    result.put(offering,false);
                else throw new IllegalStateException("DISCOVERY_UNAVAILABLE",unavailable);
            }
        }
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        if (!store.currentHead(deadline).equals(snapshot)) throw new IllegalStateException("STALE_SNAPSHOT");
        return Map.copyOf(result);
    }

    private boolean nativePublicationEligibleRead(String offering,UUID snapshot,long deadline) {
        return nativePublicationEligibleRead(offering,null,snapshot,deadline);
    }

    private boolean nativePublicationEligibleRead(String offering,UUID indexedRegistration,UUID snapshot,long deadline) {
            return nativePublicationEligibleRead(offering,indexedRegistration,snapshot,deadline,null,null);
    }

    Map<String,Boolean> providerPublicationEligibility(Set<String> offerings,UUID snapshot,ProviderReadBudget budget) {
        var result = new HashMap<String,Boolean>();
        for (String offering : offerings) {
            budget.examine();
            try {
                result.put(offering,nativePublicationEligibleRead(offering,null,snapshot,budget.deadline(),budget,null));
            } catch (SecurityException denied) {
                if (!"RESOURCE_DENIED".equals(denied.getMessage())) throw denied;
                result.put(offering,false);
            } catch (IllegalStateException unavailable) {
                if (!Set.of("QUALIFICATION_STALE","STALE_IMPORT_CONTEXT","INVALID_TECHNICAL_REGISTRATION")
                        .contains(Objects.toString(unavailable.getMessage(),""))) throw unavailable;
                result.put(offering,false);
            }
        }
        return Map.copyOf(result);
    }

    private boolean nativePublicationEligibleRead(String offering,UUID indexedRegistration,UUID snapshot,long deadline,
            ProviderReadBudget budget, Map<String,Set<SchemaDeclaration>> declarations) {
            if (System.nanoTime() >= deadline) return false;
            if (budget != null) budget.examine();
            var registration = indexedRegistration == null ? journal.nativeOfferingRegistration(offering)
                    : Optional.of(indexedRegistration);
            if (registration.isEmpty()) return System.nanoTime() < deadline;
            if (!store.currentHead().equals(snapshot)) return false;
            var admitted = inbox.envelope(registration.get()).orElseThrow();
            var affected = registrationResources(admitted,budget);
                if (budget != null) {
                    budget.examine();
                    budget.examine();
                    budget.examine();
                }
                var q = journal.qualification(registration.get()).orElseThrow();
                var confirmed = journal.confirmation(registration.get()).orElseThrow();
                var publication = journal.latest(registration.get()).orElseThrow();
                if (!publication.state().equals("PUBLISHED")
                        || !journal.publicationCurrent(registration.get(),publication.id(),deadline)
                        || !publication.evidence().equals(confirmed.id().toString())
                        || !confirmed.qualification().equals(q.id())) return false;
                QualificationEvidence qualified;
                var bounded = budget == null ? null : (Tdb2KnowledgeStore)store;
                var current = bounded == null ? discoverySnapshot(snapshot) : null;
                var publishedVocabulary = bounded == null ? store.activeVocabularyGraphs(publication.snapshot())
                        : bounded.providerVocabularyGraphs(publication.snapshot(),budget);
                var currentVocabulary = bounded == null ? EnterpriseSemanticCatalog.activeVocabulary(current)
                        : bounded.providerVocabularyGraphs(snapshot,budget);
                var composition = bounded == null ? current.metadata().composition() : bounded.providerComposition(snapshot,budget);
                // English-3 visits active catalog packets only. Offering publications and
                // historical references cannot change its candidates or their revisions.
                if (currentVocabulary.equals(publishedVocabulary)) {
                    if (!q.state().equals("PENDING_CONFIRMATION")
                            || !q.packetDigest().equals(admitted.digest())
                            || !currentPolicy(admitted, q.policy())
                            || !admitted.composition().equals(composition)) return false;
                    if (legacyPosition(JsonParser.parseString(q.evidence()))) return false;
                    qualified = new com.google.gson.Gson().fromJson(q.evidence(), QualificationEvidence.class);
                    if (qualified == null || qualified.identity() == null
                            || qualified.identity().version() != 2
                            || qualified.identity().scope() == null
                            || qualified.publication() == null
                            || qualified.publication().triples() == null
                            || !qualified.publication().digest().equals(digest(qualified.publication().triples()
                                    .getBytes(StandardCharsets.UTF_8)))
                            || !qualified.identity().provider().equals(admitted.provider())
                            || !qualified.identity().packetDigest().equals(admitted.digest())
                            || !qualified.identity().composition().equals(admitted.composition())
                            || !qualified.identity().policy().equals(q.policy())
                            || !knownMatchingRevision(qualified.identity().matchingPolicy())
                            || !qualified.identity().evaluatedHead().equals(q.base())
                            || !digest(new com.google.gson.Gson().toJson(qualified.identity())
                                    .getBytes(StandardCharsets.UTF_8)).equals(qualified.digest())) return false;
                    if (budget != null) {
                        qualified.publication().triples().lines().forEach(ignored -> budget.examine());
                        for (var target : qualified.identity().targets()) {
                            budget.examine();
                            for (String ignored : target.selector()) budget.examine();
                        }
                        for (String ignored : affected) budget.examine();
                    }
                    if (admitted.origin().equals("NATIVE")
                            && retainedContainsGovernance(qualified.publication().triples())) return false;
                    security.requireSubmitter(admitted.issuer(), admitted.client(), admitted.provider(), affected);
                    if (affected.stream().anyMatch(resource -> !admitted.provider().equals(owners.get(resource))))
                        return false;
                    var assessor = security.applicationAssessor();
                    security.govern(assessor, Operation.VALIDATE, affected, UUID.randomUUID());
                    for (String grant : qualified.identity().scope()) {
                        if (budget != null) budget.examine();
                        security.govern(assessor, Operation.READ, Set.of(grant), UUID.randomUUID());
                    }
                    if (qualified.identity().contracts().size() != qualified.assessments().size()) return false;
                    for (var pin : qualified.identity().contracts()) {
                        if (budget != null) budget.examine();
                        var retained = qualified.assessments().get(pin.binding());
                        if (retained == null || !currentContract(admitted, pin, affected,
                                retained.contract()).equals(retained.contract())) return false;
                    }
                } else {
                    if (budget != null) throw new IllegalStateException("PROVIDER_RUNTIME_UNAVAILABLE");
                    qualified = currentQualification(q, admitted, affected, snapshot, UUID.randomUUID(), deadline);
                }
                if (indexedRegistration != null && !publicationContainsOffering(
                        admitted,qualified.publication().triples(),offering))
                    return false;
                if (!confirmed.associationDigest().equals(qualified.digest())) return false;
                checkCorrectionAuthors(qualified,admitted,affected,UUID.randomUUID());
                requireReviewer(confirmed.reviewerIssuer(), confirmed.reviewerClient(), confirmed.reviewerSubject(),
                        admitted, affected, reviewerScope(qualified), UUID.randomUUID(), null);
                security.govern(security.applicationPublisher(), Operation.PUBLISH, affected, UUID.randomUUID());
                if (declarations != null) declarations.put(offering,schemaDeclarations(qualified));
                return System.nanoTime() < deadline && store.currentHead().equals(snapshot);
    }

    private static Set<SchemaDeclaration> schemaDeclarations(QualificationEvidence qualified) {
        var result = new HashSet<SchemaDeclaration>();
        for (var assessment : qualified.assessments().values()) {
            var contract = assessment.contract();
            for (var op : contract.operations()) {
                result.add(new SchemaDeclaration(op.attributes().get("bindingRevision"),op.identity(),
                        contract.declaresSchema(op,true),contract.declaresSchema(op,false)));
            }
        }
        return Set.copyOf(result);
    }

    private boolean publicationContainsOffering(RegistrationInbox.Envelope admitted,String triples,String offering) {
        var model = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(model,new java.io.ByteArrayInputStream(
                    triples.getBytes(StandardCharsets.UTF_8)),org.apache.jena.riot.Lang.NTRIPLES);
            return (admitted.origin().equals("NATIVE")
                    ? registrationResources(admitted).contains(offering)
                            && admitted.provider().equals(owners.get(offering))
                    : generatedSources(admitted,model).containsKey(offering))
                    && model.contains(model.getResource(offering),model.getProperty(
                    "https://karabakom.org/karabakom/ontology/capability/realizesCapability"),
                    (org.apache.jena.rdf.model.RDFNode)null);
        } finally { model.close(); }
    }

    private static final String MATCHING_REVISION = org.karabakom.engine.matching.DeterministicMatching.POLICY + "-b";

    private static boolean knownMatchingRevision(String revision) {
        return MATCHING_REVISION.equals(revision) || "english-3".equals(revision);
    }

    private void requireCanonicalUniqueness(QualificationEvidence qualified, UUID expectedHead, UUID correlation) {
        requireCanonicalUniqueness(qualified, expectedHead, correlation,
                System.nanoTime() + java.time.Duration.ofSeconds(30).toNanos());
    }

    private void requireCanonicalUniqueness(QualificationEvidence qualified, UUID expectedHead, UUID correlation,
            long deadline) {
        var steward = security.applicationUniqueness();
        var reviewed = new ArrayList<AssociationTarget>();
        for (var pin : qualified.identity().contracts()) {
            var old = qualified.assessments().get(pin.binding());
            var evaluated = technicalAssessment.indexed(store, steward, security, old.contract(),
                    correlation, true, deadline);
            var assessment = evaluated.assessment();
            if (!assessment.vocabularySnapshot().equals(expectedHead))
                throw new IllegalStateException("STALE_SNAPSHOT");
            var assistedIndex = assisted(qualified) ? evaluated.index() : null;
            for (var decision : assessment.decisions()) {
                var manual = manualFor(qualified,decision.selector());
                if (manual != null) {
                    if (!accepts(manual.manual(),decision)) throw new IllegalStateException("OVERRIDE_CONFLICT");
                    reviewed.add(manual);
                    continue;
                }
                if (assistedIndex != null) {
                    var assistedTarget = qualified.identity().targets().stream().filter(t -> t.assistance() != null
                            && t.assistance().matches(pin.binding(),decision.selector())).findFirst().orElse(null);
                    if (assistedTarget != null) {
                        var proof = assistedTarget.assistance();
                        SemanticCandidates.validate(assistedIndex,decision,proof);
                        if (!proof.selected().iri().equals(assistedTarget.canonical())
                                || !proof.selected().edition().equals(assistedTarget.edition()))
                            throw new IllegalStateException("QUALIFICATION_STALE");
                        reviewed.add(assistedTarget);
                        continue;
                    }
                }
                if (decision.outcome() != org.karabakom.engine.matching.DeterministicMatching.Outcome.STRONG_EVIDENCE
                        || decision.proposals().size() != 1 || !decision.rejected().isEmpty())
                    throw new IllegalStateException("STEWARDSHIP_REQUIRED");
                var candidate = decision.proposals().getFirst();
                reviewed.add(new AssociationTarget(decision.selector().category().name(),
                        decision.selector().path(), candidate.concept(), candidate.edition()));
            }
        }
        reviewed.sort(Comparator.comparing(AssociationTarget::category)
                .thenComparing(target -> new com.google.gson.Gson().toJson(target.selector())));
        if (!reviewed.equals(qualified.identity().targets()))
            throw new IllegalStateException("STEWARDSHIP_REQUIRED");
        if (!store.current().id().equals(expectedHead)) throw new IllegalStateException("STALE_SNAPSHOT");
    }

    /** Project one validated, retained Native binding for its current authenticated owner.
     * The binding and every technical fact are read again from the exact admitted payload. */
    synchronized NormalizedTechnicalContract nativeTechnical(ResourceServer.Principal caller, UUID receipt,
            String bindingRevision, UUID correlation) {
        return nativeTechnical(caller, receipt, bindingRevision, correlation, Operation.READ_RECEIPT);
    }

    private NormalizedTechnicalContract nativeTechnical(ResourceServer.Principal caller, UUID receipt,
            String bindingRevision, UUID correlation, Operation access) {
        String provider = security.provider(caller, access, correlation)
                .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
        var packet = inbox.pending(receipt).orElseThrow().packet();
        if (packet.intent() != null || !packet.provider().equals(provider)
                || !packet.issuer().equals(caller.issuer())) throw new NoSuchElementException();
        byte[] bytes = Base64.getDecoder().decode(packet.payloadBase64());
        if (!digest(bytes).equals(packet.digest())) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        var history = journal.inspect(receipt);
        if (history.validation().isEmpty() || !Set.of("VALIDATED", "APPROVED", "PUBLISHED")
                .contains(history.state(policy))) throw new IllegalStateException("NATIVE_NOT_VALIDATED");
        var model = ModelFactory.createDefaultModel();
        try {
            var affected = grammar.parse(bytes, model);
            for (String id : affected)
                if (!provider.equals(owners.get(id))) throw new SecurityException("RESOURCE_DENIED");
            security.provider(caller, access, correlation)
                    .filter(provider::equals).orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
            return nativeProjection(packet,bytes,model,bindingRevision);
        } finally { model.close(); }
    }

    private NormalizedTechnicalContract nativeProjection(RegistrationInbox.Packet packet,byte[] bytes,
            Model model,String bindingRevision) {
            String root = "https://karabakom.org/karabakom/ontology/";
            var binding = model.getResource(bindingRevision);
            var revision = nativeLiteral(binding, root + "core/versionIdentifier");
            if (!binding.hasProperty(org.apache.jena.vocabulary.RDF.type,
                            model.getResource(root + "core/ResourceVersion")))
                throw new IllegalArgumentException("INVALID_NATIVE_REVISION");
            var stableBinding = nativeResource(binding, root + "core/isVersionOf");
            var operation = nativeResource(binding, root + "interface/usesOperation");
            String identity = nativeLiteral(operation, root + "interface/operationIdentifier");
            var input = nativeDirection(binding, model, true);
            var output = nativeDirection(binding, model, false);
            var selectors = nativeCorrespondences(binding, model, input, output);
            var entry = new JsonObject();
            entry.addProperty("name", identity);
            var comments = operation.listProperties(org.apache.jena.vocabulary.RDFS.comment).toList();
            if (comments.size() > 1) throw new IllegalArgumentException("AMBIGUOUS_NATIVE_DESCRIPTION");
            if (!comments.isEmpty()) entry.addProperty("description", comments.getFirst().getString());
            entry.addProperty("stableBinding", stableBinding.getURI());
            entry.addProperty("bindingRevision", binding.getURI());
            entry.addProperty("operation", operation.getURI());
            entry.addProperty("offeringRevision", nativeResource(binding, root + "interface/exposesOfferingRevision").getURI());
            entry.addProperty("contractRevision", nativeResource(binding, root + "interface/implementsContractRevision").getURI());
            entry.addProperty("protocol", nativeResource(operation, root + "interface/protocol").getURI());
            entry.addProperty("protocolVersion", nativeLiteral(operation, root + "interface/protocolVersion"));
            entry.addProperty("interactionMode", nativeResource(binding, root + "interface/interactionMode").getURI());
            var endpoint = nativeResource(operation, root + "interface/usesEndpoint");
            entry.addProperty("endpoint", endpoint.getURI());
            entry.addProperty("accessLocation", nativeLiteral(endpoint, root + "interface/accessLocation"));
            entry.addProperty("transport", nativeLiteral(endpoint, root + "interface/transport"));
            entry.addProperty("schemaDialect", nativeOptionalLiteral(binding, root + "interface/technicalSchemaDialect"));
            entry.add("selectors", selectors);
            entry.add("containers", selectors.get("containers"));
            input.entrySet().forEach(e -> entry.add(e.getKey(), e.getValue()));
            output.entrySet().forEach(e -> entry.add(e.getKey(), e.getValue()));
            var inventory = new JsonObject();
            inventory.add(binding.getURI(), entry);
            var document = new JsonObject();
            document.add("operations", inventory);
            var metadata = new TechnicalMetadata("", "", List.of(new TechnicalMetadata.Operation(binding.getURI(), "",
                    List.of(), List.of(), List.of(), List.of(), List.of())), document.toString());
            var adapter = new IntegrationAdapter.Identity("native", "1");
            var source = new ContractSource(UUID.nameUUIDFromBytes(stableBinding.getURI().getBytes(StandardCharsets.UTF_8)),
                    "native", new IntegrationAdapter.Format("native",
                    "application/n-quads", "1"), adapter);
            var result = new IntegrationAdapter.Result(metadata, List.of());
            return NormalizedTechnicalContract.from(new ContractRevision(source, binding.getURI(), packet.digest(),
                    adapter, packet.composition(), result), bytes);
    }

    private static JsonObject nativeDirection(Resource binding, Model model, boolean input) {
        String base = "https://karabakom.org/karabakom/ontology/interface/";
        String schema = base + (input ? "technicalInputSchema" : "technicalOutputSchema");
        String empty = base + (input ? "emptyTechnicalInput" : "emptyTechnicalOutput");
        boolean hasSchema = binding.hasProperty(model.getProperty(schema));
        boolean isEmpty = binding.hasProperty(model.getProperty(empty), model.createTypedLiteral(true));
        if (hasSchema && isEmpty) throw new IllegalArgumentException("CONTRADICTORY_NATIVE_DIRECTION");
        var result = new JsonObject();
        if (hasSchema) result.add(input ? "inputSchema" : "outputSchema",
                JsonParser.parseString(nativeLiteral(binding, schema)).getAsJsonObject());
        if (isEmpty) result.addProperty(input ? "emptyInput" : "emptyOutput", true);
        for (String relation : List.of("hasCorrespondence", "hasContainer"))
            for (var link : binding.listProperties(model.getProperty(base + relation)).toList()) {
                var location = nativeResource(link.getResource(), base + "location").getURI();
                boolean same = Set.of(base + "PATH", base + "QUERY", base + "ARGUMENT", base + "MESSAGE_INPUT")
                        .contains(location) == input;
                if (same && isEmpty) throw new IllegalArgumentException("CONTRADICTORY_NATIVE_DIRECTION");
            }
        return result;
    }

    private static JsonObject nativeCorrespondences(Resource binding, Model model, JsonObject input, JsonObject output) {
        String root = "https://karabakom.org/karabakom/ontology/";
        String base = root + "interface/";
        var contract = nativeResource(binding, base + "implementsContractRevision");
        var slots = contract.listProperties(model.getProperty(root + "capability/hasParameter")).toList();
        var selectors = new JsonObject();
        var inputSelectors = new JsonObject();
        var outputSelectors = new JsonObject();
        var containers = new JsonObject();
        selectors.add("input", inputSelectors);
        selectors.add("output", outputSelectors);
        selectors.add("containers", containers);
        for (var slotLink : slots) {
            var slot = slotLink.getResource();
            String direction = nativeResource(slot, root + "capability/direction").getURI();
            String minimum = nativeLiteral(slot, root + "capability/minimumCardinality");
            if (!"0".equals(minimum) && (direction.endsWith("/INPUT") && input.has("emptyInput")
                    || direction.endsWith("/OUTPUT") && output.has("emptyOutput")))
                throw new IllegalArgumentException("CONTRADICTORY_NATIVE_DIRECTION");
        }
        for (var link : binding.listProperties(model.getProperty(base + "hasContainer")).toList()) {
            var container = link.getResource();
            String location = nativeResource(container, base + "location").getURI();
            boolean isInput = Set.of(base + "PATH", base + "QUERY", base + "ARGUMENT", base + "MESSAGE_INPUT")
                    .contains(location);
            JsonObject evidence = isInput ? input : output;
            String field = isInput ? "inputSchema" : "outputSchema";
            if (!evidence.has(field) || !"JSON Pointer".equals(nativeLiteral(container, base + "selectorNotation")))
                throw new IllegalArgumentException("MISSING_NATIVE_EVIDENCE");
            String pointer = nativeLiteral(container, base + "selector");
            JsonObject target = nativeSchemaAt(evidence.getAsJsonObject(field), pointer);
            if (!"array".equals(target.has("type") ? target.get("type").getAsString() : "")
                    || !target.has("items") || !target.get("items").isJsonObject())
                throw new IllegalArgumentException("INVALID_NATIVE_CONTAINER");
            var record = new JsonObject();
            record.addProperty("selector", pointer);
            record.addProperty("direction", isInput ? "input" : "output");
            record.add("members", new JsonObject());
            containers.add(container.getURI(), record);
        }
        for (var link : binding.listProperties(model.getProperty(base + "hasCorrespondence")).toList()) {
            var correspondence = link.getResource();
            var slot = nativeResource(correspondence, base + "contractSlot");
            if (slots.stream().noneMatch(row -> row.getResource().equals(slot)))
                throw new IllegalArgumentException("NATIVE_SLOT_CONFLICT");
            String location = nativeResource(correspondence, base + "location").getURI();
            boolean isInput = Set.of(base + "PATH", base + "QUERY", base + "ARGUMENT", base + "MESSAGE_INPUT")
                    .contains(location);
            String direction = nativeResource(slot, root + "capability/direction").getURI();
            if (isInput != direction.endsWith("/INPUT")) throw new IllegalArgumentException("NATIVE_SLOT_CONFLICT");
            JsonObject evidence = isInput ? input : output;
            String field = isInput ? "inputSchema" : "outputSchema";
            if (!evidence.has(field) || !"JSON Pointer".equals(nativeLiteral(correspondence, base + "selectorNotation")))
                throw new IllegalArgumentException("MISSING_NATIVE_EVIDENCE");
            String pointer = nativeLiteral(correspondence, base + "selector");
            if (correspondence.hasProperty(model.getProperty(base + "withinContainer"))) {
                var container = nativeResource(correspondence, base + "withinContainer");
                if (!containers.has(container.getURI())) throw new IllegalArgumentException("NATIVE_CONTAINER_CONFLICT");
                var record = containers.getAsJsonObject(container.getURI());
                if (!(isInput ? "input" : "output").equals(record.get("direction").getAsString()))
                    throw new IllegalArgumentException("NATIVE_CONTAINER_CONFLICT");
                var array = nativeSchemaAt(evidence.getAsJsonObject(field), record.get("selector").getAsString());
                nativeSchemaAt(array.getAsJsonObject("items"), pointer);
                record.getAsJsonObject("members").addProperty(correspondence.getURI(), pointer);
                continue;
            }
            nativeSchemaAt(evidence.getAsJsonObject(field), pointer);
            String name = pointer.substring(pointer.lastIndexOf('/') + 1).replace("~1", "/").replace("~0", "~");
            if ((isInput ? inputSelectors : outputSelectors).has(name))
                throw new IllegalArgumentException("AMBIGUOUS_NATIVE_SELECTOR");
            (isInput ? inputSelectors : outputSelectors).addProperty(name, pointer);
        }
        return selectors;
    }

    private static JsonObject nativeSchemaAt(JsonObject schema, String pointer) {
        if (!pointer.startsWith("/") || pointer.length() > 256 || pointer.contains("~2"))
            throw new IllegalArgumentException("INVALID_NATIVE_SELECTOR");
        var node = schema;
        for (String segment : pointer.substring(1).split("/", -1)) {
            String name = segment.replace("~1", "/").replace("~0", "~");
            if (name.isEmpty() || !node.has("properties") || !node.get("properties").isJsonObject()
                    || !node.getAsJsonObject("properties").has(name)
                    || !node.getAsJsonObject("properties").get(name).isJsonObject())
                throw new IllegalArgumentException("INVALID_NATIVE_SELECTOR");
            node = node.getAsJsonObject("properties").getAsJsonObject(name);
        }
        return node;
    }

    private static Resource nativeResource(Resource subject, String predicate) {
        var rows = subject.listProperties(subject.getModel().getProperty(predicate)).toList();
        if (rows.size() != 1 || !rows.getFirst().getObject().isURIResource())
            throw new IllegalArgumentException("MISSING_NATIVE_EVIDENCE");
        return rows.getFirst().getResource();
    }

    private static String nativeLiteral(Resource subject, String predicate) {
        var rows = subject.listProperties(subject.getModel().getProperty(predicate)).toList();
        if (rows.size() != 1 || !rows.getFirst().getObject().isLiteral())
            throw new IllegalArgumentException("MISSING_NATIVE_EVIDENCE");
        return rows.getFirst().getString();
    }

    private static String nativeOptionalLiteral(Resource subject, String predicate) {
        var rows = subject.listProperties(subject.getModel().getProperty(predicate)).toList();
        if (rows.isEmpty()) return "";
        if (rows.size() != 1 || !rows.getFirst().getObject().isLiteral())
            throw new IllegalArgumentException("CONTRADICTORY_NATIVE_EVIDENCE");
        return rows.getFirst().getString();
    }

    /** Resolve authenticated review evidence for an exact mapping revision. */
    @Override public synchronized EffectiveMappingReviews.Result lookup(ResourceServer.Principal caller, String revision,
            String context) {
        return reviews.lookup(caller,revision,context);
    }

    /** Read the shared decision history at the caller's captured head and evaluation instant. */
    @Override public java.util.Optional<EffectiveMappingReviews.Approval> approval(ResourceServer.Principal caller,
            String revision, String context, UUID snapshot, java.time.Instant at, UUID correlation) {
        return reviews.approval(caller,revision,context,snapshot,at,correlation);
    }

    /** Inspect, issue or publish a semantic decision on the embedded registry owner. */
    @Override public synchronized Object review(ResourceServer.Principal caller, String action,
            Map<String,String> fields, UUID correlation) {
        return reviews.execute(caller,action,fields,correlation);
    }

    /** Project only authenticated, published evidence under the consumer's current grants. */
    @Override public EffectiveAuthority.Result authority(ResourceServer.Principal caller,UUID snapshot,String assertion,String requiredIssuer,UUID correlation) {
        return attestations.effective(caller,snapshot,assertion,requiredIssuer,correlation);
    }

    /** Inspect, endorse, publish or invalidate an immutable provider declaration. */
    @Override public synchronized Object authority(ResourceServer.Principal caller,String action,Map<String,String> fields,UUID correlation) {
        return attestations.execute(caller,action,fields,correlation);
    }

    /** Launch the existing bounded HTTPS listener with the registry management extension. */

    /** Inspect, validate, approve, reject or publish a complete retained packet. */
    @Override public synchronized Object execute(ResourceServer.Principal caller, Operation operation, UUID id, String expected,
            UUID correlation) {
        if (caller != null && caller.administrator() && (operation == Operation.APPROVE || operation == Operation.REJECT))
            throw new SecurityException("RESOURCE_DENIED");
        if (operation == Operation.APPROVE && caller != null && caller.human()) {
            // A human confirmation uses the exact validated plan. The same application
            // immediately invokes the existing publisher under its live publication grant.
            var publisher = security.applicationPublisher();
            var scope = ModelFactory.createDefaultModel();
            try {
                var packet = inbox.pending(id).orElseThrow().packet();
                var resources = grammar.parse(Base64.getDecoder().decode(packet.payloadBase64()),scope);
                security.govern(caller,Operation.READ,resources,correlation);
                security.govern(caller,Operation.APPROVE,resources,correlation);
                security.govern(publisher,Operation.PUBLISH,resources,correlation);
            } finally { scope.close(); }
            var recorded = journal.inspect(id).approval();
            if (recorded.isEmpty() || !recorded.get().evidence().endsWith(" HUMAN_AUTHORIZATION_CODE")
                    || !recorded.get().actor().equals(actor(caller))
                    || !Objects.equals(recorded.get().plan(),expected))
                handle(caller,Operation.APPROVE,id,expected,null,correlation);
            return handle(publisher,Operation.PUBLISH,id,expected,null,correlation);
        }
        return handle(caller, operation, id, expected, null, correlation);
    }


    /** Withdraw the exact published offering revision after checking all current dependencies. */
    @Override public synchronized Object withdraw(ResourceServer.Principal caller, UUID id, String offering,
            String reason, UUID correlation) {
        return handle(caller, Operation.WITHDRAW, id, reason, offering, correlation);
    }

    /** Withdraw an entire qualified publication on exact confirmation of its active members. */
    @Override public synchronized Object withdrawImported(ResourceServer.Principal caller, UUID id, UUID base,
            Set<String> confirmed, String reason, UUID correlation) {
        var scope = Set.copyOf(confirmed);
        if (scope.size() < 2 || scope.size() > 512 || reason == null || reason.isBlank()
                || !reason.matches("[A-Za-z0-9 ._-]{1,160}")) throw new IllegalArgumentException("MALFORMED_REQUEST");
        if (inbox.technical(id).isEmpty() && journal.qualification(id).isPresent()) {
            var packet = inbox.pending(id).orElseThrow().packet();
            if (packet.intent() != null) throw new IllegalStateException("PLAN_MISMATCH");
            var originalResources = registrationResources(inbox.envelope(id).orElseThrow());
            security.govern(caller,Operation.WITHDRAW,originalResources,correlation);
            var active = journal.activePublicationMembers(id,base);
            if (!scope.equals(active)) throw new IllegalStateException("PLAN_MISMATCH");
            var generated = new HashMap<String,String>();
            for (String resource : active) {
                if (originalResources.contains(resource)) continue;
                String original = nativeReferenceSource(resource, caller.administrator());
                if (original == null || !originalResources.contains(original) || !packet.provider().equals(owners.get(original)))
                    throw new SecurityException("RESOURCE_DENIED");
                generated.put(resource,original);
            }
            Runnable authorizeNative = () -> security.govern(caller,Operation.WITHDRAW,scope,generated,correlation);
            authorizeNative.run();
            return journal.withdrawImported(id,base,scope,actor(caller),policy,reason,authorizeNative);
        }
        if (inbox.technical(id).isEmpty()) {
            Runnable authorizeLegacy = () -> security.govern(caller,Operation.WITHDRAW,scope,correlation);
            authorizeLegacy.run();
            var packet = inbox.pending(id).orElseThrow().packet();
            if (packet.intent() == null) throw new NoSuchElementException();
            var intent = inbox.importIntent(packet.issuer(),packet.provider(),packet.intent());
            if (!scope.containsAll(Set.of(intent.bindingRevision(),intent.offeringRevision())))
                throw new NoSuchElementException();
            return journal.withdrawImported(id,base,scope,actor(caller),policy,reason,authorizeLegacy);
        }
        var source = inbox.requireTechnical(id).registration().resource();
        security.govern(caller,Operation.WITHDRAW,Set.of(source),correlation);
        var active = journal.activePublicationMembers(id, base);
        if (!scope.equals(active)) throw new IllegalStateException("PLAN_MISMATCH");
        var generated = new HashMap<String,String>();
        for (String resource : active) {
            if (!resource.startsWith(source + ":published:")) throw new SecurityException("RESOURCE_DENIED");
            generated.put(resource, source);
        }
        Runnable authorize = () -> security.govern(caller,Operation.WITHDRAW,scope,generated,correlation);
        authorize.run();
        return journal.withdrawImported(id,base,scope,actor(caller),policy,reason,authorize);
    }

    private Set<String> registrationResources(RegistrationInbox.Envelope envelope) {
        return registrationResources(envelope,null);
    }

    private Set<String> registrationResources(RegistrationInbox.Envelope envelope,ProviderReadBudget budget) {
        if (budget != null) budget.examine();
        if (!envelope.origin().equals("NATIVE")) {
            var technical = inbox.technical(envelope.id()).orElseThrow().registration();
            if (!envelope.provider().equals(owners.get(technical.resource()))) throw new NoSuchElementException();
            return Set.of(technical.resource());
        }
        var packet = inbox.pending(envelope.id()).orElseThrow().packet();
        var model = ModelFactory.createDefaultModel();
        try {
            var resources = grammar.parse(Base64.getDecoder().decode(packet.payloadBase64()), model);
            if (budget != null) {
                var statements = model.getGraph().find();
                try { while (statements.hasNext()) { budget.examine(); statements.next(); } }
                finally { statements.close(); }
            }
            return resources;
        }
        finally { model.close(); }
    }

    private Object inspectTechnical(ResourceServer.Principal caller, UUID id, UUID correlation) {
        var envelope = inbox.envelope(id).orElseThrow();
        var resources = registrationResources(envelope);
        try { security.govern(caller, Operation.READ, resources, correlation); }
        catch (SecurityException denied) { throw new NoSuchElementException(); }
        var technical = inbox.technical(id).orElseThrow();
        boolean currentSource;
        try {
            inbox.requireTechnical(id);
            security.requireImporter(envelope.issuer(), envelope.client(), envelope.provider(), resources);
            currentSource = true;
        } catch (RuntimeException stale) { currentSource = false; }
        var history = journal.inspect(id);
        var result = new LinkedHashMap<String,Object>();
        result.put("registration", id);
        result.put("intake", Map.of("status", technical.status(), "provider", envelope.provider(),
                "origin", envelope.origin(), "digest", envelope.digest(), "composition", envelope.composition(),
                "received", technical.received().toString()));
        result.put("resources", new TreeSet<>(resources));
        result.put("state", history.state(policy));
        result.put("latest", history.latest().stream().toList());
        result.put("decisions", history.recent());
        result.put("source", Map.of("id", envelope.source(),
                "revision", envelope.revision(), "evidenceReference", envelope.evidenceReference(),
                "configuration", technical.registration().configuration()));
        var q = journal.qualification(id).filter(value -> value.packetDigest().equals(envelope.digest()));
        if (q.isPresent()) {
            var evidence = JsonParser.parseString(q.get().evidence()).getAsJsonObject();
            evidence.remove("issues");
            boolean permitted = true;
            if (evidence.has("identity"))
                for (var grant : evidence.getAsJsonObject("identity").getAsJsonArray("scope"))
                    try { security.govern(caller, Operation.READ, Set.of(grant.getAsString()), correlation); }
                    catch (SecurityException denied) { permitted = false; break; }
            if (permitted) {
                result.put("qualification", Map.of("state", q.get().state(), "revision", q.get().id(),
                        "evidence", evidence));
                if (history.latest().filter(d -> d.state().equals("REJECTED")).isPresent()) result.put("state", "REJECTED");
                else if ("PENDING_CONFIRMATION".equals(q.get().state()) && journal.confirmation(id).isEmpty()
                        && journal.previouslyRejected(q.get(),new ProviderReadBudget())) result.put("state","REJECTED_DUPLICATE");
                else if (!currentSource) result.put("state", "STALE_QUALIFICATION");
                else if (q.get().state().equals("PENDING_CONFIRMATION")) {
                    try {
                        var qualified = currentQualification(q.get(), envelope, resources, store.current().id(), correlation);
                        var confirmed = journal.confirmation(id);
                        boolean direct = confirmed.isPresent()
                                && confirmed.get().qualification().equals(q.get().id())
                                && confirmed.get().associationDigest().equals(qualified.digest());
                        boolean reused = confirmed.isPresent() && history.latest().filter(d ->
                                d.state().equals("PUBLISHED") && d.actor().equals("REUSED_CONFIRMATION")
                                        && d.evidence().equals(confirmed.get().id().toString())).isPresent();
                        if (reused) {
                            var original = journal.qualification(confirmed.get().registration()).orElseThrow();
                            var originalEnvelope = inbox.envelope(confirmed.get().registration()).orElseThrow();
                            var retained = currentQualification(original, originalEnvelope,
                                    registrationResources(originalEnvelope), store.current().id(), correlation);
                            reused = confirmed.get().associationDigest().equals(retained.digest())
                                    && qualified.identity().targets().equals(retained.identity().targets())
                                    && qualified.identity().contracts().equals(retained.identity().contracts())
                                    && qualified.identity().scope().equals(retained.identity().scope())
                                    && qualified.publication().digest().equals(retained.publication().digest());
                        }
                        if (direct || reused) {
                            requireReviewer(confirmed.get().reviewerIssuer(), confirmed.get().reviewerClient(),
                                    confirmed.get().reviewerSubject(), envelope, resources,
                                    reviewerScope(qualified), correlation, null);
                            result.put("confirmation", confirmed.get());
                            result.put("state", history.latest().filter(d -> d.state().equals("PUBLISHED"))
                                    .isPresent() ? "PUBLISHED" : "PENDING_GOVERNED_PUBLICATION");
                        } else result.put("state", "PENDING_CONFIRMATION");
                    } catch (RuntimeException invalid) {
                        result.put("state", "STALE_QUALIFICATION");
                    }
                } else result.put("state", q.get().state());
            }
        }
        security.govern(caller, Operation.READ, resources, correlation);
        return result;
    }

    private Object handle(ResourceServer.Principal caller, Operation operation, UUID id, String expected,
            String offering, UUID correlation) {
        return handle(caller, operation, id, expected, offering, correlation, false);
    }

    private Object handle(ResourceServer.Principal caller, Operation operation, UUID id, String expected,
            String offering, UUID correlation, boolean privateQualification) {
        try { security.govern(caller, operation, Set.of(), correlation); }
        catch (SecurityException denied) {
            if (security.authenticatedContext(caller))
                journal.recordDenial(correlation, id, actor(caller), operation.name(), policy);
            throw denied;
        }
        if (id == null && operation == Operation.READ) {
            var after = Optional.ofNullable(expected).map(UUID::fromString);
            var ids = new ArrayList<UUID>();
            for (var envelope : journal.candidates(after)) {
                if (ids.size() == 16) break;
                try {
                    security.govern(caller, Operation.READ, registrationResources(envelope), correlation);
                    ids.add(envelope.id());
                } catch (SecurityException | NoSuchElementException denied) {
                    // Hide registrations outside current grants or ownership.
                }
            }
            security.govern(caller, operation, Set.of(), correlation);
            return ids;
        }
        if (id != null && operation == Operation.READ && inbox.envelope(id)
                .filter(entry -> !entry.origin().equals("NATIVE")).isPresent())
            return inspectTechnical(caller, id, correlation);
        var pending = inbox.pending(id).orElseThrow();
        var packet = pending.packet();
        var model = ModelFactory.createDefaultModel();
        var definitions = new TreeMap<String,Model>();
        var cleanup = new ModelCleanup();
        Throwable primary = null;
        try {
            if (modelObserver != null) modelObserver.accept(model);
            var bytes = Base64.getDecoder().decode(packet.payloadBase64());
            var affected = grammar.parse(bytes, model);
            try { security.govern(caller, operation, affected, correlation); }
            catch (SecurityException denied) {
                journal.recordDenial(correlation, id, actor(caller), operation.name(), policy);
                throw new NoSuchElementException();
            }
            if (!digest(bytes).equals(packet.digest())) {
                journal.recordFailure(id, store.current().id(), actor(caller), policy, operation.name(), "PAYLOAD_INTEGRITY");
                throw new IllegalArgumentException("PAYLOAD_INTEGRITY");
            }
            if ((operation == Operation.APPROVE || operation == Operation.PUBLISH)
                    && model.contains(null, model.getProperty(
                            "https://karabakom.org/karabakom/ontology/interface/usesOperation")))
                throw new IllegalStateException("ASSOCIATION_CONFIRMATION_REQUIRED");
            Runnable authorize = () -> security.govern(caller, operation, affected, correlation);
            if (operation == Operation.READ) {
                var history = journal.inspect(id);
                var latest = history.latest();
                authorize.run();
                var result = new LinkedHashMap<String,Object>();
                if (packet.intent() != null) {
                    var intent = inbox.importIntent(packet.issuer(),packet.provider(),packet.intent());
                    result.put("importEvidence",com.google.gson.JsonParser.parseString(intent.evidence()));
                    result.put("source",Map.of("id",intent.source(),"configuration",intent.configuration(),
                            "draft",intent.draft(),"content",intent.content()));
                    result.put("assertingActor",List.of(intent.issuer(),intent.client(),intent.subject()));
                    result.put("submittingActor",List.of(packet.issuer(),packet.client(),packet.subject()));
                    result.put("importIntent",packet.intent());
                }
                result.putAll(Map.of("registration", id, "intake", Map.of("status", pending.status(), "provider", packet.provider(),
                                "digest", packet.digest(), "composition", packet.composition(), "received", pending.received().toString()),
                        "state", history.state(policy),
                        "latest", latest.stream().toList(), "validation", history.validation().stream().toList(),
                        "approval", history.approval().stream().toList(), "decisions", history.recent(),
                        "description", new String(bytes, StandardCharsets.UTF_8), "resources", new TreeSet<>(affected)));
                journal.qualification(id).filter(q -> q.packetDigest().equals(packet.digest()))
                        .ifPresent(q -> {
                            var privateEvidence = JsonParser.parseString(q.evidence()).getAsJsonObject();
                            privateEvidence.remove("issues");
                            try {
                                if (privateEvidence.has("identity"))
                                    for (var grant : privateEvidence.getAsJsonObject("identity").getAsJsonArray("scope"))
                                        security.govern(caller, Operation.READ, Set.of(grant.getAsString()), correlation);
                            } catch (SecurityException unavailable) { return; }
                            result.put("qualification", Map.of("state", q.state(), "revision", q.id(),
                                    "evidence", privateEvidence));
                            if (latest.filter(d -> d.state().equals("REJECTED")).isPresent()) {
                                result.put("state", "REJECTED");
                                return;
                            }
                            if ("PENDING_CONFIRMATION".equals(q.state()) && journal.confirmation(id).isEmpty()
                                    && journal.previouslyRejected(q,new ProviderReadBudget())) {
                                result.put("state","REJECTED_DUPLICATE");
                                return;
                            }
                            if (!q.state().equals("PENDING_CONFIRMATION")) {
                                result.put("state", q.state());
                                return;
                            }
                            try {
                                var qualified = currentNativeQualification(q, packet, affected, store.current().id(), correlation);
                                var confirmed = journal.confirmation(id);
                                if (confirmed.isPresent() && confirmed.get().qualification().equals(q.id())
                                        && confirmed.get().associationDigest().equals(qualified.digest())) {
                                    requireReviewer(confirmed.get().reviewerIssuer(), confirmed.get().reviewerClient(),
                                            confirmed.get().reviewerSubject(), packet, affected,
                                            reviewerScope(qualified), correlation, null);
                                    result.put("confirmation", confirmed.get());
                                    result.put("state", latest.filter(d -> d.state().equals("PUBLISHED"))
                                            .isPresent() ? "PUBLISHED" : "PENDING_GOVERNED_PUBLICATION");
                                } else result.put("state", "PENDING_CONFIRMATION");
                            } catch (RuntimeException invalid) {
                                result.put("state", "STALE_QUALIFICATION");
                            }
                        });
                authorize.run();
                return result;
            }
            var prior = journal.latest(id);
            var base = store.current();
            String actor = actor(caller);
            try {
                return transition(caller, operation, id, expected, correlation, packet, model, definitions, affected,
                        authorize, prior, base, actor, offering, cleanup, privateQualification);
            } catch (RuntimeException failure) {
                String diagnostic = Objects.toString(failure.getMessage(), "");
                if (!Set.of("RESOURCE_DENIED","IMMUTABLE_REVISION_CONFLICT","PROHIBITED_ASSERTION",
                        "PLAN_MISMATCH","PLAN_REQUIRED","STALE_SNAPSHOT","TERMINAL_REGISTRATION",
                        "REQUIRED_CURRENT_DEPENDENCY","INACTIVE_DEFINITION","WITHDRAWAL_REQUIRES_INDEPENDENT_PACKET","SEMANTIC_ADMISSION_FAILED").contains(diagnostic))
                    diagnostic = "OPERATION_FAILED";
                if (!transferred(failure))
                    journal.recordFailure(id, base.id(), actor, policy, operation.name(), diagnostic);
                throw failure;
            }
        } catch (RuntimeException | Error failure) {
            primary = failure;
            throw failure;
        } finally {
            try { closeModels(cleanup.definitions ? definitions.values() : List.of(), cleanup.model ? model : null); }
            catch (RuntimeException | Error closeFailure) {
                if (primary == null) throw closeFailure;
                primary.addSuppressed(closeFailure);
            }
        }
    }

    private static void closeModels(Collection<Model> models, Model additional) {
        var seen = new IdentityHashMap<Model,Boolean>();
        Throwable failure = null;
        for (Model model : models) {
            if (seen.put(model,Boolean.TRUE) != null) continue;
            try { model.close(); }
            catch (RuntimeException | Error closeFailure) {
                if (failure == null) failure = closeFailure;
                else failure.addSuppressed(closeFailure);
            }
        }
        if (additional != null && seen.put(additional,Boolean.TRUE) == null) {
            try { additional.close(); }
            catch (RuntimeException | Error closeFailure) {
                if (failure == null) failure = closeFailure;
                else failure.addSuppressed(closeFailure);
            }
        }
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException runtime) throw runtime;
    }

    static void closePreserving(Model model, Throwable primary) {
        try { model.close(); }
        catch (RuntimeException | Error closeFailure) {
            if (primary == null) throw closeFailure;
            primary.addSuppressed(closeFailure);
        }
    }

    private static final class ModelCleanup {
        boolean model = true;
        boolean definitions = true;
    }

    static boolean transferred(RuntimeException failure) {
        return failure.getCause() instanceof java.util.concurrent.TimeoutException
                && Set.of("PERSISTENCE_DEADLINE_CANCELLED", "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN")
                        .contains(failure.getMessage())
                || failure.getCause() instanceof InterruptedException
                && Set.of("PERSISTENCE_CALLER_INTERRUPTED_CANCELLED", "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN")
                        .contains(failure.getMessage());
    }

    private Object transition(ResourceServer.Principal caller, Operation operation, UUID id, String expected,
            UUID correlation, RegistrationInbox.Packet packet, Model model, Map<String,Model> definitions, Set<String> affected,
            Runnable authorize, Optional<RegistryJournal.Decision> prior, EnterpriseKnowledgeStore.Snapshot base, String actor,
            String offering, ModelCleanup cleanup, boolean privateQualification) {
        if (operation == Operation.WITHDRAW) {
            if (expected == null || !expected.matches("[A-Za-z0-9 ._-]{1,160}") || expected.isBlank())
                throw new IllegalArgumentException("MALFORMED_REQUEST");
            if (offering == null || !affected.contains(offering) || !model.getResource(offering).hasProperty(model.getProperty(
                    "https://karabakom.org/karabakom/ontology/capability/providerDeclaration")))
                throw new IllegalArgumentException("MALFORMED_REQUEST");
            String graph = null;
            // Legacy manual publication retains its exact packet comparison. Qualified Native
            // publication resolves the canonical graph from trusted journal provenance.
            if (journal.qualification(id).isEmpty()) {
                try { graph = journal.existingGraphs(base.id(),Set.of(offering),model,model::close).get(offering); }
                catch (RuntimeException failure) {
                    if (transferred(failure)) cleanup.model = false;
                    throw failure;
                }
            }
            return journal.withdraw(id, base.id(), graph, offering, actor, policy, expected, authorize);
        }
        if (operation == Operation.REJECT) return journal.reject(id, base.id(), actor, policy, authorize);
        if (operation == Operation.PUBLISH && prior.filter(d -> d.state().equals("PUBLISHED")).isPresent()) {
            if (!prior.get().plan().equals(expected)) throw new IllegalStateException("PLAN_MISMATCH");
            if (packet.intent() != null) {
                var intent = inbox.importIntent(packet.issuer(),packet.provider(),packet.intent());
                security.requireImportOperator(caller.issuer(),caller.client(),caller.subject(),Operation.PUBLISH,
                        affected,intent.provider(),new HashSet<>(List.of(intent.client(),packet.client())),
                        new HashSet<>(List.of(intent.subject(),packet.subject())));
            }
            authorize.run();
            return prior.get();
        }
        security.requireSubmitter(packet.issuer(), packet.client(), packet.provider(), affected);
        if (caller.client().equals(packet.client()) || affected.stream().anyMatch(r -> !packet.provider().equals(owners.get(r))))
            throw new SecurityException("RESOURCE_DENIED");
        if (!base.metadata().composition().equals(packet.composition())) throw new IllegalArgumentException("COMPOSITION_MISMATCH");
        var subjects = new TreeSet<String>();
        model.listSubjects().forEachRemaining(subject -> subjects.add(subject.getURI()));
        Map<String,String> found;
        try { found = journal.existingGraphs(base.id(), affected, model, model::close); }
        catch (RuntimeException failure) {
            if (transferred(failure)) cleanup.model = false;
            throw failure;
        }
        var existing = new TreeMap<>(found);
        for (var subject : model.listSubjects().toList()) {
            String iri = subject.getURI();
            String graph = graphFor(iri);
            if (existing.containsKey(iri)) {
                if (!base.active().contains(existing.get(iri))) throw new IllegalArgumentException("INACTIVE_DEFINITION");
            } else {
                var definition = ModelFactory.createDefaultModel();
                definitions.put(graph, definition);
                if (modelObserver != null) modelObserver.accept(definition);
                definition.add(subject.listProperties());
            }
        }
        // The declaration grant permits publication as an assertion only. Mapping review
        // and validation evidence have no supported issuance path through this adapter.
        SubmissionPolicy.requireMappingProposal(model);
        boolean declaration = false;
        for (var row : model.listStatements().toList()) {
            String predicate = row.getPredicate().getURI();
            String object = row.getObject().isURIResource() ? row.getResource().getURI() : "";
            if (predicate.startsWith(GOVERNANCE) && !DECLARATION_FIELDS.contains(predicate.substring(GOVERNANCE.length()))
                    || object.startsWith(GOVERNANCE) && !DECLARATION_TERMS.contains(object.substring(GOVERNANCE.length())))
                throw new IllegalArgumentException("PROHIBITED_ASSERTION");
            declaration |= predicate.startsWith(GOVERNANCE) || object.startsWith(GOVERNANCE);
        }
        // The assessor may validate provider claims privately. Only an authorized declaration
        // issuer may advance them through the ordinary governance path.
        if (declaration && !privateQualification) security.govern(caller, Operation.DECLARATION, affected, correlation);
        var effect = new PublicationPlan(id, packet.digest(), packet.composition(), base.id(), packet.provider(),
                List.copyOf(new TreeSet<>(affected)), List.copyOf(subjects), Collections.unmodifiableMap(existing),
                List.copyOf(definitions.keySet()), revisionLinks(model, "isVersionOf"), revisionLinks(model, "supersedesVersion"), policy);
        String description = new com.google.gson.Gson().toJson(effect);
        UUID expectedApproval = null;
        // The four-triple initial Application inventory contains no semantic association.
        if (packet.intent() != null || !initialApplication(model)) {
            if (operation == Operation.APPROVE && !caller.human())
                throw new SecurityException("HUMAN_CONFIRMATION_REQUIRED");
            if (operation == Operation.PUBLISH) {
                var approval = journal.inspect(id).approval().orElseThrow(
                        () -> new IllegalStateException("PLAN_MISMATCH"));
                if (!approval.evidence().endsWith(" HUMAN_AUTHORIZATION_CODE"))
                    throw new SecurityException("HUMAN_CONFIRMATION_REQUIRED");
                expectedApproval = approval.id();
            }
        }
        if (packet.intent() != null) {
            var intent = inbox.importIntent(packet.issuer(),packet.provider(),packet.intent());
            if (!base.id().equals(intent.base())) throw new ConcurrentModificationException("STALE_SNAPSHOT");
            description += " import-v1=" + packet.intent();
            var clients = new HashSet<>(List.of(intent.client(),packet.client()));
            var subjectsOwning = new HashSet<>(List.of(intent.subject(),packet.subject()));
            var review = operation == Operation.PUBLISH ? journal.inspect(id).approval().orElseThrow() : null;
            if (review != null) expectedApproval = review.id();
            boolean includesDeclaration = declaration;
            Runnable live = authorize;
            authorize = () -> {
                live.run();
                security.requireImporter(intent.issuer(),intent.client(),intent.provider(),affected);
                security.requireAssertionReader(intent.client());
                security.requireImporter(packet.issuer(),packet.client(),packet.provider(),affected);
                security.requireImportOperator(caller.issuer(),caller.client(),caller.subject(),operation,
                        affected,intent.provider(),clients,subjectsOwning);
                if (operation == Operation.APPROVE) security.govern(caller,Operation.READ,affected,correlation);
                if (includesDeclaration) security.govern(caller,Operation.DECLARATION,affected,correlation);
                if (review != null) {
                    var identity = review.actor().split(" ",3);
                    for (Operation grant : List.of(Operation.READ,Operation.APPROVE))
                        security.requireImportOperator(identity[0],identity[1],identity[2],grant,
                                affected,intent.provider(),clients,subjectsOwning);
                }
            };
            authorize.run();
        }
        String plan = digest(description.getBytes(StandardCharsets.UTF_8));
        if (operation == Operation.VALIDATE) {
            boolean initial = packet.intent() == null && existing.isEmpty() && initialApplication(model);
            RegistryJournal.Decision validation;
            try {
                validation = journal.validate(id, base.id(), plan, actor, policy, description,
                        model, definitions, authorize, () -> closeModels(definitions.values(), model));
            } catch (RuntimeException failure) {
                if (transferred(failure)) { cleanup.model = false; cleanup.definitions = false; }
                throw failure;
            }
            if (initial && !declaration && security.permitsAutomaticApplication(packet.provider(), packet.composition(), affected))
                return journal.approve(id, base.id(), plan, "system:automatic-application-v1", policy, authorize);
            return validation;
        }
        if (!plan.equals(expected)) throw new IllegalStateException("PLAN_MISMATCH");
        if (operation == Operation.APPROVE) return journal.approve(id, base.id(), plan, actor, policy,
                caller.human(),authorize);
        if (operation == Operation.PUBLISH) {
            try {
                return journal.publishApproved(id, base.id(), plan, actor, policy, definitions, expectedApproval, authorize,
                        () -> closeModels(definitions.values(), null));
            } catch (RuntimeException failure) {
                if (transferred(failure)) cleanup.definitions = false;
                throw failure;
            }
        }
        throw new SecurityException("RESOURCE_DENIED");
    }

    private static String actor(ResourceServer.Principal caller) {
        return caller.issuer() + " " + caller.client() + " " + caller.subject();
    }

    static String graphFor(String iri) {
        return Tdb2KnowledgeStore.definitionGraph(iri);
    }

    // Exactly four statements and two distinct subjects. No unclassified assertion can accompany the addition.
    private static boolean initialApplication(Model model) {
        String root = "https://karabakom.org/karabakom/ontology/";
        var type = org.apache.jena.vocabulary.RDF.type;
        var applications = model.listSubjectsWithProperty(type, model.getResource(root + "asset/Application")).toList();
        var revisions = model.listSubjectsWithProperty(type, model.getResource(root + "core/ResourceVersion")).toList();
        if (model.size() != 4 || applications.size() != 1 || revisions.size() != 1) return false;
        var revision = revisions.getFirst();
        return !revision.equals(applications.getFirst())
                && revision.hasProperty(model.getProperty(root + "core/isVersionOf"), applications.getFirst())
                && revision.hasProperty(model.getProperty(root + "core/versionIdentifier"), "1");
    }

    private static Map<String,List<String>> revisionLinks(Model model, String property) {
        var links = new TreeMap<String,List<String>>();
        for (var link : model.listStatements(null,model.getProperty("https://karabakom.org/karabakom/ontology/core/"+property),
                (RDFNode)null).toList()) {
            links.computeIfAbsent(link.getSubject().getURI(), ignored -> new ArrayList<>()).add(link.getResource().getURI());
        }
        links.replaceAll((subject,objects) -> objects.stream().sorted().toList());
        return Collections.unmodifiableMap(links);
    }

    /** Canonical additive membership effect persisted with its successful validation evidence. */
    private record PublicationPlan(UUID registration, String payloadDigest, String composition, UUID base,
            String owner, List<String> scope, List<String> definitions, Map<String,String> existing,
            List<String> addedGraphs, Map<String,List<String>> revisions, Map<String,List<String>> successors, String policy) {}

    static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
