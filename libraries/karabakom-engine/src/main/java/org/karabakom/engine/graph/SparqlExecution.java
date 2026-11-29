// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.sparql.algebra.Algebra;
import org.apache.jena.sparql.algebra.OpVisitorBase;
import org.apache.jena.sparql.algebra.op.OpService;
import org.apache.jena.sparql.algebra.op.OpOrder;
import org.apache.jena.sparql.algebra.op.OpGroup;
import org.apache.jena.sparql.algebra.walker.Walker;
import org.apache.jena.sparql.core.*;
import org.apache.jena.sparql.core.describe.DescribeBNodeClosureFactory;
import org.apache.jena.sparql.core.describe.DescribeHandlerRegistry;
import org.apache.jena.sparql.exec.QueryExec;
import org.apache.jena.sparql.exec.QueryExecDatasetBuilder;
import org.apache.jena.sparql.expr.*;
import org.apache.jena.sparql.expr.aggregate.AggCustom;
import org.apache.jena.sparql.function.FunctionRegistry;
import org.apache.jena.sparql.function.StandardFunctions;
import org.apache.jena.sparql.graph.GraphUnionRead;
import org.apache.jena.sparql.graph.GraphWrapper;
import org.apache.jena.sparql.graph.GraphZero;
import org.apache.jena.sparql.pfunction.PropertyFunctionRegistry;
import org.apache.jena.sparql.service.ServiceExecutorRegistry;
import org.apache.jena.sparql.util.Context;
import org.apache.jena.update.UpdateFactory;
import org.karabakom.engine.exception.SparqlQueryException;
import org.karabakom.engine.exception.SparqlQueryException.Reason;
import org.karabakom.engine.query.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Package-private ARQ integration inside the snapshot's protection boundary.
 * Preparation uses native SPARQL 1.1 parsing and walks unoptimized algebra,
 * including expressions and aggregate arguments, before any evaluation. Execution
 * borrows graph references only within KnowledgeGraph's READ transaction; the
 * scoped link dataset is not storage and must never be closed (it borrows graphs).
 * Only detached result values leave this class. Per-query contexts do not mutate
 * global ARQ configuration. The embedding JVM and Jena implementation remain trusted.
 */
final class SparqlExecution {
    private static final Logger LOG = LoggerFactory.getLogger(SparqlExecution.class);

    /** Validated per-call state; the mutable Jena query is never exposed or shared. */
    record Prepared(Query query, QueryScope scope, QueryOptions options, Context context, Duration parsing) { }

    private SparqlExecution() { }

