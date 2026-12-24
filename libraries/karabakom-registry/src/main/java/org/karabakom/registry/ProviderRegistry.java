// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registry;

import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import com.google.gson.Gson;
import java.time.Instant;
import java.util.*;
import java.util.function.BiFunction;
import org.apache.jena.rdf.model.ModelFactory;
import org.karabakom.engine.explorer.AnnotationVocabulary;
import org.karabakom.engine.explorer.AnnotationVocabulary.Role;
import org.karabakom.integration.*;
import org.karabakom.persistence.*;
import org.karabakom.registration.SubmissionPolicy;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.security.ResourceServer;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;
import org.karabakom.setup.Installation.Sector;

/** Builds the Providers view from committed offering effects and active membership.
 * The existing Registry permission protects each receipt and every supporting resource.
 * Positions and response tokens are owned by the transport. */
public final class ProviderRegistry {
    private static final String ROOT = "https://karabakom.org/karabakom/ontology/";
    private static final String TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
    private final Tdb2KnowledgeStore store;
    private final SemanticRegistry registry;
    private final ResourceServer security;
    private final Map<String,String> owners;
    private final NavigableSet<String> providerIds;
    private final RuntimeRegistry runtime;
    private final List<Sector> sectors;
    private final Map<Sector,Map<String,String>> sectorRoots;
    private final SubmissionPolicy grammar = new SubmissionPolicy();

    /** Attach the view to the installation's Registry, security, and optional runtime owner. */
    public ProviderRegistry(Tdb2KnowledgeStore store, SemanticRegistry registry, ResourceServer security,
            Map<String,String> owners, RuntimeRegistry runtime) {
        this.store = store;
        this.registry = registry;
        this.security = security;
        this.owners = Map.copyOf(owners);
        this.runtime = runtime;
        sectors = store.installedSectors();
        sectorRoots = store.sectorOntologyRoots();
        var ids = new HashSet<String>();
        security.installationPolicy().providers().values().forEach(provider -> ids.add(provider.provider()));
        providerIds = Collections.unmodifiableNavigableSet(new TreeSet<>(ids));
    }

    /** Studio quality projection over the same publication and instance authority. */
    public Object quality(Principal caller,Map<String,String> request,UUID correlation,ProviderReadBudget budget) {
        return new SemanticQuality(store,registry,this,security,caller,correlation,budget).execute(request);
    }

    /** Sector context is independent of the visible provider inventory. */
    public List<Sector> installedSectors() { return sectors; }

    /** Provider state as observed through the caller's authorized scope. */
    public enum Visibility { CURRENT, WITHDRAWN }

    /** Origins supported by the governed registration lifecycle. */
    public enum Origin { NATIVE, OPENAPI, MCP, A2A }

    /** Public summary fields, with the time of the last attributable visible effect. */
    public record Summary(String providerId, String displayName, Visibility publicationState, List<Origin> origins,
            List<Sector> domains, RuntimeRegistry.LeaseStatus leaseStatus, String lastUpdated) {}

    /** One admitted literal with its original role and exact graph or source revision. */
    public record DisplayText(String value,String role,String source,String sourceRevision,String language,
            String predicate,String ontologyIri,String edition,String graphIri) {}

    /** Exact capabilities and current technical contract references. */
    public record Capability(String offeringIri, String offeringRevisionIri, String capabilityIri,
            String capabilityRevisionIri, String assetRevisionIri,DisplayText canonicalLabel,
            DisplayText canonicalDescription,DisplayText offeringName,DisplayText offeringDescription,
            DisplayText technicalName) {
        public Capability(String offeringIri,String offeringRevisionIri,String capabilityIri,
                String capabilityRevisionIri,String assetRevisionIri) {
            this(offeringIri,offeringRevisionIri,capabilityIri,capabilityRevisionIri,assetRevisionIri,
                    null,null,null,null,null);
        }
    }
    /** Disposable list row: identity and admitted offering text, when available. */
    public record CapabilityIdentity(String capabilityIri,String offeringIri,
            String offeringRevisionIri,String name,String description,UUID publicationId,
            String registrationRevision,String assetRevisionIri,Origin origin) {
        public CapabilityIdentity(String capabilityIri,String offeringIri,String revision,String name,String description) {
            this(capabilityIri,offeringIri,revision,name,description,null,null,null,null);
        }
        public CapabilityIdentity(String capabilityIri,String offeringIri,String offeringRevisionIri,String name) {
            this(capabilityIri,offeringIri,offeringRevisionIri,name,null);
        }
    }
    /** Logical candidate cursor; the transport seals its revision and publication head. */
    public record LightCapabilityCursor(String beforeEvent,String afterRevision) {}
    public record LightCapabilityPage(List<CapabilityIdentity> items,LightCapabilityCursor next,
            UUID snapshot,int examinedCandidates) {}
    public record LightProviderIdentity(String providerId,String displayName,String description,
            List<Origin> origins,String lastUpdated,RuntimeRegistry.LeaseStatus leaseStatus,
            Map<String,Map<String,String>> provenance) {
        public LightProviderIdentity(String providerId,String displayName,String description,
                List<Origin> origins,String lastUpdated,RuntimeRegistry.LeaseStatus leaseStatus) {
            this(providerId,displayName,description,origins,lastUpdated,leaseStatus,Map.of());
        }
    }
    public record LightProviderExact(LightProviderIdentity identity,UUID snapshot) {}
    public record LightProviderPage(List<String> providerIds,String next,UUID snapshot,int examinedProviders,
            int examinedEffects,Map<String,LightProviderIdentity> identities) {}
    public record ContractIdentity(String contractIri,String contractRevisionIri,
            String bindingRevisionIri,String name,String description,String version,Origin origin) {}
    public record LightHistoryIdentity(UUID eventId,String type,String at,String affectedReference,
            UUID registrationId,String registrationRevision,UUID successorPublicationId) {}
    public record LightHistoryPage(List<LightHistoryIdentity> items,String next,UUID snapshot,
            int examinedEvents,int examinedRevisions) {}
    public record LightHistoryDetail(History item,UUID snapshot) {}
    public record LightInstancePage(List<RuntimeRegistry.ProviderLease> items,String next,long epoch,
            UUID snapshot,Instant observedAt) {}
    public record LightSectionItem(Object item,String position) {}
    public record LightSectionPage(List<LightSectionItem> items,String next,UUID snapshot,int examinedCandidates) {}
    public record LightSectionDetail(Object item,UUID snapshot) {}
    private record SectionRow(Tdb2KnowledgeStore.SectionCandidate candidate,Object item) {}
    private record SectionBatch(List<SectionRow> rows,UUID snapshot,List<Grant> grants) {}
    private record SectionSelection(String kind,List<Tdb2KnowledgeStore.SectionCandidate> candidates) {}
    private record InstanceBatch(List<RuntimeRegistry.ProviderLease> items,UUID snapshot,List<Grant> grants) {}
    private record LightCandidate(UUID event,String revision,LightCapabilityCursor after) {}
    private record LightRow(LightCandidate candidate,CapabilityIdentity identity) {}
    private record ProviderWitness(boolean visible,int examinedEffects,LightProviderIdentity identity) {
        private ProviderWitness(boolean visible,int examinedEffects) { this(visible,examinedEffects,null); }
    }
    private record ProviderProjection(Provider provider,LightProviderIdentity identity) {}

    /** Intrinsic provider IDs only, admitted by an early current authorized witness. */
    public LightProviderPage lightProviderPage(Principal caller,String after,int size,String query,
            UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        return lightProviderPage(caller,after,size,query,null,null,null,expectedHead,correlation,budget);
    }

    public LightProviderPage lightProviderPage(Principal caller,String after,int size,String query,
            Origin origin,String domain,UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        return lightProviderPage(caller,after,size,query,origin,domain,null,expectedHead,correlation,budget);
    }

    public LightProviderPage lightProviderPage(Principal caller,String after,int size,String query,
            Origin origin,String domain,RuntimeRegistry.LeaseStatus lease,
            UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        return lightProviderPage(caller,after,size,query,origin,domain,lease,Visibility.CURRENT,
                expectedHead,correlation,budget);
    }

    public LightProviderPage lightProviderPage(Principal caller,String after,int size,String query,
            Origin origin,String domain,RuntimeRegistry.LeaseStatus lease,Visibility visibility,
            UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        if (size<1 || size>64 || query==null || query.codePointCount(0,query.length())>128)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        if (visibility==null)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        String normalizedQuery=query.toLowerCase(Locale.ROOT);
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        if (expectedHead!=null && !head.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var selected=new ArrayList<String>();
        var identities=new HashMap<String,LightProviderIdentity>();
        int examinedProviders=0,examinedEffects=0;
        for (String id:after==null?providerIds:providerIds.tailSet(after,false)) {
            boolean idMatches=id.toLowerCase(Locale.ROOT).contains(normalizedQuery);
            examinedProviders++;
            var witness=visibility==Visibility.CURRENT
                    ?admittedLightProvider(caller,id,origin,domain,head,correlation,budget)
                    :admittedWithdrawnProvider(caller,id,head,correlation,budget);
            if (visibility==Visibility.WITHDRAWN && witness.visible() && (origin!=null || domain!=null)
                    && !matchesWithdrawn(caller,id,origin,domain,head,correlation,budget)) continue;
            var identity=witness.identity();
            if (identity==null && witness.visible() && visibility==Visibility.CURRENT)
                identity=projectLightProviderIdentity(caller,id,head,correlation,budget);
            boolean textMatches=identity!=null && (identity.displayName()!=null
                    && identity.displayName().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                    || identity.description()!=null
                    && identity.description().toLowerCase(Locale.ROOT).contains(normalizedQuery));
            if (witness.visible() && (idMatches || textMatches)) {
                var observedLease=visibility==Visibility.CURRENT
                        ?lightProviderLeaseStatus(caller,id,correlation,budget)
                        :RuntimeRegistry.LeaseStatus.UNKNOWN;
                if (lease==null || lease==observedLease) {
                    selected.add(id);
                    identities.put(id,new LightProviderIdentity(id,identity==null?null:identity.displayName(),
                            identity==null?null:identity.description(),
                            identity==null?List.of():identity.origins(),
                            identity==null?null:identity.lastUpdated(),observedLease,
                            identity==null?Map.of():identity.provenance()));
                }
            }
            examinedEffects+=witness.examinedEffects();
            if (selected.size()>size) break;
        }
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        String next=selected.size()>size?selected.get(size-1):null;
        return new LightProviderPage(List.copyOf(selected.subList(0,Math.min(size,selected.size()))),
                next,head,examinedProviders,examinedEffects,Map.copyOf(identities));
    }

    /** Exact provider identity lookup, without a substring search page boundary. */
    public UUID lightProviderExact(Principal caller,String provider,UUID expectedHead,
            UUID correlation,ProviderReadBudget budget) {
        return lightProviderExact(caller,provider,Visibility.CURRENT,expectedHead,correlation,budget);
    }

    public UUID lightProviderExact(Principal caller,String provider,Visibility visibility,UUID expectedHead,
            UUID correlation,ProviderReadBudget budget) {
        return lightProviderExactIdentity(caller,provider,visibility,expectedHead,correlation,budget).snapshot();
    }

    public LightProviderExact lightProviderExactIdentity(Principal caller,String provider,Visibility visibility,
            UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider)) throw new NoSuchElementException();
        if (visibility==null) throw new IllegalArgumentException("MALFORMED_REQUEST");
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        if (expectedHead!=null && !head.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var witness=visibility==Visibility.CURRENT
                ?admittedLightProvider(caller,provider,null,null,head,correlation,budget)
                :admittedWithdrawnProvider(caller,provider,head,correlation,budget);
        if (!witness.visible())
            throw new NoSuchElementException();
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var identity=witness.identity();
        if (identity==null && visibility==Visibility.CURRENT)
            identity=projectLightProviderIdentity(caller,provider,head,correlation,budget);
        var lease=visibility==Visibility.CURRENT
                ?lightProviderLeaseStatus(caller,provider,correlation,budget)
                :RuntimeRegistry.LeaseStatus.UNKNOWN;
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        return new LightProviderExact(new LightProviderIdentity(provider,
                identity==null?null:identity.displayName(),identity==null?null:identity.description(),
                identity==null?List.of():identity.origins(),identity==null?null:identity.lastUpdated(),lease,
                identity==null?Map.of():identity.provenance()),head);
    }

    private ProviderWitness admittedLightProvider(Principal caller,String provider,Origin origin,String domain,UUID head,
            UUID correlation,ProviderReadBudget budget) {
        if (origin!=null && !store.journalProviderMayHaveOrigin(provider,origin.name(),budget))
            return new ProviderWitness(false,0);
        String position=null;
        int examined=0;
        boolean originFound=origin==null,domainFound=domain==null;
        boolean sawVisible=false,anyClassified=false;
        LightProviderIdentity identity=null;
        while (true) {
            var raw=store.journalProviderPhysicalPage(provider,position,2,budget);
            if (raw.decisions().isEmpty()) return new ProviderWitness(
                    sawVisible && originFound && domain!=null && domain.equals("UNCLASSIFIED")
                            && !anyClassified,examined,identity);
            examined++;
            var first=raw.decisions().getFirst();
            boolean soleEffect=examined==1 && raw.decisions().size()==1;
            var exact=new HashSet<>(raw.revisions().getOrDefault(first.id(),Set.of()));
            boolean uniqueAssetWitness=soleEffect && exact.size()==1;
            var candidate=projectLightCapabilityCandidates(caller,provider,exact,correlation,budget,
                    (view,metadata) -> {
                        if (!head.equals(view.snapshot()))
                            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                        var selected=view.providers().get(provider);
                        return selected!=null && selected.summary().publicationState()==Visibility.CURRENT
                                ? new ProviderProjection(selected,soleEffect
                                        ?metadata.providerIdentity(selected,uniqueAssetWitness):null) : null;
                    });
            if (candidate!=null) {
                sawVisible=true;
                if (soleEffect) identity=candidate.identity();
                if (!candidate.provider().summary().domains().isEmpty()) anyClassified=true;
                if (origin!=null && candidate.provider().summary().origins().contains(origin)) originFound=true;
                if (domain!=null && !domain.equals("UNCLASSIFIED")
                        && candidate.provider().summary().domains().stream().anyMatch(value -> value.name().equals(domain)))
                    domainFound=true;
                if (originFound && domainFound && !"UNCLASSIFIED".equals(domain))
                    return new ProviderWitness(true,examined,identity);
            }
            position=raw.positions().get(first.id());
        }
    }

    /** Aggregate a small provider's admitted current effects without an unbounded page read. */
    private LightProviderIdentity projectLightProviderIdentity(Principal caller,String provider,UUID head,
            UUID correlation,ProviderReadBudget budget) {
        var raw=store.journalProviderPhysicalPage(provider,null,5,budget);
        if (raw.decisions().isEmpty() || raw.decisions().size()==5) return null;
        var exact=new HashSet<String>();
        raw.revisions().values().forEach(exact::addAll);
        return projectLightCapabilityCandidates(caller,provider,exact,correlation,budget,
                (view,metadata) -> {
                    if (!head.equals(view.snapshot()))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    var selected=view.providers().get(provider);
                    return selected!=null && selected.summary().publicationState()==Visibility.CURRENT
                            ?metadata.providerIdentity(selected,false):null;
                });
    }

    private RuntimeRegistry.LeaseStatus lightProviderLeaseStatus(Principal caller,String provider,
            UUID correlation,ProviderReadBudget budget) {
        if (runtime==null) return RuntimeRegistry.LeaseStatus.UNKNOWN;
        var status=RuntimeRegistry.LeaseStatus.UNKNOWN;
        String after=null;
        long epoch=runtime.candidateEpoch();
        UUID head=store.currentHead(budget);
        do {
            var raw=runtime.candidateInstancePage(provider,null,after,16,epoch,budget);
            if (raw.items().isEmpty()) break;
            var ids=new TreeSet<String>();
            for (var candidate:raw.items()) ids.add(candidate.instance().instanceId());
            var batch=instanceBatch(caller,provider,null,null,ids,correlation,budget);
            if (!head.equals(batch.snapshot()) || epoch!=runtime.candidateEpoch())
                throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
            for (var item:batch.items())
                if (item.leaseStatus().ordinal()>status.ordinal()) status=item.leaseStatus();
            after=raw.next();
        } while (after!=null && status!=RuntimeRegistry.LeaseStatus.ACTIVE);
        return status;
    }

    private boolean matchesWithdrawn(Principal caller,String provider,Origin origin,String domain,UUID head,
            UUID correlation,ProviderReadBudget budget) {
        String after=null;
        boolean originFound=origin==null,domainFound=domain==null;
        boolean unclassified="UNCLASSIFIED".equals(domain);
        while (true) {
            var batch=store.journalProviderOrderedCandidates(provider,after,16,budget);
            if (batch.isEmpty()) break;
            var pins=new HashSet<String>();
            for (var candidate:batch) pins.add(candidate.revisionIri());
            var summary=projectLightCapabilityCandidates(caller,provider,pins,correlation,budget,(view,metadata) -> {
                if (!head.equals(view.snapshot())) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                var selected=view.providers().get(provider);
                return selected==null?null:selected.summary();
            });
            if (summary!=null && summary.publicationState()==Visibility.WITHDRAWN) {
                if (unclassified && !summary.domains().isEmpty()) return false;
                if (origin!=null && summary.origins().contains(origin)) originFound=true;
                if (summary.domains().stream().anyMatch(value -> value.name().equals(domain))) domainFound=true;
                if (originFound && domainFound) return true;
            }
            if (batch.size()<16) break;
            after=batch.getLast().revisionIri();
        }
        return originFound && (domainFound || unclassified);
    }

    private ProviderWitness admittedWithdrawnProvider(Principal caller,String provider,UUID head,
            UUID correlation,ProviderReadBudget budget) {
        var current=admittedLightProvider(caller,provider,null,null,head,correlation,budget);
        if (current.visible()) return new ProviderWitness(false,current.examinedEffects());
        int examined=current.examinedEffects();
        String after=null;
        while (true) {
            var history=lightHistoryPage(caller,provider,after,16,head,correlation,budget);
            examined+=history.examinedEvents();
            var withdrawal=history.items().stream().filter(item -> item.type().equals("WITHDRAWAL")
                    || item.type().equals("SUPERSESSION")).findFirst();
            if (withdrawal.isPresent())
                return new ProviderWitness(true,examined,new LightProviderIdentity(provider,null,null,
                        List.of(),withdrawal.get().at(),RuntimeRegistry.LeaseStatus.UNKNOWN));
            if (history.next()==null) return new ProviderWitness(false,examined);
            after=history.next();
        }
    }

    /** One event row contributes only after an authorized historical revision witness. */
    public LightHistoryPage lightHistoryPage(Principal caller,String provider,String after,int size,
            UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        return lightHistoryPage(caller,provider,null,after,size,expectedHead,correlation,budget);
    }

    /** A selected offering's historical events use the same bounded candidate traversal. */
    public LightHistoryPage lightHistoryPage(Principal caller,String provider,String selectedRevision,
            String after,int size,UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        return lightHistoryPage(caller,provider,selectedRevision,null,null,after,size,expectedHead,correlation,budget);
    }

