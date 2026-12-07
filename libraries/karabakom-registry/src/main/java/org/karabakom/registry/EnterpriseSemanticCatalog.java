// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.apache.jena.graph.Node;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.vocabulary.OWL;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.karabakom.engine.explorer.ConceptDescriptor;
import org.karabakom.engine.explorer.ExplorerOptions;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.persistence.EnterpriseKnowledgeStore;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;

/** Governed provider-free authoring over the installation's immutable enterprise packets.
 * One snapshot is the vocabulary edition; only its active catalog packets are projected.
 * The caller owns the store and verifier. This service owns no store, engine or model. */
public final class EnterpriseSemanticCatalog {
    private static final String GRAPH = "urn:karabakom:enterprise:vocabulary:v-";
    private static final String CAPABILITY = "https://karabakom.org/karabakom/ontology/capability/Capability";
    private static final String NATIVE = "https://karabakom.org/karabakom/ontology/";
    private static final String STANDARD_READ = "urn:karabakom:catalog:standard-read";
    private final EnterpriseKnowledgeStore store;
    private final ResourceServer security;

    /** Supported authoring kinds with distinct RDF interpretations. */
    public enum Kind { OWL_CLASS, SKOS_CONCEPT, CAPABILITY, STANDARD_TERM }
    /** One type-correct formal relationship. */
    public enum Relation { SUBCLASS, SKOS_BROADER }
    public record Relationship(Relation relation, String target) {}
    /** Typed authoring request; the namespace grant, not the label, controls identity. */
    public record Definition(String namespace, String localName, Kind kind, String label,
            String description, Relation relation, String target, Set<String> alternativeLabels,
            Set<String> synonyms, Set<Relationship> relationships) {
        public Definition(String namespace, String localName, Kind kind, String label,
                String description, Relation relation, String target) {
            this(namespace, localName, kind, label, description, relation, target, Set.of(), Set.of(), Set.of());
        }
        /** Reject malformed or incomplete requests before any store operation. */
        public Definition {
            Objects.requireNonNull(kind);
            if (namespace == null || !URI.create(namespace).isAbsolute()
                    || !(namespace.endsWith("/") || namespace.endsWith("#") || namespace.endsWith(":"))
                    || namespace.startsWith(NATIVE) || namespace.startsWith("urn:karabakom:")
                    || namespace.startsWith("http://www.w3.org/")
                    || namespace.startsWith("https://www.w3.org/"))
                throw new IllegalArgumentException("INVALID_NAMESPACE");
            if (localName == null || !localName.matches("[A-Za-z][A-Za-z0-9_-]{0,63}"))
                throw new IllegalArgumentException("INVALID_LOCAL_NAME");
            if (label == null || label.isBlank() || label.length() > 160 || label.chars().anyMatch(Character::isISOControl)
                    || description == null || description.isBlank() || description.length() > 1024
                    || description.chars().anyMatch(Character::isISOControl))
                throw new IllegalArgumentException("INVALID_DEFINITION");
            if (kind == Kind.STANDARD_TERM || relation == null && target != null
                    || relation != null && (target == null || !URI.create(target).isAbsolute()
                            || relation == Relation.SUBCLASS && kind != Kind.OWL_CLASS
                            || relation == Relation.SKOS_BROADER && kind != Kind.SKOS_CONCEPT))
                throw new IllegalArgumentException("INVALID_RELATIONSHIP");
            alternativeLabels = Set.copyOf(alternativeLabels);
            synonyms = Set.copyOf(synonyms);
            relationships = Set.copyOf(relationships);
            for (String value : alternativeLabels) checkLexical(value);
            for (String value : synonyms) checkLexical(value);
            for (Relationship edge : relationships) {
                if (edge == null || edge.relation() == null || edge.target() == null
                        || !URI.create(edge.target()).isAbsolute()
                        || edge.relation() == Relation.SUBCLASS && kind != Kind.OWL_CLASS
                        || edge.relation() == Relation.SKOS_BROADER && kind != Kind.SKOS_CONCEPT)
                    throw new IllegalArgumentException("INVALID_RELATIONSHIP");
            }
        }
        /** Stable canonical identity, independent of packet and snapshot identifiers. */
        public String iri() { return namespace + localName; }
    }
    private static void checkLexical(String value) {
        if (value == null || value.isBlank() || value.length() > 160
                || value.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("INVALID_DEFINITION");
    }
    /** Active concept and the exact installation edition that authorized its visibility. */
    public record Entry(String iri, Kind kind, String graph, UUID edition, ConceptDescriptor description) {}

    /** Bind this service to one installed enterprise store and its current authorization policy. */
    public EnterpriseSemanticCatalog(EnterpriseKnowledgeStore store, ResourceServer security) {
        this.store = Objects.requireNonNull(store);
        this.security = Objects.requireNonNull(security);
    }

    /** Atomically author and activate one new canonical definition at the expected head.
     * Requires a current registry declaration grant over the exact namespace. */
    public EnterpriseKnowledgeStore.Commit author(ResourceServer.Principal actor, UUID expected,
            Definition definition, UUID correlation) {
        Objects.requireNonNull(definition);
        security.govern(actor, Operation.DECLARATION, Set.of(namespaceGrant(definition.namespace())), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        String iri = definition.iri();
        String graph = graph(iri);
        if (base.active().contains(graph) || base.references().contains(graph)
                || base.active().stream().anyMatch(g -> g.startsWith(graph + "-r-"))
                || base.references().stream().anyMatch(g -> g.startsWith(graph + "-r-")))
            throw new IllegalArgumentException("DUPLICATE_IDENTITY");
        try (var view = store.view(base.id(), false)) {
            if (view.concepts().findConcept(iri, ExplorerOptions.defaults()
                    .withScope(QueryScope.semanticUnion())).isPresent())
                throw new IllegalArgumentException("DUPLICATE_IDENTITY");
            checkTargets(actor, base, definition, correlation, view);
        }
        var model = model(definition);
        try {
            var active = new TreeSet<>(base.active());
            active.add(graph);
            return store.commit(expected, Map.of(graph, model), active, base.references(),
                    () -> security.govern(actor, Operation.DECLARATION,
                            Set.of(namespaceGrant(definition.namespace())), correlation));
        } finally { model.close(); }
    }

    private void checkTargets(ResourceServer.Principal actor, EnterpriseKnowledgeStore.Snapshot base,
            Definition definition, UUID correlation, org.karabakom.engine.SemanticEngine view) {
        for (Relationship edge : edges(definition)) {
                if (activeGraph(base, edge.target()).isPresent())
                    security.govern(actor, Operation.READ,
                            Set.of(namespaceGrant(namespace(edge.target()))), correlation);
                else security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
                var target = view.concepts().findConcept(edge.target(), ExplorerOptions.defaults()
                        .withScope(catalogScope(view, base))).orElseThrow(() ->
                                new IllegalArgumentException("UNKNOWN_RELATIONSHIP_TARGET"));
                String required = edge.relation() == Relation.SUBCLASS ? OWL.Class.getURI()
                        : "http://www.w3.org/2004/02/skos/core#Concept";
                if (target.types().stream().map(Node::getURI).noneMatch(type -> required.equals(type)
                        || edge.relation() == Relation.SUBCLASS && RDFS.Class.getURI().equals(type)))
                    throw new IllegalArgumentException("RELATIONSHIP_TYPE_MISMATCH");
        }
    }

    private static List<Relationship> edges(Definition definition) {
        var result = new ArrayList<Relationship>(definition.relationships());
        if (definition.relation() != null) result.add(new Relationship(definition.relation(), definition.target()));
        return result;
    }

    private static org.apache.jena.rdf.model.Model model(Definition definition) {
        var model = ModelFactory.createDefaultModel();
        var subject = model.createResource(definition.iri());
        subject.addProperty(RDF.type, model.createResource(switch (definition.kind()) {
            case OWL_CLASS -> OWL.Class.getURI();
            case SKOS_CONCEPT -> "http://www.w3.org/2004/02/skos/core#Concept";
            case CAPABILITY -> CAPABILITY;
            case STANDARD_TERM -> throw new IllegalArgumentException("READ_ONLY_STANDARD_TERM");
        }));
        subject.addProperty(RDFS.label, model.createLiteral(definition.label(), "en"));
        subject.addProperty(RDFS.comment, model.createLiteral(definition.description(), "en"));
        for (String value : definition.alternativeLabels())
            subject.addProperty(model.createProperty("http://www.w3.org/2004/02/skos/core#altLabel"),
                    model.createLiteral(value, "en"));
        for (String value : definition.synonyms())
            subject.addProperty(model.createProperty("http://www.w3.org/2004/02/skos/core#hiddenLabel"),
                    model.createLiteral(value, "en"));
        for (Relationship edge : edges(definition)) subject.addProperty(model.createProperty(
                edge.relation() == Relation.SUBCLASS ? RDFS.subClassOf.getURI()
                        : "http://www.w3.org/2004/02/skos/core#broader"), model.createResource(edge.target()));
        return model;
    }

    /** Publish a compatible immutable successor while preserving the canonical IRI. */
    public EnterpriseKnowledgeStore.Commit revise(ResourceServer.Principal actor, UUID expected,
            String predecessor, Definition definition, UUID correlation) {
        Objects.requireNonNull(definition);
        String grant = namespaceGrant(definition.namespace());
        security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        String current = activeGraph(base, definition.iri()).orElseThrow(() ->
                new IllegalArgumentException("INACTIVE_DEFINITION"));
        if (!current.equals(predecessor)) throw new IllegalArgumentException("STALE_PREDECESSOR");
        var proposed = model(definition);
        var previous = store.definition(current);
        try {
            if (!previous.contains(proposed.createResource(definition.iri()), RDF.type,
                    proposed.getResource(switch (definition.kind()) {
                        case OWL_CLASS -> OWL.Class.getURI();
                        case SKOS_CONCEPT -> "http://www.w3.org/2004/02/skos/core#Concept";
                        case CAPABILITY -> CAPABILITY;
                        case STANDARD_TERM -> throw new IllegalArgumentException("READ_ONLY_STANDARD_TERM");
                    }))) throw new IllegalArgumentException("INCOMPATIBLE_REVISION_KIND");
            for (String predicate : List.of(RDFS.subClassOf.getURI(),
                    "http://www.w3.org/2004/02/skos/core#broader")) {
                var property = previous.createProperty(predicate);
                for (var edge : previous.listStatements(null, property, (org.apache.jena.rdf.model.RDFNode)null).toList())
                    if (!proposed.contains(proposed.createResource(definition.iri()), property, edge.getObject()))
                        throw new IllegalArgumentException("REMOVED_FORMAL_RELATIONSHIP");
            }
            try (var view = store.view(base.id(), false)) {
                checkTargets(actor, base, definition, correlation, view);
            }
            if (previous.isIsomorphicWith(proposed))
                return store.reaffirm(expected,
                        () -> security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation));
            String successor = graph(definition.iri()) + "-r-" + UUID.randomUUID();
            return store.revise(expected, predecessor, successor, proposed,
                    () -> security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation));
        } finally { previous.close(); proposed.close(); }
    }

