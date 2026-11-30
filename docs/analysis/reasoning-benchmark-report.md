# Reasoning benchmark report

**OWL Micro completed the discovery workload on the semantic union within a few seconds per fresh process.** Its separate validation run exceeded the deadline after returning the discovery answers. Mini and OWL prepared the model but exhausted the heap on the first real entailment probe. HermiT and Openllet timed out in the consistency phase before class hierarchy precomputation. An incomplete run carries no negative entailment or consistency verdict.

## Workload and measurement

Windows 11 amd64, Temurin 27.0.1.0.2, four processors exposed to each worker, 2 GiB maximum heap. Every candidate/scope combination starts a separate process. A wall-clock watchdog kills the entire worker after 120 seconds, including parsing. This is a stricter aggregate bound than separate two-minute classification and extraction budgets. Maven resolution, Java compilation and fixture generation are outside worker times. Some initial candidate runs overlapped on this host. Timings are indicative single-host observations and cannot rank closely spaced candidates reliably.

RDF workers read the original documents locally, construct a detached distinct union, bind a reasoner and call prepare. OWL workers parse Turtle into structural axioms with resolved imports, construct a reasoner, call isConsistent, then request CLASS_HIERARCHY precomputation. A reasoner can perform some classification in earlier phases. Jena prepare reflects rule index setup and potentially eager inference. It has no equivalent completeness guarantee. There is no intermediate RDF serialization in the OWL run. It measures parsing plus structural conversion, without a production Dataset-to-OWL bridge.

| Unit | Definition |
|---|---|
| Wall seconds | Process startup through exit/kill, including disposal when reached. |
| RSS MiB | Maximum working set sampled at 100 ms intervals. Short-lived peaks may be missed. |
| CPU % | Sampled user plus kernel CPU seconds divided by wall seconds. Multiple cores can exceed 100%. |
| Parse, init, prep/classify, extract | Worker phase milliseconds. Missing values indicate an unreached phase or an inapplicable operation. |
| Cold/warm probe | First query on a prepared session and median of six immediately repeated ground queries, in fixed query order. Cache state may reflect earlier probes. |

| Provider | Scope | Outcome | Wall s | RSS MiB | CPU % | Parse ms | Init ms | Prep/classify ms | Extract ms |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| transitive | ontology | ok | 1.534 | 233.7 | 224 | 1142.523 | 8.455 | 30.214 | 1.836 |
| transitive | semantic | ok | 1.528 | 219.4 | 238 | 1217.810 | 9.329 | 37.082 | 2.239 |
| rdfs | ontology | ok | 1.638 | 260.3 | 256 | 1136.674 | 59.337 | 78.574 | 2.062 |
| rdfs | semantic | ok | 1.432 | 226.7 | 239 | 1037.727 | 52.412 | 71.667 | 1.815 |
| micro | ontology | timeout | 120.077 | 1945.5 | 119 | 1123.114 | 54.697 | 1033.432 | 2.244 |
| micro | semantic | timeout | 120.156 | 1992.2 | 121 | 877.755 | 38.738 | 891.759 | 1.843 |
| mini | ontology | OOM | 21.73 | 2146.2 | 273 | 1121.379 | 51.267 | 11779.278 | — |
| mini | semantic | OOM | 20.134 | 2145.5 | 277 | 991.614 | 47.719 | 10576.701 | — |
| owl | ontology | OOM | 19.22 | 2163.6 | 270 | 943.479 | 62.528 | 11008.817 | — |
| owl | semantic | OOM | 19.835 | 2153.9 | 278 | 969.191 | 41.699 | 10825.041 | — |
| hermit | ontology | timeout | 120.073 | 925.3 | 112 | 17520.930 | 547.129 | — | — |
| hermit | semantic | timeout | 120.055 | 1100.5 | 109 | 15237.340 | 380.537 | — | — |
| elk | ontology | ok | 17.13 | 1041.0 | 162 | 15873.346 | 119.439 | 33.356 | — |
| elk | semantic | ok | 15.792 | 1059.1 | 168 | 14640.020 | 106.227 | 31.727 | — |
| openllet | ontology | timeout | 120.093 | 966.3 | 110 | 15606.934 | 379.207 | — | — |
| openllet | semantic | timeout | 120.119 | 1095.4 | 109 | 14728.751 | 409.627 | — | — |
| microDiscovery | ontology | ok | 2.041 | 363.0 | 244 | 907.245 | 39.539 | 778.307 | 1.709 |
| microDiscovery | semantic | ok | 1.92 | 367.5 | 256 | 826.819 | 37.236 | 799.324 | 1.630 |

