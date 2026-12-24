# AR.10.12.D — Concurrent decisions and correction access

24 December 2026 · [Qualification matrix](ar-10-12-a-assessment.md) · [C baseline](ar-10-12-c-acceptance.md)

**D1 PASS for the controlled orderings below. D2 PASS at the HTTP and widget boundaries.** The paired authenticated Manufacturing walkthrough remains open for G. Only tests and qualification records changed. The default approval policy and production AI lock remain unchanged.

## D1 — Write ordering

[RegistryTest](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) supplies the mixed OpenAPI receipt from C with distinct signed test identities. [ApprovalChecks](../../libraries/karabakom-server/src/test/java/org/karabakom/registration/ApprovalChecks.java) wraps the journal to schedule a single action immediately before the selected real write. The original Registry, authorization callbacks and TDB2 transactions determine the outcome. A barrier aligns two independent Registry instances for the competing confirmations.

| Ordering | Observed result |
| --- | --- |
| Disable then re-enable automatic approval immediately before recording qualification | Four newly eligible tasks carry the new policy revision. No task retained the previous revision. |
| Disable automation between worker selection and confirmation | No automatic confirmation or publication. All four candidates still lacked a confirmation and decision before the manual tests. |
| Remove a human reviewer's enterprise namespace grant just before confirmation | The writer rejected the request. The candidate had no confirmation, decision or residual history. |
| Two other reviewers confirm that same pinned candidate concurrently | One publication and one CONFIRMATION_CONFLICT. The reopened journal contained one CONFIRMED record attributed to the winning subject and one PUBLISHED record. The original audit and publication matched after reopening. |
| Remove a different reviewer's grant after confirmation and immediately before publication | Publication was denied. CONFIRMED remained durable without a PUBLISHED event. An untouched candidate still had no decision after reopening. |

The revocations update persistent user records using their expected versions. The policy changes use the Registry configuration operation with a fixture administrator callback. Administrator login and the production scheduler are outside this test.

## D2 — Correction search and stale writes

The loopback test calls the production registration HTTP handler with synthetic Web and Desktop public-client tokens. Both identities initially see only the compatible capability. The catalog also contains an incompatible class with a matching search term.

| Request | Expected and observed |
| --- | --- |
| Desktop attempts to save the incompatible class | HTTP 409 |
| Reuse the Web session after losing the namespace grant | HTTP 200 with no matches, then HTTP 403 on save |
| Desktop saves the old edition after a catalog revision | HTTP 409. No stored correction or generation change from the rejected writes |
| Search again and submit the current edition | HTTP 200, one correction and a new generation |
| Replay the stale form | HTTP 409 |

The [Studio test](../../frontend/test/ux_correction_test.dart) exercises the real correction widget with simulated HTTP responses. The selection, reason requirement and exact edition travel through the save action. Denial and conflict clear the stale choice, suppress raw response detail, leave the success callback untouched and restart listing without the old generation.

## Evidence and limits

- PASS locally on Linux with Temurin 27.0.1.1+4 and Maven 3.9.11. The final approvalInterleavingsAndCorrectionAccess case passed four consecutive runs with zero skips. Surefire elapsed times were 7.806, 7.544, 6.551 and 6.528 seconds. These timings describe test execution only.
- PASS [Studio CI](https://github.com/Massimiliano81/karabakom/actions/runs/51599390815) at [fd2e324d](https://github.com/Massimiliano81/karabakom/commit/fd2e324dce617ea21da5d425b349376380ed699a) with Flutter 3.44.8. Chrome on Ubuntu ran ux_correction_test. Windows ran that suite and offering_workflow_test.
- PASS [Java CI](https://github.com/Massimiliano81/karabakom/actions/runs/51600025407) at [222fb965](https://github.com/Massimiliano81/karabakom/commit/222fb9652427604ac42ac864f78c002017405804) with the selection below. The temporary branch workflow was removed after verification.

```sh
mvn -B -ntp -pl libraries/karabakom-server -am test '-Dtest=HumanAuthorizationIntegrationTest,RegistryTest#approvalInterleavingsAndCorrectionAccess+mixedOfferingQualification+automaticOfferingApproval+independentOfferingPublication' -Dsurefire.failIfNoSpecifiedTests=false
```

Self-review covered fixture isolation, control ordering, decision history, stale writes and the final branch diff. The HTTP test uses a disposable installation and a test listener. Widget tests use a fake session. No live OIDC login, packaged Web/Windows interaction, arbitrary thread scheduling, crash recovery, full reactor or independent code review is claimed. G should repeat grant loss and edition refresh on both authenticated clients against one Manufacturing installation. E–H remain open.
