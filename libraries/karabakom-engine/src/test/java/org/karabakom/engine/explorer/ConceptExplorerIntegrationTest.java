// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.graph.KnowledgeGraphBuilder;
import org.karabakom.engine.graph.OntologySourceClassifier;
import org.karabakom.engine.ontology.OntologyLoader;
import org.karabakom.engine.ontology.OntologyResolver;
import org.karabakom.engine.ontology.OntologyResourceLoader;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.query.SparqlQueryEngine;

/**
 * Explores the complete unmodified real ontology closure through public APIs.
 * Official resource IRIs are verified against repository documents. A rejecting
 * proxy detects attempted JDK URL access and is restored even on failure. Informal
 * timings cover parsing, every internal query and detachment, excluding loading;
 * first calls are first per shape, not independent cold-JVM benchmarks. No timing
 * thresholds, forced GC, persistent caches or benchmark dependencies are used.
 */
class ConceptExplorerIntegrationTest {
    private static final String PEOPLE = "https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/";
    private static final String PERSON = PEOPLE + "Person";
    private static final String PARTY = "https://www.omg.org/spec/Commons/PartiesAndSituations/Party";
    private static final String COUNTRY = "https://www.omg.org/spec/LCC/Countries/CountryRepresentation/Country";
    private static final String ITALY = "https://www.omg.org/spec/LCC/Countries/ISO3166-1-CountryCodes/Italy";
    private static final String FINANCIAL = "https://spec.edmcouncil.org/fibo/ontology/FBC/FunctionalEntities/FinancialServicesEntities/FinancialInstitution";

    @Test void exploresRealKnowledgeOfflineAndReportsIndicativeMeasurements() throws Exception {
        var attempts = new AtomicInteger();
        var previous = ProxySelector.getDefault();
        ProxySelector.setDefault(new ProxySelector() {
            @Override public List<Proxy> select(URI uri) { attempts.incrementAndGet(); throw new AssertionError("Unexpected exploration network access: " + uri); }
            @Override public void connectFailed(URI uri, SocketAddress address, IOException failure) { throw new AssertionError("Unexpected connection", failure); }
        });
        try {
            var resources = getClass().getClassLoader();
            var loader = new OntologyLoader(new OntologyResolver(new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml")),
                    new OntologyResourceLoader(resources));
            OntologySourceClassifier classifier;
            try (var input = resources.getResourceAsStream("catalog/sources.json")) { classifier = OntologySourceClassifier.fromSources(input); }
            try (var graph = new KnowledgeGraphBuilder(loader, classifier).build("https://karabakom.org/karabakom/ontology/")) {
                var baseline = graph.statistics();
                assertEquals(195, baseline.documentCount());
                assertEquals(9, baseline.namedGraphCount());
                assertEquals(164101, baseline.quadCount());
                assertEquals(155134, baseline.unionTripleCount());
                assertEquals(0, baseline.unresolvedImportCount());
                var vocabulary = AnnotationVocabulary.defaults()
                        .with(AnnotationVocabulary.Role.ALTERNATIVE_LABEL, List.of("http://www.w3.org/2004/02/skos/core#altLabel",
                                "http://www.w3.org/2004/02/skos/core#hiddenLabel", "https://www.omg.org/spec/Commons/AnnotationVocabulary/synonym"))
                        .with(AnnotationVocabulary.Role.COMMENT, List.of("http://www.w3.org/2000/01/rdf-schema#comment",
                                "https://www.omg.org/spec/Commons/AnnotationVocabulary/explanatoryNote"));
                var query = new SparqlQueryEngine(graph);
                long start = System.nanoTime();
                var explorer = new ConceptExplorer(query, vocabulary);
                System.out.printf(Locale.ROOT, "EXPLORER INIT ms=%.3f%n", (System.nanoTime() - start) / 1e6);
                var options = ExplorerOptions.defaults();
                var label = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL), Set.of(ConceptType.OWL_CLASS), true, PageRequest.defaults());
                var definitions = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.DEFINITION), Set.of(), true, PageRequest.defaults());
                measure("lookup-person", () -> explorer.findConcept(PERSON));
                measure("exact-label", () -> explorer.search("person", label, options));
                measure("partial-label", () -> explorer.search("financ", label, options));
                measure("definition", () -> explorer.search("individual human being", definitions, options));
                measure("superclasses", () -> explorer.getSuperClasses(PERSON));
                measure("subclasses", () -> explorer.getSubClasses(PERSON));
                measure("ancestors", () -> explorer.getAncestors(FINANCIAL));
                measure("properties", () -> explorer.getProperties(PERSON));
                measure("individuals", () -> explorer.getIndividuals(COUNTRY));
                measure("relationships", () -> explorer.getRelationships(PERSON));
                measure("provenance", () -> explorer.getProvenance(PERSON));

