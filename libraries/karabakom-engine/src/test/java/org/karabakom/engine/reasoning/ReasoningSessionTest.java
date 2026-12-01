// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Origin.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Status.*;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.InfModel;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.explorer.SemanticMatchRequest;
import org.karabakom.engine.explorer.SemanticMatchResult;
import org.karabakom.engine.explorer.SemanticMatcher;
import org.karabakom.engine.explorer.ReasoningAwareExplorer;
import org.karabakom.engine.explorer.SemanticExplorationOptions;
import org.karabakom.engine.explorer.SemanticExplorationResult;
import org.karabakom.engine.graph.ReasoningTestGraph;
import org.karabakom.engine.query.QueryScope;

/**
 * Verifies the public discovery contract with isolated named graphs. Assertions test
 * positive consequences, open-world misses and unsupported forms separately. Controlled
 * provider calls exercise admission, parent closure and failed-state disposal without
 * relying on scheduler timing or full ontology validation.
 */
class ReasoningSessionTest {
    private final ReasoningEngine engine = new ReasoningEngine();
    private final ReasoningOptions options = ReasoningOptions.defaults();
    private static final String A = "urn:graph:ONTOLOGY", B = "urn:graph:ASSERTIONS";
    private static Node term(String local) { return NodeFactory.createURI("urn:t:" + local); }
    private static Triple claim(String s, Node p, String o) { return Triple.create(term(s), p, term(o)); }

    @Test void qualifiesNamedDiscoveryForms() {
        try (var graph = ReasoningTestGraph.create(); var session = engine.open(graph, QueryScope.semanticUnion(), options)) {
            var probes = List.of(claim("A",RDFS.subClassOf.asNode(),"C"), claim("p",RDFS.subPropertyOf.asNode(),"r"),
                    claim("D",OWL.equivalentClass.asNode(),"C"), claim("alias",OWL.equivalentProperty.asNode(),"r"),
                    claim("x",RDF.type.asNode(),"D"), claim("y",term("inv"),"x"), claim("x",RDF.type.asNode(),"Dom"),
                    claim("y",RDF.type.asNode(),"Ran"), claim("x",term("alias"),"y"));
            for (var probe : probes) {
                var result = session.entails(probe);
                assertEquals(ENTAILED, result.status(), probe.toString());
                assertEquals(INFERRED, result.origin(), probe.toString());
                assertEquals(probe, result.claim());
                assertSame(session.context(), result.context());
                assertEquals(EntailmentResult.Consistency.NOT_CHECKED, result.consistency());
            }
            assertEquals(ASSERTED, session.entails(claim("x",RDF.type.asNode(),"A")).origin());
            assertEquals(NOT_ESTABLISHED, session.entails(claim("A",OWL.equivalentClass.asNode(),"B")).status());
            assertEquals(NOT_ESTABLISHED, session.entails(claim("x",RDF.type.asNode(),"Unknown")).status());
            assertEquals(graph.statistics().snapshotId(), session.context().snapshotId());
            assertEquals("6.3.0", session.context().version());
        }
    }

    @Test void preservesExactSelectionAndNeverReusesWiderDeductions() {
        try (var graph = ReasoningTestGraph.create()) {
            for (var scope : List.of(QueryScope.namedGraph(A), QueryScope.selectedGraphs(List.of(B,A)),
                    QueryScope.ontologyUnion(), QueryScope.namedGraph(B), QueryScope.semanticUnion())) {
                try (var session = engine.open(graph, scope, options)) {
                    boolean both = session.context().graphs().size() == 2;
                    var derived = session.entails(claim("x", RDF.type.asNode(), "C"));
                    assertEquals(both ? ENTAILED : NOT_ESTABLISHED, derived.status());
                    assertEquals(NOT_ESTABLISHED, session.entails(claim("hidden",RDF.type.asNode(),"C")).status());
                    if (scope.kind() == QueryScope.Kind.SELECTED_GRAPHS)
                        assertEquals(scope.graphIris(), session.context().graphs().stream().map(g -> g.graphIri()).toList());
                    if (scope.equals(QueryScope.namedGraph(B)))
                        assertEquals(ASSERTED, session.entails(claim("x", RDF.type.asNode(), "A")).origin());
                }
            }
        }
    }

