# ADR 0033: Persistent human authorization foundation

**Status:** Implemented for R1.10.B.1.A; final acceptance subject to its qualification record.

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

The Local Administrator's reserved `ALL` authority is an approved separate
decision. Its trusted principal and governance integration are deferred to
R1.10.B.1.B.2. The R1.10.B.1.B.1 REST surface displays the reserved role but
does not activate semantic authority.

## Consequences

This is a one-way migration. Operators must treat YAML human sections as legacy
input after the first normal startup; an attempted later YAML human grant change
has no authorization effect. Revocation of the persistent assignment survives
restart and cannot fall back to YAML. Administrative assignment management and
its audit events are R1.10.B.1.B.1 work.
