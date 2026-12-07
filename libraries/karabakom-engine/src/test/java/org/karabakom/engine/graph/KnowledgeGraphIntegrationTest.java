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
import org.apache.jena.atlas.json.JSON;
import org.karabakom.engine.query.QueryScope;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.validation.*;
import org.karabakom.engine.explanation.*;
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
    void manifestGraphsPreserveEvidenceAndConformToIsolatedShapes() throws Exception {
        var resources = getClass().getClassLoader();
        var parser = new OntologyResourceLoader(resources);
        String prefix = "PREFIX b: <https://example.org/independent-banking/vocab/> ";
        try (var graph = new KnowledgeGraphBuilder(loader(resources), classifier(resources)).build(ROOT);
                var input = resources.getResourceAsStream("external/bian/manifest.json")) {
            var union = ModelFactory.createDefaultModel();
            try {
                for (var item : JSON.parse(input).get("graphs").getAsArray()) {
                    var declaration = item.getAsObject();
                    String iri = declaration.getString("iri");
                    var stats = graph.statistics().graphs().get(iri);
                    var role = declaration.getString("role");
                    if (role.equals("vocabulary")) {
                        assertEquals(GraphRole.ONTOLOGY, stats.descriptor().role());
                    } else {
                        assertEquals(role.toUpperCase(java.util.Locale.ROOT), stats.descriptor().role().name());
                        assertEquals(0, stats.documentCount());
                        assertEquals("external/bian/" + declaration.get("files").getAsArray().get(0).getAsString().value(),
                                stats.descriptor().resourcePath().orElseThrow());
                    }
                    var expected = ModelFactory.createDefaultModel();
                    var actual = ModelFactory.createDefaultModel();
                    try {
                        for (var path : declaration.get("files").getAsArray()) {
                            var model = parser.load("external/bian/" + path.getAsString().value());
                            try { expected.add(model); } finally { model.close(); }
                        }
                        graph.readGraph(iri, view -> {
                            view.forEach(Node.ANY, Node.ANY, Node.ANY, actual.getGraph()::add);
                            return null;
                        });
                        assertEquals(declaration.get("triples").getAsNumber().value().longValue(), actual.size());
                        assertTrue(expected.isIsomorphicWith(actual), iri);
                        union.add(actual);
                    } finally {
                        actual.close();
                        expected.close();
                    }
                }
                assertEquals(9437, union.size());
                for (String profile : List.of("architecture", "pilot", "release-acceptance")) {
                    var shape = parser.load("external/bian/shapes/" + profile + ".ttl");
                    try {
                        var report = org.apache.jena.shacl.ShaclValidator.get().validate(shape.getGraph(), union.getGraph());
                        assertTrue(report.conforms(), profile);
                    } finally { shape.close(); }
                }
                String base = "urn:bian:available-1:";
                var assertions = QueryScope.namedGraph(base + "assertions");
                var evidence = QueryScope.namedGraph(base + "evidence");
                var diagnostics = QueryScope.namedGraph(base + "diagnostics");
                assertEquals(17, count(graph, assertions, prefix, "?s a b:ServiceDomain"));
                assertEquals(767, count(graph, evidence, prefix, "?s a b:AssertionEvidence"));
                assertEquals(0, count(graph, evidence, prefix, "?w a b:AssertionEvidence FILTER NOT EXISTS { "
                        + "?w <http://www.w3.org/ns/prov#wasDerivedFrom> ?source . "
                        + "?source a b:SourceArtifact ; b:sourcePath ?path ; b:digest ?digest ; b:sourceURL ?url . "
                        + "FILTER(REGEX(STR(?digest), '^[0-9a-f]{64}$')) }"));
                assertEquals(18, count(graph, diagnostics, prefix, "?s b:issueCode 'unverified-operation-mapping'"));
                assertEquals(0, count(graph, assertions, prefix, "?s b:representsServiceOperation ?o"));
                assertEquals(0, count(graph, QueryScope.ontologyUnion(), prefix, "GRAPH <" + base + "evidence> { ?s ?p ?o }"));
                var selected = QueryScope.selectedGraphs(List.of(base + "assertions", base + "evidence"));
                assertEquals(0, count(graph, selected, prefix, "GRAPH <" + base + "diagnostics> { ?s ?p ?o }"));
                assertEquals(0, count(graph, selected, prefix, "GRAPH <" + base + "assertions> { ?s ?p ?o } "
                        + "FILTER NOT EXISTS { GRAPH <" + base + "evidence> { ?w a b:AssertionEvidence ; "
                        + "b:assertedSubject ?s ; b:assertedPredicate ?p ; b:assertedObject ?o } }"));
                var all = QueryScope.selectedGraphs(graph.graphs().stream().map(GraphDescriptor::graphIri).toList());
                assertEquals(164843, count(graph, all, "", "?s ?p ?o"));
            } finally { union.close(); }
        }
    }

    @Test
    void validatesProductionProfilesAndPreservesEveryGraph() throws Exception {
        var resources = getClass().getClassLoader();
        var engine = new ShaclValidationEngine();
        var options = ValidationOptions.defaults();
        var base = "urn:bian:available-1:";
        var scope = QueryScope.selectedGraphs(List.of(base + "vocabulary", base + "assertions",
                base + "evidence", base + "diagnostics"));
        var previous = ProxySelector.getDefault();
        var attempts = new AtomicInteger();
        installGuard(attempts);
        try (var graph = new KnowledgeGraphBuilder(loader(resources), classifier(resources)).build(ROOT)) {
            var before = graphContents(graph);
            for (String profile : List.of("architecture", "pilot", "release-acceptance")) {
                String path = "external/bian/shapes/" + profile + ".ttl";
                for (int sample = 0; sample < 4; sample++) {
                    long start = System.nanoTime();
                    var shapes = ShapeSet.load(options.maxShapeTriples(), path);
                    var result = engine.validate(graph, scope, shapes, options);
                    long micros = (System.nanoTime() - start) / 1000;
                    var account = new SemanticExplanationEngine().explain(result, shapes).observations().getFirst();
                    var validation = (SemanticExplanation.Validation) account.summary();
                    assertEquals(ValidationResult.Outcome.CONFORMANT, validation.outcome());
                    assertEquals(shapes.digest(), validation.digest());
                    assertEquals(scope, validation.scope().orElseThrow());
                    assertEquals(ValidationResult.Outcome.CONFORMANT, result.outcome(), result::toString);
                    assertEquals(9437, result.dataTriples());
                    assertEquals(graph.statistics().snapshotId(), result.snapshotId().orElseThrow());
                    assertEquals(scope.graphIris(), result.graphs().stream().map(GraphDescriptor::graphIri).toList());
                    System.out.printf("SHACL %s sample=%d us=%d shapes=%d heap=%d%n", profile, sample, micros,
                            shapes.size(), ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
                }
                var detached = ModelFactory.createDefaultModel();
                try {
                    scope.graphIris().forEach(iri -> before.get(iri).forEach(detached.getGraph()::add));
                    var vocab = "https://example.org/independent-banking/vocab/";
                    var predicate = switch (profile) {
                        case "architecture", "pilot" -> detached.createProperty(vocab + "registryKey");
                        default -> RDF.type;
                    };
                    var object = predicate.equals(RDF.type) ? detached.createResource(vocab + "AssertionEvidence") : null;
                    var candidates = detached.listStatements(null, predicate, object);
                    var removed = candidates.next();
                    candidates.close();
                    detached.remove(removed);
                    if (profile.equals("architecture")) {
                        detached.add(removed.getSubject(), detached.createProperty(vocab + "sourceIdentifier"), removed.getObject());
                    }
                    var result = engine.validate(detached, ShapeSet.load(1000, path), options);
                    var explanation = new SemanticExplanationEngine().explain(result);
                    assertTrue(explanation.observations().getFirst().evidence().stream().anyMatch(e ->
                            e instanceof SemanticExplanation.Finding f && f.entry().focus().equals(removed.getSubject().asNode())));
                    String component = predicate.equals(RDF.type) ? "Class" : "MinCount";
                    assertEquals(ValidationResult.Outcome.NON_CONFORMANT, result.outcome(), result::toString);
                    assertTrue(result.findings().stream().anyMatch(f -> f.focus().equals(removed.getSubject().asNode())
                            && f.constraintComponent().getURI().endsWith("#" + component + "ConstraintComponent")));
                } finally { detached.close(); }
            }
            var simple = ModelFactory.createDefaultModel();
            try {
                String key = "https://example.org/independent-banking/vocab/registryKey";
                var subject = before.get(base + "assertions").stream().filter(t -> t.getPredicate().getURI().equals(key))
                        .map(t -> t.getSubject().getURI()).sorted().findFirst().orElseThrow();
                String sh = "http://www.w3.org/ns/shacl#";
                var property = simple.createResource().addProperty(simple.createProperty(sh + "path"), simple.createResource(key))
                        .addProperty(simple.createProperty(sh + "minCount"), simple.createTypedLiteral("1",
                                "http://www.w3.org/2001/XMLSchema#integer"));
                simple.createResource(base + "test").addProperty(simple.createProperty(sh + "targetNode"), simple.createResource(subject))
                        .addProperty(simple.createProperty(sh + "property"), property);
                var shape = ShapeSet.copyOf(4, simple);
                var ontology = engine.validate(graph, QueryScope.ontologyUnion(), shape, options);
                assertEquals(155979, ontology.dataTriples());
                assertEquals(ValidationResult.Outcome.NON_CONFORMANT, ontology.outcome());
                var semantic = engine.validate(graph, QueryScope.semanticUnion(), shape, options);
                assertEquals(156525, semantic.dataTriples());
                assertEquals(ValidationResult.Outcome.CONFORMANT, semantic.outcome());
                var assertions = engine.validate(graph, QueryScope.namedGraph(base + "assertions"), shape, options);
                assertEquals(546, assertions.dataTriples());
                assertEquals(ValidationResult.Outcome.CONFORMANT, assertions.outcome());
                assertEquals(ValidationResult.Status.UNSUPPORTED, engine.validate(graph, QueryScope.dataset(), shape, options).status());
                assertEquals(ValidationResult.Status.EXECUTION_FAILURE,
                        engine.validate(graph, QueryScope.namedGraph(base+"unknown"), shape, options).status());
                assertEquals(before, graphContents(graph));
                graph.close();
                assertEquals(ValidationResult.Status.EXECUTION_FAILURE, engine.validate(graph, scope, shape, options).status());
            } finally { simple.close(); }
            assertEquals(0, attempts.get());
        } finally { ProxySelector.setDefault(previous); }
    }

    private Map<String, java.util.Set<org.apache.jena.graph.Triple>> graphContents(KnowledgeGraph graph) {
        var all = new java.util.HashMap<String, java.util.Set<org.apache.jena.graph.Triple>>();
        for (var descriptor : graph.graphs()) {
            var triples = new java.util.HashSet<org.apache.jena.graph.Triple>();
            graph.readGraph(descriptor.graphIri(), view -> {
                view.forEach(Node.ANY, Node.ANY, Node.ANY, triples::add);
                return null;
            });
            all.put(descriptor.graphIri(), triples);
        }
        return all;
    }

    private static void installGuard(AtomicInteger remoteAttempts) {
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
    }

    private long count(KnowledgeGraph graph, QueryScope scope, String prefix, String pattern) {
        var result = (org.karabakom.engine.query.SelectQueryResult) graph.executeQuery(
                prefix + "SELECT (COUNT(*) AS ?n) WHERE { " + pattern + " }", scope,
                org.karabakom.engine.query.QueryOptions.defaults());
        return ((Number) result.rows().getFirst().get("n").getLiteralValue()).longValue();
    }

    @Test
    void rootLoadsExactlyTheApprovedVocabularyGraph() throws Exception {
        var resources = getClass().getClassLoader();
        String directory = "external/bian/";
        String vocab = "https://example.org/independent-banking/vocab/";
        try (var input = resources.getResourceAsStream(directory + "manifest.json");
                var graph = new KnowledgeGraphBuilder(loader(resources), classifier(resources)).build(ROOT)) {
            assertNotNull(input);
            var manifest = JSON.parse(input).get("graphs").getAsArray().stream()
                    .map(value -> value.getAsObject())
                    .filter(role -> role.getString("role").equals("vocabulary")).findFirst().orElseThrow();
            String iri = manifest.getString("iri");
            assertEquals("urn:bian:available-1:vocabulary", iri);
            var stats = graph.statistics().graphs().get(iri);
            assertEquals("bian-vocabulary", stats.descriptor().familyId());
            assertEquals(8, stats.documentCount());
            var paths = new TreeSet<String>();
            var expected = ModelFactory.createDefaultModel();
            var actual = ModelFactory.createDefaultModel();
            try {
                for (var file : manifest.get("files").getAsArray()) {
                    String path = directory + file.getAsString().value();
                    paths.add(path);
                    var document = new OntologyResourceLoader(resources).load(path);
                    try {
                        expected.add(document);
                    } finally {
                        document.close();
                    }
                }
                var loaded = new TreeSet<String>();
                graph.documents().entries().values().stream().filter(entry -> entry.graph().graphIri().equals(iri))
                        .map(entry -> entry.document()).forEach(document -> {
                            assertTrue(loaded.add(document.resource().resourcePath()));
                            String requested = document.resource().requestedIri();
                            assertEquals(List.of(requested), document.versionIris());
                            assertEquals(List.of(document.ontologyIris().getFirst() + "/0.3.0"), document.versionIris());
                        });
                assertEquals(paths, loaded);
                graph.readGraph(iri, view -> {
                    view.forEach(Node.ANY, Node.ANY, Node.ANY, actual.getGraph()::add);
                    return null;
                });
                assertEquals(573, actual.size());
                assertTrue(expected.isIsomorphicWith(actual));
                Map.of(OWL.Class, 44, OWL.ObjectProperty, 50, OWL.DatatypeProperty, 35, OWL.AnnotationProperty, 3)
                        .forEach((type, count) -> assertEquals(count.longValue(), actual.listSubjectsWithProperty(RDF.type, type)
                                .toList().stream().filter(term -> term.isURIResource() && term.getURI().startsWith(vocab)).count()));
                for (String name : List.of("ServiceDomain", "ServiceOperation", "ServiceLandscape",
                        "BusinessObjectDefinition", "SemanticAPI", "SourceArtifact")) {
                    assertTrue(actual.contains(actual.createResource(vocab + name), RDF.type, OWL.Class), name);
                }
                assertFalse(actual.contains(null, RDF.type, actual.createResource(vocab + "ServiceDomain")));
            } finally {
                expected.close();
                actual.close();
            }
        }
    }

    @Test
    void completeOfflineUnionMatchesAggregateWithoutReloadingForProvenance() throws Exception {
        var remoteAttempts = new AtomicInteger();
        var rdfReads = new AtomicInteger();
        var previous = ProxySelector.getDefault();
        installGuard(remoteAttempts);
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
                assertEquals(205, rdfReads.get(), "No rereads are needed to recover provenance");
                var stats = graph.statistics();
                assertEquals(202, stats.documentCount());
                assertEquals(16, stats.namedGraphCount());
                assertEquals(155979, stats.unionTripleCount());
                assertEquals(0, stats.unresolvedImportCount());
                for (var expected : Map.of("karabakom-root", 1, "karabakom-core", 1, "karabakom-asset", 1, "karabakom-capability", 1, "karabakom-data", 1, "karabakom-interface", 1, "fibo", 156, "omg-commons", 21, "omg-mvf", 1, "omg-lcc", 8).entrySet()) {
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
                var asset = graph.documents().find("https://karabakom.org/karabakom/ontology/asset/0.1.0-SNAPSHOT/").orElseThrow();
                assertEquals("ontologies/metamodel/karabakom-asset.ttl", asset.document().resource().resourcePath());
                assertEquals("urn:karabakom:graph:ontology:karabakom-asset", asset.graph().graphIri());
                assertEquals(GraphRole.ONTOLOGY, asset.graph().role());
                assertEquals(39, stats.graphs().get(asset.graph().graphIri()).tripleCount());
                var capability = graph.documents().find("https://karabakom.org/karabakom/ontology/capability/0.1.0-SNAPSHOT/").orElseThrow();
                assertEquals("ontologies/metamodel/karabakom-capability.ttl", capability.document().resource().resourcePath());
                assertEquals("urn:karabakom:graph:ontology:karabakom-capability", capability.graph().graphIri());
                assertEquals(GraphRole.ONTOLOGY, capability.graph().role());
                assertEquals(131, stats.graphs().get(capability.graph().graphIri()).tripleCount());
                var dataSchema = graph.documents().find("https://karabakom.org/karabakom/ontology/data/0.1.0-SNAPSHOT/").orElseThrow();
                assertEquals("ontologies/metamodel/karabakom-data.ttl", dataSchema.document().resource().resourcePath());
                assertEquals("urn:karabakom:graph:ontology:karabakom-data", dataSchema.graph().graphIri());
                assertEquals(GraphRole.ONTOLOGY, dataSchema.graph().role());
                assertEquals(58, stats.graphs().get(dataSchema.graph().graphIri()).tripleCount());
                var technical = graph.documents().find("https://karabakom.org/karabakom/ontology/interface/0.1.0-SNAPSHOT/").orElseThrow();
                assertEquals("ontologies/metamodel/karabakom-interface.ttl", technical.document().resource().resourcePath());
                assertEquals("urn:karabakom:graph:ontology:karabakom-interface", technical.graph().graphIri());
                assertEquals(GraphRole.ONTOLOGY, technical.graph().role());
                assertEquals(170, stats.graphs().get(technical.graph().graphIri()).tripleCount());
                var mapping = graph.documents().find("https://karabakom.org/karabakom/ontology/mapping/0.1.0-SNAPSHOT/").orElseThrow();
                assertEquals("ontologies/metamodel/karabakom-mapping.ttl", mapping.document().resource().resourcePath());
                assertEquals("urn:karabakom:graph:ontology:karabakom-mapping", mapping.graph().graphIri());
                assertEquals(GraphRole.ONTOLOGY, mapping.graph().role());
                assertEquals(144, stats.graphs().get(mapping.graph().graphIri()).tripleCount());
                var governance = graph.documents().find("https://karabakom.org/karabakom/ontology/governance/0.1.0-SNAPSHOT/").orElseThrow();
                assertEquals("ontologies/metamodel/karabakom-governance.ttl", governance.document().resource().resourcePath());
                assertEquals("urn:karabakom:graph:ontology:karabakom-governance", governance.graph().graphIri());
                assertEquals(GraphRole.ONTOLOGY, governance.graph().role());
                assertEquals(165, stats.graphs().get(governance.graph().graphIri()).tripleCount());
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
                assertEquals(407, rdfReads.get(), "Only the explicit comparison load reads documents again");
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
        classifier(resources).additionalGraphs().forEach(graph -> paths.add(graph.resourcePath().orElseThrow()));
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
            String dataIri = "https://karabakom.org/karabakom/ontology/data/";
            for (String alias : List.of(dataIri, dataIri + "0.1.0-SNAPSHOT/")) {
                try (var standalone = loader(local).load(alias)) {
                    assertEquals(3, standalone.documentCount());
                    assertEquals(228, standalone.tripleCount());
                }
            }
            String mappingIri = "https://karabakom.org/karabakom/ontology/mapping/";
            for (String alias : List.of(mappingIri, mappingIri + "0.1.0-SNAPSHOT/")) {
                try (var standalone = loader(local).load(alias)) {
                    assertEquals(2, standalone.documentCount());
                    assertEquals(275, standalone.tripleCount());
                }
            }
            String governanceIri = "https://karabakom.org/karabakom/ontology/governance/";
            for (String alias : List.of(governanceIri, governanceIri + "0.1.0-SNAPSHOT/")) {
                try (var standalone = loader(local).load(alias)) {
                    assertEquals(2, standalone.documentCount());
                    assertEquals(296, standalone.tripleCount());
                }
            }
            String interfaceIri = "https://karabakom.org/karabakom/ontology/interface/";
            for (String alias : List.of(interfaceIri, interfaceIri + "0.1.0-SNAPSHOT/")) {
                try (var standalone = loader(local).load(alias)) {
                    assertEquals(4, standalone.documentCount());
                    assertEquals(471, standalone.tripleCount());
                }
            }
            assertEquals(202, graph.statistics().documentCount());
            assertEquals(155979L, graph.readUnion(OntologyGraphView::size));
            assertEquals(16, graph.graphs().size());
            assertEquals(156525, count(graph, QueryScope.semanticUnion(), "", "?s ?p ?o"));
            assertEquals(14, count(graph, QueryScope.semanticUnion(), "",
                    "{ SELECT DISTINCT ?g { GRAPH ?g { ?s ?p ?o } } }"));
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
                assertEquals(155979, result.model().size());
                assertTrue(result.model().contains(null, RDF.type, OWL.Class));
                readNanos = System.nanoTime() - readStart;
                long scanStart = System.nanoTime();
                long scanned = 0;
                var iterator = result.model().getGraph().find();
                try { while (iterator.hasNext()) { iterator.next(); scanned++; } }
                finally { iterator.close(); }
                assertEquals(155979, scanned);
                scanNanos = System.nanoTime() - scanStart;
            } else {
                var result = builder.build(ROOT);
                owned = result;
                totalNanos = System.nanoTime() - start;
                loadNanos = result.statistics().loadDuration().toNanos();
                readStart = System.nanoTime();
                assertEquals(155979L, result.<Long>readUnion(view -> {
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
                assertEquals(155979, scanned[0]);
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
