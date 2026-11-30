# ADR 0006 — Scoped pairwise semantic matching

## Status

Accepted for trusted in-process semantic discovery.

## Context

Callers need to compare an offered banking concept or property with a required one. Enumerating every superclass per pair is unnecessary. RDF identity, direct schema statements, asserted paths and positive OWL Micro consequences supply different evidence. The open world and incomplete profile leave reverse subsumption and disjointness unresolved in many cases.

## Decision

Expose a pairwise matcher in the explorer package. Reuse the scoped SPARQL engine, bounded hierarchy traversal, Step 8 snapshot validation and caller-owned prepared reasoning session. Keep request policy immutable. Allow asserted-only, on-demand and always-reasoning execution. Default operational guidance is on-demand with direct asserted checks before ground reasoning. Explicitly select a positive traversal depth when a concrete path matters.

Keep oriented witnesses, both requested directional assessments, provider observations, work counters and execution limitations. Equivalence follows from identity, positive equivalence evidence or mutual positive subsumption. Resource availability is a separate scoped observation. There is no incompatibility conclusion or numerical score.

## Consequences

The design adds no production dependency or persisted inference graph. Prepared sessions amortize setup across matches. Per-session serialization, bounded asserted reads and synchronous provider calls constrain throughput and deadline precision. Ground-only inference can provide a conclusion without a proof path. Later SHACL integration must carry validation outcomes separately and explicitly choose an authorized graph selection.
