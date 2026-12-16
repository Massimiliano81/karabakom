# D36 — Human-readable semantic metadata assessment

**Status:** independently reviewed baseline assessment, followed by approved D36.B implementation. The maintainer approved D36 as a permanent product and Studio design principle and approved D37, D38 and D39 for D36.B on 16 December 2026. Assessment baseline: clean `main` at `f9a70892d2ece87ad739fab5e121377a93f01b64`; implementation baseline: `42bd61d364407c7eb45056e5e35623901bcff71d`. The inventory and proposed matrix below describe the assessment checkout. The [D36.B contract](../provider-detail-descriptive-contract.md) and [implementation qualification](d36-b-implementation-qualification.md) record current behavior. R1.3.D visual acceptance remains pending; R1.3.E is outside this execution.

Karabakom is a semantic registry, not an RDF browser. Present human-readable functional meaning first and exact machine-readable evidence on demand. This rule applies to Registry, Approvals, Triage, Semantic Editor, Semantic Explorer, Semantic Quality, Discovery Lab and Administration → Ontologies. It never relaxes semantic precision, provenance, authorization or history. [Roadmap](../../ROADMAP.md) · [architecture](../adr/0032-consolidated-semantic-platform-architecture.md) · [Studio](../../frontend/README.md).

## Scope and method

This is a static trace of source documents, the Native builder and three adapters, the immutable normalized contract and evidence storage, semantic Engine, published Provider Registry, REST DTOs and Studio. A field in retained private evidence is **not** a public field. An illustrative source value below is attributed to its fixture and is not a claim that every installation has it. No registration, test installation, production backend, REST, persistence or Flutter code was changed. The accepted [R1.3.D qualification](r1-3-d-provider-detail-qualification.md) supplies the existing five-section behavior, not evidence of human-readable metadata exposure.

Evidence anchors: [Native builder](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/SemanticDescriptionBuilder.java), [OpenAPI adapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/OpenApiAdapter.java), [MCP adapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/McpCatalogAdapter.java), [A2A adapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/A2aCardAdapter.java), [normalized contract](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/NormalizedTechnicalContract.java), [source storage](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/ImportStorage.java), [published projection](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/ProviderRegistry.java), [REST entry](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/ProviderHttp.java), [Studio presentation](../../frontend/lib/app/provider_detail_screen.dart).

## Ontology inventory and authority

The installed Native metamodel has `rdfs:label` and `rdfs:comment` on terms, and ontology headers with `rdfs:label`, `dct:description`, `owl:versionInfo` and version IRIs; for example [Karabakom Data](../../ontology/edition-0.2/src/main/resources/ontologies/metamodel/karabakom-data.ttl). The Native SDK writer accepts language-tagged `rdfs:label` and an operation `rdfs:comment`; a revision may have `core:versionIdentifier`. These are explicit graph assertions, not a basis for inventing a label. [Core specification](../semantic-metamodel-core.md) defines the annotations and ontology header properties. The metamodel uses comments for some operation preconditions/effects and labels for parameters [capability specification](../semantic-metamodel-capability.md).

Installed standard ontologies carry their own annotations (for example [BFO](../../ontology/karabakom-ontology-bfo/src/main/resources/external/bfo/bfo.rdf)); their labels, licensing, headers and provenance remain source-specific. The Engine's [annotation vocabulary](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/explorer/AnnotationVocabulary.java) recognizes `skos:prefLabel`, `rdfs:label`, `dct:title`, `skos:altLabel`, `skos:hiddenLabel`, `skos:definition`, `dct:description`, `dct:abstract`, `rdfs:comment`, `rdfs:isDefinedBy`, `rdfs:seeAlso`, `owl:deprecated` and `dct:isReplacedBy`. [Concept Explorer](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/explorer/ConceptExplorer.java) retains RDF terms, language and graph membership, chooses a display label by language and predicate order, and reports a local-name fallback separately from the selected label. Its [fixture](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/graph/ExplorerTestGraph.java) exercises English, British English, Italian and French, SKOS labels/definition, Dublin Core description and a hidden graph. This is implemented Engine capability; it is not an authorized Provider Detail REST projection.

