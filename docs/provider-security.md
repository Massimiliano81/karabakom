# Provider security

## Independent Local Administrator

R1.1.C adds an installation-owned Local Administrator for protected REST
administrative routes and offline setup/recovery. Its verifier is referenced
under `karabakom.administration` in YAML and stored separately with owner-only
file permissions. R1.10.B.1.B.2 uses a distinct installation principal for the
reserved `ALL` authority. Administrative sessions are opaque, bounded and
process-local. Registry and Discovery accept them over HTTPS. Browser POSTs
require the exact configured Host and Origin plus the CSRF token for the same
session. Desktop requests use the session bearer without an Origin header.
Duplicate administrator cookies and mixed cookie and bearer credentials fail
closed. Intake and runtime routes continue to require their machine credentials.
See
[deployment](platform-deployment.md#local-administrator-bootstrap-r11c-implementation)
for setup, authentication, rotation, recovery and bootstrap operations.

The application session boundary supports passive administrative verification for
Providers lease polling. This applies the existing TLS, session and browser checks
while preserving the session's last activity time. The 15 minute idle timeout and
absolute timeout continue to apply while the page polls. The lease status route
checks live Registry authority before responding with token errors or observations.

R1.1.D accepts `web-public-client-id` and `desktop-public-client-id`
under `security.authentication`. Either may be configured alone, preserving
R1.1.C configurations; when both are present they must differ. Human grants
require a `required-scopes` list containing `openid`. `provider-display-name` is an
optional presentation label. The issuer, REST audience and local public JWKS
remain authoritative here; startup reads the YAML once and activation requires
a controlled restart. A future Login client should retrieve OIDC metadata over
certificate-verified HTTPS with bounded timeout and response size, require the
metadata issuer to equal the configured issuer, and use only its validated
authorization and token endpoints. The Resource Server does not need metadata
retrieval to verify access tokens. These fields neither fetch remote keys nor create
a session. Manual YAML remains supported on headless installations. A failure
to read or verify configured local credential state blocks startup and never
resets the verifier.

For configured public clients, `authorization.human-operators`,
`human-reviewers` and `human-consumers` use the exact signed `sub` under the
configured issuer as their map key. On the first normal Server startup with
R1.10.B.1.A, a single TDB2 transaction copies these exact human permissions,
resource jurisdictions, review revisions and consumer attributes into private
issuer-qualified account records. A committed migration marker prevents YAML
from recreating rights subsequently removed from a persistent record. From
that point, the Server uses TDB2 as the sole live human authorization source;
editing YAML human grants does not change effective access. Machine grants remain
indexed by client in `operators`, `reviewers` and `consumers`; public clients
cannot consume those grants, and interactive tokens cannot use provider grants.
Configuration rejects a public client ID that overlaps a current machine grant. Existing client-keyed grants
do not migrate to people automatically. Provision individual grants explicitly
and reissue human governance decisions after the change. Retained reviewer and
authority decisions are rechecked against current subject grants and exact
jurisdiction. The first activation of public clients changes the retained
policy fingerprint and requires requalification of earlier decisions; this
prevents prior client-based decisions from being reclassified as human. Later
changes to individual grants do not change that fingerprint, while the live
eligibility recheck immediately fails when a grant is absent or narrowed.
Installations without public clients preserve the prior machine fingerprint.

New verified interactive users are registered on `GET /api/v1/auth/session`
as `PENDING`, with no roles or application permissions. Repeated and concurrent
logins resolve the same issuer-qualified subject. The session endpoint requires
the configured public client, signed `openid` and configured scopes, and the
existing signature, issuer, audience and expiry checks. It returns account
state, stable role identifiers, signed-and-locally-effective operation hints and
`registryRead`; pending and disabled users receive no protected application
data. Existing YAML users retain their exact migrated grants as explicit
`directPermissions` in TDB2. These compatibility grants can be revised with
the account's optimistic version and never fall back to YAML after revocation.
Their jurisdiction is not widened to fit a predefined role.

The fixed ordinary role identifiers are `REGISTRY_OPERATOR`,
`SEMANTIC_STEWARD`, `SEMANTIC_REVIEWER`, `SEMANTIC_CONSUMER` and `AUDITOR`.
`ALL` is reserved for the Local Administrator and cannot be persisted on an
ordinary user. Role permissions are combined, then intersected with signed
scopes and exact persisted jurisdictions at each protected operation. A role
alone confers no resource or review revision jurisdiction. Disabling an account
retains its assignments and immediately denies protected operations. The
Local Administrator ALL integration and protected role-management REST API
are implemented.

### Studio read permissions

| Application role | Semantic Explorer | Statistics |
| --- | --- | --- |
| Local Administrator after bootstrap | Yes | Yes |
| Registry Operator, Semantic Steward, Semantic Reviewer, Auditor | Yes | Yes |
| Semantic Consumer alone | Yes | No |

An active interactive user needs the matching signed scope as well as local
permission. Explorer reads installed ontology concepts with `concepts:read`.
Statistics grants installation-wide aggregate visibility, including the five
most frequent resolved search labels, with `statistics:read`. Assign this
permission only to users entitled to see these aggregates across providers.
Neither operation requires enterprise resource assignments or grants access
to provider records, Discovery Lab, audit events or administration.
Discovery Lab still requires its own permission and resource grants.
See [existing Keycloak realms](../tests/keycloak/README.md#existing-studio-realms).

`libraries/karabakom-security` is a Java Resource Server library for services accepting machine and configured human identities from one external OAuth issuer. Setup continues to load installations without security configuration. Protected consumers call `ResourceServer.open(pathToYaml)` during startup and treat configuration failure as fatal.

```mermaid
flowchart LR
  IdP[Trusted external issuer] -->|Access token via provider| A[ResourceServer.authenticate]
  Keys[Local public JWKS] --> A
  A -->|Request principal| P[ResourceServer.authorize]
  Policy[Administrator YAML] --> P
  Facts[Trusted service lookup at base snapshot] --> P
  P -->|Authorized provider for one operation| Adapter[Registration service]
  Adapter -->|Pending intake| Inbox[Registration inbox]
```

## Provision a machine provider

1. Configure the external issuer to authenticate machine clients and attest the actual Client Credentials grant with the signed string `gty=client_credentials`. The issuer controls `client_id`, `sub`, audience and scopes. Issuer administrators must prevent clients from overriding them.
2. Start from the [complete native configuration](../config/security.example.yaml). Keep existing setup and persistence sections when adding security. Version 1 accepts one HTTPS issuer per installation. The authentication type and principal claim are mandatory and fixed to `oauth2-jwt` and `client_id`. Audience is a printable ASCII identifier. Optional `clock-skew-seconds` defaults to zero and accepts integers through 30.
3. Put the issuer's authenticated public JWKS beside the YAML using the configured simple JSON filename. Use a protected local filesystem. Restrict changes to deployment administrators. Protect the directory itself, its ancestors and the process clock. The application cannot detect a malicious administrator or an old but otherwise valid deployment.
4. Under `authorization.providers`, assign a stable provider name to a unique client within the configured issuer. Set the required boolean `enabled`, exact permissions and colon-terminated namespace grants. Provider and client names accept 1 through 128 ASCII letters, digits, underscores and hyphens. Empty grant lists confer no authority. Overlapping namespaces are rejected even for disabled providers. Version 1 supports no delegation.
5. Restart each protected service instance to activate the policy. To suspend a provider, set `enabled: false`. To reduce its privileges, remove the permission or namespace and restart. Preserve the stable provider ID associated with stored ownership records. Coordinate issuer migrations and client reassignment administratively. Keep previously assigned IDs reserved.

## Token profile and key rotation

The library accepts compact signed access tokens up to 8,192 ASCII characters. The only JOSE header members accepted are `typ` (case-insensitive `at+jwt`), `alg` (RS256) and `kid`. Nimbus verifies the signature before the library uses claims. Exact issuer and audience comparisons preserve case, path and trailing slash. REST accepts a string audience or an array of strings containing its expected audience. The MCP companion binds the same verifier to its separate resource URI and requires a singleton audience. Its additional machine identity constraints are described in [ADR 0023](adr/0023-mcp-resource-server.md). The MCP issuer must configure per-client, resource-specific default scopes for generic bootstrap. Exact signed operations intersect with enabled local permissions at ingress and dispatch. See [ADR 0025](adr/0025-mcp-machine-bootstrap.md) and the [MCP operating guide](semantic-discovery.md#combined-https-runtime). Machine subject and client use the same safe identifier alphabet as provider names. Optional `scope` is a space-separated string of exact ASCII permission names. Other grant formats require a future explicit issuer profile.

Integer NumericDates `iat` and `exp` are mandatory. Lifetime must be positive and at most 900 seconds. Configured skew applies to issuance and optional `nbf`. Expiration is a hard cutoff on both authentication and authorization. Explicit token typing and separate validation rules follow [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725) and draw on [RFC 9068](https://www.rfc-editor.org/rfc/rfc9068). This restricted profile does not implement every RFC 9068 requirement.

Publish a JWKS containing at most 32 distinct public RSA keys (2,048–4,096 bits). Each key requires a safe `kid`, `alg: RS256` and `use: sig`. If present, `key_ops` must specify only verification. The file limit is 65,536 bytes. Only bare public RSA parameters and this metadata are supported. Add the new key alongside the old, atomically replace the file on every node, allow 30 seconds for refresh, then switch the issuer's signer. Retire the old key after the last intended token expires. Handle compromise by replacing the file and restarting verifiers to invalidate already-issued Java contexts.

The first verification reads the local file. All clients share one synchronized cache per verifier. Every 30 seconds the next verification replaces the whole cache. Unknown key IDs cannot accelerate this. Missing, invalid, oversized or ambiguous sets yield an empty cache until the next interval. A removed key may still authenticate within its cached interval. Already authenticated principals remain bounded by token expiration. Authenticate each request afresh. Offline JWT validation cannot observe upstream account closure or individual token revocation. A stale but readable local mirror can keep reintroducing a retired key. Operators own freshness, distribution, incident response and clock synchronization.

Offline Maven builds need cached dependencies. Ontology loading resolves packaged resources offline. This JWT profile also performs no network retrieval. The issuer and any operator-run key distribution process have separate availability and TLS requirements. There is no discovery URL, redirect policy dependency or HTTP retrieval timeout within the verifier.

## Integration contract

```java
var server = ResourceServer.open(configFile);
var correlation = UUID.randomUUID();
var principal = server.authenticate(bearerToken, correlation);
var owner = new ResourceServer.Owned(ownerFromAuthoritativeLookup);
var provider = server.authorize(principal, ResourceServer.Operation.REVISE,
        stableResourceId, owner, correlation).orElseThrow(SecurityException::new);
```

Create one verifier per active installation. Pass its principal explicitly. Principals from another verifier or policy generation are rejected. There is no global current user or authorization-decision cache. Authentication retains only subject, client, scopes, expiry and verifier binding. The authorized provider is a separate result. Never accept it as an identity override in a header, RDF assertion or request parameter.

For human authorization, a production caller of `ResourceServer.open` must
install the current persistent account lookup before accepting requests.
Without it, human operation grants fail closed. The unified Server and the
transport-independent `RegistrationService.open` use the same binding procedure
before use; the unified Server completes it before opening its listener.
Machine-only callers need no human lookup.

| Operation | Exact local and token permission | Required storage fact |
| --- | --- | --- |
| CREATE | registration:submit | Absent.CONFIRMED |
| MODIFY, REVISE | registration:submit | Owned by mapped provider |
| READ_RECEIPT | registration:read | Receipt owned by mapped provider |
| READ_CONTEXT | registration:context:read | Resource owned by mapped provider |

For every resource-specific authorize call the target must match a configured namespace. Version 1 admits a conservative subset of absolute URNs. Compare exact ASCII spelling, including colon boundaries. Use a lowercase alphanumeric or hyphenated namespace identifier, followed by colon-separated alphanumeric, underscore or hyphen components. Percent escapes, path notation, query strings, fragments and alternate Unicode spellings are rejected. The adapter may reject RDF write targets outside this profile. It must preserve RDF identity without decoding, canonicalizing or substituting another URI. A revision needs the owner of the resource whose history it extends. An unresolved lookup returns a denial; only an authoritative absence may produce `Absent.CONFIRMED`.

The registration adapter calls the operation-level provider check before reading a submission. Context inspection requires the context grant. Receipt inspection also compares the stored issuer and owner. For submission, the adapter rejects blank nodes, derives affected identities from RDF subjects and predicate-specific object roles, then calls the resource-specific authorization method for each identity.

The Semantic Registry checks exact assignments, current provider grants and independent operator jurisdiction at the reviewed publication base. SHACL success, a Governance declaration and an accepted receipt cannot approve publication. Runtime Registry needs a separate instance identity. Discovery needs visibility decisions independent of ontology selection.

## Audit and transport

The default SLF4J audit logger emits named fields. The overload accepting a synchronous event consumer allows a service to route redacted records to its own sink. Consumers must be thread-safe. Records carry a UUID, timestamp, correlation where supplied, decision code and available verified identifiers. Resource identifiers appear only for authorized operations. Authentication failures omit claims entirely. Audit sink failures can fail the request. Default SLF4J delivery depends on the application's logging provider and configuration. Operators own retention, access, integrity, monitoring and durability.

The direct registration listener uses TLS 1.2 or 1.3. Its JWT trust configuration remains independent of the server key. [Secure deployment](platform-deployment.md)

Other production adapters must require HTTPS, validate peer certificates, bound requests and timeouts, rate-limit expensive work, and trust only explicitly configured reverse proxies. Never log the Authorization header, full token, credentials or sensitive RDF payloads. Treat bearer-token theft as replay until expiry. Sender constraints, mTLS, introspection and continuous revocation require additional controls.

## Dependency boundaries

| Consumer | Production dependencies relevant here |
| --- | --- |
| Security | Setup policy reader, SnakeYAML 2.7, SLF4J API 2.0.20, Nimbus JOSE + JWT 10.9.1 |
| Setup | Existing engine, YAML and Gson dependencies for installation |
| Engine | Native ontology, Jena ARQ/SHACL, SLF4J |
| Persistence | Setup and Jena TDB2 |
| Provider SDK | Standard Java TLS and HTTP, Gson and its annotation dependency |
| Ontology artifacts | Existing ontology relationships |

Nimbus is Apache-2.0 licensed. Its optional cryptographic providers are unnecessary for RS256 on Temurin. Security's setup dependency excludes the engine and Gson. The existing packaged setup CLI still uses its full dependencies. The [architecture decision and threat model](adr/0019-provider-security.md) describes the trust assumptions.

The [registration API](registration-api.md) binds each protected request to this verifier, its startup policy and the accepted installation.

Machine applications can use the Java Provider SDK with their existing credential source or a trusted HTTPS Client Credentials endpoint. The administrator supplies the provider mapping, local grants and exact source resource assignments before onboarding. The governed Registry derives jurisdiction for its confirmed compiler-generated publication subjects from that assigned source; routine registration does not require adding each generated IRI to the installation policy. [Provider integration guide](provider-sdk.md)

The [governed registry](semantic-registry.md) describes the HTTPS management launcher, operator grants, durable decisions and snapshot publication on this installation.

## Runtime Registry

Assign the signed scopes and local permissions `runtime:register`, `runtime:heartbeat`, `runtime:read` and `runtime:deregister` separately. Startup policy establishes namespace and exact assignments. Processes with the same credential share provider authority. [Runtime configuration and API](runtime-registry.md)

## Semantic Discovery

Discovery consumers use a separate exact-resource grant under the existing issuer. A client with provider credentials requires an explicit consumer grant to search. [Discovery configuration](semantic-discovery.md)

## Semantic reviewers

Under `security.authorization.reviewers`, the key is the signed machine client identifier at the configured issuer. Existing interactive reviewer grants in `human-reviewers`, keyed by signed subject, migrate once to the private account graph; subsequent human changes use persistent assignments. The local enabled flag and exact permission intersect with a live token scope. Read grants cover the proposal bytes, reviewer identities, evidence, and decision history for the complete jurisdiction. Assign this role only to principals entitled to that material. The following fragment grants machine inspection and approval for one directed revision.

```yaml
reviewers:
  independent:
    enabled: true
    permissions: ['mapping:review:read', 'mapping:review:approve']
    revisions:
      'urn:demo:first:map1':
        mapping: 'urn:demo:first:map'
        owner: first
        source: 'urn:demo:first:left'
        source-role: absent
        target: 'urn:demo:first:right'
        target-role: absent
        context: 'urn:demo:first:context'
        policy: 'urn:demo:first:reviewPolicy'
```

Each revision key identifies one exact jurisdiction. Both endpoint roles are required in configuration. Use `absent` only for an endpoint with no explicit role in the immutable proposal. Resource grants use exact URNs. Administrators assign ownership for the mapping, revision, context and both endpoints. Issuance excludes the proposing client or subject at its issuer and any client assigned to the owning provider. Distinct signed identities alone cannot prove organizational independence. A separate operator grant controls publication. Changes activate on restart. Review effectiveness rechecks local authority and policy. Upstream revocation of a previously issued JWT is not observed immediately.

The Local Administrator resolves a mapping revision from current enabled machine
reviewer assignments and current persistent human reviewer assignments. Exactly
one distinct jurisdiction must remain. Missing or competing assignments yield
the same confidential denial. Inspection binds the original published proposal
and verifies its owner, revision, endpoints, context, composition and policy.
The durable issuer, client and subject are `urn:karabakom:installation`,
`local-administrator` and `local-administrator`. Publication and effective
approval recheck the retained decision against the current jurisdiction, policy,
proposal binding and validity interval. A fresh session is required for operations
after restart. Eligible published decisions retain their original attribution.

### Discovery access to public review evidence

MCP checks each semantic operation against the verified client's OAuth scopes and enabled local consumer permissions. Provision `concepts:read` for installed ontology lookup and `describe:read` for direct current resource descriptions. Description also requires the applicable exact enterprise resource grants. The catalog is private to the verified consumer. [Exploration policy and visibility matrix](semantic-discovery.md#concept-lookup-and-current-resource-descriptions)

A consumer with signed and locally granted `discovery:read` may receive a public approval witness for an exact mapping revision. Configure `mapping-review-revisions` under that consumer with up to sixteen explicitly listed revision IRIs already included in `resources`. Grant the associated mapping, context, designations, endpoints, policy, public reviewer IRI and supporting evidence individually. The revision grant covers disclosure of a surviving approval identifier. Omission disables review projection. This grant confers no review-history inspection, review issuance, publication or provider invocation rights. Restart activates changed grants.

The optional `dependencies` list on a reviewer revision jurisdiction grants read access to exact definition and qualifier URNs for that mapping. Its limit is 64. Configure the same required resources on the publishing operator and on consumers allowed to see the approval. The registry checks those grants before returning protected definition lines or approval evidence. A jurisdiction without dependencies continues to support the original designation profile.

## Business authority attestations

The authority endpoints accept verified machine and configured human JWTs on the registry listener. Configure the exact operator permissions `registry:authority:read`, `registry:authority:issue`, `registry:authority:publish` and `registry:authority:invalidate` individually. Each operation also needs its signed scope. The jurisdiction includes the immutable assertion, its governed subject, actor, declared issuer, role, business scope, purpose, policy edition, evidence records and their identified references. Publication requires a principal independent of the issuing principal and original provider. The publisher rechecks the local mandate and validity. Consumers qualify an endorsement only under its original composition and active administrative policy.

POST to `/api/v1/registry/authority-attestations/inspect` with the assertion and registration receipt. Before first issuance, inspection returns the snapshot, composition and original digest. After issuance the projected history includes the original digest and composition. Supply these values with the expected current head and an idempotency key. Publication and invalidation also name the server-assigned attestation UUID. For a later invalidation use the current semantic head. The [packaged lifecycle](../tests/packaging/discovery/qualify.py) authenticates each request and exercises the unchanged consumer query.

## Private integration operations

The retained acquisition library checks integration:read or integration:write against both the signed scope and enabled local grant. It requires a verified principal bound to the installation audience and an explicit source assignment. Missing and foreign assignments yield RESOURCE_DENIED before lookup. ResourceServer emits correlated authorization events. Normalization uses local metadata only. Secure acquisition binds a provisioned bearer reference to the configured HTTPS destination and metadata GET operation, then resolves the secret after TLS verification and a fresh owner check. Secure acquisition (superseded design removed in AR.0.1)

## Identity Provider administration backend

The [Users and Roles administrative API](administrative-users-roles-api.md)
stores migrated compatibility grants separately from managed role jurisdictions.
Registry operations granted by a human role span the Registry. Direct grants,
machine identities, discovery and mapping reviews keep their own scopes. Local assignment inspection does not evaluate another
user's signed token. The Local Administrator uses its own live session for
Registry and Discovery dispatch.
Administrator mapping decisions require a unique current revision jurisdiction;
ALL supplies permission but no policy, ownership, proposal or dependency evidence.
Retained administrator decisions are evaluated against the current exact
configured jurisdiction. A historical review cannot itself keep a policy binding alive.

R1.10.A.1 adds Local Administrator-only configuration routes to the existing HTTPS administrative session boundary. The installed YAML remains the sole authoritative persistent policy and the running Resource Server retains the policy opened at startup. Save stages a version-bound YAML candidate; an offline activation command validates trusted local public keys, publishes YAML and reapplies the Setup lock. Issuer and audience replacement are rejected in this increment because existing machine identities, individual human grants and retained governance decisions require separate migration and requalification. No human grants are created automatically.

The discovery test uses a manually configured exact host and optional port allowlist under `administration.oidc-test-hosts`. DNS is resolved once for the socket and the original hostname is verified by TLS. Loopback and link-local targets and redirects are blocked. A passed metadata check cannot establish actual access-token acceptance, public client registration or PKCE compatibility. The existing production JWKS reader remains the only validator for explicitly provisioned local RSA RS256 signing keys; remote metadata never becomes trusted key material. The limited bootstrap import stages public-only keys for offline activation and rejects private, invalid, oversized or ambiguous sets.

## Confirming a registration

Open a proposal to confirm its entire revision, including associations on other pages. Page navigation is optional. Only the explicit confirmation in the dialog submits a decision. A manual correction requires a different authorized reviewer. Existing authority, predecessor, revision and digest checks remain in force.

## Reviewing an assisted registration

1. Open Registry → Approvals and select a pending revision. Check the origin, registration date, publication effect and any earlier rejection. Match source filters the authorized queue.
2. Use Complete proposal to inspect associations as needed. Expand a declaration and compare its description with the business definition. Treat an AI suggestion as a proposal. For example, discarded units cannot mean units that passed inspection. Check Compare changes where available and Validation results for the whole revision.
3. Reject an incorrect revision with a short reason safe to share with the provider. The provider corrects the declaration and resubmits. Confirm only a complete, correct proposal when independently authorized. Production assisted confirmation is unavailable. Reopen stale reviews and inspect the new revision. If the result is uncertain, consult the history before taking another action.
4. In Triage, let active qualification finish. Use How to resolve for business or service issues. Refer uncertain delivery to the Local Administrator without resending the request. Published Semantic View discloses only publication-authorized facts.
