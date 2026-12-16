# R1.3.C Registry and Providers Studio qualification

## Formal maintainer acceptance

**Accepted within the documented qualification scope.** The maintainer
completed visual verification and explicitly accepted the Registry and
Providers Studio interface at technical baseline
`6b4911c9abfabae7a73c5fa9893646f87be88913`. The D32 and D33 results below
remain the technical evidence for that baseline. This closure records the
maintainer's result and reuses the recorded evidence for unchanged production
code, configuration, fixtures and artifacts. No completed campaign was
repeated.

All documented qualification limitations carry forward. The packaged fixture
qualified 17 providers across 16+1 rows. Its first page used 9,515 of 10,000 work
units, leaving 485 (4.85%). Larger-inventory scalability remains **NOT_RUN**
and is a [proposed R3 activity](../../ROADMAP.md#critical-path-and-release-blockers)
subject to separate maintainer approval. The existing D33 operational limits
remain in force. The concurrent withdrawal run observed a consistent search
result followed by withdrawal. A publication change specifically between
capture and the final publication-head check remains unobserved.

## D33 continuation (2026-12-16)

The maintainer approved D33: a request-local, bounded Providers search projection that establishes exact authorized visibility, origin, domain, lease status, query match and ordering before keyset pagination, completes only selected-page summaries and pins, and revalidates grants and publication identity before response. The existing detail endpoints remain independent. No database, persistent catalog, cache, dependency or synchronization process is authorized. The 2,000 ms deadline, 10,000 work units, 16/64 page limits and 256 KiB response limit remain fixed. The targeted result below qualifies the implementation on bounded fixtures.

The current working tree retains the measured `ResourceServer.govern` one-check optimization. D33 is implemented and its governed 17-provider first and second pages now pass through the packaged HTTPS listener. The search path establishes authorized publication identity, semantic domains, origin, lease and visibility before filtering and keyset selection. It completes capability and contract pin DTOs only for selected rows and one lookahead row; mapping, history and instance detail sections remain on their dedicated endpoints. Passive lease refresh uses the same bounded projection for saved revisions. The final store transaction rechecks the publication head, runtime eligibility, contributing grants and live administrator session. Ordinary exact-resource grants retain per-resource verification.

Each successful administrator grant still emits an audit decision, now at final batch revalidation. A failed projection can emit fewer intermediate `AUTHORIZED` events; independent review found no contract requiring them for a projection that failed before release. The diagnostic work counter was confined to an isolated local classpath and is absent from production sources.

On the 17-provider fixture, packaged HTTPS returned **200 with 16 rows and a cursor**, then **200 with one remaining row and no cursor**. The union matched the expected 17 IDs in deterministic order without duplicates or omissions. A repeat first page matched; selective MCP and Withdrawn queries returned exactly MCP and the withdrawn OpenAPI identity. A literal `pagefixture14` query returned the provider ordered seventeenth in the unfiltered set, demonstrating filter placement before pagination. A 16-row lease refresh passed. Actual release Flutter Web navigated first, second, previous and second pages, then reset to page one on an MCP filter change. The Banking and Insurance fixture returned the Banking row only for `domain=BANKING`, Native origin and Unknown lease; Insurance, Unclassified, MCP and Withdrawn filters returned no row. A freshly authorized ordinary Web reader saw exactly MCP; the next Refresh after role revocation returned 403. An in-flight packaged search returned 403 with no row or cursor when Local Administrator logout completed first. A separate race returned 200 when search completed first; response ordering is decisive.

Before D33, the recorded warm failed request reached 10,000 work units with no cursor. After the final selected-page pin correction, a diagnostic-only `ProviderHttp` class recorded **9,515** units for the first 16-row request, **9,394** for page two, **9,515** for a repeated first page, **9,394** for selective MCP, **9,116** for Withdrawn and **8,382** for the 16-row lease refresh. The first request after diagnostic restart took 2,660.7 ms end to end; subsequent first, second, selective, withdrawn and refresh calls took 2,331.8, 2,416.5, 2,276.2, 2,354.0 and 2,255.2 ms. The normal packaged run recorded first, second and repeated first pages at 2,328.6, 2,258.4 and 2,252.3 ms. The 2,000 ms allowance applies inside the provider read; these HTTP times include listener and response overhead. These are individual bounded fixture observations, not production-scale estimates. The work margin is narrow and larger inventories can legitimately receive an explicit bounded failure. The original 2,000 ms deadline, 10,000-work budget, page and response limits remain unchanged.

| Request temperature | Before correction | Final D33 result |
| --- | --- | --- |
| First request after listener restart | No isolated original start measurement; the original first diagnostic call returned 503 in 4,075.5 ms after earlier listener traffic. After only the ResourceServer correction, the first diagnostic call returned 413 in 3,550.5 ms. | Diagnostic-only listener: 200, 16 rows plus cursor, 2,660.7 ms and 9,515 work. This includes JVM warm-up and is not an isolated machine-cold benchmark. |
| Subsequent warm request | Original warm 503 in 4,086.2 ms; after only the ResourceServer correction, warm 413 in 3,189.8 ms at 10,000 work. No rows or cursor. | Diagnostic-only listener: warm first page 200 in 2,331.8 ms at 9,515 work; second page 200 in 2,416.5 ms at 9,394 work. |

Focused Java 27 runs passed 40 `ResourceServerTest` cases, `ProviderHttpTest`, and 22 `RegistryTest` cases with new search assertions for Current, Withdrawn, exact anchors and pins, and exclusion of detail mapping, history and instances. Independent critical review confirmed publication-time proof equivalence, filter placement, keyset ordering and selected-page pin construction; one lookahead row still gets pin DTOs. The full reactor exposed stale `InstalledSectorsTest` expectations for single Banking and Manufacturing entry roots although their verified modular editions include imported roots. The assertion was corrected to the existing modular ontology contract; its focused rerun and the final full affected reactor passed without changing production semantics.

D32 navigation refinement is implemented in the working tree: Semantic Editor precedes Semantic Explorer, and Playground groups Discovery Lab and SPARQL Console. The Flutter suite passed 39 tests with two historical captures skipped. Prior goldens remain preserved; new `*-d32.png` captures record the changed shell. Flutter analysis passed. Both release builds passed: Web `main.dart.js` SHA-256 `5261c584821679d0344798a4982d0de9ff5306584165b5199cfaa614665759be` and Windows `data/app.so` SHA-256 `90ff2d4eafbc4ebad924f62eb804ec4641efa16c60ea791fc8533e60021654df`. The release Web build passed live 16+1 paging and filter-reset navigation. The release Windows build completed external SSO as `r13c-reader` through the local identity provider and displayed exactly the MCP row; its shell showed the D32 navigation order.

### Final D33 technical accounting

| Check | State | Evidence and limit |
| --- | --- | --- |
| Packaged 17-provider HTTPS pagination | PASS | Existing governed fixture, normal packaged Java 27 listener on port 26443: 16 rows plus cursor, then one row without cursor; exact 17 expected IDs, stable order, no repeats or omissions. Changed-criterion and changed-session cursors returned 422. |
| Filters before pagination | PASS | Selective MCP, Withdrawn OpenAPI, Banking/Insurance domain and Native/MCP origin, Unknown lease, and Current/Withdrawn visibility through packaged HTTPS. Exact ordinary authorization exposed only MCP. Empty filters returned no hidden count or continuation. |
| Passive refresh and fresh authority | PASS | Saved 16-row page refreshed with the same exact pins. Ordinary Web reader saw only MCP; role revocation made its next Refresh return 403. Local Administrator logout completed during an in-flight search; the response was 403 without rows or cursor. |
| Publication concurrency | PASS | A separate 17-provider copy received a normal withdrawal concurrent with search. Search returned its consistent prior 16-row snapshot and the withdrawal committed afterward. A second request saw the withdrawn state. The storage writer serialized these observed operations; a change specifically between capture and final publication-head check was not observed. Source and focused tests confirm the final head comparison. The unobserved interstage timing remains a limitation of this fixture, not a claim of exhaustive race coverage. |
| Affected Java tests | PASS | Focused `ResourceServerTest` (40), `ProviderHttpTest` (1), `RegistryTest` (22) and corrected `InstalledSectorsTest` (1) passed. Earlier full reactor failures were confined to outdated Banking and Manufacturing root expectations. The final Java 27 `mvn -o -B -pl libraries/karabakom-server -am test` passed after those test-only corrections; no production ontology or setup behavior changed. |
| Actual release clients | PASS | Flutter Web navigated first, second, previous and next pages, then reset on an MCP filter. Flutter Windows completed ordinary SSO and displayed exactly MCP under the D32 shell. Existing Local Administrator Windows, responsive Web/Windows, four-origin and withdrawal evidence remains valid for unchanged paths. |
| Independent critical review | PASS | Separate reviewer inspected filter and keyset placement, exact attribution, grants, revocation, session, publication proof, work accounting, performance and detail endpoint isolation. No remaining demonstrated material defect was found. |
| More than two pages | NOT_RUN | The fixture contains 17 providers and the measured first-page margin is only 485 work units. Governing another full page was not practical under the unchanged budget; this record makes no larger-inventory performance claim. |
| Maintainer visual acceptance | PASS | Maintainer confirmed completion of visual verification and accepted the Studio interface at the [technical baseline](#formal-maintainer-acceptance). The checklist below is retained as historical procedure. |

**Technical disposition:** The approved D33 and D32 implementation passes the final affected Java reactor, Flutter suite, packaged 17-provider paging, release Web pagination and ordinary Windows SSO within the recorded fixtures. See [formal maintainer acceptance](#formal-maintainer-acceptance) for closure. R1.3.D implementation is a separate increment.

The following performance diagnosis preserves the earlier failed observations; its historical NOT_RUN entries do not describe the later D33 runs above.

## R1.3.C Providers performance diagnosis (2026-12-16)

The governed 17-provider installation and its existing publications were preserved. A direct, verified HTTPS client authenticated as the Local Administrator and called `POST /api/v1/registry/providers/search` without Flutter. The original packaged artifact returned 503 `PROVIDER_READ_UNAVAILABLE`, zero rows and no cursor in 4,075.5 ms on the first diagnostic call, 4,086.2 ms on the subsequent warm call and 4,050.2 ms for an MCP filter. The provider budget expired at 2,000 ms; the longer HTTP time includes persistence cancellation and response handling. These are individual observations, not a population latency estimate. The server had already handled earlier requests, so the first call is not a JVM-cold measurement. The pre-existing JFR trace and audit log remain under `.local-demo/r1-3-c/`.

Temporary, identity-free phase counters in the budget were exercised through diagnostic Java JARs on the same HTTPS installation. The counters were removed from the production source after review; their aggregate results remain in the protected local log. A warm failed read used 6,040 work units before expiry; 117 resource authorization calls took 1,858 ms, 270 TDB fact lookups took 29 ms and D26 indexed journal inventory took 1 ms. The capture transaction took 1,990 ms. Another request recorded 131 authorization calls in 1,853 ms and 299 fact lookups in 24 ms. Existing audit event timestamps independently show 137–152 authorization events spanning about 1,970–1,990 ms per failed request, with roughly 13–16 ms between successive events. This establishes repeated authorization as the deadline driver on this fixture. It does not implicate D27 as the primary measured cost.

The Local Administrator security path called `authenticatedContext` once directly and again through both `operator` and `administratorPermission` during each `govern` decision. Each check validates the protected administrator verifier from disk. `ResourceServer.govern` now retains one live validation for each individual decision and retains the exact resource grant, audit emission and final fresh revalidation. The `ResourceServerTest` focused suite passed (38 tests). No work, deadline, page or response limit changed.

With that correction, direct HTTPS requests no longer reached the 2,000 ms deadline. They reached the existing 10,000-work bound and returned 413 `PROVIDER_READ_LIMIT`, still without rows or a cursor. The first request after diagnostic server start, subsequent warm request and selective HTTP request took 3,550.5, 3,189.8 and 3,122.1 ms respectively, including persistence cancellation. This first request includes JVM warm-up and is not an isolated cold application measurement. The warm capture failed at 1,084 ms after 10,000 units; 195 resource decisions took 923 ms, 456 TDB fact lookups took 31 ms and indexed journal inventory took 1 ms. The selective filter did not reduce capture work because filtering occurs after `ProviderRegistry.read` constructs every provider and its detail sections. The current projection also checks historical and current offering states separately. This establishes a second, independent work-budget blocker. The existing bounded failure is preserved.

The candidate at this diagnostic stage was an existing-component, request-local search projection establishing visibility, publication identity, origins, sectors and lease status before ordering and cursor selection. The maintainer subsequently approved it as D33, and the implementation and successful bounded results are recorded above. The earlier per-stage counters for D27 attribution, membership, runtime aggregation, serialization and cursor generation were not reached in a successful full request, so this historical diagnosis makes no quantitative claim for them.

| Check | State | Disposition |
| --- | --- | --- |
| Direct HTTPS first/warm failure and bounded counters | FAIL | Deadline failure reproduced before correction; work-limit failure after correction. Isolated cold application timing and median/p95 are NOT_RUN because no successful request series exists. The ignored local diagnostic script and logs retain observations without credentials. |
| Focused security regression | PASS | `mvn -o -B -pl libraries/karabakom-security -am -Dtest=ResourceServerTest -Dsurefire.failIfNoSpecifiedTests=false test`: 38 passed. |
| Focused Providers HTTP unit regression | PASS | `mvn -o -B -pl libraries/karabakom-server -am -Dtest=ProviderHttpTest -Dsurefire.failIfNoSpecifiedTests=false test`: 1 passed. This checks the existing bounded response mechanism, not the populated fixture. |
| Small fixture and 17-provider page navigation, filters, revocation and runtime qualification | NOT_RUN | The 17-provider search still cannot issue a cursor. Prior smaller-fixture evidence remains scoped to its original artifacts; it does not qualify the modified backend. |
| Independent critical review | PASS | A separate reviewer found the temporary `TreeMap` counters unsafe across the timed-out persistence worker and HTTP reporting thread: an exception could mask the original failure and skip admission release. The instrumentation was removed from production source and the original release path restored. The reviewer found the one-check `govern` change equivalent for an individual decision. The proposed projection redesign has not been reviewed or implemented. |
| Release Web pagination and maintainer visual verification | NOT_RUN | Blocked by the production work limit. Existing Web and Windows captures and installations remain preserved. |

At this diagnostic stage the milestone remained unaccepted and the security optimization alone was a partial correction. The later D33 result is recorded above. R1.3.D was not started.

Baseline: clean `main` at `facb9e68254d59b8fe78c5dfc56e7fdbd227776e`. This record concerns the working-tree implementation, not a committed release. The accepted R1.3.B backend evidence and exceptions D27–D30 remain unchanged. The independently published cross-sector successor remains deferred to R3.

## Approved scope and design

The approved mockup at `C:/Users/fazzini/Desktop/Dashboard Registry di Karabakom Studio.png` was inspected. The implementation uses the existing blue K asset, light Material 3 shell, teal accent, Registry-first sidebar and three tabs. Providers uses a wrapped filter toolbar and full-width table with lease, provider, origin, conditional domain and last-updated columns. Approvals and Triage are unavailable. The mockup's sample rows and any implied counts were not treated as data fixtures. No details, approval or triage workflow was implemented.

## Implementation

`ApplicationShell` selects Registry for authorized initialized administrators and active ordinary users with `registryRead`. The authenticated service performs only the approved Registry search and lease POST operations using its existing HTTPS client, cookie/CSRF or desktop bearer credentials, bounded response handling and session generation. Typed Dart models parse provider summaries, composition, criteria, publication visibility, lease status and passive refresh responses.

The workspace sends case-insensitive literal search to the backend after a 350 ms debounce. Origin, domain, lease and visibility changes reset pagination. Domain controls appear only when `composition.installedSectors` contains multiple sectors. Cursor pagination defaults to 16, permits 16/32/64 and retains at most 32 local anchors. A 422 cursor response reloads the same criteria from page one. The table measures parent width, retains minimum widths and scrolls horizontally when necessary. Rows use exact backend provider identity and lead to an unavailable detail state. Last updated uses the backend timestamp in the local timezone, with an unavailable marker for null.

The visible page's opaque refresh token drives a 30 second lease poll. Poll responses update statuses on the existing rows. Navigation, session loss, disposal and page replacement invalidate stale responses. 409/410, workload limit and server unavailable responses suspend passive polling. The explicit Refresh reruns search. No provider data or opaque tokens are stored persistently.

## Evidence before residual qualification

The following table preserves the original working-tree observations. The residual run below adds subsequent results and identifies which production and graphical inputs changed.

| Check | State | Evidence and limit |
| --- | --- | --- |
| Flutter analysis | PASS | `flutter analyze` reported no issues after implementation. |
| Focused model tests | PASS | `flutter test test/registry_models_test.dart`: 3 passed. |
| Registry widget test | PASS | `flutter test test/registry_screen_test.dart`: administrator default, three tabs, populated multiprotocol row, wide and narrow captures, passive lease refresh and explicit Refresh. Mocked HTTPS transport; no packaged backend. |
| Full existing Flutter suite | PASS | `flutter test`: 30 passed, 2 historical screenshot captures skipped. R1.2 shell and R1.10.A screenshot assertions predate this navigation; their accepted images remain unchanged. Current Users & Roles behavior and new R1.3.C captures passed. |
| Flutter Web release build | PASS | `flutter build web --release --base-href /studio/ --no-web-resources-cdn`; artifact `frontend/build/web/`. This was a build, not HTTPS runtime qualification. |
| Windows release build | PASS | `flutter build windows --release`; bundle `frontend/build/windows/x64/runner/Release/`. |
| Packaged Web and Windows HTTPS integration | NOT_RUN | No disposable populated qualification installation was started; existing demo and volumes were preserved. |
| Semantic backend qualification | REUSED | R1.3.B accepted projection semantics and authorization evidence; backend production code and semantic artifacts were not changed. |
| Widget visual comparison | PASS | The approved mockup was compared with [wide](evidence/r1-3-c/registry-wide.png) and [narrow](evidence/r1-3-c/registry-narrow.png) widget captures. Registry order, tabs, filter spacing, full-width table, compact badges, lease indicator and narrow scrolling match the written design. The captures use a mocked provider response, so they do not prove packaged integration. |
| Packaged application visual comparison | NOT_RUN | No running packaged Web or Windows screenshot was captured. Maintainer visual verification remains. |

## Initial independent review

An independent read-only review identified tab initialization, width accounting, narrow pagination, cursor recovery/history, search length and passive polling concerns. The diff was corrected and independently rechecked; no further material security or runtime blocker was reported. This review does not replace the missing widget and packaged qualification.

## Residual Level 3 qualification

The residual run continued at `facb9e68254d59b8fe78c5dfc56e7fdbd227776e` with the original R1.3.C working-tree changes and captures present. Studio changes were confined to the Providers workspace and its Registry requests. A newly typed search invalidates replies during debounce. Logout cancels the Registry transport and rejects results from the previous session. A same-session 403 immediately discards the protected page, the selected row and its page anchors, even when another page request is in flight. A 409 or 422 from the visible page's lease poll discards the page and requires explicit Refresh, since a conflict can reflect changed visibility or jurisdiction. Successful lease updates keep the existing row IDs and order. The unavailable details view carries the originating provider summary and cannot be opened from rows awaiting replacement. The approved layout and navigation design were preserved.

### Automated and reused evidence

| Check | State | Evidence and scope |
| --- | --- | --- |
| Focused widget regressions and full Flutter suite | PASS | `flutter test --no-pub --reporter expanded`: 39 passed and two historical capture tests skipped. Tests drive filter reset from page two, same-criteria Refresh, 350 ms search debounce, replies overtaken during debounce and during a newer search, expired cursor recovery, 409 and 422 lease handling, late poll invalidation after page replacement or navigation, same-session denial ahead of a delayed authorization recheck, logout abort, late responses across sessions, and exact withdrawn selection and return context. Widget transport responses are synthetic. |
| Flutter analysis, formatting and release builds | PASS | `flutter analyze --no-pub` reported no issues and Dart formatting passed for the residual Dart files. Release builds ran after the final production correction. Web `main.dart.js` SHA-256 `ca948d5bf7b9dcbe53ed2eceac0b314f23e91669cff764d0a87b34ce8b853689`. Windows `data/app.so` SHA-256 `3db7366066e1aaf655b95112fce53f25f86c3e868dadfd7714b369f9040e046b`. Earlier builds are historical evidence. |
| Synthetic widget captures | PASS | [Wide](evidence/r1-3-c/registry-wide-logo.png) and [narrow](evidence/r1-3-c/registry-narrow-logo.png) goldens deliberately wait for the real logo asset. The prior [wide](evidence/r1-3-c/registry-wide.png) and [narrow](evidence/r1-3-c/registry-narrow.png) evidence remains in place. The original wide comparison failed in the logo rectangle because the earlier capture had a blank logo. The replacement capture does not change the layout contract. |
| Unchanged authorization primitives, governed compilation and semantic projection | REUSED | [Accepted R1.3.B](r1-3-b-registry-providers-backend-qualification.md) at the same backend source baseline and [accepted R1.10.B](r1-10-b-3-users-roles-integrated-qualification.md) for the unchanged account and administrative-session primitives. The fresh runs below cover actual client admission and projection. No backend source, ontology editions, reasoning configuration or security primitive changed. D27–D30 retain their previous dispositions. |
| Full Maven reactor and unrelated campaigns | NOT_APPLICABLE | This continuation changed Studio code, tests and documentation. No full reactor, ontology, semantic matching or four-origin lifecycle campaign was repeated. |

The two skipped tests were already skipped in the entry working tree and remain unchanged during this continuation:

- `frontend/test/qualification/capture_shell_test.dart`, **capture R1.2 shell layouts without credentials**. The preserved five R1.2 goldens are `ordinary-expanded-widget.png`, `ordinary-collapsed-widget.png`, `ordinary-narrow-widget.png`, `ordinary-narrow-drawer-widget.png`, and `ordinary-user-menu-widget.png`. The test also asserts that Providers, Approvals and Triage are absent, which predates the approved tab layout. Active shell tests still exercise restricted bootstrap, sign-out, missing permission, narrow drawer and keyboard access. The old test and its five goldens are historical. Neither the old pixels nor every historical assertion was requalified.
- `frontend/test/qualification/capture_identity_provider_test.dart`, **capture Identity Provider workspace without credentials**. The preserved R1.10.A.3 goldens are `identity-provider-wide.png` and `identity-provider-narrow.png`. The capture includes the old surrounding shell. The active Identity Provider widget suite still exercises the workspace, conflicts, keyboard access and late response handling. The skipped captures establish no new shell or form qualification.

### Packaged HTTPS and actual clients

These runs used Java 27 and the existing packaged production `RuntimeHttp` entry point from `karabakom-server-0.1.0-SNAPSHOT.jar` with the packaged dependencies. The server JAR SHA-256 was `b1619a352fadc236a74881412181ffe261a5b79aaca2d327662d37a5b0665297`. The release clients used verified HTTPS with the existing trusted local certificate chain. Each fixture ran in a separate loopback installation under the ignored `.local-demo/r1-3-c/` directory, and ordinary Web sign-in used Keycloak 26.4.7 with an isolated qualification realm. The existing demonstration instance and its persistent volumes were preserved.

| Check | State | Evidence and scope |
| --- | --- | --- |
| Packaged six provider scenarios | PASS | Reused R1.3.B fixture code for governed provisioning through registration, qualification, independent confirmation and publication. The release backend returned separate Native, OpenAPI, MCP and A2A providers, a four-origin multiprotocol row, Current and Withdrawn inventory, the Banking attribution with and without the required catalog jurisdiction, and Active and Unknown leases. Fresh harness log hashes for four origins and withdrawal, grouped origins, and Banking are respectively `a88bde1c209a6640c06e39a57c184711ffbf1438bfbacfe94f0f7fea9c39c645`, `2a4471178ab51f56be1eaec91a6bc46b4084a3b41768c930f14131d8ac663e09`, and `0a8df97600c3c4a5e0ff973b24fb290518f35066f417dd12988250e1583932e2`. |
| Packaged cursors on the four-origin fixture | PASS | The packaged REST harness requested one row, consumed the backend-issued cursor for the next exact provider and verified rejection of a changed criterion and a cursor from another authorization scope. This is HTTP behavior independent of the UI's supported page sizes. |
| Release Studio cursor on a governed 17-provider fixture | FAIL | Fourteen Native providers were added to the three current providers on a disposable copy using normal authenticated submission, qualification, independent review and publication. All fourteen reached `PUBLISHED`. The release Web first-page request for 16 returned HTTP 503 `PROVIDER_READ_UNAVAILABLE`. Direct HTTPS confirmation also returned 503 at page sizes 1 and 16 and for a selective MCP query. A Java Flight Recorder trace recorded `PERSISTENCE_DEADLINE_OUTCOME_UNKNOWN` and the Providers deadline expiring in `Tdb2KnowledgeStore.providerSubjects` via `ProviderRegistry`. No first-page cursor was issued. The Studio could not execute its live page-two path. Neither the approved deadlines nor the work limits were changed. |
| Actual Flutter Web | PASS | The release app in Edge opened Providers first for an initialized Local Administrator and for a fresh authorized OIDC sign-in. The ordinary reader received exactly MCP under the exact fixture resource and its approved catalog grants. After a protected administrator PATCH removed the role, the next Web Refresh got 403. The app removed the rows and Registry navigation. A literal MCP search, origin filter and explicit Refresh returned the expected row and preserved the criteria. A real runtime registration moved the MCP lease to Active by passive Web polling with the same three row IDs and order. Web rendered the withdrawn OpenAPI row, preserved its ID in the unavailable details view and reapplied Withdrawn on return. Web sign-out returned 204 and removed the workspace. The automated test separately observes abort of outstanding search and lease requests at sign-out. |
| Actual Flutter Windows | PASS | The release executable signed in as initialized Local Administrator against the separate HTTPS installation and opened Registry first. The production response rendered current Native, MCP and A2A rows and their lease indicators. Switching visibility exposed the withdrawn OpenAPI row. Selecting it opened the unavailable details view for `api`, and returning retained Withdrawn. The Windows run used the release bundle with its adjacent DLLs and `data/`. |
| Responsive release graphical verification | PASS | The live Web and Windows captures show the table filling its content area at wide sizes, aligned columns, responsive filters with about 16 logical pixels of spacing, readable origin badges, and lease names alongside colored dots. Pagination remains beneath the table. Registry is the first sidebar entry and Validation and Semantic Quality are under Tools. Web horizontal input at 650 logical pixels exposed the clipped rightmost column without moving the filter or pagination controls. Web with Banking and Insurance installed showed Domain and an attributed Banking row. The no-sector fixture omitted both Domain controls. Single-sector omission is covered by the focused widget and model tests. |
| Live Web transport abort and polling stop | PASS | Chromium DevTools paused delivery of an actual 200 Providers search response to the release app. Signing out returned 204, the paused search reported `net::ERR_ABORTED`, the workspace unmounted, and no lease request followed during the next 32 seconds. Network instrumentation delayed delivery without substituting a response. |
| Ordinary Windows sign-in | NOT_RUN | The Windows client began the external OIDC redirect but completion of that client session was not observed. The complete ordinary sign-in, exact projection and revocation path passed in the Web release app. |
| Maintainer visual verification | NOT_RUN | Agent-controlled live captures and comparisons were performed. The maintainer's check is still required. |

Actual Web captures show the [current inventory and active lease](evidence/r1-3-c/live-web-current.png), [narrow table after horizontal scroll](evidence/r1-3-c/live-web-narrow-scrolled.png), [ordinary reader](evidence/r1-3-c/live-web-ordinary.png), [multiprotocol row](evidence/r1-3-c/live-web-multiprotocol.png), [Banking attribution](evidence/r1-3-c/live-web-banking.png) and [withdrawn OpenAPI row](evidence/r1-3-c/live-web-withdrawn.png). Actual Windows captures show the [current inventory](evidence/r1-3-c/live-windows-current.png), the [narrow window](evidence/r1-3-c/live-windows-narrow.png), the [withdrawn selection](evidence/r1-3-c/live-windows-withdrawn-selection.png) and the [returned Withdrawn page](evidence/r1-3-c/live-windows-withdrawn.png). The captures display only disposable fixture data.

The protected local evidence in `.local-demo/r1-3-c/` includes `paging-fixture.log` for publication, `paging-web.log` and `paging-server.log` for the failed live search, `providers-read.jfr` for the deadline, `ordinary-fresh.log` for initial authorized Web entry, and `logout-live.log` for request abort and poll cancellation. These logs and the installation data are excluded from version control.

### Generated image disposition

The output directory `frontend/test/failures/` contained no tracked paths. The original 24 files were Flutter golden failure diagnostics for synthetic Users & Roles fixtures. The residual run generated four more when the historical Registry logo differed. The exact files were the Cartesian product of these seven stems with the four suffixes `_isolatedDiff.png`, `_maskedDiff.png`, `_masterImage.png` and `_testImage.png`:

- `frontend/test/failures/local-administrator-wide`
- `frontend/test/failures/pending-detail-wide`
- `frontend/test/failures/registry-wide`
- `frontend/test/failures/role-assignment-wide`
- `frontend/test/failures/roles-medium`
- `frontend/test/failures/roles-wide`
- `frontend/test/failures/users-wide`

Inspection confirmed synthetic fixtures and no credentials. All 28 verified untracked PNGs were removed. The narrow ignore in `frontend/.gitignore` excludes only PNG outputs at this path, consistent with the separate existing qualification failure ignore.

### Access and maintainer procedure

On the qualification host, open `https://localhost:26443/studio/` for the governed 17-provider paging fixture, `https://localhost:21443/studio/` for the four-origin and withdrawn fixtures, `https://localhost:22443/studio/` for the multiprotocol row, and `https://localhost:23443/studio/` for the Banking and Insurance composition. Select **Local administrator** if the sign-in form offers SSO. Obtain the fixture's Local Administrator secret privately from its Windows-user-protected `paging-administrator.dpapi`, `four-administrator.dpapi`, `multi-administrator.dpapi` or `banking-administrator.dpapi` file under the ignored local run directory. Open `https://localhost:25443/studio/` and use **Sign in with SSO** as `r13c-reader` for the ordinary MCP-scoped view. Its protected password is `reader.dpapi` in the same directory. The isolated issuer is on `https://localhost:29443`. Use the host and current-user certificate trust already configured for the rehearsal. The 26443, 25443 and 23443 listeners currently use the isolated D33 package; existing demonstration and qualification installations remain intact.

For example, retrieve the primary fixture secret in a private, unrecorded PowerShell session under the Windows account that created the installation. Use the corresponding protected filename for another fixture or the SSO reader.

```powershell
$protected = Get-Content .local-demo/r1-3-c/four-administrator.dpapi -Raw | ConvertTo-SecureString
[System.Net.NetworkCredential]::new('', $protected).Password
```

For Windows, launch `frontend/build/windows/x64/runner/Release/karabakom_studio.exe` with the adjacent DLLs and `data/` from that bundle, enter the corresponding HTTPS origin without `/studio/`, and use the same local authentication procedure. If an isolated backend has stopped, run `python -B .local-demo/r1-3-c/start-clients.py <fixture> <port>` from the repository root, using the corresponding names `four`, `multi`, `banking` or `oidc` and ports above. The existing documentation describes the protected setup procedure for a separate installation and the one-time administrator secret. See [deployment and recovery](../platform-deployment.md).

### Consolidated maintainer visual checklist

1. At `https://localhost:26443/studio/`, sign in as the Local Administrator for `paging`. Check 16 ordered rows on page one, one row on page two, **Previous** returning to the same first page, and an MCP filter resetting to page one with only MCP. Check that the page controls and filter bar remain visible after horizontal table scrolling in a narrow viewport.
2. In Web and the Windows release executable, check Registry first in the sidebar, Semantic Editor before Semantic Explorer under Tools, and Discovery Lab and SPARQL Console under Playground. Compare wide and narrow table alignment, wrapped filter spacing, origin badges and readable lease text with the preserved [D32 wide](evidence/r1-3-c/registry-wide-d32.png) and [D32 narrow](evidence/r1-3-c/registry-narrow-d32.png) captures.
3. At `https://localhost:23443/studio/`, confirm Domain appears with Banking and Insurance installed. BANKING selects the Banking row; INSURANCE is empty. On the no-sector four-origin fixture at port 21443, Domain is absent. At port 22443, check all four origin badges on the multiprotocol row.
4. At port 21443, switch to Withdrawn, open the OpenAPI `api` row and return. Confirm the same identity and Withdrawn filter. At port 25443, sign in as `r13c-reader` through SSO and confirm exactly MCP. The Windows executable uses the bare origin `https://localhost:25443` and the same ordinary SSO route.

These are the recorded maintainer visual acceptance steps. The [formal acceptance](#formal-maintainer-acceptance) supersedes the pending visual status in the earlier runs. The visual notes and captures remain valid for their stated fixtures.

### Closure

The independent reviewer identified the stale denial race, a lease rejection that previously retried indefinitely, the provider selection context, and the logo load difference in the original golden. The residual changes and the observed integration results were reviewed separately from authorship. At the time of this earlier residual run, the populated pagination failure was a technical acceptance blocker. Its D33 correction is recorded above; commit and push had not been performed at this earlier stage.

At the time of that earlier residual run, there was no qualification commit. The local and remote `main` heads both resolved to `facb9e68254d59b8fe78c5dfc56e7fdbd227776e`; the remote head was verified with `git ls-remote --exit-code origin refs/heads/main`. The Git index entries and staged inventory matched the entry baseline. The later D33 technical closure and its commit are recorded at the top of this document and in Git history. R1.3.D remains outside this increment.
