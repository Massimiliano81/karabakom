// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Supplier;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.OWL2;
import org.apache.jena.vocabulary.RDF;
import org.karabakom.engine.exception.OntologyLoadException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads a complete local owl:imports closure using the existing resolver and parser.
 *
 * <p>An iterative breadth-first traversal sorts each document's import IRIs and
 * schedules each exact identifier once. Parent pointers retain a shortest discovery
 * path for diagnostics without copying paths at every level. Cycles, self-imports
 * and shared dependencies are ordinary graph edges, not errors. All owl:imports
 * statements in each document are followed, regardless of their subject.
 *
 * <p>Deduplication is deliberately by requested IRI, not physical path or declared
 * ontology identity. The resolver assigns the requested IRI as initial parsing
 * base, so distinct aliases can change relative RDF terms even for the same file.
 * Each alias therefore counts as a separate document parsing operation. Exact
 * repeated identifiers reuse the same document, including its blank nodes.
 *
 * <p>Each temporary model is merged with document-scoped fresh blank nodes and
 * closed immediately. Only the aggregate, metadata and traversal state survive
 * between iterations. On failure the partial aggregate is closed; on success its
 * ownership transfers to {@link OntologyLoadResult}. Progressive loading instead
 * merges directly into caller-selected models without an intermediate aggregate.
 * No reasoning, remote fallback or global Jena configuration is used. Class loaders supplied to the
 * underlying services must obey their local-only trust contract.
 *
 * <p>Instances hold immutable configuration and can serve concurrent independent
 * loads if the underlying resource loader supports it. Returned models are mutable
 * and are not thread safe. The default document limit is effectively unbounded;
 * callers may configure a positive bound for their workload.
 */
public final class OntologyLoader {
    private static final Logger LOG = LoggerFactory.getLogger(OntologyLoader.class);
    private final OntologyResourceLoader resourceLoader;
    private final OntologyResolver resolver;
    private final Function<ResolvedOntologyResource, Model> readDocument;
    private final Supplier<Model> createAggregate;
    private final int maxDocuments;

    /**
     * Creates a loader without a practical document-count restriction.
     * @param resolver local catalog resolver
     * @param resourceLoader local RDF parser and resource access service
     */
    public OntologyLoader(OntologyResolver resolver, OntologyResourceLoader resourceLoader) {
        this(resolver, resourceLoader, Integer.MAX_VALUE);
    }

    /**
     * Creates a loader with a caller-selected document limit.
     * @param resolver local catalog resolver
     * @param resourceLoader local RDF parser and resource access service
     * @param maxDocuments positive maximum number of distinct requested IRIs
     * @throws IllegalArgumentException if the limit is not positive
     * @throws NullPointerException if either service is null
     */
    public OntologyLoader(OntologyResolver resolver, OntologyResourceLoader resourceLoader, int maxDocuments) {
        this(resolver, reader(resourceLoader), ModelFactory::createDefaultModel, maxDocuments, resourceLoader);
    }

    /** Internal ownership seam for verifying cleanup without replacing public services. */
    OntologyLoader(OntologyResolver resolver, Function<ResolvedOntologyResource, Model> readDocument,
            Supplier<Model> createAggregate, int maxDocuments) {
        this(resolver, readDocument, createAggregate, maxDocuments, new OntologyResourceLoader());
    }

    private OntologyLoader(OntologyResolver resolver, Function<ResolvedOntologyResource, Model> readDocument,
            Supplier<Model> createAggregate, int maxDocuments, OntologyResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
        this.resolver = Objects.requireNonNull(resolver);
        this.readDocument = Objects.requireNonNull(readDocument);
        this.createAggregate = Objects.requireNonNull(createAggregate);
        if (maxDocuments <= 0) { throw new IllegalArgumentException("Document limit must be positive"); }
        this.maxDocuments = maxDocuments;
    }

    /**
     * Parses one local RDF resource using the same class loader as the closure.
     * @param resourcePath classpath path with a supported RDF syntax extension
     * @param baseIri absolute parsing base
     * @return caller-owned model containing only this resource
     */
    public Model loadResource(String resourcePath, String baseIri) {
        return resourceLoader.load(resourcePath, baseIri);
    }

    /** Delegates both syntax selection and all resource access to the existing loader. */
    private static Function<ResolvedOntologyResource, Model> reader(OntologyResourceLoader loader) {
        Objects.requireNonNull(loader);
        return loader::loadResolved;
    }

