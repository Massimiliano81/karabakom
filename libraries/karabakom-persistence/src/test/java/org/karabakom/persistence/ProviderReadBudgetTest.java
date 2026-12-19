// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that Provider read expiry has a distinct outcome for HTTP error mapping. */
class ProviderReadBudgetTest {
    @Test void consultationCountsBeyondOldGeneralizedLimit() {
        var budget = new ProviderReadBudget();
        for (int i = 0; i < 10_001; i++) budget.examine();
        assertEquals(10_001L,budget.examined());
    }

    @Test void expiredDeadlineIsDistinctFromWorkLimit() {
        var budget = new ProviderReadBudget(10_000,Duration.ZERO);
        assertTrue(budget.expired());
        var failure = assertThrows(IllegalStateException.class,budget::checkpoint);
        assertEquals("PROVIDER_READ_TIMEOUT",failure.getMessage());
    }

    @Test void cancellationIsVisibleAcrossThreads() throws Exception {
        var budget = new ProviderReadBudget(10_000,Duration.ofSeconds(2));
        var worker = new Thread(budget::cancelForDeadline);
        worker.start();
        worker.join();
        assertEquals("PROVIDER_READ_TIMEOUT",assertThrows(IllegalStateException.class,
                budget::checkpoint).getMessage());
    }

    @Test void interruptionIsDistinctFromDeadline() {
        var budget = new ProviderReadBudget(10_000,Duration.ofSeconds(2));
        budget.cancelForInterruption();
        assertEquals("PROVIDER_READ_UNAVAILABLE",assertThrows(IllegalStateException.class,
                budget::checkpoint).getMessage());
    }
}
