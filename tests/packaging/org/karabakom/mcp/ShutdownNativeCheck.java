// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.karabakom.discovery.DiscoveryHttp;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.RegistrationHttp;
import org.karabakom.registration.RegistrationService;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.Installation;

/** Packaged process fixture that pauses a real protected TDB2 transaction until
 * the parent releases a disposable file barrier. Shutdown still runs through the
 * production REST/MCP owner and its actual JVM hook. */
class ShutdownNativeCheck {
    private static final UUID SOURCE = UUID.fromString("24deab63-fac3-4f2a-918b-2037042422b1");

    private record Routes(RegistrationService.RuntimeRoutes runtime, RegistrationService.DiscoveryRoutes discovery,
            Tdb2KnowledgeStore store, Path directory)
            implements RegistrationService.RuntimeRoutes, RegistrationService.DiscoveryRoutes {
        @Override public int requestBytes() { return runtime.requestBytes(); }
        @Override public boolean admit(String method, boolean newWindow) { return runtime.admit(method, newWindow); }
        @Override public Object execute(ResourceServer.Principal caller, String method, String path,
                String generation, byte[] body, UUID correlation) {
            if (!"GET".equals(method) || !path.equals("/api/v1/runtime/native-read")
                    && !path.equals("/api/v1/runtime/native-write"))
                return runtime.execute(caller, method, path, generation, body, correlation);
            var owner = (java.util.function.Supplier<String>) () -> {
                try {
                    Files.writeString(directory.resolve("native-entered"), Thread.currentThread().getName());
                    while (!Files.exists(directory.resolve("native-release"))) Thread.sleep(10);
                    if (Thread.currentThread().isInterrupted()) Files.writeString(directory.resolve("native-interrupted"), "true");
                    return "owner";
                } catch (InterruptedException interrupted) {
                    try { Files.writeString(directory.resolve("native-interrupted"), "true"); }
                    catch (java.io.IOException writeFailure) { interrupted.addSuppressed(writeFailure); }
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Fixture barrier interrupted", interrupted);
                } catch (Exception failure) { throw new IllegalStateException("Fixture barrier failed", failure); }
            };
            if (path.endsWith("native-read")) store.sourceState(owner, SOURCE);
            else store.createSource(owner, UUID.randomUUID(), "fixture");
            return Map.of("completed", true);
        }
        @Override public int concurrency() { return discovery.concurrency(); }
        @Override public int discoveryBytes() { return discovery.discoveryBytes(); }
        @Override public Object search(ResourceServer.Principal caller, byte[] body, UUID correlation) {
            return discovery.search(caller, body, correlation);
        }
        @Override public Object explore(String operation, ResourceServer.Principal caller, byte[] body, UUID correlation) {
            return discovery.explore(operation, caller, body, correlation);
        }
        @Override public void close() { runtime.close(); }
    }

