# Step 22.7 — Governance and authority qualification

## 1. Repository and regression baseline

On 2 December 2026 the checkout was on `main` at `c53c946c4355f53fd47ad26516dc47253fc3f3e9`, even with its upstream. The index matched HEAD. Tracked modifications and untracked modules, fixtures, reports and edition resources already existed. The baseline inventory extracted **649 distinct class/test-name pairs** from the existing Surefire XML before building. These identities exactly matched the 649 cases parsed independently from the retained Step 22.6 final-source reactor. The baseline and final sorted manifest SHA-256 values are `46dae9b692181efcfadb50b090a9c57860b763b26348d7ad4f3296157019e10c` and `9f9be7d9b144cbf04786a4ecc80a05e60ae133d74bdffbf47dea9dda5a66a859`. The local evidence directory is `%TEMP%/karabakom227-19sbf0z3`. It contains the sorted identities, raw file fingerprints, Maven and HTTPS logs.

## 2. Original governance gap matrix

The starting requirements come from the [Step 22.2 governance assessment](archive/historical-analysis-2026-12-12.zip "member: semantic-discovery-governance-completion-verification.md") and its [predecessor](semantic-discovery-completion-verification.md). The accepted model covers the scoped mandate in E04. A future requirement to select a mandate solely through a usage-policy operator would need architectural approval.

| Requirement from the preceding assessment | Classification at entry | Implementation or boundary |
|---|---|---|
| Purpose, declaration interval, organization and category | Missing test coverage for combinations | Existing evaluator and administrator-controlled consumer attributes |
| Exact policy edition | Missing evaluator behavior | Optional request pin, effective interval and conflicting editions of one policy history |
| Source mandate independently endorsed | Missing authenticated issuance operation and authorization evidence | Dedicated authority permissions, private endorsement and separate publication |
| Authority scope and successor handling | Missing evaluator behavior | Exact subject and role, stable history or exact edition, no traversal of supersession to inherit a mandate |
| Competing declarations and concealed constraints | Missing evaluator behavior and test coverage | Conflicting actors, hidden inbound restrictions and visible or hidden withdrawals prevent establishment |
| Support for a declaration | Missing enterprise assertion or authorization evidence | An issuer needs a published declaration and its evidence. A supporting record names its issuer, observed instant and representation |
| Actual age of operational data | Missing enterprise assertion | A declared maximum age leaves measured freshness unestablished without an observation of the operational representation |
| Mandatory independent endorsement specified inside a usage constraint | Missing metamodel expressiveness | No Governance predicate on UsageConstraint identifies a required AuthorityAssertion or expresses an independent-issuer condition. The request can explicitly require an endorsement |
| Arbitrary policy composition and legal truth | Explicit future capability | No policy precedence language. The authenticated business issuer is accountable for the mandate |

## 3. Governance metamodel expressiveness

ADR 0016 defines descriptive governance. Subject scope is either `aboutResource` or `aboutRevision`. An assertion identifies an actor, issuer, role, business scope and policy edition. It may cite a purpose, interval and evidence. A Governance withdrawal targets one assertion. A supporting reference describes the origin and observation of an identified representation. None of these RDF statements authenticates a principal. In particular, `evidence` is a citation and cannot encode an operator requiring independent verification. ADR 0020 and both native editions retain their prior meanings.

## 4. Component reuse

RegistrationHttp dispatches the new operations through the same authenticated HTTPS listener and bounded JSON reader as mapping reviews. ResourceServer checks the live verified principal, signed scope and exact operator grants. SemanticRegistry links AuthorityAttestations with the registration inbox, ownership map, publication policy and RegistryJournal. Tdb2KnowledgeStore uses its existing transactional dataset. EffectiveAuthority exposes a read-only projection to Discovery. MappingReviews and EffectiveMappingReviews continue to govern mapping decisions.


