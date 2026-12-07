# Step 24.14 early feasibility gate

**Subsequent maintainer disposition: EARLY FEASIBILITY — ACCEPTED FOR IMPLEMENTATION BY MAINTAINER.** The maintainer found a credible architectural path and authorized Step 24.14.1 implementation. This is an implementation authorization, not a qualification exception or a PASS for any unexecuted check. All earlier NOT PASS findings and experimental limits below retain their historical meaning. Step 24.14.1 [implementation qualification](step-24-14-1-catalog-qualification.md) is tracked separately.

Original source-assessment status: **NOT PASS** for starting production Step 24.14.1. This original finding is retained as historical evidence. The approved product sequence is recorded in [ADR 0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md).

| Boundary | Existing evidence | Gate finding |
| --- | --- | --- |
| Active enterprise vocabulary projection | `EnterpriseKnowledgeStore` has immutable definition packets and active/reference snapshot membership; `Tdb2KnowledgeStore.view` composes selected packets. | Feasible persistence base. A vocabulary-specific, authorized projection and graph role remain to be demonstrated. |
| Snapshot consistency | `Tdb2KnowledgeStore.commit` checks the expected head and validates before publishing membership in one write transaction. | Feasible base; the catalog reader, matcher and publisher must pin the same edition. |
| Canonical identity and duplicate prevention | `Tdb2KnowledgeStore.define` rejects the same RDF subject in a different packet and conflicting same-name contents. | Exact identity safeguard exists. Semantic duplicate prevention remains Step 24.14.2. Namespace authority and concurrent current-head checks require a catalog service. |
| Standard and enterprise interoperability | Installed ontology composition is separate from enterprise assertions; `InstalledConceptIndex` visits only ontology graphs. | **Material gap:** merely activating an enterprise packet does not place its terms in English-3's ontology term index. Treating an enterprise OWL class as an assertion also does not by itself establish the required TBox behavior. |
| Independent deterministic automatic qualification | English-3 exposes evidence families, contradiction and abstention, but its `STRONG_EVIDENCE` remains a private matching proposal. ADR 0028 currently requires a fresh owner assertion and independent individual review for imported bindings. | **Material gap:** no representative automatic publishable semantic evidence contract or qualification proof was found. A score, source assertion or rerun cannot close it. |
| Machine publication authority | `SemanticRegistry` already calls `RegistryJournal.publishApproved` after exact plan, approval, grant and head checks; `ResourceServer.Operation.PUBLISH` is a distinct grant. | Existing publisher is reusable. The approved machine principal and non-human qualification receipt are not implemented. |
| Provider-initiated registration | Native SDK and `RegistrationService` exist; external OpenAPI/MCP/A2A importers and Integration Management acquire private revisions. | Compatible building blocks, but the common authenticated startup initiation and scoped trust policy are later increments. |
| Source correction and targeted requalification | Immutable revisions, receipts and snapshot references exist. | Feasible foundation. Notification, bounded dependency selection and immediate eligibility invalidation are later increments. |

## Decision needed before production catalog work

The smallest likely catalog path is to retain packets and snapshots, add an authorized active vocabulary projection that explicitly preserves ontology term roles, and prove that its selected edition is identical in authoring, validation and English-3 inputs. A narrowly classified vocabulary graph within the same TDB2 store is the fallback if an assertion projection cannot preserve the required semantics. Neither path adds a repository or ontology engine. A focused prototype should show an enterprise subclass of an installed class, a zero-offering abstract capability, private and historical isolation, and a current-head activation conflict.

The independent evidence contract should first be exercised against representative explicit canonical and independently corroborated equivalence cases, plus lexical-only, ambiguity, contradiction, novel and incomplete cases. The policy must identify separately governed corroboration, validate source and contract evidence, and abstain on uncertainty. The existing matcher can supply proposals; a narrowly scoped evaluator may consume those proposals and the current catalog evidence. No second matcher is justified. Until that proof exists, automatic publication feasibility is unestablished. The source assessment cannot honestly claim that the gate passed or authorize production Step 24.14.1 implementation under the maintainer's stop rule.

## Scope and evidence

Read-only inspection of `EnterpriseKnowledgeStore`, `Tdb2KnowledgeStore`, `InstalledConceptIndex`, `DeterministicMatching`, `SemanticRegistry`, `ResourceServer`, ADR 0027, ADR 0028 and the consolidated proposal. No runtime prototype, test, packaged profile or independent review was run. Existing Step 24.13 evidence was not promoted to Step 24.14 acceptance. Physical storage failure and supported recovery remain Step 27 gates.

