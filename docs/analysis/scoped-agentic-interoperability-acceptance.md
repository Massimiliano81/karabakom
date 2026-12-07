# Step 24.12 — Scoped Agentic Interoperability qualification

## Decision

**Acceptance recommendation: PASS for maintainer review.** The official independent MCP Java SDK 2.2.0 consumed four published origins through one packaged authenticated HTTPS Banking installation and one Semantic Registry snapshot. It also exercised the three supported discovery tools in the retained native qualification. No production code, protocol profile, Maven module or runtime dependency changed. Step 24.13 remains unopened.

**Historical disposition, preserved:** the initial Step 24.12 assessment was **NOT PASS for maintainer review** because the four origins had only been observed in separate installations. The common-installation run below closes that sole remaining gap. The historical failed assessment is retained here as evidence of the qualification sequence.

Physical storage failure and supported recovery remain **NOT_RUN**, deferred to Step 27 and mandatory before public release. The Step 24.11 historical index observation remains closed.

## Client, protocol and reproduction

The one selected independent client is the official **MCP Java SDK 2.2.0** (`io.modelcontextprotocol.sdk:mcp-core` and `mcp-json-jackson3`). The packaged `mcp-core-2.2.0.jar` SHA-256 is `92859034871b85dde8e2d1523c8d0b5764f282255e6af145e804a6d6419ce672`. The qualification probe uses only the SDK's public `McpClient`, `McpSyncClient` and `HttpClientMcpTransport` APIs, Java's HTTPS TLS stack and Jackson JSON. It uses no Karabakom internal Java API or proprietary client library. SDK 2.2.0 was already an authorized server runtime dependency; this increment adds no production dependency. The Python harness drives fixture setup and assertions, and is not the selected MCP client.

The SDK negotiated the server's declared `2026-07-28` protocol through `server/discover`, then used Streamable HTTP POST over the packaged HTTPS MCP endpoint. The fixture generated a disposable certificate and bearer tokens. The Java client trusts only that certificate and sends the token in an `Authorization: Bearer` request header through the SDK transport customizer. No LLM, provider invocation, outbound MCP tool call or A2A agent invocation occurs.

With Java 27 selected in `JAVA_HOME`, the existing built packaged artifacts and Python 3.14 qualification dependencies available, reproduce from the repository root:

```powershell
$env:JAVA_HOME = 'C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
py -3.14 -X utf8 -B tests/packaging/discovery/scoped_agentic_interop.py
py -3.14 -X utf8 -B tests/packaging/discovery/import_publication_parity.py banking --source-type openapi --sdk-probe
py -3.14 -X utf8 -B tests/packaging/discovery/import_publication_parity.py insurance --source-type mcp --sdk-probe
py -3.14 -X utf8 -B tests/packaging/discovery/import_publication_parity.py manufacturing --source-type a2a --sdk-probe
py -3.14 -X utf8 -B tests/packaging/discovery/common_installation.py
```

Each command creates disposable credentials, certificates, store and packaged HTTPS listener. The SDK request takes the token through standard input; secrets are absent from command arguments and source. The Java source probe is [McpSdkProbe.java](../../tests/packaging/discovery/McpSdkProbe.java), orchestrated by [scoped_agentic_interop.py](../../tests/packaging/discovery/scoped_agentic_interop.py) and the existing [packaged parity harness](../../tests/packaging/discovery/import_publication_parity.py). The qualification uses the current supported protocol, transport and authentication profile without broad client certification.

## Fresh packaged evidence

