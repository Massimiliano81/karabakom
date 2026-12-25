# R2 consolidation and preparation for R3

25 December 2026 · Accepted with limitations at `98eee2df461a3e1789371a55d735728cfa7ef9cd` · Public release blocked

Development baseline [d06e1252](https://github.com/Massimiliano81/karabakom/commit/d06e12528b077c93c6ef4c2707cc8475d9a4c7da).
The maintainer accepted operational recovery with its limits. GitHub comparisons
place the previous 13 R2 revisions below this tip, at distances 1 through 13
with no divergence. This preserves the cumulative work without a merge.
Acceptance of the increments leaves the unfinished checks below mandatory.

## What carries forward

The linked reports own the historical results. Each row points to the fresh
candidate checks in the [acceptance matrix](../../ROADMAP.md#r3-acceptance-matrix).

| Accepted R2 work | Outstanding evidence | R3 |
| --- | --- | --- |
| [Images](r2-1-compose-distribution.md), [readiness](r2-3-server-readiness.md), [first start](r2-4-first-start.md) | Build both images, install using Compose, verify TLS, identity, health, persistent volumes and restart from clean hosts. Check the offline distribution too. | R3.01 |
| [Logging](r2-2-application-logging.md), [backup](r2-5-cold-recovery.md), [recovery](r2-operational-recovery.md) | Verify isolation and redaction on real volumes, physical failure, restore and reconciliation of decisions, revocations and identities. Full tmpfs and process termination cover different failures. | R3.07, R3.12 |
| [Python Consumer](r2-sdk-1-python-consumer.md), [Java Consumer](r2-sdk-2-java-consumer.md), [Python Provider](r2-sdk-3-python-provider.md), [TypeScript Consumer](r2-sdk-4-typescript-consumer.md) | Build and install versioned packages outside the checkout. Include the existing Java Provider in onboarding. Verify mixed receipts, authorization, retries and availability. | R3.02, R3.08, R3.09 |
| [Examples](r2-integration-examples.md) | Exercise the four origins and complete lifecycle against the release packages. Run an independent demonstration from a separate repository. | R3.02–R3.09, R3.13 |
| [Optional assistance](r2-ai-optional-enrichment.md) | Default off. Test opt-in with isolated doubles, revoke permission and exercise failure and recovery. Keep production locked. Luna remains deferred and requires separate live authorization. | R3.14 |
| [Security and attribution](r2-security-licenses.md), [corresponding sources](r2-distribution-sources.md) | Verify private reporting, independent rights decisions, notices, actual image dependencies and recipient access to matching sources. Include Studio and all 15 modules even when inactive. | R3.01, R3.13 |

## Before freezing a candidate

1. **Start with the two Docker builds.** Follow the [build guide](../platform-deployment.md#build-and-start-server-and-studio). Use different tags and isolated fresh volumes. Record the image digests, architecture, tool versions and Compose configuration without credentials. Compare the 15 ontology artifacts by name and digest across both images and the offline bundle. Verify Native by default, administrator bootstrap, readiness, persistence after container recreation and Studio availability only in the Studio build. The build skips Maven tests.
2. **Close the operational and distribution findings.** Use a disposable device and separate backup media for the [storage procedure](../platform-deployment.md#respond-to-a-storage-incident). Preserve the evidence for R3.12. Resolve the [open rights decisions](r2-distribution-sources.md#open-decisions), including OMG/ISO data and detached evidence. Record reviewer, exact inputs and disposition. Keep restricted inputs private.
3. **Revisit earlier failures.** [D34.11](d34-12-acceptance.md#checks-retained-before-release) and [R1.11](r1-11-integrated-studio.md) retain their NOT PASS verdicts. Prepare private networking, Keycloak, Java regression, populated registry upgrade and safe refusal checks. Reconcile visual differences and exercise real user roles. Retain the [manual Approvals filter](../../ROADMAP.md#open-issue--manual-approvals-filter) for R3.11 with the existing 2,000 ms budget.
4. **Finish Studio last.** Complete [UX-15, UX-16 and the D2/G1 walkthrough](../../ROADMAP.md#final-studio-readability-review-before-release) in English and Italian on Web and Windows before freeze. Repeat on the frozen builds in R3.10. Preserve the separate approval boundary for the proposed larger Provider exercise.

## Candidate evidence

Start R3.01 only after the remaining prerequisites are resolved. Identify the
candidate by a digest of a manifest listing its source revision, exact versions
and file or image digests. Include both images, offline bundle, ontology editions,
Studio builds, Compose, SDKs, documentation, notices and corresponding sources.

Use a copy of the [register](r3-qualification.csv) per candidate. Split rows
by variant where results differ. Add expected IDs or counts from the fixture
before running. Record actual observations, roles, resource limits, command or
walkthrough, sanitized evidence and reviewer. Use NOT_RUN for missing evidence,
FAIL for a mismatch and PASS only for a demonstrated result. Record skips and
the extended publication timeout separately. Keep every unresolved case visible.

Complete R3.14 before submitting the final R3.13 release decision. A changed
artifact requires a new candidate identity, impact review and repetition of
affected and mandatory fresh checks. Independent review and explicit maintainer
approval are outstanding. No package publication, live inference or merge.

## Verification scope

Documentation only. Level 1 checks cover ancestry, local links, evidence
coverage and exact correspondence with the 14 roadmap rows. Runtime inputs are
unchanged. No historical run counts as Level 4 evidence for this candidate.
