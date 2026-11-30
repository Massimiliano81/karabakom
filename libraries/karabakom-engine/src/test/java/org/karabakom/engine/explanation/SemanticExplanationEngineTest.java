// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explanation;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import org.apache.jena.graph.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.*;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.karabakom.engine.explanation.SemanticExplanation.*;

/** Verifies detached projections against real isolated provider outputs and controlled
 * incomplete observations. Preparations finish before performance sampling. Tests
 * retain only immutable data after disposing the source graph, session and models,
 * and distinguish report, evidence and display limits. No fixture requires network access. */
class SemanticExplanationEngineTest {
    private static final SemanticExplanationEngine ENGINE = new SemanticExplanationEngine();
    private static final Node A = n("A"), B = n("B"), C = n("C"), X = n("x");
    private static final Triple AB = sub(A,B), AC = sub(A,C);
    private static final Duration BUDGET = Duration.ofSeconds(5);

    private static Node n(String local) { return NodeFactory.createURI("urn:t:" + local); }
    private static Triple sub(Node s, Node o) { return Triple.create(s, RDFS.subClassOf.asNode(), o); }
    private static SemanticMatchRequest request(Node a, Node b) {
        return new SemanticMatchRequest(a,b,SemanticMatchRequest.Kind.CLASS,SemanticMatchRequest.Objective.BOTH,
                new SemanticMatchRequest.Options(SemanticMatchRequest.Strategy.ASSERTED_ONLY, ExplorerOptions.defaults(), 8, 0));
    }
    private static ShapeSet shapes(String body) {
        var model = ModelFactory.createDefaultModel();
        try {
            RDFParser.fromString("@prefix sh: <http://www.w3.org/ns/shacl#> . @prefix t: <urn:t:> . " + body,
                    Lang.TTL).parse(model);
            return ShapeSet.copyOf(100, model);
        } finally { model.close(); }
    }

    private static ShapeSet required() {
        return shapes("t:shape sh:targetNode t:x,t:y; sh:property [sh:path (t:p t:q); sh:minCount 1;"
                + " sh:severity sh:Warning; sh:message 'mancante'@it,'missing'@en].");
    }
    private static ValidationResult validate(ShapeSet set, ValidationOptions options) {
        var data = ModelFactory.createDefaultModel();
        try { return new ShaclValidationEngine().validate(data, set, options); }
        finally { data.close(); }
    }

    @ParameterizedTest @EnumSource(EntailmentResult.Status.class)
    void groundStatuses(EntailmentResult.Status status) {
        try (var g = ReasoningTestGraph.create();
             var s = new ReasoningEngine().open(g, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            var original = status == EntailmentResult.Status.ENTAILED ? s.entails(AC)
                    : new EntailmentResult(AC, status, EntailmentResult.Origin.NONE, s.context(), Duration.ZERO, "upstream detail");
            var account = ENGINE.explain(original).observations().getFirst();
            assertEquals(original, ((Ground) account.summary()).result());
            assertEquals(status == EntailmentResult.Status.ENTAILED ? 1 : 0, account.evidence().size());
            if (!account.evidence().isEmpty()) {
                var claim = (Claim) account.evidence().getFirst();
                assertEquals(Optional.of(EntailmentResult.Origin.INFERRED), claim.origin());
                assertTrue(claim.edges().isEmpty());
                assertTrue(account.limitations().stream().anyMatch(l -> l.contains("derivation trace")));
            }
        }
    }

    @Test void pathAndIdentityAfterClosure() throws Exception {
        SemanticMatchResult path, identity;
        SemanticExplorationResult hierarchy;
        try (var graph = ReasoningTestGraph.create();
             var session = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            var matcher = new SemanticMatcher(graph);
            path = matcher.match(request(A,C));
            identity = matcher.match(request(A,A));
            hierarchy = new ReasoningAwareExplorer(graph,session).explore(EnumerationResult.Operation.SUPER_CLASSES,
                    A, SemanticExplorationOptions.defaults());
        }
        var explained = ENGINE.explain(path);
        var w = (Claim) explained.observations().getFirst().evidence().getFirst();
        assertEquals(List.of(AB, sub(B,C)), w.edges());
        assertEquals(AC, w.triple());
        assertTrue(ENGINE.explain(identity).observations().getFirst().evidence().contains(new Identity(A)));
        var evidence = ENGINE.explain(hierarchy).observations().getFirst().evidence();
        assertTrue(evidence.stream().anyMatch(e -> e instanceof Claim c && c.triple().equals(AC)
                && c.kinds().containsAll(List.of(SemanticEvidence.Kind.ASSERTED_PATH, SemanticEvidence.Kind.LOGICAL_ENTAILMENT))));
        assertThrows(UnsupportedOperationException.class, evidence::clear);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var jobs = new ArrayList<Future<ExplanationRenderer.Rendered>>();
            for (int i=0; i<8; i++) jobs.add(pool.submit(() -> ENGINE.render(ENGINE.explain(path))));
            for (var job : jobs) assertEquals(ENGINE.render(explained), job.get());
        }
    }

