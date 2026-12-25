# UX-15 and UX-16 — Reading results and meanings in Studio

25 December 2026 · Design for maintainer review · [Roadmap](../../ROADMAP.md#final-studio-readability-review-before-release)

Open the [interactive prototype](ux-15-16-studio.html) locally. Its three
Registry destinations switch between fictional examples. The preview starts
with validation already requested. It has no network access, saved state,
real credentials or write actions.

## Try the design

1. **Triage** opens TermoLab. All three elements were assessed, but the
   output value has no match. Select **Review field** to see why and what
   clarification is needed. No request goes to the provider.
2. **Approvals** opens Acqua Service. The assessment passed while the
   proposal remains private. Open **Proposed meanings** to inspect the
   capability, input and output without deciding the proposal.
3. **Provider** opens Linea Nord. Open **Semantic view** and compare the
   documented confirmation for the input with the published output whose
   confirmation history is missing. Publication alone cannot prove human
   confirmation or service availability.

Switch languages while a detail is open. Registration details and the
selected field's technical details remain separate.

## Proposed Studio change

Keep the existing [Registry design](../studio-design-conventions.md#exception-triage-and-validation).
The navigation in this mock switches examples. Production retains the existing
selectors, tabs, pagination, comparison, filters and authorized actions.

- **UX-15.** Place the business name and capability above the results for
  the selected revision. Show the original outcome and current publication
  independently. Lead with the specific issue when evidence identifies it.
  Otherwise show the recorded check and its scope. Keep all ten checks
  available. Distinguish failures, warnings, skips, inapplicable checks and
  missing results. Never infer a skipped check from a prior failure.
- **UX-16.** Show the declaration and direction, business concept, status
  and available action together. Stack them on narrow screens. Reveal the
  definition or labelled description, match source, evidence and edition
  on demand. A capability has no provider property. Preserve ambiguous
  direction, missing information and different identities with equal labels.
  Selecting a row inspects it. Only an explicit existing governed command
  can change a decision or request resubmission.

## Existing data and access boundaries

[ValidationResults](../../frontend/lib/app/validation_results.dart) currently
receives only aggregate checks. The host must provide authorized names and
revision context. The [validation contract](../registration-api.md#interpreting-validation-results)
cannot identify a failed field on its own. Do not fetch private data to
complete a public view or invent a name from an identifier. Use a labelled
reference or an unavailable state if a name or current outcome is missing.

| Context | Evidence and permitted interaction |
| --- | --- |
| [Provider detail](../../frontend/lib/app/provider_detail_screen.dart) | Use the selected publication and existing Capabilities → Semantic View. Show confirmation only with humanConfirmed evidence. Read only. No private issues. |
| [Approvals](../../frontend/lib/app/approvals.dart) | Show only authorized proposal rows and their recorded source, scoped to the selected revision and page. Keep existing independent review, comparison and UX-17 confirmation controls separate. |
| [Triage](../../frontend/lib/app/triage.dart) | Use authorized issues and their recorded targets and alternatives. The example assumes all three targets are visible. If only an issue is returned, show only that issue. Do not infer the other mappings or totals. Keep corrections, reassessment and explicit requests in [offering Triage](../../frontend/lib/app/offering_triage.dart) under their existing permissions. |

Keep validation reads on demand. Clear dependent details on revision,
scope or grant changes. Reject stale or denied responses and preserve
the server's existing revision and publication checks. No broader endpoint,
new role, automatic provider request, AI activation or policy change is proposed.

## Checks and next decision

Chromium exercised both languages, the three contexts, all row disclosures,
keyboard activation, preservation of the selection across language changes
and replacement of the prior selection across contexts. Tested widths of
320, 390, 768 and 1280 CSS pixels with enlarged body text at 768. No page
overflow, script errors or external requests were observed. Desktop and
mobile screenshots were inspected. These are prototype checks only.

Approval covers the proposed layout and interactions before Flutter work.
Retest authorization, stale responses, missing evidence, keyboard focus,
localization and real data with the implemented screens. The authenticated
Web and Windows Manufacturing walkthrough, D2/G1, independent review and
frozen candidate tests remain pending. No release or merge.
