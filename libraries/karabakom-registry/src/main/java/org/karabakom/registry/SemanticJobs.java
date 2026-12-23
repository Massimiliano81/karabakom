// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.*;
import static org.karabakom.registry.SemanticClassification.*;
import static org.karabakom.registry.SemanticCandidates.*;

/** Installation-owned bounded worker for private Triage revisions. No provider is
 * installed by the production factory until the independent review gates open. */
final class SemanticJobs implements AutoCloseable {
    private final Runnable writerCheck;
    private final String authority;
    private final Policy policy;
    private final Provider provider;
    private final Inference inference;
    private final Supplier<Optional<Provider>> activeProvider;
    private final ThreadPoolExecutor workers;
    private final ScheduledThreadPoolExecutor timer = new ScheduledThreadPoolExecutor(2,
            Thread.ofPlatform().daemon().name("semantic-watch-",0).factory());
    private final Map<UUID,Job> active = new ConcurrentHashMap<>();
    private final LongAdder calls = new LongAdder(), failures = new LongAdder(), saturated = new LongAdder(),
            input = new LongAdder(), output = new LongAdder(), retrieval = new LongAdder(), elapsed = new LongAdder();

    record Metrics(int queued, int active, long calls, long failures, long saturated, long inputTokens,
                   long outputTokens, long retrievalNanos, long inferenceNanos) {}
    Metrics metrics() {
        return new Metrics(workers.getQueue().size(),workers.getActiveCount(),calls.sum(),failures.sum(),
                saturated.sum(),input.sum(),output.sum(),retrieval.sum(),elapsed.sum());
    }

    SemanticJobs(Policy policy, Provider provider, Inference inference) {
        this(policy,provider,inference,() -> Optional.of(provider));
    }

    SemanticJobs(Policy policy, Provider provider, Inference inference, Supplier<Optional<Provider>> activeProvider) {
        this(policy,provider,inference,activeProvider,policy.concurrency()*4,0,() -> {});
    }

    SemanticJobs(Policy policy, Provider provider, Inference inference, Supplier<Optional<Provider>> activeProvider,
            int capacity, long usageRevision, Runnable writerCheck) {
        this.authority = usageRevision == 0 ? null : new com.google.gson.Gson().toJson(
                List.of(usageRevision,provider,policy));
        this.writerCheck = Objects.requireNonNull(writerCheck);
        this.activeProvider = Objects.requireNonNull(activeProvider);
        this.policy = policy;
        this.provider = Objects.requireNonNull(provider);
        this.inference = Objects.requireNonNull(inference);
        int n = policy.concurrency();
        workers = new ThreadPoolExecutor(n,n,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(capacity),
                Thread.ofPlatform().daemon().name("semantic-",0).factory());
        timer.setRemoveOnCancelPolicy(true);
    }

    String authority() { return authority; }
    boolean enabled() { return policy.enabled() && policy.authorized() && !workers.isShutdown(); }
    boolean active(UUID receipt) { return active.containsKey(receipt); }
    boolean permitted(UUID receipt) {
        var job = active.get(receipt);
        return enabled() && job != null && !job.isCancelled();
    }
    int shortlist() { return policy.shortlist(); }

    // Keep the queued Runnable and cancellation handle identical. Retain running receipts
    // until the callable actually exits, even if a transport delays interruption.
    private final class Job extends FutureTask<Void> {
        final UUID receipt, base;
        volatile ScheduledFuture<?> expiry;

        Job(UUID receipt, UUID base, Callable<Void> work) {
            super(work);
            this.receipt = receipt;
            this.base = base;
        }

        @Override public void run() {
            try { super.run(); }
            finally { active.remove(receipt,this); }
        }

        @Override protected void done() {
            var scheduled = expiry;
            if (scheduled != null) scheduled.cancel(false);
            if (workers.remove(this)) active.remove(receipt,this);
        }
    }

