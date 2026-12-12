# Step 22.4.1 — Authenticated mapping selector verification

## 1. Repository and regression baseline

On December 2, 2026 the working branch was `main` at `c53c946c4355f53fd47ad26516dc47253fc3f3e9`. The index matched HEAD. The working tree contained the prior registration, persistence, runtime, registry and Discovery changes, including untracked Java sources, qualification tools and acceptance reports. HEAD alone did not reproduce the baseline. The initial Surefire XML contained 642 distinct class/name pairs. Verification used copies of the working sources with fresh build outputs. Retained Step 22.3 and Step 22.4 source trees were available under the Windows temporary directory.

## 2. Original 403

Before editing the binder, the native packaged qualification registered and published receipt `bcfe2779-5513-474d-942c-2740a4c78497`. Independent inspection returned HTTP 403 `RESOURCE_DENIED`. This was a fresh store and receipt. The original report recorded the same failure for receipt `f649af42-3856-4018-a1fa-700567aa5a7b`.

The configured reviewer passed the exact revision grant. The packet contained the expected five subjects. Its source selected `urn:demo:first:value` with `ownerRevision urn:demo:first:contract1`. Both predicates fell outside the original allowlist. Even extending that list alone would still fail the subsequent exact-one-designation check. An otherwise authorized review therefore stopped before issuance. The authorization and content failures continue to share the confidential HTTP denial.

## 3–4. Reused components and binding architecture

`SubmissionPolicy` admits native descriptions and prohibits provider-authored review decisions. The new selector logic shares its closed native type inventory. `ResourceServer` intersects signed permissions with local reviewer, operator and consumer grants. `SemanticRegistry` retains ownership and publication policy. `MappingReviews` obtains the original packet from the registration inbox and the authoritative publication from `RegistryJournal`. `PublishedDescription` supplies bounded, detached active and retained definitions. `Tdb2KnowledgeStore` owns semantic membership, the private issuance index, retries and the final writer transaction.

The registry and Discovery use `EndpointSelector.resolve` for family exclusivity, required companion identities, role visibility and membership. Discovery still obtains decisions only through `EffectiveMappingReviews.approval`. `DiscoveryService` retains the request snapshot, and `ContractCompatibility` separately evaluates mandatory contract conditions. No public ontology, Maven module or storage engine was added.

## 5–11. Selector families and heterogeneous endpoints

| Family | What a published review can authenticate |
|---|---|
| A. Designation | The exact designation on its directed endpoint, its optional role and qualified context. Receipt-only designation reviews retain their original semantics. |
| B. Core citation | The identified Core reference, term IRI, RDF declaration kind, source ontology and exact release or version. Locally installed document validation checks the declaration and any supplied document digest. A property used in a field position requires a role. |
| C. Stable resource | The persistent subject and its definition. A native stable type can establish the category directly. No latest revision is selected. |
| D. Immutable revision | The selected revision, version identifier, explicit stable parent and applicable definition dependencies. A successor has a different identity. |
| E. Owned element | The actual member, typed owner revision, stable parent and exact membership edge. Contract parameters, schema elements and represented binding correspondences have distinct ownership predicates. Technical correspondence alone cannot establish semantic value compatibility. |

The native qualification uses a contract-owned output with designation, stable-resource and revision targets. The banking qualification also selects the contract parameter and the Data element separately as sources for the FIBO `hasPrincipalAmount` property. The Data case requires the exact schema and member, and a slot citation to that member. The local observation-date element qualifies the same amount in that schema. The original banking designation lifecycle runs separately.

## 12–14. Ownership, content identity and previous reviews

The extended profile requires five distinct proposal subjects with predicates appropriate to their roles. The binder verifies the retained packet's SHA-256, provider ownership and composition, the original publication base, and the five complete immutable active subject definitions. The issuer cannot choose another receipt after publication. An owned selector needs an actual edge from its exact owner and a unique owner in the selected membership. The store rejects a second immutable graph claiming the same subject. The binder also rejects incompatible active and historical definitions. Only exact revision or member paths may import retained subjects.

Inspection returns the packet lines followed by sorted, distinct dependency triples. The `v2-` digest covers the original payload digest, composition and those triples. The issuance record keeps both the original payload digest and the bound material digest. A member contributes its definition, the selected owner edge, owner identity and version, stable parent and applicable schema facts. A required date contributes its definition and schema edge. Explicitly admitted dependency relationships can import definitions. Native terms, semantic designations and the identity of a predecessor terminate traversal. Missing grants, missing terms, cycles, blank nodes and exceeded limits prevent approval. The review also names its policy, decision, evidence, issuer, validity and inspected snapshot.

