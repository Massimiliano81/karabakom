# Step 22.4 governed mapping compatibility verification

## Decision

An independently approved directional EXACT mapping can establish compatibility through the packaged HTTPS Discovery API. Publication of the proposal alone yields zero compatible providers. Publication of the approval makes the original provider compatible. Targeted revocation removes it again for the identical request.

**The full Step 22.4 gate remains open.** The authenticated issuance profile accepts two designation endpoints and a business-purpose context. The native qualification also published a legitimate proposal selecting a contract-owned parameter with its exact owner revision. The independent reviewer had the correct jurisdiction and received HTTP 403 at review inspection. There is no authenticated approval for Discovery to consume for that selector. The limitation is in the accepted review profile. The public Mapping vocabulary already expresses the relationship.

## 1. Initial repository and regression state

The working branch was `main` at `c53c946c4355f53fd47ad26516dc47253fc3f3e9`, level with the local `origin/main` reference. The index matched HEAD. Tracked edits and untracked code, tests and reports included the accepted registry, review, runtime and Discovery work. A separate copy of the initial working sources preserved those inputs during the baseline clean build. Surefire recorded 641 distinct passing test identities. Comparison against the Step 22.3 delivery used both class and test name. The implementation and verification used Eclipse Adoptium Temurin 27.0.1.0.2 and offline Maven 3.9.11 on Windows.

## 2. Step 22.3 integration contracts

`SemanticRegistry` implements `EffectiveMappingReviews`. The original `lookup` and HTTPS `inspect` require a review-history grant and expose inspection details to that principal. They choose the current head and server instant themselves. Discovery needs a projection at its own captured head and instant with ordinary consumer authorization. The additive `approval` method shares the registry's original binding, eligibility and decision evaluation. It returns an optional public surviving approval. It never accepts an asserted RDF decision as proof. [Registry implementation](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/MappingReviews.java)

## 3. Reused components

The same TLS listener, JWT verifier, strict configuration parser, authoritative ownership assignments, registration receipts, registry journal, TDB2 owner and immutable graph membership serve the scenario. Published descriptions provide separate active and historical reference models. Existing class reasoning, scalar input allocation, schema checks, binding inspection, governance evaluation and runtime lease checks still determine their respective outcomes. There is no new Maven module, database or reasoner.

## 4. Architecture

Each search has a detached RDF projection, one evaluation instant and a request-local mapping evaluator. The evaluator resolves the pinned revision and exact context, compares both semantic positions, and asks the registry for the reviewed content. The registry retrieves the original provider packet, verifies its digest and immutable graph bindings and checks current policy. A positive observation is one contract or capability witness. Discovery holds only the review read contract. [Discovery service](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/DiscoveryService.java)

## 5. Relation matrix

| Controlled relation | Treatment |
|---|---|
| EXACT | Eligible for one reviewed and applicable source-to-target correspondence |
| CLOSE | Unsupported for substitution because a material qualification remains |
| BROADER | Unsupported for substitution from the more general source |
| NARROWER | Unsupported for substitution from the more specific source |
| RELATED | Association only. The relation test rejects substitution |

Direct asserted identity and supported directional class reasoning remain separate paths. Mapping evaluation emits no OWL axioms, reversals or transitive links. DERIVED is outside the controlled relation vocabulary.

## 6–8. Direction in each semantic position

| Section | Direction | Executed evidence |
|---|---|---|
| 6. Input | Available consumer meaning to required provider meaning | Native HTTPS condition `INPUT_REVIEWED_DIRECTIONAL_EXACT`. The component test also reverses the endpoints and loses the witness. |
| 7. Output | Guaranteed provider meaning to requested consumer meaning | Banking HTTPS used outstandingPrincipal to principalDue in loanInquiry. Native HTTPS also established the output. The component test reverses the endpoints and loses the witness. |
| 8. Capability | Realized provider capability to requested capability | A distinct native proposal linked two published capabilities. The direct request with no published approval had no match. Separate approval publication yielded `CAPABILITY_REVIEWED_DIRECTIONAL_EXACT` with a capability witness and independently satisfied fields. |

The capability lookup resolves at most one eligible alternative before the candidate join. Direct capability identity retains precedence.

## 9–12. Selectors, ownership, context and review

