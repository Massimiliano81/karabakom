// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.io.*;
import java.net.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.stream.Collectors;
import javax.net.ssl.SSLException;
import org.karabakom.security.ResourceServer.Principal;

/** Installation-scoped metadata acquisition. The trusted host supplies grants and owns shutdown.
 * Only private evidence is retained. The API accepts neither destinations nor authentication headers. */
public final class SecureAcquisition implements AutoCloseable {
    /** Enforced phase deadlines in milliseconds and byte ceilings. No queue or retry is available. */
    public record Limits(int dnsMs, int connectMs, int handshakeMs, int readMs, int totalMs,
                         int documentBytes, int headerBytes, int secretBytes, int concurrency) {
        public Limits {
            for (int n : new int[]{dnsMs,connectMs,handshakeMs,readMs,totalMs})
                if (n < 1 || n > 60000) throw new IllegalArgumentException("INVALID_TIMEOUT");
            if (documentBytes < 1 || documentBytes > 1048576 || headerBytes < 64 || headerBytes > 32768
                    || secretBytes < 1 || secretBytes > 8192 || concurrency < 1 || concurrency > 32)
                throw new IllegalArgumentException("INVALID_LIMIT");
        }
        /** Conservative installation defaults for technical descriptions. */
        public static Limits defaults() { return new Limits(1000,2000,3000,2000,8000,65536,8192,4096,4); }
    }

    /** Sanitized representation of the received bytes. Only recognized media names enter persistence. */
    public record Evidence(String authority, int status, String media, long declaredLength, int bytes, String sha256) {}
    /** Bounded bytes for owner-authorized processing. Persistence receives only the evidence. */
    public static final class Document {
        private final transient byte[] bytes;
        private final Evidence evidence;
        Document(byte[] bytes, Evidence evidence) { this.bytes = bytes.clone(); this.evidence = evidence; }
        /** Independent buffer for the authorized consumer. */
        public byte[] bytes() { return bytes.clone(); }
        /** Sanitized facts retained with the private receipt. */
        public Evidence evidence() { return evidence; }
    }

    /** Fixed acquisition information attached to a private workspace receipt. */
    public record Acquisition(String operation, String recorded, Evidence evidence, String requestFingerprint,
                              String sourceUrl) {
        /** Historical receipts have no retained source URL. */
        public Acquisition(String operation,String recorded,Evidence evidence,String requestFingerprint) {
            this(operation,recorded,evidence,requestFingerprint,null);
        }
        /** Earlier GET and supplied-document receipts have no request fingerprint. */
        public Acquisition(String operation, String recorded, Evidence evidence) {
            this(operation,recorded,evidence,null);
        }
    }
    /** Correlated host audit event. Source and payload data are excluded. */
    public record Event(UUID attempt, String outcome) {}

    interface Lookup { InetAddress[] resolve(String host) throws UnknownHostException; }
    private final AcquisitionAuthority authority;
    private final Map<UUID,AcquisitionGrant> grants;
    private final Limits limits;
    private final Lookup lookup;
    private final Consumer<Event> audit;
    /** Keep a permit until both caller and worker have unwound, even if a platform call ignores interruption. */
    private static final class Slot {
        Thread worker;
        boolean callerDone;
        boolean workerDone = true;
    }
    private final Map<UUID,Slot> active = new HashMap<>();
    private final ExecutorService dns;
    private boolean closed;

    /** Attach a bounded metadata workload to installation-owned authorization and receipt controls. */
    public SecureAcquisition(AcquisitionAuthority authority, List<AcquisitionGrant> grants, Limits limits, Consumer<Event> audit) {
        this(authority, grants, limits, audit, InetAddress::getAllByName);
    }

    SecureAcquisition(AcquisitionAuthority authority, List<AcquisitionGrant> grants, Limits limits, Consumer<Event> audit, Lookup lookup) {
        this.authority = Objects.requireNonNull(authority);
        this.grants = grants.stream().collect(Collectors.toUnmodifiableMap(g -> g.source.id(), Function.identity()));
        this.limits = Objects.requireNonNull(limits);
        this.audit = Objects.requireNonNull(audit);
        this.lookup = lookup;
        dns = new ThreadPoolExecutor(0, limits.concurrency(), 5, TimeUnit.SECONDS, new SynchronousQueue<>(),
                Thread.ofPlatform().daemon().name("metadata-dns-",0).factory());
    }

    /** Fetch the installation-approved resource once. Interrupting the caller cancels its network operation. */
    public Document fetch(Principal actor, UUID source, UUID attempt) {
        return acquire(actor, source, attempt, null, null, null);
    }

    /** Fingerprint an explicitly supplied document within the same private source boundary. */
    public Document supplied(Principal actor, UUID source, UUID attempt, byte[] document) {
        return acquire(actor, source, attempt, Objects.requireNonNull(document), null, null);
    }

    /** One modern MCP metadata operation. Each page has an independent immutable receipt. */
    public Document mcp(Principal actor, UUID source, UUID attempt, String method, String cursor) {
        if (!Set.of("server/discover", "tools/list").contains(method)) throw failure("METHOD_DENIED");
        return acquire(actor, source, attempt, null, method, cursor);
    }