| Check | State | Observation |
| --- | --- | --- |
| Native SDK interoperability | PASS | Packaged native listener advertised protocol `2026-07-28` and all `semantic_search`, `semantic_concepts`, `semantic_describe` tools. The SDK invoked all three, consumed `structuredContent`, and the harness validated arguments and successful results against the advertised JSON Schemas. Search returned four conditional published bindings. An invalid composition returned the existing `COMPOSITION_MISMATCH` structured application error. SDK invalid authentication failed with HTTP 401. A discovery-only consumer did not see `semantic_describe` in the SDK catalog. `%TEMP%/kb2412-native-final2.log`. |
| Native REST/MCP parity | PASS | SDK search and authenticated REST search in the same fixture agreed on the complete structured projection except the request-specific `evaluatedAt` time. Snapshot, identities, contracts, bindings, availability and authorized visibility matched. `%TEMP%/kb2412-native-final2.log`. |
| Native negative-case regression | PASS | The packaged `verify-mcp.py --profile native` run exercised challenge/bootstrap, denied authentication and authorization, invalid tool arguments, schema checks, private visibility and the shared rate limit through the established HTTPS harness. `%TEMP%/kb2412-native-regression.log`, SHA-256 `3f1d8d0f0bdb8d56adf5f826a0eb862cb2e6b66ed23e4bbd995305ffd2f0b485`. |
| OpenAPI Banking | PASS | The SDK found the governed published `lookup` REST binding with GET `/lookup`, HTTPS endpoint, input/output field selectors and `NO_ACTIVE_INSTANCE`. Its complete structured projection equaled same-state authenticated REST except `evaluatedAt`. Pending and withdrawn entries stayed absent in the existing fixture parity path. `%TEMP%/kb2412-openapi-final.log`. |
| MCP Insurance | PASS | The SDK found the governed published `lookupEntity` MCP binding, endpoint and JSON Pointer input/output selectors with `NO_ACTIVE_INSTANCE`. Complete same-state authenticated REST parity passed. Pending and withdrawn entries stayed absent in the existing fixture path. `%TEMP%/kb2412-mcp-final.log`. |
| A2A Manufacturing | PASS | The SDK found the published `SendMessage` skill binding, endpoint, advertised agent/skill, field selectors and security requirement metadata with `NO_ACTIVE_INSTANCE`; the same-state REST comparison passed. The fixture's existing governance path checks pending, withdrawn and replay visibility. `%TEMP%/kb2412-a2a-final.log`. |
| Single representative installation with all four origins | PASS | One disposable Banking composition and TDB2 Semantic Registry received a real native provider registration, then governed OpenAPI, MCP and A2A publications. The final packaged HTTPS listener served all four through the official SDK 2.2.0. Four `semantic_search` results carried the same final snapshot and matched equivalent authenticated REST projections except request-specific `evaluatedAt`. Exact offering, contract, binding, operation, protocol, endpoint, REST route, A2A advertised agent/skill, and A2A security metadata assertions passed. All four reported `NO_ACTIVE_INSTANCE`. `%TEMP%/kb2412-common-final.log`, SHA-256 `ccb8ce90cb55cb496d0e4264b24063f0840b62e47cf2297d510ec4ea2dfa4bd7`. |

The earlier separate-origin imported SDK calls occurred immediately after publication and **before** the existing harness's later synthetic lease rehearsal; they observed `NO_ACTIVE_INSTANCE`. The new common installation creates no leases. Its four SDK searches all report `NO_ACTIVE_INSTANCE`. Semantic discovery does not execute providers.

The Java SDK consumes full result objects; the harness validates their advertised schemas and compares same-state REST projections. Those projections include semantic capability, offering, contract and binding identities, technical fields, protocol and endpoint metadata, availability and applicable A2A security metadata. The existing grant checks keep private, pending, withdrawn and unauthorized resources inaccessible. The SDK itself demonstrated an HTTP 401 and grant-filtered tool catalog. The fresh native packaged regression supplies direct protected-call 403 and invalid-argument observations through the established HTTPS client. The SDK client locally rejects a call to a tool omitted by the restricted catalog.

The configured discovery deadline remains 2,000 ms. The accepted policy is PASS at or below 2,000 ms, non-blocking WARNING above 2,000 through 4,000 ms, and FAIL above 4,000 ms. No new performance benchmark or deadline change was made. SDK process startup time is not a discovery request measurement.

The final A2A fixture's existing deadline observation was 56.915 ms for REST and 40.834 ms for MCP, both PASS. The raw final log SHA-256 values are: native `ee2710eeb4e9d8d0bf63507637b4dd70c135a8fee58894a9668d542ad2cf112e`, OpenAPI `df3867c48490658de36594465dd685445cbad82fe549d03f6cb82e1ea4da47d2`, MCP `713580e96fc533c051e1cb496b729695e4849c9395077271b1cfd454adcc924c`, and A2A `f4c72776a2cbcc8d98f2bcdd0f37c2641ee436754d044f3bdf8f223c38112108`.

