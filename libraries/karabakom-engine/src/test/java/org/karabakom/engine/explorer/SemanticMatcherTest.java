// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.explorer.SemanticMatchRequest.*;
import static org.karabakom.engine.explorer.SemanticMatchRequest.Strategy.*;
import static org.karabakom.engine.explorer.SemanticMatchResult.*;
import static org.karabakom.engine.explorer.SemanticMatchResult.Relation.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import org.apache.jena.graph.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.explanation.*;
import org.karabakom.engine.query.*;
import org.karabakom.engine.reasoning.*;

/**
 * Exercises pairwise admission, directional evidence and cumulative budgets against a
 * fresh isolated snapshot. Fixtures include implicit classes and typed properties.
 * Each test owns its graph and sessions. Detached values survive disposal, and
 * incomplete reverse operations preserve previously established forward claims.
 */
class SemanticMatcherTest {
    final KnowledgeGraph graph = ReasoningTestGraph.create("""
            :p a owl:ObjectProperty . :q a owl:ObjectProperty . :r a owl:ObjectProperty . :alias a owl:ObjectProperty .
            :num a owl:DatatypeProperty ; rdfs:subPropertyOf :value . :value a owl:DatatypeProperty .
            :X rdfs:subClassOf :Y . :Y rdfs:subClassOf :X . :Z a owl:Class .
            """, ":Only a owl:Class .");
    final SemanticMatcher matcher = new SemanticMatcher(graph);
    final ExplorerOptions explorer = ExplorerOptions.defaults();
    static Node n(String s) { return NodeFactory.createURI("urn:t:"+s); }
    @AfterEach void close() { graph.close(); }

    SemanticMatchRequest req(String a,String b,Kind kind, Objective objective, Strategy strategy,int depth,int calls) {
        return new SemanticMatchRequest(n(a),n(b),kind,objective,new Options(strategy,explorer,depth,calls));
    }

    @ParameterizedTest @CsvSource({
        "A,B,CLASS,ASSERTED_EDGE", "A,C,CLASS,ASSERTED_PATH", "p,q,OBJECT_PROPERTY,ASSERTED_EDGE",
        "p,r,OBJECT_PROPERTY,ASSERTED_PATH", "num,value,DATATYPE_PROPERTY,ASSERTED_EDGE"})
    void assertedHierarchy(String a,String b,Kind kind,SemanticEvidence.Kind evidence) {
        var result = matcher.match(req(a,b,kind,Objective.BOTH,ASSERTED_ONLY,10,0));
        assertEquals(Completion.COMPLETE,result.completion(),result::toString);
        assertEquals(Assessment.ESTABLISHED,result.forward());
        assertEquals(Assessment.NOT_ESTABLISHED,result.reverse());
        assertFalse(result.relationships().contains(EQUIVALENT));
        var w = result.evidence().getFirst();
        assertEquals(evidence,w.kind());
        assertEquals(n(a),w.path().getFirst().getSubject());
        assertEquals(n(b),w.path().getLast().getObject());
        if (evidence == SemanticEvidence.Kind.ASSERTED_PATH)
            assertEquals(w.path().getFirst().getObject(), w.path().getLast().getSubject());
        assertTrue(result.checks().isEmpty());
    }

    @ParameterizedTest @CsvSource({"D,C,CLASS","alias,r,OBJECT_PROPERTY","X,Y,CLASS"})
    void equivalence(String a,String b,Kind kind) {
        var result = matcher.match(req(a,b,kind,Objective.BOTH,ASSERTED_ONLY,5,0));
        assertTrue(result.relationships().contains(EQUIVALENT),result::toString);
        var explained = new SemanticExplanationEngine().explain(result).observations().getFirst();
        assertEquals(a.equals("X"), ((SemanticExplanation.Match)explained.summary()).witnessedMutualSubsumption());
        if (!a.equals("X")) assertEquals(n(b),result.evidence().getFirst().claim().getSubject());
        else assertEquals(2,result.evidence().size());
    }

    @Test void identityAndAvailability() {
        var id = matcher.match(req("Only","Only",Kind.CLASS,Objective.BOTH,ASSERTED_ONLY,4,0));
        assertEquals(Availability.ABSENT,id.offeredAvailability());
        assertTrue(id.relationships().contains(EXACT_IDENTITY));
        var miss = matcher.match(req("missing","other",Kind.CLASS,Objective.BOTH,ASSERTED_ONLY,4,0));
        assertEquals(java.util.Set.of(UNKNOWN),miss.relationships());
    }

