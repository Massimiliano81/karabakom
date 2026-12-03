# Semantic Discovery

The optional discovery launcher shares the existing HTTPS listener, startup verifier, runtime registry and TDB2 owner. It evaluates exact published contracts for authorized consumers and reports compatibility, governance, binding and availability separately. The combined launcher also exposes this operation to authorized MCP clients.

## Consumer access

Under `karabakom.security.authorization`, add a `consumers` map keyed by the JWT client ID for the configured issuer. Each entry requires `enabled`, `permissions` and an exact list of enterprise `resources`. The client needs both the signed scope and local permission `discovery:read`. The optional boolean `allow-unavailable` authorizes catalog searches. Provider and operator grants contribute no consumer rights. Activation requires restart.

Grant the exact capability, asset revision, provider role, offering revision, contract revision and binding revision for a visible tuple. The provider name is the administrative owner of the verified tuple. To disclose contract attributes, add each parameter and its local designations. To disclose technical metadata, grant the operation, endpoint, correspondences and referenced slots separately. Administrators approving an endpoint projection must review its literal address and the associated operation and selectors for disclosure to that consumer. Discovery credentials do not convey provider invocation rights.

Enable `karabakom.runtime` and add `discovery: {version: 1, enabled: true}` under `karabakom`. Start `org.karabakom.discovery.DiscoveryHttp` with the installation directory, port and `https` on the discovery runtime classpath. Use the existing TLS keystore, password file and bind settings. Setup parses the discovery settings independently of ontology selection.

## Request and evidence

Send a JSON object to `POST /api/v1/discovery/search`. A deterministic consumer or agent supplies the installed composition digest and either an exact enterprise capability IRI or at least one required output. Output-driven search lets providers own different capability identities and share an explicit output designation. It may add grouped available input and required output descriptions, supported protocols and a result bound. Each supplied field identifies a semantic designation or type. Operational data belongs in a later provider interaction. The parser rejects unsupported keys, including arbitrary query text.

The service obtains a bounded RDF projection of authorized subjects in current active graphs. A server-owned parameterized SELECT joins the asserted capability realization, asset role, offering, contract and binding. Exact lease lookup verifies stable owners, typed revisions and publication links. An explicit catalog request also verifies the pins of unavailable candidates. A changed head causes a consistency failure. A live lease can expire after lookup. Concurrent readers have independent read transactions and detached models.

Input and output observations compare fields within one slot. Exact identifiers, subject kinds, information roles, temporal bases, datatypes and units are compared without transformation. Positive output evidence requires positive minimum cardinality. A field without an explicit correspondence has unknown technical representation unless the binding explicitly lists it as unsupported. Selected correspondence and operation metadata retain their exact subjects. An inaccessible slot results in a redacted incomplete-contract observation. A missing semantic witness cannot establish compatibility.

The response partitions authorized tuples into `compatible`, `conditional` and `rejected`. In each group the offering, binding and asset revision identifiers provide stable tie-breakers. The three arrays share one result budget. Established results come first. A failed mandatory condition excludes the tuple from the compatible group. Evidence distinguishes explicit incompatibility, insufficient evidence and unsupported evaluation. A mismatch under an exact identity requirement records a failed request constraint. It implies no OWL disjointness. Capability-only inventory requests preserve the original conditional response. A catalog result can have established contract compatibility and no live instance.

`contractAssessment.conditions` gives the slot, zero-based field index and outcome. A negative index marks a provider requirement without a matching request field. All mandatory provider inputs require a witness. Optional provider inputs need no witness. Requested outputs need a positive minimum cardinality. An unsupported optional output does not disqualify a request for another output. Discovery performs no conversion. Authorized grouped selectors carry their binding-owned container identity, technical location, notation and parent selector. Scalar repeated inputs require distinct available occurrences. For a collection output, supply the exact collection slot, schema and element on every mandatory member. The container cites the schema, and its correspondence cites the element. Pin the container to select one representation, or omit it to search visible containers for a complete allocation on that slot. A member can require an exact relative JSON Pointer. A nested pointer addresses a field of one observation. Independently repeated nested groups remain outside the profile.

