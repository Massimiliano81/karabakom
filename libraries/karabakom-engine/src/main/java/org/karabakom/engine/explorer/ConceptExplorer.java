// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import static org.karabakom.engine.explorer.ExplorerTerms.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import org.apache.jena.graph.Node;
import org.apache.jena.riot.out.NodeFmtLib;
import org.karabakom.engine.exception.ConceptExplorerException;
import org.karabakom.engine.exception.ConceptExplorerException.Reason;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.SelectQueryResult;
import org.karabakom.engine.query.SparqlQueryEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * High-level, ontology-agnostic exploration of an existing immutable snapshot.
 * All RDF access goes through SparqlQueryEngine, preserving native offline policy,
 * exact scope isolation and transaction ownership. Construction performs no query.
 * This component borrows its engine and owns no Dataset, Model, cache or index;
 * returned records contain only detached immutable collections and Jena Nodes.
 * Independent operations are safe to run concurrently while the caller keeps the
 * KnowledgeGraph open. Closing the graph during an operation fails subsequent
 * queries explicitly; there is no partially successful return value.
 *
 * <p>Search is lexical SPARQL evaluation, with no semantic similarity or extra
 * index. Hierarchies use batched breadth-first traversal of asserted named edges,
 * report shortest distance and detect cycles. No OWL inference, equivalence closure,
 * arbitrary class-expression interpretation or exact document-level triple
 * attribution is attempted. Every multi-query operation shares one deadline and
 * cumulative query/row budget. Cooperative deadlines do not provide hard CPU or
 * heap quotas, and ARQ may do more work than the returned page size suggests.
 *
 * <p>For example, {@code explorer.findConcept(iri)} returns an Optional descriptor;
 * {@code explorer.getAncestors(iri, HierarchyOptions.defaults(), options)} reports
 * separately whether the depth bound prevented exhausting the named closure.
 */
public final class ConceptExplorer {
    private static final Logger LOG = LoggerFactory.getLogger(ConceptExplorer.class);
    private static final int BATCH = 100;
    private final SparqlQueryEngine engine;
    private final AnnotationVocabulary vocabulary;
    private final LongSupplier clock;

    /** Borrows an engine with standard annotation roles; performs no RDF access. */
    public ConceptExplorer(SparqlQueryEngine engine) { this(engine, AnnotationVocabulary.defaults()); }
    /** Borrows an engine and immutable configurable annotation roles. */
    public ConceptExplorer(SparqlQueryEngine engine, AnnotationVocabulary vocabulary) { this(engine, vocabulary, System::nanoTime); }
    /** Injects a monotonic clock for deterministic operation-deadline verification. */
    ConceptExplorer(SparqlQueryEngine engine, AnnotationVocabulary vocabulary, LongSupplier clock) {
        this.engine = Objects.requireNonNull(engine);
        this.vocabulary = Objects.requireNonNull(vocabulary);
        this.clock = Objects.requireNonNull(clock);
    }

    /** Finds a resource with default union visibility and presentation preferences. */
    public Optional<ConceptDescriptor> findConcept(String resourceIri) { return findConcept(resourceIri, ExplorerOptions.defaults()); }
    /**
     * Describes a known resource, including one occurring only as predicate/object.
     * Unknown IRIs return Optional.empty; query failures are never converted to absence.
     */
    public Optional<ConceptDescriptor> findConcept(String resourceIri, ExplorerOptions options) {
        return findConcept(resourceIri, new Operation(options));
    }

    Optional<ConceptDescriptor> findConcept(String resourceIri, Operation op) {
        String term = iri(resourceIri);
        var known = op.select("SELECT ?s { VALUES ?s { " + term + " } FILTER EXISTS { { ?s ?p ?o } UNION { ?x ?s ?o } UNION { ?x ?p ?s } } }");
        return known.isEmpty() ? Optional.empty() : Optional.of(describe(op, List.of(resourceIri)).getFirst());
    }

    /** Searches all standard fields with default union visibility and pagination. */
    public ExplorerPage<ConceptDescriptor> search(String text) {
        return search(text, ConceptSearchOptions.defaults(), ExplorerOptions.defaults());
    }
    /**
     * Searches described named subjects, deduplicating by IRI before paging. Ranks
     * are exact IRI, exact label/local name, prefix, substring, alternative label,
     * then definition/description. Equal ranks sort by IRI; language preferences
     * choose display labels but do not hide matching foreign-language annotations.
     */
    public ExplorerPage<ConceptDescriptor> search(String text, ConceptSearchOptions search, ExplorerOptions options) {
        return search(text, search, options, Optional.empty());
    }