    private static java.util.Optional<String> activeGraph(EnterpriseKnowledgeStore.Snapshot snapshot, String iri) {
        String root = graph(iri);
        var matches = snapshot.active().stream().filter(g -> g.equals(root) || g.startsWith(root + "-r-")).toList();
        if (matches.size() > 1) throw new IllegalStateException("DUPLICATE_ACTIVE_REVISION");
        return matches.stream().findFirst();
    }

    /** Read one catalog identity at a pinned snapshot, excluding private and historical packets.
     * A current read grant over its namespace is required even for historical snapshots. */
    public java.util.Optional<Entry> find(ResourceServer.Principal actor, UUID edition, String iri, UUID correlation) {
        String namespace = namespace(iri);
        security.govern(actor, Operation.READ, Set.of(namespaceGrant(namespace)), correlation);
        var selected = store.snapshot(edition);
        String graph = activeGraph(selected, iri).orElse(null);
        if (graph == null) return java.util.Optional.empty();
        try (var view = store.view(edition, false)) {
            return view.concepts().findConcept(iri, ExplorerOptions.defaults()
                    .withScope(QueryScope.namedGraph(graph)))
                    .map(description -> new Entry(iri, kind(description), graph, edition, description));
        }
    }

    /** Read one immutable installed standard definition at the same pinned snapshot.
     * The separate standard catalog grant is checked before snapshot access. */
    public java.util.Optional<Entry> findInstalled(ResourceServer.Principal actor, UUID edition,
            String iri, UUID correlation) {
        namespace(iri);
        security.govern(actor, Operation.READ, Set.of(STANDARD_READ), correlation);
        store.snapshot(edition);
        try (var view = store.view(edition, false)) {
            return view.concepts().findConcept(iri, ExplorerOptions.defaults())
                    .map(description -> new Entry(iri, standardKind(description),
                            description.graphIris().getFirst(), edition, description));
        }
    }