The retained Step 22.3 qualification store had four issuance records at snapshot `95c5c30e-e3db-4ddf-844e-594bb9bd3659`. Three were published. The Step 22.3, Step 22.4 and current binaries independently inspected the same disposable copy. The harness rotated the disposable authentication key on the copy and compared every inspection field, removing only the additive empty dependency list. All three returned the original payload digest `791f5a4f0d252677b7ee38d7009b9a793781d7b8ab3565edd709ceb5e19dabd8`, current decision REJECTED and identical normalized inspection SHA-256 `dbbaa0850516a32e05fb0b854c22f68925eb0d605cf8b35a4c6f2f9d8aec334a`. Revocation `7eb61921-7025-40d2-afb8-91caf162714c` still named approval `eab45fed-c2f3-4a2f-9457-95654a78f2be`. The original store and reviews were preserved.

A separate pre-edit packaged JVM issued approval `9151ae41-a12c-4990-b108-839f705336de` against payload `ec71a7ed472870a935184183249ce34641e29823260803d78304780b952a1ea9`. The current lookup reopened a disposable copy and recovered APPROVED at the original publication `459fa179-ad53-4be8-bf00-77fa77227a59`. Historical records omit the extended digest and continue to use their original closed binding.

## 15–19. Context, jurisdiction, lifecycle, Discovery and explanations

| Concern | Implemented behavior |
|---|---|
| Context | Exact mapping context and business purpose. Organization uses the consumer enrollment. Subject, role, scheme, unit, time basis and grain compare against the relevant field, slot or Data pin. Naming authority requires the identified scheme's authority definition. An observation date requires a date-typed qualifying member of the exact schema. Missing or unsupported mandatory information prevents substitution. The vocabulary supplies no general predicate for applying an arbitrary resource as context. |
| Jurisdiction | A mapping revision grant may explicitly enumerate up to 64 dependency URNs. A reference supplies no permission. Publication and public projection check the required dependency grants. The independent reviewer must still have the signed scope, enabled local enrollment, exact mapping jurisdiction and independence from the proposer. |
| Issue and publish | Inspection, pending issuance and separately authorized publication use the existing HTTPS review operations. The issuer echoes the inspected digest and snapshot. Publication recalculates the binding and rechecks the issued record, policy, eligibility and time interval. The store serializes the base comparison, public graph, private outcome and authorized retry. |
| Discovery | Only a surviving, authorized, directional EXACT decision can substitute. Inputs and outputs use opposite sides of the directed correspondence. Capability matching uses its own position. A selected contract parameter must have the applicable direction. A technical correspondence cannot stand in for a field's meaning. An approved Data mapping still checks the exact slot-to-member citation, owner, datatype and other mandatory conditions. |
| Explanation | Both selectors, families, roles and owners accompany the requested and offered positions. A citation carries its term, kind, source ontology and supplied version, release and digest. The approval includes mapping, revision, context, relation, policy, visible supporting evidence, content identity, evaluation head and review publication head. Private client, subject and credentials stay outside Discovery. |

## 20. Positive HTTPS qualification

The following observations came from a separately launched banking JVM run. Each row used a secured registration and governed proposal publication. An authenticated independent client inspected the packet and issued the decision. A separate operator published it. The four counts give compatible providers after proposal publication, while approval was pending, after publication of approval, and after targeted revocation.

| Directed selectors | Registration receipt | Independent approval | Targeted revocation | Compatible providers | Published history inspected |
|---|---|---|---|---|---|
| E contract parameter to A designation | `36059ec1-2675-4869-8052-13017b8fd085` | `ad0a805a-d79a-4892-9e45-fc98f972cad2` | `9dc5ddb0-3371-4fa8-890d-351b83992870` | 0 / 0 / 1 / 0 | 2 decisions |
| E contract parameter to C stable resource | `e10b68b7-cbfb-4b72-bc78-4e22c7d3bf92` | `b07e2a31-5986-4019-b8cf-6c9a56667801` | `35bd5718-2ee4-47ef-b6a2-9f2694952b01` | 0 / 0 / 1 / 0 | 2 decisions |
| E contract parameter to D immutable revision | `c5e57c41-0c15-419c-983c-34e29cf6d243` | `867e2a1d-0b77-4857-a5cf-6d92fcdc6183` | `2178b0c8-c6cd-4161-ab29-3745bea351d4` | 0 / 0 / 1 / 0 | 2 decisions |
| E contract parameter to B Core citation | `c54f22ff-1e3f-4263-8fcb-d398c18aeca3` | `5e3b82af-e000-4580-ae59-12664a702a20` | `f00c0c52-352f-4d27-a1a3-abb225e3e698` | 0 / 0 / 1 / 0 | 3 decisions |
| E Data element to B Core citation | `e7ac1ef9-345f-425b-83a1-706a5293d778` | `593e7ef1-0cd6-4d0d-88cd-77283b8f2259` | `e069c152-3877-4b39-87af-4473f6da9c6e` | 0 / 0 / 1 / 0 | 2 decisions |

