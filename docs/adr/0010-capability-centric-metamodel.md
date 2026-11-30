# ADR 0010. A capability-centric native semantic metamodel

Status: Accepted by explicit project owner approval, 2026-11-30

## Context

The accepted library can answer scoped questions about loaded terms and their relationships. A caller seeking the dated principal of a specific loan also needs to know which provider accepts its identifier, whether the output describes one loan, and which access path implements that contract. The independent BIAN landscape describes banking responsibilities. FIBO describes financial meaning. Neither identifies an organization's currently available providers.

## Decision

Use a protocol-independent outcome as the discovery subject. Distinguish the provider's offering, its versioned contract and the binding implementing that contract. Model AI agents and traditional applications as consumers or providers through common resource identity and provider roles. Use the seven-module import matrix in the [architecture](../semantic-metamodel.md). Isolate optional alignments from the native module closure.

Pin a knowledge snapshot for each discovery decision. Require scoped, directional semantic evidence and operational validation independently. Publish enough evidence to replay a complete decision. Consumers contact providers directly under existing bank access controls.

## Alternatives considered

| Alternative | Advantage | Reason for decision |
|---|---|---|
| Start from endpoints or tool catalogs | Immediate access metadata | Couples discovery to one protocol and hides differences between technical schemas and business guarantees. |
| Make a BIAN Service Domain the discovery unit | Familiar landscape for banking architects | A domain can cover multiple outcomes and independently deployed providers. It cannot express per-provider contract eligibility. |
| Use a single native ontology importing the entire financial stack | Simple entry point | Forces every user of common identity to load banking dependencies. The existing root can assemble a release while modules stay small. |
| Infer equivalence from labels or review approval | Low mapping effort | Similar balances can refer to different amounts or subjects. Global logical equivalence would escape the reviewer's scope. |

## Consequences and risks

A consumer can find an additional compatible provider by querying the same outcome and constraints. Publishers must maintain separate identities, schema correspondences and validity dates. Incomplete contracts may reduce recall. Preserve “unknown” and expose the missing evidence. Replaying historical decisions costs storage for immutable manifests and registry revisions. Authority conflicts may legitimately yield multiple candidates or an unresolved result. Require an explicit scoped policy before preferring one source. Protocol drift requires binding requalification without destabilizing the abstract capability.

## Open decisions

Before registry design, decide publisher ID governance, graph admission, snapshot retention, authority conflicts and effective-time policy. Before capability publication, select controlled relation kinds, review states, compatibility rules and trusted shapes. Before any protocol profile is adopted, qualify concrete specification versions and payload correspondences. External alignments require candidate-specific semantic and redistribution review.

## Owner approval and release governance

On 2026-11-30 the project owner explicitly approved this ADR, its seven modules and import matrix, capability-centric model, protocol independence, knowledge separation and deterministic discovery principles, and authorized Step 13.2. The subsequent [namespace decision](0011-native-namespace-authority.md) records development approval and the requirement to establish authority control before a public immutable release.

The permanent base is `https://karabakom.org/karabakom/ontology/`. Each module appends its lowercase name and a slash (core, asset, capability, data, interface, mapping, governance). That stable IRI identifies the module and forms its term namespace. Use the prefix `kcore` for Core. Term IRIs retain their meaning across versions.

Append a Semantic Versioning release number and slash for immutable published documents, for example `core/0.1.0/` relative to the base. Development versions such as `core/0.1.0-SNAPSHOT/` may change. The root follows the same rule directly under the base. Exact replay requires a pinned release manifest and document digests. Ontology release names, registry resource revisions and capability contract revisions have independent identities.
