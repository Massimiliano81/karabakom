# R1.10.B.1.C Final authorization backend qualification

**Baseline:** clean `main` at `da027030715e98e0fbea701e9a2adeaa23912bc4`.
**Disposition:** PASS for the approved backend scope, with the evidence-composition
and scale limits below. This is Level 3 milestone qualification, not Level 4
release qualification or approval of the Flutter workspace.

## Impact and evidence selection

The A checkpoint changed persistent human accounts, first login, migration and
live human authorization. B.1 changed administrative REST, role jurisdiction
pairing and audit. B.2 changed Local Administrator dispatch through Registry,
mapping review and Discovery. The built-in OpenAPI, MCP and A2A adapters,
normalization, ontology resources, SHACL, semantic matching and reasoning did
not change from the AR.7.2/AR.8 inputs: their production source, fixtures,
semantic edition and offline catalog are unchanged in the intervening diff.
Security, Persistence, Registry and Server authorization source, installation
session dispatch, and their built artifacts did change; prior packaged security
decisions are not reused for these paths. Shared Registry authorization did change,
so the representative four-origin Registry case was rerun. AR.7.2's packaged
four-origin lifecycle and AR.8's unchanged-input reuse remain evidence for
protocol-specific intake and semantic normalization, with their original limits;
they do not independently qualify the new human administration paths.

The accepted [A](r1-10-b-1-a-user-role-foundation-qualification.md),
[B.1](r1-10-b-1-b-1-users-roles-api-qualification.md) and
[B.2](r1-10-b-1-b-2-local-administrator-all-qualification.md) records supply
the original commands, fixtures and results. A and B.1 authorization results
are affected by later checkpoints and are used here only with B.2's final
production HTTPS and focused security/Registry evidence. Unchanged ontology,
protocol adapter and machine policy results are reused from
[AR.7.2](ar-7-2-full-qualification.md) and
[AR.8](ar-8-integrated-architecture-qualification.md); changed human and
administrator dispatch is covered by the final B.2 run and the fresh focused
checks below. No fresh complete four-origin packaged campaign is claimed.

## Consolidated acceptance matrix

| Approved backend claim | State | Evidence and boundary |
| --- | --- | --- |
| Verified interactive OIDC first login creates one durable issuer-qualified pending account | REUSED | A HTTPS `RegistrationTest`, `StoreTest` concurrency and reopen. Signature, issuer, audience, public client, interactive grant and `openid` are checked before registration. |
| Pending and disabled accounts cannot reach protected application data | REUSED | A HTTPS negative cases and B.2 ordinary human checks; fresh `HumanAuthorizationIntegrationTest` repeats pending/disabled dispatch denial. |
| Administrator REST lists, searches, filters and details users, reports fixed roles, and replaces multiple roles and exact managed jurisdictions | PASS | Fresh `AdministrativeHttpTest#usersAndRolesRoutesEnforceSessionVersionsAndSeparatedAssignments` passed; B.1 also covers pagination, status and reserved identity. |
| Existing valid ordinary token sees new authority and immediately loses revoked or disabled authority | PASS | Fresh `AdministrativeHttpTest#interactiveAccountRestAssignmentAndRevocationStayEffectiveAfterRestart` connects the application session handler, admin REST PATCH, one previously issued ordinary token, allowed Registry READ authorization and immediate denial after revocation. Fresh `HumanAuthorizationIntegrationTest` additionally covers disabling, Discovery and review eligibility. |
| Optimistic version, migrated compatibility permission separation and no YAML resurrection | REUSED | B.1 REST conflict and explicit revocation; A exact migration marker, revocation and reopen in `StoreTest`. Fresh administrative test repeats 409 and direct permission revocation. |
| Resulting account state and attributable administrative audit survive reopen | PASS | Fresh lifecycle test reopens TDB2, rechecks revoked access and private audit events with actor, account, correlation and before/after state. The fresh existing administrative test checks audit version and timestamp. B.2 HTTPS restart checks retained semantic history and invalidates the old admin session. |
| Ordinary scope, current role assignment and exact resource/revision jurisdiction intersect at dispatch | REUSED | A and B.1 security tests, B.2 final security and Registry suite; fresh integration case checks allowed resource, other-resource denial and revoked role. No role grants an OAuth scope. |
| Local Administrator ALL is reserved, session-bound, bootstrap-restricted and separate from OIDC/machine identities | REUSED | B.1 REST rejects `ALL` assignment and reserved-user PATCH. B.2 HTTPS operation matrix, session expiry/restart, machine separation and bootstrap 404/zero-permission checks. `ALL` covers current supported human Registry, review and Discovery operations, not future operations. |
| Independent confirmation, publication/revision/semantic validation, exact mapping policy, private graphs | REUSED | B.2 Native HTTPS negative cases for substituted plans, pending approvals, self-approval, stale snapshots, unauthorized publication, missing/competing binding, usage and private graph isolation. A missing or ambiguous authoritative binding fails closed. |
| OpenAPI, MCP and A2A origins through shared authorization/Registry dispatch | PASS | Fresh `RegistryTest#populatedFourOriginAdministrativeListing` registers Native and OpenAPI/MCP/A2A sources through `RegistrationService` and checks authorized shared Registry listing. B.2 tests protected Registry decisions and negative cases. Protocol-specific packaged intake and Discovery are reused only within AR.7.2/AR.8 scope. |
| Ontology, SHACL, matching and reasoning algorithms | NOT_APPLICABLE | No artifact or algorithm changed. B.2 exercised the existing Native closure, exact mapping provenance and usage at the application boundary; this is not a new ontology-profile or reasoning campaign. |
| Large reviewer inventories and public release artifacts | NOT_APPLICABLE | Outside this backend milestone. |

