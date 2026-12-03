// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.jena.graph.Node;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.engine.exception.ConceptExplorerException;
import org.karabakom.engine.exception.SparqlQueryException;
import org.karabakom.engine.graph.ExplorerTestGraph;
import org.karabakom.engine.graph.KnowledgeGraph;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.query.SparqlQueryEngine;

/**
 * Deterministic high-level tests over small synthetic family graphs. Assertions
 * exercise semantic distinctions, scoped enrichment, stable pagination and shared
 * budgets rather than duplicating SPARQL templates. The deadline test injects a
 * monotonic clock, avoiding scheduler-dependent timeout races. Each test owns a
 * fresh snapshot and checks only detached immutable results after queries end.
 */
class ConceptExplorerTest {
    private static final ExplorerOptions DEFAULT = ExplorerOptions.defaults();
    private static final PageRequest PAGE = PageRequest.defaults();
    private KnowledgeGraph graph;
    private SparqlQueryEngine query;
    private ConceptExplorer explorer;

    @BeforeEach void create() { graph = ExplorerTestGraph.create(); query = new SparqlQueryEngine(graph); explorer = new ConceptExplorer(query); }
    @AfterEach void close() { graph.close(); }

    @Test void lexicalLanguageSelectionPrecedesPaginationAndNamedEquivalencesRemainAsserted() {
        var search = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL),
                Set.of(ConceptType.OWL_CLASS), true, new PageRequest(1, 0));
        assertEquals("urn:test:A", explorer.search("Persona", search, DEFAULT, Optional.of("it")).items().getFirst().iri());
        assertTrue(explorer.search("Persona", search, DEFAULT, Optional.of("de")).items().isEmpty());
        assertEquals(List.of("urn:test:Equivalent"), explorer.getEquivalentClasses("urn:test:A", PAGE, DEFAULT).items());
        assertTrue(explorer.getEquivalentClasses("urn:test:Equivalent", PAGE, DEFAULT).items().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"A,OWL_CLASS", "A,RDFS_CLASS", "rdfProperty,RDF_PROPERTY", "object,OBJECT_PROPERTY", "data,DATATYPE_PROPERTY",
            "custom,ANNOTATION_PROPERTY", "Individual,NAMED_INDIVIDUAL", "Individual,CLASS_MEMBER", "ImplicitIndividual,CLASS_MEMBER",
            "Ontology,ONTOLOGY", "Multiple,SKOS_CONCEPT", "Scheme,CONCEPT_SCHEME", "Datatype,DATATYPE", "Untyped,OTHER", "ExternalTypeIndividual,OTHER"})
    void classifiesOnlyAssertedStatements(String name, ConceptType type) {
        assertTrue(find(name).classifications().contains(type));
        var selected = explorer.listConcepts(Set.of(type), true, new PageRequest(500, 0), DEFAULT);
        assertTrue(selected.items().stream().anyMatch(c -> c.iri().equals("urn:test:" + name)));
    }

    @Test void preservesMultipleTypesAndDistinguishesImplicitIndividuals() {
        assertTrue(find("Multiple").classifications().containsAll(Set.of(ConceptType.OWL_CLASS, ConceptType.NAMED_INDIVIDUAL, ConceptType.SKOS_CONCEPT)));
        assertFalse(find("ImplicitIndividual").classifications().contains(ConceptType.NAMED_INDIVIDUAL));
        assertEquals(4, explorer.getTypes("urn:test:Individual", PAGE, DEFAULT).items().size());
    }

    @Test void distinguishesUnknownUntypedUnlabelledAndReferenceOnlyResources() {
        assertTrue(explorer.findConcept("urn:test:absent").isEmpty());
        assertEquals("NoLabel", find("NoLabel").displayLabel());
        assertTrue(find("NoLabel").preferredLabel().isEmpty());
        assertTrue(find("Untyped").types().isEmpty());
        assertTrue(find("UnknownReference").metadata().isEmpty());
        assertEquals(Set.of(ConceptType.OTHER), find("UnknownReference").classifications());
        assertEquals("urn:test:Trailing/", explorer.findConcept("urn:test:Trailing/").orElseThrow().displayLabel());
        assertTrue(explorer.findConcept("urn:test:Trailing").isEmpty());
        assertTrue(explorer.findConcept("urn:test:Fragment#").isPresent());
        assertTrue(explorer.findConcept("urn:test:Fragment").isEmpty());
    }

    @Test void preservesAnnotationsLexicalFormsDeprecationAndReplacement() {
        var concept = find("A");
        assertEquals("Person preferred", concept.displayLabel());
        assertEquals(4, concept.values(AnnotationVocabulary.Role.LABEL).size());
        assertEquals("An individual human", concept.values(AnnotationVocabulary.Role.DEFINITION).getFirst().getLiteralLexicalForm());
        assertEquals("007", concept.metadata().get("urn:test:number").getFirst().getLiteralLexicalForm());
        assertEquals("http://www.w3.org/2001/XMLSchema#integer", concept.metadata().get("urn:test:number").getFirst().getLiteralDatatypeURI());
        assertEquals("Custom annotation", concept.metadata().get("urn:test:custom").getFirst().getLiteralLexicalForm());
        assertEquals("urn:test:Ontology", concept.values(AnnotationVocabulary.Role.DEFINED_BY).getFirst().getURI());
        assertTrue(find("Deprecated").deprecated());
        assertEquals("urn:test:A", find("Deprecated").values(AnnotationVocabulary.Role.REPLACEMENT).getFirst().getURI());
        assertFalse(explorer.listConcepts(Set.of(), false, new PageRequest(500, 0), DEFAULT).items().stream().anyMatch(ConceptDescriptor::deprecated));
    }

    @Test void languagePreferenceFallbackAndVocabularyRemainPresentationChoices() {
        assertEquals("Persona", explorer.findConcept("urn:test:A", DEFAULT.withLanguages(List.of("it"))).orElseThrow().displayLabel());
        assertEquals("Human", explorer.findConcept("urn:test:A", DEFAULT.withLanguages(List.of("en-GB"))).orElseThrow().displayLabel());
        assertEquals("Person preferred", explorer.findConcept("urn:test:A", DEFAULT.withLanguages(List.of("de"))).orElseThrow().displayLabel());
        assertEquals("British", explorer.findConcept("urn:test:OnlyBritish", DEFAULT.withLanguages(List.of("en"))).orElseThrow().displayLabel());
        assertEquals("Neutral", find("Neutral").displayLabel());
        assertEquals("", find("Neutral").preferredLabel().orElseThrow().getLiteralLanguage());
        assertEquals("Français", find("French").displayLabel());
        var custom = new ConceptExplorer(query, AnnotationVocabulary.defaults().with(AnnotationVocabulary.Role.LABEL, List.of("urn:test:custom")));
        assertEquals("Custom annotation", custom.findConcept("urn:test:A").orElseThrow().displayLabel());
        assertTrue(custom.search("Custom annotation").items().stream().anyMatch(c -> c.iri().equals("urn:test:A")));
    }

    @ParameterizedTest
    @CsvSource({"urn:test:A,IRI", "A,LOCAL_NAME", "Person,LABEL", "pErSoN,LABEL", "erso,LABEL",
            "Human being,ALTERNATIVE_LABEL", "individual human,DEFINITION", "Description,DESCRIPTION", "Persona,LABEL", "Città 東京,LABEL"})
    void searchesConfiguredFieldsWithoutDroppingRdfSemantics(String text, ConceptSearchOptions.Field field) {
        var result = explorer.search(text, new ConceptSearchOptions(Set.of(field), Set.of(), true, PAGE), DEFAULT);
        assertFalse(result.items().isEmpty());
        assertTrue(result.items().stream().anyMatch(c -> c.iri().equals(field == ConceptSearchOptions.Field.LABEL && text.startsWith("Città") ? "urn:test:Unicode" : "urn:test:A")));
    }

    @Test void ranksLexicallyDeduplicatesAndPaginatesStably() {
        var result = explorer.search("needle");
        assertEquals(List.of("Rank1", "Rank2", "Rank3", "Rank4", "Rank5"), result.items().stream().map(ConceptDescriptor::localName).toList());
        assertEquals(1, explorer.search("urn:test:A").items().size());
        var first = explorer.search("needle", new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.values()), Set.of(), true, new PageRequest(2, 0)), DEFAULT);
        var next = explorer.search("needle", new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.values()), Set.of(), true, new PageRequest(2, 2)), DEFAULT);
        assertTrue(first.hasMore());
        assertEquals(List.of("Rank3", "Rank4"), next.items().stream().map(ConceptDescriptor::localName).toList());
        assertEquals(result.items().subList(0, 2), first.items());
        assertTrue(explorer.search("no such term").items().isEmpty());
        assertTrue(explorer.search("needle", new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL), Set.of(ConceptType.ONTOLOGY), true, PAGE), DEFAULT).items().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\" } UNION { ?s ?p ?o } #", "\\\" SERVICE <https://example.invalid> {}", "A \"quote\" and \\ slash", "'\\\n\t東京", "SELECT FROM file:///secret"})
    void treatsUserSearchStringsAsLiteralData(String text) {
        var result = explorer.search(text);
        if (text.startsWith("A \"quote\"")) { assertEquals("urn:test:Unicode", result.items().getFirst().iri()); }
        else { assertTrue(result.items().isEmpty()); }
        assertEquals("Person preferred", find("A").displayLabel());
    }

    @Test void restrictedScopeAppliesToLookupSearchEnrichmentHierarchyAndProvenance() {
        var scoped = DEFAULT.withScope(QueryScope.namedGraph("urn:test:graph:a"));
        assertTrue(explorer.findConcept("urn:test:Secret", scoped).isEmpty());
        assertTrue(explorer.search("Secret", ConceptSearchOptions.defaults(), scoped).items().isEmpty());
        assertEquals(List.of("urn:test:graph:a"), explorer.findConcept("urn:test:A", scoped).orElseThrow().graphIris());
        assertFalse(explorer.getAncestors("urn:test:A", HierarchyOptions.defaults(), scoped).page().items().stream().anyMatch(e -> e.iri().equals("urn:test:RemoteParent")));
        assertEquals(1, explorer.getProvenance("urn:test:A", scoped).size());
        assertEquals(1, explorer.getOntologies(PAGE, scoped).items().size());
        assertTrue(explorer.findConcept("urn:test:A", DEFAULT.withScope(QueryScope.dataset())).isEmpty());
        assertEquals(2, explorer.getProvenance("urn:test:A", DEFAULT.withScope(QueryScope.dataset())).size());
    }

    @Test void traversesShortestDepthsCyclesSelfEdgesAndAnonymousExpressions() {
        assertEquals(List.of("urn:test:B", "urn:test:C"), explorer.getSuperClasses("urn:test:A").items());
        assertEquals(List.of("urn:test:D", "urn:test:Leaf"), explorer.getSubClasses("urn:test:A").items());
        var hierarchy = explorer.getAncestors("urn:test:A", HierarchyOptions.defaults(), DEFAULT);
        assertTrue(hierarchy.completeClosure());
        assertEquals(List.of(new HierarchyResult.Entry("urn:test:B", 1), new HierarchyResult.Entry("urn:test:C", 1),
                new HierarchyResult.Entry("urn:test:D", 2), new HierarchyResult.Entry("urn:test:RemoteParent", 3)), hierarchy.page().items());
        assertEquals(5, hierarchy.visitedCount());
        var descendants = explorer.getDescendants("urn:test:D", HierarchyOptions.defaults(), DEFAULT);
        assertTrue(descendants.completeClosure());
        assertEquals(3, descendants.page().items().stream().filter(e -> e.iri().equals("urn:test:Leaf")).findFirst().orElseThrow().depth());
        assertTrue(explorer.getAncestors("urn:test:NoLabel", HierarchyOptions.defaults(), DEFAULT).completeClosure());
    }

    @Test void distinguishesDepthStopPaginationAndTraversalBudgetFailure() {
        var shallow = explorer.getAncestors("urn:test:A", new HierarchyOptions(1, 100, 100, new PageRequest(1, 0)), DEFAULT);
        assertFalse(shallow.completeClosure());
        assertTrue(shallow.page().hasMore());
        assertEquals("urn:test:B", shallow.page().items().getFirst().iri());
        for (var bounds : List.of(new HierarchyOptions(10, 2, 100, PAGE), new HierarchyOptions(10, 100, 1, PAGE))) {
            assertEquals(ConceptExplorerException.Reason.TRAVERSAL_LIMIT, assertThrows(ConceptExplorerException.class,
                    () -> explorer.getAncestors("urn:test:A", bounds, DEFAULT)).reason());
        }
        assertThrows(ConceptExplorerException.class, () -> explorer.getProperties("urn:test:A", true, new HierarchyOptions(1, 100, 100, PAGE), PAGE, DEFAULT));
        assertEquals("Person preferred", find("A").displayLabel());
    }

    @Test void describesPropertyAssertionsWithoutFlatteningAnonymousOrMultipleDomains() {
        var property = explorer.describeProperty("urn:test:object", DEFAULT).orElseThrow();
        assertEquals(Set.of("urn:test:A", "urn:test:B"), property.domains().stream().map(Node::getURI).collect(java.util.stream.Collectors.toSet()));
        assertTrue(property.ranges().stream().anyMatch(Node::isBlank));
        assertEquals(List.of("urn:test:super"), property.superProperties().stream().map(Node::getURI).toList());
        assertEquals(List.of("urn:test:sub"), property.subProperties().stream().map(Node::getURI).toList());
        assertEquals(2, property.inverseProperties().size());
        assertEquals("urn:test:equivalent", property.equivalentProperties().getFirst().getURI());
        assertEquals(7, property.characteristics().size());
        assertTrue(explorer.describeProperty("urn:test:anonymousDomain", DEFAULT).orElseThrow().domains().getFirst().isBlank());
        assertTrue(explorer.describeProperty("urn:test:absent", DEFAULT).isEmpty());
    }

    @Test void distinguishesDirectAndAncestorDomainsWithoutTreatingRestrictionsAsDomains() {
        var direct = explorer.getProperties("urn:test:A", false, HierarchyOptions.defaults(), PAGE, DEFAULT).items();
        assertEquals(List.of(new PropertyMatch("urn:test:object", "urn:test:A", PropertyMatch.Origin.DIRECT_DOMAIN)), direct);
        var expanded = explorer.getProperties("urn:test:A", true, HierarchyOptions.defaults(), PAGE, DEFAULT).items();
        assertEquals(3, expanded.size());
        assertTrue(expanded.contains(new PropertyMatch("urn:test:data", "urn:test:B", PropertyMatch.Origin.SUPERCLASS_DOMAIN)));
        assertFalse(expanded.stream().anyMatch(p -> p.propertyIri().equals("urn:test:anonymousDomain")));
        var generic = explorer.getRelationships("urn:test:A", ConceptRelationship.Direction.OUTGOING,
                Optional.of("http://www.w3.org/2000/01/rdf-schema#subClassOf"), Optional.empty(), false, PAGE, DEFAULT);
        assertTrue(generic.items().stream().anyMatch(r -> r.object().isBlank()));
    }

    @Test void preservesRelationshipDirectionTermsPredicateFiltersAndGraphMembership() {
        var labels = explorer.getRelationships("urn:test:A", ConceptRelationship.Direction.OUTGOING,
                Optional.of("http://www.w3.org/2000/01/rdf-schema#label"), Optional.empty(), false, PAGE, DEFAULT);
        assertEquals(3, labels.items().size());
        assertTrue(labels.items().stream().allMatch(r -> r.object().isLiteral() && r.direction() == ConceptRelationship.Direction.OUTGOING));
        var quads = explorer.getRelationships("urn:test:A", ConceptRelationship.Direction.OUTGOING,
                Optional.of("http://www.w3.org/2000/01/rdf-schema#label"), Optional.empty(), true, PAGE, DEFAULT);
        assertEquals(4, quads.items().size());
        assertTrue(quads.items().stream().allMatch(r -> r.graphIri().isPresent()));
        var incoming = explorer.getRelationships("urn:test:A", ConceptRelationship.Direction.INCOMING, Optional.of("urn:test:object"),
                Optional.of("urn:test:B"), false, PAGE, DEFAULT);
        assertEquals("urn:test:Individual", incoming.items().getFirst().subject().getURI());
        assertEquals(ConceptRelationship.Direction.INCOMING, incoming.items().getFirst().direction());
        assertTrue(explorer.getRelationships("urn:test:A", ConceptRelationship.Direction.BOTH, Optional.empty(), Optional.empty(), false, new PageRequest(1, 0), DEFAULT).hasMore());
        assertEquals(2, explorer.getEquivalentConcepts("urn:test:A", PAGE, DEFAULT).items().size());
        assertEquals(1, explorer.getDisjointConcepts("urn:test:A", PAGE, DEFAULT).items().size());
        assertEquals("http://www.w3.org/2002/07/owl#sameAs", explorer.getEquivalentConcepts("urn:test:Individual", PAGE, DEFAULT).items().getFirst().predicate().getURI());
        assertEquals("http://www.w3.org/2002/07/owl#propertyDisjointWith", explorer.getDisjointConcepts("urn:test:object", PAGE, DEFAULT).items().getFirst().predicate().getURI());
    }

    @Test void individualsUseOnlyAssertedMembershipAndStablePaging() {
        var people = explorer.getIndividuals("urn:test:A", PAGE, DEFAULT);
        assertEquals(List.of("urn:test:ImplicitIndividual", "urn:test:Individual"), people.items().stream().map(ConceptDescriptor::iri).toList());
        assertTrue(explorer.getIndividuals("urn:test:A", new PageRequest(1, 0), DEFAULT).hasMore());
        assertTrue(explorer.getIndividuals("urn:test:D", PAGE, DEFAULT).items().isEmpty());
    }

    @Test void separatesProvenanceRolesAndPreservesOntologyHeaders() {
        var provenance = explorer.getProvenance("urn:test:A", DEFAULT);
        assertEquals(2, provenance.size());
        assertTrue(provenance.getFirst().roles().containsAll(Set.of(ConceptProvenance.Role.TYPE_DECLARATION, ConceptProvenance.Role.ANNOTATION,
                ConceptProvenance.Role.OTHER_SUBJECT_STATEMENT, ConceptProvenance.Role.REFERENCE)));
        assertEquals(Set.of(ConceptProvenance.Role.REFERENCE), explorer.getProvenance("urn:test:UnknownReference", DEFAULT).getFirst().roles());
        assertTrue(explorer.getProvenance("urn:test:absent", DEFAULT).isEmpty());
        var ontology = explorer.getOntologies().items().stream().filter(o -> o.concept().iri().equals("urn:test:Ontology")).findFirst().orElseThrow();
        assertEquals("urn:test:OntologyV1", ontology.versionIris().getFirst().getURI());
        assertEquals("urn:test:Imported", ontology.imports().getFirst().getURI());
        assertTrue(ontology.documents().isEmpty());
    }

    @Test void resultsAreDetachedImmutableAndCallerOwnedGraphIsNotClosed() {
        var descriptor = find("A");
        var page = explorer.search("Person");
        assertThrows(UnsupportedOperationException.class, () -> descriptor.types().clear());
        assertThrows(UnsupportedOperationException.class, () -> descriptor.metadata().clear());
        assertThrows(UnsupportedOperationException.class, () -> descriptor.metadata().get("urn:test:custom").clear());
        assertThrows(UnsupportedOperationException.class, () -> descriptor.annotations().clear());
        assertThrows(UnsupportedOperationException.class, () -> descriptor.classifications().clear());
        assertThrows(UnsupportedOperationException.class, () -> page.items().clear());
        assertTrue(((org.karabakom.engine.query.AskQueryResult) query.execute("ASK { ?s ?p ?o }")).answer());
        graph.close();
        assertEquals("Person preferred", descriptor.displayLabel());
        assertFalse(page.items().isEmpty());
        assertThrows(IllegalStateException.class, () -> explorer.findConcept("urn:test:A"));
    }

    @Test void supportsConcurrentOperationsAndIndependentSnapshots() throws Exception {
        try (var pool = Executors.newFixedThreadPool(4); var other = ExplorerTestGraph.create()) {
            var tasks = java.util.stream.IntStream.range(0, 16).mapToObj(_ -> pool.submit(() -> explorer.findConcept("urn:test:A").orElseThrow())).toList();
            for (var task : tasks) { assertEquals("Person preferred", task.get(10, TimeUnit.SECONDS).displayLabel()); }
            other.close();
            assertEquals("Person preferred", find("A").displayLabel());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"relative", "", "urn:test:a> . ?s ?p ?o", "https://bad example.org", "urn:test:a\\u003E"})
    void rejectsInvalidIris(String iri) { assertThrows(IllegalArgumentException.class, () -> explorer.findConcept(iri)); }

    @Test void rejectsInvalidOptionsAndPreservesNativeQueryFailures() {
        assertThrows(IllegalArgumentException.class, () -> explorer.findConcept(null));
        assertThrows(IllegalArgumentException.class, () -> explorer.search(" "));
        assertThrows(IllegalArgumentException.class, () -> explorer.search("a".repeat(1025)));
        assertThrows(IllegalArgumentException.class, () -> new PageRequest(501, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageRequest(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new PageRequest(1, -1));
        assertThrows(IllegalArgumentException.class, () -> new HierarchyOptions(51, 1, 1, PAGE));
        assertThrows(IllegalArgumentException.class, () -> new HierarchyOptions(1, 0, 1, PAGE));
        assertThrows(IllegalArgumentException.class, () -> DEFAULT.withLanguages(List.of("bad_tag")));
        assertThrows(IllegalArgumentException.class, () -> new ConceptSearchOptions(Set.of(), Set.of(), true, PAGE));
        assertThrows(IllegalArgumentException.class, () -> new AnnotationVocabulary(Map.of(AnnotationVocabulary.Role.LABEL, List.of("relative")), "en"));
        assertEquals(SparqlQueryException.Reason.SCOPE, assertThrows(SparqlQueryException.class,
                () -> explorer.findConcept("urn:test:A", DEFAULT.withScope(QueryScope.namedGraph("urn:test:missing")))).reason());
        var limits = new QueryOptions(Duration.ofSeconds(30), 1, 100, 65536);
        assertEquals(SparqlQueryException.Reason.LIMIT, assertThrows(SparqlQueryException.class,
                () -> explorer.findConcept("urn:test:A", new ExplorerOptions(DEFAULT.scope(), DEFAULT.languages(), limits, 100, 1000))).reason());
        assertTrue(explorer.findConcept("urn:test:A").isPresent());
    }

    @Test void sharesQueryRowAndDeadlineBudgetsAcrossAllInternalQueries() {
        var oneQuery = new ExplorerOptions(DEFAULT.scope(), DEFAULT.languages(), DEFAULT.queryOptions(), 1, 1000);
        assertEquals(ConceptExplorerException.Reason.QUERY_LIMIT, assertThrows(ConceptExplorerException.class,
                () -> explorer.findConcept("urn:test:A", oneQuery)).reason());
        var oneRow = new ExplorerOptions(DEFAULT.scope(), DEFAULT.languages(), DEFAULT.queryOptions(), 100, 1);
        assertEquals(ConceptExplorerException.Reason.ROW_LIMIT, assertThrows(ConceptExplorerException.class,
                () -> explorer.findConcept("urn:test:A", oneRow)).reason());
        var ticks = new AtomicInteger();
        var deadline = new ConceptExplorer(query, AnnotationVocabulary.defaults(), () -> ticks.getAndIncrement() < 3 ? 0L : Duration.ofSeconds(31).toNanos());
        assertEquals(ConceptExplorerException.Reason.DEADLINE, assertThrows(ConceptExplorerException.class,
                () -> deadline.getAncestors("urn:test:A", HierarchyOptions.defaults(), DEFAULT)).reason());
        assertTrue(explorer.findConcept("urn:test:A").isPresent());
    }

    @Test void batchesWideFrontiersAndMetadataWithoutQueryPerResource() {
        var options = new ExplorerOptions(DEFAULT.scope(), DEFAULT.languages(), DEFAULT.queryOptions(), 5, 10000);
        var descendants = explorer.getDescendants("urn:test:WideRoot", new HierarchyOptions(10, 200, 200, new PageRequest(500, 0)), options);
        assertEquals(120, descendants.page().items().size());
        assertTrue(descendants.completeClosure());
        assertTrue(descendants.page().items().stream().allMatch(e -> e.depth() == 1));
        // Selection plus two metadata/membership batches fit five queries for 120 resources.
        var result = explorer.search("Wide child", new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL), Set.of(), true, new PageRequest(500, 0)), options);
        assertEquals(120, result.items().size());
        assertFalse(result.hasMore());
    }

    @Test void selectedScopesAndCrossGraphAnnotationDeclarationsRemainIsolated() {
        var selected = DEFAULT.withScope(QueryScope.selectedGraphs(List.of("urn:test:graph:a", "urn:test:graph:b")));
        assertEquals(find("A"), explorer.findConcept("urn:test:A", selected).orElseThrow());
        assertEquals(Set.of(ConceptProvenance.Role.ANNOTATION), explorer.getProvenance("urn:test:AnnotationTarget", selected).getFirst().roles());
        assertEquals(Set.of(ConceptProvenance.Role.ANNOTATION), explorer.getProvenance("urn:test:AnnotationTarget",
                DEFAULT.withScope(QueryScope.dataset())).getFirst().roles());
        var b = DEFAULT.withScope(QueryScope.namedGraph("urn:test:graph:b"));
        assertEquals(Set.of(ConceptProvenance.Role.OTHER_SUBJECT_STATEMENT), explorer.getProvenance("urn:test:AnnotationTarget", b).getFirst().roles());
        assertTrue(explorer.findConcept("urn:test:AnnotationTarget", b).orElseThrow().metadata().isEmpty());
    }

    @Test void preservesLexicalLiteralDistinctionsAndStableRelationshipPagination() {
        var all = explorer.getRelationships("urn:test:Lexical").items();
        assertEquals(4, all.size());
        assertTrue(all.stream().anyMatch(r -> r.object().getLiteralLexicalForm().equals("01")));
        for (int i = 0; i < all.size(); i++) {
            var row = explorer.getRelationships("urn:test:Lexical", ConceptRelationship.Direction.OUTGOING,
                    Optional.empty(), Optional.empty(), false, new PageRequest(1, i), DEFAULT);
            assertEquals(all.get(i), row.items().getFirst());
            assertEquals(i < 3, row.hasMore());
        }
        assertEquals("Unicode IRI", explorer.findConcept("https://example.org/Città").orElseThrow().displayLabel());
    }

    @Test void deepHierarchiesStopAtExplicitDepthAndSeparatePageContinuation() {
        var hierarchy = explorer.getAncestors("urn:test:Deep0", new HierarchyOptions(50, 100, 100, new PageRequest(500, 0)), DEFAULT);
        assertFalse(hierarchy.completeClosure());
        assertFalse(hierarchy.page().hasMore());
        assertEquals(50, hierarchy.page().items().size());
        assertEquals(new HierarchyResult.Entry("urn:test:Deep50", 50), hierarchy.page().items().getLast());
    }

    @Test void generatedQueriesRespectTheCallerInputLengthBudget() {
        var tiny = new QueryOptions(Duration.ofSeconds(30), 10000, 10000, 1);
        assertEquals(SparqlQueryException.Reason.LIMIT, assertThrows(SparqlQueryException.class,
                () -> explorer.findConcept("urn:test:A", new ExplorerOptions(DEFAULT.scope(), DEFAULT.languages(), tiny, 100, 1000))).reason());
        assertTrue(explorer.findConcept("urn:test:A").isPresent());
    }

    @Test void deprecationAndSearchFiltersApplyBeforeDeduplicationAndPagination() {
        var search = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL), Set.of(ConceptType.OWL_CLASS), false, new PageRequest(1, 0));
        var result = explorer.search("Person", search, DEFAULT);
        assertEquals("urn:test:A", result.items().getFirst().iri());
        assertFalse(result.hasMore());
        var defaults = ConceptSearchOptions.defaults();
        assertThrows(UnsupportedOperationException.class, () -> defaults.fields().clear());
        assertThrows(UnsupportedOperationException.class, () -> AnnotationVocabulary.defaults().predicates().get(AnnotationVocabulary.Role.LABEL).clear());
    }

    @Test void retainsIllTypedAnnotationsWithoutInventingBooleanDeprecation() {
        var concept = find("IllTyped");
        assertFalse(concept.deprecated());
        assertEquals("not-a-boolean", concept.values(AnnotationVocabulary.Role.DEPRECATED).getFirst().getLiteralLexicalForm());
        assertEquals("http://www.w3.org/2001/XMLSchema#boolean", concept.values(AnnotationVocabulary.Role.DEPRECATED).getFirst().getLiteralDatatypeURI());
    }

    private ConceptDescriptor find(String local) { return explorer.findConcept("urn:test:" + local).orElseThrow(); }
}
