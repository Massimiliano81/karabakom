// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.graph;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryType;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.ontology.OntologyLoader;
import org.karabakom.engine.ontology.OntologyResolver;
import org.karabakom.engine.ontology.OntologyResourceLoader;

/**
 * Verifies all real families, offline closure and isomorphism with aggregate loading.
 * A local JAR test excludes parent classpath fallback. The indicative measurement
 * test warms both paths, then samples sequential builds in both orders without
 * retaining comparison copies. It reports JVM/process observations, not a rigorous
 * benchmark. Tests changing proxy or memory-pool state must not run concurrently.
 */
class KnowledgeGraphIntegrationTest {
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    @TempDir
    Path directory;

    @Test
    void completeOfflineUnionMatchesAggregateWithoutReloadingForProvenance() throws Exception {
        var remoteAttempts = new AtomicInteger();
        var rdfReads = new AtomicInteger();
        var previous = ProxySelector.getDefault();
        ProxySelector.setDefault(new ProxySelector() {
            @Override
            public List<Proxy> select(URI uri) {
                remoteAttempts.incrementAndGet();
                throw new AssertionError("Unexpected network access: " + uri);
            }

            @Override
            public void connectFailed(URI uri, SocketAddress address, IOException error) {
                throw new AssertionError("Unexpected remote connection: " + uri, error);
            }
        });
        try {
            var resources = new ClassLoader(getClass().getClassLoader()) {
                @Override
                public URL getResource(String path) {
                    var url = super.getResource(path);
                    assertNotNull(url, path);
                    assertTrue(url.getProtocol().equals("file") || url.getProtocol().equals("jar"));
                    if (path.endsWith(".ttl")) { rdfReads.incrementAndGet(); }
                    return url;
                }
            };
            var loader = loader(resources);
            try (var graph = new KnowledgeGraphBuilder(loader, classifier(resources)).build(ROOT)) {
                assertEquals(187, rdfReads.get(), "No rereads are needed to recover provenance");
                var stats = graph.statistics();
                assertEquals(187, stats.documentCount());
                assertEquals(5, stats.namedGraphCount());
                assertEquals(154560, stats.unionTripleCount());
                assertEquals(0, stats.unresolvedImportCount());
                for (var expected : Map.of("karabakom-root", 1, "fibo", 156, "omg-commons", 21, "omg-mvf", 1, "omg-lcc", 8).entrySet()) {
                    var actual = stats.graphs().get("urn:karabakom:graph:ontology:" + expected.getKey());
                    assertNotNull(actual);
                    assertEquals(expected.getValue().intValue(), actual.documentCount());
                    assertEquals(actual.tripleCount(), graph.readGraph(actual.descriptor().graphIri(), OntologyGraphView::size));
                    assertTrue(actual.descriptor().version().isPresent());
                    System.out.printf(java.util.Locale.ROOT, "KG FAMILY %s documents=%d triples=%d version=%s%n", expected.getKey(),
                            actual.documentCount(), actual.tripleCount(), actual.descriptor().version().orElseThrow());
                }
                assertEquals(stats.graphs().values().stream().mapToLong(KnowledgeGraphStatistics.FamilyStatistics::tripleCount).sum(), stats.quadCount());
                assertTrue(stats.quadCount() >= stats.unionTripleCount());
                assertEquals(30, graph.documents().entries().values().stream().filter(entry -> entry.sha256().isPresent()).count());
                for (var entry : graph.documents().entries().values()) {
                    entry.document().directImports().forEach(iri -> assertTrue(graph.documents().find(iri).isPresent(), iri));
                }
                assertTrue(graph.<Boolean>readUnion(view -> view.contains(NodeFactory.createURI(
                        "https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Person"),
                        RDF.type.asNode(), OWL.Class.asNode())));
                assertTrue(graph.<Boolean>readUnion(view -> view.contains(NodeFactory.createURI(
                        "https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/hasCitizenship"),
                        RDF.type.asNode(), OWL.ObjectProperty.asNode())));
                try (var aggregate = loader.load(ROOT)) {
                    var detached = ModelFactory.createDefaultModel();
                    try {
                        graph.readUnion(view -> {
                            view.forEach(Node.ANY, Node.ANY, Node.ANY, detached.getGraph()::add);
                            return null;
                        });
                        assertEquals(aggregate.tripleCount(), detached.size());
                        assertTrue(aggregate.model().isIsomorphicWith(detached), "Family union must preserve all RDF semantics");
                    } finally { detached.close(); }
                }
                assertEquals(374, rdfReads.get(), "Only the explicit comparison load reads documents again");
                System.out.printf(java.util.Locale.ROOT, "KG COMPLETE documents=%d quads=%d union=%d load=%s total=%s network=%d%n",
                        stats.documentCount(), stats.quadCount(), stats.unionTripleCount(), stats.loadDuration(),
                        stats.datasetBuildDuration(), remoteAttempts.get());
            }
            assertEquals(0, remoteAttempts.get());
        } finally { ProxySelector.setDefault(previous); }
    }

