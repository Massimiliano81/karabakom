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
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;

/** Endorses an immutable, published authority declaration and its supporting evidence.
 * A local operator needs explicit authority permissions on all identifiers in the
 * bound declaration. The authenticated endorsement lives in the private registry journal.
 * Its issuer is independent of the provider, and a second principal publishes it.
 * The issuer evaluates the business facts. The registry authenticates that decision. */
final class AuthorityAttestations {
    static final String G="https://karabakom.org/karabakom/ontology/governance/";
    private final EnterpriseKnowledgeStore store;
    private final RegistryJournal journal;
    private final RegistrationInbox inbox;
    private final ResourceServer security;
    private final Map<String,String> owners;
    private final String policy;
    private final SubmissionPolicy grammar;

    AuthorityAttestations(EnterpriseKnowledgeStore store,RegistryJournal journal,RegistrationInbox inbox,
                          ResourceServer security,Map<String,String> owners,
                          String policy,SubmissionPolicy grammar) {
        this.store=store;
        this.journal=journal;
        this.inbox=inbox;
        this.security=security;
        this.owners=owners;
        this.policy=policy;
        this.grammar=grammar;
    }

    private static SecurityException denied() { return new SecurityException("RESOURCE_DENIED"); }

    private static String iri(Resource resource,String predicate) {
        var rows=resource.listProperties(resource.getModel().getProperty(G+predicate)).toList();
        if (rows.size()!=1 || !rows.getFirst().getObject().isURIResource()) throw denied();
        return rows.getFirst().getResource().getURI();
    }

    private record PublicAttestation(UUID id,String assertion,String issuer,UUID registration,String composition,
                                     String digest,UUID snapshot,String issued) {}
    private record HistoryEntry(PublicAttestation attestation,UUID publication,UUID invalidation) {}

    private static String issuerReference(Attestation a) {
        return "urn:karabakom:authority-issuer:"+hash(new com.google.gson.Gson().toJson(List.of(a.issuer(),a.client(),a.subject())));
    }

    private static HistoryEntry project(AuthorityState state) {
        var a=state.attestation();
        return new HistoryEntry(new PublicAttestation(a.id(),a.assertion(),issuerReference(a),a.registration(),a.composition(),
                a.digest(),a.base(),a.issued()),state.publication(),state.invalidation());
    }

    private record Binding(RegistrationInbox.Packet packet,Set<String> jurisdiction,List<Instant> starts,List<Instant> ends) {
        void requireCurrent() {
            Instant now=Instant.now();
            if (starts.stream().anyMatch(now::isBefore) || ends.stream().anyMatch(end -> !now.isBefore(end))) throw denied();
        }
    }

    private static void collectBound(Resource resource,String predicate,List<Instant> bounds) {
        var rows=resource.listProperties(resource.getModel().getProperty(predicate)).toList();
        if (rows.isEmpty()) return;
        if (rows.size()!=1 || !rows.getFirst().getObject().isLiteral() ||
                !org.apache.jena.datatypes.xsd.XSDDatatype.XSDdateTimeStamp.getURI().equals(rows.getFirst().getLiteral().getDatatypeURI()))
            throw denied();
        try { bounds.add(Instant.parse(rows.getFirst().getString())); }
        catch (java.time.DateTimeException invalid) { throw denied(); }
    }

    private void resolveActiveDefinition(Model model, EnterpriseKnowledgeStore.Snapshot head, String iri) {
        var subject=model.getResource(iri);
        if (model.contains(subject,null,(RDFNode)null)) return;
        String graph=SemanticRegistry.graphFor(iri);
        if (!head.active().contains(graph)) throw denied();
        var definition=store.definition(graph);
        try { model.add(definition); }
        finally { definition.close(); }
    }

