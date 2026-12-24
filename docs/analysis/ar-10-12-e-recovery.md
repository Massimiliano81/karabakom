# AR.10.12.E — Recovery and discovery after lease loss

24 December 2026 · [Qualification matrix](ar-10-12-a-assessment.md) · [Baseline D](https://github.com/Massimiliano81/karabakom/tree/cb1b65f6f133e8d551c9c0ce29556046260580d9) · [Tested revision](https://github.com/Massimiliano81/karabakom/tree/fdbbd125e7b402bff05285d70f7359aef8cbd24d) · [First CI attempt](https://github.com/Massimiliano81/karabakom/actions/runs/51602017134)

**E1 and E2 pass for the cases below.** Local results include eight Registry cases with zero skips, one extended timeout case and 14 REST/MCP comparisons. Changes are confined to tests and evidence. Integrated acceptance remains open.

## E1 — Recovery around commit

[RegistryTest](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) uses a mixed OpenAPI receipt with automatic approval disabled before correction. [ApprovalChecks](../../libraries/karabakom-server/src/test/java/org/karabakom/registration/ApprovalChecks.java) wraps the real journal for one call. The rollback fault runs inside the TDB2 transaction after its authorization check. The response fault runs after the real writer returns. Each subsequent observation uses a reopened installation.

| Fault | Observed result |
| --- | --- |
| Correction before commit | Head unchanged, no correction. The same command could be submitted again. |
| Correction committed, response lost before reassessment | One durable correction. Stale replay returned `QUALIFICATION_STALE`. Explicit reassessment changed generation and produced a pending review. |
| Publication before commit | Independent human confirmation and audit survived. The old head remained current, with no publication in history. |
| Publication committed, response lost | Reconciliation reported zero completed calls after the injected exception. The journal and new graph proved the commit. The next reconciliation did no work. One confirmation and one publication remained, with identical qualification evidence, correction and reviewer audit. |

The separate 100-operation replacement case checked the active predecessor before replacement, supersession, active successor and replay of the same publication ID. The extended publication timeout case passed locally (123.7 s). It ran separately against the unchanged D production sources.

## E2 — Packaged discovery

The [four-origin driver](../../tests/packaging/verify-four-origin-canonical.py) creates a disposable installation with Native, OpenAPI, MCP and A2A publications. Its synthetic work catalog starts with two entries. Negative cases add a third meaning, an ambiguous receipt and a private registration. The opt-in [lease probe](../../tests/packaging/PackagedLeaseRecovery.java) copies that closed installation and starts three JVMs with loopback HTTPS, signed tokens, separate runtime and withdrawal principals, source-restricted readers and a broader consumer explicitly granted the private capability for search. The MCP client uses protocol `2026-07-28`. Each pair compares REST with MCP structured content except evaluation time, checks MCP text agreement and rejects truncation.

| Stage | Expected and observed |
| --- | --- |
| Last Native lease | One available result, zero after expiry (7 s lease, 8 s wait), one after registration with a fresh generation. Semantic head unchanged. |
| First restart | Zero available, one when unavailable offerings are included. OpenAPI reader sees only its provider. Native registration restores availability. Withdrawal hides the offer even with unavailable results requested. |
| Second restart | Zero Native results in both modes. OpenAPI remains visible. Broader search returns exactly OpenAPI, MCP and A2A. Search for the private archive capability returns zero. |

An initial probe incorrectly expected withdrawal to replace the latest publication. The journal preserves the historical publication and records withdrawal separately. The corrected probe checks retained confirmation, publication and exactly one withdrawal event alongside discovery exclusion.

## Reproduction

Linux, Temurin 27.0.1.1+4, Maven 3.9.11, Python 3.12.16. Select Java 27 through `JAVA_HOME` and `PATH`. Local packaged SHA-256 values are `bfdae45205565f9982a1322c4ecaf7053111310d5d7f3be4c70d63a11e323751` (server) and `df45df7015739fc9de3455f9b2d1a3d7b1c23aeb864a35444fa4f534f9e13ac4` (ontology). The first CI attempt stopped before compilation when Maven Central returned HTTP 429 for the MCP and Jackson BOMs. The [retry](https://github.com/Massimiliano81/karabakom/actions/runs/51602427711) on `5cde8519` changed only the temporary workflow to use the Google-hosted Central mirror. It passed all eight Java cases (zero skips) and all three packaged stages with 14 matching REST/MCP pairs. CI SHA-256 values were `df46e9cf5724da8d2e206f8ff5034abae2b6ef75b4e9f2625c034ddd0b8f78a3` (server) and `1f2c0b1b26fb9c8857d841c25d1d251ddc9e9ebf7c37f5122331d654dd50f698` (ontology).

```sh
mvn -B -ntp -pl libraries/karabakom-server -am package '-Dtest=RegistryTest#interruptedCorrectionAndPublication+approvalInterleavingsAndCorrectionAccess+independentOfferingPublication+governedPublicationAndRecovery+restartRechecksProviderAndPolicyBeforePublication+interruptedRegistryValidationKeepsModelsUntilProtectedUseCompletes+automaticOfferingApproval+mixedOfferingQualification' -Dsurefire.failIfNoSpecifiedTests=false
AR1012_RECOVERY=1 python3 -B tests/packaging/verify-four-origin-canonical.py
mvn -B -ntp -pl libraries/karabakom-server -am -Pextended-timeout test '-Dtest=RegistryTest#timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes' -Dsurefire.failIfNoSpecifiedTests=false
```

These are targeted Java and packaged tests. The injected failures and orderly JVM restarts leave physical storage failure and power loss for R2. The full reactor, Windows and Web walkthrough, performance qualification, independent review and frozen-release verification remain outside this result.

## Consumer discovery follow-up

24 December 2026 · [Provider responsibility baseline](https://github.com/Massimiliano81/karabakom/tree/8e679e305e1d372a76ead19165df4a57bf08f630) · [Consumer requirements](../../ROADMAP.md#r2-sdk-deliverables)

The expanded [lease probe](../../tests/packaging/PackagedLeaseRecovery.java) checks the default request by omitting `includeUnavailable` and also exercises explicit false and true. Each query compares REST and MCP and checks the expected provider set. In this fixture, all returned rows are conditional. Availability alone cannot establish compatibility.

| Observation | Result |
| --- | --- |
| Native registration, expiry and re-registration | Default search returned one ACTIVE result. After expiry, the operational search returned zero and the authorized catalog returned one NO_ACTIVE_INSTANCE result at the same semantic head. A new generation restored one ACTIVE result. |
| Restart and withdrawal | The default search returned zero after restart. Each restricted catalog reader saw only its own provider. Withdrawal hid the Native offering even in catalog mode. |
| Restart after withdrawal | The broader reader saw exactly OpenAPI, MCP and A2A in catalog mode. The private archive capability returned no rows despite a capability grant. |

Run `AR1012_RECOVERY=1 python3 -B tests/packaging/verify-four-origin-canonical.py` from the reactor root after packaging. The first run included six pairs after withdrawal. The broader reader saw zero results by default, then the private capability check hit HTTP 429 on request eleven. The [shared listener](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java) admits ten discovery requests per minute. The final probe retains default searches before expiry and after restart and omits the extra default search after withdrawal. It preserves the private capability check and leaves all production limits unchanged.

The local Temurin 27 run passed 15 paired searches in three server processes. Server and ontology SHA-256 values matched the [H packages](ar-10-12-h-review.md#cross-checks). No server code changed. These observations cover the packaged discovery endpoints. Language-specific SDK tests, a mixed receipt served through those clients and denial without catalog permission remain separate acceptance checks.
