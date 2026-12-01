# OMG distribution

## Initial missing-dependency audit (before Step 4.1)

Validation performed with RDFLib 7.5.0 as a development-only tool, installed under
ignored `target/validation-deps`, not as a Maven or runtime dependency:

- Parsed the root and all 156 reachable FIBO Turtle files successfully.
- Traversed 2,396 `owl:imports` edges using only local files and catalog mappings.
- Checked all 314 application/vendor mappings: every target exists.
- Confirmed all FIBO version IRIs match the source inventory's `2026Q3`.
- Found 27 distinct external import IRIs without local mappings or resources.

The following 27 imports were initially absent both physically and from the local
catalog. Step 4.1 resolves all of them using the pinned artifacts described below.
`catalog/omg-dependency-audit.json` retains every importing FIBO ontology IRI and
a shortest root-to-missing-import path for each initial gap. This historical
audit is not the current resolver configuration.

- `https://www.omg.org/spec/Commons/AnnotationVocabulary/`
- `https://www.omg.org/spec/Commons/BusinessAuthorizations/`
- `https://www.omg.org/spec/Commons/Classifiers/`
- `https://www.omg.org/spec/Commons/CodesAndCodeSets/`
- `https://www.omg.org/spec/Commons/Collections/`
- `https://www.omg.org/spec/Commons/ContextualDesignators/`
- `https://www.omg.org/spec/Commons/ContextualIdentifiers/`
- `https://www.omg.org/spec/Commons/DatesAndTimes/`
- `https://www.omg.org/spec/Commons/Designators/`
- `https://www.omg.org/spec/Commons/Documents/`
- `https://www.omg.org/spec/Commons/Identifiers/`
- `https://www.omg.org/spec/Commons/Locations/`
- `https://www.omg.org/spec/Commons/Organizations/`
- `https://www.omg.org/spec/Commons/PartiesAndSituations/`
- `https://www.omg.org/spec/Commons/QuantitiesAndUnits/`
- `https://www.omg.org/spec/Commons/RegistrationAuthorities/`
- `https://www.omg.org/spec/Commons/RegulatoryAgencies/`
- `https://www.omg.org/spec/Commons/RolesAndCompositions/`
- `https://www.omg.org/spec/Commons/SitesAndFacilities/`
- `https://www.omg.org/spec/Commons/TextDatatype/`
- `https://www.omg.org/spec/LCC/Countries/CountryRepresentation/`
- `https://www.omg.org/spec/LCC/Countries/ISO3166-1-CountryCodes/`
- `https://www.omg.org/spec/LCC/Countries/Regions/ISO3166-2-SubdivisionCodes-CA/`
- `https://www.omg.org/spec/LCC/Countries/Regions/ISO3166-2-SubdivisionCodes-GB/`
- `https://www.omg.org/spec/LCC/Countries/Regions/ISO3166-2-SubdivisionCodes-MX/`
- `https://www.omg.org/spec/LCC/Countries/Regions/ISO3166-2-SubdivisionCodes-US/`
- `https://www.omg.org/spec/MVF/MultipleVocabularyFacility/`

## Pinned OMG dependencies (Step 4.1)

The application catalog now has 374 exact mappings across five catalogs: 314
existing root/FIBO mappings plus 60 verified OMG ontology/version mappings.
The root still imports only the versioned FIBO entry point. No engine production
code, root namespace, FIBO document, FIBO catalog or import statement was changed.

| Source | Specification | Artifact release | Documents | Official normative inventory |
| --- | --- | --- | ---: | --- |
| Commons | 1.3 | 20250801 | 21 | https://www.omg.org/spec/Commons/1.3 |
| MVF | 1.1 | 20251101 | 1 | https://www.omg.org/spec/MVF/1.1 |
| LCC | 1.2 | 20211101 | 8 | https://www.omg.org/spec/LCC/1.2 |

All 27 original imports use unversioned OMG ontology IRIs; they do **not** pin
an exact release. The versions above are explicit local selections, not claims
that FIBO declared versioned imports. FIBO change notes in
`BE/OwnershipAndControl/Executives.ttl`, `BE/Trusts/Trusts.ttl` and
`FBC/ProductsAndServices/FinancialProductsAndServices.ttl` explicitly require
constructs introduced in Commons 1.3. MVF 1.1's own change note describes its
integration with Commons 1.3. LCC 1.2 supplies the exact country and subdivision
ontology identifiers required by FIBO. Every selected ontology IRI, declared
version IRI and transitive import was parsed and checked. No other dated version
IRI is mapped to these files and no cross-version equivalence is asserted.

