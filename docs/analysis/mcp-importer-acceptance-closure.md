# Step 24.7 acceptance closure ledger

**Overall: FAIL.** This ledger preserves [the prior FAIL report](mcp-importer-acceptance.md) and the historical Step 24.5.3 FAIL. Step 24.8 is not authorized by this result. The accepted 874-test reactor, packaged driver, and five-installation historical upgrade results are historical evidence only; they do not qualify the changes and missing cases below.

## Baseline and execution order

The entry working tree already contained the MCP importer and documentation edits listed in the prior report. The Git index, branch and historical reports were not changed. This closure pass made one normalization correction and one focused test addition. It did not repeat the complete reactor, packaged driver or upgrade harness before the outstanding functionality and cases were closed.

| Outstanding task | State | Changes, executable evidence and remaining limit | Maintainer decision |
| --- | --- | --- | --- |
| 1. Owner-supplied output schema | **FAIL** | No supplementation API or governed publication of a schema-less acquired tool exists. `SemanticMappingService.resolveSelection` requires every output assertion selector to resolve against the original contract, and `OpenApiPublicationPacket.convertMcp` requires `outputSchema`. The independent reviewer confirmed both paths. The original acquisition evidence must remain immutable while an explicitly owner-provenanced supplement is bound to the exact source revision, tool and ontology composition. No successful publication case has run. | No architectural exception requested; implementation remains required. |
| 2. Packaged MCP binding parity | **NOT_RUN** | The prior three-sector `ImportPublicationTest#acquiredMcpToolUsesGovernedPublication` is in-process evidence only. The existing packaged parity harness exercises imported OpenAPI fixtures, not a newly acquired MCP binding. Banking, Insurance and Manufacturing packaged REST/MCP parity, pins, unknown availability, withdrawal and replay remain unproven for MCP imports. | No; qualification work remains. |
| 3. MCP-specific cold restore | **NOT_RUN** | The prior sector tests reopen the original store. No newly acquired MCP revision, assertion and governed publication have been transferred into a fresh store and checked there. | No; qualification work remains. |
| 4. POST adversarial matrix | **NOT_RUN** | The prior `McpTransportTest` covers a positive peer-bound POST and redirect, SSE, oversized response and prohibited-method cases. The full requested DNS, mixed-address, credential isolation, certificate, hostname, malformed envelope, pagination, timeout, interruption and source-head matrix has not run. No external tool execution was observed in the focused transport test, but absence across the complete matrix is unproven. | No; qualification work remains. |
| 5. Exact dependency inventory | **PASS** | Retained accepted inventory: `%TEMP%/kb2364-1796364325960/supply.json`, with 55 exact `groupId:artifactId:version` entries, packaged filenames and SHA-256 digests. A Python 3.14 read-only comparison checked all 55 against `libraries/karabakom-mcp-server/target/lib` and each corresponding `.m2/repository` coordinate path. Result: `coordinates 55 issues []`; all filenames, coordinate versions and binary fingerprints matched. The comparison used retained historical evidence, not reconstruction. Internal project JARs were excluded because they are implementation outputs. | No. |
| 6. Independent critical-change review | **FAIL** | An independent review agent inspected outbound POST, peer binding, credentials, normalization, selectors, publication, persistence and authorization paths. It found two material issues: schema-less tools cannot enter the assertion/publication path, and a non-object `outputSchema` rejected the entire catalog. The latter was corrected in `McpCatalogAdapter.java`; `McpCatalogAdapterTest` now verifies an operation-local `UNSUPPORTED_OUTPUT_SCHEMA` diagnostic. The former remains open, so review cannot pass. The reviewer found no apparent external tool execution path, but requested the remaining POST checks. | No; fix and re-review are required. |

## Focused correction and evidence

`McpCatalogAdapter` now treats a present non-object output schema as an unsupported operation-local field, keeping the otherwise complete catalog private and reviewable. The exact focused command was:

