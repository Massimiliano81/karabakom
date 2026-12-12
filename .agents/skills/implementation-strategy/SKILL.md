---
name: implementation-strategy
description: Scope a requested change before editing Karabakom. Use when choosing an implementation path, assessing its impact or revising a plan after a material discovery.
---

# Plan an implementation

Start with the requested outcome. For a trivial edit, a sentence naming the
edit and its check can be the whole plan. For an analysis-only request,
deliver the assessment and stop before editing or executing implementation tests.

## Establish scope

1. Describe what a caller or reader should observe. Turn the requested outcome
   into acceptance criteria, including any behavior that must be preserved.
2. Identify the owning component, entry point and affected consumers. Locate
   the contract, ADR or configuration that answers each open question. Consult
   the [current documentation route](../../../docs/engineering/README.md#current-documentation-route)
   if ownership is unclear. Treat analysis reports as checkout-specific evidence,
   not current implementation guidance.
3. Follow the relevant path from entry point to observable result. Inspect the
   nearby implementation, callers and tests needed to distinguish plausible
   explanations. Reuse earlier analysis while its assumptions and inputs hold.

## Choose an approach

1. Identify existing components or supported alternatives that meet the criteria.
   Compare the smallest viable change with alternatives only where the choice
   affects behavior, complexity or compatibility.
2. Trace the proposed change across public contracts, trust boundaries, stored
   data and semantic editions. Identify who could observe a difference and how.
3. Select an initial level using the [testing strategy](../../../docs/engineering/testing-strategy.md).
   Pass the affected boundaries and reason for that level to [testing](../testing/SKILL.md).
   Flag semantic questions for [semantic validation](../semantic-validation/SKILL.md)
   within that verification plan.
4. Identify assumptions, unsupported cases and decisions that need an owner.
   Resolve material uncertainty before taking an action that depends on it.

## Deliver the plan

State the smallest implementation, the affected paths, the acceptance checks
and any unresolved decision. Include the order of work where one change
depends on another. Finish when implementation can proceed within scope or
the specific decision blocking it is clear.

Reopen only the affected part of the plan when requirements, implementation
shape or material risk change.
