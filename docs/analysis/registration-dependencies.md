# Registration dependency preflight and final assessment

Assessment date 2026-12-01. The clean starting commit was `54ffb87b673061a565b1806038b93e6ed26ae596` on main. The prior report's `b1019d5` is its Step 17 parent. The root, engine, persistence and security POMs at the starting commit have the following Git-content SHA-256 values.

| POM | SHA-256 |
|---|---|
| Root | 33cd9dadb1f4a50617746a101dc81537245365e783885c029af4196f63cb4d54 |
| Engine | 4f3a35988444a71b6e7ad1bc1c12bbc3c98b16f6d0ba6e473ccf55888c080f39 |
| Setup | a9aa591a98411a7d3e563e25079a20d6c9cc24e05d6fa730fb875091b21c3758 |
| Persistence | 71c20b5d1dacd5543fd517b545108d1a11d00143e26b4fed6999246eaf1745d8 |
| Security | 9caa17bf9ae0ff2b89a83d86ab6649b49466953a0d4a588b563afd8bdc808f9a |

## Runtime matrix

| Module | Principal production dependencies | Thrift |
|---|---|---|
| Engine | Native ontology, Jena ARQ and SHACL 5.5.0, SLF4J 2.0.17 | Through ARQ |
| Setup | Engine, Gson 2.13.1 and SnakeYAML 2.7 | Through engine |
| Persistence | Setup, TDB2 and DBOE 5.5.0 | Used by the TDB2 node table |
| Security | Narrowed setup, SnakeYAML, SLF4J and Nimbus 10.9.1 | Absent |
| Registration | Persistence and security, plus the Temurin jdk.httpserver module | Present through persistence and engine |

The root manages one transitive version of org.apache.thrift:libthrift. The runtime tree for registration contains one Thrift JAR and one native ontology JAR. Optional sector packs are supplied by installation. The transport adds no external HTTP framework. The verbose tree confirms the change from 0.22.0 to one resolved 0.23.0. Pre-existing transitive requests for Commons IO 2.16.1 and 2.18.0, Codec 1.17.1 and Lang 3.16.0 remain Maven-mediated to 2.19.0, 1.18.0 and 3.18.0 respectively. A reactor-wide strict Enforcer convergence pass is not claimed. The tree was inspected with `mvn -o -B dependency:tree -Dscope=runtime`.

## Advisory decisions

| Advisory | Maven range | Applicability and result |
|---|---|---|
| [GHSA-7pwc-h2j2-rjgj / CVE-2026-43869](https://github.com/advisories/GHSA-7pwc-h2j2-rjgj) | Through 0.22.0 | Certificate hostname mismatch. The API makes no outbound Thrift TLS connections. Resolved version 0.23.0 contains the upstream correction. |
| [GHSA-gf47-qgg5-9g9q / CVE-2026-41603](https://github.com/advisories/GHSA-gf47-qgg5-9g9q) | Before 0.23.0 | Java TSSLTransportFactory hostname verification. The advisories cite the same upstream TLS change. Resolved version 0.23.0 includes it. |
| [GHSA-8wv5-x4w7-5gww / CVE-2026-43871](https://github.com/advisories/GHSA-8wv5-x4w7-5gww) | Before 0.24.0 | Java binding infinite loop. 0.23.0 remains affected. No HTTP path accepts a Thrift message, but TDB2 serializes and reads RDF terms using Thrift internally. Full exclusion of the affected path has not been demonstrated. Keep the finding open. |

The initial local cache contained only 0.22.0. Maven's dependency:get goal retrieved the pinned 0.24.0 and 0.23.0 releases via its configured repositories. The 0.24.0 compatibility test failed during ordinary TDB2 store creation. TUnion wrote a node via TProtocol.incrementRecursionDepth, which called Jena's unimplemented TReadAppendFileTransport.getConfiguration. Excluding Thrift would also break this core storage path. Jena 5.6.0 still throws at this method. Jena 6.3.0 implements it, but moving to the 6.x series requires evaluating RDF term behavior and historical TDB compatibility. No compatibility shim or vendor source patch was applied. [Jena 5.6 transport](https://github.com/apache/jena/blob/jena-5.6.0/jena-tdb2/src/main/java/org/apache/jena/tdb2/store/nodetable/TReadAppendFileTransport.java) · [Jena 6.3 transport](https://github.com/apache/jena/blob/jena-6.3.0/jena-tdb2/src/main/java/org/apache/jena/tdb2/store/nodetable/TReadAppendFileTransport.java) · [Jena change history](https://github.com/apache/jena/blob/main/CHANGES.txt)

The OSV Maven batch query for the 36 external resolved registration coordinates returned one record, GHSA-8wv5-x4w7-5gww on libthrift 0.23.0. The SHA-256 of the alphabetically sorted external group:artifact:version lines, each terminated by LF, is `5ae5cfc91766e53940ef10537d9aab60f1cc6874b69642e17d453ba6014e8a2c`. This assessment covers versioned Maven coordinates. It does not characterize the JDK, shaded code, host security, reverse proxy or every vendor advisory. Apache also lists Jena concerns involving malicious Thrift data, caller-supplied SPARQL and SHACL targets. The registration grammar accepts N-Quads instances, the server supplies its queries and the installation supplies its shapes. Hard upper bounds on validation CPU and memory require deployment-level controls. Unrestricted external deployment remains blocked pending dependency and workload review. [OSV API](https://google.github.io/osv.dev/api/) · [Apache Jena advisories](https://jena.apache.org/security/advisories.html)