    @Test void rejectsEntireIneligibleOrUnknownSelection() {
        try (var graph = ReasoningTestGraph.create()) {
            for (var scope : List.of(QueryScope.namedGraph("urn:graph:EVIDENCE"),QueryScope.namedGraph("urn:graph:DIAGNOSTICS"),
                    QueryScope.selectedGraphs(List.of(A,"urn:graph:EVIDENCE")),QueryScope.namedGraph("urn:missing"),QueryScope.dataset()))
                assertThrows(IllegalArgumentException.class, () -> engine.open(graph, scope, options));
        }
    }

    @Test void copiesDistinctTriplesAndScopedBlankNodesWithoutRenaming() {
        try (var graph = ReasoningTestGraph.create()) {
            var scope = QueryScope.semanticUnion();
            var terms = graph.readReasoningInput(scope, (descriptors, view) -> {
                var triples = new HashSet<Triple>();
                view.forEach(Node.ANY,Node.ANY,Node.ANY, t -> assertTrue(triples.add(t)));
                return triples;
            });
            assertEquals(2, terms.stream().filter(t -> t.getSubject().isBlank() && t.getSubject().equals(t.getObject())).count());
            long sizes = graph.statistics().graphs().get(A).tripleCount() + graph.statistics().graphs().get(B).tripleCount();
            try (var session = engine.open(graph, scope, new ReasoningOptions(sizes-1,Duration.ofMinutes(1),Duration.ofSeconds(1)))) {
                assertEquals(sizes-1, session.assertedTriples());
                assertEquals(terms.size(), session.assertedTriples());
                // The three restriction predicates must still describe a single blank node in the detached copy.
                assertEquals(INFERRED, session.entails(claim("x", RDF.type.asNode(), "Some")).origin());
                var n = Triple.create(term("x"),term("number"),NodeFactory.createLiteralDT("007", XSDDatatype.XSDinteger));
                assertEquals(ASSERTED, session.entails(n).origin());
                assertNotEquals(ASSERTED, session.entails(Triple.create(term("x"),term("number"),
                        NodeFactory.createLiteralDT("7", XSDDatatype.XSDinteger))).origin());
            }
            assertEquals(terms, graph.readReasoningInput(scope,(ds,v) -> {
                var copy = new HashSet<Triple>();
                v.forEach(Node.ANY,Node.ANY,Node.ANY,copy::add);
                return copy;
            }));
        }
    }

    @Test void rejectsPatternsAndSeparatesUnsupportedFormsFromMisses() {
        try (var graph = ReasoningTestGraph.create(); var session = engine.open(graph,QueryScope.semanticUnion(),options)) {
            for (Node bad : List.of(Node.ANY,NodeFactory.createVariable("x"),NodeFactory.createURI("SELECT * {}")))
                assertThrows(IllegalArgumentException.class, () -> session.entails(Triple.create(bad,term("p"),term("o"))));
            assertThrows(IllegalArgumentException.class, () -> session.entails(claim("x",NodeFactory.createVariable("p"),"y")));
            assertThrows(IllegalArgumentException.class, () -> session.entails(Triple.create(term("x"),term("p"),
                    NodeFactory.createLiteralDT("bad",XSDDatatype.XSDinteger))));
            assertEquals(UNSUPPORTED, session.entails(claim("A",OWL.disjointWith.asNode(),"B")).status());
            assertEquals(UNSUPPORTED, session.entails(Triple.create(term("schema"), OWL.imports.asNode(),
                    NodeFactory.createURI("https://absent.invalid/import"))).status());
            assertEquals(UNSUPPORTED, session.entails(Triple.create(term("A"),RDFS.subClassOf.asNode(),NodeFactory.createBlankNode())).status());
            assertEquals(ReasoningCapabilities.Level.UNQUALIFIED, engine.capabilities().get(ReasoningCapabilities.Form.DISJOINTNESS));
        }
    }

