# AR.3 Integration Boundary qualification

## Maintainer acceptance (2026-12-10)

The maintainer explicitly accepts commit `c830ce4a572370be3b5499da91fe9268303fc440` and its qualification evidence, including the historical physical Git index preservation failure. **Definitive disposition: AR.3 — ACCEPTED WITH MAINTAINER EXCEPTION.** The historical FAIL observations below remain unchanged. AR.3 tests are not repeated for AR.4.

## Definitive qualification closure (2026-12-10)

Independent static review of commit `d49d2ffcc42e37ba9d41d3bca4033878fddcd3ce` accepts AR-F18 and AR-F19 within their qualified scope, including the corrected distinction between a valid individual A2A supplement and aggregate card completeness. The maintainer lifted the earlier one-run restriction solely for a fresh integrated reactor build on that corrected checkout. The earlier failed run and original physical Git index FAIL below remain historical evidence.

| Check | State | Result and evidence |
| --- | --- | --- |
| Fresh integrated reactor | PASS | `mvn -o -B clean verify` on Temurin 27.0.1.0.2: **26 projects, 964 tests in 73 suites, 0 failures, 0 errors, 0 skips**. All reactor projects succeeded. Log: `ar3-20261210-closure-reactor.log` in the system temporary directory. |
| Current execution repository preservation | PASS | HEAD `d49d2ffcc42e37ba9d41d3bca4033878fddcd3ce` on `main`; working tree and staged inventory were empty before the build and after it, with 1067 logical index entries. Raw `.git/index` SHA-256 stayed `D5C1F3D6F9BE64F35CAF5663038945B549EB85FEE91BC103F780EE7ED3DD2D95` before Git inspection, after inspection, after the build and after final inspection. No staging, commit, branch switch or push occurred. |
| Packaged qualification on the corrected checkout | NOT_RUN | The maintainer directed that packaged qualification not be repeated. Historical packaged evidence is preserved below; it does not establish a fresh packaged result for the corrected checkout. |
| Ontology composition and historical semantic parity campaigns | NOT_APPLICABLE | No ontology or semantic implementation changed in this closure. These campaigns were not repeated. |
| Original AR.3 physical Git index preservation | FAIL | The earlier raw-index byte change recorded below is preserved as a historical failure; no maintainer exception has been approved. |

**Definitive AR.3 disposition: recommend technical acceptance, subject to the outstanding historical physical-index maintainer exception.** The corrected checkout has a fresh passing integrated reactor and accepted independent static review. This recommendation does not erase the earlier index FAIL or authorize AR.4, AR.7, or Step 24.

## AR-F18 and AR-F19 boundary corrections (2026-12-10)

The reviewed entry baseline is `64bc6e1d302abfaab618578c7f8d8ea6855bb8b2` on `main`, with an empty staged inventory and raw index SHA-256 `2DC4C6494A02BC27C18F051DE4DEFA8D254118D902A480F5ADFC257213891DB2`. This follow-up changed only Native technical projection, A2A supplement normalization and private reconstruction, their focused tests, and this report. The ontology, acquisition formats, and original immutable storage mechanism are unchanged.

**AR-F18 — PASS (focused).** The authenticated retained-packet projection now carries the stable binding IRI, binding revision IRI, operation IRI and identifier, offering and contract revision IRIs, protocol and version, interaction mode, endpoint, access location, and transport. The technical source ID is derived from the stable binding IRI, while the packet digest remains evidence identity. The operation identity and contract revision use the binding revision IRI, so two revisions with the same operation name and version label remain distinct. The focused Native Registry test checked two such revisions in one packet, the effective REST binding, and legacy MISSING classification. No ontology change was needed.

**AR-F19 — PASS (focused).** A structurally complete individual skill supplement can now be retained while another skill is missing. The first supplement for a two-skill Agent Card remains owner-private and leaves aggregate completeness MISSING; the second retained supplement enables COMPLETE reconstruction for the exact original attempt and card revision, including after store reopen. Unrelated unsupported diagnostics remain in the result. Reconstruction enumerates immutable supplement attempts within the owner-scoped source workspace and applies them in deterministic skill order. The focused tests cover owner denial, wrong card revision, original and supplement digest failures, individual versus aggregate completeness, and retained-byte integrity. No automatic registration, Triage, semantic confirmation, or publication was added.

