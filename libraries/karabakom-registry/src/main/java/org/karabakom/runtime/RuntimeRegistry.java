// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import java.time.Instant;
import java.util.*;
import org.karabakom.persistence.ProviderReadBudget;
import org.karabakom.persistence.PublishedMembership;
import org.karabakom.persistence.PublishedMembership.PublishedFacts;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;
import org.karabakom.registry.EffectiveMappingReviews;
import org.karabakom.setup.RuntimePolicy;

/** Provider service and trusted availability boundary, scoped to the lifetime of the
 * installation's security policy and open registry journal. Entry points serialize
 * operational mutations. Each eligibility decision describes one observed published
 * snapshot. A subsequent publication or lease expiration can invalidate that observation. */
public final class RuntimeRegistry implements AutoCloseable {
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
    private final PublishedMembership journal;
    private final ResourceServer security;
    private final Map<String,String> owners;
    private final MemoryRuntimeStore store;
    private final RuntimePolicy policy;
    private final EffectiveMappingReviews publicationEligibility;

    /** Discovery can avoid repeating the same eligibility check only when this registry enforces it. */
    public boolean checksPublicationEligibility(EffectiveMappingReviews expected) {
        return expected != null && publicationEligibility == expected;
    }

    /** Attach to the running store owner, freezing administrator assignments for this process. */
    public RuntimeRegistry(PublishedMembership journal, ResourceServer security, Map<String,String> owners, RuntimePolicy policy) {
        this(journal, security, owners, policy, null);
    }

    /** Attach current Registry eligibility to runtime pins in a shared installation. */
    public RuntimeRegistry(PublishedMembership journal, ResourceServer security, Map<String,String> owners,
            RuntimePolicy policy, EffectiveMappingReviews publicationEligibility) {
        if (!policy.enabled()) throw new IllegalStateException("RUNTIME_DISABLED");
        this.journal = journal;
        this.security = security;
        this.owners = Map.copyOf(owners);
        this.policy = policy;
        this.publicationEligibility = publicationEligibility;
        store = new MemoryRuntimeStore(policy,java.time.Clock.systemUTC(),System::nanoTime,security::runtimeEvent);
    }

    /** Create or replay a registration after checking all requested exact revisions. */
    public synchronized RuntimeStore.Lease register(Principal caller,RuntimeInstance instance,UUID correlation) {
        String provider = provider(caller,Operation.REGISTER_INSTANCE,correlation);
        if (instance.offerings().size() > policy.offerings() || instance.bindings().size() > policy.bindings()
                || instance.instanceId().length() > policy.identifierLength()) throw new IllegalArgumentException("RUNTIME_LIMIT");
        authorize(caller,Operation.REGISTER_INSTANCE,instance,correlation);
        UUID snapshot = verifiedSnapshot(instance,provider,caller,Operation.REGISTER_INSTANCE,correlation);
        return store.register(provider,instance,snapshot);
    }

    /** Check current publication before advancing the server deadline for this generation. */
    public synchronized RuntimeStore.Lease renew(Principal caller,String id,UUID generation,UUID correlation) {
        String provider = provider(caller,Operation.HEARTBEAT,correlation);
        var lease = store.get(provider,id);
        authorize(caller,Operation.HEARTBEAT,lease.instance(),correlation);
        UUID snapshot = verifiedSnapshot(lease.instance(),provider,caller,Operation.HEARTBEAT,correlation);
        return store.renew(provider,id,generation,snapshot);
    }

    /** Release the authenticated provider's generation, including semantically invalid leases. */
    public synchronized void remove(Principal caller,String id,UUID generation,UUID correlation) {
        String provider = provider(caller,Operation.DEREGISTER,correlation);
        try { authorize(caller,Operation.DEREGISTER,store.get(provider,id).instance(),correlation); }
        catch (NoSuchElementException missing) { return; }
        store.remove(provider,id,generation);
    }

