// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/** OAuth2 client_secret_basic machine profile. Supply a fresh secret array per acquisition.
 * A single lock coalesces concurrent renewal and one token is cached in memory. Instances
 * own their HTTPS client and must be closed by the application after provider clients stop.
 * Missing expires_in permits a single use. No claims are interpreted locally. */
public final class ClientCredentials implements AccessTokenProvider, AutoCloseable {
    private final URI endpoint;
    private final String client, form;
    private final Supplier<char[]> secrets;
    private final Wire http;
    private final ReentrantLock lock = new ReentrantLock();
    private String cached;
    private long renewAt;
    private boolean closed;

    /** Configure a trusted HTTPS endpoint, explicit scopes and an external secret source. */
    public ClientCredentials(URI endpoint, String client, List<String> scopes, Supplier<char[]> secrets) {
        ProviderConfiguration.endpoint(endpoint);
        if (client == null || client.isBlank() || scopes.isEmpty()
                || scopes.stream().anyMatch(s -> !s.matches("[!#-\\[\\]-~]+")))
            throw new IllegalArgumentException("Invalid client or scope");
        this.endpoint = endpoint;
        this.client = client;
        this.secrets = Objects.requireNonNull(secrets);
        form = "grant_type=client_credentials&scope=" + encode(String.join(" ", scopes));
        http = new Wire(Duration.ofSeconds(5));
    }
    private static String encode(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    /** Fetch or reuse a credential within the caller's remaining operation deadline. */
    public String acquire(String rejected, Duration remaining) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + remaining.toNanos();
        if (!lock.tryLock(remaining.toNanos(), TimeUnit.NANOSECONDS)) throw new ProviderException(0,"TOKEN_TIMEOUT");
        try {
            if (closed) throw new IllegalStateException("Credential source closed");
            long start = System.nanoTime();
            if (cached != null && !cached.equals(rejected) && renewAt - start > 0) return cached;
            cached = null;
            char[] secret;
            try { secret = secrets.get(); }
            catch (RuntimeException failure) { throw new ProviderException(0,"SECRET_UNAVAILABLE"); }
            if (secret == null || secret.length == 0) throw new ProviderException(0,"SECRET_UNAVAILABLE");
            String basic;
            try {
                basic = Base64.getEncoder().encodeToString((encode(client) + ":" + encode(new String(secret)))
                        .getBytes(StandardCharsets.US_ASCII));
            } finally { Arrays.fill(secret, '\0'); }
            var request = HttpRequest.newBuilder(endpoint).timeout(Wire.remaining(deadline))
                    .header("Authorization","Basic " + basic).header("Content-Type","application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            HttpResponse<byte[]> response;
            try { response = http.send(request); }
            catch (IOException failure) { throw new ProviderException(0,"TOKEN_TRANSPORT_FAILURE"); }
            if (response.statusCode() != 200) throw new ProviderException(response.statusCode(),"TOKEN_REQUEST_DENIED");
            try {
                var json = Wire.json(response);
                if (!Wire.string(json,"token_type").equalsIgnoreCase("Bearer")) throw new IllegalArgumentException();
                String token = Wire.bearer(Wire.string(json,"access_token"));
                if (json.has("expires_in")) {
                    var expiry = json.getAsJsonPrimitive("expires_in");
                    if (!expiry.isNumber()) throw new IllegalArgumentException();
                    long ttl = Math.min(3600, expiry.getAsBigDecimal().longValueExact());
                    if (ttl <= 0) throw new IllegalArgumentException();
                    renewAt = start + Duration.ofMillis(ttl * 1000 - Math.min(30000,ttl * 100)).toNanos();
                    cached = token;
                }
                return token;
            } catch (RuntimeException invalid) { throw new ProviderException(200,"INVALID_TOKEN_RESPONSE"); }
        } finally { lock.unlock(); }
    }

    /** Forget the cached credential and close the token endpoint transport. */
    public void close() {
        lock.lock();
        try { closed = true; cached = null; http.close(); }
        finally { lock.unlock(); }
    }
}