The [InstalledConceptIndex](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/matching/InstalledConceptIndex.java) additionally recognizes IOF natural-language definitions, synonyms, acronyms and abbreviations and Commons acronyms/abbreviations for deterministic matching. That matcher vocabulary is wider than the default Explorer presentation roles. A matching synonym or acronym is evidence for search, never automatically an authoritative preferred label. [OntologyLookup](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/explorer/OntologyLookup.java) projects role/value/language for the current exploration response but omits exact annotation predicate and graph provenance retained in `ConceptDescriptor`; D36.B would need to preserve those when claiming authority.

An enterprise-authored semantic catalog uses governed named graphs and editions rather than a second UI catalog. The [enterprise catalog contract](../enterprise-semantic-catalog.md) and [Engine fixture](../../libraries/karabakom-engine/src/test/resources/integration/insurance-providers.ttl) show enterprise-local labels. Future enterprise-imported ontologies under D34 are **future** work: an imported label must become eligible only after its approved installation, edition and visibility rules are implemented and qualified. D34's local administrator scope and ontology lifecycle are preserved; D36 does not create an import route or authorize Semantic Editor work. Ontology family identity, installed edition, source graph and document provenance must accompany any selected annotation. A family-level graph label must not be described as exact document provenance when that is unavailable; see [OntologyDescriptor](../../libraries/karabakom-engine/src/main/java/org/karabakom/engine/explorer/OntologyDescriptor.java).

## Four-origin acquisition and publication trace

**D38 supported MCP metadata result (16 December 2026).** The pinned MCP SDK
2.2.0 modern `server/discover` `DiscoverResult` defines `supportedVersions`,
`capabilities`, `instructions`, `ttlMs`, `cacheScope`, `resultType` and `_meta`;
it does not define a server name, title, description or server version. The
supported acquired tool listing does define tool `name`, optional `title`,
`description` and annotation `title`, already retained by the existing
normalizer. The normalized `serverName` slot is empty because no server name is
available under this acquisition profile. D38 therefore projects the proven
tool fields and keeps registered provider identity as the server fallback. It
does not infer a server title or version, issue another request, or rewrite old
normalized revisions. A future acquisition profile with demonstrated server
identity would need its own contract decision and compatibility review.

**Native SDK.** `SemanticDescriptionBuilder.label` writes a bounded label with optional language; `comment` writes an English operation description. Callers supply capability, offering, contract, operation and revision identifiers and may add labels rather than having them synthesized. The graph packet is qualified and published as exact revisioned semantic evidence. A missing caller label is missing **source** metadata. The current Provider Registry emits capability and contract IRIs and revisions, not those graph annotations. [Builder](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/SemanticDescriptionBuilder.java) · [banking fixture](../../libraries/karabakom-engine/src/test/resources/capability/banking.ttl).

**REST/OpenAPI.** The adapter accepts `info.title`, `info.version`, `info.description`, `info.summary`, tag names/descriptions, operation ID, summary/description, parameter and schema descriptions, and schema titles. It retains supported fields in the normalized JSON; `TechnicalMetadata.Operation.description` uses a bounded operation description (empty when absent or over 512 characters). Path-item summary/description is explicitly reported `PATH_TEXT_UNREPRESENTED` and omitted from normalization. `TechnicalMetadata.description` and `providerDescription` are both empty for this adapter; therefore consumers of only those summary slots lose the already retained API title/description. The original acquisition evidence and private normalized draft remain revision-bound. The current published detail DTO carries source/revision pins but none of these texts. [OpenAPI adapter, root and operation extraction](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/OpenApiAdapter.java) · [OpenAPI tests](../../libraries/karabakom-integration/src/test/java/org/karabakom/integration/OpenApiAdapterTest.java).

