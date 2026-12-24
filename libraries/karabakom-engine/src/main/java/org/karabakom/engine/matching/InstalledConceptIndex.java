// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.matching;

import java.text.Normalizer;
import java.util.*;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.karabakom.engine.graph.OntologyGraphView;


/** Detached edition-scoped lexical postings over installed ontology and authorized active
 * enterprise vocabulary. Lexical origins and admission reasons travel with each term. */
public final class InstalledConceptIndex {
    public static final String RDFS = "http://www.w3.org/2000/01/rdf-schema#";
    static final String OWL = "http://www.w3.org/2002/07/owl#";
    public static final String SKOS = "http://www.w3.org/2004/02/skos/core#";
    static final String TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
    static final String CAPABILITY = "https://karabakom.org/karabakom/ontology/capability/Capability";
    static final String VOCABULARY_GRAPH = "urn:karabakom:enterprise:vocabulary:v-";
    static final Map<String,String> TYPES = Map.of(OWL+"Class","OWL_CLASS",RDFS+"Class","RDFS_CLASS",
            OWL+"DatatypeProperty","DATATYPE_PROPERTY",OWL+"ObjectProperty","OBJECT_PROPERTY",
            RDFS+"Datatype","DATATYPE",SKOS+"Concept","SKOS_CONCEPT");
    private static final String IOF = "https://spec.industrialontologies.org/ontology/";
    private static final String COMMONS = "https://www.omg.org/spec/Commons/AnnotationVocabulary/";
    private static final String SUPPLY_CHAIN = IOF+"supplychain/SupplyChain/";
    private static final String IOF_SYNONYM = IOF+"annotation/synonym";
    private static final Map<String,String> WORDS = Map.ofEntries(
            Map.entry(RDFS+"label","LABEL"), Map.entry(SKOS+"prefLabel","LABEL"),
            Map.entry(SKOS+"altLabel","ALTERNATIVE"), Map.entry(SKOS+"definition","DEFINITION"),
            Map.entry(RDFS+"comment","DESCRIPTION"), Map.entry(SKOS+"hiddenLabel","SYNONYM"),
            Map.entry(IOF+"annotation/naturalLanguageDefinition","DEFINITION"),
            Map.entry(IOF_SYNONYM,"SYNONYM"), Map.entry(COMMONS+"synonym","SYNONYM"),
            Map.entry(IOF+"annotation/acronym","ACRONYM"), Map.entry(COMMONS+"acronym","ACRONYM"),
            Map.entry(IOF+"annotation/abbreviation","ABBREVIATION"), Map.entry(COMMONS+"abbreviation","ABBREVIATION"));

    public record Lexeme(String role,String value,String originalLanguage,String phrase,String predicate,String admission) {
        public String language() { return originalLanguage.toLowerCase(Locale.ROOT); }
    }
    public record Term(String concept,String edition,List<String> types,List<Lexeme> words,
                List<String> parents,List<String> domains,List<String> ranges,List<String> properties,List<String> equivalents,
                UUID vocabularySnapshot) {
        public Term {
            types=List.copyOf(types); words=List.copyOf(words); parents=List.copyOf(parents);
            domains=List.copyOf(domains); ranges=List.copyOf(ranges);
            properties=List.copyOf(properties); equivalents=List.copyOf(equivalents);
        }
        public Term(String concept,String edition,List<String> types,List<Lexeme> words,
                List<String> parents,List<String> domains,List<String> ranges,List<String> properties,List<String> equivalents) {
            this(concept,edition,types,words,parents,domains,ranges,properties,equivalents,null);
        }
    }
    /** Visit exact unambiguous identities inside this already scoped, detached index. */
    public java.util.stream.Stream<Term> uniqueTerms() {
        return digests.values().stream().filter(bucket -> bucket.size() == 1).map(List::getFirst);
    }

    public final String composition;
    public final UUID vocabularySnapshot;
    final long constructionNanos;
    public final int count;
    final int annotated;
    final int annotations;
    private final Map<String,List<Term>> postings = new HashMap<>();
    private final Set<String> saturatedPostings = new HashSet<>();
    private final Map<String,List<Term>> qualifiedSuffixes = new HashMap<>();
    private final Set<String> incompleteSuffixes = new HashSet<>();
    private final Set<String> incompletePostings = new HashSet<>();
    private final Map<String,List<Term>> digests = new HashMap<>();

