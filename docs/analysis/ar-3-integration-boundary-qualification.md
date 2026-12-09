# AR.3 Integration Boundary qualification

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