| Source | Entry point | Responsibility |
|---|---|---|
| [UsageEligibility.java](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/UsageEligibility.java) | `evaluate` | Evaluate usage and declared responsibility, compare scoped authority and construct visible witnesses. |
| [DiscoveryService.java](../../libraries/karabakom-discovery/src/main/java/org/karabakom/discovery/DiscoveryService.java) | `search` | Intersect outcomes and check the semantic head before ordering and returning results. |
| [ResourceServer.java](../../libraries/karabakom-security/src/main/java/org/karabakom/security/ResourceServer.java) | `govern, discoveryGrant, eligibleAuthorityIssuer` | Intersect machine scopes with local jurisdiction and read trusted attributes from the consumer grant. |
| [RegistrationService.java](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/RegistrationService.java) | `Management.authority` | Dispatch authenticated operations to the registry implementation. |
| [SubmissionPolicy.java](../../libraries/karabakom-registration/src/main/java/org/karabakom/registration/SubmissionPolicy.java) | `parse, stableType` | Enforce reserved subjects and typed intake. Resolve the native resource hierarchy for stable scope. |
| [SemanticRegistry.java](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) | `authority` | Dispatch issuance and provide the separate read-only projection. |
| [AuthorityAttestations.java](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/AuthorityAttestations.java) | `bind, execute, effective` | Check original publication, current immutable definitions, issuer independence and effective private provenance. |
| [RegistryJournal.java](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/RegistryJournal.java) | `issueAuthority, transitionAuthority, authorityHistory` | Internal persistence contract for issuance, publication, invalidation and inspection. |
| [Tdb2KnowledgeStore.java](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java) | `describe, issueAuthority, transitionAuthority` | Project hidden inbound target markers and commit decisions within the existing TDB2 writer. |
| [PublishedDescription.java](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/PublishedDescription.java) | `Description` | Keep the snapshot, composition, active subjects, references and withheld targets together. |
| [MappingReviews.java](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/MappingReviews.java) | `bind` | Existing independent binding for mapping decisions. |
| [EffectiveMappingReviews.java](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/EffectiveMappingReviews.java) | `approval` | Read authenticated mapping witnesses independently of business authority. |
| [DurationEditionTransfer.java](../../tools/storage/org/karabakom/tools/DurationEditionTransfer.java) | `main` | Verify the existing archive adoption path against a fresh installation. |

## 5. Usage policy

UsageEligibility checks every applicable usage declaration against the evaluation instant and requested purpose. The policy revision must identify a Core ResourceVersion owned by a GovernancePolicy. Both the declaration interval and the policy edition interval apply. An explicit `requiredPolicyRevision` must agree across the applicable constraints. Unknown, unsupported, concealed, ambiguous and unmet mandatory conditions cannot yield established eligibility. A supporting citation must resolve visibly for the usage qualifier. A successful usage condition names its declaration, stable resource or revision, purpose, policy edition, applicable organization and category, declaration interval and edition interval.

## 6. Trusted consumer attributes

DiscoveryService obtains organization and category from the locally configured consumer grant selected by ResourceServer. The strict HTTP parser admits neither override. UsageEligibilityTest exercises absent, mismatched and matching local attributes. The packaged banking gold set also distinguishes an authorized organizational consumer from a restricted consumer.

## 7. Responsibility and authority

A visible current ResponsibilityAssignment can describe a duty, actor, scope and subject. A provider may publish an AuthorityAssertion. The legacy `requiredAuthorityDeclaration` criterion requests an applicable declaration. An independently attested requirement additionally needs an endorsement in the private authority journal. Owning a resource, passing registry publication, holding a mapping-review permission or belonging to an application category supplies no such endorsement.

## 8. Trusted issuance

The issue operation reconstructs the original published packet, verifies its digest and original composition, confirms the assertion was absent from the publication base, reads exact definitions and checks the jurisdiction over the declaration and its evidence. TDB2 records a server-generated identifier, issuance instant, source receipt, original digest, policy identity, base, composition and authenticated issuer/client/subject tuple. The public issuer identifier derives from the authenticated tuple. History and Discovery expose a projection. Raw tokens are absent.

## 9. Authorization and jurisdiction