    /** Parses and validates before a transaction is acquired; no dataset or resource access occurs. */
    static Prepared prepare(String text, QueryScope scope, QueryOptions options) {
        Objects.requireNonNull(scope);
        Objects.requireNonNull(options);
        if (text == null || text.isBlank()) { throw failure(Reason.SYNTAX, "Query text must not be empty"); }
        if (text.length() > options.maxQueryLength()) { throw failure(Reason.LIMIT, "Query input length exceeded"); }
        long start = System.nanoTime();
        Query query;
        try { query = QueryFactory.create(text, Syntax.syntaxSPARQL_11); }
        catch (QueryParseException invalid) {
            boolean update = false;
            try { UpdateFactory.create(text, Syntax.syntaxSPARQL_11); update = true; }
            catch (QueryParseException ignored) { /* Preserve the query parser's original diagnostic. */ }
            throw new SparqlQueryException(update ? Reason.UNSUPPORTED : Reason.SYNTAX,
                    update ? "SPARQL Update is not supported" : "Invalid SPARQL 1.1 query", invalid);
        }
        if (!(query.isSelectType() || query.isAskType() || query.isConstructType() || query.isDescribeType())) {
            throw failure(Reason.UNSUPPORTED, "Unsupported query form");
        }
        if (query.hasDatasetDescription()) { throw failure(Reason.PROHIBITED, "FROM and FROM NAMED are prohibited"); }

        // Build a private standard registry, then retain only native XSD casts.
        // isRegistered avoids FunctionRegistry.get's dynamic Java class-loading fallback.
        var functions = new FunctionRegistry();
        StandardFunctions.loadStdDefs(functions);
        var remove = new ArrayList<String>();
        functions.keys().forEachRemaining(iri -> { if (!iri.startsWith("http://www.w3.org/2001/XMLSchema#")) { remove.add(iri); } });
        remove.forEach(functions::remove);
        var policy = new Policy(functions);
        Walker.walk(Algebra.compile(query), policy, policy.expressions);

        if (query.isDescribeType()) {
            // Jena 5.5.0 ignores local describe registries. Fail closed on host customization.
            var handlers = DescribeHandlerRegistry.get().handlers();
            int count = 0;
            while (handlers.hasNext()) {
                if (handlers.next().getClass() != DescribeBNodeClosureFactory.class) {
                    throw failure(Reason.PROHIBITED, "Custom DESCRIBE handlers are prohibited");
                }
                count++;
            }
            if (count != 1) { throw failure(Reason.PROHIBITED, "Native DESCRIBE handler configuration is required"); }
        }
        var context = new Context();
        FunctionRegistry.set(context, functions);
        PropertyFunctionRegistry.set(context, new PropertyFunctionRegistry());
        ServiceExecutorRegistry.set(context, new ServiceExecutorRegistry());
        context.set(ARQ.httpServiceAllowed, false);
        context.set(ARQ.enablePropertyFunctions, false);
        context.set(ARQ.spillToDiskThreshold, Long.MAX_VALUE);
        context.set(ARQ.symLogExec, org.apache.jena.sparql.mgt.Explain.InfoLevel.NONE);
        return new Prepared(query, scope, options, context, Duration.ofNanos(System.nanoTime() - start));
    }

    /** Creates a non-copying, scope-restricted dataset view and consumes ARQ results within the caller's transaction. */
    static QueryResult execute(Dataset dataset, List<String> available, Prepared prepared) {
        return execute(dataset, available, prepared, QueryExecDatasetBuilder::build);
    }

    /** Package-local creation seam permits deterministic cancellation and cleanup tests using real ARQ executions. */
    static QueryResult execute(Dataset dataset, List<String> available, Prepared prepared,
            java.util.function.Function<QueryExecDatasetBuilder, QueryExec> factory) {
        var scope = prepared.scope();
        List<String> names = switch (scope.kind()) {
            case ONTOLOGY_UNION, SEMANTIC_UNION, DATASET -> available;
            case NAMED_GRAPH, SELECTED_GRAPHS -> scope.graphIris();
        };
        if (!available.containsAll(names)) { throw failure(Reason.SCOPE, "Unknown named graph in query scope"); }
        var nodes = names.stream().map(NodeFactory::createURI).toList();
        var source = dataset.asDatasetGraph();
        var defaultGraph = scope.kind() == QueryScope.Kind.DATASET ? source.getDefaultGraph()
                : new GraphUnionRead(source, nodes);
        var links = new DatasetGraphMapLink(defaultGraph);
        for (Node name : nodes) { links.addGraph(name, source.containsGraph(name) ? source.getGraph(name) : GraphZero.instance()); }
        links.getContext().putAll(prepared.context());
        var view = new DatasetGraphReadOnly(links);
        long start = System.nanoTime();
        var deadline = new Deadline(start, prepared.options().timeout().toNanos());
        var query = prepared.query();
        try (var execution = factory.apply(QueryExec.newBuilder().dataset(view).query(query).context(prepared.context())
                .timeout(prepared.options().timeout().toMillis(), TimeUnit.MILLISECONDS))) {
            QueryResult result;
            if (query.isSelectType()) {
                var rows = new ArrayList<java.util.Map<String, Node>>();
                var cursor = execution.select();
                var variables = cursor.getResultVars().stream().map(Var::getVarName).toList();
                while (cursor.hasNext()) {
                    deadline.check();
                    if (rows.size() == prepared.options().maxSelectRows()) { throw failure(Reason.LIMIT, "SELECT row limit exceeded"); }
                    var binding = cursor.next();
                    var row = new LinkedHashMap<String, Node>();
                    for (String variable : variables) {
                        Node value = binding.get(Var.alloc(variable));
                        if (value != null) { row.put(variable, value); }
                    }
                    rows.add(row);
                }
                deadline.check();
                result = new SelectQueryResult(variables, rows, statistics(prepared, start, rows.size(), 0));
            } else if (query.isAskType()) {
                boolean answer = execution.ask();
                deadline.check();
                result = new AskQueryResult(answer, statistics(prepared, start, 0, 0));
            } else {
                var model = ModelFactory.createDefaultModel();
                try {
                    var bounded = new GraphWrapper(model.getGraph()) {
                        @Override public void add(Triple triple) {
                            deadline.check();
                            if (!get().contains(triple) && get().size() >= prepared.options().maxRdfTriples()) {
                                throw failure(Reason.LIMIT, "RDF result triple limit exceeded");
                            }
                            super.add(triple);
                        }
                    };
                    if (query.isConstructType()) { execution.construct(bounded); }
                    else { execution.describe(bounded); }
                    deadline.check();
                    result = new RdfQueryResult(model, statistics(prepared, start, 0, model.size()));
                } catch (RuntimeException | Error failure) { model.close(); throw failure; }
            }
            LOG.debug("Completed {} query in scope {} in {} ms", result.statistics().form(), scope.kind(),
                    result.statistics().executionDuration().toMillis());
            return result;
        } catch (QueryCancelledException cancelled) {
            throw new SparqlQueryException(Reason.TIMEOUT, "Query execution timed out", cancelled);
        } catch (SparqlQueryException failure) { throw failure; }
        catch (RuntimeException failure) {
            throw new SparqlQueryException(Reason.EXECUTION, "ARQ query execution failed", failure);
        }
    }

