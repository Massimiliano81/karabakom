# Step 23.6 · Native MCP Discovery Server final qualification

**Step 23.6 FAIL. Overall Step 23 FAIL. Step 24 is not ready.** A pre-registered machine following the scopes in the initial challenge could not obtain a token. The same machine could obtain a narrower token and use the protected server. The advertised concept schema also accepted inputs that the service rejected. The historical cross-domain manufacturing REST class query also returned 503 in three executions. A Java Flight Recorder trace identified expiry of the reasoning preparation deadline. The official runner exited 1. Its unsupported fixture tools, HTTPS assumptions and rate-limit failures are accounted for separately below.

## Scope, baseline and verification plan

Full Qualification used the working tree at HEAD `f5ea74c7f8509ecd3b377799c0f8242eabb34aa7`, including the unstaged Step 23.5 implementation and its accepted closure. The original 23.5 CONDITIONAL and the 23.5.1 maintainer disposition are historical records. The baseline was 670 passing test identities. This run made no production or ontology changes.

The plan was to fingerprint the indexes, duplicate and verify the complete checkout, run one clean reactor, then use those outputs for the seven MCP packaged cases, the independent client, historical discovery scenarios, composition transitions and cold recovery. The independent Python client exercises both actual HTTPS transports. The official Node client exercises the production catalog. Fresh checks use one packaged application with separate disposable installations. Historical recovery uses five separately retained stores and their original archives. Prior evidence supplies fixture identities and the licensing rationale.

Windows 11 amd64, Eclipse Adoptium Temurin 27.0.1.0.2, Maven 3.9.11, Jena/TDB2 6.3.0, Nimbus JOSE + JWT 10.9.1, Jetty 12.1.15, Servlet 6.1.0, MCP Java SDK 2.2.0, protocol 2026-07-28, Reactor Core 3.9.0 GA and Jackson BOM 3.2.4.

## Architecture, authorization and deployed ownership

```mermaid
flowchart LR
  Client -->|REST HTTPS| REST[JDK HttpsServer]
  Client -->|MCP HTTPS| MCP[Jetty and official SDK]
  REST --> Admission[Shared Security Foundation]
  MCP --> Admission
  Admission --> App[Registration and Discovery services]
  App --> Store[One TDB2 Knowledge Store]
  App --> Registry[One in-memory Runtime Registry]
  App --> Core[Protocol-independent semantic engine]
```

Registration owns the combined JVM lifecycle. McpApplication supplies a companion listener, and the callback enters the shared service budget and DiscoveryHttp route. DiscoveryService.search owns matching, explanations, ordering and authorized projection. OntologyLookup and the application description service remain reusable. The actual reactor graph resolves the outer adapter above the engine. Inspection of the engine dependency subtree and source found no SDK, Jetty, servlet or MCP DTO dependency, second TDB2 opener or independent semantic registry in the adapter. Both listeners can observe a change in the same live lease. No LLM, embedding, remote agent framework or provider operation is involved in this discovery path. [Hosting](../adr/0022-embedded-mcp-https-listener.md) · [Resource server](../adr/0023-mcp-resource-server.md) · [Exploration](../adr/0024-semantic-exploration.md)

```mermaid
flowchart LR
  AS[Configured external issuer] -->|Machine token| C[Pre-registered client]
  C -->|Bearer over TLS| V[Signature, time, issuer, type and exact audience]
  J[Local JWKS] --> V
  V --> P[Signed scope and enabled local permission]
  P --> T[Authorized tool]
  T --> G[Current publication, resource and related-field grants]
  G --> R[Authorized result]
```

The packaged security fixture verifies protected resource and issuer discovery, exact HTTPS resource indicator, client credentials, route-specific audiences, concurrent principals, denial of a forged identity argument/header, conflicting authorization headers and key-source failure. The reactor covers signed RS256 at+jwt, gty=client_credentials, matching sub/client_id, missing and invalid claims, time bounds, wrong signer, issuer and algorithms, local consumer enablement and grant activation on restart. Verified identity is request-scoped. The public GET route serves path-specific resource metadata. Operational MCP requests require a bearer even over trusted TLS. No application authorization bypass was identified in the reviewed scope.

