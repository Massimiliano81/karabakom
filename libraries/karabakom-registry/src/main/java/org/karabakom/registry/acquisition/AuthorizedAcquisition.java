// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry.acquisition;

import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.karabakom.integration.AcquisitionAuthority;
import org.karabakom.integration.AcquisitionReceipt;
import org.karabakom.integration.ContractSource;
import org.karabakom.integration.SecureAcquisition;
import org.karabakom.integration.StructuredSchemaSupplement;
import org.karabakom.integration.NormalizedTechnicalContract;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;

/** Installation-owned acquisition authorization and immutable original-byte retention.
 * Source configuration and provider ownership are checked at each protected operation. */
public final class AuthorizedAcquisition implements AcquisitionAuthority {
    private static final Gson JSON = new Gson();
    private final ImportStorage storage;
    private final ResourceServer security;
    private final Map<UUID, Assignment> assignments;

    /** Trusted association between a provider and its approved acquisition source. */
    public record Assignment(String provider, ContractSource source) {
        public Assignment { Objects.requireNonNull(provider); Objects.requireNonNull(source); }
    }

    private record SupplementReceipt(UUID source, String provider, UUID originalAttempt,
            String originalDigest, String cardRevision, String skillId, String supplementDigest) {}

    /** Retain one owner-declared schema under the exact original Agent Card revision. */
    public NormalizedTechnicalContract supplement(Principal actor, ContractSource source, UUID originalAttempt,
            String cardRevision, String skillId, UUID supplementAttempt, byte[] bytes) {
        if (!List.of("a2a", "mcp").contains(source.format().sourceType()) || originalAttempt.equals(supplementAttempt))
            throw new IllegalArgumentException("UNSUPPORTED_SUPPLEMENT");
        authorizeConfiguredSource(actor, source);
        if (!actor.client().equals(originalReceipt(actor, source.id(), originalAttempt).client()))
            throw new SecurityException("RESOURCE_DENIED");
        byte[] card = originalEvidence(actor, source.id(), originalAttempt);
        var originalMetadata = adapter(source).normalizeContract(source, cardRevision, card).technical();
        var retainedRevision = revision(source, originalMetadata);
        if (!cardRevision.equals(retainedRevision)) throw new IllegalArgumentException("CARD_REVISION_MISMATCH");
        var normalized = StructuredSchemaSupplement.normalize(source, cardRevision, card, skillId, bytes);
        String provider = security.provider(actor, Operation.IMPORT_WRITE, UUID.randomUUID())
                .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
        var proof = new SupplementReceipt(source.id(), provider, originalAttempt,
                normalized.documentDigest(), cardRevision, skillId,
                sha256(bytes));
        storage.recordSupplement(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), JSON.toJson(source),
                originalAttempt, proof.originalDigest(), supplementAttempt, JSON.toJson(proof),
                proof.supplementDigest(), bytes);
        return normalized;
    }

    /** Reconstruct the technical result from both separately retained immutable documents. */
    NormalizedTechnicalContract supplemented(Principal actor, ContractSource source, UUID supplementAttempt) {
        requireConfiguration(source);
        var grant = owner(actor, Operation.IMPORT_READ, source.id());
        storage.requireConfiguration(grant, source.id(), JSON.toJson(source));
        var proof = JSON.fromJson(storage.readReceipt(grant, source.id(), supplementAttempt), SupplementReceipt.class);
        if (!source.id().equals(proof.source()) || !grant.get().equals(JSON.toJson(List.of(actor.issuer(), proof.provider()))))
            throw new SecurityException("RESOURCE_DENIED");
        byte[] card = originalEvidence(actor, source.id(), proof.originalAttempt());
        if (!proof.originalDigest().equals(sha256(card)))
            throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        var metadata = adapter(source).normalizeContract(source, proof.cardRevision(), card).technical();
        if (!proof.cardRevision().equals(revision(source, metadata)))
            throw new IllegalStateException("CARD_REVISION_MISMATCH");
        byte[] supplement = storage.readEvidence(grant, source.id(), supplementAttempt, proof.supplementDigest());
        return StructuredSchemaSupplement.normalize(source, proof.cardRevision(), card, proof.skillId(), supplement);
    }

    /** Reconstruct every applicable retained skill supplement for one exact card attempt. */
    public NormalizedTechnicalContract supplementedCard(Principal actor, ContractSource source,
            UUID originalAttempt, String cardRevision) {
        requireConfiguration(source);
        var grant = owner(actor, Operation.IMPORT_READ, source.id());
        storage.requireConfiguration(grant, source.id(), JSON.toJson(source));
        byte[] card = originalEvidence(actor, source.id(), originalAttempt);
        var metadata = adapter(source).normalizeContract(source, cardRevision, card).technical();
        if (!cardRevision.equals(revision(source, metadata)))
            throw new IllegalArgumentException("CARD_REVISION_MISMATCH");
        var supplements = new java.util.TreeMap<String, byte[]>();
        for (UUID attempt : storage.effectiveSupplements(grant, source.id(), originalAttempt)) {
            var proof = JSON.fromJson(storage.readReceipt(grant, source.id(), attempt), SupplementReceipt.class);
            if (!source.id().equals(proof.source()) || !originalAttempt.equals(proof.originalAttempt())
                    || !sha256(card).equals(proof.originalDigest()) || !cardRevision.equals(proof.cardRevision()))
                continue;
            if (!grant.get().equals(JSON.toJson(List.of(actor.issuer(), proof.provider()))))
                throw new SecurityException("RESOURCE_DENIED");
            byte[] evidence = storage.readEvidence(grant, source.id(), attempt, proof.supplementDigest());
            byte[] previous = supplements.putIfAbsent(proof.skillId(), evidence);
            if (previous != null && !java.util.Arrays.equals(previous, evidence))
                throw new IllegalStateException("AMBIGUOUS_SKILL_SUPPLEMENT");
        }
        return StructuredSchemaSupplement.normalizeAll(source, cardRevision, card, supplements);
    }

    /** Reconstruct an acquired card under a live, source-bound importer grant for publication checks. */
    public NormalizedTechnicalContract supplementedCard(Supplier<String> grant, ContractSource source,
            UUID originalAttempt, String cardRevision, String originalDigest) {
        requireConfiguration(source);
        storage.requireConfiguration(grant, source.id(), JSON.toJson(source));
        byte[] card = storage.readEvidence(grant, source.id(), originalAttempt, originalDigest);
        if (!sha256(card).equals(originalDigest)) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        var metadata = adapter(source).normalizeContract(source, cardRevision, card).technical();
        if (!cardRevision.equals(revision(source, metadata)))
            throw new IllegalStateException("CARD_REVISION_MISMATCH");
        var identity = com.google.gson.JsonParser.parseString(grant.get()).getAsJsonArray();
        if (identity.size() != 2) throw new SecurityException("RESOURCE_DENIED");
        var supplements = new java.util.TreeMap<String, byte[]>();
        for (UUID attempt : storage.effectiveSupplements(grant, source.id(), originalAttempt)) {
            var proof = JSON.fromJson(storage.readReceipt(grant, source.id(), attempt), SupplementReceipt.class);
            if (!source.id().equals(proof.source()) || !originalAttempt.equals(proof.originalAttempt())
                    || !originalDigest.equals(proof.originalDigest()) || !cardRevision.equals(proof.cardRevision()))
                continue;
            if (!identity.get(1).getAsString().equals(proof.provider()))
                throw new SecurityException("RESOURCE_DENIED");
            byte[] evidence = storage.readEvidence(grant, source.id(), attempt, proof.supplementDigest());
            byte[] previous = supplements.putIfAbsent(proof.skillId(), evidence);
            if (previous != null && !java.util.Arrays.equals(previous, evidence))
                throw new IllegalStateException("AMBIGUOUS_SKILL_SUPPLEMENT");
        }
        return StructuredSchemaSupplement.normalizeAll(source, cardRevision, card, supplements);
    }

    private static String sha256(byte[] bytes) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static org.karabakom.integration.IntegrationAdapter adapter(ContractSource source) {
        return "mcp".equals(source.format().sourceType())
                ? new org.karabakom.integration.McpCatalogAdapter()
                : new org.karabakom.integration.A2aCardAdapter();
    }

    private static String revision(ContractSource source, org.karabakom.integration.TechnicalMetadata metadata) {
        return "mcp".equals(source.format().sourceType()) ? source.format().version()
                : com.google.gson.JsonParser.parseString(metadata.contractJson())
                        .getAsJsonObject().get("agentVersion").getAsString();
    }

    /** Bind existing storage and authorization services to approved source assignments. */
    public AuthorizedAcquisition(ImportStorage storage, ResourceServer security, List<Assignment> assignments) {
        this.storage = Objects.requireNonNull(storage);
        this.security = Objects.requireNonNull(security);
        this.assignments = assignments.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                entry -> entry.source().id(), entry -> entry));
    }

    @Override public void requireAcquisitionOwner(Principal actor, UUID source) {
        owner(actor, Operation.IMPORT_WRITE, source).get();
    }

    @Override public void authorizeConfiguredSource(Principal actor, ContractSource source) {
        var grant = owner(actor, Operation.IMPORT_WRITE, source.id());
        grant.get();
        requireConfiguration(source);
        storage.requireConfiguration(grant, source.id(), JSON.toJson(source));
    }

    @Override public void requireUnusedAttempt(Principal actor, ContractSource source, UUID attempt) {
        try {
            storage.readReceipt(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), attempt);
        } catch (java.util.NoSuchElementException missing) { return; }
        throw new IllegalStateException("ATTEMPT_USED");
    }

    @Override public void recordAcquisition(Principal actor, ContractSource source, UUID attempt,
            SecureAcquisition.Acquisition evidence, byte[] bytes) {
        recordAcquisition(actor, source, attempt, evidence, bytes, null);
    }

    /** Retain a bounded MCP catalog with the exact immutable attempts that supplied its pages. */
    public void recordCatalog(Principal actor, ContractSource source, UUID attempt, byte[] bytes,
            Map<String,UUID> pages) {
        if (!"mcp".equals(source.format().sourceType()) || pages == null || pages.size() < 2
                || pages.size() > 9 || !pages.containsKey("discover") || !pages.containsKey("page0"))
            throw new IllegalArgumentException("INCOMPLETE_CATALOG");
        var catalog = com.google.gson.JsonParser.parseString(new String(bytes,
                java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        if (!catalog.keySet().equals(pages.keySet()))
            throw new IllegalArgumentException("INCOMPLETE_CATALOG");
        for (var entry : pages.entrySet()) {
            var proof = JSON.fromJson(storage.readReceipt(owner(actor, Operation.IMPORT_READ, source.id()),
                    source.id(), entry.getValue()), AcquisitionReceipt.class);
            if (!source.equals(proof.source()) || proof.acquisition() == null
                    || !proof.acquisition().operation().equals(entry.getKey().equals("discover")
                            ? "MCP_server/discover" : "MCP_tools/list"))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            if (!java.util.Arrays.equals(originalEvidence(actor, source.id(), entry.getValue()),
                    catalog.get(entry.getKey()).getAsString()
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        }
        var evidence = new SecureAcquisition.Evidence("catalog", 0, "application/json",
                bytes.length, bytes.length, sha256(bytes));
        recordAcquisition(actor, source, attempt,
                new SecureAcquisition.Acquisition("MCP_CATALOG", java.time.Instant.now().toString(), evidence),
                bytes, pages);
    }

    private void recordAcquisition(Principal actor, ContractSource source, UUID attempt,
            SecureAcquisition.Acquisition evidence, byte[] bytes, Map<String,UUID> pages) {
        var receipt = new AcquisitionReceipt(attempt, actor.client(), source, evidence.evidence().sha256(),
                source.adapter(), null, List.of(), evidence, null, pages, true);
        if (bytes.length != evidence.evidence().bytes()) throw new IllegalArgumentException("EVIDENCE_INTEGRITY_FAILURE");
        storage.recordAcquisition(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), JSON.toJson(source),
                attempt, JSON.toJson(receipt), evidence.evidence().sha256(), bytes);
    }

    /** Read original evidence under the current owner grant, checking receipt integrity. */
    public byte[] originalEvidence(Principal actor, UUID source, UUID attempt) {
        var grant = owner(actor, Operation.IMPORT_READ, source);
        AcquisitionReceipt proof = originalReceipt(actor, source, attempt);
        try { return storage.readEvidence(grant, source, attempt, proof.contentFingerprint()); }
        catch (java.util.NoSuchElementException unavailable) {
            if (proof.originalRetained()) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            throw unavailable;
        }
    }

    /** Read the immutable receipt with the same live owner check as original bytes. */
    public AcquisitionReceipt originalReceipt(Principal actor, UUID source, UUID attempt) {
        var grant = owner(actor, Operation.IMPORT_READ, source);
        AcquisitionReceipt proof = JSON.fromJson(storage.readReceipt(grant, source, attempt), AcquisitionReceipt.class);
        if (proof.acquisition() == null || !source.equals(proof.source().id())
                || !proof.contentFingerprint().equals(proof.acquisition().evidence().sha256()))
            throw new SecurityException("RESOURCE_DENIED");
        return proof;
    }

    /** Recheck receipt provenance, exact bytes and MCP page membership during later qualification. */
    public byte[] verifiedOriginal(Supplier<String> grant, ContractSource source, UUID attempt,
            String expectedDigest) {
        storage.requireConfiguration(grant, source.id(), JSON.toJson(source));
        AcquisitionReceipt proof = JSON.fromJson(storage.readReceipt(grant, source.id(), attempt),
                AcquisitionReceipt.class);
        if (proof == null || !source.equals(proof.source()) || proof.acquisition() == null
                || !expectedDigest.equals(proof.contentFingerprint())
                || !expectedDigest.equals(proof.acquisition().evidence().sha256()))
            throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        String operation = proof.acquisition().operation();
        if (!Set.of("SUPPLIED_DOCUMENT", "METADATA_GET", "MCP_CATALOG").contains(operation)
                || "MCP_CATALOG".equals(operation) != "mcp".equals(source.format().sourceType())
                        && !"SUPPLIED_DOCUMENT".equals(operation))
            throw new IllegalStateException("ACQUISITION_PROVENANCE_MISMATCH");
        byte[] bytes = storage.readEvidence(grant, source.id(), attempt, expectedDigest);
        if (!expectedDigest.equals(sha256(bytes))) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
        if ("MCP_CATALOG".equals(operation)) {
            if (proof.acquisitionAttempts() == null || proof.acquisitionAttempts().size() < 2
                    || proof.acquisitionAttempts().size() > 9)
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            var catalog = com.google.gson.JsonParser.parseString(new String(bytes,
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if (!catalog.keySet().equals(proof.acquisitionAttempts().keySet()))
                throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            for (var entry : proof.acquisitionAttempts().entrySet()) {
                var member = JSON.fromJson(storage.readReceipt(grant, source.id(), entry.getValue()),
                        AcquisitionReceipt.class);
                if (!source.equals(member.source()) || member.acquisition() == null
                        || !member.acquisition().operation().equals(entry.getKey().equals("discover")
                                ? "MCP_server/discover" : "MCP_tools/list"))
                    throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
                byte[] original = storage.readEvidence(grant, source.id(), entry.getValue(),
                        member.contentFingerprint());
                if (!member.contentFingerprint().equals(sha256(original))
                        || !java.util.Arrays.equals(original,
                                catalog.get(entry.getKey()).getAsString()
                                        .getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            }
        }
        return bytes;
    }

    /** Verify that the exact approved configuration is still installed. */
    public void requireConfiguration(ContractSource source) {
        Assignment assignment = assignments.get(source.id());
        if (assignment == null || !assignment.source().equals(source)) throw new IllegalStateException("SOURCE_CONFLICT");
    }

    /** Obtain a rechecked storage grant for one source. */
    public Supplier<String> owner(Principal actor, Operation operation, UUID source) {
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
}
