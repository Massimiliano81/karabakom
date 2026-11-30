# Semantic metamodel architecture

Owner-approved architecture. The [Core model](semantic-metamodel-core.md) implements the common foundation. The [Asset model](semantic-metamodel-asset.md) specializes Core for digital resources. The [Capability model](semantic-metamodel-capability.md) describes outcomes, offering commitments and contract revisions. The [Data model](semantic-metamodel-data.md) describes dataset and schema histories and revision-owned observation elements. The [Interface model](semantic-metamodel-interface.md) pins technical descriptions to offering and contract revisions. The [Mapping model](semantic-metamodel-mapping.md) records directional claims and revision-specific reviews. The [Governance model](semantic-metamodel-governance.md) qualifies subjects with policy editions, duties, authority, evidence, validation observations and freshness requirements. The runnable baseline is the [foundational engine](analysis/semantic-engine-acceptance.md). The [decision record](adr/0010-capability-centric-metamodel.md), [reuse register](semantic-metamodel-ontology-reuse.md) and [competency questions](semantic-metamodel-competency-questions.md) form part of this design.

## Repository constraints

The root Maven reactor builds the resource JAR in `ontology/karabakom-ontology` and the Java 27 library in `libraries/karabakom-engine`. The ontology module packages the local catalog and vendor trees. The engine houses component fixtures, offline integration and end-to-end acceptance tests. Top-level service directories do not constitute registry or discovery reactor modules.

At Step 13.1 the Turtle root imported the versioned FIBO production entry point and the independent BIAN 0.3.0 entry point. OMG documents enter transitively. The XML catalog maps both root identifiers and chains local vendor catalogs. OntologyResourceLoader reads local resources, OntologyResolver resolves exact catalog names, and OntologyLoader traverses sorted import IRIs with cycle and document limits. A missing required mapping fails bootstrap. Retain the local catalog as the authority even for HTTPS IRIs. Before adding future imports, qualify both ontology and version aliases, transitive closure, packaging and source classification from a standalone JAR.

The 27 records in `catalog/omg-dependency-audit.json` trace imports and referrers. They document dependencies of the distribution, not a required import list for Core. `catalog/sources.json` assigned six foundational families to graphs. The five-family inventory in ADR 0001 predates BIAN. ADR 0004 adds assertion, evidence and diagnostic graphs for nine graphs in the accepted snapshot. Document provenance is indexed separately. A family graph alone cannot identify the originating document of a triple.

ADRs 0002–0003 preserve local read-only SPARQL and scoped concept exploration. ADRs 0005–0006 qualify opt-in OWL Micro reasoning and directional pairwise matching. ADRs 0007–0009 establish explicit SHACL profiles, detached explanations and a facade owning one transactional snapshot. An engine instance has no live registry update path.

## Proposed partition

```mermaid
flowchart LR
  F[FIBO financial terms] --> S[Versioned semantic snapshot]
  B[BIAN functional context] --> S
  O[OMG common concepts] --> S
  N[Native modules and static alignments] --> S
  R[Registry descriptions] --> D[Future discovery]
  S --> D
  V[Publication profiles and validation evidence] --> D
  D --> E[Candidate offerings and evidence]
```

Preserve `ontologies/karabakom.ttl` as the composition entry point. Future native documents belong under `ontologies/metamodel/karabakom-<module>.ttl` with lowercase module names from the table. Sibling resource directories `mappings/`, `shapes/` and `vocabularies/` are reserved for reviewed static alignments, validation profiles and governed code lists. Core and its validation profile are packaged in Step 13.2.