| Section | Implementation and evidence |
|---|---|
| 9. Endpoint selectors | Exactly one of designation, citation, stable resource, immutable revision and owned element is selected. The request names its selector kind explicitly when different from designation. Component tests distinguish these identifiers. Only the designation form currently has end-to-end authenticated review. Core term-kind and ontology release resolution for an authenticated field-to-term claim remain unqualified. |
| 10. Revision-owned integrity | The evaluator checks the actual named member of the exact owning revision. Tests vary the slot, owner and endpoint role independently. A schema element also needs the exact field pin and named-individual citation. A technical correspondence by itself cannot establish a semantic value match. The owned-selector HTTPS probe below demonstrates the upstream restriction. |
| 11. Context | The pin must equal the revision's own MappingContext. A single visible business purpose must agree with the semantic request. The component test exercises missing, ambiguous, wrong, concealed and separately defined context. Extra scope dimensions require matching evidence or leave the request unresolved. The registry cannot sign extended contexts under its current closed profile. |
| 12. Effective review | Inspection, publication and consumer projection share the same effective-decision logic. Exact issuer-qualified independence, local grant, ownership, policy and verified content still apply. Independence is established relative to authenticated principals and provider assignments. Organizational independence requires separate evidence. The private journal resolves the receipt and complete history. After conflict and revocation checks, the first surviving approval in the journal's UUID order supplies the witness. If that approval cannot be disclosed the projection is empty. |

The component test uses a local witness to isolate selector and direction checks. Only the HTTPS scenarios qualify authenticated substitution. [Selector and direction tests](../../libraries/karabakom-discovery/src/test/java/org/karabakom/discovery/MappingCompatibilityTest.java)

## 13–15. Lifecycle, consistency and confidentiality

| Section | Evidence |
|---|---|
| 13. Review lifecycle | Unpublished proposals, published unreviewed proposals, pending reviews, rejected, revoked, conflicting and expired approvals all failed to establish a match. The successor needed its own approval. Its positive result ceased at expiry while the semantic head stayed fixed. Validity is start-inclusive, end-exclusive. A pending revocation changes effectiveness only after authorized publication. |
| 14. Snapshot consistency | The registry verifies the expected current head, packet composition and immutable content. The final Discovery head check prevents publication during evaluation from producing a mixed response. A barrier at that check allowed a real HTTPS targeted revocation to commit. The reader returned HTTP 409 `STALE_SNAPSHOT`. Runtime leases are observed separately and can change after the response. |
| 15. Confidentiality | A consumer needs signed and locally allowed `discovery:read`, the exact revision in `mapping-review-revisions` and visibility of all required public resources. Removing the supporting-evidence grant suppressed the match. A concealed rejection still blocked the conflicting approval without disclosing the protected evidence IRI. The public response exposes the existing public reviewer IRI. The private principal, justification and complete history stay behind review inspection authorization. |

## 16–19. Contracts, explanations, ordering and limits

| Section | Evidence |
|---|---|
| 16. Contract integration | The mapped request still requires all mandatory inputs, matching identifier scheme, temporal basis, datatype, unit, required output cardinality, applicable usage and a usable binding. On an effectively approved revision, removing the input, changing scheme or time basis, or requiring an incompatible protocol eliminated the match. Exact historical Data pins and independent class and scalar checks remain in the reactor and packaged catalog regressions. |
| 17. Explanation | `contractAssessment.conditions[].mapping` records position, requested and provider references, both endpoint selectors, exact mapping, revision, context, relation, digest, public review and reviewer, policy, evidence, validity, composition, evaluation head and publication snapshot. Gson omits absent optional fields. The OpenAPI describes these additive fields. No raw JWTs, private principal components or confidence scores are returned. |
| 18. Ordering | The existing category ordering remains established, unresolved, then incompatible. Optional protocol preference applies within category, followed by offering, binding and asset identities. A mapping adds no independent rank. Direct, class and reviewed matches retain their distinct evidence. |
| 19. Workload | Up to 16 field criteria, 16 exact review grants and 16 distinct review cache keys. Per-revision issuance history is capped at 128. Existing limits include 256 granted subjects, 8192 triples, up to 256 scanned candidate tuples and 65536 bytes of serialized explanation. The deployment has a cooperative deadline. Exceeding a budget fails the request. There is no chain traversal or partial positive result. |

