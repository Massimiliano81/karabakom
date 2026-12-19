// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/** Bounded, store-owned execution of TDB2 work on threads that application callers never interrupt.
 * A caller may abandon its wait; accepted work then either skips entry or completes natively. */
final class PersistenceExecution {
    static final long WAIT_NANOS = TimeUnit.SECONDS.toNanos(120);
    private static final AtomicInteger STORES = new AtomicInteger();
    private final Semaphore capacity = new Semaphore(8, true);
    private final ThreadPoolExecutor workers;
    private static final ThreadLocal<Task<?>> CURRENT = new ThreadLocal<>();

    PersistenceExecution() {
        int store = STORES.incrementAndGet();
        workers = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(4),
                task -> {
                    var thread = new Thread(task, "karabakom-tdb2-" + store);
                    thread.setDaemon(false);
                    return thread;
                }, new ThreadPoolExecutor.AbortPolicy());
    }

    <T> T callUninterruptibly(Supplier<T> work) {
        boolean interrupted = Thread.interrupted();
        long deadline = System.nanoTime() + WAIT_NANOS;
        try {
            while (true) {
                try {
                    if (!capacity.tryAcquire(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS))
                        throw new IllegalStateException("PERSISTENCE_ADMISSION_TIMEOUT");
                    break;
                } catch (InterruptedException ignored) { interrupted = true; }
            }
            var task = new Task<>(work, () -> {});
            try { workers.execute(task); }
            catch (RuntimeException rejected) {
                capacity.release();
                throw new IllegalStateException("PERSISTENCE_ADMISSION_REJECTED", rejected);
            }
            try { return task.result.join(); }
            catch (CompletionException failed) {
                if (failed.getCause() instanceof RuntimeException runtime) throw runtime;
                if (failed.getCause() instanceof Error error) throw error;
                throw new IllegalStateException("PERSISTENCE_EXECUTION_FAILED", failed.getCause());
            }
        } finally { if (interrupted || Thread.interrupted()) Thread.currentThread().interrupt(); }
    }

    <T> T call(Supplier<T> work, Runnable finished, Runnable admissionCheck) {
        return call(work, finished, admissionCheck, System.nanoTime() + WAIT_NANOS);
    }

    <T> T call(Supplier<T> work, Runnable finished, Runnable admissionCheck, long deadline) {
        return call(work, finished, admissionCheck, deadline, null);
    }

    <T> T call(Supplier<T> work, Runnable finished, Runnable admissionCheck, long deadline,
            Runnable abandonedCleanup) {
        return call(work, finished, admissionCheck, deadline, abandonedCleanup, false);
    }

    <T> T call(Supplier<T> work, Runnable finished, Runnable admissionCheck, long deadline,
            Runnable abandonedCleanup, boolean borrowedInput) {
        return call(work,finished,admissionCheck,deadline,abandonedCleanup,borrowedInput,null);
    }

    <T> T call(Supplier<T> work, Runnable finished, Runnable admissionCheck, long deadline,
            Runnable abandonedCleanup, boolean borrowedInput, ProviderReadBudget providerBudget) {
        try {
            if (!capacity.tryAcquire(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS))
                throw new IllegalStateException("PERSISTENCE_ADMISSION_TIMEOUT");
        } catch (InterruptedException interrupted) {
            finished.run();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("PERSISTENCE_CALLER_INTERRUPTED", interrupted);
        } catch (RuntimeException failure) {
            finished.run();
            throw failure;
        }
        if (deadline - System.nanoTime() <= 0) {
            capacity.release();
            finished.run();
            throw new IllegalStateException("PERSISTENCE_ADMISSION_TIMEOUT");
        }
        var task = new Task<>(work, finished, abandonedCleanup);
        try {
            synchronized (this) {
                admissionCheck.run();
                if (deadline - System.nanoTime() <= 0)
                    throw new IllegalStateException("PERSISTENCE_ADMISSION_TIMEOUT");
                workers.execute(task);
            }
        }
        catch (RuntimeException rejected) {
            capacity.release();
            finished.run();
            if ("PERSISTENCE_UNAVAILABLE".equals(rejected.getMessage())
                    || "PERSISTENCE_ADMISSION_TIMEOUT".equals(rejected.getMessage())) throw rejected;
            throw new IllegalStateException("PERSISTENCE_ADMISSION_REJECTED", rejected);
        }
        try {
            try { return task.result.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS); }
            catch (TimeoutException expired) {
                if (providerBudget != null) providerBudget.cancelForDeadline();
                boolean beforeEntry = task.cancel();
                var failure = new IllegalStateException(beforeEntry ? "PERSISTENCE_DEADLINE_CANCELLED"
                        : "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN", expired);
                task.noteAbandonment(failure);
                if (borrowedInput) task.throwNativeFailureAfterRelease();
                throw failure;
            }
            catch (InterruptedException interrupted) {
                if (providerBudget != null) providerBudget.cancelForInterruption();
                boolean beforeEntry = task.cancel();
                Thread.currentThread().interrupt();
                var failure = new IllegalStateException(beforeEntry ? "PERSISTENCE_CALLER_INTERRUPTED_CANCELLED"
                        : "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN", interrupted);
                task.noteAbandonment(failure);
                if (borrowedInput) task.throwNativeFailureAfterRelease();
                throw failure;
            } catch (ExecutionException failed) {
                if (failed.getCause() instanceof RuntimeException runtime) throw runtime;
                if (failed.getCause() instanceof Error error) throw error;
                throw new IllegalStateException("PERSISTENCE_EXECUTION_FAILED", failed.getCause());
            }
        } finally {
            // Task release follows the last protected use, including transaction cleanup.
            // join does not abandon the borrow on repeated caller interruption.
            if (borrowedInput || providerBudget != null) task.inputReleased.join();
        }
    }

    void stopAdmission() { workers.shutdown(); }

    boolean onProtectedWorker() {
        Task<?> task = CURRENT.get();
        return task != null && task.owner == this;
    }

    boolean awaitIdle(long nanos) {
        boolean interrupted = false;
        long end = System.nanoTime() + nanos;
        try {
            while (true) {
                try {
                    if (!capacity.tryAcquire(8, Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS)) return false;
                    capacity.release(8);
                    return true;
                } catch (InterruptedException ignored) { interrupted = true; }
            }
        } finally { if (interrupted) Thread.currentThread().interrupt(); }
    }

    boolean commitDecision() {
        Task<?> task = CURRENT.get();
        if (task == null) throw new IllegalStateException("No protected persistence task");
        synchronized (task) {
            if (task.cancelled) return false;
            task.committing = true;
            return true;
        }
    }

    boolean awaitDrain(long nanos) {
        boolean interrupted = false;
        try {
            long end = System.nanoTime() + nanos;
            while (true) {
                try { return workers.awaitTermination(Math.max(0, end - System.nanoTime()), TimeUnit.NANOSECONDS); }
                catch (InterruptedException ignored) { interrupted = true; }
            }
        } finally { if (interrupted) Thread.currentThread().interrupt(); }
    }

    private final class Task<T> implements Runnable {
        private final PersistenceExecution owner = PersistenceExecution.this;
        private final Supplier<T> work;
        private final Runnable finished;
        private final Runnable abandonedCleanup;
        private final CompletableFuture<T> result = new CompletableFuture<>();
        private final CompletableFuture<Void> inputReleased = new CompletableFuture<>();
        private boolean entered;
        private boolean cancelled;
        private boolean committing;
        private boolean released;
        private boolean abandoned;
        private boolean cleaned;
        private Throwable cleanupFailure;
        private IllegalStateException abandonmentFailure;

        Task(Supplier<T> work, Runnable finished) { this(work, finished, null); }

        Task(Supplier<T> work, Runnable finished, Runnable abandonedCleanup) {
            this.work = work;
            this.finished = finished;
            this.abandonedCleanup = abandonedCleanup;
        }

        void throwNativeFailureAfterRelease() {
            inputReleased.join();
            try { result.join(); }
            catch (CompletionException failed) {
                Throwable cause = failed.getCause();
                if (cause instanceof IllegalStateException state
                        && "PERSISTENCE_CANCELLED".equals(state.getMessage())) return;
                if (cause instanceof RuntimeException runtime) throw runtime;
                if (cause instanceof Error error) throw error;
                throw new IllegalStateException("PERSISTENCE_EXECUTION_FAILED", cause);
            }
        }

        synchronized boolean cancel() {
            boolean beforeEntry = !entered;
            if (!committing) cancelled = true;
            abandoned = true;
            if (!entered && workers.remove(this)) {
                try { result.completeExceptionally(new IllegalStateException("PERSISTENCE_CANCELLED")); }
                finally { release(); }
            }
            cleanupIfAbandoned();
            return beforeEntry;
        }

        synchronized void noteAbandonment(IllegalStateException failure) {
            abandonmentFailure = failure;
            if (cleanupFailure != null) failure.addSuppressed(cleanupFailure);
        }

        private void cleanupIfAbandoned() {
            if (released && abandoned && !cleaned && abandonedCleanup != null) {
                cleaned = true;
                try { abandonedCleanup.run(); }
                catch (RuntimeException | Error failure) {
                    cleanupFailure = failure;
                    if (abandonmentFailure != null) abandonmentFailure.addSuppressed(failure);
                }
            }
        }

        private synchronized void release() {
            if (!released) {
                released = true;
                try { cleanupIfAbandoned(); }
                finally {
                    try { finished.run(); }
                    finally {
                        capacity.release();
                        inputReleased.complete(null);
                    }
                }
            }
        }

        @Override public void run() {
            try {
                synchronized (this) {
                    if (cancelled) {
                        result.completeExceptionally(new IllegalStateException("PERSISTENCE_CANCELLED"));
                        return;
                    }
                    entered = true;
                }
                CURRENT.set(this);
                try { result.complete(work.get()); }
                catch (Throwable failure) { result.completeExceptionally(failure); }
            } finally { CURRENT.remove(); release(); }
        }
    }
}
