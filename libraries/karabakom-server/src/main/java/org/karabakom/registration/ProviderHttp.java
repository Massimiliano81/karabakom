// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import com.google.gson.*;
import com.google.gson.stream.*;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.karabakom.persistence.ProviderReadBudget;
import org.karabakom.registry.ProviderRegistry;
import org.karabakom.registry.ProviderRegistry.*;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.security.ResourceServer.Principal;
import org.karabakom.setup.Installation.Sector;

/** JSON transport for the Providers projection. Cursors and cached page anchors
 * are bound to authenticated caller identity and expire within this listener. */
final class ProviderHttp {
    static final String COLLECTION = "/api/v1/registry/providers/";
    private static final Gson JSON = new GsonBuilder().serializeNulls().disableHtmlEscaping()
            .registerTypeAdapter(Instant.class,(JsonSerializer<Instant>)(value,type,context) ->
                    new JsonPrimitive(value.toString())).create();
    private static final int REQUEST_LIMIT = 8192, RESPONSE_LIMIT = 256 * 1024, ANCHOR_LIMIT = 64 * 1024;
    private static final int ANCHOR_OVERHEAD = 256;
    private static final long ANCHOR_IDLE = Duration.ofMinutes(2).toNanos();
    private static final Duration CURSOR_LIFETIME = Duration.ofMinutes(5);
    private static final String KEY_PATTERN = "[A-Za-z0-9_-]{1,128}";
    private static final List<String> SECTIONS = List.of("capabilities","capabilities-light","contracts","contracts-light","semantic-mapping","semantic-mapping-light","instances","instances-light","history","history-light","history-events-light");
    private static final Set<String> SEARCH = Set.of("query","origin","domain","leaseStatus","visibility","pageSize","cursor");
    private static final Set<String> DETAIL = Set.of("visibility","pageSize","cursor","language");
    private static final Set<String> CONTRACT_DETAIL = Set.of("visibility","language","contractRevisionIri","bindingRevisionIri");
    private static final Set<String> SELECTED_SECTION = Set.of("visibility","language","offeringRevisionIri","pageSize","cursor");
    private static final Set<String> SELECTED_DESCRIBE = Set.of("visibility","language","offeringRevisionIri","contractRevisionIri","bindingRevisionIri","evidenceId","eventId","instanceId","selectionKey");
    private final ProviderRegistry registry;
    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;
    private final Map<UUID,Anchor> pages = new LinkedHashMap<>();

    private record Caller(String issuer,String client,String subject,String session) {}
    private record Cursor(String route,Map<String,String> filters,int size,List<String> after,long expires,
            UUID snapshot) {}
    private record PagePins(Map<String,Map<String,UUID>> effects,Map<String,String> visiblePins) {}
    private record Anchor(byte[] payload,long touched) {}
    private record Page<T>(List<T> items,String next) {}
    private record SearchResponse(Map<String,List<Sector>> composition,List<Summary> items,String nextCursor,
            String leaseRefreshToken) {}
    private record LightProvider(String providerId,Visibility publicationState,String displayName,
            String description,List<Origin> origins,String lastUpdated,RuntimeRegistry.LeaseStatus leaseStatus,
            Map<String,Map<String,String>> provenance) {
        private LightProvider(String providerId,Visibility publicationState) {
            this(providerId,publicationState,null,null,List.of(),null,RuntimeRegistry.LeaseStatus.UNKNOWN,Map.of());
        }
        private LightProvider(ProviderRegistry.LightProviderIdentity identity,Visibility publicationState) {
            this(identity.providerId(),publicationState,identity.displayName(),identity.description(),
                    identity.origins(),identity.lastUpdated(),identity.leaseStatus(),identity.provenance());
        }
    }
    private record LightSearchResponse(Map<String,Object> composition,List<LightProvider> items,String nextCursor) {}
    private record InstanceIdentity(String instanceId,RuntimeRegistry.LeaseStatus leaseStatus,
            Instant lastHeartbeatAt,Instant expiresAt,boolean assetOnly) {}
    private record InstancePage(String providerId,List<?> items,String nextCursor,Instant observedAt,boolean observed) {}
    private record DetailResponse(Summary provider,List<String> availableSections) {}
    private record SectionResponse(String providerId,List<?> items,String nextCursor) {}
    private record InstancesResponse(String providerId,List<?> items,String nextCursor,Instant observedAt,String observation) {}
    private record Instance(String instanceId,String assetRevisionIri,Set<String> offeringRevisionIris,
            Set<String> bindingRevisionIris,RuntimeRegistry.LeaseStatus leaseStatus,
            List<String> capabilityNames,Instant lastHeartbeatAt,Instant expiresAt) {}
    private record Badge(String providerId,RuntimeRegistry.LeaseStatus leaseStatus) {}
    private record RefreshResponse(Instant observedAt,List<Badge> items) {}

    ProviderHttp(ProviderRegistry registry) {
        this.registry = registry;
        var secret = new byte[32];
        random.nextBytes(secret);
        key = new SecretKeySpec(secret,"AES");
    }

    void clearAnchors() {
        synchronized (pages) { pages.clear(); }
    }

