# ADR 0001: One named graph per ontology family

Status: Accepted and implemented

Date: 2026-11-27

## Context

The offline loader resolves a root ontology and its complete import closure using
local catalogs. The pinned resources contain 187 documents and 154,560 distinct
RDF triples. An aggregate Model preserves RDF semantics but loses document
boundaries when triples merge. The ontology layer needs source-level organization
for future query, exploration and reasoning components without implementing those
components or storing banking instances now.

The closure includes five families: Karabakom Root, FIBO, OMG Commons, OMG MVF and
OMG LCC. LCC contributes eight documents and must not be omitted or silently
assigned to another source. These are application configuration, not engine types.

## Alternatives

| Organization | Advantages | Costs and limitations |
| --- | --- | --- |
| One aggregate graph | Small API and relatively low memory use; direct whole-model operations | No graph-level source separation; provenance must be represented separately |
| Named graph per family | Stable configurable boundaries; a small graph inventory; useful source-level provenance | Cross-family duplicate triples occupy separate quads; document-level triple attribution is unavailable |
| Named graph per document | Exact document graph membership and fine-grained isolation | Hundreds of graphs and larger management surface; aliases and parsing bases complicate identity; more union work |

## Decision

Use `DatasetFactory.createTxnMem()` with one named graph per configured ontology
family and an empty default graph. A `KnowledgeGraphBuilder` creates a private
dataset, performs the entire build in one explicit WRITE transaction, commits it,
ends the transaction, and only then publishes a `KnowledgeGraph`. Failure aborts
and closes the dataset. There are no per-triple transactions, global singletons,
TDB2 stores, inference graphs, instance graphs or public SPARQL APIs.

`sources.json` extends the existing inventory with a required `graphIri` for each
enabled source. Its `id` identifies the family; `version` remains optional.
`location` is either an exact classpath filename or a directory ending in `/`.
`catalogPath` supplies the exact declaring catalog when it differs from
`location + catalog`, as for the root. Existing source and artifact fields retain
their meanings. Consumers of the previous inventory can ignore the added fields;
the new classifier requires explicit graph configuration and never invents it.

Classification requires both physical resource location and exact catalog
provenance. Logical IRI prefixes and the importing ontology do not determine a
family. Missing matches, overlapping matches and reused family/graph identifiers
are errors. Matching is not resolved by configuration order. A future source can
be added with local resources, catalog mappings and a source rule, without engine
code changes. No cross-version equivalence is inferred.

## Loading and blank nodes

`OntologyLoader.load(String)` keeps its public behavior and aggregate result.
The new `loadInto(String, Function<LoadedOntology, Model>)` uses the same iterative
breadth-first traversal. The function selects a caller-owned destination after
document metadata is extracted and before triples are merged. The loader keeps
its parsed temporary model private, standardizes its blank nodes apart, inserts
into the destination, and closes the temporary model immediately. Progressive
loading allocates no aggregate model and does not reread documents for provenance.

The callback does not own temporary parser models. It owns the destination models
and any surrounding transaction; the loader never closes those destinations.
Callback errors preserve the import path and original cause, just like resolution
and parsing errors. The builder supplies family dataset models as destinations.

Deduplication remains by exact requested IRI. Two aliases of one physical file can
have different initial parsing bases and are therefore distinct parsing operations.
Repeated requests and cycles reuse the scheduled document. Blank nodes preserve
their identity inside a document and remain distinct across documents, including
aliases loaded separately. Runtime blank-node labels and snapshot UUIDs are not
deterministic serialization identifiers; traversal order, family names and RDF
semantics are deterministic for fixed input and configuration.

## Read boundary and lifecycle

