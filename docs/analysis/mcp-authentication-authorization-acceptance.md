# Step 23.3. MCP authentication and authorization

**PASS on 3 December 2026** for the pre-registered machine-client profile under MCP 2026-07-28. Step 23.4 can consume the verified request principal. Its semantic tools remain a separate milestone.

## Implementation and trust boundary

The combined installation owns one Knowledge Store and one Runtime Registry. `McpApplication.main` selects the optional listener. `RegistrationHttp.start` calls the companion after constructing shared routes and before binding REST. `RegistrationService.verifier` supplies the verifier that authenticated REST requests use. `McpListener.start` binds a separate audience, requires usable verification keys and installs the admission filter before Jetty starts. A startup failure unwinds the owners. Omitting the MCP section disables the connector.

```mermaid
flowchart TD
    REST[REST HTTPS] --> R[ResourceServer]
    MCP[Jetty HTTPS] --> A[McpAdmission]
    A -->|exact configured resource| R
    R --> K[VerificationKeys]
    R --> G[ProviderPolicy consumer grants]
    A -->|verified principal in SDK context| SDK[SDK empty tool catalog]
    REST --> D[DiscoveryService]
    D --> G
    D --> S[Shared registry and store]
```

```mermaid
sequenceDiagram
    participant C as Machine client
    participant M as MCP listener
    participant I as External issuer
    C->>M: Protected POST
    M-->>C: 401 with Bearer challenge
    C->>M: GET path-specific metadata
    M-->>C: Resource, issuer, scopes and header method
    C->>I: Fetch authorization server metadata
    C->>I: Client credentials, scope and resource
    I-->>C: Signed access token
    C->>M: POST with bearer token
    M->>M: Verify signature, identity, audience, scope and local grant
    M-->>C: SDK discovery or empty tool list
```

### Protocol responsibilities

The HTTP resource server publishes protected resource metadata naming its trusted issuer and validates bearer tokens for its own resource on each request. It advertises the metadata URL and required scope in the challenge. Scope guidance supports least-privilege retries. Clients discover the issuer's endpoints, authenticate to the issuer, request the resource indicator, handle challenges and protect credentials. Issuance, client registration, consent and authentication of clients belong to the external AS. The test issuer implements the machine exchange only. Client ID Metadata Documents, dynamic registration, interactive login, token introspection and legacy transports have no production endpoint here. [MCP authorization](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization) / [MCP transports](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports) / [Resource metadata](https://www.rfc-editor.org/rfc/rfc9728) / [AS metadata](https://www.rfc-editor.org/rfc/rfc8414) / [Resource indicators](https://www.rfc-editor.org/rfc/rfc8707)

