# AR.7.2 Full Qualification and Independent Review

This record retains the original campaign and its evidence. The remediation campaign
against `f109f688a7910b07d612dd004f66286cfa421084` is recorded after the original
recommendation below; its later disposition supersedes the earlier campaign status.

## Status and inputs

AR.7.2 is authorized and **IN PROGRESS**. AR.7 remains **IN PROGRESS** until this gate passes. The input implementation is `26f30fe61b65319b1e8d19683744313a88521e2a` on `main`, with no production or ontology edit in this qualification. The entry working tree and staged inventory were empty. Commands below used Windows, Maven 3.9.11, and explicitly selected Temurin 27.0.1.0.2. No Git index physical verification, staging, commit, push or branch switch was performed.

AR.7.1 is definitively **ACCEPTED WITH DOCUMENTED LIMITATIONS**. Its 639.47-to-292.11-second ordinary test improvement, 973 preserved invocations, fixture reductions and no production behavior change are accepted. Test source size rose from 21,415 to 21,459 lines; whole-reactor resource accounting remains incomplete; parallelism remains experimental; the ordinary improvement is not a Full Qualification speed claim.

## Campaigns and evidence

| Requirement | State | Command, result and evidence |
| --- | --- | --- |
| Active reactor, libraries and dependency boundaries | PASS | `mvn -o -B clean verify` with Temurin 27; all 23 active projects succeeded, including nine Java libraries and Maven dependency convergence. [Reactor log](evidence/ar-7-2/ar72-reactor.log). Maven total 6:33. |
| Ordinary regression | PASS | The same fresh reactor ran 972 invocations in 73 active report classes, with zero failures, errors or skips. Inventory is derived from the active reactor's class result lines; stale reports from removed modules are excluded. [Reactor log](evidence/ar-7-2/ar72-reactor.log). |
| Production-duration publication timeout | PASS | `mvn -o -B -Pextended-timeout -pl libraries/karabakom-server -am '-Dtest=RegistryTest#timedOutRegistryPublicationKeepsModelsUntilProtectedUseCompletes' '-Dsurefire.failIfNoSpecifiedTests=false' test`: one test passed in 123.1 s, focused reactor 2:07. [Extended log](evidence/ar-7-2/ar72-extended.log). This covers protected model lifetime, deadline, unknown outcome and recovery; the ordinary persistence deadline and interruption cases cover fast complementary decisions. |
| Four-origin lifecycle and semantic qualification | PASS for reactor coverage; NOT_RUN for complete packaged boundary | `RegistryTest`, `RegistrationTest`, `NormalizedTechnicalContractTest`, `SemanticMatcherTest`, `CapabilityUniquenessTest`, `CanonicalResolutionTest`, `AuthorizedSupplementTest` and Discovery tests ran in the reactor. See traceability below. The packaged driver stopped during its first Native registration rehearsal, so later packaged four-origin scenarios have no result. |
| Packaged artifacts, independent consumers, protocols, security, recovery and cold restore | FAIL for complete campaign | `python -X utf8 tests/packaging/verify.py` was attempted six times. The last attempt reached the first authenticated Native SDK submission and failed with `RESOURCE_DENIED` when the internal application assessor requested `DECLARATION`. That diagnostic attempt used a temporary fixture-policy edit that was then removed. The fresh installation setup, earlier profile composition and security checks completed, but subsequent packaged consumer, protocol, restart and cold-restore sections were NOT_RUN. See [first log](evidence/ar-7-2/ar72-packaged.log), [second log](evidence/ar-7-2/ar72-packaged-rerun.log), [third log](evidence/ar-7-2/ar72-packaged-final.log), [fourth log](evidence/ar-7-2/ar72-packaged-fourth.log), [fifth log](evidence/ar-7-2/ar72-packaged-fifth.log) and [sixth log](evidence/ar-7-2/ar72-packaged-sixth.log). |
| Historical compatibility | FAIL for application replay | `python -X utf8 tests/packaging/verify-upgrade.py qualify . <retained-originals> <retained-archives>` on the five retained AR.4 profiles. All 326 files matched `fixture-manifest.json`; the first archive passed direct logical comparison and reopen, then current HTTP replay of its Native receipt returned `RESOURCE_DENIED` against the older policy without an application assessor grant. Cold restore and remaining profiles were NOT_RUN. See [first log](evidence/ar-7-2/ar72-historical.log) and [replay log](evidence/ar-7-2/ar72-historical-rerun.log). The original Step 18.3 originals remain unavailable, so their separate check remains NOT_RUN under the accepted historical exception. |
| Discovery deadline and listing | REUSED for comparative samples | AR-F30 focused Temurin 27 measurements in [AR.7 record](ar-7-unified-registration-lifecycle-qualification.md): MCP and A2A search/describe p95 values 16.779, 15.967, 20.985 and 17.271 ms, respectively, with zero timeouts under 2,000 ms; Native/OpenAPI fixtures also exercised the 2,000 ms configuration. The 48-receipt listing sweep had median 29.317 ms, p95 38.275 ms and zero timeouts. Its baseline and current response sizes differed, so the listing speed comparison retains that limitation. From `fd2496376d092b6db18e591b359a431506769ec8` to this input commit, `git diff --name-only` shows only test sources, documentation, the Server test profile and testing guidance; production sources, ontology and runtime dependencies are unchanged; the AR.7.1 test edits alter fixture setup and parameterization but not the timed request loops or the prior benchmark environment. The fresh reactor reran the performance fixtures but is not a new comparative benchmark. |
| Independent critical-change review | PASS, scoped static review | A separate agent reviewed source at the input commit across semantic uniqueness, authorization and governance, confirmation, publication and recovery, persistence concurrency, protocol and discovery paths. It found no demonstrated defect. This is separate from implementation author self-review, but it is sampled static review, not exhaustive runtime proof. |

## Requirement-to-evidence traceability

| Approved behavior | Witnesses and limits |
| --- | --- |
| Authenticated provider initiation, immutable technical evidence, Native/OpenAPI/MCP/A2A intake and supported bindings | `RegistryTest` four-origin production fixtures; `RegistrationTest`, `NormalizedTechnicalContractTest`. Complete packaged protocol and HTTPS checks are NOT_RUN beyond the first Native attempt. |
| English-3 association, canonical reuse and uniqueness, complete compilation and automatic qualification | `SemanticMatcherTest`, `CanonicalResolutionTest`, `CapabilityUniquenessTest`, `RegistryTest`, `NormalizedTechnicalContractTest`. |
| Independent human confirmation, governed automatic publication, reacquisition and revision invalidation | `RegistryTest` confirmation, replay, material revision, live grant and publication fixtures. Pending Confirmation is excluded from Discovery. |
| Semantic Discovery and Describe, distinct from execution | `DiscoveryRequestTest`, `DiscoveryReleaseTest`, `ContractCompatibilityTest`, `RegistryTest` four-origin fixtures. Packaged Discovery consumers are NOT_RUN. No claim is made for executing a provider operation. |
| Private Exception Triage, authorized supplementation, tenant/domain isolation | `AuthorizedSupplementTest`, `RegistryTest` exception and security fixtures, `ResourceServerTest`. Complete packaged domain checks are NOT_RUN. |
| Restart, interrupted publication, transaction consistency, cold restore | `StoreTest`, `PersistenceExecutionTest`, `RegistryTest` recovery cases. Packaged recovery and cold restore are NOT_RUN after the first Native failure. The architecture retains one TDB2 owner and transactional publication. |

## Review and disposition

The independent reviewer inspected `SemanticRegistry` qualification, confirmation, publication, reuse and eligibility paths; `Tdb2KnowledgeStore` transactional publication; `DiscoveryService` deadline behavior; HTTP registration routes; and module POM boundaries. It found no demonstrated defect in these sampled paths. In particular it checked exact confirmation digest and independent reviewer authority, publisher separation and live authorization, semantic and uniqueness reassessment, fail-closed eligibility, and transactional offering uniqueness. No remediation was indicated by that review. It does not replace the required runtime campaigns.

Historical limitations retained: the original Step 18.3 installations and archives are unavailable; the AR.6 unexplained historical MCP empty response and exceptional shutdown recovery limits remain; the administrative listing benchmark has unequal baseline/current response sizes; AR.7.1 whole-reactor resource accounting and parallel execution limits remain. None is silently reclassified as PASS.

## Defects, durations and recommendation

The first packaged run exposed a missing Integration JAR on the Server listener classpath in `verify.py`; the focused classpath correction reached authenticated SDK submission on the next run. The first historical run exposed missing Server and Integration artifacts in `verify-upgrade.py`; the conditional classpath correction reached the archive comparison and HTTP replay. Both corrections are confined to the existing qualification harnesses. The later fixture-policy experiments could not make the legacy Native packet pass automatic qualification and were removed. The final packaged run shows an internal assessor `DECLARATION` denial: its issued identity is restricted to READ and VALIDATE even when a fixture policy grants DECLARATION. The retained-original replay shows `RESOURCE_DENIED` against an older policy without an application assessor grant. No production change was made; those failures need a governed compatibility and qualification design decision before remediation.

| Campaign | Measured duration | Outcome |
| --- | ---: | --- |
| Complete active reactor | 6:33 Maven; about 6:35 log span | PASS |
| Mandatory extended timeout | 2:07 Maven; about 2:09 log span | PASS |
| Six packaged attempts, including failed diagnostics and reruns | About 26:23 combined log span | FAIL; no complete campaign |
| Two retained-original historical attempts | About 0:16 combined log span | FAIL at application replay |
| All ten commands above | About 35:23 combined log span | Qualification effort, not a product speed measurement |

Log spans use each log file's creation-to-last-write timestamps rounded to seconds; they omit a small amount of shell startup and teardown time and are not a precise wall-clock benchmark. The fresh reactor was not repeated after the harness-only classpath corrections, because no production source, Maven build configuration or Java test was changed. The affected harness paths passed `git diff --check`; the successful progression beyond both class-loading errors is focused evidence for those corrections. The final complete packaged and historical campaigns remain failed.

**Definitive recommendation: NOT PASS.** AR.7 remains IN PROGRESS. The blockers are complete packaged production-boundary qualification and retained-original application replay. The accepted historical limitations stay documented separately; they do not excuse these new failures. AR.8 and AR.9 remain unauthorized.

## Remediation campaign after independent NOT PASS

The remediation started from `f109f688a7910b07d612dd004f66286cfa421084` with an empty working tree and logical staged inventory. The original qualification evidence above is retained. All commands used Temurin 27.0.1.0.2. No physical Git index verification, staging, commit, push or branch switch was performed. AR.7.1 remains **ACCEPTED WITH DOCUMENTED LIMITATIONS**; AR.7 and AR.7.2 remain **IN PROGRESS**.

### Root causes and decisions

The first packaged failure was an authority mismatch. Automatic Native qualification called the legacy `VALIDATE` transition, which requires `DECLARATION` for a packet carrying governance terms. The application assessor is deliberately restricted to READ and VALIDATE. Private validation of provider bytes is now allowed with that restricted assessor, but it does not issue, approve or publish a declaration. Legacy governed validation retains its declaration authorization. A provider-supplied governance assertion cannot become trusted publication evidence through qualification: prohibited assertion validation remains, a declaration-bearing packet cannot receive automatic legacy approval, and the fresh and retained Native publication and Discovery paths reject governance terms. The retained check parses RDF terms rather than treating a literal containing a governance URI as an assertion. Independent human confirmation, resource ownership, assessor and publisher separation, live publication grants, and transactional authorization remain in force.

The historical replay failure was caused by calling current `qualifyNative` after an exact authenticated retry. Retained installations have no AR.7 application assessor, so the retry failed with `RESOURCE_DENIED`. Exact Native replay now recovers the original receipt without running qualification. Fresh Native admission still qualifies. Current status is projected from durable workflow and private qualification records, with terminal REJECTED and PUBLISHED decisions taking precedence; this does not assert current semantic validity or authorize publication. New internal application grants are an explicit installation policy upgrade for **new qualification**; no grant was added to retained originals. The original receipt ID, bytes, digest, publication history and enterprise snapshots remain unchanged.

The provider SDK had assumed that every successful submit returned `ADMITTED`. Fresh automatic qualification can instead return `PRIVATE_QUALIFICATION`. The SDK now accepts every supported receipt status while retaining response identity and digest checks. Its status enum includes `PRIVATE_QUALIFICATION`. A focused production test also confirms that withdrawal leaves the published receipt projection intact while preserving the separate withdrawal event.

### Focused corrections and qualification boundary

Focused Server tests for private Native validation, governed packet triage, exact historical replay, unauthorized retry, same-key material revision, terminal rejection and withdrawal projection passed. The focused SDK receipt-state test passed. See [Native focused log](evidence/ar-7-2/ar72-remediation-focused-final3.log), [terminal replay log](evidence/ar-7-2/ar72-remediation-focused-terminal-replay.log) and [SDK focused log](evidence/ar-7-2/ar72-remediation-sdk-focused.log). The two original Server and Integration harness classpath corrections remain present.

The disposable packaged provider packets had older governance assertions; those subjects and their policy revisions are removed from the generated submissions, while the original source fixtures remain intact. The disposable policy gives the application assessor READ and VALIDATE over exact generated resources and standard-read, the uniqueness principal standard-read, and the separate publisher PUBLISH over exact generated resources. The packaged SDK boundary now accepts the fresh private receipt. A targeted probe then found that the older packet correspondences lacked technical schemas; adding fixture-only JSON schemas and exact selectors advanced the result from `QUALIFICATION_FAILED` to `UNRESOLVED_SEMANTIC_TARGET`. All four first-profile packets remain `EXCEPTION_TRIAGE`. See [packaged SDK attempt](evidence/ar-7-2/ar72-remediation-packaged-probe.log), [first qualification probe](evidence/ar-7-2/ar72-remediation-native-qualification-probe.log) and [second qualification probe](evidence/ar-7-2/ar72-remediation-native-qualification-probe2.log).

The remaining packaged semantic gap is substantive. Its historical machine-key input has no demonstrated accurate property in the selected Native ontology. Native input matching requires an ontology object or datatype property or datatype; the managed catalog cannot author such a property. Substituting `identifierScheme` would misstate the input's meaning. The old packaged `VALIDATE`/`APPROVE`/`PUBLISH` rehearsal cannot publish these technical packets under AR.7, and private triage cannot be treated as confirmation. The harness now exposes the private state before that obsolete path and fails explicitly if publication is attempted without a confirmable qualification. A purpose-built package-level Native confirmation fixture using an existing accurate property, or an approved selected ontology fixture extension, remains necessary. The cold-restored registry publication and its dependent SDK, runtime and sector checks therefore have no final result.

### Retained-original compatibility

The complete five-profile compatibility command passed on isolated copies: `python -X utf8 tests/packaging/verify-upgrade.py qualify . <retained-originals> <retained-archives>`. `karabakom.example`, banking, manufacturing, insurance and cross-domain each passed direct logical comparison, reopen and cold restore, authenticated exact application receipt replay, same-key material revision rejection, and unauthorized replay rejection. [Historical remediation log](evidence/ar-7-2/ar72-remediation-historical-final.log). The retained manifest still matches all 326 recorded hashes after the run. The separate original Step 18.3 fixtures remain unavailable under the already accepted exception.

### Delta-first final accounting

| Requirement | State | Final evidence and limit |
| --- | --- | --- |
| Complete ordinary reactor on final corrected production sources | PASS | `mvn -o -B clean verify` on Temurin 27: all 23 active projects succeeded; 972 invocations in 73 test classes, zero failures, errors or skips; Maven 5:44. [Final corrected reactor](evidence/ar-7-2/ar72-remediation-reactor-final-corrected.log). Earlier completed and interrupted reactor runs are retained as development evidence, not substituted for this run. |
| Focused Native authority, rejection, replay, SDK state and withdrawal | PASS | [Native tests](evidence/ar-7-2/ar72-remediation-focused-final3.log), [terminal replay tests](evidence/ar-7-2/ar72-remediation-focused-terminal-replay.log), [SDK test](evidence/ar-7-2/ar72-remediation-sdk-focused.log). The real Server tests cover the production registration and registry boundaries; the SDK test covers accepted response states. |
| Extended publication timeout | REUSED PASS | [Extended timeout run](evidence/ar-7-2/ar72-remediation-extended-definitive.log): one test passed in 123.2 s, Maven 2:07. The sole later production edit guarded URI access on blank-node subjects in the separate Native governance scan; it does not alter this legacy publication timeout path. |
| Independent packaged SDK Native consumer | PASS | `verify.py --sdk-native-only` passed against the final corrected artifacts, including provider-only SDK classpath, registration replay, staged approval/publication, restart, rejection and disabled-client checks. [Final SDK log](evidence/ar-7-2/ar72-remediation-native-final-corrected.log). This standalone legacy SDK rehearsal is not a four-origin AR.7 confirmation campaign. |
| Complete packaged publication, independent consumer, protocol, security, domain isolation, restart and cold restore | FAIL / NOT_RUN downstream | The first full attempt after SDK correction admitted four Native packets but exposed `EXCEPTION_TRIAGE` qualification; it then hit an obsolete policy assembly error. The focused corrected probe passed setup and admission and established `UNRESOLVED_SEMANTIC_TARGET` on each packet. The old manual publication workflow cannot advance them. The separately launched governed Discovery driver failed at its first provider submission with `RESOURCE_DENIED` because its old fixture lacks the application assessor. [Packaged attempt](evidence/ar-7-2/ar72-remediation-packaged-probe.log), [focused probe](evidence/ar-7-2/ar72-remediation-native-qualification-probe2.log), [Discovery driver](evidence/ar-7-2/ar72-remediation-discovery-definitive.log). Complete packaged publication, sector protocol checks, runtime pins, restart and cold restore were not reached. Reactor security, protocol and domain tests remain PASS within their narrower boundary. |
| Five retained-original historical profiles and application replay | PASS, delta REUSED | [Historical log](evidence/ar-7-2/ar72-remediation-historical-final.log) covers all five isolated profiles, direct comparison, reopen and their exact, unauthorized and changed-byte replay checks. The final later changes concern terminal REJECTED projection and a Native governance RDF blank-node guard; the retained replay path invokes neither qualification nor a rejected receipt in this campaign. The 326 recorded original hashes still match. |
| Independent remediation review | PASS for static review | A separate reviewer inspected the new authority, replay, SDK and governance eligibility paths. Its findings on retained governance, literal false positives and terminal rejection were corrected and reviewed again. It found no remaining material issue in the final production delta. This review is distinct from the original pre-remediation review and is not a substitute for missing packaged runtime qualification. |
| Diff and source maintenance | PASS | The complete task diff and added report were reviewed; `git diff --check` passed. No ontology distribution or external dependency changed. Qualification logs remain untracked and unstaged. |

The focused packaged qualification probe is reusable after the final production correction: its later code delta only guards a blank-node subject URI in the governance scan and changes terminal receipt projection. Neither supplies the missing canonical property for the historical synthetic input. The original Step 18.3 exception, AR.6 recovery limits, unequal listing benchmark samples, and AR.7.1 resource-accounting and parallelism limits remain as documented above.

**Definitive remediation recommendation: NOT PASS.** The Native assessor authority and historical application replay defects are corrected and verified, but complete packaged AR.7 publication, independent consumer, protocol and cold-restore qualification remains blocked by obsolete synthetic semantic fixtures and the old Discovery driver. The next qualification work is to supply an accurate selected ontology property or a purpose-built AR.7 Native packaged confirmation fixture, then replace the obsolete manual technical-packet publication checks and rerun the dependent packaged campaign. Do not equate private triage or legacy manual publication with AR.7 confirmation. AR.7 and AR.7.2 remain IN PROGRESS; AR.7.1 remains ACCEPTED WITH DOCUMENTED LIMITATIONS. AR.8 and AR.9 remain unauthorized.

## Focused packaged Native confirmation checkpoint

The focused Native checkpoint now **PASSES** against packaged artifacts on explicitly selected
Temurin 27.0.1.0.2. The existing [Registry driver](../../tests/packaging/RegistryCheck.java)
invokes the focused [fixture](../../tests/packaging/PackagedNativeCheck.java), which
reuses the `RegistryTest` `OrchestrateInternalWork` declaration, its accurate
`minimumCardinality` input and `workReceipt` output, structured schemas and exact
selectors. It prepares the two canonical catalog entries and scoped application
authorities before submission. The [runner](../../tests/packaging/verify-native-confirmation.py)
uses the consolidated Registry JAR and actual Server JAR, and launches the
independent provider SDK on a provider-only classpath. The existing packaged
registration driver has a focused mode for this packet.

The command `python -X utf8 tests/packaging/verify-native-confirmation.py` passed
after a focused offline `mvn -o -B -pl libraries/karabakom-registry -am -DskipTests package`
build. [Build log](evidence/ar-7-2/ar72-native-build.log) and [lifecycle log](evidence/ar-7-2/ar72-native-confirmation.log)
record the final artifact run. The SDK submitted registration
`1c1135af-0795-41a4-b4b8-fa24ef2f468c` through the packaged Server. A separate
store reopen verified durable `PENDING_CONFIRMATION` at qualification revision
`954616b3-4df1-4189-9791-4a557709c4e7`, all three association targets,
the exact capability, input and output selectors, and exclusion from Discovery. An
independent human identity confirmed with that revision and the recorded exact
association digest. Governed publication returned receipt
`b2e7b2bc-05a7-4b35-a897-07ddd7ed0aca`; semantic Discovery and Describe found
the published offering.

The first development runs exposed a harness classpath error: retired Registration,
Runtime and Discovery compatibility JARs contain older copies of consolidated
classes. The focused runner now excludes them. A subsequent SHACL result showed
that the selected shapes require `xsd:string` labels, so the final fixture uses
the original plain labels from `RegistryTest`. Temporary diagnostic changes to
production source were removed before the final build and run. The final task
diff changes only the packaged harness and this qualification record; no ontology
or production behavior changed. The author reviewed the complete harness diff,
the SDK and Server boundary, authority scopes, exact association selectors and
the final log. Independent review was not repeated for this harness-only
checkpoint; it remains a full-gate activity.

This checkpoint is **PASS** for one packaged Native registration, independent
confirmation, automatic publication and semantic Discovery. The complete packaged
four-origin campaign and its downstream recovery and protocol checks remain
**NOT_RUN** at this checkpoint, so it does not supersede the earlier full-gate
**NOT PASS** recommendation. AR.7 and AR.7.2 remain **IN PROGRESS**. AR.7.1 retains
its accepted status; AR.8 and AR.9 remain unauthorized.

## Focused packaged OpenAPI confirmation checkpoint

The focused [OpenAPI runner](../../tests/packaging/verify-openapi-confirmation.py)
and [lifecycle fixture](../../tests/packaging/PackagedOpenApiCheck.java) reuse the
accepted Native catalog setup and the complete `Internal Work` OpenAPI 3.1.1
contract from `RegistryTest`. The independent [provider process](../../tests/packaging/PackagedOpenApiProvider.java)
has only its own class and Gson on its classpath. It submits the document to the
packaged Server's HTTPS OpenAPI registration route. The runner explicitly checks
for Temurin 27 and excludes obsolete Registration, Runtime and Discovery
compatibility JARs. No production source or ontology distribution changed.

`python -X utf8 tests/packaging/verify-openapi-confirmation.py` **PASS** on
explicitly selected Temurin 27.0.1.0.2. The [final lifecycle log](evidence/ar-7-2/ar72-openapi-confirmation.log)
has SHA-256 `53a0a20e9b67a698d67fdd81865b3cb987b07f7a79075df881ef7f7ebf8ee17c`
and records provider registration `8d7bba42-4794-406a-b19b-b518a458e564`.
Store reopen verified durable `PENDING_CONFIRMATION`, exact capability,
`minimumCardinality` input and `workReceipt` output associations with their
protocol selectors, and exclusion from Discovery. Initial qualification revision
`540049fe-ac78-40ca-b7e4-772fee074415` had association digest
`bfd299edff79a8eec17df9e46d63ae0afd8b91a5b07254b8c6afb24e55204d94`.
The fixture then scoped the generated publication resources to the application
publisher, reviewer and Discovery consumer, and invoked supported technical
qualification again under that final policy. A second store reopen found
`PENDING_CONFIRMATION` and confirmed exclusion from Discovery. The independent
human confirmation used exact qualification revision
`164ec439-bf7f-4ab2-86f3-38be31abde27` and association digest
`91d4848f9ce7e7393e988534aace6e0562a83942cd03005515b864de664952e4`.
Automatic governed publication returned receipt
`cddd5b0f-9323-4ed4-b79a-169ee5bfe705`; semantic Discovery and Describe
found the published offering. No manual validation, approval or publication
transition was used.

Development runs exposed two harness defects, both corrected before the final
run: the first listener used the local HTTP reference route although Registry
management requires HTTPS; the second attempted a Native retry lookup for a
technical registration. A later run exposed qualification staleness after the
fixture added generated resource grants. The final fixture requalifies through
the supported Registry boundary and confirms the successor revision. These
failures do not indicate production defects and are not acceptance evidence.

The OpenAPI checkpoint is **PASS**. The previously accepted Native checkpoint
remains **PASS** and was not rerun. MCP and A2A packaged confirmation, the complete
packaged campaign, recovery, performance, historical compatibility and independent
critical-change review remain **NOT_RUN** for the AR.7.2 full gate. AR.7 and AR.7.2
remain **IN PROGRESS**.

## Focused packaged MCP confirmation checkpoint

The focused [MCP runner](../../tests/packaging/verify-mcp-confirmation.py),
[lifecycle fixture](../../tests/packaging/PackagedMcpCheck.java), and independent
[provider process](../../tests/packaging/PackagedMcpProvider.java) reuse the
accepted packaged Server, Registry and Native catalog setup. The MCP document
comes from the complete `OrchestrateInternalWork` tool listing in `RegistryTest`:
protocol version `2026-07-28`, an explicit capability description, a structured
`minimumCardinality` input schema and a structured `workReceipt` output schema.
It associates with the same two previously established catalog entries and
standard ontology property; no semantic concept was duplicated. The provider
process has only its own class and Gson on its classpath and submits through the
packaged Server's HTTPS MCP registration route. The runner explicitly checks
Temurin 27 and excludes obsolete compatibility JARs.

`python -X utf8 tests/packaging/verify-mcp-confirmation.py` **PASS** on explicitly
selected Temurin 27.0.1.0.2. The [final MCP lifecycle log](evidence/ar-7-2/ar72-mcp-confirmation.log)
has SHA-256 `ea33aeb9291496fd82e37b0b203b18054ea5bb8e508e6379e3a2d64b86c13ca8`.
The provider registration is `832e7a77-c57c-490a-81b3-2c63c428aae5`.
Store reopen verified durable `PENDING_CONFIRMATION` at qualification revision
`a27d9bda-59f5-463b-b287-8e81f9b8104f` with association digest
`1c1705f268369cce3b2f8a30894b1340a55a4a38c711976bd2242c21a55f1036`.
The exact associations were capability `OrchestrateInternalWork` at selector
`operations/OrchestrateInternalWork`, standard `minimumCardinality` at
`operations/OrchestrateInternalWork/inputSchema/properties/minimumCardinality`,
and catalog `WorkReceipt` at
`operations/OrchestrateInternalWork/outputSchema/properties/workReceipt`.
The pending offering was excluded from Discovery.

After qualification, the fixture scoped the generated publication resources to
the application publisher, independent reviewer and Discovery consumer. It
requalified through the supported Registry service under the finalized policy,
then closed and reopened the store. The successor remained
`PENDING_CONFIRMATION` and excluded from Discovery. Independent human
confirmation used exact revision `6fa53c3b-f946-46c8-8918-dfaf67ba176c` and
association digest
`163ea4c0a0a40b5d1ac782fe476629e1abd250ae5b41b444d0516e36c3256a43`.
Automatic governed publication returned receipt
`16e392d2-e212-4b33-8c39-33c1716b6db2`; semantic Discovery and Describe
found the published offering. No legacy manual transition or persistence
injection was used.

The generated-resource grants are a **fixture provisioning requirement under
the current authorization policy**: generated publication subjects cannot be
authorized by the fixture's initial exact-resource list before qualification
identifies them. Updating that list changes the qualification policy, so the
supported requalification and exact successor confirmation are required.
The same sequence in a production onboarding process would require a governed
way to provision those exact generated resources before confirmation. This is
an **outstanding operational onboarding concern**, not evidence that production
authorization should be relaxed or that the current lifecycle is defective.
This checkpoint makes no authorization architecture change.

The MCP checkpoint is **PASS**. The previously accepted Native and OpenAPI
checkpoints remain **PASS** and were not rerun. A2A packaged confirmation and
the remaining AR.7.2 Full Qualification gates remain **NOT_RUN**. AR.7 and
AR.7.2 remain **IN PROGRESS**. Author self-review inspected the new fixture,
provider-only classpath, scoped authorities, exact selectors and final log;
`git diff --check` passed. Independent critical-change review remains a full-gate
activity.

## Focused packaged A2A confirmation checkpoint

The focused [A2A runner](../../tests/packaging/verify-a2a-confirmation.py),
[lifecycle fixture](../../tests/packaging/PackagedA2aCheck.java), and independent
[provider process](../../tests/packaging/PackagedA2aProvider.java) reuse the
accepted packaged Server, Registry and Native catalog setup. The provider has
only its own class and Gson on its classpath. It submits the complete A2A 1.0
Agent Card from the successful `RegistryTest` fixture through HTTPS and then
submits its supported JSON Schema 2020-12 input/output contract through the
authenticated, revision-bound A2A supplement route. The source format is
`a2a/application/json/1.0.1`, and the card revision is `7`. No ontology
distribution, production source, authorization rule or semantic catalog entry
changed.

`python -X utf8 tests/packaging/verify-a2a-confirmation.py` **PASS** with
`JAVA_HOME` and `PATH` explicitly set to Temurin 27.0.1.0.2. The
[lifecycle log](evidence/ar-7-2/ar72-a2a-confirmation.log) has SHA-256
`402df0d1ce2fe47e55b00a8203aa31abdeb8aa2904c08339885b9b5cb9db7d31`.
Provider registration `0e3c1d0b-340d-4729-b68d-f56f1a442188` reached durable
`PENDING_CONFIRMATION` after store reopen at qualification revision
`058aef58-5f88-4992-a309-57a3a299b9cc`, association digest
`e2321adf6059257649efe898b917c6516797966b09171c8d80357b795b683846`.
The exact three association targets were:

| Category | Canonical identity | A2A selector after `operations/skill-7af01563f75f72fb5e72b4391dd86f6e39270d3407224d635eaf4dbc04ff762c` |
| --- | --- | --- |
| Capability | `urn:fixture:work:OrchestrateInternalWork` | Skill operation itself |
| Parameter | `https://karabakom.org/karabakom/ontology/capability/minimumCardinality` | `inputSchema/properties/minimumCardinality` |
| Output | `urn:fixture:work:WorkReceipt` | `outputSchema/properties/workReceipt` |

The reopened pending offering was excluded from Discovery. After the fixture
scoped exact generated publication resources to the application publisher,
reviewer and Discovery consumer, it requalified through the production Registry
boundary. A second reopen remained `PENDING_CONFIRMATION` and excluded from
Discovery. Independent human confirmation used the exact successor revision
`4df5f445-027b-40a3-9265-9b98b5651d25` and association digest
`189dfddcf3a9e40873b1854b308f66ac7bc26ea0997fe3db43d0a4855965bc27`.
Automatic governed publication returned receipt
`093a97a5-0969-43d9-9c4d-a404a1ce4686`; semantic Discovery and Describe found
the published offering. No legacy manual transition was used.

The first development run failed only because the new harness expected the
literal skill ID in the semantic selector; the A2A adapter uses a stable hashed
skill operation ID. The corrected harness checks that exact ID consistently
across the capability, input and output targets, and the final run passed.

### Consolidated four-origin packaged checkpoint matrix

| Origin | Focused packaged lifecycle | Confirmation and semantic evidence | Full Qualification boundary |
| --- | --- | --- | --- |
| Native | **PASS**, accepted earlier | Reopened pending, exact associations, independent confirmation, automatic publication, Discovery and Describe | One isolated Native fixture |
| OpenAPI | **PASS**, accepted earlier | Same lifecycle; successor revision confirmed after generated-resource grants | One isolated OpenAPI fixture |
| MCP | **PASS**, accepted earlier | Same lifecycle; successor revision confirmed after generated-resource grants | One isolated MCP fixture |
| A2A | **PASS**, this checkpoint | Authenticated schema supplement, reopened pending, three exact associations, successor confirmation, automatic publication, Discovery and Describe | One isolated A2A fixture |

These four focused passes do not constitute AR.7.2 Full Qualification. The
following remain outstanding: governed provisioning of generated-resource
authorizations without per-registration manual intervention; four-origin
coexistence within the **same Registry** with canonical semantic identities
reused without duplication; remaining protocol acquisition, security,
recovery, performance and historical compatibility qualification; and
independent critical-change review. Generated-resource grants remain an
outstanding production onboarding concern. AR.7 and AR.7.2 remain **IN
PROGRESS**; AR.7.1 is not reopened, and AR.8 and AR.9 are not begun.
Author self-review inspected the new fixture and provider-only classpath,
authenticated supplement request, authority grants, exact selectors, final
execution log and report diff. Independent review remains outstanding for the
Full Qualification gate.