    private Binding bind(UUID receipt,String assertion,EnterpriseKnowledgeStore.Snapshot head) {
        var packet=inbox.pending(receipt).orElseThrow(AuthorityAttestations::denied).packet();
        if (!packet.provider().equals(owners.get(assertion)) || !head.metadata().composition().equals(packet.composition())) throw denied();
        var publication=journal.latest(receipt).filter(d -> d.state().equals("PUBLISHED"))
                .orElseThrow(AuthorityAttestations::denied);
        var model=ModelFactory.createDefaultModel();
        boolean callerCloses = true;
        Throwable primary = null;
        try {
            var bytes=Base64.getDecoder().decode(packet.payloadBase64());
            if (!SemanticRegistry.digest(bytes).equals(packet.digest())) throw denied();
            grammar.parse(bytes,model);
            var claim=model.getResource(assertion);
            if (!claim.hasProperty(RDF.type,model.getResource(G+"AuthorityAssertion"))) throw denied();
            var fields=Set.of("aboutResource","aboutRevision","actor","issuer","authorityRole","scope","purpose",
                    "policyRevision","validFrom","validUntil","declaredAt","evidence");
            for (var row : claim.listProperties().toList()) {
                String predicate=row.getPredicate().getURI();
                if (predicate.startsWith(G) && !fields.contains(predicate.substring(G.length()))) throw denied();
            }
            var jurisdiction=new TreeSet<String>();
            var definitions=new TreeSet<String>();
            definitions.add(assertion);
            jurisdiction.add(assertion);
            for (String predicate : List.of("actor","issuer","authorityRole","scope","policyRevision","purpose"))
                jurisdiction.add(iri(claim,predicate));
            boolean stable=claim.hasProperty(model.getProperty(G+"aboutResource"));
            if (stable && claim.hasProperty(model.getProperty(G+"aboutRevision"))) throw denied();
            String target=iri(claim,stable ? "aboutResource" : "aboutRevision");
            if (!packet.provider().equals(owners.get(target))) throw denied();
            jurisdiction.add(target);
            definitions.add(target);
            String core="https://karabakom.org/karabakom/ontology/core/";
            resolveActiveDefinition(model,head,target);
            var subject=model.getResource(target);
            var versions=subject.listProperties(model.getProperty(core+"isVersionOf")).toList();
            boolean historyType=subject.listProperties(RDF.type).toList().stream().anyMatch(row ->
                    row.getObject().isURIResource() && SubmissionPolicy.stableType(row.getResource().getURI()));
            if (stable) {
                if (!historyType || !versions.isEmpty() || subject.hasProperty(RDF.type,model.getResource(core+"ResourceVersion"))) throw denied();
            } else {
                if (historyType || !subject.hasProperty(RDF.type,model.getResource(core+"ResourceVersion")) ||
                        versions.size()!=1 || !versions.getFirst().getObject().isURIResource()) throw denied();
                var owner=versions.getFirst().getResource();
                resolveActiveDefinition(model,head,owner.getURI());
                if (!packet.provider().equals(owners.get(owner.getURI())) ||
                        owner.listProperties(RDF.type).toList().stream().noneMatch(row -> row.getObject().isURIResource()
                                && SubmissionPolicy.stableType(row.getResource().getURI()))) throw denied();
                jurisdiction.add(owner.getURI());
                definitions.add(owner.getURI());
            }
            var evidence=claim.listProperties(model.getProperty(G+"evidence")).toList();
            if (evidence.isEmpty()) throw denied();
            for (var link : evidence) {
                if (!link.getObject().isURIResource()) throw denied();
                var record=link.getResource();
                if (!record.hasProperty(RDF.type,model.getResource(G+"EvidenceReference"))) throw denied();
                iri(record,"issuer");
                iri(record,"representation");
                var observed=new ArrayList<Instant>(1);
                collectBound(record,G+"observedAt",observed);
                if (observed.isEmpty()) throw denied();
                definitions.add(record.getURI());
                jurisdiction.add(record.getURI());
                for (var row : record.listProperties().toList())
                    if (!RDF.type.equals(row.getPredicate()) && row.getObject().isURIResource())
                        jurisdiction.add(row.getResource().getURI());
            }

            var edition=model.getResource(iri(claim,"policyRevision"));
            if (!edition.hasProperty(RDF.type,model.getResource(core+"ResourceVersion"))) throw denied();
            var policies=edition.listProperties(model.getProperty(core+"isVersionOf")).toList();
            if (policies.size()!=1 || !policies.getFirst().getObject().isURIResource() ||
                    !policies.getFirst().getResource().hasProperty(RDF.type,model.getResource(G+"GovernancePolicy"))) throw denied();
            String history=policies.getFirst().getResource().getURI();
            jurisdiction.add(history);
            definitions.add(history);
            definitions.add(edition.getURI());
            Map<String,String> graphs;
            try { graphs=journal.existingGraphs(head.id(),definitions,model,model::close); }
            catch (RuntimeException failure) {
                if (SemanticRegistry.transferred(failure)) callerCloses = false;
                throw failure;
            }
            if (!graphs.keySet().equals(definitions) || !head.active().containsAll(graphs.values())) throw denied();
            // Repeating another receipt's immutable definition does not change who first proposed it.
            var prior=store.snapshot(publication.base());
            String graph=graphs.get(assertion);
            if (prior.active().contains(graph) || prior.references().contains(graph)) throw denied();
            var starts=new ArrayList<Instant>();
            var ends=new ArrayList<Instant>();
            collectBound(claim,G+"validFrom",starts);
            collectBound(claim,G+"validUntil",ends);
            collectBound(edition,core+"effectiveFrom",starts);
            collectBound(edition,core+"effectiveUntil",ends);
            return new Binding(packet,Set.copyOf(jurisdiction),List.copyOf(starts),List.copyOf(ends));
        } catch (RuntimeException | Error failure) {
            primary = failure;
            throw failure;
        } finally { if (callerCloses) SemanticRegistry.closePreserving(model,primary); }
    }