    @Test void validatesKindsAndTerms() {
        assertEquals(Completion.UNSUPPORTED,matcher.match(req("p","A",Kind.CLASS,Objective.BOTH,ASSERTED_ONLY,4,0)).completion());
        for (Node bad : List.of(Node.ANY,NodeFactory.createBlankNode(),NodeFactory.createVariable("v"),NodeFactory.createURI("relative")))
            assertThrows(IllegalArgumentException.class,()->new SemanticMatchRequest(bad,n("A"),Kind.CLASS,Objective.BOTH,
                    new Options(ASSERTED_ONLY,explorer,1,0)));
    }

    @Test void reasoningPolicyAndDetachedEvidence() {
        var q = req("A","B",Kind.CLASS,Objective.DIRECTIONAL,REASONING_ON_DEMAND,0,3);
        assertThrows(IllegalArgumentException.class,()->matcher.match(q));
        SemanticMatchResult result;
        try (var session = new ReasoningEngine().open(graph,explorer.scope(),ReasoningOptions.defaults())) {
            assertTrue(matcher.match(q,session).checks().isEmpty());
            result = matcher.match(req("A","C",Kind.CLASS,Objective.DIRECTIONAL,REASONING_ON_DEMAND,0,1),session);
            assertEquals(1,result.checks().size());
            assertEquals(Assessment.NOT_EVALUATED,result.reverse());
            assertTrue(result.evidence().getFirst().path().isEmpty());
            var forced = matcher.match(req("A","B",Kind.CLASS,Objective.BOTH,REASONING_ALWAYS,0,3),session);
            assertEquals(3,forced.checks().size());
            assertEquals(2,forced.evidence().size());
            var eq = matcher.match(req("X","Y",Kind.CLASS,Objective.BOTH,REASONING_ALWAYS,0,3),session);
            assertEquals(EntailmentResult.Origin.INFERRED,eq.checks().getLast().origin());
        }
        graph.close();
        assertEquals(Assessment.ESTABLISHED,result.forward());
        assertEquals("OWL_MICRO",result.context().orElseThrow().profile());
    }

    @Test void aggregateLimitsRetainForwardEvidence() {
        var q = req("A","B",Kind.CLASS,Objective.BOTH,REASONING_ON_DEMAND,0,0);
        try (var session = new ReasoningEngine().open(graph,explorer.scope(),ReasoningOptions.defaults())) {
            var result = matcher.match(q,session);
            assertEquals(Completion.PARTIAL,result.completion());
            assertEquals(Assessment.ESTABLISHED,result.forward());
            assertEquals(Assessment.INCOMPLETE,result.reverse());
        }
        var budget = new ExplorerOptions(explorer.scope(),List.of(),QueryOptions.defaults(),2,100);
        var result = matcher.match(new SemanticMatchRequest(n("A"),n("B"),Kind.CLASS,Objective.BOTH,new Options(ASSERTED_ONLY,budget,3,0)));
        assertEquals(2,result.assertedQueries());
        assertEquals(Completion.PARTIAL,result.completion());
        assertEquals(Assessment.ESTABLISHED,result.forward());
    }

    @Test void timeoutDoesNotEraseForwardCompatibility() {
        try (var session = new ReasoningEngine().open(graph,explorer.scope(),
                new ReasoningOptions(1000,Duration.ofSeconds(10),Duration.ofNanos(1)))) {
            var result = matcher.match(req("A","B",Kind.CLASS,Objective.BOTH,REASONING_ON_DEMAND,0,3),session);
            assertEquals(Completion.TIMEOUT,result.completion());
            assertEquals(Assessment.ESTABLISHED,result.forward());
            assertEquals(EntailmentResult.Status.TIMEOUT,result.checks().getFirst().status());
            var engine = new SemanticExplanationEngine(new SemanticExplanationEngine.Options(0,0,4096));
            var explanation = engine.explain(result);
            var match = (SemanticExplanation.Match) explanation.observations().getFirst().summary();
            assertEquals(Assessment.ESTABLISHED, match.forward());
            assertEquals(Assessment.INCOMPLETE, match.reverse());
            assertEquals(result.checks(), match.checks());
            assertTrue(explanation.observations().getFirst().truncated());
            assertTrue(engine.render(explanation).text().contains("TIMEOUT"));
        }
    }

