# AR.2 Semantic Engine Decoupling qualification

## Batch E — original-baseline parity work (2026-12-09; incomplete)

Entry was the maintainer-accepted `13c4cee345163b6c983dcb734480872fb5d4ca6d` on `main`, with a clean working tree, empty staged inventory and raw index SHA-256 `4987ADB120DBC587F9BAB4083A71D8F41F49BCE96DB80628B81AC048EE8E49F8D`. No ontology path differs between the original reference and entry HEAD. `git diff` found no production Integration source difference between `e32332490c10786e3c007845960af010067aa58e` and `82d9d05835f318e86b9da11d2d12ab64515c65bc`; the latter added the initial comparative capture test. The original source was extracted with `git archive` into an isolated temporary directory, `C:\Users\fazzini\AppData\Local\Temp\karabakom-ar2-reference-8cefa94b0bef4520964bf00418fde71b\source`, without switching the maintainer checkout. Original production SHA-256 fingerprints: `DeterministicMatching.java` `8448772BC8CAFD813A1CEEAF66D51B366C892B207C93A73EE18FD95CD4655781`; `MatchingEvidence.java` `4327B61B0AE8DB2C1F890490169D8DB5E9F9B44104750B8D9D94971B21D6F17E`; `InstalledConceptIndex.java` `FE8D88C76C640C24D94D525D91C61B6D46C63CC6BE2EE18022BDDCC78A113341`; `EnglishCatalogAssessment.java` `9A0BC7852C3BA4442ECCD3692B3B364516314D08EA9EFB17B024F78C0507F513`. Retained dataset fingerprints: `development.json` `666B89D93BACA5AA9AB9BD434101234E3B234ED785ECAB46F3A13660E031E9D1`; `held-out.json` `B43C73F013D0DAF9DA7E2F01B8170BC61B9B992681916A74206F74F78B029A4B`.

**AR-F11:** The original `MatchingEvidence.Technical.field` returns empty when the raw JSON string exceeds 512 Java characters. Registry's neutral catalog input now applies that rule to descriptions before lexical normalization; it does not truncate. The 1,024-character catalog definition limit, identifier and compared-label roles, and literal catalog target path remain. The new focused regression checks 511, 512, 513 and 1,024 raw characters with `aB` repetition so accepted values expand during normalization. It checks the input observation and identity; a corresponding original-versus-final catalog *decision* capture at those boundaries has not been run. Therefore decision parity for AR-F11 is **NOT_RUN**, despite the extractor-level correction and passing focused test.

**AR-F12:** The retained standalone probe now constructs Engine's `InstalledConceptIndex` with the shared `MatchingVocabularyAccess` projection. It still measures the reachable Java instance graph through the instrumentation agent and creates separate synthetic stores. `python -B tests/semantic-matching/measure-index.py` on Java 27 **PASS**:

| Profile | Composition SHA-256 | Terms | Reachable bytes |
| --- | --- | ---: | ---: |
| Native | `5e78048bd5052a5af2f16270e2ce02baf56a3ba1ff539195c2ebdbeab403cff9` | 199 | 220184 |
| Banking | `93e18b61fe2f63b17a28fedd84f62827fe088ca9a35874a8312f1e9d0698c205` | 3838 | 3959760 |
| Insurance | `62f79bc9fa66e3feca1692e77128cb3296fd5cbb8d9f3a43407a547312332721` | 3738 | 3881952 |
| Manufacturing | `982ba37dc9e98038a4ddbaa39e448d129ab77a6d0707d7b23c39aecc3aee9396` | 941 | 1218088 |
| Combined | `c9635f5513bd9b8d5c5442e12a17ebbf4f7ab99918641579ab089fec7db6be75` | 4480 | 4846688 |

**Reference and final execution:** Both used Temurin Java 27.0.1.0.2 and the same checked-in ontology artifacts. The isolated original ran its matching profile tests. The `82d9d058` ten-decision capture test was then placed *only in the isolated reference test source*, alongside the unchanged committed expected file, and run against original `e323324` production code. Its output SHA-256 was `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`, exactly the unchanged committed and final outputs. The final Java 27 focused run of `EnglishCatalogAssessmentTest`, `ComparativeDiscriminationTest` and `MatchingProfileTest` passed (3, 10 and 17 tests respectively, zero failures). This is fresh structural parity for **one profile and ten decisions**, separate from historical accuracy evidence and the new neutral boundary test. It compares the frozen selector, outcome, reason, ordered proposals, scores, evidence fields, rejected proposals and recorded bounded trace. The capture has no independently generated enterprise snapshot to reconcile.

**Remaining Batch E qualification — NOT_RUN:** No full original-versus-final adapter yet executes the 7 development, 24 held-out, 32 comparative challenge and other retained qualification cases across all five profiles and the active enterprise vocabulary. Complete target, edition, active revision, scores, evidence location/value/contribution/family/status/origin, rejection, retrieved/evaluated, ambiguity, omission and bounded-search comparison is therefore unavailable. Exact local snapshot binding, independently generated snapshot UUID reconciliation, catalog boundary decisions, input limits accepted by the original, and the complete operational-invariant matrix have not been compared for this batch. The current benchmark and focused tests do not close these gaps. Historical matching accuracy records and implementation-freeze files remain unchanged. The author inspected the affected diff; independent review of a full parity harness is unavailable because that harness has not been completed. Batch D's 951-test reactor and packaged results retain their historical scope; they cannot be claimed fresh for the changed Registry source or benchmark. Batch F still requires fresh integrated, packaged and independent final acceptance, after Batch E parity is complete. **Overall AR.2: NOT PASS.**

