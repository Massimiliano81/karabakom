# AI Providers administrative REST contract

D34.1.F extends the HTTPS Local Administrator boundary at
`/api/v1/admin/ai-providers`. Use a live post-bootstrap administrator session.
The installation must configure `administration.web-origin`. Send its exact
authority as Host. Desktop uses only the existing administrator bearer session
without Origin. Browser uses the secure session cookie, same-origin requests
and the login response's `X-CSRF-Token` on every mutation and diagnostic.
Keep sessions and challenges in memory. All responses are no-store.
SSO, Reviewer, Steward, Provider and Consumer credentials grant no access.

## Studio administration

After bootstrap, sign in as Local Administrator and open Administration →
Artificial Intelligence → Providers. Select a saved configuration or start a new draft. Saving
does not activate it. To change an active binding, duplicate it under a
unique name or deactivate it first. Duplication never copies credentials.
Review deployment and base URL (prefer HTTPS), authorize the installation grant, then
configure authentication. Check the saved destination again before submitting.
Replace atomically or revoke locally and revoke separately at the issuer.

Test connection, discover models where supported and explicitly approve
bounded inference. Activation additionally requires a verified eligible provider. Compare both
sides of a switch before confirming. The persistent active indicator is
installation-wide. A last-known indicator following an error needs reload.
Diagnostics show elapsed client round-trip time and session-local results
per saved version. Audit history preserves server events across sessions.
Use Selected only and page through the bounded history to check outcomes.

Create and PATCH also accept optional plain text `description` up to 240
UTF-16 code units without ISO control characters. Omission on PATCH preserves
the old description. An empty string clears it. It is copied on duplication
and visible in item, list and active summaries. Never enter confidential
data in this or any other metadata field.

## Transport eligibility

