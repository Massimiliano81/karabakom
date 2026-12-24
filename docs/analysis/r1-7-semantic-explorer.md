# R1.7 — Semantic Explorer

24 December 2026 · Functional and visual proposal for review · [Roadmap](../../ROADMAP.md#r17--semantic-explorer)

[Open the interactive prototype](r1-7-semantic-explorer.html) locally. Its industrial examples are fictional. The file works offline and stores nothing.

## Try it

1. Open **Tools → Semantic Explorer**. Search for **Machine** and choose the term. The short definition stays above the map.
2. Select **More specific** and open **Industrial robot**. Follow **Welding robot**, or use **Back** to return to the previous term and page.
3. On **Machine**, select **More general** to see **Industrial equipment**. Select **Equivalent** to see the explicit link to **Powered machine**. Similar wording alone never creates a link.
4. Drag a card, then choose **Reset layout**. Only this view changes. **List** provides the same navigation without dragging. Use **More** and **Previous** to page through larger groups.

The compact Studio header retains the language selector. Italian and English labels surround the original catalog text. The focused term is on the left. The chosen relationship applies to every card on the right. One type of connection and up to four neighbors appear at a time. Opening another term replaces the view. Back remembers up to 24 steps. The prototype starts on an example. A live session starts with an empty search.

## Access and implementation boundary

The existing [Studio shell](../../frontend/lib/app/application_shell.dart) has a separate disabled destination. Keep the Editor independent. Explorer has no change, mapping, publication or export action.

[ADR 0024](../adr/0024-semantic-exploration.md) and the [operating guide](../semantic-discovery.md#concept-lookup-and-current-resource-descriptions) describe the available reads. The current [HTTP route](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java) restricts interactive exploration to a verified Local Administrator. Propose that same scope for the first screen. A Registry reader or editor grant alone cannot open it. Ordinary user access needs a separate authorization decision. No new access, storage or provider connection is proposed.

Use authenticated POST to `/api/v1/discovery/concepts` with the existing session and CSRF controls. Search labels on submit, keep the returned identity for each choice and show source detail when labels coincide. Use exact lookup for the selected concept. Request only the active relationship page, using direct superclasses, subclasses or outgoing equivalent classes. Resolve at most four returned identifiers on demand. Keep a single installed composition throughout. Discard old responses on navigation, logout or a composition change. Respect admission limits and stop on denial, timeout or rate limiting. Explain unavailable details separately from a successful empty result. Never infer reverse links, traverse recursively or retain protected results across sessions.

This scope covers installed ontology knowledge. Published offering, contract and binding descriptions have separate visibility and revision rules. They stay outside this screen, as do edits to enterprise terms.

## Checks and next decision

The offline prototype passed Chromium interaction checks at 1320, 390 and 320 CSS pixels in Italian and English. Checks covered search, empty results, each relationship, paging, back navigation, dragging, layout reset, keyboard list navigation, horizontal fit, initial card overlap and absence of external requests. A narrow search button was corrected and retested.

Before coding, confirm the screen and initial Local Administrator access. Studio qualification must cover real authenticated requests, scope isolation, changed compositions, partial failures, session expiry, large labels, Web and desktop. Existing R1.6 and D34 release checks remain open.
