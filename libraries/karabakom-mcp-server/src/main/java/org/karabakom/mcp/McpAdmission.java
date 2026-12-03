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
    static final String CORRELATION = "org.karabakom.mcp.correlation";
    static final String CONSUMER = "org.karabakom.mcp.consumer";
    static final String STEP_UP = "org.karabakom.mcp.stepUp";

    /** Request-confined outcome set only by SDK resolution of a validated tool call. */
    static final class ScopeChallenge {
        String required;
    }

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
        challenge = "Bearer resource_metadata=\"https://" + authority + metadataPath + "\"";
        metadata = new ObjectMapper().writeValueAsString(Map.of("resource", policy.resourceUri().toASCIIString(),
                "authorization_servers", List.of(resource.issuer()),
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
            if (req.getHeader("Content-Encoding") != null) { res.setStatus(415); return; }
            String encoding = req.getCharacterEncoding();
            if (encoding != null && !"UTF-8".equalsIgnoreCase(encoding)) { res.setStatus(415); return; }
            byte[] body = req.getInputStream().readNBytes(policy.requestBytes() + 1);
            if (body.length > policy.requestBytes()) { res.setStatus(413); return; }
            try {
                StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(body));
            } catch (java.nio.charset.CharacterCodingException malformed) {
                res.setStatus(400);
                return;
            }
            var stepUp = new ScopeChallenge();
            req.setAttribute(STEP_UP, stepUp);
            req.setAttribute(CORRELATION, correlation);
            req.setAttribute(CONSUMER, principal);
            try {
                // Only tool calls can carry both textual and structured discovery results.
                int budget = "tools/call".equals(req.getHeader("Mcp-Method")) ? 256 * 1024 : 65536;
                var bounded = new JsonResponse(res, budget);
                chain.doFilter(new Utf8Request(req, body), bounded);
                if (stepUp.required == null) {
                    bounded.finish();
                } else {
                    res.setContentLength(0);
                    reject(res, 403, "insufficient_scope", stepUp.required);
                }
            } finally {
                req.removeAttribute(STEP_UP);
                req.removeAttribute(CONSUMER);
                req.removeAttribute(CORRELATION);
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
        String operation = null;
        if (only(req, "Mcp-Method", "tools/call") && Collections.list(req.getHeaders("Mcp-Name")).size() == 1) {
            String name = io.modelcontextprotocol.modern.server.transport.McpHeaderDecoder.decodeValue(req.getHeader("Mcp-Name").strip());
            if (name != null) operation = SemanticTools.permission(name);
        }
        var headers = req.getHeaders("Authorization");
        if (!headers.hasMoreElements()) {
            verifier.admissionEvent(correlation, AdmissionEvent.MISSING_TOKEN, null);
            reject(res, 401, "", operation);
            return null;
        }
        String header = headers.nextElement();
        if (headers.hasMoreElements() || header.length() > 8199 ||
                !header.matches("(?i:Bearer) +[A-Za-z0-9._~+/-]+=*")) {
            verifier.admissionEvent(correlation, AdmissionEvent.MALFORMED_AUTHORIZATION, null);
            reject(res, 400, "invalid_request", null);
            return null;
        }
        ResourceServer.Principal caller;
        try {
            caller = resource.authenticate(header.substring(7).stripLeading(), correlation);
        } catch (ResourceServer.KeySourceUnavailable unavailable) {
            res.setStatus(503);
            return null;
        } catch (SecurityException invalid) {
            reject(res, 401, "invalid_token", null);
            return null;
        }
        var supported = org.karabakom.setup.ProviderPolicy.CONSUMER_PERMISSIONS;
        var effective = supported.stream().filter(p -> verifier.permitsConsumer(caller, p)).findFirst();
        if (effective.isEmpty()) {
            if (operation != null && verifier.hasLocalConsumerPermission(caller, operation)) {
                verifier.admissionEvent(correlation, AdmissionEvent.SCOPE_DENIED, caller);
                reject(res, 403, "insufficient_scope", operation);
            } else {
                verifier.admissionEvent(correlation, Collections.disjoint(caller.scopes(), supported)
                        ? AdmissionEvent.SCOPE_DENIED : AdmissionEvent.LOCAL_GRANT_DENIED, caller);
                res.setStatus(403);
            }
            return null;
        }
        try {
            verifier.consumerGrant(caller, effective.get(), false, correlation);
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

    private void reject(HttpServletResponse res, int status, String error, String scope) {
        res.setHeader("WWW-Authenticate", challenge + (error.isEmpty() ? "" : ", error=\"" + error + "\"")
                + (scope == null ? "" : ", scope=\"" + scope + "\""));
        res.setStatus(status);
    }

    private static void method(HttpServletResponse res, String allowed) {
        res.setHeader("Allow", allowed);
        res.setStatus(405);
    }

    /** Replay the validated, bounded entity to the synchronous SDK transport. */
    private static final class Utf8Request extends HttpServletRequestWrapper {
        private final ByteArrayInputStream body;

        Utf8Request(HttpServletRequest request, byte[] bytes) {
            super(request);
            body = new ByteArrayInputStream(bytes);
        }

        @Override public String getCharacterEncoding() { return StandardCharsets.UTF_8.name(); }
        @Override public ServletInputStream getInputStream() {
            return new ServletInputStream() {
                @Override public int read() { return body.read(); }
                @Override public int read(byte[] out, int off, int len) { return body.read(out, off, len); }
                @Override public boolean isFinished() { return body.available() == 0; }
                @Override public boolean isReady() { return true; }
                @Override public void setReadListener(ReadListener listener) {
                    throw new IllegalStateException("Synchronous transport");
                }
            };
        }
    }

    /** The SDK serializes structured results and their textual compatibility copies. Buffer a
     * bounded response so serialization failure cannot commit a partial success. */
    private static final class JsonResponse extends HttpServletResponseWrapper {
        private final int maxBytes;
        private final StringBuilder body = new StringBuilder();
        private final PrintWriter writer = new PrintWriter(new Writer() {
            @Override public void write(char[] chars, int off, int len) {
                if (len > maxBytes - body.length()) throw new IllegalStateException();
                body.append(chars, off, len);
            }
            @Override public void flush() {}
            @Override public void close() {}
        });

        JsonResponse(HttpServletResponse response, int maxBytes) {
            super(response);
            this.maxBytes = maxBytes;
        }
        @Override public PrintWriter getWriter() { return writer; }
        @Override public void sendError(int status, String message) { setStatus(status); }
        @Override public void sendError(int status) { setStatus(status); }
        void finish() throws IOException {
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            if (bytes.length > maxBytes) { setStatus(503); return; }
            setContentLength(bytes.length);
            super.getOutputStream().write(bytes);
        }
    }
}