    /**
     * Loads the root and every reachable mandatory import, or fails atomically.
     * @param rootIri absolute ontology or version identifier
     * @return caller-owned result to close after use
     * @throws IllegalArgumentException if the root identifier is null, relative or malformed
     * @throws OntologyLoadException if resolution, parsing, import interpretation or the limit fails
     */
    public OntologyLoadResult load(String rootIri) {
        long started = System.nanoTime();
        var root = resolveRoot(rootIri);
        Model aggregate = createAggregate.get();
        boolean success = false;
        try {
            var summary = traverse(root, List.of(), ignored -> aggregate, started);
            var result = new OntologyLoadResult(rootIri, aggregate, summary.documents(), summary.duration());
            success = true;
            return result;
        } finally {
            if (!success) { aggregate.close(); }
        }
    }

    /**
     * Loads each document directly into a caller-selected destination model.
     *
     * <p>The destination callback receives immutable metadata before aggregation
     * loses document boundaries. The loader standardizes blank nodes apart and
     * merges into the returned model, then closes its temporary document. No
     * aggregate model is allocated. Destinations remain caller-owned and are
     * never closed here. The caller must establish any required transaction and
     * roll it back if resolution, parsing, the callback or merging fails.
     *
     * @param rootIri absolute root identifier
     * @param destination selects a writable destination for each document
     * @return immutable metadata and timing, without owning any models
     * @throws IllegalArgumentException if the root is invalid
     * @throws OntologyLoadException on any mandatory document or destination failure
     */
    public OntologyLoadSummary loadInto(String rootIri, Function<LoadedOntology, Model> destination) {
        Objects.requireNonNull(destination, "Destination callback must not be null");
        long started = System.nanoTime();
        return traverse(resolveRoot(rootIri), List.of(), destination, started);
    }

    /** Resolves several explicit roots in one traversal. Shared import IRIs are visited once. */
    public OntologyLoadSummary loadSelectedInto(String rootIri, List<String> additionalRoots,
            Function<LoadedOntology, Model> destination) {
        long started = System.nanoTime();
        return traverse(resolveRoot(rootIri), additionalRoots, destination, started);
    }

    /** Validates before resource allocation and preserves root-resolution diagnostics. */
    private ResolvedOntologyResource resolveRoot(String rootIri) {
        // Resolve once before allocation; input validation remains the resolver's responsibility.
        ResolvedOntologyResource root;
        try {
            root = resolver.resolve(rootIri);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new OntologyLoadException(List.of(rootIri), e);
        }
        return root;
    }

    /** Shared breadth-first traversal for aggregate and progressive loading. */
    private OntologyLoadSummary traverse(ResolvedOntologyResource root, List<String> additionalRoots,
            Function<LoadedOntology, Model> destination, long started) {
        String rootIri = root.requestedIri();
        LOG.info("Loading ontology closure rooted at {}", rootIri);
        var parents = new LinkedHashMap<String, String>();
        parents.put(rootIri, null);
        var pending = new ArrayDeque<String>();
        pending.add(rootIri);
        for (String selected : new TreeSet<>(additionalRoots)) {
            if (!parents.containsKey(selected)) {
                parents.put(selected, null);
                pending.add(selected);
            }
        }
        var documents = new ArrayList<LoadedOntology>();
        var identities = new HashMap<String, String>();
        while (!pending.isEmpty()) {
            String iri = pending.removeFirst();
            try {
                if (documents.size() >= maxDocuments) {
                    throw new IllegalStateException("Document limit exceeded: " + maxDocuments);
                }
                var resource = iri.equals(rootIri) ? root : resolver.resolve(iri);
                LOG.debug("Loading ontology document {} from {} with base {}", iri,
                        resource.resourcePath(), resource.baseIri());
                Model document = readDocument.apply(resource);
                try {
                    var metadata = describe(resource, document);
                    for (var identity : java.util.stream.Stream.concat(metadata.ontologyIris().stream(),
                            metadata.versionIris().stream()).toList()) {
                        var previous = identities.putIfAbsent(identity, resource.resourcePath());
                        if (previous != null && !previous.equals(resource.resourcePath())) {
                            throw new IllegalArgumentException("Conflicting ontology identity " + identity
                                    + " in " + previous + " and " + resource.resourcePath());
                        }
                    }
                    merge(document, Objects.requireNonNull(destination.apply(metadata), "Destination model must not be null"));
                    documents.add(metadata);
                    for (String target : metadata.directImports()) {
                        if (parents.containsKey(target)) {
                            LOG.debug("Already scheduled ontology dependency {} imported by {}", target, iri);
                        } else {
                            parents.put(target, iri);
                            pending.addLast(target);
                        }
                    }
                } finally {
                    document.close();
                }
            } catch (RuntimeException e) {
                throw new OntologyLoadException(path(iri, parents), e);
            }
        }
        var summary = new OntologyLoadSummary(rootIri, documents, Duration.ofNanos(System.nanoTime() - started));
        LOG.info("Loaded ontology closure {}: {} documents in {} ms", rootIri,
                summary.documents().size(), summary.duration().toMillis());
        return summary;
    }

