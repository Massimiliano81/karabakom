// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.*;
import org.apache.jena.rdf.model.Model;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.catalog.OntologyCatalog;
import org.karabakom.engine.explanation.SemanticExplanationEngine;
import org.karabakom.engine.explorer.*;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.ontology.*;
import org.karabakom.engine.query.*;
import org.karabakom.engine.reasoning.*;
import org.karabakom.engine.validation.*;

/**
 * In-process entry point for one immutable asserted knowledge graph. Open loads the
 * configured local closure and publishes the engine after construction succeeds.
 * Query and exploration components borrow this graph. Callers explicitly choose
 * reasoning scopes and own every prepared session and detached RDF query result.
 * Validation requires explicit shapes. Explanations consume historical observations.
 *
 * <p>Independent reads share KnowledgeGraph's lifecycle and transaction protection.
 * Close waits for active graph reads. Multi-read operations keep their component's
 * admission and failure behavior between reads. A session serializes its own provider
 * operations. Detached validation can finish after the source read ends. The facade
 * holds no monitor across these calls, owns no worker, and tracks no session pool.
 * Successful initialization certifies neither OWL consistency nor deployment readiness.
 */
public final class SemanticEngine implements AutoCloseable {
    private final KnowledgeGraph graph;
    private final int catalogMappings;
    private final SparqlQueryEngine sparql;
    private final ConceptExplorer concepts;
    private final SemanticMatcher matcher;
    private final ReasoningEngine reasoning;
    private final ShaclValidationEngine validation;
    private final SemanticExplanationEngine explanation;
    private final Duration initialization;

    private SemanticEngine(KnowledgeGraph graph, int mappings) {
        long start = System.nanoTime();
        this.graph = graph;
        catalogMappings = mappings;
        sparql = new SparqlQueryEngine(graph);
        concepts = new ConceptExplorer(sparql);
        matcher = new SemanticMatcher(graph);
        reasoning = new ReasoningEngine();
        validation = new ShaclValidationEngine();
        explanation = new SemanticExplanationEngine();
        initialization = Duration.ofNanos(System.nanoTime() - start);
    }

    /** Builds and owns a new snapshot using the packaged configuration. */
    public static SemanticEngine open() { return open(SemanticEngineConfiguration.defaults()); }

    /** Resolves local resources using the defining class loader. Loader and builder
     * failures retain their original exceptions. Configuration stream I/O retains its cause. */
    public static SemanticEngine open(SemanticEngineConfiguration configuration) {
        Objects.requireNonNull(configuration);
        return openSelected(configuration.rootIri(), List.of(), List.of(configuration.catalogResource()),
                List.of(configuration.sourcesResource()));
    }

    /** Opens the union of explicitly selected root closures. Catalog availability only supplies
     * resolution metadata. Supplementary graphs belong to source families reached in the closure. */
    public static SemanticEngine openSelected(String rootIri, List<String> additionalRoots,
            List<String> catalogs, List<String> sources) {
        return openSelected(rootIri, additionalRoots, new OntologyCatalogLoader().loadSelected(catalogs), sources, List.of());
    }

