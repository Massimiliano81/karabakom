// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.time.Duration;
import java.util.*;
import org.apache.jena.graph.*;
import org.apache.jena.vocabulary.*;
import org.karabakom.engine.exception.*;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.query.SparqlQueryEngine;
import org.karabakom.engine.reasoning.*;
import static org.karabakom.engine.explorer.SemanticMatchRequest.*;
import static org.karabakom.engine.explorer.SemanticMatchResult.*;
import static org.karabakom.engine.explorer.SemanticMatchResult.Relation.*;
import static org.karabakom.engine.explorer.ExplorerTerms.iri;

/**
 * Compares named schema terms within one published graph. Each match uses a single
 * explorer operation for cumulative query, result-row and time accounting. Pairwise
 * ground checks borrow a prepared session after snapshot and descriptor validation.
 * No transaction spans provider work. Concurrent callers share only immutable configuration
 * and serialize on a borrowed session. Neither snapshot nor session is closed here.
 *
 * <p>Asserted hierarchy witnesses use the explorer's bounded, deterministic frontier
 * traversal and stop on the target. Mutual subsumption or a positive equivalence claim
 * supports equivalence. Missing evidence leaves strictness and incompatibility unknown.
 * Budgets are observational and cannot interrupt arbitrary provider or ARQ work.
 */
public final class SemanticMatcher {
    private final KnowledgeGraph graph;
    private final ConceptExplorer explorer;

    /** Binds matching to a caller-owned published snapshot. */
    public SemanticMatcher(KnowledgeGraph graph) {
        this.graph = Objects.requireNonNull(graph);
        explorer = new ConceptExplorer(new SparqlQueryEngine(graph));
    }

    /** Executes an asserted-only request. */
    public SemanticMatchResult match(SemanticMatchRequest request) { return match(request, null); }

    /** Executes within the requested scope, borrowing the ready session for reasoning strategies. */
    public SemanticMatchResult match(SemanticMatchRequest request, ReasoningSession session) {
        var work = new Work(request);
        if (request.options().strategy() == Strategy.ASSERTED_ONLY) return work.run(null);
        if (session == null) throw new IllegalArgumentException("Reasoning strategy requires a prepared session");
        synchronized (session) {
            if (session.state() != ReasoningSession.State.READY) throw new IllegalStateException("Session is not ready");
            return work.run(session);
        }
    }

    final class Work {
        final long start = System.nanoTime();
        final SemanticMatchRequest request;
        final Options options;
        final ConceptExplorer.Operation op;
        final Node sub, eq;
        final boolean both;
        final EnumSet<Relation> relations = EnumSet.noneOf(Relation.class);
        final Set<Witness> witnesses = new LinkedHashSet<>();
        final List<EntailmentResult> checks = new ArrayList<>();
        final List<String> limits = new ArrayList<>();
        final Map<Node,Availability> availability = new HashMap<>();
        Assessment forward = Assessment.NOT_EVALUATED, reverse = Assessment.NOT_EVALUATED;
        Completion completion = Completion.COMPLETE;
        ReasoningAwareExplorer reasoning;
        boolean assertedBudgetExhausted;

        Work(SemanticMatchRequest request) {
            this.request = request;
            options = request.options();
            op = explorer.new Operation(options.explorer());
            boolean classes = request.kind() == Kind.CLASS;
            sub = classes ? RDFS.subClassOf.asNode() : RDFS.subPropertyOf.asNode();
            eq = classes ? OWL.equivalentClass.asNode() : OWL.equivalentProperty.asNode();
            both = request.objective() == Objective.BOTH;
        }

        SemanticMatchResult run(ReasoningSession session) {
            var scope = options.explorer().scope();
            if (session != null) reasoning = new ReasoningAwareExplorer(graph, session, scope);
            var descriptors = reasoning == null ? graph.readReasoningInput(scope, (selected, ignored) -> selected)
                    : reasoning.selectedGraphs();
            Node a = request.offered(), b = request.required();
            if (a.equals(b)) relations.add(EXACT_IDENTITY);
            try {
                inspectKinds(a,b);
                if (availability.containsValue(Availability.OTHER_KIND)) {
                    limit(Completion.UNSUPPORTED, "Expected resource kind is absent from a referenced term");
                } else if (a.equals(b)) {
                    equivalent();
                } else if (availability.containsValue(Availability.ABSENT)) {
                    forward = Assessment.NOT_ESTABLISHED;
                    if (both) reverse = Assessment.NOT_ESTABLISHED;
                } else {
                    compare(a,b);
                }
                op.check();
            } catch (ConceptExplorerException e) {
                limit(e.reason() == ConceptExplorerException.Reason.DEADLINE ? Completion.TIMEOUT : Completion.PARTIAL, e.reason().name());
            } catch (SparqlQueryException e) {
                limit(switch (e.reason()) {
                    case TIMEOUT -> Completion.TIMEOUT;
                    case LIMIT -> Completion.PARTIAL;
                    default -> Completion.EXECUTION_FAILURE;
                }, e.reason().name());
            } catch (IllegalStateException e) {
                limit(Completion.EXECUTION_FAILURE, e.getMessage());
            }
            if (relations.isEmpty()) relations.add(UNKNOWN);
            return new SemanticMatchResult(request, graph.statistics().snapshotId(), descriptors,
                    Optional.ofNullable(session).map(ReasoningSession::context), relations, forward, reverse,
                    availability.getOrDefault(a, Availability.UNCHECKED), availability.getOrDefault(b, Availability.UNCHECKED),
                    List.copyOf(witnesses), checks, completion, limits, op.queryCount(), op.rowCount(),
                    Duration.ofNanos(System.nanoTime()-start));
        }