| Module | Purpose and proposed objects | Boundary | Integration and extension |
|---|---|---|---|
| Core | SemanticResource, stable identity, ResourceVersion, label, description, lifecycle and typed semantic reference | Domain and protocol independent. No provider, endpoint or approval workflow | All descriptions share identity and revision conventions. Extend lifecycle schemes with explicit transition policy. |
| Asset | DigitalAsset, Application, SoftwareSystem, SoftwareService, AIAgent and ProviderRole identify accountable software resources | Software identity alone implies neither an offering nor authority | An asset may consume and provide in different contexts. Capability refers to its provider. Extend asset kinds without specializing discovery by consumer type. |
| Capability | Capability describes an achievable outcome. CapabilityOffering commits a provider to a realization. CapabilityContract specifies informational and behavioral obligations | No transport fields, credentials, runtime execution or orchestration | ContractParameter distinguishes required/optional and input/output roles, semantic types, cardinality and units. Preconditions and declared effects distinguish read from change. Add contract profiles as requirements mature. |
| Data | Dataset, DataSchema and DataElement describe observation structure, subject, grain and keys | No ingestion of customer records, balances or payloads | A dataset is a digital asset. Contract slots can cite a specific schema revision or element through Core. Distribution and access descriptions remain future work. |
| Interface | TechnicalInterface, InterfaceOperation, Endpoint, InterfaceSpecification and ProtocolBinding describe access to an exact offering and contract revision | Technical operation names establish no business meaning | One binding model describes REST, MCP and A2A through explicit operation, version, interaction mode and slot correspondence declarations. Extend profiles independently of the outcome. |
| Mapping | A SemanticMapping history records directed source and target identities, context, relation kind, justification, source evidence, reviewer and validation state | No label-driven identity, global equivalence or execution of transformations | Reference any Core subject or external term. Add organization-specific relation policies and review profiles. Governance can qualify mapping authority without importing Mapping. |
| Governance | ResponsibilityAssignment, AuthorityAssertion, AccessRequirement, UsageConstraint, ClassificationAssignment, ValidationObservation and FreshnessRequirement qualify resources or exact revisions | No tokens, credentials or runtime access decisions | Attach records by resource/revision identifier. Record issuer, applicable purpose and validation profile. Extend authority schemes and access requirement vocabularies. |

### Direct native import matrix

Row imports column. A dot means no direct import. No module requires an external domain ontology import. Standard RDF/OWL vocabulary usage and IRI-valued references do not require loading a vendor closure. Optional release alignments may depend on both participants outside this DAG.

| Module | Core | Asset | Capability | Data | Interface | Mapping | Governance |
|---|---|---|---|---|---|---|---|
| Core | . | . | . | . | . | . | . |
| Asset | X | . | . | . | . | . | . |
| Capability | X | X | . | . | . | . | . |
| Data | X | X | . | . | . | . | . |
| Interface | X | . | X | . | . | . | . |
| Mapping | X | . | . | . | . | . | . |
| Governance | X | . | . | . | . | . | . |

```mermaid
flowchart LR
  Asset --> Core
  Capability --> Asset & Core
  Data --> Asset & Core
  Interface --> Capability & Core
  Mapping --> Core
  Governance --> Core
```

Core precedes Asset, Mapping and Governance. Capability and Data can then load independently, followed by Interface. The composition root imports Core, Asset, Capability, Data, Interface, Mapping and Governance, but modules never import it. References across optional modules use stable identifiers. Joint SHACL profiles can check their types when both are in scope.

```mermaid
flowchart LR
  P[Provider asset] -->|publishes| O[Offering]
  O -->|realizes| C[Capability]
  O -->|commits to| K[Contract revision]
  K --> I[Input and output slots]
  K --> A[Preconditions and effects]
  B[Protocol binding revision] -->|exposes| O
  B -->|implements| K
  B --> T[Operation and technical specification]
```

One abstract outcome may have many providers. A provider can publish several offerings of that outcome with different guarantees. Each discoverable offering revision must identify a provider, outcome and contract revision. Multiple bindings may expose it if each satisfies that contract. A binding with weaker guarantees needs a different contract or fails eligibility. A technical schema can change without changing the business outcome.

## Identity and release compatibility

The owner approved `https://karabakom.org/karabakom/ontology/` as the intended permanent base for development. Module namespaces append the lowercase module name and a slash. Core uses `https://karabakom.org/karabakom/ontology/core/` and the prefix `kcore`. The Java package remains `org.karabakom`. Offline loading uses the local catalog. Establish control of the namespace authority before publishing the first immutable public ontology release. See [ADR 0011](adr/0011-native-namespace-authority.md).

Native releases use Semantic Versioning. Append the release identifier and slash to the stable ontology IRI. Published releases such as `core/0.1.0/` are immutable. Development documents such as `core/0.1.0-SNAPSHOT/` may change at the same version IRI. Pin the release manifest and document digests for exact reproduction. Preserve stable term IRIs across compatible releases and issue new terms for incompatible meanings. Existing catalog aliases remain valid.

Give each registry publisher a collision-resistant identifier scope. Use opaque persistent resource IDs, distinct immutable revision IDs and explicit supersession links. A provider URL, tool name or label may change independently. Scope organization-local identifiers to their issuer. Keep abstract capability identity stable only while its outcome retains its meaning. Pin the offered contract revision and each binding revision independently. Record external term IRIs verbatim plus their source ontology version and document digest. Never infer a term IRI by appending a local name to a version IRI.