    @ParameterizedTest @EnumSource(EnumerationResult.Status.class)
    void inventoryCompletion(EnumerationResult.Status status) {
        try (var graph = ReasoningTestGraph.create();
             var session = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            var entries = status == EnumerationResult.Status.RESULT_LIMIT ?
                    List.of(new EnumerationResult.Entry(A, EntailmentResult.Origin.ASSERTED)) : List.<EnumerationResult.Entry>of();
            var r = new EnumerationResult(EnumerationResult.Operation.SUB_CLASSES, B, EnumerationOptions.defaults(), entries,
                    session.context(), Duration.ZERO, 3, 0, status, "inventory detail");
            var o = ENGINE.explain(r).observations().getFirst();
            var summary = (Inventory) o.summary();
            assertEquals(status, summary.enumerationStatus());
            assertEquals(status == EnumerationResult.Status.COMPLETE, summary.sourceComplete());
            assertFalse(o.truncated());
            if (!entries.isEmpty()) assertEquals(AB, ((Claim)o.evidence().getFirst()).triple());
        }
    }

    @Test void shapeAndReportBoundaries() {
        var capture = required();
        var result = validate(capture, ValidationOptions.defaults());
        var o = ENGINE.explain(result, capture).observations().getFirst();
        var v = (Validation) o.summary();
        assertEquals(ValidationResult.Outcome.NON_CONFORMANT, v.outcome());
        assertEquals(2, v.totalFindings());
        var f = (Finding) o.evidence().getFirst();
        assertEquals(result.findings().getFirst(), f.entry());
        assertTrue(f.entry().sourceShape().orElseThrow().isBlank());
        assertTrue(f.entry().path().orElseThrow().contains("/"));
        assertTrue(f.entry().severity().getURI().endsWith("#Warning"));
        assertEquals(2, f.entry().messages().size());
        assertTrue(f.entry().detail().isEmpty());
        assertTrue(f.definition().size() >= 4);
        assertThrows(IllegalArgumentException.class, () -> ENGINE.explain(result, required()));
        var limited = new SemanticExplanationEngine(new SemanticExplanationEngine.Options(1,1,128));
        var part = limited.explain(result,capture);
        assertTrue(part.observations().getFirst().truncated());
        assertTrue(((Finding)part.observations().getFirst().evidence().getFirst()).definitionTruncated());
        var text = limited.render(part);
        assertTrue(text.truncated());
        assertTrue(text.text().length() <= 128);
        assertTrue(text.text().contains("NON_CONFORMANT"));
        var cut = validate(capture, new ValidationOptions(10,100,0,BUDGET,BUDGET));
        var account = ENGINE.explain(cut).observations().getFirst();
        assertFalse(account.truncated());
        assertEquals(ValidationResult.Status.RESULT_LIMIT, ((Validation)account.summary()).execution());
        assertEquals(0, ((Validation)account.summary()).returnedFindings());
        assertEquals(2, ((Validation)account.summary()).totalFindings());
        assertTrue(((Validation)account.summary()).findingsTruncated());
        assertEquals(ValidationResult.Outcome.NON_CONFORMANT, ((Validation)account.summary()).outcome());
    }

