// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.persistence.*;
import org.karabakom.persistence.RegistryJournal.*;
import org.karabakom.registration.SubmissionPolicy;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Principal;
import org.karabakom.setup.ProviderPolicy.Jurisdiction;

/** Reviews the original, published directional mapping proposal. The initial profile admits
 * a closed packet with two designation endpoints and one context. Extended reviews bind
 * bounded definitions from explicitly granted subjects under the same head. Exact packet bytes and
 * the immutable published definitions must agree. Only the private issuance index can
 * establish an effective decision. Read access covers the complete history in one jurisdiction. */
final class MappingReviews {
    private static final String M = "https://karabakom.org/karabakom/ontology/mapping/";
    private static final String CORE = "https://karabakom.org/karabakom/ontology/core/";
    private final ResourceServer security;
    private final EnterpriseKnowledgeStore store;
    private final RegistryJournal journal;
    private final RegistrationInbox inbox;
    private final PublishedDescription descriptions;
    private final Map<String,String> owners;
    private final String policy;
    private final SubmissionPolicy grammar;

    MappingReviews(ResourceServer security, EnterpriseKnowledgeStore store, RegistryJournal journal,
            RegistrationInbox inbox, PublishedDescription descriptions, Map<String,String> owners, String policy, SubmissionPolicy grammar) {
        this.security = security;
        this.store = store;
        this.journal = journal;
        this.inbox = inbox;
        this.descriptions = descriptions;
        this.owners = owners;
        this.policy = policy;
        this.grammar = grammar;
    }

    private record Binding(RegistrationInbox.Packet packet, String relation, List<String> triples, String bindingDigest) {
        String digest() { return bindingDigest == null ? packet.digest() : bindingDigest; }
    }

    private static void deny() { throw new SecurityException("RESOURCE_DENIED"); }
    /** Preserve the confidential HTTP denial while distinguishing unsupported material inside the registry. */
    private static final class UnsupportedBinding extends SecurityException {
        UnsupportedBinding() { super("RESOURCE_DENIED"); }
    }

    private static void unsupported() { throw new UnsupportedBinding(); }
    private static void malformed() { throw new IllegalArgumentException("MALFORMED_REQUEST"); }

    private Binding bind(UUID receipt, Jurisdiction scope, EnterpriseKnowledgeStore.Snapshot head) {
        if (resources(scope).stream().anyMatch(id -> !scope.owner().equals(owners.get(id)))) deny();
        var entry = inbox.pending(receipt);
        if (entry.isEmpty()) deny();
        var packet = entry.orElseThrow().packet();
        if (!scope.owner().equals(packet.provider())) deny();
        var model = ModelFactory.createDefaultModel();
        boolean callerCloses = true;
        Throwable primary = null;
        try {
            var bytes = Base64.getDecoder().decode(packet.payloadBase64());
            grammar.parse(bytes,model);
            var subjects = model.listSubjects().toList().stream().map(Resource::getURI).collect(java.util.stream.Collectors.toSet());
            if (!subjects.equals(resources(scope)) || !head.metadata().composition().equals(packet.composition())
                    || !SemanticRegistry.digest(bytes).equals(packet.digest())) deny();
            var publication = journal.latest(receipt).filter(d -> d.state().equals("PUBLISHED")).orElseThrow(MappingReviews::denied);
            String revisionGraph = SemanticRegistry.graphFor(scope.revision());
            if (store.snapshot(publication.base()).active().contains(revisionGraph)) deny();
            Map<String,String> graphs;
            try { graphs = journal.existingGraphs(head.id(),subjects,model,model::close); }
            catch (RuntimeException failure) {
                if (SemanticRegistry.transferred(failure)) callerCloses = false;
                throw failure;
            }
            if (!graphs.keySet().equals(subjects) || !head.active().containsAll(graphs.values())
                    || !revisionGraph.equals(graphs.get(scope.revision()))) deny();
            var r = model.getResource(scope.revision());
            if (!r.hasProperty(RDF.type,model.getResource(M+"MappingRevision"))
                    || !iri(r,CORE+"isVersionOf").equals(scope.mapping()) || !iri(r,M+"source").equals(scope.source())
                    || !iri(r,M+"target").equals(scope.target()) || !iri(r,M+"context").equals(scope.context())) deny();
            if (model.listStatements().toList().stream().anyMatch(row -> !ORIGINAL_PREDICATES.contains(row.getPredicate().getURI())))
                return extendedBinding(scope,head,model,packet,bytes,iri(r,M+"relation"));
            checkEndpoint(model.getResource(scope.source()),scope.sourceRole());
            checkEndpoint(model.getResource(scope.target()),scope.targetRole());
            return new Binding(packet,iri(r,M+"relation"),new String(bytes,StandardCharsets.UTF_8).lines().toList(),null);
        } catch (RuntimeException | Error failure) {
            primary = failure;
            throw failure;
        } finally { if (callerCloses) SemanticRegistry.closePreserving(model,primary); }
    }

