# Studio design conventions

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
