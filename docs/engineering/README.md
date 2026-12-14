# Engineering standards

Agentic Engineering Governance (AEG) governs how contributors change and verify Karabakom, an independent Apache-2.0, domain-agnostic semantic platform. Maintainers own these standards. Human contributors and AI coding agents share the same obligations across editors, tools and development environments.

## Authority and scope

| Layer | Responsibility |
| --- | --- |
| Repository entry points | [CONTRIBUTING.md](../../CONTRIBUTING.md) guides contributors from issue reporting through verification and pull request review. [AGENTS.md](../../AGENTS.md) routes coding agents to the required skills. |
| Engineering standards | [Coding standards](coding-standards.md) own code quality and hygiene. [Testing strategy](testing-strategy.md) owns verification levels and evidence. [Semantic governance](semantic-governance.md) owns cross-cutting semantic engineering invariants. |
| Reusable Agent Skills | Five [portable procedures](../../.agents/skills/) apply the standards during implementation planning, code maintenance, testing, semantic validation and implementation review. |
| Deterministic Quality Gates and evidence | Existing builds, tests and qualification harnesses produce observations. Automated AEG gates are planned. Evidence records identify what a particular run established. |

In these standards, “must” and imperative instructions state requirements. “Should” indicates a recommendation. Examples and sections labeled as implementation guidance describe the current checkout. Applicable [ADRs](../adr/) govern specific architectural decisions; ADRs marked historical or superseded do not authorize new implementation. The former roadmap remains suspended; the [replacement roadmap](../../ROADMAP.md) is proposed and awaits approval. Component specifications define supported contracts. Operational guides explain procedures. The checked-out build configuration and harnesses determine actual command behavior.

Documents under [analysis](../analysis/) record historical assessments and qualification outcomes for their stated checkouts. They are evidence, not current specifications or authorization for the suspended former roadmap or proposed replacement phases.
The [historical analysis inventory](../analysis/archive/inventory.json) classifies
every Markdown document and gives the archive member and SHA-256 for reports
removed from the active tree.

## Current documentation route

Use [ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md)
for the approved module architecture. For the unified registration and discovery
lifecycle, start with [Semantic Discovery](../semantic-discovery.md). Follow its
specific contracts for the [Registration API](../registration-api.md),
[Runtime Registry](../runtime-registry.md), and
[Semantic Registry](../semantic-registry.md) only for the affected boundary.
Use the [semantic metamodel](../semantic-metamodel.md) and its linked term and
validation specifications for ontology meaning. The accepted [AR.8 record](../analysis/ar-8-integrated-architecture-qualification.md)
holds the current qualification state; older analysis reports are evidence for
the checkout they name.

## Applying and maintaining the standards

Start with the task and its affected contracts. Read the relevant standard, then follow its links to the decisions, specifications and procedures needed for that change. Load task-specific details on demand.

Contributors must identify the applicable requirements, verify the result and disclose gaps. Reviewers must check scope, evidence and consistency with accepted decisions. When a contract, procedure or decision changes, update its owning document and review incoming guidance in the same change. Link to the owner wherever another document needs the rule.

If instructions disagree, identify the owners above and compare the affected claim with the local implementation. Correct stale operational guidance. If behavior diverges from a supported contract, report the discrepancy and seek a maintainer decision before relying on it. A proposed exception must identify its scope, rationale, risk, compensating evidence and review or expiry condition. Record maintainer approval before applying it. Preserve the decision history when a rule is superseded. [Adoption decision](../adr/0021-agentic-engineering-governance.md)

## Autonomous resolution of authorized work

For every authorized implementation task, investigate implementation problems and resolve them within the approved scope. This includes compilation errors, dependency conflicts, failing tests, integration problems, implementation difficulties and concrete independent-review findings. Identify the root cause and reasonable alternatives, select the simplest safe correction consistent with accepted architecture, implement it, run focused regression checks, verify the correction and continue until the authorized acceptance criteria are satisfied. Preserve valid implementation work and correct the affected portion rather than discarding an entire implementation for an isolated defect. Apply KISS and the [testing strategy's Delta-first qualification and evidence rules](testing-strategy.md) throughout.

Never weaken security controls, semantic or persistence integrity, mandatory acceptance criteria or qualification requirements to obtain a passing result. Do not treat a missing feature within the authorized implementation scope or the first failed approach as a blocker. Request maintainer intervention only when reasonable safe alternatives have been exhausted, a decision genuinely exceeds the authorized scope, or conflicting mandatory requirements cannot be reconciled. Preserve failed observations and report any remaining gap accurately.

## Governance validation

The [evaluation scenarios](governance-validation.md) exercise the routing and evidence rules. The [AEG.6 validation record](../analysis/agentic-governance-validation.md) identifies the baseline, observed agent decisions and limits of the evaluation.