        void inspectKinds(Node a, Node b) {
            String kind = switch (request.kind()) {
                case OBJECT_PROPERTY -> "EXISTS { ?s a owl:ObjectProperty }";
                case DATATYPE_PROPERTY -> "EXISTS { ?s a owl:DatatypeProperty }";
                case CLASS -> """
                        (EXISTS { ?s a owl:Class } || EXISTS { ?s a rdfs:Class }
                        || EXISTS { ?s rdfs:subClassOf|owl:equivalentClass ?o }
                        || EXISTS { ?o rdfs:subClassOf|owl:equivalentClass|rdf:type|rdfs:domain|rdfs:range ?s })""";
            };
            String values = iri(a.getURI()) + (a.equals(b) ? "" : " " + iri(b.getURI()));
            var rows = op.select("PREFIX owl: <" + OWL.NS + "> PREFIX rdfs: <" + RDFS.uri + "> PREFIX rdf: <" + RDF.uri
                    + "> SELECT ?s (" + kind + " AS ?ok) ((EXISTS { ?s ?p ?o } || EXISTS { ?o ?s ?v }"
                    + " || EXISTS { ?x ?p ?s }) AS ?seen) WHERE { VALUES ?s { " + values + " } }");
            for (var row : rows) availability.put(row.get("s"), truth(row,"ok") ? Availability.EXPECTED_KIND
                    : truth(row,"seen") ? Availability.OTHER_KIND : Availability.ABSENT);
        }

        boolean truth(Map<String,Node> row, String key) { return Boolean.TRUE.equals(row.get(key).getLiteralValue()); }

        void compare(Node a, Node b) {
            var claims = new ArrayList<>(List.of(Triple.create(a,eq,b), Triple.create(b,eq,a), Triple.create(a,sub,b)));
            if (both) claims.add(Triple.create(b,sub,a));
            StringBuilder query = new StringBuilder("SELECT ");
            for (int i=0; i<claims.size(); i++) {
                var t = claims.get(i);
                query.append("(EXISTS { ").append(iri(t.getSubject().getURI())).append(" ")
                        .append(iri(t.getPredicate().getURI())).append(" ").append(iri(t.getObject().getURI()))
                        .append(" } AS ?v").append(i).append(") ");
            }
            var row = op.select(query + " WHERE {}").getFirst();
            for (int i=0; i<claims.size(); i++) if (truth(row,"v"+i)) {
                var t = claims.get(i);
                witnesses.add(new Witness(t, SemanticEvidence.Kind.ASSERTED_EDGE, List.of(t)));
                positive(t);
            }
            direction(a,b,false);
            if (both) direction(b,a,true);
            boolean always = options.strategy() == Strategy.REASONING_ALWAYS;
            if (reasoningAvailable() && (always || !relations.contains(EQUIVALENT)
                    && (both || forward != Assessment.ESTABLISHED))) {
                ground(Triple.create(a,eq,b));
            }
        }

        void direction(Node a, Node b, boolean backwards) {
            Relation relation = backwards ? REQUIRED_SUBSUMED_BY_OFFERED : OFFERED_SUBSUMED_BY_REQUIRED;
            Triple claim = Triple.create(a,sub,b);
            if (!relations.contains(relation)) {
                assess(backwards, Assessment.NOT_ESTABLISHED);
                if (options.pathDepth() > 0) searchPath(claim, backwards);
            }
            if (reasoning == null) return;
            if (options.strategy() == Strategy.REASONING_ALWAYS || !relations.contains(relation)) {
                if (!relations.contains(relation)) assess(backwards, Assessment.INCOMPLETE);
                if (reasoningAvailable()) ground(claim);
            }
        }

