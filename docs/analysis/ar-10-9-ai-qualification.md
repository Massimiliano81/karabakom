# AR.10.9 — AI semantic qualification

24 December 2026 · **D34.1.K accepted for the first release only with AI disabled.** The maintainer authorized [D34.2 design](d34-2-ontologies.md). This decision supersedes earlier sequencing holds below. Production AI qualification remains open.

[Roadmap](../../ROADMAP.md) · [Offering lifecycle](../adr/0037-offering-qualification-lifecycle.md) · [Provider settings](../administrative-ai-providers-api.md) · [Registration](../registration-api.md)

The maintainer accepted AR.10.8 and the interactive design. Use that design for AR.10.10. Integrated Web and Desktop review is outstanding. Baseline [fc7a841a](https://github.com/Massimiliano81/karabakom/commit/fc7a841a683e6dc1f352b46aafaa11236a1ddf53). Work used a separate GitHub branch and disposable CI checkouts. Local workspace unavailable.

## AR.10.9.E — First-release decision

**23 December 2026 · Maintainer decision · NO-GO for production AI.** The first release retains English-3 for deterministic matching. AR.10.9.D is deferred. This closes the release scope decision only. The full K.10 readiness review and K acceptance remain open. D34.2 remains blocked.

The live panel produced 144 structurally valid replies. At the raw 0.95 threshold, only 7 of 108 positive cases had all required choices correct and retained. M31 included a wrong capability at 0.95. At 0.97 no positive case remained complete. Neither threshold supplies the independent calibration required by [ADR 0037](../adr/0037-offering-qualification-lifecycle.md).

- Keep [the server release switch](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/AiProviders.java) disabled. Provider settings, a successful diagnostic and automatic approval policy cannot enable inference.
- Preserve deterministic qualification, independent human confirmation by default and existing governed automatic approvals for eligible deterministic proposals. Keep uncalibrated AI contributions in private Triage. A steward may supply an independent correction under the existing review rules.
- For AR.10.10, retain the approved Studio design and SDK scope. Show effective availability separately from configuration. Verify Acceptance, Triage, history and permissions with AI off on Web and Desktop. A configured provider must not be required for the deterministic workflow.
- Before reconsidering activation, complete the outstanding adapter, lifecycle and calibration checks below, review security and operations again and obtain an explicit maintainer decision. Any new live trial requires its own scope and applicable sharing grants.

This decision changes documentation only. It authorizes no model traffic, production activation, merge or release.

## AR.10.9.C — Private Luna panel

**Experiment completed and accepted by the maintainer on 23 December 2026.** The private workstation used the [contextual-4 runner](https://github.com/Massimiliano81/karabakom/commit/aa5d5e38e034bd6a64bc9ea9c99fd42935304fd7) and RadixArk/Qwen4-35B-A3B-NVFP4. The model identifier does not establish an immutable weights revision. The offline rehearsal discarded its synthetic scores. The following counts come from the separate live export. Raw exports stay private.

| Measure | contextual-3 | contextual-4 |
| --- | ---: | ---: |
| Structurally valid observations including repeats | 91/144 | 144/144 |
| Correct AI selections among MATCH fields, first pass | 164/182 | 253/289 |
| Fully selected positive cases, first pass | 38/108 | 59/108 |
| Correct complete positive cases, first pass | 27/108 | 41/108 |
| Fully selected controls, first pass | 4/18 | 6/18 |

The previous rejected panel serves only as a diagnostic baseline. Among the 81 first-pass cases valid in both runs, correct complete positives rose from 27 to 28. The other 13 additional correct cases came from previously rejected rows. The comparison cannot isolate the effect of the schema from model variability.

For contextual-4, complete correctness was 6/36 in Manufacturing, 21/36 in Banking and 14/36 in Insurance. Development accounted for 30/78 and holdout for 11/30. A complete case requires the expected capability, input and output. Deterministic CORE choices count toward completeness only. Controls and repeats never enter the positive denominator.

| Raw minimum per AI choice | Correct AI choices / retained | Correct complete positives / 108 | Fully selected controls / 18 |
| --- | ---: | ---: | ---: |
| None | 253/289 | 41 | 6 |
| 0.90 | 223/229 | 29 | 2 |
| 0.95 | 139/140 | 7 | 0 |
| 0.97 | 29/29 | 0 | 0 |
| 0.99 | 0/0 | 0 | 0 |

At 0.95, M31 selected MC5 instead of MC4 for the capability. Its other two fields fell below threshold. Only 4/78 development and 3/30 holdout positives remained complete and correct. These are uncalibrated model scores. The 0.90 row is diagnostic only. No threshold change is justified.

The 18 extra observations repeat nine cases twice. Selections changed for M02, M03 and I02. Scores or selections varied for seven of nine cases. The export reports 110,358 input and 26,843 output tokens, with median adapter latency 2.637 s and nearest-rank p95 of 3.552 s across 144 observations.

## AR.10.9.D — Optional second model

**Comparison protocol prepared. No second provider selected or contacted.** A second model can help distinguish provider-specific limitations from shared candidate or prompt limitations. It cannot replace calibration or integrated qualification. The maintainer deferred this trial in E.

1. Identify the approved deployment, model revision, transport, sharing scope and cost limit before any request. Use a separate provider-specific test configuration. Preserve the Luna grant checks and the production lock.
2. Freeze the same synthetic cases, candidate order, contextual-4 schema, budget and repeat schedule. Record any incompatibility. Reject unsupported schemas without silent fallback or retries to improve scores.
3. Compare paired outcomes against C using the same denominators and thresholds. Report rejected batches separately, including differences on jointly valid cases, wrong high-confidence choices, control selections, coverage by domain, variation, latency and usage. Never tune against the holdout.
4. Keep raw exports private. Any later calibration requires independent evaluation on data untouched by model selection.

## D34.1.K.10 release review

24 December 2026 · [Reviewed sources](https://github.com/Massimiliano81/karabakom/tree/c83c454ea8e636c6e7826cb690613b3cabce4927) · [ADR 0036 qualification gates](../adr/0036-assisted-registration.md#d341k-integrated-qualification-and-release-gates) · [ADR 0037](../adr/0037-offering-qualification-lifecycle.md)

**Retain the first-release NO-GO for production AI.** English-3 remains the deterministic matcher. Independent human confirmation is the default. Governed automatic approval remains available for eligible deterministic proposals. Missing calibration keeps indispensable AI contributions in private Triage. A separately justified manual correction follows the ordinary authorization and independent review rules. No provider, threshold, grant or approval setting changed.

The [Luna experiment](#ar109c--private-luna-panel) produced 144 structurally valid replies, including 18 repeats. With the raw 0.95 cut-off, 139 of 140 retained AI field choices were correct, but only 7 of 108 positive cases retained a complete correct association (3 of 30 on holdout). M31 retained a wrong capability. Raising the cut-off to 0.97 left zero complete positives. These counts cannot establish calibrated precision for a new offering.

| Gate | Evidence available on 24 December | What remains open |
| --- | --- | --- |
| Baseline and semantics | The [AR.10.12 review](ar-10-12-h-review.md) covers deterministic four-origin publication, replay, withdrawal and discovery. The fresh offline replay reproduced the [frozen panel](#frozen-reference-panel). | K.7 needs evidence for the supported adapter and model configuration across denied, absent, disabled, unavailable and complete paths, including zero unexpected calls. |
| Generalization | English-3 selected six correct fields and zero wrong fields across 108 positives. No positive had all three fields selected. The required answers were selected or available in the shortlist for 59 cases. No control was fully selected. | K.9 lacks the four historical files listed under [remaining qualification](#remaining-qualification). Recover provenance before comparing the four arms. Independently validate a versioned calibration on unseen data. |
| Governance | With automatic approvals enabled, simulated wrong matches at 1.00 stayed private for Native, OpenAPI, MCP and A2A. No automatic task ran and no matching result surfaced in discovery. The reason was missing calibration. | K.8 needs a separately authorized integrated provider trial covering correction, reviewer decisions, publication, reuse, withdrawal and reacquisition. The tests do not establish that a reviewer or a calibrated model detects every wrong meaning. |
| Faults and resources | The targeted suite exercises transport bounds, destination checks, provider configuration, custody and interruptions. | Measure end-to-end queue delay, throughput, resource consumption and uncertain delivery under approved limits with the intended provider. |
| Persistence and delivery | Reopened stores retained private Triage. AR.10.12.E covers deterministic transaction and lease recovery. | Demonstrate assisted recovery around dispatch and confirmation, no repeat inference on valid restart, disabled rollback and isolated distribution recovery. |

### Verification on the reviewed sources

The [server switch](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/AiProviders.java) remains false on both attachment and configuration refresh. The [Registry cases](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) use isolated jobs. No live model or external provider was used for this review.

```sh
mvn -B -ntp -pl libraries/karabakom-server -am package '-Dtest=Ai*Test,RegistryTest#uncalibratedExternal+wrongCertainExternal+uncalibratedNativeAndOpenApi+wrongCertainNativeAndOpenApi' -Dsurefire.failIfNoSpecifiedTests=false
python3 -B tests/ar10_9/offline.py
```

Local Temurin 27 and Maven 3.9.11 passed the ten focused provider and Registry cases. In the expanded run, 33 passed, two private gateway cases skipped and AiTlsTest.privateAnonymous failed before listener startup because the host lacked a site-local IPv4 interface. The offline replay passed locally. [Ubuntu CI on Temurin 27](https://github.com/Massimiliano81/karabakom/actions/runs/51618109670/job/159546847086) passed all 36 tests with no skips, including those three cases, and reproduced both offline panel rows. The [tested revision](https://github.com/Massimiliano81/karabakom/commit/56f32b873ff816a4ed2d0730f46b66c2c3943e59) added only the temporary verification workflow. The final change removes that workflow and updates documentation.

**Production AI qualification remains open.** Independent semantic and security reviews, integrated release checks and explicit approval are still required for AI activation. Enabling production assistance requires a separate decision. The deferred Studio inspection and manual filter issue remain tracked in the [roadmap](../../ROADMAP.md).

## K.10 readiness recommendation

**Recommendation adopted for the first release in E.** Deterministic qualification and existing independent correction remain available. Retain private Triage for uncalibrated bound contributions. Human confirmation cannot bypass the calibration requirement in [ADR 0037](../adr/0037-offering-qualification-lifecycle.md).

| Area | Evidence and release constraint |
| --- | --- |
| Architecture | The adapter accepted this panel. Per-offering inference, recovery and the integrated four-origin lifecycle remain unqualified. |
| Security | The private HTTP trial was limited to synthetic inputs. Keep production locked and remove any temporary semantic grant after testing while preserving unrelated policy edits. |
| Operations | Repeated choices varied and a high-score error occurred. Panel timing does not establish service capacity, recovery or a production cost bound. |
| Documentation | Preserve the distinction between adapter validity, semantic correctness and governed publication. K.8 and K.9 evidence below remains outstanding. |

The remaining checks apply to any future proposal to enable production AI.

## AR.10.9.B — Wrong semantic proposals

**Offline checks passed on 23 December 2026.** [Test revision](https://github.com/Massimiliano81/karabakom/commit/05a14667aac22c2b61e3ee9342006193ce0afc99) · [Final verification](https://github.com/Massimiliano81/karabakom/actions/runs/51362615621/job/158686594291). Changes since A cover tests and documentation only.

The service requests cancellation of scheduled work. The simulated model selects the authorized orchestration capability with score 1.00 and a plausible scheduling explanation. The fixture establishes the wrong meaning independently. Karabakom retains the structurally valid selection as private evidence because no applicable calibration exists. This demonstrates containment under the present policy. A calibrated deployment would need separate evidence of semantic correctness.

| Check | Result |
| --- | --- |
| Native, OpenAPI, MCP and A2A | Each bound fixture reached EXCEPTION_TRIAGE with CALIBRATION_UNAVAILABLE. A repeat qualification made no additional inference. Reopening the store preserved the exact wrong selection and score for authorized inspection. |
| Automatic and human decisions | Automatic approvals were enabled in the disposable installations. No automatic task was queued. Both confirmation entry points rejected the Triage revision as QUALIFICATION_STALE. No confirmation or publication was recorded and the catalog head remained unchanged. |
| Discovery | A consumer with capability and source or Native asset access queried with unavailable and unbound results included. Compatible, conditional and rejected lists were empty. Other tests exercised successful publication and discovery. |
| Partial failure | An earlier 1.00 selection did not reach the apply callback when a second operation returned an empty, truncated, unlisted, inconsistent, blank, incomplete, misbound or over-budget reply. Each synthetic job made exactly two calls. This checks worker behavior independently of network transport. |
| Mixed evidence | A neighboring contradiction and each of the three abstention outcomes remained ineligible without borrowing the first score. A separately tested malformed candidate preserved identifiable sibling evidence in private diagnostics. |

Independent review identified a missing OpenAPI source permission in the initial discovery fixture. The revised test grants it, checks the caller's scope and covers all result lists. The Native fixture grants both asset and offering resources and directly checks the asset and capability. The [first CI attempt](https://github.com/Massimiliano81/karabakom/actions/runs/51362096268) stopped during Maven dependency resolution with HTTP 429 before tests. The final Ubuntu run on Java 27 passed 53 targeted tests (20 matching, 20 registry, 7 transport, 2 TLS and 4 provider), zero skips or failures, plus the 144-row mixed diagnostic and 144-row success rehearsals. No live model traffic, full reactor, Windows regression or production activation in B.

## AR.10.9.A — Structured responses

The previous private run with contextual-3 returned invalid batches. [Implementation](https://github.com/Massimiliano81/karabakom/commit/0131ede61cd1004a4c67a983c950e32353eaa638) changes the template to contextual-4. Keep benchmark populations and prompt versions separate. No previous score establishes calibration for this version.

- The adapter compiles the ordered projection into a fixed-length tuple. Each position allows only its own target, candidate keys and a distinct abstention form. No labels or descriptions are copied into the schema. Existing input, wire size, deadline, transport and sharing limits still apply.
- The Registry checks the reply independently. Ambiguous batch identity, invalid shape, duplicate fields, unknown, repeated, missing or reordered targets discard the batch. One malformed selection in an otherwise identified multi-target batch yields private INVALID evidence with a local reason. Its valid siblings remain available for inspection. No salvage across an invalid envelope. A single rejected selection throws a bounded reason. A missing score cannot qualify, including when conflict detection also applies.
- The runner exports fixed reason codes in place of arbitrary exception messages and retains independent choices in rejected observations. Any rejected row prevents a successful panel. No schema downgrade, extra inference request, production activation or new dependency.
- Independent review flagged malformed confidence on a conflicting selector. A focused regression covers the correction. The first [offline run](https://github.com/Massimiliano81/karabakom/actions/runs/51360194774) included an entirely invalid selection fixture. The [final Ubuntu run](https://github.com/Massimiliano81/karabakom/actions/runs/51360788894/job/158680210101) passed 43 focused Java tests (18 matching, 12 registry, 7 transport, 2 TLS and 4 provider), the 144-row mixed diagnostic fixture and the 144-row synthetic success rehearsal. The diagnostic fixture forced one invalid candidate per request. All 144 rows failed with UNLISTED_CANDIDATE, with valid sibling evidence retained where present. These counts describe injected faults, not measured provider performance.
- At A, live compatibility and semantic performance were unverified. C reports the later trial. Calibration, full reactor and packaging remain outside A. The follow-up negative matrix is recorded in AR.10.9.B above.

## Decisions and evidence boundaries

| Area | Observed behavior and remaining work |
| --- | --- |
| K.6 | The policy and administrator writes require an exact decimal in [0.95, 1]. Each required selection is checked individually. Old subminimum settings remain inspectable and revoke consent. Studio requires repair and can show the exact decimal even if it rounds to 0.95 in floating point. Prior confirmations are not rewritten. |
| K.7 | The stock chat adapter requests a strict bounded array with a score field, retains model, completion, token, deadline and candidate checks, and accepts enumerated null-only extensions. Anonymous semantic chat sends the thinking-disable option. The fixed connection test remains separate. Providers without support can refuse the request. C demonstrated live compatibility for the tested Luna configuration only. |
| K.8 | A bound model score, including 1.00, cannot confer Acceptance. CALIBRATION_UNAVAILABLE is private Triage. Pending bound evidence cannot be confirmed on replay. Unbound package-private fixtures still exercise historical confirmation and publication. They supply no production calibration. The server release switch remains off. |
| Offering scope | Multi-offering receipts retain independent deterministic assessments when a worker is present. No receipt-wide inference is scheduled for them. A late multi-offering completion is discarded. Manual corrections and reassessment reject active work for the affected receipt. Real per-offering inference with pinned dependencies, recovery and independent cancellation remains outstanding. |
| K.9 | The deterministic panel ran offline. Historical B2, Luna K.5 and new integrated AI predictions were unavailable. No confidence threshold is empirically qualified. |

## Frozen reference panel

Run `python -B tests/ar10_9/offline.py` from the repository after a fresh server AiProvidersTest on Java 27. The [runner](../../tests/ar10_9/offline.py) verifies the fixture hash, reuses the typed synthetic graph edits, excludes expected answers from the matcher and runs the existing probe three times. It checks ordered coverage of 378 fields on each pass and identical choices, candidate lists and outcomes across passes. [Initial CI replay](https://github.com/Massimiliano81/karabakom/actions/runs/51345519716/job/158627431436).

| Panel | Positive cases | Correct fields | Wrong selections | Complete cases | All required answers available | Fully selected controls |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Development | 78 | 4 / 234 | 0 | 0 | 42 | 0 / 9 |
| Holdout | 30 | 2 / 90 | 0 | 0 | 17 | 0 / 9 |
| Total | 108 | 6 / 324 | 0 | 0 | 59 | 0 / 18 |

The 59 cases count each correct deterministic selection or required answer present in the unresolved field’s top-ten candidate set. Even perfect selection could cover at most 54.6% of positive cases on this fixture. Abstentions account for the remaining unselected fields. A control without a complete selection can still have partial errors. This exercise measures neither live AI precision nor published discovery. It does not authorize changes to retrieval strategy.

## Verification

The initial [CI workflow](https://github.com/Massimiliano81/karabakom/actions/runs/51344790041) failed its fixed count assertion on both systems. There were 1,123 cases against a stale total of 1,122. XML showed no test failures or per-class discrepancies. The replacement run corrected the total and added three registry cases.

- [Registry and adapter revision d5fe398d](https://github.com/Massimiliano81/karabakom/commit/d5fe398dc9f7a4df85e0ae53fd71233a33637a2f) passed targeted tests and Level 2 offline Maven verification on [Ubuntu](https://github.com/Massimiliano81/karabakom/actions/runs/51345305601/job/158626706642) and [Windows](https://github.com/Massimiliano81/karabakom/actions/runs/51345305601/job/158626705897) with Temurin 27. Each reported 98 classes, 1,126 cases, 1,125 passes, zero errors or failures and only the real Keycloak compatibility skip. Ubuntu passed packaged Native SDK and four-origin replay. The 97/3 fixture checked corrections with an idle worker and zero inference calls. Bound fixtures exercised private Triage across all origins.
- [Final code 1da86cbd](https://github.com/Massimiliano81/karabakom/commit/1da86cbd1d6cc5c0f0d806391d6bc6fcbad287bd) adds the exact legacy threshold display and repair after the offline panel. [13 targeted Java tests and repeat panel](https://github.com/Massimiliano81/karabakom/actions/runs/51345971794/job/158628980593) and [34 Flutter tests](https://github.com/Massimiliano81/karabakom/actions/runs/51345971794/job/158628980918) passed on Ubuntu. The panel reproduced both rows above. No second full reactor after the display repair. All 12 edited code, test and runner files matched the branch readback.
- No live provider calls, private endpoint checks, integrated GUI walkthrough, production enablement, release test or deployment.

Independent review of the initial diff identified an exception handler that could persist a failure for an obsolete completion. The second commit uses the existing concurrent modification path. Follow-up review covered the four-origin fixtures, scoped guards and offline runner, and identified the subminimum UI rounding case addressed separately. The review did not execute the suites.

## Private panel execution

The maintainer authorized a synthetic Luna trial on the private workstation. No live call was made from GitHub Actions. The [offline rehearsal](https://github.com/Massimiliano81/karabakom/actions/runs/51352674451/job/158652084555) uses fabricated selections and discards them. It compiles the live entry point but cannot establish connectivity or model compatibility.

Use an isolated checkout of [aa5d5e38](https://github.com/Massimiliano81/karabakom/commit/aa5d5e38e034bd6a64bc9ea9c99fd42935304fd7) with Java 27, Maven and Python 3.10 or newer. From its root run the following PowerShell commands. Store output outside the checkout.

```powershell
mvn -B -ntp -pl libraries/karabakom-server -am clean test "-Dtest=AiProvidersTest" "-Dsurefire.failIfNoSpecifiedTests=false"
if ($LASTEXITCODE -ne 0) { throw 'Server tests failed' }
$panel = (Resolve-Path tests/ar10_9/panel.py).Path
python -B $panel
if ($LASTEXITCODE -ne 0) { throw 'Offline rehearsal failed' }
$output = New-Item -ItemType Directory -Path (Join-Path $HOME ("luna-panel-" + [guid]::NewGuid()))
Push-Location $output.FullName
try {
    python -B $panel --live
    if ($LASTEXITCODE -ne 0) {
        if (Test-Path .\luna-diagnostic.json) { Get-Item -LiteralPath .\luna-diagnostic.json }
        throw 'Private panel failed'
    }
    Get-Item -LiteralPath .\luna-panel.json
} finally { Pop-Location }
```

The [private entry point](../../tests/ar10_9/Luna.java) reads the operator-controlled `Karabakom-G1-Policy/grants` in the Java user home. It requires the exact pinned row with `semantic-v2` and never changes the policy. A diagnostics-only row is insufficient. The private HTTP transport provides no encryption or endpoint authentication. Send only the frozen synthetic panel on the authorized network.

The [runner](../../tests/ar10_9/panel.py) replays current English-3 selections and pools as drift checks, not historical ground truth. It adapts isolated test fixtures, leaves production classes unchanged and uses a disposable installation. One diagnostic precedes up to 144 semantic requests, including 18 repeated observations. The exclusive output contains coded choices, model-reported scores, timing and token counts. Only the first 126 rows enter the threshold comparison. The raw comparison is not a calibration or proof of lifecycle qualification.

## Remaining qualification

1. Obtain the historical outputs with provenance. The checkout lacks `tests/d34k2b/new.tsv`, `tests/d34k3/metrics/items.tsv`, `tests/d34k3/discovery.tsv` and `tests/d34k5/runs.tsv`. Keep historical harnesses pinned. The old K.5 script rewrites the codec and cannot establish stock adapter behavior.
2. Preserve the C baseline. Any additional live comparison requires a separately scoped provider and trial authorization.
3. Exercise scoped jobs, stale results, correction, independent review, test publication, reuse, withdrawal, reacquisition and deterministic discovery across the four origins. Do not treat isolated fixture publication as live approval.
4. Compare the four arms on the same panel. Separate calibration fitting from holdout evaluation. Report threshold coverage, confidence errors, Acceptance precision, corrections, review effort, complete registration, exact and broader discovery, cost, latency and variation. Require a versioned applicable calibration for every indispensable AI contribution. Keep production AI locked pending the full K.10 review and a new explicit decision. The limited acceptance for the first release clears D34.2 independently of future AI qualification.
