// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Status.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Origin.*;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.jena.graph.*;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.ontology.*;
import org.karabakom.engine.query.QueryScope;

/**
 * Exercises the shipped catalog and production session entry point under a network guard.
 * Test-only scans capture the asserted named graphs before and after repeated sessions.
 * Ground probes never enumerate an inference view. Timings include lazy work in each
 * contains call. Whole-JVM heap readings have no per-session attribution or service SLA.
 */
class ReasoningIntegrationTest {
    private static final String F = "https://spec.edmcouncil.org/fibo/ontology/";
    private static final String C = "https://www.omg.org/spec/Commons/";
    private static final String B = "https://example.org/independent-banking/vocab/";
    private static final String LCC = "https://www.omg.org/spec/LCC/Countries/";
    private static final Node SUB = RDFS.subClassOf.asNode(), TYPE = RDF.type.asNode();
    private static Node iri(String value) { return NodeFactory.createURI(value); }
    private static Triple claim(String s, Node p, String o) { return Triple.create(iri(s),p,iri(o)); }
    private static final Triple PERSON = claim(F+"FND/AgentsAndPeople/People/Person",SUB,C+"PartiesAndSituations/Agent");

    @Test void qualifiesPackagedScopesAndMeasuresOwnedSessionsOffline() throws Exception {
        var original = ProxySelector.getDefault();
        var attempts = new AtomicInteger();
        ProxySelector.setDefault(new ProxySelector() {
            @Override public List<Proxy> select(URI uri) {
                attempts.incrementAndGet();
                throw new AssertionError("Network access during reasoning integration");
            }
            @Override public void connectFailed(URI uri, SocketAddress address, IOException error) {
                throw new AssertionError(error);
            }
        });
        try {
            long start = System.nanoTime();
            var resources = getClass().getClassLoader();
            var loader = new OntologyLoader(new OntologyResolver(new OntologyCatalogLoader(resources)
                    .load("catalog/catalog-v001.xml")), new OntologyResourceLoader(resources));
            try (var input = resources.getResourceAsStream("catalog/sources.json");
                    var graph = new KnowledgeGraphBuilder(loader,OntologySourceClassifier.fromSources(input))
                            .build("https://karabakom.org/karabakom/ontology/")) {
                long bootstrap = System.nanoTime()-start;
                long init = System.nanoTime();
                var engine = new ReasoningEngine();
                System.out.printf("REASON bootstrapNs=%d engineNs=%d java=%s cpus=%d maxHeap=%d%n", bootstrap,
                        System.nanoTime()-init,Runtime.version(),Runtime.getRuntime().availableProcessors(),Runtime.getRuntime().maxMemory());
                var before = asserted(graph);
                var assertions = before.get("urn:bian:available-1:assertions");
                var diagnostics = before.get("urn:bian:available-1:diagnostics");
                var described = assertions.stream().filter(t -> t.getPredicate().hasURI(B+"describesDomain")).toList();
                assertEquals(17, described.size());
                var domains = assertions.stream().filter(t -> t.getPredicate().equals(TYPE)
                        && t.getObject().hasURI(B+"ServiceDomain")).map(Triple::getSubject).toList();
                assertEquals(17, domains.size());
                var issues = diagnostics.stream().filter(t -> t.getPredicate().hasURI(B+"issueCode")
                        && t.getObject().getLiteralLexicalForm().equals("unverified-operation-mapping"))
                        .map(Triple::getSubject).collect(java.util.stream.Collectors.toSet());
                assertEquals(18, issues.size());
                var operations = diagnostics.stream().filter(t -> issues.contains(t.getSubject())
                        && t.getPredicate().hasURI(B+"affectedResource")).map(Triple::getObject).distinct().toList();
                assertEquals(18, operations.size());
                var targets = new HashSet<Node>();
                assertions.forEach(t -> {
                    if (t.getSubject().isURI()) targets.add(t.getSubject());
                    if (t.getObject().isURI()) targets.add(t.getObject());
                });
                assertTrue(targets.size() <= 512);
                System.out.printf("REASON mappingProbes=%d%n",operations.size()*targets.size());
                for (int pass = 1; pass <= 2; pass++) {
                    for (var scope : List.of(QueryScope.ontologyUnion(),QueryScope.semanticUnion())) {
                        boolean semantic = scope.kind() == QueryScope.Kind.SEMANTIC_UNION;
                        long heapBefore = heap();
                        long open = System.nanoTime();
                        long close;
                        try (var session = engine.open(graph,scope,ReasoningOptions.defaults())) {
                            long opened = System.nanoTime()-open;
                            assertEquals(semantic ? 155680 : 155134, session.assertedTriples());
                            if (pass == 1) explorePackaged(session, domains, semantic);
                            long cold = timedPerson(session);
                            long[] warm = new long[9];
                            for (int i=0;i<warm.length;i++) warm[i] = timedPerson(session);
                            Arrays.sort(warm);
                            realClaims(session);
                            for (var domain : domains)
                                checkScopedConsequence(session, Triple.create(domain,TYPE,iri(B+"ArchitecturalElement")), semantic);
                            for (var link : described)
                                checkScopedConsequence(session, Triple.create(link.getSubject(),
                                        iri(B+"describesElement"),link.getObject()), semantic);
                            if (semantic && pass == 1) {
                                for (var operation : operations)
                                    for (var target : targets)
                                        assertEquals(NOT_ESTABLISHED,session.entails(Triple.create(operation,
                                                iri(B+"representsServiceOperation"),target)).status());
                            }
                            System.out.printf("REASON pass=%d scope=%s size=%d openNs=%d copyNs=%d prepareNs=%d coldNs=%d warmMedianNs=%d heapBefore=%d heapOpen=%d%n",
                                    pass,scope.kind(),session.assertedTriples(),opened,session.snapshotDuration().toNanos(),
                                    session.preparationDuration().toNanos(),cold,warm[4],heapBefore,heap());
                            close = System.nanoTime();
                        }
                        long disposed = System.nanoTime()-close;
                        System.gc();
                        System.out.printf("REASON disposeNs=%d heapAfterGcRequest=%d%n", disposed,heap());
                    }
                }
                try (var pool = Executors.newFixedThreadPool(2)) {
                    var barrier = new CyclicBarrier(2);
                    var tasks = List.of(QueryScope.ontologyUnion(), QueryScope.semanticUnion()).stream().map(scope ->
                        pool.submit(() -> {
                            try (var session = engine.open(graph,scope,ReasoningOptions.defaults())) {
                                barrier.await(30,TimeUnit.SECONDS);
                                for (int i=0;i<8;i++) {
                                    timedPerson(session);
                                    assertEquals(EnumerationResult.Status.COMPLETE,
                                            session.getSuperClasses(PERSON.getSubject(), EnumerationOptions.defaults()).status());
                                }
                            }
                            return true;
                        })).toList();
                    for (var task : tasks) assertTrue(task.get(60,TimeUnit.SECONDS));
                }
                assertEquals(before, asserted(graph));
                assertEquals(0, attempts.get());
            }
        } finally { ProxySelector.setDefault(original); }
    }

