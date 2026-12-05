// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.lang.reflect.Field;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises cancellation decisions against bounded protected workers without a TDB2 installation. */
class PersistenceExecutionTest {
    @Test void queuedDeadlineCancelsWithoutEnteringAndRecoversCapacity() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var callers = new Thread[4];
        var ran = new AtomicBoolean();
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
                    () -> { ran.set(true); return null; }, () -> {}, () -> {}, deadline));
            assertEquals("PERSISTENCE_DEADLINE_CANCELLED", failure.getMessage());
            assertFalse(ran.get());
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
        var outcome = new AtomicReference<Throwable>();
        try {
            var caller = new Thread(() -> {
                try { execution.call(() -> {
                    entered.countDown();
                    try { release.await(); }
                    catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    clean.set(!Thread.currentThread().isInterrupted());
                    return null;
                }, () -> {}, () -> {}, System.nanoTime() + TimeUnit.SECONDS.toNanos(2)); }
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
    }

    @Test void queuedCallerInterruptionIsDefiniteAndNeverRunsTheTask() throws Exception {
        var execution = new PersistenceExecution();
        var entered = new CountDownLatch(4);
        var release = new CountDownLatch(1);
        var callers = new Thread[4];
        var ran = new AtomicBoolean();
        var outcome = new AtomicReference<Throwable>();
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
                try { execution.call(() -> { ran.set(true); return null; }, () -> {}, () -> {}); }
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
