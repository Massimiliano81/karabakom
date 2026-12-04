// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.explorer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.exception.ConceptExplorerException;
import org.karabakom.engine.exception.SparqlQueryException;
import org.karabakom.engine.graph.KnowledgeGraph;
import org.karabakom.engine.graph.GraphDescriptor;
import org.karabakom.engine.query.QueryOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.query.SparqlQueryEngine;
import org.karabakom.engine.reasoning.EntailmentResult;
import org.karabakom.engine.reasoning.EnumerationResult;
import org.karabakom.engine.reasoning.EnumerationResult.Operation;
import org.karabakom.engine.reasoning.ReasoningSession;
import static org.karabakom.engine.explorer.SemanticExplorationResult.Status.*;

/**
 * Explicit bridge between asserted ConceptExplorer operations and a caller's prepared
 * reasoning session. Construction validates the build UUID and effective descriptors
 * through the graph's own eligibility rules. Each request serializes on that session.
 * Separate, short asserted reads can become unavailable after parent closure. In that
 * case already established logical evidence survives with an incomplete phase status.
 * The facade owns neither resource and creates no caches, executors or reasoning models.
 *
 * <p>Enumeration supplies the relationship inventory and exact oriented origins. One
 * optional scoped BFS supplies shortest asserted hierarchy witnesses. Requested root
 * metadata shares its row, query and remaining time allowances. Each phase has an
 * observational deadline. Entity and comparison limits apply once per inventory.
 * OWL Micro provides positive consequences, not consistency certification or proof paths.
 */
public final class ReasoningAwareExplorer {
    private final ConceptExplorer asserted;
    private final ReasoningSession session;
    private final KnowledgeGraph graph;
    private final List<GraphDescriptor> selection;

    /** Binds the asserted side to the session's exact effective selection. */
    public ReasoningAwareExplorer(KnowledgeGraph graph, ReasoningSession session) {
        this(graph, session, session.context().scope());
    }

    /** Accepts an equivalent eligible selection after checking actual graph descriptors. */
    public ReasoningAwareExplorer(KnowledgeGraph graph, ReasoningSession session, QueryScope selection) {
        this.graph = Objects.requireNonNull(graph);
        this.session = Objects.requireNonNull(session);
        var context = session.context();
        if (!context.snapshotId().equals(graph.statistics().snapshotId()))
            throw new IllegalArgumentException("Different knowledge graph snapshot");
        this.selection = graph.readReasoningInput(selection, (selected, ignored) -> List.copyOf(selected));
        if (!Set.copyOf(this.selection).equals(Set.copyOf(context.graphs())))
            throw new IllegalArgumentException("Different effective graph selection");
        asserted = new ConceptExplorer(new SparqlQueryEngine(graph));
    }

    /** The requested descriptor order can differ from the equivalent session selection. */
    List<GraphDescriptor> selectedGraphs() { return selection; }

    /** Detached ground result and its positive evidence, if established. No path search is requested. */
    public record GroundObservation(EntailmentResult entailment, Optional<SemanticEvidence> evidence) {}

    /** Checks one oriented ground claim with the existing session's admission and time limits. */
    public GroundObservation check(Triple claim) {
        return check(claim, session.context().options().operationBudget());
    }

    GroundObservation check(Triple claim, Duration remaining) {
        var result = session.entails(claim, remaining);
        var evidence = result.status() == EntailmentResult.Status.ENTAILED
                ? Optional.of(new SemanticEvidence(claim, result.origin(), List.of())) : Optional.<SemanticEvidence>empty();
        return new GroundObservation(result, evidence);
    }

    /** Enumerates once, then enriches only its returned entries, preserving every underlying outcome. */
    public SemanticExplorationResult explore(Operation operation, Node resource, SemanticExplorationOptions policy) {
        synchronized (session) {
            return admitted(operation, resource, policy);
        }
    }

