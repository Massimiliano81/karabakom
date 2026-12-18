# D47.A Studio usability and semantic experience assessment

**Status:** Assessment for maintainer decision; production changes unapproved. **Baseline:** `6930e2d`, 18 December 2026. **Principle:** Expose meaning by default. Reveal formalism on demand.

## 1. Executive summary and evidence boundary

Studio already uses Material 3, a single Registry navigation destination, human descriptions in selected detail, scoped sections and copyable technical references. The main obstacle is data availability in D46's lightweight reads: the default provider list has only identity/publication data, and several section lists have sparse fields. Business-first presentation cannot be achieved by renaming those values or describing each row. D47 should refine selection and disclosure in the current structure, then seek separate authorization for any bounded projection changes. No semantic identity, matching or ontology change is proposed.

This assessment inspected `frontend/lib/app` source, ARB localization, [Studio conventions](../studio-design-conventions.md), [descriptive contract](../provider-detail-descriptive-contract.md), [ADR 0033](../adr/0033-studio-bounded-read-architecture.md), the current roadmap and available `frontend/build/web` and Windows artifacts. Packaged artifacts exist, but no authenticated running installation or fixture was available for a reproducible screen capture. The diagrams below are **proposed wireframes, not production screenshots**. Source inspection is the basis for current-state claims; visual behavior and accessibility need later packaged verification.

## 2. Current screen inventory and classifications

| Surface | Actual implementation | Recommendation | Reason |
| --- | --- | --- | --- |
| Login | Web origin connection, Desktop server entry, SSO/local administrator, errors; `studio_app.dart` | KEEP UNCHANGED | Clear tasks and brand; preserve identity. |
| Application shell | Registry, disabled future tool entries, administration, account menu; `application_shell.dart` | MINOR ADJUSTMENT | Header language selection is absent; technical admin role/permission string is prominent. |
| Registry provider collection | Search/filter, current/withdrawn, paged table, lease refresh; `registry_screen.dart` | TARGETED REDESIGN | Default light rows lack name/origin/update; `providerId` can be the visible name. |
| Provider details | Header, five tabbed sections, independent paging; `provider_detail_screen.dart` | TARGETED REDESIGN | Header prints ID; sparse section rows and selection context need clearer hierarchy. |
| Capabilities collection | Offering-scoped lightweight rows and selected describe | TARGETED REDESIGN | Canonical name may be shown, but offering is an IRI and meaning is absent until selection. |
| Selected capability details | Expanded row and technical disclosure | MINOR ADJUSTMENT | Canonical meaning and provider claim already distinct; clarify missing data and duplicate labels. |
| Contracts collection | Paged functional contract names and selected detail | MINOR ADJUSTMENT | Sparse light row; title/version/origin need supported selected detail. |
| Contract details | `ContractFunctionalView`: operation/tool/skill list, input/output tables, nested structure, protocol facts | TARGETED REDESIGN | Protocol metadata is default-visible; raw field/type notation and crowded nesting need disclosure. |
| Semantic mappings | Paged rows, selected evidence/provenance disclosure | SUBSTANTIAL REDESIGN | Table does not explain direction, granularity, association basis or uncertainty; supported facts are limited. |
| Runtime instances | Lease, capability names, heartbeat, expiry | MINOR ADJUSTMENT | Instance ID is primary label; lease must not imply endpoint health. |
| Publication history | Event/time/affected resources, selected revisions | TARGETED REDESIGN | History often falls back to references; distinguish proven change from generic event. |
| Identity provider administration | Configuration, readiness/test, key import, discard dialog | TARGETED REDESIGN | Key IDs and server message appear in main status; security detail needs controlled disclosure. |
| Users and roles administration | Paged user/role tables, edit, resource grants, confirmation/discard dialogs | MINOR ADJUSTMENT | Existing technical expansion is useful; permissions/IDs need task-first wording. |
| Approvals and triage tabs | `destinationPending` placeholders in Registry | KEEP UNCHANGED | No workflow exists; future scope only. |
| Editor, Explorer, Validation, Quality, Discovery Lab, SPARQL Console, Health, Policies, Audit | Disabled shell entries, no screen implementations | KEEP UNCHANGED | Roadmap placeholders, not current screens. |

There is no separate standalone capability, mapping, runtime or history route: these are Provider Detail sections. Registry remains one sidebar item; Providers, Approvals and Triage remain nested tabs. No dashboard is proposed.

