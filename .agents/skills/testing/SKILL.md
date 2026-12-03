---
name: testing
description: Plan, coordinate and account for verification when a Karabakom change needs focused checks, regression, qualification or a decision about reusing prior evidence.
---

# Verify a change

Use the [testing strategy](../../../docs/engineering/testing-strategy.md) to
decide the verification level, escalation, admissibility and evidence states.
Keep one record of checks across planning, implementation and final review.

## Plan verification

1. Start with the impact assessment and acceptance criteria. Confirm Incremental,
   Standard or Full Qualification against the actual affected boundaries.
2. Map each applicable area to a check, inputs, expected outcome and evidence
   location. Consult the [Maven reactor](../../../pom.xml) and affected module
   configuration for Java checks. For packaged installations or recovery,
   consult the [packaging driver](../../../tests/packaging/verify.py),
   [upgrade harness](../../../tests/packaging/verify-upgrade.py) and relevant
   [qualification record](../../../docs/analysis/semantic-discovery-final-acceptance.md).
3. For semantic impact, use [semantic validation](../semantic-validation/SKILL.md)
   to select and interpret the semantic checks. Identify which ones already
   run inside a module, reactor or packaged suite.
4. For proposed reuse, compare the original run with every relevant input
   specified by the standard. Record the comparison and original result.
   Schedule a fresh check whenever evidence is insufficient or freshness is required.

## Verify during implementation

Run the focused checks that discriminate the requested behavior, including
relevant negative cases. For a prose-only typo, inspect the correction in
context and verify affected links. Capture results against the actual inputs.

On failure, identify the first unmet expectation and inspect its fixture,
environment and implementation. Preserve the failed result. If the finding
changes the impact assessment, reassess the level and extend the plan.
Carry forward admissible results when the underlying inputs still match.

## Complete verification

After implementation review and corrections, identify invalidated results and
run the remaining applicable checks. Honor mandatory coverage, fresh acceptance
runs and applicable CI gates when considering reuse. Incorporate each semantic
result once, with its scope and limits.

Report one of PASS, FAIL, REUSED, NOT_APPLICABLE or NOT_RUN for each check
using the standard's definitions. Link the evidence, explain exclusions and
blockers, and state residual risks. Finish the accounting when every required
area has a disposition. Identify any unmet acceptance criterion explicitly.
