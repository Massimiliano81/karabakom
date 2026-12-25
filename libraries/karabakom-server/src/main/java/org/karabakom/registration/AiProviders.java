// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.karabakom.persistence.Tdb2KnowledgeStore;
import org.karabakom.registry.SemanticClassification;
import static java.nio.charset.StandardCharsets.US_ASCII;

/**
 * Installation-local administrative commands. The sole store writer orders state, audit and
 * diagnostic admission. No enterprise consumer or arbitrary prompt is exposed here.
 */
final class AiProviders implements AutoCloseable {
    private static final Gson JSON = new Gson();
    private static final Set<String> READ = Set.of("usage", "list", "get", "audit", "presets", "fields");
    private static final Set<String> TEST = Set.of("models", "inference", "connection");
    private final Tdb2KnowledgeStore store;
    private final Map<String,AiTransport> calls = new ConcurrentHashMap<>();
    private volatile Binding installed;
    private volatile org.karabakom.registry.SemanticRegistry registry;
    private AutoCloseable worker;
    private final Map<String,AiTransport> semanticCalls = new ConcurrentHashMap<>();
    private volatile boolean closed;
    private volatile boolean auditFailed;

    AiProviders(Tdb2KnowledgeStore store, Path directory) { this.store = store; }

    synchronized void attach(org.karabakom.registry.SemanticRegistry owner) {
        if (registry != null || closed) throw new IllegalStateException();
        registry = Objects.requireNonNull(owner);
        refresh();
    }

    private synchronized void refresh() {
        try { install(); }
        catch (RuntimeException unavailable) {
            org.slf4j.LoggerFactory.getLogger(AiProviders.class).error("AI_QUALIFICATION_DISABLED");
        }
    }

    private void install() {
        stopWorker();
        if (closed || registry == null) return;
        binding().ifPresent(b -> {
            worker = registry.bindAssistance(b.policy,b.target,b.inference,
                    () -> semanticTarget(b.policy,b.fence),b.capacity,b.revision,b.fence);
            installed = b;
        });
    }

    /** Detached, revision-bound worker inputs. No retained store transaction or credential. */
    record Binding(SemanticClassification.Policy policy, SemanticClassification.Provider target,
                   SemanticClassification.Inference inference, int capacity, long revision, Runnable fence) {}

    Optional<Binding> binding() {
        var snapshot = new java.util.concurrent.atomic.AtomicReference<State>();
        store.aiWrite(raw -> {
            var state = read(raw);
            snapshot.set(state);
            return registry != null && state.migrated ? persist(state) : raw;
        });
        var state = snapshot.get();
        var limits = state.usage;
        if (!limits.enabled || !state.consented()) return Optional.empty();
        // Cleartext remains restricted to synthetic diagnostics and isolated transport tests.
        if (registry != null && !state.get(state.active).endpoint.startsWith("https://")) return Optional.empty();
        String active = state.active;
        long generation = state.generation;
        var policy = new SemanticClassification.Policy(true,true,false,1,limits.shortlist,
                limits.seconds,limits.tokens,limits.concurrency,limits.confidenceThreshold);
        long revision = state.usageRevision;
        Runnable fence = () -> store.verifyAiState(raw -> {
            var live = read(raw);
            if (closed || auditFailed || !live.consented() || live.usageRevision != revision || !limits.equals(live.usage)
                    || live.generation != generation || !active.equals(live.active)
                    || !live.eligible()) throw new SecurityException();
        });
        var target = semanticTarget(policy,fence);
        return target.map(pin -> {
            var transport = semanticInference(policy,pin,fence);
            return new Binding(policy,pin,request -> {
                // Retry only local contention before reservation. Never resend an uncertain request.
                for (int attempt = 0;; attempt++) {
                    try { return transport.classify(request); }
                    catch (Busy busy) {
                        if (attempt >= limits.retries || Thread.currentThread().isInterrupted()) throw busy;
                        java.util.concurrent.locks.LockSupport.parkNanos(25_000_000L << attempt);
                    }
                }
            },limits.queueCapacity,revision,fence);
        });
    }

    private synchronized void stopWorker() {
        installed = null;
        if (worker == null) return;
        try { worker.close(); }
        catch (Exception failure) { throw new IllegalStateException("AI_WORKER_CLOSE",failure); }
        finally { worker = null; }
    }

    /** Resolve the sole eligible target for isolated policy checks. This read grants no
     * network capability. Repeat before dispatch and settlement to detect drift. */
    Optional<SemanticClassification.Provider> semanticTarget(SemanticClassification.Policy usage,
            Runnable authorize) {
        if (!usage.enabled() || !usage.authorized() || closed || auditFailed) return Optional.empty();
        var result = new java.util.concurrent.atomic.AtomicReference<SemanticClassification.Provider>();
        store.verifyAiState(raw -> {
            authorize.run();
            var state = read(raw);
            if (state.active == null) return;
            var entry = state.get(state.active);
            if (entry.blocked || entry.verifiedAt <= 0 || entry.blockedUntil > now()
                    || !current(state,entry,authorize)) return;
            var grant = AiGrant.read(entry.preset,entry.endpoint,entry.model,entry.zone);
            if (entry.semanticCapable(grant))
                result.set(new SemanticClassification.Provider(UUID.fromString(entry.id),entry.version,
                        entry.model,state.generation,grant.responseModel()));
        });
        return Optional.ofNullable(result.get());
    }

