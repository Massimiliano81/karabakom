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
 * New graphs are immutable description packets. Callers stabilize their models during
 * submission and own each independently closeable read view. All methods except close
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
     * Previously submitted graph names may be reused with isomorphic contents. */
    Commit commit(UUID base, Map<String, Model> definitions, Set<String> active, Set<String> references);
    /** Copies ontology and selected membership into an independent semantic engine.
     * Set includeReferences only for explicit historical inspection. */
    SemanticEngine view(UUID id, boolean includeReferences);
    /** Releases the directory and ontology engine after in-flight operations finish. */
    @Override void close() throws IOException;
}