**Challenge interoperability failure.** McpAdmission constructs the same space-separated three-scope challenge for every client. ADR 0024 permits any one corresponding scope and grant at ingress. On the packaged native installation, the limited machine requested the exact challenge scopes for the exact resource. The issuer returned HTTP 400 `invalid_scope`. The same machine acquired `discovery:read` and received 200 from `server/discover`. The established Python client explicitly selects its provisioned scope. The three-scope client and the preconfigured single-scope client work, but the latter does not demonstrate acquisition by following the advertised scope set. Independent review identified this before the dedicated wire comparison. A decision about the public scope guidance for differently provisioned machines is open. Broadening grants would contradict the accepted model. [Normative scope selection](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization#scope-selection-strategy)

## Protocol and independent conformance

The supported wire uses stateless per-request version and client metadata, JSON-RPC 2.0, Streamable HTTP POST and JSON responses. HTTPS checks exercised discovery without initialize, tool listing, unknown method (404/-32601), unknown tool (400/-32602), unsupported revision (400/-32022) and missing or mismatched method, name and version headers (400/-32020). Case-insensitive field names, case-sensitive method values, optional surrounding whitespace and encoded name validation ran on the packaged server. The malformed Base64 sentinel was rejected before dispatch. Unsupported legacy sessions and optional subscription, resource, prompt, completion, sampling, elicitation and task features are outside this catalog. [Streamable HTTP](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http) · [Version negotiation](https://modelcontextprotocol.io/specification/2026-07-28/basic/versioning) · [Tools](https://modelcontextprotocol.io/specification/2026-07-28/server/tools)

`@modelcontextprotocol/conformance@0.2.0-alpha.12`, Node 26.13.0, ran `server --requirements 2026-07-28`. The frozen revision manifest is anchored at alpha.10. This test dependency is outside the Java distribution. A client-side fetch wrapper adds a real short-lived OAuth token only to requests to the exact resource and prohibits redirects. Node trusts the disposable test CA. Server authentication, catalog and admission limits remained active. Inner CLI exit **1**, 50 scenarios, **69 checks passed and 82 failed**. The parent fixture's zero exit only establishes successful setup and shutdown. The revision profile scored 37 scenarios and ran 13 unscored scenarios. Raw totals include unsupported capabilities and rate-limited requests. [Official conformance runner](https://github.com/modelcontextprotocol/conformance)

* Official tools-list passed four checks. An isolated stateless run yielded 21 successes, four failures marked untestable for absent diagnostic tools and five subscription skips. No fixture tools were registered.
* Isolated caching passed the four applicable checks. Three checks required unsupported prompt or resource list methods, and one resource read was skipped.
* Isolated DNS tests used a foreign TLS hostname and a plaintext Origin for the HTTPS authority. The isolated header runner used plaintext HTTP against TLS. Raw runner failures remain recorded. The Python HTTPS cases checked valid and invalid Origin, Host and authenticated header validation separately.
* The runner requires particular tools for multimedia, progress and input-required results. These tool shapes and the optional SSE workflows are unsupported. Its unscored extension and pending probes do not expand the production feature set. The client-role suite and authorization-server certification do not apply to this resource server.

## Production tools, versioned contracts and resource visibility

| Tool | Required signed scope and local permission | Authorized result |
| --- | --- | --- |
| semantic_concepts | concepts:read | Installed ontology labels, annotations and directly asserted named neighbors |
| semantic_search | discovery:read | Shared semantic decisions, ordered candidates, authorized bindings and historical compatibility evidence |
| semantic_describe | describe:read | Current offering, contract or binding with separately authorized related fields |

The successful tool calls validate advertised JSON Schemas independently with Python Draft202012Validator and check the complete decoded text against structuredContent. The full catalog is static. Discovery-only, concepts-only and describe-only tokens expose their matching tool. Forged identity fields fail input validation. The adapter rejects malformed UTF-8 and preserves the original UTF-8 response. The acceptance fixtures cover pagination bounds, truncation, deterministic order, unknown IRIs and successful empty responses. **Input-contract failure.** Draft 2020-12 validation of the advertised schema accepts `{"mode":"LABEL","value":" "}` and `{"mode":"LABEL","value":"asset","language":"bad_tag!"}`. Both wire calls returned HTTP 200 with a tool error, INVALID_REQUIREMENT. Adding `"module":"urn:example:uninstalled"` to the second request instead returned a successful empty page. OntologyLookup checks graph selection before ConceptExplorer parses the language tag. A blanket syntax rule would change this observable result. No normalization was applied. Closure needs a consistent published rule for validation precedence and blank values. The test also denied HISTORICAL_REVISION as a kind and denied direct lookup of the pinned sampleSchema1 as a contract. See `contracts-context.log`. [Discovery v1](../discovery-v1.yaml) · [Exploration v1](../exploration-v1.yaml)

| Requested resource | Visibility decision |
| --- | --- |
| Concept | Installed ontology roles and selected family graphs including required imports. Mixed enterprise subjects and incoming enterprise edges are hidden. Exact, label, direct subclass/superclass and outgoing named equivalence lookups retain asserted semantics. |
| Offering | Published, current and granted. Returns its granted current contract. Pending and withdrawn resources are unavailable. |
| Contract | Granted current revision. Individual current parameter IRIs require independent grants. |
| Binding | Current visible binding and contract. Protocol metadata requires the appropriate operation visibility. |
| Hidden or absent | Same resource-unavailable tool response. Direct descriptions of providers, capabilities, datasets, agents and historical revisions are deferred. |

### Historical offering visibility

On an independent banking restore, the same authorized machine described a published offering before and after the registry published its successor. An initial assertion expecting immediate predecessor denial failed. The registry explicitly retains both revisions in current membership after successor publication. Both protocols showed both offerings at the same head. [Registry membership contract](../semantic-registry.md)

A final check used the retained RuntimePinsCheck pattern. With the combined server stopped, a trusted writer on the disposable copy advanced the head, taking only the predecessor graph out of active membership and retaining it in references. The writer confirmed its presence in the previous snapshot and the successor graph in the new active set. After restart the same machine and exact grants received RESOURCE_NOT_AVAILABLE for the historical-only OFFERING and a successful detail for the current successor. This check covers a supported resource kind and isolates membership from grant changes. See membership-probe.log, historical-visibility-probe.py and HistoricalMembership.java in the evidence directory.

## Independent workflow, semantics and REST parity

```mermaid
sequenceDiagram
  participant C as Python consumer
  participant M as MCP HTTPS
  participant A as External issuer
  participant R as REST HTTPS
  C->>M: Protected request
  M-->>C: 401 and resource metadata URI
  C->>M: Fetch resource metadata
  C->>A: Discover token endpoint and obtain route-specific tokens
  C->>M: server/discover and tools/list
  C->>M: semantic_concepts by installed label
  C->>M: semantic_search with returned IRI
  C->>M: semantic_describe for offering, contract and binding
  C->>R: Equivalent authenticated discovery
```

For reproduction run the installation profiles described below. The independent client begins with a lexical label and fixture contract requirements, acquires an installed ontology IRI and discovers a compatible candidate. It checks every returned tool value and makes representative denial, empty and invalid requests. The formal business requirements and fixture grants are preconfigured. The lookup does not need prior knowledge of the required output class IRI.

Example arguments from the native workflow are `{"mode":"LABEL","value":"software system","language":"en","type":"OWL_CLASS"}`. The returned class is used as `requiredOutputClass` alongside the composition and pinned contract. The client reads `compatible[0].contract` and issues `{"kind":"CONTRACT","iri":"urn:fixture:factory:sampleContract1"}`. A full grant returns four parameter identifiers, including `sourceSystem`; the restricted machine sees three. A hidden binding and a missing binding produce the same error. A forged `consumer` field produces SCHEMA_MISMATCH. The logs contain full synthetic JSON values and grant-specific cases. [Consumer and operator guide](../semantic-discovery.md#reproduce-the-protected-machine-client-workflow)

For each parity pair the client holds composition, snapshot, identity, grants, ontology edition and runtime observations stable. It compares all result categories and their order, pins, mapping and authority evidence, explanations, availability, binding visibility, omissions and truncation. It strips protocol envelopes, verifies text equality, checks evaluation instants for timezone, wall-clock proximity and order, then excludes only the separately sampled `evaluatedAt`. The supplemental authority/duration fixture checks order of instants. Controlled mapping approval, revocation, publication and withdrawal occur between pairs. Banking covers the historical schema and Swedish label Åland. Manufacturing distinguishes direct, superclass and incompatible classes. Insurance exercises admission and lease expiry. Cross-domain combines imports, concurrent consumers and unbound catalog visibility. The banking, insurance and manufacturing business coverage limits and the E02 month-end distribution gap remain as described in the [historical matrix](semantic-discovery-final-acceptance.md).

## Five installations and seven MCP packaged cases

| Installation | Composition identity | MCP workflow | Installation acceptance | Evidence |
| --- | --- | --- | --- | --- |
| Native | 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4 | PASS | PASS | native-final.log |
| Banking | c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834 | PASS | PASS | banking-serial.log |
| Insurance | 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 | PASS | PASS | insurance.log |
| Manufacturing | 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a | PASS | PASS | manufacturing.log |
| Cross-domain | d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74 | PASS | FAIL | cross-diagnostic.log |

The table records completed independent MCP workflows. Cross-domain failed overall installation acceptance in the separate historical sector fixture. Its successful full workflow was a diagnostic retry. The other two packaged cases are the security/lifecycle fixture and governed banking publication. The latter restores the Step 22 banking archive with SHA-256 `88b4529a1121603cc413ed5c2722a03a06b07077eb3f995509a9877b268fdb4c`. Both ran on the same Java artifact.

## Thirteen ontology composition transitions

The 13 fresh identity pairs exactly matched the 13 recorded in the Step 22.8 final packaged log. The original verify.py loop applies and verifies each old selection, builds the successor installation separately and verifies the exact identity pair against the packaged transition inventory. These are cold installations. Representative MCP behavior ran on the original and duration editions. The fresh OwlProbe profiles on both archived native editions reported the same 14 undeclared annotation-property observations in each of OWL 2 DL, EL, QL and RL. These were retained characteristics of the ontology editions.

| Selection | Predecessor | Successor | Result |
| --- | --- | --- | --- |
| karabakom.example | 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4 | 97ac0d71f462db5348acdc73d286c73459fc2fa38df6f90a5f430ad9e4025ad4 | PASS |
| financial | a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036 | a0ca089c1d144734e5fcb7a6737bea8cd7f4a5bd22c185b937820d7f8723f1ec | PASS |
| bian | 7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304 | a53cbe76442b6b430979c40402ab690b179e440ab02688400e82a144bbc6d593 | PASS |
| omg-classifiers | 08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494 | dd8684d92f4d791b770564afe4d12eea1b984b6eb65f92cc4ea3b9ac92137a0e | PASS |
| manufacturing | 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a | e8140655c06a2fca59b299521f8eca68915a6aad689eb33e2e90c9091995df04 | PASS |
| insurance | 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 | 3f40172017fbdb2f03167ea25bfd9254673e791e7e732ada58058a849d4d94b4 | PASS |
| bfo | 0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455 | f9f54c1e52b46adb4c4e1996b84300b6a1e2c4d8e96e69792f18ce41aece030c | PASS |
| ssn | 84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab | dc343b3f26c783751c58e84a6544f6b4be39632686b093772448a5b090f1c39c | PASS |
| saref | 20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186 | 4144413d9518dcdfa30cdaccb459da9cdd8e97b51668b589a046755a33c2c507 | PASS |
| iof | eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6 | 731584dd7820b6409acbd578aec103eff09deb1e0cfdbb978957e0097d7dc5a5 | PASS |
| iro | 6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689 | f401b8b3eb1445e1b2f0538c8a93ece2e05c5895bcf1aeb3ecc56ea440481b9a | PASS |
| cross-domain | d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74 | 8f433f7a51678b96923cabae655fa47551116f4e3533f4caaee3dfb68359d609 | PASS |
| banking | c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834 | e38775693365074a62268e18952c6ab9dde6abd1c722fddfb6845f00b4b85a43 | PASS |


## Historical recovery, cold restore and transaction integrity

The five archive digest and composition pairs exactly matched the historical final recovery log. All 316 original recovery-file hashes matched the retained Step 22.8 manifest after the run. The retained verify-upgrade.py qualify harness copies each original, checks the archive digest, exercises direct logical reopen where supported, restores into a fresh store, verifies the entire dataset and replays registration, writes and reopens it.

| Store | Archive SHA-256 | Composition | Result |
| --- | --- | --- | --- |
| karabakom.example | f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e | 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4 | PASS |
| banking | c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b | c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834 | PASS |
| manufacturing | ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7 | 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a | PASS |
| insurance | 19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40 | 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 | PASS |
| cross-domain | 4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317 | d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74 | PASS |

A separate cold native store was exported, moved aside, restored to a fresh directory and verified before combined startup. After authenticated catalog, concept lookup, search, REST parity and description, the complete closed dataset was isomorphic to the original archive. N-Quads serialization hashes can differ across restore. The initial raw-byte comparison failed and was superseded by StoreTransfer.verify with the original archive digest. The read-only operations preserved the logical dataset. The native archive digest used for that final verification was `d1c07cb0e7f6814774facb8726ff7ef6d0cb4cb72122b88a100503ca6654f447`. Security audit went to the operational log. Runtime leases live in memory. Active registration and expiry are independently observable from both protocols.

## Combined lifecycle, operational security and audit

Security and transport fixtures cover REST-only default, TLS and credential errors, partial startup and bind conflict, connector cleanup, repeated start/stop, stalled connections, store reopening, trusted-key failure and concurrent isolation. They exercise Host, Origin, method, content negotiation, byte limits, per-consumer and shared rate limits, controlled failures and capacity recovery. The native fixture exhausts the shared ten-search window across REST and MCP. Separate fixtures exercise different resource grants concurrently. These are bounded synthetic single-JVM workloads. Wall-clock timeouts during co-scheduled validation are recorded below. No production throughput target was measured.

The security fixture checks authentication success and failure, audience, local/scope denial, rate limiting and credential redaction. Banking checks transport and application audit correlation by UUID, operation and machine, including application failure and unavailable detail. The reactor includes malicious-input audit redaction. Production code has one Security Foundation audit path. Qualification outputs avoid recording real client credentials. An environment inspection printed the operator's GIT_PAT into the execution transcript at preflight. Rotation was requested immediately. This operational incident is separate from application audit behavior.

## Packaged runtime, dependencies, licenses and regression

One offline reactor ran `mvn -o -B -ntp clean verify dependency:tree -Dscope=runtime` in the verified filesystem copy. All 25 reactor projects succeeded. All 665 identities in the retained Step 23.3 manifest matched, as did the three named Step 23.4 additions and the two Step 23.5 explorer additions. Actual Surefire class/name identities match the entry reports exactly, 670 before and 670 after, zero failures, errors or skips. No regression tests were added, replaced or modified. Execution used the application JAR under `libraries/karabakom-mcp-server/target` and its sibling `lib/*`. Sector and historical edition probes select the separately packaged ontology JARs appropriate to their installation.

Maven Enforcer dependencyConvergence passed. The 65 packaged dependency JARs comprise ten internal artifacts and 55 external coordinates. Every external binary matched the entry distribution and local Maven coordinate byte for byte. Inspection of the packaged service descriptors found SLF4J Simple as the sole logging provider. mcp-json-jackson3 supplied the only McpJsonMapperSupplier and JsonSchemaValidatorSupplier. The outer classpath contained 719 SDK classes. The scoped Java source header check and the engine dependency subtree are in architecture.json. No third-party pre-release or SNAPSHOT is present. The scoped Reactor 3.9.0 GA override replaces the SDK's transitive RC. Jackson 3.2.4 aligns the validator and mapper on the qualified patch line. Revisit these overrides when qualifying future SDK, validator or Reactor updates. The previous binary licensing review applies to these unchanged JARs, including retained notices and the Servlet API's distribution terms. [Dependency and licensing decisions](mcp-server-foundation-acceptance.md)

Fresh OSV Maven querybatch covered the 55 external coordinates in the actual classpath and returned zero matches. There are no scanner findings to disposition in this inventory. Coverage excludes JVM, OS, build-only tools, test runner and undisclosed vulnerabilities. Internal snapshot names reflect project builds.

| Runtime JAR / coordinate | SHA-256 |
| --- | --- |
| org.roaringbitmap:RoaringBitmap:1.6.29 | db39cb8c71709e22d6746fc6c7588f6531a7ead0e253f671d4942f8857a56eb3 |
| com.github.ben-manes.caffeine:caffeine:3.3.1 | 1f916d052a3f8c0c10951f343f043f176ff2d3c2f9e380e15f0be673c5e67c48 |
| com.github.andrewoma.dexx:collection:0.7 | e50cbc8379325ee17e8127eed7eb88fb70b94ba16e5e3d97e12401a1fc248fb8 |
| commons-codec:commons-codec:1.23.0 | 47504a3ce71d73a1b0af07675546b8d8c5af87f82ef12b6381f9eb3c17dd5a5b |
| org.apache.commons:commons-collections4:4.6.0 | 4e0d0896bac5356cead277bac0283f09813e14417e3e84e0c86b573b54d218a3 |
| org.apache.commons:commons-compress:1.28.0 | e1522945218456f3649a39bc4afd70ce4bd466221519dba7d378f2141a4642ca |
| org.apache.commons:commons-csv:1.14.1 | 32be0e1e76673092f5d12cb790bd2acb6c2ab04c4ea6efc69ea5ee17911c24fe |
| commons-io:commons-io:2.22.0 | 2b9a7b1f726fb86216dbd2c8321eabe0221dbd5b1be81c18e1cb53811b104758 |
| org.apache.commons:commons-lang3:3.22.0 | 2ea88052c8662bf51874f4159467ba24b040b22dfd54d2596e11936896c76192 |
| com.google.errorprone:error_prone_annotations:2.50.0 | 4667724877f1d37a689202da191e23efa7657c62eef93ccdac406eccfe5cdd0a |
| com.google.code.gson:gson:2.15.0 | 96d3dd843dc2911de01cdabcd50064cb9e860353102a0a78c96fd833d396fc7d |
| com.ethlo.time:itu:1.14.0 | 5cf40ab0cc77828ab2b875b1f3ecd71c8295d7721933476abc2e08fddcea164a |
| com.fasterxml.jackson.core:jackson-annotations:2.22 | 21ddb598807d3a51a876704eb979d9296e1c6a6f47ab1826ff88c6d6a127a2d0 |
| tools.jackson.core:jackson-core:3.2.4 | 494b9f5fccf008042d5a72c5bf00629b144c0ba7362a9864cbb02234c9772651 |
| tools.jackson.core:jackson-databind:3.2.4 | c4af37223d5024f1294a5450598b01b65f30c53d9e906f02c3955ba1fb14a67d |
| tools.jackson.dataformat:jackson-dataformat-yaml:3.2.4 | b5edac76d73f983dee7bc929557aa68c38424b9a3b851caf8a382aaca67a9f32 |
| org.glassfish:jakarta.json:2.0.1 | 52539b39498b86ca9910b0eacc608a8c78de8db3842caa84bc87169372202cc0 |
| jakarta.servlet:jakarta.servlet-api:6.1.0 | 8a31f465f3593bf2351531a5c952014eb839da96a605b5825b93dd54714c48c4 |
| org.slf4j:jcl-over-slf4j:2.0.20 | 32f95628a4baa60ea8a5b052c8cb6e51d07b0fee3e6092414070874f69daf710 |
| org.apache.jena:jena-arq:6.3.0 | 00e6d572d4c565dc53bd4753139f32fd09212d0c715dec3276b639ec994e59b4 |
| org.apache.jena:jena-base:6.3.0 | 145aea9d46a1b76d1cd4fe8d51a56d084f5ece3fa77400fd2b60d9f9bc90b18a |
| org.apache.jena:jena-core:6.3.0 | 17896eee704c2c98157e978979992011bbaff76dca2ace578c0e0523d1c6174f |
| org.apache.jena:jena-dboe-base:6.3.0 | b3cdec5f1a58750463010201421882796adc46000a24eeb567bb98a61a627f4e |
| org.apache.jena:jena-dboe-index:6.3.0 | fae9f62cbbddea385eb1b7e5cad1c4ebb8fb597565ecadb2009401a258be50f0 |
| org.apache.jena:jena-dboe-storage:6.3.0 | cb863d354da0c96b3f7a6a885515ca2b21d31dd26bb336e545a30d22bb6f45fc |
| org.apache.jena:jena-dboe-trans-data:6.3.0 | 30e34dbc37028860e633204645572259d4af028f07012a51d69a419bbd1e57ee |
| org.apache.jena:jena-dboe-transaction:6.3.0 | 2a0d5e864e33aa35b93ef4f8fc8b12d3cf4f73611fca9779355172115670dd86 |
| org.apache.jena:jena-iri3986:6.3.0 | 88bbb1b7212cfea1e29192cd10297bcea3a6af29ec523325592420db352c05f2 |
| org.apache.jena:jena-langtag:6.3.0 | 725d23ed469ba0a8271d3a6326b7491e7044a462fb474cf057c1f4dd9779f099 |
| org.apache.jena:jena-shacl:6.3.0 | 5afbac6b2887ce9a1859cc77abb30a2c08fd314d33d848c99f88d0a451f3e46c |
| org.apache.jena:jena-tdb2:6.3.0 | 89dc74833d91df3804f5cbc04612a570038f1cb9c06c7c2253597c8696393520 |
| org.eclipse.jetty.ee11:jetty-ee11-servlet:12.1.15 | 91715c0262fabb8ee95208a2646d5257bad8f211456f062974cad2f60a4b4d19 |
| org.eclipse.jetty:jetty-http:12.1.15 | 641774717e2fa668ce3a8915c51ce1f4503037a1209620d7bbd074e70b23b7fd |
| org.eclipse.jetty:jetty-io:12.1.15 | b5f940782fe61bb1b51269eba7cadd1afa771e2bd649e1fa48057d1647ec9212 |
| org.eclipse.jetty:jetty-security:12.1.15 | d7f5f68366310075a05596d40ce22e745b7412852112bab8b05d2b092cd565f7 |
| org.eclipse.jetty:jetty-server:12.1.15 | 38a76ffcd2404dad9a5395d35e741934dcff4ae9d9ab34336d3565582ed1f5ef |
| org.eclipse.jetty:jetty-session:12.1.15 | fa13ef70d76f312c4850d9fdaefba7c41a3ccb5a5fe15c54fd1f8710d599c47b |
| org.eclipse.jetty:jetty-util:12.1.15 | 74cb58a645f9d265d8e061b9227ec13c7acbb16c34bd6610eca229f58e928f37 |
| com.networknt:json-schema-validator:3.0.8 | d3f4c61ba35c3543bdf1ab42462bf89721542f4adea5b092ee7b430dfd467181 |
| org.jspecify:jspecify:1.0.1 | 070d75f261fe4c5b8202508366715f7f2d4660f88c8ef7e6d3575e48c9683b66 |
| karabakom-discovery-0.1.0-SNAPSHOT.jar | a46fa911ddf758f14ac4f7e1ddaf2b65f1e5ebf05f6e16a2fc650b0e4160ab24 |
| karabakom-duration-0.1.0-SNAPSHOT.jar | 98bc9fc98485ad2700a0038b982a10b3500af561e0186f323c75e92346c54b6b |
| karabakom-engine-0.1.0-SNAPSHOT.jar | 06c093777123d8ae175b7451757de540b63d818738da8fc7cc04f77348e9c36b |
| karabakom-mcp-server-0.1.0-SNAPSHOT.jar | e65377e670da52a2c38bcd51771dc10880c7841b655250d97bb3eb7375797e59 |
| karabakom-ontology-0.1.0-SNAPSHOT.jar | ac926b249d81da2a443a69825b4f43968b43ab687ae538d056fa63c8ba038af3 |
| karabakom-persistence-0.1.0-SNAPSHOT.jar | 9df5eae8f6f33e38703333322f772cd0d7577815547fc9e8693376cb405b4ad2 |
| karabakom-registration-0.1.0-SNAPSHOT.jar | 4281600dbdab4746f45d3006bfaa37660de676f3401216010c701fd0138912da |
| karabakom-registry-0.1.0-SNAPSHOT.jar | 299012353047119d2aa7aba7d0831b5d6591306ec721736da005ad2679135b88 |
| karabakom-runtime-0.1.0-SNAPSHOT.jar | 9ea6a0a6ce2e532ebfe3397b44e2eae665897774ecbe21cfda81fa866e7b0c3a |
| karabakom-security-0.1.0-SNAPSHOT.jar | 1a5c0632a40b02112bcbbc4991e0589770a0ccfad6f47704833830b51807a071 |
| karabakom-setup-0.1.0-SNAPSHOT.jar | 6aa01a291634bdbe6dc146ea6e24104bcb921921508d1fa753fa6b23638dba4a |
| org.apache.thrift:libthrift:0.25.0 | 0d79412164e2f48dcaab541e23a324dac44ea4574c8aa4ea1261c72fc69e73c0 |
| io.modelcontextprotocol.sdk:mcp-core:2.2.0 | 92859034871b85dde8e2d1523c8d0b5764f282255e6af145e804a6d6419ce672 |
| io.modelcontextprotocol.sdk:mcp-json-jackson3:2.2.0 | 22fdf263183f2b497f58d193716dcac9364233d93df864c2e8319093a13b2f3c |
| com.nimbusds:nimbus-jose-jwt:10.9.1 | 33152ea83ec50d22706fdaf3b07acbcd716f9a68edcabdd7c4d02843cbdcdcf6 |
| com.google.protobuf:protobuf-java:4.36.2 | 0773e72eaf375e1285df330575bfec5bda5da674d544d0e142a17f89c8f754da |
| org.reactivestreams:reactive-streams:1.0.4 | f75ca597789b3dac58f61857b9ac2e1034a68fa672db35055a8fb4509e325f28 |
| io.projectreactor:reactor-core:3.9.0 | 545d1f6da7e326568bbf71b56954785c4a88c4256206bb6f3294b79a7577c792 |
| org.slf4j:slf4j-api:2.0.20 | 7e1446499b359675d8aabe6af2de86b85e72ae8a2a932c0b40d0e5ba57097439 |
| org.slf4j:slf4j-simple:2.0.20 | 8e701404786a4f87219d39d4853c86dfe4e86ae99376a39749df6c08e75022e0 |
| org.yaml:snakeyaml:2.7 | 2e194eba45a67dee19a4e272f4a04b18de8054e9f598b094382f6dae0b0e4b5e |
| org.snakeyaml:snakeyaml-engine:3.0.1 | 0b638c8806112215e02e58e95cbd9e9a69d4bd540991f47553d053919994cc94 |
| com.apicatalog:titanium-jcs:1.1.1 | 2e10d36721b19957ef414555b79507364a31554d282b5e41a54b0108cec8939a |
| com.apicatalog:titanium-json-ld:1.7.0 | 739918b6618da79d99bd39bcf4f9d16cbcb2147a44b686ca8bdb9e4fed2ed231 |
| com.apicatalog:titanium-rdf-api:1.0.0 | 1c414428e51cc08f3147f154d955860422e491c4856d2613bb63797a0450b161 |
| com.apicatalog:titanium-rdf-n-quads:1.0.2 | 325ba3413deb96b7cf7f8c64cd6ed23035e3f8133a7ebb401cd6b763dff889c6 |


## Historical Semantic Discovery regression evidence

The Step 22 harnesses run separately from the MCP profiles. The historical fourth-provider consumer ran through discovery and binding selection with the downstream invocation loop omitted in a temporary driver copy. No synthetic invocation result was manufactured. Other checks retained their original expected assertions.

| Harness mode | Result | Log SHA-256 |
| --- | --- | --- |
| historical-authority-banking | PASS | 8cdf6b4a47633d89d99ab409429af00b4ed7557970780dd21e26ca32b9111e54 |
| historical-authority-cross-domain | PASS | b35d7286d9ededa2346cb234b3d7fe46a9e4a80fa72ef966443d256b8e734516 |
| historical-authority-insurance | PASS | d4b8903fb41aadb9082b8b660ce7eb67908933b4516449de5f620cec6a6d6dcf |
| historical-authority-manufacturing | PASS | 10843a34ddfdca21ec9e1d6a49154b18c658fe58b6a64c56bc56f8cf28fb0787 |
| historical-authority-None | PASS | 9b870c489ac662ec39be791e01f718bcb332683c0d78d10ad4d0c9874cec35aa |
| historical-duration-banking | PASS | 4e48a7eba10447b78352dcc483a73e0cb1e6021b2d5dfb0fb0a08a588f2148b6 |
| historical-duration-cross-domain | PASS | 2b551ac3495c80813b37dd6571d050931a1afe3872db655df62cbc97096f0013 |
| historical-duration-insurance | PASS | 7b90a965c1f2251eea2ccd52a8055f55ed14d28fdf2eba615510347df25fdb03 |
| historical-duration-manufacturing | PASS | d75f52255cc3111f421b939a060d9eae9cfe2e8a16209cad8956ee58ef9144c3 |
| historical-duration-None | PASS | 9432eab182ee45c5e7c8c06f9c22bac844efd623ce3a4578ea727fd5d5116ce6 |
| historical-edition | PASS | 66f1b9e9f9c5fb7d6f1a7ae26b73c47518060a9f94518ee4d524412afafd869c |
| historical-fourth | PASS on renewed-token rerun | 29eb0fa4da7315d9979477e4f7a6f22ff97a372951835d15ae7df471e5b1d001 |
| historical-gold | PASS | ef354e828bfadeb69d5856d965f5f572a9bbb44b0f0ae2e4d206263b98519d24 |
| historical-mapping-banking | PASS on renewed-token rerun | b0d27502e25503df1b24edee7f4559d8b1b816612c9e62b4e729492e36754921 |
| historical-mapping-insurance | PASS | b6ff2f06195644c2d3d7e62ca408483693cbf5d55125e6c2a5d31218f79ba647 |
| historical-mapping-manufacturing | PASS | 4300d20f10787281218619e70661a5d5b5e7cf8c99f65b86f49008e03624cba2 |
| historical-mapping-None | PASS | af4f7bbe17264f707791ccd86079c6b0cc3d0726ada585aaa9147089145b86d7 |


Renewed-token evidence: serial-fourth.log, SHA-256 `37c1cffa154afcf89aa93f98b076ef7c9af347324a34ff3bed9b4f54f2d254a9`.

Renewed-token evidence: serial-mapping-banking.log, SHA-256 `341c2c302e89f8d98f2ab1af88d484d927f7f3e1aa3136b3704aa716a10e3eee`.

## Conformance scenario ledger

These counts are the unmodified official client verdicts. The applicability column concerns the packaged semantic server. Dedicated HTTPS or isolated checks are reported above.

| Scenario | Passed checks | Failed checks | Applicability |
| --- | --- | --- | --- |
| server-stateless | 21 | 4 | Mixed mandatory and fixture-dependent |
| completion-complete | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tools-list | 4 | 0 | Applicable |
| tools-call-simple-text | 1 | 1 | Real text verified separately |
| tools-call-image | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tools-call-audio | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tools-call-embedded-resource | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tools-call-mixed-content | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tools-call-error | 1 | 1 | Real errors verified separately |
| tools-call-with-progress | 1 | 1 | Unsupported optional capability or runner-specific tool |
| server-sse-multiple-streams | 0 | 1 | Unsupported optional capability or runner-specific tool |
| resources-list | 1 | 1 | Unsupported optional capability or runner-specific tool |
| resources-read-text | 1 | 1 | Unsupported optional capability or runner-specific tool |
| resources-read-binary | 1 | 1 | Unsupported optional capability or runner-specific tool |
| resources-templates-read | 1 | 1 | Unsupported optional capability or runner-specific tool |
| sep-2164-resource-not-found | 2 | 1 | Unsupported optional capability or runner-specific tool |
| prompts-list | 1 | 1 | Unsupported optional capability or runner-specific tool |
| prompts-get-simple | 1 | 1 | Unsupported optional capability or runner-specific tool |
| prompts-get-with-args | 1 | 1 | Unsupported optional capability or runner-specific tool |
| prompts-get-embedded-resource | 1 | 1 | Unsupported optional capability or runner-specific tool |
| prompts-get-with-image | 1 | 1 | Unsupported optional capability or runner-specific tool |
| dns-rebinding-protection | 0 | 2 | Applicable, incompatible HTTP/TLS fixture |
| caching | 1 | 6 | Applicable tools subset |
| input-required-result-basic-elicitation | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-basic-sampling | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-basic-list-roots | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-request-state | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-multiple-input-requests | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-multi-round | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-missing-input-response | 1 | 0 | Unsupported optional capability or runner-specific tool |
| input-required-result-non-tool-request | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-result-type | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-unsupported-methods | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-tampered-state | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-capability-check | 1 | 1 | Unsupported optional capability or runner-specific tool |
| input-required-result-ignore-extra-params | 1 | 0 | Unsupported optional capability or runner-specific tool |
| input-required-result-validate-input | 0 | 0 | Unsupported optional capability or runner-specific tool |
| tasks-lifecycle | 1 | 8 | Unsupported optional capability or runner-specific tool |
| tasks-capability-negotiation | 0 | 1 | Unsupported optional capability or runner-specific tool |
| tasks-wire-fields | 1 | 3 | Unsupported optional capability or runner-specific tool |
| tasks-request-state-removal | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tasks-mrtr-input | 1 | 3 | Unsupported optional capability or runner-specific tool |
| tasks-request-headers | 1 | 4 | Unsupported optional capability or runner-specific tool |
| tasks-dispatch-and-envelope | 1 | 8 | Unsupported optional capability or runner-specific tool |
| tasks-status-notifications | 0 | 0 | Unsupported optional capability or runner-specific tool |
| tasks-required-task-error | 1 | 1 | Unsupported optional capability or runner-specific tool |
| tasks-mrtr-composition | 1 | 1 | Unsupported optional capability or runner-specific tool |
| json-schema-2020-12 | 1 | 1 | Pending upstream, local schemas checked separately |
| http-header-validation | 1 | 4 | Pending upstream, mandatory header behavior checked over TLS |
| http-custom-header-server-validation | 1 | 5 | Unsupported optional capability or runner-specific tool |


## Independent review, corrections and evidence limits

A fresh architecture reviewer examined actual service ownership, lifecycle, graph selection, grants, current publication and related-field visibility. No mandatory architecture or authorization defect was found in the paths reviewed. A separate protocol reviewer examined the pinned CLI, normative specification, SDK and the recorded failure details. That review identified the false-positive driver exit, the raw HTTP/TLS limitation and the excessive initial scope challenge. Dedicated assertions verified header case, whitespace, encoded name and error responses. No production authentication bypass, grant change or dependency change was introduced. A third independent reviewer inspected the complete results and matrix. The installation table now distinguishes the completed MCP workflow from the failed cross-domain installation, and the historical visibility evidence is qualified below. Current operating documentation now explains the scope-selection limitation and gives an executable workflow. Historical reports and ADRs remain intact.

Two long-running historical fixtures exhausted their originally issued 600-second tokens. The fourth-provider and banking mapping retries used an in-memory disposable issuer to renew the same client, scope and audience, preserving the original 600-second validity interval and all production verification. The original packaging run also exited 1 on a cross-domain manufacturing REST 503 after all 13 transition checks. Its temporary fixtures were released on exit. Banking passed the subsequent scoped packaging run. Cross-domain manufacturing failed again in package-tail.log and a third time in package-target.log. The last run failed on the first class query, ItemBatch, after four expected positive and negative field checks. Later class assertions in that run were NOT_RUN. The application returned HTTP 503 PERSISTENCE_FAILURE. JFR recorded ReasoningEngine.checkBudget throwing a ReasoningException during Tdb2KnowledgeStore.compareOutputClasses for the expired preparation budget. The JetBrains debugger endpoint was unavailable. The JFR trace identifies the timeout in that execution. Attribution to an MCP implementation change is unproven. No deadline, reasoning behavior or acceptance threshold was changed. The first governed run used a different archived banking fixture and failed its historical member count. The rerun matched the retained digest. The first cold native comparison used a raw serialization digest and failed. Graph-isomorphism verification passed. Initial concurrent banking and cross-domain runs hit client timeouts, and constrained-CPU reruns returned DISCOVERY_UNAVAILABLE on the semantic search. Banking passed a normal retry. Cross-domain completed the full workflow with the same packaged application and Flight Recorder enabled. Earlier workflow failures remain unexplained individually. All five independent clients subsequently passed a paired REST and MCP search using the class actually returned by label lookup. Each attempt remains in the evidence directory. The first supplemental challenge control also used an identity absent from that local fixture; the corrected run used the enabled limited consumer.

## Final acceptance matrix

Every numbered row is mandatory. Protocol limitations and failed attempts remain visible in their own evidence records.

| ID | Requirement | Class | Method / evidence | Outcome | Limitation |
| --- | --- | --- | --- | --- | --- |
| Q01 | Architecture and module boundaries | Mandatory | reactor.log, source review | PASS | None |
| Q02 | Java 27 reactor regression | Mandatory | test-identities.json | PASS | None |
| Q03 | MCP protocol compliance | Mandatory | official.log, wire-sentinel.log, challenge-final.log | FAIL | Official runner exit 1. See scenario ledger and OAuth failure. |
| Q04 | Three-tool production catalog | Mandatory | installation logs, wire-sentinel.log | PASS | None |
| Q05 | Versioned tool contracts | Mandatory | installation logs, independent schema validation | FAIL | Blank labels and malformed language tags pass the advertised schema. |
| Q06 | OAuth interoperability | Mandatory | challenge-final.log, security.log | FAIL | Requesting the complete challenge scopes fails for a restricted machine. |
| Q07 | Machine-client authentication | Mandatory | ResourceServerTest, security.log | PASS | None |
| Q08 | Route-specific audience isolation | Mandatory | security.log | PASS | None |
| Q09 | Scope and local grant enforcement | Mandatory | wire-sentinel.log, security.log | PASS | None |
| Q10 | Zero Trust controls | Mandatory | security.log, independent source review | PASS | Reviewed application and fixture scope. |
| Q11 | Semantic Discovery | Mandatory | historical runs and reactor | FAIL | All 17 legacy discovery modes passed within scope. The additional mandatory packaged sector class query failed three times. |
| Q12 | REST/MCP semantic parity | Mandatory | installation logs, governed-final.log, authority-duration.log | PASS | Paired successful results across all five installations, including the class returned by exploration. Earlier cross-domain searches timed out. The failing legacy sector fixture does not establish parity for that request. |
| Q13 | Concept exploration | Mandatory | installation logs, ConceptExplorer tests | PASS | Direct asserted ontology relationships only; see Q05 for invalid inputs. |
| Q14 | TBox/ABox isolation | Mandatory | ConceptExplorerIntegrationTest, installation logs | PASS | None |
| Q15 | Authorized current description | Mandatory | installation logs, governed-final.log | PASS | None |
| Q16 | Related-resource authorization | Mandatory | cold-final.log, governed-final.log | PASS | None |
| Q17 | Historical description denial | Mandatory | membership-probe.log, contracts-context.log, governed-final.log | PASS | None |
| Q18 | Historical discovery compatibility | Mandatory | governed-final.log, authority-duration.log | PASS | None |
| Q19 | Five installations | Mandatory | installation table | FAIL | All five MCP workflows completed. The cross-domain installation failed its historical manufacturing REST class assertion. |
| Q20 | Thirteen composition transitions | Mandatory | packaged.log | PASS | None |
| Q21 | Five historical recoveries | Mandatory | recovery.log | PASS | None |
| Q22 | Combined cold restore | Mandatory | cold-final.log | PASS | None |
| Q23 | Knowledge Store integrity | Mandatory | post-read graph-isomorphism check | PASS | Graph isomorphism permits blank-node relabeling. |
| Q24 | Runtime Registry | Mandatory | insurance.log, RuntimeRegistryTest | PASS | None |
| Q25 | Combined HTTPS lifecycle | Mandatory | security.log, McpFoundationTest | PASS | None |
| Q26 | Independent MCP workflow | Mandatory | installation logs | PASS | Preconfigured scopes and fixture grants. See Q06. Cross-domain passed on retry. |
| Q27 | Operational security | Mandatory | security.log, concurrent projections, rate and byte limits | PASS | Bounded single-JVM workload. |
| Q28 | Audit | Mandatory | banking profile, ResourceServerTest, security.log | PASS | None |
| Q29 | Packaged runtime | Mandatory | runtime.json, seven packaged cases | FAIL | All seven MCP cases completed. The separate historical packaged sector check failed. |
| Q30 | Dependency convergence | Mandatory | reactor.log | PASS | None |
| Q31 | Dependency vulnerability assessment | Mandatory | osv.json | PASS | Known OSV Maven advisories for shipped external coordinates only. |
| Q32 | Licensing | Mandatory | identical binary hashes, Step 23.2 licensing record | PASS | Licensing evidence reused for identical external binaries. |
| Q33 | Documentation consistency | Mandatory | operator guide and ADR review | PASS | None |
| Q34 | Engineering quality | Mandatory | source review, SPDX check, reactor | PASS | None |
| Q35 | Protected artifacts | Mandatory | files.json, protected.json, preservation verification | PASS | Ignored IDE time counter and concurrent Git remote HEAD metadata additions recorded. |
| Q36 | Git index preservation | Mandatory | index.json, journal.jsonl, closing inspection | PASS | None |


## Repository preservation and reproducibility

Filesystem inspection identified a standard .git directory and its sole raw index, with no linked worktree, alternate index or shared index. Before the first Git process the original and external copy matched in all 4,214 files, including ignored outputs, private Git metadata and untracked work. The recursive HEAD tree matched all 804 stage-zero path, mode and blob entries. Entry status contained 22 unstaged tracked changes and 6 untracked paths. The original staged diff was empty. Guarded Git processes in both checkouts used GIT_OPTIONAL_LOCKS=0, core.longpaths=true, --no-optional-locks, diff.autoRefreshIndex=false, core.fsmonitor=false and core.untrackedCache=false. The journal records both index hashes immediately before and after each Git process. Original and copy raw index SHA-256 at entry and close: `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb`.

The retained protected manifest SHA-256 is `116d2ddd080d475eee5ee06c8b8bf552ef9496fa745f169a94ba131c6518d48f`. All 349 ontology files and three Semantic Discovery reports matched. The original operator-guide bytes precede the new text. The IDE also updated the ignored .idea/workspace.xml TaskManager workItem duration during this activity. Its entry SHA-256 was `a9514077fb4b9aa9088f6bba140287fec72e6224f39059a0c9f38f6e50ea90df`. The external copy retains its entry bytes. The closing comparison verifies that only the time counter differs and records its observed final hash. The IDE edit was preserved. Two new private Git metadata files appeared during qualification, .git/refs/remotes/origin/HEAD and its reflog under .git/logs/refs/remotes/origin/HEAD. Their creation and write timestamps were 16:50:12 UTC. The symbolic ref points to origin/main and the reflog message is fetch. The verification agent issued no fetch or remote update. The process responsible was not identified. The first closing comparison flagged both additions. The final comparison retained their exact observed hashes independently of the entry inventory (concurrent-ref.json) and verified every original file. Apart from the documented guide and IDE time counter, all original entry files retained their bytes. No staging, commit, deletion, ontology modification or change to a historical report occurred. Created `docs/analysis/mcp-discovery-server-final-acceptance.md`. Modified `docs/semantic-discovery.md`. Removed no files. The existing IDE and user edits were retained.

| Protected Step 23 evidence | SHA-256 |
| --- | --- |
| mcp-architecture-and-protocol-design.md | e0d494e5a52161baf52b3fa581620359631e1d2410159697bda1688389f30515 |
| mcp-authentication-authorization-acceptance.md | f66e7a08f956810d3f0b4d4496bdb54ec4405b9bcab158946fed07da0e28b6f8 |
| mcp-semantic-discovery-acceptance.md | 3350a37f3abed7e201516d7e17df4c2ddac0d83e16952fbe6dd52ae321b4f3b7 |
| mcp-semantic-exploration-acceptance-closure.md | 38d293b2f18afc73bfc0aa878e50c4d114e00e9c7acb0459d43b169cfe921aea |
| mcp-semantic-exploration-acceptance.md | ec667867e768628224f2ecf48193ced86c241137dc10fc2dff298ae43dcd409c |
| mcp-server-foundation-acceptance.md | 1637ffc29bf65b3be256f7a6b858db0a15b1c76ffb08019302b2c69a71e90458 |


A disposable diagnostic sector fixture remains outside the repository at %TEMP%/kb236-rest-b99upyu0. Automatic command review blocked deletion of that directory. It contains temporary fixture TLS material. The local evidence root is `%TEMP%/kb236-final`. Commands run from its verified copy with JAVA_HOME set to Temurin 27 and Python bytecode writes disabled. `work.py` records per-process argument vectors; `historical.py` runs the legacy discovery scenarios with provider invocation omitted; `focused.py`, `auth.mjs`, `challenge-final.py`, `wire-sentinel.py` and `cold-final.py` record the supplemental client arrangements. `check.py` records the preservation procedure. Credentials were generated per disposable installation. The following repository commands reproduce the core checks after the protected preflight. Use the retained Step 22.5 final banking directory, Step 18.3 originals and their archives. For the historical package driver, execute verify.py up to the final discovery/qualify.py subprocess, then exercise the historical discovery driver with its separate invocation loop omitted as described above.

```text
mvn -o -B -ntp clean verify dependency:tree -Dscope=runtime
python -X utf8 -B tests/packaging/verify-mcp.py
python -X utf8 -B tests/packaging/verify-mcp.py --mapping-fixture <Step22.5-final-banking>
python -X utf8 -B tests/packaging/discovery/mcp_parity.py
python -X utf8 -B tests/packaging/verify-upgrade.py qualify . <originals> <archives>
```

| Evidence file | SHA-256 |
| --- | --- |
| membership-probe.log | dbc02b55563601ed9b783e2e16de24579aa35466d410a446f21762a0336abfac |
| superseded.log | f98a769fa79c4d123cc66d9d6b4cd292521de18dbefcddc5c24b42f5c62b6784 |
| superseded-detail.log | b27184ff5a1978b061b06ef4034a25617ec59d44ea8c7da3166e5c5d6ec0b833 |
| concurrent-ref.json | 6a887b6dcf31753e730e404daad0d3aece1842dd289f2b0582695ac7e0f3acfa |
| package-target.log | 9ec46bbd7c81d9bfd705104ef83758e5b0a01ef1e19826949dc9a12cc69357e5 |
| sector.jfr | 29b86d5ab0b01e6fe53ff6d33d45fc755278fcdc481baca960fcc59c5d566193 |
| owl-new.log | a7cbfebbfafbd6ff0416d44bf75d1aa44ba02805fb114bdf8da17d36ae967b1c |
| owl-previous.log | aa6c3f01e936b6ae21578c0ece5642d7464f859197f2b32669f57cbb14ea127d |
| class-parity-native.log | e07964dcf13227f7a01ef13705463b7c8e15ec5994c992040fadef69e967324f |
| class-parity-banking.log | 9e2474350c26f9c0c37a6b92e7f49d82d2588444aa0f13abb7ca972b17ecea0e |
| class-parity-insurance.log | 7173c76b4abf8c92cbc43828e40c04ab926d6b10e93e4dad204a741e3eda68e6 |
| class-parity-manufacturing.log | c2425e6253eb908e9129ab88d1bfab69fcee7a7337dd3d84f124ead72c0839d5 |
| class-parity-cross-domain.log | ac31b35dd9737c4d9c3ef2b9cd40f8ffab099a71ee51befb7a3082923383a0cc |
| package-tail.log | a3fa86f958a97911c988a3d88f368dfc70657911552b3c5244ec33ed417a0676 |
| documented-probe.log | cc28daf329f0753402b7f865d5892aedc7407afb0f4625ed47e8205a4c6ded53 |
| historical-identities.json | 220a9095dd0cc8efcb3d475dcf94b49e2d8c3fea52e7f4263b0a88ed20080aa5 |
| architecture.json | 894456b29169adeadf7a51d3a2f5d2adfed8a0c62353b3880155db8e26935346 |
| contracts-context.log | 57648d624e217d56d6afbfb23c1f3b7654a39eb11ae5ca0986118422209f5837 |
| reactor.log | 31dbb45c9cfe66a8bb8e55738fae388c091ce571212102bdd16c7e9b2185cb75 |
| runtime.json | ed43d0de0a76fd8339764c779c4f6f169129f00a02143e2b3227690b9b308366 |
| osv.json | ff80cc2c27f7254e8d12f9e56d705499b467352c5cb2d4505a2228dc171093d9 |
| test-identities.json | 103d41a6f748b6a98723293fd9d4e7b4fff04d6a7e1050e257a84f33c55b0388 |
| packaged.log | 9861ed0e0a196496868aedad26573a0a94b633a751b433e1a1af7a3d4419125f |
| recovery.log | c4c51c92fa8c564f9ca5d7fd06aa175f0343743b70760646ef123080ab829292 |
| authority-duration.log | b10c980f6d9e0dd9d15a69833d54fe7b8df4ab8dd1fd01aae867faeafc93e0fd |
| governed-final.log | d5be7b67d494d193dc6a0ebdc6fcf281d8ded172ab9e9fb011f3e1982388f576 |
| cold-final.log | 67793250dfe3dfa4d93f061ccfc31825fd4fa6f1f94523b0f3029b64c7f0c713 |
| security.log | 6a5c8064cbc4d2898e854e4ebfb262f1547e3b7692937d4bcfa1eaaf80d0365f |
| official.log | 553025660c4164b7f01050af570b17c200c3562563b373ade2f004d65b91888f |
| wire-sentinel.log | 6db7f48f2d9181812bfe1ed7ca073772d45060a70cd8cb0563592915a103c682 |
| challenge-final.log | 07bc42c89f925b34ca73ff428293eecdacd4bbf99a00e2bd9667595655e67358 |
| files.json | f29b15492037a2e1bb936b6a38ca9045fcfb8173c9944b020ab79d96260b2e54 |
| native-final.log | 18e83c86c242334c93dd941360794a2dae790065df99c68a2c3edb0b4ff4baff |
| banking-serial.log | 0c45c8f3de9e705d1255496f62bc99278593791109f8fecc9b63cdf01a3e802a |
| insurance.log | 4a3f55e948240302f8c93a37748037a7be90ab977403b485801679ebae5a7f24 |
| manufacturing.log | 48dd214dd1c47074097a2f431accd6da465a991526c6930000fc81082e9a88f3 |
| cross-diagnostic.log | bcf7a4857cbb17b206886b8321a273dc52c277c8ee9ee2675489f61c3abb40cb |


## Reproducing the scope and schema failures

The following example uses the packaged fixture's temporary client registration and trusted TLS context. Save it as a temporary Python script and run it from the reactor root after building. The assertions reproduce the two wire-contract failures observed in this qualification. They make no changes to the installation's access policy.

```python
import importlib.util
import json
from urllib.parse import urlencode

spec = importlib.util.spec_from_file_location("fixture", "tests/packaging/verify-mcp.py")
fixture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fixture)

def check(profile, api):
    status, headers, _ = fixture.protocol(api.tls, api.resource, "server/discover")
    assert status == 401
    challenge = fixture.challenge(headers)
    form = urlencode(dict(grant_type="client_credentials", resource=api.resource, scope=challenge["scope"]))
    auth = fixture.basic("limited", api.clients["limited"])
    status, _, raw = fixture.request(api.tls, api.endpoint, "POST",
        {"Authorization": auth, "Content-Type": "application/x-www-form-urlencoded"}, form)
    assert status == 400 and json.loads(raw)["error"] == "invalid_scope"
    limited = api.token("limited", api.resource, "discovery:read")
    assert fixture.protocol(api.tls, api.resource, "server/discover", limited)[0] == 200
    token = api.token("catalog", api.resource, "concepts:read describe:read discovery:read")
    _, _, raw = fixture.protocol(api.tls, api.resource, "tools/list", token)
    tool = next(t for t in json.loads(raw)["result"]["tools"] if t["name"] == "semantic_concepts")
    schema = fixture.Draft202012Validator(tool["inputSchema"])
    for args in ({"mode": "LABEL", "value": " "}, {"mode": "LABEL", "value": "asset", "language": "bad_tag!"}):
        schema.validate(args)
        code, _, raw = fixture.protocol(api.tls, api.resource, "tools/call", token, tool["name"], args)
        result = json.loads(raw)["result"]
        assert code == 200 and result["isError"] and result["content"][0]["text"] == "INVALID_REQUIREMENT"

fixture.fixture_cases = check
fixture.exploration_cases = lambda profile, api: None
fixture.run("native")
```

The runner invocation inside the corresponding authenticated native fixture was:

```text
npm install --ignore-scripts --no-audit --no-fund --save-exact @modelcontextprotocol/conformance@0.2.0-alpha.12
node --import <absolute-auth-module-file-URL> node_modules/@modelcontextprotocol/conformance/dist/index.js server --url <canonical-test-resource> --requirements 2026-07-28 -o <temporary-results>
```

The wrapper restricted fetch authorization to the exact canonical resource and disabled redirects. It received the full-scope token from the fixture issuer in the child environment and trusted only the additional disposable CA via NODE_EXTRA_CA_CERTS. For the isolated runs, substitute `--spec-version 2026-07-28 --scenario <name>` for `--requirements 2026-07-28`. Preserve the inner runner return code independently from the fixture exit.

## Final disposition and Step 24 readiness

Step 23.6 and Step 23 remain **FAIL** on challenge-directed least-privilege interoperability, advertised concept-input validation and the required cross-domain manufacturing REST regression. A disposition or correction must preserve the three independent permission combinations and authorization before protocol parsing. Step 24 remains on hold. Steps 1–22.8.2 remain accepted. Ecosystem Integration, free Studio, Production Readiness, the independent demo repository and first public release retain their roadmap positions. AEG remains on standby. CLI has no autonomous phase. Commercial clients, delegated or additional issuer profiles, dynamic keys/grants, provider execution, unrestricted RDF, direct historical detail, distributed limits, HA and production load remain outside this qualification.