    /** Resolve canonical capability filters against the event's own snapshot. */
    public LightHistoryPage lightHistoryPage(Principal caller,String provider,String selectedRevision,
            UUID publication,String capability,String after,int size,UUID expectedHead,UUID correlation,
            ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || size<1 || size>16)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        if (selectedRevision!=null && (selectedRevision.isBlank() || selectedRevision.length()>1024))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        if (expectedHead!=null && !head.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        UUID registration=null;
        if (publication!=null) {
            var target=store.journalProviderPhysicalEvent(provider,publication,budget);
            if (target.decisions().isEmpty() || !"PUBLISHED".equals(target.decisions().getFirst().state()))
                throw new NoSuchElementException();
            lightHistoryDetail(caller,provider,publication,head,correlation,budget);
            registration=target.decisions().getFirst().registration();
        }
        var rows=new ArrayList<LightHistoryIdentity>();
        var positions=new ArrayList<String>();
        int examinedEvents=0,examinedRevisions=0;
        String scan=after;
        boolean bounded=false;
        while (rows.size()<size+1) {
            var raw=store.journalProviderHistoryPage(provider,scan,1,budget);
            if (raw.decisions().isEmpty()) break;
            var representatives=new HashSet<String>();
            var wanted=new HashSet<UUID>();
            for (var event:raw.decisions()) {
                if (registration!=null && !registration.equals(event.registration())
                        && !("SUPERSEDED".equals(event.state()) && publication.toString().equals(event.evidence())))
                    continue;
                var revisions=new TreeSet<>(raw.revisions().get(event.id()));
                if (selectedRevision!=null && !revisions.contains(selectedRevision)) continue;
                wanted.add(event.id());
                if (!revisions.isEmpty()) {
                    if (selectedRevision!=null) representatives.add(selectedRevision);
                    else representatives.addAll(revisions);
                    examinedRevisions+=representatives.size();
                }
            }
            Map<UUID,LightHistoryIdentity> visible=Map.of();
            var remaining=representatives.iterator();
            while (remaining.hasNext() && visible.isEmpty())
                visible=projectHistoryCandidates(caller,provider,nextPins(remaining,budget),correlation,budget,
                            (view,metadata) -> {
                                if (!head.equals(view.snapshot()))
                                    throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                                var selected=view.providers().get(provider);
                                var result=new HashMap<UUID,LightHistoryIdentity>();
                                if (selected!=null) for (var item:selected.history())
                                    if (wanted.contains(item.eventId()) && (capability==null ||
                                            metadata.read.historyOfferings.getOrDefault(item.eventId(),Map.of())
                                                    .values().stream().anyMatch(value ->
                                                            capability.equals(value.capability().capabilityIri()))))
                                        result.put(item.eventId(),new LightHistoryIdentity(
                                                item.eventId(),item.type(),item.at(),
                                                raw.revisions().get(item.eventId()) != null
                                                        && raw.revisions().get(item.eventId()).size()==1
                                                        && item.revisions().size()==1
                                                        && raw.revisions().get(item.eventId()).contains(
                                                                item.revisions().getFirst().revisionIri())
                                                        ?item.revisions().getFirst().revisionIri():null,
                                                item.registrationId(),metadata.read.readIntake(item.registrationId())
                                                        .envelope().revision(),null));
                                return result;
                            });
            for (var event:raw.decisions()) {
                examinedEvents++;
                var item=visible.get(event.id());
                if (item!=null) {
                    if ("SUPERSEDED".equals(event.state())) {
                        UUID successor=UUID.fromString(event.evidence());
                        try {
                            lightHistoryDetail(caller,provider,successor,head,correlation,budget);
                            item=new LightHistoryIdentity(item.eventId(),item.type(),item.at(),item.affectedReference(),
                                    item.registrationId(),item.registrationRevision(),successor);
                        } catch (NoSuchElementException hidden) { /* No edge to a hidden publication. */ }
                    }
                    rows.add(item);
                    positions.add(raw.positions().get(event.id()));
                }
                scan=raw.positions().get(event.id());
                if (rows.size()>size) break;
            }
            if (rows.size()>size) break;
            // A historical event can carry a large immutable graph scope. Keep one
            // authorized lookahead so a short page never claims the collection ended.
            if (rows.size()>1 && budget.examined()>5_500) {
                bounded=true;
                break;
            }
        }
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        int visible=bounded?rows.size()-1:Math.min(size,rows.size());
        String next=bounded || rows.size()>size?positions.get(visible-1):null;
        return new LightHistoryPage(List.copyOf(rows.subList(0,visible)),
                next,head,examinedEvents,examinedRevisions);
    }

    public LightHistoryDetail lightHistoryDetail(Principal caller,String provider,UUID eventId,
            UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || eventId==null)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        if (expectedHead!=null && !head.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var raw=store.journalProviderPhysicalEvent(provider,eventId,budget);
        if (raw.decisions().isEmpty() || raw.revisions().get(eventId).isEmpty())
            throw new NoSuchElementException();
        History detail=null;
        var remaining=raw.revisions().get(eventId).iterator();
        while (remaining.hasNext() && detail==null)
            detail=projectHistoryCandidates(caller,provider,nextPins(remaining,budget),correlation,budget,
                (view,metadata) -> {
                    if (!head.equals(view.snapshot()))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    var selected=view.providers().get(provider);
                    if (selected==null) return null;
                    return selected.history().stream().filter(item -> item.eventId().equals(eventId))
                            .findFirst().map(metadata::history).orElse(null);
                });
        if (detail==null) throw new NoSuchElementException();
        // Only disclose the decision mode on an authorized publication detail, never a reviewer identity.
        if (detail.registrationId()!=null && Set.of("PUBLICATION","REVISION").contains(detail.type())) {
            budget.examine();
            var effect=raw.decisions().getFirst();
            var mode=store.confirmation(detail.registrationId())
                    .filter(value -> value.id().toString().equals(effect.evidence()))
                    .map(RegistryJournal.Confirmation::audit)
                    .map(RegistryJournal.ApprovalAudit::mode).orElse(null);
            if (mode!=null) detail=new History(detail.eventId(),detail.registrationId(),detail.type(),
                    detail.at(),detail.revisions(),mode);
        }
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        return new LightHistoryDetail(detail,head);
    }

    /** Current publication identity, derived only from admitted offering anchors. */
    public record Publication(UUID publicationId,String at,Origin origin,String registrationRevision,
            String declaredVersion) {}
    /** Historical outcomes for one visible current publication. No private evidence is released. */
    public record PublicationValidation(UUID publicationId, UUID snapshot, Map<String,String> checks) {}

