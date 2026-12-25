# Karabakom offline attribution guide

Review status on 25 December 2026 — public distribution on hold.

Keep LICENSE, NOTICE and THIRD-PARTY-NOTICES at the root of this notice
directory. Paths below are relative to that root. Preserve the original
JARs and their internal credits. This guide adds navigation and review
status. It grants no rights and makes no corresponding-source offer.

## Find a component

- Look up the exact JAR name in runtime.json. Each noticeFiles list links
  the credits extracted from the JAR or a shared license text. The
  declared_licenses field records upstream metadata. Consult the selected
  terms in THIRD-PARTY-NOTICES, including the Apache option for Jetty and
  EPL 2.0 for Logback. The latter text is also present at the start of the
  Jakarta Servlet LICENSE.md. The other licenses in that file concern the
  Servlet distribution. Keep the Logback and Jakarta source references.
- For a vocabulary, search semantic.json for its entry or digest. Preserve
  the listed notices with the exact source edition and change record.
  All packaged modules travel with the current image even when inactive.
- If Studio is present, preserve Studio-NOTICES and the original asset
  notices. Keep platform credits with each desktop build.

## Restrictions to review before copying

- FIBO 2026Q3 has per-document credits and licenses/FIBO.txt. Retain the
  original statements. Reconcile upstream origins before splitting files.
- Keep the BIAN derivative, graph evidence, external/bian/NOTICE, both
  license files and distribution-admission.json together. The admitted
  projection covers 18 inputs from release 14.0.0. It excludes raw YAML,
  ISO publications, portal and member materials. No endorsement is implied.
  The checksum index in external/bian/SHA256SUMS refers to the ontology
  JAR's external/bian directory.
- Review OMG and ISO-derived content, W3C and OGC source terms and detached
  matching evidence separately. A packaged checksum does not clear exports.
- Compare licenses/alpine/packages.tsv against the final image. Keep the
  runtime legal tree, package credits and verified corresponding source
  with the distribution as applicable. A list of URLs is insufficient
  evidence of delivery. Verify modular and standalone copies independently.

Record the final artifact digests, source availability, review decisions
and remaining restrictions before any public release.