    private Document acquire(Principal actor, UUID id, UUID attempt, byte[] document, String method, String cursor) {
        Objects.requireNonNull(attempt);
        boolean admitted = false;
        try {
            authority.requireAcquisitionOwner(actor, id);
            var grant = grants.get(id);
            if (grant == null) throw failure("RESOURCE_DENIED");
            if (grant.source.format().sourceType().equals("a2a") && grant.requireVerifiedSignature)
                throw failure("SIGNATURE_REQUIRED");
            if (method != null && !grant.source.format().sourceType().equals("mcp")) throw failure("RESOURCE_DENIED");
            Runnable authorize = () -> authority.authorizeConfiguredSource(actor, grant.source);
            synchronized (this) {
                if (closed || active.size() >= limits.concurrency() || active.containsKey(id)) throw failure("BUSY");
                active.put(id, new Slot());
                admitted = true;
            }
            authorize.run();
            authority.requireUnusedAttempt(actor, grant.source, attempt);
            if (document != null && document.length > limits.documentBytes()) throw failure("DOCUMENT_LIMIT");
            audit.accept(new Event(attempt,"AUTHORIZED"));
            var task = new FutureTask<Document>(() -> {
                if (document != null) return MetadataTransport.evidence(new ByteArrayInputStream(document), limits.documentBytes(),
                        document.length, "supplied", 0, "unspecified");
                var names = dns.submit(() -> lookup.resolve(grant.destination.uri.getHost()));
                InetAddress[] addresses;
                try { addresses = names.get(limits.dnsMs(), TimeUnit.MILLISECONDS); }
                catch (ExecutionException unavailable) { throw failure("DNS_FAILURE"); }
                finally { names.cancel(true); }
                return method == null ? MetadataTransport.get(grant, addresses, limits, authorize)
                        : MetadataTransport.mcp(grant, addresses, limits, authorize, method, cursor);
            });
            Thread worker = start(id, task);
            Document result;
            try { result = task.get(limits.totalMs(),TimeUnit.MILLISECONDS); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw failure("CANCELLED");
            } catch (ExecutionException e) { throw failure(code(e.getCause())); }
            catch (TimeoutException e) { throw failure("TIMEOUT"); }
            finally { worker.interrupt(); }
            var acquisition = new Acquisition(method != null ? "MCP_" + method : document == null ? "METADATA_GET" : "SUPPLIED_DOCUMENT",
                    Instant.now().toString(), result.evidence(),cursor == null ? null : OpenApiAdapter.fingerprint(
                            cursor.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    method==null && document==null && A2aCardAdapter.FORMAT.equals(grant.source.format())
                            && "/.well-known/agent-card.json".equals(grant.destination.uri.getRawPath())
                            && !OpenApiAdapter.sensitiveIdentifier(grant.destination.uri.toString())
                            ? grant.destination.uri.toString() : null);
            authority.recordAcquisition(actor, grant.source, attempt, acquisition, result.bytes());
            try { audit.accept(new Event(attempt,"ACQUIRED")); } catch (RuntimeException unavailable) { /* The committed receipt is authoritative. */ }
            return result;
        } catch (RuntimeException e) {
            String safe = code(e);
            try { audit.accept(new Event(attempt,safe)); } catch (RuntimeException unavailable) { throw failure("AUDIT_UNAVAILABLE"); }
            throw failure(safe);
        } finally {
            if (admitted) release(id, false);
        }
    }

    private synchronized Thread start(UUID id, FutureTask<Document> task) {
        if (closed) throw failure("CANCELLED");
        Slot slot = active.get(id);
        Thread t = Thread.ofVirtual().unstarted(() -> {
            try { task.run(); } finally { release(id, true); }
        });
        slot.workerDone = false;
        slot.worker = t;
        t.start();
        return t;
    }

    private synchronized void release(UUID id, boolean worker) {
        Slot slot = active.get(id);
        if (worker) slot.workerDone = true;
        else slot.callerDone = true;
        if (slot.workerDone && slot.callerDone) active.remove(id);
    }

    private static IllegalStateException failure(String code) { return new IllegalStateException(code); }

    private static String code(Throwable e) {
        if (e instanceof SSLException) return "TLS_FAILURE";
        if (e instanceof SocketTimeoutException || e instanceof TimeoutException) return "TIMEOUT";
        if (e instanceof SecurityException) return "RESOURCE_DENIED";
        if (e instanceof RejectedExecutionException) return "BUSY";
        if (e instanceof InterruptedException) return "CANCELLED";
        String message = e.getMessage();
        if (message == null) return "ACQUISITION_FAILED";
        return switch (message) {
            case "ATTEMPT_USED","TLS_FAILURE","TIMEOUT","BUSY","CANCELLED","RESOURCE_DENIED","SIGNATURE_REQUIRED","DNS_FAILURE","DNS_DENIED",
                 "INVALID_RESPONSE","REDIRECT_DENIED","UPSTREAM_STATUS","DOCUMENT_LIMIT","HEADER_LIMIT","ENCODING_DENIED",
                 "FRAMING_DENIED","TRUNCATED_RESPONSE","CREDENTIAL_MISSING","CREDENTIAL_INVALID",
                 "METHOD_DENIED","INVALID_CURSOR" -> message;
            default -> "ACQUISITION_FAILED";
        };
    }

    /** Interrupt outstanding network operations and retire the installation's bounded resolver. */
    @Override public synchronized void close() {
        closed = true;
        active.values().forEach(slot -> { if (slot.worker != null) slot.worker.interrupt(); });
        dns.shutdownNow();
    }
}