```powershell
$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=McpCatalogAdapterTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

It exited zero after the correction. An earlier unquoted PowerShell invocation exited before test execution because Maven parsed a property as a lifecycle phase. That invocation supplies no qualification evidence.

## Final qualification accounting

The final complete 26-project reactor, affected packaged qualification, MCP-specific cold restore, historical recovery affected by new changes, OpenAPI and native SDK compatibility, the 2,000 ms deadline and the inbound three-tool profile are **NOT_RUN** on a completed closure implementation. The previous reactor contains **874 distinct test identities** with zero failures, errors or skips; the **final identity count is NOT_RUN**. The five-installation upgrade result remains historical evidence and was not repeated. No current result supports overall PASS.

The changed-file inventory for this closure pass is `McpCatalogAdapter.java`, `McpCatalogAdapterTest.java` and this report. The full retained Step 24.7 working-tree inventory remains in the prior report; the independent review identified no safe code removal to perform during this focused correction.

## Output supplementation increment (subsequent evidence)

**Functional increment: PASS. Overall Step 24.7: FAIL pending the remaining Full Qualification gates above.** The earlier FAIL table records its historical decision at that time; this section supersedes only Task 1's functional disposition. The accepted dependency comparison was not repeated, and no reactor-wide, upgrade or packaged qualification was run for this increment.

The authenticated owner can call `SemanticMappingService.manual(actor, manifest, outputSupplement)` for an acquired MCP tool whose original catalog reports `MISSING_OUTPUT_SCHEMA`. The supplement contains an identity UUID, exact source UUID, immutable draft revision and content fingerprint, ontology composition, tool name and explicit JSON schema. The persisted candidate records the authenticated issuer, client and subject. Its SHA-256 fingerprint is derived from those supplement fields. The effective contract is constructed deterministically from the unchanged acquired contract and that validated supplement only while resolving owner selectors and converting the MCP packet. The independently reviewed publication intent's evidence carries the supplement schema, identity, fingerprint and owner provenance in addition to the selected rows. It cannot replace an advertised or unsupported output schema.

The accepted supplement profile is one object schema with exactly one required string property, matching the existing scalar `structuredContent` converter. It uses the same restricted property name and schema member rules as advertised MCP output. Missing fields, non-scalar types, extra structure, mismatched source, revision, content, composition or tool, stale source heads, unauthorized actors and cross-owner selection are rejected. No output guarantee is inferred from the missing catalog field.

`ImportPublicationTest#acquiredMcpToolUsesGovernedPublication` now acquires a schema-less Banking tool, retains the original diagnostic and unchanged contract, submits the supplement, selects the output assertion, prepares an intent with explicit provenance, obtains pending registration, independently reviews and publishes, then discovers the MCP binding. Its Insurance and Manufacturing cases retain advertised output schemas. The Banking case also advances acquisition to a successor source head and rejects the old supplement. Negative cases cover unauthorized and cross-owner use, stale identity and head, incomplete and unsupported shapes, and contradiction with an advertised schema. `ClarificationServiceTest` confirms ordinary selected-entry equality was preserved. `McpCatalogAdapterTest` covers the original normalization and converter profile.

The final focused command on Temurin 27 was `mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=ClarificationServiceTest,ImportPublicationTest,McpCatalogAdapterTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`; it exited zero. The Surefire reports contain 8, 5 and 2 tests respectively, with zero failures, errors or skips. After the stale-head correction, `mvn -o -B -q -pl libraries/karabakom-integration -am test` exited zero; its final log is `%TEMP%/kb247-output-supplement-final-module.log`. The integration module reported 16 suites, 190 tests, zero failures, errors and skips. A final small cleanup to reuse the already parsed original contract for unsupplemented selections was followed by the focused command above. An earlier affected-module attempt found a `SelectedEntry` equality regression, which was corrected and its failure retained in the Maven log and report history. A module-only Maven invocation without `-am` stopped before tests because internal artifacts were not installed; it supplies no test evidence.

Independent review of this increment found the missing submission-time source-head check. That check and an acquisition-advancement test were added before the final focused run. The review found no other concrete supplement-provenance or contradiction issue. The remaining Step 24.7 packaged MCP parity, cold restore, POST adversarial matrix and final Full Qualification are outside this increment and retain the prior FAIL/NOT_RUN dispositions.

