// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry.acquisition;

import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
        if (!"a2a".equals(source.format().sourceType()) || originalAttempt.equals(supplementAttempt))
            throw new IllegalArgumentException("UNSUPPORTED_SUPPLEMENT");
        authorizeConfiguredSource(actor, source);
        byte[] card = originalEvidence(actor, source.id(), originalAttempt);
        var cardMetadata = new org.karabakom.integration.A2aCardAdapter()
                .normalizeContract(source, cardRevision, card).technical();
        var retainedRevision = com.google.gson.JsonParser.parseString(cardMetadata.contractJson())
                .getAsJsonObject().get("agentVersion").getAsString();
        if (!cardRevision.equals(retainedRevision)) throw new IllegalArgumentException("CARD_REVISION_MISMATCH");
        var normalized = StructuredSchemaSupplement.normalize(source, cardRevision, card, skillId, bytes);
        String provider = security.provider(actor, Operation.IMPORT_WRITE, UUID.randomUUID())
                .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
        var proof = new SupplementReceipt(source.id(), provider, originalAttempt,
                normalized.documentDigest(), cardRevision, skillId,
                normalized.operations().stream().filter(op -> op.attributes().containsKey("supplementDigest"))
                        .findFirst().orElseThrow().attributes().get("supplementDigest"));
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
        var metadata = new org.karabakom.integration.A2aCardAdapter()
                .normalizeContract(source, proof.cardRevision(), card).technical();
        if (!proof.cardRevision().equals(com.google.gson.JsonParser.parseString(metadata.contractJson())
                .getAsJsonObject().get("agentVersion").getAsString()))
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
        var metadata = new org.karabakom.integration.A2aCardAdapter()
                .normalizeContract(source, cardRevision, card).technical();
        if (!cardRevision.equals(com.google.gson.JsonParser.parseString(metadata.contractJson())
                .getAsJsonObject().get("agentVersion").getAsString()))
            throw new IllegalArgumentException("CARD_REVISION_MISMATCH");
        var supplements = new java.util.TreeMap<String, byte[]>();
        for (UUID attempt : storage.supplementAttempts(grant, source.id(), originalAttempt)) {
            var proof = JSON.fromJson(storage.readReceipt(grant, source.id(), attempt), SupplementReceipt.class);
            if (!source.id().equals(proof.source()) || !originalAttempt.equals(proof.originalAttempt())
                    || !sha256(card).equals(proof.originalDigest()) || !cardRevision.equals(proof.cardRevision()))
                continue;
            if (!grant.get().equals(JSON.toJson(List.of(actor.issuer(), proof.provider()))))
                throw new SecurityException("RESOURCE_DENIED");
            byte[] evidence = storage.readEvidence(grant, source.id(), attempt, proof.supplementDigest());
            if (supplements.putIfAbsent(proof.skillId(), evidence) != null)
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
        var metadata = new org.karabakom.integration.A2aCardAdapter()
                .normalizeContract(source, cardRevision, card).technical();
        if (!cardRevision.equals(com.google.gson.JsonParser.parseString(metadata.contractJson())
                .getAsJsonObject().get("agentVersion").getAsString()))
            throw new IllegalStateException("CARD_REVISION_MISMATCH");
        var identity = com.google.gson.JsonParser.parseString(grant.get()).getAsJsonArray();
        if (identity.size() != 2) throw new SecurityException("RESOURCE_DENIED");
        var supplements = new java.util.TreeMap<String, byte[]>();
        for (UUID attempt : storage.supplementAttempts(grant, source.id(), originalAttempt)) {
            var proof = JSON.fromJson(storage.readReceipt(grant, source.id(), attempt), SupplementReceipt.class);
            if (!source.id().equals(proof.source()) || !originalAttempt.equals(proof.originalAttempt())
                    || !originalDigest.equals(proof.originalDigest()) || !cardRevision.equals(proof.cardRevision()))
                continue;
            if (!identity.get(1).getAsString().equals(proof.provider()))
                throw new SecurityException("RESOURCE_DENIED");
            byte[] evidence = storage.readEvidence(grant, source.id(), attempt, proof.supplementDigest());
            if (supplements.putIfAbsent(proof.skillId(), evidence) != null)
                throw new IllegalStateException("AMBIGUOUS_SKILL_SUPPLEMENT");
        }
        return StructuredSchemaSupplement.normalizeAll(source, cardRevision, card, supplements);
    }

    private static String sha256(byte[] bytes) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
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
        var receipt = new AcquisitionReceipt(attempt, actor.client(), source, evidence.evidence().sha256(),
                source.adapter(), null, List.of(), evidence, null, null, true);
        if (bytes.length != evidence.evidence().bytes()) throw new IllegalArgumentException("EVIDENCE_INTEGRITY_FAILURE");
        storage.recordAcquisition(owner(actor, Operation.IMPORT_WRITE, source.id()), source.id(), JSON.toJson(source),
                attempt, JSON.toJson(receipt), evidence.evidence().sha256(), bytes);
    }

    /** Read original evidence under the current owner grant, checking receipt integrity. */
    public byte[] originalEvidence(Principal actor, UUID source, UUID attempt) {
        var grant = owner(actor, Operation.IMPORT_READ, source);
        AcquisitionReceipt proof = JSON.fromJson(storage.readReceipt(grant, source, attempt), AcquisitionReceipt.class);
        if (proof.acquisition() == null || !source.equals(proof.source().id())
                || !proof.contentFingerprint().equals(proof.acquisition().evidence().sha256()))
            throw new SecurityException("RESOURCE_DENIED");
        try { return storage.readEvidence(grant, source, attempt, proof.contentFingerprint()); }
        catch (java.util.NoSuchElementException unavailable) {
            if (proof.originalRetained()) throw new IllegalStateException("EVIDENCE_INTEGRITY_FAILURE");
            throw unavailable;
        }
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
