// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.reasoning;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Set;
import java.util.List;
import java.util.TreeSet;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.rdf.model.InfModel;
import org.apache.jena.vocabulary.*;
import static org.karabakom.engine.reasoning.EnumerationResult.Operation.*;
import static org.karabakom.engine.reasoning.EnumerationResult.Status.*;

/**
 * Per-admission scratch space. The session monitor protects both borrowed graphs
 * for the entire request. Anchored lookups enumerate positive rows, then check class
 * positions in the detached input to exclude provider vocabulary and anonymous terms.
 * Directness compares the complete observed set before any output cap. A missing
 * reverse relationship distinguishes observed groups only within this rule regime.
 * Counters and deadlines bound application work between synchronous provider calls.
 */
final class NamedExploration {
    private static final Node SUB = RDFS.subClassOf.asNode(), EQ = OWL.equivalentClass.asNode(),
            TYPE = RDF.type.asNode(), ANY = Node.ANY;
    private final EnumerationResult.Operation operation;
    private final Node resource;
    private final EnumerationOptions options;
    private final ReasoningContext context;
    private final long start = System.nanoTime();
    private final long budget;
    private Graph base, view;
    private int examined, comparisons;
    private final TreeSet<Node> candidates = new TreeSet<>(Comparator.comparing(Node::getURI));

    NamedExploration(EnumerationResult.Operation operation, Node resource, EnumerationOptions options, ReasoningContext context) {
        this.operation = operation;
        this.resource = resource;
        this.options = options;
        this.context = context;
        budget = Math.min(options.budget().toNanos(), context.options().operationBudget().toNanos());
    }

    static void indexClassTerms(Set<Node> classes, org.apache.jena.graph.Triple triple) {
        var s = triple.getSubject();
        var p = triple.getPredicate();
        var o = triple.getObject();
        boolean hierarchy = p.equals(SUB) || p.equals(EQ);
        if (s.isURI() && (hierarchy || p.equals(TYPE) && (o.equals(OWL.Class.asNode()) || o.equals(RDFS.Class.asNode()))))
            classes.add(s);
        if (o.isURI() && (hierarchy || p.equals(TYPE) || p.equals(RDFS.domain.asNode()) || p.equals(RDFS.range.asNode())))
            classes.add(o);
    }

    EnumerationResult run(Graph asserted, InfModel inferred, Set<Node> classes) {
        try {
            checkTime();
            if (!resource.isURI() || operation == EQUIVALENT_CLASSES && options.mode() == EnumerationOptions.Mode.DIRECT)
                throw new Stop(UNSUPPORTED);
            base = asserted;
            boolean known = operation == TYPES ? occurs(resource) : classes.contains(resource);
            if (!known) throw new Stop(UNKNOWN_RESOURCE);
            view = inferred.getGraph();
            boolean reverse = operation == SUB_CLASSES;
            Node predicate = operation == TYPES ? TYPE : operation == EQUIVALENT_CLASSES ? EQ : SUB;
            if (operation == TYPES && options.typeCoverage() == EnumerationOptions.TypeCoverage.LOCAL_PREMISES) {
                localTypes(classes);
            } else if (operation == TYPES) {
                for (Node n : classes) {
                    examine();
                    if (eligible(n) && view.contains(resource, TYPE, n)) candidates.add(n);
                }
            } else {
                collect(predicate, reverse, false, classes);
                if (operation == EQUIVALENT_CLASSES) collect(SUB, false, true, classes);
            }
            var intermediates = new ArrayList<Node>();
            if (options.mode() == EnumerationOptions.Mode.DIRECT) {
                for (Node n : candidates) {
                    checkTime();
                    // Peers of the requested class cannot intervene between it and another class.
                    if (operation == TYPES || !(reverse ? subsumes(resource, n) : subsumes(n, resource)))
                        intermediates.add(n);
                }
            }
            var entries = new ArrayList<EnumerationResult.Entry>();
            var status = COMPLETE;
            for (var n : candidates) {
                checkTime();
                if (indirect(n, intermediates, reverse)) continue;
                if (entries.size() == options.maxResults()) {
                    status = RESULT_LIMIT;
                    break;
                }
                boolean exact = base.contains(reverse ? n : resource, predicate, reverse ? resource : n);
                entries.add(new EnumerationResult.Entry(n, exact ? EntailmentResult.Origin.ASSERTED : EntailmentResult.Origin.INFERRED));
            }
            return finished(status, entries, "");
        } catch (Stop stop) {
            return finished(stop.status, List.of(), stop.status.name());
        }
    }

