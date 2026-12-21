# Accepted first-public-release roadmap

**R1.5 — PASS WITH DOCUMENTED LIMITATIONS.** The maintainer accepted the
implementation and [final Level 3 evidence](docs/analysis/r1-5-acceptance-verification.md)
on 21 December 2026. **D34 Administrative Ontology Management is next, before
R1.6.** Both remain unstarted and require separate authorization. No public
release is authorized.

The maintainer approved [Enterprise Compact](docs/studio-design-conventions.md#enterprise-compact)
and the petrol-blue authenticated header as the permanent Studio Web and Desktop
default on 20 December 2026. All future screens inherit this presentation and
the D47 functional principles. See the [qualification record](docs/analysis/r1-5-production-qualification.md).
On 21 December 2026 the maintainer adopted protocol-native semantic qualification
under [ADR 0034](docs/adr/0034-registration-decisions.md#protocol-native-semantic-qualification).
MCP requires inputSchema. MCP outputSchema and A2A structured skill contracts are
optional. Qualify all declared targets. Providers own logical consistency,
satisfiability and functional correctness across all four origins. The lack of
a satisfiability guarantee is an accepted first-release architectural limitation.
Preserve existing validation and governance. Identical authorized supplement
attempts must preserve valid qualifications, confirmations and publication eligibility.
Preserve registration and supplementation idempotency, contextual validation
in Providers, Approvals and Triage, and removal of standalone Validation.
The approved [login](docs/studio-design-conventions.md#login) and authenticated
header remain the Web and Desktop standard. REST and MCP must keep equivalent
discovery filters for declared input and output schemas.
Human schema supplementation is deferred beyond the first release.
Missing historical evidence remains unknown. R3 must repeat Approvals cold-start and
contention qualification with the existing deadline, workload bounds, admission,
cleanup, snapshot and authorization safeguards.
No Studio contract editor or delegated owner role is planned for R1.

**D47 — PASS; D47.A–F formally accepted by the maintainer on 18 December 2026.** The
[approved visual prototype](docs/analysis/d47-studio-prototype.html) is the
visual and functional reference for the existing Registry and five provider
sections. Apply the [permanent Studio design principle](docs/studio-design-conventions.md#permanent-d47-design-principle)
within the [bounded read architecture](docs/adr/0033-studio-bounded-read-architecture.md).
Final production implementation, integrated qualification and maintainer visual
acceptance are recorded in the [D47 qualification](docs/analysis/d47-studio-implementation-qualification.md).
No subsequent roadmap functionality or public release is authorized by D47.

R1.1.E is formally accepted within its demonstrated qualification scope at `cbcec32a5e9b8229585852dd32c2e42496a622cc`. R1.2 Application Shell is formally accepted within its documented scope at `9f642f9c841764afce10c7cd6931b0406ba1222f`. The final [qualification record](docs/analysis/r1-1-e-login-qualification.md) includes the approved K in the rebuilt Studio image, live Web and Windows rendering, a successful Windows SSO sign-in against a headless server, and restoration of the persistent Studio-enabled demonstration. The increment includes an early, single-node R2 container and Compose foundation but does not complete R2. Official image publication, image security and attribution review, persistent logging and semantic readiness, physical failure and backup/restore rehearsal, Linux/macOS desktop qualification, and release onboarding remain R2 work. Final packaged product qualification and independent demonstration remain R3 work.

**RECONCILED R1–R3 ROADMAP ACCEPTED; R1.2 APPLICATION SHELL ACCEPTED WITH DOCUMENTED LIMITATIONS.** AR.8 is formally accepted at
`981dd1c45282fbdba6a0f6a9fbaf29480289bf4f`; AR.9 is authorized for
reconciliation and planning, with R1.0, R1.1.C and R1.1.D accepted and R1.1.E separately authorized by the maintainer.
The old Step 24 sequence stays suspended. This roadmap
uses the qualified [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md)
architecture as its baseline. R1.0 is the authorized Flutter foundation; every later Studio increment requires separate approval. Its purpose is the first public release of the
Apache-2.0, domain-agnostic Enterprise Semantic Registry, with agent-first
deterministic discovery and a separate provider execution boundary. The core
requires no LLM.

**AR.9 planning disposition: PASS, ready for maintainer roadmap review.**
Independent critical review found and prompted corrections to Quality scope,
private proposal consolidation, logging acceptance and optional Studio views.
No functional implementation or executable qualification ran in AR.9.

**AR.9.1 scope reconciliation: accepted by the maintainer.** The
maintainer has selected Flutter/Dart, one shared web SPA and Windows/Linux/macOS
desktop codebase wholly under `frontend/`. Studio is a free, open-source part
of the Karabakom distribution for professional enterprise users. The
[functional reconciliation](docs/analysis/ar-9-1-studio-reconciliation.md)
records current service, route, authorization and qualification evidence for
each requested area. Its recommendations amend the older Studio classifications
below; they do not reopen AR.2–AR.8. R1.0, R1.1.C and R1.1.D are accepted; the accepted R1.5 presentation supersedes the earlier login and navigation guidance.

**Approved Studio decisions ST-D01–ST-D12:** Material Design 3; native Flutter
state; English-only initial UI with standard `gen_l10n` and ARB resources;
light theme; standard Flutter widgets; minimal justified dependencies; shared Windows,
Linux and macOS codebase; mobile excluded; no frontend-embedded secrets;
graph library deferred to approved Explorer/Editor designs; incremental
impact-based qualification. The desktop installer set remains a later
maintainer decision. Each screen needs explicit individual approval.

The [AR.0 cleanup and suspension record](docs/analysis/ar-0-architectural-cleanup-report.md), the former roadmap at `fae169f72320822e1bab6752263cf53340581aa4`,
and [ADR 0028](docs/adr/0028-first-release-scope.md)/[ADR 0031](docs/adr/0031-unified-enterprise-catalog-and-automatic-governance.md)
record approved historical product intent but their Step 24 workflow and
phase order are superseded. Current contracts start at [Semantic Discovery](docs/semantic-discovery.md),
[Enterprise Semantic Catalog](docs/enterprise-semantic-catalog.md),
[Registration](docs/registration-api.md), [Registry](docs/semantic-registry.md),
[Provider SDK](docs/provider-sdk.md) and [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md).
AR.2–AR.7 and the [AR.8 integrated qualification](docs/analysis/ar-8-integrated-architecture-qualification.md)
are accepted in their documented scopes. Their historical limitations are
preserved, and implementation status below comes from the current checkout.

## First-release reconciliation

Status is one of **IMPLEMENTED AND QUALIFIED** (IQ), **IMPLEMENTED BUT NOT
FULLY QUALIFIED** (INQ), **PARTIALLY IMPLEMENTED** (PI), **NOT IMPLEMENTED**
(NI), **SUPERSEDED** (S) or **POST-RELEASE** (PR). “Block” means remaining work
blocks the first public release, not that accepted backend behavior is
reopened. `AR7` means the [AR.7.2 final gates](docs/analysis/ar-7-2-full-qualification.md#final-mandatory-gates)
and scenarios; `AR8` means the [integrated record](docs/analysis/ar-8-integrated-architecture-qualification.md).
For IQ rows the implementation and qualification gaps are none within the
supported profile. Each later phase reuses this evidence only while its
relevant inputs remain equivalent.

| Approved requirement | Status | Current implementation and evidence | Actual remaining gap; block? |
| --- | --- | --- | --- |
| Domain-agnostic installed semantic core, named graphs, SPARQL, OWL/SHACL, sector editions | IQ | `ontology/`, Engine, [metamodel](docs/semantic-metamodel.md); AR7/AR8 | None in supported editions; no. |
| One deterministic English-3 matcher, authorized enterprise-aware matching, ambiguity and abstention | IQ | Engine matcher, Registry catalog assessment; [catalog contract](docs/enterprise-semantic-catalog.md), AR7/AR8 | No second matcher; no. |
| Enterprise authoring of OWL classes, SKOS concepts and abstract capabilities, including provider-free definitions | IQ | Governed `EnterpriseSemanticCatalog.resolve`, Registry; [catalog contract](docs/enterprise-semantic-catalog.md), catalog and uniqueness tests in AR8 reactor | Trusted service exists; direct `author` fails closed; Studio transport/UI gap is separately listed; no backend blocker. |
| Namespace ownership, authorization, exact canonical identity, semantic uniqueness and equivalent-concept stewardship | IQ | `EnterpriseSemanticCatalog.resolve/resolveCanonical`, `CapabilityUniquenessTest`, `CanonicalResolutionTest`; [catalog contract](docs/enterprise-semantic-catalog.md), AR7/AR8 | Governed decisions are bounded human judgments, not proof of universal equivalence; no new engine or Step 24.14.3 replay. |
| Historical Step 24.14.3 private proposal consolidation | PI | Canonical `resolve`, private triage and governed publication prevent duplicate active identities; [current catalog contract](docs/enterprise-semantic-catalog.md) explicitly leaves private proposal consolidation outside its qualified increment | No cross-provider private proposal grouping or shared steward decision is demonstrated. Add bounded duplicate grouping and exact-proposal resolution through existing catalog/triage in R1, without a second matcher or new publication path; **yes**. |
| Immutable editions/revisions, provenance, historical references, governed evolution and private/published separation | IQ | Catalog and TDB2 snapshots, exact graph pins, Registry; [catalog contract](docs/enterprise-semantic-catalog.md), AR7/AR8 | Existing accepted limits stay scoped; no. |
| Native, REST/OpenAPI, MCP and A2A provider-initiated registration and secure acquisition | IQ | Provider SDK, Integration, Registry, Server; [registration](docs/registration-api.md), AR7 four-origin packaged scenarios/AR8 | No additional protocol or SDK language; no. |
| Automatic technical, security, governance and semantic qualification; canonical association proposal | IQ | `SemanticRegistry`, normalized technical contract, Engine; [registry](docs/semantic-registry.md), AR7/AR8 | One existing qualifier; no. |
| Independent authorized human confirmation, automatic governed publication, exact-revision reuse and material-change requalification | IQ | Registry confirmation/publication journal and Server route; [registry](docs/semantic-registry.md), AR7/AR8 | No manual publication workflow; no. |
| Private Exception Triage, pending-confirmation distinction and correction/reassessment | IQ | Durable private state, scoped registry detail, automatic requalification of upstream corrections, existing provider-client compatibility; [registration](docs/registration-api.md), AR7 | R1.5 accepted with documented limitations. Corrections use governed provider and catalog paths. Remaining milestone blocker **no**. |
| Semantic Quality, expected capability, reuse and operational coverage | NI | Catalog, publication and lease facts exist; approved historical Step 24.14.7 scope in the former roadmap and [product decision](docs/adr/0031-unified-enterprise-catalog-and-automatic-governance.md) | No quality service or view. Add bounded readiness, reuse, duplicate and operational coverage over existing facts, counting a capability once; R1; **yes**. |
| Unified published catalog, authorized semantic discovery, REST/MCP parity, no execution by Registry | IQ | Registry Discovery, Server REST/MCP; [discovery](docs/semantic-discovery.md), AR7/AR8 | No. Native lease evidence remains distinct from publication. |
| Provider lease status and operational availability distinction | IQ | Runtime Registry and Discovery; [runtime](docs/runtime-registry.md), AR7/AR8 | Studio display gap below; no backend blocker. |
| Native Java Provider SDK, startup receipt/retry and credential isolation | IQ | `libraries/karabakom-provider-sdk`, [SDK contract](docs/provider-sdk.md), SDK tests/packaged AR7/AR8 | Release onboarding examples and stale documentation remain; no SDK rewrite. |
| Python and Java Consumer SDKs, Python Provider SDK and TypeScript Consumer SDK | NI | Existing REST/MCP Discovery, Describe, Registry and runtime contracts provide the server boundary; the qualified Java Provider SDK remains available. | Deliver R2.SDK.1–R2.SDK.4 as versioned, documented, tested packages; integrated packaged-server qualification in R3; **yes, all four are first-release blockers**. |
| Enterprise catalog management through Studio | NI | Internal catalog service exists; `frontend/` empty, no catalog HTTP route | Expose existing service under authentication/grants and implement steward UI; R1; **yes**. |
| Studio authentication and role-sensitive Registry, Providers and Provider Detail | PI | Accepted Login, shell, Users & Roles and Registry/Providers workspace. R1.4 supersedes the D35 navigation. | R1.3.D visual acceptance and R1.3.E integrated qualification accepted and closed. Preserve D46 and D47. Remaining blocker for this row **no**. |
| Studio Approvals, complete association confirmation and Exception Triage | IQ | Registry → Approvals accepted in R1.4. R1.5 places historical validation in Providers, Approvals and Triage. | R1.4 PASS. R1.5 PASS WITH DOCUMENTED LIMITATIONS. Mandatory R3 contention check remains. No further R1.5 implementation blocker. |
| Studio validation findings and concept context for stewardship/confirmation | PI | R1.5 accepted contextual, revision-specific validation in Registry. | No standalone Validation destination. Read-only Semantic Explorer remains scheduled for R1.7 under [ADR 0024](docs/adr/0024-semantic-exploration.md). |
| Separate Studio Discovery Lab | NI | Discovery search API exists; no Studio | Propose a simple authorized request/result workbench in R1 using the existing search operation; advanced visualization is not a gate. |
| Studio Semantic Quality | NI | No quality backend or Studio | Minimal coverage/readiness view above; R1; **yes**. |
| Studio operator status and provider lease display | PI | Runtime lease/status primitives exist; no Studio or supported readiness surface | Minimal System Health and lease view for the approved operating model; R1/R2; **yes**. Avoid an unnecessary dashboard. |
| Studio Administration, Users and Roles, Policies and Audit Trail | PI | Configuration, JWT grants and audit records exist; no Studio | R1 needs role-aware controls, effective administration context and relevant decision history. File-based user/policy provisioning may remain the supported write path; write management requires a separate decision. |
| Studio Administration → Ontologies (D34) | NI | File-based Setup and the existing engine support verified installed compositions, local dependency resolution, provenance and editions. | Dedicated Local Administrator workspace and governed ontology lifecycle, with a technical assessment and separate implementation approval before Semantic Editor; R1; **yes**. |
| Studio internationalization, pagination and operational usability | PI | English localization and responsive Users & Roles layouts; Registry receipt listing has bounded pagination | Qualify accessible responsive tables at full container width and bounded provider paging. Keep the approved language menu and enable only supported locales; R1; **yes**. |
| Studio SPARQL Console | PI | Engine has scoped SPARQL; no Studio route or approved operator query policy | Preserve the named area in R1 design review; first-release inclusion depends on a bounded read-only query and authorization decision, never direct update. |
| Ordinary manual provider import, mapping, separate publication and second catalog/lifecycle | S | Legacy compatibility paths may remain; [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md) and [registry](docs/semantic-registry.md) own current lifecycle | Do not restore or surface as ordinary Studio workflow; no. |
| Persistent application files, console output and structured useful events | PI | Existing SLF4J calls in Engine/Security/Server/Registry, Server `slf4j-simple`; no file/structured deployment config | Configure persistent and console application logging, event coverage and safe fields; R2; **yes**. |
| Size/time log rotation, compressed archives, retention and disk cap | NI | No rolling-capable configuration in Server or Compose | Use an established SLF4J backend if needed; no custom engine; R2; **yes**. |
| Log confidentiality and separation from security audit/governance receipts | PI | Existing security audit logger and durable receipts; opt-in `CP8_PROBE` stderr diagnostics in `DiscoveryService` | Review/redact application events and remove or safely gate diagnostic output; preserve separate audit/receipt records; R2; **yes**. |
| Official image, Compose, persistent volumes and simple standalone install | NI | `docker-compose.yml` is empty; no Dockerfile; Java standalone launch documented in [deployment guide](docs/platform-deployment.md) | Build and pin supported image and one simple Compose profile, data/log volumes, configuration and stdout; R2; **yes**. Kubernetes/external log services not required. |
| TLS/JWT configuration, initial administrative setup and ontology/domain selection | PI | Server/Setup/Security and sample YAMLs exist; [deployment](docs/platform-deployment.md) | Release-ready config reference, safe bootstrap and image/Compose wiring; R2; **yes**. |
| Startup/shutdown, health/readiness and operational troubleshooting | PI | Coordinated Server shutdown qualified in AR6/AR8; no supported health/readiness endpoint or Compose | Minimal readiness probe and operator guide; R2; **yes**. |
| Backup/recovery and genuine physical-storage failure | INQ | Export/restore tools, five-profile logical recovery and cold restore; AR7/AR8 | Physical failure and supported recovery remain mandatory **NOT_RUN** under [ADR 0029](docs/adr/0029-immutable-acquisition-evidence.md); targeted fault/recovery rehearsal and instructions in R2; **yes**. |
| Practical Native/OpenAPI/MCP/A2A provider onboarding and discovery consumer examples | PI | [SDK guide](docs/provider-sdk.md), Native Java example, packaged four-origin fixtures and discovery probes | Extract minimal supported examples, errors/triage guidance and consumer quickstart; fix obsolete default `verify.py` instruction; R2; **yes**. |
| Apache-2.0 source license, contribution guidance | IQ | [LICENSE](LICENSE), [CONTRIBUTING](CONTRIBUTING.md) | No. |
| Third-party JAR and ontology licensing, NOTICE/attribution, vulnerability guidance | PI | [AR8 declared-license inventory](docs/analysis/evidence/ar-8-runtime-inventory.json), ontology pack license/notice files; no root NOTICE or `SECURITY.md` | Review actual distribution obligations and selected payloads, add required attributions and reporting guidance; R2; **yes**. Metadata is not a legal compatibility conclusion. |
| Versioned release artifacts, installation/quickstart/configuration/architecture/operations documentation | PI | Maven JARs, component specs and deployment guide; no public release bundle or quickstart | Produce pinned release bundle and concise end-to-end docs; R2; **yes**. |
| Independent demo and final release qualification | INQ | AR7/AR8 validate backend; no Studio/Compose/release artifacts yet | Final-artifact qualification and independent demonstration in R3; **yes**. |

## Critical path and release blockers

The required path is **R1 product surface → R2 operable distribution → R3
final release qualification → explicit maintainer release approval**. R1 and
R2 may be developed independently where their interfaces are stable; R3 uses
their final artifacts. The genuine blockers include the remaining Studio
work for catalog, private duplicate grouping, quality and D34 ontology
administration, persistent bounded application logging, official image/Compose
and operator setup, targeted physical-failure
recovery qualification, practical four-origin onboarding, release attribution
review, all four R2 SDKs, and final-artifact qualification/demo. The qualified backend semantic
engine, catalog, registration lifecycle and architecture are **not** release
implementation gaps.

| Phase | Objective and approved scope | Deliverables and acceptance | Qualification; release block |
| --- | --- | --- | --- |
| **R1 — Studio and operator workflow** | Deliver the free, internationalized Studio over existing Security, Catalog, Registry, Runtime, Explorer, Validation and Discovery services. Add only authenticated management transport, bounded Quality calculations and private duplicate grouping over existing catalog, publication, triage and lease facts. | A steward can create through governed `resolve`, revise canonical meaning and see related private proposals without merging their evidence; an independent authorized human can inspect the complete exact association, confirm/reject it and see publication; operators can inspect private Triage, providers, capabilities, leases, bounded lists and relevant status/history. Quality shows expected capability readiness, reuse, duplicate findings and operational coverage without invented universal thresholds. Access is grant-scoped; no ordinary manual import/mapping/publication. Keep policy provisioning file-based where appropriate. | Level 2 for each affected boundary and Level 3 on the completed Studio workflow; packaged browser/API, authorization, semantic isolation, negative cases and accessibility/i18n checks. **Blocking.** |
| **R2 — Operable open-source distribution** | Package the existing standalone Server and Studio for a simple supported Compose installation. Complete authorized application logging, minimal readiness, configuration, backup/recovery, examples, release documentation and R2.SDK.1–R2.SDK.4 below. | Pinned image(s), usable Compose, persistent data/log volumes and stdout; configurable log directory, file names, levels and safe defaults; structured timestamp, severity, logger, event, correlation, relevant provider/request IDs and exceptions; size/time rolling, compressed archive retention and total disk cap. Cover startup/shutdown, initialization, catalog, registration, qualification, triage, confirmation, publication, discovery and operational failures without noisy duplicates or secrets. Keep security audit and durable receipts distinct. Publish quickstart, config/TLS/JWT/bootstrap, four-origin provider and discovery examples, operations/recovery, dependency and ontology attribution/NOTICE as required, `SECURITY.md`, and versioned artifacts including the four SDKs. | Level 2 for changed logging/deployment/security and SDK paths; Level 3 on the packaged install, restart, HTTPS, log rollover/disk cap, independent consumer and **genuine physical failure/recovery**. Reuse unchanged AR7/AR8 scenarios. **Blocking.** |
| **R3 — Release candidate and independent demo** | Freeze one candidate and decide release readiness without new functionality. | Exact artifact/version inventory, reproducible install and configuration, end-to-end four-origin startup → association → independent confirmation → publication → authorized REST/MCP discovery, Studio workflow, backup/recovery and safe logs. Qualify all four SDKs against the packaged Karabakom server from clean consumer environments. Independent demo in an independent repository against release artifacts and documented limits. Resolve actual blockers, then seek explicit maintainer release approval. | Level 4 final release qualification, mandatory fresh final-artifact gates plus admissible accumulated evidence. No indiscriminate AR7.2 rerun. **Blocking.** |

### R2 SDK deliverables

The following are mandatory first-public-release deliverables in priority order. Retain the qualified Java Provider SDK without unnecessary redesign.

| Increment | Package and supported scope |
| --- | --- |
| **R2.SDK.1 — Python Consumer SDK** | Highest priority consumer package. |
| **R2.SDK.2 — Java Consumer SDK** | Java consumer package, independent of the existing provider lifecycle API. |
| **R2.SDK.3 — Python Provider SDK** | Provider-initiated startup registration, registration receipts and safe retries, runtime instance registration, heartbeats and deregistration under existing semantic governance and confirmation rules. |
| **R2.SDK.4 — TypeScript Consumer SDK** | TypeScript consumer package. |

Each consumer SDK supports authenticated semantic Discovery, Describe, structured capability and contract retrieval, typed request and response models, actionable errors and configurable timeouts. It preserves deterministic server-side ranking and uses standard TLS and authentication mechanisms. SDKs remain domain-agnostic and framework-independent at their core, with lightweight dependencies and no mandatory LLM, duplicate semantic matcher or duplicate authorization logic. They reuse supported server contracts and keep discovery separate from execution.

All three consumer SDKs must expose independent optional booleans
`requireInputSchema` and `requireOutputSchema` with omitted and false values
preserving default discovery. Test each direction and both together against
the [shared REST and MCP semantics](docs/semantic-discovery.md#request-and-evidence).
Model protocol-native optionality in typed contracts and onboarding examples.
MCP input is mandatory, MCP output is optional and A2A skill schemas are
optional. Preserve the difference between absent, explicitly empty and unknown
evidence. Retain the Native and OpenAPI profiles.

R2.SDK.3 and Java provider onboarding must demonstrate registration retry
idempotency. Reuse the attempt identity for exact retries, preserve independent
receipts for fresh attempts and surface conflicts. Where provider supplements
are supported, identical assertions contribute once. Changes follow governed
intake and cannot silently replace a decision. Document supported origins
and receipt compatibility, including duplicate rejection and remediation.

Each SDK includes a versioned distributable package, installation instructions, a quickstart, runnable examples, public API documentation, automated tests, authentication and error-handling examples, and compatibility documentation. Plan distribution through PyPI for Python, Maven Central for Java and npm for TypeScript. Actual external publication requires separate explicit maintainer authorization. R3 performs integrated qualification against the packaged server in clean consumer environments. All four SDKs block the first public release.

### Mandatory R3 qualification

On frozen release artifacts repeat the four-origin lifecycle, registration
and supplement retries, private historical exceptions, contextual validation
and REST/MCP discovery with all four declaration modes and restricted grants.
Qualify all four SDKs in clean environments. Exercise authenticated Web and
selected shipping desktop artifacts, including the actual Windows sign-in
flow. Retain Level 4 installation, recovery, logging, attribution, independent
demo and release approval gates.

Requalify Approvals after repeated cold starts under measured CPU and memory
limits, representative inventories and grants, reassessment, competing work
and bursts. Check exact authorized pages, the 2,000 ms deadline, work and
response bounds, admission, backoff, transaction cleanup, final snapshot
checks and recovery without partial results. The [R1.5 measurements](docs/analysis/r1-5-production-qualification.md#approvals-latency-and-recovery)
do not establish production capacity.

**Proposed R3 activity, subject to separate maintainer approval.** Qualify
Provider reads on a larger governed inventory using the release candidate.
Exercise more than two pages, selective searches and exact authorization.
Measure end-to-end latency and work headroom, and verify explicit bounded
failures without partial rows or cursors. The accepted 17-provider fixture's
first page used 9,515 of 10,000 work units, leaving 485 (4.85%). Larger
inventories can hit a bound. Preserve the 2,000 ms internal deadline, 16
default and 64 maximum page size, and 256 KiB response bound under D33.
The R1.3.E decision removes generalized work-unit rejection for Studio Provider
consultation after resource-safety qualification; work remains diagnostic.
See the [measured qualification record](docs/analysis/r1-3-c-registry-providers-studio-qualification.md#d33-continuation-2026-12-16).

Optional first-release improvements are limited to changes that measurably
improve clarity without delaying R1–R3: extra Studio presentation polish and
nonessential example variants. They are not acceptance gates. Post-release:
generated clarification and approved-mapping
reuse that failed historical qualification; Step 24.9 continuous source sync;
Step 25 optional AI assistance; fully automatic semantic confirmation;
advanced external-provider lifecycle, ranking, broad framework certification,
SDK languages/protocols beyond R2.SDK.1–R2.SDK.4 and distributed HA. No speculative
dashboard, unapproved visualization subsystem or new architecture is in the release path.

## Proposed R1 execution and approval boundary

Each screen or coherent increment proceeds in this order: backend capability
assessment; functional specification; screen layout and visual design; user
interactions and workflow; security and governance assessment; **explicit
maintainer approval**; implementation; impact-based testing and qualification;
review and maintainer acceptance. Codex may resolve ordinary implementation,
defects, testing and documentation inside the approved increment. It must not
start the next screen or materially expand scope without approval. Screens can
combine related functions where this preserves a clear responsibility; the
twenty-area inventory is not a mandate for twenty screens.

| Increment, sequential proposal | Boundary for individual design and approval |
| --- | --- |
| R1.0 Flutter Foundation and Design System | Authorized and implemented in `frontend/`: Flutter/Dart project, Material 3 light theme, English `gen_l10n`, startup surface, tests and build assessment. REST client, authentication and session model remain for later separately approved increments. |
| R1.1 Login and secure administration | [R1.1.B assessment](docs/analysis/r1-1-b-authentication-assessment.md) is accepted. R1.1.C Local Administrator is accepted at `5cbdf9775f824fab8dc583d450c40513fd96d0f3`. R1.1.D is accepted at `fd9b9f11a8523964cb7a4de8a2cdad3e36e9ccde` within its documented scope. R1.1.E implements the first Flutter Login with Material 3, approved K logo, SSO PKCE, Local Administrator, bootstrap guidance, a single desktop server origin and optional Web serving. Its [technical closure](docs/analysis/r1-1-e-login-qualification.md) is accepted within its demonstrated scope at `cbcec32a5e9b8229585852dd32c2e42496a622cc`. Identity Provider administration remains deferred. |
| R1.2 Application Shell, Navigation and Internationalization | Corrected shell technically qualified within its [documented scope](docs/analysis/r1-2-application-shell-qualification.md), formally accepted by the maintainer at `9f642f9c841764afce10c7cd6931b0406ba1222f`. One Registry sidebar entry serves locally granted ordinary users; R1.10.A.2 replaces the original Local Administrator pending destination. Registry subviews require separate design approval. R1.5 supersedes the original language selector guidance. UI languages are independent of English-3 matching. |
| R1.10.A Identity Provider Administration (early administration increment) | Approved ahead of Registry. R1.10.A.1 backend scope is accepted at `af12f204a0d9c2cc6058e03aaf974dd0dda23908`. R1.10.A.2 implements the separately approved Studio workspace; its visual design is accepted by the maintainer. R1.10.A.3 [qualification](docs/analysis/r1-10-a-3-identity-provider-integration-qualification.md) covers live trusted discovery, pending concurrency, offline activation safety and Web/Windows integration. Full R1.10.A is formally accepted at `b9f5d51a04290bc40c9a19b85bf570b14e93f58b`. |
| R1.10.B Users & Roles | **PASS; formally accepted by the maintainer within its qualified scope.** R1.10.B.1 backend qualification was accepted at `e835ff94846f3a62e958a6021a65fdcc240240f2`. B.1 implements persistent accounts, fixed roles, protected REST, separated managed and migrated jurisdictions, transactional audit and Local Administrator ALL for Registry and Discovery. R1.10.B.2 implements the [Studio Users & Roles workspace](docs/analysis/r1-10-b-2-users-roles-studio-qualification.md), pending/disabled access presentation and backend-authoritative administrator navigation. R1.10.B.3 [integrated qualification](docs/analysis/r1-10-b-3-users-roles-integrated-qualification.md) records accepted responsive layouts; maintainer-observed live Web and Windows account workflows; and passed packaged REST account transitions, populated Native exact-resource filtering and immediate revocation, nonempty legacy migration and protected revocation, durable audit and real administrator idle expiry. Existing release-level and scalability limitations remain. |
| R1.3.A Registry and Providers backend assessment | **Formally accepted**, including D01–D25. The [accepted assessment and REST contract](docs/analysis/r1-3-a-registry-providers-backend-assessment.md) authorizes R1.3.B. |
| R1.3.B Required backend implementation and qualification | **Accepted within the approved scope and documented exceptions (D27–D30).** Targeted Level 2 qualification passed positive Banking module attribution through the packaged HTTPS Providers API, exact edition reference, filtering, and catalog authorization; retained Insurance and Manufacturing and the shared-FIBO combined case also passed. The authentic original format-2 OpenAPI archive and near-ceiling serialized HTTPS body are accepted limitations. An independently published successor in a different sector edition remains an explicit **R3 final release qualification** scenario; the previously qualified historical edition transfer, immutable semantic references and withdrawal history are preserved. See the [R1.3.B qualification record](docs/analysis/r1-3-b-registry-providers-backend-qualification.md). |
| R1.3.C Registry entry page and Providers workspace | **Formally accepted by the maintainer within the documented qualification scope** at `6b4911c9abfabae7a73c5fa9893646f87be88913`. The maintainer completed visual verification and accepted the Studio interface. The governed 17-provider HTTPS fixture passed 16+1 paging, including an exact match beyond the first unfiltered page. Release Web paging and filter reset, ordinary Windows SSO and the technical results for D32/D33 are recorded in the [R1.3.C qualification record](docs/analysis/r1-3-c-registry-providers-studio-qualification.md). Larger-inventory performance and the unobserved timing of a publication change between capture and the final head check remain limitations. |
| R1.3.D Provider Detail | **D35 design and D36.B human-readable presentation approved.** The [R1.4 Provider Detail refinement](docs/studio-design-conventions.md#provider-detail-in-r14) supersedes the earlier five-tab navigation. The original implementation is recorded in the [R1.3.D qualification](docs/analysis/r1-3-d-provider-detail-qualification.md); descriptive REST, governed evidence and the redesigned five sections are recorded in the [D36.B qualification and visual walkthrough](docs/analysis/d36-b-implementation-qualification.md). Maintainer visual acceptance was granted with D40. |
| D36 Human-readable Semantic Presentation | **Approved permanent product and Studio design principle:** Karabakom is a semantic registry, not an RDF browser. Human-readable first, machine-readable on demand. Prefer functional meaning, business terminology, authoritative labels and definitions, understandable relationships and operational information; retain exact identifiers, evidence, revision pins and provenance in expandable technical details. D37 authorized descriptive REST projection, D38 supported MCP metadata handling and D39 revision-bound history were approved for D36.B on 16 December 2026. Apply the principle to all Studio workspaces without weakening semantic precision, authorization or history. [D36 assessment](docs/analysis/d36-semantic-metadata-assessment.md) and [D36.B contract](docs/provider-detail-descriptive-contract.md) govern the current implementation. R1.3.D visual acceptance was granted with D40; R1.3.E subsequently closed. |
| D40 Functional-first Registry | **D40 — ACCEPTED WITH MAINTAINER EXCEPTION (D46); R1.3.D visual acceptance granted.** Registry must answer what each provider does, which operations, tools or skills it offers, what information it exchanges, what that information means and what changed over time. Use authoritative business descriptions first, progressive disclosure and domain-agnostic, protocol-independent presentation. Keep exact machine references in collapsed technical details and Semantic Explorer as the ontology exploration surface. Reuse the governed four-origin lifecycle and normalized contract; do not introduce a parallel catalog or provider execution. [Studio conventions](docs/studio-design-conventions.md) own presentation details. D43 independent related-distinct activation, D44 optional governed property kind/domain/range, and D45 explicit supersession versus concurrent publication are qualified under [D40 consolidation](docs/analysis/d40-consolidation-qualification.md). The accepted `PROVIDER_READ_LIMIT` exception applies solely to D40 closure; the first-release blocker required D46 assessment and separately approved remediation. See the subsequent D46 and R1.3.E closures. D34 remains separate. |
| D46 Registry Read Scalability & Performance Remediation | **D46 — PASS; accepted 18 December 2026.** The maintainer accepted the Alternative D architectural direction after the 832-capability experiment and authorized D46.A Registry/Persistence, D46.B REST/Flutter and D46.C integrated qualification. [ADR 0033](docs/adr/0033-studio-bounded-read-architecture.md) records the permanent lightweight, on-demand, authorization-aware, persistence-paged and revision-consistent Studio read principles. The maintainer separately approved the provider-scoped capability [ordering chain](docs/analysis/d46-logical-order-access-decision.md), chronological [history chain](docs/analysis/d46-history-order-access-decision.md), and offering-scoped [contract and mapping section chain](docs/analysis/d46-nested-section-access-decision.md). The [experiment](docs/analysis/d46-bounded-selection-experiment.md) remains reference evidence: physical ordering had 134 logical inversions, sparse filtering and provider-wide history reached the limit. Production ordering, history and same-asset multi-offering runtime paging passed focused checks. The 1,000-capability target stays waived. The [production qualification record](docs/analysis/d46-production-qualification.md) records the governed 17-contract/51-mapping single-offering oracle, sparse authorized refill on the 832 fixture, affected recovery and field-owner denial, fresh reactor, independent review, package build and authenticated Studio Web evidence. R1.3.E subsequently removed the generalized 10,000-unit rejection for Studio Provider consultation and preserved the 2,000 ms and 256 KiB bounds. No public release is authorized. |
| D47 Studio Usability & Semantic Experience | **D47 — PASS; D47.A–F formally accepted 18 December 2026.** The maintainer accepted the corrected Runtime Instances rendering and the final visual design, navigation, layout, five provider sections, technical disclosures and internationalization after reviewing the nine authenticated production screenshots, [approved prototype](docs/analysis/d47-studio-prototype.html), [qualification](docs/analysis/d47-studio-implementation-qualification.md) and documented deviations. The identifier fallback, unavailable authoritative descriptions and versions, and bounded-read presentation constraints are accepted for D47. Preserve [ADR 0033](docs/adr/0033-studio-bounded-read-architecture.md), the permanent [Studio design principle](docs/studio-design-conventions.md#permanent-d47-design-principle), authorization and semantic precision. No UI redesign, subsequent roadmap implementation or public release is authorized by this acceptance. |
| R1.3.E Integrated Web and Desktop qualification | **PASS; formally accepted by the maintainer on 19 December 2026.** The maintainer completed personal visual and functional evaluation of the persistent Manufacturing demonstration and accepted the Studio Web and Windows Desktop implementation. [R1.3.E qualification](docs/analysis/r1-3-e-resource-safety-qualification.md) records resource safety, authorization, deadline and transaction cleanup, response bounds and the qualified Manufacturing matrix. The generalized 10,000-unit rejection is removed only for Studio Provider consultation. D46 and D47 historical evidence remains intact. Further memory allocation and TDB2 transaction optimization are future performance improvements, not acceptance conditions. |
| R1.4 Approvals and Provider Detail | **PASS.** On 20 December 2026 the maintainer personally reviewed the deployed Manufacturing Studio and accepted the visual design and functionality as delivered. [Capabilities contains Contract and Semantic View](docs/studio-design-conventions.md#provider-detail-in-r14). Instances and History open independently at provider scope. See the [final acceptance](docs/analysis/r1-4-production-qualification.md#final-maintainer-acceptance) and [cross-screen assessment](docs/analysis/r1-4-cross-screen-assessment.md). [Projection equivalence](docs/adr/0033-studio-bounded-read-architecture.md#decision) applies permanently. Public release remains unauthorized. [Assessment](docs/analysis/r1-4-approvals-assessment.md), [prototype](docs/analysis/r1-4-approvals-prototype.html), [ADR 0034](docs/adr/0034-registration-decisions.md) and [qualification](docs/analysis/r1-4-production-qualification.md). Independent revision-bound confirmation or rejection of the complete association, explicit provider version intent, automatic governed publication and differential review against a provider-pinned publication or rejection. |
| R1.5 Exception Triage and Validation | **PASS WITH DOCUMENTED LIMITATIONS.** [Maintainer acceptance](docs/analysis/r1-5-acceptance-verification.md) on 21 December 2026. Implementation authorized on 20 December 2026. [Assessment](docs/analysis/r1-5-triage-validation-assessment.md) and [qualification](docs/analysis/r1-5-production-qualification.md). Triage visual design approved. Contextual validation replaces the duplicate Tools destination. Incomplete, ambiguous or contradictory associations stay private before Approvals. Provider developers correct authoritative contracts upstream for all four origins. Human MCP supplementation is deferred. Catalog stewards create missing concepts or enrich definitions and synonyms through Semantic Editor. Repeat automatic qualification against authorized catalog and dependencies. Keep human rejection separate. No manual overrides. Preserve canonical identity, uniqueness, deterministic matching and cross-provider reuse. See [ADR 0034](docs/adr/0034-registration-decisions.md). |
| D34 Administrative Ontology Management (before R1.6) | First-release **Administration → Ontologies** workspace, exclusively for the Local Administrator. Functional scope accepted. Dedicated technical assessment and separate implementation approval required. |
| R1.6 Enterprise Semantic Catalog and Semantic Editor | Governed catalog browsing and creation through `resolve`, plus supported revision/stewardship operations with namespace, exact-head and validation controls. Detailed graphical authoring requires its own approved design. |
| R1.7 Semantic Explorer | Separate read-only menu entry; bounded relationship exploration with graphical layout changes local to the view. Share graph presentation with Editor where justified. |
| R1.8 Semantic Quality | Separate future semantic catalog quality increment. Expected capability coverage, readiness, reuse, duplicate findings, operational coverage and bounded private proposal grouping using existing evidence. |
| R1.9 Discovery Lab and SPARQL Console decision | Simple authorized discovery request/results. Console is conditional on an approved bounded read-only access contract and is not an implicit arbitrary query endpoint. |
| R1.10 System Health, Administration, Users and Roles, Policies, Audit Trail | Coherent operator views for status, relevant decision history and effective configuration; editing of users/policies requires an explicit provisioning contract decision. No unnecessary dashboard. |
| R1.11 Integrated Studio qualification | Complete accepted screens across web and selected desktop artifacts, authorization and negative cases, accessibility, localization, semantic isolation and packaged workflow. |

**D47 follow-up backlog (non-blocking; no implementation authorization):** Evaluate explicit authoritative provider `displayName` and description metadata during automatic registration. Investigate “Unnamed resource” business labels, separating missing source data from projection limitations. Evaluate minor responsive improvements to Runtime Instances table column sizing. These items do not reopen D47; each requires its own applicable scope and approval before implementation.

Studio uses only HTTPS/JSON REST for Web and desktop. Prefer optional same-origin
`/studio/` static serving on the existing JDK REST listener, with `/api/v1/`
isolation and safe fallback, cache, CSP and MIME behavior. Preserve the separate
Jetty MCP listener. Studio Web must be independently disabled per instance;
headless backend startup and backend-only builds cannot depend on Flutter assets.
Future Raft membership and roles cannot depend on Studio enablement. These are
deployment requirements, not an authorization to implement the serving path.
Desktop supports Windows, Linux and macOS from
the shared codebase; the exact installer/artifact set that gates the first
release remains for the maintainer. Keep frontend-specific source, assets,
translations and tests in `frontend/`; no React/TypeScript path, second backend,
semantic matcher, catalog or publication workflow.

Registry is the initial authenticated screen whenever the backend authorizes it,
including for the initialized Local Administrator. It is the first available
sidebar entry and has no sidebar children. Its three main tabs are Providers
(initial), Approvals and Triage. Capabilities is part of Provider Details.
Show Approvals and Triage counts only when the authorized backend supplies them.
In restricted bootstrap, the Local Administrator continues to use Identity
Provider administration. Preserve backend-authoritative navigation and
pending and disabled account presentation.

The approved first-release navigation follows this order.

- Registry
- Tools
  - Semantic Editor
  - Semantic Explorer
  - Semantic Quality
- Playground
  - Discovery Lab
  - SPARQL Console
- System Health
- Administration
  - Identity Provider
  - Users & Roles
  - Ontologies
  - Policies
  - Audit Trail

Preserve the [approved login and Enterprise Compact header](docs/studio-design-conventions.md),
original logo, pagination and green/orange/red/gray lease indicators. Keep the
language menu with English as the only supported locale. Validation results
belong to the selected publication, proposal or private exception.
One screen has one clear responsibility. Use shared visual
components, consistent terminology and progressive disclosure. Separate
ordinary operations from advanced tools. Favor standard Flutter components
and minimal dependencies. Semantic Explorer and Semantic Editor remain distinct
menu entries: Explorer cannot mutate definitions, and dragging a node only
changes its visual position; Editor submits only governed backend operations.

Every Studio table fills the available width of its parent content container.
Tables expand and contract with the parent and when detail panels open or
close, with readable minimum column widths, aligned headers and cells, and
horizontal scrolling only when necessary. Preserve narrow layouts and let
filter controls wrap with approximately 16 logical pixels between controls,
following the R1.10.B Users & Roles conventions.

### D34 Administrative Ontology Management

The maintainer approved a dedicated **Ontologies** workspace under
**Administration** for the first release, sequenced before Semantic Editor
implementation. Access is exclusive to the Local Administrator. Keep this
workspace separate from Semantic Editor and its governed authoring workflow.

The workspace manages installed **Native**, **Standard** and **Enterprise**
ontologies. Native is mandatory and cannot be removed. The Local Administrator
can import enterprise-owned ontologies, including modular ontologies with
dependencies. Support installations with Native and enterprise-imported
ontologies alone. Sector standards are optional.

Keep explicit versions and provenance. Validate candidates before governed
activation, control upgrades and retirement, and preserve historical semantic
references to the editions they originally used. Make activated ontologies
available to the existing semantic engine.

A dedicated technical assessment must precede implementation approval. Start
with [Setup's local installation, import closure, provenance and composition lock](docs/domain-setup.md)
and assess reuse of existing edition management and engine loading. The
assessment must establish the supported import sources and dependency
resolution, activation timing, and recovery behavior. Runtime activation,
unrestricted remote imports, automatic dependency downloads and any specific
rollback mechanism remain outside the approved functional decision.

The [reconciliation](docs/analysis/ar-9-1-studio-reconciliation.md) details
actual backend gaps and unresolved design choices. No executable graph proof
of concept or later screen is authorized by R1.0.

## Qualification and decision boundary

The [testing strategy](docs/engineering/testing-strategy.md) permanently uses
Level 1 ordinary regression, Level 2 targeted qualification, Level 3 milestone
qualification and Level 4 final release qualification. For significant work,
classify prior evidence **AFFECTED**, **UNAFFECTED**, **UNCERTAIN** or
**PREVIOUSLY UNQUALIFIED** against changed code, execution paths, semantic
contracts, security/governance controls, fixtures and assertions. Rerun the
first, third and fourth groups plus explicit fresh gates; reuse the second
with an input/artifact/environment comparison. Preserve coverage and
meaningful assertions. Reduce repeated installation and ontology setup only
where justified; no qualification infrastructure project is a prerequisite.

R1.2 is accepted within its demonstrated scope. The approved Identity Provider administration work precedes Registry implementation; its backend and Studio checkpoints require separate qualification and acceptance. Users & Roles and effective authorization, Registry and provider details, and remaining operational and semantic screens follow their approved boundaries. Every screen requires separate functional and visual approval. Identity Provider administration requires separate screen approval. R1 is a sequence of
individually approved increments, not an unrestricted frontend task. Retain R2
as the operable distribution work and R3 as the release gate under ADR 0032.
The accepted roadmap includes a free Studio and simple Compose profile.
Routine UI details, logging backend selection after
dependency inspection, and exact packaging commands belong to implementation,
not another architecture decision. The first public release itself requires
a later explicit maintainer decision. Step 24 does not resume.