Each approved and revoked state above survived independent restart, cold export, verified reload and a new JVM. The restored checks compared the complete authorized inspection, snapshot and Discovery witness. These are the physical archive and semantic binding identities.

| Directed selectors | Inspected binding | Approved cold archive SHA-256 | Revoked cold archive SHA-256 |
|---|---|---|---|
| E contract parameter to A designation | `v2-89c78e458f11273a84d9250e58e063a79dde289539d417258e0afab9d2990002` | `d2a1ac7edb8d58be6c74fbccf4ed287806623d31d067549c75e3d7687fd39187` | `669c1579c213d107a47175d6915ac4e07aebb1eed9576227d529eba92eab98d0` |
| E contract parameter to C stable resource | `v2-0499435bfc1ad6607c975fe356fc080064cfdcbf4e413b700027282f0c63dd5f` | `019996fda33c24a485ebfac347a76a645a10dc2ab9e016c86bbafcb38c344a5d` | `e68dcf76a99a34d9c7656943b06780ff4f5efb02c804b7f77df12eef3e88b12d` |
| E contract parameter to D immutable revision | `v2-ecbd7bc2db1529dafa88c136f3cd01359cf9a025ddbe1e07ca6913d75ffd94a6` | `69966fdc05d9f0bc5a28c8e3995481acd6894d977848b380d4e6a05681186722` | `f97d3cb5bc83ea898b3acd1b55c9d409de4df4dfcad89ea4b4a7804dff4b62a9` |
| E contract parameter to B Core citation | `v2-49bb91558884e23a6029f0d2af76a61a18f4d0b019a3e84867fae02e46fdfb42` | `d41bdb5900e398c084b51320463719082bd27c38efb697a26d13510840fdce0f` | `54b0e03a429342c3efdaf752bd5fda4c9606a6fc81c5e6fd48fb955f3e5697dd` |
| E Data element to B Core citation | `v2-44a70f44813064687cdb8f119f7b52ab6c34196936f091c44484021714c656cb` | `ddbd9e08e05e9cb742c4aaaca333f98e1a6d5a207d318d595f33a7af746dd683` | `0e40e12a7b5c5da98e76abd630e87f188c8d6ea6b4c905ba251073b19a4dd8c4` |

For F01, published rejection on the field-to-citation case returned zero. Review `2a3e47f9-6298-48b2-9329-cb238fb23857` separately approved BROADER on the same contract field, citation and context. It also returned zero. The designation-only banking request retained SHA-256 `9857c4f57c3c8645c97240bcefdc97c9a591fcb578e35baa0cdbe568ff4787e9` across unpublished, unreviewed, pending, approved, revoked, rejected and conflicting states. Its compatible counts were 0, 0, 0, 1, 0, 0 and 0.

## 21. Negative selector and security qualification

