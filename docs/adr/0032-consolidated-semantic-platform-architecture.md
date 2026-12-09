# ADR 0032. Consolidated semantic platform architecture

## Status

Accepted by the maintainer for architectural direction. AR.2 is accepted with maintainer exceptions, and AR.3 Integration Boundary is authorized. Each later phase requires separate authorization.

## Context

The [AR.1 assessment](../analysis/ar-1-target-architecture-assessment.md) ended NOT PASS. Its AR.1.1 design closure subsequently received technical PASS at design level. The independently reviewed commit is `e069c623527a6e2a8d16fcb1cc709eff2210e20b`; the retained implementation baseline is `e32332490c10786e3c007845960af010067aa58e`. The historical AR.1 disposition and AR.1.1 evidence remain intact.

## Decision

The maintainer accepts AR-D01 through AR-D08 in section 16.8 of the assessment, the consolidated modular monolith, the normalized technical contract completeness principles, substantive confirmation validity, and governed semantic uniqueness. Approximately nine Java libraries are the target; the boundaries and acyclic dependency direction matter more than the count. The AR.2–AR.9 sequence is accepted as a sequence, with separate authorization required for each phase.

For AR.2, one deterministic English-3 matcher belongs in Engine. Integration owns protocol-specific technical selectors and evidence extraction. Engine receives detached neutral targets and an authorized, edition-pinned vocabulary projection, and returns complete per-target decisions and evidence. Registry retains catalog admission, canonical identity, authorization, and governance decisions. Persistence retains transactional vocabulary reads and physical storage ownership. Existing IOF/OMG lexical and edition accommodations remain unchanged during extraction. The previous roadmap remains suspended; Step 24 remains unauthorized. The maintainer's definitive AR.2 acceptance and historical physical index exceptions are recorded in the [AR.2 qualification report](../analysis/ar-2-semantic-engine-decoupling-qualification.md).

AR.3 is authorized to move application acquisition authority and storage orchestration to Registry, establish one immutable four-origin normalized technical contract in Integration, and remove Integration's Persistence dependency. Integration may depend on Engine and Security; Registry may depend on Integration and its existing approved application dependencies. This authorization does not include AR.4 or the AR.7 lifecycle.

## Consequences

AR.2 required exact decision parity, resource bounds, snapshot consistency, catalog admission, dependency-direction checks, and qualification under the [testing strategy](../engineering/testing-strategy.md). A matcher score or unmatched result does not establish semantic equivalence or novelty. AR.3 must remove Integration-to-Persistence while adding Registry-to-Integration, without an Integration-to-Registry edge. Later phases own the remaining consolidation, confirmation, uniqueness, persistence, and server changes.