    private boolean indirect(Node n, List<Node> intermediates, boolean reverse) {
        for (Node m : intermediates) {
            if (m.equals(n)) continue;
            Node lower = reverse ? n : m, upper = reverse ? m : n;
            if (subsumes(lower, upper) && !subsumes(upper, lower)) return true;
        }
        return false;
    }

    private void examine() {
        checkTime();
        if (examined == options.maxCandidates()) throw new Stop(CANDIDATE_LIMIT);
        examined++;
    }

    private void localTypes(Set<Node> classes) {
        var seeds = new java.util.HashSet<Node>();
        for (boolean outgoing : List.of(true, false)) {
            var properties = new java.util.HashSet<Node>();
            var edges = base.find(outgoing ? resource : ANY, ANY, outgoing ? ANY : resource);
            try {
                while (edges.hasNext()) {
                    examine();
                    var edge = edges.next();
                    if (outgoing && edge.getPredicate().equals(TYPE)) seeds.add(edge.getObject());
                    else properties.add(edge.getPredicate());
                }
            } finally { edges.close(); }
            for (Node p : properties) {
                var supers = new java.util.HashSet<Node>();
                supers.add(p);
                objects(view, p, RDFS.subPropertyOf.asNode(), supers);
                for (Node sup : supers)
                    objects(base, sup, outgoing ? RDFS.domain.asNode() : RDFS.range.asNode(), seeds);
            }
        }
        var possible = new java.util.HashSet<>(seeds);
        for (Node seed : seeds) objects(view, seed, SUB, possible);
        for (Node n : possible) {
            checkTime();
            if (classes.contains(n) && eligible(n) && view.contains(resource, TYPE, n)) candidates.add(n);
        }
    }

    private void objects(Graph graph, Node subject, Node predicate, Set<Node> output) {
        checkTime();
        var rows = graph.find(subject, predicate, ANY);
        try {
            while (rows.hasNext()) {
                examine();
                output.add(rows.next().getObject());
            }
        } finally { rows.close(); }
    }

    private void collect(Node predicate, boolean reverse, boolean mutual, Set<Node> classes) {
        checkTime();
        var rows = view.find(reverse ? ANY : resource, predicate, reverse ? resource : ANY);
        try {
            while (rows.hasNext()) {
                examine();
                var triple = rows.next();
                Node n = reverse ? triple.getSubject() : triple.getObject();
                if (!classes.contains(n) || !eligible(n)) continue;
                if (!mutual || subsumes(n, resource)) candidates.add(n);
            }
        } finally { rows.close(); }
    }

    private boolean occurs(Node n) {
        return base.contains(n, ANY, ANY) || base.contains(ANY, ANY, n);
    }

    private boolean eligible(Node n) {
        if (!options.includeSelf() && resource.equals(n)) return false;
        if (n.equals(OWL.Thing.asNode())) return options.includeThing();
        if (n.equals(OWL.Nothing.asNode())) return options.includeNothing();
        String iri = n.getURI();
        return !(iri.startsWith(RDF.uri) || iri.startsWith(RDFS.uri) || iri.startsWith(OWL.NS)
                || iri.startsWith(XSD.NS));
    }

    private boolean subsumes(Node lower, Node upper) {
        checkTime();
        if (comparisons == options.maxComparisons()) throw new Stop(COMPARISON_LIMIT);
        comparisons++;
        return view.contains(lower, SUB, upper);
    }

    private void checkTime() {
        if (System.nanoTime() - start >= budget) throw new Stop(TIMEOUT);
    }

    EnumerationResult failure(RuntimeException failure) {
        return finished(EXECUTION_FAILURE, List.of(), failure.getClass().getSimpleName());
    }

    private EnumerationResult finished(EnumerationResult.Status status, List<EnumerationResult.Entry> entries, String detail) {
        long elapsed = System.nanoTime() - start;
        if (elapsed >= budget && status != EXECUTION_FAILURE) {
            status = TIMEOUT;
            entries = List.of();
            detail = "Operation exceeded its observational deadline";
        }
        return new EnumerationResult(operation, resource, options, entries, context, Duration.ofNanos(elapsed),
                examined, comparisons, status, detail);
    }

    private static final class Stop extends RuntimeException {
        final EnumerationResult.Status status;
        Stop(EnumerationResult.Status status) {
            super(null, null, false, false);
            this.status = status;
        }
    }
}