    @Test
    void buildsAllFamiliesFromLocalJar() throws Exception {
        var resources = getClass().getClassLoader();
        var catalog = new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml");
        var paths = new TreeSet<>(catalog.sourceCatalogs());
        paths.add("catalog/sources.json");
        catalog.entries().values().forEach(entry -> paths.add(entry.resourcePath()));
        Path jar = directory.resolve("knowledge.jar");
        try (var output = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String path : paths) {
                output.putNextEntry(new JarEntry(path));
                try (var input = resources.getResourceAsStream(path)) {
                    assertNotNull(input, path);
                    input.transferTo(output);
                }
                output.closeEntry();
            }
        }
        try (var local = new URLClassLoader(new URL[] {jar.toUri().toURL()}, null);
                var graph = new KnowledgeGraphBuilder(loader(local), classifier(local)).build(ROOT)) {
            assertEquals(187, graph.statistics().documentCount());
            assertEquals(154560L, graph.readUnion(OntologyGraphView::size));
            assertEquals(5, graph.graphs().size());
        }
        Files.delete(jar);
        assertFalse(Files.exists(jar));
    }

    @Test
    void reportsIndicativeAggregateAndDatasetMeasurements() throws Exception {
        var resources = getClass().getClassLoader();
        var loader = loader(resources);
        var builder = new KnowledgeGraphBuilder(loader, classifier(resources));
        try (var warmAggregate = loader.load(ROOT); var warmGraph = builder.build(ROOT)) {
            assertEquals(warmAggregate.tripleCount(), warmGraph.statistics().unionTripleCount());
        }
        System.out.printf(java.util.Locale.ROOT, "KG ENV java=%s vm=%s os=%s arch=%s cpus=%d maxHeap=%d flags=%s gc=%s%n",
                System.getProperty("java.version"), System.getProperty("java.vm.name"), System.getProperty("os.name"),
                System.getProperty("os.arch"), Runtime.getRuntime().availableProcessors(), Runtime.getRuntime().maxMemory(),
                ManagementFactory.getRuntimeMXBean().getInputArguments(),
                ManagementFactory.getGarbageCollectorMXBeans().stream().map(bean -> bean.getName()).toList());
        // Reverse order on the second pair to expose, rather than conceal, warmup/order effects.
        for (String mode : List.of("aggregate", "dataset", "dataset", "aggregate")) {
            System.gc();
            long before = heap();
            ManagementFactory.getMemoryPoolMXBeans().stream().filter(pool -> pool.getType() == MemoryType.HEAP)
                    .forEach(pool -> pool.resetPeakUsage());
            long cpu = cpu();
            long start = System.nanoTime();
            AutoCloseable owned;
            long loadNanos;
            long totalNanos;
            long readStart;
            long readNanos;
            long scanNanos;
            if (mode.equals("aggregate")) {
                var result = loader.load(ROOT);
                owned = result;
                totalNanos = System.nanoTime() - start;
                loadNanos = result.duration().toNanos();
                readStart = System.nanoTime();
                assertEquals(154560, result.model().size());
                assertTrue(result.model().contains(null, RDF.type, OWL.Class));
                readNanos = System.nanoTime() - readStart;
                long scanStart = System.nanoTime();
                long scanned = 0;
                var iterator = result.model().getGraph().find();
                try { while (iterator.hasNext()) { iterator.next(); scanned++; } }
                finally { iterator.close(); }
                assertEquals(154560, scanned);
                scanNanos = System.nanoTime() - scanStart;
            } else {
                var result = builder.build(ROOT);
                owned = result;
                totalNanos = System.nanoTime() - start;
                loadNanos = result.statistics().loadDuration().toNanos();
                readStart = System.nanoTime();
                assertEquals(154560L, result.<Long>readUnion(view -> {
                    assertTrue(view.contains(Node.ANY, RDF.type.asNode(), OWL.Class.asNode()));
                    return view.size();
                }));
                readNanos = System.nanoTime() - readStart;
                long scanStart = System.nanoTime();
                long[] scanned = {0};
                result.readUnion(view -> {
                    view.forEach(Node.ANY, Node.ANY, Node.ANY, triple -> scanned[0]++);
                    return null;
                });
                assertEquals(154560, scanned[0]);
                scanNanos = System.nanoTime() - scanStart;
            }
            long cpuEnd = cpu();
            long cpuNanos = cpu < 0 || cpuEnd < 0 ? -1 : cpuEnd - cpu;
            try {
                long occupied = heap();
                long peakSum = ManagementFactory.getMemoryPoolMXBeans().stream().filter(pool -> pool.getType() == MemoryType.HEAP)
                        .mapToLong(pool -> pool.getPeakUsage().getUsed()).sum();
                System.gc();
                long retained = heap();
                System.out.printf(java.util.Locale.ROOT, "KG MEASURE mode=%s loadMs=%.3f initMs=%.3f readMs=%.3f scanMs=%.3f processCpuMs=%.3f heapBefore=%d heapAfter=%d heapAfterGc=%d heapPoolPeakSum=%d%n",
                        mode, loadNanos / 1e6, totalNanos / 1e6, readNanos / 1e6, scanNanos / 1e6, cpuNanos / 1e6,
                        before, occupied, retained, peakSum);
            } finally { owned.close(); }
        }
    }

    /** Returns process CPU time when the JDK exposes it, otherwise -1. */
    private static long cpu() {
        var operatingSystem = ManagementFactory.getOperatingSystemMXBean();
        return operatingSystem instanceof com.sun.management.OperatingSystemMXBean bean ? bean.getProcessCpuTime() : -1;
    }

    /** Samples used JVM heap; this is not the process resident set size. */
    private static long heap() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    private static OntologyLoader loader(ClassLoader resources) {
        return new OntologyLoader(new OntologyResolver(new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml")),
                new OntologyResourceLoader(resources));
    }

    private static OntologySourceClassifier classifier(ClassLoader resources) throws Exception {
        try (var input = resources.getResourceAsStream("catalog/sources.json")) {
            assertNotNull(input);
            return OntologySourceClassifier.fromSources(input);
        }
    }
}
