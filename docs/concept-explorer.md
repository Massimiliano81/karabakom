# Concept Explorer — Step 7

## Implementation boundary

`org.karabakom.engine.explorer.ConceptExplorer` provides high-level, read-only
exploration over the existing `SparqlQueryEngine`. It does not load ontologies,
own the graph, expose Dataset access, create a search index or perform inference.
Its constructor performs no RDF query. All results are immutable detached records
with native Jena Nodes, safe to retain after the source graph closes.

The caller owns both the KnowledgeGraph and its query engine. Explorer instances
need no close operation. Concurrent reads are supported through independent
operation budgets and the graph's existing READ transaction/lifecycle protection.
If graph closure interrupts a multi-query operation, the call fails; no partial
result is returned. No dependencies or third-party resources changed.

See [ADR 0003](adr/0003-scoped-concept-exploration.md) for decisions and alternatives.

## Files and responsibilities

New production files under `libraries/karabakom-engine/src/main/java/org/karabakom/engine/`:

| File | Responsibility |
| --- | --- |
| `explorer/ConceptExplorer.java` | Safe query generation, batched metadata, lexical selection, bounded BFS and operation budgets |
| `explorer/ExplorerTerms.java` | Package-private standard vocabulary and Jena RDF-term serialization |
| `explorer/AnnotationVocabulary.java` | Immutable configurable annotation roles and default language |
| `explorer/ConceptDescriptor.java` | Resource identity, display choice, original annotations, types, categories and graph membership |
| `explorer/ConceptType.java` | Nonexclusive asserted resource classifications |
| `explorer/ExplorerOptions.java` | Scope, language preferences, native budgets and cumulative operation budgets |
| `explorer/ConceptSearchOptions.java` | Search fields, categories, deprecated-resource selection and pagination |
| `explorer/PageRequest.java` | Validated size/offset |
| `explorer/ExplorerPage.java` | Immutable page and continuation flag |
| `explorer/HierarchyOptions.java` | Depth, visited-resource and discovered-result bounds |
| `explorer/HierarchyResult.java` | Shortest-path entries, page and explicit closure-completeness flag |
| `explorer/ConceptRelationship.java` | Asserted subject/predicate/object, relative direction and optional family membership |
| `explorer/PropertyDescriptor.java` | Asserted property structure, including anonymous domain/range references |
| `explorer/PropertyMatch.java` | Direct-domain or superclass-domain discovery evidence |
| `explorer/ConceptProvenance.java` | Existing family descriptor and distinct occurrence roles |
| `explorer/OntologyDescriptor.java` | Ontology header, imports, versions and existing document-index entries |
| `exception/ConceptExplorerException.java` | Operation deadline/query/row/traversal budget failures |

Modified: `query/SparqlQueryEngine.java` adds only these immutable metadata accessors:

```java
List<GraphDescriptor> graphs();
OntologyDocumentIndex documents();
```

They return metadata from the same snapshot used for queries, avoiding mismatched
graph/index arguments. Existing execution signatures and behavior are unchanged.
The working tree's preexisting Step 6 changes are preserved. OntologyLoader,
KnowledgeGraph, resolver, catalog, parser and Maven configuration received no Step 7 changes.

New tests:

- `src/test/java/org/karabakom/engine/explorer/ConceptExplorerTest.java`
- `src/test/java/org/karabakom/engine/explorer/ConceptExplorerIntegrationTest.java`
- `src/test/java/org/karabakom/engine/graph/ExplorerTestGraph.java` (fixture factory)

New documentation: this file and `docs/adr/0003-scoped-concept-exploration.md`.
All new Java files start with `// SPDX-License-Identifier: Apache-2.0`.

## Public API

The complete explicit-option operation signatures are:

