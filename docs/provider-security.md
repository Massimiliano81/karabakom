# Provider security

`libraries/karabakom-security` is a Java Resource Server library for services accepting machine identities from an external OAuth issuer. Setup continues to load installations without security configuration. Protected consumers call `ResourceServer.open(pathToYaml)` during startup and treat configuration failure as fatal.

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

The library accepts compact signed access tokens up to 8,192 ASCII characters. The only JOSE header members accepted are `typ` (case-insensitive `at+jwt`), `alg` (RS256) and `kid`. Nimbus verifies the signature before the library uses claims. Exact issuer and audience comparisons preserve case, path and trailing slash. A string audience or an array of strings containing the expected audience is accepted. Machine subject and client use the same safe identifier alphabet as provider names. Optional `scope` is a space-separated string of exact ASCII permission names. Other grant formats require a future explicit issuer profile.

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

| Operation | Exact local and token permission | Required storage fact |
| --- | --- | --- |
| CREATE | registration:submit | Absent.CONFIRMED |
| MODIFY, REVISE | registration:submit | Owned by mapped provider |
| READ_RECEIPT | registration:read | Receipt owned by mapped provider |
| READ_CONTEXT | registration:context:read | Resource owned by mapped provider |

For every resource-specific authorize call the target must match a configured namespace. Version 1 admits a conservative subset of absolute URNs. Compare exact ASCII spelling, including colon boundaries. Use a lowercase alphanumeric or hyphenated namespace identifier, followed by colon-separated alphanumeric, underscore or hyphen components. Percent escapes, path notation, query strings, fragments and alternate Unicode spellings are rejected. The adapter may reject RDF write targets outside this profile. It must preserve RDF identity without decoding, canonicalizing or substituting another URI. A revision needs the owner of the resource whose history it extends. An unresolved lookup returns a denial; only an authoritative absence may produce `Absent.CONFIRMED`.

The registration adapter calls the operation-level provider check before reading a submission. Context inspection requires the context grant. Receipt inspection also compares the stored issuer and owner. For submission, the adapter rejects blank nodes, derives affected identities from RDF subjects and predicate-specific object roles, then calls the resource-specific authorization method for each identity.

The Semantic Registry checks exact assignments, current provider grants and independent operator jurisdiction at the reviewed publication base. SHACL success, a Governance declaration and an accepted receipt cannot approve publication. Runtime Registry needs a separate instance identity. Discovery needs visibility decisions independent of ontology selection. Studio human login and administrator roles need their own identity profile.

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

Machine applications can use the Java Provider SDK with their existing credential source or a trusted HTTPS Client Credentials endpoint. The administrator supplies the provider mapping, local grants and exact resource assignments before onboarding. [Provider integration guide](provider-sdk.md)

The [governed registry](semantic-registry.md) describes the HTTPS management launcher, operator grants, durable decisions and snapshot publication on this installation.