| Check | State | Evidence and scope |
| --- | --- | --- |
| Final focused Integration and Registry regression | PASS | `mvn -o -B -pl libraries/karabakom-registry -am -Dtest=NormalizedTechnicalContractTest,RegistryTest#retainedSdkNativeDeclarationProducesAuthorizedTechnicalContract,AuthorizedSupplementTest -Dsurefire.failIfNoSpecifiedTests=false test` on Temurin 27; 10 Integration and 2 Registry tests pass. Log: `ar3-20261210-focused-final.log` in the system temporary directory. |
| Integrated reactor after boundary changes | FAIL | The single `mvn -o -B clean verify` reached Integration and failed one existing assertion expecting whole-card rejection for an unrelated unsupported interface. The test was corrected to require the retained diagnostic; the final focused run passes. The integrated run was not repeated under the one-run limit. Log: `ar3-20261210-final-reactor.log` in the system temporary directory. |
| Prior accepted 964-test and packaged qualification | REUSED for unchanged paths only | The 2026-12-09 results below establish the unchanged ontology composition, OpenAPI, MCP, packaged Native, and authority-edition behavior. They do not claim a fresh full-reactor PASS for these corrections. |
| Ontology composition and AR.2 parity campaigns | NOT_APPLICABLE | No ontology resources or AR.2 parity behavior changed; these campaigns were not repeated. |
| Physical Git index preservation from original AR.3 | FAIL | The original raw-index change recorded below remains a failure. No maintainer exception is claimed. |

**Definitive AR.3 disposition: NOT PASS.** AR-F18 and AR-F19 meet their focused acceptance checks. The original physical-index FAIL remains, and the single final integrated reactor build failed before the corrected focused assertion could be covered by a full run. Independent review of this follow-up was unavailable; the diff was author reviewed. This record does not authorize AR.4, AR.7, or Step 24.

## Final implementation qualification (2026-12-09)

The current working-tree implementation completes the ordered Native, A2A and structural checkpoints. The earlier **NOT PASS** tables and pending statements below describe superseded historical attempts, not this implementation. The independently reviewed baseline is commit `228071eb023015d36f2c282b7c85df5834a7d159`; the new changes and results in this section are author implemented and author reviewed. Independent review of the new diff is unavailable and is not claimed.

| Origin | Complete production-path evidence | Representative failure evidence |
| --- | --- | --- |
| Native | Provider SDK RDF declaration → authenticated `RegistrationService.submit` → admission and Registry validation → private retained-packet conversion. Exact digest, binding revision, input/output schemas, required and optional positions, typed array container, and explicit empty input are checked. | Another provider, prevalidation conversion, wrong binding/selector and contradictory empty/schema are denied; legacy evidence remains MISSING. |
| REST/OpenAPI | Existing adapter normalizes a retained operation document with method/path, exact selectors, bounded response and request schema alternatives, and a typed array to COMPLETE. | Open object, unsupported composition and incomplete response remain non-complete. |
| MCP | Existing catalog adapter normalizes a named tool with bounded input/output schemas, including an array of structured objects, to COMPLETE. | Missing or unsupported output remains non-complete; the shared supplement representation can provide owner output evidence. |
| A2A | `SecureAcquisition` retains an Agent Card; Registry checks the authenticated owner, exact card bytes/digest, revision and skill, then stores separate supplement bytes in the original source workspace. Integration normalizes the combined technical result to COMPLETE without changing the card or receipt. | Wrong owner, card revision, source attempt, skill, original digest and supplement digest fail; unrelated adapter diagnostics remain effective. |

The Interface extension is additive: five technical evidence predicates on the existing binding revision, corresponding SHACL consistency checks, vocabulary inventory and SDK authoring methods. It preserves semantic datatype independently of technical schema type, existing registration limits, historical declarations and immutable revision identities. Existing declarations without the new evidence remain admissible and cannot qualify COMPLETE. The Interface SHACL profile digest is pinned as `4f4e4b46b05361e6844056c13fdddefeda19ee5936c02ffef0897e28c4554cf6`.

The additive ontology content changes current composition fingerprints. The duration edition's current transition manifest therefore gained 13 observed new pairs; its prior 26 pairs are unchanged. Packaged inventory expectations increased by the five datatype properties and 15 triples. No domain ontology, English-3 policy, Maven module or dependency direction changed.