    /** Local capacity refusal before reservation and disclosure. */
    private static final class Busy extends IllegalStateException {}

    /** Bound transport. No administrative command exposes a prompt. */
    SemanticClassification.Inference semanticInference(SemanticClassification.Policy usage,
            SemanticClassification.Provider target, Runnable authorize) {
        return request -> {
            if (Thread.currentThread().isInterrupted() || request.maxTokens() != usage.tokens() || System.nanoTime() >= request.deadline()
                    || semanticTarget(usage,authorize).filter(target::equals).isEmpty()) throw new SecurityException();
            if (!request.transmissible()) throw new SecurityException();
            request.verifyAuthorization();
            var call = new AiTransport();
            String id = target.id().toString();
            String requestId = UUID.randomUUID().toString();
            var selected = new java.util.concurrent.atomic.AtomicReference<Entry>();
            try {
                store.aiWrite(raw -> {
                    var state = read(raw);
                    reconcile(state);
                    var entry = state.get(id);
                    if (!id.equals(state.active) || state.generation != target.generation()
                            || entry.version != target.revision() || !current(state,entry,authorize)) throw new IllegalStateException();
                    if (!state.usage.enabled || !state.consented())
                        throw new SecurityException();
                    if (semanticCalls.size() >= usage.concurrency()) throw new Busy();
                    semanticCalls.put(requestId,call);
                    store.reserveAiRequest(requestId);
                    state.pending.put(requestId,new Reservation("semantic",entry));
                    audit(state,"semantic",entry,id,"RESERVED",requestId);
                    selected.set(entry);
                    return persist(state);
                });
                var entry = selected.get();
                SemanticClassification.Reply reply = null;
                try {
                    byte[] secret = entry.anonymous ? new byte[0] : store.custody().decrypt(entry.binding(),entry.envelope);
                    try {
                        reply = call.classify(request,entry.preset,entry.endpoint,entry.model,entry.zone,entry.grant,
                                secret,() -> {
                                    request.verifyAuthorization();
                                    return !Thread.currentThread().isInterrupted()
                                            && System.nanoTime() < request.deadline()
                                            && semanticTarget(usage,authorize).filter(target::equals).isPresent();
                                });
                    } finally { Arrays.fill(secret,(byte)0); }
                } finally {
                    var result = reply;
                    var valid = new java.util.concurrent.atomic.AtomicBoolean();
                    try {
                        store.aiWrite(raw -> {
                            var state = read(raw);
                            valid.set(result != null && id.equals(state.active) && target.generation() == state.generation
                                    && System.nanoTime() < request.deadline() && current(state,entry,authorize));
                            var outcome = result == null ? "UNKNOWN" : valid.get() ? "RECEIVED" : "STALE";
                            state.pending.remove(requestId);
                            audit(state,"semantic",entry,id,outcome,requestId,result == null
                                    ? new AiTransport.Result(outcome,List.of())
                                    : new AiTransport.Result(outcome,List.of(),result.model(),result.inputTokens(),result.outputTokens()));
                            return persist(state);
                        });
                    } catch (RuntimeException unavailable) {
                        auditFailed = true;
                        throw new IllegalStateException("AI_AUDIT_UNAVAILABLE");
                    }
                    if (result != null && !valid.get()) throw new IllegalStateException("STALE");
                }
                return reply;
            } finally {
                semanticCalls.remove(requestId,call);
                call.cancel();
            }
        };
    }

    /** Only this private representation carries ciphertext. */
    private static final class Entry {
        String id = UUID.randomUUID().toString();
        String name, description, preset, endpoint, model, zone, grant, envelope;
        long version = 1, credentialVersion, verifiedAt;
        boolean blocked, anonymous;
        int failures;
        long blockedUntil;

        String policy() {
            return AiTransport.binding(preset, endpoint, model, zone);
        }

        String binding() {
            return String.join("|", id, Long.toString(credentialVersion), "api-key", grant);
        }

        JsonObject view(boolean active) {
            var item = new JsonObject();
            item.addProperty("id", id);
            item.addProperty("version", version);
            item.addProperty("name", name);
            if (description != null) item.addProperty("description", description);
            item.addProperty("preset", preset);
            item.addProperty("implemented", AiPresets.get(preset).implemented());
            item.addProperty("endpoint", endpoint);
            item.addProperty("model", model);
            item.addProperty("zone", zone);
            item.addProperty("active", active);
            item.addProperty("authentication", anonymous ? "none" : "credential");
            item.addProperty("allowInsecureHttp", anonymous && !blocked && grant != null && endpoint.startsWith("http://"));
            item.addProperty("semanticCapable", semanticCapable());
            item.addProperty("credentialPresent", envelope != null);
            item.addProperty("policyBlocked", blocked);
            item.addProperty("verified", verifiedAt > 0 && !blocked);
            return item;
        }

