# AR.10.5 — Deterministic offering qualification

23 December 2026. **Submitted for maintainer review.** [Roadmap](../../ROADMAP.md) · [ADR 0037](../adr/0037-offering-qualification-lifecycle.md) · [Previous evidence limit](ar-10-4-offering-reuse.md#aggregate-evidence-limit).

[Baseline 026c2eab](https://github.com/Massimiliano81/karabakom/commit/026c2eab21385cb3ac26fd4344ed231099339028) → [candidate 00b18b85](https://github.com/Massimiliano81/karabakom/commit/00b18b85b799b7fe76933a7020de43c55fa10a06). Executable tree `625eed1cf95f81d9b9a3553f3d15f51a586aea03`. The following commit contains contract documentation and this record only. Temporary verification workflows use a separate branch.

## Decision and scope

With AI disabled, a locally unresolved offering no longer prevents independent complete offerings from reaching Acceptance. The provider can read the [historical outcome and reason](../registration-api.md#offering-receipt-pages) with the existing paged, authenticated request. The public parent remains PRIVATE_QUALIFICATION. No approval or publication is issued. A mixed parent is never a receipt-level PENDING_CONFIRMATION proposal.

- [SemanticRegistry](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) retains source authorization, coverage, active canonical checks and the final authority callback. The full-scope application uniqueness assessment uses the existing English-3 matcher at the same head. Missing stewardship scope blocks readiness. Reuse counts describe the assessor pass only. The independent scope check still evaluates the relevant targets.
- [OfferingQualification](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/OfferingQualification.java) requires complete targets, one strong proposal without rejected alternatives, the same canonical concept and edition in both scopes and one consistent capability across an offering's bindings. An unresolved input or output blocks the entire offering. Only diagnostic types with explicit operation attribution are isolated at the technical boundary. These include OpenAPI UNSUPPORTED_MEMBER and MCP UNSUPPORTED_OUTPUT_SCHEMA. Ambiguous source errors and other incomplete contracts remain conservative.
- [OfferingRecords](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/OfferingRecords.java) writes the evidence in the existing private transaction. Each bounded record carries the revision, assessment, disposition and selected targets. A proof beyond 131,072 characters becomes a local EVIDENCE_LIMIT. The compact summary binds counts and the ordered proof digest to the parent qualification. Historical pages do not load proof bodies. No change to graph visibility, runtime leases, the size ceiling or storage engine.

For a deterministic multi-offering submission with at least one ready child, the private state is OFFERING_RESULTS. All-private exceptions keep EXCEPTION_TRIAGE. A single offering retains its existing compiled review path. The earlier assisted path remains in force when enabled. No automatic decision, new publication command, AI integration or Studio screen was introduced. Existing experimental receipts are not backfilled.

## Reproduction and observations

[RegistryTest.mixedOfferingQualification](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java) uses one synthetic provider and 100 OpenAPI operations sharing an enterprise capability. It closes the service between submissions, reads all pages, checks exact qualification replay, asserts a summary under 256 characters and verifies absence of both confirmation and publication decisions. The former aggregate fixture required over two million characters.

| Submission | Acceptance | Triage | Reused assessments | New publications |
| --- | ---: | ---: | ---: | ---: |
| 100 strong matches | 100 | 0 | 0 | 0 |
| Operations 3, 37 and 99 lose semantic evidence | 97 | 3 | 97 | 0 |
| An unsupported local field also affects operation 45 | 96 | 4 | 99 | 0 |

In the last row, the three unresolved assessments can be reused. The technically incomplete operation gets no assessment. The separate AR.10.4 test still covers exactly one local edit and 99 reuses.

An [isolated fourth pass](https://github.com/Massimiliano81/karabakom/actions/runs/51306978458/job/158496039836) adds an unsupported shared field at the OpenAPI root. It observed zero ready, 100 in Triage, 100 incomplete and zero reused. The [temporary harness](https://github.com/Massimiliano81/karabakom/commit/baf7304796de62ecfbb1cb46a89d469a05dc1d49) also checked the public parent status at each step and parsed the registration YAML to verify both routes, fields and page size. This harness changes tests and the API document only.

## Verification and limits

Impact-based Level 2 with fresh Java regression and packaged checks. [Windows Server 2025](https://github.com/Massimiliano81/karabakom/actions/runs/51305951805/job/158492554838) and [Ubuntu 24.04](https://github.com/Massimiliano81/karabakom/actions/runs/51306430785/job/158494160584) passed the targeted suite and `mvn -o -B -ntp clean verify` on Temurin 27. Each reported 1,119 cases across 98 Surefire classes, 1,118 passed, zero failures or errors and the external Keycloak integration skipped. XML counts matched TEST.1 plus eight additions through AR.10.5. This includes 36 RegistryTest cases, 66 StoreTest, 12 QualificationCrashTest and seven AiInterruptionTest cases. Both workflows verified the candidate tree and logical index. Windows used a temporary JVM-only hosts file as in AR.10.4.

Ubuntu also passed `python -B tests/packaging/verify.py --sdk-native-only` and `python -B tests/packaging/verify-four-origin-canonical.py`. The two jobs ran the same Java commit. The first workflow remains red due to the Linux dependency download below.

The [initial fixture compilation](https://github.com/Massimiliano81/karabakom/actions/runs/51305661615/job/158491551932) identified a leftover reference to a removed local variable. It was corrected before the candidate runs. The [first Linux attempt](https://github.com/Massimiliano81/karabakom/actions/runs/51305951805/job/158492554400) received HTTP 429 on Maven Central before project compilation. The Linux retry used Google's Maven Central mirror to prepare dependencies. No POM changed.

Self-review covered the changed Java paths, ownership, mixed-state guards, matching scope, authorization callback, atomic persistence, API schema and existing consumers. Independent review was unavailable. The 100-operation split is proven for the synthetic OpenAPI fixture. Ordinary four-origin regression does not establish equivalent bulk performance for every protocol. Production stores, external Keycloak, live inference, Studio and release qualification are outside this run.

AR.10.6 must compile and validate the graph for approved revisions, recheck current authority and dependencies, preserve valid previous publications and demonstrate deterministic discovery. The 97 ready children remain private until the corresponding review and publication path exists.
