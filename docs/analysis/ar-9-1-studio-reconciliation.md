# AR.9.1 Studio scope reconciliation

**Planning evidence at `8c9b46d0b6c0d1087fe3870da0bdec358840a811` (main).**
This document distinguishes implementation facts (F) from proposals (P) and
open maintainer decisions (D). It does not qualify a Studio implementation or
authorize R1. The [roadmap](../../ROADMAP.md) owns release sequence. [ADR
0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md) and
[ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md) own the
single catalog, engine and registration lifecycle. Historical Step 26 required
a free internationalized Studio; Step 24.14.7 required scoped quality and
coverage. ADR 0024 explicitly anticipates Semantic Explorer. The current
checkout is the implementation source, while [AR.7.2](ar-7-2-full-qualification.md)
and [AR.8](ar-8-integrated-architecture-qualification.md) qualify their stated
backend profiles, not Studio.

## Evidence key and boundary

`RH` = `libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java`;
`RS` = `libraries/karabakom-registry/src/main/java/org/karabakom/registration/RegistrationService.java`;
`SR` = `libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java`;
`EC` = `libraries/karabakom-registry/src/main/java/org/karabakom/registry/EnterpriseSemanticCatalog.java`;
`DS` = `libraries/karabakom-registry/src/main/java/org/karabakom/discovery/DiscoveryService.java`;
`RT` = `libraries/karabakom-server/src/main/java/org/karabakom/runtime/RuntimeHttp.java`;
`SEC` = `libraries/karabakom-security/src/main/java/org/karabakom/security/ResourceServer.java`.
Paths below are current routes, not proposed ones. `none` means no corresponding
Studio HTTP route was found in the unified `RH` dispatch; it does not mean the
backend service is absent. Qualification abbreviations A7/A8 refer to the
linked reports above, with limits inherited from those reports. All Studio
screens and frontend tests are missing: `frontend/` contains no tracked app.
Every future management operation must authenticate in SEC, recheck current
resource/namespace grants in its application service and constrain response
size, disclosure and mutation to the acting principal. An operator UI must not
borrow provider, consumer, application-assessor or application-publisher
credentials. REST discovery consumer grants are distinct from Registry grants.

## Functional coverage matrix

Each row gives historical/approved intent where evidenced, or the AR.9.1
inventory where approval remains open; current backend and HTTP route;
authorization and qualification; remaining backend/transport, UI/dependency,
relative complexity and proposed first-release disposition. A screen name is
not itself a commitment to a separate page.