Focused Native, A2A, Integration structural and Engine ontology checks **PASS** on Java 27. The definitive `mvn -o -B clean verify` **PASS** across 26 modules, 964 tests in 73 suites, zero failures, errors or skips (`ar3-20261209-reactor-definitive.log` in the system temporary directory). Authorization, immutable retention and restart checks are included in the Registry suite; source/owner/digest transactional rechecks are covered by `AuthorizedSupplementTest`. The accepted AR-F17 parity and earlier 959-test evidence were not repeated as separate campaigns.

Packaged delta evidence: `verify.py --sdk-native-only` **PASS** on the changed Native SDK, registration and installed runtime jars (`ar3-20261209-packaged-native.log`). The broad `verify.py` run passed the Native inventory, all 13 standard current-to-duration compositions, packaged registration, runtime, restart and discovery checks, then **FAIL** at the first authority-edition transfer because the 0.2 profile still pinned the old Interface shape digest (`ar3-20261209-packaged-final.log`). After correcting that profile, the 13 current source/target pairs were recaptured from installed `Setup.apply` and `Setup.verify` and matched all 13 manifest entries. The affected `qualify.py --scenario authority-banking` then **PASS**, including cold restore, edition transfer, changed ownership and authenticated discovery (`ar3-20261209-authority-banking-final.log`). The definitive 0.2 edition JAR was inspected directly: its Interface shape bytes match its declared SHA-256, and it contains 39 unique transition pairs. The full broad driver was not repeated after that localized profile correction; its downstream scenarios have no changed inputs beyond the already qualified Interface profile. Historical upgrade entries remained unchanged.

Repository preservation: HEAD remains `228071eb023015d36f2c282b7c85df5834a7d159` on `main`; the staged inventory is empty, the logical index still has 1065 entries matching HEAD, and `git diff --check` passes. The raw `.git/index` SHA-256 changed from the pre-Git baseline `47BD0A02397C0930638C789110C6B6D0458CEFE55213724BA323935952F8D37D`, through observed intermediate `4CAE936E74E024D8B45DD836A6EDEC4BF36FF3B398AA99062D521C492DCC4EE9` and `C85645279115BACC38F6FB05F558441AD70DF729CF413A365178BDB003945F4D`, to final `E5AB5B12F7672F9D609BBB6AF45D2E9DA75630F9B9332D4E2B23B308E522B6DE`. The last byte change occurred during read-only Git inspection after restoring an unintended tracked Python bytecode change to its entry contents. The bytecode file is clean again. No staging, commit, branch switch or push occurred. No trusted copy of the entry index bytes is available, so physical index preservation cannot be claimed. The exact index-write mechanism remains unverified.

**Final AR.3 disposition: NOT PASS on the strict raw-index preservation constraint.** Checkpoints 1–3 and author-run functional qualification are complete. Accepting the physical-index exception or supplying a trusted entry-index copy for restoration is the concrete maintainer decision needed before final acceptance; independent review of the new diff is also unavailable and is not claimed.

## Native technical evidence extension (2026-12-09, author implementation)

The maintainer authorized a narrow additive Interface metamodel extension for Native technical schema evidence. Binding revisions can now retain bounded JSON Schema direction documents or explicitly declare an empty direction. Correspondence selectors remain pinned to contract slots. Existing Native declarations remain admissible, but absent technical evidence projects as MISSING rather than COMPLETE. The Interface SHACL profile rejects simultaneous schema and empty declarations; its pinned digest in `validation-profiles.json` was updated. This changes installed ontology and validation resource fingerprints, so earlier packaged and reactor results do not qualify the new artifacts.

`SemanticRegistry.nativeTechnical` is a private application operation. It reads a validated retained packet, checks the exact digest and current authenticated provider ownership, then derives a selected binding revision's technical metadata from its RDF. The former caller-assembled `NormalizedTechnicalContract.nativeDeclaration` factory was removed. Focused Java 27 production-path test `RegistryTest#retainedSdkNativeDeclarationProducesAuthorizedTechnicalContract` **PASS**: an SDK-authored declaration was admitted and validated, then projected with required and optional positions, technical datatype independent of its semantic slot datatype, exact digest and revision, and an explicitly empty input direction. It also checked prevalidation denial, another provider's denial, a missing binding revision, legacy MISSING classification, SHACL rejection of contradictory emptiness, and rejection of an invalid correspondence selector. `NormalizedTechnicalContractTest` **PASS** on the changed integration module. These are author-run checks; the earlier independent review does not cover this extension.