## Executable remediation (subsequent bounded task)

The original paragraph above describes the earlier source-only assessment. This continuation added **test-only** experiments in `EnterpriseVocabularyFeasibilityTest` and `AutomaticQualificationFeasibilityTest`. No production source, ontology, configuration, public API or accepted qualification record changed. Temporary JUnit stores use the installed native and insurance compositions.

### Proof A: packet projection

The real `EnterpriseKnowledgeStore` accepted an immutable packet containing an enterprise OWL class specializing the installed native `asset/Application` class, an enterprise class without a standard parent, and a provider-free `Capability` individual. The capability was visible through the store's current description projection with no offering. Commit advanced the active membership; a stale base was rejected. Moving the packet to historical references removed it from current active membership, and close/reopen preserved the historical membership and snapshot lineage. The installed ontology graph was never edited.

The **actual** `InstalledConceptIndex` returned no posting for the enterprise class before commit, after active commit, or after reopen. This executable observation confirms that Option A as currently wired cannot supply active enterprise terms to English-3. It does not show that an authorized test-only adapter could not do so. The experimental packet used an assertion graph; it did not demonstrate that enterprise OWL subclass axioms enter the supported ontology reasoning scope. No graph-role classification, namespace authorization, private proposal assessment, same-edition catalog/validator/matcher binding, or standard ontology byte comparison was implemented. Option B was not exercised. A complete Proof A is therefore **NOT_RUN / inconclusive** for A1 formal reasoning and A4–A10 as a group, despite the passing storage observations.

| Scenario | Observed result |
| --- | --- |
| A1 | Formal `rdfs:subClassOf` triple to an actual installed native class committed; reasoning consequence NOT_RUN. |
| A2 | Enterprise class without a standard parent committed: PASS for this narrow structural case. |
| A3 | Provider-free `Capability` accepted and described: PASS for the test fixture. |
| A4 | Existing English-3 index excludes active enterprise term: FAIL for unadapted Option A. |
| A5 | Private proposal isolation: NOT_RUN. |
| A6 | Historical membership persisted; historical matching isolation follows from index exclusion, not from a working active projection. Partial. |
| A7 | Snapshot/base checks passed; shared catalog/validation/matcher edition pin NOT_RUN. |
| A8 | Stale commit rejected: PASS for exact head, not semantic uniqueness. |
| A9 | Historical graph membership and head survived restart: PASS for fixture. |
| A10 | No installed ontology write was made; bytewise integrity comparison NOT_RUN. |

**Projection recommendation:** remain in the existing TDB2 store. Option A needs an authorized, edition-pinned adapter that exposes active enterprise terminology to the existing index and reasoning scope with correct graph roles. If that cannot preserve OWL, SKOS, assertion and capability distinctions, use explicitly classified vocabulary graphs in the same store. This is a later production design choice requiring an executable role and reasoning proof before Step 24.14.1 begins; no production change was introduced here.

### Proof B: matching versus qualification

The test-only evaluator consumes a real English-3 `Decision` and a separate reusable profile containing canonical concept, installed edition, context, input, output and policy edition. It rejects missing exact source revisions and stale profile or policy, abstains on ambiguous matching, and rejects contract/context mismatch. It contains no provider or concept-specific branch. The profile's concept and edition in the positive test are fixed from the installed insurance ontology, not copied from the matcher decision.

One named `CrossBorderOperation` fixture and one `Opaque` fixture with a textual description of cross-border operation and an `operationMode` structural property both produced `STRONG_EVIDENCE`; the latter supplied no canonical identifier. The evaluator qualified the compatible Native, MCP and REST fixture declarations under the same profile and rejected an A2A declaration with domestic context. A lexical-only insurance fixture abstained; contradictory, stale-profile and stale-policy fixtures did not qualify. This shows a limited positive and negative decision boundary, **not** a reusable governed qualification service. The provider declarations and profile are synthetic; their authority, versioning, revocation and independence were not exercised through the governance store. The positive fixtures do not establish remote behavioral truth.