## 3. Usability issue ledger and business-first rule

| Current occurrence | Business meaning / audience | Default? | Proposed presentation and technical access |
| --- | --- | --- | --- |
| Provider ID in light list, title and tooltip; capability/offering IRI fallback | Identity, all viewers; exact key, specialist | Only when no authorized name, clearly marked | Authorized name/description if a bounded projection supports it; otherwise “Name unavailable” plus a short **reference**, never an invented name. Exact ID in technical disclosure. Duplicate names need a visible disambiguator derived from authorized provider/origin/context; if none exists, show distinct reference tokens. |
| UUIDs for instance, event, evidence, registration; revision and binding IDs | Selection/provenance, specialist | No, except an instance with no supported label | “Instance [short reference]”, “Publication event”, etc.; exact value, copy control and revision in Level 3. Never conflate IDs. |
| RDF predicates, graph/ontology IRI, source revision and edition | Meaning provenance, semantic specialist | No | Human label/definition at Level 2; exact predicate, graph and edition at Level 3. Do not equate graph membership with source-document provenance. |
| `CAPABILITY`, `PARAMETER`, `OUTPUT`; source selector tail | Association granularity, mixed audience | Translate granularity, yes | “Capability association”, “Input field association”, “Output field association” only where source direction is proven; otherwise “Field association (direction unavailable)”. Exact category/selector in Level 3. |
| `ENTERPRISE`, `NATIVE`, origin/protocol codes | Concept authority or provider origin, mixed audience | When relevant | “Enterprise-authored concept” versus “Karabakom native concept”; origin labels explain source integration, not business ownership. Exact code in Level 3. Unknown sectors/codes must not become “Unclassified”. |
| Lease and publication status, HTTP codes | Operational/publication state, operator | Yes, as localized text | “Published/Withdrawn”, “Lease active/expiring/expired/unknown”; retrieval failure with recovery action. Technical HTTP/correlation detail expandable. Lease is not endpoint health. |
| Fingerprints, key IDs, issuer/audience/scopes and server readiness message | Secure identity-provider configuration, administrator | Only actionable state | Readiness summary and corrective step; exact key IDs/fingerprints and literal diagnostic behind admin technical detail. Never expose raw server exception to ordinary users. |
| Contract schema JSON, data types, paths, operation IDs and protocol fields | Exchange shape, integrator | Field meaning/requiredness when available; formal syntax on demand | Human description, input/output and allowed values at Level 2; protocol path, schema, exact type and identifiers at Level 3. Unknown requiredness remains **unknown**, never optional. Raw JSON is not currently a default view. |

Authoritative display text follows the exact authorized revision and source role. Never turn a source operation title into a canonical capability meaning, a capability association into field mapping, a SKOS definition into a description, or equal labels into equivalence. Missing text is explicitly unavailable. Escape/render source text literally. No auto-translation.

## 4. Three-level information hierarchy

1. **Business summary:** Name and actual business description when authorized; provider context, publication state and task-relevant operational facts. The current light collection can only display its actual authorized fields. An enhanced summary requires a separately approved bounded projection.
2. **Semantic details:** On selected capability/contract/mapping, show authoritative concept label and definition, actual input/output groups, association category and source, known constraints and relationships. Do not claim a hierarchy or association rationale unless exact authorized evidence establishes it. “Completeness unknown” is distinct from “incomplete”.
3. **Technical details:** Explicit keyboard-accessible disclosure after selection: exact IRI/URN, selectors, revisions, graph/provenance, protocol/schema details, evidence IDs, copyable references and diagnostics. Do not fetch this level until selected. Authorization applies to every displayed fact.

## 5. Formal-to-human terminology matrix

