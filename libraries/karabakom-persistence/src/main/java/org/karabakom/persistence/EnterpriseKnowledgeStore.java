// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import org.apache.jena.rdf.model.Model;
import org.karabakom.engine.validation.ValidationOptions;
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
    /** SHACL budgets for this installation, shared with the publication policy. */
    default ValidationOptions validationOptions() { return ValidationOptions.defaults(); }

    /** Registration metadata for the verified runtime. Static installations use the accepted file. */
    default String registrationLock(String accepted) { return accepted; }

    /** Current committed head identity without materializing its immutable graph membership. */
    default UUID currentHead() { return current().id(); }
    /** Current committed head within a caller's absolute deadline. */
    default UUID currentHead(long deadline) {
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        var head = currentHead();
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        return head;
    }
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
    /** Immutable steward record. The JSON is a detached copy of trusted comparison and human evidence. */
    record StewardDecision(UUID correlation, Instant timestamp, UUID base, UUID result,
            String issuer, String subject, String client, String namespace, String outcome,
            String canonicalIri, String revision, String evidence) {}
    /** Private source declaration. Payload is retained verbatim and never projected as a semantic graph. */
    record SemanticProposal(UUID id, Instant recorded, String namespace, String owner, String payload) {}
    /** An immutable steward record referring to immutable original proposals. */
    record ProposalDecision(UUID id, Instant recorded, UUID snapshot, String namespace,
            List<UUID> proposals, String outcome, String evidence) {
        public ProposalDecision { proposals = List.copyOf(proposals); }
    }
    /** Existing exact uses of an identity; graph membership identifies current or historical uses. */
    record CanonicalDependency(String graph, String subject, String predicate, String kind,
            String citedGraph, String citedSnapshot, boolean active) {}
    record CanonicalImpact(List<CanonicalDependency> references, List<UUID> privateProposals) {
        public CanonicalImpact {
            references = List.copyOf(references);
            privateProposals = List.copyOf(privateProposals);
        }
    }
    default SemanticProposal appendSemanticProposal(UUID expected, UUID id, String namespace,
            String owner, String payload, Runnable authorize) {
        throw new UnsupportedOperationException("PRIVATE_PROPOSALS_UNAVAILABLE");
    }
    default SemanticProposal semanticProposal(UUID id) {
        throw new UnsupportedOperationException("PRIVATE_PROPOSALS_UNAVAILABLE");
    }
    default ProposalDecision appendProposalDecision(UUID expected, UUID id, String namespace,
            List<UUID> proposals, String outcome, String evidence, Runnable authorize) {
        throw new UnsupportedOperationException("PRIVATE_PROPOSALS_UNAVAILABLE");
    }
    default ProposalDecision proposalDecision(UUID id) {
        throw new UnsupportedOperationException("PRIVATE_PROPOSALS_UNAVAILABLE");
    }
    default Optional<ProposalDecision> proposalConsolidation(UUID proposal) {
        throw new UnsupportedOperationException("PRIVATE_PROPOSALS_UNAVAILABLE");
    }
    /** Execute a governed decision and append its evidence in the same writer transaction. */
    default <T> T governedDecision(UUID expected, UUID correlation, String fingerprint, Supplier<T> action,
            Function<T, StewardDecision> evidence, Runnable authorize) {
        throw new UnsupportedOperationException("GOVERNED_EVIDENCE_UNAVAILABLE");
    }
    /** Return one immutable record to a caller that has checked the namespace read grant. */
    default List<StewardDecision> stewardDecisions(UUID correlation) {
        throw new UnsupportedOperationException("GOVERNED_EVIDENCE_UNAVAILABLE");
    }
    /** Recorded canonical replacements, including their original source in the evidence payload. */
    default List<StewardDecision> canonicalResolutions() {
        throw new UnsupportedOperationException("CANONICAL_RESOLUTION_UNAVAILABLE");
    }
    /** Future association identity; callers enforce read authority over the returned target. */
    default String preferredCanonical(String iri) {
        throw new UnsupportedOperationException("CANONICAL_RESOLUTION_UNAVAILABLE");
    }
    /** Inventory exact stored uses at the current head without changing their assertions. */
    default CanonicalImpact canonicalImpact(String iri) {
        throw new UnsupportedOperationException("CANONICAL_RESOLUTION_UNAVAILABLE");
    }
    /** Returns the verified current head. */
    Snapshot current();
    /** Enumerates the lineage from current to initial snapshot. */
    List<Snapshot> snapshots();
    /** Looks up an exact committed identity. */
    Snapshot snapshot(UUID id);
    /** Active vocabulary graph identities at an exact historical snapshot. */
    default Set<String> activeVocabularyGraphs(UUID id) {
        return snapshot(id).active().stream()
                .filter(graph -> graph.startsWith("urn:karabakom:enterprise:vocabulary:v-"))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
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
    /** Advance the head without changing immutable graph membership for a governed resolution. */
    default Commit advanceCanonicalResolution(UUID expected, Runnable authorize) {
        throw new UnsupportedOperationException("CANONICAL_RESOLUTION_UNAVAILABLE");
    }
    /** Copies ontology and selected membership into an independent semantic engine.
     * Set includeReferences only for explicit historical inspection. */
    SemanticEngine view(UUID id, boolean includeReferences);
    /** Releases the directory and ontology engine after in-flight operations finish. */
    @Override void close() throws IOException;
}