Changed files in this increment: `SemanticMappingService.java`, `OpenApiPublicationPacket.java`, `ImportPublication.java`, `ImportPublicationTest.java`, `McpCatalogAdapterTest.java`, `docs/design/ecosystem-standards.md`, `docs/design/ecosystem-import-controls.md` and this closure ledger. The previously corrected `McpCatalogAdapter.java` is unchanged in this increment.

The final persistence correction adds `ImportStorage.appendCurrentCandidate` and its `Tdb2KnowledgeStore` implementation. It reuses the existing source-head check inside the same write transaction as candidate storage, closing the concurrent head-change window for supplemented candidates while leaving ordinary candidate writes unchanged. The Banking workflow also checks the unchanged acquisition receipt after publication. An independent re-review found no material issue with this correction. The final `mvn -o -B -q -pl libraries/karabakom-integration -am test` exited zero on these final sources; its log is `%TEMP%/kb247-output-supplement-atomic-final.log`. The integration module reported 16 suites / 190 tests and persistence 2 suites / 27 tests, all with zero failures, errors or skips. Add `ImportStorage.java` and `Tdb2KnowledgeStore.java` to this increment's changed-file inventory. This final affected-module run supersedes the earlier module result above; the other historical decisions remain unchanged.

## Targeted qualification continuation

**Overall Step 24.7: FAIL.** The accepted supplementation and independent re-review remain unchanged. The dependency inventory comparison remains applicable because no dependency or packaged classpath changed. No complete reactor or general packaged qualification was repeated.

| Remaining gate | State | Current executable evidence and gap |
| --- | --- | --- |
| Packaged MCP discovery parity | **NOT_RUN** | The existing packaged `import_publication_parity.py` and `ImportPublicationSeed.java` still seed OpenAPI imports. They cannot establish MCP binding parity, exact endpoint and semantic pins, mixed 2,000 ms workload, withdrawal or replay for an actually acquired MCP source. |
| MCP-specific cold restore | **FAIL** | `ImportPublicationTest#acquiredMcpToolUsesGovernedPublication` now exports each genuinely acquired and governed sector revision, restores and verifies it in a fresh store, and checks private historical revision and receipt, Banking's missing-output diagnostic, supplement identity/fingerprint/subject/composition in the restored publication intent, owner isolation, publication and withdrawal history, source registration status, withdrawn head and publication replay. All three sector cases passed. The test does not yet verify authorized REST/MCP discovery from the restored installation, full semantic assertions and ontology composition, or every original evidence field. The gate therefore remains incomplete. |
| Complete remaining POST adversarial qualification | **FAIL** | `McpTransportTest` now also checks changed and mixed DNS answers before POST, wrong-host and untrusted TLS before credential resolution, and five malformed JSON-RPC results. Its 11 focused tests passed. Credential isolation across destinations, expired certificates, bounded pagination and aggregate resource limits, timeouts and interruption, rejected acquisition's unchanged private source head, and a complete no-execution observation remain unqualified. The gate therefore remains incomplete. |

The focused baseline command was `mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=McpTransportTest,McpCatalogAdapterTest,ImportPublicationTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` on Temurin 27; it exited zero before these additions. The final focused command was `mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=McpTransportTest,ImportPublicationTest#acquiredMcpToolUsesGovernedPublication' '-Dsurefire.failIfNoSpecifiedTests=false' test`; it exited zero. Surefire reported 11 MCP transport tests and three sector publication tests, with zero failures, errors or skips. Intermediate compile and test failures from the new assertions were corrected before this final run; they are not passing evidence. `git diff --check` reported no whitespace errors.

Changed files in this continuation: `libraries/karabakom-integration/src/test/java/org/karabakom/integration/ImportPublicationTest.java`, `libraries/karabakom-integration/src/test/java/org/karabakom/integration/McpTransportTest.java`, and this ledger. The historical Step 24.5.3 FAIL remains preserved. Final Full Qualification and Step 24.8 were not started.

## Packaged MCP discovery parity closure

**Packaged MCP discovery parity: PASS. Overall Step 24.7: FAIL.** This section supersedes only the packaged parity `NOT_RUN` disposition above. Cold restore, the remaining POST matrix, and final Full Qualification are outside this run and retain their prior dispositions. The accepted supplementation implementation, dependency inventory comparison, and independent supplementation re-review were not changed or repeated.