**MCP.** The acquired bounded bundle contains `server/discover` and paged `tools/list` responses. The adapter retains tool name, title, description, annotation title and supported schema `title`/`description`; operation description enters `TechnicalMetadata.Operation`. `serverName` is initialized to `""` and written unchanged into the normalized contract and provider summary; no discover server title/description is extracted in this adapter. The existing MCP fixture does not establish that its source supplies those server fields. If a supported source does supply them, their normalization is unimplemented; only the empty normalized slot is demonstrated now. Tool text survives. Original acquired bytes are retained under the acquisition owner. The current detail DTO exposes no tool text. [MCP adapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/McpCatalogAdapter.java) · [MCP tests](../../libraries/karabakom-integration/src/test/java/org/karabakom/integration/McpCatalogAdapterTest.java).

**A2A.** The card requires agent name, description and version, and skill ID, name and description. These are retained in normalized JSON, with `agentVersion` copied from the card. `TechnicalMetadata.Operation.description` truncates a skill description at 512 characters; this is a demonstrated loss in that summary slot, while the normalized skill JSON and original acquired bytes preserve the full supported source value. The card's skill is an advertisement, not an executable operation or ontology definition; structured contracts may be missing. The detail DTO exposes only published technical references. [A2A adapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/A2aCardAdapter.java) · [A2A tests](../../libraries/karabakom-integration/src/test/java/org/karabakom/integration/A2aCardAdapterTest.java).

Across imported origins, [ImportStorage](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/ImportStorage.java) defines owner-authorized immutable acquisition evidence, attempts, receipts, drafts and candidate history. Modern recorded acquisitions retain original bytes; its contract explicitly says historical digest-only receipts may report original evidence unavailable. [NormalizedTechnicalContract](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/NormalizedTechnicalContract.java) verifies acquired byte digest before projecting private operation evidence when bytes are available. A revision change creates a distinct source/normalization and governed publication binding; it must not overwrite earlier text. Qualification and publication do **not** make all source text public. [ProviderRegistry](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/ProviderRegistry.java) builds current visible offering, contract, mapping, runtime and event rows from committed effects with fresh grant checks. Its summary `displayName` is the provider ID at present, rather than a provider-supplied label. The [REST detail entry](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/ProviderHttp.java) serializes these rows, and [Studio](../../frontend/lib/app/provider_detail_screen.dart) displays them with abbreviated reference cells and selectable/copyable exact references. Separately, the administrator-only [concept exploration REST route](../../libraries/karabakom-server/src/main/java/org/karabakom/discovery/DiscoveryHttp.java) already exposes concept annotations with role, value and language under the [exploration contract](../exploration-v1.yaml). That route does not enrich Provider Detail and cannot be reused without its exact authorization and edition scope.

## Metadata availability matrix

Codes: **Y** implemented; **P** partial/conditional; **N** absent from that stage; **E** retained only as immutable private source evidence where available (historical digest-only receipts may lack bytes). `Pub` means governed publication/revision binding, not public text. `REST` and `UI` concern current Provider Detail; ontology annotations are separately available in the authorized concept exploration REST route. Every `E` source remains owner/private unless a distinct published projection authorizes it. The exact anchors above and fixture references below support these rows.

