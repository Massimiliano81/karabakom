# Essential integration management API

The packaged HTTPS application exposes private OpenAPI, MCP and A2A management under
`/api/v1/integrations/sources`. Existing bearer authentication, provider identity,
`integration:read` and `integration:write` grants apply. Source IDs, revisions and
publication-intent digests never confer authority. The application service checks
the current owner grant on each operation. Existing registry routes retain validation,
independent approval, publication and withdrawal authority.

## Installation profile

An administrator places `integration-sources.json` in the installation directory and
sets `registration.integration-profile-sha256` in `karabakom.yaml` to the SHA-256 of
its exact UTF-8 bytes. The file is read at startup; a missing pin disables these
routes, and a mismatch prevents startup. Each entry must match an existing
`registration.import-sources` owner assignment and the SHA-256 of its `Source` JSON
must match `registration.import-configurations`. The profile supplies only already
supported adapter formats and `AcquisitionGrant` settings. API clients cannot set
destinations or credential references.

```json
{"version":"1","sources":[{"id":"11111111-1111-1111-1111-111111111111",
  "configuration":"catalog-1","type":"openapi","mediaType":"application/json",
  "formatVersion":"3.2.0","destination":"https://catalog.example/openapi.json",
  "peers":["203.0.113.10"],"credentialEnvironment":"CATALOG_METADATA_TOKEN"}]}
```

Optional profile fields are `credentialMountRoot` and `credentialMountKey` in place
of `credentialEnvironment`, `trustStore` with `trustPasswordFile`, and
`requireVerifiedSignature`. The existing secure acquisition implementation validates
the destination and resolves the credential only inside the transport. The profile
contains no credential value. The administrator applies the source assignment and
configuration pin before starting the packaged application.

## Routes

| Route | Method | Grant | Result |
| --- | --- | --- | --- |
| `/sources` | GET | `integration:read` for each included source | Bounded owner-visible source list |
| `/sources/{source}` | GET | `integration:read` and owner assignment | Type, adapter, permitted configuration label, safe acquisition operation, peer count, credential presence, creation time and current head |
| `/sources/{source}/provision` | POST | `integration:write` and owner assignment | Idempotent source creation time |
| `/sources/{source}/acquire` | POST | `integration:write` and exact configured source | New private draft revision, attempt ID and diagnostics |
| `/sources/{source}/drafts/{revision}` | GET | `integration:read` and owner assignment | Bounded normalized metadata, contract and diagnostics |
| `/sources/{source}/receipts/{attempt}` | GET | `integration:read` and owner assignment | Sanitized acquisition evidence or normalization outcome |
| `/sources/{source}/mappings/proposals` | POST | `integration:read`, concept grant and exact revision | English-3 proposals, evidence and ambiguity |
| `/sources/{source}/mappings/assertions` | POST | `integration:write` and exact source/revision | Explicit owner mapping candidate |
| `/sources/{source}/intents` | POST | `integration:write`, registration submit, concept grant and exact selected revision | Content-addressed immutable intent digest |
| `/sources/{source}/intents/{digest}/submit` | POST | Same owner and registration submit grants | Existing registration submission receipt |
| `/sources/{source}/intents/{digest}` | GET | `integration:read`, registration receipt grant and exact owner/source | Linked registration status |

All paths in the table are relative to `/api/v1/integrations`. POST requests use
`application/json` and at most 8,192 bytes. GET requests have no body. Source lists
contain at most 64 configured sources; proposal requests contain one to six exact
selectors. The existing HTTP error envelope is `{"code":"STABLE_CODE"}` with
`X-Request-Id`. Normalization rejection adds bounded `diagnostics`.
Invalid selectors return `422 INVALID_SELECTOR`; malformed request collections
return `400 MALFORMED_REQUEST`; stale revisions and replay conflicts return 409.
Acquisition policy denials return 403, document and header limits return 413,
invalid upstream metadata returns 422, and operational failures such as TLS,
DNS, timeout, credentials and upstream availability return 503 with their
existing safe acquisition code. Responses do not include transport details.

For example, after provisioning an assigned source:

```http
POST /api/v1/integrations/sources/11111111-1111-1111-1111-111111111111/acquire
Authorization: Bearer <owner token>
Content-Type: application/json

{"expected":null,"attempt":"22222222-2222-2222-2222-222222222222"}
```

```json
{"attempt":"22222222-2222-2222-2222-222222222222",
 "revision":"<64-character revision digest>","diagnostics":[]}
```

The proposal request is `{"revision":"<digest>","selectors":[{"target":"CAPABILITY",
"path":["operations","lookupEntity"]}]}`. Submit an explicit version-one
`SemanticMappingManifest` JSON to `mappings/assertions`. Intent preparation accepts
`revision`, `base`, `composition`, `operation`, `selections`, `identities`, `contract`
and `declarations` in the existing `ImportPublication.prepare` contract. Its result is
`{"intent":"<digest>"}`. Submission and status return the existing registration
receipt representations.

## Internal boundaries and Studio

The REST API exposes neither structured contract supplementation nor original
acquisition bytes. The future authorized Studio backend uses the existing internal
supplementation and original-evidence application services, then these management
routes for source intake, mapping and submission. It uses registry routes for
independent governance, REST/MCP discovery for published results, and runtime routes
for native provider availability. Incomplete MCP and A2A contracts stay private until
the authorized internal service supplies and validates their exact revision-bound
schemas or binding correspondences. No mapping proposal grants publication authority.