Preset metadata and configuration summaries expose `implemented`.
When false (Bedrock), display configuration only. Disable credential
enrollment, diagnostics and activation. SigV4 and Converse are requirements
only. No streaming endpoint exists. Use the [matrix](ai-transport.md#capability-matrix)
for supported operations. Operator DNS scopes are outside REST.
Rotation inside an approved scope preserves the binding. Mixed or denied
answers fail before dispatch. DNS failure is independent of saved status.

## Client sequence

Read the collection first. Every command including creation, intent and
diagnostics requires the current strong collection ETag as `If-Match` (for
example `"7"`). This also covers changes to another configuration. On 412
reload and reconfirm. On uncertain completion inspect state and audit. Never
automatically retry. Send a flat JSON object, UTF-8, at most 8192 bytes,
for POST, PATCH and PUT. Use no body on GET or DELETE. Only list and audit
accept query parameters. IDs use canonical lowercase UUIDs.

| Method and suffix | Input | Success |
|---|---|---|
| GET collection | Optional search (name substring), offset and limit (1–100) | 200 items |
| GET /presets or /capabilities | — | 200 items |
| GET /presets/{preset}/fields | — | 200 item |
| GET /{id} | — | 200 item |
| POST collection | Complete settings | 201 inactive item |
| PATCH /{id} | Complete settings, inactive only | 200 item |
| POST /{id}/duplicate | `{"name":"Private test"}` | 201 new inactive item without credentials |
| DELETE /{id} | Inactive only | 204 |
| POST /{id}/credential-intent | `{}` | 200 intent |
| PUT /{id}/credential | Single-use intent and new secret | 204 updated ETag |
| DELETE /{id}/credential | Revoke locally and deactivate if active | 204 |
| PUT /activation | Expected generation and confirmed pair | 200 state |
| POST /{id}/connection | Diagnostic confirmation | 200 outcome |
| POST /{id}/models | Diagnostic confirmation | 200 outcome and models where supported |
| POST /{id}/inference | Explicit synthetic inference confirmation | 200 outcome |
| GET /audit | Optional offset, limit (1–100), configuration UUID as id | 200 items |

Collection and detail envelopes include the monotonically increasing
`revision`, activation `generation`, nullable `active` UUID and, when selected,
`activeItem`. Collection and audit pages include `total` and `items`, default
limit 20. Audit pages are oldest first. Capture the initial total to bound
a traversal because each read appends an event. A PATCH clears saved credentials. Duplicate first if the original
should remain available. Show only the presence indicator to the user.

Example empty collection

```json
{"revision":1,"generation":0,"active":null,"items":[],"total":0}
```

Example creation request

```json
{"name":"Lab","preset":"custom","endpoint":"https://lab.example/v1","model":"small","zone":"private"}
```

Example creation response

```json
{"revision":2,"generation":0,"active":null,"item":{"id":"322e78f1-05a3-4f2a-927e-406f8ec05ac6","version":1,"name":"Lab","preset":"custom","implemented":true,"endpoint":"https://lab.example/v1","model":"small","zone":"private","active":false,"credentialPresent":false,"policyBlocked":false,"verified":false}}
```

Audit filtering applies to each bounded window. Advance by limit even on
empty filtered windows. The total counts all events at the start of the read.
Names must start with an ASCII letter or digit and use at most 80 ASCII letters,
digits, spaces, dots, underscores or hyphens without trailing spaces. Names
are unique ignoring case. Save up to 100 records. Use the [profile and grant
rules](ai-transport.md) for all other fields. Bedrock is metadata only.

Show both the saved destination and zone before requesting credentials.
Clear entry on cancellation, navigation, logout, expiry and submission.
Disable application copying, autofill, persistence, body capture and telemetry.
Use one visible ASCII token (1–2048 characters, no whitespace). Each session has one outstanding challenge lasting under ten minutes,
bound to the saved target, revision and grant. Requesting a second intent
invalidates the first. Intent and credential writes share a limit of 20
requests per minute per Server. Example synthetic PUT body

```json
{"intent":"synthetic-placeholder","secret":"synthetic-only"}
```

The client never receives existing credentials. Revocation cannot recall
sent bytes or invalidate the issuer's copy. Revoke at the issuer separately.

When the intent includes `clientPasswordRequired: true`, also send
`clientPassword` (1–256 visible ASCII characters) in the same PUT.
Apply every write-only control to both fields. The password unlocks only
the operator-pinned PKCS12 identity. Omit it for all other grants.
The entire bundle is replaced atomically. Test separately to verify that
the selected identity is usable. Never upload a keystore or private key.

Require an explicit successful diagnostic inference on the saved binding
before activation. Refresh detail and check verified. This is diagnostic
evidence only. The command rechecks policy and, for stored credentials, decryptability.
Use the latest ETag after testing. Policy drift recorded by the writer sets policyBlocked,
invalidates evidence and fences the binding even after the grant is restored.
Deactivate if necessary, rebind and test again. An active selection alone
does not imply availability.
Display the original and proposed endpoints, zones and revisions together.
For an empty side send an empty ID and version zero. Example activation

```json
{"generation":0,"oldId":"","oldVersion":0,"newId":"322e78f1-05a3-4f2a-927e-406f8ec05ac6","newVersion":2}
```

Activation never grants semantic data transmission. Deactivation leaves
explicit synthetic diagnostics available. Require a separate confirmation
of destination and potential spend for each operation. Generate a fresh UUID.
The Server supplies the fixed content. Example diagnostic request

```json
{"requestId":"4effadd3-37c3-46a9-81bc-8cb87ab99a47","confirm":true}
```

A successful TLS-only check (`TLS_ONLY`) establishes reachability only.
`OK` indicates protocol success. Never infer support for every model from
a successful diagnostic. Present diagnostics separately from activation.

## Errors

An error includes a code and correlation UUID, for example
`{"code":"stale","correlation":"07fb25ff-ceaa-44d7-a52a-f9298f5be09e"}`.
Handle invalid fields (400), invalid session (401), prohibited context or
intent (403), absent resource (404), policy or state conflict (409), stale
revision (412), missing precondition (428), throttling (429), upstream
failure (502), local unavailability (503) and timeout (504). Treat any
unexpected or incomplete response as an uncertain result.

For connection and model discovery, HTTP 502 `CATALOG_INVALID` indicates
an invalid catalog body, including malformed JSON, unsupported fields or
invalid model IDs. `PROTOCOL` covers other provider response failures such
as invalid HTTP framing or content type. Neither returns upstream content.
Successful connection returns an empty models array. Discovery returns
only installation-authorized IDs. Neither action runs inference.

## Audit and uncertain completion

Configuration changes and success evidence commit together. Audit append
failure aborts the change. A lost acknowledgement can follow a successful
commit. Reload both configuration and audit before deciding what to do.
Diagnostics reserve quota and request ID before I/O. If settlement fails,
stop testing and investigate. The service blocks new diagnostics after
audit failure. A later command reconciles orphan reservations as UNKNOWN.
Restore audit availability and reconcile with the issuer before restarting.
A denial can only raise a local alert when the audit store is unavailable.

## Studio private diagnostics (D34.1.G.1)

1. Install the [operator grant](ai-transport.md#private-http-exception).
2. As Local Administrator open Administration → Artificial Intelligence → Providers. Create Luna,
   select Custom (OpenAI Compatible chat), Private, enter
   `http://luna.valuecube.com:8000/v1` and model `qwen4`.
3. Select Authentication None. Check Allow insecure HTTP, review the
   destination and confirm. Save. Never enter a placeholder. Deactivate
   active entries before editing. Saving replaces any secret binding.
   Revoke the old key separately at its issuer.
4. Review the saved warning and audit. Diagnostics require separate action.
   None needs no AI master key. Diagnostic success grants no business use.

Example POST or PATCH

```json
{"name":"Luna","preset":"custom","zone":"private","endpoint":"http://luna.valuecube.com:8000/v1","model":"qwen4","authentication":"none","allowInsecureHttp":true}
```

The last two fields default to credential and false. Each HTTP save
requires true. Summaries expose both fields. Blocked grants report false.
Fields metadata lists anonymousZones. None requires a matching grant even
for HTTPS. Credential operations and duplication are disabled
for None. Activation requires a successful inference and an explicitly
scoped chat grant for None. Provider summaries include `semanticCapable`
for compatible grant and authentication bindings. Check `verified` separately. Save again after policy changes with fresh confirmation. Audit
events identify associated HTTP records through insecureHttp.

Field errors use HTTP 400 with invalid_endpoint, https_required,
http_authorization_required, destination_denied, policy_missing,
http_credentials, invalid_model, invalid_name or unsupported_auth.
Save checks policy offline. DNS and peer checks occur at dispatch.

## Private providers for registration

Use **Administration → Artificial Intelligence → Providers**. Follow the
[transport matrix](ai-transport.md#supported-transport-matrix). The Luna
example above has diagnostic permission only. For an independently approved
private HTTP integration, choose Private and None, review the exact endpoint
and model and acknowledge the warning before saving. Anyone with network
access could intercept or change requests and replies. None also means the
provider receives no application credential. Restrict access at the network
boundary. Prefer HTTPS with a validated certificate whenever possible.

Test inference, select the verified provider and review the transport in
**Usage**. Acknowledgement binds to the saved configuration and grant.
Replacing the destination or changing its security requires fresh approval.
Ordinary limit changes preserve sharing consent. No acknowledgement is
requested per registration. The two switches below control separate decisions.

## Registration assistance in Studio

Open **Administration → Artificial Intelligence → Usage**. The status shows
the saved preference and its first unmet requirement. The switches and
limits show your draft. Production assistance is locked even with a fully
approved configuration. Ordinary registration, matching and discovery work
without a provider.

A setting saved while production is locked cannot start automatic sharing
after an upgrade. The isolated [R2.AI check](analysis/r2-ai-optional-enrichment.md)
requires a fresh sharing decision. After restoring an installation, keep
outbound access isolated until you verify current grants, key custody and
the selected provider. Restoring a missing grant after observed revocation
does not restore consent.

1. Select the destination in **Providers**. Activation alone permits no
   registration sharing. Check its name, endpoint and model in **Usage**.
2. Choose whether to request assistance after automatic matching. This
   switch alone grants no permission. Turning it off leaves separate data
   sharing decisions in place.
3. Expand **What data is shared?** Review the [scope](#d341jb-semantic-disclosure-control),
   account, destination, model and hosting zone. Enable **Allow sharing with this provider**
   and confirm **I agree** only if future eligible registrations from all installed
   sources may share this metadata. Save to apply. Switch sharing off and save to revoke.
4. Start with two concurrent requests and 50 pending jobs. Transport owns
   the shared ten-connection pool. Adjust saved processing limits as needed.
   Advanced settings cover the complete job deadline including queue wait,
   candidate count, output tokens and retries before reservation.
5. **Save** submits one revision-checked replacement. **Discard changes**
   restores your loaded values. After a conflict or uncertain save, reload,
   confirm discarding your draft and compare the latest destination and
   settings before deciding again. Studio never retries a write automatically.
   A missing approval alone cannot tell you when or why it was cleared.

## AI Usage policy for D34.1.J.2

GET and PUT `/api/v1/admin/ai-providers/usage` use the same post-bootstrap
Local Administrator session, Host, CSRF, audit and no-store rules above.
No query parameters. GET takes no body. Both successful responses are 200
with the shared configuration ETag, revision, generation, active provider
summary (when present), `sharingEligible` (verified chat destination with a current compatible grant), `usage`, `strategy: "B"`, `adaptiveAvailable: false`
and `effective: false`. Production is locked independently of both switches.
In isolated qualification, effective is true only for an installed worker
matching the enabled usage revision and active generation with valid consent
and an eligible HTTPS destination. It does not assert remote availability.
Dispatch and settlement repeat the authorization checks.

PUT replaces only the complete flat `usage` value. Send the quoted ETag
unchanged as If-Match, Content-Type application/json, UTF-8, at most 8192
bytes, no encoding, duplicate fields, nulls, numeric strings or extra keys.
A fresh installation returns these defaults.

```json
{
  "enabled": false,
  "authorized": false,
  "adaptive": false,
  "passes": 1,
  "shortlist": 10,
  "seconds": 30,
  "tokens": 2048,
  "concurrency": 2,
  "scope": "",
  "retries": 0,
  "confidenceThreshold": 0.95,
  "queueCapacity": 50
}
```

| Member | Contract |
|---|---|
| enabled | Request assistance for unresolved registration targets only |
| authorized | Explicit permission to transmit semantic metadata to the active provider. Requires an active unblocked provider. Activation, switching, revocation and observed grant drift clear permission. |
| scope | Required. Exactly `semantic-v2` with authorized true, empty string otherwise. PUT with true constitutes informed authorization for the active configuration at If-Match. Legacy lists and unknown versions are rejected. |
| adaptive, passes | Keep false and 1. Existing stored values can round-trip unchanged or reset to false and 1. No request enables F. |
| shortlist, tokens | 1–10 candidates per target and 128–8192 generated tokens per call |
| seconds | 1–120 for the complete job including queue wait and retrieval |
| confidenceThreshold | JSON number from 0.95 to 1 inclusive. Default 0.95. At most 64 characters and absolute decimal scale 64. Omission preserves a valid setting. A legacy value below 0.95 remains readable, revokes sharing and requires explicit repair before saving. |
| concurrency, queueCapacity | 1–10 workers and 1–64 waiting jobs |
| retries | 0–2 retries of local capacity refusal before reservation, delayed 25 then 50 ms within the deadline. No automatic retry of dispatched requests. |

When an old threshold is below the minimum, the usage response includes
a top-level `legacyThreshold` string with its exact decimal value. This
prevents binary floating-point clients from rounding a blocked value to 0.95.
Replace it with a valid numeric `usage.confidenceThreshold` before saving.

In Studio, AI Usage accepts a decimal fraction with up to 14 fractional
digits. Percentages, numeric strings, null and nonfinite values are invalid.
The semantic chat adapter requests one answer per target in request order.
The contextual-4 schema uses prefixItems, items=false and per-position anyOf.
MATCH requires an opaque candidate from that position and a numeric confidence
between zero and one. AMBIGUOUS, NO_MATCH and INSUFFICIENT_EVIDENCE require
an empty candidate and null confidence. All answers require a short explanation.
No fallback to unrestricted generation or automatic retry follows rejection. The anonymous private profile also disables
thinking using the chat template extension. Incompatible providers fail closed.
Connection diagnostics use their existing fixed request.

Every mandatory validated model match must reach the threshold without
rounding. The displayed percentage is approximate. No score grants approval.
A Usage write changes the authority revision. Existing pending assisted
reviews bound to an earlier revision fail closed and need fresh qualification.
No published decision, confirmed association or historical score is rewritten.
An unchanged classified Triage retry retains the recorded assessment.
See [ADR 0036](adr/0036-assisted-registration.md).

Missing If-Match returns 428. Stale revision returns 412. Reload both
provider and policy, show changes and require a new decision. Invalid
fields return 400, invalid activation state 409 and denied sessions 401
or 403. Use the safe code and correlation only. Read back after ambiguous
transport failure. The writer commits configuration and the `usage-update`
event together. The audit event version identifies the shared revision.
No prompt, response, secret, price, fallback or provider selector is accepted.

Studio displays the active model and the separate requested and effective
states. Require an explicit transmission decision after a switch. Adaptive controls are omitted while unavailable. Never infer consent from activation,
diagnostics or the enabled flag.


## D34.1.J.B semantic disclosure control

The Local Administrator authorizes future eligible requests for all installed
registration sources in one decision. Only allow sharing if policy permits
those sources and text categories to leave the installation. Independently
verify account, hosting, model identity, retention, training, residency and
subprocessors. Revoke before changing them. The server cannot detect silent
changes behind a stable external alias or changes in legal terms.

| Source | semantic-v2, first pass only |
|---|---|
| Provider identity, name, description, endpoint and authentication | None |
| Capability | Operation name, description and summary as purpose, plus target fields when itself unresolved |
| Input and output properties | Target name, title, description, type, format, parent name, role and scalar output flag |
| Schemas, examples, defaults, runtime values, siblings and unrelated registrations | None |
| Authorized active standard ontology and Enterprise Catalog candidates | Shortlisted names (preferred labels), up to three synonyms or alternate labels, business definitions, capability or property descriptions and semantic types with per-target opaque keys |
| Ontology relationships, editions, resource IRIs, internal IDs and catalog metadata | Local retrieval and integrity checks only |

Only fixed instructions, opaque batch keys and this projection enter the semantic
messages. The transport separately supplies model, output limit and authentication.
One general authorization covers both sources automatically. On upgrade,
semantic-v1 consent is cleared. Review **What data is shared?** and enable
**Allow sharing with this provider** once to authorize semantic-v2.
No businessContext, whole catalogs, graphs, examples or arbitrary payloads. A batch
with an ineligible candidate or suspect string stays private. In Triage check
names, descriptions and catalog eligibility or resolve locally. The classifier
accepts a limited English character set, at most 512 characters per projected
string and 32,768 JSON characters per batch. It rejects common credential,
address, long numeric, instruction and confidentiality patterns. This misses
some personal names, proprietary prose, disguised values and combinations
that identify someone. False positives are possible. Keep sharing disabled
where these risks are unacceptable.

| Change | Effect and reason |
|---|---|
| New service, revision, capability, property, description, eligible shortlist from either source or restart | Retain consent. Repeat projection, source, grant and snapshot checks. |
| Limits or enablement | Retain consent. A Usage PUT fences earlier work and pending assisted evidence by revision. |
| Deactivate, switch, switch back or revoke | Clear consent. Activation generation prevents inheritance. |
| Endpoint, preset, protocol, model, hosting zone, account or credential replacement | Renew after verification. Active edits require deactivation. Rotation cannot prove unchanged tenant identity. |
| Grant or security boundary drift | Current grant mismatch blocks dispatch. Observed policy drift clears consent. Reverify before granting again. |
| Scope expansion, missing binding or legacy exact approvals | Fail closed. Fresh explicit authorization required. |

The first state write after reading legacy Usage drops the obsolete list,
clears sharing, advances the revision and records `usage-migration` atomically.
Provider records, custody, other settings and audit history remain intact.
Concurrent or obsolete drafts must reload. Revoke before external changes.
The worker checks current authority before reservation, writes and acceptance.
Revocation attempts cancellation. Data already sent cannot be recalled.
Uncertain receipt remains UNKNOWN without automatic resend.

## D34.1.J.1 reviewer boundary

The [registration projections](registration-api.md#d341j1-reviewer-projections) require no AI Providers administration call. A reviewer may see a recorded model and classification pass on authorized private evidence. Service remediation belongs to the Local Administrator. Administrative access alone grants no independent reviewer decision. Triage offers no resend operation, including when a request outcome is unknown. The published mapping omits private configuration and model evidence.