    /** Restrict matching annotated literals to an exact language tag before ranking and paging. */
    public ExplorerPage<ConceptDescriptor> search(String text, ConceptSearchOptions search, ExplorerOptions options,
            Optional<String> language) {
        String languageFilter = language.map(ExplorerOptions::language)
                .map(tag -> " && LCASE(LANG(?value)) = " + literal(tag)).orElse("");
        if (text == null || text.isBlank() || text.length() > 1024) {
            throw new IllegalArgumentException("Search text must contain 1..1024 UTF-16 code units and must not be blank");
        }
        Objects.requireNonNull(search);
        var op = new Operation(options);
        String needle = "LCASE(" + literal(text) + ")";
        var branches = new ArrayList<String>();
        for (var field : search.fields().stream().sorted().toList()) {
            if (field == ConceptSearchOptions.Field.IRI) {
                branches.add("{ ?s ?candidatePredicate ?candidateObject FILTER(STR(?s) = " + literal(text) + ") BIND(0 AS ?rank) }");
            } else if (field == ConceptSearchOptions.Field.LOCAL_NAME) {
                String local = "LCASE(REPLACE(STR(?s), \"^.*[/#:]\", \"\"))";
                branches.add("{ ?s ?candidatePredicate ?candidateObject FILTER(CONTAINS(" + local + ", " + needle + ")) BIND("
                        + rank(local, needle) + " AS ?rank) }");
            } else {
                var role = switch (field) {
                    case LABEL -> AnnotationVocabulary.Role.LABEL;
                    case ALTERNATIVE_LABEL -> AnnotationVocabulary.Role.ALTERNATIVE_LABEL;
                    case DEFINITION -> AnnotationVocabulary.Role.DEFINITION;
                    case DESCRIPTION -> AnnotationVocabulary.Role.DESCRIPTION;
                    default -> throw new IllegalStateException("Unexpected search field");
                };
                String value = "LCASE(STR(?value))";
                String score = field == ConceptSearchOptions.Field.LABEL ? rank(value, needle)
                        : field == ConceptSearchOptions.Field.ALTERNATIVE_LABEL ? "4" : "5";
                branches.add("{ VALUES ?annotation { " + iris(vocabulary.predicates().get(role)) + " } ?s ?annotation ?value . "
                        + "FILTER(isLiteral(?value)" + languageFilter + " && CONTAINS(" + value + ", " + needle + ")) BIND(" + score + " AS ?rank) }");
            }
        }
        String query = "SELECT ?s (MIN(?rank) AS ?score) { { " + String.join(" UNION ", branches) + " } FILTER(isIRI(?s)) "
                + selection(search.types(), search.includeDeprecated()) + " } GROUP BY ?s ORDER BY ?score STR(?s)" + page(search.page());
        return conceptPage(op, query, search.page());
    }

    /** Lists described named subjects with default visibility, including untyped resources. */
    public ExplorerPage<ConceptDescriptor> listConcepts() { return listConcepts(Set.of(), true, PageRequest.defaults(), ExplorerOptions.defaults()); }
    /** Lists distinct named subjects in IRI order, optionally filtering asserted categories and deprecation. */
    public ExplorerPage<ConceptDescriptor> listConcepts(Set<ConceptType> types, boolean includeDeprecated, PageRequest page, ExplorerOptions options) {
        var op = new Operation(options);
        return conceptPage(op, "SELECT DISTINCT ?s { ?s ?p ?o FILTER(isIRI(?s)) " + selection(Set.copyOf(types), includeDeprecated)
                + " } ORDER BY STR(?s)" + page(page), page);
    }

    /** Returns explicitly asserted RDF types, retaining anonymous objects and applying a finite page. */
    public ExplorerPage<Node> getTypes(String resourceIri, PageRequest page, ExplorerOptions options) {
        var op = new Operation(options);
        var rows = op.select("SELECT DISTINCT ?v { " + iri(resourceIri) + " a ?v } ORDER BY " + termOrder("?v") + page(page));
        return paged(rows.stream().map(row -> row.get("v")).toList(), page);
    }
    /** Returns the first page of asserted types with union visibility. */
    public ExplorerPage<Node> getTypes(String resourceIri) { return getTypes(resourceIri, PageRequest.defaults(), ExplorerOptions.defaults()); }