| Formal term | User-facing term | Business explanation and context | Technical detail | Ambiguity/risk |
| --- | --- | --- | --- | --- |
| Provider | Provider | System or agent offering capabilities | Provider ID, origin | Provider is not the canonical business concept. |
| Capability | Capability | What can be done; banking credit assessment, insurance claim review, manufacturing equipment inspection | Capability IRI/revision | Canonical meaning differs from provider claim. |
| Offering | Provider offering | Provider's published realization of a capability | Offering IRI/revision | Multiple offerings may share capability. |
| Contract | Interaction contract | Declared exchange or operation, tool, skill | Contract/source/binding revisions | API title does not name every operation. |
| Input/output parameter | Information received/returned | Declared field and direction, when proven | Selector, schema/type | Response alternatives and unknown direction must remain distinct. |
| Semantic mapping | Concept association | Confirmed association at stated granularity | Target IRI, selector, evidence | No inferred field mapping or equivalence. |
| `skos:prefLabel` / `rdfs:label` | Preferred concept name | Authorized label from exact edition | Predicate/language/source | Same label may identify different concepts. |
| `skos:definition` / description | Definition / description | Distinct authored text roles | Predicate and graph | Do not merge the roles. |
| Ontology edition / graph | Concept source | Installed, authorized source and version | Edition, graph IRI | Graph is not necessarily document provenance. |
| Lease status | Instance lease | Eligibility observation at a time | Instance ID, heartbeat, expiry | Not endpoint health. |
| Publication event/revision | Publication change | Proven event or neutral revision | Event ID, affected revisions | Do not invent a diff from incomplete history. |

These terms are shared across domains; domain examples belong in fixture content. The UI must preserve distinct resource identity when labels collide.

## 6. Screen recommendations and interactions

**Registry/provider collection.** Keep search, filters, cursor paging, 16/32/64 sizes, independent lease refresh, current/withdrawn view and single navigation entry. Reduce default density to name/reference, publication/lease and last update **only where available in the authorized page**. Current `ProviderPage.parseLight` has provider ID/publication state, so origin/description/update cannot appear in the default collection today. Do not call describe per row. Preserve clear empty/no-match/limited/denied states. Back from detail should restore focus and context as implemented. Narrow layout may stack the same bounded rows instead of shrinking text; verify keyboard and screen reader behavior.

**Provider details and capabilities.** Keep five tabs and section-independent requests. Replace the ID beneath the title with a selected technical disclosure when a real name exists; if no authorized name exists, mark the reference as such. Show canonical capability label/definition separately from offering name/description. Current light capability row holds name but raw offering IRI and no description. Selected describe provides richer facts. Show selection guidance before Contracts/Mapping/Instances. A compact context line “Provider › Capability › Section” can aid orientation without adding navigation routes.

**Contracts.** Retain `ContractFunctionalView`, input/output split, source groups and unknown/partial schema states. Move protocol method/path/IDs to technical expansion. Give descriptions and requiredness prominence, with response variants kept separate. Do not flatten nested schema or invent A2A fields. Selected contract detail is an on-demand request; collection stays light.

**Mapping.** A selected association should read “This [capability/field] is associated with [authorized concept label]” and identify input/output only if proven by selector and source contract. Show exact source of the concept label and any admitted definition. Current DTO does not establish whole-capability mapping completeness, why an association was chosen, or required human action; display “Not established by this view” where relevant. Evidence ID is an audit reference, not a human rationale. No manual mapping workflow is proposed.

**Runtime/history.** Runtime: show lease state and observation time, then heartbeat/expiry and exact IDs on demand. A failed runtime observation is unavailable, not “no instances”. History: use the actual event type/time and proven historical names; when a difference is not proven, say “Publication” or “Revision”, with exact affected references in technical detail.

**Administration/dialogs.** Keep identity provider and Users & Roles task flows. Move readiness key IDs and literal server message to an administrator technical disclosure; keep actionable status and remediation visible. Preserve conflict, discard and confirmation dialogs and role grant semantics. Avoid exposing administrator permission codes above every administration screen by default. Diagnostics should be localized summaries plus authorized correlation/reference detail.

## 7. Visual proposals (proposed wireframes; not current screenshots)

All proposals reuse the existing light theme, header, Registry tab bar, tables, tabs, disclosures and spacing. Bracketed values indicate data dependencies, not fabricated production data. The following **current-state schematic is transcribed from source, not a screenshot**; it supplies the before side of the comparisons below.

```text
CURRENT SOURCE-DERIVED STRUCTURE (before)
Registry > Providers: [lease | provider ID on light read | origin/unavailable |
                       domain/unavailable | updated/unavailable] + filters/page
Provider detail: [provider ID title + provider ID subtitle] [five tabs]
Capabilities: [name | empty meaning | offering IRI | empty description]
Selected capability: same row filled from describe; expand technical references
Mapping: [selector tail | concept label/reference | definition | category | source]
Contracts: [name | empty description/origin/version]; selected functional view
           shows member list, input/output tables and protocol metadata
Instances: [instance ID | lease | empty capabilities/heartbeat/expiry]
History: [event | time | empty affected item]; selected describe fills row
```

