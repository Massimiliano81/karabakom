# Provider Detail descriptive projection (D37–D39)

**Status:** D37, D38 and D39 were approved by the maintainer on 16 December
2026 for D36.B. This is the additive DTO contract. The collection
search and provider summary remain unchanged.

## Common value

`ProviderDisplayText` is an optional object with required `value`, `role`,
`source`, and `sourceRevision` strings. `value` is bounded, untrusted plain text;
clients render it as text, never as HTML, Markdown or an automatically followed
link. `role` identifies the actual source field or RDF predicate, not an inferred
business role. `source` is the exact graph IRI, source ID or ontology graph from
which the value was read. `sourceRevision` is the exact published graph revision,
immutable acquired draft revision or installed ontology edition. Optional
`language` is an actual BCP 47 literal tag, absent for untagged/source fields.
Optional `predicate` is the exact annotation IRI. Optional `ontologyIri` and
`edition` identify an installed ontology; optional `graphIri` identifies the
actual annotation graph. Values retain admitted source text without truncation;
the existing 256 KiB serialized response bound rejects an oversized projection
explicitly. A graph may be known without exact document provenance;
the latter must never be implied by graph membership.

Optional object properties are omitted when unavailable; they are never
serialized as JSON `null`. An absent field means the authoritative value was absent or could not be
admitted for this authorized response. Operational failures retain the existing
explicit bounded error response. No field may be filled by a current source when
describing a different historical revision. Existing exact fields, ordering,
cursor keys, visibility and authorization behavior are unchanged.

## Additive section fields

| Existing row | Optional field | Authority and scope |
| --- | --- | --- |
| `ProviderCapability` | `canonicalLabel`, `canonicalDescription` | Annotation on the exact authorized capability revision, or the capability identity in its pinned installed ontology edition. Canonical meaning is distinct from a provider claim. |
| `ProviderCapability` | `offeringName`, `offeringDescription`, `technicalName` | Actual title/name and description on that exact published offering revision, or an exactly linked source operation for an imported offering. `technicalName` retains the source operation ID, tool name or advertised skill ID when present. Never substitute an API title for one operation. |
| `ProviderContract` | `title`, `description`, `version`, `agentName`, `agentDescription` | Native contract revision annotations or exact pinned API/card/tool source scope. An API version describes the API; an A2A card version describes the agent; MCP tool metadata describes the tool. `agentName` and `agentDescription` retain A2A card-level identity separately from the advertised skill. A tool title is not a server title. |
| `ProviderMapping` | `conceptLabel`, `definition`, `conceptDescription`, `ontologyIri` | Exact confirmed target and installed authorized edition. The target IRI and existing edition remain authoritative. A SKOS definition remains distinct from an RDF or Dublin Core description. |
| `ProviderHistory.revisions[]` | `name` | Only an exact historical resource and revision with admissible original evidence, viewer authorization and provenance. Missing, digest-only, ambiguous or unauthorized evidence leaves this absent. |

`version` uses the same `ProviderDisplayText` shape to preserve the original
field role and revision; it is never silently relabeled as provider version or
ontology edition. Instances receive no new descriptive source field in D36.B.
Their primary identity, lease state, expiration and observation time already
come from the bounded runtime projection; lease state is not endpoint health.

## Selection and admission

Only the selected detail page may resolve descriptive values. Page selection
precedes enrichment inside the Registry capture, and the enriched result receives
the Registry's final authorization and publication revalidation. First prove
the row's published resource, source revision and exact viewer grant. A source
owner grant by itself never authorizes release of private evidence to a sparse
Registry viewer. Imported operation, tool and skill text additionally requires
an exact published selector and binding-to-offering proof; a source revision pin
alone does not establish that association. For an RDF
preferred label, rank requested language, compatible regional tags, configured
default English, untagged, then other languages; within a language rank use
`skos:prefLabel`, `rdfs:label`, then `dct:title`. Resolve ties deterministically
by predicate, language, lexical value and exact graph. Never use `skos:altLabel`,
`skos:hiddenLabel`, matcher synonyms or identifier abbreviations as preferred
labels. Definitions and descriptions use their own admitted predicates.

