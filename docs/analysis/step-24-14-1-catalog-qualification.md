# Step 24.14.1 — Unified Enterprise Semantic Catalog qualification

## Scope and decision

The maintainer accepted the early feasibility evidence for implementation, without converting historical NOT PASS findings into qualification. This record covers only the catalog foundation. Semantic equivalence and complete uniqueness are Step 24.14.2; complete English-3 catalog matching is Step 24.14.3; provider startup is Step 24.14.4; confirmation and publication are Step 24.14.5. Physical storage failure and supported recovery qualification remain Step 27.

The foundation uses one existing TDB2 store, immutable enterprise RDF packets, snapshot membership and the installed ontology composition. An enterprise vocabulary packet has an explicit `VOCABULARY` graph role. Active packet membership is the edition-pinned projection; historical references and private import workspace records are excluded. This is the preferred packet projection from the feasibility assessment; a second catalog or explicit second repository was unnecessary. The namespace grant is an administrator-controlled, deterministic resource key. A governed commit repeats the grant decision inside the existing writer transaction before publication of a new snapshot.

## Changed and reused components

| Component | Delta |
| --- | --- |
| `EnterpriseSemanticCatalog` | Provider-free typed authoring, active and installed lookup, namespace-grant check, immutable retirement, exact-identity and stale-head rejection. |
| `SemanticRegistry` | Exposes the catalog on the existing registry owner. |
| `EnterpriseKnowledgeStore` / TDB2 | Exposes the existing authorized-commit callback through the store interface; classifies `vocabulary:` packet graphs without changing the store format. |
| `GraphRole` / `KnowledgeGraph` | Adds a vocabulary role to semantic-union reasoning while leaving installed ontology graphs distinct. |
| Engine reasoning fixture | Pins its original graph set; iterating all enum values would have made the new vocabulary role an unintended fixture premise. |
| Existing infrastructure | Reuses Jena, installed ontology graphs, concept explorer, reasoning, SHACL/semantic reference checks, snapshots, private workspace, JWT authorization, registry publisher and discovery. No ontology or public transport contract changed. |

The `Definition` application DTO expresses OWL class, SKOS concept or provider-independent `Capability` without requiring an author to write RDF. It supports type-checked `rdfs:subClassOf` and `skos:broader`. `ConceptDescriptor` retains original RDF types and annotations, so installed OWL/RDFS terminology, SKOS terms and enterprise individuals are not retyped as each other. Standard definitions remain read-only in their original graphs. The foundation does not infer semantic equivalence from similar labels.

## Acceptance evidence

The fresh catalog regression is `RegistryTest#providerFreeCatalogAuthoringUsesNamespaceGrantAndImmutableSnapshots`. Historical feasibility tests remain separate evidence. The complete reactor also checks the unchanged registry, installation, integration and discovery behavior. Exact qualification states are finalized below.

| Criterion | Evidence and limit |
| --- | --- |
| 1. Provider-free concept authoring | A steward creates an enterprise OWL class without registration. |
| 2. Abstract capability without offerings | A `Capability` instance is committed with no `CapabilityOffering` and remains readable after restart. |
| 3. Installed standard reuse | The enterprise class specializes the actual installed native `asset/Application`; target type is checked before commit. |
| 4. Enterprise-specific meaning | A local SKOS concept and abstract capability need no standard parent. |
| 5. Stable identity | Namespace plus local name remains unchanged across snapshot and restart; packet and edition IDs are separate. |
| 6. Namespace authority | Administrator-scoped namespace grant gates authoring and reads; another authorized namespace remains isolated. |
| 7. Unauthorized rejection | Wrong namespace principal cannot author or read; a provider grant does not confer catalog rights. |
| 8. Immutable editions | Existing packet subject cannot be rewritten; a retired identity cannot be reauthored. |
| 9. Atomic membership | Author and retire use the existing compare-and-commit writer with full candidate validation. |
| 10. Private/historical isolation | A real private workspace draft remains outside active explorer scope; retired graph is absent at the new head and accessible only through a pinned earlier edition. |
| 11. Snapshot consistency | Catalog reads and reasoning use an exact pinned snapshot; old-head authoring is rejected. |
| 12. Cross-domain isolation | Two independently granted namespaces are exercised; the first steward cannot read the second steward's concept. |
| 13. Restart persistence | Reopened TDB2 retains the head, identities, graph roles and active membership. |
| 14. Qualified registry behavior | Complete reactor regression and packaged checks exercise existing registry and discovery paths without catalog publication changes. |
| 15. Standard ontology integrity | Installed concept description is identical before authoring and after retirement; the ontology composition is not modified. |
| 16. Supported profiles | Packaged installation verification exercises the existing profile set; catalog storage uses the same profile-independent store and installed composition. |

The subclass entailment regression checks that an enterprise class inheriting from installed `asset/Application` also inherits its installed `asset/SoftwareSystem` ancestor. The fresh private draft test checks both an existing workspace head and absence from the active concept explorer. Semantic reference validation for enterprise terms was exercised in the bounded feasibility test; the new graph role keeps those packets in the selected semantic scope, while full edition-bound matching and reference handling remain Step 24.14.3.

## Qualification and review

