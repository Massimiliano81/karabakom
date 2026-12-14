# Proposed first-public-release roadmap

**PROPOSED — AWAITING MAINTAINER APPROVAL.** AR.8 is formally accepted at
`981dd1c45282fbdba6a0f6a9fbaf29480289bf4f`; AR.9 is authorized for
reconciliation and planning only. No phase below is authorized for
implementation. The old Step 24 sequence stays suspended. This proposal
uses the qualified [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md)
architecture as its baseline. Its purpose is the first public release of the
Apache-2.0, domain-agnostic Enterprise Semantic Registry, with agent-first
deterministic discovery and a separate provider execution boundary. The core
requires no LLM.

**AR.9 planning disposition: PASS, ready for maintainer roadmap review.**
Independent critical review found and prompted corrections to Quality scope,
private proposal consolidation, logging acceptance and optional Studio views.
No functional implementation or executable qualification ran in AR.9.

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
| Enterprise authoring of OWL classes, SKOS concepts and abstract capabilities, including provider-free definitions | IQ | `EnterpriseSemanticCatalog.author/resolve`, Registry; [catalog contract](docs/enterprise-semantic-catalog.md), catalog and uniqueness tests in AR8 reactor | Trusted service exists; Studio transport/UI gap is separately listed; no backend blocker. |
| Namespace ownership, authorization, exact canonical identity, semantic uniqueness and equivalent-concept stewardship | IQ | `EnterpriseSemanticCatalog.resolve/resolveCanonical`, `CapabilityUniquenessTest`, `CanonicalResolutionTest`; [catalog contract](docs/enterprise-semantic-catalog.md), AR7/AR8 | Governed decisions are bounded human judgments, not proof of universal equivalence; no new engine or Step 24.14.3 replay. |
| Historical Step 24.14.3 private proposal consolidation | PI | Canonical `resolve`, private triage and governed publication prevent duplicate active identities; [current catalog contract](docs/enterprise-semantic-catalog.md) explicitly leaves private proposal consolidation outside its qualified increment | No cross-provider private proposal grouping or shared steward decision is demonstrated. Add bounded duplicate grouping and exact-proposal resolution through existing catalog/triage in R1, without a second matcher or new publication path; **yes**. |
| Immutable editions/revisions, provenance, historical references, governed evolution and private/published separation | IQ | Catalog and TDB2 snapshots, exact graph pins, Registry; [catalog contract](docs/enterprise-semantic-catalog.md), AR7/AR8 | Existing accepted limits stay scoped; no. |
| Native, REST/OpenAPI, MCP and A2A provider-initiated registration and secure acquisition | IQ | Provider SDK, Integration, Registry, Server; [registration](docs/registration-api.md), AR7 four-origin packaged scenarios/AR8 | No additional protocol or SDK language; no. |
| Automatic technical, security, governance and semantic qualification; canonical association proposal | IQ | `SemanticRegistry`, normalized technical contract, Engine; [registry](docs/semantic-registry.md), AR7/AR8 | One existing qualifier; no. |
| Independent authorized human confirmation, automatic governed publication, exact-revision reuse and material-change requalification | IQ | Registry confirmation/publication journal and Server route; [registry](docs/semantic-registry.md), AR7/AR8 | No manual publication workflow; no. |
| Private Exception Triage, pending-confirmation distinction and correction/reassessment | PI | Durable private state, scoped registry detail, corrected submission/supplement requalification; [registration](docs/registration-api.md), AR7 | No unified operator list/diagnostic and correction experience for Studio; qualify scoped transport/UI in R1; **yes**. |
| Semantic Quality, expected capability, reuse and operational coverage | NI | Catalog, publication and lease facts exist; approved historical Step 24.14.7 scope in the former roadmap and [product decision](docs/adr/0031-unified-enterprise-catalog-and-automatic-governance.md) | No quality service or view. Add bounded readiness, reuse, duplicate and operational coverage over existing facts, counting a capability once; R1; **yes**. |
| Unified published catalog, authorized semantic discovery, REST/MCP parity, no execution by Registry | IQ | Registry Discovery, Server REST/MCP; [discovery](docs/semantic-discovery.md), AR7/AR8 | No. Native lease evidence remains distinct from publication. |
| Provider lease status and operational availability distinction | IQ | Runtime Registry and Discovery; [runtime](docs/runtime-registry.md), AR7/AR8 | Studio display gap below; no backend blocker. |
| Native Java Provider SDK, startup receipt/retry and credential isolation | IQ | `libraries/karabakom-provider-sdk`, [SDK contract](docs/provider-sdk.md), SDK tests/packaged AR7/AR8 | Release onboarding examples and stale documentation remain; no SDK rewrite. |
| Enterprise catalog management through Studio | NI | Internal catalog service exists; `frontend/` empty, no catalog HTTP route | Expose existing service under authentication/grants and implement steward UI; R1; **yes**. |
| Studio authentication and role-sensitive Registry, Providers and Capabilities views | NI | Security, Registry and Server backend exist; `frontend/` empty | Free Studio app and narrowly scoped management reads/actions; R1; **yes**. |
| Studio Approvals, complete association confirmation and Exception Triage | NI | Registry confirmation route and private evidence exist; no Studio | Exact-revision review, independent user identity, diagnostic/correction and status views; R1; **yes**. |
| Studio validation findings and concept context for stewardship/confirmation | NI | Engine exploration and validation endpoints exist; no Studio; [ADR 0024](docs/adr/0024-semantic-exploration.md) and [ADR 0018](docs/adr/0018-explicit-validation-compositions.md) permit these views | Show the exact, bounded authorized evidence needed for a decision; R1; **yes**. A separate Semantic Explorer screen is optional. |
| Separate Studio Discovery Lab | PR | Discovery API exists; no Studio | An interactive lab layout is not separately approved as a release gate. The R1 workflow needs a simple authorized discovery check, not a new visualization subsystem; no. |
| Studio Semantic Quality | NI | No quality backend or Studio | Minimal coverage/readiness view above; R1; **yes**. |
| Studio operator status and provider lease display | PI | Runtime lease/status primitives exist; no Studio or supported readiness surface | Minimal status/lease view for the approved operating model; R1/R2; **yes**. A separate System Health dashboard is optional. |
| Studio Administration, Users and Roles, Policies and Audit Trail | PI | Configuration, JWT grants and audit records exist; no Studio | R1 needs role-aware controls and relevant decision history. File-based user/policy provisioning may remain the supported write path. Separate management screens and policy editing are optional; **yes** only for the minimal authorized operator workflow. |
| Studio internationalization, language choice, pagination and operational usability | NI | `frontend/` empty; Registry listing has bounded pagination | Free accessible UI with language selection and readable bounded lists; R1; **yes**. English-only automatic matching remains unchanged. |
| Studio SPARQL Console | PR | Engine has scoped SPARQL; no Studio | No approved need for arbitrary operator query UI at launch; preserve engine API; no. |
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
their final artifacts. The genuine blockers are the missing free Studio and
its narrow catalog/triage/private-duplicate/quality surface, persistent bounded application
logging, official image/Compose and operator setup, targeted physical-failure
recovery qualification, practical four-origin onboarding, release attribution
review, and final-artifact qualification/demo. The qualified backend semantic
engine, catalog, registration lifecycle and architecture are **not** release
implementation gaps.

