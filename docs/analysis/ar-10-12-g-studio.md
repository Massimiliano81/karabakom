# AR.10.12.G — Studio Manufacturing walkthrough

24 December 2026 · [Matrix](ar-10-12-a-assessment.md) · [Baseline F](https://github.com/Massimiliano81/karabakom/tree/e4ea2fe8f083b813aa3a5a5f0d32fcbfa6cdb673) · [Launch and return to the original installation](../../tests/studio_demo/README.md#ar1012g--paired-manufacturing-walkthrough)

**Open for maintainer inspection.** No interactive Keycloak login, Windows desktop visual inspection or maintainer observations were available in the shared environment. The two public client IDs were exercised through signed HTTPS requests. The Flutter tests use controlled responses. None of these results certifies a paired human session. No operator installation or production setting was modified.

## Reproducible evidence

- [First CI run](https://github.com/Massimiliano81/karabakom/actions/runs/51606902936) built Web and Windows with Flutter 3.44.8 and passed 12 tests in Chrome and 12 on Windows. The disposable Ubuntu Docker server exposed the Web build over HTTPS. Both client IDs returned the same ordered queue before and after restart. A cold copy and three switches preserved the queue.
- [Final CI run](https://github.com/Massimiliano81/karabakom/actions/runs/51607401518) on [fcbbdf22](https://github.com/Massimiliano81/karabakom/commit/fcbbdf22a866487a314e0b20aa7d126dc85b2cff) passed both builds, both sets of 12 Flutter tests, PowerShell syntax checks, the targeted Java approval interleaving case and the HTTPS rehearsal including first-page confirmation, publication and observation by the other client. The interactive Windows launcher was not executed.
- [Manufacturing fixture](../../tests/packaging/D40IndustrialFixture.java) uses a compact synthetic OpenAPI 3.1.1 document for maintenance revision 2.2.0 with 100 inspection routes. Operations 3, 37 and 99 lack sufficient semantic evidence. The 97 ready reviews have neither confirmation nor a publication decision. The fixture checks all pages at one generation and rejects technical incompleteness. The normal two-offering fixture still produced one pending proposal and one triage item locally. The first large draft exceeded 65,536 bytes, and long operation IDs triggered omission diagnostics. Compact operations with shorter unique IDs resolved both fixture issues without changing product limits.
- [Disposable HTTPS test](../../tests/studio_demo/smoke.py) uses a fresh identity key and one subject with Web and desktop client claims. It follows 13 pages of eight or fewer pending registrations and all offering pages. It checks matching revision pins and compatible Get maintenance work order results. Withdrawing Semantic Steward while retaining Registry Operator denies both searches with 403.
- [Correction tests](../../frontend/test/ux_correction_test.dart) cover English and Italian, HTTP 200, 403 and 409, clearing the selection and reason, hiding private error text and reloading after rejection. [Review tests](../../frontend/test/offering_workflow_test.dart) check an enabled confirmation action on the first eight of nine manual associations in each language. The real first pending entry in the local HTTPS test was a single-page proposal. First queue page and first page of a multi-page proposal are separate claims.

## Additional local HTTPS observations

A disposable Linux server ran the packaged Java 27 code with loopback TLS and synthetic client claims. These probes supplemented the committed CI scenario.

| Check | Observation |
| --- | --- |
| Access after preview | After role revocation, both identities were denied on search and attempted save. The historical [D checks](../../libraries/karabakom-server/src/test/java/org/karabakom/registration/ApprovalChecks.java) exercise namespace, incompatible target and changed edition separately. |
| Policy transition | Automatic approval started off. Turning it on preserved all 97 existing review IDs and their order. A write with the stale revision returned 409. The test switched it off again before confirmation. |
| First pending item | The Web identity confirmed a FIRST proposal. The response was PUBLISHED. The desktop identity observed a new head and the next pending item. No automatic retry was issued. |
| Lease loss and recovery | The historical Native pins from the earlier fixture were refused with 422 UNPUBLISHED_OFFERING after the identity configuration change. Cause remains unverified. In a separate copy the maintenance provider received runtime register and read grants before admission. Its newly published 2.2.0 revision registered, returned 409 EXPIRED_LEASE after eight seconds on a seven-second lease, then registered with a fresh generation at the same semantic snapshot. |

The standard G launcher does not issue provider credentials or keep instances alive. Changing the provider policy after qualification left zero visible pending reviews in a discarded control. Prepare runtime permissions before admission. The diagnostic runtime grants are confined to the separate local copy. No signing material, private installation or credentials are distributed.

## Operator record

Use the G clone only. Check both clients on the same head and note the active identity and language without recording tokens or identifiers. Where a scenario requires two independent reviewers, use different people. Record the observed action, message and resulting state. Mark unavailable scenarios as NOT_RUN. The seed contains first-publication reviews. A controlled replacement requires a separate provider submission tied to an active predecessor.

| Scenario | Web EN | Web IT | Windows EN | Windows IT |
| --- | --- | --- | --- | --- |
| Sign in, identify role, find 97 reviews and three exceptions | Pending | Pending | Pending | Pending |
| Locate each exception and explain who may correct and confirm | Pending | Pending | Pending | Pending |
| Search, change edition or permissions, verify cleared draft and refreshed access | Pending | Pending | Pending | Pending |
| Inspect a multi-page proposal from page one, verify full revision scope and independent confirmation | Pending | Pending | Pending | Pending |
| Distinguish acceptance, publication and runtime availability | Pending | Pending | Pending | Pending |
| Observe a replacement conflict while the old publication remains valid | Pending | Pending | Pending | Pending |
| Observe a prospective policy change and lease expiry followed by recovery | Pending | Pending | Pending | Pending |

Record any untranslated label, clipping, stale action or unclear distinction. Return the original server to service after inspection. G1 and the live portion of D2 remain open for the integrated review. No merge or release decision is recorded.
