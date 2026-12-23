// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Supplier;
import org.karabakom.engine.matching.*;
import static org.karabakom.registry.SemanticClassification.*;
import static org.karabakom.registry.SemanticCandidates.*;

/** Exercises bounded assistance from normalized synthetic targets through actual local TLS.
 * Captures proposal evidence only. No journal, discovery or publication is simulated. */
public final class UsageScale {
    private static final Set<String> seen = ConcurrentHashMap.newKeySet();
    private static final List<String> origins = List.of("NATIVE","OPENAPI","MCP","A2A");

    /** Called on the receiving side before the local gateway returns its fixed response. */
    public static void record(String body) {
        if (body.contains("urn:") || body.contains("restricted") || !body.contains("schedule")
                || !body.contains("duration") || !seen.add(body)) throw new IllegalStateException();
    }

    private static List<List<Gap>> registration(int id) {
        String operation = "schedule" + id;
        var origin = origins.get(id%4);
        var batch = new ArrayList<Gap>();
        for (var role : List.of(MatchingInput.Category.CAPABILITY,MatchingInput.Category.PROPERTY)) {
            boolean cap = role == MatchingInput.Category.CAPABILITY;
            String name = cap ? operation : "duration"+id;
            var evidence = new TechnicalEvidence(name,"",cap ? "Schedules work" : "Time in minutes","",
                    cap ? "" : operation,"restricted","","","","",Map.of(),List.of(),false,false);
            var input = new MatchingInput(role,List.of("urn:service:"+id,name),evidence);
            var candidate = new Candidate("urn:term:"+name,"urn:karabakom:graph:ontology:synthetic",cap ? "Scheduling" : "Duration","");
            batch.add(new Gap("urn:binding:"+id,input,operation,List.of("restricted"),List.of(candidate),origin));
        }
        return List.of(batch);
    }

    /** Simulate delivery in memory, retaining the actual installed authorization fence. */
    public static Reply simulate(Request request) {
        request.verifyAuthorization();
        record(request.data());
        java.util.concurrent.locks.LockSupport.parkNanos(25_000_000L);
        return new Reply("test","""
                [{"target":"t0","candidate":"t0c0","outcome":"MATCH","explanation":"Schedules work."},
                 {"target":"t1","candidate":"t1c0","outcome":"MATCH","explanation":"Measures duration."}]
                """,true,42,12);
    }

    /** All runs share a single installation, consent and verified provider. */
    public static void run(Policy policy, Provider target, Inference inference, Supplier<Optional<Provider>> current,
                           int capacity, long revision, Runnable fence, Runnable read) throws Exception {
        if (capacity != 50 || policy.concurrency()!=2) throw new AssertionError();
        int offset = 0;
        for (int count : Boolean.getBoolean("shortTls") ? List.of(1,100) : List.of(1,100,1000)) {
            var gate = new CountDownLatch(count==100 ? 1 : 0);
            var complete = new AtomicInteger();
            int peak = 0, workers = 0, probes = 0;
            long memory = 0, latency = 0;
            var runtime = Runtime.getRuntime();
            long start = System.nanoTime();
            try (var jobs = new SemanticJobs(policy,target,inference,current,capacity,revision,fence)) {
                try {
                    for (int i=0;i<count;i++) {
                        int id = i+offset;
                        UUID receipt = UUID.randomUUID();
                        Runnable failed = () -> System.err.println("failed service "+id);
                        while (!jobs.submit(receipt,() -> true,deadline -> {
                            try { gate.await(); }
                            catch (InterruptedException stopped) { throw new CancellationException(); }
                            return registration(id);
                        },result -> {
                            if (result.size()==2 && result.stream().allMatch(e -> e.outcome()==Outcome.MATCH))
                                complete.incrementAndGet();
                        },failed)) {
                            gate.countDown();
                            while (jobs.metrics().queued()>=10) Thread.sleep(10);
                        }
                        if (i==0 && count==100 && jobs.submit(receipt,() -> true,d -> registration(id),r -> {}))
                            throw new AssertionError();
                        var metrics = jobs.metrics();
                        peak = Math.max(peak,metrics.queued());
                        workers = Math.max(workers,metrics.active());
                        memory = Math.max(memory,runtime.totalMemory()-runtime.freeMemory());
                        if (i%20==0) {
                            long before = System.nanoTime();
                            read.run();
                            latency = Math.max(latency,System.nanoTime()-before);
                            probes++;
                        }
                        if (gate.getCount()==0) {
                            Thread.sleep(20);
                            while (jobs.metrics().queued()>=10) Thread.sleep(10);
                        }
                    }
                } finally { gate.countDown(); }
                while (jobs.metrics().active()>0 || jobs.metrics().queued()>0) Thread.sleep(20);
                var metrics = jobs.metrics();
                offset+=count;
                System.out.printf(Locale.ROOT,"services=%d complete=%d received=%d peak=%d workers=%d heapMiB=%d probes=%d maxReadMs=%.2f seconds=%.2f %s%n",
                        count,complete.get(),seen.size(),peak,workers,memory>>20,probes,latency/1e6,
                        (System.nanoTime()-start)/1e9,metrics);
                if (complete.get()!=count || seen.size()!=offset || metrics.calls()!=count || metrics.failures()!=0
                        || count==100 && metrics.saturated()!=1) throw new AssertionError();
            }
        }
    }
}
