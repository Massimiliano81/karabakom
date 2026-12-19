// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.lang.reflect.Field;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.jena.rdf.model.ModelFactory;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises cancellation decisions against bounded protected workers without a TDB2 installation. */
class PersistenceExecutionTest {
    @Test void providerDeadlineRetainsCallerUntilWorkerReleasesCapacity() throws Exception {
        var execution = new PersistenceExecution();
        var budget = new ProviderReadBudget(10_000,java.time.Duration.ofMillis(100));
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var returned = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
        var caller = new Thread(() -> {
            try {
                execution.call(() -> {
                    entered.countDown();
                    while (release.getCount() != 0) {
                        try { release.await(); }
                        catch (InterruptedException ignored) { /* Protected workers are not interrupted. */ }
                    }
                    budget.checkpoint();
                    return null;
                },() -> {},() -> {},budget.deadline(),null,false,budget);
            } catch (Throwable failure) { outcome.set(failure); }
            finally { returned.set(true); }
        });
        try {
            caller.start();
            assertTrue(entered.await(5,TimeUnit.SECONDS));
            Thread.sleep(250);
            assertFalse(returned.get());
            assertFalse(execution.awaitIdle(TimeUnit.MILLISECONDS.toNanos(10)));
            release.countDown();
            caller.join(5_000);
            assertFalse(caller.isAlive());
            assertEquals("PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN",outcome.get().getMessage());
            assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
        } finally {
            release.countDown();
            caller.join(5_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(5)));
        }
    }

    @Test void repeatedProviderTimeoutsRecoverEveryWorkerPermit() throws Exception {
        var execution = new PersistenceExecution();
        try {
            for (int attempt = 0; attempt < 12; attempt++) {
                var budget = new ProviderReadBudget(10_000,java.time.Duration.ofMillis(20));
                var entered = new CountDownLatch(1);
                var failure = assertThrows(IllegalStateException.class,() -> execution.call(() -> {
                    entered.countDown();
                    long until = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(35);
                    while (System.nanoTime() < until) Thread.onSpinWait();
                    budget.checkpoint();
                    return null;
                },() -> {},() -> {},budget.deadline(),null,false,budget));
                assertTrue(entered.getCount() == 0 || "PERSISTENCE_DEADLINE_CANCELLED".equals(failure.getMessage()));
                assertTrue(Set.of("PERSISTENCE_DEADLINE_CANCELLED","PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN",
                        "PROVIDER_READ_TIMEOUT").contains(failure.getMessage()));
                assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
            }
            assertEquals("healthy",execution.call(() -> "healthy",() -> {},() -> {},
                    System.nanoTime()+TimeUnit.SECONDS.toNanos(1),null,false,
                    new ProviderReadBudget()));
        } finally { execution.stopAdmission(); assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(5))); }
    }

    @Test void rejectedSubmissionReleasesAdmissionAndRunsCallerCleanup() throws Exception {
        var execution = new PersistenceExecution();
        var finished = new java.util.concurrent.atomic.AtomicInteger();
        var ran = new AtomicBoolean();
        execution.stopAdmission();
        var failure = assertThrows(IllegalStateException.class, () -> execution.call(
                () -> { ran.set(true); return null; }, finished::incrementAndGet, () -> {}));
        assertEquals("PERSISTENCE_ADMISSION_REJECTED", failure.getMessage());
        assertFalse(ran.get());
        assertEquals(1, finished.get());
        assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
        assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(1)));
    }

    @Test void borrowedPreAdmissionInterruptionNeverEntersWorker() throws Exception {
        var execution = new PersistenceExecution();
        var ran = new AtomicBoolean();
        var finished = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
        var interruptPreserved = new AtomicBoolean();
        var caller = new Thread(() -> {
            Thread.currentThread().interrupt();
            try { execution.call(() -> { ran.set(true); return null; }, () -> finished.set(true), () -> {},
                    System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true); }
            catch (Throwable failure) { outcome.set(failure); }
            finally { interruptPreserved.set(Thread.currentThread().isInterrupted()); }
        });
        try {
            caller.start();
            caller.join(10_000);
            assertFalse(caller.isAlive());
            assertEquals("PERSISTENCE_CALLER_INTERRUPTED",outcome.get().getMessage());
            assertTrue(interruptPreserved.get());
            assertTrue(finished.get());
            assertFalse(ran.get());
            assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
        } finally { execution.stopAdmission(); assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10))); }
    }

    @Test void borrowedQueuedInterruptionIsDefiniteAndRecoversPermit() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var callers = new Thread[4];
        var ran = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
        var finished = new AtomicBoolean();
        try {
            for (int i = 0; i < callers.length; i++) {
                callers[i] = new Thread(() -> execution.callUninterruptibly(() -> {
                    entered.countDown();
                    try { assertTrue(release.await(10,TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    return null;
                }));
                callers[i].start();
            }
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            var queued = new Thread(() -> {
                try { execution.call(() -> { ran.set(true); return null; }, () -> finished.set(true), () -> {},
                        System.nanoTime() + PersistenceExecution.WAIT_NANOS, null, true); }
                catch (Throwable failure) { outcome.set(failure); }
            });
            queued.start();
            Field field = PersistenceExecution.class.getDeclaredField("workers");
            field.setAccessible(true);
            var workers = (ThreadPoolExecutor)field.get(execution);
            long queueDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (workers.getQueue().isEmpty() && System.nanoTime() < queueDeadline) Thread.onSpinWait();
            assertEquals(1,workers.getQueue().size());
            queued.interrupt();
            queued.join(10_000);
            assertFalse(queued.isAlive());
            assertTrue(queued.isInterrupted());
            assertEquals("PERSISTENCE_CALLER_INTERRUPTED_CANCELLED",outcome.get().getMessage());
            assertFalse(ran.get());
            assertTrue(finished.get());
            assertEquals(4,workers.getActiveCount());
        } finally {
            release.countDown();
            for (var caller : callers) if (caller != null) caller.join(10_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
    }

    @Test void borrowedCancellationRacingWorkerEntryHasSafeReleaseBoundary() throws Exception {
        var execution = new PersistenceExecution();
        var blockersEntered = new CountDownLatch(4);
        var blockerPermits = new java.util.concurrent.Semaphore(0);
        var workEntered = new CountDownLatch(1);
        var workRelease = new CountDownLatch(1);
        var returned = new CountDownLatch(1);
        var outcome = new AtomicReference<Throwable>();
        var workers = new Thread[4];
        try {
            for (int i = 0; i < workers.length; i++) {
                workers[i] = new Thread(() -> execution.callUninterruptibly(() -> {
                    blockersEntered.countDown();
                    blockerPermits.acquireUninterruptibly();
                    return null;
                }));
                workers[i].start();
            }
            assertTrue(blockersEntered.await(10,TimeUnit.SECONDS));
            var caller = new Thread(() -> {
                try { execution.call(() -> {
                    workEntered.countDown();
                    try { assertTrue(workRelease.await(10,TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    return null;
                }, () -> {}, () -> {}, System.nanoTime() + PersistenceExecution.WAIT_NANOS,
                        null, true); }
                catch (Throwable failure) { outcome.set(failure); }
                finally { returned.countDown(); }
            });
            caller.start();
            Field field = PersistenceExecution.class.getDeclaredField("workers");
            field.setAccessible(true);
            var pool = (ThreadPoolExecutor)field.get(execution);
            long queueDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (pool.getQueue().isEmpty() && System.nanoTime() < queueDeadline) Thread.onSpinWait();
            assertEquals(1,pool.getQueue().size());
            Object task = pool.getQueue().peek();
            synchronized (task) {
                blockerPermits.release();
                long entryDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (!pool.getQueue().isEmpty() && System.nanoTime() < entryDeadline) Thread.onSpinWait();
                assertTrue(pool.getQueue().isEmpty());
                caller.interrupt();
                long cancelDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (java.util.Arrays.stream(caller.getStackTrace()).noneMatch(frame ->
                        frame.getClassName().contains("PersistenceExecution$Task")
                                && frame.getMethodName().equals("cancel"))
                        && System.nanoTime() < cancelDeadline) Thread.onSpinWait();
                assertTrue(java.util.Arrays.stream(caller.getStackTrace()).anyMatch(frame ->
                        frame.getClassName().contains("PersistenceExecution$Task")
                                && frame.getMethodName().equals("cancel")));
                assertEquals(1,returned.getCount());
                // Invoke the same synchronized cancellation transition reentrantly while
                // worker entry is blocked on this monitor, fixing the cancellation winner.
                var cancel = task.getClass().getDeclaredMethod("cancel");
                cancel.setAccessible(true);
                assertEquals(Boolean.TRUE,cancel.invoke(task));
            }
            try {
                assertTrue(returned.await(10,TimeUnit.SECONDS));
            } finally { workRelease.countDown(); caller.join(10_000); }
            assertEquals(0,returned.getCount());
            assertTrue(caller.isInterrupted());
            assertNotNull(outcome.get());
            assertEquals("PERSISTENCE_CALLER_INTERRUPTED_CANCELLED", outcome.get().getMessage());
            assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)) == false);
        } finally {
            workRelease.countDown();
            blockerPermits.release(4);
            for (var worker : workers) if (worker != null) worker.join(10_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
        assertEquals(1,workEntered.getCount());
    }

    @Test void borrowedDeadlineWaitsForTaskReleaseAndPreservesModel() throws Exception {
        var execution = new PersistenceExecution();
        var model = ModelFactory.createDefaultModel();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var returned = new CountDownLatch(1);
        var outcome = new AtomicReference<Throwable>();
        var caller = new Thread(() -> {
            try { execution.call(() -> {
                entered.countDown();
                try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                assertFalse(model.isClosed());
                return null;
            }, () -> {}, () -> {}, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(100), model::close, true); }
            catch (Throwable failure) { outcome.set(failure); }
            finally { returned.countDown(); }
        });
        try {
            caller.start();
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            long waitingDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (java.util.Arrays.stream(caller.getStackTrace()).noneMatch(frame ->
                    frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                            && frame.getMethodName().equals("join"))
                    && System.nanoTime() < waitingDeadline) Thread.onSpinWait();
            assertTrue(java.util.Arrays.stream(caller.getStackTrace()).anyMatch(frame ->
                    frame.getClassName().equals("java.util.concurrent.CompletableFuture")
                            && frame.getMethodName().equals("join")));
            assertEquals(1, returned.getCount());
            assertFalse(model.isClosed());
        } finally {
            release.countDown();
            caller.join(10_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertEquals(0, returned.getCount());
        assertEquals("PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN", outcome.get().getMessage());
        assertTrue(model.isClosed());
    }
    @Test void eightAcceptedOperationsBoundQueueAndRecoverAfterFailure() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var completed = new CountDownLatch(8);
        var failures = new java.util.concurrent.ConcurrentLinkedQueue<Throwable>();
        var callers = new Thread[8];
        Field field = PersistenceExecution.class.getDeclaredField("workers");
        field.setAccessible(true);
        var workers = (ThreadPoolExecutor) field.get(execution);
        try {
            for (int i = 0; i < callers.length; i++) {
                final int index = i;
                callers[i] = new Thread(() -> {
                    try { execution.call(() -> {
                        if (index < 4) {
                            entered.countDown();
                            try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                            catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                        }
                        if (index == 4) throw new IllegalArgumentException("expected task failure");
                        return null;
                    }, () -> {}, () -> {}); }
                    catch (Throwable failure) { failures.add(failure); }
                    finally { completed.countDown(); }
                });
                callers[i].start();
                if (i == 3) assertTrue(entered.await(10, TimeUnit.SECONDS));
            }
            long queueDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (workers.getQueue().size() < 4 && System.nanoTime() < queueDeadline) Thread.onSpinWait();
            assertEquals(4, workers.getActiveCount());
            assertEquals(4, workers.getQueue().size());
            assertEquals(0, workers.getQueue().remainingCapacity());
            var rejected = assertThrows(IllegalStateException.class, () -> execution.call(
                    () -> null, () -> {}, () -> {}, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(50)));
            assertEquals("PERSISTENCE_ADMISSION_TIMEOUT", rejected.getMessage());
            release.countDown();
            assertTrue(completed.await(10, TimeUnit.SECONDS));
            assertEquals("recovered", execution.call(() -> "recovered", () -> {}, () -> {}));
        } finally {
            release.countDown();
            for (var caller : callers) if (caller != null) caller.join(10_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertEquals(0, completed.getCount());
        assertEquals(1, failures.size());
        assertEquals("expected task failure", failures.peek().getMessage());
        assertTrue(execution.awaitIdle(TimeUnit.SECONDS.toNanos(1)));
    }
    @Test void queuedDeadlineCancelsWithoutEnteringAndRecoversCapacity() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var callers = new Thread[4];
        var ran = new AtomicBoolean();
        var cleanup = new java.util.concurrent.atomic.AtomicInteger();
        try {
            for (int i = 0; i < callers.length; i++) {
                callers[i] = new Thread(() -> execution.callUninterruptibly(() -> {
                    entered.countDown();
                    try { release.await(); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    return null;
                }));
                callers[i].start();
            }
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(100);
            var failure = assertThrows(IllegalStateException.class, () -> execution.call(
                    () -> { ran.set(true); return null; }, () -> {}, () -> {}, deadline, () -> {
                        cleanup.incrementAndGet();
                        throw new IllegalStateException("cleanup failed");
                    }));
            assertEquals("PERSISTENCE_DEADLINE_CANCELLED", failure.getMessage());
            assertEquals("cleanup failed", failure.getSuppressed()[0].getMessage());
            assertFalse(ran.get());
            assertEquals(1, cleanup.get());
            assertFalse(execution.awaitIdle(TimeUnit.MILLISECONDS.toNanos(50)));
        } finally {
            release.countDown();
            for (var caller : callers) if (caller != null) caller.join(10_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
    }

    @Test void activeDeadlineDoesNotInterruptProtectedWorker() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var clean = new AtomicBoolean();
        var cleanup = new java.util.concurrent.atomic.AtomicInteger();
        var outcome = new AtomicReference<Throwable>();
        try {
            var caller = new Thread(() -> {
                try { execution.call(() -> {
                    entered.countDown();
                    try { release.await(); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    clean.set(!Thread.currentThread().isInterrupted());
                    return null;
                }, () -> {}, () -> {}, System.nanoTime() + TimeUnit.SECONDS.toNanos(2), cleanup::incrementAndGet); }
                catch (Throwable failure) { outcome.set(failure); }
            });
            caller.start();
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            caller.join(10_000);
            assertFalse(caller.isAlive());
            assertEquals("PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN", outcome.get().getMessage());
        } finally {
            release.countDown();
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertTrue(clean.get());
        assertEquals(1, cleanup.get());
    }

    @Test void queuedCallerInterruptionIsDefiniteAndNeverRunsTheTask() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var callers = new Thread[4];
        var ran = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
        var cleanup = new java.util.concurrent.atomic.AtomicInteger();
        try {
            for (int i = 0; i < callers.length; i++) {
                callers[i] = new Thread(() -> execution.callUninterruptibly(() -> {
                    entered.countDown();
                    try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    assertFalse(Thread.currentThread().isInterrupted());
                    return null;
                }));
                callers[i].start();
            }
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            var queued = new Thread(() -> {
                try { execution.call(() -> { ran.set(true); return null; }, () -> {}, () -> {},
                        System.nanoTime() + PersistenceExecution.WAIT_NANOS, cleanup::incrementAndGet); }
                catch (Throwable failure) { outcome.set(failure); }
            });
            queued.start();
            Field field = PersistenceExecution.class.getDeclaredField("workers");
            field.setAccessible(true);
            var workers = (ThreadPoolExecutor) field.get(execution);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (workers.getQueue().isEmpty() && System.nanoTime() < deadline) Thread.onSpinWait();
            assertEquals(1, workers.getQueue().size());
            queued.interrupt();
            queued.join(10_000);
            assertFalse(queued.isAlive());
            assertTrue(queued.isInterrupted());
            assertEquals("PERSISTENCE_CALLER_INTERRUPTED_CANCELLED", outcome.get().getMessage());
            assertFalse(ran.get());
            assertEquals(1, cleanup.get());
        } finally {
            release.countDown();
            for (var caller : callers) if (caller != null) caller.join(10_000);
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
    }

    @Test void commitDecisionWinsWithoutInterruptingTheWorker() throws Exception {
        var execution = new PersistenceExecution();
        var decided = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var cleanWorker = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
        try {
            var caller = new Thread(() -> {
                try { execution.call(() -> {
                    assertTrue(execution.commitDecision());
                    decided.countDown();
                    try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    cleanWorker.set(!Thread.currentThread().isInterrupted());
                    return null;
                }, () -> {}, () -> {}); }
                catch (Throwable failure) { outcome.set(failure); }
            });
            caller.start();
            assertTrue(decided.await(10, TimeUnit.SECONDS));
            caller.interrupt();
            caller.join(10_000);
            assertFalse(caller.isAlive());
            assertTrue(caller.isInterrupted());
            assertEquals("PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN", outcome.get().getMessage());
            release.countDown();
        } finally {
            release.countDown();
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertTrue(cleanWorker.get());
    }

    @Test void callerCancellationWinsBeforeCommitDecision() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var decision = new AtomicReference<Boolean>();
        var workerInterrupted = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
        try {
            var caller = new Thread(() -> {
                try { execution.call(() -> {
                    entered.countDown();
                    try { assertTrue(release.await(10, TimeUnit.SECONDS)); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    workerInterrupted.set(Thread.currentThread().isInterrupted());
                    decision.set(execution.commitDecision());
                    return null;
                }, () -> {}, () -> {}); }
                catch (Throwable failure) { outcome.set(failure); }
            });
            caller.start();
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            caller.interrupt();
            caller.join(10_000);
            assertFalse(caller.isAlive());
            assertEquals("PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN", outcome.get().getMessage());
            release.countDown();
        } finally {
            release.countDown();
            execution.stopAdmission();
            assertTrue(execution.awaitDrain(TimeUnit.SECONDS.toNanos(10)));
        }
        assertEquals(Boolean.FALSE, decision.get());
        assertFalse(workerInterrupted.get());
    }
}