Source text is selected according to its declared role and exact scope, with
no automatic translation or generated metadata. The published projection must
not expose an original source document, normalized draft or unrelated operation.
Enrichment occurs before the Registry's final grant, head and publication
eligibility revalidation, which must cover all newly read text.
Every graph row, literal, evidence read, parse and selection step consumes the
request's existing 10,000-work budget and 2,000 ms deadline. The existing
256 KiB serialized response bound remains in force.

Studio displays a readable reference or explicit unnamed-resource fallback
when a descriptive field is absent. Exact references remain selectable and
copyable in keyboard-accessible disclosures. This contract does not authorize
enrichment of the global Providers collection or D34 ontology administration.

## D40 functional contract detail boundary

D40 retains this summary DTO as a backward-compatible collection projection.
Its `title`, `description`, `origin` and `version` fields support the primary
Contracts table; `agentName` is A2A-specific and is not a common column. The
summary does **not** contain operations, tools, skills or exchanged fields.
Studio must not infer them from contract titles, source IDs or semantic mappings.

The immutable normalized technical contract already holds origin, operations,
direction evidence, field selectors, data types, cardinality and protocol
attributes. It is private admission evidence, not an authorized REST response.
An on-demand functional detail projection must select a single published
contract and its exact operation evidence inside the existing Registry capture,
page or bound the selected content, then perform the same final grant, head and
publication eligibility revalidation. Descriptions and nested schema facts
require exact retained source evidence. Do not equate the normalized boolean
`required == false` with source-declared optionality when source requiredness is
missing. Keep OpenAPI parameter/body/response alternatives, MCP declared schema
directions and A2A descriptive skills distinct. The 2,000 ms deadline and
256 KiB response limit apply without truncation. The generalized 10,000-unit
rejection was removed from Studio Provider consultation after the R1.3.E
resource-safety qualification specified by [ADR 0033](adr/0033-studio-bounded-read-architecture.md).

### Selected functional projection

`POST /api/v1/registry/providers/{providerId}/contracts/functional-search`
uses the existing detail search fields (`visibility`, `language`, `pageSize`,
`cursor`) and returns the same bounded section envelope as `contracts/search`.
It groups Native rows by the exact contract revision and imported rows by the
exact acquired source identity, source revision and origin. Imported adapters
may publish one semantic contract revision per operation; the source revision
is the functional document boundary. The older binding-level route remains
available. A grouped row has no single `bindingRevisionIri`.

`POST /api/v1/registry/providers/{providerId}/contracts/describe` takes
`contractRevisionIri`, optional `bindingRevisionIri`, `visibility` and
`language`. It selects only an authorized current published contract and
returns `{contract, members}`. A missing binding selects all published members
of that Native contract or imported source revision; a supplied binding narrows
to that exact binding. Each member
has `identity`, `name`, optional `description`, `kind` (`OPERATION`, `TOOL`,
`SKILL`), a safe `protocol` fact map, `inputState`, `input`, `outputState`, and
`output`. Direction states use the normalized completeness vocabulary. Each
field carries name, type, nullable requiredness, cardinality, optional
description and format, source group, declared enum values and a bounded
structure projection. `required: null` means the admitted evidence did not
establish requiredness; clients must not render it as optional. OpenAPI source
groups distinguish parameters, request bodies and response status/media
alternatives. Source descriptions are admitted only through the exact
publication and source revision proof. Native operation names and descriptions
come from the published graph when asserted. No endpoint location, credentials,
authorization headers, full source document or raw graph is returned.

Both routes use the existing `ProviderRegistry.projectDetail` capture, budget,
final authorization and publication recheck. They create no persistent index or
catalog. A response exceeding the established bound fails atomically.
