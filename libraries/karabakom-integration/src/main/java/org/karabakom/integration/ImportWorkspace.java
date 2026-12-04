// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;

/** Private application service composed by the trusted installation host from its
 * existing verifier and store. Owns no connections, workers or reasoning sessions. */
public final class ImportWorkspace {
    private static final Gson JSON = new Gson();
    private final ImportStorage storage;
    private final ResourceServer security;

    private final Map<IntegrationAdapter.Identity, IntegrationAdapter> adapters;
    private final Map<UUID, Assignment> assignments;

    /** Trusted host binding between one approved configuration and an installation provider. */
    public record Assignment(String provider, Source source) {
        public Assignment { Objects.requireNonNull(provider); Objects.requireNonNull(source); }
    }

    /** Attach a workspace to installation-owned services. */
    public ImportWorkspace(ImportStorage storage, ResourceServer security, List<Assignment> assignments,
                           List<IntegrationAdapter> compiledAdapters) {
        this.adapters = compiledAdapters.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                IntegrationAdapter::identity, adapter -> adapter));
        this.assignments = assignments.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                entry -> entry.source().id(), entry -> entry));
        this.storage = Objects.requireNonNull(storage);
        this.security = Objects.requireNonNull(security);
    }

    /** Immutable configuration reference under one installation and verified owner. */
    public record Source(UUID id, String configuration, IntegrationAdapter.Format format, IntegrationAdapter.Identity adapter) {
        public Source {
            Objects.requireNonNull(id); Objects.requireNonNull(format); Objects.requireNonNull(adapter);
            configuration = IntegrationAdapter.token(configuration);
        }
    }

    /** Immutable private revision bound to the first successful input. Timestamps are ISO UTC.
     * The revision digest covers configuration, translator and normalized result. */
    public record Draft(Source source, String revision, String contentFingerprint,
                        IntegrationAdapter.Identity adapter, String recorded, IntegrationAdapter.Result result) {}

    /** Establish the source under the authenticated grant or return its original creation time. */
    public Instant create(Principal actor, Source source) {
        var grant = owner(actor, Operation.IMPORT_WRITE, source.id());
        grant.get();
        requireConfiguration(source);
        return Instant.parse(storage.createSource(grant, source.id(), JSON.toJson(source)));
    }

    /** Normalize before entering the writer. A rejected candidate never advances the head. */
    public Draft submit(Principal actor, Source source, String expected, UUID attempt, String document) {
        Objects.requireNonNull(attempt);
        var grant = owner(actor, Operation.IMPORT_WRITE, source.id());
        grant.get();
        requireConfiguration(source);
        if (document == null || document.length() > 65536
                || !StandardCharsets.UTF_8.newEncoder().canEncode(document)) throw new IllegalArgumentException("INVALID_DOCUMENT");
        var adapter = adapters.get(source.adapter());
        if (adapter == null) throw new IllegalStateException("ADAPTER_UNAVAILABLE");
        var result = adapter.formats().contains(source.format()) ? adapter.normalize(source.format(), document)
                : new IntegrationAdapter.Result(null, List.of(new IntegrationAdapter.Diagnostic(
                        IntegrationAdapter.Severity.UNSUPPORTED, "UNSUPPORTED_FORMAT", "source", false)));

        var identity = adapter.identity();
        String content = digest(document);
        String revision = result.candidate() == null ? null : digest(JSON.toJson(List.of("v1", source, identity, result)));
        var receipt = new Receipt(attempt, actor.client(), source, content, identity, revision, result.diagnostics());
        var draft = new Draft(source, revision, content, identity, Instant.now().toString(), result);
        String stored = storage.recordAttempt(grant, source.id(), JSON.toJson(source), expected,
                revision, JSON.toJson(draft), attempt, JSON.toJson(receipt));
        if (revision == null) throw new Rejected(result.diagnostics());
        return JSON.fromJson(stored, Draft.class);
    }

    /** One immutable attempt records its actor, content digest and outcome, including rejected inputs. */
    public record Receipt(UUID attempt, String client, Source source, String contentFingerprint,
                          IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics,
                          SecureAcquisition.Acquisition acquisition) {
        /** Normalization receipts written before acquisition evidence was introduced retain their original form. */
        public Receipt(UUID attempt, String client, Source source, String contentFingerprint,
                       IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics) {
            this(attempt, client, source, contentFingerprint, adapter, revision, diagnostics, null);
        }
        public Receipt { diagnostics = List.copyOf(diagnostics); }
    }

    void requireAcquisitionOwner(Principal actor, UUID source) {
        owner(actor, Operation.IMPORT_WRITE, source).get();
    }

    void authorizeAcquisition(Principal actor, Source source) {
        var grant = owner(actor, Operation.IMPORT_WRITE, source.id());
        grant.get();
        requireConfiguration(source);
        storage.requireConfiguration(grant, source.id(), JSON.toJson(source));
    }

    void requireUnusedAttempt(Principal actor, Source source, UUID attempt) {
        try {
            storage.readReceipt(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), attempt);
        } catch (java.util.NoSuchElementException missing) { return; }
        throw new IllegalStateException("ATTEMPT_USED");
    }

    void recordAcquisition(Principal actor, Source source, UUID attempt, SecureAcquisition.Acquisition evidence) {
        var receipt = new Receipt(attempt, actor.client(), source, evidence.evidence().sha256(),
                source.adapter(), null, List.of(), evidence);
        storage.recordAttempt(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), JSON.toJson(source),
                null, null, "", attempt, JSON.toJson(receipt));
    }

    /** Inspect the private normalization outcome using the current source assignment. */
    public Receipt receipt(Principal actor, UUID source, UUID attempt) {
        return JSON.fromJson(storage.readReceipt(owner(actor, Operation.IMPORT_READ, source), source, attempt), Receipt.class);
    }

    private void requireConfiguration(Source source) {
        if (!assignments.get(source.id()).source().equals(source)) throw new IllegalStateException("SOURCE_CONFLICT");
    }

    /** Report bounded structured findings without echoing the rejected document. */
    public static final class Rejected extends IllegalArgumentException {
        private final List<IntegrationAdapter.Diagnostic> diagnostics;
        private Rejected(List<IntegrationAdapter.Diagnostic> diagnostics) {
            super("NORMALIZATION_REJECTED");
            this.diagnostics = diagnostics;
        }
        /** Source-local findings supplied by the compiled adapter. */
        public List<IntegrationAdapter.Diagnostic> diagnostics() { return diagnostics; }
    }

    /** Inspect creation time and the last committed revision after restart. */
    public ImportStorage.SourceState state(Principal actor, UUID source) {
        return storage.sourceState(owner(actor, Operation.IMPORT_READ, source), source);
    }

    /** Resolve an immutable draft through the current owner grant. */
    public Draft read(Principal actor, UUID source, String revision) {
        return JSON.fromJson(storage.readDraft(owner(actor, Operation.IMPORT_READ, source), source, revision), Draft.class);
    }

    private Supplier<String> owner(Principal actor, Operation operation, UUID source) {
        UUID correlation = UUID.randomUUID();
        return () -> {
            String provider = security.provider(actor, operation, correlation)
                    .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
            Assignment assignment = assignments.get(source);
            if (assignment == null || !assignment.provider().equals(provider)) {
                security.admissionEvent(correlation, ResourceServer.AdmissionEvent.LOCAL_GRANT_DENIED, actor);
                throw new SecurityException("RESOURCE_DENIED");
            }
            return JSON.toJson(List.of(actor.issuer(), provider));
        };
    }

    private static String digest(String document) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(document.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
}
