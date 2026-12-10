// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.McpSchema.CacheScope;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.transport.HttpServletMcpTransport;
import io.modelcontextprotocol.server.transport.DefaultServerTransportSecurityValidator;
import jakarta.servlet.DispatcherType;
import java.io.IOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.net.ssl.SSLContext;
import org.eclipse.jetty.ee11.servlet.FilterHolder;
import org.eclipse.jetty.ee11.servlet.ServletContextHandler;
import org.eclipse.jetty.ee11.servlet.ServletHolder;
import org.eclipse.jetty.server.*;
import org.eclipse.jetty.server.handler.GracefulHandler;
import org.eclipse.jetty.util.ssl.SslContextFactory;
import org.eclipse.jetty.util.thread.QueuedThreadPool;
import org.karabakom.registration.RegistrationHttp.DiscoverySearch;
import org.karabakom.security.ResourceServer;
import org.karabakom.setup.McpPolicy;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Hosts a stateless SDK endpoint under the shared installation verifier. The outer
 * filter authenticates each dispatch before the SDK extracts a consumer context.
 * Tool dispatch shares the installation workload controls. */
public final class McpListener implements AutoCloseable {
    private final Server server;
    private final GracefulHandler graceful;
    private boolean closed;

    private McpListener(Server server, GracefulHandler graceful) {
        this.server = server;
        this.graceful = graceful;
    }

    /** Binds one enabled MCP endpoint to the shared TLS identity and admitted discovery route. */
    public static McpListener start(McpPolicy policy, SSLContext tls, ResourceServer verifier, DiscoverySearch search) throws IOException {
        if (!policy.enabled()) throw new IllegalArgumentException("MCP disabled");
        var admission = new McpAdmission(policy, verifier);
        verifier.requireVerificationKeys();
        var server = httpsServer(policy, tls);
        try {
            var json = JsonFactory.builder().streamReadConstraints(StreamReadConstraints.builder()
                    .maxNestingDepth(64).build()).build();
            var mapper = new JacksonMcpJsonMapper(JsonMapper.builder(json)
                    .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());
            var sdk = McpServer.builder().jsonMapper(mapper)
                    .serverInfo(io.modelcontextprotocol.modern.McpSchema.Implementation.builder("karabakom", "0.1.0-SNAPSHOT").build())
                    .discoverCache(0, CacheScope.PRIVATE)
                    .feature(SemanticTools.feature(search, mapper, verifier))
                    .supportedVersions(List.of("2026-07-28")).build();
            var servlet = HttpServletMcpTransport.builder(sdk).jsonMapper(mapper).endpoint(policy.endpoint())
                    .contextExtractor(req -> McpTransportContext.create(Map.of(McpAdmission.CONSUMER,
                            req.getAttribute(McpAdmission.CONSUMER), McpAdmission.STEP_UP, req.getAttribute(McpAdmission.STEP_UP),
                            McpAdmission.CORRELATION, req.getAttribute(McpAdmission.CORRELATION))))
                    .httpHeaderValidator(DefaultServerTransportSecurityValidator.builder()
                            .allowedHost(policy.resourceUri().getRawAuthority())
                            .allowedOrigin("https://" + policy.resourceUri().getRawAuthority()).build())
                    .maxRequestSize(policy.requestBytes()).build();
            var context = new ServletContextHandler();
            context.setContextPath("/");
            var holder = new ServletHolder(servlet);
            holder.setInitOrder(0);
            context.addServlet(holder, policy.endpoint());
            context.addFilter(new FilterHolder(admission), "/*", EnumSet.allOf(DispatcherType.class));
            var graceful = new GracefulHandler(context);
            server.setHandler(graceful);
            server.start();
            return new McpListener(server, graceful);
        } catch (Exception | Error failure) {
            try { stop(server); } catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            if (failure instanceof Error error) throw error;
            throw new IOException("Cannot start MCP HTTPS listener", failure);
        }
    }

    static Server httpsServer(McpPolicy policy, SSLContext identity) {
        var pool = new QueuedThreadPool(24, 4);
        pool.setName("karabakom-mcp");
        var server = new Server(pool);
        server.setStopTimeout(policy.stopMillis());
        var ssl = new SslContextFactory.Server();
        ssl.setSslContext(Objects.requireNonNull(identity));
        ssl.setIncludeProtocols("TLSv1.3", "TLSv1.2");
        var http = new HttpConfiguration();
        http.addCustomizer(new SecureRequestCustomizer());
        http.setSendServerVersion(false);
        http.setRequestHeaderSize(12288);
        http.setMinRequestDataRate(1024);
        http.setMinResponseDataRate(1024);
        var connector = new ServerConnector(server, 1, 1, new SslConnectionFactory(ssl, "http/1.1"),
                new HttpConnectionFactory(http));
        connector.setHost(policy.bind());
        connector.setPort(policy.port());
        connector.setIdleTimeout(policy.idleMillis());
        server.addConnector(connector);
        server.addBean(new ConnectionLimit(32, server));
        return server;
    }

    private static void stop(Server server) {
        try {
            // Close sockets, including partial
            // handshakes, before waiting for container workers to finish.
            for (var connector : server.getConnectors()) connector.stop();
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot stop MCP HTTPS connector", failure);
        } finally {
            try {
                server.stop();
            } catch (Exception failure) {
                throw new IllegalStateException("Cannot stop MCP HTTPS server", failure);
            } finally {
                server.destroy();
            }
        }
    }

    @Override public synchronized void close() {
        if (closed) return;
        var completion = graceful.shutdown();
        boolean interrupted = false;
        try {
            while (true) {
                try {
                    completion.get(120, TimeUnit.SECONDS);
                    break;
                } catch (TimeoutException pending) {
                    org.slf4j.LoggerFactory.getLogger(McpListener.class).error(
                            "MCP request drain exceeded 120 seconds; waiting for handler completion", pending);
                } catch (InterruptedException pending) { interrupted = true; }
            }
        } catch (java.util.concurrent.ExecutionException failure) {
            throw new IllegalStateException("MCP request drain failed", failure);
        } finally {
            if (interrupted) org.slf4j.LoggerFactory.getLogger(McpListener.class).warn(
                    "MCP shutdown interruption deferred until handler drain completes");
        }
        stop(server);
        closed = true;
    }
}
