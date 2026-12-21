# R1.5 final acceptance verification

21 December 2026 · **PASS WITH DOCUMENTED LIMITATIONS** · Level 3

The maintainer explicitly accepted the implementation and final qualification evidence for R1.5 on 21 December 2026. [D34 Administrative Ontology Management](../../ROADMAP.md#d34-administrative-ontology-management) is next before R1.6. Neither increment has started.

Scope is the local candidate based on 38a288d91371fee95b11a9175cff9b5732ddb461 with pre-existing uncommitted R1.5 work. This record supplements the [earlier qualification](r1-5-production-qualification.md) under [ADR 0034](../adr/0034-registration-decisions.md#protocol-native-semantic-qualification). No release, D34 or R1.6 decision follows from the checks.

## Consumer contract

The original closed grammar rejected explicit declaration filters. [Discovery](../semantic-discovery.md#request-and-evidence) and the [shared request schema](../discovery-v1.yaml) now expose two independent, optional booleans. DiscoveryHttp parses the same request for REST and MCP. DiscoveryService preserves previous Java constructors. SemanticRegistry collects evidence during publication eligibility checks on the same snapshot. The filter uses the visible binding revision for Native and operation identity within the qualified publication for generated bindings. It runs before compatibility assessment, ranking and result limits. Neither the stored evidence nor the returned candidate format changes.

For REST, POST to /api/v1/discovery/search with this body. For MCP, the same object is the arguments value of semantic_search.

```json
{"composition":"7256fd6563f5be259421978a0a165f4d5596417e3a764c6730201d30ed0ecbd9","capability":"urn:fixture:work:OrchestrateInternalWork","includeUnavailable":true}
```

The two isolated catalogs used the packaged four-origin fixtures and independent reviewer confirmation. Both included Native and OpenAPI with both declarations. The complete fixture included inline MCP output and an A2A companion. The minimal fixture omitted the tool's outputSchema and submitted the card without a companion. The fixture driver adapted verify-four-origin-canonical.py's R13B preparation and confirmation checks for two MCP targets and one A2A target. Both fixture sets used the same production registration and discovery code. The catalog grant and includeUnavailable isolate declaration checks from runtime leases.

| Requirement and additions to the body | Complete, REST and MCP | Minimal, REST and MCP | Result |
|---|---|---|---|
| No schema criteria | a2a, mcp, native, api | a2a, mcp, native, api | PASS |
| Both flags false | a2a, mcp, native, api | a2a, mcp, native, api | PASS |
| `"requireInputSchema":true` | a2a, mcp, native, api | mcp, native, api | PASS |
| `"requireOutputSchema":true` | a2a, mcp, native, api | native, api | PASS |
| `"requireInputSchema":true,"requireOutputSchema":true` | a2a, mcp, native, api | native, api | PASS |

These are ordered provider IDs from conditional results. The OpenAPI provider is api. Compatible and rejected were empty and truncated was false. A declaration does not establish semantic field compatibility or runtime readiness. Both listeners used TLS and audience-specific machine credentials. MCP tools/list advertised both booleans. The [request and response projections](evidence/r1-5/discovery-declarations.json) omit transport credentials, timestamps and unrelated candidate fields.

For example, the minimal catalog returned this projection for the following MCP call over POST /mcp. REST returned the same ordered providers for its arguments.

```json
{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"_meta":{"io.modelcontextprotocol/protocolVersion":"2026-07-28","io.modelcontextprotocol/clientInfo":{"name":"independent-python","version":"1"},"io.modelcontextprotocol/clientCapabilities":{}},"name":"semantic_search","arguments":{"composition":"7256fd6563f5be259421978a0a165f4d5596417e3a764c6730201d30ed0ecbd9","capability":"urn:fixture:work:OrchestrateInternalWork","includeUnavailable":true,"requireInputSchema":true}}}
```

```json
{"compatible":[],"conditional":[{"provider":"mcp"},{"provider":"native"},{"provider":"api"}],"rejected":[],"truncated":false}
```

## Authentication and regression

The existing tests/keycloak HTTPS rehearsal used a disposable Keycloak 26.4.7 realm on loopback port 28443 because 8443 was occupied. The HTTP administration route was internal to the disposable container. A first readiness attempt preceded startup. The first live verification authenticated the user and failed at READ. The test had omitted the managed human lookup required by ResourceServer.open. KeycloakCompatibilityTest now asserts denial before installing the subject-specific fixture grant. Two live runs then passed with zero skips, including the machine, consumer, Web and desktop tokens, scope denials and ID-token rejection. Public password, refresh and client credentials, machine password and interactive authorization, unregistered redirect and token exchange were rejected. Both temporary issuers were removed. The demo realm and production verifier required no changes.

## Requirements and evidence

| Requirement | Result | Observed evidence |
|---|---|---|
| REST and MCP membership, including exclusions | PASS | The five requests above against each catalog produced 20 successful searches. Omitted and explicit false gave identical ordered provider lists. The minimal catalog excluded A2A for either direction and MCP for output or both, including from rejected results. |
| Visibility and ranking | PASS | With both flags true, the restricted consumer saw only native on each transport and catalog. With maxResults 1 the full consumer saw a2a in the complete catalog and native in the minimal one, both truncated. The first additional REST control reached HTTP 429 after the five-call series on each server. Separate runs of all eight controls passed with the same limits. |
| Declaration semantics | PASS | NormalizedTechnicalContractTest exercises the empty MCP object, undeclared output, absent OpenAPI input and Native empty marker. DiscoveryRequestTest rejects null, numeric, string and duplicate flags. RegistryTest exercises both flags independently against reopened complete and minimal MCP and A2A publications. |
| Real authentication | PASS | Fresh KeycloakCompatibilityTest, one executed, no failures, errors or skips. Authorizations use local jurisdiction plus signed scopes. |
| Web | PASS | Edge loaded the matching deployed bundle, signed in through Keycloak, reached Registry, historical A2A and MCP Triage, ambiguous issues and validation, Approvals and the 3.5.3 proposal validation. |
| Windows | PASS | A Windows release capture entry point used byte-identical frontend/lib application files, the real AuthenticationService, Edge SSO and successful loopback callback. It reached Registry, Triage, Issues, Validation, Approvals, 3.5.3 and production-planning 1.4.0 publication validation. Automation drove navigation and launched the browser. Manual use of the shipping executable was NOT_RUN. |
| Persistent Manufacturing | PASS | Prior image c892b53c had an older backend and Web bundle. The running replacement matched the qualified JARs and Web asset. All three demo containers are running. |
| Backup and preservation | PASS | Stopped copies of all five volumes were compared byte for byte. An independent installation restore opened successfully. Stopped comparison after authenticated walkthroughs found only the reviewer login metadata changes detailed below. |
| Historical MCP and A2A decisions | PASS | Identical registration IDs, qualification revisions, issue lists and check results before and after deployment. Nine Triage entries and three pending approvals remained disjoint. No submission, reassessment or publication was requested. |

The historical MCP registration retained MISSING_OUTPUT_SCHEMA. A2A retained two MISSING_STRUCTURED_CONTRACT issues on one registration. Both remained private with failed qualification. The SHA-256 of their ordered origin, registration and qualification pins, issue items and checks was b84dd1fd3bd4b3f3ca25fe4fd6d4fc1d3ac865e4f47a8f139930b1b7dea70618 on both reads. Recorded failures and recorded unexecuted stages remain distinct from unknown observations. Studio showed “No result recorded” for missing independent schema validation. No evidence was backfilled.

### Deployment and recovery

The protected local Docker volume karabakom-r15-backup-c892b53c-v3 contains installation, tls, idp_data, idp_tls, runtime_data, original Compose files and the realm definition. The previous image is retained as karabakom:r15-recovery-c892b53c. To recover, stop the demo writers, restore each saved directory into a separate corresponding volume with ownership preserved, and use the saved compose.yaml and login-compose.yaml with the previous image. Keep the originals until verification. The installation was restored into a separate volume and read using the previous image. A full isolated identity-stack failover was NOT_RUN.

The local base Compose file and accept-compose.yaml select karabakom:r15-accept-38a288d9, image SHA-256 0384795f5b97bb17e6e674b106fc270db338381af82f96b03a0032e085cd1d10. Assembly used the repository Dockerfile and packaging layout with the verified reactor artifacts and the previously qualified, hash-matched Web release. All 77 JARs and main.dart.js matched inside the running container. The Web SHA-256 was 0fe2731721c8faf2f81657c1ee35dd03d9c972972d2ba8995ed78ae49f161e8d. Schannel curl could not establish local revocation status. Trusted Edge and authenticated requests succeeded.

Before and after database copies each held 81,652 quads. Their sorted digests were f20001ce17ff7aa7eabbed6e634b36dac1dd674dca446a7e8a8793523392f64f and f5ff93c16d3834a8e955939108e37f1d392f5f1ed8cd084a13beb5eaa2590c97. The symmetric difference contained one replaced human record. Typed comparison after normalizing lastLoginAt and version found all remaining fields equal. All other quads agreed, including business records, publications, registrations and histories. The installation file comparison outside the database excluded the runtime lock. No demo passwords, grants or TLS material were changed.

The runtime client shared the former Studio network namespace. Its restart failed after the stopped comparison. Recreating it from the same image and runtime_data volume attached it to the new Studio namespace. Six registrations and five normal renewals were observed. The temporary replica intentionally expires between registrations. The UI walkthroughs preceded this repair and do not establish live lease status.

### Verification record

[Final per-module Surefire counts](evidence/r1-5/acceptance-tests.csv) cover 87 suites and 1,042 tests with zero outstanding failures, errors or skips across runs. This is a combined result. Offline Maven verify completed upstream modules with the optional issuer skip, then failed test compilation in the last module due to two local variable names in the new test. After correction all ten server suites passed under verify with dependencies, 87 tests. The 15 normalization tests passed again with the extra empty-direction assertions. The isolated live issuer rerun replaced the skip. The complete reactor was not repeated as one uninterrupted command. Java 27.0.1 and Maven 3.9.11 on Windows were used.

An independent read-only review found no blocking authority or compatibility defect. The review identified repeated parsing of empty directions. The correction uses the normalized origin rules and inspects JSON only for an empty Native direction. Self-review included the task diff, evidence, contract and grant flow. New ontology terms, import changes, data migrations and reasoning changes were NOT_APPLICABLE. The scoped checks include current publication gating and existing semantic validation. No unrelated earlier campaign is claimed as a fresh run.

Local logs and disposable harness adaptations were under .local-demo/r15accept. The authenticated capture evidence is local under .local-demo/r1-3-e/accept-walk. The first pre-deployment pending traversal failed an assertion during build overlap. The original HTTP status was not captured. The repeat and post-deployment traversals returned 200. This is insufficient to draw a new performance conclusion.

## Final maintainer acceptance

**R1.5 — PASS WITH DOCUMENTED LIMITATIONS.** The accepted architectural baseline includes protocol-native semantic qualification, optional MCP output and A2A structured contracts, registration and supplementation idempotency, and equivalent REST and MCP schema filters. Preserve contextual validation in place of standalone Validation and the approved [Enterprise Compact, application header and login designs](../studio-design-conventions.md).

- Human schema supplementation remains deferred beyond the first release.
- Missing historical evidence remains unknown.
- Schema satisfiability remains the provider's responsibility.
- [R3 requalification](../../ROADMAP.md#mandatory-r3-qualification) of Approvals cold starts and contention is mandatory with the current bounds, cleanup and recovery checks.

The acceptance covers the combined evidence and Windows harness limitations recorded above. It grants no release or subsequent implementation authorization.
