# D47 Studio implementation qualification

**Status: D47 PASS; D47.A–F formally accepted by the maintainer on 18 December 2026.**
Baseline: accepted D46 commit `6930e2d33a6ecb79b1f91812f331de7da6adfc60` on `main`. D47.A and the [approved prototype](d47-studio-prototype.html) are the functional and visual reference. The maintainer authorized D47.B–F and the permission-checked lightweight projection. This record covers the D47 implementation and qualification before its closure commit. No subsequent roadmap implementation or public release is authorized.

## Production outcome

Registry now uses the approved wide four-column collection and narrow cards, search and filters, publication and lease distinctions, and an English header control. Selected Provider Details use five independent tabs: Capabilities, Contracts, Semantic Mapping, Runtime Instances and Publication History. Collection rows expose business meaning where authorized; selecting a row reveals its business details, and exact identifiers, protocol data and provenance remain in expandable technical disclosures. Runtime lease wording does not assert endpoint health. Mapping category and direction wording does not infer a rationale, whole-capability completeness or human action.

The Registry and REST light routes now project authorized provider, capability, contract, instance and history facts through existing bounded reads. Provider display text follows the approved hierarchy: explicit published provider-level text, then an exact single asset annotation only where it unambiguously represents the provider, then a clearly labeled authorized provider identifier. Absent descriptions are omitted. Capability, offering and contract text never supplies a provider name or description. The exact technical identifiers remain available on demand. Imported contract version is omitted where the source only has an API or agent version; it is not misrepresented as a contract version.

The projection uses exact published graph, revision, owner and current authorization evidence, retains the final head/grant checks, and propagates the read-limit exception. There is no new service, persistence mechanism or dependency. The existing 16-row light page, 10,000 work-unit and 256 KiB response limits remain.

## Visual reference and golden diagnosis

The original Registry golden difference was the approved English language control in the shared authenticated header, followed by the approved D47 Registry subtitle and four-column layout. The prior D32 references were retained. Separate D47 wide and narrow Registry references and the affected shared-header references in [evidence/d47](evidence/d47/) were visually compared with the approved prototype and the previous images before updating. A later 280-pixel isolated difference was only the clipped Visibility option tail; its concise “Current”/“Withdrawn” labels were inspected before updating the D47 references. Widget golden assertions remain enabled. Final authenticated packaged-Web screenshots are listed below.

## Runtime Instances blocker and correction

An authenticated Playwright replay against the first final package reproduced a populated Instances rendering failure. A signed runtime registration returned HTTP 200; `instances-light/search` returned HTTP 200 with one `ACTIVE` row and heartbeat/expiry timestamps, but Flutter painted a solid gray error area. The browser console reported `Invalid argument (name): No enum value with that name: "ACTIVE"`. The lightweight row decoder retained the REST uppercase lease value while `_cellValue` used case-sensitive `LeaseStatus.values.byName`. Empty results had concealed this defect. The legacy decoder and provider summary already normalized REST lease values.

The correction normalizes the light row's lease value to the enum name during decoding. No REST route, authorization rule, revision check, runtime eligibility rule, backend read or visual design changed. A rebuilt authenticated package now renders the active row and selected detail with heartbeat and expiry; the console shows no Flutter exception after sign-in. A separate empty-state capture was repeated after restarting the disposable fixture. `%TEMP%/d47-runtime-repro-console.log` preserves the failing response and exception; `%TEMP%/d47-runtime-corrected-flow.log` preserves the successful response and describe call. The pre-login 401 in the console is the expected unauthenticated status probe, not the rendering failure.

## Verification

| Check | State | Evidence and scope |
| --- | --- | --- |
| Full Java reactor | PASS, before final focused backend correction | `mvn -B test` passed all 23 modules on D47 source; `%TEMP%/d47-final-reactor.log`. The later provider DESCRIPTION/COMMENT selector correction is covered by the focused suite below and final package compile. |
| Focused Registry and HTTP | PASS | `RegistryTest` and `ProviderHttpTest`: 23 tests, zero failures; `%TEMP%/d47-final-backend-focused.log`. Covers the Native source fixture, provider fallback/provenance, contract fields, instance times, withdrawn update, history affected reference and transport. |
| Flutter analysis and widgets | PASS | Final `flutter analyze` found no issues; final `flutter test` passed 50 tests with two existing skips, including D47 goldens. Focused light Instances widget tests cover empty, two active rows, expiring and expired leases, cursor pagination, Refresh and section navigation; `%TEMP%/d47-runtime-analyze.log`, `%TEMP%/d47-runtime-flutter-test.log`, `%TEMP%/d47-runtime-focused-test.log`. |
| 832-capability bounded traversal | PASS | Disposable governed clone; 52 pages, 832 exact rows, maximum 3,795 work units and 102 ms observed for a page; `%TEMP%/d47-832-read-probe.log`. This is a measurement, not a latency service-level guarantee. |
| Sparse selective authorization | PASS | Full and limited reviewers each received the 17 authorized mapping rows from 18 physical candidates over nine pages, with refill and cold backfill; `%TEMP%/d47-sparse-auth-oracle.log`. |
| Large Native sections | PASS | Newly published governed disposable fixture; 17 contracts and 51 mappings traverse exactly at sizes 8 and 16, with matching selected tail detail and snapshot, stale-head rejection and size-limit enforcement. Maximum measured work was 8,673 units; `%TEMP%/d47-large-section-oracle.log`. |
| D46 resource and authorization guarantees after runtime fix | REUSED | The corrective diff changes only the Flutter lightweight instance decoder and widget tests. The backend projection, permission check, runtime eligibility, ETag/head guard and bounded traversal inputs are unchanged from the PASS runs immediately above. The widget regression asserts the selected offering revision and `If-Match` header on populated instance search. |
| Official Studio package | PASS | `infrastructure/docker/build.ps1 -WithStudio` compiled Java 27, Flutter Web release and `karabakom:local` after the runtime decoder correction; image manifest `sha256:492871918b1a540a65549dc735327a4524047685fc01d4df162afabc04766e34`; `%TEMP%/d47-runtime-package.log`. The first attempt used Java 21 and failed before Flutter compilation; the rerun set the installed Java 27 JDK and passed. |
| Authenticated packaged Web | PASS | Disposable D46 832 installation clone and protected local-administrator credential at `https://localhost:8443/studio/`. Playwright observed HTTP 204 login, 200 Registry summary, populated capability, contract, mapping and history collections, 200 instance search/describe, a rendered active lease row, and a fresh empty state after restart; `%TEMP%/d47-runtime-corrected-flow.log`, `%TEMP%/d47-runtime-other-sections.log`, `%TEMP%/d47-runtime-final-flow.log`, `%TEMP%/d47-runtime-tall-narrow.log`. The separate canonical demo credential is not this fixture credential. |
| Independent production review | PASS | The original independent D47 review and a second independent read-only review of the runtime correction found no remaining concrete code defect. The second reviewer required a two-active-row regression; it was added, rerun and reviewed PASS. The packaged authenticated replay completed the remaining review gate. |
| Git integrity | PASS | `GIT_OPTIONAL_LOCKS=0` read-only inspection: HEAD remains `6930e2d33a6ecb79b1f91812f331de7da6adfc60` on `main`; 1,598 logical index entries and flag records were inspected, and `git diff --cached --quiet` and `git diff --check` return zero. The D47 report and evidence remain untracked and unstaged; no commit or push occurred. |