The public request and response schemas document the optional pins, selector fields and accepted projections. [Discovery OpenAPI](../discovery-v1.yaml)

## 20. Positive governed HTTPS scenario

The banking harness uses provider `first`, operator and publisher `reviewer`, independent semantic reviewer `independent` and consumer `mapped`. The request pins the first provider's capability, required input scheme and citation, output principalDue, EUR, operational time basis and decimal datatype. The offering guarantees outstandingPrincipal. The published mapping relates these enterprise designations only for loanInquiry. One request SHA-256 covers all lifecycle observations.

| Lifecycle observation | Semantic snapshot | Compatible providers |
| --- | --- | --- |
| unpublished | `ac79eb35-c630-4388-801b-59811cea854b` | 0 |
| unreviewed | `eba9bd5c-c282-459e-a80d-1b8522d17f13` | 0 |
| pending | `395749b1-b52b-4456-bbc4-bc28e56d6cc7` | 0 |
| APPROVED | `bc03e288-762c-46ec-91c4-c58d8e449d38` | 1 |
| REVOKED | `c5df276d-5b66-480f-96d1-f3a83ba00379` | 0 |
| REJECTED | `a35264a0-742e-4768-baf7-739088888d17` | 0 |
| CONFLICTING | `79ad26ec-78e9-4939-8ba4-7b0e3f5e6f30` | 0 |

Request SHA-256 `9857c4f57c3c8645c97240bcefdc97c9a591fcb578e35baa0cdbe568ff4787e9`. Mapping packet SHA-256 `791f5a4f0d252677b7ee38d7009b9a793781d7b8ab3565edd709ceb5e19dabd8`. Public approval `urn:karabakom:review:be576eae-6bec-4bc9-af4c-9bc9d3cf31ec`.

The harness separately published the successor map2 between the unreviewed and pending observations. That publication advanced the head. Issuing the pending map1 review preserved it.

The matched tuple identified the first provider's exact offering, contract, binding and output slot. The harness compared the public review ID, evidence, content digest and publication against authenticated inspection and checked both selector values and direction. The executable documentation produces the same banking request bytes. [Packaged scenario](../../tests/packaging/discovery/qualify.py)

## 21. Negative verification

| Case | Observed behavior |
|---|---|
| Forged provider review | HTTP 422 `PROHIBITED_ASSERTION` at registration. The legitimate proposal followed normal receipt, validation, approval and publication. |
| Unpublished, published alone, pending, rejected, revoked, expired, conflicting | Zero compatible tuples for the affected pin. An unpublished competing approval could not publish after the revocation advanced the head. |
| Different revision or successor | Approval of map1 left map2 unreviewed. Only separate map2 issuance and publication could establish an expiring successor match. |
| Wrong direction or RELATED | Component assertions reject inverse input and output and report unsupported relation. Direct model tests supply a component witness only. They are separate from authenticated HTTPS proof. |
| Endpoint role, element, owner or context mismatch | Component assertions vary the exact role, slot, revision, purpose, context visibility and context multiplicity. Wrong business purpose was also tested through HTTPS. |
| Concealed evidence or conflict | Omission of the supporting-evidence grant removed the positive result. The public response for a conflict contained no concealed rejection evidence. |
| Changed administrative policy | A fresh server with the reviewer disabled lost the positive result while retaining the approved store. Further restart checks exercised ownership, removed permission, changed jurisdiction and idempotent retry authorization. |
| Race and side effects | Concurrent revocation forced stale-snapshot rejection. Snapshot comparisons on read-only Discovery, including expiry without a write, and the staged-publication rollback preserved the semantic boundary. |
| Independent constraints | Removing required input, changing identifier scheme or temporal basis, or requiring MCP on a REST-only binding gave no established result even under effective approval. |

## 22–26. Domain qualification

| Section | Installation | Packaged result |
| --- | --- | --- |
| 22 | Native | Input and output witnesses with enterprise measurement roles. The JVM classpath contained the native ontology JAR and no optional sector JARs. The separately governed capability proof returned review `01a0f185-ce75-427b-b604-6b71ce4dd341`. Composition `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4`. |
| 23 | Banking | Outstanding principal to principal due with the evidenced loan-inquiry review. See section 20. |
| 24 | Insurance | One compatible provider after approval of the local measurement mapping, zero after revocation. Composition `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31`. |
| 25 | Manufacturing | Same directional input and output evaluator and lifecycle. Composition `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a`. |
| 26 | Combined | Existing manufacturing and insurance registry, runtime and catalog regressions under the cross-domain composition. Each sector also ran the positive mapping proof separately. |