For example, the governed synthetic registration accepts this output criterion inside a v1 request.

```json
{"collectionSlot":"urn:demo:first:collection","container":"urn:demo:first:rows","dataset":"urn:demo:first:service1","schema":"urn:demo:first:schema1","element":"urn:demo:first:nominalAmount","relativeSelector":"/record/nominalAmount","minimumValues":1}
```

A positive collection slot minimum guarantees the collection participates. Each Data minimum counts values per observation. Duplicate demands on one element consume its guaranteed values cumulatively. A zero demand makes that member optional. Discovery cannot derive a lower bound on array length from either minimum. Published historical definitions can supply the exact schema and member within the captured read. An authorized effective mapping can satisfy the semantic comparison after the correspondence and its citations agree. The member explanation records the exact correspondence, selector, guaranteed minimum and cumulative allocation. Use minimumCollections to require multiple occurrences of the collection slot, maximumValues for a finite per-member ceiling and minimumObservations to request a nonempty array. A positive minimumObservations yields insufficient evidence. For a grouped input, each member describes the available per-observation range. Supply the collection count in minimumCollections and the available upper bound in maximumValues. The provider schema must accept that range and every mandatory member must be available in the same container. An incomplete schema projection leaves required input coverage unknown.

Both `schema` and `element` select an exact Data pin. Optional `dataset` selects an exact asset revision and its schema reference. An element citation must identify that individual in the specified schema revision. A single transaction detaches the granted active and reference-only definitions separately. Only the active view feeds the candidate query. An optional `grain` identifies the recorded unit of observation. The 0.2.0-SNAPSHOT Data edition supports a separate quantitative window. Supplying `interval` yields unsupported evaluation for an otherwise established pin.

`purpose` requests an exact usage designation. A purpose-only UsageConstraint needs an applicable target, an exact policy edition, matching purpose and applicable validity. Use `requiredPolicyRevision` with `purpose` to require one exact policy edition across all applicable usage constraints. The declaration and its policy edition must both be effective at the evaluation instant. Start times are inclusive and end times exclusive. Two distinct applicable editions of the same policy leave eligibility unresolved. A predecessor link alone cannot carry revision-scoped authority forward. A conflicting purpose is incompatible. Missing purpose, withheld declarations, unresolved policy editions and unknown qualifiers prevent established eligibility. Organization and consumer-category conditions require exact locally attested attributes. `requiredAuthorityDeclaration` can select an exact, applicable, current declaration with visible actor, issuer, scope and role. A declaration records an assertion. For an independent endorsement, supply `requiredAuthorityRole`, `requiredAuthorityScope` and `purpose`. Optional `requiredAuthorityActor` and `requiredAuthorityIssuer` select the actor and public issuer reference. The consumer needs visibility of the bound declaration, jurisdiction and public issuer. A successful governance result includes the attestation identifier, its public issuer and publication snapshot. The registry authenticates who endorsed the assertion under the active local policy. The issuer remains accountable for its business meaning. The provider retains control of invocation.

A FreshnessRequirement sets a maximum acceptable observation age. Discovery returns `OBSERVATION_FRESHNESS_UNESTABLISHED` for current operational freshness. A declared observation time identifies a specific representation. Runtime lease renewal, publication and aggregation duration supply different evidence.

A successful authority witness identifies the bound declaration and its supporting records. The registry checks a complete published packet containing the authority assertion, typed evidence records and policy edition, including the stable policy. Only the receipt that introduced the assertion can be endorsed. A successor or historical composition needs its own applicable decision.

The packaged banking consumer sends this JSON body to `POST /api/v1/discovery/search` on its banking 0.1.0-SNAPSHOT installation. The same body is used before issuance, while pending, after publication and after invalidation. The composition is specific to this installation.

