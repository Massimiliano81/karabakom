# Step 24.11 — Essential Integration Management API acceptance

**Qualification:** Standard, delta-first. **Recommendation:** PASS for maintainer review.
Step 24.10 is the accepted baseline. Step 24.8.1.1 remains conditionally accepted;
physical storage failure and supported recovery remain NOT_RUN until Step 27.

## Inventory and implementation delta

The existing packaged HTTPS host had authenticated registration intake and receipts,
registry review/approval/publication/withdrawal, runtime operations, REST discovery,
and MCP discovery. The integration module already supplied owner-scoped `ImportWorkspace`,
bounded `SecureAcquisition`, OpenAPI/MCP/A2A adapters, English-3 matching, manual mapping
assertions, internal structured contract supplementation, immutable `ImportPublication`
intents, and linked registration status. There were no packaged integration management
routes or production assembly of installation-approved acquisition grants.

The delta adds one optional integration-route attachment to the existing listener and
composes it only for the packaged HTTPS application. An administrator-owned
`integration-sources.json` is byte-pinned by `registration.integration-profile-sha256`;
each source must also match its existing import source assignment and configuration
digest. It reuses the existing store, verifier, adapters, acquisition limits, credential
resolver, semantic mapping service, publication handoff, governance and discovery.
There is no new Maven module, persistence subsystem, ontology term, authentication
model, supplementation route, original-evidence route, scheduler or Studio code.

## Endpoint and authorization inventory

All new routes are below `/api/v1/integrations` on the existing authenticated HTTPS
listener. The API guide specified the bounded JSON fields and examples; it was removed
with the obsolete routes in AR.0.1. This section records historical acceptance evidence.

| Route | Method | Required application-service authority |
| --- | --- | --- |
| `/sources` | GET | Per-source current provider assignment and `integration:read` |
| `/sources/{source}` | GET | Exact owner and `integration:read` |
| `/sources/{source}/provision` | POST | Exact installation source, owner and `integration:write` |
| `/sources/{source}/acquire` | POST | Exact configured source, owner and `integration:write` |
| `/sources/{source}/drafts/{revision}` | GET | Exact owner and `integration:read` |
| `/sources/{source}/receipts/{attempt}` | GET | Exact owner and `integration:read` |
| `/sources/{source}/mappings/proposals` | POST | Exact source/revision, owner, `integration:read` and concept grant |
| `/sources/{source}/mappings/assertions` | POST | Exact source/revision, owner and `integration:write`; installed-concept validation |
| `/sources/{source}/intents` | POST | Source read/write, provider registration submit, concept grant and existing resource assignments |
| `/sources/{source}/intents/{digest}/submit` | POST | Exact owner, intent and registration submit grants |
| `/sources/{source}/intents/{digest}` | GET | Exact owner, source and registration receipt grant |

The profile response gives source type, adapter, permitted configuration label,
safe acquisition operation, peer count, credential presence, creation time and head.
It omits destinations, peer addresses, trust-store paths and credential references.
Draft responses project bounded normalized operations, technical contracts and
diagnostics. Receipt responses include aggregate and member receipt identities,
digests and sanitized acquisition evidence, without original bytes. Proposal and
assertion responses project selectors, candidates, evidence, ambiguity and safe
mapping findings without actor-bearing persistence records.

For example, `POST /sources/{source}/acquire` with
`{"expected":null,"attempt":"22222222-2222-2222-2222-222222222222"}` returns
`{"attempt":"22222222-2222-2222-2222-222222222222","revision":"<digest>","diagnostics":[]}`
after authorized acquisition. The exact request body, response envelope and
profile example appear in the API guide. Existing `X-Request-Id`, `no-store`,
HTTP statuses and structured error codes apply. Stale-base and revision conflicts
map to 409, malformed revisions to 400, invalid contracts and semantic assertions
to 422, and unavailable operations to the existing 503 convention.

## Protocol applicability and private boundaries

