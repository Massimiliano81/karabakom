// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.Gson;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;
import java.util.*;
import java.util.concurrent.*;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.integration.ContractSource;
import org.slf4j.LoggerFactory;

/** Dedicated registration listener with direct TLS or explicitly local HTTP.
 * The main entry point configures Temurin HTTP server limits before its first listener.
 * No forwarded headers participate in security decisions. A fixed worker pool and a
 * smaller intake semaphore bound simultaneous parsing, SHACL work and database writers. */
public final class RegistrationHttp {
    private static final String RECEIPT_ID = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    private static final String COLLECTION = "/api/v1/registrations";
    private static final Gson JSON = new Gson();
    private final RegistrationService service;
    private final AdministrativeHttp administrator;
    private boolean closing;
    private int activeRequests;
    private final Semaphore admission = new Semaphore(2);
    private long window = System.nanoTime();
    private int requests;
    private int discoveryRequests;
    private final Semaphore discoveryAdmission;

    private final RegistrationService.Management management;
    private final boolean managementExposed;
    private final RegistrationService.RuntimeRoutes runtime;
    private final ProviderHttp providers;
    private final Semaphore runtimeAdmission = new Semaphore(2);
    RegistrationHttp(RegistrationService service, RegistrationService.Management management, RegistrationService.RuntimeRoutes runtime) {
        this(service, management, runtime, true);
    }

    RegistrationHttp(RegistrationService service, RegistrationService.Management management,
            RegistrationService.RuntimeRoutes runtime, boolean managementExposed) {
        this(service, management, runtime, managementExposed, null);
    }

    RegistrationHttp(RegistrationService service, RegistrationService.Management management,
            RegistrationService.RuntimeRoutes runtime, boolean managementExposed, AdministrativeHttp administrator) {
        this(service,management,runtime,managementExposed,administrator,null);
    }

    RegistrationHttp(RegistrationService service, RegistrationService.Management management,
            RegistrationService.RuntimeRoutes runtime, boolean managementExposed, AdministrativeHttp administrator,
            ProviderHttp providers) {
        this.administrator = administrator;
        this.providers = providers;
        discoveryAdmission = new Semaphore(runtime instanceof RegistrationService.DiscoveryRoutes discovery ? discovery.concurrency() : 0);
        this.runtime = runtime;
        this.service = service;
        this.management = management;
        this.managementExposed = management != null && managementExposed;
    }

    /** Start in a dedicated JVM. Supply the installation, port and explicit deployment mode. */
    public static void main(String[] args) throws IOException {
        ServerApplication.start(args, ServerApplication.Profile.REGISTRATION);
    }

    /** Start the shared listener with optional management routes restricted to direct TLS. */
    public static void start(String[] args, RegistrationService.ManagementFactory factory) throws IOException {
        start(args,factory,null);
    }

    /** Compose optional governed runtime operations inside the existing TLS service. */
    public static void start(String[] args, RegistrationService.ManagementFactory factory,
            RegistrationService.RuntimeFactory runtimeFactory) throws IOException {
        start(args, factory, runtimeFactory, null);
    }

    /** Starts a secondary HTTPS listener after shared routes are ready. The returned
     * shutdown action releases only that listener. Startup failures abort the whole service. */
    @FunctionalInterface
    public interface Companion {
        /** Receives the installation TLS identity and verifier shared with the primary connector. */
        Runnable start(SSLContext tls, ResourceServer verifier) throws IOException;
    }

    /** Executes discovery through the live route with shared rate, concurrency and size limits.
     * Callers supply a verifier-bound principal and an opaque server-generated correlation ID.
     * The returned JSON contains only the authorized REST representation. */
    @FunctionalInterface
    public interface DiscoverySearch {
        /** Run one bounded request under the authenticated caller's exact jurisdiction. */
        String search(ResourceServer.Principal principal, byte[] arguments, UUID correlation);
        /** Inspect a concept or a published revision. */
        default String explore(String operation, ResourceServer.Principal principal, byte[] arguments, UUID correlation) {
            throw new UnsupportedOperationException();
        }
    }

    /** Starts a companion that requires the primary listener's discovery workload budget. */
    @FunctionalInterface
    public interface DiscoveryCompanion {
        /** Bind the protocol adapter to the active TLS identity, verifier and admitted search. */
        Runnable start(SSLContext tls, ResourceServer verifier, DiscoverySearch search)
                throws IOException;
    }

    /** Start the combined service and stop the optional companion before releasing shared state. */
    public static void start(String[] args, RegistrationService.ManagementFactory factory,
            RegistrationService.RuntimeFactory runtimeFactory, Companion companion) throws IOException {
        startDiscovery(args, factory, runtimeFactory, companion == null ? null
                : (identity, verifier, search) -> companion.start(identity, verifier));
    }

    /** Start the installation with an optional discovery-aware companion. Both transports
     * enter the same workload controls and application routes for consumer searches. */
    public static void startDiscovery(String[] args, RegistrationService.ManagementFactory factory,
            RegistrationService.RuntimeFactory runtimeFactory, DiscoveryCompanion companion) throws IOException {
        ServerApplication.startLegacy(args, factory, runtimeFactory, companion);
    }

    synchronized void beginShutdown() { closing = true; notifyAll(); }

    private synchronized boolean enterRequest() {
        if (closing) return false;
        activeRequests++;
        return true;
    }

    private synchronized void leaveRequest() { activeRequests--; notifyAll(); }