| Phase | Objective and approved scope | Deliverables and acceptance | Qualification; release block |
| --- | --- | --- | --- |
| **R1 — Studio and operator workflow** | Deliver the free, internationalized Studio over existing Security, Catalog, Registry, Runtime, Explorer, Validation and Discovery services. Add only authenticated management transport, bounded Quality calculations and private duplicate grouping over existing catalog, publication, triage and lease facts. | A steward can author/revise/resolve canonical meaning and see related private proposals without merging their evidence; an independent authorized human can inspect the complete exact association, confirm/reject it and see publication; operators can inspect private Triage, providers, capabilities, leases, bounded lists and relevant status/history. Quality shows expected capability readiness, reuse, duplicate findings and operational coverage without invented universal thresholds. Access is grant-scoped; no ordinary manual import/mapping/publication. Keep policy provisioning file-based where appropriate. | Level 2 for each affected boundary and Level 3 on the completed Studio workflow; packaged browser/API, authorization, semantic isolation, negative cases and accessibility/i18n checks. **Blocking.** |
| **R2 — Operable open-source distribution** | Package the existing standalone Server and Studio for a simple supported Compose installation. Complete authorized application logging, minimal readiness, configuration, backup/recovery, examples and release documentation. | Pinned image(s), usable Compose, persistent data/log volumes and stdout; configurable log directory, file names, levels and safe defaults; structured timestamp, severity, logger, event, correlation, relevant provider/request IDs and exceptions; size/time rolling, compressed archive retention and total disk cap. Cover startup/shutdown, initialization, catalog, registration, qualification, triage, confirmation, publication, discovery and operational failures without noisy duplicates or secrets. Keep security audit and durable receipts distinct. Publish quickstart, config/TLS/JWT/bootstrap, four-origin provider and discovery examples, operations/recovery, dependency and ontology attribution/NOTICE as required, `SECURITY.md`, and versioned artifacts. | Level 2 for changed logging/deployment/security paths; Level 3 on the packaged install, restart, HTTPS, log rollover/disk cap, independent consumer and **genuine physical failure/recovery**. Reuse unchanged AR7/AR8 scenarios. **Blocking.** |
| **R3 — Release candidate and independent demo** | Freeze one candidate and decide release readiness without new functionality. | Exact artifact/version inventory, reproducible install and configuration, end-to-end four-origin startup → association → independent confirmation → publication → authorized REST/MCP discovery, Studio workflow, backup/recovery and safe logs. Independent demo in an independent repository against release artifacts and documented limits. Resolve actual blockers, then seek explicit maintainer release approval. | Level 4 final release qualification, mandatory fresh final-artifact gates plus admissible accumulated evidence. No indiscriminate AR7.2 rerun. **Blocking.** |

Optional first-release improvements are limited to changes that measurably
improve clarity without delaying R1–R3: extra Studio presentation polish and
nonessential example variants. They are not acceptance gates. Post-release:
separate Studio dashboards, Semantic Explorer screen, Discovery Lab and arbitrary SPARQL Console;
generated clarification and approved-mapping
reuse that failed historical qualification; Step 24.9 continuous source sync;
Step 25 optional AI assistance; fully automatic semantic confirmation;
advanced external-provider lifecycle, ranking, broad framework certification,
additional SDK languages/protocols and distributed HA. No speculative
dashboard, visualization or new architecture is in the release path.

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

The only required maintainer decision now is **approval or revision of this
proposed R1–R3 release scope and phase authorization**. The recommendation is
to approve R1 and R2 as the minimum release work, retain R3 as the release
gate, and authorize each implementation phase separately under ADR 0032.
Approval commits to a free Studio and simple Compose profile; rejection or
scope reduction would leave an explicitly approved first-release product
requirement unmet. Routine UI details, logging backend selection after
dependency inspection, and exact packaging commands belong to implementation,
not another architecture decision. The first public release itself requires
a later explicit maintainer decision. Step 24 does not resume.