The separate operator permissions are `registry:authority:read`, `registry:authority:issue`, `registry:authority:publish` and `registry:authority:invalidate`. Each needs both the corresponding signed token scope and local resources. Grants cover the assertion, governed target, actor, declared issuer, role, scope, purpose, policy, evidence and its identifiers. The assertion and target must belong to the authoritative provider. Issuance verifies the governed subject against its actual native type. Revision scope requires an exact revision and its stable owner. Stable scope requires a history and excludes revision identities. The original submitter and endorsing principal must be independent. Publication requires a different client and subject from the endorser. Discovery also checks the declaration owner against the candidate provider.

## 10. Content binding and publication

Callers supply the expected snapshot, receipt digest and composition. Issuance remains pending. Publication rechecks the packet, authorization, effective interval and issuer eligibility. Publishing or invalidating advances the semantic head atomically with the private journal transition. Retry keys are scoped to the principal and operation and bound to the exact request fingerprint. A declaration has a bounded history of 128 endorsements. The targeted rollback test forces authorization failure after writes have been staged.

## 11. Effective authority

The read-only query names the expected semantic head and the exact declaration. Discovery compares the requested purpose, role, business scope and optional actor, policy edition and public issuer. It checks visibility, declaration validity, policy validity, supporting evidence, candidate ownership and the effective endorsement. A persisted decision under a different composition cannot establish current authority. The implementation establishes authenticated provenance and applicability. It does not retrieve the underlying representation or independently certify the issuer's business judgment.

## 12. Validity, invalidation and conflicts

Intervals include the start and exclude the end. An expired declaration, pending endorsement, targeted invalidation or withdrawal prevents that evidence from establishing authority. A stable subject can govern an explicitly identified history. An exact revision cannot establish authority for its successor through Core supersession. Incompatible purposes and distinct applicable editions of the same policy fail conservatively. Competing actor declarations within the requested role, scope and purpose cannot be resolved by publication order.

## 13. Confidentiality

The store detaches only granted subjects. For inbound declarations it marks affected targets when an active restriction or withdrawal lies outside the consumer projection. The evaluator checks those markers and the visibility of the endorsement jurisdiction and issuer before returning evidence. The restricted consumer in the authority fixture lacks the public issuer grant. The banking fixture also has a reader scoped to D with the competing declaration withheld, and a reader for whom the C usage restriction is hidden. Administrative history needs a separate read grant across the exact recorded jurisdiction. Provider-authored registration packets cannot create subjects in the reserved server namespace.

## 14. Discovery integration

A mandatory role and scope also require an explicit purpose. Independent contract, semantic and binding assessments still contribute to the overall outcome. Runtime membership and lease requirements still apply before a provider can appear as an active result. Authorization precedes external ordering, truncation and counts. The final semantic-head check detects an intervening publication or invalidation. The canonical fourth-provider consumer request and the provider SDK have no administrative authority operations.

## 15. Explainability

The public response identifies the captured snapshot and composition. A positive authority witness includes the exact declaration, attestation, public issuer, publication snapshot, actor, role, purpose, policy edition, subject, scope, interval bounds when present and supporting evidence. Usage outcomes distinguish purpose mismatch, policy edition mismatch, policy edition conflict, missing evidence and unsupported qualifiers. Freshness uses `OBSERVATION_FRESHNESS_UNESTABLISHED`. An aggregation window, timestamp of publication and lease renewal cannot establish an operational observation time.

## 16. Positive HTTPS qualification

The packaged scenario runs four independent provider JVMs, a secured registry/Discovery JVM and an external consumer. A and B have provider declarations. C receives its own published endorsement for the requested purpose but has a conflicting UsageConstraint. Its governance result is USAGE_PURPOSE_DIFFERS. In banking D has competing actors. In the other installations D lacks the required mandate. A separately authenticated operator endorses A's exact published declaration, a second principal publishes it, and an authorized targeted invalidation ends its effectiveness. The consumer repeats the same role/scope/purpose request. The banking scenario in the complete packaged run produced **0, 0, 1, 0**, with only A compatible after publication. The full banking query appears in [the Discovery guide](../semantic-discovery.md). Its JSON fields and composition were compared with the executable harness fixture. Using the harness serialization, the reconstructed request body has SHA-256 `8c65834c31b1214985e46491c89165cc621ebafec3257876d26138bb2f4925f3`.