```text
REGISTRY / PROVIDERS  [proposed]
Registry  | Providers  Approvals (future)  Triage (future)
Search providers...  Origin v  Lease v  Publication v  Refresh
Provider / reference             Publication       Lease       Updated*
Claims Service [name if admitted] Published         Active      18 Dec*
Name unavailable · ref 7C2F      Published         Unknown     —
Previous   Page 1   Next                         *only if page supplies it

PROVIDER DETAILS / CAPABILITIES  [proposed]
← Providers   Claims Service [or marked reference]   Published
Capabilities | Contracts | Semantic mapping | Instances | History
Capability               Provider offering           Meaning
Assess claim             Claims intake               [select to see definition]
  Selected: Assess claim
  Canonical definition: Evaluate a submitted insurance claim ...
  Provider description: Accepts the claim package ...
  ▸ Technical references and provenance

CAPABILITY COLLECTION / SELECTED CAPABILITY  [proposed]
Capability                  Offering                    Description
Inspect equipment           Name unavailable · ref A4    [on selection]
  Selected: Inspect equipment
  Concept source: Manufacturing vocabulary, authorized edition
  Provider claim: [actual offering text or unavailable]
  ▸ Exact IRI, offering/revision, annotation provenance

SEMANTIC MAPPING  [proposed]
Selected capability: Assess claim
Association level          Enterprise concept          Meaning
Capability association     Insurance claim             [actual definition]
Input field association*   Claim number                [actual definition]
  Selected: [exact granularity] → [concept label + disambiguator]
  Basis: confirmed association; rationale unavailable in this view
  Completeness: not established     Human action: not established
  ▸ Selector, target IRI, edition, evidence ID, predicate/graph
  *Show direction only if proven by source evidence.

CONTRACT DETAILS  [proposed]
Claims API  |  Select operation: Submit claim
Receives                     Returns
Claim number — required      Receipt ID — requiredness unknown
Claim package — structure... Status — response alternatives...
▸ Declared values and nested fields
▸ Technical protocol and schema (method, path, operation ID, exact types)

RUNTIME INSTANCES  [proposed]
Instance / reference       Lease          Last observed       Expires
ref B29C                   Active         18 Dec, 10:15      18 Dec, 10:20
Selected: Lease observation, not endpoint health
▸ Exact instance ID, heartbeat, offering/binding revisions

PUBLICATION HISTORY  [proposed]
Event                     When                  Affected item
Published                 17 Dec, 11:25        Assess claim
Revision                  18 Dec, 09:00        Name unavailable · ref C18
▸ Event ID, registration ID, exact revision and historical provenance
```

The provider details and capability examples show a banking/insurance/manufacturing mix to test shared wording; the data is illustrative. Existing UI currently uses a horizontal provider table, a five-tab detail view, per-row expansion and nested technical disclosure, not these exact compositions.

## 8. Reusable Flutter component strategy, visual consistency and accessibility

First adapt `registryBadge`, `leaseIndicator`, `_SectionTable`, `_References` and `ContractFunctionalView`. A small semantic-reference presenter can show admitted label, explicit missing-label state and a disambiguating reference; a shared technical disclosure can wrap existing copy controls. Avoid a new design system, module or dependency. Status should use icon/text as well as color. Keep Material 3 typography, logo, login and shell. Reduce unnecessary badges; preserve only meaningful status/origin indications. Use stable row keys, visible focus, semantic labels identifying the row and its action, keyboard-operable expansion, descriptive tooltips and announced loading/errors. Test horizontal scrolling and nested expansion at narrow Web/Desktop widths, text scaling and long localized labels. Do not make a whole row and its child button conflicting keyboard targets.

## 9. Internationalization

`app_en.arb` and generated localizations establish the interface architecture; English is the only distributed locale. A header language selector and user-specific language persistence are **absent in current source**, despite the requested retained behavior. This is a D47 implementation decision, not an existing feature. All new interface wording must enter ARB. Semantic labels/descriptions retain their actual language tag and exact source; request an authorized preferred language when supported, then follow the descriptive contract's requested/compatible regional/English/untagged/other fallback. Show the source language if different. Never translate, substitute an alt/hidden label, or derive meaning from an IRI. `provider_detail_screen.dart` currently hardcodes `language: 'en'`; future locale work must address request consistency without fetching other languages per row.

