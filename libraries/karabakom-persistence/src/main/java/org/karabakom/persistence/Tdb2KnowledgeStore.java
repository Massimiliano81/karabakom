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
public final class Tdb2KnowledgeStore implements EnterpriseKnowledgeStore, RegistrationInbox, RegistryJournal {
    private static final com.google.gson.Gson JSON = new com.google.gson.Gson();
    private static final String INTERNAL = "urn:karabakom:storage:";
    private static final String INBOX = INTERNAL + "registration-inbox";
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
        if (stored.contains(INBOX)) graphs.add(INBOX);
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

    private Resource workflow(UUID id) { return inbox().getResource(INBOX + ":workflow:" + id); }

    private Optional<Decision> decision(UUID id) {
        var row = workflow(id).getProperty(field("latest"));
        if (row == null) return Optional.empty();
        return Optional.of(JSON.fromJson(row.getResource().getRequiredProperty(field("decision"))
                .getString(), Decision.class));
    }

    @Override public Optional<Decision> latest(UUID id) { return transaction(false, () -> decision(id)); }

    @Override public List<UUID> list(Optional<UUID> after, java.util.function.Predicate<Pending> visible) {
        return transaction(false, () -> {
            var page = new TreeSet<UUID>();
            var receipts = inbox().listResourcesWithProperty(field("received"));
            long started = System.nanoTime();
            try {
                for (int scanned = 0; receipts.hasNext(); scanned++) {
                    if (scanned >= 10000 || System.nanoTime() - started > 2_000_000_000L)
                        throw new IllegalArgumentException("RATE_LIMITED");
                    var receipt = receipts.next();
                    UUID id = UUID.fromString(receipt.getURI().substring(INBOX.length() + 1));
                    if (after.isPresent() && id.compareTo(after.get()) <= 0 ||
                            page.size() == 16 && id.compareTo(page.last()) >= 0) continue;
                    if (visible.test(readPending(id).orElseThrow())) {
                        page.add(id);
                        if (page.size() > 16) page.pollLast();
                    }
                }
            } finally { receipts.close(); }
            return List.copyOf(page);
        });
    }

    @Override public Inspection inspect(UUID registration) {
        return transaction(false, () -> {
            var latest = decision(registration);
            var approval = latest.filter(d -> "APPROVED".equals(d.state()));
            if (latest.filter(d -> "PUBLISHED".equals(d.state())).isPresent())
                approval = Optional.of(referencedDecision(latest.get()));
            var validation = latest.filter(d -> "VALIDATED".equals(d.state()));
            if (approval.isPresent()) validation = Optional.of(referencedDecision(approval.get()));
            return new Inspection(head(), latest, validation, approval, recent(registration,8));
        });
    }

    private Decision referencedDecision(Decision decision) {
        var id = UUID.fromString(decision.evidence().split(" ",2)[0]);
        return JSON.fromJson(value(event(id),"decision"), Decision.class);
    }

    private List<Decision> recent(UUID registration, int limit) {
        var decisions = new ArrayList<Decision>();
        var row = workflow(registration).getProperty(field("lastEvent"));
        while (row != null && decisions.size() < limit) {
            var event = row.getResource();
            decisions.add(JSON.fromJson(value(event, "decision"), Decision.class));
            row = event.getProperty(field("previous"));
        }
        return List.copyOf(decisions);
    }