    /** Use the selector's current capability anchors and grant checks, even for an old event ID.
     * Hidden and superseded publications are absent. A changed head or authority fails the read. */
    public PublicationValidation publicationValidation(Principal caller, String provider, UUID publication,
            UUID correlation, ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || publication==null)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        var raw=store.journalProviderPhysicalEvent(provider,publication,budget);
        if (raw.decisions().isEmpty() || !"PUBLISHED".equals(raw.decisions().getFirst().state()))
            throw new NoSuchElementException();
        var effect=raw.decisions().getFirst();
        var registration=effect.registration();
        var remaining=raw.revisions().get(publication).iterator();
        while (remaining.hasNext()) {
            var result=projectLightCapabilityCandidates(caller,provider,nextPins(remaining,budget),
                    correlation,budget,(view,metadata) -> {
                if (!head.equals(view.snapshot())) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                var selected=view.providers().get(provider);
                if (selected==null) return null;
                for (var cap:selected.capabilities()) {
                    budget.examine();
                    var pin=cap.offeringRevisionIri();
                    if (!publication.equals(selected.anchors().get(pin))) continue;
                    var intake=metadata.read.currentIntakes.get(pin);
                    if (intake==null || !registration.equals(intake.envelope().id())) continue;
                    // Intake already verified the confirmation, packet and compiled digest under these grants.
                    var checks = intake.confirmedBy()!=null && intake.confirmedBy().toString().equals(effect.evidence())
                            ? QualificationChecks.compiled() : traditionalValidation(effect,head,budget);
                    return new PublicationValidation(publication,head,checks);
                }
                return null;
            });
            if (result==null) continue;
            if (!head.equals(store.currentHead(budget))
                    || !authority.equals(security.registryReadResources(caller,correlation)))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            return result;
        }
        throw new NoSuchElementException();
    }

    private Map<String,String> traditionalValidation(RegistryJournal.Decision effect, UUID head,
            ProviderReadBudget budget) {
        budget.examine();
        if (store.confirmation(effect.registration()).isPresent()) return Map.of();
        var inspection=store.inspect(effect.registration());
        if (!head.equals(inspection.head()) || !inspection.latest().filter(effect::equals).isPresent()
                || inspection.approval().isEmpty() || inspection.validation().isEmpty()) return Map.of();
        var approval=inspection.approval().get();
        var validation=inspection.validation().get();
        if (!"APPROVED".equals(approval.state()) || !"VALIDATED".equals(validation.state())) return Map.of();
        for (var decision:List.of(approval,validation)) {
            budget.examine();
            if (!effect.registration().equals(decision.registration())
                    || !Objects.equals(effect.base(),decision.base())
                    || !Objects.equals(effect.plan(),decision.plan())
                    || !Objects.equals(effect.policy(),decision.policy())) return Map.of();
        }
        // The traditional VALIDATED decision follows candidate SHACL and reference
        // validation. It does not attest automatic matching or compilation.
        return Map.of("admission","PASSED","shacl","PASSED","dependencies","PASSED");
    }

    public record PublicationPage(List<Publication> items,String next,UUID snapshot) {}

    /** Walk ordered events without requiring permission to inspect historical effects. */
    public PublicationPage publications(Principal caller,String provider,String after,int size,UUID expectedHead,
            UUID correlation,ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || size<1 || size>16)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        if (expectedHead!=null && !head.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var rows=new ArrayList<Publication>();
        String scan=after,next=null;
        while (rows.size()<=size) {
            var raw=store.journalProviderHistoryPage(provider,scan,1,budget);
            if (raw.decisions().isEmpty()) break;
            var event=raw.decisions().getFirst();
            scan=raw.positions().get(event.id());
            if (!"PUBLISHED".equals(event.state())) continue;
            var pins=raw.revisions().get(event.id());
            var remaining=pins.iterator();
            Publication row=null;
            while (remaining.hasNext()) {
                var batch=nextPins(remaining,budget);
                var part=projectLightCapabilityCandidates(caller,provider,batch,
                    correlation,budget,(view,metadata) -> {
                        if (!head.equals(view.snapshot())) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                        var selected=view.providers().get(provider);
                        if (selected==null) return null;
                        var versions=new HashSet<String>();
                        Intake intake=null;
                        for (var cap:selected.capabilities()) {
                            budget.examine();
                            String pin=cap.offeringRevisionIri();
                            if (!event.id().equals(selected.anchors().get(pin))) continue;
                            intake=metadata.read.currentIntakes.get(pin);
                            versions.add(metadata.declaredVersion(selected,pin,intake));
                        }
                        return intake==null?null:new Publication(event.id(),event.time(),intake.origin(),
                                intake.envelope().revision(),versions.size()==1?versions.iterator().next():null);
                    });
                if (row==null) row=part;
                else if (part!=null && !Objects.equals(row.declaredVersion(),part.declaredVersion()))
                    row=new Publication(row.publicationId(),row.at(),row.origin(),row.registrationRevision(),null);
                if (row!=null && row.declaredVersion()==null) break;
            }
            if (row!=null) {
                rows.add(row);
                if (rows.size()==size) next=scan;
            }
        }
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        return new PublicationPage(List.copyOf(rows.subList(0,Math.min(rows.size(),size))),
                rows.size()>size?next:null,head);
    }

    private static Set<String> nextPins(Iterator<String> remaining,ProviderReadBudget budget) {
        var batch=new HashSet<String>();
        while (remaining.hasNext() && batch.size()<16) {
            budget.examine();
            batch.add(remaining.next());
        }
        return batch;
    }

    private List<LightCandidate> lightCandidates(String provider,LightCapabilityCursor from,int limit,
            ProviderReadBudget budget) {
        var result=new ArrayList<LightCandidate>();
        var batch=store.journalProviderOrderedCandidates(provider,from.beforeEvent(),limit,budget);
        for (var item:batch) {
            String revision=item.revisionIri();
            result.add(new LightCandidate(null,revision,new LightCapabilityCursor(revision,null)));
        }
        return List.copyOf(result);
    }

    /** Experimental bounded identity page; every raw revision still passes authoritative admission. */
    public LightCapabilityPage lightCapabilityPage(Principal caller,String provider,
            LightCapabilityCursor after,int size,UUID expectedHead,UUID correlation,ProviderReadBudget budget) {
        return lightCapabilityPage(caller,provider,after,size,"",expectedHead,correlation,budget);
    }

    public LightCapabilityPage lightCapabilityPage(Principal caller,String provider,
            LightCapabilityCursor after,int size,String query,UUID expectedHead,UUID correlation,
            ProviderReadBudget budget) {
        return lightCapabilityPage(caller,provider,after,size,query,null,expectedHead,correlation,budget);
    }

    /** Apply publication and text filters before completing a logical page. */
    public LightCapabilityPage lightCapabilityPage(Principal caller,String provider,
            LightCapabilityCursor after,int size,String query,UUID publication,UUID expectedHead,UUID correlation,
            ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || size<1 || size>16)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        if (query==null || query.length()>128) throw new IllegalArgumentException("MALFORMED_REQUEST");
        String normalizedQuery=query.strip().toLowerCase(Locale.ROOT);
        var authority=security.registryReadResources(caller,correlation);
        UUID head=store.currentHead(budget);
        if (expectedHead!=null && !head.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        LightCapabilityCursor scan=after==null?new LightCapabilityCursor(null,null):after;
        var rows=new ArrayList<LightRow>();
        int examined=0;
        while (rows.size()<size+1) {
            int requested=size+1-rows.size();
            var raw=lightCandidates(provider,scan,requested,budget);
            if (raw.isEmpty()) break;
            examined+=raw.size();
            scan=raw.getLast().after();
            var exact=new HashSet<String>();
            for (var item:raw) exact.add(item.revision());
            int already=rows.size();
            var admitted=projectLightCapabilityCandidates(caller,provider,exact,correlation,budget,
                    (view,metadata) -> {
                        if (!head.equals(view.snapshot()))
                            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                        var selected=view.providers().get(provider);
                        var byRevision=new HashMap<String,Capability>();
                        if (selected!=null) for (var item:selected.capabilities())
                            byRevision.put(item.offeringRevisionIri(),item);
                        var result=new ArrayList<LightRow>();
                        if (selected!=null) for (var candidate:raw) {
                            var item=byRevision.get(candidate.revision());
                            if (item==null || !selected.anchors().containsKey(candidate.revision())) continue;
                            UUID anchor=selected.anchors().get(candidate.revision());
                            if (publication!=null && !publication.equals(anchor)) continue;
                            int position=already+result.size();
                            CapabilityIdentity identity=(position<size || !normalizedQuery.isEmpty())
                                    ?metadata.capabilityIdentity(item)
                                    :new CapabilityIdentity(item.capabilityIri(),item.offeringIri(),
                                            item.offeringRevisionIri(),null);
                            if (!normalizedQuery.isEmpty() && (identity.name()==null
                                    || !identity.name().toLowerCase(Locale.ROOT).contains(normalizedQuery))) continue;
                            var intake=metadata.read.currentIntakes.get(candidate.revision());
                            result.add(new LightRow(candidate,new CapabilityIdentity(identity.capabilityIri(),
                                    identity.offeringIri(),candidate.revision(),identity.name(),identity.description(),
                                    anchor,intake.envelope().revision(),item.assetRevisionIri(),intake.origin())));
                            if (position==size) break;
                        }
                        return result;
                    });
            rows.addAll(admitted);
            if (raw.size()<requested) break;
        }
        if (!head.equals(store.currentHead(budget))
                || !authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var visible=new ArrayList<CapabilityIdentity>();
        for (int i=0;i<Math.min(size,rows.size());i++) {
            var item=rows.get(i).identity();
            if (item.name()==null || item.name().isBlank())
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            visible.add(item);
        }
        LightCapabilityCursor next=rows.size()>size?rows.get(size-1).candidate().after():null;
        return new LightCapabilityPage(List.copyOf(visible),next,head,examined);
    }
    /** Current contract evidence with optional visible acquisition pins. */
    public record Contract(String contractIri, String contractRevisionIri, Origin origin, String sourceId,
            String sourceRevision, String bindingRevisionIri,DisplayText title,DisplayText description,
            DisplayText version,DisplayText agentName,DisplayText agentDescription) {
        public Contract(String contractIri,String contractRevisionIri,Origin origin,String sourceId,
                String sourceRevision,String bindingRevisionIri) {
            this(contractIri,contractRevisionIri,origin,sourceId,sourceRevision,bindingRevisionIri,
                    null,null,null,null,null);
        }
    }
    /** Bounded functional facts for one selected, published contract. Missing directions remain explicit. */
    public record ContractDetail(Contract contract, List<Member> members) {}
    /** One published source member; descriptive skills do not imply an executable contract. */
    public record Member(String identity, String name, String description, String kind,
            Map<String,String> protocol, String inputState, List<Field> input,
            String outputState, List<Field> output) {}
    /** One declared position. Null requiredness means the source did not establish it. */
    public record Field(String name, String dataType, Boolean required, String cardinality,
            String description, String format, String sourceGroup, List<String> enumValues,
            boolean nullable, String structure) {}
    /** Visible published association evidence, independent of private review records. */
    public record Mapping(String offeringRevisionIri, String evidenceId, String targetIri,
            String edition, String category, List<String> targetSelector,DisplayText conceptLabel,
            DisplayText definition,DisplayText conceptDescription,String ontologyIri,
            String matchSource,Boolean humanConfirmed) {
        public Mapping(String offeringRevisionIri,String evidenceId,String targetIri,String edition,
                String category,List<String> targetSelector,DisplayText conceptLabel,DisplayText definition,
                DisplayText conceptDescription,String ontologyIri) {
            this(offeringRevisionIri,evidenceId,targetIri,edition,category,targetSelector,conceptLabel,definition,
                    conceptDescription,ontologyIri,null,null);
        }
        public Mapping(String offeringRevisionIri,String evidenceId,String targetIri,String edition,
                String category,List<String> targetSelector) {
            this(offeringRevisionIri,evidenceId,targetIri,edition,category,targetSelector,
                    null,null,null,null);
        }
    }
    /** One exact affected offering identity in an authorized event. */
    public record Revision(String iri, String revisionIri,DisplayText name) {
        public Revision(String iri,String revisionIri) { this(iri,revisionIri,null); }
    }
    /** Authorized publication history stripped of private journal evidence. */
    public record History(UUID eventId, UUID registrationId, String type, String at, List<Revision> revisions,
            String approvalMode) {
        public History(UUID eventId, UUID registrationId, String type, String at, List<Revision> revisions) {
            this(eventId,registrationId,type,at,revisions,null);
        }
    }

    /** Readiness and rows for transport. Anchors are internal, never serialized as DTOs. */
    public record Provider(Summary summary, List<Capability> capabilities, List<Contract> contracts,
            List<Mapping> semanticMapping, List<RuntimeRegistry.ProviderLease> instances, List<History> history,
            Map<String,UUID> anchors,Set<String> runtimePins) {}

    /** One authorized response view with a shared runtime observation. */
    public record View(Map<String,Provider> providers, Instant observedAt, boolean observed, boolean more,
            UUID snapshot) {}

    /** Search predicates and keyset boundary established by the transport. */
    public record SearchCriteria(String query,Visibility visibility,Origin origin,
            RuntimeRegistry.LeaseStatus lease,String domain,String after,int size) {}

    /** Verify live service entry when transport cannot proceed to a projection read. */
    public void requireRead(Principal caller,UUID correlation,ProviderReadBudget budget) {
        store.readPublishedRegistration(budget,() -> {
            budget.examine();
            security.govern(caller,Operation.READ,Set.of(),correlation);
            return null;
        });
    }

    /** Read all visible providers, one provider, or exact revisions from a saved page.
     * Rechecks contributing authority in a fresh storage transaction before return. */
    public View read(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, UUID correlation, ProviderReadBudget budget) {
        return read(caller,provider,exactRevisions,includeHistory,observeRuntime,false,null,correlation,budget);
    }

    /** Provider header requires only summary fields. With no installed sector roots,
     * domains are necessarily empty and mapping enrichment cannot change the header. */
    public View summary(Principal caller,String provider,boolean observeRuntime,UUID correlation,
            ProviderReadBudget budget) {
        if (!sectorRoots.isEmpty()) return read(caller,provider,Optional.empty(),false,observeRuntime,false,null,
                correlation,budget);
        return project(caller,provider,Optional.empty(),false,observeRuntime,false,null,
                correlation,budget,(view,metadata) -> view,"en",false,true);
    }

    /** Search projection retains exact page refresh pins without building mapping, history or instance sections. */
    public View search(Principal caller, boolean observeRuntime, UUID correlation, ProviderReadBudget budget) {
        return search(caller,Optional.empty(),observeRuntime,correlation,budget);
    }

    /** Epoch used to invalidate lease-filtered provider pages after runtime mutations. */
    public long runtimeEpoch() { return runtime==null?0:runtime.candidateEpoch(); }

    /** Filter and select the authorized keyset before completing page pin material. */
    public View search(Principal caller, SearchCriteria criteria, UUID correlation, ProviderReadBudget budget) {
        return read(caller,null,Optional.empty(),false,criteria.visibility() == Visibility.CURRENT,
                true,criteria,correlation,budget);
    }

    /** Recheck only revisions saved with a visible page for passive lease refresh. */
    public View search(Principal caller, Optional<Set<String>> exactRevisions, boolean observeRuntime,
            UUID correlation, ProviderReadBudget budget) {
        return read(caller,null,exactRevisions,false,observeRuntime,true,null,correlation,budget);
    }

    private View read(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,(view,metadata) -> view);
    }

    /** Select and enrich a Provider Detail page before its final grant and publication recheck.
     * The callback must page the captured view before invoking metadata reads. */
    public <T> T projectDetail(Principal caller,String provider,boolean includeHistory,boolean observeRuntime,
            String language,UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.empty(),includeHistory,observeRuntime,false,null,
                correlation,budget,projection,language);
    }

    /** Experimental selected capability identities before page enrichment. */
    public <T> T projectLightCapabilities(Principal caller,String provider,String language,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.empty(),false,false,false,null,
                correlation,budget,projection,language,false,sectorRoots.isEmpty());
    }

    /** Authoritative admission for an already bounded set of physical candidates. */
    public <T> T projectLightCapabilityCandidates(Principal caller,String provider,Set<String> revisions,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.of(Set.copyOf(revisions)),false,false,false,null,
                correlation,budget,projection,"en",false,sectorRoots.isEmpty());
    }

    private <T> T projectSelectedSection(Principal caller,String provider,String revision,String kind,
            List<Tdb2KnowledgeStore.SectionCandidate> candidates,String language,UUID correlation,
            ProviderReadBudget budget,
            BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.of(Set.of(revision)),false,false,false,null,
                correlation,budget,projection,language,"CONTRACT".equals(kind),false,null,
                new SectionSelection(kind,List.copyOf(candidates)));
    }

    /** Refill a selected contract or mapping page from verified ordered positions. */
    public LightSectionPage lightSectionPage(Principal caller,String provider,String revision,String kind,
            String after,int size,UUID expectedHead,String language,UUID correlation,
            ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || revision==null || revision.isBlank()
                || !Set.of("CONTRACT","MAPPING").contains(kind) || size<1 || size>16)
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        UUID snapshot=projectLightCapabilityCandidates(caller,provider,Set.of(revision),
                correlation,budget,
                (view,metadata) -> {
                    var selected=view.providers().get(provider);
                    if (selected==null || selected.capabilities().stream().noneMatch(item ->
                            revision.equals(item.offeringRevisionIri()))) throw new NoSuchElementException();
                    return view.snapshot();
                });
        if (expectedHead!=null && !snapshot.equals(expectedHead))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var visible=new ArrayList<SectionRow>();
        var pageGrants=new LinkedHashSet<Grant>();
        String position=after;
        int examined=0;
        Tdb2KnowledgeStore.SectionCandidate first=null;
        while (visible.size()<=size) {
            var raw=store.journalSectionCandidates(provider,revision,kind,position,
                    Math.min(16,size+1-visible.size()),budget);
            if (raw.isEmpty()) break;
            if (first==null) first=raw.getFirst();
            examined+=raw.size();
            var admitted=sectionBatch(caller,provider,revision,kind,raw,language,correlation,budget);
            if (!snapshot.equals(admitted.snapshot()))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            visible.addAll(admitted.rows());
            pageGrants.addAll(admitted.grants());
            position=raw.getLast().position();
        }
        if (visible.isEmpty() && after==null && kind.equals("CONTRACT")) {
            if (first==null) throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
            var unbound=new Tdb2KnowledgeStore.SectionCandidate(null,kind,revision,
                    first.contractIri(),first.contractRevision(),"",null,null,null,null,null);
            var admitted=sectionBatch(caller,provider,revision,kind,List.of(unbound),language,
                    correlation,budget);
            if (!snapshot.equals(admitted.snapshot()))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            visible.addAll(admitted.rows());
            pageGrants.addAll(admitted.grants());
        }
        var selected=visible.stream().limit(size+1L).toList();
        // Every batch already projects under a fresh read. Recheck its exact
        // collected grants after the last batch, before releasing any rows.
        for (var grant:pageGrants) {
            budget.examine();
            for (String ignored:grant.resources()) budget.examine();
            security.govern(caller,Operation.READ,grant.resources(),grant.generated(),correlation);
        }
        if (!snapshot.equals(store.currentHead(budget)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        boolean more=selected.size()>size;
        var page=selected.subList(0,Math.min(size,selected.size()));
        return new LightSectionPage(page.stream().map(row ->
                new LightSectionItem(row.item(),row.candidate().position())).toList(),
                more?page.getLast().candidate().position():null,snapshot,examined);
    }

    /** Resolve an explicitly selected row through bounded ordered positions. */
    public LightSectionDetail lightSectionDetail(Principal caller,String provider,String revision,
            String kind,String identity,String binding,String selectionKey,String language,UUID correlation,
            ProviderReadBudget budget) {
        if (provider==null || !providerIds.contains(provider) || revision==null || revision.isBlank()
                || !Set.of("CONTRACT","MAPPING").contains(kind)
                || identity==null || identity.isBlank()
                || (kind.equals("MAPPING") && (selectionKey==null || selectionKey.isBlank())))
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        UUID snapshot=sectionBatch(caller,provider,revision,kind,List.of(),language,correlation,budget)
                .snapshot();
        String position=null;
        var matches=new ArrayList<Tdb2KnowledgeStore.SectionCandidate>();
        boolean found=false;
        boolean past=false;
        if (selectionKey!=null) {
            var candidate=store.journalSectionCandidateAt(provider,revision,kind,selectionKey,budget);
            if (kind.equals("CONTRACT") ? !identity.equals(candidate.contractRevision())
                    || !Objects.equals(Objects.toString(binding,""),candidate.bindingRevision())
                    : !identity.equals(candidate.evidenceId()))
                throw new NoSuchElementException();
            matches.add(candidate);
        } else while (true) {
            var raw=store.journalSectionCandidates(provider,revision,kind,position,32,budget);
            if (raw.isEmpty()) break;
            for (var candidate:raw) {
                budget.examine();
                boolean same=kind.equals("CONTRACT")
                        ? identity.equals(candidate.contractRevision())
                                && (binding==null || binding.equals(candidate.bindingRevision()))
                        : identity.equals(candidate.evidenceId());
                if (same) { matches.add(candidate); found=true; }
                else if (found) { past=true; break; }
            }
            if (found && (binding!=null || past)) break;
            position=raw.getLast().position();
        }
        if (matches.isEmpty()) throw new NoSuchElementException();
        var detail=projectSelectedSection(caller,provider,revision,kind,matches,language,
                correlation,budget,
                (view,metadata) -> {
                    var selected=view.providers().get(provider);
                    if (selected==null || selected.summary().publicationState()!=Visibility.CURRENT
                            || selected.capabilities().stream().noneMatch(item ->
                                    revision.equals(item.offeringRevisionIri())))
                        throw new NoSuchElementException();
                    if (kind.equals("CONTRACT")) {
                        var contracts=selected.contracts().stream().filter(item ->
                                identity.equals(item.contractRevisionIri())
                                && (binding==null || binding.equals(item.bindingRevisionIri()))).toList();
                        if (contracts.isEmpty()) throw new NoSuchElementException();
                        return new LightSectionDetail(metadata.contractDetail(contracts),view.snapshot());
                    }
                    var candidate=matches.getFirst();
                    var mapping=selected.semanticMapping().stream().filter(item ->
                            revision.equals(item.offeringRevisionIri())
                            && candidate.evidenceId().equals(item.evidenceId())
                            && candidate.category().equals(item.category())
                            && candidate.selector().equals(new com.google.gson.Gson().toJson(item.targetSelector()))
                            && candidate.target().equals(item.targetIri())
                            && candidate.edition().equals(item.edition())).findFirst().orElseThrow();
                    return new LightSectionDetail(metadata.mapping(mapping),view.snapshot());
                });
        if (!snapshot.equals(detail.snapshot()) || !snapshot.equals(store.currentHead(budget)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        return detail;
    }

    private SectionBatch sectionBatch(Principal caller,String provider,String revision,String kind,
            List<Tdb2KnowledgeStore.SectionCandidate> candidates,String language,UUID correlation,
            ProviderReadBudget budget) {
        return projectSelectedSection(caller,provider,revision,kind,candidates,language,correlation,budget,
                (view,metadata) -> {
                    var selected=view.providers().get(provider);
                    if (selected==null || selected.summary().publicationState()!=Visibility.CURRENT
                            || selected.capabilities().stream().noneMatch(item ->
                                    revision.equals(item.offeringRevisionIri())))
                        throw new NoSuchElementException();
                    var rows=new ArrayList<SectionRow>();
                    for (var candidate:candidates) {
                        budget.examine();
                        if (kind.equals("CONTRACT")) {
                            for (var item:selected.contracts()) {
                                budget.examine();
                                if (!candidate.contractIri().equals(item.contractIri())
                                        || !candidate.contractRevision().equals(item.contractRevisionIri())
                                        || !Objects.equals(candidate.bindingRevision(),
                                                Objects.toString(item.bindingRevisionIri(),""))) continue;
                                var identity=metadata.contractIdentity(item,revision);
                                if (identity!=null) rows.add(new SectionRow(candidate,identity));
                            }
                        } else for (var item:selected.semanticMapping()) {
                            budget.examine();
                            if (revision.equals(item.offeringRevisionIri())
                                    && candidate.evidenceId().equals(item.evidenceId())
                                    && candidate.category().equals(item.category())
                                    && candidate.selector().equals(new com.google.gson.Gson().toJson(item.targetSelector()))
                                    && candidate.target().equals(item.targetIri())
                                    && candidate.edition().equals(item.edition()))
                                rows.add(new SectionRow(candidate,metadata.mapping(item,true)));
                        }
                    }
                    return new SectionBatch(List.copyOf(rows),view.snapshot(),
                            List.copyOf(metadata.read.allowed));
                });
    }

    /** Selected capability history is independent of its current list page. */
    public <T> T projectSelectedHistory(Principal caller,String provider,String revision,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.of(Set.of(revision)),true,false,false,null,
                correlation,budget,projection,"en",true,false);
    }

    public <T> T projectHistoryCandidates(Principal caller,String provider,Set<String> revisions,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.of(Set.copyOf(revisions)),true,false,false,null,
                correlation,budget,projection,"en",true,sectorRoots.isEmpty());
    }

    /** Admit the complete candidate lease pin set before observing a selected offering. */
    public <T> T projectSelectedInstances(Principal caller,String provider,String revision,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        var peers=runtime==null?Set.of(revision):runtime.candidateOfferingPeers(provider,revision,budget);
        T result=project(caller,provider,Optional.of(peers),false,true,false,null,
                correlation,budget,projection,"en",true,true);
        if (runtime!=null && !peers.equals(runtime.candidateOfferingPeers(provider,revision,budget)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        return result;
    }

    /** Admit only the lease pins selected by one bounded runtime candidate batch. */
    public <T> T projectSelectedInstances(Principal caller,String provider,String revision,
            Set<String> instanceIds,UUID correlation,ProviderReadBudget budget,
            BiFunction<View,DetailMetadata,T> projection) {
        return projectSelectedInstances(caller,provider,revision,null,instanceIds,correlation,budget,projection);
    }

    /** Resolve at most one current offering witness per unadvertised asset. */
    public <T> T projectSelectedInstances(Principal caller,String provider,String revision,UUID publication,
            Set<String> instanceIds,UUID correlation,ProviderReadBudget budget,
            BiFunction<View,DetailMetadata,T> projection) {
        if (runtime==null) throw new NoSuchElementException();
        long epoch=runtime.candidateEpoch();
        var candidates=runtime.candidateInstancesExact(provider,instanceIds,budget);
        var peers=new TreeSet<String>();
        if (revision!=null) peers.add(revision);
        UUID head=store.currentHead(budget);
        var assets=new HashSet<String>();
        for (var candidate:candidates) {
            budget.examine();
            var pins=candidate.instance();
            peers.addAll(pins.offerings());
            // Reverse joins are candidates only. Normal admission still checks the
            // asset, binding, publication and every advertised revision.
            if (pins.offerings().isEmpty()) assets.add(pins.asset());
            for (String binding:pins.bindings())
                peers.addAll(store.providerFactsSelected(head,binding,Set.of(ROOT+"interface/exposesOfferingRevision"),
                        budget).getOrDefault(ROOT+"interface/exposesOfferingRevision",Set.of()));
        }
        // Walk the ordered publication index in bounded slices. A shared role
        // can cover thousands of offerings, but presence needs only one proof.
        String after=null;
        while (!assets.isEmpty()) {
            var batch=store.journalProviderOrderedCandidates(provider,after,16,budget);
            if (batch.isEmpty()) break;
            var exact=new HashSet<String>();
            for (var entry:batch) exact.add(entry.revisionIri());
            var witnesses=projectLightCapabilityCandidates(caller,provider,exact,correlation,budget,
                    (view,metadata) -> {
                        if (!head.equals(view.snapshot())) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                        var found=new HashMap<String,String>();
                        for (var asset:assets) {
                            var anchors=metadata.read.assetWitnesses.getOrDefault(asset,Map.of());
                            String pin=publication==null?anchors.values().stream().findFirst().orElse(null)
                                    :anchors.get(publication);
                            if (pin!=null) found.put(asset,pin);
                        }
                        return found;
                    });
            peers.addAll(witnesses.values());
            assets.removeAll(witnesses.keySet());
            after=batch.getLast().revisionIri();
            if (batch.size()<16) break;
        }
        T result=project(caller,provider,Optional.of(Set.copyOf(peers)),false,true,false,null,
                correlation,budget,projection,"en",true,true,Set.copyOf(instanceIds));
        if (epoch!=runtime.candidateEpoch() || !head.equals(store.currentHead(budget))
                || !candidates.equals(runtime.candidateInstancesExact(provider,instanceIds,budget)))
            throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
        return result;
    }

    /** Refill a selected runtime page after caller and publication admission. */
    public LightInstancePage lightInstancePage(Principal caller,String provider,String revision,
            String after,int size,Long expectedEpoch,UUID expectedHead,UUID correlation,
            ProviderReadBudget budget) {
        return lightInstancePage(caller,provider,revision,null,after,size,expectedEpoch,expectedHead,correlation,budget);
    }

    /** Provider scope when revision is absent. Publication restricts exact authorized relationships. */
    public LightInstancePage lightInstancePage(Principal caller,String provider,String revision,UUID publication,
            String after,int size,Long expectedEpoch,UUID expectedHead,UUID correlation,
            ProviderReadBudget budget) {
        if (size<1 || size>16 || after!=null && after.isBlank())
            throw new IllegalArgumentException("MALFORMED_REQUEST");
        var authority=security.registryReadResources(caller,correlation);
        InstanceBatch initial;
        if (revision==null) {
            UUID head=store.currentHead(budget);
            if (!providerIds.contains(provider) || !admittedLightProvider(caller,provider,null,null,head,
                    correlation,budget).visible()) throw new NoSuchElementException();
            initial=new InstanceBatch(List.of(),head,List.of());
        } else {
            initial=projectLightCapabilityCandidates(caller,provider,Set.of(revision),correlation,budget,
                    (view,metadata) -> {
                        var selected=view.providers().get(provider);
                        if (selected==null || !selected.anchors().containsKey(revision)
                                || publication!=null && !publication.equals(selected.anchors().get(revision)))
                            throw new NoSuchElementException();
                        return new InstanceBatch(List.of(),view.snapshot(),List.copyOf(metadata.read.allowed));
                    });
        }
        if (runtime==null) return new LightInstancePage(List.of(),null,0,initial.snapshot(),null);
        UUID snapshot=initial.snapshot();
        if (expectedHead!=null && !expectedHead.equals(snapshot))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        var releaseGrants=new LinkedHashSet<>(initial.grants());
        var visible=new ArrayList<RuntimeRegistry.ProviderLease>();
        var version=expectedEpoch;
        String position=after;
        while (visible.size()<=size) {
            var raw=runtime.candidateInstancePage(provider,revision,position,
                    Math.min(16,size+1-visible.size()),version,budget);
            if (version==null) version=raw.epoch();
            if (raw.items().isEmpty()) break;
            var ids=new TreeSet<String>();
            for (var candidate:raw.items()) { budget.examine(); ids.add(candidate.instance().instanceId()); }
            var admitted=instanceBatch(caller,provider,revision,publication,ids,correlation,budget);
            if (!snapshot.equals(admitted.snapshot()))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            releaseGrants.addAll(admitted.grants());
            visible.addAll(admitted.items());
            if (raw.next()==null) break;
            position=raw.next();
        }
        var selected=visible.stream().limit(size+1L).toList();
        var grants=new ArrayList<ResourceServer.RegistryProjectionGrant>();
        for (var grant:releaseGrants) {
            budget.examine();
            for (String ignored:grant.resources()) budget.examine();
            grants.add(new ResourceServer.RegistryProjectionGrant(grant.resources(),grant.generated()));
        }
        if (!authority.equals(security.registryReadResources(caller,correlation)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        if (selected.isEmpty()) {
            security.governRegistryProjection(caller,Operation.READ,grants,correlation);
            if (runtime.candidateEpoch()!=version || !snapshot.equals(store.currentHead(budget)))
                throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
            return new LightInstancePage(List.of(),null,version,snapshot,Instant.now());
        }
        var finalIds=new TreeSet<String>();
        for (var item:selected) { budget.examine(); finalIds.add(item.instanceId()); }
        var observation=runtime.reobservePage(provider,finalIds,budget);
        if (!selected.equals(observation.items()))
            throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
        security.governRegistryProjection(caller,Operation.READ,grants,correlation);
        if (runtime.candidateEpoch()!=version || !snapshot.equals(store.currentHead(budget)))
            throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
        boolean more=selected.size()>size;
        return new LightInstancePage(List.copyOf(selected.subList(0,Math.min(size,selected.size()))),
                more?selected.get(size-1).instanceId():null,version,snapshot,observation.observedAt());
    }

    private InstanceBatch instanceBatch(Principal caller,String provider,String revision,UUID publication,Set<String> ids,
            UUID correlation,ProviderReadBudget budget) {
        return projectSelectedInstances(caller,provider,revision,publication,ids,correlation,budget,(view,metadata) -> {
            var selected=view.providers().get(provider);
            if (!view.observed()) throw new IllegalStateException("PROVIDER_RUNTIME_UNAVAILABLE");
            if (selected==null || selected.summary().publicationState()!=Visibility.CURRENT)
                return new InstanceBatch(List.of(),view.snapshot(),List.of());
            var items=selected.instances().stream().filter(item -> ids.contains(item.instanceId())
                    && (revision==null || item.offeringRevisionIris().contains(revision))
                    && metadata.matchesPublication(selected,item,publication))
                    .sorted(Comparator.comparing(RuntimeRegistry.ProviderLease::instanceId)).toList();
            return new InstanceBatch(items,view.snapshot(),List.copyOf(metadata.read.allowed));
        });
    }

    /** Contract identity and binding selection needs the admitted summary pins. */
    public <T> T projectLightContracts(Principal caller,String provider,String language,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.empty(),false,false,false,null,
                correlation,budget,projection,language,false,sectorRoots.isEmpty());
    }

    /** History section retains the same admission and final checks while loading only
     * the pins needed for event names and visibility. */
    public <T> T projectHistory(Principal caller,String provider,String language,UUID correlation,
            ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.empty(),true,false,false,null,
                correlation,budget,projection,language,true);
    }

    /** Contract sections use admitted pins and bindings; their metadata does not
     * depend on semantic mappings. */
    public <T> T projectCoreDetail(Principal caller,String provider,boolean observeRuntime,String language,
            UUID correlation,ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,Optional.empty(),false,observeRuntime,false,null,
                correlation,budget,projection,language,true);
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,projection,"en");
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection,String language) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,projection,language,false);
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection,
            String language,boolean coreOnly) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,projection,language,coreOnly,false);
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection,
            String language,boolean coreOnly,boolean summaryOnly) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,projection,language,coreOnly,summaryOnly,null);
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection,
            String language,boolean coreOnly,boolean summaryOnly,Set<String> instanceIds) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,projection,language,coreOnly,summaryOnly,instanceIds,null);
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection,
            String language,boolean coreOnly,boolean summaryOnly,Set<String> instanceIds,
            SectionSelection sectionSelection) {
        var read = new Read(caller,correlation,budget);
        read.coreOnly = coreOnly;
        read.summaryOnly = summaryOnly;
        read.runtimeCandidateIds = instanceIds;
        read.sectionSelection = sectionSelection;
        var captured = store.readPublishedRegistration(budget,
                () -> {
                    var view = read.capture(provider,exactRevisions,includeHistory,observeRuntime,search,criteria);
                    return new Projected<>(view.snapshot(),projection.apply(view.view(),
                            new DetailMetadata(read,view.snapshot(),language)));
                });
        T released = store.readPublishedRegistration(budget,() -> {
            read.authorize(new Grant(Set.of(),Map.of()));
            if (search && read.unrestrictedAdministrator) {
                for (var grant : read.allowed) {
                    budget.examine();
                    for (String ignored : grant.resources()) budget.examine();
                }
                security.governAdministratorProjection(caller,Operation.READ,
                        read.allowed.stream().map(Grant::resources).toList(),correlation);
            } else {
                var grants = new ArrayList<ResourceServer.RegistryProjectionGrant>();
                for (var grant : read.allowed) {
                    budget.examine();
                    for (String ignored : grant.resources()) budget.examine();
                    grants.add(new ResourceServer.RegistryProjectionGrant(grant.resources(),grant.generated()));
                }
                security.governRegistryProjection(caller,Operation.READ,grants,correlation);
            }
            if (!captured.snapshot().equals(store.currentHead(budget)))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            if (!read.runtimeEligibility.isEmpty() && !read.runtimeEligibility.equals(
                    registry.providerPublicationEligibility(read.runtimeEligibility.keySet(),captured.snapshot(),budget)))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            budget.checkpoint();
            return captured.value();
        });
        // A concurrent writer may commit while the final read transaction is open.
        // Compare once more after it closes so its snapshot cannot mask that commit.
        if (!captured.snapshot().equals(store.currentHead(budget)))
            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        budget.checkpoint();
        return released;
    }

    private record Captured(UUID snapshot, View view) {}
    private record Projected<T>(UUID snapshot,T value) {}

    /** Request-local descriptive reader available only during selected-page projection. */
    public final class DetailMetadata {
        private final Read read;
        private final UUID snapshot;
        private final String language;
        private DetailMetadata(Read read,UUID snapshot,String language) {
            this.read = read; this.snapshot = snapshot; this.language = language;
        }
        /** Exact registration scope only. Shared source grants may cover several offerings. */
        public List<String> registrationResources(Capability capability) {
            if (!read.caller.administrator()) throw new SecurityException("RESOURCE_DENIED");
            var intake = read.currentIntakes.get(capability.offeringRevisionIri());
            if (intake == null || intake.resources().isEmpty()) throw new NoSuchElementException();
            var resources = new TreeSet<String>();
            for (var resource : intake.resources()) {
                read.budget.examine();
                if (resource.length() > 512 || !resource.matches("urn:[A-Za-z0-9:_-]+"))
                    throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                resources.add(resource);
            }
            return List.copyOf(resources);
        }

        private final AnnotationVocabulary vocabulary = AnnotationVocabulary.defaults();
        private final Map<FactKey,Set<String>> graphCache = new HashMap<>();
        private final Map<UUID,Set<String>> eventGraphCache = new HashMap<>();
        private final Map<FactKey,List<Tdb2KnowledgeStore.ProviderAnnotation>> annotationCache = new HashMap<>();
        private final Map<String,Optional<JsonObject>> sourceCache = new HashMap<>();
        private final Map<UUID,List<JsonObject>> sourceDocuments = new HashMap<>();
        private final Map<UUID,Boolean> evidenceReady = new HashMap<>();

        private record SourceOperation(JsonObject document,JsonObject operation,String identity,Intake intake) {}

        private SourceOperation sourceOperation(String offeringRevision) {
            var intake = read.currentIntakes.get(offeringRevision);
            var bindings = read.offeringBindings.getOrDefault(offeringRevision,List.of());
            return sourceOperation(offeringRevision,intake,bindings);
        }

        private SourceOperation sourceOperation(String offeringRevision,Intake intake,List<String> bindings) {
            if (intake == null || intake.technical() == null) return null;
            if (bindings.isEmpty()) return null;
            var identities = new TreeSet<String>();
            for (String binding : bindings) {
                read.budget.examine();
                if (!offeringRevision.equals(intake.publishedOfferings().get(binding))) return null;
                String operation = intake.publishedOperations().get(binding);
                if (operation == null || !intake.compiledSubjects().contains(operation)) return null;
                String identity = intake.publishedIdentifiers().get(operation);
                if (identity == null) return null;
                identities.add(identity);
            }
            if (identities.size() != 1) return null;
            String identity = identities.first();
            JsonObject document = sourceCache.computeIfAbsent(intake.envelope().id()+"/"+identity,
                    ignored -> Optional.ofNullable(sourceDocument(intake,identity))).orElse(null);
            if (document == null || !document.has("operations")) return null;
            JsonObject operations = document.getAsJsonObject("operations");
            if (!operations.has(identity) || !operations.get(identity).isJsonObject()) return null;
            return new SourceOperation(document,operations.getAsJsonObject(identity),identity,intake);
        }

        /** Add only event-snapshot names whose original admission and provenance still exist. */
        public History history(History item) {
            UUID at = read.historySnapshots.get(item.eventId());
            if (at == null) return item;
            var intake = read.summaryCollection ? read.fullIntake(item.registrationId())
                    : read.readIntake(item.registrationId());
            var offerings = read.historyOfferings.getOrDefault(item.eventId(),Map.of());
            var revisions = new ArrayList<Revision>();
            for (var revision : item.revisions()) {
                read.budget.examine();
                var offering = offerings.get(revision.revisionIri());
                DisplayText name = null;
                if (offering != null && read.permits(read.grant(Set.of(revision.revisionIri()),intake))) {
                    if (intake.origin() == Origin.NATIVE) {
                        var graphs = nativeGraphs(item.eventId(),at,revision.revisionIri());
                        if (graphs.size() == 1) {
                            String graph = graphs.iterator().next();
                            name = select(at,revision.revisionIri(),graph,revision.revisionIri(),Role.LABEL);
                            if (name == null && revision.iri() != null
                                    && nativeGraphs(item.eventId(),at,revision.iri()).contains(graph))
                                name = select(at,revision.iri(),graph,revision.revisionIri(),Role.LABEL);
                        }
                    } else {
                        var selected = sourceOperation(revision.revisionIri(),intake,
                                offering.pins().bindingRevisions());
                        if (selected != null) name = sourceName(selected);
                    }
                }
                revisions.add(new Revision(revision.iri(),revision.revisionIri(),name));
            }
            return new History(item.eventId(),item.registrationId(),item.type(),item.at(),List.copyOf(revisions));
        }

        private DisplayText sourceName(SourceOperation selected) {
            var operation = selected.operation();
            return switch (selected.intake().origin()) {
                case OPENAPI -> {
                    var summary = sourceText(selected,operation,"summary",
                            "operations/"+selected.identity()+"/summary");
                    yield summary == null ? sourceText(selected,operation,"operationId",
                            "operations/"+selected.identity()+"/operationId") : summary;
                }
                case MCP -> {
                    var title = sourceText(selected,operation,"title",
                            "operations/"+selected.identity()+"/title");
                    if (title == null) title = sourceText(selected,operation.getAsJsonObject("annotations"),"title",
                            "operations/"+selected.identity()+"/annotations/title");
                    yield title == null ? sourceText(selected,operation,"name",
                            "operations/"+selected.identity()+"/name") : title;
                }
                case A2A -> sourceText(selected,operation,"name",
                        "operations/"+selected.identity()+"/name");
                default -> null;
            };
        }

        private JsonObject sourceDocument(Intake intake,String identity) {
            JsonObject selected = null;
            for (var document : sourceDocuments.computeIfAbsent(intake.envelope().id(),
                    ignored -> verifiedSourceDocuments(intake))) {
                read.budget.examine();
                var operations = document.getAsJsonObject("operations");
                if (operations == null || !operations.has(identity)) continue;
                if (selected != null && !selected.equals(document)) return null;
                selected = document;
            }
            return selected;
        }

        private List<JsonObject> verifiedSourceDocuments(Intake intake) {
            var technical = intake.technical();
            for (int i = 0; i < technical.configuration().length(); i += 32) read.budget.examine();
            var source = new Gson().fromJson(technical.configuration(),ContractSource.class);
            if (source == null || !source.id().equals(technical.source())
                    || !source.id().toString().equals(intake.envelope().source()))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            String owner = new Gson().toJson(List.of(technical.issuer(),technical.provider()));
            boolean available = evidenceReady.computeIfAbsent(intake.envelope().id(),ignored -> {
                read.budget.checkpoint();
                try {
                    byte[] evidence = store.readEvidence(() -> owner,source.id(),technical.attempt(),technical.digest());
                    for (int i = 0; i < evidence.length; i += 32) read.budget.examine();
                    return true;
                } catch (NoSuchElementException absent) { return false; }
            });
            if (!available || intake.assessments() == null) return List.of();
            var documents = new ArrayList<JsonObject>();
            for (var entry : intake.assessments().entrySet()) {
                read.budget.examine();
                var contract = entry.getValue().getAsJsonObject().getAsJsonObject("contract");
                if (contract == null || !contract.has("documentDigest")
                        || !technical.digest().equals(contract.get("documentDigest").getAsString())) continue;
                var metadata = contract.getAsJsonObject("technical");
                if (metadata == null || !metadata.has("contractJson")) continue;
                String json = metadata.get("contractJson").getAsString();
                for (int i = 0; i < json.length(); i += 32) read.budget.examine();
                var document = JsonParser.parseString(json).getAsJsonObject();
                if (!documents.contains(document)) documents.add(document);
            }
            read.budget.checkpoint();
            return List.copyOf(documents);
        }

        private DisplayText sourceText(SourceOperation selected,JsonObject object,String field,String role) {
            if (object == null || !object.has(field) || !object.get(field).isJsonPrimitive()
                    || !object.getAsJsonPrimitive(field).isString()) return null;
            String value = object.get(field).getAsString();
            read.budget.examine();
            if (value.isBlank()) return null;
            var intake = selected.intake();
            return new DisplayText(value,role,intake.envelope().source(),
                    "sha256:"+intake.technical().digest(),null,null,null,null,null);
        }

        /** Read only members proved by the selected published contract's offering bindings. */
        public ContractDetail contractDetail(List<Contract> published) {
            if (published.isEmpty()) throw new IllegalArgumentException("published contracts required");
            var item = published.getFirst();
            var members = new TreeMap<String,Member>();
            for (var publishedItem : published) for (String offeringRevision :
                    read.contractOffering.getOrDefault(publishedItem.contractRevisionIri(),Set.of())) {
                read.budget.examine();
                if (publishedItem.bindingRevisionIri() != null && !read.offeringBindings
                        .getOrDefault(offeringRevision,List.of()).contains(publishedItem.bindingRevisionIri()))
                    continue;
                var intake = read.currentIntakes.get(offeringRevision);
                if (intake == null || !authorizedMemberOwners(publishedItem,offeringRevision,intake))
                    throw new SecurityException("RESOURCE_DENIED");
                if (item.origin() == Origin.NATIVE) {
                    nativeMembers(publishedItem,offeringRevision,members);
                    continue;
                }
                var selected = sourceOperation(offeringRevision);
                if (selected == null || !selected.intake().origin().equals(item.origin())) continue;
                if (!Objects.equals(publishedItem.sourceId(),selected.intake().envelope().source())
                        || !Objects.equals(publishedItem.sourceRevision(),selected.intake().envelope().revision())) continue;
                if (publishedItem.bindingRevisionIri() != null && !read.offeringBindings
                        .getOrDefault(offeringRevision,List.of()).contains(publishedItem.bindingRevisionIri())) continue;
                for (var entry : selected.intake().assessments().entrySet()) {
                    read.budget.examine();
                    JsonObject assessment = entry.getValue().getAsJsonObject();
                    JsonObject contract = assessment.getAsJsonObject("contract");
                    if (contract == null || !contract.has("documentDigest")
                            || !selected.intake().technical().digest().equals(contract.get("documentDigest").getAsString())) continue;
                    chargeText(contract.toString());
                    var normalized = new Gson().fromJson(contract,NormalizedTechnicalContract.class);
                    if (!selected.intake().envelope().revision().equals(normalized.revision())) continue;
                    for (var operation : normalized.operations()) {
                        read.budget.examine();
                        if (!operation.identity().equals(selected.identity())) continue;
                        Member member = member(selected,operation);
                        Member previous = members.putIfAbsent(member.identity(),member);
                        if (previous != null && !previous.equals(member))
                            throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    }
                }
            }
            return new ContractDetail(functionalContract(item),List.copyOf(members.values()));
        }

        private boolean authorizedMemberOwners(Contract contract,String offeringRevision,Intake intake) {
            var resources = new HashSet<String>();
            for (String binding : read.offeringBindings.getOrDefault(offeringRevision,List.of())) {
                read.budget.examine();
                if (contract.bindingRevisionIri() != null
                        && !contract.bindingRevisionIri().equals(binding)) continue;
                resources.add(binding);
                var facts = read.facts(snapshot,binding);
                resources.addAll(facts.getOrDefault(ROOT+"core/isVersionOf",Set.of()));
                resources.addAll(facts.getOrDefault(ROOT+"interface/usesOperation",Set.of()));
                for (String edge : List.of("hasCorrespondence","hasContainer"))
                    for (String owner : facts.getOrDefault(ROOT+"interface/"+edge,Set.of())) {
                        read.budget.examine();
                        resources.add(owner);
                        var owned = read.facts(snapshot,owner);
                        resources.addAll(owned.getOrDefault(ROOT+"interface/contractSlot",Set.of()));
                        resources.addAll(owned.getOrDefault(ROOT+"interface/withinContainer",Set.of()));
                    }
            }
            if (resources.isEmpty()) return false;
            for (String resource : resources) {
                read.budget.examine();
                if (!read.permits(read.grant(Set.of(resource),intake))) return false;
            }
            return true;
        }

        /** A source listing is the contract boundary for imported tools and skills. */
        public Contract functionalContract(Contract item) {
            var described = contract(item);
            if (item.origin() == Origin.MCP)
                return new Contract(described.contractIri(),described.contractRevisionIri(),described.origin(),
                        described.sourceId(),described.sourceRevision(),described.bindingRevisionIri(),
                        null,null,described.version(),null,null);
            if (item.origin() == Origin.A2A)
                return new Contract(described.contractIri(),described.contractRevisionIri(),described.origin(),
                        described.sourceId(),described.sourceRevision(),described.bindingRevisionIri(),
                        described.agentName(),described.agentDescription(),described.version(),
                        described.agentName(),described.agentDescription());
            return described;
        }

        private void nativeMembers(Contract item,String offeringRevision,Map<String,Member> members) {
            var intake = read.currentIntakes.get(offeringRevision);
            if (intake == null || intake.assessments() == null) return;
            var bindings = read.offeringBindings.getOrDefault(offeringRevision,List.of());
            for (var entry : intake.assessments().entrySet()) {
                read.budget.examine();
                JsonObject contract = entry.getValue().getAsJsonObject().getAsJsonObject("contract");
                if (contract == null || !contract.has("documentDigest")
                        || !intake.envelope().digest().equals(contract.get("documentDigest").getAsString())) continue;
                chargeText(contract.toString());
                var normalized = new Gson().fromJson(contract,NormalizedTechnicalContract.class);
                if (!bindings.contains(normalized.revision())
                        || item.bindingRevisionIri() != null
                        && !item.bindingRevisionIri().equals(normalized.revision())) continue;
                chargeText(normalized.technical().contractJson());
                JsonObject document = JsonParser.parseString(normalized.technical().contractJson()).getAsJsonObject();
                for (var operation : normalized.operations()) {
                    read.budget.examine();
                    String operationIri = operation.attributes().get("operation");
                    if (operationIri == null) continue;
                    var graphs = nativeGraphs(read.currentEvents.get(offeringRevision),snapshot,operationIri);
                    if (graphs.size() != 1) continue;
                    String graph = graphs.iterator().next();
                    JsonObject source = document.getAsJsonObject("operations").getAsJsonObject(operation.identity());
                    if (source == null) continue;
                    var selected = new SourceOperation(document,source,operation.identity(),intake);
                    var base = member(selected,operation);
                    var title = select(snapshot,operationIri,graph,offeringRevision,Role.LABEL);
                    var description = select(snapshot,operationIri,graph,offeringRevision,Role.COMMENT);
                    var named = new Member(base.identity(),title == null ? base.name() : title.value(),
                            description == null ? base.description() : description.value(),base.kind(),
                            base.protocol(),base.inputState(),base.input(),base.outputState(),base.output());
                    Member previous = members.putIfAbsent(named.identity(),named);
                    if (previous != null && !previous.equals(named))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                }
            }
        }

        private Member member(SourceOperation selected,NormalizedTechnicalContract.Operation operation) {
            String kind = switch (selected.intake().origin()) {
                case MCP -> "TOOL"; case A2A -> "SKILL"; default -> "OPERATION";
            };
            var protocol = new TreeMap<String,String>();
            for (String key : switch (selected.intake().origin()) {
                case NATIVE -> List.of("protocol","protocolVersion","interactionMode","transport");
                case OPENAPI -> List.of("method","path","operationId");
                case MCP -> List.of("name","protocolVersion");
                case A2A -> List.of("advertisedSkillId","agentVersion");
            }) {
                read.budget.examine();
                String value = operation.attributes().get(key);
                if (value != null && !value.isBlank()) protocol.put(key,value);
            }
            if (selected.intake().origin() == Origin.A2A) {
                for (String key : List.of("defaultInputModes","defaultOutputModes")) {
                    var modes = selected.document().getAsJsonArray(key);
                    if (modes == null) continue;
                    var values = new ArrayList<String>();
                    for (var mode : modes) {
                        read.budget.examine();
                        if (mode.isJsonPrimitive() && mode.getAsJsonPrimitive().isString())
                            values.add(mode.getAsString());
                    }
                    if (!values.isEmpty()) protocol.put(key,String.join(", ",values));
                }
            }
            DisplayText title = selected.intake().origin() == Origin.NATIVE ? null : sourceName(selected);
            DisplayText description = selected.intake().origin() == Origin.NATIVE ? null
                    : sourceText(selected,selected.operation(),"description","description");
            return new Member(operation.identity(),title == null
                    ? operation.attributes().getOrDefault("name",operation.identity()) : title.value(),
                    description == null ? null : description.value(),kind,Map.copyOf(protocol),
                    operation.input().completeness().name(),fields(selected,operation.input()),
                    operation.output().completeness().name(),fields(selected,operation.output()));
        }

        private List<Field> fields(SourceOperation selected,NormalizedTechnicalContract.DirectionEvidence evidence) {
            var fields = new ArrayList<Field>();
            for (var position : evidence.positions()) {
                read.budget.examine();
                JsonObject schema = fieldSchema(selected.document(),position.selectorPath());
                String description = schema == null ? null : string(schema,"description");
                if (description == null && position.selectorPath().contains("parameters"))
                    description = string(fieldParent(selected.document(),position.selectorPath()),"description");
                Boolean required = evidence.completeness() == NormalizedTechnicalContract.Completeness.COMPLETE
                        ? position.required() : null;
                var values = new ArrayList<String>();
                if (schema != null && schema.has("enum") && schema.get("enum").isJsonArray())
                    for (var value : schema.getAsJsonArray("enum")) {
                        read.budget.examine();
                        if (value.isJsonPrimitive()) values.add(value.getAsString());
                    }
                List<String> path = position.selectorPath();
                String group = path.contains("parameters") ? "PARAMETER:"
                        + (schema == null ? "UNKNOWN" : Optional.ofNullable(string(
                                fieldParent(selected.document(),path),"in")).orElse("UNKNOWN"))
                        : path.contains("requestBody") ? "REQUEST_BODY:"
                            + following(path,"content")
                        : path.contains("responses") ? "RESPONSE_BODY:"
                            + following(path,"responses") + ":"
                            + following(path,"content") : "SCHEMA";
                fields.add(new Field(position.identity(),position.dataType(),required,position.cardinality(),
                        description,position.format(),group,List.copyOf(values),
                        schema != null && schema.has("nullable") && schema.get("nullable").getAsBoolean(),
                        schema != null && (schema.has("properties") || schema.has("items"))
                                ? publicSchema(selected.document(),schema,0).toString() : null));
            }
            return List.copyOf(fields);
        }

        private String following(List<String> path,String marker) {
            int index = path.indexOf(marker);
            return index < 0 || index+1 >= path.size() ? "UNKNOWN" : path.get(index+1);
        }

        private JsonObject fieldSchema(JsonObject document,List<String> path) {
            JsonObject current = document;
            for (String part : path) {
                read.budget.examine();
                if (!current.has(part) || !current.get(part).isJsonObject()) return null;
                current = current.getAsJsonObject(part);
            }
            if (current.has("$ref")) {
                String reference = string(current,"$ref");
                JsonObject schemas = document.getAsJsonObject("schemas");
                if (schemas != null && schemas.has(reference) && schemas.get(reference).isJsonObject())
                    return schemas.getAsJsonObject(reference);
            }
            return current;
        }

        private JsonObject fieldParent(JsonObject document,List<String> path) {
            if (path.isEmpty()) return null;
            return fieldSchema(document,path.subList(0,path.size()-1));
        }

        private String string(JsonObject object,String key) {
            if (object == null || !object.has(key) || !object.get(key).isJsonPrimitive()
                    || !object.getAsJsonPrimitive(key).isString()) return null;
            String value = object.get(key).getAsString();
            read.budget.examine();
            return value.isBlank() ? null : value;
        }

        private JsonObject publicSchema(JsonObject document,JsonObject source,int depth) {
            if (depth > 8) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            chargeText(source.toString());
            if (source.has("$ref")) {
                String reference = string(source,"$ref");
                JsonObject schemas = document.getAsJsonObject("schemas");
                if (reference == null || schemas == null || !schemas.has(reference)
                        || !schemas.get(reference).isJsonObject())
                    throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                return publicSchema(document,schemas.getAsJsonObject(reference),depth+1);
            }
            var result = new JsonObject();
            for (String key : List.of("type","title","description","format","nullable")) {
                read.budget.examine();
                if (source.has(key) && source.get(key).isJsonPrimitive())
                    result.add(key,source.get(key).deepCopy());
            }
            if (source.has("required") && source.get("required").isJsonArray())
                result.add("required",source.get("required").deepCopy());
            if (source.has("enum") && source.get("enum").isJsonArray())
                result.add("enum",source.get("enum").deepCopy());
            if (source.has("properties") && source.get("properties").isJsonObject()) {
                var properties = new JsonObject();
                for (var entry : source.getAsJsonObject("properties").entrySet()) {
                    read.budget.examine();
                    if (entry.getValue().isJsonObject())
                        properties.add(entry.getKey(),publicSchema(document,
                                entry.getValue().getAsJsonObject(),depth+1));
                }
                result.add("properties",properties);
            }
            if (source.has("items") && source.get("items").isJsonObject())
                result.add("items",publicSchema(document,source.getAsJsonObject("items"),depth+1));
            return result;
        }

        private void chargeText(String value) {
            if (value == null) return;
            for (int i = 0; i < value.length(); i += 32) read.budget.examine();
        }

        private DisplayText canonical(Capability item,boolean definition) {
            var matches = read.offeringMappings.getOrDefault(item.offeringRevisionIri(),List.of()).stream()
                    .filter(mapping -> mapping.category().equals("CAPABILITY")
                            && mapping.targetIri().equals(item.capabilityIri())).toList();
            if (matches.size() != 1) return null;
            var mapping = mapping(matches.getFirst());
            return definition ? mapping.definition() == null ? mapping.conceptDescription()
                    : mapping.definition() : mapping.conceptLabel();
        }

        private Set<String> graphs(String subject) {
            return graphs(snapshot,subject);
        }

        private Set<String> graphs(UUID at,String subject) {
            return graphCache.computeIfAbsent(new FactKey(at,subject),key ->
                    store.providerSubjectGraphs(key.snapshot(),key.subject(),read.budget));
        }

        private Set<String> nativeGraphs(UUID event,UUID at,String subject) {
            var admitted = eventGraphCache.computeIfAbsent(event,
                    key -> store.journalEffectGraphs(key,read.budget));
            var selected = new HashSet<>(graphs(at,subject));
            selected.retainAll(admitted);
            return Set.copyOf(selected);
        }

        /** Conservative text for a provider with one published asset witness. */
        public LightProviderIdentity providerIdentity(Provider provider,boolean allowAssetFallback) {
            var summary=provider.summary();
            if (provider.capabilities().isEmpty()) return new LightProviderIdentity(summary.providerId(),
                    null,null,summary.origins(),summary.lastUpdated(),summary.leaseStatus());
            var assets=provider.capabilities().stream().map(Capability::assetRevisionIri)
                    .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
            boolean oneAsset=allowAssetFallback && assets.size()==1 && provider.capabilities().stream()
                    .allMatch(cap -> assets.contains(cap.assetRevisionIri()));
            boolean providerIri=false;
            try {
                providerIri=java.net.URI.create(summary.providerId()).isAbsolute();
            } catch (IllegalArgumentException invalidId) { /* A configured provider key need not be an IRI. */ }
            var providerNames=new TreeMap<String,DisplayText>(); var providerDescriptions=new TreeMap<String,DisplayText>();
            var assetNames=new TreeMap<String,DisplayText>(); var assetDescriptions=new TreeMap<String,DisplayText>();
            for (var capability:provider.capabilities()) {
                read.budget.examine();
                var intake=read.currentIntakes.get(capability.offeringRevisionIri());
                var event=read.currentEvents.get(capability.offeringRevisionIri());
                if (intake==null || intake.origin()!=Origin.NATIVE || event==null) continue;
                if (providerIri && read.permits(read.grant(Set.of(summary.providerId()),intake))) {
                    var graphs=nativeGraphs(event,snapshot,summary.providerId());
                    if (graphs.size()==1) {
                        String graph=graphs.iterator().next();
                        var name=select(snapshot,summary.providerId(),graph,summary.providerId(),Role.LABEL);
                        var description=select(snapshot,summary.providerId(),graph,summary.providerId(),Role.DESCRIPTION);
                        if (description==null) description=select(snapshot,summary.providerId(),graph,
                                summary.providerId(),Role.COMMENT);
                        if (name!=null) providerNames.putIfAbsent(name.value(),name);
                        if (description!=null) providerDescriptions.putIfAbsent(description.value(),description);
                    }
                }
                if (oneAsset) {
                    String asset=assets.iterator().next();
                    if (read.permits(read.grant(Set.of(asset),intake))) {
                        var graphs=nativeGraphs(event,snapshot,asset);
                        if (graphs.size()==1) {
                            String graph=graphs.iterator().next();
                            var name=select(snapshot,asset,graph,asset,Role.LABEL);
                            var description=select(snapshot,asset,graph,asset,Role.DESCRIPTION);
                            if (description==null) description=select(snapshot,asset,graph,asset,Role.COMMENT);
                            if (name!=null) assetNames.putIfAbsent(name.value(),name);
                            if (description!=null) assetDescriptions.putIfAbsent(description.value(),description);
                        }
                    }
                }
            }
            DisplayText name=providerNames.size()==1?providerNames.firstEntry().getValue()
                    :providerNames.isEmpty() && assetNames.size()==1?assetNames.firstEntry().getValue():null;
            DisplayText description=providerDescriptions.size()==1?providerDescriptions.firstEntry().getValue()
                    :providerDescriptions.isEmpty() && assetDescriptions.size()==1
                    ?assetDescriptions.firstEntry().getValue():null;
            var provenance=new HashMap<String,Map<String,String>>();
            if (name!=null) provenance.put("providerName",textProvenance(name));
            if (description!=null) provenance.put("providerDescription",textProvenance(description));
            return new LightProviderIdentity(summary.providerId(),name==null?null:name.value(),
                    description==null?null:description.value(),summary.origins(),summary.lastUpdated(),
                    summary.leaseStatus(),Map.copyOf(provenance));
        }

        private Map<String,String> textProvenance(DisplayText text) {
            var fields=new HashMap<String,String>();
            fields.put("role",text.role());
            fields.put("source",text.source());
            fields.put("sourceRevision",text.sourceRevision());
            fields.put("predicate",text.predicate());
            fields.put("graphIri",text.graphIri());
            if (text.language()!=null) fields.put("language",text.language());
            return Map.copyOf(fields);
        }

        private List<Tdb2KnowledgeStore.ProviderAnnotation> annotations(String subject) {
            return annotations(snapshot,subject);
        }

        private List<Tdb2KnowledgeStore.ProviderAnnotation> annotations(UUID at,String subject) {
            return annotationCache.computeIfAbsent(new FactKey(at,subject),key -> {
                var predicates = new HashSet<String>();
                for (var values : vocabulary.predicates().values()) predicates.addAll(values);
                predicates.add(ROOT+"core/versionIdentifier");
                predicates.add(ROOT+"interface/operationIdentifier");
                return store.providerAnnotations(key.snapshot(),key.subject(),predicates,read.budget);
            });
        }

        /** Enrich one selected capability using only its exact published Native graph. */
        /** Complete semantic admission only for the selected capability. */
        public Capability capabilityComplete(Capability item) {
            if (!read.summaryOnly) return capability(item);
            var intake = read.currentIntakes.get(item.offeringRevisionIri());
            if (intake == null) return item;
            if (intake.technical() != null) {
                intake = read.fullIntake(intake.envelope().id());
                read.currentIntakes.put(item.offeringRevisionIri(),intake);
            }
            var complete = read.offering(snapshot,item.offeringRevisionIri(),intake,read.composition,false,false);
            if (complete == null || !complete.capability().equals(item))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            read.offeringMappings.put(item.offeringRevisionIri(),complete.mappings());
            return capability(item);
        }

        /** Read the display name for one already admitted list identity. */
        public CapabilityIdentity capabilityIdentity(Capability item) {
            var intake=read.currentIntakes.get(item.offeringRevisionIri());
            if (intake != null && intake.origin() == Origin.NATIVE) {
                var graphs=nativeGraphs(read.currentEvents.get(item.offeringRevisionIri()),snapshot,
                        item.offeringRevisionIri());
                if (graphs.size()!=1) return new CapabilityIdentity(item.capabilityIri(),
                        item.offeringIri(),item.offeringRevisionIri(),null);
                String graph=graphs.iterator().next();
                var name=select(snapshot,item.offeringRevisionIri(),graph,
                        item.offeringRevisionIri(),Role.LABEL);
                if (name==null && nativeGraphs(read.currentEvents.get(item.offeringRevisionIri()),snapshot,
                        item.offeringIri()).contains(graph))
                    name=select(snapshot,item.offeringIri(),graph,item.offeringRevisionIri(),Role.LABEL);
                var description=select(snapshot,item.offeringRevisionIri(),graph,
                        item.offeringRevisionIri(),Role.DESCRIPTION);
                var bindings=read.offeringBindings.getOrDefault(item.offeringRevisionIri(),List.of());
                if (description==null && bindings.size()==1) {
                    String operation=exact(read.facts(snapshot,bindings.getFirst()),ROOT+"interface/usesOperation");
                    if (operation!=null && nativeGraphs(read.currentEvents.get(item.offeringRevisionIri()),
                            snapshot,operation).equals(graphs))
                        description=select(snapshot,operation,graph,item.offeringRevisionIri(),Role.COMMENT);
                }
                return new CapabilityIdentity(item.capabilityIri(),item.offeringIri(),item.offeringRevisionIri(),
                        name==null?null:name.value(),description==null?null:description.value());
            }
            if (read.summaryOnly && intake != null && intake.technical() != null) {
                String name = store.journalEffectDisplayName(intake.envelope().id(),
                        item.offeringRevisionIri(),read.budget).orElse(null);
                return new CapabilityIdentity(item.capabilityIri(),item.offeringIri(),
                        item.offeringRevisionIri(),name);
            }
            var source = sourceOperation(item.offeringRevisionIri());
            var name = source == null ? null : sourceName(source);
            var description=source==null?null:sourceText(source,source.operation(),"description",
                    "operations/"+source.identity()+"/description");
            return new CapabilityIdentity(item.capabilityIri(),item.offeringIri(),item.offeringRevisionIri(),
                    name == null ? null : name.value(),description==null?null:description.value());
        }

        /** Match only pins admitted for this caller and exact publication. */
        public boolean matchesPublication(Provider provider,RuntimeRegistry.ProviderLease item,UUID publication) {
            if (publication==null) return true;
            if (!item.offeringRevisionIris().isEmpty())
                return item.offeringRevisionIris().stream().anyMatch(pin -> publication.equals(provider.anchors().get(pin)));
            return read.assetWitnesses.getOrDefault(item.assetRevisionIri(),Map.of()).containsKey(publication);
        }

        private DisplayText sourceVersion(SourceOperation source) {
            if (source==null) return null;
            return switch (source.intake().origin()) {
                case OPENAPI -> sourceText(source,source.document().getAsJsonObject("info"),"version","info.version");
                case A2A -> sourceText(source,source.document(),"agentVersion","agentVersion");
                default -> null;
            };
        }

        private String declaredVersion(Provider provider,String revision,Intake intake) {
            if (intake.origin()==Origin.MCP) return null;
            if (intake.origin()==Origin.NATIVE) {
                for (var contract:provider.contracts()) {
                    read.budget.examine();
                    if (read.contractOffering.getOrDefault(contract.contractRevisionIri(),Set.of()).contains(revision)) {
                        var version=contract(contract).version();
                        return version==null?null:version.value();
                    }
                }
                return null;
            }
            var source=sourceOperation(revision,read.fullIntake(intake.envelope().id()),
                    read.offeringBindings.getOrDefault(revision,List.of()));
            var version=sourceVersion(source);
            return version==null?null:version.value();
        }

        public ContractIdentity contractIdentity(Contract item,String offeringRevision) {
            var intake=read.currentIntakes.get(offeringRevision);
            if (intake==null || !read.contractOffering.getOrDefault(item.contractRevisionIri(),Set.of())
                    .contains(offeringRevision)) return null;
            DisplayText title,description,version;
            if (item.origin()==Origin.NATIVE) {
                var enriched=contract(item);
                title=enriched.title();
                description=enriched.description();
                version=enriched.version();
                if (title==null) {
                    var graphs=nativeGraphs(read.currentEvents.get(offeringRevision),snapshot,
                            item.contractRevisionIri());
                    if (graphs.size()==1) title=select(snapshot,item.contractRevisionIri(),
                            graphs.iterator().next(),item.contractRevisionIri(),Role.LABEL);
                }
            } else {
                var source=sourceOperation(offeringRevision);
                title=source==null?null:sourceName(source);
                description=source==null?null:sourceText(source,source.operation(),"description",
                        "operations/"+source.identity()+"/description");
                version=sourceVersion(source);
            }
            return new ContractIdentity(item.contractIri(),item.contractRevisionIri(),
                    item.bindingRevisionIri(),title==null?null:title.value(),
                    description==null?null:description.value(),
                    version==null?null:version.value(),item.origin());
        }

        /** Mapping identities for one explicitly selected capability. */
        public List<Mapping> selectedMappingIdentities(Capability item) {
            capabilityComplete(item);
            return List.copyOf(read.offeringMappings.getOrDefault(item.offeringRevisionIri(),List.of()));
        }

        public Capability capability(Capability item) {
            var intake = read.currentIntakes.get(item.offeringRevisionIri());
            if (intake == null) return item;
            DisplayText canonicalLabel = canonical(item,false);
            DisplayText canonicalDescription = canonical(item,true);
            if (intake.origin() != Origin.NATIVE) {
                var selected = sourceOperation(item.offeringRevisionIri());
                if (selected == null) return new Capability(item.offeringIri(),item.offeringRevisionIri(),
                        item.capabilityIri(),item.capabilityRevisionIri(),item.assetRevisionIri(),
                        canonicalLabel,canonicalDescription,null,null,null);
                JsonObject operation = selected.operation();
                DisplayText name = sourceName(selected);
                return new Capability(item.offeringIri(),item.offeringRevisionIri(),item.capabilityIri(),
                        item.capabilityRevisionIri(),item.assetRevisionIri(),canonicalLabel,canonicalDescription,
                        name,sourceText(selected,operation,"description",
                                "operations/"+selected.identity()+"/description"),
                        switch (intake.origin()) {
                            case OPENAPI -> sourceText(selected,operation,"operationId",
                                    "operations/"+selected.identity()+"/operationId");
                            case MCP -> sourceText(selected,operation,"name",
                                    "operations/"+selected.identity()+"/name");
                            case A2A -> sourceText(selected,operation,"advertisedSkillId",
                                    "operations/"+selected.identity()+"/advertisedSkillId");
                            default -> null;
                        });
            }
            var graphs = nativeGraphs(read.currentEvents.get(item.offeringRevisionIri()),
                    snapshot,item.offeringRevisionIri());
            if (graphs.size() != 1) return item;
            String graph = graphs.iterator().next();
            String capability = item.capabilityRevisionIri() == null
                    ? item.capabilityIri() : item.capabilityRevisionIri();
            DisplayText description = select(snapshot,item.offeringRevisionIri(),graph,
                    item.offeringRevisionIri(),Role.DESCRIPTION);
            var bindings = read.offeringBindings.getOrDefault(item.offeringRevisionIri(),List.of());
            if (description == null && bindings.size() == 1) {
                String operation = exact(read.facts(snapshot,bindings.getFirst()),ROOT+"interface/usesOperation");
                if (operation != null && nativeGraphs(read.currentEvents.get(item.offeringRevisionIri()),
                        snapshot,operation).equals(graphs))
                    description = select(snapshot,operation,graph,item.offeringRevisionIri(),Role.COMMENT);
            }
            return new Capability(item.offeringIri(),item.offeringRevisionIri(),item.capabilityIri(),
                    item.capabilityRevisionIri(),item.assetRevisionIri(),
                    canonicalLabel == null ? select(snapshot,capability,graph,capability,Role.LABEL) : canonicalLabel,
                    canonicalDescription == null ? select(snapshot,capability,graph,capability,Role.DEFINITION)
                            : canonicalDescription,
                    select(snapshot,item.offeringRevisionIri(),graph,item.offeringRevisionIri(),Role.LABEL),
                    description,null);
        }

        /** Enrich a selected contract only from its authorized revision or pinned source evidence. */
        public Contract contract(Contract item) {
            var offerings = read.contractOffering.getOrDefault(item.contractRevisionIri(),Set.of());
            if (offerings.isEmpty()) return item;
            if (item.origin() != Origin.NATIVE) {
                SourceOperation selected = null;
                for (String offeringRevision : offerings) {
                    read.budget.examine();
                    var intake = read.currentIntakes.get(offeringRevision);
                    if (read.summaryOnly && intake != null && intake.technical() != null)
                        intake = read.fullIntake(intake.envelope().id());
                    var candidate = sourceOperation(offeringRevision,intake,
                            read.offeringBindings.getOrDefault(offeringRevision,List.of()));
                    if (candidate == null) return item;
                    if (selected != null && (!selected.intake().envelope().id().equals(candidate.intake().envelope().id())
                            || !selected.document().equals(candidate.document()))) return item;
                    selected = candidate;
                }
                if (item.origin() != Origin.OPENAPI && offerings.size() != 1) return item;
                if (selected == null) return item;
                DisplayText title,description,version;
                switch (item.origin()) {
                    case OPENAPI -> {
                        JsonObject info = selected.document().getAsJsonObject("info");
                        title = sourceText(selected,info,"title","info.title");
                        description = sourceText(selected,info,"description","info.description");
                        version = sourceText(selected,info,"version","info.version");
                    }
                    case MCP -> {
                        title = sourceText(selected,selected.operation(),"title",
                                "operations/"+selected.identity()+"/title");
                        if (title == null) title = sourceText(selected,
                                selected.operation().getAsJsonObject("annotations"),"title",
                                "operations/"+selected.identity()+"/annotations/title");
                        if (title == null) title = sourceText(selected,selected.operation(),"name",
                                "operations/"+selected.identity()+"/name");
                        description = sourceText(selected,selected.operation(),"description",
                                "operations/"+selected.identity()+"/description");
                        version = null;
                    }
                    case A2A -> {
                        title = sourceText(selected,selected.operation(),"name",
                                "operations/"+selected.identity()+"/name");
                        description = sourceText(selected,selected.operation(),"description",
                                "operations/"+selected.identity()+"/description");
                        version = sourceText(selected,selected.document(),"agentVersion","agentVersion");
                    }
                    default -> throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                }
                return new Contract(item.contractIri(),item.contractRevisionIri(),item.origin(),item.sourceId(),
                        item.sourceRevision(),item.bindingRevisionIri(),title,description,version,
                        item.origin() == Origin.A2A ? sourceText(selected,selected.document(),"name","name") : null,
                        item.origin() == Origin.A2A ? sourceText(selected,selected.document(),"description","description") : null);
            }
            String graph = null;
            for (String offeringRevision : offerings) {
                read.budget.examine();
                var graphs = nativeGraphs(read.currentEvents.get(offeringRevision),snapshot,
                        item.contractRevisionIri());
                if (graphs.size() != 1) return item;
                String candidate = graphs.iterator().next();
                if (graph != null && !graph.equals(candidate)) return item;
                graph = candidate;
            }
            if (graph == null) return item;
            var description = select(snapshot,item.contractRevisionIri(),graph,
                    item.contractRevisionIri(),Role.DESCRIPTION);
            if (description == null) description = select(snapshot,item.contractRevisionIri(),graph,
                    item.contractRevisionIri(),Role.COMMENT);
            return new Contract(item.contractIri(),item.contractRevisionIri(),item.origin(),item.sourceId(),
                    item.sourceRevision(),item.bindingRevisionIri(),
                    select(snapshot,item.contractRevisionIri(),graph,item.contractRevisionIri(),Role.LABEL),
                    description,
                    explicitVersion(item.contractRevisionIri(),graph),null,null);
        }

        private DisplayText explicitVersion(String subject,String graph) {
            String predicate = ROOT+"core/versionIdentifier";
            var values = annotations(subject).stream().filter(value -> graph.equals(value.graphIri())
                    && predicate.equals(value.predicate()) && !value.value().isBlank()).toList();
            for (var ignored : values) read.budget.examine();
            if (values.size() != 1) return null;
            var value = values.getFirst();
            return new DisplayText(value.value(),predicate,graph,subject,
                    value.language().isEmpty() ? null : value.language(),predicate,null,null,graph);
        }

        /** Select annotations only from the confirmed target's pinned ontology graph. */
        public Mapping mapping(Mapping item) {
            return mapping(item,false);
        }

        private Mapping mapping(Mapping item,boolean labelOnly) {
            var intake = read.currentIntakes.get(item.offeringRevisionIri());
            if (intake == null || !read.authorizedTarget(snapshot,item.targetIri(),intake,
                    read.composition)) return item;
            String scope = item.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")
                    ? EnterpriseSemanticCatalog.namespaceGrant(
                            EnterpriseSemanticCatalog.namespace(item.targetIri()))
                    : "urn:karabakom:catalog:standard-read";
            if (!read.permits(new Grant(Set.of(scope),Map.of()))) return item;
            if (!store.providerGraphActive(snapshot,item.edition(),read.budget)) return item;
            var label = withOntology(select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.LABEL),item);
            if (labelOnly) return new Mapping(item.offeringRevisionIri(),item.evidenceId(),item.targetIri(),
                    item.edition(),item.category(),item.targetSelector(),label,null,null,item.ontologyIri(),item.matchSource(),item.humanConfirmed());
            var description = select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.DESCRIPTION);
            if (description == null) description = select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.COMMENT);
            return new Mapping(item.offeringRevisionIri(),item.evidenceId(),item.targetIri(),item.edition(),
                    item.category(),item.targetSelector(),
                    label,
                    withOntology(select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.DEFINITION),item),
                    withOntology(description,item),item.ontologyIri(),item.matchSource(),item.humanConfirmed());
        }

        private DisplayText withOntology(DisplayText value,Mapping item) {
            return value == null ? null : new DisplayText(value.value(),value.role(),value.source(),
                    value.sourceRevision(),value.language(),value.predicate(),item.ontologyIri(),
                    item.edition(),value.graphIri());
        }

        private DisplayText select(UUID at,String subject,String graph,String revision,Role role) {
            var precedence = vocabulary.predicates().get(role);
            var values = annotations(at,subject).stream()
                    .filter(value -> graph.equals(value.graphIri()) && precedence.contains(value.predicate())
                            && !value.value().isBlank()).toList();
            for (var ignored : values) read.budget.examine();
            if (values.isEmpty()) return null;
            var selected = values.stream().min(Comparator
                    .comparingInt((Tdb2KnowledgeStore.ProviderAnnotation value) ->
                            vocabulary.languageRank(value.language(),List.of(language)))
                    .thenComparingInt(value -> precedence.indexOf(value.predicate()))
                    .thenComparing(Tdb2KnowledgeStore.ProviderAnnotation::language)
                    .thenComparing(Tdb2KnowledgeStore.ProviderAnnotation::value)
                    .thenComparing(Tdb2KnowledgeStore.ProviderAnnotation::graphIri)).orElseThrow();
            read.budget.examine();
            return new DisplayText(selected.value(),selected.predicate(),selected.graphIri(),revision,
                    selected.language().isEmpty() ? null : selected.language(),selected.predicate(),
                    null,null,selected.graphIri());
        }
    }
    private record Grant(Set<String> resources, Map<String,String> generated) {}
    private record FactKey(UUID snapshot,String subject) {}
    private record SelectedFactKey(UUID snapshot,String subject,Set<String> predicates) {}
    private record Intake(RegistrationInbox.Envelope envelope, Set<String> resources, String source, Origin origin,
            List<Target> targets,Set<String> compiledSubjects,
            RegistrationInbox.TechnicalRegistration technical,Map<String,String> publishedOperations,
            Map<String,String> publishedOfferings,Map<String,String> publishedIdentifiers,
            JsonObject assessments,UUID confirmedBy) {}
    private record Target(String category,List<String> selector,String canonical,String edition) {}
    private record PinParts(String offeringIri,String revisionIri,String capabilityIri,String capabilityRevisionIri,
            String assetRevisionIri,String contractIri,String contractRevisionIri,Origin origin,String sourceId,
            String sourceRevision,List<String> bindingRevisions) {
        Capability capability() {
            return new Capability(offeringIri,revisionIri,capabilityIri,capabilityRevisionIri,assetRevisionIri);
        }
        List<Contract> contracts() {
            if (bindingRevisions.isEmpty()) return List.of(new Contract(contractIri,contractRevisionIri,origin,
                    sourceId,sourceRevision,null));
            return bindingRevisions.stream().map(binding -> new Contract(contractIri,contractRevisionIri,origin,
                    sourceId,sourceRevision,binding)).toList();
        }
    }
    private record Offering(PinParts pins,List<Mapping> mappings,Set<Sector> domains,
            Set<String> assets,Set<String> bindings,Origin origin) {
        Capability capability() { return pins.capability(); }
        List<Contract> contracts() { return pins.contracts(); }
    }
    private record Link(String reference,String ontology,String vocabulary) {}
    private record AssociationKey(String pointer,String direction) {}

    private final class Read {
        final Principal caller;
        final UUID correlation;
        final ProviderReadBudget budget;
        final Set<Grant> allowed = new LinkedHashSet<>();
        final Set<Grant> denied = new HashSet<>();
        // Read-local, keyed by immutable confirmation and complete selector identity.
        final Set<UUID> automaticDecisions = new HashSet<>();
        final Map<UUID,Map<Target,String>> matchSources = new HashMap<>();

        private void rememberSource(UUID confirmation, Target target, JsonObject row) {
            if (confirmation == null) return;
            var proof = row.get("assistance");
            matchSources.computeIfAbsent(confirmation,ignored -> new HashMap<>())
                    .put(target,row.has("manual") && row.get("manual").isJsonObject() ? "MANUAL"
                            : proof == null || proof.isJsonNull() ? "AUTOMATIC" : "ASSISTED");
        }

        final Map<UUID,Intake> receipts = new HashMap<>();
        ResourceServer.RegistryReadAuthority authority;
        final Map<FactKey,Map<String,Set<String>>> facts = new HashMap<>();
        final Map<FactKey,Map<String,String>> selectorCache = new HashMap<>();
        final Map<String,Intake> currentIntakes = new HashMap<>();
        final Map<String,UUID> currentEvents = new HashMap<>();
        final Map<String,Set<String>> contractOffering = new HashMap<>();
        final Map<String,List<String>> offeringBindings = new HashMap<>();
        final Map<String,List<Mapping>> offeringMappings = new HashMap<>();
        final Map<String,Map<UUID,String>> assetWitnesses=new HashMap<>();
        final Map<UUID,UUID> historySnapshots = new HashMap<>();
        final Map<UUID,Map<String,Offering>> historyOfferings = new HashMap<>();
        final Map<UUID,Boolean> supersessions = new HashMap<>();
        final Map<RegistryJournal.Decision,Optional<List<Revision>>> historyScopes = new HashMap<>();
        final Set<UUID> revisedHistoryEvents = new HashSet<>();
        Map<String,Boolean> runtimeEligibility = Map.of();
        String composition;
        boolean unrestrictedAdministrator;
        boolean searchProjection;
        boolean coreOnly;
        boolean summaryFacts;
        boolean summaryOnly;
        Set<String> runtimeCandidateIds;
        SectionSelection sectionSelection;
        boolean summaryCollection;
        boolean historySummary;
        boolean hasLookahead;
        final Map<UUID,UUID> effectByRegistration = new HashMap<>();
        final Map<List<Object>,Boolean> compiledMembership = new HashMap<>();
        final Map<UUID,Intake> fullReceipts = new HashMap<>();
        final Map<UUID,Set<String>> selectedRevisionsByRegistration = new HashMap<>();
        final IdentityHashMap<Intake,Map<Set<String>,Grant>> selectedGrants = new IdentityHashMap<>();
        final Map<SelectedFactKey,Map<String,Set<String>>> selectedFacts = new HashMap<>();
        static final Set<String> SUMMARY_PREDICATES = Set.of(TYPE,ROOT+"core/isVersionOf",
                ROOT+"capability/providerDeclaration",ROOT+"capability/realizesCapability",
                ROOT+"capability/commitsToContractRevision");

        Read(Principal caller,UUID correlation,ProviderReadBudget budget) {
            this.caller = caller;
            this.correlation = correlation;
            this.budget = budget;
        }

        Captured capture(String provider,Optional<Set<String>> exactRevisions,boolean includeHistory,
                boolean observeRuntime,boolean search,SearchCriteria criteria) {
            budget.examine();
            authority = security.registryReadAuthority(caller,correlation);
            var jurisdiction = authority.resources();
            unrestrictedAdministrator = authority.administrator();
            searchProjection = search;
            historySummary = includeHistory && summaryOnly;
            summaryFacts = sectionSelection != null && sectionSelection.kind().equals("CONTRACT")
                    || sectorRoots.isEmpty() && (summaryOnly || includeHistory
                    || search && criteria != null && criteria.visibility() == Visibility.CURRENT);
            summaryCollection = summaryFacts && (sectionSelection != null || summaryOnly
                    || includeHistory || search && criteria != null);
            UUID snapshot = store.currentHead(budget);
            String composition = store.providerComposition(snapshot,budget);
            this.composition = composition;
            var groups = new TreeMap<String,Group>();
            if (jurisdiction.isPresent() && exactRevisions.isEmpty())
                exactRevisions = Optional.of(store.scopedOfferingRevisions(jurisdiction.get(),budget));
            if (provider != null && exactRevisions.isPresent()) {
                var scoped = new HashSet<String>();
                for (String revision : exactRevisions.get())
                    if (provider.equals(SemanticRegistry.ownerOf(owners,revision,budget))) scoped.add(revision);
                exactRevisions = Optional.of(scoped);
            }
            var indexed = provider != null && exactRevisions.isEmpty()
                    ? store.journalOfferingEffectsForProvider(provider,budget)
                    : store.journalOfferingEffects(exactRevisions,budget);
            if (summaryOnly) for (var entry : indexed.entrySet())
                for (var effect : entry.getValue())
                    selectedRevisionsByRegistration.computeIfAbsent(effect.registration(),ignored -> new HashSet<>())
                            .add(entry.getKey());
            var effectsToOrder = new HashSet<UUID>();
            for (var events : indexed.values()) {
                if (events.size() > 1) for (var event : events) {
                    budget.examine();
                    effectsToOrder.add(event.snapshot());
                }
            }
            var order = store.orderJournalEffects(snapshot,effectsToOrder,budget);
            var candidates = new TreeMap<String,List<Map.Entry<String,List<RegistryJournal.Decision>>>>();
            for (var candidate : indexed.entrySet()) {
                budget.examine();
                String candidateOwner = SemanticRegistry.ownerOf(owners,candidate.getKey(),budget);
                if (candidateOwner != null && providerIds.contains(candidateOwner))
                    candidates.computeIfAbsent(candidateOwner,ignored -> new ArrayList<>()).add(candidate);
            }
            int selectedGroups = 0;
            providerLoop: for (var candidateGroup : candidates.entrySet()) {
            for (var entry : candidateGroup.getValue()) {
                budget.examine();
                String revision = entry.getKey();
                String owner = SemanticRegistry.ownerOf(owners,revision,budget);
                if (owner == null || !providerIds.contains(owner) || provider != null && !provider.equals(owner)) continue;
                if (criteria != null && criteria.after()!=null && owner.compareTo(criteria.after())<=0) continue;
                var events = entry.getValue().size() == 1 ? entry.getValue() : entry.getValue().stream()
                        .sorted(Comparator.comparingInt((RegistryJournal.Decision event) -> order.get(event.snapshot())).reversed())
                        .toList();
                if (summaryCollection) for (var event : events)
                    if ("PUBLISHED".equals(event.state()))
                        effectByRegistration.putIfAbsent(event.registration(),event.id());
                var group = groups.computeIfAbsent(owner,Group::new);
                Offering introduction = null;
                boolean introduced = false;
                boolean allRemoved = false;
                boolean currentPublication = !events.getLast().state().equals("WITHDRAWN")
                        && !superseded(events.getLast().registration());
                if (search && criteria != null && criteria.visibility() == Visibility.CURRENT
                        && !currentPublication) continue;
                for (var effect : events) {
                    budget.examine();
                    if (currentPublication && !includeHistory && effect != events.getLast()) continue;
                    if (summaryCollection && "PUBLISHED".equals(effect.state()))
                        effectByRegistration.put(effect.registration(),effect.id());
                    var intake = readIntake(effect.registration());
                    boolean withdrawal = effect.state().equals("WITHDRAWN")
                            || effect.state().equals("SUPERSEDED");
                    if (!owner.equals(intake.envelope().provider()) || !permits(new Grant(intake.resources(),Map.of()))) {
                        if (!withdrawal) { introduction = null; introduced = false; }
                        allRemoved = false;
                        continue;
                    }
                    if (currentPublication && !includeHistory) {
                        introduced = publicationProof(effect.snapshot(),revision,intake,composition);
                        continue;
                    }
                    var historical = summaryFacts
                            ? summaryOffering(withdrawal ? effect.base() : effect.snapshot(),revision,intake,composition)
                            : offering(withdrawal ? effect.base() : effect.snapshot(),revision,intake,
                                    composition,search,coreOnly || includeHistory && currentPublication && !withdrawal);
                    if (!withdrawal) { introduction = historical; introduced = historical != null; }
                    allRemoved = withdrawal && historical != null && introduction != null;
                    if (historical != null && (!withdrawal || introduction != null)) {
                        if (withdrawal) group.removedUpdated = later(group.removedUpdated,Instant.parse(effect.time()));
                        if (includeHistory) {
                            var effectFacts = summaryFacts
                                    ? selectedFacts(withdrawal ? effect.base() : effect.snapshot(),revision,
                                            Set.of(ROOT+"core/supersedesVersion"))
                                    : facts(withdrawal ? effect.base() : effect.snapshot(),revision);
                            var scope = historyScope(effect,intake,withdrawal ? effect.base() : effect.snapshot());
                            group.addHistory(effect,scope,revisedHistoryEvents.contains(effect.id())
                                    || effectFacts.containsKey(ROOT+"core/supersedesVersion"));
                            if (scope.isPresent()) {
                                historySnapshots.put(effect.id(),withdrawal ? effect.base() : effect.snapshot());
                                historyOfferings.computeIfAbsent(effect.id(),ignored -> new HashMap<>())
                                        .put(revision,historical);
                            }
                        }
                        if (allRemoved) group.removed.add(historical);
                    }
                }
                if (!introduced) continue;
                var last = events.getLast();
                if (!last.state().equals("WITHDRAWN") && !superseded(last.registration())) {
                    var current = summaryFacts
                            ? summaryOffering(snapshot,revision,readIntake(last.registration()),composition)
                            : offering(snapshot,revision,readIntake(last.registration()),composition,search,coreOnly);
                    if (current != null) {
                        group.active.add(current);
                        currentIntakes.put(revision,readIntake(last.registration()));
                        currentEvents.put(revision,last.id());
                        contractOffering.computeIfAbsent(current.pins().contractRevisionIri(),
                                ignored -> new HashSet<>()).add(revision);
                        offeringBindings.put(revision,current.pins().bindingRevisions());
                        offeringMappings.put(revision,current.mappings());
                        group.anchors.put(revision,last.id());
                        group.runtimePins.add(revision);
                        group.runtimePins.addAll(current.assets());
                        if (provider!=null) for (String asset:current.assets())
                            assetWitnesses.computeIfAbsent(asset,ignored -> new HashMap<>()).putIfAbsent(last.id(),revision);
                        group.runtimePins.addAll(current.bindings());
                        group.currentUpdated = later(group.currentUpdated,Instant.parse(last.time()));
                    } else group.incompleteWithdrawal = true;
                } else if (!allRemoved || !"SUPERSEDED".equals(last.state()) && !(summaryFacts
                        ? selectedFacts(snapshot,revision,Set.of(TYPE)) : facts(snapshot,revision)).isEmpty())
                    group.incompleteWithdrawal = true;
                if (search && criteria != null && owner.toLowerCase(Locale.ROOT).contains(criteria.query())
                        && selectedGroups == criteria.size()
                        && criteria.visibility() == Visibility.CURRENT && criteria.lease() == null
                        && !"UNCLASSIFIED".equals(criteria.domain())) {
                    var partial = groups.get(candidateGroup.getKey());
                    if (partial != null && selectedGroup(partial,criteria)) {
                        hasLookahead = true;
                        groups.remove(candidateGroup.getKey());
                        break providerLoop;
                    }
                }
            }
                if (criteria!=null && !candidateGroup.getKey().toLowerCase(Locale.ROOT).contains(criteria.query())) {
                    var group=groups.get(candidateGroup.getKey());
                    if (group==null || group.active.isEmpty() || criteria.visibility()!=Visibility.CURRENT
                            || !matchesText(group,criteria.query(),snapshot))
                        groups.remove(candidateGroup.getKey());
                }
                if (search && criteria != null && criteria.lease() == null) {
                    var completed = groups.get(candidateGroup.getKey());
                    if (completed != null && selectedGroup(completed,criteria) && ++selectedGroups > criteria.size())
                        break providerLoop;
                }
            }
            RuntimeRegistry.ProviderObservation instances;
            boolean observed = observeRuntime && runtime != null;
            try { instances = observed ? observe(snapshot,composition,groups)
                    : new RuntimeRegistry.ProviderObservation(Instant.now(),List.of()); }
            catch (IllegalStateException unavailable) {
                if (!"PROVIDER_RUNTIME_UNAVAILABLE".equals(unavailable.getMessage())) throw unavailable;
                observed = false;
                instances = new RuntimeRegistry.ProviderObservation(Instant.now(),List.of());
            }
            Map<String,RuntimeRegistry.LeaseStatus> status = instances.providerStatuses(budget);
            var byProvider = new HashMap<String,List<RuntimeRegistry.ProviderLease>>();
            for (var instance : instances.items()) {
                budget.examine();
                if (!search) byProvider.computeIfAbsent(instance.providerId(),ignored -> new ArrayList<>()).add(instance);
            }
            var rows = new TreeMap<String,Provider>();
            int selected = 0;
            for (var group : groups.values()) {
                budget.examine();
                if (group.active.isEmpty() && (group.removed.isEmpty() || group.incompleteWithdrawal)) continue;
                boolean current = !group.active.isEmpty();
                var contributions = current ? group.active : group.removed;
                var origins = EnumSet.noneOf(Origin.class);
                var domains = EnumSet.noneOf(Sector.class);
                for (var offering : contributions) {
                    budget.examine();
                    if (offering.origin() != null) origins.add(offering.origin());
                    domains.addAll(offering.domains());
                }
                Instant updated = later(group.currentUpdated,group.removedUpdated);
                var row = new Summary(group.id,group.id,current ? Visibility.CURRENT : Visibility.WITHDRAWN,
                        List.copyOf(origins),List.copyOf(domains),status.getOrDefault(group.id,RuntimeRegistry.LeaseStatus.UNKNOWN),
                        updated == null ? null : updated.toString());
                if (criteria != null) {
                    if (row.publicationState() != criteria.visibility()
                            || criteria.origin() != null && !row.origins().contains(criteria.origin())
                            || criteria.lease() != null && row.leaseStatus() != criteria.lease()
                            || criteria.domain() != null && !(criteria.domain().equals("UNCLASSIFIED")
                                ? row.domains().isEmpty()
                                : row.domains().stream().anyMatch(value -> criteria.domain().equals(value.name())))
                            || criteria.after() != null && row.providerId().compareTo(criteria.after()) <= 0) continue;
                    if (selected++ > criteria.size()) continue;
                }
                var leases = search ? List.<RuntimeRegistry.ProviderLease>of()
                        : List.copyOf(byProvider.getOrDefault(group.id,List.of()));
                rows.put(group.id,new Provider(row,group.active.stream().map(Offering::capability).distinct().toList(),
                        group.active.stream().flatMap(offering -> offering.contracts().stream()).distinct().toList(),
                        group.active.stream().flatMap(offering -> offering.mappings().stream()).distinct().toList(),
                        leases,search ? List.of() : group.history(),Map.copyOf(group.anchors),Set.copyOf(group.runtimePins)));
            }
            return new Captured(snapshot,new View(Collections.unmodifiableMap(rows),
                    instances.observedAt(),observed,hasLookahead,snapshot));
        }

        private boolean matchesText(Group group,String query,UUID snapshot) {
            var raw=store.journalProviderPhysicalPage(group.id,null,5,budget);
            if (raw.decisions().size()==5) return false;
            var summary=new Summary(group.id,group.id,Visibility.CURRENT,List.of(),List.of(),
                    RuntimeRegistry.LeaseStatus.UNKNOWN,null);
            var provider=new Provider(summary,group.active.stream().map(Offering::capability).toList(),
                    List.of(),List.of(),List.of(),List.of(),Map.of(),Set.of());
            var identity=new DetailMetadata(this,snapshot,"en").providerIdentity(provider,
                    raw.decisions().size()==1 && raw.revisions().values().iterator().next().size()==1);
            return identity.displayName()!=null && identity.displayName().toLowerCase(Locale.ROOT).contains(query)
                    || identity.description()!=null && identity.description().toLowerCase(Locale.ROOT).contains(query);
        }

        private boolean selectedGroup(Group group,SearchCriteria criteria) {
            budget.examine();
            if (group.active.isEmpty() && (group.removed.isEmpty() || group.incompleteWithdrawal)) return false;
            boolean current = !group.active.isEmpty();
            if (current != (criteria.visibility() == Visibility.CURRENT)) return false;
            var contributions = current ? group.active : group.removed;
            boolean origin = criteria.origin() == null;
            boolean domain = criteria.domain() == null;
            for (var offering : contributions) {
                budget.examine();
                origin |= offering.origin() == criteria.origin();
                domain |= criteria.domain() != null && (criteria.domain().equals("UNCLASSIFIED")
                        ? offering.domains().isEmpty() : offering.domains().stream().anyMatch(
                                value -> criteria.domain().equals(value.name())));
            }
            if (criteria.domain() != null && criteria.domain().equals("UNCLASSIFIED")) {
                domain = contributions.stream().allMatch(item -> item.domains().isEmpty());
                for (var ignored : contributions) budget.examine();
            }
            return origin && domain
                    && (criteria.after() == null || group.id.compareTo(criteria.after()) > 0);
        }

        private Map<String,Set<String>> selectedFacts(UUID snapshot,String subject,Set<String> predicates) {
            budget.examine();
            return selectedFacts.computeIfAbsent(new SelectedFactKey(snapshot,subject,predicates),key ->
                    store.providerFactsSelected(key.snapshot(),key.subject(),key.predicates(),budget));
        }

        private Offering summaryOffering(UUID snapshot,String revision,Intake intake,String composition) {
            var values = selectedFacts(snapshot,revision,SUMMARY_PREDICATES);
            String offering = exact(values,ROOT+"core/isVersionOf");
            String role = exact(values,ROOT+"capability/providerDeclaration");
            String capability = exact(values,ROOT+"capability/realizesCapability");
            String contract = exact(values,ROOT+"capability/commitsToContractRevision");
            if (offering == null || role == null || capability == null || contract == null
                    || !values.getOrDefault(TYPE,Set.of()).contains(ROOT+"core/ResourceVersion")
                    || !selectedFacts(snapshot,offering,Set.of(TYPE)).getOrDefault(TYPE,Set.of()).contains(ROOT+"capability/CapabilityOffering")
                    || !selectedFacts(snapshot,role,Set.of(TYPE)).getOrDefault(TYPE,Set.of()).contains(ROOT+"asset/ProviderRole")) return null;
            String contractIri = exact(selectedFacts(snapshot,contract,Set.of(ROOT+"core/isVersionOf")),ROOT+"core/isVersionOf");
            if (contractIri == null || !authorizedTarget(snapshot,capability,intake,composition)) return null;
            var required = new HashSet<>(List.of(revision,offering,role,contract,contractIri));
            String capabilityStable = exact(selectedFacts(snapshot,capability,Set.of(ROOT+"core/isVersionOf")),ROOT+"core/isVersionOf");
            if (capabilityStable != null) required.add(capabilityStable);
            if (!permits(grant(required,intake))) return null;
            var assets = new TreeSet<String>();
            for (String asset : store.providerSubjects(snapshot,ROOT+"asset/hasProviderRole",role,budget)) {
                String stable = exact(selectedFacts(snapshot,asset,Set.of(ROOT+"core/isVersionOf")),ROOT+"core/isVersionOf");
                if (stable != null && intake.envelope().provider().equals(SemanticRegistry.ownerOf(owners,asset,budget))
                        && permits(grant(Set.of(asset,stable),intake))) {
                    assets.add(asset);
                }
            }
            if (assets.isEmpty()) return null;
            var bindings = new TreeSet<String>();
            Iterable<String> bindingCandidates = sectionSelection != null
                    && sectionSelection.kind().equals("CONTRACT")
                    ? sectionSelection.candidates().stream().map(Tdb2KnowledgeStore.SectionCandidate::bindingRevision)
                        .filter(value -> value != null && !value.isBlank()).distinct().toList()
                    : store.providerSubjects(snapshot,ROOT+"interface/exposesOfferingRevision",revision,budget);
            for (String binding : bindingCandidates) {
                var bindingFacts = selectedFacts(snapshot,binding,
                        Set.of(ROOT+"core/isVersionOf",ROOT+"interface/implementsContractRevision",
                                ROOT+"interface/exposesOfferingRevision"));
                String stable = exact(bindingFacts,ROOT+"core/isVersionOf");
                if (stable != null && contract.equals(exact(bindingFacts,ROOT+"interface/implementsContractRevision"))
                        && revision.equals(exact(bindingFacts,ROOT+"interface/exposesOfferingRevision"))
                        && permits(grant(Set.of(binding,stable),intake))) bindings.add(binding);
            }
            var pins = new PinParts(offering,revision,capabilityStable == null ? capability : capabilityStable,
                    capabilityStable == null ? null : capability,assets.first(),contractIri,contract,intake.origin(),
                    intake.source() == null ? null : intake.envelope().source(),
                    intake.source() == null ? null : intake.envelope().revision(),List.copyOf(bindings));
            return new Offering(pins,List.of(),Set.of(),assets,bindings,intake.origin());
        }

        private boolean superseded(UUID registration) {
            return supersessions.computeIfAbsent(registration, id -> store.superseded(id,budget));
        }

        /** Minimal historical admission proof for a current search row. Detailed
         * associations are evaluated at the current snapshot for its summary. */
        private boolean publicationProof(UUID snapshot,String revision,Intake intake,String composition) {
            var values = selectedFacts(snapshot,revision,SUMMARY_PREDICATES);
            String offering = exact(values,ROOT+"core/isVersionOf");
            String role = exact(values,ROOT+"capability/providerDeclaration");
            String capability = exact(values,ROOT+"capability/realizesCapability");
            String contract = exact(values,ROOT+"capability/commitsToContractRevision");
            if (offering == null || role == null || capability == null || contract == null
                    || !values.getOrDefault(TYPE,Set.of()).contains(ROOT+"core/ResourceVersion")
                    || !selectedFacts(snapshot,offering,Set.of(TYPE)).getOrDefault(TYPE,Set.of()).contains(ROOT+"capability/CapabilityOffering")
                    || !selectedFacts(snapshot,role,Set.of(TYPE)).getOrDefault(TYPE,Set.of()).contains(ROOT+"asset/ProviderRole")) return false;
            String contractIri = exact(selectedFacts(snapshot,contract,Set.of(ROOT+"core/isVersionOf")),ROOT+"core/isVersionOf");
            if (contractIri == null || !authorizedTarget(snapshot,capability,intake,composition)) return false;
            var required = new HashSet<>(List.of(revision,offering,role,contract,contractIri));
            String capabilityStable = exact(selectedFacts(snapshot,capability,Set.of(ROOT+"core/isVersionOf")),ROOT+"core/isVersionOf");
            if (capabilityStable != null) required.add(capabilityStable);
            if (!permits(grant(required,intake))) return false;
            for (String asset : store.providerSubjects(snapshot,ROOT+"asset/hasProviderRole",role,budget)) {
                String stable = exact(selectedFacts(snapshot,asset,Set.of(ROOT+"core/isVersionOf")),ROOT+"core/isVersionOf");
                if (stable != null && intake.envelope().provider().equals(SemanticRegistry.ownerOf(owners,asset,budget))
                        && permits(grant(Set.of(asset,stable),intake))) return true;
            }
            return false;
        }

        Intake readIntake(UUID id) {
            return receipts.computeIfAbsent(id,key -> {
                budget.examine();
                var envelope = store.envelope(key).orElseThrow(() -> new IllegalStateException("PROVIDER_READ_UNAVAILABLE"));
                String source = null;
                Origin origin;
                RegistrationInbox.TechnicalRegistration technicalRegistration = null;
                var resources = new TreeSet<String>();
                if (envelope.origin().equals("NATIVE")) {
                    budget.examine();
                    var packet = store.pending(key).orElseThrow().packet();
                    var model = ModelFactory.createDefaultModel();
                    try {
                        resources.addAll(grammar.parse(Base64.getDecoder().decode(packet.payloadBase64()),model));
                        var triples = model.getGraph().find();
                        try { while (triples.hasNext()) { budget.examine(); triples.next(); } }
                        finally { triples.close(); }
                    } finally { model.close(); }
                    origin = packet.intent() == null ? Origin.NATIVE : legacyImportOrigin(packet);
                } else {
                    budget.examine();
                    var technical = store.technical(key).orElseThrow().registration();
                    technicalRegistration = technical;
                    source = technical.resource();
                    if (!envelope.provider().equals(owners.get(source)))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    resources.add(source);
                    origin = Origin.valueOf(technical.origin());
                }
                var targets = new ArrayList<Target>();
                var compiled = new HashSet<String>();
                var publishedOperations = new HashMap<String,String>();
                var publishedOfferings = new HashMap<String,String>();
                var publishedIdentifiers = new HashMap<String,String>();
                boolean compiledWitness = false;
                JsonObject assessments = null;
                UUID confirmedBy = null;
                if (!permits(new Grant(Set.copyOf(resources),Map.of())))
                    return new Intake(envelope,Set.copyOf(resources),source,origin,List.of(),Set.of(),
                            technicalRegistration,Map.of(),Map.of(),Map.of(),null,null);
                budget.examine();
                var confirmation = store.confirmation(key);
                if (confirmation.isPresent()) {
                    var qualification = store.qualification(key).orElseThrow();
                    if (!envelope.digest().equals(qualification.packetDigest())
                            || !confirmation.get().qualification().equals(qualification.id()))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    var evidence = JsonParser.parseString(qualification.evidence()).getAsJsonObject();
                    assessments = evidence.getAsJsonObject("assessments");
                    var identity = evidence.getAsJsonObject("identity");
                    if (assessments != null && !assessments.isEmpty()
                            && identity.has("version") && identity.get("version").getAsInt()==2
                            && evidence.has("digest") && confirmation.get().associationDigest()
                                    .equals(evidence.get("digest").getAsString())) {
                        confirmedBy=confirmation.get().id();
                        var audit=confirmation.get().audit();
                        if (audit!=null && "AUTOMATIC".equals(audit.mode())) automaticDecisions.add(confirmedBy);
                    }
                    for (var item : identity.getAsJsonArray("scope")) {
                        budget.examine();
                        resources.add(item.getAsString());
                    }
                    if (!permits(new Grant(Set.copyOf(resources),Map.of())))
                        return new Intake(envelope,Set.copyOf(resources),source,origin,List.of(),Set.of(),
                                technicalRegistration,Map.of(),Map.of(),Map.of(),null,null);
                    if (!summaryOnly || origin == Origin.NATIVE)
                    for (var item : identity.getAsJsonArray("targets")) {
                        budget.examine();
                        var target = item.getAsJsonObject();
                        if (sectionSelection != null && !"CAPABILITY".equals(target.get("category").getAsString()))
                            continue;
                        var selector = new ArrayList<String>();
                        if (!(summaryFacts && searchProjection))
                            for (var part : target.getAsJsonArray("selector")) {
                                budget.examine();
                                selector.add(part.getAsString());
                            }
                        var selectedTarget = new Target(target.get("category").getAsString(),List.copyOf(selector),
                                target.get("canonical").getAsString(),target.get("edition").getAsString());
                        targets.add(selectedTarget);
                        if (!summaryOnly && !searchProjection) rememberSource(confirmedBy,selectedTarget,target);
                    }
                    if (sectionSelection != null && sectionSelection.kind().equals("MAPPING")) {
                        var requested=new LinkedHashSet<Target>();
                        for (var candidate : sectionSelection.candidates()) {
                            budget.examine();
                            var selector=new ArrayList<String>();
                            for (var part : JsonParser.parseString(candidate.selector()).getAsJsonArray()) {
                                budget.examine();
                                selector.add(part.getAsString());
                            }
                            requested.add(new Target(candidate.category(),List.copyOf(selector),
                                    candidate.target(),candidate.edition()));
                        }
                        // The chain is an access path, never semantic authority.
                        // Validate selected targets against the immutable confirmed
                        // qualification before using their selector or category.
                        var missing=new HashSet<>(requested);
                        for (var item : identity.getAsJsonArray("targets")) {
                            if (missing.isEmpty()) break;
                            budget.examine();
                            var row=item.getAsJsonObject();
                            var selector=new ArrayList<String>();
                            for (var part : row.getAsJsonArray("selector")) {
                                budget.examine();
                                selector.add(part.getAsString());
                            }
                            var selectedTarget = new Target(row.get("category").getAsString(),
                                    List.copyOf(selector),row.get("canonical").getAsString(),
                                    row.get("edition").getAsString());
                            if (missing.remove(selectedTarget)) rememberSource(confirmedBy,selectedTarget,row);
                        }
                        if (!missing.isEmpty())
                            throw new IllegalStateException("JOURNAL_EFFECT_INCONSISTENT");
                        for (var target : requested) if (!targets.contains(target)) targets.add(target);
                    }
                    if (summaryOnly && origin != Origin.NATIVE)
                    for (String revision : selectedRevisionsByRegistration.getOrDefault(key,Set.of())) {
                        var selected = store.journalEffectTarget(key,revision,budget);
                        selected.ifPresent(target -> targets.add(new Target("CAPABILITY",List.of(),
                                target.canonical(),target.edition())));
                    }
                    var publication = evidence.getAsJsonObject("publication");
                    byte[] bytes = publication.get("triples").getAsString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    if (!publication.get("digest").getAsString().equals(sha256(bytes)))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    if (summaryCollection) compiledWitness = true;
                    // With no semantic targets, an unrestricted administrator's
                    // search needs no generated-subject provenance to decide a
                    // resource grant. The signed publication digest is still checked.
                    boolean needSubjects = !searchProjection || !unrestrictedAdministrator || !targets.isEmpty();
                    var indexedPublication = needSubjects && (!summaryCollection || historySummary)
                            ? store.journalCompiledPublication(key,budget)
                            : Optional.<Tdb2KnowledgeStore.CompiledPublication>empty();
                    if (indexedPublication.isPresent()) {
                        compiledWitness = true;
                        compiled.addAll(indexedPublication.get().subjects());
                        if (!searchProjection && !summaryOnly) {
                            for (var edge : indexedPublication.get().pins().operations())
                                exactPublished(publishedOperations,edge.subject(),edge.value());
                            for (var edge : indexedPublication.get().pins().offerings())
                                exactPublished(publishedOfferings,edge.subject(),edge.value());
                            for (var edge : indexedPublication.get().pins().identifiers())
                                exactPublished(publishedIdentifiers,edge.subject(),edge.value());
                        }
                    }
                    else if (needSubjects && !summaryCollection)
                        org.apache.jena.riot.RDFParser.source(new java.io.ByteArrayInputStream(bytes))
                                .lang(org.apache.jena.riot.Lang.NTRIPLES)
                                .parse(new org.apache.jena.riot.system.StreamRDFBase() {
                                    @Override public void triple(org.apache.jena.graph.Triple triple) {
                                        budget.examine();
                                        if (!triple.getSubject().isURI()) return;
                                        String subject = triple.getSubject().getURI();
                                        compiled.add(subject);
                                        if (!triple.getPredicate().isURI()) return;
                                        String predicate = triple.getPredicate().getURI();
                                        if (searchProjection) return;
                                        if (predicate.equals(ROOT+"interface/usesOperation") && triple.getObject().isURI())
                                            exactPublished(publishedOperations,subject,triple.getObject().getURI());
                                        else if (predicate.equals(ROOT+"interface/exposesOfferingRevision")
                                                && triple.getObject().isURI())
                                            exactPublished(publishedOfferings,subject,triple.getObject().getURI());
                                        else if (predicate.equals(ROOT+"interface/operationIdentifier")
                                                && triple.getObject().isLiteral())
                                            exactPublished(publishedIdentifiers,subject,
                                                    triple.getObject().getLiteralLexicalForm());
                                    }
                                });
                    if (summaryCollection && !searchProjection && !summaryOnly
                            && technicalRegistration != null) {
                        var pins = store.journalPublicationPins(key,budget)
                                .orElseThrow(() -> new IllegalStateException("PROVIDER_READ_UNAVAILABLE"));
                        for (var edge : pins.operations())
                            exactPublished(publishedOperations,edge.subject(),edge.value());
                        for (var edge : pins.offerings())
                            exactPublished(publishedOfferings,edge.subject(),edge.value());
                        for (var edge : pins.identifiers())
                            exactPublished(publishedIdentifiers,edge.subject(),edge.value());
                    }
                }
                Set<String> subjects = summaryCollection && compiledWitness && !historySummary ? new AbstractSet<String>() {
                    @Override public boolean contains(Object subject) {
                        if (!(subject instanceof String iri)) return false;
                        UUID effect = effectByRegistration.get(key);
                        if (effect == null) throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                        return compiledMembership.computeIfAbsent(List.of(effect,iri),ignored ->
                                store.journalCompiledContainsEvent(effect,iri,budget));
                    }
                    @Override public Iterator<String> iterator() { throw new UnsupportedOperationException(); }
                    @Override public int size() { throw new UnsupportedOperationException(); }
                } : Set.copyOf(compiled);
                return new Intake(envelope,Set.copyOf(resources),source,origin,List.copyOf(targets),
                        subjects,technicalRegistration,Map.copyOf(publishedOperations),
                        Map.copyOf(publishedOfferings),Map.copyOf(publishedIdentifiers),assessments,confirmedBy);
            });
        }

        /** Load exact immutable publication pins only after a history event is selected. */
        Intake fullIntake(UUID id) {
            return fullReceipts.computeIfAbsent(id,key -> {
                var base = readIntake(key);
                var publication = store.journalCompiledPublication(key,budget)
                        .orElseThrow(() -> new IllegalStateException("PROVIDER_READ_UNAVAILABLE"));
                var operations = new HashMap<String,String>();
                var offerings = new HashMap<String,String>();
                var identifiers = new HashMap<String,String>();
                for (var edge : publication.pins().operations())
                    exactPublished(operations,edge.subject(),edge.value());
                for (var edge : publication.pins().offerings())
                    exactPublished(offerings,edge.subject(),edge.value());
                for (var edge : publication.pins().identifiers())
                    exactPublished(identifiers,edge.subject(),edge.value());
                return new Intake(base.envelope(),base.resources(),base.source(),base.origin(),base.targets(),
                        publication.subjects(),base.technical(),Map.copyOf(operations),Map.copyOf(offerings),
                        Map.copyOf(identifiers),base.assessments(),base.confirmedBy());
            });
        }

        private void exactPublished(Map<String,String> values,String subject,String value) {
            budget.examine();
            String previous = values.putIfAbsent(subject,value);
            if (previous != null && !previous.equals(value))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
        }

        private Origin legacyImportOrigin(RegistrationInbox.Packet packet) {
            budget.examine();
            var intent = store.importIntent(packet.issuer(),packet.provider(),packet.intent());
            if (!"1".equals(intent.version()) || !packet.key().equals("import-"+packet.intent())
                    || !packet.digest().equals(intent.packetDigest()) || !packet.fingerprint().equals(intent.fingerprint())
                    || !packet.payloadBase64().equals(intent.payloadBase64())
                    || !packet.composition().equals(intent.composition()) || !packet.base().equals(intent.base()))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            budget.examine();
            try {
                var source = JsonParser.parseString(intent.configuration()).getAsJsonObject();
                var format = source.getAsJsonObject("format");
                var adapter = source.getAsJsonObject("adapter");
                return intent.source().toString().equals(source.get("id").getAsString())
                        && "openapi".equals(format.get("sourceType").getAsString())
                        && "openapi".equals(adapter.get("id").getAsString())
                        && Set.of("1","2").contains(adapter.get("version").getAsString()) ? Origin.OPENAPI : null;
            } catch (NullPointerException | IllegalStateException | com.google.gson.JsonParseException unproven) {
                return null;
            }
        }

        private Optional<List<Revision>> historyScope(RegistryJournal.Decision event,Intake intake,UUID snapshot) {
            return historyScopes.computeIfAbsent(event,ignored -> {
                UUID source="SUPERSEDED".equals(event.state())?UUID.fromString(event.plan()):event.id();
                var scope = new TreeSet<>(store.journalEffectSubjects(source,budget));
                var affected = new ArrayList<Revision>();
                for (String iri : store.journalEffectRevisions(source,budget)) {
                    var values=summaryFacts
                            ?selectedFacts(snapshot,iri,Set.of(ROOT+"core/isVersionOf",
                                    ROOT+"core/supersedesVersion"))
                            :facts(snapshot,iri);
                    String stable = exact(values,ROOT+"core/isVersionOf");
                    if (values.containsKey(ROOT+"core/supersedesVersion")) revisedHistoryEvents.add(event.id());
                    scope.add(iri);
                    if (stable != null) scope.add(stable);
                    affected.add(new Revision(stable,iri));
                }
                return permits(grant(scope,intake)) ? Optional.of(List.copyOf(affected)) : Optional.empty();
            });
        }

        Offering offering(UUID snapshot,String revision,Intake intake,String currentComposition,boolean search,
                boolean historicalCoreOnly) {
            var values = facts(snapshot,revision);
            String offering = exact(values,ROOT+"core/isVersionOf");
            String role = exact(values,ROOT+"capability/providerDeclaration");
            String capability = exact(values,ROOT+"capability/realizesCapability");
            String contract = exact(values,ROOT+"capability/commitsToContractRevision");
            if (offering == null || role == null || capability == null || contract == null
                    || !values.getOrDefault(TYPE,Set.of()).contains(ROOT+"core/ResourceVersion")
                    || !facts(snapshot,offering).getOrDefault(TYPE,Set.of()).contains(ROOT+"capability/CapabilityOffering")
                    || !facts(snapshot,role).getOrDefault(TYPE,Set.of()).contains(ROOT+"asset/ProviderRole")) return null;
            String contractIri = exact(facts(snapshot,contract),ROOT+"core/isVersionOf");
            var capabilityFacts = facts(snapshot,capability);
            String capabilityStable = exact(capabilityFacts,ROOT+"core/isVersionOf");
            var required = new HashSet<>(List.of(revision,offering,role,contract));
            if (contractIri == null) return null;
            required.add(contractIri);
            if (!authorizedTarget(snapshot,capability,intake,currentComposition)) return null;
            if (capabilityStable != null) required.add(capabilityStable);
            if (!permits(grant(required,intake))) return null;
            var assets = new TreeSet<String>();
            for (String asset : store.providerSubjects(snapshot,ROOT+"asset/hasProviderRole",role,budget)) {
                String stable = exact(facts(snapshot,asset),ROOT+"core/isVersionOf");
                if (stable != null && intake.envelope().provider().equals(SemanticRegistry.ownerOf(owners,asset,budget))
                        && permits(grant(Set.of(asset,stable),intake))) assets.add(asset);
            }
            if (assets.isEmpty()) return null;
            var bindings = new TreeSet<String>();
            Iterable<String> bindingCandidates = sectionSelection != null
                    && sectionSelection.kind().equals("MAPPING") && intake.origin() == Origin.NATIVE
                    ? sectionSelection.candidates().stream().map(candidate -> {
                        var selector=new ArrayList<String>();
                        for (var part:JsonParser.parseString(candidate.selector()).getAsJsonArray())
                            selector.add(part.getAsString());
                        return selector;
                    }).filter(selector -> selector.size()>1 && selector.getFirst().equals("operations"))
                        .map(selector -> selector.get(1)).distinct().toList()
                    : store.providerSubjects(snapshot,ROOT+"interface/exposesOfferingRevision",revision,budget);
            for (String binding : bindingCandidates) {
                var bindingFacts = facts(snapshot,binding);
                String stable = exact(bindingFacts,ROOT+"core/isVersionOf");
                if (stable != null && contract.equals(exact(bindingFacts,ROOT+"interface/implementsContractRevision"))
                        && revision.equals(exact(bindingFacts,ROOT+"interface/exposesOfferingRevision"))
                        && permits(grant(Set.of(binding,stable),intake))) bindings.add(binding);
            }
            var pins = new PinParts(offering,revision,capabilityStable == null ? capability : capabilityStable,
                    capabilityStable == null ? null : capability,assets.first(),contractIri,contract,intake.origin(),
                    intake.source() == null ? null : intake.envelope().source(),
                    intake.source() == null ? null : intake.envelope().revision(),List.copyOf(bindings));
            // Historical names need validated pins and bindings, not semantic mappings.
            // Withdrawn providers still receive full enrichment for their summary.
            if (historicalCoreOnly || search && (intake.targets().isEmpty() || sectorRoots.isEmpty()))
                return new Offering(pins,List.of(),Set.of(),assets,bindings,intake.origin());
            var witnesses = new LinkedHashSet<>(required);
            witnesses.addAll(bindings);
            for (String binding : bindings)
                for (String edge : List.of("hasCorrespondence","hasContainer")) {
                    for (String iri : facts(snapshot,binding).getOrDefault(ROOT+"interface/"+edge,Set.of()))
                        if (permits(grant(Set.of(iri),intake))) witnesses.add(iri);
                }
            for (String iri : facts(snapshot,contract).getOrDefault(ROOT+"capability/hasParameter",Set.of()))
                if (permits(grant(Set.of(iri),intake))) witnesses.add(iri);
            var links = new HashMap<String,Set<Link>>();
            for (String subject : witnesses) {
                if (!intake.compiledSubjects().contains(subject)) continue;
                for (String reference : facts(snapshot,subject).getOrDefault(ROOT+"core/hasSemanticReference",Set.of())) {
                    budget.examine();
                    if (!intake.compiledSubjects().contains(reference)) continue;
                    // A Native packet can carry an authored citation beside the exact
                    // reference generated by independent confirmation. Only the latter
                    // identifies the confirmed association.
                    if (intake.origin() == Origin.NATIVE && (intake.resources().contains(reference)
                            || !subject.equals(SemanticRegistry.nativeReferenceSource(reference,true)))) continue;
                    if (!permits(grant(Set.of(reference),intake))) continue;
                    var referenceFacts = facts(snapshot,reference);
                    String term = exact(referenceFacts,ROOT+"core/referencedTermIRI");
                    if (term != null) links.computeIfAbsent(term,ignored -> new HashSet<>()).add(
                            new Link(reference,exact(referenceFacts,ROOT+"core/referencedOntologyIRI"),
                                    exact(referenceFacts,ROOT+"core/referencedVocabularyGraphIRI")));
                }
            }
            var mappings = new ArrayList<Mapping>();
            var domains = EnumSet.noneOf(Sector.class);
            boolean matchingComposition = currentComposition.equals(intake.envelope().composition());
            var importedOwners = !search && intake.origin() != Origin.NATIVE && !intake.targets().isEmpty()
                    ? importedAssociationOwners(snapshot,bindings,witnesses,intake) : Map.<AssociationKey,Set<String>>of();
            var counts = new HashMap<String,Integer>();
            var targets = new ArrayList<Target>();
            for (var target : intake.targets()) {
                budget.examine();
                if (intake.origin() == Origin.NATIVE && (target.selector().size() < 2
                        || !"operations".equals(target.selector().getFirst())
                        || !bindings.contains(target.selector().get(1)))) continue;
                targets.add(target);
                counts.merge(target.canonical(),1,Integer::sum);
            }
            for (var target : targets) {
                budget.examine();
                var candidates = links.getOrDefault(target.canonical(),Set.of());
                if (!search) {
                    var owners = target.category().equals("CAPABILITY") ? Set.of(revision)
                            : intake.origin() == Origin.NATIVE
                                ? nativeAssociationOwners(snapshot,bindings,witnesses,intake,target.selector())
                                : importedOwners.getOrDefault(new AssociationKey(pointer(target.selector()),
                                        target.category().equals("OUTPUT") ? ROOT+"capability/OUTPUT"
                                                : ROOT+"capability/INPUT"),Set.of());
                    candidates = candidates.stream().filter(link -> owners.stream().anyMatch(owner ->
                            facts(snapshot,owner).getOrDefault(ROOT+"core/hasSemanticReference",Set.of())
                                    .contains(link.reference()))).collect(java.util.stream.Collectors.toSet());
                }
                if ((search && counts.get(target.canonical()) != 1) || candidates.size() != 1
                        || !authorizedTarget(snapshot,target.canonical(),intake,currentComposition)) continue;
                var link = candidates.iterator().next();
                if (link.vocabulary() != null && !link.vocabulary().equals(target.edition())) continue;
                if (!search) mappings.add(new Mapping(revision,link.reference(),target.canonical(),target.edition(),
                        target.category(),target.selector(),null,null,null,link.ontology(),
                        matchSources.getOrDefault(intake.confirmedBy(),Map.of()).get(target),
                        intake.confirmedBy() == null ? null : !automaticDecisions.contains(intake.confirmedBy())));
                if (matchingComposition && link.ontology() != null) {
                    Sector owner = null;
                    boolean ambiguous = false;
                    for (var sector : sectorRoots.entrySet()) {
                        if (!target.edition().equals(sector.getValue().get(link.ontology()))) continue;
                        if (owner != null) ambiguous = true;
                        owner = sector.getKey();
                    }
                    if (!ambiguous && owner != null) domains.add(owner);
                }
            }
            return new Offering(pins,List.copyOf(mappings),domains,assets,bindings,
                    intake.origin());
        }

        /** Resolve a field to its published reference owner before describing a reused concept. */
        private String pointer(List<String> selector) {
            return selector.stream()
                    .map(part -> part.replace("~","~0").replace("/","~1"))
                    .collect(java.util.stream.Collectors.joining("/","/",""));
        }

        private Map<AssociationKey,Set<String>> importedAssociationOwners(UUID snapshot,Set<String> bindings,
                Set<String> witnesses,Intake intake) {
            var owners = new HashMap<AssociationKey,Set<String>>();
            var requestedPointers = new HashSet<String>();
            for (var target : intake.targets())
                if (!target.category().equals("CAPABILITY")) requestedPointers.add(pointer(target.selector()));
            for (String binding : bindings)
                for (String field : facts(snapshot,binding).getOrDefault(ROOT+"interface/hasCorrespondence",Set.of())) {
                    budget.examine();
                    if (!witnesses.contains(field)) continue;
                    var fieldFacts = facts(snapshot,field);
                    String pointer = selector(snapshot,field,ROOT+"interface/selector");
                    if (pointer == null || !requestedPointers.contains(pointer)) continue;
                    String slot = exact(fieldFacts,ROOT+"interface/contractSlot");
                    if (slot == null || !witnesses.contains(slot)
                            || !permits(grant(Set.of(slot),intake))) continue;
                    String direction = exact(facts(snapshot,slot),ROOT+"capability/direction");
                    if (direction != null) owners.computeIfAbsent(new AssociationKey(pointer,direction),
                            ignored -> new HashSet<>()).add(slot);
                }
            owners.replaceAll((key,value) -> Set.copyOf(value));
            return Map.copyOf(owners);
        }

        private Set<String> nativeAssociationOwners(UUID snapshot,Set<String> bindings,
                Set<String> witnesses,Intake intake,List<String> selector) {
            if (selector.size() < 5 || !bindings.contains(selector.get(1))) return Set.of();
            String binding = selector.get(1);
            var model = ModelFactory.createDefaultModel();
            try {
                var subjects = new HashSet<String>();
                subjects.add(binding);
                var bindingFacts = facts(snapshot,binding);
                for (String edge : List.of("hasCorrespondence","hasContainer"))
                    for (String child : bindingFacts.getOrDefault(ROOT+"interface/"+edge,Set.of()))
                        if (witnesses.contains(child)) subjects.add(child);
                for (String subject : List.copyOf(subjects)) {
                    budget.examine();
                    for (String slot : facts(snapshot,subject).getOrDefault(ROOT+"interface/contractSlot",Set.of()))
                        if (witnesses.contains(slot) && permits(grant(Set.of(slot),intake))) subjects.add(slot);
                }
                for (String subject : subjects) {
                    var resource = model.createResource(subject);
                    for (String predicate : List.of("hasCorrespondence","hasContainer","contractSlot",
                            "withinContainer","location")) {
                        String iri = ROOT+"interface/"+predicate;
                        for (String value : facts(snapshot,subject).getOrDefault(iri,Set.of())) {
                            budget.examine();
                            if (Set.of("hasCorrespondence","hasContainer","contractSlot","withinContainer")
                                    .contains(predicate) && !subjects.contains(value)) continue;
                            resource.addProperty(model.createProperty(iri),model.createResource(value));
                        }
                    }
                    for (String predicate : List.of("selector","technicalInputSchema","technicalOutputSchema")) {
                        String value = selector(snapshot,subject,ROOT+"interface/"+predicate);
                        if (value != null) resource.addLiteral(model.createProperty(ROOT+"interface/"+predicate),value);
                    }
                }
                return Set.of(SemanticRegistry.nativeAssociationOwner(model,model.getResource(binding),selector).getURI());
            } catch (IllegalStateException unresolved) {
                return Set.of();
            } finally { model.close(); }
        }

        private String selector(UUID snapshot,String subject,String predicate) {
            var values = selectorCache.computeIfAbsent(new FactKey(snapshot,subject),key -> {
                var result = new HashMap<String,String>();
                var allowed = Set.of(ROOT+"interface/selector",ROOT+"interface/technicalInputSchema",
                        ROOT+"interface/technicalOutputSchema");
                var annotations = store.providerAnnotations(key.snapshot(),key.subject(),allowed,budget);
                for (String field : allowed) {
                    var literals = annotations.stream().filter(row -> field.equals(row.predicate()))
                            .map(Tdb2KnowledgeStore.ProviderAnnotation::value).distinct().toList();
                    if (literals.size() == 1) result.put(field,literals.getFirst());
                }
                return Map.copyOf(result);
            });
            return values.get(predicate);
        }

        RuntimeRegistry.ProviderObservation observe(UUID snapshot,String composition,Map<String,Group> groups) {
            if (runtime == null) return new RuntimeRegistry.ProviderObservation(Instant.now(),List.of());
            var pins = new HashMap<String,Set<String>>();
            var joined = new HashMap<String,Map<String,Set<String>>>();
            for (var group : groups.values()) {
                var offered = group.runtimePins;
                if (!offered.isEmpty()) pins.put(group.id,offered);
                for (String iri : offered) {
                    budget.examine();
                    var values = facts(snapshot,iri);
                    joined.put(iri,values);
                    for (String edge : List.of("core/isVersionOf","capability/commitsToContractRevision","capability/providerDeclaration"))
                        for (String ref : values.getOrDefault(ROOT+edge,Set.of())) {
                            var related = facts(snapshot,ref);
                            joined.put(ref,related);
                            for (String stable : related.getOrDefault(ROOT+"core/isVersionOf",Set.of()))
                                joined.put(stable,facts(snapshot,stable));
                        }
                }
            }
            if (pins.isEmpty()) return new RuntimeRegistry.ProviderObservation(Instant.now(),List.of());
            return runtime.observeProviderPins(new PublishedMembership.PublishedFacts(snapshot,composition,joined),
                    pins,offerings -> {
                        runtimeEligibility = registry.providerPublicationEligibility(offerings,snapshot,budget);
                        return runtimeEligibility;
                    },budget,runtimeCandidateIds);
        }

        Map<String,Set<String>> facts(UUID snapshot,String subject) {
            budget.examine();
            return facts.computeIfAbsent(new FactKey(snapshot,subject),
                    key -> store.providerFacts(key.snapshot(),key.subject(),budget));
        }

        Grant grant(Set<String> resources,Intake intake) {
            budget.examine();
            var byResource = selectedGrants.computeIfAbsent(intake,ignored -> new HashMap<>());
            var cached = byResource.get(resources);
            if (cached != null) return cached;
            var generated = new HashMap<String,String>();
            for (String iri : resources) {
                budget.examine();
                if (!intake.compiledSubjects().contains(iri)) continue;
                if (intake.source() != null && iri.startsWith(intake.source()+":published:")
                        && intake.envelope().provider().equals(SemanticRegistry.ownerOf(owners,iri,budget)))
                    generated.put(iri,intake.source());
                else if (intake.origin() == Origin.NATIVE) {
                    String attributed = SemanticRegistry.nativeReferenceSource(iri,true);
                    if (attributed != null && intake.resources().contains(attributed)
                            && intake.envelope().provider().equals(owners.get(attributed)))
                        generated.put(iri,attributed);
                }
            }
            var result = new Grant(Set.copyOf(resources),Map.copyOf(generated));
            byResource.put(result.resources(),result);
            return result;
        }

        boolean authorizedTarget(UUID snapshot,String canonical,Intake intake,String composition) {
            if (permits(grant(Set.of(canonical),intake))) return true;
            for (var target : intake.targets()) {
                budget.examine();
                if (!canonical.equals(target.canonical())) continue;
                String scope;
                if (target.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")) {
                    if (!store.providerGraphActive(snapshot,target.edition(),budget)) continue;
                    scope = EnterpriseSemanticCatalog.namespaceGrant(EnterpriseSemanticCatalog.namespace(canonical));
                } else {
                    if (!composition.equals(intake.envelope().composition())) continue;
                    scope = "urn:karabakom:catalog:standard-read";
                    // Native qualification records enterprise namespace grants in
                    // its extra scope. The installed target itself is already in
                    // the exact confirmed association.
                    if (intake.origin() == Origin.NATIVE && permits(new Grant(Set.of(scope),Map.of()))) return true;
                }
                if (intake.resources().contains(scope) && permits(new Grant(Set.of(scope),Map.of()))) return true;
            }
            return false;
        }

        boolean permits(Grant grant) {
            budget.examine();
            if (allowed.contains(grant)) return true;
            if (denied.contains(grant)) return false;
            if (searchProjection && unrestrictedAdministrator) {
                allowed.add(grant);
                return true;
            }
            try { authorize(grant); }
            catch (SecurityException unavailable) {
                if (!"RESOURCE_DENIED".equals(unavailable.getMessage())) throw unavailable;
                denied.add(grant);
                return false;
            }
            allowed.add(grant);
            return true;
        }

        void authorize(Grant grant) {
            budget.examine();
            for (String ignored : grant.resources()) budget.examine();
            authority.govern(grant.resources(),grant.generated(),correlation);
        }
    }

    private static String exact(Map<String,Set<String>> facts,String predicate) {
        var values = facts.getOrDefault(predicate,Set.of());
        return values.size() == 1 ? values.iterator().next() : null;
    }

    private static Instant later(Instant first,Instant second) {
        return first == null || second != null && first.isBefore(second) ? second : first;
    }

    private static String sha256(byte[] input) {
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(input)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }

    private static final class Group {
        final String id;
        final List<Offering> active = new ArrayList<>();
        final List<Offering> removed = new ArrayList<>();
        final Map<String,UUID> anchors = new TreeMap<>();
        final Set<String> runtimePins = new HashSet<>();
        final Map<RegistryJournal.Decision,Set<Revision>> events = new LinkedHashMap<>();
        final Set<UUID> revised = new HashSet<>();
        boolean incompleteWithdrawal;
        Instant currentUpdated;
        Instant removedUpdated;

        Group(String id) { this.id = id; }

        void addHistory(RegistryJournal.Decision effect,Optional<List<Revision>> scope,boolean revision) {
            scope.ifPresent(revisions -> events.computeIfAbsent(effect,ignored -> new LinkedHashSet<>()).addAll(revisions));
            if (effect.state().equals("PUBLISHED") && revision) revised.add(effect.id());
        }

        List<History> history() {
            return events.entrySet().stream().map(entry -> {
                var event = entry.getKey();
                String type = event.state().equals("SUPERSEDED") ? "SUPERSESSION"
                        : event.state().equals("WITHDRAWN") ? "WITHDRAWAL"
                        : revised.contains(event.id()) ? "REVISION" : "PUBLICATION";
                return new History(event.id(),event.registration(),type,
                        event.time(),List.copyOf(entry.getValue()));
            }).toList();
        }
    }
}
