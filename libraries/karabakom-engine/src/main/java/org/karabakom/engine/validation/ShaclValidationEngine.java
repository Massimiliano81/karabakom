// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.validation;

import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import org.apache.jena.graph.*;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.shacl.ShaclValidator;
import org.apache.jena.shacl.ValidationReport;
import org.apache.jena.shacl.validation.ReportEntry;
import org.apache.jena.sparql.path.PathWriter;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.query.QueryScope;
import static org.karabakom.engine.validation.ValidationResult.*;
import static org.karabakom.engine.validation.ValidationResult.Status.*;

/** Validates explicitly selected asserted RDF with Apache Jena SHACL. Each synchronous
 * call owns its temporary graphs and parsed shapes. Graph-backed input is captured in
 * one read transaction, which ends before parsing and validation. The caller owns all
 * supplied resources. Independent requests may run concurrently. This trusted-process
 * API observes deadlines after synchronous work and returns an undetermined outcome on
 * incomplete execution. It provides neither inference nor admission policy. */
public final class ShaclValidationEngine {
    /** Immutable SHACL predicate local names admitted by the trusted local profile.
     * Structural checks and additional restrictions on SELECT queries also apply. */
    public static Set<String> profilePredicates() { return ShapeProfile.PREDICATES; }
    private final java.util.function.BiFunction<org.apache.jena.shacl.Shapes, Graph, ValidationReport> validator;

    /** Creates a stateless entry point using the installed Jena SHACL validator. */
    public ShaclValidationEngine() { this((shapes, graph) -> ShaclValidator.get().validate(shapes, graph)); }

    // Keep provider failure and cleanup observable without changing process-wide Jena state.
    ShaclValidationEngine(java.util.function.BiFunction<org.apache.jena.shacl.Shapes, Graph, ValidationReport> validator) {
        this.validator = validator;
    }
    /** Copies a stable caller-owned model. The caller must exclude mutation and closure
     * while the engine reads it and supply its transaction when the model requires one. */
    public ValidationResult validate(Model data, ShapeSet shapes, ValidationOptions options) {
        Objects.requireNonNull(data);
        return new Run(shapes, options, null, null).execute(run -> {
            var it = data.getGraph().find();
            try { it.forEachRemaining(run::add); }
            finally { it.close(); }
        });
    }

    /** Copies the exact scoped asserted union. Closure after capture permits the
     * admitted operation to finish. Invalid scope and lifecycle failures are reported. */
    public ValidationResult validate(KnowledgeGraph graph, QueryScope scope, ShapeSet shapes, ValidationOptions options) {
        Objects.requireNonNull(scope);
        return new Run(shapes, options, scope, graph.statistics().snapshotId()).execute(run ->
                graph.readScopedInput(scope, (selected, view) -> {
                    run.graphs = selected;
                    view.forEach(Node.ANY, Node.ANY, Node.ANY, run::add);
                    return null;
                }));
    }

    static void release(ValidationReport report) {
        // Jena can return a process-wide success singleton.
        if (report != ValidationReport.reportConformsTrue()) report.getModel().close();
    }

    private static final class Stop extends RuntimeException {
        final Status status;
        Stop(Status status, String reason) { super(reason); this.status = status; }
    }

    private final class Run {
        final ShapeSet source;
        final ValidationOptions options;
        final QueryScope scope;
        final UUID snapshot;
        final long start = System.nanoTime();
        List<GraphDescriptor> graphs = List.of();
        Graph data;
        Optional<List<Triple>> export = Optional.empty();

        Run(ShapeSet source, ValidationOptions options, QueryScope scope, UUID snapshot) {
            this.source = Objects.requireNonNull(source);
            this.options = Objects.requireNonNull(options);
            this.scope = scope;
            this.snapshot = snapshot;
        }

        void add(Triple triple) {
            check(start, options.preparationBudget());
            if (data.size() >= options.maxDataTriples() && !data.contains(triple))
                throw new Stop(INPUT_LIMIT, "Data triple limit exceeded");
            data.add(triple);
        }