AR.3 final qualification remains open until the A2A supplement path, structural normalization and fresh integrated checks complete.

## Authenticated A2A and structural checkpoints (2026-12-09, author implementation)

Registry's `AuthorizedAcquisition` now accepts an internal A2A structured supplement only after checking the configured source, current provider grant, exact acquired card bytes and digest, card version, and advertised skill ID. `ImportStorage.recordSupplement` adds one independent immutable attempt under the existing source owner; its TDB2 write transaction rechecks the original receipt, original bytes and digest, configured source, attempt replay and live owner grant. Reconstruction reads both retained byte arrays and revalidates the card version. The original card and receipt are not modified. Integration's `StructuredSchemaSupplement` uses one JSON Schema direction representation that can also supplement a missing MCP output; it removes only the target skill's `MISSING_STRUCTURED_CONTRACT` finding. The focused `AuthorizedSupplementTest` **PASS** covers complete production A2A evidence and representative owner, card revision, skill and digest failures. No external supplementation route was added.

`NormalizedTechnicalContract` now preserves bounded scalar, nested object and typed array schema context from the retained adapter document, with parent constraints and source selectors. It retains explicit empty directions, requiredness, cardinality, response and request alternatives, and supported references. Open objects, unsupported composition keywords and incomplete structures still lower completeness. Positive production OpenAPI and MCP fixtures include typed arrays; A2A supplementation yields a complete structured contract. `NormalizedTechnicalContractTest` **PASS** on these focused cases and retained negatives. Final integrated and packaged qualification remains pending.

## Targeted-completion follow-up (2026-12-09)

The maintainer accepted the acquisition relocation and dependency direction in
`3e1dc78eb559b1a63f73d15a5668eb5ee5e42bba` and required Native production
conversion, authenticated A2A structured supplementation, structural completeness
correction, parity harness repair and final four-origin qualification in AR.3.
This follow-up preserves that commit and its accepted 958-test and packaged
consumer evidence; the historical entry baseline below remains the earlier AR.3
run, not the baseline of this follow-up. The follow-up began on `main` at
`3e1dc78eb559b1a63f73d15a5668eb5ee5e42bba`, with a clean working tree and
index. Its pre-Git raw index SHA-256 was
`7AC336A18116FA6503EB8E71B2D528362A5C58A278558AAAE8F6E4D2F226AC77`.

The bounded technical projection now refuses a COMPLETE or EMPTY claim for an
unconstrained MCP object schema. It classifies supplied dynamic/composed and
nested-array syntax as UNSUPPORTED, unresolved references as UNKNOWN, and
unrepresented required properties as CONTRADICTORY. OpenAPI response alternatives
without content remain MISSING unless the status explicitly denotes no content
(204, 205, 304). The `NormalizedTechnicalContractTest` focused suite passed on
Java 27 with seven tests, zero failures or errors. This is a partial AR-F16
correction. Exact selector escaping, all parent constraints, alternatives and
complete origin-specific structural coverage still require review and regression
qualification before AR-F16 can be closed.

The retained parity drivers now run historical capture tests in Integration and
current storage-backed captures in Registry. `protocol.py` temporarily copies
its Integration test helpers into Registry and removes them after capture; the
other drivers reuse their existing fixture resources. Separate output locations
under the system temporary directory produced PASS results: protocol 3 cases,
technical replay 6 cases and enterprise 15 cases, each with zero mismatches.
Earlier failed protocol attempts identified missing helper test classes; the
final rerun corrected the temporary helper set. This provides representative
AR-F17 reproducibility evidence without repeating the full historical campaign.
The frozen ten-decision reference and accepted AR.2 result inventories were not
edited.

A fresh Java 27 `mvn -o -B -q clean verify` on the final production projection
inputs **PASS** across 26 reactor projects: 959 tests in 72 suites, zero
failures, errors or skips. The log is `karabakom-ar3-followup-final-reactor.log`
in the system temporary directory. The test count is one greater than the
accepted 958-test baseline because of the new structural regression. The
earlier reactor attempt was interrupted after a review correction; its orphaned
Surefire process briefly locked an ontology jar and caused one clean retry to
fail. Those processes were stopped before the successful fresh run. The module
dependency direction remains Integration → Engine and Security, Registry →
Integration and its approved dependencies, with Engine independent of Registry,
Persistence and application components; no POM was changed in this follow-up.

