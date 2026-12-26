// SPDX-License-Identifier: Apache-2.0
package org.karabakom.discovery;

import java.time.Instant;
import org.karabakom.registry.EffectiveMappingReviews.SchemaDeclaration;
import org.karabakom.setup.DiscoveryPolicy;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.jena.query.*;
import org.apache.jena.rdf.model.*;
import org.karabakom.engine.explorer.SemanticMatchResult;
import org.karabakom.persistence.PublishedDescription;
import org.karabakom.runtime.RuntimeRegistry;
import org.karabakom.security.ResourceServer;

/** Operational discovery of exact enterprise capability identities. Each call inspects bounded
 * published membership projections, joins only explicitly granted revision identities, and
 * verifies availability through the running registry. A tuple can be established when contract,
 * usage and technical evidence satisfy the request. Invocation authorization remains provider-side.
 * All request state is local. The runtime snapshot must agree with the semantic observation. */
public final class DiscoveryService {
    /** Bound timed-out projection work independently of unrelated JVM tasks. */
    private static final ExecutorService PROJECTIONS = new ThreadPoolExecutor(4,4,0,
            TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(32),
            Thread.ofPlatform().daemon().name("karabakom-discovery-projection-",0).factory(),
            new ThreadPoolExecutor.AbortPolicy());
    private final SearchStatistics statistics = new SearchStatistics(java.time.Clock.systemUTC());
    private final PublishedDescription membership;
    private final ResourceServer security;
    private final RuntimeRegistry runtime;
    private final Map<String,String> owners;
    private final DiscoveryPolicy policy;
    private final org.karabakom.registry.EffectiveMappingReviews reviews;

    /** Attach an explicitly supplied review capability to the same store and startup policy as search. */
    public DiscoveryService(PublishedDescription membership,ResourceServer security,RuntimeRegistry runtime,Map<String,String> owners,
            DiscoveryPolicy policy,org.karabakom.registry.EffectiveMappingReviews reviews) {
        this.reviews=reviews;
        this.policy = Objects.requireNonNull(policy);
        if (!policy.enabled()) throw new IllegalStateException("DISCOVERY_DISABLED");
        this.membership = Objects.requireNonNull(membership);
        this.security = Objects.requireNonNull(security);
        this.runtime = Objects.requireNonNull(runtime);
        this.owners = Map.copyOf(owners);
        membership.prepareDiscoveryReasoning();
    }

    /** Version-one exact capability request. The capability is an enterprise identity. */
    public record Request(String composition, String capability, int maxResults,
                          List<ContractCompatibility.Field> inputs,List<ContractCompatibility.Field> outputs, Set<String> protocols, boolean includeUnavailable, String requiredOutputClass, UsageEligibility.Requirement usage,
                          String preferredProtocol, boolean includeUnbound,ContractCompatibility.MappingPin capabilityMapping,
                          boolean requireInputSchema, boolean requireOutputSchema) {
        /** Preserve the original mapping-aware request without additional schema requirements. */
        public Request(String composition,String capability,int maxResults,List<ContractCompatibility.Field> inputs,
                       List<ContractCompatibility.Field> outputs,Set<String> protocols,boolean includeUnavailable,
                       String requiredOutputClass,UsageEligibility.Requirement usage,String preferredProtocol,
                       boolean includeUnbound,ContractCompatibility.MappingPin capabilityMapping) {
            this(composition,capability,maxResults,inputs,outputs,protocols,includeUnavailable,requiredOutputClass,
                    usage,preferredProtocol,includeUnbound,capabilityMapping,false,false);
        }
        /** Original discovery requests use direct capability identity. */
        public Request(String composition,String capability,int maxResults,List<ContractCompatibility.Field> inputs,
                       List<ContractCompatibility.Field> outputs,Set<String> protocols,boolean includeUnavailable,
                       String requiredOutputClass,UsageEligibility.Requirement usage,String preferredProtocol,boolean includeUnbound) {
            this(composition,capability,maxResults,inputs,outputs,protocols,includeUnavailable,requiredOutputClass,usage,
                    preferredProtocol,includeUnbound,null);
        }
        /** Keep binding discovery as the default for protocol preference requests. */
        public Request(String composition,String capability,int maxResults,List<ContractCompatibility.Field> inputs,
                       List<ContractCompatibility.Field> outputs,Set<String> protocols,boolean includeUnavailable,
                       String requiredOutputClass,UsageEligibility.Requirement usage,String preferredProtocol) {
            this(composition,capability,maxResults,inputs,outputs,protocols,includeUnavailable,requiredOutputClass,usage,preferredProtocol,false);
        }
        /** Search with the original governance criteria and stable identity tie-breaks. */
        public Request(String composition,String capability,int maxResults,List<ContractCompatibility.Field> inputs,
                       List<ContractCompatibility.Field> outputs,Set<String> protocols,boolean includeUnavailable,
                       String requiredOutputClass,UsageEligibility.Requirement usage) {
            this(composition,capability,maxResults,inputs,outputs,protocols,includeUnavailable,requiredOutputClass,usage,null);
        }
        /** Preserve callers of the initial v1 request. */
        public Request(String composition,String capability,int maxResults,List<ContractCompatibility.Field> inputs,
                       List<ContractCompatibility.Field> outputs,Set<String> protocols,boolean includeUnavailable,String requiredOutputClass) {
            this(composition,capability,maxResults,inputs,outputs,protocols,includeUnavailable,requiredOutputClass,new UsageEligibility.Requirement(null,null));
        }
        /** Search by capability alone. */
        public Request(String composition,String capability,int maxResults) {
            this(composition,capability,maxResults,List.of(),List.of(),Set.of(),false,null);
        }
        public Request {
            if (requiredOutputClass!=null && (requiredOutputClass.length()>512 || !requiredOutputClass.matches("https?://[A-Za-z0-9._:/#%-]+")))
                throw new IllegalArgumentException("INVALID_REFERENCE");
            Objects.requireNonNull(usage);
            if (capabilityMapping!=null && capability==null) throw new IllegalArgumentException("INVALID_REFERENCE");
            if (includeUnbound && !includeUnavailable) throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
            protocols = Set.copyOf(protocols);
            var supported = Set.of("REST","MCP","A2A");
            if (!supported.containsAll(protocols) || preferredProtocol!=null && !supported.contains(preferredProtocol)) throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
            inputs = List.copyOf(inputs);
            outputs = List.copyOf(outputs);
            if (outputs.stream().anyMatch(field -> field.offeredClass()!=null)) throw new IllegalArgumentException("UNSUPPORTED_CRITERION");
            if (inputs.size()+outputs.size()>16) throw new IllegalArgumentException("DISCOVERY_LIMIT");
            if (composition == null || !composition.matches("[a-f0-9]{64}") || capability == null && outputs.isEmpty()
                    || capability != null && !absoluteCapability(capability))
                throw new IllegalArgumentException("INVALID_REFERENCE");
            if (maxResults < 1 || maxResults > 32) throw new IllegalArgumentException("DISCOVERY_LIMIT");
        }
    }