```json
{
  "composition": "c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834",
  "purpose": "urn:demo:sem:loanInquiry",
  "protocols": [
    "REST"
  ],
  "inputs": [
    {
      "identifierScheme": "urn:demo:sem:loanKey",
      "meaning": "https://karabakom.org/karabakom/mappings/banking/0.1.0-SNAPSHOT/schemeReference"
    }
  ],
  "outputs": [
    {
      "meaning": "urn:demo:sem:outstandingPrincipal",
      "unit": "urn:demo:sem:EUR",
      "temporalBasis": "urn:demo:sem:operational",
      "datatype": "http://www.w3.org/2001/XMLSchema#decimal"
    }
  ],
  "requiredAuthorityRole": "urn:demo:sem:source",
  "requiredAuthorityScope": "urn:demo:sem:portfolio"
}
```

### Governed directional substitution

A field can pin an exact `mappingRevision` and `mappingContext` alongside its `meaning`. For an input, the available consumer value is the source and the required provider parameter is the target. For an output, the guaranteed provider parameter is the source and the requested meaning is the target. A request can also pair `capabilityMappingRevision` and `capabilityMappingContext` with its `capability`. Both ends of that comparison must denote published capabilities. Direct identity and existing class comparisons remain available without review.

| Mapping relation | Discovery substitution |
|---|---|
| EXACT | One authorized source-to-target correspondence in the specified business purpose |
| CLOSE | Unsupported because the declared qualification can affect the requested value |
| BROADER | Unsupported because the target requires a narrower meaning |
| NARROWER | Unsupported because coverage of the target is unresolved |
| RELATED | Association only. It cannot establish substitution |

The registry authenticates a closed mapping packet with two typed endpoints and an identified business purpose. Discovery compares the exact endpoint IRIs, selector kinds, roles, context and business purpose in the published description. It asks the registry for the surviving approval of that packet digest at the captured head, composition and evaluation instant. Pending, expired, contested or withdrawn approval cannot supply a witness. Review intervals include the start and exclude the end. A changed semantic head produces a stale-snapshot error. A later policy activation or publication can change subsequent responses.

The Mapping vocabulary also represents stable resources, exact revisions, revision-owned elements and Core citations. A request can distinguish the consumer selector with `mappingSelector`, qualify it with `mappingRole`, and pin an owned element with `mappingOwnerRevision`. Membership is checked against the exact owner revision. The extended profile binds authorized definitions at review time. An owned contract parameter must occupy the applicable input or output position. A pinned Data element needs its own schema membership and an applicable contract-slot citation. Qualified citations carry their term kind and source ontology in the explanation. Context can qualify the organization, observed subject, information role, scheme, naming authority, unit, temporal basis, grain and exact date field. A date field requires an identified Data qualifier of the same observation. Naming authority requires an identified scheme with a visible authority definition. Missing evidence prevents substitution.

The packaged field-level banking example uses `urn:demo:first:citationMap1` for the parameter and `urn:demo:first:elementCitationMap1` for the Data element. Both target the Core citation `urn:demo:first:nominalPrincipal` with `mappingRole` set to `urn:demo:first:principalAmount`. The latter request also selects schema `urn:demo:first:schema1` and element `urn:demo:first:nominalAmount`. Its mapping context requires the same observation's date. The fixture obtains its receipts, reviewer decisions and snapshots from independent HTTPS calls. [Executable qualification](../tests/packaging/discovery/qualify.py)

Grant `mapping-review-revisions` on the consumer explicitly for each revision whose public approval may be used. The ordinary resource grant must include the mapping, revision, context, endpoints, selected values, applicable roles, purpose, policy, evidence references and public reviewer identifier. A positive condition includes the applied direction, both selectors, the digest, review identifier, public reviewer identifier, validity, publication snapshot and evaluation snapshot. Private principal fields, reasons and full history stay in the separately authorized review operation. All decisions participate in conflict and revocation checks before projection. Missing visibility produces a generic unresolved result.

The matcher considers one pinned link per criterion. It never navigates reverse or transitive links. At most sixteen distinct review lookups are cached per search under the existing subject, triple, criterion, candidate, explanation and cooperative deadline limits. Ranking continues to compare overall eligibility, optional protocol preference and stable offering, binding and asset identities. A semantic witness leaves identifier, time, unit, cardinality, Data, governance and technical conditions in force.