## 10. REST and D46 impact

Current read path: provider `search-light` → selected `readProviderLight` → one visible section `*-light/search` → selected `*/describe`; selected contract has a separate functional describe. Lease refresh uses the page token. Sections carry revision/ETag checks, and obsolete responses are discarded. Keep pagination in persistence, authorization-aware selection, immutable revision pins, one consistent request snapshot, fail-closed limits (10,000 work units, 2,000 ms, 256 KiB), no aggregate prefetch, no per-row HTTP and no hidden-detail fetch. A label must never leak across a denied graph/field-owner boundary.

Missing lightweight data for the proposed collection includes authorized provider display name/description, origin and update, and human offering name/description for capability rows. Determine whether each is necessary for the current release and can be projected within existing bounded selection and grants. Exact API/DTO changes, cost and negative authorization tests require a separately approved backend phase. Mapping direction/completeness/rationale/action need explicit supported evidence; do not add placeholders implying they can be computed from an evidence ID. This assessment implements no REST change.

## 11. Effort and proposed phases

The lower-cost UI work is wording, disclosure placement, row orientation and accessibility in existing widgets. Medium work is selected-detail layout and localization selection. Higher-risk work is any bounded backend summary projection or association evidence, because it crosses authorization, pagination, revision and resource-limit boundaries. Proposed D47.B addresses Registry/provider/capability selected presentation, D47.C contract/mapping, D47.D administration/i18n/accessibility and D47.E packaged qualification. These are planning candidates, not approvals; each should have an explicit scoped specification and acceptance before code.

## 12. Future roadmap application

Approvals and Exception Triage should show the decision/action and authorized evidence first, exact revision and diagnostics on demand. Validation and Semantic Quality should show finding, impact and correction guidance before SHACL/query detail. Explorer and Editor may expose formal ontology structure as their advanced purpose, while retaining labels, definitions, identity disambiguation and permissions. Discovery Lab should explain matched capability and evidence without changing deterministic matching. SPARQL Console is explicitly technical and may default to syntax for authorized specialists. System Health should separate user impact from telemetry. Administration, Audit Trail and Ontology Management should put task/status first, with exact keys, revisions, graphs and lineage accessible to authorized users. Existing roadmap order and per-increment approval remain binding; none of these features is implemented here.

## 13. Independent critical review and disposition

An independent reviewer inspected source and ADR 0033 and **conditionally rejected** an unqualified three-level design. Findings: light provider rows lack names/descriptions/origin/update; mapping DTO cannot prove completeness/rationale/action or always direction; duplicate labels need identity; the header language selector is absent; runtime lease is not health; unknown requiredness must remain unknown; unknown domain codes must not become “Unclassified”; identity-provider readiness exposes key IDs and literal server message. The report incorporates these constraints, marks missing data and decisions, and reuses existing widgets. No reviewer approval of production implementation is claimed.

## 14. Decisions required from maintainer

1. Accept or amend the three-level presentation and the screen classifications, particularly the substantial mapping redesign.
2. Decide whether a new **bounded, authorized lightweight summary projection** is necessary for business names/origin/update and offering text in collections, or accept explicit reference-only collection rows until later. No per-row describe alternative is proposed.
3. Decide the precise mapping claims to support in a later contract (direction, completeness, rationale, human action), with explicit evidence and authorization. Current UI must use “not established” where unsupported.
4. Approve an interface language selector and user-specific preference contract for a later increment; determine localized semantic-label request/fallback behavior without row-level requests.
5. Scope and approve D47.B separately, including packaged Web/Desktop and authorization qualification, before any production change. Subsequent phases remain unapproved.

## 15. Verification record

**PASS:** Source/contract/ADR inventory and report-to-source cross-check; roadmap entry and D46 supersession wording reviewed; independent critique disposition recorded. **NOT_APPLICABLE:** Flutter/Java tests, semantic artifact validation and packaged screenshot comparison because this phase changes documentation only and no authenticated running fixture was available. **NOT_RUN:** Production usability testing, screen reader and responsive packaged workflow; schedule against an approved implementation. No production source, dependency, REST or ontology file was changed.