    private static final Set<String> ORIGINAL_PREDICATES=Set.of(RDF.type.getURI(), CORE+"isVersionOf",
            CORE+"versionIdentifier", CORE+"supersedesVersion", M+"source", M+"target", M+"relation",
            M+"context", M+"designation", M+"endpointRole", M+"businessPurpose");

    private static final Set<String> CONTEXT = Set.of(M+"organization",M+"observedSubject",M+"informationRole",
            M+"identifierScheme",M+"unit",M+"temporalBasis",M+"observationGrain",M+"observationDate",M+"namingAuthority");

    private static void validatePacketRoles(Jurisdiction scope,Model proposal) {
        if (resources(scope).size()!=5) unsupported();
        var types=Map.of(scope.mapping(),"SemanticMapping",scope.revision(),"MappingRevision",
                scope.source(),"MappingEndpoint",scope.target(),"MappingEndpoint",scope.context(),"MappingContext");
        for (var entry : types.entrySet()) {
            var subject=proposal.getResource(entry.getKey());
            if (!iri(subject,RDF.type.getURI()).equals(M+entry.getValue())) unsupported();
            for (var row : subject.listProperties().toList()) {
                String predicate=row.getPredicate().getURI();
                if (predicate.equals(RDF.type.getURI())) continue;
                boolean supported=switch (entry.getValue()) {
                    case "MappingRevision" -> Set.of(CORE+"isVersionOf",CORE+"versionIdentifier",CORE+"supersedesVersion",
                            M+"source",M+"target",M+"relation",M+"context").contains(predicate);
                    case "MappingContext" -> predicate.equals(M+"businessPurpose") || CONTEXT.contains(predicate);
                    case "MappingEndpoint" -> Set.of(M+"designation",CORE+"hasSemanticReference",M+"ownedElement",
                            M+"stableResource",M+"resourceRevision",M+"ownerRevision",M+"endpointRole").contains(predicate);
                    default -> false;
                };
                if (!supported) unsupported();
            }
        }
    }

    private Binding extendedBinding(Jurisdiction scope, EnterpriseKnowledgeStore.Snapshot head, Model proposal,
            RegistrationInbox.Packet packet, byte[] bytes, String relation) {
        validatePacketRoles(scope,proposal);
        var permitted = publicationScope(scope);
        if (scope.dependencies().isEmpty()) deny();
        var context = proposal.getResource(scope.context());
        for (var row : context.listProperties().toList()) {
            if (!row.getPredicate().equals(RDF.type) && !permitted.contains(iri(context,row.getPredicate().getURI()))) deny();
        }
        try (var view = (descriptions == null ? (PublishedDescription)store : descriptions)
                .describe(scope.dependencies(),512,System.nanoTime()+2_000_000_000L)) {
            if (!view.snapshot().equals(head.id())) throw new IllegalStateException("STALE_SNAPSHOT");
            var facts = new TreeSet<String>();
            String date=context.hasProperty(proposal.getProperty(M+"observationDate")) ? iri(context,M+"observationDate") : null;
            if (context.hasProperty(proposal.getProperty(M+"namingAuthority"))) {
                String scheme=iri(context,M+"identifierScheme");
                var resource=view.model().getResource(scheme);
                if (!iri(context,M+"namingAuthority").equals(iri(resource,ROOT+"data/namingAuthority"))) deny();
                collectDefinition(resource,permitted,facts);
            }
            boolean resolvedDate=bindEndpoint(proposal.getResource(scope.source()),scope.sourceRole(),scope,permitted,view,date,facts);
            resolvedDate|=bindEndpoint(proposal.getResource(scope.target()),scope.targetRole(),scope,permitted,view,date,facts);
            if (date!=null && !resolvedDate) unsupported();
            var lines = new ArrayList<>(new String(bytes,StandardCharsets.UTF_8).lines().toList());
            lines.addAll(facts);
            if (lines.stream().mapToLong(line -> line.getBytes(StandardCharsets.UTF_8).length+1L).sum()>131072) deny();
            String digest = "v2-"+hash(packet.digest()+"\n"+packet.composition()+"\n"+String.join("\n",facts));
            return new Binding(packet,relation,List.copyOf(lines),digest);
        }
    }