        boolean semanticCapable(AiGrant policy) {
            return !blocked && policy.permitsSemantic() && policy.fingerprint().equals(grant)
                    && anonymous == policy.auth().equals("none") && anonymous == (envelope == null);
        }

        boolean semanticCapable() {
            if (blocked || grant == null) return false;
            try { return semanticCapable(AiGrant.read(preset,endpoint,model,zone)); }
            catch (IllegalArgumentException denied) { return false; }
        }

        void clear() {
            grant = envelope = null;
            blocked = false;
            verifiedAt = 0;
            credentialVersion++;
        }
    }

    /** Global ETag includes every configuration and pointer mutation. */
    /** Requested limits are separate from release approval and activation. */
    private record Usage(boolean enabled, boolean authorized, boolean adaptive, int passes, int shortlist,
                         int seconds, int tokens, int concurrency, int retries, int queueCapacity, String scope,
                         java.math.BigDecimal confidenceThreshold) {
        static final Usage OFF = new Usage(false,false,false,1,10,30,2048,2,0,50,"",SemanticClassification.Policy.OFF.confidenceThreshold());

        Usage {
            // Older stored Usage records predate the optional score field.
            if (confidenceThreshold == null) confidenceThreshold = SemanticClassification.Policy.OFF.confidenceThreshold();
            confidenceThreshold = confidenceThreshold.stripTrailingZeros();
            // Retain a legacy subminimum value for inspection and repair, never for dispatch.
            if (confidenceThreshold.signum() < 0) throw new IllegalArgumentException();
            new SemanticClassification.Policy(enabled,authorized,adaptive,passes,shortlist,seconds,tokens,concurrency,
                    confidenceThreshold.max(SemanticClassification.MIN_CONFIDENCE));
            if (queueCapacity < 1 || queueCapacity > 64 || retries < 0 || retries > 2)
                throw new IllegalArgumentException();
        }

        boolean validThreshold() {
            return confidenceThreshold.compareTo(SemanticClassification.MIN_CONFIDENCE) >= 0;
        }

        Usage revoke() {
            return new Usage(enabled,false,adaptive,passes,shortlist,seconds,tokens,concurrency,retries,queueCapacity,"",confidenceThreshold);
        }

        Usage update(JsonObject request) {
            var body = request.deepCopy();
            if (!body.has("confidenceThreshold")) body.addProperty("confidenceThreshold",confidenceThreshold);
            var template = JSON.toJsonTree(OFF).getAsJsonObject();
            if (!(body.has("authorized") && body.has("scope"))) throw new IllegalArgumentException();
            if (!template.keySet().equals(body.keySet())) throw new IllegalArgumentException();
            for (var key : template.keySet()) {
                if (!body.get(key).isJsonPrimitive()) throw new IllegalArgumentException();
                var value = body.getAsJsonPrimitive(key);
                if (key.equals("confidenceThreshold")) {
                    if (!value.isNumber() || value.getAsString().length() > 64
                            || Math.abs((long)value.getAsBigDecimal().scale()) > 64)
                        throw new IllegalArgumentException();
                    continue;
                }
                if (key.equals("scope") ? !value.isString()
                        : template.getAsJsonPrimitive(key).isBoolean() ? !value.isBoolean()
                        : !value.isNumber() || !value.getAsString().matches("[0-9]{1,4}"))
                    throw new IllegalArgumentException();
            }
            try {
                var usage = JSON.fromJson(body,Usage.class);
                if (!usage.validThreshold() || !(usage.authorized ? SemanticClassification.SCOPE : "").equals(usage.scope)) throw new IllegalArgumentException();
                return usage;
            }
            catch (RuntimeException invalid) { throw new IllegalArgumentException(); }
        }
    }

    // Activation generation prevents consent from following a switch back to the same entry.
    private record Consent(String id, long generation, String preset, String endpoint, String model,
                           String zone, long credentialVersion, String grant, String scope, boolean qualified) {}

    private static final class State {
        Consent consent;
        transient boolean migrated;

        Consent boundary(boolean qualified) {
            if (active == null) return null;
            var e = get(active);
            return new Consent(active,generation,e.preset,e.endpoint,e.model,e.zone,e.credentialVersion,
                    e.grant,SemanticClassification.SCOPE,qualified);
        }

        boolean consented() {
            return usage.validThreshold() && usage.authorized && SemanticClassification.SCOPE.equals(usage.scope)
                    && consent != null && consent.equals(boundary(consent.qualified));
        }

        boolean eligible() {
            if (active == null) return false;
            var e = get(active);
            return e.verifiedAt > 0 && e.semanticCapable();
        }

        long revision = 1, generation, activeVersion, sequence, day, tests, inferences;
        long usageRevision;
        Usage usage = Usage.OFF;
        String active;
        Map<String,Entry> entries = new LinkedHashMap<>();
        Map<String,Reservation> pending = new LinkedHashMap<>();

        Entry get(String id) {
            Entry e = entries.get(id);
            if (e == null) throw new NoSuchElementException();
            return e;
        }

        void select(Entry e) {
            consent = null;
            usage = usage.revoke();
            active = e == null ? null : e.id;
            activeVersion = e == null ? 0 : e.version;
            generation++;
        }

