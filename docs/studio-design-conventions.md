# Studio design conventions

## Enterprise Compact

Enterprise Compact is the permanent default for authenticated Studio Web and
Desktop, including future increments. Preserve the approved login, Material 3,
brand assets, light navigation and content surfaces, localization, and keyboard
focus. Use [StudioLayout and the shell theme](../frontend/lib/app/studio_theme.dart)
with the existing Material components. Do not apply zoom, transforms or text
scaling overrides. There is no density preference.

Use the 4, 8, 12, 16, 24 logical pixel scale. Desktop targets are a 44 px
header, 216 px sidebar, 40 px navigation rows, 16 px page margins, 12 px
section gaps and 8–12 px internal padding. Aim for 36–40 px fields, tabs and
table headings, 40–44 px rows, 22–24 px page titles and 14 px body text.
Use minimum heights for content. Wrap long names and evidence, switch tables
to cards as space runs out and preserve touch targets on narrow and mobile
layouts. Verify resizing, keyboard operation and enlarged text.

The petrol-blue header (#0B3442) uses the original logo, white name and icons,
subtle dividers, a read-only domain indicator, language menu and account menu
with initials. Show the authorized installation sectors together, using existing
localized labels. Omit the indicator when none are available. Never infer a
sector from provider rows or introduce a domain selector. Reduce secondary
labels first on small screens. Keep the complete identity in the account menu
and preserve navigation, language and sign-out actions.

Providers uses Provider, Origin, Publication, Lease, Last updated and the
navigation action in that order. Keep the authorized business name or labeled
reference, all origins, content-sized publication badge, independent lease
indicator and local timestamp with UTC offset. Use thin horizontal separators.
Allow descriptions and timestamps to wrap. Keep page size and cursor actions
available on narrow layouts.

## Login

Studio Web and Desktop share the approved login layout.
Use a 53% petrol-blue gradient panel and a 47% white authentication panel.
Pair the unmodified [original mark](../frontend/assets/branding/karabakom-k.png)
with the white Karabakom wordmark. Set “Semantic Discovery” above “for agentic AI”
and accent “agentic AI” in light cyan. The lower graph represents generic data,
services, relationships and entities. Keep decorative painting outside semantics.
Animate only subtle traveling lights behind the nodes. Stop motion when inactive,
covered or removed and respect reduced motion.

Center a 300–340 px block on white. Use a 26 px Sign in heading, 14 px guidance
and a teal login action around 210 × 40 px. Follow the divider with a shield,
Local Administrator and a disclosure chevron. Keep SSO available while expanded
when configured. Bootstrap and local-only configurations expose the form directly.
Keep the language menu at the upper right. Desktop exposes the HTTPS address
before connection and Change server afterwards. Web uses its own origin.

At narrow widths, low heights or enlarged text, switch to a compact brand strip
and a vertically scrollable form. Preserve text scaling, keyboard focus, touch
targets, password visibility controls and live error announcements. Compare
expanded,
Desktop and
narrow states when revising this layout.

## Permanent consistency across screens

Apply [projection equivalence](adr/0033-studio-bounded-read-architecture.md#decision) across Registry, Providers, Approvals and future Studio views. Use declared API, agent or contract versions when verified. Label registration revisions separately. A protocol date cannot supply a missing service version. Keep publication, asset and offering identities inspectable. Use exact identities for selection and invalidate dependent data on scope changes. A published baseline, rejected comparison and proposed revision have distinct roles. Show private context only in authorized governance views. Provider presence, offering eligibility, observed availability and endpoint health are distinct claims.

## Permanent D47 design principle

**Expose meaning by default. Reveal formalism on demand.** This principle
governs current and future Studio screens. Show business-readable facts when
the exact authorized evidence supports them. Keep formal identifiers, revision
identities and provenance available through an accessible technical disclosure.
Do not invent a meaning, translate source-authored semantic text, or conceal
identity when labels collide. A missing authorized fact stays unavailable.
Collection summaries must remain bounded, permission-checked and revision
consistent with the selected detail.

## Registry presentation

D40 establishes a functional-first Registry. An operator should understand what a
provider does, what it accepts and returns, what its information means, and how
its publication changed without learning RDF or ontology identifiers. Present
authoritative human-readable names and descriptions first. Put exact identifiers,
selectors, graph references, immutable revisions and provenance in a collapsed,
keyboard-accessible **Technical references and provenance** disclosure.

Use the existing Karabakom brand, Material 3 theme, navigation and responsive
patterns. Keep strings in Studio localization; English is the distributed R1
locale. Render source text literally. Use monospaced text only for technical
identifiers. Preserve selectable, copyable exact references. Show local time
with its timezone and preserve exact UTC values in technical details.

### Provider Detail in R1.4

The maintainer-approved R1.4 navigation replaces the five provider tabs in
D35, D36.B and the D47 prototype. The D46 bounded read architecture, D47
presentation principle and R1.3.E protections still apply. Keep the provider
header, status, origins, lease, update time and published version selector.
Current providers expose **Capabilities**, **Instances** and **History**.
Withdrawn providers retain authorized history only.

Use roughly one third of the content width for capability search, paging and
the highlighted offering. Use the other two thirds for its business name,
description, applicable published version and distinct canonical meaning.
At less than 800 logical pixels of content width, open the detail in place
and offer Back to capabilities. Keep exact identities and provenance behind
contextual information buttons. Neither Overview nor Technical Details is a tab.

Submit search against the bounded backend and follow its cursor even for a
short page. Keep search, page, offering revision and contextual tab across
provider sections. Reopening the list alone must not trigger detail reads.
A change of publication clears selection, dependent pages and filters.
Reject late responses from another selection, snapshot or session.

Only the selected offering has these two contextual tabs.

- **Contract** shows name, description, origin and declared version. Open the
  sole contract directly. With multiple results let the reader choose before
  fetching member details. Preserve operations, tools, skills, input and
  output groups, types, declared constraints, cardinality and nested structures.
  Keep unknown requiredness explicit and OpenAPI response alternatives distinct.
  Descriptive skills do not imply executable fields.
- **Semantic View** shows direction, provider property and business concept.
  A capability association has no provider property. Use declared directions
  and recognized operation request or input selectors. Keep ambiguous
  parameter direction unknown. Distinguish different targets or editions
  sharing a label. Select the exact association to show the concept, its
  definition or separately labelled description, source and authorized
  provenance below the table. Preserve the full selector and evidence identity.

Instances and History open independently at provider scope. Keep the optional
offering and canonical capability filters respectively. A lease is an observation,
not an endpoint health check. Explain only changes supported by the historical
event and its revision-bound evidence.

Keep Registry independent of industrial or any other domain vocabulary.
Demonstration terms belong in governed fixtures. The existing Semantic Explorer
remains the place for ontology structure and RDF inspection. Do not add controls
from visual examples without supported data and behavior. Apply KISS, DRY and
YAGNI to the projection and view.

## Exception Triage and Validation

Within Registry, Triage follows Providers and Approvals. Search and filter the private queue, then select a row to request evidence. The list takes one third of the content area and the selected registration takes two thirds. Narrow screens stack them. Issues shows the target, available candidate definitions and remediation. Validation results loads separately. Preserve both contextual tabs and the existing remediation guidance.

**Permanent Studio principle.** Present validation evidence within the functional context of the resource or registration being inspected. Avoid standalone destinations that duplicate contextual functionality without distinct operational value. Keep the interaction simple and load evidence only on request.

- In Providers, expand Validation results beside the publication selector. A sole version is selected implicitly. For concurrent versions choose one first. Capabilities, Instances and History remain the three provider tabs.
- In Approvals, select Validation results for the pending proposal before deciding. Selecting a result never confirms or rejects a proposal.
- In Triage, compare Issues with Validation results on the same qualification. An unmatched property can have complete assessment coverage. See the [evidence interpretation](registration-api.md#interpreting-validation-results).

Semantic Quality remains reserved for future catalog quality work in R1.8.

Ambiguity, contradictory evidence and unmatched targets call for clearer authoritative provider metadata. Missing schemas and incomplete contracts require provider correction. The data steward checks canonical availability and governs concept or synonym requests. An unmatched term alone cannot establish catalog absence. Ontology administrators handle confirmed dependency issues through the separately planned D34 workflow. No new role is implied. Catalog editing belongs to R1.6. A corrected submission creates fresh evidence and can enter Approvals. Historical failures remain attached to their own registrations.

## Administration · AI Providers

Reuse the Studio header, administrator navigation and Enterprise Compact
theme. Keep one saved-configuration selector, a New action and a persistent
active label above the scrolling form. Selecting or saving never switches
the installation. Group hosted and self-hosted choices and Custom in a
single preset dropdown. Reflow General and Connection fields to one column
on narrow screens. Use inline write-only entry and a separate paged audit
view. Constrain confirmations and allow scrolling on small windows.

The [administrative contract](administrative-ai-providers-api.md) governs
available fields. Protocol, token cap, timeouts, concurrency, trust,
authentication mechanism and egress grants are profile or operator settings.
Show their constraints without implying they can be overridden in Studio.

## Reviewer decisions and published meanings

**Expose meaning by default. Reveal formalism on demand.** Show Provider declaration, Proposed meaning and Match source in aligned columns, stacking with labels on narrow screens. Use Automatic match in teal and AI-assisted match in violet. Mixed describes the registration. Keep the text visible without color. Use Output · Number for numeric returns. Expand a row to compare the description and definition, then read the explicitly attributed AI suggestion and other meanings. A technical disclosure may show the canonical reference, edition, model and pass.

Show changes in declaration, meaning, edition and source separately. Keep the prior decision on its own revision. Group private Triage work by progress, business meaning and service. On narrow screens, open the selected issue in place and preserve each group’s expansion state when returning to All registrations. Use Insufficient information and Request outcome unknown for the corresponding outcomes. In Providers keep Confirmed meaning within Capabilities → Semantic View. Show confirmation separately only with historical proof. See the [review workflow](provider-security.md#reviewing-an-assisted-registration).
