// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.vocabulary.RDFS;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.ReasoningTestGraph;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.reasoning.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.explorer.SemanticEvidence.Kind.*;
import static org.karabakom.engine.reasoning.EnumerationResult.Operation.*;

/**
 * Scoped integration fixtures exercise actual RDF edges, shortest-path tie breaks,
 * exact origin and cumulative query limits. Tests own each parent and session and
 * verify that detached observations survive disposal. Budget outcomes remain distinct
 * from open-world misses and a missing reverse claim never supplies equivalence.
 */
class ReasoningAwareExplorerTest {
    private static final SemanticExplorationOptions POLICY = SemanticExplorationOptions.defaults();
    private static Node n(String local) { return NodeFactory.createURI("urn:t:"+local); }
    private static Triple edge(String lower, String upper) { return Triple.create(n(lower), RDFS.subClassOf.asNode(), n(upper)); }
    private static SemanticEvidence find(SemanticExplorationResult result, Triple claim) {
        return result.evidence().stream().filter(e -> e.claim().equals(claim)).findFirst().orElseThrow();
    }

    @Test void returnsShortestOrientedWitnessAcrossDiamondAndCycle() {
        try (var graph = ReasoningTestGraph.create(":A rdfs:subClassOf :Z . :Z rdfs:subClassOf :C . :C rdfs:subClassOf :A .", "");
                var s = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            var explorer = new ReasoningAwareExplorer(graph, s);
            var up = explorer.explore(SUPER_CLASSES, n("A"), POLICY);
            assertTrue(up.complete());
            assertEquals(Set.of(ASSERTED_EDGE, LOGICAL_ENTAILMENT), find(up, edge("A","B")).kinds());
            var inferred = find(up, edge("A","C"));
            assertEquals(Set.of(ASSERTED_PATH, LOGICAL_ENTAILMENT), inferred.kinds());
            assertEquals(List.of(edge("A","B"),edge("B","C")), inferred.path());
            var down = explorer.explore(SUB_CLASSES, n("C"), POLICY);
            assertEquals(inferred, find(down, edge("A","C")));
            assertEquals(EntailmentResult.Origin.INFERRED, explorer.check(edge("A","C")).entailment().origin());
            assertTrue(explorer.check(edge("A","A")).evidence().orElseThrow().identicalEndpoints());
            var alias = explorer.explore(EQUIVALENT_CLASSES, n("C"), POLICY);
            assertTrue(alias.complete());
            assertTrue(alias.evidence().stream().anyMatch(e -> e.claim().getObject().equals(n("D")) && e.kinds().contains(ASSERTED_EDGE)));
            s.close();
            assertThrows(IllegalStateException.class, () -> explorer.explore(SUPER_CLASSES,n("A"),POLICY));
            assertEquals(2, inferred.path().size());
        }
    }

    @Test void validatesEffectiveScopeAndSnapshotBeforeExploration() {
        try (var graph = ReasoningTestGraph.create(); var other = ReasoningTestGraph.create();
                var s = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            assertThrows(IllegalArgumentException.class, () -> new ReasoningAwareExplorer(other, s));
            assertThrows(IllegalArgumentException.class, () -> new ReasoningAwareExplorer(graph, s, QueryScope.semanticUnion()));
            assertThrows(IllegalArgumentException.class, () -> new ReasoningAwareExplorer(graph, s, QueryScope.namedGraph("urn:graph:EVIDENCE")));
            var explorer = new ReasoningAwareExplorer(graph, s, QueryScope.namedGraph("urn:graph:ONTOLOGY"));
            assertEquals(EnumerationResult.Status.UNKNOWN_RESOURCE, explorer.explore(TYPES,n("hidden"),POLICY).enumeration().status());
            assertEquals(EnumerationResult.Status.UNKNOWN_RESOURCE, explorer.explore(TYPES,n("x"),POLICY).enumeration().status());
            assertTrue(explorer.check(edge("A","B")).evidence().isPresent());
            assertEquals(EntailmentResult.Status.NOT_ESTABLISHED, explorer.check(edge("B","A")).entailment().status());
            graph.close();
            assertThrows(IllegalStateException.class, () -> explorer.explore(TYPES,n("x"),POLICY));
        }
    }