        void searchPath(Triple claim, boolean backwards) {
            var parents = new HashMap<String,String>();
            var bounds = new HierarchyOptions(options.pathDepth(), Integer.MAX_VALUE, options.explorer().maxRows(),
                    PageRequest.defaults());
            var a = claim.getSubject();
            var b = claim.getObject();
            assess(backwards, Assessment.INCOMPLETE);
            if (assertedBudgetExhausted) return;
            try {
                var traversal = explorer.traverse(op, a.getURI(), false, bounds, parents, sub.getURI(), b.getURI());
                if (parents.containsKey(b.getURI())) {
                    var path = new LinkedList<Triple>();
                    for (Node end = b; !end.equals(a); ) {
                        Node previous = NodeFactory.createURI(parents.get(end.getURI()));
                        path.addFirst(Triple.create(previous, sub, end));
                        end = previous;
                    }
                    witnesses.add(new Witness(claim, SemanticEvidence.Kind.ASSERTED_PATH, path));
                    positive(claim);
                } else if (traversal.complete()) assess(backwards, Assessment.NOT_ESTABLISHED);
                else limit(Completion.PARTIAL, "DEPTH_LIMIT " + claim);
            } catch (ConceptExplorerException e) {
                if (e.reason() == ConceptExplorerException.Reason.DEADLINE) throw e;
                assertedBudgetExhausted = true;
                limit(Completion.PARTIAL, e.reason() + " " + claim);
            } catch (SparqlQueryException e) {
                if (e.reason() != SparqlQueryException.Reason.LIMIT) throw e;
                assertedBudgetExhausted = true;
                limit(Completion.PARTIAL, e.reason() + " " + claim);
            }
        }

        boolean reasoningAvailable() {
            return reasoning != null && checks.stream().noneMatch(r -> r.status() == EntailmentResult.Status.EXECUTION_FAILURE);
        }

        void ground(Triple claim) {
            long remaining = op.check();
            if (checks.size() >= options.maxReasoningCalls()) {
                limit(Completion.PARTIAL, "REASONING_CALL_LIMIT " + claim);
                incomplete(claim);
                return;
            }
            observe(reasoning.check(claim, Duration.ofNanos(remaining)).entailment());
        }

        // Apply a detached observation without allowing a failed check to erase another witness.
        void observe(EntailmentResult result) {
            checks.add(result);
            Triple claim = result.claim();
            boolean backwards = claim.getSubject().equals(request.required());
            switch (result.status()) {
                case ENTAILED -> {
                    witnesses.add(new Witness(claim, SemanticEvidence.Kind.LOGICAL_ENTAILMENT, List.of()));
                    positive(claim);
                }
                case NOT_ESTABLISHED -> {
                    if (claim.getPredicate().equals(sub) && (backwards ? reverse : forward) != Assessment.ESTABLISHED)
                        assess(backwards, Assessment.NOT_ESTABLISHED);
                }
                case TIMEOUT, EXECUTION_FAILURE, UNSUPPORTED -> {
                    var status = switch (result.status()) {
                        case TIMEOUT -> Completion.TIMEOUT;
                        case EXECUTION_FAILURE -> Completion.EXECUTION_FAILURE;
                        default -> Completion.UNSUPPORTED;
                    };
                    limit(status, result.status() + " " + claim + " " + result.detail());
                    incomplete(claim);
                }
            }
        }

        void incomplete(Triple claim) {
            boolean equivalence = claim.getPredicate().equals(eq);
            if (forward != Assessment.ESTABLISHED && (equivalence || claim.getSubject().equals(request.offered())))
                forward = Assessment.INCOMPLETE;
            if (both && reverse != Assessment.ESTABLISHED && (equivalence || claim.getSubject().equals(request.required())))
                reverse = Assessment.INCOMPLETE;
        }
        void positive(Triple claim) {
            if (claim.getPredicate().equals(eq)) equivalent();
            else {
                boolean backwards = claim.getSubject().equals(request.required());
                relations.add(backwards ? REQUIRED_SUBSUMED_BY_OFFERED : OFFERED_SUBSUMED_BY_REQUIRED);
                assess(backwards,Assessment.ESTABLISHED);
                if (forward == Assessment.ESTABLISHED && reverse == Assessment.ESTABLISHED) equivalent();
            }
        }

        void equivalent() {
            relations.add(EQUIVALENT);
            relations.add(OFFERED_SUBSUMED_BY_REQUIRED);
            forward = Assessment.ESTABLISHED;
            if (both) {
                relations.add(REQUIRED_SUBSUMED_BY_OFFERED);
                reverse = Assessment.ESTABLISHED;
            }
        }

        void assess(boolean backwards, Assessment value) {
            if (backwards) reverse = value;
            else forward = value;
        }

        void limit(Completion status, String detail) {
            if (completion == Completion.COMPLETE || completion == Completion.PARTIAL) completion = status;
            limits.add(detail);
        }
    }
}