The existing packaged parity driver now selects the MCP source profile by default while retaining `--source-type openapi` for its historical fixture. Its existing seed creates a private owner source, acquires a real three-request catalog over peer-pinned local HTTPS (`server/discover`, then two `tools/list` pages), and submits reviewed semantic mappings through `ImportPublication`. Banking's tool omits its output schema and receives an exact owner supplement; Insurance and Manufacturing advertise their output schemas. The seed produces two independent pending registrations. The packaged listener then rejects one and independently validates, approves, and publishes the other. The acquisition fixture rejects any `tools/call` request; no external imported tool is invoked.

The exact build command on Temurin 27.0.1.0.2 was:

```powershell
$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
mvn -o -B -q -pl libraries/karabakom-integration,libraries/karabakom-mcp-server -am -DskipTests package
```

It exited zero. The final qualification command, with the same `JAVA_HOME` and `PATH`, was:

```powershell
py -3.14 -X utf8 tests/packaging/discovery/import_publication_parity.py 2>&1 | Out-File -FilePath "$env:TEMP\kb247-mcp-parity-pins-final.log" -Encoding utf8
$result=$LASTEXITCODE
Select-String -Path "$env:TEMP\kb247-mcp-parity-pins-final.log" -Pattern 'IMPORT_MIXED|PASS |Traceback|AssertionError' | ForEach-Object {$_.Line} | Select-Object -Last 20
exit $result
```

It exited zero after the exact RDF pin assertions were added. Intermediate runs caught and corrected a REST-shaped MCP technical assertion, a registry history field name, and a shared MCP parity helper that assumed every HTTP 429 contained a JSON-RPC body. Those failed runs are not acceptance evidence.

Packaged JAR identities (`0.1.0-SNAPSHOT`, SHA-256) for the application path were `karabakom-integration` `90346cfcaa5215e6fbf1f7fb254df4fb129b3c46d98fb54685a085e7fee6d403`, `karabakom-mcp-server` `779e3d9103d1a312a8a8c01084318dc681c33bcde58ebe373e98bb97ebe7dd8d`, `karabakom-discovery` `ccd20b4e619a224b7d2e8bd2bad354e1a2b0d8f441e8403881edfe08395e9340`, and `karabakom-registration` `f6c93c3a17226c38e16d80291ffe05e3d6ac9cf8fe307269ea85d17ca499fa90`. The native ontology JAR was `1320c92b6e6759c78a54057b889db3e632864dcc2f738d3124f564d60db7f2d8`; sector JARs were FIBO `ac9084276cd8326527f7e909bc15e52d572718f6fd65691f0d44c7cbe2bed9a7`, Insurance `900d5ee25b4559214eaef9492782f4b0c08e3c7b1f67bcf9a32498c5827c608b`, and IOF `30834c84c20323cd24336539c2e1c8dcacb9b75bcc1be385b5ecde0b729736bf`.

| Sector | Published discovery | Withdrawal and replay | Output schema |
| --- | --- | --- | --- |
| Banking | One REST and one equivalent MCP result at snapshot `67073c87-30ca-4cad-85f7-cfbae4e55c41` | Zero results after withdrawal at `e3bcd20b-4082-4866-93e8-b2db43fdd797`; replay returned the original publication decision without restoring membership | Owner supplement with source revision, content fingerprint, composition, tool and owner provenance recovered from registry inspection |
| Insurance | One equivalent result at `714e3050-03a4-42bb-a274-057cd40bd046` | Zero at `bfeb5d0e-5f3d-43ec-9a7e-a2edf884d460`; replay left that head unchanged | Advertised |
| Manufacturing | One equivalent result at `314b68b8-1065-404e-83fd-b24c7e9e31c3` | Zero at `4cbfdb12-9c38-44bf-91dc-87d32b413a31`; replay left that head unchanged | Advertised |

