# Studio design conventions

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

The five Provider Detail views have distinct purposes:

- **Capabilities:** canonical meaning, offering and provider claim. Do not
  present a provider description as canonical meaning.
- **Contracts:** contract name, description, origin and declared version;
  selected Native/OpenAPI operations, MCP tools or A2A skills; then authoritative
  input, output and protocol facts when available. Unknown requiredness is not
  optionality. Nested structures retain their hierarchy. OpenAPI parameters,
  request bodies and response alternatives remain distinct. A2A descriptive
  skills do not become invented structured fields.
- **Semantic Mapping:** show the exact supported association granularity and
  verified business concept and source. A capability association does not imply
  field-level mapping, and equal labels do not imply equivalence.
- **Instances:** show lease and observation facts, never inferred endpoint health.
- **History:** explain only changes supported by the historical event and its
  revision-bound evidence. When a difference cannot be proven, use a neutral
  publication or revision label.

Keep Registry independent of industrial or any other domain vocabulary.
Demonstration terms belong in governed fixtures. The existing Semantic Explorer
remains the place for ontology structure and RDF inspection. Do not add controls
from visual examples without supported data and behavior. Apply KISS, DRY and
YAGNI to the projection and view.