    /** Opens the selected closures with explicit supplementary graphs. Each attachment
     * belongs to a reached family and retains its role outside the ontology union. */
    public static SemanticEngine openSelected(String rootIri, List<String> additionalRoots,
            OntologyCatalog catalog, List<String> sources, List<GraphDescriptor> attachments) {
        var resources = new OntologyResourceLoader();
        var inventories = new ArrayList<OntologySourceClassifier>();
        for (String source : new TreeSet<>(sources)) {
            try (var input = resources.openLocalResource(source)) {
                inventories.add(OntologySourceClassifier.fromSources(input));
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read source inventory " + source, e);
            }
        }
        var loader = new OntologyLoader(new OntologyResolver(catalog), resources);
        var graph = new KnowledgeGraphBuilder(loader, OntologySourceClassifier.combine(inventories, attachments))
                .build(rootIri, List.copyOf(additionalRoots));
        try {
            return new SemanticEngine(graph, catalog.entries().size());
        } catch (RuntimeException | Error failure) {
            try { graph.close(); } catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    /** Construct a replacement snapshot from already reviewed, pinned offline documents. */
    public SemanticEngine withCustomerOntologies(Map<OntologyDocumentIndex.Entry,Model> sources) {
        return new SemanticEngine(graph.withCustomerOntologies(sources),catalogMappings);
    }

    /** Creates an independently closeable read view with additional detached assertion or evidence graphs.
     * The caller stabilizes input models during the copy. Existing graph names cannot be reused. */
    public SemanticEngine withAssertions(Map<GraphDescriptor, Model> assertions) {
        return new SemanticEngine(graph.withAssertions(assertions), catalogMappings);
    }

    /** Borrows the asserted offline query component. RDF query results belong to the caller. */
    public SparqlQueryEngine sparql() { requireOpen(); return sparql; }

    /** Borrows the asserted concept explorer with its existing ontology-union defaults. */
    public ConceptExplorer concepts() { requireOpen(); return concepts; }

    /** Opens a caller-owned session over the exact eligible selection. Close it even
     * if the parent engine has already closed. No other operation opens a session. */
    public ReasoningSession openSession(QueryScope scope, ReasoningOptions options) {
        requireOpen();
        return reasoning.open(graph, scope, options);
    }

    /** Binds asserted enrichment to this build and the supplied ready session's selection. */
    public ReasoningAwareExplorer explore(ReasoningSession session) {
        requireSession(session);
        return new ReasoningAwareExplorer(graph, session);
    }

    /** Executes an asserted-only comparison. Strategies requiring reasoning need the session overload. */
    public SemanticMatchResult match(SemanticMatchRequest request) { requireOpen(); return matcher.match(request); }

    /** Borrows a compatible session. The matcher verifies the requested effective selection
     * when a reasoning strategy uses it and preserves original statuses and evidence. */
    public SemanticMatchResult match(SemanticMatchRequest request, ReasoningSession session) {
        requireSession(session);
        return matcher.match(request, session);
    }

    /** Validates the exact asserted union. Explicit evidence and diagnostic graph selections are allowed. */
    public ValidationResult validate(QueryScope scope, ShapeSet shapes, ValidationOptions options) {
        requireOpen();
        return validation.validate(graph, scope, shapes, options);
    }

    /** Validates independent caller-owned data. The caller stabilizes the model for its input copy. */
    public ValidationResult validate(Model data, ShapeSet shapes, ValidationOptions options) {
        requireOpen();
        return validation.validate(data, shapes, options);
    }

    /** Returns the detached explanation service. Historical results from any build remain usable after closure. */
    public SemanticExplanationEngine explanations() { return explanation; }

    /** Checks an exact installed ontology graph name from the immutable descriptor inventory. */
    public boolean hasOntologyGraph(String iri) {
        requireOpen();
        return graph.graphs().stream().anyMatch(g -> g.role() == org.karabakom.engine.graph.GraphRole.ONTOLOGY
                && g.graphIri().equals(iri));
    }

    /** Visits only installed asserted ontology graphs. Views expire at callback return. */
    public void visitOntologyGraphs(java.util.function.BiConsumer<String,OntologyGraphView> visitor) {
        requireOpen();
        for (var descriptor : graph.graphs()) {
            if (descriptor.role() == GraphRole.ONTOLOGY)
                graph.readGraph(descriptor.graphIri(), view -> {
                    visitor.accept(descriptor.graphIri(), view);
                    return null;
                });
        }
    }

    /** Explicit inventory scan. Reads the semantic and all-graph distinct unions using
     * existing scoped read transactions. Reuses all other committed builder statistics. */
    public Statistics statistics() {
        requireOpen();
        var stats = graph.statistics();
        int families = (int) graph.graphs().stream().filter(g -> g.role() == GraphRole.ONTOLOGY).count();
        long semantic = graph.readScopedInput(QueryScope.semanticUnion(), (graphs, view) -> view.size());
        var all = QueryScope.selectedGraphs(graph.graphs().stream().map(GraphDescriptor::graphIri).toList());
        long distinct = graph.readScopedInput(all, (graphs, view) -> view.size());
        return new Statistics(stats, catalogMappings, families, stats.namedGraphCount() - families, semantic, distinct, initialization);
    }

    /** Committed build inventory plus distinct union counts. Load time is contained
     * within dataset build time. Component initialization follows graph construction. */
    public record Statistics(KnowledgeGraphStatistics graph, int catalogMappings, int ontologyFamilies,
            int supplementaryResources, long semanticUnionTriples, long allGraphUnionTriples, Duration componentInitialization) {}

    /** Describes the installed library contracts without preparing a reasoner or scanning data. */
    public Capabilities capabilities() {
        return new Capabilities(reasoning.capabilities(), EnumSet.allOf(SemanticMatchRequest.Strategy.class),
                ShaclValidationEngine.profilePredicates(), List.of("asserted relationship", "ground entailment",
                "enumeration", "semantic exploration", "match", "validation", "associated match and validation"));
    }

    /** Qualification metadata. Reasoning levels refer to OWL Micro, including its proof
     * limitations. SHACL predicates are subject to the shape grammar and local SELECT
     * restrictions. Explanation operations project detached observations. */
    public record Capabilities(Map<ReasoningCapabilities.Form,ReasoningCapabilities.Level> reasoning,
            Set<SemanticMatchRequest.Strategy> matching, Set<String> shaclPredicates, List<String> explanations) {
        /** Freezes every inventory. */
        public Capabilities {
            reasoning = Map.copyOf(reasoning);
            matching = Set.copyOf(matching);
            shaclPredicates = Set.copyOf(shaclPredicates);
            explanations = List.copyOf(explanations);
        }
    }

    private void requireSession(ReasoningSession session) {
        requireOpen();
        if (!graph.statistics().snapshotId().equals(session.context().snapshotId()))
            throw new IllegalArgumentException("Session belongs to another graph snapshot");
        if (session.state() != ReasoningSession.State.READY) throw new IllegalStateException("Session is not ready");
    }

    private void requireOpen() {
        if (graph.isClosed()) throw new IllegalStateException("Semantic engine is closed");
    }

    /** Indicates whether new live operations are excluded. */
    public boolean isClosed() { return graph.isClosed(); }

    /** Idempotently closes the owned graph. Caller-owned sessions still require their own close. */
    @Override public void close() { graph.close(); }
}