OpenAPI uses the existing bounded metadata GET and normalization. MCP uses the
existing `server/discover` plus bounded paginated `tools/list` acquisition. A2A
uses the existing public Agent Card GET. All three preserve source and revision
pins, original immutable acquisition evidence, and private drafts. English-3
proposals do not grant publication authority. Manual owner assertions remain
revision-bound; the existing registry requires independent validation and approval
before publication. Historical replay cannot restore withdrawn membership.

Incomplete MCP output schemas and A2A binding correspondences remain private.
Their authorized internal supplementation application service is used before
eligible preparation; there is no public supplementation endpoint. Original
acquisition evidence remains available only through the existing owner-authorized
internal application-service boundary. The management API exposes neither raw
bytes nor credential values. Future Studio backends use these routes for source
intake, mapping and submission, the existing internal service for supplementation
and original evidence, registry routes for governance, REST/MCP for discovery, and
runtime routes for native availability. Presentation and internationalization stay
outside the integration core.

## Qualification record

| Check | State | Evidence and scope |
| --- | --- | --- |
| Java 27 focused management test | PASS | `IntegrationManagementTest` checks exact source inspection, safe acquisition metadata, owner isolation, provision, malformed body, invalid revision and profile digest tampering. `%TEMP%/kb2411-focused-correction.log`, SHA-256 `078873b6d292c3f5c4badce12714ef9facf5473d6b67de24df9963bb0d43ce7d`. |
| Final Java 27 complete reactor | PASS | `mvn -o -B -q clean verify`, exit 0 after the reviewed corrections. 26 projects; 68 Surefire suites; 967 cases and distinct identities, no failures, errors, skips or duplicates. `%TEMP%/kb2411-reactor-corrected.log`, SHA-256 `c619fc81a98129fd98a3da342f3447b9746705fab709dbf08d35be7003350519`. |
| Packaged OpenAPI Banking | PASS | Authenticated HTTPS acquisition, draft/receipt inspection, proposals, manual assertion, intent preparation/submission/status, stale-base and unauthorized rejection, registry governance, REST/MCP discovery, withdrawal and historical replay. Corrected error checks cover invalid selectors, malformed collections and operational acquisition failure. `%TEMP%/kb2411-openapi-banking-corrected.log`, SHA-256 `03bd0d9592590d935d65351800be0cbec18cef552f100c16aaf12edc6a10ff77`. |
| Packaged MCP Insurance | PASS | Same shared path, including catalog pagination and synthetic mounted credential. `%TEMP%/kb2411-mcp-insurance-corrected.log`, SHA-256 `bb2cfa89ea6493922088f56dcf2ccf092f3191e2438c02fe870df3e8438ce170`. |
| Packaged A2A Manufacturing | PASS | Same authenticated management and governance path with an internally supplemented binding. REST discovery completed in 66.471 ms and MCP in 34.215 ms, both within the 2,000 ms pass band. `%TEMP%/kb2411-a2a-manufacturing-corrected.log`, SHA-256 `908856782ac013288953649703f1055213b766235c2a3ac5e5659173995619f8`. |
| Packaged MCP Banking incomplete contract | PASS | Missing output schema remained non-publishable; authorized internal supplementation produced an eligible exact-revision contract before the packaged management, governance, discovery and withdrawal path. No public supplementation route was used. `%TEMP%/kb2411-mcp-banking-incomplete-corrected.log`, SHA-256 `563d342c86cb359c8f5afca3beab412193c4975c66730283352a92372698e373`. |
| Original 55 external runtime fingerprints | PASS | All 55 accepted coordinate, JAR and SHA-256 triples match the packaged `target/lib`; none missing or changed. [Accepted inventory](a2a-functional-completion-runtime-dependencies.json). |
| Four newly packaged parser JARs | PASS | Maintainer explicitly authorized 59 external runtime JARs for Step 24.11. Added JAR SHA-256 values are recorded below. |
| Ontology, OWL and SHACL resource qualification | NOT_APPLICABLE | No semantic resource, ontology term, shape or composition changed. Mapping/admission behavior is exercised in the reactor and packaged workflows. |
| Physical storage failure and supported recovery | NOT_RUN | Deferred to Step 27 under the accepted Step 24.8.1.1 limitation. |