    /** Inspect this provider's exact revision set at the returned verification snapshot. */
    public synchronized Availability inspect(Principal caller,String id,UUID correlation) {
        String provider = provider(caller,Operation.READ_INSTANCE,correlation);
        var lease = store.get(provider,id);
        authorize(caller,Operation.READ_INSTANCE,lease.instance(),correlation);
        UUID snapshot = verifiedSnapshot(lease.instance(),provider,caller,Operation.READ_INSTANCE,correlation);
        return available(store.get(provider,id),snapshot);
    }

    /** Snapshot-qualified observation free of private lease identifiers. ACTIVE is a
     * communication and publication observation only. */
    public record Availability(String provider,RuntimeInstance instance,Instant expires,UUID snapshot,String state) {}

    /** Lease evidence in ascending aggregation precedence. */
    public enum LeaseStatus { UNKNOWN, EXPIRED, EXPIRING, ACTIVE }

    /** Exact visible runtime pins and lease observation, without secrets or transport metadata. */
    public record ProviderLease(String providerId, String instanceId, String assetRevisionIri,
            Set<String> offeringRevisionIris, Set<String> bindingRevisionIris, LeaseStatus leaseStatus,
            Instant lastHeartbeatAt, Instant expiresAt) {}

    /** A single observation of verified instance pins. An absent provider has unknown lease evidence. */
    public record ProviderObservation(Instant observedAt, List<ProviderLease> items) {
        public ProviderObservation { items = List.copyOf(items); }

        /** Aggregate all included instances in one pass. */
        public Map<String,LeaseStatus> providerStatuses(ProviderReadBudget budget) {
            var states = new HashMap<String,LeaseStatus>();
            for (var item : items) {
                budget.examine();
                states.merge(item.providerId(),item.leaseStatus(),(a,b) -> a.ordinal() >= b.ordinal() ? a : b);
            }
            return Map.copyOf(states);
        }
    }

    /** Untrusted candidate pins for Registry admission of a selected offering.
     * The Registry must authorize every peer before any lease can be returned. */
    public Set<String> candidateOfferingPeers(String provider,String offering,ProviderReadBudget budget) {
        var peers = new TreeSet<String>();
        peers.add(offering);
        for (var candidate : store.retainedCandidates(Set.of(provider),budget)) {
            budget.examine();
            if (!candidate.instance().offerings().contains(offering)) continue;
            for (var peer : candidate.instance().offerings()) {
                budget.examine();
                peers.add(peer);
            }
        }
        return Set.copyOf(peers);
    }

    /** Untrusted ordered lease candidates; Registry admits exact pins before returning rows. */
    public record CandidatePage(List<RuntimeStore.Lease> items,String next,long epoch) {}

    public CandidatePage candidateInstancePage(String provider,String offering,String after,int size,Long epoch,
            ProviderReadBudget budget) {
        var page=store.retainedPage(provider,offering,after,size,epoch,budget);
        return new CandidatePage(page.items(),page.next(),page.epoch());
    }

    public List<RuntimeStore.Lease> candidateInstancesExact(String provider,Set<String> ids,
            ProviderReadBudget budget) {
        return store.retainedExact(provider,ids,budget);
    }

    /** Reobserve already admitted instance identities at the current lease tick.
     * Registry still compares the result with its authorized projection and
     * rechecks grants, publication head and mutation epoch before release. */
    public List<ProviderLease> reobserveSelectedInstances(String provider,Set<String> ids,
            ProviderReadBudget budget) {
        return reobservePage(provider,ids,budget).items();
    }

    /** Reobserve admitted identities and retain the actual observation instant. */
    public ProviderObservation reobservePage(String provider,Set<String> ids,ProviderReadBudget budget) {
        return store.observeVerified(store.retainedExact(provider,ids,budget),budget);
    }

    public long candidateEpoch() { return store.candidateEpoch(); }

