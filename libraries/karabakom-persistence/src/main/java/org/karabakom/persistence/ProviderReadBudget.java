// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.time.Duration;

/** Deadline and diagnostic work accounting for one Providers read. Stages charge
 * examined records and expanded facts as they consume them. Explicit bounded
 * maintenance work may also use a finite allowance. */
public final class ProviderReadBudget {
    private final long deadline;
    private final Integer maximumFacts;
    private volatile String cancellationCode;
    private long examined;

    /** Start a Provider consultation with a deadline and diagnostic work accounting. */
    public ProviderReadBudget() { this((Integer)null,Duration.ofSeconds(2)); }

    ProviderReadBudget(int maximumFacts, Duration duration) {
        this(Integer.valueOf(maximumFacts),duration);
    }

    private ProviderReadBudget(Integer maximumFacts, Duration duration) {
        this.maximumFacts = maximumFacts;
        deadline = System.nanoTime() + duration.toNanos();
    }

    /** Monotonic deadline for store and service admission. */
    public long deadline() { return deadline; }

    /** Number of work units consumed by the read. Keep internal to qualification and diagnostics. */
    public long examined() { return examined; }

    /** Signal deadline cancellation to an active Provider persistence worker. */
    public void cancelForDeadline() { cancellationCode = "PROVIDER_READ_TIMEOUT"; }

    /** Signal caller interruption without misreporting it as a deadline. */
    public void cancelForInterruption() { cancellationCode = "PROVIDER_READ_UNAVAILABLE"; }

    /** Whether the request deadline has elapsed. */
    public boolean expired() { return System.nanoTime() - deadline >= 0; }

    /** Observe cancellation or expiry before doing further work. */
    public void checkpoint() {
        if (Thread.currentThread().isInterrupted())
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        if (cancellationCode != null)
            throw new IllegalStateException(cancellationCode);
        if (expired())
            throw new IllegalStateException("PROVIDER_READ_TIMEOUT");
    }

    /** Charge one visited record or expanded fact before processing it. */
    public void examine() {
        checkpoint();
        if (maximumFacts != null && examined == maximumFacts)
            throw new IllegalArgumentException("PROVIDER_READ_LIMIT");
        examined++;
    }
}
