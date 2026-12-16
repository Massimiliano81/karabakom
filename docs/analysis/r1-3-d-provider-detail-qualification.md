# R1.3.D Provider Detail implementation qualification

**Maintainer decision (16 December 2026):** D40 and R1.3.D visual acceptance is
granted. Final technical acceptance remains pending. R1.3.E is not authorized.

**D40 continuation (16 December 2026):** The approved functional-first Registry
replaces the reference-heavy Contracts reading flow qualified below. Its
selected-contract REST projection, four-origin governed industrial fixture,
functional Studio view, release evidence and known collection/detail limits are tracked
in the [D40 qualification record](d40-implementation-qualification.md). The
maintainer has granted R1.3.D visual acceptance. The post-successor
`PROVIDER_READ_LIMIT` case remains a failed first-release scenario pending
explicit release impact acceptance; the earlier R1.3.D PASS below applies to
its stated checkout and fixture only.

The maintainer approved **D35 — Provider Detail Functional and Graphical
Design**, including all five mockups, on 16 December 2026. Implementation
started from accepted `main` at `289f9ae5ba5c02b3ff2003011c83333c5a65b87e`.
Visual acceptance of the implemented workspace is pending maintainer review.
The maintainer subsequently approved D36, **Human-readable Semantic Presentation**, as a permanent product principle and approved D37, D38 and D39 for D36.B. The five-section implementation in this record remains technically qualified at its original checkout. Its reference-heavy visual presentation is superseded by the [D36.B implementation qualification](d36-b-implementation-qualification.md); R1.3.D visual acceptance remains pending until the maintainer accepts that improved Provider Detail. The earlier technical PASS is unchanged. See the [repository-wide metadata assessment](d36-semantic-metadata-assessment.md). R1.3.E has not started.
[Approved design](r1-3-d-provider-detail-assessment.md) ·
[Approved R1.3.A decisions](r1-3-a-registry-providers-backend-assessment.md) ·
[Accepted R1.3.C implementation](r1-3-c-registry-providers-studio-qualification.md)

## Scope and evidence

Level 2 targeted qualification covers Studio navigation, the authenticated
summary and five section requests, and presentation of their authorized
projections. Studio retains the Providers criteria and cursor while detail is
open, rereads the list on Back, and restores row focus. The detail workspace
uses the view and sections returned by the backend, requests only the
selected section, and discards stale responses. Exact references are
selectable and copyable in each disclosure. Technical values come from the
existing projections. [Verification strategy](../engineering/testing-strategy.md) ·
[REST contract](../registry-v1.yaml)

| Check | Result | Evidence |
| --- | --- | --- |
| Flutter static analysis and formatting | PASS | Flutter 3.44.8 and Dart 3.12.2. `flutter analyze --no-pub` reported no issues. The affected authored Dart files passed the format check. |
| Flutter regression | PASS | `flutter test --no-pub --reporter expanded` passed 44 tests and skipped two historical capture tests. Registry tests cover all five sections, selectable exact references, a multiprotocol summary and proven row origin, page navigation with fresh cursors, expiry recovery, return to the saved list page and keyboard focus, both runtime observation states, late response suppression, authorization loss and logout. The exact clipboard copy was exercised separately in release Web. [Registry tests](../../frontend/test/registry_screen_test.dart) |
| Existing HTTP response boundary | PASS | Java 27, `mvn -o -B -pl libraries/karabakom-server -am '-Dtest=ProviderHttpTest,ProviderRegistryTest' '-Dsurefire.failIfNoSpecifiedTests=false' test`. The single matching `ProviderHttpTest` passed. The run log SHA-256 is `b808a3959b4cc44e8a6d7fb35aebff5d5535e3cbe92018d3aa2b11a7c001565f`. |
| Live HTTPS and release Studio Web | PASS | A fresh isolated listener served the existing governed four-origin fixture. Cookie-authenticated GET and Origin plus CSRF section POST succeeded. Current Native, A2A and MCP opened on Capabilities. The visible MCP contract retained its source and binding revisions, mapping retained confirmed evidence and exact selectors, and Instances showed its observation time, registered instance and exact pins. Refresh reread Instances. The withdrawn OpenAPI provider exposed History only, with distinct withdrawal and publication events. Back retained Withdrawn and sign-out cleared Registry. The live run log SHA-256 is `91f3846a14b070edda76a9c7b2533d1d912ce012351aa711a3cef4a32c3e5843`. |
| Responsive display and keyboard | PASS | Release Web at 1500 and 650 logical pixels. The table fills its parent and its columns scroll separately at narrow width. Expanded references wrap in the viewport. Enter opens disclosures and the copy control writes the complete exact capability reference. Widget coverage verifies keyboard activation of the restored Providers row. See the captures below. |
| Exact authorization, cursors and desktop bearer | PASS | Direct HTTPS calls on the same isolated fixture showed the MCP-scoped identity its exact offering revision and confirmed mapping evidence. Unknown providers and hidden Native, OpenAPI and A2A providers shared the same 404. Page size 1 exercised a server-issued mapping cursor and a different section rejected that cursor. Desktop administrator bearer GET and POST returned only History for the Withdrawn view. Disabling the scoped fixture account made its formerly visible summary and section both return 403. The account was returned to its prior state. Log SHA-256 `203768fb8452fdafb237c5a5d162f58773c360e01611d27c9b35985da757c323`. |
| Packaged four-origin REST | PASS | `python -X utf8 -B tests/packaging/verify-four-origin-canonical.py` with `AR72_BATCH=R13B` and `R13B_WITHDRAW=1` passed all five sections, exact scoped reads, pagination and cursor restrictions, active lease, both administrator authentication modes, immediate account disable, bounded reads and withdrawal history. Log SHA-256 `e4dcae24693006f8710821ad72c853207148fd039dea295261ff8ef6a83f7068`. |
| Multiprotocol fixture | PASS | The packaged four-origin driver with `AR72_BATCH=R13B` and `R13B_MULTI=1` confirmed one provider with all four contributions and an MCP-only projection for its limited reader. The Studio widget run covers the multiprotocol header and a contract's own proven origin. Log SHA-256 `4c7642f76aee1cddb2dbfbaaaca590e947d01b3bf5791fe3dfca58e1491f11b4`. |
| Web release build | PASS | `flutter build web --no-pub --release --base-href /studio/ --no-web-resources-cdn`. SHA-256 of `main.dart.js` is `acd49b7f49754107e44ef339abd9e27e05a0303cfa71ab1e738862e83ecc64ac`. |
| Windows release build | PASS | `flutter build windows --no-pub --release`. SHA-256 of `data/app.so` is `0290c29fd3d10073b95007362f673ac6afc700d1c8f49f6f1952a022996760cc`. |
| Ontology or persistence changes | NOT_APPLICABLE | Studio only displays existing authorized projections. The semantic checks compared target, edition, selector and historical offering revision values with the API response. No ontology or stored data model changed. |