        void check(long since, Duration budget) {
            if (Thread.currentThread().isInterrupted() || System.nanoTime() - since >= budget.toNanos())
                throw new Stop(TIMEOUT, "Interrupted or elapsed time budget exhausted");
        }

        ValidationResult execute(Consumer<Run> copy) {
            data = GraphMemFactory.createDefaultGraph();
            var shapeGraph = GraphMemFactory.createDefaultGraph();
            try {
                if (source.size() > options.maxShapeTriples()) throw new Stop(INPUT_LIMIT, "Shape triple limit exceeded");
                if (scope != null && scope.kind() == QueryScope.Kind.DATASET)
                    throw new Stop(UNSUPPORTED, "DATASET requires an explicit graph selection");
                copy.accept(this);
                for (var triple : source.triples()) {
                    check(start, options.preparationBudget());
                    shapeGraph.add(triple);
                }
                org.apache.jena.shacl.Shapes shapes;
                try { shapes = ShapeProfile.parse(source, shapeGraph); }
                catch (UnsupportedOperationException e) { throw new Stop(UNSUPPORTED, e.getMessage()); }
                catch (RuntimeException e) { throw new Stop(INVALID_SHAPES, e.toString()); }
                check(start, options.preparationBudget());
                long validationStart = System.nanoTime();
                check(validationStart, options.validationBudget());
                var report = validator.apply(shapes, data);
                try {
                    check(validationStart, options.validationBudget());
                    var outcome = report.conforms() ? Outcome.CONFORMANT : Outcome.NON_CONFORMANT;
                    int total = report.getEntries().size();
                    var retained = findings(report, options.maxFindings());
                    boolean exportLimited = options.maxReportTriples() > 0
                            && report.getGraph().size() > options.maxReportTriples();
                    if (options.maxReportTriples() > 0 && !exportLimited) {
                        var triples = report.getGraph().find();
                        try { export = Optional.of(triples.toList()); }
                        finally { triples.close(); }
                    }
                    check(validationStart, options.validationBudget());
                    boolean limited = retained.size() < total;
                    return result(limited || exportLimited ? RESULT_LIMIT : COMPLETE, outcome, total, retained,
                            exportLimited ? "Report export exceeds triple limit" : limited ? "Finding inventory truncated" : null);
                } finally { release(report); }
            } catch (Stop e) {
                return result(e.status, Outcome.UNDETERMINED, 0, List.of(), e.getMessage());
            } catch (RuntimeException e) {
                return result(EXECUTION_FAILURE, Outcome.UNDETERMINED, 0, List.of(), e.toString());
            } finally { shapeGraph.close(); data.close(); }
        }

        ValidationResult result(Status status, Outcome outcome, int total, List<Finding> findings, String reason) {
            return new ValidationResult(status, outcome, Optional.ofNullable(scope), Optional.ofNullable(snapshot),
                    graphs, source.id(), source.digest(), source.paths(), "Apache Jena SHACL " + org.apache.jena.Jena.VERSION,
                    Duration.ofNanos(System.nanoTime() - start), data.size(), source.size(), total, findings,
                    outcome == Outcome.UNDETERMINED ? Optional.empty() : export, Optional.ofNullable(reason));
        }
    }

    private static List<Finding> findings(ValidationReport report, int limit) {
        if (limit == 0) return List.of();
        var order = Comparator.comparing(Finding::toString);
        var retained = new PriorityQueue<Finding>(order.reversed());
        for (var entry : report.getEntries()) {
            var candidate = finding(entry);
            if (retained.size() < limit) retained.add(candidate);
            else if (order.compare(candidate, retained.element()) < 0) {
                retained.remove();
                retained.add(candidate);
            }
        }
        return retained.stream().sorted(order).toList();
    }

    private static Finding finding(ReportEntry entry) {
        return new Finding(entry.focusNode(), Optional.ofNullable(entry.resultPath()).map(PathWriter::asString),
                Optional.ofNullable(entry.value()), Optional.ofNullable(entry.source()), Optional.ofNullable(entry.sourceConstraint()),
                entry.sourceConstraintComponent(),
                entry.severity().level(), entry.messages().stream().sorted(Comparator.comparing(Node::toString)).toList(),
                Optional.ofNullable(entry.detail()));
    }
}