    Object execute(Principal caller,String action,Map<String,String> fields,UUID correlation) {
        Operation op=switch(action) {
            case "issue" -> Operation.AUTHORITY_ISSUE;
            case "publish" -> Operation.AUTHORITY_PUBLISH;
            case "invalidate" -> Operation.AUTHORITY_INVALIDATE;
            case "inspect" -> Operation.AUTHORITY_READ;
            default -> throw new IllegalArgumentException("MALFORMED_REQUEST");
        };
        var required=new HashSet<>(Set.of("assertion","registration"));
        if (op!=Operation.AUTHORITY_READ) required.addAll(List.of("snapshot","digest","composition","key"));
        if (op==Operation.AUTHORITY_PUBLISH || op==Operation.AUTHORITY_INVALIDATE) required.add("attestation");
        if (!required.equals(fields.keySet())) throw new IllegalArgumentException("MALFORMED_REQUEST");
        String assertion=fields.get("assertion");
        security.govern(caller,op,Set.of(assertion),correlation);
        var receipt=UUID.fromString(fields.get("registration"));
        var head=store.current();
        var history=journal.authorityHistory(head.id(),assertion);
        if (op==Operation.AUTHORITY_READ && !history.isEmpty()) {
            var selected=history.stream().filter(s -> s.attestation().registration().equals(receipt)).toList();
            if (selected.isEmpty()) throw denied();
            for (var state : selected) security.govern(caller,op,state.attestation().jurisdiction(),correlation);
            return Map.of("snapshot",head.id(),"history",selected.stream().map(AuthorityAttestations::project).toList());
        }
        var actor=List.of(caller.issuer(),caller.client(),caller.subject());
        var json=new com.google.gson.Gson();
        String key=fields.get("key");
        if (op!=Operation.AUTHORITY_READ && !key.matches("[A-Za-z0-9._-]{1,128}"))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        String retry=hash(json.toJson(List.of(actor,action,key==null ? "" : key)));
        String fingerprint=hash(json.toJson(new TreeMap<>(fields)));
        UUID base=op==Operation.AUTHORITY_READ ? head.id() : UUID.fromString(fields.get("snapshot"));
        AuthorityState selected=null;
        if (op==Operation.AUTHORITY_PUBLISH || op==Operation.AUTHORITY_INVALIDATE) {
            UUID id=UUID.fromString(fields.get("attestation"));
            selected=history.stream().filter(s -> s.attestation().id().equals(id)
                    && s.attestation().registration().equals(receipt)).findFirst().orElseThrow(AuthorityAttestations::denied);
            var original=selected.attestation();
            Runnable authorize=() -> security.govern(caller,op,original.jurisdiction(),correlation);
            authorize.run();
            if (!original.digest().equals(fields.get("digest")) || !original.composition().equals(fields.get("composition")))
                throw new IllegalStateException("PLAN_MISMATCH");
            // Invalidation targets the durable record even when the provider has retired the offering.
            if (op==Operation.AUTHORITY_INVALIDATE)
                return project(journal.transitionAuthority(base,id,true,json.toJson(actor),retry,fingerprint,authorize));
        }
        var binding=bind(receipt,assertion,head);
        var packet=binding.packet();
        Runnable authorize=() -> {
            security.govern(caller,op,binding.jurisdiction(),correlation);
            if (op!=Operation.AUTHORITY_READ) binding.requireCurrent();
        };
        authorize.run();
        if (op==Operation.AUTHORITY_READ)
            return Map.of("snapshot",head.id(),"digest",packet.digest(),"composition",packet.composition(),"history",List.of());
        if (!packet.digest().equals(fields.get("digest")) || !packet.composition().equals(fields.get("composition")))
            throw new IllegalStateException("PLAN_MISMATCH");
        if (security.sameActor(caller.issuer(),caller.client(),caller.subject(),
                packet.issuer(),packet.client(),packet.subject())) throw denied();
        if (op==Operation.AUTHORITY_ISSUE) {
            if (!security.eligibleAuthorityIssuer(caller.issuer(),caller.client(),caller.subject(),binding.jurisdiction())) throw denied();
            var decision=new Attestation(UUID.randomUUID(),receipt,assertion,packet.digest(),packet.composition(),base,
                    policy,caller.issuer(),caller.client(),caller.subject(),Instant.now().toString(),binding.jurisdiction());
            return project(journal.issueAuthority(decision,retry,fingerprint,authorize));
        }
        var decision=Objects.requireNonNull(selected).attestation();
        if (security.sameActor(caller.issuer(),caller.client(),caller.subject(),
                decision.issuer(),decision.client(),decision.subject()) || !eligible(decision))
            throw denied();
        return project(journal.transitionAuthority(base,decision.id(),false,json.toJson(actor),retry,fingerprint,authorize));
    }