| Origin / field and source | Acquire | Normalize | Persist | Pub | Authorization | REST | UI | Gap and smallest correction |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Native capability/contract `rdfs:label`, source graph | Y | Y graph | Y graph | Y exact revision | Published graph and resource grants | N | N | Projection gap: resolve only authorized published revision label. |
| Native operation `rdfs:comment`, source graph | Y | Y graph | Y graph | Y exact revision | Same | N | N | Projection gap: expose as a declared operation description, not canonical definition. |
| Native `core:versionIdentifier`, source graph | Y | Y graph | Y graph | Y exact revision | Same | N | N | Optional human version only when asserted on the exact revision. |
| Installed ontology `rdfs:label`, `skos:prefLabel`, `dct:title`, source graph | Y | Y RDF | Y installed graph | Y edition | Installed edition plus target grant | N | N | Resolve authorized target annotation through Engine; retain predicate/language. |
| Installed ontology `skos:definition`, `rdfs:comment`, `dct:description`/`dct:abstract`, source graph | Y | Y RDF | Y installed graph | Y edition | Same | N | N | Project role and source, never merge definition with provider claim. |
| Ontology header label, version and provenance, source document | Y | Y RDF | Y installed graph | Y edition | Installed document authorization | N | N | Display only verified edition/header identity with source provenance. |
| OpenAPI `info.title`/`description`/`summary`/`version`, API source | Y | Y JSON; summary slots N | E/Y draft | P source pin | Published contribution plus exact source authority | N | N | Read bounded pinned normalized evidence; do not infer provider identity/version. |
| OpenAPI operation ID, summary, description, API source | Y | Y JSON; description bounded in operation slot | E/Y draft | P source pin | Same | N | N | Project published operation's pinned text and identify its origin. |
| OpenAPI path-item summary/description, API source if supplied | Y bytes | N (`PATH_TEXT_UNREPRESENTED`) | E only | P source pin | Owner/private evidence | N | N | Demonstrated normalization omission; decide if needed for D36.B before changing adapter. |
| OpenAPI tags, parameter/schema title/description, API source | Y | Y supported JSON | E/Y draft | P source pin | Same | N | N | Defer deep parameter UI; do not silently claim all source extensions survive. |
| MCP server name/title/description, discover source if supplied | P bytes; source presence unproven | N (`serverName` empty) | E if supplied | P source pin | Owner/private evidence | N | N | Empty normalized slot is demonstrated; first establish supported source field availability. |
| MCP tool name/title/description/annotation title/schema text, tool listing | Y | Y supported JSON; description in operation slot | E/Y draft | P source pin | Published contribution plus exact source authority | N | N | Project pinned published tool text; annotation title is a source claim. |
| A2A agent name/description/version, card source | Y | Y JSON | E/Y draft | P source pin | Published contribution plus exact source authority | N | N | Project pinned agent text, label card version as agent version. |
| A2A skill ID/name/description, card source | Y | Y JSON; operation slot truncates description | E/Y draft | P source pin | Same | N | N | Use bounded JSON field or specify truncation; distinguish advertisement from operation. |
| Provider/instance ID, lease and observation, registration/runtime | Y | Y | Y registration; runtime observed | Y current pins | Fresh provider/resource grant | Y | Y | Already operational; retain exact identity when no authoritative name exists. |
| History event, affected resource/revision pairs, publication journal | Y | Y | Y immutable effects | Y original revisions | Attributable authorized effects | Y | Y | Presentation gap: group each resource with its own revision and meaningful event/time. |

`P` on imported source publication is deliberate: technical source pinning and semantic publication exist, but no current contract publishes all private descriptive fields. The matrix distinguishes absent source text, normalized-only/private text, actual loss from a summary slot, and text merely omitted by REST. The installed ontology row covers Native, standard and enterprise-authored graphs; future D34 imports remain unimplemented.

## Proposed unified presentation model (D36.B, approval required)

Enrich the existing authorized, section-specific Provider Registry projection with optional **display values and their provenance**, while retaining every exact existing reference. No new persistent metadata, second catalog, cache, database, external fetch or LLM is needed. Concept display comes from installed Engine graph annotations; imported technical display comes from the pinned normalized draft or immutable original evidence only where the publication can be safely tied to that source and a fresh exact grant authorizes it. If that path is not yet possible within the read budget, omit the text. Do not query arbitrary IRIs or reconstruct text from a current source head for a historical revision.