### Independent critical review

An independent reviewer inspected the complete production change against the
approved design and existing DTOs and transport. Findings were corrected
for late denials after leaving detail, stale Providers rows during the Back
reread, repeated focus restoration, activation during search debounce,
bounded conflict recovery, the backend request ID header, rapid paging and
narrow row disclosure. The reviewer rechecked those corrections and the
final reference abbreviation. No material finding remained in the static
review.

### Failed attempts and bounds

- **FAIL, reused listener.** A resident qualification listener closed some
  detail requests without a response. The same failure occurred in direct
  HTTPS. Java Flight Recorder showed `NoClassDefFoundError` for
  `ProviderHttp$DetailResponse`, which is present in the intact D33 server
  JAR. A fresh listener on a disposable copy using that immutable package
  passed live Web detail reads. The accepted package's server JAR SHA-256 is
  `d88210838820dfa70974b977308d28c4ad672ccc0e43e3b117692a5ca170b842`.
- **FAIL, generic four-origin harness invocation.** Running the fixture
  driver without the R1.3.B profile stopped at Native confirmation with
  `RESOURCE_DENIED` before reaching the detail assertions. The profiled
  invocation passed the packaged assertions.
- **NOT_RUN, release Windows UI interaction.** The Windows release bundle
  built successfully. The captures use release Web and the consolidated
  interactive Windows walkthrough is available for maintainer acceptance.
- The previous collection read work margin and the existing per-read
  operational limits still apply. The selected fixtures establish no new
  large-section performance envelope. R1.3.E remains separate.

## Implemented visual evidence

The captures are from the built Web Studio against the isolated HTTPS
listener. The fixture identifiers and exact pins are real within that
disposable installation.

| Section | Capture |
| --- | --- |
| Capabilities | [Canonical capability and concrete offering](evidence/r1-3-d/capabilities.png) |
| Contracts | [MCP origin, source and binding pins](evidence/r1-3-d/contracts.png) |
| Semantic Mapping | [Confirmed associations with exact evidence and selector](evidence/r1-3-d/semantic-mapping.png) |
| Instances | [Observed lease and runtime pins](evidence/r1-3-d/instances.png) · [Narrow table and disclosure](evidence/r1-3-d/instances-narrow.png) |
| History | [Withdrawn OpenAPI provider and immutable revision references](evidence/r1-3-d/history-withdrawn.png) |

## Maintainer visual acceptance

1. On the qualification host, open `https://localhost:31443/studio/` and
   sign in as Local Administrator. Retrieve the fixture secret privately
   from the Windows-user-protected `four-administrator.dpapi` in the
   ignored `.local-demo/r1-3-d/` run directory. For Windows, start
   `frontend/build/windows/x64/runner/Release/karabakom_studio.exe` with
   its adjacent DLLs and `data/`, then connect to `https://localhost:31443`.
2. In **Registry → Providers**, open **mcp**. Verify that **Capabilities**
   opens first. Expand a row and compare the capability identity, offering
   identity, offering revision and asset revision with the captures. Use
   Tab and Enter to open a row and test a copy button.
3. Open **Contracts** and **Semantic Mapping**. Check exact source and
   binding pins, the confirmed targets, editions, evidence IDs and selectors.
   The contract row carries its own origin badge.
4. Open **Instances** and use **Refresh**. Check the observation timestamp
   and read the lease separately from the publication state. An earlier
   registered fixture lease may expire between runs. Reduce the window
   width to about 650 logical pixels, scroll the table horizontally and
   expand a row. Check that the technical values wrap and the paging
   controls stay beneath the table.
5. Use **Back to Providers**, switch to **Withdrawn** and open **api**.
   Confirm that **History** is the only section and that both the withdrawal
   and original publication carry exact affected revision references.
   Return to verify that Withdrawn is still selected.

The governing design and the screenshots are available for review without
access to the qualification listener. Confirm R1.3.D visual acceptance
separately from R1.3.E.
