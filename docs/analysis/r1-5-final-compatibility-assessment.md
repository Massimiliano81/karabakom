# R1.5 final compatibility assessment

21 December 2026 · **Historical probes with final maintainer disposition** · [R1.5 PASS WITH DOCUMENTED LIMITATIONS](r1-5-acceptance-verification.md#final-maintainer-acceptance)

## Current disposition

[ADR 0034](../adr/0034-registration-decisions.md#protocol-native-semantic-qualification) supersedes the publication profile and recommendations below. Providers own logical consistency, satisfiability and functional correctness. The impossible-field finding is an **accepted first-release architectural limitation**. No satisfiability engine or additional consistency checks are authorized. Existing protocol, metadata, structure, semantic, applicable SHACL and governance checks remain. No successful review certifies functional correctness. The separate duplicate-name observation below illustrates the limits of existing structural coverage. There is no claim of exhaustive meta-schema validation.

MCP inputSchema remains mandatory. MCP outputSchema and A2A structured skill contracts are optional. Qualify all applicable declared targets. Historical missing-schema findings describe the policy at assessment time. Resubmission can reassess them. Provider clients may still submit structured evidence before a decision.

The retry integrity finding received an authorized production correction. See the [current qualification](r1-5-production-qualification.md#protocol-native-qualification-and-retry-integrity). Approvals cold contention requires R3 requalification with existing bounds and cleanup. The observations and original expectations below remain evidence for the earlier checkout.

## Original assessment

All four supported origins allow provider-initiated startup registration. The A2A companion and optional MCP repair route fit the approved ownership model. Two fresh findings prevent recommending acceptance without production corrections.

1. An impossible required field reached independent review in **all four origins**. Native, MCP and A2A proceeded to publication with the normal reviewer. Approval cannot establish that an impossible contract can be invoked.
2. On A2A, a second supplement attempt UUID for the same skill and identical bytes made a previously eligible publication ineligible. Exact replay was safe. MCP reproduced the same ambiguity during reconstruction of a pending proposal.

Neither finding requires Studio schema entry. Preserve provider responsibility, immutable evidence and independent review. This assessment changes no decision, software, deployment or release status.

## Evidence boundary

Assessed the working tree on `main` over `38a288d91371fee95b11a9175cff9b5732ddb461`, including pre-existing R1.5 changes and untracked checks. A clean checkout of that commit alone would omit relevant behavior. The [roadmap](../../ROADMAP.md), [ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md) adopting [§16.4–16.7](ar-1-target-architecture-assessment.md), [ADR 0034](../adr/0034-registration-decisions.md), [registration contract](../registration-api.md) and [discovery contract](../semantic-discovery.md) define the local requirements. The [previous qualification](r1-5-production-qualification.md) supplies historical observations only. Fresh probes below concerned technical admission, semantic association, publication and eligibility. No persistent Manufacturing installation was opened.

## Four-origin comparison

Protocol rows describe upstream facts. The remaining rows describe Karabakom's supported publication profile. A technically conforming upstream service can still fall outside that profile.

| Dimension | Native | REST/OpenAPI | MCP | A2A |
|---|---|---|---|---|
| Authority and protocol | Provider's Karabakom RDF description, no external registration protocol | OpenAPI document, operations, parameters, request bodies and responses. REST by itself supplies no inventory | Negotiated server capabilities and complete tool list. Tool input schema required, output schema optional upstream | Public Agent Card, interfaces, skills and media modes. No standard per-skill field schema pair |
| Mandatory intake | POST collection with UTF-8 application/n-quads, Registration-Version 1, Ontology-Composition and Idempotency-Key | External envelope below, revision = info.version, JSON/YAML 3.0.4, 3.1.1 or 3.2.0 | External envelope, revision = protocol 2026-07-28, discover and all pages | External envelope, revision = card version, format 1.0.1, interface protocol 1.0 |
| Extra local evidence | Owned stable and revision IRIs, operation, retained binding, contract slots and selector correspondences | Installed source/adapter, operation identity, exact status, media and field selectors | Installed source/adapter, exact tool name and catalog evidence. Missing output can take a separate assertion | Installed source/adapter and one authenticated structured companion per advertised skill |
| Inputs and outputs | Explicit directions, supported schema dialect and selectors or legitimate explicit empty flags | Cover parameters, applicable bodies, all response alternatives and schemas. Genuine absent input and explicit no-content cases possible | Supported object schemas both ways, including explicit closed empty objects where valid | Companion provides both supported object schemas, including explicit emptiness where valid |
| Automatic acquisition | Provider pushes packet, can read context first | Pinned metadata GET or original supplied document | Pinned server/discover and tools/list up to eight pages or supplied acquired bundle | Pinned GET of /.well-known/agent-card.json or supplied card. No companion auto-fetch |
| Provider startup work | Build and persist prepared registration, submit/replay | Submit document or request acquisition | Supply complete tool definitions, submit bundle or request acquisition | Submit/acquire, then send missing companions against the returned ID |
| Human operations | Provision grants and assignments, independent review | Same plus source policy | Same, no Studio supplement | Same, no manual skill configuration |
| Semantic gate | Automatic binding, slot and meaning checks | Automatic operation and parameter/body/response targets | Automatic tool and property targets | Automatic skill and companion property targets |
| Private exceptions and repair | Repair revision, selectors or declaration | Resolve references, unsupported alternatives or descriptions upstream | Repair catalog and resubmit, existing missing-only provider route retained | Repair card and/or companion, new intake for a revised assertion |
| Existing support | Java Provider SDK and HTTPS | HTTPS and packaged examples | HTTPS and packaged provider fixture | HTTPS and packaged provider fixture |
| Approved plans | Python provider lifecycle, three consumer SDKs | Common consumption and onboarding, no dedicated provider adapter specified | Same | Same |

See the official [OpenAPI operation and response definitions](https://spec.openapis.org/oas/v3.1.1.html#operation-object), [MCP tools](https://modelcontextprotocol.io/specification/2026-07-28/server/tools) and [A2A 1.0.1 §§4.4.1–4.4.6](https://a2a-protocol.org/v1.0.1/specification/). Compatibility claims apply to the pinned profiles only. In particular, `OpenApiAdapter.formats` and `McpCatalogAdapter.FORMAT` restrict version and media. Explicit schema dialect declarations and general JSON Schema features outside the adapter subset may be unsupported even when valid upstream.

### Common external envelope and trust

Under `/api/v1/registrations`, POST `/{openapi,mcp,a2a}` with the exact installed `source`, acquisition `attempt` UUID, `revision`, idempotency `key` and `documentBase64`. Supplied bytes are marked `SUPPLIED_DOCUMENT`. A supplied MCP bundle stores each JSON response as a string under `discover`, `page0` and successive numbered keys. For `/{origin}/acquire` omit the document. An administrator preinstalls owner, source UUID, configuration digest, resource assignment and, for outbound access, pinned policy including HTTPS destination, peers, trust and credential reference. Changes require appropriate configuration pins and restart, with a new source UUID for changed immutable configuration. The request cannot choose arbitrary network destinations. Provider initiation does not imply server polling or automatic trust of a public document.

Use an enabled machine client with signed scopes and matching local grants. Provision `registration:submit`, `integration:write` and `integration:read` together for the external flow, plus `registration:read` for status. The route table's write grant alone is insufficient for end-to-end supplementation. `RegistrationHttp` gates the write, `AuthorizedAcquisition` reads the original and `SemanticRegistry.qualifyTechnical` checks creation and import read. Native submit needs `registration:submit`, context and receipt reads have separate grants. Unknown or invalid authority, malformed requests, conflicting retries and rejected normalization can fail before a reviewable proposal exists. Triage describes admitted private failures.

[Listener](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java) · [Service](../../libraries/karabakom-registry/src/main/java/org/karabakom/registration/RegistrationService.java) · [Acquisition authority](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/acquisition/AuthorizedAcquisition.java)

## A2A worked example

The standard's `AgentSkill` identifies and describes a skill, with tags, optional examples, mode overrides and security requirements. Modes identify media types. JSON can carry many different structures. A message data part, example or prose cannot establish required members, types, cardinalities, selectors, constraints, a zero-position direction or their exact version. Extensions are possible. The standard does not mandate Karabakom's companion, and even a structured message does not bind a reusable skill contract.

[A2aCardAdapter.parse](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/A2aCardAdapter.java) retains card-local identity, hashes the skill ID into an operation key, records effective modes and emits `MISSING_STRUCTURED_CONTRACT` for **each** skill. A skill ID advertises capability, without defining an execution route. Only the supported HTTPS JSONRPC 1.0 interface profile without tenant qualifies here. Legacy/mixed cards, required extensions, extended-card acquisition, other bindings and unverified signatures must not be interpreted as verified functionality. Adding ad hoc schema fields to a card cannot clear the finding.

### Public card and separate developer artifact

The following two UTF-8 documents are shown formatted for reading. The requests below carry the actual compact bytes. The sample uses a synthetic catalog containing the enterprise capability `urn:fixture:work:OrchestrateInternalWork`, the class `urn:fixture:work:WorkReceipt` and the installed standard minimum-cardinality term. No mapping is supplied by the caller.

```json
{
  "name": "Agent",
  "description": "Coordinate governed work",
  "version": "7",
  "capabilities": {},
  "supportedInterfaces": [
    {
      "url": "https://agent.example/a2a",
      "protocolBinding": "JSONRPC",
      "protocolVersion": "1.0"
    }
  ],
  "defaultInputModes": [
    "application/json"
  ],
  "defaultOutputModes": [
    "application/json"
  ],
  "skills": [
    {
      "id": "OrchestrateInternalWork",
      "name": "Orchestrate internal work",
      "description": "Coordinate a governed internal work sequence.",
      "tags": [
        "work"
      ]
    }
  ]
}
```

```json
{
  "skillId": "OrchestrateInternalWork",
  "schemaDialect": "json-schema-2020-12",
  "inputSchema": {
    "type": "object",
    "properties": {
      "minimumCardinality": {
        "type": "integer",
        "title": "minimum cardinality",
        "description": "Specifies the least number of occurrences of this slot in a conforming exchange."
      }
    },
    "required": [
      "minimumCardinality"
    ],
    "additionalProperties": false
  },
  "outputSchema": {
    "type": "object",
    "properties": {
      "workReceipt": {
        "type": "object",
        "title": "work receipt",
        "description": "Recorded completion of governed internal work.",
        "additionalProperties": false
      }
    },
    "required": [
      "workReceipt"
    ],
    "additionalProperties": false
  }
}
```

### Actual supplied-document exchange

Captured from an isolated run of a temporary adaptation of [RegistryTest.externalOriginPublication](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java). The fixture used the local-reference loopback listener. Production uses authenticated HTTPS. The JSON envelopes are reformatted. Headers omit transport-generated fields and redact credentials. UUIDs are run-local. The source must already match the installation.

```http
POST /api/v1/registrations/a2a HTTP/1.1
Authorization: Bearer <provider-token>
Content-Type: application/json

{
  "revision": "7",
  "documentBase64": "eyJuYW1lIjoiQWdlbnQiLCJkZXNjcmlwdGlvbiI6IkNvb3JkaW5hdGUgZ292ZXJuZWQgd29yayIsInZlcnNpb24iOiI3IiwiY2FwYWJpbGl0aWVzIjp7fSwic3VwcG9ydGVkSW50ZXJmYWNlcyI6W3sidXJsIjoiaHR0cHM6Ly9hZ2VudC5leGFtcGxlL2EyYSIsInByb3RvY29sQmluZGluZyI6IkpTT05SUEMiLCJwcm90b2NvbFZlcnNpb24iOiIxLjAifV0sImRlZmF1bHRJbnB1dE1vZGVzIjpbImFwcGxpY2F0aW9uL2pzb24iXSwiZGVmYXVsdE91dHB1dE1vZGVzIjpbImFwcGxpY2F0aW9uL2pzb24iXSwic2tpbGxzIjpbeyJpZCI6Ik9yY2hlc3RyYXRlSW50ZXJuYWxXb3JrIiwibmFtZSI6Ik9yY2hlc3RyYXRlIGludGVybmFsIHdvcmsiLCJkZXNjcmlwdGlvbiI6IkNvb3JkaW5hdGUgYSBnb3Zlcm5lZCBpbnRlcm5hbCB3b3JrIHNlcXVlbmNlLiIsInRhZ3MiOlsid29yayJdfV19",
  "key": "startup",
  "source": {
    "id": "c27dea12-092c-4906-850b-ed857c21f030",
    "configuration": "https://agent.example/a2a",
    "format": {
      "sourceType": "a2a",
      "mediaType": "application/json",
      "version": "1.0.1"
    },
    "adapter": {
      "id": "a2a",
      "version": "1"
    }
  },
  "attempt": "1d05bde5-3d6c-485c-9bfd-6a2d347e9512"
}
```

The listener returned 202 with `status=PRIVATE_QUALIFICATION`. An identical retry returned 200 with the same registration ID. The listener collapses both Triage and pending into this private intake status. The missing skill contract leaves the unsupplemented proposal in private Triage. Bind the next call to the actual returned `registrationId`.

```http
POST /api/v1/registrations/a2a/supplement HTTP/1.1
Authorization: Bearer <provider-token>
Content-Type: application/json

{
  "documentBase64": "eyJza2lsbElkIjoiT3JjaGVzdHJhdGVJbnRlcm5hbFdvcmsiLCJzY2hlbWFEaWFsZWN0IjoianNvbi1zY2hlbWEtMjAyMC0xMiIsImlucHV0U2NoZW1hIjp7InR5cGUiOiJvYmplY3QiLCJwcm9wZXJ0aWVzIjp7Im1pbmltdW1DYXJkaW5hbGl0eSI6eyJ0eXBlIjoiaW50ZWdlciIsInRpdGxlIjoibWluaW11bSBjYXJkaW5hbGl0eSIsImRlc2NyaXB0aW9uIjoiU3BlY2lmaWVzIHRoZSBsZWFzdCBudW1iZXIgb2Ygb2NjdXJyZW5jZXMgb2YgdGhpcyBzbG90IGluIGEgY29uZm9ybWluZyBleGNoYW5nZS4ifX0sInJlcXVpcmVkIjpbIm1pbmltdW1DYXJkaW5hbGl0eSJdLCJhZGRpdGlvbmFsUHJvcGVydGllcyI6ZmFsc2V9LCJvdXRwdXRTY2hlbWEiOnsidHlwZSI6Im9iamVjdCIsInByb3BlcnRpZXMiOnsid29ya1JlY2VpcHQiOnsidHlwZSI6Im9iamVjdCIsInRpdGxlIjoid29yayByZWNlaXB0IiwiZGVzY3JpcHRpb24iOiJSZWNvcmRlZCBjb21wbGV0aW9uIG9mIGdvdmVybmVkIGludGVybmFsIHdvcmsuIiwiYWRkaXRpb25hbFByb3BlcnRpZXMiOmZhbHNlfX0sInJlcXVpcmVkIjpbIndvcmtSZWNlaXB0Il0sImFkZGl0aW9uYWxQcm9wZXJ0aWVzIjpmYWxzZX19",
  "skillId": "OrchestrateInternalWork",
  "attempt": "015d3f7f-4a2b-470e-8173-60d87349863a",
  "registration": "6b478082-a575-483e-8501-8c19f1047d9e"
}
```

The authorized call returned 202 with `state=PENDING_CONFIRMATION`. The foreign call returned 403. The fixture reopened the store, inspected the proposal and used an independent reviewer with the exact qualification UUID and association digest. It observed `PUBLISHED` and positive eligibility. In this example the operation, input `minimumCardinality` and output `workReceipt` can match installed meanings. Different catalogs can yield unmatched or ambiguous targets. No agent invocation or runtime correctness was tested.

```mermaid
sequenceDiagram
    participant P as Provider startup
    participant R as Registration listener
    participant S as Pinned source
    participant Q as Registry
    P->>R: POST supplied card or acquire
    opt Live acquisition only
        R->>S: GET public card
        S-->>R: Card bytes
    end
    R->>Q: Retain original and qualify
    Q-->>R: Private missing structured contract
    R-->>P: Registration ID and private receipt
    loop Each missing skill
        P->>R: POST supplement with stable attempt
        R->>Q: Verify source and retain separate proof
        Q->>Q: Reconstruct aggregate and requalify
        R-->>P: Registration ID and current state
    end
```

[PackagedA2aProvider](../../tests/packaging/PackagedA2aProvider.java) demonstrates provider automation including a second skill. No per-registration administrator action is necessary. A developer can ship versioned schemas with the provider and serialize them at startup. The fixture illustrates sequencing, without implementing durable restart bookkeeping.

## MCP supplementation and revision handling

[McpCatalogAdapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/McpCatalogAdapter.java) distinguishes missing output from supplied but unsupported output. The first-release path is to fix the authoritative provider tool list, then submit or acquire it with a fresh attempt and key. One missing required output keeps the aggregate private. The protocol version can stay fixed. A supported complete `outputSchema` needs **no supplement**. Other incomplete or ambiguous evidence can still prevent approval.

The retained HTTPS `POST /api/v1/registrations/mcp/supplement` takes exactly the second envelope above. Replace `registration` with the MCP receipt ID, `skillId` with the exact tool name, and use a distinct stable attempt for that assertion. For a tool named `OrchestrateInternalWork` whose input matches the example, the same decoded companion works. The [packaged MCP client](../../tests/packaging/PackagedMcpProvider.java) does this programmatically. No Studio role, delegation, human entry, direct mapping, reviewer privilege or publication effect is granted.

- `RegistrationService.supplementMcp` retains the evidence via `supplementTechnical` and calls `qualifyTechnical`. For `supplementA2a` the listener explicitly calls qualification after the service returns. A direct A2A application caller must arrange that second step. HTTP clients receive the combined operation.
- The service checks origin, owner, issuer, original client, current source configuration pin and assigned resource. The exposed service caps decoded supplements at 65,536 bytes, with a 131,072-byte HTTP body bound. `AuthorizedAcquisition.supplement` reopens the original, verifies the revision and binds provider, source, original attempt and digest, revision, skill and supplement digest. The new attempt must differ from the original.
- [StructuredSchemaSupplement.normalize and normalizeAll](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/StructuredSchemaSupplement.java) expect exactly `skillId`, `schemaDialect` (`json-schema-2020-12`), `inputSchema` and `outputSchema`. The target must be unique. For MCP, the input must equal the original parsed schema and only `MISSING_OUTPUT_SCHEMA` qualifies. Existing or unsupported output cannot be overwritten. Both directions must project to COMPLETE or EMPTY. The combined projection removes the addressed finding and preserves unrelated ones. No acquired page, card or receipt is rewritten.
- This is consistent with the maintainer's preservation decision. The server cannot enforce exclusive repair of upstream documents while accepting separate developer evidence. An authorized client can supply it without changing the catalog. Studio remains diagnostic. No qualification or confirmation bypass was identified.

### Exact retries, new contracts and a failure case

Persist the original request, key, attempt, returned ID, per-skill attempt UUIDs and exact bytes across restarts. Replay identical requests on uncertain delivery. Reusing an attempt with conflicting evidence can fail with `IDEMPOTENCY_CONFLICT`. A fresh acquisition must use a fresh attempt and key. Card revisions match the card's `version`, independently of the adapter and interface versions. There is no separate editable companion version field. A changed companion needs a **fresh original intake** and a fresh set of assertions, even if card bytes are unchanged. Retain the prior registration. Changed effective evidence must be reassessed. Do not rely on the association digest alone to identify a companion change. The original source digest, supplement proof, qualification UUID, retained assessments and compiled publication digest serve different purposes.

**Observed defect.** [AcquisitionRecords.recordSupplement](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/AcquisitionRecords.java) checks uniqueness by attempt. It can commit another assertion under a new UUID before aggregate reconstruction detects two for the same skill. `AuthorizedAcquisition.supplementedCard` rejects that ambiguity. [SemanticRegistry.currentContract, publicationEligibilityBatch and nativePublicationEligible](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) recheck retained contracts. A duplicate can therefore remove live eligibility without deleting the prior publication. Failing closed is correct. Admitting the duplicate into an established evidence set is the defect. Exact replay discipline mitigates it, but independently restarting clients can still cause it.

Recommend atomic protection of the original-attempt/skill association before persisting a second conflicting assertion, preserving exact replay and the established evidence. Decide separately how to treat identical bytes under a new UUID and any existing ambiguous history. Do not silently select the latest assertion or mutate old records.

## Automatic operating model

```mermaid
sequenceDiagram
    participant P as Provider
    participant R as Registration and Registry
    participant C as Governed catalog
    participant H as Independent reviewer
    participant D as Discovery
    P->>R: Submit Native or submit/acquire external source
    R->>R: Authorize, retain, validate and normalize
    opt Missing A2A companion or compatible MCP repair
        P->>R: Supply developer evidence and requalify
    end
    R->>C: Assess complete positions against authorized edition
    alt Incomplete or ambiguous
        R-->>P: Private receipt, scoped Triage
        P->>R: Correct source and resubmit
    else Valid equivalent publication
        R->>R: Recheck authority, evidence and prior confirmation
        R-->>P: Reuse publication
    else Complete new association
        opt Related publication or correction
            P->>R: Declare pinned intent when required
        end
        R-->>H: Complete pending proposal with current pins
        alt Confirm
            H->>R: Confirm qualification revision and association digest
            R->>R: Recheck and publish through governed writer
            D->>R: Check current grants and publication eligibility
        else Reject
            H->>R: Reject pinned proposal with reason
            R-->>P: Rejection and remediation
        end
    end
```

This diagram summarizes the decision paths. Technical failure can stop **before** catalog matching. A corrected submission starts the process again. `SemanticRegistry.qualifyNative`, `qualifyTechnical` and `qualifyCommon` coordinate deterministic assessment with `EnglishCatalogAssessment`, selector coverage, one strong proposal per required target, canonical availability, identity, ownership, compiled candidate validation, SHACL and references. Incomplete evidence must stay private. A steward can resolve missing catalog meaning independently. Neither Triage nor Approvals selects a mapping. A read does not repair or resubmit.

- **New work.** First submissions need no intent. For a related active publication, the submitting client supplies `POST /api/v1/registrations/{id}/intent` with REPLACE or COEXIST and exact predecessor registration/publication UUIDs as required. Use `correctionOf` for a rejected receipt. Bare COEXIST is invalid. The provider can automate a known deployment decision. Ambiguous business intent cannot be guessed. A pending successor needing intent stays outside Approvals until declared. Refresh qualification pins after intent.
- **Decisions.** A separate authorized human confirms the whole proposal at `POST /api/v1/registry/registrations/{id}/confirm` with `qualificationRevision`, `associationDigest` and replacement pins where applicable. Confirmation and automatic publication commit separately. Check durable status on interruption. Rejection, duplicate rejection and failed publication are distinct from Triage. There is no ordinary manual publish. Eligibility and runtime leases remain separate.
- **Reuse.** Exact authenticated retries return the same intake ID. `acquireTechnical` uses retained bytes on an exact live retry, so replay cannot detect upstream changes. A different attempt may reuse a valid publication after evaluation. `reuseTechnicalPublication` requires a common eligible original, equal targets, contract pins, scope and compiled digest plus current reviewer authority. Native equivalent validation also checks the active original. Changed evidence, authorization, catalog meaning or dependencies can invalidate reuse. Reusing a version string alone is insufficient.
- **Scope.** All four supported technical origins can follow this model, subject to the defects above. A Native packet without a retained `usesOperation` binding can return ADMITTED and belongs to the separate [legacy lifecycle](../semantic-registry.md). It is not proof of automatic offering registration. Direct legacy APPROVE/PUBLISH is barred for the retained binding flow. External metadata alone does not start registration. Each provider needs a startup hook. No ordinary manual import, Studio configuration, mapping or publication is required.

## What schema validation actually means

**Partial structural validation is implemented. An independent, comprehensive schema-validation gate with its own result is not implemented in the four registration paths.** This is more than a lost display field. None of these paths executes the provider to validate actual request or response instances. Instance testing is outside registration. Aggregate RDF SHACL, schema completeness and JSON Schema validity answer different questions.

| Origin | Current checks | Boundary of evidence |
|---|---|---|
| Native | N-Quads grammar, ownership, graph validation and validated binding, dialect, direction flags, schema JSON, selector/slot correspondence, common structural checks | An explicit valid empty direction has no JSON schema to validate. No separate meta-schema verdict for supplied schemas |
| OpenAPI | Bounded JSON/YAML, [OpenApiAdapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/OpenApiAdapter.java) parser/model, version, references, keyword and operation checks, common input/output projection | Parser diagnostics can reject schema keywords. No independent proof of arbitrary embedded schema validity. Bodyless inputs and recognized no-content responses can be empty |
| MCP | Negotiated catalog, pagination, names and adapter schema subset, then common structure for both directions, including supplemented evidence | Missing output prevents completeness. Unsupported output is distinct. A present schema can pass these checks while invalid |
| A2A | Card and skill profile, digest/revision binding, companion field and dialect checks, common structure | Card-only evidence has no standard paired schema to validate. The companion is checked but receives no independent schema verdict |

[NormalizedTechnicalContract](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/NormalizedTechnicalContract.java) projects direction, selector, requiredness, type, cardinality and constraints. `schemaDirection`, `schemaStructure` and `bounds` check a bounded subset including known property names, explicit closed objects, nesting, supported types, patterns and selected range pairs. They do not establish mutual consistency of every supported keyword. In particular a schema can be valid against a meta-schema and still have no possible instance.

[QualificationChecks](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/QualificationChecks.java) derives nine historical gates from verified compiled v2 evidence. These cover admission, contract, coverage, matching, identity, graph, SHACL, dependencies and qualification. There is no separate schema key. Earlier traditional publications and fail-fast exceptions can prove fewer outcomes. A known first-contract stop can establish NOT_EXECUTED for coverage and matching. An absent key means **No result recorded**. Never infer a pass, failure, skip or individual shape result from silence. The prior nine exceptions, three pending proposals and three sampled publications describe retained history only. No retroactive validation or rewriting is warranted.

## Isolated verification and independent review

Level 1 documentation review plus Level 2 targeted executable checks. The new cases were previously unqualified. Existing measurements were examined in their original context, without claiming a fresh reactor, release or load result.

**Method.** Temurin 27, existing local Surefire classpaths from Integration and Server, freshly compiled Integration, Persistence, Registry and Server main sources in a unique temporary directory. No production source edits. A small disposable Java driver exercised adapters directly. A temporary copy of `RegistryTest` invoked the real fixture methods with a new directory per run, synthetic keys, catalog and TDB2, loopback child listener and the fixture's independent human principal. Only data, observation points, test entry and stopping points were adapted. The fixture used its own test policies, including resource setup for review. Temporary harness compilation initially failed on an out-of-scope capture and a non-final lambda input. Both were corrected in the temporary copy before running the captured example. No failed product assertion was discarded.

To reproduce, use the named fixture methods on disposable installations. In `externalOriginPublication` run MCP and A2A separately, first unchanged, then make each substitution below separately before constructing the documents. Preserve the existing pending, reviewer, published and eligibility assertions through the first positive `nativePublicationEligible` check. In `nativeHttpAdmissionReachesDurablePendingConfirmation` change the OpenAPI 3.1.1 request and Native technical input literals together and observe the stated milestones. A successful positive-path assertion on a negative fixture is a **failed requirement**.

| Case and expectation | Fresh observation | Result |
|---|---|---|
| A2A card alone missing, companion completes. MCP without output missing, matching supplement completes, complete tool disallows supplement | Direct normalization produced MISSING then COMPLETE for both. Complete MCP returned OUTPUT_SCHEMA_NOT_MISSING on supplementation | PASS |
| Replace output required list with `["unknown"]` while only workReceipt exists | A2A and missing-output MCP rejected INCOMPLETE_SUPPLEMENT. Inline MCP UNSUPPORTED. OpenAPI CONTRADICTORY | PASS |
| Valid external fixtures and exact A2A bodies above | MCP and A2A reached pending then eligible publication via the fixture reviewer. Exact example also reached eligibility. Foreign A2A write denied | PASS |
| Add `"const":3,"maximum":2` to the **required** integer minimumCardinality property, retaining title and definition. Expect no pending proposal | OpenAPI reached PENDING_CONFIRMATION. Native reached PENDING_CONFIRMATION and PUBLISHED. MCP inline and A2A companion reached pending, PUBLISHED and eligible. The MCP compatibility proposal also reached pending | **FAIL** |
| Change output `required` to `["workReceipt","workReceipt"]`. Expect invalid keyword caught | Direct MCP and A2A companion normalization returned COMPLETE. MCP missing-output supplementation also returned COMPLETE. MCP inline and A2A companion reached eligible publication via the reviewer. Separate minimal OpenAPI 3.1.1 GET with the same response schema returned UNSUPPORTED / INVALID_SCHEMA_KEYWORD | **FAIL** MCP/A2A, PASS OpenAPI control. Native duplicate case NOT_RUN |
| After eligible sample A2A publication, call `AuthorizedAcquisition.supplement` with original source, attempt, revision, skill and identical bytes. Recheck eligibility first with the same supplement UUID and then a new one | Exact replay true. Second UUID false. This exercises the authorized retention boundary directly after publication, not a second end-to-end HTTP call | PASS exact replay, **FAIL** preservation. MCP published eligibility NOT_RUN |
| On the separate pending MCP compatibility registration, repeat the same sequence against `incompleteMcpAttempt` and call `supplementedCard` after each write | Exact replay COMPLETE. Identical assertion with new UUID persisted, then reconstruction threw AMBIGUOUS_SKILL_SUPPLEMENT | PASS exact replay, **FAIL** preservation |

The duplicate violates [JSON Schema 2020-12 validation §6.5.3](https://json-schema.org/draft/2020-12/json-schema-validation#section-6.5.3). The integer counterexample is stronger for the adopted architecture. Each keyword is individually legal, yet the mandatory slot has no possible value. A generic meta-schema check alone would miss it. These are current correctness failures independent of the historical reporting gap. They do not demonstrate unauthorized publication, execution, credential exposure or a bypass of the human decision. No separate first-release security failure was established by this focused review.

**Independent critical review.** A separate read-only reviewer traced the four entry paths, reuse and eligibility, legacy Native handling, SDK parsing and supplement retention. The reviewer recommended withholding unconditional acceptance pending the contradictory-field probe and flagged second-UUID ambiguity and the Java receipt mismatch. The author independently exercised the contradiction and eligibility cases above. The reviewer did not run the probes or certify the final report. Findings remain open for maintainer disposition.

**Limits.** Full reactor, packaged live acquisition, demo access, browser testing, arbitrary schema satisfiability, independent SDK installs, fresh performance and R3 gates were NOT_RUN. Ontology changes, OWL consistency requalification and runtime payload execution are NOT_APPLICABLE to this assessment. The probes did not reach OpenAPI publication for the contradictory case by design. No claim is made for all versions, all policies or every keyword combination.

## SDK roadmap

[Approved R2.SDK.1–4](../../ROADMAP.md#r2-sdk-deliverables) adequately separate provider lifecycle from discovery. HTTPS is sufficient to implement all four paths today. No new SDK, generator, annotation system or mandated language binding is needed for this decision.

| Deliverable | Fit and remaining work |
|---|---|
| Existing [Java Native Provider SDK](../provider-sdk.md) | Context, prepared immutable packets, submission, receipt inspection, retries, instance registration, heartbeat and deregistration. Application owns startup and renewal. No general external acquisition, supplement or intent convenience API. Use authorized HTTP where needed |
| R2.SDK.1 Python Consumer | Authenticated Discovery, Describe and typed contract retrieval. No registration authority |
| R2.SDK.2 Java Consumer | Same consumption surface, separate from the Java provider lifecycle |
| R2.SDK.3 Python Provider | Startup, receipts, safe retries, instance lifecycle under existing policy. Dedicated external adapters are not specified. Document the supported origins explicitly |
| R2.SDK.4 TypeScript Consumer | Same typed consumer contract and error handling. No registration or execution role |

The three consumer packages should preserve server ranking, TLS, configurable timeouts and actionable errors. All four planned packages and onboarding examples remain required before release with clean packaged-server qualification in R3.

One concrete mismatch merits R2 alignment. [ProviderClient.receipt](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/ProviderClient.java) uses `Status.valueOf`. [RegistrationReceipt](../../libraries/karabakom-provider-sdk/src/main/java/org/karabakom/provider/RegistrationReceipt.java) lacks `REJECTED_DUPLICATE`, so that status becomes INVALID_RESPONSE. It also omits `remediationReason` and `publicationDecision`. HTTP can supply the missing information. This is separate from unchanged successful startup replay.

Prefer short reusable examples for OpenAPI export, MCP output declarations, A2A schema packaging and durable attempt storage. Reuse typed provider models to generate technical JSON when available, with developer review of optionality, descriptions, constraints and empty directions. A thin helper could encode the existing envelopes and correlate retries. Defer dedicated adapters and annotations unless repeated integration cost justifies them. Never generate semantic decisions from descriptions, hide missing evidence or duplicate the matcher. These are recommendations only.

## Approvals cold-start disposition

The [direct measurements](evidence/r1-5/approvals-measurements.csv) and [packaged HTTPS record](r1-5-production-qualification.md#approvals-latency-and-recovery) support **R3 requalification**. The baseline cold read timed out at 2,210 ms. Transaction-local head reuse and bounded membership checks reduced warm allocation from about 1.69 GB to about 171–173 MB. Quiet final cold reads took 1,236, 1,420 and 1,233 ms. Six warm reads took 203–278 ms. Packaged authenticated first reads after restart took 592, 1,136 and 885 ms. Three-client bursts admitted two and throttled one with 429, successfully retried after backoff. No packaged 504 was observed in that series.

Under overlapping development builds, cold probes took 1,307, 2,001 and 2,084 ms. The latter two timed out with two transaction entries and two ends each, followed by successful reads at 637 and 835 ms. Build overlap is correlated, without proving causation. The small quiet sample is relevant to ordinary workloads but provides no production capacity guarantee. Comparable CPU contention remains possible in deployment.

Repeat on the frozen candidate with stated CPU/memory limits, representative inventories and grants, reassessment, repeated restarts, bounded contention, bursts and recovery. Verify exact authorized pages, resource release and no partial results. Preserve the 2,000 ms deadline, work and response budgets, admission limits, backoff, transaction cleanup, authorization and final snapshot checks under [ADR 0033](../adr/0033-studio-bounded-read-architecture.md). No timeout increase, skipped reassessment or cross-request cache is justified.

## Decision register

| Classification | Issue and recommendation |
|---|---|
| Compliant | Provider-owned corrections, automatic qualification and matching flow, private Triage, independent pinned confirmation, governed publication and conditional reuse are present. Preserve the authority model and no Studio supplementation |
| Documentation gap | Clarify complete grants, companion revision and retry rules, provider intent, private status masking and unknown historical schema outcomes in onboarding |
| Acceptable compatibility constraint | Public A2A card plus per-skill companion, MCP complete-output publication rule and retained missing-only developer path, bounded protocol profiles, installed assignments and legacy non-binding Native scope |
| Accepted architectural limitation | Provider contracts may be unsatisfiable. Aggregate SHACL cannot certify schema correctness. See current disposition above. |
| Corrected in subsequent candidate | Second UUID could disable an active A2A publication. Protect established assertions before commit. Test both protocols, exact and conflicting retries, concurrent attempts, recovery and continued eligibility |
| R2 SDK requirement | Deliver approved four packages and examples, address Java receipt compatibility in provider onboarding and assess the small client fix separately. No new SDK scope authorized |
| R3 qualification requirement | Recheck cold-start and contention safety, packaged four-origin lifecycle and clean SDK consumers on frozen artifacts. This does not defer the correctness findings |
| Post-release enhancement | Optional generation helpers, wider dialects, independent detailed schema reports, per-shape history and any future human supplementation require separate decisions |

The original hold recommendation is superseded by the [current disposition](#current-disposition). The maintainer accepted R1.5 on 21 December 2026. The [R2 SDK requirements](../../ROADMAP.md#r2-sdk-deliverables) include both discovery filters, schema optionality and idempotent retries.