| Area | Approved intent; backend fact and source | Route; authorization; evidence | Gap and proposed UI/dependency | Complexity; R1 recommendation; decision |
| --- | --- | --- | --- | --- |
| 1 Login | F: free Studio with acting-user grants; SEC verifies JWT, no interactive identity provider or Studio session service. | No login/logout route; SEC token verification; A7/A8 verify backend JWT paths, not browser/desktop login. | P: integrate a selected OIDC flow and token/session handling; foundation and shell first. | HIGH; required; D: issuer, flow, desktop redirect, logout and session storage. |
| 2 Layout/navigation | F: Studio internationalized; no frontend implementation. | No route; hide navigation only for usability, enforce grants server side; no Studio qualification. | P: shared responsive shell, header language selector, Registry landing, advanced-tools area; login first. | MEDIUM; required; D: initial languages and accessibility target. |
| 3 Registry | F: governed list and exact detail in SR/RH, bounded cursor. | `GET /api/v1/registry/registrations`, `GET /api/v1/registry/registrations/{id}`; `registry:read` plus scoped vocabulary/resource reads; A7/A8 Registry flows. | P: paginated status and detail entry, dependency shell; ensure list filters/projection meet UX without leakage. | MEDIUM; required; D: list columns and filters. |
| 4 Providers | F: registration records carry provider, RS/SR; no dedicated provider aggregation service. | Registry list/detail and provider-owned receipt `GET /api/v1/registrations/{id}`; operator read versus provider owner grants; A7 four-origin flows. | P: scoped provider grouping/view through existing Registry service, management transport if aggregation needed; Registry first. | MEDIUM; required; D: provider grouping identity and filters. |
| 5 Provider details | F: exact registration, qualification and lease facts in SR/RS/runtime store. | Registry detail; `GET /api/v1/runtime/instances/{id}` is owner-scoped, not an operator lease list; A7/A8 runtime. | P: authorized operator detail projection with leases, status and evidence; Registry/Providers first. | MEDIUM; required; D: fields visible by role and lease thresholds/colors. |
| 6 Capabilities | F: EC provider-free abstract capabilities, SR offerings, DS discovery. | No catalog HTTP route; Registry detail and `POST /api/v1/discovery/search` are partial views; namespace/consumer grants differ; A7/A8 catalog/discovery. | P: bounded capability inventory and offerings through EC/SR, no second catalog; Registry/Catalog dependency. | MEDIUM; required; D: taxonomy and list/detail layout. |
| 7 Approvals | F: exact-revision independent human confirmation and automatic publication in SR/RH. | `POST /api/v1/registry/registrations/{id}/confirm`; `registry:approve` and complete read scope, separate publisher identity; A7/A8. Legacy approve/publish routes are not ordinary Studio workflow. | P: pending queue and complete association evidence, stale decision handling; Registry/Validation first. | HIGH; required; D: review evidence layout and rejection action semantics. |
| 8 Exception Triage | F: durable private state and source-first correction/requalification in RS/SR. | Registry list/detail; provider supplement/acquire/submit routes are provider-authorized; no unified operator triage route; A7/A8 qualified lifecycle, not UI. | P: scoped triage queue, diagnostic and correction guidance, governed request/reassessment via existing service; Registry/Validation first. | HIGH; required; D: which correction actions an operator may initiate. |
| 9 Enterprise Semantic Catalog | F: EC `find`, `findInstalled`, `decisions`, `resolve`, snapshots; standard graphs read only. | No catalog HTTP route; `registry:declaration` and `registry:read` on namespace hash grant, separate standard-read; A7/A8 catalog tests. | P: bounded authorized inventory and steward decisions transport; Catalog before Editor/Quality. | HIGH; required; D: browse and history depth. |
| 10 Semantic Editor | F: EC `resolve` is the governed creation path; direct `author` fails closed with `GOVERNED_DECISION_REQUIRED`. EC also supports controlled revision/retirement and exact-head stewardship; no parallel ontology service. | No authoring HTTP route; EC writer rechecks namespace and revision grants; A7/A8 service evidence only. | P: governed forms and graph-assisted authoring only via supported EC operations; Catalog and Explorer graph component. No unrestricted RDF/SPARQL updates. | HIGH; required; D: detailed authoring operations and graph editing approved screen by screen. |
| 11 Semantic Explorer | F: engine `ConceptExplorer`/`OntologyLookup` and DS `concepts`/`describe` support bounded installed-concept lookup and published resource detail, respectively; neither exposes an enterprise catalog relationship graph. ADR 0024 permits authorized exploration. | No equivalent Studio graph route in RH; concepts-read and resource/namespace visibility must be applied to a new catalog projection; A7/A8 discovery evidence does not qualify that projection or graphical UI. | P: bounded authorized enterprise relationship read transport, read-only graph, selection/inspection and incremental expansion; layout movement local only; Catalog transport first. | HIGH; required distinct menu entry; D: initial graph depth and relationship types. |
| 12 Semantic Quality | F: catalog, publication, lease evidence exist; no quality calculation service. Historical Step 24.14.7 approved coverage/readiness/reuse/duplicates. | No route; grants must constrain underlying catalog, Registry, runtime facts; no quality qualification. | P: bounded calculations, expected abstract capability set, semantic readiness, reuse, duplicate findings, operational coverage; Catalog/Registry/Providers first. | HIGH; required; D: expected-set stewardship and precise denominator/window. |
| 13 Validation | F: Engine SHACL/compositions and SR qualification findings; ADR 0018 anticipates display. | Registry detail and management validate route exist; no general Studio validation workbench; `registry:validate` distinct from read/approve; A7/A8 validation. | P: explain exact findings in context, with explicit authorized revalidation only; Registry/Approvals/Triage dependency. | MEDIUM; required as coherent detail/workflow rather than duplicate validator. D: standalone entry or embedded views. |
| 14 Discovery Lab | F: DS search and deterministic explanations. | `POST /api/v1/discovery/search`; consumer `discovery:read` and exact resource grants; A7/A8 REST/MCP parity. | P: simple bounded query form/result inspector using existing API; shell and Capabilities first. | MEDIUM; proposed R1; D: permitted test principals and disclosure model. |
| 15 SPARQL Console | F: engine has scoped SPARQL, but no Studio operator query contract. | No RH route; no general arbitrary query grant; engine qualification does not qualify console exposure. | P: design only until bounded read-only query, graph scope, limits and authorization are approved; advanced tools area. | HIGH; conditional R1; D: whether first-release console is required and precise safe query contract. |
| 16 System Health | F: runtime leases and server lifecycle exist, no supported readiness/health endpoint. | Owner runtime inspect only; no operator health route; A8 shutdown limits, no Studio health qualification. | P: minimal status and lease summary via authorized service; R2 readiness contract dependency; no generic dashboard. | MEDIUM; required minimal operating view; D: health indicators and operator visibility. |
| 17 Administration | F: setup/configuration and security policy are file based; no general online administration service. | No route; administrator powers require explicit grants, not UI role alone; A7/A8 configuration profile. | P: read-only effective configuration/status and links to supported operations; no speculative config writer. | MEDIUM; proposed R1; D: exact administrative actions. |
| 18 Users and Roles | F: SEC uses configured issuer and local grants; no user directory or role CRUD service. | No route; server verifies claims/local permissions; A7/A8 authorization negatives. | P: show effective current grants if safe transport is approved; provisioning may stay external/file based. | HIGH if editing; conditional first-release management view; D: identity source and whether user/role editing is required. |
| 19 Policies | F: trust, registration and authorization policy configured in existing services/files. | No general policy API; privileges vary by policy; A7/A8 enforcement. | P: display effective policy and relevant decision context with redaction, link to operating guide; no in-app writer by assumption. | HIGH if editing; conditional first-release management view; D: policy editing scope and change/restart model. |
| 20 Audit Trail | F: security audit logger and durable catalog/governance decisions, receipts and journals exist, but no unified operator audit query service. | EC `decisions` internal, Registry detail/review routes partial; no broad audit HTTP route; scoped read grants, A7/A8 evidence for individual records. | P: bounded, grant-scoped relevant history attached to decisions plus operator audit view if required; avoid merging logs with authoritative receipts. | HIGH; required relevant decision history; D: retention, query bounds and cross-namespace disclosure. |