The independently authorized native inspection of owned-parameter proposal receipt `f649af42-3856-4018-a1fa-700567aa5a7b` returned HTTP 403 `RESOURCE_DENIED`.

The matcher uses only native Core, Capability, Data, Interface and Mapping terms. Synthetic measurement roles in the sector qualifications are enterprise-local designations. Domain qualification here establishes reuse of this matching path. Broader sector competencies remain open.

## 27–30. Existing proofs, recovery and F01

| Section | Executed result |
|---|---|
| 27. Fourth provider | Three established live providers, then four after governed onboarding, with the restricted consumer still at three. The original consumer implementation and request remained byte-identical. The client verified provider-side 401 without a credential and made independent authenticated HTTPS calls using the discovered routes and selectors. |
| 28. Banking gold set | The existing five-provider operational gold set continued to distinguish outstanding and original principal, historical closing, generic account balance and a different identifier scheme. |
| 29. Restart and recovery | Both the approved and targeted-revoked heads were cold-exported and verified on fresh stores. A fresh JVM returned identical authorized review history and the same mapping-based outcome on both the original and the restored installation. The approved restore returned the same provenance with no active lease. A separate rollback qualification preserved the head, historical review assertions and publication outcomes. Five pre-review store qualifications passed on copies. |
| 30. F01 | "Can a proposed mapping support an exact principal match?" Earlier evidence joined asserted review state, relation and historical fields. The new banking proof establishes the named-designation case and removes it on revocation. A field-to-ontology-term or revision-owned F01 witness cannot be issued by the accepted profile. Scoped status remains PARTIALLY_VERIFIED. |

| Review state at export | Archive SHA-256 | Recovered semantic snapshot |
| --- | --- | --- |
| APPROVED | `75e1efa8433782d071e13c28a634c28be658a8b3522c30e4845c5b01ccc9c1c2` | `bc03e288-762c-46ec-91c4-c58d8e449d38` |
| REVOKED | `d11b3fd6296f53d712ff01b77850e233e244a11e72a56a2b4d51dd9d164cad0f` | `c5df276d-5b66-480f-96d1-f3a83ba00379` |

The fourth-provider direct client used request SHA-256 `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839` at the four-provider snapshot `ac79eb35-c630-4388-801b-59811cea854b`. Historical archives passed logical comparison, verified reload, authenticated replay and reopen.

| Historical installation | Verified archive SHA-256 |
| --- | --- |
| karabakom.example | `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` |
| banking | `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b` |
| manufacturing | `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7` |
| insurance | `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40` |
| cross-domain | `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317` |

## 31. Bounded timings

| Operation (milliseconds) | First | Warm 1 | Warm 2 |
| --- | --- | --- | --- |
| Registry approval | 89.024 | 19.282 | 18.644 |
| Resolve both endpoint selectors | 0.958 | 0.153 | 0.104 |
| Directional match | 21.982 | 0.238 | 0.179 |
| Full HTTPS mapping search after restored JVM startup | 504.956 | 104.105 | 116.841 |

The component probe ran in a separate JVM on the verified approved restore. Columns are first and repeated calls in that JVM. The first directional match performs a review lookup after the standalone lookup measurement. Repeated matches reuse its request-local cache. The full HTTPS samples were the first Discovery call and two repetitions in a newly opened restored server. The database and OS caches were uncontrolled. These synthetic elapsed times do not qualify production capacity.

## 32. Ontology and platform integrity

