# Step 23.4 acceptance for native MCP semantic discovery

**Standard qualification, 3 December 2026.** The combined installation exposes one production tool, `semantic_search`. It searches the same authorized published descriptions as REST. A Python client exercised the packaged Java application over trusted HTTPS and compared complete search projections through both protocol adapters. The representative matrix below identifies the installations, changing state and limits of this evidence.

## Implementation and trust boundary

```mermaid
flowchart TD
    REST[REST discovery POST] --> R[REST bearer and route policy]
    MCP[MCP tools/call] --> M[McpAdmission and verified SDK context]
    M --> T[SemanticSearch and SDK schema validation]
    R --> S[RegistrationHttp boundedSearch]
    T --> S
    S --> H[Shared DiscoveryHttp.search and parse]
    H --> D[DiscoveryService.search]
    D --> G[Consumer grants and authorized published projection]
    D --> K[Installation Knowledge Store]
    D --> L[Live Runtime Registry]
    H --> J[Authorized discovery response]
    J --> RESTJSON[REST JSON]
    J --> MCPJSON[MCP structuredContent and equivalent text]
```

`McpApplication.main` passes `DiscoveryHttp.routes(installation)` to `RegistrationHttp.startDiscovery`. Bootstrap constructs the verifier and application routes once. It supplies a narrow `DiscoverySearch` callback to the companion. `RegistrationHttp.companionSearch` enters the shared rate and concurrency controls. Both routes use `boundedSearch`, the installed `DiscoveryHttp.search`, its strict parser, the same `DiscoveryService.search` instance and the same JSON projection. Publication, mapping review, semantic and contract matching, authority decisions, lease lookup, revision checks and ordering remain in the existing application. The MCP module is the outer dependency. Its POM packages one schema resource. No MCP, Jetty or Servlet types enter the discovery engine. No internal HTTP call or second dataset, semantic registry or lease store is involved.

The Step 23.3 machine profile remains in force. The verifier checks the configured issuer, locally provisioned JWKS, short-lived RS256 `at+jwt`, singleton canonical MCP audience, `gty=client_credentials`, matching `sub` and `client_id`, exact scope membership and an enabled local consumer grant. REST and MCP receive distinct tokens for the same provisioned identity. After admission the synchronous SDK context contains only the verified principal and a server-generated correlation UUID. `DiscoveryService.search` calls `discoveryGrant(caller, request.includeUnavailable(), correlation)` before querying authorized resources. Grant changes activate on restart. Each search reads the current published head and lease observations. Successful search confers no provider invocation rights. [Resource Server decision](../adr/0023-mcp-resource-server.md)

## Catalog and contracts