| Cases | Executable evidence |
|---|---|
| Unknown family, incompatible families, missing companion | HTTPS malformed selector requests and `MappingModelIntegrationTest.eachDefectiveEditProducesItsExactFindings`. |
| Wrong owner, wrong member, successor, unrelated stable resource or revision, wrong role or direction | `MappingCompatibilityTest.exactDirectionContextAndOwnedSelectorsRequireTheirOwnWitness`, `ContractCompatibilityTest.exactReferencedElementAndGrainSurviveSchemaSuccession`, and the HTTPS selector request mutations. |
| Unknown term, incorrect declaration kind, release, version or provenance | `StoreTest.missingLocalOrExternalTermAbortsCommit` and the installed-document mutations in `AlignmentCollectionIntegrationTest.invalidReferencesFailTechnicalVerification`. The selector component also rejects a datatype as a field meaning. |
| Missing history, hidden definition, conflicting definitions, traversal cycle or limit | `ReviewDefinitionTest.exactPinsResolveOnlyReachableAuthorizedHistory`, `dependencyClosureRequiresVisibilityAndCompleteness` and `StoreTest.conflictingSubjectOriginsCannotEnterPublishedMembership`. |
| Ambiguous ownership | Capability and Data SHACL defect fixtures introduce a shared parameter and a member with two schema owners. Review also checks the reverse membership index against the selected owner without returning hidden owner IDs. |
| Unauthorized reviewer, grant for another revision, missing dependency permission, self-review and caller-selected issuer | The HTTPS harness tries the outside, read-only, local-read, provider and ordinary consumer clients, injects a reviewer field and submits another revision. An extended reviewer with one required owner grant removed receives 403. |
| Provider-authored assertion, stale digest, changed policy, conflicting, rejected, expired, pending or revoked decision | Secured intake rejects the assertion with 422. Issue rejects a mismatched digest, including replay of the payload digest as the extended binding. The HTTPS lifecycle exercises all decisions and time bounds, including fresh processes under changed policy. |
| Reversal, CLOSE, RELATED, BROADER, NARROWER | Component assertions vary the relation on the same mapping and reverse the directed positions. Only EXACT succeeds. |
| Missing, hidden, mismatched or unsupported context | The component changes purpose multiplicity, grant visibility, authority and an unsupported qualifier. The banking HTTP requests change role, unit, context and temporal basis. |
| Datatype, identifier scheme, temporal basis, missing input and unsupported output | Existing contract assessments, historical schema tests, governed mapping request mutations and the five-provider banking gold set. A semantic witness leaves the other conditions in force. |
| Competing publication, targeted revocation, unauthorized evidence or concealed rejection | The HTTPS harness publishes concurrent retries, races revocation with a reader, checks a competing stale publication, and removes an evidence grant. A hidden conflict prevents an established result. |

## 22–27. Recovery, competency and domain regressions

The recovery harness stops the server, exports the cold database, verifies reload in a fresh store, and starts separate JVMs on the restored and original installations. It compares the full authorized inspection and the Discovery evidence, including the snapshot identities. Positive rows recovered from storage must have ephemeral availability other than ACTIVE. The test never reissues a decision on restore.

The original designation approval recovered at snapshot `e3cbda8b-dad8-4fcd-a445-bda23874f4f9` from archive `f23ff8d406d6deaf2785ac9e2552f92a559cdd48ea51bcf7cd7ecadef14c039e`. Its targeted revocation recovered at `240a16a8-f738-410a-be6d-6398213b3e7a` from archive `25f73bff70f0b680f6507b66de619ef1a1c48452924f47f0228092973259b45a`.

The five retained predecessor stores each passed direct logical comparison and verified reload. The verified archive hashes were

| Installation | Archive SHA-256 |
|---|---|
| karabakom.example | `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` |
| banking | `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b` |
| manufacturing | `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7` |
| insurance | `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40` |
| cross-domain | `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317` |

F01 asks whether a proposed mapping can support an exact principal match. The banking test compares the nominal principal payable at or before loan maturity to the locally installed FIBO 2026Q3 object property in its scoped principal-amount role. The request keeps the field, mapping revision, role, currency and time basis fixed through pending, approval and revocation. A separate exact schema-member scenario verifies the Data representation. This result is scoped to the specified meaning and context. It confers no authority for a generic balance or a historical aggregate.

The native-only classpath excludes optional sector artifacts. Banking, Insurance and Manufacturing use the same registry and evaluator. The complete package harness separately exercises the domain installations and combined-domain confidentiality. In the independent fourth-provider run, the canonical request retained SHA-256 `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839`. The consumer discovered three, then four providers and invoked the newly discovered HTTPS binding directly. The restricted consumer saw the original three. The gold set published five active providers and established one current loan-principal match. It distinguishes current principal, original principal, historical closing, account balance and customer identifiers. The first functional Semantic Discovery milestone remains open.

## 28–30. Bounds, platform integrity and dependencies

The definition read permits 512 triples with a cooperative two-second budget. A dependency path permits four subjects and the resulting binding permits 256 distinct dependency triples and 128 KiB of inspection lines. Each incoming membership lookup inspects at most 256 candidate edges. The selector checks two endpoints. Discovery retains the sixteen-entry request-local approval cache, bounded candidate evaluation and final head check. Each new inspection performs a fresh authorized read. Repeated HTTPS calls can benefit from JVM and database caches across requests. They do not share the request-local approval map.