## Sequential completion campaign — execution boundary

The next campaign began at `b9e73f0945ee6bedc146348ddfc1e621b6cd7adf` on
`main` with an empty working tree and staged inventory. The four accepted
focused packaged Native, OpenAPI, MCP and A2A checkpoints above remain PASS;
none was rerun or reclassified. Preflight explicitly selected Temurin
27.0.1.0.2 through `JAVA_HOME` and `PATH` and confirmed that version with
`java -version`. No physical Git index verification, staging, commit or push
was performed.

Checkpoint 1 is **NOT_RUN**. Source inspection established that
`ResourceServer.govern` and `requireImportOperator` check exact configured
operator resource sets; `DiscoveryService` uses exact consumer resource sets;
and `SemanticRegistry.ownerOf` recognizes compiler-generated identities under
an assigned source's `:published:` boundary. The packaged OpenAPI fixture
currently adds generated subjects to `karabakom.yaml` after qualification
and requalifies under the changed policy. No production authorization change,
focused test or packaged lifecycle run has yet occurred in this campaign.

The next executable action is to implement source-anchored, provider-owned
generated-resource jurisdiction in the existing Security and Registry paths,
including consumer Discovery and Describe visibility, while preserving the
policy identity and staleness checks. Then remove the OpenAPI fixture's
post-registration YAML edit and refresh stage, and run focused positive and
negative authorization checks plus its packaged lifecycle. Checkpoints 2–10
remain **NOT_RUN**. This boundary is an execution interruption, not a
technical blocker or a Full Qualification result; AR.7 and AR.7.2 remain
**IN PROGRESS**.

## Sequential completion — Checkpoint 1 generated-resource authorization

Checkpoint 1 is **PASS** for the focused new-installation boundary. The
implementation retains exact grants on installed source resources and derives
the corresponding compiler-generated publication subjects from trusted
registration, qualification, confirmation and publication records. Security
preserves operation permissions and independent reviewer/publisher identities.
Registry checks the source's provider assignment and rechecks generated
reviewer jurisdiction in the confirmation writer callback and generated
publisher jurisdiction in the publication writer callback. A source-scoped
consumer grant expands only to confirmed, published subjects for that source.
The existing TDB2 journal now indexes published technical registrations by
exact source resource. A bounded read fallback handles pre-index publications,
and the next publication for that source backfills the index.

The OpenAPI packaged fixture provisions source grants before registration and
has no post-registration YAML modification or refresh stage. It asserts that
an unissued `:published:` IRI cannot be described and a provider without a
consumer grant cannot search or describe. The same qualification revision
and association digest observed after store reopen were confirmed without
requalification; governed publication, semantic Discovery and Describe
succeeded. No legacy manual transition or direct persistence injection ran.

| Check | State | Evidence |
| --- | --- | --- |
| Scoped operator positive and negative authorization, independence, policy identity change | PASS | `mvn -o -B -pl libraries/karabakom-security -am '-Dtest=ResourceServerTest#generatedJurisdictionRequiresExactSourceAndIndependentOperator' '-Dsurefire.failIfNoSpecifiedTests=false' test`: 1 test, 0 failures/errors/skips. [Security log](evidence/ar-7-2/ar72-cp1-security-final.log), SHA-256 `a175e0d3828509e1ec6463e431a03ea9f398e27ae81eaabbc32a85535b27e647`. |
| Registry qualification, confirmation, replay, policy-change eligibility and recovery regression | PASS | Focused `RegistryTest#nativeHttpAdmissionReachesDurablePendingConfirmation`, 1 test, 0 failures/errors/skips; affected-module `package` succeeded. [Registry log](evidence/ar-7-2/ar72-cp1-registry-final2.log), SHA-256 `7be309b7e21cc53d07ef1059ce5a28630d83e504944d04d1712f8e8a3fe56c37`. A later bounded source-filter correction in Persistence was compiled and covered by the final packaged run; it did not change this Registry test's policy or confirmation paths. |
| Final affected packaged artifacts | PASS | `mvn -o -B -pl libraries/karabakom-server -am -DskipTests package`, all selected modules succeeded. [Package log](evidence/ar-7-2/ar72-cp1-package-final.log), SHA-256 `83aaf9b768bba54972a990303f5b823a2fc68f5d92f914c2eabfa8fdf77f09ef`. |
| Packaged OpenAPI without authorization edit after registration | PASS | `python -X utf8 tests/packaging/verify-openapi-confirmation.py` with `JAVA_HOME` and `PATH` set to Temurin 27.0.1.0.2. Registration `a2320d63-3976-4408-baac-aa60c061953f`, qualification `e755de63-53a5-4b81-9ef0-deb2b3fad5b1`, association digest `d26fb6c8c0c56dcf501c724ecde316a7b0578ac875c52b63eb48621c8b1c54fd`, publication receipt `855c960c-9280-485e-b37d-54031566d721`. The same qualification identity appears at pending and confirmation. Positive Discovery/Describe and the negative consumer and unissued-resource assertions passed. [Definitive log](evidence/ar-7-2/ar72-cp1-openapi-definitive.log), SHA-256 `0a027c028c8ea8b485cc2447ee1c99f82a2e9ce79aacbf38aa3b1d89dfc61d6b`. |
| Complete reactor and four-origin shared-installation campaign | NOT_RUN | Reserved for later sequential checkpoints and the final full gate; previously accepted isolated Native, OpenAPI, MCP and A2A evidence remains intact. |

The first development packaged run failed at confirmation because the
registration envelope's source field is a UUID rather than the assigned
source resource IRI. Registry now resolves that IRI from the trusted
technical registration. [Failed development run](evidence/ar-7-2/ar72-cp1-openapi.log)
is retained; subsequent packaged runs passed. Independent critical-change
review found two material issues: the confirmation callback initially omitted
the generated reviewer recheck, and Discovery initially scanned all technical
registrations. Both were corrected. A follow-up review identified a legacy
index gap and repeated fallback scans for non-source grants; the bounded
fallback, publication-time backfill and installed-source filter resolved those
findings. The reviewer found no remaining material issue in this scoped review.

The new persistent source index and its pre-index fallback still require the
planned recovery, historical compatibility and performance campaigns; their
results are **NOT_RUN**, not inferred from this focused PASS. `git diff --check`
passed. Checkpoint 2 four-origin coexistence is the next executable action.
AR.7 and AR.7.2 remain **IN PROGRESS**. AR.7.1 is not reopened, and AR.8 and
AR.9 are not begun.

## Sequential completion — Checkpoints 2 and 3 shared packaged installation

Checkpoint 1 remains **PASS** within its accepted focused boundary. The
Checkpoint 2–3 run used the existing packaged Server and provider fixtures,
one temporary installation, one persistent TDB2 Registry and one shared
semantic catalog. `PackagedFourOriginCheck.prepare` prepared the Native
catalog, the three technical source documents and all source assignments,
configuration pins and authority grants before the first registration. The
Python driver selected Temurin 27.0.1.0.2 through `JAVA_HOME` and `PATH`,
compiled the fixture classes against the existing packaged JARs, and checked
the SHA-256 of `karabakom.yaml` after every registration and after all
confirmations. It never changed authorization configuration after registration.
No ontology distribution or production source was changed for these two
checkpoints.

### Checkpoint 2 — four-origin coexistence: PASS

Each provider authenticated independently and submitted through the packaged
Server. Native used the SDK registration path. OpenAPI, MCP and A2A used their
existing protocol-specific normalization paths; A2A also used the authenticated,
revision-bound schema supplement. Each qualification reached durable
`PENDING_CONFIRMATION` with canonical capability, parameter and output targets.
Before confirmation, Discovery returned exactly the previously published
provider set; the pending provider was absent. An independent human reviewer
confirmed each exact current qualification revision and association digest,
which triggered automatic governed publication. Discovery then returned the
expanded provider set. No legacy manual transition or direct persistence
injection was used.

| Origin | Registration | Qualification revision | Association digest | Confirmation | Publication |
| --- | --- | --- | --- | --- | --- |
| Native | `526fe97f-58b6-4731-b575-591fe3a44d77` | `07ad1a12-4f30-4313-8048-db959adcfd50` | `84c9490efa2dcc120dbdb97913af783aceb38ff989bd253ced16e3ce4bdb62ba` | `c96024db-3816-4732-b8df-04c7a731a620` | `1fc9e498-7824-4f07-af71-26ca7f2f4cc9` |
| OpenAPI | `9be1254d-378d-4acd-9900-30cdaec71b9b` | `6e635844-7d3f-456c-aa9f-b2cc9d7a3bb4` | `b010859905678ca897f4e9fd9f6a420d1d03b5d2693dd5ef126062605d775ed7` | `552673a7-6f68-4c96-9d5f-2ebecbc89a57` | `fd0828a7-2132-4cc7-85e3-480c13cb74c3` |
| MCP | `f64b79f9-49f3-4401-9f95-3afbc1817962` | `3c53679d-eca0-4238-92ff-e4f27307345e` | `7c81ebb9f74286e84296dc52c3398fd1c67135a6a8e08cb5719fed8832da4123` | `0d933d70-8cdc-4fcd-9616-69976a7733bd` | `a60c9761-601e-47e5-8a7d-94e324fa8ee8` |
| A2A | `e70bc973-ac33-4573-9a54-4de2f0cf89ee` | `9cdc8ac4-703e-4b00-9729-754e27832ef9` | `75bb4ad0c599b45cba072a8e277002808c3900ef9d54ed3234e332ba0e5b5aea` | `e4038db7-1281-4066-81a5-d24e26bbfdc6` | `5c1ed024-c261-4a27-b20e-42a945082c85` |

After closing and reopening the same store, one semantic Discovery request
returned exactly four distinct authorized providers, offerings, contracts and
bindings. Describe succeeded for every offering; each retained the expected
provider source, canonical capability and REST, MCP or A2A protocol binding.
The restricted consumer saw only the Native offering, and Describe rejected
the other three. All four persisted qualifications, confirmations and
publications were inspected after reopen. The final executable run passed with
15 Java driver phases (prepare; four registrations, pending inspections and
confirmations; reopened verification; negative semantic cases), zero failed
assertions and no skipped phase:
[shared qualification log](evidence/ar-7-2/ar72-cp23-shared-qualification.log),
SHA-256 `3d0530b7fac51772dead4c75405db1b0419656ef4a2220d8891dee819d13d0de`.
The executable driver is
[`verify-four-origin-canonical.py`](../../tests/packaging/verify-four-origin-canonical.py)
and the shared inspection fixture is
[`PackagedFourOriginCheck.java`](../../tests/packaging/PackagedFourOriginCheck.java).

### Checkpoint 3 — canonical semantic uniqueness: PASS

The active enterprise catalog contained **two** canonical entries before
registration and **two** after all four registrations and publications:
`urn:fixture:work:OrchestrateInternalWork` and
`urn:fixture:work:WorkReceipt`. All four qualification records associated
their capability and output with those exact identities, and their input with
the same established ontology identity
`https://karabakom.org/karabakom/ontology/capability/minimumCardinality`.
The four offering, contract and binding identities remained distinct. The
count uses active enterprise vocabulary entries; provider-local declarations,
technical resources and historical graph revisions are not counted as new
canonical concepts.

As a negative boundary, steward adjudication established the genuinely
different `urn:fixture:work:ArchiveInternalWork` meaning, increasing the active
enterprise count from **two to three**. An automatically assessed and
registered Archive OpenAPI contract produced `STRONG_EVIDENCE` for that
archive identity and `PENDING_CONFIRMATION` for registration
`2e73d421-93bb-4d59-abc1-71c778c6c29f`; it remained private without human
confirmation. A deliberately mixed coordinate-or-archive contract produced an
`AMBIGUOUS` English-3 assessment (`INSUFFICIENT_CORROBORATION`) and persisted
`EXCEPTION_TRIAGE` for registration
`70fa927a-feea-49a9-a0f5-183785cff556`, with no confirmation. The exact
four published offering identities were unchanged after both negative cases.
These checks ran in the same installation after the four-origin publication,
and are recorded in the shared qualification log above.

Independent review initially found three evidence gaps: pending visibility
was checked by count alone; the distinct meaning had only a steward decision;
and post-triage Discovery was checked by count alone. The fixture now checks
the exact expected provider sets during each pending and publication step,
automatically assesses and registers the distinct contract, and compares the
exact published offering ID set before and after the negative cases. Follow-up
source review found no remaining material gap. The corrected harness passed
the final packaged execution. `git diff --check` passed.

The accepted isolated origin and Checkpoint 1 evidence above was **REUSED**;
the shared four-origin and semantic boundary evidence above is **NEW**. This
run did not execute the complete reactor or complete packaged campaign.

| Sequential checkpoint | Current disposition | Evidence boundary |
| --- | --- | --- |
| 1 — generated-resource authorization | **PASS**, maintainer accepted | Focused Security, Registry and packaged OpenAPI evidence above |
| 2 — four-origin coexistence | **PASS** | Shared packaged installation, four governed publications, reopened Discovery and Describe, restricted consumer |
| 3 — canonical uniqueness | **PASS** | Shared catalog identities and counts; distinct and ambiguous private registrations |
| 4 — provider lifecycle continuity | **NOT_RUN** | Later gate |
| 5 — security and governance | **NOT_RUN** | Later gate beyond the focused checks already accepted |
| 6 — protocol acquisition | **NOT_RUN** | Later gate; document submission evidence is not substituted |
| 7 — persistence and recovery | **NOT_RUN** | Later gate beyond the shared-store reopen above |
| 8 — performance | **NOT_RUN** | Later gate |
| 9 — historical compatibility | **NOT_RUN** | Later gate |
| 10 — final full qualification | **NOT_RUN** | Requires checkpoints 1–9 and the final campaign |

The new source index still needs its planned performance, recovery and
historical compatibility qualification. AR.7 and AR.7.2 remain **IN PROGRESS**
pending the later gates and explicit maintainer acceptance. AR.7.1 is not
reopened; AR.8 and AR.9 are not begun.

## Checkpoints 4 and 5 — partial execution, NOT PASS

The maintainer accepted Checkpoints 1–3 as PASS within their existing boundaries.
This run preserved their implementation and evidence. It selected Temurin
27.0.1.0.2 explicitly through `JAVA_HOME` and `PATH`, extended the same
four-origin packaged driver and used one temporary installation. The final
`python -X utf8 tests/packaging/verify-four-origin-canonical.py` run **PASS**
for the added assertions; the [execution log](evidence/ar-7-2/ar72-cp45-shared-qualification.log)
has SHA-256 `d1a94c5cf754ca43d828d0dbd22df938e35df9942db5c98e6a1a1a75e444c33d`.
No production source or ontology distribution changed. The temporary fixture
provisioned test-only runtime and source-scoped consumer grants before registration;
its authorization configuration hash was stable thereafter.

| Focused scenario | State | Observation and limit |
| --- | --- | --- |
| Unchanged qualification after restart, all four origins | PASS | Reopened each published registration, called the production qualification path with its provider principal, and compared the exact registration ID, qualification ID, association digest, confirmation ID and publication ID before and after. All stayed equal; four offering identities and two catalog identities stayed equal. This exercises qualification replay of the same receipt, not a second document acquisition. |
| Multiple Native runtime instances and availability | PASS | Two instance IDs received different lease generations for one offering and binding. Exact instance replay retained its generation. Discovery returned one available semantic offering, then none after two-second lease expiration, while include-unavailable Discovery still returned four published offerings and the catalog count stayed two. Renewal succeeded before expiration. Other origins and withdrawal transitions are untested. |
| Exact confirmation binding and independent reviewer, all four origins | PASS | A foreign qualification UUID, false association digest and provider principal were rejected before each valid human confirmation. The valid confirmation then published automatically. |
| Acquired-source consumer isolation | PASS | Dedicated OpenAPI, MCP and A2A consumers each saw and described only their own published offering. Foreign Describe requests were rejected. The existing Native-restricted consumer still saw only Native. |
| Existing generated-resource authorization test | PASS | `mvn -o -B -pl libraries/karabakom-security -am '-Dtest=ResourceServerTest#generatedJurisdictionRequiresExactSourceAndIndependentOperator' '-Dsurefire.failIfNoSpecifiedTests=false' test`: 1 test, 0 failures/errors/skips, [log](evidence/ar-7-2/ar72-cp45-security.log), SHA-256 `0e3733d15869da6ef1e9ffc0c0971f4e725be7828d5f5461d4ad279a5d33c69e`. |
| Source publication index | REUSED | The accepted Checkpoint 1 source-index implementation and focused evidence were not modified. This run exercised source-grant Discovery after four publications, but did not separately test index backfill, withdrawal, supersession, recovery or historical compatibility. |

The first development runtime rehearsal used a one-second lease and failed
the supported `RuntimePolicy` minimum of two seconds. Its
[failure log](evidence/ar-7-2/ar72-cp45-runtime-policy-development.log), SHA-256
`05181e08389c5f7889a716280ebc3d529ff9011a76013e1e561b393f815d7657`,
is retained. The corrected two-second rehearsal passed in the final run.
Author self-review inspected the complete task diff and final assertions;
`git diff --check` passed. Independent critical-change review is unavailable
in this execution and remains a qualification gap.

**Checkpoint 4: NOT PASS.** Exact registration replay from a second acquisition,
material technical and semantic revisions, withdrawal and subsequent registration,
supersession, and lease/availability transitions across the other applicable
origins remain **NOT_RUN**. The assertions above do not establish complete provider
lifecycle continuity.

**Checkpoint 5: NOT PASS.** Focused negatives above passed, but complete provider
and source ownership isolation, unauthorized publication, policy-change
invalidation, stale catalog and contract dependency revalidation, source-index
behavior after withdrawal and supersession, and audit completeness remain
**NOT_RUN**. A genuine policy change has not been rehearsed in this shared
installation. Checkpoint 5 therefore has no full security and governance
disposition beyond these focused results.

Protocol acquisition, recovery, performance, historical compatibility and
the final full qualification remain outstanding. Checkpoint 6 was not begun.
AR.7 and AR.7.2 remain **IN PROGRESS**. AR.7.1 was not reopened; AR.8 and
AR.9 were not begun.

## Checkpoint 4 continuation — batches A through D

The partial Checkpoint 4 and 5 results above remain accepted within their
boundaries. This continuation used the same shared four-origin packaged driver
and explicitly selected Temurin 27.0.1.0.2 with `JAVA_HOME` and `PATH`.
`AR72_BATCH=C` ran the baseline fixture and Batches A, B and C in sequence;
`AR72_BATCH=D` ran Batch D in a fresh shared four-origin installation. The
separate temporary installations are not a recovery or cross-installation
compatibility claim. The earlier baseline phases were necessary fixture setup,
not a reassessment of accepted Checkpoints 1–3. The final [A–C log](evidence/ar-7-2/ar72-cp4-batch-c.log)
has SHA-256 `efe112fab5713d750f4c6b8b62b07183745d3ec69489081371a7e744510fc195`;
the final [D log](evidence/ar-7-2/ar72-cp4-batch-d.log) has SHA-256
`445ab0901f61401fd11e786e1a9b571b030c090e1ec5cd23c6896fad790dc50a`.
Both driver invocations exited zero for their asserted results. The affected
[packaged build](evidence/ar-7-2/ar72-cp4-final-package.log) passed. No final production
source change or ontology change was retained.

| Origin | A: registration boundary | B: material revisions | C: withdrawal and return | D: runtime |
| --- | --- | --- | --- | --- |
| Native | Exact submission replay preserved registration, qualification, confirmation and publication IDs. A new key for the same immutable resource revision was rejected with `IMMUTABLE_REVISION_CONFLICT`; an independent equivalent acquisition is therefore not qualified. | No material Native technical or semantic successor exercised. | Withdrawal of the shared published offering was rejected with `IMMUTABLE_REVISION_CONFLICT`; no subsequent registration was possible in this fixture. | PASS: independent replicas, generation replay, renewal, deregistration, expiration, and semantic publication retained. |
| OpenAPI | Exact replay preserved all IDs. A separate unchanged acquisition got its own registration and qualification, inherited the original confirmation, recorded a reuse decision, kept the original publication receipt and did not advance the enterprise head. | Technical revision received new qualification, digest, independent confirmation and publication. Previous evidence was rejected and the pending revision stayed private. A distinct Archive business meaning was separately established and published with its own canonical capability. | Acquired-origin aggregate withdrawal and return not exercised. | PASS: the same runtime transitions as Native. |
| MCP | Same replay and equivalent acquisition results as OpenAPI. | Same technical and distinct semantic revision results. | Acquired-origin aggregate withdrawal and return not exercised. | PASS: the same runtime transitions as Native. |
| A2A | Same replay and equivalent acquisition results as OpenAPI, with an exact skill supplement. | Same technical and distinct semantic revision results, with new card revisions and authenticated supplements. | Acquired-origin aggregate withdrawal and return not exercised. | PASS: the same runtime transitions as Native. |

The A–C log records the exact registration, qualification, digest, confirmation,
publication, reuse-decision and offering identities for each executed transition.
Across the three unchanged acquired-origin acquisitions, the original four
offering identities, four contract identities and two catalog identities
remained unchanged. Batch B
verified that each unconfirmed technical successor was absent from Discovery
and that each governed publication added a distinct revision while preserving
all prior published offerings. This is the supported active-history policy:
publication of a successor can leave its predecessor active, as stated in the
[runtime contract](../runtime-registry.md). The fixture does not claim that
publication alone withdraws or hides the predecessor. Each acquired semantic
revision associated with the separately stewarded Archive capability; the
original Orchestrate results stayed unchanged and the catalog count became
three. Batch D found one available semantic offering per provider despite
two independent instance identities. It verified that renewal extended each
lease past its original deadline without changing the generation, then found
no operational offering after the renewed deadline while all four remained
available to authorized catalog Discovery.

**Checkpoint 4: NOT PASS.** Batch C established a concrete lifecycle gap. The
current Native withdrawal path compares its original packet with the canonicalized
published definition and rejects the shared fixture with
`IMMUTABLE_REVISION_CONFLICT`. Acquired technical publications have no supported
aggregate withdrawal operation for the dependent compiled resource set.
Consequently, successful withdrawal, source-scoped post-withdrawal Discovery
and Describe, subsequent registration, and source-index invalidation remain
**NOT_RUN**. Native material successors and independent equivalent acquisition
also remain unqualified. The source publication index filters independently
reused `PUBLISHED` registrations by their own latest decision; a future
withdrawal must account for those links before obsolete generated resources
can be considered excluded. These gaps prevent a Checkpoint 4 PASS.

Independent review identified an unsafe experimental Registry withdrawal
lookup that dropped the exact-definition comparison without binding the graph
to the registration. It was reverted before the final build and runs. The
review also identified missing reuse-ID assertions and a misleading
supersession label; the harness now checks the inherited confirmation and
unchanged publication receipt and calls the added revision a technical
successor. The first [Native acquisition development run](evidence/ar-7-2/ar72-cp4-batch-a-native-conflict-development.log)
and [active-predecessor development run](evidence/ar-7-2/ar72-cp4-batch-b-active-predecessor-development.log)
are retained as diagnostic history. A final independent read-only review found
no remaining material defect in the scoped harness and report, confirmed that
the experimental production change was fully reverted, and agreed with the
Checkpoint 4 NOT PASS disposition. Final `git diff --check` passed.

Checkpoint 5 retains its prior **NOT PASS** disposition and accepted partial
evidence. Checkpoint 6 was not begun. Protocol acquisition, recovery,
performance, historical compatibility and final Full Qualification remain
outstanding. AR.7 and AR.7.2 remain **IN PROGRESS**; AR.7.1, AR.8 and AR.9
were not reopened or begun.

## Checkpoint 4 continuation — attempted Batch A, no accepted change

An implementation rehearsal under explicitly selected Temurin 27 tested
independent Native acquisition against its trusted original intake packet and
the active compiler publication. The focused Server and Registry tests passed
(30 tests, zero failures; [log](evidence/ar-7-2/ar72-batch-a-focused.log)), and the
affected packaged build passed ([log](evidence/ar-7-2/ar72-batch-a-package.log)). These runs
preceded later experimental corrections and are **not admissible final
verification** of a retained implementation. The final shared packaged
[development log](evidence/ar-7-2/ar72-batch-a-development-7.log), SHA-256
`beeec6d8794ce2a2c5da3924acdd9773030ef45303c52698a35611c51d50de72`,
failed in Batch A after the accepted four-origin fixture setup: independent
Native submission reached private `PENDING_CONFIRMATION` but did not reuse the
original publication and confirmation. Earlier failed development attempts
were inspected, then their temporary logs were discarded. The experimental
production and fixture edits were removed after this failed result; the
accepted Checkpoints 1–3 and partial Checkpoints 4–5 implementation and
evidence were preserved.

Batch A is **FAIL** for independent equivalent Native reuse. Its Native
technical and semantic successor cases remain **NOT_RUN**. Batches B–E remain
**NOT_RUN** because the requested sequential Batch A gate did not pass. No
independent critical-change review of a completed implementation was possible.
The definitive Checkpoint 4 disposition remains **NOT PASS**. Checkpoint 5
retains its previous partial evidence and **NOT PASS** disposition. Checkpoint 6,
AR.8 and AR.9 were not begun; AR.7 and AR.7.2 remain **IN PROGRESS**.

## Focused Native equivalent registration reuse — retained implementation

This focused continuation supersedes only the prior **FAIL** for independent
equivalent Native registration. It does not qualify Native material successors,
withdrawal or later Checkpoint 4 batches. Registry now uses its existing
four-origin publication reuse path for Native. Persistence compares an
independent Native receipt with trusted original intake, exact current
qualification targets, contract pins and scope, and the unchanged compiled
publication effect. It checks active graph identities against the original
confirmed publication snapshot and excludes a later withdrawal event. The
writer links the existing independent human confirmation to the new
registration without advancing enterprise membership. The original packet
remains immutable; canonical concepts and definitions are not rewritten.

The focused shared packaged [execution log](evidence/ar-7-2/ar72-native-reuse-final.log),
SHA-256 `152d74933e3d00f7cc11bc037cf070fa1cfe35a4cbac3cc459ce0f6884598b71`,
is **PASS** under explicitly selected Temurin 27.0.1.0.2. An independently
keyed Native submission received a new registration and qualification,
automatically reached `PUBLISHED`, inherited the exact original confirmation,
and left the semantic head, offering, contracts and two canonical catalog
identities unchanged. Requalification after store reopen preserved the reuse
decision and confirmation. A changed declaration under the same immutable
identity was rejected with `IMMUTABLE_REVISION_CONFLICT`. Revoking reviewer
approval authority prevented a further Native acquisition from reusing that
confirmation. A synthetic inactive snapshot, made only in the temporary
fixture, left the historical `PUBLISHED` receipt intact while the Persistence
reuse call rejected it with `CONFIRMATION_STALE`; this is an inactive-membership
check, not a withdrawal qualification. The same run passed the established
OpenAPI, MCP and A2A equivalent acquisition checks.

The focused [Java execution log](evidence/ar-7-2/ar72-native-reuse-focused.log), SHA-256
`07b63c1fcce0b76ef2f81bbc8cda31c40e561ed510ad9d49b61eebfc186d84b8`,
is **PASS**: `RegistrationTest` 9 and `RegistryTest` 21, zero failures, errors
or skips; the affected packaged build succeeded. The shared packaged fixture
also exercised the current ontology, SHACL admission, canonical association
and Discovery boundaries without changing semantic artifacts. Separate RDF,
OWL and SHACL resource qualification is **NOT_APPLICABLE** to this scoped code
change. The complete reactor and Full Qualification are **NOT_RUN** as directed.

Independent review found provenance, model-lifetime and parser-equivalence
issues in the first passing implementation; all three were corrected before
the final runs above. The review also prompted an indexed, bounded active-graph
lookup and exact offering-index identity checks. Its final read-only follow-up
found no remaining material defect in the focused diff. Checkpoint 4 remains **NOT
PASS** because Native successor revisions, governed withdrawal and subsequent
registration are outside this focused result. Checkpoint 5 retains its partial
evidence. Checkpoint 6, AR.8 and AR.9 were not begun; AR.7 and AR.7.2 remain
**IN PROGRESS**.

## Focused governed Native publication withdrawal — retained implementation

The accepted four-origin reuse mechanism and its evidence above remain intact.
The governed Registry Native withdrawal path now distinguishes legacy manual
publication from qualified canonical publication. For the latter, Persistence
binds the requested offering to the original indexed registration, checks the
retained intake digest, qualification publication effect, original publication
snapshot and exact current active definitions, then retires the qualified
publication's owned definition graphs in one writer transaction. The existing
dependency and semantic candidate checks reject references from resources
outside that set. Immutable graphs, original provider declarations, confirmation
and publication decisions are retained. The independent equivalent receipt
does not acquire authority to withdraw the original publication. Legacy manual
publication retains exact packet comparison and the independent-revision
active-history policy remains unchanged. A qualified publication with multiple
offerings rejects this single-offering withdrawal operation, preserving its
siblings; exact per-offering closure for that case remains outside this focused
implementation. No ontology or storage format changed.

The first [focused development run](evidence/ar-7-2/ar72-native-withdraw-focused.log)
found a legacy manual-publication regression, corrected by retaining its exact
packet path. The first [packaged development run](evidence/ar-7-2/ar72-native-withdraw-packaged.log)
reached the qualified publication and found that removing only the offering
graph left its binding dependent on the offering. The journal was corrected to
retire the exact qualified publication set together. A subsequent fixture run
found that Batch A's synthetic inactive snapshot removed Native membership;
the Batch C driver now runs after Batch A's real reuse assertions and before
that synthetic-only step, without running Batch B's separate successor campaign.
These failed runs are diagnostic evidence, not acceptance results.

| Check | State | Evidence and limit |
| --- | --- | --- |
| Affected packaged Java build and Registry regression | PASS | Explicit Temurin 27.0.1.0.2; `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`. All 21 Registry tests passed, including legacy dependency rejection and unauthorized withdrawal. [Log](evidence/ar-7-2/ar72-native-withdraw-focused-final.log), SHA-256 `2b9ee70327e65e8f1e77ae44b2eacc2c7f8594291b966db66217fb48a9cddcac`. |
| Focused shared packaged Native lifecycle | PASS | Explicit Temurin 27.0.1.0.2; PowerShell `$env:AR72_BATCH='C'; python -X utf8 tests/packaging/verify-four-origin-canonical.py`. Original and independent equivalent Native registrations reused confirmation; governed withdrawal succeeded. Discovery and Describe excluded the withdrawn offering while unrelated offerings and canonical graph identities and statements remained unchanged; runtime pin lookup became ineligible before and after reopen. Unauthorized withdrawal and equivalent-receipt withdrawal were rejected. Historical publication, confirmation and withdrawal decisions survived reopen, including authorized Registry READ. Exact submission replay and equivalent requalification did not reactivate membership. [Log](evidence/ar-7-2/ar72-native-withdraw-packaged-final.log), SHA-256 `ec32894d6d2bf72c2077002b4951cf95ef48e30d098c5af90c853bb01fde2194`. Original registration `8318c5df-6019-4482-bd1b-b4bc1a35818b`, equivalent `228b9ac5-8565-488f-b381-ad6abd66626b`, publication `6772c26b-5b41-45b0-90dd-77775c9404bc`, withdrawal `f697bc80-f36a-4ae8-87a2-481fb1aa203d`. |
| Semantic admission, current dependencies and history | PASS | Packaged withdrawal exercised current ontology, SHACL candidate validation, exact graph membership, external dependency scanning, Discovery and Describe; the focused Registry test retained invalid dependency removal coverage. Separate RDF, OWL and shape resource qualification is NOT_APPLICABLE because semantic resources did not change. |
| Independent critical-change review | PASS | Independent read-only review found two material defects: removing a multi-offering publication could retire siblings, and the withdrawal qualification was not bound to the exact original confirmation and publication decision. The code now rejects the multi-offering case and verifies both evidence IDs. Review also requested authorized Registry READ and canonical graph identity/content assertions. Final independent follow-up found no remaining material defect. `git diff --check` passed. |
| Complete reactor and full AR.7.2 qualification | NOT_RUN | Outside this focused execution. Acquired-origin withdrawal, Native successors and subsequent registration remain unqualified. |

This focused Native withdrawal result is **PASS** with the multi-offering
limitation above. Checkpoint 4 as a whole remains **NOT PASS**. AR.7 and AR.7.2
remain **IN PROGRESS**. No complete reactor, acquired-origin withdrawal,
physical Git index verification, staging, commit or push was performed.

## Focused unified acquired publication withdrawal — OpenAPI, MCP and A2A

This subsequent AR.7.2 increment retains the accepted Native result above. The
same Registry, Persistence, Security and Discovery components now use the
original technical receipt, confirmation, publication decision and immutable
compiled publication evidence to retire the complete selected acquired
publication. The caller confirms the full member set; the journal checks it
against the trusted compiled subjects and current definitions within a writer
transaction. Reused confirmation receipts cannot withdraw the original.
Source-scoped Discovery checks each generated subject's effective active
membership and original publication provenance. The writer rejects a member
still required by another active original publication, current graph
dependencies and invalid semantic candidates. Historical receipts, source
documents, confirmations and definition graphs remain immutable. The existing
intent-based imported withdrawal and Native single-offering path remain intact.

