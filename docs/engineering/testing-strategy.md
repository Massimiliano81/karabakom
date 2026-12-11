# Testing strategy

## Select the verification level

Choose the highest applicable level from actual impact and risk. Diff size does not determine the level.

| Level | When required | Minimum verification |
| --- | --- | --- |
| Incremental | Localized change, documentation, small fix or limited refactoring | Review the diff, run focused checks and affected-module tests where applicable. For documentation, check structure, links, claims and consistency with the checkout. Pure prose needs no Java compilation or Maven tests unless it affects executable examples, build behavior or supported contracts. |
| Standard | New functionality, normal semantic metamodel evolution or a change to supported behavior beyond a localized fix | Run complete reactor regression, relevant semantic validation and affected contract checks. Review documentation for consistency. |
| Full Qualification | Milestone acceptance, architectural or security-critical change, persistent format change, historical compatibility change or significant cross-cutting impact | Complete reactor regression and all applicable packaged artifact, independent consumer, integration and end-to-end checks. Verify restart, recovery and cold restore, historical compatibility, semantic qualification and security boundaries wherever applicable. Account for each qualification area. |

An editorial change documenting an existing verification procedure is Incremental. A change to what a consumer can rely on requires reassessment. If a focused change reveals effects on a supported contract, persistence, security, ontology compatibility or another critical boundary, escalate to at least Standard. Use Full Qualification for the triggers above. Update the scope and evidence plan before acceptance.

## Regression and review

Preserve regression coverage. Modify or remove a test only with a documented reason such as an approved contract change or demonstrably equivalent coverage. Exercise representative negative cases at stable, externally observable boundaries. Choose cases that distinguish behaviors and avoid redundant permutations. Where appropriate, derive expected results independently of the implementation, for example from a pinned fixture and its documented contract.

Review scope, fixtures, expected outcomes and outstanding failures before expensive final qualification. For critical changes obtain independent review when technically available. If unavailable, identify the missing review and residual limitation. When useful, record elapsed time for analysis, implementation, testing, corrections and review, qualification and documentation. Use those observations to reduce repeated work while preserving coverage.

## Evidence and reuse

Record the check, scope, command or review method, input and artifact identities, result and evidence location. Use one state per check.

| State | Meaning |
| --- | --- |
| PASS | The check ran on the stated inputs and met its acceptance criteria. |
| FAIL | The check ran and did not meet its criteria. Retain the finding and identify any subsequent corrective run. |
| REUSED | A traceable earlier successful check supplies admissible evidence for this scope. Identify the original run and the comparison establishing reuse. |
| NOT_APPLICABLE | The check falls outside this scope. Give the reason. |
| NOT_RUN | An applicable check has no admissible result. Explain the blocker, including unavailable tooling or unsupported execution. |

Reuse is permitted only after demonstrating that all relevant inputs, built artifacts, dependencies, configuration, fixtures, semantic editions and execution environment are unchanged. Link the original result and record identifiers, digests or equivalent comparisons for each relevant input. If equivalence cannot be established, rerun the check. Reuse must satisfy the required coverage and cannot waive mandatory verification, a fresh milestone acceptance run or an applicable CI gate. Never report an unexecuted or unsupported check as PASS.

## Current implementation guidance

For the approved AR.7 sequence, the functional and performance checkpoint uses focused executable evidence. AR.7.1 then preserves coverage while improving test efficiency. AR.7.2 performs AR.7 Full Qualification and independent critical-change review; AR.7 remains IN PROGRESS until AR.7.2 passes. This sequence does not waive Full Qualification checks or the evidence reuse requirements above.

AR.7.1 separates one real production-duration Registry publication deadline test from ordinary regression. The Server Surefire configuration excludes its `extended-timeout` tag by default. AR.7.2 must run the mandatory `extended-timeout` profile in addition to the complete ordinary reactor and all applicable packaged, performance, recovery and historical compatibility campaigns. The profile runs the tagged test through the same production deadline; a focused command is `mvn -o -B -Pextended-timeout -pl libraries/karabakom-server -am '-Dtest=RegistryTest#timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes' '-Dsurefire.failIfNoSpecifiedTests=false' test`. Track ordinary regression and this campaign's duration separately, and include both in the Full Qualification time account. The fast `PersistenceExecutionTest` deadline cases and Registry interruption case remain in ordinary regression.

Run Maven from the [reactor root](../../pom.xml). With the offline dependencies available, a focused example is `mvn -o -B -pl libraries/karabakom-registry -am test`. Complete regression uses `mvn -o -B clean verify`. The reactor includes the ontology aggregator and the Java libraries. Use the checked-out POMs for module selection and prerequisites.

For packaged HTTPS and independent consumers, use the [packaging driver](../../tests/packaging/verify.py). For historical recovery, use the [upgrade harness](../../tests/packaging/verify-upgrade.py) with the required retained originals and archives. See the [acceptance commands and evidence](../analysis/semantic-discovery-final-acceptance.md) and [closure decision](../analysis/semantic-discovery-final-acceptance-closure-2.md) for examples of fresh and reused results.
