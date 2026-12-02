# Step 22.3 ? Authenticated semantic review

## 1. Initial repository and regression state

The working branch was `main` at `c53c946c4355f53fd47ad26516dc47253fc3f3e9`, level with the local `origin/main` reference. The index was empty of staged changes. The working tree contained earlier changes to the registry, registration, persistence, SDK, security, setup, reactor, packaging, IDE configuration and documentation. Discovery and runtime code, fixtures and previous verification reports also existed as untracked files. Verification used this working tree, including its untracked implementation. The initial offline clean reactor reproduced all 640 distinct class-and-method identities from the pre-clean Surefire XML with zero failures, errors or skips.

## 2?5. Architecture, reviewer identity, jurisdiction and configuration

`RegistrationHttp` authenticates a JWT through the existing `ResourceServer` before dispatch to `SemanticRegistry`. The process holds the existing enterprise store and registration inbox. `MappingReviews` implements the review operation and `RegistryJournal` performs its durable transitions. No new module, database process or external runtime dependency was introduced.

The existing strict installation YAML reader accepts an optional `security.authorization.reviewers` map keyed by authenticated client at the installation issuer. Each entry supplies an enabled flag, explicit permissions and a map of exact revision grants. The grant binds stable mapping, revision, owner, source, target, both roles, context and policy. Literal `absent` denotes a missing endpoint role. The parser rejects duplicate YAML keys, unknown fields, unsupported operations, wildcards and competing policy identifiers for one revision. A separate JVM parser probe accepted the documented example and rejected a missing endpoint role, a wildcard revision, conflicting policies for the same revision and a duplicate reviewer key. Its source and five YAML inputs are retained in the qualification directory under `policy-probes`. The no-review configuration and existing provider policy constructors retain their previous behavior.

Both a live signed scope and the corresponding local permission are required. The server compares the original authenticated proposal's issuer, client and subject to the reviewer. An identity assigned to the owning provider cannot issue a decision even with a matching review grant. All five proposal subjects must have the expected administrator-assigned owner. The publisher separately needs `registry:publish` over the five resources, policy and any named endpoint roles. Local identities may represent machines. Different JWT identities do not establish that their employers are independent. [Configuration example](../provider-security.md#semantic-reviewers)

## 6?8. Immutable model, content binding and issuance

The supported proposal contains a SemanticMapping, MappingRevision, two designation endpoints and a MappingContext with a business purpose. Review is directional from the explicit source to the explicit target. The resolver checks the original registration digest, composition and originating publication and verifies identity, relation, endpoints, roles and context. It compares complete RDF statements for each subject with its immutable enterprise graph at the selected head and requires active membership. A no-op republication cannot replace the original proposer. The digest is SHA-256 over retained N-Quads bytes. Accepted packets have no blank nodes. The original bytes, active membership and head checks bind inspection and issuance to the same semantic state.

Inspection returns the authorized definition and history. Issuance records a new UUID, proposal receipt, exact revision, digest, directed relation and scope, composition, semantic base, policy digest, issuer/client/subject, server timestamp, decision, reason, supporting evidence, validity interval and optional target approval. A private inbox record is durable before publication. Review evidence never comes from provider registration RDF. The provider grammar continues to reject review assertions.

## 9?10. Separate publication and transactional integrity

The publisher supplies the decision UUID, review base, composition, content digest, revision, receipt, context and policy. The registry checks the active reviewer grant, independence, policy, content, validity and publisher authorization. The writer compares the expected head, stages an immutable governance graph, performs semantic validation, advances the snapshot and records the publisher, outcome and retry result before its final authorization callback. The transaction aborts upon exception. Public predicates include Mapping reviewedRevision, outcome, reviewedAt, reviewer, evidence, justification, policy, validFrom, validUntil and, for revocation, withdrawsApproval. The private provenance records the full issuer-qualified identity. Raw bearer credentials are excluded.

The test-only HTTPS qualification listener decorates the store's final callback. It raises one exception after staging. Inspection must return the identical head, history and effective result, and the same publication key must subsequently succeed. There is no production fault-injection endpoint.

## 11?13. Effective lookup, lifecycle and retries

