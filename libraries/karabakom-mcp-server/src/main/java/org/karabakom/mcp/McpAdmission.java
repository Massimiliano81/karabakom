// SPDX-License-Identifier: Apache-2.0
package org.karabakom.mcp;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.AdmissionEvent;
import org.karabakom.setup.McpPolicy;
import tools.jackson.databind.ObjectMapper;

/** Admits a single exact protocol route and serves its configured OAuth metadata.
 * Authentication, scope and local jurisdiction are evaluated on every request.
 * Only an immutable verified principal crosses into SDK context. All counters
 * are JVM-local. Only administratively provisioned consumers can allocate a
 * counter. Failures before SDK dispatch produce redacted HTTP responses. */
final class McpAdmission implements Filter {
    static final String CONSUMER = "org.karabakom.mcp.consumer";
    private final McpPolicy policy;
    private final ResourceServer verifier;
    private final ResourceServer.MachineResource resource;
    private final String metadataPath, metadata, challenge, authority;
    private final Semaphore slots = new Semaphore(8);
    private final Map<String,Integer> consumers = new HashMap<>();
    private long window = System.nanoTime();
    private int arrivals;

    McpAdmission(McpPolicy policy, ResourceServer verifier) {
        this.policy = policy;
        this.verifier = verifier;
        resource = verifier.machineResource(policy.resourceUri());
        authority = policy.resourceUri().getRawAuthority();
        metadataPath = "/.well-known/oauth-protected-resource" + policy.endpoint();
        challenge = "Bearer resource_metadata=\"https://" + authority + metadataPath + "\", scope=\"discovery:read\"";
        metadata = new ObjectMapper().writeValueAsString(Map.of("resource", policy.resourceUri().toASCIIString(),
                "authorization_servers", List.of(resource.issuer()), "scopes_supported", List.of("discovery:read"),
                "bearer_methods_supported", List.of("header")));
    }