An optional `requiredOutputClass` asks whether a visible output slot cites a class that the installed ontology places under the required class. The service inspects an explicit Core class reference, requests the engine's directional class matcher in ontology-only scope and requires evidence that both terms have the expected kind. A query may compare at most two distinct offered classes. No sector pack is selected on the request's behalf. The result identifies the cited class, reference, slot and observed relationship. This evidence concerns the class citation and cannot establish the business meaning of the whole output. OWL Micro supplies bounded entailment observations without a complete derivation trace.

## Agent integration and governed qualification

An agent can formulate the same structured body as the independent demonstration client. In the packaged banking scenario the credential identifies an explicitly granted consumer. `composition` is the installed digest. The following function returns the request body.

```python
def banking_request(composition):
    sem = "urn:demo:sem:"
    return {
        "composition": composition,
        "purpose": sem + "loanInquiry",
        "protocols": ["REST"],
        "inputs": [{
            "identifierScheme": sem + "loanKey",
            "meaning": "https://karabakom.org/karabakom/mappings/banking/0.1.0-SNAPSHOT/schemeReference",
        }],
        "outputs": [{
            "meaning": sem + "outstandingPrincipal",
            "unit": sem + "EUR",
            "temporalBasis": sem + "operational",
            "datatype": "http://www.w3.org/2001/XMLSchema#decimal",
        }],
    }
```

Submit the body over authenticated HTTPS. Read the established tuple's contract assessment, technical correspondences, provider access declaration and runtime observation. The demonstration client accepts a single GET query parameter with declared UTF-8 percent encoding and one JSON result selector. Its trust store authenticates the synthetic invocation realm. It sends its independently issued invocation credential directly to the permitted destination. A provider without a supported adapter requires a separate integration decision. The executable evidence uses a deterministic consumer. The packaged invocation demonstration covers its REST provider adapter. Native MCP search can discover published REST, MCP and A2A bindings.

To exercise the reviewed banking output, the harness derives the following request from the direct banking example. Its serialized bytes are held constant throughout the approval and revocation sequence.

```python
request = banking_request(composition)
request.update(capability="urn:demo:first:principal", includeUnavailable=True)
request["outputs"][0].update(
    meaning="urn:demo:sem:principalDue",
    mappingRevision="urn:demo:first:map1",
    mappingContext="urn:demo:first:context",
)
```

From the repository root, run `python tests/packaging/discovery/qualify.py` after the offline reactor build with Temurin 27 in `JAVA_HOME`. The harness preassigns exact scope for four SDK providers, one independent operator and two consumers. Each provider creates its own operation path and selectors before submitting its description. After three independent approvals, publications and lease registrations the controller starts the consumer. It repeats the same operation after onboarding the fourth provider and checks the previous snapshot after the single-owner server shuts down. The proof uses disposable loopback TLS credentials, a shared synthetic provider authentication realm and synthetic business values. It rejects provider-authored review issuance at intake and independently publishes a descriptive mapping proposal. Publication alone leaves the proposed substitution ineligible. A separate five-provider banking installation exercises original principal, historical closing principal, generic balance and customer-key distractors against the same current-principal request. [Executable qualification](../tests/packaging/discovery/qualify.py)

## Workload envelope

| Discovery setting | Default | Maximum |
| --- | ---: | ---: |
| request-bytes | 4096 | 16384 |
| max-criteria (input plus output descriptions) | 16 | 16 |
| max-candidates (joined tuples) | 256 | 256 |
| max-results | 32 | 32 |
| explanation-bytes (entire serialized response) | 65536 | 65536 |
| concurrency | 1 | 2 |
| deadline-millis | 2000 | 5000 |

Each grant has at most 256 exact resources. Search admits ten requests per minute within the existing shared listener ceiling. The graph projection admits up to 8192 asserted triples. An exceeded scan or response budget produces an error without a partial result. Deadlines are cooperative. TDB2 reads, snapshot membership loading, intermediate joins, TLS connections and JVM resources remain shared. Infrastructure and customer workloads require separate qualification.