Delta-first impact: new application behavior, graph-role interpretation, TDB2 commit authorization and existing semantic-union reasoning. Because this is a milestone acceptance with persistence and security boundaries, the engineering testing strategy selects Full Qualification checks applicable to this increment. The complete reactor, focused catalog regression, private workspace/authorization negatives and packaged profile verification are the fresh checks. Existing feasibility results are REUSED only for architectural path and selected semantic claims; they are not production qualification.

The first complete reactor attempt failed two `ReasoningSessionTest` cases because the test fixture iterated all `GraphRole` values, making the newly added vocabulary role an unintended premise. After pinning the fixture's original roles, the Java 27 `mvn -o -B clean verify` reactor passed. A later focused test compile attempt failed after the private workspace assertion called methods on the `EnterpriseKnowledgeStore` interface rather than its existing `ImportStorage` interface. The test cast was corrected and the affected case rerun. These intermediate failures are retained here; neither is relabeled as PASS.

The final reactor on the delivered Java source produced 70 Surefire XML files and **974 exact distinct passing test identities**, with 0 failures, 0 errors and 0 skips. The focused regression has the same identity and therefore does not increase the distinct count. An earlier intermediate XML count of 960 was taken while a focused run was replacing the registry suite XML; it is not the final reactor count and is not acceptance evidence.

Independent review was not available in this session. The author reviewed the complete diff, new source file, authorization and transaction boundaries, graph-role consumers, historical visibility and the acceptance matrix. This is self-review and leaves independent assessment as a residual limitation. No physical failure injection, supported recovery or production remote-behavior claim is made.

## Remaining boundaries

The exact-IRI guard prevents identity reuse but does not prove cross-origin semantic uniqueness. No automatic concept equivalence, service-origin activation, complete English-3 integration, provider onboarding, human confirmation, publication automation, Triage or Quality service is included here. Installed standard graph definitions retain their original identities. Authorized snapshot readers can intentionally inspect older editions; normal current catalog lookup uses the selected active membership. Complete semantic reference edition binding and independent matching benchmarks belong to Step 24.14.3. The application service has no unauthenticated transport; Studio authoring remains Step 26.

## Completion addendum

`mvn -o -B clean verify` on Java 27: **PASS**, 974 distinct passing Surefire identities, 0 failed, 0 errors, 0 skipped. The focused `RegistryTest#providerFreeCatalogAuthoringUsesNamespaceGrantAndImmutableSnapshots` final run: **PASS**, 1/1, 0 failed or skipped; it is included in the 974. `python tests/packaging/verify.py`: **PASS**, exit 0, including native, banking, insurance, manufacturing and cross-domain installation, registry, restart and discovery scenarios. This existing packaging campaign is a regression check; it does not by itself establish the new catalog semantics. Logs are retained under `target/step-24-14-1/` (`final-reactor.log`, `final-focused.log`, `packaging.log` and the earlier corrective runs).

Evidence SHA-256: `final-reactor.log` `681A5F19575370CF119C6320924C25E5F0DF96F1E3F01F3C45BEDD7E8C3461E2`; `packaging.log` `32E3C3B944B3381B51B79CF95DFD553C9B58ABD14F096D9A45922DD50D016302`; sorted `distinct-test-identities.txt` `64DAC3FEE54D9B5B587D7859DFEDD39AC69B1043DF955B5848418E92CC25E857`.

Current catalog lookup and semantic-union reasoning exclude retired packet membership. The store's commit validator also checks explicitly pinned historical references for integrity; those references are not current catalog lookup or ordinary matching targets. Full edition-bound matching remains Step 24.14.3. No new ontology file, standard definition or public transport contract was changed. No physical failure injection was performed; that remains Step 27.

The entry and exit HEAD is `3af555a33e23f9cfdb5f61a4883bdc865cc3de86`. The SHA-256 of the **raw bytes of `.git/index`** (not a Git object ID or logical tree hash) was `B890953D542AA290EFFA3E3D7EE743C808374131412E20FD7FC5439D051D0BAE` at entry and `2ACF116F55621E80B5B06DF6BAEF9892B99A1C519E4ABCE3F73583DC476E7E6A` at exit. The index file's observed UTC write time is 2026-12-07 13:04:05. The logical staged inventory was empty at both points, and `git diff --cached --name-status` showed no entries. **This raw-index fingerprint change is an unexpected Git integrity deviation. Its cause has not been verified.** It is reported independently from the passing implementation tests; no reset, repair or normalization was attempted.

No staging, commit or branch change was requested or performed. The working tree retained the four pre-existing modified files and the pre-existing untracked architecture/feasibility artifacts. Authorized deltas are the catalog source, engine/store role and authorized-commit wiring, registry regression, reasoning fixture correction, and directly affected documentation. The packaging harness changed a tracked Python bytecode file; its original entry-HEAD bytes were restored after the run. The ignored `target/step-24-14-1/` directory holds new test logs and the sorted 974-identity inventory. No unrelated working-tree change remains.

**Step 24.14.1 technical acceptance checks: PASS. Overall disposition: NOT PASS because the raw Git index fingerprint changed unexpectedly.** The index deviation requires maintainer review under the engineering integrity rule; it has not been concealed or assigned an unverified cause. No Step 24.14.2 work is authorized before explicit maintainer acceptance. This result does not qualify any later increment or production readiness.