    /** Returns directly asserted named superclasses, excluding anonymous expressions and self-edges. */
    public ExplorerPage<String> getSuperClasses(String resourceIri) { return getSuperClasses(resourceIri, PageRequest.defaults(), ExplorerOptions.defaults()); }
    /** Returns directly asserted named superclasses in the selected scope. */
    public ExplorerPage<String> getSuperClasses(String resourceIri, PageRequest page, ExplorerOptions options) {
        return direct(resourceIri, SUBCLASS, false, page, options);
    }
    /** Returns directly asserted named subclasses with default scope and pagination. */
    public ExplorerPage<String> getSubClasses(String resourceIri) { return getSubClasses(resourceIri, PageRequest.defaults(), ExplorerOptions.defaults()); }
    /** Returns directly asserted named subclasses in the selected scope. */
    public ExplorerPage<String> getSubClasses(String resourceIri, PageRequest page, ExplorerOptions options) {
        return direct(resourceIri, SUBCLASS, true, page, options);
    }
    /** Returns bounded ancestors; depth is shortest asserted-edge distance, not inferred subsumption. */
    public HierarchyResult getAncestors(String resourceIri, HierarchyOptions hierarchy, ExplorerOptions options) {
        return hierarchy(new Operation(options), resourceIri, false, hierarchy);
    }
    /** Returns ancestors using default finite traversal budgets and union visibility. */
    public HierarchyResult getAncestors(String resourceIri) { return getAncestors(resourceIri, HierarchyOptions.defaults(), ExplorerOptions.defaults()); }
    /** Returns bounded descendants with the same cycle and budget guarantees as ancestors. */
    public HierarchyResult getDescendants(String resourceIri, HierarchyOptions hierarchy, ExplorerOptions options) {
        return hierarchy(new Operation(options), resourceIri, true, hierarchy);
    }
    /** Returns descendants using default finite traversal budgets and union visibility. */
    public HierarchyResult getDescendants(String resourceIri) { return getDescendants(resourceIri, HierarchyOptions.defaults(), ExplorerOptions.defaults()); }

    /**
     * Explores asserted RDF edges. Predicate and neighboring asserted type filters
     * are optional exact IRIs. Graph membership requests emit distinct quads rather
     * than union triples. The type filter applies to the other endpoint, so literal
     * endpoints cannot match it. No recursive traversal or predicate symmetry is assumed.
     */
    public ExplorerPage<ConceptRelationship> getRelationships(String resourceIri, ConceptRelationship.Direction direction,
            Optional<String> predicateIri, Optional<String> neighborTypeIri, boolean includeGraphs,
            PageRequest page, ExplorerOptions options) {
        return relationships(new Operation(options), resourceIri, direction, predicateIri.map(List::of).orElse(List.of()),
                neighborTypeIri, includeGraphs, page);
    }
    /** Returns the first page of outgoing union statements, including literal values and anonymous references. */
    public ExplorerPage<ConceptRelationship> getRelationships(String resourceIri) {
        return getRelationships(resourceIri, ConceptRelationship.Direction.OUTGOING, Optional.empty(), Optional.empty(), false,
                PageRequest.defaults(), ExplorerOptions.defaults());
    }
    /** Returns incoming and outgoing explicitly asserted equivalence/identity edges without mixing predicates or taking closure. */
    public ExplorerPage<ConceptRelationship> getEquivalentConcepts(String resourceIri, PageRequest page, ExplorerOptions options) {
        return relationships(new Operation(options), resourceIri, ConceptRelationship.Direction.BOTH,
                List.of(OWL + "equivalentClass", OWL + "equivalentProperty", OWL + "sameAs"), Optional.empty(), false, page);
    }
    /** Returns explicit class/property disjointness and individual difference; this is not complete OWL disjointness detection. */
    public ExplorerPage<ConceptRelationship> getDisjointConcepts(String resourceIri, PageRequest page, ExplorerOptions options) {
        return relationships(new Operation(options), resourceIri, ConceptRelationship.Direction.BOTH,
                List.of(OWL + "disjointWith", OWL + "propertyDisjointWith", OWL + "differentFrom"), Optional.empty(), false, page);
    }

    /** Lists named subjects with direct asserted membership in the supplied class; no subclass inference is added. */
    public ExplorerPage<ConceptDescriptor> getIndividuals(String classIri, PageRequest page, ExplorerOptions options) {
        var op = new Operation(options);
        return conceptPage(op, "SELECT DISTINCT ?s { ?s a " + iri(classIri) + " FILTER(isIRI(?s)) } ORDER BY STR(?s)" + page(page), page);
    }
    /** Lists the first page of directly asserted named instances with union visibility. */
    public ExplorerPage<ConceptDescriptor> getIndividuals(String classIri) { return getIndividuals(classIri, PageRequest.defaults(), ExplorerOptions.defaults()); }

