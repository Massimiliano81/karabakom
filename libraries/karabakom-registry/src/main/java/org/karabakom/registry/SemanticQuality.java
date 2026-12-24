// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.persistence.*;
import org.karabakom.runtime.RuntimeRegistry.LeaseStatus;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** A single authorized quality read. Only a steward can designate a collection.
 * The designation follows its active abstract capabilities, never its offerings. */
record SemanticQuality(Tdb2KnowledgeStore store,SemanticRegistry registry,ProviderRegistry providers,
        ResourceServer security,ResourceServer.Principal actor,UUID correlation,ProviderReadBudget budget) {
    private static final Node TYPE = NodeFactory.createURI("https://karabakom.org/karabakom/ontology/capability/Capability");
    private static final int PAGE = 5;
    record Proposal(String provider,String operation,String description,String reason) {}
    static final class Evidence {
        final Set<String> waiting = new TreeSet<>();
        final Map<String,Map<String,Proposal>> proposals = new TreeMap<>();
        void add(String iri,String pin,Proposal proposal) {
            var members = proposals.computeIfAbsent(iri,k -> new TreeMap<>());
            members.put(pin,proposal);
            if (members.size()>64) throw new IllegalStateException("PROVIDER_READ_LIMIT");
        }
    }
    record Service(String provider,boolean live) {}
    record Expected(String iri,String edition,String name) {}
    record Scope(String namespace,List<Expected> terms,int revision,boolean enabled) {
        String id() { return OfferingFingerprint.hash(namespace); }
        String grant() { return EnterpriseSemanticCatalog.namespaceGrant(namespace); }
        String name() {
            return namespace.substring(0,namespace.length()-1).replaceFirst("^.*[:/#]","")
                    .replace('-',' ').replace('_',' ');
        }
    }
    record Row(String id,String name,String state,List<Service> services,int live,List<Proposal> proposals) {
        boolean matches(String filter) {
            return switch (filter) {
                case "all" -> true;
                case "published" -> !services.isEmpty();
                case "reuse" -> services.size()>1;
                case "todo" -> !state.equals("ok") && !state.equals("unknown");
                case "groups" -> proposals.size()>1;
                default -> state.equals(filter);
            };
        }
    }

    private boolean steward() {
        return security.semanticSteward(actor) && security.effectiveHumanPermissions(actor).contains("registry:declaration");
    }

    // One stable journal stream per collection. A unique sequence fingerprint
    // prevents two stewards from replacing the same state concurrently.
    private static UUID stream(String namespace) {
        return UUID.nameUUIDFromBytes(("quality-scope-v1:"+namespace).getBytes(StandardCharsets.UTF_8));
    }

    private Scope scope(String ns,List<Expected> terms) {
        var decisions = store.stewardDecisions(stream(ns)).stream()
                .filter(d -> ns.equals(d.namespace()) && Set.of("QUALITY_ON","QUALITY_OFF").contains(d.outcome())).toList();
        var last = decisions.stream().max(Comparator.comparingInt(d -> Integer.parseInt(d.revision())));
        return new Scope(ns,terms,decisions.size(),last.isPresent() && last.get().outcome().equals("QUALITY_ON"));
    }

    private List<Scope> collections(UUID head,boolean manage) {
        var rights = security.registryReadAuthority(actor,correlation).resources();
        var groups = new TreeMap<String,List<Expected>>();
        var seen = new HashSet<String>();
        var index = store.visitMatchingVocabulary((edition,graph,snapshot) -> {
            budget.examine();
            if (snapshot==null) return;
            graph.forEach(Node.ANY,RDF.type.asNode(),TYPE,triple -> {
                budget.examine();
                String iri = triple.getSubject().getURI();
                String ns = EnterpriseSemanticCatalog.namespace(iri);
                if (rights.isPresent() && !rights.get().contains(EnterpriseSemanticCatalog.namespaceGrant(ns))) return;
                if (!seen.add(iri)) throw new IllegalStateException("STALE_SNAPSHOT");
                if (seen.size()>4096) throw new IllegalStateException("PROVIDER_READ_LIMIT");
                var labels = new TreeSet<String>();
                graph.forEach(triple.getSubject(),RDFS.label.asNode(),Node.ANY,label -> {
                    budget.examine();
                    labels.add(label.getObject().getLiteralLexicalForm());
                });
                if (labels.isEmpty()) throw new IllegalStateException("STALE_SNAPSHOT");
                groups.computeIfAbsent(ns,k -> new ArrayList<>()).add(new Expected(iri,edition,labels.first()));
            });
        });
        if (!head.equals(index.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        var redirected = new HashSet<String>();
        for (var decision : store.canonicalResolutions()) {
            budget.examine();
            var source = com.google.gson.JsonParser.parseString(decision.evidence()).getAsJsonObject().get("source").getAsString();
            if (seen.contains(source) && !store.preferredCanonical(source).equals(source)) redirected.add(source);
        }
        var result = new ArrayList<Scope>();
        groups.forEach((ns,terms) -> {
            budget.examine();
            terms.removeIf(t -> redirected.contains(t.iri()));
            terms.sort(Comparator.comparing(Expected::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Expected::iri));
            var group = scope(ns,terms);
            if (!terms.isEmpty() && (manage || group.enabled())) result.add(group);
        });
        if (result.size()>128) throw new IllegalStateException("PROVIDER_READ_LIMIT");
        return result;
    }

    private void designate(UUID head,Scope selected,boolean enable) {
        Runnable authorize = () -> {
            if (!steward()) throw new SecurityException("RESOURCE_DENIED");
            security.govern(actor,Operation.READ,Set.of(selected.grant()),correlation);
            security.govern(actor,Operation.DECLARATION,Set.of(selected.grant()),correlation);
        };
        authorize.run();
        if (selected.enabled()==enable) throw new IllegalStateException("REFRESH_REQUIRED");
        int sequence = selected.revision()+1;
        UUID id = stream(selected.namespace());
        try {
            store.governedDecision(head,id,OfferingFingerprint.hash("quality-designation",id,sequence),
                    () -> enable, outcome -> new EnterpriseKnowledgeStore.StewardDecision(id,null,head,head,
                            actor.issuer(),actor.subject(),actor.client(),selected.namespace(),
                            outcome?"QUALITY_ON":"QUALITY_OFF",null,Integer.toString(sequence),
                            new com.google.gson.Gson().toJson(Map.of("request",correlation,"count",selected.terms().size()))),
                    authorize);
        } catch (IllegalStateException conflict) {
            if ("DECISION_ALREADY_RECORDED".equals(conflict.getMessage())) throw new IllegalStateException("REFRESH_REQUIRED");
            throw conflict;
        }
    }

    static Row row(Expected term,Map<String,Service> services,Evidence evidence,boolean observed) {
        int live = (int)services.values().stream().filter(Service::live).count();
        var proposals = evidence.proposals.getOrDefault(term.iri(),Map.of());
        String state = !services.isEmpty() ? !observed?"unknown":live>0?"ok":"pause"
                : evidence.waiting.contains(term.iri())?"wait":!proposals.isEmpty()?"fix":"missing";
        return new Row(OfferingFingerprint.hash(term.iri()),term.name(),state,List.copyOf(services.values()),
                live,proposals.size()>1?List.copyOf(proposals.values()):List.of());
    }

    private Map<String,Map<String,Service>> services(ProviderRegistry.View view,Map<String,String> editions) {
        var result = new TreeMap<String,Map<String,Service>>();
        var revisions = new TreeSet<String>();
        for (var provider : view.providers().values()) for (var item : provider.capabilities()) {
            budget.examine();
            if (editions.containsKey(item.capabilityIri())) revisions.add(item.offeringRevisionIri());
        }
        var eligible = registry.providerPublicationEligibility(revisions,view.snapshot(),budget);
        for (var provider : view.providers().values()) {
            var active = new HashSet<String>();
            for (var instance : provider.instances()) {
                budget.examine();
                if (instance.leaseStatus()==LeaseStatus.ACTIVE || instance.leaseStatus()==LeaseStatus.EXPIRING)
                    active.addAll(instance.offeringRevisionIris());
            }
            for (var item : provider.capabilities()) {
                budget.examine();
                if (!editions.containsKey(item.capabilityIri()) || !Boolean.TRUE.equals(eligible.get(item.offeringRevisionIri()))) continue;
                String name = provider.summary().displayName();
                if (name==null || name.isBlank()) name=provider.summary().providerId();
                var offerings = result.computeIfAbsent(item.capabilityIri(),k -> new TreeMap<>());
                offerings.merge(item.offeringIri(),new Service(name,active.contains(item.offeringRevisionIri())),
                        (a,b) -> a.live()?a:b);
            }
        }
        return result;
    }

    Object execute(Map<String,String> fields) {
        providers.requireRead(actor,correlation,budget);
        boolean manage = steward();
        String action = fields.getOrDefault("action","list");
        String filter = fields.getOrDefault("filter","all");
        if (!Set.of("list","enable","disable").contains(action)
                || !Set.of("all","published","reuse","todo","ok","pause","wait","fix","missing","unknown","groups").contains(filter))
            throw new IllegalArgumentException("INVALID_FILTER");
        if (!manage && (!action.equals("list") || filter.equals("groups"))) throw new SecurityException("RESOURCE_DENIED");
        UUID head = store.currentHead(budget);
        var scopes = store.readPublishedRegistration(budget,() -> collections(head,manage));
        var grants = new TreeSet<String>();
        var options = new ArrayList<Map<String,Object>>();
        for (var scope : scopes) {
            grants.add(scope.grant());
            boolean ambiguous = scopes.stream().anyMatch(other -> other!=scope && other.name().equals(scope.name()));
            options.add(Map.of("id",scope.id(),"name",ambiguous?scope.namespace():scope.name(),"enabled",scope.enabled(),
                    "count",scope.terms().size(),"revision",scope.revision()));
        }
        security.govern(actor,Operation.READ,grants,correlation);
        var result = new LinkedHashMap<String,Object>();
        result.put("scopes",options);
        result.put("steward",manage);
        var release = new ArrayList<Runnable>();
        if (!scopes.isEmpty()) {
            var selected = fields.containsKey("scope") ? scopes.stream().filter(s -> s.id().equals(fields.get("scope")))
                    .findFirst().orElseThrow(() -> new IllegalStateException("REFRESH_REQUIRED"))
                    : scopes.stream().filter(Scope::enabled).findFirst().orElse(scopes.getFirst());
            result.put("scope",selected.id());
            String pin = OfferingFingerprint.hash(head,actor.issuer(),actor.client(),actor.subject(),
                    actor.administratorSessionBinding(),manage,selected.id(),selected.revision());
            result.put("designation",pin);
            if (!action.equals("list")) {
                if (!fields.containsKey("scope") || !pin.equals(fields.get("generation")))
                    throw new IllegalStateException("REFRESH_REQUIRED");
                designate(head,selected,action.equals("enable"));
                return Map.of("saved",true);
            }
            if (selected.enabled()) {
                if (manage) security.govern(actor,Operation.DECLARATION,Set.of(selected.grant()),correlation);
                project(fields,filter,head,selected,pin,manage,release,result);
            } else if (fields.containsKey("generation")) throw new IllegalStateException("REFRESH_REQUIRED");
            release.add(() -> {
                if (scope(selected.namespace(),selected.terms()).revision()!=selected.revision())
                    throw new IllegalStateException("REFRESH_REQUIRED");
            });
        } else if (!action.equals("list") || fields.containsKey("generation") || fields.containsKey("scope"))
            throw new IllegalStateException("REFRESH_REQUIRED");
        for (var check : release) { budget.checkpoint(); check.run(); }
        if (manage && !steward()) throw new SecurityException("RESOURCE_DENIED");
        security.govern(actor,Operation.READ,grants,correlation);
        if (!store.currentHead(budget).equals(head)) throw new IllegalStateException("STALE_SNAPSHOT");
        return result;
    }

    private void project(Map<String,String> fields,String filter,UUID head,Scope selected,String pin,
            boolean manage,List<Runnable> release,Map<String,Object> result) {
        var editions = new TreeMap<String,String>();
        for (var t : selected.terms()) editions.put(t.iri(),t.edition());
        var evidence = registry.qualityEvidence(actor,head,correlation,budget,editions,manage,release);
        long epoch = providers.runtimeEpoch();
        providers.projectDetail(actor,null,false,true,"en",correlation,budget,(view,metadata) -> {
            if (!head.equals(view.snapshot()) || view.more()) throw new IllegalStateException("STALE_SNAPSHOT");
            var offerings = services(view,editions);
            var rows = new ArrayList<Row>();
            for (var t : selected.terms()) {
                budget.examine();
                rows.add(row(t,offerings.getOrDefault(t.iri(),Map.of()),evidence,view.observed()));
            }
            String generation = OfferingFingerprint.hash(pin,epoch,view.observed(),offerings,evidence.waiting,evidence.proposals);
            if (fields.containsKey("generation") && !generation.equals(fields.get("generation")))
                throw new IllegalStateException("REFRESH_REQUIRED");
            String query = fields.getOrDefault("query","").strip().toLowerCase(Locale.ROOT);
            String raw = fields.getOrDefault("offset","0");
            if (!raw.matches("[0-9]{1,5}") || query.length()>160) throw new IllegalArgumentException("INVALID_FILTER");
            int offset = Integer.parseInt(raw);
            if ((offset!=0 || fields.containsKey("detail")) && !fields.containsKey("generation"))
                throw new IllegalStateException("REFRESH_REQUIRED");
            var filtered = rows.stream().filter(r -> r.matches(filter)).filter(r -> query.isEmpty()
                    || r.name().toLowerCase(Locale.ROOT).contains(query)
                    || (!filter.equals("groups") && r.services().stream().anyMatch(s -> s.provider().toLowerCase(Locale.ROOT).contains(query)))
                    || (filter.equals("groups") && r.proposals().stream().anyMatch(p -> (p.provider()+" "+p.operation()+" "+p.description())
                            .toLowerCase(Locale.ROOT).contains(query)))).toList();
            if (offset>filtered.size() || offset%PAGE!=0) throw new IllegalArgumentException("INVALID_FILTER");
            result.put("generation",generation);
            result.put("observed",view.observed());
            result.put("total",rows.size());
            result.put("found",filtered.size());
            for (String key : List.of("published","ok","reuse","todo"))
                if (view.observed() || !Set.of("ok","todo").contains(key))
                    result.put(key,rows.stream().filter(r -> r.matches(key)).count());
            result.put("rows",filtered.stream().skip(offset).limit(PAGE).map(r -> Map.of("id",r.id(),
                    "name",r.name(),"state",r.state(),"services",r.services().size(),"live",r.live(),
                    "proposals",r.proposals().size())).toList());
            if (fields.containsKey("detail")) {
                var item = filtered.stream().skip(offset).limit(PAGE).filter(r -> r.id().equals(fields.get("detail")))
                        .findFirst().orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
                result.put("detail",filter.equals("groups")?item.proposals():item.services());
            }
            return true;
        });
        if (epoch!=providers.runtimeEpoch()) throw new IllegalStateException("REFRESH_REQUIRED");
    }
}