    /** Build detached postings while the source owns each borrowed graph view. */
    public InstalledConceptIndex(VocabularyAccess source,long end) {
        check(end);
        long start = System.nanoTime();
        int[] counts = new int[3];
        UUID[] observedSnapshot = new UUID[1];
        var vocabulary = source.visit((edition,graph,snapshot,scope) -> {
            var customer = scope instanceof CustomerVocabulary.Scope reviewed ? reviewed : null;
            boolean enterprise = edition.startsWith(VOCABULARY_GRAPH);
            if (enterprise) {
                if (snapshot == null) throw new IllegalStateException("INCONSISTENT_VOCABULARY_SNAPSHOT");
                if (observedSnapshot[0] == null) observedSnapshot[0] = snapshot;
                else if (!observedSnapshot[0].equals(snapshot))
                    throw new IllegalStateException("INCONSISTENT_VOCABULARY_SNAPSHOT");
            }
            var names = new TreeMap<String,SortedSet<String>>();
            TYPES.forEach((type,category) -> graph.forEach(Node.ANY,uri(TYPE),uri(type),t -> {
                check(end);
                if (t.getSubject().isURI() && t.getSubject().getURI().length() <= 512)
                    names.computeIfAbsent(t.getSubject().getURI(),k -> new TreeSet<>()).add(category);
                if (counts[0]+names.size()>100000) throw new IllegalStateException("INDEX_LIMIT");
            }));
            if (enterprise) {
                graph.forEach(Node.ANY,uri(TYPE),uri(CAPABILITY),t -> {
                    check(end);
                    if (t.getSubject().isURI() && t.getSubject().getURI().length()<=512)
                        names.computeIfAbsent(t.getSubject().getURI(),k -> new TreeSet<>()).add("CAPABILITY");
                });
                names.keySet().removeIf(name -> !vocabularyFamily(edition,name));
                names.keySet().retainAll(scope.select(Set.copyOf(names.keySet())));
            }
            boolean reviewedSupplyChain = edition.equals("urn:karabakom:graph:ontology:iof")
                    && graph.contains(uri(SUPPLY_CHAIN), uri(OWL+"versionIRI"),
                    uri(IOF+"202502/supplychain/SupplyChain/"));
            var supplyChainDocument = NodeFactory.createLiteralDT(SUPPLY_CHAIN,
                    org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI);
            names.forEach((name,types) -> {
                check(end);
                var local = local(name);
                var words = new ArrayList<Lexeme>();
                words.add(new Lexeme("IDENTIFIER",local,"",phrase(local),"","TECHNICAL_IDENTIFIER"));
                boolean supplyChainTerm = reviewedSupplyChain && graph.contains(uri(name),
                        uri(RDFS+"isDefinedBy"), supplyChainDocument);
                WORDS.forEach((predicate,role) -> {
                    if (!enterprise && customer==null && predicate.equals(SKOS+"hiddenLabel")) return;
                    graph.forEach(uri(name),uri(predicate),Node.ANY,t -> {
                    var n = t.getObject();
                    if (!n.isLiteral()) return;
                    String value=n.getLiteralLexicalForm(), lang=n.getLiteralLanguage();
                    if (lang.isEmpty() && !"http://www.w3.org/2001/XMLSchema#string".equals(n.getLiteralDatatypeURI())) return;
                    if (value.isBlank() || value.length()>512 || value.chars().anyMatch(Character::isISOControl)) return;
                    String normalized=phrase(value);
                    if (customer!=null && normalized.isBlank()) return;
                    String reason = customer==null
                            ? admission(lang, role, predicate, value, normalized, local, supplyChainTerm)
                            : customer.admit(lang,predicate);
                    if (reason != null) {
                        words.add(new Lexeme(role,value,lang,normalized,predicate,reason));
                        if (role.equals("LABEL") && normalized.matches("[a-z]+(?: [a-z]+){2,7}")) {
                            StringBuilder initials = new StringBuilder();
                            for (String token : normalized.split(" ")) initials.append(token.charAt(0));
                            words.add(new Lexeme("DERIVED_INITIALS",value,lang,initials.toString(),
                                    predicate,"PREFERRED_LABEL_INITIALS"));
                        }
                    }
                    if (words.size()>64) throw new IllegalStateException("INDEX_LIMIT");
                    });
                });
                if (customer!=null) {
                    if (words.stream().noneMatch(CustomerVocabulary::lexical)) return;
                    counts[0]++;
                    if (digests.containsKey(SemanticDigest.digest(name)))
                        throw new IllegalStateException("CANONICAL_IDENTITY_CONFLICT");
                }
                words.sort(Comparator.comparing(Lexeme::role).thenComparing(Lexeme::value).thenComparing(Lexeme::originalLanguage)
                        .thenComparing(Lexeme::predicate));
                var parents = new TreeSet<String>(edges(graph,name,RDFS+"subClassOf"));
                if (enterprise && types.contains("SKOS_CONCEPT")) parents.addAll(edges(graph,name,SKOS+"broader"));
                var term=new Term(name,edition,List.copyOf(types),List.copyOf(words),List.copyOf(parents),
                        edges(graph,name,RDFS+"domain"),edges(graph,name,RDFS+"range"),properties(graph,name,names),
                        equivalents(graph,name,types),enterprise ? snapshot : null);
                digests.computeIfAbsent(SemanticDigest.digest(name),k -> new ArrayList<>()).add(term);
                var keys=new TreeSet<String>();
                for (var word:words) if (!Set.of("DEFINITION","DESCRIPTION").contains(word.role())) {
                    keys.add(word.phrase());
                    keys.addAll(List.of(word.phrase().split(" ")));
                }
                keys.remove("");
                keys.forEach(key -> postings.computeIfAbsent(key,k -> new ArrayList<>()).add(term));
                if (words.stream().anyMatch(w -> Set.of("LABEL","ALTERNATIVE","SYNONYM").contains(w.role()))) counts[1]++;
                counts[2]+=(int) words.stream().filter(w -> !w.role().equals("IDENTIFIER")
                        && !w.role().equals("DERIVED_INITIALS")).count();
            });
            if (customer==null) counts[0]+=names.size();
        });
        if (observedSnapshot[0] != null && !observedSnapshot[0].equals(vocabulary.snapshot()))
            throw new IllegalStateException("INCONSISTENT_VOCABULARY_SNAPSHOT");
        composition = vocabulary.composition();
        vocabularySnapshot = vocabulary.snapshot();
        // A popular token must not hide exact aliases. Retain bounded exact postings for
        // saturated keys and signal any incomplete exact set to the classifier.
        postings.replaceAll((key,terms) -> {
            if (terms.size()<=128) return terms;
            saturatedPostings.add(key);
            terms.sort(Comparator.comparing(Term::concept).thenComparing(Term::edition));
            var exact=new ArrayList<Term>();
            for (var term:terms) {
                check(end);
                var suffixes=new HashSet<String>();
                for (var word:term.words()) {
                    if (word.role().equals("DEFINITION") || word.role().equals("DESCRIPTION")
                            || !word.phrase().endsWith(" "+key)) continue;
                    for (int i=word.phrase().indexOf(' ');i>=0;i=word.phrase().indexOf(' ',i+1))
                        suffixes.add(word.phrase().substring(i+1));
                }
                for (String suffix:suffixes) {
                    var bucket=qualifiedSuffixes.computeIfAbsent(suffix,ignored->new ArrayList<>());
                    if (bucket.size()<128) bucket.add(term);
                    else incompleteSuffixes.add(suffix);
                }
                if (term.words().stream().anyMatch(w->w.phrase().equals(key)
                        && !Set.of("DESCRIPTION","DEFINITION").contains(w.role()))) exact.add(term);
            }
            if (exact.size()<=128) return exact;
            incompletePostings.add(key);
            return List.copyOf(exact.subList(0,128));
        });
        postings.replaceAll((key, terms) -> List.copyOf(terms));
        qualifiedSuffixes.replaceAll((key, terms) -> List.copyOf(terms));
        digests.replaceAll((key, terms) -> List.copyOf(terms));
        count=counts[0]; annotated=counts[1]; annotations=counts[2];
        constructionNanos=System.nanoTime()-start;
        check(end);
    }