    /** Records combined execution/materialization time because ARQ evaluates lazily. */
    private static QueryExecutionStatistics statistics(Prepared prepared, long start, long rows, long triples) {
        String form = prepared.query().isSelectType() ? "SELECT" : prepared.query().isAskType() ? "ASK"
                : prepared.query().isConstructType() ? "CONSTRUCT" : "DESCRIBE";
        return new QueryExecutionStatistics(form, prepared.scope(), prepared.parsing(),
                Duration.ofNanos(System.nanoTime() - start), rows, triples);
    }

    /**
     * Completes Jena's algebra walk for ORDER BY and GROUP BY/aggregate expressions.
     * In 5.5.0 Walker deliberately leaves these to transformation visitors. Walking
     * only graph patterns would miss side effects in projection and ordering.
     */
    private static final class Policy extends OpVisitorBase {
        private final FunctionRegistry functions;
        private final ExprVisitorBase expressions = new ExprVisitorBase() {
            @Override public void visit(ExprFunctionN function) {
                if (function instanceof E_Function && !functions.isRegistered(function.getFunctionIRI())) {
                    throw failure(Reason.PROHIBITED, "Extension functions are prohibited");
                }
            }
            @Override public void visit(ExprAggregator expression) {
                if (expression.getAggregator() instanceof AggCustom) {
                    throw failure(Reason.PROHIBITED, "Custom aggregates are prohibited");
                }
                Walker.walk(expression.getAggregator().getExprList(), Policy.this, this);
            }
        };
        Policy(FunctionRegistry functions) { this.functions = functions; }
        @Override public void visit(OpService service) { throw failure(Reason.PROHIBITED, "SERVICE is prohibited"); }
        @Override public void visit(OpOrder order) {
            order.getConditions().forEach(condition -> Walker.walk(condition.getExpression(), this, expressions));
        }
        @Override public void visit(OpGroup group) {
            Walker.walk(group.getGroupVars(), this, expressions);
            group.getAggregators().forEach(expression -> expressions.visit(expression));
        }
    }

    /** Complements native cancellation during RDF insertion, including DESCRIBE's post-query phase. */
    record Deadline(long start, long budget) {
        void check() { check(System.nanoTime()); }
        void check(long now) {
            if (now - start >= budget) { throw failure(Reason.TIMEOUT, "Query execution timed out"); }
        }
    }

    private static SparqlQueryException failure(Reason reason, String message) {
        return new SparqlQueryException(reason, message, null);
    }
}