The sector/protocol sample covers Banking with OpenAPI, Insurance with MCP and
Manufacturing with A2A. Shared management and governance paths avoid a nine-case
Cartesian repeat. Accepted importer, persistence, shutdown, historical upgrade,
secure acquisition and performance campaigns were not reopened. The existing
2,000 ms discovery deadline, 2,000–4,000 ms warning band and above-4,000 ms
failure band remain unchanged. No acquisition deadline was redefined.

The [final test identity inventory](essential-integration-management-api-test-identities.json)
contains 967 unique `(classname, name)` pairs: exact
set inclusion of all [966 accepted identities](a2a-functional-completion-test-identities.json)
and one added identity,
`org.karabakom.integration.IntegrationManagementTest.pinnedSourceIsPrivateAndRequestCannotChooseDestination`.
No accepted identity was removed, skipped or duplicated. The 26 project POM count
is unchanged.

## Dependency and SBOM documentary closure

The four additions are already resolved dependencies of the existing integration
module; Step 24.11 adds them to the packaged HTTPS runtime. Their exact Maven
coordinates and licenses were read from the locally resolved artifact POMs. SHA-256
values below were recomputed from `libraries/karabakom-mcp-server/target/lib` and
match the values recorded during functional qualification.

| Maven coordinate | Packaged JAR SHA-256 | POM license | OSV exact-version result |
| --- | --- | --- | --- |
| `org.checkerframework:checker-qual:4.4.0` | `5fcfce0ac50f42b17b7d75023d5afd64211f1bc8ee9a1dea3b4d9e637ae97e9e` | MIT | No match |
| `io.openapiprocessor:io-interfaces:2026.3` | `07616c54ef237d715586529da20a968428dd2fe909cce0ec7501183f204630b8` | Apache-2.0 | No match |
| `io.openapiprocessor:json-schema-validator:2026.3` | `e5352e5ff88c1a0c35f33b5266560093f038de4bd75158fa7a64fa482f9d976c` | Apache-2.0 | No match |
| `io.openapiprocessor:openapi-parser:2026.3` | `5dbca176e9c6d3c4609ea2a2c32197c4969803dcd3718d37cf49225375e1fbb9` | Apache-2.0 | No match |

