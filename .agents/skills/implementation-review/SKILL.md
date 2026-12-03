---
name: implementation-review
description: Review a completed or substantially implemented change against its acceptance criteria before final verification, including corrections and remaining qualification needs.
---

# Review an implementation

Use the established scope, focused results and applicable contract as review
inputs. Consult the [coding standards](../../../docs/engineering/coding-standards.md)
for quality and hygiene questions and the [testing strategy](../../../docs/engineering/testing-strategy.md)
for critical-change review and remaining verification.

## Inspect the result

1. Compare the requested outcomes with observable behavior or documentation.
   Inspect the complete task diff, including staged edits and the contents of
   newly created files. Distinguish pre-existing work using the entry baseline.
2. Trace consequential changes through callers, module boundaries and supported
   contracts. Check compatibility, trust decisions and resource lifecycle
   where an affected path crosses those boundaries.
3. Examine new components and dependencies for justified complexity and reuse.
   Inspect the affected cleanup and documentation against the coding standard.
   For a removal, consult the evidence of direct and indirect usage.
4. Match acceptance criteria to focused results. For semantic changes, inspect
   the scoped semantic evidence and its limits. Identify any criterion still
   dependent on a final check.
5. For a critical change, apply the independent-review policy. Record the
   independent assessment when available. If unavailable, identify the gap
   and residual risk. Describe any repeat inspection by the author as self-review.

## Resolve findings

For each material finding, identify the affected path, concrete requirement,
observable consequence and evidence. Exclude aesthetic preferences,
speculation and unrelated cleanup. Correct material findings within the
authorized scope. Report any decision or correction outside that scope.

Inspect the corrected diff and identify exactly which previous results the
correction invalidates. Use the existing verification plan for affected
rechecks and mandatory final checks. Revisit strategy only if the findings
change requirements, implementation shape or material risk.

## Report readiness

Summarize material findings and their disposition, corrections, outstanding
risks and remaining checks. State whether the implementation is ready for
final verification and explain any blocker. Finish when the disposition is
clear and the verification plan accounts for the corrected inputs.