## Representative packaged-Web screenshots

All captures below came from the final image manifest above in an authenticated Playwright session against the disposable governed installation. The screenshot fixture uses source text available to that reviewer; it does not substitute illustrative prototype labels for unavailable provider facts.

| Screen | Evidence |
| --- | --- |
| Registry wide and narrow | [Wide](evidence/d47/studio-registry-wide.png), [narrow](evidence/d47/studio-registry-narrow.png) |
| Selected provider and capability | [Capability and side pane](evidence/d47/studio-capability-selected.png) |
| Contracts and declared exchange | [Selected contract, full height](evidence/d47/studio-contract-selected.png) |
| Semantic Mapping | [Selected association](evidence/d47/studio-mapping-selected.png) |
| Runtime Instances | [Authorized empty state](evidence/d47/studio-instances-empty.png), [selected active lease](evidence/d47/studio-instances-active.png) |
| Publication History | [Selected event](evidence/d47/studio-history-selected.png) |
| Technical disclosure | [Exact provider identifier](evidence/d47/studio-provider-technical.png) |

## Bounded data and visual coverage limits

The 832-capability MCP provider has more than four physical effects. Its collection row uses the distinguishable authorized ID fallback, and the optional provider origin/update projection is deliberately omitted on that large row to preserve the D46 bound. A withdrawn row also uses the ID fallback; the current light route does not claim that a historical asset label is its present provider identity. It retains its authorized withdrawal/supersession update and exact history references. These limits prevent a misleading inferred name; they are visible limitations for maintainer visual acceptance.

The governed screenshot fixture has no active runtime lease by default, so its ordinary Runtime Instances capture demonstrates the authorized empty state. The supplemental active screenshot uses a signed transient lease on the same disposable installation; the focused backend test covers populated heartbeat and expiry fields. A2A publication events with multiple affected revisions leave the compact affected-resource cell empty; the exact historical detail remains accessible on selection. A single authoritative affected revision is covered by the focused backend test. The prototype's record names, totals and explanatory sample content are illustrative; production never fabricates them or performs an unbounded total count.

Semantic validation found no ontology, SHACL, mapping rule or graph-boundary change. The new presentation only exposes source text and associations already admitted by the selected revision. The sparse authorization and large Native section oracles verify the governed mapping identities, while the UI explicitly preserves unknown direction, rationale and completeness instead of deriving them.

## Final maintainer visual and functional acceptance

The maintainer reviewed all nine authenticated production screenshots above, the approved HTML prototype, this qualification report and the documented deviations. D47.A through D47.F are formally accepted. The corrected Runtime Instances rendering is accepted. The current visual design, navigation, layout, Capabilities, Contracts, Semantic Mapping, Instances, History, technical disclosures and internationalization are approved. The documented identifier fallback for providers, unavailable authoritative descriptions and versions, and bounded-read presentation constraints are accepted for D47. This is the final visual and functional acceptance and D47 PASS; it does not authorize further UI redesign.

Three non-blocking future improvements are recorded in [the roadmap](../../ROADMAP.md): explicit authoritative provider `displayName` and description metadata during automatic registration; investigation of “Unnamed resource” business labels to distinguish missing source data from projection limitations; and minor responsive Runtime Instances table column sizing. They do not reopen D47 or authorize immediate implementation.

## Review resolution and acceptance boundary

Independent findings about ambiguous provider text, provenance, scope of imported contract metadata, stale grants and head consistency, mobile selected detail, mapping wording, runtime and history fields, opaque default identifiers, the desktop selected-pane breakpoint, compact Contract fields, and narrow filter text were corrected in source or retained as explicit bounded limits above. The later populated Instances rendering blocker was reproduced, corrected and independently reviewed PASS. The final package and authenticated active/empty captures pass. Maintainer visual acceptance is recorded above. ADR 0033 and D46 limits and guarantees remain in force.