The [accepted 55-coordinate inventory](a2a-functional-completion-runtime-dependencies.json)
was reused: every original packaged JAR retained its accepted SHA-256. The
[updated CycloneDX 1.6 SBOM](essential-integration-management-api-sbom.cdx.json)
covers the application JAR and all 70 packaged library JARs: 11 internal and 59
external. It records exact packaged SHA-256 hashes and the verified licenses of
the four additions. Its SHA-256 is
`6d16706647220ac3c6f33a91734b37c0ddc0e717be5d9975f0d1902b8392c276`.
It passed the [official CycloneDX 1.6 JSON schema](https://cyclonedx.org/schema/bom-1.6.schema.json)
(schema SHA-256 `1ebcb88a2c845ecb6ff7bee7aeabdff9422cb0347f3d6875b241bd444b7e098f`).
Licenses for the original 55 external components were not requalified in this
delta and are not asserted in the SBOM.

An [OSV Maven exact-version batch query](https://google.github.io/osv.dev/post-v1-querybatch/)
at 2026-12-06 20:37:08 UTC returned four empty vulnerability results. The
request and response are retained at `%TEMP%/kb2411-dependency-osv-closure.json`,
SHA-256 `8cb65905f90e0889a8dfc31f9caf19cb54ff1997cc97f806b3251bc3c4145ee1`.
This is a point-in-time known-vulnerability observation, not a claim that no
future advisory or other database can identify a vulnerability.

## Review, inventory and decision

Changed production files: `libraries/karabakom-registration/src/main/java/org/karabakom/registration/{RegistrationHttp,RegistrationService}.java`,
`libraries/karabakom-setup/src/main/java/org/karabakom/setup/{Installation,Intent}.java`,
`libraries/karabakom-integration/src/main/java/org/karabakom/integration/{IntegrationManagement,IntegrationProfile}.java`,
`libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/McpApplication.java`,
and `libraries/karabakom-mcp-server/pom.xml`. Changed qualification files:
`libraries/karabakom-integration/src/test/java/org/karabakom/integration/IntegrationManagementTest.java`,
`tests/packaging/discovery/{ImportPublicationSeed.java,import_publication_parity.py}`,
and the final identity inventory linked above. Changed active documentation:
`docs/{integration-management-api,registration-api}.md`, this report, the updated
SBOM linked above and `ROADMAP.md`.
The only approved runtime footprint expansion is four existing parser libraries
required in the packaged application. No Studio functionality or external
execution is introduced.

One consolidated independent review examined the complete change, minimal route
surface, reuse, grants and provider isolation, private drafts and evidence,
credentials, revision pins, internal supplementation boundary, submission and
governance, errors, packaged execution, dependencies, compatibility and Studio
readiness. It found two material error-contract defects: acquisition failures
were being reported as `PERSISTENCE_FAILURE`, and nested null request entries
could produce that same server error. The HTTP adapter now maps the existing
safe acquisition codes to bounded statuses; request copying reports
`INVALID_SELECTOR` or `MALFORMED_REQUEST`. The reviewer inspected the corrected
diff and found no remaining demonstrated material Step 24.11 defect. A fresh
reactor and the affected packaged checks passed after these corrections.

## Git index observation

Step 24.11 began with a clean working-tree status at commit
`8e86cff41475a63280689b662fc1d64adb84b085`; no raw index fingerprint was
captured at that entry. At the prior handoff, the observed status listed the 16
task paths in the changed-file inventory above as staged, with `ROADMAP.md` and
this acceptance report also showing unstaged edits. No raw index fingerprint
was captured at that staged exit. Those status observations establish the
logical staged-file inventories, not byte-for-byte index continuity.

During this documentary closure, the reflog records commit
`13f85a3f5997864a13170ced7a1f1390dad0838f` (`Step 24.11`) at
2026-12-06 21:33:52 +0100, with parent `8e86cff41475a63280689b662fc1d64adb84b085`.
Its 16 changed paths match the earlier observed staged-file inventory. At the
first raw-index measurement available in this closure, `.git/index` had SHA-256
`487a7424a53a43132ee833003b759fca06167d1273dbca6b221135251219b0a0`.
Read-only inspection with optional Git locks disabled left that hash unchanged;
the staged and unstaged diffs against the new HEAD were empty at that point.
After the documentary edits, the raw index hash was still
`487a7424a53a43132ee833003b759fca06167d1273dbca6b221135251219b0a0`.
The staged inventory remained empty; only this report was modified in the
working tree and the new SBOM was untracked. Neither was staged.
The commit and its metadata do not identify the process or actor that staged
the entries. **The origin of the staged entries is unverified**, and no
comparison of Step 24.11 entry and staged-exit raw index fingerprints is possible.
This closure does not claim index preservation over that unmeasured interval.

**Operational limits:** sources and outbound grants are administrator-owned and
loaded at process startup; acquisition is explicit; there is no synchronization,
reacquisition scheduler, automatic publication, secret management or external
availability observation. Physical storage recovery remains deferred to Step 27.

**Acceptance recommendation:** Step 24.11 PASS for maintainer review. Functional
and regression qualification are accepted; the four authorized dependencies and
updated SBOM have documentary evidence above. The staged-entry origin remains
unverified, without evidence of an unrelated staged path. Physical storage
recovery remains deferred to Step 27. Step 24.12 must not start before maintainer
acceptance of Step 24.11.
