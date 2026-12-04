// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.UUID;
import java.util.function.Supplier;

/** Installation-owned private documents. The trusted service supplies a live
 * owner grant, evaluated inside the existing store transaction. Identifiers
 * are local to the authenticated owner and installation. */
public interface ImportStorage {
    /** Detached source header. The head is absent until the first private draft commits. */
    record SourceState(String created, String modified, String head) {}
    /** Resolve a source header in a single owner-authorized read transaction. */
    SourceState sourceState(Supplier<String> owner, UUID source);
    /** Check the stored configuration under the current grant before using a source credential.
     * Implementations must explicitly support this check to participate in remote acquisition. */
    default void requireConfiguration(Supplier<String> owner, UUID source, String configuration) {
        throw new UnsupportedOperationException("ACQUISITION_UNAVAILABLE");
    }
    /** Atomically establish or replay an immutable source configuration. */
    String createSource(Supplier<String> owner, UUID source, String configuration);
    /** Append an immutable draft and advance its source head on expected revision.
     * An exact replay returns the original document regardless of the current head. */
    String recordAttempt(Supplier<String> owner, UUID source, String configuration, String expected,
                       String revision, String document, UUID attempt, String receipt);
    /** Resolve an immutable normalization attempt within its owner and source scope. */
    String readReceipt(Supplier<String> owner, UUID source, UUID attempt);
    /** Fetch a single owner-scoped revision. Missing and inaccessible keys share a failure. */
    String readDraft(Supplier<String> owner, UUID source, String revision);
}