The independent banking HTTPS inspections took designation 28.50 ms, stableResource 48.32 ms, resourceRevision 45.59 ms, citation 46.16 ms, elementCitation 18.79 ms. In a separate JVM on the restored designation approval, registry lookups took 99.58, 14.77 and 13.73 ms. Resolving both selectors took 1.61, 0.068 and 0.065 ms. A compatibility evaluation took 18.88 ms with an empty request-local approval cache and 0.122 and 0.130 ms on repeat. These single-machine observations include concurrent qualification work and do not establish production capacity.

All 336 tracked ontology paths matched the retained Step 22.4 delivery byte for byte. The packaged native inventory counted ten ontology artifacts, seven universal modules, 51 OWL classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 triples. The composition comparison used all thirteen document/graph/quad/digest tuples from the prior report.

The December 2 offline Maven runtime tree matched all 35 external coordinates in the retained Step 22.4 tree. Jena remains 6.3.0, Thrift remains the upstream-selected 0.25.0 and Nimbus JOSE + JWT remains 10.9.1. The unchanged closure did not trigger a repeat vulnerability assessment. The December 1 assessment used OSV Maven batch results, Apache advisory and release records, and Maven-specific GitHub advisories. Its scope excludes host and JDK vulnerabilities, deployment additions and subsequent disclosures. [Historical assessment](archive/historical-analysis-2026-12-12.zip "member: platform-hardening-verification.md")

## 31. Code and documentation hygiene

The 32 pre-existing analysis reports retained their initial aggregate name/content fingerprint `edc2a1a94b20caea11889600d570637a76d49a4ab9829377a14cac195577b55a`. The workspace already contained the finalized Step 22.4 report, which differed from the earlier copy in the retained qualification checkout.

The shared endpoint resolver replaces Discovery's local family, optional role, revision and membership parser. The original designation-only binding remains necessary for previously issued reviews. Existing jurisdiction, selector and review constructors remain available to callers. The published description interface remains compatible. The extended path reuses the native registration vocabulary and owner index. The test fixture uses explicit per-mapping grants and separate authenticating clients.

The active registry, security, persistence, mapping, Discovery, competency and roadmap documentation describe the implemented profile. Both OpenAPI documents parse with their local references resolved. The executable documented banking request has SHA-256 `9857c4f57c3c8645c97240bcefdc97c9a591fcb578e35baa0cdbe568ff4787e9`. Historical ADRs, acceptance and failure reports, ontology material, licenses and digest manifests were retained. No Git ref or staging entry was created or changed.

## 32–33. Executable verification

The final source copy ran `mvn -o -B clean verify` under Eclipse Adoptium Temurin 27.0.1. The reactor completed in 5 minutes 5 seconds. Surefire recorded **645 distinct test identities, zero failures, zero errors and zero skips**. Comparing every class/name pair with the pre-edit XML retained all 642 baseline identities. The additions were `ReviewDefinitionTest.exactPinsResolveOnlyReachableAuthorizedHistory`, `ReviewDefinitionTest.dependencyClosureRequiresVisibilityAndCompleteness` and `StoreTest.conflictingSubjectOriginsCannotEnterPublishedMembership`.

`python tests/packaging/discovery/qualify.py` exited 0. Its four installation runs completed on native, Manufacturing, Insurance and Banking compositions. It independently exercised fourth-provider onboarding and direct invocation, the five-provider banking gold set and fourteen cold archive comparisons across the legacy and extended approval/revocation cases. The separate banking invocation exited 0. Comparing both independent banking runs gave identical semantic binding digests for every selector pair and the BROADER control despite different receipts, decisions and snapshots.

`python tests/packaging/verify.py` exited 0. Its independent installations matched all 13 prior compositions. It exercised the SDK, registration, persistence, runtime, catalog, combined-domain visibility, bounded concurrent Discovery and the governed HTTPS harness. Its banking run preserved the original request bytes, found exactly one provider after the applicable approval, and reproduced the selector bindings and restored decisions. `python tests/packaging/verify-upgrade.py qualify` exited 0 for all five predecessor stores. Both retained-binary comparisons also exited 0.

The qualification used the source copy `karabakom-2241-releasecheck-10576` under the Windows temporary directory. The final Java, configuration, ontology, tools and packaging sources were compared byte for byte with the working tree. This kept Maven's clean phase away from the original baseline reports. The following PowerShell commands reproduce the invocations from that copy with the retained original stores present.

