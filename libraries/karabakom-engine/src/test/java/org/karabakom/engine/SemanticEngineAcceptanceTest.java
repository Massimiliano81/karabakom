// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.*;
import java.time.Duration;
import java.util.*;
import org.apache.jena.graph.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.query.*;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.*;
import org.karabakom.example.LoanExample;

/** Exercises the normal packaged bootstrap with a rejecting proxy. Compares exact
 * asserted graph contents around the full workload, keeps evidence and diagnostics
 * explicitly scoped, and times the public Java operations on one reusable session.
 * Whole-JVM heap samples include retained test comparison sets. The process-level
 * proxy guard must be restored before any other test uses it. */
class SemanticEngineAcceptanceTest {
    private static final String OMG = "https://www.omg.org/spec/Commons/";
    private static final String BIAN = "https://example.org/independent-banking/vocab/";
    private static final String BASE = "urn:bian:available-1:";
    private static final String LCC = "https://www.omg.org/spec/LCC/Countries/";
    private static final QueryScope SEMANTIC = QueryScope.semanticUnion();
    private static final ExplorerOptions DISCOVERY = ExplorerOptions.defaults().withScope(SEMANTIC);
    private static final String FIBO = "https://spec.edmcouncil.org/fibo/ontology/";
    private static final Node PERSON = iri(FIBO + "FND/AgentsAndPeople/People/Person");
    private static final Node PARTY = iri(OMG + "PartiesAndSituations/Party");
    private static final Node AGENT = iri(OMG + "PartiesAndSituations/Agent");
    private static Node iri(String value) { return NodeFactory.createURI(value); }
    private static long heap() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    @Test void packagedLibrary() {
        var previous = ProxySelector.getDefault();
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        ProxySelector.setDefault(new ProxySelector() {
            @Override public List<Proxy> select(URI uri) {
                attempts.incrementAndGet();
                throw new AssertionError("Unexpected network access " + uri);
            }
            @Override public void connectFailed(URI uri, SocketAddress address, IOException error) { throw new AssertionError(error); }
        });
        try {
            for (int i=0; i<4; i++) {
                long start = System.nanoTime();
                var engine = SemanticEngine.open(org.karabakom.engine.SemanticEngineConfiguration.banking());
                long opened = System.nanoTime();
                long dispose;
                try (engine) {
                    var stats = engine.statistics();
                    assertEquals(404,stats.catalogMappings());
                    assertEquals(202,stats.graph().documentCount());
                    assertEquals(13,stats.ontologyFamilies());
                    assertEquals(3,stats.supplementaryResources());
                    assertEquals(16,stats.graph().namedGraphCount());
                    assertEquals(164946,stats.graph().quadCount());
                    assertEquals(155979,stats.graph().unionTripleCount());
                    assertEquals(156525,stats.semanticUnionTriples());
                    assertEquals(164843,stats.allGraphUnionTriples());
                    assertEquals(0,stats.graph().unresolvedImportCount());
                    System.out.printf("FACADE open sample=%d totalNs=%d loadNs=%d buildNs=%d initNs=%d heap=%d%n", i,
                            opened-start,stats.graph().loadDuration().toNanos(),stats.graph().datasetBuildDuration().toNanos(),
                            stats.componentInitialization().toNanos(),heap());
                    if (i==0) workload(engine);
                    dispose = System.nanoTime();
                }
                System.out.printf("FACADE close sample=%d ns=%d%n",i,System.nanoTime()-dispose);
            }
            assertEquals(0,attempts.get());
        } finally { ProxySelector.setDefault(previous); }
    }

