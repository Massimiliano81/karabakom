# AR.10.12.H — Integrated qualification review

24 December 2026 · [Matrix A](ar-10-12-a-assessment.md) · [Roadmap](../../ROADMAP.md) · [Baseline](https://github.com/Massimiliano81/karabakom/tree/7160d84ff200630ecd3a49f3e822ca5eb4ed3065) · [Candidate G](https://github.com/Massimiliano81/karabakom/tree/e6a10ca8fafa9f38df6812928abfc6b89f166598)

**Review complete. Integrated qualification OPEN.** The maintainer deferred the paired visual inspection. Keep it on the pre-release checklist. The 23 changed files through G cover tests, fixtures, demo tooling and documentation. No production implementation, access policy or limits changed. H used temporary branch workflows and removed them after the checks.

## Evidence by requirement

The linked reports identify the builds, commands and scope of each observation. Results on successive revisions provide milestone evidence only. They do not qualify a frozen distribution.

| Row | Decision and evidence |
| --- | --- |
| [B1](ar-10-12-b-four-origins.md) | PASS for Native, OpenAPI, MCP and A2A startup, replay and governed publication against one canonical meaning. The initial Native grant failure was corrected in the test installation. |
| [B2](ar-10-12-b-four-origins.md) | PASS after the [adapter follow-up](#b2-adapter-follow-up). Local and shared defects isolated across all four origins. Credit OpenAPI shared failure to C, which corrected an unreachable assertion. Selector archival passed at the common persistence boundary. The follow-up verifies removal and reintroduction through all four adapters. |
| [C1](ar-10-12-c-acceptance.md) | PASS in synthetic OpenAPI. 97 pending and three private exceptions became 98 and two. Self-review and stale actions were rejected. A conflict preserved the prior publication. |
| [C2](ar-10-12-c-acceptance.md) | PASS for prospective policy. Existing pending reviews stayed pending. New eligible reviews advanced with separate publisher authority. Reopen preserved decisions and audit. |
| [D1](ar-10-12-d-policy-access.md) | PASS for controlled interleavings. Two reviewers produced one publication and one conflict. Revocation before publication left confirmation intact without a publication. |
| [D2](ar-10-12-d-policy-access.md) | HTTP and widget checks passed, including denial after grant removal. Live client verification deferred with G1. |
| [E1](ar-10-12-e-recovery.md) | PASS for transaction rollback, lost responses, reopen and extended timeout. Physical storage faults remain in R2. |
| [E2](ar-10-12-e-recovery.md) | PASS for 14 paired REST/MCP checks. Lease loss affected availability independently of the durable decision. Withdrawal remained effective across restart. |
| [F1](ar-10-12-f-scale.md) | PASS. Changing operation 37 reused 99 reviews. Exactly 100 revisions were eligible after replacement and 99 after a separate withdrawal. |
| [F2](ar-10-12-f-scale.md) | PASS in the measured fixtures. 256 joined tuples fit and 257 failed. A 16-result page fit. A 32-result response exceeded 65,536 bytes and was refused. Rate saturation was checked locally. D46 projections covered the scaled and industrial fixtures. Full catalog scale and concurrent worker capacity remain unmeasured here. |
| [G1](ar-10-12-g-studio.md) | DEFERRED. Builds, 12 Chrome and 12 Windows checks, and signed HTTPS requests with two client IDs passed. Record the authenticated Web and Windows walkthrough in English and Italian before release. Include conflict, policy change, lease loss and restoration. |

## Cross-checks

[Initial run](https://github.com/Massimiliano81/karabakom/actions/runs/51611197195) and [platform comparison](https://github.com/Massimiliano81/karabakom/actions/runs/51611727362) used the same G sources. Only workflow instructions differed.

- Flutter 3.44.8 analysis passed. Windows passed all 140 tests. Ubuntu passed 136 and failed four golden tests. In one Ubuntu job the same four tests failed on the pinned baseline and H. All 11 actual PNG files matched byte for byte by path and SHA-256 across revisions. This reproduces the [earlier platform difference](ar-10-10-studio-sdk.md). The Ubuntu suite remains red. No reference images or tolerances changed.
- Ubuntu with Temurin 27 passed Maven clean verify. Across 99 Surefire reports, 1,138 tests were reported, 1,137 passed and one was skipped. No errors or failures. The separate extended-timeout run of timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes passed in 123.5 seconds.
- On the G server and ontology packages, [Native confirmation](../../tests/packaging/verify-native-confirmation.py) reached PUBLISHED and DISCOVERED. [Four-origin verification](../../tests/packaging/verify-four-origin-canonical.py) with AR1012_RECOVERY=1 passed all four exact replays and all 14 REST/MCP comparisons across expiry, restart and withdrawal. The first launch with JAVA_TOOL_OPTIONS failed the Java version prefix check before execution. Both drivers ran with that variable unset.
- Local SHA-256 for server `7a8207ac4e14e3f3b4395dab8021dfc5341dc3cd183d7f1c2e7a2428974a5085` and ontology `8b7f6d8955fd92f522399e5bb9b2a055f630ac225690ea77cf180f45d2bb9398`.

## Local diagnostics

- On Linux with Temurin 27 and Maven 3.9.11, OfferingRecordsTest passed. The server selection passed 15 of 16. RegistryTest.mixedOfferingQualification timed out in Tdb2KnowledgeStore.readApprovals on the MANUAL filter (RegistryTest.java line 604, PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN). One isolated G run reproduced it. An isolated baseline run passed in 18.37 seconds. G passed in 15.58 seconds with JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=4 -Xmx3g". Times cover the entire case. These samples cannot establish a regression or a fix. Keep the existing deadline and authorization checks.
- In disposable copies of [RegistryTest](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java), timed only the filtered call with System.nanoTime in fresh JVMs (four processors, 3 GiB heap, assertions on, new temporary store per case). In run order with the packaging rehearsal initially active, baseline 1,998 ms, G timeout, G 1,937 ms, baseline 1,709 ms. After packaging finished, G 1,700 ms, baseline 1,742 ms, baseline 1,547 ms, G 1,662 ms. Both revisions have limited margin against 2,000 ms. [SemanticRegistry.approvals](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) calls pendingReview and builds the summary before testing matchSource. Profile qualification and access checks under contention before selecting a remedy.
- G's Native 422 has a reproducible eligibility explanation. A disposable copy of the industrial store retained both Native offers in PUBLISHED state. With the original issuer, publication policy, submitter authorization and eligibility matched. Changing only issuer-uri to the demo realm and applying the installation made all three checks fail for both offers. Restoring the original issuer restored all three. Head, registration, qualification, confirmation and publication identifiers stayed fixed. The probe used RegistrationService.publicationPolicyIdentity, ResourceServer.requireSubmitter and SemanticRegistry.nativePublicationEligible with the earlier E packages. This isolates a sufficient cause for ineligibility without establishing every cause of the historical HTTP response. Configure the intended issuer and runtime grants before admission in the live rehearsal.

## B2 adapter follow-up

24 December 2026 · [H baseline](https://github.com/Massimiliano81/karabakom/commit/c78b747de4ea1b4ec59445cf9cac649492e24d9d)

**PASS for removal of a corrected output selector on Native, OpenAPI, MCP and A2A.** The new [RegistryTest](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) case uses three distinct receipts per origin, one stable offering identity and a freshly opened service for every submission. A2A supplies the schema through its supplement. A human reviewer sets the initial override through Triage. The test reads the exact saved correction after reopening, replaces the output field and checks that the assessed inventory carries a different selector and no active correction. After another reopen the original selector returns without reviving the correction. All three initial assessments per origin remain private in Triage without a review ID. The [persistence test](../../libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/OfferingRecordsTest.java) independently checks the archive entry, removal receipt and preservation on an incomplete or empty inventory.

Local Linux, Temurin 27, Maven 3.9.11. All 11 Registry invocations and one persistence case passed with zero skips. This focused follow-up exercises the service boundary. The earlier full reactor and HTTPS results belong to H's reviewed sources. No production changes.

```sh
mvn -B -ntp -pl libraries/karabakom-server -am package '-Dtest=OfferingRecordsTest,RegistryTest#removedOutputCorrection+externalOfferingIsolation+nativeOfferingClosure+protocolNativePublication+externalProductionPublicationAndDiscovery' -Dsurefire.failIfNoSpecifiedTests=false
```

## Remaining work

The maintainer deferred the [manual filter timeout](../../ROADMAP.md#open-issue--manual-approvals-filter). Establish the stability of filtered approval reads and complete D2/G1 at the deferred inspection. Self-review covered the cumulative diff, CI outcomes and limits of each claim. Independent review was unavailable. No private result surfaced in the exercised negative checks. No merge or release decision follows. Retain the production AI lock and the [first-release decision](ar-10-9-ai-qualification.md). D34.1.K remains open. D34.2 requires explicit K acceptance. R2 physical fault recovery and R3 frozen-artifact qualification remain separate.
