# ADR 0035 · Optional AI provider administration

## D34.1.K.4 private provider transport decision

22 December 2026 · Allow existing private infrastructure without requiring
a new proxy, certificate service or identity service. HTTPS remains the
recommended default. This decision supersedes the earlier prohibition on
activation of None only for [explicitly scoped chat grants](../ai-transport.md#supported-transport-matrix).

Keep the installation grant, provider binding and Usage consent separate.
For HTTP registration require Private, None, one pinned private address,
the exact base and model and explicit administrator acceptance at save.
The fingerprint covers the complete grant, including the new anonymous
semantic permission. Legacy diagnostic grants cannot inherit it. Preserve
local diagnostics and authenticated HTTPS behavior. Never downgrade,
follow redirects, attach credentials to HTTP or weaken TLS verification.
The administrative connection itself remains protected.

A network participant can observe or alter either direction on HTTP.
Address pinning cannot authenticate a peer. Restrict egress and isolate
the network. This decision grants no production activation or live semantic access.

**21 December 2026 - Maintainer accepted D34.1.F and D34.1.F.1 with limitations.**
AWS Bedrock remains configuration-only pending a separate native authentication decision.
Live interoperability evidence is limited to Luna. Exhaustive recovery, federation
and release qualification remain outstanding. D34.1.G implementation, qualification
and conditional Manufacturing deployment are authorized. D34.1.H remains open pending maintainer acceptance.

**Accepted · D34.1.D · maintainer decision**

## Context

motivate controlled comparison. They establish neither an LLM advantage nor
Luna compatibility. Administrators need several named connections without
rebuilding Java for each enterprise deployment.

## Decision

### D34.1.H.1 - Maintainer decision

Public, private and local providers require no monetary declarations or
billing classifications. Inference requires explicit installation permission
and individual confirmation. Preserve external charge warnings, resource
ceilings and safe usage evidence. Existing numeric grants confer no inference
authority. Allow only an exact operator-governed response mapping bound to
the saved target. Never promote response metadata into model authority.
Private anonymous HTTP carries fixed synthetic diagnostics exclusively.
See [transport](../ai-transport.md).

### Provider administration

Keep [ADR 0032](0032-consolidated-semantic-platform-architecture.md) and
[human authorization](0033-persistent-human-authorization-foundation.md).
Use the unified Server's administrative boundary and private transactional
storage. Keep a small closed set of protocol implementations in Server,
selected by data. Reuse Java HTTP and JSON facilities subject to verified
egress enforcement. A protocol defines exact routes, authentication bindings,
bounds and response decoding. Provider profiles narrow it. No downloaded
plugins, execution language, general proxy, additional service or vendor SDK.
A new supported endpoint is a record. A new wire contract requires reviewed
code and fixtures.

Keep secrets outside ordinary records. Require destination-bound credentials
and installation-owned network policy independent of endpoint edits.
Allow only fixed synthetic diagnostics. Separate a future usage decision
for each business function from connection availability and activation.
No implicit consumer, cross-provider retry or discovery dependency.

## Installation invariant

Multiple named records may use the same preset. Only the live post-bootstrap
Local Administrator may administer them. Use a single nullable reference
and monotonic generation in the installation's private singleton state.
Derive active status by equality. No per-record flags. Validate cardinality,
target existence and revision on every read and write, fail closed on
corruption and restore with no active reference. All Server writers must
use the same serializing TDB2 write boundary. No independent replicas.

Confirm old and proposed records including zones, endpoints and revisions
(or none). In one write transaction compare expected old identity, generation,
collection revision and proposed revision, reauthorize, validate local policy,
binding and capability evidence for activation, replace the reference,
increment generation and commit audit together. Any failure before commit
rolls back intact. Concurrent stale commands must reload and reconfirm.
On lost acknowledgement read back state and audit before any retry.
Protect edits and deletes with the same transaction and inactive check.

Order dispatch admission against changes under the same writer boundary.
Pin immutable destination, model, credential and policy revisions plus active
generation for business requests. Recheck before send. Cancel queued work
on mismatch, signal cancellation for admitted calls and discard stale replies
even after switching back. Settle audit and quota against the original target.
Sent bytes cannot be recalled. Never redirect work. Explicit synthetic tests
pin the selected revision independently and never mutate activation.

Only the active record can serve future AI Usage. Policies can gate functions,
never route them. No automatic selection, failover, load balancing or fallback
across any targets. Zero active is normal. Use twelve data presets and shared
verified codecs as specified in the assessment, with independent qualification.

## Consequences

An empty installation needs no secret service, network or model. Unavailable
AI fails locally and visibly. Configuration cannot turn a registry service
into an inference target. Server owns protocol drift and qualification.
A separate gateway adds deployment cost without a present multi-service need.
Per-vendor integrations duplicate safeguards. Arbitrary templates would make
destination and content controls unreliable. Revisit transport only if a
required protocol cannot be safely bounded with existing facilities.

 The maintainer accepted the refined interactive prototype, dropdown configuration,
twelve presets, Local Administrator boundary and single active provider design.

## Accepted security extension · D34.1.E

The operational matrix
governs the first release. Replace D's out-of-band binding code with
write-only Studio entry for native credentials. Only the live post-bootstrap
Local Administrator can manage and test providers. All routine operations
run online without restart, recreation or deployment edits inside independent
network and transmission grants. Never return stored credentials to clients.

Extend Setup to generate an independent installation wrapping key before
service. Persist it separately from private encrypted records and the
rollback checkpoint across standalone and container lifecycles. No external
manager required. Reserve exclusive maintenance for installation custody,
consistent cold snapshots and recovery. Zero providers remains normal.

Serialize inactive bundle replacement and active-capable revocation with
switches, expected revisions and audit. Revoke without decryption, clearing
affected activation atomically. Apply dispatch fencing above to credentials
including diagnostics. Precommit failures preserve bindings, consumed
nonces remain spent. Reconcile uncertain outcomes before resubmission.

D34.1.E defines native envelope encryption, optional
external custody, independent destination and transmission grants and durable
audit under the same ownership. The maintainer accepted revised online custody with its operational limitations and subsequently accepted backend qualification with limitations. D34.1.G
extends Studio and the administrative contract only. No semantic admission,
license or external AI interoperability decision follows from this approval.

Studio reuses the authenticated shell and versioned HTTPS resource. It owns
drafts and session-local diagnostic timing. The Server owns authorization,
atomic activation, grants, protocol profiles and custody. Optional plain
description metadata has no routing, authentication or policy meaning.

The implementation uses exact operator grants, per-grant trust and optional pinned client identity, with
explicit diagnostic evidence required before activation. It has no
business dispatch or semantic usage path.

## D34.1.F.1 consolidation accepted with limitations

Bind authority to the exact HTTPS destination and operator network rule.
Keep literal peers compatible. Permit validated DNS snapshots with direct
numeric dialing and original hostname verification. See [policy and
resolver limits](../ai-transport.md#dns-and-reverse-proxies). Relying on
operator control of aliases and resolver caching is a documented
operational limitation under E. No automatic expansion of the private scope.

Retain Bedrock configuration only. The existing bundle supplies one
header secret and an optional client identity password. SigV4 also needs
scoped access ID, secret, session token, expiry and region, coordinated
rotation and signing of the exact request. No signer is integrated.
Recommend a separately approved AWS SDK for Java v2 HTTP auth AWS signer
evaluation with explicit short-lived credentials and the existing pinned
socket transport. Review transitive licenses, package size, canonical
request vectors, expiry, clock skew and redaction before enabling.
A full service client adds a second transport and requires requalification
of egress, retries and credential discovery. An operator gateway under
Custom can serve a compatible protocol without native Bedrock status.
Exclude handwritten signing and ambient credential chains.

## D34.1.G.1 private diagnostic exception

HTTPS remains mandatory for public inference and administration. Allow HTTP
only for private or local Custom chat, vLLM, LM Studio and Ollama with both
an exact installation grant and affirmative Local Administrator confirmation.
Bind the decision to protocol, URL, port, model, zone and network rule.
Observed policy drift blocks further use until reauthorization. No fallback.

None allows no credential or client identity, including on private HTTPS.
These entries support fixed diagnostics only. They cannot become active.
Reuse peer pinning, admission, response limits and audit. HTTP exposes the
host, model and probe to observation, modification and impersonation.
Success may be forged. No ontology, description, schema, catalog, evidence,
semantic prompt or business data may flow. Future semantic use requires
separate governance approval and risk acceptance.

## D34.1.J hybrid qualification

[ADR 0036](0036-assisted-registration.md) requires independent authorization
for semantic metadata and an authenticated HTTPS provider. The active target,
diagnostic consent and anonymous private grants confer no such authority.
The registration simulator has no network access. The separate HTTPS fixture
uses only a disposable local gateway and synthetic credentials.
