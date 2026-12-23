# Testing strategy

## Select the verification level

Choose the highest applicable level from actual impact and risk. Diff size and commit identity do not determine the level. Historical Incremental, Standard and Full Qualification labels retain their original scope.

| Level | When required | Minimum verification |
| --- | --- | --- |
| Level 1 — Ordinary regression | Routine development and local documentation changes | Run fast relevant tests and review the diff. For documentation, check structure, links, claims and checkout consistency. Pure prose needs no Java compilation unless it changes executable guidance or a supported contract. |
| Level 2 — Targeted qualification | Changed behavior, contracts, fixtures or limited risk boundaries | Exercise affected modules, representative negative cases and packaged or semantic scenarios that distinguish the changed behavior. Escalate security, governance, persistence and compatibility paths as their impact requires. |
| Level 3 — Milestone qualification | Completion of an approved functional milestone | Integrate its completed scope across applicable reactor, packaged, consumer, semantic, security, recovery and operational boundaries. Run explicitly fresh milestone gates; reuse admissible unchanged evidence for the rest. Obtain independent critical review when technically available. |
| Level 4 — Final release qualification | Candidate public release artifacts | Verify the actual release artifacts, installation, Studio, four-origin onboarding, discovery, security, logging, recovery, documentation and license/attribution review against the complete release scope. Use admissible accumulated evidence and rerun affected, uncertain, unqualified and explicitly fresh release gates. |

An editorial change documenting an existing verification procedure is Level 1. A change to what a consumer can rely on requires reassessment. If a focused change reveals effects on a supported contract, persistence, security, ontology compatibility or another critical boundary, escalate the affected checks. Update the scope and evidence plan before acceptance.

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

For significant changes, inventory changed production components, execution paths, semantic contracts, security and governance controls, fixtures and test inputs, and affected assertions. Classify each prior result as **AFFECTED**, **UNAFFECTED**, **UNCERTAIN** or **PREVIOUSLY UNQUALIFIED**. Rerun affected, uncertain and previously unqualified scenarios plus explicitly mandatory fresh milestone or release gates. Reuse an unaffected result only after demonstrating equivalence of relevant inputs, built artifacts, dependencies, configuration, fixtures, semantic editions and execution environment. Link the original result and record identifiers, digests or equivalent comparisons. Reuse must preserve complete mandatory coverage and applicable CI gates. A changed Git commit alone does not invalidate evidence. Never report an unexecuted or unsupported check as PASS. Preserve meaningful tests and assertions while reducing repeated setup, ontology loading, fixture work and builds where justified; optimization is not a separate mandatory refactoring project.

## Current implementation guidance

AR.7, AR.7.2 and AR.8 are accepted and completed. AR.9 proposes the first-release delivery sequence; it authorizes no implementation. Step 24 remains suspended.

AR.7.1 separates one real production-duration Registry publication deadline test from ordinary regression. The Server Surefire configuration excludes its `extended-timeout` tag by default. AR.7.2 ran the mandatory `extended-timeout` profile in addition to the complete ordinary reactor and applicable packaged, performance, recovery and historical compatibility campaigns. The profile runs the tagged test through the same production deadline; a focused command is `mvn -o -B -Pextended-timeout -pl libraries/karabakom-server -am '-Dtest=RegistryTest#timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes' '-Dsurefire.failIfNoSpecifiedTests=false' test`. Track ordinary regression and this campaign's duration separately. The fast `PersistenceExecutionTest` deadline cases and Registry interruption case remain in ordinary regression.

Run Maven from the [reactor root](../../pom.xml). With the offline dependencies available, a focused example is `mvn -o -B -pl libraries/karabakom-registry -am test`. Complete regression uses `mvn -o -B clean verify`. The reactor includes the ontology aggregator and the Java libraries. Use the checked-out POMs for module selection and prerequisites.

For packaged HTTPS and independent consumers, select the current scenarios in the [packaging drivers](../../tests/packaging/) according to impact. The default `verify.py` Native rehearsal is obsolete for the AR.7 lifecycle; its applicable assertions have equivalent final-code evidence in AR.7.2. For historical recovery, use the [upgrade harness](../../tests/packaging/verify-upgrade.py) with the required retained originals and archives.

## Execution routes after TEST.1

Select by changed boundary first. Keep the existing fresh milestone and release gates.

| Purpose | Selection |
| --- | --- |
| Developer feedback | Select relevant Surefire classes or methods and Flutter files. For scoring, run `python -B -m unittest discover -s tests/d34i4 -p test_metrics.py` from the root with assertions enabled. |
| Module integration | Use `mvn -o -B -pl libraries/karabakom-server -am test` or the affected module. Include the callers whose contracts changed. In this reactor `*IntegrationTest` classes run under Surefire. |
| Complete regression | Run the clean reactor above. In `frontend/`, resolve the lockfile, then run `flutter analyze --no-pub` and `flutter test --no-pub`. Compare the discovered classes, cases and individual skips with the expected inventory. |
| Packaging and deployment | Use the [Native](../../tests/packaging/verify-native-confirmation.py), OpenAPI, MCP, A2A and [four-origin](../../tests/packaging/verify-four-origin-canonical.py) confirmation drivers for current lifecycle evidence. Select setup, sector, discovery, upgrade and deployment checks separately. Preserve historical SDK probes for replay questions. |
| Performance and capacity | Keep bounded-work assertions with the behavior they protect. Select `EnglishThreeScalingBenchmark` explicitly. Run D34 scale programs, index footprint measurements, packaged load and production-duration tests separately when required. |
| External prerequisites | Account for Keycloak tokens, private-interface availability, platform runners, retained archives and disposable infrastructure explicitly. A skipped prerequisite supplies no positive evidence. |
| Research | Never bulk-execute `tests/**/*.py`. Historical simulations and ledger replays cannot qualify current application behavior. Live inference requires separate authorization. Keep scoring keys and holdouts outside development and outbound payloads. |

For a network-free contract check run `python -B verify.py --contracts-only` from
`tests/d34i/` in a disposable copy with no request log. For a freeze check verify
that [benchmark.json](../../tests/d34k2b/benchmark.json) exists before running
`python -B tests/d34k2b/benchmark.py` from the root. The authoring program creates
the file if absent. Compare the LF digest with the [TEST.1 record](../analysis/test-suite-consolidation.md).
Never regenerate missing acceptance inputs as part of regression.