`EffectiveMappingReviews.lookup` evaluates an exact revision and mapping context under a live inspection grant. It derives the receipt from trusted journal records and returns the verified head, outcome and visible provenance. A read without issued evidence establishes no approval. Historical decisions remain immutable. Current eligibility depends on the active reviewer permission and exact grant, ownership, the installation's publication policy identity and the half-open interval. A pending decision has no semantic effect. A published applicable revocation removes its particular approval from consideration. A surviving applicable approval and rejection yield CONFLICTING. Concealed or no-longer-authorized published evidence can yield INSUFFICIENT_EVIDENCE. Discovery continues to decline mapping-based substitution.

The retry key includes the verified issuer, client, subject and operation. A SHA-256 fingerprint binds all request fields in deterministic key order. Retry responses and state changes share a writer transaction. The server rechecks current authorization even for replay. A stale unpublished decision needs fresh issuance. The qualification issues duplicate requests concurrently, races issuance of an approval with targeted revocation, and checks that the competing publication using the earlier head conflicts.

## 14?15. HTTPS and confidentiality

The shared HTTPS service exposes POST operations under `/api/v1/registry/mapping-reviews/` for `inspect`, `issue` and `publish`. Revocation uses an explicit REVOKED decision plus a target UUID. The request body is a closed JSON object of strings with strict decoding, duplicate-key rejection and an 8192-byte bound. The existing JWT verifier, request-rate budget, concurrent admission and redacted transport errors apply. Inspection checks exact read scope before returning proposal bytes, identities, policy, evidence or history. Publication returns only the review and publication UUIDs. The ordinary SDK has no review administration methods. [OpenAPI](../registry-v1.yaml)

## 16?22. Executed qualifications

The standalone banking HTTPS rehearsal recorded these publication outcomes. The issuer was `https://issuer.example`, the provider was `first`, the independent semantic reviewer was `independent`, and the separately authorized registry publisher used the existing fixture client `reviewer`. The client name alone confers no permission.

| Published decision | Review UUID | Resulting snapshot | Effective outcome |
|---|---|---|---|
| Approval | `2db50a26-a68b-4964-a503-264376de4865` | `a7e679a8-377b-43cc-9337-65e520c5477f` | APPROVED |
| Rejection | `ff64f8f6-cffd-466a-a72f-209cb28394fb` | `5e52be92-9535-47d6-80ba-082c6f4c6d17` | CONFLICTING |
| Revocation targeting the approval above | `23ed1b04-fd4a-427a-954a-ea3558d39843` | `1db19856-8a56-44a8-808a-ca7515262a9d` | REJECTED |

The independently restored archive had SHA-256 `8719062f7167aea6027ed1965c00e17b8431aabfd67db67a86435930227f6452`. Inspection matched the original proposal lines, digest, scope and complete journal history. A read-only process used the revision/context lookup and queried the public approval, rejection and targeted revocation at their individual publication snapshots. The restored HTTPS process injected the staged failure and retried. Fresh services separately exercised changed authoritative ownership, disabled reviewer, removed approval permission and concealed history under a changed policy.

The governed fourth-provider run retained the same request digest `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839`. The consumer observed three eligible live bindings at `51af9820-36ee-4cd3-b3d3-6cf0bc358960` and four at `09936c38-60c3-4bf8-8e1c-67b6f026e080`. It invoked the discovered provider directly over independently authenticated HTTPS. The restricted consumer could not see the fourth provider. The descriptive proposal remained ineligible for substitution.

The unchanged banking gold set had five active published providers and one compatible current-principal result. The native-only run used composition `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` and local offeredMeasure, requestedMeasure and inspection designations. Its effective outcome progressed from APPROVED at `a51536c8-d48c-4f9e-9159-4c9706e1a4a8`, through REVOKED at `7d3a07ee-9d79-404d-b674-d15a9051f422`, to REJECTED at `da26faa4-52f0-4527-b7f8-0630f31709f7`. The standalone qualification process exited zero.

All 336 tracked ontology paths were compared byte for byte with the retained Step 22.2 final reactor tree. The 13 expected composition digests came from the historical Step 22.2 report. The dependency-tree comparison retained the same 35 distinct external compile/runtime coordinates, including Jena 6.3.0, Thrift 0.25.0 and Nimbus JOSE + JWT 10.9.1. The ordinary SDK runtime closure remains separate from the Jena, TDB2 and JWT server libraries.

## 23. Code Hygiene & Documentation Maintenance

