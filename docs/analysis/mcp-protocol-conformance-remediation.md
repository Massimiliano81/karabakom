# MCP protocol conformance remediation

## Acceptance decision

**Step 23.6.3 BLOCKED.** Original **69 passed / 82 failed**, exit 1. Final **81 passed / 80 failed**, exit 1. The final scored scenarios had 66 passed and 36 failed checks. Unscored scenarios had 15 passed and 44 failed checks. The production-specific checks passed within the coverage below. The official gate remains open. Overall Step 23 remains FAIL. Step 24 remains on hold. Step 23.6.4 requires separate authorization.

## Original evidence and reconstruction

Step 23.6 used the authenticated packaged listener, Node 26.13.0 and the dated server requirement set. The [historical report](mcp-discovery-server-final-acceptance.md#conformance-scenario-ledger) and retained official.log establish 50 scenario verdicts. The driver created the result directory with TemporaryDirectory and released it. The original bulk check objects, wire messages and individual exception records are unavailable. Four later isolated checks files survive. Their verdicts cannot replace the original suite result.

The replay used the retained original server JAR and dependency inventory in kb236-final/runtime.json. Missing dependency files in the archived copy were supplied from the new clean package after a SHA-256 match. All 65 dependency bytes and the original application JAR matched the historical inventory. All 50 replay scenario counts matched their historical rows. The runner wrote 49 checks files. Its own summary counted one additional failure when tasks-capability-negotiation aborted on a rate-limited discover. That failure has no recoverable assertion ID. The 81 assertion identities below describe the replay. A matching count cannot prove the identity of a lost historical wire exchange.

## Frozen referee and commands

Runner 0.2.0-alpha.12 tarball SHA-256 `6cd489231fe6a90de07ce940b1945ffef7d11063d17558b0a4c12a00f0e6f41f`, executable dist/index.js `b56fb575e61edaac83c2008af40a6a78b47815c4038a02a9b04cd336d38832a0`, requirements/2026-07-28.yaml `ae2f4f6210fd729e2e318edd5bbfa31a43cee0bc608e48052fa26dbf1d939b57`. The installed executable, package metadata and frozen YAML matched their archive members. An anonymous read of the official npm registry release metadata independently verified the tarball SHA-512 SRI. Node v26.13.0 ran both packages. See registry.json. The manifest anchors scoring at alpha.10, with 37 server scenarios and 13 non-scoring server scenarios. Client and Authorization Server suites exercise different roles. No expected-failures file was used. [Official runner](https://github.com/modelcontextprotocol/conformance) · [Selected specification](https://modelcontextprotocol.io/specification/2026-07-28)

Local reproducibility materials are in `%TEMP%/kb2363-d0e3c7d2-abc5-4b70-a92a-e2b13e77a5e2`. build.py creates an isolated source copy and empty Maven user/global settings. probe.py runs the packaged test issuer, local policy and combined JVM through tests/packaging/verify-mcp.py. launch.py starts the selected driver with allowlisted host paths and disposes of subprocess text. The following argument patterns omit the ephemeral authority and local paths. Run launch.py from the evidence directory with py -3.14 -I -B. Each fixture generates fresh credentials. Use a fresh evidence directory for further runs.

~~~text
mvn.cmd -s <empty-settings> -gs <empty-settings> -B -o clean verify
launch.py reconstruct
launch.py isolated
launch.py renew
launch.py wire
launch.py security
launch.py native
launch.py banking
launch.py cross-domain
node --import <renew.mjs file URL> <pinned dist/index.js> server --url <exact HTTPS resource> --requirements 2026-07-28 --timeout 120000 -o <fresh directory>
node --import <probe.mjs file URL> <pinned dist/index.js> server --url <exact HTTPS resource> --scenario <identifier> --spec-version 2026-07-28 -o <fresh directory>
repeat_batch_class.py --root <built copy> --cross-fixture <kb236-rest-b99upyu0> --manufacturing-fixture <tmpm8e3n1l3> --ledger <new ledger> --historical
~~~

## Operational arrangement and raw outcomes

The native catalog machine requests the three authorized scopes at its exact resource. Its bearer is injected into a newly constructed request only at that URL with redirects refused. The local CA authenticates TLS. Other role or unauthenticated probes run separately. The preload records only assertion ID, name, status and selected diagnostic categories. The sequenced run also records method and status for authenticated fetches. Other filesystem report payloads are discarded before writing. These projections omit message bodies, raw headers and exception text. Stored HTTP numbers in checks.json may also occur in expected values. traffic.json records observed statuses. No diagnostic tool or authentication switch entered the runtime.

| Run | Passed / failed | Inner exit | Interpretation |
| --- | --- | --- | --- |
| Historical and unpaced original-package reconstruction | 69 / 82 | 1 | Original budget exhausted. |
| Current package after three targeted scenarios, 1,150 ms spacing | 59 / 95 | 1 | Same consumer window, with HTTP 429. |
| Fresh current package, 2,180 ms spacing | 60 / 77 | 1 | The 30 s default scenario timeout interrupted stateless assertions. |
| Fresh current package, same spacing and 120 s scenario timeout | 81 / 83 | 1 | Intra-scenario delays affected time-sensitive probes. |
| Fresh package, pauses between scenarios and one short-lived token | 78 / 79 | 1 | No rate-limited fetches. The last 22 requests received HTTP 401 after the 300 s token expired. |
| Final fresh package, pauses between scenarios and credential renewal | 81 / 80 | 1 | Retained official verdict. |

The final client renews its 300 s machine credential after 150 s using the same synthetic client, registration, issuer, scope and resource. It sends its client credential only to the discovered test issuer over verified loopback TLS. The final client keeps normal request timing within each scenario. After at least 14 authenticated fetches, the reporting hook waits for a 61.5 s window before continuing. The runner timeout is 120 s. Global admission remains 240 arrivals per minute, with 30 authenticated requests per consumer per minute. Final CLI outcome comes from renew-full.json. renew.exit records fixture setup and teardown. A clean isolated server-stateless probe returned 21 successes, four failures and five skips. The isolated tools-list passed four checks. The extra suite attempts retain the effects of pacing and timeout selection.

## Normative applicability and residual limits

| Group | Applicable behavior | Independent production evidence and remaining boundary |
| --- | --- | --- |
| Stateless | Per-request version, client metadata, discover and declared capabilities. Actions conditional on client capability require negotiation. | Isolated stateless and HTTPS probes. Missing diagnostic callbacks prevent some runner assertions from reaching the interaction. |
| Transport | Request method, name, version and body agreement, valid response envelope, Host and Origin checks. | Authenticated TLS checks verify matching and mismatched headers, UTF-8 name sentinel validation, negotiation, unknown methods and JSON result IDs. Raw header tests use plaintext against TLS. Foreign TLS identity and nonmatching Origin break the runner DNS fixture. |
| Tools | Advertise available tools and enforce permissions independently on each call. Successful structured output must satisfy its schema. Unknown tool is a protocol error. | Native, banking and security profiles cover real catalogs, failures and versioned results. Text, image, audio and progress diagnostic names do not belong to this catalog. |
| Cache | Completed discovery and list results require a nonnegative TTL and a valid scope. Caller-specific results require private scope. | McpListener and SemanticTools use TTL zero and PRIVATE. The applicable hints passed in isolated caching. List hints for other primitives depend on implementing their methods. |
| Optional primitive | Prompts, resources and completion are optional. A server must accurately declare the available methods. | Discovery advertises tools only. Authenticated unsupported methods return JSON-RPC method-not-found. No optional primitive added. |
| Stream | Streamable HTTP permits a single JSON response. If the server streams, stream sequencing and disconnect cancellation rules apply. | Server uses synchronous JSON responses. It provides no independent SSE subscription service. Core HTTP cancellation does not require the stdio cancellation notification. |
| Multi-round | Interactions requiring client input are conditional on features and client capabilities. | Catalog operations complete synchronously. Named diagnostic tools needed to initiate sampling, roots or elicitation are absent. Generic negative assertions still require individual interpretation. |
| Tasks | Experimental negotiated extension. Ordinary core requests remain subject to normal dispatch rules. | Extension absent, unsupported tasks/list rejected. Special task result, polling and mutation paths unavailable. |
| Schema | Schemas used by production tools are subject to validation. A specific 2020-12 diagnostic tool is a runner dependency. | Versioned schemas and packaged Draft 2020-12 assertions. Generic fixture lookup cannot verify production tool outputs. |
| Custom header | Parameter mirroring applies when a tool declares x-mcp-header. The MCP standard routing headers have independent requirements. | No production annotation requires custom parameter headers. Standard method/name headers exercised over HTTPS. |
| OAuth roles | Karabakom is a protected resource. Issuance, default grants and client acquisition belong to the separate issuer and client. | Security profile checks client defaults, step-up, independent scopes, resource indicator, exact audience, local grants and filtered catalog with fresh synthetic identities. |

[Version negotiation](https://modelcontextprotocol.io/specification/2026-07-28/basic/versioning) · [Transports and HTTP metadata](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http) · [Tools](https://modelcontextprotocol.io/specification/2026-07-28/server/tools) · [Caching](https://modelcontextprotocol.io/specification/2026-07-28/server/utilities/caching) · [Authorization](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization)

## SDK and diagnostic fixture boundaries

SDK 2.2.0 release commit 81aed210cea9b4d080d0300944b6ee128cf64424 contains a plaintext localhost servlet fixture that explicitly registers tools including test_simple_text, test_image_content, test_error_handling and test_tool_with_progress alongside prompts and resources. Its modern servlet CI job uses the dated suite without an expected-failures file. It establishes which services the probes expect. There was no separate diagnostic-server execution in this qualification. All new network results here concern an authenticated production catalog on a disposable installation. No demonstrated SDK defect required a dependency change. [Pinned fixture](https://github.com/modelcontextprotocol/java-sdk/tree/81aed210cea9b4d080d0300944b6ee128cf64424/conformance-tests/server-servlet-modern) · [Pinned workflow](https://github.com/modelcontextprotocol/java-sdk/blob/81aed210cea9b4d080d0300944b6ee128cf64424/.github/workflows/conformance.yml)

## Original failed-check classification

Totals by original first obstacle: A 0, B 0, C 0, D 2, E 8, F 1, G 58, H 13, I 0. A/B denote established production protocol/security defects, C an SDK limitation, D a framework limitation, E a diagnostic fixture dependency, F an unsupported optional feature, G operational configuration, H a failed prerequisite and I unresolved attribution. When every authenticated response in a replay scenario was 429, the table identifies the operational obstacle. In tasks-lifecycle the pinned CLI opens six independent tool calls, all six returned 429, and two dependent status checks report untestable. In tasks-request-headers three opening requests returned 429 (the third used the mismatched method header); the fourth assertion explicitly requires the task ID from Check 2. This source ordering resolves the individual causal assignments without inferring a task implementation defect. Product applicability and independent checks are given by the group matrix above. All rows were original failures by count. The check names identify the expected assertions. A different final branch means the original named check received no comparable verdict.

| Original scenario | Reconstructed check ID | Expected assertion | Suite | Group | Class | Observed obstacle | Final check verdict |
| --- | --- | --- | --- | --- | --- | --- | --- |
| server-stateless | sep-2575-server-rejects-undeclared-capability | ServerRejectsUndeclaredCapability | Scored | Stateless | E | Diagnostic interaction unavailable | FAILURE |
| server-stateless | sep-2575-missing-capability-http-400 | MissingCapabilityHttp400 | Scored | Stateless | E | Diagnostic interaction unavailable | FAILURE |
| server-stateless | sep-2575-http-server-no-independent-requests-on-stream | HttpServerNoIndependentRequestsOnStream | Scored | Stateless | E | Diagnostic interaction unavailable | FAILURE |
| server-stateless | sep-2575-server-no-log-without-loglevel | ServerNoLogWithoutLogLevel | Scored | Stateless | E | Diagnostic interaction unavailable | FAILURE |
| completion-complete | completion-complete | CompletionComplete | Scored | Optional primitive | F | Completion handler absent, HTTP 404 | FAILURE |
| tools-call-simple-text | tools-call-simple-text | ToolsCallSimpleText | Scored | Tools | E | Diagnostic name, HTTP 400 | FAILURE |
| tools-call-image | tools-call-image | ToolsCallImage | Scored | Tools | E | Diagnostic name, HTTP 400 | FAILURE |
| tools-call-audio | tools-call-audio | ToolsCallAudio | Scored | Tools | E | Diagnostic name, HTTP 400 | FAILURE |
| tools-call-embedded-resource | tools-call-embedded-resource | ToolsCallEmbeddedResource | Scored | Tools | E | Diagnostic name, HTTP 400 | FAILURE |
| tools-call-mixed-content | tools-call-mixed-content | ToolsCallMixedContent | Scored | Tools | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tools-call-error | tools-call-error | ToolsCallError | Scored | Tools | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tools-call-with-progress | tools-call-with-progress | ToolsCallWithProgress | Scored | Tools | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| server-sse-multiple-streams | server-accepts-multiple-post-streams | ServerAcceptsMultiplePostStreams | Scored | Stream | G | Authenticated requests in this scenario returned HTTP 429 | SUCCESS |
| resources-list | resources-list | ResourcesList | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| resources-read-text | resources-read-text | ResourcesReadText | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| resources-read-binary | resources-read-binary | ResourcesReadBinary | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| resources-templates-read | resources-templates-read | ResourcesTemplateRead | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| sep-2164-resource-not-found | sep-2164-data-uri | ResourcesNotFoundDataUri | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | WARNING |
| prompts-list | prompts-list | PromptsList | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| prompts-get-simple | prompts-get-simple | PromptsGetSimple | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| prompts-get-with-args | prompts-get-with-args | PromptsGetWithArgs | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| prompts-get-embedded-resource | prompts-get-embedded-resource | PromptsGetEmbeddedResource | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| prompts-get-with-image | prompts-get-with-image | PromptsGetWithImage | Scored | Optional primitive | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| dns-rebinding-protection | localhost-host-rebinding-rejected | DNSRebindingRejected | Scored | Transport | D | Runner TLS authority or Origin differs | FAILURE |
| dns-rebinding-protection | localhost-host-valid-accepted | LocalhostHostAccepted | Scored | Transport | D | Runner TLS authority or Origin differs | FAILURE |
| caching | sep-2549-tools-list-caching-hints | ToolsListCachingHints | Scored | Cache | G | Authenticated requests in this scenario returned HTTP 429 | SUCCESS |
| caching | sep-2549-prompts-list-caching-hints | PromptsListCachingHints | Scored | Cache | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| caching | sep-2549-resources-list-caching-hints | ResourcesListCachingHints | Scored | Cache | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| caching | sep-2549-resources-templates-list-caching-hints | ResourcesTemplatesListCachingHints | Scored | Cache | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| caching | sep-2549-ttl-non-negative | TtlNonNegative | Scored | Cache | H | No successful list result to inspect | SUCCESS |
| caching | sep-2549-cache-scope-valid | CacheScopeValid | Scored | Cache | H | No successful list result to inspect | SUCCESS |
| input-required-result-basic-elicitation | sep-2322-elicitation-incomplete | InputRequiredResultElicitationIncomplete | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-basic-sampling | sep-2322-sampling-incomplete | InputRequiredResultSamplingIncomplete | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-basic-list-roots | sep-2322-list-roots-incomplete | InputRequiredResultListRootsIncomplete | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-request-state | sep-2322-request-state-incomplete | InputRequiredResultRequestStateIncomplete | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-multiple-input-requests | sep-2322-multiple-inputs-incomplete | InputRequiredResultMultipleInputsIncomplete | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-multi-round | sep-2322-multi-round-r1 | InputRequiredResultMultiRoundR1 | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-non-tool-request | sep-2322-non-tool-incomplete | InputRequiredResultNonToolIncomplete | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-result-type | sep-2322-result-type-included | ResultTypeIncluded | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-unsupported-methods | sep-2322-not-on-unsupported-requests | NotOnUnsupportedRequests | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | SUCCESS |
| input-required-result-tampered-state | sep-2322-reject-tampered-state | RejectTamperedState | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| input-required-result-capability-check | sep-2322-respect-client-capabilities | RespectClientCapabilities | Scored | Multi-round | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-lifecycle | tasks-sync-tool-call | TasksSyncToolCall | Unscored | Tasks | G | Opening tools/call for this assertion returned 429 | FAILURE |
| tasks-lifecycle | sep-2663-result-type-task-on-create | TasksServerTaskCreation | Unscored | Tasks | G | Opening tools/call for this assertion returned 429 | FAILURE |
| tasks-lifecycle | sep-2663-tasks-get-status-working | TasksGetDuringWorking | Unscored | Tasks | H | Prerequisite result unavailable | FAILURE |
| tasks-lifecycle | sep-2663-tasks-get-status-completed | TasksGetTerminalInlinedResult | Unscored | Tasks | H | Prerequisite result unavailable | FAILURE |
| tasks-lifecycle | sep-2663-tool-error-uses-completed-status | TasksToolErrorCompletedIsError | Unscored | Tasks | G | Opening tools/call for this assertion returned 429 | FAILURE |
| tasks-lifecycle | sep-2663-tasks-get-status-failed | TasksProtocolErrorFailedShape | Unscored | Tasks | G | Opening tools/call for this assertion returned 429 | FAILURE |
| tasks-lifecycle | sep-2663-cancel-ack-empty-result | TasksCancelEmptyAck | Unscored | Tasks | G | Opening tools/call for this assertion returned 429 | FAILURE |
| tasks-lifecycle | tasks-cancel-terminal-idempotent-ack | TasksCancelTerminalIdempotentAck | Unscored | Tasks | G | Opening tools/call for this assertion returned 429 | FAILURE |
| tasks-capability-negotiation | (unavailable) | Scenario aborted during discovery | Unscored | Tasks | G | Discovery returned HTTP 429 before checks file | Different execution branch |
| tasks-wire-fields | tasks-wire-field-renames | TasksWireFieldRenames | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-wire-fields | tasks-no-early-ttl-expiry | TasksNoEarlyTtlExpiry | Unscored | Tasks | H | Prerequisite result unavailable | FAILURE |
| tasks-wire-fields | tasks-no-related-task-meta-on-inlined-result | TasksNoRelatedTaskMetaOnInlinedResult | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-request-state-removal | tasks-request-state-removal-setup | TasksRequestStateRemovalSetup | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-mrtr-input | sep-2663-tasks-get-status-input-required | TasksMRTRInputRequestsOnTasksGet | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-mrtr-input | tasks-mrtr-tasks-update-resumes | TasksMRTRTasksUpdateResumes | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-mrtr-input | tasks-mrtr-partial-fulfillment | TasksMRTRPartialFulfillment | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-request-headers | tasks-headers-tolerate-mcp-method-on-tools-call | TasksHeadersTolerateMcpMethodOnToolsCall | Unscored | Tasks | G | Opening request for this assertion returned 429 | FAILURE |
| tasks-request-headers | sep-2663-routing-headers-accepted-on-tasks-get | Sep2663RoutingHeadersAcceptedOnTasksGet | Unscored | Tasks | G | Opening request for this assertion returned 429 | FAILURE |
| tasks-request-headers | tasks-headers-reject-mismatched-method | TasksHeadersRejectMismatchedMethod | Unscored | Tasks | G | Opening request for this assertion returned 429 | SUCCESS |
| tasks-request-headers | sep-2663-server-rejects-mismatched-mcp-name-on-tasks-get | Sep2663ServerRejectsMismatchedMcpNameOnTasksGet | Unscored | Tasks | H | Check 2 could not create the task ID needed to test name mismatch | FAILURE |
| tasks-dispatch-and-envelope | sep-2663-tasks-result-removed-method-not-found | TasksRemovedTasksResult | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | SUCCESS |
| tasks-dispatch-and-envelope | tasks-removed-tasks-list | TasksRemovedTasksList | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | SUCCESS |
| tasks-dispatch-and-envelope | tasks-server-directed-creation-no-hint | TasksServerDirectedCreationNoHint | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-dispatch-and-envelope | sep-2663-legacy-task-param-ignored | TasksLegacyTaskParamIgnored | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-dispatch-and-envelope | tasks-immediate-result-shortcut | TasksImmediateResultShortcut | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-dispatch-and-envelope | tasks-result-type-complete-on-non-task-responses | TasksResultTypeCompleteOnNonTaskResponses | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-dispatch-and-envelope | sep-2663-durable-create-strong-consistency | TasksStrongConsistencyImmediateGet | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-dispatch-and-envelope | sep-2663-tasks-get-invalid-task-id-32602 | TasksGetUnknownTaskIdRejected | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-required-task-error | sep-2663-server-returns-missing-capability-when-required | Sep2663ServerReturnsMissingCapabilityWhenRequired | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| tasks-mrtr-composition | sep-2663-mrtr-synchronous-before-task-creation | Sep2663MrtrSynchronousBeforeTaskCreation | Unscored | Tasks | G | Authenticated requests in this scenario returned HTTP 429 | FAILURE |
| json-schema-2020-12 | json-schema-2020-12-error | JsonSchema2020_12Error | Unscored | Schema | G | Authenticated requests in this scenario returned HTTP 429 | Different execution branch |
| http-header-validation | sep-2243-server-standard-setup | HttpHeaderValidationSetup | Unscored | Transport | G | Authenticated requests in this scenario returned HTTP 429 | Different execution branch |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsMismatchedNameHeader | Unscored | Transport | H | Tool lookup unavailable after setup failure | FAILURE |
| http-header-validation | sep-2243-server-accepts-whitespace-header-value | ServerAcceptsWhitespaceHeaderValue | Unscored | Transport | H | Tool lookup unavailable after setup failure | FAILURE |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsMissingNameHeader | Unscored | Transport | H | Tool lookup unavailable after setup failure | FAILURE |
| http-custom-header-server-validation | sep-2243-server-custom-setup | HttpCustomHeaderServerValidationSetup | Unscored | Custom header | G | Authenticated requests in this scenario returned HTTP 429 | Different execution branch |
| http-custom-header-server-validation | sep-2243-server-decode-base64 | NotObserved | Unscored | Custom header | H | No tool established by setup | Different execution branch |
| http-custom-header-server-validation | sep-2243-server-validate-param-match | NotObserved | Unscored | Custom header | H | No tool established by setup | Different execution branch |
| http-custom-header-server-validation | sep-2243-server-reject-invalid-param-chars | NotObserved | Unscored | Custom header | H | No tool established by setup | Different execution branch |
| http-custom-header-server-validation | sep-2243-server-reject-param-mismatch | NotObserved | Unscored | Custom header | H | No tool established by setup | Different execution branch |

## Complete scenario results

Each pair gives successful / failed checks, including runner-level aborts. Warnings and skips are outside these pairs.

| Scenario | Frozen classification | Original | Final |
| --- | --- | --- | --- |
| server-stateless | Scored | 21 / 4 | 21 / 4 |
| completion-complete | Scored | 1 / 1 | 1 / 1 |
| tools-list | Scored | 4 / 0 | 4 / 0 |
| tools-call-simple-text | Scored | 1 / 1 | 1 / 1 |
| tools-call-image | Scored | 1 / 1 | 1 / 1 |
| tools-call-audio | Scored | 1 / 1 | 1 / 1 |
| tools-call-embedded-resource | Scored | 1 / 1 | 1 / 1 |
| tools-call-mixed-content | Scored | 1 / 1 | 1 / 1 |
| tools-call-error | Scored | 1 / 1 | 1 / 1 |
| tools-call-with-progress | Scored | 1 / 1 | 1 / 1 |
| server-sse-multiple-streams | Scored | 0 / 1 | 1 / 0 |
| resources-list | Scored | 1 / 1 | 1 / 1 |
| resources-read-text | Scored | 1 / 1 | 1 / 1 |
| resources-read-binary | Scored | 1 / 1 | 1 / 1 |
| resources-templates-read | Scored | 1 / 1 | 1 / 1 |
| sep-2164-resource-not-found | Scored | 2 / 1 | 2 / 0 |
| prompts-list | Scored | 1 / 1 | 1 / 1 |
| prompts-get-simple | Scored | 1 / 1 | 1 / 1 |
| prompts-get-with-args | Scored | 1 / 1 | 1 / 1 |
| prompts-get-embedded-resource | Scored | 1 / 1 | 1 / 1 |
| prompts-get-with-image | Scored | 1 / 1 | 1 / 1 |
| dns-rebinding-protection | Scored | 0 / 2 | 0 / 2 |
| caching | Scored | 1 / 6 | 4 / 3 |
| input-required-result-basic-elicitation | Scored | 1 / 1 | 1 / 1 |
| input-required-result-basic-sampling | Scored | 1 / 1 | 1 / 1 |
| input-required-result-basic-list-roots | Scored | 1 / 1 | 1 / 1 |
| input-required-result-request-state | Scored | 1 / 1 | 1 / 1 |
| input-required-result-multiple-input-requests | Scored | 1 / 1 | 1 / 1 |
| input-required-result-multi-round | Scored | 1 / 1 | 1 / 1 |
| input-required-result-missing-input-response | Scored | 1 / 0 | 1 / 0 |
| input-required-result-non-tool-request | Scored | 1 / 1 | 1 / 1 |
| input-required-result-result-type | Scored | 1 / 1 | 1 / 1 |
| input-required-result-unsupported-methods | Scored | 1 / 1 | 2 / 0 |
| input-required-result-tampered-state | Scored | 1 / 1 | 1 / 1 |
| input-required-result-capability-check | Scored | 1 / 1 | 1 / 1 |
| input-required-result-ignore-extra-params | Scored | 1 / 0 | 1 / 0 |
| input-required-result-validate-input | Scored | 0 / 0 | 3 / 0 |
| tasks-lifecycle | Unscored | 1 / 8 | 1 / 8 |
| tasks-capability-negotiation | Unscored | 0 / 1 | 1 / 4 |
| tasks-wire-fields | Unscored | 1 / 3 | 1 / 3 |
| tasks-request-state-removal | Unscored | 1 / 1 | 1 / 1 |
| tasks-mrtr-input | Unscored | 1 / 3 | 1 / 3 |
| tasks-request-headers | Unscored | 1 / 4 | 2 / 3 |
| tasks-dispatch-and-envelope | Unscored | 1 / 8 | 3 / 6 |
| tasks-status-notifications | Unscored | 0 / 0 | 0 / 0 |
| tasks-required-task-error | Unscored | 1 / 1 | 1 / 1 |
| tasks-mrtr-composition | Unscored | 1 / 1 | 1 / 1 |
| json-schema-2020-12 | Unscored | 1 / 1 | 1 / 1 |
| http-header-validation | Unscored | 1 / 4 | 1 / 8 |
| http-custom-header-server-validation | Unscored | 1 / 5 | 1 / 5 |

## Remaining official failures

Thirty of 37 scored scenarios and 12 of 13 unscored scenarios had failures. The 36 scored failures comprise four stateless diagnostic interactions, seven named tool calls, ten input-required cases, ten completion/resource/prompt cases, three optional-list caching probes and two DNS tests. The three basic caching assertions for the supported list, TTL and scope passed, as did its wire-schema check. Individual verdicts follow.

Status counts in the traffic column apply to the entire scenario. Raw-socket probes can bypass fetch. The group matrix identifies the corresponding production verification.

| Scenario | Check ID | Assertion | Frozen classification | Group | Authenticated traffic | Diagnostic markers |
| --- | --- | --- | --- | --- | --- | --- |
| server-stateless | sep-2575-server-rejects-undeclared-capability | ServerRejectsUndeclaredCapability | Scored | Stateless | 200 x 3, 400 x 8, 404 x 9 | untestable, unknown tool, missing, -32602 |
| server-stateless | sep-2575-missing-capability-http-400 | MissingCapabilityHttp400 | Scored | Stateless | 200 x 3, 400 x 8, 404 x 9 | untestable |
| server-stateless | sep-2575-http-server-no-independent-requests-on-stream | HttpServerNoIndependentRequestsOnStream | Scored | Stateless | 200 x 3, 400 x 8, 404 x 9 | untestable, unknown tool, -32602 |
| server-stateless | sep-2575-server-no-log-without-loglevel | ServerNoLogWithoutLogLevel | Scored | Stateless | 200 x 3, 400 x 8, 404 x 9 | untestable, unknown tool, -32602 |
| completion-complete | completion-complete | CompletionComplete | Scored | Optional primitive | 404 x 1 | See scenario and group |
| tools-call-simple-text | tools-call-simple-text | ToolsCallSimpleText | Scored | Tools | 400 x 1 | See scenario and group |
| tools-call-image | tools-call-image | ToolsCallImage | Scored | Tools | 400 x 1 | See scenario and group |
| tools-call-audio | tools-call-audio | ToolsCallAudio | Scored | Tools | 400 x 1 | See scenario and group |
| tools-call-embedded-resource | tools-call-embedded-resource | ToolsCallEmbeddedResource | Scored | Tools | 400 x 1 | See scenario and group |
| tools-call-mixed-content | tools-call-mixed-content | ToolsCallMixedContent | Scored | Tools | 400 x 1 | See scenario and group |
| tools-call-error | tools-call-error | ToolsCallError | Scored | Tools | 400 x 1 | See scenario and group |
| tools-call-with-progress | tools-call-with-progress | ToolsCallWithProgress | Scored | Tools | 400 x 1 | See scenario and group |
| resources-list | resources-list | ResourcesList | Scored | Optional primitive | 404 x 1 | See scenario and group |
| resources-read-text | resources-read-text | ResourcesReadText | Scored | Optional primitive | 404 x 1 | See scenario and group |
| resources-read-binary | resources-read-binary | ResourcesReadBinary | Scored | Optional primitive | 404 x 1 | See scenario and group |
| resources-templates-read | resources-templates-read | ResourcesTemplateRead | Scored | Optional primitive | 404 x 1 | See scenario and group |
| prompts-list | prompts-list | PromptsList | Scored | Optional primitive | 404 x 1 | See scenario and group |
| prompts-get-simple | prompts-get-simple | PromptsGetSimple | Scored | Optional primitive | 404 x 1 | See scenario and group |
| prompts-get-with-args | prompts-get-with-args | PromptsGetWithArgs | Scored | Optional primitive | 404 x 1 | See scenario and group |
| prompts-get-embedded-resource | prompts-get-embedded-resource | PromptsGetEmbeddedResource | Scored | Optional primitive | 404 x 1 | See scenario and group |
| prompts-get-with-image | prompts-get-with-image | PromptsGetWithImage | Scored | Optional primitive | 404 x 1 | See scenario and group |
| dns-rebinding-protection | localhost-host-rebinding-rejected | DNSRebindingRejected | Scored | Transport | No authenticated fetch | See scenario and group |
| dns-rebinding-protection | localhost-host-valid-accepted | LocalhostHostAccepted | Scored | Transport | No authenticated fetch | See scenario and group |
| caching | sep-2549-prompts-list-caching-hints | PromptsListCachingHints | Scored | Cache | 200 x 1, 404 x 3 | not found, method not found, -32601 |
| caching | sep-2549-resources-list-caching-hints | ResourcesListCachingHints | Scored | Cache | 200 x 1, 404 x 3 | not found, method not found, -32601 |
| caching | sep-2549-resources-templates-list-caching-hints | ResourcesTemplatesListCachingHints | Scored | Cache | 200 x 1, 404 x 3 | not found, method not found, -32601 |
| input-required-result-basic-elicitation | sep-2322-elicitation-incomplete | InputRequiredResultElicitationIncomplete | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-basic-sampling | sep-2322-sampling-incomplete | InputRequiredResultSamplingIncomplete | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-basic-list-roots | sep-2322-list-roots-incomplete | InputRequiredResultListRootsIncomplete | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-request-state | sep-2322-request-state-incomplete | InputRequiredResultRequestStateIncomplete | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-multiple-input-requests | sep-2322-multiple-inputs-incomplete | InputRequiredResultMultipleInputsIncomplete | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-multi-round | sep-2322-multi-round-r1 | InputRequiredResultMultiRoundR1 | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-non-tool-request | sep-2322-non-tool-incomplete | InputRequiredResultNonToolIncomplete | Scored | Multi-round | 404 x 1 | See scenario and group |
| input-required-result-result-type | sep-2322-result-type-included | ResultTypeIncluded | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-tampered-state | sep-2322-reject-tampered-state | RejectTamperedState | Scored | Multi-round | 400 x 1 | See scenario and group |
| input-required-result-capability-check | sep-2322-respect-client-capabilities | RespectClientCapabilities | Scored | Multi-round | 400 x 1 | See scenario and group |
| tasks-lifecycle | tasks-sync-tool-call | TasksSyncToolCall | Unscored | Tasks | 400 x 6 | See scenario and group |
| tasks-lifecycle | sep-2663-result-type-task-on-create | TasksServerTaskCreation | Unscored | Tasks | 400 x 6 | See scenario and group |
| tasks-lifecycle | sep-2663-tasks-get-status-working | TasksGetDuringWorking | Unscored | Tasks | 400 x 6 | untestable |
| tasks-lifecycle | sep-2663-tasks-get-status-completed | TasksGetTerminalInlinedResult | Unscored | Tasks | 400 x 6 | untestable |
| tasks-lifecycle | sep-2663-tool-error-uses-completed-status | TasksToolErrorCompletedIsError | Unscored | Tasks | 400 x 6 | See scenario and group |
| tasks-lifecycle | sep-2663-tasks-get-status-failed | TasksProtocolErrorFailedShape | Unscored | Tasks | 400 x 6 | See scenario and group |
| tasks-lifecycle | sep-2663-cancel-ack-empty-result | TasksCancelEmptyAck | Unscored | Tasks | 400 x 6 | See scenario and group |
| tasks-lifecycle | tasks-cancel-terminal-idempotent-ack | TasksCancelTerminalIdempotentAck | Unscored | Tasks | 400 x 6 | See scenario and group |
| tasks-capability-negotiation | tasks-extension-advertised | TasksExtensionAdvertised | Unscored | Tasks | 200 x 1, 400 x 2, 404 x 3 | See scenario and group |
| tasks-capability-negotiation | sep-2663-tasks-methods-non-declaring | TasksMethodsGatedWithoutExtension | Unscored | Tasks | 200 x 1, 400 x 2, 404 x 3 | See scenario and group |
| tasks-capability-negotiation | sep-2663-server-rejects-undeclared-client | TasksToolsCallWithoutExtensionSync | Unscored | Tasks | 200 x 1, 400 x 2, 404 x 3 | See scenario and group |
| tasks-capability-negotiation | tasks-per-request-meta-opt-in | TasksPerRequestMetaOptIn | Unscored | Tasks | 200 x 1, 400 x 2, 404 x 3 | See scenario and group |
| tasks-wire-fields | tasks-wire-field-renames | TasksWireFieldRenames | Unscored | Tasks | 400 x 2 | See scenario and group |
| tasks-wire-fields | tasks-no-early-ttl-expiry | TasksNoEarlyTtlExpiry | Unscored | Tasks | 400 x 2 | untestable |
| tasks-wire-fields | tasks-no-related-task-meta-on-inlined-result | TasksNoRelatedTaskMetaOnInlinedResult | Unscored | Tasks | 400 x 2 | See scenario and group |
| tasks-request-state-removal | tasks-request-state-removal-setup | TasksRequestStateRemovalSetup | Unscored | Tasks | 400 x 1 | See scenario and group |
| tasks-mrtr-input | sep-2663-tasks-get-status-input-required | TasksMRTRInputRequestsOnTasksGet | Unscored | Tasks | 400 x 3 | See scenario and group |
| tasks-mrtr-input | tasks-mrtr-tasks-update-resumes | TasksMRTRTasksUpdateResumes | Unscored | Tasks | 400 x 3 | See scenario and group |
| tasks-mrtr-input | tasks-mrtr-partial-fulfillment | TasksMRTRPartialFulfillment | Unscored | Tasks | 400 x 3 | See scenario and group |
| tasks-request-headers | tasks-headers-tolerate-mcp-method-on-tools-call | TasksHeadersTolerateMcpMethodOnToolsCall | Unscored | Tasks | 400 x 3 | See scenario and group |
| tasks-request-headers | sep-2663-routing-headers-accepted-on-tasks-get | Sep2663RoutingHeadersAcceptedOnTasksGet | Unscored | Tasks | 400 x 3 | See scenario and group |
| tasks-request-headers | sep-2663-server-rejects-mismatched-mcp-name-on-tasks-get | Sep2663ServerRejectsMismatchedMcpNameOnTasksGet | Unscored | Tasks | 400 x 3 | See scenario and group |
| tasks-dispatch-and-envelope | tasks-server-directed-creation-no-hint | TasksServerDirectedCreationNoHint | Unscored | Tasks | 400 x 5, 404 x 3 | See scenario and group |
| tasks-dispatch-and-envelope | sep-2663-legacy-task-param-ignored | TasksLegacyTaskParamIgnored | Unscored | Tasks | 400 x 5, 404 x 3 | See scenario and group |
| tasks-dispatch-and-envelope | tasks-immediate-result-shortcut | TasksImmediateResultShortcut | Unscored | Tasks | 400 x 5, 404 x 3 | See scenario and group |
| tasks-dispatch-and-envelope | tasks-result-type-complete-on-non-task-responses | TasksResultTypeCompleteOnNonTaskResponses | Unscored | Tasks | 400 x 5, 404 x 3 | See scenario and group |
| tasks-dispatch-and-envelope | sep-2663-durable-create-strong-consistency | TasksStrongConsistencyImmediateGet | Unscored | Tasks | 400 x 5, 404 x 3 | See scenario and group |
| tasks-dispatch-and-envelope | sep-2663-tasks-get-invalid-task-id-32602 | TasksGetUnknownTaskIdRejected | Unscored | Tasks | 400 x 5, 404 x 3 | See scenario and group |
| tasks-required-task-error | sep-2663-server-returns-missing-capability-when-required | Sep2663ServerReturnsMissingCapabilityWhenRequired | Unscored | Tasks | 400 x 1 | -32602 |
| tasks-mrtr-composition | sep-2663-mrtr-synchronous-before-task-creation | Sep2663MrtrSynchronousBeforeTaskCreation | Unscored | Tasks | 400 x 1 | See scenario and group |
| json-schema-2020-12 | json-schema-2020-12-tool-found | JsonSchema2020_12ToolFound | Unscored | Schema | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsMismatchedMethodHeader | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsMissingMethodHeader | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsMismatchedNameHeader | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-server-accepts-whitespace-header-value | ServerAcceptsWhitespaceHeaderValue | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsMissingNameHeader | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-header-name-case-insensitive | ServerAcceptsLowercaseHeaderName | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-header-name-case-insensitive | ServerAcceptsUppercaseHeaderName | Unscored | Transport | 200 x 1 | See scenario and group |
| http-header-validation | sep-2243-server-reject-invalid-headers | ServerRejectsCaseMismatchValue | Unscored | Transport | 200 x 1 | See scenario and group |
| http-custom-header-server-validation | sep-2243-server-no-xmcp-tool | HttpCustomHeaderServerNoTool | Unscored | Custom header | 200 x 1 | untestable, no tool |
| http-custom-header-server-validation | sep-2243-server-decode-base64 | NotTestable | Unscored | Custom header | 200 x 1 | untestable, no tool |
| http-custom-header-server-validation | sep-2243-server-validate-param-match | NotTestable | Unscored | Custom header | 200 x 1 | untestable, no tool |
| http-custom-header-server-validation | sep-2243-server-reject-invalid-param-chars | NotTestable | Unscored | Custom header | 200 x 1 | untestable, no tool |
| http-custom-header-server-validation | sep-2243-server-reject-param-mismatch | NotTestable | Unscored | Custom header | 200 x 1 | untestable, no tool |

## Wire and security qualification

**Wire-schema verdicts.** All 46 emitted wire-schema-valid assertions passed. The runner also recorded seven skipped checks, four warnings and one informational result alongside its 81 passes and 80 failures. Wire validation applies only to messages an individual scenario captured. A successful schema assertion does not establish that a failed scenario reached its intended operation. The final authenticated fetches returned HTTP 200 on 15 requests, HTTP 400 on 52 and HTTP 404 on 31. None of the 98 requests received HTTP 401 or 429. The DNS and raw-header sockets do not traverse this fetch hook.

**Independent HTTPS verification, PASS.** All 25 assertions in wire-results.json passed. The discover and catalog cache checks each observed ttlMs 0 and cacheScope private. The first Host probe expected 421. Jetty rejected the request earlier with 400. The original observation is retained in wire-initial.json. The corrected probe expects that observed rejection. Both the independently produced HTTP exchanges and the generic runner verdicts remain available as separate evidence.

| Probe | HTTP | JSON-RPC error where applicable |
| --- | --- | --- |
| discover-cache | 200 | — |
| discover | 200 | — |
| catalog-cache | 200 | — |
| catalog | 200 | — |
| lowercase-header | 200 | — |
| uppercase-header | 200 | — |
| method-case | 400 | -32020 |
| missing-name | 400 | -32020 |
| legacy-envelope | 400 | — |
| valid-origin | 200 | — |
| whitespace | 200 | — |
| invalid-base64 | 400 | -32020 |
| unsupported-version | 400 | -32022 |
| unknown-tool | 400 | -32602 |
| initialize | 404 | -32601 |
| ping | 404 | -32601 |
| resources/list | 404 | -32601 |
| prompts/list | 404 | -32601 |
| tasks/list | 404 | -32601 |
| missing-method | 400 | -32020 |
| different-method | 400 | -32020 |
| different-name | 400 | -32020 |
| accept | 406 | — |
| origin | 403 | — |
| host | 400 | — |

**Production catalog and OAuth, PASS.** The security profile starts the production listener both with the default disabled policy and with the explicit endpoint enabled. It tests five operation-grant combinations, authentication failure, step-up, audience isolation, conflicting identity information, rate denial, public protected-resource metadata, enabled consumer and local grant checks. Protected invocations authenticate independently. The native and banking profiles validated exactly semantic_concepts, semantic_search and semantic_describe, filtered outputs, hidden resources, structured/text equality and execution errors. The banking case exercises Swedish Unicode content. Invalid language and IRI inputs are rejected by the existing validation path. The earlier OAuth bootstrap and concept validation corrections remain necessary for these real workflows. None of the 82 original failures can be specifically credited to that correction on the strength of the surviving original evidence. [OAuth closure](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation-closure.md") · [Versioned exploration](../exploration-v1.yaml) · [Discovery contract](../discovery-v1.yaml)

**Zero Trust boundaries.** The outer adapter installs the shared verifier before SDK dispatch. The tool service enforces per-operation and resource grants. Discovery reads the installed catalog and current publication. There is no diagnostic registration, provider invocation, outbound credential propagation or LLM requirement in that path. These structural conclusions use the accepted architecture and byte-identical production sources, supplemented by fresh packaged authorization, identity isolation and catalog tests. The qualification does not provide an exhaustive external network trace. [Hosting](../adr/0022-embedded-mcp-https-listener.md) · [Resource identity](../adr/0023-mcp-resource-server.md) · [Exploration](../adr/0024-semantic-exploration.md)

## Semantic regression, packaging and dependencies

| Check | Evidence state and result |
| --- | --- |
| Clean Standard regression | PASS. Offline Java 27 Maven clean verify on the isolated source copy. Surefire class/name multiplicities matched the accepted 673 exactly. Zero added, missing, failed, errored or skipped. |
| Packaged profiles | PASS. Security, native, banking and cross-domain drivers each exited 0 on the newly built package. Functional tests exercise local grants, empty success, failure codes and both text and structured representations. |
| Historical parity and readiness | PASS. Eight ordered historical requests on REST and MCP ran across two starts. All 32 returned HTTP 200 and matched the harness assertions for expected content and adapter parity. All 32 normalized result digests also matched the accepted historical ledger in order. Both post-shutdown integrity checks passed. history.jsonl. |
| Genuine inference and isolation | PASS. The focused inferred-contention driver recorded ten HTTP 200 results and the expected 429 control. Store integrity passed. inferred.jsonl. The clean reactor includes ReasoningSessionTest, ReasoningIntegrationTest and ReasoningAwareExplorerTest. |
| Installation lifecycle | REUSED for startup ownership, eager ontology-only preparation, deadline-aware serialized access, asserted class-kind identity matching, restart after provider failure and no enterprise-publication rebuild. The two-start workflow freshly exercises readiness and combined shutdown. StoreTest freshly verifies identical prepared context across comparisons and DISCOVERY_TIMEOUT at an expired deadline. The implementation and fixtures match the qualified baseline. The shipped deadline remains 2,000 ms. Diagnostic configurations in general packaging profiles have separate timing limits. |
| Dependency convergence | PASS. The MCP module binds Maven Enforcer dependencyConvergence in the clean reactor. Package inventory has 65 dependency JARs, with all 55 external coordinates and binary fingerprints matching the accepted inventory. The SDK remains 2.2.0. No external runtime prerelease. |
| Vulnerability screen | PASS within scope. Fresh OSV Maven querybatch returned 55 results with zero known matches. Coverage excludes undisclosed vulnerabilities, the JDK, OS, build toolchain and isolated Node runner. |
| Input equivalence | 641 nongenerated files under libraries, ontology, config and tests/packaging matched the accepted Step 23.6.2.2 source copy by relative path and SHA-256. Root POM and both versioned tool contracts also matched. |

[Reasoning decision](../adr/0026-installed-discovery-reasoning-session.md) · [Lifecycle qualification](semantic-reasoning-lifecycle-implementation.md) · [Persistence closure](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation-closure.md")

## Change inventory and independent review

Created this report and updated the conformance operating guidance in docs/semantic-discovery.md. No production, test, schema, build or dependency files changed. No files removed. Historical reports and ADRs remain intact. Evidence generation scripts and sanitized per-scenario projections reside in the local evidence directory.

A separate reviewer recomputed the historical scenario totals, checked the original report and referee fingerprints, inspected the pinned SDK fixture and distinguished mandatory cache behavior from optional resource and prompt implementations. The reviewer identified the missing checks file in the reconstruction, the distinction between an unsupported modern initialize call and a legacy-shaped request, and the difference between wire-schema successes and full protocol coverage. The legacy-envelope HTTPS assertion was added and passed. The separate reviewer checked the distinction between reconstructed and original evidence, scored membership and the earlier sequenced result. Inspection of the exact task scenario control flow subsequently resolved ten provisional classifications. The reviewer independently recounted the final report's 82 original rows and the renewed run against the frozen manifest. The reviewer confirmed 36 scored and 44 unscored failures, all 46 wire-schema successes and all 25 independent HTTPS assertions, and concurred with BLOCKED.

## Repository preservation

The live conventional .git directory and its raw index were inspected directly. No Git command ran, including in the isolated build copy, which excludes Git metadata. The live raw index SHA-256 was 124e21c8d2ce1bbcc8242d53de57b21dabb22b1011812aa789dbe65ef2b5d5f8 at the initial and subsequent checks. The three historical retained indexes identified in the preservation ledger each hashed to 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb on inspection. They have historical comparators, not fresh entry measurements from this run. Per-command Git safeguards were never triggered. The copied nongenerated tree had 815 files before the report. The live comparison found only the new report and the one guide edit. It excludes Git and IDE internals, build outputs, bytecode and local credential files. The protected filesystem baseline covered 349 ontology source files and 53 existing analysis Markdown reports. Every protected entry matched at verification, including the original FAIL report, SHA-256 07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0.

## Reference chain and retained evidence

The design (superseded design removed in AR.0.1), [original qualification](archive/historical-analysis-2026-12-12.zip "member: mcp-discovery-server-final-acceptance.md"), [OAuth remediation](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation.md"), [cross-domain remediation](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md") and [reasoning assessment](semantic-reasoning-lifecycle-assessment.md) describe successive baselines. Their accepted closures and the versioned contracts above establish the scope of this decision.

Within the evidence directory, replay-full contains the original-package reconstruction, sequence-full the comparator with a single expiring token and renew-full the final run. Each final scenario directory retains checks.json and traffic.json. The latter covers only authenticated fetch, and HTTP error statuses can be the expected result of a negative test. wire-results.json records the independent probe expectations. history.jsonl and inferred.jsonl record content fingerprints and workload results. audit.json records reactor identity comparison, classpath hashes checked and OSV coverage. preserved.json records the working-tree comparison. Original evidence and retained fixtures are local prerequisites. Fresh test installations regenerate disposable credentials.

## Required maintainer disposition

The raw official suite still exits 1. Mandatory common behavior has direct packaged evidence for the cases above. Some scored generic workflows cannot run against this catalog, some raw transport probes cannot exercise this protected TLS endpoint as written, and the original wire records cannot be recovered. The complete final assertion ledger preserves both scored and unscored failures. Conditional callback, task, custom-header and streaming behavior cannot be certified by a synchronous three-tool catalog. No additional production defect was established by this investigation. The evidence does not establish an unconditional mandatory-profile pass. The maintainer must decide whether to accept the documented product-specific evidence for the scoped service, require a separately qualified diagnostic arrangement, or retain the existing gate. No exception has been granted. A Step 23.6.4 start requires a separate decision and authorization.
