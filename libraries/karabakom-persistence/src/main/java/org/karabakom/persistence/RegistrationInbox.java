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
    /** Lossless request envelope prepared by trusted registration code. */
    record Packet(String issuer, String client, String subject, String provider, String version,
                  String composition, String key, String fingerprint, String digest, String payloadBase64,
                  UUID correlation, UUID base) {}
    /** Receipt paired with its immutable envelope for a future trusted registry reader. */
    record Pending(UUID id, Instant received, String status, String validation, String authorization, Packet packet) {}
    /** Distinguishes durable admission from replay. */
    record Result(Pending pending, boolean created) {}
    /** Read one immutable envelope by receipt identity. */
    Optional<Pending> pending(UUID id);
    /** Resolve a submit key within one trusted provider and issuer. */
    Optional<Pending> retry(String issuer, String provider, String key);
    /** Compare submitted definitions with all committed immutable definitions, including history.
     * Returns the matching committed identities. Missing identities are confirmed absent. */
    Set<String> existing(UUID base, Set<String> affected, Model assertions);
    /** Validate and stage against the authorized snapshot, rechecking permission before commit. */
    Result admit(Packet packet, Model assertions, Runnable reauthorize);
}
