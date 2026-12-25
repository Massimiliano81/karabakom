# R2 — Distribution and corresponding sources

25 December 2026 · Accepted with limitations at `96713e1f3efbc3e301c820a68c1a5d2f13b7f7d9` · **Public release remains blocked**

[Roadmap](../../ROADMAP.md#r2--complete-distribution-and-source-companion) · [Reproduce](../platform-deployment.md#prepare-the-source-companion) · [Pinned inputs](../../licenses/source-lock.json)

The maintainer accepted the prior security and notice work with limitations.
Both Docker variants retain the same 15 ontology modules. Domain activation
is independent of physical distribution. No new ontology download step or
runtime dependency was introduced.

## Checked material

The development Server payload contains 83 JARs, including 15 ontology JARs,
and 113 notice files. The offline source companion contains 52 files.
It includes 43 downloaded inputs, a selected recipe archive and eight
metadata and attribution files. No raw BIAN archive, test identities,
customer content or external ontology evidence cache is included.

- **Alpine 3.24** — 44 package names and exact versions map to 31 build
  origins. The current repository index had 11 version differences.
  Used the v3.24.4 aports archive for 29 origins and commit
  3e53bd76bd7f05f1bc160f31a3055253e2572660 for libfontenc and openssl.
  Checked pkgver and pkgrel and compared 157 local inputs and 35 external
  files with the SHA-512 entries from the recipes. Preserved ancillary
  scripts, configuration, file modes and the local post-upgrade link.
- **Temurin 27.0.1.1+4** — Checked the upstream source archive and both
  Alpine bills of materials against the [release](https://github.com/adoptium/temurin27-binaries/releases/tag/jdk-27.0.1.1%2B4)
  digests. Both bills reference the included temurin-build revision
  8d9fd6fa96e5066571a13823b07c2934e5958d8b. No actual image digest was verified.
- **Java** — Retrieved Jakarta JSON 2.0.1, Jakarta Servlet 6.1.0 and Logback
  Core and Classic 1.6.10 sources from the exact Maven Central locations in
  THIRD-PARTY-NOTICES. Compared Maven checksums and pinned SHA-256 locally.
  Keep all original JARs, notices, build instructions and license texts.
- **FIBO** — All 156 Turtle paths and bytes matched the production archive
  for master/2026Q3. 146 files embed the permission statement and the other
  ten reference MIT. Preserved per-file credits and licenses/FIBO.txt.
- **BIAN** — Verified the public license and all 18 original source hashes
  against revision b58bf4c2c300dd018afc084e9bb24b7adaaa3500. The distribution
  decision applies to the recorded derivative only. Keep the source cache private.
- **W3C and OGC** — SOSA and SSN matched the pinned W3C source revision.
  Both declare W3C and OGC terms. The two SHACL files match the Jena 6.3.0
  source JAR and refer to the [W3C 2015 terms](https://www.w3.org/Consortium/Legal/2015/copyright-software-and-document).
  Retain the supplied W3C and OGC credits. This establishes the origin of
  the Jena copies, not a byte match against a historical W3C website snapshot.

## Open decisions

All 30 local OMG files have MIT references and copyright statements.
Direct retrieval of the recorded OMG Turtle addresses returned HTTP 403.
Eleven files reference ISO 3166, 639 or 4217. Review the country, language,
currency and subdivision data separately against the [OMG LCC catalog](https://www.omg.org/spec/LCC/1.2)
and underlying rights. Do not treat format-level attribution as independent
clearance of every embedded dataset. Retain the existing restrictions on
detached matching evidence, customer exports and historical Git exposure.

The package and version comparison is not a reproducible build of a frozen
container. Verify the base image digest and architecture, installed package
origins, build tools, patches, runtime legal tree, final Studio Web and desktop
credits, actual recipient access to corresponding sources and independent
rights decisions on the release candidate. No Docker daemon or Studio Web
build was available here. No public release, source offer or merge.

## Tests

26 packaging tests passed, including refusal of missing or changed inputs,
extra files and existing destinations. Staging and offline verification
passed against the pinned source set. Evidence comparisons ran separately.
The full reactor, physical recovery and independent R3 checks remain open.
