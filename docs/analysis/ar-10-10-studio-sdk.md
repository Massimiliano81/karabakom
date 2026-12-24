# AR.10.10 — Studio and Java Provider SDK

23 December 2026 · [Roadmap](../../ROADMAP.md) · [Offering lifecycle](../adr/0037-offering-qualification-lifecycle.md) · [Operator API](../registration-api.md) · [Provider SDK](../provider-sdk.md)

The maintainer authorized integration of AR.10.9 and work on AR.10.10. Main advanced from `fc7a841a` to [44f5ae38](https://github.com/Massimiliano81/karabakom/commit/44f5ae388620d2432cbbac4376fc61bf49b4afcd) by fast-forward. Work continued on `ar-10-10`. No AI activation, policy change on an installation, release or subsequent roadmap step.

## Operator workflow

| Surface | Behavior | Boundary |
| --- | --- | --- |
| Registry → Approvals | Review the individual offering selector and manual, deterministic and assisted totals. Inspect all proposal pages before confirming. Compare correction versions in the technical details. | The correction author cannot confirm. A manual contribution takes precedence in the source filter. The writer still checks authority and the exact revision. |
| Registry → Triage | Mixed receipts appear with recorded counts. Select a receipt and page through its offerings. A reviewer can also open a known admission ID after resolution. | The queue includes historical receipts. Scores and counts do not establish current publication. The detail checks reviewer permissions again. Obsolete edits require a fresh read. |
| Offering detail | Choose an unresolved selector, provide a reason, request resubmission, reassess, or save a versioned correction. Inspect and retire active corrections on ready offerings. | Coordinates include generation, page offset, offering, revision and any assessment. Changes require the latest applicable version. Editing and reassessment can commit separately. Refresh after an uncertain response. |
| Enterprise synonyms | A steward can add, remove or substitute a term. Editing invalidates the impact preview. Apply resends the exact change and preview under the same head. | Retained selectors only. No implicit catalog-wide reassessment. |
| Administration → Policies | Load the effective automatic approvals switch and save its revision explicitly. The screen identifies mandatory independent review and the AI lock. | Local Administrator only. A stale save requires reloading. The existing session and CSRF controls apply. |
| Provider detail | Semantic View distinguishes the association source from human confirmation. History detail reports the audited approval mode for the exact publication when available. | No reviewer identity or private rationale is added to published projections. |
| Java Provider SDK | Read one page at a time, continue under the same generation and read provider feedback. | The SDK cannot approve a proposal. A successor receipt indicates resubmission only. |

## Checks and boundaries

The SDK test uses a disposable TLS endpoint. Registry tests use actual isolated stores and issuer fixtures. Flutter widget tests use controlled responses. The mixed receipt fixture checks 97 ready and three exceptions. A stale correction, reviewer separation, an automatic publication and independent confirmation have separate assertions. The tests exercise different layers and do not constitute an authenticated cross-platform session.

Independent review identified permission rechecks, the provider key shape, manual filtering and version comparison, single-offering visibility, stale detail permissions, duplicate widget keys and access to corrections after resolution. Additional checks bind the approval mode to the actual publication evidence and prevent automatic decisions from appearing as human confirmations. The changes preserve the existing server commands and storage format. The queue checks compact receipt evidence and only reads the first page for a detail lacking counts. History adds a confirmation lookup on a selected event only.


A second review found a terminal-receipt race. The writer now refuses a correction on a confirmed parent inside the same transaction, before changing correction history. A confirmed child does not lock the entire multi-offering receipt. The late-write regression checks the retained correction map and catalog head. The existing independent reviewer rule still applies after a permitted correction.

The language selector starts in English and applies Italian to this session on request. The Italian resource covers the offering workflow, shell and related Registry labels. The 312 Italian messages leave 470 existing labels in English outside or adjacent to this workflow. English remains the default. Provider-supplied values, identifiers and technical codes retain their original spelling.

### Verification record

- [SDK and Registry checks](https://github.com/Massimiliano81/karabakom/actions/runs/51372736294) passed 20 SDK, three fingerprint and 45 Registry tests on Java 27 after the disposable fixture initialized the derived history indexes. The original fixture lacked this preparation. [Final Java rerun](https://github.com/Massimiliano81/karabakom/actions/runs/51373644861) passed the same 68 tests, including the late-write assertion, with no failures, errors or skips at [b8670953](https://github.com/Massimiliano81/karabakom/commit/b8670953a3116afc3bab27845e61232ca9a1c186).
- [Windows and Web](https://github.com/Massimiliano81/karabakom/actions/runs/51373059931) on Flutter 3.44.8 passed release builds, static analysis, 74 Ubuntu tests and five Windows workflow tests, plus the Windows Registry desktop reference test before the language change. [Chrome](https://github.com/Massimiliano81/karabakom/actions/runs/51373841613) passed the same five workflow scenarios.
- A case-sensitive font path prevented the Linux fixture from loading. The helper resolves the SDK assets by case-insensitive filename. The Linux rendering differed from the Windows reference, so the two revisions were compared on the same host. [Windows](https://github.com/Massimiliano81/karabakom/actions/runs/51373204433) and Ubuntu both produced identical wide and narrow Registry images across revisions. No reference images were committed or replaced.
- [Language and desktop checks](https://github.com/Massimiliano81/karabakom/actions/runs/51375484264) use [16d7fff3](https://github.com/Massimiliano81/karabakom/commit/16d7fff3f0dd8cafcaf33a82cb9f04e58239df98). The login regression now checks the two supported locales and separately asserts English as the initial locale. The desktop test switches the current Registry session between languages and clears it while Italian is selected. A generator consistency check caught a redacted public label in the generated Dart files. The English ARB supplies the original label. Final generated-file comparison, Flutter analysis, 77 Ubuntu tests, the five workflow tests on Chrome and Windows, Windows Registry desktop checks, both target builds and the two same-host layout comparisons passed. Platform repetitions are separate executions of the same scenarios.

### Remaining inspection

Use one disposable installation with the same authorized identities and data in Web and Windows. Start with AI and automatic approvals off. Inspect a 97/3 receipt and a separate one-change revision with 99 reuses. Check the original publication during a pending replacement. Verify approval mode in history, role visibility after a permission change, independent correction, resubmission, conflict and the same preview invalidation in both languages. In a separate automatic-policy run, verify the prior queue stays unchanged. Confirm bounded reads under the original scale and resource budgets. The Java fixture covers a one-change revision with 99 reuses and checks compact evidence. This does not remeasure all D46 budgets.

The Windows process launcher was unavailable in the shared workspace. The runner builds and controlled widget sessions do not establish this live scenario or visual equivalence to every view of the standalone prototype. Keep AR.10.10 open for that inspection. No full reactor, packaged deployment, recovery campaign or live AI trial is claimed.

## AR.10.10.UX.A — 24 December 2026

The correction editor now searches enterprise terms by label and description under the active reviewer and offering pin. Confirm the capability or field, select a compatible meaning, enter the decision reason and save. Technical details remain expandable. Search has no write effect. The existing command revalidates the submitted edition and correction version before saving and reassessing. A different reviewer must confirm. Existing manual corrections use the local part of the concept IRI as a display fallback.

[Flutter candidate](https://github.com/Massimiliano81/karabakom/actions/runs/51512605615/job/159197357717) passed analysis, the correction widget test and the Web release build. The [broader Linux run](https://github.com/Massimiliano81/karabakom/actions/runs/51512325997/job/159196444675) recorded 123 passes and four visual failures. [Baseline comparison](https://github.com/Massimiliano81/karabakom/actions/runs/51512605615/job/159197357976) reproduced the same pixel differences on 9a6018eb for Registry, login, users and pending access. Reference images remain unchanged.

[Java 27 focused build](https://github.com/Massimiliano81/karabakom/actions/runs/51512887318) compiled through the server and passed six catalog and fingerprint tests. These do not exercise the new SEARCH route end to end.

Authenticated Manufacturing inspection is pending. Exercise a denied namespace, a changed edition, an incompatible target and independent confirmation on Web and Windows Desktop. No live approval or publication is claimed.
