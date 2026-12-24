# R1.7 — Semantic Explorer

24 December 2026 · Studio implementation accepted with limitations · [Roadmap](../../ROADMAP.md#r17--semantic-explorer)

[Open the interactive prototype](r1-7-semantic-explorer.html) locally. Its industrial examples are fictional. The file works offline and stores nothing.

## Try it

1. Open **Tools → Semantic Explorer**. Search for **Machine** and choose the term. The short definition stays above the map.
2. Select **More specific** and open **Industrial robot**. Follow **Welding robot**, or use **Back** to return to the previous term and page.
3. On **Machine**, select **More general** to see **Industrial equipment**. Select **Equivalent** to see the explicit link to **Powered machine**. Similar wording alone never creates a link.
4. Drag a card, then choose **Reset layout**. Only this view changes. **List** provides the same navigation without dragging. Use **More** and **Previous** to page through larger groups.

The compact Studio header retains the language selector. Italian and English labels surround the original catalog text. The focused term is on the left. The chosen relationship applies to every card on the right. One type of connection and up to four neighbors appear at a time. Opening another term replaces the view. Back remembers up to 24 steps. The prototype starts on an example. A live session starts with an empty search.

## Access and implementation boundary

The existing [Studio shell](../../frontend/lib/app/application_shell.dart) provides a separate destination. Keep the Editor independent. Explorer has no change, mapping, publication or export action.

[ADR 0024](../adr/0024-semantic-exploration.md) and the [operating guide](../semantic-discovery.md#concept-lookup-and-current-resource-descriptions) describe the available reads. The current [HTTP route](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java) restricts interactive exploration to a verified Local Administrator. The maintainer approved this scope for the first screen. A Registry reader or editor grant alone cannot open it. Ordinary user access needs a separate authorization decision. No new access, storage or provider connection is proposed.

Use authenticated POST to `/api/v1/discovery/concepts` with the existing session and CSRF controls. Search labels on submit, keep the returned identity for each choice and show source detail when labels coincide. Use exact lookup for the selected concept. Request only the active relationship page, using direct superclasses, subclasses or outgoing equivalent classes. Resolve at most four returned identifiers on demand. Keep a single installed composition throughout. Discard old responses on navigation, logout or a composition change. Respect admission limits and stop on denial, timeout or rate limiting. Explain unavailable details separately from a successful empty result. Never infer reverse links, traverse recursively or retain protected results across sessions.

This scope covers installed ontology knowledge. Published offering, contract and binding descriptions have separate visibility and revision rules. They stay outside this screen, as do edits to enterprise terms.

## Prototype checks

The offline prototype passed Chromium interaction checks at 1320, 390 and 320 CSS pixels in Italian and English. Checks covered search, empty results, each relationship, paging, back navigation, dragging, layout reset, keyboard list navigation, horizontal fit, initial card overlap and absence of external requests. A narrow search button was corrected and retested.

## Studio implementation

Choose **Tools → Semantic Explorer**, search for **software system** in the native ontology and open the result. **More specific** shows AI agent, application and software service. **More general** shows digital asset. **Equivalent** gives an empty result for this example. Move a card, reset its position or select **List** without changing the catalog.

The [screen](../../frontend/lib/app/semantic_explorer.dart) and [session client](../../frontend/lib/auth/auth_service.dart) require the Local Administrator outside bootstrap, Discovery navigation and concept read permission. The HTTPS service independently enforces the session. No server, permission, registration or publication changes were made.

Search returns up to eight labels per page. A relationship page requests up to four directly linked identities. Back checks the links again before using labels from the same view history and installation. The last 24 steps stay local. A changed installation, denied session or logout clears the view. Duplicate labels, missing descriptions of neighbors and large text can use an accessible list. Missing lookup results appear separately from an empty group. The existing limit of ten discovery requests per minute on the listener can interrupt rapid exploration. Studio stops and asks the user to wait. It does not retry automatically.

### Verification on 24 December 2026

- Three Java concept exploration integration checks and all twelve [Explorer tests](../../frontend/test/semantic_explorer_test.dart) passed. Coverage includes ordinary user and bootstrap exclusion, navigation, English and Italian, a 320 pixel viewport, drag and reset, paging, Back, late replies, changed composition, missing details, throttling and session expiry.
- Flutter analysis and the release Web build passed. On a disposable native HTTPS installation, unauthenticated lookup returned 401. Chromium used a real Local Administrator session. All eight concept requests in the final Web walkthrough carried the browser session protection token and returned 200. Switching between map and list and moving cards required no extra reads. The test browser used the Flutter SDK's local Roboto in place of unavailable external font delivery. Offline font packaging remains unverified.
- The Studio suite recorded 165 passes and four failed image comparisons in the existing Registry, login, users and access tests. The Registry comparison changed from 1.81% to 1.97% different pixels. The menu now hides Explorer without the required grant. The reference images were left unchanged. The ordinary user's narrow drawer test now verifies this exclusion and retains ordering and keyboard checks.
- Native desktop verification, visual reconciliation and independent review remain outstanding, as do the previously recorded R1.6 and D34 release checks. No release or merge is implied.

The maintainer accepted the Local Administrator scope at `2c6a74a` with the limitations above on 24 December 2026. The outstanding checks remain due before release.