    /**
     * Discovers named properties with explicit domain declarations. When requested,
     * domains on bounded ancestors are included with distinct evidence. An incomplete
     * ancestor closure throws instead of presenting a falsely complete property list.
     * Restrictions and anonymous domains are not treated as direct domain declarations.
     */
    public ExplorerPage<PropertyMatch> getProperties(String classIri, boolean includeSuperclasses, HierarchyOptions hierarchy,
            PageRequest page, ExplorerOptions options) {
        iri(classIri);
        var op = new Operation(options);
        var domains = new ArrayList<String>();
        domains.add(classIri);
        if (includeSuperclasses) {
            var traversal = traverse(op, classIri, false, hierarchy);
            if (!traversal.complete()) { throw new ConceptExplorerException(Reason.TRAVERSAL_LIMIT, "Property discovery requires a complete bounded ancestor closure"); }
            domains.addAll(traversal.depths().keySet());
        }
        // A single VALUES join avoids one query per class; query-length limits remain enforced.
        var rows = op.select("SELECT DISTINCT ?property ?domain { VALUES ?domain { " + iris(domains) + " } ?property "
                + iri(RDFS + "domain") + " ?domain FILTER(isIRI(?property)) } ORDER BY STR(?property) STR(?domain)" + page(page));
        return paged(rows.stream().map(row -> new PropertyMatch(row.get("property").getURI(), row.get("domain").getURI(),
                row.get("domain").getURI().equals(classIri) ? PropertyMatch.Origin.DIRECT_DOMAIN : PropertyMatch.Origin.SUPERCLASS_DOMAIN)).toList(), page);
    }
    /** Lists properties with a directly declared domain equal to the class, using union visibility. */
    public ExplorerPage<PropertyMatch> getProperties(String classIri) {
        return getProperties(classIri, false, HierarchyOptions.defaults(), PageRequest.defaults(), ExplorerOptions.defaults());
    }

    /**
     * Describes a known property resource using asserted structural predicates.
     * Explicit declarations are optional: an IRI used as a predicate can still be
     * inspected. This method does not assert that an arbitrary known resource is a property.
     */
    public Optional<PropertyDescriptor> describeProperty(String propertyIri, ExplorerOptions options) {
        var op = new Operation(options);
        String term = iri(propertyIri);
        var known = op.select("SELECT ?s { VALUES ?s { " + term + " } FILTER EXISTS { { ?s ?p ?o } UNION { ?x ?s ?o } UNION { ?x ?p ?s } } }");
        if (known.isEmpty()) { return Optional.empty(); }
        var descriptor = describe(op, List.of(propertyIri)).getFirst();
        var rows = op.select("SELECT DISTINCT ?p ?v ?incoming { { " + term + " ?p ?v . BIND(false AS ?incoming) } UNION { ?v ?p "
                + term + " . BIND(true AS ?incoming) } VALUES ?p { " + iris(List.of(RDFS + "domain", RDFS + "range", RDFS + "subPropertyOf", OWL + "equivalentProperty", OWL + "inverseOf"))
                + " } } ORDER BY ?p " + termOrder("?v") + " ?incoming");
        var characteristics = Set.of("FunctionalProperty", "InverseFunctionalProperty", "TransitiveProperty", "SymmetricProperty", "AsymmetricProperty", "ReflexiveProperty", "IrreflexiveProperty");
        return Optional.of(new PropertyDescriptor(descriptor, propertyValues(rows, RDFS + "domain", false), propertyValues(rows, RDFS + "range", false),
                propertyValues(rows, RDFS + "subPropertyOf", false), propertyValues(rows, RDFS + "subPropertyOf", true),
                propertyValues(rows, OWL + "equivalentProperty", null), propertyValues(rows, OWL + "inverseOf", null),
                descriptor.types().stream().filter(n -> n.isURI() && characteristics.stream().anyMatch(c -> n.getURI().equals(OWL + c))).toList()));
    }
    /** Inspects a property with default union visibility and finite metadata budgets. */
    public Optional<PropertyDescriptor> describeProperty(String propertyIri) { return describeProperty(propertyIri, ExplorerOptions.defaults()); }

    /**
     * Returns family-level provenance with separate roles for declaration,
     * annotation, other subject statements and references. Scoped GRAPH queries
     * never consult unauthorized graph data, including annotation declarations.
     */
    public List<ConceptProvenance> getProvenance(String resourceIri, ExplorerOptions options) {
        var op = new Operation(options);
        String term = iri(resourceIri);
        String annotation = annotationTest("?p", true);
        var rows = op.select("SELECT DISTINCT ?g ?role { { GRAPH ?g { " + term + " ?p ?o } BIND(IF(?p = " + iri(TYPE)
                + ", \"TYPE_DECLARATION\", IF(" + annotation + ", \"ANNOTATION\", \"OTHER_SUBJECT_STATEMENT\")) AS ?role) } UNION { GRAPH ?g { { ?s ?p "
                + term + " } UNION { ?s " + term + " ?o } } BIND(\"REFERENCE\" AS ?role) } } ORDER BY STR(?g) ?role");
        var grouped = new TreeMap<String, Set<ConceptProvenance.Role>>();
        for (var row : rows) { grouped.computeIfAbsent(row.get("g").getURI(), _ -> EnumSet.noneOf(ConceptProvenance.Role.class))
                .add(ConceptProvenance.Role.valueOf(row.get("role").getLiteralLexicalForm())); }
        var descriptors = engine.graphs().stream().collect(Collectors.toMap(g -> g.graphIri(), g -> g));
        return grouped.entrySet().stream().map(e -> new ConceptProvenance(descriptors.get(e.getKey()), e.getValue())).toList();
    }
    /** Returns all authorized family-level occurrence roles with default union visibility. */
    public List<ConceptProvenance> getProvenance(String resourceIri) { return getProvenance(resourceIri, ExplorerOptions.defaults()); }