Keep distinct fields/roles for canonical capability label/description, provider offering name/description, contract name/description, ontology concept label/definition, provider/instance identity, source-supplied version and exact immutable references. A source text value needs `kind` (ontology annotation, provider declaration or technical source), predicate/field, language where applicable, ontology edition or source revision, and graph/document provenance when exact. The canonical label is authoritative only when it is on an authorized canonical revision or admitted target in its pinned edition. A provider's OpenAPI, MCP, A2A or Native declaration remains a provider claim even when wording matches a canonical concept. A provider ID and runtime instance ID remain identities, not inferred names. A version is human-readable only if explicitly asserted (`core:versionIdentifier`, `info.version`, A2A card `version` or ontology `owl:versionInfo`) and labeled by its actual scope; never turn a revision digest into a version number.

Deterministic selection: (1) require exact visible resource and revision/edition; (2) for a concept choose a nonblank label by requested language, compatible regional tag, configured default `en`, untagged, then other language in stable lexical order, applying configured predicate order (`skos:prefLabel`, `rdfs:label`, `dct:title`) within each language rank; expose selected language and original predicate; (3) descriptions remain separate roles: `skos:definition` before `dct:description`/`dct:abstract` before `rdfs:comment` when each is actually present and authorized; (4) for an offering/contract use the source's explicit title/name then summary/description, with source field and revision shown; (5) if absent, display an exact short identifier as **Reference** or **Unnamed capability/contract**, never call a derived abbreviation an authoritative label. Do not substitute `skos:altLabel` or `skos:hiddenLabel` as a preferred title. An `altLabel` may appear as a secondary synonym with provenance; a hidden label is search-only. Ties need stable predicate/term ordering and exact evidence available on disclosure. Missing or unsupported language means an explicit fallback indicator, not translation.

Authorization is performed on the exact resource, graph/edition and pinned source dependency before selecting text, with the same fresh revalidation before response. Pending, private, hidden, withdrawn-current and unauthorized contributions cannot donate labels or descriptions. Historical events retain the annotation/source value applicable to their original revision, or omit enrichment. Escape and bound all text as untrusted plain text; no HTML/Markdown execution, external image/link fetch, prompt interpretation or trust in published text. Keep existing deadline, 10,000 work units, 16/64 paging and 256 KiB response bound. The [R1.3.C measurement](r1-3-c-registry-providers-studio-qualification.md) used 9,515/10,000 units on a 16-row first page; therefore avoid global list enrichment and N+1 per-row graph/source reads. Enrich selected detail pages only, batch bounded authorized annotation lookups within the current read and revalidation path, measure four-origin and 17-provider cases, and fail with the existing bounded response if limits are exceeded. This is a proposal, not a demonstrated performance result.

## D36.B Provider Detail wireframes and minimum increment

These sketches use existing **fixture text where cited** and otherwise mark a value as conditional. They specify five sections within the accepted Material 3 shell, section strip, responsive table and paging. The examples are independent rows from different fixtures, not a fabricated joined publication.

```text
Registry / Providers  →  Provider Detail                  [Current] [Native]
Provider: payments-core (registered identity)                     [Refresh]

Capabilities | Contracts | Semantic Mapping | Instances | History
Capabilities
  Retrieve customer loans                    Canonical capability (source label)
  Offering: [source title when published; otherwise Reference: …/offering]
  [Technical details ▾] exact capability + revision; offering + revision;
                        asset revision; ontology edition and provenance

Contracts
  [Source contract title when published; otherwise Reference: …/contract]
  Origin: OpenAPI                 [source description when present]
  [Technical details ▾] exact contract + revision; source ID + revision;
                        binding revision and source field

Semantic Mapping
  [Target label from the exact confirmed association, when available]
  [Definition when present in the pinned authorized ontology]
  Confirmed mapping · Category: [actual category]  Edition: [actual edition]
  [Technical details ▾] target IRI; selector; evidence ID; offering revision;
                        ontology graph/document provenance

Instances
  Instance: payments-01 (registered identity)     Active · observed 10:42 UTC
  Expires: [actual lease time]
  [Technical details ▾] exact instance ID; asset + offering + binding revisions;
                        observation time (lease is not endpoint health)

History
  Published · [actual event time]                [event ID on demand]
  Affected: [resource identity] → [its exact revision]
  Affected: [second resource identity] → [its exact revision]
  [Technical details ▾] grouped resource/revision pairs; registration/event IDs;
                        original source/ontology pins where authorized
```