    byte[] execute(HttpExchange exchange,Principal principal,String path,UUID correlation,ProviderReadBudget budget) throws IOException {
        var caller = new Caller(principal.issuer(),principal.client(),principal.subject(),principal.administratorSessionBinding());
        var route = path.substring(COLLECTION.length());
        String verb = exchange.getRequestMethod();
        Object result;
        if ("POST".equals(verb) && route.equals("quality")) {
            var fields = body(exchange,Set.of("action","scope","generation","offset","query","filter","detail"),budget);
            result = registry.quality(principal,fields,correlation,budget);
        } else if ("POST".equals(verb) && route.equals("search-light")) {
            result = searchLight(exchange,body(exchange,Set.of("query","origin","domain","leaseStatus","visibility","pageSize","cursor"),budget),
                    caller,principal,correlation,budget);
        } else if ("POST".equals(verb) && route.equals("search")) {
            result = search(exchange,body(exchange,SEARCH,budget),caller,principal,correlation,budget);
        } else if ("POST".equals(verb) && route.equals("lease-status")) {
            result = refresh(body(exchange,Set.of("leaseRefreshToken"),budget),caller,principal,correlation,budget);
        } else if (route.matches(KEY_PATTERN+"/summary-light")) {
            requireMethod(exchange,"GET");
            if (exchange.getRequestHeaders().containsKey("Content-Encoding")) throw bad("UNSUPPORTED_MEDIA_TYPE");
            String id=route.substring(0,route.indexOf('/'));
            String visibility=RegistrationHttp.header(exchange,"Provider-Visibility");
            var mode=visibility==null?Visibility.CURRENT:enumValue(Visibility.class,visibility);
            var exact=registry.lightProviderExactIdentity(principal,id,mode,null,correlation,budget);
            requireRevision(exchange,exact.snapshot());
            revisionResponse(exchange,exact.snapshot());
            var summary=JSON.toJsonTree(new LightProvider(exact.identity(),mode)).getAsJsonObject();
            if (mode==Visibility.CURRENT) summary.addProperty("publicationSelector",true);
            result=summary;
        } else if (route.matches(KEY_PATTERN)) {
            requireMethod(exchange,"GET");
            if (exchange.getRequestHeaders().containsKey("Content-Encoding")) throw bad("UNSUPPORTED_MEDIA_TYPE");
            String visibility = RegistrationHttp.header(exchange,"Provider-Visibility");
            var mode = visibility == null ? Visibility.CURRENT : enumValue(Visibility.class,visibility);
            var view = registry.summary(principal,route,true,correlation,budget);
            var provider = selected(view,route,mode);
            requireRevision(exchange,view.snapshot());
            revisionResponse(exchange,view.snapshot());
            result = new DetailResponse(provider.summary(),mode == Visibility.WITHDRAWN ? List.of("history") : SECTIONS);
        } else {
            var parts = route.split("/",-1);
            if (parts.length != 3 || !parts[0].matches(KEY_PATTERN) || (!SECTIONS.contains(parts[1]) && !parts[1].equals("publications-light"))
                    || !(parts[2].equals("search") || parts[1].equals("contracts")
                        && Set.of("describe","functional-search").contains(parts[2])
                        || parts[1].endsWith("-light") && parts[2].equals("describe"))) throw new NoSuchElementException();
            requireMethod(exchange,"POST");
            if (parts[1].equals("publications-light") && parts[2].equals("describe")) {
                var validation=registry.publicationValidation(principal,parts[0],
                        publication(body(exchange,Set.of("publicationId"),budget)),correlation,budget);
                requireRevision(exchange,validation.snapshot());
                revisionResponse(exchange,validation.snapshot());
                result=Map.of("providerId",parts[0],"publicationId",validation.publicationId(),
                        "checks",validation.checks());
            } else result = parts[1].equals("publications-light")
                    ? publications(parts[0],exchange,body(exchange,Set.of("pageSize","cursor"),budget),
                            caller,principal,correlation,budget)
                    : parts[1].equals("history-events-light")
                    ? historyEvents(parts[0],parts[2],exchange,
                            body(exchange,parts[2].equals("describe")?Set.of("eventId")
                                    :Set.of("pageSize","cursor","publicationId","capabilityIri"),budget),caller,principal,correlation,budget)
                    : parts[1].endsWith("-light") && !parts[1].equals("capabilities-light")
                    ? selectedSection(parts[0],parts[1],parts[2],exchange,
                            body(exchange,selectedFields(parts[1],parts[2]),budget),
                            caller,principal,correlation,budget)
                    : parts[1].equals("capabilities-light") && parts[2].equals("describe")
                    ? selectedCapability(parts[0],exchange,body(exchange,principal.administrator()
                            ? adminCapabilityFields() : SELECTED_DESCRIBE,budget),
                            principal,correlation,budget)
                    : parts[2].equals("describe")
                    ? contractDetail(exchange,parts[0],body(exchange,CONTRACT_DETAIL,budget),principal,correlation,budget)
                    : section(parts[0],parts[2].equals("functional-search") ? "contracts-functional" : parts[1],
                            exchange,body(exchange,parts[1].equals("capabilities-light")
                                    ?Set.of("visibility","pageSize","cursor","language","query","publicationId")
                                    :DETAIL,budget),caller,principal,correlation,budget);
        }
        budget.checkpoint();
        return encodeResponse(result,budget);
    }

    private static Set<String> selectedFields(String section,String action) {
        var fields=new HashSet<>(action.equals("describe")?SELECTED_DESCRIBE:SELECTED_SECTION);
        if (section.equals("instances-light")) fields.add("publicationId");
        return fields;
    }

    private static UUID publication(Map<String,String> fields) {
        if (!fields.containsKey("publicationId")) return null;
        try { return UUID.fromString(fields.get("publicationId")); }
        catch (IllegalArgumentException invalid) { throw bad("MALFORMED_REQUEST"); }
    }

