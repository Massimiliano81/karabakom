# ADR 0003: Scoped exploration of asserted ontology knowledge

Status: Accepted and implemented

Date: 2026-11-27

## Context

Applications need to discover and navigate named ontology resources without
writing SPARQL. ADR 0001 established family-level named graphs and immutable
snapshot metadata. ADR 0002 established controlled offline ARQ execution and
detached results. Exploration must reuse both boundaries and remain independent
of the source families, including future BIAN representations and registry assets.

The snapshot preserves graph provenance per family and document metadata in an
index. It does not preserve a mapping from each aggregated triple to its document.
Annotations, resource categories and hierarchy declarations are RDF statements;
their interpretation must not introduce an implicit OWL reasoner.

## Alternatives

| Approach | Benefits | Costs and limitations |
| --- | --- | --- |
| Require all clients to write SPARQL | No additional API | Repeated query construction, presentation and budget handling in every client |
| Read the private Dataset directly | Low-level flexibility | Bypasses the established scope, transaction and offline policy boundary |
| Persistent concept/search index | Potentially faster lexical lookup | Duplicate knowledge, lifecycle synchronization, new dependencies and indexing policy |
| Bounded high-level queries through SparqlQueryEngine | Reuses native execution, isolated scopes and detached RDF terms | Several bounded queries for metadata and traversal; lexical scans can be expensive |

## Decision

Introduce `ConceptExplorer`, borrowing a `SparqlQueryEngine`. It performs no query
at construction, owns no model or dataset, and has no persistent cache. All RDF
access uses the existing query engine. Two backward-compatible query-engine
accessors expose only existing immutable family descriptors and the document index
from the same snapshot. No Dataset, Model or transaction-dependent iterator is exposed.

### Resource classification and presentation

Classifications are nonexclusive and based on asserted `rdf:type` values.
`CLASS_MEMBER` means an asserted type that is itself explicitly an OWL/RDFS class,
or `owl:Thing`. This differs from explicit `owl:NamedIndividual`; the two may
coexist. An unrecognized or undeclared type does not justify a namespace-based
guess. `OTHER` records the absence of recognized classifications.

Lookup recognizes named subjects, predicates and objects. Listing and lexical
search enumerate described named subjects. Reference-only resources can therefore
be known to lookup without appearing in search. Blank nodes retain Jena Node
identity and are never promoted to named concepts.

`AnnotationVocabulary` maps standard or application-provided predicates to
presentation/search roles. Additional explicitly declared annotation properties
remain in the descriptor's predicate-keyed metadata. Original RDF Nodes preserve
lexical form, datatype and language. Preferred label selection is a presentation
decision: for each requested language, exact then compatible range; configured
default language; untagged literal; other language; local-name/full-IRI fallback.
Predicate precedence and RDF-term ordering make ties deterministic. There is no
translation, label assertion or semantic confidence score.

### Search and safe query construction

Lexical search uses native SPARQL string operations. It ranks exact IRI matches,
exact labels/local names, prefixes, substrings, alternative labels, then
definitions/descriptions. Minimum rank is grouped by IRI before pagination; ties
sort by IRI. Language preference affects display selection, not eligibility of
foreign-language matches. Exact IRI matching remains case-sensitive.

All caller terms are validated absolute IRIs or literal data serialized by Jena
`NodeFmtLib.strNT`. Templates, predicate sets and integer limits are engine-owned;
no arbitrary SPARQL fragments are accepted. User text is never a regular
expression. The one local-name extraction expression is a fixed engine pattern.
Generated queries still pass the query engine's complete offline validation.

### Hierarchies, properties and relationships

Hierarchies use breadth-first traversal of direct named `rdfs:subClassOf` edges,
with sorted frontiers and VALUES batches of 100 resources. Depth is shortest
asserted-edge distance. A visited set includes the origin, excludes returned
self-references and prevents cycles or duplicate paths from causing repeated work.
A final frontier probe distinguishes exhausted closure from a depth stop.

