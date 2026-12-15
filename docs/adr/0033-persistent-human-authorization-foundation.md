# ADR 0033: Persistent human authorization foundation

**Status:** Implemented for R1.10.B.1; backend qualification is consolidated in the [R1.10.B.1.C record](../analysis/r1-10-b-1-c-final-authorization-backend-qualification.md).

## Context

The installation YAML currently carries exact human operator, consumer and
reviewer grants. New users need a roleless pending state and role changes must
take effect without restart. Mapping a narrow YAML grant to a broad predefined
role would expand authority; reading YAML as a fallback after revocation would
restore removed authority.

## Decision

The normal Server and `RegistrationService.open` snapshot all configured human YAML grants into a private
TDB2 graph before opening listeners. One transaction copies each issuer-qualified
subject's exact permissions, resources, review revisions and consumer attributes
and write a migration marker. Both entry points use the verifier's captured
startup policy for this transaction. Once committed, persistent human records alone
authorize humans in either entry point. Subsequent YAML edits do not recreate or
change human grants. The YAML remains authoritative for issuer trust, public
clients, required scopes and machine policies. Machine authorization is unchanged.

An existing human's migrated permission set is retained as a direct
compatibility assignment. It is not converted into a broader role. New verified
interactive humans receive a roleless pending account. Fixed roles may be
assigned in a version-checked TDB2 account update; each role adds only its
listed operations, and its separately managed jurisdictions and signed token
scopes still restrict dispatch. `ALL` is not assignable to an ordinary user.

R1.10.B.1.B.1 separates role jurisdictions from migrated compatibility jurisdictions
inside the same durable account. Each authorization check pairs an operation with
resources or revisions from a category that grants that operation. Managing a
role or its jurisdiction cannot widen a migrated grant. A versioned account
replacement and its previous/new audit evidence commit together in the private
store. See the [administrative REST contract](../administrative-users-roles-api.md).

R1.10.B.1.B.2 binds the Local Administrator's reserved `ALL` authority to a
distinct installation principal and a live administrative session. The Registry
retains the actor identity and rechecks independence and governance at the writer.
Mapping review requires one authoritative exact jurisdiction from current
configured and persistent assignments. Pending and published decisions retain
their original binding and attribution. Eligibility is evaluated against current
policy after restart. Discovery uses exact installation resource roots and
published compiler references with the existing visibility and business usage
checks. The [B.2 qualification record](../analysis/r1-10-b-1-b-2-local-administrator-all-qualification.md)
records the HTTPS operations, restart evidence and limits.

## Consequences

This is a one-way migration. Operators must treat YAML human sections as legacy
input after the first normal startup; an attempted later YAML human grant change
has no authorization effect. Revocation of the persistent assignment survives
restart and cannot fall back to YAML. Administrative assignment management and
its audit events are implemented under R1.10.B.1.B.1. The reserved Local
Administrator integration is implemented under R1.10.B.1.B.2. The graphical
Users & Roles workspace is a separate increment.
