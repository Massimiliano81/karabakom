// SPDX-License-Identifier: Apache-2.0
package org.karabakom.persistence;

import java.util.*;
import org.apache.jena.rdf.model.Model;

/** Trusted persistence capability for publication of an admitted packet. Decisions are
 * append-only and tied to the expected head and plan. The registry authenticates callers
 * before invoking this interface. The store serializes transitions with enterprise commits
 * and calls the final authorization check after staging all writes. */
public interface RegistryJournal {
    /** Private immutable assessment of one admitted Native packet or acquired technical revision.
     * The historical packetDigest field also names an acquired original-document digest. */
    record Qualification(UUID id, UUID registration, String packetDigest, UUID base, String policy,
            String state, String evidence, String time) {}

    /** Provider-authored effect and optional comparison references. No implied replacement. */
    record Intent(String effect, UUID predecessorRegistration, UUID predecessorPublication,
            UUID correctionOf, String actor) {}

    /** Retain one immutable declaration for the receipt, rejecting conflicting retries. */
    Intent declare(UUID registration, Intent intent, Runnable authorize);

    /** Read the private provider declaration, if supplied. */
    Optional<Intent> intent(UUID registration);

    /** Verify an exact, still published offering effect without inferring withdrawal from missing membership. */
    boolean activePredecessor(UUID registration, UUID publication);

    /** Read remediation text only after checking owner or full reviewer jurisdiction. */
    Optional<String> remediation(UUID registration);

    /** Reject the exact pending association atomically with the terminal decision. */
    Decision rejectQualification(UUID registration, UUID revision, String digest, UUID base,
            String actor, String reason, Runnable authorize);

    /** Execute a private projection on the owning read worker with cooperative cancellation. */
    <T> T readApprovals(ProviderReadBudget budget, java.util.function.Supplier<T> projection);

    /** Check whether an exact association requires an explicit version declaration. */
    boolean needsIntent(UUID registration, ProviderReadBudget budget);

    /** Check for a previously rejected identical proposal across receipt keys. */
    boolean previouslyRejected(Qualification proposal, ProviderReadBudget budget);

    /** Select a bounded page in one consistent read transaction. The predicate runs on the store worker. */
    List<UUID> pendingPage(UUID after, int limit, java.util.function.Predicate<UUID> include,
            ProviderReadBudget budget);

    /** Select one private queue before expanding stored evidence. The predicate must still
     * enforce visibility and exact revision checks within the same read transaction. */
    List<UUID> pendingPage(String state, UUID after, int limit, java.util.function.Predicate<UUID> include,
            ProviderReadBudget budget);

    /** Read the latest private qualification without exposing it through enterprise membership. */
    Optional<Qualification> qualification(UUID registration);

    /** Persist an exact assessment or return its existing record on identical replay.
     * The writer verifies the admitted inbox envelope and original evidence reference; the
     * authorization callback is rechecked in the same transaction. */
    Qualification recordQualification(UUID registration, String packetDigest, UUID base, String policy,
            String state, String evidence, Runnable authorize);

    /** Compare the current private revision under the writer before replacing a pending
     * assistance claim. Unsupported stores must reject the transition. */
    default Qualification advanceQualification(UUID expected, UUID registration, String packetDigest,
            UUID base, String policy, String state, String evidence, Runnable authorize) {
        throw new IllegalStateException("UNSUPPORTED_QUALIFICATION_TRANSITION");
    }

    /** Receipt-scoped historical English-3 evidence. A link grants no authority to publish. */
    record OfferingLink(String offeringId, String selector, String revisionId, int bindings,
            String assessmentId, boolean reused, String outcome, String reason, UUID reviewId) {
        public OfferingLink(String offeringId, String selector, String revisionId, int bindings,
                String assessmentId, boolean reused, String outcome, String reason) {
            this(offeringId, selector, revisionId, bindings, assessmentId, reused, outcome, reason, null);
        }
        public OfferingLink(String offeringId, String selector, String revisionId, int bindings,
                String assessmentId, boolean reused) {
            this(offeringId, selector, revisionId, bindings, assessmentId, reused, null, null);
        }
    }

    /** One immutable membership view, addressed by an opaque generation for consistent paging. */
    record SelectorEvidence(UUID receipt, String offering, String revision, String selectors) {}
    static String correctionKey(String offering,String selector) { return offering + ":" + selector; }