        void check(boolean emergency) {
            if (usage == null || revision < 1 || generation < 0 || sequence < 0 || entries.size() > 100
                    || !emergency && (active == null ? activeVersion != 0
                    : !entries.containsKey(active) || get(active).version != activeVersion))
                throw new IllegalStateException();
            entries.forEach((id, e) -> {
                if (!id.equals(e.id) || !UUID.fromString(id).toString().equals(id) || e.version < 1
                        || (e.anonymous ? e.envelope != null || e.grant == null
                        : e.endpoint.startsWith("http://") || (e.envelope == null) != (e.grant == null))) throw new IllegalStateException();
            });
        }
    }

    private record Event(long sequence, UUID correlation, String actor, long timestamp, String operation,
                         String id, long version, String previous, String active, long generation,
                         String outcome, String requestId, boolean insecureHttp,
                         String responseModel, Integer inputTokens, Integer outputTokens) {}
    private record Reservation(String operation, String id, long version, boolean insecureHttp) {
        Reservation(String operation, Entry entry) {
            this(operation, entry.id, entry.version, entry.endpoint.startsWith("http://"));
        }
    }

    private void audit(State s, String op, Entry e, String previous, String outcome, String request) {
        audit(s, op, e, previous, outcome, request, new AiTransport.Result(outcome, List.of()));
    }

    private void audit(State s, String op, Entry e, String previous, String outcome, String request,
                       AiTransport.Result result) {
        audit(s, op, e, previous, outcome, request, result,
                e != null && e.endpoint != null && e.endpoint.startsWith("http://"));
    }

    private void audit(State s, String op, Entry e, String previous, String outcome, String request,
                       AiTransport.Result result, boolean insecureHttp) {
        long sequence = ++s.sequence;
        try {
            store.appendAiEvent(sequence, JSON.toJson(new Event(sequence, UUID.randomUUID(),
                    op.equals("usage-migration") ? "system" : op.equals("denied") ? "unknown" : op.equals("semantic") ? "application-assessor" : "local-administrator", now(), op,
                    e == null ? null : e.id, op.startsWith("usage") ? s.revision : e == null ? 0 : e.version, previous, s.active,
                    s.generation, outcome, request,
                    insecureHttp,
                    result.responseModel(), result.inputTokens(), result.outputTokens())));
        } catch (RuntimeException failure) {
            auditFailed = true;
            throw failure;
        }
    }

    private static long now() { return Instant.now().getEpochSecond(); }

    void denied() {
        rejected("denied", "", "DENIED");
    }

    private void rejected(String operation, String id, String outcome) {
        try {
            store.aiWrite(raw -> {
                State s = read(raw);
                audit(s, operation, s.entries.get(id), s.active, outcome, null);
                return persist(s);
            });
        } catch (RuntimeException unavailable) {
            auditFailed = true;
            org.slf4j.LoggerFactory.getLogger(AiProviders.class).error("AI_AUDIT_UNAVAILABLE");
        }
    }

    private String persist(State s) {
        if (s.migrated) audit(s,"usage-migration",null,s.active,"REAUTHORIZATION_REQUIRED",null);
        return JSON.toJson(s);
    }

    private State read(String raw) {
        return read(raw, false);
    }

    private State read(String raw, boolean emergency) {
        State s = raw == null ? new State() : JSON.fromJson(raw, State.class);
        s.check(emergency);
        // Legacy consent defaults to a locked draft. Never carry it across the release boundary.
        if (s.usage.scope == null || s.usage.authorized && (!s.consented()
                || s.consent.qualified != (registry != null))) {
            s.usage = s.usage.revoke();
            s.consent = null;
            s.migrated = true;
            s.usageRevision = ++s.revision;
        }
        return s;
    }

    // A previous owner may have stopped between the durable intent and settlement.
    private void reconcile(State s) {
        s.pending.entrySet().removeIf(pair -> {
            var reservation = pair.getValue();
            if (reservation.operation.equals("semantic") ? semanticCalls.containsKey(pair.getKey())
                    : calls.containsKey(reservation.id)) return false;
            Entry original = new Entry();
            original.id = reservation.id;
            original.version = reservation.version;
            audit(s, reservation.operation, original, s.active, "UNKNOWN", pair.getKey(),
                    new AiTransport.Result("UNKNOWN", List.of()), reservation.insecureHttp);
            return true;
        });
    }

    private void observePolicy(State s, Entry e) {
        observePolicy(s, e, null);
    }

    private void observePolicy(State s, Entry e, List<AiTransport> cancelled) {
        if (e.grant == null || e.blocked) return;
        try { if (e.grant.equals(e.policy())) return; }
        catch (IllegalArgumentException absent) { /* removed or invalid operator grant */ }
        var pendingCall = calls.get(e.id);
        if (cancelled != null && pendingCall != null) cancelled.add(pendingCall);
        e.blocked = true;
        e.verifiedAt = 0;
        e.version++;
        if (e.id.equals(s.active)) {
            s.activeVersion = e.version;
            s.consent = null;
            s.usage = s.usage.revoke();
            if (cancelled != null) cancelled.addAll(semanticCalls.values());
        }
        s.revision++;
        audit(s, "policy", e, s.active, "REVALIDATION_REQUIRED", null);
    }

