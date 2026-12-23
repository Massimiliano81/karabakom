// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import javax.net.ssl.*;
import org.karabakom.registry.SemanticClassification;

/**
 * Single-use direct provider transport. Only explicitly granted private anonymous requests may omit TLS.
 * No proxy, redirects, cookies or retries. Cancellation closes
 * the underlying TCP socket, including during blocked TLS writes. Callers own and erase the secret.
 */
final class AiTransport {
    record Result(String outcome, List<String> models, String responseModel,
                  Integer inputTokens, Integer outputTokens) {
        Result(String outcome, List<String> models) {
            this(outcome, models, null, null, null);
        }
    }
    private static final Semaphore SLOTS = new Semaphore(10);
    private final Socket socket = new Socket(Proxy.NO_PROXY);
    private volatile boolean expired;
    private SemanticClassification.Request request;
    private SemanticClassification.Reply answer;

    SemanticClassification.Reply classify(SemanticClassification.Request classification,
            String preset, String endpoint, String model, String zone, String fingerprint,
            byte[] secret, BooleanSupplier admit) {
        request = Objects.requireNonNull(classification);
        try {
            var result = run("inference",preset,endpoint,model,zone,fingerprint,secret,admit);
            if (!result.outcome().equals("OK") || answer == null || System.nanoTime() >= request.deadline())
                throw new IllegalStateException("SEMANTIC_PROVIDER_UNAVAILABLE");
            return answer;
        } finally {
            request = null;
            answer = null;
        }
    }
    private final AiDestination.Resolver resolver;

    AiTransport() { this(InetAddress::getAllByName); }

    AiTransport(AiDestination.Resolver resolver) { this.resolver = resolver; }

    static String binding(String preset, String endpoint, String model, String zone) {
        return AiGrant.read(preset, endpoint, model, zone).fingerprint();
    }

