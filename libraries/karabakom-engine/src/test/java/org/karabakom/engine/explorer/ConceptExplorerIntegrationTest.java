// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.apache.jena.graph.Node;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.GraphRole;
import org.karabakom.engine.query.SelectQueryResult;
import org.karabakom.engine.query.QueryOptions;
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

    @Test void validatesConceptArgumentsBeforeGraphSelection() {
        for (String module : java.util.Arrays.asList(null, "urn:test:uninstalled",
                "urn:karabakom:graph:ontology:karabakom-asset")) {
            for (String tag : java.util.List.of("bad_tag", "en-0-abc")) {
                assertThrows(IllegalArgumentException.class, () -> new OntologyLookup.Request(
                        OntologyLookup.Mode.LABEL, "term", module, null, tag, 1, 0));
            }
            assertThrows(IllegalArgumentException.class, () -> new OntologyLookup.Request(
                    OntologyLookup.Mode.EXACT, "relative", module, null, null, 1, 0));
        }
    }

    @Test void explorationSelectsOnlyInstalledOntologyGraphsEvenOnAComposedEngine() {
        var model = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        var hidden = model.createResource("urn:test:enterprise").addProperty(org.apache.jena.vocabulary.RDFS.label, "privato");
        String asset = "https://karabakom.org/karabakom/ontology/asset/SoftwareSystem";
        hidden.addProperty(org.apache.jena.vocabulary.RDFS.subClassOf, model.createResource(asset));
        var descriptor = new org.karabakom.engine.graph.GraphDescriptor("enterprise", "urn:test:assertions",
                Optional.empty(), GraphRole.ASSERTIONS, Optional.empty());
        try (var ontology = org.karabakom.engine.SemanticEngine.open(); var composed = ontology.withAssertions(Map.of(descriptor, model))) {
            for (String module : java.util.Arrays.asList(null, descriptor.graphIri(), "urn:test:uninstalled")) {
                var request = new OntologyLookup.Request(OntologyLookup.Mode.EXACT, hidden.getURI(), module, null, null, 2, 0);
                assertTrue(OntologyLookup.read(composed, "fixture", request, Duration.ofSeconds(5)).concepts().isEmpty());
            }
            var subclasses = new OntologyLookup.Request(OntologyLookup.Mode.SUBCLASSES, asset, null, null, null, 32, 0);
            assertFalse(OntologyLookup.read(composed, "fixture", subclasses, Duration.ofSeconds(5)).related().contains(hidden.getURI()));
            var request = new OntologyLookup.Request(OntologyLookup.Mode.SUPERCLASSES, asset,
                    "urn:karabakom:graph:ontology:karabakom-asset", null, null, 2, 0);
            assertEquals(List.of("https://karabakom.org/karabakom/ontology/asset/DigitalAsset"),
                    OntologyLookup.read(composed, "fixture", request, Duration.ofSeconds(5)).related());
        } finally { model.close(); }
    }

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
                assertEquals(202, baseline.documentCount());
                assertEquals(16, baseline.namedGraphCount());
                assertEquals(164961, baseline.quadCount());
                assertEquals(155994, baseline.unionTripleCount());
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
                verifySemanticExploration(query, explorer);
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
                assertEquals(202, ontologies.items().size());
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
                assertEquals(155994, ((Number) ((org.karabakom.engine.query.SelectQueryResult)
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

    /** Exercises role selection and records comparable workloads inside the guarded bootstrap. */
    private static void verifySemanticExploration(SparqlQueryEngine engine, ConceptExplorer explorer) {
        String vocab = "https://example.org/independent-banking/vocab/";
        String domain = vocab + "ServiceDomain";
        String ids = "https://example.org/independent-banking/id/service-domain/";
        String records = "https://example.org/independent-banking/snapshot/14.0.0/available-1/";
        String base = "urn:bian:available-1:";
        String prefix = "PREFIX b: <" + vocab + "> ";
        var ontology = ExplorerOptions.defaults();
        var scope = QueryScope.semanticUnion();
        var semantic = ontology.withScope(scope);
        var page = PageRequest.defaults();
        var names = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LOCAL_NAME), Set.of(), true, page);
        var ontologyHits = measure("bian-search-ontology", () -> explorer.search("ServiceDomain", names, ontology));
        var semanticHits = measure("bian-search-semantic", () -> explorer.search("ServiceDomain", names, semantic));
        for (var hits : List.of(ontologyHits, semanticHits)) {
            assertEquals(1, hits.items().stream().filter(c -> c.iri().equals(domain)).count());
        }
        var headers = explorer.getOntologies(new PageRequest(500, 0), semantic).items();
        assertEquals(202, headers.size());
        assertTrue(headers.stream().flatMap(header -> header.documents().stream())
                .allMatch(entry -> entry.graph().role() == GraphRole.ONTOLOGY));
        assertFalse(explorer.listConcepts(Set.of(ConceptType.OWL_CLASS), true, page, semantic).items().isEmpty());
        var definition = explorer.findConcept(domain).orElseThrow();
        assertTrue(definition.preferredLabel().isEmpty());
        assertTrue(definition.values(AnnotationVocabulary.Role.DEFINITION).isEmpty());
        assertTrue(definition.classifications().contains(ConceptType.OWL_CLASS));
        assertEquals("Elemental banking responsibility that can offer business services.",
                definition.values(AnnotationVocabulary.Role.COMMENT).getFirst().getLiteralLexicalForm());
        assertTrue(explorer.getSuperClasses(domain, page, semantic).items().contains(vocab + "ArchitecturalElement"));
        assertTrue(explorer.getProperties(domain, false, HierarchyOptions.defaults(), page, semantic)
                .items().stream().anyMatch(property -> property.propertyIri().equals(vocab + "definesRecord")));
        assertTrue(explorer.getIndividuals(domain).items().isEmpty());
        assertTrue(explorer.findConcept(ids + "sd-001").isEmpty());
        var legal = measure("bian-lookup", () -> explorer.findConcept(ids + "sd-001", semantic)).orElseThrow();
        assertTrue(legal.classifications().contains(ConceptType.CLASS_MEMBER));
        assertFalse(legal.classifications().contains(ConceptType.OWL_CLASS));
        var members = measure("bian-individuals", () -> explorer.getIndividuals(domain, page, semantic)).items();
        assertEquals(17, members.size());
        assertEquals(members.subList(5, 10), explorer.getIndividuals(domain, new PageRequest(5, 5), semantic).items());
        assertTrue(explorer.search("sd-001", names, semantic).items().stream().anyMatch(c -> c.iri().equals(legal.iri())));
        assertEquals(List.of(base + "assertions"), explorer.getProvenance(legal.iri(), semantic).stream()
                .map(source -> source.graph().graphIri()).toList());
        assertTrue(explorer.getTypes(legal.iri(), page, semantic).items().stream().anyMatch(type -> domain.equals(type.getURI())));
        var edges = measure("bian-relationships", () -> explorer.getRelationships(ids + "sd-003",
                ConceptRelationship.Direction.OUTGOING, Optional.of(vocab + "definesRecord"), Optional.of(vocab + "ControlRecord"),
                true, page, semantic));
        assertEquals(records + "sd-003/design/cr-001", edges.items().getFirst().object().getURI());
        var domains = measure("bian-cross-graph", () -> rows(engine, scope, prefix
                + "SELECT ?s ?name { b:ServiceDomain a <http://www.w3.org/2002/07/owl#Class> . "
                + "?s a b:ServiceDomain . ?record b:describesDomain ?s ; b:displayName ?name } ORDER BY ?s"));
        assertEquals(17, domains.size());
        assertEquals(List.of("Legal Advisory", "Interactive Help", "Servicing Activity Analysis"),
                domains.stream().limit(3).map(row -> row.get("name").getLiteralLexicalForm()).toList());
        var operations = rows(engine, scope, prefix + "SELECT ?op { ?op a b:AsyncOperation ; b:operationKey 'Charge/Created.publish' }");
        assertFalse(operations.isEmpty());
        assertFalse(explorer.getRelationships(operations.getFirst().get("op").getURI(), ConceptRelationship.Direction.OUTGOING,
                Optional.of(vocab + "inPublication"), Optional.of(vocab + "AsyncAPIPublication"), true, page, semantic).items().isEmpty());
        assertTrue(explorer.findConcept(vocab + "BusinessObjectDefinition", semantic).isPresent());
        assertTrue(explorer.getIndividuals(vocab + "BusinessObjectDefinition", page, semantic).items().isEmpty());
        var evidence = QueryScope.selectedGraphs(List.of(base + "assertions", base + "evidence"));
        String witnesses = prefix + "SELECT ?w ?pointer { <" + legal.iri() + "> a b:ServiceDomain . "
                + "?w a b:AssertionEvidence ; b:assertedSubject <" + legal.iri() + "> ; "
                + "b:assertedPredicate <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> ; b:assertedObject b:ServiceDomain ; b:sourcePointer ?pointer }";
        assertFalse(measure("bian-evidence", () -> rows(engine, evidence, witnesses)).isEmpty());
        assertTrue(rows(engine, scope, witnesses).isEmpty());
        String issues = prefix + "SELECT ?s { ?s b:issueCode 'unverified-operation-mapping' }";
        assertEquals(18, measure("bian-diagnostics", () -> rows(engine, QueryScope.namedGraph(base + "diagnostics"), issues)).size());
        assertTrue(rows(engine, scope, issues).isEmpty());
        assertTrue(rows(engine, scope, prefix + "SELECT * { ?s b:representsServiceOperation ?o }").isEmpty());
    }

    private static List<Map<String, Node>> rows(SparqlQueryEngine engine, QueryScope scope, String text) {
        try (var result = (SelectQueryResult) engine.execute(text, scope, QueryOptions.defaults())) {
            return result.rows();
        }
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
    private static <T> T measure(String name, Supplier<T> operation) {
        var runtime = ManagementFactory.getRuntimeMXBean();
        long before = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
        long start = System.nanoTime();
        T firstResult = operation.get();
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
        return firstResult;
    }
}
