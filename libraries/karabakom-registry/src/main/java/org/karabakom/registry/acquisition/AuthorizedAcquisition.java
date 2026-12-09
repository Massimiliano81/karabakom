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
