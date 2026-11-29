# ADR 0002: Controlled offline SPARQL queries over ontology snapshots

Status: Accepted and implemented

Date: 2026-11-27

## Context

ADR 0001 established transactional in-memory family named graphs and a private
Dataset owned by KnowledgeGraph. Consumers now need SPARQL without receiving a
mutable Dataset or transaction-dependent iterators. Ontology loading and source
classification already work offline and must not be repeated for querying.

Jena ARQ 5.5.0 is already a module dependency. Its parser, algebra, optimizer and
execution machinery implement SPARQL; implementing replacements would add risk
and duplicate mature functionality.

## Alternatives

| Approach | Benefits | Problems |
| --- | --- | --- |
| Expose Dataset to callers | Small implementation; all ARQ features | Bypasses graph ownership, mutation protection and offline policy |
| Copy models for each query | Straightforward detachment | Repeated large copies, lost graph identity or additional reconstruction work |
| Controlled native ARQ execution | Native language support; shared graph storage; explicit policy and limits | Requires validation, scoped views and careful lifecycle management |

## Decision

Introduce `SparqlQueryEngine` as a borrowed-snapshot facade. Its two `execute`
overloads return a sealed `QueryResult`: immutable SELECT bindings, an immutable
ASK value, or an independently owned mutable RDF result. Native immutable Jena
Nodes represent RDF terms; an absent row key means an unbound variable. Variable
and row ordering, duplicate rows, lexical forms and blank node identity are retained.

`KnowledgeGraph.executeQuery` is the narrow graph integration point. It exposes
neither a Dataset nor a callback receiving one. A package-private `SparqlExecution`
implementation lives inside the graph boundary. Existing `readGraph` and
`readUnion` APIs share the same private lifecycle/transaction method with queries.
No loader, catalog, resolver, source configuration or ontology is changed.

Parsing and policy validation precede transaction acquisition. Each successful
validation enters one READ transaction under the existing lifecycle read lock.
QueryExec closes before the transaction ends. All returned data is consumed or
detached before the lock is released. Concurrent readers remain supported;
same-thread nested reads and reads after close retain the existing rejection
behavior. Closing the graph waits for active queries on other threads. The query
engine does not own the KnowledgeGraph and has no close operation.

## Scope and RDF semantics

| Scope | Default graph | Visible named graphs |
| --- | --- | --- |
| ONTOLOGY_UNION, the default | Distinct union of all configured families | All configured families |
| NAMED_GRAPH | Selected family graph | Only that family |
| SELECTED_GRAPHS | Distinct union of explicitly selected families | Only selected families |
| DATASET | Snapshot's original default graph, currently empty | All configured families |

Scope values validate absolute exact identifiers, reject reserved ARQ graph names,
duplicates and invalid selection shapes. Unknown configured names fail explicitly.
There is no fallback. The same API automatically accommodates additional configured
families; production query logic contains no family or financial concept names.

Jena `GraphUnionRead` supplies native RDF set union semantics. A short-lived
`DatasetGraphMapLink` links only authorized graph references, wrapped in
`DatasetGraphReadOnly`. This is a dataset *view*, not duplicate RDF storage.
It is not closed because its graphs are borrowed. QueryExec does not own that
dataset. The references become unreachable after execution; KnowledgeGraph alone
closes the backing dataset. Blank nodes retain their existing document-scoped
identities. Duplicate triples collapse in a union but remain distinguishable
through GRAPH membership. Even ARQ's special union graph sees only scoped links.

## Offline execution policy

The native SPARQL 1.1 query parser accepts SELECT, ASK, CONSTRUCT and DESCRIBE.
On a query parse failure, the native Update parser can identify valid but unsupported
updates without executing them. Query-level FROM and FROM NAMED are rejected,
including file URLs. Query URI constants and BASE declarations do not themselves
load resources.

The unoptimized native algebra and its expressions are visited before evaluation.
All SERVICE forms are rejected, including SILENT, variable endpoints, subqueries
and EXISTS patterns. ORDER BY, GROUP BY and aggregate arguments are visited
explicitly: Jena 5.5.0's general Walker does not itself visit all these expressions.
Policy tests cover these positions and short-circuited expressions. Comments and
string literals are never classified using keyword matching.

Standard SPARQL built-ins and native XSD casts are supported. Arbitrary IRI
extension functions and custom aggregates are rejected. Per-query function
registries contain only Jena-provided XSD casts, loaded independently of the global
registry. Validation uses `isRegistered`, avoiding FunctionRegistry's dynamic
Java-class-loading fallback. Property function execution is disabled: a property
IRI remains an ordinary RDF predicate, never a procedure. Service executors are
empty and `ARQ.httpServiceAllowed` is false as defense in depth. Context overrides
are local; global ARQ settings are not changed. Execution-plan logging is disabled
locally and engine logs contain form, scope kind and duration, not query text or
bindings. Preserved native exception causes may contain parser diagnostic text;
applications should not indiscriminately log causes containing sensitive input.