    private boolean bindEndpoint(Resource e,String role,Jurisdiction scope,Set<String> permitted,
            PublishedDescription.Description view,String date,Set<String> facts) {
        var definitions=ModelFactory.createDefaultModel();
        try {
            definitions.add(view.model());
            boolean resolvedDate=false;
            boolean exactPin=false;
            for (String predicate : List.of("ownerRevision","resourceRevision","ownedElement")) {
                if (!e.hasProperty(e.getModel().getProperty(M+predicate))) continue;
                String pin = iri(e,M+predicate);
                if (!scope.dependencies().contains(pin)) deny();
                includeHistorical(definitions.getResource(pin),view.references());
                exactPin=true;
            }
            Model historical=exactPin ? view.references() : null;
            var selector = EndpointSelector.resolve(e,definitions,permitted);
            if (selector==null || !role.equals(Objects.requireNonNullElse(selector.role(),"absent"))) deny();
            if (selector.kind().equals("designation")) return false;
            var value = definitions.getResource(selector.value());
            if (selector.kind().equals("citation") && (!value.hasProperty(definitions.getProperty(CORE+"referencedOntologyIRI"))
                    || !value.hasProperty(definitions.getProperty(CORE+"referencedOntologyVersionIRI"))
                    && !value.hasProperty(definitions.getProperty(CORE+"referencedOntologyRelease")))) deny();
            collectDefinition(value,permitted,facts,historical);
            if (selector.ownerRevision()!=null) {
                var owner = definitions.getResource(selector.ownerRevision());
                var links = owner.listProperties().toList().stream().filter(row -> row.getObject().equals(value)
                        && MEMBERSHIP.contains(row.getPredicate().getURI())).toList();
                if (links.size()!=1 || !journal.uniquelyOwned(view.snapshot(),value.getURI(),owner.getURI(),
                        links.getFirst().getPredicate().getURI())) deny();
                for (var row : owner.listProperties().toList()) {
                    if (row.getPredicate().equals(RDF.type) || row.getPredicate().getURI().equals(CORE+"versionIdentifier")
                            || row.getPredicate().getURI().equals(CORE+"isVersionOf") || links.contains(row)
                            || row.getPredicate().getURI().startsWith(ROOT+"data/") && !MEMBERSHIP.contains(row.getPredicate().getURI()))
                        collectStatement(row,permitted,facts);
                }
                if (date!=null) includeHistorical(definitions.getResource(date),historical);
                if (EndpointSelector.observationDate(definitions,owner.getURI(),value.getURI(),date)) {
                    if (!journal.uniquelyOwned(view.snapshot(),date,owner.getURI(),ROOT+"data/hasElement")) deny();
                    var qualifier=definitions.getResource(date);
                    collectDefinition(qualifier,permitted,facts,historical);
                    collectStatement(definitions.createStatement(owner,definitions.getProperty(ROOT+"data/hasElement"),qualifier),
                            permitted,facts);
                    resolvedDate=true;
                }
                var parent = definitions.getResource(iri(owner,CORE+"isVersionOf"));
                includeHistorical(parent,historical);
                String category = switch (links.getFirst().getPredicate().getLocalName()) {
                    case "hasParameter" -> ROOT+"capability/CapabilityContract";
                    case "hasElement" -> ROOT+"data/DataSchema";
                    case "hasCorrespondence" -> ROOT+"interface/ProtocolBinding";
                    default -> throw denied();
                };
                if (!parent.hasProperty(RDF.type,definitions.getResource(category))) deny();
                collectDefinition(parent,permitted,facts,historical);
            }
            return resolvedDate;
        } finally { definitions.close(); }
    }