    /** Lists ontology headers and their existing document metadata with default union visibility. */
    public ExplorerPage<OntologyDescriptor> getOntologies() { return getOntologies(PageRequest.defaults(), ExplorerOptions.defaults()); }
    /**
     * Lists explicitly typed named ontology headers in IRI order. Imports and
     * versions are queried as RDF; index entries are attached only for matching
     * recorded ontology identities in a graph visible to this operation.
     */
    public ExplorerPage<OntologyDescriptor> getOntologies(PageRequest page, ExplorerOptions options) {
        var op = new Operation(options);
        var rows = op.select("SELECT DISTINCT ?s { ?s a " + iri(OWL + "Ontology") + " FILTER(isIRI(?s)) } ORDER BY STR(?s)" + page(page));
        boolean more = rows.size() > page.size();
        var ids = rows.stream().limit(page.size()).map(row -> row.get("s").getURI()).toList();
        if (ids.isEmpty()) { return new ExplorerPage<>(List.of(), page.offset(), false); }
        var concepts = describe(op, ids);
        var details = op.select("SELECT DISTINCT ?s ?p ?v { VALUES ?s { " + iris(ids) + " } VALUES ?p { "
                + iris(List.of(OWL + "versionIRI", OWL + "imports")) + " } ?s ?p ?v } ORDER BY ?s ?p " + termOrder("?v"));
        var result = new ArrayList<OntologyDescriptor>();
        for (var concept : concepts) {
            var matching = details.stream().filter(row -> row.get("s").getURI().equals(concept.iri())).toList();
            var documents = engine.documents().entries().values().stream().filter(entry -> concept.graphIris().contains(entry.graph().graphIri())
                    && entry.document().ontologyIris().contains(concept.iri())).toList();
            result.add(new OntologyDescriptor(concept, values(matching, OWL + "versionIRI"), values(matching, OWL + "imports"), documents));
        }
        op.check();
        return new ExplorerPage<>(result, page.offset(), more);
    }

    /** Uses a scalar score and MIN grouping, so multiple labels do not consume page positions. */
    private static String rank(String value, String needle) {
        return "IF(" + value + " = " + needle + ", 1, IF(STRSTARTS(" + value + ", " + needle + "), 2, 3))";
    }

    /** Builds classification filters from standard type assertions, never namespace heuristics. */
    private String selection(Set<ConceptType> types, boolean deprecated) {
        String result = "";
        if (!types.isEmpty()) {
            result = "FILTER(" + types.stream().sorted().map(type -> category(type, "?s")).collect(Collectors.joining(" || ")) + ") ";
        }
        if (!deprecated) {
            result += "FILTER NOT EXISTS { VALUES ?deprecatedPredicate { " + iris(vocabulary.predicates().get(AnnotationVocabulary.Role.DEPRECATED))
                    + " } ?s ?deprecatedPredicate ?deprecatedValue . FILTER(?deprecatedValue = true) } ";
        }
        return result;
    }

    private static String category(ConceptType type, String subject) {
        if (type == ConceptType.CLASS_MEMBER) { return member(subject); }
        String recognized = "EXISTS { " + subject + " a ?recognizedType . VALUES ?recognizedType { " + iris(TYPES.values()) + " } }";
        if (type == ConceptType.OTHER) { return "(!" + recognized + " && !" + member(subject) + ")"; }
        return "EXISTS { " + subject + " a " + iri(TYPES.get(type)) + " }";
    }

    /** Enriches only the selected page, in bounded batches rather than one query per concept. */
    private ExplorerPage<ConceptDescriptor> conceptPage(Operation op, String query, PageRequest page) {
        var rows = op.select(query);
        var ids = rows.stream().limit(page.size()).map(row -> row.get("s").getURI()).toList();
        return new ExplorerPage<>(describe(op, ids), page.offset(), rows.size() > page.size());
    }