Review additions for new entailments and shape restrictions. Require an explicit compatibility assessment for changed meanings, narrowed inputs, weakened outputs, new side effects or removed terms. Breaking changes need a successor identity or incompatible major contract release and a migration record. Match only declared, verified compatibility ranges. Revalidate mappings and offerings against changed ontology or shape releases before admission.

## Knowledge boundaries and discovery

```mermaid
flowchart LR
  T[Immutable ontology release and static alignments] --> Q[Pinned read scope]
  R[Mutable registry] -->|freeze revision| Q
  H[Versioned SHACL profiles] --> V[Validation observations]
  Q --> V
  Q --> D[Derived matches and evidence]
  V --> D
```

Keep TBox axioms, external axioms, controlled vocabularies and versioned static alignments release-managed. An alignment expressing a qualified correspondence need not be a logical axiom. SHACL shapes and cross-resource publication requirements have their own versioned validation scope. Registry instances include applications, agents, datasets, contracts, offerings, bindings, organization-specific mappings and governance assertions. Publish immutable registry snapshots from mutable records in a future registry. Keep derived relationships, inferred triples and discovery evidence attributable to their input snapshot and rule version. Never write them back as asserted ontology facts.

Retain configured graph names and role selection. Default ontology union includes ONTOLOGY only. Semantic union adds ASSERTIONS. Evidence and diagnostics require explicit selection. Release immutability applies to graph **content within a snapshot**. The configured family graph name can recur across releases. Future registry graph names, ownership and read admission need a separate decision before integration. Do not silently include registry, shapes or derived facts in existing unions.

OWL uses an open world. An absent input declaration leaves its existence unknown. A cardinality axiom can constrain possible interpretations even when the description supplies no named value. OWL consistency therefore cannot establish operational completeness. Use explicit trusted SHACL shapes on a detached asserted selection for required named relationships, cardinalities, value kinds and cross-resource constraints. Capture profile, selection, completion, conformance and focus coverage separately. Require positive coverage and complete checks for the chosen publication profile. Publication is a policy decision. A published resource can still fail a particular discovery request.

Use scoped asserted identity, typed links, directional hierarchy witnesses and qualified positive OWL Micro observations. Unrestricted OWL consistency and disjointness are undetermined in the current engine. Unsupported or budget-limited reasoning leaves an unknown. Record session scope and limitations where no proof path is available. A review declaration addresses only the specified revision, direction and scope. Governance policy must establish authority before a caller can rely on that declaration. OWL equivalence would create global logical consequences and needs independent axiom review.

### Future request contract

Freeze the normalized request, ontology manifest, registry revision, shape and validation versions, mapping policy, reasoning configuration, evaluation instant, rule version and scope. Use these same inputs for replay, including freshness cutoffs and tie ordering by stable IDs. Preserve explicit unknown and excluded outcomes. A timeout or partial run cannot certify the complete result set.

1. Identify the requested outcome and banking context. A functional domain restricts candidate context. Its membership alone establishes no contract. Accept output meanings that satisfy the required term in the requested direction. For inputs, verify the offering accepts the meaning and representation the caller can supply. Broader output and narrower accepted input both need additional evidence.
2. Check all required slots, units, currency, cardinality, identifier scheme, as-of semantics, preconditions and allowed effects. Consider only mappings with approved direction, compatible context and valid evidence at the pinned instant. Text search may suggest a term for review. Labels and similarity scores cannot establish a match.
3. Check active lifecycle, applicable authority assertion, source lineage and freshness measured from the relevant observation time. Distinguish as-of time from publication time. Match consumer-supported protocol/profile versions, binding contract correspondence and declared authentication prerequisites. Return unresolved prerequisites explicitly.
4. Return offering, provider, contract and eligible binding revisions with per-condition evidence, graph scope, mapping and rule IDs, timestamps and exclusion reasons. Consumers may inspect alternatives without relying on an opaque ranking.

```mermaid
sequenceDiagram
  participant C as Agent or application
  participant D as Future discovery
  participant P as Provider
  C->>D: Outcome, inputs, constraints and supported protocols
  D-->>C: Offering, contract, binding and scoped evidence
  C->>P: Direct request using provider authentication
  P-->>C: Authorized result or access decision
```

The bank's existing authentication and authorization systems decide invocation at the provider. Discovery supplies descriptions only. The caller owns invocation, retries and composition, including combining a customer's loans, principal, risk class and collateral. No registry, adapter, execution, brokerage or orchestration is part of this milestone.