The first packaged attempts exposed the missing source-grant authorization and
the technical-receipt-versus-intent boundary; later attempts exposed an
out-of-transaction receipt read and two unsupported assumptions about generated
binding types. Each was corrected before the final runs. Those failed logs are
retained as diagnostic evidence, not acceptance results.

| Check | State | Evidence and limit |
| --- | --- | --- |
| Native withdrawal | PASS | The maintainer accepted the earlier focused Native result above within its single-offering boundary. No new Native withdrawal run is claimed for this increment. Native material successors and exact Native multi-offering withdrawal remain outstanding. |
| OpenAPI acquired withdrawal | PASS | Sequential Batch E packaged run registered and confirmed the original, reused its confirmation for an independent equivalent receipt, retired 22 trusted members, rejected unauthorized and equivalent-receipt withdrawal, excluded Discovery and Describe after reopen and replay, made the runtime pin ineligible, preserved authorized history and left unrelated offerings and canonical definitions unchanged. [Log](evidence/ar-7-2/ar72-acquired-withdraw-packaged-final6.log), SHA-256 `f7ea8646405a394416971c75aebf199e3d14c8921645aa0dd23c5490835faee9`. |
| MCP acquired withdrawal | PASS | The same final Batch E run exercised the same checks sequentially after OpenAPI and retired its 22 trusted members. [Log](evidence/ar-7-2/ar72-acquired-withdraw-packaged-final6.log), same SHA-256. |
| A2A acquired withdrawal | PASS | The same final Batch E run exercised the same checks sequentially after MCP and retired its 22 trusted members. [Log](evidence/ar-7-2/ar72-acquired-withdraw-packaged-final6.log), same SHA-256. |
| Multi-offering acquired publication | PASS | A separate packaged OpenAPI fixture published two offerings in one original confirmation. A partial member request was rejected; the authorized aggregate request retired all 44 compiled members. Reopened Discovery excluded both offerings and retained the unrelated Native offering. [Log](evidence/ar-7-2/ar72-acquired-withdraw-multioffering-final.log), SHA-256 `4c4fc36ea21274af2200337e6110c54ec16fdea19b79d83bef36dcba364d2676`. This does not qualify exact per-offering withdrawal of a multi-offering publication. |
| Independent-revision active history | PASS | Packaged Batch B on the final production artifacts admitted technical successors for OpenAPI, MCP and A2A while predecessors remained active, then published distinct semantic meanings without removing the unrelated offerings or canonical concepts. [Log](evidence/ar-7-2/ar72-acquired-withdraw-active-history.log), SHA-256 `bf9ee66fcbd309ef9872057a856700db54ad4d2339017a7eff5a8e8f7d11b403`. This is not a partial shared-definition retirement fixture. |
| Focused Java build and Registry regression | PASS | Explicit Temurin 27.0.1.0.2; `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`. All 21 Registry tests passed. [Log](evidence/ar-7-2/ar72-acquired-withdraw-focused-final6.log), SHA-256 `fb2909299d230d123dacb2cacad0d8ce6b34d31f21afdd71ce089113ec700f82`. |
| Focused Persistence regression | PASS | Explicit Temurin 27.0.1.0.2; `mvn -o -B -pl libraries/karabakom-persistence -am '-Dtest=StoreTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`. All 59 Store tests passed. [Log](evidence/ar-7-2/ar72-acquired-withdraw-persistence-final.log), SHA-256 `02975e03ed04d1fb079107450f6c60320d52dd2c9cf4d29d2de459d3f381a6fe`. |
| Semantic admission, current dependencies and history | PASS | Packaged retirement exercised the installed ontology and semantic candidate validation, current membership, Discovery, Describe and persisted history. Separate RDF, OWL and SHACL resource qualification is NOT_APPLICABLE because no semantic artifact changed. A dedicated partial independent-revision and shared-definition rejection fixture was not run; the code fails closed and independent review found no material defect in those guards. |
| Independent critical-change review | PASS | Independent read-only review found the initial partial-history and shared-publication risks, then the out-of-transaction receipt read. The corrections were reviewed on the final diff with no remaining material finding; `git diff --check` passed. |
| Complete reactor and full AR.7.2 qualification | NOT_RUN | The maintainer excluded the complete reactor from this focused increment. Native material successor, exact Native multi-offering withdrawal and subsequent registration qualification remain outstanding. |

The focused acquired aggregate withdrawal disposition is **PASS** for OpenAPI,
MCP and A2A within the packaged boundary above. This does not accept AR.7.2 as
a whole. AR.7 and AR.7.2 remain **IN PROGRESS**. Checkpoint 6, AR.8 and AR.9
were not begun. No physical Git index verification, staging, commit or push was
performed.

## Focused Native successor revision qualification

This increment exercised Batch A then Batch B in one disposable four-origin
installation with the existing Native SDK, Registry, semantic compiler, canonical
catalog, Persistence and governed publication. The shared packaged command was
`$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'; $env:AR72_BATCH='N'; python -X utf8 tests/packaging/verify-four-origin-canonical.py`.
It exited zero using explicitly selected Temurin 27.0.1.0.2. [Final execution
log](evidence/ar-7-2/ar72-native-successors-final.log), SHA-256
`4cf8d8e003b53ff8c529e5f44d57e1eefc0aa1bc967c64e529f680a50acf76ca`.
The first development submission used the resource revision as the submission
protocol version and was rejected as `UNSUPPORTED_VERSION`; the fixture was
corrected to use protocol version `1`. A later packet reused a published
canonicalized resource identity and was rejected as
`IMMUTABLE_REVISION_CONFLICT`; the final packet gives changed resource
definitions new identities while retaining their version lineage. A third
development run published both revisions, but its final assertion queried the
original meaning for the Archive offering. The final run checks each meaning
through its own Discovery query. These development results do not replace the
final passing evidence.

| Batch | State | Executable observation |
| --- | --- | --- |
| A — Native technical successor | PASS | A new Native packet changed versioned offering, contract, interface, specification, binding, operation and endpoint evidence. Automatic qualification produced a new qualification ID and digest, with all three canonical targets equal to the original. Before confirmation Discovery was unchanged. The previous qualification and digest were rejected; a new independent reviewer confirmation produced a new confirmation and governed publication decision. Discovery then contained the original and technical successor Native offerings plus the unchanged OpenAPI, MCP and A2A offerings. The original publication decision and all original Native and canonical definition graph statements remained identical. |
| B — Native semantic successor | PASS | A further Native packet described record archiving rather than work coordination. Automatic qualification associated its capability target with the separately stewarded `ArchiveInternalWork` canonical meaning, retained the existing input and output meanings and did not retain the Orchestrate capability target. Its qualification and digest were new, and the immediately preceding technical revision's confirmation evidence was rejected. Before fresh independent confirmation neither Discovery query changed. Governed publication added one Archive offering; Orchestrate Discovery still returned its original and technical successor Native revisions and all unrelated offerings. The catalog contained exactly three canonical definitions, with original and technical successor Native definition statements and original canonical statements unchanged. |
| Production correction and independent critical-change review | NOT_APPLICABLE | No production source, ontology, build configuration or persisted format changed. The complete task fixture diff was self-reviewed; `git diff --check` passed. No independent review of a production modification was required. |
| Complete reactor and full AR.7.2 qualification | NOT_RUN | The maintainer explicitly excluded the complete reactor from this increment. This focused result does not accept AR.7.2 as a whole. |

The new fixture uses the existing shared packaged harness and provisions grants
and registration assignments for only its Native successor resources. It does
not alter the previously accepted acquired-origin withdrawal batches. The
semantic check covers installed admission, canonical association, history and
Discovery, not a separate RDF/OWL/SHACL resource qualification because no
semantic artifact changed. AR.7 and AR.7.2 remain **IN PROGRESS**. Multi-offering
withdrawal remediation, subsequent registration qualification, Checkpoint 6,
AR.8 and AR.9 were not begun.

## Focused qualified Native aggregate withdrawal

This increment starts from `be86ea5` with an empty working tree and staged inventory. It
extends the existing confirmed-member withdrawal operation and TDB2 writer transaction to
qualified Native publications. The original Native packet, qualification, independent
confirmation, exact publication effect and active definitions must agree. The Registry
checks the caller's original resource jurisdiction before revealing membership, accepts
mapped grants only for compiler-added meaning subjects, and rechecks the full grant in
the writer transaction. The writer rejects incomplete and overbroad member sets and
current dependencies. Immutable graphs, canonical concepts, publication and confirmation
receipts, and the separate withdrawal event remain retained. No selective withdrawal
operation or new withdrawal subsystem was added.

All commands below explicitly selected Temurin 27.0.1.0.2. The shared packaged command
was `$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'; $env:AR72_BATCH='G'; python -X utf8 tests/packaging/verify-four-origin-canonical.py`.
Its disposable installation submitted one Native packet with two offerings, obtained
private qualification and independent confirmation, and published both. An unrelated
OpenAPI publication was active before withdrawal. The final run exited zero.

| Check | State | Final evidence and limits |
| --- | --- | --- |
| Native aggregate packaged qualification | PASS | [Final packaged log](evidence/ar-7-2/ar72-native-aggregate-packaged.log), SHA-256 `e88aeb88ce7425923270e41b7f7b92bb8d2bff8c34b180adf3026fd8e9183d23`. The original Native registration `5fda267d-684f-4465-a8c6-e746609b30b8` published two offerings and 44 trusted members. The authorized aggregate event `18e7f87f-7ce8-4908-a853-2f7ae3e89122` retired both. Discovery and Describe excluded both after reopen; the unrelated OpenAPI offering and its shared canonical meanings remained available. Unauthorized, incomplete and overbroad requests were rejected. Exact immutable Native definitions, canonical statements, publication `ce31b5db-37fd-4f81-9df0-ca3d4640dda4`, confirmation and withdrawal history were checked after reopen. A later historical packet submission did not restore membership. |
| Focused Registry regression and artifacts | PASS | `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`: 21 tests, zero failures, errors or skips; all selected modules built. [Build log](evidence/ar-7-2/ar72-native-aggregate-build.log), SHA-256 `a3af98e27e7095c5034d24b7abe88a279f2031c8c2d15e0258547836a70128a2`. |
| Persistence regression | PASS | `mvn -o -B -pl libraries/karabakom-persistence -am '-Dtest=StoreTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`: 59 tests, zero failures, errors or skips. [Log](evidence/ar-7-2/ar72-native-aggregate-store.log), SHA-256 `1c28a71cb0fe9fcb5cbea38d35629622775acd53f4ef904c5051a68064f70c09`. |
| Acquired aggregate regression | PASS | The shared persistence path changed, so the accepted OpenAPI aggregate fixture was rerun on final artifacts with `AR72_BATCH=F`. It published and withdrew two offerings and 44 members. [Log](evidence/ar-7-2/ar72-native-aggregate-acquired-regression.log), SHA-256 `d7e7c96f9d4a40adc347228fd64e15387eeffdffd9299f151c7761dd3140beaf4`. Earlier accepted acquired evidence remains preserved. |
| Semantic meaning and history | PASS for this boundary | The packaged run used the installed ontology and qualified canonical association, compared canonical statements, retained immutable definitions, and checked Discovery and Describe after reopen. No ontology or shape resource changed, so separate RDF, OWL and SHACL artifact checks are NOT_APPLICABLE. The unrelated active OpenAPI publication and its canonical concepts remained intact. The same `finishWithdrawal` external-reference guard is exercised by the final `RegistryTest` active-successor dependency case. A separate qualified publication directly referencing a removable Native definition was not constructed in this increment. |
| Independent critical-change review | PASS, scoped static review | A separate read-only reviewer found two material authorization issues: membership was read before caller jurisdiction, and the initial generated-resource map could alias a provider-supplied subject. Both were corrected. Follow-up review found no remaining material defect and requested persisted-history assertions after reopen; those were added and passed in the final packaged run. Static review is not exhaustive runtime proof. `git diff --check` passed. |
| Complete reactor and subsequent checkpoints | NOT_RUN | Explicitly excluded from this focused increment. Selective withdrawal, further registration qualification and Checkpoint 6 were not begun. |

The focused Native aggregate withdrawal result is **PASS** within this boundary. AR.7
and AR.7.2 remain **IN PROGRESS**. No physical Git index verification, staging, commit,
push or branch switch was performed.

## Focused registration after governed withdrawal

This increment preserves the accepted withdrawal results above. Batch H of the
shared packaged harness starts with four published origins, obtains an independent
equivalent receipt for each, then processes Native, OpenAPI, MCP and A2A in that
order. For each origin it withdraws the original publication, checks historical
replay and authorization isolation, submits a deliberate changed technical
declaration, automatically qualifies it, rejects the predecessor qualification
and digest for confirmation, obtains a fresh independent human confirmation,
and publishes through the existing application publisher. Successor intake uses
the authenticated packaged HTTPS listener, which invokes current qualification;
the A2A supplement uses its authenticated HTTP route and automatically
requalifies. The new offering is
distinct from the withdrawn technical offering and cites the same three
canonical meanings. The original offering remains withdrawn; an unchanged
provider restart does not create this successor.

| Check | State | Evidence and limit |
| --- | --- | --- |
| Native subsequent registration | PASS | Batch H uses a complete new SDK Native technical identity set after single-offering withdrawal. Separate Batch I starts from the accepted two-offering Native aggregate fixture, withdraws all 44 members and registers a new two-offering Native packet with fresh technical identities. Both offerings are automatically qualified, freshly confirmed, discoverable, describable and runtime eligible after reopen; both original offerings remain inactive. [Aggregate follow-up log](evidence/ar-7-2/ar72-reactivation-native-aggregate.log), SHA-256 `cb19dd6ab3b189fca7a1d91b8e99b1c5133e38582b94d2a5b9c9a981ec7981fb`. |
| OpenAPI subsequent registration | PASS | Batch H changes the declared document version and endpoint, obtains a new acquired receipt and publication, and retains the original OpenAPI withdrawal evidence. |
| MCP subsequent registration | PASS | Batch H changes the tool description, obtains a new acquired receipt and publication, and retains the original MCP withdrawal evidence. |
| A2A subsequent registration | PASS | Batch H changes the card version and description, retains a separate authorized supplement, obtains a new acquired receipt and publication, and retains the original A2A withdrawal evidence. |
| Common history, semantics, consumers and restart | PASS | Each origin rejects the predecessor qualification and digest, has no inherited confirmation before review, and receives distinct confirmation and publication IDs. The packaged client checks canonical definitions, unrelated active offerings, Discovery, Describe and runtime eligibility. Reopened TDB2 retains the old publication and withdrawal event with no active old members and the new publication and confirmation. Batch A's unchanged restart and equivalent-registration checks, Batch C's Native withdrawal checks, and Batch E's acquired withdrawal checks run in the same disposable installation. |
| Production change | NOT_APPLICABLE | No production source, ontology, persisted format or public contract changed. The fixture diff received author review. |
| Independent critical-change review | NOT_RUN | No independent reviewer was available for this focused qualification increment. The author review is not counted as independent evidence. |
| Complete reactor and Checkpoint 6 | NOT_RUN | Explicitly excluded by the maintainer. Selective withdrawal remains outside this increment pending a separate decision. AR.7 and AR.7.2 remain IN PROGRESS. |

The final Batch H and Batch I commands explicitly select Temurin 27.0.1.0.2 and run
`$env:AR72_BATCH='H'; python -X utf8 tests/packaging/verify-four-origin-canonical.py`
and the same command with `AR72_BATCH='I'` against the affected packaged artifacts.
Both exited zero. Batch H: [packaged log](evidence/ar-7-2/ar72-reactivation-packaged-final.log),
SHA-256 `d34fb44d4e07b719159ef21268305200b6c6cad08fde1dca27fa872926da77e0`.
The focused Temurin 27 `mvn -o -B -q -pl libraries/karabakom-server -am
'-Dtest=RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package` run
exited zero with 21 Registry tests and no failures, errors or skips:
[build log](evidence/ar-7-2/ar72-reactivation-build.log), SHA-256
`196e67dde00c8133c31f568e2a817bafc0bd9b018eb25192939567a22606cea4`.
Failed fixture iterations exposed a Batch A
inactive-membership setup conflict, an immutable revision collision from
identical Native resubmission, and an inactive Native definition cited by a
partial successor. The final declaration uses independent technical identities
while retaining canonical semantic identity. These development failures do not
replace the final run. No staging, commit, push or physical Git index
verification was performed.

## Remaining Checkpoint 4 focused qualification

This increment used explicitly selected Temurin 27.0.1.0.2 and the existing packaged
four-origin driver. The entry working tree was empty. No production source, ontology,
persisted format or public contract changed. All earlier accepted implementation and
evidence remain preserved. Checkpoint 4 is **NOT PASS**: the dedicated shared-definition
dependency scenario across independently active publications remains outstanding.
AR.7 and AR.7.2 remain **IN PROGRESS**. Selective withdrawal, the complete reactor,
Checkpoint 6, AR.8 and AR.9 were not run or implemented.

| Check | State | Executable evidence and limit |
| --- | --- | --- |
| Independent review of subsequent registration fixtures | PASS for review; findings corrected | A separate read-only reviewer examined Batch H/I and found three gaps: old digest rejection was conflated with old qualification ID, old offering identities were not asserted absent, and positive source-scoped successor Discovery, Describe and membership were missing. The fixture now checks each separately. `AR72_BATCH=H; python -X utf8 tests/packaging/verify-four-origin-canonical.py` exited zero for all four origins. [Batch H log](evidence/ar-7-2/ar72-checkpoint4-h-final.log), SHA-256 `014cc5479b042a1b1ba2e3b6b26f84ebeea82f5a2f7aed1db3a57e2b3ff96043`. The reviewer also identified missing runtime and unrelated Describe checks in the new aggregate fixture; these were corrected before its final runs. |
| MCP two-offering aggregate withdrawal | PASS | `AR72_BATCH=J` published two MCP offerings with 44 compiled members. Incomplete withdrawal was rejected with unchanged snapshot, active membership and runtime eligibility. Complete withdrawal retired both. After reopen, source-scoped Discovery and Describe excluded them, runtime pins were ineligible, the source index was empty, publication and withdrawal history persisted, and unrelated Native Describe remained available. [Final packaged log](evidence/ar-7-2/ar72-checkpoint4-mcp-aggregate-final.log), SHA-256 `7dbe6090380062477cecdfe1276306cb40bd3cbcc5f32f793d898796a599dda5`. |
| A2A two-offering aggregate withdrawal | PASS | `AR72_BATCH=K` ran the same final assertions after two authorized skill supplements. The first supplement's intermediate `EXCEPTION_TRIAGE` preceded the second supplement's confirmable qualification. Complete publication contained 44 members. [Final packaged log](evidence/ar-7-2/ar72-checkpoint4-a2a-aggregate-final2.log), SHA-256 `c597b792db2d15bae6593c83d208127cf8ce3dad84e3838edb5f7894943926f7`. An initial fixture attempt failed because the provider treated intermediate triage as final; it was corrected and rerun. |
| Existing successor dependency regression | PASS for existing scope | `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistryTest#fourthProviderAndOfferingWithdrawalPreserveExactHistory' '-Dsurefire.failIfNoSpecifiedTests=false' test` passed one test after adding exact `REQUIRED_CURRENT_DEPENDENCY`, unchanged snapshot, active graph and publication-decision assertions at the rejected withdrawal. It rejects withdrawal of a predecessor offering cited by its active successor, then permits withdrawal after retiring that successor. [Final focused log](evidence/ar-7-2/ar72-checkpoint4-dependency-final2.log), SHA-256 `b8c8f7ffe2140aca1b5411da76e71728f6729b6b3d19c51f3717bf3b175d9251`. The first strengthened fixture attempt incorrectly used the acquired-publication member API for legacy Native publications; it failed, was corrected to compare the active snapshot and decisions, and was rerun. Independent review confirmed this case does not construct a sibling publication sharing a removable definition. |
| Dedicated shared-definition dependency protection across independent active publications and successor revisions | NOT_RUN | No dedicated fixture yet creates both an independent active publication and a successor revision with a current reference to a definition proposed for withdrawal. The existing successor test and incomplete-set rejection do not prove this combined guard or its transactional effect on unrelated active offerings. This remains mandatory for Checkpoint 4. |
| RDF, OWL and SHACL artifact validation | NOT_APPLICABLE | No semantic artifact changed. Packaged checks exercised the installed semantic composition and current admission and discovery decisions. |
| Complete reactor and later checkpoints | NOT_RUN | Excluded by the maintainer. The previous reactor result above is preserved as historical evidence, not claimed as a fresh run for this fixture delta. |

The new fixture uses disposable packet and policy data and the existing
`withdrawImported` operation. The final MCP and A2A commands both exited zero;
`git diff --check` passed. No physical Git index verification, staging, commit or
push was performed.

## Final Checkpoint 4 requirements decision

The maintainer accepts the completed four-origin subsequent registration and
multi-offering aggregate withdrawal qualification recorded above. Selective
withdrawal is deferred to the post-first-release roadmap and is **not** a
Checkpoint 4 acceptance requirement. The sole remaining Checkpoint 4
qualification requirement is shared-definition dependency protection across
independently active qualified publications and successor revisions, including
transactional rejection, unaffected Discovery, Describe and runtime eligibility,
governed dependent withdrawal, successful original withdrawal, and persisted
history after reopen. This decision supersedes earlier statements in this record
that listed selective withdrawal as a Checkpoint 4 blocker. It does not authorize
Checkpoint 5 or any later checkpoint.

## Final shared-definition protection qualification

Batch L of the existing packaged driver used a disposable installation and the
governed Native lifecycle. The original, independent second publication and
successor each received a distinct qualified receipt, independent human
confirmation and publication. The second and successor contract revisions each
cite the original's exact `contract1` definition through the supported
`core:supersedesVersion` relation; the successor offering also supersedes the
second offering. Their owned subject sets are disjoint from the original's.
The compiled qualification evidence, not just the submitted packet, was checked
for both exact contract references. No canonical concept, equivalent receipt,
synthetic graph injection or weakened admission or ownership rule substitutes
for the shared technical definition.

The first fixture attempt redirected the offering to an older contract and
failed semantic admission. The corrected legal version relation qualified, but
the production writer returned `PLAN_MISMATCH` when retiring a dependent
publication: it treated referenced version targets as owned publication
subjects. The focused correction uses asserted subjects for active membership,
publication ownership and aggregate removal. It retains reference targets for
admission and checks their active graph and original provenance when assessing
a publication effect. The existing writer transaction still checks surviving
graph references and validates the resulting candidate. Independent review
found no material security or persistence defect in this correction.

| Check | State | Final evidence and scope |
| --- | --- | --- |
| Shared-definition dependency rejection and transactional preservation | PASS | `AR72_BATCH=L; python -X utf8 tests/packaging/verify-four-origin-canonical.py` on explicitly selected Temurin 27.0.1.0.2 exited zero. Authorized aggregate withdrawal of the original returned exact `REQUIRED_CURRENT_DEPENDENCY` while both dependent publications were active. The semantic head, active graphs, exact publication and confirmation IDs, complete recent decision-ID sets, owned membership, exact Discovery offering set, Describe and runtime eligibility were unchanged. [Final packaged log](evidence/ar-7-2/ar72-shared-definition-final.log), SHA-256 `7b26a2724059e5c4a04588d0310cc079e7443b7f369594d738d4f8675138c288`. |
| Governed dependency retirement and persisted history | PASS | The same Batch L run withdrew the successor, then the independent second publication, then the original through production `withdrawImported`; all three returned `WITHDRAWN`. Reopened TDB2 had no active members for those receipts and retained their exact publication, qualification, confirmation, packet and withdrawal evidence. Captured immutable definition statements matched after reopen. Discovery excluded the retired offerings. Same packaged log and digest. |
| Focused production regression and packaged artifacts | PASS | `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=StoreTest,RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package` with explicitly selected Temurin 27.0.1.0.2 succeeded: 59 Store tests and 21 Registry tests, zero failures, errors or skips; Maven 1:39. Batch L then ran against these rebuilt artifacts. [Focused build log](evidence/ar-7-2/ar72-shared-definition-focused-final-build.log), SHA-256 `a58895017e9ceb705f70a1b9713f7fe960bb4f5d10191103bd5c156821233836`. The final source comment explaining ownership was added after compilation and does not change executable input. |
| Semantic scope | PASS for this boundary | The packaged run exercised the installed ontology and automatic Native qualification, exact version-reference meaning, named-graph membership, current dependency protection and Discovery/Describe after a writer transaction and reopen. Separate RDF, OWL and SHACL artifact checks are NOT_APPLICABLE because no ontology or shape resource changed. |
| Independent critical-change review | PASS | A separate read-only reviewer examined the fixture, supported Core version relation, production writer correction, security and persistence consequences, final diff and successful final log. Earlier review findings about ambiguous owned subjects, exact dependency proof, complete event history and immutable reopen evidence were corrected. The reviewer found no remaining material Checkpoint 4 gap. |
| Complete reactor and later checkpoints | NOT_RUN | The maintainer excluded the complete reactor and did not authorize Checkpoint 5 or later work. No fresh full-reactor claim is made for this increment. |

**Definitive Checkpoint 4 recommendation: PASS.** This supersedes earlier
Checkpoint 4 NOT PASS dispositions in this historical record. It does not
declare AR.7.2 or any later checkpoint accepted. Selective withdrawal remains
deferred by maintainer decision. No physical Git index verification, staging,
commit, push or branch switch was performed.

## Checkpoint 4 definitive closure — Native single-offering ownership

The maintainer accepted Batch L's focused shared-definition qualification and
deferred selective multi-offering withdrawal to the post-first-release roadmap.
Final source inspection found that qualified Native single-offering withdrawal
still used `definitionScope(compiled)` to collect removal members. That helper
includes version-reference targets, which are dependencies owned by another
publication. The writer now uses `definedSubjects(compiled)`, as qualified
aggregate withdrawal already does. Reference targets remain checked by the
publication-effect and current-dependency guards.

| Check | State | Evidence and scope |
| --- | --- | --- |
| Focused Java 27 build and regression | PASS | Explicit Temurin 27.0.1.0.2; `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=StoreTest,RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`. StoreTest: 59; RegistryTest: 21; zero failures, errors or skips. [Log](evidence/ar-7-2/ar72-cp4-native-single-build.log), SHA-256 `ed1c8ea626d04d322528c4b0a034d64c8eb917898da9f8c88eced8b4af62f5f2`. |
| Native single-offering shared-definition withdrawal | PASS | `AR72_BATCH=L; python -X utf8 tests/packaging/verify-four-origin-canonical.py` on those artifacts and Temurin 27. The original withdrawal was rejected with active dependents. Production `withdraw` then retired the successor without retiring the original's `contract1` or the independent second publication's owned members. Discovery then returned exactly the original and second offerings. The second and original were subsequently withdrawn in order. Existing Batch L history, Discovery and reopen checks passed. [Final log](evidence/ar-7-2/ar72-cp4-native-single-batch-l-final.log), SHA-256 `86e6da2efb4e0124c398d9f3b34484d1e37b31b1fd7ac2e5823d4decb179f521`. The earlier successful run without the immediate Discovery assertion remains retained in [its log](evidence/ar-7-2/ar72-cp4-native-single-batch-l.log). |
| Independent critical-change review | PASS | Separate read-only reviewer traced the public Native withdrawal to the writer, ownership and dependency guards, and reviewed the final Batch L Discovery assertion. No material defect found. This is static review; the packaged execution supplies runtime evidence. The Discovery assertion observes source-index behavior through the public result, not index internals. |
| Prior Checkpoint 4 campaign | REUSED | The accepted Batch L and preceding Checkpoint 4 evidence above remains applicable to unchanged paths. The focused run replaced only the affected Native single-offering withdrawal evidence; the complete campaign was not repeated. |

**Definitive Checkpoint 4 disposition: PASS.** AR.7.2 remains in progress for
Checkpoint 5 and later authorized qualification. No complete reactor was run.

## Checkpoint 5 continuation — security and governance delta

This continuation selected Temurin 27.0.1.0.2 explicitly and did not repeat
the complete Checkpoint 4 campaign. The final Checkpoint 4 build also ran all
21 `RegistryTest` cases, including the Native independent human confirmation,
governed application publication, policy and provider recheck, and withdrawal
history cases. A separate `mvn -o -B -pl libraries/karabakom-security -am
'-Dtest=ResourceServerTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`
passed all 33 Security tests with zero failures, errors or skips. [Security
log](evidence/ar-7-2/ar72-cp5-security-focused.log), SHA-256
`4f3ff4488bea914b8e17464eb1b4fa955c1f5481e3592d582deb0ef32e018d60`.

| Requirement | State | Evidence and remaining boundary |
| --- | --- | --- |
| Provider and source ownership isolation | REUSED for prior focused cases | Checkpoint 1 source-grant OpenAPI publication and unissued-resource rejection, earlier four-origin source-scoped consumers, and the fresh Security suite retain their stated scopes. A complete adversarial cross-provider, cross-source shared-installation matrix is NOT_RUN. |
| Unauthorized publication rejection; human reviewer and application publisher separation | PASS for focused regression | Fresh Registry and Security suites above exercise rejected machine or related reviewers, exact grants, and independent publisher authority. The earlier packaged four-origin confirmation checks remain REUSED for unchanged paths. |
| Policy-change invalidation and reviewer authority revocation | PASS for focused Registry behavior | Fresh `RegistryTest#nativeHttpAdmissionReachesDurablePendingConfirmation` includes a live reviewer-grant change and eligibility rejection; `RegistryTest#restartRechecksProviderAndPolicyBeforePublication` also ran. A genuine policy change across the shared four-origin packaged installation remains NOT_RUN. |
| Stale catalog and contract dependency revalidation | NOT_RUN for Checkpoint 5 packaged boundary | The fresh Registry suite covers its own fixture, and Batch L covers current version-reference dependency at withdrawal. No new shared-installation test changes a catalog or contract dependency after qualification and checks confirmation, publication and eligibility decisions. |
| Source-index consistency after withdrawal and successor publication | PASS for Native withdrawal through Discovery; REUSED for earlier successor cases | Final Batch L observes exactly two surviving Native offerings immediately after single-offering successor withdrawal, then none after complete retirement and reopen. Earlier Batch H and MCP aggregate results retain their stated source-scoped boundaries. Direct index-internal comparison and a new combined successor-publication run are NOT_RUN. |
| Audit completeness and immutable governance evidence | PASS for Batch L publication history; NOT_RUN for complete governance audit | Final Batch L checks exact publication, qualification, confirmation, packet and withdrawal evidence after reopen. Fresh Security suite includes audit redaction. A complete event and authorization-decision audit across policy change, denial, revocation and successor publication is NOT_RUN. |

**Checkpoint 5 disposition: NOT PASS.** The outstanding shared-installation
policy, dependency, isolation and complete audit scenarios above require focused
qualification before this checkpoint can close. The planned final repository and
dead-code cleanup checkpoint remains before Full Qualification. Checkpoint 6,
AR.8 and AR.9 were not begun.

## Checkpoint 5 continuation — packaged policy and catalog probes (2026-12-12)

The entry tree at `9a0a39107ab4bfcfbc2034019fccf91f459b99bb` was clean on
`main`. No production, semantic artifact or build configuration changed, so the
definitively accepted Checkpoint 4 evidence above remains intact. These probes
used the existing disposable four-origin packaged fixture and explicitly selected
Temurin 27.0.1.0.2. The complete reactor was not run. Failed fixture iterations
are retained in `ar72-cp5-batch-a-attempt.log`,
`ar72-cp5-batch-a-attempt-2.log`, `ar72-cp5-batch-b-attempt.log` and
`ar72-cp5-batch-b-attempt-2.log`. The earlier A logs include fixture assertions
about publication visibility after shared reviewer revocation and after a global
provider policy change. The earlier B logs show that an unrelated catalog
addition validly permitted reassessment and that a competing label lacked the
required affirmative semantic evidence. An initial Java fixture compile error
was corrected before the successful packaged runs.

