# R1.9 — Discovery Lab

24 December 2026 · Proposal awaiting maintainer approval · [Roadmap](../../ROADMAP.md#r19--discovery-lab)

## Try the screen

Open the [standalone example](r1-9-discovery-lab.html) locally. Its sample search uses fictional shipping services. Change the tracking number selection to order number and search again. Order Link becomes compatible. Open **Why?** to see how the requested result, available information and service requirements compare. Select proof of delivery for the empty state.

## Proposed Studio behavior

Open **Playground → Discovery Lab**. Keep the existing header, language switch and navigation. Start with an empty form in Studio. Choose one required result and optionally one available input by meaning. No actual order number, personal value or free-form query goes into the request. Search once on explicit submission. Clear previous results when criteria or permissions change. Clear resets the form. Preserve the selection on language change.

Show authorized services in server order with a short reason and **Why?**. Show a compact list on desktop and stacked cards at narrow widths. Explain confirmed compatibility, missing evidence and failed requirements separately. If a criterion cannot be evaluated, say so. Show a neutral fallback for undisclosed details. Distinguish no matches from access loss, timeout, throttling and stale data. Never invoke a provider.

## Server and permissions

- Reuse [Semantic Discovery](../semantic-discovery.md) and its [search contract](../discovery-v1.yaml). Send one output meaning and at most one input meaning to `POST /api/v1/discovery/search` with the current composition and a maximum of ten results within installation limits. Leave unavailable services excluded. Preserve compatible, conditional and rejected decisions and the shared response limit. Do not rank or match in Studio.
- Propose existing effective `discovery:read` access including an eligible local administrator and authorized human users such as Semantic Consumers. Enforce the caller's current exact resource grants on the server. Registry access alone grants nothing here. No new role, AI, provider credentials or endpoint disclosure.
- The [Studio session](../../frontend/lib/auth/auth_service.dart) needs a search client. The search operation requires exact references. Verify an authorized source for labels, meanings and current composition before wiring selectors. If needed, add a small bounded server projection limited to those discoverable terms. Never download the whole catalog or assume the administrator's concept browser grants equivalent access. Disambiguate repeated labels with authorized context. Clear stale selections and late responses on account or catalog changes.
- **SPARQL Console decision requested.** Defer the console from the first release. The engine's internal query support has no approved Studio contract for visible graphs, read-only operations, workload limits and audit. Keep the console inaccessible pending a separate decision.

## Checks and boundaries

Chromium passed in Italian and English at 1320, 390 and 320 CSS pixels. Checks covered changed input and outcome, explanation dialogs, keyboard dismissal, missing input, empty results, reset, horizontal fit and absence of external requests. The prototype uses example outcomes only. No product code or permissions changed.

After approval, verify real discovery evidence, partial and denied access, revocation, stale selections, errors, Web and desktop. Existing R1.8 and earlier release checks remain open.
