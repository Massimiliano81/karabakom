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
    private final Set<String> providerIds;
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
        providerIds = Set.copyOf(ids);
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
            DisplayText definition,DisplayText conceptDescription,String ontologyIri) {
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
    public record History(UUID eventId, UUID registrationId, String type, String at, List<Revision> revisions) {}

    /** Readiness and rows for transport. Anchors are internal, never serialized as DTOs. */
    public record Provider(Summary summary, List<Capability> capabilities, List<Contract> contracts,
            List<Mapping> semanticMapping, List<RuntimeRegistry.ProviderLease> instances, List<History> history,
            Map<String,UUID> anchors,Set<String> runtimePins) {}

    /** One authorized response view with a shared runtime observation. */
    public record View(Map<String,Provider> providers, Instant observedAt, boolean observed) {}

    /** Search predicates and keyset boundary established by the transport. */
    public record SearchCriteria(String query,Visibility visibility,Origin origin,
            RuntimeRegistry.LeaseStatus lease,String domain,String after,int size) {}

    /** Verify live service entry when transport cannot proceed to a projection read. */
    public void requireRead(Principal caller,UUID correlation,ProviderReadBudget budget) {
        store.readPublishedRegistration(budget.deadline(),() -> {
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

    /** Search projection retains exact page refresh pins without building mapping, history or instance sections. */
    public View search(Principal caller, boolean observeRuntime, UUID correlation, ProviderReadBudget budget) {
        return search(caller,Optional.empty(),observeRuntime,correlation,budget);
    }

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

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection) {
        return project(caller,provider,exactRevisions,includeHistory,observeRuntime,search,criteria,
                correlation,budget,projection,"en");
    }

    private <T> T project(Principal caller, String provider, Optional<Set<String>> exactRevisions,
            boolean includeHistory, boolean observeRuntime, boolean search, SearchCriteria criteria,
            UUID correlation, ProviderReadBudget budget,BiFunction<View,DetailMetadata,T> projection,String language) {
        var read = new Read(caller,correlation,budget);
        var captured = store.readPublishedRegistration(budget.deadline(),
                () -> {
                    var view = read.capture(provider,exactRevisions,includeHistory,observeRuntime,search,criteria);
                    return new Projected<>(view.snapshot(),projection.apply(view.view(),
                            new DetailMetadata(read,view.snapshot(),language)));
                });
        T released = store.readPublishedRegistration(budget.deadline(),() -> {
            read.authorize(new Grant(Set.of(),Map.of()));
            if (search && read.unrestrictedAdministrator) {
                for (var grant : read.allowed) {
                    budget.examine();
                    for (String ignored : grant.resources()) budget.examine();
                }
                security.governAdministratorProjection(caller,Operation.READ,
                        read.allowed.stream().map(Grant::resources).toList(),correlation);
            } else for (var grant : read.allowed) read.authorize(grant);
            if (!captured.snapshot().equals(store.currentHead(budget.deadline())))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            if (!read.runtimeEligibility.isEmpty() && !read.runtimeEligibility.equals(
                    registry.providerPublicationEligibility(read.runtimeEligibility.keySet(),captured.snapshot(),budget)))
                throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
            budget.checkpoint();
            return captured.value();
        });
        // A concurrent writer may commit while the final read transaction is open.
        // Compare once more after it closes so its snapshot cannot mask that commit.
        if (!captured.snapshot().equals(store.currentHead(budget.deadline())))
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
            var intake = read.readIntake(item.registrationId());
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

        /** Enrich one selected Native contract revision, preserving its exact identity. */
        public Contract contract(Contract item) {
            var offerings = read.contractOffering.getOrDefault(item.contractRevisionIri(),Set.of());
            if (offerings.isEmpty()) return item;
            if (item.origin() != Origin.NATIVE) {
                SourceOperation selected = null;
                for (String offeringRevision : offerings) {
                    read.budget.examine();
                    var candidate = sourceOperation(offeringRevision);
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
            var intake = read.currentIntakes.get(item.offeringRevisionIri());
            if (intake == null || !read.authorizedTarget(snapshot,item.targetIri(),intake,
                    read.composition)) return item;
            String scope = item.edition().startsWith("urn:karabakom:enterprise:vocabulary:v-")
                    ? EnterpriseSemanticCatalog.namespaceGrant(
                            EnterpriseSemanticCatalog.namespace(item.targetIri()))
                    : "urn:karabakom:catalog:standard-read";
            if (!read.permits(new Grant(Set.of(scope),Map.of()))) return item;
            if (!store.providerGraphActive(snapshot,item.edition(),read.budget)) return item;
            var description = select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.DESCRIPTION);
            if (description == null) description = select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.COMMENT);
            return new Mapping(item.offeringRevisionIri(),item.evidenceId(),item.targetIri(),item.edition(),
                    item.category(),item.targetSelector(),
                    withOntology(select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.LABEL),item),
                    withOntology(select(snapshot,item.targetIri(),item.edition(),item.edition(),Role.DEFINITION),item),
                    withOntology(description,item),item.ontologyIri());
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
    private record Intake(RegistrationInbox.Envelope envelope, Set<String> resources, String source, Origin origin,
            List<Target> targets,Set<String> compiledSubjects,
            RegistrationInbox.TechnicalRegistration technical,Map<String,String> publishedOperations,
            Map<String,String> publishedOfferings,Map<String,String> publishedIdentifiers,
            JsonObject assessments) {}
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

    private final class Read {
        final Principal caller;
        final UUID correlation;
        final ProviderReadBudget budget;
        final Set<Grant> allowed = new LinkedHashSet<>();
        final Set<Grant> denied = new HashSet<>();
        final Map<UUID,Intake> receipts = new HashMap<>();
        final Map<FactKey,Map<String,Set<String>>> facts = new HashMap<>();
        final Map<FactKey,Map<String,String>> selectorCache = new HashMap<>();
        final Map<String,Intake> currentIntakes = new HashMap<>();
        final Map<String,UUID> currentEvents = new HashMap<>();
        final Map<String,Set<String>> contractOffering = new HashMap<>();
        final Map<String,List<String>> offeringBindings = new HashMap<>();
        final Map<String,List<Mapping>> offeringMappings = new HashMap<>();
        final Map<UUID,UUID> historySnapshots = new HashMap<>();
        final Map<UUID,Map<String,Offering>> historyOfferings = new HashMap<>();
        final Map<UUID,Boolean> supersessions = new HashMap<>();
        final Map<RegistryJournal.Decision,Optional<List<Revision>>> historyScopes = new HashMap<>();
        Map<String,Boolean> runtimeEligibility = Map.of();
        String composition;
        boolean unrestrictedAdministrator;
        boolean searchProjection;

        Read(Principal caller,UUID correlation,ProviderReadBudget budget) {
            this.caller = caller;
            this.correlation = correlation;
            this.budget = budget;
        }

        Captured capture(String provider,Optional<Set<String>> exactRevisions,boolean includeHistory,
                boolean observeRuntime,boolean search,SearchCriteria criteria) {
            budget.examine();
            var jurisdiction = security.registryReadResources(caller,correlation);
            unrestrictedAdministrator = jurisdiction.isEmpty();
            searchProjection = search;
            UUID snapshot = store.currentHead(budget.deadline());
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
            var indexed = store.journalOfferingEffects(exactRevisions,budget);
            var effectsToOrder = new HashSet<UUID>();
            for (var events : indexed.values()) {
                if (events.size() > 1) for (var event : events) {
                    budget.examine();
                    effectsToOrder.add(event.snapshot());
                }
            }
            var order = store.orderJournalEffects(snapshot,effectsToOrder,budget);
            for (var entry : indexed.entrySet()) {
                budget.examine();
                String revision = entry.getKey();
                String owner = SemanticRegistry.ownerOf(owners,revision,budget);
                if (owner == null || !providerIds.contains(owner) || provider != null && !provider.equals(owner)) continue;
                var events = entry.getValue().size() == 1 ? entry.getValue() : entry.getValue().stream()
                        .sorted(Comparator.comparingInt((RegistryJournal.Decision event) -> order.get(event.snapshot())).reversed())
                        .toList();
                var group = groups.computeIfAbsent(owner,Group::new);
                Offering introduction = null;
                boolean introduced = false;
                boolean allRemoved = false;
                boolean currentPublication = !events.getLast().state().equals("WITHDRAWN")
                        && !superseded(events.getLast().registration());
                for (var effect : events) {
                    budget.examine();
                    if (search && currentPublication && effect != events.getLast()) continue;
                    var intake = readIntake(effect.registration());
                    boolean withdrawal = effect.state().equals("WITHDRAWN")
                            || effect.state().equals("SUPERSEDED");
                    if (!owner.equals(intake.envelope().provider()) || !permits(new Grant(intake.resources(),Map.of()))) {
                        if (!withdrawal) { introduction = null; introduced = false; }
                        allRemoved = false;
                        continue;
                    }
                    if (search && currentPublication) {
                        introduced = publicationProof(effect.snapshot(),revision,intake,composition);
                        continue;
                    }
                    var historical = offering(withdrawal ? effect.base() : effect.snapshot(),revision,intake,composition,search);
                    if (!withdrawal) { introduction = historical; introduced = historical != null; }
                    allRemoved = withdrawal && historical != null && introduction != null;
                    if (historical != null && (!withdrawal || introduction != null)) {
                        if (withdrawal) group.removedUpdated = later(group.removedUpdated,Instant.parse(effect.time()));
                        if (includeHistory) {
                            var effectFacts = facts(withdrawal ? effect.base() : effect.snapshot(),revision);
                            var scope = historyScope(effect,intake,withdrawal ? effect.base() : effect.snapshot());
                            group.addHistory(effect,scope,effectFacts.containsKey(ROOT+"core/supersedesVersion"));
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
                    var current = offering(snapshot,revision,readIntake(last.registration()),composition,search);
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
                        group.runtimePins.addAll(current.bindings());
                        group.currentUpdated = later(group.currentUpdated,Instant.parse(last.time()));
                    } else group.incompleteWithdrawal = true;
                } else if (!allRemoved || !facts(snapshot,revision).isEmpty()) group.incompleteWithdrawal = true;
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
                            || !row.providerId().toLowerCase(Locale.ROOT).contains(criteria.query())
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
                    instances.observedAt(),observed));
        }

        private boolean superseded(UUID registration) {
            return supersessions.computeIfAbsent(registration, id -> store.superseded(id,budget));
        }

        /** Minimal historical admission proof for a current search row. Detailed
         * associations are evaluated at the current snapshot for its summary. */
        private boolean publicationProof(UUID snapshot,String revision,Intake intake,String composition) {
            var values = facts(snapshot,revision);
            String offering = exact(values,ROOT+"core/isVersionOf");
            String role = exact(values,ROOT+"capability/providerDeclaration");
            String capability = exact(values,ROOT+"capability/realizesCapability");
            String contract = exact(values,ROOT+"capability/commitsToContractRevision");
            if (offering == null || role == null || capability == null || contract == null
                    || !values.getOrDefault(TYPE,Set.of()).contains(ROOT+"core/ResourceVersion")
                    || !facts(snapshot,offering).getOrDefault(TYPE,Set.of()).contains(ROOT+"capability/CapabilityOffering")
                    || !facts(snapshot,role).getOrDefault(TYPE,Set.of()).contains(ROOT+"asset/ProviderRole")) return false;
            String contractIri = exact(facts(snapshot,contract),ROOT+"core/isVersionOf");
            if (contractIri == null || !authorizedTarget(snapshot,capability,intake,composition)) return false;
            var required = new HashSet<>(List.of(revision,offering,role,contract,contractIri));
            String capabilityStable = exact(facts(snapshot,capability),ROOT+"core/isVersionOf");
            if (capabilityStable != null) required.add(capabilityStable);
            if (!permits(grant(required,intake))) return false;
            for (String asset : store.providerSubjects(snapshot,ROOT+"asset/hasProviderRole",role,budget)) {
                String stable = exact(facts(snapshot,asset),ROOT+"core/isVersionOf");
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
                JsonObject assessments = null;
                if (!permits(new Grant(Set.copyOf(resources),Map.of())))
                    return new Intake(envelope,Set.copyOf(resources),source,origin,List.of(),Set.of(),
                            technicalRegistration,Map.of(),Map.of(),Map.of(),null);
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
                    for (var item : identity.getAsJsonArray("scope")) {
                        budget.examine();
                        resources.add(item.getAsString());
                    }
                    if (!permits(new Grant(Set.copyOf(resources),Map.of())))
                        return new Intake(envelope,Set.copyOf(resources),source,origin,List.of(),Set.of(),
                                technicalRegistration,Map.of(),Map.of(),Map.of(),null);
                    for (var item : identity.getAsJsonArray("targets")) {
                        budget.examine();
                        var target = item.getAsJsonObject();
                        var selector = new ArrayList<String>();
                        for (var part : target.getAsJsonArray("selector")) {
                            budget.examine();
                            selector.add(part.getAsString());
                        }
                        targets.add(new Target(target.get("category").getAsString(),List.copyOf(selector),
                                target.get("canonical").getAsString(),target.get("edition").getAsString()));
                    }
                    var publication = evidence.getAsJsonObject("publication");
                    byte[] bytes = publication.get("triples").getAsString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    if (!publication.get("digest").getAsString().equals(sha256(bytes)))
                        throw new IllegalStateException("PROVIDER_READ_UNAVAILABLE");
                    // With no semantic targets, an unrestricted administrator's
                    // search needs no generated-subject provenance to decide a
                    // resource grant. The signed publication digest is still checked.
                    if (!searchProjection || !unrestrictedAdministrator || !targets.isEmpty())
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
                }
                return new Intake(envelope,Set.copyOf(resources),source,origin,List.copyOf(targets),
                        Set.copyOf(compiled),technicalRegistration,Map.copyOf(publishedOperations),
                        Map.copyOf(publishedOfferings),Map.copyOf(publishedIdentifiers),assessments);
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
                var scope = new TreeSet<>(store.journalEffectSubjects(event.id(),budget));
                var affected = new ArrayList<Revision>();
                for (String iri : store.journalEffectRevisions(event.id(),budget)) {
                    String stable = exact(facts(snapshot,iri),ROOT+"core/isVersionOf");
                    scope.add(iri);
                    if (stable != null) scope.add(stable);
                    affected.add(new Revision(stable,iri));
                }
                return permits(grant(scope,intake)) ? Optional.of(List.copyOf(affected)) : Optional.empty();
            });
        }

        Offering offering(UUID snapshot,String revision,Intake intake,String currentComposition,boolean search) {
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
            for (String binding : store.providerSubjects(snapshot,ROOT+"interface/exposesOfferingRevision",revision,budget)) {
                var bindingFacts = facts(snapshot,binding);
                String stable = exact(bindingFacts,ROOT+"core/isVersionOf");
                if (stable != null && contract.equals(exact(bindingFacts,ROOT+"interface/implementsContractRevision"))
                        && permits(grant(Set.of(binding,stable),intake))) bindings.add(binding);
            }
            var pins = new PinParts(offering,revision,capabilityStable == null ? capability : capabilityStable,
                    capabilityStable == null ? null : capability,assets.first(),contractIri,contract,intake.origin(),
                    intake.source() == null ? null : intake.envelope().source(),
                    intake.source() == null ? null : intake.envelope().revision(),List.copyOf(bindings));
            if (search && intake.targets().isEmpty())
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
                    var owners = associationOwners(snapshot,revision,bindings,witnesses,intake,target);
                    candidates = candidates.stream().filter(link -> owners.stream().anyMatch(owner ->
                            facts(snapshot,owner).getOrDefault(ROOT+"core/hasSemanticReference",Set.of())
                                    .contains(link.reference()))).collect(java.util.stream.Collectors.toSet());
                }
                if ((search && counts.get(target.canonical()) != 1) || candidates.size() != 1
                        || !authorizedTarget(snapshot,target.canonical(),intake,currentComposition)) continue;
                var link = candidates.iterator().next();
                if (link.vocabulary() != null && !link.vocabulary().equals(target.edition())) continue;
                if (!search) mappings.add(new Mapping(revision,link.reference(),target.canonical(),target.edition(),
                        target.category(),target.selector(),null,null,null,link.ontology()));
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
        private Set<String> associationOwners(UUID snapshot,String offering,Set<String> bindings,
                Set<String> witnesses,Intake intake,Target target) {
            if (target.category().equals("CAPABILITY")) return Set.of(offering);
            if (intake.origin() == Origin.NATIVE)
                return nativeAssociationOwners(snapshot,bindings,witnesses,intake,target.selector());
            String pointer = target.selector().stream()
                    .map(part -> part.replace("~","~0").replace("/","~1"))
                    .collect(java.util.stream.Collectors.joining("/","/",""));
            var owners = new HashSet<String>();
            for (String binding : bindings)
                for (String field : facts(snapshot,binding).getOrDefault(ROOT+"interface/hasCorrespondence",Set.of())) {
                    budget.examine();
                    if (!witnesses.contains(field)) continue;
                    var fieldFacts = facts(snapshot,field);
                    if (!pointer.equals(selector(snapshot,field,ROOT+"interface/selector"))) continue;
                    String slot = exact(fieldFacts,ROOT+"interface/contractSlot");
                    if (slot == null || !witnesses.contains(slot)
                            || !permits(grant(Set.of(slot),intake))) continue;
                    String direction = exact(facts(snapshot,slot),ROOT+"capability/direction");
                    if ((target.category().equals("OUTPUT") ? ROOT+"capability/OUTPUT"
                            : ROOT+"capability/INPUT").equals(direction)) owners.add(slot);
                }
            return Set.copyOf(owners);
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
                    },budget);
        }

        Map<String,Set<String>> facts(UUID snapshot,String subject) {
            budget.examine();
            return facts.computeIfAbsent(new FactKey(snapshot,subject),
                    key -> store.providerFacts(key.snapshot(),key.subject(),budget));
        }

        Grant grant(Set<String> resources,Intake intake) {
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
            return new Grant(Set.copyOf(resources),Map.copyOf(generated));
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
            security.govern(caller,Operation.READ,grant.resources(),grant.generated(),correlation);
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
