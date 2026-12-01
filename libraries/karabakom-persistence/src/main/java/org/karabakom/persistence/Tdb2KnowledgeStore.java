// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.system.Txn;
import org.apache.jena.tdb2.TDB2Factory;
import org.apache.jena.tdb2.sys.TDBInternal;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.validation.*;
import org.karabakom.setup.Installation;

/** Embedded single-process store. Immutable named packets and snapshot membership live
 * in the same TDB2 transaction as the current pointer. Validation runs inside the
 * writer, so neither the expected base nor the validated assertions can change before
 * publication. Readers copy a selected view while holding one backend read transaction.
 * The application directory marker doubles as the process ownership lock. */
public final class Tdb2KnowledgeStore implements EnterpriseKnowledgeStore {
    private static final String INTERNAL = "urn:karabakom:storage:";
    private static final String GRAPH = "urn:karabakom:enterprise:";
    private static final String ROOT = INTERNAL + "store";
    private static final String MARKER = "Karabakom TDB2 store 1\n";
    private final Dataset dataset;
    private final Installation.ConfiguredStorage configuration;
    private final FileChannel owner;
    private final ReentrantReadWriteLock lifecycle = new ReentrantReadWriteLock(true);
    private boolean closed;

    private Tdb2KnowledgeStore(Dataset dataset, Installation.ConfiguredStorage configuration, FileChannel owner) {
        this.dataset = dataset;
        this.configuration = configuration;
        this.owner = owner;
    }

    /** Creates format 1 in an empty or absent configured directory. */
    public static EnterpriseKnowledgeStore create(Installation installation) throws IOException {
        return connect(installation, true);
    }

    /** Opens the existing accepted store. A missing marker or database is an error. */
    public static EnterpriseKnowledgeStore open(Installation installation) throws IOException {
        return connect(installation, false);
    }

