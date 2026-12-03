# Native MCP Discovery Server — Step 23.1 architecture and protocol design

**Step 23.5 implementation.** The private catalog selects search, concept lookup and current resource description by verified operation permission. All three share the existing workload admission, store lifecycle and runtime registry. [Exploration decision](../adr/0024-semantic-exploration.md) and [qualification record](mcp-semantic-exploration-acceptance.md)

**Step 23.4 implementation.** The Step 23.4 catalog exposed `semantic_search`. The REST and MCP adapters dispatch to the same installed `DiscoveryHttp` routes with a verified consumer, shared workload admission and a single runtime registry. The tool bundles its schemas from the versioned REST contract. [Implementation and parity qualification](mcp-semantic-discovery-acceptance.md)

**Implementation update for Step 23.3.** ADR 0023 resolves the resource identity, issuer profile, scope and protocol admission decisions below. The operator sets the external resource URI. The installation has one verifier and issuer. MCP requires a singleton audience and a separately provisioned consumer grant. See [ADR 0023](../adr/0023-mcp-resource-server.md) and the [implementation and qualification record](mcp-authentication-authorization-acceptance.md). The design assessment below records the earlier decision state.


**Decision for review, 3 December 2026. Design acceptance is CONDITIONAL.** Target the current MCP revision **2026-07-28** and pin the official Java SDK at **2.2.0**. Deliver search first. Add lexical concept lookup once its graph boundary is verified. Gate direct description separately on an approved resource visibility contract. These recommendations authorize no implementation.

**Step 23.2 update.** The owner approved embedded Eclipse Jetty for the separate MCP HTTPS connector. [ADR 0022](../adr/0022-embedded-mcp-https-listener.md) records the hosting decision. The [foundation assessment](mcp-server-foundation-acceptance.md) records the implemented boundary and qualification. The original Step 23.1 assessment below describes the design at review time.

## 1. Executive summary

One installation should authenticate a consumer once per request and pass its verified principal to the same application service used by REST. The expensive and security-sensitive work already has a Java entry point. The immediate engineering choice concerns HTTP hosting. The supported SDK servlet cannot be mounted directly as a JDK HTTP handler. Prefer the SDK servlet in a small, separately configured HTTPS connector **in the same JVM**, sharing the existing store, verifier and live leases. ADR 0022 approves this footprint and lifecycle. A single public origin can route by path through an already trusted ingress if the deployment has one.

The consumer supplies formal structured requirements. Discovery returns evidence about provider commitments. Provider invocation is a separate interaction. This design adds no metamodel terms, database, inference service, natural language processing, embeddings, ranking model, agent orchestration or dynamically registered provider tools. A human-operated client can perform the same calls without an AI service or GPU.

## 2. Verified repository architecture

The root [reactor](../../pom.xml) targets Java 27 and manages Jena 6.3.0. Under `libraries/karabakom-<name>/src/main/java/org/karabakom/<name>/` the following source entries establish ownership. Setup and installed ontology composition determine the available terms across domains.

| Owner | Evidence and consequence for the adapter |
|---|---|
| ontology, duration, engine | The ontology aggregator distributes native and optional packs. Duration implements fixed elapsed aggregation semantics. Engine owns Jena graphs and scoped matching. `SemanticEngine.concepts()` and `match(...)` expose separate lexical and semantic operations. |
| setup | `Installation`, `ProviderPolicy`, `RuntimePolicy`, `DiscoveryPolicy` parse trusted installation settings. SnakeYAML and Gson are already dependencies. Limits activate at startup. |
| persistence | `EnterpriseKnowledgeStore` and `Tdb2KnowledgeStore` own durable enterprise state. `PublishedMembership` and `PublishedDescription.describe(subjects, maximumTriples, deadlineNanos)` constrain reads. The returned closeable description carries one head, composition, active model, separate historical references and withheld policy targets. Possession of this trusted internal interface confers no consumer read grant. |
| security | `ResourceServer.authenticate`, `authenticatedContext`, `discoveryGrant`, `authorize`, `govern`, `eligibleAuthorityIssuer` perform different checks. `ResourceServer.AuditEvent` flows to the configured sink. `VerificationKeys.resolve` uses installation-controlled public keys. |
| registration | `RegistrationService.open/attach/close` owns the installation and store. `RegistrationHttp.start/tlsContext/handle` owns the JDK HTTPS listener, executor, TLS, root dispatch, authentication and route admission. Shutdown hook stops server and workers, closes runtime routes then service. Startup failure also unwinds resources. |
| registry | `SemanticRegistry` attaches management to the same journal/inbox. `EffectiveMappingReviews.approval` and `EffectiveAuthority.authority` resolve effective reviewed mappings and authority at an identified head. Inspect/issue/publish/invalidate management routes have different privileges from discovery. |
| runtime | `RuntimeHttp`, `RuntimeRegistry.register/renew/remove/lookup/currentlyPublished`, `RuntimeStore`, `MemoryRuntimeStore` implement mutable, process-local leases against published membership. The same registry must answer discovery and accept heartbeats. |
| discovery | `DiscoveryHttp.main/routes` calls `RegistrationHttp.start` with `SemanticRegistry::new` and a runtime factory. It builds the runtime and `DiscoveryService` against the supplied store, verifier and owners. The service constructor creates a registry review view when the store supports the requisite capabilities. Reuse this exact service instance. |
| provider-sdk | Independent provider-side description, registration and credentials helpers. No dependency from semantic matching to provider clients. |

The REST discovery entry is **POST /api/v1/discovery/search**. `RegistrationHttp.handle` admits and authenticates the exchange. `DiscoveryHttp.search` strictly decodes UTF-8/JSON through `parse/fields`, calls `DiscoveryService.search(Principal, Request, UUID)` and measures the serialized result. Protocol-neutral records Request, Response and Candidate carry criteria and results. Admission, strict duplicate-key checks, limits on serialized bytes, constructing the graph of collaborators and mapping failures are still coupled to HTTP. Merely deserializing SDK maps into Java records would silently change which malformed requests survive.