    record Correction(UUID id, UUID previous, TriagePin pin, String context, String selector, String concept,
            String edition, String issuer, String client, String subject, String reason, String time,
            UUID correlation, boolean retired) {}
    List<SelectorEvidence> selectorInventory();
    void verifyInventoryUnderWriter(List<SelectorEvidence> expected);
    SelectorEvidence selectors(TriagePin pin);
    Map<String,Correction> corrections(Set<String> offerings);
    Correction correct(Correction correction, UUID head, Runnable authorize);

    record TriagePin(UUID receipt, UUID generation, int offset, String offering, String revision, String assessment) {}
    record ChangeRequest(UUID id, TriagePin pin, String provider, String reason, String actor,
            String time, UUID correlation) {}
    record Remediation(UUID request, String reason, String state, UUID successor) {}

    ChangeRequest requestChanges(TriagePin pin, String reason, String actor, UUID correlation, Runnable authorize);
    Optional<Remediation> changeRequest(TriagePin pin);

    record OfferingPage(UUID registrationId, String providerId, UUID generation, int total,
            List<OfferingLink> items, Integer nextOffset) {
        public OfferingPage { items = List.copyOf(items); }
    }

    /** Registry supplies sorted member links and newly evaluated, private matching evidence.
     * The store stages both in the transaction of the parent qualification. */
    record OfferingBatch(String providerId, List<OfferingLink> members, Map<String,String> matches,
            Map<String,String> evidence, Map<UUID,String> proposals, Map<String,String> selectors,
            Map<String,Correction> corrections) {
        public OfferingBatch(String providerId, List<OfferingLink> members, Map<String,String> matches,
                Map<String,String> evidence, Map<UUID,String> proposals) {
            this(providerId,members,matches,evidence,proposals,Map.of(),Map.of());
        }
        public OfferingBatch(String providerId, List<OfferingLink> members, Map<String,String> matches,
                Map<String,String> evidence) {
            this(providerId, members, matches, evidence, Map.of());
        }
        public OfferingBatch(String providerId, List<OfferingLink> members, Map<String,String> matches) {
            this(providerId, members, matches, Map.of());
        }
        public OfferingBatch {
            members = List.copyOf(members);
            matches = Map.copyOf(matches);
            evidence = Map.copyOf(evidence);
            proposals = Map.copyOf(proposals);
            selectors = Map.copyOf(selectors);
            corrections = Map.copyOf(corrections);
        }
    }

    /** Read previously stored deterministic decisions by their full dependency keys.
     * Trusted Registry use only. Never return the private evidence to a provider. */
    Map<String,String> matchingEvidence(Set<String> keys);

    /** Read up to 25 links without decoding any qualification payload. Authorize the receipt first.
     * A continuation must supply the initial generation. A superseded view requires a refresh. */
    OfferingPage offeringPage(UUID registration, UUID generation, int offset);

    /** Commit a receipt assessment and its offering links together. A non-null expected
     * revision requires the same conditional advance as the worker transition. */
    Qualification recordOfferings(UUID expected, UUID registration, String packetDigest, UUID base,
            String policy, String state, String evidence, OfferingBatch batch, Runnable authorize);

    /** Validate a proposed compiler effect against the selected current membership without publishing it. */
    void validateCompiled(UUID registration, UUID expectedHead, Model assertions,
            Map<String,Model> definitions, Runnable authorize);

    /** Prospective routing policy. Its revision is independent of semantic dependencies. */
    record ApprovalPolicy(UUID revision, boolean automaticApprovals, boolean independentManualReview) {}
    record ApprovalRoute(UUID revision, boolean automatic) {}
    record ApprovalTask(UUID registration, UUID qualification, UUID revision) {}
    record ApprovalAudit(String mode, UUID revision, UUID correlation, String reason,
            List<String> resources, Intent intent) {
        public ApprovalAudit { resources = List.copyOf(resources); }
    }

    ApprovalPolicy approvalPolicy();
    ApprovalPolicy configureApprovals(UUID expected, boolean enabled, UUID correlation, Runnable authorize);
    List<ApprovalTask> automaticTasks(int limit);
    void deferToHuman(ApprovalTask task);

    Confirmation confirmDecision(UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, UUID expectedHead,
            String reviewerIssuer, String reviewerClient, String reviewerSubject,
            UUID predecessorRegistration, UUID predecessorPublication, ApprovalAudit audit,
            Model assertions, Map<String,Model> definitions, Runnable authorize);