`KnowledgeGraph` owns the dataset and implements `AutoCloseable`. There is no public
Dataset, Model, Graph or mutable prefix-map accessor. `readGraph` and `readUnion`
run synchronous callbacks inside explicit READ transactions. `OntologyGraphView`
offers only `size`, `contains` and synchronous pattern-based `forEach` operations.
It closes iterators internally and exposes only immutable RDF triples. A callback
can collect detached values, but the view rejects use after the callback or from
another thread. Nested reads on the same snapshot/thread are rejected.

Concurrent readers use independent Jena transactions. A lifecycle read/write lock
allows concurrent reads while making close wait for active readers. Close is
idempotent; new reads after closure fail. Closing from one's own callback fails
instead of deadlocking. Callbacks must not wait for another thread to close the
same graph. Immutable metadata remains readable after closure. Each builder call
produces a separately owned dataset and a unique snapshot UUID and timestamp.

## Union semantics and statistics

The union is explicitly `dataset.asDatasetGraph().getUnionGraph()`, not the default
graph. It is a logical view, not another stored model. Jena eliminates duplicate
triples across family graphs; unrelated document blank nodes are not collapsed.
Union enumeration can allocate transient deduplication state and has a higher cost
than a direct graph scan. Exact counts are calculated during construction. Public
view `size()` reuses those immutable completion counts without rescanning.

The document index retains `LoadedOntology`, family/graph identity and optional
original-byte SHA-256 from the source manifest. Only the 30 OMG artifacts currently
have recorded hashes. These are **manifest-declared** checksums, not a new runtime
hash validation or hashes of reserialized RDF; the dependency integrity tests
verify them against the bundled bytes. No checksum is invented for root or FIBO.

Snapshot statistics distinguish family triple counts, stored named-graph quads
and distinct union triples. Successful snapshots have zero unresolved imports;
there is no partial-success mode. Source versions are retained in descriptors.
Loading duration includes parsing and insertion. Dataset build duration is the
enclosing duration through commit, including loading and statistics; the two
durations must not be summed. An empty loaded family remains in the metadata and
has a readable empty view; Jena need not retain a physical empty graph entry.

## Consequences and performance

Family graphs provide source-level triple provenance; the document index provides
document provenance but cannot identify which document contributed an individual
merged triple. Fine-grained provenance, updates, persistence, migration, banking
instances and inference management are explicitly outside this decision.

Transactional indexes and family partitioning use more CPU and memory than the
previous aggregate Model. Eliminating a second permanent union copy does not make
Dataset storage cheaper than a Model. The indicative measurements and methodology
are recorded in [knowledge-graph-measurements.md](../knowledge-graph-measurements.md).
No benchmark dependencies or performance thresholds are introduced.

## Usage

```java
// resources is the same trusted local class loader used for catalogs and RDF.
OntologySourceClassifier classifier;
try (var input = resources.getResourceAsStream("catalog/sources.json")) {
    classifier = OntologySourceClassifier.fromSources(input);
}
var catalog = new OntologyCatalogLoader(resources).load("catalog/catalog-v001.xml");
var loader = new OntologyLoader(new OntologyResolver(catalog),
        new OntologyResourceLoader(resources));
try (var graph = new KnowledgeGraphBuilder(loader, classifier).build(rootIri)) {
    long count = graph.readUnion(OntologyGraphView::size);
    // Retain detached values or immutable metadata, never the scoped view.
}
```

## Verification

Tests cover classification failures, unknown families, aliases and bases, duplicate
triples, cycles, blank-node separation, explicit default/union behavior, rollback,
temporary-model ownership, concurrent readers, view scope, closure, instance
isolation, original-byte checksum metadata, full local JAR loading, network guards
and RDF isomorphism against the previous aggregate on all 187 real documents.

Jena API references: [transactions](https://jena.apache.org/documentation/txn/transactions_api.html)
and [DatasetGraph union](https://jena.apache.org/documentation/javadoc/arq/org.apache.jena.arq/org/apache/jena/sparql/core/DatasetGraph.html).
The APIs used were also checked directly against the installed Jena 5.5.0 JARs.