## Regression, semantic and inventory accounting

| Check | State | Basis |
| --- | --- | --- |
| Java 27 complete reactor, 967 distinct identities | REUSED | [Accepted Step 24.11 run](essential-integration-management-api-acceptance.md) executed `mvn -o -B -q clean verify` on all 26 Maven projects and 967 distinct cases. From its implementation commit to this task's HEAD, only the Step 24.11 documentary closure and SBOM changed. This task changes qualification harnesses and documentation only; reactor sources, POMs, ontologies and tests are unchanged. The accepted identity inventory still has 967 distinct pairs. A fresh reactor was not needed for this delta. |
| Packaged dependency and SBOM integrity | REUSED | The accepted CycloneDX 1.6 SBOM is unchanged (SHA-256 `6d16706647220ac3c6f33a91734b37c0ddc0e717be5d9975f0d1902b8392c276`). The earlier Step 24.12 inventory check matched all 70 packaged library JAR hashes: 11 internal and 59 authorized external; none missing or changed. The original 55 accepted external fingerprints remain included. No packaged dependency, POM or SBOM input changed in this closure. |
| Semantic resource validation | NOT_APPLICABLE | No ontology, mapping, SHACL, semantic engine or supported discovery contract changed. Fresh packaged searches cover the affected semantic discovery observations without requalifying ontology meaning. |
| Physical storage failure and supported recovery | NOT_RUN | Deferred to Step 27 by the accepted baseline. |

## Review, changes and limitations

The earlier focused independent review inspected the qualification probe, packaged evidence and retained evidence applicability. It confirmed the official SDK's independence and native interoperability, and identified two material gaps: imported SDK results initially lacked a direct same-state REST comparison, and the fixtures did not share one installation. The direct comparison was added and the affected imported runs repeated. The review also called for explicit SDK authentication evidence; the final native run added invalid-token and restricted-catalog checks. A narrow correction review found no further material interoperability defect. The final harness change moved the SDK checkpoint into the A2A branch without changing the OpenAPI/MCP checkpoint behavior.

For this closure, one focused independent reviewer inspected the common-installation fixture and successful raw run. The reviewer confirmed that one installation directory and TDB2 store receive all four publications, the final packaged HTTPS listener serves the official SDK, and all four structured SDK projections compare with same-state REST at snapshot `0f0a239f-617a-4385-9e1e-18508c2c480e`. No material common-fixture defect was found. The reviewer identified stale report and roadmap wording, reproduction, changed-file inventory and exit-index accounting; those documentary findings were corrected in this closure.

Changed files are `tests/packaging/discovery/{McpSdkProbe.java,scoped_agentic_interop.py,import_publication_parity.py,common_installation.py,ImportPublicationSeed.java}`, `tests/packaging/verify-mcp.py`, this report and `ROADMAP.md`. The closure adds only the common-installation driver and an opt-in existing-store mode to the import seed fixture, alongside the report and roadmap update. The earlier harness change exposes its disposable work directory to a verification callback. No historical qualification report or accepted SBOM was edited. Qualification code adds no production endpoint, transport, tool or lifecycle state.

At this closure's entry the raw `.git/index` SHA-256 was `57329227ab234a2b16a5734120393f442335ff594f5da7cba6e1723f35dd7d2f`, with no staged entries. The working tree already contained the six Step 24.12 files from the accepted separate-origin observations. At exit, read-only inspection returned the same index SHA-256 and an empty staged inventory. The working tree contained only the eight changed or new task files listed above. No stage, unstage, commit, reset, branch switch, push or index refresh was performed.

Supported limits: one official SDK version and one Streamable HTTP HTTPS profile were exercised; no broad client framework certification or external provider execution is claimed. A single Banking composition is the representative common installation; no three-sector common installation is claimed. The physical recovery gate remains deferred to Step 27. **Step 24.12 is ready for PASS maintainer review; Step 24.13 must await maintainer acceptance.**
