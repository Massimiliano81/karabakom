# R1.10.B.1.B.1 Users and Roles API qualification

**Checkout baseline:** `4e4f61715120dd7ba31e549e1cd2cac3993bf274` with the preserved unstaged REST and audit draft.

**Scope:** Persistent human assignment categories, protected Users and Roles
administrative routes, optimistic replacement, and private transactional audit.
Local Administrator semantic ALL dispatch and Studio screens remain outside
this checkpoint.

## Impact and verification

This is Level 3 milestone qualification for changed Security, Persistence,
Registry and Server boundaries. The native ontology, semantic matching,
reasoning, SHACL resources and graph composition are unchanged. Their prior
qualification is not claimed as a fresh run here. The semantic claim affected
here is jurisdiction at protected application dispatch; the Resource Server
and Registry tests exercise that boundary with both allowed and denied cases.

| Check | State | Evidence |
| --- | --- | --- |
| Administrative HTTPS route, session, role, version, audit and reopen tests | PASS | `AdministrativeHttpTest`: 7 tests, 0 failures/errors. The new route test exercises the actual handler, browser and desktop sessions, reserved identity, migrated permission revocation, filtering, CAS and persisted audit inspection after reopen. |
| Persistent account migration, revocation, CAS and reopen | PASS | `StoreTest`: 62 tests, 0 failures/errors. |
| Operation and jurisdiction pairing, immediate revocation | PASS | `ResourceServerTest`: 37 tests; `HumanAuthorizationIntegrationTest`: 1 test; 0 failures/errors. The former denies a new operation on a migrated resource when that resource was not assigned to its managed role. |
| Registry protected operations | PASS | `RegistryTest`: 21 tests, 0 failures/errors. |
| Diff whitespace and full task review | PASS | `git diff --check` found no whitespace errors; complete production, tests and new documentation were inspected. |
| Independent critical review | PASS with corrections | A separate reviewer identified mixed-category authority, unaudited update overload, malformed PATCH handling and audit inventory reopen failure. All four were corrected. The reviewer rechecked assignment decisions and identified conflicting consumer attributes; updates with that combination now reject explicitly. |

## Limits

The API reports local assignments without claiming another user's usable
signed token scopes. Consumer grants with conflicting legacy and managed
attribution or availability cannot be combined in this increment. Such a PATCH
is rejected until the compatibility permission is revoked. `ALL` is represented
as a reserved read-only role only; it is not wired to semantic operations.

Focused command: `mvn -o -B -q -pl libraries/karabakom-server -am '-Dtest=StoreTest,ResourceServerTest,HumanAuthorizationIntegrationTest,AdministrativeHttpTest,RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` on Temurin 27. The final Security and administrative route tests were rerun after the last localized assertion and response change. Maven exited 0 on each final selection. Earlier failed attempts exposed test fixture migration, a TDB2 test inspection handle, and an audit graph inventory omission; corrections are covered by the final runs. Packaged external HTTPS transport was not rerun because the existing administrative session handler and TLS listener configuration were reused without changes. Ontology, SHACL, matching and reasoning suites were not rerun: their resources, engine and fixtures are unchanged, while changed semantic authorization dispatch is covered by the listed Security and Registry checks.
