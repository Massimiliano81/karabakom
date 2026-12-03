# Step 23.6.1 — OAuth bootstrap and concept contract remediation

**Disposition: CONDITIONAL, Standard qualification.** Both behavioral blockers passed executable checks. The live checkout's original Step 23.6 FAIL report changed during qualification. The isolated copy retains its entry bytes. The maintainer directed that the concurrent edit be kept and the preservation exception remain unresolved. Overall Step 23 remains FAIL. Step 24 remains on hold.

## Reproduction on the entry package

A disposable HTTPS issuer generated independent TLS and RS256 credentials. The Python client fetched metadata for the exact resource and supplied the server's challenged scope string to the token endpoint. The limited machine received HTTP 401 on initial access, then HTTP 400 `invalid_scope` for `concepts:read describe:read discovery:read`. Requesting `discovery:read` with that same registration succeeded and `server/discover` returned 200. A second reproduction restricted both the issuer registration and the enabled local grant to discovery alone. It obtained the same 401, 400 and 200 sequence.

On the same native package, a Draft 2020-12 validator accepted a whitespace-only label and `bad_tag`. The two ordinary calls returned tool errors. Adding `module: "urn:missing"` to the malformed-language request produced HTTP 200 and a successful structured page with an empty concepts array.

## Resource server and issuer contract

`McpAdmission` formerly placed every operation in both its bearer challenge and its RFC 9728 metadata. The previous qualification client read those fields and then substituted a provisioned discovery scope. The filter now authenticates the canonical machine audience and admits a verified principal only when at least one signed permission intersects its enabled local consumer grant. `SemanticTools.list` filters that private catalog, `find` authorizes the actual requested tool and the application enforces the operation and its resource visibility. The servlet transports a request-confined scope challenge from SDK resolution to the HTTP response. Invalid or mismatched method/name headers on admitted requests retain SDK validation.