microDiscovery uses the identical Jena OWL Micro configuration with a discovery-only workload. It measures scope controls and closes the model after a maximum of 100 new subclass statements. Other Jena runs perform the same bounded extraction and then call validate. ELK returned zero unsatisfiable named classes on both real inputs in its supported regime. The external providers were not used to generate a full inference graph. Process wall time includes JVM overhead. Memory sampling across candidates uses RSS; the discovery-only JVM also reports used heap before close. The ontology/semantic readings were 127 and 92 MiB. These are instantaneous readings subject to GC, not retained or peak heap estimates.

## Repetition and latency

Five consecutive fresh operational workers per scope, seconds from process launch through exit. OS file caches were not flushed. These repetitions are separate from the within-session warm medians.

| Scope | 1 | 2 | 3 | 4 | 5 | Median |
| --- | --- | --- | --- | --- | --- | --- |
| ontology | 2.147 | 2.023 | 2.026 | 2.132 | 2.041 | 2.041 |
| semantic | 2.13 | 2.132 | 2.259 | 2.133 | 1.92 | 2.132 |

The following ground probes use the semantic-union discovery session. Italy and ServiceDomain exercise inferred individual classification. The whole-model extraction and the 17-domain inventory check are separate timed operations. CPU timing includes initialization, parsing and disposal.

| Probe | Cold µs | Warm median µs |
| --- | --- | --- |
| Person | 41230.7 | 17.2 |
| SpotContract | 23.1 | 4.95 |
| Loan | 16.2 | 5.9 |
| FinancialInstrument | 18.4 | 5.5 |
| HTTPOperation | 18.4 | 4.95 |
| PersonParty | 11.5 | 4.65 |
| equivalence | 17.9 | 4.85 |
| Italy | 4846.6 | 15.25 |
| ServiceDomain | 146.0 | 13.4 |
| ServiceOperation | 23.8 | 7.9 |
| definesRecord | 12.6 | 7.95 |
| unmapped | 14.4 | 5.45 |
| inverseRelationship | 77.3 | 13.15 |

The machine-readable records cover 40 candidate/scope workers plus the two operational Micro runs. They include the 24 synthetic worker invocations separately from the Maven suite. Synthetic outcomes include expected limitations. A successful worker exit means the experiment completed. [Process outcomes](reasoning-data/processes.tsv) · [Phase timings](reasoning-data/operations.tsv) · [Query timings and asserted flags](reasoning-data/entailments.tsv) · [Validation, extraction and scope observations](reasoning-data/observations.tsv)

## Limits

The experiments measure ground lookup, eager preparation and bounded subclass extraction. They do not measure complete materialization, concurrent query tail latency, repeated snapshot replacement, proof generation, a production cache or production service startup. Jena validation cannot certify the closure. Neither a timeout nor heap exhaustion establishes inconsistency. No logical answer is taken from the deliberately inconsistent fixture. In-memory OWL omission/approximation remains a risk outside a provider's supported fragment. The existing guarded engine suite checks runtime network attempts; the separate offline-input workers did not install that network observer. [Reproduction instructions](../../tests/reasoning/README.md)


## Engine verification

The final JDK 27 execution of `mvn -pl libraries/karabakom-engine -am clean test` completed successfully in 34.921 s. Surefire XML totals were 340 tests, zero failures, zero errors and zero skipped. The guarded tests recorded zero runtime network attempts and zero unresolved imports. Existing integration assertions verified nine named graphs, 164,101 stored quads, 163,998 distinct all-graph triples, 155,134 ontology-union triples and 155,680 semantic-union triples. Source and packaged BIAN directories both passed VerifyDistribution against the existing independent index pin. The 27 approved resources and all production POMs were unchanged. The experimental acceptance script passed separately.
