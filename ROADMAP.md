# Accepted first-public-release roadmap

## Manufacturing demo before R3

**26 December 2026 · DEMO.4 and DEMO.6 accepted with recorded limitations. DEMO.5 and DEMO.7 in review.**

| Step | Scope | State |
| --- | --- | --- |
| DEMO.1 | Audit contracts, terminology and artificial queue entries | Complete |
| DEMO.2 | [Separate showcase sources](demo/manufacturing/README.md), align diagnostic handoffs, required fields and work order revisions | Accepted with limitations |
| DEMO.3 | [Offline manufacturing scenarios](demo/manufacturing/README.md#explore-the-snapshot) across three plants, six lines and twelve machines | Accepted with limitations |
| DEMO.4 | [Two pending approvals and three blocked operations](demo/manufacturing/README.md#review-a-maintenance-update) in one proposed maintenance revision | Accepted with limitations |
| DEMO.5 | [Verify four providers and live discovery over HTTPS](demo/manufacturing/README.md#live-discovery) | In review |
| DEMO.6 | [Open Semantic Explorer and Statistics to authorized Studio users](docs/provider-security.md#studio-read-permissions) | Accepted with limitations |
| DEMO.7 | [Integrated Discovery Lab and provider checks](tests/studio_demo/README.md#studio-checks-after-publication) | In review |

DEMO.7 covers an isolated HTTPS installation and Flutter tests. Verify the
[deployed demo](demo/manufacturing/README.md#verify-studio-access) with its
actual issuer, proxy and user before closing the reported provider 404.

Select the [showcase profile](tests/studio_demo/README.md#showcase) explicitly.
Historical tests retain their original data. No existing registry is migrated.
Human Web and Windows checks, distribution rights, independent review and
local Docker and hardware checks remain open. R3 has not started.

## Keycloak sign-in before R3

**26 December 2026 · Studio branding for demo SSO in review.**
The [theme](tests/keycloak/README.md#studio-login-theme) uses the Studio
mark, a static network graphic and English and Italian labels. The demo
realm selects it at first import. [Existing realms](docs/platform-deployment.md#keycloak-login-theme)
require a one-time selection. Client grants, redirects, Studio local login
and Keycloak form templates are unchanged.

The realm delta, Compose YAML, logo and SVG passed local checks. A Chromium
fixture using representative login markup and the parent login stylesheet
passed six sizes in each language, including an error message. Docker,
PowerShell and live Keycloak were unavailable. Verify both SSO clients
during the paired Web and Windows walkthrough. R3 remains on hold.

## Studio navigation and permissions

**26 December 2026 · Design approved at `9533ffe9`. Flutter implementation in review.**

Download [studio-navigation.html](docs/analysis/studio-navigation.html) and
open it locally. Compare Current and Proposed, expand a role and switch
between the three sample profiles. The comparison bar and simulated
accounts are prototype controls only. Other destinations are previews.
Current in the prototype models the prior hierarchy and inline permission lists.

- Place Discovery Lab directly in navigation and Explorer before Editor.
  Omit unavailable destinations, empty groups and the inactive Audit Trail
  link. Preserve audit recording, all working routes and separate checks.
- In Users and Roles and Identity Provider show the administrator role
  with expandable operations. Keep descriptions and assignment status
  visible for all six roles. Retain the reserved ALL role. DEMO.6 supersedes the prototype for Auditor,
  which now reads concepts and aggregate statistics. Counts refer to role operations before
  resource restrictions. An unavailable list must remain distinct from zero.
- Use the existing [shell](frontend/lib/app/application_shell.dart) and
  [role catalog](frontend/lib/app/users_roles_screen.dart) for the approved interface.
  Continue to use the live session and server permissions. Never derive
  access from the sample profiles. Preserve bootstrap, unsaved edits,
  session clearing, resource scopes and independent approval controls.

Prototype only. Local Chromium checks covered Italian and
English, both variants and three example profiles at 320, 390, 800 and
1366 pixels. Checked keyboard disclosure, mobile menu dismissal, role
counts, destination selection and horizontal fit. No network calls.
These prototype checks do not qualify the live workflows.

### Flutter implementation

Studio uses the session and role catalog already returned by the server.
Opening a permission list makes no request. The collapsed sidebar opens
the selected group, including after a language change. Switching screens
or signing out asks before discarding role, resource or identity drafts.
Session teardown remains authoritative. See [Studio guidance](frontend/README.md#r110b2-users--roles).

Flutter 3.44.8 analysis and release Web build passed with local assets
and the existing CupertinoIcons warning. An earlier analyzer invocation
reported a shutdown exception after its clean result. The repeat exited
successfully. Both locales have all 1,132 message keys. The full Flutter
run remains **NOT PASS** with 207 passes and four visual failures in
Registry, Login, pending access and Users & Roles. The menu and roles
changes affect the comparisons. Reference images remain unchanged.
A separate copy with identical application sources and the same lockfile
passed 17 targeted functional tests, including the final added identity
draft cancellation and discard checks. Only the screenshot comparisons
in the Users & Roles scenario were omitted in that separate run.

Next complete the [paired human review](#final-studio-readability-review-before-release)
on Web and Windows, including the authorized reviewer and outstanding
visual checks. Keep the independent review, local Docker and hardware
checks and redistribution decisions open. R3 has not started.

## Studio language and declaration fixes before R3

**25 December 2026 · In review.** [Studio checks](docs/analysis/studio-pre-r3-readability.md#language-and-declaration-follow-up)
cover OpenAPI field names, English and Italian login, message coverage
and the explanation for Local Administrators when Triage is empty.
Permissions, matching and publication are unchanged.

The approved menu and permission display are tracked above.
Keep the paired human Web and Windows walkthrough, authorized reviewer
session, visual comparisons, independent review, local Docker and hardware
checks and redistribution decisions open. R3 has not started.

## Studio review before R3

**25 December 2026 · Offline text and approval pagination fixes in review.**
The [initial findings](docs/analysis/studio-pre-r3-readability.md) and
[follow-up](docs/analysis/studio-pre-r3-readability.md#offline-and-approval-follow-up)
record a fresh Web login without external fonts and two complete traversals
of the 97 pending reviews, in English and Italian. No timeout or access
policy changed. This is a local Manufacturing result.

The follow-up above addresses field labels, Italian messages and Triage. The menu proposals await approval.
Keep the visual comparisons and paired Web and Windows walkthrough open.
Local Docker and hardware checks, redistribution rights and independent
review are pending. R3 has not started. No candidate freeze or release.

## UX-15 and UX-16 — Studio readability

**25 December 2026 · Design approved at `20415a82a7d5f2b468f6dab980abbb12dd968453`. Flutter implementation in review.**
The [approved prototype](docs/analysis/ux-15-16-studio.html) and
[implementation checks](docs/analysis/ux-15-16-studio.md#flutter-implementation)
cover historical assessments, publication status and inspection of meanings
within Registry. Permissions and decision controls are unchanged.
Complete the [authenticated walkthrough](#final-studio-readability-review-before-release)
and resolve the outstanding visual checks before freezing a candidate.
R3 remains unstarted. Distribution rights and local Docker and hardware
checks remain open.

## R2 — Redistribution review

**25 December 2026 · Technical review accepted with limitations at `a4aa83eb0a8f18144f4c5b29df7121ced8cc9de8`. External distribution on hold.**
The [review record](docs/analysis/r2-redistribution-review.md) identifies
the embedded country, subdivision, currency and market lists for a rights
decision. All 15 ontology modules remain together. Keep the restrictions
on detached exports and private source material. Docker and physical recovery
checks move to the local environment. Repeat the final artifact and source
delivery review under R3.13. No candidate has been frozen.

## R2 — Docker distribution checks

**25 December 2026 · Accepted with limitations at `7f96f28c5de32ae2576c1af9f596ae104d6a39a0`. Docker and hardware checks deferred to the local environment.** [Checks and repeat instructions](docs/analysis/r2-docker-distributions.md).
The staged Server and a Web fixture passed local HTTPS checks across process
restart. All 15 ontology modules matched. Docker, Compose and real Flutter
assets remain NOT_RUN. Complete both image checks and the configured Registry
walkthrough before closing this item. R3.01 stays NOT_RUN.

## R2 consolidation and R3 preparation

**25 December 2026 · Consolidation accepted with limitations at `98eee2df461a3e1789371a55d735728cfa7ef9cd`. Release blocked.**
All 14 R2 increments are on one development branch and accepted within
their documented limits. The [handover](docs/analysis/r2-consolidation.md)
maps outstanding work to the [R3 acceptance matrix](#r3-acceptance-matrix)
and [evidence register](docs/analysis/r3-qualification.csv). No candidate
has been frozen. All 14 candidate scenarios remain NOT_RUN.

**Deferred local checks** — Rebuild and install Server alone and Server with Studio
on clean Docker hosts. Verify both with the same 15 ontology modules,
persistent storage and restart. Close the other R2 obligations and complete
the [final Studio review](#final-studio-readability-review-before-release)
before freezing a candidate. Repeat installation on the frozen builds in R3.01.

## R2 — Operational recovery

**25 December 2026 · Accepted with limitations at `d06e12528b077c93c6ef4c2707cc8475d9a4c7da`. R2 verification remains open.** [Operational checks](docs/analysis/r2-operational-recovery.md) cover interrupted intake, an exhausted temporary filesystem and isolated HTTPS recovery. See the [operator procedure](docs/platform-deployment.md#respond-to-a-storage-incident). Next, qualify physical storage failure and recovery on disposable hardware, verify both Docker variants and reconcile the remaining rights and delivery checks. Keep all 15 ontology modules together. Luna remains deferred. No release authorization.

## R2 — Complete distribution and source companion

**25 December 2026 · Accepted with limitations at `96713e1f3efbc3e301c820a68c1a5d2f13b7f7d9`. Public release on hold.** All 15 ontology modules remain together. [Source preparation](docs/platform-deployment.md#prepare-the-source-companion) and [verification record](docs/analysis/r2-distribution-sources.md) cover the staged Server, Alpine recipes, Temurin, Java sources and upstream semantic evidence. Complete image and Studio verification, remaining rights decisions, independent review and delivery checks. Luna remains deferred.

## R2 — Ontology distribution decision

**25 December 2026 · Maintainer decision.** Keep all 15 current ontology
modules together in both Docker variants and the offline distribution.
Installations still choose which domains to activate. Native remains the
default. Separate ontology downloads and modular distribution are out of
scope. This supersedes the modular delivery item in D34.12. Verify rights
for every bundled module, including inactive ones, before public release.

## R2 — Security reporting, licenses and attribution

**25 December 2026 · Accepted with limitations at `1ec5c5d0e2ebbfd4b770d4d5a0d122188f6fcd29`. Public distribution on hold.** [Private reporting](SECURITY.md), [offline attribution guide](licenses/DISTRIBUTION.md) and [distribution review](docs/analysis/r2-security-licenses.md). Server checks passed for the staged inputs. See the subsequent source companion review for remaining checks. Keep release blocked until independent review and R3 verification of the frozen artifacts.

## R2 — Integration examples and documentation

**25 December 2026 · Accepted with limitations at `6533b81c3f71e8d6d9111dfdea94f0b887c1c3b8`.** [Start here](examples/integration/README.md) for four startup formats, retries, Triage, instance availability and discovery. [Packaged checks](docs/analysis/r2-integration-examples.md) passed for supplied documents and a separately published sensor. Independent deployment, release artifacts and outstanding checks remain open.

## R2.SDK.4 — TypeScript Consumer SDK

**25 December 2026 · Accepted with limitations at `8a16f0939f9d9357c61fcb80c2113adb0f3e6474`.** The [TypeScript preview](libraries/karabakom-consumer-typescript/README.md) supports REST and MCP discovery, concept lookup and MCP description on Node.js. [Targeted checks](docs/analysis/r2-sdk-4-typescript-consumer.md) passed on the packaged Native fixture. Mixed registration and final qualification remain open.

## R2.SDK.3 — Python Provider SDK

**25 December 2026 · Accepted with limitations at `e6599fd3`.** [Python provider preview](libraries/karabakom-provider-python/README.md) covers startup intake, receipt recovery, runtime registration, heartbeats and shutdown. [Targeted checks](docs/analysis/r2-sdk-3-python-provider.md) cover all four supplied-document origins.

## R2.AI — Optional AI enrichment for the first release

**25 December 2026 · Isolated activation accepted with limitations at `e952c4ecec383e81bb59afcc0128ffeed33646e1`. Production remains locked.** The maintainer changed the first-release scope from AI unavailable to **off by default and explicitly activatable**. This supersedes the exclusion in AR.10.9.E, D34.1.K.10 and D34.12 for release planning. Historical test results and outstanding safeguards remain valid. No live activation or provider access is authorized by this decision.

[R2.AI checks](docs/analysis/r2-ai-optional-enrichment.md) cover the default, explicit activation, deactivation, restart, permission loss and isolated restore. Locked settings require new permission before use. The maintainer deferred Luna testing. Private network checks, separate authorization for live tests and independent review remain required before production. No release authorization.

Include optional registration enrichment in R2 and qualify both modes in R3 before release. Preserve the existing [Local Administrator controls](docs/administrative-ai-providers-api.md), separate provider selection, destination authorization and assistance settings. A fresh installation must work without a model and send no automatic inference requests. With assistance enabled, keep English-3 first and Discovery deterministic. Preserve existing approval policies and keep unresolved or unqualified proposals private. Verify deactivation, unavailable providers, revocation, restart, backup and recovery. Keep production safeguards until the [qualification gates](docs/adr/0036-assisted-registration.md#d341k-integrated-qualification-and-release-gates) are satisfied and the activation path is reviewed.

## R2.SDK.2 — Java Consumer SDK

**25 December 2026 · Accepted with limitations at `05c8dacf130ede63c69ab19214bc5995bcb88863`.** [Java preview](libraries/karabakom-consumer-sdk/README.md) supports authenticated REST and MCP discovery, MCP descriptions and concept lookup. [Shared checks](docs/analysis/r2-sdk-2-java-consumer.md) passed for Java and Python on the four-provider Native fixture. Maven packaging, mixed receipts and final qualification remain open.

## R2.SDK.1 — Python Consumer SDK

**25 December 2026 · Accepted with limitations at `530c147c80ce9c15a1de0e31f56f82528ea7f145`.** [Python preview](libraries/karabakom-consumer-python/README.md) supports authenticated REST and MCP discovery, MCP descriptions and concept lookup. [Targeted checks](docs/analysis/r2-sdk-1-python-consumer.md) cover the installed package and a four-provider native catalog. Mixed receipt and final release qualification remain open.

## R2.5 — Cold backup and isolated restore

**25 December 2026 · Accepted with limitations at `c1c99e1500cf9ecd053237c3d082e2730cd2ff74`.** [Recovery checks](docs/analysis/r2-5-cold-recovery.md) cover a stopped local database and a separate restore with a trusted digest. Physical storage failure, Docker and full operational recovery remain open.

## R2.4 — First local start

**25 December 2026 · Accepted with limitations at `5552a8c31365b221ee018937aa7467d41cc40b1a`.** [First local start](docs/analysis/r2-4-first-start.md) prepares restricted administration with an operator-provided TLS identity. Docker, Windows and full installation checks remain open.

## R2.3 — Server readiness

**25 December 2026 · Accepted with limitations at `189d2135d6f0cec0d62a42b13f930f9bf7563f79`.** [Readiness checks](docs/analysis/r2-3-server-readiness.md) distinguish a responsive listener from a Server that has finished startup and can read the registry. Compose checks HTTPS readiness. Docker verification remains open.

## R2.2 — Application logging

**25 December 2026 · Accepted with limitations at `87735142998514225a01b65874a511f606035ec7`.** [Operational events and retention](docs/analysis/r2-2-application-logging.md) cover Server console output and a separate Compose volume. The archive budget excludes the active file and temporary compression space. Docker verification remains open.

## R2.1 — Server and Studio image build

**25 December 2026 · Accepted with limitations at `e5e924df5cb0333dfee3040882b1634dfcb11eaa`.** [Single-node distribution](docs/analysis/r2-1-compose-distribution.md) starts with the existing Docker image and Compose service. The new shell build supports Server alone or Server with Studio. Actual image and installation checks remain open. No release.

## R1.11 — Integrated Studio qualification

**25 December 2026 · Accepted with limitations at `0eb523bbe67a5b6511b66107891bb8228dc82fe9`.** Technical verdict remains NOT PASS. The [integrated checks](docs/analysis/r1-11-integrated-studio.md) cover Studio Web with four Manufacturing providers and a cross-screen session test. Desktop, visual comparisons and the full Java run remain open. The maintainer requires all outstanding checks before release and authorized R2.

## R1.10 — Search statistics

**24 December 2026 · Screen, local administrator access and seven-day in-memory history approved. Implementation accepted with limitations at `ed0cbb355b6df907ebf1e8b313cec96fa8098825`.** The maintainer replaced the remaining R1.10 work with one Statistics page for query times and the most frequent semantic searches. See the [interactive prototype](docs/analysis/r1-10-search-statistics.html) and [implementation and checks](docs/analysis/r1-10-search-statistics.md). The former System Health page, additional policy and administration work and Audit Trail are deferred for later consideration. Existing administration features and the accepted historical R1.10.A and R1.10.B remain in place. R2 readiness and server audit requirements are unchanged.

## R1.9 — Discovery Lab

**24 December 2026 · Accepted with limitations at `dae90df9e190002253f76928dcfd09246f6b3b9d`.** [Discovery Lab](docs/analysis/r1-9-discovery-lab.md) builds the two selectors from authorized published service contracts. Search explains compatibility without invoking providers. The maintainer deferred the SPARQL Console beyond the first release.

## R1.8 — Semantic Quality

**24 December 2026 · Accepted with limitations at `ce32505586e5081a97b24e5fc43f6593d3ae10a1`.** Open Tools → Semantic Quality to inspect publication, availability, reuse and gaps for a steward-selected collection. Only authorized stewards can compare private proposals. See the [implementation and remaining checks](docs/analysis/r1-8-semantic-quality.md) and [approved example](docs/analysis/r1-8-semantic-quality.html).

## R1.7 — Semantic Explorer

**24 December 2026 · Accepted with limitations.** The maintainer accepted the [read-only Local Administrator screen](docs/analysis/r1-7-semantic-explorer.md#studio-implementation) at `2c6a74a7980cf258ccd3ab02865914ad639e715a`. The discovery rate limit remains. Desktop checks, offline font delivery, visual reconciliation and independent review remain open before release.

## R1.6 — Enterprise Semantic Catalog and Semantic Editor

**24 December 2026 · Accepted with limitations.** The maintainer accepted the [first Studio increment](docs/analysis/r1-6-semantic-editor.md#studio-implementation) at `adc3474341c2fb7690f3240587087a090b8b4645`. The four image comparisons, live steward workflow, desktop validation and independent review remain open before release. D34 limitations remain in force.

## D34.12 — Final maintainer acceptance

**24 December 2026 · ACCEPTED WITH DOCUMENTED LIMITATIONS.** The maintainer accepted [D34 administrative ontology management](docs/analysis/d34-12-acceptance.md), including D34.3, D34.10 and D34.11.A, for the demonstrated first-release scope with production AI disabled. D34.11 remains technically NOT PASS. [Residual checks](docs/analysis/d34-12-acceptance.md#checks-retained-before-release) are deferred until before release. R1.6 was subsequently authorized. No merge or release is authorized.

## D34.11.A — Configurable SHACL budget

**24 December 2026.** The maintainer approved alternative B and its [implementation and focused qualification](docs/multi-domain-packs.md#configurable-shacl-budget) with documented limitations. Industrial with FHIR passed at 250,000 distinct data triples configured per validation. The default stays at 200,000. The earlier D34.11 regression and review gaps remain open.

## D34.11 — Integrated qualification

**24 December 2026.** [Integrated evidence and capacity finding](docs/multi-domain-packs.md#integrated-qualification) — NOT PASS. Two current-edition compositions passed. Industrial with FHIR exceeds the default SHACL input budget. The prior installation survived the rejected change. Java networking prerequisites and Flutter image comparisons remain open. D34.12 preserves this technical result.

## D34.10 — Healthcare

**24 December 2026.** The maintainer accepted the [FHIR R5 schema projection and isolated RF2 checker](docs/multi-domain-packs.md#healthcare) within the D34.12 limits. The optional package keeps Native as the default. Production AI stays disabled. SNOMED CT remains customer-supplied and blocked for real use pending licensed access, vendor review and qualification. D34.11 was subsequently authorized for qualification.

## D34.9 — Energy, IoT and Smart Buildings

**24 December 2026.** The maintainer approved [D34.9](docs/multi-domain-packs.md#energy-iot-and-smart-buildings) with the recorded attribution, composition and qualification limitations. The two optional energy modules reuse SAREF Core. IoT and Smart Buildings reuse existing distributions.

## D34.8 — Retail and E-commerce

**24 December 2026.** The maintainer approved D34.7 with its documented limitations. The [Retail and E-commerce distributions](docs/multi-domain-packs.md#retail-and-e-commerce) are submitted for review. GS1 Web Vocabulary 1.19.0 and GoodRelations 1.0 are independently selectable. Native alone remains the default. Production AI stays disabled. D34.9 was subsequently authorized.

## D34.7 — Studio ontology administration

**24 December 2026.** The maintainer accepted D34.6 with its usage and migration limits. [Studio Administration → Ontologies](docs/administrative-ontologies-api.md#d347-studio-administration) is submitted for review. The effective composition stays visible until verified restart. Production AI stays disabled. Visual acceptance, desktop verification and integrated qualification remain open. D34.8 was subsequently authorized.

## D34.6 — Managed ontology lifecycle

**24 December 2026.** The maintainer approved D34.5 and authorized D34.6. The [lifecycle API and verification record](docs/administrative-ontologies-api.md#d346-lifecycle-and-dependencies) are ready for review. A Local Administrator can plan activation, deactivation, replacement or retirement of staged editions. Confirmed composition changes take effect on verified reopen. Native and the setup baseline are protected. The registration context follows the verified effective composition.

**Scope limit.** The first implementation blocks changes on stores with unresolved usage, including prior registration activity or semantic history. Existing associations stay pinned. Selective migration of a populated registry remains unqualified. Back up before the first decision. D34.7 covers the Studio controls. Production AI stays disabled.

## D34.5 — Semantic integration and canonical identity

**24 December 2026.** The maintainer approved D34.4 and authorized D34.5. The [English-3 semantic preview](docs/administrative-ontologies-api.md#d345-semantic-preview) evaluates one retained customer edition with installed standard graphs. It preserves exact IRIs and edition pins, admits reviewed English evidence and flags shared labels. Imported identity claims cannot merge concepts. The administrative scope grants no private enterprise access. No activation, publication, matching threshold change or AI enablement follows. D34.6 owns lifecycle and activation checks.

## D34.4 — External ontology import and language review

**24 December 2026.** The maintainer approved the [customer import API](docs/administrative-ontologies-api.md#d344-customer-imports). The initial N-Triples profile stages original bytes and the administrator decision together. It preserves language tags and requires English scope and confirmation for untagged labels. Take a consistent backup before the first customer import. Older servers cannot reopen the new source graph. 141 focused tests passed. Packaged HTTPS, restart and rejection of altered source bytes passed. AI stays disabled.

## D34.3 — Local ontology administration backend

**24 December 2026.** The maintainer approved D34.2 and authorized D34.3. The maintainer accepted the [backend and verification record](docs/administrative-ontologies-api.md) within the D34.12 limits. A Local Administrator can inspect packaged roots, validate a proposed edition offline and record an inactive installation. 140 focused tests passed. A packaged HTTPS restart preserved the BFO receipt and the active Native composition. Back up before the first installation because older servers cannot open the new receipt graph. D34.4 builds on this backend. D34.6 covers activation. Production AI stays disabled.

## D34.2 — Administration / Ontologies

**24 December 2026.** The maintainer accepted D34.1.K for the first release only with AI disabled and authorized D34.2. This clears the design prerequisite. English-3 remains deterministic. Production inference and assisted confirmation remain locked. The unresolved evidence for future AI enablement and the existing licensing and release gates stand.

[Functional design and review cases](docs/analysis/d34-2-ontologies.md) · [Offline Studio prototype](docs/analysis/d34-2-ontologies.html). Approved by the maintainer on 24 December 2026.

## R3 — Qualification plan for mixed registrations

**25 December 2026.** The [14 acceptance scenarios](#r3-acceptance-matrix) define the evidence required on the frozen candidate. Execution remains pending. Karabakom handles individual outcomes. Providers change a declaration only on explicit request. Consumers see only eligible published revisions within their grants. The [manual filter issue](#open-issue--manual-approvals-filter) and [deferred Studio review](#final-studio-readability-review-before-release) remain open.

## D34.1.K.10 — First-release AI scope

**24 December 2026.** The [readiness review](docs/analysis/ar-10-9-ai-qualification.md#d341k10-release-review) retains the AR.10.9.E decision. Retain the deterministic workflow with production AI locked. The optional second-model trial remains deferred. K.7–K.9 evidence and independent reviews remain incomplete. K acceptance is limited to the AI-disabled first release. The [R2 SDK requirements](#r2-sdk-deliverables) and [R3 acceptance criteria](#r3-acceptance-matrix) apply with AI disabled.

## AR.10.12 — Integrated qualification

**24 December 2026. Review complete, qualification open.** The [H review](docs/analysis/ar-10-12-h-review.md) reconciles the [A matrix](docs/analysis/ar-10-12-a-assessment.md) through G. [Selector archival follow-up](docs/analysis/ar-10-12-h-review.md#b2-adapter-follow-up) covers all four adapters. The maintainer deferred live D2 and G1 to the [pre-release Studio review](#final-studio-readability-review-before-release). Keep production AI locked. The later limited K acceptance leaves the outstanding AR.10.12 checks unchanged.

### Open issue — Manual Approvals filter

**Deferred by the maintainer on 24 December 2026.** Continue independent work. The [H measurements](docs/analysis/ar-10-12-h-review.md#local-diagnostics) show intermittent `PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN` on `matchSource=MANUAL` in the mixed 100-operation inventory. Reproduce with `RegistryTest#mixedOfferingQualification` in isolation and under contention. Before closing, show repeatable reads within the existing 2,000 ms budget with the expected authorized results, unchanged ordering and no partial responses. Track separately from discovery and the deferred Studio inspection.

## AR.10.11 — Retire superseded Registry assumptions

**24 December 2026.** [Cleanup decisions and verification](docs/analysis/ar-10-11-cleanup.md) cover published mapping evidence, the Studio demo and obsolete presentation code. Historical evidence and compatibility readers remain available.

## AR.10.10 — Studio and SDK integration

**Integrated on 24 December 2026 at [b2026d0](https://github.com/Massimiliano81/karabakom/commit/b2026d0bb6ecd7e85be8020e04476d3abc153aee).** [Scope, checks and limits](docs/analysis/ar-10-10-studio-sdk.md). The maintainer authorized AR.10.10 after integrating AR.10.9 into main. Retain the approved offering design, English-3, governed deterministic approval and the production AI lock. The session selector now offers Italian for the review workflow. The maintainer accepted the Studio inspection within the scope reported below.

### AR.10.10.UX — Studio usability and access remediation

**Maintainer acceptance, 24 December 2026.** UX.A–E and the reported visual inspection were accepted. [Resolutions and acceptance checks](tests/studio_demo/README.md#studio-ux-remediation).

1. UX.A covers Triage, edition-aware manual corrections and independent confirmation (UX-13–14).
2. UX.B covers effective access and assignment verification (UX-07–09, UX-11–12). UX.E supersedes Registry resource selection.
3. UX.C covers identity display, bootstrap and Windows compatibility (UX-01–06, UX-10).
4. [UX.D](tests/studio_demo/README.md#uxd--integrated-web-and-windows-inspection) covers joint Web and Windows inspection. Maintainer acceptance does not certify every deployment or release gate.
5. [UX.E](docs/semantic-registry.md#assigning-registry-access-in-studio) applies each human role's Registry operations across the entire Registry. Review existing roles before upgrading.
6. UX-17 allows explicit confirmation from the first proposal page. Preserve independent review, pinned revisions and the production AI lock. [UX-15 and UX-16](#final-studio-readability-review-before-release) await the final walkthrough.

## AR.10.9 — AI semantic qualification

**AR.10.9.E completed on 23 December 2026.** [First-release decision](docs/analysis/ar-10-9-ai-qualification.md#ar109e--first-release-decision) — keep English-3 as the deterministic matcher and production AI locked. The maintainer deferred the optional second-model trial. At that point K remained open and D34.2 was blocked. AR.10.10 received separate authorization.

**AR.10.9.C experiment accepted on 23 December 2026.** [Private Luna results](docs/analysis/ar-10-9-ai-qualification.md#ar109c--private-luna-panel) show 144/144 structurally valid replies and 7/108 correct complete positives at raw 0.95. [AR.10.9.D](docs/analysis/ar-10-9-ai-qualification.md#ar109d--optional-second-model) was deferred without a second live trial.

**AR.10.9.B offline checks passed.** [Wrong semantic proposals](docs/analysis/ar-10-9-ai-qualification.md#ar109b--wrong-semantic-proposals) remained private across four origins with automatic approvals enabled in the test installations.

**AR.10.9.A implemented.** [Target-specific response validation](docs/analysis/ar-10-9-ai-qualification.md#ar109a--structured-responses) uses template `contextual-4`.

**AR.10.8 and the interactive design approved by the maintainer on 23 December 2026.** [AR.10.8 evidence](docs/analysis/ar-10-8-offering-triage.md) covers [Triage commands](docs/registration-api.md#offering-triage-commands), resubmission, enterprise synonym impact and versioned manual corrections. Preserve the accepted prototype as the functional and visual reference for AR.10.10. Authenticated Web and Desktop qualification remains separate.

**AR.10.7 approved by the maintainer on 23 December 2026.** [AR.10.7 evidence](docs/analysis/ar-10-7-automatic-approvals.md) covers prospective routing, decision authority, transactional audit and recovery. [Administration API and operator grants](docs/semantic-registry.md#automatic-approvals) are available. The feature defaults to off. No Studio control or AI activation.

**AR.10.6 approved by the maintainer on 23 December 2026.** [AR.10.6 evidence](docs/analysis/ar-10-6-offering-publication.md) covers publication, replacement, recovery and availability. [Review IDs](docs/registration-api.md#offering-receipt-pages) connect multi-offering receipts to existing human review commands.

**AR.10.5 approved by the maintainer on 23 December 2026.** [AR.10.5 evidence](docs/analysis/ar-10-5-offering-qualification.md) covers the compact receipt, independent deterministic results and the 97/3 fixture. Acceptance means eligibility for review.

**AR.10.4 approved by the maintainer on 23 December 2026.** The [AR.10.4 report](docs/analysis/ar-10-4-offering-reuse.md) covers the journal, dependency checks and [bounded offering pages](docs/registration-api.md#offering-receipt-pages). The measured 99/1 result concerns deterministic English-3 evaluations. Approval and publication still use the existing receipt-level controls.

**AR.10.3 approved by the maintainer on 23 December 2026.** [AR.10.3 evidence](docs/analysis/ar-10-3-qualification.md) records the Registry and Persistence extraction, four-origin replay and the SDK rehearsal correction.

**Static inventory submitted for maintainer review on 23 December 2026.** The [AR.10.2 report](docs/analysis/ar-10-2-inventory.md) links file, HTTP and dependency inventories. No removal or runtime change.

**AR.10.1 approved by the maintainer on 23 December 2026.** [ADR 0037](docs/adr/0037-offering-qualification-lifecycle.md) records the approved target architecture and D48.1–D48.29. [AR.10.0.C](docs/analysis/ar-10-0-baseline.md) passed ordinary regression with documented limits. The original AR.10.0.B NOT PASS remains historical. Keep the tag fixed. Carry forward immediate-body MCP refusal behavior and Windows TLS timing for release qualification.

AR.10.9.C used isolated Luna testing with synthetic data on the private workstation. The earlier private trial produced rejected answers. [Repeat execution](docs/analysis/ar-10-9-ai-qualification.md#private-panel-execution) with the new schema completed under the same synthetic-only scope. No data deletion, production AI or release authority follows. Earlier R1–R3 and D34 entries retain their recorded scope. Use the approved offering design for planning. Existing runtime contracts remain in force until replaced and qualified.

| Planned increment | Deliverable and exit criterion |
| --- | --- |
| AR.10.2 | Submitted for review. Classify code, schemas, compatibility readers, tests and fixtures as KEEP, REFACTOR, REWRITE, REMOVE or UNCERTAIN. Trace consumers and protect coverage before removing anything. |
| AR.10.3 | Approved. Registry owns the outcome and worker transitions. Persistence owns conditional writes and replay. See the [parity checks](docs/analysis/ar-10-3-qualification.md). |
| AR.10.4 | Approved. Scoped provider and offering identities, immutable receipt membership, local revision fingerprints, deterministic assessment reuse and paged receipt links. |
| AR.10.5 | Approved. AI off, 97 ready for Acceptance, three private exceptions and zero new publications. Compact parent and bounded child evidence. |
| AR.10.6 | Approved. Independent compiled proposals, human confirmation, explicit replacement and coexistence, recovery, withdrawal and discovery checks. |
| AR.10.7 | Approved. Governed automatic decisions, independent-review precedence, transactional audit and policy transitions. AI remains disabled. |
| AR.10.8 | Approved. Offering-scoped resubmission, governed synonym preview and revision, independent review of manual corrections and reconciliation. See the evidence for limits. |
| AR.10.9 | First-release decision complete. Production AI excluded. Retain K.7–K.9 evidence gaps and require a new explicit activation decision before enabling assistance. |
| AR.10.10 | Integrated. Studio and SDK projections, Acceptance, Triage, administration and history. Production AI stays locked. Retain the documented verification limits. |
| AR.10.10.UX | UX.A–E accepted. UX-17 integrated. UX-15 and UX-16 implemented for review. Authenticated walkthrough pending. |
| AR.10.11 | Implemented. [Retirement decisions and checks](docs/analysis/ar-10-11-cleanup.md). Historical evidence preserved. |
| AR.10.12 | Integrated four-origin qualification, policy races, recovery, performance, discovery and maintainer demo. Return to the remaining first-release obligations. |

### Suggested human visual reviews

These checkpoints are proposals for the maintainer. They do not change the sequence or authorize Studio work. Review design and permissions before implementing any new screen. If the maintainer wants one hands-on session, schedule it during AR.10.10 once the same data is available in authenticated Web and Desktop builds. The earlier design review is the best point to correct navigation and terminology.

| When | Review surface | What the maintainer should be able to verify |
| --- | --- | --- |
| After AR.10.5, optional | Read-only prototype using the 97/3 fixture | One provider, one receipt and 100 offering revisions. Identify the three exceptions, their causes and the next permitted action. Distinguish readiness from live publication. |
| After AR.10.8, before AR.10.10 implementation | Interactive design review approved | Walk through approval policy, Triage, synonym impact, resubmission and a conflicting manual override. Distinguish active publication from a pending replacement. Use simulated AI data only if marked as such. |
| During AR.10.10, recommended live inspection | Authenticated Studio Web and Desktop against the same disposable installation | Compare one isolated change with 99 reuses, approval origin, current and pending revisions, concealed actions by role, pagination and language switching. Verify the review is usable without reading formal identifiers. |
| AR.10.12 | Final integrated demonstration | Confirm the complete four-origin lifecycle, recovery, lease loss and deterministic discovery. No private candidate is visible. |

Use one synthetic provider throughout the inspection. Begin with AI and automatic approvals off. Across the 100 offerings, ask the reviewer to locate the three exceptions, explain why each is private and identify who can act. After an independent approval show the difference between acceptance, publication and runtime availability. On a separate run enable automatic approvals and verify that the existing queue stays unchanged. Resubmit a local change against a manual override and inspect the conflict, preserved live revision and audit history. Run this scenario with English and Italian labels, using formal identifiers only on demand.

The limited K acceptance permits D34.2 design work. Full ontology management and R1.6 retain their existing dependency order. R1.7–R1.11, R2 packaging and SDKs, and R3 qualification remain in scope. Apply the [provider responsibility rule](#r2-sdk-deliverables) to mixed outcomes. Verify per-offering decisions in Karabakom during R3. Keep independent human review as the default scenario and add automatic-policy coverage. Do not remove SDK or recovery gates.

## Previously recorded milestones

**TEST.1 — Test suite audit and consolidation.** Dedicated maintenance increment
submitted for maintainer acceptance. See the [audit and qualification record](docs/analysis/test-suite-consolidation.md).
This historical increment did not authorize D34.1.K.5 or D34.2.

**R1.5 — PASS WITH DOCUMENTED LIMITATIONS.** The maintainer accepted the
implementation and final Level 3 evidence
on 21 December 2026. The maintainer accepted **D34.0 and D34.1**.
D34.1.A is technically accepted with documented licensing limitations.
D34.1.B is accepted. D34.1.C is accepted as diagnostic evidence with its limitations.
D34.1.D is accepted. D34.1.E security design is accepted including online custody and operational limitations. F.1 backend consolidation submitted for acceptance. G remains unauthorized. R1.6 remains paused.
Assessment acceptance grants neither legal certification nor public release authorization.

The maintainer approved [Enterprise Compact](docs/studio-design-conventions.md#enterprise-compact)
and the petrol-blue authenticated header as the permanent Studio Web and Desktop
default on 20 December 2026. All future screens inherit this presentation and
the D47 functional principles.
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
approved visual prototype is the
visual and functional reference for the existing Registry and five provider
sections. Apply the [permanent Studio design principle](docs/studio-design-conventions.md#permanent-d47-design-principle)
within the [bounded read architecture](docs/adr/0033-studio-bounded-read-architecture.md).
Final production implementation, integrated qualification and maintainer visual
acceptance are recorded in the D47 qualification.
No subsequent roadmap functionality or public release is authorized by D47.

R1.1.E is formally accepted within its demonstrated qualification scope at `cbcec32a5e9b8229585852dd32c2e42496a622cc`. R1.2 Application Shell is formally accepted within its documented scope at `9f642f9c841764afce10c7cd6931b0406ba1222f`. The final checks covered the approved K in the rebuilt Studio image, live Web and Windows rendering, a successful Windows SSO sign-in against a headless server, and restoration of the persistent Studio-enabled demonstration. The increment includes an early, single-node R2 container and Compose foundation but does not complete R2. Official image publication, image security and attribution review, persistent logging and semantic readiness, physical failure and backup/restore rehearsal, Linux/macOS desktop qualification, and release onboarding remain R2 work. Final packaged product qualification and independent demonstration remain R3 work.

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
functional reconciliation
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

The AR.0 cleanup and suspension record, the former roadmap at `fae169f72320822e1bab6752263cf53340581aa4`,
and [ADR 0028](docs/adr/0028-first-release-scope.md)/[ADR 0031](docs/adr/0031-unified-enterprise-catalog-and-automatic-governance.md)
record approved historical product intent but their Step 24 workflow and
phase order are superseded. Current contracts start at [Semantic Discovery](docs/semantic-discovery.md),
[Enterprise Semantic Catalog](docs/enterprise-semantic-catalog.md),
[Registration](docs/registration-api.md), [Registry](docs/semantic-registry.md),
[Provider SDK](docs/provider-sdk.md) and [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md).
AR.2–AR.7 and the AR.8 integrated qualification
are accepted in their documented scopes. Their historical limitations are
preserved, and implementation status below comes from the current checkout.

## First-release reconciliation

Status is one of **IMPLEMENTED AND QUALIFIED** (IQ), **IMPLEMENTED BUT NOT
FULLY QUALIFIED** (INQ), **PARTIALLY IMPLEMENTED** (PI), **NOT IMPLEMENTED**
(NI), **SUPERSEDED** (S) or **POST-RELEASE** (PR). “Block” means remaining work
blocks the first public release, not that accepted backend behavior is
reopened. `AR7` means the AR.7.2 final gates
and scenarios; `AR8` means the integrated record.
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
| Python and Java Consumer SDKs, Python Provider SDK and TypeScript Consumer SDK | PI | Java, Python and TypeScript Consumer previews use existing discovery contracts. The Python Provider preview joins the qualified Java Provider SDK. | Deliver R2.SDK.1–R2.SDK.4 as versioned, documented, tested packages; integrated packaged-server qualification in R3; **yes, all four are first-release blockers**. |
| Enterprise catalog management through Studio | PI | [R1.6 Semantic Editor](docs/analysis/r1-6-semantic-editor.md) accepted with limitations. | Complete live stewardship checks in R1.11. |
| Studio authentication and role-sensitive Registry, Providers and Provider Detail | PI | Accepted Login, shell, Users & Roles and Registry/Providers workspace. R1.4 supersedes the D35 navigation. | R1.3.D visual acceptance and R1.3.E integrated qualification accepted and closed. Preserve D46 and D47. Remaining blocker for this row **no**. |
| Studio Approvals, complete association confirmation and Exception Triage | IQ | Registry → Approvals accepted in R1.4. R1.5 places historical validation in Providers, Approvals and Triage. | R1.4 PASS. R1.5 PASS WITH DOCUMENTED LIMITATIONS. Mandatory R3 contention check remains. No further R1.5 implementation blocker. |
| Studio validation findings and concept context for stewardship/confirmation | PI | R1.5 accepted contextual, revision-specific validation in Registry. | No standalone Validation destination. Read-only Semantic Explorer is accepted with limitations for R1.7 under [ADR 0024](docs/adr/0024-semantic-exploration.md). |
| Separate Studio Discovery Lab | PI | R1.9 implements authorized search with automatic input and output choices. | See [checks and limits](docs/analysis/r1-9-discovery-lab.md#checks-and-limits). |
| Studio Semantic Quality | PI | [R1.8 Semantic Quality](docs/analysis/r1-8-semantic-quality.md) accepted with limitations. | Verify scoped access and private proposal isolation in the integrated workflow. |
| Studio operator status and provider lease display | PI | Registry displays instance and lease data. | Standalone System Health deferred. Keep R2 readiness checks. |
| Studio search statistics | PI | R1.10 displays timed Discovery searches and ranked meanings for the Local Administrator. | Review the [implementation](docs/analysis/r1-10-search-statistics.md). |
| Studio Administration, Users and Roles, Policies and Audit Trail | PI | Existing identity, account and automatic approval controls remain. | Further administration and policy work and the Audit Trail screen are deferred for reassessment. |
| Studio Administration → Ontologies (D34) | PI | [D34 accepted with limitations](docs/analysis/d34-12-acceptance.md). | Preserve outstanding qualification and licensing checks before release. |
| Studio internationalization, pagination and operational usability | PI | English localization and responsive Users & Roles layouts; Registry receipt listing has bounded pagination | Qualify accessible responsive tables at full container width and bounded provider paging. Keep the approved language menu and enable only supported locales; R1; **yes**. |
| Studio SPARQL Console | PI | Scoped engine support only. | Deferred by the maintainer beyond R1. No Studio route. |
| Ordinary manual provider import, mapping, separate publication and second catalog/lifecycle | S | Legacy compatibility paths may remain; [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md) and [registry](docs/semantic-registry.md) own current lifecycle | Do not restore or surface as ordinary Studio workflow; no. |
| Persistent application files, console output and structured useful events | PI | R2.2 writes Server application events to stdout and the Compose log volume. | Qualify the packaged workflow and remaining event coverage. |
| Size/time log rotation, compressed archives, retention and disk cap | PI | [Logback settings](docs/platform-deployment.md#application-logs) provide daily and size rollover, gzip, archive age and byte limits. | Verify real volume behavior and host quota under load. |
| Log confidentiality and separation from security audit/governance receipts | PI | Dedicated application logger, separate security audit on stderr and existing durable receipts. | Complete end-to-end redaction review. Keep optional discovery probes disabled in production. |
| Official image, Compose, persistent volumes and simple standalone install | PI | [Single-node Compose](docs/platform-deployment.md#build-and-start-server-and-studio) and local Docker builds exist for Server with optional Studio. | Build and pin supported image and one simple Compose profile, data/log volumes, configuration and stdout; R2; **yes**. Kubernetes/external log services not required. |
| TLS/JWT configuration, initial administrative setup and ontology/domain selection | PI | [Local bootstrap](docs/analysis/r2-4-first-start.md) tested outside Docker with four profiles; [deployment](docs/platform-deployment.md) | Release-ready config reference, safe bootstrap and image/Compose wiring; R2; **yes**. |
| Startup/shutdown, health/readiness and operational troubleshooting | PI | [R2.3 liveness and readiness](docs/platform-deployment.md#server-health) and Compose probe implemented. | Verify health transitions in a rebuilt container. R2 release gate remains open. |
| Backup/recovery and genuine physical-storage failure | INQ | Export/restore tools, five-profile logical recovery, AR7/AR8 and [R2.5 isolated restore](docs/analysis/r2-5-cold-recovery.md), [R2 interrupted intake and full volume](docs/analysis/r2-operational-recovery.md) | Physical failure and supported recovery remain mandatory **NOT_RUN** under [ADR 0029](docs/adr/0029-immutable-acquisition-evidence.md); targeted fault/recovery rehearsal and instructions in R2; **yes**. |
| Practical Native/OpenAPI/MCP/A2A provider onboarding and discovery consumer examples | PI | [Integration guide](examples/integration/README.md), Java SDK and packaged HTTPS examples | Repeat from the final distribution with independent users and all four origins in R3. **Blocking.** |
| Apache-2.0 source license, contribution guidance | IQ | [LICENSE](LICENSE), [CONTRIBUTING](CONTRIBUTING.md) | No. |
| Third-party JAR and ontology licensing, NOTICE/attribution, vulnerability guidance | PI | [Security policy](SECURITY.md), root NOTICE, third-party notices and [R2 inventory](docs/analysis/r2-security-licenses.md) | Resolve open rights, source delivery, final artifacts and private contact verification. R2 and R3 **blocking**. Metadata is not a legal compatibility conclusion. |
| Versioned release artifacts, installation/quickstart/configuration/architecture/operations documentation | PI | Maven JARs, component specs and deployment guide; no public release bundle or quickstart | Produce pinned release bundle and concise end-to-end docs; R2; **yes**. |
| Independent demo and final release qualification | INQ | AR7/AR8 validate backend; no Studio/Compose/release artifacts yet | Final-artifact qualification and independent demonstration in R3; **yes**. |

## Critical path and release blockers

R1 and R2 implementation records retain their original limits. Complete the
[outstanding checks](docs/analysis/r2-consolidation.md) on packaging, recovery,
rights, SDKs and Studio. Then freeze one candidate and run Level 4 qualification,
including independent review and demonstration. Only the maintainer can
authorize publication of the exact qualified artifacts.

| Phase | Objective and approved scope | Deliverables and acceptance | Qualification; release block |
| --- | --- | --- | --- |
| **R1 — Studio and operator workflow** | Deliver the free, internationalized Studio over existing Security, Catalog, Registry, Runtime, Explorer, Validation and Discovery services. Add authorized search statistics, authenticated management transport, bounded Quality calculations and private duplicate grouping over existing catalog, publication, triage and lease facts. | A steward can create through governed `resolve`, revise canonical meaning and see related private proposals without merging their evidence; an independent authorized human can inspect the complete exact association, confirm/reject it and see publication; operators can inspect private Triage, providers, capabilities, leases, bounded lists and relevant status/history. Quality shows expected capability readiness, reuse, duplicate findings and operational coverage without invented universal thresholds. Access is grant-scoped; no ordinary manual import/mapping/publication. Keep policy provisioning file-based where appropriate. | Level 2 for each affected boundary and Level 3 on the completed Studio workflow; packaged browser/API, authorization, semantic isolation, negative cases and accessibility/i18n checks. **Blocking.** |
| **R2 — Operable open-source distribution** | Package the existing standalone Server and Studio for a simple supported Compose installation. Complete authorized application logging, minimal readiness, configuration, backup/recovery, examples, release documentation and R2.SDK.1–R2.SDK.4 below. | Pinned image(s), usable Compose, persistent data/log volumes and stdout; configurable log directory, file names, levels and safe defaults; structured timestamp, severity, logger, event, correlation, relevant provider/request IDs and exceptions; size/time rolling, compressed archive retention and total disk cap. Cover startup/shutdown, initialization, catalog, registration, qualification, triage, confirmation, publication, discovery and operational failures without noisy duplicates or secrets. Keep security audit and durable receipts distinct. Publish quickstart, config/TLS/JWT/bootstrap, four-origin provider and discovery examples, operations/recovery, dependency and ontology attribution/NOTICE as required, `SECURITY.md`, and versioned artifacts including the four SDKs. | Level 2 for changed logging/deployment/security and SDK paths; Level 3 on the packaged install, restart, HTTPS, log rollover/disk cap, independent consumer and **genuine physical failure/recovery**. Reuse unchanged AR7/AR8 scenarios. **Blocking.** |
| **R3 — Release candidate and independent demo** | Freeze one candidate and decide release readiness without new functionality. | Exact artifact/version inventory, reproducible install and configuration, end-to-end four-origin startup → association → independent confirmation → publication → authorized REST/MCP discovery, Studio workflow, backup/recovery and safe logs. Qualify all four SDKs against the packaged Karabakom server from clean consumer environments. Independent demo in an independent repository against release artifacts and documented limits. Resolve actual blockers, then seek explicit maintainer release approval. | Level 4 final release qualification, mandatory fresh final-artifact gates plus admissible accumulated evidence. No indiscriminate AR7.2 rerun. **Blocking.** |

### R2 SDK deliverables

The following are mandatory first-public-release deliverables in priority order. Retain the qualified Java Provider SDK without unnecessary redesign.

| Increment | Package and supported scope |
| --- | --- |
| **R2.SDK.1 — Python Consumer SDK** | [Development preview](libraries/karabakom-consumer-python/README.md) accepted with limitations. |
| **R2.SDK.2 — Java Consumer SDK** | [Development preview](libraries/karabakom-consumer-sdk/README.md) accepted with limitations. |
| **R2.SDK.3 — Python Provider SDK** | [Development preview](libraries/karabakom-provider-python/README.md) accepted with limitations. Provider-initiated startup registration, registration receipts and safe retries, runtime instance registration, heartbeats and deregistration under existing semantic governance and confirmation rules. |
| **R2.SDK.4 — TypeScript Consumer SDK** | [Development preview](libraries/karabakom-consumer-typescript/README.md) accepted with limitations. Typed REST and MCP discovery and MCP description. |

Each consumer SDK supports authenticated semantic Discovery, Describe, structured capability and contract retrieval, typed request and response models, actionable errors and configurable timeouts. It preserves deterministic server-side ranking and uses standard TLS and authentication mechanisms. SDKs remain domain-agnostic and framework-independent at their core, with lightweight dependencies and no mandatory LLM, duplicate semantic matcher or duplicate authorization logic. They reuse supported server contracts and keep discovery separate from execution.

**Consumer visibility (R2.SDK.1, R2.SDK.2 and R2.SDK.4).** Test each client with the same mixed registration and two differently scoped consumers. Compare exact offering and binding revisions against the [server contract](docs/semantic-discovery.md#consumer-access) for each identity. A receipt can contain published, pending and Triage entries. Only currently eligible published revisions within the caller's grants may appear in any result group. An unpublished replacement cannot displace an eligible predecessor. Exclude superseded and withdrawn revisions. Preserve the server's ranking, compatibility groups, availability and redactions.

| Search | Required outcome |
| --- | --- |
| Operational, `includeUnavailable` omitted or false | Require an active lease. Losing the final lease hides the offering until a valid instance registers again. Never retry by silently enabling catalog mode. |
| Catalog, `includeUnavailable=true` | Require the additional `allow-unavailable` grant. A published offering without a live instance can appear as `NO_ACTIVE_INSTANCE`. This option cannot expand resource grants or reveal private decisions. |
| Denial or failure | Surface the server error. Never reuse another identity's results, return partial success or report a denial as an empty successful search. |

The [packaged REST/MCP checks](docs/analysis/ar-10-12-e-recovery.md#consumer-discovery-follow-up) provide server evidence. Repeat the three Consumer preview checks against the final packaged server and extend coverage to mixed registrations.

All three consumer SDKs must expose independent optional booleans
`requireInputSchema` and `requireOutputSchema` with omitted and false values
preserving default discovery. Test each direction and both together against
the [shared REST and MCP semantics](docs/semantic-discovery.md#request-and-evidence).
Model protocol-native optionality in typed contracts and onboarding examples.
MCP input is mandatory, MCP output is optional and A2A skill schemas are
optional. Preserve the difference between absent, explicitly empty and unknown
evidence. Retain the Native and OpenAPI profiles.

**Provider responsibility (24 December 2026).** Provider SDKs do not need to expose individual qualification outcomes. Applications register at startup and retain the receipt without polling or handling semantic decisions. Karabakom owns qualification and Triage. The provider team changes and resubmits the affected declaration only after an authorized reviewer [requests resubmission](docs/registration-api.md#offering-triage-commands). A Triage entry alone requires no provider action. Existing Java inspection methods remain optional for compatibility.

R2.SDK.3 and Java provider onboarding must demonstrate registration retry
idempotency. Reuse the attempt identity for exact retries, preserve independent
receipts for fresh attempts and surface conflicts. Where provider supplements
are supported, identical assertions contribute once. Changes follow governed
intake and cannot silently replace a decision. Document supported origins
and receipt compatibility, including duplicate rejection and remediation.

Each SDK includes a versioned distributable package, installation instructions, a quickstart, runnable examples, public API documentation, automated tests, authentication and error-handling examples, and compatibility documentation. Plan distribution through PyPI for Python, Maven Central for Java and npm for TypeScript. Actual external publication requires separate explicit maintainer authorization. R3 performs integrated qualification against the packaged server in clean consumer environments. All four SDKs block the first public release.

### Final Studio readability review before release

Follow up the [partial Web review](docs/analysis/studio-pre-r3-readability.md) and verify UX-15 and UX-16 before the R3 candidate freeze. UX-17 remains a separate functional change.

Review what to keep, remove or reorganize across Studio using the completed workflows. Verify both languages on Web and Windows Desktop.

- **UX-15 — Qualification results.** Show meaningful provider and capability names, explain why a result needs attention and distinguish original assessment from current publication. Keep identifiers available in technical details.
- **UX-16 — Semantic mapping review.** Show each capability, input and output with its associated concept, actual status and permitted action. Distinguish missing evidence from a confirmed match.

Complete the [deferred D2 and G1 walkthrough](docs/analysis/ar-10-12-g-studio.md) on the same Manufacturing store with authenticated Web and Windows sessions in both languages. Record access after revocation, conflict, policy transition, lease loss and recovery for each client. Check the final layout before freezing the candidate. Repeat the visual check during R3 on the frozen artifacts before release approval.

### Mandatory R3 qualification

On frozen release artifacts repeat the four-origin lifecycle, registration
and supplement retries, private historical exceptions, contextual validation
and REST/MCP discovery with all four declaration modes and restricted grants.
Qualify all four SDKs in clean environments. Exercise authenticated Web and
selected shipping desktop artifacts, including the actual Windows sign-in
flow. Retain Level 4 installation, recovery, logging, attribution, independent
demo and release approval gates.

#### R3 acceptance matrix

**25 December 2026 · Plan only.** Record each result in the [qualification register](docs/analysis/r3-qualification.csv). Apply the [offering lifecycle](docs/adr/0037-offering-qualification-lifecycle.md) on one frozen candidate after the [Studio review](#final-studio-readability-review-before-release). The [AR.10.12 review](docs/analysis/ar-10-12-h-review.md) and [REST/MCP checks](docs/analysis/ar-10-12-e-recovery.md#consumer-discovery-follow-up) supply fixtures and prior observations. They cannot establish a release result. Keep production AI locked throughout. Use isolated installations for policy variants and destructive recovery tests.

| ID | Exercise | Required result |
| --- | --- | --- |
| R3.01 | Freeze the Server, ontology editions, Studio Web and shipping desktop builds, image, Compose, four SDKs and documentation. Install from the documented packages on clean hosts. | Record the source revision, versions, digests, configuration, grants, fixture identities and resource limits. Reproduce startup, TLS, authentication, readiness, persistence and restart without a development checkout. Account for applicable CI results, ordinary regression, individual skips and the separate extended publication timeout. |
| R3.02 | Run provider startup separately for Native, REST/OpenAPI, MCP and A2A. Repeat the identical attempt, submit a fresh attempt and retry applicable supplements. | Exact retries retain receipt identity and supplements contribute once. Fresh attempts have their own receipts. Reject conflicting retries. Two providers of the same meaning share one canonical concept while keeping distinct offerings, decisions, grants and leases. No provider-side inspection loop is required. |
| R3.03 | Start a clean 100-operation OpenAPI inventory with local defects at 3, 37 and 99, automatic approval off. Then independently confirm one eligible revision under valid publication authority. | Before review, exactly 97 await Acceptance, three remain in private Triage and zero are newly published. After confirmation, exactly one is published, 96 still await review and three remain private. Check exact IDs across all pages. No pending or private item appears in any discovery group. |
| R3.04 | Enable automatic approval on the existing queue. Separately repeat the original inventory with automation enabled before admission and all required grants valid. | Existing reviews and decisions remain unchanged. In the clean run exactly 97 eligible deterministic offerings publish once and three stay private. With independent review of manual corrections enabled, corrected proposals still need a separate reviewer. No model dispatch occurs. |
| R3.05 | Repeat the 97/3 fixture with automation off. Request resubmission for one exception and correct a different exception under the [Triage contract](docs/registration-api.md#offering-triage-commands). | The correction yields 98 ready and two exceptions before confirmation. Reject self-review and stale commands. Only an explicit request asks the provider team to change a declaration. An unchanged retry leaves the request open. A corrected submission links to its predecessor and undergoes qualification. A conflict preserves the eligible prior publication. |
| R3.06 | In a separate fully published set change only operation 37. Test replacement, replay and withdrawal. Then test a shared defect, a conflicting Native binding, optional MCP output and selector removal. | Reuse exactly 99 assessments and reassess one. After replacement 100 are eligible, after withdrawal of a different offering 99. Exclude superseded revisions. Reassess every affected dependent and preserve unrelated siblings. No partial Native visibility. Absent optional output differs from incompatible output. Removing a selector from a complete inventory archives its correction. Restoring the selector cannot reactivate it. |
| R3.07 | Race approval and rejection, change policy and revoke grants before protected writes. Interrupt around commit and reopen. | One authoritative outcome and at most one publication effect. No stale or unauthorized publication, duplicate concept or partial visibility. Preserve independent confirmation and publisher audit. Verify private history and contextual validation under restricted access. |
| R3.08 | Compare REST and MCP for identical pinned requests and grants, including a restricted reader and a broader reader. Expire the last lease, register again, withdraw and restart. | Match ordered identities, classifications, redactions and availability. Default search hides inactive offerings. Authorized catalog search can show an eligible offering as NO_ACTIVE_INSTANCE. Withdrawal hides it in both modes. Reject unauthorized catalog access. Preserve bounded errors without partial results. |
| R3.09 | Install [all four SDKs](#r2-sdk-deliverables) in clean environments. Run Python provider onboarding alongside the existing Java Provider SDK, then Python, Java and TypeScript consumer examples within each package's supported scope. | Verify provider startup, retries, lease renewal and deregistration. Confirm consumer visibility against known revisions from a mixed receipt, schema filters in both directions, Describe, ranking, timeouts and explicit denials. No fallback to wider grants or execution. |
| R3.10 | Walk through the same Manufacturing store with authenticated Web and Windows sessions in English and Italian, plus every other shipping desktop target. | Record observations per client and language for sign-in, three exceptions, first-page approval, conflicts, grant loss, policy changes, lease expiry and recovery. Verify authorization, accessibility, localization and the remaining accepted Studio workflows. Repeat the deferred D2/G1 and readability checks on the frozen builds. |
| R3.11 | Exercise Approvals under the conditions below, including the [deferred manual filter](#open-issue--manual-approvals-filter). Exercise discovery bounds and admission separately. | For the mixed inventory verify exact authorized manual matches within the existing 2,000 ms budget on repeated cold and loaded reads. Record timings and any timeout. At discovery limits require the documented error and no partial success. Preserve server budgets. |
| R3.12 | Verify log rotation, redaction, disk limits, backup and restoration. Reconcile R2 physical fault evidence against the candidate and rerun affected or unresolved cases on disposable storage. | Restore usable state with matching identities, decisions, grants and discovery. Keep credentials and private evidence out of logs. Orderly restart alone cannot qualify physical failure. Record supported recovery steps and limitations. |
| R3.13 | Run the independent demo from a separate repository using only documented release artifacts. Review operating instructions, security guidance, licenses, dependency and ontology attribution and NOTICE. | Reproduce onboarding through authorized discovery without unpublished dependencies. Record independent findings, resolve release blockers and submit the exact candidate for explicit maintainer release approval. |
| R3.14 | Qualify [optional registration assistance](#r2ai--optional-ai-enrichment-for-the-first-release) separately off and on for all four origins. Use isolated doubles first and obtain explicit permission for live tests. | Verify zero automatic requests when off or English-3 resolves the target. Require fresh Local Administrator consent after upgrade, HTTPS, bounded disclosure, revocation, provider failure, restart, backup and recovery. Confirm private unresolved proposals, unchanged approval rules and deterministic discovery. Record all [J.1/K gates](docs/adr/0036-assisted-registration.md#d341k-integrated-qualification-and-release-gates) and independent review before enabling production. |

For each row record the candidate digest, scenario and environment, actor roles, expected and observed identities or counts, command or walkthrough, redacted evidence link, reviewer and disposition. Split rows by origin, SDK, client, language or policy when their evidence differs. Count publication eligibility from the complete revision inventory, never from a bounded search page.

Use PASS for demonstrated outcomes, FAIL for mismatches and NOT_RUN for missing evidence or prerequisites. A skipped mandatory check cannot count as PASS. Any unresolved mandatory row keeps the candidate unqualified. After a fix identify the new artifacts, reassess impact under the [testing strategy](docs/engineering/testing-strategy.md) and repeat affected and mandatory fresh checks. Technical qualification alone does not authorize publication.

#### R3 performance scope

Requalify Approvals after repeated cold starts under measured CPU and memory
limits, representative inventories and grants, reassessment, competing work
and bursts. Check exact authorized pages, the 2,000 ms deadline, work and
response bounds, admission, backoff, transaction cleanup, final snapshot
checks and recovery without partial results. The R1.5 measurements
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
| R1.1 Login and secure administration | R1.1.B assessment is accepted. R1.1.C Local Administrator is accepted at `5cbdf9775f824fab8dc583d450c40513fd96d0f3`. R1.1.D is accepted at `fd9b9f11a8523964cb7a4de8a2cdad3e36e9ccde` within its documented scope. R1.1.E implements the first Flutter Login with Material 3, approved K logo, SSO PKCE, Local Administrator, bootstrap guidance, a single desktop server origin and optional Web serving. Its technical closure is accepted within its demonstrated scope at `cbcec32a5e9b8229585852dd32c2e42496a622cc`. Identity Provider administration remains deferred. |
| R1.2 Application Shell, Navigation and Internationalization | Corrected shell technically qualified within its documented scope, formally accepted by the maintainer at `9f642f9c841764afce10c7cd6931b0406ba1222f`. One Registry sidebar entry serves locally granted ordinary users; R1.10.A.2 replaces the original Local Administrator pending destination. Registry subviews require separate design approval. R1.5 supersedes the original language selector guidance. UI languages are independent of English-3 matching. |
| R1.10.A Identity Provider Administration (early administration increment) | Approved ahead of Registry. R1.10.A.1 backend scope is accepted at `af12f204a0d9c2cc6058e03aaf974dd0dda23908`. R1.10.A.2 implements the separately approved Studio workspace; its visual design is accepted by the maintainer. R1.10.A.3 qualification covers live trusted discovery, pending concurrency, offline activation safety and Web/Windows integration. Full R1.10.A is formally accepted at `b9f5d51a04290bc40c9a19b85bf570b14e93f58b`. |
| R1.10.B Users & Roles | **PASS; formally accepted by the maintainer within its qualified scope.** R1.10.B.1 backend qualification was accepted at `e835ff94846f3a62e958a6021a65fdcc240240f2`. B.1 implements persistent accounts, fixed roles, protected REST, separated managed and migrated jurisdictions, transactional audit and Local Administrator ALL for Registry and Discovery. R1.10.B.2 implements the Studio Users & Roles workspace, pending/disabled access presentation and backend-authoritative administrator navigation. R1.10.B.3 integrated qualification records accepted responsive layouts; maintainer-observed live Web and Windows account workflows; and passed packaged REST account transitions, populated Native exact-resource filtering and immediate revocation, nonempty legacy migration and protected revocation, durable audit and real administrator idle expiry. Existing release-level and scalability limitations remain. |
| R1.3.A Registry and Providers backend assessment | **Formally accepted**, including D01–D25. The accepted assessment and REST contract authorizes R1.3.B. |
| R1.3.B Required backend implementation and qualification | **Accepted within the approved scope and documented exceptions (D27–D30).** Targeted Level 2 qualification passed positive Banking module attribution through the packaged HTTPS Providers API, exact edition reference, filtering, and catalog authorization; retained Insurance and Manufacturing and the shared-FIBO combined case also passed. The authentic original format-2 OpenAPI archive and near-ceiling serialized HTTPS body are accepted limitations. An independently published successor in a different sector edition remains an explicit **R3 final release qualification** scenario; the previously qualified historical edition transfer, immutable semantic references and withdrawal history are preserved. |
| R1.3.C Registry entry page and Providers workspace | **Formally accepted by the maintainer within the documented qualification scope** at `6b4911c9abfabae7a73c5fa9893646f87be88913`. The maintainer completed visual verification and accepted the Studio interface. The governed 17-provider HTTPS fixture passed 16+1 paging, including an exact match beyond the first unfiltered page. Release Web paging and filter reset, ordinary Windows SSO and the technical results for D32/D33 remain applicable to R1.3.C. Larger-inventory performance and the unobserved timing of a publication change between capture and the final head check remain limitations. |
| R1.3.D Provider Detail | **D35 design and D36.B human-readable presentation approved.** The [R1.4 Provider Detail refinement](docs/studio-design-conventions.md#provider-detail-in-r14) supersedes the earlier five-tab navigation. The original implementation is recorded in the R1.3.D qualification; descriptive REST, governed evidence and the redesigned five sections are recorded in the D36.B qualification and visual walkthrough. Maintainer visual acceptance was granted with D40. |
| D36 Human-readable Semantic Presentation | **Approved permanent product and Studio design principle:** Karabakom is a semantic registry, not an RDF browser. Human-readable first, machine-readable on demand. Prefer functional meaning, business terminology, authoritative labels and definitions, understandable relationships and operational information; retain exact identifiers, evidence, revision pins and provenance in expandable technical details. D37 authorized descriptive REST projection, D38 supported MCP metadata handling and D39 revision-bound history were approved for D36.B on 16 December 2026. Apply the principle to all Studio workspaces without weakening semantic precision, authorization or history. D36 assessment and [D36.B contract](docs/provider-detail-descriptive-contract.md) govern the current implementation. R1.3.D visual acceptance was granted with D40; R1.3.E subsequently closed. |
| D40 Functional-first Registry | **D40 — ACCEPTED WITH MAINTAINER EXCEPTION (D46); R1.3.D visual acceptance granted.** Registry must answer what each provider does, which operations, tools or skills it offers, what information it exchanges, what that information means and what changed over time. Use authoritative business descriptions first, progressive disclosure and domain-agnostic, protocol-independent presentation. Keep exact machine references in collapsed technical details and Semantic Explorer as the ontology exploration surface. Reuse the governed four-origin lifecycle and normalized contract; do not introduce a parallel catalog or provider execution. [Studio conventions](docs/studio-design-conventions.md) own presentation details. D43 independent related-distinct activation, D44 optional governed property kind/domain/range, and D45 explicit supersession versus concurrent publication are qualified under D40 consolidation. The accepted `PROVIDER_READ_LIMIT` exception applies solely to D40 closure; the first-release blocker required D46 assessment and separately approved remediation. See the subsequent D46 and R1.3.E closures. D34 remains separate. |
| D46 Registry Read Scalability & Performance Remediation | **D46 — PASS; accepted 18 December 2026.** The maintainer accepted the Alternative D architectural direction after the 832-capability experiment and authorized D46.A Registry/Persistence, D46.B REST/Flutter and D46.C integrated qualification. [ADR 0033](docs/adr/0033-studio-bounded-read-architecture.md) records the permanent lightweight, on-demand, authorization-aware, persistence-paged and revision-consistent Studio read principles. The maintainer separately approved the provider-scoped capability ordering chain, chronological history chain, and offering-scoped contract and mapping section chain. The experiment remains reference evidence: physical ordering had 134 logical inversions, sparse filtering and provider-wide history reached the limit. Production ordering, history and same-asset multi-offering runtime paging passed focused checks. The 1,000-capability target stays waived. Production qualification covered the governed 17-contract/51-mapping single-offering oracle, sparse authorized refill on the 832 fixture, affected recovery and field-owner denial, fresh reactor, independent review, package build and authenticated Studio Web evidence. R1.3.E subsequently removed the generalized 10,000-unit rejection for Studio Provider consultation and preserved the 2,000 ms and 256 KiB bounds. No public release is authorized. |
| D47 Studio Usability & Semantic Experience | **D47 — PASS; D47.A–F formally accepted 18 December 2026.** The maintainer accepted the corrected Runtime Instances rendering and the final visual design, navigation, layout, five provider sections, technical disclosures and internationalization after reviewing the nine authenticated production screenshots, approved prototype, qualification and documented deviations. The identifier fallback, unavailable authoritative descriptions and versions, and bounded-read presentation constraints are accepted for D47. Preserve [ADR 0033](docs/adr/0033-studio-bounded-read-architecture.md), the permanent [Studio design principle](docs/studio-design-conventions.md#permanent-d47-design-principle), authorization and semantic precision. No UI redesign, subsequent roadmap implementation or public release is authorized by this acceptance. |
| R1.3.E Integrated Web and Desktop qualification | **PASS; formally accepted by the maintainer on 19 December 2026.** The maintainer completed personal visual and functional evaluation of the persistent Manufacturing demonstration and accepted the Studio Web and Windows Desktop implementation. R1.3.E qualification records resource safety, authorization, deadline and transaction cleanup, response bounds and the qualified Manufacturing matrix. The generalized 10,000-unit rejection is removed only for Studio Provider consultation. D46 and D47 historical evidence remains intact. Further memory allocation and TDB2 transaction optimization are future performance improvements, not acceptance conditions. |
| R1.4 Approvals and Provider Detail | **PASS.** On 20 December 2026 the maintainer personally reviewed the deployed Manufacturing Studio and accepted the visual design and functionality as delivered. [Capabilities contains Contract and Semantic View](docs/studio-design-conventions.md#provider-detail-in-r14). Instances and History open independently at provider scope. [Projection equivalence](docs/adr/0033-studio-bounded-read-architecture.md#decision) applies permanently. Public release remains unauthorized. Assessment, prototype, [ADR 0034](docs/adr/0034-registration-decisions.md) and qualification. Independent revision-bound confirmation or rejection of the complete association, explicit provider version intent, automatic governed publication and differential review against a provider-pinned publication or rejection. |
| R1.5 Exception Triage and Validation | **PASS WITH DOCUMENTED LIMITATIONS.** Maintainer acceptance on 21 December 2026. Implementation authorized on 20 December 2026. Assessment and qualification. Triage visual design approved. Contextual validation replaces the duplicate Tools destination. Incomplete, ambiguous or contradictory associations stay private before Approvals. Provider developers correct authoritative contracts upstream for all four origins. Human MCP supplementation is deferred. Catalog stewards create missing concepts or enrich definitions and synonyms through Semantic Editor. Repeat automatic qualification against authorized catalog and dependencies. Keep human rejection separate. No manual overrides. Preserve canonical identity, uniqueness, deterministic matching and cross-provider reuse. See [ADR 0034](docs/adr/0034-registration-decisions.md). |
| D34 Administrative Ontology Management (before R1.6) | First-release **Administration → Ontologies** workspace, exclusively for the Local Administrator. [Accepted with documented limitations](docs/analysis/d34-12-acceptance.md). Residual checks remain due before release. |
| R1.6 Enterprise Semantic Catalog and Semantic Editor | [First Studio increment accepted with limitations](docs/analysis/r1-6-semantic-editor.md). Governed catalog browsing and creation through `resolve`, plus supported revision/stewardship operations with namespace, exact-head and validation controls. Detailed graphical authoring requires its own approved design. |
| R1.7 Semantic Explorer | [Accepted with limitations](docs/analysis/r1-7-semantic-explorer.md). Separate read-only menu entry; bounded relationship exploration with graphical layout changes local to the view. Share graph presentation with Editor where justified. |
| R1.8 Semantic Quality | [Accepted with limitations](docs/analysis/r1-8-semantic-quality.md). Expected capability coverage, readiness, reuse, duplicate findings, operational coverage and bounded private proposal grouping using existing evidence. |
| R1.9 Discovery Lab and SPARQL Console decision | [Accepted with limitations](docs/analysis/r1-9-discovery-lab.md). The console is deferred. |
| R1.10 Search statistics | [Accepted with limitations](docs/analysis/r1-10-search-statistics.md). Chart Discovery response times and most frequent semantic searches. Former unfinished R1.10 screens deferred. |
| R1.11 Integrated Studio qualification | [Accepted with limitations](docs/analysis/r1-11-integrated-studio.md). Before release, complete accepted screens across web and selected desktop artifacts, authorization and negative cases, accessibility, localization, semantic isolation and packaged workflow. |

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
  - Semantic Explorer
  - Semantic Editor
  - Semantic Quality
- Discovery Lab
- Statistics (Local Administrator)
- Administration
  - Identity Provider
  - Users & Roles
  - Ontologies
  - Artificial Intelligence
  - Policies (existing controls only)

The SPARQL Console remains deferred beyond R1.

Preserve the [approved login and Enterprise Compact header](docs/studio-design-conventions.md),
original logo, pagination and green/orange/red/gray lease indicators. Keep the
language menu available in English and Italian, including before sign-in. Validation results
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

The [technical assessment](docs/analysis/d34-2-ontologies.md#backend-assessment-and-safeguards) preceded implementation. It started with [Setup's local installation, import closure, provenance and composition lock](docs/domain-setup.md)
and assessed reuse of existing edition management and engine loading. The
[administrative API](docs/administrative-ontologies-api.md) documents the supported import sources and dependency
resolution, activation timing, and recovery behavior. Runtime activation,
unrestricted remote imports, automatic dependency downloads and any specific
rollback mechanism remain outside the approved functional decision.

#### D34 micro roadmap

The maintainer accepted the D34.0 architectural assessment
against the closed R1.5 baseline `50987ef4d7413fe91d23b3df65a3fef27fa09be2`
and accepted the D34.1 assessment.
Scenario B, Recommended Enterprise, preserves a minimal protected core with
independently selectable domains within the complete distribution. The proposed portfolio
and inventory remain
subject to subsequent technical and licensing qualification. SNOMED CT
requires licensed access and vendor review. The maintainer accepted
D34.1.A technical completion
with documented licensing limitations. Existing public Git exposure requires
separate disposition. Preserve physical inclusion and history pending explicit
authorization. Unresolved redistribution remains prohibited.

* **R2 mandatory** — Resolve [embedded data rights](docs/analysis/r2-redistribution-review.md),
  obtain independent review of the documented FIBO and W3C/OGC terms,
  keep detached matching evidence excluded pending separate authorization,
  verify the [source companion](docs/analysis/r2-distribution-sources.md) against the final image, complete credits,
  and verify the complete offline bundle with all 15 ontology modules.
* **R3 mandatory** — Verify licensing on frozen artifacts and complete attribution
  and source delivery. Block public release while any mandatory hold remains.

The maintainer accepted D34.1.B.
Configuration A (protected Native alone) is the installation default. Configuration B
is the optional shared enterprise foundation, with explicitly selected Commons
modules and their required imports. C remains experimental.

The governed English-only source-language policy is approved for D34.4
and D34.5 implementation. Preserve original evidence and provenance. Accept
explicit English tags and applicable variants. Admit untagged lexical content
only within an authoritative or governed English scope. Require explicit administrator
confirmation for applicable untagged customer content. Preserve and exclude
explicit non-English evidence from matching. Never override an explicit tag.
Keep deterministic English-3, its scoring and thresholds. No language detection,
translation, multilingual engine or additional dependency.

The maintainer accepted D34.1.C diagnostics
with all findings and limitations. Optional provider-independent LLM infrastructure
is approved in principle. D34.1.D covers design,
roadmap, review and a local simulation only. Each successor requires separate
approval and predecessor acceptance. H requires verified Luna access under E,
I requires qualified infrastructure and the C baseline, J requires a favorable
benchmark decision and separately approved usage controls. K must qualify
provider-free operation too. A negative result returns to the maintainer for
replanning. D34.2 follows the limited K acceptance recorded above. D34.3–D34.12 retain their order,
licensing gates and first-release obligations before R1.6. This sequencing
creates no AI runtime dependency for ontology management or discovery.

**Permanent administrator decision.** Distinguish available, installed and active.
Installation never activates. Protect Native. Allow individual compatible sources,
sector combinations and customer or proprietary packages without official sectors
or publisher allowlists. Require technical, security, namespace and integrity checks.
Show mandatory dependencies for explicit acceptance before activation. Never add
sources silently. Permit deactivation after dependency and impact checks. Exclude
inactive sources from new matching and qualification while preserving governed
dependencies and historical publication traceability.

| Increment | Scope |
| --- | --- |
| D34.0 | Architectural assessment — PASS |
| D34.1 | Licensing and multi-sector assessment — PASS |
| D34.1.A | Technical completion accepted with documented licensing limitations |
| D34.1.B | Accepted. A default, B optional shared foundation, English-only policy approved |
| D34.1.C | Semantic matching effectiveness diagnostic assessment accepted with limitations |
| D34.1.D | AI Providers · refined [ADR 0035](docs/adr/0035-optional-ai-providers.md) and offline workspace accepted by the maintainer. Local Administrator only, dropdown configuration, twelve presets, multiple saved configurations, zero or one active per installation |
| D34.1.E | Security and governance accepted by maintainer. First-release operations require online Studio management, independent egress and disclosure controls, Setup-managed native keys and optional external custody |
| D34.1.F | Backend and isolated qualification accepted with documented limitations · Setup custody, online write-only credential set, atomic replacement and revocation, guarded intents, recovery and E requirements, shared verified protocol adapters, versioned presets and atomic single active reference with concurrency and rollback tests |
| D34.1.F.1 | Consolidation accepted with documented limitations. DNS, recovery, audit and packaged authorization. [Eleven diagnostic profiles](docs/ai-transport.md#capability-matrix). Bedrock configuration only pending native authentication decision. Live interoperability deferred to H or later. Exhaustive recovery, federation and release gates remain |
| D34.1.G, G.1, G.2 | Maintainer accepted Studio, private diagnostic transport and discovery correction within qualified scope. Live Luna connectivity confirmed after G.2. Existing limitations remain. |
| D34.1.H | H.1 permission and Luna qualification open pending final maintainer acceptance. Deployed diagnostic succeeded. Separate deployed Web, packaged Windows and audit checks remain open. No mandatory monetary declarations. Qualify each other provider separately before use |
| D34.1.I | Comparative semantic matching benchmark accepted as an experimental assessment. English-3 lexical support cannot veto otherwise admissible AI proposals. |
| D34.1.I.1 | Revised semantic qualification and benchmark accepted as an experimental assessment including its proposal architecture and documented limitations. |
| D34.1.I.2 | Structured candidate retrieval qualification accepted as an experimental assessment including findings and documented limitations. |
| D34.1.I.3 | Registration diagnostics and business context accepted by the maintainer as a diagnostic assessment with findings and documented limitations. Retain registration-wide qualification. Defer optional `businessContext` pending stronger evidence. |
| D34.1.I.4 | Classification assessment accepted by the maintainer as experimental evidence. F's 16/27 (59.3%) is acceptable within primary benchmark scope for release one. 80% remains a future objective. Semantic correctness, governance and independent human confirmation take priority. |
| D34.1.I.5 | Maintainer accepted the final experimental consolidation. The 80% objective and `businessContext` remain deferred. |
| D34.1.J | Accepted within qualified scope with documented limitations. See [hybrid matching backend](docs/adr/0036-assisted-registration.md) and isolated qualification. One whole-registration pipeline preserves English-3. Assistance defaults off. B is the assisted default. F defaults off and requires independent qualification. No partial publication. Production dispatch remains locked. |
| D34.1.J.A | Accepted backend completion within Level 3 operational qualification with documented limitations. Production dispatch stays locked. Independent Strategy F qualification deferred to K. |
| D34.1.J.B | Backend consolidation, security, concurrency and Level 3 qualification accepted within qualified scope with documented limitations. Evaluate asynchronous work by operational impact. The 100k observation alone does not block release. Integrated qualification and all production gates remain outstanding. |
| D34.1.J.1 | The maintainer visually accepted the prototype and all thirteen references on 22 December 2026. Production Flutter implementation, focused backend corrections, published Semantic View provenance and isolated qualification authorized. Implementation and qualification accepted by the maintainer within documented and qualified scope, including final visual and functional refinements. No production activation. |
| D34.1.J.1.A | Registry usability refinement implemented under “Expose meaning by default. Reveal formalism on demand.” Qualification and screenshot comparison accepted by the maintainer including final visual and functional refinements within documented and qualified scope. Assisted confirmation remains locked in production. |
| D34.1.J.2 | Unified Artificial Intelligence administration accepted by the maintainer within the documented and qualified scope, including the final visual and functional refinements to Providers and Usage. All outstanding integrated requirements remain in force. |
| D34.1.J.2.A | AI usage authorization and automation assessment accepted by the maintainer. Alternative B approved. |
| D34.1.J.2.B | Reusable authorization and simplified Usage authorized for implementation and qualification under [ADR 0036](docs/adr/0036-assisted-registration.md#d341j2-administration-ai-usage). Accepted by the maintainer within the documented and qualified scope, including final visual and functional refinements. Production locked. The administrator authorizes the permitted scope of AI usage. Karabakom automatically manages individual eligible requests. An independent human reviewer confirms the semantic correctness of the complete registration proposal. |
| D34.1.K | [Integrated qualification and release gates](docs/adr/0036-assisted-registration.md#d341k-integrated-qualification-and-release-gates) accepted for the first release only, with AI disabled. Production AI qualification remains open. |
| D34.1.K.1.B | Experimental qualification accepted within its documented scope. B2 (English-3, standard ontologies and authorized Enterprise Catalog candidates) is the preferred initial production strategy. F2 remains experimental and deferred. |
| D34.1.K.2 | Semantic errors and contradiction detection accepted as an architectural and experimental assessment. [ADR 0036](docs/adr/0036-assisted-registration.md#d341k2a-deterministic-contradiction-detection) records the permanent semantic integrity principle. |
| D34.1.K.2.A | Alternative B accepted within its qualified scope. Corrected English-3 is the production reference. |
| D34.1.K.2.B | Extended hybrid qualification accepted as a completed experimental assessment. Retain corrected English-3 and unresolved-only B2. Do not implement Alternative E. |
| D34.1.K.3 | Semantic Discovery effectiveness assessment accepted within its documented scope. For curated, confirmed and governed catalogs retain corrected English-3, unresolved-only B2, unified semantic-v2 authorization, existing Standard and Enterprise Catalog candidate retrieval, independent human confirmation, complete governed publication, deterministic discovery and current Triage. Suspend matching research. Defer new strategies, Alternative E, production F2, vector databases, embedding models, extra LLM calls and retrieval improvements. Publication criteria remain mandatory. |
| D34.1.K.4 | Private provider transport accepted within its documented scope, including residual risks and qualification limitations under [ADR 0035](docs/adr/0035-optional-ai-providers.md). |
| D34.1.K.5 | Experimental Luna qualification accepted with documented limitations. Recommendation B retained. The isolated authorization has ended. |
| D34.1.K.6 | Confidence routing and mandatory human Acceptance. Configurable threshold, association evidence, Approvals and Triage, equivalent reuse preservation, Studio and deterministic qualification. See AR.10.9 for threshold remediation and remaining calibration limits. |
| D34.1.K.7 | Governed production AI adapter integration. Address K.5 stock adapter limits, structured semantic replies, per-association confidence, malformed and incomplete responses, transport authorization, bounded inference and optional operation. |
| D34.1.K.8 | Integrated lifecycle qualification with separately authorized live Luna inference across Native, OpenAPI, MCP and A2A. Exercise real Triage, human correction, Acceptance, explicit confirmation, governed test publication, equivalent reuse, withdrawal, reacquisition and deterministic discovery. |
| D34.1.K.9 | Repeat the independent semantic benchmark comparing English-3, historical B2, Luna K.5 and integrated behavior. Measure calibration, readiness, Triage, Acceptance precision, false high confidence, correction rates, review effort, complete registration correctness, exact and broader discovery, consumption, latency and proposal variability. Compare thresholds and identify justified remediation. |
| D34.1.K.10 | [AR.10.9.E](docs/analysis/ar-10-9-ai-qualification.md#ar109e--first-release-decision) records the first-release NO-GO for production AI. The [24 December review](docs/analysis/ar-10-9-ai-qualification.md#d341k10-release-review) records the remaining K.7–K.9 evidence and review requirements. Limited K acceptance permits D34.2. Production AI remains LOCKED. |
| D34.2 | [Functional design](docs/analysis/d34-2-ontologies.md) and [Studio prototype](docs/analysis/d34-2-ontologies.html) approved. |
| D34.3 | [Ontology management backend](docs/administrative-ontologies-api.md) accepted under D34.12. |
| D34.4 | [External ontology import, language declarations and administrator confirmation](docs/administrative-ontologies-api.md#d344-customer-imports) approved. |
| D34.5 | [Semantic integration and canonical identity, governed English evidence admission](docs/administrative-ontologies-api.md#d345-semantic-preview) approved. |
| D34.6 | [Lifecycle, dependencies and governance](docs/administrative-ontologies-api.md#d346-lifecycle-and-dependencies) approved with the documented usage limit. |
| D34.7 | [Studio implementation and evidence](docs/administrative-ontologies-api.md#d347-studio-administration) approved with documented limitations. |
| D34.8 | [Retail and E-commerce](docs/multi-domain-packs.md#retail-and-e-commerce) approved with documented limitations. |
| D34.9 | [Energy, IoT and Smart Buildings](docs/multi-domain-packs.md#energy-iot-and-smart-buildings) approved with documented limitations. |
| D34.10 | [Healthcare](docs/multi-domain-packs.md#healthcare) accepted under D34.12. FHIR R5 projection tested. SNOMED CT limited to synthetic offline checks. |
| D34.11 | [Integrated qualification](docs/multi-domain-packs.md#integrated-qualification) — NOT PASS. |
| D34.11.A | [Configurable SHACL budget](docs/multi-domain-packs.md#configurable-shacl-budget) approved with documented limitations. |
| D34.12 | [Accepted with documented limitations](docs/analysis/d34-12-acceptance.md). Residual checks due before release. |

Backend gaps and unresolved design choices require reconciliation before implementation. No executable graph proof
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