    /** Atomically remove current membership while retaining its immutable packet as history. */
    public EnterpriseKnowledgeStore.Commit retire(ResourceServer.Principal actor, UUID expected,
            String iri, UUID correlation) {
        String grant = namespaceGrant(namespace(iri));
        security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation);
        var base = store.current();
        if (!base.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
        String graph = activeGraph(base, iri).orElseThrow(() ->
                new IllegalArgumentException("INACTIVE_DEFINITION"));
        var active = new TreeSet<>(base.active());
        active.remove(graph);
        var history = new TreeSet<>(base.references());
        history.add(graph);
        return store.commit(expected, Map.of(), active, history,
                () -> security.govern(actor, Operation.DECLARATION, Set.of(grant), correlation));
    }

    private static QueryScope catalogScope(org.karabakom.engine.SemanticEngine view,
            EnterpriseKnowledgeStore.Snapshot snapshot) {
        var graphs = new ArrayList<String>();
        view.sparql().graphs().stream().filter(g -> g.role() == org.karabakom.engine.graph.GraphRole.ONTOLOGY)
                .forEach(g -> graphs.add(g.graphIri()));
        snapshot.active().stream().filter(g -> g.startsWith(GRAPH)).forEach(graphs::add);
        return QueryScope.selectedGraphs(graphs);
    }