    private static void includeHistorical(Resource subject,Model historical) {
        if (historical==null) return;
        var retained=historical.listStatements(historical.getResource(subject.getURI()),null,(RDFNode)null).toSet();
        if (retained.isEmpty()) return;
        var active=subject.listProperties().toSet();
        if (!active.isEmpty() && !active.equals(retained)) unsupported();
        subject.getModel().add(new ArrayList<>(retained));
    }

    static void collectDefinition(Resource subject,Set<String> permitted,Set<String> facts) {
        collectDefinition(subject,permitted,facts,null);
    }

    static void collectDefinition(Resource subject,Set<String> permitted,Set<String> facts,Model historical) {
        collectDefinition(subject,permitted,facts,historical,new HashSet<>(),new HashSet<>());
    }

    private static void collectDefinition(Resource subject,Set<String> permitted,Set<String> facts,Model historical,Set<String> path,Set<String> completed) {
        if (path.size()>=4 || !path.add(subject.getURI())) unsupported();
        if (completed.contains(subject.getURI())) { path.remove(subject.getURI()); return; }
        if (!permitted.contains(subject.getURI())) deny();
        includeHistorical(subject,historical);
        if (!subject.hasProperty(RDF.type)) unsupported();
        for (var row : subject.listProperties().toList()) {
            collectStatement(row,permitted,facts);
            String predicate=row.getPredicate().getURI();
            // Only admitted native relationships can import definitions. Designations and native
            // vocabulary are terminal identities. A protected or missing dependency closes this path.
            if (row.getObject().isURIResource() && !row.getResource().getURI().startsWith(ROOT)
                    && !predicate.equals(CORE+"supersedesVersion") && !SubmissionPolicy.designationPredicate(predicate)) {
                if (!DEPENDENCY_EDGES.contains(predicate)) unsupported();
                collectDefinition(row.getResource(),permitted,facts,historical,path,completed);
            }
            if (predicate.equals(CORE+"referencedTermIRI") && !subject.hasProperty(subject.getModel().getProperty(CORE+"referencedOntologyIRI"))) {
                if (!(CORE+"NAMED_INDIVIDUAL").equals(iri(subject,CORE+"referencedTermKind"))) deny();
                collectDefinition(subject.getModel().getResource(row.getString()),permitted,facts,historical,path,completed);
            }
        }
        completed.add(subject.getURI());
        path.remove(subject.getURI());
    }

    private static final String ROOT="https://karabakom.org/karabakom/ontology/";
    private static final Set<String> DEPENDENCY_EDGES=Set.of(CORE+"isVersionOf",CORE+"hasSemanticReference",
            ROOT+"capability/hasParameter",ROOT+"data/hasElement",ROOT+"data/qualifiesElement",
            ROOT+"data/describedBySchemaRevision",ROOT+"interface/contractSlot",ROOT+"interface/hasCorrespondence",
            ROOT+"interface/implementsContractRevision");
    private static final Set<String> MEMBERSHIP=Set.of(ROOT+"capability/hasParameter",ROOT+"data/hasElement",
            ROOT+"interface/hasCorrespondence");

    private static void collectStatement(Statement row,Set<String> permitted,Set<String> facts) {
        var object = row.getObject();
        if (object.isAnon()) unsupported();
        if (object.isURIResource() && !object.asResource().getURI().startsWith("https://karabakom.org/karabakom/ontology/")
                && !permitted.contains(object.asResource().getURI())) deny();
        var triple = row.asTriple();
        facts.add(org.apache.jena.riot.out.NodeFmtLib.strNT(triple.getSubject())+" "
                +org.apache.jena.riot.out.NodeFmtLib.strNT(triple.getPredicate())+" "
                +org.apache.jena.riot.out.NodeFmtLib.strNT(triple.getObject())+" .");
        if (facts.size()>256) unsupported();
    }

    private static Set<String> resources(Jurisdiction j) {
        return Set.copyOf(List.of(j.mapping(),j.revision(),j.source(),j.target(),j.context()));
    }

