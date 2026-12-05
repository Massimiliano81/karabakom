# Import workspace, security and external lifecycle

Step 24.7 adds a restricted MCP metadata POST over the existing approved destination, peer-bound TLS socket and destination credential reference. Its wire builder admits `server/discover` and `tools/list` only. It sends a new request per page and rejects redirects, non-JSON responses and oversized bodies through the shared acquisition limits. The private workspace requires MCP acquisition receipts for normalization; an owner cannot submit an unacquired MCP document directly. A schema-less tool may enter the governed handoff only through an authenticated owner's private, revision-bound scalar output supplement and manual assertion. The acquired catalog remains unchanged. Owner assertions, independent review and registration remain separate authorities. The current first-release publication profile is documented in [ecosystem standards](ecosystem-standards.md#read-only-mcp).

Step 24.2 implements the source, receipt and private technical draft subset described in the [framework contract](ecosystem-integration.md#compiled-framework). Step 24.3 implements the [secure acquisition boundary](ecosystem-integration.md#secure-acquisition). Lifecycle and management operations remain proposed. The existing controls at the boundary are [provider security](../provider-security.md), [registration intake](../registration-api.md), the [governed registry](../semantic-registry.md), [transactional persistence](../enterprise-persistence.md) and [native leases](../runtime-registry.md).

## Durable records and state transitions

Reuse the existing TDB2 owner and exclusive directory lock. Allocate a versioned private operational namespace excluded from active/reference membership, enterprise projections, reasoning inputs, public SPARQL and normal discovery. Before implementation, prove those exclusions at every read/export entry point. Backups must cover the private namespace with restricted access. A second store or independently opened TDB2 handle would undermine atomicity.

| Record | Content and lifetime |
|---|---|
| Source + config revision | Opaque stable ID, verified local owner, protocol/profile, sanitized locator, destination policy and credential reference. Version changes in append-only history. |
| Acquisition receipt | Job ID, actor, start/end, policy and effective visibility fingerprint, adapter version, outcome, byte/closure digests and limits reached. One receipt per attempt. |
| Technical snapshot | Versioned sanitized structural representation with origin pointers, reference digest set and normalized fingerprint. Retain ordered alternatives and significant array ordering. Exclude examples, defaults containing secrets, userinfo, customer data and secret-bearing URLs. |
| Draft and manifest | Selected operation keys, proposed exact pins, manifest bytes after validation/redaction, author, base snapshot, edition and unresolved fields. Optimistic draft version for edits. |
| Revision diff and sync result | Before/after IDs, per-operation added/removed/changed classification, evidence scope, incomplete or stale indicators and candidate IDs. Keep failed attempts independently of the last good revision. |
| Diagnostics | Stable code, stage, source-local pointer, severity, retryability and correlation ID. Bound count and retention. Never store parser dumps, raw payloads or credentials. |
| Publication reference | Bind candidate digest to registration idempotency key, receipt, validation decision, approval, final head and mapping revisions. Keep as long as historical publications are supported. |

Capture immutable source/config/visibility versions before network work. Sequence bounded download, decode, sanitize and normalize outside transactions. Commit receipt, snapshot, candidate and source-head change atomically under expected generation. Duplicate successful normalized inputs reuse the revision under the same scope. Record a separate attempt for traceability. Keep original-byte hash distinct from sanitized and normalized digests. A redacted snapshot supports replay of normalized decisions; reconstructing secret-bearing originals is outside the retention contract.

For Step 24.6, persist the private intent and deterministic owner-scoped idempotency key before submission. Link the intent and pending registration receipt atomically during admission. After interruption, retry under current authorization and resolve the committed outcome from the registry journal. The publication receipt records the original snapshot. Current membership can differ after withdrawal. The [Step 24.6 design](governed-import-publication.md) specifies the writer checks. Worker fencing and queued-job recovery apply to deferred synchronization.

Version records and canonicalization separately. A migration preserves original digests and comparisons by version. Restore offline into a fresh installation and verify owner scoping, history, edition and links before enabling workers. Backups contain no secrets. Retain evidence underpinning every live or historical publication, expire transient logs and rejected previews by explicit deployment policy, and restrict deletion to audited retention operations. Approve retention periods and maximum storage at deployment. History must survive source retirement.

## Trust boundaries and proposed authorization

The actor who operates an import can see or change only assigned sources. Administrative grants bind an external source to a specific local provider and permitted resource set. A source document cannot delegate any local authority. An acquisition credential is scoped to the remote destination and metadata access. The semantic approver exercises existing registry and independent mapping authority. Enforce all permissions in the application service, including background jobs and retries.

| Operation | Actor and required checks |
|---|---|
| Configure source, origin, private network or credential reference | Authorized installation administrator assigns provider and policy. Owner may edit explicitly delegated fields with expected revision. No operator can broaden its own egress or grants. |
| Acquire, preview, compare, read diagnostics | Source-scoped operator permission plus current owner/visibility grant. Worker borrows only the authorized external acquisition identity. |
| Select capabilities, edit manifest, validate | Assigned draft author with source and endpoint grants. Independent approval still required for effective mapping. |
| Submit | Authenticated provider owner with existing submit permission, exact IRI assignments and current head. Without supported delegation, require owner to submit. Never manufacture a Principal. |
| Approve and publish | Under ADR 0028 the owner first submits an explicitly asserted selection to pending registration. An independent registry reviewer then approves the validated correspondence and a publisher commits that exact plan. Imported bindings require explicit review even where initial application auto-approval is configured. See the [Step 24.6 design proposal](governed-import-publication.md). |
| Refresh / schedule | Owner-scoped sync permission, bounded rate, approved destination, current credentials and scope. Scheduler runs with no additional authority. |
| Withdraw | Owner/operator can propose absence. Authorized registry decision changes membership through existing workflow. |
| Read availability | Grant for exact provider/binding and observation context. Native lease tokens and generation secrets are never projected. |

## Threat model

A malicious document publisher controls every remote byte and can vary DNS, catalog pagination and visibility. A compromised import operator can exercise its assigned rights and attempt cross-owner access. Protect private networks, source credentials, unpublished drafts, publication integrity, audit history and discovery capacity. The table spans multiple increments. The secure acquisition contract above defines the implemented profile.

| Boundary and failure | Required prevention and future negative evidence |
|---|---|
| Operator or document induces SSRF, DNS rebinding or cloud metadata access | Default deny outbound. Install explicit HTTPS origin/port/path and permitted address ranges per source, including designated private enterprise ranges. Normalize host/IP syntax, IPv4-mapped IPv6 and canonical ports. Reject userinfo, ambiguous literals, zones, loopback, link-local, metadata service identities, multicast and unspecified destinations. Validate all resolved A/AAAA addresses and the actual peer for each connection. Bind the approved address through connect while verifying the original TLS hostname, or use a policy-enforcing egress proxy that makes those checks. Test mixed answers, rebinding, mapped addresses, proxy bypass and redirects. A preflight DNS lookup alone is insufficient. |
| Redirect, external reference or card-supplied auth URL steals credentials | Disable redirects by default. Any future permitted hop is a fresh destination decision with no forwarded Authorization, cookies or client certificate. Use configured issuers, trust roots, scopes, outbound proxies and resource-specific credentials. Never fetch discovery links, external schemas, keys or metadata automatically. |
| Impersonated provider, malicious signature or stolen operator identity | Verify TLS chain/hostname and authorized source-owner binding. Where required pin trusted signer and validate JWS canonicalization. Keep remote issuer trust apart from local ResourceServer and provider namespace assignments. Reject unauthorized origin/owner changes. |
| Malformed OpenAPI, JSON, YAML or Agent Card exploits parsers or exhausts memory | Strict decoding, duplicate-key rejection, safe scalar types, no custom tags/object construction, disable aliases or enforce expansion bound before construction. Reject excessive nesting, cycles, nodes, expansion, content length and decompressed totals. Isolate parser resource budget and scan exact dependencies. Disable parser URL/file loaders. |
| Cursor or ref chains amplify remote work | Bound pages, refs, recursion, tools, bytes, total elapsed time, retries and redirects cumulatively. Detect repeated cursors, repeated identities and inconsistent pages. Stop with incomplete evidence. |
| Untrusted descriptions inject instructions or poison mappings | Text is inert, length limited, escaped in Studio, excluded from executable actions. Never infer class identity or equality from wording. Confirm annotations through typed selection, verified ownership, independent review and existing publication. |
| Cross-owner leakage via caches, diagnostics, backups or list endpoints | Partition private records and cache keys by source, owner and effective visibility. Filter before counting, paging or disclosing existence. Keep secret values, raw headers, example payloads and endpoint query credentials out of evidence. Restrict backup/export and restore privileges. |
| Scheduler flood or oversized imports delay discovery | Independent bounded worker permits, per-source serialization, backpressure, bounded queues and writer batches. Prove discovery remains within 2,000 ms during saturation. Persist drift state locally so discovery never blocks on a remote endpoint. |
| Audit tampering, replay or stale worker changes publication | Append immutable evidence with policy, actor, content digest and correlation ID. Enforce expected revisions, idempotency, append-only permissions, protected backup/export and reconciliation. Digests alone cannot protect against a privileged store administrator. |

The provider SDK's configured HTTPS transport and credential suppliers are precedents. Neither establishes safe egress to arbitrary remote URLs or a general installation secret vault. Store a validated opaque secret reference; resolve it only inside the acquisition boundary through an administrator-provisioned resolver, with short lifetime, rotation, audience isolation and fail-closed behavior. Step 24.3 binds exact environment or projected-file references to a verified direct TLS connection. Installation administrators must secure the provisioning root and restrict each credential at the upstream service. No real credentials are needed for qualification. [Provider SDK](../provider-sdk.md) · [Local authorization ADR](../adr/0019-provider-security.md)

## Deterministic synchronization (after first release)

Step 24.9 defers manual source reacquisition and automatic synchronization. Initial acquisition and the existing revision, receipt and recovery contracts remain in scope.

Partition comparisons by source ID, adapter/profile, policy and effective authorization visibility. Canonicalize maps, keep semantically ordered alternatives and preserve media, requiredness, types, security, endpoint and variant semantics. Digest the complete authorized reference closure. A remote ETag can avoid downloading identical bytes under an unchanged request context. It cannot alone establish semantic equality, continuity or deletion.

| Observation | Workspace action | Published and operational behavior |
|---|---|---|
| First complete snapshot | Create scoped baseline, assign stable internal operation identities and candidates | Await reviewed publication. |
| Identical content under same scope | Record receipt and last successful refresh, reuse normalized revision | No candidate or lease renewal. |
| Changed descriptive metadata | Classify separately from contract and binding changes, generate reviewable diff | Existing revision persists. |
| New operation or confirmed changed contract | Add candidate or successor, mark dependent selectors for re-resolution, record drift against exact published pins | Confirmed incompatible binding becomes ineligible for operational matching pending approved replacement. Authorized catalog/history can explain drift. |
| Operation renamed or URL moved | Prefer reviewed persistent source key. Otherwise compare explicit IDs and structural evidence as suggestions only. Require owner-confirmed continuity or assign a new identity | Never equate names or URL similarity with semantic identity. |
| Missing in complete comparable catalog | Require documented source-authoritative visibility and owner confirmation for removal candidate | Withdrawal remains governed, history retained. |
| Partial pages, changed principal/scope, missing references, transient error | Separate visibility or failed receipt, retain last complete baseline. Unknown completeness stays unknown even at terminal cursor | No removal, no automatic overwrite, no negative availability claim. |
| Changed selector, stale contract or binding | Invalidate dependent draft pins for new revision, retain original decisions | Do not transfer a directional approval to successor contracts. |

Manual and scheduled jobs use the same permission checks, comparison and fencing. Disable schedules on revoked rights, back off transient failures with jitter and cap outstanding work. Late completed workers cannot replace a newer config or revision.

## External Provider Lifecycle

Step 24.10 requires only the distinction between an authorized published catalog entry with unknown availability and verified native availability. Metadata acquisition never creates or renews a lease.

### Advanced external lifecycle (after first release)

Native ACTIVE is an unexpired authenticated lease with eligible exact publication pins and generation fencing. Introduce a separate typed, expiring observation keyed by provider, offering, binding, contract, source revision and evidence scope under the one Runtime Registry. Existing lease registration/renew/remove methods cannot safely represent it. Source sync history persists. Ephemeral availability starts UNKNOWN after restart.

| Proposed external state | Evidence | Discovery consequence |
|---|---|---|
| UNKNOWN | No authorized, relevant observation, or inconclusive evidence. Successful metadata retrieval only demonstrates access to that metadata endpoint. | Permit authorized catalog visibility, withhold assurance of operational availability. |
| AVAILABLE | Authorized, timestamped, non-executing binding-specific evidence from an approved authority, with expiry and matching active pins | Expose only under explicit external-observation policy. Simple network reachability reports reachability only. |
| STALE | Previous applicable evidence expired or cannot be bound to the current revision | Expose expiry to authorized readers. Require fresh evidence for operational selection. |
| UNAVAILABLE | Fresh explicit, trusted binding-specific negative observation within its configured TTL | Suppress operational selection. A failed catalog refresh alone is inconclusive. |

Evaluate publication first, then contract drift and request policy, then applicable runtime evidence. Withdrawn offerings never enter active results. Confirmed incompatible drift blocks operational matches even with fresh reachability. Preserve prior evidence and historical catalog interpretation. Explicit native-lease requirements consult only RuntimeRegistry's existing trusted lease lookup. External observations never fabricate provider identity, heartbeats or leases. Until maintainers approve evidence authorities, TTL and opt-in eligibility semantics after release, keep external metadata catalog-only. No generic health probes, monitoring service or endpoint execution.

## Studio-facing application service

Step 24.11 delivers the essential Integration Management API. Step 26 delivers free, internationalized Karabakom Studio as its client. Across OpenAPI, MCP and A2A, an authorized owner can initiate acquisition, inspect a private revision, select an exact operation, tool or skill, provide an explicit semantic assertion, validate and submit the selection, and follow its receipt. Link authorized reviewers and publishers to existing governance operations. Exclude reacquisition, synchronization and advanced lifecycle management from the release surface. [First-release scope](../adr/0028-first-release-scope.md)

Use opaque continuation tokens bound to owner, query and revision, bounded page sizes, idempotency keys and optimistic concurrency. Authenticate before looking up an object. Use 401/403 for auth, non-disclosing 404 for inaccessible scoped objects as policy requires, 409 for conflicting revisions, 413 for size, 422 for invalid selections, 429 for quotas and 503 for retryable unavailability. Expose stable codes, safe parameters, language-independent IDs, UTC timestamps and message keys; Studio localizes text without parsing English errors. Audit actor, action, scope, outcome and correlation ID. Studio localizes the user interface. The management service owns neither presentation nor approval.