```java
ConceptExplorer(SparqlQueryEngine engine);
ConceptExplorer(SparqlQueryEngine engine, AnnotationVocabulary vocabulary);

Optional<ConceptDescriptor> findConcept(String iri, ExplorerOptions options);
ExplorerPage<ConceptDescriptor> search(String text, ConceptSearchOptions search, ExplorerOptions options);
ExplorerPage<ConceptDescriptor> listConcepts(Set<ConceptType> types, boolean includeDeprecated,
    PageRequest page, ExplorerOptions options);
ExplorerPage<Node> getTypes(String iri, PageRequest page, ExplorerOptions options);
ExplorerPage<String> getSuperClasses(String iri, PageRequest page, ExplorerOptions options);
ExplorerPage<String> getSubClasses(String iri, PageRequest page, ExplorerOptions options);
HierarchyResult getAncestors(String iri, HierarchyOptions hierarchy, ExplorerOptions options);
HierarchyResult getDescendants(String iri, HierarchyOptions hierarchy, ExplorerOptions options);

ExplorerPage<ConceptRelationship> getRelationships(String iri,
    ConceptRelationship.Direction direction, Optional<String> predicateIri,
    Optional<String> neighborTypeIri, boolean includeGraphs, PageRequest page, ExplorerOptions options);
ExplorerPage<ConceptRelationship> getEquivalentConcepts(String iri, PageRequest page, ExplorerOptions options);
ExplorerPage<ConceptRelationship> getDisjointConcepts(String iri, PageRequest page, ExplorerOptions options);
ExplorerPage<ConceptDescriptor> getIndividuals(String classIri, PageRequest page, ExplorerOptions options);
ExplorerPage<PropertyMatch> getProperties(String classIri, boolean includeSuperclasses,
    HierarchyOptions hierarchy, PageRequest page, ExplorerOptions options);
Optional<PropertyDescriptor> describeProperty(String iri, ExplorerOptions options);
List<ConceptProvenance> getProvenance(String iri, ExplorerOptions options);
ExplorerPage<OntologyDescriptor> getOntologies(PageRequest page, ExplorerOptions options);
```

Default overloads exist for `findConcept(String)`, `search(String)`,
`listConcepts()`, `getTypes(String)`, `getSuperClasses(String)`, `getSubClasses(String)`,
`getAncestors(String)`, `getDescendants(String)`, `getRelationships(String)`
(outgoing union statements), `getIndividuals(String)`, `getProperties(String)`
(direct domain only), `describeProperty(String)`, `getProvenance(String)` and
`getOntologies()`. Default scope is `QueryScope.ontologyUnion()`.

Options are immutable records with canonical constructors:

```java
PageRequest(int size, int offset);
ExplorerOptions(QueryScope scope, List<String> languages, QueryOptions queryOptions,
    int maxQueries, int maxRows);
ConceptSearchOptions(Set<ConceptSearchOptions.Field> fields, Set<ConceptType> types,
    boolean includeDeprecated, PageRequest page);
HierarchyOptions(int maxDepth, int maxVisited, int maxResults, PageRequest page);
AnnotationVocabulary(Map<AnnotationVocabulary.Role, List<String>> predicates, String defaultLanguage);
```

Each supplies `defaults()`. `ExplorerOptions` also has `withScope(QueryScope)` and
`withLanguages(List<String>)`; `AnnotationVocabulary.with(Role, List<String>)`
replaces one role's predicate list. Results expose their documented record
accessors; `ConceptDescriptor.values(Role)` returns role-grouped original Nodes.

Result record shapes (each collection is defensively copied):