    @Test void associationsAndIndependentContexts() {
        var capture = required();
        var type = Optional.of(Triple.create(X, RDF.type.asNode(), A));
        try (var first = ReasoningTestGraph.create(); var second = ReasoningTestGraph.create()) {
            var match = new SemanticMatcher(first).match(request(A,C));
            var failure = validate(capture, new ValidationOptions(1,0,1,BUDGET,BUDGET));
            var combined = ENGINE.explainCombined(match,failure,A,X,type);
            var header = (Validation) combined.observations().getLast().summary();
            assertEquals(ValidationResult.Outcome.UNDETERMINED, header.outcome());
            assertTrue(header.snapshotId().isEmpty());
            assertFalse(combined.association().orElseThrow().observedFocus());
            assertThrows(IllegalArgumentException.class, () -> ENGINE.explainCombined(match,failure,B,X,type));
            assertThrows(IllegalArgumentException.class, () -> ENGINE.explainCombined(match,failure,A,X,Optional.empty()));
            assertThrows(IllegalArgumentException.class, () -> ENGINE.explainCombined(match,failure,A,X,Optional.of(AB)));
            var report = new ShaclValidationEngine().validate(second,QueryScope.semanticUnion(),capture,ValidationOptions.defaults());
            combined = ENGINE.explainCombined(match,report,A,X,type);
            assertTrue(combined.association().orElseThrow().observedFocus());
            var m = (Match) combined.observations().getFirst().summary();
            var v = (Validation) combined.observations().getLast().summary();
            assertNotEquals(m.snapshotId(), v.snapshotId().orElseThrow());
            assertNotEquals(m.request().options().explorer().scope(), v.scope().orElseThrow());
        }
    }

    @Test void optionalReportDetailAndDigestVerification() {
        var capture = required();
        var r = validate(capture, ValidationOptions.defaults());
        var f = r.findings().getFirst();
        var detail = NodeFactory.createBlankNode();
        var withDetail = new ValidationResult.Finding(f.focus(), f.path(), f.value(), f.sourceShape(), f.sourceConstraint(),
                f.constraintComponent(), f.severity(), f.messages(), Optional.of(detail));
        var statement = Triple.create(detail, n("note"), NodeFactory.createLiteralLang("detail","en"));
        // A detached consumer can encounter a report carrying detail that Jena's ordinary
        // node-constraint output omits. Only exported statements may describe that reference.
        var report = new ValidationResult(r.status(), r.outcome(), r.scope(), r.snapshotId(), r.graphs(), r.shapeSetId(),
                "different digest", r.shapePaths(), r.provider(), r.duration(), r.dataTriples(), r.shapeTriples(),
                1, List.of(withDetail), Optional.of(List.of(statement,AB)), Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> ENGINE.explain(report,capture));
        var finding = (Finding) ENGINE.explain(report).observations().getFirst().evidence().getFirst();
        assertEquals(List.of(statement), finding.detailStatements());
        var bounded = new SemanticExplanationEngine(new SemanticExplanationEngine.Options(10,4,1024,0));
        var account = bounded.explain(report).observations().getFirst();
        assertTrue(account.truncated());
        assertTrue(((Finding)account.evidence().getFirst()).detailStatements().isEmpty());
    }

    @Test void failedReverseCheckAndIncompleteEnrichment() {
        try (var graph = ReasoningTestGraph.create();
             var session = new ReasoningEngine().open(graph, QueryScope.ontologyUnion(), ReasoningOptions.defaults())) {
            var request = new SemanticMatchRequest(A,B,SemanticMatchRequest.Kind.CLASS,SemanticMatchRequest.Objective.BOTH,
                    new SemanticMatchRequest.Options(SemanticMatchRequest.Strategy.REASONING_ON_DEMAND,ExplorerOptions.defaults(),0,1));
            var partial = new SemanticMatchResult(request, session.context().snapshotId(),session.context().graphs(),
                    Optional.of(session.context()), Set.of(SemanticMatchResult.Relation.OFFERED_SUBSUMED_BY_REQUIRED),
                    SemanticMatchResult.Assessment.ESTABLISHED, SemanticMatchResult.Assessment.INCOMPLETE,
                    SemanticMatchResult.Availability.EXPECTED_KIND, SemanticMatchResult.Availability.EXPECTED_KIND,
                    List.of(new SemanticMatchResult.Witness(AB,SemanticEvidence.Kind.ASSERTED_EDGE,List.of(AB))),
                    List.of(new EntailmentResult(sub(B,A), EntailmentResult.Status.EXECUTION_FAILURE,
                            EntailmentResult.Origin.NONE,session.context(),Duration.ZERO,"provider failed")),
                    SemanticMatchResult.Completion.EXECUTION_FAILURE,List.of("reverse check failed"),1,1,Duration.ZERO);
            var m = (Match)ENGINE.explain(partial).observations().getFirst().summary();
            assertEquals(SemanticMatchResult.Assessment.ESTABLISHED, m.forward());
            assertEquals(partial.checks(), m.checks());
            var options = SemanticExplorationOptions.defaults();
            var shallow = new SemanticExplorationOptions(options.enumeration(),options.maxQueries(),options.maxRows(),1,false);
            var enriched = new ReasoningAwareExplorer(graph,session).explore(EnumerationResult.Operation.SUPER_CLASSES,A,shallow);
            var inventory = (Inventory) ENGINE.explain(enriched).observations().getFirst().summary();
            assertEquals(SemanticExplorationResult.Status.DEPTH_LIMIT, inventory.paths().orElseThrow().status());
            assertEquals(EnumerationResult.Status.COMPLETE, inventory.enumerationStatus());
            assertFalse(inventory.sourceComplete());
        }
    }