| Origin | Current complete production evidence | Follow-up disposition |
| --- | --- | --- |
| Native | None; the existing trusted factory still permits positions unrelated to retained declaration bytes | AR-F15 open |
| OpenAPI | Retained adapter and source digest; focused regression rejects open/nested structures | Partial structural qualification only |
| MCP | Retained catalog and source digest; closed empty object and required/optional position fixtures | Partial structural qualification only |
| A2A | Acquired card and skill remain incomplete without a structured supplement | Authenticated revision-bound path open |

The original acquired card and receipt are unchanged. No A2A supplement was
accepted or retained, and no Native declaration was converted through a live
provider authorization boundary. Therefore source/owner/revision/supplement
negative cases, the four-origin matrix and the final security/persistence
qualification remain **NOT_RUN**. The final AR.3 recommendation remains
**NOT PASS**. AR.4, AR.7 and Step 24 remain outside authorization.

The accepted AR.3 958-test reactor and native packaged consumer are retained as
historical evidence for the unchanged acquisition relocation, dependency and
packaged consumer inputs; the modified technical projection is supported by the
fresh 959-test reactor above. No new packaged, authorization or evidence-retention
qualification was run because the required Native and A2A paths are absent.
The complete follow-up diff was author-reviewed; independent critical-change
review was unavailable and is not claimed. Final HEAD and branch remain
`3e1dc78eb559b1a63f73d15a5668eb5ee5e42bba` and `main`. The staged diff is
empty, `git diff --check` passes, and the final raw index SHA-256 remains
`7AC336A18116FA6503EB8E71B2D528362A5C58A278558AAAE8F6E4D2F226AC77`.
No staging, commit, branch switch or push occurred.

## Authorization and entry baseline

The maintainer independently reviewed `c37051525ef6f9e898823fc77e9fb3fd070a97d7` and accepted AR.2 with two historical physical Git index exceptions. The original Batch E and F FAIL observations and the unexplained Batch F hash change remain in the [AR.2 report](ar-2-semantic-engine-decoupling-qualification.md). AR.3 alone is authorized under ADR 0032 and section 16 of the [architecture assessment](ar-1-target-architecture-assessment.md). AR.4, AR.7 and Step 24 are not authorized.

Entry branch and HEAD: `main`, `c37051525ef6f9e898823fc77e9fb3fd070a97d7`. Entry working tree and staged inventory were empty. Entry raw Git index SHA-256: `A44B4118CF1F80E4BAA4CBB193651EA3D61D96A8644C792FD85A41A9F8EDEA58`. The first fingerprint command used `git rev-parse --git-path` to locate the index before hashing it, so it did not strictly meet the requirement to hash before *any* Git operation. The resulting baseline is recorded with that limitation. The baseline logical-index inventory fingerprint is `F443EEBDEAE76B11AEDADCB66F0C0532363E589F7EA39C84F7D5014DD8074858` (UTF-8 `git ls-files --stage` output).

## Batch A checkpoint — acquisition authority relocation

`AuthorizedAcquisition` moved from Integration to `org.karabakom.registry.acquisition`, where it continues to implement Integration's `AcquisitionAuthority`. Its authorization, source assignment, replay, exact-byte receipt and retrieval logic is unchanged. Integration's production Persistence POM edge and import were removed; Registry gained a direct Integration edge. The storage-backed acquisition test moved to Registry. Six TDB2-backed matching suites and their two Engine-package test helpers also moved to Registry to avoid a test-scope reverse edge; pure transport and protocol tests remain in Integration. The two pure synthetic assertions from the mixed acquisition/storage suite moved to `SyntheticAdapterTest` in Integration, keeping its existing test fixture local and avoiding a duplicate fixture. The seven ontology test dependencies used by moved matching tests were added to Registry.