**Actual missing backend functionality.** Bounded semantic quality calculations
and steward-governed expected capability set, cross-provider private proposal
duplicate grouping with a shared steward decision while retaining each source's
evidence, minimal health/readiness, and potentially operator projections for
provider/lease and audit history. These are additions to existing services,
not a second engine or publication lifecycle. Browser authentication may need
an OIDC integration/session boundary; its shape is undecided. Most other gaps
are authenticated management transport and frontend presentation. Existing
provider submission, runtime registration and discovery APIs must not be
repurposed as operator write privileges.

**Scope conflicts to settle.** The current roadmap's former post-release
classification for Explorer and Discovery Lab conflicts with the newly
requested functional reconciliation and ADR 0024; the revised roadmap proposes
bounded R1 interfaces. A SPARQL Console cannot inherit authority from engine
SPARQL alone. Existing legacy Registry approve/publish operations must not
become an alternative ordinary workflow. Admin/Users/Policies editing would
introduce new security and provisioning contracts. The login title, existing
logo and approved artwork are design inputs; asset availability and licenses
must be checked. Google Sans redistribution is not yet established. No image
or font asset is tracked in this checkout (`git ls-files` for SVG, PNG, JPEG,
WebP and font files returned none). Asset sourcing and usable licenses are
open decisions. The inventory includes SPARQL Console and administration for
reconciliation; it does not evidence prior approval of arbitrary query access
or online user/policy editing.