    @Test void assertedMembershipAndRendering() {
        var row = new ConceptRelationship(X,n("p"),NodeFactory.createLiteralLang("line\n<script>","en"),
                ConceptRelationship.Direction.OUTGOING, Optional.of("urn:graph:assertions"));
        var observation = ENGINE.explain(row);
        assertEquals(row, ((Relationship)observation.observations().getFirst().summary()).row());
        var rendered = ENGINE.render(observation).text();
        assertTrue(rendered.contains("@en"));
        assertTrue(rendered.contains("urn:graph:assertions"));
        assertFalse(rendered.contains("line\n<script>"));
    }

    @Test void sampleDetachedOperations() {
        EntailmentResult ground;
        SemanticMatchResult path, match, unknown;
        EnumerationResult inventory;
        try (var graph = ReasoningTestGraph.create();
             var session = new ReasoningEngine().open(graph,QueryScope.ontologyUnion(),ReasoningOptions.defaults())) {
            ground = session.entails(AC);
            var matcher = new SemanticMatcher(graph);
            path = matcher.match(request(A,C));
            match = matcher.match(request(A,B));
            unknown = matcher.match(request(A,n("unknown")));
            inventory = session.getSuperClasses(A,EnumerationOptions.defaults());
        }
        var capture = required();
        var negative = validate(capture,ValidationOptions.defaults());
        var positive = validate(shapes("t:s sh:targetNode t:x."),ValidationOptions.defaults());
        var type = Optional.of(Triple.create(X,RDF.type.asNode(),A));
        var limited = new SemanticExplanationEngine(new SemanticExplanationEngine.Options(1,1,128));
        sample("ground",ENGINE,() -> ENGINE.explain(ground));
        sample("path",ENGINE,() -> ENGINE.explain(path));
        sample("match",ENGINE,() -> ENGINE.explain(match));
        sample("unknown",ENGINE,() -> ENGINE.explain(unknown));
        sample("inventory",ENGINE,() -> ENGINE.explain(inventory));
        sample("conformant",ENGINE,() -> ENGINE.explain(positive));
        sample("findings",ENGINE,() -> ENGINE.explain(negative,capture));
        sample("combined",ENGINE,() -> ENGINE.explainCombined(match,negative,A,X,type));
        sample("limited",limited,() -> limited.explain(negative,capture));
    }

    private static void sample(String name, SemanticExplanationEngine engine, Supplier<SemanticExplanation> action) {
        long[] generation = new long[21], render = new long[21];
        SemanticExplanation e = null;
        ExplanationRenderer.Rendered r = null;
        for (int i=0; i<generation.length; i++) {
            long start = System.nanoTime();
            e = action.get();
            long split = System.nanoTime();
            r = engine.render(e);
            long end = System.nanoTime();
            generation[i] = split-start;
            render[i] = end-split;
        }
        long firstGeneration = generation[0], firstRender = render[0];
        Arrays.sort(generation,1,21);
        Arrays.sort(render,1,21);
        System.out.printf("EXPLANATION %s ns=%d/%d renderNs=%d/%d observations=%d evidence=%d chars=%d limited=%s/%s heap=%d%n",
                name,firstGeneration,(generation[10]+generation[11])/2,firstRender,(render[10]+render[11])/2,
                e.observations().size(),e.observations().stream().mapToInt(o -> o.evidence().size()).sum(),
                r.text().length(),e.observations().stream().anyMatch(Observation::truncated),r.truncated(),
                java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
    }
}
