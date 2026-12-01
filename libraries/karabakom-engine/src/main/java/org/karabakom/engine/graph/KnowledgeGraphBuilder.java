// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.ReadWrite;
import org.karabakom.engine.ontology.OntologyLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds an ontology and supplementary RDF snapshot in a single write transaction.
 * Reuses OntologyLoader's progressive traversal and blank-node standardization;
 * documents are parsed once and inserted directly into their family's model.
 * No intermediate aggregate or permanent union copy is allocated. Classification
 * uses physical provenance, and document metadata preserves the finer boundary
 * that is intentionally absent from per-triple provenance.
 *
 * <p>Any failure aborts the transaction, ends it and closes the private dataset.
 * Only a committed dataset transfers to KnowledgeGraph. Counts are computed before
 * commit from the pending write view. The builder is reusable and thread safe if
 * its loader is; each invocation creates an independent transactional memory store.
 */
public final class KnowledgeGraphBuilder {
    private static final Logger LOG = LoggerFactory.getLogger(KnowledgeGraphBuilder.class);
    private final OntologyLoader loader;
    private final OntologySourceClassifier classifier;
    private final Supplier<Dataset> datasets;

    /**
     * Creates a builder using DatasetFactory.createTxnMem() for each snapshot.
     * @param loader existing offline import loader
     * @param classifier immutable declarative source rules
     */
    public KnowledgeGraphBuilder(OntologyLoader loader, OntologySourceClassifier classifier) {
        this(loader, classifier, DatasetFactory::createTxnMem);
    }

    /** Internal test seam for observing rollback and dataset closure. */
    KnowledgeGraphBuilder(OntologyLoader loader, OntologySourceClassifier classifier, Supplier<Dataset> datasets) {
        this.loader = Objects.requireNonNull(loader);
        this.classifier = Objects.requireNonNull(classifier);
        this.datasets = Objects.requireNonNull(datasets);
    }

    /**
     * Builds and commits a complete snapshot or closes all partial state.
     * @param rootIri absolute requested ontology identifier
     * @return caller-owned graph to close after use
     * @throws org.karabakom.engine.exception.OntologyLoadException on document or classification failure
     */
    public KnowledgeGraph build(String rootIri) {
        return build(rootIri, java.util.List.of());
    }

    /** Builds one atomic graph from the primary root and explicitly selected additional roots. */
    public KnowledgeGraph build(String rootIri, java.util.List<String> additionalRoots) {
        long started = System.nanoTime();
        Instant createdAt = Instant.now();
        Dataset dataset = datasets.get();
        boolean success = false;
        try {
            dataset.begin(ReadWrite.WRITE);
            KnowledgeGraph result;
            try {
                var documents = new ArrayList<OntologyDocumentIndex.Entry>();
                var families = new LinkedHashMap<GraphDescriptor, Integer>();
                var summary = loader.loadSelectedInto(rootIri, additionalRoots, document -> {
                    var rule = classifier.classify(document);
                    families.merge(rule.graph(), 1, Integer::sum);
                    documents.add(new OntologyDocumentIndex.Entry(document, rule.graph(),
                            Optional.ofNullable(rule.checksums().get(document.resource().resourcePath()))));
                    return dataset.getNamedModel(rule.graph().graphIri());
                });
                var graphCounts = new LinkedHashMap<String, KnowledgeGraphStatistics.FamilyStatistics>();
                long quads = 0;
                for (var family : families.entrySet()) {
                    long triples = dataset.getNamedModel(family.getKey().graphIri()).size();
                    graphCounts.put(family.getKey().graphIri(), new KnowledgeGraphStatistics.FamilyStatistics(
                            family.getKey(), family.getValue(), triples));
                    quads += triples;
                }
                // Measure the ontology union before inserting any supplementary data.
                var union = new OntologyGraphView(dataset.asDatasetGraph().getUnionGraph());
                long distinct;
                try { distinct = union.size(); } finally { union.invalidate(); }
                var activeFamilies = families.keySet().stream().map(GraphDescriptor::familyId)
                        .collect(java.util.stream.Collectors.toSet());
                for (var graph : classifier.additionalGraphs()) {
                    if (!activeFamilies.contains(graph.familyId())) continue;
                    var model = loader.loadResource(graph.resourcePath().orElseThrow(), graph.graphIri());
                    try {
                        dataset.getNamedModel(graph.graphIri()).add(model);
                        graphCounts.put(graph.graphIri(), new KnowledgeGraphStatistics.FamilyStatistics(graph, 0, model.size()));
                        quads += model.size();
                    } finally {
                        model.close();
                    }
                }
                var index = new OntologyDocumentIndex(documents);
                dataset.commit();
                var statistics = new KnowledgeGraphStatistics(UUID.randomUUID(), createdAt, rootIri,
                        documents.size(), graphCounts, quads, distinct, 0, summary.duration(),
                        Duration.ofNanos(System.nanoTime() - started));
                result = new KnowledgeGraph(dataset, statistics, index);
                LOG.info("Built ontology snapshot {}: {} named graphs, {} ontology documents, {} quads, {} union triples in {} ms",
                        statistics.snapshotId(), graphCounts.size(), documents.size(), quads, distinct,
                        statistics.datasetBuildDuration().toMillis());
            } catch (RuntimeException | Error failure) {
                try { dataset.abort(); } catch (RuntimeException abortFailure) { failure.addSuppressed(abortFailure); }
                throw failure;
            } finally { dataset.end(); }
            success = true;
            return result;
        } finally { if (!success) { dataset.close(); } }
    }
}
