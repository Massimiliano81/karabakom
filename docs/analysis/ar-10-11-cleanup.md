# AR.10.11 — Registry cleanup

24 December 2026 · [Roadmap](../../ROADMAP.md) · [Inventory](ar-10-2-inventory.md) · [Lifecycle](../adr/0037-offering-qualification-lifecycle.md)

Baseline [b2026d0](https://github.com/Massimiliano81/karabakom/commit/b2026d0bb6ecd7e85be8020e04476d3abc153aee). The [implementation](https://github.com/Massimiliano81/karabakom/commit/525851d75325e941a08a54bfb3f5af79266d2cfb) leaves runtime authorization, semantic decisions, persistence and HTTP payloads unchanged.

## Decisions against the inventory

| Area | Decision and evidence |
| --- | --- |
| Whole-registration confirmation | Retire the constant true in the [Registry schema](../registry-v1.yaml) and the corresponding Studio claim. ProviderRegistry tracks the source per target and the decision per confirmation. Automatic matching can lead to human or automatic approval. Missing proof gives no human badge. Keep the existing positive widget assertion and add negative model coverage. |
| Review requests | Document the existing MANUAL list filter, per-mapping origin and optional inspection UUID in pending and confirmation. MIXED belongs only to the list filter. Preserve revision, digest, predecessor pair and [independent review](../registration-api.md). |
| History | Remove the private ProviderHttp.HistoryIdentity record. A whole-tree identifier search found only its declaration. ProviderRegistry.LightHistoryIdentity supplies live history pages. Preserve the history and withdrawal assertions. |
| Studio and Manufacturing | Retire unused JWKS path and manual edition prompts. Keep current filename validation and the edition pinned by concept search. Remove parsing and reporting of a discarded offline reviewer's resource list. Verify its identity and section before stripping the fixture block. The [live assignment](../../tests/studio_demo/README.md) uses Registry Operator. Keep the offline reviewer for qualification, exact Discovery readback and administrator-only previews. |
| Compatibility | Keep the historical global digest comparison until supported writers and cold restores prove retirement safe. Preserve missing-selector refusal and repair, imported withdrawal, Java OpenAPI facade, bootstrap and human grant migration. No migration or reset. |
| Earlier replacements | Keep the [local revision](ar-10-4-offering-reuse.md), [mixed receipt](ar-10-5-offering-qualification.md), [publication](ar-10-6-offering-publication.md) and policy tests. They cover different failure boundaries. No evidence supports dropping a complete suite, origin fixture or dependency. |

## Targeted verification

Level 2. Fresh checks on the cleanup code. The earlier inventory and qualification records explain why paths were kept. They are not counted as new executions.

- PASS — Flutter 3.44.8 on Linux, locked dependencies. The registry models, registry screen, resource assignment, offering workflow and identity provider suites passed 73 tests. Regenerated English and Italian outputs matched the committed files. Dart analysis of localization and both edited tests reported no issues.
- PASS — 23 JSON Schema examples against the OpenAPI 3.1 document using Draft 2020-12 and format checking. Covered absent and null evidence, false and true decisions, manual and mixed origins, receipt UUIDs, digest requirements and predecessor pairs. Compared the generated demo policy byte for byte with the baseline for one and 66 resources. Rejected five malformed inputs covering issuer, reviewer and policy layout.
- PASS — Independent static review identified the missing pending response receipt. Added the field and checked valid, absent and malformed receipt cases in the count above.
- PASS — [Isolated CI](https://github.com/Massimiliano81/karabakom/actions/runs/51584214524) added only the disposable workflow to the implementation. Windows PowerShell checks, Web release build and four AiProvidersTest cases passed. The Docker Manufacturing run returned all four providers with a role alone, one approval and one triage row before and after restart, successful concept lookup and rollback. Ordinary users could not request privileged previews.
- PASS — Temurin 27, Maven 3.9.11, ordinary RegistryTest suite. All 45 cases passed without skips, including the four focused checks for mixed qualification, independent publication, automatic approval and withdrawal history. Run `mvn -B -ntp -pl libraries/karabakom-server -am test -Dtest=RegistryTest -Dsurefire.failIfNoSpecifiedTests=false`.
- PASS — Changed links, removed symbol references, generated files and whitespace checked.

The production AI lock remains in force. No live workstation, real Keycloak, extended timeout, D46 scale campaign or release qualification was run for this targeted cleanup. Integrated qualification remains a separate AR.10.12 decision. UX-15 and UX-16 stay at the end of the roadmap.