    private static EnterpriseKnowledgeStore connect(Installation installation, boolean create) throws IOException {
        var config = installation.configuredStorage();
        FileChannel channel = null;
        Dataset database = null;
        Path dir = config.directory();
        try {
            if (create) {
                Files.createDirectories(dir);
                try (var files = Files.list(dir)) {
                    if (files.findAny().isPresent()) throw new IOException("Create requires an empty directory: " + dir);
                }
            }
            Path marker = dir.resolve("karabakom.store");
            channel = create ? FileChannel.open(marker, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
                    : FileChannel.open(marker, StandardOpenOption.READ, StandardOpenOption.WRITE);
            try {
                if (channel.tryLock() == null) throw new IOException("Store already owned: " + dir);
            } catch (java.nio.channels.OverlappingFileLockException busy) {
                throw new IOException("Store already owned: " + dir, busy);
            }
            if (create) {
                var header = java.nio.charset.StandardCharsets.US_ASCII.encode(MARKER);
                while (header.hasRemaining()) channel.write(header);
                channel.force(true);
            } else if (!recognized(channel)) {
                throw new IOException("Unrecognized Karabakom store marker in " + dir);
            }
            Path data = dir.resolve("database");
            if (create) Files.createDirectory(data);
            else try (var files = Files.list(data)) {
                if (files.noneMatch(p -> Files.isDirectory(p) && p.getFileName().toString().matches("Data-[0-9]+")))
                    throw new IOException("Missing TDB2 data in " + data);
            }
            database = TDB2Factory.connectDataset(data.toString());
            var store = new Tdb2KnowledgeStore(database, config, channel);
            if (create) Txn.executeWrite(database, store::initialize);
            store.transaction(false, () -> {
                store.checkInventory(store.history());
                return null;
            });
            return store;
        } catch (IOException | RuntimeException | Error failure) {
            try {
                if (database != null) release(database);
            } finally {
                try { if (channel != null) channel.close(); }
                finally { config.ontology().close(); }
            }
            throw failure;
        }
    }

    private static boolean recognized(FileChannel channel) throws IOException {
        if (channel.size() != MARKER.length()) return false;
        var buffer = java.nio.ByteBuffer.allocate(MARKER.length());
        while (buffer.hasRemaining()) if (channel.read(buffer) < 0) return false;
        return MARKER.contentEquals(java.nio.charset.StandardCharsets.US_ASCII.decode(buffer.flip()));
    }

    private Model index() { return dataset.getNamedModel(INTERNAL + "index"); }
    private Resource root() { return index().getResource(ROOT); }
    private Property field(String name) { return ResourceFactory.createProperty(INTERNAL + name); }

    private void initialize() {
        root().addLiteral(field("format"), 1).addProperty(field("identity"), UUID.randomUUID().toString())
                .addProperty(field("composition"), configuration.ontology().identity());
        publish(null, Set.of(), Set.of());
    }

    private String value(Resource r, String key) {
        var values = r.listProperties(field(key)).toList();
        if (values.size() != 1) throw new IllegalStateException("Invalid stored " + key + " on " + r);
        return values.getFirst().getString();
    }

    private Metadata metadata() {
        if (!"1".equals(value(root(), "format"))) throw new IllegalStateException("Unsupported storage format");
        String composition = value(root(), "composition");
        if (!configuration.ontology().identity().equals(composition))
            throw new IllegalStateException("Ontology composition mismatch: store requires " + composition);
        return new Metadata(UUID.fromString(value(root(), "identity")), composition, 1);
    }

    private Set<String> members(Resource r, String key) {
        var result = new TreeSet<String>();
        for (var item : r.listProperties(field(key)).toList()) {
            String name = item.getString();
            descriptor(name);
            if (!dataset.containsNamedModel(name)) throw new IllegalStateException("Missing definition " + name);
            result.add(name);
        }
        return result;
    }

    private Snapshot load(UUID id) {
        var r = index().getResource(INTERNAL + id);
        if (!r.hasProperty(field("created"))) throw new IllegalArgumentException("Unknown snapshot " + id);
        return new Snapshot(id, r.hasProperty(field("parent")) ? Optional.of(UUID.fromString(value(r, "parent")))
                : Optional.empty(), Instant.parse(value(r, "created")), metadata(), members(r, "active"), members(r, "reference"));
    }

    private UUID head() { return UUID.fromString(value(root(), "current")); }

    private Snapshot publish(UUID parent, Set<String> active, Set<String> references) {
        UUID id = UUID.randomUUID();
        var r = index().getResource(INTERNAL + id);
        r.addProperty(field("created"), Instant.now().toString());
        if (parent != null) r.addProperty(field("parent"), parent.toString());
        for (String name : active) r.addProperty(field("active"), name);
        for (String name : references) r.addProperty(field("reference"), name);
        root().removeAll(field("current")).addProperty(field("current"), id.toString());
        return load(id);
    }

    private <T> T transaction(boolean write, Supplier<T> work) {
        lifecycle.readLock().lock();
        try {
            if (closed) throw new IllegalStateException("Store is closed");
            return write ? Txn.calculateWrite(dataset, work) : Txn.calculateRead(dataset, work);
        } finally { lifecycle.readLock().unlock(); }
    }

    @Override public Snapshot current() { return transaction(false, () -> load(head())); }
    @Override public Snapshot snapshot(UUID id) { return transaction(false, () -> load(id)); }

    @Override public List<Snapshot> snapshots() {
        return transaction(false, this::history);
    }

    private List<Snapshot> history() {
        var history = new ArrayList<Snapshot>();
        var seen = new HashSet<UUID>();
        var next = Optional.of(head());
        while (next.isPresent()) {
            var item = load(next.get());
            if (!seen.add(item.id())) throw new IllegalStateException("Cyclic snapshot history");
            history.add(item);
            next = item.parent();
        }
        return List.copyOf(history);
    }

    private void checkInventory(List<Snapshot> history) {
        var graphs = new HashSet<String>();
        graphs.add(INTERNAL + "index");
        long statements = 4;
        for (var item : history) {
            if (!Collections.disjoint(item.active(), item.references()))
                throw new IllegalStateException("Ambiguous snapshot membership " + item.id());
            graphs.addAll(item.active());
            graphs.addAll(item.references());
            statements += 1L + (item.parent().isPresent() ? 1 : 0) + item.active().size() + item.references().size();
        }
        var stored = new HashSet<String>();
        dataset.listNames().forEachRemaining(stored::add);
        if (index().size() != statements || !stored.equals(graphs) || !dataset.getDefaultModel().isEmpty())
            throw new IllegalStateException("Unexpected stored graphs or metadata outside the committed lineage");
    }

    private static GraphDescriptor descriptor(String name) {
        if (!name.matches(GRAPH + "(assertions|governance|evidence):[a-zA-Z0-9._-]+"))
            throw new IllegalArgumentException("Invalid enterprise graph name: " + name);
        var role = name.startsWith(GRAPH + "evidence:") ? GraphRole.EVIDENCE : GraphRole.ASSERTIONS;
        return new GraphDescriptor("enterprise", name, Optional.empty(), role, Optional.empty());
    }

    private SemanticEngine compose(Set<String> names) {
        var models = new LinkedHashMap<GraphDescriptor, Model>();
        for (String name : new TreeSet<>(names)) {
            var desc = descriptor(name);
            if (!dataset.containsNamedModel(name)) throw new IllegalArgumentException("Unknown enterprise graph " + name);
            models.put(desc, dataset.getNamedModel(name));
        }
        return configuration.ontology().engine().withAssertions(models);
    }

    private static Set<String> union(Set<String> active, Set<String> references) {
        var result = new TreeSet<>(active);
        result.addAll(references);
        return result;
    }

    @Override public SemanticEngine view(UUID id, boolean includeReferences) {
        return transaction(false, () -> {
            var selected = load(id);
            return compose(includeReferences ? union(selected.active(), selected.references()) : selected.active());
        });
    }

    private void define(String name, Model input) {
        descriptor(name);
        if (input.isEmpty()) throw new IllegalArgumentException("Empty description packet " + name);
        if (dataset.containsNamedModel(name)) {
            if (!dataset.getNamedModel(name).isIsomorphicWith(input))
                throw new IllegalArgumentException("Immutable graph conflict " + name);
            return;
        }
        for (var subject : input.listSubjects().toList()) {
            if (subject.isURIResource() && dataset.asDatasetGraph().contains(org.apache.jena.graph.Node.ANY,
                    subject.asNode(), org.apache.jena.graph.Node.ANY, org.apache.jena.graph.Node.ANY))
                throw new IllegalArgumentException("Subject already defined in another packet: " + subject);
        }
        var stored = dataset.getNamedModel(name);
        org.karabakom.engine.ontology.OntologyLoader.merge(input, stored);
        if (!stored.isIsomorphicWith(input))
            throw new IllegalArgumentException("The backend could not preserve the submitted RDF terms in " + name);
    }

    @Override public Commit commit(UUID base, Map<String, Model> definitions, Set<String> active, Set<String> references) {
        return commit(base, definitions, active, references, () -> {});
    }

    // Package-private seam for exercising an exception after every publication write.
    Commit commit(UUID base, Map<String, Model> definitions, Set<String> active, Set<String> references,
            Runnable beforeCommit) {
        var current = Set.copyOf(active);
        var pins = Set.copyOf(references);
        var inputs = Map.copyOf(definitions);
        if (!Collections.disjoint(current, pins) || !current.containsAll(inputs.keySet()))
            throw new IllegalArgumentException("New definitions require active membership disjoint from historical pins");
        return transaction(true, () -> {
            if (!head().equals(base)) throw new IllegalStateException("Unknown or stale base snapshot " + base);
            inputs.forEach(this::define);
            var names = union(current, pins);
            try (var engine = compose(names)) {
                var scope = QueryScope.selectedGraphs(engine.sparql().graphs().stream()
                        .filter(g -> g.role() == GraphRole.ONTOLOGY || g.role() == GraphRole.ASSERTIONS || names.contains(g.graphIri()))
                        .map(GraphDescriptor::graphIri).toList());
                var report = engine.validate(scope, configuration.shapes(), ValidationOptions.defaults());
                if (report.status() != ValidationResult.Status.COMPLETE || report.outcome() != ValidationResult.Outcome.CONFORMANT)
                    throw new IllegalArgumentException("Enterprise validation failed: " + report.status() + "/"
                            + report.outcome() + " " + report.limitation() + " " + report.findings().stream().limit(10).toList());
                var assertions = ModelFactory.createDefaultModel();
                try {
                    names.forEach(name -> assertions.add(dataset.getNamedModel(name)));
                    EnterpriseReferences.verify(configuration.ontology().engine(), assertions);
                } finally { assertions.close(); }
                var snapshot = publish(base, current, pins);
                beforeCommit.run();
                return new Commit(snapshot, report);
            }
        });
    }

    private static void release(Dataset dataset) {
        var graph = dataset.asDatasetGraph();
        dataset.close();
        TDBInternal.expel(graph);
    }

    @Override public void close() throws IOException {
        lifecycle.writeLock().lock();
        try {
            if (!closed) {
                closed = true;
                try { release(dataset); }
                finally {
                    try { owner.close(); }
                    finally { configuration.ontology().close(); }
                }
            }
        } finally { lifecycle.writeLock().unlock(); }
    }
}
