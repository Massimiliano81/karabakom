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
            "RUNTIME_CAPACITY","STALE_GENERATION","INSTANCE_CONFLICT","EXPIRED_LEASE","INVALID_INSTANCE",
            "INVALID_REFERENCE","INVALID_METADATA","INVALID_GENERATION","ENDPOINT_OVERRIDE","RUNTIME_LIMIT",
            "UNPUBLISHED_ASSET","UNPUBLISHED_OFFERING","UNSUPPORTED_BINDING","UNPUBLISHED_REVISION",
            "SERVICE_SHUTDOWN","PERSISTENCE_FAILURE","INVALID_AUTHENTICATION","NOT_FOUND",
            "SOURCE_CONFLICT","STALE_REVISION","ATTEMPT_USED","NORMALIZATION_REJECTED",
            "BUSY","DNS_DENIED","DNS_FAILURE","TLS_FAILURE","TIMEOUT","UPSTREAM_STATUS",
            "CREDENTIAL_MISSING","CREDENTIAL_INVALID","ACQUISITION_FAILED","UNSUPPORTED_PROTOCOL",
            "INVALID_CATALOG","INCOMPLETE_CATALOG");
    private static final String INSTANCES = "/api/v1/runtime/instances";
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

    /** Exact published revision identifiers advertised by a provider process. */
    public record Instance(String instanceId,String composition,String asset,Set<String> offerings,Set<String> bindings) {
        /** Freeze the supported revision sets and constrain IDs used as URL path segments. */
        public Instance {
            if (instanceId == null || !instanceId.matches("[A-Za-z0-9_-]{1,128}")) throw new IllegalArgumentException("Invalid instance");
            ProviderConfiguration.checkComposition(composition);
            Objects.requireNonNull(asset);
            offerings = Set.copyOf(offerings);
            bindings = Set.copyOf(bindings);
        }
    }

    /** Snapshot-qualified runtime status. Observation does not establish health or invocation authority. */
    public record RuntimeStatus(Instance instance,String provider,Instant expires,UUID snapshot) {}

    /** Private generation receipt. The caller schedules manual renewals and owns graceful shutdown. */
    public record Lease(RuntimeStatus status,UUID generation,int heartbeatSeconds) {
        @Override public String toString() { return "Lease[" + status.instance().instanceId() + "]"; }
    }

    /** Start a runtime session using already published resources. Explicit retries of
     * an identical active instance recover the generation without advancing expiry. */
    public Lease registerInstance(Instance instance) throws IOException,InterruptedException {
        if (!config.composition().equals(instance.composition())) throw new ProviderException(0,"COMPOSITION_MISMATCH");
        var bytes = Wire.JSON.toJson(instance).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        var response = exchange(INSTANCES,null,request -> request.header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes)),false);
        return lease(response,instance,null);
    }

    /** Renew the given generation once under the configured operation deadline. */
    public Lease heartbeat(Lease previous) throws IOException,InterruptedException {
        var instance = previous.status().instance();
        var response = exchange(INSTANCES+"/"+instance.instanceId()+"/heartbeat",null,request ->
                request.header("Runtime-Lease",previous.generation().toString()).PUT(HttpRequest.BodyPublishers.noBody()),true);
        var renewed = lease(response,instance,previous.generation());
        if (!previous.status().provider().equals(renewed.status().provider()))
            throw new ProviderException(200,"INVALID_RESPONSE");
        return renewed;
    }

    /** Inspect this provider's exact instance at the server's verified publication snapshot. */
    public RuntimeStatus inspectInstance(Instance instance) throws IOException,InterruptedException {
        return runtimeStatus(Wire.json(exchange(INSTANCES+"/"+instance.instanceId(),null)),instance);
    }

    /** End this generation. If the exchange fails, the server's lease deadline still applies. */
    public void deregister(Lease lease) throws IOException,InterruptedException {
        String id = lease.status().instance().instanceId();
        var response = exchange(INSTANCES+"/"+id,null,request -> request.header("Runtime-Lease",
                lease.generation().toString()).DELETE(),true);
        try {
            var json = Wire.json(response);
            if (!id.equals(Wire.string(json,"instanceId")) || !"DEREGISTERED".equals(Wire.string(json,"state")))
                throw new IllegalArgumentException();
        } catch (RuntimeException invalid) { throw new ProviderException(200,"INVALID_RESPONSE"); }
    }

    private Lease lease(HttpResponse<byte[]> response,Instance expected,UUID previous) throws ProviderException {
        var json = Wire.json(response);
        try {
            String value = Wire.string(json,"generation");
            UUID generation = UUID.fromString(value);
            if (!generation.toString().equals(value) || generation.version()!=4) throw new IllegalArgumentException();
            Instant.parse(Wire.string(json,"registered"));
            Instant last = Instant.parse(Wire.string(json,"heartbeat"));
            var status = runtimeStatus(json,expected);
            var duration = Duration.between(last,status.expires());
            int interval = json.get("heartbeatSeconds").getAsBigDecimal().intValueExact();
            if (interval < 1 || duration.compareTo(Duration.ofSeconds(interval)) <= 0
                    || duration.compareTo(Duration.ofHours(1)) > 0 || previous != null && !previous.equals(generation))
                throw new IllegalArgumentException();
            return new Lease(status,generation,interval);
        } catch (RuntimeException invalid) { throw new ProviderException(200,"INVALID_RESPONSE"); }
    }

    private RuntimeStatus runtimeStatus(com.google.gson.JsonObject json,Instance expected) throws ProviderException {
        try {
            var instance = Wire.JSON.fromJson(json.get("instance"),Instance.class);
            String owner = Wire.string(json,"provider");
            if (!expected.equals(instance) || !config.composition().equals(instance.composition())
                    || !owner.matches("[A-Za-z0-9_-]{1,128}") || !"ACTIVE".equals(Wire.string(json,"state")))
                throw new IllegalArgumentException();
            return new RuntimeStatus(instance,owner,Instant.parse(Wire.string(json,"expires")),
                    UUID.fromString(Wire.string(json,"snapshot")));
        } catch (RuntimeException invalid) { throw new ProviderException(200,"INVALID_RESPONSE"); }
    }

    private HttpResponse<byte[]> exchange(String path, PreparedRegistration prepared) throws IOException, InterruptedException {
        return exchange(path,prepared,request -> {},true);
    }

    private HttpResponse<byte[]> exchange(String path, PreparedRegistration prepared,
            java.util.function.Consumer<HttpRequest.Builder> configure,boolean retryTransport) throws IOException, InterruptedException {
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
            configure.accept(request);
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
                if (!retryTransport || attempt >= config.attempts() || !transientFailure)
                    throw new ProviderException(status,code);
                delay = retryAfter(response, delay);
                if (delay.compareTo(Wire.remaining(deadline)) >= 0) throw new ProviderException(status,code);
            } catch (ProviderException failure) { throw failure; }
            catch (SSLException failure) { throw new ProviderException(0,"TLS_FAILURE"); }
            catch (IOException failure) {
                if (!retryTransport || attempt >= config.attempts()) throw new ProviderException(0,"TRANSPORT_FAILURE");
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
