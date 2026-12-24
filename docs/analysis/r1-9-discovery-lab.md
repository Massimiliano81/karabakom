# R1.9 — Discovery Lab

24 December 2026 · Design and access approved. Implementation accepted by the maintainer at `dae90df9e190002253f76928dcfd09246f6b3b9d` with the limitations below · [Roadmap](../../ROADMAP.md#r19--discovery-lab)

## Try the screen

Open the [standalone example](r1-9-discovery-lab.html) locally. Its sample search uses fictional shipping services. Change the tracking number selection to order number and search again. Order Link becomes compatible. Open **Why?** to see how the requested result, available information and service requirements compare. Select proof of delivery for the empty state.

## Studio behavior

Open **Playground → Discovery Lab**. Keep the existing header, language switch and navigation. Start with an empty form in Studio. Choose one required result and optionally one available input by meaning. No actual order number, personal value or free-form query goes into the request. Search once on explicit submission. Clear previous results when criteria or permissions change. Clear resets the form. Preserve the selection on language change.

Show authorized services in server order with a short reason and **Why?**. Show a compact list on desktop and stacked cards at narrow widths. Explain confirmed compatibility, missing evidence and failed requirements separately. If a criterion cannot be evaluated, say so. Show a neutral fallback for undisclosed details. Distinguish no matches from access loss, timeout, throttling and stale data. Never invoke a provider.

## Automatic menus and permissions

The [Studio screen](../../frontend/lib/app/discovery_lab.dart) asks the server for [available meanings](../semantic-discovery.md#discovery-lab-selectors) on entry, refresh and before search. Newly published options appear on the next read. An idle screen does not poll. The list is generated without manual entries or AI. It uses exact information roles and unambiguous semantic references on published parameters, preserving separate input and output sets. Equal meanings collapse per direction. Duplicate labels retain their distinct identifiers. If a label is absent the last part of the meaning is used. Services without a usable authorized meaning cannot populate that selector.

The [session](../../frontend/lib/auth/auth_service.dart) permits the local administrator after bootstrap with Discovery access, and active users with effective `discovery:read`. The [server](../../libraries/karabakom-registry/src/main/java/org/karabakom/discovery/DiscoveryService.java) rechecks access before releasing choices and results. Registry rights alone are insufficient. Catalog-authorized users can see options for published but offline services. Search returns only active services.

Studio sends one required output and at most one optional input to the existing search operation with the current composition and a maximum of ten results within installation limits. Only meanings are submitted. A changed snapshot invalidates results. **Why?** expands inline, summarizes the selected data and uses authorized contract evidence where available. When no specific reason can be established it gives a general explanation. Raw service endpoints are never displayed.

The maintainer deferred the SPARQL Console beyond the first release. Its menu item was removed and no query endpoint added.

## Checks and limits

- Java 27 packaging and 12 targeted tests passed. Cases cover the request grammar, release checks, hidden slots and references, shared meanings, conflicting citations, Registry-only denial, MCP, A2A and OpenAPI publications. Generated selections found compatible MCP and A2A offerings in catalog mode. These tests do not establish live lease coverage.
- Flutter analysis, release Web build and 12 focused widget tests passed. Tests include Italian at 320 pixels, clearing and refreshing, ambiguous labels, response failures, timeout, snapshot change and revocation. A Registry-only drawer test now checks the absent Lab and console and scrolls to System Health. Full Flutter run had 187 passes and four failing visual tests (login, account access, Registry and users), the same test names as R1.8. Sidebar pixels changed. Reference images remain untouched. Existing Cupertino font and translation warnings remain.
- Chromium against a disposable HTTPS server verified local administrator access, CSRF, an empty authorized list and absence of the SPARQL Console. The offline harness supplied a test font.
- A second browser check added one synthetic output to the selector response only. Studio sent the selected meaning to the actual HTTPS search route and displayed the empty result. No populated live Web claim follows from that check.

Still open before release are live populated Web and desktop searches with multiple user grants, changing leases, high-volume qualification, independent review, full Java regression, the visual discrepancies and earlier release limitations. No merge or release.
