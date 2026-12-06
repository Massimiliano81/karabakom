// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.channels.FileChannel;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.apache.jena.query.Dataset;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.setup.Installation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Injects failures at the native transaction calls to check phase and exception accounting.
 * These tests do not establish recovery from real media or TDB2 file failure. */
class TransactionFailureTest {
    private static final class NativeCalls implements AutoCloseable {
        final PersistenceExecution execution = new PersistenceExecution();
        final Tdb2KnowledgeStore store;
        RuntimeException commitFailure;
        RuntimeException abortFailure;
        RuntimeException endFailure;
        RuntimeException bodyFailure;
        int commits;
        int aborts;
        int ends;
        final java.util.concurrent.atomic.AtomicInteger concurrentEnds = new java.util.concurrent.atomic.AtomicInteger();

        NativeCalls() throws Exception {
            var dataset = (Dataset) Proxy.newProxyInstance(Dataset.class.getClassLoader(), new Class<?>[]{Dataset.class},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "begin" -> { return null; }
                            case "commit" -> { commits++; if (commitFailure != null) throw commitFailure; return null; }
                            case "abort" -> { aborts++; if (abortFailure != null) throw abortFailure; return null; }
                            case "end" -> { ends++; concurrentEnds.incrementAndGet(); if (endFailure != null) throw endFailure; return null; }
                            case "getNamedModel" -> { if (bodyFailure != null) throw bodyFailure; return null; }
                            default -> throw new AssertionError("Unexpected native call " + method.getName());
                        }
                    });
            var constructor = Tdb2KnowledgeStore.class.getDeclaredConstructor(Dataset.class,
                    Installation.ConfiguredStorage.class, FileChannel.class, PersistenceExecution.class);
            constructor.setAccessible(true);
            store = constructor.newInstance(dataset, null, null, execution);
        }

        <T> T call(boolean write, Supplier<T> body) throws Exception {
            var transaction = Tdb2KnowledgeStore.class.getDeclaredMethod("transaction", boolean.class, Supplier.class);
            transaction.setAccessible(true);
            try { return (T) transaction.invoke(store, write, body); }
            catch (InvocationTargetException failed) {
                if (failed.getCause() instanceof RuntimeException runtime) throw runtime;
                throw failed;
            }
        }

        <T> T write(Supplier<T> body) throws Exception { return call(true, body); }
        <T> T read(Supplier<T> body) throws Exception { return call(false, body); }

        <T> T borrowedWrite(Supplier<T> body) throws Exception {
            var transaction = Tdb2KnowledgeStore.class.getDeclaredMethod("transaction", boolean.class,
                    Supplier.class, long.class, Runnable.class, boolean.class);
            transaction.setAccessible(true);
            try { return (T)transaction.invoke(store, true, body,
                    System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true); }
            catch (InvocationTargetException failed) {
                if (failed.getCause() instanceof RuntimeException runtime) throw runtime;
                throw failed;
            }
        }

        @Override public void close() {
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
    }

    @Test void commitFailureKeepsPrimaryAndSkipsAbort() throws Exception {
        try (var nativeCalls = new NativeCalls()) {
            var primary = new IllegalStateException("prepare failed");
            var cleanup = new IllegalStateException("end failed");
            nativeCalls.commitFailure = primary;
            nativeCalls.endFailure = cleanup;
            var failure = assertThrows(IllegalStateException.class, () -> nativeCalls.write(() -> "value"));
            assertEquals("PERSISTENCE_OUTCOME_UNCERTAIN_COMMIT", failure.getMessage());
            assertSame(primary, failure.getCause());
            assertSame(cleanup, primary.getSuppressed()[0]);
            assertEquals(1, nativeCalls.commits);
            assertEquals(0, nativeCalls.aborts);
            assertEquals(1, nativeCalls.ends);
            assertEquals("PERSISTENCE_UNAVAILABLE", assertThrows(IllegalStateException.class,
                    () -> nativeCalls.write(() -> "later")).getMessage());
        }
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 2, 3, 4})
    void borrowedCancellationPreservesNativeFailureAfterInputRelease(int mode) throws Exception {
        var model = ModelFactory.createDefaultModel();
        try (var nativeCalls = new NativeCalls()) {
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var returned = new CountDownLatch(1);
            var outcome = new AtomicReference<Throwable>();
            var domain = new IllegalArgumentException("domain primary");
            var commit = new IllegalStateException("native commit");
            var abort = new IllegalStateException("native abort");
            var end = new IllegalStateException("native end");
            if (mode == 1) nativeCalls.commitFailure = commit;
            if (mode == 2) { nativeCalls.abortFailure = abort; nativeCalls.endFailure = end; }
            if (mode == 3) nativeCalls.endFailure = end;
            var caller = new Thread(() -> {
                try { nativeCalls.borrowedWrite(() -> {
                    model.isEmpty();
                    if (mode == 1 || mode == 3 || mode == 4) assertTrue(nativeCalls.execution.commitDecision());
                    entered.countDown();
                    try { assertTrue(release.await(10,TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    model.size();
                    if (mode == 0 || mode == 2) throw domain;
                    return "committed";
                }); }
                catch (Throwable failure) { outcome.set(failure); }
                finally { returned.countDown(); }
            });
            try {
                caller.start();
                assertTrue(entered.await(10,TimeUnit.SECONDS));
                caller.interrupt();
                long waitingDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (java.util.Arrays.stream(caller.getStackTrace()).noneMatch(frame ->
                        frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                                && frame.getMethodName().equals("join"))
                        && System.nanoTime() < waitingDeadline) Thread.onSpinWait();
                assertTrue(java.util.Arrays.stream(caller.getStackTrace()).anyMatch(frame ->
                        frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                                && frame.getMethodName().equals("join")));
                assertEquals(1,returned.getCount());
                assertFalse(model.isClosed());
            } finally { release.countDown(); caller.join(10_000); }
            assertEquals(0,returned.getCount());
            assertTrue(caller.isInterrupted());
            assertFalse(model.isClosed());
            if (mode == 0) {
                assertSame(domain,outcome.get());
                assertEquals(1,nativeCalls.aborts);
                return;
            }
            var failure = assertInstanceOf(IllegalStateException.class,outcome.get());
            if (mode == 4) {
                assertEquals("PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN",failure.getMessage());
                assertEquals(1,nativeCalls.commits);
                nativeCalls.store.requireAvailable();
                return;
            }
            switch (mode) {
                case 1 -> { assertEquals("PERSISTENCE_OUTCOME_UNCERTAIN_COMMIT",failure.getMessage());
                    assertSame(commit,failure.getCause()); }
                case 2 -> { assertEquals("PERSISTENCE_OUTCOME_UNCERTAIN_CLEANUP",failure.getMessage());
                    assertSame(domain,failure.getCause());
                    assertSame(abort,domain.getSuppressed()[0]);
                    assertSame(end,abort.getSuppressed()[0]); }
                case 3 -> { assertEquals("PERSISTENCE_COMMITTED_STORE_UNAVAILABLE",failure.getMessage());
                    assertSame(end,failure.getCause()); }
                default -> throw new AssertionError(mode);
            }
            assertEquals("PERSISTENCE_UNAVAILABLE",assertThrows(IllegalStateException.class,
                    nativeCalls.store::requireAvailable).getMessage());
        } finally { model.close(); }
    }

    @Test void abortAndEndFailurePreserveDomainPrimaryAndRetire() throws Exception {
        try (var nativeCalls = new NativeCalls()) {
            var primary = new IllegalArgumentException("domain failure");
            var abort = new IllegalStateException("abort failed");
            var end = new IllegalStateException("end failed");
            nativeCalls.abortFailure = abort;
            nativeCalls.endFailure = end;
            var failure = assertThrows(IllegalStateException.class, () -> nativeCalls.write(() -> { throw primary; }));
            assertEquals("PERSISTENCE_OUTCOME_UNCERTAIN_CLEANUP", failure.getMessage());
            assertSame(primary, failure.getCause());
            assertSame(abort, primary.getSuppressed()[0]);
            assertSame(end, abort.getSuppressed()[0]);
            assertEquals(0, nativeCalls.commits);
            assertEquals(1, nativeCalls.aborts);
            assertEquals(1, nativeCalls.ends);
            assertEquals("PERSISTENCE_UNAVAILABLE", assertThrows(IllegalStateException.class,
                    () -> nativeCalls.write(() -> "later")).getMessage());
        }
    }

    @Test void successfulCommitWithEndFailureIsNotReportedAsRollback() throws Exception {
        try (var nativeCalls = new NativeCalls()) {
            nativeCalls.endFailure = new IllegalStateException("end failed");
            var failure = assertThrows(IllegalStateException.class, () -> nativeCalls.write(() -> "committed"));
            assertEquals("PERSISTENCE_COMMITTED_STORE_UNAVAILABLE", failure.getMessage());
            assertSame(nativeCalls.endFailure, failure.getCause());
            assertEquals(1, nativeCalls.commits);
            assertEquals(0, nativeCalls.aborts);
        }
    }

    @Test void injectedStoreOriginBodyFailureRetiresOnlyItsOwner() throws Exception {
        try (var affected = new NativeCalls(); var other = new NativeCalls()) {
            var file = new org.apache.jena.dboe.base.file.FileException("injected file read");
            file.setStackTrace(new StackTraceElement[]{
                    new StackTraceElement("org.apache.jena.dboe.base.file.FileBase", "read", "FileBase.java", 1),
                    new StackTraceElement(Tdb2KnowledgeStore.class.getName(), "index", "Tdb2KnowledgeStore.java", 1)});
            affected.bodyFailure = file;
            var propagated = assertThrows(IllegalStateException.class, () -> other.write(() -> {
                affected.store.current();
                return null;
            }));
            assertEquals("PERSISTENCE_STORAGE_FAILURE", propagated.getMessage());
            assertSame(file, propagated.getCause());
            assertEquals("PERSISTENCE_UNAVAILABLE", assertThrows(IllegalStateException.class,
                    affected.store::current).getMessage());
            assertEquals("healthy", other.write(() -> "healthy"));
        }
    }

    @Test void activeReadCannotReleaseAResultAfterRetirement() throws Exception {
        try (var nativeCalls = new NativeCalls()) {
            var entered = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            var outcome = new AtomicReference<Object>();
            var reader = new Thread(() -> {
                try { outcome.set(nativeCalls.read(() -> {
                    entered.countDown();
                    try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    return "trusted";
                })); }
                catch (Throwable failure) { outcome.set(failure); }
            });
            reader.start();
            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                nativeCalls.commitFailure = new IllegalStateException("injected commit failure");
                assertEquals("PERSISTENCE_OUTCOME_UNCERTAIN_COMMIT", assertThrows(IllegalStateException.class,
                        () -> nativeCalls.write(() -> "write")).getMessage());
            } finally { release.countDown(); }
            reader.join(10_000);
            assertFalse(reader.isAlive());
            assertInstanceOf(IllegalStateException.class, outcome.get());
            assertEquals("PERSISTENCE_UNAVAILABLE", ((IllegalStateException) outcome.get()).getMessage());
        }
    }

    @Test void queuedReadSkipsNativeEntryAfterRetirement() throws Exception {
        try (var nativeCalls = new NativeCalls()) {
            var entered = new CountDownLatch(4);
            var release = new CountDownLatch(1);
            var outcomes = new java.util.concurrent.ConcurrentLinkedQueue<Object>();
            var callers = new java.util.ArrayList<Thread>();
            var workersField = PersistenceExecution.class.getDeclaredField("workers");
            workersField.setAccessible(true);
            var workers = (java.util.concurrent.ThreadPoolExecutor) workersField.get(nativeCalls.execution);
            var queuedBody = new java.util.concurrent.atomic.AtomicBoolean();
            var workerInterrupted = new java.util.concurrent.atomic.AtomicBoolean();
            try {
                for (int i = 0; i < 4; i++) {
                    var caller = new Thread(() -> {
                        try { outcomes.add(nativeCalls.read(() -> {
                            entered.countDown();
                            try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                            catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                            if (Thread.currentThread().isInterrupted()) workerInterrupted.set(true);
                            return "late";
                        })); }
                        catch (Throwable failure) { outcomes.add(failure); }
                    });
                    callers.add(caller);
                    caller.start();
                }
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                var queued = new Thread(() -> {
                    try { outcomes.add(nativeCalls.read(() -> { queuedBody.set(true); return "queued"; })); }
                    catch (Throwable failure) { outcomes.add(failure); }
                });
                callers.add(queued);
                queued.start();
                long bound = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (workers.getQueue().isEmpty() && System.nanoTime() < bound) Thread.onSpinWait();
                assertEquals(1, workers.getQueue().size());
                var retire = Tdb2KnowledgeStore.class.getDeclaredMethod("retire", Throwable.class);
                retire.setAccessible(true);
                retire.invoke(nativeCalls.store, new IllegalStateException("injected retirement"));
                assertEquals("PERSISTENCE_UNAVAILABLE", assertThrows(IllegalStateException.class,
                        () -> nativeCalls.read(() -> "new")).getMessage());
            } finally { release.countDown(); }
            for (var caller : callers) {
                caller.join(10_000);
                assertFalse(caller.isAlive());
            }
            assertFalse(queuedBody.get());
            assertFalse(workerInterrupted.get());
            assertEquals(4, nativeCalls.concurrentEnds.get());
            assertEquals(5, outcomes.size());
            assertTrue(outcomes.stream().allMatch(outcome -> outcome instanceof IllegalStateException state
                    && "PERSISTENCE_UNAVAILABLE".equals(state.getMessage())), outcomes::toString);
            assertTrue(nativeCalls.execution.awaitIdle(TimeUnit.SECONDS.toNanos(10)));
        }
    }
}
