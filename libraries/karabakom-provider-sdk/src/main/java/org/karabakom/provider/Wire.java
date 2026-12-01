// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import com.google.gson.*;
import java.io.IOException;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.time.Duration;
import javax.net.ssl.SSLParameters;

/** Shared HTTPS and strict JSON rules for both trusted endpoints. No credential-bearing
 * redirects or URI resolution from response fields. Each owner closes its own transport. */
final class Wire implements AutoCloseable {
    private final Duration connectTimeout;
    private HttpClient client;
    private boolean closed;

    Wire(Duration connectTimeout) { this.connectTimeout = connectTimeout; }

    private synchronized HttpClient client() {
        if (closed) throw new IllegalStateException("Transport closed");
        if (client == null) {
            var tls = new SSLParameters();
            tls.setEndpointIdentificationAlgorithm("HTTPS");
            client = HttpClient.newBuilder().sslParameters(tls).connectTimeout(connectTimeout)
                    .followRedirects(HttpClient.Redirect.NEVER).build();
        }
        return client;
    }
    HttpResponse<byte[]> send(HttpRequest request) throws IOException, InterruptedException {
        return client().send(request, HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 65536));
    }

    public synchronized void close() {
        closed = true;
        if (client != null) client.close();
    }
    static JsonObject json(HttpResponse<byte[]> response) throws ProviderException {
        try {
            if (!response.headers().firstValue("Content-Type").orElse("").split(";")[0].strip().equalsIgnoreCase("application/json"))
                throw new IllegalArgumentException();
            String body = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(response.body())).toString();
            return JSON.fromJson(body, JsonObject.class);
        } catch (RuntimeException | CharacterCodingException invalid) {
            throw new ProviderException(response.statusCode(), "INVALID_RESPONSE");
        }
    }
    static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    static String string(JsonObject json, String key) {
        var value = json.getAsJsonPrimitive(key);
        if (!value.isString()) throw new IllegalArgumentException();
        return value.getAsString();
    }
    static String bearer(String token) throws ProviderException {
        if (token == null || token.length() > 8192 || !token.matches("[A-Za-z0-9._~+/-]+=*"))
            throw new ProviderException(0, "INVALID_ACCESS_TOKEN");
        return token;
    }
    static Duration remaining(long deadline) throws ProviderException {
        long left = deadline - System.nanoTime();
        if (left <= 0) throw new ProviderException(0, "DEADLINE_EXCEEDED");
        return Duration.ofNanos(left);
    }
}