The first identifier-free attempt, named `Opaque` with `operationMode` but no informative description, was `UNMATCHED`; the focused Maven run failed one of four tests. Adding the source description yielded the passing positive case. This is retained evidence that structural fields alone did not support that match; the description contributed retrieval, while independently installed ontology relationships supplied corroboration. It must not be interpreted as permission to lower the matcher threshold.

| Scenario | Observed result |
| --- | --- |
| B1 | Explicit canonical reference with independent contract evidence: NOT_RUN. |
| B2 | Identifier-free insurance fixture qualified by test-only evaluator: PASS for the narrow fixture; governed independence unproven. |
| B3 | Native/MCP/REST declarations reused one profile; A2A context rejected. Protocol normalization and four-origin fixtures NOT_RUN. |
| B4 | Lexical-only insurance fixture abstained: PASS. |
| B5 | Materially ambiguous correspondence: NOT_RUN in this evaluator. |
| B6 | Contradictory candidate did not qualify: PASS for fixture. |
| B7–B10 | Same-label/different meaning, different-label/same meaning across representative sectors, novel and duplicate proposals: NOT_RUN. |
| B11 | Incomplete contract: NOT_RUN. |
| B12 | False or unauthorized canonical claim: NOT_RUN. |
| B13 | Stale profile or policy rejected: PASS for test-only evaluator. |
| B14 | One fixture profile reused for two eligible declarations; persisted steward governance and revocation NOT_RUN. |

**Evidence independence:** the installed insurance ontology's property/domain evidence is separately authored from the tested technical metadata. The test-only profile is independently specified in the fixture, but lacks authenticated stewardship, immutable governance history and current-edition verification. Thus the proof cannot yet establish that actual governance infrastructure supplies sufficiently independent, reusable automatic qualification evidence. The existing matcher is retained; no second matcher or score threshold was added. Banking and Manufacturing positive fixtures and held-out cross-sector decisions remain outstanding.

### Machine authority and later changes

`SemanticRegistry` and `RegistryJournal.publishApproved` already separate validation, approval, publisher grants and atomic membership, but current imported publication requires an independent human review record. No executable machine-principal publication proof was run. Step 24.14.5 will have to transform that exact review/approval contract to accept a non-human qualification receipt while retaining source revision, grants, dependencies and current-head checks. This remediation neither issues a receipt nor invokes a publisher.

Minimum later changes, subject to a passed feasibility gate, are an authorized active vocabulary projection in 24.14.1, complete uniqueness controls in 24.14.2, edition-aware English-3 input in 24.14.3, the provider lifecycle in 24.14.4 and non-human qualification/publication in 24.14.5. No downstream increment was implemented here. Physical storage failure and recovery remain Step 27.

### ADR and qualification record

The inventory contained `0029-immutable-acquisition-evidence.md` and `0030-controlled-interface-ontology-upgrade.md`. The new unified-catalog decision had incorrectly reused 0029. The original ADR and all its historical references remain unchanged. The new decision is [ADR 0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md), and current references introduced for this task were updated.

Focused Java 27 command: `mvn -o -B -q -pl libraries/karabakom-integration -am test '-Dtest=EnterpriseVocabularyFeasibilityTest,AutomaticQualificationFeasibilityTest' '-Dsurefire.failIfNoSpecifiedTests=false'`. The final run passed **4 exact distinct tests**, 0 failures, 0 errors, 0 skips: `EnterpriseVocabularyFeasibilityTest#activePacketPersistsButExistingOntologyIndexExcludesIt`, and `AutomaticQualificationFeasibilityTest#matcherAndReusableGovernedProfileHaveSeparateDecisions`, `#differentTechnicalNameCanStillMatchButNeedsGovernedContext`, `#lexicalAndContradictoryMatcherOutputsCannotQualify`. Surefire XML is under `libraries/karabakom-integration/target/surefire-reports`. An intermediate run failed `#differentTechnicalNameCanStillMatchButNeedsGovernedContext` with `UNMATCHED` on the less informative source fixture; the revised fixture passed. No Standard or Full Qualification is claimed. Independent review, packaged profiles and production acceptance tests were NOT_RUN.

**Final feasibility disposition: EARLY FEASIBILITY GATE — NOT PASS / BLOCKED.** Exact unresolved claims are the active vocabulary ontology/matcher projection with role and edition consistency, independent persisted governance evidence across representative sectors, and a non-human existing-publisher decision path. The smallest alternatives are an authorized active-packet adapter or, if its graph roles cannot preserve semantics, vocabulary graph classification in the same TDB2 store; and a narrowly scoped evaluator over existing English-3 output plus steward-governed profiles. No material architectural impossibility was established, but the executable evidence is insufficient to pass this gate.