The implementation shares the strict configuration parser, authorization verifier, retained packet parser, immutable definition comparison, existing writer, semantic validation and cold transfer procedure. Earlier provider policy constructor signatures remain available to existing callers. The optional management adapter preserves compatibility with registration-only services. The registry's graph-name and digest routines serve both publication and review. Mapping inspection reuses the loaded submission vocabulary. Publication validates the review against the prior active graphs and reference pins, so the new review contributes once to the validation budget. Review-specific test fault injection remains in the packaged qualification fixture. The public Mapping and Governance terms and all existing metadata and archive formats are retained.

Removed superseded active documentation that described independent review issuance as outstanding. Updated registry, security, Discovery, recovery, OpenAPI and roadmap documentation. Retained the three earlier Step 22 failure reports as historical evidence. No previous production classes, public APIs, resources, dependencies or fixtures were deleted. No unrelated cleanup was attempted in the pre-existing working tree. Both Git whitespace checks cover tracked content. New source and report files were checked separately.

An intermediate restart harness left its test listener running after its parent pipe closed. Windows refused cleanup of the open store. The owned test process was stopped, and the fixture now follows the existing EOF-triggered JVM shutdown convention. A separate intermediate rehearsal paired an updated source-launcher fixture with an older JAR and failed source compilation. Final verification used a frozen source copy and its matching clean reactor artifacts. Intermediate failures are excluded from the passing evidence. Local qualification logs and disposable build copies remain under the temporary run directory.

## 24. Build and packaged results

The build ran on Windows 11 with Eclipse Adoptium Temurin 27.0.1.0.2 and Maven 3.9.11. The final clean reactor completed in 6 min 34 s. Surefire XML contained 641 distinct test identities, all passing with zero failures, errors or skips. Comparison of (classname, name) pairs retained all 640 baseline identities. The added reactor test checks both ends of a half-open review interval. The independent HTTPS and recovery scenarios run outside Surefire.

```powershell
mvn -o -B clean verify
python -u tests/packaging/discovery/qualify.py
python -u tests/packaging/verify.py
python -u tests/packaging/verify-upgrade.py qualify . $originals $archives
mvn -o -B dependency:tree "-Dscope=runtime"
git diff --check
git diff --cached --check
```

Here `$originals` and `$archives` were the retained `originals` and `archives` directories under `%TEMP%/karabakom-183-2qjj8n27`. Qualification opened disposable copies. The source copy for the final clean build was `%TEMP%/karabakom-223-58516/delivery`. The workspace supplied matching packaged sources, configuration and fixtures. An entry-by-entry ZIP comparison matched every name and payload in all 19 workspace JARs against the final clean build. Per-run evidence resides under `%TEMP%/karabakom-223-58516` in `baseline.log`, `delivery-reactor.log`, `delivery-review.log`, `delivery-package.log`, `delivery-recovery.log` and `dependencies.log`.

All five historical comparisons returned zero. For each installation the qualification then restored the verified archive into a fresh store and exercised application reads, receipt replay, a new write and another reopen. The historical qualification process exited zero.

| Historical installation | Verified archive SHA-256 |
|---|---|
| karabakom.example | `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` |
| banking | `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b` |
| manufacturing | `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7` |
| insurance | `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40` |
| cross-domain | `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317` |