    private Object publications(String id,HttpExchange exchange,Map<String,String> fields,Caller caller,
            Principal principal,UUID correlation,ProviderReadBudget budget) {
        int size=pageSize(fields);
        String route=id+"/publications-light";
        var after=after(fields,route,Map.of(),size,caller);
        if (after.size()>1) throw bad("INVALID_CURSOR");
        var page=registry.publications(principal,id,after.isEmpty()?null:after.getFirst(),size,
                cursorSnapshot(fields,caller),correlation,budget);
        requireRevision(exchange,page.snapshot());
        requireCursorRevision(fields,caller,page.snapshot());
        String next=page.next()==null?null:seal(JSON.toJson(new Cursor(route,Map.of(),size,
                List.of(page.next()),Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),page.snapshot())),
                "cursor",caller);
        revisionResponse(exchange,page.snapshot());
        return new SectionResponse(id,page.items(),next);
    }

    private static Set<String> adminCapabilityFields() {
        var fields = new HashSet<>(SELECTED_DESCRIBE);
        fields.add("resourcePreview");
        return fields;
    }

    private Object selectedCapability(String id,HttpExchange exchange,Map<String,String> fields,
            Principal principal,UUID correlation,ProviderReadBudget budget) {
        String revision=requiredSelectedRevision(fields);
        var result=registry.projectLightCapabilityCandidates(principal,id,Set.of(revision),correlation,budget,
                (view,metadata) -> {
                    requireRevision(exchange,view.snapshot());
                    revisionResponse(exchange,view.snapshot());
                    var provider=selected(view,id,Visibility.CURRENT);
                    var item=provider.capabilities().stream()
                            .filter(value -> revision.equals(value.offeringRevisionIri()))
                            .findFirst().orElseThrow(NoSuchElementException::new);
                    if (fields.containsKey("resourcePreview")) {
                        if (!"registration".equals(fields.get("resourcePreview"))) throw bad("MALFORMED_REQUEST");
                        return Map.of("offeringRevisionIri",revision,
                                "registryResources",metadata.registrationResources(item));
                    }
                    return metadata.capabilityComplete(item);
                });
        return detailItem(result);
    }

    private Object historyEvents(String id,String action,HttpExchange exchange,Map<String,String> fields,
            Caller caller,Principal principal,UUID correlation,ProviderReadBudget budget) {
        if (action.equals("describe")) {
            UUID event;
            try { event=UUID.fromString(fields.get("eventId")); }
            catch (RuntimeException invalid) { throw bad("MALFORMED_REQUEST"); }
            var detail=registry.lightHistoryDetail(principal,id,event,null,correlation,budget);
            requireRevision(exchange,detail.snapshot());
            revisionResponse(exchange,detail.snapshot());
            return detailItem(detail.item());
        }
        int size=pageSize(fields);
        String route=id+"/history-events-light";
        var filters=new TreeMap<String,String>();
        String capability=fields.get("capabilityIri");
        if (capability!=null && (capability.isBlank() || capability.length()>1024)) throw bad("MALFORMED_REQUEST");
        if (capability!=null) filters.put("capabilityIri",capability);
        if (publication(fields)!=null) filters.put("publicationId",fields.get("publicationId"));
        var after=after(fields,route,filters,size,caller);
        if (after.size()>1) throw bad("INVALID_CURSOR");
        var page=registry.lightHistoryPage(principal,id,null,publication(fields),capability,after.isEmpty()?null:after.getFirst(),
                size,cursorSnapshot(fields,caller),correlation,budget);
        requireRevision(exchange,page.snapshot());
        requireCursorRevision(fields,caller,page.snapshot());
        String next=page.next()==null?null:seal(JSON.toJson(new Cursor(route,filters,size,
                List.of(page.next()),Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),page.snapshot())),
                "cursor",caller);
        revisionResponse(exchange,page.snapshot());
        return new SectionResponse(id,page.items().stream().map(ProviderHttp::detailItem).toList(),next);
    }

    private static String requiredSelectedRevision(Map<String,String> fields) {
        if (visibility(fields)!=Visibility.CURRENT) throw new NoSuchElementException();
        String revision=fields.get("offeringRevisionIri");
        if (revision==null || revision.isBlank() || revision.length()>1024)
            throw bad("MALFORMED_REQUEST");
        return revision;
    }

    private Object selectedSection(String id,String section,String action,HttpExchange exchange,
            Map<String,String> fields,Caller caller,Principal principal,UUID correlation,ProviderReadBudget budget) {
        String revision=section.equals("instances-light") && !fields.containsKey("offeringRevisionIri")
                && visibility(fields)==Visibility.CURRENT?null:requiredSelectedRevision(fields);
        String language=fields.getOrDefault("language","en").toLowerCase(Locale.ROOT);
        if (language.length()>64) throw bad("MALFORMED_REQUEST");
        try { new Locale.Builder().setLanguageTag(language).build(); }
        catch (IllformedLocaleException invalid) { throw bad("MALFORMED_REQUEST"); }
        int size=action.equals("describe")?1:pageSize(fields);
        String route=id+"/"+section;
        var filters=new TreeMap<>(Map.of("visibility","CURRENT","language",language));
        if (revision!=null) filters.put("offeringRevisionIri",revision);
        UUID publication=publication(fields);
        if (publication!=null) filters.put("publicationId",publication.toString());
        var after=action.equals("describe")?List.<String>of():after(fields,route,filters,size,caller);
        var snapshot=new java.util.concurrent.atomic.AtomicReference<UUID>();
        Object result=switch (section) {
            case "contracts-light" -> {
                if (action.equals("describe")) {
                    var detail=registry.lightSectionDetail(principal,id,revision,"CONTRACT",
                            fields.get("contractRevisionIri"),fields.get("bindingRevisionIri"),
                            fields.get("selectionKey"),language,correlation,budget);
                    snapshot.set(detail.snapshot());
                    yield detail.item();
                }
                if (after.size()>1) throw bad("INVALID_CURSOR");
                var page=registry.lightSectionPage(principal,id,revision,"CONTRACT",
                        after.isEmpty()?null:after.getFirst(),size,cursorSnapshot(fields,caller),language,
                        correlation,budget);
                snapshot.set(page.snapshot());
                String next=page.next()==null?null:seal(JSON.toJson(new Cursor(route,filters,size,
                        List.of(page.next()),Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),
                        page.snapshot())),"cursor",caller);
                yield new SectionResponse(id,page.items().stream().map(ProviderHttp::sectionItem).toList(),next);
            }
            case "semantic-mapping-light" -> {
                if (action.equals("describe")) {
                    var detail=registry.lightSectionDetail(principal,id,revision,"MAPPING",
                            fields.get("evidenceId"),null,fields.get("selectionKey"),language,
                            correlation,budget);
                    snapshot.set(detail.snapshot());
                    yield detailItem(detail.item());
                }
                if (after.size()>1) throw bad("INVALID_CURSOR");
                var page=registry.lightSectionPage(principal,id,revision,"MAPPING",
                        after.isEmpty()?null:after.getFirst(),size,cursorSnapshot(fields,caller),language,
                        correlation,budget);
                snapshot.set(page.snapshot());
                String next=page.next()==null?null:seal(JSON.toJson(new Cursor(route,filters,size,
                        List.of(page.next()),Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),
                        page.snapshot())),"cursor",caller);
                yield new SectionResponse(id,page.items().stream().map(ProviderHttp::sectionItem).toList(),next);
            }
            case "history-light" -> {
                if (action.equals("describe")) yield registry.projectSelectedHistory(principal,id,revision,
                        correlation,budget,(view,metadata) -> {
                            snapshot.set(view.snapshot());
                            var provider=selected(view,id,Visibility.CURRENT);
                            UUID event=UUID.fromString(fields.get("eventId"));
                            var item=provider.history().stream().filter(value -> value.eventId().equals(event))
                                    .findFirst().orElseThrow(NoSuchElementException::new);
                            return detailItem(metadata.history(item));
                        });
                if (after.size()>1) throw bad("INVALID_CURSOR");
                var page=registry.lightHistoryPage(principal,id,revision,after.isEmpty()?null:after.getFirst(),
                        size,cursorSnapshot(fields,caller),correlation,budget);
                snapshot.set(page.snapshot());
                String next=page.next()==null?null:seal(JSON.toJson(new Cursor(route,filters,size,
                        List.of(page.next()),Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),page.snapshot())),
                        "cursor",caller);
                yield new SectionResponse(id,page.items().stream().map(ProviderHttp::detailItem).toList(),next);
            }
            case "instances-light" -> {
                if (action.equals("describe")) {
                    String instanceId=fields.get("instanceId");
                    if (instanceId==null || instanceId.isBlank()) throw bad("MALFORMED_REQUEST");
                    yield registry.projectSelectedInstances(principal,id,revision,publication,Set.of(instanceId),
                            correlation,budget,(view,metadata) -> {
                                snapshot.set(view.snapshot());
                                var provider=selected(view,id,Visibility.CURRENT);
                                var item=provider.instances().stream().filter(value ->
                                        value.instanceId().equals(instanceId)
                                        && (revision==null || value.offeringRevisionIris().contains(revision))
                                        && (revision==null || publication==null || publication.equals(provider.anchors().get(revision)))
                                        && metadata.matchesPublication(provider,value,publication))
                                        .findFirst().orElseThrow(NoSuchElementException::new);
                                return detailItem(item);
                            });
                }
                if (!after.isEmpty() && after.size()!=2) throw bad("INVALID_CURSOR");
                Long epoch=null;
                if (!after.isEmpty()) try { epoch=Long.parseLong(after.get(1)); }
                catch (RuntimeException invalid) { throw bad("INVALID_CURSOR"); }
                var page=registry.lightInstancePage(principal,id,revision,publication,
                        after.isEmpty()?null:after.getFirst(),size,epoch,cursorSnapshot(fields,caller),
                        correlation,budget);
                snapshot.set(page.snapshot());
                String next=page.next()==null?null:seal(JSON.toJson(new Cursor(route,filters,size,
                        List.of(page.next(),Long.toString(page.epoch())),
                        Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),page.snapshot())),"cursor",caller);
                yield new InstancePage(id,page.items().stream().map(item ->
                        detailItem(new InstanceIdentity(item.instanceId(),item.leaseStatus(),
                                item.lastHeartbeatAt(),item.expiresAt(),item.offeringRevisionIris().isEmpty()))).toList(),
                        next,page.observedAt(),page.observedAt()!=null);
            }
            default -> throw new NoSuchElementException();
        };
        requireRevision(exchange,snapshot.get());
        requireCursorRevision(fields,caller,snapshot.get());
        revisionResponse(exchange,snapshot.get());
        return result;
    }

    private SearchResponse search(HttpExchange exchange,Map<String,String> fields,Caller caller,Principal principal,UUID correlation,
            ProviderReadBudget budget) {
        var visibility = visibility(fields);
        String literal = fields.getOrDefault("query","").strip();
        if (literal.codePointCount(0,literal.length()) > 128) throw bad("MALFORMED_REQUEST");
        String query = literal.toLowerCase(Locale.ROOT);
        Origin origin = optionalEnum(Origin.class,fields.get("origin"));
        var lease = optionalEnum(RuntimeRegistry.LeaseStatus.class,fields.get("leaseStatus"));
        var sectors = registry.installedSectors();
        String domain = fields.get("domain");
        if (domain != null && (sectors.size() < 2 || !(domain.equals("UNCLASSIFIED")
                || sectors.stream().anyMatch(value -> value.name().equals(domain))))) throw bad("INVALID_FILTER");
        int size = pageSize(fields);
        var filters = new TreeMap<String,String>(fields);
        filters.remove("cursor");
        filters.remove("pageSize");
        filters.put("query",query);
        filters.put("visibility",visibility.name());
        if (lease!=null) filters.put("epoch",Long.toString(registry.runtimeEpoch()));
        List<String> after = after(fields,"search",filters,size,caller);
        var inventory = registry.search(principal,new ProviderRegistry.SearchCriteria(query,visibility,origin,lease,
                domain,after.isEmpty() ? null : after.getFirst(),size),correlation,budget);
        requireRevision(exchange,inventory.snapshot());
        requireCursorRevision(fields,caller,inventory.snapshot());
        var rows = new ArrayList<>(inventory.providers().values());
        var page = page(rows,item -> List.of(item.summary().providerId()),after,size,"search",filters,caller,budget,
                inventory.more(),inventory.snapshot());
        revisionResponse(exchange,inventory.snapshot());
        String status = inventory.observed() && visibility == Visibility.CURRENT && !page.items().isEmpty()
                ? pin(page.items(),caller,budget) : null;
        requireLeaseEpoch(filters);
        return new SearchResponse(Map.of("installedSectors",sectors),
                page.items().stream().map(Provider::summary).toList(),page.next(),status);
    }

    private void requireLeaseEpoch(Map<String,String> filters) {
        if (filters.containsKey("epoch") && !filters.get("epoch").equals(Long.toString(registry.runtimeEpoch())))
            throw new IllegalStateException("PROVIDER_RUNTIME_CHANGED");
    }

    private LightSearchResponse searchLight(HttpExchange exchange,Map<String,String> fields,Caller caller,
            Principal principal,UUID correlation,ProviderReadBudget budget) {
        int size=pageSize(fields);
        String literal=fields.getOrDefault("query","").strip();
        if (literal.codePointCount(0,literal.length())>128) throw bad("MALFORMED_REQUEST");
        String query=literal.toLowerCase(Locale.ROOT);
        Origin origin=optionalEnum(Origin.class,fields.get("origin"));
        var lease=optionalEnum(RuntimeRegistry.LeaseStatus.class,fields.get("leaseStatus"));
        var visibility=visibility(fields);
        String domain=fields.get("domain");
        var sectors=registry.installedSectors();
        if (domain!=null && (sectors.size()<2 || !(domain.equals("UNCLASSIFIED")
                || sectors.stream().anyMatch(value -> value.name().equals(domain)))))
            throw bad("INVALID_FILTER");
        var filters=new TreeMap<String,String>();
        filters.put("query",query);
        if (origin!=null) filters.put("origin",origin.name());
        if (domain!=null) filters.put("domain",domain);
        if (lease!=null) filters.put("leaseStatus",lease.name());
        filters.put("visibility",visibility.name());
        if (lease!=null) filters.put("epoch",Long.toString(registry.runtimeEpoch()));
        var after=after(fields,"search-light",filters,size,caller);
        if (after.size()>1) throw bad("INVALID_CURSOR");
        var page=registry.lightProviderPage(principal,after.isEmpty()?null:after.getFirst(),size,literal,
                origin,domain,lease,visibility,
                cursorSnapshot(fields,caller),correlation,budget);
        requireRevision(exchange,page.snapshot());
        requireCursorRevision(fields,caller,page.snapshot());
        String next=page.next()==null?null:seal(JSON.toJson(new Cursor("search-light",filters,size,
                List.of(page.next()),Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),page.snapshot())),
                "cursor",caller);
        revisionResponse(exchange,page.snapshot());
        requireLeaseEpoch(filters);
        return new LightSearchResponse(Map.of("installedSectors",registry.installedSectors()),
                page.providerIds().stream().map(id -> new LightProvider(page.identities().get(id),visibility))
                        .toList(),next);
    }

    private ContractDetail contractDetail(HttpExchange exchange,String id,Map<String,String> fields,Principal principal,
            UUID correlation,ProviderReadBudget budget) {
        String revision = fields.get("contractRevisionIri");
        if (revision == null || revision.isBlank() || revision.length() > 1024) throw bad("MALFORMED_REQUEST");
        String binding = fields.get("bindingRevisionIri");
        if (binding != null && (binding.isBlank() || binding.length() > 1024)) throw bad("MALFORMED_REQUEST");
        var visibility = visibility(fields);
        if (visibility != Visibility.CURRENT) throw new NoSuchElementException();
        String language = fields.getOrDefault("language","en");
        if (language.length() > 64) throw bad("MALFORMED_REQUEST");
        try { new Locale.Builder().setLanguageTag(language).build(); }
        catch (IllformedLocaleException invalid) { throw bad("MALFORMED_REQUEST"); }
        var headRevision = new java.util.concurrent.atomic.AtomicReference<UUID>();
        var result = registry.projectCoreDetail(principal,id,false,language,correlation,budget,(view,metadata) -> {
            var provider = selected(view,id,visibility);
            requireRevision(exchange,view.snapshot());
            headRevision.set(view.snapshot());
            var selected = provider.contracts().stream().filter(item -> {
                budget.examine();
                return revision.equals(item.contractRevisionIri())
                        && (binding == null || Objects.equals(binding,item.bindingRevisionIri()));
            }).toList();
            if (selected.isEmpty()) throw new NoSuchElementException();
            var first = selected.getFirst();
            if (selected.stream().anyMatch(item -> !item.contractIri().equals(first.contractIri())
                    || item.origin() != first.origin() || !Objects.equals(item.sourceId(),first.sourceId())
                    || !Objects.equals(item.sourceRevision(),first.sourceRevision())))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            var published = provider.contracts().stream().filter(item -> {
                budget.examine();
                return first.origin() == item.origin()
                        && (first.origin() == ProviderRegistry.Origin.NATIVE
                        ? first.contractRevisionIri().equals(item.contractRevisionIri())
                        : Objects.equals(first.sourceId(),item.sourceId())
                            && Objects.equals(first.sourceRevision(),item.sourceRevision()))
                        && (binding == null || Objects.equals(binding,item.bindingRevisionIri()));
            }).toList();
            return metadata.contractDetail(published);
        });
        revisionResponse(exchange,headRevision.get());
        return result;
    }

    private Object section(String id,String section,HttpExchange exchange,Map<String,String> fields,Caller caller,Principal principal,
            UUID correlation,ProviderReadBudget budget) {
        var visibility = visibility(fields);
        int size = pageSize(fields);
        String language = fields.getOrDefault("language","en").toLowerCase(Locale.ROOT);
        if (language.length() > 64) throw bad("MALFORMED_REQUEST");
        try { new Locale.Builder().setLanguageTag(language).build(); }
        catch (IllformedLocaleException invalid) { throw bad("MALFORMED_REQUEST"); }
        String query=fields.getOrDefault("query","").strip().toLowerCase(Locale.ROOT);
        if (query.length()>128) throw bad("MALFORMED_REQUEST");
        var filters = section.equals("capabilities-light")
                ?Map.of("visibility",visibility.name(),"language",language,"query",query,"publicationId",fields.getOrDefault("publicationId",""))
                :Map.of("visibility",visibility.name(),"language",language);
        String route = id+"/"+section;
        List<String> after = after(fields,route,filters,size,caller);
        if (section.equals("capabilities-light")) {
            if (visibility != Visibility.CURRENT || !(after.isEmpty() || after.size()==2))
                throw bad("INVALID_CURSOR");
            var position=after.isEmpty()?null:new ProviderRegistry.LightCapabilityCursor(
                    after.get(0).isEmpty()?null:after.get(0),
                    after.get(1).isEmpty()?null:after.get(1));
            var light=registry.lightCapabilityPage(principal,id,position,size,query,publication(fields),
                    cursorSnapshot(fields,caller),correlation,budget);
            requireRevision(exchange,light.snapshot());
            requireCursorRevision(fields,caller,light.snapshot());
            String next=null;
            if (light.next()!=null) {
                var tuple=List.of(light.next().beforeEvent()==null?"":light.next().beforeEvent(),
                        light.next().afterRevision()==null?"":light.next().afterRevision());
                next=seal(JSON.toJson(new Cursor(route,filters,size,tuple,
                        Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),light.snapshot())),"cursor",caller);
            }
            revisionResponse(exchange,light.snapshot());
            return new SectionResponse(id,light.items().stream().map(ProviderHttp::detailItem).toList(),next);
        }
        var revision = new java.util.concurrent.atomic.AtomicReference<UUID>();
        java.util.function.BiFunction<ProviderRegistry.View,ProviderRegistry.DetailMetadata,Object> projection =
                (view,metadata) -> {
            var provider = selected(view,id,visibility);
            if (visibility == Visibility.WITHDRAWN && !section.equals("history")) throw new NoSuchElementException();
            requireRevision(exchange,view.snapshot());
            requireCursorRevision(fields,caller,view.snapshot());
            revision.set(view.snapshot());
            Page<?> page = switch (section) {
            case "capabilities" -> page(provider.capabilities(),item -> List.of(item.offeringIri(),item.offeringRevisionIri()),
                    after,size,route,filters,caller,budget,false,view.snapshot());
            case "contracts" -> page(provider.contracts(),item -> keys(item.contractIri(),item.contractRevisionIri(),
                            item.bindingRevisionIri(),item.origin(),item.sourceId(),item.sourceRevision()),
                    after,size,route,filters,caller,budget,false,view.snapshot());
            case "contracts-functional" -> page(contractSummaries(provider.contracts(),budget),
                    item -> keys(item.contractIri(),item.contractRevisionIri(),item.origin(),item.sourceId(),
                            item.sourceRevision()),after,size,route,filters,caller,budget,false,view.snapshot());
            case "semantic-mapping" -> page(provider.semanticMapping(),item -> keys(item.offeringRevisionIri(),
                            item.evidenceId(),item.category(),JSON.toJson(item.targetSelector()),item.targetIri(),item.edition()),
                    after,size,route,filters,caller,budget,false,view.snapshot());
            case "instances" -> page(provider.instances(),item -> List.of(item.instanceId()),
                    after,size,route,filters,caller,budget,false,view.snapshot());
            case "history" -> page(provider.history(),item -> keys(item.at(),item.eventId()),
                    after,size,route,filters,caller,budget,false,view.snapshot());
            default -> throw new NoSuchElementException();
            };
            if (section.equals("instances")) {
                var list = page.items().stream().map(value -> {
                    var lease = (RuntimeRegistry.ProviderLease)value;
                    var names = new TreeSet<String>();
                    for (var capability : provider.capabilities()) {
                        budget.examine();
                        if (!lease.offeringRevisionIris().contains(capability.offeringRevisionIri())) continue;
                        var described = metadata.capability(capability);
                        var label = described.canonicalLabel() != null ? described.canonicalLabel()
                                : described.offeringName() != null ? described.offeringName()
                                : described.technicalName();
                        if (label != null && !label.value().isBlank()) names.add(label.value());
                    }
                    return new Instance(lease.instanceId(),lease.assetRevisionIri(),new TreeSet<>(lease.offeringRevisionIris()),
                            new TreeSet<>(lease.bindingRevisionIris()),lease.leaseStatus(),List.copyOf(names),
                            lease.lastHeartbeatAt(),lease.expiresAt());
                }).toList();
                return new InstancesResponse(id,list,page.next(),view.observedAt(),view.observed() ? "OBSERVED" : "UNAVAILABLE");
            }
            List<?> visible = switch (section) {
                case "capabilities" -> page.items().stream()
                        .map(item -> metadata.capabilityComplete((ProviderRegistry.Capability)item)).toList();
                case "contracts" -> page.items().stream()
                        .map(item -> metadata.contract((ProviderRegistry.Contract)item)).toList();
                case "contracts-functional" -> page.items().stream()
                        .map(item -> metadata.functionalContract((ProviderRegistry.Contract)item)).toList();
                case "semantic-mapping" -> page.items().stream()
                        .map(item -> metadata.mapping((ProviderRegistry.Mapping)item)).toList();
                case "history" -> page.items().stream()
                        .map(item -> metadata.history((ProviderRegistry.History)item)).toList();
                default -> page.items();
            };
            return new SectionResponse(id,visible.stream().map(ProviderHttp::detailItem).toList(),page.next());
        };
        var result = section.equals("history")
                ? registry.projectHistory(principal,id,language,correlation,budget,projection)
                : section.equals("capabilities")
                    ? registry.projectLightCapabilities(principal,id,language,correlation,budget,projection)
                : section.equals("contracts") || section.equals("contracts-functional")
                    ? registry.projectLightContracts(principal,id,language,correlation,budget,projection)
                : section.equals("semantic-mapping") || section.equals("instances")
                    ? registry.projectDetail(principal,id,false,section.equals("instances"),
                            language,correlation,budget,projection)
                    : registry.projectCoreDetail(principal,id,section.equals("instances"),
                            language,correlation,budget,projection);
        revisionResponse(exchange,revision.get());
        return result;
    }

    private static List<Contract> contractSummaries(List<Contract> contracts,ProviderReadBudget budget) {
        var grouped = new LinkedHashMap<List<String>,Contract>();
        for (var item : contracts) {
            budget.examine();
            var key = item.origin() == ProviderRegistry.Origin.NATIVE
                    ? keys(item.contractIri(),item.contractRevisionIri(),item.origin())
                    : keys(item.origin(),item.sourceId(),item.sourceRevision());
            grouped.putIfAbsent(key,new Contract(item.contractIri(),item.contractRevisionIri(),
                    item.origin(),item.sourceId(),item.sourceRevision(),null));
        }
        return List.copyOf(grouped.values());
    }

    private static JsonObject sectionItem(ProviderRegistry.LightSectionItem row) {
        var object=detailItem(row.item());
        if (row.position()!=null) object.addProperty("selectionKey",row.position());
        return object;
    }

    private static JsonObject detailItem(Object value) {
        var object = JSON.toJsonTree(value).getAsJsonObject();
        for (String field : List.of("canonicalLabel","canonicalDescription","offeringName",
                "offeringDescription","technicalName","title","description","version","agentName",
                "agentDescription","conceptLabel","definition","conceptDescription","ontologyIri","name")) {
            if (!object.has(field)) continue;
            if (object.get(field).isJsonNull()) object.remove(field);
            else if (object.get(field).isJsonObject()) optionalText(object.getAsJsonObject(field));
        }
        if (object.has("revisions")) for (var revision : object.getAsJsonArray("revisions")) {
            var part = revision.getAsJsonObject();
            if (part.has("name")) {
                if (part.get("name").isJsonNull()) part.remove("name");
                else optionalText(part.getAsJsonObject("name"));
            }
        }
        return object;
    }

    private static void optionalText(JsonObject value) {
        for (String field : List.of("language","predicate","ontologyIri","edition","graphIri"))
            if (value.has(field) && value.get(field).isJsonNull()) value.remove(field);
    }

    private RefreshResponse refresh(Map<String,String> fields,Caller caller,Principal principal,UUID correlation,
            ProviderReadBudget budget) {
        String token = fields.get("leaseRefreshToken");
        if (token == null) throw bad("MALFORMED_REQUEST");
        UUID id;
        try { id = UUID.fromString(unseal(token,"refresh",caller)); }
        catch (RuntimeException invalid) {
            registry.requireRead(principal,correlation,budget);
            throw bad("INVALID_CURSOR");
        }
        Anchor saved;
        synchronized (pages) {
            saved = pages.get(id);
        }
        if (saved == null || System.nanoTime()-saved.touched() >= ANCHOR_IDLE) {
            registry.requireRead(principal,correlation,budget);
            throw bad("REFRESH_REQUIRED");
        }
        var savedPins = JSON.fromJson(new String(saved.payload(),StandardCharsets.UTF_8),PagePins.class);
        var revisions = new HashSet<String>();
        for (var effects : savedPins.effects().values()) {
            for (String revision : effects.keySet()) {
                budget.examine();
                revisions.add(revision);
            }
        }
        var refreshed = registry.search(principal,Optional.of(revisions),true,correlation,budget);
        if (!savedPins.equals(pagePins(new ArrayList<>(refreshed.providers().values()),budget)))
            throw bad("REFRESH_REQUIRED");
        synchronized (pages) {
            var current = pages.get(id);
            if (current == null || System.nanoTime()-current.touched() >= ANCHOR_IDLE) throw bad("REFRESH_REQUIRED");
            pages.put(id,new Anchor(saved.payload(),System.nanoTime()));
        }
        return new RefreshResponse(refreshed.observedAt(),refreshed.providers().values().stream()
                .map(item -> new Badge(item.summary().providerId(),item.summary().leaseStatus())).toList());
    }

    private String pin(List<Provider> items,Caller caller,ProviderReadBudget budget) {
        var payload = JSON.toJson(pagePins(items,budget)).getBytes(StandardCharsets.UTF_8);
        if (payload.length > ANCHOR_LIMIT - ANCHOR_OVERHEAD) return null;
        UUID id = UUID.randomUUID();
        synchronized (pages) {
            if (pages.size() == 256) pages.remove(pages.keySet().iterator().next());
            pages.put(id,new Anchor(payload,System.nanoTime()));
        }
        return seal(id.toString(),"refresh",caller);
    }

    private static PagePins pagePins(List<Provider> items,ProviderReadBudget budget) {
        var effects = new TreeMap<String,Map<String,UUID>>();
        var pins = new TreeMap<String,String>();
        for (var item : items) {
            budget.examine();
            String id = item.summary().providerId();
            effects.put(id,item.anchors());
            var values = new ArrayList<String>();
            for (var capability : item.capabilities()) { budget.examine(); values.add(JSON.toJson(capability)); }
            for (var contract : item.contracts()) { budget.examine(); values.add(JSON.toJson(contract)); }
            for (String pin : item.runtimePins()) { budget.examine(); values.add(pin); }
            values.sort(Comparator.naturalOrder());
            pins.put(id,JSON.toJson(values));
        }
        return new PagePins(effects,pins);
    }

    private static Provider selected(View view,String id,Visibility visibility) {
        var provider = view.providers().get(id);
        if (provider == null || provider.summary().publicationState() != visibility) throw new NoSuchElementException();
        return provider;
    }

    private <T> Page<T> page(List<T> items,Function<T,List<String>> keyFor,List<String> after,int size,
            String route,Map<String,String> filters,Caller caller,ProviderReadBudget budget) {
        return page(items,keyFor,after,size,route,filters,caller,budget,false,null);
    }

    private <T> Page<T> page(List<T> items,Function<T,List<String>> keyFor,List<String> after,int size,
            String route,Map<String,String> filters,Caller caller,ProviderReadBudget budget,
            boolean selectedLookahead,UUID snapshot) {
        Comparator<List<String>> order = route.endsWith("/history") ? (left,right) -> {
            int time = Instant.parse(right.getFirst()).compareTo(Instant.parse(left.getFirst()));
            return time != 0 ? time : left.get(1).compareTo(right.get(1));
        } : ProviderHttp::compare;
        var rows = new TreeMap<List<String>,T>(order);
        for (T item : items) {
            budget.examine();
            var position = keyFor.apply(item);
            if (after.isEmpty() || order.compare(position,after) > 0) rows.putIfAbsent(position,item);
        }
        var page = new ArrayList<T>();
        List<String> last = List.of();
        boolean more = selectedLookahead || rows.size() > size;
        for (var row : rows.entrySet()) {
            if (page.size() == size) break;
            budget.examine();
            last = row.getKey();
            page.add(row.getValue());
        }
        String cursor = more ? seal(JSON.toJson(new Cursor(route,filters,size,last,
                Instant.now().plus(CURSOR_LIFETIME).getEpochSecond(),snapshot)),"cursor",caller) : null;
        return new Page<>(List.copyOf(page),cursor);
    }

    private List<String> after(Map<String,String> fields,String route,Map<String,String> filters,int size,Caller caller) {
        if (!fields.containsKey("cursor")) return List.of();
        try {
            var cursor = JSON.fromJson(unseal(fields.get("cursor"),"cursor",caller),Cursor.class);
            if (!route.equals(cursor.route()) || !filters.equals(cursor.filters()) || size != cursor.size()
                    || cursor.expires() <= Instant.now().getEpochSecond()) throw bad("INVALID_CURSOR");
            return cursor.after();
        } catch (RuntimeException invalid) { throw bad("INVALID_CURSOR"); }
    }

    /** A cursor is scoped to the exact publication head that produced its page. */
    private void requireCursorRevision(Map<String,String> fields,Caller caller,UUID snapshot) {
        if (!fields.containsKey("cursor")) return;
        var cursor = JSON.fromJson(unseal(fields.get("cursor"),"cursor",caller),Cursor.class);
        if (cursor.snapshot() == null || !cursor.snapshot().equals(snapshot))
            throw new IllegalStateException("PROVIDER_REVISION_CHANGED");
    }

    private UUID cursorSnapshot(Map<String,String> fields,Caller caller) {
        if (!fields.containsKey("cursor")) return null;
        var cursor=JSON.fromJson(unseal(fields.get("cursor"),"cursor",caller),Cursor.class);
        if (cursor.snapshot()==null) throw bad("INVALID_CURSOR");
        return cursor.snapshot();
    }

    private static void requireRevision(HttpExchange exchange,UUID snapshot) {
        String expected = exchange.getRequestHeaders().getFirst("If-Match");
        if (expected != null && !expected.equals('"'+snapshot.toString()+'"'))
            throw new IllegalStateException("PROVIDER_REVISION_CHANGED");
    }

    private static void revisionResponse(HttpExchange exchange,UUID snapshot) {
        exchange.getResponseHeaders().set("ETag",'"'+snapshot.toString()+'"');
    }

    private String seal(String value,String purpose,Caller caller) {
        try {
            var iv = new byte[12];
            random.nextBytes(iv);
            var cipher = cipher(Cipher.ENCRYPT_MODE,iv,purpose,caller);
            var encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            var result = Arrays.copyOf(iv,iv.length+encrypted.length);
            System.arraycopy(encrypted,0,result,iv.length,encrypted.length);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(result);
        } catch (GeneralSecurityException unavailable) { throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE"); }
    }

    private String unseal(String value,String purpose,Caller caller) {
        try {
            var bytes = Base64.getUrlDecoder().decode(value);
            if (bytes.length < 29 || !value.equals(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)))
                throw bad("INVALID_CURSOR");
            var cipher = cipher(Cipher.DECRYPT_MODE,Arrays.copyOf(bytes,12),purpose,caller);
            return new String(cipher.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8);
        } catch (GeneralSecurityException invalid) { throw bad("INVALID_CURSOR"); }
    }

    private Cipher cipher(int operation,byte[] iv,String purpose,Caller caller) throws GeneralSecurityException {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(operation,key,new GCMParameterSpec(128,iv));
        cipher.updateAAD((purpose + JSON.toJson(caller)).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    static Map<String,String> body(HttpExchange exchange,Set<String> allowed,ProviderReadBudget budget) throws IOException {
        if (!"application/json".equalsIgnoreCase(RegistrationHttp.header(exchange,"Content-Type"))
                || exchange.getRequestHeaders().containsKey("Content-Encoding")) throw bad("UNSUPPORTED_MEDIA_TYPE");
        budget.checkpoint();
        var watchdog = Thread.startVirtualThread(() -> {
            try {
                Thread.sleep(Duration.ofNanos(Math.max(0,budget.deadline()-System.nanoTime())));
                exchange.close();
            } catch (InterruptedException complete) { Thread.currentThread().interrupt(); }
        });
        byte[] bytes;
        try { bytes = exchange.getRequestBody().readNBytes(REQUEST_LIMIT+1); }
        finally { watchdog.interrupt(); }
        budget.checkpoint();
        if (bytes.length > REQUEST_LIMIT) throw bad("BODY_TOO_LARGE");
        var fields = new TreeMap<String,String>();
        try (var json = new JsonReader(new StringReader(StandardCharsets.UTF_8.newDecoder()
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString()))) {
            json.setStrictness(Strictness.STRICT);
            json.beginObject();
            while (json.hasNext()) {
                String name = json.nextName();
                JsonToken expected = name.equals("pageSize") ? JsonToken.NUMBER : JsonToken.STRING;
                if (!allowed.contains(name) || fields.containsKey(name) || json.peek() != expected)
                    throw bad("MALFORMED_REQUEST");
                String value = json.nextString();
                if (!name.equals("query") && (value.isBlank() || !value.equals(value.strip())))
                    throw bad("MALFORMED_REQUEST");
                fields.put(name,value);
            }
            json.endObject();
            if (json.peek() != JsonToken.END_DOCUMENT) throw bad("MALFORMED_REQUEST");
        } catch (IOException | IllegalStateException invalid) { throw bad("MALFORMED_REQUEST"); }
        return fields;
    }

    private static void requireMethod(HttpExchange exchange,String expected) {
        if (expected.equals(exchange.getRequestMethod())) return;
        exchange.getResponseHeaders().set("Allow",expected);
        throw bad("METHOD_NOT_ALLOWED");
    }

    private static Visibility visibility(Map<String,String> fields) {
        return enumValue(Visibility.class,fields.getOrDefault("visibility","CURRENT"));
    }

    private static int pageSize(Map<String,String> fields) {
        String value = fields.getOrDefault("pageSize","16");
        if (!value.matches("[1-9][0-9]?")) throw bad("MALFORMED_REQUEST");
        int size = Integer.parseInt(value);
        if (size > 64) throw bad("MALFORMED_REQUEST");
        return size;
    }

    private static <T extends Enum<T>> T optionalEnum(Class<T> type,String value) {
        return value == null ? null : enumValue(type,value);
    }

    private static <T extends Enum<T>> T enumValue(Class<T> type,String value) {
        try { return Enum.valueOf(type,value); }
        catch (IllegalArgumentException invalid) { throw bad("MALFORMED_REQUEST"); }
    }

    private static List<String> keys(Object... fields) {
        return Arrays.stream(fields).map(value -> Objects.toString(value,"")).toList();
    }

    private static int compare(List<String> first,List<String> second) {
        for (int i = 0; i < first.size(); i++) {
            int diff = first.get(i).compareTo(second.get(i));
            if (diff != 0) return diff;
        }
        return 0;
    }

    static byte[] encodeResponse(Object response,ProviderReadBudget budget) {
        var output = new ByteArrayOutputStream();
        var bounded = new OutputStream() {
            @Override public void write(int value) { requireSpace(1); output.write(value); }
            @Override public void write(byte[] bytes,int from,int length) {
                requireSpace(length);
                output.write(bytes,from,length);
            }
            private void requireSpace(int size) {
                budget.checkpoint();
                if (size > RESPONSE_LIMIT-output.size()) throw bad("PROVIDER_READ_LIMIT");
            }
        };
        var writer = new OutputStreamWriter(bounded,StandardCharsets.UTF_8);
        JSON.toJson(response,writer);
        try { writer.flush(); }
        catch (IOException unavailable) { throw new UncheckedIOException(unavailable); }
        budget.checkpoint();
        return output.toByteArray();
    }

    private static IllegalArgumentException bad(String code) { return new IllegalArgumentException(code); }
}
