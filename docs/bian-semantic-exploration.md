# BIAN semantic exploration

Use `QueryScope.semanticUnion()` for SPARQL or pass `ExplorerOptions.defaults().withScope(QueryScope.semanticUnion())` to Concept Explorer. KnowledgeGraph filters configured descriptors by role before SparqlExecution links their graphs into the transaction-local ARQ view. Subqueries, explicit GRAPH clauses and graph variables use the same selection. The implementation retains one stored dataset.

| Scope | Default graph | Visible named graphs |
| --- | --- | --- |
| ONTOLOGY_UNION (default) | Distinct ontology union | Six ontology graphs |
| SEMANTIC_UNION | Distinct ontology and assertion union | Six ontology graphs and one assertion graph |
| NAMED_GRAPH | Selected graph | Selected graph |
| SELECTED_GRAPHS | Distinct union of selected graphs | Selected graphs |
| DATASET | Empty | All nine graphs |

The snapshot has 195 ontology documents, six ontology families and three supplementary resources. It stores 164101 quads. The integration suite measured 155134 distinct ontology triples, 155680 distinct semantic triples, 163998 across all nine graphs and 9437 across the four BIAN graphs. The isolated JAR test counts semantic triples and enumerates seven graph names through a subquery. Existing descriptors and scoped COUNT queries suffice for these measurements.

## Exploring the partial edition

ServiceDomain has the English comment "Elemental banking responsibility that can offer business services." Its descriptor has no preferred label or SKOS definition. It explicitly subclasses ArchitecturalElement and is the declared domain of definesRecord. Ontology-only exploration finds the class and zero explicitly asserted members. Semantic exploration finds all 17 members.

```sparql
PREFIX b: <https://example.org/independent-banking/vocab/>
PREFIX owl: <http://www.w3.org/2002/07/owl#>
SELECT ?domain ?name WHERE {
  b:ServiceDomain a owl:Class .
  ?domain a b:ServiceDomain .
  ?record b:describesDomain ?domain ; b:displayName ?name .
} ORDER BY ?domain
```

The first three identifiers under `https://example.org/independent-banking/id/service-domain/` are sd-001 (Legal Advisory), sd-002 (Interactive Help) and sd-003 (Servicing Activity Analysis). Names are recorded on the release records. The sd-003 domain has a definesRecord edge to `snapshot/14.0.0/available-1/sd-003/design/cr-001` under the independent-banking namespace. An AsyncOperation with operationKey `Charge/Created.publish` links through inPublication to an AsyncAPIPublication. BusinessObjectDefinition is available as a class with zero explicitly typed members.

Lookup of sd-001 returns CLASS_MEMBER and assertion graph membership. The explorer delegates RDF reads to SparqlQueryEngine with the operation's scope and budgets. It attaches graph descriptors only for scoped GRAPH matches and document metadata only for matching visible ontology identities. Membership identifies a graph occurrence. Document-level attribution requires separate evidence. The inventory directly available to snapshot owners remains snapshot-wide. Scope selection supplies no authentication policy.

## Explicit witness and diagnostic queries

Select `urn:bian:available-1:assertions` and `urn:bian:available-1:evidence` together. Join the Legal Advisory type assertion to an AssertionEvidence resource through assertedSubject, assertedPredicate and assertedObject. Selecting witness and sourcePointer returned two rows. Semantic scope returned none. The integrity suite found 767 witnesses and support for all 546 assertions.

Selecting `urn:bian:available-1:diagnostics` and matching issueCode `unverified-operation-mapping` returned 18 diagnostics. Semantic scope returned zero matching diagnostics and zero representsServiceOperation links. Exploration uses asserted RDF without inference.

## Indicative performance

The guarded explorer test runs each workload once, warms it twice, then times seven invocations. The table reports the first call and warm median on JDK 27, excluding bootstrap. Each of the last three workloads executes one SELECT per call. Explorer timings include internal queries and detached result construction. Heap readings in MiB cover the entire JVM before and after ten calls and include garbage collection. Sequential timings do not establish a speed advantage for either scope.

| Workload | First ms | Warm median ms | Results | Heap before / after MiB |
| --- | ---: | ---: | ---: | ---: |
| search ontology | 1011.330 | 418.688 | 2 | 201.6 / 664.8 |
| search semantic | 374.813 | 371.634 | 2 | 664.8 / 350.3 |
| lookup | 4.691 | 4.278 | 1 | 318.8 / 334.8 |
| individuals | 8.329 | 8.097 | 17 | 334.8 / 366.8 |
| relationships | 7.168 | 1.801 | 1 | 566.8 / 566.8 |
| cross graph | 7.281 | 1.338 | 17 | 566.8 / 582.8 |
| evidence | 0.984 | 1.039 | 2 | 582.8 / 590.8 |
| diagnostics | 1.507 | 0.513 | 18 | 590.8 / 590.8 |
