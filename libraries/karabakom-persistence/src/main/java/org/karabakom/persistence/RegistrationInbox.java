// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;
import org.apache.jena.rdf.model.Model;

/** Trusted intake capability on the existing database owner. The caller derives effects
 * and authorizes private, request-local RDF before staging. Snapshot identity is checked
 * inside the same writer transaction as duplicate detection and receipt creation.
 * Pending packets never acquire enterprise graph membership. */
public interface RegistrationInbox {
    /** Stable provider namespace for authenticated intake. The configured owner is scoped
     * by issuer, independently of rotating workload credentials and runtime instances. */
    static String providerId(String issuer, String owner) {
        String material = "provider-v1:" + issuer.length() + ":" + issuer + owner.length() + ":" + owner;
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    /** Common immutable registration identity projected from Native or acquired intake. */
    record Envelope(UUID id, String issuer, String client, String subject, String provider,
            String origin, String source, String revision, String digest, String evidenceReference,
            String composition, String key, String fingerprint, String validation, String authorization) {}
    /** Resolve an admitted technical registration without copying its original evidence. */
    Optional<Envelope> envelope(UUID id);
    /** Authenticated technical intake, referring to immutable evidence held by the existing source store. */
    record TechnicalRegistration(String issuer, String client, String subject, String provider,
            String origin, UUID source, String resource, String configuration, UUID attempt, String revision,
            String digest, String composition, String key, String fingerprint, UUID base,
            UUID correlation) {}
    /** Private technical receipt; acquired bytes remain in ImportStorage. */
    record TechnicalPending(UUID id, Instant received, String status, String validation,
            String authorization, TechnicalRegistration registration) {}
    /** Distinguish a committed technical intake from its exact replay. */
    record TechnicalResult(TechnicalPending pending, boolean created) {}
    /** Admit or replay one source-pinned technical revision. */
    TechnicalResult admitTechnical(TechnicalRegistration registration, Runnable reauthorize);
    /** Read a technical registration without disclosing it through the public receipt. */
    Optional<TechnicalPending> technical(UUID id);
    /** Recheck the installed source pin and original evidence before qualification replay. */
    TechnicalPending requireTechnical(UUID id);
    /** Resolve an acquired-registration key within its authenticated issuer and provider. */
    Optional<TechnicalPending> technicalRetry(String issuer, String provider, String key);
    /** Lossless request envelope prepared by trusted registration code. */
    record Packet(String issuer, String client, String subject, String provider, String version,
                  String composition, String key, String fingerprint, String digest, String payloadBase64,
                  UUID correlation, UUID base, String intent) {
        /** Legacy and native intake carry no private import link. */
        public Packet(String issuer, String client, String subject, String provider, String version,
                String composition, String key, String fingerprint, String digest, String payloadBase64,
                UUID correlation, UUID base) {
            this(issuer,client,subject,provider,version,composition,key,fingerprint,digest,payloadBase64,correlation,base,null);
        }
    }
    /** Historical import operation retained for reading and validating existing receipts. */
    record ImportIntent(String version, String issuer, String client, String subject, String provider,
            UUID source, String configuration, String draft, String content, String composition, UUID base,
            String binding, String bindingRevision, String offering, String offeringRevision,
            String payloadBase64, String evidence) {
        /** Content address for the complete ordered envelope, including authenticated identity. */
        public String digest() {
            return hash(new com.google.gson.Gson().toJson(this).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        /** SHA-256 of the canonical packet bytes. */
        public String packetDigest() { return hash(java.util.Base64.getDecoder().decode(payloadBase64)); }

        /** Owner-scoped admission identity including the intake kind and complete intent address. */
        public String fingerprint() {
            return hash(String.join("\n","import/"+digest(),version,composition,"application/n-quads",packetDigest())
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }
        private static String hash(byte[] bytes) {
            try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)); }
            catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
        }
    }
    /** Recheck a prepared intent against active host assignments without advancing or comparing heads. */
    void requireImportAccess(ImportIntent intent);
    /** Resolve an immutable intent in its issuer/provider scope. */
    ImportIntent importIntent(String issuer, String provider, String digest);
    /** Receipt paired with its immutable envelope for a future trusted registry reader. */
    record Pending(UUID id, Instant received, String status, String validation, String authorization, Packet packet) {}
    /** Distinguishes durable admission from replay. */
    record Result(Pending pending, boolean created) {}
    /** Read one immutable envelope by receipt identity. */
    Optional<Pending> pending(UUID id);
    /** Resolve a submit key within one trusted provider and issuer. */
    Optional<Pending> retry(String issuer, String provider, String key);
    /** Compare submitted definitions with all committed immutable definitions, including history.
     * Returns the matching committed identities. Missing identities are confirmed absent.
     * The caller owns and stabilizes assertions until this method returns. */
    Set<String> existing(UUID base, Set<String> affected, Model assertions);
    /** Internal request handoff after accepted-task abandonment; ordinary calls remain borrowed. */
    default Set<String> existing(UUID base, Set<String> affected, Model assertions, Runnable abandonedCleanup) {
        throw new UnsupportedOperationException("Internal Model handoff unavailable");
    }
    /** Validate and stage against the authorized snapshot, rechecking permission before commit.
     * The caller owns and stabilizes assertions until this method returns. */
    Result admit(Packet packet, Model assertions, Runnable reauthorize);
    /** Internal request handoff after accepted-task abandonment; ordinary calls remain borrowed. */
    default Result admit(Packet packet, Model assertions, Runnable reauthorize, Runnable abandonedCleanup) {
        throw new UnsupportedOperationException("Internal Model handoff unavailable");
    }
}