    private static void injectReleaseFailure(Tdb2KnowledgeStore store, Path directory) {
        try {
            var field = Tdb2KnowledgeStore.class.getDeclaredField("dataset");
            field.setAccessible(true);
            var original = (org.apache.jena.query.Dataset) field.get(store);
            var proxy = (org.apache.jena.query.Dataset) java.lang.reflect.Proxy.newProxyInstance(
                    org.apache.jena.query.Dataset.class.getClassLoader(),
                    new Class<?>[]{org.apache.jena.query.Dataset.class}, (ignored, method, parameters) -> {
                        if (method.getName().equals("close")) {
                            if (Thread.currentThread().isInterrupted())
                                Files.writeString(directory.resolve("native-interrupted"), "true");
                            throw new IllegalStateException("INJECTED_RELEASE_FAILURE");
                        }
                        try { return method.invoke(original, parameters); }
                        catch (java.lang.reflect.InvocationTargetException failure) { throw failure.getCause(); }
                    });
            field.set(store, proxy);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    public static void main(String[] args) throws Exception {
        var signal = System.out;
        System.setOut(System.err);
        var directory = Path.of(args[0]);
        var installation = new Installation(directory);
        var policy = installation.mcpPolicy();
        if (Files.exists(directory.resolve("explicit-close-check"))) {
            var service = RegistrationService.open(directory);
            var storeField = RegistrationService.class.getDeclaredField("store");
            storeField.setAccessible(true);
            injectReleaseFailure((Tdb2KnowledgeStore) storeField.get(service), directory);
            try { service.close(); throw new AssertionError("Explicit close hid native release failure"); }
            catch (java.io.IOException expected) {
                if (!"PERSISTENCE_CLOSE_FAILED".equals(expected.getMessage()) ||
                        expected.getCause() == null ||
                        !expected.getCause().toString().contains("INJECTED_RELEASE_FAILURE")) throw expected;
            }
            try (var ignored = Tdb2KnowledgeStore.open(installation)) {
                throw new AssertionError("Failed close relinquished installation ownership");
            } catch (java.io.IOException expected) {
                Throwable cause = expected;
                while (cause != null && !cause.toString().contains("Store already owned"))
                    cause = cause.getCause();
                if (cause == null) throw new AssertionError("Open failed for another reason", expected);
            }
            signal.println("EXPLICIT_CLOSE_FAILURE_VERIFIED");
            System.in.read();
            return;
        }
        var runtime = DiscoveryHttp.routes(installation);
        var ownedStore = new java.util.concurrent.atomic.AtomicReference<Tdb2KnowledgeStore>();
        try { RegistrationHttp.startDiscovery(args, SemanticRegistry::new, (security, store, owners) -> {
            if (Files.exists(directory.resolve("attach-failure-check")))
                throw new IllegalStateException("INJECTED_ATTACH_FAILURE");
            var attached = runtime.create(security, store, owners);
            var tdb = (Tdb2KnowledgeStore) store;
            ownedStore.set(tdb);
            tdb.createSource(() -> "owner", SOURCE, "fixture");
            if (Files.exists(directory.resolve("inject-release-failure"))) injectReleaseFailure(tdb, directory);
            return new Routes(attached, (RegistrationService.DiscoveryRoutes) attached, tdb, directory);
        }, (tls, verifier, search) -> McpListener.start(policy, tls, verifier, search)::close);
        } catch (java.net.BindException primary) {
            if (!Files.exists(directory.resolve("startup-failure-check"))) throw primary;
            if (primary.getSuppressed().length != 1 ||
                    primary.getSuppressed()[0].getCause() == null ||
                    !primary.getSuppressed()[0].getCause().toString().contains("INJECTED_RELEASE_FAILURE"))
                throw new AssertionError("Primary or secondary startup failure was lost", primary);
            Files.writeString(directory.resolve("startup-observed"), "primary-and-secondary");
            signal.println("STARTUP_FAILURE_READY");
            System.in.read();
            return;
        } catch (IllegalStateException primary) {
            if (!Files.exists(directory.resolve("attach-failure-check")) ||
                    !"INJECTED_ATTACH_FAILURE".equals(primary.getMessage())) throw primary;
            try (var rest = new java.net.ServerSocket(Integer.parseInt(args[1]));
                 var mcp = new java.net.ServerSocket(policy.port());
                 var reopened = Tdb2KnowledgeStore.open(installation)) {
                reopened.current();
            }
            signal.println("ATTACH_FAILURE_CLEANUP_VERIFIED");
            System.in.read();
            return;
        }
        if (!Files.exists(directory.resolve("inject-release-failure")))
            Runtime.getRuntime().addShutdownHook(Thread.ofPlatform().name("fixture-release-observer").unstarted(() -> {
                long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(210);
                while (System.nanoTime() < deadline) {
                    try (var reopened = Tdb2KnowledgeStore.open(installation)) {
                        reopened.current();
                        Files.writeString(directory.resolve("release-observed-before-exit"), "true");
                        return;
                    } catch (java.io.IOException busy) {
                        try { Thread.sleep(20); }
                        catch (InterruptedException interrupted) { return; }
                    } catch (Exception failure) { throw new IllegalStateException("Release observation failed", failure); }
                }
            }));
        signal.println("READY");
        if (Files.exists(directory.resolve("queue-mode"))) {
            for (int i = 0; i < 5; i++) {
                final int index = i;
                Thread.ofPlatform().name("fixture-queued-" + i).start(() -> {
                    try {
                        ownedStore.get().sourceState(() -> {
                            try {
                                Files.writeString(directory.resolve("queue-entered-" + Thread.currentThread().threadId()), "true");
                                while (!Files.exists(directory.resolve("native-release"))) Thread.sleep(10);
                                if (Thread.currentThread().isInterrupted())
                                    Files.writeString(directory.resolve("native-interrupted"), "true");
                                return "owner";
                            } catch (InterruptedException interrupted) {
                                try { Files.writeString(directory.resolve("native-interrupted"), "true"); }
                                catch (java.io.IOException writeFailure) { interrupted.addSuppressed(writeFailure); }
                                Thread.currentThread().interrupt();
                                throw new IllegalStateException("Fixture barrier interrupted", interrupted);
                            } catch (Exception failure) { throw new IllegalStateException(failure); }
                        }, SOURCE);
                        Files.writeString(directory.resolve("queue-outcome-" + index), "completed");
                    } catch (Exception failure) {
                        try { Files.writeString(directory.resolve("queue-outcome-" + index), failure.getMessage()); }
                        catch (Exception ignored) { /* Parent watchdog detects missing outcome. */ }
                    }
                });
            }
            Thread.ofPlatform().daemon(true).name("fixture-queue-observer").start(() -> {
                try {
                    var executionField = Tdb2KnowledgeStore.class.getDeclaredField("execution");
                    executionField.setAccessible(true);
                    var execution = executionField.get(ownedStore.get());
                    var workersField = execution.getClass().getDeclaredField("workers");
                    workersField.setAccessible(true);
                    var workers = (java.util.concurrent.ThreadPoolExecutor) workersField.get(execution);
                    while (workers.getQueue().size() == 0) Thread.sleep(10);
                    Files.writeString(directory.resolve("native-queued"), "true");
                } catch (Exception failure) {
                    try { Files.writeString(directory.resolve("queue-observer-failed"), failure.getClass().getName()); }
                    catch (Exception ignored) { /* Parent watchdog detects missing observation. */ }
                }
            });
        }
        System.in.read();
        System.exit(0);
    }
}
