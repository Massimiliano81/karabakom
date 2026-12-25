// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.tdb2.TDB2Factory;
import org.apache.jena.tdb2.sys.TDBInternal;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.explorer.SemanticMatchRequest;
import org.karabakom.engine.explorer.SemanticMatchResult;
import org.karabakom.engine.reasoning.ReasoningException;
import org.karabakom.engine.reasoning.ReasoningOptions;
import org.karabakom.engine.reasoning.ReasoningSession;
import org.karabakom.engine.graph.*;
import org.karabakom.engine.query.QueryScope;
import org.karabakom.engine.validation.*;
import org.karabakom.setup.Installation;
import org.karabakom.setup.OntologyInventory;
import org.karabakom.setup.ExternalOntology;
import org.karabakom.setup.ManagedComposition;
import org.karabakom.engine.matching.CustomerVocabulary;
import org.karabakom.engine.matching.VocabularyAccess;

/** Embedded single-process store. Immutable named packets and snapshot membership live
 * in the same TDB2 transaction as the current pointer. Validation runs inside the
 * writer, so neither the expected base nor the validated assertions can change before
 * publication. Readers copy a selected view while holding one backend read transaction.
 * The application directory marker doubles as the process ownership lock. */
public final class Tdb2KnowledgeStore implements ImportStorage, EnterpriseKnowledgeStore, RegistrationInbox, RegistryJournal, PublishedMembership, PublishedDescription {
    private static final com.google.gson.Gson JSON = new com.google.gson.Gson();
    private static final com.google.gson.Gson HUMAN_JSON = new com.google.gson.GsonBuilder()
            .registerTypeAdapter(Instant.class, (com.google.gson.JsonSerializer<Instant>) (value, type, context) ->
                    new com.google.gson.JsonPrimitive(value.toString()))
            .registerTypeAdapter(Instant.class, (com.google.gson.JsonDeserializer<Instant>) (value, type, context) ->
                    Instant.parse(value.getAsString()))
            .create();
    static final String INTERNAL = "urn:karabakom:storage:";
    static final String INBOX = INTERNAL + "registration-inbox";
    private static final String EFFECT_BACKFILL = INBOX + ":effect-references-v1";
    private static final String EFFECT_WITNESS_BACKFILL = INBOX + ":effect-witness-v3";
    private static final String EFFECT_ORDER_BACKFILL = INBOX + ":provider-order-v1";
    private static final String EFFECT_HISTORY_ORDER_BACKFILL = INBOX + ":provider-history-order-v1";
    private static final String EFFECT_SECTION_ORDER_BACKFILL = INBOX + ":offering-section-order-v8";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V7 = INBOX + ":offering-section-order-v7";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V6 = INBOX + ":offering-section-order-v6";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V5 = INBOX + ":offering-section-order-v5";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V4 = INBOX + ":offering-section-order-v4";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V3 = INBOX + ":offering-section-order-v3";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V2 = INBOX + ":offering-section-order-v2";
    private static final String EFFECT_SECTION_ORDER_BACKFILL_V1 = INBOX + ":offering-section-order-v1";
    private static final String EFFECT_NAME_BACKFILL = INBOX + ":effect-summary-v3";
    private static final String WORKSPACE = INTERNAL + "import-v1";
    private static final String STEWARD = INTERNAL + "steward-decisions";
    private static final String SEMANTIC_PROPOSALS = INTERNAL + "semantic-proposals";
    private static final String HUMAN_USERS = INTERNAL + "human-users";
    private static final String HUMAN_USER_VALUE = INTERNAL + "human-user-value";
    private static final String HUMAN_MIGRATION = HUMAN_USERS + ":migration-v1";
    private static final String HUMAN_AUDIT = INTERNAL + "human-authorization-audit";
    private static final String ONTOLOGY_SOURCES = INTERNAL + "ontology-sources";
    private static final String ONTOLOGY_STAGING = INTERNAL + "ontology-staging";
    private static final String AI = INTERNAL + "ai-providers";
    private static final String AI_AUDIT = INTERNAL + "ai-audit";
    private final AiCustody custody = new AiCustody();
    private static final String GRAPH = "urn:karabakom:enterprise:";
    private static final String ONTOLOGY = "https://karabakom.org/karabakom/ontology/";
    private static final String ROOT = INTERNAL + "store";
    private static final String MARKER = "Karabakom TDB2 store 1\n";
    private final Dataset dataset;
    private final Installation.ConfiguredStorage baseline;
    private Installation.ConfiguredStorage configuration;
    private Map<UUID,String> historicalCompositions = Map.of();
    private final FileChannel owner;
    private final PersistenceExecution execution;
    private AcquisitionRecords acquisition;
    // A persisted completion marker is insufficient after a portable restore. Each opened
    // store verifies the derived subjects against immutable effect graphs before reads use them.
    private volatile boolean effectSubjectsVerified;
    private String effectSubjectsGeneration;
    private String effectSubjectsBookmark;
    private final Map<String,SortedMap<OfferingOrderKey,String>> expectedProviderOrder = new HashMap<>();
    private final Map<String,SortedMap<HistoryOrderKey,UUID>> expectedHistoryOrder = new HashMap<>();
    private final Map<SectionScope,SortedMap<SectionOrderKey,String>> expectedSectionOrder = new HashMap<>();
    private record SectionScope(String provider,String offeringRevision,String kind) {}
    private record SectionTarget(String category,String selector,String canonical,String edition) {}
    private record OfferingOrderKey(String offering,String revision) implements Comparable<OfferingOrderKey> {
        @Override public int compareTo(OfferingOrderKey other) {
            int first = offering.compareTo(other.offering);
            return first != 0 ? first : revision.compareTo(other.revision);
        }
    }
    private record HistoryOrderKey(String at,String id) implements Comparable<HistoryOrderKey> {
        @Override public int compareTo(HistoryOrderKey other) {
            int first = java.time.Instant.parse(other.at).compareTo(java.time.Instant.parse(at));
            return first != 0 ? first : id.compareTo(other.id);
        }
    }
    private record SectionOrderKey(String kind,String offeringRevision,String contractIri,
            String contractRevision,String bindingRevision,String evidenceId,String category,
            String selector,String target,String edition) implements Comparable<SectionOrderKey> {
        private static int compare(String left,String right) {
            return (left == null ? "" : left).compareTo(right == null ? "" : right);
        }
        @Override public int compareTo(SectionOrderKey other) {
            int result = compare(kind,other.kind);
            if (result != 0) return result;
            result = compare(offeringRevision,other.offeringRevision);
            if (result != 0) return result;
            for (int value : new int[]{compare(contractIri,other.contractIri),
                    compare(contractRevision,other.contractRevision),
                    compare(bindingRevision,other.bindingRevision),compare(evidenceId,other.evidenceId),
                    compare(category,other.category),compare(selector,other.selector),
                    compare(target,other.target),compare(edition,other.edition)})
                if (value != 0) return value;
            return 0;
        }
    }
    private final Map<UUID,Set<String>> verifiedVocabulary = Collections.synchronizedMap(
            new LinkedHashMap<UUID,Set<String>>(512,0.75f,true) {
                @Override protected boolean removeEldestEntry(Map.Entry<UUID,Set<String>> eldest) {
                    return size()>512;
                }
            });
    private final java.util.concurrent.Semaphore writers = new java.util.concurrent.Semaphore(1, true);
    private final ThreadLocal<Boolean> activeWrite = new ThreadLocal<>();
    private final ReentrantReadWriteLock lifecycle = new ReentrantReadWriteLock(true);
    // Hosted callers already hold one of at most two shared discovery admission permits.
    private final ReentrantLock reasoningAccess = new ReentrantLock(true);
    private volatile ReasoningSession discoverySession;
    private volatile boolean reasoningUnavailable;
    private volatile boolean closing;
    private volatile boolean retired;
    private volatile Throwable retirementFailure;
    private boolean closed;
    private boolean closeStarted;
    private volatile OpenHandoff openHandoff;
    private final java.util.concurrent.CompletableFuture<Void> closeCompletion = new java.util.concurrent.CompletableFuture<>();


    private Tdb2KnowledgeStore(Dataset dataset, Installation.ConfiguredStorage configuration, FileChannel owner,
            PersistenceExecution execution) {
        this.dataset = dataset;
        this.baseline = configuration;
        this.configuration = configuration;
        this.owner = owner;
        this.execution = execution;
        this.acquisition = new AcquisitionRecords(this, dataset, configuration);
    }

    /** Creates format 1 in an empty or absent configured directory. */
    public static EnterpriseKnowledgeStore create(Installation installation) throws IOException {
        return connect(installation, true, null);
    }

    interface OpenObserver {
        void duringInitialization();
        void beforeHandoff();
    }

    static EnterpriseKnowledgeStore create(Installation installation, OpenObserver observer) throws IOException {
        return connect(installation, true, Objects.requireNonNull(observer));
    }

    /** Opens the existing accepted store. A missing marker or database is an error. */
    public static EnterpriseKnowledgeStore open(Installation installation) throws IOException {
        return connect(installation, false, null);
    }

    /** Opens the existing store and transfers its concrete lifecycle ownership to the caller. */
    public static Tdb2KnowledgeStore openOwned(Installation installation) throws IOException {
        return connect(installation, false, null);
    }

    private static Tdb2KnowledgeStore connect(Installation installation, boolean create, OpenObserver observer) throws IOException {
        if (Thread.currentThread().isInterrupted()) throw new IOException("PERSISTENCE_OPEN_INTERRUPTED");
        var handoff = new OpenHandoff();
        var ownerThread = new Thread(() -> {
            try {
                var store = connectOwned(installation, create, observer);
                if (observer != null) {
                    try { observer.beforeHandoff(); }
                    catch (Throwable failure) {
                        try { store.closeOwned(); }
                        catch (Throwable cleanup) { failure.addSuppressed(cleanup); retainFailedOwner(store); }
                        throw failure;
                    }
                }
                synchronized (handoff) {
                    store.openHandoff = handoff;
                    handoff.store = store;
                    handoff.notifyAll();
                    while (!handoff.claimed && !handoff.abandoned) {
                        try { handoff.wait(); }
                        catch (InterruptedException interrupted) { handoff.abandoned = true; }
                    }
                }
                if (handoff.abandoned) {
                    try { store.closeOwned(); }
                    catch (Throwable failure) {
                        System.err.println("PERSISTENCE_ABANDONED_OPEN_CLEANUP_FAILED");
                        retainFailedOwner(store);
                    }
                } else {
                    synchronized (handoff) {
                        while (!handoff.closeRequested) {
                            try { handoff.wait(); }
                            catch (InterruptedException ignored) { /* lifecycle owner remains responsible for close */ }
                        }
                    }
                    try { store.closeOwned(); store.closeCompletion.complete(null); }
                    catch (Throwable failure) {
                        store.closeCompletion.completeExceptionally(failure);
                        if (!store.closed) retainFailedOwner(store);
                    }
                }
            } catch (Throwable failure) {
                synchronized (handoff) { handoff.failure = failure; handoff.notifyAll(); }
                if (failure instanceof OpenCleanupFailure) retainFailedOwner(failure);
            }
        }, "karabakom-tdb2-open-owner");
        ownerThread.start();
        long deadline = System.nanoTime() + PersistenceExecution.WAIT_NANOS;
        synchronized (handoff) {
            while (handoff.store == null && handoff.failure == null) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) break;
                try { TimeUnit.NANOSECONDS.timedWait(handoff, remaining); }
                catch (InterruptedException interrupted) {
                    handoff.abandoned = true;
                    handoff.notifyAll();
                    Thread.currentThread().interrupt();
                    throw new IOException("PERSISTENCE_OPEN_INTERRUPTED", interrupted);
                }
            }
            if (handoff.failure != null) {
                if (handoff.failure instanceof IOException io) throw io;
                if (handoff.failure instanceof Error error) throw error;
                if (handoff.failure instanceof RuntimeException runtime) throw runtime;
                throw new IOException("PERSISTENCE_OPEN_FAILED", handoff.failure);
            }
            if (handoff.store != null && !handoff.abandoned && deadline - System.nanoTime() > 0) {
                handoff.claimed = true;
                handoff.notifyAll();
                return handoff.store;
            }
            if (handoff.abandoned) throw new IOException("PERSISTENCE_OPEN_OWNER_INTERRUPTED");
            handoff.abandoned = true;
            handoff.notifyAll();
            throw new IOException("PERSISTENCE_OPEN_TIMEOUT");
        }
    }

    private static final class OpenHandoff {
        private Tdb2KnowledgeStore store;
        private Throwable failure;
        private boolean claimed;
        private boolean abandoned;
        private boolean closeRequested;
    }

    private static final class OpenCleanupFailure extends IOException {
        // The owner thread retains this exception if native release failed.
        private final FileChannel retainedOwner;
        private final Dataset retainedDataset;
        private final Installation.ConfiguredStorage retainedConfiguration;

        OpenCleanupFailure(Throwable primary, FileChannel retainedOwner, Dataset retainedDataset,
                Installation.ConfiguredStorage retainedConfiguration) {
            super("PERSISTENCE_OPEN_CLEANUP_FAILED", primary);
            this.retainedOwner = retainedOwner;
            this.retainedDataset = retainedDataset;
            this.retainedConfiguration = retainedConfiguration;
        }
    }

    private static void retainFailedOwner(Object ownedResources) {
        // A failed native release leaves the installation exclusively owned until process recovery.
        while (true) {
            try { Thread.sleep(Long.MAX_VALUE); }
            catch (InterruptedException ignored) { /* lifecycle owner is never interrupted for native cleanup */ }
            java.lang.ref.Reference.reachabilityFence(ownedResources);
        }
    }

    private static Tdb2KnowledgeStore connectOwned(Installation installation, boolean create, OpenObserver observer) throws IOException {
        var config = installation.configuredStorage();
        Tdb2KnowledgeStore opened = null;
        FileChannel channel = null;
        Dataset database = null;
        PersistenceExecution execution = null;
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
            execution = new PersistenceExecution();
            var openingExecution = execution;
            database = openingExecution.callUninterruptibly(() -> TDB2Factory.connectDataset(data.toString()));
            var store = new Tdb2KnowledgeStore(database, config, channel, execution);
            opened = store;
            if (create) openingExecution.callUninterruptibly(() -> store.executeTransaction(true, () -> {
                if (observer != null) observer.duringInitialization();
                store.initialize();
                return null;
            }));
            if (create) store.effectSubjectsVerified = true;
            if (!create && openingExecution.callUninterruptibly(() -> store.executeTransaction(false,
                    () -> store.dataset.containsNamedModel(OntologyLifecycle.GRAPH)))) {
                store.restoreOntologies(installation);
                if (store.configuration!=config) config.ontology().close();
            } else openingExecution.callUninterruptibly(() -> store.executeTransaction(false, () -> {
                store.checkInventory(store.history());
                return null;
            }));
            openingExecution.callUninterruptibly(() -> { store.custody.open(store.dataset); return null; });
            return store;
        } catch (IOException | RuntimeException | Error failure) {
            boolean released = database == null;
            try {
                if (database != null) {
                    var failedDatabase = database;
                    execution.callUninterruptibly(() -> { release(failedDatabase); return null; });
                    released = true;
                }
            } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            finally {
                if (execution != null) {
                    execution.stopAdmission();
                    while (!execution.awaitDrain(PersistenceExecution.WAIT_NANOS)) { /* owner retains resources until native work ends */ }
                }
                if (released) {
                    try { if (channel != null) channel.close(); }
                    catch (IOException cleanup) { failure.addSuppressed(cleanup); }
                    if (opened!=null && opened.configuration!=config) {
                        try { opened.configuration.ontology().close(); }
                        catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
                    }
                    try { config.ontology().close(); }
                    catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
                }
            }
            if (!released) throw new OpenCleanupFailure(failure, channel, database, config);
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

    /** One-time atomic snapshot of exact legacy human grants. The marker prevents a later
     * YAML edit or restart from restoring rights removed from the persistent account. */
    public int migrateHumanGrants(org.karabakom.setup.ProviderPolicy policy) {
        return transaction(true, () -> {
            var graph = dataset.getNamedModel(HUMAN_USERS);
            var marker = graph.createResource(HUMAN_MIGRATION);
            var property = graph.createProperty(HUMAN_USER_VALUE);
            if (marker.hasProperty(property)) return 0;
            var subjects = new TreeSet<String>();
            subjects.addAll(policy.humanOperators().keySet());
            subjects.addAll(policy.humanConsumers().keySet());
            subjects.addAll(policy.humanReviewers().keySet());
            var now = Instant.now();
            for (var subject : subjects) {
                if (humanUserInTransaction(policy.issuer(), subject).isPresent())
                    throw new IllegalStateException("Existing account requires explicit migration resolution");
                writeHumanInTransaction(HumanUser.legacy(policy.issuer(), subject,
                        policy.humanOperators().get(subject), policy.humanConsumers().get(subject),
                        policy.humanReviewers().get(subject), now));
            }
            marker.addProperty(property, "migrated:" + subjects.size() + ":" + now);
            return subjects.size();
        });
    }

    /** Read one internal account at the current committed authorization state. */
    public Optional<HumanUser> humanUser(String issuer, String subject) {
        return transaction(false, () -> humanUserInTransaction(issuer, subject));
    }

    /** Atomically register one verified identity; concurrent first logins resolve to one row. */
    public HumanUser registerHuman(String issuer, String subject, String name, String email, Instant now) {
        return registerHumanWithOutcome(issuer, subject, name, email, now).user();
    }

    /** Committed first-registration outcome for an attributable audit event. */
    public record HumanRegistration(HumanUser user, boolean created) {}

    /** Return the committed user and whether this transaction created it. */
    public HumanRegistration registerHumanWithOutcome(String issuer, String subject, String name, String email, Instant now) {
        return transaction(true, () -> {
            var previous = humanUserInTransaction(issuer, subject);
            if (previous.isPresent()) {
                var old = previous.get();
                var updated = new HumanUser(old.id(), issuer, subject, name, email, old.disabled(), old.roles(),
                        old.directPermissions(), old.registryResources(), old.discoveryResources(), old.reviewRevisions(),
                        old.allowUnavailable(), old.organization(), old.category(), old.mappingReviewRevisions(), old.registeredAt(), now,
                        old.changedAt(), old.changedBy(), old.version() + 1, old.managed());
                writeHumanInTransaction(updated);
                return new HumanRegistration(updated, false);
            }
            if (dataset.getNamedModel(HUMAN_USERS).size() >= 10_000)
                throw new IllegalStateException("HUMAN_ACCOUNT_CAPACITY");
            var created = HumanUser.pending(issuer, subject, name, email, now);
            writeHumanInTransaction(created);
            return new HumanRegistration(created, true);
        });
    }

    /** Commit a complete authorization replacement only against the observed version. */
    public HumanUser updateHuman(HumanUser replacement, long expectedVersion) {
        return updateHuman(replacement, expectedVersion, UUID.randomUUID());
    }

    /** Atomically commit an administrator change and its durable authorization evidence. */
    public HumanUser updateHuman(HumanUser replacement, long expectedVersion, UUID correlation) {
        Objects.requireNonNull(correlation, "Audit correlation required");
        return transaction(true, () -> {
            var old = humanUserInTransaction(replacement.issuer(), replacement.subject()).orElseThrow();
            if (!old.id().equals(replacement.id()) || old.version() != expectedVersion
                    || replacement.version() != expectedVersion + 1)
                throw new java.util.ConcurrentModificationException("Human account changed");
            if (!old.directPermissions().containsAll(replacement.directPermissions()))
                throw new IllegalArgumentException("Legacy permissions cannot be created");
            if (!old.registryResources().containsAll(replacement.registryResources())
                    || !old.discoveryResources().containsAll(replacement.discoveryResources())
                    || !old.reviewRevisions().entrySet().containsAll(replacement.reviewRevisions().entrySet())
                    || replacement.allowUnavailable() && !old.allowUnavailable()
                    || replacement.organization() != null && !Objects.equals(old.organization(), replacement.organization())
                    || replacement.category() != null && !Objects.equals(old.category(), replacement.category())
                    || !old.mappingReviewRevisions().containsAll(replacement.mappingReviewRevisions()))
                throw new IllegalArgumentException("Legacy jurisdiction cannot expand");
            if (replacement.roles().contains("SEMANTIC_CONSUMER")
                    && !Collections.disjoint(replacement.directPermissions(),
                            org.karabakom.setup.ProviderPolicy.CONSUMER_PERMISSIONS)
                    && !replacement.managed().discoveryResources().isEmpty()
                    && (replacement.allowUnavailable() != replacement.managed().allowUnavailable()
                    || !Objects.equals(replacement.organization(), replacement.managed().organization())
                    || !Objects.equals(replacement.category(), replacement.managed().category())))
                throw new IllegalArgumentException("Conflicting consumer assignment attributes");
            writeHumanInTransaction(replacement);
            var graph = dataset.getNamedModel(HUMAN_AUDIT);
            var event = new HumanAudit(UUID.randomUUID(), correlation, Instant.now(),
                    replacement.changedBy(), replacement.id(), old, replacement, "COMMITTED");
            graph.add(graph.createResource(HUMAN_AUDIT + ":" + event.id()),
                    graph.createProperty(INTERNAL + "human-authorization-event"), HUMAN_JSON.toJson(event));
            return replacement;
        });
    }

    /** Internal change record retained in the same transaction as the account. */
    private record HumanAudit(UUID id, UUID correlation, Instant timestamp, String actor,
            UUID account, HumanUser previous, HumanUser current, String outcome) {}

    /** Local edition staging is private installation state, never part of a semantic snapshot. */
    public record OntologyReceipt(UUID id, String time, String actor, String inventory,
            OntologyInventory.Preview preview, String importDecision) {
        public OntologyReceipt {
            if (!Objects.equals(importDecision, decision(preview))) throw new IllegalArgumentException("Invalid decision");
            Objects.requireNonNull(id);
            Instant.parse(time);
            if (!"LOCAL_ADMINISTRATOR".equals(actor) || !inventory.matches("[a-f0-9]{64}")
                    || preview.edition().active() || preview.edition().protectedRoot()
                    || "native".equals(preview.edition().distribution()) || !preview.matches(inventory))
                throw new IllegalArgumentException("Invalid ontology receipt");
        }
    }

    private static String decision(OntologyInventory.Preview preview) {
        var edition = preview.edition();
        if (!edition.distribution().equals("external-"+preview.candidate())) return null;
        var evidence = edition.coordinates();
        if (!preview.candidate().equals(evidence.get("sha256"))) throw new IllegalArgumentException();
        if ("0".equals(evidence.get("untagged"))) return "RIGHTS_CONFIRMED";
        if (!"ENGLISH".equals(evidence.get("language"))) throw new IllegalArgumentException();
        return "RIGHTS_AND_UNTAGGED_ENGLISH_CONFIRMED";
    }

    private void verifySources(List<OntologyReceipt> receipts) {
        var sources = dataset.getNamedModel(ONTOLOGY_SOURCES);
        var property = sources.createProperty(ONTOLOGY_SOURCES);
        long count = 0;
        for (var receipt : receipts) {
            if (receipt.importDecision()==null) continue;
            var subject = sources.createResource(ONTOLOGY_SOURCES+":"+receipt.id());
            var bytes = Base64.getDecoder().decode(subject.getRequiredProperty(property).getString());
            if (!ExternalOntology.sourceHash(bytes).equals(receipt.preview().candidate()))
                throw new IllegalStateException("ONTOLOGY_SOURCE");
            count++;
        }
        if (sources.size()!=count) throw new IllegalStateException("ONTOLOGY_SOURCE");
    }

    private OntologyLifecycle.Journal lifecycleJournal() {
        return OntologyLifecycle.read(dataset.getNamedModel(OntologyLifecycle.GRAPH),baseline.ontology().identity());
    }

    /** Effective and pending state are deliberately separate. */
    public OntologyLifecycle.State ontologyState() {
        return transaction(false,() -> lifecycleJournal().state());
    }

    public List<OntologyLifecycle.Event> ontologyEvents() {
        return transaction(false,() -> lifecycleJournal().events());
    }

    private boolean clearImpact() {
        if (root().hasProperty(field("previousComposition"))) return false;
        for (String graph : List.of(WORKSPACE,STEWARD,SEMANTIC_PROPOSALS))
            if (dataset.containsNamedModel(graph)) return false;
        var rows = inbox().listStatements();
        try {
            while (rows.hasNext()) {
                var row = rows.next();
                if (!row.getSubject().isURIResource() || !Set.of(EFFECT_BACKFILL,EFFECT_WITNESS_BACKFILL,
                        EFFECT_ORDER_BACKFILL,EFFECT_HISTORY_ORDER_BACKFILL,EFFECT_SECTION_ORDER_BACKFILL,
                        EFFECT_NAME_BACKFILL).contains(row.getSubject().getURI())) return false;
            }
        } finally { rows.close(); }
        var lineage = history();
        return lineage.size()==historicalCompositions.size()+1
                && lineage.stream().allMatch(item -> item.active().isEmpty() && item.references().isEmpty());
    }

    private Installation.ConfiguredStorage rebuild(Path directory,List<UUID> ids) throws IOException {
        var inventory = ontologyInventory();
        var choices = transaction(false,() -> {
            var receipts = ontologyReceipts();
            var sources = dataset.getNamedModel(ONTOLOGY_SOURCES);
            var result = new ArrayList<ManagedComposition.Selection>();
            for (var id : ids) {
                var item = receipts.stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
                byte[] source = null;
                if (item.importDecision()!=null) {
                    var subject = sources.getResource(ONTOLOGY_SOURCES+":"+id);
                    source = Base64.getDecoder().decode(subject.getRequiredProperty(sources.createProperty(ONTOLOGY_SOURCES)).getString());
                }
                result.add(new ManagedComposition.Selection(item.preview(),source));
            }
            return List.copyOf(result);
        });
        return ManagedComposition.open(directory,baseline,inventory,choices);
    }

    /** Validate the exact dependency closure outside the writer. */
    public OntologyLifecycle.Plan planOntology(Path directory,OntologyLifecycle.State state,List<OntologyReceipt> receipts,
            String revision,OntologyLifecycle.Action action,UUID receipt,String reason) throws IOException {
        var selected = OntologyLifecycle.select(state,receipts,action,receipt);
        var inspected = transaction(false,() -> {
            if (!state.equals(lifecycleJournal().state()) || !receipts.equals(ontologyReceipts()))
                throw new ConcurrentModificationException();
            if (!clearImpact()) throw new IllegalStateException("IMPACT_UNRESOLVED");
            return head();
        });
        String target = state.composition();
        if (action!=OntologyLifecycle.Action.RETIRE) {
            var next = rebuild(directory,selected.active());
            try (var candidate = next.ontology()) { target = candidate.identity(); }
            if (target.equals(state.composition())) throw new IllegalStateException("INVALID_TRANSITION");
        }
        return new OntologyLifecycle.Plan(revision,inspected,state.composition(),target,action,receipt,selected,reason);
    }

    /** Conditional acceptance. Changes to live membership wait for the exclusive startup owner. */
    public OntologyLifecycle.Event decideOntology(OntologyLifecycle.State expected,List<OntologyReceipt> receipts,
            OntologyLifecycle.Plan plan,boolean cancel,Runnable authorize) {
        return transaction(true,() -> {
            var state = lifecycleJournal().state();
            if (!expected.equals(state) || !ontologyReceipts().equals(receipts)) throw new ConcurrentModificationException();
            OntologyLifecycle.Outcome outcome;
            if (cancel) {
                if (state.pending()==null || !state.pending().equals(plan)) throw new ConcurrentModificationException();
                outcome = OntologyLifecycle.Outcome.CANCELLED;
            } else {
                if (!plan.head().equals(head()) || !plan.before().equals(metadata().composition())
                        || !OntologyLifecycle.select(state,receipts,plan.action(),plan.receipt()).equals(plan.selection()))
                    throw new ConcurrentModificationException();
                if (!clearImpact()) throw new IllegalStateException("IMPACT_UNRESOLVED");
                outcome = plan.action()==OntologyLifecycle.Action.RETIRE ? OntologyLifecycle.Outcome.APPLIED
                        : OntologyLifecycle.Outcome.PENDING_RESTART;
            }
            authorize.run();
            return OntologyLifecycle.append(dataset.getNamedModel(OntologyLifecycle.GRAPH),state,outcome,plan);
        });
    }

    // Only the exclusive opening owner can replace these handles, before publication to any caller.
    private void configure(Installation.ConfiguredStorage next) {
        configuration = next;
        acquisition = new AcquisitionRecords(this,dataset,next);
    }

    private void restoreOntologies(Installation installation) throws IOException {
        var journal = transaction(false,this::lifecycleJournal);
        var state = journal.state();
        historicalCompositions = journal.historical();
        if (!state.active().isEmpty()) configure(rebuild(installation.directory(),state.active()));
        if (!configuration.ontology().identity().equals(state.composition()))
            throw new IllegalStateException("INVALID_LIFECYCLE");
        transaction(false,() -> { checkInventory(history()); return null; });
        var plan = state.pending();
        if (plan==null) return;
        Installation.ConfiguredStorage next = null;
        try {
            if (transaction(false,() -> plan.head().equals(head()) && clearImpact())) {
                next = rebuild(installation.directory(),plan.selection().active());
                if (!next.ontology().identity().equals(plan.after())) {
                    next.ontology().close();
                    next = null;
                }
            }
        } catch (IOException | IllegalArgumentException | ConcurrentModificationException invalid) {
            if (next!=null) next.ontology().close();
            next = null;
        }
        if (next==null) {
            transaction(true,() -> OntologyLifecycle.append(dataset.getNamedModel(OntologyLifecycle.GRAPH),state,
                    OntologyLifecycle.Outcome.REJECTED,plan));
            return;
        }
        var previous = configuration;
        configure(next);
        try {
            transaction(true,() -> {
                var graph = dataset.getNamedModel(OntologyLifecycle.GRAPH);
                if (!plan.head().equals(head()) || !plan.before().equals(value(root(),"composition")))
                    throw new ConcurrentModificationException();
                OntologyLifecycle.append(graph,state,OntologyLifecycle.Outcome.APPLIED,plan);
                historicalCompositions = lifecycleJournal().historical();
                root().removeAll(field("composition")).addProperty(field("composition"),plan.after());
                publish(plan.head(),Set.of(),Set.of());
                checkInventory(history());
                return null;
            });
        } finally {
            if (previous!=baseline) previous.ontology().close();
        }
    }

    @Override public String registrationLock(String accepted) {
        requireAvailable();
        if (!baseline.ontology().lockJson().equals(accepted)) throw new IllegalStateException("COMPOSITION_MISMATCH");
        return configuration.ontology().lockJson();
    }

    /** Read selectable descriptors against this owner's loaded composition. */
    public OntologyInventory ontologyInventory() throws IOException {
        return new OntologyInventory(baseline.ontology());
    }

    // Append-only within one exclusive store owner. Rebuild only from a committed read
    // snapshot. An aborted writer must never publish an index for an uncommitted row.
    private volatile List<OntologyReceipt> receiptIndex = List.of();

    private List<OntologyReceipt> stagedOntologies() {
        var graph = dataset.getNamedModel(ONTOLOGY_STAGING);
        if (graph.size() > 256) throw new IllegalStateException("ONTOLOGY_LIMIT");
        var receipts = new ArrayList<OntologyReceipt>();
        var seen = new HashSet<UUID>();
        for (var statement : graph.listStatements().toList()) {
            var receipt = JSON.fromJson(statement.getString(),OntologyReceipt.class);
            if (!statement.getPredicate().getURI().equals(ONTOLOGY_STAGING)
                    || !statement.getSubject().equals(graph.createResource(ONTOLOGY_STAGING + ":" + receipt.id()))
                    || !seen.add(receipt.id()))
                throw new IllegalStateException("ONTOLOGY_STATE");
            receipts.add(receipt);
        }
        receipts.sort(Comparator.comparing(OntologyReceipt::id));
        return List.copyOf(receipts);
    }

    /** Read immutable receipts in a single transaction. */
    public List<OntologyReceipt> ontologyReceipts() {
        return transaction(false, () -> {
            var cached = receiptIndex;
            if (dataset.getNamedModel(ONTOLOGY_STAGING).size() == cached.size()) return cached;
            return receiptIndex = stagedOntologies();
        });
    }

    /** Copy one private source under the reader. Rebuild outside the transaction without exposing source bytes. */
    public CustomerVocabulary previewCustomer(Path directory, OntologyInventory inventory, UUID id,
            VocabularyAccess active, long end) throws IOException {
        var receipt = ontologyReceipts().stream().filter(r -> r.id().equals(id) && r.importDecision()!=null)
                .findFirst().orElseThrow();
        byte[] source = transaction(false, () -> {
            if (!baseline.ontology().identity().equals(receipt.preview().composition())
                    || !inventory.identity().equals(receipt.inventory())) throw new ConcurrentModificationException();
            var graph = dataset.getNamedModel(ONTOLOGY_SOURCES);
            var subject = graph.createResource(ONTOLOGY_SOURCES+":"+id);
            return Base64.getDecoder().decode(subject.getRequiredProperty(graph.createProperty(ONTOLOGY_SOURCES)).getString());
        });
        var versions = new HashSet<String>();
        var replaced = new HashSet<String>();
        for (var entry : ontologyDocuments().entries().values()) {
            if (!entry.graph().graphIri().startsWith("urn:karabakom:customer:")) continue;
            versions.addAll(entry.document().versionIris());
            if (entry.document().ontologyIris().contains(receipt.preview().edition().ontologyIri()))
                replaced.add(entry.graph().graphIri());
        }
        VocabularyAccess selected = visitor -> active.visit((edition,graph,snapshot,scope) -> {
            if (!replaced.contains(edition)) visitor.accept(edition,graph,snapshot,scope);
        });
        return ExternalOntology.candidate(inventory,directory,receipt.preview(),source,
                "RIGHTS_AND_UNTAGGED_ENGLISH_CONFIRMED".equals(receipt.importDecision()),selected,end,
                configuration.ontology().identity(),versions);
    }

    /** Compare and append the validated inactive edition and its audit evidence atomically. */
    public OntologyReceipt stageOntology(List<OntologyReceipt> expected, String inventory,
            OntologyInventory.Preview preview, Runnable authorize) {
        return stageOntology(expected,inventory,preview,null,false,false,authorize);
    }

    /** Commit original source and decision in one private transaction. */
    public OntologyReceipt stageOntology(List<OntologyReceipt> expected, String inventory,
            OntologyInventory.Preview preview, byte[] source, boolean rights, boolean english, Runnable authorize) {
        String decision = decision(preview);
        if ((source==null) != (decision==null)) throw new IllegalArgumentException();
        byte[] bytes = source==null ? null : source.clone();
        if (bytes!=null && (!rights || english!="RIGHTS_AND_UNTAGGED_ENGLISH_CONFIRMED".equals(decision)
                || !ExternalOntology.sourceHash(bytes).equals(preview.candidate()))) throw new IllegalArgumentException();
        return transaction(true, () -> {
            var before = stagedOntologies();
            if (lifecycleJournal().state().pending()!=null) throw new IllegalStateException("PENDING_RESTART");
            if (!before.equals(expected) || !baseline.ontology().identity().equals(preview.composition()))
                throw new ConcurrentModificationException();
            if (before.size() >= 256) throw new IllegalStateException("ONTOLOGY_LIMIT");
            if (before.stream().anyMatch(r -> r.preview().digest().equals(preview.digest())
                    || decision!=null && r.importDecision()!=null
                    && (r.preview().candidate().equals(preview.candidate())
                    || r.preview().edition().versionIri().equals(preview.edition().versionIri()))))
                throw new ConcurrentModificationException();
            var receipt = new OntologyReceipt(UUID.randomUUID(),Instant.now().toString(),
                    "LOCAL_ADMINISTRATOR",inventory,preview,decision);
            var graph = dataset.getNamedModel(ONTOLOGY_STAGING);
            authorize.run();
            if (bytes!=null) {
                var sources = dataset.getNamedModel(ONTOLOGY_SOURCES);
                sources.add(sources.createResource(ONTOLOGY_SOURCES+":"+receipt.id()),
                        sources.createProperty(ONTOLOGY_SOURCES),Base64.getEncoder().encodeToString(bytes));
            }
            graph.add(graph.createResource(ONTOLOGY_STAGING + ":" + receipt.id()),
                    graph.createProperty(ONTOLOGY_STAGING),JSON.toJson(receipt));
            return receipt;
        });
    }

    /** Installation custody follows the same exclusive owner as the dataset. */
    public AiCustody custody() { return custody; }

    /** Check the protected record in the caller's snapshot, including the qualification
     * writer when committing. Never retain the record or perform network I/O here. */
    public void verifyAiState(java.util.function.Consumer<String> check) {
        transaction(false, () -> {
            var graph = dataset.getNamedModel(AI);
            var statement = graph.getProperty(graph.createResource(AI),graph.createProperty(AI));
            if (statement == null || graph.size() != 1) throw new IllegalStateException("AI_STATE");
            check.accept(statement.getString());
            return null;
        });
    }

    /** Serialize private provider changes and audit with all other installation writers.
     * Null denotes an installation without provider state. Never supply plaintext credentials. */
    public void aiWrite(java.util.function.Function<String,String> mutation) {
        transaction(true, () -> {
            var graph = dataset.getNamedModel(AI);
            var subject = graph.createResource(AI);
            var predicate = graph.createProperty(AI);
            var statement = graph.getProperty(subject, predicate);
            if (graph.size() != (statement == null ? 0 : 1)) throw new IllegalStateException("AI_STATE");
            String previous = statement == null ? null : statement.getString();
            String next = mutation.apply(previous);
            if (!Objects.equals(previous, next)) {
                graph.removeAll();
                graph.add(subject, predicate, Objects.requireNonNull(next));
            }
            return null;
        });
    }

    /** Append a sanitized event from inside aiWrite. Reject duplicates and missing preceding events. */
    public void appendAiEvent(long sequence, String event) {
        var graph = dataset.getNamedModel(AI_AUDIT);
        var subject = graph.createResource(AI_AUDIT + ":" + sequence);
        if (sequence < 1 || graph.containsResource(subject) || (sequence > 1
                && !graph.contains(graph.createResource(AI_AUDIT + ":" + (sequence - 1)), graph.createProperty(AI_AUDIT))))
            throw new IllegalStateException("AI_SEQUENCE");
        graph.add(subject, graph.createProperty(AI_AUDIT), event);
    }

    /** Burn the canonical diagnostic request identifier atomically with its reservation. */
    public void reserveAiRequest(String requestId) {
        var graph = dataset.getNamedModel(AI_AUDIT);
        var subject = graph.createResource(AI_AUDIT + ":request:" + UUID.fromString(requestId));
        if (graph.containsResource(subject)) throw new IllegalStateException("AI_REPLAY");
        graph.add(subject, graph.createProperty(AI_AUDIT), "reserved");
    }

    /** Fetch a private event inside an authorized audit page transaction. */
    public String aiEvent(long sequence) {
        var graph = dataset.getNamedModel(AI_AUDIT);
        return graph.getRequiredProperty(graph.createResource(AI_AUDIT + ":" + sequence),
                graph.createProperty(AI_AUDIT)).getString();
    }

    /** Bounded internal account inventory for protected administrative listing. */
    public List<HumanUser> humanUsers() {
        return transaction(false, () -> {
            var users = new ArrayList<HumanUser>();
            var statements = dataset.getNamedModel(HUMAN_USERS).listStatements(null,
                    dataset.getNamedModel(HUMAN_USERS).createProperty(HUMAN_USER_VALUE), (RDFNode) null);
            try {
                while (statements.hasNext()) {
                    var statement = statements.next();
                    if (!statement.getSubject().getURI().equals(HUMAN_MIGRATION)) {
                        var user = HUMAN_JSON.fromJson(statement.getString(), HumanUser.class);
                        if (!statement.getSubject().getURI().equals(humanUserKey(user.issuer(), user.subject())))
                            throw new IllegalStateException("HUMAN_ACCOUNT_INTEGRITY");
                        users.add(user);
                    }
                }
            } finally { statements.close(); }
            return List.copyOf(users);
        });
    }

    private Optional<HumanUser> humanUserInTransaction(String issuer, String subject) {
        var graph = dataset.getNamedModel(HUMAN_USERS);
        var value = graph.getProperty(graph.createResource(humanUserKey(issuer, subject)),
                graph.createProperty(HUMAN_USER_VALUE));
        if (value == null) return Optional.empty();
        var user = HUMAN_JSON.fromJson(value.getString(), HumanUser.class);
        if (!issuer.equals(user.issuer()) || !subject.equals(user.subject()))
            throw new IllegalStateException("HUMAN_ACCOUNT_INTEGRITY");
        return Optional.of(user);
    }

    private void writeHumanInTransaction(HumanUser user) {
        var graph = dataset.getNamedModel(HUMAN_USERS);
        var identity = graph.createResource(humanUserKey(user.issuer(), user.subject()));
        var property = graph.createProperty(HUMAN_USER_VALUE);
        graph.removeAll(identity, property, null);
        graph.add(identity, property, HUMAN_JSON.toJson(user));
    }

    private static String humanUserKey(String issuer, String subject) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            var value = issuer.length() + ":" + issuer + subject.length() + ":" + subject;
            return HUMAN_USERS + ":" + java.util.HexFormat.of().formatHex(
                    digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private Resource root() { return index().getResource(ROOT); }
    Property field(String name) { return ResourceFactory.createProperty(INTERNAL + name); }

    private void initialize() {
        root().addLiteral(field("format"), 1).addProperty(field("identity"), UUID.randomUUID().toString())
                .addProperty(field("composition"), configuration.ontology().identity());
        publish(null, Set.of(), Set.of());
        inbox().getResource(EFFECT_BACKFILL).addLiteral(field("effectComplete"),true);
        inbox().getResource(EFFECT_WITNESS_BACKFILL).addLiteral(field("effectComplete"),true);
        inbox().getResource(EFFECT_ORDER_BACKFILL).addLiteral(field("effectComplete"),true);
        inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL).addLiteral(field("effectComplete"),true);
        inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL).addLiteral(field("effectComplete"),true);
        inbox().getResource(EFFECT_NAME_BACKFILL).addLiteral(field("effectComplete"),true);
    }

    String value(Resource r, String key) {
        var values = r.listProperties(field(key)).toList();
        if (values.size() != 1) throw new IllegalStateException("Invalid stored " + key + " on " + r);
        return values.getFirst().getString();
    }

    private Metadata metadata() {
        if (!Set.of("1","2").contains(value(root(), "format"))) throw new IllegalStateException("Unsupported storage format");
        String composition = value(root(), "composition");
        if (!configuration.ontology().identity().equals(composition))
            throw new IllegalStateException("Ontology composition mismatch: store requires " + composition);
        return new Metadata(UUID.fromString(value(root(), "identity")), composition, Integer.parseInt(value(root(), "format")));
    }

    private Set<String> members(Resource r, String key) {
        var result = new TreeSet<String>();
        var rows = r.listProperties(field(key));
        try {
            while (rows.hasNext()) {
                if (approvalsHead.isBound()) approvalsHead.get().budget.examine();
                String name = rows.next().getString();
                descriptor(name);
                if (!dataset.containsNamedModel(name)) throw new IllegalStateException("Missing definition " + name);
                result.add(name);
            }
        } finally { rows.close(); }
        return result;
    }

    /** Reuse one verified immutable snapshot only within its owning read transaction.
     * Triage and empty pages need no membership expansion. */
    private static final class ApprovalRead {
        final UUID head;
        final ProviderReadBudget budget;
        Snapshot snapshot;

        ApprovalRead(UUID head, ProviderReadBudget budget) {
            this.head = head;
            this.budget = budget;
        }
    }

    private final ScopedValue<ApprovalRead> approvalsHead = ScopedValue.newInstance();

    private Snapshot load(UUID id) {
        var read = approvalsHead.isBound() ? approvalsHead.get() : null;
        if (read != null && read.head.equals(id)) {
            read.budget.checkpoint();
            if (read.snapshot == null) read.snapshot = loadSnapshot(id);
            return read.snapshot;
        }
        return loadSnapshot(id);
    }

    private Snapshot loadSnapshot(UUID id) {
        var r = index().getResource(INTERNAL + id);
        if (!r.hasProperty(field("created"))) throw new IllegalArgumentException("Unknown snapshot " + id);
        var context = metadata();
        if (historicalCompositions.containsKey(id))
            context = new Metadata(context.store(),historicalCompositions.get(id),context.format());
        if (root().hasProperty(field("previousComposition"))) {
            if (r.hasProperty(field("composition"))) {
                if (!context.composition().equals(value(r,"composition"))) throw new IllegalStateException("Invalid snapshot composition");
            } else {
                context = new Metadata(context.store(),value(root(),"previousComposition"),context.format());
            }
        }
        return new Snapshot(id, r.hasProperty(field("parent")) ? Optional.of(UUID.fromString(value(r, "parent")))
                : Optional.empty(), Instant.parse(value(r, "created")), context, members(r, "active"), members(r, "reference"));
    }

    private UUID head() { return UUID.fromString(value(root(), "current")); }

    private Snapshot publish(UUID parent, Set<String> active, Set<String> references) {
        UUID id = UUID.randomUUID();
        var r = index().getResource(INTERNAL + id);
        r.addProperty(field("created"), Instant.now().toString());
        if (root().hasProperty(field("previousComposition"))) r.addProperty(field("composition"),metadata().composition());
        if (parent != null) r.addProperty(field("parent"), parent.toString());
        for (String name : active) r.addProperty(field("active"), name);
        for (String name : references) r.addProperty(field("reference"), name);
        root().removeAll(field("current")).addProperty(field("current"), id.toString());
        return load(id);
    }

    <T> T transaction(boolean write, Supplier<T> work) {
        return transaction(write, work, System.nanoTime() + PersistenceExecution.WAIT_NANOS);
    }

    private <T> T transaction(boolean write, Supplier<T> work, long deadline) {
        return transaction(write, work, deadline, null);
    }

    private <T> T transaction(boolean write, Supplier<T> work, ProviderReadBudget budget) {
        return transaction(write,work,budget.deadline(),null,false,budget);
    }

    private <T> T transaction(boolean write, Supplier<T> work, long deadline, Runnable abandonedCleanup) {
        return transaction(write, work, deadline, abandonedCleanup, false);
    }

    private <T> T transaction(boolean write, Supplier<T> work, long deadline, Runnable abandonedCleanup,
            boolean borrowedInput) {
        return transaction(write,work,deadline,abandonedCleanup,borrowedInput,null);
    }

    private <T> T transaction(boolean write, Supplier<T> work, long deadline, Runnable abandonedCleanup,
              boolean borrowedInput, ProviderReadBudget providerBudget) {
        if (activeWrite.get() != null) {
            if (write && !activeWrite.get()) throw new IllegalStateException("READ_TO_WRITE_PROMOTION");
            return work.get();
        }
        requireAvailable();
        if (write) {
            try {
                if (!writers.tryAcquire(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS))
                    throw new IllegalStateException("PERSISTENCE_WRITER_TIMEOUT");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("PERSISTENCE_CALLER_INTERRUPTED", interrupted);
            }
        }
        T result = execution.call(() -> executeTransaction(write, work, providerBudget), write ? writers::release : () -> {},
                  this::requireAvailable, deadline, abandonedCleanup, borrowedInput, providerBudget);
        synchronized (execution) {
            if (retired) throw new IllegalStateException(write ? "PERSISTENCE_COMMITTED_STORE_UNAVAILABLE"
                    : "PERSISTENCE_UNAVAILABLE");
            return result;
        }
    }

    @Override public void requireAvailable() {
        synchronized (execution) {
            if (closing || closed || retired) throw new IllegalStateException("PERSISTENCE_UNAVAILABLE");
        }
    }

    private void retire(Throwable failure) {
        synchronized (execution) {
            if (!retired) retirementFailure = failure;
            retired = true;
        }
    }

    private static final class StoreFailure extends IllegalStateException {
        private final Tdb2KnowledgeStore owner;

        StoreFailure(Tdb2KnowledgeStore owner, String code, Throwable cause) {
            super(code, cause);
            this.owner = owner;
        }
    }

    private boolean storageFailure(Throwable failure) {
        boolean io = false;
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof StoreFailure marked) return marked.owner == this;
            if (cause instanceof IOException || cause instanceof org.apache.jena.dboe.base.file.FileException) io = true;
        }
        if (!io) return false;
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            boolean jenaStorage = false;
            boolean ownStore = false;
            for (StackTraceElement frame : cause.getStackTrace()) {
                String owner = frame.getClassName();
                if (owner.startsWith("org.apache.jena.dboe.") || owner.startsWith("org.apache.jena.tdb2."))
                    jenaStorage = true;
                if (owner.startsWith("org.karabakom.")) {
                    ownStore = owner.equals(Tdb2KnowledgeStore.class.getName());
                    break;
                }
            }
            if (jenaStorage && ownStore) return true;
        }
        return false;
    }

    private static Throwable preserve(Throwable primary, Throwable secondary) {
        if (primary == null) return secondary;
        if (secondary != null && primary != secondary) primary.addSuppressed(secondary);
        return primary;
    }

    private static RuntimeException propagate(Throwable failure) {
        if (failure instanceof Error error) throw error;
        return (RuntimeException) failure;
    }

    private <T> T executeTransaction(boolean write, Supplier<T> work) {
        return executeTransaction(write,work,null);
    }

    private <T> T executeTransaction(boolean write, Supplier<T> work, ProviderReadBudget providerBudget) {
        while (true) {
            if (providerBudget != null) providerBudget.checkpoint();
            requireAvailable();
            try {
                if (lifecycle.readLock().tryLock(100, TimeUnit.MILLISECONDS)) break;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Protected persistence worker interrupted", interrupted);
            }
        }
        try {
              if (providerBudget != null) providerBudget.checkpoint();
            requireAvailable();
            activeWrite.set(write);
            try { dataset.begin(write ? ReadWrite.WRITE : ReadWrite.READ); }
            catch (RuntimeException | Error failure) {
                retire(failure);
                try { dataset.end(); }
                catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
                throw new StoreFailure(this, "PERSISTENCE_BEGIN_FAILED", failure);
            }
            Throwable primary = null;
            Throwable cleanup = null;
            T result = null;
            boolean commitAttempted = false;
            boolean committed = false;
            boolean storageBodyFailure = false;
            try {
                  if (providerBudget != null) providerBudget.checkpoint();
                  result = work.get();
                  if (providerBudget != null) providerBudget.checkpoint();
                requireAvailable();
                if (write) {
                    synchronized (execution) {
                        requireAvailable();
                        if (!execution.commitDecision()) throw new IllegalStateException("PERSISTENCE_CANCELLED");
                    }
                    commitAttempted = true;
                    dataset.commit();
                    committed = true;
                }
            } catch (RuntimeException | Error failure) {
                storageBodyFailure = !commitAttempted && storageFailure(failure);
                if (commitAttempted || storageBodyFailure) retire(failure);
                primary = failure;
            } finally {
                if (write && !committed && !commitAttempted) {
                    try { dataset.abort(); }
                    catch (RuntimeException | Error failure) { retire(failure); cleanup = preserve(cleanup, failure); }
                }
                try { dataset.end(); }
                catch (RuntimeException | Error failure) { retire(failure); cleanup = preserve(cleanup, failure); }
            }
            if (cleanup != null && primary != null) primary.addSuppressed(cleanup);
            if (commitAttempted && !committed)
                throw new StoreFailure(this, "PERSISTENCE_OUTCOME_UNCERTAIN_COMMIT", primary);
            if (committed && cleanup != null)
                throw new StoreFailure(this, "PERSISTENCE_COMMITTED_STORE_UNAVAILABLE", cleanup);
            if (cleanup != null)
                throw new StoreFailure(this, "PERSISTENCE_OUTCOME_UNCERTAIN_CLEANUP", primary == null ? cleanup : primary);
            if (storageBodyFailure) throw new StoreFailure(this, "PERSISTENCE_STORAGE_FAILURE", primary);
            if (primary != null) throw propagate(primary);
            synchronized (execution) {
                if (retired) throw new IllegalStateException("PERSISTENCE_UNAVAILABLE");
                return result;
            }
        } finally {
            activeWrite.remove();
            lifecycle.readLock().unlock();
        }
    }

    @Override public org.karabakom.engine.explorer.OntologyLookup.Result concepts(
            org.karabakom.engine.explorer.OntologyLookup.Request request, java.time.Duration budget) {
        long deadline = System.nanoTime() + budget.toNanos();
        acquire(lifecycle.readLock(), deadline);
        try {
            requireAvailable();
            var ontology = configuration.ontology();
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            var result = org.karabakom.engine.explorer.OntologyLookup.read(ontology.engine(), ontology.identity(), request,
                    Duration.ofNanos(remaining));
            if (deadline - System.nanoTime() <= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            requireAvailable();
            return result;
        } finally { lifecycle.readLock().unlock(); }
    }

    @Override public String visitOntology(java.util.function.BiConsumer<String,org.karabakom.engine.graph.OntologyGraphView> visitor) {
        lifecycle.readLock().lock();
        try {
            requireAvailable();
            var ontology = configuration.ontology();
            ontology.engine().visitOntologyGraphs(visitor);
            requireAvailable();
            return ontology.identity();
        } finally { lifecycle.readLock().unlock(); }
    }

    @Override public MatchingVocabulary visitMatchingVocabulary(ImportStorage.VocabularyVisitor visitor) {
        return transaction(false, () -> {
            var selected = load(head());
            var ontology = configuration.ontology();
            ontology.engine().visitOntologyGraphs((edition, graph) -> visitor.accept(edition, graph, null));
            for (String graph : new java.util.TreeSet<>(selected.active())) {
                if (graph.startsWith(GRAPH + "vocabulary:v-"))
                    org.karabakom.engine.graph.OntologyGraphView.visit(graph, dataset.getNamedModel(graph),
                            (edition, view) -> visitor.accept(edition, view, selected.id()));
            }
            return new MatchingVocabulary(ontology.identity(), selected.id());
        });
    }

    @Override public org.karabakom.engine.explorer.OntologyLookup.Result enterpriseConcept(
            String iri, String graph, UUID snapshot, Duration budget) {
        if (iri == null || graph == null || snapshot == null || budget == null || budget.isNegative()
                || !graph.startsWith(GRAPH + "vocabulary:v-") || !vocabularyFamily(graph, iri))
            throw new IllegalArgumentException("INVALID_VOCABULARY_REFERENCE");
        return transaction(false, () -> {
            if (!load(head()).id().equals(snapshot))
                throw new IllegalStateException("STALE_VOCABULARY_SNAPSHOT");
            var selected = load(snapshot);
            if (!selected.active().contains(graph))
                throw new IllegalArgumentException("INACTIVE_VOCABULARY_REVISION");
            var model = dataset.getNamedModel(graph);
            var subject = model.getResource(iri);
            var categories = new TreeSet<String>();
            for (var type : model.listObjectsOfProperty(subject, org.apache.jena.vocabulary.RDF.type).toList()) {
                if (!type.isURIResource()) continue;
                String value = type.asResource().getURI();
                if (value.equals(org.apache.jena.vocabulary.OWL.Class.getURI())) categories.add("OWL_CLASS");
                else if (value.equals("http://www.w3.org/2004/02/skos/core#Concept")) categories.add("SKOS_CONCEPT");
                else if (value.equals("https://karabakom.org/karabakom/ontology/capability/Capability")) categories.add("CAPABILITY");
                else if (value.equals(org.apache.jena.vocabulary.OWL.DatatypeProperty.getURI())) categories.add("DATATYPE_PROPERTY");
                else if (value.equals(org.apache.jena.vocabulary.OWL.ObjectProperty.getURI())) categories.add("OBJECT_PROPERTY");
            }
            var concepts = categories.isEmpty() ? List.<org.karabakom.engine.explorer.OntologyLookup.Concept>of()
                    : List.of(new org.karabakom.engine.explorer.OntologyLookup.Concept(
                            iri, List.copyOf(categories), List.of()));
            return new org.karabakom.engine.explorer.OntologyLookup.Result(
                    configuration.ontology().identity(), concepts, List.of(), false);
        }, System.nanoTime() + Math.min(budget.toNanos(), PersistenceExecution.WAIT_NANOS));
    }

    /**
     * Prepare the installed ontology comparator before publishing discovery routes.
     * The store owns this detached OWL Micro session until close. Failure disables
     * the comparator until restart. This operation never enters a TDB2 transaction.
     */
    @Override public void prepareDiscoveryReasoning() {
        lifecycle.writeLock().lock();
        try {
            requireComparator();
            if (discoverySession == null) {
                var defaults = ReasoningOptions.defaults();
                try {
                    discoverySession = configuration.ontology().engine().openSession(QueryScope.ontologyUnion(),
                            new ReasoningOptions(200000, defaults.preparationBudget(), defaults.operationBudget()));
                    requireComparator();
                } catch (RuntimeException | Error failure) {
                    reasoningUnavailable = true;
                    throw failure;
                }
            }
        } finally { lifecycle.writeLock().unlock(); }
    }

    private void requireComparator() {
        if (closing || retired || reasoningUnavailable) throw new IllegalStateException("DISCOVERY_UNAVAILABLE");
    }

    private static void acquire(Lock lock, long deadline) {
        try {
            if (!lock.tryLock(deadline - System.nanoTime(), TimeUnit.NANOSECONDS))
                throw new IllegalStateException("DISCOVERY_TIMEOUT");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("DISCOVERY_UNAVAILABLE", interrupted);
        }
    }

    @Override public SemanticMatchResult compareOutputClasses(String offered,String required,long deadlineNanos) {
        requireComparator();
        boolean serialized = !offered.equals(required);
        if (serialized) acquire(reasoningAccess, deadlineNanos);
        try {
            acquire(lifecycle.readLock(), deadlineNanos);
            try {
                requireComparator();
                return matchOutputClasses(offered, required, deadlineNanos);
            } finally { lifecycle.readLock().unlock(); }
        } finally {
            if (serialized) reasoningAccess.unlock();
        }
    }

    private SemanticMatchResult matchOutputClasses(String offered, String required, long deadlineNanos) {
        long remaining = deadlineNanos - System.nanoTime();
        if (remaining < 1_000_000L) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        var budget = Duration.ofNanos(remaining);
        var engine = configuration.ontology().engine();
        var scope = QueryScope.ontologyUnion();
        var explorer = new org.karabakom.engine.explorer.ExplorerOptions(scope,List.of("en"),
                new org.karabakom.engine.query.QueryOptions(budget,128,128,8192),8,256);
        // Identity still requires scoped kind validation, but never consults entailment.
        var strategy = offered.equals(required) ? SemanticMatchRequest.Strategy.ASSERTED_ONLY
                : SemanticMatchRequest.Strategy.REASONING_ON_DEMAND;
        var request = new SemanticMatchRequest(org.apache.jena.graph.NodeFactory.createURI(offered),
                org.apache.jena.graph.NodeFactory.createURI(required),SemanticMatchRequest.Kind.CLASS,
                SemanticMatchRequest.Objective.DIRECTIONAL,new SemanticMatchRequest.Options(
                strategy,explorer,1,2));
        SemanticMatchResult match;
        if (strategy == SemanticMatchRequest.Strategy.ASSERTED_ONLY) {
            match = engine.match(request);
        } else if (discoverySession != null) {
            try {
                match = engine.match(request, discoverySession);
            } finally {
                reasoningUnavailable = discoverySession.state() != ReasoningSession.State.READY;
            }
            if (reasoningUnavailable || match.completion() == SemanticMatchResult.Completion.EXECUTION_FAILURE)
                throw new IllegalStateException("DISCOVERY_UNAVAILABLE");
        } else {
            // Standalone store API. Hosted discovery always prepares before route construction.
            try (var session = engine.openSession(scope, new ReasoningOptions(200000, budget, budget))) {
                match = engine.match(request, session);
            } catch (ReasoningException e) {
                if (e.reason() == ReasoningException.Reason.PREPARATION_TIMEOUT)
                    throw new IllegalStateException("DISCOVERY_TIMEOUT", e);
                throw e;
            }
        }
        if (System.nanoTime() - deadlineNanos >= 0 || match.completion() == SemanticMatchResult.Completion.TIMEOUT)
            throw new IllegalStateException("DISCOVERY_TIMEOUT");
        return match;
    }

    @Override public Description describe(Set<String> subjects, int maximumTriples, long deadlineNanos) {
        var requested = Set.copyOf(subjects);
        if (requested.size() > 256 || maximumTriples < 1 || maximumTriples > 8192)
            throw new IllegalArgumentException("DISCOVERY_LIMIT");
        try { return transaction(false, () -> {
            var snapshot = load(head());
            var model = ModelFactory.createDefaultModel();
            var references = ModelFactory.createDefaultModel();
            try {
                for (String subject : requested) {
                    var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                            org.apache.jena.graph.NodeFactory.createURI(subject),org.apache.jena.graph.Node.ANY,org.apache.jena.graph.Node.ANY);
                    try {
                        while (matches.hasNext()) {
                            if (System.nanoTime() - deadlineNanos >= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                            var quad = matches.next();
                            if (!quad.getGraph().isURI()) continue;
                            String name = quad.getGraph().getURI();
                            if (snapshot.active().contains(name)) model.getGraph().add(quad.asTriple());
                            else if (snapshot.references().contains(name)) references.getGraph().add(quad.asTriple());
                            if (model.size()+references.size() > maximumTriples) throw new IllegalStateException("DISCOVERY_LIMIT");
                        }
                    } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
                }
                // Declarations point toward their subjects. A subject-only projection could miss
                // a mandatory declaration outside the consumer grant. Retain only the affected
                // target, never the hidden declaration identity or its asserted purpose.
                var targets = new HashSet<>(requested);
                String root = "https://karabakom.org/karabakom/ontology/";
                for (var projected : List.of(model,references)) {
                    projected.listObjectsOfProperty(projected.getProperty(root+"core/isVersionOf")).forEachRemaining(node -> {
                        if (node.isURIResource()) targets.add(node.asResource().getURI());
                    });
                }
                var withheld = new HashSet<String>();
                int inspected = 0;
                for (String target : targets) for (String predicate : List.of("governance/aboutRevision","governance/aboutResource",
                        "governance/withdrawsAuthority")) {
                    if (System.nanoTime()-deadlineNanos>=0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                    var links = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                            org.apache.jena.graph.Node.ANY,org.apache.jena.graph.NodeFactory.createURI(root+predicate),
                            org.apache.jena.graph.NodeFactory.createURI(target));
                    try {
                        while (links.hasNext()) {
                            if (System.nanoTime()-deadlineNanos>=0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                            var q = links.next();
                            if (!q.getGraph().isURI() || !snapshot.active().contains(q.getGraph().getURI())) continue;
                            if (++inspected>maximumTriples) throw new IllegalStateException("DISCOVERY_LIMIT");
                            if (!q.getSubject().isURI() || !requested.contains(q.getSubject().getURI())) withheld.add(target);
                        }
                    } finally { org.apache.jena.atlas.iterator.Iter.close(links); }
                }
                return new Description(snapshot.id(),snapshot.metadata().composition(),model,references,withheld);
            } catch (RuntimeException | Error failure) {
                references.close();
                model.close();
                throw failure;
            }
        }, deadlineNanos); }
        catch (IllegalStateException failure) {
            if (Set.of("PERSISTENCE_ADMISSION_TIMEOUT", "PERSISTENCE_DEADLINE_CANCELLED",
                    "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN").contains(failure.getMessage()))
                throw new IllegalStateException("DISCOVERY_TIMEOUT", failure);
            throw failure;
        }
    }

    @Override public PublishedFacts publishedFacts(Set<String> subjects) {
        return publishedFacts(subjects,System.nanoTime()+PersistenceExecution.WAIT_NANOS);
    }

    @Override public PublishedFacts publishedFacts(Set<String> subjects,long deadline) {
        var requested = Set.copyOf(subjects);
        return transaction(false, () -> {
            if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            var snapshot = load(head());
            var facts = new HashMap<String,Map<String,Set<String>>>();
            var stable = new HashSet<String>();
            var related = new HashSet<String>();
            String root = "https://karabakom.org/karabakom/ontology/";
            for (String subject : requested) {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                var values = activeFacts(snapshot,subject,deadline);
                facts.put(subject,values);
                related.addAll(values.getOrDefault(root+"capability/commitsToContractRevision",Set.of()));
                related.addAll(values.getOrDefault(root+"capability/providerDeclaration",Set.of()));
            }
            for (String subject : related) {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                facts.computeIfAbsent(subject,key -> activeFacts(snapshot,key,deadline));
            }
            for (var values : facts.values()) stable.addAll(values.getOrDefault(root+"core/isVersionOf",Set.of()));
            for (String subject : stable) {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                facts.computeIfAbsent(subject,key -> activeFacts(snapshot,key,deadline));
            }
            return new PublishedFacts(snapshot.id(),snapshot.metadata().composition(),Map.copyOf(facts));
        },deadline);
    }

    private Map<String,Set<String>> activeFacts(Snapshot snapshot,String subject,long deadline) {
        var values = new HashMap<String,Set<String>>();
        var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.NodeFactory.createURI(subject),org.apache.jena.graph.Node.ANY,org.apache.jena.graph.Node.ANY);
        try {
            matches.forEachRemaining(quad -> {
                if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                if (quad.getGraph().isURI() && snapshot.active().contains(quad.getGraph().getURI()) && quad.getObject().isURI())
                    values.computeIfAbsent(quad.getPredicate().getURI(),key -> new HashSet<>()).add(quad.getObject().getURI());
            });
        } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
        values.replaceAll((key,targets) -> Set.copyOf(targets));
        return Map.copyOf(values);
    }

    @Override public Snapshot current() { return transaction(false, () -> load(head())); }
    @Override public UUID currentHead() { return transaction(false, this::head); }
    @Override public UUID currentHead(long deadline) { return transaction(false,this::head,deadline); }
    /** Read the head under a Provider request whose admission remains held through worker cleanup. */
    public UUID currentHead(ProviderReadBudget budget) { return transaction(false,this::head,budget); }
    @Override public Snapshot snapshot(UUID id) { return transaction(false, () -> load(id)); }
    @Override public Set<String> activeVocabularyGraphs(UUID id) {
        requireAvailable();
        var verified = verifiedVocabulary.get(id);
        if (verified != null) return verified;
        return transaction(false, () -> {
            var vocabulary = vocabularyGraphs(load(id));
            verifiedVocabulary.put(id,vocabulary);
            return vocabulary;
        });
    }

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
        long statements = root().hasProperty(field("previousComposition")) ? 5 : 4;
        for (var item : history) {
            if (!Collections.disjoint(item.active(), item.references()))
                throw new IllegalStateException("Ambiguous snapshot membership " + item.id());
            graphs.addAll(item.active());
            graphs.addAll(item.references());
            if (root().hasProperty(field("previousComposition"))
                    && index().getResource(INTERNAL + item.id()).hasProperty(field("composition"))) statements++;
            statements += 1L + (item.parent().isPresent() ? 1 : 0) + item.active().size() + item.references().size();
        }
        var stored = new HashSet<String>();
        dataset.listNames().forEachRemaining(stored::add);
        if (stored.contains(OntologyLifecycle.GRAPH)) graphs.add(OntologyLifecycle.GRAPH);
        if (stored.contains(ONTOLOGY_STAGING)) {
            receiptIndex = stagedOntologies();
            verifySources(receiptIndex);
            if (stored.contains(ONTOLOGY_SOURCES)) graphs.add(ONTOLOGY_SOURCES);
            graphs.add(ONTOLOGY_STAGING);
        }
        if (stored.contains(WORKSPACE)) graphs.add(WORKSPACE);
        if (stored.contains(INBOX)) graphs.add(INBOX);
        if (stored.contains(STEWARD)) graphs.add(STEWARD);
        if (stored.contains(SEMANTIC_PROPOSALS)) graphs.add(SEMANTIC_PROPOSALS);
        if (stored.contains(HUMAN_USERS)) graphs.add(HUMAN_USERS);
        if (stored.contains(HUMAN_AUDIT)) graphs.add(HUMAN_AUDIT);
        for (String name : List.of(AI, AI_AUDIT, INTERNAL + "ai-custody"))
            if (stored.contains(name)) graphs.add(name);
        if (index().size() != statements || !stored.equals(graphs) || !dataset.getDefaultModel().isEmpty())
            throw new IllegalStateException("Unexpected stored graphs or metadata outside the committed lineage");
        // History was fully loaded and checked above. Immutable snapshots remain owned
        // by this store, so vocabulary identity can be reused without reloading every graph.
        for (int i=history.size()-1;i>=0;i--)
            verifiedVocabulary.put(history.get(i).id(),vocabularyGraphs(history.get(i)));
    }

    private static Set<String> vocabularyGraphs(Snapshot snapshot) {
        return snapshot.active().stream().filter(graph -> graph.startsWith(GRAPH+"vocabulary:v-"))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private static GraphDescriptor descriptor(String name) {
        if (!name.matches(GRAPH + "(assertions|governance|evidence|vocabulary):[a-zA-Z0-9._-]+"))
            throw new IllegalArgumentException("Invalid enterprise graph name: " + name);
        var role = name.startsWith(GRAPH + "evidence:") ? GraphRole.EVIDENCE
                : name.startsWith(GRAPH + "vocabulary:") ? GraphRole.VOCABULARY : GraphRole.ASSERTIONS;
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
            if (!selected.metadata().composition().equals(metadata().composition()) && historicalCompositions.containsKey(id))
                throw new IllegalStateException("HISTORICAL_COMPOSITION_OFFLINE");
            return compose(includeReferences ? union(selected.active(), selected.references()) : selected.active());
        });
    }

    private void define(String name, Model input) {
        define(name, input, null);
    }

    private void define(String name, Model input, String predecessor) {
        descriptor(name);
        if (input.isEmpty()) throw new IllegalArgumentException("Empty description packet " + name);
        if (dataset.containsNamedModel(name)) {
            if (!dataset.getNamedModel(name).isIsomorphicWith(input))
                throw new IllegalArgumentException("Immutable graph conflict " + name);
            return;
        }
        for (var subject : input.listSubjects().toList()) {
            if (subject.isURIResource() && dataset.asDatasetGraph().contains(org.apache.jena.graph.Node.ANY,
                    subject.asNode(), org.apache.jena.graph.Node.ANY, org.apache.jena.graph.Node.ANY)
                    && (predecessor == null || !vocabularyFamily(name, subject.getURI())
                            || !vocabularyFamily(predecessor, subject.getURI())
                            || hasForeignSubject(subject.getURI())))
                throw new IllegalArgumentException("Subject already defined in another packet: " + subject);
        }
        var stored = dataset.getNamedModel(name);
        org.karabakom.engine.ontology.OntologyLoader.merge(input, stored);
        if (!stored.isIsomorphicWith(input))
            throw new IllegalArgumentException("The backend could not preserve the submitted RDF terms in " + name);
    }

    private boolean hasForeignSubject(String subject) {
        var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.NodeFactory.createURI(subject), org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.Node.ANY);
        try {
            while (matches.hasNext()) {
                var graph = matches.next().getGraph();
                if (!graph.isURI() || !vocabularyFamily(graph.getURI(), subject)) return true;
            }
            return false;
        } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
    }

    static boolean vocabularyFamily(String graph, String subject) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256").digest(
                    subject.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String root = GRAPH + "vocabulary:v-" + java.util.HexFormat.of().formatHex(digest);
            return graph.equals(root) || graph.startsWith(root + "-r-");
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    @Override public Model definition(String graph) {
        return transaction(false, () -> {
            descriptor(graph);
            if (!dataset.containsNamedModel(graph)) throw new IllegalArgumentException("Unknown enterprise graph " + graph);
            return ModelFactory.createDefaultModel().add(dataset.getNamedModel(graph));
        });
    }

    @Override public Commit revise(UUID base, String predecessor, String successor, Model definition,
            Runnable authorize) {
        return transaction(true, () -> {
            var snapshot = load(head());
            if (!snapshot.id().equals(base)) throw new IllegalStateException("STALE_SNAPSHOT");
            if (!snapshot.active().contains(predecessor) || snapshot.references().contains(successor)
                    || snapshot.active().contains(successor))
                throw new IllegalArgumentException("STALE_PREDECESSOR");
            var subjects = definition.listSubjects().toList();
            if (subjects.size() != 1 || !subjects.getFirst().isURIResource()
                    || !vocabularyFamily(predecessor, subjects.getFirst().getURI())
                    || !vocabularyFamily(successor, subjects.getFirst().getURI()))
                throw new IllegalArgumentException("INVALID_VOCABULARY_REVISION");
            String canonical = subjects.getFirst().getURI();
            for (String graph : snapshot.active()) {
                if (graph.equals(predecessor)) continue;
                if (hasLocalReference(graph, canonical::equals))
                    throw new IllegalStateException("ACTIVE_UNPINNED_REFERENCE");
            }
            define(successor, definition, predecessor);
            var active = new TreeSet<>(snapshot.active());
            active.remove(predecessor);
            active.add(successor);
            var history = new TreeSet<>(snapshot.references());
            history.add(predecessor);
            return checkedCommit(base, active, history, authorize, false);
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true);
    }

    private boolean hasLocalReference(String graph, java.util.function.Predicate<String> term) {
        var packet = dataset.getNamedModel(graph);
        var references = packet.listSubjectsWithProperty(org.apache.jena.vocabulary.RDF.type,
                packet.createResource("https://karabakom.org/karabakom/ontology/core/SemanticReference"));
        try {
            while (references.hasNext()) {
                var reference = references.next();
                var value = reference.getProperty(packet.createProperty(
                        "https://karabakom.org/karabakom/ontology/core/referencedTermIRI"));
                if (value != null && term.test(value.getString())
                        && !reference.hasProperty(packet.createProperty(
                                "https://karabakom.org/karabakom/ontology/core/referencedOntologyIRI"))
                        && !reference.hasProperty(packet.createProperty(
                                "https://karabakom.org/karabakom/ontology/core/referencedVocabularyGraphIRI"))) return true;
            }
            return false;
        } finally { references.close(); }
    }

    @Override public Commit reaffirm(UUID expected, Runnable authorize) {
        return transaction(true, () -> {
            var snapshot = load(head());
            if (!snapshot.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
            return checkedCommit(expected, snapshot.active(), snapshot.references(), authorize, true);
        });
    }

    @Override public Commit advanceCanonicalResolution(UUID expected, Runnable authorize) {
        return transaction(true, () -> {
            var snapshot = load(head());
            if (!snapshot.id().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
            return checkedCommit(expected, snapshot.active(), snapshot.references(), authorize, false);
        });
    }

    @Override public <T> T governedDecision(UUID expected, UUID correlation, String fingerprint, Supplier<T> action,
            java.util.function.Function<T, StewardDecision> evidence, Runnable authorize) {
        Objects.requireNonNull(correlation);
        return transaction(true, () -> {
            if (!head().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
            var journal = dataset.getNamedModel(STEWARD);
            var subject = journal.createResource(STEWARD + ":" + UUID.randomUUID());
            if (journal.listResourcesWithProperty(field("decisionFingerprint"), fingerprint).hasNext())
                throw new IllegalStateException("DECISION_ALREADY_RECORDED");
            authorize.run();
            T result = action.get();
            StewardDecision proposed = Objects.requireNonNull(evidence.apply(result));
            if (!correlation.equals(proposed.correlation()) || !expected.equals(proposed.base())
                    || !head().equals(proposed.result()) || proposed.namespace() == null
                    || proposed.outcome() == null || proposed.evidence() == null)
                throw new IllegalStateException("INVALID_STEWARD_EVIDENCE");
            var recorded = new StewardDecision(correlation, Instant.now(), expected, proposed.result(),
                    proposed.issuer(), proposed.subject(), proposed.client(), proposed.namespace(),
                    proposed.outcome(), proposed.canonicalIri(), proposed.revision(), proposed.evidence());
            subject.addProperty(field("stewardDecision"), JSON.toJson(Map.ofEntries(
                    Map.entry("correlation", recorded.correlation().toString()),
                    Map.entry("timestamp", recorded.timestamp().toString()),
                    Map.entry("base", recorded.base().toString()),
                    Map.entry("result", recorded.result().toString()),
                    Map.entry("issuer", recorded.issuer()), Map.entry("subject", recorded.subject()),
                    Map.entry("client", recorded.client()), Map.entry("namespace", recorded.namespace()),
                    Map.entry("outcome", recorded.outcome()),
                    Map.entry("canonicalIri", Objects.toString(recorded.canonicalIri(), "")),
                    Map.entry("revision", Objects.toString(recorded.revision(), "")),
                    Map.entry("evidence", recorded.evidence()))))
                    .addProperty(field("decisionFingerprint"), fingerprint)
                    .addProperty(field("decisionCorrelation"), correlation.toString());
            authorize.run();
            return result;
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true);
    }

    @Override public List<StewardDecision> stewardDecisions(UUID correlation) {
        return transaction(false, () -> {
            var journal = dataset.getNamedModel(STEWARD);
            return journal.listResourcesWithProperty(field("decisionCorrelation"), correlation.toString())
                    .toList().stream().map(subject -> decodeStewardDecision(subject
                            .getRequiredProperty(field("stewardDecision")).getString()))
                    .toList();
        });
    }

    @Override public List<StewardDecision> canonicalResolutions() {
        return transaction(false, () -> dataset.getNamedModel(STEWARD)
                .listResourcesWithProperty(field("stewardDecision")).toList().stream()
                .map(subject -> decodeStewardDecision(subject.getRequiredProperty(field("stewardDecision"))
                        .getString()))
                .filter(decision -> "CANONICAL_RESOLUTION".equals(decision.outcome())).toList());
    }

    @Override public String preferredCanonical(String iri) {
        for (var decision : canonicalResolutions()) {
            var evidence = com.google.gson.JsonParser.parseString(decision.evidence()).getAsJsonObject();
            if (iri.equals(evidence.get("source").getAsString())) {
                var current = current();
                if (!current.active().contains(evidence.get("sourceRevision").getAsString()))
                    throw new IllegalStateException("STALE_CANONICAL_RESOLUTION");
                String targetRevision = evidence.get("preferredRevision").getAsString();
                String targetGrant = evidence.getAsJsonObject("authorization").get("targetGrant").getAsString();
                if ("urn:karabakom:catalog:standard-read".equals(targetGrant)) {
                    if (configuration.ontology().engine().sparql().documents().entries().values().stream()
                            .noneMatch(entry -> entry.graph().graphIri().equals(targetRevision)))
                        throw new IllegalStateException("STALE_CANONICAL_RESOLUTION");
                } else if (!current.active().contains(targetRevision))
                    throw new IllegalStateException("STALE_CANONICAL_RESOLUTION");
                return decision.canonicalIri();
            }
        }
        return iri;
    }

    @Override public CanonicalImpact canonicalImpact(String iri) {
        return transaction(false, () -> {
            var snapshot = load(head());
            var references = new ArrayList<CanonicalDependency>();
            var graphs = new TreeSet<>(union(snapshot.active(), snapshot.references()));
            for (var historical : history()) {
                graphs.addAll(historical.active());
                graphs.addAll(historical.references());
            }
            if (graphs.size() > 8192) throw new IllegalStateException("DEPENDENCY_IMPACT_LIMIT");
            record Owner(String graph, String subject, String kind, boolean active) {}
            var ownersByReference = new HashMap<String,List<Owner>>();
            for (String graph : graphs) {
                var model = dataset.getNamedModel(graph);
                var links = model.listStatements(null, model.createProperty(
                        "https://karabakom.org/karabakom/ontology/core/hasSemanticReference"),
                        (org.apache.jena.rdf.model.RDFNode)null);
                try {
                    while (links.hasNext()) {
                        var link = links.next();
                        if (!link.getObject().isURIResource()) continue;
                        var types = link.getSubject().listProperties(org.apache.jena.vocabulary.RDF.type)
                                .toList().stream().map(statement -> statement.getObject().toString())
                                .sorted().toList();
                        ownersByReference.computeIfAbsent(link.getResource().getURI(), ignored -> new ArrayList<>())
                                .add(new Owner(graph,link.getSubject().toString(),
                                        types.isEmpty() ? "SEMANTIC_SLOT" : String.join(",",types),
                                        snapshot.active().contains(graph)));
                    }
                } finally { links.close(); }
            }
            for (String graph : graphs) {
                var model = dataset.getNamedModel(graph);
                var rows = model.listStatements();
                try {
                    while (rows.hasNext()) {
                        var row = rows.next();
                        var object = row.getObject();
                        if (!(object.isURIResource() && iri.equals(object.asResource().getURI())
                                || object.isLiteral() && iri.equals(object.asLiteral().getString()))) continue;
                        String predicate = row.getPredicate().getURI();
                        String kind = predicate.endsWith("/realizesCapability") ? "CAPABILITY_OFFERING"
                                : predicate.endsWith("/referencedTermIRI") ? "SEMANTIC_REFERENCE"
                                : "SEMANTIC_ASSOCIATION";
                        var citedGraph = row.getSubject().getProperty(model.createProperty(
                                "https://karabakom.org/karabakom/ontology/core/referencedVocabularyGraphIRI"));
                        var citedSnapshot = row.getSubject().getProperty(model.createProperty(
                                "https://karabakom.org/karabakom/ontology/core/referencedVocabularySnapshotIRI"));
                        references.add(new CanonicalDependency(graph, row.getSubject().toString(), predicate,
                                kind, citedGraph == null ? null : citedGraph.getObject().asLiteral().getString(),
                                citedSnapshot == null ? null : citedSnapshot.getObject().asLiteral().getString(),
                                snapshot.active().contains(graph)));
                        if ("SEMANTIC_REFERENCE".equals(kind)) {
                            for (var owner : ownersByReference.getOrDefault(row.getSubject().toString(), List.of()))
                                    references.add(new CanonicalDependency(owner.graph(), owner.subject(),
                                            "https://karabakom.org/karabakom/ontology/core/hasSemanticReference",
                                            owner.kind(),
                                            citedGraph == null ? null : citedGraph.getObject().asLiteral().getString(),
                                            citedSnapshot == null ? null : citedSnapshot.getObject().asLiteral().getString(),
                                            owner.active()));
                        }
                        if (references.size() > 4096) throw new IllegalStateException("DEPENDENCY_IMPACT_LIMIT");
                    }
                } finally { rows.close(); }
            }
            var proposals = new ArrayList<UUID>();
            var rows = dataset.getNamedModel(SEMANTIC_PROPOSALS)
                    .listResourcesWithProperty(field("semanticProposal"));
            try {
                while (rows.hasNext()) {
                    var proposal = JSON.fromJson(value(rows.next(), "semanticProposal"), SemanticProposal.class);
                    var payload = com.google.gson.JsonParser.parseString(proposal.payload()).getAsJsonObject();
                    if (payload.has("definition")) {
                        var definition = payload.getAsJsonObject("definition");
                        if (iri.equals(definition.get("namespace").getAsString()
                                + definition.get("localName").getAsString())
                                || jsonContainsIdentity(payload, iri)) proposals.add(proposal.id());
                        if (proposals.size() > 1024) throw new IllegalStateException("DEPENDENCY_IMPACT_LIMIT");
                    }
                }
            } finally { rows.close(); }
            references.sort(Comparator.comparing(CanonicalDependency::graph)
                    .thenComparing(CanonicalDependency::subject)
                    .thenComparing(CanonicalDependency::predicate));
            proposals.sort(Comparator.naturalOrder());
            return new CanonicalImpact(references, proposals);
        });
    }

    private static boolean jsonContainsIdentity(com.google.gson.JsonElement value, String iri) {
        if (value.isJsonPrimitive()) return value.getAsJsonPrimitive().isString()
                && iri.equals(value.getAsString());
        if (value.isJsonArray())
            for (var item : value.getAsJsonArray()) if (jsonContainsIdentity(item, iri)) return true;
        if (value.isJsonObject())
            for (var item : value.getAsJsonObject().entrySet())
                if (jsonContainsIdentity(item.getValue(), iri)) return true;
        return false;
    }

    private Resource semanticProposalRecord(UUID id) {
        return dataset.getNamedModel(SEMANTIC_PROPOSALS).getResource(SEMANTIC_PROPOSALS + ":" + id);
    }

    private SemanticProposal readSemanticProposal(UUID id) {
        var record = semanticProposalRecord(id);
        if (!record.hasProperty(field("semanticProposal"))) throw new NoSuchElementException("PROPOSAL_UNAVAILABLE");
        return JSON.fromJson(value(record, "semanticProposal"), SemanticProposal.class);
    }

    @Override public SemanticProposal appendSemanticProposal(UUID expected, UUID id, String namespace,
            String owner, String payload, Runnable authorize) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(namespace);
        Objects.requireNonNull(owner);
        if (payload == null || payload.isBlank() || payload.length() > 262144)
            throw new IllegalArgumentException("INVALID_PROPOSAL");
        return transaction(true, () -> {
            if (!head().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
            authorize.run();
            var record = semanticProposalRecord(id);
            if (record.hasProperty(field("semanticProposal")) || record.hasProperty(field("proposalDecision")))
                throw new IllegalStateException("PROPOSAL_ALREADY_RECORDED");
            var result = new SemanticProposal(id, Instant.now(), namespace, owner, payload);
            record.addProperty(field("semanticProposal"), JSON.toJson(result));
            authorize.run();
            return result;
        });
    }

    @Override public SemanticProposal semanticProposal(UUID id) {
        return transaction(false, () -> readSemanticProposal(Objects.requireNonNull(id)));
    }

    @Override public ProposalDecision proposalDecision(UUID id) {
        return transaction(false, () -> {
            var record = semanticProposalRecord(Objects.requireNonNull(id));
            if (!record.hasProperty(field("proposalDecision")))
                throw new NoSuchElementException("DECISION_UNAVAILABLE");
            return JSON.fromJson(value(record, "proposalDecision"), ProposalDecision.class);
        });
    }

    @Override public Optional<ProposalDecision> proposalConsolidation(UUID proposal) {
        return transaction(false, () -> {
            var record = semanticProposalRecord(Objects.requireNonNull(proposal));
            if (!record.hasProperty(field("semanticProposal")))
                throw new NoSuchElementException("PROPOSAL_UNAVAILABLE");
            if (!record.hasProperty(field("consolidatedBy"))) return Optional.empty();
            var decision = semanticProposalRecord(UUID.fromString(value(record, "consolidatedBy")));
            return Optional.of(JSON.fromJson(value(decision, "proposalDecision"), ProposalDecision.class));
        });
    }

    @Override public ProposalDecision appendProposalDecision(UUID expected, UUID id, String namespace,
            List<UUID> proposals, String outcome, String evidence, Runnable authorize) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(namespace);
        if (proposals == null || proposals.size() < 2 || proposals.size() > 32
                || new HashSet<>(proposals).size() != proposals.size()
                || !"ESTABLISHED_EQUIVALENCE".equals(outcome)
                || evidence == null || evidence.isBlank() || evidence.length() > 262144)
            throw new IllegalArgumentException("INVALID_CONSOLIDATION");
        return transaction(true, () -> {
            if (!head().equals(expected)) throw new IllegalStateException("STALE_SNAPSHOT");
            authorize.run();
            for (var proposal : proposals) {
                readSemanticProposal(proposal);
                if (semanticProposalRecord(proposal).hasProperty(field("consolidatedBy")))
                    throw new IllegalStateException("PROPOSAL_ALREADY_CONSOLIDATED");
            }
            var record = semanticProposalRecord(id);
            if (record.hasProperty(field("proposalDecision")) || record.hasProperty(field("semanticProposal")))
                throw new IllegalStateException("DECISION_ALREADY_RECORDED");
            var result = new ProposalDecision(id, Instant.now(), expected, namespace, proposals, outcome, evidence);
            record.addProperty(field("proposalDecision"), JSON.toJson(result));
            for (var proposal : proposals)
                semanticProposalRecord(proposal).addProperty(field("consolidatedBy"), id.toString());
            authorize.run();
            return result;
        });
    }


    private static StewardDecision decodeStewardDecision(String json) {
        var value = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        java.util.function.Function<String, String> field = name -> value.get(name).getAsString();
        return new StewardDecision(UUID.fromString(field.apply("correlation")),
                Instant.parse(field.apply("timestamp")), UUID.fromString(field.apply("base")),
                UUID.fromString(field.apply("result")), field.apply("issuer"), field.apply("subject"),
                field.apply("client"), field.apply("namespace"), field.apply("outcome"),
                field.apply("canonicalIri").isEmpty() ? null : field.apply("canonicalIri"),
                field.apply("revision").isEmpty() ? null : field.apply("revision"), field.apply("evidence"));
    }

    @Override public Commit commit(UUID base, Map<String, Model> definitions, Set<String> active, Set<String> references) {
        return commit(base, definitions, active, references, () -> {});
    }

    /** Governed commit seam. Authorization runs after candidate validation and before transaction commit. */
    @Override public Commit commit(UUID base, Map<String, Model> definitions, Set<String> active, Set<String> references,
            Runnable beforeCommit) {
        var current = Set.copyOf(active);
        var pins = Set.copyOf(references);
        var inputs = Map.copyOf(definitions);
        if (!Collections.disjoint(current, pins) || !current.containsAll(inputs.keySet()))
            throw new IllegalArgumentException("New definitions require active membership disjoint from historical pins");
        return transaction(true, () -> {
            if (!head().equals(base)) throw new IllegalStateException("Unknown or stale base snapshot " + base);
            inputs.forEach(this::define);
            return checkedCommit(base, current, pins, beforeCommit, false);
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true);
    }

    private Commit checkedCommit(UUID base, Set<String> active, Set<String> references,
            Runnable authorize, boolean unchanged) {
        var vocabulary = new HashSet<String>();
        for (String graph : active) {
            if (!graph.startsWith(GRAPH + "vocabulary:v-")) continue;
            String tail = graph.substring((GRAPH + "vocabulary:v-").length());
            String identity = tail.split("-r-", 2)[0];
            if (!vocabulary.add(identity)) throw new IllegalArgumentException("DUPLICATE_ACTIVE_REVISION");
        }
        var names = union(active, references);
        var historical = new HashSet<String>(references);
        var seen = new HashSet<String>();
        history().forEach(snapshot -> {
            historical.addAll(snapshot.references());
            seen.addAll(snapshot.active());
            seen.addAll(snapshot.references());
        });
        boolean vocabularyHistory = historical.stream().anyMatch(g -> g.startsWith(GRAPH + "vocabulary:"))
                || seen.stream().anyMatch(g -> g.startsWith(GRAPH + "vocabulary:") && !active.contains(g));
        if (vocabularyHistory) {
            var current = load(base);
            for (String graph : active) if (!current.active().contains(graph) && seen.contains(graph)) {
                if (graph.startsWith(GRAPH + "vocabulary:"))
                    throw new IllegalArgumentException("RETIRED_VOCABULARY_REACTIVATION");
                if (hasLocalReference(graph, term -> historical.stream()
                        .anyMatch(history -> vocabularyFamily(history, term))))
                    throw new IllegalArgumentException("UNPINNED_HISTORICAL_REFERENCE");
            }
        }
        try (var engine = compose(names)) {
            var scope = QueryScope.selectedGraphs(engine.sparql().graphs().stream()
                    .filter(g -> g.role() == GraphRole.ONTOLOGY || active.contains(g.graphIri())
                            || !vocabularyHistory && g.role() == GraphRole.ASSERTIONS)
                    .map(GraphDescriptor::graphIri).toList());
            var report = engine.validate(scope, configuration.shapes(), validationOptions());
            if (report.status() != ValidationResult.Status.COMPLETE || report.outcome() != ValidationResult.Outcome.CONFORMANT)
                throw new IllegalArgumentException("Enterprise validation failed: " + report.status() + "/"
                        + report.outcome() + " " + report.limitation() + " " + report.findings().stream().limit(10).toList());
            var assertions = ModelFactory.createDefaultModel();
            try {
                // Once vocabulary revisions exist, historical packets were validated at
                // their original commit; never merge different editions of one subject.
                (vocabularyHistory ? active : names).forEach(name -> assertions.add(dataset.getNamedModel(name)));
                EnterpriseReferences.verify(configuration.ontology().engine(), assertions, dataset, names, this::load);
            } finally { assertions.close(); }
            authorize.run();
            var snapshot = unchanged ? load(base) : publish(base, active, references);
            return new Commit(snapshot, report);
        }
    }

    private Resource workflow(UUID id) { return inbox().getResource(INBOX + ":workflow:" + id); }

    @Override public Optional<Qualification> qualification(UUID registration) {
        return transaction(false, () -> qualificationInTransaction(registration));
    }

    private Optional<Qualification> qualificationInTransaction(UUID registration) {
        return storedQualification(registration).map(this::decodeQualification);
    }

    private Optional<Qualification> storedQualification(UUID registration) {
        var link = workflow(registration).getProperty(field("qualification"));
        if (link == null) return Optional.empty();
        return Optional.of(JSON.fromJson(link.getResource().getRequiredProperty(field("record")).getString(),
                Qualification.class));
    }

    private Qualification decodeQualification(Qualification stored) {
        return new Qualification(stored.id(),stored.registration(),stored.packetDigest(),
                stored.base(),stored.policy(),stored.state(),
                QualificationEvidenceCodec.decode(stored.evidence()),stored.time());
    }

    @Override public Qualification recordQualification(UUID registration, String packetDigest, UUID base,
            String policy, String state, String evidence, Runnable authorize) {
        return advanceQualification(null,registration,packetDigest,base,policy,state,evidence,authorize);
    }

    @Override public Qualification advanceQualification(UUID expected, UUID registration, String packetDigest,
            UUID base, String policy, String state, String evidence, Runnable authorize) {
        return recordOfferings(expected, registration, packetDigest, base, policy, state, evidence, null, authorize);
    }

    @Override public Map<String,String> matchingEvidence(Set<String> keys) {
        var requested = Set.copyOf(keys);
        return transaction(false, () -> new OfferingRecords(inbox()).matches(requested));
    }

    @Override public void verifyInventoryUnderWriter(List<SelectorEvidence> expected) {
        if (!dataset.isInTransaction() || !new OfferingRecords(inbox()).inventory().equals(expected))
            throw new IllegalStateException("REFRESH_REQUIRED");
    }

    @Override public List<SelectorEvidence> selectorInventory() {
        return transaction(false, () -> new OfferingRecords(inbox()).inventory());
    }

    @Override public SelectorEvidence selectors(TriagePin pin) {
        return transaction(false, () -> new OfferingRecords(inbox()).selectors(workflow(pin.receipt()),pin));
    }

    @Override public Map<String,Correction> corrections(Set<String> offerings) {
        return transaction(false, () -> new OfferingRecords(inbox()).corrections(offerings));
    }

    @Override public Correction correct(Correction change, UUID head, Runnable authorize) {
        return transaction(true, () -> {
            requireBase(head);
            requireNotRejected(change.pin().receipt());
            if (confirmationInTransaction(change.pin().receipt()).isPresent())
                throw new IllegalStateException("TERMINAL_REGISTRATION");
            new OfferingRecords(inbox()).correct(workflow(change.pin().receipt()),change);
            authorize.run();
            return change;
        });
    }

    @Override public ChangeRequest requestChanges(TriagePin pin, String reason, String actor, UUID correlation,
            Runnable authorize) {
        return transaction(true, () -> {
            requireNotRejected(pin.receipt());
            if (confirmationInTransaction(pin.receipt()).isPresent()) throw new IllegalStateException("TERMINAL_REGISTRATION");
            var result = new OfferingRecords(inbox()).request(workflow(pin.receipt()),pin,reason,actor,correlation);
            authorize.run();
            return result;
        });
    }

    @Override public Optional<Remediation> changeRequest(TriagePin pin) {
        return transaction(false, () -> new OfferingRecords(inbox()).remediation(workflow(pin.receipt()),pin));
    }

    @Override public OfferingPage offeringPage(UUID registration, UUID generation, int offset) {
        return transaction(false, () -> new OfferingRecords(inbox()).page(workflow(registration),
                registration, generation, offset));
    }

    @Override public Qualification recordOfferings(UUID expected, UUID registration, String packetDigest,
            UUID base, String policy, String state, String evidence, OfferingBatch batch, Runnable authorize) {
        var write = new QualificationWrite(expected, registration, packetDigest, base, policy, state, evidence);
        String storedEvidence = write.encodeEvidence();
        return transaction(true, () -> {
            if (!sourceReceipt(registration).equals(registration)) throw new IllegalStateException("TERMINAL_REGISTRATION");
            var pending = readPending(registration);
            var technical = readTechnical(registration);
            if (pending.isEmpty() && technical.isEmpty()) throw new NoSuchElementException();
            if (pending.isPresent() && !pending.get().packet().digest().equals(technicalDigest(
                    Base64.getDecoder().decode(pending.get().packet().payloadBase64()))))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            if (technical.isPresent()) verifyTechnical(technical.get().registration());
            String retainedDigest = pending.map(p -> p.packet().digest())
                    .orElseGet(() -> technical.orElseThrow().registration().digest());
            if (!retainedDigest.equals(packetDigest)) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            requireNotRejected(registration);
            if (batch != null) {
                String providerId = pending.map(p -> RegistrationInbox.providerId(p.packet().issuer(), p.packet().provider()))
                        .orElseGet(() -> RegistrationInbox.providerId(technical.orElseThrow().registration().issuer(),
                                technical.orElseThrow().registration().provider()));
                if (!providerId.equals(batch.providerId())) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            }
            var prior = qualificationInTransaction(registration);
            if (write.replay(prior)) {
                if (batch != null) appendReviews(prior.get(), batch);
                authorize.run();
                return prior.get();
            }
            if (confirmationInTransaction(registration).isPresent())
                throw new IllegalStateException("TERMINAL_REGISTRATION");
            requireBase(base);
            var result = write.newRevision();
            retainQualification(result,storedEvidence);
            if (batch != null) appendReviews(result, batch);
            authorize.run();
            return result;
        });
    }

    // Child workflows reference the first immutable admission. A new receipt can reuse
    // the exact review, but cannot change its source, decision or publication.
    private void appendReviews(Qualification parent, OfferingBatch batch) {
        new OfferingRecords(inbox()).append(workflow(parent.registration()), parent, batch);
        for (var link : batch.members()) {
            UUID id = link.reviewId();
            if (id == null) continue;
            if (!"ACCEPTANCE".equals(link.outcome()) || !"OFFERING_RESULTS".equals(parent.state())
                    || !sourceReceipt(parent.registration()).equals(parent.registration()))
                throw new IllegalStateException("INVALID_QUALIFICATION");
            var row = workflow(id);
            if (row.hasProperty(field("reviewParent"))) {
                if (!link.offeringId().equals(value(row,"reviewOffering"))
                        || !link.revisionId().equals(value(row,"reviewRevision"))
                        || !link.assessmentId().equals(value(row,"reviewAssessment"))
                        || !link.selector().equals(value(row,"reviewSelector"))
                        || !storedQualification(id).orElseThrow().policy().equals(parent.policy()))
                    throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
                continue;
            }
            if (envelopeInTransaction(id).isPresent() || storedQualification(id).isPresent())
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            var write = new QualificationWrite(null,id,parent.packetDigest(),parent.base(),parent.policy(),
                    "PENDING_CONFIRMATION",batch.proposals().get(id));
            row.addProperty(field("reviewParent"),parent.registration().toString())
                    .addProperty(field("reviewOffering"),link.offeringId())
                    .addProperty(field("reviewRevision"),link.revisionId())
                    .addProperty(field("reviewAssessment"),link.assessmentId())
                    .addProperty(field("reviewSelector"),link.selector());
            retainQualification(write.newRevision(),write.encodeEvidence());
        }
    }

    private ApprovalPolicy currentApprovals() {
        var entry = inbox().getResource(INBOX + ":approvalPolicy").getProperty(field("revision"));
        return entry == null ? new ApprovalPolicy(new UUID(0,0),false,true)
                : JSON.fromJson(value(entry.getResource(),"record"),ApprovalPolicy.class);
    }

    @Override public ApprovalPolicy approvalPolicy() {
        return transaction(false,this::currentApprovals);
    }

    @Override public ApprovalPolicy configureApprovals(UUID expected, boolean enabled, UUID correlation, Runnable authorize) {
        return transaction(true, () -> {
            var before = currentApprovals();
            if (!before.revision().equals(expected)) throw new ConcurrentModificationException();
            if (before.automaticApprovals() == enabled) { authorize.run(); return before; }
            var next = new ApprovalPolicy(UUID.randomUUID(),enabled,true);
            var entry = inbox().getResource(INBOX + ":approvalPolicy:" + next.revision());
            entry.addProperty(field("record"),JSON.toJson(next))
                    .addProperty(field("previous"),expected.toString())
                    .addProperty(field("actor"),"local-administrator")
                    .addProperty(field("correlation"),correlation.toString())
                    .addProperty(field("time"),Instant.now().toString());
            inbox().getResource(INBOX + ":approvalPolicy").removeAll(field("revision")).addProperty(field("revision"),entry);
            authorize.run();
            return next;
        });
    }

    @Override public List<ApprovalTask> automaticTasks(int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException();
        return transaction(false, () -> {
            var policy = currentApprovals();
            var tasks = new ArrayList<ApprovalTask>();
            if (policy.automaticApprovals()) {
                var entries = inbox().listResourcesWithProperty(field("automaticQueue"),policy.revision().toString());
                try {
                    while (entries.hasNext() && tasks.size() < limit) {
                        var row = entries.next().getRequiredProperty(field("qualification")).getResource();
                        tasks.add(JSON.fromJson(value(row,"approvalTask"),ApprovalTask.class));
                    }
                } finally { entries.close(); }
            }
            return List.copyOf(tasks);
        });
    }

    @Override public void deferToHuman(ApprovalTask task) {
        transaction(true, () -> {
            var flow = workflow(task.registration());
            var row = flow.getRequiredProperty(field("qualification")).getResource();
            if (flow.hasProperty(field("automaticQueue"),task.revision().toString())
                    && task.equals(JSON.fromJson(value(row,"approvalTask"),ApprovalTask.class))) {
                flow.removeAll(field("automaticQueue"));
                row.addProperty(field("fallback"),"INDEPENDENT_REVIEW");
            }
            return null;
        });
    }

    private void retainQualification(Qualification result, String storedEvidence) {
        retainQualification(result,storedEvidence,null);
    }

    private void retainQualification(Qualification result, String storedEvidence, ApprovalRoute inherited) {
        var row = inbox().getResource(INBOX + ":qualification:" + result.id());
        row.addProperty(field("record"), JSON.toJson(new Qualification(result.id(),result.registration(),
                result.packetDigest(),result.base(),result.policy(),result.state(),storedEvidence,result.time())));
        var flow = workflow(result.registration());
        flow.removeAll(field("automaticQueue"));
        if ("PENDING_CONFIRMATION".equals(result.state())) {
            var policy = currentApprovals();
            boolean manual = false;
            if (result.evidence().contains("\"manual\"")) {
                var evidence = com.google.gson.JsonParser.parseString(result.evidence()).getAsJsonObject();
                if (evidence.has("identity"))
                    for (var item : evidence.getAsJsonObject("identity").getAsJsonArray("targets"))
                        if (item.getAsJsonObject().has("manual")) { manual = true; break; }
            }
            var route = inherited != null ? inherited : new ApprovalRoute(policy.revision(),policy.automaticApprovals() && !manual);
            row.addProperty(field("approvalRoute"),JSON.toJson(route));
            if (route.automatic() && route.revision().equals(policy.revision()) && policy.automaticApprovals()) {
                flow.addProperty(field("automaticQueue"),route.revision().toString());
                row.addProperty(field("approvalTask"),JSON.toJson(new ApprovalTask(result.registration(),result.id(),route.revision())));
            }
        }
        flow.removeAll(field("qualification")).addProperty(field("qualification"), row);
    }

    @Override public void validateCompiled(UUID registration, UUID expectedHead, Model assertions,
            Map<String,Model> definitions, Runnable authorize) {
        transaction(false, () -> {
            requireBase(expectedHead);
            readPending(registration).ifPresent(nativeEntry ->
                    checkAdmissionKind(nativeEntry.packet(), definitionScope(assertions)));
            readTechnical(registration).ifPresent(technical ->
                    checkGeneratedPublication(technical.registration(), assertions, definitions));
            checkRevisionKeys(assertions);
            var snapshot = load(expectedHead);
            var pins = requiredPins(snapshot, assertions);
            validateCandidate(assertions, union(snapshot.active(), pins));
            authorize.run();
            return null;
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true);
    }

    private Optional<Confirmation> confirmationInTransaction(UUID registration) {
        var link = workflow(registration).getProperty(field("confirmation"));
        return link == null ? Optional.empty() : Optional.of(JSON.fromJson(
                link.getResource().getRequiredProperty(field("record")).getString(), Confirmation.class));
    }

    private void requireCanonicalPins(Qualification qualification, Snapshot snapshot) {
        var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
        if (!evidence.has("identity")) throw new IllegalStateException("QUALIFICATION_STALE");
        for (var item : evidence.getAsJsonObject("identity").getAsJsonArray("targets")) {
            var target = item.getAsJsonObject();
            if (target.has("manual")) {
                var change = JSON.fromJson(target.get("manual"),Correction.class);
                var id = change.pin().offering();
                if (!change.equals(new OfferingRecords(inbox()).corrections(Set.of(id)).get(RegistryJournal.correctionKey(id,change.selector()))))
                    throw new IllegalStateException("QUALIFICATION_STALE");
            }
            String edition = target.get("edition").getAsString();
            if (!edition.startsWith("urn:karabakom:enterprise:vocabulary:v-")) continue;
            String iri = target.get("canonical").getAsString();
            var graph = dataset.getNamedModel(edition);
            if (!snapshot.active().contains(edition) || !graph.contains(graph.getResource(iri), null,
                    (org.apache.jena.rdf.model.RDFNode)null))
                throw new IllegalStateException("STALE_CANONICAL_REVISION");
            if (target.get("category").getAsString().equals("CAPABILITY")
                    && !graph.contains(graph.getResource(iri), org.apache.jena.vocabulary.RDF.type,
                            graph.getResource("https://karabakom.org/karabakom/ontology/capability/Capability")))
                throw new IllegalStateException("STALE_CANONICAL_REVISION");
        }
    }

    @Override public Optional<Confirmation> confirmation(UUID registration) {
        return transaction(false, () -> confirmationInTransaction(registration));
    }

    private Resource nativeOfferingIndex(String offering) {
        return inbox().getResource(INBOX + ":native-offering:"
                + UUID.nameUUIDFromBytes(offering.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private Resource publishedSourceIndex(String source) {
        return inbox().getResource(INBOX + ":published-source:"
                + UUID.nameUUIDFromBytes(source.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Override public void visitPublishedTechnicalRegistrations(Set<String> sources, long deadline,
            java.util.function.Consumer<UUID> visitor) {
        if (sources.size() > 256) throw new IllegalArgumentException("DISCOVERY_LIMIT");
        transaction(false, () -> {
            for (String source : sources.stream().sorted().toList()) {
                if (!configuration.importSources().containsKey(source)) continue;
                if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                var row = publishedSourceIndex(source);
                var identity = row.getProperty(field("sourceResource"));
                if (identity == null) {
                    var receipts = inbox().listResourcesWithProperty(field("received"));
                    try {
                        while (receipts.hasNext()) {
                            if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                            var iri = receipts.next().getURI();
                            String prefix = INBOX + ":technical:";
                            if (!iri.startsWith(prefix)) continue;
                            UUID id = UUID.fromString(iri.substring(prefix.length()));
                            if (readTechnical(id).filter(pending -> source.equals(pending.registration().resource())).isPresent()
                                    && activeTechnicalPublication(id)) visitor.accept(id);
                        }
                    } finally { receipts.close(); }
                    continue;
                }
                if (!source.equals(identity.getString())) throw new IllegalStateException("SOURCE_INDEX_CONFLICT");
                var links = row.listProperties(field("registration"));
                try {
                    while (links.hasNext()) {
                        if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                        UUID id = UUID.fromString(links.next().getString());
                        if (activeTechnicalPublication(id)) visitor.accept(id);
                    }
                } finally { links.close(); }
            }
            return null;
        },deadline);
    }

    @Override public <T> T readPublishedRegistration(long deadline,java.util.function.Supplier<T> work) {
        return transaction(false,work,deadline);
    }

    /** Run a Provider projection while retaining its admission through transaction cleanup. */
    public <T> T readPublishedRegistration(ProviderReadBudget budget,java.util.function.Supplier<T> work) {
        return transaction(false,work,budget);
    }

    /** A stable offering and one exact revision with active membership at the read boundary.
     * Provenance, supersession, dependencies and authorization are resolved separately. */
    public record ActiveOffering(String offeringIri, String revisionIri) {}

    /** Read active offering membership from exact stable offering IRIs when supplied.
     * An empty optional selects all stable offering identities. An empty set selects none.
     * Revision and source jurisdictions require separate expansion before this call. */
    public List<ActiveOffering> activeProviderOfferings(Optional<Set<String>> stableOfferings, ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            var membership = index().getResource(INTERNAL + head());
            var active = field("active");
            var triples = dataset.asDatasetGraph();
            var any = org.apache.jena.graph.Node.ANY;
            var type = org.apache.jena.vocabulary.RDF.type.asNode();
            var offeringType = providerNode("capability/CapabilityOffering");
            var versionOf = providerNode("core/isVersionOf");
            var versionType = providerNode("core/ResourceVersion");
            var offerings = new TreeSet<String>();
            if (stableOfferings.isEmpty()) {
                var candidates = triples.find(any, any, type, offeringType);
                try {
                    while (candidates.hasNext()) {
                        budget.examine();
                        var candidate = candidates.next();
                        if (!candidate.getGraph().isURI() || !candidate.getSubject().isURI()) continue;
                        budget.examine();
                        if (membership.hasProperty(active, candidate.getGraph().getURI()))
                            offerings.add(candidate.getSubject().getURI());
                    }
                } finally { org.apache.jena.atlas.iterator.Iter.close(candidates); }
            } else {
                for (String scope : stableOfferings.get()) {
                    budget.examine();
                    var subject = org.apache.jena.graph.NodeFactory.createURI(scope);
                    if (hasActiveProviderFact(membership, subject, type, offeringType, budget)) offerings.add(scope);
                }
            }
            var result = new LinkedHashSet<ActiveOffering>();
            for (String offering : offerings) {
                budget.examine();
                var versions = triples.find(any, any, versionOf, org.apache.jena.graph.NodeFactory.createURI(offering));
                try {
                    while (versions.hasNext()) {
                        budget.examine();
                        var version = versions.next();
                        if (!version.getGraph().isURI() || !version.getSubject().isURI()) continue;
                        budget.examine();
                        if (!membership.hasProperty(active, version.getGraph().getURI())) continue;
                        budget.examine();
                        if (triples.contains(version.getGraph(), version.getSubject(), type, versionType))
                            result.add(new ActiveOffering(offering,version.getSubject().getURI()));
                    }
                } finally { org.apache.jena.atlas.iterator.Iter.close(versions); }
            }
            budget.checkpoint();
            return List.copyOf(result);
        }, budget);
    }

    private static org.apache.jena.graph.Node providerNode(String name) {
        return org.apache.jena.graph.NodeFactory.createURI("https://karabakom.org/karabakom/ontology/" + name);
    }

    private boolean hasActiveProviderFact(Resource membership, org.apache.jena.graph.Node subject,
            org.apache.jena.graph.Node predicate, org.apache.jena.graph.Node object, ProviderReadBudget budget) {
        var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY, subject, predicate, object);
        try {
            while (matches.hasNext()) {
                budget.examine();
                var found = matches.next();
                if (!found.getGraph().isURI()) continue;
                budget.examine();
                if (membership.hasProperty(field("active"),found.getGraph().getURI())) return true;
            }
            return false;
        } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
    }

    /** Read committed publication and withdrawal events for one known receipt. The
     * result is newest first. Callers must still prove the effect from its exact
     * membership delta and authorize the receipt and affected resources. */
    public List<Decision> providerPublicationEvents(UUID registration, ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            var publication = decision(registration).filter(event -> "PUBLISHED".equals(event.state())
                    && event.snapshot() != null);
            if (publication.isEmpty()) return List.of();
            var published = publication.get();
            var introductions = published.snapshot().equals(published.base()) || "REUSED_CONFIRMATION".equals(published.actor())
                    ? List.<Decision>of() : List.of(published);
            var row = event(published.id());
            while (true) {
                var successors = inbox().listResourcesWithProperty(field("previous"), row);
                try {
                    if (!successors.hasNext()) return introductions;
                    budget.examine();
                    row = successors.next();
                    if (successors.hasNext()) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                } finally { successors.close(); }
                budget.examine();
                var event = JSON.fromJson(value(row, "decision"), Decision.class);
                if (!registration.equals(event.registration()))
                    throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                if ("WITHDRAWN".equals(event.state()) || "SUPERSEDED".equals(event.state()))
                    return introductions.isEmpty() ? List.of(event) : List.of(event,published);
            }
        }, budget);
    }

    /** One bounded compatibility batch. Completed stores return without scanning the journal.
     * The journal rows and bookmark commit together. Run outside Providers request dispatch. */
    public boolean backfillJournalEffects(int maximumDecisions) {
        if (maximumDecisions < 1 || maximumDecisions > 256)
            throw new IllegalArgumentException("Invalid journal effect batch size");
        var budget = new ProviderReadBudget(1_000_000,Duration.ofSeconds(15));
        try {
        boolean complete = transaction(true, () -> {
            var checkpoint = inbox().getResource(EFFECT_BACKFILL);
            if (checkpoint.hasProperty(field("effectComplete")))
                return backfillEffectSubjects(maximumDecisions,budget);
            var generation = JournalDecisionRange.generation(dataset);
            String bookmark = checkpoint.hasLiteral(field("effectGeneration"),generation)
                    && checkpoint.hasProperty(field("effectBookmark")) ? value(checkpoint,"effectBookmark") : null;
            var batch = JournalDecisionRange.batch(dataset,inbox().getResource(INBOX).asNode(),
                    field("decision").asNode(),bookmark,maximumDecisions);
            for (var item : batch.rows()) {
                budget.examine();
                if (!item.subject().isURI() || !item.decision().isLiteral())
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var stored = JSON.fromJson(item.decision().getLiteralLexicalForm(),Decision.class);
                var row = event(stored.id());
                if (!item.subject().equals(row.asNode()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                if (isJournalEffect(stored) && !row.hasProperty(field("effectSnapshot")))
                    recordEffectReferences(stored,row,budget,true);
            }
            checkpoint.removeAll(field("effectGeneration")).removeAll(field("effectBookmark"));
            if (batch.complete()) checkpoint.addLiteral(field("effectComplete"),true);
            else checkpoint.addLiteral(field("effectGeneration"),generation)
                    .addLiteral(field("effectBookmark"),batch.bookmark());
            budget.checkpoint();
            return batch.complete() && backfillEffectSubjects(maximumDecisions,budget);
        },budget.deadline());
        if (complete) effectSubjectsVerified = true;
        return complete;
        } catch (RuntimeException | Error failure) {
            effectSubjectsBookmark = null;
            effectSubjectsGeneration = null;
            throw failure;
        }
    }

    private boolean backfillEffectSubjects(int maximumDecisions,ProviderReadBudget budget) {
        var checkpoint = inbox().getResource(EFFECT_WITNESS_BACKFILL);
        if (effectSubjectsVerified) return true;
        var historyOrderCheckpoint = inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL);
        if (historyOrderCheckpoint.hasLiteral(field("effectComplete"),true)
                && !historyOrderCheckpoint.hasLiteral(field("historyOrderVersion"),"2")) {
            // Version 1 linked old events first. Rebuild only this derived index from
            // immutable decisions, in bounded cleanup batches before serving reads.
            var stale = new ArrayList<Resource>();
            var rows = inbox().listResourcesWithProperty(field("historyOrderProvider"));
            try {
                while (rows.hasNext() && stale.size()<maximumDecisions) {
                    budget.examine();
                    stale.add(rows.next());
                }
            } finally { rows.close(); }
            for (var row : stale) {
                budget.examine();
                row.removeProperties();
            }
            if (!stale.isEmpty()) return false;
            historyOrderCheckpoint.removeAll(field("effectComplete"))
                    .addLiteral(field("historyOrderVersion"),"2");
            effectSubjectsBookmark = null;
            expectedHistoryOrder.clear();
        }
        // A stopped cold backfill has no trusted section marker. Rebuild its
        // derived links from immutable effects; a completed chain is verified
        // instead and is never silently repaired.
        if (effectSubjectsBookmark == null && !inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL)
                .hasLiteral(field("effectComplete"),true)) {
            var stale = new ArrayList<Resource>();
            var rows = inbox().listResourcesWithProperty(field("sectionOrderScope"));
            try {
                while (rows.hasNext() && stale.size()<Math.min(4096,maximumDecisions*64)) {
                    budget.examine();
                    stale.add(rows.next());
                }
            } finally { rows.close(); }
            for (var row : stale) {
                budget.examine();
                row.removeProperties();
            }
            if (!stale.isEmpty()) return false;
            expectedSectionOrder.clear();
        }
        var generation = JournalDecisionRange.generation(dataset);
        if (!generation.equals(effectSubjectsGeneration)) {
            effectSubjectsGeneration = generation;
            effectSubjectsBookmark = null;
            expectedProviderOrder.clear();
            expectedHistoryOrder.clear();
            expectedSectionOrder.clear();
        }
        var batch = JournalDecisionRange.batch(dataset,inbox().getResource(INBOX).asNode(),
                field("decision").asNode(),effectSubjectsBookmark,maximumDecisions);
        var pendingOrder = new TreeMap<String,NavigableMap<OfferingOrderKey,String>>();
        var pendingHistory = new TreeMap<String,NavigableMap<HistoryOrderKey,UUID>>();
        for (var item : batch.rows()) {
            budget.examine();
            if (!item.subject().isURI() || !item.decision().isLiteral())
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var stored = JSON.fromJson(item.decision().getLiteralLexicalForm(),Decision.class);
            var row = event(stored.id());
            if (!item.subject().equals(row.asNode()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            if (isJournalEffect(stored) && row.hasProperty(field("effectSnapshot"))) {
                if (checkpoint.hasLiteral(field("effectComplete"),true)
                        && (!row.hasProperty(field("effectSubjectDigest"))
                                || !row.hasProperty(field("effectProvider"))))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                indexEffectWitness(row,stored,budget,true);
                collectOrderCandidates(row,budget,true,pendingOrder);
                collectHistoryOrderCandidate(row,stored,budget,true,pendingHistory);
                indexSectionCandidates(row,stored,budget,true);
            }
        }
        for (var entry : pendingOrder.entrySet())
            insertOrderCandidates(entry.getKey(),entry.getValue().keySet(),budget);
        for (var entry : pendingHistory.entrySet())
            insertHistoryOrderCandidates(entry.getKey(),entry.getValue().keySet(),budget);
        // The bookmark is deliberately request-independent but process-local: every cold open
        // repeats authoritative verification, including after a copied or restored database.
        effectSubjectsBookmark = batch.bookmark();
        if (batch.complete()) {
            verifyProviderOrder(budget);
            verifyProviderHistoryOrder(budget);
            verifySectionOrder(budget);
            if (!inbox().getResource(EFFECT_ORDER_BACKFILL).hasLiteral(field("effectComplete"),true))
                inbox().getResource(EFFECT_ORDER_BACKFILL).addLiteral(field("effectComplete"),true);
            if (!inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL).hasLiteral(field("effectComplete"),true))
                inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL).addLiteral(field("effectComplete"),true);
            if (!inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL).hasLiteral(field("effectComplete"),true))
                inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL).addLiteral(field("effectComplete"),true);
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V1).removeProperties();
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V2).removeProperties();
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V3).removeProperties();
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V4).removeProperties();
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V5).removeProperties();
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V6).removeProperties();
            inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL_V7).removeProperties();
            if (!inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL).hasLiteral(field("historyOrderVersion"),"2"))
                inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL).addLiteral(field("historyOrderVersion"),"2");
            if (!inbox().getResource(EFFECT_NAME_BACKFILL).hasLiteral(field("effectComplete"),true))
                inbox().getResource(EFFECT_NAME_BACKFILL).addLiteral(field("effectComplete"),true);
            checkpoint.removeAll(field("effectGeneration")).removeAll(field("effectBookmark"));
            if (!checkpoint.hasLiteral(field("effectComplete"),true))
                checkpoint.addLiteral(field("effectComplete"),true);
        }
        budget.checkpoint();
        return batch.complete();
    }

    /** Find immutable committed effects associated with this exact revision, in event order.
     * A pending backfill makes even an empty lookup unavailable. */
    public List<Decision> journalEffectsForRevision(String revision, ProviderReadBudget budget) {
        return journalEffects("effectRevision",revision,budget);
    }

    /** Find immutable committed effects associated with this exact graph identity. */
    public List<Decision> journalEffectsForGraph(String graph, ProviderReadBudget budget) {
        return journalEffects("effectGraph",graph,budget);
    }

    /** Sector context from the verified installation that owns this store. */
    public List<Installation.Sector> installedSectors() { return configuration.ontology().installedSectors(); }

    /** Exact ontology declarations and graph identities eligible as sector witnesses. */
    public Map<Installation.Sector,Map<String,String>> sectorOntologyRoots() {
        return configuration.ontology().sectorOntologyRoots();
    }

    @Override public OntologyDocumentIndex ontologyDocuments() {
        return configuration.ontology().engine().sparql().documents();
    }

    /** Composition at the selected snapshot, without materializing its membership. */
    public String providerComposition(UUID snapshot, ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            var row = index().getResource(INTERNAL + snapshot);
            if (!row.hasProperty(field("created"))) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            if (root().hasProperty(field("previousComposition")) && !row.hasProperty(field("composition")))
                return value(root(),"previousComposition");
            return metadata().composition();
        },budget);
    }

    /** Confirm exact active graph membership without loading unrelated definitions. */
    public boolean providerGraphActive(UUID snapshot,String graph,ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            return index().getResource(INTERNAL + snapshot).hasProperty(field("active"),graph);
        },budget);
    }

    /** Read vocabulary membership under the same Providers allowance. */
    public Set<String> providerVocabularyGraphs(UUID snapshot,ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            var cached = verifiedVocabulary.get(snapshot);
            if (cached == null) cached = effectMembership(snapshot,budget).stream()
                    .filter(graph -> graph.startsWith(GRAPH+"vocabulary:v-"))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            for (String ignored : cached) budget.examine();
            return cached;
        },budget);
    }

    /** Exact affected revision scope of one known indexed event. */
    public Set<String> journalEffectRevisions(UUID event,ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            var result = new TreeSet<String>();
            var rows = event(event).listProperties(field("effectRevision"));
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    result.add(rows.next().getResource().getURI());
                }
            } finally { rows.close(); }
            return Collections.unmodifiableSet(result);
        },budget);
    }

    /** Exact immutable named graphs changed by this publication event. */
    public Set<String> journalEffectGraphs(UUID event,ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            var result = new TreeSet<String>();
            var rows = event(event).listProperties(field("effectGraph"));
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    result.add(rows.next().getResource().getURI());
                }
            } finally { rows.close(); }
            return Collections.unmodifiableSet(result);
        },budget);
    }

    /** Subjects of affected immutable graphs, including unversioned assertions
     * that must be authorized before exposing a joint history event. */
    public Set<String> journalEffectSubjects(UUID event,ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
        if (!effectSubjectsVerified || !inbox().getResource(EFFECT_WITNESS_BACKFILL).hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var row = event(event);
            if (!row.hasProperty(field("effectSnapshot")) || !row.hasProperty(field("effectSubjectDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var subjects = new TreeSet<String>();
            var indexed = row.listProperties(field("effectSubject"));
            try {
                while (indexed.hasNext()) {
                    budget.examine();
                    var subject = indexed.next().getObject();
                    if (!subject.isURIResource() || !subjects.add(subject.asResource().getURI()))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                }
            } finally { indexed.close(); }
            for (String ignored : subjects) budget.examine();
            if (!subjectDigest(subjects).equals(value(row,"effectSubjectDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return Collections.unmodifiableSet(subjects);
        },budget);
    }

    /** Exact generated/publication subject membership for one confirmed publication.
     * The caller still validates the original qualification and evaluates its own grants. */
    public record PublicationEdge(String subject,String value) {}
    public record PublicationPins(List<PublicationEdge> operations,List<PublicationEdge> offerings,
            List<PublicationEdge> identifiers) {}
    public record CompiledPublication(Set<String> subjects,PublicationPins pins) {}

    /** Probe the cold-verified compiled-subject witness for one exact event.
     * A positive candidate still requires Registry authorization and publication proof. */
    public boolean journalCompiledContainsEvent(UUID eventId,String subject,ProviderReadBudget budget) {
        return transaction(false,() -> {
            budget.examine();
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_WITNESS_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var row = event(eventId);
            readJournalEffect(row,budget);
            if (!row.hasProperty(field("effectCompiledDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var resource = inbox().getResource(subject);
            budget.examine();
            return row.hasProperty(field("effectCompiledOnly"),resource)
                    || row.hasProperty(field("effectSubject"),resource)
                    && !row.hasProperty(field("effectGraphOnly"),resource);
        },budget);
    }

    /** Read only verified operation and binding pins for selected name retrieval.
     * The immutable qualification remains the source of semantic truth. */
    public Optional<PublicationPins> journalPublicationPins(UUID registration,ProviderReadBudget budget) {
        return transaction(false,() -> {
            budget.examine();
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_WITNESS_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var publication = decision(registration).filter(effect -> "PUBLISHED".equals(effect.state())
                    && effect.snapshot() != null && !effect.snapshot().equals(effect.base()));
            if (publication.isEmpty()) return Optional.empty();
            var row = event(publication.get().id());
            readJournalEffect(row,budget);
            if (!row.hasProperty(field("effectPublicationPins"))) return Optional.empty();
            String pins = value(row,"effectPublicationPins");
            for (int i=0;i<pins.length();i+=32) budget.examine();
            if (!sha256Bytes(pins.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .equals(value(row,"effectPublicationPinsDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            PublicationPins selected = JSON.fromJson(pins,PublicationPins.class);
            if (selected == null || selected.operations() == null || selected.offerings() == null
                    || selected.identifiers() == null)
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return Optional.of(selected);
        },budget);
    }

    /** Selected technical display name from the verified, reconstructible effect witness. */
    public Optional<String> journalEffectDisplayName(UUID registration,String revision,ProviderReadBudget budget) {
        return transaction(false,() -> {
            budget.examine();
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_NAME_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var publication = decision(registration).filter(effect -> "PUBLISHED".equals(effect.state())
                    && effect.snapshot() != null && !effect.snapshot().equals(effect.base()));
            if (publication.isEmpty()) return Optional.empty();
            var row = event(publication.get().id());
            readJournalEffect(row,budget);
            if (!row.hasProperty(field("effectOfferingRevision"),inbox().getResource(revision)))
                return Optional.empty();
            var candidate = orderCandidate(revision);
            if (!revision.equals(value(candidate,"orderRevision")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            if (!candidate.hasProperty(field("effectTechnicalName"))) return Optional.empty();
            String name = value(candidate,"effectTechnicalName");
            for (int i=0;i<name.length();i+=32) budget.examine();
            if (!sha256Bytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .equals(value(candidate,"effectTechnicalNameDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return Optional.of(name);
        },budget);
    }

    /** One exact qualified capability target from the cold-verified effect witness. */
    public record QualifiedCapabilityTarget(String canonical,String edition) {}

    public Optional<QualifiedCapabilityTarget> journalEffectTarget(UUID registration,String revision,
            ProviderReadBudget budget) {
        return transaction(false,() -> {
            budget.examine();
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_NAME_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var publication = decision(registration).filter(effect -> "PUBLISHED".equals(effect.state())
                    && effect.snapshot() != null && !effect.snapshot().equals(effect.base()));
            if (publication.isEmpty()) return Optional.empty();
            var row = event(publication.get().id());
            readJournalEffect(row,budget);
            if (!row.hasProperty(field("effectOfferingRevision"),inbox().getResource(revision)))
                return Optional.empty();
            var candidate = orderCandidate(revision);
            if (!revision.equals(value(candidate,"orderRevision")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            if (!candidate.hasProperty(field("effectCapabilityTarget"))) return Optional.empty();
            String canonical = value(candidate,"effectCapabilityTarget");
            String edition = value(candidate,"effectCapabilityEdition");
            String joined = canonical.length()+":"+canonical+edition.length()+":"+edition;
            if (!sha256Bytes(joined.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .equals(value(candidate,"effectCapabilityTargetDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return Optional.of(new QualifiedCapabilityTarget(canonical,edition));
        },budget);
    }

    public Optional<CompiledPublication> journalCompiledPublication(UUID registration,ProviderReadBudget budget) {
        return transaction(false, () -> {
            budget.examine();
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_WITNESS_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var publication = decision(registration).filter(effect -> "PUBLISHED".equals(effect.state())
                    && effect.snapshot() != null && !effect.snapshot().equals(effect.base()));
            if (publication.isEmpty()) return Optional.empty();
            var row = event(publication.get().id());
            if (!row.hasProperty(field("effectCompiledDigest"))) return Optional.empty();
            readJournalEffect(row,budget);
            var graph = indexedSubjects(row,"effectSubject",budget);
            for (String ignored : graph) budget.examine();
            if (!subjectDigest(graph).equals(value(row,"effectSubjectDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var graphOnly = indexedSubjects(row,"effectGraphOnly",budget);
            var extra = indexedSubjects(row,"effectCompiledOnly",budget);
            if (!graph.containsAll(graphOnly) || !Collections.disjoint(graph,extra))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var compiled = new TreeSet<>(graph);
            compiled.removeAll(graphOnly);
            compiled.addAll(extra);
            for (String ignored : compiled) budget.examine();
            if (!subjectDigest(compiled).equals(value(row,"effectCompiledDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            budget.examine();
            String pins = value(row,"effectPublicationPins");
            if (!sha256Bytes(pins.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .equals(value(row,"effectPublicationPinsDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            PublicationPins indexed = JSON.fromJson(pins,PublicationPins.class);
            if (indexed == null || indexed.operations() == null || indexed.offerings() == null
                    || indexed.identifiers() == null)
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return Optional.of(new CompiledPublication(Collections.unmodifiableSet(compiled),indexed));
        },budget);
    }

    /** Order effects by the committed snapshot lineage. Wall-clock time is
     * presentation evidence and cannot decide which effect is current. */
    public Map<UUID,Integer> orderJournalEffects(UUID head,Set<UUID> snapshots,ProviderReadBudget budget) {
        if (snapshots.isEmpty()) return Map.of();
        return transaction(false, () -> {
            var outstanding = new HashSet<>(snapshots);
            var ordered = new HashMap<UUID,Integer>();
            UUID next = head;
            while (!outstanding.isEmpty()) {
                budget.examine();
                if (outstanding.remove(next)) ordered.put(next,ordered.size());
                if (outstanding.isEmpty()) break;
                var parent = index().getResource(INTERNAL + next).getProperty(field("parent"));
                if (parent == null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                next = UUID.fromString(parent.getString());
            }
            return Map.copyOf(ordered);
        },budget);
    }

    /** Enumerate exact offering revisions linked to committed effects. Pending and
     * failed workflow records do not enter this indexed scan. A selector may restrict
     * it to an already authorized page's exact revision anchors. */
    public Map<String,List<Decision>> journalOfferingEffects(Optional<Set<String>> exactRevisions,
            ProviderReadBudget budget) {
        return transaction(false, () -> {
            requireJournalEffects(budget);
            var result = new TreeMap<String,List<Decision>>();
            var decoded = new HashMap<Resource,Decision>();
            var property = field("effectOfferingRevision");
            if (exactRevisions.isPresent()) {
                for (String revision : exactRevisions.get()) {
                    budget.examine();
                    var rows = inbox().listResourcesWithProperty(property,inbox().getResource(revision));
                    try {
                        while (rows.hasNext()) {
                            budget.examine();
                            var row = rows.next();
                            result.computeIfAbsent(revision,ignored -> new ArrayList<>())
                                    .add(decoded.computeIfAbsent(row,key -> readJournalEffect(key,budget)));
                        }
                    } finally { rows.close(); }
                }
            } else {
                var rows = inbox().listStatements(null,property,(RDFNode)null);
                try {
                    while (rows.hasNext()) {
                        budget.examine();
                        var pair = rows.next();
                        result.computeIfAbsent(pair.getResource().getURI(),ignored -> new ArrayList<>())
                                .add(decoded.computeIfAbsent(pair.getSubject(),key -> readJournalEffect(key,budget)));
                    }
                } finally { rows.close(); }
            }
            result.replaceAll((revision,events) -> List.copyOf(events));
            budget.checkpoint();
            return Collections.unmodifiableMap(result);
        },budget);
    }

    /** Candidate lookup on the verified derived effect row. The original receipt and
     * owner policy remain authoritative when Registry admits each revision. */
    public Map<String,List<Decision>> journalOfferingEffectsForProvider(String provider,ProviderReadBudget budget) {
        return transaction(false, () -> {
            requireJournalEffects(budget);
            budget.examine();
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_WITNESS_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var result = new TreeMap<String,List<Decision>>();
            var rows = inbox().listResourcesWithProperty(field("effectProvider"),provider);
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var row = rows.next();
                    var effect = readJournalEffect(row,budget);
                    budget.examine();
                    if (!provider.equals(envelopeInTransaction(effect.registration()).orElseThrow(
                            () -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    var revisions = row.listProperties(field("effectOfferingRevision"));
                    try {
                        while (revisions.hasNext()) {
                            budget.examine();
                            var revision = revisions.next().getObject();
                            if (!revision.isURIResource())
                                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                            result.computeIfAbsent(revision.asResource().getURI(),ignored -> new ArrayList<>())
                                    .add(effect);
                        }
                    } finally { revisions.close(); }
                }
            } finally { rows.close(); }
            result.replaceAll((revision,events) -> List.copyOf(events));
            budget.checkpoint();
            return Collections.unmodifiableMap(result);
        },budget);
    }

    /** A derived logical candidate chain. Its links select exact revisions only;
     * effect evidence, current membership and caller grants remain authoritative. */
    public record OrderedOfferingCandidate(String offeringIri,String revisionIri,List<Decision> effects) {}
    public record SectionCandidate(String position,String kind,String offeringRevision,
            String contractIri,String contractRevision,String bindingRevision,String evidenceId,
            String category,String selector,String target,String edition) {}

    /** Exact selected position. Its local links are checked before Registry
     * re-admits the immutable evidence and caller grants. */
    public SectionCandidate journalSectionCandidateAt(String provider,String revision,String kind,
            String position,ProviderReadBudget budget) {
        if (provider==null || revision==null || !Set.of("CONTRACT","MAPPING").contains(kind)
                || position==null || !position.startsWith(INBOX+":section-order-candidate:")
                || position.length()!= (INBOX+":section-order-candidate:").length()+64)
            throw new IllegalArgumentException("Invalid section position");
        return transaction(false,() -> {
            requireJournalEffects(budget);
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var scope=new SectionScope(provider,revision,kind);
            var row=inbox().getResource(position);
            if (!row.hasProperty(field("sectionOrderKey"))) throw new NoSuchElementException();
            var key=sectionKey(row,budget);
            if (!kind.equals(key.kind()) || !revision.equals(key.offeringRevision())
                    || !JSON.toJson(scope).equals(value(row,"sectionOrderScope"))
                    || !row.equals(sectionCandidate(key)))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var head=sectionHead(scope);
            Resource prior=null;
            for (String link : List.of("sectionOrderHead","sectionOrderNext")) {
                var incoming=inbox().listResourcesWithProperty(field(link),row);
                try { while (incoming.hasNext()) {
                    budget.examine();
                    var source=incoming.next();
                    if (prior!=null || link.equals("sectionOrderHead") && !source.equals(head)
                            || link.equals("sectionOrderNext") && (source.equals(head)
                                    || !JSON.toJson(scope).equals(value(source,"sectionOrderScope"))
                                    || sectionKey(source,budget).compareTo(key)>=0))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    prior=source;
                } } finally { incoming.close(); }
            }
            if (prior==null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var next=orderLink(row,"sectionOrderNext",budget);
            if (next==null) {
                if (!row.equals(orderLink(head,"sectionOrderTail",budget)))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            } else if (!JSON.toJson(scope).equals(value(next,"sectionOrderScope"))
                    || key.compareTo(sectionKey(next,budget))>=0)
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return new SectionCandidate(position,kind,revision,key.contractIri(),key.contractRevision(),
                    key.bindingRevision(),key.evidenceId(),key.category(),key.selector(),
                    key.target(),key.edition());
        },budget);
    }

    /** Bounded derived positions for one selected offering section. Registry must admit
     * each position against current publication, exact immutable evidence and grants. */
    public List<SectionCandidate> journalSectionCandidates(String provider,String revision,String kind,
            String after,int maximum,ProviderReadBudget budget) {
        if (provider == null || provider.isBlank() || revision == null || revision.isBlank()
                || !Set.of("CONTRACT","MAPPING").contains(kind) || maximum < 1 || maximum > 64)
            throw new IllegalArgumentException("Invalid section candidate page");
        return transaction(false,() -> {
            requireJournalEffects(budget);
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var scope = new SectionScope(provider,revision,kind);
            var head = sectionHead(scope);
            Resource prior = after == null ? head : inbox().getResource(after);
            if (after != null && (!prior.hasProperty(field("sectionOrderKey"))
                    || !JSON.toJson(scope).equals(value(prior,"sectionOrderScope"))
                    || !prior.equals(sectionCandidate(sectionKey(prior,budget)))))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            Resource next = orderLink(prior,after == null ? "sectionOrderHead" : "sectionOrderNext",budget);
            SectionOrderKey previous = after == null ? null : sectionKey(prior,budget);
            var result = new ArrayList<SectionCandidate>();
            while (next != null && result.size() < maximum) {
                budget.examine();
                requireUniqueOrderPredecessor(next,prior,head,"sectionOrderNext",budget);
                var key = sectionKey(next,budget);
                if (!scope.kind().equals(key.kind()) || !scope.offeringRevision().equals(key.offeringRevision())
                        || !JSON.toJson(scope).equals(value(next,"sectionOrderScope"))
                        || !next.equals(sectionCandidate(key))
                        || previous != null && previous.compareTo(key) >= 0)
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                result.add(new SectionCandidate(next.getURI(),key.kind(),key.offeringRevision(),
                        key.contractIri(),key.contractRevision(),key.bindingRevision(),key.evidenceId(),
                        key.category(),key.selector(),key.target(),key.edition()));
                prior = next;
                previous = key;
                next = orderLink(next,"sectionOrderNext",budget);
            }
            if (next == null && !Objects.equals(prior.equals(head) ? null : prior,
                    orderLink(head,"sectionOrderTail",budget)))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return List.copyOf(result);
        },budget);
    }

    /** Read a bounded logical candidate batch without materializing the provider collection. */
    public List<OrderedOfferingCandidate> journalProviderOrderedCandidates(String provider,String afterRevision,
            int maximum,ProviderReadBudget budget) {
        if (provider == null || provider.isBlank() || maximum < 1 || maximum > 64)
            throw new IllegalArgumentException("Invalid provider candidate page");
        return transaction(false,() -> {
            requireJournalEffects(budget);
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_ORDER_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var head = providerOrderHead(provider);
            Resource next;
            if (afterRevision == null) {
                next = orderLink(head,"orderHead",budget);
            } else {
                var prior = orderCandidate(afterRevision);
                if (!provider.equals(value(prior,"orderProvider"))
                        || !afterRevision.equals(value(prior,"orderRevision")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                next = orderLink(prior,"orderNext",budget);
            }
            var result = new ArrayList<OrderedOfferingCandidate>();
            OfferingOrderKey previous = afterRevision == null ? null
                    : orderKey(orderCandidate(afterRevision),budget);
            Resource prior = afterRevision == null ? head : orderCandidate(afterRevision);
            while (next != null && result.size() < maximum) {
                budget.examine();
                requireUniqueOrderPredecessor(next,prior,head,"orderNext",budget);
                if (!provider.equals(value(next,"orderProvider")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var key = orderKey(next,budget);
                if (previous != null && previous.compareTo(key) >= 0)
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var rows = inbox().listResourcesWithProperty(field("effectOfferingRevision"),
                        inbox().getResource(key.revision()));
                var effects = new ArrayList<Decision>();
                try {
                    while (rows.hasNext()) {
                        budget.examine();
                        var effect = readJournalEffect(rows.next(),budget);
                        if (!provider.equals(envelopeInTransaction(effect.registration()).orElseThrow(
                                () -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        effects.add(effect);
                    }
                } finally { rows.close(); }
                if (effects.isEmpty()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                result.add(new OrderedOfferingCandidate(key.offering(),key.revision(),List.copyOf(effects)));
                previous = key;
                prior = next;
                next = orderLink(next,"orderNext",budget);
            }
            if (next == null) {
                Resource terminal = result.isEmpty()
                        ? afterRevision == null ? null : orderCandidate(afterRevision)
                        : orderCandidate(result.getLast().revisionIri());
                Resource tail = orderLink(head,"orderTail",budget);
                if (terminal == null ? tail != null || head.hasProperty(field("orderProvider"))
                        : !terminal.equals(tail))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
            return List.copyOf(result);
        },budget);
    }

    private Resource providerOrderHead(String provider) {
        return inbox().getResource(INBOX+":provider-order:"
                +sha256Bytes(provider.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private Resource orderCandidate(String revision) {
        return inbox().getResource(INBOX+":offering-order:"
                +sha256Bytes(revision.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private Resource orderLink(Resource row,String predicate,ProviderReadBudget budget) {
        var links = row.listProperties(field(predicate));
        try {
            budget.examine();
            if (!links.hasNext()) return null;
            var link = links.next().getObject();
            if (!link.isURIResource() || links.hasNext())
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return link.asResource();
        } finally { links.close(); }
    }

    private void requireUniqueOrderPredecessor(Resource candidate,Resource prior,Resource head,
            String predicate,ProviderReadBudget budget) {
        int seen = 0;
        var incoming = inbox().listResourcesWithProperty(field(predicate),candidate);
        try {
            while (incoming.hasNext()) {
                budget.examine();
                if (prior.equals(head) || !prior.equals(incoming.next()) || ++seen != 1)
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { incoming.close(); }
        if (!prior.equals(head) && seen != 1)
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
    }

    private OfferingOrderKey orderKey(Resource row,ProviderReadBudget budget) {
        budget.examine();
        return new OfferingOrderKey(value(row,"orderOffering"),value(row,"orderRevision"));
    }

    private String offeringForRevision(Resource effect,String revision,ProviderReadBudget budget) {
        return effectRelationship(effect,revision,"core/isVersionOf",budget);
    }

    private String effectRelationship(Resource effect,String revision,String predicate,ProviderReadBudget budget) {
        var source = effect;
        if (!source.hasProperty(field("effectGraph"))) {
            var decision = JSON.fromJson(value(effect,"decision"),Decision.class);
            if (!"SUPERSEDED".equals(decision.state()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            source = event(UUID.fromString(decision.plan()));
        }
        String offering = null;
        var graphs = source.listProperties(field("effectGraph"));
        try {
            while (graphs.hasNext()) {
                budget.examine();
                var graph = graphs.next().getObject();
                if (!graph.isURIResource()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var rows = dataset.getNamedModel(graph.asResource().getURI()).getGraph().find(
                        org.apache.jena.graph.NodeFactory.createURI(revision),
                        providerNode(predicate),org.apache.jena.graph.Node.ANY);
                try {
                    while (rows.hasNext()) {
                        budget.examine();
                        var value = rows.next().getObject();
                        if (!value.isURI() || offering != null && !offering.equals(value.getURI()))
                            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        offering = value.getURI();
                    }
                } finally { rows.close(); }
            }
        } finally { graphs.close(); }
        if (offering == null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        return offering;
    }

    private void indexOrderCandidates(Resource effect,ProviderReadBudget budget,boolean retained) {
        var pending = new TreeMap<String,NavigableMap<OfferingOrderKey,String>>();
        collectOrderCandidates(effect,budget,retained,pending);
        for (var entry : pending.entrySet())
            insertOrderCandidates(entry.getKey(),entry.getValue().keySet(),budget);
    }

    private void collectOrderCandidates(Resource effect,ProviderReadBudget budget,boolean retained,
            Map<String,NavigableMap<OfferingOrderKey,String>> pending) {
        String provider = value(effect,"effectProvider");
        var revisions = effect.listProperties(field("effectOfferingRevision"));
        try {
            while (revisions.hasNext()) {
                budget.examine();
                var object = revisions.next().getObject();
                if (!object.isURIResource()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                String revision = object.asResource().getURI();
                var key = new OfferingOrderKey(offeringForRevision(effect,revision,budget),revision);
                if (retained) {
                    var expected = expectedProviderOrder.computeIfAbsent(provider,ignored -> new TreeMap<>());
                    String previous = expected.putIfAbsent(key,revision);
                    if (previous != null && !previous.equals(revision))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                }
                if (!retained || !inbox().getResource(EFFECT_ORDER_BACKFILL)
                        .hasLiteral(field("effectComplete"),true))
                    pending.computeIfAbsent(provider,ignored -> new TreeMap<>()).put(key,revision);
            }
        } finally { revisions.close(); }
    }

    private void insertOrderCandidates(String provider,Collection<OfferingOrderKey> keys,
            ProviderReadBudget budget) {
        var head = providerOrderHead(provider);
        if (head.hasProperty(field("orderProvider")) && !provider.equals(value(head,"orderProvider")))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        head.addLiteral(field("orderProvider"),provider);
        Resource prior = head;
        Resource next = orderLink(prior,"orderHead",budget);
        for (var key : keys) {
            budget.examine();
            while (next != null && orderKey(next,budget).compareTo(key) < 0) {
                prior = next;
                next = orderLink(prior,"orderNext",budget);
            }
            var candidate = orderCandidate(key.revision());
            if (next != null && orderKey(next,budget).equals(key)) {
                if (!next.equals(candidate) || !provider.equals(value(candidate,"orderProvider"))
                        || !key.equals(orderKey(candidate,budget)))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                prior = next;
                next = orderLink(prior,"orderNext",budget);
                continue;
            }
            if (candidate.hasProperty(field("orderRevision")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            candidate.addLiteral(field("orderProvider"),provider)
                    .addLiteral(field("orderOffering"),key.offering())
                    .addLiteral(field("orderRevision"),key.revision());
            if (next != null) candidate.addProperty(field("orderNext"),next);
            String link = prior.equals(head) ? "orderHead" : "orderNext";
            prior.removeAll(field(link)).addProperty(field(link),candidate);
            if (next == null) head.removeAll(field("orderTail")).addProperty(field("orderTail"),candidate);
            prior = candidate;
        }
    }

    private void verifyProviderOrder(ProviderReadBudget budget) {
        var seenRevisions = new HashSet<String>();
        for (var entry : expectedProviderOrder.entrySet()) {
            var actual = new TreeMap<OfferingOrderKey,String>();
            var head = providerOrderHead(entry.getKey());
            if (!entry.getKey().equals(value(head,"orderProvider")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var next = orderLink(head,"orderHead",budget);
            OfferingOrderKey previous = null;
            while (next != null) {
                budget.examine();
                if (!entry.getKey().equals(value(next,"orderProvider")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var key = orderKey(next,budget);
                if (previous != null && previous.compareTo(key) >= 0
                        || !next.equals(orderCandidate(key.revision()))
                        || actual.putIfAbsent(key,key.revision()) != null
                        || !seenRevisions.add(key.revision()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                previous = key;
                next = orderLink(next,"orderNext",budget);
            }
            if (!actual.equals(entry.getValue()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var expectedTail = orderCandidate(entry.getValue().get(entry.getValue().lastKey()));
            var tail = orderLink(head,"orderTail",budget);
            if (tail == null) head.addProperty(field("orderTail"),expectedTail);
            else if (!tail.equals(expectedTail)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        var candidates = inbox().listResourcesWithProperty(field("orderRevision"));
        try {
            while (candidates.hasNext()) {
                budget.examine();
                var row = candidates.next();
                if (!row.getURI().startsWith(INBOX+":offering-order:")
                        || !seenRevisions.remove(value(row,"orderRevision")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { candidates.close(); }
        if (!seenRevisions.isEmpty()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        // Include empty heads: a dangling provider marker must not evade cold verification.
        var heads = inbox().listResourcesWithProperty(field("orderProvider"));
        try {
            while (heads.hasNext()) {
                budget.examine();
                var head = heads.next();
                if (!head.isURIResource())
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                if (head.getURI().startsWith(INBOX+":offering-order:")) continue;
                if (!head.getURI().startsWith(INBOX+":provider-order:"))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                if (!head.equals(providerOrderHead(value(head,"orderProvider")))
                        || !expectedProviderOrder.containsKey(value(head,"orderProvider"))
                        || !head.hasProperty(field("orderHead")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { heads.close(); }
    }

    private Resource sectionHead(SectionScope scope) {
        String identity = JSON.toJson(List.of(scope.provider(),scope.offeringRevision(),scope.kind()));
        return inbox().getResource(INBOX+":section-order-head:"
                +sha256Bytes(identity.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private Resource sectionCandidate(SectionOrderKey key) {
        return inbox().getResource(INBOX+":section-order-candidate:"
                +sha256Bytes(JSON.toJson(key).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private SectionOrderKey sectionKey(Resource row,ProviderReadBudget budget) {
        budget.examine();
        var key = JSON.fromJson(value(row,"sectionOrderKey"),SectionOrderKey.class);
        if (key == null || key.kind() == null || key.offeringRevision() == null)
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        return key;
    }

    private void insertSectionCandidates(SectionScope scope,Collection<SectionOrderKey> keys,
            ProviderReadBudget budget) {
        if (keys.isEmpty()) return;
        var head = sectionHead(scope);
        String identity = JSON.toJson(scope);
        if (head.hasProperty(field("sectionOrderScope"))
                && !identity.equals(value(head,"sectionOrderScope")))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        head.addLiteral(field("sectionOrderScope"),identity);
        Resource prior = head;
        Resource next = orderLink(head,"sectionOrderHead",budget);
        for (var key : keys) {
            budget.examine();
            if (!scope.kind().equals(key.kind()) || !scope.offeringRevision().equals(key.offeringRevision()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            while (next != null && sectionKey(next,budget).compareTo(key) < 0) {
                prior = next;
                next = orderLink(prior,"sectionOrderNext",budget);
            }
            var candidate = sectionCandidate(key);
            if (next != null && sectionKey(next,budget).equals(key)) {
                if (!next.equals(candidate) || !identity.equals(value(candidate,"sectionOrderScope")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                prior = next;
                next = orderLink(prior,"sectionOrderNext",budget);
                continue;
            }
            if (candidate.hasProperty(field("sectionOrderKey")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            candidate.addLiteral(field("sectionOrderScope"),identity)
                    .addLiteral(field("sectionOrderKey"),JSON.toJson(key));
            if (next != null) candidate.addProperty(field("sectionOrderNext"),next);
            String link = prior.equals(head) ? "sectionOrderHead" : "sectionOrderNext";
            prior.removeAll(field(link)).addProperty(field(link),candidate);
            if (next == null) head.removeAll(field("sectionOrderTail"))
                    .addProperty(field("sectionOrderTail"),candidate);
            prior = candidate;
        }
    }

    private void verifySectionOrder(ProviderReadBudget budget) {
        var unseen = new HashSet<Resource>();
        for (var entry : expectedSectionOrder.entrySet()) {
            var scope = entry.getKey();
            var head = sectionHead(scope);
            if (!JSON.toJson(scope).equals(value(head,"sectionOrderScope")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var actual = new TreeMap<SectionOrderKey,String>();
            var next = orderLink(head,"sectionOrderHead",budget);
            SectionOrderKey previous = null;
            Resource last = null;
            while (next != null) {
                budget.examine();
                var key = sectionKey(next,budget);
                if (previous != null && previous.compareTo(key) >= 0
                        || !scope.kind().equals(key.kind())
                        || !scope.offeringRevision().equals(key.offeringRevision())
                        || !next.equals(sectionCandidate(key))
                        || !JSON.toJson(scope).equals(value(next,"sectionOrderScope"))
                        || actual.putIfAbsent(key,next.getURI()) != null
                        || !unseen.add(next))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                previous = key;
                last = next;
                next = orderLink(next,"sectionOrderNext",budget);
            }
            if (!actual.equals(entry.getValue()) || !Objects.equals(last,
                    orderLink(head,"sectionOrderTail",budget)))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        var rows = inbox().listResourcesWithProperty(field("sectionOrderKey"));
        try {
            while (rows.hasNext()) {
                budget.examine();
                if (!unseen.remove(rows.next()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { rows.close(); }
        if (!unseen.isEmpty()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        var heads = inbox().listResourcesWithProperty(field("sectionOrderHead"));
        try {
            while (heads.hasNext()) {
                budget.examine();
                var head = heads.next();
                var scope = JSON.fromJson(value(head,"sectionOrderScope"),SectionScope.class);
                if (scope == null || !expectedSectionOrder.containsKey(scope)
                        || !head.equals(sectionHead(scope)))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { heads.close(); }
    }

    private Set<String> sectionPublishedValues(UUID snapshot,String subject,String predicate,
            ProviderReadBudget budget) {
        var membership = index().getResource(INTERNAL+snapshot);
        var rows = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.NodeFactory.createURI(subject),providerNode(predicate),
                org.apache.jena.graph.Node.ANY);
        var result = new TreeSet<String>();
        try {
            while (rows.hasNext()) {
                budget.examine();
                var row = rows.next();
                if (!row.getGraph().isURI() || !membership.hasProperty(field("active"),
                        row.getGraph().getURI())) continue;
                var object = row.getObject();
                String value = object.isURI() ? object.getURI()
                        : object.isLiteral() ? object.getLiteralLexicalForm() : null;
                if (value == null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                result.add(value);
            }
        } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
        return result;
    }

    private String sectionPublishedUri(UUID snapshot,String subject,String predicate,
            ProviderReadBudget budget) {
        var values=sectionPublishedValues(snapshot,subject,predicate,budget);
        if (values.size()>1) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        return values.isEmpty()?null:values.iterator().next();
    }

    private Set<String> sectionPublishedSubjects(UUID snapshot,String predicate,String object,
            ProviderReadBudget budget) {
        var membership=index().getResource(INTERNAL+snapshot);
        var rows=dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.Node.ANY,providerNode(predicate),
                org.apache.jena.graph.NodeFactory.createURI(object));
        var result=new TreeSet<String>();
        try {
            while (rows.hasNext()) {
                budget.examine();
                var row=rows.next();
                if (row.getGraph().isURI() && membership.hasProperty(field("active"),
                        row.getGraph().getURI()) && row.getSubject().isURI())
                    result.add(row.getSubject().getURI());
            }
        } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
        return result;
    }

    private static String sectionPointer(String selector) {
        var parts=com.google.gson.JsonParser.parseString(selector).getAsJsonArray();
        var pointer=new StringBuilder();
        for (var part:parts)
            pointer.append('/').append(part.getAsString().replace("~","~0").replace("/","~1"));
        return pointer.toString();
    }

    private String sectionNativeAssociationOwner(UUID snapshot,String selector,
            ProviderReadBudget budget) {
        var path=new ArrayList<String>();
        for (var part:com.google.gson.JsonParser.parseString(selector).getAsJsonArray())
            path.add(part.getAsString());
        if (path.size()<5 || !path.getFirst().equals("operations")
                || !Set.of("inputSchema","outputSchema").contains(path.get(2))
                || !path.get(3).equals("properties"))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        String binding=path.get(1);
        var locations=path.get(2).equals("inputSchema")
                ? Set.of("PATH","QUERY","ARGUMENT","MESSAGE_INPUT")
                : Set.of("RESULT","MESSAGE_OUTPUT");
        var correspondences=sectionPublishedValues(snapshot,binding,"interface/hasCorrespondence",budget);
        var containers=sectionPublishedValues(snapshot,binding,"interface/hasContainer",budget);
        String container=null;
        if (path.size()>5) {
            if (path.size()<8 || !path.get(5).equals("items") || !path.get(6).equals("properties"))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            for (String item:containers)
                if (locations.stream().anyMatch(location ->
                        (ONTOLOGY+"interface/"+location).equals(sectionPublishedUri(snapshot,item,
                                "interface/location",budget)))
                        && ("/"+path.get(4)).equals(sectionPublishedUri(snapshot,item,
                                "interface/selector",budget))) {
                    if (container!=null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    container=item;
                }
            if (container==null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        var pointer=new StringBuilder();
        if (container==null) pointer.append('/').append(path.getLast());
        else for (int index=7;index<path.size();index+=2) {
            if (index>7 && !path.get(index-1).equals("properties"))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            pointer.append('/').append(path.get(index));
        }
        String owner=null;
        for (String item:correspondences)
            if (locations.stream().anyMatch(location ->
                    (ONTOLOGY+"interface/"+location).equals(sectionPublishedUri(snapshot,item,
                            "interface/location",budget)))
                    && pointer.toString().equals(sectionPublishedUri(snapshot,item,
                            "interface/selector",budget))
                    && java.util.Objects.equals(container,sectionPublishedUri(snapshot,item,
                            "interface/withinContainer",budget))) {
                if (owner!=null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                owner=container==null?sectionPublishedUri(snapshot,item,"interface/contractSlot",budget):item;
            }
        if (owner!=null) return owner;
        if (container!=null && path.size()==8) return container;
        if (container==null)
            for (String item:containers)
                if (locations.stream().anyMatch(location ->
                        (ONTOLOGY+"interface/"+location).equals(sectionPublishedUri(snapshot,item,
                                "interface/location",budget)))
                        && pointer.toString().equals(sectionPublishedUri(snapshot,item,
                                "interface/selector",budget))) {
                    if (owner!=null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    owner=item;
                }
        if (owner==null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        return owner;
    }

    private Map<SectionScope,NavigableMap<SectionOrderKey,String>> deriveSectionCandidates(
            Resource effect,Decision decision,ProviderReadBudget budget) {
        if (!"PUBLISHED".equals(decision.state()) || decision.snapshot() == null
                || decision.snapshot().equals(decision.base())) return Map.of();
        String provider = value(effect,"effectProvider");
        boolean nativeRegistration="NATIVE".equals(envelopeInTransaction(decision.registration())
                .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).origin());
        var result = new HashMap<SectionScope,NavigableMap<SectionOrderKey,String>>();
        UUID snapshot=decision.snapshot();
            var targets = new HashMap<String,List<SectionTarget>>();
            var qualification = qualificationInTransaction(decision.registration());
            if (qualification.isPresent()) {
                var evidence = com.google.gson.JsonParser.parseString(qualification.get().evidence())
                        .getAsJsonObject();
                var identity = evidence.getAsJsonObject("identity");
                if (identity == null || !identity.has("targets"))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                for (var item : identity.getAsJsonArray("targets")) {
                    budget.examine();
                    var row = item.getAsJsonObject();
                    var target = new SectionTarget(row.get("category").getAsString(),
                            JSON.toJson(row.getAsJsonArray("selector")),row.get("canonical").getAsString(),
                            row.get("edition").getAsString());
                    targets.computeIfAbsent(target.canonical(),ignored -> new ArrayList<>()).add(target);
                }
            }
            var revisions = effect.listProperties(field("effectOfferingRevision"));
            try {
                while (revisions.hasNext()) {
                    budget.examine();
                    var object = revisions.next().getObject();
                    if (!object.isURIResource())
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    String revision = object.asResource().getURI();
                    String contractRevision = sectionPublishedUri(snapshot,revision,
                            "capability/commitsToContractRevision",budget);
                    if (contractRevision == null)
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    String contractIri = sectionPublishedUri(snapshot,contractRevision,
                            "core/isVersionOf",budget);
                    if (contractIri == null)
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    var bindings = new TreeSet<String>();
                    for (String binding : sectionPublishedSubjects(snapshot,
                            "interface/exposesOfferingRevision",revision,budget)) {
                        budget.examine();
                        if (contractRevision.equals(sectionPublishedUri(snapshot,binding,
                                    "interface/implementsContractRevision",budget)))
                            bindings.add(binding);
                    }
                    var contractScope = new SectionScope(provider,revision,"CONTRACT");
                    if (bindings.isEmpty()) bindings.add("");
                    for (String binding : bindings) {
                        budget.examine();
                        var key = new SectionOrderKey("CONTRACT",revision,contractIri,contractRevision,
                                binding,null,null,null,null,null);
                        result.computeIfAbsent(contractScope,ignored -> new TreeMap<>())
                                .put(key,sectionCandidate(key).getURI());
                    }
                    var mappingScope = new SectionScope(provider,revision,"MAPPING");
                    var witnesses = new TreeSet<String>();
                    witnesses.add(revision);
                    witnesses.add(contractRevision);
                    witnesses.add(contractIri);
                    for (String predicate : List.of("core/isVersionOf",
                            "capability/providerDeclaration","capability/realizesCapability")) {
                        String linked = sectionPublishedUri(snapshot,revision,predicate,budget);
                        if (linked != null) witnesses.add(linked);
                    }
                    String capability=sectionPublishedUri(snapshot,revision,
                            "capability/realizesCapability",budget);
                    if (capability!=null) {
                        String stable=sectionPublishedUri(snapshot,capability,"core/isVersionOf",budget);
                        if (stable!=null) witnesses.add(stable);
                    }
                    witnesses.addAll(bindings);
                    for (String binding : bindings) {
                        if (binding.isEmpty()) continue;
                        for (String edge : List.of("interface/hasCorrespondence",
                                "interface/hasContainer"))
                            witnesses.addAll(sectionPublishedValues(snapshot,binding,edge,budget));
                    }
                    if (!nativeRegistration)
                        for (String binding : bindings) {
                            if (binding.isEmpty()) continue;
                            for (String field : sectionPublishedValues(snapshot,binding,
                                    "interface/hasCorrespondence",budget))
                                witnesses.addAll(sectionPublishedValues(snapshot,field,
                                        "interface/contractSlot",budget));
                        }
                    witnesses.addAll(sectionPublishedValues(snapshot,contractRevision,
                            "capability/hasParameter",budget));
                    var scopedReferences = new TreeSet<String>();
                    var referenceOwners=new HashMap<String,Set<String>>();
                    for (String witness : witnesses)
                        for (String reference:sectionPublishedValues(snapshot,witness,
                                "core/hasSemanticReference",budget)) {
                            scopedReferences.add(reference);
                            referenceOwners.computeIfAbsent(reference,ignored -> new HashSet<>()).add(witness);
                        }
                    var associationOwners=new HashMap<String,Set<String>>();
                    if (!nativeRegistration)
                        for (String binding:bindings) {
                            if (binding.isEmpty()) continue;
                            for (String field:sectionPublishedValues(snapshot,binding,
                                    "interface/hasCorrespondence",budget)) {
                                String pointer=sectionPublishedUri(snapshot,field,"interface/selector",budget);
                                String slot=sectionPublishedUri(snapshot,field,"interface/contractSlot",budget);
                                if (pointer==null || slot==null) continue;
                                String direction=sectionPublishedUri(snapshot,slot,"capability/direction",budget);
                                if (direction!=null)
                                    associationOwners.computeIfAbsent(pointer+'\u0000'+direction,
                                            ignored -> new HashSet<>()).add(slot);
                            }
                        }
                    for (var reference : scopedReferences) {
                        budget.examine();
                        String term = sectionPublishedUri(snapshot,reference,
                                "core/referencedTermIRI",budget);
                        if (term==null || !targets.containsKey(term)) continue;
                        String vocabulary = sectionPublishedUri(snapshot,reference,
                                "core/referencedVocabularyGraphIRI",budget);
                        for (var target : targets.get(term)) {
                            budget.examine();
                            if (vocabulary != null && !vocabulary.equals(target.edition())) continue;
                            var owners=referenceOwners.getOrDefault(reference,Set.of());
                            if (target.category().equals("CAPABILITY")) {
                                if (!owners.contains(revision)) continue;
                            } else if (nativeRegistration) {
                                if (!owners.contains(sectionNativeAssociationOwner(snapshot,
                                        target.selector(),budget))) continue;
                            } else {
                                String direction=target.category().equals("OUTPUT") ? "OUTPUT" : "INPUT";
                                var eligible=associationOwners.getOrDefault(sectionPointer(target.selector())
                                        +'\u0000'+ONTOLOGY+"capability/"+direction,Set.of());
                                if (java.util.Collections.disjoint(eligible,owners)) continue;
                            }
                            var key = new SectionOrderKey("MAPPING",revision,null,null,null,reference,
                                    target.category(),target.selector(),target.canonical(),target.edition());
                            result.computeIfAbsent(mappingScope,ignored -> new TreeMap<>())
                                    .put(key,sectionCandidate(key).getURI());
                        }
                    }
                }
            } finally { revisions.close(); }
            return result;
    }

    private void indexSectionCandidates(Resource effect,Decision decision,ProviderReadBudget budget,
            boolean retained) {
        for (var entry : deriveSectionCandidates(effect,decision,budget).entrySet()) {
            if (retained) {
                var expected = expectedSectionOrder.computeIfAbsent(entry.getKey(),ignored -> new TreeMap<>());
                for (var candidate : entry.getValue().entrySet()) {
                    budget.examine();
                    String prior = expected.putIfAbsent(candidate.getKey(),candidate.getValue());
                    if (prior != null && !prior.equals(candidate.getValue()))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                }
            }
            if (!retained || !inbox().getResource(EFFECT_SECTION_ORDER_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                insertSectionCandidates(entry.getKey(),entry.getValue().keySet(),budget);
        }
    }

    private Resource providerHistoryOrderHead(String provider) {
        return inbox().getResource(INBOX+":provider-history-order:"
                +sha256Bytes(provider.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private Resource historyOrderCandidate(UUID eventId) {
        return inbox().getResource(INBOX+":history-order:"+eventId);
    }

    private HistoryOrderKey historyOrderKey(Resource row,ProviderReadBudget budget) {
        budget.examine();
        return new HistoryOrderKey(value(row,"historyOrderAt"),value(row,"historyOrderEvent"));
    }

    private void indexHistoryOrderCandidate(Resource effect,Decision decision,ProviderReadBudget budget,
            boolean retained) {
        var pending = new TreeMap<String,NavigableMap<HistoryOrderKey,UUID>>();
        collectHistoryOrderCandidate(effect,decision,budget,retained,pending);
        for (var entry : pending.entrySet())
            insertHistoryOrderCandidates(entry.getKey(),entry.getValue().keySet(),budget);
    }

    private void collectHistoryOrderCandidate(Resource effect,Decision decision,ProviderReadBudget budget,
            boolean retained,Map<String,NavigableMap<HistoryOrderKey,UUID>> pending) {
        budget.examine();
        String provider = value(effect,"effectProvider");
        if (!provider.equals(envelopeInTransaction(decision.registration()).orElseThrow(
                () -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        var key = new HistoryOrderKey(decision.time(),decision.id().toString());
        if (retained) {
            var expected = expectedHistoryOrder.computeIfAbsent(provider,ignored -> new TreeMap<>());
            UUID previous = expected.putIfAbsent(key,decision.id());
            if (previous != null && !previous.equals(decision.id()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        if (!retained || !inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL)
                .hasLiteral(field("effectComplete"),true))
            pending.computeIfAbsent(provider,ignored -> new TreeMap<>()).put(key,decision.id());
    }

    private void insertHistoryOrderCandidates(String provider,Collection<HistoryOrderKey> keys,
            ProviderReadBudget budget) {
        var head = providerHistoryOrderHead(provider);
        if (head.hasProperty(field("historyOrderProvider"))
                && !provider.equals(value(head,"historyOrderProvider")))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        head.addLiteral(field("historyOrderProvider"),provider);
        Resource prior = head;
        Resource next = orderLink(prior,"historyOrderHead",budget);
        for (var key : keys) {
            budget.examine();
            while (next != null && historyOrderKey(next,budget).compareTo(key) < 0) {
                prior = next;
                next = orderLink(prior,"historyOrderNext",budget);
            }
            var candidate = historyOrderCandidate(UUID.fromString(key.id()));
            if (next != null && historyOrderKey(next,budget).equals(key)) {
                if (!next.equals(candidate) || !provider.equals(value(candidate,"historyOrderProvider")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                prior = next;
                next = orderLink(prior,"historyOrderNext",budget);
                continue;
            }
            if (candidate.hasProperty(field("historyOrderEvent")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            candidate.addLiteral(field("historyOrderProvider"),provider)
                    .addLiteral(field("historyOrderAt"),key.at())
                    .addLiteral(field("historyOrderEvent"),key.id());
            if (next != null) candidate.addProperty(field("historyOrderNext"),next);
            String link = prior.equals(head) ? "historyOrderHead" : "historyOrderNext";
            prior.removeAll(field(link)).addProperty(field(link),candidate);
            if (next == null) head.removeAll(field("historyOrderTail"))
                    .addProperty(field("historyOrderTail"),candidate);
            prior = candidate;
        }
    }

    private void verifyProviderHistoryOrder(ProviderReadBudget budget) {
        var seen = new HashSet<UUID>();
        for (var entry : expectedHistoryOrder.entrySet()) {
            var actual = new TreeMap<HistoryOrderKey,UUID>();
            var head = providerHistoryOrderHead(entry.getKey());
            if (!entry.getKey().equals(value(head,"historyOrderProvider")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var next = orderLink(head,"historyOrderHead",budget);
            HistoryOrderKey previous = null;
            while (next != null) {
                budget.examine();
                var key = historyOrderKey(next,budget);
                UUID id;
                try { id = UUID.fromString(key.id()); }
                catch (RuntimeException invalid) { throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT",invalid); }
                if (!entry.getKey().equals(value(next,"historyOrderProvider"))
                        || previous != null && previous.compareTo(key) >= 0
                        || !next.equals(historyOrderCandidate(id))
                        || actual.putIfAbsent(key,id) != null || !seen.add(id))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                previous = key;
                next = orderLink(next,"historyOrderNext",budget);
            }
            if (!actual.equals(entry.getValue()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var expectedTail = historyOrderCandidate(entry.getValue().get(entry.getValue().lastKey()));
            var tail = orderLink(head,"historyOrderTail",budget);
            if (tail == null) head.addProperty(field("historyOrderTail"),expectedTail);
            else if (!tail.equals(expectedTail)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        var candidates = inbox().listResourcesWithProperty(field("historyOrderEvent"));
        try {
            while (candidates.hasNext()) {
                budget.examine();
                var row = candidates.next();
                UUID id;
                try { id = UUID.fromString(value(row,"historyOrderEvent")); }
                catch (RuntimeException invalid) { throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT",invalid); }
                if (!row.equals(historyOrderCandidate(id)) || !seen.remove(id))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { candidates.close(); }
        if (!seen.isEmpty()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        var rows = inbox().listResourcesWithProperty(field("historyOrderProvider"));
        try {
            while (rows.hasNext()) {
                budget.examine();
                var row = rows.next();
                if (!row.isURIResource()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                if (row.getURI().startsWith(INBOX+":history-order:")) continue;
                String provider = value(row,"historyOrderProvider");
                if (!row.equals(providerHistoryOrderHead(provider))
                        || !expectedHistoryOrder.containsKey(provider)
                        || !row.hasProperty(field("historyOrderHead")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { rows.close(); }
    }

    /** Physical effect traversal for provider and history candidate selection. */
    public record PhysicalEffectPage(List<Decision> decisions,Map<UUID,Set<String>> revisions,
            Map<UUID,String> positions,
            String after,int examined) {}

    /** Bounded chronological event candidates; Registry still admits historical evidence and grants. */
    public record HistoryEffectPage(List<Decision> decisions,Map<UUID,Set<String>> revisions,
            Map<UUID,String> positions) {}

    public HistoryEffectPage journalProviderHistoryPage(String provider,String after,int size,
            ProviderReadBudget budget) {
        if (provider == null || provider.isBlank() || size < 1 || size > 64)
            throw new IllegalArgumentException("Invalid provider history page");
        return transaction(false,() -> {
            requireJournalEffects(budget);
            if (!effectSubjectsVerified || !inbox().getResource(EFFECT_HISTORY_ORDER_BACKFILL)
                    .hasLiteral(field("effectComplete"),true))
                throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
            var head = providerHistoryOrderHead(provider);
            Resource next;
            HistoryOrderKey previous = null;
            if (after == null) {
                next = orderLink(head,"historyOrderHead",budget);
            } else {
                UUID id;
                try { id = UUID.fromString(after); }
                catch (RuntimeException invalid) { throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT",invalid); }
                var prior = historyOrderCandidate(id);
                if (!provider.equals(value(prior,"historyOrderProvider"))
                        || !after.equals(value(prior,"historyOrderEvent")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                previous = historyOrderKey(prior,budget);
                next = orderLink(prior,"historyOrderNext",budget);
            }
            var decisions = new ArrayList<Decision>();
            var revisions = new HashMap<UUID,Set<String>>();
            var positions = new HashMap<UUID,String>();
            Resource prior = after == null ? head : historyOrderCandidate(UUID.fromString(after));
            while (next != null && decisions.size() < size) {
                budget.examine();
                requireUniqueOrderPredecessor(next,prior,head,"historyOrderNext",budget);
                var key = historyOrderKey(next,budget);
                UUID id;
                try { id = UUID.fromString(key.id()); }
                catch (RuntimeException invalid) { throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT",invalid); }
                if (!provider.equals(value(next,"historyOrderProvider"))
                        || !next.equals(historyOrderCandidate(id))
                        || previous != null && previous.compareTo(key) >= 0)
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var row = event(id);
                var decision = readJournalEffect(row,budget);
                if (!key.at().equals(decision.time()) || !id.equals(decision.id())
                        || !provider.equals(envelopeInTransaction(decision.registration()).orElseThrow(
                        () -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var affected = new HashSet<String>();
                var links = row.listProperties(field("effectOfferingRevision"));
                try {
                    while (links.hasNext()) {
                        budget.examine();
                        var object = links.next().getObject();
                        if (!object.isURIResource())
                            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        affected.add(object.asResource().getURI());
                    }
                } finally { links.close(); }
                decisions.add(decision);
                revisions.put(id,Set.copyOf(affected));
                positions.put(id,id.toString());
                previous = key;
                prior = next;
                next = orderLink(next,"historyOrderNext",budget);
            }
            if (next == null) {
                Resource terminal = decisions.isEmpty()
                        ? after == null ? null : historyOrderCandidate(UUID.fromString(after))
                        : historyOrderCandidate(decisions.getLast().id());
                Resource tail = orderLink(head,"historyOrderTail",budget);
                if (terminal == null ? tail != null || head.hasProperty(field("historyOrderProvider"))
                        : !terminal.equals(tail))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
            return new HistoryEffectPage(List.copyOf(decisions),Map.copyOf(revisions),Map.copyOf(positions));
        },budget);
    }

    /** A coarse immutable-evidence prefilter; Registry still authorizes a matching offering. */
    public boolean journalProviderMayHaveOrigin(String provider,String origin,ProviderReadBudget budget) {
        if (provider==null || provider.isBlank() || origin==null || origin.isBlank())
            throw new IllegalArgumentException("Invalid provider origin filter");
        return transaction(false,() -> {
            requireJournalEffects(budget);
            var rows=inbox().listResourcesWithProperty(field("effectProvider"),provider);
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var row=rows.next();
                    var decision=readJournalEffect(row,budget);
                    if (!provider.equals(envelopeInTransaction(decision.registration()).orElseThrow(
                            () -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    var technical=readTechnical(decision.registration());
                    var source=row.getProperty(field("effectSource"));
                    if (technical.isPresent() != (source!=null)
                            || technical.isPresent() && (!source.getObject().isURIResource()
                            || !source.getResource().getURI().equals(technical.orElseThrow().registration().resource())))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    // A nontechnical Native packet can carry an authoritative legacy import
                    // intent. Its origin is resolved during Registry admission, so it remains
                    // a possible match for any origin at this coarse persistence stage.
                    if (technical.isEmpty()) return true;
                    String actual=technical.orElseThrow().registration().origin();
                    if (origin.equals(actual)) return true;
                }
            } finally { rows.close(); }
            return false;
        },budget);
    }

    public PhysicalEffectPage journalProviderPhysicalPage(String provider,String after,int size,
            ProviderReadBudget budget) {
        if (provider == null || provider.isBlank() || size < 1 || size > 64)
            throw new IllegalArgumentException("Invalid physical effect page");
        return transaction(false, () -> {
            requireJournalEffects(budget);
            var storage = org.apache.jena.tdb2.sys.TDBInternal.getDatasetGraphTDB(dataset);
            var table = storage.getQuadTable().getNodeTupleTable();
            var nodes = table.getNodeTable();
            org.apache.jena.tdb2.store.tupletable.TupleIndexRecord index = null;
            for (var candidate : table.getTupleTable().getIndexes())
                if (candidate.getMappingStr().endsWith("GPOS"))
                    index = (org.apache.jena.tdb2.store.tupletable.TupleIndexRecord)candidate.baseTupleIndex();
            if (index == null) throw new IllegalStateException("D46_GPOS_UNAVAILABLE");
            var graph = nodes.getNodeIdForNode(inbox().getResource(INBOX).asNode());
            var predicate = nodes.getNodeIdForNode(field("effectProvider").asNode());
            var object = nodes.getNodeIdForNode(inbox().createLiteral(provider).asNode());
            if (org.apache.jena.tdb2.store.NodeId.isDoesNotExist(object))
                return new PhysicalEffectPage(List.of(),Map.of(),Map.of(),null,0);
            byte[] lower = new byte[4*org.apache.jena.tdb2.store.NodeId.SIZE];
            byte[] upper = new byte[lower.length];
            org.apache.jena.tdb2.store.NodeIdFactory.set(graph,lower,0);
            org.apache.jena.tdb2.store.NodeIdFactory.set(predicate,lower,8);
            org.apache.jena.tdb2.store.NodeIdFactory.set(object,lower,16);
            org.apache.jena.tdb2.store.NodeIdFactory.set(graph,upper,0);
            org.apache.jena.tdb2.store.NodeIdFactory.set(predicate,upper,8);
            org.apache.jena.tdb2.store.NodeIdFactory.setNext(object,upper,16);
            if (after != null) {
                var previousRow = inbox().getResource(after);
                if (!previousRow.hasLiteral(field("effectProvider"),provider)
                        || !provider.equals(envelopeInTransaction(readJournalEffect(previousRow,budget).registration())
                                .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var previous = nodes.getNodeIdForNode(inbox().getResource(after).asNode());
                if (org.apache.jena.tdb2.store.NodeId.isDoesNotExist(previous))
                    throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                org.apache.jena.tdb2.store.NodeIdFactory.setNext(previous,lower,24);
            }
            var found = new ArrayList<Decision>();
            var revisionsByEvent = new HashMap<UUID,Set<String>>();
            var positionsByEvent = new HashMap<UUID,String>();
            String cursor = null;
            int examined = 0;
            var records = index.getRangeIndex().iterator(
                    new org.apache.jena.dboe.base.record.Record(lower,null),
                    new org.apache.jena.dboe.base.record.Record(upper,null));
            while (records.hasNext() && found.size() < size) {
                budget.examine();
                var tuple = org.apache.jena.tdb2.lib.TupleLib.tuple(records.next(),index.getMapping());
                var subject = nodes.getNodeForNodeId(tuple.get(1));
                if (subject == null || !subject.isURI())
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var row = inbox().getResource(subject.getURI());
                var effect = readJournalEffect(row,budget);
                if (!row.hasLiteral(field("effectProvider"),provider)
                        || !provider.equals(envelopeInTransaction(effect.registration())
                                .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                found.add(effect);
                var revisions = new HashSet<String>();
                var links = row.listProperties(field("effectOfferingRevision"));
                try {
                    while (links.hasNext()) {
                        budget.examine();
                        var value = links.next().getObject();
                        if (!value.isURIResource())
                            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        revisions.add(value.asResource().getURI());
                    }
                } finally { links.close(); }
                revisionsByEvent.put(effect.id(),Set.copyOf(revisions));
                positionsByEvent.put(effect.id(),subject.getURI());
                cursor = subject.getURI();
                examined++;
            }
            return new PhysicalEffectPage(List.copyOf(found),Map.copyOf(revisionsByEvent),
                    Map.copyOf(positionsByEvent),cursor,examined);
        },budget);
    }

    /** Exact event lookup for a selected history detail, with the same provider witness. */
    public PhysicalEffectPage journalProviderPhysicalEvent(String provider,UUID eventId,
            ProviderReadBudget budget) {
        if (provider==null || provider.isBlank() || eventId==null)
            throw new IllegalArgumentException("Invalid history event");
        return transaction(false,() -> {
            requireJournalEffects(budget);
            var row=event(eventId);
            if (!row.hasLiteral(field("effectProvider"),provider))
                return new PhysicalEffectPage(List.of(),Map.of(),Map.of(),null,0);
            budget.examine();
            var effect=readJournalEffect(row,budget);
            if (!provider.equals(envelopeInTransaction(effect.registration())
                    .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var revisions=new HashSet<String>();
            var links=row.listProperties(field("effectOfferingRevision"));
            try {
                while (links.hasNext()) {
                    budget.examine();
                    var value=links.next().getObject();
                    if (!value.isURIResource())
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                    revisions.add(value.asResource().getURI());
                }
            } finally { links.close(); }
            return new PhysicalEffectPage(List.of(effect),Map.of(eventId,Set.copyOf(revisions)),
                    Map.of(eventId,row.getURI()),row.getURI(),1);
        },budget);
    }

    /** Seed a scoped Providers read from exact authorized revision and assigned
     * source keys. The resulting candidates still require receipt authorization. */
    public Set<String> scopedOfferingRevisions(Set<String> grants, ProviderReadBudget budget) {
        return transaction(false, () -> {
            requireJournalEffects(budget);
            var revisions = new HashSet<String>();
            for (String grant : grants) {
                budget.examine();
                var identity = inbox().getResource(grant);
                if (inbox().contains(null,field("effectOfferingRevision"),identity)) revisions.add(grant);
                if (!configuration.importSources().containsKey(grant)) continue;
                var receipts = inbox().listResourcesWithProperty(field("effectSource"),identity);
                try {
                    while (receipts.hasNext()) {
                        budget.examine();
                        var affected = receipts.next().listProperties(field("effectOfferingRevision"));
                        try {
                            while (affected.hasNext()) {
                                budget.examine();
                                revisions.add(affected.next().getResource().getURI());
                            }
                        } finally { affected.close(); }
                    }
                } finally { receipts.close(); }
            }
            return Set.copyOf(revisions);
        },budget);
    }

    /** Read exact URI relationships in active snapshot graphs. Semantic reference
     * fields may store an IRI using the xsd:anyURI datatype. */
    public Map<String,Set<String>> providerFactsSelected(UUID snapshot,String subject,
            Set<String> predicates,ProviderReadBudget budget) {
        if (predicates.size() > 64) throw new IllegalArgumentException("Too many selected predicates");
        return transaction(false,() -> {
            var result = new HashMap<String,Set<String>>();
            var membership = index().getResource(INTERNAL + snapshot);
            var any = org.apache.jena.graph.Node.ANY;
            var subjectNode = org.apache.jena.graph.NodeFactory.createURI(subject);
            for (String predicate : predicates) {
                budget.examine();
                var rows = dataset.asDatasetGraph().find(any,subjectNode,
                        org.apache.jena.graph.NodeFactory.createURI(predicate),any);
                try {
                    while (rows.hasNext()) {
                        budget.examine();
                        var row = rows.next();
                        var value = row.getObject();
                        boolean referenceIri = value.isLiteral() && predicate.startsWith(ONTOLOGY+"core/referenced")
                                && "http://www.w3.org/2001/XMLSchema#anyURI".equals(value.getLiteralDatatypeURI());
                        if (!(value.isURI() || referenceIri) || !row.getGraph().isURI()) continue;
                        budget.examine();
                        if (membership.hasProperty(field("active"),row.getGraph().getURI()))
                            result.computeIfAbsent(predicate,ignored -> new TreeSet<>())
                                    .add(referenceIri ? value.getLiteralLexicalForm() : value.getURI());
                    }
                } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
            }
            result.replaceAll((key,values) -> Set.copyOf(values));
            return Map.copyOf(result);
        },budget);
    }

    /** Read exact URI relationships in active snapshot graphs. Semantic reference
     * fields may store an IRI using the xsd:anyURI datatype. */
    public Map<String,Set<String>> providerFacts(UUID snapshot, String subject, ProviderReadBudget budget) {
        return transaction(false, () -> {
            var result = new HashMap<String,Set<String>>();
            var any = org.apache.jena.graph.Node.ANY;
            var membership = index().getResource(INTERNAL + snapshot);
            var rows = dataset.asDatasetGraph().find(any,org.apache.jena.graph.NodeFactory.createURI(subject),any,any);
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var row = rows.next();
                    var value = row.getObject();
                    boolean referenceIri = value.isLiteral() && row.getPredicate().getURI().startsWith(
                            "https://karabakom.org/karabakom/ontology/core/referenced")
                            && "http://www.w3.org/2001/XMLSchema#anyURI".equals(value.getLiteralDatatypeURI());
                    if (!(value.isURI() || referenceIri) || !row.getGraph().isURI()) continue;
                    budget.examine();
                    if (membership.hasProperty(field("active"),row.getGraph().getURI()))
                        result.computeIfAbsent(row.getPredicate().getURI(),ignored -> new TreeSet<>())
                                .add(referenceIri ? value.getLiteralLexicalForm() : value.getURI());
                }
            } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
            result.replaceAll((key,values) -> Set.copyOf(values));
            return Map.copyOf(result);
        },budget);
    }

    /** A literal annotation in one graph active at the exact published snapshot.
     * The caller must separately establish resource and graph authorization. */
    public record ProviderAnnotation(String predicate, String value, String language, String graphIri) {}

    /** Read admitted plain-text annotations without losing language or graph provenance.
     * Every examined quad and membership decision consumes the caller's deadline and work budget. */
    public List<ProviderAnnotation> providerAnnotations(UUID snapshot, String subject,
            Set<String> predicates, ProviderReadBudget budget) {
        return transaction(false, () -> {
            var result = new ArrayList<ProviderAnnotation>();
            var any = org.apache.jena.graph.Node.ANY;
            var membership = index().getResource(INTERNAL + snapshot);
            var rows = dataset.asDatasetGraph().find(any,org.apache.jena.graph.NodeFactory.createURI(subject),any,any);
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var row = rows.next();
                    if (!row.getPredicate().isURI() || !predicates.contains(row.getPredicate().getURI())
                            || !row.getObject().isLiteral() || !row.getGraph().isURI()) continue;
                    budget.examine();
                    if (membership.hasProperty(field("active"),row.getGraph().getURI())) {
                        var literal = row.getObject();
                        result.add(new ProviderAnnotation(row.getPredicate().getURI(),
                                literal.getLiteralLexicalForm(),literal.getLiteralLanguage(),row.getGraph().getURI()));
                    }
                }
            } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
            return List.copyOf(result);
        },budget);
    }

    /** Active named graphs containing an exact subject at a published snapshot. */
    public Set<String> providerSubjectGraphs(UUID snapshot,String subject,ProviderReadBudget budget) {
        return transaction(false, () -> {
            var result = new TreeSet<String>();
            var any = org.apache.jena.graph.Node.ANY;
            var membership = index().getResource(INTERNAL + snapshot);
            var rows = dataset.asDatasetGraph().find(any,org.apache.jena.graph.NodeFactory.createURI(subject),any,any);
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var row = rows.next();
                    if (!row.getGraph().isURI()) continue;
                    budget.examine();
                    if (membership.hasProperty(field("active"),row.getGraph().getURI()))
                        result.add(row.getGraph().getURI());
                }
            } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
            return Collections.unmodifiableSet(result);
        },budget);
    }

    /** Read the subjects of an exact URI edge in active membership at the selected snapshot. */
    public Set<String> providerSubjects(UUID snapshot, String predicate, String object, ProviderReadBudget budget) {
        return transaction(false, () -> {
            var result = new TreeSet<String>();
            var any = org.apache.jena.graph.Node.ANY;
            var membership = index().getResource(INTERNAL + snapshot);
            var rows = dataset.asDatasetGraph().find(any,any,org.apache.jena.graph.NodeFactory.createURI(predicate),
                    org.apache.jena.graph.NodeFactory.createURI(object));
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var row = rows.next();
                    if (!row.getSubject().isURI() || !row.getGraph().isURI()) continue;
                    budget.examine();
                    if (membership.hasProperty(field("active"),row.getGraph().getURI())) result.add(row.getSubject().getURI());
                }
            } finally { org.apache.jena.atlas.iterator.Iter.close(rows); }
            return Collections.unmodifiableSet(result);
        },budget);
    }

    private List<Decision> journalEffects(String predicate, String exactIdentity, ProviderReadBudget budget) {
        return transaction(false, () -> {
            requireJournalEffects(budget);
            var found = new ArrayList<Decision>();
            var rows = inbox().listResourcesWithProperty(field(predicate),inbox().getResource(exactIdentity));
            try {
                while (rows.hasNext()) found.add(readJournalEffect(rows.next(),budget));
            } finally { rows.close(); }
            found.sort(Comparator.comparing((Decision event) -> Instant.parse(event.time())).thenComparing(Decision::id));
            budget.checkpoint();
            return List.copyOf(found);
        },budget);
    }

    private void requireJournalEffects(ProviderReadBudget budget) {
        budget.examine();
        if (!inbox().getResource(EFFECT_BACKFILL).hasLiteral(field("effectComplete"),true))
            throw new IllegalStateException("JOURNAL_EFFECT_BACKFILL_PENDING");
    }

    private Decision readJournalEffect(Resource row, ProviderReadBudget budget) {
        budget.examine();
        var stored = JSON.fromJson(value(row,"decision"),Decision.class);
        if (!row.equals(event(stored.id())) || !isJournalEffect(stored)
                || !stored.snapshot().toString().equals(value(row,"effectSnapshot")))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        return stored;
    }

    private static boolean isJournalEffect(Decision decision) {
        return decision.snapshot() != null && ("SUPERSEDED".equals(decision.state())
                || !decision.snapshot().equals(decision.base()))
                && ("WITHDRAWN".equals(decision.state()) || "PUBLISHED".equals(decision.state())
                        && !"REUSED_CONFIRMATION".equals(decision.actor())
                        || "SUPERSEDED".equals(decision.state()));
    }

    private void recordEffectReferences(Decision decision, Resource row, ProviderReadBudget budget, boolean retained) {
        if (!isJournalEffect(decision)) return;
        if ("SUPERSEDED".equals(decision.state())) {
            if (!supersededInTransaction(decision.registration()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var successor = workflow(decision.registration()).getRequiredProperty(field("supersededBy"))
                    .getResource();
            if (!decision.evidence().equals(JSON.fromJson(value(successor,"decision"),Decision.class).id().toString()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var original = event(UUID.fromString(decision.plan()));
            var revisions = original.listProperties(field("effectOfferingRevision"));
            int count = 0;
            try {
                while (revisions.hasNext()) {
                    budget.examine();
                    row.addProperty(field("effectOfferingRevision"),revisions.next().getResource());
                    count++;
                }
            } finally { revisions.close(); }
            if (count == 0) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var source = original.getProperty(field("effectSource"));
            if (source != null) row.addProperty(field("effectSource"),source.getResource());
            row.addLiteral(field("effectSnapshot"),decision.snapshot().toString());
            indexEffectWitness(row,decision,budget,retained);
            indexOrderCandidates(row,budget,retained);
            indexHistoryOrderCandidate(row,decision,budget,retained);
            indexSectionCandidates(row,decision,budget,retained);
            return;
        }
        var base = effectMembership(decision.base(),budget);
        var committed = effectMembership(decision.snapshot(),budget);
        var parent = index().getResource(INTERNAL + decision.snapshot());
        if (!decision.base().toString().equals(value(parent,"parent")))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        boolean withdrawal = "WITHDRAWN".equals(decision.state());
        var from = withdrawal ? committed : base;
        var to = withdrawal ? base : committed;
        var changed = new TreeSet<>(to);
        changed.removeAll(from);
        if (!to.containsAll(from)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        if (changed.isEmpty()) {
            if (withdrawal) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return; // A publication can change only historical reference membership.
        }
        var snapshot = decision.snapshot().toString();
        var outcomes = inbox().listResourcesWithProperty(field("effectSnapshot"),snapshot);
        try {
            if (outcomes.hasNext()) throw new IllegalStateException("JOURNAL_EFFECT_AMBIGUOUS");
        } finally { outcomes.close(); }
        if (retained) verifyRetainedEffect(decision,row,changed,to,budget);
        row.addLiteral(field("effectSnapshot"),snapshot);
        var type = org.apache.jena.vocabulary.RDF.type.asNode();
        var resourceVersion = providerNode("core/ResourceVersion");
        var versionOf = providerNode("core/isVersionOf");
        var realizes = providerNode("capability/realizesCapability");
        var any = org.apache.jena.graph.Node.ANY;
        for (String graph : changed) {
            budget.examine();
            var named = dataset.getNamedModel(graph);
            row.addProperty(field("effectGraph"),inbox().getResource(graph));
            var revisions = named.getGraph().find(any,type,resourceVersion);
            try {
                while (revisions.hasNext()) {
                    budget.examine();
                    var revision = revisions.next().getSubject();
                    if (!revision.isURI() || !named.getGraph().contains(revision,versionOf,any)) continue;
                    var iri = inbox().getResource(revision.getURI());
                    row.addProperty(field("effectRevision"),iri);
                    if (named.getGraph().contains(revision,realizes,any))
                        row.addProperty(field("effectOfferingRevision"),iri);
                }
            } finally { revisions.close(); }
        }
        readTechnical(decision.registration()).ifPresent(technical ->
                row.addProperty(field("effectSource"),inbox().getResource(technical.registration().resource())));
        indexEffectWitness(row,decision,budget,retained);
        indexOrderCandidates(row,budget,retained);
        indexHistoryOrderCandidate(row,decision,budget,retained);
        indexSectionCandidates(row,decision,budget,retained);
    }

    private void indexEffectWitness(Resource row,Decision decision,ProviderReadBudget budget,boolean retained) {
        budget.examine();
        String provider = envelopeInTransaction(decision.registration()).orElseThrow(
                () -> new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT")).provider();
        if (row.hasProperty(field("effectProvider"))) {
            if (!retained || !provider.equals(value(row,"effectProvider")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        } else row.addLiteral(field("effectProvider"),provider);
        var subjects = new TreeSet<String>();
        var graphs = row.listProperties(field("effectGraph"));
        try {
            while (graphs.hasNext()) {
                budget.examine();
                var graphNode = graphs.next().getObject();
                if (!graphNode.isURIResource()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                var rows = dataset.getNamedModel(graphNode.asResource().getURI()).getGraph().find();
                try {
                    while (rows.hasNext()) {
                        budget.examine();
                        var subject = rows.next().getSubject();
                        if (!subject.isURI()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        subjects.add(subject.getURI());
                    }
                } finally { rows.close(); }
            }
        } finally { graphs.close(); }
        String digest = subjectDigest(subjects);
        if (row.hasProperty(field("effectSubjectDigest"))) {
            if (!retained || !digest.equals(value(row,"effectSubjectDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var indexed = new TreeSet<String>();
            var values = row.listProperties(field("effectSubject"));
            try {
                while (values.hasNext()) {
                    budget.examine();
                    var value = values.next().getObject();
                    if (!value.isURIResource() || !indexed.add(value.asResource().getURI()))
                        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                }
            } finally { values.close(); }
            if (!indexed.equals(subjects)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            indexPublicationSubjects(row,decision,subjects,budget,retained);
            return;
        }
        for (String subject : subjects) {
            budget.examine();
            row.addProperty(field("effectSubject"),inbox().getResource(subject));
        }
        row.addLiteral(field("effectSubjectDigest"),digest);
        indexPublicationSubjects(row,decision,subjects,budget,retained);
    }

    /** The compiled publication is immutable qualification evidence. Keep only the
     * difference from graph subjects so the effect scope and admission witness share
     * one persistent subject representation. Neither set is a caller grant. */
    private void indexPublicationSubjects(Resource row,Decision decision,Set<String> graphSubjects,
            ProviderReadBudget budget,boolean retained) {
        if (!"PUBLISHED".equals(decision.state())) return;
        var qualified = qualificationInTransaction(decision.registration());
        var confirmed = confirmationInTransaction(decision.registration());
        if (qualified.isEmpty() || confirmed.isEmpty()) {
            if (row.hasProperty(field("effectCompiledDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return;
        }
        var envelope = envelopeInTransaction(decision.registration()).orElseThrow();
        if (!qualified.get().id().equals(confirmed.get().qualification())
                || !qualified.get().packetDigest().equals(envelope.digest()))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        com.google.gson.JsonObject evidence;
        try { evidence = com.google.gson.JsonParser.parseString(qualified.get().evidence()).getAsJsonObject(); }
        catch (RuntimeException invalid) {
            if (row.hasProperty(field("effectCompiledDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT",invalid);
            return; // Legacy low-level journal publication without Registry evidence.
        }
        if (!evidence.has("publication") || evidence.get("publication").isJsonNull()) {
            if (row.hasProperty(field("effectCompiledDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return;
        }
        var publication = evidence.getAsJsonObject("publication");
        byte[] bytes = publication.get("triples").getAsString()
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (!publication.get("digest").getAsString().equals(sha256Bytes(bytes)))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        var compiled = new TreeSet<String>();
        var operations = new ArrayList<PublicationEdge>();
        var offerings = new ArrayList<PublicationEdge>();
        var identifiers = new ArrayList<PublicationEdge>();
        org.apache.jena.riot.RDFParser.source(new java.io.ByteArrayInputStream(bytes))
                .lang(org.apache.jena.riot.Lang.NTRIPLES)
                .parse(new org.apache.jena.riot.system.StreamRDFBase() {
                    @Override public void triple(org.apache.jena.graph.Triple triple) {
                        budget.examine();
                        if (!triple.getSubject().isURI()) return;
                        String subject = triple.getSubject().getURI();
                        compiled.add(subject);
                        if (!triple.getPredicate().isURI()) return;
                        String predicate = triple.getPredicate().getURI();
                        if (predicate.equals(ONTOLOGY+"interface/usesOperation")
                                && triple.getObject().isURI())
                            operations.add(new PublicationEdge(subject,triple.getObject().getURI()));
                        else if (predicate.equals(ONTOLOGY+"interface/exposesOfferingRevision")
                                && triple.getObject().isURI())
                            offerings.add(new PublicationEdge(subject,triple.getObject().getURI()));
                        else if (predicate.equals(ONTOLOGY+"interface/operationIdentifier")
                                && triple.getObject().isLiteral())
                            identifiers.add(new PublicationEdge(subject,triple.getObject().getLiteralLexicalForm()));
                    }
                });
        var compiledOnly = new TreeSet<>(compiled);
        compiledOnly.removeAll(graphSubjects);
        var graphOnly = new TreeSet<>(graphSubjects);
        graphOnly.removeAll(compiled);
        String digest = subjectDigest(compiled);
        String pins = JSON.toJson(new PublicationPins(List.copyOf(operations),List.copyOf(offerings),
                List.copyOf(identifiers)));
        String pinsDigest = sha256Bytes(pins.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        indexEffectNames(row,decision,evidence,operations,offerings,identifiers,budget,retained);
        if (row.hasProperty(field("effectCompiledDigest"))) {
            if (!retained || !digest.equals(value(row,"effectCompiledDigest"))
                    || !indexedSubjects(row,"effectCompiledOnly",budget).equals(compiledOnly)
                    || !indexedSubjects(row,"effectGraphOnly",budget).equals(graphOnly))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            if (!row.hasProperty(field("effectPublicationPins"))) {
                if (inbox().getResource(EFFECT_WITNESS_BACKFILL)
                        .hasLiteral(field("effectComplete"),true))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                row.addLiteral(field("effectPublicationPins"),pins);
                row.addLiteral(field("effectPublicationPinsDigest"),pinsDigest);
            } else if (!pins.equals(value(row,"effectPublicationPins"))
                    || !pinsDigest.equals(value(row,"effectPublicationPinsDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return;
        }
        if (retained && inbox().getResource(EFFECT_WITNESS_BACKFILL)
                .hasLiteral(field("effectComplete"),true))
            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        for (String subject : compiledOnly) {
            budget.examine();
            row.addProperty(field("effectCompiledOnly"),inbox().getResource(subject));
        }
        for (String subject : graphOnly) {
            budget.examine();
            row.addProperty(field("effectGraphOnly"),inbox().getResource(subject));
        }
        row.addLiteral(field("effectCompiledDigest"),digest);
        row.addLiteral(field("effectPublicationPins"),pins);
        row.addLiteral(field("effectPublicationPinsDigest"),pinsDigest);
    }

    private void indexEffectNames(Resource row,Decision decision,com.google.gson.JsonObject evidence,
            List<PublicationEdge> operations,List<PublicationEdge> offerings,List<PublicationEdge> identifiers,
            ProviderReadBudget budget,boolean retained) {
        var technical = readTechnical(decision.registration());
        if (technical.isEmpty()) return;
        String origin = technical.get().registration().origin();
        String documentDigest = technical.get().registration().digest();
        var byIdentity = new HashMap<String,String>();
        var assessments = evidence.getAsJsonObject("assessments");
        if (assessments == null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        for (var entry : assessments.entrySet()) {
            budget.examine();
            var contract = entry.getValue().getAsJsonObject().getAsJsonObject("contract");
            if (contract == null || !contract.has("documentDigest")
                    || !documentDigest.equals(contract.get("documentDigest").getAsString())) continue;
            var metadata = contract.getAsJsonObject("technical");
            if (metadata == null || !metadata.has("contractJson")) continue;
            String json = metadata.get("contractJson").getAsString();
            for (int i=0;i<json.length();i+=32) budget.examine();
            var document = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            var entries = document.getAsJsonObject("operations");
            if (entries == null) continue;
            for (var operation : entries.entrySet()) {
                budget.examine();
                if (!operation.getValue().isJsonObject()) continue;
                String name = operationName(origin,operation.getValue().getAsJsonObject());
                if (name == null || name.isBlank()) continue;
                String previous = byIdentity.putIfAbsent(operation.getKey(),name);
                if (previous != null && !previous.equals(name))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        }
        var identityByOperation = new HashMap<String,String>();
        for (var edge : identifiers) {
            budget.examine();
            String previous = identityByOperation.putIfAbsent(edge.subject(),edge.value());
            if (previous != null && !previous.equals(edge.value()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        var operationByBinding = new HashMap<String,String>();
        for (var edge : operations) {
            budget.examine();
            String previous = operationByBinding.putIfAbsent(edge.subject(),edge.value());
            if (previous != null && !previous.equals(edge.value()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        var names = new TreeMap<String,String>();
        for (var edge : offerings) {
            budget.examine();
            if (!row.hasProperty(field("effectOfferingRevision"),inbox().getResource(edge.value())))
                continue;
            String operation = operationByBinding.get(edge.subject());
            String identity = operation == null ? null : identityByOperation.get(operation);
            String name = identity == null ? null : byIdentity.get(identity);
            if (name == null) continue;
            String previous = names.putIfAbsent(edge.value(),name);
            if (previous != null && !previous.equals(name))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        }
        for (var entry : names.entrySet()) {
            budget.examine();
            var candidate = orderCandidate(entry.getKey());
            String name = entry.getValue();
            String digest = sha256Bytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (candidate.hasProperty(field("effectTechnicalName"))) {
                if (!retained || !name.equals(value(candidate,"effectTechnicalName"))
                        || !digest.equals(value(candidate,"effectTechnicalNameDigest")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            } else {
                if (retained && inbox().getResource(EFFECT_NAME_BACKFILL)
                        .hasLiteral(field("effectComplete"),true))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                candidate.addLiteral(field("effectTechnicalName"),name)
                        .addLiteral(field("effectTechnicalNameDigest"),digest);
            }
        }
        var targetEntries = evidence.getAsJsonObject("identity").getAsJsonArray("targets");
        var targetRevisions = new TreeSet<String>();
        var revisionLinks = row.listProperties(field("effectOfferingRevision"));
        try {
            while (revisionLinks.hasNext()) {
                budget.examine();
                var target = revisionLinks.next().getObject();
                if (!target.isURIResource()) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                targetRevisions.add(target.asResource().getURI());
            }
        } finally { revisionLinks.close(); }
        for (var revision : targetRevisions) {
            budget.examine();
            String canonical = effectRelationship(row,revision,"capability/realizesCapability",budget);
            String edition = null;
            for (var item : targetEntries) {
                budget.examine();
                var target = item.getAsJsonObject();
                if (!"CAPABILITY".equals(target.get("category").getAsString())
                        || !canonical.equals(target.get("canonical").getAsString())) continue;
                String found = target.get("edition").getAsString();
                if (edition != null && !edition.equals(found))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                edition = found;
            }
            if (edition == null) continue;
            var candidate = orderCandidate(revision);
            String joined = canonical.length()+":"+canonical+edition.length()+":"+edition;
            String digest = sha256Bytes(joined.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (candidate.hasProperty(field("effectCapabilityTarget"))) {
                if (!retained || !canonical.equals(value(candidate,"effectCapabilityTarget"))
                        || !edition.equals(value(candidate,"effectCapabilityEdition"))
                        || !digest.equals(value(candidate,"effectCapabilityTargetDigest")))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            } else {
                if (retained && inbox().getResource(EFFECT_NAME_BACKFILL)
                        .hasLiteral(field("effectComplete"),true))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                candidate.addLiteral(field("effectCapabilityTarget"),canonical)
                        .addLiteral(field("effectCapabilityEdition"),edition)
                        .addLiteral(field("effectCapabilityTargetDigest"),digest);
            }
        }
    }

    private static String operationName(String origin,com.google.gson.JsonObject operation) {
        if ("OPENAPI".equals(origin)) return stringProperty(operation,"summary","operationId");
        if ("MCP".equals(origin)) {
            String title = stringProperty(operation,"title");
            if (title == null && operation.has("annotations") && operation.get("annotations").isJsonObject())
                title = stringProperty(operation.getAsJsonObject("annotations"),"title");
            return title == null ? stringProperty(operation,"name") : title;
        }
        return "A2A".equals(origin) ? stringProperty(operation,"name") : null;
    }

    private static String stringProperty(com.google.gson.JsonObject object,String... fields) {
        for (String field : fields)
            if (object.has(field) && object.get(field).isJsonPrimitive()
                    && object.getAsJsonPrimitive(field).isString()) {
                String value = object.get(field).getAsString();
                if (!value.isBlank()) return value;
            }
        return null;
    }

    private static String sha256Bytes(byte[] bytes) {
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 unavailable",unavailable);
        }
    }

    private Set<String> indexedSubjects(Resource row,String predicate,ProviderReadBudget budget) {
        var subjects = new TreeSet<String>();
        var values = row.listProperties(field(predicate));
        try {
            while (values.hasNext()) {
                budget.examine();
                var value = values.next().getObject();
                if (!value.isURIResource() || !subjects.add(value.asResource().getURI()))
                    throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            }
        } finally { values.close(); }
        return subjects;
    }

    private static String subjectDigest(Set<String> subjects) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            for (String subject : subjects) {
                byte[] bytes = subject.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                digest.update(java.nio.ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 unavailable",unavailable);
        }
    }

    private Set<String> effectMembership(UUID snapshot, ProviderReadBudget budget) {
        var resource = index().getResource(INTERNAL + snapshot);
        budget.examine();
        if (!resource.hasProperty(field("created"))) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        var graphs = new HashSet<String>();
        var members = resource.listProperties(field("active"));
        try {
            while (members.hasNext()) {
                budget.examine();
                String graph = members.next().getString();
                descriptor(graph);
                if (!dataset.containsNamedModel(graph)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                graphs.add(graph);
            }
        } finally { members.close(); }
        return graphs;
    }

    private void verifyRetainedEffect(Decision effect, Resource effectRow, Set<String> changed, Set<String> members,
            ProviderReadBudget budget) {
        budget.examine();
        var receipt = effect.registration();
        if (receipt == null) throw new IllegalStateException("JOURNAL_EFFECT_MISSING_RECEIPT");
        var envelope = envelopeInTransaction(receipt)
                .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_MISSING_RECEIPT"));
        var publication = decision(receipt).filter(event -> "PUBLISHED".equals(event.state()))
                .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_MISSING_PUBLICATION"));
        if ("WITHDRAWN".equals(effect.state())) {
            verifyWithdrawalPredecessor(effectRow,publication,budget);
            var subjects = new TreeSet<String>();
            for (String graph : changed) {
                var triples = dataset.getNamedModel(graph).getGraph().find();
                try {
                    while (triples.hasNext()) {
                        budget.examine();
                        var subject = triples.next().getSubject();
                        if (subject.isURI()) subjects.add(subject.getURI());
                    }
                } finally { triples.close(); }
            }
            if (!Objects.equals(publication.plan(),effect.plan()) || subjects.isEmpty()
                    || !effect.evidence().endsWith(" " + String.join(" ",subjects)))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            return;
        }
        if (!publication.equals(effect)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        var definitions = new TreeMap<String,Model>();
        String expected;
        var confirmation = confirmationInTransaction(receipt);
        if (confirmation.isPresent() && effect.evidence().equals(confirmation.get().id().toString())) {
            var confirmed = confirmation.get();
            var qualified = qualificationInTransaction(receipt)
                    .orElseThrow(() -> new IllegalStateException("JOURNAL_EFFECT_MISSING_QUALIFICATION"));
            if (!confirmed.registration().equals(receipt) || !confirmed.qualification().equals(qualified.id())
                    || !confirmed.packetDigest().equals(qualified.packetDigest())
                    || !confirmed.packetDigest().equals(envelope.digest()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            expected = confirmed.publicationDigest();
            var compiled = com.google.gson.JsonParser.parseString(qualified.evidence()).getAsJsonObject()
                    .getAsJsonObject("publication");
            if (compiled == null) throw new IllegalStateException("JOURNAL_EFFECT_MISSING_QUALIFICATION");
            byte[] triples = compiled.get("triples").getAsString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if (!technicalDigest(triples).equals(compiled.get("digest").getAsString()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var model = ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(model,new java.io.ByteArrayInputStream(triples),
                        org.apache.jena.riot.Lang.NTRIPLES);
                var statements = model.listStatements();
                try {
                    while (statements.hasNext()) {
                        budget.examine();
                        String iri = statements.next().getSubject().getURI();
                        if (iri == null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        String graph = definitionGraph(iri);
                        if (!members.contains(graph)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        definitions.putIfAbsent(graph,dataset.getNamedModel(graph));
                    }
                } finally { statements.close(); }
            } finally { model.close(); }
            if (!definitions.keySet().containsAll(changed)) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
        } else {
            var approval = referencedDecision(effect);
            var validation = referencedDecision(approval);
            if (!"APPROVED".equals(approval.state()) || !receipt.equals(approval.registration())
                    || !"VALIDATED".equals(validation.state()) || !receipt.equals(validation.registration())
                    || !Objects.equals(effect.base(),approval.base()) || !Objects.equals(effect.plan(),approval.plan())
                    || !Objects.equals(approval.base(),validation.base()) || !Objects.equals(approval.plan(),validation.plan())
                    || !Objects.equals(effect.policy(),approval.policy()) || !Objects.equals(approval.policy(),validation.policy()))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            expected = value(event(approval.id()),"effectDigest");
            if (!expected.equals(value(event(validation.id()),"effectDigest")))
                throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            for (String graph : changed) definitions.put(graph,dataset.getNamedModel(graph));
        }
        for (var definition : definitions.values()) {
            var triples = definition.getGraph().find();
            try { while (triples.hasNext()) { budget.examine(); triples.next(); } }
            finally { triples.close(); }
        }
        if (!expected.equals(effectDigest(definitions))) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
    }

    private void verifyWithdrawalPredecessor(Resource withdrawal, Decision publication, ProviderReadBudget budget) {
        var previous = withdrawal.getProperty(field("previous"));
        while (previous != null) {
            budget.examine();
            var row = previous.getResource();
            var event = JSON.fromJson(value(row,"decision"),Decision.class);
            if (event.equals(publication)) return;
            if (!event.registration().equals(publication.registration()) || "WITHDRAWN".equals(event.state())) break;
            previous = row.getProperty(field("previous"));
        }
        throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
    }

    /** Deterministic immutable definition graph used by Registry publication. */
    public static String definitionGraph(String iri) {
        return GRAPH + "assertions:r-" + technicalDigest(iri.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Override public List<UUID> publishedTechnicalRegistrations(Set<String> sources, int maximum, long deadline) {
        if (sources.size() > 256 || maximum < 1 || maximum > 256)
            throw new IllegalArgumentException("DISCOVERY_LIMIT");
        return transaction(false, () -> {
            var result = new TreeSet<UUID>();
            int inspected = 0;
            for (String source : sources) {
                if (!configuration.importSources().containsKey(source)) continue;
                if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                var row = publishedSourceIndex(source);
                var identity = row.getProperty(field("sourceResource"));
                if (identity == null) {
                    // Pre-index installations retain immutable technical receipts. The bounded
                    // read fallback preserves their publication visibility after an upgrade.
                    var receipts = inbox().listResourcesWithProperty(field("received"));
                    try {
                        while (receipts.hasNext()) {
                            if (++inspected > 10000 || System.nanoTime() >= deadline)
                                throw new IllegalStateException("DISCOVERY_TIMEOUT");
                            var iri = receipts.next().getURI();
                            String prefix = INBOX + ":technical:";
                            if (!iri.startsWith(prefix)) continue;
                            UUID id = UUID.fromString(iri.substring(prefix.length()));
                            if (readTechnical(id).filter(pending -> source.equals(pending.registration().resource())).isPresent()
                                    && activeTechnicalPublication(id)) {
                                result.add(id);
                                if (result.size() > maximum) throw new IllegalStateException("DISCOVERY_LIMIT");
                            }
                        }
                    } finally { receipts.close(); }
                    continue;
                }
                if (!source.equals(identity.getString())) throw new IllegalStateException("SOURCE_INDEX_CONFLICT");
                var links = row.listProperties(field("registration"));
                try {
                    while (links.hasNext()) {
                        if (++inspected > 1024 || System.nanoTime() >= deadline)
                            throw new IllegalStateException("DISCOVERY_LIMIT");
                        UUID id = UUID.fromString(links.next().getString());
                        if (activeTechnicalPublication(id)) {
                            result.add(id);
                            if (result.size() > maximum) throw new IllegalStateException("DISCOVERY_LIMIT");
                        }
                    }
                } finally { links.close(); }
            }
            return List.copyOf(result);
        });
    }

    private boolean activeTechnicalPublication(UUID id) {
        var published = decision(id).filter(value -> value.state().equals("PUBLISHED")
                && !value.actor().equals("REUSED_CONFIRMATION")
                && publicationNotWithdrawn(id, value));
        return published.isPresent() && qualificationInTransaction(id)
                .filter(qualification -> readTechnical(id)
                        .filter(technical -> qualification.packetDigest().equals(technical.registration().digest()))
                        .isPresent() && confirmationInTransaction(id)
                        .filter(confirmation -> published.get().evidence().equals(confirmation.id().toString())
                                && confirmation.qualification().equals(qualification.id())).isPresent())
                .isPresent();
    }

    private boolean activeQualifiedPublication(UUID id) {
        var published = decision(id).filter(value -> value.state().equals("PUBLISHED")
                && !value.actor().equals("REUSED_CONFIRMATION")
                && publicationNotWithdrawn(id, value));
        if (published.isEmpty()) return false;
        var qualification = qualificationInTransaction(id);
        var confirmation = confirmationInTransaction(id);
        if (qualification.isEmpty() || confirmation.isEmpty()
                || !published.get().evidence().equals(confirmation.get().id().toString())
                || !confirmation.get().qualification().equals(qualification.get().id())) return false;
        var technical = readTechnical(id);
        if (technical.isPresent()) return qualification.get().packetDigest().equals(technical.get().registration().digest());
        return readPending(id).filter(row -> row.packet().intent() == null
                && qualification.get().packetDigest().equals(row.packet().digest())
                && row.packet().digest().equals(technicalDigest(java.util.Base64.getDecoder()
                        .decode(row.packet().payloadBase64())))).isPresent();
    }

    @Override public Set<String> activePublicationMembers(UUID id, UUID snapshot) {
        return transaction(false, () -> {
            var published = decision(id).orElseThrow();
            if (!activeQualifiedPublication(id)) return Set.of();
            var qualification = qualificationInTransaction(id).orElseThrow();
            var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
            var publication = evidence.getAsJsonObject("publication");
            if (publication == null || !publication.has("triples") || !publication.has("digest")) return Set.of();
            byte[] bytes = publication.get("triples").getAsString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if (!publication.get("digest").getAsString().equals(technicalDigest(bytes))) return Set.of();
            var compiled = ModelFactory.createDefaultModel();
            try {
                org.apache.jena.riot.RDFDataMgr.read(compiled, new java.io.ByteArrayInputStream(bytes),
                        org.apache.jena.riot.Lang.NTRIPLES);
                var active = load(snapshot).active();
                var provenance = load(published.snapshot()).active();
                var result = new TreeSet<String>();
                for (String iri : definedSubjects(compiled)) {
                    var graphs = activeGraphsFor(iri, active);
                    if (graphs.size() != 1 || !provenance.contains(graphs.getFirst())) continue;
                    var expected = compiled.listStatements(compiled.getResource(iri), null, (RDFNode)null).toSet();
                    var definition = dataset.getNamedModel(graphs.getFirst());
                    if (definition.listStatements(definition.getResource(iri), null, (RDFNode)null)
                            .toSet().equals(expected)) result.add(iri);
                }
                return Set.copyOf(result);
            } finally { compiled.close(); }
        });
    }

    @Override public Optional<UUID> nativeOfferingRegistration(String offering) {
        return transaction(false, () -> nativeOfferingOriginal(offering));
    }

    private Optional<UUID> nativeOfferingOriginal(String offering) {
        var row = nativeOfferingIndex(offering);
        var identity = row.getProperty(field("offering"));
        if (identity == null) return Optional.empty();
        if (!offering.equals(identity.getString())) throw new IllegalStateException("OFFERING_INDEX_CONFLICT");
        return Optional.of(UUID.fromString(row.getRequiredProperty(field("registration")).getString()));
    }

    @Override public Optional<Set<String>> activeNativeOriginal(UUID base, Set<String> affected,
            Model assertions, String packetDigest) {
        return stableNativeTransaction(false, assertions,
                stable -> nativeOriginal(base, affected, stable, packetDigest));
    }

    private <T> T stableNativeTransaction(boolean write, Model borrowed,
            java.util.function.Function<Model,T> work) {
        var stable = ModelFactory.createDefaultModel().add(borrowed);
        boolean transferred = false;
        try {
            return transaction(write, () -> work.apply(stable),
                    System.nanoTime() + PersistenceExecution.WAIT_NANOS, stable::close, false);
        } catch (RuntimeException failure) {
            transferred = failure.getCause() instanceof java.util.concurrent.TimeoutException
                    && Set.of("PERSISTENCE_DEADLINE_CANCELLED", "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN")
                            .contains(failure.getMessage())
                    || failure.getCause() instanceof InterruptedException
                    && Set.of("PERSISTENCE_CALLER_INTERRUPTED_CANCELLED", "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN")
                            .contains(failure.getMessage());
            throw failure;
        } finally {
            if (!transferred) stable.close();
        }
    }

    private Optional<Set<String>> nativeOriginal(UUID base, Set<String> affected,
            Model assertions, String packetDigest) {
        requireBase(base);
        var realization = assertions.getProperty("https://karabakom.org/karabakom/ontology/capability/realizesCapability");
        var offerings = assertions.listSubjectsWithProperty(realization).toList();
        if (offerings.isEmpty()) return Optional.empty();
        UUID original = null;
        for (var offering : offerings) {
            var indexed = nativeOfferingOriginal(offering.getURI()).orElse(null);
            if (indexed == null) return Optional.empty();
            if (original != null && !original.equals(indexed)) return Optional.empty();
            original = indexed;
        }
        var packet = readPending(original).orElseThrow().packet();
        if (packet.intent() != null || !packet.digest().equals(packetDigest)
                || !packet.digest().equals(technicalDigest(java.util.Base64.getDecoder().decode(packet.payloadBase64()))))
            throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
        var published = decision(original).orElseThrow();
        var confirmation = confirmationInTransaction(original).orElseThrow();
        var qualification = qualificationInTransaction(original).orElseThrow();
        if (!"PUBLISHED".equals(published.state())
                || !published.evidence().equals(confirmation.id().toString())
                || !confirmation.qualification().equals(qualification.id())
                || !publicationNotWithdrawn(original, published)) return Optional.empty();
        var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
        var effect = evidence.getAsJsonObject("publication");
        if (effect == null || !effect.has("triples") || !effect.has("digest"))
            throw new IllegalStateException("QUALIFICATION_STALE");
        byte[] bytes = effect.get("triples").getAsString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (!effect.get("digest").getAsString().equals(technicalDigest(bytes)))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var compiled = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(compiled, new java.io.ByteArrayInputStream(bytes),
                    org.apache.jena.riot.Lang.NTRIPLES);
            var active = load(base).active();
            var provenance = load(published.snapshot()).active();
            var publishedSubjects = definitionScope(compiled);
            var matched = new TreeSet<String>();
            for (String iri : publishedSubjects) {
                var expected = compiled.listStatements(compiled.getResource(iri), null, (RDFNode)null).toSet();
                var graphs = activeGraphsFor(iri, active);
                if (graphs.isEmpty()) return Optional.empty();
                if (graphs.size() != 1 || !provenance.contains(graphs.getFirst()))
                    throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
                var definition = dataset.getNamedModel(graphs.getFirst());
                if (!definition.listStatements(definition.getResource(iri), null, (RDFNode)null)
                        .toSet().equals(expected))
                    throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
                matched.add(iri);
            }
            for (String iri : affected) {
                if (matched.contains(iri)) continue;
                if (!activeGraphsFor(iri, active).isEmpty())
                    throw new IllegalArgumentException("IMMUTABLE_REVISION_CONFLICT");
            }
            return Optional.of(Set.copyOf(matched));
        } finally { compiled.close(); }
    }

    private List<String> activeGraphsFor(String iri, Set<String> active) {
        var matches = new TreeSet<String>();
        var iter = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.NodeFactory.createURI(iri), org.apache.jena.graph.Node.ANY,
                org.apache.jena.graph.Node.ANY);
        try {
            int visited = 0;
            while (iter.hasNext()) {
                if (++visited > 1024) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                var graph = iter.next().getGraph();
                if (graph.isURI() && active.contains(graph.getURI())) matches.add(graph.getURI());
                if (matches.size() > 2) throw new IllegalArgumentException("AMBIGUOUS_DEFINITION");
            }
        } finally { org.apache.jena.atlas.iterator.Iter.close(iter); }
        return List.copyOf(matches);
    }

    private static boolean matchesNativePacket(Packet packet, Model assertions) {
        byte[] bytes = java.util.Base64.getDecoder().decode(packet.payloadBase64());
        if (!packet.digest().equals(technicalDigest(bytes))) return false;
        var parsed = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFParser.source(new java.io.ByteArrayInputStream(bytes))
                    .lang(org.apache.jena.riot.Lang.NQUADS).strict(true)
                    .resolveURIs(false).canonicalValues(false)
                    .errorHandler(org.apache.jena.riot.system.ErrorHandlerFactory.errorHandlerStrictNoLogging)
                    .parse(new org.apache.jena.riot.system.StreamRDFBase() {
                        @Override public void quad(org.apache.jena.sparql.core.Quad quad) {
                            parsed.getGraph().add(quad.asTriple());
                        }
                    });
            return parsed.isIsomorphicWith(assertions);
        } finally { parsed.close(); }
    }

    private boolean publicationNotWithdrawn(UUID registration, Decision published) {
        if (supersededInTransaction(registration)) return false;
        var link = workflow(registration).getProperty(field("lastEvent"));
        for (int inspected = 0; link != null && inspected < 1024; inspected++) {
            var event = link.getResource();
            var decision = JSON.fromJson(value(event, "decision"), Decision.class);
            if (decision.id().equals(published.id())) return true;
            if ("WITHDRAWN".equals(decision.state())) return false;
            link = event.getProperty(field("previous"));
        }
        return false;
    }

    private static Set<String> contractIdentities(Qualification qualification) {
        var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
        var publication = evidence.getAsJsonObject("publication");
        if (publication == null || !publication.has("triples") || !publication.has("digest"))
            throw new IllegalStateException("QUALIFICATION_STALE");
        var triples = publication.get("triples").getAsString();
        if (!publication.get("digest").getAsString().equals(technicalDigest(
                triples.getBytes(java.nio.charset.StandardCharsets.UTF_8))))
            throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        var model = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(model, new java.io.ByteArrayInputStream(
                    triples.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    org.apache.jena.riot.Lang.NTRIPLES);
            var commits = model.getProperty("https://karabakom.org/karabakom/ontology/capability/commitsToContractRevision");
            var versionOf = model.getProperty("https://karabakom.org/karabakom/ontology/core/isVersionOf");
            var identities = new TreeSet<String>();
            for (var revision : model.listObjectsOfProperty(commits).toList()) {
                if (!revision.isURIResource()) throw new IllegalStateException("QUALIFICATION_STALE");
                var stable = model.listObjectsOfProperty(revision.asResource(), versionOf).toList();
                if (stable.size() != 1 || !stable.getFirst().isURIResource())
                    throw new IllegalStateException("QUALIFICATION_STALE");
                identities.add(stable.getFirst().asResource().getURI());
            }
            if (identities.isEmpty()) throw new IllegalStateException("QUALIFICATION_STALE");
            return Set.copyOf(identities);
        } finally { model.close(); }
    }

    private boolean supersededInTransaction(UUID registration) {
        var link = workflow(registration).getProperty(field("supersededBy"));
        if (link == null) return false;
        var successor = JSON.fromJson(value(link.getResource(), "decision"), Decision.class);
        var confirmed = confirmationInTransaction(successor.registration()).orElseThrow(() ->
                new IllegalStateException("SUPERSESSION_INCONSISTENT"));
        var predecessor = decision(registration).orElseThrow(() ->
                new IllegalStateException("SUPERSESSION_INCONSISTENT"));
        if (!"PUBLISHED".equals(successor.state())
                || !successor.evidence().equals(confirmed.id().toString())
                || !registration.equals(confirmed.replacesRegistration())
                || !predecessor.id().equals(confirmed.replacesPublication()))
            throw new IllegalStateException("SUPERSESSION_INCONSISTENT");
        return true;
    }

    private boolean hasOfferingEffect(Decision publication) {
        if (!"PUBLISHED".equals(publication.state()) || "REUSED_CONFIRMATION".equals(publication.actor())
                || publication.snapshot() == null || publication.snapshot().equals(publication.base())) return false;
        return event(publication.id()).hasProperty(field("effectOfferingRevision"));
    }

    @Override public boolean superseded(UUID registration) {
        return transaction(false, () -> supersededInTransaction(registration));
    }

    @Override public boolean superseded(UUID registration, long deadline) {
        return transaction(false, () -> supersededInTransaction(registration), deadline);
    }

    /** Bounded Providers projection check against the same immutable successor marker. */
    public boolean superseded(UUID registration, ProviderReadBudget budget) {
        budget.examine();
        return transaction(false,() -> supersededInTransaction(registration),budget);
    }

    private boolean publicationEffectActive(Qualification qualification, Decision published, Snapshot snapshot) {
        if (!publicationNotWithdrawn(published.registration(), published)) return false;
        var provenance = load(published.snapshot()).active();
        var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
        var publication = evidence.getAsJsonObject("publication");
        if (publication == null || !publication.has("triples") || !publication.has("digest")) return false;
        byte[] bytes = publication.get("triples").getAsString()
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (!publication.get("digest").getAsString().equals(technicalDigest(bytes))) return false;
        var model = ModelFactory.createDefaultModel();
        try {
            org.apache.jena.riot.RDFDataMgr.read(model, new java.io.ByteArrayInputStream(bytes),
                    org.apache.jena.riot.Lang.NTRIPLES);
            var subjects = definedSubjects(model);
            if (subjects.isEmpty() || subjects.size() > 512) return false;
            for (String reference : definitionScope(model)) {
                if (subjects.contains(reference)) continue;
                var graphs = activeGraphsFor(reference, snapshot.active());
                if (graphs.size() != 1 || !provenance.contains(graphs.getFirst())) return false;
            }
            for (String iri : subjects) {
                var expected = model.listStatements(model.getResource(iri), null, (RDFNode)null).toSet();
                var graphs = activeGraphsFor(iri, snapshot.active());
                if (graphs.size() != 1 || !provenance.contains(graphs.getFirst())) return false;
                var definition = dataset.getNamedModel(graphs.getFirst());
                if (!definition.listStatements(definition.getResource(iri), null, (RDFNode)null)
                        .toSet().equals(expected)) return false;
            }
            return true;
        } finally { model.close(); }
    }

    @Override public Decision validateEquivalentNative(UUID registration, UUID base, Set<String> affected,
            Model assertions, String actor, String policy, Runnable authorize) {
        return stableNativeTransaction(true, assertions, stable -> {
            var packet = readPending(registration).orElseThrow().packet();
            if (packet.intent() != null || nativeOriginal(base, affected, stable,
                    packet.digest()).isEmpty()) throw new IllegalStateException("QUALIFICATION_STALE");
            if (!matchesNativePacket(packet, stable))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            var realization = stable.getProperty("https://karabakom.org/karabakom/ontology/capability/realizesCapability");
            var offering = stable.listSubjectsWithProperty(realization).toList().getFirst().getURI();
            var original = nativeOfferingOriginal(offering).orElseThrow();
            var priorPacket = readPending(original).orElseThrow().packet();
            if (!packet.issuer().equals(priorPacket.issuer())
                    || !packet.provider().equals(priorPacket.provider()))
                throw new IllegalStateException("QUALIFICATION_STALE");
            var previous = decision(registration);
            if (previous.isPresent() && "VALIDATED".equals(previous.get().state())
                    && base.equals(previous.get().base()) && policy.equals(previous.get().policy())) {
                authorize.run();
                return previous.get();
            }
            openWorkflow(registration, base);
            return append(registration, "VALIDATED", base, null, packet.digest(), actor, policy,
                    "EXACT_ACTIVE_NATIVE_ORIGINAL", authorize);
        });
    }

    private void sealSupplements(TechnicalRegistration registration, Qualification qualification) {
        if (!Set.of("A2A", "MCP").contains(registration.origin())) return;
        var evidence = com.google.gson.JsonParser.parseString(qualification.evidence()).getAsJsonObject();
        var expected = new HashMap<String,String>();
        var selector = workflow(qualification.registration()).getProperty(field("reviewSelector"));
        String selected = null;
        for (var assessment : evidence.getAsJsonObject("assessments").entrySet()) {
            var metadata = assessment.getValue().getAsJsonObject().getAsJsonObject("contract")
                    .getAsJsonObject("technical");
            var document = com.google.gson.JsonParser.parseString(metadata.get("contractJson").getAsString());
            for (var entry : document.getAsJsonObject().getAsJsonObject("operations").entrySet()) {
                var op = entry.getValue().getAsJsonObject();
                String target = registration.origin().equals("A2A") ? "advertisedSkillId" : "name";
                if (selector != null) {
                    if (selected != null || !entry.getKey().equals(selector.getString()))
                        throw new IllegalStateException("QUALIFICATION_STALE");
                    selected = op.has(target) ? op.get(target).getAsString() : entry.getKey();
                }
                if (op.has("supplementDigest")) {
                    expected.put(op.get(target).getAsString(), op.get("supplementDigest").getAsString());
                }
            }
        }
        acquisition.sealSupplements(JSON.toJson(List.of(registration.issuer(), registration.provider())),
                registration.source(), registration.attempt(), expected, selected);
    }

    @Override public Decision reusePublishedTechnical(UUID registration, UUID original, UUID expectedHead,
            Runnable authorize) {
        return transaction(true, () -> {
            requireBase(expectedHead);
            requireNotRejected(registration);
            if (registration.equals(original)) throw new IllegalStateException("QUALIFICATION_STALE");
            var incomingTechnical = readTechnical(registration);
            var retainedTechnical = readTechnical(original);
            if (incomingTechnical.isPresent() != retainedTechnical.isPresent())
                throw new IllegalStateException("QUALIFICATION_STALE");
            if (incomingTechnical.isPresent()) {
                var incoming = incomingTechnical.get().registration();
                var retained = retainedTechnical.orElseThrow().registration();
                verifyTechnical(incoming);
                verifyTechnical(retained);
                if (!incoming.issuer().equals(retained.issuer())
                        || !incoming.client().equals(retained.client())
                        || !incoming.subject().equals(retained.subject())
                        || !incoming.resource().equals(retained.resource())
                        || !incoming.source().equals(retained.source())
                        || !incoming.provider().equals(retained.provider())
                        || !incoming.configuration().equals(retained.configuration())
                        || !incoming.revision().equals(retained.revision())
                        || !incoming.digest().equals(retained.digest())
                        || !incoming.composition().equals(retained.composition()))
                    throw new IllegalStateException("QUALIFICATION_STALE");
            } else {
                var incoming = readPending(registration).orElseThrow().packet();
                var retained = readPending(original).orElseThrow().packet();
                if (incoming.intent() != null || retained.intent() != null
                        || !incoming.client().equals(retained.client())
                        || !incoming.subject().equals(retained.subject())
                        || !incoming.issuer().equals(retained.issuer())
                        || !incoming.provider().equals(retained.provider())
                        || !incoming.digest().equals(retained.digest())
                        || !incoming.composition().equals(retained.composition())
                        || !incoming.digest().equals(technicalDigest(java.util.Base64.getDecoder().decode(
                                incoming.payloadBase64()))))
                    throw new IllegalStateException("QUALIFICATION_STALE");
            }
            var current = qualificationInTransaction(registration).orElseThrow();
            if (previouslyRejected(current, new ProviderReadBudget()) || intent(registration).isPresent())
                throw new IllegalStateException("TERMINAL_REGISTRATION");
            var prior = qualificationInTransaction(original).orElseThrow();
            var confirmation = confirmationInTransaction(original).orElseThrow();
            var published = decision(original).orElseThrow();
            if (!current.state().equals("PENDING_CONFIRMATION")
                    || !prior.state().equals("PENDING_CONFIRMATION")
                    || !confirmation.qualification().equals(prior.id())
                    || !published.state().equals("PUBLISHED")
                    || !published.evidence().equals(confirmation.id().toString())
                    || !current.policy().equals(prior.policy()))
                throw new IllegalStateException("CONFIRMATION_STALE");
            if (!publicationEffectActive(prior, published, load(expectedHead)))
                throw new IllegalStateException("CONFIRMATION_STALE");
            var currentEvidence = com.google.gson.JsonParser.parseString(current.evidence()).getAsJsonObject();
            var priorEvidence = com.google.gson.JsonParser.parseString(prior.evidence()).getAsJsonObject();
            var currentIdentity = currentEvidence.getAsJsonObject("identity");
            var priorIdentity = priorEvidence.getAsJsonObject("identity");
            if (!currentIdentity.get("targets").equals(priorIdentity.get("targets"))
                    || !currentIdentity.get("contracts").equals(priorIdentity.get("contracts"))
                    || !currentIdentity.get("scope").equals(priorIdentity.get("scope"))
                    || !currentEvidence.getAsJsonObject("publication").get("digest").equals(
                            priorEvidence.getAsJsonObject("publication").get("digest")))
                throw new IllegalStateException("ASSOCIATION_CHANGED");
            var existing = decision(registration);
            if (existing.isPresent()) {
                if (existing.get().state().equals("PUBLISHED")) {
                    if (!existing.get().evidence().equals(confirmation.id().toString())
                            || !publicationNotWithdrawn(registration, existing.get()))
                        throw new IllegalStateException("PLAN_MISMATCH");
                    authorize.run();
                    return existing.get();
                }
                if (incomingTechnical.isPresent() || !existing.get().state().equals("VALIDATED")
                        || !existing.get().base().equals(expectedHead)
                        || !existing.get().policy().equals(current.policy())
                        || !existing.get().plan().equals(current.packetDigest())
                        || !existing.get().evidence().equals("EXACT_ACTIVE_NATIVE_ORIGINAL"))
                    throw new IllegalStateException("PLAN_MISMATCH");
            }
            incomingTechnical.ifPresent(entry -> sealSupplements(entry.registration(), current));
            var inherited = workflow(original).getRequiredProperty(field("confirmation")).getResource();
            workflow(registration).removeAll(field("confirmation"))
                    .addProperty(field("confirmation"), inherited);
            return append(registration, "PUBLISHED", expectedHead, expectedHead,
                    confirmation.id().toString(), "REUSED_CONFIRMATION", current.policy(),
                    confirmation.id().toString(), authorize);
        });
    }

    @Override public List<UUID> unpublishedNativeConfirmations(int limit) {
        if (limit < 1 || limit > 64) throw new IllegalArgumentException("INVALID_LIMIT");
        return transaction(true, () -> {
            var pending = new TreeSet<UUID>();
            var workflows = inbox().listSubjectsWithProperty(field("confirmation"));
            long started = System.nanoTime();
            try {
                while (workflows.hasNext()) {
                    if (pending.size() >= 10000 || System.nanoTime() - started > 2_000_000_000L)
                        throw new IllegalStateException("RECONCILIATION_LIMIT");
                    var row = workflows.next();
                    String uri = row.getURI();
                    if (uri == null || !uri.startsWith(INBOX + ":workflow:")) continue;
                    var id = UUID.fromString(uri.substring((INBOX + ":workflow:").length()));
                    if (decision(id).filter(value -> value.state().equals("PUBLISHED")).isEmpty())
                        pending.add(id);
                }
            } finally { workflows.close(); }
            if (pending.isEmpty()) return List.of();
            var reconciliation = inbox().getResource(INBOX + ":native-reconciliation");
            var cursor = reconciliation.getProperty(field("nativeReconcileCursor"));
            UUID after = cursor == null ? null : UUID.fromString(cursor.getString());
            var page = new ArrayList<UUID>(limit);
            var following = after == null ? pending : pending.tailSet(after, false);
            for (UUID id : following) {
                if (page.size() == limit) break;
                page.add(id);
            }
            if (page.size() < limit && after != null) {
                for (UUID id : pending.headSet(after, true)) {
                    if (page.size() == limit) break;
                    page.add(id);
                }
            }
            reconciliation.removeAll(field("nativeReconcileCursor"))
                    .addProperty(field("nativeReconcileCursor"), page.getLast().toString());
            return List.copyOf(page);
        });
    }

    @Override public Confirmation confirmNative(UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, UUID expectedHead,
            String reviewerIssuer, String reviewerClient, String reviewerSubject,
            Model assertions, Map<String,Model> definitions, Runnable authorize) {
        return confirmReplacing(registration, qualification, associationDigest, packetDigest, composition,
                policy, expectedHead, reviewerIssuer, reviewerClient, reviewerSubject,
                null, null, assertions, definitions, authorize);
    }

    @Override public Confirmation confirmReplacing(UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, UUID expectedHead,
            String reviewerIssuer, String reviewerClient, String reviewerSubject,
            UUID predecessorRegistration, UUID predecessorPublication,
            Model assertions, Map<String,Model> definitions, Runnable authorize) {
        return confirmDecision(registration,qualification,associationDigest,packetDigest,composition,policy,
                expectedHead,reviewerIssuer,reviewerClient,reviewerSubject,predecessorRegistration,
                predecessorPublication,null,assertions,definitions,authorize);
    }

    @Override public Confirmation confirmDecision(UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, UUID expectedHead,
            String reviewerIssuer, String reviewerClient, String reviewerSubject,
            UUID predecessorRegistration, UUID predecessorPublication, ApprovalAudit audit,
            Model assertions, Map<String,Model> definitions, Runnable authorize) {
        if (!associationDigest.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("INVALID_ASSOCIATION");
        if ((predecessorRegistration == null) != (predecessorPublication == null))
            throw new IllegalArgumentException("INVALID_SUPERSESSION_INTENT");
        var inputs = Map.copyOf(definitions);
        return transaction(true, () -> {
            var admitted = envelopeInTransaction(registration).orElseThrow();
            var q = qualificationInTransaction(registration).orElseThrow();
            requireNotRejected(registration);
            var previous = confirmationInTransaction(registration);
            if (previous.isEmpty()) {
                var budget = new ProviderReadBudget();
                if (previouslyRejected(q,budget)) throw new IllegalStateException("TERMINAL_REGISTRATION");
                if (needsIntent(registration,budget)) throw new IllegalStateException("PUBLICATION_INTENT_REQUIRED");
                checkIntent(registration);
            }
            if (registration.equals(predecessorRegistration)) throw new IllegalArgumentException("SELF_SUPERSESSION");
            var declaration = intent(registration);
            boolean replacing = declaration.filter(i -> i.effect().equals("REPLACE")).isPresent();
            // An already confirmed pre-upgrade replacement carries its own immutable intent.
            if (previous.isEmpty() && (!Objects.equals(predecessorRegistration, replacing ? declaration.get().predecessorRegistration() : null)
                    || !Objects.equals(predecessorPublication, replacing ? declaration.get().predecessorPublication() : null)))
                throw new IllegalStateException("STALE_PREDECESSOR_PUBLICATION");
            if (!q.id().equals(qualification) || !q.state().equals("PENDING_CONFIRMATION")
                    || !q.packetDigest().equals(packetDigest) || !admitted.digest().equals(packetDigest)
                    || !admitted.composition().equals(composition) || !q.policy().equals(policy))
                throw new IllegalStateException("QUALIFICATION_STALE");
            if (previous.isPresent() && previous.get().qualification().equals(qualification)
                    && previous.get().associationDigest().equals(associationDigest)) {
                if (!previous.get().reviewerIssuer().equals(reviewerIssuer)
                        || !previous.get().reviewerClient().equals(reviewerClient)
                        || !previous.get().reviewerSubject().equals(reviewerSubject))
                    throw new IllegalStateException("CONFIRMATION_CONFLICT");
                if (!Objects.equals(previous.get().replacesRegistration(), predecessorRegistration)
                        || !Objects.equals(previous.get().replacesPublication(), predecessorPublication))
                    throw new IllegalStateException("CONFIRMATION_CONFLICT");
                authorize.run();
                return previous.get();
            }
            if (previous.isPresent()) throw new IllegalStateException("CONFIRMATION_CONFLICT");
            requireBase(expectedHead);
            if (predecessorRegistration != null) {
                if (registration.equals(predecessorRegistration))
                    throw new IllegalArgumentException("SELF_SUPERSESSION");
                var predecessor = decision(predecessorRegistration).orElseThrow(() ->
                        new IllegalStateException("STALE_PREDECESSOR_PUBLICATION"));
                var predecessorEnvelope = envelopeInTransaction(predecessorRegistration).orElseThrow(() ->
                        new IllegalStateException("STALE_PREDECESSOR_PUBLICATION"));
                if (!predecessor.id().equals(predecessorPublication)
                        || !"PUBLISHED".equals(predecessor.state())
                        || !publicationNotWithdrawn(predecessorRegistration, predecessor)
                        || !hasOfferingEffect(predecessor)
                        || !admitted.provider().equals(predecessorEnvelope.provider())
                        || !admitted.origin().equals(predecessorEnvelope.origin()))
                    throw new IllegalStateException("STALE_PREDECESSOR_PUBLICATION");
                var incoming = readTechnical(registration);
                var retained = readTechnical(predecessorRegistration);
                if (incoming.isPresent() != retained.isPresent()
                        || incoming.isPresent() && !incoming.get().registration().resource()
                                .equals(retained.orElseThrow().registration().resource())
                        || !contractIdentities(q).equals(contractIdentities(
                                qualificationInTransaction(predecessorRegistration).orElseThrow())))
                    throw new IllegalStateException("SUPERSESSION_SOURCE_MISMATCH");
            }
            readPending(registration).ifPresent(nativeEntry ->
                    checkAdmissionKind(nativeEntry.packet(), definitionScope(assertions)));
            readTechnical(registration).ifPresent(technical -> checkGeneratedPublication(technical.registration(), assertions, definitions));
            checkRevisionKeys(assertions);
            var snapshot = load(expectedHead);
            requireCanonicalPins(q, snapshot);
            var pins = requiredPins(snapshot, assertions);
            validateCandidate(assertions, union(snapshot.active(), pins));
            readTechnical(registration).ifPresent(entry -> sealSupplements(entry.registration(), q));
            var live = currentApprovals();
            if (audit != null && (!live.revision().equals(audit.revision())
                    || !Objects.equals(declaration.orElse(null),audit.intent())))
                throw new IllegalStateException("APPROVAL_POLICY_CHANGED");
            boolean automatic = audit != null && "AUTOMATIC".equals(audit.mode());
            if (automatic != "application-approver".equals(reviewerClient)
                    || automatic && (!live.automaticApprovals()
                    || !workflow(registration).hasProperty(field("automaticQueue"),live.revision().toString())))
                throw new IllegalStateException("APPROVAL_POLICY_CHANGED");
            workflow(registration).removeAll(field("automaticQueue"));
            var result = new Confirmation(UUID.randomUUID(), registration, qualification, associationDigest,
                    packetDigest, composition, policy, effectDigest(inputs), expectedHead,
                    reviewerIssuer, reviewerClient, reviewerSubject, Instant.now().toString(),
                    predecessorRegistration, predecessorPublication,audit);
            var row = inbox().getResource(INBOX + ":confirmation:" + result.id());
            row.addProperty(field("record"), JSON.toJson(result));
            workflow(registration).removeAll(field("confirmation")).addProperty(field("confirmation"), row);
            append(registration, "CONFIRMED", expectedHead, null, associationDigest,
                    reviewerIssuer + " " + reviewerClient + " " + reviewerSubject, policy,
                    qualification.toString(), authorize);
            return result;
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true);
    }

    @Override public Decision publishConfirmedNative(UUID registration, UUID confirmation, UUID expectedHead,
            String retryIdentity, String actor, String policy, Model assertions,
            Map<String,Model> definitions, Runnable authorize) {
        var inputs = Map.copyOf(definitions);
        return transaction(true, () -> {
            var admitted = envelopeInTransaction(registration).orElseThrow();
            var q = qualificationInTransaction(registration).orElseThrow();
            requireNotRejected(registration);
            var human = confirmationInTransaction(registration).orElseThrow();
            if (!q.state().equals("PENDING_CONFIRMATION")
                    || !human.id().equals(confirmation) || !human.qualification().equals(q.id())
                    || !human.packetDigest().equals(admitted.digest()) || !human.policy().equals(policy)
                    || !human.composition().equals(admitted.composition())
                    || !human.publicationDigest().equals(effectDigest(inputs)))
                throw new IllegalStateException("CONFIRMATION_STALE");
            // A committed replacement has already retired its predecessor. Reauthorize the exact
            // retry before checking preconditions that only apply to a new publication.
            var previous = decision(registration);
            if (previous.isPresent() && previous.get().state().equals("PUBLISHED")) {
                authorize.run();
                if (!previous.get().plan().equals(retryIdentity))
                    throw new IllegalStateException("PLAN_MISMATCH");
                requireCanonicalPins(q, load(head()));
                return previous.get();
            }
            // Recovery may follow a withdrawal or supersession of a comparison-only publication.
            if (human.replacesRegistration() == null) checkIntent(registration);
            if (human.replacesRegistration() != null) {
                var predecessor = decision(human.replacesRegistration()).orElseThrow(() ->
                        new IllegalStateException("STALE_PREDECESSOR_PUBLICATION"));
                var predecessorEnvelope = envelopeInTransaction(human.replacesRegistration()).orElseThrow(() ->
                        new IllegalStateException("STALE_PREDECESSOR_PUBLICATION"));
                if (!predecessor.id().equals(human.replacesPublication())
                        || !"PUBLISHED".equals(predecessor.state())
                        || !publicationNotWithdrawn(human.replacesRegistration(), predecessor)
                        || !hasOfferingEffect(predecessor)
                        || !admitted.provider().equals(predecessorEnvelope.provider())
                        || !admitted.origin().equals(predecessorEnvelope.origin()))
                    throw new IllegalStateException("STALE_PREDECESSOR_PUBLICATION");
                if (!contractIdentities(q).equals(contractIdentities(
                        qualificationInTransaction(human.replacesRegistration()).orElseThrow())))
                    throw new IllegalStateException("SUPERSESSION_SOURCE_MISMATCH");
            }
            requireBase(expectedHead);
            readPending(registration).ifPresent(nativeEntry ->
                    checkAdmissionKind(nativeEntry.packet(), definitionScope(assertions)));
            readTechnical(registration).ifPresent(technical -> checkGeneratedPublication(technical.registration(), assertions, definitions));
            checkRevisionKeys(assertions);
            inputs.values().forEach(this::rejectReplacedReferences);
            var snapshot = load(expectedHead);
            requireCanonicalPins(q, snapshot);
            var pins = requiredPins(snapshot, assertions);
            validateCandidate(assertions, union(snapshot.active(), pins));
            var active = new TreeSet<>(snapshot.active());
            active.addAll(inputs.keySet());
            inputs.forEach(this::define);
            var empty = ModelFactory.createDefaultModel();
            try { validateCandidate(empty, union(active, pins)); }
            finally { empty.close(); }
            var committed = active.equals(snapshot.active()) && pins.equals(snapshot.references())
                    ? snapshot : publish(expectedHead, active, pins);
            var realization = assertions.getProperty("https://karabakom.org/karabakom/ontology/capability/realizesCapability");
            for (var offering : assertions.listSubjectsWithProperty(realization).toList()) {
                var row = nativeOfferingIndex(offering.getURI());
                var existing = row.getProperty(field("registration"));
                if (existing != null && !registration.toString().equals(existing.getString()))
                    throw new IllegalStateException("OFFERING_INDEX_CONFLICT");
                row.removeAll(field("offering")).addProperty(field("offering"), offering.getURI());
                row.removeAll(field("registration")).addProperty(field("registration"), registration.toString());
            }
            readTechnical(registration).ifPresent(technical -> {
                var source = technical.registration().resource();
                var row = publishedSourceIndex(source);
                var identity = row.getProperty(field("sourceResource"));
                if (identity != null && !source.equals(identity.getString()))
                    throw new IllegalStateException("SOURCE_INDEX_CONFLICT");
                if (identity == null) {
                    // First publication for this source also indexes retained pre-index
                    // publications, preserving source-scoped reads after an upgrade.
                    var receipts = inbox().listResourcesWithProperty(field("received"));
                    int inspected = 0;
                    try {
                        while (receipts.hasNext()) {
                            if (++inspected > 10000) throw new IllegalStateException("SOURCE_INDEX_LIMIT");
                            var iri = receipts.next().getURI();
                            String prefix = INBOX + ":technical:";
                            if (!iri.startsWith(prefix)) continue;
                            UUID id = UUID.fromString(iri.substring(prefix.length()));
                            if (readTechnical(id).filter(pending -> source.equals(pending.registration().resource())).isPresent()
                                    && decision(id).filter(value -> value.state().equals("PUBLISHED")).isPresent())
                                row.addLiteral(field("registration"), id.toString());
                        }
                    } finally { receipts.close(); }
                }
                row.removeAll(field("sourceResource")).addProperty(field("sourceResource"), source);
                row.addLiteral(field("registration"), registration.toString());
            });
            var published = append(registration, "PUBLISHED", expectedHead, committed.id(), retryIdentity,
                    actor, policy, confirmation.toString(), authorize);
            if (human.replacesRegistration() != null) {
                var predecessor = workflow(human.replacesRegistration());
                if (predecessor.hasProperty(field("supersededBy")))
                    throw new IllegalStateException("STALE_PREDECESSOR_PUBLICATION");
                predecessor.addProperty(field("supersededBy"), event(published.id()));
                var supersession = new Decision(UUID.randomUUID(), human.replacesRegistration(),
                        "SUPERSEDED", expectedHead, committed.id(), human.replacesPublication().toString(),
                        actor, policy, published.id().toString(), Instant.now().toString());
                var row = link(supersession);
                recordEffectReferences(supersession,row,new ProviderReadBudget(1_000_000,Duration.ofSeconds(15)),false);
                authorize.run();
            }
            return published;
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true);
    }

    private Optional<Decision> decision(UUID id) {
        var row = workflow(id).getProperty(field("latest"));
        if (row == null) return Optional.empty();
        return Optional.of(JSON.fromJson(row.getResource().getRequiredProperty(field("decision"))
                .getString(), Decision.class));
    }

    @Override public Optional<Decision> latest(UUID id) { return transaction(false, () -> decision(id)); }

    @Override public List<UUID> list(Optional<UUID> after, java.util.function.Predicate<Envelope> visible) {
        return transaction(false, () -> {
            var page = new TreeSet<UUID>();
            var receipts = inbox().listResourcesWithProperty(field("received"));
            long started = System.nanoTime();
            try {
                for (int scanned = 0; receipts.hasNext(); scanned++) {
                    if (scanned >= 10000 || System.nanoTime() - started > 2_000_000_000L)
                        throw new IllegalArgumentException("RATE_LIMITED");
                    var receipt = receipts.next();
                    String suffix = receipt.getURI().substring(INBOX.length() + 1);
                    UUID id = UUID.fromString(suffix.startsWith("technical:")
                            ? suffix.substring("technical:".length()) : suffix);
                    if (after.isPresent() && id.compareTo(after.get()) <= 0 ||
                            page.size() == 16 && id.compareTo(page.last()) >= 0) continue;
                    if (visible.test(envelopeInTransaction(id).orElseThrow())) {
                        page.add(id);
                        if (page.size() > 16) page.pollLast();
                    }
                }
            } finally { receipts.close(); }
            return List.copyOf(page);
        });
    }

    @Override public List<Envelope> candidates(Optional<UUID> after) {
        return transaction(false, () -> {
            var candidates = new TreeSet<UUID>();
            var receipts = inbox().listResourcesWithProperty(field("received"));
            long started = System.nanoTime();
            try {
                for (int scanned = 0; receipts.hasNext(); scanned++) {
                    if (scanned >= 10000 || System.nanoTime() - started > 2_000_000_000L)
                        throw new IllegalArgumentException("RATE_LIMITED");
                    var receipt = receipts.next();
                    String suffix = receipt.getURI().substring(INBOX.length() + 1);
                    UUID id = UUID.fromString(suffix.startsWith("technical:")
                            ? suffix.substring("technical:".length()) : suffix);
                    if (after.isEmpty() || id.compareTo(after.get()) > 0) candidates.add(id);
                }
            } finally { receipts.close(); }
            var envelopes = new ArrayList<Envelope>(candidates.size());
            for (UUID id : candidates) {
                if (System.nanoTime() - started > 2_000_000_000L)
                    throw new IllegalArgumentException("RATE_LIMITED");
                envelopes.add(envelopeInTransaction(id).orElseThrow());
            }
            return List.copyOf(envelopes);
        });
    }

    @Override public Inspection inspect(UUID registration) {
        return transaction(false, () -> {
            var latest = decision(registration);
            var approval = latest.filter(d -> "APPROVED".equals(d.state()));
            var validation = latest.filter(d -> "VALIDATED".equals(d.state()));
            boolean nativePublication = latest.filter(d -> "PUBLISHED".equals(d.state())).isPresent()
                    && confirmationInTransaction(registration).filter(confirmed ->
                            latest.get().evidence().startsWith(confirmed.id().toString())).isPresent();
            if (nativePublication) {
                validation = recent(registration,128).stream().filter(d -> d.state().equals("VALIDATED"))
                        .findFirst();
            } else {
                if (latest.filter(d -> "PUBLISHED".equals(d.state())).isPresent())
                    approval = Optional.of(referencedDecision(latest.get()));
                if (approval.isPresent()) validation = Optional.of(referencedDecision(approval.get()));
            }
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
            authorize.run();
            requireBase(base);
            var outcome = decision(registration).orElseThrow();
            var snapshot = load(base);
            String graph = packetGraph;
            if (!"PUBLISHED".equals(outcome.state()) || !publicationNotWithdrawn(registration, outcome))
                throw new IllegalStateException("PLAN_MISMATCH");
            var qualification = qualificationInTransaction(registration);
            var removal = new TreeSet<>(Set.of(offering));
            var graphsToRemove = new TreeSet<String>();
            if (qualification.isPresent()) {
                if (!nativeOfferingOriginal(offering).equals(Optional.of(registration)))
                    throw new IllegalStateException("PLAN_MISMATCH");
                var confirmation = confirmationInTransaction(registration).orElseThrow();
                if (!outcome.evidence().equals(confirmation.id().toString())
                        || !confirmation.qualification().equals(qualification.get().id()))
                    throw new IllegalStateException("PLAN_MISMATCH");
                var intake = readPending(registration).orElseThrow().packet();
                if (intake.intent() != null || !intake.digest().equals(technicalDigest(
                        java.util.Base64.getDecoder().decode(intake.payloadBase64()))))
                    throw new IllegalArgumentException("PAYLOAD_INTEGRITY");
                if (!publicationEffectActive(qualification.get(), outcome, snapshot))
                    throw new IllegalStateException("PLAN_MISMATCH");
                var effect = com.google.gson.JsonParser.parseString(qualification.get().evidence())
                        .getAsJsonObject().getAsJsonObject("publication");
                var compiled = ModelFactory.createDefaultModel();
                try {
                    byte[] bytes = effect.get("triples").getAsString()
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    org.apache.jena.riot.RDFDataMgr.read(compiled, new java.io.ByteArrayInputStream(bytes),
                            org.apache.jena.riot.Lang.NTRIPLES);
                    var declaredOfferings = compiled.listSubjectsWithProperty(compiled.getProperty(
                            "https://karabakom.org/karabakom/ontology/capability/providerDeclaration")).toList();
                    if (declaredOfferings.size() != 1 || !offering.equals(declaredOfferings.getFirst().getURI()))
                        throw new IllegalArgumentException("WITHDRAWAL_REQUIRES_INDEPENDENT_PACKET");
                    var scope = definedSubjects(compiled);
                    if (!scope.contains(offering) || scope.size() > 512)
                        throw new IllegalStateException("PLAN_MISMATCH");
                    removal.addAll(scope);
                    var provenance = load(outcome.snapshot()).active();
                    for (String iri : removal) {
                        var graphs = activeGraphsFor(iri, snapshot.active());
                        if (graphs.size() != 1 || !provenance.contains(graphs.getFirst()))
                            throw new IllegalStateException("PLAN_MISMATCH");
                        var definition = dataset.getNamedModel(graphs.getFirst());
                        if (definition.size() > 512 || !definition.listSubjects().toSet()
                                .equals(Set.of(definition.getResource(iri))))
                            throw new IllegalArgumentException("WITHDRAWAL_REQUIRES_INDEPENDENT_PACKET");
                        graphsToRemove.add(graphs.getFirst());
                    }
                } finally { compiled.close(); }
            } else {
                if (graph == null || !snapshot.active().contains(graph))
                    throw new IllegalStateException("PLAN_MISMATCH");
                var packet = dataset.getNamedModel(graph);
                if (packet.size() > 512 || !packet.listSubjects().toSet().equals(Set.of(packet.getResource(offering))))
                    throw new IllegalArgumentException("WITHDRAWAL_REQUIRES_INDEPENDENT_PACKET");
                graphsToRemove.add(graph);
            }
            var active = new TreeSet<>(snapshot.active());
            active.removeAll(graphsToRemove);
            return finishWithdrawal(registration, snapshot, active, removal, outcome, actor, policy, reason, authorize);
        });
    }

    @Override public Decision withdrawImported(UUID id, UUID base, Set<String> confirmed, String actor,
            String policy, String reason, Runnable authorize) {
        if (technical(id).isEmpty() && qualification(id).isEmpty())
            return withdrawImportedLegacy(id,base,confirmed,actor,policy,reason,authorize);
        var removal = Set.copyOf(confirmed);
        return transaction(true, () -> {
            authorize.run();
            requireBase(base);
            var outcome = decision(id).orElseThrow();
            if (!"PUBLISHED".equals(outcome.state()) || outcome.actor().equals("REUSED_CONFIRMATION")
                    || !publicationNotWithdrawn(id, outcome))
                throw new IllegalStateException("IMPORT_PUBLICATION_REQUIRED");
            var technical = readTechnical(id);
            var qualification = qualificationInTransaction(id).orElseThrow();
            var confirmation = confirmationInTransaction(id).orElseThrow();
            var snapshot = load(base);
            if (!outcome.evidence().equals(confirmation.id().toString())
                    || !confirmation.qualification().equals(qualification.id())
                    || !(technical.isPresent()
                        ? qualification.packetDigest().equals(technical.get().registration().digest())
                        : readPending(id).filter(row -> row.packet().intent() == null
                            && qualification.packetDigest().equals(row.packet().digest())
                            && row.packet().digest().equals(technicalDigest(java.util.Base64.getDecoder()
                                    .decode(row.packet().payloadBase64())))).isPresent())
                    || !publicationEffectActive(qualification, outcome, snapshot))
                throw new IllegalStateException("PLAN_MISMATCH");
            var effect = com.google.gson.JsonParser.parseString(qualification.evidence())
                    .getAsJsonObject().getAsJsonObject("publication");
            var compiled = ModelFactory.createDefaultModel();
            Set<String> owned;
            try {
                byte[] bytes = effect.get("triples").getAsString()
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                org.apache.jena.riot.RDFDataMgr.read(compiled, new java.io.ByteArrayInputStream(bytes),
                        org.apache.jena.riot.Lang.NTRIPLES);
                owned = definedSubjects(compiled);
            } finally { compiled.close(); }
            if (!owned.equals(removal))
                throw new IllegalArgumentException("WITHDRAWAL_SET_MISMATCH");
            // Include child reviews, which point at a shared receipt and have no
            // independent intake row. Never retire another publication's definitions.
            var receipts = inbox().listResourcesWithProperty(field("qualification"));
            int inspected = 0;
            try {
                while (receipts.hasNext()) {
                    if (++inspected > 10000) throw new IllegalStateException("SOURCE_INDEX_LIMIT");
                    var iri = receipts.next().getURI();
                    String prefix = INBOX + ":workflow:";
                    if (!iri.startsWith(prefix)) continue;
                    UUID other = UUID.fromString(iri.substring(prefix.length()));
                    if (other.equals(id) || !activeQualifiedPublication(other)) continue;
                    if (!java.util.Collections.disjoint(activePublicationMembers(other, base), removal))
                        throw new IllegalArgumentException("REQUIRED_CURRENT_DEPENDENCY");
                }
            } finally { receipts.close(); }
            var active = new TreeSet<>(snapshot.active());
            var graphs = new HashMap<String,String>();
            long visited = 0;
            for (String graph : active) {
                var definition = dataset.getNamedModel(graph);
                visited += definition.size();
                if (visited > ValidationOptions.defaults().maxDataTriples()) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                var subjects = definition.listSubjects().toSet();
                for (Resource subject : subjects) {
                    if (removal.contains(subject.getURI()) && (subjects.size() != 1 || graphs.put(subject.getURI(), graph) != null))
                        throw new IllegalArgumentException("AMBIGUOUS_DEFINITION");
                }
            }
            if (!graphs.keySet().equals(removal))
                throw new IllegalArgumentException("WITHDRAWAL_SET_MISMATCH");
            String iface = "https://karabakom.org/karabakom/ontology/interface/";
            String capability = "https://karabakom.org/karabakom/ontology/capability/";
            var offerings = new TreeSet<String>();
            var bindings = new TreeSet<String>();
            for (String iri : removal) {
                var definition = dataset.getNamedModel(graphs.get(iri));
                var subject = definition.getResource(iri);
                if (subject.hasProperty(definition.getProperty(capability+"providerDeclaration"))) offerings.add(iri);
                if (subject.hasProperty(definition.getProperty(iface+"exposesOfferingRevision")))
                    bindings.add(iri);
            }
            if (offerings.isEmpty() || bindings.isEmpty()) throw new IllegalStateException("PLAN_MISMATCH");
            var exposed = new TreeSet<String>();
            for (String bindingIri : bindings) {
                var definition = dataset.getNamedModel(graphs.get(bindingIri));
                var offering = definition.getResource(bindingIri).getProperty(
                        definition.getProperty(iface+"exposesOfferingRevision"));
                if (offering == null || !offering.getObject().isURIResource()
                        || !offerings.contains(offering.getResource().getURI()))
                    throw new IllegalStateException("PLAN_MISMATCH");
                exposed.add(offering.getResource().getURI());
            }
            if (!exposed.equals(offerings)) throw new IllegalStateException("PLAN_MISMATCH");
            active.removeAll(graphs.values());
            return finishWithdrawal(id, snapshot, active, removal, outcome, actor, policy, reason, authorize);
        });
    }

    private Decision withdrawImportedLegacy(UUID id, UUID base, Set<String> confirmed, String actor,
            String policy, String reason, Runnable authorize) {
        var removal = Set.copyOf(confirmed);
        return transaction(true, () -> {
            authorize.run();
            requireBase(base);
            var outcome = decision(id).orElseThrow();
            var packet = readPending(id).orElseThrow().packet();
            if (!"PUBLISHED".equals(outcome.state()) || packet.intent() == null)
                throw new IllegalStateException("IMPORT_PUBLICATION_REQUIRED");
            var intent = readIntent(packet.issuer(),packet.provider(),packet.intent());
            var snapshot = load(base);
            var active = new TreeSet<>(snapshot.active());
            var graphs = new HashMap<String,String>();
            long visited = 0;
            for (String graph : active) {
                var definition = dataset.getNamedModel(graph);
                visited += definition.size();
                if (visited > ValidationOptions.defaults().maxDataTriples()) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
                var subjects = definition.listSubjects().toSet();
                for (Resource subject : subjects)
                    if (removal.contains(subject.getURI()) && (subjects.size() != 1 || graphs.put(subject.getURI(), graph) != null))
                        throw new IllegalArgumentException("AMBIGUOUS_DEFINITION");
            }
            if (!graphs.keySet().equals(removal) || !removal.containsAll(Set.of(intent.bindingRevision(),intent.offeringRevision())))
                throw new IllegalArgumentException("WITHDRAWAL_SET_MISMATCH");
            var model = dataset.getNamedModel(graphs.get(intent.bindingRevision()));
            String iface = "https://karabakom.org/karabakom/ontology/interface/";
            var binding = model.getResource(intent.bindingRevision());
            if (!binding.hasProperty(model.getProperty(iface+"exposesOfferingRevision"),model.getResource(intent.offeringRevision())))
                throw new IllegalStateException("PLAN_MISMATCH");
            var required = new TreeSet<>(Set.of(intent.bindingRevision(),intent.offeringRevision()));
            for (var relation : Map.of("hasCorrespondence","ParameterCorrespondence","hasContainer","ObservationContainer").entrySet()) {
                for (var row : binding.listProperties(model.getProperty(iface+relation.getKey())).toList()) {
                    String member = row.getResource().getURI();
                    if (!required.add(member) || !graphs.containsKey(member)) throw new IllegalArgumentException("WITHDRAWAL_SET_MISMATCH");
                    var definition = dataset.getNamedModel(graphs.get(member));
                    if (!definition.getResource(member).hasProperty(org.apache.jena.vocabulary.RDF.type,
                            definition.getResource(iface+relation.getValue()))) throw new IllegalArgumentException("INVALID_BINDING_MEMBER");
                }
            }
            if (!required.equals(removal)) throw new IllegalArgumentException("WITHDRAWAL_SET_MISMATCH");
            active.removeAll(graphs.values());
            return finishWithdrawal(id, snapshot, active, removal, outcome, actor, policy, reason, authorize);
        });
    }

    private Decision finishWithdrawal(UUID registration, Snapshot snapshot, Set<String> active, Set<String> removal,
            Decision outcome, String actor, String policy, String reason, Runnable authorize) {
        UUID base = snapshot.id();
        long count = 0;
        for (String graph : union(active, snapshot.references())) {
            var contents = dataset.getNamedModel(graph);
            count += contents.size();
            if (count > ValidationOptions.defaults().maxDataTriples()) throw new IllegalArgumentException("EXCESSIVE_COMPLEXITY");
            var statements = contents.listStatements();
            try {
                while (statements.hasNext()) {
                    var object = statements.next().getObject();
                    if (object.isURIResource() && removal.contains(object.asResource().getURI()) ||
                            object.isLiteral() && removal.contains(object.asLiteral().getLexicalForm()))
                        throw new IllegalArgumentException("REQUIRED_CURRENT_DEPENDENCY");
                }
            } finally { statements.close(); }
        }
        var empty = ModelFactory.createDefaultModel();
        try { validateCandidate(empty, union(active, snapshot.references())); }
        finally { empty.close(); }
        var result = publish(base, active, snapshot.references());
        var event = new Decision(UUID.randomUUID(), registration, "WITHDRAWN", base, result.id(), outcome.plan(),
                actor, policy, reason + " " + String.join(" ",new TreeSet<>(removal)), Instant.now().toString());
        var row = link(event);
        recordEffectReferences(event,row,new ProviderReadBudget(1_000_000,Duration.ofSeconds(15)),false);
        authorize.run();
        return event;
    }

    private Decision append(UUID registration, String state, UUID base, UUID snapshot, String plan, String actor,
            String policy, String evidence, Runnable authorize) {
        var stored = new Decision(UUID.randomUUID(), registration, state, base, snapshot, plan, actor, policy,
                evidence, Instant.now().toString());
        var event = link(stored);
        workflow(registration).removeAll(field("latest")).addProperty(field("latest"), event);
        if (isJournalEffect(stored))
            recordEffectReferences(stored,event,new ProviderReadBudget(1_000_000,Duration.ofSeconds(15)),false);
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
        for (var pin : candidate.listObjectsOfProperty(candidate.getProperty(ontology + "core/referencedVocabularyGraphIRI")).toSet()) {
            if (!pin.isLiteral()) throw new IllegalArgumentException("INVALID_ENTERPRISE_CITATION_PIN");
            String graph = pin.asLiteral().getString();
            if (!dataset.containsNamedModel(graph)) throw new IllegalArgumentException("UNKNOWN_ENTERPRISE_CITATION_PIN");
            if (!snapshot.active().contains(graph)) pins.add(graph);
        }
        return pins;
    }

    @Override public Decision validate(UUID id, UUID base, String plan, String actor, String policy, String description,
            Model proposed, Map<String,Model> additions, Runnable authorize) {
        return validate(id,base,plan,actor,policy,description,proposed,additions,authorize,null);
    }

    @Override public Decision validate(UUID id, UUID base, String plan, String actor, String policy, String description,
            Model proposed, Map<String,Model> additions, Runnable authorize, Runnable abandonedCleanup) {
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
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, abandonedCleanup, abandonedCleanup == null);
    }

    private Decision requirePlan(UUID id, UUID base, String plan, String policy, String state) {
        var prior = openWorkflow(id, base).orElseThrow(() -> new IllegalStateException("PLAN_REQUIRED"));
        if (!prior.state().equals(state) || !prior.plan().equals(plan) || !prior.policy().equals(policy)
                || !prior.base().equals(base)) throw new IllegalStateException("PLAN_MISMATCH");
        return prior;
    }

    @Override public Decision approve(UUID id, UUID base, String plan, String actor, String policy, Runnable authorize) {
        return approve(id,base,plan,actor,policy,false,authorize);
    }

    @Override public Decision approve(UUID id, UUID base, String plan, String actor, String policy,
            boolean interactiveHuman, Runnable authorize) {
        return transaction(true, () -> {
            var validation = requirePlan(id, base, plan, policy, "VALIDATED");
            var approval = append(id, "APPROVED", base, null, plan, actor, policy,
                    validation.id() + (interactiveHuman ? " HUMAN_AUTHORIZATION_CODE" : ""), authorize);
            event(approval.id()).addProperty(field("effectDigest"), value(event(validation.id()),"effectDigest"));
            for (String pin : members(event(validation.id()),"reference"))
                event(approval.id()).addProperty(field("reference"),pin);
            return approval;
        });
    }

    @Override public <T> T readApprovals(ProviderReadBudget budget, Supplier<T> projection) {
        return transaction(false, () -> ScopedValue.where(approvalsHead, new ApprovalRead(head(),budget))
                .call(projection::get), budget);
    }

    @Override public boolean needsIntent(UUID id, ProviderReadBudget budget) {
        return transaction(false, () -> {
            if (intent(id).isPresent()) return false;
            var admitted = envelopeInTransaction(id).orElseThrow();
            var rows = inbox().listResourcesWithProperty(field("latest"));
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    String uri = rows.next().getURI();
                    if (!uri.startsWith(INBOX + ":workflow:")) continue;
                    UUID other = UUID.fromString(uri.substring((INBOX + ":workflow:").length()));
                    if (!id.equals(other) && decision(other).filter(d -> "CONFIRMED".equals(d.state())
                            || hasOfferingEffect(d) && publicationNotWithdrawn(other,d)).isPresent()
                            && envelopeInTransaction(other).filter(e -> sameSource(admitted,e)).isPresent()) return true;
                }
                return false;
            } finally { rows.close(); }
        }, budget);
    }

    @Override public boolean previouslyRejected(Qualification proposal, ProviderReadBudget budget) {
        return transaction(false, () -> {
            var rows = inbox().listResourcesWithProperty(field("remediation"));
            try {
                while (rows.hasNext()) {
                    budget.examine();
                    var rejected = JSON.fromJson(value(rows.next(),"decision"), Decision.class);
                    var old = storedQualification(rejected.registration()).orElseThrow();
                    if (!old.packetDigest().equals(proposal.packetDigest())) continue;
                    var left = com.google.gson.JsonParser.parseString(decodeQualification(old).evidence()).getAsJsonObject();
                    var right = com.google.gson.JsonParser.parseString(proposal.evidence()).getAsJsonObject();
                    // Supplements and canonical editions affect compiled publication. Head and retry key do not.
                    if (left.getAsJsonObject("identity").get("provider").equals(right.getAsJsonObject("identity").get("provider"))
                            && left.getAsJsonObject("identity").get("targets").equals(right.getAsJsonObject("identity").get("targets"))
                            && left.getAsJsonObject("publication").get("digest").equals(right.getAsJsonObject("publication").get("digest")))
                        return true;
                }
                return false;
            } finally { rows.close(); }
        }, budget);
    }

    private void requireNotRejected(UUID id) {
        if (decision(id).filter(d -> d.state().equals("REJECTED")).isPresent())
            throw new IllegalStateException("TERMINAL_REGISTRATION");
    }

    @Override public boolean publicationCurrent(UUID id, UUID publication, long deadline) {
        return transaction(false, () -> decision(id).filter(d -> d.id().equals(publication)
                && "PUBLISHED".equals(d.state()) && publicationNotWithdrawn(id,d)).isPresent(), deadline);
    }

    @Override public boolean activePredecessor(UUID id, UUID publication) {
        return transaction(false, () -> decision(id).filter(d -> d.id().equals(publication)
                && hasOfferingEffect(d) && publicationNotWithdrawn(id,d)).isPresent());
    }

    private void checkIntent(UUID id) {
        var intent = intent(id).orElse(null);
        if (intent != null && intent.predecessorRegistration() != null
                && !activePredecessor(intent.predecessorRegistration(),intent.predecessorPublication()))
            throw new IllegalStateException("STALE_PREDECESSOR_PUBLICATION");
    }

    @Override public Optional<Intent> intent(UUID id) {
        return transaction(false, () -> Optional.ofNullable(workflow(id).getProperty(field("publicationIntent")))
                .map(row -> JSON.fromJson(row.getString(), Intent.class)));
    }

    @Override public Intent declare(UUID id, Intent intent, Runnable authorize) {
        return transaction(true, () -> {
            var admitted = envelopeInTransaction(id).orElseThrow();
            var existing = intent(id);
            if (existing.isPresent()) {
                if (!existing.get().equals(intent)) throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
                authorize.run();
                return existing.get();
            }
            if (!Set.of("REPLACE", "COEXIST").contains(intent.effect())
                    || (intent.predecessorRegistration() == null) != (intent.predecessorPublication() == null)
                    || intent.predecessorRegistration() == null
                            && (intent.effect().equals("REPLACE") || intent.correctionOf() == null))
                throw new IllegalArgumentException("INVALID_SUPERSESSION_INTENT");
            if (confirmationInTransaction(id).isPresent()
                    || decision(id).filter(d -> Set.of("PUBLISHED","REJECTED").contains(d.state())).isPresent())
                throw new IllegalStateException("TERMINAL_REGISTRATION");
            if (intent.predecessorRegistration() != null) {
                var prior = requireRelated(admitted, intent.predecessorRegistration(), "PUBLISHED");
                if (!activePredecessor(prior.registration(),intent.predecessorPublication()))
                    throw new IllegalStateException("STALE_PREDECESSOR_PUBLICATION");
            }
            if (intent.correctionOf() != null) {
                requireRelated(admitted, intent.correctionOf(), "REJECTED");
                if (remediation(intent.correctionOf()).isEmpty()) throw new NoSuchElementException();
            }
            // Bind an intent supplied after intake by invalidating all earlier review pins.
            qualificationInTransaction(id).filter(q -> q.state().equals("PENDING_CONFIRMATION")).ifPresent(q -> {
                var pinned = new Qualification(UUID.randomUUID(),id,q.packetDigest(),q.base(),q.policy(),
                        q.state(),q.evidence(),Instant.now().toString());
                var route = workflow(id).getRequiredProperty(field("qualification")).getResource()
                        .getProperty(field("approvalRoute"));
                retainQualification(pinned, QualificationEvidenceCodec.encode(q.evidence()),
                        route == null ? new ApprovalRoute(new UUID(0,0),false)
                                : JSON.fromJson(route.getString(),ApprovalRoute.class));
            });
            workflow(id).addProperty(field("publicationIntent"), JSON.toJson(intent));
            authorize.run();
            return intent;
        });
    }

    private boolean sameSource(Envelope admitted, Envelope other) {
        var left = workflow(admitted.id()).getProperty(field("reviewOffering"));
        var right = workflow(other.id()).getProperty(field("reviewOffering"));
        if (left != null && right != null && !left.getString().equals(right.getString())) return false;
        if (!other.provider().equals(admitted.provider()) || !other.issuer().equals(admitted.issuer())
                || !other.origin().equals(admitted.origin())) return false;
        return admitted.origin().equals("NATIVE") || readTechnical(admitted.id()).orElseThrow().registration().resource()
                .equals(readTechnical(other.id()).orElseThrow().registration().resource());
    }

    private Decision requireRelated(Envelope admitted, UUID prior, String state) {
        var old = envelopeInTransaction(prior).filter(e -> sameSource(admitted,e)).orElseThrow();
        return decision(old.id()).filter(d -> d.state().equals(state)).orElseThrow();
    }

    @Override public Optional<String> remediation(UUID id) {
        return transaction(false, () -> decision(id).filter(d -> "REJECTED".equals(d.state()))
                .map(d -> event(d.id()).getProperty(field("remediation"))).map(row -> row.getString()));
    }

    @Override public Decision rejectQualification(UUID id, UUID revision, String digest, UUID base,
            String actor, String reason, Runnable authorize) {
        if (reason == null || reason.length() > 512
                || reason.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c))
                || reason.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        return transaction(true, () -> {
            requireBase(base);
            var q = qualificationInTransaction(id).orElseThrow();
            if (!q.id().equals(revision) || !"PENDING_CONFIRMATION".equals(q.state())
                    || !com.google.gson.JsonParser.parseString(q.evidence()).getAsJsonObject()
                            .get("digest").getAsString().equals(digest))
                throw new IllegalStateException("QUALIFICATION_STALE");
            var last = decision(id);
            if (last.isPresent() && last.get().state().equals("REJECTED")
                    && last.get().actor().equals(actor) && last.get().plan().equals(digest)
                    && last.get().evidence().equals(revision.toString()) && remediation(id).filter(reason::equals).isPresent()) {
                authorize.run();
                return last.get();
            }
            if (confirmationInTransaction(id).isPresent()
                    || last.filter(d -> Set.of("PUBLISHED","REJECTED","APPROVED").contains(d.state())).isPresent())
                throw new IllegalStateException("TERMINAL_REGISTRATION");
            checkIntent(id);
            if (previouslyRejected(q,new ProviderReadBudget())) throw new IllegalStateException("TERMINAL_REGISTRATION");
            if (needsIntent(id,new ProviderReadBudget())) throw new IllegalStateException("PUBLICATION_INTENT_REQUIRED");
            readTechnical(id).ifPresent(entry -> sealSupplements(entry.registration(), q));
            workflow(id).removeAll(field("automaticQueue"));
            var result = append(id, "REJECTED", base, null, digest, actor, q.policy(), revision.toString(), () -> {});
            event(result.id()).addProperty(field("remediation"), reason);
            authorize.run();
            return result;
        });
    }

    @Override public List<UUID> pendingPage(UUID after, int limit, java.util.function.Predicate<UUID> include,
            ProviderReadBudget budget) {
        return pendingPage(null,after,limit,include,budget);
    }

    @Override public List<UUID> pendingPage(String state, UUID after, int limit,
            java.util.function.Predicate<UUID> include, ProviderReadBudget budget) {
        if (limit < 1 || limit > 65) throw new IllegalArgumentException("MALFORMED_REQUEST");
        return transaction(false, () -> {
            // TDB traversal order is unrelated to the cursor. Sort only identifiers
            // before running the expensive, grant-sensitive review predicate.
            var page = new ArrayList<UUID>(limit);
            UUID cursor = after;
            while (page.size() < limit) {
                var candidates = new TreeSet<UUID>();
                boolean more = false;
                var rows = inbox().listResourcesWithProperty(field("qualification"));
                try {
                    while (rows.hasNext()) {
                        budget.examine();
                        String uri = rows.next().getURI();
                        if (!uri.startsWith(INBOX + ":workflow:")) continue;
                        UUID id = UUID.fromString(uri.substring((INBOX + ":workflow:").length()));
                        if (cursor != null && id.compareTo(cursor) <= 0) continue;
                        candidates.add(id);
                        // Bound temporary memory without truncating filtered queues.
                        if (candidates.size() > 10_000) {
                            candidates.pollLast();
                            more = true;
                        }
                    }
                } finally { rows.close(); }
                for (UUID id : candidates) {
                    budget.checkpoint();
                    if (decision(id).filter(d -> Set.of("REJECTED","PUBLISHED").contains(d.state())).isPresent()
                            || confirmationInTransaction(id).isPresent()) continue;
                    if (state != null && storedQualification(id).filter(q -> "TRIAGE_QUEUE".equals(state)
                            ? "EXCEPTION_TRIAGE".equals(q.state()) || "OFFERING_RESULTS".equals(q.state())
                            : state.equals(q.state())).isEmpty())
                        continue;
                    if (include.test(id)) {
                        page.add(id);
                        if (page.size() == limit) break;
                    }
                }
                if (!more) break;
                cursor = candidates.last();
            }
            budget.checkpoint();
            return List.copyOf(page);
        }, budget);
    }

    @Override public Decision reject(UUID id, UUID base, String actor, String policy, Runnable authorize) {
        return transaction(true, () -> {
            openWorkflow(id, base);
            if (qualificationInTransaction(id).filter(q -> "PENDING_CONFIRMATION".equals(q.state())).isPresent()
                    || confirmationInTransaction(id).isPresent())
                throw new IllegalStateException("ASSOCIATION_CONFIRMATION_REQUIRED");
            return append(id, "REJECTED", base, null, "", actor, policy, "OPERATOR_REJECTION", authorize);
        });
    }

    @Override public Decision publishApproved(UUID id, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, Runnable authorize) {
        return publishApproved(id,base,plan,actor,policy,definitions,null,authorize);
    }

    @Override public Decision publishApproved(UUID id, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, UUID expectedApproval, Runnable authorize) {
        return publishApproved(id,base,plan,actor,policy,definitions,expectedApproval,authorize,null);
    }

    @Override public Decision publishApproved(UUID id, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, UUID expectedApproval, Runnable authorize, Runnable abandonedCleanup) {
        var inputs = Map.copyOf(definitions);
        return transaction(true, () -> {
            var previous = decision(id);
            if (previous.isPresent() && previous.get().state().equals("PUBLISHED")) {
                authorize.run();
                if (!plan.equals(previous.get().plan())) throw new IllegalStateException("PLAN_MISMATCH");
                return previous.get();
            }
            var approval = requirePlan(id, base, plan, policy, "APPROVED");
            var packet = readPending(id).orElseThrow().packet();
            if ((packet.intent() != null || expectedApproval != null) && !approval.id().equals(expectedApproval))
                throw new IllegalStateException("PLAN_MISMATCH");
            var subjects = new TreeSet<String>();
            for (Model definition : inputs.values()) subjects.addAll(definitionScope(definition));
            if (packet.intent() != null) {
                var intent = readIntent(packet.issuer(),packet.provider(),packet.intent());
                subjects.addAll(importIdentities(intent));
                if (!base.equals(intent.base())) throw new IllegalStateException("STALE_SNAPSHOT");
            }
            checkAdmissionKind(packet, subjects);
            if (!head().equals(base)) throw new IllegalStateException("STALE_SNAPSHOT");
            inputs.values().forEach(this::rejectReplacedReferences);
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
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, abandonedCleanup, abandonedCleanup == null);
    }

    private Resource reviewRecord(UUID id) { return inbox().getResource(INBOX + ":review:" + id); }

    private ReviewState reviewState(Resource record) {
        if (!record.hasProperty(field("review"))) throw new NoSuchElementException();
        var review = JSON.fromJson(value(record,"review"), Review.class);
        return new ReviewState(review, record.hasProperty(field("publishedReview"))
                ? UUID.fromString(value(record,"publishedReview")) : null,
                record.hasProperty(field("publisher")) ? value(record,"publisher") : null);
    }

    @Override public List<ReviewState> reviews(UUID base, String revision) {
        return transaction(false, () -> {
            requireBase(base);
            return inbox().listResourcesWithProperty(field("reviewRevision"), revision).toList().stream()
                    .map(this::reviewState).sorted(Comparator.comparing(s -> s.review().id())).toList();
        });
    }

    private <T> T decisionRetry(Resource retry, String fingerprint,Class<T> type) {
        if (!retry.hasProperty(field("fingerprint"))) return null;
        if (!value(retry,"fingerprint").equals(fingerprint)) throw new IllegalStateException("IDEMPOTENCY_CONFLICT");
        return JSON.fromJson(value(retry,"response"),type);
    }

    private <T> T rememberDecision(Resource retry, String fingerprint,T state, Runnable authorize) {
        retry.addProperty(field("fingerprint"),fingerprint).addProperty(field("response"),JSON.toJson(state));
        authorize.run();
        return state;
    }

    private Resource authorityRecord(UUID id) { return inbox().getResource(INBOX+":authority:"+id); }

    private AuthorityState authorityState(Resource record) {
        if (!record.hasProperty(field("attestation"))) throw new NoSuchElementException();
        return new AuthorityState(JSON.fromJson(value(record,"attestation"),Attestation.class),
                record.hasProperty(field("publication")) ? UUID.fromString(value(record,"publication")) : null,
                record.hasProperty(field("publisher")) ? value(record,"publisher") : null,
                record.hasProperty(field("invalidation")) ? UUID.fromString(value(record,"invalidation")) : null,
                record.hasProperty(field("invalidator")) ? value(record,"invalidator") : null);
    }

    @Override public List<AuthorityState> authorityHistory(UUID base,String assertion) {
        return transaction(false,() -> {
            requireBase(base);
            return inbox().listResourcesWithProperty(field("authorityAssertion"),assertion).toList().stream()
                    .map(this::authorityState).sorted(Comparator.comparing(s -> s.attestation().id())).toList();
        });
    }

    @Override public AuthorityState issueAuthority(Attestation attestation,String key,String fingerprint,Runnable authorize) {
        return transaction(true,() -> {
            authorize.run();
            var retry=inbox().getResource(INBOX+":authority-issue:"+key);
            var replay=decisionRetry(retry,fingerprint,AuthorityState.class);
            if (replay!=null) return replay;
            requireBase(attestation.base());
            if (inbox().listResourcesWithProperty(field("authorityAssertion"),attestation.assertion()).toList().size()>=128)
                throw new IllegalStateException("INBOX_CAPACITY");
            var record=authorityRecord(attestation.id());
            record.addProperty(field("attestation"),JSON.toJson(attestation))
                    .addProperty(field("authorityAssertion"),attestation.assertion());
            return rememberDecision(retry,fingerprint,authorityState(record),authorize);
        });
    }

    @Override public AuthorityState transitionAuthority(UUID base,UUID id,boolean invalidate,String actor,String key,
                                                       String fingerprint,Runnable authorize) {
        return transaction(true,() -> {
            authorize.run();
            var retry=inbox().getResource(INBOX+":authority-transition:"+key);
            var replay=decisionRetry(retry,fingerprint,AuthorityState.class);
            if (replay!=null) return replay;
            requireBase(base);
            var record=authorityRecord(id);
            var state=authorityState(record);
            if (invalidate ? state.publication()==null || state.invalidation()!=null
                    : state.publication()!=null || !base.equals(state.attestation().base()))
                throw new IllegalStateException("STALE_SNAPSHOT");
            var snapshot=load(base);
            var next=publish(base,snapshot.active(),snapshot.references());
            record.addProperty(field(invalidate ? "invalidation" : "publication"),next.id().toString())
                    .addProperty(field(invalidate ? "invalidator" : "publisher"),actor);
            return rememberDecision(retry,fingerprint,authorityState(record),authorize);
        });
    }

    @Override public boolean uniquelyOwned(UUID base,String element,String owner,String predicate) {
        return transaction(false, () -> {
            requireBase(base);
            var snapshot = load(base);
            var matches = dataset.asDatasetGraph().find(org.apache.jena.graph.Node.ANY,org.apache.jena.graph.Node.ANY,
                    org.apache.jena.graph.NodeFactory.createURI(predicate),org.apache.jena.graph.NodeFactory.createURI(element));
            boolean found = false;
            int inspected = 0;
            try {
                while (matches.hasNext()) {
                    if (++inspected > 256) return false;
                    var row = matches.next();
                    String graph = row.getGraph().getURI();
                    if (!snapshot.active().contains(graph) && !snapshot.references().contains(graph)) continue;
                    if (!row.getSubject().isURI() || !owner.equals(row.getSubject().getURI())) return false;
                    found = true;
                }
                return found;
            } finally { org.apache.jena.atlas.iterator.Iter.close(matches); }
        });
    }

    @Override public ReviewState issueReview(Review review, String key, String fingerprint, Runnable authorize) {
        return transaction(true, () -> {
            var retry = inbox().getResource(INBOX + ":issue:" + key);
            authorize.run();
            var replay = decisionRetry(retry,fingerprint,ReviewState.class);
            if (replay != null) return replay;
            requireBase(review.base());
            if (inbox().listResourcesWithProperty(field("reviewRevision"),review.revision()).toList().size() >= 128)
                throw new IllegalStateException("INBOX_CAPACITY");
            var record = reviewRecord(review.id());
            record.addProperty(field("review"),JSON.toJson(review)).addProperty(field("reviewRevision"),review.revision());
            return rememberDecision(retry,fingerprint,reviewState(record),authorize);
        });
    }

    @Override public ReviewState publishReview(UUID id, UUID base, String key, String fingerprint, String actor,
            Runnable authorize) {
        return transaction(true, () -> {
            var retry = inbox().getResource(INBOX + ":publish:" + key);
            authorize.run();
            var replay = decisionRetry(retry,fingerprint,ReviewState.class);
            if (replay != null) return replay;
            requireBase(base);
            var record = reviewRecord(id);
            var state = reviewState(record);
            if (state.published() != null || !state.review().base().equals(base)) throw new IllegalStateException("STALE_SNAPSHOT");
            var snapshot = load(base);
            var active = new TreeSet<>(snapshot.active());
            String graph = GRAPH + "governance:review-" + id;
            var model = reviewAssertions(state.review());
            try {
                define(graph,model);
                active.add(graph);
                validateCandidate(model,union(snapshot.active(),snapshot.references()));
                var result = publish(base,active,snapshot.references());
                record.addProperty(field("publishedReview"),result.id().toString()).addProperty(field("publisher"),actor);
                return rememberDecision(retry,fingerprint,reviewState(record),authorize);
            } finally { model.close(); }
        });
    }

    private static Model reviewAssertions(Review review) {
        String m = "https://karabakom.org/karabakom/ontology/mapping/";
        String prefix = "urn:karabakom:review:";
        var model = ModelFactory.createDefaultModel();
        var r = model.createResource(prefix + review.id(),model.createResource(m + "MappingReview"));
        var timestamp = org.apache.jena.datatypes.xsd.XSDDatatype.XSDdateTimeStamp;
        r.addProperty(model.createProperty(m+"reviewedRevision"),model.createResource(review.revision()))
                .addProperty(model.createProperty(m+"outcome"),model.createResource(m+review.decision()))
                .addProperty(model.createProperty(m+"reviewer"),model.createResource(review.reviewerIri()))
                .addProperty(model.createProperty(m+"policy"),model.createResource(review.scope().policy()))
                .addProperty(model.createProperty(m+"justification"),review.reason())
                .addProperty(model.createProperty(m+"reviewedAt"),review.issued(),timestamp)
                .addProperty(model.createProperty(m+"validFrom"),review.from(),timestamp)
                .addProperty(model.createProperty(m+"validUntil"),review.until(),timestamp);
        review.evidence().forEach(e -> r.addProperty(model.createProperty(m+"evidence"),model.createResource(e)));
        if (review.target()!=null) r.addProperty(model.createProperty(m+"withdrawsApproval"),model.createResource(prefix+review.target()));
        return model;
    }

    @Override public SourceState sourceState(Supplier<String> owner, UUID source) { return acquisition.sourceState(owner, source); }
    @Override public void requireConfiguration(Supplier<String> owner, UUID source, String configuration) { acquisition.requireConfiguration(owner, source, configuration); }
    @Override public String createSource(Supplier<String> owner, UUID source, String configuration) { return acquisition.createSource(owner, source, configuration); }
    @Override public String recordAttempt(Supplier<String> owner, UUID source, String configuration,
            String expected, String revision, String document, UUID attempt, String receipt) { return acquisition.recordAttempt(owner, source, configuration, expected, revision, document, attempt, receipt); }
    @Override public void recordAcquisition(Supplier<String> owner, UUID source, String configuration,
            UUID attempt, String receipt, String sha256, byte[] evidence) { acquisition.recordAcquisition(owner, source, configuration, attempt, receipt, sha256, evidence); }
    @Override public byte[] readEvidence(Supplier<String> owner, UUID source, UUID attempt, String sha256) { return acquisition.readEvidence(owner, source, attempt, sha256); }
    @Override public void recordSupplement(Supplier<String> owner, UUID source, String configuration,
            UUID originalAttempt, String originalDigest, UUID supplementAttempt,
            String receipt, String supplementDigest, byte[] evidence) { acquisition.recordSupplement(owner, source, configuration, originalAttempt, originalDigest, supplementAttempt, receipt, supplementDigest, evidence); }
    @Override public List<UUID> supplementAttempts(Supplier<String> owner, UUID source, UUID originalAttempt) {
        return acquisition.supplementAttempts(owner, source, originalAttempt, true);
    }
    @Override public List<UUID> effectiveSupplements(Supplier<String> owner, UUID source, UUID originalAttempt) {
        return acquisition.supplementAttempts(owner, source, originalAttempt, false);
    }
    @Override public String appendCandidate(Supplier<String> owner, UUID source, String draft, UUID manifest,
            int revision, String payload) { return acquisition.appendCandidate(owner, source, draft, manifest, revision, payload); }
    @Override public String appendCurrentCandidate(Supplier<String> owner, UUID source, String draft, UUID manifest,
            int revision, String payload) { return acquisition.appendCurrentCandidate(owner, source, draft, manifest, revision, payload); }
    @Override public void recordQuestion(Supplier<String> owner, UUID source, String draft, UUID question, String composition, String selector, String payload) { acquisition.recordQuestion(owner, source, draft, question, composition, selector, payload); }
    @Override public String question(Supplier<String> owner, UUID source, UUID question) { return acquisition.question(owner, source, question); }
    @Override public void answer(Supplier<String> owner, UUID source,String draft,UUID question,UUID response,
            String payload,UUID candidate,String candidatePayload) { acquisition.answer(owner, source, draft, question, response, payload, candidate, candidatePayload); }
    @Override public List<AnswerRecord> answers(Supplier<String> owner, UUID source, UUID question) { return acquisition.answers(owner, source, question); }
    @Override public List<AnswerRecord> targetAnswers(Supplier<String> owner,UUID source,String draft,String selector) { return acquisition.targetAnswers(owner, source, draft, selector); }
    @Override public List<String> candidateHistory(Supplier<String> owner, UUID source, String draft) { return acquisition.candidateHistory(owner, source, draft); }
    @Override public String readCandidate(Supplier<String> owner, UUID source, UUID manifest, int revision) { return acquisition.readCandidate(owner, source, manifest, revision); }
    @Override public String readReceipt(Supplier<String> owner, UUID source, UUID attempt) { return acquisition.readReceipt(owner, source, attempt); }
    @Override public String acquisitionBundle(Supplier<String> owner, UUID source, String revision) { return acquisition.acquisitionBundle(owner, source, revision); }
    @Override public String readDraft(Supplier<String> owner, UUID source, String revision) { return acquisition.readDraft(owner, source, revision); }

    private Set<String> importIdentities(ImportIntent intent) {
        return Set.of(intent.binding(), intent.bindingRevision(), intent.offering(), intent.offeringRevision());
    }

    @Override public void requireImportAccess(ImportIntent intent) { verifyConfiguredSource(intent); }

    private void verifyConfiguredSource(ImportIntent intent) {
        String pin = configuration.importConfigurations().get(intent.source());
        if (pin == null) throw new IllegalStateException("IMPORT_SOURCE_PIN_REQUIRED");
        try {
            byte[] bytes = intent.configuration().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            String actual = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
            if (!pin.equals(actual)) throw new IllegalStateException("STALE_IMPORT_CONTEXT");
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        for (String iri : importIdentities(intent))
            if (!intent.source().equals(configuration.importSources().get(iri))) throw new SecurityException("RESOURCE_DENIED");
    }

    private void checkImportSource(ImportIntent intent) {
        verifyConfiguredSource(intent);
        String owner = JSON.toJson(List.of(intent.issuer(), intent.provider()));
        String key = AcquisitionRecords.sourceKey(owner,intent.source());
        acquisition.requireCurrentSource(owner,key,intent.draft());
        if (!value(acquisition.workspaceRecord(owner,key,false),"configuration").equals(intent.configuration())
                || !metadata().composition().equals(intent.composition()))
            throw new IllegalStateException("STALE_IMPORT_CONTEXT");
    }

    @Override public ImportIntent importIntent(String issuer, String provider, String digest) {
        return transaction(false, () -> readIntent(issuer,provider,digest));
    }

    private ImportIntent readIntent(String issuer, String provider, String digest) {
        if (!digest.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("INVALID_IMPORT_INTENT");
        String owner = JSON.toJson(List.of(issuer,provider));
        var record = acquisition.workspaceRecord(owner, owner + "/intent/" + digest, false);
        var intent = JSON.fromJson(value(record,"intentDocument"), ImportIntent.class);
        if (!digest.equals(intent.digest()) || !issuer.equals(intent.issuer()) || !provider.equals(intent.provider()))
            throw new IllegalStateException("IMPORT_INTEGRITY");
        return intent;
    }

    private static Set<String> definitionScope(Model model) {
        var scope = model.listSubjects().mapWith(Resource::getURI).toSet();
        for (String relation : List.of("isVersionOf","supersedesVersion"))
            model.listObjectsOfProperty(model.getProperty("https://karabakom.org/karabakom/ontology/core/"+relation))
                    .forEachRemaining(node -> scope.add(node.asResource().getURI()));
        return scope;
    }

    /** A publication owns its asserted subjects; inherited version targets remain dependencies. */
    private static Set<String> definedSubjects(Model model) {
        return model.listSubjects().mapWith(Resource::getURI).toSet();
    }

    private void checkGeneratedPublication(TechnicalRegistration registration, Model assertions,
            Map<String,Model> definitions) {
        verifyTechnical(registration);
        String prefix = registration.resource() + ":published:";
        for (var subject : assertions.listSubjects().toList())
            if (subject.getURI() == null || !subject.getURI().startsWith(prefix))
                throw new SecurityException("RESOURCE_DENIED");
        var merged = ModelFactory.createDefaultModel();
        try {
            var seen = new HashSet<String>();
            for (var entry : definitions.entrySet()) {
                var definition = entry.getValue();
                var subjects = definition.listSubjects().toList();
                if (subjects.size() != 1 || subjects.getFirst().getURI() == null)
                    throw new IllegalStateException("PUBLICATION_EFFECT_CHANGED");
                String subject = subjects.getFirst().getURI();
                if (!subject.startsWith(prefix)) throw new SecurityException("RESOURCE_DENIED");
                if (!seen.add(subject) || !entry.getKey().equals("urn:karabakom:enterprise:assertions:r-"
                        + technicalDigest(subject.getBytes(java.nio.charset.StandardCharsets.UTF_8))))
                    throw new IllegalStateException("PUBLICATION_EFFECT_CHANGED");
                merged.add(definition);
            }
            if (!merged.isIsomorphicWith(assertions)) throw new IllegalStateException("PUBLICATION_EFFECT_CHANGED");
        } finally { merged.close(); }
    }

    private void checkAdmissionKind(Packet packet, Collection<String> subjects) {
        ImportIntent intent = packet.intent() == null ? null : readIntent(packet.issuer(),packet.provider(),packet.intent());
        if (intent != null) {
            checkImportSource(intent);
            if (!packet.key().equals("import-"+packet.intent()) || !packet.fingerprint().equals(intent.fingerprint())
                    || !packet.digest().equals(intent.packetDigest()) || !intent.base().equals(packet.base()) || !intent.payloadBase64().equals(packet.payloadBase64())
                    || !intent.composition().equals(packet.composition()) || !subjects.containsAll(importIdentities(intent)))
                throw new IllegalStateException("IMPORT_INTEGRITY");
        }
        for (String iri : subjects) {
            var scope = configuration.importSources().get(iri);
            Resource reserved = inbox().getResource(INBOX + ":import-reservation:" + iri);
            if (scope != null || reserved.hasProperty(field("importSource"))) {
                if (intent == null || !intent.source().equals(scope) || !importIdentities(intent).contains(iri))
                    throw new SecurityException("IMPORT_REQUIRED");
            }
        }
    }

    private Model inbox() { return dataset.getNamedModel(INBOX); }

    private Resource key(String issuer, String provider, String key) {
        try {
            var bytes = (issuer + "\n" + provider + "\n" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            return inbox().getResource(INBOX + ":key:" + HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(bytes)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private UUID sourceReceipt(UUID id) {
        var parent = workflow(id).getProperty(field("reviewParent"));
        return parent == null ? id : UUID.fromString(parent.getString());
    }

    @Override public Optional<String> reviewSelector(UUID id) {
        return transaction(false, () -> Optional.ofNullable(workflow(id).getProperty(field("reviewSelector")))
                .map(statement -> statement.getString()));
    }

    private Optional<Pending> readPending(UUID id) {
        var r = inbox().getResource(INBOX + ":" + sourceReceipt(id));
        if (!r.hasProperty(field("received"))) return Optional.empty();
        var packet = new Packet(value(r,"issuer"), value(r,"client"), value(r,"subject"), value(r,"provider"),
                value(r,"version"), value(r,"composition"), value(r,"key"), value(r,"fingerprint"), value(r,"digest"),
                value(r,"payload"), UUID.fromString(value(r,"correlation")), UUID.fromString(value(r,"base")),
                r.hasProperty(field("intent")) ? value(r,"intent") : null);
        return Optional.of(new Pending(id, Instant.parse(value(r,"received")), value(r,"status"),
                value(r,"validation"), value(r,"authorization"), packet));
    }

    @Override public Optional<Pending> pending(UUID id) { return transaction(false, () -> readPending(id)); }

    @Override public Optional<Envelope> envelope(UUID id) {
        return transaction(false, () -> envelopeInTransaction(id));
    }

    private Optional<Envelope> envelopeInTransaction(UUID id) {
            var nativeEntry = readPending(id);
            if (nativeEntry.isPresent()) {
                var pending = nativeEntry.get();
                var packet = pending.packet();
                return Optional.of(new Envelope(id, packet.issuer(), packet.client(), packet.subject(),
                        packet.provider(), "NATIVE", packet.provider(), packet.digest(), packet.digest(),
                        "inbox:" + id, packet.composition(), packet.key(), packet.fingerprint(),
                        pending.validation(), pending.authorization()));
            }
            return readTechnical(id).map(pending -> {
                var registration = pending.registration();
                return new Envelope(id, registration.issuer(), registration.client(), registration.subject(),
                        registration.provider(), registration.origin(), registration.source().toString(),
                        registration.revision(), registration.digest(),
                        "source:" + registration.source() + "/attempt:" + registration.attempt(),
                        registration.composition(), registration.key(), registration.fingerprint(),
                        pending.validation(), pending.authorization());
            });
    }

    private Optional<TechnicalPending> readTechnical(UUID id) {
        var row = inbox().getResource(INBOX + ":technical:" + sourceReceipt(id));
        if (!row.hasProperty(field("record"))) return Optional.empty();
        var registration = JSON.fromJson(value(row, "record"), TechnicalRegistration.class);
        return Optional.of(new TechnicalPending(id, Instant.parse(value(row, "received")),
                value(row, "status"), value(row, "validation"), value(row, "authorization"), registration));
    }

    @Override public Optional<TechnicalPending> technical(UUID id) {
        return transaction(false, () -> readTechnical(id));
    }

    @Override public TechnicalPending requireTechnical(UUID id) {
        return transaction(false, () -> {
            var admitted = readTechnical(id).orElseThrow();
            verifyTechnical(admitted.registration());
            return admitted;
        });
    }

    @Override public Optional<TechnicalPending> technicalRetry(String issuer, String provider, String key) {
        return transaction(false, () -> {
            var slot = key(issuer, provider, key);
            return slot.hasProperty(field("registration"))
                    ? Optional.of(readTechnical(UUID.fromString(value(slot, "registration")))
                            .orElseThrow(() -> new IllegalArgumentException("IDEMPOTENCY_CONFLICT")))
                    : Optional.empty();
        });
    }

    private void verifyTechnical(TechnicalRegistration registration) {
        if (!Set.of("OPENAPI", "MCP", "A2A").contains(registration.origin())
                || !registration.digest().matches("[0-9a-f]{64}")
                || !registration.source().equals(configuration.importSources().get(registration.resource())))
            throw new IllegalArgumentException("INVALID_TECHNICAL_REGISTRATION");
        String pin = configuration.importConfigurations().get(registration.source());
        if (pin == null || !pin.equals(technicalDigest(registration.configuration().getBytes(java.nio.charset.StandardCharsets.UTF_8))))
            throw new IllegalStateException("STALE_IMPORT_CONTEXT");
        String owner = JSON.toJson(List.of(registration.issuer(), registration.provider()));
        String sourceKey = AcquisitionRecords.sourceKey(owner, registration.source());
        var source = acquisition.workspaceRecord(owner, sourceKey, false);
        if (!registration.configuration().equals(value(source, "configuration")))
            throw new IllegalStateException("SOURCE_CONFLICT");
        var attempt = acquisition.workspaceRecord(owner, sourceKey + "/attempt/" + registration.attempt(), false);
        var proof = com.google.gson.JsonParser.parseString(value(attempt, "receipt")).getAsJsonObject();
        if (!registration.digest().equals(proof.get("contentFingerprint").getAsString())
                || !proof.get("attempt").getAsString().equals(registration.attempt().toString())
                || !proof.getAsJsonObject("source").get("id").getAsString().equals(registration.source().toString())
                || !proof.getAsJsonObject("source").equals(com.google.gson.JsonParser.parseString(registration.configuration()))
                || !registration.client().equals(proof.get("client").getAsString())
                || !registration.digest().equals(proof.getAsJsonObject("acquisition")
                        .getAsJsonObject("evidence").get("sha256").getAsString())
                || !proof.get("originalRetained").getAsBoolean()
                || !attempt.hasProperty(field("originalEvidence")))
            throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        byte[] bytes = Base64.getDecoder().decode(value(attempt, "originalEvidence"));
        if (!registration.digest().equals(technicalDigest(bytes))) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
    }

    private static String technicalDigest(byte[] bytes) {
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    @Override public TechnicalResult admitTechnical(TechnicalRegistration registration, Runnable reauthorize) {
        return transaction(true, () -> {
            var slot = key(registration.issuer(), registration.provider(), registration.key());
            if (slot.hasProperty(field("registration"))) {
                var existing = readTechnical(UUID.fromString(value(slot, "registration")))
                        .orElseThrow(() -> new IllegalArgumentException("IDEMPOTENCY_CONFLICT"));
                if (!existing.registration().client().equals(registration.client())
                        || !existing.registration().subject().equals(registration.subject()))
                    throw new SecurityException("RESOURCE_DENIED");
                if (!existing.registration().fingerprint().equals(registration.fingerprint()))
                    throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
                verifyTechnical(existing.registration());
                reauthorize.run();
                return new TechnicalResult(existing, false);
            }
            requireBase(registration.base());
            if (!metadata().composition().equals(registration.composition()))
                throw new IllegalArgumentException("COMPOSITION_MISMATCH");
            verifyTechnical(registration);
            var ledger = inbox().getResource(INBOX);
            long count = pendingCount(ledger);
            if (count >= configuration.maxPending()) throw new IllegalStateException("INBOX_CAPACITY");
            var accepted = new TechnicalPending(UUID.randomUUID(), Instant.now(), "ADMITTED",
                    "RETAINED", "AUTHORIZED", registration);
            workflow(accepted.id()).addProperty(field("offeringProvider"),
                    RegistrationInbox.providerId(registration.issuer(), registration.provider()));
            inbox().getResource(INBOX + ":technical:" + accepted.id())
                    .addProperty(field("record"), JSON.toJson(registration))
                    .addProperty(field("status"), accepted.status())
                    .addProperty(field("validation"), accepted.validation())
                    .addProperty(field("authorization"), accepted.authorization())
                    .addProperty(field("received"), accepted.received().toString());
            slot.addProperty(field("registration"), accepted.id().toString());
            ledger.removeAll(field("count")).addLiteral(field("count"), count + 1);
            reauthorize.run();
            return new TechnicalResult(accepted, true);
        });
    }

    private Optional<Pending> lookup(Resource key) {
        if (!key.hasProperty(field("registration"))) return Optional.empty();
        return Optional.of(readPending(UUID.fromString(value(key,"registration")))
                .orElseThrow(() -> new IllegalArgumentException("IDEMPOTENCY_CONFLICT")));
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

    @Override public Set<String> existing(UUID base, Set<String> affected, Model assertions, Runnable abandonedCleanup) {
        return existingGraphs(base,affected,assertions,abandonedCleanup).keySet();
    }

    @Override public Map<String,String> existingGraphs(UUID base, Set<String> affected, Model assertions) {
        return existingGraphs(base,affected,assertions,null);
    }

    @Override public Map<String,String> existingGraphs(UUID base, Set<String> affected, Model assertions,
            Runnable abandonedCleanup) {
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
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, abandonedCleanup, abandonedCleanup == null);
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

    @Override public ValidationOptions validationOptions() {
        return configuration.ontology().validationOptions();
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
                report = engine.validate(QueryScope.semanticUnion(), configuration.shapes(), validationOptions());
                if (report.status() != ValidationResult.Status.COMPLETE || report.outcome() != ValidationResult.Outcome.CONFORMANT)
                    throw new IllegalArgumentException("SEMANTIC_ADMISSION_FAILED");
            }
            EnterpriseReferences.verify(configuration.ontology().engine(), proposed, dataset, names, this::load);
            return report;
        } finally { proposed.close(); }
    }

    @Override public Result admit(Packet packet, Model assertions, Runnable reauthorize) {
        return admit(packet,assertions,reauthorize,null);
    }

    @Override public Result admit(Packet packet, Model assertions, Runnable reauthorize, Runnable abandonedCleanup) {
        return transaction(true, () -> {
            var slot = key(packet.issuer(), packet.provider(), packet.key());
            var previous = lookup(slot);
            if (previous.isPresent()) {
                reauthorize.run();
                if (!previous.get().packet().client().equals(packet.client())
                        || !previous.get().packet().subject().equals(packet.subject()))
                    throw new SecurityException("RESOURCE_DENIED");
                if (!previous.get().packet().fingerprint().equals(packet.fingerprint()))
                    throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
                return new Result(previous.get(), false);
            }
            checkAdmissionKind(packet, definitionScope(assertions));
            var ledger = inbox().getResource(INBOX);
            long count = pendingCount(ledger);
            if (count >= configuration.maxPending()) throw new IllegalStateException("INBOX_CAPACITY");
            requireBase(packet.base());
            if (!metadata().composition().equals(packet.composition())) throw new IllegalArgumentException("COMPOSITION_MISMATCH");
            rejectReplacedReferences(assertions);
            var snapshot = load(packet.base());
            var names = union(snapshot.active(), requiredPins(snapshot,assertions));
            if (packet.intent() != null || nativeOriginal(packet.base(), definitionScope(assertions), assertions,
                    packet.digest()).isEmpty()) validateCandidate(assertions, names);
            else if (!matchesNativePacket(packet, assertions))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            var accepted = new Pending(UUID.randomUUID(), Instant.now(), "ADMITTED", "CONFORMANT", "AUTHORIZED", packet);
            workflow(accepted.id()).addProperty(field("offeringProvider"),
                    RegistrationInbox.providerId(packet.issuer(), packet.provider()));
            var r = inbox().getResource(INBOX + ":" + accepted.id());
            r.addProperty(field("status"), accepted.status()).addProperty(field("validation"), accepted.validation())
                    .addProperty(field("authorization"), accepted.authorization()).addProperty(field("received"), accepted.received().toString()).addProperty(field("issuer"), packet.issuer())
                    .addProperty(field("client"), packet.client()).addProperty(field("subject"), packet.subject())
                    .addProperty(field("provider"), packet.provider()).addProperty(field("version"), packet.version())
                    .addProperty(field("composition"), packet.composition()).addProperty(field("key"), packet.key())
                    .addProperty(field("fingerprint"), packet.fingerprint()).addProperty(field("digest"), packet.digest())
                    .addProperty(field("payload"), packet.payloadBase64()).addProperty(field("base"), packet.base().toString())
                    .addProperty(field("correlation"), packet.correlation().toString());
            if (packet.intent() != null) r.addProperty(field("intent"), packet.intent());
            slot.addProperty(field("registration"), accepted.id().toString());
            ledger.removeAll(field("count")).addLiteral(field("count"), count + 1);
            reauthorize.run();
            return new Result(accepted, true);
        }, System.nanoTime() + PersistenceExecution.WAIT_NANOS, abandonedCleanup, abandonedCleanup == null);
    }

    private void rejectReplacedReferences(Model assertions) {
        var replaced = canonicalResolutions().stream().map(decision ->
                com.google.gson.JsonParser.parseString(decision.evidence()).getAsJsonObject()
                        .get("source").getAsString()).collect(java.util.stream.Collectors.toSet());
        if (replaced.isEmpty()) return;
        var cited = assertions.listStatements();
        try {
            while (cited.hasNext()) {
                var value = cited.next().getObject();
                String iri = value.isURIResource() ? value.asResource().getURI()
                        : value.isLiteral() && "http://www.w3.org/2001/XMLSchema#anyURI".equals(
                                value.asLiteral().getDatatypeURI()) ? value.asLiteral().getString() : null;
                if (iri != null && replaced.contains(iri))
                    throw new IllegalArgumentException("CANONICAL_IDENTITY_REPLACED");
            }
        } finally { cited.close(); }
    }

    private static void release(Dataset dataset) {
        var graph = dataset.asDatasetGraph();
        dataset.close();
        TDBInternal.expel(graph);
    }

    @Override public void close() throws IOException {
        if (execution.onProtectedWorker()) throw new IOException("PERSISTENCE_CLOSE_FROM_TRANSACTION");
        if (lifecycle.getReadHoldCount() > 0 || lifecycle.isWriteLockedByCurrentThread())
            throw new IOException("PERSISTENCE_CLOSE_FROM_LIFECYCLE_CALLBACK");
        synchronized (execution) {
            if (!closeStarted) {
                closeStarted = true;
                closing = true;
                synchronized (openHandoff) {
                    openHandoff.closeRequested = true;
                    openHandoff.notifyAll();
                }
            }
        }
        try { closeCompletion.get(PersistenceExecution.WAIT_NANOS, TimeUnit.NANOSECONDS); }
        catch (java.util.concurrent.TimeoutException timeout) { throw new IOException("PERSISTENCE_CLOSE_TIMEOUT", timeout); }
        catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("PERSISTENCE_CLOSE_INTERRUPTED", interrupted);
        } catch (java.util.concurrent.ExecutionException failed) {
            if (failed.getCause() instanceof IOException io) throw io;
            throw new IOException("PERSISTENCE_CLOSE_FAILED", failed.getCause());
        }
    }

    private void closeOwned() throws IOException {
        closing = true;
        while (!execution.awaitIdle(PersistenceExecution.WAIT_NANOS)) { /* native work retains ownership */ }
        Throwable failure = null;
        boolean released = false;
        lifecycle.writeLock().lock();
        try {
            try { if (discoverySession != null) discoverySession.close(); }
            catch (RuntimeException | Error secondary) { failure = preserve(failure, secondary); }
            try {
                execution.callUninterruptibly(() -> { custody.seal(dataset); release(dataset); return null; });
                released = true;
                closed = true;
            } catch (RuntimeException | Error nativeFailure) { failure = preserve(nativeFailure, failure); }
            if (released) {
                try { owner.close(); }
                catch (IOException secondary) { failure = preserve(failure, secondary); }
                try { configuration.ontology().close(); }
                catch (RuntimeException | Error secondary) { failure = preserve(failure, secondary); }
            }
        } finally { lifecycle.writeLock().unlock(); }
        execution.stopAdmission();
        while (!execution.awaitDrain(PersistenceExecution.WAIT_NANOS)) { /* wait for protected cleanup */ }
        if (failure != null) throw new IOException("PERSISTENCE_CLOSE_FAILED", failure);
    }
}