The issuer must pre-register the confidential machine, resource indicator, allowed scopes and a minimal default set for that resource. The client follows the challenge to resource metadata, then follows issuer metadata to the token endpoint. With both scope hints absent it omits the scope field. The independent issuer selects the configured default only on omission, returns the issued scope and rejects an explicitly unauthorized combination. No new resource-server issuer capability or runtime dependency is involved. [Bootstrap decision](../adr/0025-mcp-machine-bootstrap.md) · [MCP authorization](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization) · [RFC 6749 §3.3](https://www.rfc-editor.org/rfc/rfc6749#section-3.3) · [RFC 6750 §3](https://www.rfc-editor.org/rfc/rfc6750#section-3) · [RFC 9728 §2](https://www.rfc-editor.org/rfc/rfc9728#section-2)

Illustrative generic response:

```http
HTTP/1.1 401 Unauthorized
WWW-Authenticate: Bearer resource_metadata="https://catalog.example/.well-known/oauth-protected-resource/mcp"
```

```json
{"resource":"https://catalog.example/mcp","authorization_servers":["https://issuer.example"],"bearer_methods_supported":["header"]}
```

Illustrative response to a machine with local description permission and a token lacking its description scope:

```http
HTTP/1.1 403 Forbidden
WWW-Authenticate: Bearer resource_metadata="https://catalog.example/.well-known/oauth-protected-resource/mcp", error="insufficient_scope", scope="describe:read"
```

## HTTPS qualification

| Machine or request | Observed result |
|---|---|
| Discovery-only default | Bootstrap and catalog 200, search only |
| Concepts-only default | Bootstrap and catalog 200, concepts only |
| Describe-only default | Bootstrap and catalog 200, describe only |
| Concepts and describe | Bootstrap and catalog 200, both tools |
| All three effective permissions | Bootstrap and catalog 200, all three tools |
| No matching signed permission | Generic access 403. A known locally granted search operation challenged for discovery scope alone. |
| Missing signed describe scope with another effective permission | Direct call 403, description scope alone and canonical metadata reference. The encoded tool name also produced this challenge. Mismatched headers returned 400. |
| Signed permission, missing local grant | No effective permission gave HTTP 403 without escalation. With another effective operation the hidden tool could not be invoked. |
| Unknown or disabled local consumer | HTTP 403 |
| Wrong-resource token in either direction, invalid token | HTTP 401 |
| Duplicate credential header | HTTP 400 |
| Unauthorized resource detail | The native workflow verified field suppression and the unavailable-resource tool result. |
| Invalid explicit three-scope request from discovery-only registration | Issuer returned HTTP 400 and `invalid_scope` after remediation. |

The supported profile keeps the configured issuer, local JWKS, RS256, short-lived `at+jwt`, singleton canonical MCP audience, issuer-attested client credentials, matching subject and client identifier, explicit local grants and restart activation. The shared store and runtime registry continue to serve the packaged REST and MCP workflows.

## Versioned input contract and validation order

The adapter bundles `ConceptInput` from `docs/exploration-v1.yaml`. Its old string length check admitted whitespace, and its language property accepted any string. `OntologyLookup.Request` checked value, mode and pagination, but `ConceptExplorer.search` validated language only after `OntologyLookup.read` resolved the module. The request constructor now uses the explorer's language and absolute-identifier checks before a store lookup can start. An absent, well-formed module still yields an empty result.

| Input | Enforcement |
|---|---|
| Shape | Object with required mode and value. Unknown properties, nulls and wrong types fail. |
| Value | Nonblank by Java whitespace semantics, including EM SPACE. Nonbreaking spaces retain Java's existing treatment. Schema length is 1–1,024 code points. The application additionally enforces 1,024 UTF-16 units. |
| Language | LABEL-only, case-insensitive ASCII tag syntax with script, region, variants, alphabetic extension singletons, private use and JDK-recognized grandfathered forms. Temurin 27 Locale.Builder is authoritative. Registration of subtags is outside the profile. |
| Entity type | LABEL-only and restricted to the existing enumeration. |
| Pagination | Integer limit 1–32, offset 0–4,096. EXACT requires offset zero. |
| Identifiers | Non-LABEL value and explicit module require an absolute scheme prefix in the schema. Java URI parsing enforces the full identifier grammar before graph resolution. Installed ontology role and membership are runtime checks. |

An independent Draft 2020-12 run on the packaged schema passed 29 valid and 54 invalid vectors. Independent JSON Schema checks exercised malformed tags, empty and Unicode-blank labels, nulls, invalid types, unsupported filters and pagination. The request-constructor regression exercised malformed languages and relative exact values with no module, an installed module and an uninstalled module. Native HTTPS checked malformed language with and without a module and validated successful output against its advertised schema and textual compatibility representation. The targeted banking check retrieved Åland in Swedish and compared both representations.

## Verification and maintenance

| Check | State | Evidence |
|---|---|---|
| Original failure reproduction | PASS | Both wire failures and positive controls on the entry package |
| Focused reactor | PASS | ResourceServerTest, McpFoundationTest and ConceptExplorerIntegrationTest through the MCP module and its reactor prerequisites |
| Independent review | PASS | A second reviewer identified the digit singleton mismatch and encoded-name step-up gap. Both were corrected, covered and reviewed again. |
| Independent packaged HTTPS | PASS | Security and native profiles, plus a targeted banking lexical request |
| Clean offline reactor | PASS | Temurin 27, Maven 3.9.11, `mvn -o -B -ntp clean verify dependency:tree -Dscope=runtime`. 671 passing identities, including every one of the 670 entry identities. Zero failures, errors or skips. |
| Runtime classpath | PASS | 65 dependency JARs, ten internal and 55 external. The external filenames and binary hashes match entry. No POM changed. |
| Historical recovery, ontology transition matrix, cross-domain persistence, official conformance | NOT_RUN | Outside this step. Their existing milestone dispositions stand. |
| Original live report byte preservation | FAIL | See fingerprints below. |

The operating guide and security reference now describe issuer provisioning, step-up and validation. The versioned schema and packaged client replace the old union and manual scope workaround. The tests reuse the existing synthetic issuer, HTTPS transports, private catalogs and JSON Schema validator. Fixture subprocesses receive an allowlist of host paths and disposable configuration. No new Java file or runtime dependency was introduced.

Final packaged checks used `python -B tests/packaging/verify-mcp.py --profile security` and `--profile native` against the clean reactor output. The scoped banking client exercised the Åland query alone. The 670 identities also matched the retained Step 23.6 checkout. The final MCP application JAR has SHA-256 `beee6e7461fb41301e72531b19320240eac750141e47e6bdfe92e7abc5a97f18`. Its bundled concept contract matched the source file byte-for-byte, SHA-256 `2b676bd59c742ac4e6ccd74afa916e98f5465d578f757a8f0d6caba429c50b96`. The package retained MCP SDK 2.2.0, Jena/TDB2 6.3.0, Nimbus 10.9.1, Jetty 12.1.15, Servlet 6.1.0, Reactor 3.9.0 GA and Jackson 3.2.4. The independent client negotiated protocol 2026-07-28.

## Protected artifacts and Git indexes

A filesystem inspection identified a conventional private Git directory, one raw index, and no linked worktrees or alternate index override. Before the first Git process, a filesystem copy and SHA-256 comparison matched all 4,217 entry files. Source and copy contained 29 matching porcelain status entries. Each Git inspection disabled optional locks, index auto-refresh, filesystem monitoring and the untracked cache, enabled long paths and checked both raw indexes before and after the process. Both indexes retained SHA-256 `30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb`.

| SHA-256 scope | Fingerprint |
|---|---|
| All 349 ontology files outside build outputs, including editions | `645d2df73055d1134f16cdb0c5d973209ece18626bab8c2e66873a2df9c689c1` |
| 62 entry analysis files, preserved in the isolated checkout | `4b784e5d85382f296b13ff82ab9fe38d21b96889a2a80b33252dd80a730364d9` |
| 55 packaged external JARs | `daa338f2d32fa6f8f1d3b7c50d1f11bf60342e68583d8ff59359ab89de854bce` |
| Original Step 23.6 FAIL report at entry and in isolated checkout (58,386 bytes) | `379bfcef947b11388a94df844c165e00223b100b95721bc481391d2923e1d95f` |
| Concurrent live version observed during qualification (59,859 bytes) | `07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0` |

Group digests hash UTF-8 records sorted by repository-relative path, one per line, each containing the lowercase SHA-256, two spaces, the forward-slash path and LF. The isolated checkout and entry manifest are under `%TEMP%/kb2361-work`. SHA-256 comparison also detected an independent live IDE workspace change. The task preserved both concurrent edits. The writer of the historical report has not been established. At the maintainer’s direction the concurrent version remains in the live checkout and the exception stays open. The maintainer owns disposition of that change and rotation or revocation of the previously exposed Git PAT.

## Changed files

- `docs/adr/0025-mcp-machine-bootstrap.md`
- `docs/analysis/mcp-oauth-concept-contract-remediation.md`
- `docs/exploration-v1.yaml`
- `docs/provider-security.md`
- `docs/semantic-discovery.md`
- `libraries/karabakom-engine/src/main/java/org/karabakom/engine/explorer/OntologyLookup.java`
- `libraries/karabakom-engine/src/test/java/org/karabakom/engine/explorer/ConceptExplorerIntegrationTest.java`
- `libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpAdmission.java`
- `libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpListener.java`
- `libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/SemanticTools.java`
- `libraries/karabakom-security/src/main/java/org/karabakom/security/ResourceServer.java`
- `tests/packaging/verify-mcp.py`