The three additional documents discovered by following OMG imports are
Commons `Languages`, LCC `Languages/LanguageRepresentation` and
LCC `Countries/ISO3166-2-SubdivisionCodes`. The complete reachable OMG closure
contains 30 files. Metadata-only references such as `rdfs:seeAlso`, `dct:source`
and namespace declarations are not imports and are never fetched by the loader.
No PDF, XMI, examples, unrelated region files or umbrella load files are bundled.

The stable machine-readable indexes were inspected as discovery aids:
https://www.omg.org/spec/Commons/machine-readable and
https://www.omg.org/spec/MVF/machine-readable . They contain older entries as
well; the release-specific normative tables and dated artifact URLs are the
selection authority. All acquired artifacts are original Turtle files listed in
those release tables, stored without RDF reserialization or newline conversion.

### Licenses and integrity

All 30 files explicitly declare the MIT license through `dct:license`.
Commons and MVF embed the permission notice; LCC links the MIT license and
retains its original `sm:copyright` notices. Redistribution is permitted with
copyright and permission notices retained. `external/omg/LICENSES.txt` includes
the MIT permission text and collected original attribution notices in addition
to the unchanged per-file metadata. Karabakom's Apache license does not apply
to these third-party ontologies.

`catalog/omg-sources.json` retains the existing source-array structure and records
source versions, official release pages, acquisition date (2026-11-27), local
paths, individual artifact URLs, ontology/version IRIs, dependency lists and
SHA-256 hashes. These hashes record the downloaded bytes, not upstream digital
signatures or publisher-provided checksums. `.gitattributes` disables Git text
conversion for the new OMG Turtle files. The JSON audit preserves the initial
missing paths and all direct FIBO importers independently of the updated catalog.

### Development acquisition procedure

1. Read the release-specific normative machine-readable tables above. Select
   only dated Turtle URLs listed there; do not substitute an unversioned URL.
2. Download each required file from `www.omg.org` into a temporary staging
   directory. Follow only official OMG redirects. Preserve the response bytes.
3. Parse the staged RDF, inspect ontology/version IRIs, license and copyright
   metadata, and recursively enumerate `owl:imports`. Review every new external
   dependency before including it. Do not run this procedure at engine startup.
4. Verify the license allows redistribution, then copy the bytes into the
   versioned `external/omg/{standard}/{version}/` directory. Add only declared
   ontology and version aliases to its local catalog. Never edit vendor RDF.
5. Record provenance and SHA-256 in `sources.json`. A repeat acquisition must
   compare downloaded bytes against the recorded hash and stop on differences;
   changes require a new explicit provenance review, not silent replacement.
6. Run the engine reactor tests. They check all manifest hashes, declared aliases,
   licenses and imports, full offline loading, and loading from a local JAR.

Initial development inspection used RDFLib 7.5.0 in an ignored temporary directory
only; it is not a Maven dependency. Runtime parsing and final verification use
the existing Apache Jena 5.5.0 services. No runtime networking was added.

### Validation scope and remaining vocabulary observations

The verified closure contains 187 documents: root (1), FIBO (156), Commons (21),
MVF (1), and LCC (8). It contains 154,560 distinct triples and no unresolved
`owl:imports`. The final Java 27 run of
`mvn -pl libraries/karabakom-engine -am clean test` passed all 193 tests (zero
failures, errors or skips); the complete load took 0.887261 seconds in that run.
Timing is an observation, not a performance guarantee. The tests check actual
FIBO classes and properties, every reachable
import, local-only resource access and a rejecting Java proxy selector, with
additional loopback network traps in the existing loader tests.

A separate inspection of FIBO URI terms found references absent as subjects in
the acquired OMG documents. These are **not** unresolved imports and were left
unchanged: Commons `DatesAndTimes/hasWndDate`, Commons
`RolesAndCompositions/isRegulatedBy`, LCC subdivision references
`ISO3166-2-SubdivisionCodes-FI/FI-18-Subdivision` (FI is not imported), and GB
references `GB-ENG-Subdivision`, `GB-WLS-Subdivision`, `NorthernIreland`,
`Scotland`, and `Wales`. The specification-page reference
`https://www.omg.org/spec/FIGI` is also not an RDF declaration in this closure.
This increment establishes reproducible offline import completeness, not
cross-version semantic equivalence, vocabulary repair or OWL consistency.
