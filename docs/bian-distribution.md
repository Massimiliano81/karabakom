# BIAN public distribution admission

Karabakom distributes an independent, partial semantic representation of BIAN release 14.0.0. The public edition covers 17 logical Service Domains from 18 individually reviewed Semantic API publications. It retains 18 unresolved technical-to-architectural operation mappings. The provisional namespace is https://example.org/independent-banking/. Engine bootstrap and catalog integration are outside this edition.

## Decision and attribution

The public decision applies to the bytes under the ontology module's external/bian resource directory. Its distribution-admission.json identifies the export, the original archive, the upstream commit, each source digest and structural profile, and the historical export members. SHA256SUMS identifies the final edition. The Java verifier pins that index independently. Changing the status, regenerating the index, or adding another file requires a new review and a corresponding build change.

The standalone project contributors supplied the Apache-2.0 OWL vocabulary, shapes and transformation work. The upstream BIAN Semantic APIs supplied the structural fields identified in the evidence graph. Karabakom supplied the distribution decision and build integration. Preserve the package LICENSE, NOTICE, upstream license, RDF transformation headers and source descriptors together. BIAN retains its rights and has neither issued nor certified this representation. The vocabulary uses RDF, RDFS, OWL, XSD and PROV identifiers, including two external PROV declarations.

The pinned repository license and the standalone source-by-source review support redistribution of these structural derivatives. The review found no superseding notice for the 18 selected publications. All retained YAML digests matched the admission assignments. Release-specific domain and role views served as bibliographic corroboration. Raw YAML, descriptive bodies, diagrams, portal datasets, 498 mixed BOM publications and 516 ISO projections fall outside this approval. The evidence supplies no further authorization for those materials. [Pinned upstream license](https://github.com/bian-official/public/blob/b58bf4c2c300dd018afc084e9bb24b7adaaa3500/LICENSE)

## Publication checks

Before publishing source, run the following with JDK 27 from a clean checkout of the exact candidate commit or an extraction of the exact source archive. Run it on the working tree as well before selecting files for version control. The verifier rejects any missing, extra or modified file under external/bian. Review the complete publication file list for misplaced raw sources or unrelated local changes. Use the ordinary Maven lifecycle through package or verify for artifacts, including attached sources. Direct plugin goals can bypass lifecycle checks.

```sh
java ontology/karabakom-ontology-bian/tools/VerifyDistribution.java ontology/karabakom-ontology-bian/src/main/resources/external/bian
mvn -pl ontology/karabakom-ontology-bian clean package source:jar-no-fork
```

The build checks both the source resource tree and the copied classpath tree. The validation tool is outside the JAR. Local experiments can use a separate resource directory. Consumers can read the complete approved package offline.

## Verification on 29 November 2026

The original export checksum index passed before editing. Its exact bytes and the original export manifest are preserved in history/. The standalone archive matched its manifest digest. All 14 Turtle graphs were isomorphic to their archive counterparts. All 16 catalog entries resolved by stable and version IRI to the eight local ontology documents, including all seven transitive module imports.

| Scope | Verified result |
|---|---:|
| Vocabulary | 573 triples |
| Assertions | 546 triples |
| Evidence | 7850 triples |
| Diagnostics | 468 triples |
| Distinct union | 9437 triples |
| Project classes / object / datatype / annotation properties | 44 / 50 / 35 / 3 |
| Evidence witnesses / logical domains / unresolved mappings | 767 / 17 / 18 |

Every assertion had a witness. All witnesses linked to digest-matched admitted source descriptors. Evidence literals describe rules, structural values, public repository locators, source-relative paths, digests and pointers. Diagnostics use issue codes, rules, pointers and four unresolved parameter references. The review found no embedded source bodies, private endpoints, credentials, local machine paths or personal records. The architecture, pilot and release-acceptance SHACL profiles each conformed against the explicit union.

Both the binary and source JAR contained 235 files, including the same 27 BIAN files verified against the resource tree. Within external/bian the inventory comprises the 14 Turtle files, catalog, two licenses, NOTICE, README, coverage, historical admission and source manifest, distribution manifest and checksum index, public admission record and two history files. The positive fixture passed. Removing the decision, upstream license or NOTICE, changing the status to local-only or unknown, editing Turtle, or adding YAML each failed verification.

The JDK 27 engine reactor completed 327 tests with zero failures, errors or skips. Its integration assertions cover 187 loaded documents, five named graphs, 154663 stored quads and 154560 distinct union triples.
