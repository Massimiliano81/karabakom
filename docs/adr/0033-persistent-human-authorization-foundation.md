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
assigned in a version-checked TDB2 account update; the role union adds only
its listed operations, and exact persisted jurisdictions and signed token
scopes still restrict dispatch. `ALL` is not assignable to an ordinary user.

The Local Administrator's reserved `ALL` authority is an approved separate
decision whose trusted principal, governance integration and REST management
surface are deferred to R1.10.B.1.B. This checkpoint does not activate that
semantic authority.

## Consequences

This is a one-way migration. Operators must treat YAML human sections as legacy
input after the first normal startup; an attempted later YAML human grant change
has no authorization effect. Revocation of the persistent assignment survives
restart and cannot fall back to YAML. The administrative REST API for managing
assignments and the audit events for those changes are R1.10.B.1.B work.
