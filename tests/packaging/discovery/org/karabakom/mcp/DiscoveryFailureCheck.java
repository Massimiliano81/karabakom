// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import java.nio.file.Path;
import java.lang.reflect.Proxy;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;
import org.karabakom.discovery.DiscoveryHttp;
import org.karabakom.discovery.DiscoveryService;
import org.karabakom.persistence.PublishedDescription;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registration.RegistrationHttp;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.setup.Installation;

/** Packaged HTTPS qualification launcher with a per-call discovery pause and store retirement.
 * It has no production entry point and never changes the installation's deadline policy. */
class DiscoveryFailureCheck {
    public static void main(String[] args) throws Exception {
        var installation = new Installation(Path.of(args[0]));
        var policy = installation.mcpPolicy();
        var heldStore = new AtomicReference<Tdb2KnowledgeStore>();
        var heldRelease = new AtomicReference<CountDownLatch>();
        var generation = new AtomicInteger();
        var delegate = DiscoveryHttp.routes(installation);
        RegistrationHttp.startDiscovery(args, SemanticRegistry::new, (security, store, owners) -> {
            heldStore.set((Tdb2KnowledgeStore) store);
            var routes = delegate.create(security, store, owners);
            try {
                var discoveryField = DiscoveryHttp.class.getDeclaredField("discovery");
                discoveryField.setAccessible(true);
                var discovery = (DiscoveryService) discoveryField.get(routes);
                var member = DiscoveryService.class.getDeclaredField("membership");
                member.setAccessible(true);
                var original = (PublishedDescription) store;
                var observed = (PublishedDescription) Proxy.newProxyInstance(PublishedDescription.class.getClassLoader(),
                        new Class<?>[]{PublishedDescription.class}, (proxy, method, parameters) -> {
                            var pause = heldRelease.get();
                            if (pause != null && (method.getName().equals("describe") || method.getName().equals("concepts"))) {
                                System.out.println("E_DISCOVERY_HELD_" + generation.get());
                                System.out.flush();
                                if (!pause.await(30, TimeUnit.SECONDS))
                                    throw new IllegalStateException("qualification barrier expired");
                            }
                            try { return method.invoke(original, parameters); }
                            catch (InvocationTargetException failure) { throw failure.getCause(); }
                        });
                member.set(discovery, observed);
            } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
            return routes;
        }, (tls, verifier, search) -> McpListener.start(policy, tls, verifier, search)::close);
        int command;
        try { while ((command = System.in.read()) != -1) {
            var store = heldStore.get();
            if (command == 'H') {
                heldRelease.set(new CountDownLatch(1));
                generation.incrementAndGet();
            } else if (command == 'U') {
                heldRelease.get().countDown();
                heldRelease.set(null);
                System.out.println("E_DISCOVERY_RELEASED_" + generation.get());
                System.out.flush();
            } else if (command == 'R') {
                var retire = Tdb2KnowledgeStore.class.getDeclaredMethod("retire", Throwable.class);
                retire.setAccessible(true);
                retire.invoke(store, new IllegalStateException("injected packaged retirement"));
                System.out.println("E_STORE_RETIRED");
                System.out.flush();
            } else if (command == 'Q') {
                break;
            }
        } } finally {
            var release = heldRelease.get();
            if (release != null) release.countDown();
        }
        System.exit(0);
    }
}
