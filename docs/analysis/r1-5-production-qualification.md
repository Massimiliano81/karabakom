# R1.5 production qualification

21 December 2026 · **PASS WITH DOCUMENTED LIMITATIONS** · Level 3 milestone accepted by the maintainer. See [final verification and acceptance](r1-5-acceptance-verification.md) for combined test counts, the Windows authentication harness boundary and the final Manufacturing deployment. No public release.

See the [assessment](r1-5-triage-validation-assessment.md), [registration decisions](../adr/0034-registration-decisions.md), [management API](../registration-api.md#studio-exception-evidence) and [Studio conventions](../studio-design-conventions.md#exception-triage-and-validation).

The [protocol-native and retry checks](#protocol-native-qualification-and-retry-integrity) and earlier sections below preserve the results for each build over 38a288d91371fee95b11a9175cff9b5732ddb461. Intermediate findings, recommendations, skips and deployment details are historical.

## Manufacturing walkthrough

Open the local Manufacturing Studio, choose SSO and sign in with the existing manufacturing-reviewer account. On Windows run frontend/build/windows/x64/runner/Release/karabakom_studio.exe and connect to https://localhost:18443. Credentials remain in local custody. No new accounts or grants were provisioned.

1. Open Registry → Triage. Check selection, keyboard focus, search, filters, next/previous and narrow layout. No Home destination was added.
2. Filter maintenance-management-api. Inspect OpenAPI 3.5.0 and compare equipmentId meanings. Expand the technical path. No mapping decision is offered.
3. Inspect 3.5.1. Both thermalDriftBand and quenchLotTrace lack matches. These are requests for catalog investigation. Absence of an enterprise concept or synonym is unproven. Check 3.5.2 for incomplete schema evidence.
4. Filter equipment-diagnostics (MCP 2026-07-28). The analyzeEquipmentCondition tool lacks an output schema. Inspect maintenance-planning-agent (A2A 1.5.1) for two missing structured contracts.
5. Compare Issues with Validation results on 3.5.1. Both properties were assessed. Coverage passed, matching failed, and compiled candidate SHACL did not execute.
6. Find corrected OpenAPI 3.5.3 under Approvals and open Validation results before any decision. Keep the existing proposal, previous publication and rejection history untouched during inspection. Return to Triage to verify original failures remain private.

7. In Providers choose production-planning, select API version 1.4.0, expand Validation results and inspect the historical checks. Check that the three provider tabs are unchanged and Tools has no Validation destination.

## Earlier installation and recovery

**PASS** before deployment. Stopped the three Manufacturing containers and compared all five volume copies with their sources. Docker volume karabakom-r15-backup-b7fa0850-v3 retains installation, idp_data, idp_tls, tls, runtime_data, Compose and realm configuration. Recovery image karabakom:r15-recovery-b7fa0850. Restored the installation to an isolated volume, opened TDB2 and checked 81,564 quads with logical digest 73a7ccd80c6cbe27d3214eb4647903e41389db712cfd00f178bae49b8665a342. No production volume was replaced. For recovery, stop writers, restore each directory into a fresh matching volume preserving permissions, verify contents, then use the saved configuration with the recovery image and locally held credentials.

**PASS** for initial data preservation. The local demo authoring client reused the installed machine identity and RegistrationService on the stopped installation after isolated trials. No direct graph writes, manual associations or confirmations. Compared isolated snapshots before and after the six submissions, before interactive sign-in. All 81,563 non-counter quads remained identical. The inbox count advanced from 24 to 30 and 87 quads were added. The existing Native revision rejected a changed packet on a disposable copy with IMMUTABLE_REVISION_CONFLICT. No Native mutation was attempted on the live volume.

**PASS** before the final update. A second stopped installation backup in karabakom-r15-pre-reassessment was copied, compared and restored into karabakom-r15-recovery-check (81,651 quads). The original provider client repeated normal qualification of the ambiguous record after adding candidate edition references. Result remained EXCEPTION_TRIAGE. A fresh authenticated read returned both definitions. Final Compose override r15-compose.yaml selects karabakom:r15-candidate, image sha256:67b6c469db79579350bd13376c18f62a43474359af757d182ef1d6cd1c18dd96. Use the existing protected Compose environment and both compose.yaml and r15-compose.yaml for recreation. The running main.dart.js matched the release build (SHA-256 47c7968b1d2831b39857a40419d74c6cbc3e714e49dd8e528b480eaee8e9ec09). Normal Windows app.so SHA-256 b7403a9411ab24a5cbd0a0a6b86b31c5fb73a897069d5f68a072f725986fde9f.

## Earlier verification record

Logs and private captures are local under .local-demo/r1-3-e/. No access tokens or passwords belong in this record.

- **PASS** offline Java 27 Maven package with -pl libraries/karabakom-server -am, selected RegistryTest, RegistrationTest, ProviderHttpTest, ProviderReadBudgetTest, QualificationEvidenceCodecTest, EnglishCatalogAssessmentTest and AuthorizedSupplementTest, 44 tests (r15-complete.log). After the final legacy outcome guard and additional resource-only and catalog-only denials, three affected Native, MCP and A2A cases passed again (r15-review.log). These are reruns, not additional unique tests. The 65 MCP registrations had two missing output schemas each. Exact IDs and revisions across five filtered pages matched the submitted set and journal after restart. A corrected tool was excluded. The initial scale insertion disrupted an older first-page assertion. Moving scale intake after that assertion retained its coverage. A fixture grant replacement originally renamed a human reviewer. The narrowed replacement restored the existing YAML subject.
- **PASS** authenticated Keycloak checks (r15-verify.log). Nine visible exceptions agreed across complete traversals at sizes two and four. Checked MCP filtering, provider/category search, empty date range, both sections and two definitions. The three visible pending registrations were disjoint, including the corrected revision. An earlier Approvals read returned HTTP 504 during concurrent builds. Queue state is now checked before evidence expansion and date bounds before expensive review. Final traversal passed under the existing deadline. This does not certify high concurrent load.
- **PASS** Keycloak Web and Windows Triage issue and validation captures. Windows used a separate Flutter capture entry point over the same application sources, real authorization code flow and loopback callback, with an automated browser launcher. The normal Windows release build was compiled separately. No production authorization decisions were mocked.
- **PASS** Flutter analysis, 61 tests and two existing skips, Web and Windows release builds (r15-analysis6.log, r15-tests6.log, r15-web6.log, r15-windows6.log). The focused test asserts no unselected detail request, pinned issue loading, narrow layout and removal on denied validation. Earlier viewport, timer cleanup and material ancestor failures were corrected.
- **PASS** independent implementation, architecture and security review performed by a separate agent, followed by author remediation. Findings covered leaked candidates via older inspection APIs, lookahead authorization, rejected alternatives, evidence bounds, cancellation races, stale tab state and overclaimed checks. A final legacy coverage finding prompted a guard against showing completed checks for older fail-fast records. Independent review was read-only.
- **NOT_APPLICABLE** to this change are new ontology editions, OWL axioms, shape definitions, graph composition and matching algorithms. Semantic regression scope covers the existing English-3 assessment, retained decisions, supplemented contracts, publication and discovery boundaries.

### Local authenticated captures

Before the design decision, the Web run recorded five successful Triage POSTs for opening Triage, selecting the registration, opening contextual results, opening the standalone tool and selecting its result. Resizing required no extra requests. See r15-shots.log and r15-desktop.log. The following private images stay in the ignored local demo directory.

- Web and Windows issues and contextual validation captures, plus the narrow layout and retired standalone view.

## Contextual validation revision

The [interpretation guide](../registration-api.md#interpreting-validation-results) distinguishes technical completeness, schema validation, coverage, matching, publication and governance. The earlier capture of a standalone destination is superseded. No historical outcomes were backfilled.

- **PASS** Level 2 targeted regression within the open Level 3 milestone. Java 27 offline Maven package with the same seven named suites above, 45 tests (context-final-java.log). Included stale pending pins, mixed failures, incomplete historical evidence, exact concurrent publications, traditional validation, unknown and withdrawn publication IDs. Scope covers interpretation of existing semantic evidence. Changes to matching, ontology editions, shapes and persisted data formats are **NOT_APPLICABLE**.
- **PASS** Flutter analysis and 62 tests with two existing skips (context-check-analysis.log, context-check-tests.log). Initial failures identified a missing client route permission and changed sidebar goldens. Added the exact describe route, verified visually affected pixel bounds and stored eight [new baselines](evidence/r1-5/) without overwriting D47. Tests cover six display states, contextual loading, incorrect publication rejection and denial. Fixed analyzer findings. Web and Windows release builds completed.
- **PASS** Independent critical review identified publication chain and response validation gaps. Bound confirmed outcomes to the publication and exact confirmation. For traditional publication inspect the corresponding approval and validation. Reject changed heads and malformed result envelopes. Added negative tests for withdrawn and mismatched publications. Remediation reviewed by the author.
- **PASS** Recovery rehearsal before rollout. Stopped the three Manufacturing containers, copied and compared installation, idp_data, idp_tls, tls and runtime_data in karabakom-r15-backup-67b6c469-v3. Saved Compose files and realm configuration. Recovery image karabakom:r15-recovery-67b6c469. Restored a separate installation and opened TDB2. The post-update comparison before interactive login matched 81,652 quads and digest dc3b74b302a9c8e8d1451dd1f66ac14995daaebcb27b41936c3c619352c313c1 (context-backup.log and context-after.log). The previous runtime container referenced the old Studio network namespace and failed to restart. Recreated it with its existing image and volume against the replacement Studio service. Retain the protected Compose environment and use the saved r15-compose.yaml with the recovery image for rollback.

### Installed revision and authenticated workflows

- **PASS** Deployed karabakom:r15-context (sha256:572e5a43414f60173c09be7573b4d48362e354b51735f7e7e6ea2489f98cc574) with compose.yaml and context-compose.yaml in the existing protected demo. Recreate Studio and runtime-client together. The initial Web build omitted local CanvasKit and timed out at startup. Rebuilt with `--no-web-resources-cdn` and redeployed. HTTPS main.dart.js matched the release SHA-256 1eae9aab15a24e94ab1d255922f9beada4c47b4124adda251d5d7a64a8f7b051. Windows release app.so SHA-256 2374ca2c5ed33c301ef7694fcff489765171dcad8ebcfde94859bf1c48c67680.
- **PASS** Authenticated Keycloak checks (context-warm-verify.log) traversed nine exceptions with page sizes two and four and three disjoint pending proposals. OpenAPI 3.5.1 had two issues with coverage PASSED and matching FAILED. Verified exact qualification pins and SHACL results on all three pending and SHACL results for three production-planning publications. No schema outcome inferred. The unfiltered Approvals read timed out on cold access (HTTP 504), including an initial Windows run. Subsequent reads succeeded under the unchanged deadline. Cold performance remains a limitation.
- **PASS** Authenticated Web and Windows workflows on the installed service for Triage Issues and Validation results (3.5.0), pending 3.5.3 and production-planning 1.4.0. Web automation required separate passes after selector timeouts. See context-shots.log, context-shots2.log and context-shots3.log for individual requests. Windows used the existing separate Flutter capture entry point with real SSO and the same Studio application code. The normal Windows release was built separately. Local private images use context-web- and context-desktop- prefixes in the ignored demo directory.
- **PASS** Final stopped installation comparison after authenticated checks (context-preserved.log). All 81,652 quads accounted for. Only reviewer lastLoginAt and version changed. No confirmation, rejection, supplementation or new admission was submitted. Studio, identity and the runtime client are running with their existing volumes.

## Enterprise Compact and authenticated header

20 December 2026 · Intermediate build · Level 2 targeted presentation qualification
within the ongoing R1.5 milestone. The [permanent standard](../studio-design-conventions.md#enterprise-compact)
applies across authenticated Web and Windows. All previous limitations below
remain open. No D34 or R1.6 work was performed.

### Measurements

**PASS** for matched Web captures. Edge at default 100% zoom, device scale 1,
same demo, reviewer and local administrator, expanded sidebar where applicable.
Count entries with readable content before scrolling, including group headings.
The Web gallery covers Providers, production-planning detail, Approvals, Triage,
Identity Provider and Users & Roles. The private local file
`.local-demo/r1-3-e/Enterprise-Compact.html` includes the 30 pairs and ten
supplemental Windows pairs at 1264 × 681. The Windows comparison uses the
earlier contextual-validation captures as a visual baseline only.

| Web viewport | Providers before → after | Admin navigation before → after |
|---|---:|---:|
| 1366 × 768 | 7 → 10 | 11 → 14 |
| 1440 × 900 | 9 → 10 | 13 → 14 |
| 1920 × 1080 | 10 → 10 | 14 → 14 |
| 2560 × 1440 | 10 → 10 | 14 → 14 |
| 390 × 844 | 2 → 3 cards | Drawer in both |

The first desktop data row starts at y=258 instead of 349, a 26% reduction.
Single-line rows occupy 40 px compared with 60 px for the previous two-line
layout. The 1366 baseline shows all text in the seventh row with its bottom
edge just outside the viewport. The page has ten providers. Reviewer navigation
already fit all nine entries on desktop. Navigation pitch fell from 62 to 40 px.
Live lease observations and login times can change between captures.

### Verification and installation

- **PASS** Flutter analysis and 62 tests. Two historical capture tests remain
  skipped. The [12 reviewed goldens](evidence/r1-5/enterprise-compact/) preserve
  previous D47 and R1.5 references. The Windows widget fixture loads the SDK
  Roboto font for deterministic rendering. The first run exposed obsolete
  references and an ambiguous account selector. Candidate review caught theme
  interpolation and resize failures. Independent review identified sidebar
  contrast, input height, font and touch-target issues and rechecked fixes.
  Follow-up checks exercise the 900 px card layout, keyboard focus, 200% text,
  long identity and sector labels, single, multiple and absent sectors.
- **PASS** Web and Windows release builds. The Studio-only image
  `karabakom:r15-compact` (sha256:3dc9d7da68b50636d09607cf1cff0c114a148e86c2e0afe79f132a4b52e13fb9)
  layers local Web assets over the previously running image. Use the existing
  protected Compose environment with `compose.yaml` and `compact-compose.yaml`.
  HTTPS main.dart.js matched SHA-256 `c1b3f8e1bdb66411e3eee1161dec4cc3724a5d3588c2225185c9bd92319226b2`.
  Normal Windows app.so SHA-256 `88b529762bf2fcf49fa2c977174415e5b7b83e8bf451da42043ccc33c3e64d43`.
- **PASS** Authenticated Web and Windows SSO. Windows used the separate capture
  entry point with the current application sources for Triage issues and checks,
  the 3.5.3 proposal and published 1.4.0 checks. Administration was captured on
  Web with the local administrator. The live installation reports zero installed
  ontology sectors. The verified reviewer session has no available name or
  username claim. The header omits the sector and uses the subject, with its
  full value in the menu. The demo label and credentials were never used to
  infer these fields.
- **FAIL** First cold Approvals request returned HTTP 504. **PASS** on warm
  retry. Selector timeouts required separate capture passes. Authenticated
  traversal confirmed nine exceptions, three disjoint pending proposals and
  checks on three published versions. See `compact-after.log`,
  `compact-approvals.log` and `compact-verification.log` under the ignored
  demo directory. No deadline or business behavior changed.
- **PASS** Before deployment, stopped and compared all five volume copies in
  `karabakom-r15-backup-572e5a43-v3`, verified Compose, override and realm
  copies, tagged `karabakom:r15-recovery-572e5a43` and opened the isolated
  installation restore. Use the earlier recovery procedure with the saved
  `context-compose.yaml` and recovery image. After authenticated workflows the
  stopped comparison accounted for all 81,652 quads. Only reviewer lastLoginAt
  and version changed. See `compact-backup.log` and `compact-preserved.log`.
  The existing Studio, identity and runtime client containers resumed.
- **NOT_RUN** Full production release qualification, independent recovery of
  the entire identity stack and a live installation with a named sector or
  profile claim. **NOT_APPLICABLE** to this presentation change are new REST,
  ontology, semantic matching, persistence or registration contracts.

## Final login redesign · 20 December 2026

Level 2 targeted verification within the open Level 3 milestone. The maintainer
approved the mockup. This record leaves all earlier functional and technical
gaps open. The change covers shared Flutter presentation, English resources,
tests and [design conventions](../studio-design-conventions.md#login).
Authentication services, browser bridges, storage, policy and TLS are unchanged
from the working baseline.

| Live Manufacturing workflow | Evidence |
|---|---|
| **PASS** Web, 1280 × 720, and narrow, 390 × 844 | Private capture retained locally |
| **PASS** Edge with real Keycloak, manufacturing-reviewer, Providers then Triage | Private capture retained locally |
| **PASS** Web Local Administrator, invalid secret rejected with HTTP 401 and visible error, successful retry returned 204 | Private capture retained locally |
| **PASS** Normal Windows release, HTTPS connection, SSO through default Brave and loopback on 127.0.0.1 port 8398, existing browser session | Private capture retained locally |

### Checks and review

- **PASS** Fresh Flutter analysis, scoped formatting, 65 tests with two historical
  shell and identity capture skips. The [three login goldens](evidence/r1-5/login/goldens/)
  use the Windows platform variant, SDK Roboto fixture and reduced motion.
  Coverage includes bootstrap, missing Desktop client, server change, password
  visibility, rejected credentials, loading, keyboard menu operation, 320 px at
  200% text, inactive/resumed ticks, reduced motion and disposal. Earlier runs
  caught a damaged ellipsis, missing Windows fixture font and an offscreen tap
  requiring scroll. All three were corrected before final verification.
- **PASS** On deployed Web, aborting the first configuration read exposed Retry.
  Retrying reached the configured choices. Two frames 1.15 seconds apart were
  identical with browser reduced motion and different with normal motion.
  The opened menu showed English only. The browser text locator missed the
  menu, confirmed visually. An exact administration label timed out, so the
  follow-up checked the rendered workspace and partial navigation label.
  The first retry harness expected Desktop's HTTP 200. Rerunning against the
  Web 204 contract confirmed successful entry.
- **PASS** Direct comparison with the supplied 1672 × 941 mockup and independent
  UI review of source and screenshots. The split, white space, cyan headline,
  teal primary action and disclosure follow the reference. The original logo,
  platform typography, Material graph glyphs, version footer and Desktop server
  controls are intentional. Review led to separate node and pulse layers,
  full-width paths on wide displays, remasking on submission and Windows
  golden coverage. Independent recheck found no remaining material UI findings.
- **FAIL** Whole-tree format check reported pre-existing differences in
  provider_detail_screen.dart, auth_service.dart and registry_screen_test.dart.
  These files were left untouched. **NOT_RUN** Fresh Windows browser credential
  entry, a GPU benchmark, Linux, macOS and full release qualification.
  **NOT_APPLICABLE** New semantic, backend or persistence contracts.

### Deployment and preservation

- **PASS** Before replacement, copied and compared all five stopped volumes,
  Compose files and realm into `karabakom-r15-backup-3dc9d7da-v3`. Opened an
  isolated installation restore with 81,652 quads. Retained
  `karabakom:r15-recovery-3dc9d7da` and the saved `compact-compose.yaml` for
  the earlier recovery procedure. Full identity-stack restoration remains open.
- **PASS** Web and Windows release builds. The protected Manufacturing Compose
  environment uses `compose.yaml` and `login-compose.yaml`. Only Web assets
  were layered over the previous Studio image. Image `karabakom:r15-login`
  has SHA-256 `c892b53c73cd5994ad726aab0e586e0138cb92c0826846348ebf8e1c07d2adc9`.
  Windows Schannel curl could not check local certificate revocation. Trusted
  Edge returned HTTP 200 and matched the built main.dart.js SHA-256
  `4ba0dd6e63cd339c573c6e8d2b0e90b59bd2c0e71c83584d61213562423c480e`.
  Windows app.so SHA-256
  `24eae72ace025ad35a6798fb067c605a5546eabc5e417645b4a9a3c47c4989ee`.
- **PASS** After authenticated walkthroughs, stopped comparison accounted for
  81,652 quads. Only one human record's lastLoginAt and version changed.
  Publications, proposals and Triage data were preserved. Runtime restart
  initially failed because it shared the previous Studio network namespace.
  Recreated the runtime client with the same image and runtime_data volume,
  verified the new namespace, six registrations and subsequent renewals.
  Recreate both services together on future Studio replacements.
  Local logs under `.local-demo/r1-3-e/` include `login-backup.log`,
  `login-final.log`, `login-second.log`, `login-retry2.log`,
  `login-motion.log` and `login-preserved.log`.

## Final remediation and qualification

21 December 2026 · Intermediate build · Level 3 on the working tree identified above. D34 and R1.6 have not started.

### Scope and correction authority

The maintainer superseded human MCP schema entry for the first release. See [ADR 0034](../adr/0034-registration-decisions.md#first-release-correction-authority) and the [provider instructions](../registration-api.md#first-release-technical-corrections). **NOT_APPLICABLE** to R1 are manual contract editing, human supplementation, delegated ownership and new public supplementation APIs. Human supplementation is deferred. Studio directs technical defects to provider developers. Stewards retain separate catalog responsibilities.

Two compatibility mechanisms were identified before changing guidance. The existing MCP route can qualify a separately supplied schema while leaving the source catalog untouched. It remains enabled for provider clients. The A2A adapter emits MISSING_STRUCTURED_CONTRACT for each advertised skill. The existing A2A provider route accepts the authoritative structured contract separately. Both retain ownership and client binding. The product cannot enforce corrected-source-only submission while preserving those mechanisms. **NOT_RUN** for a card-only correction reaching Approvals because this profile has no such path. Accept the provider-authored companion contract as the supported A2A route or decide a future contract change separately. No live exception was supplemented.

### Registration and validation

| Area | Evidence and result |
| --- | --- |
| Native | **PASS** RegistryTest.nativeHttpAdmissionReachesDurablePendingConfirmation. On an isolated governed installation with an existing publication, submit a new binding without the output schema and output selector over HTTPS. Submit binding revision 2 with both restored. The listener automatically qualifies both. The provider declares COEXIST over authenticated HTTPS. Reopen TDB2 and verify private INCOMPLETE_TECHNICAL_CONTRACT on revision 1, exact binding, skipped downstream gates, corrected revision alone of the pair in Approvals, no confirmation, unchanged published head and receipt. Intent is a separate prerequisite for queue visibility. |
| MCP | **PASS** RegistryTest.externalProductionPublicationAndDiscovery. Submit missing output first and then an authoritative complete catalog through the provider HTTP route with a fresh attempt and key. After reopening, the first is private and the second pending without confirmation. Review and independent confirmation exercise publication. The missing tool and 65 additional two-tool failures match the filtered journal set after restart. Separate compatibility tests retain original bytes and deny foreign access. |
| OpenAPI | **PASS** Isolated unresolved and corrected submissions, journal reopen, independent approval and publication regression. In the restored Manufacturing data, 3.5.0 retains both candidate definitions, 3.5.1 has two assessed unmatched properties, and 3.5.3 is pending and disjoint from Triage. |
| A2A | **PASS** for incomplete card, provider-authored skill contract, denied foreign correction, requalification, review and publication via the existing compatibility mechanism. No claim of inline schema support. |
| Access and isolation | **PASS** Pinned detail, stale revision, resource-only and catalog-only denials, reviewer independence, host restart, interrupted publication, concurrent publication and transaction deadline tests. The new bounded catalog read agrees with authoritative lookup on a capability and a class, rejects the wrong graph and denies an ungranted principal. |
| Semantic scope | **PASS** Existing normalized operation and position evidence, strong/ambiguous/unmatched decisions, canonical identity, active edition, compiled candidate validation and private/public separation. **NOT_APPLICABLE** New OWL axioms, shapes, import closures, matching rules or graph composition. |

**No result recorded.** The UI maps absent or unknown keys to this label. Authenticated checks of nine historical exceptions, three pending proposals and three production-planning publications agreed with retained evidence. No dropped supported REST field or rendering error was found in the sampled records. No separate schema validator report is persisted. Version-two compiled evidence proves completion of nine gates, including aggregate SHACL and required references. A traditional publication requires matching approval, validation and effect pins and proves fewer gates. Neither supplies independent schema validation. A combined publication failure cannot identify the failed subcheck. Do not infer shape outcomes, synonyms or nonexistent concepts.

New private failures now persist bounded checks when they fit. In particular, rejecting the first incomplete binding prevents coverage and matching. A stop before compilation prevents candidate ownership and dependency verification. Earlier intake checks are separate. Missing evidence on old records remains unknown. Partial multi-binding failures cannot establish that earlier bindings were skipped. The projection only accepts recorded skipped outcomes for the additional gates. At the existing text limit the diagnostic inventory takes priority. No historical backfill or new validation service was introduced.

### Approvals latency and recovery

**FAIL** reproduced before correction. Unfiltered Approvals on a cold restored JVM exceeded 2,000 ms. Two of three pending proposals required reassessment because their evaluated heads differed. Each allocated about 811 MB during current-qualification checks. Contract normalization accounted for at most 2 MB in the observed slow path. Reusing the vocabulary index alone still allocated about 1.61 GB per page and timed out. That experiment was discarded. Replacing full catalog views alone reduced warm allocation to about 776 MB but still produced a 2,017 ms cold timeout. Repeated snapshot membership validation was the other major cost. With both fixes the same read allocates about 170 MB warm. No cross-request cache, increased budget, skipped reassessment or new persistence index was introduced.

The read now lazily reuses only the verified immutable head of the owning transaction. Membership iteration charges the deadline budget and closes on failure. Capability checks validate the namespace grant, unique active graph and named-graph type. Decisions still use the authoritative catalog. The transaction scope ends before release authorization and the final head check. [ADR 0033](../adr/0033-studio-bounded-read-architecture.md) remains in force.

| Check | Observation |
| --- | --- |
| Instrumented baseline | **FAIL** 2,210 ms cold, 6,170 ms process CPU, 785 MB before timeout. Warm 973–1,445 ms and 1,693–1,696 MB. Three simultaneous reads took 1,751–1,752 ms. |
| Quiet final JVMs | **PASS** Three cold reads took 1,236, 1,420 and 1,233 ms with 198 MB each and 7,010–8,380 ms process CPU. Six warm reads took 203–278 ms and 171–173 MB. Nine concurrent reads in groups of three took 268–305 ms. Post-burst reads took 169–195 ms. |
| Concurrent build activity | **FAIL** Two of three cold probes exceeded the deadline at 2,001 and 2,084 ms. Both recorded two transaction entries and two ends by the cleanup sample. **PASS** subsequent reads in 637 and 835 ms. Build overlap was observed, without proving a specific CPU scheduling cause. |
| Packaged authenticated HTTPS | **PASS** Three service restarts on the same isolated volume. First unfiltered reads took 592, 1,136 and 885 ms. Immediate warm reads took 260, 325 and 319 ms. Each three-client burst returned two HTTP 200s and one admission HTTP 429. Each throttled call succeeded after backoff. All successful pages were exactly equal across restarts. Recovery reads took 158, 242 and 152 ms. No HTTP 504 in this series. |

[Per-request measurements](evidence/r1-5/approvals-measurements.csv) cover the direct registry probes. To reproduce, restore the 3dc9d7da backup installation to a disposable volume, use Java 27 and a current authenticated reviewer with the same grants, open the owned store, bind human authorization and issue unfiltered pending reads with pageSize 8 and a fresh ProviderReadBudget. In each fresh process issue one cold, two warm, three simultaneous and one recovery request. Sample System.nanoTime, process CPU and total thread allocated bytes around each call. Count TDB2 executeTransaction entries, dataset ends and authenticatedContext checks in instrumented copies only. Sample totals after each group with 300 ms for cleanup. Burst counters are group totals on the last row. CPU and allocated MB are process-wide deltas, overlap during bursts and must not be summed. CPU may exceed wall time. Budget units increased from 63 to 2,109 because graph membership is now charged. Each successful isolated request recorded 11 transaction entries, 11 ends and 532 authorization checks. Each quiet JVM ended the series at 77/77 and 3,724 checks. The final probes used the packaged 4 GB and 256 PID limits. The earlier baseline used Docker defaults. Compare allocation and path counts separately from wall time. No production capacity claim follows.

### Integrated verification and preservation

**PASS** Java 27 offline Maven `mvn -o -B clean verify` on all 23 reactor projects in 5 min 44 s. Seven test summaries total 997 tests with zero failures, errors or skips. The earlier selected 58 tests across eight suites are included in that count. **PASS** `python tests/packaging/verify.py --sdk-native-only` against the verified reactor artifacts in disposable installations. During development a null ScopedValue fallback broke ordinary installation creation. An explicit binding check fixed it. The comparison test initially invoked readApprovals on the generic store type. It now uses the journal interface. Both corrections precede the successful full run.

**PASS** Flutter analysis and 68 tests, with two pre-existing historical capture skips. The suite includes Enterprise Compact goldens, revised login, narrow layout, authorization loss, historical missing evidence and provider-developer guidance for Native, MCP and A2A. Web release used the local renderer assets and /studio/ base path. The earlier CDN build failed to reach the login screen. Web and Windows release builds succeeded. The build reported an optional Cupertino icon font warning. No graphical redesign was included.

**PASS** Authenticated Edge with real Keycloak SSO against the isolated service. Map the registered Web origin to loopback port 28443 in the test browser only. The served main.dart.js matched the final build. Inspect both A2A skills, the missing MCP output and affected tool, ambiguity, contextual validation and pending 3.5.3. Earlier text selectors missed tab controls. Final capture used the visible tab positions and verified the resulting screens. **PASS** Windows capture entry point, same application Dart sources verified byte-for-byte, real browser SSO and loopback callback. Reached Triage, Issues, Validation results, Approvals, 3.5.3 and production-planning 1.4.0 publication validation. The normal Windows executable was compiled separately. The test launcher drove sign-in and navigation. No claim of manual sign-in through the shipping executable.

**PASS** The packaged restart series used candidate image 481aad10106d55bb3c8cb51932ce2f59d7f3b5198e3a6f57615d9f18fd92de61. The final A2A guidance changed Web assets only. Image 295ed891fc6aa7ed1d344ffd82527f26a1e6bc3b8672b0a4f655521912c702bb retained the same backend. The unpacked Persistence, Registry and Server JAR entries matched the final reactor byte-for-byte. Final Web main.dart.js SHA-256 623ad5ccd64d1064d60c54da53bd3d32e5512114d572b7c142414aa9af0da570. Normal Windows app.so SHA-256 5d040c6ad6e425dbd51a14730e929b14f56bd3d466a7b8387668588cafab2e94.

**PASS** The Manufacturing stack remained running. No demo replacement, provider submissions, decisions, credential changes or grant edits were performed there. Existing identity services were used for authentication. The two restored copies each contained 81,652 quads after shutdown. The one differing human record had changed login time and version. Its managed collection differed in serialized order. Typed comparison after normalizing login time and version established equality of the remaining fields. All other quads agreed, including publications, pending approvals and Triage. The disposable service, network and two installation copies were removed after comparison. The source backup was mounted read-only.

**PASS** Independent critical review and recheck covered provider intent, transaction lifetime, authorization, catalog equivalence, evidence, UI advice and measurement accounting. The review rejected direct fixture declaration without provider authorization and eager expansion on Triage. The final code uses authenticated intent, lazy scoped verification and direct catalog equivalence tests. No outstanding material review finding. Source and diff inspection by the implementer is separate self-review.

Local evidence under `.local-demo/r1-3-e/r15/probe/` includes `reactor.log`, `gate3.log`, `packaged-sdk.log`, `stats.log`, `final.log`, `quiet.log`, `stress.log`, `analyze-final.log`, `flutter-final.log`, `web-final.log`, `windows-final.log`, `desktop-final.log`, `ui4.log` and `compare-final.log`. Authenticated screenshots remain local. The aggregate CSV above contains no credentials or user identifiers.

### Disposition

**Intermediate recommendation for maintainer review.** Previously unqualified Native and upstream MCP cases and affected security, semantic, restart, transaction and UI checks ran fresh. Earlier captures and backup reports remain historical. No historical run substitutes for a fresh affected check. The UI-only A2A wording revision left backend binaries, fixture and service settings unchanged. The same REST paths were exercised by both final authenticated clients.

**Residual risk.** The cold deadline can still expire during simultaneous builds. Do not claim guaranteed cold latency under contention. The maintainer subsequently deferred this contention case to mandatory R3 requalification. Keep the 2,000 ms deadline and fail closed. Schema reports, per-shape results, exhaustive diagnostics on older attempts and card-only A2A repair remain unavailable. These limitations must not be presented as successful checks. R1.5 remains a first-release gate pending maintainer acceptance. No later increment is authorized by this report.

**NOT_RUN** Full release packaging and historical upgrade matrices, extended publication-duration profile, exhaustive permissions and catalog changes, production-scale multi-user stress, independent restoration of the entire identity stack and personal maintainer acceptance. These exceed the exercised R1.5 paths. No public release recommendation.

## Protocol-native qualification and retry integrity

21 December 2026 · Level 3 · **Historical candidate**. This section supersedes earlier candidate recommendations and missing-schema expectations. It covers the working tree over 38a288d91371fee95b11a9175cff9b5732ddb461, including the pre-existing R1.5 changes.

### Responsibility and evidence

[ADR 0034](../adr/0034-registration-decisions.md#protocol-native-semantic-qualification) records an **accepted first-release architectural limitation**. Providers own logical consistency, satisfiability and functional correctness. The [impossible required field](r1-5-final-compatibility-assessment.md#isolated-verification-and-independent-review) can pass bounded structural checks. Successful semantic qualification, SHACL and confirmation do not certify functional correctness. No additional constraint consistency checks were introduced. Existing syntax coverage remains bounded, including the previously observed duplicate required-name limitation. No ontology, shape, graph composition or reasoning changes were made.

**FAIL before correction.** On Java 27, RegistryTest.externalProductionPublicationAndDiscovery used synthetic identities, disposable TDB2 and an isolated loopback listener. A new supplement UUID with the same authoritative bytes raised AMBIGUOUS_SKILL_SUPPLEMENT on pending MCP reconstruction and on A2A requalification. A second uncorrected run checked A2A eligibility immediately after the write and observed false after a positive publication check. Both failures precede production edits.

The writer now compares evidence within the owned source, original and target before commit. Distinct attempts retain separate receipts. New verified retries stay outside the effective reconstruction set. Older identical evidence compares byte-for-byte, and conflicting history fails closed. Decisions pin the effective set in the writer transaction. The workspace still consumes bounded capacity per new UUID and enumerates receipt keys. Exact attempt replay remains preferable.

**PASS focused checks.** Java 27 offline Maven with the Server module and dependencies, RegistryTest#externalProductionPublicationAndDiscovery+protocolNativePublication, AuthorizedSupplementTest, *AdapterTest and NormalizedTechnicalContractTest. The 77 tests exercised protocol intake, mandatory inputs, unsupported declarations, optional directions, matching, publication and discovery. An initial assertion incorrectly required unrelated A2A diagnostics to disappear. Another expected a card-only inventory result in compatible. The corrected checks preserve other findings and require conditional visibility with no invented input compatibility. Triage pagination now uses unsupported declared MCP outputs, preserving the 65-attempt negative traversal.

**Independent critical review.** A separate read-only reviewer identified missing scope and client checks, races at qualification and rejection, an unsupported A2A input guarantee and duplicate reconstruction cost. The reviewer rechecked the corrections and found no remaining production blocker. The author added stronger foreign-provider, namespace loss and audit-count checks following that review. The reviewer did not run the builds.

**R3 mandatory.** Requalify Approvals after cold restart under bounded contention and bursts on frozen artifacts. Check exact authorized pages, retry and recovery, transaction release and no partial results. Retain the 2,000 ms deadline, admission, work and response budgets, validation and snapshot checks. No capacity guarantee follows. This activity used disposable data only and did not open, upgrade or replace the Manufacturing installation.

### Final verification and recommendation

**PASS ordinary reactor.** Temurin 27.0.1, Maven 3.9.11, Windows 11, `mvn -o -B clean verify` in 5 min 53 s, 23 projects. [Surefire XML totals](evidence/r1-5/protocol-native-reactor.csv) cover 1,041 tests, 1,040 successful, zero failures or errors and one skip. The Security summary appears at WARNING level. **NOT_RUN** KeycloakCompatibilityTest required a separate live token fixture. Signed test identities exercised the production authorization checks. The independent reviewer inspected production code separately from this run.

| Boundary | Permanent evidence and observation |
|---|---|
| Native and OpenAPI | RegistryTest.nativeHttpAdmissionReachesDurablePendingConfirmation includes concurrent exact startup retries, stable registration and publication, fresh OpenAPI acquisition with eligible confirmation reuse, changed source, private failures, review and recovery. |
| MCP and A2A | RegistryTest.externalProductionPublicationAndDiscovery covers concurrent first MCP supplements and both protocols after publication, exact startup and fresh attempts, two immutable receipts for one effective assertion, conflict refusal, changed evidence, unchanged qualification and publication, confirmation inheritance and live eligibility. Tests deny a different provider with integration scopes, a token lacking write and a restored installation with the namespace removed. A closed installation copy is reopened at a new path and retried before that restriction. |
| Semantic and discovery | RegistryTest.protocolNativePublication confirms and discovers MCP with input only and A2A without a companion. The fixtures assert two and one semantic targets respectively, no invented output association and no positive field guarantee from a card. Late first assertions fail. Adapter and acquisition tests retain explicit emptiness, unsupported declarations, revision and owner checks. Compilation and publication exercise applicable SHACL. **NOT_APPLICABLE** new ontology or reasoning qualification. |
| Runtime | RegistryTest.fourthProviderAndOfferingWithdrawalPreserveExactHistory exercises multiple replica leases and historical pins. The separate packaged rehearsal uses simultaneous providers and independent restart. These checks cover runtime identity separately from concurrent submission threads. |

**PASS packaged Native.** `python -X utf8 -B tests/packaging/verify.py --sdk-native-only` exited zero against the verified reactor artifacts in disposable installations. HTTPS registration replay, runtime lifecycle and inspection covered up to four providers. MCP and A2A used the production listener on isolated loopback and direct service checks. **NOT_RUN** a new packaged four-origin campaign or historical upgrade matrix.

**PASS Studio.** Regenerated English localization, `flutter analyze --no-pub`, 68 successful Flutter tests and two existing capture skips. Release Web used /studio/ and local renderer assets, with the existing optional Cupertino font warning. Windows release compiled. Web main.dart.js SHA-256 0fe2731721c8faf2f81657c1ee35dd03d9c972972d2ba8995ed78ae49f161e8d. Windows app.so SHA-256 ddaeb1a427354d70d79ad6b954bd871c66e4c409d94449bb1332fd5a54fec5a3. **NOT_RUN** a new interactive SSO walkthrough. Prior authenticated screenshots describe the earlier build only.

**PASS self-review.** Checked the affected changes against the dirty entry baseline, resolved the registration YAML supplement reference and ran `git diff --check`. Local run logs are in the Windows temporary directory under kb-r15-38a288d9 (repro, direct, pass1–3, reactor, packaged, analyze, flutter, web and windows). The repository stores sanitized aggregate results only.

The maintainer accepted the subsequent [final qualification](r1-5-acceptance-verification.md#final-maintainer-acceptance) with documented limitations. This milestone authorizes no release or later increment.