The final affected Java 27 regression command selected 13 suites and passed **64 tests**, zero failures or errors. `git diff --check` found no whitespace errors. At this review point HEAD remained `13c4cee345163b6c983dcb734480872fb5d4ca6d` on `main`, the staged inventory was empty and raw index SHA-256 remained `4987ADB120DBC587F9BAB4083A71D8F41F49BCE96DB80628B81AC048EE8E49F8D`. No files were staged, committed or pushed.

## Batch D — consumer migration and transitional facade removal (2026-12-09)

Maintainer-accepted entry baseline: `431df960fc1520eb6c542b579d367847e26a974c` on `main`, clean working tree and empty staged inventory. Raw Git index SHA-256 before the first Git operation: `6E6088C9C6457010A7A8A161784364B79F566229E9EA8D60548D7C62EF5A0C25`. This section records Batch D only. The earlier batch sections and frozen implementation records remain historical evidence.

**Consumers and ownership.** Production Integration used its `DeterministicMatching` subclass only as a selector adapter; its sole other production consumer was `EnglishCatalogAssessment`. Integration matching tests used the inherited Engine result types and selector entry point. Registry's `EnterpriseSemanticCatalog` selected the Integration assessment by a hardcoded ServiceLoader provider name, and the MCP Server declared a runtime Integration dependency for that descriptor. The Registry-specific admission, uniqueness, canonical resolution and catalog tests lived in Integration. These executable consumers have migrated: Engine is the sole English-3 matcher; Integration's package-private `MatchingSelectorAdapter` retains selector resolution, unsupported-target and unsupported-structure outcomes, and neutral technical extraction; Registry owns `EnglishCatalogAssessment` and the four catalog test suites. The Engine matcher is final with a private constructor. `tests/semantic-matching/IndexFootprint.java` and older qualification prose are analysis or historical consumers; historical implementation-freeze JSON was not changed.

**Catalog input and composition.** Registry constructs the trusted `EnglishCatalogAssessment` directly through its supported two-argument catalog constructor, with a package-private injection seam for focused fail-closed verification. No external provider can select the implementation. The obsolete `META-INF/services/org.karabakom.registry.CatalogSemanticAssessment` descriptor and implementation-name filter were removed. The assessment creates a neutral `MatchingInput` for each sorted label: capability comparison uses the normalized compared label as both name and title; schema comparison uses the normalized definition local name as identifier and the normalized compared label as title. The original `catalog#/components/schemas/` target path, description, empty unsupported shape fields, source evidence locations, relationship target category checks, complete candidate trace, exact expected snapshot check, standard-read grant and per-namespace filtered grants remain. Registry still adjudicates admission and canonical identity conservatively. No cross-namespace uniqueness policy changed.

**Vocabulary and result contract.** One `MatchingVocabularyAccess` implementation moved from Integration to Persistence. It still borrows installed and active enterprise graphs through one `ImportStorage.visitMatchingVocabulary` read, sorts enterprise candidate IRIs before applying the caller's predicate, retains composition and exact snapshot identity, and returns detached Engine index values. Callers remain responsible for application grants; Persistence does not define a grant policy or a second index. The Engine `Evaluation` now carries `InstalledConceptIndex.vocabularySnapshot` directly, including an empty unmatched result. Ontology-only projections retain null. No production serializer or persisted format consumes `Evaluation`; `SemanticMappingManifest` is a separate historical representation and was left unchanged.

**Dependency delta.** Integration → Registry was removed from production and test compilation after moving the Registry suites. Persistence → Engine was added directly for `VocabularyAccess`; Registry → Engine, Persistence and Security were added directly for its actual imports. The MCP Server's obsolete runtime Integration dependency was removed. Integration → Persistence remains for technical acquisition and is an AR.3 responsibility. Registry → Registration, Registration → Persistence, and other existing dependencies remain. The reactor remains acyclic; Engine matching has no Integration, Registry, Persistence, ImportStorage, TDB2 or Gson dependency. No module or runtime infrastructure was added.

**Qualification.** Java 27 Delta-first clean focused command: `mvn -B -q -pl libraries/karabakom-integration,libraries/karabakom-registry -am '-Dtest=ComparativeDiscriminationTest,MatchingEligibilityTest,MatchingProfileTest,InstalledLexicalPolicyTest,EnglishCatalogAssessmentTest,EnterpriseMatchingIndexTest,EnterpriseVocabularyFeasibilityTest,CanonicalResolutionTest,CapabilityUniquenessTest,CatalogRegistryTest,MatchingInputTest,TechnicalMatchingInputTest,InstalledConceptIndexTest' '-Dsurefire.failIfNoSpecifiedTests=false' clean test`. The final affected suites, rerun after the focused new tests, passed **63 tests in 13 suites**, zero failures, errors or skips. This includes unchanged lexical policy, technical extraction, authorization scope, snapshot consistency, catalog admission, canonical resolution, neutral input construction, an enterprise snapshot with no candidates and reuse of the same absolute deadline across successive targets. The frozen ten-decision expected capture was not regenerated; its produced and committed files both have SHA-256 `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`. This is partial original-baseline parity, not complete AR.2 parity.

