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
