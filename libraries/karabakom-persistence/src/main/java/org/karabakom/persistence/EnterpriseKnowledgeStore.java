// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.IOException;
import java.time.Instant;
import java.util.*;
import org.apache.jena.rdf.model.Model;
import org.karabakom.engine.SemanticEngine;
import org.karabakom.engine.validation.ValidationResult;

/** Owns the enterprise history for one verified installation composition. A commit
 * proposes the entire active graph membership plus explicitly pinned historical graphs.
 * New graphs are immutable description packets. Commit borrows caller models; callers
 * keep them stable and accessible until the method returns or throws. A call may remain
 * blocked beyond its operational deadline while protected work still requires a borrowed
 * model; afterward the caller may mutate or close it. The store never closes caller models.
 * Transaction-backed models must independently support access on the protected worker.
 * Callers own each independently closeable read view. All methods except close
 * require an open handle. Concurrent callers must supply the snapshot they inspected. */
public interface EnterpriseKnowledgeStore extends AutoCloseable {
    /** Persistent store identity and the ontology composition applicable to this snapshot. */
    record Metadata(UUID store, String composition, int format) {}
    /** Exact active and historical graph membership as committed by one writer. */
    record Snapshot(UUID id, Optional<UUID> parent, Instant created, Metadata metadata,
                    Set<String> active, Set<String> references) {
        /** Freeze membership before exposing it to callers. */
        public Snapshot { active = Set.copyOf(active); references = Set.copyOf(references); }
    }
    /** Committed snapshot and the SHACL report for its validation scope. */
    record Commit(Snapshot snapshot, ValidationResult validation) {}
    /** Returns the verified current head. */
    Snapshot current();
    /** Enumerates the lineage from current to initial snapshot. */
    List<Snapshot> snapshots();
    /** Looks up an exact committed identity. */
    Snapshot snapshot(UUID id);
    /** Publishes immutable descriptions and complete membership in one transaction.
     * Previously submitted graph names may be reused with isomorphic contents. The caller
     * owns each model and must keep it stable and accessible for the entire invocation.
     * Timeout or interruption requests cancellation but return may wait for final model use. */
    Commit commit(UUID base, Map<String, Model> definitions, Set<String> active, Set<String> references);
    /** Variant for governed callers: recheck current authorization inside the writer
     * before its transaction commits. A denial rolls back graph and membership writes. */
    default Commit commit(UUID base, Map<String, Model> definitions, Set<String> active,
            Set<String> references, Runnable authorize) {
        throw new UnsupportedOperationException("GOVERNED_COMMIT_UNAVAILABLE");
    }
    /** A detached copy of one immutable packet. The caller closes the returned model. */
    default Model definition(String graph) {
        throw new UnsupportedOperationException("PACKET_READ_UNAVAILABLE");
    }
    /** Governed successor: replace exactly one active vocabulary packet in one writer transaction.
     * The old packet remains a historical reference. */
    default Commit revise(UUID base, String predecessor, String successor, Model definition,
            Runnable authorize) {
        throw new UnsupportedOperationException("VOCABULARY_REVISION_UNAVAILABLE");
    }
    /** Reaffirm an unchanged governed definition without creating another edition. */
    default Commit reaffirm(UUID expected, Runnable authorize) {
        throw new UnsupportedOperationException("GOVERNED_REAFFIRMATION_UNAVAILABLE");
    }
    /** Copies ontology and selected membership into an independent semantic engine.
     * Set includeReferences only for explicit historical inspection. */
    SemanticEngine view(UUID id, boolean includeReferences);
    /** Releases the directory and ontology engine after in-flight operations finish. */
    @Override void close() throws IOException;
}