For every published row the driver checked the exact offering, contract, binding, MCP operation identity `lookupEntity`, endpoint `https://provider.example/mcp`, MCP protocol and argument/result selectors. It checked the source revision and content fingerprint recovered from registry inspection, the selected ontology editions and source document digests against the sector oracle, and the published RDF's contract and binding revision identities. REST and MCP responses matched except for their independent evaluation timestamps. Each row reported `NO_ACTIVE_INSTANCE` without a native lease. The owner lacked discovery permission, an unauthenticated MCP call returned 401, and a restricted consumer saw no binding. Historical owner receipt and registry decisions survived withdrawal; publication replay did not restore membership.

The existing Banking mixed workload performed twelve validation writes and eight HTTPS REST discovery reads with the configured 2,000 ms deadline. The maximum measured end-to-end read was **55.3116 ms**. The qualification measures that controlled local workload; it is not a general latency guarantee. The final `git diff --check` reported no whitespace errors. Changed files for this gate: `tests/packaging/discovery/ImportPublicationSeed.java`, `tests/packaging/discovery/import_publication_parity.py`, `tests/packaging/discovery/mcp_parity.py`, and this ledger. No production source, Maven module, or historical acceptance report was changed during this gate.

## MCP-specific cold restore closure

**MCP-specific cold restore: PASS. Overall Step 24.7: FAIL.** This section supersedes only the cold restore `FAIL` disposition in the targeted qualification continuation. The packaged MCP parity gate remains accepted. The remaining POST adversarial matrix and final Full Qualification were not run in this task.

The accepted packaged application JARs were reused after a read-only SHA-256 comparison confirmed the same `0.1.0-SNAPSHOT` identities: integration `90346cfcaa5215e6fbf1f7fb254df4fb129b3c46d98fb54685a085e7fee6d403`, MCP server `779e3d9103d1a312a8a8c01084318dc681c33bcde58ebe373e98bb97ebe7dd8d`, discovery `ccd20b4e619a224b7d2e8bd2bad354e1a2b0d8f441e8403881edfe08395e9340`, and registration `f6c93c3a17226c38e16d80291ffe05e3d6ac9cf8fe307269ea85d17ca499fa90`. The source-file qualification seed was recompiled by the Java source launcher on each execution. No production artifact rebuild was needed because no production source or packaged dependency changed.

The final command on Temurin 27.0.1.0.2 was:

```powershell
$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
py -3.14 -X utf8 tests/packaging/discovery/import_publication_parity.py --cold-restore 2>&1 | Out-File -FilePath "$env:TEMP\kb247-mcp-cold-final.log" -Encoding utf8
$result=$LASTEXITCODE
Select-String -Path "$env:TEMP\kb247-mcp-cold-final.log" -Pattern 'MCP_COLD|MCP_PRIVATE|MCP_RESTORED|PASS |Traceback|AssertionError|KeyError' | ForEach-Object {$_.Line} | Select-Object -Last 55
exit $result
```

It exited zero for all three sectors. Inside the harness, each stopped installation was transferred with the existing packaged classpath and `tools/storage/org/karabakom/tools/StoreTransfer.java`: `export <source>/db <archive>`, `restore <fresh>/db <archive> <export-sha256>`, then `verify <fresh>/db <archive> <export-sha256>`. The new destination was a copy of the installation configuration and lock **excluding `db`**, followed by a fresh database restore. The same sequence was repeated from the withdrawn installation into another fresh destination. The source and restored directories below were disposable qualification installations; their identity and archive hashes remain in the retained log.