## 17. Negative qualification

The packaged scenario checks denied provider issuance, caller-selected issuer, out-of-jurisdiction inspection, unauthorized history and publication, incorrect content digest, a concealed public issuer, idempotent issuance and concurrent publication retry. It checks actor, issuer, role, scope, purpose, input, unit, duration, grouping and missing mapping evidence independently of the surviving endorsement. The banking scenario submits a forged reserved subject over HTTPS and deregisters the otherwise-qualified active provider before re-registering it. Component tests cover a hidden withdrawal, expired authority, conflicting actors, an exact predecessor and a missing supporting reference.

## 18. Native and multi-domain qualification

The authority fixture uses the same service and evaluator on native, banking, insurance, manufacturing and combined installations. Insurance uses an enterprise-local claim-status code. Manufacturing uses an equipment measurement. These synthetic designations represent fixture contracts. They carry no sector certification. The complete packaged run recorded the following attestation identities. Counts are compatible providers before issuance, while pending, after publication and after targeted invalidation.

| Installation | Subject | Counts | Attestation |
|---|---|---|---|
| Banking | Exact revision | 0, 0, 1, 0 | `1c8a270e-5b57-4cd3-996f-4d3295144699` |
| Native only | Exact revision | 0, 0, 1, 0 | `3efd3def-3840-4504-a18e-341192dba7ba` |
| Insurance | Exact revision | 0, 0, 1, 0 | `3ce9b7ad-fb47-494e-b40a-b0100829f27e` |
| Manufacturing | Stable resource | 0, 0, 1, 0 | `b2708f35-079c-4d60-85e7-0a26a9167874` |
| Insurance and manufacturing | Stable resource | 0, 0, 1, 0 | `ae89483b-9d64-4aaf-b5df-1c97bc4d827c` |

## 19. Snapshot consistency

An endorsement is issued against one head. A different head cannot publish that pending endorsement as a fresh decision. Each effective lookup requires the expected current head, checks the active authorization policy and uses the caller's evaluation instant for declaration and edition bounds. The store test checks a stale invalidation and durable rollback. The HTTPS race issues concurrent copies of the same authenticated publication request and requires identical recorded responses. Two differently keyed invalidations then compete at one base. One succeeds and the other receives STALE_SNAPSHOT.

## 20. Restart and cold restore

In the complete harness banking scenario, attestation `1c8a270e-5b57-4cd3-996f-4d3295144699` survived restart and cold restore while published. The consumer obtained zero active results with empty lease state and one after providers re-registered. The published archive SHA-256 was `33464177c2a562bf3982221115e8a8ada9ca5f0dfb5b52cdc1e170da21bca418`. After targeted invalidation, the verified archive SHA-256 was `b7964652dfb199a1ecb56a1f8a717ce3258d8a422e35a2a20ceb8887bb210d36`. The harness reopened that restored installation and compared the projected history. The issuer-permission change on a copy of the published archive removed current eligibility while preserving the original inspection history. See `verified-packaged.log`. It compares identifiers and publication and invalidation snapshots without reissuing any decision. The separate `verify-upgrade.py qualify` execution exited 0 on copies of all five retained originals. The application reopen, receipt replay, isolated writes and archive restore checks are recorded in `verified-recovery.log`. The following archive identities were checked.

| Historical store | Archive SHA-256 |
|---|---|
| Native | `f51fdeb2dee2b4c11b25890ea0d4124f0ef27412a628b43e018ddef5d06b8c9e` |
| Banking | `c8d4dc647ec0c2d25e9d128e422f153b115e5f6b0afaa7c759dc19711077ab3b` |
| Insurance | `19f0df09cf1894a8df1026a827e05ceb6e626f6d0ae406d4c4b0873c581a1b40` |
| Manufacturing | `ec7fa197190db4cf7d76c55050b71e2586a1e3e76acb1ab881a35969a570f2c7` |
| Combined | `4be020ff05daaab0f4d96049189e190bbfb908e15b1b0e6f8e6707e0a6f5a317` |

