// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import java.util.*;

/** Counts overlapping wall times in disposable profiling builds. No input values are recorded. */
public final class Timing implements AutoCloseable {
    private static final Map<String,LongSummaryStatistics> samples = new TreeMap<>();
    private final String name;
    private final long start;

    /** Start a named observation on the calling thread. */
    public Timing(String name) {
        this.name = name;
        this.start = System.nanoTime();
    }

    /** Record elapsed nanoseconds including preemption. */
    @Override public void close() {
        long elapsed = System.nanoTime()-start;
        synchronized (samples) {
            samples.computeIfAbsent(name,k -> new LongSummaryStatistics()).accept(elapsed);
        }
    }

    static void report(String phase) {
        synchronized (samples) {
            samples.forEach((name,stats) -> System.out.printf(Locale.ROOT,
                    "STAGE %s %s n=%d sumMs=%.3f maxMs=%.3f%n",phase,name,stats.getCount(),
                    stats.getSum()/1e6,stats.getMax()/1e6));
            samples.clear();
        }
    }
}