    record Confirmation(UUID id, UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, String publicationDigest, UUID base,
            String reviewerIssuer, String reviewerClient, String reviewerSubject, String time,
            UUID replacesRegistration, UUID replacesPublication, ApprovalAudit audit) {
        public Confirmation(UUID id, UUID registration, UUID qualification, String associationDigest,
                String packetDigest, String composition, String policy, String publicationDigest, UUID base,
                String reviewerIssuer, String reviewerClient, String reviewerSubject, String time,
                UUID replacesRegistration, UUID replacesPublication) {
            this(id,registration,qualification,associationDigest,packetDigest,composition,policy,
                    publicationDigest,base,reviewerIssuer,reviewerClient,reviewerSubject,time,
                    replacesRegistration,replacesPublication,null);
        }
        public Confirmation(UUID id, UUID registration, UUID qualification, String associationDigest,
                String packetDigest, String composition, String policy, String publicationDigest, UUID base,
                String reviewerIssuer, String reviewerClient, String reviewerSubject, String time) {
            this(id, registration, qualification, associationDigest, packetDigest, composition, policy,
                    publicationDigest, base, reviewerIssuer, reviewerClient, reviewerSubject, time, null, null);
        }
    }

    /** Selector pinned to a child review. Receipt-level qualifications have none. */
    Optional<String> reviewSelector(UUID registration);

    Optional<Confirmation> confirmation(UUID registration);

    /** Whether an exact publication was explicitly superseded by a committed successor. */
    default boolean superseded(UUID registration) { return false; }
    default boolean superseded(UUID registration, long deadline) { return superseded(registration); }

    /** Check the exact publication against later withdrawal and supersession events. */
    boolean publicationCurrent(UUID registration, UUID publication, long deadline);

    /** Registration responsible for a governed Native offering, when one exists. */
    Optional<UUID> nativeOfferingRegistration(String offering);

    /** Bounded published technical registrations indexed by their assigned source resource. */
    default List<UUID> publishedTechnicalRegistrations(Set<String> sources, int maximum, long deadline) { return List.of(); }

    /** Visit the source index under one bounded read without collecting the installation's registrations. */
    default void visitPublishedTechnicalRegistrations(Set<String> sources, long deadline,
            java.util.function.Consumer<UUID> visitor) {
        publishedTechnicalRegistrations(sources,256,deadline).forEach(visitor);
    }

    /** Keep one offering's current journal evidence in one deadline-bound read. */
    default <T> T readPublishedRegistration(long deadline,java.util.function.Supplier<T> work) {
        return work.get();
    }

    /** Link an independent identical acquisition to its existing governed publication. */
    Decision reusePublishedTechnical(UUID registration, UUID original, UUID expectedHead,
            Runnable authorize);

    /** Bounded scan of durable confirmations without a matching publication receipt. */
    List<UUID> unpublishedNativeConfirmations(int limit);

    Confirmation confirmNative(UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, UUID expectedHead,
            String reviewerIssuer, String reviewerClient, String reviewerSubject,
            Model assertions, Map<String,Model> definitions, Runnable authorize);

    /** Confirm exact replacement intent with the same independent publication evidence. */
    default Confirmation confirmReplacing(UUID registration, UUID qualification, String associationDigest,
            String packetDigest, String composition, String policy, UUID expectedHead,
            String reviewerIssuer, String reviewerClient, String reviewerSubject,
            UUID predecessorRegistration, UUID predecessorPublication,
            Model assertions, Map<String,Model> definitions, Runnable authorize) {
        throw new UnsupportedOperationException("SUPERSESSION_UNAVAILABLE");
    }

    /** Commit the canonical packet, membership and publication receipt in one writer transaction. */
    Decision publishConfirmedNative(UUID registration, UUID confirmation, UUID expectedHead,
            String retryIdentity, String actor, String policy, Model assertions,
            Map<String,Model> definitions, Runnable authorize);
    /** Server-generated evidence of a workflow transition. */
    record Decision(UUID id, UUID registration, String state, UUID base, UUID snapshot, String plan,
            String actor, String policy, String evidence, String time) {}