    private static Set<String> publicationScope(Jurisdiction scope) {
        var ids = new HashSet<>(resources(scope));
        ids.add(scope.policy());
        ids.addAll(scope.dependencies());
        if (!scope.sourceRole().equals("absent")) ids.add(scope.sourceRole());
        if (!scope.targetRole().equals("absent")) ids.add(scope.targetRole());
        return ids;
    }

    private static SecurityException denied() { return new SecurityException("RESOURCE_DENIED"); }

    private static String iri(Resource r, String predicate) {
        var values = r.listProperties(ResourceFactory.createProperty(predicate)).toList();
        if (values.size()!=1 || !values.getFirst().getObject().isURIResource()) deny();
        return values.getFirst().getResource().getURI();
    }

    private static void checkEndpoint(Resource endpoint, String role) {
        iri(endpoint,M+"designation");
        String actual = endpoint.hasProperty(ResourceFactory.createProperty(M+"endpointRole")) ? iri(endpoint,M+"endpointRole") : "absent";
        if (!actual.equals(role)) deny();
    }

    private static String permission(String decision) {
        return switch (decision) {
            case "APPROVED" -> "mapping:review:approve";
            case "REJECTED" -> "mapping:review:reject";
            case "REVOKED" -> "mapping:review:revoke";
            default -> throw new IllegalArgumentException("MALFORMED_REQUEST");
        };
    }

    private boolean eligible(Review r, Binding binding) {
        return eligible(r,binding,new HashMap<>());
    }

    private boolean eligible(Review r, Binding binding, Map<String,Boolean> currentReviewers) {
        var proposer = binding.packet();
        String identity = r.issuer()+"\n"+r.client()+"\n"+r.subject()+"\n"+r.decision();
        return r.policyDigest().equals(policy) && r.digest().equals(proposer.digest()) && Objects.equals(r.bindingDigest(),binding.bindingDigest())
                && currentReviewers.computeIfAbsent(identity, ignored -> security.eligibleReviewer(
                        r.issuer(),r.client(),r.subject(),permission(r.decision()),r.scope(),
                        proposer.issuer(),proposer.client(),proposer.subject()));
    }

    private Jurisdiction reviewScope(Principal caller, String permission, String revision, UUID correlation) {
        if (!caller.administrator()) return security.reviewScope(caller,permission,revision,correlation);
        return security.administratorReviewScope(caller,permission,revision,correlation);
    }

    static boolean within(String from, String until, Instant at) {
        return !at.isBefore(Instant.parse(from)) && at.isBefore(Instant.parse(until));
    }

    record Inspection(UUID snapshot, Jurisdiction scope, String digest, String composition, List<String> definition,
            List<ReviewState> history, String outcome) {
        EffectiveMappingReviews.Result result() { return new EffectiveMappingReviews.Result(snapshot,outcome,history); }
    }

    EffectiveMappingReviews.Result lookup(Principal caller, String revision, String context) {
        var scope = reviewScope(caller,"mapping:review:read",revision,null);
        if (!scope.context().equals(context) || resources(scope).stream().anyMatch(id -> !scope.owner().equals(owners.get(id))))
            deny();
        var head = store.current();
        var history = journal.reviews(head.id(),revision);
        var visible = history.stream().filter(s -> scope.equals(s.review().scope())).toList();
        if (visible.isEmpty()) {
            boolean concealed = history.stream().anyMatch(s -> s.published()!=null);
            return new EffectiveMappingReviews.Result(head.id(),concealed ? "INSUFFICIENT_EVIDENCE" : "UNREVIEWED",List.of());
        }
        // The journal supplies the original receipt. Consumers cannot select a different proposal.
        return inspect(caller,visible.getFirst().review().registration(),revision,null).result();
    }