| Batch | State | Executable evidence and remaining requirement |
| --- | --- | --- |
| A — policy and authority | FAIL | `AR72_BATCH=CP5A; python -X utf8 tests/packaging/verify-four-origin-canonical.py` exited zero on the focused fixture. Four origins obtained positive governed publications before the policy change. A changed Native grant denied Native submit authority; an OpenAPI pending receipt's old qualification was rejected as `QUALIFICATION_STALE`, and OpenAPI obtained a distinct fresh qualification. Reviewer grant revocation then denied confirmation and left confirmation/publication absent. [Log](evidence/ar-7-2/ar72-cp5-batch-a-attempt-3.log), SHA-256 `3f67ffd1dfed7c925a2b0b1dcea3cfca6bfb1bef7db206ab1d8e56f41b5bac1b`. The revoked provider was not the pending receipt's provider. Unaffected published offerings were not shown to remain visible: the existing global registry policy identity makes their old qualifications ineligible after a provider grant change. A full policy activation/revocation audit witness and post-restoration positive confirmation are also missing from this batch. The independent review rejected a Batch A PASS claim. |
| B — stale dependencies | NOT_RUN | Exploratory `AR72_BATCH=CP5B` first repeated the focused A probe, then revised the canonical capability definition after a fresh OpenAPI qualification. The old qualification could not confirm; reassessment produced a distinct qualification and fresh human confirmation published the receipt. [Log](evidence/ar-7-2/ar72-cp5-batch-b-attempt-3.log), SHA-256 `8180406648badc9c042c57455891cc3c02f814a90d52e38885bcdd5d9150760f`. This is a PASS for the canonical revision slice only. A technical contract dependency mutation after qualification, its publication rejection/reassessment, and preservation of unaffected publications are NOT_RUN. The Batch B probe is not a sequential-batch acceptance because A remains open. |
| C — provider and source isolation | NOT_RUN | Sequential gate did not pass A or B. Existing Checkpoint 4 source-scoped evidence retains its accepted scope. |
| D — source index and audit | NOT_RUN | Sequential gate did not pass A or B. Existing Checkpoint 4 successor/withdrawal and focused Security redaction evidence retain their accepted scopes. Complete historical governance and security audit evidence is not established by this probe. |

Independent read-only critical-change review traced current qualification,
transactional publication rechecks and source-index filtering, and found no
concrete production defect on static inspection. Its review of the new fixture
identified the Batch A/B coverage gaps above. Security authorization events
are delivered to the configured redacted SLF4J audit sink; journal history
holds governance transitions. These evidence channels need separate captured
checks for Batch D. `git diff --check` passed for the fixture change; no staging,
commit, push or physical Git index verification occurred.

**Checkpoint 5 disposition: NOT PASS.** Batch A must establish the pending
provider's authority change and unrelated publication behavior before the
sequential campaign can accept B, C or D. Checkpoint 6, AR.8 and AR.9 were not
begun. Checkpoint 10 remains reserved for dead-code elimination and repository
cleanup; Checkpoint 11 remains Final Full Qualification.

## Checkpoint 5 Batch A — scoped policy invalidation continuation (2026-12-12)

The entry working tree was clean. This continuation changed Security policy
identity construction, Registry qualification and eligibility revalidation,
runtime pin eligibility in the shared server, the CP5A packaged fixture and the
current Registry contract. It explicitly selected Temurin 27.0.1.0.2. No
staging, commit, push, physical Git index verification, complete reactor or
Checkpoint 4 rerun occurred. Batches B, C and D were not begun.
The first focused build failed one Registry assertion that still expected the
old global digest; the assertion was corrected and the final run passed. The
interrupted audit-change rehearsal was superseded by the final build. Failed
fixture runs exposed malformed OpenAPI path structure and a changed operation
name that lost the established semantic match; both were corrected before the
final packaged run. Their attempt logs remain in the workspace.

New qualifications bind the submitting provider's grant and assignments and
shared application authorities, issuer, audience, automatic rule, validator and
limits. Live provider and reviewer checks remain required at confirmation,
publication and eligibility. Shared server runtime pins now consult the same
Registry publication eligibility as Discovery. Historical qualification and
confirmation records are never rewritten. A stored qualification with the old
global identity remains valid only while the whole old identity still equals
the active global identity. After any policy change it fails closed: the old
digest contains no component facts that could prove an edit was unrelated.

| Check | State | Evidence |
| --- | --- | --- |
| Four-origin scoped policy, exact Discovery offering set, Describe and runtime eligibility, pending provider and reviewer denial, restoration, global application policy invalidation and reopen | PASS for newly scoped publications | `AR72_BATCH=CP5A; python -X utf8 tests/packaging/verify-four-origin-canonical.py` exited zero. Native, OpenAPI, MCP and A2A were independently published. Revoking the actual pending OpenAPI provider left exactly Native, MCP and A2A eligible. After restoration, the pending qualification matched the current identity and independent confirmation published a distinct offering; the byte-identical policy safely reused its original qualification ID. Revoking the relevant reviewer first blocked pending confirmation, then removed both reviewer-dependent OpenAPI offerings while the other three remained eligible. A shared application-assessor change removed all offerings; restoration recovered the five. Reopen preserved exact qualification evidence, confirmation and publication records and current eligibility. The fixture asserted `POLICY_ACTIVATED` audit digest changes and exact restoration; the Security audit log captured those events, `DISABLED_PROVIDER`, `RESOURCE_DENIED` for reviewer approval and restored `AUTHORIZED` decisions. These activation events witness successful Security policy loading; the packaged behavioral checks establish the resulting decisions. [Final packaged log](evidence/ar-7-2/ar72-cp5a-packaged-final.log), SHA-256 `d8f0396a2e3ce4bee6bcf0e4407dd782632c4b0830ad97e076d7d33a32d7c49c`. Earlier failed fixture iterations remain in the attempt logs. |
| Focused Security, Persistence and Registry regression | PASS | `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=ResourceServerTest,StoreTest,RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package` on Temurin 27: 33 Security, 59 Persistence and 21 Registry tests, zero failures, errors or skips; package succeeded. [Final regression and package log](evidence/ar-7-2/ar72-cp5a-focused-regression-final.log), SHA-256 `8e22b051f046e51228a899acc15617d30c46745b1762b2b589c15964f2bd5b3c`. |
| Ontology, OWL and SHACL resource validation | NOT_APPLICABLE | No semantic resource or validation composition changed. The packaged run exercised the affected semantic admission and Discovery decisions. |
| Complete reactor and later batches | NOT_RUN | Explicitly excluded from this task. Checkpoint 5 remains NOT PASS pending B, C and D. |

Independent critical-change review identified a duplicate-offering fixture defect,
then checked the corrected separate operation and both runtime server assembly
paths. It identified a missing successful policy activation audit event; the
Security owner now emits a redacted digest event and the final packaged run
asserts changed and restored identities. It also identified the legacy
global-digest limitation above. The
post-review fixture checks now compare complete retained history after reopen.
That limitation remains a decision for preexisting global-digest publications:
their unrelated grant changes cannot be proven irrelevant from immutable stored
evidence alone, so they require fresh qualification and confirmation. No
historical record was migrated or relabeled.

**Maintainer decision (Batch A): PASS.** Karabakom is pre-release. The
historical global-digest limitation above is accepted for Batch A; no migration
subsystem is authorized. New installations use scoped qualification identities.
The conservative invalidation, immutable evidence and fresh qualification plus
independent confirmation requirements remain in force. Checkpoint 9 must
focus verification on historical global-digest compatibility and its
fail-closed transition. This decision does not change the retained Checkpoint
4 evidence or begin Batches C or D. Checkpoints 10 and 11 remain reserved.

## Checkpoint 5 Batch B — stale technical dependency continuation (2026-12-12)

The accepted canonical catalog revision probe above remains retained evidence;
its immutable canonical definitions were neither edited nor replayed to create
this technical dependency fixture. The CP5B selector now runs the outstanding
technical scenario in the existing disposable four-origin packaged installation.
It explicitly selected Temurin 27.0.1.0.2. The entry working tree was clean.
No complete reactor, Checkpoint 4 rerun, Batch C or D, staging, commit, push or
physical Git index verification occurred.

The fixture first published Native, OpenAPI, MCP and A2A under independent
authorities. A second OpenAPI registration reached Pending Confirmation with an
exact pin to the original configured source UUID, revision `1` and acquired
document SHA-256. It then replaced the installed OpenAPI source assignment and
configuration pin with a supported successor source UUID; the old source
contract and canonical catalog remained immutable. The old pending confirmation
was rejected and created no confirmation or publication. The old published
OpenAPI offering became ineligible, while exactly the Native, MCP and A2A
offerings remained eligible across Discovery, Describe and runtime. Submission
through the current HTTP lifecycle automatically qualified the successor source
with its own exact UUID/revision/document pin. The old qualification could not
confirm the successor; a fresh independent reviewer confirmation published it.
The final eligible set contained exactly those three unaffected offerings and
the successor OpenAPI offering, with the old one absent. Reopening the store
retained equal old pending, old published and new qualification,
confirmation and publication records; current eligibility and unchanged
canonical definitions were checked again.

The first fixture attempt failed because it selected a single OpenAPI receipt
after adding a second. A corrected fixture then exposed a concrete Registry
defect: the source index let `INVALID_TECHNICAL_REGISTRATION` from the obsolete
published OpenAPI source abort the whole Discovery query. The Registry now
excludes that stale entry for the two exact stale-source outcomes
(`INVALID_TECHNICAL_REGISTRATION`, `STALE_IMPORT_CONTEXT`) and propagates other
errors. The failed attempt logs are retained in the workspace; the final build
and package below supersede them. Independent critical-change review found the
fixture selection error and checked the corrected fixture and Registry change;
it reported no remaining material finding before the final packaged run.

| Check | State | Executable evidence |
| --- | --- | --- |
| Four-origin technical dependency transition, stale confirmation and publication evidence, automatic reassessment, fresh independent confirmation, exact unaffected Discovery/Describe/runtime set and reopen history | PASS | `AR72_BATCH=CP5B; python -X utf8 tests/packaging/verify-four-origin-canonical.py` exited zero on explicitly selected Temurin 27. [Final packaged log](evidence/ar-7-2/ar72-cp5b-technical-final.log), SHA-256 `6b57ec43dccfdf8da86aac5934daafc51a4419960d4eacba2f213d55a6973276`. |
| Focused affected Registry regression and package | PASS | `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package` on Temurin 27: 21 Registry tests, zero failures, errors or skips; build succeeded. [Focused build log](evidence/ar-7-2/ar72-cp5b-focused-build-attempt.log), SHA-256 `66457ab621c3b1fb1cd2219d00e1059d74439fbf85f3cd4d11de324bcb4d0697`. |
| Previously accepted canonical catalog revision slice | REUSED | The earlier [canonical probe](evidence/ar-7-2/ar72-cp5-batch-b-attempt-3.log), SHA-256 `8180406648badc9c042c57455891cc3c02f814a90d52e38885bcdd5d9150760f`, retains its accepted scope. The fresh technical fixture also compared canonical definitions before the change, after successor publication and after reopen. |
| Separate ontology, OWL and SHACL resource validation | NOT_APPLICABLE | No ontology, shape, mapping or canonical resource was changed. The packaged run exercised the affected semantic admission and consumer decisions. |
| Complete reactor and later batches | NOT_RUN | Explicitly excluded from this continuation. |

**Definitive Batch B disposition: PASS.** Batch A remains accepted with its
pre-release global-digest limitation and Checkpoint 9 compatibility check.
Checkpoint 5 remains open for Batches C and D. Checkpoints 10 and 11 retain
their reserved scope; AR.7.2 remains in progress.

## Checkpoint 5 Batches C and D — final qualification (2026-12-12)

The entry working tree was clean. The accepted A and B changes and evidence
were preserved. These delta fixtures used the existing disposable packaged
four-origin installation and explicitly selected Temurin 27.0.1.0.2. Batch C
completed before Batch D began. No production code, policy subsystem, ontology,
mapping, shape or persistent format changed. The complete reactor, Checkpoint 4,
Checkpoint 6, AR.8 and AR.9 were not run. No staging, commit, push or physical
Git index verification occurred.

### Batch C — provider and source isolation

The packaged baseline verified four published origins, distinct source-owned
offerings, contracts and bindings, plus source-scoped Discovery and Describe.
The new isolation delta compared every published subject with the exact
provider assignment and each acquired source with its installed source UUID.
Each provider retained its assigned operation, while all twelve cross-provider
pairs were denied both foreign ownership and namespace claims. Foreign technical source submission was
rejected for OpenAPI, MCP and A2A. Reviewer, application publisher, application
assessor and consumer rights stayed separate. A generated subject required the
correct source mapping and grant; a wrong mapping was denied. Denials left the
four published offerings unchanged. Reopening the store and rerunning the
baseline consumer checks retained the exact four and their restricted views.

The first fixture run stopped because it attempted to open a second owned store
inside an active store scope. Moving the cross-source service calls after that
scope resolved the fixture error; no production defect was found. Final diff
review then expanded ownership and publisher-grant checks from representative
resources to the complete active publication member sets. Both [superseded
attempt](evidence/ar-7-2/ar72-cp5c-attempt.log) and [pre-expansion run](evidence/ar-7-2/ar72-cp5c-pre-expanded.log)
remain available.

| Batch C check | State | Executable evidence |
| --- | --- | --- |
| Exact ownership and source assignments; provider, reviewer, publisher, assessor and consumer separation; authorized and denied operations; full generated-resource grants; unrelated offerings and reopen | PASS | `AR72_BATCH=CP5C; python -X utf8 tests/packaging/verify-four-origin-canonical.py` exited zero on Temurin 27 after the expanded member assertions. [Final packaged log](evidence/ar-7-2/ar72-cp5c-final.log), SHA-256 `b4be74ce4e2f00e68cf404788e9cc28892be95781c960a54ac5d58e648ce7a67`. |
| Earlier packaged four-origin source-scoped consumer and publication cases | REUSED and freshly exercised | The CP5C selector reran `verify` on the same baseline before and after the isolation delta. Earlier accepted Checkpoint 4 evidence retains its original scope. |

**Definitive Batch C disposition: PASS.** This result opened the sequential
Batch D gate.

### Batch D — source index and governance audit

The fresh delta compared Registry's effective technical source index with the
journal's active publication members for all three technical sources. It
repeated that exact comparison after a separately qualified and independently
confirmed OpenAPI successor publication, after withdrawing that successor,
under a stale installed OpenAPI source assignment, and after reopening the
store. It separately checked Native indexed offering membership. Discovery,
Describe and runtime retained exactly the unaffected Native, MCP and A2A
offerings while the OpenAPI source was stale, then restored the original four
after restoring the installed source. Immutable baseline and successor
qualification, confirmation and publication records, plus the successor
withdrawal event and empty current membership, survived reopen.

The Registry journal supplied durable registration, qualification,
confirmation, publication and withdrawal evidence. An existing structured
Security audit sink supplied correlated APPROVE, PUBLISH and WITHDRAW
authorizations, private-history READ denial and reviewer revocation denial.
Successful policy activation events recorded redacted identities for the
original, changed and restored grants. The fixture checked event IDs,
timestamps, correlation, issuer and redacted resource fields, and verified that
an authorized reviewer could inspect history while a consumer could not. The
packaged default Security audit log separately records correlated provider
CREATE authorization for all four origins and application-assessor VALIDATE
authorization; a focused log check verifies those events and absence of raw
tokens, document bodies and private keys. The channels have distinct scopes:
Security captures authorization decisions, while the journal retains the
immutable business transitions. No separate audit subsystem was needed.

| Batch D check | State | Executable evidence |
| --- | --- | --- |
| Exact effective source-index membership through successor publication, withdrawal, stale source configuration and reopen; governed history and structured Security sink | PASS | `AR72_BATCH=CP5D; python -X utf8 tests/packaging/verify-four-origin-canonical.py` exited zero on Temurin 27. [Final packaged log](evidence/ar-7-2/ar72-cp5d-packaged-final.log), SHA-256 `a658bed93ad539c503f7cd5470f2dff3badb76d9cf238aaf41e2b429278aa0e5`. |
| Default Security audit sink registration and qualification events, correlation and redaction | PASS | `python -X utf8 tests/packaging/check-cp5-audit-log.py ar72-cp5d-packaged-final.log` exited zero, checking 924 sink events. [Audit check output](evidence/ar-7-2/ar72-cp5d-audit-check.log), SHA-256 `0d9dea25a8831a5225fc932e9a3ab6dd121e3321165251741d2de9ca36f13482`. |
| Historical source-index and withdrawal scenarios | REUSED | Earlier accepted Checkpoint 4 Native successor, aggregate withdrawal and source-scoped evidence retains its stated scope. The fresh D fixture independently covered the current effective technical index and Native baseline membership. |
| Separate RDF, OWL and SHACL resource validation | NOT_APPLICABLE | No semantic resource or validation composition changed. The packaged qualification exercised semantic publication membership and consumer eligibility. |
| Complete reactor and later checkpoints | NOT_RUN | Explicitly excluded from this continuation. |

Independent read-only critical-change review inspected the C and D fixture
diff, Security dispatch, journal paths and packaged result, then reviewed the
expanded C member assertions. It found no
material production defect. It identified the need to account for CREATE and
VALIDATE events emitted before the structured sink began; the focused default
sink log check above closes that evidence gap. The task diff and evidence were
reviewed after this addition.

**Definitive Batch D disposition: PASS. Recommended definitive Checkpoint 5
disposition: PASS.** Batch A's accepted pre-release global-digest limitation
remains reserved for focused Checkpoint 9 verification. Checkpoint 10 remains
reserved for dead-code elimination and repository cleanup, followed by
Checkpoint 11 Final Full Qualification. AR.7.2 remains in progress.

## Checkpoint 6 — protocol acquisition preflight (2026-12-12)

The maintainer definitively accepted Checkpoint 5 as PASS. Its evidence and
Batch A's Checkpoint 9 global-digest assignment remain unchanged. The entry
tree was clean at `641047b8d58b3c09dcbe259194f6c123184467f0` (`Checkpoint 5
pass`). Temurin `27.0.1.0.2` was explicitly selected. This investigation did
not run the complete reactor or begin Checkpoint 7, AR.8 or AR.9. No staging,
commit, push or physical Git index verification occurred.

The current packaged HTTP routes for OpenAPI, MCP and A2A accept
`documentBase64` from the provider. `RegistrationService.submitTechnical`
unconditionally writes an acquisition receipt whose operation is
`SUPPLIED_DOCUMENT`. The packaged Server does not compose `SecureAcquisition`
or `AuthorizedAcquisition` for these routes. The separate, supported
`SecureAcquisition.fetch` and `.mcp` methods can make pinned, authenticated
HTTPS requests and retain immutable evidence, but no packaged registration
entry point consumes that acquired receipt. A fixture that fetches a live
document and then calls the present submission route would create a second
supplied-document receipt; it cannot establish authentic source provenance for
the registered contract. For MCP, the present route also cannot demonstrate
the supported `server/discover` and `tools/list` exchanges as the origin of its
registered catalog.

The smallest proposed path is to compose the existing acquisition service in
the installation, bind destinations, peers, trust and credentials to trusted
source configuration, and let registration admit the exact retained acquisition
attempt without replacing it with a supplied-document receipt. MCP needs the
existing bounded discovery and tool-list operations assembled into its
immutable catalog. This affects the public registration contract and the
authorization boundary; a maintainer decision on that extension is pending.

| Batch or check | State | Evidence and remaining work |
| --- | --- | --- |
| A — Native SDK | REUSED for the previously accepted packaged HTTPS startup registration, private qualification, confirmation, publication and discovery only | The clean Checkpoint 5 commit retains the accepted Native fixture and [Checkpoint 5 packaged log](evidence/ar-7-2/ar72-cp5d-packaged-final.log), SHA-256 `a658bed93ad539c503f7cd5470f2dff3badb76d9cf238aaf41e2b429278aa0e5`. Native acquires its provider-authored immutable contract through the SDK submission; no separate remote metadata acquisition applies to this origin. The Checkpoint 6 integrated reuse and failure-isolation assertions remain outstanding. |
| Focused HTTPS and MCP transport regression | PASS | `mvn -o -B -pl libraries/karabakom-integration -am '-Dtest=AcquisitionTest,McpTransportTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` with explicit Temurin 27: 38 acquisition and 13 MCP transport tests passed, zero failures, errors or skips. [Log](evidence/ar-7-2/ar72-cp6-transport-focused.log), SHA-256 `41e0905ba12935d342c6d82fe23b99b4c48979de6fe5a7929a3a8953fdd7f154`. This is focused library evidence, not packaged protocol evidence. |
| B — live OpenAPI acquisition | NOT_RUN | The packaged admission boundary has no operation to fetch and register one retained acquisition attempt. |
| C — live MCP negotiation and catalog | NOT_RUN | The packaged admission boundary has no operation to acquire and register the protocol exchange and catalog. |
| D — live A2A Agent Card acquisition | NOT_RUN | The packaged admission boundary has no operation to fetch and register one retained card attempt. |
| E — integrated four-origin acquisition | NOT_RUN | Depends on B–D; the accepted four-origin document-submission fixture cannot substitute. |
| Independent critical-change review | NOT_RUN | No production change has been made; review is required after the acquisition boundary is implemented. |

**Checkpoint 6 disposition: NOT PASS.** No Batch B–E result is claimed from
direct document submission. The acquisition boundary decision must be resolved
before their sequential packaged qualification can proceed. Checkpoints 10 and
11 retain their reserved scope, and AR.7.2 remains in progress.

## Checkpoint 6 — approved acquisition-boundary implementation and sequential batches

The maintainer approved extending the existing packaged `RegistrationService`
and HTTP contract, while retaining direct document submission. The preflight
disposition above is historical. The implementation now reads optional
administrator-owned `acquisition-sources.json` at startup. Its source, HTTPS
destination, exact peers, trust certificate and optional bearer reference are
snapshotted into `AcquisitionGrant`s. The provider sends only its installed
source, immutable attempt, revision and idempotency key. Ownership, source pin
and live grant checks precede transport. `SecureAcquisition` retains fetched
bytes; registration verifies and admits those bytes without writing a
`SUPPLIED_DOCUMENT` replacement. MCP records each `server/discover` and
`tools/list` page separately, and the catalog receipt binds their attempt IDs
and exact bytes. Existing submitted-document routes still record
`SUPPLIED_DOCUMENT`. An exact acquired retry reads the retained original and
preserves the registration ID without a new network request. The existing
qualification, human confirmation and automatic publication path is reused.
The existing MCP supplementation service is exposed through the same HTTP
registration boundary. No scheduled reacquisition was added.

The packaged fixture starts an independent TLS metadata process bound to a
pinned private interface. OpenAPI requires a mounted-in-process environment
bearer; MCP accepts only the supported metadata methods and protocol version;
A2A serves the standard well-known Agent Card path. A separate provider process
initiates each startup registration. After each intake, a read-only store witness
matches the registered attempt to the immutable acquisition receipt, digest and
original bytes. For MCP it also compares each catalog member with the separately
retained response page. The fixture then checks private Pending Confirmation,
independent human confirmation, governed publication and source-scoped Discovery
and Describe. Each batch ran in its own disposable installation, in order B,
C, D, then E, on explicitly selected Temurin 27.0.1.0.2. Corrections to the
fixture and startup validation were followed by a fresh integrated E run on the
final packaged artifacts. Earlier failed attempts remain in workspace logs.

| Batch or check | State | Final evidence and limits |
| --- | --- | --- |
| A — Native SDK | REUSED and freshly exercised | Checkpoint 5's accepted packaged Native registration remains authoritative for its original scope. Each B–E installation also performed Native SDK startup registration, private qualification, independent confirmation and publication before the acquired origins. [Final E log](evidence/ar-7-2/ar72-cp6e-post-review-final.log). |
| B — OpenAPI | PASS | Independent authenticated `GET`, original `METADATA_GET` receipt and exact byte digest `75aff5123ee7396711e3d7878b606cac7d39676205236e9b48f61327b01e9556`; exact retry made no second GET; Pending Confirmation and independent publication followed. [Sequential B log](evidence/ar-7-2/ar72-cp6b-final.log), SHA-256 `c1098ae9872221aa9e93c2b1f87e07bfe7022e30dbe843ea4de66035259a999b`; current artifacts were exercised again in E. |
| C — MCP | PASS | Independent `server/discover` and `tools/list` responses, exact retained page receipts and catalog digest `7fdaec27766a5642341f13b8ebd4a163098ec5fed95332c140c087cae847f9bf`; exact retry made no new protocol request. A second live listing lacked an output schema, returned private qualification, then an authenticated owner supplement reached Pending Confirmation without human publication. [Sequential C log](evidence/ar-7-2/ar72-cp6c-final.log), SHA-256 `f1a23468aebf37cc45aeda3726bc7470464f77f4417fd965948453fa33d245f1`; current artifacts were exercised again in E. |
| D — A2A | PASS | Independent Agent Card GET from the well-known path, original `METADATA_GET` receipt and exact byte digest `ada4e125c337fd70fdf12cf375cb14c1b54b543c8d09e8e915325463e7e79375`; authenticated skill supplement, exact retry, Pending Confirmation and independent publication followed. Existing card checks covered the supported interface binding, skill selectors and security metadata. [Sequential D log](evidence/ar-7-2/ar72-cp6d-final.log), SHA-256 `42db2fdc82c8f76eef7e811e9cca14163955570183da07e46378a7c50aec3072`; current artifacts were exercised again in E. |
| E — integrated acquisition and isolation | PASS | Four published origins coexisted after reopen with exact source-scoped Discovery and Describe. A separately acquired incomplete MCP registration remained unpublished after supplementation until human confirmation. After the metadata process stopped, a fresh OpenAPI acquisition returned 503; reopening retained the same four published offerings. [Final E log](evidence/ar-7-2/ar72-cp6e-post-review-final.log), SHA-256 `45c0b7f96490cde530c62cac990de6b0067c15f50be6730f18f18d0404177cda`. |
| Focused affected regression and package | PASS | `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistrationTest,AcquisitionTest,McpTransportTest,AuthorizedSupplementTest,RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`: 82 selected tests, zero failures, errors or skips; package succeeded. [Log](evidence/ar-7-2/ar72-cp6-focused-final.log), SHA-256 `5b51a108cfdf1e77c1af2e326d56347fc02c18178d80353e959510a3d5a6ad2f`. |
| Submitted-document compatibility | PASS | The previously accepted CP5D four-origin fixture ran on the new packaged artifacts and exited zero, preserving direct submission and its governed lifecycle. [Log](evidence/ar-7-2/ar72-cp6-direct-compatibility.log), SHA-256 `7c965548c85d0974a10837680267675d34eef8b9b11faf5b52e15a056934af04`. |
| Separate RDF, OWL and SHACL resource validation | NOT_APPLICABLE | No ontology, mapping, shape or semantic edition changed. The packaged runs exercised the affected automatic semantic qualification, private admission and consumer decisions. |
| Independent critical-change review | NOT_RUN | The author inspected the task diff, trust and ownership boundaries, receipt linkage, lifecycle and failure paths, and corrected the A2A destination validation and fixture selection. An independent reviewer has not assessed this critical change. Author inspection is self-review. |
| Complete reactor and later checkpoints | NOT_RUN | Explicitly excluded from this checkpoint. Checkpoints 7, 10 and 11 retain their existing scope; AR.8 and AR.9 were not begun. |

**Batch B, C, D and E dispositions: PASS for the stated executable checks.**
**Checkpoint 6 remains NOT PASS pending independent critical-change review.**
No definitive Checkpoint 6 PASS is recommended yet. Batch A's accepted
global-digest limitation remains assigned to Checkpoint 9. AR.7.2 remains in
progress; Checkpoints 10 and 11 remain reserved. No staging, commit, push or
physical Git index verification occurred.

### Independent review corrections and final evidence

The first independent read-only review found seven material gaps: acquired
replay could accept a supplied-document receipt; later qualification checked
the bytes but not the receipt and MCP page linkage; outbound grant identity was
outside the installed source pin; MCP listing could precede successful
capability negotiation; acquisition outcomes had no host audit sink; the
machine-readable registration contract omitted new routes; and the packaged
fixture used only one tool-list page. All were corrected within the existing
components. `ContractSource.acquisitionPolicyDigest` binds destination, sorted
peers, trust-certificate bytes and credential reference to the existing
installed source pin. An already used source needs a new UUID and assignment
for a policy change because immutable source records reject changed
configuration. Later technical qualification now validates the original
receipt, operation, digest and retained bytes; MCP catalog qualification also
validates every referenced immutable page. The source process now supplies two
tool-list pages, and the host logs sanitized attempt/outcome audit events.
The independent reviewer re-inspected the corrected diff and post-correction
logs, found no remaining material production defect, and identified the
source-UUID documentation clarification, which was applied. The author then
reviewed the complete task diff and evidence. No ontology, shape, mapping,
TDB2 schema or journal format was changed. The `ContractSource` JSON gains an optional
policy digest only for live acquisition; existing supplied sources retain their
prior representation and were requalified by the compatibility fixture.

| Final check | State | Evidence on corrected inputs |
| --- | --- | --- |
| Batch A Native SDK | REUSED and freshly exercised | Checkpoint 5 acceptance remains authoritative for its original scope. Every final packaged batch also performed Native SDK startup registration and governed publication before live acquired registration. |
| Batch B OpenAPI | PASS | Independent authenticated GET, exact `METADATA_GET` original and digest, automatic private qualification, exact no-fetch retry and human confirmation. [Reviewed B log](evidence/ar-7-2/ar72-cp6b-reviewed-attempt.log), SHA-256 `284df884d685bf938800ad4a455dfbdcb82767780b279eb35ac184a38f3acefc`. |
| Batch C MCP | PASS | `server/discover` negotiation preceded two bounded `tools/list` pages. Page attempt IDs and exact page bytes were verified from immutable storage; catalog digest `e5b42521bed297857356a4c86b2faac9c26810f958610360961a27da139cd41c`. Complete registration reached Pending Confirmation and governed publication; a separately acquired incomplete listing remained private and reached Pending Confirmation only after authenticated structured supplementation. [Reviewed C log](evidence/ar-7-2/ar72-cp6c-reviewed-attempt.log), SHA-256 `1aea6e5134112419c434c074347c9c1208e8edfd478af2fc6b1a62a506c026cd`. |
| Batch D A2A | PASS | Independent well-known Agent Card GET, exact original and immutable receipt, normalized JSONRPC interface, skill and security metadata, authenticated revision-bound supplementation, private qualification and human confirmation. [Reviewed D log](evidence/ar-7-2/ar72-cp6d-reviewed-attempt.log), SHA-256 `a11cc2ae311bc2ebe28a21cea0a6703605bd76bdc5f3bc45c38454b3cb94a8d9`. |
| Batch E integrated acquisition and failure isolation | PASS | Four published origins coexisted after reopen with exact source-scoped Discovery and Describe; exact acquired retries preserved IDs without new transport. The incomplete supplemented MCP registration had no human publication and left the four active offerings unchanged. After the independent metadata process stopped, a fresh acquisition returned 503 and another reopen retained all four offerings. A changed trusted acquisition destination with the old source policy pin was rejected before startup; restoring the grant left the same four offerings eligible. Acquisition audit logged sanitized `AUTHORIZED`, `ACQUIRED` and `TIMEOUT` outcomes. [Final E log](evidence/ar-7-2/ar72-cp6e-pin-final.log), SHA-256 `98ad8531c89a8a49f74e09de49d98594ddb4bd117b245eea82464b12821493be`. |
| Focused affected regression and package | PASS | Explicit Temurin 27; `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=RegistrationTest,AcquisitionTest,McpTransportTest,AuthorizedSupplementTest,RegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' package`: 82 selected tests, zero failures, errors or skips; package succeeded. [Reviewed build log](evidence/ar-7-2/ar72-cp6-reviewed-focused-final.log), SHA-256 `0a105f94527097914cbb7c3960e0636cfd21a07968e65c3018367b22fb59c58c`. |
| Direct submission compatibility | PASS | `AR72_BATCH=CP5D; python -X utf8 tests/packaging/verify-four-origin-canonical.py` on the corrected artifacts passed all four supplied-document origins and their governed lifecycle. [Reviewed compatibility log](evidence/ar-7-2/ar72-cp6-reviewed-direct-final.log), SHA-256 `f11dd5ac0667beb34dc00d032dc0f0d445a685577d171b00726e73670552f294`. |
| Registration contract and diff hygiene | PASS | `docs/registration-v1.yaml` parsed with the new acquisition and MCP supplement paths; the prose API contract records grant and source rotation rules. `git diff --check` reported no whitespace error. |
| Independent critical-change review | PASS | Separate read-only reviewer inspected the complete task diff, source authorization, receipt and page integrity, replay, reuse, audit, failure isolation and logs. Initial findings above were corrected; re-review found no remaining material production defect. |
| Complete reactor and later checkpoints | NOT_RUN | Explicitly excluded from Checkpoint 6. The complete reactor remains part of Checkpoint 11 Full Qualification. Checkpoint 7, AR.8 and AR.9 were not begun. |

**Final Batch A disposition: REUSED with fresh packaged Native startup witness.
Final Batch B, C, D and E dispositions: PASS. Recommended definitive Checkpoint 6
disposition: PASS.** This is scoped to the Checkpoint 6 acquisition criteria and
the explicitly selected focused qualification level. Batch A's accepted
global-digest limitation remains assigned to Checkpoint 9. Checkpoints 10 and
11 retain their reserved scope; AR.7.2 remains in progress. No staging, commit,
push or physical Git index verification occurred.

## Checkpoint 7 — persistence and recovery, partial qualification

Checkpoint 6 is definitively accepted as PASS; its implementation and evidence above
remain unchanged. This Checkpoint 7 continuation used `906e79c7fa03e9496e45fc90ecea0bcae49552de`
and explicitly selected Temurin 27.0.1.0.2. The entry working tree was clean.
The complete reactor, Checkpoints 8–11, AR.8 and AR.9 were not run.