    @Test void validatesScopeSnapshotAndLifecycle() {
        var q = req("A","A",Kind.CLASS,Objective.BOTH,REASONING_ALWAYS,0,0);
        try (var other = ReasoningTestGraph.create();
             var foreign = new ReasoningEngine().open(other,explorer.scope(),ReasoningOptions.defaults());
             var wide = new ReasoningEngine().open(graph,QueryScope.semanticUnion(),ReasoningOptions.defaults())) {
            assertThrows(IllegalArgumentException.class,()->matcher.match(q,foreign));
            assertThrows(IllegalArgumentException.class,()->matcher.match(q,wide));
            wide.close();
            assertThrows(IllegalStateException.class,()->matcher.match(q,wide));
        }
        graph.close();
        assertThrows(IllegalStateException.class,()->matcher.match(req("A","A",Kind.CLASS,Objective.BOTH,ASSERTED_ONLY,0,0)));
    }

    @Test void reverseOnlyIsInsufficient() {
        var result = matcher.match(req("C","A",Kind.CLASS,Objective.BOTH,ASSERTED_ONLY,8,0));
        assertEquals(Assessment.NOT_ESTABLISHED,result.forward());
        assertEquals(Assessment.ESTABLISHED,result.reverse());
        assertEquals(java.util.Set.of(REQUIRED_SUBSUMED_BY_OFFERED),result.relationships());
    }

    @Test void reportsDepthAndRowLimits() {
        var depth = matcher.match(req("A","C",Kind.CLASS,Objective.DIRECTIONAL,ASSERTED_ONLY,1,0));
        assertEquals(Completion.PARTIAL,depth.completion());
        assertEquals(Assessment.INCOMPLETE,depth.forward());
        var bounded = new ExplorerOptions(explorer.scope(),List.of(),QueryOptions.defaults(),100,1);
        var result = matcher.match(new SemanticMatchRequest(n("A"),n("C"),Kind.CLASS,Objective.BOTH,
                new Options(ASSERTED_ONLY,bounded,8,0)));
        assertEquals(Completion.PARTIAL,result.completion());
        assertEquals(1,result.assertedQueries());
    }

    @Test void explicitSelectionMatchesEquivalentUnionAndRejectsExcludedGraphs() {
        try (var session = new ReasoningEngine().open(graph,explorer.scope(),ReasoningOptions.defaults())) {
            var selected = explorer.withScope(QueryScope.namedGraph("urn:graph:ONTOLOGY"));
            var q = new SemanticMatchRequest(n("A"),n("B"),Kind.CLASS,Objective.BOTH,new Options(REASONING_ON_DEMAND,selected,0,3));
            assertEquals(session.context().graphs(),matcher.match(q,session).graphs());
            for (var scope : List.of(QueryScope.dataset(),QueryScope.namedGraph("urn:graph:EVIDENCE"),
                    QueryScope.namedGraph("urn:graph:DIAGNOSTICS"))) {
                var bad = new SemanticMatchRequest(n("A"),n("B"),Kind.CLASS,Objective.BOTH,
                        new Options(ASSERTED_ONLY,explorer.withScope(scope),0,0));
                assertThrows(IllegalArgumentException.class,()->matcher.match(bad));
            }
        }
    }
    @Test void unsupportedReverseObservationLeavesEstablishedForwardIntact() {
        // Named subsumption is qualified in OWL Micro. Exercise the reducer directly
        // with a detached unsupported observation instead of weakening provider admission.
        var q = req("A","B",Kind.CLASS,Objective.BOTH,REASONING_ALWAYS,0,3);
        try (var session = new ReasoningEngine().open(graph,explorer.scope(),ReasoningOptions.defaults())) {
            var work = matcher.new Work(q);
            var sub = org.apache.jena.vocabulary.RDFS.subClassOf.asNode();
            work.observe(session.entails(Triple.create(n("A"),sub,n("B"))));
            work.observe(new EntailmentResult(Triple.create(n("B"),sub,n("A")),EntailmentResult.Status.UNSUPPORTED,
                    EntailmentResult.Origin.NONE,session.context(),Duration.ZERO,"Synthetic unsupported direction"));
            assertEquals(Completion.UNSUPPORTED,work.completion);
            assertEquals(Assessment.ESTABLISHED,work.forward);
            assertEquals(Assessment.INCOMPLETE,work.reverse);
            assertEquals(2,work.checks.size());
        }
    }
    @Test void concurrentSharedSession() throws Exception {
        var q = req("A","C",Kind.CLASS,Objective.DIRECTIONAL,REASONING_ON_DEMAND,0,1);
        try (var session = new ReasoningEngine().open(graph,explorer.scope(),ReasoningOptions.defaults());
             var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(()->matcher.match(q,session));
            var second = pool.submit(()->matcher.match(q,session));
            assertEquals(Assessment.ESTABLISHED,first.get().forward());
            assertEquals(first.get().relationships(),second.get().relationships());
        }
    }
}