    private static boolean absoluteCapability(String value) {
        if (value.length() > 512 || value.chars().anyMatch(Character::isISOControl)) return false;
        try { return java.net.URI.create(value).isAbsolute(); }
        catch (IllegalArgumentException malformed) { return false; }
    }

    /** Exact active pins and the asserted realization used for the match. The instance list
     * and lease generation remain private to the runtime registry. */
    public record Candidate(String provider, String asset, String offering, String capability,
                            String contract, String binding, String evidence, String limitation,
                            TechnicalBinding technical, String availability, ClassEvidence ontology, List<ContractCompatibility.Finding> contractEvidence,
                            Compatibility semanticOutcome, ContractCompatibility.Assessment contractAssessment,
                            UsageEligibility.Decision governance, Compatibility bindingOutcome, Compatibility outcome) {
        /** Original response construction describes a conditional observation. */
        public Candidate(String provider,String asset,String offering,String capability,String contract,String binding,String evidence,
                         String limitation,TechnicalBinding technical,String availability,ClassEvidence ontology,List<ContractCompatibility.Finding> contractEvidence) {
            this(provider,asset,offering,capability,contract,binding,evidence,limitation,technical,availability,ontology,contractEvidence,
                    Compatibility.ESTABLISHED,null,null,Compatibility.INSUFFICIENT_EVIDENCE,Compatibility.CONDITIONAL);
        }
        public Candidate { contractEvidence = List.copyOf(contractEvidence); }
    }

    /** A property of two cited ontology classes; the reasoner supplies no complete proof tree. */
    public record ClassEvidence(String slot,String reference,String offered,String required,String relation,String origin) {}

    /** Results share a composition and snapshot. An observation can become stale immediately. */
    public record Response(String composition, UUID snapshot, String evaluatedAt,
                           List<Candidate> conditional, boolean truncated,List<Candidate> compatible,List<Candidate> rejected) {
        /** Retain the original conditional-only construction contract. */
        public Response(String composition,UUID snapshot,String evaluatedAt,List<Candidate> conditional,boolean truncated) {
            this(composition,snapshot,evaluatedAt,conditional,truncated,List.of(),List.of());
        }
        public Response { conditional = List.copyOf(conditional); compatible=List.copyOf(compatible); rejected=List.copyOf(rejected); }
    }

    /** Authorize before candidate selection. Each projection retains the exact grant and
     * a bounded set of trusted publication subjects. Rank all evaluated results before paging. */
    public Response search(ResourceServer.Principal caller, Request request, UUID correlation) {
        long started=System.nanoTime();
        var key=new java.util.concurrent.atomic.AtomicReference<SearchStatistics.Key>();
        var response=evaluate(caller,request,correlation,key);
        try {
            statistics.record(key.get(),System.nanoTime()-started);
        } catch (RuntimeException ignored) { /* Observations cannot change a completed search. */ }
        return response;
    }

    public Object statistics(ResourceServer.Principal caller,int hours,UUID correlation) {
        requireStatistics(caller);
        var report=statistics.report(hours);
        requireStatistics(caller);
        return report;
    }

    // Statistics cover this installation. A machine or a discovery grant alone cannot read them.
    public void requireStatistics(ResourceServer.Principal caller) {
        if (!security.effectiveHumanPermissions(caller).contains("statistics:read"))
            throw new SecurityException("RESOURCE_DENIED");
    }