    JsonObject execute(String op, String id, long revision, JsonObject body, Runnable authorize) {
        if (closed) throw new IllegalStateException();
        var reply = new JsonObject();
        Entry[] selected = new Entry[1];
        var cancelled = new ArrayList<AiTransport>();
        boolean[] drift = {false};
        boolean[] refreshWorker = {false};
        boolean committed = false;
        long[] usageRevision = {0};
        boolean[] eligible = {false};
        var call = TEST.contains(op) ? new AiTransport() : null;
        try {
            store.aiWrite(raw -> {
                authorize.run();
                State s = read(raw, op.equals("deactivate"));
                reconcile(s);
                long before = s.revision;
                if (op.equals("list")) s.entries.values().forEach(entry -> observePolicy(s, entry, cancelled));
                else if (s.entries.containsKey(id) && !Set.of("revoke", "delete", "deactivate").contains(op))
                    observePolicy(s, s.get(id), cancelled);
                if (s.active != null && !op.equals("list") && !Set.of("revoke", "deactivate").contains(op)
                        && !s.active.equals(id)) observePolicy(s, s.get(s.active), cancelled);
                refreshWorker[0] = before != s.revision && s.active != null && s.get(s.active).blocked;
                if (before != s.revision && !READ.contains(op)) {
                    drift[0] = true;
                    authorize.run();
                    return persist(s);
                }
                String old = s.active;
                if (!READ.contains(op) && revision != s.revision) throw new ConcurrentModificationException();
                Entry e = command(s, op, id, body, reply, call);
                if (reply.has("effective")) {
                    usageRevision[0] = s.usageRevision;
                    eligible[0] = s.usage.enabled && s.consented() && s.eligible()
                            && s.get(s.active).blockedUntil <= now();
                }
                if (Set.of("update", "credential", "revoke").contains(op)) {
                    var previous = calls.get(id);
                    if (previous != null) cancelled.add(previous);
                }
                refreshWorker[0] |= !Objects.equals(old,s.active) || op.equals("usage-update");
                if (old != null && refreshWorker[0]) {
                    cancelled.addAll(semanticCalls.values());
                }
                selected[0] = e;
                if (!READ.contains(op) && call == null && !op.equals("credential-intent")) s.revision++;
                s.check(false);
                summary(s, reply);
                audit(s, op, op.equals("usage-update") ? s.entries.get(s.active) : e, old, op.equals("usage-update")
                        ? (s.consented() ? "AUTHORIZED_" + s.usage.scope : "SHARING_OFF")
                        : call == null ? "OK" : "RESERVED",
                        call == null ? null : string(body, "requestId"));
                authorize.run();
                return persist(s);
            });
            committed = true;
            cancelled.forEach(AiTransport::cancel);
            if (registry != null && refreshWorker[0]) refresh();
            if (reply.has("effective")) {
                var current = installed;
                reply.addProperty("effective", !closed && !auditFailed && current != null
                        && current.revision == usageRevision[0] && eligible[0]
                        && current.target.generation() == reply.get("generation").getAsLong());
            }
            if (drift[0]) throw new ConcurrentModificationException();
            if (call != null) diagnose(op, selected[0], string(body, "requestId"), authorize, call, reply);
            authorize.run();
            return reply;
        } catch (ConcurrentModificationException stale) {
            if (!committed || drift[0]) rejected(op, id, "STALE");
            throw stale;
        } catch (IllegalStateException | IllegalArgumentException | NoSuchElementException failure) {
            if (!committed) rejected(op, id, "REJECTED");
            throw failure;
        } finally {
            if (call != null) {
                call.cancel();
                calls.remove(id, call);
            }
        }
    }

    private static void summary(State s, JsonObject reply) {
        reply.addProperty("revision", s.revision);
        reply.addProperty("generation", s.generation);
        reply.addProperty("active", s.active);
        reply.remove("activeItem");
        if (s.active != null) reply.add("activeItem", s.get(s.active).view(true));
    }