The first full Java 27 reactor run exposed the Registry test's obsolete expectation that no ServiceLoader provider meant no trusted assessment. That test now injects an unavailable assessment through the package-private seam and checks fail closed. The corrected fresh `mvn -B -q clean verify` run **PASS**: **951 Surefire tests in 70 suites**, zero failures, errors or skips. This replaces the historical 949-test reactor evidence for the changed inputs. Inspection of the fresh Integration jar found neither the inheritance facade class nor the service descriptor; the Registry jar contains `EnglishCatalogAssessment`. `tests/packaging/CatalogAdmissionCheck.java` executed from built module and native ontology jars **PASS**, including a governed admission and exact committed-snapshot read. The full `python tests/packaging/verify.py` driver **PASS** against those fresh jars, including packaged composition, startup, reopen, Registry, HTTPS and discovery scenarios. This is Batch D packaging evidence; final AR.2 integrated acceptance still requires its separately scoped baseline parity and review.

Source, POM and jar inspection found no forbidden Engine dependency or Maven cycle; the clean reactor resolution also completed. No Engine result serializer or persisted `Evaluation` shape was found. The author reviewed the complete task diff and its new files; independent critical-change review was unavailable in this execution and remains an AR.2 final qualification gap. Batch E must complete original-baseline parity and remaining consumer/contract qualification. Batch F must complete integrated, packaged and independent final acceptance as applicable. Overall AR.2 remains **NOT PASS**.

Final HEAD and branch remain `431df960fc1520eb6c542b579d367847e26a974c` and `main`. The staged inventory remains empty. Raw Git index SHA-256 after qualification is `6E6088C9C6457010A7A8A161784364B79F566229E9EA8D60548D7C62EF5A0C25`, identical to entry. The packaging driver's generated Python bytecode was restored to its entry bytes. `git diff --check` found no whitespace errors. No staging, commit, branch switch or push was performed.

## Batch C.2 targeted remediation (2026-12-09)

Maintainer review of `b79d47b70410458c50f468df515523023d36949e` accepted the English-3 extraction and requested AR-F08, AR-F09 and AR-F10 corrections. This section records the targeted correction only. Overall AR.2 remains **NOT PASS**; Batch D and later phases have not started.

**AR-F08:** Integration now creates one absolute monotonic deadline before index construction and passes it through every selector. Catalog assessment passes its existing deadline through the facade to Engine for every compared label. Engine's neutral batch and single-target entry points require the caller's absolute deadline; no entry point creates a fresh timer. Index construction checks expiry before source visitation and at completion; matching checks before each target and before returning an empty classification. Expiry and thread interruption raise `MATCH_INTERRUPTED_OR_EXPIRED`, so a partial comparison cannot qualify successfully. The facade now passes its retrieval measurement array to Engine. These cooperative checks retain the original 30-second budget without a new execution framework.

**AR-F09:** Engine batch validation keys uniqueness on category and literal path, independently of technical evidence and the scalar output flag. It rejects conflicting evidence for the same identity, retains one to six unique targets, and preserves caller order.

**AR-F10:** `TechnicalEvidence` now validates the neutral boundary. Individual normalized source fields allow the existing 512-character raw field to expand under lexical normalization (1,024 characters); combined parent description and context have corresponding 2,048 and 4,096-character ceilings. Type and format retain their 512-character source ceiling; shape path is the extractor's empty or `schema/` form. Properties retain the 32-entry extraction limit, references the eight-annotation source limit and 64-character digest length. An aggregate 524,288-character ceiling accommodates normalization expansion and repeated parent context from the normalized 131,072-character source document while bounding direct neutral callers. Original property keys may occupy the source-document budget; normalized keys may expand. The adapter's existing first-32-property and field extraction behavior is unchanged. The bounds reject oversized inputs rather than truncate them.

The new tests cover expiry before vocabulary visit, expiry after one target before the next, neutral batch and single-target expiry, duplicate identity with different evidence, preserved target order, and accepted and rejected evidence boundaries. No matcher, Maven module, ontology rule, ranking, scoring or classification was added or changed. Engine matching has no application-module or Gson dependency. The frozen ten-decision capture remains at SHA-256 `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`; expected decisions were not regenerated.

