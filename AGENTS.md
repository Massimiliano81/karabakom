# Karabakom agent instructions

## Project orientation

Karabakom is an independent, Apache-2.0, domain-agnostic semantic platform.
Start with the [project README](README.md) for product scope. Java libraries live in
`libraries/`, ontology distributions in `ontology/`, and qualification harnesses in
`tests/`. Use the affected component's specification in `docs/` to identify its contract.
For current ownership, start with [the engineering index](docs/engineering/README.md#current-documentation-route):
the consolidated platform architecture is [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md),
and the active lifecycle contract is [Semantic Discovery](docs/semantic-discovery.md).
Reports under `docs/analysis/` record qualification for their stated checkout;
they do not supersede current specifications. Historical reports in the
[checksum inventory](docs/analysis/archive/inventory.json) are retained in its
verified archive.

## Authority and operational boundaries

The [Engineering Standards](docs/engineering/README.md) govern work by human
contributors and agents. Applicable [ADRs](docs/adr/) own architectural decisions;
historical and superseded ADRs do not authorize new implementation.
Component specifications define supported behavior. Skills describe procedures.
The checked-out build configuration and verification harnesses determine what commands do.
See [ADR 0021](docs/adr/0021-agentic-engineering-governance.md) for this division of authority.

Apply the [environment inspection rule](docs/engineering/coding-standards.md#environment-inspection) during preflight and diagnostics.

Establish the working-tree baseline and preserve unrelated changes. Make only
edits authorized by the task. Staging, committing, switching branches, pushing
and external repository operations require explicit authorization.
Apply the [logical Git index integrity rule](docs/engineering/coding-standards.md#logical-git-index-integrity)
on every task: disable optional Git locks for read-only inspection and preserve
HEAD, branch, logical index entries, staged inventory and pre-existing changes.
If guidance conflicts or an architectural decision is unresolved, use the
decision and exception process in the Engineering Standards. Report the open
question before relying on an unsupported behavior or expanding scope.

## Simplicity First

The previous [roadmap](ROADMAP.md) remains suspended. AR.0.1 is completed.
The consolidated semantic platform architecture is approved under [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md).
AR.2 is accepted with maintainer exceptions, AR.3 is accepted with a maintainer
exception. AR.4 Registry Consolidation is accepted, and AR.5 Persistence Internal
Refactoring is accepted with a maintainer exception. AR.6 Unified Server is accepted with a documented residual limitation. AR.7 Unified Registration Lifecycle is accepted and completed. AR.7.1 Test Suite
Reengineering and Coverage Preservation is ACCEPTED WITH DOCUMENTED LIMITATIONS based on commit `26f30fe61b65319b1e8d19683744313a88521e2a`. AR.7.2 PASS is accepted at commit `dc0b035333f91e6c1abb4669b8694b716a01ae45`. AR.8 Integrated Architecture Qualification is accepted and completed at `981dd1c45282fbdba6a0f6a9fbaf29480289bf4f`. The reconciled AR.9 R1–R3 roadmap is accepted; R1.0 and the limited R1.1.C Local Administrator and secure bootstrap backend increment are authorized for implementation. Every subsequent AR phase requires separate
maintainer authorization. Step 24 must not resume. The replacement development
roadmap is accepted for R1–R3. AR.9.1 Studio reconciliation is accepted. ST-D01–ST-D12
in the [roadmap](ROADMAP.md) govern Studio. Only R1.0 Flutter Foundation and
Design System is authorized for Studio implementation; the limited R1.1.C Local Administrator and secure bootstrap backend increment is implemented pending maintainer acceptance. The R1.0 technical foundation is implemented under
`frontend/` with English-only initial localization. For each later Studio screen or coherent
increment, assess backend capability, specify function, layout, interactions
and security/governance, then obtain explicit maintainer approval before
implementation. Qualify, review and seek maintainer acceptance before starting
another increment. Ordinary technical decisions and defect fixes within an
approved increment remain autonomous. See the proposed [R1 sequence](ROADMAP.md#proposed-r1-execution-and-approval-boundary).

Keep Karabakom focused, maintainable and lightweight as a Semantic Discovery
Engine. Apply KISS, YAGNI and Reuse First in architecture assessments, roadmap
proposals, implementation and code reviews.

Choose the simplest solution that satisfies the approved requirements. Reuse
existing components and evolve them incrementally. Defer speculative features
and introduce a generic framework only when concrete use cases justify it.
Avoid unnecessary modules, services, abstractions, interfaces, configuration
layers and persistence mechanisms. Minimize external dependencies. A higher
conformance score alone does not justify an optional standards capability.

Weigh maintenance cost, operational complexity and time to market. Prefer
removing unnecessary complexity over adding mechanisms to manage it. Every
design must preserve security, semantic correctness, governance and persistence
integrity.

Before proposing a new architectural component, answer these questions:

1. What concrete requirement does it satisfy?
2. Can an existing component satisfy that requirement?
3. Is the new component necessary for the current release?
4. Can it safely be introduced later?
5. Is its long-term maintenance cost justified?

Defer the component if the current release does not need it.

## Mandatory skill routing

Apply each skill whose condition matches the task. If automatic discovery is
unavailable, open the linked `SKILL.md` and follow it directly.

- [implementation-strategy](.agents/skills/implementation-strategy/SKILL.md) applies
  before nontrivial implementation affecting behavior, architecture, public contracts,
  semantic artifacts, persistence, security or build behavior. For a trivial edit,
  identify the change and its check in a sentence.
- [code-maintenance](.agents/skills/code-maintenance/SKILL.md) applies when changing
  source code, configuration, semantic artifacts or documentation. Limit maintenance
  checks to the affected paths and their consumers.
- [testing](.agents/skills/testing/SKILL.md) applies whenever a change needs
  verification. It coordinates execution and evidence accounting under the
  [testing strategy](docs/engineering/testing-strategy.md).
- [semantic-validation](.agents/skills/semantic-validation/SKILL.md) applies when a
  change affects semantic meaning, ontology artifacts, SHACL, mappings, reasoning,
  semantic matching or contracts, graph boundaries, semantic persistence or related
  supported behavior. Include its findings in the same verification record.
- [implementation-review](.agents/skills/implementation-review/SKILL.md) applies to
  substantive changes before final acceptance. A trivial documentation edit needs
  only a lightweight review. For critical changes, apply the testing strategy's
  independent-review policy and report any unavailable independent review.

## Implementation workflow

Follow the [autonomous resolution standard](docs/engineering/README.md#autonomous-resolution-of-authorized-work) for every current and future authorized implementation task.

1. Establish the requested outcome, acceptance criteria and authorized scope.
   For investigation alone, answer the question from targeted evidence. Skip edits
   and builds unless the request calls for them.
2. Select the applicable skills and identify affected contracts. Use the testing
   strategy to keep qualification proportional to the change's scope and risk
   while meeting mandatory security, semantic correctness and data integrity checks.
3. Apply maintenance as you implement the change and
   use specialized semantic procedures for the affected claims.
4. Perform focused verification. Review the complete task diff and its evidence,
   including new files, and correct material findings within scope.
5. Identify results invalidated by corrections and run the remaining applicable
   final checks. Account for the outcome against the acceptance criteria.

## Context and execution efficiency

Load only the applicable skills and standards. Follow supporting references as
questions arise about a specific path, contract or check. Carry the same impact
assessment and verification record through implementation and review. Reassess
when requirements, assumptions, implementation shape or material risk change.

Apply the testing strategy's evidence reuse policy before repeating a check or
relying on a prior result. Preserve required coverage, fresh acceptance runs and
applicable CI gates. For a trivial change, keep the plan and results in the task
response without a standalone report.

## Completion and reporting

Finish applicable maintenance, review and verification. Report the implemented
outcome, material changes, verification level and supporting evidence. Use the
testing strategy's evidence states and explain failed, unavailable or inapplicable
checks. Claim success only where admissible evidence supports it.

Stop when the authorized work is complete or an unresolved decision, missing
permission or external blocker prevents further progress. Identify any remaining
risk, decision or blocked work in the final response.
