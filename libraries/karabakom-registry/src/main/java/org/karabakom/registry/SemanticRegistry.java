// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import org.apache.jena.rdf.model.*;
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
    private static final String GOVERNANCE = "https://karabakom.org/karabakom/ontology/governance/";
    private static final Set<String> DECLARATION_TERMS = Set.of("GovernancePolicy","GovernanceDeclaration",
            "ResponsibilityAssignment","AuthorityAssertion","AccessRequirement","UsageConstraint",
            "ClassificationAssignment","FreshnessRequirement","EvidenceReference");
    private static final Set<String> DECLARATION_FIELDS = Set.of("aboutResource","aboutRevision","policyRevision",
            "actor","issuer","scope","responsibilityRole","authorityRole","securityScheme","requiredPermission",
            "consumerCategory","purpose","organization","classificationScheme","classification","representation",
            "declaredAt","validFrom","validUntil","maximumAgeSeconds","evidence","observedAt","sourceRevision","sha256","mediaType");
    private final ResourceServer security;
    private final EnterpriseKnowledgeStore store;
    private final RegistryJournal journal;
    private final RegistrationInbox inbox;
    private final Map<String,String> owners;
    private final SubmissionPolicy grammar = new SubmissionPolicy();
    private final String policy;
    private final MappingReviews reviews;
    private final EnterpriseSemanticCatalog catalog;
    private final AuthorityAttestations attestations;
    private final java.util.function.Consumer<Model> modelObserver;

    /** Assemble within the trusted process that owns the open enterprise store. */
    public SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore store, Map<String,String> owners) {
        this(security, store, owners, null);
    }

    // Per-instance test observation of request-local model creation.
    SemanticRegistry(ResourceServer security, EnterpriseKnowledgeStore store, Map<String,String> owners,
            java.util.function.Consumer<Model> modelObserver) {
        this.security = security;
        this.store = store;
        this.journal = (RegistryJournal)store;
        this.inbox = (RegistrationInbox)store;
        this.owners = Map.copyOf(owners);
        this.policy = RegistrationService.publicationPolicyIdentity(security, owners);
        this.attestations=new AuthorityAttestations(store,security,this.owners,policy,grammar);
        this.reviews = new MappingReviews(security,store,this.owners,policy,grammar);
        this.catalog = new EnterpriseSemanticCatalog(store, security);
        this.modelObserver = modelObserver;
    }

    /** Access the governed provider-independent catalog on this registry owner. */
    public EnterpriseSemanticCatalog catalog() { return catalog; }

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
    public static void main(String[] args) throws IOException { RegistrationHttp.start(args, SemanticRegistry::new); }

    /** Inspect, validate, approve, reject or publish a complete retained packet. */
    @Override public synchronized Object execute(ResourceServer.Principal caller, Operation operation, UUID id, String expected,
            UUID correlation) {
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

    /** Withdraw a published import only on exact confirmation of the revision and owned members. */
    @Override public synchronized Object withdrawImported(ResourceServer.Principal caller, UUID id, UUID base,
            Set<String> confirmed, String reason, UUID correlation) {
        var scope = Set.copyOf(confirmed);
        if (scope.size() < 2 || scope.size() > 512 || reason == null || reason.isBlank()
                || !reason.matches("[A-Za-z0-9 ._-]{1,160}")) throw new IllegalArgumentException("MALFORMED_REQUEST");
        Runnable authorize = () -> security.govern(caller,Operation.WITHDRAW,scope,correlation);
        authorize.run();
        var packet = inbox.pending(id).orElseThrow().packet();
        if (packet.intent() == null) throw new NoSuchElementException();
        var intent = inbox.importIntent(packet.issuer(),packet.provider(),packet.intent());
        if (!scope.containsAll(Set.of(intent.bindingRevision(),intent.offeringRevision()))) throw new NoSuchElementException();
        return journal.withdrawImported(id,base,scope,actor(caller),policy,reason,authorize);
    }

    private Object handle(ResourceServer.Principal caller, Operation operation, UUID id, String expected,
            String offering, UUID correlation) {
        try { security.govern(caller, operation, Set.of(), correlation); }
        catch (SecurityException denied) {
            if (security.authenticatedContext(caller))
                journal.recordDenial(correlation, id, actor(caller), operation.name(), policy);
            throw denied;
        }
        if (id == null && operation == Operation.READ) {
            var after = Optional.ofNullable(expected).map(UUID::fromString);
            var ids = journal.list(after, entry -> {
                var packet = entry.packet();
                var assertions = ModelFactory.createDefaultModel();
                try {
                    var scope = grammar.parse(Base64.getDecoder().decode(packet.payloadBase64()), assertions);
                    security.govern(caller, Operation.READ, scope, correlation);
                    return true;
                } catch (SecurityException denied) { return false; }
                finally { assertions.close(); }
            });
            security.govern(caller, operation, Set.of(), correlation);
            return ids;
        }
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
                authorize.run();
                return result;
            }
            var prior = journal.latest(id);
            var base = store.current();
            String actor = actor(caller);
            try {
                return transition(caller, operation, id, expected, correlation, packet, model, definitions, affected,
                        authorize, prior, base, actor, offering, cleanup);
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
            String offering, ModelCleanup cleanup) {
        if (operation == Operation.WITHDRAW) {
            if (expected == null || !expected.matches("[A-Za-z0-9 ._-]{1,160}") || expected.isBlank())
                throw new IllegalArgumentException("MALFORMED_REQUEST");
            if (offering == null || !affected.contains(offering) || !model.getResource(offering).hasProperty(model.getProperty(
                    "https://karabakom.org/karabakom/ontology/capability/providerDeclaration")))
                throw new IllegalArgumentException("MALFORMED_REQUEST");
            String graph;
            try { graph = journal.existingGraphs(base.id(),Set.of(offering),model,model::close).get(offering); }
            catch (RuntimeException failure) {
                if (transferred(failure)) cleanup.model = false;
                throw failure;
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
        if (declaration) security.govern(caller, Operation.DECLARATION, affected, correlation);
        var effect = new PublicationPlan(id, packet.digest(), packet.composition(), base.id(), packet.provider(),
                List.copyOf(new TreeSet<>(affected)), List.copyOf(subjects), Collections.unmodifiableMap(existing),
                List.copyOf(definitions.keySet()), revisionLinks(model, "isVersionOf"), revisionLinks(model, "supersedesVersion"), policy);
        String description = new com.google.gson.Gson().toJson(effect);
        UUID expectedApproval = null;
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
            if (initial && security.permitsAutomaticApplication(packet.provider(), packet.composition(), affected))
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
        return "urn:karabakom:enterprise:assertions:r-" + digest(iri.getBytes(StandardCharsets.UTF_8));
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