    private SemanticExplorationResult admitted(Operation operation, Node resource, SemanticExplorationOptions policy) {
        long start = System.nanoTime();
        var limits = policy.enumeration();
        var inventory = switch (operation) {
            case SUPER_CLASSES -> session.getSuperClasses(resource, limits);
            case SUB_CLASSES -> session.getSubClasses(resource, limits);
            case TYPES -> session.getTypes(resource, limits);
            case EQUIVALENT_CLASSES -> session.getEquivalentClasses(resource, limits);
        };
        long assertedStart = System.nanoTime();
        boolean inverse = operation == Operation.SUB_CLASSES;
        boolean wantPaths = policy.pathDepth() > 0 && !inventory.entities().isEmpty() && (inverse || operation == Operation.SUPER_CLASSES);
        boolean wantMetadata = policy.describeResource() && resource.isURI();
        var paths = phase(SKIPPED, "No hierarchy witnesses requested or applicable");
        var metadata = phase(SKIPPED, "No root descriptor requested or applicable");
        var parents = new HashMap<String,String>();
        Optional<ConceptDescriptor> descriptor = Optional.empty();
        int queries = 0, rows = 0;
        long traversalNanos = 0;
        long remaining = limits.budget().toNanos() - (System.nanoTime() - start);
        if (remaining < 1_000_000) {
            if (wantPaths) paths = phase(DEADLINE, "Below minimum ARQ timeout");
            if (wantMetadata) metadata = phase(DEADLINE, "Below minimum ARQ timeout");
        } else if (wantPaths || wantMetadata) {
            var defaults = QueryOptions.defaults();
            var query = new QueryOptions(Duration.ofNanos(remaining), defaults.maxSelectRows(), defaults.maxRdfTriples(), defaults.maxQueryLength());
            var op = asserted.new Operation(new ExplorerOptions(session.context().scope(), List.of("en"), query, policy.maxQueries(), policy.maxRows()));
            if (wantPaths) {
                long traversalStart = System.nanoTime();
                try {
                    var bounds = new HierarchyOptions(policy.pathDepth(), policy.maxRows()+1, policy.maxRows(), PageRequest.defaults());
                    boolean exhausted = asserted.collectParents(op, resource.getURI(), inverse, bounds, parents);
                    paths = exhausted ? phase(COMPLETE, "") : phase(DEPTH_LIMIT, "Unvisited successor beyond selected depth");
                } catch (ConceptExplorerException | SparqlQueryException | IllegalStateException e) {
                    paths = failedPhase(e);
                }
                traversalNanos = System.nanoTime() - traversalStart;
            }
            if (wantMetadata) {
                try {
                    descriptor = asserted.findConcept(resource.getURI(), op);
                    metadata = phase(COMPLETE, "");
                } catch (ConceptExplorerException | SparqlQueryException | IllegalStateException e) {
                    metadata = failedPhase(e);
                }
            }
            queries = op.queryCount();
            rows = op.rowCount();
        }
        long combine = System.nanoTime();
        var evidence = new ArrayList<SemanticEvidence>();
        long witnessNanos = 0;
        for (var entry : inventory.entities()) {
            Node entity = entry.entity();
            var predicate = switch (operation) {
                case TYPES -> RDF.type.asNode();
                case EQUIVALENT_CLASSES -> OWL.equivalentClass.asNode();
                default -> RDFS.subClassOf.asNode();
            };
            var claim = Triple.create(inverse ? entity : resource, predicate, inverse ? resource : entity);
            List<Triple> path = List.of();
            if (!parents.isEmpty()) {
                long pathStart = System.nanoTime();
                if (pathStart-start < limits.budget().toNanos()) {
                    path = pathTo(entity, inverse, parents);
                } else {
                    // Keep observations already returned by enumeration, with no more optional work.
                    parents.clear();
                }
                witnessNanos += System.nanoTime()-pathStart;
            }
            evidence.add(new SemanticEvidence(claim, entry.origin(), path));
        }
        long end = System.nanoTime();
        return new SemanticExplorationResult(inventory, policy, evidence, descriptor, paths, metadata, queries, rows,
                Duration.ofNanos(combine-assertedStart), Duration.ofNanos(traversalNanos), Duration.ofNanos(witnessNanos),
                Duration.ofNanos(end-combine-witnessNanos), Duration.ofNanos(end-start),
                end-start >= limits.budget().toNanos());
    }

    private static List<Triple> pathTo(Node endpoint, boolean inverse, Map<String,String> parents) {
        String predecessor = parents.get(endpoint.getURI());
        if (predecessor == null) return List.of();
        var edges = new ArrayList<Triple>();
        while (predecessor != null) {
            Node next = NodeFactory.createURI(predecessor);
            edges.add(Triple.create(inverse ? endpoint : next, RDFS.subClassOf.asNode(), inverse ? next : endpoint));
            endpoint = next;
            predecessor = parents.get(endpoint.getURI());
        }
        if (!inverse) Collections.reverse(edges);
        return edges;
    }

    private SemanticExplorationResult.Phase failedPhase(RuntimeException failure) {
        if (failure instanceof ConceptExplorerException e) return phase(EXPLORER_FAILURE, e.reason().name());
        if (failure instanceof SparqlQueryException e) return phase(QUERY_FAILURE, e.reason().name());
        if (graph.isClosed()) return phase(PARENT_CLOSED, "Asserted snapshot closed during request");
        throw failure;
    }

    private static SemanticExplorationResult.Phase phase(SemanticExplorationResult.Status status, String detail) {
        return new SemanticExplorationResult.Phase(status, detail);
    }
}