    @Override public Decision withdraw(UUID registration, UUID base, String packetGraph, String offering, String actor, String policy,
            String reason, Runnable authorize) {
        return transaction(true, () -> {
            requireBase(base);
            var outcome = decision(registration).orElseThrow();
            var snapshot = load(base);
            if (!"PUBLISHED".equals(outcome.state()) || packetGraph == null || !snapshot.active().contains(packetGraph))
                throw new IllegalStateException("PLAN_MISMATCH");
            var active = new TreeSet<>(snapshot.active());
            var packet = dataset.getNamedModel(packetGraph);
            if (packet.size() > 512 || !packet.listSubjects().toSet().equals(Set.of(packet.getResource(offering))))
                throw new IllegalArgumentException("WITHDRAWAL_REQUIRES_INDEPENDENT_PACKET");
            active.remove(packetGraph);
            long count = 0;
            for (String graph : active) {
                var contents = dataset.getNamedModel(graph);
                count += contents.size();
                if (count > ValidationOptions.defaults().maxDataTriples()) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                var statements = contents.listStatements();
                try {
                    while (statements.hasNext()) {
                        var object = statements.next().getObject();
                        if (object.isURIResource() && offering.equals(object.asResource().getURI()) ||
                                object.isLiteral() && offering.equals(object.asLiteral().getLexicalForm()))
                            throw new IllegalArgumentException("REQUIRED_CURRENT_DEPENDENCY");
                    }
                } finally { statements.close(); }
            }
            var empty = ModelFactory.createDefaultModel();
            try { validateCandidate(empty, union(active, snapshot.references())); }
            finally { empty.close(); }
            var result = publish(base, active, snapshot.references());
            var event = new Decision(UUID.randomUUID(), registration, "WITHDRAWN", base, result.id(), outcome.plan(),
                    actor, policy, reason + " " + offering, Instant.now().toString());
            link(event);
            authorize.run();
            return event;
        });
    }

    private Decision append(UUID registration, String state, UUID base, UUID snapshot, String plan, String actor,
            String policy, String evidence, Runnable authorize) {
        var stored = new Decision(UUID.randomUUID(), registration, state, base, snapshot, plan, actor, policy,
                evidence, Instant.now().toString());
        var event = link(stored);
        workflow(registration).removeAll(field("latest")).addProperty(field("latest"), event);
        authorize.run();
        return stored;
    }

    private Resource link(Decision decision) {
        var workflow = workflow(decision.registration());
        var event = event(decision.id());
        var prior = workflow.getProperty(field("lastEvent"));
        if (prior != null) event.addProperty(field("previous"), prior.getResource());
        event.addProperty(field("decision"), JSON.toJson(decision));
        workflow.removeAll(field("lastEvent")).addProperty(field("lastEvent"), event);
        return event;
    }

    @Override public void recordDenial(UUID correlation, UUID target, String actor, String operation, String policy) {
        transaction(true, () -> {
            // A denied lookup never resolves the target and cannot create a workflow for that identifier.
            var event = inbox().getResource(INBOX + ":denial:" + UUID.randomUUID());
            event.addProperty(field("diagnostic"),"RESOURCE_DENIED").addProperty(field("actor"),actor)
                    .addProperty(field("operation"),operation).addProperty(field("policy"),policy)
                    .addProperty(field("correlation"),correlation.toString()).addProperty(field("time"),Instant.now().toString());
            if (target != null) event.addProperty(field("requestedRegistration"),target.toString());
            return event.getURI();
        });
    }

    @Override public void recordFailure(UUID registration, UUID base, String actor, String policy,
            String operation, String diagnostic) {
        transaction(true, () -> {
            readPending(registration).orElseThrow();
            var plan = decision(registration).map(Decision::plan).orElse("");
            return link(new Decision(UUID.randomUUID(), registration, operation + "_FAILED", base, null,
                    plan, actor, policy, diagnostic, Instant.now().toString())).getURI();
        });
    }

    private Optional<Decision> openWorkflow(UUID id, UUID base) {
        requireBase(base);
        readPending(id).orElseThrow();
        var last = decision(id);
        if (last.isPresent() && Set.of("PUBLISHED","REJECTED").contains(last.get().state()))
            throw new IllegalStateException("TERMINAL_REGISTRATION");
        return last;
    }