See the [version-one API](discovery-v1.yaml), [runtime lookup semantics](runtime-registry.md), and [competency inventory](semantic-metamodel-competency-questions.md).


### Input occurrences, protocol preference and lease outages

Each entry in `inputs` supplies one available occurrence. Independent scalar input slots consume distinct entries up to their declared minimum. A deterministic bipartite matching can reassign an occurrence to satisfy a more specific slot. Extra available entries can remain unused. Group correlation requires separate evidence. An input may supply `offeredClass` for a slot with an explicit Core CLASS citation. The ontology matcher compares the available class to the required class within the request-wide budget of two distinct oriented class pairs.

The optional `preferredProtocol` takes one of REST, MCP and A2A. The `protocols` filter runs first. Within each existing result category, a preferred binding precedes other bindings, followed by offering, binding and asset identity. An authorized catalog search reports UNKNOWN if the lease store is closed and the current semantic pins can still be verified. An operational search receives HTTP 503 in this case.

An authorized catalog request can also set `includeUnbound` together with `includeUnavailable`. An offering with no visible applicable binding carries its published offering and contract identities and an insufficient-evidence binding outcome. Its lease observation applies to the offering. Mandatory protocol filters still exclude these rows.

An administrator can set optional exact `organization` and `consumer-category` URNs on a local consumer grant. UsageConstraint compares each applicable qualifier to that authenticated consumer's configured attribute. Missing or hidden evidence prevents established eligibility. An attribute mismatch rejects the candidate. Changes take effect on restart.

## Quantitative window criterion

A v1 output field can include `"aggregationDuration": "PT30M"` alongside its semantic meaning and other criteria. A scalar field without a client-selected schema requires the offering's exact dataset-to-schema link and the slot's exact element citation. An explicitly pinned grouped member resolves the historical schema named by its container. The elapsed duration must match exactly. `PT60M` and `PT1H` are equivalent. The condition's `duration` object carries the requested spelling, the valid declared spelling when available, and authorized observation grain and temporal basis. The response carries the exact schema in the Data pin. Codes end in `AGGREGATION_DURATION_EQUAL`, `DIFFERS`, `MISSING` or `INVALID` with the applicable direction and duration prefix. An unsupported request form raises `AGGREGATION_DURATION_UNSUPPORTED`. Authorization checks precede evidence disclosure.

For example, the synthetic payment-volume consumer uses this required output field. The payment stream, settlement-time basis, euro unit and total-volume role are independent constraints.

```json
{
  "meaning": "urn:demo:sem:totalPaymentVolume",
  "unit": "urn:demo:sem:EUR",
  "subjectKind": "urn:demo:sem:paymentStream",
  "temporalBasis": "urn:demo:sem:settlementTime",
  "datatype": "http://www.w3.org/2001/XMLSchema#decimal",
  "aggregationDuration": "PT30M"
}
```

For an executable request with provider registration, publication and explanations see [packaged qualification](../tests/packaging/discovery/qualify.py).

The consumer selects an offering using published contract evidence, obtains its operation and selectors from the authorized response, and presents separate provider credentials at invocation. A historical schema pin establishes the shape of the promised data. Month-end distribution coverage and actual observation freshness require independent business evidence. [Multi-domain acceptance](analysis/semantic-discovery-final-acceptance.md)

## Combined HTTPS runtime

With Temurin 27, build the release classpath with `mvn clean package` from the reactor root. The MCP module packages the application jar and its runtime dependencies as separate jars in `target/lib`. From `libraries/karabakom-mcp-server/target` on Windows, run:

```powershell
java -cp "karabakom-mcp-server-0.1.0-SNAPSHOT.jar;lib/*" org.karabakom.mcp.McpApplication INSTALLATION REST_PORT https
```

On POSIX use a colon between the application jar and `lib/*`. The combined entry point requires an installation with runtime and discovery enabled and the usual registration TLS credentials. Existing REST entry points remain available.

