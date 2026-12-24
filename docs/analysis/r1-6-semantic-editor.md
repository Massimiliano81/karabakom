# R1.6 — Enterprise Semantic Catalog and Semantic Editor

24 December 2026 · Design approved · First Studio increment accepted with limitations · [Roadmap](../../ROADMAP.md#proposed-r1-execution-and-approval-boundary)

[Open the interactive prototype](r1-6-semantic-editor.html) locally in a browser. The examples stay in the tab. Reloading or resetting restores the original list. There is no connection to an installation. The existing Karabakom logo and compact header are retained.

## What the user does

Start in **Tools → Semantic Editor**. Type a familiar word, read its definition and check where it comes from. Start with the term itself. Keep technical identifiers out of the list.

1. Search for **Delivery slot**. The catalog shows **Delivery window** because it already has that synonym. Open the definition. A second entry is unnecessary.
2. Search for **Observation**. Read both meanings and their sources. A patient's clinical measurement and a sensor observation can share a name. Never merge them on that basis.
3. Choose **New term**. Enter **Pickup window** and “Time agreed for collecting an order.” Add **Collection slot** as a synonym. Choose **Check**. If the proposed meaning is new, explain when it is used and what distinguishes it. Review before creating. Go back to correct any field.
4. Open an enterprise term. Edit the definition or synonyms, compare the previous and proposed text and confirm. The previous version stays visible under **Details**. Standard terms are read-only.

The Italian interface uses *Termine*, *Significato*, *Origine*, *Controlla* and *Salva modifica*. The language menu changes the interface. Catalog text remains English for matching. No inferred translation or automatic association is proposed.

## Screen and scope

Use the [Studio conventions](../studio-design-conventions.md). Place the title and **New term** above a full-width list. Search name, meaning and synonyms within the allowed scope. Filter by enterprise or standard origin. Show results in rows on desktop and stacked cards at narrow widths. Open the selected item without replacing the list. Keep the primary action in the review dialog. Show progress, an empty result, a readable correction or a confirmed result. A failed request must never look like an empty catalog.

The first increment covers simple enterprise concepts only. Use an authorized collection with a human-readable name. If there are several, require a choice. Do not ask a user to construct an address, graph, version or identifier. More complex definitions remain inspectable where authorized. Never replace an entry using a partial view. Preserve noneditable fields. Changes to meaning that require a distinct identity cannot overwrite the original.

Keep the graphical editor, new relationships, complex type authoring, retirement, canonical redirection and separate second-review workspace outside this first proposal. These remain explicit follow-up decisions within R1.6. Administration manages installed sources. Semantic Explorer remains separate. As required by [ADR 0034](../adr/0034-registration-decisions.md), the editor cannot directly change provider mappings, retry registration or publish a provider.

## Implementation requirements

The [Studio shell](../../frontend/lib/app/application_shell.dart) has a disabled destination. The [enterprise catalog](../enterprise-semantic-catalog.md) already stores governed definitions and revisions. The [service](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/EnterpriseSemanticCatalog.java) has exact reads, resolution, revision and stewardship operations. It lacks a complete Studio-facing search, comparison and write workflow. The prototype simulates normalized exact names and synonyms only. It cannot determine semantic equivalence.

| User action | Implementation requirement |
|---|---|
| Find and open | Provide a bounded, paged projection over active authorized terms. Bind pages and details to one snapshot and user scope. Check namespace read rights and the separate installed-standard grant before returning terms, counts, synonyms or examples. Never ship the full catalog to the browser. |
| Check | Compare all proposed names using the existing English-3 assessment in the same authorized scope. Show meanings and origins. Never infer novelty from empty search results. Explain incomplete comparisons and conflicts. Keep the draft and stop if a safe outcome cannot be established. |
| Use an existing term | Opening a result is read-only. An explicit governed reuse decision must bind the exact candidate and evidence. No duplicate or automatic mapping. Related but distinct proposals needing a second person stay inactive. |
| Create | Require an authenticated authorized steward. Derive and check the local identifier on the server. Bind the definition, usage context, distinguishing characteristics and decision reason to the reviewed snapshot. Use governed resolve and verify the actual outcome before showing success. |
| Edit | Require read and declaration rights, exact current revision, impact checks and compatible enrichment. Preserve identity, kind, edges, evidence and immutable history. Recheck permissions inside the writer. |
| Handle changes | If someone saved first, preserve the draft and ask the user to review the current version. If a response is lost, check the recorded outcome before resubmitting. Never retry a write automatically or silently overwrite a newer decision. |

Reuse the existing authenticated Studio client, session expiry handling, permissions, audit and installation store. No new database, matcher, AI service or third-party UI dependency. Hide unavailable actions, enforce every permission on the server and clear private results when the session changes.

## Checks and next decision

The standalone prototype was exercised in Chromium at 1320, 390 and 320 CSS pixels in Italian and English. Checks covered search by synonym, distinct same-name terms, filters, paging, empty results, duplicate refusal, read-only standards, editing with prior versions, required fields, draft preservation on back, creation, reset, keyboard dismissal, escaped user input, horizontal fit and no network requests.

These checks cover the prototype. The maintainer approved its appearance and behavior on 24 December 2026.

## Studio implementation

In **Tools → Semantic Editor**, search for a word or synonym and open a term. Standard terms are read-only. To add an enterprise term, select **New term**, describe it in English and choose **Check**. Review possible matches before continuing. For a new meaning, explain when the term is used and what distinguishes it. To clarify the same meaning, open the enterprise term, edit it and compare both versions before saving.

Studio uses its existing authenticated session. The server returns six authorized results at a time. Only human stewards with read and declaration rights can save. Local administrators can browse with Registry access. The editor offers writable collections from active enterprise definitions and the default collection `urn:enterprise:terms:` when authorized. A new arbitrary namespace cannot be inferred from its grant. With multiple choices the steward selects a collection.

The server checks proposed names and synonyms with English-3, checks normalized collisions and calls governed resolution for a new concept. Matching is bounded. An inconclusive comparison stops creation. Opening a match makes no decision. Changes retain the identifier, formal relationships and other labels. The existing impact check runs again on save against the reviewed revision. A stale draft can reload the current version and must be checked again. After an uncertain response, verify the catalog before another attempt. Studio never retries a write automatically.

### Evidence and limits

- Four targeted Java 27 tests passed. They cover creation, duplicate and stale rejection, altered previews, previous versions, search after reopening storage, restricted and administrator HTTPS reads, missing assessment and existing registration behavior.
- All seven editor widget tests passed, including English, Italian at 320 pixels, read-only terms, conflicts, draft recovery and denied or uncertain saves. Flutter analysis passed. The release Web build succeeded.
- The Studio suite recorded 153 passing tests and four failed image comparisons in the same login, Registry, users and access tests as the prior baseline. Reference images remain unchanged.
- Search uses the current matching vocabulary and its eligible labels. Results show up to six possible matches. Details look back up to 64 snapshots for the previous version. The editor supports simple concepts with comma-separated synonyms. A steward remains responsible for confirming that a clarification preserves the meaning. No automated semantic equivalence, second-review workspace, provider change, AI or publication is introduced.
- Live end-to-end Studio checks with a steward, desktop validation, independent review and the [D34 release checks](d34-12-acceptance.md#checks-retained-before-release) remain open. The maintainer accepted this increment at `adc3474` on 24 December 2026 with these limitations. The outstanding checks remain due before release.