    private static List<String> equivalents(OntologyGraphView graph,String name,Set<String> types) {
        if (types.contains("OWL_CLASS") || types.contains("RDFS_CLASS"))
            return edges(graph,name,OWL+"equivalentClass");
        if (types.contains("OBJECT_PROPERTY") || types.contains("DATATYPE_PROPERTY"))
            return edges(graph,name,OWL+"equivalentProperty");
        return List.of();
    }

    private static List<String> properties(OntologyGraphView graph,String name,Map<String,SortedSet<String>> names) {
        var result = new TreeSet<String>();
        graph.forEach(Node.ANY,uri(RDFS+"domain"),uri(name),t -> {
            if (!t.getSubject().isURI()) return;
            String candidate = t.getSubject().getURI();
            var categories = names.get(candidate);
            if (categories != null && (categories.contains("DATATYPE_PROPERTY") || categories.contains("OBJECT_PROPERTY")))
                result.add(candidate);
            if (result.size()>128) throw new IllegalStateException("INDEX_LIMIT");
        });
        return List.copyOf(result);
    }

    private static String admission(String lang,String role,String predicate,String value,String normalized,
                                    String local,boolean reviewedSupplyChainTerm) {
        if (eligible(lang.toLowerCase(Locale.ROOT),role,normalized,local))
            return lang.isEmpty() ? "IDENTIFIER_CORROBORATED_LABEL" : "ENGLISH_TAG";
        if (!lang.isEmpty()) return null;
        if ((role.equals("ABBREVIATION") || role.equals("ACRONYM")) && value.matches("[A-Z][A-Z0-9]{1,15}"))
            return "DECLARED_TECHNICAL_SYMBOL";
        if (reviewedSupplyChainTerm && predicate.equals(IOF_SYNONYM))
            return "REVIEWED_IOF_202502_SUPPLY_CHAIN_SYNONYM";
        return null;
    }