The optional `karabakom.mcp` mapping in `karabakom.yaml` accepts the following settings. Omitting the section disables the connector. Configuration is read at startup.

```yaml
  mcp:
    version: 1
    enabled: false
    bind: 127.0.0.1
    port: 8444
    endpoint: /mcp
    resource-uri: https://discovery.example.org:8444/mcp
    request-bytes: 65536
    idle-millis: 15000
    stop-millis: 5000
```

The port must be 1 through 65535 and distinct from REST. The exact path accepts slash-separated letters, digits, underscores and hyphens, up to 256 characters. The request size ceiling is 1 MiB, the idle timeout ceiling is 60 seconds and the shutdown grace ceiling is 30 seconds. All three settings must be positive. Jetty uses HTTP/1.1 over TLS 1.2 or 1.3, the same validated PKCS12 identity from `KARABAKOM_TLS_KEYSTORE` and the same password file from `KARABAKOM_TLS_PASSWORD_FILE`. Invalid settings, credentials or bind failures abort startup. The example resource URI is illustrative. Set the externally accessible URI before enabling MCP. At a trusted proxy, preserve its literal Host authority and use verified TLS to the backend. Configure network access to the listener as appropriate. Forwarded headers play no role in admission.

Configure the external issuer and local JWKS using the [Security Foundation settings](provider-security.md). Under `karabakom.security.authorization.consumers`, provision the issuer's client identifier with an enabled consumer grant, exact resources and `discovery:read`. Each change to installation grants requires a restart. The public metadata for this example is at `/.well-known/oauth-protected-resource/mcp`.

An illustrative external issuer registration grants a confidential client named `catalog-reader` the client credentials flow, the resource URI above and the scope `discovery:read`. Configure RS256 access tokens with `typ=at+jwt`, a configured key ID, `sub=client_id=catalog-reader`, `gty=client_credentials`, and the singleton resource audience. The client can request a token at the token endpoint from the issuer's discovery document. This example prompts for the client secret. Handle the returned credential as a secret.

```sh
curl --user catalog-reader https://identity.example.org/token \
  --data-urlencode grant_type=client_credentials \
  --data-urlencode resource=https://discovery.example.org:8444/mcp \
  --data-urlencode scope=discovery:read
```

Send the resulting access token in the HTTPS Authorization Bearer header on each protocol POST. See [ADR 0023](adr/0023-mcp-resource-server.md) and the [qualified profile, limits and HTTP outcomes](analysis/mcp-authentication-authorization-acceptance.md).

## Search through MCP

After authenticated `server/discover`, call `tools/list` for the installed schemas. The single tool is `semantic_search`. Send the same JSON object used by REST search as `params.arguments` in a `tools/call` request with `params.name` set to `semantic_search`. Use the protocol version and client metadata required by MCP 2026-07-28. Get a distinct token for each resource when comparing transports. The verified consumer, its local grant and the optional catalog permission govern the result.

Both schemas come from the versioned discovery contract. Provide the installation's `composition` and a capability or a nonempty output requirement. Use semantic identifiers and pinned references from the installation. `preferredProtocol` orders authorized candidates within each outcome, independently of the transport used to search. Read `result.structuredContent` for the complete authorized projection. Its companion text block contains the same JSON. An empty set of candidates is a successful search. Provider descriptions and endpoint literals are data supplied by the catalog. Search performs no provider invocation. [Discovery contract](discovery-v1.yaml)

Use UTF-8 JSON. MCP limits the entire request envelope and the shared service separately limits the encoded arguments. Both adapters share the discovery admission counter, concurrency slots and deadline. At protocol admission, handle HTTP 401, 403, 413, 429 and 503 before inspecting the tool result. On a valid protocol response, check the JSON-RPC error and `result.isError` before using structured content. For example, `RATE_LIMITED` from the shared discovery budget warrants a later retry. The private, zero-lifetime catalog and no-store HTTP responses support independent authorization on every call. [Parity evidence and error mapping](analysis/mcp-semantic-discovery-acceptance.md)
