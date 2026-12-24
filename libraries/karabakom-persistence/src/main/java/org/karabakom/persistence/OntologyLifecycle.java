// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import com.google.gson.Gson;
import java.time.Instant;
import java.util.*;
import org.apache.jena.rdf.model.Model;
import org.karabakom.engine.matching.SemanticDigest;
import org.karabakom.persistence.Tdb2KnowledgeStore.OntologyReceipt;

/** Append-only installation decisions. One pending composition at a time, effective only on reopen. */
public final class OntologyLifecycle {
    static final String GRAPH = Tdb2KnowledgeStore.INTERNAL+"ontology-lifecycle";
    private static final Gson JSON = new Gson();
    private OntologyLifecycle() {}

    public enum Action { ACTIVATE, DEACTIVATE, UPGRADE, RETIRE }
    public enum Outcome { PENDING_RESTART, APPLIED, CANCELLED, REJECTED }
    public record Selection(List<UUID> active,UUID retire,List<UUID> additional,List<String> required) {
        public Selection {
            active = List.copyOf(active);
            additional = List.copyOf(additional);
            required = List.copyOf(required);
        }
    }
    public record Plan(String revision,UUID head,String before,String after,Action action,UUID receipt,
                       Selection selection,String reason) {
        public String digest() { return SemanticDigest.digest(JSON.toJson(this)); }
    }
    public record Event(int sequence,UUID id,String time,String actor,Outcome outcome,Plan plan,String digest) {
        public Event {
            Instant.parse(time);
            if (!actor.equals("LOCAL_ADMINISTRATOR") || !plan.digest().equals(digest))
                throw new IllegalStateException("INVALID_LIFECYCLE");
        }
    }
    public record State(int sequence,UUID last,List<UUID> active,Set<UUID> retired,String composition,Plan pending) {}
    record Journal(State state,List<Event> events,Map<UUID,String> historical) {}

    static Journal read(Model graph,String base) {
        if (graph.size()>256) throw new IllegalStateException("INVALID_LIFECYCLE");
        var events = new ArrayList<Event>();
        var retired = new TreeSet<UUID>();
        var historical = new HashMap<UUID,String>();
        List<UUID> active = List.of();
        Plan pending = null;
        UUID last = null;
        String composition = base;
        var predicate = graph.createProperty(GRAPH);
        for (int i=1;i<=graph.size();i++) {
            var row = graph.getResource(GRAPH+":"+i).getRequiredProperty(predicate);
            var event = JSON.fromJson(row.getString(),Event.class);
            var plan = event.plan();
            if (event.sequence()!=i || !plan.before().equals(composition)
                    || pending!=null && !pending.equals(plan)) throw new IllegalStateException("INVALID_LIFECYCLE");
            if (event.outcome()==Outcome.PENDING_RESTART) {
                if (pending!=null || plan.action()==Action.RETIRE) throw new IllegalStateException("INVALID_LIFECYCLE");
                pending = plan;
            } else {
                if (pending==null && (plan.action()!=Action.RETIRE || event.outcome()!=Outcome.APPLIED))
                    throw new IllegalStateException("INVALID_LIFECYCLE");
                if (event.outcome()==Outcome.APPLIED) {
                    if (pending!=null) historical.put(plan.head(),composition);
                    active = plan.selection().active();
                    if (plan.selection().retire()!=null) retired.add(plan.selection().retire());
                    if (!Collections.disjoint(active,retired)) throw new IllegalStateException("INVALID_LIFECYCLE");
                    composition = plan.after();
                }
                pending = null;
            }
            events.add(event);
            last = event.id();
        }
        return new Journal(new State(events.size(),last,active,Set.copyOf(retired),composition,pending),
                List.copyOf(events),Map.copyOf(historical));
    }

    static Event append(Model graph,State state,Outcome outcome,Plan plan) {
        int seq = state.sequence()+1;
        if (seq>256 || seq==256 && outcome==Outcome.PENDING_RESTART) throw new IllegalStateException("ONTOLOGY_LIMIT");
        var event = new Event(seq,UUID.randomUUID(),Instant.now().toString(),"LOCAL_ADMINISTRATOR",outcome,plan,plan.digest());
        graph.add(graph.createResource(GRAPH+":"+seq),graph.createProperty(GRAPH),JSON.toJson(event));
        return event;
    }

    static Selection select(State state,List<OntologyReceipt> receipts,Action action,UUID id) {
        if (state.pending()!=null) throw new IllegalStateException("PENDING_RESTART");
        var byId = new HashMap<UUID,OntologyReceipt>();
        var versions = new HashMap<String,UUID>();
        for (var item : receipts) {
            byId.put(item.id(),item);
            if (item.importDecision()!=null) versions.put(item.preview().edition().versionIri(),item.id());
        }
        if (!byId.containsKey(id)) throw new NoSuchElementException();
        if (state.retired().contains(id)) throw new IllegalStateException("RETIRED_EDITION");
        var active = new TreeSet<>(state.active());
        UUID retire = null;
        var target = byId.get(id).preview().edition();
        var prior = active.stream().filter(key -> byId.get(key).preview().edition().ontologyIri()
                .equals(target.ontologyIri())).findFirst();
        if (action==Action.DEACTIVATE) {
            if (!active.remove(id)) throw new IllegalStateException("INVALID_TRANSITION");
        } else if (action==Action.RETIRE) {
            if (active.contains(id)) throw new IllegalStateException("INVALID_TRANSITION");
            retire = id;
        } else {
            if (active.contains(id) || prior.isPresent()!=(action==Action.UPGRADE))
                throw new IllegalStateException("INVALID_TRANSITION");
            if (prior.isPresent()) { retire = prior.get(); active.remove(retire); }
            active.add(id);
        }
        var required = new TreeSet<String>();
        var additional = new TreeSet<UUID>();
        var pending = new ArrayDeque<>(active);
        var roots = new HashSet<String>();
        while (!pending.isEmpty()) {
            var key = pending.remove();
            var preview = byId.get(key).preview();
            if (!roots.add(preview.edition().ontologyIri())) throw new IllegalStateException("EDITION_CONFLICT");
            for (var dependency : preview.dependencies()) {
                required.add(dependency);
                var other = versions.get(dependency);
                if (other==null || active.contains(other)) continue;
                if (state.retired().contains(other) || other.equals(retire) || action==Action.DEACTIVATE)
                    throw new IllegalStateException("DEPENDENCY_IN_USE");
                active.add(other);
                additional.add(other);
                pending.add(other);
            }
        }
        if (active.size()>16 || required.size()>64) throw new IllegalStateException("ONTOLOGY_LIMIT");
        return new Selection(List.copyOf(active),retire,List.copyOf(additional),List.copyOf(required));
    }
}