    Inspection inspect(Principal caller, UUID registration, String revision, UUID correlation) {
        var scope = reviewScope(caller,"mapping:review:read",revision,correlation);
        var head = store.current();
        var history = journal.reviews(head.id(),revision);
        var visible = history.stream().filter(s -> scope.equals(s.review().scope())).toList();
        var historical = visible.stream().map(ReviewState::review).filter(r -> r.registration().equals(registration)
                && !r.composition().equals(head.metadata().composition())).findFirst();
        if (historical.isPresent()) {
            if (resources(scope).stream().anyMatch(id -> !scope.owner().equals(owners.get(id)))) deny();
            var recorded = historical.get();
            // Report the recorded decision under its original jurisdiction. Current definition
            // projection and approval require a proposal published in the selected composition.
            return new Inspection(head.id(),scope,recorded.bindingDigest()==null ? recorded.digest() : recorded.bindingDigest(),
                    recorded.composition(),List.of(),visible,"HISTORICAL_COMPOSITION");
        }
        var binding = bind(registration,scope,head);
        String outcome = effective(history,scope,binding,Instant.now()).outcome();
        reviewScope(caller,"mapping:review:read",revision,correlation);
        return new Inspection(head.id(),scope,binding.digest(),head.metadata().composition(),binding.triples(),visible,outcome);
    }