### Git integrity for this remediation

Entry and exit HEAD: `3af555a33e23f9cfdb5f61a4883bdc865cc3de86`. Raw `.git/index` byte SHA-256 at entry and exit: `B890953D542AA290EFFA3E3D7EE743C808374131412E20FD7FC5439D051D0BAE`. The fingerprint scope is exactly the raw index file, not `git ls-files` output or Git's 40-character object hash. Logical staged inventory was empty at entry and exit; no index-changing Git operation was performed. `git diff --check` exited zero on the working-tree diff. The earlier response's 40-character index content hash uses a different algorithm and is not compared as a SHA-256 measurement.

Entry working-tree changes were `ROADMAP.md`, `docs/engineering/semantic-governance.md`, `docs/semantic-registry.md`, untracked `docs/adr/0029-unified-enterprise-catalog-and-automatic-governance.md`, the untracked consolidated proposal and this untracked report. This remediation moved only the new decision to ADR 0031, updated current task links and roadmap status, expanded this report, and added the two test-only Java classes. The pre-existing consolidated proposal and historical ADR 0029 were preserved. Experimental stores were temporary JUnit directories; Surefire artifacts are under the integration module's `target/surefire-reports`.

## Subsequent maintainer revision: human confirmation before automatic publication

The preceding source assessment and executable Proof B are retained as historical findings under the **superseded** fully automatic semantic-confirmation model. [ADR 0031](../adr/0031-unified-enterprise-catalog-and-automatic-governance.md) now requires automatic startup registration, acquisition, matching, canonical reuse and validation, followed by independent authorized human confirmation of the exact association and automatic publication. Valid unchanged restarts may reuse confirmation. Fully automatic semantic confirmation is post-release. The experimental `AutomaticQualificationFeasibilityTest` was neither changed nor rerun in this continuation; its previous three passing tests do not establish the revised release gate.

### Continued Proof A

The earlier `EnterpriseVocabularyFeasibilityTest#activePacketPersistsButExistingOntologyIndexExcludesIt` was reused and rerun as part of the focused class. A new test-only adapter obtains the committed packet through the store's current description read, checks the pinned head and active membership, and presents the detached terminology through the existing `ImportStorage.visitOntology` visitor shape. It adds no repository, engine or matcher. `DeterministicMatching.decide` then proposes the enterprise OWL class under its packet edition; the installed standard class remains available in the same index. The test also observes OWL Micro entailment of an instance's installed superclass in the existing semantic-union reasoning session, acceptance of a local semantic reference during the store commit, and visibility through scoped `ConceptExplorer`. The uncommitted private fixture was absent from the projection. After the packet moved to historical references, the current scoped Explorer and the adapter excluded it; a stale pinned head was rejected. The prior test preserves restart persistence of the historical membership.

This establishes a **test-only viable Option A adapter**, not a production catalog service. Its input is a detached store description; the test does not prove complete vocabulary packet extraction, namespace authorization, private *stored* proposal access control, a successor active vocabulary edition, simultaneous catalog/validation/matcher pinning under concurrent changes, SKOS handling, graph-role preservation for every semantic type, or ontology-byte comparison. Existing `Tdb2KnowledgeStore.view` still classifies enterprise packets as assertions, and the production `InstalledConceptIndex` still visits only installed ontology graphs. Option B's explicitly classified graphs were not needed for this bounded positive case but remain the smallest fallback if role-sensitive validation or reasoning cases fail. Recommended implementation mechanism is an authorized, edition-pinned projection over existing immutable packets with typed filtering; introduce explicit graph classification only for a demonstrated semantic-role failure. No production change was made.

### Revised confirmation and publication boundary

The new `RegistryTest#independentHumanApprovalCanPrecedeApplicationPublication` submitted a fixed candidate packet, validated it, denied approval to the application publisher, denied publication before approval, accepted an approval from the distinct reviewer principal, and published and replayed the exact plan under the application publisher principal. This uses the existing registry journal and writer. The fresh three-sector `ImportPublicationTest#acquiredMcpToolUsesGovernedPublication(String)` cases also passed with separate reviewer and publisher principals and source-bound imported evidence. They retain the existing manual assertion step, so they do **not** prove automatic association handoff. The new registry test's candidate is fixed, not an English-3 generated association; no end-to-end automatically generated candidate to confirmation path has been demonstrated.