    private void workload(SemanticEngine engine) {
        var before = contents(engine);
        var direct = engine.sparql();
        String ask = "ASK { <" + PERSON.getURI() + "> ?p ?o }";
        measure("ask-accessor", () -> assertTrue(((AskQueryResult)engine.sparql().execute(ask)).answer()));
        measure("ask-retained-component", () -> assertTrue(((AskQueryResult)direct.execute(ask)).answer()));
        assertThrows(org.karabakom.engine.exception.SparqlQueryException.class,
                () -> direct.execute("ASK { SERVICE <https://example.org/> { ?s ?p ?o } }"));
        measure("concept", () -> assertTrue(engine.concepts().findConcept(PERSON.getURI()).isPresent()));
        assertTrue(engine.concepts().getSuperClasses(PERSON.getURI()).items().contains(PARTY.getURI()));
        var italy = iri(LCC + "ISO3166-1-CountryCodes/Italy");
        var label = engine.concepts().findConcept(italy.getURI(), DISCOVERY.withLanguages(List.of("it"))).orElseThrow();
        assertEquals("it",label.preferredLabel().orElseThrow().getLiteralLanguage());
        assertTrue(engine.concepts().findConcept(BIAN+"ServiceDomain").isPresent());
        var domains = engine.concepts().getIndividuals(BIAN+"ServiceDomain", PageRequest.defaults(), DISCOVERY);
        assertEquals(17,domains.items().size());
        var unresolved = (SelectQueryResult)direct.execute("SELECT DISTINCT ?item WHERE { ?d <"+BIAN+"issueCode> "
                + "'unverified-operation-mapping'; <"+BIAN+"affectedResource> ?item }",
                QueryScope.namedGraph(BASE+"diagnostics"),QueryOptions.defaults());
        assertEquals(18,unresolved.rows().size());
        assertTrue(engine.concepts().getIndividuals(BIAN+"ServiceDomain").items().isEmpty());
        try (var r = (RdfQueryResult)direct.execute("DESCRIBE <"+PERSON.getURI()+">")) { assertTrue(r.model().size()>0); }
        assertEquals(ReasoningCapabilities.Level.UNQUALIFIED, engine.capabilities().reasoning().get(ReasoningCapabilities.Form.DISJOINTNESS));
        assertThrows(IllegalArgumentException.class, () -> engine.openSession(QueryScope.namedGraph(BASE+"diagnostics"),ReasoningOptions.defaults()));
        var type = RDF.type.asNode();
        var sub = RDFS.subClassOf.asNode();
        for (int i=0; i<4; i++) {
            long start = System.nanoTime();
            long close;
            try (var session = engine.openSession(SEMANTIC,ReasoningOptions.defaults())) {
                System.out.printf("FACADE session sample=%d ns=%d copy=%d prepare=%d%n",i,System.nanoTime()-start,
                        session.snapshotDuration().toNanos(),session.preparationDuration().toNanos());
                if (i==0) {
                    for (var t : List.of(Triple.create(PERSON,sub,AGENT),
                            Triple.create(iri(FIBO+"LOAN/LoansGeneral/Loans/Loan"),sub,iri(FIBO+"FBC/DebtAndEquities/Debt/CreditAgreement")),
                            Triple.create(iri(OMG+"BusinessAuthorizations/Authorization"),OWL.equivalentClass.asNode(),
                                    iri(FIBO+"BE/OwnershipAndControl/Executives/Authorization")),
                            Triple.create(italy,type,iri(LCC+"CountryRepresentation/GeographicRegion")))) {
                        var ground = session.entails(t);
                        assertEquals(EntailmentResult.Status.ENTAILED,ground.status(),ground::toString);
                        assertEquals("ENTAILED",engine.explanations().explain(ground).observations().getFirst().summary().status());
                    }
                    for (var d : domains.items()) assertEquals(EntailmentResult.Origin.INFERRED,
                            session.entails(Triple.create(iri(d.iri()),type,iri(BIAN+"ArchitecturalElement"))).origin());
                    assertEquals(EnumerationResult.Status.COMPLETE,engine.explore(session).explore(EnumerationResult.Operation.TYPES,
                            italy,SemanticExplorationOptions.defaults()).enumeration().status());
                    checkMatches(engine,session);
                    LoanExample.demonstrate(engine,session);
                }
                close = System.nanoTime();
            }
            System.out.printf("FACADE session-close sample=%d ns=%d%n",i,System.nanoTime()-close);
        }
        profiles(engine,before);
        assertEquals(before,contents(engine));
    }

    private static SemanticMatchRequest request(Node a, Node b, SemanticMatchRequest.Strategy strategy, int depth) {
        return new SemanticMatchRequest(a,b,SemanticMatchRequest.Kind.CLASS,SemanticMatchRequest.Objective.BOTH,
                new SemanticMatchRequest.Options(strategy,DISCOVERY,depth,3));
    }