    private static void checkScopedConsequence(ReasoningSession session, Triple claim, boolean semantic) {
        var result = session.entails(claim);
        assertEquals(semantic ? ENTAILED : NOT_ESTABLISHED, result.status());
        assertEquals(semantic ? INFERRED : NONE, result.origin());
    }

    private static void realClaims(ReasoningSession session) {
        String agreement = F+"FND/Agreements/Agreements/Agreement";
        String instruments = F+"FBC/FinancialInstruments/FinancialInstruments/";
        for (var t : List.of(claim(instruments+"SpotContract",SUB,agreement),claim(instruments+"FinancialInstrument",SUB,agreement),
                claim(F+"LOAN/LoansGeneral/Loans/Loan",SUB,F+"FBC/DebtAndEquities/Debt/CreditAgreement"),
                claim(C+"BusinessAuthorizations/Authorization",SUB,F+"BE/OwnershipAndControl/Executives/Authorization"),
                claim(LCC+"ISO3166-1-CountryCodes/Italy",TYPE,LCC+"CountryRepresentation/GeographicRegion"),
                claim(B+"HTTPOperation",SUB,B+"TechnicalElement"),
                claim("https://rdf.gleif.org/L1/L-097900BFDY0000023584",iri(C+"RolesAndCompositions/playsRole"),
                        F+"FBC/FunctionalEntities/MarketsIndividuals/ServiceProvider-L-097900BFDY0000023584"))) {
            assertEquals(INFERRED, session.entails(t).origin(),t.toString());
        }
        assertEquals(ASSERTED,session.entails(claim(F+"FND/AgentsAndPeople/People/Person",SUB,C+"PartiesAndSituations/Party")).origin());
    }

    private static long timedPerson(ReasoningSession session) {
        long start = System.nanoTime();
        var result = session.entails(PERSON);
        long elapsed = System.nanoTime()-start;
        assertEquals(INFERRED,result.origin());
        return elapsed;
    }


