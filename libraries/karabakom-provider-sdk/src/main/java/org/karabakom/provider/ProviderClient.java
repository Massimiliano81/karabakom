// SPDX-License-Identifier: Apache-2.0
package org.karabakom.provider;

import java.io.IOException;
import java.net.http.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.net.ssl.SSLException;

/** Synchronous provider client for one trusted installation. Concurrent operations share
 * only the HTTP connection pool and caller-supplied token source. Close after callers
 * finish. Bootstrap and individual reads/submits are explicit, with no scheduled work.
 * External token and secret sources must honor their time budgets. */
public final class ProviderClient implements AutoCloseable {
    private static final String COLLECTION = "/api/v1/registrations";
    private static final Set<String> CODES = Set.of("RESOURCE_DENIED","UNKNOWN_OWNERSHIP","INSUFFICIENT_PERMISSION",
            "UNSUPPORTED_MEDIA_TYPE","BODY_TOO_LARGE","EXCESSIVE_COMPLEXITY","COMPOSITION_MISMATCH","STALE_SNAPSHOT",
            "IDEMPOTENCY_CONFLICT","IMMUTABLE_REVISION_CONFLICT","RATE_LIMITED","INBOX_CAPACITY","METHOD_NOT_ALLOWED",
            "UNSUPPORTED_VERSION","MALFORMED_REQUEST","MALFORMED_RDF","PROHIBITED_ASSERTION","SEMANTIC_ADMISSION_FAILED",
            "SERVICE_SHUTDOWN","PERSISTENCE_FAILURE","INVALID_AUTHENTICATION","NOT_FOUND");
    private final ProviderConfiguration config;
    private final AccessTokenProvider tokens;
    private final Wire http;
    private volatile boolean closed;

    /** Configure the client. The first exchange opens the pool. The caller owns its token source. */
    public ProviderClient(ProviderConfiguration config, AccessTokenProvider tokens) {
        this.config = Objects.requireNonNull(config);
        this.tokens = Objects.requireNonNull(tokens);
        http = new Wire(config.connectTimeout());
    }

    /** Retrieve and verify contract, media type and exact configured composition. */
    public RegistrationContext context() throws IOException, InterruptedException {
        var response = exchange("/api/v1/registration-context", null);
        try {
            var context = Wire.JSON.fromJson(Wire.json(response),RegistrationContext.class);
            if (!PreparedRegistration.VERSION.equals(context.contractVersion())
                    || !PreparedRegistration.MEDIA.equals(context.mediaType())
                    || !config.composition().equals(context.composition()))
                throw new ProviderException(200,"INCOMPATIBLE_CONTEXT");
            return context;
        } catch (RuntimeException invalid) { throw new ProviderException(200,"INVALID_RESPONSE"); }
    }

    /** Verify context first when the application explicitly requests this additional permission. */
    public RegistrationReceipt bootstrap(PreparedRegistration prepared, boolean inspectContext)
            throws IOException, InterruptedException {
        if (inspectContext) {
            var context = context();
            if (prepared.byteCount() > context.maxBytes() || prepared.quadCount() > context.maxQuads())
                throw new IllegalArgumentException("Description exceeds context limits");
        }
        return submit(prepared);
    }

    /** Submit or replay exactly this envelope, returning its original durable receipt. */
    public RegistrationReceipt submit(PreparedRegistration prepared) throws IOException, InterruptedException {
        if (!config.composition().equals(prepared.composition())) throw new ProviderException(0,"COMPOSITION_MISMATCH");
        var receipt = receipt(exchange(COLLECTION,prepared));
        if (!receipt.digest().equals(prepared.digest()) || receipt.status() != RegistrationReceipt.Status.ADMITTED)
            throw new ProviderException(0,"RECEIPT_MISMATCH");
        return receipt;
    }

    /** Read this provider's current registration workflow status by trusted local path. */
    public RegistrationReceipt status(UUID id) throws IOException, InterruptedException {
        var result = receipt(exchange(COLLECTION + "/" + Objects.requireNonNull(id), null));
        if (!result.registrationId().equals(id)) throw new ProviderException(0,"RECEIPT_MISMATCH");
        return result;
    }

