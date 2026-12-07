// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import com.google.gson.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.karabakom.engine.explorer.OntologyLookup;
import org.karabakom.persistence.ImportStorage;
import org.karabakom.security.ResourceServer.Operation;
import org.karabakom.security.ResourceServer.Principal;
import static org.karabakom.integration.SemanticMappingManifest.*;

/** Validates private proposals against immutable normalized metadata and the store-owned ontology
 * lookup. Source access precedes lookup. No registry, reasoner, publication or review handle is held. */
public final class SemanticMappingService {
    private static final Gson JSON = new Gson();
    private final ImportWorkspace workspace;
    private final ImportStorage storage;
    private final Semaphore slots = new Semaphore(4);

    SemanticMappingService(ImportWorkspace workspace, ImportStorage storage) {
        this.workspace = workspace;
        this.storage = storage;
    }

    /** Origin verified by the application entry point. */
    public enum Origin { MANUAL, MANIFEST, EXPLICIT, DETERMINISTIC, CLARIFIED }

    /** Stable review diagnostic and participating entry identities. */
    public record Finding(String code, List<UUID> entries) {
        public Finding { entries = List.copyOf(entries); }
    }

    /** A structurally or semantically rejected submission. Diagnostics contain only fixed codes and
     * the submitted entry UUID when known. Raw parser messages and untrusted literals are excluded. */
    public static final class Rejected extends IllegalArgumentException {
        private final Finding diagnostic;
        private Rejected(String code, UUID entry) {
            super(code);
            diagnostic = new Finding(code,entry == null ? List.of() : List.of(entry));
        }
        /** Stable code and entry reference for localized review feedback. */
        public Finding diagnostic() { return diagnostic; }
    }

    /** Detached private artifact. Actor identity is obtained from the installation verifier. */
    public record Candidate(SemanticMappingManifest manifest, String fingerprint, Origin origin,
            String issuer, String client, String subject, List<Finding> findings, Generation generation,
            ClarificationLink clarification, OutputSupplement supplement) {
        /** Construct an immutable historical candidate without clarification provenance. */
        public Candidate(SemanticMappingManifest manifest,String fingerprint,Origin origin,String issuer,
                String client,String subject,List<Finding> findings,Generation generation) {
            this(manifest,fingerprint,origin,issuer,client,subject,findings,generation,null,null);
        }
        public Candidate(SemanticMappingManifest manifest,String fingerprint,Origin origin,String issuer,
                String client,String subject,List<Finding> findings,Generation generation,ClarificationLink clarification) {
            this(manifest,fingerprint,origin,issuer,client,subject,findings,generation,clarification,null);
        }
        public Candidate { findings = List.copyOf(findings); }
        /** Construct an existing declarative candidate without generation evidence. */
        public Candidate(SemanticMappingManifest manifest,String fingerprint,Origin origin,String issuer,
                String client,String subject,List<Finding> findings) {
            this(manifest,fingerprint,origin,issuer,client,subject,findings,null);
        }
    }

    /** Owner-provided contract for one incomplete imported selection. MCP uses a result schema;
     * A2A uses input/output schemas and declared message-field correspondences. The original draft is unchanged. */
    public record OutputSupplement(UUID id, UUID source, String draft, String content, String composition,
            String tool, String schemaJson) {
        /** Content fingerprint for the exact submitted supplement fields. */
        public String fingerprint() {
            return SemanticMappingManifest.digest(JSON.toJson(List.of(id,source,draft,content,composition,tool,schemaJson)));
        }
    }

    /** Application-issued references to the original question and the private response. */
    public record ClarificationLink(UUID question, UUID response) {}

    /** Resolve an immutable candidate under the caller's current read grant. */
    public Candidate read(Principal actor, UUID source, UUID manifest, int revision) {
        return visible(actor,JSON.fromJson(storage.readCandidate(workspace.owner(actor,Operation.IMPORT_READ,source),
                source,manifest,revision), Candidate.class));
    }

    private Candidate visible(Principal actor,Candidate candidate) {
        if (candidate.origin()==Origin.DETERMINISTIC || candidate.origin()==Origin.CLARIFIED) workspace.requireConceptRead(actor);
        return candidate;
    }

    /** Reconcile alternatives across immutable submissions. Each result identifies its original
     * manifest, revision and entry. No ordering establishes precedence. */
    public List<Candidate> alternatives(Principal actor, UUID source, String draft, Selector selector) {
        return storage.candidateHistory(workspace.owner(actor,Operation.IMPORT_READ,source),source,draft)
                .stream().map(payload -> JSON.fromJson(payload,Candidate.class))
                .filter(c -> c.manifest().entries().stream().anyMatch(e -> e.selector().equals(selector))).map(c -> visible(actor,c)).toList();
    }