All 336 tracked ontology paths were byte-identical to both the pre-edit copy and Step 22.3 delivery. The packaged ontology root contained ten JARs. Loading the seven native module resources from the packaged classpath and counting their RDF declarations returned 51 OWL classes, 95 object properties, 50 datatype properties, 44 controlled individuals and 819 distinct triples. All 13 named composition tuples (document, graph and quad counts and full SHA-256) agreed with the historical Step 22.2 inventory. [Reference composition inventory](semantic-discovery-governance-completion-verification.md#packaged-ontology-identities)

| Installation | Documents | Graphs | Quads | SHA-256 |
|---|---:|---:|---:|---|
| banking | 202 | 17 | 164985 | `c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834` |
| bfo | 9 | 9 | 2209 | `0001082fcd07a275bf554cfbce4491f49cabe3359ffe4204487fa8a16684a455` |
| bian | 16 | 12 | 10266 | `7b2065c0de1c329afbbdd106f31701bef1fe3fe4f7a63e85bdc7ce08818ea304` |
| cross-domain | 204 | 19 | 168509 | `d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74` |
| financial | 194 | 12 | 155484 | `a5bfe7e88659a43d681a88bd58ef82230d5b65bb09508bcb055d52f03f764036` |
| insurance | 195 | 13 | 155595 | `264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31` |
| iof | 12 | 10 | 9026 | `eaae67ed7808f2ba14c1bd6c0b482075ae3a898c2599276a7f598823f22490c6` |
| iro | 9 | 9 | 940 | `6a675214c2696ab4d95648d82328788351b9847700c58d60be052b50f14e1689` |
| karabakom.example | 8 | 8 | 829 | `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` |
| manufacturing | 17 | 14 | 13743 | `43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a` |
| omg-classifiers | 13 | 9 | 1364 | `08ebb80b6bad1be6d1bdb0aa6d83bc5045f9cb540972180ed9cc6b213b2f2494` |
| saref | 11 | 11 | 4733 | `20a06cc96da423663ec9da5e08d9ae0e69e0d17179a511c0f7a9afcb7597d186` |
| ssn | 10 | 9 | 1642 | `84b2850b33c7bd77a2b12a1c79c6f5f51525c95737554acb7c7261d5a01175ab` |

## 33. Dependencies

The offline runtime dependency tree was compared by full external Maven coordinate and scope with the Step 22.3 delivery on 2026-12-01. The sets were identical, with 35 distinct coordinates, including Jena 6.3.0, Thrift 0.25.0 and Nimbus JOSE + JWT 10.9.1. No POM changed in Step 22.4. The comparison used the offline Maven-resolved trees from this run and the retained Step 22.3 verification. The independent provider process still uses the SDK and Gson. This closure comparison did not perform a new vulnerability scan.

## 34. Code hygiene and documentation

Removed the conditional-only mapping branch that parsed RDF review assertions, its local review-validity interpretation and the selector helper that collapsed designation and citation to an untyped string. The registry now shares its effective-decision selection across projections and its existing reviewer IRI generation across publication and projection. The withheld-governance scan still covers hidden governance declarations and authority withdrawals. Review conflicts and withdrawals are checked against the trusted journal, removing the obsolete reverse RDF review scans that previously suppressed an otherwise authorized positive match.

Kept the original public request, field, condition and consumer-grant construction contracts for existing callers, and retained the original review inspection API. Kept historical menu entries, failure reports, SHACL profiles and selector representations. The additional test server wraps the real service at its final read check. The measurement program reads an actually approved restored store. Neither provides an approval or writes a semantic snapshot. The root roadmap, Discovery, registry, persistence, authorization, OpenAPI and active F01 guidance describe the implemented profile. All 31 pre-existing analysis documents matched the initial workspace byte for byte. Cleanup removed the redundant task-created intermediate build copy after its processes exited. The initial and final source copies and execution logs were retained under `%TEMP%\karabakom-224-42360`. The final logs use the `acceptance-reactor`, `acceptance-governed`, `acceptance-historical` and `acceptance-package` names. Unrelated working-tree edits and earlier qualifications were outside cleanup scope.

## 35–36. Executable verification

| Command or check | Executed result |
| --- | --- |
| `mvn -o -B clean verify` | Final source-copy reactor BUILD SUCCESS in 04:34 min. The preceding workspace reactor also passed in 5 min 10 s. Surefire recorded 642 distinct passing class/name pairs, all 641 baseline pairs retained, zero failures, errors or skips. |
| `python tests/packaging/discovery/qualify.py` | Exit 0. Real HTTPS registration, publication, review, search, direct invocation, revocation race, approval and revoked recovery, expiry, negative controls and four installation profiles. |
| `python tests/packaging/verify.py` | Exit 0. Full independent packaged suite, including its own invocation of the governed harness, cross-domain setup, registry, SDK and runtime checks. |
| `python tests/packaging/verify-upgrade.py qualify <reactor> <originals> <archives>` | Exit 0 on copies of all five retained stores. Each logical comparison returned zero. |
| `mvn -o -B dependency:tree -Dscope=runtime` | Exit 0. Same 35 external compile/runtime coordinates as Step 22.3. |
| `git diff --check` and `git diff --cached --check` | Exit 0. The index matched HEAD. New and modified files also underwent a step-relative whitespace check. |
| OpenAPI and example | Parsed OpenAPI 3.1, resolved its local schema references and validated the executable documented request. The schema rejected an owned-element pin missing its owner. The documentation example reproduced the exact request digest in section 20. |

Only the existing single store owner performed semantic writes. Receipts, snapshots, ontology resources and earlier reports in the user's workspace were preserved. No Git reference or staging decision changed.

## 37. Remaining scoped limitations

The registry binder requires precisely the stable mapping, revision, two endpoints and context as packet subjects. Its predicate allowlist admits designation, endpoint role and business purpose, and requires exactly one designation on each endpoint. It cannot bind an exact definition graph and dependencies for stable-resource, resource-revision, owned-element or Core-citation endpoints, or authenticate additional context dimensions. The native HTTPS owned-parameter experiment reproduces this limit with a valid published proposal. Completing those families requires an extended authenticated content-binding profile. Inspecting more RDF in Discovery would not supply that evidence. Technical correspondences remain separate from semantic value identity. F01 and the first functional Discovery milestone remain open.

## 38. Individual acceptance matrix

| Gate | Result | Evidence |
|---|---|---|
| Authoritative registry integration | Pass | Shared binding and effective history, sections 2 and 12 |
| Immutable revision evaluation | Pass for designation profile | Exact content and successor/expiry sequence |
| Controlled relation semantics | Pass for implemented subset | EXACT only, relation matrix and RELATED test |
| Input direction | Pass | Native HTTPS and inverse component test |
| Output direction | Pass | Banking and native HTTPS and inverse component test |
| Capability compatibility | Pass for designation profile | Separately approved native capability proposal |
| Complete supported endpoint selectors | Open | Authenticated issuer cannot bind four selector families |
| Revision-owned element integrity | Partial | Exact structural checks exercised, published owned parameter denied at authorized review inspection |
| Applicable context | Partial | Exact business-purpose profile verified. Extended context lacks authenticated coverage. |
| Effective independent review | Pass | Real independent JWT holder and separate publisher |
| Negative review lifecycle | Pass | Rejected, revoked, expired, conflicting and pending states |
| Snapshot consistency | Pass | Concurrent HTTPS revocation yielded 409 |
| Confidentiality | Pass for qualified projection | Hidden supporting evidence and conflicting judgment withheld |
| Mapping explanations | Pass for designation profile | Actual digest, directed selectors, review and publication compared with inspection |
| Positive HTTPS match | Pass | One established provider after publication |
| Identical request throughout | Pass | Same SHA-256 across the lifecycle |
| No early approval | Pass | No result before publication, after proposal or during pending review |
| No stale approval after revocation | Pass | Zero after targeted revocation, including after reload |
| Positive independent of direct and ontology paths | Pass | Distinct named meanings, unchanged ontology, same request with zero before approval |
| Mandatory constraints preserved | Pass | Four independent contract or protocol failures |
| Native-only installation | Pass | Directional input/output and capability cases |
| Banking | Pass | Positive governed output and five-provider regressions |
| Domain independence | Pass for scoped cases | Same evaluator and local designations in insurance and manufacturing |
| Restart and recovery | Pass | Approved and revoked independent JVMs and five archive checks |
| Fourth-provider proof | Pass | Live provider counts 3, 4 and restricted 3 |
| Banking gold set | Pass | Operational distractors excluded |
| Platform integrity | Pass | Test identities, ontology bytes, composition inventory and dependency comparison |
| Hygiene | Pass for changed scope | Active docs, diffs, source review, compatibility and archival checks |
| Complete regression run | Pass | Section 35–36 |

FAIL — Mandatory Governed Mapping Compatibility acceptance criteria remain unresolved.