## 21. Ontology edition compatibility

The pre-edit inventory covers **349 ontology source files** outside build output. Its normalized path-to-SHA-256 map has digest `b1ffdab9fa5ad1037e63430622e4ac717366773df94f6c3aada663c74e852ae8`. The current native edition retains seven modules, 51 classes, 95 object properties, 51 datatype properties, 44 controlled individuals and 823 distinct triples. Its predecessor has 50 datatype properties and 819 triples. Publication checks the original decision composition. DurationEditionTransfer has no authority-specific migration. All 13 measured composition pairs matched the full digests in section 13 of the Step 22.6 report. Native-only remained `6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4` and `97ac0d71f462db5348acdc73d286c73459fc2fa38df6f90a5f430ad9e4025ad4` across the two editions. A verified upgrade of the banking authority archive preserved the original inspection record while the updated catalog returned no effective endorsement. Independent OwlProbe executions on the seven-module closure of each native edition reproduced 14 UseOfUndeclaredAnnotationProperty violations in each of OWL 2 DL, EL, QL and RL. The prior assessment is unchanged. See `owl-previous.log` and `owl-new.log`.

## 22. Mapping regressions

In the packaged banking scenario, all five selector families produced one compatible result after approval and zero after targeted revocation. They covered designation, stable resource, resource revision, contract-owned parameter with a citation and schema-owned Data element with a citation. The separately approved BROADER citation yielded zero at snapshot `c179ed2a-5e85-4171-80cc-aba028226cd4`. Authenticated mapping recovery compared restart, restored history, rollback and changed grants against archive `52d5208b0f93052c6481b57aecf92def22b8573229f3fc8523ea63485a22c3ee`. Mapping proof and business authority have different journals and read contracts.

## 23. Grouped and duration regressions

All five packaged duration runs selected B for PT30M and C for both PT60M and PT1H. Each repeated its PT30M historical grouped projection after restart and restore. The banking grouped snapshot was `391132e1-8fad-4a3d-9d3a-ba0ff4c281f7`. In the new-edition mapping rehearsal one duration match at approval snapshot `f8d9783e-c4ac-423e-b0ac-14c4b4f65ffb` became zero at revocation snapshot `3d5ed5ad-8724-49c0-a8e8-d678fab7721c`. The grouped mapping returned one at `692cc073-de36-42c9-b6b6-abc8e649a975` and zero at `3bb84f09-2daa-4269-9704-940441705ae5` for the same request. The authority scenario independently excluded an incompatible group and duration while A held an effective endorsement.

## 24. Fourth provider and banking gold set

The canonical consumer request retained SHA-256 `d737bb548cfe902cffcd030823035e30d34d71b0b981ad3af2dceed655abd839`. The complete harness obtained three live bindings at snapshot `7a97b836-88f6-48a2-8b0a-6f310dc26268` and four at `ef2fb80f-0cdd-4f94-8f8f-b3d916895a70`. The restricted consumer retained three and the authorized consumer invoked the fourth provider directly over HTTPS. In the gold set only the current loan-principal provider qualified among five active published providers. The exact policy edition probe accepted the first edition and excluded the second. Its request changed only the policy pin.

## 25. Workload protection and performance

The management listener retains its JSON body bound of 8,192 bytes, concurrency admission and rate limit. Discovery retains the subject, triple, explanation, candidate and deadline limits. The harness observes rate limiting and retries reads within a bounded loop. Local elapsed times include transport, JWT authorization, semantic reads and serialization. The complete harness recorded 25 successful banking search observations, including negative conditions, positive endorsements and restart reads. Minimum, median and maximum elapsed times were 17,922,400, 36,862,100 and 96,652,900 ns. This sample does not qualify production capacity.

