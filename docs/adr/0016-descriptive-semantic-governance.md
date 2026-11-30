# ADR 0016. Descriptive semantic governance

Status: Implemented for Step 13.8.

## Context

A historical closing principal review already identifies a reviewer, policy, evidence and an exact Mapping revision. An ownership record, access requirement or successful validation may concern a different subject or time. Replacing older records with current policy or interpreting a join as permission would lose that distinction.

## Decision

Give maintained policies Core resource histories and use ordinary Core editions. Qualify stable subjects and exact revisions with distinct properties on identified declarations. Use local actor and role IRIs and retain distinct assertions, withdrawals and effective intervals. Preserve original Mapping review and evidence links through explicit composition. Record evidence provenance for an exact representation and validation outcomes for explicit captures. Keep detached execution status, outcome and truncation distinct.

## Consequences

Standalone Governance imports Core only. A structurally valid pin can still refer to a different business participant, which consumers must check by joining the relevant asserted graphs. Conflicting assignments and expired assertions remain inspectable. Future Registry storage must preserve identities and old snapshots. Authority verification, policy evaluation, evidence authentication and scope-sensitive discovery require separate decisions. No inference rule, clock-dependent validator, approval workflow or external alignment follows from these records.