RegistrationService.open reads karabakom.yaml and opens Tdb2KnowledgeStore once. The application directory marker serves as the process ownership lock. RegistrationHttp.tlsContext loads KARABAKOM_TLS_KEYSTORE and KARABAKOM_TLS_PASSWORD_FILE; the listener enables TLS 1.2/1.3 and defaults KARABAKOM_TLS_BIND to loopback. ResourceServer.open defaults to the structured SLF4J org.karabakom.security.audit logger. ProviderPolicy currently rejects consumer permissions outside discovery:read, so additional permissions require a deliberately reviewed parser and enforcement change.

The service obtains the local consumer grant, reads a bounded published projection, uses the installed class comparison, `ContractCompatibility.assess`, `ObservationCompatibility`, `MappingCompatibility` and `UsageEligibility.evaluate`, checks provider ownership of authority evidence, observes live leases, rechecks the head, sorts and truncates. `TechnicalBinding` adapts visible descriptions to operation metadata. This existing path is the authority for semantic outcomes. [Discovery specification](../semantic-discovery.md) · [Wire schemas](../discovery-v1.yaml) · [Security foundation](../provider-security.md) · [Runtime contract](../runtime-registry.md)

## 3. Verified protocol and SDK assessment

Sources checked **2026-12-03**. The official GA announcement and current-version page identify **2026-07-28**, published July 28. Each request carries version and client metadata. Streamable HTTP mirrors the version and routing information in headers. The required `server/discover` operation advertises capabilities, identity and versions. Clients may call tools directly. Unsupported versions yield the specified error with the supported list. Earlier revisions through November 2025 used initialization and a different lifecycle. Legacy stateless transports still speak that older wire contract. [GA announcement](https://github.com/modelcontextprotocol/modelcontextprotocol/blob/main/blog/content/posts/2026-07-28-spec-ga/index.md) · [Versioning](https://modelcontextprotocol.io/specification/versioning) · [Transport](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports)

GitHub marks **v2.2.0** Latest, released November 16, 2026. Maven Central lists latest and release 2.2.0 (metadata update November 13). Its M1/M2 predecessors were milestones. Use neither draft protocol behavior nor RC artifacts. The stable artifact contains a modern API whose signatures may change in minor releases before 3.0. Isolate that package and pin upgrades. Legacy constants cover 2024-11-05, 2025-03-26, 2025-06-18 and 2025-11-25. Support varies by transport. The modern implementation advertises July 2026. [Release](https://github.com/modelcontextprotocol/java-sdk/releases/tag/v2.2.0) · [Central metadata](https://repo.maven.apache.org/maven2/io/modelcontextprotocol/sdk/mcp-bom/maven-metadata.xml) · [Legacy revisions](https://github.com/modelcontextprotocol/java-sdk/blob/v2.2.0/mcp-core/src/main/java/io/modelcontextprotocol/spec/ProtocolVersions.java)

| SDK question | Verified facility and adoption consequence |
|---|---|
| Artifacts and license | MIT. Import `io.modelcontextprotocol.sdk:mcp-bom:2.2.0` as a managed POM at the adapter. Select `mcp-core` plus one JSON provider. The BOM also manages `mcp`, `mcp-json-jackson2`, `mcp-json-jackson3` and `mcp-test`. |
| JVM | Tagged parent sets compiler release 17. This permits loading the class format on 27. Upstream certification of the packaged combination on 27 was not established. Verify resolution, linkage, service loading, TLS and shutdown on the project JDK in 23.2. |
| HTTP | Modern `HttpServletMcpTransport` supports Streamable HTTP POST with plain JSON or event stream responses. Requires Jakarta Servlet hosting. STDIO is separate. The JDK HTTP client transport is client-side. Tagged modern server transport directory contains no standalone JDK HTTPS server. Legacy SSE/Streamable HTTP options offer no shortcut to July wire compatibility. |
| Execution and identity | `McpServer.builder`, `ToolsFeature.ofSync` and `McpSyncToolRepository` suit blocking lookups. Async repositories use Reactor. Servlet filters authenticate before dispatch. `contextExtractor` populates request-local `McpTransportContext` accessible from `McpRequestContext`. Never reconstruct identity from RPC metadata. |
| Serialization | Jackson 2 and 3 provider alternatives. The Jackson 3 module depends on databind and a JSON Schema validator. Inspect the resolved installation before selecting a major version. Verify draft 2020-12 constraints, strict parsing before object materialization, local references and the registered mapper. Gson already serves REST. No new schema evaluator in the engine. |
| Limits and errors | Servlet default request limit 16 MiB exceeds installation needs. Override it. Servlet compares Mcp-Method, MCP-Protocol-Version and (for tools/call) Mcp-Name to their JSON counterparts, returning -32020 on header mismatch. Protocol errors have revision-specific HTTP mapping. Use graceful close and application-level budgets. SDK does not implement local grants or OAuth policy. |
| Conformance | Upstream reports passing required modern server scenarios and non-auth client scenarios. These are upstream observations. Run the frozen revision requirements against Karabakom's protected deployment. |

[Published BOM](https://repo.maven.apache.org/maven2/io/modelcontextprotocol/sdk/mcp-bom/2.2.0/mcp-bom-2.2.0.pom) · [Tagged build](https://github.com/modelcontextprotocol/java-sdk/blob/v2.2.0/pom.xml) · [JSON provider](https://github.com/modelcontextprotocol/java-sdk/blob/v2.2.0/mcp-json-jackson3/pom.xml) · [Transport source](https://github.com/modelcontextprotocol/java-sdk/tree/v2.2.0/mcp-core/src/main/java/io/modelcontextprotocol/modern/server/transport) · [Official modern server guide](https://java.sdk.modelcontextprotocol.io/latest/server-modern/)

Ship one wire revision. The Codex client project exercises both generations, which establishes a concrete modern interoperability candidate and continuing legacy demand. No target installation's client inventory or market share was supplied. Record exact client builds and observed calls before claiming client support. A named mandatory initialize-only client would reopen compatibility planning with its own acceptance cost. [Client conformance evidence](https://github.com/openai/codex/blob/main/scripts/mcp_conformance/README.md)

## 4. Integration alternatives

| Alternative | Trade-off and disposition |
|---|---|
| Adapter calls REST over HTTPS | Reuses the search endpoint but adds token audience, identity delegation, latency, duplicate admission and failure boundaries. No consumer REST explorer covers all three tools. Reject for the initial architecture. |
| Same JVM, direct Java calls | Preserves one verifier-bound principal, journal head and lease source. Requires sharing startup assembly and strict request contract. Recommend. |
| Separate process | Useful for isolation with a future authenticated service boundary. Opening the embedded TDB2 directory twice or copying leases gives unsafe or inconsistent results. Defer until there is an independently authorized remote read service and consistent observations. |

## 5. Component architecture

```mermaid
flowchart LR
 Client --> MCP[SDK servlet and tool catalog]
 Client --> REST[RegistrationHttp and DiscoveryHttp]
 MCP --> App[DiscoveryService.search]
 REST --> App
 MCP --> Explore[Proposed scoped exploration services]
 App --> Sec[ResourceServer]
 Explore --> Sec
 App --> Match[Contract and governance evaluation]
 Match --> Registry[Effective reviews and authority]
 App --> Live[RuntimeRegistry]
 App --> Store[PublishedDescription]
 Explore --> Store
 Explore --> Ont[Installed ConceptExplorer]
```

Expose a narrow assembly callback at startup to give both adapters the already constructed service and verifier. Move the strict argument codec and result projection/size rules out of `DiscoveryHttp` into discovery alongside Request/Response. Enforce duplicate detection before the SDK constructs a map. Validate both requests through the same constraints, including cross-field rules. Keep HTTP status, routing, JSON-RPC, OAuth challenges and content envelopes at their respective edges. Expose read-only installation-owned exploration access as needed. No new general-purpose service module or registry facade.

## 6. Maven dependency boundaries

```mermaid
flowchart TD
 MCP[Proposed karabakom-mcp-server] --> D[discovery]
 MCP --> SDK[SDK core and one JSON provider]
 MCP --> Host[Servlet host]
 D --> RT[runtime]
 RT --> R[registry]
 R --> A[registration]
 A --> P[persistence]
 A --> S[security]
 A --> Dur[duration]
 P --> Setup[setup]
 S --> Setup
 Setup --> E[engine]
 E --> O[ontology distributions]
 Provider[provider-sdk] --> Dur
```

Arrows indicate compile/use direction. Declare direct dependencies for APIs the new module actually imports. Put the optional integrated launcher at the outermost module. Existing lower modules must compile without resolving any MCP type. Keep servlet, Reactor, validator implementation and Jackson integration private to the adapter package/deployment. Preserve existing REST launch mode. No Spring, Spring Boot or Spring AI requirement.

## 7. Deployment, configuration and lifecycle

```mermaid
flowchart TB
 C[Consumer] -->|HTTPS| H[JDK REST listener]
 C -->|HTTPS /mcp| M[Proposed servlet connector]
 subgraph JVM[One installation owner]
 H --> Services[Shared application services]
 M --> Services
 Services --> Lease[One volatile lease store]
 Services --> K[One enterprise store owner]
 end
 K --> Disk[(Embedded TDB2 directory)]
```

Use administrator-configured canonical HTTPS resource URI, bind address, port and exact path (default `/mcp`). Reject prefix matches, path collisions, insecure listener configuration and ambiguous proxy headers. Reuse the installation's TLS material, bind policy and security owner. Share the SSL configuration explicitly across connectors. Keep public OAuth metadata at its well-known path. An in-process servlet connector adds a port and a container. A custom JDK adapter could share the literal listener but would take ownership of header validation, content negotiation, shutdown and protocol conformance. Prefer the published transport unless a qualification spike demonstrates a smaller equally supportable binding.

Validate configuration, limits, keys and TLS first. Open store once, attach semantic registry and runtime, construct services and disabled routes, install guards, then permit traffic. On partial failure unwind acquired handles in reverse order. Stop admission on both connectors, drain/cancel bounded work, close transport and workers, then leases, read views and store exactly once. Keep REST-only startup independent of the optional connector. A restart loses live leases until provider registration renews service visibility. Do not recover leases from semantic persistence. Stateless protocol requests can land independently only where observations agree. Scaling worker threads within the bounded owner is supported by design. Multi-process writers, load-balanced replicas with divergent leases and shared embedded paths require a separate consistency architecture.

## 8. OAuth and Zero Trust

```mermaid
sequenceDiagram
 participant C as Consumer
 participant M as MCP resource server
 participant AS as External authorization server
 participant S as Shared ResourceServer
 C->>M: Protected request
 M-->>C: 401 Bearer challenge with resource_metadata
 C->>M: Fetch RFC 9728 metadata
 C->>AS: Discover issuer metadata and request resource-bound token
 AS-->>C: Short-lived access token
 C->>M: HTTPS POST with bearer token
 M->>S: Authenticate and resolve local consumer grant
 S-->>M: Verifier-bound principal and effective access
 M->>S: Enforce operation and resource permissions per call
```

For a canonical endpoint https://registry.example/mcp, the path-specific metadata URL is https://registry.example/.well-known/oauth-protected-resource/mcp (illustrative). Expose RFC 9728 metadata for the exact configured resource (including path when applicable), trusted `authorization_servers`, and supported scopes. Advertise the actual metadata URL in challenges. Clients discover the external issuer by RFC 8414 or OIDC and send the RFC 8707 resource indicator in the authorization request (when applicable) and the token request. Bind expected audience to that canonical identifier at this endpoint. Existing installation-wide audience membership alone cannot distinguish REST/provider and MCP audiences when configured differently. Extend the existing verifier to check the required resource for this route, preserving existing route semantics. Never accept a client-selected audience or derive public URLs from Host. No OAuth authorization, token issuance or OAuth client registration endpoint in Karabakom. The Python SDK documents a pre-registered client credentials provider for a future independent machine test. [Official client credentials documentation](https://py.sdk.modelcontextprotocol.io/api/mcp/client/auth/extensions/client_credentials/) [MCP HTTP authorization, July 2026](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization)

`ResourceServer.authenticate/validateClaims` checks the pinned issuer, audience membership, RS256 signature via Nimbus, restricted at+jwt header and kid, iat, exp, optional nbf, skew and maximum 900-second lifetime. Requires machine grant marker gty=client_credentials, sub and client_id. `VerificationKeys` reads a bounded regular local JWKS, refreshes every 30 seconds and fails closed. Rotate trusted files atomically, overlap old/new keys across refresh and token lifetime, test removal and malformed replacements. AS discovery does not authorize dynamic retrieval from token-supplied key URLs. Provision clients with the AS. Verify its actual access-token claim profile, canonical resource and machine grant support before enablement. Interactive OAuth clients may require authorization code + PKCE, state and redirect validation at client/AS. Current verifier rejects delegated tokens. Approve a separate subject-plus-client consumer policy and issuer profile before supporting those flows. Never drop gty validation globally.

Consumer identity is the verifier-bound issuer, client and subject. Local enabled `ProviderPolicy.ConsumerGrant` is selected by client and supplies exact resources, organization, category and allowUnavailable. Provider identity comes from a distinct provider grant and ownership checks. Administrative config/registry management and independent governance reviewer/authority permissions are separate again. Provider registration, administrative authority or an attestation establishes no consumer access. Catalog listing can be filtered, but every call must authorize even if invoked by a guessed name.

| Proposed scope | Decision |
|---|---|
| semantic:discover | Use the existing signed and locally granted `discovery:read` on both protocols. A synonym buys no privilege separation. |
| semantic:concepts:read | Proposed narrow permission for installed TBox reads, present in both signed scopes and local enabled consumer permissions. Approve the admitted ontology/module set. |
| semantic:describe | Proposed narrow permission in the same model. Require existing discovery access and its exact resource, owner, catalog/publication and binding restrictions in addition. History requires separate positive authorization; default deny. |

Do not forward consumer bearer tokens. Routes should distinguish missing/invalid credentials (401 with Bearer and metadata) from insufficient signed scope (403 insufficient_scope with resource_metadata and all scopes required for this operation); local grant denials remain 403 without enumerating missing resources. Preserve nonexistence indistinguishability where an authenticated consumer asks for a hidden identifier.

## 9. Threats and controls

| Threat and boundary | Required Step 23 mitigation and negative observation |
|---|---|
| Impersonation, privilege escalation, confused audience | Verify TLS, issuer/key/claims and resource audience before dispatch. Reject provider-only, admin-only, expired, wrong-audience and caller-supplied identity. Enforce signed scope plus local grant per operation. |
| Replay or misuse of bearer credentials | Short lifetime, encrypted channel, no tokens in URLs/logs/provider calls, request limits. Repeating a stolen still-valid bearer is a residual risk. Approve sender-constrained credentials if deployment risk demands them. |
| Cross-consumer/cache leakage | No shared result caching, private/no-store responses and zero tool-list TTL. Reevaluate current grants per request. Test alternating callers on reused connections and threads. |
| Guessed resources, pending/withdrawn data, old pins or hidden bindings | Constrain the read before projection, verify membership, owner and scope at the pinned head, intersect all related identifiers, apply separate historical policy. Hidden and absent yield identical public lookup outcomes. Never export journal/inbox/reference graphs. |
| Misleading provider metadata or prompt injection | Treat literals as untrusted display data, preserve source and revision, bound length, escape JSON/UI output, strip unsafe controls in display projections. Never use literals as instructions, tool names, executable links or authority evidence. Do not dereference provider URLs. |
| Query exhaustion, large envelopes, slow clients | Bound header/body bytes, decompression, parsing depth, parameter counts, response serialization, subject/triple fan-out, elapsed query time and concurrent work. Reject before allocating large graphs; cancel and release on disconnect. |
| DNS rebinding, Host or Origin confusion | Exact canonical Host/port allowlist, TLS certificate validation, configured bind, reject any supplied unapproved Origin including null, ignore untrusted Forwarded headers. SDK defaults alone leave Host unchecked. Deny invalid Origin with 403. |
| Audit and error leakage | Server-generated correlation, restricted structured event sink, allowlisted codes, actor/operation, outcome and bounded timing. Omit body, descriptions, tokens, private keys, internal queries, stack traces and sensitive identifiers. Test sink and error bytes on success and denial. |

Step 26 may add distributed throttling, centrally managed rotation, richer telemetry and fleet management after a deployment decision. Authentication, authorization, transport validation, limits, safe errors and local auditing gate the first protected deployment.

## 10. Proposed tool contracts

Register only `tools` and the standard discovery methods. List permitted tools in name order. All three are read-only, with proposed annotations `readOnlyHint:true`, `destructiveHint:false`, `idempotentHint:true`, `openWorldHint:false`. Destructive and idempotent hints have meaning only for writable tools under the specification and may be omitted here. These are client hints about effects. Snapshots and leases can change between calls. Require authorization on list, find and invocation. Use `resultType:"complete"`, schema-conforming `structuredContent`, and one TextContent JSON serialization of the same sanitized projection for clients consuming text. Budget both representations. Never request client sampling or expose prompts or an arbitrary RDF query operation. [Tools specification](https://modelcontextprotocol.io/specification/2026-07-28/server/tools)

Schemas below are design contracts using JSON Schema 2020-12. Examples show `params.arguments` and successful `result.structuredContent` only. They are **illustrative**, with fixture identifiers from [DiscoveryCatalogCheck](../../tests/packaging/DiscoveryCatalogCheck.java), a historical composition fingerprint and synthetic evaluation time/snapshot. They do not assert that a specific installation contains these resources.

### semantic_search — search for a provider commitment

Input and output schemas are incorporated by reference to the complete, versioned [OpenAPI 3.1 schema](../discovery-v1.yaml). The following two JSON Schemas resolve relative to this document. At catalog registration, bundle reachable definitions into local `$defs`, rewrite internal pointers and expose the root object properties inline. No client filesystem references or remote schema fetching at runtime.

```json
{"type": "object", "$ref": "../discovery-v1.yaml#/components/schemas/Search"}
```

```json
{"type": "object", "$ref": "../discovery-v1.yaml#/components/schemas/Response"}
```

The administrator provisions the consumer with the installed composition fingerprint. Composition is required with capability or nonempty outputs. Optional inputs/outputs together allow at most 16 fields. Preserve all nested data, governed selector/context/owner revision pins, input offered class, output class requirement, grouped occurrence/cardinality, relative selectors, duration and usage/authority constraints. Apply the same parser defaults, date/duration and constructor checks as REST. A schema edition requirement tests compatibility with a documented commitment, not coverage of historical customer observations. Catalog overrides require explicit local permission. Expose REST, MCP and A2A binding preferences independently of the caller's transport.

`DiscoveryService.search` returns the same composition, snapshot, evaluation instant, compatible/conditional/rejected arrays, witnesses and truncated flag. Use the existing shared budget (default 16, maximum 32), category, preferred protocol, offering, binding nulls-last and asset order. No cursor, offset, free-text search or algorithm change. A successful empty result has all three arrays empty. Fail closed on bad pins, changed snapshot, unauthorized override, size or deadline. Execution errors are specified in §12.

```json
{
  "composition": "a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036",
  "capability": "urn:fixture:factory:temperature",
  "maxResults": 1
}
```

```json
{
  "composition": "a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036",
  "snapshot": "00000000-0000-4000-8000-000000000001",
  "evaluatedAt": "2026-12-03T12:00:00Z",
  "compatible": [],
  "conditional": [],
  "rejected": [],
  "truncated": false
}
```

### semantic_concepts — find formal vocabulary

This operation helps a consumer select valid terms before constructing a search. It returns asserted ontology descriptors. Label substring search and exact IRI lookup have no bearing on whether any provider meets a contract. Proposed input and output:

```json
{
  "type": "object",
  "additionalProperties": false,
  "properties": {
    "composition": {"type": "string", "pattern": "^[a-f0-9]{64}$"},
    "label": {"type": "string", "minLength": 1, "maxLength": 128},
    "iri": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
    "ontology": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
    "module": {"type": "string", "minLength": 1, "maxLength": 128},
    "entityType": {
      "type": "string",
      "enum": [
        "OWL_CLASS",
        "RDFS_CLASS",
        "RDF_PROPERTY",
        "OBJECT_PROPERTY",
        "DATATYPE_PROPERTY",
        "ANNOTATION_PROPERTY",
        "NAMED_INDIVIDUAL",
        "CLASS_MEMBER",
        "ONTOLOGY",
        "SKOS_CONCEPT",
        "CONCEPT_SCHEME",
        "DATATYPE",
        "OTHER"
      ]
    },
    "language": {"type": "string", "minLength": 1, "maxLength": 35},
    "offset": {"type": "integer", "minimum": 0, "maximum": 10000},
    "limit": {"type": "integer", "minimum": 1, "maximum": 32}
  },
  "required": ["composition"],
  "oneOf": [{"required": ["label"]}, {"required": ["iri"]}]
}
```

```json
{
  "type": "object",
  "additionalProperties": false,
  "properties": {
    "composition": {"type": "string", "pattern": "^[a-f0-9]{64}$"},
    "items": {
      "type": "array",
      "items": {
        "type": "object",
        "additionalProperties": false,
        "properties": {
          "iri": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
          "label": {"type": "string", "minLength": 1, "maxLength": 512},
          "definition": {"type": "string", "minLength": 1, "maxLength": 2048},
          "language": {"type": "string", "minLength": 1, "maxLength": 35},
          "types": {
            "type": "array",
            "items": {
              "type": "string",
              "enum": [
                "OWL_CLASS",
                "RDFS_CLASS",
                "RDF_PROPERTY",
                "OBJECT_PROPERTY",
                "DATATYPE_PROPERTY",
                "ANNOTATION_PROPERTY",
                "NAMED_INDIVIDUAL",
                "CLASS_MEMBER",
                "ONTOLOGY",
                "SKOS_CONCEPT",
                "CONCEPT_SCHEME",
                "DATATYPE",
                "OTHER"
              ]
            },
            "maxItems": 14
          },
          "superclasses": {
            "type": "array",
            "items": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
            "maxItems": 16
          },
          "subclasses": {
            "type": "array",
            "items": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
            "maxItems": 16
          },
          "relationshipsTruncated": {"type": "boolean"}
        },
        "required": ["iri", "types", "superclasses", "subclasses", "relationshipsTruncated"]
      },
      "maxItems": 32
    },
    "nextOffset": {"type": "integer", "minimum": 1, "maximum": 10000},
    "truncated": {"type": "boolean"}
  },
  "required": ["composition", "items", "truncated"]
}
```

Require exactly one of label and absolute IRI, an enabled concepts grant and the installed composition fingerprint. Resolve optional module and ontology filters through the installed catalog and intersect them with permitted TBox graphs. Deny enterprise or unknown graph selectors. Apply entity type and language filters **before** paging. Restrict label searches to configured label predicates. Match language tags case-insensitively by exact tag, with no silent fallback under a filter. Sort label matches by existing lexical rank then IRI; deduplicate subjects before paging. Exact IRI yields zero or one visible item. Offset defaults to 0 and limit to 16. Return nextOffset only for a further reachable page under the same query and composition; at the offset ceiling signal truncation. Changed composition requires restart at offset zero. Bound definitions and direct asserted superclass/subclass IRIs, sorted by IRI; indicate omitted relationships. Do not follow full transitive graphs. Return no enterprise instance values.

A small shared application service in discovery should call `SemanticEngine.concepts()` with graph-scoped options and `ConceptExplorer.findConcept/search/getSuperClasses/getSubClasses`. Existing language preferences choose a display label without excluding foreign-language matches. Implement strict language matching at query selection before LIMIT. Gate on graph allowlisting, annotation-language correctness and bounded execution. Studio can reuse the same service. Invalid filter, stale composition, permission, timeout and quota failures use §12.

```json
{
  "composition": "a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036",
  "label": "ContractParameter",
  "language": "en",
  "limit": 4
}
```

```json
{
  "composition": "a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036",
  "items": [],
  "truncated": false
}
```

### semantic_describe — inspect a visible registered resource

This is a bounded allowlisted metadata projection for Studio Registry, Semantic Explorer and structured consumers. Proposed input and output:

```json
{
  "type": "object",
  "additionalProperties": false,
  "properties": {
    "composition": {"type": "string", "pattern": "^[a-f0-9]{64}$"},
    "kind": {
      "type": "string",
      "enum": ["provider", "capability", "offering", "contract", "binding", "dataset", "agent"]
    },
    "id": {"type": "string", "minLength": 1, "maxLength": 512},
    "revision": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"}
  },
  "required": ["composition", "kind", "id"],
  "allOf": [
    {
      "if": {"properties": {"kind": {"const": "provider"}}},
      "then": {"properties": {"id": {"pattern": "^[A-Za-z0-9_-]{1,128}$"}}},
      "else": {"properties": {"id": {"format": "uri"}}}
    }
  ]
}
```

```json
{
  "type": "object",
  "additionalProperties": false,
  "properties": {
    "composition": {"type": "string", "pattern": "^[a-f0-9]{64}$"},
    "snapshot": {"type": "string", "format": "uuid"},
    "kind": {
      "type": "string",
      "enum": ["provider", "capability", "offering", "contract", "binding", "dataset", "agent"]
    },
    "id": {"type": "string", "minLength": 1, "maxLength": 512},
    "revision": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
    "label": {"type": "string", "minLength": 1, "maxLength": 512},
    "references": {
      "type": "array",
      "items": {"type": "string", "minLength": 1, "maxLength": 512, "format": "uri"},
      "maxItems": 32
    },
    "truncated": {"type": "boolean"}
  },
  "required": ["composition", "snapshot", "kind", "id", "references", "truncated"],
  "allOf": [
    {
      "if": {"properties": {"kind": {"const": "provider"}}},
      "then": {"properties": {"id": {"pattern": "^[A-Za-z0-9_-]{1,128}$"}}},
      "else": {"properties": {"id": {"format": "uri"}}}
    }
  ]
}
```

Require explicit kind. For provider lookup, id is the local provider ID validated by ProviderPolicy (1?128 ASCII letters, digits, underscores or hyphens). Resolve it only through a visible published provider commitment and expose no local configuration fields. For other kinds, require an absolute resource IRI. Validate optional immutable revision belongs to that identifier, owner, composition and kind. Exactly one successful object per call, no collection paging. Optional label is display text; references are distinct visible metadata identifiers ordered lexically and capped at 32 with explicit truncation. Include revision only when verified. Supply no arbitrary RDF triples, data samples, payloads, private keys, review journals or endpoint credentials. A dataset can expose schema identity, an agent its visible declared offering, a contract its admitted revision references. A binding lookup requires the same visible provider, asset, offering, contract and binding chain as discovery. Provider identity alone must never expose sibling offerings.

Build a shared, read-only application projection over `PublishedDescription.describe`, ownership, discovery grants, publication and runtime visibility. Factor the shared visibility predicate from discovery where necessary. Avoid using a truncated search result as an authorization oracle. Verify each outbound reference and filter before truncation. Historical reference resolution for matching is internal; a historical read needs positive current authorization **and** approved historical visibility for the exact revision and its owner. No history fallback to current. Reject unsupported historical requests uniformly until a reviewed read policy exists. An unobservable resource and an absent resource yield the same opaque lookup error. An insufficient tool scope yields 403 before lookup. Current-only describe may ship once its visibility policy covers all enabled kinds. Exclude kinds lacking an authoritative ownership/publication path from the advertised schema, or withhold the tool. A raw graph dump would violate this contract.

```json
{
  "composition": "a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036",
  "kind": "offering",
  "id": "urn:fixture:factory:panel:Offer1"
}
```

```json
{
  "composition": "a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036",
  "snapshot": "00000000-0000-4000-8000-000000000001",
  "kind": "offering",
  "id": "urn:fixture:factory:panel:Offer1",
  "references": [],
  "truncated": false
}
```

## 11. REST/MCP semantic parity

```mermaid
sequenceDiagram
 participant C as REST or MCP client
 participant A as Selected adapter
 participant D as Shared DiscoveryService
 participant K as PublishedDescription and effective reviews
 participant R as RuntimeRegistry
 C->>A: Structured requirements with bearer credential
 A->>D: Verified principal, validated request, correlation
 D->>K: Read visible head, pinned definitions and qualified evidence
 D->>R: Observe live published binding
 D->>K: Recheck snapshot
 D-->>A: Ordered outcomes and explanations or denial
 A-->>C: Protocol representation
```

For equivalent identities, effective policy, structured requirements, knowledge head/composition, applicable revisions, review decisions, lease observations and evaluation time, require identical candidate membership, defined ordering, evidence, revision and authority references, semantic/governance/binding outcomes, truncation, empty sets and authorization decisions. This includes conditional and rejected results. Record domain reason and retryability for failures. Normalize only transport fields such as RPC id, correlation and text duplication. Compare evaluation instants under a controlled clock. A real time or snapshot race must be detected and rerun with fixed observations; comparing two unrelated live queries proves little.

```mermaid
sequenceDiagram
 participant C as Consumer
 participant K as Karabakom discovery
 participant I as Provider credential issuer
 participant P as REST or MCP or A2A provider
 C->>K: Search using Karabakom audience
 K-->>C: Authorized binding and evidence
 C->>I: Obtain independent provider credential
 C->>P: Invoke directly using provider authorization
 P-->>C: Provider decision or result
```

## 12. Failure handling

| Failure layer | Public treatment |
|---|---|
| TLS, Host/Origin, media, method, size and admission | Reject at transport before application dispatch. Use 403 for disallowed origin, 405 for unsupported HTTP method, 415 for media, 413 for body, 429 for rate/concurrency (bounded Retry-After where meaningful). |
| Bearer or signed scope | HTTP 401/403 challenge as in §8. Per-resource invisibility must not appear as a request for a more revealing scope. |
| Invalid JSON/RPC, unknown method, bad routing or version | Use SDK protocol errors, including 400 for parse/invalid request/parameter/header/version errors, 404 for unknown RPC method. Report supported versions on version mismatch. Do not translate every REST code literally. |
| Tool call | Unknown tool is invalid params. Recognized tool with invalid criteria, stale head/composition, unavailable resource, bounded-work failure or deadline returns a complete tool error with isError true and an allowlisted code. No partial data on failure. Retrying stale state requires refreshing inputs. Successful empty search is never a tool error. |
| Unexpected exception | Opaque internal failure and server correlation; redact exception text and log only controlled diagnostics. Preserve availability vs incompatibility vs denial distinctions where visible. |

## 13. Operational protections

Share admission counters across REST and MCP for the underlying workload. `DiscoveryPolicy` caps argument bytes at 16,384, criteria at 16, candidates at 256, results at 32, explanation bytes at 65,536, concurrency at two and deadline at five seconds. Respect smaller installation settings. Reserve REST/heartbeat capacity. Suggested initial MCP bounds for qualification: 32 KiB RPC body, 16 KiB headers, depth 32, one RPC per POST, no compressed requests, 256 KiB serialized response including duplicated content, 30 calls/minute per authenticated client with burst five. Apply a bounded pre-auth source limiter and global worker/queue limit as well. If the deployment cannot serve its advertised tool schemas within the cap, correct the catalog or envelope budget before release. Budget serialization/escaping by actual UTF-8 bytes before committing the response. Apply elapsed deadlines to parsing, graph work, related resources and serialization, with server read/write timeouts and cleanup. Bound the throttle key space. Disallow arbitrary SPARQL, graph names, HTTP callbacks and network reference resolution.

## 14. Architecture decisions for approval

| Status | Decision and authority |
|---|---|
| Existing, verified | ADRs 0001, 0003, 0005, 0006 and 0009 define named graph ownership, scoped exploration/reasoning/matching and engine lifecycle. ADRs 0012–0016 and 0020 cover revision, binding, mapping, governance and duration semantics. ADR 0019 defines the security foundation. ADR 0021 assigns engineering authority. [Decision register](../adr/) |
| Approved | Single modern revision and pinned SDK, outer adapter module and co-hosted Jetty servlet. ADR 0022 retains the REST runtime and established application owners. |
| Proposed | Canonical resource URI, machine-only profile, authenticated request context and REST parity require later implementation and review. |
| Proposed | Adopt search and concepts, with separate describe release gate. Approve exploration scopes, ontology filter semantics, resource-kind visibility, historical grants and budget defaults. No metamodel gap demonstrated. Escalate a genuine gap separately for approval. |
| Rejected | Per-provider tool registration, token passthrough, REST loopback impersonation, independent embedded store or lease replicas, new semantic algorithm, unrestricted query endpoint and OAuth issuer in Karabakom. |
| Deferred | Legacy MCP endpoint, remote process deployment, user delegation, remote key retrieval, large result streaming, shared caches and fleet-wide scaling require a concrete use case. |
| Unresolved | Java 27 packaged compatibility, dependency convergence, protected client interoperability, deployment URI and describe visibility proof. These gate the affected future deliverables. |

## 15. Implementation roadmap

| Step | Scope, prerequisite and deliverable | Acceptance, security and exclusions | Level |
|---|---|---|---|
| 23.1 | Inspect repo, assess protocol and design boundaries | Review this report. Historical evidence stays protected. | Design review only |
| 23.2 | After architecture approval, resolve BOM, evaluate servlet host on Java 27, attach shared lifecycle and register fixed catalog in isolated harness | Verify packaging/start/stop/failure and route collision. Connector disabled by default. Every production MCP dispatch is denied until the verifier, grants and metadata are approved and integrated. No operational discovery or anonymous tools. | Standard |
| 23.3 | After foundation, extend existing resource-server profile, challenge/metadata, host/origin and scope checks, admission and audit | External machine client obtains resource-specific token. Negative matrix covers issuer, audience, expiry, provider-only, insufficient scope, rotation and untrusted origin. No user grants, AS or provider forwarding. | Standard; escalate critical verifier/lifecycle change to Full per testing strategy |
| 23.4 | After security gate, share request codec and expose semantic_search | Prove complete REST schema coverage, strict parsing, parity and limited response under both protocols. No semantic engine change. | Standard |
| 23.5 | After security, supply scoped ontology service and reviewed description projection | Verify graph/owner/version boundaries, stable pages, per-reference visibility and no business data. Keep describe unavailable if its gate fails. No Studio UI or open SPARQL. | Standard; escalate history authorization changes |
| 23.6 | After approved tool scope is implemented, qualify packaged deployment | Fresh full acceptance including independent client, parity, security, domains, restart, recovery and inventory. No extension into production fleet design. | Full Qualification |

Keep the six review gates. Foundation and security can share one delivery branch/package provided the exposure gate remains atomic. The high-impact verifier change and the two different exploration access models warrant separate evidence. Subsequent sequence remains 24 Ecosystem Integration, 25 free Karabakom Studio, 26 Production Readiness, 27 Karabakom Demo in an independent repository, 28 First Public Release. CLI has no autonomous phase. AEG remains on standby.

## 16. Qualification strategy

For 23.1 inspect documents, source, schemas and dependency metadata only. For implementation use Incremental for localized follow-up fixes, Standard for functional increments, Full for milestone/security-critical changes. Use [engineering testing strategy](../engineering/testing-strategy.md) and [semantic governance](../engineering/semantic-governance.md).

* Contract tests should exercise actual HTTPS REST and MCP entry points against the same installed fixtures, controlled evaluation clock, fixed live leases, owner map, keys, grants and journal head. Compare normalized structured results recursively with array order preserved. Also assert independent fixture expectations to catch a shared bug.
* Include capability-only inventory, no-match, offered/required class direction, approved/revoked mappings, grouped members, old/new schema pins, fractional durations, authority and jurisdiction, unavailable and hidden bindings, preferred protocols, result truncation, stale heads and limit enforcement. Vary one condition at a time; replay pairs across grants and composition changes.
* Exercise exact protocol revision, direct call without initialize, server/discover, catalog and tool schemas, missing/mismatched headers, unsupported versions, malformed/duplicate keys, timeouts and output errors. Run the pinned official runner's `server --requirements 2026-07-28` with its requirements and authentication fixtures. Account for fixture-specific tool scenarios separately from the shipping catalog. Verify actual protected endpoints with an independent non-Java client (pinned modern Python/TypeScript client after checking version support) and raw HTTP transcripts. No model or sampling required. [Official conformance runner](https://github.com/modelcontextprotocol/conformance)
* Test positive and negative machine auth end to end using an external test issuer; missing/wrong audience, invalid signature, rotated keys, wrong identity class, local denial and scope escalation. Assert identical hidden/absent outputs, safe audit, caller isolation, withdrawn asset and historical revision denial, public graph filter boundaries, concurrency cleanup and host/origin checks.
* Full acceptance includes complete reactor; packaged native, sector and cross-domain runs; restart with fresh leases; historical compatibility, recovery and cold restore; composition and immutable mapping/authority revision evidence; runtime dependency, license, security and supply-chain inventory. Apply the existing [packaging](../../tests/packaging/verify.py) and [upgrade](../../tests/packaging/verify-upgrade.py) harnesses at that milestone. No Step 22 qualification was repeated here.

## 17. Compatibility and maintenance risks

Resolve and inventory the SDK, Reactor, servlet implementation, chosen Jackson stack and JSON Schema provider including transitives, licenses, notices, service-provider loading and conflicting versions in the packaged installation. MIT SDK attribution is distinct from Karabakom's Apache-2.0 licensing. Compile target 17 supplies no evidence about the entire Java 27 closure. Bound schema complexity, prohibit external resolution and check optional-field omission vs JSON null, number parsing and duplicated text size. Verify hidden fields cannot reappear through automatic serialization. Upstream SDK conformance does not exercise local filtering or limits.

The application currently mixes route construction, strict decoding and serialized size enforcement in DiscoveryHttp. Extract only the parts with a second real caller. Avoid duplicate schema copies and drift between normalized application records and wire inputs. Future native Java files require a short SPDX-License-Identifier: Apache-2.0 header, substantial English class Javadoc, documented public APIs and rationale for non-obvious decisions. Check obsolete imports, methods, wiring, dependencies, workarounds and superseded documentation within the touched scope. Preserve historical reports and accepted ADRs.

## 18. Evidence and preservation

The two earlier attempts recorded raw-index preservation failures. Closure 2 accepted the functional milestone with 659 passing tests, no failures/errors/skips, 24 original criteria, five installations, 13 transitions, five historical recoveries and 35 external runtime dependencies. These figures describe historical results only. [Original acceptance](semantic-discovery-final-acceptance.md) · [First closure](semantic-discovery-final-acceptance-closure.md) · [Accepted closure](semantic-discovery-final-acceptance-closure-2.md)

Repository baseline was a clean main working tree. SHA-256 of the current checkout's raw index immediately before and after the baseline Git process was `ce098294402c052f483fbb33c0359f0e74d952ee5b4dcb6a44f22f9ea7809edf`. Both status inspections use GIT_OPTIONAL_LOCKS=0, --no-optional-locks, diff.autoRefreshIndex=false, core.fsmonitor=false, core.untrackedCache=false and core.longpaths=true. The final inspection returned the same raw SHA-256, with the new untracked report as the only working-tree difference. No auxiliary worktree or second index used. The original, first closure and second closure report hashes respectively are `b6bf7df0c1ce5e9d8925f6234f9bb021967c5be2c57cd7f2ca67d63185e9c9a6`, `ba000251a1f1b07a87b5f79ca48217a99e44ff3e0a35f9c4c6125d221b166996` and `c35d76edcb45a487617cfc8abbcac7aca79e1fdc805a138c2754f5fcfd137cdc`. See §§2–3, 8, 10 and 16 for primary source links and version/date provenance. Continuously published documentation links were consulted on the review date; the release tag and published POM anchor SDK claims.

## 19. Open decisions and blockers

ADR 0022 resolves the container choice. Maintainers must select the deployment URI, approve machine-client claims and scope policy, and define the eligible description graph by resource kind and revision. A mandatory single-port deployment would change the host decision. Before enabling a tool, demonstrate request limits before materialization, safe request context propagation and client support for the chosen wire. No design basis exists for declaring delegated users, historical lookup or arbitrary independently deployed replicas supported today.

## 20. Step 23.1 acceptance

**CONDITIONAL.** Repository structure, domain/service boundaries, upstream revision/release, parity definition, protection requirements, schema proposals and future gates have design evidence. Incremental document checks PASS for 20 sections, six diagram blocks, local Markdown targets, whitespace and six illustrative argument/result instances against the corresponding Draft 2020-12 contracts (search uses the OpenAPI components). Independent design review corrected an asset/provider identifier mix-up and clarified resource indicators and insufficient-scope challenges. These checks cover document structure and examples; the diagrams were inspected as source. Application builds, semantic qualification, recovery, security testing and client execution are NOT_APPLICABLE to this design-only step. Java 27 integration, product interoperability, final visibility policy and host selection remain future gates with no implementation evidence. No application, ontology, dependency or configuration change is part of this design.
