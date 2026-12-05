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
        var task = new Task<>(work, finished);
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
        try { return task.result.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS); }
        catch (TimeoutException expired) {
            boolean beforeEntry = task.cancel();
            throw new IllegalStateException(beforeEntry ? "PERSISTENCE_DEADLINE_CANCELLED"
                    : "PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN", expired);
        }
        catch (InterruptedException interrupted) {
            boolean beforeEntry = task.cancel();
            Thread.currentThread().interrupt();
            throw new IllegalStateException(beforeEntry ? "PERSISTENCE_CALLER_INTERRUPTED_CANCELLED"
                    : "PERSISTENCE_CALLER_INTERRUPTED_OUTCOME_UNKNOWN", interrupted);
        } catch (ExecutionException failed) {
            if (failed.getCause() instanceof RuntimeException runtime) throw runtime;
            if (failed.getCause() instanceof Error error) throw error;
            throw new IllegalStateException("PERSISTENCE_EXECUTION_FAILED", failed.getCause());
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
        private final CompletableFuture<T> result = new CompletableFuture<>();
        private boolean entered;
        private boolean cancelled;
        private boolean committing;
        private boolean released;

        Task(Supplier<T> work, Runnable finished) { this.work = work; this.finished = finished; }

        synchronized boolean cancel() {
            boolean beforeEntry = !entered;
            if (!committing) cancelled = true;
            if (!entered && workers.remove(this)) {
                try { result.completeExceptionally(new IllegalStateException("PERSISTENCE_CANCELLED")); }
                finally { release(); }
            }
            return beforeEntry;
        }

        private synchronized void release() {
            if (!released) {
                released = true;
                capacity.release();
                finished.run();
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