Initial focused Java 27 compile **FAIL**: two moved suites referenced test helpers left in Integration's test tree. After moving those helpers, the focused `mvn -o -B -q -pl libraries/karabakom-registry -am '-Dtest=AcquisitionStorageTest,AcquisitionTest,McpTransportTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` run **PASS**: 59 tests across three suites (38 acquisition transport, 13 MCP transport and eight storage/authorization), zero failures or errors. The mixed test split occurred afterward, so final reactor evidence supersedes the eight-test suite count for its final location. The test output reports the standard Maven Java 27 reflective-access and missing-SLF4J-provider warnings. Raw index SHA-256 remained `A44B4118CF1F80E4BAA4CBB193651EA3D61D96A8644C792FD85A41A9F8EDEA58` after this checkpoint.

## Batch B checkpoint — common technical contract

Integration now owns immutable `NormalizedTechnicalContract` with origin, source identity/configuration, exact acquired-byte SHA-256, revision, retained `TechnicalMetadata`, ordered operation and direction evidence, technical positions, constraints, diagnostics and explicit completeness. It derives positions from the existing normalized adapter JSON rather than maintaining a second mutable contract inventory. `IntegrationAdapter.normalizeContract` uses strict UTF-8 decoding, verifies source/adapter identity and binds the projection to the exact bytes. `ContractRevision` remains the retained source/result evidence carrier. A native declaration must explicitly supply its positions and empty directions through trusted construction; its caller remains responsible for authenticating the declaration. No ontology or semantic catalog term is created.

The focused four-origin test command `mvn -o -B -q -pl libraries/karabakom-integration -am '-Dtest=NormalizedTechnicalContractTest,OpenApiAdapterTest,McpCatalogAdapterTest,A2aCardAdapterTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` **PASS** after test expectation corrections: 57 tests across four suites, zero failures or errors. The first run **FAIL** on two new assertions that assumed a fixed JSON object position order and split a media type at `/`; the production fixture remained valid. Corrected assertions use source-local identity and preserve adapter ordering.

## Batch C checkpoint — four-origin evidence

| Origin | Complete and positions | Empty, missing and unknown | Unsupported or contradictory |
| --- | --- | --- | --- |
| Native | Explicit trusted declaration with required output position in the new test | Explicit empty input; no inferred positions | Unspecified directions remain incomplete by construction |
| OpenAPI | Retained parser output supplies method/path, response media/status, schema properties, source selectors and constraints | No request body or parameters is explicit empty input; absent schema type is unknown | Existing adapter diagnostics lower completeness; unresolved references remain adapter findings |
| MCP | Retained catalog supplies exact tool name and input/output schemas, with required and optional properties | Validated empty output object is empty; absent `outputSchema` is missing; a property without type is unknown | Required property absent from `properties` is contradictory; adapter reports unsupported output syntax |
| A2A | Card and skill identity, supported interfaces and bindings remain retained technical evidence | Skill prose and media advertisements give missing structured input/output and `MISSING_STRUCTURED_CONTRACT` | Existing unsupported card/interface diagnostics remain explicit |

The new projection is private and has no authorization, storage write or publication handle. The retained adapters, outbound client, ImportStorage transactions, English-3 policy and ontology resources are unchanged. Existing owner supplementation is not exposed as a new public API. The new tests use synthetic documents and verify exact digest rejection, missing evidence and strict UTF-8 failure. A later focused test added a resolved OpenAPI reference and confirmed its exact source citation, extracted type and dialect. Its six-test suite passed on the updated inputs; the final reactor reran all four adapter suites.

## Dependency and file disposition

Before AR.3, the Integration POM directly declared Engine, Persistence and Security; Registry directly declared Engine, Persistence, Security and Registration. After AR.3, Integration declares Engine and Security, and Registry adds Integration. Registry also declares its already used Gson and Jena Core coordinates directly; these were previously reached transitively. No new Maven module or new external runtime coordinate was introduced: the reactor-aware `mvn -o -B dependency:tree -Dscope=runtime` passed and resolved the same 59 external runtime coordinates as the AR.2 baseline. The 12-Java-module POM graph is acyclic. A source scan found no Integration import of Persistence or Registry and no Engine import of Integration, Registry or Persistence.

The production file move preserves the one `AuthorizedAcquisition` implementation. Its `Assignment` remains nested in Registry; Integration retains `AcquisitionAuthority`, `SecureAcquisition`, source/revision, technical values, adapters and receipt types. No server constructor or HTTP client was replaced. The moved matching suites retain their package and assertions under Registry's test owner. The frozen comparative fixture moved with identical SHA-256 `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`. `tests/semantic-matching/measure-index.py` now reads the moved `MatchingProfileTest` report. The packaged driver includes Integration and Registry's resolved external jars in Registry consumer classpaths.

