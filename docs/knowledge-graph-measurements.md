# Knowledge Graph validation and indicative measurements

Date: 2026-11-27

## Verified snapshot

| Family | Named graph IRI | Documents | Triples in graph | Source version |
| --- | --- | ---: | ---: | --- |
| Karabakom Root | `urn:karabakom:graph:ontology:karabakom-root` | 1 | 8 | 0.1.0-SNAPSHOT |
| FIBO | `urn:karabakom:graph:ontology:fibo` | 156 | 134,232 | 2026Q3 |
| OMG Commons | `urn:karabakom:graph:ontology:omg-commons` | 21 | 3,695 | 1.3 |
| OMG MVF | `urn:karabakom:graph:ontology:omg-mvf` | 1 | 309 | 1.1 |
| OMG LCC | `urn:karabakom:graph:ontology:omg-lcc` | 8 | 16,419 | 1.2 |

There are 187 documents, 154,663 stored named-graph quads and 154,560 distinct
union triples. The 103 additional quad occurrences are triples repeated across
families, not additional knowledge in the union. The default graph is empty.
The union is RDF-isomorphic to the existing aggregate model, including blank
nodes. No imports are unresolved. No ontology resources were modified.

The real integration test counted exactly 187 RDF resource lookups during the
dataset build. The separate aggregate comparison deliberately performs another
187 lookups; provenance recovery does not trigger rereads. All 30 available OMG
manifest hashes are retained in the document index. Root and FIBO entries have no
invented checksum. Network guards recorded zero remote attempts, and a separate
test loaded the complete snapshot from a single local JAR with no parent loader.

## Environment and methodology

- Windows 11, amd64, 24 processors reported by the JVM.
- OpenJDK 64-Bit Server VM, Java 27.0.1.0.2, Apache Jena 5.5.0.
- JVM input argument list: empty; no explicit heap sizing or benchmark flags.
- Maximum heap reported: 17,037,262,848 bytes (about 15.87 GiB).
- Collector: G1 (Young Generation, Concurrent GC, Old Generation).
- Maven Surefire test JVM, ordinary developer workstation workload.
- The resolver, catalog snapshot and classifier are prepared before measurements.
  Timed initialization starts at `OntologyLoader.load` or `KnowledgeGraphBuilder.build`;
  catalog/configuration acquisition is therefore excluded in both paths.
- Both paths are warmed once. Four sequential observations run in the order
  aggregate, dataset, dataset, aggregate. Each result is closed before the next
  observation. No aggregate/union comparison copy is retained during measurements.
- Elapsed timings use `System.nanoTime()`. Loading includes parsing and destination
  insertion. Initialization additionally includes dataset statistics and commit.
- Read time includes exact count and a class-existence check. The immutable graph
  snapshot reuses its completion count. Scan time separately enumerates all triples;
  the dataset scan enumerates the distinct union rather than summing family sizes.
- CPU is process CPU time from the JDK operating-system MXBean, including build,
  reads and scan, plus concurrent JIT/GC activity. It is not normalized by cores.
- Heap comes from MemoryMXBean, not OS RSS. A `System.gc()` request precedes each
  observation and another follows initialization/reads while its result remains
  strongly reachable. GC completion is not guaranteed by the Java specification.
- Heap-pool peaks are reset before each observation. The reported peak sum adds
  the individual heap pools' peak used values; those peaks need not be simultaneous.
  It is an indicative upper-bound proxy, not an exact process peak or RAM budget.

## Final-run observations

Times are milliseconds. Heap figures below are bytes, including the JVM baseline.

| Mode | Load | Initialization | Count/existence read | Full scan | Process CPU |
| --- | ---: | ---: | ---: | ---: | ---: |
| Aggregate 1 | 411.929 | 412.037 | 1.243 | 8.754 | 468.750 |
| Dataset 1 | 813.361 | 915.311 | 1.270 | 95.694 | 1,593.750 |
| Dataset 2 | 1,050.818 | 1,153.871 | 0.211 | 90.363 | 1,828.125 |
| Aggregate 2 | 352.679 | 352.775 | 0.082 | 7.555 | 375.000 |

| Mode | Heap before | Heap after initialization/reads | Heap after requested GC | Sum of heap-pool peaks |
| --- | ---: | ---: | ---: | ---: |
| Aggregate 1 | 10,623,384 | 321,001,880 | 39,737,264 | 321,001,880 |
| Dataset 1 | 10,635,048 | 469,328,640 | 138,679,008 | 1,501,127,424 |
| Dataset 2 | 10,638,608 | 467,366,816 | 138,782,360 | 1,499,165,600 |
| Aggregate 2 | 10,638,608 | 312,628,496 | 39,740,968 | 312,628,496 |

The dataset retains about 132 MiB of observed heap after the GC request, compared
with about 38 MiB for the aggregate. Transactional storage/indexes cost more than
a single Model despite having no permanent aggregate or union copy. Union scans
also cost more than a direct aggregate scan. The measurements do not support a
claim of lower memory consumption or faster initialization for the dataset.

The earlier full-snapshot integration build in the same final test run took
1.7381637 seconds for loading and 2.0983237 seconds through dataset commit and
statistics. It precedes the explicit warmup sequence. Differences between this
observation, the warmed observations and the previous 887 ms baseline are not
controlled performance comparisons. There are no confidence intervals, fresh-JVM
forks, isolated CPUs or enforced performance thresholds. No benchmark dependency
was added to the application.

## Reproduction and test result

From the repository root with the configured JDK 27:

```shell
mvn -pl libraries/karabakom-engine -am clean test
```

Result: **217 tests, zero failures, zero errors, zero skipped; BUILD SUCCESS**.
All 193 previous tests ran. The 24 added cases cover graph semantics, classification,
transactions, read boundaries, lifecycle, streaming ownership, real integration,
JAR loading and the indicative measurements above.

`KnowledgeGraphIntegrationTest.reportsIndicativeAggregateAndDatasetMeasurements`
prints the environment and raw observations as `KG ENV` and `KG MEASURE` lines.
The final execution log is retained under the generated engine `target` directory
as `graph-final.log`; a subsequent `clean` removes that generated artifact.

See [ADR 0001](adr/0001-ontology-family-named-graphs.md) for architectural tradeoffs,
ownership, configuration, provenance limitations and API usage.