Java 27 Delta-first focused command: `mvn -B -q -pl libraries/karabakom-integration -am '-Dtest=MatchingInputTest,TechnicalMatchingInputTest,MatchingProfileTest,ComparativeDiscriminationTest,MatchingEligibilityTest,InstalledLexicalPolicyTest,EnglishCatalogAssessmentTest,EnterpriseMatchingIndexTest,CanonicalResolutionTest,CapabilityUniquenessTest,EnterpriseVocabularyFeasibilityTest,InstalledConceptIndexTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`. **PASS:** 59 Surefire tests in 12 suites, zero failures, errors or skips. This includes the ten exact frozen comparative decisions, Engine matching and vocabulary, technical extraction, focused matching and catalog admission. The complete Java 27 `mvn -B -q clean verify` reactor run **PASS**; the retained Surefire XML inventory contains 949 tests in 70 suites, zero failures, errors or skips. The focused run was repeated after the final evidence-ceiling correction and also passed 59/59. The complete reactor preceded that final ceiling correction; its remaining suites do not exercise changed inputs, while the affected focused suites were rerun. No packaged acceptance or independent remediation review was performed for this targeted batch.

**Batch D requirement:** the eventual detached evaluation contract must carry the exact `InstalledConceptIndex.vocabularySnapshot` as a result-level value even when there are no proposals. The current transitional Engine `Evaluation` lacks this field; changing downstream consumer and persisted contract shapes is reserved for Batch D. Overall AR.2 still requires the remaining consumer migration, complete parity and packaged qualification recorded below. This author inspection is a self-review; independent final review remains an AR.2 requirement.

Final targeted review found no material correction outstanding. `git diff --check` passed, Engine matching source and POM contain no Integration, Persistence, Registry or Gson dependency, and the frozen capture hash is unchanged. HEAD remains `b79d47b70410458c50f468df515523023d36949e` on `main`; the staged inventory remains empty. Raw Git index SHA-256 remained `8FA4635491934CB3BF7F54A18DD31F53D6B55FA2C17ECCB2276D990913E47A39` from preflight through final inspection. No files were staged, committed or pushed.

## Batch C.2 — English-3 algorithm relocation (2026-12-09)

Accepted entry baseline: `24ccc4053451d91bca3b195b69539d1349cbcdb4` on `main`, clean working tree and empty staged inventory. Raw Git index SHA-256 before the first Git operation was `D360E1670332E8E242BE0042F0865F76DCC8B34A1F8D56A5EE3E035F5B72FFD2`.

The authoritative `DeterministicMatching` and `MatchingEvidence` implementations moved to `org.karabakom.engine.matching`. Engine now performs retrieval, evidence evaluation, scoring, ranking and classification. Its bounded neutral entry point accepts `InstalledConceptIndex` and `MatchingInput`, and returns detached `Evaluation`, `Decision`, `Proposal` and `Evidence` values with exact edition and vocabulary snapshot. `MatchingInput` carries an Integration-supplied scalar output property flag; Integration alone interprets the `outputSchema/properties` selector path. The historical lexical normalization routine moved into `LexicalNormalization`; `TechnicalMatchingInput` calls it while retaining JSON traversal, selection, and extraction. The Integration `DeterministicMatching` class delegates to Engine for existing selector and catalog consumers. Remove this transitional facade during Batch D consumer migration. `EnglishCatalogAssessment` continues to use the facade and preserves its detailed candidate trace and catalog admission decision.

The Engine matching package now contains `DeterministicMatching`, `MatchingEvidence`, `LexicalNormalization`, `InstalledConceptIndex`, `MatchingInput`, `TechnicalEvidence`, `VocabularyAccess` and `SemanticDigest`. Index postings, digest lists and qualified suffix lists are frozen after construction; `Term` copies each nested list. Internal saturation, incomplete and suffix operations are package-private. Each enterprise graph visit must declare the same non-null snapshot, and that snapshot must match the source's final identity. Ontology-only composition retains a null snapshot. Synthetic classifier fixtures use a test-scope bridge in the Engine package, leaving production classifier internals package-private. The frozen capture adapts only the Java record spelling of a selector and compares the original selector and every decision field without regenerating expected content. The source-owned synchronous visit and TDB2 transaction handling are unchanged. Engine matching imports no Integration, Registry, Persistence, ImportStorage, TDB2 or Gson type; its POM has no direct dependency on those modules. No Maven cycle or Registry-to-Integration dependency was introduced.

### Batch C.2 focused qualification

Java 27 Delta-first command: `mvn -B -q -pl libraries/karabakom-integration -am '-Dtest=ComparativeDiscriminationTest,MatchingEligibilityTest,InstalledLexicalPolicyTest,EnglishCatalogAssessmentTest,EnterpriseMatchingIndexTest,MatchingProfileTest,CanonicalResolutionTest,CapabilityUniquenessTest,EnterpriseVocabularyFeasibilityTest,MatchingInputTest,TechnicalMatchingInputTest,InstalledConceptIndexTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`. A clean run first removed stale compiled test classes that still referenced the old Integration nested class binary name. The final focused run passed **58 Surefire tests in 12 suites**, with zero failures, errors or skips.

