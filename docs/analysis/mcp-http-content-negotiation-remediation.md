# Step 23.6.3.2 · MCP HTTP content negotiation

## Defect and production path

Two fresh installations, native and insurance, reproduced the defect with the retained package. On each installation the independent HTTPS client held the authenticated consumer, request body, route and MCP headers constant for three tools/list requests. The implicit JSON/SSE pair returned 200 and a complete catalog of three tools. Giving both entries an explicit weight of 1 or 1.0 returned 406 in all four weighted requests. These observations supplement the [original scoped FAIL report](mcp-scoped-conformance-qualification.md).

Jetty terminates TLS and supplies the servlet request to McpAdmission. After route checks, principal admission, POST and the declared body size check, its old acceptsJson method split each field on commas and returned false upon encountering any semicolon. This accounted for the 406 before SDK dispatch. The SDK's HttpServletMcpTransport checks the request Content-Type and MCP metadata. Its synchronous result branch writes JSON. The production tools use this branch. SDK support for other response paths does not make an SSE result available from these handlers.

The replacement checks whether the existing response is acceptable. It passes the request headers through to the SDK unchanged. Jetty's RFC 9110 quoted-string tokenizer preserves quoted delimiters and escape sequences. Jetty's QuotedQualityCSV.getValues() discards zero-weight entries. Its parser also recognizes lowercase q only and accepts floating-point syntax outside the qvalue grammar. That loses the evidence needed to honor a specific exclusion.

## Expected production decisions