```java
ExplorerPage<T>(List<T> items, int offset, boolean hasMore);
ConceptDescriptor(String iri, String localName, String displayLabel, Optional<Node> preferredLabel,
    Map<AnnotationVocabulary.Role, List<Node>> annotations, Map<String, List<Node>> metadata,
    List<Node> types, Set<ConceptType> classifications, boolean deprecated, List<String> graphIris);
HierarchyResult(ExplorerPage<HierarchyResult.Entry> page, boolean completeClosure, int visitedCount);
HierarchyResult.Entry(String iri, int depth);
ConceptRelationship(Node subject, Node predicate, Node object,
    ConceptRelationship.Direction direction, Optional<String> graphIri);
PropertyDescriptor(ConceptDescriptor concept, List<Node> domains, List<Node> ranges,
    List<Node> superProperties, List<Node> subProperties, List<Node> equivalentProperties,
    List<Node> inverseProperties, List<Node> characteristics);
PropertyMatch(String propertyIri, String domainIri, PropertyMatch.Origin origin);
ConceptProvenance(GraphDescriptor graph, Set<ConceptProvenance.Role> roles);
OntologyDescriptor(ConceptDescriptor concept, List<Node> versionIris,
    List<Node> imports, List<OntologyDocumentIndex.Entry> documents);
```

## Resource and annotation semantics

Recognized categories are `OWL_CLASS`, `RDFS_CLASS`, `RDF_PROPERTY`,
`OBJECT_PROPERTY`, `DATATYPE_PROPERTY`, `ANNOTATION_PROPERTY`, `NAMED_INDIVIDUAL`,
`CLASS_MEMBER`, `ONTOLOGY`, `SKOS_CONCEPT`, `CONCEPT_SCHEME`, `DATATYPE` and `OTHER`.
Multiple categories are retained. CLASS_MEMBER requires an asserted type which is
explicitly a class in the selected view, or owl:Thing. It does not require
owl:NamedIndividual. Membership in an undeclared type is retained in `types()`
but does not fabricate a category. Category filtering matches any selected category.

Lookup recognizes IRI occurrences as subject, predicate or object. Search/listing
enumerate named subjects with statements. A known reference-only IRI returns a
descriptor without invented labels/types; an absent IRI returns Optional.empty.
Blank nodes stay anonymous Node references and do not appear as named concepts.

Standard roles cover rdfs:label/comment/isDefinedBy/seeAlso, skos:prefLabel,
altLabel/hiddenLabel/definition, dcterms:title/description/abstract/isReplacedBy,
and owl:deprecated. Deprecation requires an RDF boolean true value, not a guessed
string. Ill-typed boolean literals remain unchanged annotation Nodes and do not
establish deprecation. Arbitrary predicates explicitly typed owl:AnnotationProperty are retained
in `metadata()`; configured roles can add predicates even without that declaration.

Display-label fallback, in order: each caller-preferred language's exact match then
compatible range; configured default language; language-neutral literal; other
language; IRI local name (suffix after last slash/hash/colon); full IRI when the
suffix is empty. Predicate order precedes RDF-term tie breakers within a language
rank. Original annotations are never translated, normalized or discarded.

Actual resources also use OMG Commons `synonym` and `explanatoryNote`. These are
configured by the integration test/application, not hardcoded in the engine:

```java
var base = AnnotationVocabulary.defaults();
var aliases = new ArrayList<>(base.predicates().get(AnnotationVocabulary.Role.ALTERNATIVE_LABEL));
aliases.add("https://www.omg.org/spec/Commons/AnnotationVocabulary/synonym");
var vocabulary = base.with(AnnotationVocabulary.Role.ALTERNATIVE_LABEL, aliases);
var explorer = new ConceptExplorer(queryEngine, vocabulary);
```

## Search, paging and scopes

Search fields: exact complete IRI, local name, primary labels, alternative labels,
definitions and descriptions. Text uses case-insensitive SPARQL string comparisons;
exact complete IRI comparison is case-sensitive. Ranking is minimum of: 0 exact
IRI, 1 exact primary label/local name, 2 prefix, 3 substring, 4 alternative label,
5 definition/description. It is lexical ordering, not semantic similarity.
Grouping by IRI occurs before paging, and equal ranks sort by IRI. Search is
across all annotation languages; requested languages select the display value.