| Check | State | Evidence and scope |
| --- | --- | --- |
| Frozen ten-decision comparative capture | PASS | Generated `libraries/karabakom-integration/target/ar2-before-comparative-decisions.txt` matches the committed expected file field for field; SHA-256 `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`. This is partial AR.2 parity evidence. |
| Matching, lexical, technical extraction, canonical resolution, capability uniqueness and catalog admission | PASS | Twelve focused suites above; 58 tests, zero failures, errors or skips. |
| Neutral entry, immutable lookup and results, snapshot consistency, detached source scope and authorization | PASS | Engine `MatchingInputTest` and `InstalledConceptIndexTest`, plus existing Integration enterprise index and catalog suites. |
| Forbidden Engine dependencies and Maven cycle | PASS | Source import and direct POM dependency inspection, with successful affected-module reactor build. |
| Complete original-baseline parity, full reactor regression and packaged qualification | NOT_RUN | Required for overall AR.2 acceptance; outside this focused C.2 run. |
| Independent implementation review | NOT_RUN | Self-review inspected the task diff; independent review was unavailable in this execution. |

Remaining AR.2 acceptance work is full original-baseline parity, complete reactor regression, packaged qualification and independent review. AR.3–AR.7 responsibilities belong to their separately authorized phases. **Overall AR.2: NOT PASS / incomplete.**

Final HEAD and branch remain `24ccc4053451d91bca3b195b69539d1349cbcdb4` and `main`. The staged inventory remains empty. Raw Git index SHA-256 after verification is `D360E1670332E8E242BE0042F0865F76DCC8B34A1F8D56A5EE3E035F5B72FFD2`, identical to entry. `git diff --check` found no whitespace errors. No staging, commit, branch switch or push was performed.

## Batch C.1 ? vocabulary index decoupling (2026-12-09)

Accepted entry baseline: `fac76b5029fc049f8c78cdd2e263ab3710aaaaff` on `main`, clean working tree and empty staged inventory. Raw Git index SHA-256 before the first Git operation was `BAEB7C7A65CC49CEAAA15D5863CB346FD3C41E23DFB713B9E5A5A63D2BE9EB57`. No staging, commit, branch switch or push was performed.

**Implemented:** The single authoritative `InstalledConceptIndex` and its detached `Term` and `Lexeme` records moved from Integration to `org.karabakom.engine.matching`. Engine now defines `VocabularyAccess`, a synchronous visit contract yielding borrowed `OntologyGraphView` editions, the installed composition identity and active vocabulary snapshot. Its neutral `Scope` callback selects permitted concepts from detached candidate IRIs. Integration's `MatchingVocabularyAccess` bridges `ImportStorage.visitMatchingVocabulary` and applies the caller's authorization predicate to the exact sorted enterprise candidates inside the same store read transaction. Installed ontology editions bypass that scope. `DeterministicMatching`, `MatchingEvidence`, `EnglishCatalogAssessment` and the affected test consumers now use the Engine index. English-3 scoring and ranking stay in Integration for C.2.

The index retains graph-family and active revision matching, edition-specific lexical admission, IOF/OMG annotations, sorted terms and postings, saturation and incomplete markers, resource bounds, and the original deadline checks. All retained terms and lexical values are detached; no graph view or iterator is stored after `VocabularyAccess.visit` returns. The existing TDB2 implementation still visits installed ontology plus the current active enterprise packets in one read transaction and returns the exact installed composition and active snapshot identity. No TDB2 transaction code or security implementation moved into Engine. `SemanticDigest.digest` in Engine computes SHA-256 of UTF-8 bytes as lower-case hexadecimal; `SemanticMappingManifest.digest` delegates to it, preserving the original encoding and output. Lexical `phrase` normalization moved with the index and has no copied implementation.

Before: Integration index ? `ImportStorage` ? TDB2; Integration ? Engine and Registry. After: Integration ? Engine `VocabularyAccess` and `InstalledConceptIndex`, while Integration's source adapter ? `ImportStorage` ? TDB2. Engine has no direct dependency on Integration, Registry, Persistence, ImportStorage, TDB2, security classes or protocol JSON traversal. The existing Maven module graph is unchanged and remains acyclic; no Registry-to-Integration dependency was added.

### Batch C.1 verification

Java 27 Delta-first command: `mvn -B -q -pl libraries/karabakom-integration -am '-Dtest=ComparativeDiscriminationTest,MatchingEligibilityTest,InstalledLexicalPolicyTest,EnglishCatalogAssessmentTest,EnterpriseMatchingIndexTest,MatchingProfileTest,CanonicalResolutionTest,CapabilityUniquenessTest,EnterpriseVocabularyFeasibilityTest,MatchingInputTest,TechnicalMatchingInputTest,InstalledConceptIndexTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`.