    /** Untrusted provider lease candidates for one bounded Registry status projection. */
    public Set<String> candidateProviderOfferings(String provider,ProviderReadBudget budget) {
        var offerings=new TreeSet<String>();
        for (var candidate:store.retainedCandidates(Set.of(provider),budget)) {
            budget.examine();
            for (var offering:candidate.instance().offerings()) {
                budget.examine();
                offerings.add(offering);
            }
        }
        return Set.copyOf(offerings);
    }

    /** Observe the existing lease table over exact authorized pins. The trusted Registry
     * caller supplies both scoped publication facts and eligibility for the same read.
     * It must revalidate current authority and publication before releasing the observation. */
    public ProviderObservation observeProviderPins(PublishedFacts facts, Map<String,Set<String>> authorizedPins,
            Map<String,Boolean> eligibleOfferings, ProviderReadBudget budget) {
        return observeProviderPins(facts,authorizedPins,ignored -> eligibleOfferings,budget);
    }

    /** Evaluate publication eligibility only for retained, wholly visible candidate instances. */
    public ProviderObservation observeProviderPins(PublishedFacts facts, Map<String,Set<String>> authorizedPins,
            java.util.function.Function<Set<String>,Map<String,Boolean>> eligibility, ProviderReadBudget budget) {
        return observeProviderPins(facts,authorizedPins,eligibility,budget,null);
    }

    public ProviderObservation observeProviderPins(PublishedFacts facts, Map<String,Set<String>> authorizedPins,
            java.util.function.Function<Set<String>,Map<String,Boolean>> eligibility, ProviderReadBudget budget,
            Set<String> instanceIds) {
        var candidates = instanceIds==null ? store.retainedCandidates(authorizedPins.keySet(),budget)
                : authorizedPins.keySet().stream().flatMap(provider ->
                        store.retainedExact(provider,instanceIds,budget).stream()).toList();
        var visible = new ArrayList<RuntimeStore.Lease>();
        var offerings = new HashSet<String>();
        var verified = new ArrayList<RuntimeStore.Lease>();
        for (var candidate : candidates) {
            var pins = candidate.instance();
            var authorized = authorizedPins.get(candidate.provider());
            budget.examine();
            if (!authorized.contains(pins.asset()) || !visiblePins(pins.offerings(),authorized,budget)
                    || !visiblePins(pins.bindings(),authorized,budget)) continue;
            visible.add(candidate);
            offerings.addAll(pins.offerings());
        }
        var eligibleOfferings = offerings.isEmpty() ? Map.<String,Boolean>of() : eligibility.apply(offerings);
        for (var candidate : visible) {
            budget.examine();
            var pins = candidate.instance();
            try {
                verifyPins(facts,pins.composition(),pins.asset(),pins.offerings(),pins.bindings(),
                        candidate.provider(),null,null,budget.deadline(),eligibleOfferings,budget);
                verified.add(candidate);
            } catch (Ineligible ignored) { /* Stale or incomplete publication pins do not contribute. */ }
        }
        budget.checkpoint();
        return store.observeVerified(verified,budget);
    }

    private static boolean visiblePins(Set<String> pins, Set<String> authorized,
            ProviderReadBudget budget) {
        for (String pin : pins) {
            budget.examine();
            if (!authorized.contains(pin)) return false;
        }
        return true;
    }

