# Step 18.3 resolved runtime inventories

Assessed 2026-12-01 on Temurin 27. The offline Maven runtime trees contain the following external coordinates. Digests cover sorted UTF-8 group:artifact:version lines with a final LF. The direct TLS reference deploys the registration closure plus the JDK HTTPS module and lock-selected ontology JARs.

| Library | Previous count | Previous SHA-256 | Current count | Current SHA-256 |
|---|---:|---|---:|---|
| engine | 28 | `3c9bd970a0f9fa28725b5e854c9cf202272221784b1cf1adce98c08eff002113` | 27 | `63b869fdc3c2282b481e3d3275601a687c9dfbcf44ddfec75f9ec66239cd8764` |
| setup | 29 | `cb1b9e33bc2eefb5111f4cb0025417c30e0dbf1ce5e690fa9286092ab8c17534` | 28 | `4eb02ebb35bf5e2f0cd71e79e3c755d3940c986349bd16c72b6aee059e628b29` |
| persistence | 35 | `f6c397dd5ea266fda580b5dc2fbb0b4f99b3791fb50b873b62b87a2a4837770d` | 34 | `36c533236d112832995cd41d48cb5a69501cd877a24fd4f6a0f1552a1d573861` |
| security | 3 | `98e03c38aaa3554d564be3162d326bfdbd81642c9d694a5a3bd0d0a0797ff524` | 3 | `0cb572c6f9681cdd094f60f03863ab55923ba3fb2edab522077eab448e7b0c9d` |
| registration | 36 | `5ae5cfc91766e53940ef10537d9aab60f1cc6874b69642e17d453ba6014e8a2c` | 35 | `9744be147343a4d6e1e4587e494da1e64a24f1d3dfe500644ae9ca2630c50a28` |

| External runtime coordinate | engine | setup | persistence | security | registration |
|---|---|---|---|---|---|
| `com.apicatalog:titanium-jcs:1.1.1` | yes | yes | yes | — | yes |
| `com.apicatalog:titanium-json-ld:1.7.0` | yes | yes | yes | — | yes |
| `com.apicatalog:titanium-rdf-api:1.0.0` | yes | yes | yes | — | yes |
| `com.apicatalog:titanium-rdf-n-quads:1.0.2` | yes | yes | yes | — | yes |
| `com.github.andrewoma.dexx:collection:0.7` | yes | yes | yes | — | yes |
| `com.github.ben-manes.caffeine:caffeine:3.3.1` | yes | yes | yes | — | yes |
| `com.google.code.gson:gson:2.15.0` | yes | yes | yes | — | yes |
| `com.google.errorprone:error_prone_annotations:2.50.0` | yes | yes | yes | — | yes |
| `com.google.protobuf:protobuf-java:4.36.2` | yes | yes | yes | — | yes |
| `com.nimbusds:nimbus-jose-jwt:10.9.1` | — | — | — | yes | yes |
| `commons-codec:commons-codec:1.23.0` | yes | yes | yes | — | yes |
| `commons-io:commons-io:2.22.0` | yes | yes | yes | — | yes |
| `org.apache.commons:commons-collections4:4.6.0` | yes | yes | yes | — | yes |
| `org.apache.commons:commons-compress:1.28.0` | yes | yes | yes | — | yes |
| `org.apache.commons:commons-csv:1.14.1` | yes | yes | yes | — | yes |
| `org.apache.commons:commons-lang3:3.22.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-arq:6.3.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-base:6.3.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-core:6.3.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-dboe-base:6.3.0` | — | — | yes | — | yes |
| `org.apache.jena:jena-dboe-index:6.3.0` | — | — | yes | — | yes |
| `org.apache.jena:jena-dboe-storage:6.3.0` | — | — | yes | — | yes |
| `org.apache.jena:jena-dboe-trans-data:6.3.0` | — | — | yes | — | yes |
| `org.apache.jena:jena-dboe-transaction:6.3.0` | — | — | yes | — | yes |
| `org.apache.jena:jena-iri3986:6.3.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-langtag:6.3.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-shacl:6.3.0` | yes | yes | yes | — | yes |
| `org.apache.jena:jena-tdb2:6.3.0` | — | — | yes | — | yes |
| `org.apache.thrift:libthrift:0.25.0` | yes | yes | yes | — | yes |
| `org.glassfish:jakarta.json:2.0.1` | yes | yes | yes | — | yes |
| `org.jspecify:jspecify:1.0.1` | yes | yes | yes | — | yes |
| `org.roaringbitmap:RoaringBitmap:1.6.29` | yes | yes | yes | — | yes |
| `org.slf4j:jcl-over-slf4j:2.0.20` | yes | yes | yes | — | yes |
| `org.slf4j:slf4j-api:2.0.20` | yes | yes | yes | yes | yes |
| `org.yaml:snakeyaml:2.7` | — | yes | yes | yes | yes |

OSV batch lookup returned 0 advisory matches across 35 registration coordinates. The Apache advisory review is recorded separately. [OSV query API](https://google.github.io/osv.dev/api/)