                var person = explorer.findConcept(PERSON).orElseThrow();
                assertEquals("person", person.displayLabel());
                assertEquals("individual human being, with consciousness of self", person.values(AnnotationVocabulary.Role.DEFINITION).getFirst().getLiteralLexicalForm());
                assertTrue(person.classifications().contains(ConceptType.OWL_CLASS));
                assertEquals(List.of(PARTY), explorer.getSuperClasses(PERSON).items());
                assertEquals("party", explorer.findConcept(PARTY).orElseThrow().displayLabel());
                var children = explorer.getSubClasses(PERSON).items();
                assertEquals(List.of(
                        "https://spec.edmcouncil.org/fibo/ontology/BE/LegalEntities/LegalPersons/LegallyCompetentNaturalPerson",
                        PEOPLE + "Adult", PEOPLE + "LegalWorkingAgePerson", PEOPLE + "Minor",
                        "https://spec.edmcouncil.org/fibo/ontology/IND/EconomicIndicators/EconomicIndicators/InstitutionalPerson"), children);
                var financial = explorer.search("financial institution", label, options);
                assertEquals(FINANCIAL, financial.items().getFirst().iri());
                var hierarchy = explorer.getAncestors(FINANCIAL);
                assertTrue(hierarchy.completeClosure());
                assertTrue(hierarchy.page().items().stream().anyMatch(e -> e.depth() == 1 && e.iri().equals(
                        "https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/FinancialProductsAndServices/FinancialServiceProvider")));
                var property = explorer.describeProperty(PEOPLE + "hasCitizenship").orElseThrow();
                assertEquals(PERSON, property.domains().getFirst().getURI());
                assertEquals("https://www.omg.org/spec/Commons/Locations/Country", property.ranges().getFirst().getURI());
                assertTrue(explorer.describeProperty(PEOPLE + "hasFamilyName").orElseThrow().concept().classifications().contains(ConceptType.DATATYPE_PROPERTY));
                assertTrue(explorer.getProperties(PERSON).items().stream().anyMatch(p -> p.propertyIri().equals(PEOPLE + "hasCitizenship")));
                assertFalse(explorer.findConcept(PEOPLE + "hasPersonName").orElseThrow().values(AnnotationVocabulary.Role.COMMENT).isEmpty());

                var italy = explorer.findConcept(ITALY, options.withLanguages(List.of("it"))).orElseThrow();
                assertEquals("Italia (l')", italy.displayLabel());
                assertEquals("it", italy.preferredLabel().orElseThrow().getLiteralLanguage());
                assertEquals("the country of Italy", italy.values(AnnotationVocabulary.Role.DEFINITION).getFirst().getLiteralLexicalForm());
                assertTrue(italy.classifications().contains(ConceptType.NAMED_INDIVIDUAL));
                assertTrue(italy.classifications().contains(ConceptType.CLASS_MEMBER));
                var countries = explorer.getIndividuals(COUNTRY, new PageRequest(500, 0), options);
                assertFalse(countries.hasMore());
                assertTrue(countries.items().stream().anyMatch(c -> c.iri().equals(ITALY)));
                var cross = explorer.getRelationships(PERSON, ConceptRelationship.Direction.OUTGOING,
                        Optional.of("http://www.w3.org/2000/01/rdf-schema#subClassOf"), Optional.empty(), true, PageRequest.defaults(), options);
                assertTrue(cross.items().stream().anyMatch(r -> r.object().isURI() && r.object().getURI().equals(PARTY)));
                assertTrue(cross.items().stream().anyMatch(r -> r.object().isBlank()));

                var provenance = explorer.getProvenance(PERSON);
                assertTrue(provenance.stream().anyMatch(p -> p.graph().familyId().equals("fibo") && p.roles().contains(ConceptProvenance.Role.TYPE_DECLARATION)));
                var ontologies = explorer.getOntologies(new PageRequest(500, 0), options);
                assertEquals(195, ontologies.items().size());
                assertFalse(ontologies.hasMore());
                assertTrue(ontologies.items().stream().allMatch(o -> !o.documents().isEmpty()));
                var peopleOntology = ontologies.items().stream().filter(o -> o.concept().iri().equals(PEOPLE)).findFirst().orElseThrow();
                assertEquals("https://spec.edmcouncil.org/fibo/ontology/master/2026Q3/FND/AgentsAndPeople/People/", peopleOntology.versionIris().getFirst().getURI());
                assertFalse(peopleOntology.imports().isEmpty());
                assertEquals(1, peopleOntology.documents().size());