The focused packaged extension `AR72_BATCH=CP7AC; python -X utf8
tests/packaging/verify-four-origin-canonical.py` reused the existing four-origin
installation fixture. Each registration and verification step ran in a separate
JVM, reopening the same TDB2 store after its predecessor exited. Native,
OpenAPI, MCP and A2A each reached governed publication. A second, incomplete
MCP acquisition remained private. The witness checked four distinct active
offerings, two canonical catalog identities, source-scoped Discovery and
Describe, and retained OpenAPI, MCP and A2A originals and MCP pages. The new
read-only witness compared effective technical source-index members with the
Registry journal's active publication members, and checked the Native offering
index. It returned the same semantic head before export and after restore.

With all owners stopped, the existing `StoreTransfer` exported the whole TDB2
dataset and verified its archive digest and RDF equality against the source.
The fixture copied the installation configuration and selected resources into
a separate disposable directory, rebased its acquisition trust-certificate
references to the copied certificate, restored into an absent `db` directory,
and verified archive equality against the destination. Fresh JVMs repeated
the four-origin, index and provenance checks there. The final run exited zero:
[packaged recovery log](evidence/ar-7-2/ar72-cp7ac-index-final.log), SHA-256
`cf7eb69f70342436eac16fce14ae824856d61a69a82af07be8bbf5126d96fb88`.
An initial run failed because the prior witness only permitted the private
second MCP registration under its Checkpoint 6 batch name; the corrected run
passed. The [first attempt](evidence/ar-7-2/ar72-cp7ac-attempt.log) and
[intermediate successful run](evidence/ar-7-2/ar72-cp7ac-final.log) remain as diagnostic
history. No production code, persisted format or semantic resource changed.

Focused `mvn -o -B -q -pl libraries/karabakom-server -am
'-Dtest=RegistryTest,PersistenceExecutionTest,StoreTest,MemoryRuntimeStoreTest'
'-Dsurefire.failIfNoSpecifiedTests=false' test` passed with Temurin 27: 21
Registry, 11 persistence-executor, 59 store and 10 runtime-store invocations,
zero failures, errors or skips. [Focused log](evidence/ar-7-2/ar72-cp7-focused.log),
SHA-256 `dfd15116a5e064c3d9ccc1f6951aece366fd19add8e8434df5db4e38d53036e`.
The selected Registry tests include interrupted validation, governed
publication recovery, independent confirmation and restart policy recheck.
Persistence tests cover queue cancellation, interrupted callers, commit
decision races and owner release. The runtime-store test confirms leases are
empty on restart, consistent with the [runtime contract](../runtime-registry.md).

| Batch | Disposition | Qualified result and remaining gap |
| --- | --- | --- |
| A — persistent state and restart | NOT_RUN for complete batch; listed checks PASS | Four published origins, canonical identities, bindings, private incomplete MCP registration, acquisition originals/pages, publication evidence and source indexes survived separate JVM reopening. Prior accepted reopen checks for pending confirmation and withdrawal history retain their original scope. A single packaged restart witness combining unconfirmed Pending Confirmation and withdrawal history with this installation is NOT_RUN. |
| B — transactional recovery | NOT_RUN for complete batch; focused checks PASS | Focused Registry and Persistence tests passed for interruption, publication reconciliation, independent confirmation and commit/owner boundaries. A four-origin controlled interruption at each registration, qualification, confirmation and publication phase, with exact post-recovery identity/evidence assertions, is NOT_RUN. |
| C — backup and restore | NOT_RUN for complete batch; listed checks PASS | Existing whole-store export/restore verified exact RDF equality and the restored installation passed four-origin Discovery, source authorization, provenance and index checks. The disposable fixture lacks an unconfirmed pending registration and withdrawal event; their restored application-level histories are NOT_RUN in this campaign. |
| D — integrity and isolation | NOT_RUN for complete batch; listed checks PASS | Source index and journal active members agreed at the same semantic head before export and after restore. Focused runtime-store restart cleared leases. Index agreement after an interrupted publication and packaged lease restart are NOT_RUN. Physical corruption and power-loss recovery are outside the documented supported guarantee. |

The supported result is clean process restart and cold whole-dataset reload
under matching artifacts, composition, configuration and authorization, plus
the focused transactional behavior above. It does not certify recovery from
damaged physical TDB2 files or power loss. An independent reviewer identified
the original batch-name fixture limitation, the copied absolute trust path and
the missing pending, withdrawal and lease coverage. The fixture limitations
were corrected where exercised; the coverage gaps remain open. The task diff
passed `git diff --check` with only Git line-ending conversion warnings.

**Checkpoint 7 recommendation: NOT PASS.** Batches A–D have the explicit
unqualified cases above. AR.7 and AR.7.2 remain IN PROGRESS. Historical
compatibility stays assigned to Checkpoint 9; dead-code cleanup to Checkpoint
10; and the complete reactor and Final Full Qualification to Checkpoint 11.
No staging, commit, push or physical Git index verification occurred.

## Checkpoint 7 — remaining recovery qualification and final disposition

The maintainer accepted the focused persistence, cold backup/restore,
provenance and source-index evidence in the preceding Checkpoint 7 section.
This continuation supersedes that section's incomplete Batch A–D dispositions;
its original results and failed fixture attempts remain preserved. The entry
checkout was clean at `47e0c021d9d572e77278c3e05193101e57eda761`. The only
task changes are packaged qualification harnesses and this report. All new
execution explicitly selected Temurin 27.0.1.0.2. No production code,
ontology, persistent format, policy contract or dependency changed.

The final `AR72_BATCH=CP7AC; python -X utf8
tests/packaging/verify-four-origin-canonical.py` exited zero. [Final packaged
log](evidence/ar-7-2/ar72-cp7-recovery-final.log), SHA-256
`a19ae03fb21bdc9d38d550eba907f8576ef3dba6926b28226e6fe9e8803b8b3a`.
The fixture uses the existing package artifacts, independently authenticated
provider processes and a separate JVM at every store reopen. It adds one
unconfirmed OpenAPI Pending Confirmation, one unsupplemented MCP Exception
Triage and a governed withdrawn OpenAPI successor to the four published
origins. The pre-export state witness records exact registration IDs,
qualification evidence, confirmation and publication records, active members,
withdrawal event history and semantic head. It compares the same values after
source restart and in two independently restored disposable installations.
The source and both destinations pass the existing whole-dataset archive
digest and RDF equality checks. The restored configuration references its
own copied trust certificate. Published Discovery remains exactly the four
baseline offerings; pending and triage registrations remain private, and
current consumer inspection of both is denied. Fresh independent human
confirmation on one restored copy publishes the pending registration as a
fifth offering while preserving the original four; provider self-confirmation
is denied. Immutable provenance receipts and MCP pages are rechecked on the
restored store. The accepted Checkpoint 6 acquisition evidence is unchanged.

### Interruption matrix and shared-path reuse

The four technical origins use the same TDB2 ownership, Registry journal,
qualification, independent confirmation and transactional publication path
after origin-specific normalization. The accepted focused Temurin 27 run of
`RegistryTest,PersistenceExecutionTest,StoreTest,MemoryRuntimeStoreTest`
remains **REUSED**: 101 invocations, zero failures/errors/skips,
[focused log](evidence/ar-7-2/ar72-cp7-focused.log), SHA-256
`dfd15116a5e064c3d9ccc1f6951aece366fd19add8e8434df5db4e38d53036e`.
From that run's input to this checkout, only qualification harnesses,
documentation and log artifacts changed; production sources, Maven runtime
dependencies, semantic editions and persisted formats did not. The fresh
packaged run supplies the outstanding process and publication-boundary delta.

| Boundary | Native | OpenAPI | MCP and A2A | Result and limit |
| --- | --- | --- | --- | --- |
| Registration admission and retry | `RegistryTest#nativeHttpAdmissionReachesDurablePendingConfirmation`; packaged Native restart | Same Registry test's OpenAPI registration; packaged acquired retry | `RegistryTest#externalProductionPublicationAndDiscovery(String)` and accepted Checkpoint 6 acquired retries | PASS: exact receipt identity survives reopen; shared executor tests reject pre-admission/queued interruptions without executing a write. No process-kill or damaged-file claim. |
| Qualification before confirmation | Native triage, reassessment and reopen in the same Registry test | New packaged unconfirmed OpenAPI state and focused OpenAPI reopen | Parameterized Registry test plus new private unsupplemented MCP triage | PASS: durable evidence survives reopen; no pending offering is visible. `RegistryTest#interruptedRegistryValidationKeepsModelsUntilProtectedUseCompletes` and `PersistenceExecutionTest` cover protected model and commit-decision interruption semantics shared by all origins. |
| Confirmation and publication | Native faulted publication and reconciliation in the Registry test | Same focused OpenAPI path plus fresh packaged faulted confirmation | Both parameterized external-origin Registry cases fault `publishConfirmedNative` and reconcile | PASS: a controlled post-confirmation interruption leaves a durable confirmation, unchanged head and exactly four visible baseline offerings. Fresh packaged reconciliation publishes once; a second call is a no-op. The previously confirmed record is required; provider self-confirmation is denied. |
| Recovered identity and unrelated state | Focused replay and exact history | Fresh packaged interrupted OpenAPI | Four published origins remain in the packaged installation | PASS: the full registration UUID set and qualification evidence remain unchanged across reconciliation, the canonical catalog count remains two, the new offering brings visibility to five without losing any of the original four, and the effective technical source index agrees with journal active members. |

The packaged interruption is deliberately injected through the existing
`RegistryJournal` delegate seam before `publishConfirmedNative`; it is not a
new production fault-injection subsystem. It establishes a controlled
post-confirmation failure and supported reconciliation, not arbitrary crash
timing or power-loss durability. The focused executor, store and Registry
tests establish the shared earlier boundaries on unchanged production inputs.

### Batch dispositions

| Batch | State | Final evidence |
| --- | --- | --- |
| A — persistent state and restart | **PASS** | Exact four-origin active membership, two canonical identities, bindings, pending and triage private evidence, original acquisition pages, qualification/confirmation/publication records and withdrawn history match the pre-restart witness in a fresh JVM. Current private authorization and Discovery decisions are checked. |
| B — transactional recovery | **PASS** | Shared-path focused interruption matrix above plus fresh packaged fault after durable human confirmation. The semantic head and four unrelated publications do not change before reconciliation; bounded reconciliation publishes once with no duplicate registration or catalog identity and retains immutable evidence. |
| C — backup and restore | **PASS** | Existing supported cold `StoreTransfer` export/verify/restore/verify completes into two separate disposable installations. Exact pre-export state and immutable history match after reload; provenance, authorization and Discovery agree. One restored pending registration completes only after fresh authorized independent human confirmation. |
| D — integrity and isolation | **PASS** | Effective source indexes equal Registry journal active membership before export, after restore and after interrupted-publication reconciliation. Packaged process restart clears the in-memory lease; explicit registration creates a new generation and restores operational availability without semantic resubmission or another publication. Cold restore also starts with no lease. |

Independent critical-change review inspected the final fixture and focused
claims. Its initial findings about triage privacy, source restart comparison,
index enumeration and identity accounting were corrected. The reviewer found
no remaining concrete defect after the corrections. The final packaged run
exercised the corrected inputs. `git diff --check` found no whitespace error;
Git reported only line-ending conversion warnings. Earlier failed fixture
attempts are retained in the workspace logs and are not counted as PASS.

**Definitive Checkpoint 7 recommendation: PASS.** This qualifies clean process
restart, the documented process-local runtime lease contract, controlled
interruption and reconciliation, and cold whole-dataset restore under matching
artifacts, composition, configuration and authorization. Physical TDB2
corruption and power-loss recovery are unsupported scenarios and are not
certified. AR.7.2 remains IN PROGRESS. Checkpoint 8 was not begun; historical
compatibility remains assigned to Checkpoint 9, dead-code elimination to
Checkpoint 10, and the complete reactor and Final Full Qualification to
Checkpoint 11. AR.8 and AR.9 were not begun. No staging, commit, push or
physical Git index verification occurred.

## Checkpoint 8 — performance qualification, focused first pass

The maintainer definitively accepted Checkpoint 7 as PASS. Its evidence and all
earlier dispositions remain unchanged. This first Checkpoint 8 pass starts from
clean `main` at `b712e09f218e6c98aedffe07835b049ad07e587a` and uses the
retained fixtures. No production code, ontology, dependency or acceptance
threshold changed. Commands ran sequentially, offline, with explicit
`JAVA_HOME=C:\Users\fazzini\.jdks\temurin-27.0.1.0.2` and that JDK's `bin`
first on `PATH`. The host reports an Intel Core Ultra 9 275HX, 24 logical
processors and 68,137,205,760 bytes of physical RAM. Temurin reports Java
27.0.1.0.2+1, G1 and an ergonomic 17,037,262,848-byte maximum heap. This was
an ordinary workstation run without CPU isolation or explicit JVM heap flags.

| Batch | State | Executed evidence and limit |
| --- | --- | --- |
| A — Discovery | **NOT_RUN for full batch** | Focused `RegistryTest#externalProductionPublicationAndDiscovery+populatedFourOriginAdministrativeListing` passed 3 invocations. Its MCP/A2A Search, Describe and four-origin administrative listing measurements are below. Native/OpenAPI Search, source-scoped and runtime-aware Discovery, publication eligibility revalidation, and a mixed four-origin search were not separately timed. [Log](evidence/ar-7-2/ar72-cp8-batch-a.log), SHA-256 `852238c2a4b9985d24926649b39b5c44b2fd0c44aaf731f6f3f4898486abe910`. |
| B — Semantic Engine | **NOT_RUN for full batch** | Focused `ComparativeDiscriminationTest,MatchingProfileTest` passed 27 invocations with zero failures, errors or skips. This preserves selected English-3 semantic assertions, but does not measure catalog growth, uniqueness, association, evidence generation or deterministic performance across replays. [Log](evidence/ar-7-2/ar72-cp8-batch-b.log), SHA-256 `ea2896993228b4908bbd1c80d4647d940b64d6047b118b2e33e6bccfc6d1c5b7`. |
| C — Registration and qualification | **NOT_RUN for full batch** | Focused Native admission, retained SDK declaration and interactive confirmation/publication tests exited zero. The test runner did not emit phase durations. No isolated live OpenAPI/MCP/A2A network-acquisition, normalization, qualification, confirmation, publication or unchanged-reuse timing was captured. [Log](evidence/ar-7-2/ar72-cp8-batch-c.log), SHA-256 `9e7c6aac2a97cf89ab81274c547ef6e58ca29fe099ff9403bae74facc48d0544`. |
| D — scalability and concurrency | **NOT_RUN for full batch** | Focused incompatible concurrent publication and fourth-provider/withdrawal tests passed 2 invocations. They exercise integrity but do not establish growth curves, mixed read/write throughput, source-index scaling, persistence contention or resource bounds. [Log](evidence/ar-7-2/ar72-cp8-batch-d.log), SHA-256 `b75af38b65df4980e4623d75d5f2e5084f9306dab68a4698bd2e4f24dc852936`. |
| E — comparison | **NOT_RUN** | The accepted historical records retain their original conditions. The current small MCP/A2A requests and four-origin listing have no established equivalent response-size, dataset and execution-environment pairing. No improvement or regression is inferred. |

The Batch A fixture warms each operation three times and then records 12
sequential calls. The following milliseconds are its reported median and
nearest-rank p95. With 12 samples, p99 equals the maximum and is too coarse
to characterize a production tail. Every measured operation recorded zero
timeouts and zero unexpected test errors. The MCP and A2A fixtures each have
one published offering; the administrative list uses 36 visible and 12 hidden
registrations and times a three-request page sweep as one sample.

| Workload | Median ms | p95 / p99 ms | Process CPU ms, 12 calls | Heap delta bytes |
| --- | ---: | ---: | ---: | ---: |
| MCP Search | 12.172 | 20.184 | 625.000 | -85,610,448 |
| MCP Describe | 12.706 | 16.071 | 515.625 | -82,271,424 |
| A2A Search | 10.019 | 11.574 | 171.875 | -86,492,096 |
| A2A Describe | 7.772 | 12.159 | 171.875 | 83,886,080 |
| Four-origin listing sweep | 13.361 | 27.328 | 1,125.000 | -34,796,408 |

These observations satisfy the 2,000 ms Discovery deadline only for the
measured requests. The harness also emits process CPU time and heap deltas for
each 12-call group in the log; those include other process activity and GC and
are neither per-request CPU nor peak heap. It did not capture elapsed group
duration, throughput, process resident memory, per-request response size or
network acquisition time. The historical listing comparison in the AR.7
report has different response sizes and cannot establish a speed change here.
No demonstrated regression warranted a production optimization. An independent
review of this documentation diff and its focused evidence found no inaccurate
PASS claim; it requested the CPU and heap observations now included above.
Independent review of a complete performance campaign remains **NOT_RUN**.
The remaining workload matrix is pending, and this first pass does not
recommend definitive Checkpoint 8 PASS. Checkpoint 9 and
later phases were not begun; Checkpoint 10 retains cleanup and Checkpoint 11
retains Final Full Qualification. The complete reactor was not run.

## Checkpoint 8 — remaining qualification, English-3 scale probe

The maintainer accepted the focused first-pass evidence above within its stated
boundaries; Checkpoint 8 remains IN PROGRESS. This continuation starts from clean
`main` at `ba5baa35db90db69451826d39cf028b8696cb3a5`. It does not repeat
the small Discovery fixture. The new explicitly selected
[`EnglishThreeScalingBenchmark`](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/matching/EnglishThreeScalingBenchmark.java)
uses Temurin 27.0.1.0.2+1, the workstation and ergonomic JVM settings recorded
above, and `mvn -o -B -q -pl libraries/karabakom-engine -am
'-Dtest=EnglishThreeScalingBenchmark' '-Dsurefire.failIfNoSpecifiedTests=false'
test`. The final command exited zero: one selected invocation, zero failures,
errors and skips. [Full output](evidence/ar-7-2/ar72-cp8-english3-scale.log), SHA-256
`e68289c24eabc881fc007bb3cc75509043b388f1c5778b8079799306a1398723`.
Earlier fixture attempts that supplied unnormalized technical names were
discarded; their unmatched decisions did not exercise the intended candidate
path. The final fixture normalizes the source observations.

The probe builds 100, 500 and 1,000 synthetic enterprise concept editions
from in-memory Jena models through a custom `VocabularyAccess`, with a common
vocabulary snapshot. They are not admitted to a persisted governed catalog.
Each size has one exact relevant
meaning, two meanings with the same label, 7/47/97 related variations and the
remaining unrelated concepts. The broad term retrieves 10/50/100 candidates.
For each size and four source shapes it warms 12 calls, then measures 120
sequential calls on the detached English-3 index. Each call checks that the
complete decision and evidence equal the baseline; the fixture also checks
the exact presented relevant and competing identities and unmatched outcome.
Retrieval time is measured inside `DeterministicMatching`; total matching time
includes retrieval, evidence and classification. The index is built once per
size outside measured calls. Its single build observation is not a percentile.

| Concepts | Shape | Retrieved | Outcome / presented | Median / p95 / p99 / max ms | Retrieval median / p95 ms | Calls/s |
| ---: | --- | ---: | --- | --- | --- | ---: |
| 100 | exact relevant | 10 | AMBIGUOUS / 1 | 0.105 / 0.273 / 0.462 / 3.597 | 0.041 / 0.119 | 5,025.3 |
| 500 | exact relevant | 50 | AMBIGUOUS / 1 | 0.043 / 0.061 / 0.067 / 0.075 | 0.014 / 0.025 | 21,504.6 |
| 1,000 | exact relevant | 100 | AMBIGUOUS / 1 | 0.045 / 0.148 / 0.397 / 0.433 | 0.019 / 0.078 | 13,338.7 |
| 100 | competing label | 10 | AMBIGUOUS / 2 | 0.068 / 0.115 / 0.136 / 0.212 | 0.017 / 0.031 | 12,172.1 |
| 500 | competing label | 50 | AMBIGUOUS / 2 | 0.065 / 0.090 / 0.104 / 0.776 | 0.018 / 0.027 | 12,997.4 |
| 1,000 | competing label | 100 | AMBIGUOUS / 2 | 0.047 / 0.216 / 0.287 / 0.379 | 0.017 / 0.081 | 13,086.6 |
| 100 | broad related | 10 | AMBIGUOUS / 3 | 0.054 / 0.251 / 0.379 / 2.107 | 0.008 / 0.042 | 9,932.5 |
| 500 | broad related | 50 | AMBIGUOUS / 3 | 0.091 / 0.156 / 0.479 / 0.702 | 0.012 / 0.028 | 8,981.7 |
| 1,000 | broad related | 100 | AMBIGUOUS / 3 | 0.139 / 0.177 / 0.340 / 0.465 | 0.052 / 0.076 | 8,083.4 |

The absent shape returned UNMATCHED with zero proposals at all three sizes;
its 120-call samples and percentiles are retained in the log. The exact
relevant shape remains AMBIGUOUS with one proposal because the technical input
lacks independent corroboration; it is not misreported as a strong decision.
The measured throughput is validated-loop operations per measured wall-clock
second; the timed loop includes a decision and evidence equality assertion
and its allocations. It is not pure matcher throughput or multi-client
capacity. Process CPU is in the log but its Windows sampling
resolution yields zero for several short groups. The probe did not measure
process RSS, peak heap, serialized response bytes, persistent catalog access,
canonical uniqueness admission or semantic association generation. Index build
times (39.044, 38.845 and 23.694 ms) are one observation each after earlier
JVM work and cannot establish a scaling trend. Historical application-level
English-3 benchmarks are **NOT_COMPARABLE** with this detached synthetic index.

| Batch | Disposition for remaining qualification |
| --- | --- |
| A — Discovery scalability | **NOT_RUN.** The accepted four-offering fixture is retained; governed 10/50/100/250-offering datasets and measured scoped/runtime-aware searches have not been constructed. The configured 256 joined-tuple, 256-resource grant and 8,192-triple projection bounds must be accounted for before the 250-offering case can be interpreted. |
| B — Semantic Engine scalability | **PASS for the detached English-3 matching probe; NOT_RUN for the full batch.** The 100/500/1,000-concept measured calls preserve deterministic identities, outcomes and evidence. Persistent catalog retrieval, uniqueness and association phase measurements remain absent. |
| C — registration lifecycle | **NOT_RUN.** The accepted live acquisition fixtures remain available, but network, normalization, qualification, confirmation, publication and unchanged-reuse phase timings have not been separated. |
| D — concurrent workloads | **NOT_RUN.** No measured 1/4/8/16-client mixed read/write campaign, contention or resource peak is established. The configured Discovery concurrency maximum is two and listener rate admission is ten searches per minute; higher client levels require reporting expected throttling separately. |
| E — comparison | **NOT_COMPARABLE** for historical latency claims; the current detached matching observations establish only a synthetic baseline. The remaining environment, response-size, memory and concurrent throughput record is **NOT_RUN**. |

This focused probe shows no semantic error or measured production regression,
so no production optimization is justified. It does not support definitive
Checkpoint 8 PASS. Checkpoint 9 and AR.8/AR.9 were not begun. Checkpoints 10
and 11 retain their reserved scope, and the complete reactor was not run.
Independent critical-change review of this benchmark and its evidence found
two presentation issues: the class comment counted three rather than four
shapes, and the original throughput wording omitted loop validation overhead.
Both were corrected and independently confirmed. The review does not qualify
the unexecuted batches. `git diff --check` found no whitespace error. No
staging, commit, push or physical Git index verification was performed.

## Checkpoint 8 Batch A — governed Discovery scalability and limit finding

The maintainer accepted the detached English-3 probe above as PASS within its
scope; it was not rerun. This Batch A execution starts from clean `main` at
`82a9d89d32b6ac7acf84763af4e95d64a205aff3`. The retained four-origin
packaged fixture was extended only for qualification. Each new OpenAPI, MCP or
A2A technical revision uses its installed source assignment, provider
authentication, immutable admission, semantic qualification, fresh independent
human confirmation and governed publication. The baseline Native offering
remains active. No active graph is injected. The fixture checks each private
qualification before confirmation and each durable publication after it.
The final 10-offering measurement additionally traverses every Registry
listing page, derives expected offering IRIs from Native and retained
publication evidence, compares them with the exact mixed Search result, and
checks the exact OpenAPI source-scoped result. A Native runtime lease supplies
the live availability probe, whose result must contain exactly that offering.
Each new qualification also checks the intended canonical capability,
parameter and output identities before confirmation.

The command is `AR72_BATCH=CP8A10; python -X utf8
tests/packaging/verify-four-origin-canonical.py`, with
`JAVA_HOME=C:\Users\fazzini\.jdks\temurin-27.0.1.0.2` and its `bin` first on
`PATH`. It ran the packaged module jars with `-Xmx3g` on the previously
recorded 24-logical-processor workstation. The final [10-offering log](evidence/ar-7-2/ar72-cp8-discovery-10-final.log)
has SHA-256 `d853d8d4253500cd90dd790d39e53767bb8838761ce3b7b14179e09f50e60d82`.
The installation contained one Native and three offerings from each acquired
origin. The consumer had 24 exact resources; publication expansion added 54
generated resources per acquired origin, for 186 distinct scoped resources.
Ten warm-up calls preceded 120 measured serial calls per operation. The
measured interval covers the application Discovery operation, excluding JVM
startup, fixture publication, result identity checks and JSON serialization.
Throughput includes those checks and serialization. Response sizes are Gson
representations of the Java result, not HTTPS wire bytes. Peak heap is the sum
of pool peaks reset before each operation group, an upper proxy whose peaks
need not be simultaneous. Process RSS is a 5 ms `psutil` sample peak over the
whole measurement JVM, including setup; it reached 446,722,048 bytes. Process
CPU covers the entire process during each group. No CPU isolation or forced GC
was used.

| Operation, 10 offerings | Median ms | p95 ms | p99 ms | Max ms | Validated calls/s | Mean response bytes | Process CPU ms | Peak heap bytes |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Mixed four-origin Search | 125.472 | 148.687 | 171.702 | 185.016 | 7.81 | 30,418.6 | 21,687.500 | 152,518,144 |
| OpenAPI source-scoped Search | 37.116 | 61.349 | 62.762 | 63.374 | 23.19 | 9,875.7 | 5,921.875 | 142,243,992 |
| Describe | 38.859 | 59.017 | 66.598 | 68.022 | 23.82 | 469.0 | 5,921.875 | 140,245,848 |
| Runtime-aware Search, one live Native lease | 79.891 | 231.142 | 258.903 | 262.527 | 7.56 | 1,777.7 | 16,203.125 | 142,735,536 |
| Publication eligibility revalidation | 11.062 | 15.903 | 17.983 | 23.522 | 83.48 | 4.0 | 1,390.625 | 138,231,064 |

Each group had zero unexpected errors and zero timeouts. Every measured
maximum was below the existing 2,000 ms Discovery deadline. This establishes
the deadline only for the 10-offering workload. The earlier preliminary
[scale run](evidence/ar-7-2/ar72-cp8-discovery-scale.log) preserved the first 10-offering
observations and a 50-offering `DISCOVERY_LIMIT`; its SHA-256 is
`b879c53f7355277fd9133d3ed75bded023fdf853dd9075f61d37da690d126cca`.
The final 10-offering run supersedes those preliminary latency values. A first
50-offering diagnostic read only one 16-item Registry listing page and failed
its fixture assertion; pagination was corrected before the final diagnostic.

The separate `AR72_BATCH=CP8A50` [diagnostic run](evidence/ar-7-2/ar72-cp8-discovery-50-diagnostic.log),
SHA-256 `b3af9386bcdb05f705f0665643ace027499f71c9330ec6724cb057b03a427d6f`,
created 50 governed active registrations: one Native, 17 OpenAPI, 16 MCP and
16 A2A. It did not repeat the 10-offering measurements. Its complete paged
Registry read counted 24 exact consumer resources plus 278 active generated
OpenAPI resources, 262 MCP and 262 A2A resources: **826 distinct resources**.
Mixed Search returned `DISCOVERY_LIMIT` in
`SemanticRegistry.publishedGeneratedResources` before the candidate query or
8,192-triple projection. OpenAPI source-scoped Search also returned
`DISCOVERY_LIMIT`; that origin alone expands beyond 256. The expected limit
rejections are the final diagnostic result, not request timeouts or unexpected
publication errors. The diagnostic JVM's sampled peak RSS was 443,895,808
bytes, including setup. No successful 50-offering latency distribution exists.

| Limit | Nature and Batch A observation |
| --- | --- |
| 256 joined tuples | `max-candidates` is configurable only within a hard maximum of 256. The 10-offering query passed. The 50-offering query never reached the join, so this bound is not qualified at 50. |
| 256 scoped resources | Fixed code bound after exact grants expand to active generated resources. It is the demonstrated blocker: 186 at 10 and 826 at 50; even one 50-offering origin exceeds it. It cannot be raised through installation configuration. |
| 8,192 projected triples | Fixed `DiscoveryService.describe` budget. The 10-offering searches passed. The 50-offering search stopped earlier, so this bound is not qualified at scale. |
| Discovery concurrency | Installation setting permits one or two active listener requests. This serial application-service probe does not exercise listener contention. |
| Search rate admission | Shared REST/MCP listener admits ten searches per minute. This direct packaged service probe excludes HTTP/MCP admission and cannot establish sustained listener throughput. |

The additional generated resources persist as independent active publication
members. Under the same consumer scope and immutable 256 bound, adding more
offerings cannot make 100 or 250 mixed four-origin offerings visible. Those
suggested sizes were therefore **NOT_RUN** after the measured 50-offering
failure; constructing more governed publications would not provide a valid
Search sample. This is a supported-contract scalability limit, not a measured
latency regression. The earlier small fixture and historical Search sizes are
**NOT_COMPARABLE** with the present governed 10-offering response. No
production optimization was made.

**Definitive Batch A disposition: NOT PASS for the requested 10/50/100/250
enterprise scalability envelope.** The 10-offering subcase is PASS within its
measured boundary; 50 is a reproducible limit rejection, and 100/250 are
unqualified. The focused maintainer decision is whether the supported
Discovery envelope should remain bounded at this resource scope, in which
case the Batch A enterprise workload must be revised explicitly, or whether
to authorize a targeted change to the existing publication source index and
resource projection so request-specific candidates can be evaluated without
materializing every generated resource in the consumer grant. Any such change
must preserve exact authorization, canonical meaning, publication eligibility,
evidence integrity and the 2,000 ms deadline, then receive fresh packaged
qualification. Raising the numeric cap alone has not been qualified against
the downstream tuple, triple and response budgets. No new architectural
component is proposed. The remaining Checkpoint 8 batches and Checkpoints
9–11 were not begun; the complete reactor was not run.
Independent critical-change review checked the packaged fixture, final log
counts and latency calculations, and the limit interpretation. It found two
assertion gaps: exact single-lease runtime visibility and canonical target
identity on every added technical publication. Both were corrected. The
affected 10-offering measurement and 50-offering diagnostic were rerun with
those assertions and are the final evidence cited above. Earlier failed
fixture and diagnostic runs remain preserved in the workspace. The complete
task diff passed `git diff --check`. No staging, commit, push or physical Git
index verification was performed.

## Checkpoint 8 Batch A — indexed Discovery scalability remediation

**Final Batch A disposition: ACCEPTED WITH DOCUMENTED MAINTAINER EXCEPTION.**
The maintainer accepted the achieved first-release scalability and directed a
stop to further optimization and benchmarking. This is not an unconditional
2,000 ms PASS: cold 250-offering Search timed out on repeated attempts, and
the 250-offering runtime-aware and acquired-revalidation groups did not finish
under the final harness. Checkpoint 8 remains IN PROGRESS; no later batch or
checkpoint was begun.

The approved remediation retains the Registry, Persistence, Semantic Engine
and publication source index. Search selects trusted published candidate
groups for the requested sources and capability, packs them into bounded
projections, evaluates all selected results under one 256 joined-tuple budget,
then applies deterministic global ranking and the requested result maximum.
Describe resolves the requested resource and its dependency closure. Current
membership, source ownership, row authorization, acquired qualification and
contract/supplement validity, reviewer and publisher authority, runtime pins
and committed-head consistency are checked before disclosure. Budget and
deadline failures return errors rather than successful partial results. A
fixed four-worker, 32-queue projection pool and verified immutable historical
vocabulary cache remain in the implementation. No numeric production limit or
new architectural component was added.

An independent critical review found that an earlier benchmark used the
Native-only eligibility lookup on an acquired offering. That sample was
invalidated. The corrected path carries the trusted indexed registration ID
into Search, Describe and runtime publication checks; it binds the ID to the
admitted source and qualified offering. Authorization occurs before private
evidence reads, and RuntimeRegistry calculates eligibility rather than
accepting caller-supplied decisions. Independent review of the corrected
production path found no remaining material security or semantic issue. A
streaming parsing experiment did not resolve cold timeouts and was reverted;
the simpler reviewed model parsing remains in the final implementation.

### Workload and measured results

