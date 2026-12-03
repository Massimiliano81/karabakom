# Step 23.5 semantic exploration qualification

## Installation and application contract

The HTTPS companion registers three static tool definitions. Nimbus verifies the machine token for the exact resource audience. The verified token and enabled local consumer grant must both authorize the named operation. Listing checks the intersection for each tool. Resolution checks it again before the SDK validates arguments. Each application entry checks the grant. Registration supplies the same semaphore, size limit and rate budget used for discovery. The MCP listener obtains no dataset or separate lease store. [ADR 0024](../adr/0024-semantic-exploration.md) extends [ADR 0023](../adr/0023-mcp-resource-server.md).

| Tool | Scope and local permission | Result |
| --- | --- | --- |
| `semantic_search` | `discovery:read` | Existing semantic matching, historical compatibility evidence and authorized candidate projection. |
| `semantic_concepts` | `concepts:read` | One deterministic page from the installed ontology closure. Exact identifier lookup and lexical label search return annotated concepts. Superclass, subclass and outgoing equivalent-class modes return one page of directly asserted named neighbors. |
| `semantic_describe` | `describe:read` | One current published offering, contract or binding revision under the applicable consumer resource grants. |

`DiscoveryService.concepts` and `DiscoveryService.describe` accept a verifier-bound principal and correlation identifier. The concept method calls the store owner's read-locked installation ontology and delegates to `OntologyLookup` and `ConceptExplorer`. Neither application service depends on MCP, Jetty or Servlet classes. Studio can use these APIs for ontology selection and detail views with its own authenticated entry point and workload controls.

### Isolation and visibility

The offline installation resolves the selected roots and imports into immutable family graphs. The ontology union selects `GraphRole.ONTOLOGY`. Module selection matches the exact installed graph IRI and checks its role using the descriptor inventory before building the query scope. Enrichment, labels, controlled individuals and direct edges share this scope. No inferred model is opened. The isolation regression also composes an enterprise subject with a subclass edge to a real ontology class. Its identifier and edge remain hidden, including when a caller names the assertion graph explicitly. Persistence reads the installation engine separately from active and historical enterprise graphs.

| Resource | Publication and related-resource checks | Fields |
| --- | --- | --- |
| Offering | Exact grant, current visible candidate, matching owner, role and contract grants. Active lease or permitted catalog membership. | Composition, snapshot, kind, requested revision, current contract. |
| Contract | Exact grant and current contract type in a visible candidate. Each parameter requires its own grant and asserted current parameter type. | Common identity fields and sorted parameter identifiers. |
| Binding | Exact grant, owner, current offering and implementing contract in a visible candidate. Operation grant controls protocol projection. | Common identity fields, contract and recognized protocol when available. |
| Provider, capability, dataset, agent | No independent direct description contract in this step. | Unsupported kind rejected. Search retains its qualified projections. |

The parameter array is empty on offering and binding details. The current model is the only enterprise query input for detail selection. The separate historical reference model remains available to compatibility evaluation in search. Omitted resources and nonexistent revisions give the same detail error. An authorized historical reference in search cannot be dereferenced through this tool. The resource service rechecks the head before returning a successful observation.

### Contracts, operational limits and errors

[Exploration schema components](../exploration-v1.yaml) are packaged and advertised as closed input and output schemas. [Search components](../discovery-v1.yaml) retain their existing contract. Every definition is read-only and closed-world. The SDK validates arguments and structured outputs. Clients independently validate results and compare parsed text to structured JSON. Annotation and provider values are inert data.

Label matching considers asserted label predicates and supports an exact language tag and asserted classification before pagination. Matches order by exact, prefix and substring rank then IRI. Annotations preserve lexical form and original language. A missing definition yields no definition annotation. Hierarchy and equivalence observations are direct assertions. Matching a label neither runs inference nor establishes semantic compatibility. Page size is 1 through 32 (default 16), offset 0?4096. `hasMore` signals additional matches. The numeric ceiling can require a narrower query. Explicit lookup is one page at offset zero. Each request uses one explorer operation, with at most 16 component queries, 4,096 rows per query and 8,192 cumulative rows under the installation deadline. The resource path inspects a bounded grant model, at most 8,192 triples under the store budget, and the installation candidate ceiling. Neither path invokes a provider.