Pagination defaults to 50 items and permits 1..500 with a nonnegative offset.
One extra row detects `hasMore`; total counts are not computed. Metadata for the
selected page is fetched in batches of 100 without OPTIONAL Cartesian products.
Search text is limited to 1,024 UTF-16 units. Blank or oversized text is rejected.

Pass `ExplorerOptions.defaults().withScope(QueryScope.semanticUnion())` to explore assertions alongside ontology definitions. See the [semantic exploration examples](bian-semantic-exploration.md). Every internal query uses the same QueryScope. NAMED_GRAPH and SELECTED_GRAPHS
restrict both RDF selection and enrichment/provenance. DATASET retains its normal
empty default graph, so ordinary discovery is empty while graph-based provenance
can inspect the authorized named graphs. Unknown graphs propagate the existing
SPARQL scope error. Referenced IRIs in an authorized graph remain visible as
references; their unauthorized labels or declarations do not become visible.

## Hierarchy, properties and relationships

Direct named rdfs:subClassOf queries exclude self-edges and anonymous expressions.
Ancestor/descendant traversal uses a sorted breadth-first frontier, VALUES batches
of 100 and a visited set containing the origin. Depth is the shortest discovered
asserted path. Multiple inheritance, cycles and repeated paths do not duplicate
results. Results sort by depth then IRI. A boundary probe reports whether there
are further unvisited nodes beyond the depth bound.

`HierarchyResult.completeClosure()` is independent of `page().hasMore()`.
Depth exhaustion can produce an explicitly incomplete result. Visited/discovered
resource budget exhaustion throws. Defaults are depth 10 (maximum allowed 50),
10,000 visited nodes including root and 10,000 discovered result nodes before paging.

Property descriptions preserve all declared domains/ranges, including blank Node
references; super/subproperties, incoming/outgoing equivalent and inverse links;
and all seven standard OWL property characteristics when explicitly declared.
Class-property discovery returns direct-domain or reachable-superclass-domain
evidence, with no exclusive applicability or SHACL interpretation. Multiple domains
are not alternatives. Incomplete bounded ancestor closure fails expanded discovery.

Specialized OWL restriction interpretation is deferred. Generic relationship
results preserve anonymous restrictions and expressions as object Nodes; named
hierarchy results exclude them. There is no public persistent blank-node identifier
or general expression parser, and restrictions are not counted as domain matches.
Consumers needing arbitrary structural SPARQL can still use the existing query API.

Generic relationship operations support incoming/outgoing/both directions, exact
predicate selection, asserted neighboring-type filtering, literals, anonymous
objects and optional family graph membership. Without graph membership, union
triples are distinct; with membership, one result per quad is preserved. Self-edges
are emitted once with OUTGOING orientation. Equivalence/disjointness operations
preserve their predicates, include either direction and do not calculate closure.

Individuals are named subjects with direct asserted rdf:type membership. There
is no implicit subclass expansion. Descriptors, relationships and type queries work
for ontology reference individuals exactly as for other named resources.

## Provenance and ontology discovery

`getProvenance` separates TYPE_DECLARATION, ANNOTATION, OTHER_SUBJECT_STATEMENT and
REFERENCE. Roles can overlap. Annotation declarations are checked only within
authorized graphs. A predicate occurrence is a reference; it is not evidence that
the graph supplies a declaration. Descriptor graph membership includes all occurrence
roles, not just definitions.

Ontology discovery queries explicit owl:Ontology headers, versionIRI and imports,
then associates existing document-index entries by recorded ontology identity and
visible family. Source versions, paths, catalog provenance, syntax, base IRI,
checksums when available and loader imports remain accessible through those entries.
No namespace matching or new provenance repository is introduced. Family-level
triple provenance cannot identify which original document contributed a triple.

## Execution safety and errors