```powershell
$env:JAVA_HOME = "$env:USERPROFILE/.jdks/temurin-27.0.1.0.2"
$env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
Set-Location "$env:TEMP/karabakom-2241-releasecheck-10576"
mvn -o -B clean verify
python tests/packaging/verify.py
python tests/packaging/discovery/qualify.py
python tests/packaging/verify-upgrade.py qualify . "$env:TEMP/karabakom-183-2qjj8n27/originals" "$env:TEMP/karabakom-183-2qjj8n27/archives"
```

The retained logs use the prefix `karabakom-2241-acceptance-` under the Windows temporary directory. Suffixes are `reactor.log`, `packaged.log`, `governed.log`, `banking.log`, `recovery.log` and `prior.log`. Receipts and review UUIDs in section 20 are from the dedicated banking run. The two full harnesses allocate their own fresh identities.

## 34–35. Limitations and individual acceptance matrix

| Acceptance criterion | Result | Evidence |
|---|---|---|
| Original owned-parameter denial | PASS | A fresh proposal for `urn:demo:first:value` in `urn:demo:first:contract1` reproduced 403 before the change. The same form now completes separate HTTPS inspection, issuance and publication. Removing the owner grant restores the denial. |
| Designation, Core citation, stable resource, immutable revision and owned element | PASS | Section 20 records inspection, issuance, publication, Discovery, revocation, history and both restores for each directed pair. |
| Heterogeneous selectors and ownership | PASS | The exact contract parameter matched three target families and a Core citation. The schema's `nominalAmount` matched the same citation only on its pinned schema. A slot-to-member reference connected the provider contract to the Data element. |
| Ontology identity, kind and release | PASS | The selected Core reference names the FIBO Loans document and its 2026Q3 version. The HTTPS witness reports `OBJECT_PROPERTY`, `hasPrincipalAmount` and role `urn:demo:first:principalAmount`. Offline declaration and reference validation reject inconsistent citations. |
| Stable versus immutable identity and successors | PASS | The `requestedQuantity` selector worked without a reviewer grant to an edition. The separate `requestedQuantity1` selector needed the exact revision and stable parent. Membership, succession and hidden-history regressions exercised other revisions. |
| Roles, semantic positions and context | PASS | Independent input, output and capability matches, role mutations, and the scoped Data/date test exercised position. The extended banking context combined purpose, organization, subject, role, time basis, grain, unit and date. The component suite separately checks scheme and naming authority. |
| Independent authorization and content binding | PASS | Secured intake, immutable registration and definition comparison, reviewer/operator separation, dependency grants, stale requests, atomic retry and changed policy checks passed. |
| Ineffective decisions and confidentiality | PASS | Pending, targeted revocation, rejection, expiry and conflict checks passed. The hidden conflicting decision suppressed compatibility. A reader racing revocation received HTTP 409 `STALE_SNAPSHOT`. |
| Legacy review validity and authenticated history | PASS | Three binary versions agreed on the retained store. Section 14 gives the original approval, target, publication and inspection identities. |
| Recovery and ephemeral runtime | PASS | Approved and revoked legacy and extended snapshots survived independent JVM restart and verified cold reload. All five historical store qualifications passed. Restored positive rows had no active runtime lease. |
| F01 | VERIFIED | An independent review of EXACT established the field-level principal match. Pending, rejected, revoked and independently approved BROADER returned zero. |
| Fourth-provider, gold set and sector neutrality | PASS | The independent governed harness completed all four installations, verified direct invocation after onboarding, kept the restricted consumer at three, and found one current-principal result among five active banking providers. |
| Ontology, dependency closure and platform regression | PASS | All 13 composition tuples, 336 ontology files, native inventory counts, 35 runtime coordinates and 642 baseline test identities matched. |
| Code and documentation hygiene | PASS | Both Git whitespace checks passed. The added and modified lines of untracked task files were also checked. Both OpenAPI documents parsed and all local references resolved. Earlier reports and the index were preserved. |

The binding covers the closed, admitted selector forms and the representable context qualifiers above. It requires an identified published reference to an installed ontology document for an ontology-term endpoint. Unqualified terms, arbitrary RDF paths, missing definitions, incomplete access and excessive dependency closures remain unresolved. Exactness still depends on a valid independent review and the rest of the contract. The measurements cover one synthetic installation. Grouped contracts, aggregation durations and dataset distribution remain outside this qualification.

The next step is Step 22.5 — Grouped Contract & Historical Schema Compatibility. The first functional Semantic Discovery milestone remains open.

PASS — Step 22.4.1 complete. Authenticated Mapping Selector Coverage accepted. Governed Mapping Compatibility completed.