    private static Kind kind(ConceptDescriptor description) {
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.Class.getURI()::equals)) return Kind.OWL_CLASS;
        if (description.types().stream().map(Node::getURI).anyMatch(
                "http://www.w3.org/2004/02/skos/core#Concept"::equals)) return Kind.SKOS_CONCEPT;
        if (description.types().stream().map(Node::getURI).anyMatch(CAPABILITY::equals)) return Kind.CAPABILITY;
        throw new IllegalStateException("INVALID_CATALOG_DEFINITION");
    }

    private static Kind standardKind(ConceptDescriptor description) {
        if (description.types().stream().map(Node::getURI).anyMatch(OWL.Class.getURI()::equals)) return Kind.OWL_CLASS;
        if (description.types().stream().map(Node::getURI).anyMatch(
                "http://www.w3.org/2004/02/skos/core#Concept"::equals)) return Kind.SKOS_CONCEPT;
        return Kind.STANDARD_TERM;
    }

    private static String namespace(String iri) {
        if (iri == null || !URI.create(iri).isAbsolute()) throw new IllegalArgumentException("INVALID_IDENTITY");
        int split = Math.max(iri.lastIndexOf('/'), Math.max(iri.lastIndexOf('#'), iri.lastIndexOf(':')));
        if (split < 0 || split == iri.length() - 1) throw new IllegalArgumentException("INVALID_IDENTITY");
        return iri.substring(0, split + 1);
    }

    /** Exact administrator grant key for an HTTPS or URN namespace. */
    public static String namespaceGrant(String namespace) {
        if (namespace == null || !URI.create(namespace).isAbsolute()
                || !(namespace.endsWith("/") || namespace.endsWith("#") || namespace.endsWith(":")))
            throw new IllegalArgumentException("INVALID_NAMESPACE");
        return "urn:karabakom:catalog:namespace:" + hash(namespace);
    }

    private static String graph(String iri) {
        return GRAPH + hash(iri);
    }

    private static String hash(String iri) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(iri.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