    /** Exact trusted lookup. Empty means no eligible candidate. Inspection failure
     * propagates, leaving availability unknown. A null binding selects offering-level
     * availability. Two null pins select asset-level availability. Consumers enforce their own access policy. */
    public synchronized List<Availability> lookup(String provider,String asset,String offering,String binding) {
        return lookup(provider,asset,offering,binding,System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
    }

    /** Discovery lookup with the caller's absolute request deadline. */
    public synchronized List<Availability> lookup(String provider,String asset,String offering,String binding,long deadline) {
        if (binding != null && offering == null) throw new IllegalArgumentException("INVALID_REFERENCE");
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        var result = new ArrayList<Availability>();
        var candidates = store.candidates(provider,asset,offering,binding);
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        if (candidates.isEmpty()) return List.of();
        var revisions = new HashSet<String>();
        candidates.forEach(lease -> revisions.addAll(lease.instance().revisions()));
        var facts = journal.publishedFacts(revisions,deadline);
        for (var lease : candidates) {
            if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            try {
                var snapshot = verifyPins(facts,lease.instance().composition(),lease.instance().asset(),
                        lease.instance().offerings(),lease.instance().bindings(),provider,offering,binding,deadline);
                if (store.active(lease)) result.add(available(lease,snapshot));
            } catch (Ineligible ignored) { /* Candidate no longer published with these pins. */ }
        }
        return List.copyOf(result);
    }

    private static Availability available(RuntimeStore.Lease lease,UUID snapshot) {
        return new Availability(lease.provider(),lease.instance(),lease.expires(),snapshot,"ACTIVE");
    }

    private String provider(Principal caller,Operation operation,UUID correlation) {
        return security.provider(caller,operation,correlation).orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
    }

    private void authorize(Principal caller,Operation operation,RuntimeInstance instance,UUID correlation) {
        for (String id : instance.revisions()) security.authorize(caller,operation,id,
                new ResourceServer.Owned(org.karabakom.registry.SemanticRegistry.ownerOf(owners,id)),correlation).orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
    }

    private UUID verifiedSnapshot(RuntimeInstance instance,String provider,Principal caller,Operation operation,UUID correlation) {
        var facts = journal.publishedFacts(instance.revisions());
        try {
            UUID snapshot = verify(facts,instance,provider,null,null);
            // Stable resources and revision IRIs can have different namespace assignments.
            for (String id : instance.revisions()) {
                String stable = values(facts,id,ROOT+"core/isVersionOf").iterator().next();
                security.authorize(caller,operation,stable,new ResourceServer.Owned(org.karabakom.registry.SemanticRegistry.ownerOf(owners,stable)),correlation)
                        .orElseThrow(() -> new SecurityException("RESOURCE_DENIED"));
            }
            return snapshot;
        } catch (Ineligible invalid) {
            security.runtimeEvent(ResourceServer.RuntimeEvent.INELIGIBLE,provider);
            throw invalid;
        }
    }

    private UUID verify(PublishedFacts facts,RuntimeInstance instance,String provider,String offering,String binding) {
        return verifyPins(facts,instance.composition(),instance.asset(),instance.offerings(),instance.bindings(),provider,offering,binding);
    }

    /** Verify a catalog tuple using the same membership checks as a runtime instance, even
     * when no lease exists. A changed head makes the caller's earlier observation unusable. */
    public boolean currentlyPublished(UUID snapshot,String composition,String provider,String asset,String offering,String binding) {
        return currentlyPublished(snapshot,composition,provider,asset,offering,binding,
                System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
    }

    public boolean currentlyPublished(UUID snapshot,String composition,String provider,String asset,String offering,
            String binding,long deadline) {
        var pins = new HashSet<>(List.of(asset,offering));
        if (binding!=null) pins.add(binding);
        return currentlyPublished(new CatalogView(this,journal.publishedFacts(pins,deadline)),snapshot,composition,
                provider,asset,offering,binding,deadline);
    }

    /** One trusted current-membership read shared by candidates in a bounded Discovery projection. */
    public static final class CatalogView {
        private final RuntimeRegistry owner;
        private final PublishedFacts facts;
        private CatalogView(RuntimeRegistry owner,PublishedFacts facts) { this.owner = owner; this.facts = facts; }
    }

    public CatalogView catalogView(Set<String> pins,UUID snapshot) {
        return catalogView(pins,snapshot,System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
    }

    public CatalogView catalogView(Set<String> pins,UUID snapshot,long deadline) {
        var view = new CatalogView(this,journal.publishedFacts(pins,deadline));
        if (!snapshot.equals(view.facts.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        return view;
    }

    public boolean currentlyPublished(CatalogView view,UUID snapshot,String composition,String provider,
            String asset,String offering,String binding) {
        return currentlyPublished(view,snapshot,composition,provider,asset,offering,binding,
                System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
    }

    public boolean currentlyPublished(CatalogView view,UUID snapshot,String composition,String provider,
            String asset,String offering,String binding,long deadline) {
        if (view.owner != this) throw new IllegalArgumentException("INVALID_REFERENCE");
        var facts = view.facts;
        if (!snapshot.equals(facts.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        try {
            verifyPins(facts,composition,asset,Set.of(offering),binding==null ? Set.of() : Set.of(binding),
                    provider,offering,binding,deadline);
            return true;
        } catch (Ineligible ignored) { return false; }
    }

    /** Evaluate one projected candidate set and recheck the head before exposing any result. */
    public record PublicationPin(String provider,String asset,String offering,String binding) {}

    public Map<PublicationPin,Boolean> currentlyPublishedBatch(CatalogView view,UUID snapshot,
            String composition,Set<PublicationPin> pins,long deadline) {
        return currentlyPublishedBatch(view,snapshot,composition,pins,deadline,Map.of());
    }

    public Map<PublicationPin,Boolean> currentlyPublishedBatch(CatalogView view,UUID snapshot,
            String composition,Set<PublicationPin> pins,long deadline,Map<String,UUID> registrations) {
        if (view.owner != this) throw new IllegalArgumentException("INVALID_REFERENCE");
        var facts = view.facts;
        if (!snapshot.equals(facts.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        var offerings = new HashSet<String>();
        for (var pin : pins) offerings.add(pin.offering());
        var eligibility = publicationEligibility == null ? Map.<String,Boolean>of()
                : publicationEligibility.publicationEligibilityBatch(offerings,registrations,snapshot,deadline);
        var result = new HashMap<PublicationPin,Boolean>();
        for (var pin : pins) {
            try {
                verifyPins(facts,composition,pin.asset(),Set.of(pin.offering()),
                        pin.binding()==null ? Set.of() : Set.of(pin.binding()),pin.provider(),
                        pin.offering(),pin.binding(),deadline,eligibility);
                result.put(pin,true);
            } catch (Ineligible ignored) { result.put(pin,false); }
        }
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        if (!snapshot.equals(journal.currentHead(deadline)))
            throw new IllegalStateException("STALE_SNAPSHOT");
        return Map.copyOf(result);
    }

    private UUID verifyPins(PublishedFacts facts,String composition,String assetRevision,Set<String> offerings,
                            Set<String> bindings,String provider,String offering,String binding) {
        return verifyPins(facts,composition,assetRevision,offerings,bindings,provider,offering,binding,
                System.nanoTime()+java.time.Duration.ofSeconds(30).toNanos());
    }

    private UUID verifyPins(PublishedFacts facts,String composition,String assetRevision,Set<String> offerings,
                            Set<String> bindings,String provider,String offering,String binding,long deadline) {
        return verifyPins(facts,composition,assetRevision,offerings,bindings,provider,offering,binding,deadline,null);
    }

    private UUID verifyPins(PublishedFacts facts,String composition,String assetRevision,Set<String> offerings,
                            Set<String> bindings,String provider,String offering,String binding,long deadline,
                            Map<String,Boolean> eligibility) {
        return verifyPins(facts,composition,assetRevision,offerings,bindings,provider,offering,binding,deadline,eligibility,null);
    }

    private UUID verifyPins(PublishedFacts facts,String composition,String assetRevision,Set<String> offerings,
                            Set<String> bindings,String provider,String offering,String binding,long deadline,
                            Map<String,Boolean> eligibility,ProviderReadBudget budget) {
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        if (!composition.equals(facts.composition())) throw new Ineligible("COMPOSITION_MISMATCH");
        String asset = stable(facts,assetRevision,provider,budget);
        var types = values(facts,asset,TYPE);
        if (!types.contains(ROOT+"data/Dataset") && List.of("DigitalAsset","SoftwareSystem","Application","SoftwareService","AIAgent").stream()
                .noneMatch(t -> types.contains(ROOT+"asset/"+t))) throw new Ineligible("UNPUBLISHED_ASSET");
        var roles = values(facts,assetRevision,ROOT+"asset/hasProviderRole");
        for (String id : offerings) {
            if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            boolean eligible = publicationEligibility == null || (eligibility == null
                    ? publicationEligibility.nativePublicationEligible(id,facts.snapshot(),deadline)
                    : eligibility.getOrDefault(id,false));
            if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            if (!eligible)
                throw new Ineligible("UNPUBLISHED_OFFERING");
            var declaredRoles = values(facts,id,ROOT+"capability/providerDeclaration");
            var contracts = values(facts,id,ROOT+"capability/commitsToContractRevision");
            if (!values(facts,stable(facts,id,provider,budget),TYPE).contains(ROOT+"capability/CapabilityOffering")
                    || declaredRoles.size()!=1 || !roles.containsAll(declaredRoles)
                    || !values(facts,declaredRoles.iterator().next(),TYPE).contains(ROOT+"asset/ProviderRole")
                    || contracts.size()!=1 || !currentContract(facts,contracts.iterator().next()))
                throw new Ineligible("UNPUBLISHED_OFFERING");
        }
        for (String id : bindings) {
            if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            var exposed = values(facts,id,ROOT+"interface/exposesOfferingRevision");
            var contracts = values(facts,id,ROOT+"interface/implementsContractRevision");
            if (!values(facts,stable(facts,id,provider,budget),TYPE).contains(ROOT+"interface/ProtocolBinding")
                    || exposed.size()!=1 || contracts.size()!=1 || !offerings.containsAll(exposed)
                    || !contracts.equals(values(facts,exposed.iterator().next(),ROOT+"capability/commitsToContractRevision"))
                    || id.equals(binding) && !exposed.contains(offering)) throw new Ineligible("UNSUPPORTED_BINDING");
        }
        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        return facts.snapshot();
    }

    private static boolean currentContract(PublishedFacts facts,String revision) {
        var stable = values(facts,revision,ROOT+"core/isVersionOf");
        return stable.size()==1 && values(facts,revision,TYPE).contains(ROOT+"core/ResourceVersion")
                && values(facts,stable.iterator().next(),TYPE).contains(ROOT+"capability/CapabilityContract");
    }

    private String stable(PublishedFacts facts,String revision,String provider,ProviderReadBudget budget) {
        var ids = values(facts,revision,ROOT+"core/isVersionOf");
        if (ids.size()!=1 || !values(facts,revision,TYPE).contains(ROOT+"core/ResourceVersion"))
            throw new Ineligible("UNPUBLISHED_REVISION");
        var id = ids.iterator().next();
        if (!provider.equals(org.karabakom.registry.SemanticRegistry.ownerOf(owners,id,budget))
                || !provider.equals(org.karabakom.registry.SemanticRegistry.ownerOf(owners,revision,budget)))
            throw new Ineligible("RESOURCE_DENIED");
        return id;
    }

    private static Set<String> values(PublishedFacts facts,String subject,String predicate) {
        return facts.subjects().getOrDefault(subject,Map.of()).getOrDefault(predicate,Set.of());
    }

    private static final class Ineligible extends IllegalStateException {
        Ineligible(String diagnostic) { super(diagnostic); }
    }

    /** End all generations without touching the publication journal. */
    @Override public synchronized void close() { store.close(); }
}