The new lifecycle test connects the application session HTTP handler, REST
administrator PATCH and live authorization through one store, then reopens it.
It uses an in-process HTTPS exchange fixture. The existing packaged B.2 run
supplies the separate real TLS/process boundary. The A migration test supplies
the nonempty legacy YAML revocation and no-restoration case; the new lifecycle
fixture's migration input is empty.

## Fresh checks and review

With Temurin 27.0.1.0.2, the focused offline reactor command was:

```powershell
mvn -o -B -q -pl libraries/karabakom-server -am '-Dtest=RegistryTest#populatedFourOriginAdministrativeListing,AdministrativeHttpTest#usersAndRolesRoutesEnforceSessionVersionsAndSeparatedAssignments+interactiveAccountRestAssignmentAndRevocationStayEffectiveAfterRestart,HumanAuthorizationIntegrationTest#existingVerifiedSessionUsesCurrentPersistentAssignment' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

**PASS:** Maven exit 0 for the final selection; the selected Server Surefire
classes report four tests in total, zero failures and zero errors. An earlier invocation with the ambient Java 21
failed before tests because the existing classes require Java 27; the explicit
Java 27 rerun resolved that setup failure. The first new lifecycle test attempt
failed at setup because Local Administrator initialization correctly rejects a
configuration with security already enabled; the fixture now initializes from
unused bootstrap, then activates security. `git diff --check` passes. Independent
critical review found no material backend defect. It identified the lifecycle
chain gap and obsolete documentation; the targeted test and documentation close
those findings. Production source and semantic artifacts did not change at C.

## Frontend integration contract

The [administrative REST contract](../administrative-users-roles-api.md)
supplies paginated listing, search and state filter, detail, fixed role catalog,
multiple roles, exact managed jurisdictions, enable/disable, explicit legacy
revocation, version conflict and read-only reserved `ALL`. The ordinary
`GET /api/v1/auth/session` supplies pending state, effective permissions and
`registryRead`; Local Administrator `GET /api/v1/admin/status` supplies bootstrap
and navigation permissions. The UI must use the existing Local Administrator
session, browser Origin and same-session CSRF for writes, preserve managed and
legacy categories, reload on 409, and treat effective hints as advisory to
signed-scope and exact-jurisdiction dispatch. No new endpoint is required.

The forthcoming graphical Users & Roles workspace, large reviewer inventory
performance and final public release artifacts remain unqualified. The
historical AR.6 MCP and shutdown limits and AR.7.2/AR.8 limits retain their
original dispositions.
