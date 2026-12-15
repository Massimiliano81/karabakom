// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.time.Duration;

/** Work allowance for one Providers read. Stages charge examined records and expanded
 * facts as they consume them. An exhausted read must discard its partial result.
 * The owner passes the same allowance through sequential stages. */
public final class ProviderReadBudget {
    private final long deadline;
    private final int maximumFacts;
    private int examined;

    /** Start the approved request allowance. */
    public ProviderReadBudget() { this(10_000,Duration.ofSeconds(2)); }

    ProviderReadBudget(int maximumFacts, Duration duration) {
        this.maximumFacts = maximumFacts;
        deadline = System.nanoTime() + duration.toNanos();
    }

    /** Monotonic deadline for store and service admission. */
    public long deadline() { return deadline; }

    /** Number of work units consumed by the read. Keep internal to qualification and diagnostics. */
    public int examined() { return examined; }

    /** Observe cancellation or expiry before doing further work. */
    public void checkpoint() {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0)
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
    }

    /** Charge one visited record or expanded fact before processing it. */
    public void examine() {
        checkpoint();
        if (examined == maximumFacts) throw new IllegalArgumentException("PROVIDER_READ_LIMIT");
        examined++;
    }
}
