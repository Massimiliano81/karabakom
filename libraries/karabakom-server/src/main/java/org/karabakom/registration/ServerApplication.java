// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.persistence.*;
import org.karabakom.setup.*;
import org.karabakom.registry.SemanticRegistry;
import org.karabakom.registry.ProviderRegistry;
import org.karabakom.runtime.*;
import org.karabakom.discovery.*;
import org.karabakom.mcp.McpListener;
import org.slf4j.LoggerFactory;

/** Owns installation assembly and the coordinated lifecycle of REST, MCP and storage. */
public final class ServerApplication {
    private ServerApplication() {}

    private static final org.slf4j.Logger EVENTS = LoggerFactory.getLogger("org.karabakom.application.server");

    /** Supported deployment profiles of the shared application assembly. */
    public enum Profile { REGISTRATION, RUNTIME, DISCOVERY, MCP }

    /** Starts one verified installation and its enabled profile adapters. */
    public static void start(String[] args, Profile profile) throws IOException {
        startInternal(args, null, null, null, Objects.requireNonNull(profile));
    }

    static void startLegacy(String[] args, RegistrationService.ManagementFactory factory,
            RegistrationService.RuntimeFactory runtimeFactory, RegistrationHttp.DiscoveryCompanion companion) throws IOException {
        startInternal(args, factory, runtimeFactory, companion, null);
    }

    private static void startInternal(String[] args, RegistrationService.ManagementFactory factory,
            RegistrationService.RuntimeFactory runtimeFactory, RegistrationHttp.DiscoveryCompanion companion,
            Profile profile) throws IOException {
        EVENTS.info("SERVER_STARTING");
        try {
            launch(args, factory, runtimeFactory, companion, profile);
        } catch (IOException | RuntimeException | Error failure) {
            EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("SERVER_START_FAILED");
            throw failure;
        }
    }

