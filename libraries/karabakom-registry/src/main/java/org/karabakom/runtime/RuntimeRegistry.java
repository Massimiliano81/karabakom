// SPDX-License-Identifier: Apache-2.0
package org.karabakom.runtime;

import java.time.Instant;
import java.util.*;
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

    /** Exact trusted lookup. Empty means no eligible candidate. Inspection failure
     * propagates, leaving availability unknown. A null binding selects offering-level
     * availability. Two null pins select asset-level availability. Consumers enforce their own access policy. */
    public synchronized List<Availability> lookup(String provider,String asset,String offering,String binding) {
        if (binding != null && offering == null) throw new IllegalArgumentException("INVALID_REFERENCE");
        var result = new ArrayList<Availability>();
        var candidates = store.candidates(provider,asset,offering,binding);
        if (candidates.isEmpty()) return List.of();
        var revisions = new HashSet<String>();
        candidates.forEach(lease -> revisions.addAll(lease.instance().revisions()));
        var facts = journal.publishedFacts(revisions);
        for (var lease : candidates) {
            try {
                var snapshot = verify(facts,lease.instance(),provider,offering,binding);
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
        var pins = new HashSet<>(List.of(asset,offering));
        if (binding!=null) pins.add(binding);
        var facts = journal.publishedFacts(pins);
        if (!snapshot.equals(facts.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        try {
            verifyPins(facts,composition,asset,Set.of(offering),binding==null ? Set.of() : Set.of(binding),provider,offering,binding);
            return true;
        } catch (Ineligible ignored) { return false; }
    }

    private UUID verifyPins(PublishedFacts facts,String composition,String assetRevision,Set<String> offerings,
                            Set<String> bindings,String provider,String offering,String binding) {
        if (!composition.equals(facts.composition())) throw new Ineligible("COMPOSITION_MISMATCH");
        String asset = stable(facts,assetRevision,provider);
        var types = values(facts,asset,TYPE);
        if (!types.contains(ROOT+"data/Dataset") && List.of("DigitalAsset","SoftwareSystem","Application","SoftwareService","AIAgent").stream()
                .noneMatch(t -> types.contains(ROOT+"asset/"+t))) throw new Ineligible("UNPUBLISHED_ASSET");
        var roles = values(facts,assetRevision,ROOT+"asset/hasProviderRole");
        for (String id : offerings) {
            if (publicationEligibility != null && !publicationEligibility.nativePublicationEligible(id, facts.snapshot()))
                throw new Ineligible("UNPUBLISHED_OFFERING");
            var declaredRoles = values(facts,id,ROOT+"capability/providerDeclaration");
            var contracts = values(facts,id,ROOT+"capability/commitsToContractRevision");
            if (!values(facts,stable(facts,id,provider),TYPE).contains(ROOT+"capability/CapabilityOffering")
                    || declaredRoles.size()!=1 || !roles.containsAll(declaredRoles)
                    || !values(facts,declaredRoles.iterator().next(),TYPE).contains(ROOT+"asset/ProviderRole")
                    || contracts.size()!=1 || !currentContract(facts,contracts.iterator().next()))
                throw new Ineligible("UNPUBLISHED_OFFERING");
        }
        for (String id : bindings) {
            var exposed = values(facts,id,ROOT+"interface/exposesOfferingRevision");
            var contracts = values(facts,id,ROOT+"interface/implementsContractRevision");
            if (!values(facts,stable(facts,id,provider),TYPE).contains(ROOT+"interface/ProtocolBinding")
                    || exposed.size()!=1 || contracts.size()!=1 || !offerings.containsAll(exposed)
                    || !contracts.equals(values(facts,exposed.iterator().next(),ROOT+"capability/commitsToContractRevision"))
                    || id.equals(binding) && !exposed.contains(offering)) throw new Ineligible("UNSUPPORTED_BINDING");
        }
        return facts.snapshot();
    }

    private static boolean currentContract(PublishedFacts facts,String revision) {
        var stable = values(facts,revision,ROOT+"core/isVersionOf");
        return stable.size()==1 && values(facts,revision,TYPE).contains(ROOT+"core/ResourceVersion")
                && values(facts,stable.iterator().next(),TYPE).contains(ROOT+"capability/CapabilityContract");
    }

    private String stable(PublishedFacts facts,String revision,String provider) {
        var ids = values(facts,revision,ROOT+"core/isVersionOf");
        if (ids.size()!=1 || !values(facts,revision,TYPE).contains(ROOT+"core/ResourceVersion"))
            throw new Ineligible("UNPUBLISHED_REVISION");
        var id = ids.iterator().next();
        if (!provider.equals(org.karabakom.registry.SemanticRegistry.ownerOf(owners,id))
                || !provider.equals(org.karabakom.registry.SemanticRegistry.ownerOf(owners,revision)))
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
