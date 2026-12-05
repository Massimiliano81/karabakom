// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.jena.query.Dataset;
import org.karabakom.setup.Installation;

/** Disposable child-process probe for failed native release and retained installation ownership. */
final class LifecycleReleaseFailureProbe {
    public static void main(String[] args) {
        try {
            run(Path.of(args[0]));
            System.out.println("LIFECYCLE_RELEASE_FAILURE_VERIFIED");
            System.exit(0);
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }

    private static void run(Path directory) throws Exception {
        Files.writeString(directory.resolve("karabakom.yaml"),
                "karabakom:\n  setup: {version: 1}\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var installation = new Installation(directory);
        installation.apply();
        exerciseFailedClose(installation);
        System.gc();
        check(Thread.getAllStackTraces().keySet().stream().anyMatch(thread -> thread.isAlive()
                && thread.getName().equals("karabakom-tdb2-open-owner")), "lifecycle owner was discarded");
        try { Tdb2KnowledgeStore.open(installation); throw new AssertionError("duplicate open succeeded"); }
        catch (java.io.IOException expected) {
            check(expected.getMessage().contains("Store already owned"), "duplicate open failed for another reason");
        }
        var independent = directory.resolve("independent");
        Files.createDirectory(independent);
        Files.writeString(independent.resolve("karabakom.yaml"),
                "karabakom:\n  setup: {version: 1}\n  persistence: {version: 1, type: tdb2, directory: db}\n");
        var other = new Installation(independent);
        other.apply();
        try (var healthy = Tdb2KnowledgeStore.create(other)) { check(healthy.current() != null, "other store failed"); }
    }

    private static void exerciseFailedClose(Installation installation) throws Exception {
        var store = (Tdb2KnowledgeStore) Tdb2KnowledgeStore.create(installation);
        var datasetField = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
        datasetField.setAccessible(true);
        var original = (Dataset) datasetField.get(store);
        var primary = new IllegalStateException("INJECTED_RELEASE_FAILURE");
        var workerInterrupted = new AtomicBoolean();
        var proxy = (Dataset) Proxy.newProxyInstance(Dataset.class.getClassLoader(),
                new Class<?>[]{Dataset.class}, (ignored, method, parameters) -> {
                    if (method.getName().equals("close")) {
                        workerInterrupted.set(Thread.currentThread().isInterrupted());
                        throw primary;
                    }
                    try { return method.invoke(original, parameters); }
                    catch (java.lang.reflect.InvocationTargetException failed) { throw failed.getCause(); }
                });
        datasetField.set(store, proxy);
        var start = new CountDownLatch(1);
        var first = new AtomicReference<Throwable>();
        var second = new AtomicReference<Throwable>();
        var a = new Thread(() -> closeAfter(start, store, first));
        var b = new Thread(() -> closeAfter(start, store, second));
        a.start(); b.start(); start.countDown();
        a.join(10_000); b.join(10_000);
        check(!a.isAlive() && !b.isAlive(), "close callers did not complete");
        check(first.get() == second.get(), "close callers received different failures: "
                + first.get() + " [" + (first.get() == null ? null : first.get().getCause()) + "] / "
                + second.get() + " [" + (second.get() == null ? null : second.get().getCause()) + "]");
        check(first.get() instanceof java.io.IOException, "close reported success");
        check(first.get().getCause() == primary, "primary release failure was lost");
        check(!workerInterrupted.get(), "protected release worker was interrupted");
        check(unavailable(store), "closing store admitted new work");
        try { store.close(); throw new AssertionError("repeated close succeeded"); }
        catch (java.io.IOException repeated) { check(repeated == first.get(), "repeated close changed outcome"); }
    }

    private static void closeAfter(CountDownLatch start, Tdb2KnowledgeStore store, AtomicReference<Throwable> outcome) {
        try { start.await(); store.close(); }
        catch (Throwable failure) { outcome.set(failure); }
    }

    private static boolean unavailable(Tdb2KnowledgeStore store) {
        try { store.requireAvailable(); return false; }
        catch (IllegalStateException expected) { return true; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
