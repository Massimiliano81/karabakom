# R2 — Redistribution review of the complete distribution

25 December 2026 · Technical review accepted with limitations at `a4aa83eb0a8f18144f4c5b29df7121ced8cc9de8` · **Public release on hold**

[Roadmap](../../ROADMAP.md#r2--redistribution-review) · [Offline credits](../../licenses/DISTRIBUTION.md) · [Source checks](r2-distribution-sources.md)

The maintainer accepted the Docker work with its limits and deferred Docker
and physical device tests to the local environment. Keep all 15 ontology
modules together in both images and the offline package, even when inactive.
The repository's Apache license covers Karabakom's own work. The upstream
terms and the scope of any embedded data require separate consideration.

## Technical findings

- **OMG.** Compared the official Turtle URLs recorded in the inventory for
  21 Commons, eight LCC and one MVF document. All 30 displayed the local
  version IRI, an MIT reference or permission statement and the 226 local
  copyright occurrences in aggregate. The two Classifiers additions are in
  THIRD-PARTY-NOTICES. Representative originals include
  [Classifiers](https://www.omg.org/spec/Commons/20250801/Classifiers.ttl),
  [country codes](https://www.omg.org/spec/LCC/20211101/Countries/ISO3166-1-CountryCodes.ttl)
  and [the LCC index](https://www.omg.org/spec/LCC/1.2).
  Direct retrieval of the country file returned HTTP 403. The published
  text was readable through the web index. This comparison covers metadata.
  The manifest now leaves originalSha256 null for OMG and keeps the local
  SHA256. Use the actual versionIRI. For example, the Commons 20250801
  Classifiers document declares a 20240801 version.
- **FIBO and BIAN.** Confirmed all 156 FIBO files against the pinned 2026Q3
  archive and their MIT notices or references. Preserve the collected and
  individual credits. Rechecked the BIAN admission against the checkout,
  the upstream license and 18 source hashes. The decision covers the
  admitted derivative only. Keep the raw archive private.
- **W3C and OGC.** Both SOSA and SSN files matched the pinned upstream bytes
  and identify both sets of terms. Retain the W3C terms in the version
  [identified by the files](https://www.w3.org/Consortium/Legal/2015/copyright-software-and-document)
  and the [OGC software terms](https://www.ogc.org/about-ogc/policies/software-licenses/ogc-software-license-1-0/)
  together with their original notices. The two SHACL entries match the
  pinned Jena source JAR and cite the W3C 2015 terms. Keep the full
  [notice text](../../licenses/W3C-OGC.txt) accessible. Record changes to
  future derivatives. No historical W3C byte equivalence is inferred.
- **Detached evidence.** The supported delivery scope excludes stand-alone
  matching extracts, private acquisition caches, customer data and generated
  evidence exports. Preserve embedded notices and change history. Historical
  Git exposure and any future detached use require independent review.

## Decisions still needed

The generated semantic.json pairs exact JAR entries and hashes with attribution.
Its isoReferences field is a literal scan of file text including comments and
IRIs. Of 247 entries, 133 contain at least one match. A match can be a citation.
The scan cannot decide the origin or rights of the underlying material.

| Review first | Local SHA-256 prefixes | Question for the rights reviewer |
| --- | --- | --- |
| LCC ISO3166-1-CountryCodes and ISO3166-2-SubdivisionCodes | bf1854f8e802, 2eba428a258c | Determine coverage for the country data, code set and language references under the [ISO collection terms](https://www.iso.org/iso-3166-country-codes.html) and any upstream grant. |
| LCC subdivisions CA, GB, MX, US | 464038160a3d, 2b669131e0c1, 6e462e83f131, 78a48171f8a4 | Assess the actual names, identifiers and relationships for each territory. |
| FIBO ISO4217-CurrencyCodes | c88abf67d084 | Verify permission for republishing the currency dataset and historical entries. [SIX](https://www.six-group.com/en/products-services/financial-information/market-reference-data/data-standards.html) makes lists available free of charge. Confirm the scope of downstream delivery separately. |
| FIBO MarketsIndividuals | d6142ae8082e | The file names the ISO 10383 MIC XML source and a September 2026 issue date. The [October 2016 website terms](https://www.iso20022.org/sites/default/files/2020-02/ISO10383_Terms_of_use.pdf) restrict making reproductions of all or a substantial part of that site available to third parties. Verify applicability to this specific derived list, the [source](https://www.iso20022.org/market-identifier-codes) and any separate permission. |

Record the reviewer, date, full digest, edition, grant or applicable basis,
scope, required notices and decision for each affected use. Review the
remaining references for other extracts. Do not infer either a prohibition
or a grant for every vocabulary from a website term. If the evidence is
inconclusive, keep delivery on hold and obtain written clarification.

Suggested question for the relevant rights holder, if needed, not sent here.

> May Karabakom redistribute the identified data in the attached ontology
> revision, including source distributions, compiled JARs, offline bundles
> and both Docker images, for commercial and non-commercial users? Please
> identify applicable permissions, downstream redistribution conditions,
> attribution requirements and any limits on historical snapshots.

## Reproduction and limits

Use the [packaging sequence](../platform-deployment.md#prepare-the-source-companion)
on the exact build. Run the package verifier before comparing source evidence.
The latter reopens the JAR entries and checks their digests against the verified
manifest. Keep the evidence cache private.

Level 2 PASS on the staged Java development build. All 83 JARs were identical
to the prior development payload, including 15 ontology modules. Verified
113 notice files, 247 semantic entries and the separate 52-file source
companion. Rechecked 44 Alpine packages, 31 recipes and 35 external files.
All 30 packaging tests passed, including rejection of missing attribution,
ambiguous versions, duplicate entries and changed resource bytes.
Development semantic.json SHA-256 is
`7ed53597df019404f4a09380d71412325a7d354704c07976aaebf544c6f88223`.

Independent legal and engineering review, actual image and JRE comparison,
Studio Web and desktop credits, private reporting delivery and recipient access
to matching sources remain open. R3.13 is NOT_RUN. No license grant, external
contact, release or merge is recorded.