    void awaitRequests() {
        boolean interrupted = false;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
        synchronized (this) {
            while (activeRequests != 0) {
                try {
                    long remaining = deadline - System.nanoTime();
                    if (remaining > 0) TimeUnit.NANOSECONDS.timedWait(this, remaining);
                    else {
                        LoggerFactory.getLogger(RegistrationHttp.class).error("Registration request drain exceeded 120 seconds; waiting for protected completion");
                        wait();
                    }
                } catch (InterruptedException ignored) { interrupted = true; }
            }
        }
        if (interrupted) LoggerFactory.getLogger(RegistrationHttp.class).warn("Shutdown hook interruption deferred until request drain completes");
    }

    static void drain(ThreadPoolExecutor workers) {
        workers.shutdown();
        boolean interrupted = false;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
        try {
            while (true) {
                try {
                    if (workers.awaitTermination(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) return;
                    LoggerFactory.getLogger(RegistrationHttp.class).error("Registration worker drain exceeded 120 seconds; waiting for protected completion");
                    workers.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
                    return;
                } catch (InterruptedException ignored) { interrupted = true; }
            }
        } finally {
            if (interrupted) LoggerFactory.getLogger(RegistrationHttp.class).warn("Shutdown interruption deferred until worker drain completes");
        }
    }

    static SSLContext tlsContext() throws IOException {
        var file = System.getenv("KARABAKOM_TLS_KEYSTORE");
        var secret = System.getenv("KARABAKOM_TLS_PASSWORD_FILE");
        if (file == null || secret == null) throw new IOException("Missing TLS key configuration");
        char[] password = Files.readString(Path.of(secret)).replaceFirst("[\\r\\n]+$", "").toCharArray();
        try (var input = Files.newInputStream(Path.of(file))) {
            var store = KeyStore.getInstance("PKCS12");
            store.load(input,password);
            var aliases = Collections.list(store.aliases()).stream().filter(alias -> {
                try { return store.isKeyEntry(alias); }
                catch (KeyStoreException invalid) { throw new IllegalStateException(invalid); }
            }).toList();
            if (aliases.size()!=1 || !(store.getKey(aliases.getFirst(),password) instanceof PrivateKey) ||
                    !(store.getCertificate(aliases.getFirst()) instanceof X509Certificate leaf))
                throw new IOException("Expected one TLS server identity");
            leaf.checkValidity();
            var names = leaf.getSubjectAlternativeNames();
            if (names==null || names.stream().noneMatch(entry -> Set.of(2,7).contains(entry.getFirst()))) throw new IOException("Missing certificate subject alternative name");
            var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keys.init(store,password);
            var context = SSLContext.getInstance("TLS");
            context.init(keys.getKeyManagers(),null,null);
            return context;
        } catch (GeneralSecurityException invalid) { throw new IOException("Invalid TLS server identity"); }
        finally { Arrays.fill(password,'\0'); }
    }

    private synchronized boolean allow(boolean operational,boolean discovery,String method) {
        long now = System.nanoTime();
        boolean newWindow = now - window >= TimeUnit.MINUTES.toNanos(1);
        if (newWindow) {
            window = now;
            requests = 0;
            discoveryRequests = 0;
        }
        if (runtime != null && !runtime.admit(operational ? method : null,newWindow)) return false;
        if (discovery && ++discoveryRequests > 10) return false;
        if (requests >= 120) return false;
        requests++;
        return true;
    }

    private Object withdraw(HttpExchange exchange, ResourceServer.Principal principal, UUID id, UUID correlation) {
        String members = header(exchange,"Withdrawal-Members");
        String base = header(exchange,"Withdrawal-Base");
        String reason = header(exchange,"Withdrawal-Reason");
        String offering = header(exchange,"Withdrawal-Offering");
        if (members == null && base == null) return management.withdraw(principal,id,offering,reason,correlation);
        if (members == null || base == null || offering != null || members.length() > 8192)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var confirmed = Set.of(members.split(",",-1));
        return management.withdrawImported(principal,id,UUID.fromString(base),confirmed,reason,correlation);
    }

    static String header(HttpExchange exchange, String name) {
        var values = exchange.getRequestHeaders().get(name);
        if (values == null) return null;
        if (values.size() != 1) throw new IllegalArgumentException("MALFORMED_REQUEST");
        return values.getFirst();
    }

    private static UUID uuid(String text) {
        if (text == null) return null;
        if (!text.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        return UUID.fromString(text);
    }

    private static Map<String,String> reviewFields(byte[] body) {
        try (var reader = new com.google.gson.stream.JsonReader(new java.io.InputStreamReader(
                new java.io.ByteArrayInputStream(body),java.nio.charset.StandardCharsets.UTF_8.newDecoder()))) {
            reader.setStrictness(com.google.gson.Strictness.STRICT);
            var fields = new TreeMap<String,String>();
            reader.beginObject();
            while (reader.hasNext()) {
                var name = reader.nextName();
                if (reader.peek() != com.google.gson.stream.JsonToken.STRING || fields.put(name,reader.nextString()) != null)
                    throw new IllegalArgumentException();
            }
            reader.endObject();
            if (reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT) throw new IllegalArgumentException();
            return fields;
        } catch (IOException | RuntimeException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
    }

    String companionSearch(String operation, ResourceServer.Principal caller, byte[] arguments,
            UUID correlation) {
        if (!allow(false, true, "POST")) throw new IllegalArgumentException("RATE_LIMITED");
        try {
            return JSON.toJson(boundedSearch(operation, caller, new ByteArrayInputStream(arguments), correlation));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private Object boundedSearch(String operation, ResourceServer.Principal principal, InputStream input,
            UUID correlation) throws IOException {
        if (!(runtime instanceof RegistrationService.DiscoveryRoutes routes))
            throw new IllegalStateException("DISCOVERY_DISABLED");
        if (!discoveryAdmission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
        try {
            int limit = routes.discoveryBytes();
            byte[] body = input.readNBytes(limit + 1);
            if (body.length > limit) throw new IllegalArgumentException("BODY_TOO_LARGE");
            return operation == null ? routes.search(principal, body, correlation) : routes.explore(operation, principal, body, correlation);
        } finally {
            discoveryAdmission.release();
        }
    }

    void handle(HttpExchange exchange) throws IOException {
        UUID correlation = UUID.randomUUID();
        try (exchange) {
            boolean accepted = enterRequest();
            try {
                if (!accepted) throw new IllegalStateException("SERVICE_SHUTDOWN");
                String path = exchange.getRequestURI().getRawPath();
                String method = exchange.getRequestMethod();
                boolean providerRoute = providers != null && managementExposed && path.startsWith(ProviderHttp.COLLECTION);
                boolean approvals = managementExposed && path.matches("/api/v1/registry/registrations/(pending|triage)");
                var providerBudget = providerRoute || approvals ? new org.karabakom.persistence.ProviderReadBudget() : null;
                boolean operational = runtime != null && path.startsWith("/api/v1/runtime/");
                String exploration = switch (path) {
                    case "/api/v1/discovery/statistics" -> "statistics";
                    case "/api/v1/discovery/choices" -> "choices";
                    case "/api/v1/discovery/concepts" -> "concepts";
                    case "/api/v1/discovery/describe" -> "describe";
                    default -> null;
                };
                boolean discovery = runtime instanceof RegistrationService.DiscoveryRoutes
                        && (path.equals("/api/v1/discovery/search") || "choices".equals(exploration)
                                || administrator != null && exploration != null);
                if (!allow(operational,discovery,method)) throw new IllegalArgumentException("RATE_LIMITED");
                var auth = header(exchange, "Authorization");
                String cookie = header(exchange, "Cookie");
                boolean administratorCredential = administrator != null
                        && (cookie != null && cookie.contains("__Host-karabakom-admin=")
                        || auth != null && auth.startsWith("Bearer ")
                        && auth.substring(7).matches("[A-Za-z0-9_-]{43}"));
                var principal = administratorCredential && (path.startsWith("/api/v1/registry/")
                        || path.startsWith("/api/v1/discovery/"))
                        ? service.verifier().authenticateAdministrator(administrator.applicationSession(exchange,
                                !("POST".equals(method) && path.equals("/api/v1/registry/providers/lease-status"))), correlation)
                        : service.authenticate(auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null,
                                correlation, !(operational && "PUT".equals(method)));
                if (exchange.getRequestURI().getRawQuery() != null || path.contains("%"))
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
                if (approvals) {
                    method(exchange, method, "POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        boolean triage = path.endsWith("/triage");
                        var fields = ProviderHttp.body(exchange, triage
                                ? Set.of("pageSize","query","origin","after","head","registration","qualificationRevision",
                                        "section","offset","from","until","category","severity","group")
                                : Set.of("pageSize","query","origin","after","head",
                                "registration","qualificationRevision","associationDigest","section","offset","from","until","inspection","matchSource"), providerBudget);
                        if (triage) {
                            fields = new java.util.HashMap<>(fields);
                            fields.put("queue","triage");
                        }
                        var result = management.approvals(principal, fields, correlation, providerBudget);
                        replyBytes(exchange,200,ProviderHttp.encodeResponse(result,providerBudget),correlation,triage ? "TRIAGE" : "APPROVALS",null);
                    } finally { admission.release(); }
                } else if (path.matches(COLLECTION + "/[0-9a-f-]{36}/intent")) {
                    method(exchange, method, "POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var fields = ProviderHttp.body(exchange, Set.of("effect","predecessorRegistration",
                                "predecessorPublication","correctionOf"), new org.karabakom.persistence.ProviderReadBudget());
                        var id = uuid(path.split("/")[4]);
                        if (!fields.containsKey("effect")) throw new IllegalArgumentException("MALFORMED_REQUEST");
                        service.declare(principal,id,fields.get("effect"),
                                uuid(fields.get("predecessorRegistration")),uuid(fields.get("predecessorPublication")),
                                uuid(fields.get("correctionOf")),correlation);
                        reply(exchange,200,fields,correlation,"PUBLICATION_INTENT",id);
                    } finally { admission.release(); }
                } else if (providerRoute) {
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var response = providers.execute(exchange,principal,path,correlation,providerBudget);
                        replyBytes(exchange,200,response,correlation,"REGISTRY_PROVIDERS",null);
                    } finally { admission.release(); }
                } else if (discovery) {
                    if (exploration != null && !"choices".equals(exploration) && !principal.administrator()) throw new NoSuchElementException();
                    method(exchange,method,"POST");
                    if (!"application/json".equalsIgnoreCase(header(exchange,"Content-Type")) || header(exchange,"Content-Encoding") != null)
                        throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    var response = boundedSearch(exploration, principal, exchange.getRequestBody(), correlation);
                    reply(exchange,200,response,correlation,exploration == null ? "DISCOVERY_SEARCH"
                            : exploration.equals("statistics") ? "DISCOVERY_STATISTICS"
                            : exploration.equals("choices") ? "DISCOVERY_CHOICES"
                            : exploration.equals("concepts") ? "DISCOVERY_CONCEPTS" : "DISCOVERY_DESCRIBE",null);
                } else if (operational) {
                    if (!runtimeAdmission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        boolean registration = method.equals("POST");
                        if (registration && !"application/json".equalsIgnoreCase(header(exchange,"Content-Type"))
                                || header(exchange,"Content-Encoding") != null) throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                        int limit = registration ? runtime.requestBytes() : 0;
                        byte[] bytes = exchange.getRequestBody().readNBytes(limit+1);
                        if (bytes.length > limit) throw new IllegalArgumentException("BODY_TOO_LARGE");
                        var response = runtime.execute(principal,method,path,header(exchange,"Runtime-Lease"),bytes,correlation);
                        reply(exchange,200,response,correlation,"RUNTIME_"+method,null);
                    } finally { runtimeAdmission.release(); }
                } else if (managementExposed && path.matches("/api/v1/registry/(mapping-reviews/(inspect|issue|publish)|authority-attestations/(inspect|issue|publish|invalidate))")) {
                    method(exchange,method,"POST");
                    if (!"application/json".equalsIgnoreCase(header(exchange,"Content-Type")) || header(exchange,"Content-Encoding") != null)
                        throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        byte[] body = exchange.getRequestBody().readNBytes(8193);
                        if (body.length > 8192) throw new IllegalArgumentException("BODY_TOO_LARGE");
                        var fields = reviewFields(body);
                        String action=path.substring(path.lastIndexOf('/')+1);
                        boolean authority=path.startsWith("/api/v1/registry/authority-attestations/");
                        var result=authority ? management.authority(principal,action,fields,correlation)
                                : management.review(principal,action,fields,correlation);
                        reply(exchange,200,result,correlation,authority ? "AUTHORITY_ATTESTATION" : "MAPPING_REVIEW",null);
                    } finally { admission.release(); }
                } else if (managementExposed && path.equals("/api/v1/registry/registrations")) {
                    method(exchange, method, "GET");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var result = management.execute(principal, Operation.READ, null, header(exchange,"After-Registration"), correlation);
                        reply(exchange, 200, result, correlation, "REGISTRY_LIST", null);
                    } finally { admission.release(); }
                } else if (managementExposed && path.equals("/api/v1/registry/catalog")) {
                    method(exchange,method,"POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var fields = ProviderHttp.body(exchange,Set.of("action","query","source","offset","head","scope",
                                "concept","collection","name","meaning","synonyms","preview","context","difference"),
                                new org.karabakom.persistence.ProviderReadBudget());
                        reply(exchange,200,management.editCatalog(principal,fields,correlation),correlation,"CATALOG",null);
                    } catch (IllegalArgumentException invalid) {
                        throw new IllegalArgumentException("MALFORMED_REQUEST");
                    } finally { admission.release(); }
                } else if (managementExposed && path.equals("/api/v1/registry/synonyms")) {
                    method(exchange,method,"POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var fields = ProviderHttp.body(exchange,Set.of("head","concept","add","remove","preview"),
                                new org.karabakom.persistence.ProviderReadBudget());
                        reply(exchange,200,management.synonyms(principal,fields,correlation),correlation,"SYNONYMS",null);
                    } finally { admission.release(); }
                } else if (managementExposed && path.matches("/api/v1/registry/registrations/" + RECEIPT_ID + "/triage")) {
                    method(exchange,method,"POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var id = UUID.fromString(path.split("/")[5]);
                        var fields = ProviderHttp.body(exchange,Set.of("action","generation","offset","offering",
                                "revision","assessment","reason","version","selector","concept","edition","query"),new org.karabakom.persistence.ProviderReadBudget());
                        reply(exchange,200,management.triage(principal,id,fields,correlation),correlation,"TRIAGE",id);
                    } finally { admission.release(); }
                } else if (path.matches(COLLECTION + "/" + RECEIPT_ID + "/remediation/" + RECEIPT_ID + "/[0-9]{1,4}/[0-9a-f]{64}")) {
                    method(exchange,method,"GET");
                    var parts = path.substring(COLLECTION.length()+1).split("/");
                    UUID id = UUID.fromString(parts[0]);
                    reply(exchange,200,service.remediation(principal,id,UUID.fromString(parts[2]),
                            Integer.parseInt(parts[3]),parts[4],correlation),correlation,"RECEIPT_READ",id);
                } else if (managementExposed && path.matches("/api/v1/registry/registrations/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/confirm")) {
                    method(exchange, method, "POST");
                    if (!"application/json".equalsIgnoreCase(header(exchange,"Content-Type"))
                            || header(exchange,"Content-Encoding") != null)
                        throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var body = exchange.getRequestBody().readNBytes(4097);
                        if (body.length > 4096) throw new IllegalArgumentException("BODY_TOO_LARGE");
                        var fields = reviewFields(body);
                        String inspection = fields.remove("inspection");
                        if (!(fields.keySet().equals(Set.of("qualificationRevision","associationDigest"))
                                || fields.keySet().equals(Set.of("qualificationRevision","associationDigest",
                                        "predecessorRegistration","predecessorPublication")))
                                || !fields.get("associationDigest").matches("[0-9a-f]{64}"))
                            throw new IllegalArgumentException("MALFORMED_REQUEST");
                        var id = UUID.fromString(path.split("/")[5]);
                        UUID qualificationRevision;
                        UUID predecessorRegistration = null;
                        UUID predecessorPublication = null;
                        try {
                            qualificationRevision = uuid(fields.get("qualificationRevision"));
                            if (fields.containsKey("predecessorRegistration")) {
                                predecessorRegistration = uuid(fields.get("predecessorRegistration"));
                                predecessorPublication = uuid(fields.get("predecessorPublication"));
                            }
                        } catch (IllegalArgumentException malformed) {
                            throw new IllegalArgumentException("MALFORMED_REQUEST");
                        }
                        var result = inspection != null
                                ? management.confirmAssisted(principal,id,qualificationRevision,
                                        fields.get("associationDigest"),predecessorRegistration,
                                        predecessorPublication,uuid(inspection),correlation)
                                : fields.containsKey("predecessorRegistration")
                                ? management.confirmReplacing(principal, id,
                                        qualificationRevision,fields.get("associationDigest"),
                                        predecessorRegistration,predecessorPublication, correlation)
                                : management.confirmNative(principal, id,
                                qualificationRevision,
                                fields.get("associationDigest"), correlation);
                        reply(exchange, 200, result, correlation, "NATIVE_CONFIRMATION", id);
                    } finally { admission.release(); }
                } else if (managementExposed && path.matches("/api/v1/registry/registrations/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(/(validate|approve|reject|publish|withdraw))?")) {
                    var parts = path.split("/");
                    var operation = parts.length == 6 ? Operation.READ : Operation.valueOf(parts[6].toUpperCase(Locale.ROOT));
                    method(exchange, method, operation == Operation.READ ? "GET" : "POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var id = UUID.fromString(parts[5]);
                        if (operation == Operation.REJECT && header(exchange,"Content-Type") != null) {
                            var fields = ProviderHttp.body(exchange, Set.of("qualificationRevision","associationDigest","reason"),
                                    new org.karabakom.persistence.ProviderReadBudget());
                            if (fields.size() != 3 || !fields.get("associationDigest").matches("[0-9a-f]{64}"))
                                throw new IllegalArgumentException("MALFORMED_REQUEST");
                            var rejected = management.rejectQualification(principal,id,uuid(fields.get("qualificationRevision")),
                                    fields.get("associationDigest"),fields.get("reason"),correlation);
                            reply(exchange,200,rejected,correlation,"ASSOCIATION_REJECTED",id);
                            return;
                        }
                        var result = operation == Operation.WITHDRAW
                                ? withdraw(exchange,principal,id,correlation)
                                : management.execute(principal, operation, id, header(exchange,"Publication-Plan"), correlation);
                        reply(exchange, 200, result, correlation, operation.name(), id);
                    } finally { admission.release(); }
                } else if (Set.of(COLLECTION + "/a2a/supplement", COLLECTION + "/mcp/supplement").contains(path)) {
                    method(exchange, method, "POST");
                    service.provider(principal, Operation.IMPORT_WRITE, correlation);
                    if (!"application/json".equalsIgnoreCase(header(exchange,"Content-Type"))
                            || header(exchange,"Content-Encoding") != null)
                        throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var raw = exchange.getRequestBody().readNBytes(131073);
                        if (raw.length > 131072) throw new IllegalArgumentException("BODY_TOO_LARGE");
                        UUID registration, attempt;
                        String skill;
                        byte[] bytes;
                        try {
                            var fields = com.google.gson.JsonParser.parseString(new String(raw, StandardCharsets.UTF_8))
                                    .getAsJsonObject();
                            if (!fields.keySet().equals(Set.of("registration", "skillId", "attempt", "documentBase64")))
                                throw new IllegalArgumentException();
                            registration = UUID.fromString(fields.get("registration").getAsString());
                            skill = fields.get("skillId").getAsString();
                            attempt = UUID.fromString(fields.get("attempt").getAsString());
                            bytes = Base64.getDecoder().decode(fields.get("documentBase64").getAsString());
                        } catch (RuntimeException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
                        String state;
                        if (path.equals(COLLECTION + "/mcp/supplement"))
                            state = service.supplementMcp(principal, registration, skill, attempt, bytes, correlation, management);
                        else {
                            service.supplementA2a(principal, registration, skill, attempt, bytes, correlation);
                            state = management.qualifyTechnical(principal, registration, correlation);
                        }
                        if ("OFFERING_RESULTS".equals(state)) state = "PRIVATE_QUALIFICATION";
                        reply(exchange, 202, Map.of("registrationId", registration.toString(), "state", state),
                                correlation, "SUPPLEMENTED", registration);
                    } finally { admission.release(); }
                } else if (Set.of(COLLECTION + "/openapi/acquire", COLLECTION + "/mcp/acquire",
                        COLLECTION + "/a2a/acquire").contains(path)) {
                    method(exchange, method, "POST");
                    service.provider(principal, Operation.CREATE, correlation);
                    if (!"application/json".equalsIgnoreCase(header(exchange,"Content-Type"))
                            || header(exchange,"Content-Encoding") != null)
                        throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var raw = exchange.getRequestBody().readNBytes(8193);
                        if (raw.length > 8192) throw new IllegalArgumentException("BODY_TOO_LARGE");
                        ContractSource source;
                        UUID attempt;
                        String revision, key;
                        try {
                            var fields = com.google.gson.JsonParser.parseString(new String(raw, StandardCharsets.UTF_8))
                                    .getAsJsonObject();
                            if (!fields.keySet().equals(Set.of("source", "attempt", "revision", "key")))
                                throw new IllegalArgumentException();
                            source = JSON.fromJson(fields.get("source"), ContractSource.class);
                            attempt = UUID.fromString(fields.get("attempt").getAsString());
                            revision = fields.get("revision").getAsString();
                            key = fields.get("key").getAsString();
                        } catch (RuntimeException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
                        if (!path.equals(COLLECTION + "/" + source.format().sourceType() + "/acquire"))
                            throw new IllegalArgumentException("SOURCE_ADAPTER_CONFLICT");
                        var result = service.acquireTechnical(principal, source, attempt, revision, key, correlation);
                        String state = management == null ? result.receipt().status()
                                : management.qualifyTechnical(principal, result.receipt().registrationId(), correlation);
                        if (Set.of("PENDING_CONFIRMATION", "EXCEPTION_TRIAGE", "OFFERING_RESULTS").contains(state))
                            state = "PRIVATE_QUALIFICATION";
                        var original = result.receipt();
                        var receipt = new RegistrationService.Receipt(original.registrationId(), state,
                                original.provider(), original.composition(), original.digest(),
                                original.received(), original.location());
                        exchange.getResponseHeaders().set("Location", receipt.location());
                        reply(exchange, result.created() ? 202 : 200, receipt, correlation,
                                result.created() ? "ADMITTED" : "REPLAYED", receipt.registrationId());
                    } finally { admission.release(); }
                } else if (Set.of(COLLECTION + "/openapi", COLLECTION + "/mcp", COLLECTION + "/a2a").contains(path)) {
                    method(exchange, method, "POST");
                    service.provider(principal, Operation.CREATE, correlation);
                    if (!"application/json".equalsIgnoreCase(header(exchange,"Content-Type"))
                            || header(exchange,"Content-Encoding") != null)
                        throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var raw = exchange.getRequestBody().readNBytes(131073);
                        if (raw.length > 131072) throw new IllegalArgumentException("BODY_TOO_LARGE");
                        ContractSource source;
                        UUID attempt;
                        String revision, key;
                        byte[] bytes;
                        try {
                            var fields = com.google.gson.JsonParser.parseString(new String(raw, StandardCharsets.UTF_8))
                                    .getAsJsonObject();
                            if (!fields.keySet().equals(Set.of("source", "attempt", "revision", "key", "documentBase64")))
                                throw new IllegalArgumentException();
                            source = JSON.fromJson(fields.get("source"), ContractSource.class);
                            attempt = UUID.fromString(fields.get("attempt").getAsString());
                            revision = fields.get("revision").getAsString();
                            key = fields.get("key").getAsString();
                            bytes = Base64.getDecoder().decode(fields.get("documentBase64").getAsString());
                        } catch (RuntimeException invalid) { throw new IllegalArgumentException("MALFORMED_REQUEST"); }
                        if (!path.equals(COLLECTION + "/" + source.format().sourceType()))
                            throw new IllegalArgumentException("SOURCE_ADAPTER_CONFLICT");
                        var result = service.submitTechnical(principal, source, attempt, revision, key, bytes, correlation);
                        String state = management == null ? result.receipt().status()
                                : management.qualifyTechnical(principal, result.receipt().registrationId(), correlation);
                        if (Set.of("PENDING_CONFIRMATION", "EXCEPTION_TRIAGE", "OFFERING_RESULTS").contains(state))
                            state = "PRIVATE_QUALIFICATION";
                        var original = result.receipt();
                        var receipt = new RegistrationService.Receipt(original.registrationId(), state,
                                original.provider(), original.composition(), original.digest(),
                                original.received(), original.location());
                        exchange.getResponseHeaders().set("Location", receipt.location());
                        reply(exchange, result.created() ? 202 : 200, receipt, correlation,
                                result.created() ? "ADMITTED" : "REPLAYED", receipt.registrationId());
                    } finally { admission.release(); }
                } else if (path.equals(COLLECTION)) {
                    method(exchange, method, "POST");
                    service.provider(principal, Operation.CREATE, correlation);
                    if (!SubmissionPolicy.MEDIA.equalsIgnoreCase(header(exchange, "Content-Type")) ||
                            header(exchange,"Content-Encoding") != null) throw new IllegalArgumentException("UNSUPPORTED_MEDIA_TYPE");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var bytes = exchange.getRequestBody().readNBytes(SubmissionPolicy.MAX_BYTES+1);
                        var result = service.submit(principal, header(exchange,"Registration-Version"),
                                header(exchange,"Ontology-Composition"), header(exchange,"Idempotency-Key"), bytes, correlation);
                        if (management != null && !result.created())
                            management.resumeNative(principal,result.receipt().registrationId(),correlation);
                        String state = management == null || !result.created() ? result.receipt().status()
                                : management.qualifyNative(principal, result.receipt().registrationId(), correlation);
                        if (Set.of("PENDING_CONFIRMATION", "EXCEPTION_TRIAGE", "OFFERING_RESULTS").contains(state))
                            state = "PRIVATE_QUALIFICATION";
                        var original = result.receipt();
                        var receipt = new RegistrationService.Receipt(original.registrationId(), state,
                                original.provider(), original.composition(), original.digest(),
                                original.received(), original.location());
                        exchange.getResponseHeaders().set("Location", receipt.location());
                        reply(exchange, result.created() ? 202 : 200, receipt, correlation,
                                result.created() ? "ADMITTED" : "REPLAYED", receipt.registrationId());
                    } finally { admission.release(); }
                } else if (path.equals("/api/v1/registration-context")) {
                    method(exchange, method, "GET");
                    reply(exchange, 200, service.context(principal, correlation), correlation, "CONTEXT_READ", null);
                } else if (path.matches(COLLECTION + "/" + RECEIPT_ID + "/offerings(/" + RECEIPT_ID + "/[1-9][0-9]{0,3})?")) {
                    method(exchange, method, "GET");
                    var parts = path.substring(COLLECTION.length() + 1).split("/");
                    UUID id = UUID.fromString(parts[0]);
                    UUID generation = parts.length == 4 ? UUID.fromString(parts[2]) : null;
                    int offset = parts.length == 4 ? Integer.parseInt(parts[3]) : 0;
                    reply(exchange, 200, service.offerings(principal, id, generation, offset, correlation),
                            correlation, "RECEIPT_READ", id);
                } else if (path.matches(COLLECTION + "/" + RECEIPT_ID)) {
                    method(exchange, method, "GET");
                    UUID id = UUID.fromString(path.substring(COLLECTION.length()+1));
                    var receipt = service.status(principal,id,correlation).orElseThrow(() -> new NoSuchElementException());
                    reply(exchange, 200, receipt, correlation, "RECEIPT_READ", id);
                } else throw new NoSuchElementException();
            } catch (RuntimeException failure) {
                String code = Objects.toString(failure.getMessage(), "");
                int status = switch (code) {
                    case "Authentication denied" -> 401;
                    case "APPROVAL_DENIED","IMPORT_REQUIRED","RESOURCE_DENIED","UNKNOWN_OWNERSHIP","INSUFFICIENT_PERMISSION","HUMAN_CONFIRMATION_REQUIRED" -> 403;
                    case "MAPPING_POLICY_BINDING_MISSING","MAPPING_POLICY_BINDING_AMBIGUOUS" -> {
                        code = "RESOURCE_DENIED";
                        yield 403;
                    }
                    case "RESOURCE_NOT_AVAILABLE" -> 404;
                    case "UNSUPPORTED_MEDIA_TYPE" -> 415;
                    case "DISCOVERY_LIMIT","BODY_TOO_LARGE","EXCESSIVE_COMPLEXITY","DOCUMENT_LIMIT","HEADER_LIMIT","PROVIDER_READ_LIMIT" -> 413;
                    case "OVERRIDE_CONFLICT","REFRESH_REQUIRED","PROVIDER_REVISION_CHANGED","PROVIDER_RUNTIME_CHANGED" -> 409;
                    case "INVALID_FILTER" -> 422;
                    case "PERSISTENCE_DEADLINE_CANCELLED","PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN" -> {
                        if (exchange.getRequestURI().getRawPath().matches("/api/v1/registry/registrations/(pending|triage)")
                                || providers != null && exchange.getRequestURI().getRawPath().startsWith(ProviderHttp.COLLECTION)) {
                            code = "PROVIDER_READ_TIMEOUT";
                            yield 504;
                        }
                        yield 503;
                    }
                    case "PERSISTENCE_ADMISSION_TIMEOUT" -> {
                        if (exchange.getRequestURI().getRawPath().matches("/api/v1/registry/registrations/(pending|triage)")
                                || providers != null && exchange.getRequestURI().getRawPath().startsWith(ProviderHttp.COLLECTION)) {
                            code = "PROVIDER_READ_TIMEOUT";
                            yield 504;
                        }
                        yield 503;
                    }
                    case "JOURNAL_EFFECT_BACKFILL_PENDING","JOURNAL_EFFECT_INCONSISTENT","JOURNAL_EFFECT_AMBIGUOUS" -> {
                        if (providers != null && exchange.getRequestURI().getRawPath().startsWith(ProviderHttp.COLLECTION))
                            code = "PROVIDER_READ_UNAVAILABLE";
                        yield 503;
                    }
                    case "PUBLICATION_INTENT_REQUIRED","STALE_IMPORT_CONTEXT","STALE_REVISION","WITHDRAWAL_SET_MISMATCH","REQUIRED_CURRENT_DEPENDENCY","TERMINAL_REGISTRATION","PLAN_MISMATCH","PLAN_REQUIRED","COMPOSITION_MISMATCH","STALE_SNAPSHOT","IDEMPOTENCY_CONFLICT","IMMUTABLE_REVISION_CONFLICT","SOURCE_CONFLICT","ATTEMPT_USED","ASSOCIATION_CONFIRMATION_REQUIRED","ASSISTED_REVIEW_REQUIRED","QUALIFICATION_STALE","ASSOCIATION_CHANGED","CONFIRMATION_STALE","STEWARDSHIP_REQUIRED","STALE_PREDECESSOR_PUBLICATION","SUPERSESSION_SOURCE_MISMATCH","CONFIRMATION_CONFLICT" -> 409;
                    case "RATE_LIMITED" -> 429;
                    case "PROVIDER_READ_TIMEOUT" -> 504;
                    case "RUNTIME_CAPACITY" -> 507;
                    case "STALE_GENERATION","INSTANCE_CONFLICT","EXPIRED_LEASE" -> 409;
                    case "INVALID_INSTANCE","INVALID_REFERENCE","INVALID_METADATA","INVALID_GENERATION","ENDPOINT_OVERRIDE","RUNTIME_LIMIT","INVALID_REVISION","INVALID_SUPERSESSION_INTENT","SELF_SUPERSESSION" -> 400;
                    case "UNPUBLISHED_ASSET","UNPUBLISHED_OFFERING","UNSUPPORTED_BINDING","UNPUBLISHED_REVISION","NORMALIZATION_REJECTED","UNSUPPORTED_FORMAT","UNSUPPORTED_PROTOCOL","INVALID_CATALOG","INCOMPLETE_CATALOG","INVALID_SELECTOR","UNSUPPORTED_IMPORT_CONTRACT","INVALID_MANIFEST","INVALID_SEMANTIC_ASSERTION","SIGNATURE_REQUIRED","INVALID_RESPONSE","ENCODING_DENIED","FRAMING_DENIED","TRUNCATED_RESPONSE","INVALID_CURSOR" -> 422;
                    case "DNS_DENIED","REDIRECT_DENIED","METHOD_DENIED" -> 403;
                    case "DISCOVERY_TIMEOUT","DISCOVERY_UNAVAILABLE","PROVIDER_READ_UNAVAILABLE","SERVICE_SHUTDOWN","TLS_FAILURE","DNS_FAILURE","TIMEOUT","BUSY","CANCELLED","UPSTREAM_STATUS","CREDENTIAL_MISSING","CREDENTIAL_INVALID","ACQUISITION_FAILED","AUDIT_UNAVAILABLE" -> 503;
                    case "INBOX_CAPACITY" -> 507;
                    case "METHOD_NOT_ALLOWED" -> 405;
                    case "UNSUPPORTED_VERSION","MALFORMED_REQUEST","MALFORMED_RDF" -> 400;
                    case "UNSUPPORTED_CRITERION","AGGREGATION_DURATION_UNSUPPORTED","PROHIBITED_ASSERTION","SEMANTIC_ADMISSION_FAILED" -> 422;
                    case "Store is closed" -> 503;
                    default -> {
                        if (failure instanceof NoSuchElementException) { code = "NOT_FOUND"; yield 404; }
                        if (failure instanceof ConcurrentModificationException) { code = "STALE_REVISION"; yield 409; }
                        if (failure instanceof IllegalArgumentException) { code = "SEMANTIC_ADMISSION_FAILED"; yield 422; }
                        code = "PERSISTENCE_FAILURE"; yield 503;
                    }
                };
                if (status == 401) {
                    code = "INVALID_AUTHENTICATION";
                    exchange.getResponseHeaders().set("WWW-Authenticate","Bearer");
                }
                if (code.equals("Store is closed")) code = "SERVICE_SHUTDOWN";
                Object error = Map.of("code",code);
                replyBytes(exchange, status, JSON.toJson(error).getBytes(StandardCharsets.UTF_8),
                        correlation, code, null, status >= 500 ? failure : null);
            } finally { if (accepted) leaveRequest(); }
        }
    }

    private static void method(HttpExchange exchange, String actual, String expected) {
        if (!expected.equals(actual)) {
            exchange.getResponseHeaders().set("Allow",expected);
            throw new IllegalArgumentException("METHOD_NOT_ALLOWED");
        }
    }

    private static final org.slf4j.Logger EVENTS = LoggerFactory.getLogger("org.karabakom.application.rest");
    private static long lastLimitAudit;
    private static synchronized boolean sampleLimitAudit() {
        long now = System.nanoTime();
        if (lastLimitAudit != 0 && now-lastLimitAudit < TimeUnit.SECONDS.toNanos(1)) return false;
        lastLimitAudit = now;
        return true;
    }

    private static void reply(HttpExchange exchange, int status, Object body, UUID correlation, String code, UUID registration)
            throws IOException {
        replyBytes(exchange, status, JSON.toJson(body).getBytes(StandardCharsets.UTF_8), correlation,
                code, registration, body instanceof RegistrationService.Receipt receipt ? receipt : null);
    }

    private static void replyBytes(HttpExchange exchange, int status, byte[] bytes, UUID correlation, String code, UUID registration)
            throws IOException {
        replyBytes(exchange, status, bytes, correlation, code, registration, null);
    }

    private static void replyBytes(HttpExchange exchange, int status, byte[] bytes, UUID correlation,
            String code, UUID registration, Object detail) throws IOException {
        if (!"RUNTIME_PUT".equals(code) && (!"RATE_LIMITED".equals(code) || sampleLimitAudit())) {
            LoggerFactory.getLogger("org.karabakom.security.audit").atInfo().addKeyValue("correlation",correlation)
                    .addKeyValue("code",code).addKeyValue("registration",registration).log("Registration decision");
            // Only mapped decision codes and opaque identifiers. Never serialize a request or exception message.
            var event = status >= 500 ? EVENTS.atError() : status >= 400 ? EVENTS.atWarn()
                    : switch (code) {
                        case "REGISTRY_PROVIDERS", "RECEIPT_READ", "DISCOVERY_CHOICES", "DISCOVERY_STATISTICS",
                                "CONTEXT_READ", "REGISTRY_LIST", "RUNTIME_GET" -> EVENTS.atDebug();
                        default -> EVENTS.atInfo();
                    };
            event.addKeyValue("correlation", correlation).addKeyValue("status", status);
            if (registration != null) event.addKeyValue("registration", registration);
            if (detail instanceof Throwable failure) event.addKeyValue("exception", failure.getClass().getName());
            if (detail instanceof RegistrationService.Receipt receipt) {
                if (receipt.provider() != null && receipt.provider().matches("[A-Za-z0-9._-]{1,128}"))
                    event.addKeyValue("provider", receipt.provider());
                if (Set.of("PUBLISHED", "PRIVATE_QUALIFICATION", "ADMITTED", "REJECTED").contains(receipt.status()))
                    event.addKeyValue("state", receipt.status());
            }
            event.log(code);
        }
        exchange.getResponseHeaders().set("Content-Type","application/json");
        exchange.getResponseHeaders().set("Cache-Control","no-store");
        exchange.getResponseHeaders().set("X-Request-Id",correlation.toString());
        exchange.getResponseHeaders().set("Connection","close");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