    private Entry command(State s, String op, String id, JsonObject b, JsonObject reply, AiTransport call) {
        if (op.equals("usage") || op.equals("usage-update")) {
            if (op.equals("usage-update")) {
                var requested = s.usage.update(b);
                if ((requested.adaptive || requested.passes != 1)
                        && (requested.adaptive != s.usage.adaptive || requested.passes != s.usage.passes))
                    throw new IllegalArgumentException();
                if (requested.authorized && !s.eligible()) throw new IllegalStateException();
                s.usageRevision = s.revision + 1;
                s.usage = requested;
                s.consent = requested.authorized ? s.boundary(registry != null) : null;
            } else exact(b);
            reply.addProperty("sharingEligible",s.eligible());
            reply.add("usage", JSON.toJsonTree(s.usage));
            // Preserve a legacy value even when clients would round it up to 0.95.
            if (!s.usage.validThreshold())
                reply.addProperty("legacyThreshold",s.usage.confidenceThreshold.toString());
            reply.addProperty("strategy", "B");
            reply.addProperty("effective", false);
            reply.addProperty("adaptiveAvailable", false);
            return null;
        }
        if (op.equals("presets") || op.equals("fields")) {
            exact(b);
            reply.addProperty("presetVersion", 1);
            if (op.equals("fields")) {
                var profile = AiPresets.get(id);
                var item = JSON.toJsonTree(profile).getAsJsonObject();
                item.add("required", JSON.toJsonTree(List.of("name", "preset", "endpoint", "model", "zone")));
                item.add("zones", JSON.toJsonTree(AiPresets.zones(id)));
                item.addProperty("credentialRequired", profile.implemented() && !AiPresets.zones(id).contains("private"));
                item.add("anonymousZones", JSON.toJsonTree(AiPresets.zones(id).stream()
                        .filter(zone -> !zone.equals("public")).toList()));
                reply.add("item", item);
            } else reply.add("items", JSON.toJsonTree(AiPresets.all()));
            return null;
        }
        if (op.equals("audit") || op.equals("list")) {
            page(s, b, reply, op.equals("audit"));
            return null;
        }
        if (op.equals("activate") || op.equals("deactivate")) return transition(s, b, op.equals("activate"));
        Entry e = op.equals("create") ? new Entry() : s.get(id);
        boolean active = e.id.equals(s.active);
        if ((op.equals("credential-intent") || op.equals("credential") || call != null)
                && !AiPresets.get(e.preset).implemented()) throw new IllegalStateException();
        if (e.anonymous && Set.of("credential-intent", "credential", "revoke", "duplicate").contains(op))
            throw new IllegalStateException();
        if (call != null) {
            reserve(s, e, b, op, call);
            return e;
        }
        if (active && !Set.of("get", "duplicate", "revoke").contains(op)) throw new IllegalStateException();
        switch (op) {
            case "get" -> exact(b);
            case "delete" -> {
                exact(b);
                if (calls.containsKey(id)) throw new IllegalStateException();
                s.entries.remove(id);
                return e;
            }
            case "revoke" -> {
                exact(b);
                if (active) s.select(null);
                e.clear();
                e.version++;
                return e;
            }
            case "credential-intent" -> {
                exact(b);
                store.custody().epoch();
                var policy = AiGrant.read(e.preset, e.endpoint, e.model, e.zone);
                if (policy.auth().equals("none")) throw new Validation("unsupported_auth");
                reply.addProperty("grant", policy.fingerprint());
                reply.addProperty("clientPasswordRequired", policy.clientStore() != null);
                return e;
            }
            case "credential" -> {
                var policy = AiGrant.read(e.preset, e.endpoint, e.model, e.zone);
                if (policy.auth().equals("none")) throw new Validation("unsupported_auth");
                if (policy.clientStore() == null) exact(b, "secret", "grant");
                else exact(b, "secret", "grant", "clientPassword");
                String secret = string(b, "secret");
                if (!secret.matches("[!-~]{1,2048}")) throw new IllegalArgumentException();
                String grant = policy.fingerprint();
                if (!grant.equals(string(b, "grant"))) throw new ConcurrentModificationException();
                e.clear();
                e.grant = grant;
                byte[] bytes = AiCredential.encode(secret, b.has("clientPassword") ? string(b, "clientPassword") : null);
                try {
                    if (policy.clientStore() != null) {
                        try (var credential = AiCredential.decode(bytes)) { credential.verifyIdentity(policy); }
                    }
                    e.envelope = store.custody().encrypt(e.binding(), bytes);
                    byte[] check = store.custody().decrypt(e.binding(), e.envelope);
                    try {
                        if (!Arrays.equals(bytes, check)) throw new IllegalStateException();
                    } finally { Arrays.fill(check, (byte) 0); }
                } finally { Arrays.fill(bytes, (byte) 0); }
                e.version++;
                return e;
            }
            case "duplicate", "create", "update" -> {
                if (op.equals("duplicate")) {
                    exact(b, "name");
                    Entry copy = new Entry();
                    copy.description = e.description;
                    copy.preset = e.preset;
                    copy.endpoint = e.endpoint;
                    copy.model = e.model;
                    copy.zone = e.zone;
                    e = copy;
                    active = false;
                } else {
                    var fields = b.deepCopy();
                    fields.remove("authentication");
                    fields.remove("allowInsecureHttp");
                    fields.remove("description");
                    exact(fields, "name", "preset", "endpoint", "model", "zone");
                    if (b.has("description")) {
                        String description = string(b, "description");
                        if (description.length() > 240 || description.chars().anyMatch(Character::isISOControl))
                            throw new IllegalArgumentException();
                        e.description = description;
                    }
                    if (op.equals("update")) {
                        e.clear();
                        e.version++;
                    }
                    e.preset = string(b, "preset");
                    e.endpoint = string(b, "endpoint");
                    e.model = string(b, "model");
                    e.zone = string(b, "zone");
                    configure(e, b);
                }
                e.name = string(b, "name");
                if (!e.name.matches("[A-Za-z0-9][A-Za-z0-9 ._-]{0,79}") || !e.name.equals(e.name.strip()))
                    throw new Validation("invalid_name");
                for (Entry other : s.entries.values())
                    if (other != e && other.name.equalsIgnoreCase(e.name)) throw new IllegalStateException();
                s.entries.put(e.id, e);
            }
            default -> throw new IllegalArgumentException();
        }
        reply.add("item", e.view(active));
        return e;
    }