    // A provider cannot recycle a version label under a second revision IRI, even after withdrawal.
    private void checkRevisionKeys(Model candidate) {
        String core = "https://karabakom.org/karabakom/ontology/core/";
        var of = candidate.getProperty(core + "isVersionOf");
        var version = candidate.getProperty(core + "versionIdentifier");
        var keys = new HashMap<List<String>,Resource>();
        for (var link : candidate.listStatements(null, of, (RDFNode)null).toList()) {
            var revision = link.getSubject();
            var label = revision.getProperty(version);
            if (label == null || !label.getObject().isLiteral() || !link.getObject().isURIResource())
                throw new IllegalArgumentException("SEMANTIC_ADMISSION_FAILED");
            var key = List.of(link.getResource().getURI(), label.getString());
            if (keys.putIfAbsent(key, revision) != null) throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
            var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY, org.apache.jena.graph.Node.ANY,
                    of.asNode(), link.getObject().asNode());
            try {
                for (int count = 0; matches.hasNext(); count++) {
                    if (count >= 1024) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                    var quad = matches.next();
                    if (quad.getSubject().equals(revision.asNode())) continue;
                    if (dataset.asDatasetGraph().contains(quad.getGraph(),quad.getSubject(),version.asNode(),label.getObject().asNode()))
                        throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
                }
            } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
        }
    }

    private static String effectDigest(Map<String,Model> definitions) {
        try {
            var hash = java.security.MessageDigest.getInstance("SHA-256");
            for (var entry : new TreeMap<>(definitions).entrySet()) {
                descriptor(entry.getKey());
                var lines = new TreeSet<String>();
                var triples = entry.getValue().getGraph().find();
                try {
                    triples.forEachRemaining(t -> lines.add(org.apache.jena.riot.out.NodeFmtLib.strNT(t.getSubject())
                            + " " + org.apache.jena.riot.out.NodeFmtLib.strNT(t.getPredicate()) + " "
                            + org.apache.jena.riot.out.NodeFmtLib.strNT(t.getObject()) + " <" + entry.getKey() + "> .\n"));
                } finally { triples.close(); }
                lines.forEach(line -> hash.update(line.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            return HexFormat.of().formatHex(hash.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private Resource event(UUID id) { return inbox().getResource(INBOX + ":decision:" + id); }

    /** Select additional historical definitions only for exact revision predicates. A legacy
     * multi-subject packet cannot be selected automatically on behalf of one revision. */
    private Set<String> requiredPins(Snapshot snapshot, Model candidate) {
        var pins = new TreeSet<>(snapshot.references());
        String ontology = "https://karabakom.org/karabakom/ontology/";
        for (String predicate : List.of("core/supersedesVersion","capability/commitsToContractRevision",
                "interface/implementsContractRevision","mapping/resourceRevision","mapping/ownerRevision")) {
            for (var target : candidate.listObjectsOfProperty(candidate.getProperty(ontology + predicate)).toSet()) {
                if (!target.isURIResource() || candidate.contains(target.asResource(),null,(RDFNode)null)) continue;
                var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,target.asNode(),
                        org.apache.jena.graph.Node.ANY,org.apache.jena.graph.Node.ANY);
                try {
                    while (matches.hasNext()) {
                        String graph = matches.next().getGraph().getURI();
                        if (!graph.startsWith(GRAPH)) continue;
                        if (!snapshot.active().contains(graph) && !pins.contains(graph)) {
                            var definition = dataset.getNamedModel(graph);
                            if (definition.size() > 512 || definition.listSubjects().toSet().size() != 1)
                                throw new IllegalArgumentException("AMBIGUOUS_HISTORICAL_PIN");
                            pins.add(graph);
                        }
                        break;
                    }
                } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
            }
        }
        return pins;
    }

    @Override public Decision validate(UUID id, UUID base, String plan, String actor, String policy, String description,
            Model proposed, Map<String,Model> additions, Runnable authorize) {
        return transaction(true, () -> {
            var previous = openWorkflow(id, base);
            var snapshot = load(base);
            checkRevisionKeys(proposed);
            var pins = requiredPins(snapshot, proposed);
            var report = validateCandidate(proposed, union(snapshot.active(), pins));
            previous.filter(decision -> decision.state().equals("APPROVED")).ifPresent(approval ->
                    link(new Decision(UUID.randomUUID(),id,"APPROVAL_INVALIDATED",base,null,approval.plan(),actor,
                            policy,"REVALIDATED " + approval.id(),Instant.now().toString())));
            var validated = append(id, "VALIDATED", base, null, plan, actor, policy,
                    description + " pins=" + pins + " " + report.outcome() + " " + report.shapeDigest() + " " + report.shapePaths(), authorize);
            event(validated.id()).addProperty(field("effectDigest"),effectDigest(additions));
            for (String pin : pins) event(validated.id()).addProperty(field("reference"),pin);
            return validated;
        });
    }

    private Decision requirePlan(UUID id, UUID base, String plan, String policy, String state) {
        var prior = openWorkflow(id, base).orElseThrow(() -> new IllegalStateException("PLAN_REQUIRED"));
        if (!prior.state().equals(state) || !prior.plan().equals(plan) || !prior.policy().equals(policy)
                || !prior.base().equals(base)) throw new IllegalStateException("PLAN_MISMATCH");
        return prior;
    }

    @Override public Decision approve(UUID id, UUID base, String plan, String actor, String policy, Runnable authorize) {
        return transaction(true, () -> {
            var validation = requirePlan(id, base, plan, policy, "VALIDATED");
            var approval = append(id, "APPROVED", base, null, plan, actor, policy, validation.id().toString(), authorize);
            event(approval.id()).addProperty(field("effectDigest"), value(event(validation.id()),"effectDigest"));
            for (String pin : members(event(validation.id()),"reference"))
                event(approval.id()).addProperty(field("reference"),pin);
            return approval;
        });
    }

    @Override public Decision reject(UUID id, UUID base, String actor, String policy, Runnable authorize) {
        return transaction(true, () -> {
            openWorkflow(id, base);
            return append(id, "REJECTED", base, null, "", actor, policy, "OPERATOR_REJECTION", authorize);
        });
    }

    @Override public Decision publishApproved(UUID id, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, Runnable authorize) {
        var inputs = Map.copyOf(definitions);
        return transaction(true, () -> {
            var previous = decision(id);
            if (previous.isPresent() && previous.get().state().equals("PUBLISHED")) {
                authorize.run();
                if (!plan.equals(previous.get().plan())) throw new IllegalStateException("PLAN_MISMATCH");
                return previous.get();
            }
            var approval = requirePlan(id, base, plan, policy, "APPROVED");
            var snapshot = load(base);
            var active = new TreeSet<>(snapshot.active());
            active.addAll(inputs.keySet());
            var pins = members(event(approval.id()),"reference");
            inputs.forEach(this::define);
            var staged = new TreeMap<String,Model>();
            inputs.keySet().forEach(name -> staged.put(name,dataset.getNamedModel(name)));
            if (!value(event(approval.id()),"effectDigest").equals(effectDigest(staged)))
                throw new IllegalStateException("PLAN_MISMATCH");
            var empty = ModelFactory.createDefaultModel();
            try { validateCandidate(empty, union(active, pins)); }
            finally { empty.close(); }
            var result = active.equals(snapshot.active()) && pins.equals(snapshot.references())
                    ? snapshot : publish(base, active, pins);
            return append(id, "PUBLISHED", base, result.id(), plan, actor, policy,
                    approval.id() + (result.id().equals(base) ? " NO_OP" : " PUBLISHED"), authorize);
        });
    }

    private Model inbox() { return dataset.getNamedModel(INBOX); }

    private Resource key(String issuer, String provider, String key) {
        try {
            var bytes = (issuer + "\n" + provider + "\n" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return inbox().getResource(INBOX + ":key:" + HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private Optional<Pending> readPending(UUID id) {
        var r = inbox().getResource(INBOX + ":" + id);
        if (!r.hasProperty(field("received"))) return Optional.empty();
        var packet = new Packet(value(r,"issuer"), value(r,"client"), value(r,"subject"), value(r,"provider"),
                value(r,"version"), value(r,"composition"), value(r,"key"), value(r,"fingerprint"), value(r,"digest"),
                value(r,"payload"), UUID.fromString(value(r,"correlation")), UUID.fromString(value(r,"base")));
        return Optional.of(new Pending(id, Instant.parse(value(r,"received")), value(r,"status"),
                value(r,"validation"), value(r,"authorization"), packet));
    }

    @Override public Optional<Pending> pending(UUID id) { return transaction(false, () -> readPending(id)); }

    private Optional<Pending> lookup(Resource key) {
        if (!key.hasProperty(field("registration"))) return Optional.empty();
        return Optional.of(readPending(UUID.fromString(value(key,"registration"))).orElseThrow());
    }

    @Override public Optional<Pending> retry(String issuer, String provider, String key) {
        return transaction(false, () -> lookup(key(issuer, provider, key)));
    }

    private void requireBase(UUID base) {
        if (!head().equals(base)) throw new ConcurrentModificationException("STALE_SNAPSHOT");
    }

    @Override public Set<String> existing(UUID base, Set<String> affected, Model assertions) {
        return existingGraphs(base,affected,assertions).keySet();
    }

    @Override public Map<String,String> existingGraphs(UUID base, Set<String> affected, Model assertions) {
        return transaction(false, () -> {
            requireBase(base);
            var ids = List.copyOf(affected);
            var existing = new HashMap<String,String>();
            for (int start = 0; start < ids.size(); start += 64) {
                var chunk = ids.subList(start, Math.min(start + 64, ids.size()));
                // Serialize RDF terms with Jena. Only the server supplies query syntax.
                String terms = chunk.stream().map(iri -> org.apache.jena.riot.out.NodeFmtLib.strNT(
                        org.apache.jena.graph.NodeFactory.createURI(iri))).collect(java.util.stream.Collectors.joining(" "));
                try (var result = configuration.ontology().engine().sparql().execute(
                        "ASK { VALUES ?s { " + terms + " } ?s ?p ?o }", QueryScope.semanticUnion(),
                        org.karabakom.engine.query.QueryOptions.defaults())) {
                    if (((org.karabakom.engine.query.AskQueryResult)result).answer())
                        throw new IllegalArgumentException("PROHIBITED_ASSERTION");
                }
            }
            for (String iri : ids) {
                var subject = assertions.getResource(iri);
                var iter = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY, subject.asNode(),
                        org.apache.jena.graph.Node.ANY, org.apache.jena.graph.Node.ANY);
                try {
                    while (iter.hasNext()) {
                        var graph = iter.next().getGraph().getURI();
                        if (!graph.startsWith(GRAPH)) continue;
                        if (assertions.contains(subject,null,(RDFNode)null)) {
                            var committed = dataset.getNamedModel(graph).listStatements(subject, null, (RDFNode)null);
                            var proposed = assertions.listStatements(subject, null, (RDFNode)null).toSet();
                            try {
                                while (committed.hasNext())
                                    if (!proposed.remove(committed.next())) throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
                                if (!proposed.isEmpty()) throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
                            } finally { committed.close(); }
                        }
                        existing.put(iri,graph);
                        break;
                    }
                } finally { org.apache.jena.atlas.iterator.Iter.close(iter); }
            }
            return Map.copyOf(existing);
        });
    }

    /** Step 18.2 stores predate the counter. Count under the single writer and stop
     * as soon as the configured ceiling is reached. A committed new receipt and its
     * counter always share one transaction. Replays consume no additional slots. */
    private long pendingCount(Resource ledger) {
        if (ledger.hasProperty(field("count"))) {
            long count = ledger.getRequiredProperty(field("count")).getLong();
            if (count < 0) throw new IllegalStateException("Invalid inbox count");
            return count;
        }
        long count = 0;
        var receipts = inbox().listResourcesWithProperty(field("received"));
        try {
            while (count < configuration.maxPending() && receipts.hasNext()) {
                receipts.next();
                count++;
            }
        } finally { receipts.close(); }
        return count;
    }

    private ValidationResult validateCandidate(Model assertions, Set<String> names) {
        var proposed = ModelFactory.createDefaultModel();
        try {
            proposed.add(assertions);
            for (String name : names) {
                var graph = dataset.getNamedModel(name);
                if (proposed.size() + graph.size() > ValidationOptions.defaults().maxDataTriples())
                    throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                proposed.add(graph);
            }
            var descriptor = new GraphDescriptor("registration", "urn:karabakom:intake:validation",
                    Optional.empty(), GraphRole.ASSERTIONS, Optional.empty());
            ValidationResult report;
            try (var engine = configuration.ontology().engine().withAssertions(Map.of(descriptor, proposed))) {
                report = engine.validate(QueryScope.semanticUnion(), configuration.shapes(), ValidationOptions.defaults());
                if (report.status() != ValidationResult.Status.COMPLETE || report.outcome() != ValidationResult.Outcome.CONFORMANT)
                    throw new IllegalArgumentException("SEMANTIC_ADMISSION_FAILED");
            }
            EnterpriseReferences.verify(configuration.ontology().engine(), proposed);
            return report;
        } finally { proposed.close(); }
    }

    @Override public Result admit(Packet packet, Model assertions, Runnable reauthorize) {
        return transaction(true, () -> {
            var slot = key(packet.issuer(), packet.provider(), packet.key());
            var previous = lookup(slot);
            if (previous.isPresent()) {
                reauthorize.run();
                if (!previous.get().packet().fingerprint().equals(packet.fingerprint()))
                    throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
                return new Result(previous.get(), false);
            }
            var ledger = inbox().getResource(INBOX);
            long count = pendingCount(ledger);
            if (count >= configuration.maxPending()) throw new IllegalStateException("INBOX_CAPACITY");
            requireBase(packet.base());
            if (!metadata().composition().equals(packet.composition())) throw new IllegalArgumentException("COMPOSITION_MISMATCH");
            var snapshot = load(packet.base());
            var names = union(snapshot.active(), requiredPins(snapshot,assertions));
            validateCandidate(assertions, names);
            var accepted = new Pending(UUID.randomUUID(), Instant.now(), "ADMITTED", "CONFORMANT", "AUTHORIZED", packet);
            var r = inbox().getResource(INBOX + ":" + accepted.id());
            r.addProperty(field("status"), accepted.status()).addProperty(field("validation"), accepted.validation())
                    .addProperty(field("authorization"), accepted.authorization()).addProperty(field("received"), accepted.received().toString()).addProperty(field("issuer"), packet.issuer())
                    .addProperty(field("client"), packet.client()).addProperty(field("subject"), packet.subject())
                    .addProperty(field("provider"), packet.provider()).addProperty(field("version"), packet.version())
                    .addProperty(field("composition"), packet.composition()).addProperty(field("key"), packet.key())
                    .addProperty(field("fingerprint"), packet.fingerprint()).addProperty(field("digest"), packet.digest())
                    .addProperty(field("payload"), packet.payloadBase64()).addProperty(field("base"), packet.base().toString())
                    .addProperty(field("correlation"), packet.correlation().toString());
            slot.addProperty(field("registration"), accepted.id().toString());
            ledger.removeAll(field("count")).addLiteral(field("count"), count + 1);
            reauthorize.run();
            return new Result(accepted, true);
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
