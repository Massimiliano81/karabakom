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
import org.karabakom.security.ResourceServer.Operation;
import org.slf4j.LoggerFactory;

/** Dedicated registration listener with direct TLS or explicitly local HTTP.
 * The main entry point configures Temurin HTTP server limits before its first listener.
 * No forwarded headers participate in security decisions. A fixed worker pool and a
 * smaller intake semaphore bound simultaneous parsing, SHACL work and database writers. */
public final class RegistrationHttp {
    private static final String COLLECTION = "/api/v1/registrations";
    private static final Gson JSON = new Gson();
    private final RegistrationService service;
    private final Semaphore admission = new Semaphore(2);
    private long window = System.nanoTime();
    private int requests;

    private final RegistrationService.Management management;
    private RegistrationHttp(RegistrationService service, RegistrationService.Management management) {
        this.service = service;
        this.management = management;
    }

    /** Start in a dedicated JVM. Supply the installation, port and explicit deployment mode. */
    public static void main(String[] args) throws IOException {
        start(args, null);
    }

    /** Start the shared listener with optional management routes restricted to direct TLS. */
    public static void start(String[] args, RegistrationService.ManagementFactory factory) throws IOException {
        if (factory != null && (args.length != 3 || !"https".equals(args[2])))
            throw new IllegalArgumentException("Registry management requires HTTPS");
        if (args.length != 3 || !Set.of("local-reference","trusted-loopback-proxy","https").contains(args[2]))
            throw new IllegalArgumentException("Expected installation directory, port and explicit transport mode");
        int port = Integer.parseInt(args[1]);
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        System.setProperty("jdk.httpserver.maxConnections","32");
        System.setProperty("sun.net.httpserver.maxReqHeaders","32");
        System.setProperty("sun.net.httpserver.maxReqHeaderSize","12288");
        System.setProperty("sun.net.httpserver.maxReqTime","15");
        System.setProperty("sun.net.httpserver.maxRspTime","120");
        System.setProperty("sun.net.httpserver.idleInterval","10");
        var service = RegistrationService.open(Path.of(args[0]));
        var workers = new ThreadPoolExecutor(8,8,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32));
        HttpServer server = null;
        try {
            if (args[2].equals("https")) {
                SSLContext context = tlsContext();
                var secure = HttpsServer.create();
                server = secure;
                secure.setHttpsConfigurator(new HttpsConfigurator(context) {
                    @Override public void configure(HttpsParameters connection) {
                        var parameters = context.getDefaultSSLParameters();
                        parameters.setProtocols(new String[]{"TLSv1.3","TLSv1.2"});
                        connection.setSSLParameters(parameters);
                    }
                });
                var address = System.getenv().getOrDefault("KARABAKOM_TLS_BIND","127.0.0.1");
                if (address.isBlank()) throw new IOException("Missing TLS bind address");
                secure.bind(new InetSocketAddress(InetAddress.getByName(address), port),16);
            } else {
                server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), port),16);
            }
            server.setExecutor(workers);
            server.createContext("/", new RegistrationHttp(service, factory == null ? null : service.attach(factory))::handle);
            server.start();
            var active = server;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                active.stop(2);
                workers.shutdownNow();
                try { service.close(); } catch (IOException closed) { throw new UncheckedIOException(closed); }
            }));
        } catch (IOException | RuntimeException | Error failure) {
            try { if (server != null) server.stop(0); }
            finally {
                workers.shutdownNow();
                service.close();
            }
            throw failure;
        }
    }

    private static SSLContext tlsContext() throws IOException {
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

    private synchronized boolean allow() {
        long now = System.nanoTime();
        if (now - window >= TimeUnit.MINUTES.toNanos(1)) {
            window = now;
            requests = 0;
        }
        if (requests >= 120) return false;
        requests++;
        return true;
    }

    private static String header(HttpExchange exchange, String name) {
        var values = exchange.getRequestHeaders().get(name);
        if (values == null) return null;
        if (values.size() != 1) throw new IllegalArgumentException("MALFORMED_REQUEST");
        return values.getFirst();
    }

    private void handle(HttpExchange exchange) throws IOException {
        UUID correlation = UUID.randomUUID();
        try (exchange) {
            try {
                if (!allow()) throw new IllegalArgumentException("RATE_LIMITED");
                var auth = header(exchange, "Authorization");
                var principal = service.authenticate(auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null, correlation);
                String path = exchange.getRequestURI().getRawPath();
                String method = exchange.getRequestMethod();
                if (exchange.getRequestURI().getRawQuery() != null || path.contains("%"))
                    throw new IllegalArgumentException("MALFORMED_REQUEST");
                if (management != null && path.equals("/api/v1/registry/registrations")) {
                    method(exchange, method, "GET");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var result = management.execute(principal, Operation.READ, null, header(exchange,"After-Registration"), correlation);
                        reply(exchange, 200, result, correlation, "REGISTRY_LIST", null);
                    } finally { admission.release(); }
                } else if (management != null && path.matches("/api/v1/registry/registrations/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}(/(validate|approve|reject|publish|withdraw))?")) {
                    var parts = path.split("/");
                    var operation = parts.length == 6 ? Operation.READ : Operation.valueOf(parts[6].toUpperCase(Locale.ROOT));
                    method(exchange, method, operation == Operation.READ ? "GET" : "POST");
                    if (!admission.tryAcquire()) throw new IllegalArgumentException("RATE_LIMITED");
                    try {
                        var id = UUID.fromString(parts[5]);
                        var result = operation == Operation.WITHDRAW
                                ? management.withdraw(principal, id, header(exchange,"Withdrawal-Offering"), header(exchange,"Withdrawal-Reason"), correlation)
                                : management.execute(principal, operation, id, header(exchange,"Publication-Plan"), correlation);
                        reply(exchange, 200, result, correlation, operation.name(), id);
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
                        exchange.getResponseHeaders().set("Location", result.receipt().location());
                        reply(exchange, result.created() ? 202 : 200, result.receipt(), correlation, result.created() ? "ADMITTED" : "REPLAYED", result.receipt().registrationId());
                    } finally { admission.release(); }
                } else if (path.equals("/api/v1/registration-context")) {
                    method(exchange, method, "GET");
                    reply(exchange, 200, service.context(principal, correlation), correlation, "CONTEXT_READ", null);
                } else if (path.matches(COLLECTION+"/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
                    method(exchange, method, "GET");
                    UUID id = UUID.fromString(path.substring(COLLECTION.length()+1));
                    var receipt = service.status(principal,id,correlation).orElseThrow(() -> new NoSuchElementException());
                    reply(exchange, 200, receipt, correlation, "RECEIPT_READ", id);
                } else throw new NoSuchElementException();
            } catch (RuntimeException failure) {
                String code = Objects.toString(failure.getMessage(), "");
                int status = switch (code) {
                    case "Authentication denied" -> 401;
                    case "RESOURCE_DENIED","UNKNOWN_OWNERSHIP","INSUFFICIENT_PERMISSION" -> 403;
                    case "UNSUPPORTED_MEDIA_TYPE" -> 415;
                    case "BODY_TOO_LARGE","EXCESSIVE_COMPLEXITY" -> 413;
                    case "TERMINAL_REGISTRATION","PLAN_MISMATCH","PLAN_REQUIRED","COMPOSITION_MISMATCH","STALE_SNAPSHOT","IDEMPOTENCY_CONFLICT","IMMUTABLE_REVISION_CONFLICT" -> 409;
                    case "RATE_LIMITED" -> 429;
                    case "INBOX_CAPACITY" -> 507;
                    case "METHOD_NOT_ALLOWED" -> 405;
                    case "UNSUPPORTED_VERSION","MALFORMED_REQUEST","MALFORMED_RDF" -> 400;
                    case "PROHIBITED_ASSERTION","SEMANTIC_ADMISSION_FAILED" -> 422;
                    case "Store is closed" -> 503;
                    default -> {
                        if (failure instanceof NoSuchElementException) { code = "NOT_FOUND"; yield 404; }
                        if (failure instanceof IllegalArgumentException) { code = "SEMANTIC_ADMISSION_FAILED"; yield 422; }
                        code = "PERSISTENCE_FAILURE"; yield 503;
                    }
                };
                if (status == 401) {
                    code = "INVALID_AUTHENTICATION";
                    exchange.getResponseHeaders().set("WWW-Authenticate","Bearer");
                }
                if (code.equals("Store is closed")) code = "SERVICE_SHUTDOWN";
                reply(exchange, status, Map.of("code",code), correlation, code, null);
            }
        }
    }

    private static void method(HttpExchange exchange, String actual, String expected) {
        if (!expected.equals(actual)) {
            exchange.getResponseHeaders().set("Allow",expected);
            throw new IllegalArgumentException("METHOD_NOT_ALLOWED");
        }
    }

    private static void reply(HttpExchange exchange, int status, Object body, UUID correlation, String code, UUID registration)
            throws IOException {
        LoggerFactory.getLogger("org.karabakom.security.audit").atInfo().addKeyValue("correlation",correlation)
                .addKeyValue("code",code).addKeyValue("registration",registration).log("Registration decision");
        var bytes = JSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type","application/json");
        exchange.getResponseHeaders().set("Cache-Control","no-store");
        exchange.getResponseHeaders().set("X-Request-Id",correlation.toString());
        exchange.getResponseHeaders().set("Connection","close");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
