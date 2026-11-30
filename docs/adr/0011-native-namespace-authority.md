# ADR 0011. Native ontology namespace authority

Status: Accepted by explicit project owner decision, 2026-11-30

## Context

The owner requested a migration from `karabakom.com` to `karabakom.org`. Inspection of the Step 13.2 working tree found the approved destination already in the native ontology, catalog, shapes, queries and fixtures. The request settles release governance without requiring a change in RDF identity.

## Decision

The owner approves `karabakom.org` as the intended permanent authority for development. This supersedes any earlier approval of `karabakom.com`. Establish control of the authority before the first public immutable ontology release. Offline development can proceed independently of domain registration and public dereferencing.

[ADR 0010](0010-capability-centric-metamodel.md) remains accepted. Its seven module namespaces, capability model and Semantic Versioning policy continue to apply. Use the stable base `https://karabakom.org/karabakom/ontology/` and the Core namespace `https://karabakom.org/karabakom/ontology/core/` with prefix `kcore`. Keep term IRIs independent of release versions. Development SNAPSHOT version IRIs may resolve to changing bytes. Pin manifests and document digests for exact replay.

## Consequences

Local catalog resolution remains mandatory. Retain the existing four native aliases, family graph URNs and source paths. There is no repository evidence of a published immutable artifact requiring a legacy alias or bridging axiom. Historical acceptance records retain their original observations. Domain control and public HTTP resolution require separate evidence at release time.