`McpListener.start` installs the modern SDK `ToolsFeature` for MCP 2026-07-28. Listing the fixed repository returns one definition titled **Search enterprise capabilities**. Its read-only and closed-world annotations reflect access to published installation data and local leases. Destructive and idempotent annotations apply to tools that can write and are omitted. Changes in publication, authorization, effective time or leases can change later results. The description identifies structured requirements, authorized outcomes and the boundary with natural-language interpretation, provider execution and customer data. Provider descriptions are returned as inert catalog data. [MCP tool specification](https://modelcontextprotocol.io/specification/2026-07-28/server/tools) and [annotation definitions](https://modelcontextprotocol.io/specification/2026-07-28/schema)

| Published schema | Contract |
| --- | --- |
| `inputSchema` | `Search` is a closed object requiring the 64-character composition identity and a capability URN or nonempty outputs. Optional inputs, outputs, required output class, capability mapping pins, purpose, policy and authority requirements, protocol filters and preference, catalog flags and result limit retain REST semantics. `Field` describes exact semantic identifiers, offered input classes, time, unit, grouped collection and member demands, schema, dataset, grain, duration and mapping references. Omitted arrays are empty, catalog flags default to false and the default result limit is 16. The application enforces the combined criterion budget and validates cross-field constraints. |
| `outputSchema` | `Response` requires `composition`, `snapshot`, `evaluatedAt`, `compatible`, `conditional`, `rejected` and `truncated`. Each category preserves the application's ordered candidate projections, including available contract evidence, conditions, mappings, authority witnesses, revisions, binding visibility and availability. Optional material is disclosed only as authorized by the shared projection. |
| Wire adaptation | `SearchSchemas.bundle` follows named local components of the packaged OpenAPI document into JSON Schema `$defs`, preserving constraints alongside references. The SDK validates arguments, invokes the shared strict parser and validates successful output. The original authorized Gson JSON becomes one text block. Parsing that same JSON supplies `structuredContent`. The client independently checks both schemas and parses the text back to the complete structured value. |

The OpenAPI maintenance aligns semantic-reference grammar and lengths, grouped-field combinations, numeric ceilings and the documented total criterion budget with the existing parser. The condition and finding vectors are bounded by the service workload and serialized explanation budget. A separate 80-element schema ceiling could reject valid grouped or mapped evidence. No semantic fields, defaults or matching rules changed. [Complete input and output definitions](../discovery-v1.yaml)

## Admission, operational limits and errors

HTTPS, exact configured authority/path, Origin, method, bearer header limits and per-request authorization precede dispatch. The outer filter enforces the configured body limit even for streamed requests, accepts UTF-8 JSON, rejects content encoding, and validates the bytes before the SDK decodes them. Jackson rejects duplicate keys, trailing tokens and excessive nesting. No consumer, grant, free-text query or raw RDF field is accepted. Integers and enums pass through the shared parser after SDK validation.

| Condition | Client observation |
| --- | --- |
| Missing token or wrong audience | HTTP 401 with the configured Bearer challenge and resource metadata URI. |
| Insufficient scope or missing local grant | HTTP 403. Only scope denial carries the insufficient-scope challenge. |
| Wrong route, Host, Origin, method or media | Exact path required. The connector or filter rejects the request before search. Examples include 404 for aliases, 421 for a mismatching Host, 403 for Origin, 405 for method, 406 for an unacceptable representation and 415 for an unsupported encoding. |
| Oversized entity, exhausted transport slots or rate, unavailable security infrastructure | HTTP 413, 429 or 503 respectively. Malformed UTF-8 is HTTP 400. Malformed JSON reaches the SDK parse-error path, HTTP 400 with JSON-RPC code `-32700`. |
| Unknown tool or malformed protocol request | SDK JSON-RPC error. An unknown tool yields `-32602`. A tool execution result is unavailable. |
| Invalid tool schema | Tool result with `isError: true`, a fixed `Invalid arguments: SCHEMA_MISMATCH` diagnostic and no structured search data. |
| Invalid semantic arguments | Tool error with an allowlisted code, such as `INVALID_REFERENCE`, `UNSUPPORTED_CRITERION`, `AGGREGATION_DURATION_UNSUPPORTED`, `MALFORMED_REQUEST` or `INVALID_REQUIREMENT`. |
| Semantic policy or workload denial | Tool error with `RESOURCE_DENIED`, `RATE_LIMITED`, `BODY_TOO_LARGE` or `DISCOVERY_LIMIT`. Head or composition changes, deadlines and operational failure map to `STALE_SNAPSHOT`, `COMPOSITION_MISMATCH`, `DISCOVERY_TIMEOUT` or `DISCOVERY_UNAVAILABLE` as applicable. Unexpected execution exceptions are redacted. |
| No matching authorized candidates | Successful result with three empty arrays and the evaluated snapshot. |

The existing MCP ceilings are 8 concurrent admissions, 240 arrivals/minute globally and 30/minute per verified consumer in one JVM. Both transports also share the registration workload counter, 10 discovery admissions/minute and the discovery semaphore. Installation maxima are 16 KiB of discovery arguments, 16 combined criteria, 256 candidate probes, 32 results, 64 KiB of explanation JSON, 2 in-flight searches and a 5-second cooperative deadline. REST counts raw discovery body bytes. MCP independently bounds the raw protocol envelope and the reserialized arguments. The tool response allows 256 KiB for structured JSON, escaped text and SDK metadata. Other protocol responses allow 64 KiB. Excess returns a controlled 503 without a partial body. Contractual result limiting is visible through `truncated`. Catalog cache lifetime is zero and private. HTTP responses use `private, no-store`. [Operating configuration](../semantic-discovery.md)

Audit uses the existing security logger. Transport authentication, the discovery grant check and tool completion carry the same correlation UUID. The tool records the verified client, fixed operation and outcome. SDK schema errors occur before the tool executes. A completion event describes the application decision, which precedes outer serialization and network delivery. The handler logs neither arguments, result bodies, exception messages nor bearer material. Deployment owns retention and sink availability.

## Parity method and representative results

The independent client obtains route-specific credentials for one effective consumer and sends the same formal request to both live adapters. It compares all JSON fields and ordered arrays, including snapshot and composition, contractual truncation, omissions, exact pins and evidence. Only the transport envelope and the separately sampled `evaluatedAt` instant are excluded from semantic equality. The client checks the timestamps. Fixture publication and lease changes occur between comparison pairs. Supplemental authority and duration checks hold the same head and stable grants for each pair. The fixtures do not freeze production time or manufacture responses.

| Installed composition or fixture | Observations through both adapters |
| --- | --- |
| Native | Four conditional catalog candidates in the same order, three for the narrower grant. With no live lease the operational search was empty. Separate REST, MCP and A2A preferences put the corresponding binding first and set `truncated` at a one-result budget. Ten alternating searches exhausted the shared minute budget. A later retry succeeded. |
| Manufacturing | A pinned temperature contract matched the declared `asset/SoftwareSystem` and its superclass `asset/DigitalAsset`. Incompatible `asset/Application` produced an empty result. Both adapters returned identical classifications and explanations. |
| Banking | Correct input/output and historical dataset, schema and element pins yielded one compatible and one rejected row. The restricted consumer saw no protected schema element. Changing the grain yielded two rejected rows. |
| Insurance | Registering a genuine runtime lease made one operational candidate visible. The same search after lease expiry was empty. |
| Cross-domain | Four ordered conditional candidates, a missing capability with zero results, and five rows for the unbound catalog query. Simultaneous tool calls by the full and restricted consumer returned four and three rows respectively. No restricted binding appeared in the narrower projection. |
| Governed banking archive | Four-member grouped contract and historical reference yielded one compatible candidate. Incompatible grain, revoked review and pending approval remained conditional. Separate reviewer issue/publication made the pinned mapping and its approval UUID visible. Review revocation removed compatibility. Separately publishing and withdrawing an offering changed the visible offering count from one to two and back to one at distinct heads. |
| Duration edition | Pending provider publication was invisible. `PT60M` yielded one compatible, one conditional and two rejected rows. Grouped `PT30M` yielded one compatible row. Matching included historical schema and exact elapsed duration. |
| Authority | Declaration-only and pending attestations produced four conditional rows. Independent issue and publication qualified `urn:demo:A:authority` with its exact evidence and publication. One compatible and three conditional rows were returned. |

The five installation profiles load their real selected ontology compositions and use the same synthetic factory offerings to distinguish adapter behavior from domain content. The governed archive supplies additional banking-specific grouped and mapping evidence. The archived N-Quads SHA-256 was `88b4529a1121603cc413ed5c2722a03a06b07077eb3f995509a9877b268fdb4c`. Tests restore it to a disposable store and retain the policy identity that binds its review history. Historical evidence files are read-only.

## Independent client, packaged runtime and wire examples

The Python fixture uses HTTPS and JSON independently of the Java SDK. On the combined native installation it received 401, parsed the Bearer challenge, retrieved path-specific Protected Resource Metadata, validated issuer metadata and used client credentials with the resource indicator. It authenticated `server/discover`, `tools/list` and `tools/call`, validated both advertised JSON Schemas with a Draft 2020-12 validator, and compared the result with authenticated REST. A separate resource token for the same client exercised REST. On that same installation it also verified empty search, wrong audience, provider-only denial and attempted consumer override. The external test issuer uses a disposable TLS identity, signing key and registered clients. Supplemental authority and duration tokens are locally signed fixtures. The archived mapping test retains its original issuer identifier for policy-digest continuity. These supplemental cases establish semantic behavior. The fresh native flow supplies OAuth acquisition evidence.

The launcher exercised MCP disabled by default with REST available, secured startup, independent TLS trust, controlled startup failure, and both sockets closing at shutdown. The implementation uses one Knowledge Store owner and one live Runtime Registry. Reading a lease registered over REST and later observing its expiry over both protocols exercises this shared ownership directly. No production provider endpoint was invoked. [Packaged verifier](../../tests/packaging/verify-mcp.py)

**Captured native examples.** For authenticated `tools/list`, the sole entry was `semantic_search`, with `readOnlyHint=true`, `openWorldHint=false` and the input and output contracts above. The client issued this valid protocol request (HTTP headers omitted).

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "method": "tools/call",
  "params": {
    "_meta": {
      "io.modelcontextprotocol/protocolVersion": "2026-07-28",
      "io.modelcontextprotocol/clientInfo": {
        "name": "independent-python",
        "version": "1"
      },
      "io.modelcontextprotocol/clientCapabilities": {}
    },
    "name": "semantic_search",
    "arguments": {
      "composition": "6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4",
      "capability": "urn:fixture:factory:temperature",
      "includeUnavailable": true,
      "preferredProtocol": "MCP",
      "maxResults": 1
    }
  }
}
```

Selected fields of the **observed** conditional candidate follow. The independent assertion compared the entire result, including the omitted explanation and binding fields. The one-result budget set `truncated` to true.

```json
{
  "provider": "historian",
  "capability": "urn:fixture:factory:temperature",
  "offering": "urn:fixture:factory:historian:Offer1",
  "contract": "urn:fixture:factory:meanContract1",
  "binding": "urn:fixture:factory:historian:Binding1",
  "availability": "NO_ACTIVE_INSTANCE",
  "outcome": "CONDITIONAL"
}
```

With only `composition` and `capability` and no active lease, the complete observed `structuredContent` was

```json
{
  "composition": "6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4",
  "snapshot": "da510957-7133-4cb4-9c7c-787e8dff24ad",
  "evaluatedAt": "2026-12-03T14:50:45.804067900Z",
  "conditional": [],
  "truncated": false,
  "compatible": [],
  "rejected": []
}
```

For a negative example, the TLS test supplied an additional `consumer` property alongside valid search arguments. The tool returned the redacted schema-mismatch result without calling discovery. Sending `tools/call` without Authorization returned HTTP 401 with a Bearer challenge pointing to the configured path-specific metadata. Sending a REST-audience token there produced 401 `invalid_token`. A provider-only principal with a resource-correct token received HTTP 403. These examples describe exercised outcomes and omit credentials and ephemeral ports.

## Regression, independent review and dependency evidence

| Check | Result |
| --- | --- |
| Clean regression and runtime dependency tree | Temurin 27.0.1.0.2+1, 668 passing, 0 failures, 0 errors, 0 skips. All 665 previous Surefire class/name identities retained. The three additions are `combinedFieldBudgetIncludesBothDirections`, `toolDispatchPreservesIdentityAndStrictJson` and `responseBudgetCountsSerializedUtf8BeforeCommit`. Packaged Python scenarios are separate from that count. |
| Focused corrections and review | Independent review identified a difference in the SDK's decoding of malformed bytes and alternative charsets. After the clean reactor, the bounded UTF-8 correction was verified with the affected Maven module and dependencies, all six MCP transport tests, and the final packaged profiles. Tests cover UTF-16 rejection, malformed UTF-8, strict duplicate keys, identity isolation, redacted failure, slot release and UTF-8 response limits above and below both ceilings. The synchronous concurrency test releases its fixture server after assertions. |
| Security and audit | Unauthenticated and wrong-audience calls, insufficient scope, provider-only identity, oversized input and headers, bad method, Host, Origin and content negotiation, rate denial and attempted identity override exercised. The banking audit check linked successful searches from two consumers and a composition mismatch to earlier grant decisions by verified client and UUID. No sampled token, client secret, fixture payload or forged identity marker appeared in the checked events. |
| Packaged dependencies | 65 dependency filenames matched Step 23.3. All 55 external runtime JARs were byte-identical. The other ten are local project artifacts. Enforcer dependency convergence passed. Retained Jetty 12.1.15, Nimbus 10.9.1, MCP SDK 2.2.0, Reactor 3.9.0 GA, Jackson BOM 3.2.4 and Jena 6.3.0. The stable third-party and licensing decisions carry forward. |
| Vulnerability check | A fresh OSV Maven batch query returned no matches for the exact 55 external coordinates. The scan covers known coordinate-level advisories. It does not assess undisclosed defects, bundled internals, the OS, JDK, build tools or deployment. |
| Historical evidence and staging | The 349 ontology files and the three Step 22.8.2 acceptance reports matched the accepted SHA-256 manifest at entry and close. The sole raw Git index had the same fingerprint before and after read-only inspection. No commit, staging, ontology or metamodel edits. |

To reproduce with the qualified Java 27 JDK, a populated Maven cache, Python `cryptography` and `jsonschema`, run from the repository root:

```sh
mvn -o -B -ntp clean verify dependency:tree -Dscope=runtime
python -B tests/packaging/verify-mcp.py
python -B tests/packaging/verify-mcp.py --mapping-fixture "$STEP22_BANKING_FIXTURE"
python -B tests/packaging/discovery/mcp_parity.py
```

The optional argument names the directory holding the retained banking archive and its matching configuration and lock. The reported run included it. No full historical composition, recovery or production-readiness harness was repeated.

### Verification fingerprints

| Evidence | SHA-256 |
| --- | --- |
| Clean reactor and dependency tree | `8c314d82c59aee630d287798c52d9e22100c69b86f79edd3106250be8c3eb2f0` |
| Post-review focused Java verification | `1bb5d8d0838c0ee8202926409ac4af43cb0008211df9f0b905e4d15fa6c659f9` |
| Qualified MCP application JAR | `f28072f2448a74be085aabaa8ba8730486d580e43c474f2509cf08bae534b898` |
| Native protected-client flow | `57bfc3355832da0c9fb9bbc8f2bc0ecce024f097b698de844e22618e38e927f0` |
| Banking parity and correlated audit | `69277feeb784cdd34f23f1a6a3b7f680c4189914de3481b16e3b9a60948729bb` |
| Mapping publication, revocation and offering withdrawal | `00a76597334a1b4b52f565c5642c640c1760d5607c016146194700d25b0f852f` |
| Duration and authority parity | `ed77f094b57f0b6e84c8ed588475f0b02aa23a42e59d444dbae4b3e9b5f074a5` |
| OSV coordinate/result pairs | `0199170c99bbf536297d39e3b45a395797b2537408e9d7dd38bd8e96cc4a5ce7` |
| Entry protected-file manifest | `116d2ddd080d475eee5ee06c8b8bf552ef9496fa745f169a94ba131c6518d48f` |
| Raw Git index at entry and close | `75b5461b96daa09fa66fba091e7e6eaae4ee7c38c8c9f886be7a0f629217344f` |

## Change inventory and assessment

- Production changes are confined to `RegistrationHttp.java`, MCP `McpApplication.java`, `McpListener.java`, `McpAdmission.java`, the MCP module POM, and the new `SearchSchemas.java` and `SemanticSearch.java`. The existing registration startup API remains available. Static search registration supersedes the empty catalog.
- Verification changes cover `DiscoveryRequestTest.java`, `McpFoundationTest.java`, `DiscoveryCatalogCheck.java`, `ProofCredentials.java`, `verify-mcp.py`, the existing discovery `qualify.py` and the new `mcp_parity.py`. The bounded parity branch reuses the established admission, publication and governance fixtures.
- Current documentation changes are this report, the [OpenAPI contract](../discovery-v1.yaml), [operator guide](../semantic-discovery.md) and [MCP design update](mcp-architecture-and-protocol-design.md). The existing hosting and Resource Server ADRs cover the implementation. ADR 0023 now dates its empty-catalog observation. Historical acceptance reports retain their original findings.

**PASS for Step 23.4.** The qualified surfaces enforce transport and application authorization on every search. The matrix found no unauthorized operational access, application-level authorization bypass, cross-consumer disclosure or semantic discrepancy. The production catalog contains only `semantic_search`. Search handles formal requirements without an LLM, embeddings, provider execution, exploration or description tools. Step 23.5 may start under separate authorization.

Coverage is representative of the five tested compositions and the pre-registered machine-client profile. It does not establish interoperability with every commercial client, performance under production-scale load or identical answers across publication, grant or lease changes. The single-JVM limits and existing cooperative deadlines continue to apply. Full qualification remains assigned to Step 23.6.