The existing packaged four-origin harness built governed Native, OpenAPI,
MCP and A2A publications. Its independent ledger verified every registration's
qualification, confirmation and active offering. It checked the exact sorted
mixed and OpenAPI-scoped top 16, truncation, Describe identity and the sole
live Native runtime lease. The 10/50/100 campaign completed five operations
at each size with ten warm-up and 120 serial measured calls per operation,
zero errors and zero timeouts. Its acquired publication-revalidation operation
uses the corrected registration-aware eligibility path. The earlier 90-second
runtime fixture lease expired during the longer 250 campaign; the fixture was
corrected to 600 seconds, within the existing supported 3,600-second limit.
This changes benchmark lease duration, not a production limit.

The final stopped 250 campaign recorded three prewarm timeouts in four attempts
and one Search warm-up timeout. Its 120 measured mixed Search and 120 measured
source-scoped Search calls each returned exact results with zero measured
timeouts or errors. A prior 250 run on the same production code completed a
120-call Describe group with exact identity and zero errors; its later
runtime-aware group failed when the *old fixture lease* expired, so no runtime
measurement from that run is accepted. Neither 250 acquired revalidation nor
runtime-aware Search has a complete final 120-call distribution. The stopped
run has no process RSS peak because its monitor reports RSS only on normal
completion. Repeated separate cold attempts also failed closed with
`DISCOVERY_TIMEOUT`; one diagnostic measured 1,124 ms in source-index selection
and about 835 ms for the first four projections before the deadline. The
cold cause is localized to selection and initial projection work, but JVM,
storage-cache and workstation contributions were not isolated.

| Active offerings | Origin counts Native / OpenAPI / MCP / A2A | Exact grant | Resources under old eager expansion | Complete measured operations | Process RSS peak bytes |
| ---: | --- | ---: | ---: | ---: | ---: |
| 10 | 1 / 3 / 3 / 3 | 24 | 186 | 5 / 5 | 413,642,752 |
| 50 | 1 / 17 / 16 / 16 | 24 | 826 | 5 / 5 | 1,129,336,832 |
| 100 | 1 / 33 / 33 / 33 | 24 | 1,626 | 5 / 5 | 1,016,012,800 |
| 250 | 1 / 83 / 83 / 83 | 24 | 4,026 | 3 / 5 across two runs | UNAVAILABLE (stopped run) |

Every row below has ten warm-up attempts and 120 measured calls. At 250 the
Search row had one warm-up timeout; its measured calls had none. The 250
Describe row is from the earlier partial run; no response or metric from the
lease-expired runtime group is counted. Throughput includes identity checks
and Gson serialization. Response sizes are mean Gson UTF-8 bytes for
successful calls, not HTTPS wire sizes. CPU is per-group JVM process CPU;
peak heap sums memory-pool peaks reset per group and is not a simultaneous
whole-process peak. Percentiles use sorted 120 samples: median is the mean of
indexes 59 and 60, p95 index 113, and p99 index 118.

| Offerings | Operation | Log | Latency ms median / p95 / p99 / max | Validated calls/s | Mean response bytes | Process CPU ms | Peak heap bytes |
| ---: | --- | --- | --- | ---: | ---: | ---: | ---: |
| 10 | search | small | 41.106 / 55.293 / 58.732 / 64.121 | 23.28 | 30,430.7 | 11,265.625 | 119,623,640 |
| 10 | source-scoped | small | 13.169 / 15.949 / 17.581 / 19.070 | 71.38 | 9,875.7 | 2,843.750 | 114,653,864 |
| 10 | describe | small | 16.249 / 19.517 / 20.761 / 21.069 | 60.35 | 469.0 | 3,093.750 | 116,695,296 |
| 10 | runtime-aware | small | 35.277 / 53.476 / 58.245 / 76.342 | 25.74 | 1,777.6 | 6,156.250 | 115,278,184 |
| 10 | publication-revalidation | small | 3.511 / 3.948 / 4.953 / 4.955 | 295.69 | 4.0 | 406.250 | 114,874,528 |
| 50 | search | small | 111.667 / 133.817 / 150.000 / 158.618 | 8.78 | 54,824.7 | 38,640.625 | 566,582,184 |
| 50 | source-scoped | small | 62.441 / 72.379 / 92.957 / 101.502 | 15.69 | 51,656.8 | 10,250.000 | 418,525,584 |
| 50 | describe | small | 57.035 / 60.324 / 62.538 / 63.011 | 17.50 | 469.0 | 7,656.250 | 347,496,304 |
| 50 | runtime-aware | small | 110.490 / 117.231 / 118.223 / 122.939 | 9.00 | 1,777.8 | 29,562.500 | 302,895,600 |
| 50 | publication-revalidation | small | 4.997 / 5.786 / 6.408 / 8.543 | 195.14 | 4.0 | 625.000 | 278,124,816 |
| 100 | search | small | 231.004 / 261.140 / 286.779 / 305.755 | 4.28 | 54,832.7 | 75,156.250 | 485,250,984 |
| 100 | source-scoped | small | 91.761 / 97.857 / 99.627 / 111.767 | 10.76 | 51,658.8 | 20,015.625 | 346,248,656 |
| 100 | describe | small | 109.359 / 181.988 / 184.956 / 187.997 | 8.05 | 469.0 | 15,500.000 | 303,904,368 |
| 100 | runtime-aware | small | 251.262 / 316.869 / 359.763 / 362.095 | 3.87 | 1,777.8 | 68,421.875 | 333,242,360 |
| 100 | publication-revalidation | small | 8.304 / 12.092 / 13.339 / 17.687 | 111.33 | 4.0 | 1,078.125 | 317,517,056 |
| 250 | search | stopped 250 | 699.156 / 796.522 / 860.885 / 886.457 | 1.44 | 54,841.9 | 227,015.625 | 536,827,952 |
| 250 | source-scoped | stopped 250 | 627.910 / 742.294 / 794.496 / 795.754 | 1.84 | 51,673.6 | 138,781.250 | 414,540,896 |
| 250 | describe | earlier 250 | 293.274 / 437.383 / 457.504 / 465.779 | 3.22 | 469.0 | 38,390.625 | 398,162,792 |

The 250 mixed request had 250 eligible offerings and returned the exact first
16 with `truncated=true`; the OpenAPI-scoped request returned the exact first
16 of 83 OpenAPI offerings with no other origin. These are governed
publications, not injected active-graph subjects. The 10/50/100 groups and
the completed *warmed* 250 Search, source-scoped Search and Describe groups
are qualified within their stated direct application-service envelope.
Cold 250 Search, 250 runtime-aware Search and 250 acquired revalidation are
**partially qualified or unqualified**, as detailed above. No 250 process RSS
claim is made. A timeout returned an error; no incomplete response was
accepted as complete.

Measurements used explicitly selected Temurin 27.0.1.0.2+1, `-Xmx3g`,
Windows 11 Pro, Intel Core Ultra 9 275HX (24 logical processors), and
68,137,205,760 bytes RAM. There was no CPU isolation or forced GC. Process
RSS was sampled every 5 ms over each normally completed measurement JVM.
The deadline remained 2,000 ms. The old eager 256-resource installation
boundary is removed: the 250-offering installation contains 4,026 distinct
resources under that expansion. This demonstrates capacity, not a numerical
latency improvement against the old implementation.

| Existing limit | Batch A finding |
| --- | --- |
| Installed resources versus exact grant | 250 governed offerings and 4,026 old-expanded resources were installed; the exact consumer grant stayed at 24 of the configured maximum 256. The source index has no 256-publication collection cap. |
| Candidate evaluation | One request-wide 256 joined-tuple limit remains. This fixture did not hit it; larger tuple counts are unqualified and fail closed. |
| Semantic projection | Each projection remains at most 256 resources and 8,192 asserted triples. The retained 250 installation required 18 projections of 238–254 resources. Exact triple headroom was not measured; a dense dependency closure can still fail closed. |
| Returned results | The configured maximum is 32 and these requests asked for 16. The maximum is distinct from installation capacity. All evaluated results are ranked before paging. |
| Deadline and concurrency | The request deadline is 2,000 ms. The four-worker queue is bounded at 32 tasks. Direct serial warmed Search was measured; cold 250 Search had timeouts. Listener admission and concurrent runtime churn were not qualified here. |
| Listener admission | The installation default is one concurrent Discovery request, configurable to two; shared Search admission is ten per minute. This direct packaged service benchmark does not measure HTTP/MCP admission. |

### Evidence, limits and decision

Reproduce the affected-module package with `JAVA_HOME` explicitly set to
`C:\Users\fazzini\.jdks\temurin-27.0.1.0.2` and its `bin` first on
`PATH`: `mvn -o -B -q -pl libraries/karabakom-server -am -DskipTests package`.
The [build log](../../libraries/karabakom-server/target/cp8a-acquired-final-build.log)
exited zero (SHA-256 `17b6e6239c3064a662bb9910dd09f9b8771959b1e73eee79f8f71c75a7100c00`).
Run the existing `tests/packaging/verify-four-origin-canonical.py` with
`AR72_BATCH=CP8AREMEDIATION`, `AR72_CP8_DIR` set to the retained installation,
and `AR72_CP8_STOP_AFTER=100` for the [10/50/100 full log](../../libraries/karabakom-server/target/cp8a-acquired-final-small.log)
(SHA-256 `288cd18b7f45144f81b37cbcd292c5a17a8aaed86ed8bcfcb483a5af5b675870`).
The stopped [250 log](../../libraries/karabakom-server/target/cp8a-acquired-final-250.log)
(SHA-256 `18aa8ac0c9692629c57edac8a68783fc92d04f83d477d45ecb91259fde23c5ef`)
contains its prewarm and two complete groups. The earlier
[250 partial log](../../libraries/karabakom-server/target/cp8a-acquired-250-lease-patch-miss.log)
(SHA-256 `aa0e083d0d7925912d8fb6b4ad3c40e4ea3b27f997f8dcb25fbae216a38e7a4a`)
contains the qualified Describe group and the invalid lease-expired runtime
attempt. The [cold diagnostic](../../libraries/karabakom-server/target/cp8a-acquired-250-cold-summary.log)
(SHA-256 `3d64d64820f5eaa1b683d15b4327c8ca73ba74ade4116a75c9f8b11021011601`)
records the selection and projection timings. The compact
[evidence manifest](evidence/ar-7-2/ar72-cp8a-remediation-final-evidence.log) indexes
the accepted and failed observations separately.

Accepted earlier snapshot-race evidence showed a concurrent head change
failing closed and a fresh Search returning the new exact head. The accepted
source-index audit covered withdrawal, successor, source isolation and reopen.
Their logs remain [snapshot race](../../libraries/karabakom-server/target/cp8a-snapshot-race-final.log)
and [source-index audit](../../libraries/karabakom-server/target/cp8a-index-withdrawal-final.log).
The earlier focused registry/persistence regression and final source review
remain in the evidence record; those tests were not rerun after the acquired
eligibility correction under the maintainer's stop instruction. The complete
reactor was not run.

Historical latency comparison is **NOT_COMPARABLE**. Earlier response sizes,
eligibility behavior, harness revision and unsynchronized workstation
conditions differ; the old 50-offering eager expansion failed before any
latency sample, and no accepted prior 100/250 packaged distributions exist.
The values above form a current baseline within the measured conditions.

The maintainer accepts Batch A **with a documented exception** for cold-start
timeouts and the remaining 250-offering qualification gaps. The first release
may use the achieved source-index capacity improvement within the qualified
workloads. Further Discovery optimization is deferred to the post-first-release
roadmap; no new threshold was invented or approval inferred for cold requests.
Checkpoint 8 remains IN PROGRESS, and Checkpoints 9, 10 and 11 retain their
prior scope. No staging, commit, push or physical Git index verification was
performed.

## Checkpoint 8 continuation — focused regression and B–E assessment (2026-12-12)

The maintainer's **ACCEPTED WITH DOCUMENTED EXCEPTION** Batch A decision above
is retained. Discovery scalability and cold-start benchmarking were not
repeated; further optimization remains deferred to the post-first-release
roadmap. This continuation started from clean `main` at
`02472bad5d5c888f72db91790597e38134dfdb69`. Commands used offline Maven
and explicitly selected Temurin 27.0.1.0.2. No complete reactor ran.

### Final eligibility regression

The first focused Server-reactor package selected `StoreTest`,
`PersistenceExecutionTest`, `RegistryTest`, `DiscoveryRequestTest`,
`DiscoveryReleaseTest` and `MemoryRuntimeStoreTest`. It was **FAIL**: 70
Persistence, five Discovery and ten Runtime invocations passed, but one of 21
Registry tests failed. `RegistryTest#nativeHttpAdmissionReachesDurablePendingConfirmation`
showed that `includeUnavailable=true` Search disclosed a Native offering after
the reviewer's live approval grant was removed. [Failed log](evidence/ar-7-2/ar72-cp8-focused-regression.log),
SHA-256 `405e44158cc0855ac8966245df783d5c2e3239e1892e943dc62a59fd42535712`.

`DiscoveryService` now batches Registry publication eligibility for either
Search mode and rejects an ineligible offering before the runtime publication
result can make it visible. The exact registration ID from the trusted candidate
group remains bound to that check. The failing test and Discovery request and
release tests passed after correction; the affected package built.
[Correction log](evidence/ar-7-2/ar72-cp8-regression-correction.log), SHA-256
`5480af720bdc70962b025c6035cadcfbeebabeaca382546c86dcdafde8e994b9`.
The final focused Server-reactor package selected the six suites above plus
`RegistrationTest#concurrentHttpIntakeAndIndependentRestart`. It **PASS**ed:
70 Persistence and 37 Server invocations, zero failures, errors or skips;
Maven 2:53. [Final regression log](evidence/ar-7-2/ar72-cp8-final-focused-regression.log),
SHA-256 `d4034072945dfd799b206323e93ddcbfcbb2e91dc77a6807592e4d301c15bcf2`.
This is focused qualification, not a complete-reactor result.

### Final Batch A–E dispositions