    private static void launch(String[] args, RegistrationService.ManagementFactory factory,
            RegistrationService.RuntimeFactory runtimeFactory, RegistrationHttp.DiscoveryCompanion companion,
            Profile profile) throws IOException {
        if ((companion != null || factory != null || runtimeFactory != null || (profile != null && profile != Profile.REGISTRATION))
                && (args.length != 3 || !"https".equals(args[2])))
            throw new IllegalArgumentException("Registry management requires HTTPS");
        if (args.length != 3 || !Set.of("local-reference","trusted-loopback-proxy","https").contains(args[2]))
            throw new IllegalArgumentException("Expected installation directory, port and explicit transport mode");
        int port = Integer.parseInt(args[1]);
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        System.setProperty("jdk.httpserver.maxConnections","32");
        System.setProperty("sun.net.httpserver.maxReqHeaders","32");
        System.setProperty("sun.net.httpserver.maxReqHeaderSize","12288");
        System.setProperty("sun.net.httpserver.maxReqTime","15");
        System.setProperty("sun.net.httpserver.maxRspTime","120");
        System.setProperty("sun.net.httpserver.idleInterval","10");
        var installation = new Installation(Path.of(args[0]));
        var adminPolicy = installation.administrationPolicy();
        if (adminPolicy.isPresent() && !args[2].equals("https"))
            throw new IllegalArgumentException("Local administration requires HTTPS");
        if (adminPolicy.isPresent() && adminPolicy.get().bootstrap()) {
            if (installation.hasSecurityPolicy() || installation.hasPersistenceState())
                throw new IOException("Bootstrap cannot activate with external security configured");
            installation.verify();
            startBootstrap(args, port, new LocalAdministrator(Path.of(args[0]), adminPolicy.get()), adminPolicy.get());
            return;
        }
        if (profile != null && profile != Profile.REGISTRATION) {
            installation.runtimePolicy().filter(RuntimePolicy::enabled)
                    .orElseThrow(() -> new IllegalArgumentException("RUNTIME_DISABLED"));
            if (profile != Profile.RUNTIME) installation.discoveryPolicy().filter(DiscoveryPolicy::enabled)
                    .orElseThrow(() -> new IllegalArgumentException("DISCOVERY_DISABLED"));
        }
        installation.verify();
        EVENTS.info("INSTALLATION_VERIFIED");
        var security = ResourceServer.open(Path.of(args[0]).resolve("karabakom.yaml"));
        security.requireVerificationKeys();
        var owners = installation.registrationAssignments();
        var store = Tdb2KnowledgeStore.openOwned(installation);
        EVENTS.info("STORE_OPENED");
        ProviderPolicy humanPolicy;
        try {
            humanPolicy = HumanAuthorizationBinding.bind(security, store);
        } catch (RuntimeException | Error failure) {
            try { closeStore(store); } catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        RegistrationService service;
        try { service = new RegistrationService(installation, security, store, store, store, owners); }
        catch (IOException | RuntimeException | Error failure) {
            try { closeStore(store); } catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        AdministrativeHttp admin;
        try {
            admin = adminPolicy.isEmpty() ? null : new AdministrativeHttp(
                    new LocalAdministrator(Path.of(args[0]), adminPolicy.get()), adminPolicy.get(), Path.of(args[0]), store);
            if (admin != null) security.installAdministratorSessions(admin::validApplicationSession, owners.keySet());
        } catch (IOException | RuntimeException | Error failure) {
            try { closeStore(store); } catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        ThreadPoolExecutor workers = null;
        HttpServer server = null;
        RegistrationService.RuntimeRoutes routes = null;
        Runnable stopCompanion = null;
        SSLContext identity = null;
        try {
            workers = new ThreadPoolExecutor(8,8,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32));
            InetSocketAddress listenAddress;
            if (args[2].equals("https")) {
                SSLContext context = ServerIdentity.load().context();
                identity = context;
                var secure = HttpsServer.create();
                server = secure;
                secure.setHttpsConfigurator(new HttpsConfigurator(context) {
                    @Override public void configure(HttpsParameters connection) {
                        var parameters = context.getDefaultSSLParameters();
                        parameters.setProtocols(new String[]{"TLSv1.3","TLSv1.2"});
                        connection.setSSLParameters(parameters);
                    }
                });
                var address = System.getenv().getOrDefault("KARABAKOM_TLS_BIND","127.0.0.1");
                if (address.isBlank()) throw new IOException("Missing TLS bind address");
                listenAddress = new InetSocketAddress(InetAddress.getByName(address), port);
            } else {
                server = HttpServer.create();
                listenAddress = new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port);
            }
            server.setExecutor(workers);
            RegistrationService.Management management = factory == null
                    ? (profile == null ? null : service.attach((RegistrationService.ManagementFactory)SemanticRegistry::new))
                    : service.attach(factory);
            URI mcpResource = null;
            RuntimeRegistry providerRuntime = null;
            if (profile != null && profile != Profile.REGISTRATION) {
                var registry = new SemanticRegistry(security, store, store, store, store, store, owners);
                management = registry;
                var runtimePolicy = installation.runtimePolicy().filter(RuntimePolicy::enabled)
                        .orElseThrow(() -> new IllegalArgumentException("RUNTIME_DISABLED"));
                var runtimeRegistry = new RuntimeRegistry(store, security, owners, runtimePolicy, registry);
                providerRuntime = runtimeRegistry;
                try {
                if (profile == Profile.RUNTIME) routes = new RuntimeHttp(runtimeRegistry, runtimePolicy);
                else {
                    var discoveryPolicy = installation.discoveryPolicy().filter(DiscoveryPolicy::enabled)
                            .orElseThrow(() -> new IllegalArgumentException("DISCOVERY_DISABLED"));
                    var discovery = new DiscoveryService(store, security, runtimeRegistry, owners, discoveryPolicy, registry);
                    routes = new DiscoveryHttp(runtimeRegistry, runtimePolicy, discovery, store, discoveryPolicy);
                    if (profile == Profile.MCP) {
                        McpPolicy mcpPolicy;
                        try { mcpPolicy = installation.mcpPolicy(); }
                        catch (IOException | RuntimeException invalid) {
                            LoggerFactory.getLogger("org.karabakom.security.audit").atError()
                                    .addKeyValue("code", "INVALID_CONFIGURATION").log("MCP configuration rejected");
                            throw new IOException("Invalid installation security configuration");
                        }
                        if (mcpPolicy.enabled() && mcpPolicy.port() == port)
                            throw new IllegalArgumentException("MCP and REST require separate ports");
                        if (mcpPolicy.enabled()) {
                            mcpResource = mcpPolicy.resourceUri();
                            companion = (tls, verifier, search) ->
                                    McpListener.start(mcpPolicy, tls, verifier, search)::close;
                        }
                    }
                }
                } catch (IOException | RuntimeException | Error failure) {
                    if (routes == null) {
                        try { runtimeRegistry.close(); }
                        catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
                    }
                    throw failure;
                }
            } else if (runtimeFactory != null) routes = service.attach(runtimeFactory);
            if (management instanceof SemanticRegistry registry) {
                if (admin != null) admin.attach(registry);
                int recovered = registry.reconcileNative(16);
                if (recovered > 0) EVENTS.atInfo().addKeyValue("count", recovered).log("PUBLICATION_RECOVERED");
            }
            if (admin != null) {
                var permissions = new java.util.HashSet<>(org.karabakom.security.ApplicationRole.ALL.permissions());
                if (!(routes instanceof RegistrationService.DiscoveryRoutes))
                    permissions.removeIf(permission -> permission.equals("statistics:read")
                            || org.karabakom.setup.ProviderPolicy.CONSUMER_PERMISSIONS.contains(permission));
                admin.applicationPermissions(permissions);
            }
            var activeRoutes = routes;
            var providers = management instanceof SemanticRegistry registry && args[2].equals("https")
                    ? new ProviderHttp(new ProviderRegistry(store,registry,security,owners,providerRuntime)) : null;
            var primary = new RegistrationHttp(service, management, routes, args[2].equals("https"), admin,providers);
            var health = new ServerHealth(store::currentHead);
            server.createContext("/health/", health);
            server.createContext("/", primary::handle);
            if (admin != null) server.createContext("/api/v1/admin/", admin);
            if (server instanceof HttpsServer && routes instanceof RegistrationService.DiscoveryRoutes)
                server.createContext(AgentBootstrapHttp.PATH, new AgentBootstrapHttp(mcpResource));
            if (args[2].equals("https")) server.createContext("/api/v1/auth/configuration",
                    new AuthenticationConfigurationHttp(ProviderPolicy.require(Path.of(args[0]).resolve("karabakom.yaml"))));
            if (args[2].equals("https")) server.createContext("/api/v1/auth/session", new AuthenticatedIdentityHttp(
                    security, humanPolicy, store, routes instanceof RegistrationService.DiscoveryRoutes));
            var studio = args[2].equals("https") ? StudioAssetsHttp.configured() : null;
            if (studio != null) server.createContext("/studio/", studio);
            if (companion != null) stopCompanion = companion.start(identity, service.verifier(), new RegistrationHttp.DiscoverySearch() {
                public String search(ResourceServer.Principal caller, byte[] body, UUID id) {
                    return primary.companionSearch(null, caller, body, id);
                }
                public String explore(String operation, ResourceServer.Principal caller, byte[] body, UUID id) {
                    return primary.companionSearch(Objects.requireNonNull(operation), caller, body, id);
                }
            });
            var secondary = stopCompanion;
            // A bound, never-started JDK listener can retain its socket after stop(0).
            // Acquire the primary port only after the companion has completed startup.
            server.bind(listenAddress, 16);
            server.start();
            var backfill = providers == null ? null : Thread.ofVirtual().name("karabakom-journal-effects")
                    .start(() -> backfillJournalEffects(store));
            var active = server;
            var activeWorkers = workers;
            var approvals = management instanceof SemanticRegistry registry
                    ? Thread.ofVirtual().name("karabakom-approvals").start(() -> {
                        while (!Thread.currentThread().isInterrupted()) {
                            try {
                                Thread.sleep(2000);
                                int published = registry.processApprovals(8);
                                if (published > 0) EVENTS.atInfo().addKeyValue("count", published)
                                        .log("AUTOMATIC_PUBLICATION");
                            } catch (InterruptedException stopped) {
                                return;
                            } catch (RuntimeException unavailable) {
                                EVENTS.atWarn().addKeyValue("exception", unavailable.getClass().getName()).log("APPROVAL_WORKER_UNAVAILABLE");
                            }
                        }
                    }) : null;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                health.stop();
                EVENTS.info("SERVER_STOPPING");
                var sequenceEnded = new java.util.concurrent.atomic.AtomicBoolean();
                CompletableFuture.delayedExecutor(120, TimeUnit.SECONDS).execute(() -> {
                    if (!sequenceEnded.get()) EVENTS.error(
                            "Application shutdown exceeded 120 seconds; protected cleanup remains active");
                });
                try {
                primary.beginShutdown();
                if (backfill != null) backfill.interrupt();
                if (approvals != null) {
                    approvals.interrupt();
                    try { approvals.join(); }
                    catch (InterruptedException stopped) { Thread.currentThread().interrupt(); return; }
                }
                try { active.removeContext("/"); }
                catch (RuntimeException failure) { EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("REST admission close failed"); }
                boolean companionStopped = true;
                try { if (secondary != null) secondary.run(); }
                catch (RuntimeException failure) {
                    companionStopped = false;
                    EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("MCP close failed; shared resources remain protected");
                }
                primary.awaitRequests();
                if (providers != null) providers.clearAnchors();
                try { active.stop(0); }
                catch (RuntimeException failure) { EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("REST close failed"); }
                RegistrationHttp.drain(activeWorkers);
                try { if (admin != null) admin.close(); }
                catch (IOException failure) { EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("Administrative lock close failed"); }
                if (companionStopped) {
                    try { if (activeRoutes != null) activeRoutes.close(); }
                    catch (RuntimeException failure) { EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("Route close failed"); }
                    try { closeStore(store); }
                    catch (IOException | RuntimeException failure) { EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("Store close failed"); }
                }
                } finally { sequenceEnded.set(true); }
            }, "karabakom-shutdown"));
            health.start();
            EVENTS.info("SERVER_STARTED");
        } catch (IOException | RuntimeException | Error failure) {
            boolean companionStopped = true;
            try { if (stopCompanion != null) stopCompanion.run(); }
            catch (RuntimeException cleanup) { companionStopped = false; failure.addSuppressed(cleanup); }
            try { if (server != null) server.stop(0); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            try { if (workers != null) RegistrationHttp.drain(workers); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            try { if (admin != null) admin.close(); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            if (companionStopped) {
                try { if (routes != null) routes.close(); }
                catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
                try { closeStore(store); }
                catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            }
            throw failure;
        }
    }

    private static void closeStore(Tdb2KnowledgeStore store) throws IOException {
        while (true) {
            try { store.close(); return; }
            catch (IOException pending) {
                if (!"PERSISTENCE_CLOSE_TIMEOUT".equals(pending.getMessage())) throw pending;
                EVENTS.atError().addKeyValue("exception", pending.getClass().getName()).log("Store close exceeded 120 seconds; waiting for protected completion");
            }
        }
    }

    private static void backfillJournalEffects(Tdb2KnowledgeStore store) {
        int batch = 32;
        int retries = 0;
        while (!Thread.currentThread().isInterrupted()) {
            try {
                if (store.backfillJournalEffects(batch)) return;
                retries = 0;
            } catch (RuntimeException failure) {
                if (Thread.currentThread().isInterrupted()) return;
                if (batch > 1 && Set.of("PROVIDER_READ_LIMIT","PROVIDER_READ_UNAVAILABLE",
                        "PERSISTENCE_DEADLINE_CANCELLED","PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN")
                        .contains(Objects.toString(failure.getMessage(),""))) {
                    batch /= 2;
                    continue;
                }
                if (Set.of("PERSISTENCE_ADMISSION_TIMEOUT","PERSISTENCE_WRITER_TIMEOUT")
                        .contains(Objects.toString(failure.getMessage(),"")) && retries++ < 4) continue;
                EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("Registry effect backfill paused");
                return;
            }
        }
    }

    private static void startBootstrap(String[] args, int port, LocalAdministrator credential, AdminPolicy policy) throws IOException {
        var context = ServerIdentity.load().context();
        var server = HttpsServer.create();
        server.setHttpsConfigurator(new HttpsConfigurator(context) {
            @Override public void configure(HttpsParameters connection) {
                var parameters = context.getDefaultSSLParameters();
                parameters.setProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
                connection.setSSLParameters(parameters);
            }
        });
        var workers = new ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(16));
        AdministrativeHttp admin;
        try { admin = new AdministrativeHttp(credential, policy, Path.of(args[0])); }
        catch (IOException | RuntimeException | Error failure) {
            server.stop(0);
            RegistrationHttp.drain(workers);
            throw failure;
        }
        try {
            server.setExecutor(workers);
            server.createContext("/api/v1/admin/", admin);
            server.createContext("/api/v1/auth/configuration", new AuthenticationConfigurationHttp(null));
            var studio = StudioAssetsHttp.configured();
            if (studio != null) server.createContext("/studio/", studio);
            server.createContext("/health/", new ServerHealth(null));
            server.createContext("/", exchange -> {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
            });
            var address = System.getenv().getOrDefault("KARABAKOM_TLS_BIND", "127.0.0.1");
            if (address.isBlank()) throw new IOException("Missing TLS bind address");
            server.bind(new InetSocketAddress(InetAddress.getByName(address), port), 16);
            server.start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                EVENTS.info("BOOTSTRAP_STOPPING");
                server.stop(0);
                RegistrationHttp.drain(workers);
                try { admin.close(); }
                catch (IOException failure) { EVENTS.atError().addKeyValue("exception", failure.getClass().getName()).log("Administrative lock close failed"); }
            }, "karabakom-bootstrap-shutdown"));
            EVENTS.info("BOOTSTRAP_STARTED");
        } catch (IOException | RuntimeException | Error failure) {
            server.stop(0);
            RegistrationHttp.drain(workers);
            try { admin.close(); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

}