The exact remaining authentication issue is that `ResourceServer` currently accepts `gty=client_credentials` for operator JWTs. Its reviewer principal can record a distinct subject and enforce grants, but the executed fixture does not establish an authenticated **human** session. A later Step 24.14.5 implementation needs a narrowly scoped, auditable human confirmation entry point (or trusted application delegation preserving verified user identity) that feeds the existing exact-plan approval record. It must keep reviewer independence, current grants, semantic dependencies, validation and head checks, and let a separate application principal invoke the existing publisher. No such production change was introduced in this remediation, and no non-human semantic approval receipt is required.

Pending Confirmation is the validated, unconfirmed association state. Exception Triage holds incomplete, ambiguous, contradictory or otherwise unqualified cases. Human confirmation cannot bypass those failures. Current review/publication records are reusable for exact association, revision and dependency checks, but the automatic association handoff, unchanged-restart confirmation reuse and material-change invalidation remain later implementation and qualification work.

### Focused verification and disposition for this continuation

Java 27 focused commands:

1. `mvn -o -B -q -pl libraries/karabakom-integration -am test '-Dtest=EnterpriseVocabularyFeasibilityTest' '-Dsurefire.failIfNoSpecifiedTests=false'` — **PASS**, 2 tests, 0 failures/errors/skips, final run after the actual matcher assertion.
2. `mvn -o -B -q -pl libraries/karabakom-integration,libraries/karabakom-registry -am test '-Dtest=EnterpriseVocabularyFeasibilityTest,RegistryTest#independentHumanApprovalCanPrecedeApplicationPublication' '-Dsurefire.failIfNoSpecifiedTests=false'` — **PASS**, 3 tests, 0 failures/errors/skips. The two Enterprise Vocabulary identities duplicate command 1 and count only once.
3. `mvn -o -B -q -pl libraries/karabakom-integration -am test '-Dtest=ImportPublicationTest#acquiredMcpToolUsesGovernedPublication' '-Dsurefire.failIfNoSpecifiedTests=false'` — **PASS**, 3 parameterized sector cases, 0 failures/errors/skips.

Exact distinct passing test count for this continuation: **6**: `EnterpriseVocabularyFeasibilityTest#activePacketPersistsButExistingOntologyIndexExcludesIt`, `#pinnedActivePacketProjectsIntoMatcherAndExistingSemanticServices`; `RegistryTest#independentHumanApprovalCanPrecedeApplicationPublication`; and `ImportPublicationTest#acquiredMcpToolUsesGovernedPublication(String)[1]`, `[2]`, `[3]`. Surefire XML is under the integration and registry modules' `target/surefire-reports`. No failing or skipped tests in the final runs. Prior Proof B fixture failures remain documented above. This is focused feasibility evidence, not Standard or Full Qualification; no independent reviewer or production catalog qualification was run.

**Revised feasibility disposition: NOT PASS / BLOCKED for Step 24.14.1 production start.** Option A has a positive executable path for active OWL-class projection, but the authorization, complete graph-role and edition-consistency claims remain unproved. Existing review and publisher services have a viable separation boundary, but authenticated human identity and automatic association handoff remain unproved. These are implementation and evidence gaps, not a demonstrated architectural impossibility. No Step 24.14 production increment was started.

For this continuation, entry and exit HEAD are `3af555a33e23f9cfdb5f61a4883bdc865cc3de86`. The SHA-256 of the **raw `.git/index` bytes** at entry and exit is `B890953D542AA290EFFA3E3D7EE743C808374131412E20FD7FC5439D051D0BAE`; logical staged inventory remained empty. The entry working tree already held the earlier ADR 0031, proposal, roadmap/governance edits, feasibility report and two experimental tests. This continuation changed ADR 0031, the proposal's subsequent-decision notice, ROADMAP.md, two current governance guides, this report and `EnterpriseVocabularyFeasibilityTest`; it added test-only `FeasibilityOntologyView` and the focused `RegistryTest` method. Existing historical ADRs and qualification records were not edited. Temporary stores were JUnit `@TempDir` directories; no experimental store was retained. `git diff --check` passed.