    void cancel() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // Terminal path, never retry or log provider input.
        }
    }

    Result run(String operation, String preset, String endpoint, String model, String zone,
               String fingerprint, byte[] secret, BooleanSupplier admit) {
        if (!SLOTS.tryAcquire()) return result("BUSY");
        long wait = request == null ? 60_000_000_000L : Math.max(0,request.deadline()-System.nanoTime());
        Thread worker = Thread.currentThread();
        boolean semantic = request != null;
        Thread deadline = Thread.startVirtualThread(() -> {
            try {
                long end = System.nanoTime() + wait;
                long left = wait;
                while (left > 0 && !worker.isInterrupted()) {
                    // Interrupting a platform worker alone cannot wake a blocking TLS socket.
                    TimeUnit.NANOSECONDS.sleep(semantic ? Math.min(left,50_000_000L) : left);
                    left = end - System.nanoTime();
                }
                expired = left <= 0;
                cancel();
            } catch (InterruptedException done) {
                Thread.currentThread().interrupt();
            }
        });
        try (socket; var credential = AiCredential.decode(secret)) {
            var g = AiGrant.read(preset, endpoint, model, zone);
            if (!g.fingerprint().equals(fingerprint) || (operation.equals("inference") && !g.inferenceAllowed()))
                return result("POLICY");
            if (!Set.of("connection", "models", "inference").contains(operation)
                    || operation.equals("models") && !g.profile().discovery()) return result("UNSUPPORTED");
            boolean list = !operation.equals("inference");
            boolean http = g.base().getScheme().equals("http");
            if (http && list && !g.profile().discovery()) return result("UNSUPPORTED");
            boolean anonymous = g.auth().equals("none");
            if (anonymous != (secret.length == 0) || anonymous && g.clientStore() != null
                    || http && (!anonymous || zone.equals("public"))) return result("POLICY");
            if (request != null && !g.permitsSemantic()) return result("POLICY");
            var factory = http ? null : g.factory(credential.password());
            int port = g.base().getPort() == -1 ? (http ? 80 : 443) : g.base().getPort();
            if (!admit.getAsBoolean()) return result("STALE");
            var peer = g.destination().resolve(g.base().getHost(), resolver);
            if (!g.fingerprint().equals(binding(preset, endpoint, model, zone))
                    || !admit.getAsBoolean()) return result("STALE");
            socket.connect(new InetSocketAddress(peer, port), 10000);
            if (!socket.getInetAddress().equals(peer) || socket.getPort() != port) return result("POLICY");
            socket.setSoTimeout(10000);
            if (http) {
                if (!g.fingerprint().equals(binding(preset, endpoint, model, zone))
                        || !admit.getAsBoolean()) return result("STALE");
                return exchange(socket, g, operation, credential, admit);
            }
            String host = g.base().getHost();
            try (SSLSocket tls = (SSLSocket) factory.createSocket(socket, host, port, true)) {
                SSLParameters params = tls.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                params.setServerNames(List.of(new SNIHostName(host)));
                params.setProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
                tls.setSSLParameters(params);
                if (g.clientStore() != null && (!g.fingerprint().equals(binding(preset, endpoint, model, zone))
                        || !admit.getAsBoolean())) return result("STALE");
                tls.startHandshake();
                if (g.clientStore() != null && tls.getSession().getLocalCertificates() == null)
                    return result("TLS");
                if (!g.fingerprint().equals(binding(preset, endpoint, model, zone))
                        || !admit.getAsBoolean()) return result("STALE");
                if (list && !g.profile().discovery()) return result("TLS_ONLY");
                return exchange(tls, g, operation, credential, admit);
            }
        } catch (SocketTimeoutException ignored) {
            return result("TIMEOUT");
        } catch (SSLException | java.security.GeneralSecurityException ignored) {
            return result("TLS");
        } catch (IllegalArgumentException ignored) {
            return result("POLICY");
        } catch (Exception ignored) {
            return result(expired ? "TIMEOUT" : "UNAVAILABLE");
        } finally {
            deadline.interrupt();
            SLOTS.release();
        }
    }

    private static Result result(String status) {
        return new Result(status, List.of());
    }

    private Result exchange(Socket channel, AiGrant g, String operation, AiCredential credential,
                            BooleanSupplier admit) throws IOException {
        boolean list = !operation.equals("inference");
        if (request != null && credential.reflected(request.data())) return result("PROTOCOL");
        send(channel.getOutputStream(), g, list, credential.token(),request,admit);
        var response = receive(new BufferedInputStream(channel.getInputStream()), g, list, operation.equals("models"),this);
        if (answer != null && AiCodec.reflectsCredential(answer.json(),credential)) return result("PROTOCOL");
        if (response.responseModel() != null && credential.matches(response.responseModel())) return result("PROTOCOL");
        for (String id : response.models()) {
            if (credential.matches(id)) return result("PROTOCOL");
        }
        return expired ? result("TIMEOUT") : response;
    }

    static void send(OutputStream out, AiGrant g, boolean list, byte[] secret) throws IOException {
        send(out,g,list,secret,null,() -> true);
    }

    private static void send(OutputStream out, AiGrant g, boolean list, byte[] secret,
            SemanticClassification.Request request, BooleanSupplier admit) throws IOException {
        if (!list && !g.inferenceAllowed()) throw new IllegalArgumentException();
        boolean anonymous = g.auth().equals("none");
        if (secret == null || anonymous != (secret.length == 0) || secret.length > 4096
                || !anonymous && !g.base().getScheme().equals("https")) throw new IllegalArgumentException();
        for (byte b : secret) if (b < 33 || b > 126) throw new IllegalArgumentException();
        byte[] body = list ? new byte[0] : request == null ? AiCodec.body(g) : AiCodec.semanticBody(g,request);
        String head = (list ? "GET " : "POST ") + AiCodec.route(g, list) + " HTTP/1.1\r\nHost: "
                + g.base().getRawAuthority() + "\r\nConnection: close\r\nAccept: application/json\r\n"
                + (list ? "" : "Content-Type: application/json\r\nContent-Length: " + body.length + "\r\n")
                + (anonymous ? "" : AiCodec.headers(g));
        if (request != null && !admit.getAsBoolean()) throw new IOException("STALE");
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        if (!anonymous) {
            out.write(secret);
            out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
        }
        out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
        if (request != null && !admit.getAsBoolean()) throw new IOException("STALE");
        out.write(body);
        out.flush();
    }

    static Result receive(InputStream input, AiGrant g, boolean list, boolean show) throws IOException {
        return receive(input,g,list,show,null);
    }

    private static Result receive(InputStream input, AiGrant g, boolean list, boolean show,
            AiTransport call) throws IOException {
        try {
            String status = line(input);
            if (!status.matches("HTTP/1[.]1 [1-5][0-9]{2} .*")) throw new IOException();
            String code = status.substring(9, 12);
            if (!code.equals("200")) return result(switch (code) {
                case "401", "403" -> "AUTHENTICATION";
                case "429" -> "RATE_LIMIT";
                case "408", "504" -> "TIMEOUT";
                default -> code.startsWith("5") ? "UNAVAILABLE" : "REJECTED";
            });
            Map<String, String> headers = new HashMap<>();
            int remaining = 16384;
            for (String line; !(line = line(input)).isEmpty();) {
                int i = line.indexOf(':');
                if (i <= 0 || (remaining -= line.length() + 2) < 0) throw new IOException();
                String key = line.substring(0, i).toLowerCase(Locale.ROOT);
                if (!key.matches("[a-z0-9-]+")) throw new IOException();
                if (headers.put(key, line.substring(i + 1).trim().toLowerCase(Locale.ROOT)) != null
                        && Set.of("content-type", "content-length", "transfer-encoding", "content-encoding").contains(key))
                    throw new IOException();
            }
            if (!headers.getOrDefault("content-type", "").matches("application/json(; *charset=utf-8)?")
                    || !headers.getOrDefault("content-encoding", "identity").equals("identity"))
                throw new IOException();
            byte[] body;
            if (headers.containsKey("transfer-encoding")) {
                if (!headers.get("transfer-encoding").equals("chunked") || headers.containsKey("content-length"))
                    throw new IOException();
                var bytes = new ByteArrayOutputStream();
                for (int i = 0; ; i++) {
                    String hex = line(input);
                    if (i >= 1024 || !hex.matches("[0-9a-fA-F]{1,6}")) throw new IOException();
                    int count = Integer.parseInt(hex, 16);
                    bytes.write(exact(input, count, 262144 - bytes.size()));
                    if (!line(input).isEmpty()) throw new IOException();
                    if (count == 0) break;
                }
                body = bytes.toByteArray();
            } else {
                String size = headers.getOrDefault("content-length", "");
                if (!size.matches("[0-9]{1,6}")) throw new IOException();
                body = exact(input, Integer.parseInt(size), 262144);
            }
            try {
                if (call != null && call.request != null) {
                    var reply = AiCodec.semanticReply(g,body,call.request.maxTokens());
                    call.answer = reply;
                    return new Result("OK",List.of(),reply.model(),reply.inputTokens(),reply.outputTokens());
                }
                var decoded = AiCodec.decode(g, body, list);
                return list && !show ? result("OK") : decoded;
            } catch (IOException invalidBody) {
                return result(list ? "CATALOG_INVALID" : "PROTOCOL");
            }
        } catch (IOException ignored) {
            if (ignored instanceof SocketTimeoutException || ignored instanceof SocketException) throw ignored;
            return result("PROTOCOL");
        }
    }

    private static byte[] exact(InputStream stream, int size, int max) throws IOException {
        if (size > max) throw new IOException();
        byte[] bytes = stream.readNBytes(size);
        if (bytes.length != size) throw new IOException();
        return bytes;
    }

    private static String line(InputStream input) throws IOException {
        StringBuilder value = new StringBuilder();
        while (value.length() < 4096) {
            int b = input.read();
            if (b == 13 && input.read() == 10) return value.toString();
            if (b < 32 || b > 126) throw new IOException();
            value.append((char) b);
        }
        throw new IOException();
    }
}
