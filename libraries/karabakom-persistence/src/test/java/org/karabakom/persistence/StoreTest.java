// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.jena.rdf.model.*;
import org.apache.jena.vocabulary.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.karabakom.setup.Installation;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises fresh embedded stores from a validated immutable installation lock.
 * The tests compare committed lineage after failures and reopen, independently of any in-memory
 * engine results retained by a caller. No optional sector artifacts participate. */
class StoreTest {
    @TempDir Path directory;
    @TempDir static Path seedDirectory;
    private static final String CONFIG = "karabakom:\n  setup: {version: 1}\n";
    private static final String STORAGE = "  persistence: {version: 1, type: tdb2, directory: db}\n";
    private static final String GRAPH = "urn:karabakom:enterprise:assertions:test";
    private static String seedLock;
    private static final java.util.concurrent.atomic.AtomicInteger fixtureCopies = new java.util.concurrent.atomic.AtomicInteger();

    @BeforeAll static void prepareInstallationLock() throws Exception {
        Files.writeString(seedDirectory.resolve("karabakom.yaml"), CONFIG + STORAGE);
        seedLock = new Installation(seedDirectory).apply();
    }

    private Installation install() throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + STORAGE);
        Files.writeString(directory.resolve("karabakom.lock.json"), seedLock);
        fixtureCopies.incrementAndGet();
        return new Installation(directory);
    }

    @AfterAll static void reportFixtureCopies() {
        System.out.println("STORE_LOCK_COPIES=" + fixtureCopies.get() + " STORE_LOCK_APPLIES=1");
    }

    @Test void commitHonorsTheAcceptedValidationBudgetAfterReopen() throws Exception {
        var installation = install();
        var config = directory.resolve("karabakom.yaml");
        Files.writeString(config, CONFIG.replace("version: 1", "version: 1, max-data-triples: 863") + STORAGE);
        installation.apply();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var head = store.currentHead();
            assertEquals(863, store.validationOptions().maxDataTriples());
            var error = assertThrows(IllegalArgumentException.class, () ->
                    store.commit(head, Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of()));
            assertTrue(error.getMessage().contains("INPUT_LIMIT"), error::getMessage);
            assertEquals(head, store.currentHead());
        }
        Files.writeString(config, CONFIG + STORAGE);
        installation.apply();
        try (var store = Tdb2KnowledgeStore.openOwned(installation)) {
            assertEquals(200000, store.validationOptions().maxDataTriples());
            store.commit(store.currentHead(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of());
        }
    }

    private Model packet() {
        var m = ModelFactory.createDefaultModel();
        m.createResource("urn:test:asset").addProperty(RDFS.label, m.createResource().addProperty(RDFS.label, "label"));
        return m;
    }

    @Test void timedOutProviderReadClosesOwningTransactionBeforeCallerReturns() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var field = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            field.setAccessible(true);
            var original = (org.apache.jena.query.Dataset) field.get(store);
            var active = new java.util.concurrent.atomic.AtomicInteger();
            var observed = (org.apache.jena.query.Dataset) java.lang.reflect.Proxy.newProxyInstance(
                    org.apache.jena.query.Dataset.class.getClassLoader(),
                    new Class<?>[]{org.apache.jena.query.Dataset.class},(proxy,method,args) -> {
                        try {
                            var result = method.invoke(original,args);
                            if (method.getName().equals("begin")) active.incrementAndGet();
                            if (method.getName().equals("end")) active.decrementAndGet();
                            return result;
                        } catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
                    });
            field.set(store,observed);
            var budget = new ProviderReadBudget(10_000,java.time.Duration.ofMillis(100));
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var returned = new java.util.concurrent.atomic.AtomicBoolean();
            var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            var caller = new Thread(() -> {
                try { store.readPublishedRegistration(budget,() -> {
                    entered.countDown();
                    while (release.getCount() != 0) {
                        try { release.await(); }
                        catch (InterruptedException ignored) { /* The owning worker exits cooperatively. */ }
                    }
                    budget.checkpoint();
                    return null;
                }); } catch (Throwable problem) { failure.set(problem); }
                finally { returned.set(true); }
            });
            try {
                caller.start();
                assertTrue(entered.await(5,TimeUnit.SECONDS));
                Thread.sleep(250);
                assertEquals(1,active.get());
                assertFalse(returned.get());
                release.countDown();
                caller.join(5_000);
                assertFalse(caller.isAlive());
                assertEquals("PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN",failure.get().getMessage());
                assertEquals(0,active.get());
                assertNotNull(store.currentHead());
            } finally { release.countDown(); caller.join(5_000); }
        }
    }

    @Test void humanRegistrationAndRevocationSurviveReopen() throws Exception {
        var installation = install();
        var issuer = "https://identity.example.org";
        var now = java.time.Instant.parse("2026-12-15T00:00:00Z");
        UUID id;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var first = store.registerHuman(issuer, "person-one", "Person", null, now);
            id = first.id();
            assertEquals("PENDING", first.state());
            assertEquals(id, store.registerHuman(issuer, "person-one", "Updated", null, now.plusSeconds(5)).id());
            var stale = new HumanUser(id, issuer, "person-one", "Person", null, false,
                    Set.of("AUDITOR"), Set.of(), Set.of(), Set.of(), Map.of(), false,
                    null, null, Set.of(), now, now, now.plusSeconds(1), "admin", 1);
            assertThrows(ConcurrentModificationException.class, () -> store.updateHuman(stale, 0));
            var mintedDirect = new HumanUser(id, issuer, "person-one", "Updated", null, false,
                    Set.of(), Set.of("registry:read"), Set.of("urn:test:asset"), Set.of(), Map.of(), false,
                    null, null, Set.of(), now, now.plusSeconds(5), now.plusSeconds(6), "admin", 2);
            assertThrows(IllegalArgumentException.class, () -> store.updateHuman(mintedDirect, 1));
            var active = new HumanUser(id, issuer, "person-one", "Updated", null, false,
                    Set.of("SEMANTIC_CONSUMER", "REGISTRY_OPERATOR"), Set.of(),
                    Set.of(), Set.of(), Map.of(), false,
                    null, null, Set.of(), now, now.plusSeconds(5), now.plusSeconds(6), "admin", 2,
                    new HumanUser.ManagedJurisdiction(Set.of("urn:test:asset"), Set.of("urn:test:asset"),
                            Map.of(), false, null, null, Set.of()));
            assertEquals("ACTIVE", store.updateHuman(active, 1).state());
            assertThrows(ConcurrentModificationException.class, () -> store.updateHuman(active, 1));
            var disabled = new HumanUser(id, issuer, "person-one", "Updated", null, true,
                    active.roles(), Set.of(), active.registryResources(), active.discoveryResources(),
                    Map.of(), false, null, null, Set.of(), now, now.plusSeconds(5), now.plusSeconds(7), "admin", 3,
                    active.managed());
            store.updateHuman(disabled, 2);
        }
        try (var reopened = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            var restored = reopened.humanUser(issuer, "person-one").orElseThrow();
            assertEquals(id, restored.id());
            assertEquals("DISABLED", restored.state());
            assertEquals(3, restored.version());
            assertEquals(1, reopened.humanUsers().size());
        }
    }

    @Test void legacyHumanMigrationIsAtomicAndNeverRestoresRevokedGrant() throws Exception {
        var installation = install();
        var issuer = "https://identity.example.org";
        var resources = new TreeSet<String>();
        resources.add("urn:test:asset");
        for (int i = 0; i < 300; i++) resources.add("urn:test:resource:" + i);
        var operator = new org.karabakom.setup.ProviderPolicy.Operator(Set.of("registry:read"), resources);
        var consumer = new org.karabakom.setup.ProviderPolicy.ConsumerGrant(true, Set.of("discovery:read"),
                Set.of("urn:test:asset"), true, "urn:test:org", "urn:test:category", Set.of("urn:test:asset"));
        var review = new org.karabakom.setup.ProviderPolicy.Jurisdiction("urn:test:mapping", "urn:test:revision",
                "owner", "urn:test:source", "urn:test:target", "absent", "absent",
                "urn:test:context", "urn:test:policy");
        var reviewer = new org.karabakom.setup.ProviderPolicy.Reviewer(true,
                Set.of("mapping:review:approve"), Map.of(review.revision(), review));
        var policy = new org.karabakom.setup.ProviderPolicy(issuer, "audience", 0, directory.resolve("keys.json"),
                Map.of(), Map.of(), Optional.empty(), Map.of(), Map.of(), Optional.of("web"), Optional.empty(),
                Set.of("openid"), Optional.empty(), Map.of("person-one", operator),
                Map.of("person-one", consumer), Map.of("person-one", reviewer));
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            assertEquals(1, store.migrateHumanGrants(policy));
            var user = store.humanUser(issuer, "person-one").orElseThrow();
            assertEquals(Set.of("registry:read", "discovery:read", "mapping:review:approve"), user.directPermissions());
            assertEquals(resources, user.registryResources());
            assertEquals(Set.of("urn:test:asset"), user.discoveryResources());
            assertTrue(user.allowUnavailable());
            assertEquals("urn:test:org", user.organization());
            assertEquals("urn:test:category", user.category());
            assertEquals(Set.of("urn:test:asset"), user.mappingReviewRevisions());
            assertEquals(review, user.reviewRevisions().get(review.revision()));
            assertEquals(0, store.migrateHumanGrants(policy));
        }
        try (var reopened = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            var user = reopened.humanUser(issuer, "person-one").orElseThrow();
            assertEquals(resources, user.registryResources());
            assertEquals(review, user.reviewRevisions().get(review.revision()));
            assertEquals(Set.of("urn:test:asset"), user.discoveryResources());
            assertTrue(user.allowUnavailable());
            assertEquals("urn:test:org", user.organization());
            assertEquals("urn:test:category", user.category());
            assertEquals(Set.of("urn:test:asset"), user.mappingReviewRevisions());
            var revoked = new HumanUser(user.id(), issuer, user.subject(), null, null, false,
                    Set.of(), Set.of(), Set.of(), Set.of(), Map.of(), false, null, null, Set.of(),
                    user.registeredAt(), null, java.time.Instant.now(), "admin", 1);
            reopened.updateHuman(revoked, 0);
            assertEquals(0, reopened.migrateHumanGrants(policy));
            assertEquals("PENDING", reopened.humanUser(issuer, "person-one").orElseThrow().state());
        }
        try (var reopened = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            assertEquals(0, reopened.migrateHumanGrants(policy));
            assertTrue(reopened.humanUser(issuer, "person-one").orElseThrow().directPermissions().isEmpty());
        }
    }

    @Test void concurrentFirstHumanLoginsCreateOneAccount() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var workers = Executors.newFixedThreadPool(8);
            var ready = new CountDownLatch(8);
            var release = new CountDownLatch(1);
            try {
                var ids = new ArrayList<Future<UUID>>();
                for (int i = 0; i < 8; i++) ids.add(workers.submit(() -> {
                    ready.countDown();
                    release.await();
                    return store.registerHuman("https://identity.example.org", "same-subject",
                            null, null, java.time.Instant.now()).id();
                }));
                assertTrue(ready.await(10, TimeUnit.SECONDS));
                release.countDown();
                var first = ids.getFirst().get(30, TimeUnit.SECONDS);
                for (var id : ids) assertEquals(first, id.get(30, TimeUnit.SECONDS));
                assertEquals(1, store.humanUsers().size());
            } finally {
                release.countDown();
                workers.shutdownNow();
            }
        }
    }

    @Test void conceptsDeadlineIncludesLifecycleContention() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var field = Tdb2KnowledgeStore.class.getDeclaredField("lifecycle");
            field.setAccessible(true);
            var lifecycle = (java.util.concurrent.locks.ReadWriteLock) field.get(store);
            var held = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var holder = new Thread(() -> {
                lifecycle.writeLock().lock();
                try {
                    held.countDown();
                    if (!release.await(10, TimeUnit.SECONDS)) throw new AssertionError("lock barrier expired");
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } finally { lifecycle.writeLock().unlock(); }
            });
            holder.start();
            try {
                assertTrue(held.await(10, TimeUnit.SECONDS));
                var request = new org.karabakom.engine.explorer.OntologyLookup.Request(
                        org.karabakom.engine.explorer.OntologyLookup.Mode.EXACT,
                        "https://karabakom.org/karabakom/ontology/asset/Application", null, null, null, 1, 0);
                assertEquals("DISCOVERY_TIMEOUT", assertThrows(IllegalStateException.class,
                        () -> store.concepts(request, java.time.Duration.ofMillis(20))).getMessage());
            } finally {
                release.countDown();
                holder.join(10_000);
                assertFalse(holder.isAlive());
            }
        }
    }

    @Test void callerThreadTransactionalModelCannotBeBorrowedByWorker() throws Exception {
        var installation = install();
        var source = org.apache.jena.tdb2.TDB2Factory.createDataset();
        try {
            source.begin(org.apache.jena.query.ReadWrite.WRITE);
            try {
                source.getNamedModel("urn:test:source").createResource("urn:test:asset")
                        .addProperty(RDFS.label,"transaction backed");
                source.commit();
            } finally { source.end(); }
            source.begin(org.apache.jena.query.ReadWrite.READ);
            try {
                var borrowed = source.getNamedModel("urn:test:source");
                try (var store = Tdb2KnowledgeStore.create(installation)) {
                    var base = store.current().id();
                    assertThrows(org.apache.jena.dboe.transaction.txn.TransactionException.class,
                            () -> store.commit(base,Map.of(GRAPH,borrowed),Set.of(GRAPH),Set.of()));
                    assertFalse(borrowed.isClosed());
                    assertEquals(base,store.current().id());
                }
            } finally { source.end(); }
        } finally { source.close(); }
    }

    @Test void interruptedPublicCommitRetainsBorrowUntilModelUseEnds() throws Exception {
        var installation = install();
        var underlying = packet();
        var consuming = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var returned = new CountDownLatch(1);
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var borrowed = (Model)java.lang.reflect.Proxy.newProxyInstance(Model.class.getClassLoader(),
                new Class<?>[]{Model.class}, (proxy, method, args) -> {
                    if (method.getName().equals("isEmpty")) {
                        consuming.countDown();
                        if (!release.await(10, TimeUnit.SECONDS)) throw new AssertionError("model barrier expired");
                    }
                    try { return method.invoke(underlying, args); }
                    catch (java.lang.reflect.InvocationTargetException thrown) { throw thrown.getCause(); }
                });
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var base = store.current().id();
            var caller = new Thread(() -> {
                try { store.commit(base, Map.of(GRAPH, borrowed), Set.of(GRAPH), Set.of()); }
                catch (Throwable thrown) { failure.set(thrown); }
                finally { returned.countDown(); }
            });
            try {
                caller.start();
                assertTrue(consuming.await(10, TimeUnit.SECONDS));
                caller.interrupt();
                long waitingDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (Arrays.stream(caller.getStackTrace()).noneMatch(frame ->
                        frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                                && frame.getMethodName().equals("join"))
                        && System.nanoTime() < waitingDeadline) Thread.onSpinWait();
                assertTrue(Arrays.stream(caller.getStackTrace()).anyMatch(frame ->
                        frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                                && frame.getMethodName().equals("join")));
                caller.interrupt();
                assertFalse(returned.await(200, TimeUnit.MILLISECONDS));
            } finally { release.countDown(); caller.join(10_000); }
            assertEquals(0, returned.getCount());
            assertTrue(caller.isInterrupted());
            assertNotNull(failure.get());
            underlying.close();
        } finally { underlying.close(); }
    }

    @Test void interruptedCloseCallerLeavesOneOwnerAndAllowsReopenAfterDrain() throws Exception {
        var installation = install();
        var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
        var field = Tdb2KnowledgeStore.class.getDeclaredField("lifecycle");
        field.setAccessible(true);
        var lifecycle = (java.util.concurrent.locks.ReentrantReadWriteLock) field.get(store);
        var hold = lifecycle.readLock();
        hold.lock();
        var outcome = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var caller = new Thread(() -> {
            try { store.close(); }
            catch (Throwable failure) { outcome.set(failure); }
        });
        try {
            caller.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (System.nanoTime() < deadline) {
                try { store.requireAvailable(); }
                catch (IllegalStateException unavailable) { break; }
                Thread.onSpinWait();
            }
            assertThrows(IllegalStateException.class, store::requireAvailable);
            assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
            caller.interrupt();
            caller.join(10_000);
            assertFalse(caller.isAlive());
            assertEquals("PERSISTENCE_CLOSE_INTERRUPTED", outcome.get().getMessage());
        } finally { hold.unlock(); }
        store.close();
        store.close();
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertNotNull(reopened.current());
        }
    }

    @Test void concurrentCloseCallersObserveOneCompletion() throws Exception {
        var installation = install();
        var store = Tdb2KnowledgeStore.create(installation);
        var start = new CountDownLatch(1);
        var outcomes = new java.util.concurrent.ConcurrentLinkedQueue<Throwable>();
        var callers = new Thread[2];
        for (int i = 0; i < callers.length; i++) {
            callers[i] = new Thread(() -> {
                try { start.await(); store.close(); }
                catch (Throwable failure) { outcomes.add(failure); }
            });
            callers[i].start();
        }
        start.countDown();
        for (var caller : callers) {
            caller.join(10_000);
            assertFalse(caller.isAlive());
        }
        assertTrue(outcomes.isEmpty(), outcomes::toString);
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertNotNull(reopened.current());
        }
    }

    @Test void interruptedCallerBeforeOpenDoesNotAcquireInstallation() throws Exception {
        var installation = install();
        try (var created = Tdb2KnowledgeStore.create(installation)) {
            assertNotNull(created.current());
        }
        var outcome = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var caller = new Thread(() -> {
            Thread.currentThread().interrupt();
            try { Tdb2KnowledgeStore.open(installation); }
            catch (Throwable failure) { outcome.set(failure); }
        });
        caller.start();
        caller.join(10_000);
        assertFalse(caller.isAlive());
        assertEquals("PERSISTENCE_OPEN_INTERRUPTED", outcome.get().getMessage());
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertNotNull(reopened.current());
        }
    }

    @ParameterizedTest @ValueSource(booleans={false,true})
    void closeDrainsActiveNativeTransaction(boolean write) throws Exception {
        var installation = install();
        var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
        var source = UUID.randomUUID();
        store.createSource(() -> "owner", source, "config");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var workerInterrupted = new java.util.concurrent.atomic.AtomicBoolean();
        var operationFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var operation = new Thread(() -> {
            try {
                java.util.function.Supplier<String> owner = () -> {
                    entered.countDown();
                    try { release.await(); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    workerInterrupted.set(Thread.currentThread().isInterrupted());
                    return "owner";
                };
                if (write) store.createSource(owner, UUID.randomUUID(), "config");
                else store.sourceState(owner, source);
            } catch (Throwable failure) { operationFailure.set(failure); }
        });
        var closeFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var closer = new Thread(() -> {
            try { store.close(); }
            catch (Throwable failure) { closeFailure.set(failure); }
        });
        try {
            operation.start();
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            closer.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (System.nanoTime() < deadline) {
                try { store.requireAvailable(); }
                catch (IllegalStateException unavailable) { break; }
                Thread.onSpinWait();
            }
            assertThrows(IllegalStateException.class, store::requireAvailable);
            assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        } finally { release.countDown(); }
        operation.join(10_000);
        closer.join(10_000);
        assertFalse(operation.isAlive());
        assertFalse(closer.isAlive());
        assertNull(closeFailure.get());
        assertEquals("PERSISTENCE_UNAVAILABLE", operationFailure.get().getMessage());
        assertFalse(workerInterrupted.get());
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertNotNull(reopened.current());
        }
    }

    @Test void closeInsideOntologyVisitorRejectsBeforeStartingShutdown() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var visited = new java.util.concurrent.atomic.AtomicInteger();
            store.visitOntology((name, graph) -> {
                visited.incrementAndGet();
                var failure = assertThrows(IOException.class, store::close);
                assertEquals("PERSISTENCE_CLOSE_FROM_LIFECYCLE_CALLBACK", failure.getMessage());
            });
            assertTrue(visited.get() > 0);
            assertNotNull(store.current());
        }
    }

    @Test void successfulCloseTerminatesItsLifecycleOwnerAndProtectedWorkers() throws Exception {
        var installation = install();
        long baseline = persistenceThreads();
        var store = Tdb2KnowledgeStore.create(installation);
        assertTrue(persistenceThreads() > baseline);
        store.close();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (persistenceThreads() > baseline && System.nanoTime() < deadline) Thread.onSpinWait();
        assertEquals(baseline, persistenceThreads());
    }

    private static long persistenceThreads() {
        return Thread.getAllStackTraces().keySet().stream().filter(Thread::isAlive)
                .filter(thread -> thread.getName().startsWith("karabakom-tdb2-")).count();
    }

    @Test void interruptedCallerDuringProtectedInitializationRetainsOwnerUntilCleanup() throws Exception {
        qualifyAbandonedCreate(true);
    }

    @Test void abandonmentWinsRealOpenHandoffAndReleasesCompletedStore() throws Exception {
        qualifyAbandonedCreate(false);
    }

    private void qualifyAbandonedCreate(boolean pauseInitialization) throws Exception {
        var installation = install();
        long baseline = persistenceThreads();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var workerInterrupted = new java.util.concurrent.atomic.AtomicBoolean();
        var protectedWorker = new java.util.concurrent.atomic.AtomicReference<Thread>();
        var returned = new java.util.concurrent.atomic.AtomicReference<EnterpriseKnowledgeStore>();
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var observer = new Tdb2KnowledgeStore.OpenObserver() {
            @Override public void duringInitialization() {
                protectedWorker.set(Thread.currentThread());
                if (pauseInitialization) pause();
                else workerInterrupted.set(Thread.currentThread().isInterrupted());
            }
            @Override public void beforeHandoff() { if (!pauseInitialization) pause(); }
            private void pause() {
                entered.countDown();
                try { release.await(); }
                catch (InterruptedException interrupted) {
                    workerInterrupted.set(true);
                    Thread.currentThread().interrupt();
                    throw new AssertionError("protected owner was interrupted", interrupted);
                }
                workerInterrupted.set(Thread.currentThread().isInterrupted());
            }
        };
        var caller = new Thread(() -> {
            try { returned.set(Tdb2KnowledgeStore.create(installation, observer)); }
            catch (Throwable thrown) { failure.set(thrown); }
        }, "abandoned-open-caller");
        try {
            caller.start();
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            assertTrue(persistenceThreads() > baseline);
            var duplicate = assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
            assertTrue(duplicate.getMessage().contains("Store already owned"), duplicate::getMessage);
            caller.interrupt();
            caller.join(10_000);
            assertFalse(caller.isAlive());
            assertNull(returned.get());
            assertInstanceOf(IOException.class, failure.get());
            assertEquals("PERSISTENCE_OPEN_INTERRUPTED", failure.get().getMessage());
            assertNotNull(protectedWorker.get());
            assertFalse(protectedWorker.get().isInterrupted());
            assertFalse(workerInterrupted.get());
            assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        } finally {
            release.countDown();
            caller.join(10_000);
        }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (persistenceThreads() > baseline && System.nanoTime() < deadline) Thread.onSpinWait();
        assertEquals(baseline, persistenceThreads());
        assertFalse(workerInterrupted.get());
        assertNull(returned.get());
        try (var reopened = Tdb2KnowledgeStore.open(installation)) { assertNotNull(reopened.current()); }
    }

    @Test void closeSkipsQueuedReadAndDrainsActiveReaders() throws Exception {
        var installation = install();
        var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
        var source = UUID.randomUUID();
        store.createSource(() -> "owner", source, "config");
        var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
        datasetField.setAccessible(true);
        var originalDataset = (org.apache.jena.query.Dataset) datasetField.get(store);
        var nativeBegins = new java.util.concurrent.atomic.AtomicInteger();
        var observedDataset = (org.apache.jena.query.Dataset) java.lang.reflect.Proxy.newProxyInstance(
                org.apache.jena.query.Dataset.class.getClassLoader(),
                new Class<?>[]{org.apache.jena.query.Dataset.class}, (proxy, method, args) -> {
                    if (method.getName().equals("begin")) nativeBegins.incrementAndGet();
                    try { return method.invoke(originalDataset, args); }
                    catch (java.lang.reflect.InvocationTargetException failed) { throw failed.getCause(); }
                });
        datasetField.set(store, observedDataset);
        var executionField = Tdb2KnowledgeStore.class.getDeclaredField("execution");
        executionField.setAccessible(true);
        var execution = (PersistenceExecution) executionField.get(store);
        var workersField = PersistenceExecution.class.getDeclaredField("workers");
        workersField.setAccessible(true);
        var workers = (ThreadPoolExecutor) workersField.get(execution);
        var capacityField = PersistenceExecution.class.getDeclaredField("capacity");
        capacityField.setAccessible(true);
        var capacity = (Semaphore) capacityField.get(execution);
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var queuedEntered = new java.util.concurrent.atomic.AtomicBoolean();
        var interruptedWorker = new java.util.concurrent.atomic.AtomicBoolean();
        var outcomes = new java.util.concurrent.ConcurrentLinkedQueue<Throwable>();
        var readers = new Thread[4];
        var queued = new Thread(() -> {
            try { store.sourceState(() -> { queuedEntered.set(true); return "owner"; }, source); }
            catch (Throwable failure) { outcomes.add(failure); }
        });
        var closeOutcomes = new java.util.concurrent.ConcurrentLinkedQueue<Throwable>();
        var closers = new Thread[2];
        try {
            for (int i = 0; i < readers.length; i++) {
                readers[i] = new Thread(() -> {
                    try { store.sourceState(() -> {
                        entered.countDown();
                        try { release.await(); }
                        catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                        if (Thread.currentThread().isInterrupted()) interruptedWorker.set(true);
                        return "owner";
                    }, source); }
                    catch (Throwable failure) { outcomes.add(failure); }
                });
                readers[i].start();
            }
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            assertEquals(4, nativeBegins.get());
            queued.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (workers.getQueue().size() != 1 && System.nanoTime() < deadline) Thread.onSpinWait();
            assertEquals(1, workers.getQueue().size());
            for (int i = 0; i < closers.length; i++) {
                closers[i] = new Thread(() -> {
                    try { store.close(); }
                    catch (Throwable failure) { closeOutcomes.add(failure); }
                });
                closers[i].start();
            }
            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (System.nanoTime() < closeDeadline) {
                try { store.requireAvailable(); }
                catch (IllegalStateException unavailable) { break; }
                Thread.onSpinWait();
            }
            assertThrows(IllegalStateException.class, store::requireAvailable);
        } finally { release.countDown(); }
        for (var reader : readers) { reader.join(10_000); assertFalse(reader.isAlive()); }
        queued.join(10_000);
        assertFalse(queued.isAlive());
        for (var closer : closers) { closer.join(10_000); assertFalse(closer.isAlive()); }
        assertTrue(closeOutcomes.isEmpty(), closeOutcomes::toString);
        assertEquals(5, outcomes.size());
        assertTrue(outcomes.stream().allMatch(failure -> "PERSISTENCE_UNAVAILABLE".equals(failure.getMessage())));
        assertFalse(queuedEntered.get());
        assertEquals(4, nativeBegins.get());
        assertFalse(interruptedWorker.get());
        assertEquals(8, capacity.availablePermits());
        assertTrue(workers.isTerminated());
        try (var reopened = Tdb2KnowledgeStore.open(installation)) { assertNotNull(reopened.current()); }
    }

    @Test void failedNativeReleaseRetainsExclusiveOwnerInIsolatedProcess() throws Exception {
        var javaBinary = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var child = new ProcessBuilder(javaBinary, "-cp", System.getProperty("java.class.path"),
                LifecycleReleaseFailureProbe.class.getName(), directory.toString())
                .redirectErrorStream(true).start();
        try {
            assertTrue(child.waitFor(45, TimeUnit.SECONDS), "release-failure child did not complete");
            var output = new String(child.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertEquals(0, child.exitValue(), output);
            assertTrue(output.contains("LIFECYCLE_RELEASE_FAILURE_VERIFIED"), output);
        } finally {
            if (child.isAlive()) child.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
        }
    }

    @Test void successfulOpenClaimRemainsOwnedUntilCallerCloses() throws Exception {
        var installation = install();
        var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
        var field = Tdb2KnowledgeStore.class.getDeclaredField("openHandoff");
        field.setAccessible(true);
        var handoff = field.get(store);
        var claimed = handoff.getClass().getDeclaredField("claimed");
        var abandoned = handoff.getClass().getDeclaredField("abandoned");
        claimed.setAccessible(true);
        abandoned.setAccessible(true);
        synchronized (handoff) {
            assertTrue(claimed.getBoolean(handoff));
            assertFalse(abandoned.getBoolean(handoff));
        }
        assertNotNull(store.current());
        var duplicate = assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        assertTrue(duplicate.getMessage().contains("Store already owned"));
        store.close();
        try (var reopened = Tdb2KnowledgeStore.open(installation)) { assertNotNull(reopened.current()); }
    }

    @Test void authorityPublicationAndInvalidationRollBackWithTheSemanticHead() throws Exception {
        var installation=install();
        RegistryJournal.AuthorityState invalidated;
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var journal=(RegistryJournal)store;
            var head=store.current();
            var decision=new RegistryJournal.Attestation(UUID.randomUUID(),UUID.randomUUID(),"urn:test:authority","digest",
                    head.metadata().composition(),head.id(),"policy","issuer","client","subject","2026-12-01T00:00:00Z",
                    Set.of("urn:test:authority"));
            var pending=journal.issueAuthority(decision,"issue","body",() -> {});
            assertNull(pending.publication());
            var checks=new java.util.concurrent.atomic.AtomicInteger();
            assertThrows(SecurityException.class,() -> journal.transitionAuthority(head.id(),decision.id(),false,"publisher","pub","body",() -> {
                if (checks.incrementAndGet()==2) throw new SecurityException();
            }));
            assertEquals(head,store.current());
            assertEquals(List.of(pending),journal.authorityHistory(head.id(),decision.assertion()));
            var published=journal.transitionAuthority(head.id(),decision.id(),false,"publisher","pub","body",() -> {});
            assertEquals(published,journal.transitionAuthority(head.id(),decision.id(),false,"publisher","pub","body",() -> {}));
            assertThrows(ConcurrentModificationException.class,() -> journal.transitionAuthority(head.id(),decision.id(),true,"officer","inv","body",() -> {}));
            invalidated=journal.transitionAuthority(published.publication(),decision.id(),true,"officer","inv","body",() -> {});
        }
        try (var reopened=Tdb2KnowledgeStore.open(installation)) {
            assertEquals(invalidated.invalidation(),reopened.current().id());
            assertEquals(List.of(invalidated),((RegistryJournal)reopened).authorityHistory(invalidated.invalidation(),"urn:test:authority"));
        }
    }

    @Test void registryRollbackPreservesApprovalAndHead() throws Exception {
        var installation = install();
        UUID id;
        UUID base;
        var definition = ModelFactory.createDefaultModel();
        definition.createResource("urn:test:item").addProperty(RDFS.label,"synthetic");
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var snapshot = store.current();
            base = snapshot.id();
            var inbox = (RegistrationInbox)store;
            var journal = (RegistryJournal)store;
            var packet = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                    snapshot.metadata().composition(),"key","fingerprint","digest","",UUID.randomUUID(),base);
            id = inbox.admit(packet,definition,() -> {}).pending().id();
            journal.validate(id,base,"plan","reviewer","policy","fixture",definition,Map.of(GRAPH,definition),() -> {});
            var approval = journal.approve(id,base,"plan","reviewer","policy",() -> {});
            assertThrows(IllegalStateException.class, () -> journal.publishApproved(id,base,"plan","publisher","policy",
                    Map.of(GRAPH+"-changed",definition),() -> {}));
            assertThrows(SecurityException.class, () -> journal.publishApproved(id,base,"plan","publisher","policy",
                    Map.of(GRAPH,definition),() -> { throw new SecurityException("expired after staging"); }));
            assertTrue(((Tdb2KnowledgeStore)store).journalEffectsForGraph(GRAPH,new ProviderReadBudget()).isEmpty());
            assertEquals(approval,journal.latest(id).orElseThrow());
            assertEquals(2,journal.inspect(id).recent().size());
            assertEquals(base,store.current().id());
        } finally { definition.close(); }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(base,store.current().id());
            assertEquals("APPROVED",((RegistryJournal)store).latest(id).orElseThrow().state());
        }
    }

    @Test void providerJournalReadUsesCommittedEffectsUnderPrivateBacklog() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var definition = ModelFactory.createDefaultModel();
            try {
                String member = "urn:test:legacy-member";
                definition.createResource(member).addProperty(RDFS.label,"retained member");
                var base = store.current();
                var packet = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                        base.metadata().composition(),"key","fingerprint","digest","",UUID.randomUUID(),base.id());
                UUID registration = store.admit(packet,definition,() -> {}).pending().id();
                var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
                datasetField.setAccessible(true);
                var dataset = (org.apache.jena.query.Dataset) datasetField.get(store);
                var effectDigest = Tdb2KnowledgeStore.class.getDeclaredMethod("effectDigest",Map.class);
                effectDigest.setAccessible(true);
                String digest = (String)effectDigest.invoke(null,Map.of(GRAPH,definition));
                seedProviderApprovalBacklog(store,dataset,digest,base.id());
                store.validate(registration,base.id(),"plan","reviewer","policy","fixture",
                        definition,Map.of(GRAPH,definition),() -> {});
                store.approve(registration,base.id(),"plan","reviewer","policy",() -> {});
                assertTrue(store.providerPublicationEvents(registration,new ProviderReadBudget()).isEmpty());
                var published = store.publishApproved(registration,base.id(),"plan","publisher","policy",
                        Map.of(GRAPH,definition),() -> {});
                assertEquals(List.of(published),store.providerPublicationEvents(registration,new ProviderReadBudget()));
                var equivalent = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                        base.metadata().composition(),"replay","fingerprint","digest","",UUID.randomUUID(),published.snapshot());
                UUID replay = store.admit(equivalent,definition,() -> {}).pending().id();
                store.validate(replay,published.snapshot(),"replay-plan","reviewer","policy","fixture",
                        definition,Map.of(),() -> {});
                store.approve(replay,published.snapshot(),"replay-plan","reviewer","policy",() -> {});
                var noOp = store.publishApproved(replay,published.snapshot(),"replay-plan","publisher","policy",Map.of(),() -> {});
                assertEquals(published.snapshot(),noOp.snapshot());
                assertTrue(store.providerPublicationEvents(replay,new ProviderReadBudget()).isEmpty());
                var withdrawn = store.withdraw(replay,published.snapshot(),GRAPH,member,
                        "publisher","policy","fixture withdrawal",() -> {});
                assertEquals(published,store.latest(registration).orElseThrow());
                assertEquals(noOp,store.latest(replay).orElseThrow());
                assertFalse(store.snapshot(withdrawn.snapshot()).active().contains(GRAPH));
                assertTrue(store.snapshot(withdrawn.base()).active().contains(GRAPH));
                assertTrue(store.nativeOfferingRegistration(member).isEmpty());

                for (int batch = 0; batch < 20; batch++) {
                    store.transaction(true, () -> {
                        for (int i = 0; i < 500; i++)
                            store.recordFailure(replay,withdrawn.snapshot(),"publisher","policy","PUBLISH","fixture");
                        return null;
                    });
                }

                long started = System.nanoTime();
                var budget = new ProviderReadBudget();
                assertEquals(List.of(withdrawn),store.providerPublicationEvents(replay,budget));
                assertEquals(List.of(published),store.providerPublicationEvents(registration,new ProviderReadBudget()));
                long directNanos = System.nanoTime() - started;
                var retained = store.commit(withdrawn.snapshot(),Map.of(),Set.of(GRAPH),Set.of()).snapshot();
                assertTrue(retained.active().contains(GRAPH));
                var found = scanProviderEffectDigest(store,dataset,digest,published.base(),published.snapshot(),null);
                assertTrue(found.committed());
                started = System.nanoTime();
                var reverseBudget = new ProviderReadBudget(10_000,java.time.Duration.ofSeconds(2));
                var limit = assertThrows(IllegalArgumentException.class,
                        () -> scanProviderEffectDigest(store,dataset,digest,withdrawn.snapshot(),retained.id(),reverseBudget));
                assertEquals("PROVIDER_READ_LIMIT",limit.getMessage());
                assertEquals(10_000,reverseBudget.examined());
                long boundedNanos = System.nanoTime() - started;
                started = System.nanoTime();
                var absent = scanProviderEffectDigest(store,dataset,digest,withdrawn.snapshot(),retained.id(),null);
                assertEquals(new EffectDigestProbe(10_002,false),absent);
                assertEquals(retained.id(),store.current().id());
                var indexed = new ProviderReadBudget();
                assertEquals(List.of(published,withdrawn),store.journalEffectsForGraph(GRAPH,indexed));
                assertEquals(3,indexed.examined());
                assertEquals(Set.of(member),store.journalEffectSubjects(published.id(),new ProviderReadBudget()));
                store.transaction(true,() -> {
                    dataset.getNamedModel(PROVIDER_TEST_INBOX)
                            .getResource(PROVIDER_TEST_INBOX+":decision:"+published.id())
                            .removeAll(store.field("effectSubject"));
                    return null;
                });
                assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                        () -> store.journalEffectSubjects(published.id(),new ProviderReadBudget())).getMessage());
                store.transaction(true,() -> {
                    dataset.getNamedModel(PROVIDER_TEST_INBOX)
                            .getResource(PROVIDER_TEST_INBOX+":decision:"+published.id())
                            .addProperty(store.field("effectSubject"),
                                    dataset.getNamedModel(PROVIDER_TEST_INBOX).getResource(member));
                    return null;
                });
                assertEquals(Set.of(member),store.journalEffectSubjects(published.id(),new ProviderReadBudget()));
                assertTrue(store.journalEffectsForGraph(GRAPH+"-unknown",new ProviderReadBudget()).isEmpty());
                System.out.printf(Locale.ROOT,
                        "PROVIDER_JOURNAL exactWork=%d indexWork=%d exactNanos=%d legacyMatchRows=%d legacyAbsentRows=%d absentNanos=%d boundedNanos=%d%n",
                        budget.examined(),indexed.examined(),directNanos,found.rows(),absent.rows(),System.nanoTime() - started,boundedNanos);

                store.transaction(true, () -> {
                    var graph = dataset.getNamedModel(PROVIDER_TEST_INBOX);
                    for (String property : List.of("effectComplete","effectSnapshot","effectGraph","effectRevision",
                            "effectOfferingRevision","effectSubject","effectSubjectDigest"))
                        graph.removeAll(null,store.field(property),null);
                    return null;
                });
                assertEquals("JOURNAL_EFFECT_BACKFILL_PENDING",assertThrows(IllegalStateException.class,
                        () -> store.journalEffectsForGraph(GRAPH,new ProviderReadBudget())).getMessage());
                assertFalse(store.backfillJournalEffects(8));
                var failure = new java.util.concurrent.atomic.AtomicReference<RuntimeException>();
                var interrupted = Thread.startVirtualThread(() -> {
                    Thread.currentThread().interrupt();
                    try { store.backfillJournalEffects(256); }
                    catch (RuntimeException cancelled) { failure.set(cancelled); }
                });
                interrupted.join();
                assertNotNull(failure.get());
                assertEquals(retained.id(),store.currentHead());
                store.close();
                try (var reopened = Tdb2KnowledgeStore.openOwned(installation)) {
                    int batches = 1;
                    while (!reopened.backfillJournalEffects(256))
                        assertTrue(++batches <= 240); // Two bounded passes: effect references and effect subjects.
                    assertEquals(List.of(published,withdrawn),reopened.journalEffectsForGraph(GRAPH,new ProviderReadBudget()));
                    assertEquals(Set.of(member),reopened.journalEffectSubjects(published.id(),new ProviderReadBudget()));
                    assertTrue(reopened.backfillJournalEffects(16));
                    assertEquals(List.of(published,withdrawn),reopened.journalEffectsForGraph(GRAPH,new ProviderReadBudget()));
                    assertEquals(retained.id(),reopened.currentHead());
                    var reopenedDataset = (org.apache.jena.query.Dataset) datasetField.get(reopened);
                    reopened.transaction(true,() -> {
                        var effect = reopenedDataset.getNamedModel(PROVIDER_TEST_INBOX)
                                .getResource(PROVIDER_TEST_INBOX+":decision:"+published.id());
                        effect.removeAll(reopened.field("effectProvider"))
                                .addLiteral(reopened.field("effectProvider"),"other-provider");
                        return null;
                    });
                    assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                            () -> reopened.journalOfferingEffectsForProvider("other-provider",new ProviderReadBudget()))
                            .getMessage());
                    reopened.transaction(true,() -> {
                        var effect = reopenedDataset.getNamedModel(PROVIDER_TEST_INBOX)
                                .getResource(PROVIDER_TEST_INBOX+":decision:"+published.id());
                        effect.removeAll(reopened.field("effectProvider"))
                                .addLiteral(reopened.field("effectProvider"),"provider");
                        return null;
                    });
                    reopened.transaction(true,() -> {
                        var effect = reopenedDataset.getNamedModel(PROVIDER_TEST_INBOX)
                                .getResource(PROVIDER_TEST_INBOX+":decision:"+published.id());
                        var effectGraph = effect.getRequiredProperty(reopened.field("effectGraph"))
                                .getResource().getURI();
                        reopenedDataset.getNamedModel(effectGraph).createResource("urn:test:unauthorized-added-subject")
                                .addProperty(RDFS.label,"tampered");
                        return null;
                    });
                }
                try (var restored = Tdb2KnowledgeStore.openOwned(installation)) {
                    assertEquals("JOURNAL_EFFECT_BACKFILL_PENDING",assertThrows(IllegalStateException.class,
                            () -> restored.journalEffectSubjects(published.id(),new ProviderReadBudget())).getMessage());
                    assertEquals("JOURNAL_EFFECT_INCONSISTENT",assertThrows(IllegalStateException.class,
                            () -> {
                                for (int batch = 0; batch < 240; batch++)
                                    if (restored.backfillJournalEffects(256)) break;
                            }).getMessage());
                }
            } finally { definition.close(); }
        }
    }

    private static final String PROVIDER_TEST_INBOX = "urn:karabakom:storage:registration-inbox";

    @Test void journalBackfillRejectsAmbiguousAndMissingEffectsWithoutAdvancing() throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var storage = (Tdb2KnowledgeStore)store;
            var definition = ModelFactory.createDefaultModel();
            try {
                definition.createResource("urn:test:effect").addProperty(RDFS.label,"effect proof");
                var base = storage.current();
                var packet = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                        base.metadata().composition(),"key","fingerprint","digest","",UUID.randomUUID(),base.id());
                UUID registration = storage.admit(packet,definition,() -> {}).pending().id();
                storage.validate(registration,base.id(),"plan","reviewer","policy","fixture",
                        definition,Map.of(GRAPH,definition),() -> {});
                var approval = storage.approve(registration,base.id(),"plan","reviewer","policy",() -> {});
                var published = storage.publishApproved(registration,base.id(),"plan","publisher","policy",
                        Map.of(GRAPH,definition),() -> {});
                var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
                datasetField.setAccessible(true);
                var dataset = (org.apache.jena.query.Dataset)datasetField.get(storage);
                String approvalRow = PROVIDER_TEST_INBOX + ":decision:" + approval.id();
                String conflict = PROVIDER_TEST_INBOX + ":decision:" + UUID.randomUUID();
                String retainedDigest = storage.transaction(true,() -> {
                    var graph = dataset.getNamedModel(PROVIDER_TEST_INBOX);
                    for (String field : List.of("effectComplete","effectSnapshot","effectGraph"))
                        graph.removeAll(null,storage.field(field),null);
                    graph.createResource(conflict).addLiteral(storage.field("effectSnapshot"),published.snapshot().toString());
                    return graph.getResource(approvalRow).getRequiredProperty(storage.field("effectDigest")).getString();
                });
                assertEquals("JOURNAL_EFFECT_AMBIGUOUS",assertThrows(IllegalStateException.class,
                        () -> storage.backfillJournalEffects(32)).getMessage());
                storage.transaction(true,() -> {
                    var graph = dataset.getNamedModel(PROVIDER_TEST_INBOX);
                    graph.getResource(conflict).removeAll(storage.field("effectSnapshot"));
                    graph.getResource(approvalRow).removeAll(storage.field("effectDigest"));
                    return null;
                });
                assertThrows(IllegalStateException.class,() -> storage.backfillJournalEffects(32));
                assertEquals("JOURNAL_EFFECT_BACKFILL_PENDING",assertThrows(IllegalStateException.class,
                        () -> storage.journalEffectsForGraph(GRAPH,new ProviderReadBudget())).getMessage());
                storage.transaction(true,() -> {
                    dataset.getNamedModel(PROVIDER_TEST_INBOX).getResource(approvalRow)
                            .addLiteral(storage.field("effectDigest"),retainedDigest);
                    return null;
                });
                assertTrue(storage.backfillJournalEffects(32));
                assertEquals(List.of(published),storage.journalEffectsForGraph(GRAPH,new ProviderReadBudget()));
                assertEquals(published.snapshot(),storage.currentHead());
                assertEquals(published,storage.latest(registration).orElseThrow());
            } finally { definition.close(); }
        }
    }

    private static void seedProviderApprovalBacklog(Tdb2KnowledgeStore store, org.apache.jena.query.Dataset dataset,
            String digest, UUID base) {
        store.transaction(true, () -> {
            var graph = dataset.getNamedModel(PROVIDER_TEST_INBOX);
            var json = new com.google.gson.Gson();
            String now = java.time.Instant.now().toString();
            for (int i = 1; i <= 10_000; i++) {
                var privateReceipt = new UUID(0,i);
                var id = new UUID(1,i);
                var rejectedEffect = new UUID(2,i);
                var approval = new RegistryJournal.Decision(id,privateReceipt,"APPROVED",
                        base,null,"plan","reviewer","policy","fixture",now);
                var failure = new RegistryJournal.Decision(rejectedEffect,privateReceipt,"PUBLISH_FAILED",
                        base,null,"plan","publisher","policy","fixture",now);
                var row = graph.createResource(PROVIDER_TEST_INBOX + ":decision:" + id)
                        .addProperty(store.field("effectDigest"),digest).addProperty(store.field("decision"),json.toJson(approval));
                var rejected = graph.createResource(PROVIDER_TEST_INBOX + ":decision:" + rejectedEffect)
                        .addProperty(store.field("previous"),row).addProperty(store.field("decision"),json.toJson(failure));
                graph.createResource(PROVIDER_TEST_INBOX + ":workflow:" + privateReceipt)
                        .addProperty(store.field("latest"),row).addProperty(store.field("lastEvent"),rejected);
            }
            return null;
        });
    }

    private record EffectDigestProbe(int rows, boolean committed) {}

    private static EffectDigestProbe scanProviderEffectDigest(Tdb2KnowledgeStore store, org.apache.jena.query.Dataset dataset,
            String digest, UUID base, UUID snapshot, ProviderReadBudget budget) {
        return store.transaction(false, () -> {
            var graph = dataset.getNamedModel(PROVIDER_TEST_INBOX);
            var json = new com.google.gson.Gson();
            var rows = graph.listResourcesWithProperty(store.field("effectDigest"),digest);
            int count = 0;
            try {
                while (rows.hasNext()) {
                    if (budget != null) budget.examine();
                    var candidate = rows.next();
                    count++;
                    var decision = json.fromJson(candidate.getRequiredProperty(store.field("decision")).getString(),
                            RegistryJournal.Decision.class);
                    if (!decision.state().equals("APPROVED") || !base.equals(decision.base())) continue;
                    var latest = store.latest(decision.registration());
                    if (latest.filter(event -> "PUBLISHED".equals(event.state())
                            && snapshot.equals(event.snapshot())
                            && event.evidence().startsWith(decision.id().toString() + " ")).isPresent())
                        return new EffectDigestProbe(count,true);
                }
            } finally { rows.close(); }
            return new EffectDigestProbe(count,false);
        });
    }

    @Test void qualificationReplayAndConditionalAdvanceStayAtomicAcrossReopen() throws Exception {
        var installation = install();
        var definition = ModelFactory.createDefaultModel();
        definition.createResource("urn:test:item").addProperty(RDFS.label, "synthetic");
        RegistryJournal.Qualification committed;
        var digest = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var base = store.current();
            var inbox = (RegistrationInbox) store;
            var journal = (RegistryJournal) store;
            var packet = new RegistrationInbox.Packet("issuer", "client", "subject", "provider", "1",
                    base.metadata().composition(), "key", "fingerprint", digest, "", UUID.randomUUID(), base.id());
            var id = inbox.admit(packet, definition, () -> {}).pending().id();
            var checks = new java.util.concurrent.atomic.AtomicInteger();
            var first = journal.recordQualification(id, digest, base.id(), "policy", "EXCEPTION_TRIAGE",
                    "{}", checks::incrementAndGet);
            assertEquals(1, checks.get());
            assertEquals(first, journal.recordQualification(id, digest, base.id(), "policy",
                    "EXCEPTION_TRIAGE", "{}", checks::incrementAndGet));
            assertEquals(2, checks.get());
            Runnable denied = () -> { throw new SecurityException("revoked"); };
            assertThrows(SecurityException.class, () -> journal.recordQualification(id, digest, base.id(),
                    "policy", "EXCEPTION_TRIAGE", "{}", denied));
            var stale = assertThrows(IllegalStateException.class, () -> journal.advanceQualification(
                    first.id(), id, digest, base.id(), "changed", "PENDING_CONFIRMATION", "{}", denied));
            assertEquals("QUALIFICATION_STALE", stale.getMessage());
            var evidence = "{\"data\":\"" + "x".repeat(140_000) + "\"}";
            assertThrows(SecurityException.class, () -> journal.advanceQualification(first.id(), id,
                    digest, base.id(), "policy", "PENDING_CONFIRMATION", evidence, denied));
            var member = new RegistryJournal.OfferingLink("offering", "selector", "revision", 1, "assessment", false);
            var batch = new RegistryJournal.OfferingBatch(RegistrationInbox.providerId("issuer", "provider"),
                    List.of(member), Map.of(digest, "[]"));
            assertThrows(SecurityException.class, () -> journal.recordOfferings(first.id(), id, digest,
                    base.id(), "policy", "PENDING_CONFIRMATION", evidence, batch, denied));
            assertTrue(journal.matchingEvidence(Set.of(digest)).isEmpty());
            assertThrows(NoSuchElementException.class, () -> journal.offeringPage(id, null, 0));
            assertEquals(first, journal.qualification(id).orElseThrow());
            committed = journal.advanceQualification(first.id(), id, digest, base.id(), "policy",
                    "PENDING_CONFIRMATION", evidence, checks::incrementAndGet);
            assertEquals(3, checks.get());
            assertNotEquals(first.id(), committed.id());
            assertEquals(evidence, committed.evidence());
            var replay = assertThrows(IllegalStateException.class, () -> journal.advanceQualification(
                    first.id(), id, digest, base.id(), "policy", "PENDING_CONFIRMATION", evidence, denied));
            assertEquals("QUALIFICATION_STALE", replay.getMessage());
        } finally {
            definition.close();
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) {
            var journal = (RegistryJournal) store;
            assertEquals(committed, journal.qualification(committed.registration()).orElseThrow());
            assertEquals(committed.base(), store.current().id());
        }
    }

    @Test void concurrentPublicationExposesOnlyCommittedHeadAndReceipt() throws Exception {
        var installation = install();
        var definition = ModelFactory.createDefaultModel();
        definition.createResource("urn:test:item").addProperty(RDFS.label, "synthetic");
        try (var store = Tdb2KnowledgeStore.create(installation);
                var pool = Executors.newFixedThreadPool(3)) {
            var base = store.current();
            var inbox = (RegistrationInbox) store;
            var journal = (RegistryJournal) store;
            var packet = new RegistrationInbox.Packet("issuer", "client", "subject", "provider", "1",
                    base.metadata().composition(), "key", "fingerprint", "digest", "", UUID.randomUUID(), base.id());
            var receipt = inbox.admit(packet, definition, () -> {}).pending();
            journal.validate(receipt.id(), base.id(), "plan", "reviewer", "policy", "fixture",
                    definition, Map.of(GRAPH, definition), () -> {});
            var approval = journal.approve(receipt.id(), base.id(), "plan", "reviewer", "policy", () -> {});
            var staged = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var publisher = pool.submit(() -> journal.publishApproved(receipt.id(), base.id(), "plan", "publisher",
                    "policy", Map.of(GRAPH, definition), () -> {
                        staged.countDown();
                        try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                        catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    }));
            try {
                assertTrue(staged.await(10, TimeUnit.SECONDS));
                assertEquals(base, pool.submit(store::current).get(10, TimeUnit.SECONDS));
                assertEquals(approval, pool.submit(() -> journal.latest(receipt.id()).orElseThrow()).get(10, TimeUnit.SECONDS));
                assertEquals(receipt, inbox.pending(receipt.id()).orElseThrow());
            } finally { release.countDown(); }
            var published = publisher.get(10, TimeUnit.SECONDS);
            assertEquals("PUBLISHED", published.state());
            assertEquals(published.snapshot(), store.current().id());
            assertEquals(published, journal.latest(receipt.id()).orElseThrow());
            assertEquals(receipt, inbox.pending(receipt.id()).orElseThrow());
            assertEquals(published, journal.publishApproved(receipt.id(), base.id(), "plan", "publisher",
                    "policy", Map.of(GRAPH, definition), () -> {}));
            assertThrows(IllegalStateException.class, () -> store.commit(base.id(),
                    Map.of(GRAPH, definition), Set.of(GRAPH), Set.of()));
            assertEquals(published.snapshot(), store.current().id());
        } finally { definition.close(); }
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3})
    void borrowedRegistryModelsRemainOwnedUntilInterruptedCallReleasesThem(int mode) throws Exception {
        var installation = install();
        var model = ModelFactory.createDefaultModel();
        model.createResource("urn:test:item").addProperty(RDFS.label,"borrowed");
        var accessing = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var returned = new CountDownLatch(1);
        var accesses = new java.util.concurrent.atomic.AtomicInteger();
        var closes = new java.util.concurrent.atomic.AtomicInteger();
        var outcome = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        var borrowed = (Model)java.lang.reflect.Proxy.newProxyInstance(Model.class.getClassLoader(),
                new Class<?>[]{Model.class}, (proxy, method, args) -> {
                    if (method.getName().equals("close")) closes.incrementAndGet();
                    if (accesses.incrementAndGet() == 1) {
                        accessing.countDown();
                        if (!release.await(10, TimeUnit.SECONDS)) throw new AssertionError("model barrier expired");
                    }
                    try { return method.invoke(model,args); }
                    catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
                });
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var snapshot = store.current();
            var inbox = (RegistrationInbox)store;
            var journal = (RegistryJournal)store;
            var packet = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                    snapshot.metadata().composition(),"key","fingerprint","digest","",UUID.randomUUID(),snapshot.id());
            UUID id = null;
            if (mode >= 2) {
                id = inbox.admit(packet,model,() -> {}).pending().id();
                if (mode == 3) {
                    journal.validate(id,snapshot.id(),"plan","reviewer","policy","fixture",model,
                            Map.of(GRAPH,model),() -> {});
                    journal.approve(id,snapshot.id(),"plan","reviewer","policy",() -> {});
                }
            }
            UUID registration = id;
            var caller = new Thread(() -> {
                try {
                    switch (mode) {
                        case 0 -> journal.existingGraphs(snapshot.id(),Set.of("urn:test:item"),borrowed);
                        case 1 -> inbox.admit(packet,borrowed,() -> {});
                        case 2 -> journal.validate(registration,snapshot.id(),"plan","reviewer","policy",
                                "fixture",borrowed,Map.of(GRAPH,borrowed),() -> {});
                        case 3 -> journal.publishApproved(registration,snapshot.id(),"plan","publisher",
                                "policy",Map.of(GRAPH,borrowed),() -> {});
                        default -> throw new AssertionError(mode);
                    }
                } catch (Throwable failure) { outcome.set(failure); }
                finally { returned.countDown(); }
            });
            try {
                caller.start();
                assertTrue(accessing.await(10,TimeUnit.SECONDS));
                caller.interrupt();
                long waitingDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (Arrays.stream(caller.getStackTrace()).noneMatch(frame ->
                        frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                                && frame.getMethodName().equals("join"))
                        && System.nanoTime() < waitingDeadline) Thread.onSpinWait();
                assertTrue(Arrays.stream(caller.getStackTrace()).anyMatch(frame ->
                        frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                                && frame.getMethodName().equals("join")));
                assertEquals(1, returned.getCount());
                assertFalse(model.isClosed());
            } finally { release.countDown(); caller.join(10_000); }
            assertEquals(0, returned.getCount());
            assertTrue(caller.isInterrupted());
            assertNotNull(outcome.get());
            assertEquals(0, closes.get());
            assertFalse(model.isClosed());
            int afterReturn = accesses.get();
            var head = store.current();
            if (mode != 0) assertNotNull(store.commit(head.id(),Map.of(),head.active(),head.references()));
            assertEquals(afterReturn, accesses.get());
        } finally { model.close(); }
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3})
    void abandonedInternalReadOrAdmissionKeepsItsModelUntilWorkerCompletion(int mode) throws Exception {
        boolean write = mode == 1 || mode == 3;
        var installation = install();
        var model = ModelFactory.createDefaultModel();
        model.createResource("urn:test:item").addProperty(RDFS.label,"owned");
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var ended = new CountDownLatch(1);
        try (var store = (Tdb2KnowledgeStore)Tdb2KnowledgeStore.create(installation)) {
            var snapshot = store.current();
            var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            datasetField.setAccessible(true);
            var original = (org.apache.jena.query.Dataset)datasetField.get(store);
            var observed = (org.apache.jena.query.Dataset)java.lang.reflect.Proxy.newProxyInstance(
                    org.apache.jena.query.Dataset.class.getClassLoader(),
                    new Class<?>[]{org.apache.jena.query.Dataset.class}, (proxy, method, args) -> {
                        if (method.getName().equals("begin") && args != null && args.length == 1
                                && args[0] == (write ? org.apache.jena.query.ReadWrite.WRITE : org.apache.jena.query.ReadWrite.READ)) {
                            entered.countDown();
                            if (!release.await(10,TimeUnit.SECONDS)) throw new AssertionError("worker barrier expired");
                        }
                        try { return method.invoke(original,args); }
                        catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
                        finally { if (method.getName().equals("end")) ended.countDown(); }
                    });
            datasetField.set(store,observed);
            var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            var closeFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            Thread closer = null;
            var caller = new Thread(() -> {
                try {
                    if (write) {
                        var packet = new RegistrationInbox.Packet("issuer","client","subject","provider","1",
                                snapshot.metadata().composition(),"key","fingerprint","digest","",UUID.randomUUID(),snapshot.id());
                        ((RegistrationInbox)store).admit(packet,model,() -> {},model::close);
                    } else ((RegistryJournal)store).existingGraphs(snapshot.id(),Set.of("urn:test:item"),model,model::close);
                } catch (Throwable thrown) { failure.set(thrown); }
            });
            try {
                caller.start();
                assertTrue(entered.await(10,TimeUnit.SECONDS));
                caller.interrupt();
                caller.join(10_000);
                assertFalse(caller.isAlive());
                assertNotNull(failure.get());
                assertFalse(model.isClosed());
                if (mode == 2) {
                    var retired = Tdb2KnowledgeStore.class.getDeclaredField("retired");
                    retired.setAccessible(true);
                    retired.setBoolean(store,true);
                }
                if (mode == 3) {
                    var closing = Tdb2KnowledgeStore.class.getDeclaredField("closing");
                    closing.setAccessible(true);
                    closer = new Thread(() -> {
                        try { store.close(); }
                        catch (Throwable thrown) { closeFailure.set(thrown); }
                    });
                    closer.start();
                    long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                    while (!closing.getBoolean(store) && System.nanoTime() < until) Thread.onSpinWait();
                    assertTrue(closing.getBoolean(store));
                    assertTrue(closer.isAlive());
                    assertFalse(model.isClosed());
                }
            } finally { release.countDown(); }
            assertTrue(ended.await(10,TimeUnit.SECONDS));
            if (closer != null) {
                closer.join(10_000);
                assertFalse(closer.isAlive());
            }
            assertNull(closeFailure.get());
        }
        assertTrue(model.isClosed());
    }

    @Test void immutableDefinitionsAndRollbackSurviveReopen() throws Exception {
        var installation = install();
        EnterpriseKnowledgeStore.Snapshot accepted;
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            accepted = store.commit(empty.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of()).snapshot();
            var model = packet();
            accepted = store.commit(accepted.id(), Map.of(GRAPH, model), Set.of(GRAPH), Set.of()).snapshot();
            model.createResource("urn:test:asset").addProperty(RDFS.label, "changed");
            var base = accepted.id();
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(GRAPH, model), Set.of(GRAPH), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(GRAPH+"2", model), Set.of(GRAPH+"2"), Set.of()));
            var invalid = ModelFactory.createDefaultModel();
            invalid.createResource("urn:test:broken").addProperty(RDF.type, invalid.createResource(
                    "https://karabakom.org/karabakom/ontology/core/ResourceVersion"));
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(GRAPH+"2", invalid), Set.of(GRAPH+"2"), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.commit(base, Map.of(), Set.of(GRAPH+"2"), Set.of()));
            assertThrows(IllegalArgumentException.class, () -> store.snapshot(UUID.randomUUID()));
            assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        }
        try (var reopened = Tdb2KnowledgeStore.open(installation)) {
            assertEquals(accepted, reopened.current());
            assertEquals(3, reopened.snapshots().size());
        }
    }

    @Test void conflictingSubjectOriginsCannotEnterPublishedMembership() throws Exception {
        var installation=install();
        var first=ModelFactory.createDefaultModel();
        var second=ModelFactory.createDefaultModel();
        String id="urn:test:split";
        first.createResource(id).addProperty(RDFS.label,"first description");
        second.createResource(id).addProperty(RDFS.label,"second description");
        var graphs=Map.of(GRAPH,first,GRAPH+"2",second);
        try (var store=Tdb2KnowledgeStore.create(installation)) {
            var head=store.current().id();
            var failure=assertThrows(IllegalArgumentException.class,() -> store.commit(head,graphs,graphs.keySet(),Set.of()));
            assertTrue(failure.getMessage().contains("Subject already defined in another packet"));
            assertEquals(head,store.current().id());
        } finally { first.close(); second.close(); }
    }

    @Test void discoveryReadsOnlyGrantedCurrentFactsAndPreservesTheStore() throws Exception {
        var installation = install();
        var graph = org.apache.jena.rdf.model.ModelFactory.createDefaultModel();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var subject = graph.createResource("urn:test:visible");
            subject.addProperty(RDFS.label,"published");
            graph.createResource("urn:test:hidden").addProperty(RDFS.label,"private");
            var snapshot = store.commit(store.current().id(),Map.of(GRAPH,graph),Set.of(GRAPH),Set.of()).snapshot();
            try (var observed = store.describe(Set.of(subject.getURI()),8,System.nanoTime()+1_000_000_000L)) {
                assertEquals(snapshot.id(),observed.snapshot());
                assertEquals(1,observed.model().size());
                assertTrue(observed.model().contains(subject,RDFS.label,"published"));
                var successor = store.commit(snapshot.id(),Map.of(),Set.of(),Set.of(GRAPH)).snapshot();
                try (var current = store.describe(Set.of(subject.getURI()),8,System.nanoTime()+1_000_000_000L)) {
                    assertTrue(current.model().isEmpty());
                    assertEquals(successor.id(),current.snapshot());
                }
                assertEquals(1,observed.model().size());
            }
            var before = store.current();
            String asset = "https://karabakom.org/karabakom/ontology/asset/";
            var result = store.compareOutputClasses(asset+"Application",asset+"DigitalAsset",System.nanoTime()+3_000_000_000L);
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Assessment.ESTABLISHED,result.forward());
            assertEquals(before,store.current());
        } finally { graph.close(); }
    }

    @Test void preparedComparisonUsesOneContextAndPreservesOrderedEvidence() throws Exception {
        var installation = install();
        String offered = "https://karabakom.org/karabakom/ontology/asset/Application";
        String required = "https://karabakom.org/karabakom/ontology/asset/DigitalAsset";
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var control = store.compareOutputClasses(offered, required, System.nanoTime() + TimeUnit.SECONDS.toNanos(5));
            store.prepareDiscoveryReasoning();
            var first = store.compareOutputClasses(offered, required, System.nanoTime() + TimeUnit.SECONDS.toNanos(2));
            assertEquals(control.forward(), first.forward());
            assertEquals(control.relationships(), first.relationships());
            assertEquals(control.evidence(), first.evidence());
            store.prepareDiscoveryReasoning();
            var second = store.compareOutputClasses(required, offered, System.nanoTime() + TimeUnit.SECONDS.toNanos(2));
            assertSame(first.context().orElseThrow(), second.context().orElseThrow());
            assertEquals("DISCOVERY_TIMEOUT", assertThrows(IllegalStateException.class,
                    () -> store.compareOutputClasses(offered, required, System.nanoTime())).getMessage());
            Thread.currentThread().interrupt();
            try {
                assertEquals("DISCOVERY_UNAVAILABLE", assertThrows(IllegalStateException.class,
                        () -> store.compareOutputClasses(offered, required, System.nanoTime() + TimeUnit.SECONDS.toNanos(2))).getMessage());
                assertTrue(Thread.currentThread().isInterrupted());
            } finally { Thread.interrupted(); }
            assertTrue(store.compareOutputClasses(offered, offered, System.nanoTime() + TimeUnit.SECONDS.toNanos(2)).context().isEmpty());
        }
    }

    @Test void identityComparisonChecksClassKindWithoutPreparingInference() throws Exception {
        var installation = install();
        String asset = "https://karabakom.org/karabakom/ontology/asset/Application";
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var match = store.compareOutputClasses(asset, asset, System.nanoTime() + 3_000_000_000L);
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Availability.EXPECTED_KIND,
                    match.offeredAvailability());
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Assessment.ESTABLISHED, match.forward());
            assertTrue(match.context().isEmpty());
            assertTrue(match.checks().isEmpty());
            String absent = "urn:test:absent";
            var unknown = store.compareOutputClasses(absent, absent, System.nanoTime() + 3_000_000_000L);
            assertEquals(org.karabakom.engine.explorer.SemanticMatchResult.Availability.ABSENT,
                    unknown.offeredAvailability());
        }
    }

    @Test void exceptionAfterHeadUpdateAbortsEveryWrite() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            assertThrows(ArithmeticException.class, () -> store.commit(empty.id(), Map.of(GRAPH, packet()),
                    Set.of(GRAPH), Set.of(), () -> { throw new ArithmeticException("controlled failure"); }));
            assertEquals(List.of(empty), store.snapshots());
            assertThrows(IllegalArgumentException.class, () -> store.commit(empty.id(), Map.of(), Set.of(GRAPH), Set.of()));
        }
        try (var store = Tdb2KnowledgeStore.open(installation)) { assertEquals(1, store.snapshots().size()); }
    }

    @Test void applicationIoCauseRollsBackWithoutRetiringTheStore() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var base = store.current();
            var denied = assertThrows(IllegalStateException.class, () -> store.commit(base.id(),
                    Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of(),
                    () -> { throw new IllegalStateException("application validation", new IOException("unrelated input")); }));
            assertEquals("application validation", denied.getMessage());
            assertEquals(base, store.current());
            var accepted = store.commit(base.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of()).snapshot();
            assertEquals(Set.of(GRAPH), accepted.active());
            assertEquals(accepted, store.current());
        }
    }

    @ParameterizedTest @ValueSource(strings={"urn:karabakom:storage:index","urn:karabakom:graph:ontology:karabakom-native",
            "urn:x-arq:UnionGraph","urn:karabakom:enterprise:assertions:../bad"})
    void rejectsReservedGraphs(String name) throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            assertThrows(IllegalArgumentException.class, () -> store.commit(empty.id(), Map.of(name, packet()), Set.of(name), Set.of()));
            assertEquals(List.of(empty), store.snapshots());
        }
    }

    @Test void successorUsesExactHistoricalContractAndAllowsLaterAuthority() throws Exception {
        var installation = install();
        var original = ModelFactory.createDefaultModel();
        org.apache.jena.riot.RDFDataMgr.read(original, Path.of("../karabakom-engine/src/test/resources/integration/machine-temperature.ttl")
                .toUri().toString());
        String prefix = "urn:fixture:factory:";
        String second = GRAPH + "2", governance = "urn:karabakom:enterprise:governance:review";
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var first = store.commit(store.current().id(), Map.of(GRAPH, original), Set.of(GRAPH), Set.of()).snapshot();
            var successor = ModelFactory.createDefaultModel();
            var updated = successor.createResource(prefix+"secondContract");
            var prior = original.getResource(prefix+"sampleContract1");
            // Copy revision properties and give the successor individually owned parameters.
            prior.listProperties().forEachRemaining(statement -> {
                var property = statement.getPredicate();
                switch (property.getLocalName()) {
                    case "versionIdentifier" -> updated.addProperty(property, "2");
                    case "hasParameter" -> {
                        var oldSlot = statement.getResource();
                        var newSlot = successor.createResource(oldSlot.getURI()+"V2");
                        oldSlot.listProperties().forEachRemaining(p -> {
                            if (p.getPredicate().getLocalName().equals("qualifiesParameter"))
                                newSlot.addProperty(p.getPredicate(), successor.createResource(p.getResource().getURI()+"V2"));
                            else if (p.getPredicate().equals(RDFS.label)) newSlot.addProperty(RDFS.label, p.getString()+" (revised)");
                            else newSlot.addProperty(p.getPredicate(), p.getObject());
                        });
                        updated.addProperty(property, newSlot);
                    }
                    default -> updated.addProperty(property, statement.getObject());
                }
            });
            updated.addProperty(successor.createProperty("https://karabakom.org/karabakom/ontology/core/supersedesVersion"),prior);
            var declaration = ModelFactory.createDefaultModel();
            var review = declaration.createResource(prefix+"laterAuthority");
            original.getResource(prefix+"maintenanceAuthority").listProperties().forEachRemaining(
                    st -> review.addProperty(st.getPredicate(), st.getObject()));
            var next = store.commit(first.id(), Map.of(second,successor, governance,declaration),
                    Set.of(second,governance), Set.of(GRAPH)).snapshot();
            String query = "ASK { <urn:fixture:factory:panelOffer1> ?p ?o }";
            try (var historic = store.view(first.id(), false); var current = store.view(next.id(), false);
                    var resolved = store.view(next.id(), true)) {
                assertTrue(ask(historic, query));
                assertFalse(ask(current, query));
                assertTrue(ask(resolved, query));
            }
        }
    }

    private boolean ask(org.karabakom.engine.SemanticEngine engine, String query) {
        return ((org.karabakom.engine.query.AskQueryResult)engine.sparql().execute(query,
                org.karabakom.engine.query.QueryScope.semanticUnion(),org.karabakom.engine.query.QueryOptions.defaults())).answer();
    }

    @ParameterizedTest @ValueSource(strings={"format","current"})
    void invalidMetadataFailsClosedAndReleasesOwnership(String field) throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation)) { assertEquals(1, store.snapshots().size()); }
        var database = org.apache.jena.tdb2.TDB2Factory.connectDataset(directory.resolve("db/database").toString());
        try {
            org.apache.jena.system.Txn.executeWrite(database, () -> {
                var model = database.getNamedModel("urn:karabakom:storage:index");
                var resource = model.getResource("urn:karabakom:storage:store");
                var property = model.getProperty("urn:karabakom:storage:"+field);
                resource.removeAll(property);
                if (field.equals("format")) resource.addProperty(property, "99");
            });
        } finally {
            var graph = database.asDatasetGraph();
            database.close();
            org.apache.jena.tdb2.sys.TDBInternal.expel(graph);
        }
        for (int attempt=0; attempt<2; attempt++)
            assertThrows(IllegalStateException.class, () -> Tdb2KnowledgeStore.open(installation));
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
    }

    @Test void readersSeePreviousHeadWhileWriterHasStagedSuccessor() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var threads = Executors.newFixedThreadPool(3)) {
            var base = store.current();
            var staged = new CountDownLatch(1);
            var inspected = new CountDownLatch(1);
            var writer = threads.submit(() -> store.commit(base.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of(), () -> {
                staged.countDown();
                try { assertTrue(inspected.await(30, TimeUnit.SECONDS)); }
                catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
            }));
            try {
                assertTrue(staged.await(30, TimeUnit.SECONDS));
                var readers = List.of(threads.submit(store::snapshots), threads.submit(store::snapshots));
                for (var reader : readers) assertEquals(List.of(base), reader.get(30, TimeUnit.SECONDS));
            } finally { inspected.countDown(); }
            assertEquals(writer.get().snapshot(), store.current());
        }
    }

    @Test void independentNativeReadersOverlapAndReleaseTheirTransactions() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var source = UUID.randomUUID();
            store.createSource(() -> "owner", source, "config");
            var entered = new CountDownLatch(2);
            var release = new CountDownLatch(1);
            var outcomes = new java.util.concurrent.ConcurrentLinkedQueue<Throwable>();
            var threads = new Thread[2];
            try {
                for (int i = 0; i < threads.length; i++) {
                    threads[i] = new Thread(() -> {
                        try { assertNotNull(store.sourceState(() -> {
                            entered.countDown();
                            try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                            catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                            return "owner";
                        }, source)); }
                        catch (Throwable failure) { outcomes.add(failure); }
                    });
                    threads[i].start();
                }
                assertTrue(entered.await(10, TimeUnit.SECONDS), "both native read transactions must enter");
            } finally {
                release.countDown();
                for (var thread : threads) if (thread != null) thread.join(10_000);
            }
            for (var thread : threads) assertFalse(thread.isAlive());
            assertTrue(outcomes.isEmpty(), outcomes::toString);
            assertNotNull(store.sourceState(() -> "owner", source));
        }
    }

    @Test void failedReadAndNestedFailureReleaseTransactionContext() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var source = UUID.randomUUID();
            store.createSource(() -> "owner", source, "config");
            var failure = assertThrows(IllegalArgumentException.class, () -> store.sourceState(() -> {
                assertThrows(IllegalArgumentException.class, () -> store.sourceState(() -> {
                    throw new IllegalArgumentException("nested read failure");
                }, source));
                throw new IllegalArgumentException("outer read failure");
            }, source));
            assertEquals("outer read failure", failure.getMessage());
            assertNotNull(store.sourceState(() -> "owner", source));
            var written = UUID.randomUUID();
            store.createSource(() -> "owner", written, "config");
            assertNotNull(store.sourceState(() -> "owner", written));
        }
    }

    @Test void detachedViewSurvivesConcurrentReadAndSubsequentWrite() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var threads = Executors.newFixedThreadPool(2)) {
            var base = store.commit(store.current().id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of());
            try (var view = store.view(base.snapshot().id(), false)) {
                var entered = new CountDownLatch(1);
                var release = new CountDownLatch(1);
                var source = UUID.randomUUID();
                store.createSource(() -> "owner", source, "config");
                var reader = threads.submit(() -> store.sourceState(() -> {
                    entered.countDown();
                    try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    return "owner";
                }, source));
                try {
                    assertTrue(entered.await(10, TimeUnit.SECONDS));
                    assertTrue(ask(view, "ASK { <urn:test:asset> <" + RDFS.label.getURI() + "> ?label }"));
                } finally { release.countDown(); }
                assertNotNull(reader.get(10, TimeUnit.SECONDS));
                store.commit(base.snapshot().id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of());
                assertTrue(ask(view, "ASK { <urn:test:asset> <" + RDFS.label.getURI() + "> ?label }"));
            }
        }
    }

    @Test void acquisitionBytesAndPublishedFactsStayDetachedAfterClose() throws Exception {
        var installation = install();
        var source = UUID.randomUUID();
        var attempt = UUID.randomUUID();
        var evidence = "original evidence".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var digest = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(evidence));
        byte[] returned;
        PublishedMembership.PublishedFacts facts;
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            store.createSource(() -> "owner", source, "config");
            store.recordAcquisition(() -> "owner", source, "config", attempt, "receipt", digest, evidence);
            evidence[0] = 'X';
            returned = store.readEvidence(() -> "owner", source, attempt, digest);
            assertEquals("original evidence", new String(returned, java.nio.charset.StandardCharsets.UTF_8));
            var model = packet();
            try {
                model.createResource("urn:test:asset").addProperty(RDFS.seeAlso, model.createResource("urn:test:related"));
                store.commit(store.current().id(), Map.of(GRAPH, model), Set.of(GRAPH), Set.of());
            } finally { model.close(); }
            facts = store.publishedFacts(Set.of("urn:test:asset"));
            assertEquals(Set.of("urn:test:related"), facts.subjects().get("urn:test:asset").get(RDFS.seeAlso.getURI()));
            returned[0] = 'Y';
            assertEquals("original evidence", new String(store.readEvidence(() -> "owner", source, attempt, digest),
                    java.nio.charset.StandardCharsets.UTF_8));
        }
        assertEquals('Y', returned[0]);
        assertEquals(Set.of("urn:test:related"), facts.subjects().get("urn:test:asset").get(RDFS.seeAlso.getURI()));
        assertThrows(UnsupportedOperationException.class, () -> facts.subjects().clear());
        assertThrows(UnsupportedOperationException.class, () -> facts.subjects().get("urn:test:asset").clear());
        assertThrows(UnsupportedOperationException.class,
                () -> facts.subjects().get("urn:test:asset").get(RDFS.seeAlso.getURI()).clear());
    }

    @Test void returnedViewRemainsQueryableAfterStoreClose() throws Exception {
        var installation = install();
        var store = Tdb2KnowledgeStore.create(installation);
        org.karabakom.engine.SemanticEngine view = null;
        try {
            var committed = store.commit(store.current().id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of());
            view = store.view(committed.snapshot().id(), false);
            assertTrue(ask(view, "ASK { <urn:test:asset> <" + RDFS.label.getURI() + "> ?label }"));
        } finally { store.close(); }
        try (var detached = view) {
            assertTrue(ask(detached, "ASK { <urn:test:asset> <" + RDFS.label.getURI() + "> ?label }"));
        }
    }

    @Test void sameStoreNestedTransactionsReuseWorkerAndRejectPromotion() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation)) {
            var source = UUID.randomUUID();
            store.createSource(() -> "owner", source, "config");
            var nestedRead = store.sourceState(() -> {
                assertNotNull(store.sourceState(() -> "owner", source));
                var failure = assertThrows(IllegalStateException.class,
                        () -> store.createSource(() -> "owner", UUID.randomUUID(), "config"));
                assertEquals("READ_TO_WRITE_PROMOTION", failure.getMessage());
                return "owner";
            }, source);
            assertNotNull(nestedRead);
            var nestedWrite = UUID.randomUUID();
            store.createSource(() -> {
                store.createSource(() -> "owner", nestedWrite, "config");
                assertNotNull(store.sourceState(() -> "owner", source));
                return "owner";
            }, UUID.randomUUID(), "config");
            assertNotNull(store.sourceState(() -> "owner", nestedWrite));
            assertNotNull(store.current());
        }
    }

    @Test void racingWritersAndReaders() throws Exception {
        var installation = install();
        try (var store = Tdb2KnowledgeStore.create(installation); var pool = Executors.newFixedThreadPool(4)) {
            var base = store.current();
            var start = new CyclicBarrier(4);
            Callable<Boolean> writer = () -> {
                start.await();
                try { store.commit(base.id(), Map.of(GRAPH, packet()), Set.of(GRAPH), Set.of()); return true; }
                catch (IllegalStateException stale) { assertTrue(stale.getMessage().contains("stale")); return false; }
            };
            Callable<Boolean> reader = () -> {
                start.await();
                for (int i = 0; i < 10; i++) {
                    var history = store.snapshots();
                    assertEquals(base, history.getLast());
                    assertEquals(history.size() == 1 ? Set.of() : Set.of(GRAPH), history.getFirst().active());
                }
                return true;
            };
            var results = pool.invokeAll(List.of(writer, writer, reader, reader));
            assertNotEquals(results.get(0).get(), results.get(1).get());
            assertTrue(results.get(2).get() && results.get(3).get());
            assertEquals(2, store.snapshots().size());
        }
    }

    @Test void queuedWritersEnterInFairOrderWhileReadersRemainAvailable() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var pool = Executors.newFixedThreadPool(4)) {
            var writersField = Tdb2KnowledgeStore.class.getDeclaredField("writers");
            writersField.setAccessible(true);
            var permit = (Semaphore) writersField.get(store);
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var first = pool.submit(() -> store.createSource(() -> {
                entered.countDown();
                try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                return "owner";
            }, UUID.randomUUID(), "config"));
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                var order = new java.util.concurrent.ConcurrentLinkedQueue<Integer>();
                var secondEntered = new java.util.concurrent.atomic.AtomicBoolean();
                var second = pool.submit(() -> store.createSource(() -> {
                    if (secondEntered.compareAndSet(false, true)) order.add(2);
                    return "owner";
                }, UUID.randomUUID(), "config"));
                awaitWriterQueue(permit, 1);
                var thirdEntered = new java.util.concurrent.atomic.AtomicBoolean();
                var third = pool.submit(() -> store.createSource(() -> {
                    if (thirdEntered.compareAndSet(false, true)) order.add(3);
                    return "owner";
                }, UUID.randomUUID(), "config"));
                awaitWriterQueue(permit, 2);
                assertNotNull(pool.submit(store::current).get(10, TimeUnit.SECONDS));
                release.countDown();
                assertNotNull(first.get(10, TimeUnit.SECONDS));
                assertNotNull(second.get(10, TimeUnit.SECONDS));
                assertNotNull(third.get(10, TimeUnit.SECONDS));
                assertEquals(List.of(2, 3), List.copyOf(order));
                assertEquals(1, permit.availablePermits());
                assertNotNull(store.current());
            } finally { release.countDown(); }
        }
    }

    private static void awaitWriterQueue(Semaphore permit, int count) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (permit.getQueueLength() < count && System.nanoTime() < deadline) Thread.onSpinWait();
        assertEquals(count, permit.getQueueLength());
    }

    @Test void waitingWriterProgressesThroughSustainedReadersAndFailedWriterRecoversPermit() throws Exception {
        var installation = install();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
                var pool = Executors.newFixedThreadPool(4)) {
            var writersField = Tdb2KnowledgeStore.class.getDeclaredField("writers");
            writersField.setAccessible(true);
            var permit = (Semaphore) writersField.get(store);
            var source = UUID.randomUUID();
            store.createSource(() -> "owner", source, "config");
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var first = pool.submit(() -> assertThrows(IllegalArgumentException.class,
                    () -> store.createSource(() -> {
                        entered.countDown();
                        try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                        catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                        throw new IllegalArgumentException("writer failed");
                    }, UUID.randomUUID(), "config")));
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                var interruptedFailure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
                var interrupted = new Thread(() -> {
                    try { store.createSource(() -> "owner", UUID.randomUUID(), "config"); }
                    catch (Throwable failure) { interruptedFailure.set(failure); }
                });
                interrupted.start();
                awaitWriterQueue(permit, 1);
                interrupted.interrupt();
                interrupted.join(10_000);
                assertFalse(interrupted.isAlive());
                assertEquals("PERSISTENCE_CALLER_INTERRUPTED", interruptedFailure.get().getMessage());
                assertEquals(0, permit.availablePermits());
                var next = pool.submit(() -> store.createSource(() -> "owner", UUID.randomUUID(), "config"));
                awaitWriterQueue(permit, 1);
                var keepReading = new java.util.concurrent.atomic.AtomicBoolean(true);
                var readCount = new java.util.concurrent.atomic.AtomicInteger();
                var readers = pool.submit(() -> {
                    while (keepReading.get()) {
                        assertNotNull(store.sourceState(() -> "owner", source));
                        readCount.incrementAndGet();
                    }
                });
                try {
                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                    while (readCount.get() < 32 && System.nanoTime() < deadline) Thread.onSpinWait();
                    assertTrue(readCount.get() >= 32);
                    release.countDown();
                    first.get(10, TimeUnit.SECONDS);
                    assertNotNull(next.get(10, TimeUnit.SECONDS));
                    assertFalse(readers.isDone(), "reader workload must remain active through writer completion");
                } finally {
                    keepReading.set(false);
                    readers.get(10, TimeUnit.SECONDS);
                }
                assertEquals(1, permit.availablePermits());
                assertNotNull(store.current());
            } finally { release.countDown(); }
        }
    }

    @Test void locationDoesNotAffectAcceptedOntologyOrPriorDatabase() throws Exception {
        var installation = install();
        var lock = installation.show();
        assertFalse(Files.exists(directory.resolve("db")));
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        var store = Tdb2KnowledgeStore.create(installation);
        var prior = store.current();
        store.close();
        assertThrows(IllegalStateException.class, store::current);
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + STORAGE.replace("directory: db", "directory: newdb"));
        assertEquals(lock, installation.plan());
        try (var fresh = Tdb2KnowledgeStore.create(installation)) {
            assertNotEquals(prior.metadata().store(), fresh.current().metadata().store());
            assertEquals(prior.metadata().composition(), fresh.current().metadata().composition());
        }
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + STORAGE);
        try (var original = Tdb2KnowledgeStore.open(installation)) { assertEquals(prior, original.current()); }
        assertEquals(lock, installation.show());
    }

    @ParameterizedTest @ValueSource(strings={"type: other", "version: 2", "unexpected: true", "directory: !!map {}", "type: tdb2, type: tdb2"})
    void rejectsMalformedStorageConfiguration(String field) throws Exception {
        var config = STORAGE.replace(field.startsWith("version") ? "version: 1" : field.startsWith("directory") ?
                "directory: db" : "type: tdb2", field);
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG + config);
        assertThrows(IllegalArgumentException.class, new Installation(directory)::plan);
    }

    @Test void missingLocalOrExternalTermAbortsCommit() throws Exception {
        var installation = install();
        String core = "https://karabakom.org/karabakom/ontology/core/";
        try (var store = Tdb2KnowledgeStore.create(installation)) {
            var empty = store.current();
            for (boolean external : List.of(false,true)) {
                var m = ModelFactory.createDefaultModel();
                var ref = m.createResource("urn:test:citation").addProperty(RDF.type, m.getResource(core+"SemanticReference"));
                ref.addProperty(m.createProperty(core+"referencedTermKind"),m.getResource(core+"NAMED_INDIVIDUAL"));
                ref.addLiteral(m.createProperty(core+"referencedTermIRI"),m.createTypedLiteral("urn:test:missing",
                        org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                if (external) ref.addLiteral(m.createProperty(core+"referencedOntologyIRI"),m.createTypedLiteral(
                        "urn:test:missingOntology", org.apache.jena.datatypes.xsd.XSDDatatype.XSDanyURI));
                assertThrows(IllegalArgumentException.class, () -> store.commit(empty.id(), Map.of(GRAPH,m), Set.of(GRAPH), Set.of()));
                assertEquals(List.of(empty), store.snapshots());
            }
        }
    }

    @Test void directoryPathOccupiedByFileFailsWithoutReplacement() throws Exception {
        var installation = install();
        var obstruction = Files.writeString(directory.resolve("db"), "existing file");
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
        assertEquals("existing file", Files.readString(obstruction));
    }

    @Test void rejectsUnownedDirectoriesAndMissingConfiguration() throws Exception {
        var installation = install();
        var dir = Files.createDirectory(directory.resolve("db"));
        var foreign = org.apache.jena.tdb2.TDB2Factory.connectDataset(dir.toString());
        try {
            org.apache.jena.system.Txn.executeWrite(foreign, () -> foreign.getDefaultModel().add(packet()));
        } finally {
            var graph = foreign.asDatasetGraph();
            foreign.close();
            org.apache.jena.tdb2.sys.TDBInternal.expel(graph);
        }
        Files.writeString(dir.resolve("other-data"), "keep");
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.open(installation));
        assertEquals("keep", Files.readString(dir.resolve("other-data")));
        Files.writeString(directory.resolve("karabakom.yaml"), CONFIG);
        assertThrows(IOException.class, () -> Tdb2KnowledgeStore.create(installation));
    }
}
