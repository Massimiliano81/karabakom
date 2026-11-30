// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import org.apache.jena.Jena;
import org.apache.jena.graph.Node;
import org.apache.jena.rdf.model.InfModel;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.reasoner.rulesys.OWLMicroReasonerFactory;
import org.karabakom.engine.graph.KnowledgeGraph;
import org.karabakom.engine.query.QueryScope;

/**
 * Opens independent OWL Micro discovery sessions for a caller-owned immutable graph.
 * Each open copies exactly the admitted RDF union in one READ transaction. Binding and
 * preparation run synchronously on the detached input after that transaction ends.
 * The engine has no cache, workers or closeable resources. Callers bound concurrent opens
 * and close their sessions. Preparation never follows imports or invokes OWL validation.
 */
public final class ReasoningEngine {
    /** Creates a stateless coordinator. No graph or inference model is allocated. */
    public ReasoningEngine() {}

    /** Returns the named discovery forms qualified for this sole provider. */
    public Map<ReasoningCapabilities.Form, ReasoningCapabilities.Level> capabilities() {
        return ReasoningCapabilities.qualifiedForms();
    }

    /** Opens a ready session or releases the entire partial input and inference view on failure. */
    public ReasoningSession open(KnowledgeGraph graph, QueryScope scope, ReasoningOptions options) {
        Objects.requireNonNull(graph);
        Objects.requireNonNull(scope);
        Objects.requireNonNull(options);
        long start = System.nanoTime();
        long budget = options.preparationBudget().toNanos();
        var asserted = ModelFactory.createModelSameTerm();
        var classes = new java.util.HashSet<Node>();
        classes.add(org.apache.jena.vocabulary.OWL.Thing.asNode());
        classes.add(org.apache.jena.vocabulary.OWL.Nothing.asNode());
        InfModel inferred = null;
        boolean transferred = false;
        try {
            var descriptors = graph.readReasoningInput(scope, (selected, view) -> {
                view.forEach(Node.ANY, Node.ANY, Node.ANY, triple -> {
                    checkBudget(start, budget);
                    if (asserted.size() >= options.maxAssertedTriples())
                        throw new ReasoningException(ReasoningException.Reason.INPUT_LIMIT,
                                "Reasoning input exceeds the distinct triple limit", null);
                    asserted.getGraph().add(triple);
                    NamedExploration.indexClassTerms(classes, triple);
                });
                return selected;
            });
            long copied = System.nanoTime();
            checkBudget(start, budget);
            var factory = OWLMicroReasonerFactory.theInstance();
            try {
                inferred = ModelFactory.createInfModel(factory.create(null), asserted);
                inferred.prepare();
            } catch (RuntimeException e) {
                throw new ReasoningException(ReasoningException.Reason.PROVIDER_FAILURE,
                        "OWL Micro initialization failed", e);
            }
            checkBudget(start, budget);
            if (graph.isClosed()) throw new IllegalStateException("Knowledge graph closed during preparation");
            var context = new ReasoningContext(graph.statistics().snapshotId(), scope, descriptors, options,
                    "OWL_MICRO", factory.getURI(), Jena.VERSION);
            var session = new ReasoningSession(graph, asserted, inferred, context, Duration.ofNanos(copied-start),
                    Duration.ofNanos(System.nanoTime()-copied), classes);
            transferred = true;
            return session;
        } finally {
            if (!transferred) {
                try { if (inferred != null) inferred.close(); }
                finally { asserted.close(); }
            }
        }
    }

    private static void checkBudget(long start, long budget) {
        if (System.nanoTime()-start >= budget)
            throw new ReasoningException(ReasoningException.Reason.PREPARATION_TIMEOUT,
                    "Reasoning preparation exceeded its observational deadline", null);
    }
}
