# R1.3.D Provider Detail design assessment

**Proposed for maintainer functional and graphical approval.** Assessed at the
accepted R1.3.C technical baseline `6b4911c9abfabae7a73c5fa9893646f87be88913`.
The proposal uses the existing Provider Detail API and keeps this increment
read only. [Roadmap](../../ROADMAP.md#proposed-r1-execution-and-approval-boundary) ·
[Approved R1.3.A decisions](r1-3-a-registry-providers-backend-assessment.md#1-approved-functional-and-graphical-decisions) ·
[R1.3.C acceptance](r1-3-c-registry-providers-studio-qualification.md#formal-maintainer-acceptance)

## Entry and navigation

Select a row in **Registry → Providers** to replace the current list body
with detail in the same workspace. Select the whole row with pointer or
keyboard. Retain the Registry heading, sidebar selection and Providers tab.
Carry the exact case sensitive provider ID and the selected Current or Withdrawn
view into the request. The row supplies the selection, and the fresh detail
response supplies the displayed provider summary.

The header shows a **Back to Providers** action, the provider name and ID
(once when identical), Current or Withdrawn, and the visible origin badges.
Use the existing domain presentation rule from the list's installed
composition context. Include the last update when supplied and the lease
badge when applicable, with its label distinct from publication state.
The header is shared across sections. The five section tabs, in approved order,
are **Capabilities**, **Contracts**, **Semantic Mapping**, **Instances** and
**History**. Open Capabilities first for Current. Withdrawn displays History
only. Use the server's `availableSections` for the selected view. The header
and each section are separate observations. Refresh rechecks both.

Back restores the Providers query, filters, visibility and page size. Re-read
the list with its saved page cursor and restore focus to the selected row when
it is still present. An expired cursor falls back to page one with the same
criteria. Leaving Providers discards the detail selection. The accepted
Registry already has a selection placeholder and return path.
[Registry screen](../../frontend/lib/app/registry_screen.dart)

## Graphical design

Use the accepted Material 3 light theme, teal accents, text styles and origin
badges. Give the detail body the same content width as the Providers list.
Use one table beneath the section strip. When a row has additional authorized
references, show them in a read-only disclosure beneath that row, where long
values can wrap, be selected and be copied in full. Keep stable IDs and exact
revision IDs visibly labeled. Use strings from the existing English
localization resources and add localized labels for new content.
[Theme](../../frontend/lib/app/studio_theme.dart) ·
[Accepted wide layout](evidence/r1-3-c/registry-wide-d32.png) ·
[Accepted narrow layout](evidence/r1-3-c/registry-narrow-d32.png)

**Wide workspace, Current provider with Capabilities selected**

```text
Registry
Providers ━      Approvals      Triage

← Back to Providers
payments-core                                [Refresh]
[Current]  [Native] [OpenAPI]  ● Active      Last updated 16 Dec 2026

Capabilities ━  Contracts  Semantic Mapping  Instances  History
┌───────────────────────┬───────────────────┬─────────────────────┐
│ Capability            │ Offering          │ Offering revision   │
├───────────────────────┼───────────────────┼─────────────────────┤
│ …/AssessCreditRisk    │ …/credit-risk     │ …/credit-risk/v2  ▾  │
├───────────────────────┴───────────────────┴─────────────────────┤
│ Capability revision   …/AssessCreditRisk/v1                     │
│ Asset revision         …/payments-core/v3                       │
└─────────────────────────────────────────────────────────────────┘
Page size [16 ▾]          Previous     Page 1     Next
```

**Narrow workspace, Current provider with Instances selected**

```text
Registry
Providers ━  Approvals  Triage
← Back to Providers
payments-core
[Current]  [Native]  [OpenAPI]
● Active    Last updated 16 Dec 2026
[Refresh]

‹ Semantic Mapping  Instances ━ … ›  ← section strip scrolls
Observed 16 Dec 2026, 10:42 UTC
┌────────────────┬────────────┬───── …
│ Instance       │ Lease      │ Expi …
│ payments-01    │ ● Active   │ 10:5 …
└────────────────┴────────────┴───── …  ← table scrolls
Page size [16 ▾]
Previous       Page 1       Next
```

The sketches use illustrative data. Each table fills its parent and
maintains aligned headers and cells with readable minimum column widths.
Horizontal scrolling is limited to the table when its minimum width exceeds
the parent, and to the tab strip when the labels cannot fit. Keep Back,
Refresh, the heading and paging controls outside the scrolling table.
Let metadata and controls wrap with about 16 logical pixels between controls.
Provide visible keyboard focus for tabs, row disclosure, paging and Back.
Announce loading and error states and use text with color for lease status
and tab selection.

## Sections and available evidence

| Section | Proposed table and disclosure | Existing projection and applicability |
| --- | --- | --- |
| **Capabilities** | Capability, Offering and Offering revision. Disclose the exact capability revision when supplied and the asset revision. | Visible current concrete offerings that realize authorized canonical capabilities. Applies to eligible Native, OpenAPI, MCP and A2A publications. Distinguish the canonical capability from the provider's concrete offering. |
| **Contracts** | Contract, Contract revision and Origin. Disclose optional source ID, source revision and binding revision. | Native shows governed declaration references and an applicable binding when present. OpenAPI, MCP and A2A show their authorized published contract references with exact source and binding pins when returned. A multiprotocol provider uses each contract's own proven origin. The DTO supplies references. Raw declarations, OpenAPI documents, MCP tool schemas and A2A agent cards would require separate inspection contracts. |
| **Semantic Mapping** | Target, Edition, Category and Offering revision. Disclose the exact selector and evidence ID. | Visible confirmed associations only. For Native this can include an exact confirmed operation association. For OpenAPI, MCP and A2A the acquisition or normalization of a technical contract alone supplies no semantic association. Display qualifying confirmed evidence when returned. An empty section reads **No published semantic mapping evidence in this view**. The DTO has no private review fields or editable mapping model. |
| **Instances** | Instance, Lease and Expires at. Disclose the asset, offering and binding revision pins. Show the observation time for the loaded page. | Applies when runtime can observe authorized current instances with wholly visible eligible pins, regardless of provider origin. `OBSERVED` with no rows means **No visible instances observed**. `UNAVAILABLE` means **Runtime observation unavailable**. Use green Active, orange Expiring, red Expired and gray Unknown as in Providers. A lease is an observation of registration state and provides no endpoint health evidence. |
| **History** | Event, Time and Event ID. Disclose exact affected revisions with stable references when present, and the registration ID when supplied. | Current and Withdrawn views use attributable, authorized publication, revision and withdrawal effects. Newest event first, with immutable event ID as the tie breaker. References stay on their original revisions. Raw journal entries, private intake and audit actor/reason fields are outside this projection. |

These are view-wide tables based on the rows returned by the API. A current
provider can have all five section routes and still have an empty result.
Neither origin badges nor the absence of evidence reveal whether a hidden
contribution exists. Optional fields are omitted when absent. IDs and IRIs are
displayed as references and do not initiate external requests or navigate to
unqualified receipt, source or editor views.
[Section schemas](../registry-v1.yaml) ·
[Projection implementation](../../libraries/karabakom-registry/src/main/java/org/karabakom/registry/ProviderRegistry.java)

## Requests, paging and recovery

- Read `GET /api/v1/registry/providers/{providerId}` with the selected
  `Provider-Visibility`. Then load only the active section with
  `POST /api/v1/registry/providers/{providerId}/{section}/search`. The JSON
  request carries `visibility`, `pageSize` and an opaque `cursor` when needed.
  Keep the instance observation fields with their page. Reentering a section
  starts at page one with a fresh request.
- Use the Providers control convention of 16, 32 or 64 rows, initially 16.
  The backend accepts 1–64. Use bounded in-memory Previous cursor history
  for the active section and enable Next only when a cursor is returned.
  A cursor lasts five minutes and is bound to the exact route, view, page
  size and caller context. Keep server ordering. There are no totals,
  arbitrary page jumps or section filters. Pages are live reads and may
  change between requests.
- Refresh reloads the authorized header and the active section from page one.
  Changing page size resets the section cursor. Recover from an invalid
  continuation or a refresh-required conflict by starting that read again
  from page one. The list's passive lease token applies only to its saved
  page. Suspend list polling in detail and observe Instances on entry,
  paging or explicit Refresh.
- Show loading within the active section and replace data on a failed read.
  A 404 uses the same **Provider unavailable in this view** message for an
  absent or inaccessible detail. If the section returns 404, clear old data
  and recheck the selected view before rendering sections again. Keep the
  Back action available. Use the existing session and Registry flow on 401
  or 403 and clear protected detail, list rows and cursors. Present safe
  limit or unavailable messages for 413, 429 and 503, with explicit recovery
  and a correlation ID where available. Never show an incomplete read as
  an empty result or continuation.

[Provider HTTP implementation](../../libraries/karabakom-server/src/main/java/org/karabakom/registration/ProviderHttp.java) ·
[Registry operations and limits](../semantic-registry.md#operations-and-limits)

## Authorization and implementation boundary

Registry navigation and a selected list row alone confer no authority. The
backend must resolve each summary and section under live Registry read
authority, the complete Native receipt or technical source gate, and exact
linked resource, revision and catalog scope. It rechecks authority and
publication identity before releasing data. A narrower view of a multiprotocol
provider shows only the authorized contributions and effects. A whole
instance or history event is withheld when its required scope is inseparable
from hidden evidence. Bootstrap, provider intake credentials and lease
credentials have no Studio detail access.

After approval, extend the Studio Registry transport narrowly for the exact
GET and five section POST shapes. Today it permits only the two Providers
collection POSTs. Reuse its session generation, request cancellation and
role loss handling, same-origin Web cookie and applicable Host, Origin and
CSRF checks, and authorized desktop bearer paths. Tag each response with
the active selection, section and request generation locally. Sign-out,
access loss, a newer selection or departure must invalidate stale responses
so they cannot repopulate the UI.
[Studio transport](../../frontend/lib/auth/auth_service.dart) ·
[Approved authorization boundary](r1-3-a-registry-providers-backend-assessment.md#8-authorization-boundaries)

The summary and five paged routes already exist. R1.3.B packaged evidence
covers Native and OpenAPI capability and contract references, visible runtime
pins, exact sector and edition evidence, restricted mapping visibility and
withdrawn OpenAPI history. R1.3.C D33 optimizes collection search separately.
It establishes no equivalent performance envelope for large detail sections.
Missing functionality for this proposal is in Studio: authenticated route
consumption, detail models, responsive presentation, and section navigation
and paging. The proposal requires no new backend functionality. Rich labels,
document previews, editable mappings, endpoint health, instance controls and
workflows for historical reinspection would each need separately scoped
authority and backend support if requested later.
[R1.3.B qualification](r1-3-b-registry-providers-backend-qualification.md) ·
[Packaged assertions](../../tests/packaging/PackagedFourOriginCheck.java)

## Approval and verification

The open decision is approval of the proposed in-place layout, including
opening Current on Capabilities, expanding rows to show references, and
refreshing Instances on demand. History alone in Withdrawn follows the
accepted API. The existing contracts cover the proposed data and access rules.

Level 1 documentation review compares this assessment with the accepted
roadmap, frontend, schemas, server code and recorded packaged evidence.
Executable qualification is **NOT_APPLICABLE** to this assessment.
Following approval and implementation, target both visibility views,
representative origin and mixed-scope cases, exact revisions, cross-section
cursor rejection, late-response suppression on navigation and revocation,
unavailable versus empty runtime observations, and wide and narrow keyboard
and table layouts. R1.3.E qualifies the integrated Web and desktop Registry
workflow. Those future checks are **NOT_RUN**.
