# Step 24.6 governed import publication acceptance

**BLOCKED, 2026-12-04.** The private owner-confirmation and exact-selection calls are implemented. The end-to-end governed publication workflow is incomplete. No imported binding has qualified for publication or withdrawal.

## Delivered behavior

An authenticated owner can call `SemanticMappingService.confirmSuggestion` with the source, manifest UUID and revision, selected entry UUID, expected manifest fingerprint and a fresh assertion UUID. The service reads the immutable candidate, revalidates the chosen entry against the normalized draft and installed edition, and persists a private manual assertion with the confirming actor. The original suggestion remains available. A separately submitted selection identifies each chosen entry by its full citation and fingerprint.

`resolveSelection` requires source read/write and concept read. It checks the source head and configuration, draft content, composition, selector, meaning category and installed edition. It returns the original citation alongside each validated entry. Duplicate citations, two primary meanings for the same selector, generated candidates and answer-derived candidates fail. The result is a detached input for conversion. It grants no registration or review authority. [Application code](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/SemanticMappingService.java) · [Authenticated integration test](../../libraries/karabakom-integration/src/test/java/org/karabakom/integration/ClarificationServiceTest.java)

## GP13 integrity conflict

The registry defines each submitted subject in a separate immutable graph. A binding revision owns its correspondence through an outgoing `hasCorrespondence` triple. In the proposed successor snapshot, removing the binding graph removes that triple. The correspondence graph still contains its `ParameterCorrespondence` type and `contractSlot`. These target it for Interface validation, which requires exactly one incoming owner relation. Containers have the equivalent ownership requirement. Checking all surviving references to the two removal IRIs cannot detect this outgoing-ownership violation. The existing writer validates the complete successor before advancing the head. [Registry graph construction](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) · [Interface constraints](../../ontology/karabakom-ontology/src/main/resources/shapes/karabakom-interface-shapes.ttl) · [Writer](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java)

The regression uses the factory fixture's `backupBinding1`, `backupOffer1` and `backupKeyField`. The initial Interface composition conforms, and exactly one binding exposes the offering. Removing the two subjects' statements leaves no incoming reference to either revision. SHACL then reports the surviving field as a focus node. Independent static review confirmed the ownership conflict. This test reproduces the semantic blocker. It supplies no evidence of a successful withdrawal, imported or otherwise. Authorizing an explicit, individually checked removal set that also includes the binding's owned member subjects requires a maintainer decision. [Regression](../../libraries/karabakom-engine/src/test/java/org/karabakom/engine/ontology/ValidationCompositionIntegrationTest.java)

## Acceptance matrix

| Area | Evidence state | Observation |
| --- | --- | --- |
| Owner confirmation and private entry selection | PASS | Signed caller confirmed one exact suggestion. Read-only confirmation and selection, wrong fingerprint, generated and clarified authority, duplicate choice and stale draft were rejected. The semantic head stayed unchanged. |
| Reactor regression | PASS | Final offline verify ran 856 tests, zero failures, errors or skips. Maven reported BUILD SUCCESS in 5 minutes 20 seconds. |
| Native Provider SDK compatibility | PASS | `python tests/packaging/verify.py --sdk-native-only` exited 0 against the final packaged JARs. The standalone client exercised native admission, automatic application approval, publication, status, runtime checks, rejection and disabled-provider replay. |
| GP13 two-revision successor | PASS for negative control | The focused Interface validation test reproduced the orphan under the pinned shapes. |
| Three sector positives and exact packet/member correspondence | NOT_RUN | Converter, packet oracle and private publication intent are outstanding. |
| Admission, review and authorization | NOT_RUN | Pending intent link, import identity reservation, reviewed plan and commit-time checks are outstanding. |
| Contention, interruption, replay and cold restore | NOT_RUN | No imported receipt or publication exists to replay or restore. |
| GP13 transactional withdrawal | NOT_RUN | Sole-binding success, offering-only rejection on an import, independent resource grants, external dependencies, stale head, rollback, historical receipt recovery and publication replay require an actual imported publication. |
| Visibility, REST/MCP parity, runtime selection and latency | NOT_RUN | No imported publication or withdrawn pair can exercise these boundaries. The 2,000 ms total deadline still applies. |

Final regression used `mvn -o -B verify` on the existing reactor. The focused cases were also present in the final Surefire suites for the engine and integration modules. Independent review checked the source configuration, immutable content, exact target resolution, duplicate selections and authorization tests after corrections. The outstanding security and persistent-format changes require Full Qualification, including affected packaged clients, historical compatibility, restart and cold restore, before Step 24.6 can pass.

## Verification inputs

The local default JDK 21 failed compilation at the declared Java 27 release before executing any tests. Verification used the installed Temurin 27.0.1.0.2 and Maven 3.9.11 on Windows. The focused command was `mvn -o -B -pl libraries/karabakom-engine -am -Dtest=ValidationCompositionIntegrationTest#removingOnlyBindingAndOfferingLeavesAnInvalidActiveCorrespondence -Dsurefire.failIfNoSpecifiedTests=false test`. It ran one test with zero failures, errors or skips. The first complete `mvn -o -B verify` succeeded in 5 minutes 44 seconds during development. Subsequent owner-selection changes required a fresh regression.

| Input | SHA-256 for the checked-out bytes |
| --- | --- |
| SemanticMappingService.java | `5eeb03af57033cb7ceb70541962219a0e26bd0548ce82a52f6e9e91c84419e20` |
| ClarificationServiceTest.java | `92c2a1c480b62f2289064f9a20001199d508688ca614d153619e0aa63a378088` |
| ValidationCompositionIntegrationTest.java | `6ee53142c9e3b351b328daf7bb51bca9e033ef1d0c6e892c3345fd5f69d62bad` |

The Step 24.5.3 result remains **FAIL** with six of nine grounded. Its R1–R4 evidence is historical and supplies no publication authority. GP01 through GP12 have maintainer approval. Their numbered text was unavailable in the checkout, so individual numbers have not been attributed to reconstructed decisions. GP13 is recorded in [ADR 0028](../adr/0028-first-release-scope.md). [Accepted design and qualification matrix](../design/governed-import-publication.md) · [Historical qualification](ambiguity-resolution-reuse-acceptance.md)