The administrator provides `karabakom.mcp.resource-uri`. It must have an HTTPS scheme, valid host, literal configured endpoint path and no credentials, query or fragment. The exact configured identifier supplies both the audience and metadata resource. The well-known path inserts `/.well-known/oauth-protected-resource` before the endpoint path. Its document contains only `resource`, `authorization_servers`, `scopes_supported` and `bearer_methods_supported`. Proxy operators must preserve the configured authority and authenticate backend TLS. Forwarded headers, client parameters and JWT content cannot select an audience, issuer or key source. [Deployment example](../semantic-discovery.md#combined-https-runtime)

### Verified identity and authorization

`ResourceServer.MachineResource.authenticate` uses the foundation's Nimbus signature and claim checks. MCP accepts compact RS256 JWS, exactly the typ/alg/kid header members, a safe key ID, case-insensitive at+jwt type, a pinned HTTPS issuer and exactly one audience (string or singleton array). REST retains membership semantics. The two configured audiences must differ. Require integer iat and exp, expiry strictly after issue and now, a maximum 900-second lifetime and configured clock skew for future iat/nbf. An issuer-attested gty=client_credentials identifies the deployment convention. The subject and client_id must be equal safe machine identifiers. Optional azp must match and scp is rejected. Scope uses the foundation's space-delimited ASCII string format. This issuer-specific profile uses RFC 9068 conventions but neither requires jti nor accepts the entire RFC 9068 token population. User delegation needs a separately defined identity profile. [JWT access-token profile](https://www.rfc-editor.org/rfc/rfc9068)

An installation trusts one issuer. It maps the verified client to an explicitly provisioned enabled consumer in that issuer's policy. Treat issuer replacement as reprovisioning. `McpAdmission.authorize` checks the exact signed scope and calls `ResourceServer.discoveryGrant` on each request. Provider, operator and governance grants are independent. There is no wildcard, prefix or implied scope relationship. The local authorization snapshot changes on restart. The request attribute lives only during dispatch. The SDK context extractor copies the immutable verifier-bound principal. No bearer credential enters a semantic object. Future tools must pass this principal to the existing DiscoveryService, which rechecks the grant and resource visibility. Catalog admission conveys no right to invoke a provider.

### Keys, audit and operating limits

`VerificationKeys` reads a regular local JWKS with no symlink following. It admits up to 32 RS256 signature keys of 2,048 to 4,096 bits in a file of at most 65,536 bytes. Refresh occurs on demand at 30-second intervals. Unknown key IDs cannot trigger immediate reloads. A failed refresh discards cached authority until another successful refresh. Publish an overlapping key set atomically, allow for cache refresh, switch signers, then retire the previous key after token expiry. The deployment owns key provenance, filesystem protection and rotation. No remote JWKS fetch or outbound discovery occurs.

The existing synchronous audit sink receives server-generated correlation IDs and fixed decision codes. Verified client and issuer identifiers associate success, audience/issuer failures, unknown consumers, scope and grant denials, rate limiting and key-source state with decisions where identity is available. Invalid tokens contribute no identity. Startup configuration errors are redacted. A failing sink cannot authorize a request. Sink delivery, retention and monitoring depend on deployment. The packaged check inspects captured process logs for decision codes, test secrets, tokens and a malformed-header marker.

| Control | Single-JVM policy |
|---|---|
| Transport | TLS 1.2/1.3, explicit authority, exact same-origin if supplied, no trusted forwarded headers. Exact REQUEST dispatch only. |
| Admission | 32 connections, worker pool up to 24, eight simultaneous admitted dispatches. A single fixed-window counter admits 240 requests/minute including metadata. Each locally authorized consumer can issue 30/minute. State is bounded by the local grant set. |
| Input | 12,288 bytes aggregate request headers, 8,199 characters for Authorization, 8,192 for a compact token. SDK enforces the configured body limit during reading. Default 65,536 bytes, maximum 1 MiB. Connector idle deadline and minimum read/write rates of 1,024 bytes/second bound transfer. |
| Output | Synchronous JSON catalog with a 65,536-byte UTF-8 response cap before commit. HTTP private/no-store. Discovery and tool pages carry zero TTL and private protocol cache scope. |
| Methods and media | Public metadata GET, protected protocol POST. JSON request content. The synchronous profile accepts unweighted Accept ranges permitting JSON. |

### HTTP results

| Condition | Result |
|---|---|
| Missing token | 401 Bearer with resource_metadata and scope |
| Invalid signature, time, type, issuer, key ID or audience | 401 with invalid_token |
| Malformed or repeated bearer header | 400 with invalid_request. Container header overflow may produce 431. |
| Query parameters | 400 before dispatch |
| Missing exact signed discovery scope | 403 with insufficient_scope and discovery:read |
| Unknown, disabled or locally unauthorized consumer | 403 without scope escalation guidance |
| Invalid Host, Origin or route | 421, 403 or 404 respectively. Jetty may reject malformed requests earlier. |
| Unsupported method, media or response representation | 405 with Allow, 415 or 406 |
| Oversized body, capacity or rate limit | 413 or 429 |
| Trusted keys unavailable after refresh, internal admission failure or oversized response | Controlled 503 |
| Malformed RPC or unsupported protocol operation | SDK JSON-RPC error after authorization |

The error distinctions follow the Bearer framework and the selected MCP authorization profile. Production registers the SDK tools feature with an empty repository. No diagnostic tool, provider capability, semantic search or ontology exploration appears. [Bearer usage](https://www.rfc-editor.org/rfc/rfc6750)

## Verification

Standard qualification extended the clean reactor with focused cryptographic, concurrent admission and packaged HTTPS checks. The foundation test identities were retained. In `gateAndCleanup`, the prior unconditional 403 expectation now checks a missing-token 401 across restart, TLS and port contention. In the first focused run an unquoted question mark caused the YAML fixture to fail in parsing before URI validation. Quoting the URI made the case exercise the intended validation.

| Check | Evidence and result |
|---|---|
| Security Foundation | PASS. `ResourceServerTest` exercised real signatures, unsigned and incorrectly typed tokens, signing algorithms, wrong issuer and key, rotation, invalid key material, time bounds, missing claims, scope representations, issuer isolation, restart revocation and log redaction. Route tests reject conflicting machine claims, foreign and multi-resource audiences and an unavailable key source. |
| Admission and transport | PASS. `McpFoundationTest` exercised HTTPS, plaintext rejection, lifecycle, configuration rejection, exact request context, unsupported methods and malformed RPC. Eight concurrent authenticated requests from two provisioned consumers retained their distinct identities, a ninth request received 429, and the next anonymous request received 401. |
| Reactor and compatibility | PASS. Temurin 27.0.1.0.2+1, offline Maven clean verify and runtime dependency tree. Final Surefire XML contains 665 distinct tests, all 662 historical identities, zero failures, errors or skips. Three additions cover the route-specific machine profile, key outage and concurrent consumer isolation. The complete run includes REST registration, Security Foundation, registry, runtime and semantic discovery suites. |
| Dependency convergence and security | PASS. Enforcer convergence passed. All 65 packaged dependency filenames match the baseline. All 55 external runtime jars are byte-identical. Ten local project jars complete the inventory. No new framework, POM change or third-party prerelease in this step. Jetty 12.1.15, Nimbus 10.9.1, MCP 2.2.0, Reactor 3.9.0 GA and Jackson BOM 3.2.4 retained. A fresh OSV Maven batch query for the 55 matching coordinates on 3 December 2026 returned 55 empty results. Coverage excludes undisclosed defects, bundled internals, OS, JVM, build tools and deployment configuration. |
| Ownership and maintenance | PASS. Reviewed `RegistrationHttp.start`, `RegistrationService.open/attach`, `DiscoveryHttp.routes`, `McpApplication.main` and `McpListener.start`. Jetty receives only the shared verifier and TLS identity. The unconditional gate was removed and the historical packaged credential fixture was replaced by a client with independent token acquisition. |
| Independent packaged HTTPS | PASS on clean jars. An anonymous request to /catalog/mcp received the challenge. The client parsed it, fetched path-specific metadata and external RFC 8414 metadata, exchanged client credentials with the resource indicator, and successfully retried server discovery and tool listing. The list was empty. Calling an unregistered tool returned SDK error -32602. REST-only, MCP-only on REST, provider-only, self-asserted and prefix-like scope cases were denied. Log assertions verified redaction. Oversized headers and bodies, conflicting headers, bad Host/Origin, unacceptable media, malformed JSON, client rate limit and key-source outage all produced controlled responses. The harness also exercised enabled and default-disabled startup, failed credentials, occupied port recovery, store reopen and clean shutdown. |
| Historical composition, recovery and semantic parity | NOT_APPLICABLE to this adapter boundary. The 349 ontology files outside build outputs and all three Step 22.8.2 historical reports matched their entry hashes. No tool implementation or semantic contract change. |

The initial focused package passed the independent HTTPS client. Independent review identified a missing Accept check and startup configuration auditing before the verifier existed. The final implementation rejects incompatible response representations, emits a redacted startup event, and distinguishes unknown keys from loss of trust material. Source review traced the exact route and dispatcher checks and verified that the SDK header decoder only propagates MCP name and parameter headers. The adapter never requests provider credentials or sends tokens downstream. [MCP security considerations](https://modelcontextprotocol.io/specification/2026-07-28/basic/security_best_practices)

### Reproduction and identities

Run `mvn -o -B -ntp clean verify dependency:tree -Dscope=runtime` with the qualified Java 27 JDK and populated Maven cache. Then run `python -B tests/packaging/verify-mcp.py` with the same JAVA_HOME and Python cryptography installed. The independent Python client uses standard HTTPS and JSON, a disposable HTTPS issuer with fixed client registrations, and client-secret authentication at the test token endpoint. Locally signed unit-test tokens separately exercise verifier checks. Neither case establishes compatibility with all third-party clients or commercial issuers.

| Evidence | SHA-256 |
|---|---|
| Final reactor and dependency log | `1f741b36e5e7f54b15a86ced6b6aed43c6c2417745c7f06cec36a880afcb18d5` |
| Packaged outer application jar | `1fa28884c813caf7d636edf597933a2360987ba82e94d95d3993a75b1c67eb5c` |
| Independent client and test issuer script | `50dda01756213204b1438fc94306454fea979e850535378b49909d1f818d8578` |
| Final packaged qualification log | `08c8d32fc66c66fadb0a02c3b4d25d6fe89d457e3b6b57fd7033ae6ceb6e7b2e` |
| OSV result with queried coordinates | `0199170c99bbf536297d39e3b45a395797b2537408e9d7dd38bd8e96cc4a5ce7` |
| Main checkout raw Git index, at entry and final inspection | `a665fdeb316a9861940c16ea8492e3dd0877702a2a394c629c3628ab2bcdd1ab` |

Only the main checkout index was used. Git inspection disabled optional locks, index auto-refresh, filesystem monitoring and the untracked cache and enabled long paths. All three historical report hashes matched the [previously recorded fingerprints](mcp-architecture-and-protocol-design.md). No staging, commit or branch operation took place.

### Changed paths

The production changes affect `McpPolicy`, `RegistrationHttp`, `RegistrationService`, `ResourceServer`, `VerificationKeys`, `McpApplication`, `McpListener` and the new `McpAdmission` filter. Tests changed in `ResourceServerTest`, `McpFoundationTest`, `tests/packaging/McpFoundationCheck.java` and [the independent packaged harness](../../tests/packaging/verify-mcp.py). Documentation changed in the [architecture design](mcp-architecture-and-protocol-design.md), [discovery operating guide](../semantic-discovery.md) and [security guide](../provider-security.md). New documents are this record and [ADR 0023](../adr/0023-mcp-resource-server.md).
