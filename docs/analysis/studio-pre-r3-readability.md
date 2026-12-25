# Studio review before R3

25 December 2026 · [Roadmap](../../ROADMAP.md#final-studio-readability-review-before-release) · [Studio baseline](https://github.com/Massimiliano81/karabakom/commit/05605179b97419f7129ae329ef278af18643405a)

**Review only.** No screen, decision, grant or default changes here. This
record distinguishes a proposed change from an observed result. The release
candidate remains unfrozen.

## Operator decisions

| What am I trying to do? | Keep | Proposed simplification |
| --- | --- | --- |
| Find a published service | [Registry](../../frontend/lib/app/registry_screen.dart) and [Provider detail](../../frontend/lib/app/provider_detail_screen.dart) | Keep the provider, publication and selected capability visible. Show the registration scope once. Retain the separate runtime evidence, history and technical references. |
| Understand a proposal before deciding | [Approvals](../../frontend/lib/app/approvals.dart) | Prefer the authorized operation name when present. Keep the queue position as a navigation hint. Show the exact revision and scope before confirmation. Never infer a name from a neighboring row. |
| Resolve an exception | [Triage](../../frontend/lib/app/triage.dart) and [offering actions](../../frontend/lib/app/offering_triage.dart) | Start with the problem, affected declaration and responsible party. Keep the request to the provider explicit. Preserve the separation between possible meanings, a correction and a confirmed association. |
| Understand an assessment | [Validation](../../frontend/lib/app/validation_results.dart) within each context | Keep the initial outcome separate from publication and availability. Retain all ten checks and the link back to issues or proposals. No additional menu item. |
| Look up a meaning or maintain it | [Explorer](../../frontend/lib/app/semantic_explorer.dart) and [Editor](../../frontend/lib/app/semantic_editor.dart) | Put consultation before editing. Keep separate access checks. Avoid offering a disabled editor to a user who cannot enter it. |
| Assess catalog coverage | [Semantic Quality](../../frontend/lib/app/semantic_quality.dart) | Keep quality separate from an individual registration. Distinguish no observations from a count of zero. |
| Find a capability and measure searches | [Discovery Lab](../../frontend/lib/app/discovery_lab.dart) and [Statistics](../../frontend/lib/app/search_statistics.dart) | Keep automatic choices and the seven-day in-memory history. Remove the extra Playground group when it contains only Discovery Lab. Retain distinct grants and avoid adding a query console. |
| Configure the installation | [Administration](../../frontend/lib/app/application_shell.dart) | Keep identity, roles, ontologies, AI and policies separate. Hide the inactive Audit Trail entry until it opens a working view. Preserve audit logging and current restrictions. |

## Translation inventory

The English and Italian resource files differ by 445 English message keys
with no Italian entry. These are potential fallbacks across Studio, not a
count of visible defects. All 25 English additions or edits in UX-15 and
UX-16 have Italian counterparts.

For a reproducible screen-level sample, intersect the distinct names after
`s.`, `strings.` or `l10n.` in each file with the non-metadata keys of
[English](../../frontend/lib/l10n/app_en.arb), then subtract those present
in [Italian](../../frontend/lib/l10n/app_it.arb). Shared keys can occur
in multiple files. Generated, indirect and hard-coded text need separate
inspection.

| Source under frontend/lib/app | Referenced keys | Missing in Italian |
| --- | ---: | ---: |
| studio_app.dart | 30 | 27 |
| registry_screen.dart | 45 | 16 |
| provider_detail_screen.dart | 156 | 77 |
| contract_functional_view.dart | 38 | 33 |
| identity_provider_screen.dart | 50 | 43 |
| users_roles_screen.dart | 89 | 51 |
| approvals.dart | 104 | 0 |
| triage.dart | 73 | 0 |
| validation_results.dart | 31 | 0 |

Translate interface labels and help. Preserve provider-authored descriptions,
catalog names, identifiers and technical evidence. Verify switching languages
on the selected revision without a write or loss of the current selection.

## Findings to resolve before the walkthrough

| Priority | Observed behavior | Proposed change and acceptance check |
| --- | --- | --- |
| 1. Offline Web login | FAIL. Two loads with external requests blocked showed icons and controls without labels. The built font manifest contained MaterialIcons alone. Chromium requested Roboto and fallback fonts from Google. | Package suitable fonts with their licenses. Test a clean browser with only the installation reachable. Require visible EN and IT labels, accents, symbols and zero external font requests. Do not rely on a warm cache. |
| 2. Approval queue | FAIL. Pending returned HTTP 504 once on entry in Italian and again while moving to page three in English. A manual refresh after the first timeout succeeded. The later traversal saw 16 distinct reviews over two pages. | Investigate timing on the same fixture before changing deadlines. Retest all 97 reviews across 13 pages at the existing page size of eight on a stable generation. Keep errors distinct from an empty queue. No automatic decision retry. |
| 3. Declaration name | FAIL. For Get maintenance work order, the contract showed workOrderId. Semantic View showed schema as the input next to Work order ID. [Mapping parsing](../../frontend/lib/app/provider_detail_models.dart) uses the last selector component. | Show the exact provider field when supported by the selected contract and matching selector. Otherwise show a localized fallback. Retain the full selector in details. Test an actual field named schema, duplicate names, inputs and outputs. |
| 4. Language coverage | FAIL. The [login selector](../../frontend/lib/app/studio_app.dart) offers only English. With Italian selected after sign-in, Back to Providers, Search capabilities, Semantic View, Provider lease and Page size remained in English. Identity, Users and AI had mixed-language controls. One approval read “1 automatiche”. | Offer both languages before sign-in. Prioritize login, errors, actions, singular labels and navigation. Check the same controls after switching languages and signing out. |
| 5. Access and navigation | The Local Administrator saw an empty Triage result in both languages and read-only proposals. [Exception review](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java) excludes administrators. The menu displays an inactive Audit Trail entry. Users and Identity show a long permission list. | Explain the role restriction without revealing private counts or existence. Retain the server checks. Verify actual exceptions with the authorized reviewer. Collapse detailed permissions under the role. Remove the inactive link from navigation only. |

Use a supported browser locale for reproduction. The default headless locale
`en-US@posix` also produced a blank page and a locale error. Explicit
`en-US` avoided this separate harness issue. No cause is assigned to the
timeouts or the earlier four visual comparison failures.

## Verification and limits

Level 1 documentation review with supplemental Web observations on Linux.
The current Flutter release Web build ran on a disposable HTTPS server using
the packaged Java libraries available in the workspace. The initial fixture
compile could not resolve dependencies at the paths in the old test report.
A temporary driver used the packaged server dependency directory instead.
No repository test or product files were changed for this run.

The [Manufacturing fixture](../../tests/packaging/D40IndustrialFixture.java)
verified four publication origins, 97 pending reviews and three exceptions
at positions 3, 37 and 99 before cloning. The test copied the closed store,
used the [walkthrough configuration](../../tests/studio_demo/live.py) and a
disposable Local Administrator. It did not use the operator's installation.
The browser could reach only the local server. After reproducing the login
failure, the test supplied the Flutter SDK Roboto file to the browser in
place of the remote request. **All authenticated observations below depend
on that temporary substitution.** Other external font requests stayed blocked.

- PASS in the assisted session. English sign-in and sign-out completed.
  The same read-only OpenAPI 2.2.0 proposal stayed selected when switching
  from Italian to English. Validation showed a passed qualification,
  private status and a missing schema result independently. Returning to
  the proposal did not publish it.
- PASS for the selected context. Provider detail kept the published 2.1.0
  operation selected across language change and resizing from 1440 to 960
  CSS pixels. Mapping showed the source and confirmed state. The field-name
  defect above remains open.
- Inspection only. Quality had no expected set, Discovery Lab had no
  selectable result and Statistics had no completed searches. These states
  do not test populated charts or runtime availability. The Italian editor,
  explorer and administration views were inspected without saving changes.
  The session ended and the temporary server was stopped.
- NOT_RUN. The [paired D2/G1 record](ar-10-12-g-studio.md#operator-record)
  still requires the shared G installation, authorized human sessions on
  Web and Windows in both languages, all exceptions, multi-page independent
  review, revocation, conflict, policy transition, lease loss and recovery.
  No independent review, fresh full suite, Docker qualification or R3 run.
  Keep the [previous graphical failures](ux-15-16-studio.md#verification)
  open. Resolve findings, repeat unassisted and obtain maintainer approval
  before freezing a candidate.

## Offline and approval follow-up

25 December 2026 · Implementation for review against the Studio baseline above.
Level 2 targeted verification, covering Web packaging and private queue reads.
The initial findings above describe the earlier build.

### What changed

- [Studio assets](../../frontend/pubspec.yaml) include Roboto Regular, Medium,
  Bold and their [license](../../frontend/assets/fonts/Roboto_LICENSE.txt).
  The [Web bootstrap](../../frontend/web/flutter_bootstrap.js) keeps font
  fallback on the installation origin. Web dates use a supported nonbreaking
  space before AM/PM. Native date rendering retains its original spacing.
  An arbitrary provider script outside bundled font coverage may still need
  additional glyphs. External sign-in still requires its identity provider.
- [Queue selection](../../libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java)
  orders lightweight identifiers after the cursor before expanding evidence.
  It stops after the requested number of eligible entries, including the
  caller's lookahead. A bounded window holds up to 10,000 identifiers.
  If filtering exhausts the window, the next scan resumes after its last
  identifier in the same transaction. Extra scans on very large or sparse
  queues still consume the original deadline.
- [Review](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/SemanticRegistry.java)
  retains only the last immutable OpenAPI parse within one list read.
  Reuse requires the matching source configuration, revision and verified
  document digest. Each row still checks current access, ownership,
  configuration, original bytes, binding, selector and historical evidence.
  Action checks, final grant and head checks, visibility, queue order,
  confirmation and publication rules are unchanged. No persisted cache,
  policy migration, new access or extension of the two-second budget.

### Reproduction and evidence

Use the [Manufacturing fixture](../../tests/packaging/D40IndustrialFixture.java)
with the walkthrough flag, four published origins, 97 first-review entries,
three exceptions and automatic approval off. Copy the closed store into an
isolated local installation. Use a fresh browser with the English US locale,
only the HTTPS installation reachable, and no font substitution. Inspect
login and sign in as the disposable Local Administrator. Open Approvals and
use Next page until it is disabled. Compare distinct registration IDs and
a stable head within each traversal. Repeat after switching to Italian.
Inspect the last proposal without taking a decision, then sign out.

The first ordering-only experiment still timed out on the initial read.
It also requested a local fallback for the English time separator.
The follow-up added per-read parse reuse and corrected Web spacing. A
browser automation read in one intermediate Italian traversal failed after
four pages. Waiting for request completion before collecting the response
allowed a fresh complete traversal. Counts below cover completed runs.

- PASS. Offline lockfile resolution and Web release build with Flutter
  3.44.8, Dart 3.12.2, local CanvasKit and base path `/studio/`. All three
  fonts and the license matched the SDK and the build byte for byte.
  [Login regression](../../frontend/test/login_test.dart) checks the
  manifest, assets and license. The existing CupertinoIcons warning
  remains. No CupertinoIcons are referenced directly by Studio.
- PASS. Static analysis and 71 targeted Flutter tests on the Web fix.
  An initial date adjustment also changed four Linux captures. The final
  implementation limits that substitution to Web via
  [studioTimeText](../../frontend/lib/app/studio_theme.dart).
- PASS. Direct Temurin 27 compilation against staged dependencies and
  eight JUnit checks covering persistence budgets, offering records,
  automatic approvals, quality evidence and interleaving with corrections.
  [Queue assertions](../../libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java)
  verify cursor exclusion, skipping an ineligible entry, ordered predicate
  evaluation and stopping at the first eligible item for a one-item request.
  The offline Maven attempt lacked the MCP and Jackson BOMs. No full Maven
  reactor result is claimed.
- PASS on rerun. Two additional checks, mixed offering qualification and
  independent publication, initially reported a persistence deadline and
  resource denial respectively on the ordering-only build with limited
  JVM tiering. Both passed on the final code with default tiering and two
  active processors. The runs do not isolate the cause of the earlier
  failures. No grants or time limits were relaxed.
- NOT PASS overall. The final Flutter run passed 201 tests and failed four
  visual comparisons covering Registry, Login, pending access and users.
  All 11 actual images from these failures matched the previous Linux
  captures byte for byte. Reference images remain unchanged.
- PASS locally. One automation attempt missed the language switch and
  remained in English. With more time between browser clicks, a fresh
  final Web session loaded the login text and completed all 13 pages in
  each language. Each traversal returned 97 distinct registrations with
  a stable head, HTTP 200 on every page and no further page at the end.
  The operator inspected the last validation result and signed out.
  No external requests or approval decisions occurred. Sign-out returned
  to English. This synthetic check does not establish a latency guarantee
  or replace paired human Web and Windows review.

Keep the remaining labels, Triage explanation and visual review open.
R3 and external distribution remain on hold.

## Language and declaration follow-up

25 December 2026. Findings 3 and 4 and the Triage part of finding 5 are
implemented for review. The earlier observations describe the baseline.

- The [mapping row](../../frontend/lib/app/provider_detail_models.dart)
  takes the name from the exact OpenAPI parameter path produced by the
  [contract adapter](../../libraries/karabakom-integration/src/main/java/org/karabakom/integration/MatchingSelectorAdapter.java).
  A whole request or response schema has no declared property name and
  uses the existing localized fallback. A property literally called
  `schema` keeps its name. Full selector components remain in details.
  No lookup by label, cross-contract join or change to semantic evidence.
- The [login selector](../../frontend/lib/app/studio_app.dart) offers both
  languages. English remains the initial default. Sign-out restores the
  language chosen at login. A language change inside a signed-in session
  stays scoped to that session. There is no new browser storage.
- The 445 missing Italian entries were supplied. All 1,130 English message
  keys now have Italian entries. Provider text, catalog data, IDs and
  technical values retain their original language. One automatic or
  AI-assisted association uses the singular.
- [Triage](../../frontend/lib/app/triage.dart) explains the private review
  restriction to a Local Administrator after a successful empty result.
  The text neither asserts that exceptions exist nor supplies counts.
  Other users retain the ordinary empty result. Errors and populated
  queues retain their existing handling. No permissions changed.

### Checks for these fixes

Static analysis passed. All 69 targeted Flutter tests passed across
[login](../../frontend/test/login_test.dart), [models](../../frontend/test/registry_models_test.dart)
and [Registry](../../frontend/test/registry_screen_test.dart). Cases include
two operations sharing a parameter name, input and output properties,
unnamed bodies, Italian counts, switching languages before login, a session
reset and the administrator's empty Triage.

The Web release build passed with local assets and the existing CupertinoIcons
warning. In Chromium at 1440 × 900 the built login page switched from English
to Italian with a simulated public sign-in configuration. The heading, SSO
and Local Administrator controls were readable. No external requests or
browser errors were recorded. No live sign-in was attempted in this check.

The full Flutter run remains NOT PASS. 205 tests passed and the same four
visual tests failed. All 11 actual failure images were byte-identical to
the earlier Linux captures. References were not regenerated. Resource
coverage does not prove that every translated label fits every screen.
Keep the paired authenticated Web and Windows walkthrough, a real reviewer
session and independent review open. Navigation and role layout remain
proposals pending maintainer review.
