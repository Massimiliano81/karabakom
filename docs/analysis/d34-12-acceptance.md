# D34.12 — Administrative ontology management

**24 December 2026 · ACCEPTED WITH DOCUMENTED LIMITATIONS**

The maintainer accepted D34 for the first release within the demonstrated scope, explicitly including D34.3 and D34.10, and approved D34.11.A. The remaining checks are deferred until before public release. The decision applies to [8543b6cf](https://github.com/Massimiliano81/karabakom/commit/8543b6cf87dd51da0303f16d660f91147e56e633). D34.12 records that decision without changing executable behavior.

**The D34.11 technical result remains NOT PASS.** D34.11.A resolves the observed capacity problem for the tested configuration. The maintainer accepts the residual risk for continued development. This decision authorizes neither a merge nor public release. The next [roadmap](../../ROADMAP.md) item is R1.6, Enterprise Semantic Catalog and Semantic Editor, subject to separate authorization.

## Accepted scope

| Area | Evidence and limits |
|---|---|
| First-release policy | [Production AI remains disabled](ar-10-9-ai-qualification.md#d341k10-release-review). Retain deterministic English-3, governed confirmation and private Triage. |
| D34.2–D34.5 | [Design](d34-2-ontologies.md) and [administrative API](../administrative-ontologies-api.md). Only the Local Administrator can manage ontologies after bootstrap. Native stays protected. Offline installation, customer N-Triples, provenance, English evidence and semantic preview retain their documented constraints. |
| D34.6–D34.7 | [Lifecycle](../administrative-ontologies-api.md#d346-lifecycle-and-dependencies) and [Studio](../administrative-ontologies-api.md#d347-studio-administration). Installation alone leaves an edition inactive. Activation requires dependency review and verified restart. Preserve historical editions and reject unresolved impact. |
| D34.8–D34.10 | [Retail](../multi-domain-packs.md#retail-and-e-commerce), [Energy, IoT and Smart Buildings](../multi-domain-packs.md#energy-iot-and-smart-buildings) and [Healthcare](../multi-domain-packs.md#healthcare) are optional. Manufacturing infrastructure does not imply independent IoT or Buildings attribution. FHIR R5 is a schema projection. Only synthetic RF2 checks are qualified. |
| D34.11 | [Integrated evidence](../multi-domain-packs.md#integrated-qualification) includes two cross-sector configurations, distinct SOSA and FHIR Observation identities, eleven HTTPS starts and the current four-origin rehearsal. The provider rehearsal used its own catalog. |
| D34.11.A | [Focused correction](../multi-domain-packs.md#configurable-shacl-budget) passed 154 Java tests. Industrial with FHIR verified 202,835 distinct triples at an explicit [SHACL budget](../domain-setup.md#shacl-data-budget) of 250,000. The default 200,000 still rejects this combination and preserves the prior lock. The 500,000 configuration ceiling is not a measured capacity guarantee. |

## Checks retained before release

| Boundary | Required follow-up |
|---|---|
| Java and networking | Run a fresh full regression with private IPv4 and Keycloak prerequisites. D34.11 recorded 1,100 passes, five errors and four skips. Check previously blocked methods, including acquisition, supplements and private transport. |
| Studio and desktop | Resolve or explicitly disposition the four failing image comparisons from the 146-pass Flutter run. Complete maintainer visual review, packaged Web and Windows checks including native file selection. Preserve reference images until reviewed. |
| Review and integration | Obtain independent review. Recheck provider publication and consumption in the target sector compositions. Keep the historical `AR72_BATCH=A` authorization failure separate from the passing current four-origin scenario. Retain the production authorization checks. |
| Persistence and capacity | Verify backup, physical failure recovery and upgrade behavior on the release artifacts. Demonstrate safe refusal where a populated registry returns `IMPACT_UNRESOLVED`. Live migration remains unqualified. Measure target workloads before claiming higher capacity. |
| Rights and distribution | Keep actual SNOMED CT use blocked pending licensed access, vendor review and qualification. Resolve the [R2 and R3 obligations](../../ROADMAP.md#d34-micro-roadmap) for provenance, redistribution, corresponding source, credits, modular offline delivery and frozen artifacts. Mandatory holds block public release. |

## Decision checks

D34.12 is a documentation-only review. Reconciled the D34.11 and D34.11.A logs, including the 18 successful setup JVM runs across nine recipes and the four published origins. Rechecked the offline notice inventory with Studio (26 project JARs, 245 ontology sources and 59 pinned runtime dependencies) and reran six synthetic RF2 tests. Both checks passed. Inventory verification does not grant redistribution rights. No fresh full reactor, Flutter suite or independent review is claimed.