    /** Server-issued decision and authenticated binding to the original published proposal. */
    record Review(UUID id, UUID registration, String revision, String digest, String relation,
            org.karabakom.setup.ProviderPolicy.Jurisdiction scope, String composition, UUID base, String policyDigest,
            String issuer, String client, String subject, String decision, String reason, List<String> evidence,
            String issued, String from, String until, UUID target, String bindingDigest) {
        public Review { evidence = List.copyOf(evidence); }
        /** Original receipt-only binding used by designation reviews. */
        public Review(UUID id, UUID registration, String revision, String digest, String relation,
                org.karabakom.setup.ProviderPolicy.Jurisdiction scope, String composition, UUID base, String policyDigest,
                String issuer, String client, String subject, String decision, String reason, List<String> evidence,
                String issued, String from, String until, UUID target) {
            this(id,registration,revision,digest,relation,scope,composition,base,policyDigest,issuer,client,subject,
                    decision,reason,evidence,issued,from,until,target,null);
        }
        /** Stable public reviewer designation used in the authenticated publication graph. */
        public String reviewerIri() {
            return "urn:karabakom:reviewer:" + UUID.nameUUIDFromBytes((issuer+" "+client+" "+subject)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** Immutable decision together with the separately recorded publication outcome. */
    record ReviewState(Review review, UUID published, String publisher) {}

    /** Check the unique explicit membership edge across current and explicitly pinned
     * historical graphs. Conflicting owner identities are never disclosed. */
    default boolean uniquelyOwned(UUID base,String element,String owner,String predicate) { return false; }

    /** Private endorsement of an exact published provider assertion. Principal fields stay inside
     * the registry. The original registration digest binds its actor, purpose, scope and evidence. */
    record Attestation(UUID id,UUID registration,String assertion,String digest,String composition,UUID base,
                       String policy,String issuer,String client,String subject,String issued,Set<String> jurisdiction) {
        public Attestation { jurisdiction=Set.copyOf(jurisdiction); }
    }

    /** Immutable issuance and the snapshots at which publication and targeted invalidation became effective. */
    record AuthorityState(Attestation attestation,UUID publication,String publisher,UUID invalidation,String invalidator) {}

    /** Read bounded history for an exact declaration at the expected current head. */
    List<AuthorityState> authorityHistory(UUID base,String assertion);

    /** Persist an authenticated endorsement pending independent publication. */
    AuthorityState issueAuthority(Attestation attestation,String key,String fingerprint,Runnable authorize);

    /** Publish or invalidate the exact endorsement atomically with a new semantic head. */
    AuthorityState transitionAuthority(UUID base,UUID id,boolean invalidate,String actor,String key,String fingerprint,Runnable authorize);

    /** Read the private issuance index for one exact revision at an expected head. */
    List<ReviewState> reviews(UUID base, String revision);

    /** Stage an immutable decision or replay the original authorized request. */
    ReviewState issueReview(Review review, String retry, String fingerprint, Runnable authorize);

    /** Validate and publish one pending review in the same transaction as its outcome. */
    ReviewState publishReview(UUID id, UUID base, String retry, String fingerprint, String actor,
            Runnable authorize);

    /** Read the most recent decision without projecting the payload into enterprise knowledge. */
    Optional<Decision> latest(UUID registration);

    /** Consistent workflow head, exact supporting decisions and recent event history at one snapshot. */
    record Inspection(UUID head, Optional<Decision> latest, Optional<Decision> validation,
            Optional<Decision> approval, List<Decision> recent) {
        /** Project the durable outcome and any conservative invalidation at this inspection head. */
        public String state(String currentPolicy) {
            return latest.map(d -> Set.of("VALIDATED","APPROVED").contains(d.state()) &&
                    (!d.base().equals(head) || !d.policy().equals(currentPolicy)) ? "STALE" : d.state()).orElse("ADMITTED");
        }
    }

    /** Read the bounded decision chain and its publication base in one transaction. */
    Inspection inspect(UUID registration);

    /** Select up to sixteen authorized Native or acquired receipt identifiers in ascending UUID order.
     * The predicate inspects immutable intake within the read transaction and must not reenter storage. */
    List<UUID> list(Optional<UUID> after, java.util.function.Predicate<RegistrationInbox.Envelope> visible);

    /** Bounded ordered intake candidates for one authorization-filtered result page. */
    List<RegistrationInbox.Envelope> candidates(Optional<UUID> after);

    /** Return the qualified Native or acquired publication subjects whose exact definitions remain active. */
    default Set<String> activePublicationMembers(UUID registration, UUID snapshot) {
        throw new UnsupportedOperationException();
    }

    /** Confirm exact complete membership of a qualified Native or acquired publication, or a legacy import. */
    default Decision withdrawImported(UUID registration, UUID base, Set<String> confirmed, String actor,
            String policy, String reason, Runnable authorize) { throw new UnsupportedOperationException(); }

    /** Withdraw an offering at the expected semantic head. A null graph requests the exact
     * qualified Native original publication set; legacy manual publication supplies its graph. */
    Decision withdraw(UUID registration, UUID base, String packetGraph, String offering, String actor, String policy,
            String reason, Runnable authorize);

    /** Append a security denial independently of business state. The target may be absent. */
    void recordDenial(UUID correlation, UUID target, String actor, String operation, String policy);

    /** Record a failed scoped operation without replacing an applicable decision or publication outcome. */
    void recordFailure(UUID registration, UUID base, String actor, String policy, String operation, String diagnostic);

    /** Check subject equivalence and resolve each existing definition to its immutable graph, including legacy packets.
     * The caller owns and stabilizes assertions until this method returns, even after cancellation. */
    Map<String,String> existingGraphs(UUID base, Set<String> affected, Model assertions);

    /** Match a Native intake packet to its trusted original and active compiled publication.
     * An empty result means that the offering has no eligible active publication. */
    default Optional<Set<String>> activeNativeOriginal(UUID base, Set<String> affected,
            Model assertions, String packetDigest) { throw new UnsupportedOperationException(); }

    /** Record validation of an equivalent Native packet against its active original. */
    default Decision validateEquivalentNative(UUID registration, UUID base, Set<String> affected,
            Model assertions, String actor, String policy, Runnable authorize) { throw new UnsupportedOperationException(); }

    /** Internal request handoff: after accepted-task abandonment, close the supplied models
     * only after protected execution's final use. The ordinary overload remains borrowed. */
    default Map<String,String> existingGraphs(UUID base, Set<String> affected, Model assertions, Runnable abandonedCleanup) {
        throw new UnsupportedOperationException("Internal Model handoff unavailable");
    }

    /** Validate and record a publication effect for an admitted packet. The caller owns and
     * stabilizes proposed and additions throughout this call, including deferred return. */
    Decision validate(UUID registration, UUID base, String plan, String actor, String policy, String description, Model proposed, Map<String,Model> additions,
            Runnable authorize);

    /** Internal request handoff for the final validation use of its supplied models. */
    default Decision validate(UUID registration, UUID base, String plan, String actor, String policy, String description, Model proposed,
            Map<String,Model> additions, Runnable authorize, Runnable abandonedCleanup) {
        throw new UnsupportedOperationException("Internal Model handoff unavailable");
    }

    /** Record explicit approval for the exact valid plan. */
    Decision approve(UUID registration, UUID base, String plan, String actor, String policy, Runnable authorize);

    /** Persist the verifier's interactive-human attestation with an exact plan approval. */
    default Decision approve(UUID registration, UUID base, String plan, String actor, String policy,
            boolean interactiveHuman, Runnable authorize) {
        if (interactiveHuman) throw new UnsupportedOperationException("HUMAN_CONFIRMATION_UNAVAILABLE");
        return approve(registration,base,plan,actor,policy,authorize);
    }

    /** Terminate an unpublished workflow while preserving the original intake facts. */
    Decision reject(UUID registration, UUID base, String actor, String policy, Runnable authorize);

    /** Publish the exact import approval whose retained reviewer the caller rechecked.
     * The caller owns and stabilizes definitions until this method returns. */
    default Decision publishApproved(UUID registration, UUID base, String plan, String actor,String policy,
            Map<String,Model> definitions, UUID approval, Runnable authorize) {
        if (approval != null) throw new UnsupportedOperationException();
        return publishApproved(registration,base,plan,actor,policy,definitions,authorize);
    }

    /** Commit immutable packets, snapshot membership and the outcome under one writer.
     * The caller owns and stabilizes definitions until this method returns. */
    Decision publishApproved(UUID registration, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, Runnable authorize);

    /** Internal request handoff for the final publication use of its supplied models. */
    default Decision publishApproved(UUID registration, UUID base, String plan, String actor, String policy,
            Map<String,Model> definitions, UUID approval, Runnable authorize, Runnable abandonedCleanup) {
        throw new UnsupportedOperationException("Internal Model handoff unavailable");
    }
}
