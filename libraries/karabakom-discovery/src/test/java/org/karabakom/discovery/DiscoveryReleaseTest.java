// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.karabakom.persistence.PublishedDescription;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Controls the final adapter release decision independently of network scheduling.
 * Store transaction and retirement ordering is covered by persistence tests. */
class DiscoveryReleaseTest {
    private static final class Availability implements PublishedDescription {
        private boolean retired;
        @Override public synchronized void requireAvailable() {
            if (retired) throw new IllegalStateException("PERSISTENCE_UNAVAILABLE");
        }
        synchronized void retire() { retired = true; }
        @Override public org.karabakom.engine.explorer.SemanticMatchResult compareOutputClasses(
                String offered, String required, long deadline) { throw new UnsupportedOperationException(); }
        @Override public Description describe(Set<String> subjects, int maximumTriples, long deadline) {
            throw new UnsupportedOperationException();
        }
    }

    @Test void retirementWinningAdapterReleaseRejectsConstructedResult() throws Exception {
        var availability = new Availability();
        var constructed = new CountDownLatch(1);
        var proceed = new CountDownLatch(1);
        var outcome = new AtomicReference<Object>();
        var caller = new Thread(() -> {
            try { outcome.set(DiscoveryHttp.trustedRelease(availability, java.util.Map.of("result", "ready"),
                    1024, () -> {
                        constructed.countDown();
                        try { assertTrue(proceed.await(10, TimeUnit.SECONDS)); }
                        catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                    })); }
            catch (Throwable failure) { outcome.set(failure); }
        });
        caller.start();
        try {
            assertTrue(constructed.await(10, TimeUnit.SECONDS));
            availability.retire();
        } finally { proceed.countDown(); }
        caller.join(10_000);
        assertFalse(caller.isAlive());
        assertInstanceOf(IllegalStateException.class, outcome.get());
        assertEquals("PERSISTENCE_UNAVAILABLE", ((IllegalStateException) outcome.get()).getMessage());
    }

    @Test void resultReleasedBeforeRetirementRemainsAuthorized() {
        var availability = new Availability();
        var response = java.util.Map.of("result", "ready");
        assertSame(response, DiscoveryHttp.trustedRelease(availability, response, 1024, null));
        availability.retire();
        assertEquals("PERSISTENCE_UNAVAILABLE", assertThrows(IllegalStateException.class,
                () -> DiscoveryHttp.trustedRelease(availability, response, 1024, null)).getMessage());
    }
}