    /** Identifies an immutable entry even when two manifests use the same local entry UUID. */
    public record Citation(UUID manifest, int revision, UUID entry) {}

    /** One affirmative owner choice identifying the exact reviewed manifest bytes and entry. */
    public record Selection(Citation citation, String fingerprint) {
        public Selection {
            Objects.requireNonNull(citation);
            if (fingerprint == null || !fingerprint.matches("[0-9a-f]{64}"))
                throw invalid("INVALID_FINGERPRINT");
        }
    }

    /** One validated entry with its original immutable citation for the private correspondence row. */
    public record SelectedEntry(Selection selection, Entry entry, Candidate candidate) {
        public SelectedEntry(Selection selection,Entry entry) { this(selection,entry,null); }
    }

    /** Resolve explicit choices for one draft and composition under the current owner. The
     * returned values are private converter inputs. The caller must fence the draft, composition
     * and authorization again when persisting an intent. */
    public List<SelectedEntry> resolveSelection(Principal actor, UUID source, String draft, String composition,
            List<Selection> selections) {
        var write = workspace.owner(actor, Operation.IMPORT_WRITE, source);
        write.get();
        workspace.requireConceptRead(actor);
        if (selections.isEmpty() || selections.size() > 32) throw invalid("MANIFEST_LIMIT");
        if (!draft.equals(workspace.state(actor, source).head())) throw invalid("STALE_REVISION");
        var revision = workspace.read(actor, source, draft);
        workspace.authorizeConfiguredSource(actor, revision.source());
        var inventory = revision.result().candidate().contractJson();
        if (inventory == null) throw invalid("UNSUPPORTED_INVENTORY");
        var contract = JsonParser.parseString(inventory);
        var selected = new ArrayList<SelectedEntry>();
        var primary = new HashSet<Selector>();
        var citations = new HashSet<Citation>();
        long end = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        for (Selection selection : List.copyOf(selections)) {
            Citation citation = selection.citation();
            if (!citations.add(citation)) throw invalid("DUPLICATE_SELECTION");
            Candidate candidate = read(actor, source, citation.manifest(), citation.revision());
            SemanticMappingManifest manifest = candidate.manifest();
            if (!Set.of(Origin.MANUAL, Origin.MANIFEST, Origin.EXPLICIT).contains(candidate.origin())
                    || candidate.generation() != null || candidate.clarification() != null)
                throw invalid("OWNER_ASSERTION_REQUIRED");
            if (!source.equals(manifest.source()) || !citation.manifest().equals(manifest.id())
                    || citation.revision() != manifest.revision() || !draft.equals(manifest.artifact())
                    || !revision.contentFingerprint().equals(manifest.content())
                    || !composition.equals(manifest.composition())
                    || !manifest.fingerprint().equals(selection.fingerprint()))
                throw invalid("SELECTION_MISMATCH");
            Entry entry = manifest.entries().stream().filter(e -> e.id().equals(citation.entry()))
                    .findFirst().orElseThrow(() -> invalid("SELECTION_MISMATCH"));
            var effective = candidate.supplement()==null?contract
                    :effectiveContract(revision,composition,candidate.supplement(),actor,candidate);
            MappingTarget.resolve(effective, entry.selector());
            if (entry.meaning() == Meaning.DENOTES && !primary.add(entry.selector()))
                throw invalid("DUPLICATE_PRIMARY");
            verifyConcept(actor, entry, composition, end);
            selected.add(new SelectedEntry(selection, entry, candidate.supplement()==null?null:candidate));
        }
        write.get();
        workspace.requireConceptRead(actor);
        return List.copyOf(selected);
    }

    /** A conflict group preserves every alternative within the same installed composition. */
    public record Conflict(String code, List<Citation> entries) {
        public Conflict { entries = List.copyOf(entries); }
    }