    Object execute(Principal caller, String action, Map<String,String> fields, UUID correlation) {
        var required = new TreeSet<>(List.of("revision","registration"));
        if (!action.equals("inspect")) required.addAll(List.of("snapshot","digest","context","composition","policy","key"));
        if (action.equals("publish")) required.add("review");
        if (action.equals("issue")) {
            required.addAll(List.of("decision","reason","evidence","from","until"));
            if ("REVOKED".equals(fields.get("decision"))) required.add("target");
        }
        if (!fields.keySet().equals(required)) malformed();
        if (!Set.of("inspect","issue","publish").contains(action)) malformed();
        String revision = fields.get("revision");
        UUID registration = uuid(fields.get("registration"));
        if (action.equals("inspect")) return inspect(caller,registration,revision,correlation);
        var head = store.current();
        Jurisdiction scope;
        ReviewState publishing = null;
        if (action.equals("publish")) {
            security.govern(caller,ResourceServer.Operation.PUBLISH,Set.of(revision),correlation);
            var id = uuid(fields.get("review"));
            publishing = journal.reviews(head.id(),revision).stream().filter(s -> s.review().id().equals(id)).findFirst()
                    .orElseThrow(MappingReviews::denied);
            scope = publishing.review().scope();
            security.govern(caller,ResourceServer.Operation.PUBLISH,publicationScope(scope),correlation);
        } else {
            scope = reviewScope(caller,permission(fields.get("decision")),revision,correlation);
        }
        var binding = bind(registration,scope,head);
        var history = journal.reviews(head.id(),revision);
        if (!binding.digest().equals(fields.get("digest")) || !scope.context().equals(fields.get("context"))
                || !scope.policy().equals(fields.get("policy")) || !binding.packet().composition().equals(fields.get("composition")))
            throw new IllegalStateException("PLAN_MISMATCH");
        String key = fields.get("key");
        if (!key.matches("[A-Za-z0-9._-]{1,128}")) malformed();
        String actor = caller.issuer()+" "+caller.client()+" "+caller.subject();
        String retry = hash(actor+" "+action+" "+key);
        String fingerprint = hash(new com.google.gson.Gson().toJson(new TreeMap<>(fields)));
        UUID base = uuid(fields.get("snapshot"));
        if (publishing != null) {
            var review = publishing.review();
            if (!registration.equals(review.registration())) deny();
            var outcome = journal.publishReview(review.id(),base,retry,fingerprint,actor,() -> {
                security.govern(caller,ResourceServer.Operation.PUBLISH,publicationScope(scope),correlation);
                if (!eligible(review,binding) || !within(review.from(), review.until(), Instant.now())) deny();
            });
            return Map.of("review",outcome.review().id(),"published",outcome.published());
        }
        String decision = fields.get("decision");
        String reason = fields.get("reason");
        String evidence = fields.get("evidence");
        if (reason.isBlank() || reason.length()>512 || !evidence.matches("urn:[a-zA-Z0-9:_-]{1,500}")) malformed();
        UUID target = fields.containsKey("target") ? uuid(fields.get("target")) : null;
        if (target!=null && history.stream().noneMatch(s -> s.published()!=null && s.review().id().equals(target)
                && s.review().scope().equals(scope) && s.review().decision().equals("APPROVED"))) deny();
        Instant from, until;
        try { from = Instant.parse(fields.get("from")); until = Instant.parse(fields.get("until")); }
        catch (java.time.DateTimeException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
        var review = new Review(UUID.randomUUID(),registration,revision,binding.packet().digest(),binding.relation(),scope,
                binding.packet().composition(),base,policy,caller.issuer(),caller.client(),caller.subject(),decision,reason,
                List.of(evidence),Instant.now().toString(),from.toString(),until.toString(),target,binding.bindingDigest());
        return journal.issueReview(review,retry,fingerprint,() -> {
            if (!scope.equals(reviewScope(caller,permission(decision),revision,correlation))) deny();
            if (!eligible(review,binding) || !within(review.from(), review.until(), Instant.now())) deny();
        });
    }

    Optional<EffectiveMappingReviews.Approval> approval(Principal caller,String revision,String context,UUID expected,
            Instant at,UUID correlation) {
        var consumer=security.discoveryGrant(caller,false,correlation);
        var grants=consumer.resources();
        if (!(caller.administrator() && owners.containsKey(revision)
                || consumer.mappingReviewRevisions().contains(revision)) || !grants.contains(context)) return Optional.empty();
        var head=store.current();
        if (!head.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        var history=journal.reviews(expected,revision);
        var visible=history.stream().filter(s -> s.published()!=null && context.equals(s.review().scope().context())
                && (caller.administrator() || grants.containsAll(publicationScope(s.review().scope())))).findFirst();
        if (visible.isEmpty()) return Optional.empty();
        var scope=visible.get().review().scope();
        Binding binding;
        try { binding = bind(visible.get().review().registration(),scope,head); }
        catch (SecurityException invalidated) { return Optional.empty(); }
        var decision = effective(history,scope,binding,at);
        if (decision.approved()==null) return Optional.empty();
        var r = decision.approved();
        if (!caller.administrator() && (!grants.contains(r.reviewerIri()) || !grants.containsAll(r.evidence()))) return Optional.empty();
        var publication = history.stream().filter(s -> s.review().id().equals(r.id())).findFirst().orElseThrow().published();
        return Optional.of(new EffectiveMappingReviews.Approval(scope.mapping(),revision,context,r.relation(),binding.digest(),
                r.composition(),expected,"urn:karabakom:review:"+r.id(),r.reviewerIri(),scope.policy(),r.evidence(),
                r.from(),r.until(),publication));
    }

    private record Decision(String outcome,Review approved) {}
    private Decision effective(List<ReviewState> history, Jurisdiction scope, Binding binding, Instant now) {
        var active = new ArrayList<Review>();
        var currentReviewers = new HashMap<String,Boolean>();
        boolean outsideInterval = false;
        for (var state : history) {
            if (state.published()==null) continue;
            var review = state.review();
            if (!scope.equals(review.scope()) || !eligible(review,binding,currentReviewers)) return new Decision("INSUFFICIENT_EVIDENCE",null);
            if (within(review.from(), review.until(), now)) active.add(review);
            else outsideInterval = true;
        }
        var revoked = new HashSet<UUID>();
        active.stream().filter(r -> r.target()!=null).forEach(r -> revoked.add(r.target()));
        var approval = active.stream().filter(r -> r.decision().equals("APPROVED") && !revoked.contains(r.id())).findFirst();
        boolean rejection = active.stream().anyMatch(r -> r.decision().equals("REJECTED"));
        if (approval.isPresent() && rejection) return new Decision("CONFLICTING",null);
        if (approval.isPresent()) return new Decision("APPROVED",approval.get());
        if (rejection) return new Decision("REJECTED",null);
        if (!revoked.isEmpty()) return new Decision("REVOKED",null);
        return new Decision(outsideInterval ? "EXPIRED" : "UNREVIEWED",null);
    }

    private static UUID uuid(String text) {
        try {
            var value = UUID.fromString(text);
            if (value.toString().equals(text)) return value;
        } catch (IllegalArgumentException ignored) { }
        throw new IllegalArgumentException("MALFORMED_REQUEST");
    }

    private static String hash(String value) { return SemanticRegistry.digest(value.getBytes(StandardCharsets.UTF_8)); }
}
