// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.graph.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.query.*;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.*;

/** Exercises publication, independent snapshots and caller/session ownership using
 * a one-triple local catalog fixture. The facade introduces no graph replacement or
 * transaction beyond delegated reads. Historical RDF results and explanations remain
 * usable across closure; provider allocations still belong to their caller. */
class SemanticEngineTest {
    private static final SemanticEngineConfiguration CONFIG = new SemanticEngineConfiguration(
            "https://example.test/ontology","catalog/simple.xml","catalog/facade-sources.json");

    @Test void bootstrapFailures() {
        assertThrows(IllegalArgumentException.class, () -> new SemanticEngineConfiguration("relative","x","y"));
        assertThrows(IllegalArgumentException.class, () -> new SemanticEngineConfiguration("urn:x","../catalog","y"));
        assertThrows(IllegalArgumentException.class, () -> new SemanticEngineConfiguration("urn:x","x","https://example.org/sources"));
        for (var bad : List.of(new SemanticEngineConfiguration("urn:missing",CONFIG.catalogResource(),CONFIG.sourcesResource()),
                new SemanticEngineConfiguration(CONFIG.rootIri(),"missing.xml",CONFIG.sourcesResource()),
                new SemanticEngineConfiguration(CONFIG.rootIri(),CONFIG.catalogResource(),"missing.json"),
                new SemanticEngineConfiguration(CONFIG.rootIri(),CONFIG.catalogResource(),SemanticEngineConfiguration.defaults().sourcesResource()))) {
            assertThrows(RuntimeException.class, () -> SemanticEngine.open(bad));
        }
        try (var engine = SemanticEngine.open(CONFIG)) {
            assertEquals(1, engine.statistics().graph().documentCount());
            assertEquals(1, engine.statistics().allGraphUnionTriples());
        }
    }

    @Test void closeAndDetachedOwnership() {
        var data = ModelFactory.createDefaultModel();
        try (var engine = SemanticEngine.open(CONFIG);
             var session = engine.openSession(QueryScope.ontologyUnion(),ReasoningOptions.defaults());
             var result = (RdfQueryResult)engine.sparql().execute("CONSTRUCT WHERE { ?s ?p ?o }")) {
            var claim = Triple.create(NodeFactory.createURI("urn:x"),RDF.type.asNode(),NodeFactory.createURI("urn:Class"));
            var historical = session.entails(claim);
            var query = engine.sparql();
            var capture = ShapeSet.copyOf(1,data);
            assertEquals(ValidationResult.Status.INVALID_SHAPES, engine.validate(data,capture,ValidationOptions.defaults()).status());
            engine.close();
            engine.close();
            assertTrue(engine.isClosed());
            assertThrows(IllegalStateException.class, engine::concepts);
            assertThrows(IllegalStateException.class, () -> query.execute("ASK {}"));
            assertThrows(IllegalStateException.class, () -> session.entails(claim));
            assertThrows(IllegalStateException.class, () -> engine.validate(data,capture,ValidationOptions.defaults()));
            assertEquals(ReasoningSession.State.READY,session.state());
            assertFalse(data.isClosed());
            assertEquals(1,result.model().size());
            assertEquals(historical.status().name(),engine.explanations().explain(historical).observations().getFirst().summary().status());
        } finally { data.close(); }
    }

    @Test void snapshotIsolationAndConcurrency() throws Exception {
        try (var first = SemanticEngine.open(CONFIG); var second = SemanticEngine.open(CONFIG);
             var session = first.openSession(QueryScope.ontologyUnion(),ReasoningOptions.defaults());
             var pool = Executors.newFixedThreadPool(2)) {
            var n = NodeFactory.createURI(CONFIG.rootIri());
            var req = new SemanticMatchRequest(n,n,SemanticMatchRequest.Kind.CLASS,SemanticMatchRequest.Objective.BOTH,
                    new SemanticMatchRequest.Options(SemanticMatchRequest.Strategy.ASSERTED_ONLY,ExplorerOptions.defaults(),0,0));
            assertThrows(IllegalArgumentException.class, () -> second.explore(session));
            assertThrows(IllegalArgumentException.class, () -> second.match(req,session));
            var historical = first.match(req);
            assertTrue(historical.checks().isEmpty());
            assertEquals("COMPLETE",second.explanations().explain(historical).observations().getFirst().summary().status());
            var jobs = new ArrayList<Future<Boolean>>();
            for (int i=0; i<4; i++) jobs.add(pool.submit(() -> ((AskQueryResult)first.sparql().execute("ASK { ?s ?p ?o }")).answer()));
            for (var job : jobs) assertTrue(job.get(10,TimeUnit.SECONDS));
            first.close();
            assertEquals("COMPLETE",second.explanations().explain(historical).observations().getFirst().summary().status());
        }
    }
}
