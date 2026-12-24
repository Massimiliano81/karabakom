# Users and Roles administrative REST contract

R1.10.B.1.B.1 exposes these routes only through the existing HTTPS Local
Administrator session boundary. An ordinary OIDC access token or machine token
is not an administrative session. Desktop clients send the administrator session
as `Authorization: Bearer`; browser clients use the secure session cookie, the
configured origin and `X-CSRF-Token` on PATCH. Responses use `Cache-Control:
no-store`. Authentication failure is 401; malformed requests are 400.

| Route | Request | Successful response |
| --- | --- | --- |
| `GET /api/v1/admin/users` | Optional `offset` (0–10000), `limit` (1–100, default 20), `search` (up to 160 characters), `state` (`ACTIVE`, `PENDING`, `DISABLED`, `LOCAL_ADMINISTRATOR`) | 200 JSON `{users,offset,limit,total}`. Ordering is registration time then UUID, with the reserved administrator first when matched. |
| `GET /api/v1/admin/users/{id}` | Lowercase canonical UUID | 200 JSON account detail; unknown account is 404. |
| `PATCH /api/v1/admin/users/{id}` | JSON with required numeric `version` and at least one of `roles`, `disabled`, `discoveryResources`, `reviewRevisions`, `mappingReviewRevisions`, `revokeDirectPermissions` | 200 JSON committed account detail; stale version is 409. |
| `GET /api/v1/admin/roles` | No query | 200 JSON `{roles:[{id,assignable,description,permissions}]}`. |

`roles` is the complete replacement set of zero to five fixed assignable role
IDs. `disabled` is a boolean. Registry permissions granted by a role apply to all
current and future Registry resources, including existing role assignments.
PATCH rejects `registryResources` (400) to prevent older clients from saving a
role under the false assumption that it will be restricted. Historical selections
remain stored for compatibility. Direct grants remain scoped per operation.
Discovery resource and mapping revision arrays contain
unique exact URNs and replace their corresponding **managed role** jurisdiction
sets. `reviewRevisions` is a complete map of revision URNs to existing reviewer
jurisdiction objects. `revokeDirectPermissions` removes only named migrated
compatibility permissions; it cannot add them. Omitted fields retain their
current values. A successful PATCH increments `version` once. The request size
limit is 70,000 bytes. A PATCH to the reserved Local Administrator UUID returns
403. `ALL` is unassignable.

A managed consumer jurisdiction cannot be combined with a migrated grant for
the same consumer operation when their availability or attribution fields differ.
That update returns 400 until the compatibility permission is revoked. This
keeps consumer attributes paired with the resources they authorize.

Account details report `roles`, `directCompatibilityPermissions`,
`assignedPermissions`, historical read-only `registryResources`, `discoveryResources`,
`reviewRevisions` and `mappingReviewRevisions`, plus the corresponding
`legacyRegistryResources`, `legacyDiscoveryResources` and
`legacyReviewRevisions`. Identity, state, version and change attribution are
included. `assignedPermissions` describes local assignment only;
`signedTokenScopes` is `NOT_EVALUATED_NO_TOKEN`. Actual dispatch still requires
a live signed ordinary token with the operation scope and mandatory governance.
The reserved administrator view is read only. B.2 binds the Local
Administrator's Registry and Discovery authority to the existing session.

`GET /api/v1/admin/status` reports the authenticated administrator's reserved
`ALL` role, current bootstrap flag, initialized application permissions and
backend navigation permissions. Bootstrap reports no semantic application
permissions. This status is a backend availability hint, not a Flutter screen.

For the forthcoming workspace, use the existing Local Administrator session.
Browser writes require exact Origin and same-session CSRF; desktop requests use
the session bearer. Treat 401 as expired administration, 403 as denied authority,
and 409 as a stale account requiring a fresh detail read. Use the detail `version`
for PATCH and send complete replacement arrays only for fields changed. Show
managed and legacy jurisdictions separately and offer only explicit revocation
for compatibility permissions. `ALL` is read only. Ordinary navigation uses
`GET /api/v1/auth/session` effective permissions and `registryRead`; the admin
status navigation hint applies only to the Local Administrator. These hints do
not replace signed-scope and exact-jurisdiction checks at protected dispatch.

The account and its full previous/new administrative audit event commit in one
private TDB2 transaction. Rejections and conflicts use the security audit
logger. Neither graph participates in public semantic discovery.
