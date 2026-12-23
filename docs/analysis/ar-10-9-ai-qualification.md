# AR.10.9 — AI semantic qualification

23 December 2026 · **Partial offline evidence. K.10 remains open. Production AI stays disabled.**

[Roadmap](../../ROADMAP.md) · [Offering lifecycle](../adr/0037-offering-qualification-lifecycle.md) · [Provider settings](../administrative-ai-providers-api.md) · [Registration](../registration-api.md)

The maintainer accepted AR.10.8 and the interactive design. Use that design for AR.10.10. Integrated Web and Desktop review is outstanding. Baseline [fc7a841a](https://github.com/Massimiliano81/karabakom/commit/fc7a841a683e6dc1f352b46aafaa11236a1ddf53). Work used a separate GitHub branch and disposable CI checkouts. Local workspace unavailable.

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

**Next, AR.10.9.C.** Repeat the private panel using contextual-4 in a fresh output directory and keep the previous diagnostic for comparison. Compare structural failures and correctness independently. No automatic AI approval or K.10 decision follows from B.

## AR.10.9.A — Structured responses

The previous private run with contextual-3 returned invalid batches. [Implementation](https://github.com/Massimiliano81/karabakom/commit/0131ede61cd1004a4c67a983c950e32353eaa638) changes the template to contextual-4. Keep benchmark populations and prompt versions separate. No previous score establishes calibration for this version.

- The adapter compiles the ordered projection into a fixed-length tuple. Each position allows only its own target, candidate keys and a distinct abstention form. No labels or descriptions are copied into the schema. Existing input, wire size, deadline, transport and sharing limits still apply.
- The Registry checks the reply independently. Ambiguous batch identity, invalid shape, duplicate fields, unknown, repeated, missing or reordered targets discard the batch. One malformed selection in an otherwise identified multi-target batch yields private INVALID evidence with a local reason. Its valid siblings remain available for inspection. No salvage across an invalid envelope. A single rejected selection throws a bounded reason. A missing score cannot qualify, including when conflict detection also applies.
- The runner exports fixed reason codes in place of arbitrary exception messages and retains independent choices in rejected observations. Any rejected row prevents a successful panel. No schema downgrade, extra inference request, production activation or new dependency.
- Independent review flagged malformed confidence on a conflicting selector. A focused regression covers the correction. The first [offline run](https://github.com/Massimiliano81/karabakom/actions/runs/51360194774) included an entirely invalid selection fixture. The [final Ubuntu run](https://github.com/Massimiliano81/karabakom/actions/runs/51360788894/job/158680210101) passed 43 focused Java tests (18 matching, 12 registry, 7 transport, 2 TLS and 4 provider), the 144-row mixed diagnostic fixture and the 144-row synthetic success rehearsal. The diagnostic fixture forced one invalid candidate per request. All 144 rows failed with UNLISTED_CANDIDATE, with valid sibling evidence retained where present. These counts describe injected faults, not measured provider performance.
- Real provider support for tuple schemas, live semantic correctness, calibration, full reactor and packaging on this revision remain unverified. The follow-up negative matrix is recorded in AR.10.9.B above.

## Decisions and evidence boundaries

| Area | Observed behavior and remaining work |
| --- | --- |
| K.6 | The policy and administrator writes require an exact decimal in [0.95, 1]. Each required selection is checked individually. Old subminimum settings remain inspectable and revoke consent. Studio requires repair and can show the exact decimal even if it rounds to 0.95 in floating point. Prior confirmations are not rewritten. |
| K.7 | The stock chat adapter requests a strict bounded array with a score field, retains model, completion, token, deadline and candidate checks, and accepts enumerated null-only extensions. Anonymous semantic chat sends the thinking-disable option. The fixed connection test remains separate. Providers without support can refuse the request. Live protocol compatibility is unverified. |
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

Use an isolated checkout of [05a14667](https://github.com/Massimiliano81/karabakom/commit/05a14667aac22c2b61e3ee9342006193ce0afc99) with Java 27, Maven and Python 3.10 or newer. From its root run the following PowerShell commands. Store output outside the checkout.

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
2. Run the authorized synthetic panel on the private workstation. Use the stock adapter and record model revision, template, candidate strategy, population and raw per-field scores. Keep secrets, prompts and raw responses out of CI.
3. Exercise scoped jobs, stale results, correction, independent review, test publication, reuse, withdrawal, reacquisition and deterministic discovery across the four origins. Do not treat isolated fixture publication as live approval.
4. Compare the four arms on the same panel. Separate calibration fitting from holdout evaluation. Report threshold coverage, confidence errors, Acceptance precision, corrections, review effort, complete registration, exact and broader discovery, cost, latency and variation. Require a versioned applicable calibration for every indispensable AI contribution. Keep K.10, D34.2 and automatic AI approval closed pending evidence and maintainer decision.