    private synchronized boolean admit(String client) {
        long now = System.nanoTime();
        if (now - window >= 60_000_000_000L) {
            window = now;
            arrivals = 0;
            consumers.clear();
        }
        if (client == null) {
            if (arrivals >= 240) return false;
            arrivals++;
            return true;
        }
        int count = consumers.getOrDefault(client, 0);
        if (count >= 30) return false;
        consumers.put(client, count + 1);
        return true;
    }

    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        var req = (HttpServletRequest) request;
        var res = (HttpServletResponse) response;
        var correlation = UUID.randomUUID();
        res.setHeader("Cache-Control", "private, no-store");
        res.setHeader("X-Content-Type-Options", "nosniff");
        boolean acquired = slots.tryAcquire();
        try {
            if (!acquired || !admit(null)) {
                limited(res, correlation, null);
                return;
            }
            if (!req.isSecure() || req.getDispatcherType() != DispatcherType.REQUEST) { res.setStatus(403); return; }
            if (!only(req, "Host", authority)) { res.setStatus(421); return; }
            if (req.getHeader("Origin") != null && !only(req, "Origin", "https://" + authority)) {
                res.setStatus(403);
                return;
            }
            if (req.getQueryString() != null) { res.setStatus(400); return; }
            if (metadataPath.equals(req.getRequestURI())) {
                if (!"GET".equals(req.getMethod())) { method(res, "GET"); return; }
                res.setContentType("application/json");
                res.getWriter().write(metadata);
                return;
            }
            if (!policy.endpoint().equals(req.getRequestURI())) { res.setStatus(404); return; }
            var principal = authorize(req, res, correlation);
            if (principal == null) return;
            if (!"POST".equals(req.getMethod())) { method(res, "POST"); return; }
            if (req.getContentLengthLong() > policy.requestBytes()) { res.setStatus(413); return; }
            if (!acceptsJson(req)) { res.setStatus(406); return; }
            req.setAttribute(CONSUMER, principal);
            try {
                var bounded = new JsonResponse(res);
                chain.doFilter(req, bounded);
                bounded.finish();
            } finally {
                req.removeAttribute(CONSUMER);
            }
        } catch (RuntimeException | ServletException failure) {
            if (!res.isCommitted()) {
                res.resetBuffer();
                res.setStatus(503);
            }
        } finally {
            if (acquired) slots.release();
        }
    }

    private ResourceServer.Principal authorize(HttpServletRequest req, HttpServletResponse res, UUID correlation) {
        var headers = req.getHeaders("Authorization");
        if (!headers.hasMoreElements()) {
            verifier.admissionEvent(correlation, AdmissionEvent.MISSING_TOKEN, null);
            reject(res, 401, "");
            return null;
        }
        String header = headers.nextElement();
        if (headers.hasMoreElements() || header.length() > 8199 ||
                !header.matches("(?i:Bearer) +[A-Za-z0-9._~+/-]+=*")) {
            verifier.admissionEvent(correlation, AdmissionEvent.MALFORMED_AUTHORIZATION, null);
            reject(res, 400, "invalid_request");
            return null;
        }
        ResourceServer.Principal caller;
        try {
            caller = resource.authenticate(header.substring(7).stripLeading(), correlation);
        } catch (ResourceServer.KeySourceUnavailable unavailable) {
            res.setStatus(503);
            return null;
        } catch (SecurityException invalid) {
            reject(res, 401, "invalid_token");
            return null;
        }
        if (!caller.scopes().contains("discovery:read")) {
            verifier.admissionEvent(correlation, AdmissionEvent.SCOPE_DENIED, caller);
            reject(res, 403, "insufficient_scope");
            return null;
        }
        try {
            verifier.discoveryGrant(caller, false, correlation);
        } catch (SecurityException denied) {
            res.setStatus(403);
            return null;
        }
        if (!admit(caller.client())) {
            limited(res, correlation, caller);
            return null;
        }
        return caller;
    }

    private void limited(HttpServletResponse res, UUID id, ResourceServer.Principal caller) {
        verifier.admissionEvent(id, AdmissionEvent.RATE_LIMITED, caller);
        res.setStatus(429);
    }

    // The synchronous catalog uses the MCP unweighted JSON/SSE Accept profile.
    private static boolean acceptsJson(HttpServletRequest request) {
        var values = Collections.list(request.getHeaders("Accept"));
        if (values.isEmpty()) return true;
        boolean json = false;
        for (String line : values) {
            for (String range : line.split(",", -1)) {
                String type = range.strip();
                if (type.contains(";")) return false;
                json |= "application/json".equalsIgnoreCase(type) || "*/*".equals(type)
                        || "application/*".equalsIgnoreCase(type);
            }
        }
        return json;
    }

    private static boolean only(HttpServletRequest req, String name, String expected) {
        return Collections.list(req.getHeaders(name)).equals(List.of(expected));
    }

    private void reject(HttpServletResponse res, int status, String error) {
        res.setHeader("WWW-Authenticate", challenge + (error.isEmpty() ? "" : ", error=\"" + error + "\""));
        res.setStatus(status);
    }

    private static void method(HttpServletResponse res, String allowed) {
        res.setHeader("Allow", allowed);
        res.setStatus(405);
    }

    /** The synchronous empty catalog produces JSON through the SDK writer. Buffer a
     * bounded response so serialization failure cannot commit a partial success. */
    private static final class JsonResponse extends HttpServletResponseWrapper {
        private final StringBuilder body = new StringBuilder();
        private final PrintWriter writer = new PrintWriter(new Writer() {
            @Override public void write(char[] chars, int off, int len) {
                if (len > 65536 - body.length()) throw new IllegalStateException();
                body.append(chars, off, len);
            }
            @Override public void flush() {}
            @Override public void close() {}
        });

        JsonResponse(HttpServletResponse response) { super(response); }
        @Override public PrintWriter getWriter() { return writer; }
        @Override public void sendError(int status, String message) { setStatus(status); }
        @Override public void sendError(int status) { setStatus(status); }
        void finish() throws IOException {
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 65536) { setStatus(503); return; }
            setContentLength(bytes.length);
            super.getOutputStream().write(bytes);
        }
    }
}