## Shared graph feasibility and deployment

F: Flutter's [InteractiveViewer](https://api.flutter.dev/flutter/widgets/InteractiveViewer-class.html)
provides pan/zoom. [GraphView](https://pub.dev/packages/graphview) advertises
automatic layouts and small-graph display on web/Windows/Linux/macOS, has an
MIT license and two direct dependencies, but its own roadmap leaves custom edge
labels incomplete. [vyuh_node_flow](https://pub.dev/packages/vyuh_node_flow)
advertises draggable nodes, attached connections, pan/zoom, selection and
viewport controls across those platforms, MIT license and more dependencies;
the package was updated more recently at this assessment. Package claims do
not establish Karabakom-scale performance or accessibility. Neither library
confers backend write authority. P: first design a bounded, shared graph view
model from authorized catalog data, with text/list inspection and keyboard
alternatives. Use standard Flutter widgets for the first simple graph if
adequate; reassess these candidates when the approved Explorer/Editor designs
need drag, labeled edges, auto layout or controlled connection authoring.
Incremental graph exploration needs bounded server reads. Graphical authoring
must translate only to EC-supported operations and display validation/revision
failures. A later authorized executable proof of concept should measure graph
size, frame behavior, accessibility, web/desktop parity and dependency/license
footprint before selection. No library is selected by this document.

| Requested graph capability | Feasibility and boundary for later approved design |
| --- | --- |
| Draggable nodes, attached connections | `vyuh_node_flow` advertises both. Standard Flutter could render a small bounded canvas but needs custom edge geometry. Explorer drags change view coordinates only. |
| Relationship labels | Flutter can render text; GraphView lists custom edge labels as incomplete. Check collision and readability. |
| Zoom/pan | Standard `InteractiveViewer` supplies this; add keyboard controls and focus alternatives. |
| Automatic layout | GraphView advertises algorithms. A bounded deterministic layout can be evaluated without a new semantic operation. |
| Node selection/inspection | A grant-scoped detail panel is viable; visible edges must not reveal hidden nodes. |
| Incremental graph exploration | Requires bounded catalog relationship reads with per-hop authorization, limits and cycle handling. Current DS lookup does not supply these. |
| Governed graphical authoring | Gestures may draft supported EC requests only after screen approval; exact head, namespace grant, validation and stewardship stay in EC. No direct graph or SPARQL update. |

P: serving Flutter web build assets through the existing Jetty listener is
the simplest single-process deployment candidate. Before adoption, verify SPA
deep-link fallback does not intercept `/api` or MCP, asset MIME/cache rules,
CSP, base path, HTTPS origin, token handling, browser refresh and packaging.
Desktop can share Dart presentation and client logic while using platform-safe
authentication and storage adapters. D: exact Windows/Linux/macOS installer
artifacts required at first release; supporting all three platforms in the
architecture does not make every installer an R1 gate.

## Qualification disposition for this planning change

Per the [testing strategy](../engineering/testing-strategy.md), this is Level
1 documentation verification. A7/A8 are **REUSED as historical backend scope
evidence only**: no production source, tests, semantic artifacts, runtime
configuration or assertions change here. Their results are not a Studio PASS.
Java/reactor, packaged and semantic runs are **NOT_APPLICABLE** to this prose
change. Documentation consistency, links, complete diff and Git logical-index
integrity require fresh checks after review. R1 increments require Level 2
targeted qualification and completed R1 Level 3; R2 and R3 gates remain as in
the roadmap. No full AR.7.2/AR.8 replay is warranted for planning.