    /** Fetches annotations without OPTIONAL cross products; graph membership is a separate bounded query. */
    private List<ConceptDescriptor> describe(Operation op, List<String> ids) {
        var result = new ArrayList<ConceptDescriptor>();
        for (int start = 0; start < ids.size(); start += BATCH) {
            var batch = ids.subList(start, Math.min(start + BATCH, ids.size()));
            var rows = op.select("SELECT ?s ?p ?v (" + member("?s") + " AS ?member) { VALUES ?s { " + iris(batch)
                    + " } OPTIONAL { ?s ?p ?v . FILTER(?p = " + iri(TYPE) + " || " + annotationTest("?p", false) + ") } } ORDER BY STR(?s) ?p " + termOrder("?v"));
            var membership = op.select("SELECT DISTINCT ?s ?g { VALUES ?s { " + iris(batch)
                    + " } GRAPH ?g { { ?s ?p ?o } UNION { ?x ?s ?o } UNION { ?x ?p ?s } } } ORDER BY STR(?s) STR(?g)");
            var data = new HashMap<String, Map<String, List<Node>>>();
            var members = new TreeSet<String>();
            for (var row : rows) {
                String subject = row.get("s").getURI();
                if (Boolean.TRUE.equals(row.get("member").getLiteralValue())) { members.add(subject); }
                if (row.containsKey("p")) { data.computeIfAbsent(subject, _ -> new TreeMap<>())
                        .computeIfAbsent(row.get("p").getURI(), _ -> new ArrayList<>()).add(row.get("v")); }
            }
            for (String id : batch) {
                var metadata = new TreeMap<>(data.getOrDefault(id, Map.of()));
                var types = metadata.remove(TYPE);
                if (types == null) { types = List.of(); }
                var categories = EnumSet.noneOf(ConceptType.class);
                for (var type : types) { if (type.isURI()) { TYPES.forEach((category, typeIri) -> { if (typeIri.equals(type.getURI())) { categories.add(category); } }); } }
                if (members.contains(id)) { categories.add(ConceptType.CLASS_MEMBER); }
                if (categories.isEmpty()) { categories.add(ConceptType.OTHER); }
                var roles = new EnumMap<AnnotationVocabulary.Role, List<Node>>(AnnotationVocabulary.Role.class);
                vocabulary.predicates().forEach((role, predicates) -> roles.put(role,
                        predicates.stream().flatMap(p -> metadata.getOrDefault(p, List.of()).stream()).distinct().toList()));
                var label = preferred(roles.get(AnnotationVocabulary.Role.LABEL), op.options.languages());
                String local = local(id);
                String display = label.map(Node::getLiteralLexicalForm).orElse(local.isEmpty() ? id : local);
                var graphs = membership.stream().filter(row -> row.get("s").getURI().equals(id)).map(row -> row.get("g").getURI()).toList();
                boolean deprecated = roles.get(AnnotationVocabulary.Role.DEPRECATED).stream().anyMatch(ConceptExplorer::booleanTrue);
                result.add(new ConceptDescriptor(id, local, display, label, roles, metadata, types, categories, deprecated, graphs));
            }
            op.check();
        }
        return List.copyOf(result);
    }

    /** Matches configured annotations or explicitly declared annotation properties within the query scope. */
    private String annotationTest(String predicate, boolean namedGraphs) {
        var configured = vocabulary.predicates().values().stream().flatMap(List::stream).distinct().sorted().toList();
        String in = configured.isEmpty() ? "false" : predicate + " IN (" + configured.stream().map(ExplorerTerms::iri).collect(Collectors.joining(",")) + ")";
        String declaration = predicate + " a " + iri(OWL + "AnnotationProperty");
        // Provenance classifies statements in named graphs even under normal DATASET default semantics.
        if (namedGraphs) { declaration = "GRAPH ?annotationGraph { " + declaration + " }"; }
        return "(" + in + " || EXISTS { " + declaration + " })";
    }

    /** Stable language preference precedes predicate order; all original values are retained. */
    private Optional<Node> preferred(List<Node> labels, List<String> languages) {
        var literals = labels.stream().filter(Node::isLiteral).toList();
        return literals.stream().min(Comparator.comparingInt((Node n) -> languageRank(n.getLiteralLanguage(), languages))
                .thenComparingInt(literals::indexOf).thenComparing(NodeFmtLib::strNT));
    }

