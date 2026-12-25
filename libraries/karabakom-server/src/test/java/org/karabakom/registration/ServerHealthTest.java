// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class ServerHealthTest {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private HttpServer server;
    private URI base;

    @BeforeEach void open() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 8);
        base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    }

    @AfterEach void close() {
        server.stop(0);
        ((ExecutorService) server.getExecutor()).close();
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(3)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test void failureIsPrivateAndRecoveryDoesNotNeedRestart() throws Exception {
        var calls = new AtomicInteger();
        var health = new ServerHealth(deadline -> {
            assertTrue(deadline - System.nanoTime() <= TimeUnit.MILLISECONDS.toNanos(500));
            if (calls.incrementAndGet() == 1) throw new IllegalStateException("private store path");
            return UUID.randomUUID();
        });
        server.createContext("/health/", health);
        server.start();
        assertEquals(503, get("/health/ready").statusCode());
        health.start();
        assertEquals(404, get("/health/ready/extra").statusCode());
        assertEquals(404, get("/health/ready?details=true").statusCode());
        assertEquals(404, get("/health/%72eady").statusCode());
        var wrong = client.send(HttpRequest.newBuilder(base.resolve("/health/ready"))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());
        assertEquals(405, wrong.statusCode());
        assertEquals("GET", wrong.headers().firstValue("Allow").orElseThrow());
        assertEquals(0, calls.get());
        var failed = get("/health/ready");
        assertEquals(503, failed.statusCode());
        assertEquals("{\"status\":\"NOT_READY\"}", failed.body());
        assertEquals(200, get("/health/live").statusCode());
        assertEquals(503, get("/health/ready").statusCode());
        assertEquals(1, calls.get());
        Thread.sleep(1100);
        assertEquals(200, get("/health/ready").statusCode());
        assertEquals(200, get("/health/ready").statusCode());
        health.stop();
        assertEquals(503, get("/health/ready").statusCode());
        assertEquals(2, calls.get());
    }

    @Test void shutdownWinsOverAnInFlightRead() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var health = new ServerHealth(deadline -> {
            entered.countDown();
            try {
                release.await(3, TimeUnit.SECONDS);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return null;
            }
            return UUID.randomUUID();
        });
        server.createContext("/health/", health);
        server.start();
        health.start();
        var pending = client.sendAsync(HttpRequest.newBuilder(base.resolve("/health/ready")).build(),
                HttpResponse.BodyHandlers.discarding());
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS));
            health.stop();
        } finally {
            release.countDown();
        }
        assertEquals(503, pending.get(3, TimeUnit.SECONDS).statusCode());
    }
}
