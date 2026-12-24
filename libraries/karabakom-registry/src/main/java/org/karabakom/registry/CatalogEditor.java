// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import java.util.function.Function;
import org.apache.jena.graph.Node;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.matching.InstalledConceptIndex;
import org.karabakom.engine.matching.InstalledConceptIndex.Term;
import org.karabakom.persistence.*;
import org.karabakom.registry.EnterpriseSemanticCatalog.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** One authenticated Studio request. No catalog data or authority cached between calls. */
record CatalogEditor(EnterpriseKnowledgeStore store, EnterpriseSemanticCatalog catalog,
        EnglishCatalogAssessment matcher, ResourceServer security, ResourceServer.Principal actor, UUID correlation) {
    private static final String STANDARD = "urn:karabakom:catalog:standard-read";
    private static final String DEFAULT = "urn:enterprise:terms:";
    private static final int PAGE = 6;

    private static boolean enterprise(Term term) {
        return term.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-");
    }

    private static String word(Term term,String... roles) {
        for (String role : roles)
            for (var w : term.words()) if (role.equals(w.role())) return w.value();
        return "";
    }

    private static Map<String,Object> row(Term term) {
        var row = new HashMap<String,Object>();
        row.put("concept",term.concept());
        row.put("name",word(term,"LABEL","IDENTIFIER"));
        row.put("meaning",word(term,"DEFINITION","DESCRIPTION"));
        row.put("enterprise",enterprise(term));
        row.put("synonyms",term.words().stream().filter(w -> Set.of("SYNONYM","ALTERNATIVE").contains(w.role()))
                .map(w -> w.value()).distinct().limit(32).toList());
        return row;
    }

    private boolean writable(String namespace) {
        if (!actor.human() || actor.administrator()) return false;
        try {
            security.govern(actor,Operation.DECLARATION,Set.of(EnterpriseSemanticCatalog.namespaceGrant(namespace)),correlation);
            return true;
        } catch (SecurityException denied) { return false; }
    }

    private Map<String,Object> exact(Entry entry) {
        var model = store.definition(entry.graph());
        try {
            var node = model.getResource(entry.iri());
            var synonyms = new TreeSet<String>();
            node.listProperties(model.getProperty("http://www.w3.org/2004/02/skos/core#hiddenLabel"))
                    .forEachRemaining(s -> synonyms.add(s.getString()));
            return Map.of("name",node.getRequiredProperty(RDFS.label).getString(),
                    "meaning",node.getRequiredProperty(RDFS.comment).getString(),"synonyms",synonyms);
        } finally { model.close(); }
    }

    private Map<String,Object> detail(UUID head,Term term,boolean standards) {
        var result = row(term);
        if (!enterprise(term)) return result;
        var current = catalog.find(actor,head,term.concept(),correlation).orElseThrow();
        result.putAll(exact(current));
        result.put("editable",standards && current.kind() == Kind.SKOS_CONCEPT && writable(EnterpriseSemanticCatalog.namespace(term.concept()))
                && ((Set<?>)result.get("synonyms")).stream().noneMatch(s -> s.toString().contains(",")));
        var snapshot = store.snapshot(head);
        for (int i=0;i<64 && snapshot.parent().isPresent();i++) {
            snapshot = store.snapshot(snapshot.parent().get());
            if (snapshot.active().contains(current.graph())) continue;
            catalog.find(actor,snapshot.id(),term.concept(),correlation).ifPresent(old -> result.put("previous",exact(old)));
            break;
        }
        return result;
    }

    static Set<String> synonyms(Map<String,String> request) {
        var result = new TreeSet<String>();
        if (request.containsKey("synonyms"))
            for (String s : request.get("synonyms").split(",",-1))
                if (s.isBlank() || !result.add(s.strip()) || result.size()>32)
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
        return result;
    }

    private static String required(Map<String,String> request,String key) {
        String value = request.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("MALFORMED_REQUEST");
        return value.strip();
    }

    Object execute(Map<String,String> request,Function<Map<String,String>,Object> revision) {
        String action = required(request,"action");
        var head = store.current().id();
        var rights = security.registryReadAuthority(actor,correlation).resources();
        String scope = OfferingFingerprint.hash(head,actor.issuer(),actor.client(),actor.subject(),
                rights.map(TreeSet::new).map(Object::toString).orElse("*"));
        boolean list = action.equals("list");
        int offset = Integer.parseInt(request.getOrDefault("offset","0"));
        if (offset<0 || offset%PAGE!=0) throw new IllegalArgumentException("MALFORMED_REQUEST");
        if ((!list || offset!=0 || request.containsKey("head")) &&
                (!head.toString().equals(request.get("head")) || !scope.equals(request.get("scope"))))
            throw new IllegalStateException("STALE_SNAPSHOT");
        var grants = new TreeSet<String>();
        boolean standards = rights.isEmpty() || rights.get().contains(STANDARD);
        if (standards) grants.add(STANDARD);
        var collections = new TreeSet<String>();
        if (rights.isEmpty() || rights.get().contains(EnterpriseSemanticCatalog.namespaceGrant(DEFAULT)))
            collections.add(DEFAULT);
        var access = new MatchingVocabularyAccess((ImportStorage)store,iri -> {
            String ns = EnterpriseSemanticCatalog.namespace(iri);
            String grant = EnterpriseSemanticCatalog.namespaceGrant(ns);
            if (rights.isPresent() && !rights.get().contains(grant)) return false;
            grants.add(grant);
            collections.add(ns);
            return true;
        });
        // Matching indexes skip literals over 512 characters. Keep longer enterprise
        // descriptions from the same authorized graph visit for display and search.
        var descriptions = new HashMap<String,String>();
        var index = new InstalledConceptIndex(visitor -> access.visit((edition,graph,snapshot,filter) -> {
            if (snapshot == null) {
                if (standards) visitor.accept(edition,graph,snapshot,filter);
                return;
            }
            visitor.accept(edition,graph,snapshot,candidates -> {
                var permitted = filter.select(candidates);
                graph.forEach(Node.ANY,RDFS.comment.asNode(),Node.ANY,triple -> {
                    if (triple.getSubject().isURI() && permitted.contains(triple.getSubject().getURI())
                            && triple.getObject().isLiteral()) {
                        String text = triple.getObject().getLiteralLexicalForm();
                        if (text.length()>512 && text.length()<=1024) descriptions.put(triple.getSubject().getURI(),text);
                    }
                });
                return permitted;
            });
        }),System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
        if (!head.equals(index.vocabularySnapshot)) throw new IllegalStateException("STALE_SNAPSHOT");
        Runnable verify = () -> {
            security.govern(actor,Operation.READ,grants,correlation);
            if (!head.equals(store.current().id())) throw new IllegalStateException("STALE_SNAPSHOT");
        };
        verify.run();
        Function<Term,Map<String,Object>> project = term -> {
            var value = row(term);
            if (enterprise(term) && descriptions.containsKey(term.concept()))
                value.put("meaning",descriptions.get(term.concept()));
            return value;
        };
        var result = new HashMap<String,Object>();
        result.put("head",head.toString());
        result.put("scope",scope);
        if (list) {
            String query = request.getOrDefault("query","").strip().toLowerCase(Locale.ROOT);
            String source = request.getOrDefault("source","all");
            if (query.length()>160 || !Set.of("all","enterprise","standard").contains(source))
                throw new IllegalArgumentException("MALFORMED_REQUEST");
            var rows = index.uniqueTerms().filter(t -> source.equals("all") || enterprise(t)==source.equals("enterprise"))
                    .filter(t -> query.isEmpty() || enterprise(t)
                            && descriptions.getOrDefault(t.concept(),"").toLowerCase(Locale.ROOT).contains(query)
                            || t.words().stream().anyMatch(w -> w.value().toLowerCase(Locale.ROOT).contains(query)))
                    .sorted(Comparator.comparing((Term t) -> word(t,"LABEL","IDENTIFIER"),String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(Term::concept)).skip(offset).limit(PAGE+1).toList();
            result.put("rows",rows.stream().limit(PAGE).map(project).toList());
            result.put("more",rows.size()>PAGE);
            for (String ns : collections) grants.add(EnterpriseSemanticCatalog.namespaceGrant(ns));
            result.put("collections",collections.stream().filter(ns -> standards && writable(ns)).limit(64)
                    .map(ns -> Map.of("id",OfferingFingerprint.hash(ns),"name",ns.substring(0,ns.length()-1)
                            .replaceFirst("^.*[:/#]","").replace('-',' ').replace('_',' '))).toList());
        } else if (action.equals("open")) {
            result.put("term",detail(head,index.uniqueTerms().filter(t -> t.concept().equals(request.get("concept")))
                    .findFirst().orElseThrow(),standards));
        } else {
            if (!standards || !actor.human() || actor.administrator()) throw new SecurityException("RESOURCE_DENIED");
            boolean edit = action.equals("edit");
            var names = new TreeSet<String>();
            for (String s : synonyms(request))
                if (!names.add(InstalledConceptIndex.phrase(s))) throw new IllegalArgumentException("MALFORMED_REQUEST");
            String meaning = required(request,"meaning");
            Definition proposal = null;
            var conflicts = new HashSet<String>();
            boolean blocked = false;
            if (edit) {
                String iri = required(request,"concept");
                var entry = catalog.find(actor,head,iri,correlation).orElseThrow();
                if (entry.kind()!=Kind.SKOS_CONCEPT || !writable(EnterpriseSemanticCatalog.namespace(iri)))
                    throw new SecurityException("RESOURCE_DENIED");
                var old = exact(entry);
                if (old.get("meaning").equals(meaning) && old.get("synonyms").equals(synonyms(request)))
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
                if (names.contains(InstalledConceptIndex.phrase(old.get("name").toString())))
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
                for (Object s : (Set<?>)old.get("synonyms")) names.remove(InstalledConceptIndex.phrase(s.toString()));
            } else {
                if (!Set.of("check","create").contains(action)) throw new IllegalArgumentException("MALFORMED_REQUEST");
                String ns = collections.stream().filter(n -> OfferingFingerprint.hash(n).equals(request.get("collection")))
                        .filter(this::writable).findFirst().orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
                String label = required(request,"name");
                String key = InstalledConceptIndex.phrase(label);
                if (!names.add(key) || key.isBlank()) throw new IllegalArgumentException("MALFORMED_REQUEST");
                proposal = new Definition(ns,"Term"+OfferingFingerprint.hash(key).substring(0,40),
                        Kind.SKOS_CONCEPT,label,meaning,null,null,Set.of(),synonyms(request),Set.of());
                var assessment = matcher.assess(store,actor,security,head,proposal,correlation);
                grants.addAll(assessment.authorizedGrants());
                blocked = assessment.outcome()!=CatalogSemanticAssessment.Outcome.UNMATCHED;
                for (var c : assessment.comparisons()) {
                    blocked |= c.evaluationLimited() || c.omittedAlternatives()>0 || c.omittedContradictory()>0;
                    c.candidates().forEach(candidate -> conflicts.add(candidate.iri()));
                    c.contradictory().forEach(candidate -> conflicts.add(candidate.iri()));
                }
            }
            var matches = index.uniqueTerms().filter(t -> conflicts.contains(t.concept()) ||
                    t.words().stream().anyMatch(w -> Set.of("LABEL","ALTERNATIVE","SYNONYM").contains(w.role())
                            && names.contains(w.phrase()))).sorted(Comparator.comparing(Term::concept))
                    .limit(PAGE).map(project).toList();
            verify.run();
            if (blocked || !matches.isEmpty() || !conflicts.isEmpty()) return Map.of("matches",matches);
            if (edit) {
                var response = revision.apply(request);
                if (response instanceof SynonymImpact.Impact impact)
                    return Map.of("preview",impact.preview(),"affected",impact.impacted().size(),"ambiguous",impact.ambiguous());
                return Map.of("saved",true);
            }
            String preview = OfferingFingerprint.hash(scope,proposal.iri(),proposal.label(),meaning,new TreeSet<>(proposal.synonyms()));
            if (action.equals("check")) return Map.of("preview",preview);
            if (!preview.equals(request.get("preview"))) throw new IllegalStateException("REFRESH_REQUIRED");
            String difference = required(request,"difference");
            if (difference.length()<12 || required(request,"context").length()<12)
                throw new IllegalArgumentException("MALFORMED_REQUEST");
            var evidence = new NoveltyEvidence(head,proposal,"","",required(request,"context"),difference,Set.of(),Set.of(),Set.of());
            var decision = new Adjudication(MeaningDecision.ESTABLISHED_NEW_MEANING,null,null,Set.of(),difference,evidence);
            var outcome = catalog.resolve(actor,head,proposal,decision,null,correlation);
            if (outcome.commit()==null || !proposal.iri().equals(outcome.canonicalIri()))
                throw new IllegalStateException("REFRESH_REQUIRED");
            return Map.of("saved",true);
        }
        verify.run();
        return result;
    }
}
