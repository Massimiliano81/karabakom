# AR.10.12.C — Acceptance, Triage and approval policy

24 December 2026 · [Qualification matrix](ar-10-12-a-assessment.md) · [Test revision](https://github.com/Massimiliano81/karabakom/commit/66f4cbb053bb4f7c8dfb44c1c4ff112eac1d9ec6)

**C1 and C2 pass for the synthetic OpenAPI Registry scenarios below.** These are focused checks within the Level 3 milestone. The changes affect tests and evidence only. They leave the default policy, production AI lock and publication authority unchanged.

## C1 — Private exceptions and independent confirmation

| Transition | Observed result |
| --- | --- |
| Operations 3, 37 and 99 lose semantic evidence | 97 reusable proposals await confirmation with no decision or publication. Three private exceptions have no review ID. |
| Request resubmission and correct a different exception | 98 ready and two in Triage. The original generation cannot be used again. The author cannot approve their correction. |
| Add one local technical defect | 97 ready and three in Triage, 99 reused. A different human confirms the corrected association. Publication succeeds. |
| Restore the original contract | The provider request links to its successor. The conflicting override has no review ID. The previously published decision is identical and remains active. Explicit retirement advances the generation. Synonym preview rejects a missing grant, stale preview and replay after a head change. |
| Unsupported shared root member | 100 private exceptions across all receipt pages. No review IDs. |

**Correction to [B2](ar-10-12-b-four-origins.md).** The previous helper body was unreachable because pass four continued before reaching the assertion. The test now invokes it before that continuation. In a disposable local copy, changing only the expected total to 101 produced the intended failure in `checkSharedFailure` at line 809 with actual count 100. Restoring the original file byte for byte and rerunning C1/C2 passed. The deliberately failing edit was never committed.

## C2 — Prospective policy and durable decisions

1. Keep two existing review IDs pending when automation is enabled. Reject an unauthorized policy write and a stale policy revision.
2. Reopen with eight offerings. The automatic task IDs equal exactly the four newly eligible IDs. Two prior proposals remain pending. A semantic exception and an incomplete technical contract stay private.
3. Process a bounded pair. Both decisions carry automatic mode, the application approver, policy revision, correlation and resource scope. Published history and mapping provenance agree. Disabling and re-enabling the policy does not replay the old tasks.
4. Correct the semantic exception with automation enabled. The technical exception stays in Triage. A worker pass publishes nothing. The correction author is denied and an independent reviewer confirms the exact qualification and digest.
5. Reopen TDB2. The two original proposals remain pending. Both automatic confirmations and the human confirmation, including their audits, match their pre-close records. All three publication decisions remain active and identify the separate application publisher.

## Verification

- PASS locally on Linux, Temurin 27.0.1.1+4 and Maven 3.9.11. The two changed tests completed without skips. The final [RegistryTest](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) SHA-256 is `4eac49f0aeb85d7af4654114c527e5763574fac487438e481ae7ba32fb7f433c`.
- PASS in [isolated CI](https://github.com/Massimiliano81/karabakom/actions/runs/51598470683). The third test exercises independent publication, replacement and withdrawal. The temporary branch workflow was removed after verification.

```sh
mvn -B -ntp -pl libraries/karabakom-server -am test '-Dtest=RegistryTest#mixedOfferingQualification+automaticOfferingApproval+independentOfferingPublication' -Dsurefire.failIfNoSpecifiedTests=false
```

Tests use synthetic credentials, direct worker passes and store reopen. They do not measure scheduling latency or exercise packaged UI, live OIDC, concurrent policy races, crash recovery or other protocols. Self-review covered the changed assertions, prior evidence correction and branch diff. Independent review and the final full reactor remain outside this run. D–H remain open.