    private void checkMatches(SemanticEngine engine, ReasoningSession session) {
        var asserted = SemanticMatchRequest.Strategy.ASSERTED_ONLY;
        var demand = SemanticMatchRequest.Strategy.REASONING_ON_DEMAND;
        assertTrue(engine.match(request(PERSON,PERSON,asserted,0)).relationships().contains(SemanticMatchResult.Relation.EXACT_IDENTITY));
        var edge = engine.match(request(PERSON,PARTY,demand,2),session);
        assertEquals(SemanticMatchResult.Assessment.ESTABLISHED,edge.forward());
        assertTrue(edge.evidence().stream().anyMatch(w -> w.kind()==SemanticEvidence.Kind.ASSERTED_EDGE));
        var path = request(PERSON,AGENT,asserted,8);
        measure("match-path", () -> assertTrue(engine.match(path).evidence().stream().anyMatch(w ->
                w.kind()==SemanticEvidence.Kind.ASSERTED_PATH && w.path().size()==2)));
        var eq = engine.match(request(iri(OMG+"BusinessAuthorizations/Authorization"),
                iri(FIBO+"BE/OwnershipAndControl/Executives/Authorization"),SemanticMatchRequest.Strategy.REASONING_ALWAYS,0),session);
        assertTrue(eq.relationships().contains(SemanticMatchResult.Relation.EQUIVALENT));
        assertTrue(eq.checks().stream().anyMatch(c -> c.status()==EntailmentResult.Status.ENTAILED));
        var unknown = engine.match(request(PERSON,iri(BIAN+"ServiceDomain"),demand,0),session);
        assertEquals(Set.of(SemanticMatchResult.Relation.UNKNOWN),unknown.relationships());
        measure("explain-match", () -> assertEquals("COMPLETE",engine.explanations().explain(eq).observations().getFirst().summary().status()));
    }

    private void profiles(SemanticEngine engine, Map<String,Set<Triple>> before) {
        var scope = QueryScope.selectedGraphs(List.of(BASE+"vocabulary",BASE+"assertions",BASE+"evidence",BASE+"diagnostics"));
        var opts = ValidationOptions.defaults();
        for (String profile : List.of("architecture","pilot","release-acceptance")) {
            var capture = ShapeSet.load(opts.maxShapeTriples(),"external/bian/shapes/"+profile+".ttl");
            var reports = new ArrayList<ValidationResult>(4);
            measure(profile, () -> reports.add(engine.validate(scope,capture,opts)));
            for (var report : reports) {
                assertEquals(9437,report.dataTriples());
                assertEquals(ValidationResult.Outcome.CONFORMANT,report.outcome(),report::toString);
                assertEquals("COMPLETE",engine.explanations().explain(report).observations().getFirst().summary().status());
            }
            var data = ModelFactory.createDefaultModel();
            try {
                scope.graphIris().forEach(g -> before.get(g).forEach(data.getGraph()::add));
                boolean release = profile.equals("release-acceptance");
                var it = data.getGraph().find(Node.ANY, release ? RDF.type.asNode() : iri(BIAN+"registryKey"),
                        release ? iri(BIAN+"AssertionEvidence") : Node.ANY);
                Triple removed;
                try { removed = it.next(); } finally { it.close(); }
                data.getGraph().delete(removed);
                if (profile.equals("architecture")) data.getGraph().add(Triple.create(removed.getSubject(),iri(BIAN+"sourceIdentifier"),removed.getObject()));
                var result = engine.validate(data,capture,opts);
                assertEquals(ValidationResult.Outcome.NON_CONFORMANT,result.outcome());
                assertTrue(result.findings().stream().anyMatch(f -> f.focus().equals(removed.getSubject())
                        && f.constraintComponent().getURI().endsWith(release ? "#ClassConstraintComponent" : "#MinCountConstraintComponent")));
            } finally { data.close(); }
        }
    }

    private Map<String,Set<Triple>> contents(SemanticEngine engine) {
        var all = new HashMap<String,Set<Triple>>();
        var limits = new QueryOptions(Duration.ofSeconds(30),100,200_000,1024);
        for (GraphDescriptor graph : engine.sparql().graphs()) {
            try (var result = (RdfQueryResult) engine.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }",
                    QueryScope.namedGraph(graph.graphIri()),limits)) {
                var it = result.model().getGraph().find();
                try { all.put(graph.graphIri(),it.toSet()); } finally { it.close(); }
            }
        }
        assertEquals(164946,all.values().stream().mapToInt(Set::size).sum());
        return all;
    }

    private void measure(String operation, Runnable action) {
        var samples = new long[4];
        for (int i=0; i<samples.length; i++) {
            long start = System.nanoTime();
            action.run();
            samples[i]=System.nanoTime()-start;
        }
        Arrays.sort(samples,1,4);
        System.out.printf("FACADE %s firstNs=%d medianNs=%d heap=%d%n",operation,samples[0],samples[2],heap());
    }
}
