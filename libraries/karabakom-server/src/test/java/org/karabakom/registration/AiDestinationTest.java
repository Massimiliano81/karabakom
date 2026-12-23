// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.net.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic resolver snapshots exercise rotation and whole-answer admission without external DNS. */
final class AiDestinationTest {
    @Test void httpScopeRequiresPrivateAnswersOrExactLocalPin() throws Exception {
        var loopback = InetAddress.ofLiteral("127.0.0.1");
        assertEquals(loopback, AiDestination.parse("127.0.0.1", "local", true)
                .resolve("localhost", host -> fail("Static grants must bypass DNS")));
        assertThrows(IllegalArgumentException.class, () -> AiDestination.parse("127.0.0.1", "private", true));
        assertThrows(IllegalArgumentException.class, () -> AiDestination.parse("dns", "public", true));
        var scope = AiDestination.parse("dns:10.20.1.0/24", "private", true);
        var first = InetAddress.ofLiteral("10.20.1.1");
        for (String bad : List.of("8.8.8.8", "10.20.2.1", "169.254.169.254", "168.63.129.16", "127.0.0.1",
                "100.100.100.200", "2001:4860:4860::8888")) {
            assertThrows(IllegalArgumentException.class, () -> scope.resolve("ai.example",
                    host -> new InetAddress[]{first, InetAddress.ofLiteral(bad)}));
        }
    }

    @Test void rotationAndRebinding() throws Exception {
        var scope = AiDestination.parse("dns:10.20.0.0/16", "private");
        var first = InetAddress.ofLiteral("10.20.1.1");
        var next = InetAddress.ofLiteral("10.20.2.2");
        var count = new AtomicInteger();
        AiDestination.Resolver resolver = host -> {
            assertEquals("service.ns.svc.cluster.local", host);
            return switch (count.incrementAndGet()) {
                case 1 -> new InetAddress[]{first, next};
                case 2 -> new InetAddress[]{next};
                default -> new InetAddress[]{next, InetAddress.ofLiteral("10.21.1.2")};
            };
        };
        String name = "service.ns.svc.cluster.local";
        assertEquals(first, scope.resolve(name, resolver));
        assertEquals(next, scope.resolve(name, resolver));
        assertThrows(IllegalArgumentException.class, () -> scope.resolve(name, resolver));
        assertEquals(3, count.get());
        for (String invalid : List.of("dns", "dns:10.0.0.0/8", "dns:10.20.1.2/24", "dns:8.8.8.0/24"))
            assertThrows(IllegalArgumentException.class, () -> AiDestination.parse(invalid, "local"));
    }

    @Test void stalledResolverCannotDispatchLate() throws Exception {
        var scope = AiDestination.parse("dns", "public");
        var gate = new java.util.concurrent.CountDownLatch(1);
        try {
            assertThrows(SocketTimeoutException.class, () -> scope.resolve("ai.example", host -> {
                try { gate.await(); }
                catch (InterruptedException stopped) { Thread.currentThread().interrupt(); }
                return new InetAddress[]{InetAddress.ofLiteral("8.8.8.8")};
            }));
        } finally {
            gate.countDown();
        }
    }

    @Test void publicAnswers() throws Exception {
        var scope = AiDestination.parse("dns", "public");
        var valid = InetAddress.ofLiteral("8.8.8.8");
        var v6 = InetAddress.ofLiteral("2001:4860:4860::8888");
        assertEquals(valid, scope.resolve("ai.example", h -> new InetAddress[]{valid, v6}));
        for (String invalid : List.of("::1", "fe80::1", "fd00::1", "2001::1", "2002::1", "2001:db8::1",
                "::ffff:127.0.0.1", "169.254.169.254", "10.1.2.3", "100.100.100.200", "168.63.129.16"))
            assertThrows(IllegalArgumentException.class, () -> scope.resolve("ai.example",
                    h -> new InetAddress[]{valid, InetAddress.ofLiteral(invalid)}));
        assertThrows(IllegalArgumentException.class, () -> scope.resolve("ai.example", h -> new InetAddress[0]));
        assertThrows(IllegalArgumentException.class, () -> scope.resolve("ai.example", h -> new InetAddress[33]));
    }
}
