// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;
import java.util.List;
import org.apache.jena.graph.*;
import org.apache.jena.vocabulary.OWL;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.graph.ReasoningTestGraph;
import org.karabakom.engine.query.QueryScope;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.reasoning.EntailmentResult.Origin.*;
import static org.karabakom.engine.reasoning.EnumerationOptions.Mode.*;
import static org.karabakom.engine.reasoning.EnumerationResult.Status.*;

/**
 * Exercises the production session boundary with a diamond, a cycle and multiple
 * individual types split across eligible graph roles. Each fixture owns its graph
 * and checks detached, ordered entries. Tiny work limits force incomplete outcomes
 * independently of provider speed. These tests qualify observed OWL Micro behavior.
 */
class NamedExplorationTest {
    private static final String SCHEMA = """
            :Leaf rdfs:subClassOf :Left, :Right, :Top .
            :Left rdfs:subClassOf :Top, :Peer . :Peer rdfs:subClassOf :Left .
            :Right rdfs:subClassOf :Top . :Top rdfs:subClassOf owl:Thing .
            owl:Nothing rdfs:subClassOf :Leaf .
            """;
    private static final EnumerationOptions ALL_OPTIONS = EnumerationOptions.defaults();
    private static EnumerationOptions options(EnumerationOptions.Mode mode, int results, int rows, int comparisons) {
        return new EnumerationOptions(results, rows, comparisons, Duration.ofSeconds(5), mode, false, false, false);
    }
    private static final EnumerationOptions DIRECT_OPTIONS = options(DIRECT, 128, 4096, 16384);
    private static Node n(String local) { return NodeFactory.createURI("urn:t:"+local); }
    private static List<String> names(EnumerationResult result) {
        assertEquals(COMPLETE, result.status());
        return result.entities().stream().map(e -> e.entity().getURI().substring(6)).toList();
    }
    private static EnumerationResult.Entry entry(String local, EntailmentResult.Origin origin) {
        return new EnumerationResult.Entry(n(local), origin);
    }

    @Test void reducesDiamondAgainstAllObservedGroupsInBothDirections() {
        try (var graph = ReasoningTestGraph.create(SCHEMA, "");
                var s = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            assertEquals(List.of("Left","Peer","Right","Top"), names(s.getSuperClasses(n("Leaf"), ALL_OPTIONS)));
            assertEquals(List.of("Left","Peer","Right"), names(s.getSuperClasses(n("Leaf"), DIRECT_OPTIONS)));
            var down = s.getSubClasses(n("Top"), DIRECT_OPTIONS);
            assertEquals(List.of("Left","Peer","Right"), names(down));
            assertTrue(down.entities().contains(entry("Left", ASSERTED)));
            assertTrue(down.entities().contains(entry("Peer", INFERRED)));
            assertEquals(List.of("Leaf","Left","Peer","Right"), names(s.getSubClasses(n("Top"), ALL_OPTIONS)));
            assertEquals(List.of("Leaf","Peer"), names(s.getSubClasses(n("Left"), DIRECT_OPTIONS)));
            assertEquals(List.of("Peer","Top"), names(s.getSuperClasses(n("Left"), DIRECT_OPTIONS)));
            assertEquals(List.of(), names(s.getSubClasses(n("Leaf"), ALL_OPTIONS)));
            var specials = new EnumerationOptions(128, 4096, 16384, Duration.ofSeconds(5), ALL, true, true, true);
            assertTrue(s.getSuperClasses(n("Top"), specials).entities().contains(new EnumerationResult.Entry(OWL.Thing.asNode(), ASSERTED)));
            assertTrue(s.getSubClasses(n("Leaf"), specials).entities().contains(new EnumerationResult.Entry(OWL.Nothing.asNode(), ASSERTED)));
            assertTrue(s.getSuperClasses(n("Left"), specials).entities().contains(entry("Left", INFERRED)));
        }
    }

    @Test void distinguishesOrientedEquivalenceAndMutualSubsumption() {
        try (var graph = ReasoningTestGraph.create(SCHEMA, "");
                var s = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            assertEquals(List.of(entry("D", ASSERTED)), s.getEquivalentClasses(n("C"), ALL_OPTIONS).entities());
            assertEquals(List.of(entry("C", INFERRED)), s.getEquivalentClasses(n("D"), ALL_OPTIONS).entities());
            assertEquals(List.of(entry("Peer", INFERRED)), s.getEquivalentClasses(n("Left"), ALL_OPTIONS).entities());
            assertEquals(UNSUPPORTED, s.getEquivalentClasses(n("Left"), DIRECT_OPTIONS).status());
            assertEquals(UNKNOWN_RESOURCE, s.getEquivalentClasses(n("absent"), ALL_OPTIONS).status());
        }
    }