    /** Only fixed field codes may cross the REST boundary. */
    static final class Validation extends IllegalArgumentException {
        Validation(String code) { super(code); }
    }

    private static void configure(Entry e, JsonObject b) {
        boolean http = e.endpoint.startsWith("http://");
        if (!AiPresets.modelId(e.model)) throw new Validation("invalid_model");
        if (http && (e.zone.equals("public") || !AiPresets.zones(e.preset).contains(e.zone)))
            throw new Validation("https_required");
        try { AiPresets.validate(e.preset, e.endpoint, e.model, e.zone); }
        catch (IllegalArgumentException invalid) { throw new Validation("invalid_endpoint"); }
        String mode = b.has("authentication") ? string(b, "authentication") : "credential";
        e.anonymous = mode.equals("none");
        if (http && !new JsonPrimitive(true).equals(b.get("allowInsecureHttp")))
            throw new Validation("http_authorization_required");
        if (!http && b.has("allowInsecureHttp") && !new JsonPrimitive(false).equals(b.get("allowInsecureHttp")))
            throw new Validation("invalid_endpoint");
        if (http && !e.anonymous) throw new Validation("http_credentials");
        if (!e.anonymous && !mode.equals("credential") || e.anonymous && e.zone.equals("public"))
            throw new Validation("unsupported_auth");
        if (!e.anonymous) return;
        String path = System.getProperty("karabakom.ai.grants");
        if (path == null || !java.nio.file.Files.isRegularFile(Path.of(path)))
            throw new Validation("policy_missing");
        AiGrant grant;
        try { grant = AiGrant.read(e.preset, e.endpoint, e.model, e.zone); }
        catch (IllegalArgumentException denied) { throw new Validation("destination_denied"); }
        if (!grant.auth().equals("none")) throw new Validation("unsupported_auth");
        e.grant = grant.fingerprint();
    }

    private Entry transition(State s, JsonObject b, boolean activate) {
        exact(b, "generation", "oldId", "oldVersion", "newId", "newVersion");
        if (number(b, "generation") != s.generation || !string(b, "oldId").equals(Objects.toString(s.active, ""))
                || number(b, "oldVersion") != s.activeVersion) throw new ConcurrentModificationException();
        String target = string(b, "newId");
        Entry old = s.entries.get(s.active);
        if (!activate) {
            if (!target.isEmpty() || number(b, "newVersion") != 0 || s.active == null)
                throw new IllegalArgumentException();
            s.select(null);
            return old;
        }
        Entry e = s.get(target);
        if (number(b, "newVersion") != e.version) throw new ConcurrentModificationException();
        if (e == old || e.blocked || !e.anonymous && e.envelope == null || e.verifiedAt <= 0)
            throw new IllegalStateException();
        var policy = AiGrant.read(e.preset, e.endpoint, e.model, e.zone);
        if (!policy.inferenceAllowed() || !policy.fingerprint().equals(e.grant)) throw new IllegalStateException();
        if (e.anonymous) {
            if (!e.semanticCapable(policy)) throw new IllegalStateException();
            s.select(e);
            return e;
        }
        byte[] bytes = store.custody().decrypt(e.binding(), e.envelope);
        try (var credential = AiCredential.decode(bytes)) {
            credential.verifyIdentity(policy);
        } finally { Arrays.fill(bytes, (byte) 0); }
        s.select(e);
        return e;
    }

    private void page(State s, JsonObject b, JsonObject reply, boolean audit) {
        if (!Set.of("offset", "limit", audit ? "id" : "search").containsAll(b.keySet()))
            throw new IllegalArgumentException();
        long offset = b.has("offset") ? number(b, "offset") : 0;
        long limit = b.has("limit") ? number(b, "limit") : 20;
        if (offset > Integer.MAX_VALUE || limit < 1 || limit > 100) throw new IllegalArgumentException();
        var items = new JsonArray();
        long total = s.sequence;
        if (audit) {
            String filter = b.has("id") ? string(b, "id") : null;
            for (long i = offset; i < Math.min(total, offset + limit); i++) {
                var event = JsonParser.parseString(store.aiEvent(i + 1)).getAsJsonObject();
                if (filter == null || event.has("id") && filter.equals(string(event, "id"))) items.add(event);
            }
        } else {
            String search = b.has("search") ? string(b, "search").toLowerCase(Locale.ROOT) : "";
            var sorted = s.entries.values().stream().filter(e -> e.name.toLowerCase(Locale.ROOT).contains(search))
                    .sorted(Comparator.comparing(e -> e.name, String.CASE_INSENSITIVE_ORDER)).toList();
            total = sorted.size();
            sorted.stream().skip(offset).limit(limit).forEach(e -> items.add(e.view(e.id.equals(s.active))));
        }
        reply.add("items", items);
        reply.addProperty("total", total);
    }