    private int languageRank(String language, List<String> preferences) {
        String lang = language.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < preferences.size(); i++) {
            if (lang.equals(preferences.get(i))) { return i * 2; }
            if (lang.startsWith(preferences.get(i) + "-") || preferences.get(i).startsWith(lang + "-")) { return i * 2 + 1; }
        }
        int fallback = preferences.size() * 2;
        if (lang.equals(vocabulary.defaultLanguage()) || lang.startsWith(vocabulary.defaultLanguage() + "-")) { return fallback; }
        return lang.isEmpty() ? fallback + 1 : fallback + 2;
    }

    /** Return directly asserted outgoing named equivalent classes, without symmetry or inference. */
    public ExplorerPage<String> getEquivalentClasses(String resourceIri, PageRequest page, ExplorerOptions options) {
        return direct(resourceIri, "http://www.w3.org/2002/07/owl#equivalentClass", false, page, options);
    }

    private ExplorerPage<String> direct(String resourceIri, String predicate, boolean inverse, PageRequest page, ExplorerOptions options) {
        String term = iri(resourceIri);
        var op = new Operation(options);
        String edge = inverse ? "?v " + iri(predicate) + " " + term : term + " " + iri(predicate) + " ?v";
        var rows = op.select("SELECT DISTINCT ?v { " + edge + " FILTER(isIRI(?v) && ?v != " + term + ") } ORDER BY STR(?v)" + page(page));
        return paged(rows.stream().map(row -> row.get("v").getURI()).toList(), page);
    }

    private HierarchyResult hierarchy(Operation op, String root, boolean inverse, HierarchyOptions options) {
        var traversal = traverse(op, root, inverse, options);
        var ordered = traversal.depths().entrySet().stream().map(e -> new HierarchyResult.Entry(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(HierarchyResult.Entry::depth).thenComparing(HierarchyResult.Entry::iri)).toList();
        var selected = ordered.stream().skip(options.page().offset()).limit(options.page().size() + 1L).toList();
        op.check();
        return new HierarchyResult(paged(selected, options.page()), traversal.complete(), traversal.depths().size() + 1);
    }

    /** Internal BFS result retains only named identifiers and minimum distances, never RDF models. */
    record Traversal(Map<String, Integer> depths, boolean complete) { }

    /**
     * Visits a sorted frontier in bounded VALUES batches. One extra frontier probe
     * distinguishes exhausted closure from a depth stop; no path-length assumption
     * is made about SPARQL property paths. The origin stays in visited for cycles.
     */
    private Traversal traverse(Operation op, String root, boolean inverse, HierarchyOptions options) {
        return traverse(op, root, inverse, options, null, SUBCLASS, null);
    }

    boolean collectParents(Operation op, String root, boolean inverse, HierarchyOptions options, Map<String,String> parents) {
        return traverse(op, root, inverse, options, parents, SUBCLASS, null).complete();
    }

    Traversal traverse(Operation op, String root, boolean inverse, HierarchyOptions options, Map<String,String> parents, String predicate, String target) {
        iri(root);
        Objects.requireNonNull(options);
        var depths = new LinkedHashMap<String, Integer>();
        var visited = new LinkedHashSet<String>();
        visited.add(root);
        List<String> frontier = List.of(root);
        for (int depth = 1; !frontier.isEmpty(); depth++) {
            var next = new TreeSet<String>();
            for (int start = 0; start < frontier.size(); start += BATCH) {
                op.check();
                var batch = frontier.subList(start, Math.min(start + BATCH, frontier.size()));
                String edge = inverse ? "?v " + iri(predicate) + " ?from" : "?from " + iri(predicate) + " ?v";
                // Only witness requests need the actual predecessor. Sorting predecessors
                // resolves equal-length alternatives consistently across and within batches.
                String projection = parents == null ? "?v" : "?from ?v";
                String order = parents == null ? "STR(?v)" : "STR(?from) STR(?v)";
                var rows = op.select("SELECT DISTINCT " + projection + " { VALUES ?from { " + iris(batch) + " } "
                        + edge + " FILTER(isIRI(?v)) } ORDER BY " + order);
                for (var row : rows) {
                    String value = row.get("v").getURI();
                    if (visited.contains(value)) { continue; }
                    if (depth > options.maxDepth()) { return new Traversal(Map.copyOf(depths), false); }
                    if (visited.size() >= options.maxVisited() || depths.size() >= options.maxResults()) {
                        throw new ConceptExplorerException(Reason.TRAVERSAL_LIMIT, "Hierarchy resource budget exceeded");
                    }
                    visited.add(value);
                    depths.put(value, depth);
                    if (parents != null) parents.put(value, row.get("from").getURI());
                    if (value.equals(target)) return new Traversal(Map.copyOf(depths), true);
                    next.add(value);
                }
            }
            frontier = List.copyOf(next);
        }
        LOG.debug("Completed hierarchy traversal: {} named resources", visited.size());
        return new Traversal(Map.copyOf(depths), true);
    }

    /** Emits a union of incoming/outgoing patterns, with DISTINCT removing self-edge duplicates. */
    private ExplorerPage<ConceptRelationship> relationships(Operation op, String root, ConceptRelationship.Direction direction,
            List<String> predicates, Optional<String> neighborType, boolean graphs, PageRequest page) {
        Objects.requireNonNull(direction);
        String term = iri(root);
        String outgoing = "{ BIND(" + term + " AS ?s) ?s ?p ?o }";
        String incoming = "{ BIND(" + term + " AS ?o) ?s ?p ?o }";
        String pattern = switch (direction) {
            case OUTGOING -> outgoing;
            case INCOMING -> incoming;
            case BOTH -> "{ " + outgoing + " UNION " + incoming + " }";
        };
        if (!predicates.isEmpty()) { pattern += " VALUES ?p { " + iris(predicates) + " }"; }
        if (neighborType.isPresent()) { pattern += " BIND(IF(?s = " + term + ", ?o, ?s) AS ?neighbor) ?neighbor a " + iri(neighborType.get()); }
        if (graphs) { pattern = "GRAPH ?g { " + pattern + " }"; }
        var rows = op.select("SELECT DISTINCT ?s ?p ?o " + (graphs ? "?g " : "") + "{ " + pattern + " } ORDER BY ?s ?p " + termOrder("?o") + (graphs ? " ?g" : "") + page(page));
        return paged(rows.stream().map(row -> new ConceptRelationship(row.get("s"), row.get("p"), row.get("o"),
                row.get("s").isURI() && row.get("s").getURI().equals(root) ? ConceptRelationship.Direction.OUTGOING : ConceptRelationship.Direction.INCOMING,
                Optional.ofNullable(row.get("g")).map(Node::getURI))).toList(), page);
    }

    private static List<Node> propertyValues(List<Map<String, Node>> rows, String predicate, Boolean incoming) {
        return rows.stream().filter(row -> row.get("p").getURI().equals(predicate)
                && (incoming == null || incoming.equals(row.get("incoming").getLiteralValue()))).map(row -> row.get("v")).distinct().toList();
    }
    /** RDF values that compare equally still receive lexical/datatype tie breakers for stable pages. */
    private static String termOrder(String variable) {
        return variable + " STR(" + variable + ") LANG(" + variable + ") STR(DATATYPE(" + variable + "))";
    }
    private static List<Node> values(List<Map<String, Node>> rows, String predicate) {
        return rows.stream().filter(row -> row.get("p").getURI().equals(predicate)).map(row -> row.get("v")).distinct().toList();
    }
    /** Ill-typed RDF literals remain annotation data; they do not establish boolean deprecation. */
    private static boolean booleanTrue(Node node) {
        var datatype = org.apache.jena.datatypes.xsd.XSDDatatype.XSDboolean;
        return node.isLiteral() && datatype.getURI().equals(node.getLiteralDatatypeURI())
                && datatype.isValid(node.getLiteralLexicalForm()) && Boolean.TRUE.equals(node.getLiteralValue());
    }
    private static <T> ExplorerPage<T> paged(List<T> values, PageRequest page) {
        return new ExplorerPage<>(values.stream().limit(page.size()).toList(), page.offset(), values.size() > page.size());
    }

    /** Operation-local budget; never shared across concurrent callers or stored in returned values. */
    final class Operation {
        private final ExplorerOptions options;
        private final long started = clock.getAsLong();
        private int queries;
        private int rows;
        Operation(ExplorerOptions options) { this.options = Objects.requireNonNull(options); }
        int queryCount() { return queries; }
        int rowCount() { return rows; }
        /** Includes query parsing, lock waits, result consumption and local processing in the overall deadline. */
        long check() {
            long remaining = options.queryOptions().timeout().toNanos() - (clock.getAsLong() - started);
            if (remaining < 1_000_000) { throw new ConceptExplorerException(Reason.DEADLINE, "Exploration deadline exceeded"); }
            return remaining;
        }
        /** Preserves native failures and reduces every subsequent execution's remaining time and row budget. */
        List<Map<String, Node>> select(String query) {
            long remaining = check();
            if (queries >= options.maxQueries()) { throw new ConceptExplorerException(Reason.QUERY_LIMIT, "Exploration query budget exceeded"); }
            if (rows >= options.maxRows()) { throw new ConceptExplorerException(Reason.ROW_LIMIT, "Exploration row budget exhausted"); }
            queries++;
            var original = options.queryOptions();
            var limits = new QueryOptions(Duration.ofNanos(remaining), Math.min(original.maxSelectRows(), options.maxRows() - rows), original.maxRdfTriples(), original.maxQueryLength());
            try (var result = (SelectQueryResult) engine.execute(query, options.scope(), limits)) {
                rows += result.rows().size();
                check();
                return result.rows();
            }
        }
    }
}