## Batch D in progress

The first fresh `mvn -o -B -q clean verify` **FAIL** at the Registry module: `ComparativeDiscriminationTest` read its frozen fixture from a module-relative path after the test was moved. All 78 Registry tests executed; this produced one error and no assertion failures. The fixture then moved byte-for-byte, and a focused rerun including the comparative suite, acquisition storage, pure synthetic adapter and normalized contract **PASS**. The first reactor failure remains recorded.

After the fixture correction, a complete Java 27 `mvn -o -B -q clean verify` **PASS**: 26 reactor projects, 958 tests in 72 suites, zero failures, errors or skips. Final review then corrected OpenAPI schema dialect retention and removed an unused import. A second complete Java 27 `mvn -o -B -q clean verify` on those final Java inputs **PASS** with the same 26 projects and 958/72 zero-failure inventory. The log is retained as `ar3-final-reactor-2.log` under the system temporary directory.

The affected packaged `python -B tests/packaging/verify.py --sdk-native-only` scenario **PASS** on the final jars, including independent provider SDK, Registry, runtime and restart behavior with the new classpath. Its log is `ar3-packaged-native-final.log` under the system temporary directory. The full packaged campaign is **NOT_RUN** for AR.3: the unchanged Engine, ontology, persistence format, transport server and discovery semantics retain accepted AR.2 evidence, while this focused packaged consumer exercises the changed Registry dependency closure. The updated `python -B tests/semantic-matching/measure-index.py` **PASS** on final jars across Native, Banking, Insurance, Manufacturing and Combined installations; its log is `ar3-index-footprint-final.log` under the system temporary directory. Python syntax checks for both affected harness scripts passed.

## Review, evidence reuse and remaining limits

The author reviewed the complete changed-path inventory, new files, direct POM edges and package imports. Six relocated matching suites are line-for-line equal to their original source. All 55 original assertion lines in the mixed acquisition/storage test remain across the split tests; the only additional comparison difference is the new pure-test static import. No independent critical-change reviewer was available in this execution. This is author self-review, not independent review.

Accepted AR.2 English-3 bounded parity and the first-failure/complete-rerun packaged evidence are **REUSED** only for unchanged matcher, ontology, persistence format and admission logic. The changed Registry dependency closure, acquisition test owner and normalized contract have fresh AR.3 checks above. No AR.2 parity campaign was repeated.

The current A2A adapter has no authenticated structured supplement input. Its cards therefore remain explicitly incomplete even if descriptions or advertised media are present. No complete supplemented A2A fixture, authenticated card/skill-revision binding or durable separate supplement evidence was qualified in AR.3. Native complete evidence is covered as an explicitly trusted declaration value, but no production Registration-to-Integration conversion or live authentication path was introduced; AR.7 owns the full registration lifecycle. These are substantive limits on claiming a complete four-origin lifecycle. No packet conversion, governed semantic write or publication path was added.

**Definitive AR.3 recommendation: NOT PASS for the complete four-origin acceptance criteria.** The dependency and acquisition boundary, private normalized projection, focused regression, full reactor and affected packaged consumer pass. A complete authenticated A2A supplement path and production native declaration conversion remain unqualified. The report does not authorize AR.4, AR.7 or Step 24. A maintainer decision is needed on whether those complete-origin paths must be implemented within AR.3 or are reserved for the separately authorized AR.7 lifecycle; until then the four-origin acceptance claim cannot be made.

## Final Git integrity

Final HEAD and branch remain `c37051525ef6f9e898823fc77e9fb3fd070a97d7` and `main`. With `GIT_OPTIONAL_LOCKS=0`, the final logical index inventory fingerprint remained `F443EEBDEAE76B11AEDADCB66F0C0532363E589F7EA39C84F7D5014DD8074858`; the cached diff and staged inventory were empty. `git diff --check` exited zero. The raw index SHA-256 before and after the final Git inspection remained the entry value `A44B4118CF1F80E4BAA4CBB193651EA3D61D96A8644C792FD85A41A9F8EDEA58`. **Logical index integrity: PASS. Physical index byte integrity: PASS** for the measured AR.3 span, subject to the entry fingerprint timing limitation stated above. No staging, commit, branch switch or push occurred. Final working-tree changes are the AR.3 files and documentation listed above; no pre-existing change was present.