                String fiboGraph = query.graphs().stream().filter(g -> g.familyId().equals("fibo")).findFirst().orElseThrow().graphIri();
                var restricted = options.withScope(QueryScope.namedGraph(fiboGraph));
                // FIBO Parties.ttl explicitly redeclares Party as a class and adds restrictions.
                // Its OMG labels and definitions must still remain invisible in the FIBO-only view.
                var scopedParty = explorer.findConcept(PARTY, restricted).orElseThrow();
                assertTrue(scopedParty.values(AnnotationVocabulary.Role.LABEL).isEmpty());
                assertTrue(scopedParty.classifications().contains(ConceptType.OWL_CLASS));
                assertTrue(scopedParty.values(AnnotationVocabulary.Role.DEFINITION).isEmpty());
                // FIBO market and business-center individuals reference Italy, without declaring its LCC metadata.
                var referencedItaly = explorer.findConcept(ITALY, restricted).orElseThrow();
                assertTrue(referencedItaly.types().isEmpty());
                assertTrue(referencedItaly.metadata().isEmpty());
                assertEquals(Set.of(ConceptType.OTHER), referencedItaly.classifications());
                assertTrue(explorer.getProvenance(ITALY, restricted).stream().allMatch(p -> p.roles().equals(Set.of(ConceptProvenance.Role.REFERENCE))));
                assertEquals(List.of(fiboGraph), explorer.findConcept(PERSON, restricted).orElseThrow().graphIris());
                assertTrue(explorer.getProvenance(PARTY, restricted).stream().allMatch(p -> p.graph().graphIri().equals(fiboGraph)));
                assertTrue(explorer.getProvenance(PARTY, restricted).getFirst().roles().contains(ConceptProvenance.Role.TYPE_DECLARATION));
                assertEquals(156, explorer.getOntologies(new PageRequest(500, 0), restricted).items().size());

                measure("concurrent-16-lookups-4-threads", () -> concurrent(explorer));
                assertEquals(baseline, graph.statistics());
                assertEquals(155134, ((Number) ((org.karabakom.engine.query.SelectQueryResult)
                        query.execute("SELECT (COUNT(*) AS ?n) { ?s ?p ?o }")).rows().getFirst().get("n").getLiteralValue()).longValue());
                assertEquals(0, attempts.get());
                System.out.printf("EXPLORER RESULTS person=%s definition=%s parent=%s children=%s italy=%s countryIndividuals=%d financialAncestors=%s directProperties=%s provenance=%s ontologies=%d peopleImports=%d%n",
                        person.displayLabel(), person.values(AnnotationVocabulary.Role.DEFINITION), PARTY, children, italy.preferredLabel(), countries.items().size(),
                        hierarchy.page().items(), explorer.getProperties(PERSON).items(), provenance, ontologies.items().size(), peopleOntology.imports().size());
                System.out.printf("EXPLORER BASELINE documents=%d graphs=%d quads=%d union=%d unresolved=%d networkAttempts=%d%n",
                        baseline.documentCount(), baseline.namedGraphCount(), baseline.quadCount(), baseline.unionTripleCount(), baseline.unresolvedImportCount(), attempts.get());
            }
        } finally { ProxySelector.setDefault(previous); }
    }

    /** Includes pool startup and teardown; batch duration is not per-query latency. */
    private static List<ConceptDescriptor> concurrent(ConceptExplorer explorer) {
        try (var pool = Executors.newFixedThreadPool(4)) {
            var futures = java.util.stream.IntStream.range(0, 16).mapToObj(_ -> pool.submit(() -> explorer.findConcept(PERSON).orElseThrow())).toList();
            var result = new ArrayList<ConceptDescriptor>();
            for (var future : futures) { result.add(future.get(30, TimeUnit.SECONDS)); }
            return List.copyOf(result);
        } catch (Exception e) { throw new AssertionError("Concurrent exploration failed", e); }
    }

    /** First call, two warm-ups and seven samples; live heap observations are not retained-size or peak measurements. */
    private static void measure(String name, Supplier<?> operation) {
        var runtime = ManagementFactory.getRuntimeMXBean();
        long before = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        long start = System.nanoTime();
        Object firstResult = operation.get();
        long first = System.nanoTime() - start;
        for (int i = 0; i < 2; i++) { operation.get(); }
        var samples = new ArrayList<Long>();
        for (int i = 0; i < 7; i++) {
            start = System.nanoTime();
            assertNotNull(operation.get());
            samples.add(System.nanoTime() - start);
        }
        samples.sort(Long::compare);
        long after = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        int size = switch (firstResult) {
            case ExplorerPage<?> p -> p.items().size();
            case HierarchyResult h -> h.page().items().size();
            case List<?> values -> values.size();
            case Optional<?> value -> value.isPresent() ? 1 : 0;
            default -> 1;
        };
        System.out.printf(Locale.ROOT, "EXPLORER MEASURE name=%s firstMs=%.3f warmMedianMs=%.3f minMs=%.3f maxMs=%.3f resultSize=%d heapBefore=%d heapAfter=%d jvm=%s args=%s os=%s arch=%s cpus=%d maxHeap=%d%n",
                name, first / 1e6, samples.get(3) / 1e6, samples.getFirst() / 1e6, samples.getLast() / 1e6, size, before, after,
                runtime.getVmVersion(), runtime.getInputArguments(), System.getProperty("os.name"), System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory());
    }
}