    /** Compare persisted proposals on a single target. TOPIC is additive. Compositions are distinct. */
    public List<Conflict> conflicts(Principal actor, UUID source, String draft, Selector selector) {
        record Group(String composition, Meaning meaning) {}
        record Term(String concept, String edition) {}
        var groups = new LinkedHashMap<Group,Map<Term,List<Citation>>>();
        for (Candidate candidate : alternatives(actor,source,draft,selector)) {
            var manifest = candidate.manifest();
            for (Entry entry : manifest.entries()) {
                if (!selector.equals(entry.selector())) continue;
                groups.computeIfAbsent(new Group(manifest.composition(),entry.meaning()), key -> new LinkedHashMap<>())
                        .computeIfAbsent(new Term(entry.concept(),entry.edition()), key -> new ArrayList<>())
                        .add(new Citation(manifest.id(),manifest.revision(),entry.id()));
            }
        }
        var result = new ArrayList<Conflict>();
        groups.forEach((group,terms) -> {
            for (var citations : terms.values())
                if (citations.size() > 1) result.add(new Conflict("DUPLICATE_PROPOSAL",citations));
            if (group.meaning() == Meaning.DENOTES && terms.size() > 1)
                result.add(new Conflict("ALTERNATIVE_MEANING",terms.values().stream().flatMap(List::stream).toList()));
        });
        return List.copyOf(result);
    }

    /** Submit a bounded JSON or YAML proposal for private validation and append. */
    public Candidate submit(Principal actor, UUID source, String media, String document) {
        return validate(actor,source,Origin.MANIFEST,() -> SemanticMappingManifest.parse(media,document));
    }

    /** Persist an owner's typed selection. Concept labels may be presented by installation lookup. */
    public Candidate manual(Principal actor, SemanticMappingManifest manifest) {
        return validate(actor,manifest.source(),Origin.MANUAL,() -> manifest);
    }

    /** Persist an explicit scalar output commitment for a schema-less acquired MCP tool with the
     * owner's semantic assertion. The supplement is bound to this manifest and actor. */
    public Candidate manual(Principal actor, SemanticMappingManifest manifest, OutputSupplement supplement) {
        Objects.requireNonNull(supplement);
        return validate(actor,manifest.source(),Origin.MANUAL,() -> manifest,null,null,null,supplement);
    }

    /** Confirm one exact, persisted deterministic suggestion as a new private owner assertion.
     * The selected entry is validated against the draft and installed edition under the
     * confirming principal. The assertion has its own identity and requires independent review. */
    public Candidate confirmSuggestion(Principal actor, UUID source, Citation selected,
            String fingerprint, UUID assertionId) {
        return validate(actor, source, Origin.MANUAL, () -> {
            Candidate candidate = read(actor, source, selected.manifest(), selected.revision());
            SemanticMappingManifest original = candidate.manifest();
            if (candidate.origin() != Origin.DETERMINISTIC || candidate.clarification() != null
                    || !original.fingerprint().equals(fingerprint) || original.id().equals(assertionId))
                throw invalid("INVALID_SUGGESTION");
            Entry choice = original.entries().stream().filter(entry -> entry.id().equals(selected.entry()))
                    .findFirst().orElseThrow(() -> invalid("INVALID_SUGGESTION"));
            return new SemanticMappingManifest("1", assertionId, 1, source, original.artifact(),
                    original.content(), original.composition(), List.of(choice));
        });
    }

    /** Verify selected concepts against retained source annotation digests before attributing origin. */
    public Candidate explicit(Principal actor, SemanticMappingManifest manifest) {
        return validate(actor,manifest.source(),Origin.EXPLICIT,() -> manifest);
    }

    /** A selected installed term. The host can obtain labels and definitions using its existing
     * authorized concept explorer. Both identifiers are verified by the common validation path. */
    public record Reference(String concept, String edition) {}

    /** Translate the complete explicit annotation inventory using exact digest witnesses supplied
     * by the source producer or operator. No namespace guessing or ontology enumeration occurs. */
    public Candidate fromAnnotations(Principal actor, UUID source, String artifact, UUID manifestId, int revision,
            String composition, List<Reference> references) {
        return validate(actor,source,Origin.EXPLICIT,() -> {
            if (references.size() > 32) throw invalid("MANIFEST_LIMIT");
            var witnesses = new HashMap<String,Reference>();
            for (Reference term : references) {
                if (term.concept().length() > 512 || term.edition().length() > 512) throw invalid("INVALID_IRI");
                var existing = witnesses.put(SemanticMappingManifest.digest(term.concept()),term);
                if (existing != null && !existing.equals(term)) throw invalid("AMBIGUOUS_EDITION");
            }
            var draft = JSON.fromJson(storage.readDraft(workspace.owner(actor,Operation.IMPORT_WRITE,source),
                    source,artifact),ImportWorkspace.Draft.class);
            if (draft.result().diagnostics().stream().anyMatch(d -> d.code().equals("INVALID_CANDIDATE_ANNOTATION")))
                throw invalid("INVALID_CANDIDATE_ANNOTATION");
            var inventory = draft.result().candidate().contractJson();
            if (inventory == null) throw invalid("UNSUPPORTED_INVENTORY");
            var entries = new ArrayList<Entry>();
            collect(JsonParser.parseString(inventory),List.of(),witnesses,entries);
            return new SemanticMappingManifest("1",manifestId,revision,source,artifact,draft.contentFingerprint(),composition,entries);
        });
    }