    @Test void retainsSpecificTypesAndScopeLocalOrigins() {
        try (var graph = ReasoningTestGraph.create(SCHEMA, ":x a :Left, :Right .");
                var s = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            var types = s.getTypes(n("x"), ALL_OPTIONS);
            assertTrue(types.entities().containsAll(List.of(entry("A", ASSERTED), entry("Left", ASSERTED),
                    entry("Dom", INFERRED), entry("Peer", INFERRED), entry("Top", INFERRED))));
            assertTrue(s.getTypes(n("y"), ALL_OPTIONS).entities().contains(entry("Ran", INFERRED)));
            var direct = s.getTypes(n("x"), DIRECT_OPTIONS);
            assertTrue(direct.entities().containsAll(List.of(entry("A", ASSERTED), entry("Peer", INFERRED), entry("Right", ASSERTED))));
            assertFalse(direct.entities().contains(entry("Top", INFERRED)));
            for (var scope : List.of(QueryScope.ontologyUnion(), QueryScope.namedGraph("urn:graph:ONTOLOGY"))) {
                try (var isolated = new ReasoningEngine().open(graph, scope, ReasoningOptions.defaults())) {
                    assertEquals(UNKNOWN_RESOURCE, isolated.getTypes(n("x"), ALL_OPTIONS).status());
                }
            }
            try (var selected = new ReasoningEngine().open(graph, QueryScope.selectedGraphs(List.of("urn:graph:ASSERTIONS",
                    "urn:graph:ONTOLOGY")), ReasoningOptions.defaults())) {
                assertEquals(types.entities(), selected.getTypes(n("x"), ALL_OPTIONS).entities());
            }
        }
    }

    @Test void returnsOnlyDeterministicPrefixesOrExplicitWorkLimits() {
        try (var graph = ReasoningTestGraph.create(SCHEMA, "");
                var s = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            var first = s.getSuperClasses(n("Leaf"), options(DIRECT, 1, 100, 100));
            assertEquals(RESULT_LIMIT, first.status());
            assertEquals(List.of(entry("Left", ASSERTED)), first.entities());
            var rows = s.getSuperClasses(n("Leaf"), options(DIRECT, 1, 1, 100));
            assertEquals(CANDIDATE_LIMIT, rows.status());
            assertEquals(1, rows.examinedCandidates());
            var work = s.getSuperClasses(n("Leaf"), options(DIRECT, 1, 100, 1));
            assertEquals(COMPARISON_LIMIT, work.status());
            assertEquals(1, work.comparisons());
            assertTrue(rows.entities().isEmpty() && work.entities().isEmpty());
            var tiny = new EnumerationOptions(1, 1, 1, Duration.ofNanos(1), ALL, false, false, false);
            assertEquals(TIMEOUT, s.getTypes(n("x"), tiny).status());
            assertSame(s.context(), first.context());
            s.close();
            assertThrows(UnsupportedOperationException.class, () -> first.entities().clear());
            assertThrows(IllegalStateException.class, () -> s.getTypes(n("x"), ALL_OPTIONS));
        }
    }

    @Test void excludedExactTypeDoesNotOverrideInferredOrigin() {
        try (var graph = ReasoningTestGraph.create(":resident a :A .", ":resident a :C .");
                var ontology = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults());
                var semantic = new ReasoningEngine().open(graph, QueryScope.semanticUnion(), ReasoningOptions.defaults())) {
            assertTrue(ontology.getTypes(n("resident"), ALL_OPTIONS).entities().contains(entry("C", INFERRED)));
            assertTrue(semantic.getTypes(n("resident"), ALL_OPTIONS).entities().contains(entry("C", ASSERTED)));
            var local = new EnumerationOptions(128, 4096, 16384, Duration.ofSeconds(5), ALL, false, false, false,
                    EnumerationOptions.TypeCoverage.LOCAL_PREMISES);
            assertTrue(semantic.getTypes(n("x"), local).entities().contains(entry("Dom", INFERRED)));
            assertTrue(semantic.getTypes(n("y"), local).entities().contains(entry("Ran", INFERRED)));
            assertTrue(semantic.getTypes(n("x"), ALL_OPTIONS).entities().contains(entry("Some", INFERRED)));
            assertFalse(semantic.getTypes(n("x"), local).entities().contains(entry("Some", INFERRED)));
        }
    }

    @Test void rejectsInvalidAndExcessiveAllowances() {
        assertThrows(IllegalArgumentException.class, () -> options(ALL, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> options(ALL, 4097, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> options(ALL, 1, 65537, 1));
        assertThrows(IllegalArgumentException.class, () -> options(ALL, 1, 1, 262145));
        assertThrows(IllegalArgumentException.class, () -> new EnumerationOptions(1, 1, 1, Duration.ofSeconds(61),
                ALL, false, false, false));
    }
}