    private void reserve(State s, Entry e, JsonObject b, String op, AiTransport call) {
        exact(b, "requestId", "confirm");
        String request = string(b, "requestId");
        if (!UUID.fromString(request).toString().equals(request) || !b.get("confirm").equals(new JsonPrimitive(true)))
            throw new IllegalArgumentException();
        if (auditFailed || closed || e.blocked || e.grant == null || !e.policy().equals(e.grant)
                || now() < e.blockedUntil || calls.putIfAbsent(e.id, call) != null) throw new IllegalStateException();
        long today = now() / 86400;
        if (today < s.day) throw new IllegalStateException();
        if (s.day < today) {
            s.day = today;
            s.tests = s.inferences = 0;
        }
        if (++s.tests > 100 || (op.equals("inference") && ++s.inferences > 10)) throw new IllegalStateException();
        store.reserveAiRequest(request);
        s.pending.put(request, new Reservation(op, e));
    }

    private boolean current(State s, Entry pin, Runnable authorize) {
        try {
            authorize.run();
            Entry e = s.get(pin.id);
            return !closed && !auditFailed && !e.blocked && e.version == pin.version && e.policy().equals(pin.grant)
                    && (e.anonymous || store.custody().epoch() != null);
        } catch (RuntimeException denied) { return false; }
    }

    private void diagnose(String op, Entry pin, String request, Runnable authorize, AiTransport call, JsonObject reply) {
        AiTransport.Result result;
        try {
            byte[] secret = pin.anonymous ? new byte[0] : store.custody().decrypt(pin.binding(), pin.envelope);
            try {
                Thread monitor = Thread.startVirtualThread(() -> {
                    try {
                        while (!closed) {
                            Thread.sleep(500);
                            authorize.run();
                            if (!pin.policy().equals(pin.grant)) break;
                        }
                        call.cancel();
                    } catch (InterruptedException done) {
                        Thread.currentThread().interrupt();
                    } catch (RuntimeException revoked) { call.cancel(); }
                });
                try {
                    result = call.run(op, pin.preset, pin.endpoint, pin.model, pin.zone, pin.grant, secret, () -> {
                        store.aiWrite(raw -> {
                            if (!current(read(raw), pin, authorize)) throw new IllegalStateException();
                            return raw;
                        });
                        return true;
                    });
                } finally { monitor.interrupt(); }
            } finally { Arrays.fill(secret, (byte) 0); }
        } catch (RuntimeException failure) {
            result = new AiTransport.Result("UNAVAILABLE", List.of());
        }
        var completed = result;
        try {
            store.aiWrite(raw -> {
                State s = read(raw);
                if (s.entries.containsKey(pin.id)) observePolicy(s, s.get(pin.id));
                boolean valid = current(s, pin, authorize);
                String outcome = valid ? completed.outcome() : "STALE";
                if (valid) {
                    Entry e = s.get(pin.id);
                    boolean verified = e.verifiedAt > 0;
                    if (outcome.equals("OK") && op.equals("inference")) e.verifiedAt = now();
                    if (outcome.equals("AUTHENTICATION") || op.equals("inference") && outcome.equals("PROTOCOL"))
                        e.verifiedAt = 0;
                    if (verified != (e.verifiedAt > 0)) s.revision++;
                    if (Set.of("OK", "TLS_ONLY").contains(outcome)) e.failures = 0;
                    else if (++e.failures >= 5) e.blockedUntil = now() + 60;
                    reply.add("models", JSON.toJsonTree(completed.models()));
                    if (completed.responseModel() != null) reply.addProperty("responseModel", completed.responseModel());
                    if (completed.inputTokens() != null) reply.addProperty("inputTokens", completed.inputTokens());
                    if (completed.outputTokens() != null) reply.addProperty("outputTokens", completed.outputTokens());
                }
                reply.addProperty("outcome", outcome);
                s.pending.remove(request);
                summary(s, reply);
                audit(s, op, pin, s.active, outcome, request, completed);
                return persist(s);
            });
        } catch (RuntimeException failure) {
            auditFailed = true;
            throw new IllegalStateException();
        }
    }

    private static void exact(JsonObject body, String... names) {
        if (!body.keySet().equals(Set.of(names))) throw new IllegalArgumentException();
    }

    private static String string(JsonObject body, String key) {
        if (!body.has(key) || !body.get(key).isJsonPrimitive()) throw new IllegalArgumentException();
        var value = body.get(key).getAsJsonPrimitive();
        if (!value.isString()) throw new IllegalArgumentException();
        return value.getAsString();
    }

    private static long number(JsonObject body, String key) {
        if (!body.has(key) || !body.get(key).isJsonPrimitive()) throw new IllegalArgumentException();
        var value = body.get(key).getAsJsonPrimitive();
        if (!value.isNumber() || !value.toString().matches("0|[1-9][0-9]{0,17}")) throw new IllegalArgumentException();
        return value.getAsLong();
    }

    @Override public void close() {
        closed = true;
        calls.values().forEach(AiTransport::cancel);
        semanticCalls.values().forEach(AiTransport::cancel);
        stopWorker();
    }
}