    @Test void incompleteAssertedSourcesRetainLogicalEntriesAndNativeReasons() {
        try (var graph = ReasoningTestGraph.create(); var s = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            var explorer = new ReasoningAwareExplorer(graph, s);
            var policy = new SemanticExplorationOptions(POLICY.enumeration(), 1, 128, 4, true);
            var partial = explorer.explore(SUPER_CLASSES, n("A"), policy);
            assertEquals(EnumerationResult.Status.COMPLETE, partial.enumeration().status());
            assertFalse(partial.complete());
            assertEquals("QUERY_LIMIT", partial.paths().detail());
            assertEquals("QUERY_LIMIT", partial.metadata().detail());
            assertEquals(1, partial.queries());
            assertEquals(Set.of(LOGICAL_ENTAILMENT), find(partial, edge("A","C")).kinds());
            var shallow = explorer.explore(SUPER_CLASSES, n("A"), new SemanticExplorationOptions(POLICY.enumeration(), 32,128,1,true));
            assertEquals(SemanticExplorationResult.Status.DEPTH_LIMIT, shallow.paths().status());
            assertTrue(shallow.descriptor().isPresent());
            assertFalse(shallow.complete());
            assertTrue(explorer.explore(SUB_CLASSES, n("A"), POLICY).complete());
            assertTrue(explorer.explore(SUB_CLASSES, n("A"), POLICY).evidence().isEmpty());
        }
    }

    @Test void sessionSelectionControlsOriginAndTypeCoverage() {
        try (var graph = ReasoningTestGraph.create(":resident a :A .", ":resident a :C .");
                var narrow = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults());
                var wide = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            var ontology = new ReasoningAwareExplorer(graph, narrow);
            var semantic = new ReasoningAwareExplorer(graph, wide);
            var claim = Triple.create(n("resident"), org.apache.jena.vocabulary.RDF.type.asNode(), n("C"));
            assertEquals(Set.of(LOGICAL_ENTAILMENT), find(ontology.explore(TYPES,n("resident"),POLICY),claim).kinds());
            assertTrue(find(semantic.explore(TYPES,n("resident"),POLICY),claim).kinds().contains(ASSERTED_EDGE));
            var every = new SemanticExplorationOptions(EnumerationOptions.defaults(),32,128,4,false);
            var exhaustive = semantic.explore(TYPES,n("x"),every);
            var local = semantic.explore(TYPES,n("x"),POLICY);
            assertTrue(exhaustive.complete() && local.complete());
            assertTrue(exhaustive.evidence().stream().anyMatch(e -> e.claim().getObject().equals(n("Some"))));
            assertFalse(local.evidence().stream().anyMatch(e -> e.claim().getObject().equals(n("Some"))));
        }
    }

    @Test void retainsUnderlyingIncompleteInventoriesWithoutRestoringDiscardedEntries() {
        try (var graph = ReasoningTestGraph.create(); var s = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            var explorer = new ReasoningAwareExplorer(graph, s);
            for (var expected : List.of(EnumerationResult.Status.RESULT_LIMIT, EnumerationResult.Status.COMPARISON_LIMIT,
                    EnumerationResult.Status.CANDIDATE_LIMIT, EnumerationResult.Status.UNSUPPORTED, EnumerationResult.Status.TIMEOUT)) {
                var e = new EnumerationOptions(expected == EnumerationResult.Status.RESULT_LIMIT ? 1 : 128,
                        expected == EnumerationResult.Status.CANDIDATE_LIMIT ? 1 : 4096,
                        expected == EnumerationResult.Status.COMPARISON_LIMIT ? 1 : 16384,
                        expected == EnumerationResult.Status.TIMEOUT ? Duration.ofNanos(1) : Duration.ofSeconds(5),
                        expected == EnumerationResult.Status.RESULT_LIMIT ? EnumerationOptions.Mode.ALL : EnumerationOptions.Mode.DIRECT,
                        false,false,false);
                var page = explorer.explore(expected == EnumerationResult.Status.UNSUPPORTED ? EQUIVALENT_CLASSES : SUPER_CLASSES,
                        n("A"), new SemanticExplorationOptions(e,32,128,4,false));
                assertFalse(page.complete());
                assertEquals(expected, page.enumeration().status());
                assertEquals(expected == EnumerationResult.Status.RESULT_LIMIT ? 1 : 0, page.evidence().size());
            }
        }
    }
}