## 26. Dependencies

Compared the SHA-256 digests of the resolved third-party runtime classpath against the Step 22.6 manifest. All 35 JAR names and hashes matched, including Jena 6.3.0, libthrift 0.25.0 and Nimbus JOSE + JWT 10.9.1. No dependency-closure change triggered a new vulnerability assessment.

## 27. Code hygiene and documentation

The store's two mapping-specific retry helpers were replaced with typed helpers shared by mapping and authority. The authority routes reuse the bounded registry JSON reader. The original public request/decision constructors have existing callers. The initial operation check protects access to private bindings. The transaction callback rechecks authorization before commit. Both checks are required. The SDK and historical edition transfer retain separate responsibilities. No module, dependency or ontology resource was removed. The README roadmap, Discovery, Governance, security, persistence and OpenAPI documents now describe the implemented operations. The competency inventory separates historical assertion inspection from authenticated E04 evidence and identifies the A06 observation-time boundary. Superseded descriptions of independent authority and mapping availability were removed from the active guidance. Historical reports and ADRs remain historical evidence. A focused Python import refreshed the pre-existing untracked `tests/packaging/discovery/__pycache__/qualify.cpython-314.pyc`. Its pre-task byte hash was unavailable. The generated cache was retained. Later focused invocations disabled bytecode writes.

The baseline fingerprint covers **50 analysis files**, including **35 Markdown reports**. Its normalized path-to-SHA-256 map has digest `116d22e02e2ddc3824b8b0aa0a26c630337f021a12d3493cd2568ed0b1ee80a4`. The complete tracked diff and the 26 affected source, fixture and documentation files were reviewed. Both Git whitespace checks passed. All 400 protected path fingerprints matched at close, including both ontology editions, historical analysis assets and the index. Both OpenAPI YAML documents parsed successfully, with 14 registry paths and one Discovery path. The initial raw Git index SHA-256 was `5cb6144efac18f3f1b3b52ddc134834aebf812ae15e98698f375bb9342246171`.

## 28. Maven regression

Temurin 27.0.1 completed `mvn -o -B clean verify` in 2 minutes 20 seconds. Surefire recorded **658 tests, 658 distinct identities, 0 failures, 0 errors and 0 skips**. The baseline set difference was empty. Eight new UsageEligibilityTest cases cover the exact edition interval, successor, declared freshness, support/conflicting actor, conflicting editions, hidden withdrawal, stable-resource conflicts and exact usage scope/audience evidence. StoreTest adds one transactional rollback and reopen case. The class/name manifests are `tests.json` and `verified-tests.json`. The build logs are `scope-focus.log` and `verified-reactor.log`.

## 29. Packaged verification

An intermediate harness read a JAR while a focused build was replacing it. The final harness uses a fixed packaged build. A subsequent run exposed a capability-only inventory regression at RegistrationCheck.checkDiscovery. Restoring the existing conditional inventory outcome kept the separate governance result intact. The final run passed the banking investigator, hidden-consumer and repeat checks at that same entry point.

`python tests/packaging/verify.py` exited **0**. Its five new authority scenarios made 89 measured Discovery requests. The harness also recorded 13 composition comparisons, 25 scalar duration requests, ten historical grouped-duration requests, five historical grouped HTTPS regressions and 25 owned-selector observations. Sections 16–24 identify the resulting providers, snapshots and original-request digests. The separate five-store recovery command also exited **0**.

| Evidence log | SHA-256 |
|---|---|
| `verified-reactor.log` | `ad451daf22eeb8fc82e58f078a6575f8811525b989034bd04e0c1b55d6bd9793` |
| `verified-packaged.log` | `baee58126e90a41617829fc049c9eb98231896912e1ac9e18a164bcf16eedf1c` |
| `verified-recovery.log` | `5d5054e375e7602753752fb0ea727e22940da55477e6119307b4a5e169d4567d` |

## 30. Remaining mandatory blockers