| Batch | Disposition | Executable evidence and limit |
| --- | --- | --- |
| A — Discovery scalability | **ACCEPTED WITH DOCUMENTED MAINTAINER EXCEPTION; REUSED within its recorded inputs.** | The accepted [Batch A evidence and decision](#checkpoint-8-batch-a--indexed-discovery-scalability-remediation) establish governed capacity and the completed warmed workloads. Cold-start timeouts and incomplete 250-offering runtime-aware Search and acquired revalidation remain explicit exceptions. The later eligibility correction changes Search work, so Batch A latency figures are not attributed to the corrected implementation. No Discovery scalability benchmark was repeated. |
| B — persistent catalog, uniqueness and association | **Recommend acceptance with a documented measurement exception. PASS for bounded functional regression; NOT_RUN for persistent-catalog operation latency at scale.** | The accepted [English-3 100/500/1,000-concept probe](#checkpoint-8--remaining-qualification-english-3-scale-probe) is **REUSED**: its detached matcher, fixture, policy and ontology inputs are unchanged. Fresh Temurin 27 `CatalogRegistryTest,CapabilityUniquenessTest,CanonicalResolutionTest,EnglishCatalogAssessmentTest` passed eight tests, zero failures/errors/skips; suite times were 7.023, 4.618, 4.501 and 5.324 seconds. [Batch B log](evidence/ar-7-2/ar72-cp8-batch-b-focused.log), SHA-256 `ec2540eb7a7487ba5cf248b78021f4008b357862f1a5f8997260adbe2e6bf0a3`. These are whole-fixture durations, not catalog lookup, uniqueness decision or association percentiles. The accepted 250-offering Batch A installation proves governed publication capacity, but did not separately time those B operations. |
| C — registration and qualification lifecycle | **PASS for representative four-origin packaged lifecycle.** | The existing packaged `CP6E` fixture completed acquisition, evidence checks, private qualification, independent confirmation and publication for Native, OpenAPI, MCP and A2A; it also checked incomplete MCP acquisition, restart, source failure isolation and pin change. An opt-in driver marker measured each child-JVM wall phase. The Native SDK startup-and-qualification child took 8,471 ms. Acquired `acquire` child runs, which include automatic qualification, took 5,355–6,359 ms; `pending` state-verification child runs took 1,615–1,861 ms; `confirm` child runs took 2,799–3,121 ms. These include startup, storage open and fixture checks, not isolated service latency or concurrent throughput. [Batch C log](evidence/ar-7-2/ar72-cp8-batch-c-lifecycle.log), SHA-256 `b170d461c2b6fe9a12b9059f545baec78c84092c01e89e32f541503b259b3139`. |
| D — bounded concurrency and resources | **Recommend acceptance with a documented measurement exception. PASS for exercised boundaries; NOT_RUN for mixed-client load and process RSS.** | `RegistrationTest#concurrentHttpIntakeAndIndependentRestart` passed two simultaneous exact-key requests and six simultaneous bounded requests with expected idempotence and admission responses. The four-worker `MemoryRuntimeStoreTest` passed 16/128/1,024 lease create, renew, lookup, concurrent renew and expiration workloads; at 1,024 leases its concurrent-renew phase took 6.066 ms in this run. Eleven tests passed, zero failures/errors/skips. [Batch D log](evidence/ar-7-2/ar72-cp8-batch-d-concurrency.log), SHA-256 `0ffe2e781716f9e5da2a1d1bf7adedcbcfc8ab8e5ebbf9dc4b64d7f43deed4cd`. These are separate representative registration and in-memory Runtime workloads, not a combined Discovery/registration benchmark or whole-process memory peak. |
| E — final performance assessment | **PASS for evidence consolidation; recommend Checkpoint 8 acceptance with documented maintainer exceptions.** | Batch A remains accepted within its recorded warmed workload and cold-start exception. The corrected four-origin packaged lifecycle and focused regression demonstrate correct operation, including live grant revocation. No fresh 10/50/100/250 Discovery latency is claimed for the corrected code. Historical latency is **NOT_COMPARABLE** because fixtures, response sizes and eligibility work differ. Persistent-catalog per-operation latency and mixed-client process consumption remain **NOT_RUN**; no unconditional performance PASS is claimed for those workloads. |

Independent critical-change review traced Discovery candidate and registration
binding, Registry eligibility, TDB2 publication indexes and Runtime pins. It
found no remaining material correctness, security or semantic defect after the
regression correction. It identified a performance caveat: when RuntimeRegistry
also has a Registry dependency, runtime-aware Search can perform eligibility
reads in both Discovery and Runtime. The accepted Batch A latency figures
therefore remain evidence for their recorded build and cannot be promoted to
timings for this corrected path. No speculative optimization follows from that
observation. Review was static and does not replace executable checks.

**Final recommendation: accept Checkpoint 8 with documented maintainer
exceptions** for the outstanding persistent-catalog scalability measurements,
mixed-client concurrency and resource-consumption measurements, and the
previously accepted Discovery cold-start and 250-offering limitations. Defer
those performance qualification activities to the post-first-release roadmap.
This recommendation does not convert the unmeasured workloads to PASS or extend
the earlier latency figures to the corrected code. The focused regression,
independent review and packaged lifecycle evidence support preserving the
correctness correction and the existing security, semantic and governance
checks. **Checkpoint 8 remains pending maintainer acceptance; AR.7.2 and AR.7
remain IN PROGRESS.** Checkpoint 9 is not authorized by this recommendation;
AR.8/AR.9 were not begun. Checkpoints 10 and 11 retain their reserved scope.
No additional benchmark or complete reactor ran. No staging, commit, push or
physical Git index verification was performed.

## Checkpoint 8 — definitive maintainer acceptance

The maintainer definitively **ACCEPTED WITH DOCUMENTED MAINTAINER EXCEPTIONS**
the consolidated Batch A–E evidence above. Preserve the final acquired
eligibility correction, the successful focused regression and the accepted
Batch A measurements within their recorded inputs. Outstanding persistent
catalog scalability, mixed-client concurrency and resource consumption, and
the previously accepted Discovery cold-start and 250-offering limitations are
deferred to the post-first-release roadmap. No unmeasured workload is an
unconditional PASS, and the earlier Discovery latency samples are not
attributed to the corrected implementation. No further performance
optimization or benchmark is authorized in this checkpoint. Checkpoint 9 is
separately authorized for historical compatibility; Checkpoints 10 and 11
remain reserved.

## Checkpoint 9 — historical compatibility qualification (2026-12-12)

Checkpoint 8 is definitively accepted as recorded above. This qualification
started from clean `main` at `2185aadbdc39352125014a3edc8c5b36e44eaf11`,
selected Temurin 27.0.1.0.2 explicitly and used existing retained and packaged
fixtures. No complete reactor or performance benchmark ran. No persisted
format, ontology, policy contract or migration mechanism changed.

### Retained originals and provenance

The retained AR.4 originals in
`C:\Users\fazzini\karabakom-compatibility\ar5-from-ar4-3241a70\originals-matched`
and `archives-final` matched all 326 `fixture-manifest.json` SHA-256 values
before and after execution. On disposable copies, `python -X utf8 -B
tests/packaging/verify-upgrade.py qualify . <originals-matched>
<archives-final>` exited zero for `karabakom.example`, banking,
manufacturing, insurance and cross-domain. Each format-1 profile passed
direct logical comparison, application reopen, exact Native receipt replay,
unauthorized and changed-byte replay rejection, archive verification, cold
restore, a new isolated write and another reopen. Original snapshots,
composition and archive digests were preserved. [Five-profile log](evidence/ar-7-2/ar72-cp9-retained-five.log),
SHA-256 `84405af0feb750276efd76b1f63b7e89f9cbce2f4f5298c0b556df13e9220b72`.
The focused `--acquisition-evidence --profiles karabakom.example` form also
exited zero and verified the retained immutable AR.4 acquisition receipt and
original bytes. [Retained acquisition log](evidence/ar-7-2/ar72-cp9-retained-acquisition.log),
SHA-256 `25357fe30491a3075b5d1a3079603e8c8c593eab803b55e06d2e1d7705faa9b3`.
The harness opened only disposable copies; neither retained originals nor
archives were rewritten.

These AR.4 installations predate the unified AR.7 qualification,
confirmation and four-origin publication lifecycle. Their successful replay
does **not** establish that they contain historical AR.7 qualification
records, canonical catalog decisions or published source indexes. The original
Step 18.3 installations remain unavailable under the previously accepted
historical exception; their direct check is **NOT_RUN**.

### Governed four-origin history and fallback

The current packaged `CP7AC` fixture is a **newly generated equivalent
installation**, not a retained historical original. Its final Temurin 27 run
exited zero. Native, OpenAPI, MCP and A2A qualification, independent
confirmation, publication, exact canonical identities and source membership
survived process reopen and cold archive restore. The fixture retained an
unconfirmed OpenAPI record, an incomplete MCP triage record and a withdrawn
OpenAPI successor; it compared exact immutable records, history, source index,
Discovery, Describe and consumer authorization before and after restore.
Fresh independent confirmation on one restored copy published the pending
offering without changing the prior four. A separate interrupted copy
preserved its confirmation and four visible offerings until reconciliation
published exactly once. [Final packaged log](evidence/ar-7-2/ar72-cp9-four-origin-preindex-final.log),
SHA-256 `175fe49a1b2bc0150b302cb853b188539701afe652f65ecfc91f1b0aad8d6c85`.

The same run exercised the supported **pre-index technical-source read
fallback** in a separate disposable copy. It exported the newly generated
installation, verified the three exact OpenAPI/MCP/A2A source-index subjects,
removed only those index-subject quads, computed a new archive digest, then
restored and logically verified that synthetic archive. After reopen, the
four-origin Discovery and effective-index checks passed by reading retained
registration and publication evidence. Confirming the pending OpenAPI
registration then restored only OpenAPI's physical source-index subject; a
post-publication export asserted that MCP and A2A remained without index
subjects. This proves fallback and publication-time backfill for the edited
equivalent fixture, not for an unavailable pre-index historical original.

The existing governed legacy Native publication fixture exposed one
correctness defect after the Checkpoint 8 batched-eligibility change. Its
single-offering eligibility was true after reopen, but batched eligibility
was false solely because manual publication predates the Native registration
index. [Reproduction log](evidence/ar-7-2/ar72-cp9-legacy-fallback-repro.log), SHA-256
`ea8c4cad2e1e9db4bab3773684f9c12e09348162f9632a2417d80e986de3d5c1`.
The batch now calls the same deadline-bound eligibility reader as the
single-offering path, passing a trusted indexed registration when present and
retaining the established no-index fallback for legacy manual publication.
The focused legacy-history test and live reviewer-grant-revocation test both
passed after correction, as did Discovery request/release tests: seven
selected invocations, zero failures/errors/skips; affected package succeeded.
[Correction log](evidence/ar-7-2/ar72-cp9-legacy-fallback-corrected.log), SHA-256
`20cf60fd3ec2b34b5985c1bc320ab6ed73b82fa43b75befe81299a52fc3cedc1`.
The fallback relies on trusted active store membership and the exact consumer
grant. It does not create a registration, infer a confirmation or bypass the
full qualification and live-authority checks for indexed AR.7 publications.
The final focused fixture also issued an authorized, explicitly unbound
Discovery request after reopening the manual publication and observed its
original offering. The same run repeated the live reviewer-revocation negative
case: seven selected tests passed with no failures, errors or skips.
[Final legacy Discovery log](evidence/ar-7-2/ar72-cp9-legacy-discovery-final4.log), SHA-256
`66172e61bcc2ccb8dbc47b5c85496cf75f974a674adef303e7510fa1680042cf`.
Earlier fixture attempts used the wrong storage interface at compile time or
the default binding-required request against an unbound legacy offering;
their failed logs are retained and are not counted as production failures.

### Disposition by historical claim

| Claim | State | Boundary |
| --- | --- | --- |
| Retained format-1 installations, Native registrations and immutable acquisition evidence | **PASS** | Five actual AR.4 originals, five original archives, manifest and focused acquired-receipt run above. Reopen, exact replay, rejection and cold restore were executable on disposable copies. |
| AR.7 Native, OpenAPI, MCP and A2A qualification, publication, confirmation, withdrawal and successor history | **PASS for newly generated equivalent fixtures** | Final four-origin packaged restore, interruption, reconciliation and exact-history checks above. No retained pre-AR.7 original contains these later records. |
| Historical semantic catalog revisions and canonical identity | **REUSED for generated-fixture scope** | Accepted `CatalogRegistryTest` and `CanonicalResolutionTest` exercise original and successor revisions; the fresh four-origin run retains two canonical identities across reopen and restore. This does not claim that the AR.4 originals contain AR.7 catalog decisions. |
| Publication source indexes and pre-index fallback | **PASS for generated and edited equivalent fixtures** | Current source membership, synthetic pre-index read fallback, exact three-index removal and OpenAPI-only physical backfill are checked in the final packaged log. A retained original with pre-index AR.7 technical publications is unavailable. |
| Historical global-policy fingerprints | **NOT_RUN on a retained global-digest AR.7 publication; accepted Checkpoint 5 policy exception retained** | The Checkpoint 5 contract requires a changed old global digest to fail closed and undergo fresh qualification and independent confirmation. No record was migrated or relabeled, and the AR.4 originals cannot prove this later policy transition. |
| Discovery, authorization and publication eligibility after historical reopen | **PASS for generated four-origin and legacy manual Discovery; NOT_RUN for four-origin AR.4 originals** | The final packaged run checks current indexed publications and private isolation after reopen/restore; the final focused request checks unindexed manual Search after reopen and live reviewer revocation. Retained AR.4 replay checks authorization but predates four-origin Discovery. |

Independent critical-change review inspected the retained-fixture provenance,
global-policy exception, manual Native fallback and synthetic pre-index
archive. It identified the missing legacy batch regression and required a
physical backfill assertion; both were added and passed. Its final review
found no demonstrated remaining security, semantic or governance defect in
the scoped correction. The available evidence supports **recommending
Checkpoint 9 acceptance with the stated historical-fixture limitations**,
not an unconditional compatibility claim for unavailable pre-AR.7 records.
Checkpoint 9 remains pending maintainer acceptance; AR.7.2 and AR.7 remain
IN PROGRESS. Checkpoints 10 and 11, AR.8 and AR.9 were not begun. No staging,
commit, push or physical Git index verification was performed.

## Checkpoint 9 — definitive maintainer acceptance

The maintainer definitively **ACCEPTED WITH DOCUMENTED HISTORICAL-FIXTURE
LIMITATIONS** Checkpoint 9. Preserve the legacy manual-publication eligibility
correction, retained AR.4 originals and archives, executable five-profile,
acquisition, four-origin and fallback evidence above, and the accepted
Checkpoint 5 global-policy compatibility exception. Unavailable pre-AR.7
originals and Step 18.3 installations remain explicit limits; generated
equivalent fixtures are not retained historical originals. Checkpoint 10 is
separately authorized. AR.7.2 and AR.7 remain IN PROGRESS; Checkpoint 11,
AR.8 and AR.9 are not authorized.

## Checkpoint 10 — cleanup inventory and first focused batch (2026-12-12)

The entry tree was clean on `main` at
`e391c8d4612286da1f49a9df1cb6ea8d9880535f`. Read-only Git inspection
disabled optional locks; no staging, commit, push, branch change or physical
index verification occurred. Temurin 27.0.1.0.2 was explicitly selected.

| Measure | Before | After this batch |
| --- | ---: | ---: |
| Production Java files / physical lines | 178 / 28,441 | 178 / 28,441 |
| Test Java files / physical lines | 84 / 21,708 | 84 / 21,708 |
| Active Maven modules | 10 root entries, 12 ontology children | unchanged |
| External runtime JARs in Server `target/lib` | 59 | 59 |
| Removed classes / methods / resources | 0 / 0 / 0 | 0 / 0 / 0 |
| Documentation files excluding logs | 204 | 205, including the log inventory |
| Qualification logs (tracked baseline) | 215 at repository root | 210 in one evidence directory, including two new essential logs; eight superseded/diagnostic logs under ignored `target/` |
| Repository files (tracked baseline versus current working tree) | 1,308 | 1,305, including 208 relocated historical logs, two new essential logs, helper and inventory manifest |
| Java source lines / packaging Python source-line delta | 50,149 / baseline | 50,149 / +29 |

The root and ontology POMs are the authoritative module inventories. The
215 tracked root logs were audited against repository text references: all
126 cited logs were relocated without byte changes to the single
`docs/analysis/evidence/ar-7-2/` directory, and every report link was updated.
Independent review found that 82 uncited logs included material failure and
success evidence, so they were retained in the same versioned directory.
Seven logs were removed from the versioned tree after individual assessment:
`ar72-acquired-withdraw-multioffering-diagnostic3.log` and
`ar72-cp5a-repackage.log` are byte-identical to retained cited logs;
`ar72-acquired-withdraw-compile4.log`,
`ar72-acquired-withdraw-compile6.log` and
`ar72-acquired-withdraw-compile7.log` are
earlier successful builds superseded by the cited final Registry package and
regression run; `ar72-cp8-scalability-compile.log` and
`ar72-remediation-package.log` contain only Maven launcher warnings, without
test or build verdicts. The seven remain recoverable under ignored
`libraries/karabakom-server/target/checkpoint-10/unreferenced-logs/`.
[The checksum inventory](evidence/ar-7-2/log-inventory.json) records every
former root log and disposition. Two new essential Checkpoint 10 logs are in
that evidence directory; the redundant first SDK attempt is under ignored
`target/`. The working tree has zero root logs. Relative to the entry
inventory, the repository contains three fewer files and 212,598 bytes of
superseded historical logs have left the versioned tree. The inventory hashes
the checked-out log bytes, including Windows CRLF endings where present.
`.gitattributes` now disables text conversion for consolidated logs to preserve
those recorded bytes on later checkouts; earlier root Git blobs may have LF
endings and therefore a different byte hash. Packaging Python
source increased by 29 physical lines to centralize reactor-based selection.
No Java source line changed.
Physical deletion of the eight transient logs under ignored `target/` was
blocked by command policy after absolute-path validation; these files remain
local and are excluded from the repository-file reduction claim.

The three retired library directories `karabakom-discovery`,
`karabakom-registration` and `karabakom-runtime` contain only ignored `target`
output and have no tracked files or active root-POM entry. Their removal was
blocked by command policy, so the directories remain. The retired
`karabakom-ontology-duration` directory is absent; its stale IDE encoding
entries and the three retired-library entries were removed. The root POM's
finance-only description was corrected to describe the consolidated platform.

Five confirmation drivers now select library artifacts from root-POM entries
and fail if an active JAR is absent. Other packaging drivers now derive
optional ontology modules from the ontology POM. The Native SDK packaging path
uses active libraries instead of naming retired artifacts. No production,
semantic, policy, fixture or dependency content changed. The historical
`verify-upgrade.py` support for an old registration module is retained because
that harness inspects historical reactors.

**PASS:** Syntax parsing covered all 19 packaging Python scripts. The new
helper resolved nine active library JARs, ten active ontology artifacts
including native, and nine optional sector modules. The four-origin packaged
lifecycle passed on Temurin 27 with registration, qualification, confirmation,
publication and Discovery checks. The default run did not execute the
Checkpoint 9 pre-index fallback branch. See [the Checkpoint
10 log](evidence/ar-7-2/ar72-cp10-four-origin.log), SHA-256
`aee8db5ad5f46ef2e61c758bdab28ab469c43070cafc4f2be604eeaaaa92f3bf`.
`git diff --check` passed.
Independent static review found no concrete security or compatibility defect
in the library inventory change and identified the ontology and IDE remnants
corrected above. It also identified the missing Native SDK branch check and
the overbroad fallback claim, which was narrowed. The review does not
establish a complete cleanup audit. A final independent evidence audit found
no remaining concrete retention or link defect: 215 former-log checksums
matched, all 144 Markdown log links resolved, and the seven exclusions had
documented duplicate or supersession grounds.

**FAIL:** The focused `verify.py --sdk-native-only` run reached the `auto`
approval replay, where the provider SDK returned `STALE` while the historical
driver expected `APPROVED`. A diagnostic repeat confirmed the exact result;
its temporary assertion detail was reverted after diagnosis. The redundant
initial log is under ignored `target/`. [Material diagnostic
log](evidence/ar-7-2/ar72-cp10-sdk-native-diagnostic.log), SHA-256
`d3b6f064236ba6e38cbaf38c8fcedaff56c432c1f35e56542d567bbfc57d9e68`.
The cause of the stale replay requires contract and fixture investigation.
No Native SDK branch PASS is claimed.

**NOT_RUN:** focused Maven module tests (no production Java changed), full
reactor (reserved for Checkpoint 11), and a complete dependency and
documentation-reference audit. No production code, dependency, compatibility
adapter, fixture, historical log or document was deleted without reachability
and evidence analysis. This first batch does not support Checkpoint 10
acceptance. The recommended disposition is **continue Checkpoint 10**.

## Checkpoint 10 — documentation simplification continuation (2026-12-12)

The entry tree was clean at `469cfbc4cf519407ade1f8414e5b98703ff668b1` on `main`. This continuation audited all 177 Markdown documents under `docs/` and classified each in the [document inventory](archive/inventory.json) as an active development specification, engineering standard, architectural decision, supported API or semantic contract, essential qualification evidence, or superseded/redundant historical documentation. The inventory records each baseline path, byte count and SHA-256. The baseline was 177 Markdown documents and 3,318,057 bytes, including 100 analysis reports. The result is 120 Markdown documents and 2276672 bytes, including 43 analysis reports. Fifty-seven historical analysis reports were removed from the active tree and retained byte-for-byte in the [historical archive](archive/historical-analysis-2026-12-12.zip), SHA-256 `128f9d5c8ff4c642604bcd0a66ff8b9ae56a18338490aa074fb976faa8e4e537`. The ZIP is 404,800 bytes. Every archived member's SHA-256 was checked against the inventory after writing. The archived reports remain recoverable by member name and baseline Git commit. The inventory hashes describe the entry snapshot; intentionally edited retained documents have later working-tree bytes.

The 43 retained analysis reports are linked from active documentation or belong to the current AR.7 qualification sequence. This retains acceptance decisions, reproducibility details, compatibility evidence and test baselines in their historical context. Fifty-two references from retained reports to archived members now link to the ZIP and name the exact member. The current documentation route in the engineering index, `AGENTS.md` and the implementation-strategy skill points agents to ADR 0032 and the owning lifecycle, API and semantic contracts. The distinct Registration API, Runtime Registry and Semantic Registry specifications remain separate because they own different supported boundaries; the Semantic Discovery specification is the entry point for their unified lifecycle. No supported API, ontology artifact, production source, test baseline or qualification log was removed.

The three retired library directories have zero tracked files and contain only ignored `target` build output. Removal was attempted after resolving each absolute path within `libraries/` and checking for other entries. Command policy rejected the recursive removal, so these exact local paths remain for manual removal: `C:\Users\fazzini\git\karabakom\libraries\karabakom-discovery`, `C:\Users\fazzini\git\karabakom\libraries\karabakom-registration`, and `C:\Users\fazzini\git\karabakom\libraries\karabakom-runtime`. They are absent from the active reactor.

**PASS:** all 57 archived members match their recorded SHA-256, the archive SHA-256 matches the inventory, and `git diff --check` passes. A link scan of retained `docs/` Markdown found 751 local links and ten unresolved historical source links in retained acceptance reports pointing into the already retired library source trees; those links predate this continuation and are not active implementation guidance. **NOT_APPLICABLE:** semantic artifact and production behavior checks, since neither changed. **NOT_RUN:** Maven and packaged qualification, reserved for the later full gate. Author self-review found no new missing Markdown target other than those ten pre-existing historical source links. This documentation continuation reduces active document count and size but does not close the earlier Native SDK `STALE` fixture failure or qualify Checkpoint 10 as a whole. Checkpoint 11 was not begun.

## Checkpoint 10 — final cleanup investigation and focused correction (2026-12-12)

The maintainer accepted the documentation consolidation above and reserved physical removal of the three retired local module directories. The entry tree was clean on `main` at `a501ea23a6b912637a4bf10b67e0cd5fdd4b5874`; the logical staged inventory was empty. No branch change, staging, commit, push or physical Git index verification occurred. All Java commands selected Temurin 27.0.1.0.2. Checkpoint 11 and the complete reactor were not run.

### Native SDK result

The earlier `STALE` result was a current receipt-projection defect, not permission to restore the older approval workflow. The packaged `auto` fixture deliberately exercises the historical, explicitly configured automatic Application rule. Its Registry validation and approval succeeded under the global registry policy, but `RegistrationService.status` compared that pending decision to a newer provider-scoped qualification policy. The same service's idempotent submit replay already used the global policy. The status path now uses that same global policy for the legacy decision fallback. Acquired and Native AR.7 qualification status still comes from its qualification record, and publication still rechecks its own exact policy, reviewer, source and semantic dependencies. The change neither grants approval nor overrides stale policy. A regression assertion now checks both provider status and exact submit replay at `APPROVED` for automatic and human-approved Native registrations.

### Repository-wide audit and metrics

| Measure | Before | After |
| --- | ---: | ---: |
| Production Java files / physical lines | 178 / 28,441 | 178 / 28,434 |
| Test Java files / physical lines | 84 / 21,708 | 84 / 21,711 |
| Removed production classes / methods / fields / resources | 0 / 0 / 0 / 0 | 0 / 0 / 0 / 0 |
| Root Maven module entries / active library POMs | 10 / 9 | 10 / 9 |
| Direct non-test library dependency declarations / unique external artifacts | 47 / 18 | 47 / 18 |
| Packaged external Server runtime JARs | 59 | 59 |
| Tracked repository files | 1,250 | 1,250 |

All 178 production Java files were inspected by class-name reachability and private method/field scans, followed by source inspection of candidates. The sole class without another Java source reference is the documented and packaged `org.karabakom.setup.Setup` command-line entry point. The apparent single-call private methods are method references. The only apparent single-use private fields are Java serialization identifiers. Sixteen production interfaces have uses outside their declarations; 35 private constructors were checked, including intentionally uninstantiable utility classes. The two library `src/main/resources` files are retained: the Native SDK loads its terms resource, and the mapping schema is a retained distribution/qualification resource. The root and library POMs, package inventory, Server runtime directory and retired-name references were checked. The remaining `verify-upgrade.py` reference to the old registration module is required for historical reactor detection. No other retired module artifact appears in an active POM.

One Checkpoint 8 `CP8_ELIG` timing print and its three timer locals had no consumer or contract. They were removed from `SemanticRegistry`; the separate Discovery measurement probe used by the packaged performance driver was retained. No public type, method, field, constructor, interface, dependency, ontology artifact, serial form, or packaged resource was removed without reachability evidence. The 47 direct non-test dependency declarations and 59 packaged external runtime JARs remain unchanged because this audit did not establish a safe removal. The Maven dependency analyzer was attempted offline but could not read Java 27 class-file major version 71; this tool result is **NOT_RUN**, not evidence that every dependency is used. Analyzer log: `libraries/karabakom-server/target/checkpoint-10/dependency-audit.log` is temporary and ignored.

### Verification and disposition

| Check | State | Evidence and scope |
| --- | --- | --- |
| Selected module package build with tests skipped | **PASS** | Registry, Server, SDK and required modules built with Temurin 27; ignored `target/checkpoint-10/native-sdk-build.log`, SHA-256 `baf36da8f604a4809b97104cee30873127ccd0f9aa1da2895897cf5c024665d4`. |
| Standalone packaged Native SDK | **PASS** | `python -X utf8 -B tests/packaging/verify.py --sdk-native-only`; historical automatic Application, staged manual approval/publication, provider-only SDK classpath, exact replay, rejection, restart and runtime checks exited zero. Ignored `target/checkpoint-10/native-sdk-focused.log`, SHA-256 `c61bd3b95c5291bd451576190f53cb468f8d9f0e1f52348d7437347fdadb57d2`. |
| Focused policy and Native qualification regression | **PASS** | Four selected `RegistryTest` methods passed before the new assertion; ignored `target/checkpoint-10/native-policy-tests.log`, SHA-256 `2d288de45eeacfd8ea55507438ffc401d347cccfca90c1662a1264dcfc6029a0`. |
| Final Native receipt regression | **PASS** | Three selected `RegistryTest` methods passed with the new automatic and human-approved status/replay assertions; ignored `target/checkpoint-10/native-status-regression.log`, SHA-256 `816b3f70ebb8b1d8fe1db98b9e6ff5f59c36f404ace97fa64f1e0948eddc55b3`. |
| Source diff and logical Git state | **PASS** | Author self-review of all changed production and test lines, `git diff --check`, unchanged `main`/HEAD and empty staged inventory. |
| Independent review of this final change | **NOT_RUN** | No independent reviewer was available in this execution; author self-review is not independent critical-change review. |
| Complete reactor and Checkpoint 11 Full Qualification | **NOT_RUN** | Explicitly excluded by the maintainer from Checkpoint 10. |
| Semantic artifacts and persisted format | **NOT_APPLICABLE** | Neither changed. |

The focused SDK failure is corrected without weakening governance. The dead-code audit removed the one demonstrably obsolete instrumentation fragment; the dependency and public-resource inventories found no justified further removal. This is a focused Checkpoint 10 cleanup result with an independent-review gap, not Checkpoint 11 acceptance or AR.7.2 Full Qualification. AR.7 and AR.7.2 remain IN PROGRESS.

## Checkpoint 11 — final full qualification (2026-12-13)

The maintainer **ACCEPTED WITH DOCUMENTED LIMITATIONS** Checkpoint 10 and
authorized this final qualification. Its cleanup, documentation consolidation,
production dead-code audit and Native SDK receipt correction are accepted. The
Java 27 class-file incompatibility of the offline Maven dependency analyzer is
a tooling limitation, not dependency-use evidence; no further speculative code
or dependency reductions were attempted. The independent review missing from
Checkpoint 10 was transferred here and remains an open gate.

The entry tree was clean on `main` at
`ddbe778f5c3a0accee69282f496b2c8ab733af67`. Java commands selected
`C:\Users\fazzini\.jdks\temurin-27.0.1.0.2` explicitly through `JAVA_HOME`
and `PATH`; Maven was 3.9.11. The level is Full Qualification. Temporary
command logs were written under ignored `tests/packaging/target/checkpoint-11/`;
essential results and failed boundary evidence were retained in
[`evidence/ar-7-2/`](evidence/ar-7-2/). No staging, commit, push, branch
switch or physical Git index verification occurred.

| Check | State | Final evidence and interpretation |
| --- | --- | --- |
| Complete clean Maven reactor and ordinary regression | **PASS** | `mvn -o -B clean verify`: all 23 reactor projects succeeded in 4:45; 973 tests in 73 classes, zero failures, errors or skips. This includes semantic, security, persistence, Registry and Server regression on the Checkpoint 10 correction. [Reactor log](evidence/ar-7-2/ar72-cp11-reactor.log), SHA-256 `786b538f7b456b0f02e2e2dd3a733d9089de388e46f2c1650aa05332e18d1199`. |
| Mandatory production-duration publication timeout | **PASS** | The `extended-timeout` focused profile ran the tagged Registry test in 122.3 seconds; Maven succeeded in 2:06. [Log](evidence/ar-7-2/ar72-cp11-extended.log), SHA-256 `9a5a0ee094a0f5326461364f547c719c8640eb6de03f6370c52536645309506d`. The ordinary reactor and this duration are separate. |
| Current packaged Native, OpenAPI, MCP and A2A lifecycle | **PASS** | An isolated fresh `verify-four-origin-canonical.py` run published all four independently authenticated origins, exercised pending and rejected decisions, Discovery and unchanged-state checks, and exited zero. [Final log](evidence/ar-7-2/ar72-cp11-four-origin-isolated.log), SHA-256 `69db4d2c7df516cbcd9663aa23143b649569a7d82d925e5c295caf5e757d2080`. An earlier concurrent attempt failed with `DISCOVERY_TIMEOUT` during A2A pending Discovery while two other packaged campaigns ran; its [failed log](evidence/ar-7-2/ar72-cp11-four-origin.log) is retained. The isolated success resolves this acceptance run but does not establish a concurrency performance bound. |
| Packaged independent Native SDK consumer | **PASS** | `verify.py --sdk-native-only` exited zero with provider-only SDK classpath, automatic and human-approved Native receipt replay, independent restart, rejection and runtime checks. It exercises the final Checkpoint 10 receipt correction in a packaged consumer. [Log](evidence/ar-7-2/ar72-cp11-sdk-native.log), SHA-256 `01deae3f32e713b824fab10ff297acb1336984b4aa3bf93628081469c2042d2b`. |
| Packaged authorization, governance, semantic dependency and source index | **PASS** | Fresh `AR72_BATCH=CP5A`, `CP5B`, `CP5C` and `CP5D` runs each exited zero, covering policy activation and revocation, stale technical dependencies and reassessment, principal separation and isolation, effective source-index membership and reopen. [A](evidence/ar-7-2/ar72-cp11-CP5A.log), [B](evidence/ar-7-2/ar72-cp11-CP5B.log), [C](evidence/ar-7-2/ar72-cp11-CP5C.log), [D](evidence/ar-7-2/ar72-cp11-CP5D.log). Reactor semantic tests and the four-origin result additionally cover current qualification, confirmation and Discovery meaning. |
| Retained historical compatibility and recovery | **PASS** | Fresh five-profile `verify-upgrade.py qualify` on the retained AR.4 originals and archives exited zero. Direct logical comparison, authenticated receipt replay, reopen and cold restore ran on disposable copies for `karabakom.example`, banking, manufacturing, insurance and cross-domain. [Log](evidence/ar-7-2/ar72-cp11-historical.log), SHA-256 `741343f94945472b594b020cf5c0ebe782921ea8b74cf762dd1a45a735287d1c`. Original Step 18.3 installations remain unavailable under the accepted exception. |
| Legacy full packaged driver and separate Discovery driver | **FAIL** for these drivers; downstream sections **NOT_RUN** | The unmodified full `verify.py` stopped at its older Native fixture: `EXCEPTION_TRIAGE` where that rehearsal requires a confirmable qualification. [Log](evidence/ar-7-2/ar72-cp11-packaged.log). Standalone `discovery/qualify.py` stopped before Discovery when its legacy synthetic provider submission returned `RESOURCE_DENIED`. [Log](evidence/ar-7-2/ar72-cp11-discovery.log). The passing current four-origin and focused packaged drivers cover their stated boundaries, but neither failure is silently counted as a complete run of the older driver. No production correctness defect was demonstrated by these fixture failures. |
| Independent critical-change review, including the Checkpoint 10 correction | **NOT_RUN** | No independent reviewer was available in this execution. Author self-review inspected the Checkpoint 10 `RegistrationService.status` policy-identity change, its Registry assertions, and the removed unconsumed `SemanticRegistry` timing fragment against the current contract and full result set; it found no demonstrated defect. Self-review does not satisfy this gate. |
| Deferred performance scalability campaigns | **NOT_APPLICABLE** to this authorized run | The maintainer explicitly excluded repeating these campaigns. Prior accepted measurements retain their original limitations; they are not represented as fresh Checkpoint 11 performance results. |

Evidence reuse was limited to already accepted exception descriptions and
historical scope statements. Fresh reactor, timeout, current four-origin,
packaged governance, SDK and retained-original compatibility results were
obtained because the Checkpoint 10 Registry change altered the final production
artifact. No new functionality, speculative refactoring, dependency reduction
or production correction was made in this checkpoint. The final task diff is
this qualification record and its retained logs; `git diff --check` passes.

**Recommended disposition: NOT PASS for Checkpoint 11 and AR.7.2 at this
checkout.** The independent critical-change review remains missing, and the
legacy full packaged and standalone Discovery drivers did not complete their
later sections. The current AR.7 packaged lifecycle, independent SDK consumer,
governance regressions, restart and historical recovery have the positive
results stated above. Preserve all earlier maintainer exceptions, including
the unavailable original Step 18.3 installations, pre-AR.7 history limits,
AR.6 residuals, Checkpoint 5 global-policy compatibility and accepted
performance measurement limits. AR.7 remains IN PROGRESS. AR.8 and AR.9 were
not begun.

## Checkpoint 11 — targeted final qualification closure (2026-12-13)

This continuation starts from clean `main` at
`9ded4afde8b1b7840c69a9082ed5de72d23fdff5` and preserves the successful
Checkpoint 11 evidence above. Only packaging Python fixture drivers and this
record changed. Java sources, POMs, dependencies, semantic artifacts, runtime
configuration and the explicitly selected Temurin 27.0.1.0.2 environment are
unchanged. The clean 23-project, 973-test reactor and extended-timeout results
above are **REUSED** without rerunning Maven. Deferred scalability campaigns
were not repeated. New packaged commands ran sequentially, with temporary
output under ignored `tests/packaging/target/checkpoint-11/` and essential
logs retained here.

### Legacy fixture diagnosis

The full `verify.py` Native packet represents an older machine-key input with
no demonstrated accurate property in the selected Native ontology. Its
`UNRESOLVED_SEMANTIC_TARGET` and `EXCEPTION_TRIAGE` are correct private
qualification outcomes. Substituting `identifierScheme` as a property or
restoring `VALIDATE`/`APPROVE`/`PUBLISH` would misstate meaning or bypass the
current lifecycle. No production semantic-matching defect was demonstrated.
The default driver remains intact; its later registry and sector sections
are still unqualified. The four current purpose-built packaged confirmation
drivers passed: [Native](evidence/ar-7-2/ar72-cp11-closure-native-confirmation.log),
[OpenAPI](evidence/ar-7-2/ar72-cp11-closure-openapi-confirmation.log),
[MCP](evidence/ar-7-2/ar72-cp11-closure-mcp-confirmation.log), and
[A2A](evidence/ar-7-2/ar72-cp11-closure-a2a-confirmation.log). Each runs
private qualification, independent confirmation and publication. They do
not establish the old sector contract assertions.

The standalone Discovery fixture omitted the distinct application assessor,
uniqueness and publisher identities now required by the supported lifecycle.
Its generated configuration now grants each only its required operation and
exact fixture resources, with standard catalog read; no `DECLARATION` grant
or production authorization change was added. The focused `authority-banking`
rerun advanced past provider submission, then correctly failed at the old
`govern()` approval call with `ASSOCIATION_CONFIRMATION_REQUIRED`. [Focused
log](evidence/ar-7-2/ar72-cp11-discovery-authority-focused.log), SHA-256
`7fa0c906ddcaa25a3017fb6add5cdacd3c6a2f8eaadad8bff8d941f2581c7564`.
The remaining scenarios were not run and are not retired by this result.

### Remaining packaged results

| Check | State | Evidence and scope |
| --- | --- | --- |
| Current acquired four-origin lifecycle and cold restore | **PASS** | Sequential `AR72_BATCH=CP7AC; python -X utf8 -B tests/packaging/verify-four-origin-canonical.py` exited zero. Acquired OpenAPI, MCP and A2A sources joined Native in a current governed installation; exact index reconciliation and cold restore passed in a separate installation. [Log](evidence/ar-7-2/ar72-cp11-closure-cp7ac.log), SHA-256 `c5ad4e58c372dc223367dedf0f5acfb894473ad97814501ef120e3655bc98df8`. |
| Native, OpenAPI, MCP and A2A packaged independent confirmation | **PASS** | The four dedicated confirmation drivers above each exited zero, sequentially, against final artifacts. This supplements the already passed shared four-origin and SDK runs. |
| Five-profile packaged setup, security intake and persistence reopen | **PASS** | The explicit `verify.py --setup-persistence-only` mode ran the existing setup and persistence sections for `karabakom.example`, manufacturing, insurance, cross-domain and banking without the obsolete Native registry rehearsal. All five reported create and reopen results and the process exited zero. [Log](evidence/ar-7-2/ar72-cp11-closure-setup-persistence.log), SHA-256 `b6393a0d9462d79f11f66d930cc5fbc014c1da855703448581f6d428c4b368af`. Default behavior and its failure evidence remain intact. |
| Legacy full packaged registry, sector contracts and standalone Discovery scenario matrix | **NOT_RUN** for downstream checks | The default packaged driver remains stopped by accurate Native triage, and the standalone Discovery driver is stopped by its superseded approval sequence after the narrow grant correction. Current drivers cover four-origin lifecycle, authorization, semantic qualification, restart and cold restore. No fresh equivalent was established for every sector contract and standalone Discovery assertion. These checks remain open. |
| Independent critical-change review | **PASS**, scoped static review | A separate reviewer agent inspected the final Checkpoint 10 receipt projection, Discovery eligibility fallback, retained historical replay correction, new fixture grants, setup/persistence mode and final packaged evidence. It found no demonstrated production defect or authorization relaxation. It specifically confirmed current four-origin cold-restore coverage and identified the remaining sector/Discovery coverage gap. This review does not substitute for unrun packaged scenarios. |
| Python fixture syntax and changed-path hygiene | **PASS** | AST parsing of both edited Python drivers and `git diff --check` succeeded. The setup/persistence mode completed its selected execution; the focused Discovery run confirmed its new grants advance admission and that independent confirmation remains enforced. |

Previously accepted maintainer exceptions remain as recorded above. No
production code, ontology, dependency or authorization rule changed, and no
correctness defect was demonstrated that would justify one. No staging,
commit, push or physical Git index verification occurred.

**Definitive recommendation: Checkpoint 11 NOT PASS; AR.7.2 NOT PASS; AR.7
remains IN PROGRESS.** Independent critical-change review is now satisfied,
and the fresh current packaged confirmation, acquisition, recovery, setup and
persistence results close those specific gaps. Sector-specific packaged
contracts and the standalone Discovery scenario matrix still need
contract-aligned executable coverage before full acceptance. AR.8 and AR.9
were not begun.

### Residual coverage reconciliation (2026-12-13)

The 17 selectable cases in `tests/packaging/discovery/qualify.py` are:

| Cases | Meaningful residual assertions | Current disposition |
| --- | --- | --- |
| `authority-banking`, `authority-native`, `authority-insurance`, `authority-manufacturing`, `authority-cross-domain` | Sector-specific authority role and scope, issuer separation, publication, invalidation, conflict, exact grants and recovery. | **NOT_RUN**. General authorization in CP5A–D is **REUSED** only for its shared boundary. The focused banking attempt stopped at the obsolete approval call before these assertions. |
| `new-edition-review` | New ontology edition, grouped duration, mapping review and edition-specific positive and negative searches. | **NOT_RUN** for the combined packaged claim. Reactor semantic rules retain their component evidence. |
| `duration-native`, `duration-banking`, `duration-insurance`, `duration-manufacturing`, `duration-cross-domain` | Exact aggregation windows, missing and different durations, temporal basis, grouped members, edition upgrade and cold restore under each selected composition. | **NOT_RUN**. Generic recovery and component semantic evidence do not establish the packaged temporal decisions. |
| `governed-discovery` | Three then four published bindings, pending invisibility, changed snapshot with stable request digest, exact grants, direct invocation and semantic negatives. | Four-origin publication, pending isolation and authenticated Discovery are **REUSED**; the exact four-binding/direct-invocation and negative matrix is **NOT_RUN**. |
| `banking-gold` | Five distinct banking outcomes, principal meaning, policy edition, limited consumer, unrelated purposes and unbound catalog denial. | **NOT_RUN** for the packaged five-provider oracle. |
| `native-review`, `mapping-manufacturing`, `mapping-insurance`, `mapping-banking` | Grouped historical members, selector and container negatives, independent mapping review decisions, expiry and recovery under the selected edition. | **NOT_RUN**. Current association confirmation evidence does not establish mapping review behavior. |

`tests/packaging/discovery/sector_contracts.py` asserts four insurance
input/output pairs (`policyNumber`/`policyReference`,
`coverageCode`/`coverageReference`, `claimNumber`/`claimStatusReference`,
`registerIdentifier`/`undertakingReference`) and two manufacturing pairs
(`plantMachineKey`/`machineReference`, `lotNumber`/`batchReference`) against
active published bindings. The reactor's
`ContractCompatibilityTest.insuranceInputsAndOutputsStayWithTheRequestedContract`
is **REUSED** for the four insurance matching rules on its pinned model only.
The current packaged installation, authenticated runtime instance, HTTPS
Search, active binding and grants remain **NOT_RUN**. Manufacturing additionally
requires batch meaning to be present, rejects cargo meaning, accepts
`ItemBatch` and `Batch`, and rejects `Item` and `belongsToItemBatch` as output
classes. The retained `repeat_batch_class.py` oracle uses an older pinned
composition and cannot qualify the current built artifacts. These current
packaged positive and negative assertions remain **NOT_RUN**.

The standalone fixture's `govern()` still invokes `validate`, `approve` and
`publish`. Current Native intake privately qualifies; an independent human
confirms the exact qualification revision and association digest; the
application publisher then publishes automatically. Replacing the helper
alone would not make generated packets confirmable: positive packets also
need accurate semantic references and authorized catalog evidence.
`UNRESOLVED_SEMANTIC_TARGET` remains a valid private negative triage result.
The four packaged confirmation drivers prove the supported mechanism with
different semantic fixtures. No scenario is retired by this reconciliation;
retirement requires maintainer approval and equivalent executable evidence
for each supported assertion.

**Disposition after reconciliation: Checkpoint 11 NOT PASS, AR.7.2 NOT PASS,
and AR.7 IN PROGRESS.** The independent critical-change review remains PASS.
Sector packaged contracts and the residual Discovery matrix remain open.
AR.8 and AR.9 were not begun.

### Residual fixture implementation attempt (2026-12-13)

The shared standalone driver now uses scoped Registry detail and the Native
`/confirm` route with a human reviewer credential. Confirmation requires an
independent expected association oracle; the driver fails closed when none is
provided. The Native description generator now supplies schema-backed input
and output selectors, avoiding the earlier generic technical qualification
failure. Mapping-only packets are excluded from that schema addition.

Sequential focused `governed-discovery` attempts advanced from
`QUALIFICATION_FAILED` to `UNRESOLVED_SEMANTIC_TARGET` on the operation, then
the input property after an accurately described capability was installed
with the existing steward catalog mechanism in a disposable diagnostic
installation. The catalog mechanism cannot author a parameter property:
its available definition kinds are capability, class and concept, while the
matcher requires a property or datatype for this input position. The
diagnostic catalog seed was removed from the task diff rather than assigning
an unrelated installed property or confirming a different association. The
first representative scenario has **FAIL** evidence in ignored
`tests/packaging/target/checkpoint-11/residual-governed-discovery-*.log`;
no standalone scenario or sector contract gained a PASS result. Earlier
accepted Checkpoint 11 evidence and the independent review remain intact.

The independent fixture review identified two issues: missing independent
association comparison before confirmation and schema additions on mapping-only
packets. Both were corrected in the task diff. Its review did not certify the
still unqualified positive fixture. Checkpoint 11 and AR.7.2 remain **NOT
PASS**; AR.7 remains **IN PROGRESS**. No production code, ontology distribution,
dependency or authorization policy changed. AR.8 and AR.9 were not begun.

The maintainer selected replacement with an existing qualified fixture. That
replacement is not yet integrated into the standalone driver. The final focused
run on the current diff, recorded in ignored
`tests/packaging/target/checkpoint-11/residual-governed-discovery-final-attempt.log`,
still ended in private `UNRESOLVED_SEMANTIC_TARGET` on the operation. This is a
negative triage observation, not a positive scenario PASS. No sector contract
or other residual scenario was executed after this result.

### Qualified work fixture execution attempt (2026-12-13)

The representative `governed-discovery` path now generates provider-owned
packets from the qualified Native work description and provisions
`OrchestrateInternalWork` and `WorkReceipt` through the same steward catalog
mechanism. Exact per-provider resources and an independently written
CAPABILITY, OUTPUT, PARAMETER target oracle are supplied before Native
confirmation. The installation selects the native composition required by
that qualified association. The old loan-key packet remains negative triage
evidence above; no loan identifier or principal meaning was assigned to work.

Sequential Temurin 27 focused runs reached three independently confirmed,
published work providers with active runtime instances. The first three
appeared in authenticated Discovery as `conditional`, with
`CONTRACT_PROJECTION_INCOMPLETE` and `GOVERNANCE_EVIDENCE_UNESTABLISHED`, rather
than as compatible results. The scenario therefore **FAILS** its positive
Discovery and direct-invocation acceptance criteria before submitting the
fourth provider. Evidence: ignored
`tests/packaging/target/checkpoint-11/residual-governed-discovery-work-attempt.log`,
SHA-256 `093c5913ea8e9789b24fab2c03b16d8caacba4313d6f6ea74d781272d1b110e2`.
No work fixture PASS, remaining-scenario PASS or sector-specific semantic
equivalence is claimed. The exact unresolved fixture contract is the
consumer-visible projection of the two published contract parameters and a
governed usage/access declaration for a compatible work request. The accepted
Native fixture established qualification and capability Discovery, but did
not itself establish compatible contract matching or direct invocation in
this standalone scenario. AR.7.2 remains **NOT PASS**.

### Targeted Native semantic Discovery integration (2026-12-13)

The representative `governed-discovery` scenario now **PASSES** on Temurin
27.0.1.0.2. This supersedes only the failed work-fixture observation above;
its log and all previously accepted qualification evidence remain intact.
The Native compiler's retained publication contains deterministic
`:published:meaning` references, but the technical-only candidate index and
Native-empty generated-source projection previously omitted them. The
correction projects only references in trusted retained publication evidence
whose original subject is in the submitted Native packet and owned by the
provider. The indexed publication eligibility check now recognizes an
original Native offering with its retained realization assertion. Discovery
still checks current active membership and exact consumer resource grants.

Contract comparison now resolves an authorized, typed SemanticReference to
its recorded canonical term for direct `meaning` requests. Legacy direct
reference identity, local designations and reviewed directional mapping
selection remain supported. The work request supplies the input slot's
declared integer datatype. Its independent consumer checks the published
correspondences and provider access declaration before constructing the GET
query and inspecting the selected JSON output. The access declaration is a
separate provider-owned packet published through the existing validate and
human-approve governance path. The application's short-lived publisher
receives declaration authority only when the exact local operator grant
includes it; resource jurisdiction checks continue to apply.

| Check | State | Evidence |
|---|---|---|
| Affected Security and Registry reactor tests | **PASS** | `mvn -o -B -pl libraries/karabakom-security,libraries/karabakom-registry -am test` under Temurin 27 passed before the final Native index filter correction; Security `ResourceServerTest`: 34 tests, Registry: 88 tests, zero failures or skips. Ignored [test log](../../tests/packaging/target/checkpoint-11/native-semantic-projection-tests.log), SHA-256 `7e1e0f8d2fe539131ce240a0606bd5cfde41e3d81929e579762ff575a3d2d006`. Fresh final-input `ResourceServerTest` and `ContractCompatibilityTest` both passed (34 and 12 tests). Ignored [focused log](../../tests/packaging/target/checkpoint-11/native-semantic-projection-focused-final.log), SHA-256 `0b9bbb52f228b9112f28900836ae68b5f9e89bce7864b91f552a0fd691ba12dd`. |
| Packaged four-provider work scenario | **PASS** | `python -X utf8 -B tests/packaging/discovery/qualify.py --scenario governed-discovery` after the final Temurin 27 offline package. Three then four active compatible providers, pending fourth invisible, changed snapshot with stable request digest, exact limited-consumer visibility, four direct authenticated invocations, and wrong output meaning and input datatype excluded. Ignored [scenario log](../../tests/packaging/target/checkpoint-11/native-semantic-projection-final.log), SHA-256 `dc1ff3022628fc53696279c6c41db06e126d32b2a8f156532c7a1385ce8bff1c`. |
| Existing technical-source index and recovery | **PASS** | Fresh `AR72_BATCH=CP5D; python -X utf8 -B tests/packaging/verify-four-origin-canonical.py` on the final package exited zero. Indexed technical publications, successor, withdrawal, audit and reopen checks passed. Ignored [index log](../../tests/packaging/target/checkpoint-11/native-semantic-projection-technical-index.log), SHA-256 `086a53557f7a1c47d76e41f46becf7653892fc880ca192d832fc074132317fb7`. |
| Full AR.7.2 qualification and independent critical review | **NOT_RUN** | This targeted continuation does not qualify remaining residual scenarios or replace the separate AR.7.2 acceptance gates. Independent review was unavailable; the task diff was self-reviewed. |

AR.7.2 remains **IN PROGRESS**. AR.8 and AR.9 were not begun.

### Checkpoint 11 critical review and residual reconciliation (2026-12-13)

The earlier four-provider governed-discovery **PASS** is accepted as executable
evidence for the work contract it actually exercised. It does not establish
banking, insurance, manufacturing, duration, authority, ontology-edition or
mapping-review outcomes. The three prior production corrections remain in
place: retained Native reference projection, canonical contract meaning
comparison, and explicitly granted declaration publication.

An independent critical-change review traced Native candidate generation to
retained publication evidence and the consumer projection. Generated
references require an owned original Native subject, retained qualification
and confirmation, current active published membership and exact consumer
resource grants. Pending, withdrawn, stale and unauthorized publications
cannot enter the projection. Declaration authority remains a separate,
explicit `DECLARATION` permission over the submitted resources; it does not
follow from ordinary technical publication authority. The review found no
defect in these two corrections or in the pinned edition and reviewed mapping
branches of contract comparison. It did find that direct identity comparison
accepted an ungranted HTTPS SemanticReference subject, whereas canonical
comparison already checked its grant. The correction applies the same
reference-visibility requirement to direct identity and to complete contract
projection, without changing term, edition or mapping comparisons. The
independent reviewer rechecked the correction and found no further
demonstrated defect. A focused `ContractCompatibilityTest` run on Temurin 27
passed 12 tests, including positive granted HTTPS identity, negative ungranted
identity and incomplete projection cases.

Sequential packaged Banking Gold Set triage failed before provider admission:
the legacy packet's Native operation target was `UNRESOLVED_SEMANTIC_TARGET`.
An isolated fixture experiment then used the supported steward catalog and
distinct banking labels. Its fresh semantic assessment reported `COMPETING`
for the proposed `loanKey` concept, displaying installed FIBO `Requester` and
`Loan` classes. The governed catalog rejected `ESTABLISHED_NEW_MEANING` with
`AFFIRMATIVE_SEMANTIC_EVIDENCE_REQUIRED`. Rewording the label did not change
that result. This is a semantic adjudication boundary: the fixture cannot
claim a new canonical banking identifier by bypassing that decision or by
substituting work meanings. The unqualified fixture experiment was removed
from the final diff. Its negative logs are retained under ignored
`tests/packaging/target/checkpoint-11/banking-gold-*.log`.

The remaining standalone scenarios and sector contract checks therefore have
no new PASS claim. Their positive Native paths still require independent
sector-specific target oracles and a confirmable governed catalog or installed
ontology association. The existing reconciliation's missing executable
coverage remains open. This section records the blocker without converting
technical association confirmation into governance-only or mapping-only
publication.

| Final-input check | State | Evidence |
|---|---|---|
| Clean Temurin 27 reactor | **PASS** | Sequential `mvn -o -B clean verify`, 6:30 min; updated `ContractCompatibilityTest` 12/12 passed, with Server and protocol regressions in the complete reactor. Ignored [reactor log](../../tests/packaging/target/checkpoint-11/final-reactor.log), SHA-256 `48e573e222ed0cf6ab9d7db6d0dddd02b4c670fdf6a63a39d8faf38ba5df6c7e`. |
| Four-provider governed work Discovery | **PASS** | Sequential packaged `--scenario governed-discovery` on the clean reactor artifacts. Four active providers, exact confirmations, direct invocation and negative meaning/datatype checks passed. Ignored [scenario log](../../tests/packaging/target/checkpoint-11/governed-discovery-final-review.log), SHA-256 `94720fc7b20c68c125359d06587ced2b2243cfab92e5de9d5041c9b7eb35c105`. |
| Production deadline profile | **PASS** | Focused `-Pextended-timeout` Registry test 1/1 passed in 123.2 seconds; profile 2:08 min. Ignored [profile log](../../tests/packaging/target/checkpoint-11/extended-timeout-final-review.log), SHA-256 `6d83516aa548c99a0cf7e793c49ce42cacda5fbc657895472affb5c92538887d`. |
| Banking Gold Set and remaining residual matrix | **NOT PASS** | Banking Native baseline failed with `UNRESOLVED_SEMANTIC_TARGET`; steward catalog experiment was refused at a competing loan-key meaning. Other residual cases were not promoted to PASS. Prior accepted evidence for unaffected campaigns is retained for its original checkout, without claiming final-input coverage. |

At this checkpoint, the outstanding decision was whether the sector's
loan-selection identifier was a distinct canonical concept or a reviewed
existing ontology term, and which admission path established that choice
against the displayed FIBO `Requester` and `Loan` alternatives. The catalog
could not activate the proposed distinct concept while their comparison was
ambiguous. The subsequent maintainer decision is recorded below. AR.7.2
remained **IN PROGRESS**; AR.8 and AR.9 were not begun.

### Maintainer loan-identifier semantic decision (2026-12-13)

The maintainer directed reuse of an appropriate installed property for the
loan-selection identifier and ruled out equivalence to the FIBO `Loan` and
`Requester` classes. The installed OMG Commons 1.3 `Identifiers` ontology
defines `Identifier` as a class and `identifies` as an object property;
neither is the textual value property. `Designators` permits a designation to
have a text value. `TextDatatype` defines `hasTextValue` as a datatype property
that provides a string value, with or without a language tag. Its exact
ontology version IRI is
`https://www.omg.org/spec/Commons/20221101/TextDatatype/`, cataloged in the
`omg-commons` graph. This makes
`https://www.omg.org/spec/Commons/TextDatatype/hasTextValue` a semantically
appropriate candidate for the textual value of an identifier when the
fixture also binds the exact loan identifier scheme, loan subject kind,
`xsd:string` datatype and loan-selection business context. The same property
can represent a customer identifier's text; scheme and subject must keep the
two meanings separate.

This inspection is **not** a qualified association or Banking Gold Set pass.
The current `banking-gold` driver still emits the legacy packet, whose Native
target remains unresolved, and supplies no independent Banking association
oracle to its confirmation call. The approved next admission attempt must
select the installed edition in the fixture composition and grant its standard
read scope, then compare the actual English-3 target decisions with an
independently authored oracle before human confirmation and publication. It
must preserve all five banking outcomes and negative searches. No enterprise
definition of `hasTextValue`, ontology change, matcher change or authorization
rule change is authorized by this decision. The isolated test-only ontology
fallback applies only if an installed property cannot accurately support the
fixture. AR.7.2 remains **IN PROGRESS**.

### Banking Gold Set execution and residual triage (2026-12-13)

The authorized fixture now installs an isolated test ontology through Setup's
distribution index and OASIS catalog. Its exact edition
`https://example.org/karabakom/fixtures/banking/1` imports the selected OMG
Commons TextDatatype ontology. The fixture's `identifierTextValue` is a
datatype subproperty of OMG Commons `hasTextValue`; the loan key retains its
`loanKey` scheme, `loan` subject kind, `xsd:string` datatype, identifier-text
role and loan-inquiry purpose. The customer-key alternative has its separate
scheme and `customer` subject kind. Direct `hasTextValue` was accurate as a
text-value property but its installed English-3 index did not supply the
independent corroboration required for a strong Native field association.
The authorized test-only subproperty supplies that fixture evidence without
changing production ontologies or semantic matching.

The steward seeded five distinct provider capabilities through the governed
catalog. Each Native packet received automatic qualification, and the driver
compared all three qualified targets against an independently authored
provider oracle before confirmation. Policy, access and usage assertions were
published through separate governed validate and approve steps. The test
asserted that admitted but unpublished providers stayed out of Discovery.

| Check | State | Evidence |
| --- | --- | --- |
| Banking Gold Set | **PASS** | `python -X utf8 -B tests/packaging/discovery/qualify.py --scenario banking-gold` exited zero on Temurin 27. Five providers were active and published. The current outstanding principal query matched only `first`; original principal, historical closing, account balance and customer-key queries each matched their distinct provider. Exact policy edition, limited consumer, unbound catalog denial, pending invisibility and wrong purpose, scheme, datatype, output meaning and time basis passed. Ignored [execution log](../../tests/packaging/target/banking-gold-final.log), SHA-256 `91396ba195a6ffce302d1bcd0d573259c98acb1d380f9bc674f054ccc665ba76`. |
| Banking authority continuation | **FAIL**, before confirmation | The final-input [triage log](../../tests/packaging/target/authority-banking-triage.log), SHA-256 `606d6be09f55c1b889d5f25a9f007b0ab502d97e9d25c09467dfd7fa15aa5fe9`, records `UNRESOLVED_SEMANTIC_TARGET` on the obsolete authority Native packet. A disposable adaptation proved that retaining provider-authored governance in a now confirmable Native packet reaches `UNTRUSTED_GOVERNANCE_ASSERTION`. It was removed. The authority assertion must be introduced by a supported governed publication receipt with its complete target, evidence and policy definitions before endorsement; the old combined Native receipt cannot provide this. |
| New-edition review, duration-banking and mapping-banking | **FAIL**, before confirmation | Focused ignored logs [new edition](../../tests/packaging/target/new-edition-review-triage.log), [duration](../../tests/packaging/target/duration-banking-triage.log), [mapping](../../tests/packaging/target/mapping-banking-triage.log) record `QUALIFICATION_FAILED` on their legacy Native fixtures. Their positive assertions and recovery paths were not reached. Other cases sharing these fixtures were not repeated as positive evidence. |

The prior governed-discovery and clean-reactor results retain their stated
scope and were not repeated. The Gold Set does not qualify the remaining
authority, duration, edition, mapping-review or sector contract matrix.
An isolated Banking authority continuation confirmed all four technical
providers with the approved Gold ontology and oracle. Its separate governed
authority packet still failed intake (`PERSISTENCE_FAILURE`) when it repeated
the active version-scoped target definitions. That unfinished path was removed
from the final fixture; it is not authority qualification evidence. The ignored
[trial log](../../tests/packaging/target/authority-banking-governed.log) has
SHA-256 `0d510d21160412b2ed0ca89c10f00797cbd5506c099af2f1c7dd468364657997`.
The final task diff and fixture ontology were self-reviewed, Python syntax
parsing and `git diff --check` passed, and no independent critical review was
available for this continuation.
AR.7.2 remains **IN PROGRESS**; AR.8 and AR.9 were not begun.

### Banking Authority acceptance and ordered residual execution (2026-12-13)

The maintainer accepted the Banking Authority PASS for its demonstrated scope
and directed continuation through the residual scenarios. On committed input
`ee18e747537f19776aa4805bc54aef81e90cbf14`, a fresh Temurin 27.0.1.0.2
packaged `authority-banking` run exited zero. It exercised the qualified
Banking technical packet and independent CAPABILITY, OUTPUT and PARAMETER
oracle; separate governed access, usage and authority receipts; attestation,
conflict and visibility negatives; runtime withdrawal and return; and the
pinned-edition, cold-restore and invalidation checks. This is a Banking
Authority scenario PASS, not acceptance of the full residual matrix. The
ignored [execution log](../../tests/packaging/target/authority-banking-current.log)
has SHA-256 `212a691f24cce1f9fa41d41c67d96ef2abcf2386970532227aacf86f60772646`.

The remaining four Authority scenarios were then invoked sequentially using
`python -X utf8 -B tests/packaging/discovery/qualify.py --scenario NAME` on the
same Java and checkout. Each exited 1 at the first Native packet: its private
qualification state was `EXCEPTION_TRIAGE` with
`UNRESOLVED_SEMANTIC_TARGET` on `operations/urn:demo:A:binding1`. None reached
independent association comparison, confirmation or its Authority assertions.
Their individual evidence is retained in ignored logs:
[native](../../tests/packaging/target/authority-native-current.log)
`cdc7bb9de3be06ed69c8b69e98f6883c018e2d470d1b06194621da50f29ab661`,
[insurance](../../tests/packaging/target/authority-insurance-current.log)
`f48723dea04fad6a16b497cd39e64522e295d0a1fc29acee105ef5ad8906aaab`,
[manufacturing](../../tests/packaging/target/authority-manufacturing-current.log)
`d178858c12f50aaabb273d99760e0f132f08a5d35ac8798c4af77eee5b56220e`,
and [cross-domain](../../tests/packaging/target/authority-cross-domain-current.log)
`0123795881b3e3c45c5d99a6202df623c90019a1724256668824156b4a298075`.
These are **FAIL** observations of obsolete fixtures, not positive Authority
qualification. The independently reviewed binder correction is preserved.
Independent static re-review of the `ee18e74` diff found no demonstrated defect
in its active immutable definition resolution or Banking fixture; its scope
does not extend to the residual cases.

The requested execution order now stops at Authority. Duration, new-edition,
Mapping Review and sector contract scenarios remain **NOT_RUN** on this
continuation. Mandatory final reactor and affected qualification checks are
**NOT_RUN** because the residual scenarios have not passed. AR.7.2 and AR.7
remain **IN PROGRESS**; AR.8 and AR.9 were not begun.

## AR.7.2 definitive residual qualification (2026-12-13)

### Baseline, correction, and code boundary

This qualification started from clean local and GitHub `main` at
`1b412bb7482fec51ac6dbb1b58e9883fa3784b7e`. The final verified implementation is
`4fdbf8b3a1d368cac1f6ea70f58759de809571e8`; the refreshed retained
evidence, this report, and ROADMAP closure are in the subsequent commit. No
Maven reactor source changed after the complete Java 27 reactor.
The subsequent packaging-only fixture edit was verified by direct packaged
execution. Banking
Gold Set, Banking Authority, the binder correction, and AR.7.1 retain their
accepted dispositions for their demonstrated scope.

The four remaining Authority failures shared one obsolete Native fixture
pattern. Their old packets lacked exact current technical schemas, installed
sector meanings, steward capability declarations, and independent target
oracles. The current matcher correctly returned
`EXCEPTION_TRIAGE/UNRESOLVED_SEMANTIC_TARGET`; semantic validation was not
relaxed. The reused fixture builder now installs the appropriate ontology
through Setup, registers a domain-specific packet, establishes its capability
through the steward catalog, pins expected targets independently of matcher
output, and requires a distinct human confirmation and governed publication.
Inventory item count, insurance claim status, manufacturing equipment
temperature, and cross-domain equipment temperature remain separate meanings.
Authority and edition isolation, negative Discovery, ownership, and recovery
assertions remain active.

The same lifecycle modernized Duration and Mapping Review fixtures. The Native
Duration consumer needed exact generated semantic reference grants for its
grouped output; only the intended actor received those grants. The sector
contract rehearsal needed scoped current technical packets, an Insurance
fixture ontology for local datatype properties, installed steward capabilities,
and the same exact issuer, confirmation, restore, HTTPS, and SDK path.
Manufacturing kept IOF and SAREF4INMA semantics; Insurance kept its FIBO,
Insurance, and local business citations. The final sector oracle pins category,
selector, canonical meaning, and edition, and is authored separately from the
matcher result.

Reproducible focused failures also exposed production defects in scalar output
classification, multi-citation and Data citation compatibility, nested Native
association ownership, ontology source selection for a multi-header graph,
and bounded source annotation digests. The smallest corrections are in the
Integration and Registry modules with focused regression tests. Output
citations remain visible and typed even when a query omits its meaning;
an exact visible citation can be selected, while conflicting unselected
canonical meanings remain unresolved. No POM, ontology,
approved ADR, publication control, authorization rule, or architectural
boundary changed. The accepted independent reviewer found no remaining
concrete defect in the final implementation and fixture diff.

### Change impact and evidence reuse

The production delta from `1b412bb` to `4fdbf8b` comprises the six Java
files below. Early residual scenario logs predate some Registry and
Integration corrections; the complete Java 27 reactor finished at 20:10
after the final production edit. The sector command, cross-domain Duration,
CP5A–D/CP7AC, historical, catalog/runtime, and extended checks then ran on
that final production build. The comparison follows the actual selectors,
packet shapes, query fields, and source branches.

| Production change | Affected component and contract | Affected scenarios and required reruns | Basis for retaining other evidence |
| --- | --- | --- | --- |
| `NormalizedTechnicalContract`: bounded `annotationDigests` schema keyword | Integration, technical schema completeness | Sector contracts; already passed after the correction | Authority, Duration, and Review packets do not emit this keyword. |
| `TechnicalMatchingInput`: nested scalar output classification | Integration, technical matching input | Duration and Mapping Review use this path; their later Registry changes require reruns | This correction itself predates the original residual PASS logs. Authority selectors are top-level. |
| `ContractCompatibility`: multiple visible citations, omitted output meaning, Data citation selection | Registry, contract meaning and Data pins | Duration and Mapping Review; rerun. Sector contracts passed after the correction. | Authority positive outputs use `informationRole` with explicit queried meaning and no Data pin. Its negative grouped/Data and mapping probes remain excluded by mismatched pins or absent review witnesses. |
| `MappingCompatibility`: Data citation and mapping endpoint selection | Registry, reviewed mapping witnesses | Mapping Review; rerun | Authority positive searches request no mapping; its negative mapping probe has no approved witness. Duration requests no mapping. |
| `ObservationCompatibility`: Data element citation lookup | Registry, grouped observation assessment | Duration and Mapping Review; rerun | Authority positives are scalar, and their wrong-group negative has a mismatched pin. |
| `SemanticRegistry`: exact nested Native association owner and defining source in multi-header ontology graphs | Registry, confirmed Native publication semantics | Duration, New-edition, and Mapping Review; rerun unless already executed on final build | Authority uses only top-level capability and 5-segment input/output targets, a sole correspondence per selector, and one ontology declaration in each selected fixture graph. Its published references are the same on both paths. |

| Scenario classification | Scenarios | Evidence decision |
| --- | --- | --- |
| **UNCERTAIN / PASS after rerun** | Native and Insurance Authority | Their earlier fixture inputs also lack a recorded equivalence snapshot. Fresh final-code PASS reruns supersede those logs. |
| **UNCERTAIN / PASS after rerun** | Manufacturing and cross-domain Authority | Production branches are unchanged, but their original logs predate shared fixture edits and no recorded input snapshot proves fixture equivalence. Both final-code reruns passed. |
| **AFFECTED / PASS after rerun** | Native, Banking, Insurance, and Manufacturing Duration; New-edition Review; Native, Manufacturing, Insurance, and Banking Mapping Review | Original PASS logs predate changed nested owner or grouped Data/mapping paths. All nine final-code reruns passed. |
| **UNAFFECTED / REUSED** | Cross-domain Duration; Manufacturing and Insurance sector contracts | Each command passed on the final production build; its original result remains valid. |

The complete 23-module reactor ran after the final production and Maven-test
source edit. No subsequent production or Maven-test source changed, so its
983/0/0/0 result is retained. The final extended, CP5A–D/CP7AC, historical,
catalog, and runtime checks likewise ran on final production artifacts and
are retained. A later packaging-only catalog/runtime fixture edit was
compiled and checked directly. An independent critical reviewer checked the
change-to-path classification: nine scenarios reach affected production paths,
and the four Authority fixture inputs cannot be proven equivalent to their
earlier runs. Native and Insurance Authority had already passed fresh final-code
runs when this review completed. The remaining eleven commands then passed;
the other evidence is retained under the comparisons above.

### Mandatory scenario matrix

All final-code scenario commands exited zero on Temurin 27.0.1.0.2. The Authority,
Duration, New-edition, and Mapping Review commands use
`python -X utf8 -B tests/packaging/discovery/qualify.py --scenario NAME`.
The two sector rows are one complete
`python -X utf8 -B tests/packaging/verify.py --sector-contracts-only`
execution; it includes Manufacturing's eight positive and negative searches,
Insurance's four original positive searches, independent confirmation,
publication, cold restore, live HTTPS, and SDK replay. Times below are
shell stopwatch wall times for fresh reruns and previously recorded wall
estimates for retained campaigns; the logs and digests are retained verbatim.

| Mandatory scenario | State | Execution time | Retained evidence |
| --- | --- | ---: | --- |
| Native Authority | **PASS** | ≈78.5 s | [log](evidence/ar-7-2/ar72-final-authority-native.log) · SHA-256 `fdd0f3b67155c7f2ea22ec2d059eb7c043375df8860015af2390e3617378ddc9` |
| Insurance Authority | **PASS** | ≈162.9 s | [log](evidence/ar-7-2/ar72-final-authority-insurance.log) · SHA-256 `1a66338bf6064ed75a68c994fc1d54e7357d32fb873be9b715817c20172c8cb6` |
| Manufacturing Authority | **PASS** | ≈83.2 s | [log](evidence/ar-7-2/ar72-final-authority-manufacturing.log) · SHA-256 `f41032f4fa9e4f2227b5f66b4495093cab3d1f5cc4e52a49dd2e805c9b06b4b6` |
| Cross-domain Authority | **PASS** | ≈165.5 s | [log](evidence/ar-7-2/ar72-final-authority-cross-domain.log) · SHA-256 `7349d6cc7bc948c2a09cf2cb8b2f1217a0b3da83c5b525c55806da1c00bc4da5` |
| Native Duration | **PASS** | ≈173.5 s | [log](evidence/ar-7-2/ar72-final-duration-native.log) · SHA-256 `679d6981eaacaf0238cb51dc5be5450d0c8c3c1d43280ff6bc9d0642bad8a830` |
| Banking Duration | **PASS** | ≈119.8 s | [log](evidence/ar-7-2/ar72-final-duration-banking.log) · SHA-256 `fd6dfc367fb3f1eecd9839daf684362fc19307681eefc9e6b61044e7c1d9010d` |
| Insurance Duration | **PASS** | ≈115.7 s | [log](evidence/ar-7-2/ar72-final-duration-insurance.log) · SHA-256 `514051e952c5df1a562c05d2058a80b991b94ecbf3a41dc4f284d4bb732caa05` |
| Manufacturing Duration | **PASS** | ≈62.0 s | [log](evidence/ar-7-2/ar72-final-duration-manufacturing.log) · SHA-256 `f910dfb995c7c746710f4fbb2c098d36f5b86a3111a291efff2c3b4d3820dbd0` |
| Cross-domain Duration | **PASS** | ≈118.9 s | [log](evidence/ar-7-2/ar72-final-duration-cross-domain.log) · SHA-256 `eb33cfda55ce3f053347cc80eb2c42352b7bc005b4cd259abc5652c8b40ca14c` |
| New-edition Review | **PASS** | ≈243.4 s | [log](evidence/ar-7-2/ar72-final-new-edition.log) · SHA-256 `f8da4b95bb43ef201868fc65ae4f2a3f5958ad7f00f83e463aad4541095f058d` |
| Native Mapping Review | **PASS** | ≈252.1 s | [log](evidence/ar-7-2/ar72-final-mapping-native.log) · SHA-256 `0a7d771870ff8f8451a91cbb34c253de729db279d802787c27822a8c9437560b` |
| Manufacturing Mapping Review | **PASS** | ≈159.5 s | [log](evidence/ar-7-2/ar72-final-mapping-manufacturing.log) · SHA-256 `4c3f95f8ce658cc548611ddb57147cc95bda65893b8dc620ef7e32d5d553599f` |
| Insurance Mapping Review | **PASS** | ≈187.5 s | [log](evidence/ar-7-2/ar72-final-mapping-insurance.log) · SHA-256 `4499d39879fed2045e8bede070e144587f5b1411bf693e905ef16d0f3f42fa0a` |
| Banking Mapping Review | **PASS** | ≈694.4 s | [log](evidence/ar-7-2/ar72-final-mapping-banking.log) · SHA-256 `d5d5de41f60479e5b7521116077e24d8738b74efcf81f63e06d0454933a1abf5` |
| Manufacturing sector contracts | **PASS** | ≈526.7 s | [log](evidence/ar-7-2/ar72-final-sector-contracts.log) · SHA-256 `6a79e1e639f72793ec050567cac2c5e9a4b9e4335c16d496ea33c202225980a3` |
| Insurance sector contracts | **PASS** | ≈526.7 s | [log](evidence/ar-7-2/ar72-final-sector-contracts.log) · SHA-256 `6a79e1e639f72793ec050567cac2c5e9a4b9e4335c16d496ea33c202225980a3` |

### Final mandatory gates

The reactor ran `mvn -o -B clean verify` across all 23 modules in **4:33**.
Its Surefire log records 76 class runs with **983 distinct tests, 0 failures,
0 errors, and 0 skips**. The previously accepted AR.7.1 baseline had 973
tests; the increase reflects focused regressions, with no test count loss.
The extended profile separately ran **1 test, 0 failures, 0 errors, and
0 skips**, in 122.6 seconds of test time and 2:06 Maven time. It is not
double-counted in the 983. Packaged scenario assertions are process checks,
not extra JUnit cases.

| Mandatory gate | State | Execution time | Retained evidence |
| --- | --- | ---: | --- |
| Complete Java 27 Maven reactor | **PASS** | ≈275.1 s | [log](evidence/ar-7-2/ar72-final-reactor-verified.log) · SHA-256 `644dc51cba94a125c68d3e317933925d580e3aedf40c1c7f9a6354b7957cd115` |
| Extended publication timeout | **PASS** | ≈128.3 s | [log](evidence/ar-7-2/ar72-final-extended-timeout.log) · SHA-256 `760e6e5a7ab7ace76a5d54e8818717be548e3132c139e4177140aa1c7b3c425f` |
| Policy and authority (CP5A) | **PASS** | ≈58.9 s | [log](evidence/ar-7-2/ar72-final-CP5A.log) · SHA-256 `e518c1e28e1e3e59acc4daf6821872396164aedb9e7da70b11c3e296eddcca71` |
| Technical dependency transition (CP5B) | **PASS** | ≈61.5 s | [log](evidence/ar-7-2/ar72-final-CP5B.log) · SHA-256 `741b54fcf17e5ab9295c21017a08e4a737c2dd17240ee057b18dec5ea0fc93e2` |
| Principal and ownership separation (CP5C) | **PASS** | ≈57.9 s | [log](evidence/ar-7-2/ar72-final-CP5C.log) · SHA-256 `8c99e93dcb401f0c5233e42e7843dae91dcb32638cff530662596ef0e280d4e7` |
| Technical source index and reopen (CP5D) | **PASS** | ≈61.7 s | [log](evidence/ar-7-2/ar72-final-CP5D.log) · SHA-256 `df7fa2e421d80ea127068351882891e36a3ef9467cfb3ba78340885d76aa50d8` |
| Four-origin acquisition and cold restore (CP7AC) | **PASS** | ≈147.7 s | [log](evidence/ar-7-2/ar72-final-CP7AC.log) · SHA-256 `baf641a05ec4cf147651e627cb939d8ceeb1a311208f8f077e2407e08edccea5` |
| Five-profile historical compatibility | **PASS** | ≈297.2 s | [log](evidence/ar-7-2/ar72-final-historical.log) · SHA-256 `1d1598d99d4b056fce6a86cd3fc45fbf2d0f6b6464f8e32b923f26d35b662761` |
| Catalog projection and Data pin | **PASS** | ≈4.4 s | [log](evidence/ar-7-2/ar72-final-catalog.log) · SHA-256 `29632e082ef88eb33b9f49ff7afa3b6706e95f673d4ef58c45cec0a3de1681d8` |
| Runtime binding replacement and restart | **PASS** | ≈3.0 s | [log](evidence/ar-7-2/ar72-final-runtime-pins.log) · SHA-256 `53705e1668ac7f3d0c5306adc8bc693406f198235ce339c12982e1a6a0a0198f` |

The final Native grouped Duration performance probe ran 100 evaluator samples:
median **213,700 ns**, p95 **1,398,100 ns**, in the Native Duration evidence
above. This is a scoped warm evaluator result, not a cross-checkout throughput
claim. Previously accepted Checkpoint 8 performance findings retain their
documented workload and comparison limits; excluded scalability campaigns
were not added to this AR.7.2 scope. The historical campaign verified direct
logical comparison, authenticated receipt replay, five profile reopens and
cold restores on disposable copies of the retained AR.4 originals. The
original Step 18.3 installations remain unavailable under the previously
accepted exception.

The focused positive and negative regressions for the last output-meaning
correction passed in the final reactor. Change-impact review retained only
the campaigns whose final-code inputs or unaffected execution paths were
demonstrated. The affected and uncertain scenario reruns above close the
remaining evidence gap. Packaging-only catalog and runtime fixture edits
after the reactor were compiled and executed directly; no Maven reactor
source changed.

The current four-origin and sector drivers together cover the applicable
packaged assertions behind the obsolete default `verify.py` Native rehearsal.
The default legacy command itself still encounters its superseded Native
packet and is not reported as passing. Fresh final-code
`DiscoveryCatalogCheck` covered three protocols, four-provider projection,
visibility, ontology direction and Data pins. Fresh `RuntimePinsCheck` used
the existing catalog fixture with its binding isolated in a separate trusted
assertion graph; all original wrong-composition, size-limit, obsolete lease,
successor, permission, and post-restart ownership assertions executed. CP7AC
separately covered governed four-origin publication and cold restore. These
checks close the legacy driver's applicable acceptance assertions without a
second registration or qualification workflow.

### Change inventory and independent review

The implementation commit changed the following non-evidence paths; the
25 retained logs and their exact SHA-256 values are in
[`log-inventory.json`](evidence/ar-7-2/log-inventory.json). The two
documentation paths below close this report and the roadmap.

- `.gitattributes`
- `libraries/karabakom-integration/src/main/java/org/karabakom/integration/NormalizedTechnicalContract.java`
- `libraries/karabakom-integration/src/main/java/org/karabakom/integration/TechnicalMatchingInput.java`
- `libraries/karabakom-integration/src/test/java/org/karabakom/integration/NormalizedTechnicalContractTest.java`
- `libraries/karabakom-registry/src/main/java/org/karabakom/discovery/ContractCompatibility.java`
- `libraries/karabakom-registry/src/main/java/org/karabakom/discovery/MappingCompatibility.java`
- `libraries/karabakom-registry/src/main/java/org/karabakom/discovery/ObservationCompatibility.java`
- `libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java`
- `libraries/karabakom-registry/src/test/java/org/karabakom/discovery/ContractCompatibilityTest.java`
- `libraries/karabakom-registry/src/test/java/org/karabakom/discovery/MappingCompatibilityTest.java`
- `libraries/karabakom-registry/src/test/java/org/karabakom/discovery/ObservationCompatibilityTest.java`
- `libraries/karabakom-registry/src/test/java/org/karabakom/registry/NativeAssociationOwnerTest.java`
- `libraries/karabakom-registry/src/test/java/org/karabakom/registry/SemanticOntologySourceTest.java`
- `tests/packaging/DiscoveryCatalogCheck.java`
- `tests/packaging/PersistenceCheck.java`
- `tests/packaging/RegistrationCheck.java`
- `tests/packaging/RegistryCheck.java`
- `tests/packaging/RuntimePinsCheck.java`
- `tests/packaging/discovery/GroupDurationTiming.java`
- `tests/packaging/discovery/ProofCredentials.java`
- `tests/packaging/discovery/ProofDescription.java`
- `tests/packaging/discovery/QualificationStore.java`
- `tests/packaging/discovery/SyntheticProvider.java`
- `tests/packaging/discovery/qualify.py`
- `tests/packaging/discovery/sector_contracts.py`
- `tests/packaging/verify.py`
- `docs/analysis/ar-7-2-full-qualification.md`
- `ROADMAP.md`

An independent read-only critical reviewer inspected the semantic and
authorization boundaries, the full fixture diff, the reactor log, sector
results, CP5A–D/CP7AC, historical recovery, and the isolated catalog and
runtime pin closure. Earlier findings about default mode scoping, multiple
citations, omitted output meaning, edition oracles, and hidden citations
were corrected and rechecked. The reviewer counted 983 distinct reactor
tests independently, verified the sector positive and negative markers, and
found no remaining concrete defect. The reviewer did not execute builds.
`git diff --check` passes with the exact CRLF evidence logs retained under
the narrow `-diff` rule in `.gitattributes`; inventory hashes match all
25 final logs. Python AST parsing passed for the three affected fixture
drivers. Architectural boundary review found no new module, dependency,
ontology distribution, ADR change, second matcher, or publication bypass.

Remaining limitations carried from accepted records are the unavailable
original Step 18.3 installations, pre-AR.7 historical coverage limits,
the AR.6 residual, Checkpoint 5 global-policy compatibility, and the
documented performance comparison bounds. The legacy default packaged
entrypoint retains its obsolete Native packet; its applicable assertions
have the fresh equivalent evidence above. None is represented as a new
mandatory gate failure or a new functional authorization.

**Definitive disposition: AR.7.2 PASS, ready for maintainer acceptance.**
All mandatory residual scenarios and gates above passed on the verified
implementation or have technically admissible retained evidence. Earlier
accepted limitations remain scoped to their original evidence; no new
mandatory exception is requested. AR.7 awaits maintainer acceptance of this
completed gate. AR.8, AR.9, and Step 24 were not begun.

## Maintainer acceptance

On 2026-12-14 the maintainer formally accepted this AR.7.2 PASS at commit
`dc0b035333f91e6c1abb4669b8694b716a01ae45`, including the independent
review, impact-based evidence reuse and documented limitations. AR.7 is
formally accepted and completed. AR.8 Integrated Architecture Qualification
is separately authorized under its existing approved scope. AR.9 and Step 24
remain unauthorized. The preceding campaign record and its historical
recommendations are preserved as written.
