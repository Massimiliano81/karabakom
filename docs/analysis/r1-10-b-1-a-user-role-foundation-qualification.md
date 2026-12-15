# R1.10.B.1.A Persistent User and Role Foundation qualification

**Baseline:** `b9f5d51a04290bc40c9a19b85bf570b14e93f58b` on clean `main`.

**Scope:** Persistent human identity, pending first login, fixed role catalog,
one-time exact legacy human grant migration and current authorization lookup.
This record does not qualify the complete R1.10.B.1 increment.

## Account and authorization model

The private `urn:karabakom:storage:human-users` TDB2 graph stores one account
per SHA-256 key of length-delimited verified issuer and subject. Its JSON record
contains stable UUID, optional descriptive attributes, registration and last
successful interactive login timestamps, disabled state, roles, exact
jurisdictions, legacy direct permissions, change actor/time and an optimistic
version. No passwords, tokens or IdP credentials are stored. The graph is
outside publicly discoverable semantic editions. First registration and
subsequent login run in one store-owned transaction; writes use the same TDB2
writer admission and lifecycle as semantic persistence. Every login mutation
advances the version. Complete assignment replacement requires the observed
version, preventing a stale administrator update from overwriting login or
authorization changes. `PENDING` has no roles or compatibility grant;
`ACTIVE` has a role or migrated direct grant; `DISABLED` retains history while
protected operations deny access.

`GET /api/v1/auth/session` verifies the existing signed access-token profile,
configured public client, interactive grant, `openid` and configured scopes
before registration. It returns only the account identity, state, role IDs,
effective operation hints and `registryRead`. New accounts are pending without
protected semantic access. Existing migrated YAML subjects retain their exact
permissions and jurisdictions as direct compatibility assignments; those
permissions cannot be newly minted by account replacement.

The normal Server snapshots `human-operators`, `human-consumers` and
`human-reviewers` into TDB2 in one startup transaction before opening REST.
This copies exact effective permissions, resources, review revisions and
consumer usage attributes; disabled legacy grants confer no permission or
jurisdiction. A marker prevents repeat migration, including
after a persistent revocation. YAML remains authoritative for issuer trust,
public clients, signed-scope requirements and machine policies. Persistent
accounts alone govern human operations in the normal Server and
`RegistrationService.open`. Both bind the same store owner through
`HumanAuthorizationBinding` using the verifier's captured startup policy. The production
`ResourceServer.open` factory denies human grants until the persistent lookup
is installed; machine operations remain available. No second TDB2 owner or
authorization engine is created. See [ADR 0033](../adr/0033-persistent-human-authorization-foundation.md).

## Fixed roles and existing operation permissions

| Stable role ID | Existing backend operation permissions |
| --- | --- |
| `ALL` | All Registry, discovery and mapping review operations listed below; reserved for Local Administrator and prohibited on ordinary accounts. Its administrative and semantic principal integration is deferred to B. |
| `REGISTRY_OPERATOR` | `registry:read`, `registry:validate`, `registry:reject`, `registry:withdraw`, `registry:authority:read` |
| `SEMANTIC_STEWARD` | `registry:read`, `registry:validate`, `registry:approve`, `registry:publish`, `registry:reject`, `registry:withdraw`, `registry:declaration`, `registry:authority:read`, `registry:authority:issue`, `registry:authority:publish`, `registry:authority:invalidate` |
| `SEMANTIC_REVIEWER` | `mapping:review:read`, `mapping:review:approve`, `mapping:review:reject`, `mapping:review:revoke` |
| `SEMANTIC_CONSUMER` | `discovery:read`, `concepts:read`, `describe:read` |
| `AUDITOR` | None yet; no supported audit-read backend operation exists. |

Role unions intersect with signed token scopes and the account's exact
resource or revision jurisdiction at every protected operation. Roles do not
create OAuth scopes or default jurisdictions. Retained reviewer and authority
rechecks read current persistent assignments. Machine provider, assessor,
consumer and publisher paths remain governed by their existing YAML policy.
Admin UI permissions, Policies, Audit Trail read, Semantic Editor and other
future Studio screens have no separate backend permission in this matrix.

## Verification

| Check | State | Evidence and limits |
| --- | --- | --- |
| TDB2 account, concurrency and recovery | PASS | Focused `StoreTest` exercises first and concurrent registration, one UUID, repeat login, durable roles and disabled state across reopen, stale update conflict, and no new direct compatibility grant. |
| Exact legacy migration | PASS | Focused `StoreTest` copies a valid operator grant with over 256 resources, a consumer grant with usage attributes, and an exact reviewer revision; reopen preserves each. Revocation then survives repeat migration and another reopen. |
| Current authorization | PASS | `ResourceServerTest` exercises signed scope, role union, resource isolation, immediate removal and disabled denial. `HumanAuthorizationIntegrationTest` repeats these with a real TDB2 owner and production verifier on the same existing signed principal, including retained authority/reviewer rechecks and self-review denial. Existing `RegistryTest` scenarios use a lower-level exact YAML-grant fixture projection; the real-store test supplies production-source evidence. |
| HTTPS interactive boundary | PASS | `RegistrationTest#directTlsValidatesServerIdentityAndProtectsAllOperations` exercises pending first and repeated login, invalid issuer/audience, unconfigured client, missing `openid`, machine token, invalid token and pending protected-data denial. |
| Setup, Security, Persistence, Registry and Server regression | PASS | Final `mvn -o -B -q -pl libraries/karabakom-server -am test` exited 0 on Java 27. Surefire reports show Setup 28/0/0, Persistence 85/0/0, Security 38/0/0 (one optional Keycloak test skipped), Registry 94/0/0 and Server 76/0/0 for tests/failures/errors. The reactor also ran required dependency-module tests. First full attempt failed in a new fixed-clock factory test fixture; its real-time token correction passed. Second full attempt exposed four Registry fixtures using a production verifier without a human lookup; a shared production binder and exact-grant test projection corrected them. Focused Registry rerun passed 21/0/0 before this final reactor. Production remains fail-closed without the lookup. |
| Independent critical review | PASS within this checkpoint | Independent reviewer reported migration bounds, missing protected-operation `openid`, stale-version overwrite, unbound library fallback, record identity binding, policy double-read risk and integration coverage. Each was corrected and focused tests passed. Reinspection of the shared production binder and final code found no remaining material implementation defect; the final affected reactor passed. |
| Ontology artifacts, matching and reasoning | NOT_APPLICABLE | No ontology terms, SHACL, mappings, semantic editions or matching contracts changed. Semantic authorization at dispatch is covered by the focused security and Server tests. |

## Outstanding checkpoint B work

The reserved Local Administrator `ALL` semantic principal, attributable
administrator actions, protected Users & Roles REST management and its audit
events, and the graphical workspace remain outside this checkpoint. The
current Flutter shell has no dedicated pending-account screen; the backend
provides the restricted account-state contract for that future UI.