    private Response evaluate(ResourceServer.Principal caller,Request request,UUID correlation,
            java.util.concurrent.atomic.AtomicReference<SearchStatistics.Key> key) {
        var consumer = security.discoveryGrant(caller,request.includeUnavailable(),correlation);
        if (request.inputs().size()+request.outputs().size()>policy.criteria() || request.maxResults()>policy.results())
            throw new IllegalArgumentException("DISCOVERY_LIMIT");
        long deadline = System.nanoTime() + policy.deadlineMillis()*1_000_000L;
        UUID snapshot;
        try (var head = membership.describe(Set.of(),1,deadline)) { snapshot = head.snapshot(); }
        var exact = consumer.resources();
        var plan = plan(caller,exact,request.capabilityMapping()==null ? request.capability() : null,snapshot,deadline);
        var projections = plan.projections();
        var registrations = plan.registrations();
        var resourceProjection = plan.resourceProjection();
        var evaluated = Instant.now();
        var comparisons = new ConcurrentHashMap<List<String>,SemanticMatchResult>();
        var eligibility = new ConcurrentHashMap<String,Boolean>();
        var scanned = ConcurrentHashMap.<List<String>>newKeySet();
        var scannedCount = new AtomicInteger();
        var all = new ArrayList<Candidate>();
        boolean truncated = false;
        var parts = new ArrayList<Response>();
        if (projections.size()==1) {
            parts.add(searchProjected(caller,request,correlation,consumer,projections.getFirst(),deadline,snapshot,
                    evaluated,comparisons,eligibility,scanned,scannedCount,registrations,key));
        } else {
            try {
                var tasks = new ArrayList<Callable<Response>>();
                for (int index=0;index<projections.size();index++) {
                    int projection = index;
                    var grants = projections.get(index);
                    tasks.add(() -> {
                        long started = System.nanoTime();
                        try {
                            return searchProjected(caller,request,correlation,consumer,grants,deadline,snapshot,
                                    evaluated,comparisons,eligibility,scanned,scannedCount,registrations,key);
                        } finally {
                            if (Boolean.getBoolean("karabakom.discovery.probe.summary"))
                                System.err.println("CP8_PROBE projection="+projection+" grants="+grants.size()
                                        +" elapsedMs="+(System.nanoTime()-started)/1e6);
                        }
                    });
                }
                for (var result : PROJECTIONS.invokeAll(tasks,remaining(deadline),TimeUnit.NANOSECONDS)) {
                    try { parts.add(result.get()); }
                    catch (CancellationException timedOut) { throw new IllegalStateException("DISCOVERY_TIMEOUT",timedOut); }
                    catch (ExecutionException failed) {
                        if (failed.getCause() instanceof RuntimeException runtime) throw runtime;
                        throw new IllegalStateException("DISCOVERY_UNAVAILABLE",failed.getCause());
                    }
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("DISCOVERY_TIMEOUT",interrupted);
            } catch (RejectedExecutionException saturated) {
                throw new IllegalArgumentException("RATE_LIMITED",saturated);
            }
        }
        for (int projection=0;projection<parts.size();projection++) {
            var part = parts.get(projection);
            truncated |= part.truncated();
            for (var candidate : java.util.stream.Stream.of(part.compatible(),part.conditional(),part.rejected())
                    .flatMap(Collection::stream).toList())
                if (projection == resourceProjection.getOrDefault(candidate.offering(),
                        exact.contains(candidate.offering()) ? 0 : -1)) all.add(candidate);
        }
        var matches = new ArrayList<>(all);
        matches.sort(ranking(request));
        int size = Math.min(request.maxResults(),matches.size());
        var page = matches.subList(0,size);
        remaining(deadline);
        try (var head = membership.describe(Set.of(),1,deadline)) {
            if (!snapshot.equals(head.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        }
        if (!consumer.equals(security.discoveryGrant(caller,request.includeUnavailable(),correlation)))
            throw new SecurityException("RESOURCE_DENIED");
        remaining(deadline);
        membership.requireAvailable();
        return new Response(request.composition(),snapshot,evaluated.toString(),
                page.stream().filter(c -> c.outcome()!=Compatibility.ESTABLISHED && c.outcome()!=Compatibility.INCOMPATIBLE).toList(),
                truncated || size<matches.size(),
                page.stream().filter(c -> c.outcome()==Compatibility.ESTABLISHED).toList(),
                page.stream().filter(c -> c.outcome()==Compatibility.INCOMPATIBLE).toList());
    }

    private record Plan(List<Set<String>> projections,Map<String,Integer> resourceProjection,
                        Map<String,UUID> registrations) {}

    private Plan plan(ResourceServer.Principal caller,Set<String> exact,String capability,UUID snapshot,long deadline) {
        long selectionStart = System.nanoTime();
        var groups = reviews == null ? List.<org.karabakom.registry.EffectiveMappingReviews.PublicationGroup>of()
                : reviews.candidatePublicationGroups(exact,
                capability,null,snapshot,deadline,caller.administrator());
        if (Boolean.getBoolean("karabakom.discovery.probe")
                || Boolean.getBoolean("karabakom.discovery.probe.summary"))
            System.err.println("CP8_PROBE selectionMs="+(System.nanoTime()-selectionStart)/1e6+" groups="+groups.size());
        var projections = new ArrayList<Set<String>>();
        var resourceProjection = new HashMap<String,Integer>();
        var registrations = new HashMap<String,UUID>();
        var current = new HashSet<String>(exact);
        for (var group : groups) {
            if (group.resources().size()+exact.size()>256) throw new IllegalStateException("DISCOVERY_LIMIT");
            var combined = new HashSet<String>(current);
            combined.addAll(group.resources());
            if (combined.size()>256) {
                projections.add(Set.copyOf(current));
                current = new HashSet<>(exact);
            }
            for (var offering : group.offerings())
                resourceProjection.putIfAbsent(offering,projections.size());
            group.registrations().forEach((offering,registration) -> registrations.putIfAbsent(offering,registration));
            current.addAll(group.resources());
        }
        projections.add(Set.copyOf(current));
        return new Plan(projections,resourceProjection,registrations);
    }

    /** The selectors are a read of published contracts, never an invocation or a second matcher. */
    public record Choices(String composition,UUID snapshot,int maxResults,
                          Map<String,String> inputs,Map<String,String> outputs) {}

    public Choices choices(ResourceServer.Principal caller,UUID correlation) {
        var consumer = security.discoveryGrant(caller,false,correlation);
        long deadline = System.nanoTime()+policy.deadlineMillis()*1_000_000L;
        UUID snapshot;
        String composition;
        try (var head = membership.describe(Set.of(),1,deadline)) {
            snapshot = head.snapshot();
            composition = head.composition();
        }
        var plan = plan(caller,consumer.resources(),null,snapshot,deadline);
        var inputs = new TreeMap<String,String>();
        var outputs = new TreeMap<String,String>();
        var eligibility = new HashMap<String,Boolean>();
        int count = 0;
        var query = QueryFactory.create(CANDIDATES.replace("# binding pattern",BINDING_PATTERN));
        for (int i=0;i<plan.projections().size();i++) {
            var grants = plan.projections().get(i);
            try (var description = membership.describe(grants,8192,deadline);
                 var execution = QueryExecution.model(description.model()).query(query)
                         .timeout(remaining(deadline),TimeUnit.NANOSECONDS).build()) {
                if (!snapshot.equals(description.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
                var rows = execution.execSelect();
                var selected = new ArrayList<QuerySolution>();
                var offerings = new HashSet<String>();
                while (rows.hasNext()) {
                    remaining(deadline);
                    var row = rows.next();
                    String offering = row.getResource("offering").getURI();
                    if (i!=plan.resourceProjection().getOrDefault(offering,consumer.resources().contains(offering)?0:-1)
                            || !authorizedCandidateRow(row,grants)) continue;
                    if (++count>policy.candidates()) throw new IllegalStateException("DISCOVERY_LIMIT");
                    selected.add(row);
                    offerings.add(offering);
                }
                if (reviews!=null && !offerings.isEmpty())
                    eligibility.putAll(reviews.publicationEligibilityBatch(offerings,plan.registrations(),snapshot,deadline));
                for (var row : selected) {
                    var item = visible(row,description,grants,consumer.allowUnavailable(),Set.of(),deadline,eligibility,null);
                    if (item!=null) ContractCompatibility.choices(description.model().getResource(item.contract()),
                            grants,inputs,outputs);
                }
            } catch (QueryCancelledException timeout) { throw new IllegalStateException("DISCOVERY_TIMEOUT"); }
        }
        try (var head = membership.describe(Set.of(),1,deadline)) {
            if (!snapshot.equals(head.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        }
        if (!consumer.equals(security.discoveryGrant(caller,false,correlation))) throw new SecurityException("RESOURCE_DENIED");
        remaining(deadline);
        membership.requireAvailable();
        return new Choices(composition,snapshot,Math.min(10,policy.results()),
                policy.criteria()>1 ? inputs : Map.of(),outputs);
    }

    private Response searchProjected(ResourceServer.Principal caller, Request request, UUID correlation,
            org.karabakom.setup.ProviderPolicy.ConsumerGrant consumer,Set<String> grants,long deadline,UUID snapshot,
            Instant evaluated,Map<List<String>,SemanticMatchResult> comparisons,Map<String,Boolean> eligibility,
            Set<List<String>> scanned,AtomicInteger scannedCount,Map<String,UUID> registrations,
            java.util.concurrent.atomic.AtomicReference<SearchStatistics.Key> statisticKey) {
        long projectionStart = System.nanoTime();
        try (var description = membership.describe(grants,8192,deadline)) {
            if (Boolean.getBoolean("karabakom.discovery.probe"))
                System.err.println("CP8_PROBE describeMs="+(System.nanoTime()-projectionStart)/1e6);
            if (!snapshot.equals(description.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
            if (!request.composition().equals(description.composition())) throw new IllegalStateException("COMPOSITION_MISMATCH");
            var matches = new ArrayList<Candidate>();
            var definitions=ModelFactory.createUnion(description.model(),description.references());
            var mappings=new MappingCompatibility(description.model(),definitions,grants,
                    caller.administrator() ? owners.keySet() : consumer.mappingReviewRevisions(),
                    request.usage().purpose(),consumer.organization(),
                    description.composition(),description.snapshot(),key -> {
                        if (System.nanoTime()>=deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                        return reviews==null ? Optional.empty() : reviews.approval(caller,key.get(0),key.get(1),
                                description.snapshot(),evaluated,correlation);
                    });
            var alternative=request.capabilityMapping()==null ? null : mappings.capability(request.capabilityMapping(),request.capability());

            String capabilityFilter=request.capability()==null ? "" : alternative==null
                    ? "VALUES ?meaning { ?requested }" : "VALUES ?meaning { ?requested ?reviewed }";
            var query=new ParameterizedSparqlString(CANDIDATES.replace("# binding pattern",
                    request.includeUnbound() ? "OPTIONAL { "+BINDING_PATTERN+" }" : BINDING_PATTERN)
                    .replace("# requested capability",capabilityFilter));
            if (request.capability()!=null) query.setIri("requested",request.capability());
            if (alternative!=null) query.setIri("reviewed",alternative.offered());
            try (var execution = QueryExecution.model(description.model()).query(query.asQuery())
                    .timeout(remaining(deadline),java.util.concurrent.TimeUnit.NANOSECONDS).build()) {
                var rows = execution.execSelect();
                var selectedRows = new ArrayList<QuerySolution>();
                while (rows.hasNext()) {
                    if (System.nanoTime() - deadline >= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                    var row = rows.next();
                    var tuple = List.of(row.getResource("asset").getURI(),row.getResource("role").getURI(),row.getResource("offering").getURI(),
                            row.getResource("contract").getURI(),row.getResource("meaning").getURI(),
                            row.contains("binding") ? row.getResource("binding").getURI() : "");
                    if (scanned.add(tuple) && scannedCount.incrementAndGet() > policy.candidates())
                        throw new IllegalStateException("DISCOVERY_LIMIT");
                    selectedRows.add(row);
                }
                boolean constrained = request.requireInputSchema() || request.requireOutputSchema();
                var declarations = new HashMap<String,Set<SchemaDeclaration>>();
                if (reviews != null && !selectedRows.isEmpty()) {
                    var offerings = new HashSet<String>();
                    for (var row : selectedRows)
                        if (authorizedCandidateRow(row,grants)) offerings.add(row.getResource("offering").getURI());
                    if (!offerings.isEmpty())
                        eligibility.putAll(constrained
                                ? reviews.publicationEligibilityBatch(offerings,registrations,snapshot,deadline,declarations)
                                : reviews.publicationEligibilityBatch(offerings,registrations,snapshot,deadline));
                }
                Map<RuntimeRegistry.PublicationPin,Boolean> publication = null;
                if (request.includeUnavailable() && !selectedRows.isEmpty()) {
                    var pins = new HashSet<String>();
                    var candidates = new HashSet<RuntimeRegistry.PublicationPin>();
                    for (var row : selectedRows) {
                        String asset = row.getResource("asset").getURI();
                        String offering = row.getResource("offering").getURI();
                        String binding = row.contains("binding") ? row.getResource("binding").getURI() : null;
                        String provider = ownerOf(asset);
                        if (provider!=null && provider.equals(ownerOf(offering))
                                && (binding==null || provider.equals(ownerOf(binding)))
                                && grants.contains(row.getResource("contract").getURI())
                                && grants.contains(row.getResource("role").getURI())) {
                            pins.add(asset);
                            pins.add(offering);
                            if (binding!=null) pins.add(binding);
                            candidates.add(new RuntimeRegistry.PublicationPin(provider,asset,offering,binding));
                        }
                    }
                    if (candidates.isEmpty()) publication = Map.of();
                    else {
                        var catalogView = runtime.catalogView(pins,snapshot,deadline);
                        publication = runtime.currentlyPublishedBatch(catalogView,snapshot,
                                description.composition(),candidates,deadline,registrations);
                    }
                }
                if (Boolean.getBoolean("karabakom.discovery.probe"))
                    System.err.println("CP8_PROBE preEvaluationMs="+(System.nanoTime()-projectionStart)/1e6
                            +" rows="+selectedRows.size());
                for (var row : selectedRows) {
                    long candidateStart = System.nanoTime();
                    var visible = visible(row, description, grants, request.includeUnavailable(), request.protocols(),
                            deadline,eligibility,publication);
                    long visibleDone = System.nanoTime();
                    if (visible == null) continue;
                    String asset = visible.asset(), offering = visible.offering(), contract = visible.contract();
                    String binding = visible.binding(), provider = visible.provider(), availability = visible.availability();
                    var technical = visible.technical();
                    if (constrained && (technical == null || declarations.getOrDefault(offering,Set.of()).stream()
                            .noneMatch(schema -> schema.matches(binding,technical.operationIdentifier(),
                                    request.requireInputSchema(),request.requireOutputSchema())))) continue;
                    var ontology = classEvidence(description.model(),contract,request.requiredOutputClass(),deadline,comparisons);
                    if (request.requiredOutputClass()!=null && ontology==null) continue;
                    String meaning=row.getResource("meaning").getURI();
                    var capabilityWitness=alternative!=null && alternative.offered().equals(meaning) ? alternative : null;
                    var assessment=ContractCompatibility.assess(description.model(),definitions,asset,contract,grants,request.inputs(),request.outputs(),technical,evaluated,
                            (available,required) -> establishedClass(compareClass(available,required,deadline,comparisons)),mappings);
                    long assessmentDone = System.nanoTime();
                    if (capabilityWitness!=null) {
                        var conditions=new ArrayList<>(assessment.conditions());
                        conditions.add(new ContractCompatibility.Condition(null,-1,Compatibility.ESTABLISHED,
                                "CAPABILITY_REVIEWED_DIRECTIONAL_EXACT",null,capabilityWitness));
                        assessment=new ContractCompatibility.Assessment(assessment.outcome(),conditions);
                    }
                    if (request.capability()==null && assessment.conditions().stream().noneMatch(c -> c.code().startsWith("OUTPUT_")
                            && (c.outcome()==Compatibility.ESTABLISHED || c.code().startsWith("OUTPUT_AGGREGATION_DURATION_")))) continue;
                    var policyTargets=new TreeSet<>(List.of(asset,offering,contract,meaning));
                    if (binding!=null) policyTargets.add(binding);
                    for (var condition : assessment.conditions()) {
                        if (condition.member()!=null) policyTargets.addAll(List.of(condition.slot(),
                                condition.member().container(),condition.member().correspondence()));
                        if (condition.mapping()!=null) {
                            var witness=condition.mapping();
                            policyTargets.addAll(List.of(witness.approval().mapping(),witness.approval().revision(),
                                    witness.approval().context(),witness.source().endpoint(),witness.target().endpoint(),
                                    witness.approval().policy()));
                        }
                        var pin=condition.data();
                        if (pin!=null) {
                            policyTargets.add(pin.schema());
                            policyTargets.add(pin.element());
                            if (pin.dataset()!=null) policyTargets.add(pin.dataset());
                        }
                    }
                    var governance=UsageEligibility.evaluate(description,grants,policyTargets,request.usage(),evaluated,consumer.organization(),consumer.category(),
                            reviews instanceof org.karabakom.registry.EffectiveAuthority authority
                                    ? id -> {
                                        // Shared contracts may participate in several offerings. An endorsement of
                                        // another provider's declaration cannot establish this source's authority.
                                        if (!provider.equals(owners.get(id))) return new org.karabakom.registry.EffectiveAuthority.Result(
                                                "AUTHORITY_UNESTABLISHED",null,null,null);
                                        return authority.authority(caller,description.snapshot(),id,request.usage().issuer(),correlation);
                                    } : null);
                    if (Boolean.getBoolean("karabakom.discovery.probe"))
                        System.err.println("CP8_PROBE candidate visibleMs="+(visibleDone-candidateStart)/1e6
                                +" assessmentMs="+(assessmentDone-visibleDone)/1e6
                                +" governanceMs="+(System.nanoTime()-assessmentDone)/1e6);
                    var bindingStatus=bindingOutcome(technical,assessment);
                    if (ontology!=null) {
                        var witness=new ContractCompatibility.Condition(ontology.slot(),-1,Compatibility.ESTABLISHED,"OUTPUT_CLASS_MATCH",null);
                        bindingStatus=bindingStatus.and(bindingOutcome(technical,new ContractCompatibility.Assessment(
                                Compatibility.ESTABLISHED,List.of(witness))));
                    }
                    var overall=assessment.outcome().and(governance.outcome()).and(bindingStatus);
                    if (description.model().getResource(contract).hasProperty(description.model().getProperty(
                            "https://karabakom.org/karabakom/ontology/capability/hasPrecondition"))) overall=overall.and(Compatibility.UNSUPPORTED);
                    // The original capability-only request is an inventory operation. Keep its
                    // conditional observation semantics until the caller supplies a contract criterion.
                    if (request.inputs().isEmpty() && request.outputs().isEmpty() && request.requiredOutputClass()==null
                            && request.usage().purpose()==null && request.usage().authority()==null && request.usage().policyRevision()==null) overall=Compatibility.CONDITIONAL;
                    if (statisticKey.get()==null) {
                        try {
                            statisticKey.compareAndSet(null,SearchStatistics.identify(request,meaning,
                                    description.model(),assessment,grants));
                        } catch (RuntimeException ignored) { /* Include unlabeled results only in totals. */ }
                    }
                    matches.add(new Candidate(provider,asset,offering,meaning,contract,binding,
                            capabilityWitness!=null ? "CAPABILITY_REVIEWED_DIRECTIONAL_EXACT" :
                            assessment.conditions().stream().anyMatch(c -> c.mapping()!=null) ? "REVIEWED_DIRECTIONAL_EXACT" :
                            request.capability()==null ? "ASSERTED_OUTPUT_DESIGNATION" : "ASSERTED_REALIZES_CAPABILITY",
                            overall==Compatibility.ESTABLISHED ? null : overall.name(),technical,availability,
                            ontology,ContractCompatibility.observations(assessment),Compatibility.ESTABLISHED,assessment,governance,bindingStatus,overall));
                }
            } catch (QueryCancelledException timeout) { throw new IllegalStateException("DISCOVERY_TIMEOUT"); }
            try (var latest = membership.describe(Set.of(),1,deadline)) {
                if (!description.snapshot().equals(latest.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
            }
            if (System.nanoTime() - deadline >= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            matches.sort(ranking(request));
            int size = matches.size();
            var page=matches.subList(0,size);
            var response = new Response(description.composition(),description.snapshot(),evaluated.toString(),
                    page.stream().filter(c -> c.outcome()!=Compatibility.ESTABLISHED && c.outcome()!=Compatibility.INCOMPATIBLE).toList(),
                    false,page.stream().filter(c -> c.outcome()==Compatibility.ESTABLISHED).toList(),
                    page.stream().filter(c -> c.outcome()==Compatibility.INCOMPATIBLE).toList());
            if (System.nanoTime() - deadline >= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
            membership.requireAvailable();
            return response;
        }
    }

    /** Recheck a live assignment before releasing a completed Studio lookup. */
    public void requireConcepts(ResourceServer.Principal caller) {
        if (!security.permitsConsumer(caller, "concepts:read")) throw new SecurityException("RESOURCE_DENIED");
    }

    /** Authorizes ontology lookup independently of enterprise resource grants. */
    public org.karabakom.engine.explorer.OntologyLookup.Result concepts(ResourceServer.Principal caller,
            org.karabakom.engine.explorer.OntologyLookup.Request request, UUID correlation) {
        security.consumerGrant(caller, "concepts:read", false, correlation);
        long deadline = System.nanoTime() + policy.deadlineMillis() * 1_000_000L;
        try {
            var result = membership.concepts(request, java.time.Duration.ofNanos(remaining(deadline)));
            remaining(deadline);
            membership.requireAvailable();
            return result;
        } catch (org.karabakom.engine.exception.ConceptExplorerException exhausted) {
            throw new IllegalStateException(exhausted.reason() == org.karabakom.engine.exception.ConceptExplorerException.Reason.DEADLINE
                    ? "DISCOVERY_TIMEOUT" : "DISCOVERY_LIMIT", exhausted);
        } catch (org.karabakom.engine.exception.SparqlQueryException failed) {
            throw new IllegalStateException(switch (failed.reason()) {
                case TIMEOUT -> "DISCOVERY_TIMEOUT";
                case LIMIT -> "DISCOVERY_LIMIT";
                default -> "DISCOVERY_UNAVAILABLE";
            }, failed);
        }
    }

    /** Current published resource kinds with an independent exact resource grant. */
    public enum Kind { OFFERING, CONTRACT, BINDING }

    /** One observed revision. Protocol is available only for an authorized binding operation. */
    public record ResourceDetail(String composition, UUID snapshot, Kind kind, String iri, String protocol, String contract, List<String> parameters) {}

    /** Looks up a single current revision through the same candidate and visibility rules as search.
     * Historical definitions and related enterprise identities never enter the response. */
    public ResourceDetail describe(ResourceServer.Principal caller, Kind kind, String iri, UUID correlation) {
        var consumer = security.consumerGrant(caller, "describe:read", false, correlation);
        long deadline = System.nanoTime() + policy.deadlineMillis() * 1_000_000L;
        UUID snapshot;
        try (var head = membership.describe(Set.of(),1,deadline)) { snapshot = head.snapshot(); }
        var registrations = new HashMap<String,UUID>();
        var grants = resourceClosure(consumer.resources(),iri,snapshot,deadline,registrations,caller.administrator());
        if (!grants.contains(iri)) throw new IllegalArgumentException("RESOURCE_NOT_AVAILABLE");
        try (var description = membership.describe(grants, 8192, deadline)) {
            if (!snapshot.equals(description.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
            var eligibility = new HashMap<String,Boolean>();
            String variable = kind.name().toLowerCase(Locale.ROOT);
            var query = new ParameterizedSparqlString(CANDIDATES.replace("# requested capability",
                    "VALUES ?" + variable + " { ?target }").replace("# binding pattern", kind == Kind.BINDING ? BINDING_PATTERN : "OPTIONAL { " + BINDING_PATTERN + " }"));
            query.setIri("target", iri);
            try (var execution = QueryExecution.model(description.model()).query(query.asQuery())
                    .timeout(remaining(deadline), java.util.concurrent.TimeUnit.NANOSECONDS).build()) {
                var rows = execution.execSelect();
                int scanned = 0;
                while (rows.hasNext()) {
                    if (++scanned > policy.candidates()) throw new IllegalStateException("DISCOVERY_LIMIT");
                    if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
                    var row = rows.next();
                    if (!authorizedCandidateRow(row,grants)) continue;
                    String offering = row.getResource("offering").getURI();
                    if (reviews != null && !eligibility.containsKey(offering))
                        eligibility.putAll(reviews.publicationEligibilityBatch(Set.of(offering),registrations,
                                snapshot,deadline));
                    var candidate = visible(row, description, grants, consumer.allowUnavailable(),
                            Set.of(), deadline,eligibility,null);
                    if (candidate == null) continue;
                    try (var head = membership.describe(Set.of(), 1, deadline)) {
                        if (!head.snapshot().equals(description.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
                    }
                    var detail = new ResourceDetail(description.composition(), description.snapshot(), kind, iri,
                            kind == Kind.BINDING && candidate.technical() != null ? candidate.technical().protocol() : null,
                            kind == Kind.CONTRACT ? null : candidate.contract(),
                            kind == Kind.CONTRACT ? currentParameters(description.model(), iri, grants) : List.of());
                    remaining(deadline);
                    membership.requireAvailable();
                    return detail;
                }
            } catch (QueryCancelledException timeout) { throw new IllegalStateException("DISCOVERY_TIMEOUT"); }
        }
        remaining(deadline);
        try (var head = membership.describe(Set.of(),1,deadline)) {
            if (!snapshot.equals(head.snapshot())) throw new IllegalStateException("STALE_SNAPSHOT");
        }
        throw new IllegalArgumentException("RESOURCE_NOT_AVAILABLE");
    }

    private static long remaining(long deadline) {
        long nanos = deadline - System.nanoTime();
        if (nanos <= 0) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        return nanos;
    }

    private static List<String> currentParameters(Model model, String contract, Set<String> grants) {
        String namespace = "https://karabakom.org/karabakom/ontology/capability/";
        var subjects = model.listObjectsOfProperty(model.getResource(contract), model.getProperty(namespace + "hasParameter"));
        try {
            return subjects.filterKeep(node -> node.isURIResource() && grants.contains(node.asResource().getURI())
                    && node.asResource().hasProperty(org.apache.jena.vocabulary.RDF.type,
                            model.getResource(namespace + "ContractParameter")))
                    .mapWith(node -> node.asResource().getURI()).toList().stream().distinct().sorted().toList();
        } finally { subjects.close(); }
    }

    private record Visible(String asset, String offering, String contract, String binding, String provider,
                           String availability, TechnicalBinding technical) {}

    private boolean authorizedCandidateRow(QuerySolution row,Set<String> grants) {
        String asset = row.getResource("asset").getURI();
        String offering = row.getResource("offering").getURI();
        String binding = row.contains("binding") ? row.getResource("binding").getURI() : null;
        String provider = ownerOf(asset);
        return provider != null && provider.equals(ownerOf(offering))
                && (binding == null || provider.equals(ownerOf(binding)))
                && grants.contains(row.getResource("contract").getURI())
                && grants.contains(row.getResource("role").getURI());
    }

    private static Comparator<Candidate> ranking(Request request) {
        return Comparator.comparingInt((Candidate c) -> c.outcome()==Compatibility.INCOMPATIBLE ? 2
                : c.outcome()==Compatibility.ESTABLISHED ? 0 : 1)
                .thenComparing(c -> request.preferredProtocol()!=null && (c.technical()==null
                        || !("https://karabakom.org/karabakom/ontology/interface/"+request.preferredProtocol())
                                .equals(c.technical().protocol())))
                .thenComparing(Candidate::offering)
                .thenComparing(Candidate::binding,Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(Candidate::asset);
    }

    private Visible visible(QuerySolution row, PublishedDescription.Description description, Set<String> grants,
                            boolean includeUnavailable, Set<String> protocols, long deadline,
                            Map<String,Boolean> eligibility,Map<RuntimeRegistry.PublicationPin,Boolean> publication) {
        String asset = row.getResource("asset").getURI();
        String offering = row.getResource("offering").getURI();
        String contract = row.getResource("contract").getURI();
        String binding = row.contains("binding") ? row.getResource("binding").getURI() : null;
        String provider = ownerOf(asset);
        if (!authorizedCandidateRow(row,grants)) return null;
        if (System.nanoTime() >= deadline) throw new IllegalStateException("DISCOVERY_TIMEOUT");
        if (reviews != null && !eligibility.computeIfAbsent(offering,
                key -> reviews.nativePublicationEligible(key,description.snapshot(),deadline))) return null;
        if (publication != null && !publication.getOrDefault(
                new RuntimeRegistry.PublicationPin(provider,asset,offering,binding),false)) return null;
        var technical = binding==null ? null : TechnicalBinding.inspect(description.model(),binding,grants);
        if (!protocols.isEmpty() && (technical == null || technical.protocol() == null
                || !protocols.contains(technical.protocol().substring(technical.protocol().lastIndexOf('/') + 1)))) return null;
        String availability = availability(provider,asset,offering,binding,description.snapshot(),includeUnavailable,deadline);
        if (binding==null || !availability.equals("ACTIVE")) {
            if (!includeUnavailable) return null;
            boolean published = publication == null
                    ? runtime.currentlyPublished(description.snapshot(),description.composition(),provider,asset,offering,binding,deadline)
                    : publication.getOrDefault(new RuntimeRegistry.PublicationPin(provider,asset,offering,binding),false);
            if (!published) return null;
        }
        return new Visible(asset, offering, contract, binding, provider, availability, technical);
    }

    private String ownerOf(String resource) {
        return org.karabakom.registry.SemanticRegistry.ownerOf(owners, resource);
    }

    private Set<String> resourceClosure(Set<String> exact,String resource,UUID snapshot,long deadline,
            Map<String,UUID> registrations, boolean includeNativeMembers) {
        if (reviews == null || exact.isEmpty()) return exact;
        var resources = new HashSet<>(exact);
        for (var group : reviews.candidatePublicationGroups(exact,null,resource,snapshot,deadline,includeNativeMembers)) {
            resources.addAll(group.resources());
            group.registrations().forEach((offering,registration) -> registrations.putIfAbsent(offering,registration));
        }
        if (resources.size() > 256) throw new IllegalStateException("DISCOVERY_LIMIT");
        return Set.copyOf(resources);
    }

    private String availability(String provider,String asset,String offering,String binding,UUID snapshot,boolean catalog,long deadline) {
        List<RuntimeRegistry.Availability> leases;
        try {
            leases = runtime.lookup(provider,asset,offering,binding,deadline);
        } catch (IllegalStateException failure) {
            if (catalog && "SERVICE_SHUTDOWN".equals(failure.getMessage())) return "UNKNOWN";
            throw failure;
        }
        if (leases.stream().anyMatch(lease -> !snapshot.equals(lease.snapshot())))
            throw new IllegalStateException("STALE_SNAPSHOT");
        return leases.isEmpty() ? "NO_ACTIVE_INSTANCE" : "ACTIVE";
    }

    private static Compatibility bindingOutcome(TechnicalBinding binding,ContractCompatibility.Assessment assessment) {
        if (binding==null) return Compatibility.INSUFFICIENT_EVIDENCE;
        Compatibility status=Compatibility.ESTABLISHED;
        for (var c : assessment.conditions()) {
            if (c.code().endsWith("_MEMBER_NOTATION_UNSUPPORTED") || c.code().endsWith("_GROUP_CORRESPONDENCE_UNESTABLISHED")
                    || c.code().endsWith("_EXPLICITLY_UNSUPPORTED")) status=status.and(c.outcome());
            if (c.slot()==null || c.outcome()!=Compatibility.ESTABLISHED) continue;
            if (binding.unsupportedSlots().contains(c.slot())) return Compatibility.INCOMPATIBLE;
            var fields=binding.fields().stream().filter(f -> f.slot().equals(c.slot()))
                    .filter(f -> c.member()==null || f.correspondence().equals(c.member().correspondence())).toList();
            if (fields.size()!=1) status=status.and(Compatibility.INSUFFICIENT_EVIDENCE);
            else {
                var field=fields.getFirst();
                if (field.grouped() && c.member()==null) status=status.and(Compatibility.UNSUPPORTED);
                String location=Objects.toString(field.location(),"");
                if (c.code().startsWith("INPUT_") && !Set.of("PATH","QUERY","ARGUMENT","MESSAGE_INPUT").contains(location.substring(location.lastIndexOf('/')+1))
                        || c.code().startsWith("OUTPUT_") && !Set.of("RESULT","MESSAGE_OUTPUT").contains(location.substring(location.lastIndexOf('/')+1)))
                    status=status.and(Compatibility.INSUFFICIENT_EVIDENCE);
                if (field.location()==null || field.selector()==null || field.notation()==null) status=status.and(Compatibility.INSUFFICIENT_EVIDENCE);
            }
        }
        if (binding.protocol()==null || binding.operationIdentifier()==null || binding.endpoint()==null
                || binding.protocol().endsWith("/REST") && (binding.method()==null || binding.routeTemplate()==null))
            status=status.and(Compatibility.INSUFFICIENT_EVIDENCE);
        return status;
    }

    private ClassEvidence classEvidence(Model model,String contract,String required,long deadline,Map<List<String>,SemanticMatchResult> cache) {
        if (required==null) return null;
        // Only authorized reference subjects are present in this detached graph.
        var query = new ParameterizedSparqlString("""
                PREFIX c: <https://karabakom.org/karabakom/ontology/capability/>
                PREFIX k: <https://karabakom.org/karabakom/ontology/core/>
                SELECT ?slot ?reference ?term WHERE {
                  ?contract c:hasParameter ?slot . ?slot c:direction c:OUTPUT ; c:minimumCardinality ?minimum ; k:hasSemanticReference ?reference .
                  FILTER (?minimum > 0)
                  ?reference a k:SemanticReference ; k:referencedTermKind k:CLASS ; k:referencedTermIRI ?term .
                } ORDER BY ?slot ?reference ?term
                """);
        query.setIri("contract",contract);
        try (var execution = QueryExecution.model(model).query(query.asQuery()).timeout(remaining(deadline),
                java.util.concurrent.TimeUnit.NANOSECONDS).build()) {
            var rows = execution.execSelect();
            while (rows.hasNext()) {
                var row = rows.next();
                if (!row.get("term").isLiteral()) continue;
                String offered = row.getLiteral("term").getLexicalForm();
                if (!offered.startsWith("http://") && !offered.startsWith("https://")) continue;
                var match = compareClass(offered,required,deadline,cache);
                if (!establishedClass(match)) continue;
                return new ClassEvidence(row.getResource("slot").getURI(),row.getResource("reference").getURI(),
                        offered,required,match.relationships().stream().map(Enum::name).sorted().findFirst().orElseThrow(),
                        match.evidence().stream().map(e -> e.kind().name()).distinct().sorted().collect(java.util.stream.Collectors.joining(",")));
            }
        } catch (QueryCancelledException timeout) { throw new IllegalStateException("DISCOVERY_TIMEOUT", timeout); }
        return null;
    }

    private SemanticMatchResult compareClass(String offered,String required,long deadline,Map<List<String>,SemanticMatchResult> cache) {
        var pair = List.of(offered,required);
        synchronized (cache) {
            if (!cache.containsKey(pair) && cache.size()>=2) throw new IllegalStateException("DISCOVERY_LIMIT");
            return cache.computeIfAbsent(pair,key -> membership.compareOutputClasses(offered,required,deadline));
        }
    }

    private static boolean establishedClass(SemanticMatchResult match) {
        return match.offeredAvailability()==SemanticMatchResult.Availability.EXPECTED_KIND
                && match.requiredAvailability()==SemanticMatchResult.Availability.EXPECTED_KIND
                && match.forward()==SemanticMatchResult.Assessment.ESTABLISHED;
    }

    private static final String BINDING_PATTERN = "?binding i:exposesOfferingRevision ?offering ; i:implementsContractRevision ?contract .";
    private static final String CANDIDATES = """
            PREFIX c: <https://karabakom.org/karabakom/ontology/capability/>
            PREFIX a: <https://karabakom.org/karabakom/ontology/asset/>
            PREFIX i: <https://karabakom.org/karabakom/ontology/interface/>
            SELECT DISTINCT ?meaning ?asset ?role ?offering ?contract ?binding WHERE {
                # requested capability
                ?asset a:hasProviderRole ?role . ?role a a:ProviderRole .
                ?contract a <https://karabakom.org/karabakom/ontology/core/ResourceVersion> .
                ?offering c:realizesCapability ?meaning ; c:providerDeclaration ?role ; c:commitsToContractRevision ?contract .
                FILTER NOT EXISTS { ?offering c:realizesCapability ?other FILTER (?other != ?meaning) }
                # binding pattern
            }
            """;
}
