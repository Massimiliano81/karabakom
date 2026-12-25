# R2 — Security reporting, licenses and attribution

25 December 2026 · Accepted with limitations at `1ec5c5d0e2ebbfd4b770d4d5a0d122188f6fcd29` · **Public distribution on hold**

[Roadmap](../../ROADMAP.md#r2--security-reporting-licenses-and-attribution) · [Security policy](../../SECURITY.md) · [Offline attribution](../../licenses/DISTRIBUTION.md)

The maintainer accepted the [integration examples](r2-integration-examples.md)
with their remaining checks. Luna remains deferred. No release, history
rewrite, public disclosure or change of upstream terms.

See the [subsequent source review](r2-distribution-sources.md) for updated evidence.

## Scope of verification

Java 27 staged development artifacts from the integration branch were used
for this packaging review. These are not a clean release build. From the
repository root after packaging, choose an unused output path.

```sh
python3 -m unittest discover -s tests/packaging -p 'test_*.py'
python3 tests/packaging/licenses.py --stage /tmp/karabakom-review
python3 tests/packaging/licenses.py --payload /tmp/karabakom-review
```

- 21 packaging tests passed. Negative cases include missing shared terms,
  unknown declarations without a license file, an added BIAN file and altered metadata.
- All 52 pinned notice inputs matched. Checked 27 project JARs across the
  reactor including SDK and historical fixtures. The separate Server payload
  has 83 JARs, 60 of them third-party. All 60 match the pinned hashes and
  have declared terms. 30 have embedded license files and 30 use shared
  texts. All generated noticeFiles paths resolved. The Server kit contains
  112 files, including the new guide and BIAN checksum list.
- Verified LICENSE and NOTICE against the module copies in both Python
  0.1.0.dev1 wheels and the TypeScript 0.1.0-dev.1 tarball. The Java
  consumer and provider JARs were checked through the reactor inventory.
  Preserved the existing root NOTICE, THIRD-PARTY-NOTICES and embedded copies.
- Physical coverage includes 15 ontology modules and 247 semantic entries.
  Runtime selection does not remove any of these modules from the payload.

## Evidence and outstanding decisions

| Area | Evidence | Before public release |
| --- | --- | --- |
| FIBO 2026Q3 | 156 entries with local hashes, source links and collected MIT credits. The [upstream license](https://github.com/edmcouncil/fibo/blob/master/LICENSE) is a cross-check. | Reconcile the exact edition and per-document rights. The generated index has no independent original hashes for these entries. |
| BIAN | Verified the pinned 26-file export index, the local admission, revision and presence of all 18 source paths and digests in graph evidence. See [public upstream](https://github.com/bian-official/public) and [local decision](../../ontology/karabakom-ontology-bian/src/main/resources/external/bian/distribution-admission.json). | Preserve both licenses and provenance. The subset decision cannot clear other releases or raw material. The original YAML bytes were not independently downloaded. |
| OMG and ISO | 30 OMG entries. Eleven source Turtle files reference ISO 3166, 639 or 4217. References alone do not determine the rights in copied data. | Review exact extracts, country and language data and underlying terms with a qualified reviewer. Keep detached matching evidence and historical public exposure under separate review. |
| W3C and OGC | Packaged SOSA, SSN and two SHACL entries map to [local terms](../../licenses/W3C-OGC.txt). Compare [W3C 2015](https://www.w3.org/Consortium/Legal/2015/copyright-software-and-document) and [OGC notices](https://www.ogc.org/about-ogc/policies/copyright-notice-and-disclaimers/). | Document applicability to the specific ontology copies and derivatives. Check original SHACL hashes and any required credits. |
| Runtime and image | [Logback options](https://logback.qos.ch/license.html), [EPL 2.0](https://www.eclipse.org/legal/epl-2.0/), existing Jakarta and Logback source references and 44 Alpine package records. | Verify complete credits, retrieve matching source distributions and patches, supply the corresponding-source companion and verify access against the exact JRE and image digest. No image or source bundle was produced here. |
| Studio and standalone | No built Web notices in this checkout. | Repeat with --studio and each desktop distribution. Verify the complete offline bundle, dependencies and attribution for all 15 modules on frozen artifacts. |
| Security | Private reporting instructions include a contact-only fallback. | Verify that a maintainer receives private reports before release. Repository settings were not changed. No vulnerability scan or independent security or legal sign-off is claimed. |

Any unresolved mandatory restriction blocks release. Record decisions against
artifact hashes, reviewers and dates, then repeat R3.13 on the final candidate.