DESCRIBE uses ARQ's native blank-node closure composition. Jena 5.5.0 obtains
DESCRIBE handlers from a global registry, ignoring local handler registries.
Execution therefore rejects any registry other than the single native
`DescribeBNodeClosureFactory`. It does not replace or mutate the global registry.
This prevents query execution from opting into arbitrary configured handlers.

The host JVM, installed Jena implementation, datatype registrations and global
query engine/optimizer extensions remain trusted. Concurrent malicious Java code
could change global registries after validation, access files or alter execution
internals directly. This is **not** a sandbox for arbitrary Java extensions, an
operating-system security boundary or a multi-tenant authorization system.
Embedding applications must not install untrusted ARQ extensions. The policy is
independent of future caller authentication and authorization.

## Limits, ownership and failure policy

Defaults are 30 seconds overall execution time, 10,000 SELECT rows, 100,000 distinct
RDF result triples and 65,536 UTF-16 input code units. Options are immutable and
positive. Input size is checked before parsing; timeout starts after acquiring
the READ transaction and excludes parse time and lifecycle lock waiting.

The native QueryExec overall timeout covers lazy ARQ consumption, not just the
first result. A monotonic deadline additionally checks SELECT consumption and RDF
insertion, including DESCRIBE's post-query phase. Budget excess is an exception,
never silent truncation. SELECT reads incrementally and detects the next row
beyond the configured maximum without retaining it. A query's own LIMIT remains
unchanged. CONSTRUCT and DESCRIBE write through a bounded destination graph;
duplicate triples do not consume another triple slot.

`describeTriples()` is deliberately not used: Jena 5.5.0 materializes the entire
description internally before returning its iterator. Supplying a bounded graph
to native `describe(Graph)` enforces the output budget during insertion. Native
DESCRIBE may still retain a set of resources to describe, and query operators may
retain intermediate bindings. No claim is made that result limits bound every
intermediate computation. Native description composition is implementation-dependent.

The local spill threshold is `Long.MAX_VALUE`, the in-memory effective setting
accepted by DISTINCT and sorting in 5.5.0; a negative threshold fails in DISTINCT
despite older comments describing it as the no-spill setting. This is not a heap
quota. Timeouts are cooperative, cannot interrupt every Java operation instantly
and are not hard CPU/memory quotas. Parsing depth and adversarial regex workloads
are not separately sandboxed in this increment.

SELECT/ASK results need no cleanup. RDF result Models are mutable detached graphs,
owned by their caller; closing `RdfQueryResult` closes its Model. Errors close
partial result models and query execution resources. Failure categories in
`SparqlQueryException.Reason` distinguish syntax, unsupported operation, prohibited
operation, scope, timeout, limit and execution failure. Native causes are retained.
Closed snapshots continue to throw `IllegalStateException`. Failed queries return
no partial result and have no success-statistics object.

Statistics separate parsing/policy time from combined planning, execution and
materialization time. ARQ interleaves execution and consumption, so separate
execution/materialization numbers would imply precision not actually measured.

## Consequences and verification

The implementation uses no additional dependencies, global singleton, duplicate
persistent Dataset, materialized permanent union, query cache or ontology reload.
Generic union views incur query-time duplicate suppression and allocation;
selected graph queries can reduce that work. Small-result limits do not make an
expensive query cheap. Informal real-source measurements and examples are recorded
in [the Step 6 report](../sparql-query-engine.md).

Tests cover standard forms/features, term identity, scope escape attempts,
read isolation, native cancellation, deterministic deadlines, partial-model cleanup,
extension overrides, result budgets, concurrency and the complete offline source
baseline. A rejecting ProxySelector detects JDK network attempts in the integration
test; this is an observation of the tested paths, not proof of JVM-wide isolation.

Relevant APIs were checked against the **5.5.0 source JAR**, particularly
`QueryExecDataset`, `QueryExecDatasetBuilder`, `WalkerVisitor`, `GraphUnionRead`,
`DatasetGraphMapLink`, `DescribeHandlerRegistry` and `FunctionRegistry`.
See also the official [ARQ documentation](https://jena.apache.org/documentation/query/).

No Concept Explorer, reasoning, update, HTTP service, bank-instance management or
other subsequent semantic-engine component is introduced.
