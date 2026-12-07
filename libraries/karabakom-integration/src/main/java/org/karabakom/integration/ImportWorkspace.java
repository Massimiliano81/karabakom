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
        this.mappings = new SemanticMappingService(this, storage);
        this.clarifications = new ClarificationService(this, storage);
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
        if (adapter instanceof OpenApiAdapter || adapter instanceof McpCatalogAdapter || adapter instanceof A2aCardAdapter)
            throw new SecurityException("ACQUISITION_REQUIRED");
        var result = adapter.formats().contains(source.format()) ? adapter.normalize(source.format(), document)
                : new IntegrationAdapter.Result(null, List.of(new IntegrationAdapter.Diagnostic(
                        IntegrationAdapter.Severity.UNSUPPORTED, "UNSUPPORTED_FORMAT", "source", false)));

        return persist(actor,source,expected,attempt,grant,adapter,result,digest(document));
    }

    /** Normalize previously acquired bundle members under their original source. Receipts
     * authenticate the exact bytes before parsing. All work precedes the writer transaction. */
    public Draft submitAcquired(Principal actor, Source source, String expected, UUID attempt,
                                String root, Map<String,UUID> acquisitions,
                                Map<String,SecureAcquisition.Document> documents) {
        Objects.requireNonNull(attempt);
        authorizeConfiguredSource(actor,source);
        var adapter = adapters.get(source.adapter());
        if (!(adapter instanceof OpenApiAdapter || adapter instanceof McpCatalogAdapter || adapter instanceof A2aCardAdapter))
            throw new IllegalStateException("ADAPTER_UNAVAILABLE");
        if (documents.size()>9 || !documents.containsKey(root) || !documents.keySet().equals(acquisitions.keySet()))
            throw new IllegalArgumentException("INVALID_BUNDLE");
        if (adapter instanceof A2aCardAdapter && (documents.size()!=1 || !root.equals("card")))
            throw new IllegalArgumentException("INVALID_BUNDLE");
        if (!submissionSlots.tryAcquire()) throw new IllegalStateException("PARSER_BUSY");
        try {
            return normalizeAcquired(actor,source,expected,attempt,root,Map.copyOf(acquisitions),Map.copyOf(documents),adapter);
        } finally { submissionSlots.release(); }
    }

    private final java.util.concurrent.Semaphore submissionSlots = new java.util.concurrent.Semaphore(4);

    private Draft normalizeAcquired(Principal actor, Source source, String expected, UUID attempt, String root,
                                    Map<String,UUID> acquisitions, Map<String,SecureAcquisition.Document> documents,
                                    IntegrationAdapter adapter) {
        var inputs = new java.util.TreeMap<String,String>();
        var fingerprints = new java.util.TreeMap<String,String>();
        var mcpRequests = new java.util.TreeMap<String,String>();
        boolean invalidUnicode=false;
        int total=0;
        for (var entry : documents.entrySet()) {
            var id = entry.getKey();
            if (OpenApiAdapter.sensitiveIdentifier(id) || !id.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,63}") || id.contains(".."))
                throw new IllegalArgumentException("INVALID_DOCUMENT_ID");
            var proof = JSON.fromJson(storage.readReceipt(owner(actor,Operation.IMPORT_WRITE,source.id()),
                    source.id(),acquisitions.get(id)), Receipt.class);
            if (proof.acquisition()==null || !source.equals(proof.source())) throw new SecurityException("ACQUISITION_REQUIRED");
            if (adapter instanceof McpCatalogAdapter && !proof.acquisition().operation().equals(
                    id.equals("discover") ? "MCP_server/discover" : "MCP_tools/list"))
                throw new SecurityException("ACQUISITION_REQUIRED");
            if (adapter instanceof A2aCardAdapter && (!id.equals("card")
                    || !"METADATA_GET".equals(proof.acquisition().operation())
                    || !"application/json".equals(proof.acquisition().evidence().media())))
                throw new SecurityException("ACQUISITION_REQUIRED");
            if (adapter instanceof McpCatalogAdapter)
                mcpRequests.put(id,proof.acquisition().requestFingerprint()==null ? "" : proof.acquisition().requestFingerprint());
            int size=entry.getValue().evidence().bytes();
            if (size>65536 || (total+=size)>131072) throw new IllegalArgumentException("BUNDLE_LIMIT");
            byte[] bytes = entry.getValue().bytes();
            String hash = OpenApiAdapter.fingerprint(bytes);
            if (!hash.equals(proof.contentFingerprint()))
                throw new SecurityException("ACQUISITION_REQUIRED");
            try {
                inputs.put(id,StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString());
            } catch (java.nio.charset.CharacterCodingException invalid) { invalidUnicode=true; }
            fingerprints.put(id,hash);
        }
        if (adapter instanceof McpCatalogAdapter && !invalidUnicode) {
            if (!root.equals("discover") || !mcpRequests.getOrDefault("discover","!").isEmpty()
                    || !mcpRequests.getOrDefault("page0","!").isEmpty())
                throw new SecurityException("ACQUISITION_REQUIRED");
            for (int page=1;page<documents.size()-1;page++) {
                String previous=inputs.get("page"+(page-1));
                if (previous==null) throw new SecurityException("ACQUISITION_REQUIRED");
                var prior=McpCatalogAdapter.result(previous);
                if (!prior.has("nextCursor") || prior.get("nextCursor").isJsonNull())
                    throw new SecurityException("ACQUISITION_REQUIRED");
                String expectedCursor=OpenApiAdapter.fingerprint(prior.get("nextCursor").getAsString()
                        .getBytes(StandardCharsets.UTF_8));
                if (!expectedCursor.equals(mcpRequests.get("page"+page)))
                    throw new SecurityException("ACQUISITION_REQUIRED");
            }
        }
        var result = invalidUnicode ? OpenApiAdapter.reject("INVALID_UNICODE")
                : adapter instanceof OpenApiAdapter openapi ? openapi.normalize(source.format(),root,inputs)
                : adapter instanceof McpCatalogAdapter mcp ? mcp.normalize(source.format(),root,inputs)
                : adapter.normalize(source.format(),inputs.get("card"));
        return persist(actor,source,expected,attempt,owner(actor,Operation.IMPORT_WRITE,source.id()),adapter,
                result,digest(JSON.toJson(List.of(root,fingerprints))),fingerprints,acquisitions);
    }

    private Draft persist(Principal actor, Source source, String expected, UUID attempt, Supplier<String> grant,
                          IntegrationAdapter adapter, IntegrationAdapter.Result result, String content) {
        return persist(actor,source,expected,attempt,grant,adapter,result,content,null,null);
    }

    private Draft persist(Principal actor, Source source, String expected, UUID attempt, Supplier<String> grant,
                          IntegrationAdapter adapter, IntegrationAdapter.Result result, String content, Map<String,String> members,
                          Map<String,UUID> acquisitionAttempts) {
        var identity = adapter.identity();
        String revision = result.candidate() == null ? null : digest(JSON.toJson(List.of("v1", source, identity, result)));
        var draft = new Draft(source, revision, content, identity, Instant.now().toString(), result);
        String payload = JSON.toJson(draft);
        if ((adapter instanceof OpenApiAdapter || adapter instanceof McpCatalogAdapter || adapter instanceof A2aCardAdapter)
                && payload.length() > 262144) {
            revision = null;
            result = OpenApiAdapter.reject("WORKSPACE_METADATA_LIMIT");
            payload = "";
        }
        var receipt = new Receipt(attempt, actor.client(), source, content, identity, revision,
                result.diagnostics(), null, members, acquisitionAttempts);
        String stored = storage.recordAttempt(grant, source.id(), JSON.toJson(source), expected,
                revision, payload, attempt, JSON.toJson(receipt));
        if (revision == null) throw new Rejected(result.diagnostics());
        return JSON.fromJson(stored, Draft.class);
    }

    /** One immutable attempt records its actor, content digest and outcome, including rejected inputs. */
    public record Receipt(UUID attempt, String client, Source source, String contentFingerprint,
                          IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics,
                          SecureAcquisition.Acquisition acquisition, Map<String,String> members, Map<String,UUID> acquisitionAttempts,
                          boolean originalRetained) {
        public Receipt(UUID attempt, String client, Source source, String contentFingerprint,
                       IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics,
                       SecureAcquisition.Acquisition acquisition, Map<String,String> members, Map<String,UUID> acquisitionAttempts) {
            this(attempt,client,source,contentFingerprint,adapter,revision,diagnostics,acquisition,members,acquisitionAttempts,false);
        }
        public Receipt(UUID attempt,String client,Source source,String contentFingerprint,IntegrationAdapter.Identity adapter,
                       String revision,List<IntegrationAdapter.Diagnostic> diagnostics,SecureAcquisition.Acquisition acquisition) {
            this(attempt,client,source,contentFingerprint,adapter,revision,diagnostics,acquisition,null,null);
        }
        /** Normalization receipts written before acquisition evidence was introduced retain their original form. */
        public Receipt(UUID attempt, String client, Source source, String contentFingerprint,
                       IntegrationAdapter.Identity adapter, String revision, List<IntegrationAdapter.Diagnostic> diagnostics) {
            this(attempt, client, source, contentFingerprint, adapter, revision, diagnostics, null);
        }
        public Receipt { diagnostics = List.copyOf(diagnostics); members = members == null ? null : java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(members));
            acquisitionAttempts = acquisitionAttempts == null ? null : java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(acquisitionAttempts));
        }
    }

    void requireAcquisitionOwner(Principal actor, UUID source) {
        owner(actor, Operation.IMPORT_WRITE, source).get();
    }

    void authorizeConfiguredSource(Principal actor, Source source) {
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

    void recordAcquisition(Principal actor, Source source, UUID attempt, SecureAcquisition.Acquisition evidence,
                           byte[] bytes) {
        var receipt = new Receipt(attempt, actor.client(), source, evidence.evidence().sha256(),
                source.adapter(), null, List.of(), evidence, null, null, true);
        if (bytes.length != evidence.evidence().bytes()) throw new IllegalArgumentException("EVIDENCE_INTEGRITY_FAILURE");
        storage.recordAcquisition(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), JSON.toJson(source),
                attempt, JSON.toJson(receipt), evidence.evidence().sha256(), bytes);
    }

    /** Inspect the private normalization outcome using the current source assignment. */
    public Receipt receipt(Principal actor, UUID source, UUID attempt) {
        return JSON.fromJson(storage.readReceipt(owner(actor, Operation.IMPORT_READ, source), source, attempt), Receipt.class);
    }

    /** Retrieve detached exact acquisition bytes under the current owner and source grant.
     * Historical digest-only receipts explicitly report unavailable original evidence. */
    public byte[] originalEvidence(Principal actor, UUID source, UUID attempt) {
        var grant = owner(actor, Operation.IMPORT_READ, source);
        Receipt proof = JSON.fromJson(storage.readReceipt(grant, source, attempt), Receipt.class);
        if (proof.acquisition() == null || !source.equals(proof.source().id())
                || !proof.contentFingerprint().equals(proof.acquisition().evidence().sha256()))
            throw new SecurityException("RESOURCE_DENIED");
        try { return storage.readEvidence(grant, source, attempt, proof.contentFingerprint()); }
        catch (java.util.NoSuchElementException unavailable) {
            if (proof.originalRetained()) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            throw unavailable;
        }
    }

    /** Resolve only a member pinned by a reviewed import intent. The caller supplies the
     * registry-validated live reviewer grant; no receipt ID is accepted from that reviewer. */
    byte[] reviewEvidence(org.karabakom.persistence.RegistrationInbox.ImportIntent intent, String member,
                          Runnable authorize) {
        Objects.requireNonNull(intent);
        Objects.requireNonNull(member);
        authorize.run();
        Source source = JSON.fromJson(intent.configuration(), Source.class);
        requireImportAssignment(intent.provider(), source);
        if (!source.id().equals(intent.source())) throw new SecurityException("RESOURCE_DENIED");
        var grant = (Supplier<String>) () -> {
            authorize.run();
            return JSON.toJson(List.of(intent.issuer(), intent.provider()));
        };
        Draft draft = JSON.fromJson(storage.readDraft(grant, intent.source(), intent.draft()), Draft.class);
        if (!source.equals(draft.source()) || !intent.draft().equals(draft.revision())
                || !intent.content().equals(draft.contentFingerprint()))
            throw new SecurityException("RESOURCE_DENIED");
        Receipt normalized = JSON.fromJson(storage.acquisitionBundle(grant, intent.source(), intent.draft()), Receipt.class);
        if (!source.equals(normalized.source()) || !intent.draft().equals(normalized.revision())
                || !intent.content().equals(normalized.contentFingerprint())
                || normalized.acquisitionAttempts() == null || normalized.members() == null
                || !normalized.acquisitionAttempts().containsKey(member)) throw new SecurityException("RESOURCE_DENIED");
        UUID attempt = normalized.acquisitionAttempts().get(member);
        Receipt proof = JSON.fromJson(storage.readReceipt(grant, intent.source(), attempt), Receipt.class);
        if (!source.equals(proof.source()) || proof.acquisition() == null
                || !proof.contentFingerprint().equals(proof.acquisition().evidence().sha256())
                || !proof.contentFingerprint().equals(normalized.members().get(member)))
            throw new SecurityException("RESOURCE_DENIED");
        try { return storage.readEvidence(grant, intent.source(), attempt, proof.contentFingerprint()); }
        catch (java.util.NoSuchElementException unavailable) {
            if (proof.originalRetained()) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            throw unavailable;
        }
    }

    void requireImportAssignment(String provider, Source source) {
        if (!new Assignment(provider,source).equals(assignments.get(source.id())))
            throw new SecurityException("RESOURCE_DENIED");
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

    /** Private candidate operations share the workspace's authorization and storage. */
    public SemanticMappingService mappings() { return mappings; }

    private final SemanticMappingService mappings;
    private final ClarificationService clarifications;

    /** Authorized questions and responses bound to this installation and private workspace. */
    public ClarificationService clarifications() { return clarifications; }

    void requireConceptRead(Principal actor) {
        security.consumerGrant(actor,"concepts:read",false,UUID.randomUUID());
    }

    boolean canReadCatalog(Principal actor, String namespace) {
        try {
            return security.consumerGrant(actor,"concepts:read",false,UUID.randomUUID())
                    .resources().contains(catalogGrant(namespace));
        } catch (SecurityException denied) { return false; }
    }

    void requireCatalogReadForConcept(Principal actor, String namespace) {
        if (!canReadCatalog(actor,namespace)) throw new SecurityException("RESOURCE_DENIED");
    }

    private static String catalogGrant(String namespace) {
        try {
            var bytes=java.security.MessageDigest.getInstance("SHA-256").digest(namespace.getBytes(StandardCharsets.UTF_8));
            return "urn:karabakom:catalog:namespace:"+HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    Supplier<String> owner(Principal actor, Operation operation, UUID source) {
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