    private static List<String> edges(OntologyGraphView graph,String name,String predicate) {
        var result=new TreeSet<String>();
        graph.forEach(uri(name),uri(predicate),Node.ANY,t -> {
            if (t.getObject().isURI()) result.add(t.getObject().getURI());
            if (result.size()>128) throw new IllegalStateException("INDEX_LIMIT");
        });
        return List.copyOf(result);
    }

    public List<Term> annotated(String digest) {
        return digests.getOrDefault(digest,List.of());
    }

    public List<Term> lookup(String phrase) {
        return postings.getOrDefault(phrase,List.of());
    }

    boolean saturated(String token) {
        return saturatedPostings.contains(token);
    }

    boolean addQualifiedSuffixes(String name,Set<Term> hits) {
        hits.addAll(qualifiedSuffixes.getOrDefault(name,List.of()));
        return incompleteSuffixes.contains(name);
    }

    boolean incomplete(String phrase) {
        return incompletePostings.contains(phrase);
    }
    public static void check(long end) {
        if (Thread.currentThread().isInterrupted() || System.nanoTime()-end>=0)
            throw new IllegalStateException("MATCH_INTERRUPTED_OR_EXPIRED");
    }
    public static String local(String iri) {
        return iri.substring(1+Math.max(iri.lastIndexOf(':'),Math.max(iri.lastIndexOf('/'),iri.lastIndexOf('#'))));
    }
    private static Node uri(String value) { return NodeFactory.createURI(value); }
    private static boolean vocabularyFamily(String graph,String concept) {
        String root = VOCABULARY_GRAPH + SemanticDigest.digest(concept);
        return graph.equals(root) || graph.startsWith(root + "-r-");
    }
    public static boolean eligible(String language,String role,String normalized,String local) {
        return language.matches("en(?:-[a-z0-9]{1,8})*") || language.isEmpty() && role.equals("LABEL")
                && !normalized.isBlank() && normalized.equals(phrase(local));
    }

    public static String phrase(String s) {
        String normal=Normalizer.normalize(s,Normalizer.Form.NFC)
                .replaceAll("([A-Z])([A-Z][a-z])","$1 $2").replaceAll("([a-z0-9])([A-Z])","$1 $2")
                .replaceAll("[_\\s-]+"," ").strip().toLowerCase(Locale.ROOT);
        return normal.replaceAll("\\b([a-z]{3,})ies\\b","$1y")
                .replaceAll("\\b([a-z]{3,}[^siu])s\\b","$1");
    }
}