“Retrieve customer loans” is an `rdfs:label` in the [capability banking fixture](../../libraries/karabakom-engine/src/test/resources/capability/banking.ttl). It is illustrative only when the corresponding exact published resource is selected. `payments-01` and times are layout examples from the prior [D35 wireframe](r1-3-d-provider-detail-assessment.md), not verified metadata for that capability. The mapping and contract examples intentionally use conditional labels because source text and published association linkage vary. No invented semantic association, version or description is implied.

Within disclosures, place each resource immediately beside its revision, then provenance/edition, then source/evidence references. Use readable field labels, body text with line wrapping and selectable monospace only for exact values, at least one comfortable line of vertical separation between groups, and a separately labeled copy control for each exact reference. Keep keyboard focus, accessible labels, narrow viewport scrolling and existing loading/error/empty states. The [current reference widget](../../frontend/lib/app/provider_detail_screen.dart) already copies full values; its dense 8-pixel vertical padding and ungrouped rows are the typography/spacing target. A narrow table may scroll, while header and actions stay in the viewport as in D35.

**Minimum coherent sequence after approval:** specify optional REST display fields and provenance with backward-compatible absence; implement pinned, authorized, bounded concept/source resolution in existing owners; correct demonstrated MCP normalization only if admitted source fields and historical compatibility are decided; present optional text in the five existing sections and improve disclosures; qualify all four origins, label languages, hidden/private/pending denial, withdrawal/history, revision change, authorization revocation, exact copy and bounded performance; obtain independent review and maintainer visual acceptance before R1.3.E. Do not add a generic metadata service.

## Decisions genuinely remaining

1. Approve the exact optional REST display contract and which source fields may be published after exact source-to-offering proof. This assessment does not authorize exposing private normalized documents wholesale.
2. Decide whether MCP discover supplies an admissible server title/description in Karabakom's supported MCP profile and how to migrate already normalized revisions without rewriting history. Until then use tool titles and the registered provider identity.
3. Decide whether a historical section should enrich only from already published revision data or allow a pinned owner-authorized source read; if the latter cannot satisfy a viewer's exact grant, show the event and references without descriptive text.

## D36.B disposition (16 December 2026)

The three questions above are
historical assessment questions, not open D36.B approvals. D37 admits the
[additive, exact-source descriptive contract](../provider-detail-descriptive-contract.md).
D38 found no admissible server identity fields in the supported MCP discover
shape and projects the normalized published tool fields. D39 admits historical
text only from the original event snapshot and exact original evidence, and
omits it when those conditions fail. The [D36.B qualification](d36-b-implementation-qualification.md)
records the implemented behavior and its measured limits.

## Verification and review record

Level 1 documentation assessment: baseline HEAD/status and staged inventory **PASS**; static path/fixture trace **PASS within inspected code**. Independent critical review found missing OpenAPI path text loss, concept REST exposure, matcher vocabulary, historical evidence qualification, an unproven MCP source claim, a misleading mapping sketch, hidden-label handling, and language-order/category precision; the documentation was corrected. Complete documentation diff and local links **PASS**; `git diff --check` **PASS**. Runtime metadata survival across real four-origin revision changes, D34 imports and enriched projection performance are **NOT_RUN** because D36.B implementation is not authorized. Java/Flutter build and semantic artifact validation are **NOT_APPLICABLE** to this documentation-only change. Independent review was a separate read-only review of the assessment and current code; it is not a D36.B implementation sign-off.