All 13 composition checks matched the previous report by installation name, document count, graph count, quad count and full SHA-256. These covered native, banking, insurance, manufacturing, cross-domain, BFO, BIAN, financial, IOF, IRO, OMG classifiers, SAREF and SSN. [Step 22.2 composition inventory](semantic-discovery-governance-completion-verification.md#packaged-ontology-identities)

The complete packaged harness exited zero. It exercised installation and composition checks, isolated SDK consumption, registration, runtime, registry publication and restore, Discovery, fourth-provider invocation, the five-provider banking gold set and the appended review workflows. Its independent banking review went from APPROVED at `a31a3b03-41d3-4c70-b12f-72a437cf0934` through CONFLICTING to REJECTED after targeted revocation. This second review archive verified with SHA-256 `b1e5efbf79c23faca70439c8441b6fdaf034022b408c9d1b547d243baf2deea2`. The packaged native-only scenario separately returned APPROVED, REVOKED and REJECTED. Both the standalone review qualification and all five historical qualifications exited zero.

## 25. Remaining limitations

This profile covers the published, closed designation-to-designation proposal with an exact context, one evidence URN per issuance and a maximum of 128 decisions per revision. It accepts decisions valid at issuance and publication. A removed grant takes effect on policy activation at restart. JWT verification does not provide immediate upstream revocation. Applying the reviewed-publication admission profile would require a separately designed staging operation tied to inbox bytes and plan. These checks concern synthetic installations and controlled transactional failure. They do not establish organizational independence or power-loss durability. The first Semantic Discovery milestone remains open.

## 26. Individual acceptance matrix

| # | Acceptance check | Executable observation |
|---|---|---|
| 1 | Prohibited provider review | The independent client submitted the review packet and asserted HTTP 422 and PROHIBITED_ASSERTION. |
| 2 | Durable legitimate proposal | The same client submitted the descriptive packet, required HTTP 202 and used the returned registration UUID through publication and restore. |
| 3 | Independent proposal publication | Three HTTPS calls checked VALIDATED, APPROVED and PUBLISHED for one bound plan. |
| 4 | Initially unreviewed | Exact inspection required UNREVIEWED and empty history before issuance. |
| 5 | Self-review prevented | The proposing client held the signed and local review grant and still received HTTP 403. A distinct reviewer reassigned to the owning provider after restart also received HTTP 403. |
| 6 | Unauthorized reviewer | Ordinary consumer, token without approve scope and client without local approve permission each received HTTP 403. |
| 7 | Exact jurisdiction | A client with a grant for the wrong source received HTTP 403. Mismatched context, policy and digest produced HTTP 409. |
| 8 | Authenticated issuance | The HTTPS response included the server-assigned UUID and verified issuer and client. A caller-supplied reviewer field produced HTTP 400. |
| 9 | Pending decisions | Inspection after issuance checked the same effective outcome as before issuance. |
| 10 | Separate publication authorization | The independent semantic reviewer received HTTP 403 on publish. |
| 11 | Authorized publication | The scoped governance publisher received the committed semantic snapshot. |
| 12 | Trusted approval | Inspection at that snapshot returned APPROVED. The restored read-only contract recovered provenance and historical public review triples. |
| 13 | Revision independence | The harness actually submitted and published map2 with a supersedesVersion pin. Its independent inspection at the original approval snapshot returned UNREVIEWED and empty history. |
| 14 | Rejection and conflicts | A published rejection concurrent in validity with the approval yielded CONFLICTING in banking. |
| 15 | Targeted revocation | The revocation named the exact approval UUID. After publication the surviving rejection was effective. The native case independently checked REVOKED with no opposing rejection. |
| 16 | Historical evidence | Inspection retained approval, rejection, targeted revocation and the competing pending approval. Archived publication snapshots still contained the applicable review assertions. |
| 17 | Idempotency and concurrency | Two concurrent issue requests returned identical records. Two concurrent publish requests returned the same snapshot. A reused key with changed reason conflicted. The approval issued concurrently with revocation could not publish at the stale base. |
| 18 | Rollback | The test-only final callback raised after staging. HTTP returned 503. Complete inspection matched its pre-publication value and an authorized retry succeeded. |
| 19 | Confidential inspection | Ungranted real and invented targets gave identical denial bodies. Restart with a concealed policy scope yielded empty visible history and INSUFFICIENT_EVIDENCE. |
| 20 | Restart | A fresh service process reopened the closed installation and returned the identical authorized inspection. |
| 21 | Activation and independence | Fresh processes applied changed ownership, disabled reviewer and removed approval permission. A removed grant prevented a positive decision and denied issuance replay. |
| 22 | Fresh-store restore | Separate StoreTransfer JVMs exported, restored and logically verified the closed database. A read-only JVM queried each public decision at its publication snapshot; a new HTTPS process compared the full inspection. |
| 23 | Domain independence | A native-only installation published and reviewed a proposal over local measurement designations. Banking used the existing directional proposal. |
| 24 | Platform integrity | Clean reactor, packaged verification, historical recovery, composition identities, ontology bytes and unchanged dependency closure are reported above. |
| 25 | Scope and hygiene | SDK boundaries, active documentation, historical reports, diff checks and worktree integrity are accounted for in sections 23?25. |

The next step is Step 22.4 — Governed Mapping Compatibility. The first Semantic Discovery milestone remains open.

PASS — Step 22.3 complete. Authenticated Semantic Review accepted.