RFC 9110 combines repeated list fields in order. An omitted weight equals 1. A weight from 0 to 1 can have up to three decimal places. Zero excludes the corresponding representation. For a given representation the most specific applicable range determines its quality. A positive lower preference for JSON still permits a JSON response. A server honoring an unsatisfied preference can send 406. [Field lines](https://www.rfc-editor.org/rfc/rfc9110.html#section-5.2) · [Weights](https://www.rfc-editor.org/rfc/rfc9110.html#section-12.4.2) · [Accept](https://www.rfc-editor.org/rfc/rfc9110.html#section-12.5.1) · [406](https://www.rfc-editor.org/rfc/rfc9110.html#section-15.5.7)

The selected MCP revision requires POST clients to list and support both JSON and SSE. Servers may answer with either. Explicit exclusion of either type falls outside the client profile. The existing listener also serves HTTP clients whose preferences permit its JSON representation even if their headers omit the explicit MCP pair. This tolerance confers no additional capability. [Streamable HTTP, Sending Messages](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http)

In the matrix, J denotes application/json and S denotes text/event-stream. Status assumes an otherwise valid, authorized tools/list POST. Positive examples expect a JSON-RPC result with the request ID.

| Accept input | HTTP interpretation and MCP client profile | Expected |
|---|---|---|
| J, S; both q=1, 1.0 or 1.000; mixed implicit/explicit | Equivalent, both supported | 200 |
| J;q=0.8, S;q=0.5 or J;q=0.001, S;q=1 | Both supported, JSON available | 200 |
| J;q=0, S;q=1 or both zero | JSON excluded, outside client profile | 406 |
| J;q=1, S;q=0 | JSON permitted, outside client profile | 200 |
| J;q=0, S, */* or application/* | Explicit JSON exclusion wins | 406 |
| S;q=0, J, */* | Explicit SSE exclusion wins for SSE, JSON permitted | 200 |
| */*, application/* or missing field | JSON permitted by HTTP, explicit MCP pair absent | 200 |
| Empty field, text/plain alone or S alone | No matching JSON range, outside profile | 406 |
| Reversed order, mixed case, uppercase Q, optional whitespace, repeated fields, unrelated ranges | Combined ranges list both and permit JSON | 200 |
| J;profile=v1 alone; same range plus unparameterized J and S | Profile absent from result, only bare J matches | 406; 200 |
| Invalid/negative/excessive q, four fractional digits, duplicate q, malformed type or unterminated quote | Local rejection policy | 406 |
| Same matching range with conflicting weights | Ambiguous effective preference, local rejection policy | 406 |
| Header exceeds connector limit | Connector rejects before application processing | HTTP size rejection |

Empty list elements are ignored. Media parameters constrain a range independently of q. All parameters must have valid syntax and unique names within each range. Conflicting weights across identical ranges applicable to the result are rejected. Unrelated ranges cannot change the result's effective quality. The filter leaves rate and concurrency accounting in place and retains an empty response body for its admission failures. The SDK continues to own JSON-RPC errors after dispatch.

## Packaged wire observations

| Authenticated tools/list, same body within each installation | Native before | Insurance before | Native after | Insurance after |
|---|---:|---:|---:|---:|
| Both implicit | 200 | 200 | 200 | 200 |
| Both q=1 | 406 | 406 | 200 | 200 |
| Both q=1.0 | 406 | 406 | 200 | 200 |

The native baseline returned 19,451 bytes of `application/json;charset=utf-8` for the implicit control. Both original weighted failures returned zero bytes with no Content-Type field. The independent Python client wrote repeated fields separately over verified TLS. After correction all successful negotiation controls returned the same UTF-8 JSON media type. Admission-level 406 responses remained empty with no Content-Type. Jetty rejected the oversized header with 431 and a 398-byte HTML error page before servlet dispatch.

On insurance, server/discover and tools/list produced equivalent complete JSON-RPC envelopes with implicit and explicit weights, the tools-only capability and exactly three tools. For semantic_concepts, semantic_search and semantic_describe, the text copy decoded to the structured result. The compared values matched between requests after excluding the search evaluation timestamp. An authorized execution error still returned 200 with isError. Unknown and caller-concealed tools returned 400/-32602. An unsupported method returned 404/-32601. Missing method metadata and an invalid protocol revision returned 400. An incorrect request Content-Type returned 415 with an empty body.

## Security and protocol controls

**PASS.** The packaged security profile passed. Both acceptable and malformed Accept fields on unauthenticated requests returned 401 with empty bodies. The filter continues to check TLS, Host, Origin, endpoint, credentials, audience and an effective local grant before the negotiation decision. Operation-specific checks continue through SDK dispatch. The weighted control with a describe-only consumer could not invoke semantic_concepts. Connector limits, route scopes, request size, per-consumer and global rate limits, concurrency slots, no-store headers, audit calls, visibility filtering and runtime ownership retain their original code paths. The MCP connector remains opt-in. The production probes separately observed 421 for a different Host port, 403 for a different Origin and failed TLS verification for a different peer name.

The isolated diagnostic catalog exercised a sampling prerequisite. With the appropriate grant, an omitted capability produced 400/-32021 and declaring it allowed the call. A narrow caller could not discover or invoke the protected diagnostic, and the step-up control returned 403. The targeted official server-stateless fixture run recorded 23 successes, two failures and five skipped checks, exit 1. Both missing-capability checks passed. The two unresolved cases concern the named streaming and logging diagnostics. Those results are fixture evidence only. No official score was revised. The full official suite remains outside this step.

## Reactor and dependency evidence

**PASS, Standard plus targeted HTTP verification.** The ten new authenticated listener tests failed five positive-weight expectations against the original implementation. All 16 focused transport tests passed after correction. The single clean Maven verify completed in 2 minutes 22 seconds with 683 tests, zero failures, errors or skips. Comparing the complete Surefire class/name multiset to the accepted reactor preserved all 673 identities and added ten. All reactor POMs matched the qualified source. Maven Enforcer dependency convergence passed. The package retained 65 dependency JARs, with all 55 external coordinates matching their qualified SHA-256 fingerprints. The stable runtime baseline includes Temurin 27, MCP SDK 2.2.0, Jetty 12.1.15, Servlet 6.1.0, Reactor 3.9.0 GA, Jackson BOM 3.2.4, Jena/TDB2 6.3.0 and Nimbus 10.9.1. The application JAR SHA-256 is `1be1a812911b780b8a30cf716e709ccf4874c38189adf3609bff7efdebdfe1ff`; its class entries contained no diagnostic tool name.

## Maintenance and independent review

The old admission predicate and its unweighted-profile comment were removed. The new package-private Java class documents its bounded responsibility and has the Apache-2.0 SPDX header. No public API or dependency declaration changed. The operating guide now documents the weighted header and the JSON exclusion.

An independent reviewer traced both the container and SDK paths, checked the dated specifications and identified a field-combination issue in the first implementation. Combining all lines before tokenization and testing a quoted parameter split across fields resolved it. Review also prompted explicit verification of the wire charset, parameter specificity, malformed quotes and the exact 415 status. These controls distinguish the negotiated result, an admission error and an SDK error.

The reviewer compared the sanitized before/after ledgers and reactor and dependency inventories, and returned **PASS** for this correction with no outstanding finding. The separate scoped production search probe included a legacy task member, extension metadata and unsolicited requestState and received the historical 400/-32602. Single-variable controls accepted the task member and extension declaration individually, and rejected unsolicited state. Ordinary authorized weighted search succeeded.

## Final qualification and evidence locations

| Check | Evidence state and result |
|---|---|
| Packaged matrix and operations | **PASS.** All 55 independent HTTPS checks met expectations, comprising 27 native and 28 insurance probes. The native tools/list body was 19,451 bytes for every successful negotiation. Mixed case, positive fractions, quoted delimiters and repeated field lines all returned 200. Explicit JSON q=0 over a wildcard and matching UTF-8 q=0 over positive bare JSON returned 406. An unrelated unterminated quoted parameter, invalid q, duplicate q and conflicting JSON ranges returned 406. |
| REST/MCP semantic parity | **PASS.** The representative native profile exercised real catalog data and different visibility for the full and limited consumers. |
| Historical cross-domain workflow | **PASS.** Eight ordered queries on REST and MCP against fresh and reopened installations produced 32 successful responses. Each query had one normalized result fingerprint across the four observations. Both store integrity checks passed. Maximum observed request time was 226.58 ms. |
| Resource ownership and reasoning | **PASS** for the exercised workflow. The diff leaves the single store owner, live registry, prepared OWL Micro session and shipped 2,000 ms deadline intact. The sustained reasoning workload and recovery suites were outside this step. |
| Targeted official fixture | **FAIL** at scenario level, 23/2/5, exit 1. Both affected missing-capability assertions passed. The diagnostic classpath was isolated from the production package. |
| Full official suite | **NOT_RUN** in this step. Final execution belongs to separately authorized Step 23.6.4. |

The packaged matrix entry point is `tests/packaging/mcp_negotiation.py`. Run it against a built copy with the packaging client's Python dependencies, configured Temurin and isolated fixture environment. The Standard reactor command was `mvn clean verify` in a disposable copy with isolated settings. No Git command ran. The retained local evidence directories under the temporary directory are:

- `kb23632-wire-9218c68fd8a94bcc9f4adb5b2ac46014` contains before-native.json, before-insurance.json, headers-native.json, wire-final.txt, native.txt, security.txt and history.jsonl. Final wire ledger SHA-256 `1d5438321fa0b6c030d2110ca71db947b1a94679bed5cc2ae811ec514f5224c1`. Historical workflow ledger SHA-256 `05d748f8a3eeb9f0fc2484d3e9417d5f2c644207d748a6fe888e0aeb0e23bfc7`.
- `kb23632-build` contains before.txt, focused.txt, charset.txt, reactor.txt and acceptance.json with test identities and artifact comparisons.
- `kb23632-scoped` contains production.json, tls.json, patterns.json, fixture.json and controls.json. The targeted referee selected server-stateless at revision 2026-07-28. The fixture driver completed successfully and recorded the inner referee's nonzero exit. An initial launcher using a Python installation without the schema validator stopped at import; the retained observations were generated with the qualification Python 3.14 environment.

## Changed files and preservation

| Workspace path | Change |
|---|---|
| libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpAdmission.java | Delegate the admission decision at the existing boundary. |
| libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/JsonAccept.java | Evaluate the existing UTF-8 JSON representation. |
| libraries/karabakom-mcp-server/src/test/java/org/karabakom/mcp/McpFoundationTest.java | Ten parameterized HTTPS cases. |
| tests/packaging/verify-mcp.py | Allow a verification callback to reuse the isolated installation. |
| tests/packaging/mcp_negotiation.py | Independent client and packaged matrix. |
| docs/semantic-discovery.md | Current operator guidance. |
| docs/analysis/mcp-http-content-negotiation-remediation.md | This assessment. |

Filesystem inspection and SHA-256 comparison covered 818 pre-existing nongenerated workspace files. Only the four existing files identified above changed and the other three are additions. All 349 protected ontology files and all 70 pre-existing analysis files matched their entry hashes. The original Step 23.6 FAIL report retains `07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0`. Builds and fixture outputs used disposable directories outside the working tree.

The four raw index paths were resolved from the filesystem. The live .git/index retained SHA-256 `124e21c8d2ce1bbcc8242d53de57b21dabb22b1011812aa789dbe65ef2b5d5f8`. The two kb236 copies (kb2361-work/copy and kb236-final/copy) and the karabakom-236 retained checkout each retained `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb`. The per-command Git inspection journal has zero entries. No preservation exception was used.

## Acceptance decision

**Step 23.6.3.2 PASS.** The production interoperability defect is closed for the synchronous MCP transport. The result covers the qualified package and the representative checks above. **Step 23.6.3 remains BLOCKED** pending its remaining acceptance conditions and maintainer dispositions. **Overall Step 23 remains FAIL. Step 24 remains on hold.** The original Step 23.6.3.1 FAIL report and historical conformance scores stand. Step 23.6.4 has not started.