| Check | State | Evidence and scope |
| --- | --- | --- |
| Frozen ten-decision comparative capture | PASS | `ComparativeDiscriminationTest` generated output and committed expected content both SHA-256 `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`; selector, ordered proposals, scores, evidence, rejected proposals and bounded trace are unchanged. |
| Focused Java 27 suites | PASS | Surefire XML: **55 tests**, zero failures, errors or skips across the twelve named suites. |
| Engine-only vocabulary fixture | PASS | `InstalledConceptIndexTest` covers detached lookup, exact edition, composition and snapshot identity, digest lookup and scoped exclusion without Persistence. |
| Enterprise snapshot, authorization and historical isolation | PASS | Existing TDB2-backed `EnterpriseMatchingIndexTest`, `EnterpriseVocabularyFeasibilityTest` and `EnglishCatalogAssessmentTest` remain in Integration and passed. |
| Resource bounds and lexical policy | PASS | `MatchingProfileTest`, `InstalledLexicalPolicyTest` and comparative saturation cases passed with the original limits and normalization. |
| Forbidden Engine imports, direct dependencies and duplicate index | PASS | Source/POM inspection found no forbidden imports or direct Engine dependencies; one production index implementation exists. |
| Complete AR.2 parity and final reactor/packaging qualification | NOT_RUN | Outside Batch C.1; the ten-decision capture is partial parity only. Full parity must use the retained original implementation baseline, not regenerated expected results. |
| Independent implementation review | NOT_RUN | Self-review inspected the task diff and graph lifetime; independent review was unavailable for this increment. |

Final HEAD and branch remain `fac76b5029fc049f8c78cdd2e263ab3710aaaaff` and `main`; the staged inventory remains empty. Raw Git index SHA-256 after verification is `BAEB7C7A65CC49CEAAA15D5863CB346FD3C41E23DFB713B9E5A5A63D2BE9EB57`, identical to entry. `git diff --check` found no whitespace errors.

At the end of C.1, remaining AR.2 work included C.2 scoring and ranking extraction, full original-baseline parity and final qualification. The common normalized technical contract, Registry consolidation, Persistence decomposition and unified provider lifecycle belong to separately authorized later phases. **Overall AR.2: NOT PASS / incomplete.**


## Batch B — neutral matching input extraction (2026-12-09)

Batch B changes production Java while keeping the authoritative English-3 scoring and ranking in Integration. Engine now owns immutable `MatchingInput` and `TechnicalEvidence` values in `org.karabakom.engine.matching`. Integration's `TechnicalMatchingInput` traverses the normalized JSON contract and constructs those values; `MappingTarget` continues to resolve and classify literal selectors. `DeterministicMatching` and `MatchingEvidence` consume detached technical evidence. The Integration POM now declares a direct Engine dependency. `SemanticMappingManifest` and its selector bounds are unchanged.

The extracted value retains the target category and literal path, name/title/summary/description roles, parent observations, shape type and format, shape-relative evidence path, insertion-ordered property names paired with original keys, annotation references and their presence flag, and unsupported-schema indication. The existing eight-tag, 32-property, 512-character field and matcher resource bounds remain in Integration. No scoring, threshold, ranking or ontology policy was changed.

Verification for this intermediate increment used the frozen ten-decision comparative capture, preserving its original assertions. Its generated output SHA-256 exactly matches the committed expected file: `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`. This compares selector, outcome, reason, ordered proposals, scores, evidence, rejected proposals and the recorded bounded trace. The first focused run passed the old suites but failed one new extraction assertion that expected an underscore instead of the existing normalizer's space; that test expectation was corrected without changing production behavior. The final Java 27 focused command was:

```powershell
mvn -B -q -pl libraries/karabakom-integration -am '-Dtest=ComparativeDiscriminationTest,MatchingEligibilityTest,InstalledLexicalPolicyTest,EnglishCatalogAssessmentTest,EnterpriseMatchingIndexTest,MatchingProfileTest,CanonicalResolutionTest,CapabilityUniquenessTest,EnterpriseVocabularyFeasibilityTest,MatchingInputTest,TechnicalMatchingInputTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

**Batch B focused qualification: PASS.** Final Surefire XML records 54 tests, zero failures, errors or skips: comparative 10, eligibility 18, matching profile 17, and nine other focused tests. The new Engine test checks immutable copies and ordering; the new Integration test checks annotation references, nested shape evidence locations, original property keys and unsupported composition. Source and POM inspection found no Engine matching import or direct dependency on Integration, Registry, Persistence, TDB2 or Gson/JSON traversal. `git diff --check` found no whitespace errors. The final raw Git index SHA-256 is `732E14C1FE24407045FA28E2138E6D52DC10E15D88B9E1DEBAF8A8E615B454C0`, identical to entry; HEAD remains `82d9d05835f318e86b9da11d2d12ab64515c65bc` on `main`, with no staged files.

Self-review found no material Batch B defect after the test correction. Independent review was unavailable for this increment. This focused Delta-first qualification cannot close the complete AR.2 parity, reactor, packaged or independent-review gates. The next batch must relocate the single English-3 algorithm and finish the neutral vocabulary and result boundary. **Overall AR.2: NOT PASS / incomplete.**


## Resumed execution on 2026-12-09

The maintainer independently reviewed commit `a4362cce01a168075a25372539e4760bf9eb3471`
and reconfirmed AR.2 implementation authorization. This checkout began clean on `main`
at that commit, with an empty staged inventory. The raw index SHA-256 before the first
Git operation was `F37E2A05B4903454B795E9C1FCF12EA6BAF193C05A26047BBE688780B90A879B`.
The same fingerprint remained after the read-only inspections. The earlier 52-test
result below remains preliminary baseline evidence for its recorded checkout; it
cannot establish exact parity for the current or a future extracted implementation.

Active authorization guidance in `AGENTS.md`, `README.md` and `ROADMAP.md` was
corrected to reflect ADR 0032, AR.0.1 completion and AR.2 authorization while
keeping Step 24 and subsequent AR phases suspended.

The first reproducible before-refactoring capture is
`libraries/karabakom-integration/src/test/resources/ar2-before-comparative-decisions.txt`
(SHA-256 `8DDC8FFE2D8B12DA9D57A882BEF45A1688F7B6754CFCE83BBB52D62CD2B6132A`).
It freezes ten exact comparative decisions from retained sentinel tests, including
selector, outcome, reason, ordered proposals, scores, evidence and rejected
proposals. Two installed-vocabulary cases also record retrieved, reviewable and
strong-eligible identities, omitted counts, additional alternatives and the
bounded-evaluation flag. Synthetic cases have no retrieval trace. The test
regenerates and compares this capture, preserving the original assertions.
With Temurin 27 selected, `mvn -B -pl libraries/karabakom-integration -am
'-Dtest=ComparativeDiscriminationTest' '-Dsurefire.failIfNoSpecifiedTests=false'
test` passed all 10 tests in the 20-project reactor after the capture assertion
was enabled. This covers only the comparative subset, not the complete exact
AR.2 baseline or post-extraction parity.

**Current disposition remains NOT PASS.** No Java production code or Maven POM has
yet changed. Engine contracts and relocation, consumer migration, full parity,
architectural dependency verification, complete reactor regression, packaged
checks and independent implementation review remain NOT_RUN. The capture above
must be extended before it can serve as the full AR.2 parity gate.

## Disposition

**NOT PASS — IMPLEMENTATION OR QUALIFICATION GAPS REMAIN.** This is an incomplete AR.2 record. English-3 remains in Integration; no structural extraction or exact before/after decision comparison has been completed. Do not treat the fresh baseline tests below as parity evidence. AR.3 and Step 24 remain unauthorized.

## Authorization and baseline

The maintainer accepted AR.1.1 at design level, AR-D01–AR-D08, the consolidated modular monolith, normalized contract completeness, substantive confirmation validity and governed uniqueness, and authorized AR.2 only. [ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md) records that decision. The historical AR.1 NOT PASS and AR.1.1 technical PASS evidence remain in the [assessment](ar-1-target-architecture-assessment.md). The independently reviewed commit and current HEAD are `e069c623527a6e2a8d16fcb1cc709eff2210e20b`; the retained implementation baseline is `e32332490c10786e3c007845960af010067aa58e`.

Entry branch: `main`. Entry working tree and staged inventory: empty. Raw index SHA-256 before Git inspection: `2480298FA9C32454121328408368C222329779C334F50E7DC41D702E4C66E430`. The Java 27 installation is `C:\Users\fazzini\.jdks\temurin-27.0.1.0.2`; Maven is 3.9.11. The unmodified shell selected Java 21, so the baseline Maven command explicitly set `JAVA_HOME` and prepended its `bin` to `PATH`.

## Before and required after architecture

Current path: `Integration/DeterministicMatching` → `Integration/InstalledConceptIndex` → `Persistence/ImportStorage.visitMatchingVocabulary`; `MatchingEvidence.Technical` and `MappingTarget` traverse Gson contract JSON. `EnglishCatalogAssessment` in Integration constructs synthetic technical JSON, calls package-private matcher methods, and implements the Registry assessment port. Registry selects this implementation by hardcoded class name through ServiceLoader. The descriptor is `libraries/karabakom-integration/src/main/resources/META-INF/services/org.karabakom.registry.CatalogSemanticAssessment`.

Required path: Integration resolves technical selectors and extracts detached evidence; Engine owns the single English-3 algorithm, neutral immutable target/evidence/decision values and a borrowed or detached vocabulary contract; Persistence supplies a consistent snapshot; Registry governs authorization, catalog admission and canonical identity. This required path is **not implemented**. No Engine matching package, neutral API, detached result, or test migration can yet be claimed.

The current Integration POM directly depends on Registry, Persistence and Security. The Engine POM contains Jena and ontology dependencies and no direct application-module dependency. The attempted standalone `dependency:tree` reported missing locally installed reactor POM metadata and therefore proves only the Integration POM's direct dependencies, not the full runtime graph. A reactor-aware dependency and packaged runtime inventory remains required. No Registry-to-Integration dependency was introduced.

## Ownership and behavior inventory

- `MappingTarget` resolves `operations`, `parameters`, `responses`, `requestBody`, `inputSchema`, `outputSchema`, `properties` and `items` paths. It remains Integration-owned. The architectural inventory was corrected; only neutral target identity/category should cross into Engine.
- `MatchingEvidence.Technical` derives name, title, description, parent context, tags, shape type/format/properties and annotation digests from JSON. It is not a neutral Engine value. Its extraction rules must remain at the Integration adapter boundary while preserving the original values and evidence locations.
- `InstalledConceptIndex` borrows `OntologyGraphView` during one `visitMatchingVocabulary` call and builds detached postings. `Tdb2KnowledgeStore.visitMatchingVocabulary` visits installed ontology and active enterprise graphs within one read transaction, returning composition and active snapshot. Engine extraction must preserve this lifetime and consistency.
- `EnglishCatalogAssessment` checks standard-read and namespace grants, verifies the expected snapshot, checks relationship target category, compares every proposed label, and retains candidate and bounded-search diagnostics. Its admission behavior must remain fail closed. Registry must continue to adjudicate equivalence and novelty.
- IOF/OMG annotation predicates and the exact reviewed IOF 202502 supply-chain edition check are in `InstalledConceptIndex`. They are qualified compatibility rules to preserve during AR.2; moving them to governed artifacts is a later bounded proposal, not an AR.2 change.

The matcher currently admits one to six unique selectors per call and uses a 30-second deadline. Index bounds include 100,000 names, 64 words per term, 128 relationship edges/properties and 128-entry postings with incomplete/saturated markers. Retrieval evaluates at most 2,048 hits, probes at most 1,024 saturated phrase combinations and compares at most 128 material rivals. Decision display retains up to five proposals and five contradictory rejections. Technical extraction reads at most 32 properties and eight tags. `SemanticMappingManifest` limits selectors to 2–24 segments and a manifest to 32 entries. These source-observed bounds were not changed.

## Fresh baseline and historical fixtures

Fresh pre-refactor command, from the reactor root with Temurin 27 selected:

```powershell
$env:JAVA_HOME='C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
mvn -B -pl libraries/karabakom-integration -am '-Dtest=EnterpriseMatchingIndexTest,ComparativeDiscriminationTest,MatchingEligibilityTest,MatchingProfileTest,EnglishCatalogAssessmentTest,CanonicalResolutionTest,CapabilityUniquenessTest,EnterpriseVocabularyFeasibilityTest,InstalledLexicalPolicyTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
```

**PASS:** 20 reactor projects built; 52 targeted tests passed, zero failures, errors or skips. This covers comparative sentinels, lexical policy, eligibility, catalog assessment and enterprise index behavior. The result is a baseline test pass, not an exact serialized decision freeze. Historical comparative fixtures and observations are present under `tests/semantic-matching/comparative/`, including Native, Banking, Insurance, Manufacturing and Combined installations. The historical seven retained comparison identities and the H22 Agreement distinction were inspected in the retained records. Historical results remain references, not current verification. A fresh exact target-level capture of candidate order, identity/revision, score, outcome/reason, evidence, contradictions, ambiguity, retrieved/evaluated sets, limitations and snapshot has **NOT_RUN**; no excluded comparison fields have yet been established.

## Qualification accounting

| Check | State | Evidence or gap |
| --- | --- | --- |
| Fresh targeted pre-refactor tests | PASS | 52/52, command above; current HEAD. |
| Engine-only matching and neutral-input tests | NOT_RUN | Engine extraction not implemented. |
| Exact English-3 baseline/final parity | NOT_RUN | No frozen fresh decision output or extracted implementation. |
| Vocabulary projection, edition and snapshot regression | NOT_RUN | Existing focused baseline tests pass, but post-extraction checks are absent. |
| Catalog admission and authorization regression | NOT_RUN | Baseline tests pass; no final implementation exists. |
| Integration technical evidence adapter regression | NOT_RUN | Adapter extraction not implemented. |
| Maven cycles and forbidden Engine dependencies | NOT_RUN | No final graph; standalone tree had reactor POM warnings. |
| Required `mvn -B clean test` reactor | NOT_RUN | No final structural change to qualify. |
| Packaged smoke, runtime dependency and catalog admission | NOT_RUN | ServiceLoader/wiring has not been migrated. |
| Independent implementation review | NOT_RUN | No implementation to review independently. |
| Documentation diff whitespace | PASS | `git diff --check` returned no findings on current edits. |

No test was moved, removed, disabled or weakened. Surefire has 52 focused executions, with zero observed failures/errors/skips; this is not a full reactor inventory. No ontology, persistence transaction, security policy, package wiring or runtime dependency was changed. The single-author inspection above is not independent review.

## Remaining work and repository integrity

The neutral Engine API, technical adapter, vocabulary access contract, algorithm relocation, catalog consumer migration, exact parity harness, test migration, dependency checks, full reactor, packaged checks and independent review remain open. The ServiceLoader descriptor and Integration-to-Registry dependency remain transitional **current implementation**, not an accepted completed AR.2 adapter. The current matcher result does retain per-target `Decision`, `Proposal`, `Evidence` and catalog comparison detail, but Engine ownership and the required cohesive detached contract are absent.

This documentation increment adds ADR 0032, corrects the AR.1 `MappingTarget` inventory and AR.1.1 clarifications, and creates this record. No Java or POM file was edited. Final HEAD and branch remain `e069c623527a6e2a8d16fcb1cc709eff2210e20b` and `main`; the staged inventory remains empty. The raw index SHA-256 after the recorded read-only inspections is `2480298FA9C32454121328408368C222329779C334F50E7DC41D702E4C66E430`. Final tree and index checks must be repeated after any later AR.2 implementation.