IRIs are validated as absolute without normalization or network access. Native
Jena [NodeFmtLib.strNT](https://jena.apache.org/documentation/javadoc/arq/org.apache.jena.arq/org/apache/jena/riot/out/NodeFmtLib.html)
serializes terms into fixed templates. Literal quotes, backslashes, Unicode and
newlines cannot become SPARQL syntax. No user regex or SPARQL fragment is accepted.
All generated text passes the existing query parser and offline policy, including
SERVICE, FROM, file access and extension restrictions.

Native QueryOptions remain in force, including input length and SELECT limits.
ExplorerOptions defaults to 128 executions and 50,000 cumulative returned rows per
operation. Its QueryOptions timeout is the overall cooperative deadline (30 seconds
by default). Remaining time is passed at each dispatch, checked after queries and
during traversal/enrichment. Parsing, lock waits and local work count toward the
deadline, though they cannot all be preempted at the exact boundary.

Invalid IRIs/options produce IllegalArgumentException (null required record
components follow Objects.requireNonNull conventions). Missing resources use
Optional.empty; empty pages mean legitimate absence. Query errors preserve the
original SparqlQueryException and its cause, and closed graphs preserve
IllegalStateException. ConceptExplorerException distinguishes DEADLINE, QUERY_LIMIT,
ROW_LIMIT and TRAVERSAL_LIMIT. A native materialization limit can be the first
failure encountered when the remaining cumulative row budget is smaller than the
query result. No failure is converted into an empty or silently truncated result.

All queries use SELECT and close their results. There is no explorer-owned Model
to close. No full query text, search inputs or result values are logged by production
exploration code; hierarchy completion logs only the visited count at DEBUG.

## Verified real-resource examples

Given an already built `KnowledgeGraph graph`:

```java
var query = new SparqlQueryEngine(graph);
var explorer = new ConceptExplorer(query);
String people = "https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/";
String personIri = people + "Person";
var person = explorer.findConcept(personIri).orElseThrow();
String label = person.displayLabel();                         // person
var definitions = person.values(AnnotationVocabulary.Role.DEFINITION);
var parents = explorer.getSuperClasses(personIri);             // OMG Commons Party
var children = explorer.getSubClasses(personIri);              // five named direct subclasses
var citizenship = explorer.describeProperty(people + "hasCitizenship").orElseThrow();
var properties = explorer.getProperties(personIri);            // eight direct-domain matches
var provenance = explorer.getProvenance(personIri);            // FIBO family, distinct occurrence roles
```

The definition is `individual human being, with consciousness of self`. The direct
named parent is `https://www.omg.org/spec/Commons/PartiesAndSituations/Party`.
The five direct named children are:

- `https://spec.edmcouncil.org/fibo/ontology/BE/LegalEntities/LegalPersons/LegallyCompetentNaturalPerson`
- `https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Adult`
- `https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/LegalWorkingAgePerson`
- `https://spec.edmcouncil.org/fibo/ontology/FND/AgentsAndPeople/People/Minor`
- `https://spec.edmcouncil.org/fibo/ontology/IND/EconomicIndicators/EconomicIndicators/InstitutionalPerson`

```java
String italyIri = "https://www.omg.org/spec/LCC/Countries/ISO3166-1-CountryCodes/Italy";
var italian = ExplorerOptions.defaults().withLanguages(List.of("it"));
var italy = explorer.findConcept(italyIri, italian).orElseThrow();
// displayLabel: Italia (l'); preferredLabel preserves @it
// definition: the country of Italy
var countries = explorer.getIndividuals(
    "https://www.omg.org/spec/LCC/Countries/CountryRepresentation/Country",
    new PageRequest(500, 0), ExplorerOptions.defaults());       // 252 asserted named members

var classes = new ConceptSearchOptions(Set.of(ConceptSearchOptions.Field.LABEL),
    Set.of(ConceptType.OWL_CLASS), true, PageRequest.defaults());
var financial = explorer.search("financial institution", classes, ExplorerOptions.defaults());
var ancestors = explorer.getAncestors(financial.items().getFirst().iri());
// First result is .../FBC/FunctionalEntities/FinancialServicesEntities/FinancialInstitution.
// Seven ancestors, maximum shortest distance four; closure is complete.
```

The financial ancestor path begins at
`https://spec.edmcouncil.org/fibo/ontology/FBC/ProductsAndServices/FinancialProductsAndServices/FinancialServiceProvider`
(depth 1), crosses OMG `Organizations/ServiceProvider` (depth 2) and reaches
`https://www.omg.org/spec/Commons/RolesAndCompositions/Role` (depth 4).

```java
String fiboGraph = query.graphs().stream().filter(g -> g.familyId().equals("fibo"))
    .findFirst().orElseThrow().graphIri(); // application configuration, not production explorer logic
var scoped = ExplorerOptions.defaults().withScope(QueryScope.namedGraph(fiboGraph));
var headers = explorer.getOntologies(new PageRequest(500, 0), scoped); // 156
var party = explorer.findConcept(
    "https://www.omg.org/spec/Commons/PartiesAndSituations/Party", scoped).orElseThrow();
// FIBO Parties.ttl redeclares Party as owl:Class; its OMG label/definition remain absent here.
var italyReference = explorer.findConcept(italyIri, scoped).orElseThrow();
// FIBO references Italy: known resource, but no LCC types or annotation metadata in this scope.
```

Union ontology discovery returns 187 headers with existing document-index matches.
The People header has its actual 2026Q3 version IRI and 20 declared imports.
All real integration assertions preserve 187 documents, five graphs, 154,663 quads,
154,560 distinct union triples and zero unresolved imports.

## Verification and measurements

Executed from the repository root with the configured Temurin JDK 27:

```text
mvn -pl libraries/karabakom-engine -am clean test
Tests run: 327, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
Total time: 56.811 s
```

All 267 existing tests remain unchanged and pass. New tests comprise 59 synthetic
unit-test invocations (including parameterized cases) and one real-snapshot
integration test: 60 new tests. The test fixture factory contains no test cases.
Both production and test compilation used release 27 without preview features;
no dependency, Maven version setting or ontology source was changed. All 20 new
Java files (17 production, three test/support) passed the SPDX first-line check.
`git diff --check` reported no whitespace errors. The ontology source directory
has no working-tree changes.

The final log is `libraries/karabakom-engine/target/explorer-final.log`; Surefire
XML reports reside alongside it in `target/surefire-reports/`. Build outputs are
temporary and a future Maven clean removes them.

| Executed suite | Tests |
| --- | ---: |
| Existing catalog unit/integration | 88 |
| Existing KnowledgeGraph unit/integration | 21 |
| Existing SPARQL unit/integration | 50 |
| Existing ontology dependency/loader/resolver/resource tests | 108 |
| New ConceptExplorer synthetic tests | 59 |
| New ConceptExplorer real integration | 1 |
| **Total** | **327** |

The real test measured and rechecked 187 loaded documents, five family graphs,
154,663 quads, 154,560 distinct union triples, zero unresolved imports and zero
attempted JDK proxy-mediated network accesses. Existing offline policy tests also
remain passing. No operating-system network sandbox is claimed.

Environment: Windows 11 amd64, Intel Core Ultra 9 275HX, 24 processors reported
to the JVM, Temurin `27.0.1.0.2+1`, no explicit JVM arguments, maximum heap
17,037,262,848 bytes. Dataset loading is excluded. Construction took **1.997 ms**
on its first invocation and performed no queries. For each operation the test
records its first invocation, performs two warm-ups, then takes seven measured
samples; the median is the fourth sorted sample. There is no forced GC or result
cache. Measurements include safe query construction, parsing, all internal
transactions and result detachment. First-per-shape timings are not independent
cold-JVM measurements; previous cases warm common Jena/JVM paths.

| Operation | First ms | Warm median ms | Warm min–max ms | Result size |
| --- | ---: | ---: | ---: | ---: |
| Exact Person IRI lookup | 398.983 | 14.495 | 10.763–16.531 | 1 |
| Label search `person` | 163.093 | 55.727 | 52.296–59.279 | 11 |
| Partial label search `financ` | 95.025 | 85.221 | 75.171–87.476 | 35 |
| Definition search `individual human being` | 19.878 | 21.678 | 20.155–22.750 | 1 |
| Person direct superclasses | 4.342 | 1.026 | 0.506–1.719 | 1 |
| Person direct subclasses | 1.435 | 1.334 | 1.161–2.102 | 5 |
| FinancialInstitution ancestors | 10.165 | 6.890 | 5.711–7.573 | 7 |
| Person direct-domain properties | 4.063 | 1.503 | 0.722–1.858 | 8 |
| Country individuals, first page | 81.757 | 73.197 | 69.309–76.011 | 50 |
| Person outgoing relationships | 6.091 | 1.376 | 0.787–1.828 | 14 |
| Person provenance | 8.264 | 3.466 | 3.271–5.386 | 1 family |
| 16 concurrent lookups, four threads | 26.660 | 19.184 | 18.694–24.820 | 16 |

The label operation uses the normal search semantics: exact labels rank ahead of
partial matches, so `person` returns 11 matching classes, not only the exact match.
Concurrent values are entire batch times, including pool startup and teardown;
they are not individual-query latency. These observations are not rigorous benchmarks
or service-level guarantees. No production benchmarking dependency was introduced.

Live heap before/after all ten calls for representative operations:

| Operation | Before bytes | After bytes |
| --- | ---: | ---: |
| Person lookup | 293,301,728 | 318,467,552 |
| Label search | 318,467,552 | 544,959,968 |
| Partial label search | 544,959,968 | 558,657,440 |
| Country individual page | 642,543,520 | 604,126,528 |
| Concurrent lookup batches | 1,409,432,896 | 1,736,588,608 |

These are JVM live-heap samples affected by allocation and garbage collection,
not retained result sizes, process RSS, allocation totals or peak memory. The
concurrent measurement occurs after additional functional checks, explaining its
higher starting heap. CPU time and per-operation peak memory were not measured.

There is no query-count instrumentation in production. Counts implied by the
executed templates are three queries for a found single descriptor; one selection
plus two per 100-resource metadata batch for search/individual pages; one for direct
hierarchy, direct property discovery, generic relationships or provenance; and one
per 100-resource BFS frontier batch, including the closure probe, for traversal.
The synthetic 120-resource test succeeds under a five-query budget, verifying
batched enrichment and excluding a per-resource query pattern. These structural
counts are not presented as profiler measurements.

## Remaining limitations

- Lexical search scans and sorts native ARQ results; there is no semantic ranking,
  additional search index or persistent concept cache. Large offsets can be expensive.
- Pages bound returned data, not ARQ intermediate work. Annotation-heavy pages,
  long identifiers or large superclass-domain VALUES lists can fail the existing
  row/input-length budgets. Callers may explicitly configure larger finite limits.
- Cooperative timeouts can overshoot and do not provide hard CPU/memory quotas.
- Hierarchies traverse only named asserted subclass edges. No OWL inference,
  restriction interpretation, RDF-list expansion or equivalence closure is performed.
- Individuals use direct asserted class membership only. Reference-only resource
  lookup and subject-only search intentionally have different discovery boundaries.
- Provenance is family-level for statements; document metadata cannot recover
  exact per-document triple origins. Scope remains a visibility mechanism, not
  an authentication/multi-tenancy implementation.
- No Reasoning Engine or other Step 8 functionality is implemented.

## Step 8.4 reasoning integration

The optional facade reuses the asserted explorer for a scoped root descriptor and one batched shortest-path search. Ordinary navigation retains its original query projection and asserted semantics. [Integration contract and acceptance](reasoning-integration.md)