    @Test void enforcesDistinctInputCapAndObservesLateProviderResults() {
        try (var graph = ReasoningTestGraph.create()) {
            var scope = QueryScope.semanticUnion();
            var limit = new ReasoningOptions(1,Duration.ofSeconds(10),Duration.ofSeconds(1));
            assertEquals(ReasoningException.Reason.INPUT_LIMIT, assertThrows(ReasoningException.class,
                    () -> engine.open(graph,scope,limit)).reason());
            assertEquals(ReasoningException.Reason.PREPARATION_TIMEOUT, assertThrows(ReasoningException.class,
                    () -> engine.open(graph,scope,new ReasoningOptions(100,Duration.ofNanos(1),Duration.ofSeconds(1)))).reason());
            assertThrows(UnsupportedOperationException.class, options::requireHardDeadline);
            try (var session = engine.open(graph,scope,new ReasoningOptions(100,Duration.ofSeconds(10),Duration.ofNanos(1)))) {
                var result = session.entails(claim("x",RDF.type.asNode(),"C"));
                assertEquals(TIMEOUT,result.status());
                assertEquals(NONE,result.origin());
            }
        }
    }

    @Test void rejectsInvalidBudgetsAndRetainsDetachedResultsAfterClose() {
        assertThrows(IllegalArgumentException.class, () -> new ReasoningOptions(0,Duration.ofSeconds(1),Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> new ReasoningOptions(1,Duration.ZERO,Duration.ofSeconds(1)));
        EntailmentResult retained;
        try (var graph = ReasoningTestGraph.create(); var session = engine.open(graph,QueryScope.semanticUnion(),options)) {
            retained = session.entails(claim("x",RDF.type.asNode(),"D"));
        }
        assertEquals(INFERRED,retained.origin());
        assertEquals("OWL_MICRO",retained.context().profile());
        assertThrows(UnsupportedOperationException.class, () -> retained.context().graphs().clear());
    }

    @Test void serializesRequestsSharingOneSession() throws Exception {
        try (var graph = ReasoningTestGraph.create(); var session = engine.open(graph,QueryScope.semanticUnion(),options);
                var pool = Executors.newFixedThreadPool(4)) {
            var start = new java.util.concurrent.CyclicBarrier(4);
            var tasks = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int worker=0;worker<4;worker++) {
                tasks.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    for (int i=0;i<20;i++) {
                        assertEquals(INFERRED,session.entails(claim("x",RDF.type.asNode(),"D")).origin());
                        assertEquals(EnumerationResult.Status.COMPLETE, session.getTypes(term("x"), EnumerationOptions.defaults()).status());
                    }
                    return null;
                }));
            }
            for (var task : tasks) task.get(10,TimeUnit.SECONDS);
        }
    }

    @Test void closeIsIdempotentAndParentOwnershipIsIndependent() {
        try (var graph = ReasoningTestGraph.create(); var session = engine.open(graph,QueryScope.semanticUnion(),options)) {
            session.close();
            session.close();
            assertThrows(IllegalStateException.class, () -> session.entails(claim("x",term("p"),"y")));
            try (var other = engine.open(graph,QueryScope.semanticUnion(),options)) {
                graph.close();
                assertThrows(IllegalStateException.class, () -> other.entails(claim("x",term("p"),"y")));
                assertThrows(IllegalStateException.class, () -> engine.open(graph,QueryScope.semanticUnion(),options));
            }
        }
    }

    @Test void matcherKeepsAssertedEdgeWhenReverseProviderFails() {
        var limits = org.karabakom.engine.explorer.ExplorerOptions.defaults();
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph,limits.scope(),options)) {
            var base = ModelFactory.createModelSameTerm();
            var broken = intercept(() -> { throw new IllegalStateException("fixture failure"); });
            try (var session = new ReasoningSession(graph,base,broken,normal.context(),Duration.ZERO,Duration.ZERO,java.util.Set.of())) {
                var request = new SemanticMatchRequest(term("A"),term("B"),SemanticMatchRequest.Kind.CLASS,
                        SemanticMatchRequest.Objective.BOTH,new SemanticMatchRequest.Options(
                                SemanticMatchRequest.Strategy.REASONING_ON_DEMAND,limits,0,3));
                var result = new SemanticMatcher(graph).match(request,session);
                assertEquals(SemanticMatchResult.Completion.EXECUTION_FAILURE,result.completion());
                assertEquals(SemanticMatchResult.Assessment.ESTABLISHED,result.forward());
                assertEquals(SemanticMatchResult.Assessment.INCOMPLETE,result.reverse());
                assertEquals(EXECUTION_FAILURE,result.checks().getFirst().status());
            }
        }
    }
    @Test void providerFailureDisposesAndPoisonsSession() {
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph,QueryScope.semanticUnion(),options)) {
            var base = ModelFactory.createModelSameTerm();
            var view = intercept(() -> { throw new IllegalStateException("fixture failure"); });
            try (var failed = new ReasoningSession(graph,base,view,normal.context(),Duration.ZERO,Duration.ZERO, java.util.Set.of(term("A")))) {
                assertEquals(EXECUTION_FAILURE, failed.entails(claim("x",term("p"),"y")).status());
                assertEquals(ReasoningSession.State.FAILED, failed.state());
                assertTrue(base.isClosed());
                assertThrows(IllegalStateException.class, () -> failed.entails(claim("x",term("p"),"y")));
            }
        }
    }

    @Test void admittedOperationCanFinishDuringParentCloseAndSessionCloseWaits() throws Exception {
        var entered = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph,QueryScope.semanticUnion(),options);
                var pool = Executors.newFixedThreadPool(3)) {
            var base = ModelFactory.createModelSameTerm();
            var view = intercept(() -> {
                entered.countDown();
                try { assertTrue(resume.await(5,TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return base.getGraph();
            });
            try (var session = new ReasoningSession(graph,base,view,normal.context(),Duration.ZERO,Duration.ZERO, java.util.Set.of(term("A")))) {
                var op = pool.submit(() -> session.entails(claim("x",term("p"),"y")));
                try {
                    assertTrue(entered.await(5,TimeUnit.SECONDS));
                    pool.submit(graph::close).get(5,TimeUnit.SECONDS);
                    var closing = pool.submit(session::close);
                    assertFalse(closing.isDone());
                    resume.countDown();
                    assertEquals(NOT_ESTABLISHED, op.get(5,TimeUnit.SECONDS).status());
                    closing.get(5,TimeUnit.SECONDS);
                } finally { resume.countDown(); }
                assertEquals(ReasoningSession.State.CLOSED, session.state());
            }
        }
    }

    @Test void enumerationFailureReleasesTheSession() {
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph, QueryScope.semanticUnion(), options)) {
            var base = ModelFactory.createModelSameTerm();
            base.getGraph().add(claim("x", RDF.type.asNode(), "A"));
            var broken = intercept(() -> { throw new IllegalStateException("fixture failure"); });
            try (var session = new ReasoningSession(graph, base, broken, normal.context(), Duration.ZERO, Duration.ZERO, java.util.Set.of(term("A")))) {
                var result = session.getTypes(term("x"), EnumerationOptions.defaults());
                assertEquals(EnumerationResult.Status.EXECUTION_FAILURE, result.status());
                assertTrue(result.entities().isEmpty());
                assertEquals(ReasoningSession.State.FAILED, session.state());
                assertTrue(base.isClosed());
                assertThrows(IllegalStateException.class, () -> session.getTypes(term("x"), EnumerationOptions.defaults()));
            }
        }
    }

    @Test void discardsLateProviderEnumerationWithoutPoisoningSession() {
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph, QueryScope.semanticUnion(), options)) {
            var base = ModelFactory.createModelSameTerm();
            base.getGraph().add(claim("x", RDF.type.asNode(), "A"));
            var late = intercept(() -> {
                try { Thread.sleep(60); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return base.getGraph();
            });
            try (var session = new ReasoningSession(graph, base, late, normal.context(), Duration.ZERO, Duration.ZERO,
                    java.util.Set.of(term("A")))) {
                var limits = new EnumerationOptions(10, 20, 30, Duration.ofMillis(20), EnumerationOptions.Mode.ALL,
                        false, false, false);
                var result = session.getTypes(term("x"), limits);
                assertEquals(EnumerationResult.Status.TIMEOUT, result.status());
                assertTrue(result.entities().isEmpty());
                assertEquals(ReasoningSession.State.READY, session.state());
            }
        }
    }

    @Test void admittedEnumerationSurvivesParentClose() throws Exception {
        var entered = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph, QueryScope.semanticUnion(), options);
                var pool = Executors.newSingleThreadExecutor()) {
            var base = ModelFactory.createModelSameTerm();
            base.getGraph().add(claim("x", RDF.type.asNode(), "A"));
            var blocked = intercept(() -> {
                entered.countDown();
                try { assertTrue(resume.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return base.getGraph();
            });
            try (var session = new ReasoningSession(graph, base, blocked, normal.context(), Duration.ZERO, Duration.ZERO, java.util.Set.of(term("A")))) {
                var op = pool.submit(() -> session.getTypes(term("x"), EnumerationOptions.defaults()));
                try {
                    assertTrue(entered.await(5, TimeUnit.SECONDS));
                    graph.close();
                } finally { resume.countDown(); }
                assertEquals(List.of(new EnumerationResult.Entry(term("A"), ASSERTED)), op.get(5, TimeUnit.SECONDS).entities());
                assertThrows(IllegalStateException.class, () -> session.getTypes(term("x"), EnumerationOptions.defaults()));
            }
        }
    }

    @Test void combinedFailureRetainsProviderStatusAndIndependentAssertedMetadata() {
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph, QueryScope.semanticUnion(), options)) {
            var base = ModelFactory.createModelSameTerm();
            base.getGraph().add(claim("x", RDF.type.asNode(), "A"));
            var broken = intercept(() -> { throw new IllegalStateException("fixture failure"); });
            try (var session = new ReasoningSession(graph, base, broken, normal.context(), Duration.ZERO, Duration.ZERO, java.util.Set.of(term("A")))) {
                var explorer = new ReasoningAwareExplorer(graph, session);
                var policy = new SemanticExplorationOptions(EnumerationOptions.defaults(), 32, 128, 4, true);
                var result = explorer.explore(EnumerationResult.Operation.TYPES, term("x"), policy);
                assertEquals(EnumerationResult.Status.EXECUTION_FAILURE, result.enumeration().status());
                assertTrue(result.descriptor().isPresent());
                assertTrue(result.evidence().isEmpty());
                assertFalse(result.complete());
                assertEquals(ReasoningSession.State.FAILED, session.state());
            }
        }
    }

    @Test void combinedRequestPreservesAdmittedInventoryWhenParentClosesBeforeAssertedRead() throws Exception {
        var entered = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        try (var graph = ReasoningTestGraph.create(); var normal = engine.open(graph, QueryScope.semanticUnion(), options);
                var pool = Executors.newSingleThreadExecutor()) {
            var base = ModelFactory.createModelSameTerm();
            base.getGraph().add(claim("x", RDF.type.asNode(), "A"));
            var blocked = intercept(() -> {
                entered.countDown();
                try { assertTrue(resume.await(5,TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                return base.getGraph();
            });
            try (var session = new ReasoningSession(graph, base, blocked, normal.context(), Duration.ZERO, Duration.ZERO, java.util.Set.of(term("A")))) {
                var explorer = new ReasoningAwareExplorer(graph, session);
                var policy = new SemanticExplorationOptions(EnumerationOptions.defaults(), 32, 128, 4, true);
                var task = pool.submit(() -> explorer.explore(EnumerationResult.Operation.TYPES, term("x"), policy));
                try {
                    assertTrue(entered.await(5,TimeUnit.SECONDS));
                    graph.close();
                } finally { resume.countDown(); }
                var result = task.get(5,TimeUnit.SECONDS);
                assertEquals(EnumerationResult.Status.COMPLETE, result.enumeration().status());
                assertEquals(SemanticExplorationResult.Status.PARENT_CLOSED, result.metadata().status());
                assertEquals(1, result.evidence().size());
                assertFalse(result.complete());
            }
        }
    }

    private static InfModel intercept(java.util.function.Supplier<org.apache.jena.graph.Graph> getGraph) {
        return (InfModel) Proxy.newProxyInstance(InfModel.class.getClassLoader(),new Class<?>[]{InfModel.class},
                (proxy,method,args) -> switch (method.getName()) {
                    case "getGraph" -> getGraph.get();
                    case "close" -> null;
                    default -> throw new AssertionError(method.getName());
                });
    }
}