    private static void explorePackaged(ReasoningSession session, List<Node> domains, boolean semantic) {
        var all = EnumerationOptions.defaults();
        var direct = new EnumerationOptions(all.maxResults(), all.maxCandidates(), all.maxComparisons(),
                all.budget(), EnumerationOptions.Mode.DIRECT, false, false, false);
        var person = PERSON.getSubject();
        var local = new EnumerationOptions(128, 4096, 16384, all.budget(), all.mode(), false, false, false,
                EnumerationOptions.TypeCoverage.LOCAL_PREMISES);
        var instrument = iri(F+"FBC/FinancialInstruments/FinancialInstruments/FinancialInstrument");
        measure(session, "PersonSuper", () -> session.getSuperClasses(person, all), PERSON.getObject());
        measure(session, "PersonSub", () -> session.getSubClasses(person, all), null);
        measure(session, "PersonDirect", () -> session.getSuperClasses(person, direct), null);
        measure(session, "Loan", () -> session.getSuperClasses(iri(F+"LOAN/LoansGeneral/Loans/Loan"), all),
                iri(F+"FBC/DebtAndEquities/Debt/CreditAgreement"));
        measure(session, "FinancialInstrument", () -> session.getSubClasses(instrument, all), null);
        var larger = new EnumerationOptions(1024, 4096, 16384, all.budget(), all.mode(), false, false, false);
        measure(session, "FinancialInstrumentFull", () -> session.getSubClasses(instrument, larger), null);
        var limited = session.getSubClasses(instrument, direct);
        assertEquals(EnumerationResult.Status.COMPARISON_LIMIT, limited.status());
        assertTrue(limited.entities().isEmpty());
        System.out.printf("EXPLORE %s InstrumentDirect %s count=0 candidates=%d comparisons=%d firstNs=%d%n",
                session.context().scope().kind(), limited.status(), limited.examinedCandidates(), limited.comparisons(),
                limited.duration().toNanos());
        measure(session, "Authorization", () -> session.getEquivalentClasses(iri(C+"BusinessAuthorizations/Authorization"), all),
                iri(F+"BE/OwnershipAndControl/Executives/Authorization"));
        measure(session, "Italy", () -> session.getTypes(iri(LCC+"ISO3166-1-CountryCodes/Italy"), local),
                iri(LCC+"CountryRepresentation/GeographicRegion"));
        measure(session, "ServiceDomain", () -> session.getSuperClasses(iri(B+"ServiceDomain"), all), iri(B+"ArchitecturalElement"));
        measure(session, "ArchitecturalElement", () -> session.getSubClasses(iri(B+"ArchitecturalElement"), all), iri(B+"ServiceDomain"));
        measure(session, "HTTPOperation", () -> session.getSuperClasses(iri(B+"HTTPOperation"), all), iri(B+"TechnicalElement"));
        for (var domain : domains) {
            var result = session.getTypes(domain, local);
            if (semantic) {
                assertEquals(EnumerationResult.Status.COMPLETE, result.status());
                System.out.printf("EXPLORE domain=%s count=%d candidates=%d%n", domain, result.entities().size(),
                        result.examinedCandidates());
                assertTrue(result.entities().contains(new EnumerationResult.Entry(iri(B+"ServiceDomain"), ASSERTED)));
                assertTrue(result.entities().contains(new EnumerationResult.Entry(iri(B+"ArchitecturalElement"), INFERRED)));
            } else {
                assertEquals(EnumerationResult.Status.UNKNOWN_RESOURCE, result.status());
            }
        }
    }

    private static void measure(ReasoningSession session, String label,
            java.util.function.Supplier<EnumerationResult> query, Node expected) {
        var first = query.get();
        assertTrue(first.status() == EnumerationResult.Status.COMPLETE || first.status() == EnumerationResult.Status.RESULT_LIMIT,
                () -> label + " " + first);
        if (expected != null) assertTrue(first.entities().stream().anyMatch(e -> e.entity().equals(expected)), label);
        assertFalse(first.entities().isEmpty(), label);
        for (var entry : first.entities()) {
            var predicate = switch (first.operation()) {
                case TYPES -> TYPE;
                case EQUIVALENT_CLASSES -> OWL.equivalentClass.asNode();
                default -> SUB;
            };
            var oriented = first.operation() == EnumerationResult.Operation.SUB_CLASSES
                    ? Triple.create(entry.entity(), predicate, first.resource())
                    : Triple.create(first.resource(), predicate, entry.entity());
            assertEquals(entry.origin(), session.entails(oriented).origin(), oriented.toString());
        }
        long[] warm = new long[5];
        for (int i = 0; i < warm.length; i++) {
            var repeated = query.get();
            assertEquals(first.entities(), repeated.entities());
            warm[i] = repeated.duration().toNanos();
        }
        Arrays.sort(warm);
        System.out.printf("EXPLORE %s %s %s count=%d candidates=%d comparisons=%d firstNs=%d medianNs=%d%n",
                session.context().scope().kind(), label, first.status(), first.entities().size(), first.examinedCandidates(),
                first.comparisons(), first.duration().toNanos(), warm[2]);
    }

    private static long heap() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    private static Map<String,Set<Triple>> asserted(KnowledgeGraph graph) {
        var sets = new HashMap<String,Set<Triple>>();
        for (var descriptor : graph.graphs()) {
            sets.put(descriptor.graphIri(), graph.readGraph(descriptor.graphIri(), view -> {
                var triples = new HashSet<Triple>();
                view.forEach(Node.ANY,Node.ANY,Node.ANY,triples::add);
                return triples;
            }));
        }
        return sets;
    }
}