| Sector | Source and restored installation identities | Published archive SHA-256; restored active snapshot | Withdrawn archive SHA-256; restored withdrawn snapshot |
| --- | --- | --- | --- |
| Banking | `%TEMP%/karabakom-import-parity-u6y4eypb/{installation,published-restored,withdrawn-restored}` | `7620aba7775333dff23f24a400f250756868f8a608ee0bd36161ec297f6e62ef`; `918df387-430c-4892-ba6d-38e4ad03d460` | `9991e218ca485453ebb9eefa9ca46bd599ee3a68e9fcaa3ac620c8576630c734`; `6f326af1-8bf1-4c6c-94b5-fe4fb72263cf` |
| Insurance | `%TEMP%/karabakom-import-parity-kynpt22m/{installation,published-restored,withdrawn-restored}` | `eb1cbf88e193efd2c987af0883e26511680e6eeca89685cbdfde656b4916ff25`; `9e296480-32f1-4e2f-b636-18182ea0868e` | `0b4a16b7164cc421f52e277cd684ccc471d3f4122e48c649335069c0add61219`; `92aa8419-ccb1-45e1-a9b7-6a536f2c305d` |
| Manufacturing | `%TEMP%/karabakom-import-parity-6xuru1d4/{installation,published-restored,withdrawn-restored}` | `f32b7cacb0061c2a3393d7f7611b7a24a9acf7bd3b45ef58701552d3685a2626`; `ec075a33-6853-4407-b95c-050665285150` | `96a39dab81af7ba5b0543af1a990b6c63a6ab332b984d6e536bbb3df9f5f4cb4`; `a713d018-1bff-4141-908b-e10f6d89766b` |

The read-only private probe compared the complete source and restored JSON representations of the acquired draft, normalization receipt, three acquisition receipts, source state and installed ontology composition. It checked the original source revision and content fingerprint, each member fingerprint against its immutable SHA-256 acquisition evidence, 200/JSON media evidence, the exact `server/discover` and bounded `tools/list` operations, and the final cursor request fingerprint. Banking retained `MISSING_OUTPUT_SCHEMA` and an unchanged schema-less original contract; Insurance and Manufacturing retained their advertised output schemas. A second authenticated principal could read neither the private draft nor receipt.

The packaged registry inspection was identical before and after the published transfer: immutable import intent, source revision and content, registration receipt, independent approval and publication decision, three complete selected semantic rows, ontology editions and source document digests, and exact binding-to-contract/offering revision links. Banking's restored supplement retained its identity, exact schema, recomputed fingerprint, source revision, tool selector `lookupEntity`, composition, and authenticated issuer/client/subject. The installed composition matched the sector oracle in the private probe. The restored published installation returned one authorized REST result and the equivalent MCP result with the exact tool, endpoint, contract and binding pins and `NO_ACTIVE_INSTANCE` availability. Owner REST discovery was denied, an unauthenticated MCP call returned 401, and a restricted consumer saw no binding. No imported external tool was invoked.

After governed withdrawal, each separately cold-restored withdrawn installation retained the private evidence and complete publication/withdrawal history. Both REST and MCP discovery returned zero rows at its withdrawn snapshot. Replaying the historical publish decision returned that prior decision and left withdrawn membership and the current snapshot unchanged. This demonstrates active published discovery and withdrawn replay as distinct recovery outcomes.

An intermediate Banking run reached restored active discovery but stopped on a qualification assertion that assumed Gson emitted an explicit null `correspondence` member. The assertion was corrected and the affected Banking check passed before the final three-sector run. The final Python syntax check and `git diff --check` passed. Changed files in this gate: `tests/packaging/discovery/ImportPublicationSeed.java`, `tests/packaging/discovery/import_publication_parity.py`, and this ledger. The qualification covers the controlled packaged installations and the accepted scalar MCP profile; it does not claim general recovery behavior for unsupported MCP profiles. The historical Step 24.5.3 FAIL remains preserved.

## MCP outbound POST adversarial qualification continuation

**Gate: FAIL. Overall Step 24.7: FAIL.** The accepted packaged MCP discovery parity and MCP cold restore evidence above remains applicable. No production implementation changed. Final Full Qualification and Step 24.8 were not run.

The focused command used Temurin 27.0.1.0.2:

```powershell
$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=McpTransportTest,McpCatalogAdapterTest,AcquisitionTest,WorkspaceTest,ImportPublicationTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

The first invocation failed at test compilation because a new fixture used `BufferedReader.skipNBytes`; it executed no tests. The fixture was corrected. Two subsequent invocations exited zero. The final Surefire reports show 74 tests, zero failures, errors or skips across the five suites. `git diff --check` reported no whitespace errors.

| Security claim | Evidence and state |
| --- | --- |
| Pinned peer, changed and mixed DNS, authorized POST, forbidden method, redirect, SSE, oversized response, malformed JSON-RPC | **PASS** in `McpTransportTest`; previously accepted cases reran. No fixture sends `tools/call`. |
| Wrong host, untrusted and expired certificate | **PASS** in `McpTransportTest`; the expired POST case used a local expired leaf and a missing credential reference, proving TLS rejection precedes credential resolution. |
| Credential isolation and transmission | **PASS** in `McpTransportTest`: independent configured paths, sources and mounted synthetic bearer references delivered only their assigned bearer over verified TLS. `AcquisitionTest` also covers credential rotation and owner authorization. |
| Catalog page and resource bounds | **PASS at normalization boundary** in `McpCatalogAdapterTest`: repeated cursor, incomplete ninth page, 65 tools on a page and aggregate catalog over 131072 characters rejected. `McpTransportTest` covers an oversized individual response. |
| Timeout, interruption and source head | **PASS for controlled acquisition failures** in `ImportPublicationTest`: after a successful private MCP revision, denied DNS, bounded DNS timeout and interrupted acquisition left its head unchanged and produced no final attempt receipt. Existing `WorkspaceTest` covers atomic rejection and private receipt isolation. |
| Metadata-only behavior | **PASS for executed fixtures**: POST requests were limited to `server/discover` and `tools/list`; prohibited method calls were rejected, and no imported MCP tool was executed. |

A full network-driven eight-page pagination and aggregate multi-response limit test against an already populated MCP source remains missing. That test must assert that a late limit rejection cannot publish a partial catalog or alter its head. The normalization and workspace checks above cover the constituent boundaries but do not prove their composition on that exact failure path. The gate therefore remains **FAIL**. No production security behavior changed, so conditional independent review of a production correction is inapplicable. This continuation changed `McpTransportTest.java`, `McpCatalogAdapterTest.java`, `ImportPublicationTest.java` and this ledger. No reactor, packaged parity, cold restore, historical upgrade or inventory comparison was repeated.

## Final POST aggregate limit case

**POST adversarial gate: PASS. Overall Step 24.7: FAIL pending final Full Qualification.** This section supersedes only the outstanding network aggregate case and the POST gate decision above. The earlier failed test attempt remains recorded below. No production source, resource ceiling, security control or accepted packaged artifact changed.

The exact final command on Temurin 27.0.1.0.2 was:

```powershell
$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=ImportPublicationTest#acquiredMcpToolUsesGovernedPublication' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

It exited zero; Surefire reported three sector invocations, zero failures, errors or skips. The Insurance invocation acquired a valid MCP catalog first, recorded its private head, content fingerprint, contract JSON and active registry snapshot, then made four new local peer-bound HTTPS POST exchanges: `server/discover` and three `tools/list` pages. Each response was below the unchanged 65536-byte document limit and contained valid JSON-RPC metadata. Each page had 13 distinct tools with descriptions below the JSON string limit. Their combined received bytes exceeded the unchanged 131072-byte aggregate ceiling. The third page produced `CATALOG_LIMIT` in `McpCatalogAcquisition` before `submitAcquired` could publish a candidate. The server fixture asserted the mounted synthetic bearer, POST path, metadata method and page cursors; it rejected any `tools/call` request. The server completed all four exchanges and no external tool was executed.

After rejection, the source head and accepted draft revision matched their recorded values. The content fingerprint and catalog contract JSON matched the accepted draft, the rejected candidate had no final attempt receipt, and the registry snapshot had not moved. Thus no partial catalog entered the private head or publication state. An initial run failed because a 50000-character tool description exceeded the existing 4096-character JSON string limit before aggregate accounting. The fixture was corrected to distribute bytes across valid descriptions; the final focused run passed. No implementation defect was found, and previously accepted POST, parity and cold restore evidence remains applicable.

Changed files for this final case: `libraries/karabakom-integration/src/test/java/org/karabakom/integration/ImportPublicationTest.java` and this ledger. The focused `git diff --check` found no whitespace errors. The test reuses the established TLS fixture, source and acquisition infrastructure. No unrelated qualification was repeated, and no independent production security review was triggered because production behavior did not change. The supported MCP profile and its existing limits remain the qualification boundary.
