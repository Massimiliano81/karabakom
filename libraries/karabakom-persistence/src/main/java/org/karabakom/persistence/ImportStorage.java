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
    /** Atomically retain bounded original bytes with their immutable acquisition receipt. */
    default void recordAcquisition(Supplier<String> owner, UUID source, String configuration,
            UUID attempt, String receipt, String sha256, byte[] evidence) {
        throw new UnsupportedOperationException("ACQUISITION_UNAVAILABLE");
    }
    /** Return detached original bytes; historical digest-only receipts report unavailability. */
    default byte[] readEvidence(Supplier<String> owner, UUID source, UUID attempt, String sha256) {
        throw new UnsupportedOperationException("ACQUISITION_UNAVAILABLE");
    }
    /** Retain independent structured evidence while atomically rechecking the exact original
     * acquisition attempt and its digest under the same live source-owner grant. */
    default void recordSupplement(Supplier<String> owner, UUID source, String configuration,
            UUID originalAttempt, String originalDigest, UUID supplementAttempt,
            String receipt, String supplementDigest, byte[] evidence) {
        throw new UnsupportedOperationException("ACQUISITION_UNAVAILABLE");
    }
    /** List retained supplement attempts for one original acquisition in stable order. */
    default java.util.List<UUID> supplementAttempts(Supplier<String> owner, UUID source, UUID originalAttempt) {
        throw new UnsupportedOperationException("ACQUISITION_UNAVAILABLE");
    }
    /** Return reconstruction inputs. Stores can omit verified byte-identical retries from this view. */
    default java.util.List<UUID> effectiveSupplements(Supplier<String> owner, UUID source, UUID originalAttempt) {
        return supplementAttempts(owner, source, originalAttempt);
    }
    /** Borrow the store's existing role-checked ontology lookup on its installed composition. */
    default org.karabakom.engine.explorer.OntologyLookup.Result concepts(
            org.karabakom.engine.explorer.OntologyLookup.Request request, java.time.Duration budget) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Visit the immutable installed ontology within the store lifecycle. */
    default String visitOntology(java.util.function.BiConsumer<String,org.karabakom.engine.graph.OntologyGraphView> visitor) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Verified document metadata for exact installed term provenance, when supported. */
    default org.karabakom.engine.graph.OntologyDocumentIndex ontologyDocuments() {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** One current authorized-vocabulary projection. The snapshot identifies exact active
     * enterprise packet membership; a null snapshot denotes an installed-only implementation. */
    record MatchingVocabulary(String composition, UUID snapshot) {}
    @FunctionalInterface interface VocabularyVisitor {
        void accept(String edition, org.karabakom.engine.graph.OntologyGraphView graph, UUID snapshot);
    }

    /** Visit installed ontology and current active enterprise vocabulary in one store read. */
    default MatchingVocabulary visitMatchingVocabulary(VocabularyVisitor visitor) {
        return new MatchingVocabulary(visitOntology((edition, graph) -> visitor.accept(edition, graph, null)), null);
    }

    /** Resolve an enterprise term in exactly one active packet of a pinned snapshot. */
    default org.karabakom.engine.explorer.OntologyLookup.Result enterpriseConcept(
            String iri, String graph, UUID snapshot, java.time.Duration budget) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Append or exactly replay a validated candidate against an existing immutable draft. */
    default String appendCandidate(Supplier<String> owner, UUID source, String draft, UUID manifest,
                           int revision, String payload) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Append an owner supplement only while its exact acquired draft remains the source head. */
    default String appendCurrentCandidate(Supplier<String> owner, UUID source, String draft, UUID manifest,
            int revision, String payload) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Return all immutable proposals against this exact technical draft within its owner scope. */
    default java.util.List<String> candidateHistory(Supplier<String> owner, UUID source, String draft) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Read one immutable manifest revision within the authorized source. */
    default String readCandidate(Supplier<String> owner, UUID source, UUID manifest, int revision) {
        throw new UnsupportedOperationException("MAPPING_UNAVAILABLE");
    }

    /** Idempotently persist a derived question against the current source head. */
    default void recordQuestion(Supplier<String> owner, UUID source, String draft, UUID question, String composition, String selector, String payload) {
        throw new UnsupportedOperationException("CLARIFICATION_UNAVAILABLE");
    }

    /** Read an immutable historical question under the live owner grant. */
    default String question(Supplier<String> owner, UUID source, UUID question) {
        throw new UnsupportedOperationException("CLARIFICATION_UNAVAILABLE");
    }

    /** Atomically append a response and optional validated candidate, checking current draft and grant. */
    default void answer(Supplier<String> owner, UUID source, String draft, UUID question, UUID response,
                        String payload, UUID candidate, String candidatePayload) {
        throw new UnsupportedOperationException("CLARIFICATION_UNAVAILABLE");
    }

    /** Authenticated history includes store-assigned transaction timestamps. */
    record AnswerRecord(String recorded, String payload) {}

    /** Read ordered private response history. Each question admits up to sixteen responses. */
    default java.util.List<AnswerRecord> answers(Supplier<String> owner, UUID source, UUID question) {
        throw new UnsupportedOperationException("CLARIFICATION_UNAVAILABLE");
    }

    /** Return all responses for a question's source, draft, composition and selector, across actors. */
    default java.util.List<AnswerRecord> targetAnswers(Supplier<String> owner, UUID source, String draft, String selector) {
        throw new UnsupportedOperationException("CLARIFICATION_UNAVAILABLE");
    }

    /** Resolve an immutable normalization attempt within its owner and source scope. */
    String readReceipt(Supplier<String> owner, UUID source, UUID attempt);
    /** Resolve the unique acquisition bundle receipt that produced an immutable draft. */
    default String acquisitionBundle(Supplier<String> owner, UUID source, String revision) {
        throw new UnsupportedOperationException("ACQUISITION_UNAVAILABLE");
    }
    /** Fetch a single owner-scoped revision. Missing and inaccessible keys share a failure. */
    String readDraft(Supplier<String> owner, UUID source, String revision);
}