Direct edges and graph reachability are exposed separately. Neither implies
logical OWL subsumption. Anonymous superclass expressions are excluded from named
hierarchies and remain available as Node objects in generic relationship results.
Equivalence, disjointness and identity predicates retain their own identities;
incoming and outgoing declarations are inspected without computing closure.

Property structure includes asserted domains, ranges, sub/superproperty links,
equivalence, inverse links and characteristics. Class-property discovery reports
direct domain versus reachable-superclass domain evidence. Multiple domains remain
multiple assertions, not alternatives or validation rules. If superclass discovery
cannot exhaust its bounded closure, property discovery fails explicitly. Specialized
restriction parsing is deferred: anonymous expressions are opaque references and
are not silently counted as named domain declarations.

### Scope, provenance and pagination

Every internal query receives the same `QueryScope`, including enrichment and
provenance. Normal DATASET scope has an empty default graph: ordinary discovery
returns no concepts, while explicitly graph-based provenance can still report
authorized memberships. There is no fallback to ontology union.

Provenance distinguishes type declarations, annotations, other subject statements
and references. Annotation declarations can come from another authorized family;
an unauthorized declaration cannot affect classification. A graph referencing a
resource is not asserted to define it. Ontology header results reuse document-index
entries only for recorded ontology identities in visible families. No exact
document-level triple provenance is reconstructed from namespaces.

Pages request one sentinel row after a deterministic order and report `hasMore`,
without a total count. Hierarchy page continuation and closure completeness are
separate. Scope is a logical visibility boundary, not application authorization.

### Limits, transactions and ownership

Defaults: page 50 (maximum 500), text 1,024 UTF-16 code units, hierarchy depth 10
(maximum 50), 10,000 visited resources including origin, 10,000 discovered results,
128 queries and 50,000 cumulative rows per operation. Native QueryOptions retain
their own limits. One overall cooperative deadline covers the operation. Each
execution receives the remaining time at dispatch, and post-query checks account
for parsing, transaction waits and materialization. A deadline can overshoot while
a native query or Java processing is in progress; it is not a hard CPU quota.

Native query limits are never silently enlarged. Pagination sentinels and metadata
enrichment also consume row budgets; an otherwise small page can fail if its
annotations exceed the caller's limits. Resource/query/row exhaustion fails rather
than returning a falsely complete result. Only the explicit hierarchy depth stop
returns a result marked incomplete.

Each query owns its existing READ transaction and closes its SELECT result.
Multiple queries observe the same immutable-after-build snapshot without nesting
transactions. Concurrent operations use independent budgets. The caller must keep
the KnowledgeGraph open; closure between internal queries causes a failure, not a
partial result. All explorer records remain usable after graph closure.

## Consequences

No dependencies, ontology changes, persistent graph copies, index or network
capabilities are introduced. The API can explore an added family without production
Java changes, subject to declarative annotation choices where useful.

Lexical scans and ARQ grouping/sorting may inspect far more triples than a page
returns. Offset pagination can be expensive. Batched metadata avoids per-resource
queries, but high-annotation pages can exceed native row limits. Hierarchy resource
budgets do not bound intermediate ARQ joins. Long VALUES lists in superclass-domain
discovery can hit the existing query-length limit explicitly. These limitations
are preferable to silently weakening limits or introducing a second search engine.

There is no reasoning, complete OWL restriction parser, equivalence closure,
subclass-expanded individual mode, exact document-level triple provenance, public
blank-node navigation identifier, REST/MCP service or future registry/matcher layer.
The host JVM and ARQ implementation remain trusted as documented in ADR 0002.

## Verification

Synthetic tests cover categories, lexical ranking, multilingual values, pagination,
injection attempts, multiple scopes, property evidence, cycles, wide/deep graphs,
budget failures, detached results and concurrent reads. Real-data integration uses
the complete existing snapshot and verifies source-specific facts without changing
third-party resources. Detailed executed results and indicative measurements are
recorded in [Concept Explorer](../concept-explorer.md).
