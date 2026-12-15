// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.JsonParser;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

/** One bounded, non-redirecting HTTPS metadata probe to an explicitly allowed issuer host.
 * The socket connects to the checked DNS answer and TLS still verifies the original host. */
final class SafeOidcDiscovery {
    private static final ThreadPoolExecutor DNS = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1), task -> {
                Thread thread = new Thread(task, "karabakom-oidc-dns");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.AbortPolicy());
    private SafeOidcDiscovery() {}

    static void check(String issuer, Set<String> allowlist) throws IOException {
        URI uri;
        try { uri = URI.create(issuer); }
        catch (RuntimeException invalid) { throw new IOException("Invalid issuer"); }
        String host = uri.getHost();
        int port = uri.getPort() < 0 ? 443 : uri.getPort();
        String allowedAuthority = host == null ? "" : host.toLowerCase(Locale.ROOT) + ":" + port;
        if (!"https".equals(uri.getScheme()) || host == null
                || !(allowlist.contains(allowedAuthority) || port == 443 && allowlist.contains(host.toLowerCase(Locale.ROOT)))
                || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
                || uri.getPort() < -1 || uri.getPort() == 0)
            throw new IOException("Issuer host is not allowed for discovery testing");
        String path = (uri.getRawPath() == null ? "" : uri.getRawPath()) + "/.well-known/openid-configuration";
        if (!path.startsWith("/") || path.length() > 2048 || path.contains("\r") || path.contains("\n"))
            throw new IOException("Invalid discovery path");
        InetAddress[] answers;
        Future<InetAddress[]> lookup;
        try { lookup = DNS.submit(() -> InetAddress.getAllByName(host)); }
        catch (RejectedExecutionException busy) { throw new IOException("Issuer DNS check unavailable"); }
        try { answers = lookup.get(3000, TimeUnit.MILLISECONDS); }
        catch (TimeoutException timeout) { lookup.cancel(true); throw new IOException("Issuer DNS timeout"); }
        catch (ExecutionException failed) { throw new IOException("Issuer DNS check failed"); }
        catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            throw new IOException("Issuer DNS check interrupted");
        }
        if (answers.length == 0 || answers.length > 16) throw new IOException("Invalid issuer DNS response");
        InetAddress address = answers[0];
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isMulticastAddress()) throw new IOException("Unsafe issuer address");
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(12);
        try (Socket raw = new Socket()) {
            raw.connect(new InetSocketAddress(address, port), 3000);
            raw.setSoTimeout(3000);
            try (SSLSocket tls = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(raw, host, port, true)) {
            SSLParameters parameters = tls.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            tls.setSSLParameters(parameters);
            tls.setSoTimeout(3000);
            tls.startHandshake();
            String authority = host + (port == 443 ? "" : ":" + port);
            tls.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: " + authority
                    + "\r\nAccept: application/json\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            tls.getOutputStream().flush();
            InputStream in = tls.getInputStream();
            ByteArrayOutputStream headers = new ByteArrayOutputStream();
            int current;
            while ((current = in.read()) != -1) {
                if (System.nanoTime() > deadline) throw new IOException("Discovery timeout");
                headers.write(current);
                byte[] h = headers.toByteArray();
                if (h.length > 16384) throw new IOException("Oversized metadata headers");
                if (h.length >= 4 && h[h.length - 4] == '\r' && h[h.length - 3] == '\n'
                        && h[h.length - 2] == '\r' && h[h.length - 1] == '\n') break;
            }
            String header = headers.toString(StandardCharsets.US_ASCII);
            if (!header.startsWith("HTTP/1.1 200 ") && !header.startsWith("HTTP/1.0 200 "))
                throw new IOException("Discovery request did not return HTTP 200");
            String lower = header.toLowerCase(Locale.ROOT);
            if (lower.contains("\ntransfer-encoding:") && !lower.contains("\ntransfer-encoding: chunked"))
                throw new IOException("Unsupported metadata transfer encoding");
            byte[] body = lower.contains("\ntransfer-encoding: chunked") ? chunks(in, deadline) : bounded(in, deadline);
            if (body.length > 65536) throw new IOException("Oversized discovery metadata");
            validateMetadata(body, issuer);
            }
        }
    }

    private static byte[] bounded(InputStream in, long deadline) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        while ((count = in.read(buffer)) != -1) {
            if (System.nanoTime() > deadline || out.size() + count > 65536)
                throw new IOException("Discovery response exceeded limit");
            out.write(buffer, 0, count);
        }
        return out.toByteArray();
    }

    private static byte[] chunks(InputStream in, long deadline) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            if (System.nanoTime() > deadline) throw new IOException("Discovery timeout");
            String line = line(in, deadline);
            int semi = line.indexOf(';');
            String sizeText = semi < 0 ? line : line.substring(0, semi);
            if (!sizeText.matches("[0-9A-Fa-f]{1,6}")) throw new IOException("Invalid metadata chunk");
            int size = Integer.parseInt(sizeText, 16);
            if (size == 0) return out.toByteArray();
            if (out.size() + size > 65536) throw new IOException("Oversized discovery metadata");
            byte[] bytes = new byte[size];
            int offset = 0;
            while (offset < size) {
                if (System.nanoTime() > deadline) throw new IOException("Discovery timeout");
                int count = in.read(bytes, offset, size - offset);
                if (count < 0) throw new IOException("Truncated discovery metadata");
                offset += count;
            }
            if (in.read() != '\r' || in.read() != '\n') throw new IOException("Invalid metadata chunk");
            out.write(bytes);
        }
    }

    private static String line(InputStream in, long deadline) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) >= 0) {
            if (System.nanoTime() > deadline) throw new IOException("Discovery timeout");
            if (out.size() > 256) throw new IOException("Invalid chunk header");
            if (b == '\r') {
                if (in.read() != '\n') throw new IOException("Invalid chunk header");
                return out.toString(StandardCharsets.US_ASCII);
            }
            out.write(b);
        }
        throw new IOException("Truncated discovery metadata");
    }

    static void checkDepth(byte[] bytes) throws IOException {
        int depth = 0;
        boolean quoted = false, escaped = false;
        for (byte value : bytes) {
            char c = (char) (value & 0xff);
            if (quoted) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '"') quoted = false;
            } else if (c == '"') quoted = true;
            else if (c == '{' || c == '[') {
                if (++depth > 32) throw new IOException("Discovery metadata nesting limit");
            } else if (c == '}' || c == ']') depth--;
            if (depth < 0) throw new IOException("Invalid discovery metadata");
        }
        if (depth != 0 || quoted) throw new IOException("Invalid discovery metadata");
    }

    static void validateMetadata(byte[] body, String issuer) throws IOException {
        checkDepth(body);
        try {
            var metadata = JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
            if (!issuer.equals(metadata.get("issuer").getAsString()))
                throw new IOException("Discovery issuer does not match configured issuer");
            for (String endpoint : List.of("authorization_endpoint", "token_endpoint")) {
                URI value = URI.create(metadata.get(endpoint).getAsString());
                if (!"https".equals(value.getScheme()) || value.getHost() == null
                        || value.getRawUserInfo() != null || value.getRawFragment() != null)
                    throw new IOException("Invalid OIDC endpoint metadata");
            }
        } catch (RuntimeException invalid) { throw new IOException("Invalid OIDC discovery metadata"); }
    }
}