| Condition | Observation |
| --- | --- |
| Missing token or wrong audience | HTTP 401 with bearer challenge. |
| No supported signed scope or no enabled matching local permission | HTTP 403. Scope failure carries the insufficient-scope challenge. |
| Hidden tool called by an admitted consumer | SDK unknown-tool error. Audit records the fixed operation and scope or resource denial. |
| Malformed arguments, extra identity or unsupported kind | Redacted SDK schema error. Semantic validation can return an allowlisted argument error. |
| Valid concept search without matches | Successful empty result. |
| Unknown, pending, withdrawn, historical or unauthorized resource | Tool error `RESOURCE_NOT_AVAILABLE`. |
| Workload, head or transport failure | Shared `RATE_LIMITED`, `DISCOVERY_LIMIT`, `DISCOVERY_TIMEOUT`, `STALE_SNAPSHOT` and controlled unavailable errors. Transport size, rate and capacity errors retain their existing HTTP mappings. |

HTTP retains TLS, Host/Origin checks, bounded UTF-8 request and response processing, private no-store responses and request-local audit correlation. The outer limiter and the shared discovery workload counter apply independently. A successful application audit precedes serialization and network delivery. [Operating guide](../semantic-discovery.md#concept-lookup-and-current-resource-descriptions)

## Verification

The clean reactor with Temurin 27.0.1.0.2 passed **670 tests**, with zero failures, errors or skips. Surefire class/name pairs include all 665 identities in the retained manifest and the three additions named in Step 23.4. The two new tests exercise pre-pagination language selection, asserted equivalent classes and mixed-graph isolation. The complete run includes the previously corrected UTF-8 transport test. Dependency convergence passed. The 65 packaged dependency names match the retained inventory. All 55 external runtime coordinates and JAR hashes match. A fresh OSV Maven batch query for the exact coordinates returned zero matches. Stable-version and licensing evidence is reused from Step 23.4 for these identical binaries.

Independent review found an all-graph statistics scan during module selection, filtering anonymous equivalent expressions after paging, inadequate offering and contract detail, missing hidden-tool denial audit, input-schema cross-field differences and lost operational error codes. The corrections preceded the clean reactor. Independent re-review found no remaining mandatory blocker in those paths. During focused verification a mixed-graph fixture initially tried to redefine a packaged subject. The store correctly rejected it. The corrected test asserts an enterprise-to-ontology edge and exercises both exact lookup and incoming-edge isolation.

| Artifact | SHA-256 |
| --- | --- |
| Clean reactor and runtime dependency tree | `67026bd18f274d9b4aac99344bb5e830faf65de5ad8890d429fcb2634dc9c21c` |
| Qualified MCP application JAR | `b3b160c040aa84a0364698deda66c5ebc800e905afeb4679e92d87450ce0c7e1` |
| OSV coordinate/result pairs | `0199170c99bbf536297d39e3b45a395797b2537408e9d7dd38bd8e96cc4a5ce7` |
| Protected-file SHA-256 manifest | `116d2ddd080d475eee5ee06c8b8bf552ef9496fa745f169a94ba131c6518d48f` |

## Independent packaged client

The Python client discovered the protected endpoint through its HTTP 401 challenge, retrieved path-specific Protected Resource Metadata and issuer metadata, then obtained a client-credentials access token for the exact resource. It verified authenticated server discovery, inspected the private tool catalog and compared complete search projections with the REST endpoint under a separately issued REST token. Credentials and transient addresses are omitted.

The following manufacturing observations use the actual packaged request arguments and returned fields. The acquisition of the ontology identifier starts with the English label. The fixture already knows its formal input and output contract requirements. It uses the returned concept and composition to complete the search. No provider operation follows.

**Concept lookup request** (client JSON-RPC payload).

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
    "name": "semantic_concepts",
    "arguments": {
      "mode": "LABEL",
      "value": "software system",
      "language": "en",
      "type": "OWL_CLASS"
    }
  }
}
```

**Concept result** (complete structured content).

```json
{
  "composition": "43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a",
  "concepts": [
    {
      "iri": "https://karabakom.org/karabakom/ontology/asset/SoftwareSystem",
      "types": [
        "OWL_CLASS"
      ],
      "annotations": [
        {
          "role": "LABEL",
          "value": "software system",
          "language": "en"
        },
        {
          "role": "COMMENT",
          "value": "Coherent digital resource implemented in software.",
          "language": "en"
        }
      ]
    }
  ],
  "related": [],
  "hasMore": false
}
```

**Search arguments** (same client and MCP envelope).

```json
{
  "composition": "43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a",
  "protocols": [
    "REST"
  ],
  "inputs": [
    {
      "meaning": "urn:fixture:factory:systemRef",
      "identifierScheme": "urn:fixture:factory:plantMachineKeys",
      "subjectKind": "urn:fixture:factory:machine"
    }
  ],
  "outputs": [
    {
      "meaning": "urn:fixture:factory:temperatureValue",
      "temporalBasis": "urn:fixture:factory:sampleTime",
      "datatype": "http://www.w3.org/2001/XMLSchema#decimal",
      "unit": "urn:fixture:factory:degreeCelsius",
      "dataset": "urn:fixture:factory:panel:1",
      "schema": "urn:fixture:factory:sampleSchema1",
      "element": "urn:fixture:factory:sampleField",
      "grain": "urn:fixture:factory:oneMachineAtInstant"
    }
  ],
  "requiredOutputClass": "https://karabakom.org/karabakom/ontology/asset/SoftwareSystem",
  "includeUnavailable": true
}
```

**Compatible search candidate** (selected fields).

```json
{
  "offering": "urn:fixture:factory:panel:Offer1",
  "capability": "urn:fixture:factory:temperature",
  "contract": "urn:fixture:factory:sampleContract1",
  "binding": "urn:fixture:factory:panel:Binding1",
  "outcome": "ESTABLISHED"
}
```

**Description arguments and complete structured content**.

```json
{
  "kind": "CONTRACT",
  "iri": "urn:fixture:factory:sampleContract1"
}
```

```json
{
  "composition": "43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a",
  "snapshot": "fb6ec2fd-0188-45b3-b4b7-7a59d6358fc9",
  "kind": "CONTRACT",
  "iri": "urn:fixture:factory:sampleContract1",
  "parameters": [
    "urn:fixture:factory:sampleKey",
    "urn:fixture:factory:sampleTime",
    "urn:fixture:factory:sampleValue",
    "urn:fixture:factory:sourceSystem"
  ]
}
```

**Description arguments and complete structured content**.

```json
{
  "kind": "BINDING",
  "iri": "urn:fixture:factory:panel:Binding1"
}
```

```json
{
  "composition": "43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a",
  "snapshot": "fb6ec2fd-0188-45b3-b4b7-7a59d6358fc9",
  "kind": "BINDING",
  "iri": "urn:fixture:factory:panel:Binding1",
  "protocol": "https://karabakom.org/karabakom/ontology/interface/REST",
  "contract": "urn:fixture:factory:sampleContract1",
  "parameters": []
}
```

### Profile outcomes

| Packaged installation | Result |
| --- | --- |
| Native | PASS. Discovery-only catalog, scoped full catalog, current detail workflow, negative identity override and signed scope without a local grant. Restricted candidate inventory and preferences matched REST. Alternating transports exhausted the shared minute budget, followed by a successful retry. |
| Banking | PASS. Historical schema pins and hidden schema elements matched REST. The installed OMG LCC family returned the Swedish label Åland and its original definition. The client verified the output schema and equivalent text. The audit verifier linked application results to grants by operation, verified client and UUID. |
| Insurance | PASS. Both protocols observed a real runtime registration and subsequent lease expiry on the same registry. The authorized publication inspection succeeded. |
| Manufacturing | PASS. The installed SAREF4INMA family returned `ItemBatch`. Direct and superclass output criteria matched REST, while an incompatible class produced an empty candidate set. |
| Cross-domain | PASS. The selected combined composition exposed the SAREF class. Concurrent consumers received their own projections, and bound and unbound discovery results matched REST. |
| Security | PASS. Disabled-by-default operation, protected HTTPS startup, challenge and metadata, audience, local grant and scope failures, safe routing, transport limits, key-source failure and shutdown. Java transport tests additionally cover simultaneous principals, malformed UTF-8 and response byte budgets. |
| Governed publication | PASS. The retained banking archive supplied historical mapping compatibility evidence. An exact-granted offering was unavailable while pending, describable after publication and unavailable again after withdrawal. The independent client verified the same current-state transitions through REST/MCP search. |

All five installation clients obtained an ontology IRI by label, used it in a compatible search and inspected the offering, contract and binding. Exact enterprise offering lookup returned an empty ontology result. SAREF4INMA `ItemBatch` was absent from native, banking and insurance. A restricted consumer received the same detail error for an inaccessible binding and an unknown identifier. An earlier verifier expected every completion to be a search. The revised banking audit verifies each operation against its own grant and retains the search success and error checks.

**Packaged verification log fingerprints**

| Run | SHA-256 |
| --- | --- |
| native | `f1231ce885a3e12783057f22c4a2a0da0490215cc79c47165599cd75634c9e8d` |
| banking | `ff8502e71c8174ba8c3f6523d910a205cd6814a2a2fb7b362329da4db77ac116` |
| insurance | `f25df80e634b8a44ffd10f5ac071a15b03922786300e3ce672ae416e256f6636` |
| manufacturing | `5e2e5d11272c5981e9478df27be4d3fc2564acfcfd51be279fb73471a6b6f916` |
| cross-domain | `81bf4857fc68473af32429118b1bdb0ed82dcb9fddc94723d5493d8739d200a8` |
| security | `3ae6b4d0f111459bce4bd5bfcda34e4805d70568aea94c5ce33177fbc4f5c63b` |
| publication | `27900a979d2397b4e30205bdb6926c02bce61cc426abfa57be095f1f4c003a42` |
| native related-field isolation | `2c7e761f3659b68ea3835b44362f4e67c75055c0bea534009ead255a5ad6b91d` |

A final fixture-only extension gave a describe-only client access to the sample contract while withholding one parameter and its panel binding. The same packaged Java artifacts returned exactly one fewer parameter and denied direct lookup of that binding. Only the affected native scenario was rerun. No production source changed after the clean regression.

## Change inventory

| Owner | Files |
| --- | --- |
| Engine | New `OntologyLookup.java`. Updated `SemanticEngine.java`, `ConceptExplorer.java`, `ConceptExplorerTest.java`, `ConceptExplorerIntegrationTest.java`. |
| Discovery and persistence | `DiscoveryService.java`, `DiscoveryHttp.java`, `PublishedDescription.java`, `Tdb2KnowledgeStore.java`. Shared candidate visibility retains the existing protocol filtering and publication checks. |
| Admission and transport | `ProviderPolicy.java`, `ResourceServer.java`, `RegistrationHttp.java`, `RegistrationService.java`, `McpAdmission.java`, `McpListener.java`, `SearchSchemas.java`, MCP `pom.xml`. `SemanticTools.java` replaces the single-tool `SemanticSearch.java`. |
| Packaged verifier | `tests/packaging/verify-mcp.py`. The independent client reuses existing registration and publication fixtures. |
| Contracts and documentation | New `docs/exploration-v1.yaml`, this report and [ADR 0024](../adr/0024-semantic-exploration.md). Updated [operator guide](../semantic-discovery.md), [Security Foundation guide](../provider-security.md) and [protocol design](mcp-architecture-and-protocol-design.md). |

All changed implementation paths use the existing reactor. The single-tool catalog implementation and its obsolete comments were replaced. The versioned schema is packaged alongside the search contract. No production dependency, ontology edition, domain pack or REST endpoint was added.

## Preservation and assessment

All 349 protected ontology files and three historical acceptance reports matched the retained Step 23.4 SHA-256 manifest at entry and close. The sole raw Git index SHA-256 before the first status and at close was `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb`. The staged diff was empty. All task changes are unstaged. An unrelated IDE encoding entry appeared during execution and was preserved.

**Standard technical qualification PASS.** All three tools operated on the clean packaged build, current authorization and historical exclusions held in the observed scenarios, and independent source review found no outstanding mandatory security blocker. The matrix is representative and covers the configured installations and machine-client profile. It does not qualify delegated identities, historical detail retrieval, unrestricted navigation or production-scale throughput.

**Procedural qualification is conditional.** The initial Git invocation resolved the common Git directory before the index was fingerprinted. Optional locking, the filesystem monitor and the untracked cache were disabled for that invocation and the initial status. The complete Step 22.8.2 per-command fingerprint wrapper and diff auto-refresh safeguard were used for the closing inspection. Work took place in the supplied checkout. Consequently the raw preservation evidence supports the observed before-status and closing bytes, while the initial inspection sequence differs from the requested precedent. This is the remaining exception for maintainer disposition before milestone acceptance. Step 23.6 has not started.

Reproduction uses the qualified Java 27 JDK, the Maven cache, Python with cryptography and jsonschema, and a disposable copy of the retained banking fixture. From the repository root run the following, supplying the original fixture directory in the final command.

```sh
mvn -o -B -ntp clean verify dependency:tree -Dscope=runtime
python -B tests/packaging/verify-mcp.py
python -B tests/packaging/verify-mcp.py --mapping-fixture "$STEP22_BANKING_FIXTURE"
```