    EffectiveAuthority.Result effective(Principal caller,UUID snapshot,String assertion,String requiredIssuer,UUID correlation) {
        var grants=security.discoveryResources(caller,correlation);
        if (!grants.contains(assertion)) throw denied();
        var head=store.current();
        if (!head.id().equals(snapshot)) throw new IllegalStateException("STALE_SNAPSHOT");
        var history=journal.authorityHistory(snapshot,assertion);
        String status="PROVIDER_DECLARATION_ONLY";
        EffectiveAuthority.Result result=null;
        for (var state : history) {
            var a=state.attestation();
            if (!a.composition().equals(head.metadata().composition())) continue;
            String publicIssuer=issuerReference(a);
            if (!grants.containsAll(a.jurisdiction()) || !grants.contains(publicIssuer))
                return new EffectiveAuthority.Result("AUTHORITY_UNESTABLISHED",null,null,null);
            if (requiredIssuer!=null && !requiredIssuer.equals(publicIssuer)) continue;
            if (state.publication()==null) {
                if (status.equals("PROVIDER_DECLARATION_ONLY")) status="AUTHORITY_PENDING";
                continue;
            }
            if (state.invalidation()!=null) {
                status="AUTHORITY_INVALIDATED";
                continue;
            }
            if (!eligible(a)) return new EffectiveAuthority.Result("AUTHORITY_UNESTABLISHED",null,null,null);
            if (result==null) result=new EffectiveAuthority.Result("AUTHORITY_ATTESTED",a.id(),publicIssuer,state.publication());
        }
        return result==null ? new EffectiveAuthority.Result(status,null,null,null) : result;
    }

    private boolean eligible(Attestation decision) {
        return policy.equals(decision.policy()) && security.eligibleAuthorityIssuer(
                decision.issuer(),decision.client(),decision.subject(),decision.jurisdiction());
    }

    private static String hash(String value) { return SemanticRegistry.digest(value.getBytes(StandardCharsets.UTF_8)); }
}