    private static void collect(JsonElement node, List<String> path, Map<String,Reference> witnesses, List<Entry> entries) {
        if (node.isJsonArray()) {
            int index = 0;
            for (var member : node.getAsJsonArray()) {
                var nested = new ArrayList<>(path);
                nested.add(Integer.toString(index++));
                collect(member,nested,witnesses,entries);
            }
            return;
        }
        if (!node.isJsonObject()) return;
        // Security requirement keys are user-defined scheme names, including "annotationDigests".
        if (path.size() == 4 && path.getFirst().equals("operations") && path.get(2).equals("security")) return;
        var object = node.getAsJsonObject();
        var annotations = object.get("annotationDigests");
        if (annotations != null && annotations.isJsonArray() && annotations.getAsJsonArray().asList().stream()
                .allMatch(value -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isString())) {
            if (path.size() < 2) throw invalid("UNSUPPORTED_ANNOTATION_TARGET");
            var selector = new Selector(MappingTarget.category(path),path);
            int index = 0;
            for (var digest : annotations.getAsJsonArray()) {
                Reference term = witnesses.get(digest.getAsString());
                if (term == null) throw invalid("ANNOTATION_REFERENCE_REQUIRED");
                if (entries.size() == 32) throw invalid("MANIFEST_LIMIT");
                var identity = JSON.toJson(List.of(selector,index++,term));
                entries.add(new Entry(UUID.nameUUIDFromBytes(identity.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                        selector,Meaning.DENOTES,term.concept(),term.edition()));
            }
        }
        object.entrySet().forEach(member -> {
            if (member.getValue().isJsonObject() || member.getValue().isJsonArray()) {
                var nested = new ArrayList<>(path);
                nested.add(member.getKey());
                collect(member.getValue(),nested,witnesses,entries);
            }
        });
    }

    /** Reproducible generation evidence stored with the private validation receipt. */
    public record Generation(String policy,List<DeterministicMatching.Decision> decisions) {
        public Generation { decisions=List.copyOf(decisions); }
    }

    private InstalledConceptIndex installed;
    private final Semaphore matcherSlot = new Semaphore(1);

    /** Generate reviewable private proposals for up to six literal selectors. The installation
     * admits one synchronous matching caller and has no pending queue. Replay uses a stable
     * manifest identity. Unmatched and unsupported selectors do not create empty artifacts. */
    public DeterministicMatching.Result match(Principal actor, UUID source, String artifact, List<Selector> selectors) {
        return match(actor,source,artifact,selectors,null,null);
    }

    /** Match owner-supplied A2A fields in the same private deterministic workflow. */
    public DeterministicMatching.Result match(Principal actor, UUID source, String artifact, List<Selector> selectors,
            OutputSupplement supplement) {
        return match(actor,source,artifact,selectors,null,supplement);
    }

    /** Collect optional bounded retrieval observations during an authorized evaluation. */
    DeterministicMatching.Result match(Principal actor, UUID source, String artifact, List<Selector> selectors,
            DeterministicMatching.Trace trace) {
        return match(actor,source,artifact,selectors,trace,null);
    }

    private DeterministicMatching.Result match(Principal actor, UUID source, String artifact, List<Selector> selectors,
            DeterministicMatching.Trace trace, OutputSupplement supplement) {
        var grant=workspace.owner(actor,Operation.IMPORT_WRITE,source);
        grant.get();
        if (selectors.isEmpty() || selectors.size()>6) throw invalid("MATCH_TARGET_LIMIT");
        var selected=List.copyOf(selectors);
        if (new HashSet<>(selected).size()!=selected.size()) throw invalid("DUPLICATE_TARGET");
        if (!matcherSlot.tryAcquire()) throw new IllegalStateException("MATCH_BUSY");
        try {
            var reader=workspace.owner(actor,Operation.IMPORT_READ,source);
            var draft=workspace.read(actor,source,artifact);
            workspace.requireConceptRead(actor);
            long end=System.nanoTime()+Duration.ofSeconds(30).toNanos();
            // Catalog grants can change independently of the vocabulary head. Build the
            // enterprise projection under this caller's current namespace grants.
            var namespaceGrants = new HashMap<String,Boolean>();
            installed=new InstalledConceptIndex(storage,end,iri -> namespaceGrants.computeIfAbsent(
                    catalogNamespace(iri), ns -> workspace.canReadCatalog(actor,ns)));
            var inventory=draft.result().candidate().contractJson();
            var contract=inventory==null?com.google.gson.JsonNull.INSTANCE
                    :effectiveContract(draft,installed.composition,supplement,actor,null);
            var entries=new ArrayList<Entry>();
            var decisions=new ArrayList<DeterministicMatching.Decision>();
            long[] retrievalNanos={0};
            for (var selector:selected) {
                InstalledConceptIndex.check(end);
                var path=selector.path();
                boolean duplicate=path.size()>=4 && path.getFirst().equals("operations") && path.get(2).equals("parameters")
                        && draft.result().diagnostics().stream().anyMatch(d -> d.code().equals("DUPLICATE_PARAMETER") && path.get(1).equals(d.pointer()));
                var decision=duplicate ? DeterministicMatching.unmatched(selector,"AMBIGUOUS_SELECTOR")
                        : DeterministicMatching.decide(installed,contract,selector,end,retrievalNanos,trace);
                if (!draft.result().diagnostics().isEmpty() && decision.outcome()==DeterministicMatching.Outcome.STRONG_EVIDENCE)
                    decision=new DeterministicMatching.Decision(selector,DeterministicMatching.Outcome.AMBIGUOUS,
                            "PARTIAL_INVENTORY",decision.proposals(),decision.rejected());
                decisions.add(decision);
                for (var proposal:decision.proposals()) {
                    String key=JSON.toJson(List.of(DeterministicMatching.POLICY,selector,proposal.concept(),proposal.edition()));
                    entries.add(new Entry(stableId(key),selector,Meaning.DENOTES,proposal.concept(),
                            proposal.edition(),proposal.vocabularySnapshot()));
                }
            }
            InstalledConceptIndex.check(end);
            Candidate candidate=null;
            if (!entries.isEmpty() && (supplement==null || entries.stream().anyMatch(e -> e.selector().target()==Target.OUTPUT))) {
                var generation=new Generation(DeterministicMatching.POLICY,decisions);
                var id=stableId(JSON.toJson(Arrays.asList(source,artifact,installed.composition,actor.issuer(),actor.client(),actor.subject(),generation)));
                candidate=validate(actor,source,Origin.DETERMINISTIC,() -> new SemanticMappingManifest("1",id,1,source,
                        artifact,draft.contentFingerprint(),installed.composition,entries),generation,null,null,supplement);
            }
            grant.get();
            int strong=0,ambiguous=0,unsupported=0,unmatched=0,contradictory=0,conflicting=0;
            for (var decision:decisions) {
                switch (decision.outcome()) {
                    case STRONG_EVIDENCE -> strong++;
                    case AMBIGUOUS -> ambiguous++;
                    case UNMATCHED -> {
                        if (decision.reason().startsWith("UNSUPPORTED")) unsupported++;
                        else unmatched++;
                    }
                }
                if (!decision.rejected().isEmpty()) contradictory++;
                if (conflicts(actor,source,artifact,decision.selector()).stream()
                        .anyMatch(c -> c.code().equals("ALTERNATIVE_MEANING"))) conflicting++;
            }
            var summary=new DeterministicMatching.Summary(selected.size()-unsupported,strong,ambiguous,unmatched,
                    unsupported,contradictory,conflicting);
            reader.get();
            workspace.requireConceptRead(actor);
            return new DeterministicMatching.Result(DeterministicMatching.POLICY,installed.composition,installed.count,
                    installed.annotated,installed.annotations,installed.constructionNanos,retrievalNanos[0],decisions,candidate,summary);
        } finally { matcherSlot.release(); }
    }

    private static UUID stableId(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private Candidate validate(Principal actor, UUID source, Origin origin,
            java.util.function.Supplier<SemanticMappingManifest> input) {
        return validate(actor,source,origin,input,null);
    }

    private Candidate validate(Principal actor, UUID source, Origin origin,
            java.util.function.Supplier<SemanticMappingManifest> input, Generation generation) {
        return validate(actor,source,origin,input,generation,null,null);
    }

    /** Package-private handoff lets a clarification response and its validated interpretation commit together. */
    Candidate validateClarified(Principal actor, SemanticMappingManifest manifest,
                                ClarificationLink link, java.util.function.Consumer<Candidate> commit) {
        return validate(actor,manifest.source(),Origin.CLARIFIED,() -> manifest,null,Objects.requireNonNull(link),Objects.requireNonNull(commit));
    }

    private Candidate validate(Principal actor, UUID source, Origin origin,
            java.util.function.Supplier<SemanticMappingManifest> input, Generation generation,
            ClarificationLink link, java.util.function.Consumer<Candidate> commit) {
        return validate(actor,source,origin,input,generation,link,commit,null);
    }

    private Candidate validate(Principal actor, UUID source, Origin origin,
            java.util.function.Supplier<SemanticMappingManifest> input, Generation generation,
            ClarificationLink link, java.util.function.Consumer<Candidate> commit, OutputSupplement supplement) {
        var grant = workspace.owner(actor, Operation.IMPORT_WRITE, source);
        grant.get();
        if (!slots.tryAcquire()) throw new Rejected("VALIDATOR_BUSY",null);
        UUID currentEntry = null;
        try {
            long end = System.nanoTime() + 2_000_000_000L;
            var manifest = input.get();
            if (manifest.canonical().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 65536) throw invalid("MANIFEST_LIMIT");
            if (!manifest.source().equals(source)) throw invalid("SOURCE_MISMATCH");
            var draft = JSON.fromJson(storage.readDraft(grant,source,manifest.artifact()),ImportWorkspace.Draft.class);
            if (!draft.contentFingerprint().equals(manifest.content())) throw invalid("CONTENT_MISMATCH");
            if (supplement!=null && !manifest.artifact().equals(workspace.state(actor,source).head()))
                throw invalid("STALE_REVISION");
            var metadata = draft.result().candidate();
            if (metadata.contractJson() == null) throw invalid("UNSUPPORTED_INVENTORY");
            var contract = effectiveContract(draft,manifest.composition(),supplement,actor,null);
            if (supplement!=null && manifest.entries().stream().noneMatch(entry -> entry.meaning()==Meaning.DENOTES
                    && entry.selector().target()==Target.OUTPUT
                    && entry.selector().path().size()==5
                    && entry.selector().path().get(1).equals(supplement.tool())
                    && entry.selector().path().get(2).equals("outputSchema")))
                throw invalid("INCOMPLETE_OUTPUT_SUPPLEMENT");
            var findings = new ArrayList<Finding>();
            var prior = new HashMap<Selector,List<Entry>>();
            for (var entry : manifest.entries()) {
                currentEntry = entry.id();
                var path = entry.selector().path();
                if (path.size() >= 4 && path.getFirst().equals("operations") && path.get(2).equals("parameters")
                        && draft.result().diagnostics().stream().anyMatch(d -> d.code().equals("DUPLICATE_PARAMETER")
                                && path.get(1).equals(d.pointer())))
                    throw invalid("AMBIGUOUS_SELECTOR");
                var node = MappingTarget.resolve(contract,entry.selector());
                if (origin == Origin.EXPLICIT && (entry.meaning() != Meaning.DENOTES || !node.isJsonObject()
                        || !node.getAsJsonObject().has("annotationDigests")
                        || !node.getAsJsonObject().getAsJsonArray("annotationDigests")
                            .contains(new JsonPrimitive(SemanticMappingManifest.digest(entry.concept())))))
                    throw invalid("ANNOTATION_MISMATCH");
                if (origin == Origin.EXPLICIT) {
                    var claimed = manifest.entries().stream().filter(e -> e.selector().equals(entry.selector()))
                            .map(e -> SemanticMappingManifest.digest(e.concept())).collect(java.util.stream.Collectors.toSet());
                    if (node.getAsJsonObject().getAsJsonArray("annotationDigests").asList().stream()
                            .anyMatch(d -> !claimed.contains(d.getAsString()))) throw invalid("ANNOTATION_ALTERNATIVES_MISSING");
                }
                if (!draft.result().diagnostics().isEmpty())
                    findings.add(new Finding("PARTIAL_INVENTORY", List.of(entry.id())));
                verifyConcept(actor, entry, manifest.composition(), end);
                var alternatives = prior.computeIfAbsent(entry.selector(), key -> new ArrayList<>());
                for (Entry other : alternatives) {
                    if (entry.meaning() != other.meaning()) continue;
                    boolean same = other.concept().equals(entry.concept()) && other.edition().equals(entry.edition());
                    if (same || entry.meaning() == Meaning.DENOTES)
                        findings.add(new Finding(same ? "DUPLICATE_PROPOSAL" : "ALTERNATIVE_MEANING",
                                List.of(other.id(),entry.id())));
                }
                alternatives.add(entry);
            }
            currentEntry = null;
            var candidate = new Candidate(manifest,manifest.fingerprint(),origin,actor.issuer(),actor.client(),
                    actor.subject(),findings,generation,link,supplement);
            String payload = JSON.toJson(candidate);
            remaining(end);
            if (commit==null) {
                if (supplement==null)
                    storage.appendCandidate(grant,source,manifest.artifact(),manifest.id(),manifest.revision(),payload);
                else storage.appendCurrentCandidate(grant,source,manifest.artifact(),manifest.id(),manifest.revision(),payload);
            }
            else commit.accept(candidate);
            return candidate;
        } catch (OpenApiInput.Fault failure) {
            throw new Rejected(failure.getMessage(),currentEntry);
        } finally { slots.release(); }
    }

    /** Deterministic private view. Only a genuinely absent output schema may be filled; the
     * acquired candidate and its diagnostic are never rewritten. */
    static JsonObject effectiveContract(ImportWorkspace.Draft draft,String composition,OutputSupplement supplement,
            Principal actor,Candidate candidate) {
        var acquired=JsonParser.parseString(draft.result().candidate().contractJson()).getAsJsonObject();
        if (supplement==null) return acquired;
        if (supplement.id()==null || supplement.source()==null || supplement.draft()==null
                || supplement.content()==null || supplement.composition()==null || supplement.tool()==null
                || supplement.schemaJson()==null || supplement.schemaJson().length()>4096
                || !supplement.source().equals(draft.source().id()) || !supplement.draft().equals(draft.revision())
                || !supplement.content().equals(draft.contentFingerprint())
                || !supplement.composition().equals(composition)
                || !Set.of(McpCatalogAdapter.FORMAT,A2aCardAdapter.FORMAT).contains(draft.source().format())
                || candidate!=null && (!supplement.equals(candidate.supplement()) || actor!=null
                    && (!actor.issuer().equals(candidate.issuer()) || !actor.client().equals(candidate.client())
                        || !actor.subject().equals(candidate.subject())))) throw invalid("INVALID_OUTPUT_SUPPLEMENT");
        var operations=acquired.getAsJsonObject("operations");
        var tool=operations==null?null:operations.getAsJsonObject(supplement.tool());
        if (draft.source().format().equals(A2aCardAdapter.FORMAT)) {
            if (tool==null || tool.has("inputSchema") || tool.has("outputSchema")
                    || draft.result().diagnostics().stream().noneMatch(d -> d.pointer().equals("operations."+supplement.tool())
                            && d.code().equals("MISSING_STRUCTURED_CONTRACT")))
                throw invalid("CONTRADICTORY_OUTPUT_SUPPLEMENT");
            try {
                var supplied=JSON.toJsonTree(new OpenApiInput().read("application/json",supplement.schemaJson())).getAsJsonObject();
                boolean singular=supplied.keySet().equals(Set.of("interfaceSelector","inputSchema","outputSchema",
                        "requestSelector","responseSelector"));
                boolean plural=supplied.keySet().equals(Set.of("interfaceSelector","inputSchema","outputSchema",
                        "requestSelectors","responseSelectors"));
                if (!singular && !plural) throw invalid("UNSUPPORTED_OUTPUT_SUPPLEMENT");
                String selector=supplied.get("interfaceSelector").getAsString();
                var interfaces=acquired.getAsJsonArray("supportedInterfaces");
                boolean supported=interfaces.asList().stream().anyMatch(i -> {
                    var binding=i.getAsJsonObject();
                    return selector.equals(binding.get("selector").getAsString())
                            && "JSONRPC".equals(binding.get("protocolBinding").getAsString())
                            && "1.0".equals(binding.get("protocolVersion").getAsString())
                            && binding.get("url").getAsString().startsWith("https://") && !binding.has("tenant");
                });
                if (!supported) throw invalid("UNSUPPORTED_OUTPUT_SUPPLEMENT");
                var input=OpenApiPublicationPacket.structuredFields(supplied.getAsJsonObject("inputSchema"));
                var output=OpenApiPublicationPacket.structuredFields(supplied.getAsJsonObject("outputSchema"));
                OpenApiPublicationPacket.messageSelectors(supplied,singular ? "requestSelector" : "unused",
                        "requestSelectors",input,"/params/message/parts/0/data/");
                OpenApiPublicationPacket.messageSelectors(supplied,singular ? "responseSelector" : "unused",
                        "responseSelectors",output,"/result/message/parts/0/data/");
                acquired=acquired.deepCopy();
                var completed=acquired.getAsJsonObject("operations").getAsJsonObject(supplement.tool());
                completed.add("inputSchema",supplied.get("inputSchema"));
                completed.add("outputSchema",supplied.get("outputSchema"));
                completed.addProperty("selectedInterface",selector);
                if (singular) {
                    completed.add("requestSelector",supplied.get("requestSelector"));
                    completed.add("responseSelector",supplied.get("responseSelector"));
                } else {
                    completed.add("requestSelectors",supplied.get("requestSelectors"));
                    completed.add("responseSelectors",supplied.get("responseSelectors"));
                }
                return acquired;
            } catch (RuntimeException invalid) { throw invalid("UNSUPPORTED_OUTPUT_SUPPLEMENT"); }
        }
        if (tool==null || tool.has("outputSchema") || !supplement.tool().equals(tool.get("name").getAsString())
                || draft.result().diagnostics().stream().noneMatch(d -> d.pointer().equals(supplement.tool())
                        && d.code().equals("MISSING_OUTPUT_SCHEMA"))) throw invalid("CONTRADICTORY_OUTPUT_SUPPLEMENT");
        JsonObject schema;
        try {
            schema=JSON.toJsonTree(new OpenApiInput().read("application/json",supplement.schemaJson())).getAsJsonObject();
            OpenApiPublicationPacket.singleRequiredString(schema);
        } catch (RuntimeException invalid) { throw invalid("UNSUPPORTED_OUTPUT_SUPPLEMENT"); }
        acquired=acquired.deepCopy();
        acquired.getAsJsonObject("operations").getAsJsonObject(supplement.tool()).add("outputSchema",schema);
        return acquired;
    }

    private static Duration remaining(long end) {
        long nanos = end - System.nanoTime();
        if (nanos < 1_000_000) throw invalid("VALIDATION_DEADLINE");
        return Duration.ofNanos(nanos);
    }

    private void verifyConcept(Principal actor, Entry entry, String composition, long end) {
        if (entry.vocabularySnapshot()!=null) {
            workspace.requireCatalogReadForConcept(actor,catalogNamespace(entry.concept()));
            var result=storage.enterpriseConcept(entry.concept(),entry.edition(),entry.vocabularySnapshot(),remaining(end));
            if (!result.composition().equals(composition)) throw invalid("COMPOSITION_MISMATCH");
            if (result.concepts().isEmpty()) throw invalid("CONCEPT_UNAVAILABLE");
            if (!compatible(entry,result.concepts().getFirst().types())) throw invalid("CONCEPT_CATEGORY");
            return;
        }
        var request = new OntologyLookup.Request(OntologyLookup.Mode.EXACT, entry.concept(),
                entry.edition(), null, null, 1, 0);
        var result = storage.concepts(request, remaining(end));
        if (!result.composition().equals(composition)) throw invalid("COMPOSITION_MISMATCH");
        if (result.concepts().isEmpty()) throw invalid("CONCEPT_UNAVAILABLE");
        if (!compatible(entry, result.concepts().getFirst().types())) throw invalid("CONCEPT_CATEGORY");
    }

    private static String catalogNamespace(String iri) {
        int split=Math.max(iri.lastIndexOf('/'),Math.max(iri.lastIndexOf('#'),iri.lastIndexOf(':')));
        if (split<0) throw invalid("INVALID_IRI");
        return iri.substring(0,split+1);
    }

    static boolean compatible(Entry entry, List<String> types) {
        boolean scalarField=entry.selector().target()==Target.OUTPUT && entry.selector().path().size()==5
                && entry.selector().path().get(2).equals("outputSchema")
                && entry.selector().path().get(3).equals("properties");
        if (entry.meaning() == Meaning.TOPIC || entry.selector().target() != Target.PROPERTY
                && entry.selector().target() != Target.PARAMETER && !scalarField)
            return types.stream().anyMatch(Set.of("OWL_CLASS","RDFS_CLASS","SKOS_CONCEPT")::contains)
                    || entry.selector().target() == Target.CAPABILITY && types.contains("CAPABILITY")
                    || entry.meaning() == Meaning.DENOTES && entry.selector().target() == Target.SCHEMA
                        && types.contains("DATATYPE");
        return types.stream().anyMatch(Set.of("OBJECT_PROPERTY","DATATYPE_PROPERTY","DATATYPE")::contains)
                || scalarField && types.stream().anyMatch(Set.of("OWL_CLASS","RDFS_CLASS","SKOS_CONCEPT")::contains);
    }
}
