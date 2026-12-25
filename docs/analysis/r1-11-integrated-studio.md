# R1.11 — Integrated Studio qualification

24 December 2026 · **NOT PASS** · [Roadmap](../../ROADMAP.md#r111--integrated-studio-qualification)

**25 December 2026 · Maintainer decision.** R1.11 accepted with limitations at `0eb523bbe67a5b6511b66107891bb8228dc82fe9`. The technical verdict above stands. All remaining checks below are required before release. The maintainer authorized [R2.1](r2-1-compose-distribution.md) without a merge into main.

The maintainer accepted [R1.10](r1-10-search-statistics.md#checks-and-limitations) with its recorded limitations at `ed0cbb355b6df907ebf1e8b313cec96fa8098825`. This Level 3 check uses that application code. It adds regression coverage and updates the evidence. Production behavior, permissions and reference images are unchanged.

## What worked on the Web

Chromium opened the release Web build at `/studio/` over local HTTPS. The packaged Java server used an isolated copy of a Manufacturing test registry, fresh local credentials and a disposable certificate. The browser accepted the fixture certificate and used a local SDK font for external font requests. No catalog responses were substituted.

- Anonymous requests for choices and statistics returned 401. Local Administrator login opened Registry. Four current providers covered Native, OpenAPI, MCP and A2A. Opening the MCP provider loaded its summary, publications and capabilities.
- Semantic Editor loaded the catalog. Semantic Explorer searched for “software system” and opened related information. Semantic Quality loaded without a populated steward scope. Users and Roles, Identity Provider, Ontologies and automatic approval policies returned successful reads. No administrative writes were exercised.
- Discovery Lab offered 22 outputs. Keyboard selection and Find services submitted one published output. No service was available. Statistics showed one search under Other, with the same count and timing after switching from 24 hours to seven days. The local timing is a functional observation only.
- On a fresh instance, three authenticated API searches for distinct published outputs used `includeUnavailable: true` to exercise a catalog without active leases. Each returned one rejected candidate. The seven-day response contained seven intervals and three named series. Studio displayed three bars with one search each. These are counts of searches, independent of successful matches. After six rapid searches in a separate run, the statistics read returned HTTP 429. Ordering under unequal frequencies remains unverified in the live workflow.
- Switching to Italian translated Statistics. Logout returned 204 and restored the English login screen. A fresh server process showed no previous counts.

## Repeatable checks

From `frontend/`, run `flutter analyze --no-pub`, `flutter test --no-pub` and `flutter build web --release --no-pub --base-href /studio/ --no-web-resources-cdn`. Analysis and Web compilation passed.

The new [integrated test](../../frontend/test/qualification/integrated_studio_test.dart) uses StudioApp and the authentication client with simulated HTTP replies. It checks explicit search submission, the selected meaning, a compatible result, the default statistics window, switching language and removal of the authenticated shell when the seven-day request returns 401.

**Flutter** recorded 198 passes and four failures. The same four comparisons failed before adding the test and in R1.10. Login, pending access, Registry and Users & Roles differ from the committed images. The earlier Registry reference includes menu entries now deferred or hidden for the tested permissions. Login also shows small text shifts. No single cause was established for every difference.

A separate disposable test copy captured all 15 images to exercise assertions after the first mismatch in each test. All four scenarios completed there. All 15 images differed from their references. This diagnostic does not clear the visual failures. Review the intended navigation and text rendering on the reference platform before accepting any image changes.

**Java 27** failed the offline Maven package run. The module summaries through Integration reported 806 tests, three errors and one Keycloak skip. McpTransportTest, AcquisitionTest and A2aCardAdapterTest require a private IPv4 interface unavailable here. A follow-up selection of downstream test classes recorded 20 Provider SDK passes and 134 Registry tests with one error in AuthorizedSupplementTest, which requires the same interface. The server-only follow-up has no confirmed result. These selections do not establish a successful reactor run.

The executor disconnected during follow-up work. The test passed locally before disconnection. Its committed copy was reconstructed from the recorded source and correction. Rerun the committed file before sign-off because a byte comparison with the tested workspace was unavailable.

## Remaining qualification

1. Repeat the Java suite with the required private network and Keycloak fixtures. Exercise real ordinary and steward sessions, access revocation and isolation of private proposals across scopes. The local administrator and widget tests cover only part of that boundary.
2. Repeat the packaged workflow with active providers, unequal search counts, real SSO and the selected desktop artifacts. Linux compilation stopped at missing CMake. No Windows or macOS runner or Docker installation was available. Previous desktop evidence predates the latest screens.
3. Reconcile visual differences. Existing keyboard, enlarged text and narrow-layout tests and the English/Italian Web checks leave full localization and assistive-technology review open.
4. Retain the earlier release checks, including workload impact, populated registry migration and licensing. Independent review was unavailable. AI remains disabled. No R2 work, release or merge is included.