    /** Extracts sorted metadata while rejecting import values that cannot identify documents. */
    private static LoadedOntology describe(ResolvedOntologyResource resource, Model model) {
        var imports = new TreeSet<String>();
        var iterator = model.listObjectsOfProperty(OWL.imports);
        try {
            while (iterator.hasNext()) {
                var value = iterator.next();
                if (!value.isURIResource() || !URI.create(value.asResource().getURI()).isAbsolute()) {
                    throw new IllegalArgumentException("owl:imports must have an absolute IRI value: " + value);
                }
                imports.add(value.asResource().getURI());
            }
        } finally { iterator.close(); }
        var identities = new TreeSet<String>();
        var versions = new TreeSet<String>();
        var headers = model.listResourcesWithProperty(RDF.type, OWL.Ontology);
        try {
            while (headers.hasNext()) {
                var header = headers.next();
                if (header.isURIResource()) { identities.add(header.getURI()); }
                var values = model.listObjectsOfProperty(header, OWL2.versionIRI);
                try {
                    while (values.hasNext()) {
                        var value = values.next();
                        if (value.isURIResource()) { versions.add(value.asResource().getURI()); }
                    }
                } finally { values.close(); }
            }
        } finally { headers.close(); }
        var terms = new TreeSet<String>();
        var types = model.listStatements(null, RDF.type, (org.apache.jena.rdf.model.RDFNode) null);
        try {
            while (types.hasNext()) {
                var statement = types.next();
                if (!statement.getSubject().isURIResource() || !statement.getObject().isURIResource()) continue;
                String type = statement.getResource().getURI();
                if (type.equals(OWL.Class.getURI()) || type.equals(OWL.NamedIndividual.getURI())
                        || type.equals(OWL.ObjectProperty.getURI())
                        || type.equals(OWL.DatatypeProperty.getURI()) || type.equals(OWL.AnnotationProperty.getURI())
                        || type.equals("http://www.w3.org/2004/02/skos/core#Concept")
                        || type.equals("http://www.w3.org/2000/01/rdf-schema#Datatype")
                        || type.equals("https://karabakom.org/karabakom/ontology/capability/Capability"))
                    terms.add(statement.getSubject().getURI());
            }
        } finally { types.close(); }
        return new LoadedOntology(resource, List.copyOf(identities), List.copyOf(versions),
                List.copyOf(imports), List.copyOf(terms), model.size());
    }

    /** Standardizes blank nodes apart per document, retaining repeated nodes within it. */
    public static void merge(Model source, Model target) {
        var blanks = new HashMap<Node, Node>();
        var triples = source.getGraph().find();
        try {
            while (triples.hasNext()) {
                var triple = triples.next();
                target.getGraph().add(Triple.create(rename(triple.getSubject(), blanks),
                        triple.getPredicate(), rename(triple.getObject(), blanks)));
            }
        } finally { triples.close(); }
    }

    /** Allocates a fresh aggregate blank node only on its first use in this document. */
    private static Node rename(Node node, Map<Node, Node> blanks) {
        return node.isBlank() ? blanks.computeIfAbsent(node, ignored -> NodeFactory.createBlankNode()) : node;
    }

    /** Reconstructs a diagnostic path iteratively, including failures in deep closures. */
    private static List<String> path(String iri, Map<String, String> parents) {
        var path = new ArrayList<String>();
        for (String current = iri; current != null; current = parents.get(current)) { path.add(current); }
        Collections.reverse(path);
        return path;
    }
}
