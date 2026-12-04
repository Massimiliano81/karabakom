// SPDX-License-Identifier: Apache-2.0
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.jena.rdf.model.InfModel;
import org.karabakom.engine.reasoning.ReasoningSession;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.setup.Installation;

/**
 * Exercises provider stalls and faults against a disposable native store. The real
 * matcher, installed union, session and store own their ordinary resources. A
 * test-only proxy controls when the synchronous provider yields. Latches establish
 * that the active caller entered inference before a waiter or closer starts.
 * Checks distinguish admission timeout from an overrun inside the provider,
 * preserve interruption and verify that closed or failed sessions cannot serve
 * another comparison. This probe measures neither production latency nor capacity.
 */
class ReasoningLifecycleCheck {
    private static final String ASSET = "https://karabakom.org/karabakom/ontology/asset/";

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        var field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static String compare(Tdb2KnowledgeStore store, int millis) {
        try {
            store.compareOutputClasses(ASSET + "Application", ASSET + "DigitalAsset",
                    System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis));
            return "OK";
        } catch (IllegalStateException unavailable) {
            return unavailable.getMessage();
        }
    }

    private static void require(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void waitForQueue(java.util.concurrent.locks.ReentrantLock gate, Thread thread) {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!gate.hasQueuedThread(thread)) {
            require(thread.isAlive() && System.nanoTime() < end);
            Thread.onSpinWait();
        }
    }

    /** Takes an empty scratch directory. All assertions must succeed before the success marker. */
    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        Files.createDirectory(directory);
        Files.writeString(directory.resolve("karabakom.yaml"),
                "karabakom:\n  setup: {version: 1}\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
             var pool = Executors.newFixedThreadPool(3)) {
            store.prepareDiscoveryReasoning();
            var session = (ReasoningSession) field(store, "discoverySession");
            var gate = (java.util.concurrent.locks.ReentrantLock) field(store, "reasoningAccess");
            var model = (InfModel) field(session, "inferred");
            var entered = new CountDownLatch(1);
            var resume = new CountDownLatch(1);
            var broken = new AtomicBoolean();
            var wrapped = Proxy.newProxyInstance(InfModel.class.getClassLoader(), new Class<?>[]{InfModel.class},
                    (proxy, method, parameters) -> {
                        if (method.getName().equals("getGraph")) {
                            entered.countDown();
                            require(resume.await(10, TimeUnit.SECONDS));
                            if (broken.get()) throw new IllegalStateException("qualification fault");
                        }
                        return method.invoke(model, parameters);
                    });
            var member = ReasoningSession.class.getDeclaredField("inferred");
            member.setAccessible(true);
            member.set(session, wrapped);
            var active = pool.submit(() -> compare(store, 350));
            try {
                require(entered.await(3, TimeUnit.SECONDS));
                require(compare(store, 40).equals("DISCOVERY_TIMEOUT"));
                var interrupted = new FutureTask<>(() ->
                        compare(store, 3000).equals("DISCOVERY_UNAVAILABLE") && Thread.currentThread().isInterrupted());
                Thread waiter = Thread.ofPlatform().start(interrupted);
                waitForQueue(gate, waiter);
                waiter.interrupt();
                require(interrupted.get(2, TimeUnit.SECONDS));
                // Keep the provider active beyond its caller's budget without cancelling it.
                try {
                    active.get(350, TimeUnit.MILLISECONDS);
                    throw new AssertionError();
                } catch (TimeoutException expected) { /* Provider still holds its permit. */ }
            } finally { resume.countDown(); }
            require(active.get(3, TimeUnit.SECONDS).equals("DISCOVERY_TIMEOUT"));
            require(compare(store, 2000).equals("OK"));
            broken.set(true);
            require(compare(store, 2000).equals("DISCOVERY_UNAVAILABLE"));
            require(session.state() == ReasoningSession.State.FAILED);
            require(compare(store, 2000).equals("DISCOVERY_UNAVAILABLE"));
        }
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation);
             var pool = Executors.newFixedThreadPool(2)) {
            store.prepareDiscoveryReasoning();
            var session = (ReasoningSession) field(store, "discoverySession");
            var gate = (java.util.concurrent.locks.ReentrantLock) field(store, "reasoningAccess");
            Future<String> active;
            Future<?> close;
            FutureTask<String> waiter = new FutureTask<>(() -> compare(store, 3000));
            synchronized (session) {
                active = pool.submit(() -> compare(store, 3000));
                long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
                var lifecycle = (java.util.concurrent.locks.ReentrantReadWriteLock) field(store, "lifecycle");
                while (lifecycle.getReadLockCount() == 0) require(System.nanoTime() < end);
                waitForQueue(gate, Thread.ofPlatform().start(waiter));
                close = pool.submit(() -> { store.close(); return null; });
                while (!(boolean) field(store, "closing")) require(System.nanoTime() < end);
                require(!close.isDone());
            }
            require(active.get(3, TimeUnit.SECONDS).equals("OK"));
            close.get(3, TimeUnit.SECONDS);
            require(waiter.get(3, TimeUnit.SECONDS).equals("DISCOVERY_UNAVAILABLE"));
            require(session.state() == ReasoningSession.State.CLOSED);
        }
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            var configuration = (Installation.ConfiguredStorage) field(store, "configuration");
            configuration.ontology().close();
            try {
                store.prepareDiscoveryReasoning();
                throw new AssertionError();
            } catch (IllegalStateException expected) {
                require(compare(store, 2000).equals("DISCOVERY_UNAVAILABLE"));
            }
        }
        try (var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.open(installation)) {
            store.prepareDiscoveryReasoning();
            require(compare(store, 2000).equals("OK"));
        }
        System.out.println("Lifecycle checks passed");
    }
}