    private RegistrationReceipt receipt(HttpResponse<byte[]> response) throws ProviderException {
        try {
            var body = Wire.json(response);
            var id = UUID.fromString(Wire.string(body,"registrationId"));
            var result = new RegistrationReceipt(id, RegistrationReceipt.Status.valueOf(Wire.string(body,"status")),
                    Wire.string(body,"provider"), Wire.string(body,"composition"), Wire.string(body,"digest"),
                    Instant.parse(Wire.string(body,"received")), Wire.string(body,"location"));
            String path = COLLECTION + "/" + id;
            if (!path.equals(result.location()) || !response.headers().allValues("Location").stream().allMatch(path::equals)
                    || !config.composition().equals(result.composition()) || result.provider().isBlank()
                    || !result.digest().matches("[0-9a-f]{64}")) throw new IllegalArgumentException();
            return result;
        } catch (RuntimeException invalid) { throw new ProviderException(response.statusCode(),"INVALID_RESPONSE"); }
    }

    private HttpResponse<byte[]> exchange(String path, PreparedRegistration prepared) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + config.operationTimeout().toNanos();
        boolean renewed = false;
        String rejected = null;
        for (int attempt = 1; ; attempt++) {
            if (closed) throw new IllegalStateException("Provider client closed");
            String token;
            try { token = Wire.bearer(tokens.acquire(rejected,Wire.remaining(deadline))); }
            catch (ProviderException safe) { throw safe; }
            catch (IOException | RuntimeException failure) { throw new ProviderException(0,"TOKEN_UNAVAILABLE"); }
            rejected = null;
            var remaining = Wire.remaining(deadline);
            var request = HttpRequest.newBuilder(config.origin().resolve(path))
                    .timeout(remaining.compareTo(config.requestTimeout()) < 0 ? remaining : config.requestTimeout())
                    .header("Authorization","Bearer " + token).header("Accept","application/json");
            if (prepared != null) request.header("Registration-Version",PreparedRegistration.VERSION)
                    .header("Ontology-Composition",prepared.composition()).header("Idempotency-Key",prepared.key())
                    .header("Content-Type",PreparedRegistration.MEDIA).POST(HttpRequest.BodyPublishers.ofByteArray(prepared.payload()));
            Duration delay = Duration.ofMillis(100L << (attempt - 1));
            try {
                var response = http.send(request.build());
                int status = response.statusCode();
                if (status == 200 || prepared != null && status == 202) return response;
                String code = "HTTP_FAILURE";
                try {
                    String candidate = Wire.string(Wire.json(response),"code");
                    if (CODES.contains(candidate)) code = candidate;
                } catch (ProviderException | RuntimeException ignored) { /* Proxies can return non-JSON errors. */ }
                if (attempt < config.attempts() && status == 401 && !renewed) {
                    rejected = token;
                    renewed = true;
                    continue;
                }
                boolean transientFailure = Set.of(429,502,503,504).contains(status)
                        || status == 409 && code.equals("STALE_SNAPSHOT");
                if (attempt >= config.attempts() || !transientFailure)
                    throw new ProviderException(status,code);
                delay = retryAfter(response, delay);
                if (delay.compareTo(Wire.remaining(deadline)) >= 0) throw new ProviderException(status,code);
            } catch (ProviderException failure) { throw failure; }
            catch (SSLException failure) { throw new ProviderException(0,"TLS_FAILURE"); }
            catch (IOException failure) {
                if (attempt >= config.attempts()) throw new ProviderException(0,"TRANSPORT_FAILURE");
            }
            if (delay.compareTo(Wire.remaining(deadline)) >= 0) throw new ProviderException(0,"DEADLINE_EXCEEDED");
            Thread.sleep(delay);
        }
    }

    private static Duration retryAfter(HttpResponse<?> response, Duration fallback) {
        String value = response.headers().firstValue("Retry-After").orElse("");
        try {
            Duration delay = value.matches("[0-9]+") ? Duration.ofSeconds(Long.parseLong(value))
                    : Duration.between(Instant.now(), ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
            return delay.compareTo(fallback) > 0 ? delay : fallback;
        } catch (NumberFormatException enormousDelay) { return Duration.ofSeconds(Long.MAX_VALUE); }
        catch (DateTimeException invalidDate) { return fallback; }
    }

    /** Release owned HTTP resources and reject subsequent operations. */
    public void close() { closed = true; http.close(); }
}
