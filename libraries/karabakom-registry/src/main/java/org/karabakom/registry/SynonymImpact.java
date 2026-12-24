// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.graph.OntologyGraphView;
import org.karabakom.engine.matching.*;
import org.karabakom.persistence.*;
import org.karabakom.registry.EnterpriseSemanticCatalog.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** Compare the same detached targets with and without a lexical revision. */
final class SynonymImpact {
    private static final String SKOS = "http://www.w3.org/2004/02/skos/core#";
    record Impact(UUID head, String preview, int examined, int previouslyUnmatched,
            int resolved, int ambiguous, List<String> impacted) {}

    private static Set<String> words(Resource node,String property) {
        var result = new TreeSet<String>();
        node.listProperties(node.getModel().getProperty(SKOS + property)).forEachRemaining(s -> result.add(s.getString()));
        return result;
    }

    private static String reference(Resource node,Property property) {
        return node.hasProperty(property) ? node.getPropertyResourceValue(property).getURI() : null;
    }

    private static Definition change(Resource node,Entry entry,String remove,String add,Map<String,String> draft) {
        String ns = EnterpriseSemanticCatalog.namespace(entry.iri());
        var synonyms = words(node,"hiddenLabel");
        if (draft != null) {
            if (entry.kind() != Kind.SKOS_CONCEPT) throw new SecurityException("RESOURCE_DENIED");
            synonyms = CatalogEditor.synonyms(draft);
        } else if (remove != null && !synonyms.remove(remove) || add != null && !synonyms.add(add)
                || Objects.equals(remove,add)) throw new IllegalArgumentException("MALFORMED_REQUEST");
        var edges = new HashSet<Relationship>();
        node.listProperties(RDFS.subClassOf).forEachRemaining(s ->
                edges.add(new Relationship(Relation.SUBCLASS,s.getResource().getURI())));
        node.listProperties(node.getModel().getProperty(SKOS+"broader")).forEachRemaining(s ->
                edges.add(new Relationship(Relation.SKOS_BROADER,s.getResource().getURI())));
        return new Definition(ns,entry.iri().substring(ns.length()),entry.kind(),
                node.getRequiredProperty(RDFS.label).getString(),
                draft == null ? node.getRequiredProperty(RDFS.comment).getString() : draft.get("meaning"),
                null,null,words(node,"altLabel"),synonyms,edges,reference(node,RDFS.domain),reference(node,RDFS.range));
    }

    static Object execute(EnterpriseKnowledgeStore store,RegistryJournal journal,EnterpriseSemanticCatalog catalog,
            ResourceServer security,ResourceServer.Principal actor,Map<String,String> request,UUID correlation,
            java.util.function.Function<UUID,Set<String>> resources) {
        return execute(store,journal,catalog,security,actor,request,correlation,resources,false);
    }

    static Object execute(EnterpriseKnowledgeStore store,RegistryJournal journal,EnterpriseSemanticCatalog catalog,
            ResourceServer security,ResourceServer.Principal actor,Map<String,String> request,UUID correlation,
            java.util.function.Function<UUID,Set<String>> resources,boolean editor) {
        if (!actor.human() || actor.administrator()) throw new SecurityException("RESOURCE_DENIED");
        var head = store.current().id();
        if (!head.toString().equals(request.get("head"))) throw new IllegalStateException("STALE_SNAPSHOT");
        var iri = request.get("concept");
        if (iri == null) throw new IllegalArgumentException("MALFORMED_REQUEST");
        var entry = catalog.find(actor,head,iri,correlation).orElseThrow();
        var grants = new TreeSet<String>();
        grants.add("urn:karabakom:catalog:standard-read");
        String grant = EnterpriseSemanticCatalog.namespaceGrant(EnterpriseSemanticCatalog.namespace(iri));
        var inventory = journal.selectorInventory();
        inventory.stream().map(RegistryJournal.SelectorEvidence::receipt).distinct()
                .forEach(id -> grants.addAll(resources.apply(id)));
        Runnable authorize = () -> {
            security.govern(actor,Operation.READ,grants,correlation);
            security.govern(actor,Operation.DECLARATION,Set.of(grant),correlation);
        };
        authorize.run();
        var old = store.definition(entry.graph());
        Definition next;
        try {
            next = change(old.getResource(iri),entry,request.get("remove"),request.get("add"),editor ? request : null);
        } finally { old.close(); }
        var packet = EnterpriseSemanticCatalog.model(next);
        try {
            long deadline = System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos();
            var source = new MatchingVocabularyAccess((ImportStorage)store,concept -> {
                String required = EnterpriseSemanticCatalog.namespaceGrant(EnterpriseSemanticCatalog.namespace(concept));
                security.govern(actor,Operation.READ,Set.of(required),correlation);
                grants.add(required);
                return true;
            });
            var before = new InstalledConceptIndex(source,deadline);
            var after = new InstalledConceptIndex(visitor -> source.visit((edition,graph,snapshot,scope) -> {
                if (entry.graph().equals(edition))
                    OntologyGraphView.visit(edition,packet,(id,preview) -> visitor.accept(id,preview,snapshot,scope));
                else visitor.accept(edition,graph,snapshot,scope);
            }),deadline);
            if (!head.equals(before.vocabularySnapshot) || !head.equals(after.vocabularySnapshot))
                throw new IllegalStateException("STALE_SNAPSHOT");
            int unmatched = 0, resolved = 0, ambiguous = 0;
            var impacted = new TreeSet<String>();
            var gson = new com.google.gson.Gson();
            for (var row : inventory) {
                for (var input : gson.fromJson(row.selectors(),MatchingInput[].class)) {
                    var prior = DeterministicMatching.match(before,input,deadline,null);
                    var candidate = DeterministicMatching.match(after,input,deadline,null);
                    if (!SemanticCandidates.resolved(prior)) unmatched++;
                    if (!prior.equals(candidate) || prior.proposals().stream().anyMatch(p -> p.concept().equals(iri))) {
                        impacted.add(row.offering());
                        if (!SemanticCandidates.resolved(prior) && SemanticCandidates.resolved(candidate)) resolved++;
                        if (candidate.outcome().name().contains("AMBIGUOUS")) ambiguous++;
                    }
                }
            }
            authorize.run();
            String preview = OfferingFingerprint.hash(head,entry.graph(),actor.issuer(),actor.client(),actor.subject(),
                    new TreeSet<>(next.synonyms()),inventory,impacted);
            if (editor) preview = OfferingFingerprint.hash("catalog-edit",preview,next.description());
            if (!request.containsKey("preview"))
                return new Impact(head,preview,inventory.size(),unmatched,resolved,ambiguous,List.copyOf(impacted));
            if (!preview.equals(request.get("preview"))) throw new IllegalStateException("REFRESH_REQUIRED");
            var committed = catalog.revise(actor,head,entry.graph(),next,correlation,() -> {
                journal.verifyInventoryUnderWriter(inventory);
                authorize.run();
            });
            return Map.of("head",committed.snapshot().id(),"concept",iri);
        } finally { packet.close(); }
    }
}