None for the original mandatory governance requirements supported by the accepted metamodel. The policy-operator expressiveness limit in section 3 and the operational freshness boundary in section 15 remain explicit.

## 31. Remaining non-mandatory limitations

Declarative support identifies evidence. It does not prove the truth of every underlying fact. Actual operational freshness needs an observation tied to provider data. Static YAML administration retains its existing scaling limits. There is no general policy language, legal certification or automatic provider invocation. E02 still needs distribution coverage. B03 and B04 need customer-risk and loan-to-collateral scenarios. These questions remain inputs to the later multi-domain acceptance decision.

## 32. Individual acceptance matrix

| Acceptance criterion | Executable evidence |
|---|---|
| Supported usage qualifiers and trusted attributes | UsageEligibilityTest checks purpose, organization, category, policy interval, scope, conflicting editions and unsupported qualifiers. The banking exact-edition HTTPS probes exercise the v1 parser. |
| Provider responsibility and declared authority remain distinct from endorsement | The four-provider scenario first accepts A, B and D without an endorsement requirement. A and B have provider declarations. The unchanged endorsement query initially returns zero. |
| Scoped, independently issued positive authority | The positive HTTPS witness must match the published attestation UUID, originating declaration, public issuer, publication snapshot, exact subject and evidence record. |
| Actor, role, purpose, scope, policy and validity | The secured consumer varies actor, issuer, role, scope and purpose. The component tests exercise half-open validity, policy edition, successor and missing supporting reference. |
| Unauthorized issuer, substituted identity, provider forgery | Provider issue and out-of-scope inspection return 403. An injected issuer field returns 400. A reserved subject in an actual registration submission returns 422. |
| Separate publication and ineffective pending state | The issuer cannot publish its own request. Pending is visible to the authorized operator and yields AUTHORITY_PENDING for the authorized consumer. |
| Content binding, replay, race and rollback | Incorrect digest returns 409. Identical concurrent publication retries replay one transition. Competing invalidations produce one success and one stale request. StoreTest verifies rollback after authorization failure inside the writer. |
| Competing declarations and invalidation | UsageEligibilityTest checks conflicting actors. The unchanged HTTPS query loses A after targeted invalidation and the original endorsement remains in history. |
| Hidden governance and authority evidence | Withheld policy targets and hidden withdrawals yield unresolved outcomes. The restricted consumer sees neither the private attestation ID nor its public issuer. |
| Unknown and unsupported mandatory requirements | Missing local attributes, missing evidence, unsupported qualifiers and actual freshness each have negative component coverage. |
| Independent constraints and provider invocation | The independent authority scenario exercises a mismatched purpose, missing input, incompatible unit, duration and group, missing mapping approval and absent runtime lease. The separate canonical onboarding proof exercises direct consumer invocation. |
| Bank lifecycle over actual HTTPS | The role/scope/purpose request must return 0 before endorsement, 0 while pending, 1 after publication and 0 after invalidation. In banking C receives an independent endorsement and still fails the usage policy. |
| Domain independence | Native, banking, insurance, manufacturing and combined installations use the same registry and Discovery classes. Manufacturing and combined qualification exercise stable-resource subject scope. |
| Durable provenance and historical authorization | Compare public history on restart and after cold restore of both published and invalidated decisions. Current read grants control the history. |
| Prior ontology editions and incompatible compositions | Compare both compositions across all 13 profiles. The authority edition rehearsal compares original history after adoption and checks current catalog eligibility without a runtime lease. |
| Mapping, grouped, duration, onboarding and gold-set regression | Complete packaged harness, including original selector-family, F01, targeted review revocation, historical grouping, duration and unchanged fourth-provider request. |
| Full regression, dependencies and repository integrity | Compare every original Surefire identity, runtime JAR digest, protected resource, prior analysis file and raw index. Both Git whitespace checks and the inspection of added lines in untracked sources passed. |

The first functional Semantic Discovery milestone remains open. Step 22.8 — Multi-Domain Final Acceptance is next.

PASS — Step 22.7 complete. Governance & Authority Qualification accepted.