    // One cheap head read per installation while busy, independent of backlog size.
    // The writer CAS and dispatch checks remain authoritative even between polls.
    void watch(Supplier<UUID> head) {
        timer.scheduleWithFixedDelay(() -> {
            if (active.isEmpty()) return;
            var observed = List.copyOf(active.values());
            UUID current;
            try { current = head.get(); }
            catch (RuntimeException unavailable) { return; }
            for (var job : observed)
                if (job.base != null && !job.base.equals(current)) job.cancel(true);
        },1,1,TimeUnit.SECONDS);
    }

    boolean submit(UUID receipt, BooleanSupplier current, LongFunction<List<List<Gap>>> retrieve,
            Consumer<List<Evidence>> apply) {
        return submit(receipt,null,current,retrieve,apply,() -> {});
    }

    boolean submit(UUID receipt, BooleanSupplier current, LongFunction<List<List<Gap>>> retrieve,
            Consumer<List<Evidence>> apply, Runnable failed) {
        return submit(receipt,null,current,retrieve,apply,failed);
    }

    boolean submit(UUID receipt, UUID base, BooleanSupplier current, LongFunction<List<List<Gap>>> retrieve,
            Consumer<List<Evidence>> apply, Runnable failed) {
        if (!enabled()) return false;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(policy.seconds());
        var task = new Job(receipt,base,() -> {
            try {
                check(receipt,current,deadline);
                long start = System.nanoTime();
                var batches = retrieve.apply(deadline);
                retrieval.add(System.nanoTime()-start);
                if (batches.size() > 16) throw new IllegalStateException();
                var selections = new ArrayList<Evidence>();
                for (var batch : batches) {
                    selections.addAll(classify(batch,policy,provider,request -> {
                        check(receipt,current,deadline);
                        calls.increment();
                        long before = System.nanoTime();
                        try {
                            var response = inference.classify(request.withAuthorization(() -> check(receipt,current,deadline)));
                            input.add(Math.max(0,response.inputTokens()));
                            output.add(Math.max(0,response.outputTokens()));
                            return response;
                        } finally { elapsed.add(System.nanoTime()-before); }
                    },deadline));
                }
                check(receipt,current,deadline);
                if (!selections.isEmpty()) apply.accept(List.copyOf(selections));
            } catch (RuntimeException unavailable) {
                failures.increment();
                failed.run();
            }
            return null;
        });
        if (active.putIfAbsent(receipt,task) != null) return false;
        try {
            workers.execute(task);
            if (task.isCancelled() && workers.remove(task)) active.remove(receipt,task);
            task.expiry = timer.schedule(() -> task.cancel(true),deadline-System.nanoTime(),TimeUnit.NANOSECONDS);
            if (task.isDone()) task.expiry.cancel(false);
            return true;
        } catch (RejectedExecutionException full) {
            active.remove(receipt,task);
            saturated.increment();
            task.cancel(false);
            return false;
        }
    }

    void verifyAuthority() {
        if (!enabled()) throw new CancellationException();
        writerCheck.run();
    }

    boolean current() {
        return enabled() && !Thread.currentThread().isInterrupted() && activeProvider.get().filter(provider::equals).isPresent();
    }

    private void check(UUID receipt, BooleanSupplier current, long deadline) {
        if (!permitted(receipt) || !current() || !current.getAsBoolean() || System.nanoTime() >= deadline)
            throw new CancellationException();
    }

    void cancel(UUID receipt) {
        var task = active.get(receipt);
        if (task != null) task.cancel(true);
    }

    @Override public void close() {
        timer.shutdownNow();
        workers.shutdownNow();
        active.values().forEach(task -> task.cancel(true));
        boolean interrupted = false;
        for (var pool : List.of(workers,timer)) {
            while (!pool.isTerminated()) {
                try { pool.awaitTermination(1,TimeUnit.SECONDS); }
                catch (InterruptedException stop) { interrupted = true; }
            }
        }
        active.clear();
        if (interrupted) Thread.currentThread().interrupt();
    }
}
