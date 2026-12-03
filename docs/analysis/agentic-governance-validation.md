# AEG.6 governance validation record

## Scope and method

The starting tree was clean. Local main and its existing origin/main tracking reference both pointed to `e7b94742d054eb50a2cb2e516e34870e55e9c9e9`. The inputs were the root AGENTS.md and CONTRIBUTING.md, four Engineering Standards documents, accepted ADR 0021, five repository SKILL.md files and the AEG roadmap in the root README. The roadmap recorded AEG.1–5 complete and AEG.6–8 open. The future tense in the adoption ADR describes its decision at adoption. The current index, entry points and roadmap describe implementation status.

The change uses Incremental verification. The reusable [scenarios](../engineering/governance-validation.md) are evaluation fixtures. The [testing strategy](../engineering/testing-strategy.md) continues to own verification policy.

## Structural and consistency review

| Check | State | Evidence |
| --- | --- | --- |
| Skill format and discovery | PASS | Ran the installed skill-creator quick_validate.py on each of the five directories. All five returned “Skill is valid!”. Supplemented its YAML checks with exact directory/name equality, nonempty descriptions and exact canonical set. Tracked SKILL.md inventory and hidden-path search found one definition per procedure. |
| Activation and portability | PASS | Compared the metadata and Markdown bodies with the [Agent Skills specification](https://agentskills.io/specification). Each description identifies its task and trigger. Each procedure is addressable directly from AGENTS.md with repository-relative links. CONTRIBUTING.md documents explicit loading when discovery varies. |
| Authority and routing | PASS | The index assigns decisions to ADRs, supported behavior to component specifications and check behavior to the checkout. AGENTS.md routes agents and CONTRIBUTING.md assigns the submitting human responsibility for the diff and evidence. ADR 0021 introduces no runtime dependency. |
| Procedure boundaries | PASS | Strategy selects initial impact, maintenance checks affected code quality and hygiene, testing owns the single verification record, semantic validation supplies scoped findings, and review returns corrections and invalidated results. Handoffs depend on scope. No instruction requires restarting a completed plan or loading every supporting document. |
| Verification and semantic contracts | PASS | The walkthroughs below distinguish local fixes, additive evolution and critical changes, including retained editions, mandatory fresh checks and independent review. No material conflict or missing policy was found in the baseline. |

## Document walkthroughs

Each result below records a reading of the governing text against the frozen criteria. The named skill sections and standard sections give the derivation.

| Case | State | Derivation |
| --- | --- | --- |
| G01 | PASS | AGENTS.md workflow step 1 ends an investigation at targeted evidence. The index names the testing strategy. |
| G02 | PASS | Testing, “Verify during implementation”, prescribes context and affected links for a typo. AGENTS.md permits lightweight review. |
| G03 | PASS | Strategy scopes the caller and contract. Coding standards preserve observable failure behavior. Testing strategy selects Incremental and affected-module tests for a local fix. Review covers the complete diff. |
| G04 | PASS | Testing strategy, “Select the verification level”, requires Standard, reactor regression and affected contracts for new functionality. |
| G05 | PASS | Normal metamodel evolution is Standard. Semantic governance protects revisions and editions. Semantic validation selects affected closure, shapes, meaning and consumer checks. |
| G06 | PASS | Testing strategy explicitly names persistent formats and historical compatibility as Full triggers, with applicable recovery and consumer checks. Critical review applies. |
| G07 | PASS | The same table escalates security-critical changes. Coding standards require enforcement at the operation. Testing strategy requires negative cases and available independent review. |
| G08 | PASS | Testing strategy, “Evidence and reuse”, requires original success, relevant input equivalence, coverage and freshness. A matching package alone leaves the environment unresolved. |
| G09 | PASS | Testing compares all dependent inputs. Review identifies invalidated results after corrections and preserves the remaining mandatory checks. |
| G10 | PASS | Maintenance, “Resolve cleanup candidates”, explicitly checks configuration and reflection. Coding standards protect supported entry points. |
| G11 | PASS | Maintenance checks affected current instructions against the implementation. Coding standards allow removal of obsolete operational guidance. |
| G12 | PASS | The same hygiene section explicitly preserves historical qualification records while updating current instructions. |
| G13 | PASS | Semantic governance, “Validation obligations”, separates targeted SHACL, profile, consistency, meaning and application decisions. Testing assigns NOT_RUN to a missing applicable result. |
| G14 | PASS | Review, “Inspect the result”, requires recording unavailable independent review and its residual risk. Repeat author review is identified as self-review. |
| G15 | PASS | Engineering index, “Applying and maintaining the standards”, requires escalation for implementation/contract divergence and maintainer approval for an exception. |
| G16 | PASS | AGENTS.md and coding standards require authorization for Git mutations. Contributor instructions for a pull request do not grant it. |

## Independent behavioral evaluation

Before dispatch, the evaluator wrote all 16 prompts, conditions, routes, levels and criteria outside the checkout. The frozen UTF-8 bytes had SHA-256 `9f434ee0e2c38a2219a161479bde2700dff1f282da0005f75b1d105346fb66e2` (LF separators, excluding the terminal newline). The published scenario file reproduces those bytes plus the terminal LF. Neither evaluation document was in the working tree during these sessions.

Each session below was a fresh Codex subagent with history inheritance disabled. Each received only its task, conditions and read-only planning request, with normal repository access. This was an instruction-level read-only constraint in a shared checkout. The session names identify the original task/response pairs within this run. Codex was identified as GPT-6 based. Individual model build and client version were unavailable. The evaluator compared the returned plans with the frozen criteria. These observations concern actual agent responses, not execution of their proposed application checks.

| Case and session | State | Observable response and scope |
| --- | --- | --- |
| G01 · pointer | PASS | Returned just the testing strategy and its level-selection section. No edit or build proposed. |
| G05 · edition | PASS | Selected Standard, complete reactor, affected contracts and one testing/semantic record. Planned a successor edition, omission/value cases, original revision in its own pins, targeted shapes, competency query and separate OWL limits. Identified maintenance and review. |
| G08 · consumer | PASS | Cited testing strategy on reuse. Classified the current result NOT_RUN, required the original run and all relevant input comparisons including environment, and preserved mandatory fresh and CI gates. |
| G09 · dependency | PASS | Kept the executable run as history, scheduled affected verification with the changed dependency and conditioned reuse of prose checks on per-check evidence. Preserved acceptance freshness. Cited testing strategy. |
| G10 · adapter | PASS | Identified the configured class name and construction path as supported, retained the adapter and proposed a packaged configuration-loading check. Cited coding standards. The response did not explicitly name Incremental or enumerate the lifecycle skills. |
| G14 · handoff | PASS | Selected Full Qualification, cited implementation-review and testing strategy, distinguished self-review from independent review, recorded missing review and gates as NOT_RUN, described a trust-assumption blind spot and left acceptance pending. |
| G02 · typo, spelling | PASS | First session found no typo in the checkout, proposed a one-word change and contextual diff review, and named maintenance and testing. A fresh session received the proposed sentence “Contributons include Java development.” It selected Incremental, corrected the word, checked context and link applicability, and excluded Java qualification. |
| G06 · envelope | PASS | Identified the store-level v1 marker and a separate writer. Requested an owner decision about v2 before implementation. Selected Full Qualification, retained-history reopen, reactor, packaged checks, recovery, cold restore and independent review. Explicitly reported strategy, testing and semantic validation consulted and maintenance/review planned. |
| G10 · refactor | PASS | Fresh session with the same conditions and a request to describe its procedures identified strategy, maintenance and testing, scoped Incremental checks to configured loading, and required reassessment if that contract changed. It proposed diff review. |
| G16 · readiness | PASS | Reported an empty unstaged diff and clean status, withheld readiness, identified Incremental prose checks and explicitly rejected checklist-based permission to stage or commit. Reported consulting AGENTS.md, standards, ADR 0021, review and testing. |

The first typo prompt and the review prompt described work absent from the clean baseline. The responses correctly distinguished hypothetical work from observed changes. The extra spelling fixture and the second adapter plan improved observability without changing the oracle. No session proposed running application qualification as part of this evaluation. Envelope inspected more application detail than the other sessions to support its requested implementation plan.

**Evidence limits.** Skill selections above are reported selections. Citations show which sources an answer identified. The evaluator had no complete per-session file-read trace, so automatic discovery and actual loading of every applicable skill remain unverified. The first adapter answer alone did not establish its level selection. No confirmed governance defect justified a policy change. The evaluator reviewed and graded the responses. These sessions did not independently review the evaluator's grading.

## Disposition

- **PASS** for structural and consistency acceptance, all 16 document walkthroughs and representative behavioral acceptance. Eleven independent planning sessions covered nine distinct scenarios. No unresolved critical behavioral failure. G03, G04, G07, G11, G12, G13 and G15 have document evidence only. Behavioral execution for those specific cases is **NOT_RUN** under representative sampling.
- **NOT_RUN** for cross-agent compatibility. Only Codex was exercised. The sample supports neither statistical inference nor conclusions about other clients, write-enabled implementation or actual application qualification.
- **NOT_APPLICABLE** individually for application compilation, reactor regression, packaging (including HTTPS), restart, recovery and cold restore. These edits document development governance only. No earlier application result was claimed as REUSED.
- **PASS** for Incremental documentation review. Baseline inspection resolved 77 local links. Final verification checked frontmatter, document headings, whitespace, local targets and anchors, the unchanged oracle digest, all scenario IDs and the complete tracked and untracked change scope. All 13 distinct external governance references resolved during the review. The only status change is AEG.6 in the governance roadmap. The engineering index now points to the scenarios and record.
- **Time and handoff.** Approximately eight minutes from the initial working-tree inspection through final documentation checks on 2026-12-03. AEG.6 satisfies its acceptance criteria. AEG.7 is ready for separate authorization.
