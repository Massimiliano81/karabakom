// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.HashSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.junit.jupiter.api.Test;
import org.karabakom.engine.catalog.OntologyCatalogLoader;
import org.karabakom.engine.catalog.OntologyCatalog;
import org.karabakom.engine.exception.OntologyLoadException;

/**
 * Loads the complete real root and FIBO closure, with no vendor edits or subset.
 * A local-only class loader checks resource access and a temporary rejecting proxy
 * selector detects attempted HTTP(S) dereferencing through standard Java clients.
 * The selector is restored even on failure; this test must not run concurrently
 * with tests changing JVM proxy configuration. Models are caller-owned and closed.
 */
class OntologyLoaderIntegrationTest {
    @Test
    void loadsCompleteRealClosureOffline() {
        var remoteAttempts = new AtomicInteger();
        var localReads = new AtomicInteger();
        var previous = ProxySelector.getDefault();
        ProxySelector.setDefault(new ProxySelector() {
            @Override
            public List<Proxy> select(URI uri) {
                remoteAttempts.incrementAndGet();
                throw new AssertionError("Unexpected network access: " + uri);
            }

            @Override
            public void connectFailed(URI uri, SocketAddress address, IOException error) {
                throw new AssertionError("Unexpected network connection: " + uri, error);
            }
        });
        try {
            var resources = new ClassLoader(getClass().getClassLoader()) {
                @Override
                public URL getResource(String name) {
                    URL url = super.getResource(name);
                    assertNotNull(url, "Missing local resource: " + name);
                    assertTrue(url.getProtocol().equals("file") || url.getProtocol().equals("jar"));
                    localReads.incrementAndGet();
                    return url;
                }
            };
            var catalog = new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml");
            var resolver = new OntologyResolver(catalog);
            var loader = new OntologyLoader(resolver, new OntologyResourceLoader(resources));
            long started = System.nanoTime();
            try (var result = loader.load("https://karabakom.org/karabakom/ontology/")) {
                var model = result.model();
                String fibo = "https://spec.edmcouncil.org/fibo/ontology/";
                assertTrue(model.contains(model.createResource(fibo + "FND/AgentsAndPeople/People/Person"),
                        RDF.type, OWL.Class));
                assertTrue(model.contains(model.createResource(fibo + "FND/AgentsAndPeople/People/hasCitizenship"),
                        RDF.type, OWL.ObjectProperty));
                for (var document : result.documents()) {
                    for (String imported : document.directImports()) {
                        assertTrue(result.imports().containsKey(imported),
                                document.resource().requestedIri() + " -> " + imported);
                    }
                }
                assertEquals(result.documentCount() + catalog.sourceCatalogs().size(), localReads.get());
                assertEquals(0, remoteAttempts.get());
                assertEquals(model.size(), result.tripleCount());
                long fiboDocuments = result.documents().stream()
                        .filter(document -> document.resource().requestedIri().startsWith(fibo)).count();
                long identities = result.documents().stream().flatMap(document -> document.ontologyIris().stream())
                        .filter(iri -> iri.startsWith(fibo)).distinct().count();
                System.out.printf("Full FIBO closure: documents=%d, FIBO documents=%d, FIBO identities=%d, triples=%d, duration=%s%n",
                        result.documentCount(), fiboDocuments, identities, result.tripleCount(), result.duration());
                assertEquals(156, fiboDocuments, "Every bundled FIBO document must be loaded");
                assertEquals(196, result.documentCount());
                assertEquals(196, result.documents().stream().map(d -> d.resource().resourcePath()).distinct().count());
                for (var source : java.util.Map.of("Commons", 21L, "MVF", 1L, "LCC", 8L).entrySet()) {
                    long count = result.documents().stream().filter(d -> d.resource().resourcePath()
                            .startsWith("external/omg/" + source.getKey() + "/")).count();
                    assertEquals(source.getValue().longValue(), count);
                    System.out.printf("Source %s: %d documents%n", source.getKey(), count);
                }
            } catch (OntologyLoadException failure) {
                assertEquals(0, remoteAttempts.get(), "Even failed closures must remain offline");
                System.out.printf("Incomplete closure: %d RDF resource lookups before failure, elapsed=%s, network attempts=%d%n",
                        localReads.get() - catalog.sourceCatalogs().size(),
                        java.time.Duration.ofNanos(System.nanoTime() - started), remoteAttempts.get());
                try {
                    reportMissingMappings(catalog);
                } catch (RuntimeException auditFailure) {
                    failure.addSuppressed(auditFailure);
                }
                throw failure;
            }
        } finally {
            ProxySelector.setDefault(previous);
        }
    }

    /** Audits bundled documents after failure; this inventory is not a partial load result. */
    private static void reportMissingMappings(OntologyCatalog catalog) {
        var seenPaths = new HashSet<String>();
        var missing = new TreeMap<String, TreeSet<String>>();
        var loader = new OntologyResourceLoader();
        for (var entry : catalog.entries().values()) {
            if (!seenPaths.add(entry.resourcePath())) { continue; }
            var model = loader.load(entry.resourcePath(), entry.language().orElseThrow(), entry.iri());
            try {
                var values = model.listObjectsOfProperty(OWL.imports);
                try {
                    while (values.hasNext()) {
                        var value = values.next();
                        if (value.isURIResource() && !catalog.contains(value.asResource().getURI())) {
                            missing.computeIfAbsent(value.asResource().getURI(), ignored -> new TreeSet<>())
                                    .add(entry.resourcePath());
                        }
                    }
                } finally { values.close(); }
            } finally { model.close(); }
        }
        System.out.printf("Bundled inventory audit (not a completed closure): %d documents, %d unmapped import IRIs%n",
                seenPaths.size(), missing.size());
        missing.forEach((iri, sources) -> System.out.printf("Unmapped import %s; referenced by %d documents; example: %s%n",
                iri, sources.size(), sources.first()));
    }
}
