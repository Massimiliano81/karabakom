# Karabakom

**Enterprise Semantic Registry for agentic AI.**

*Make enterprise knowledge discoverable. Make application capabilities understandable. Govern the meaning that connects them.*

Karabakom is an open-source semantic discovery registry that enables AI agents and applications to discover enterprise capabilities, data sources and services by **what they mean and what they do**, rather than by their technical names or endpoints.

It connects enterprise concepts, business capabilities, data contracts and executable interfaces in a unified, governed semantic catalog. Applications, microservices and AI agents register their capabilities automatically, while authorized consumers discover the capabilities they need at runtime.

Karabakom makes enterprise semantics a shared architectural asset rather than knowledge scattered across applications, documentation, integrations and agent prompts.

**Open source · Apache-2.0 · Agent-first · Domain-agnostic · REST · MCP · A2A**

## Why Karabakom?

An AI agent can understand a business question without knowing how an enterprise actually works.

Consider a seemingly simple request:

> Retrieve the outstanding principal of a customer's active loans at the end of the previous month.

An agent must determine what outstanding principal means, which system holds the authoritative information, which capabilities can retrieve it, how to obtain the required identifiers, and whether the returned amount represents a current balance or a historical observation.

An API catalog can tell the agent that an endpoint returns a field named `balance`. It cannot, on its own, establish whether that field represents outstanding principal, an available balance, an accounting balance or a historical snapshot.

This problem is not specific to banking. The same challenge arises in insurance, manufacturing and every organization operating heterogeneous information systems.

### The enterprise semantic debt

Organizations accumulate **semantic debt** whenever the meaning of their data, processes, capabilities and relationships remains implicit, fragmented or embedded in individual implementations.

Traditional integrations compensate for this debt with custom mappings, documentation and application-specific logic. Agentic AI risks reproducing it in system prompts, tool descriptions, orchestration workflows and proprietary knowledge layers.

Every new agent should not have to rediscover how the enterprise works.

Karabakom provides a shared, machine-readable and governed foundation for that knowledge, so that both people and machines can discover and reuse it.

## What Karabakom does

| Capability | Why it matters |
| --- | --- |
| **Semantic discovery** | Find services and data-access capabilities by business meaning, input and output semantics, and applicable constraints. |
| **Enterprise Semantic Catalog** | Maintain a unified vocabulary of canonical business concepts, capabilities and relationships. |
| **Automatic registration** | Let applications, microservices and AI agents introduce their capabilities at startup through a supported registration mechanism. |
| **Semantic association** | Automatically associate provider descriptions and contract elements with existing canonical concepts and capabilities. |
| **Semantic uniqueness** | Reuse existing semantic identities across providers and sources instead of creating duplicates for equivalent meanings. |
| **Governed publication** | Validate and independently confirm semantic associations before making capabilities discoverable. |
| **Runtime awareness** | Distinguish published semantic descriptions from the current availability of provider instances. |
| **Explainable results** | Expose the semantic rationale, provenance, contract revisions and relevant constraints behind discovery matches. |
| **Semantic quality** | Identify incomplete descriptions, ambiguous mappings, contract inconsistencies and gaps in semantic coverage. |

Karabakom is not another API gateway, service mesh, data warehouse, agent orchestration framework or business application. It complements these systems by providing the semantic discovery and governance layer that connects them.

## How it works

```mermaid
flowchart LR
    P[Applications / Services / AI agents] -->|Startup registration| R[Registration and normalization]
    R --> M[Semantic matching and qualification]
    C[(Enterprise Semantic Catalog)] <--> M
    M -->|Complete association| H[Independent confirmation]
    M -->|Incomplete or ambiguous| T[Private Triage]
    H -->|Confirmed| G[(Published Semantic Registry)]
    T -.->|Source correction or governed catalog evolution| R
    A[Authorized AI agent or application] -->|Semantic discovery via REST or MCP| D[Discovery engine]
    G --> D
    C --> D
    D -->|Capabilities, contracts and evidence| A
    A -->|Direct authorized invocation| P
```

### 1. Providers register themselves

At startup, a provider registers its identity and capability descriptions using the appropriate integration mechanism. Karabakom supports native registration, REST/OpenAPI, MCP tool catalogs and A2A Agent Cards and skills.

Karabakom normalizes the acquired metadata into a common semantic metamodel, independently of the original protocol.

Registration is automatic. There is no ordinary manual import workflow for administrators to repeat whenever a service is deployed.

### 2. Karabakom resolves the business meaning

The semantic engine evaluates the provider's descriptions, inputs, outputs and constraints against the complete authorized active Semantic Catalog.

A deterministic matching process identifies existing concepts and capabilities, proposes semantic associations and checks for semantic equivalence, ambiguity and conflicts.

Where an existing semantic identity is established, it is reused. Where equivalence cannot be established, Karabakom does not silently merge concepts or create duplicate active definitions.

### 3. Semantics are qualified and governed

Complete proposed associations undergo automatic technical, semantic, security and governance validation. An authorized independent reviewer confirms the exact semantic association before its first publication.

Once confirmed, Karabakom publishes the qualified capability automatically. Unchanged restarts and additional provider instances can reuse valid confirmation of the same revision, subject to applicable policy and dependency checks.

Incomplete, ambiguous or contradictory registrations remain private in **Triage**. Issues are resolved at the source or through governed evolution of the semantic catalog. Material semantic or contractual changes trigger requalification and, when required, fresh confirmation.

Automatic registration does not mean automatic trust.

### 4. Agents discover capabilities at runtime

An authorized agent submits a semantic discovery request through REST or MCP. Karabakom returns applicable published capabilities, their provider offerings, callable bindings, input and output contracts, and supporting semantic evidence.

The agent can select a suitable offering and invoke the provider directly using the supported protocol and the provider's own authorization mechanism.

Karabakom discovers capabilities. It does not execute them on behalf of the agent or bypass the provider's access controls.

## One enterprise semantic catalog

The Semantic Catalog is the shared vocabulary of the enterprise. It combines three complementary sources within one canonical semantic model:

| Origin | Description |
| --- | --- |
| **Standard-driven** | Concepts and capabilities derived from established domain ontologies and industry reference models. |
| **Enterprise-authored** | Organization-specific concepts, capabilities, relationships and business definitions established under enterprise governance. |
| **Service-driven** | Candidate concepts and capabilities proposed during provider registration when existing definitions do not adequately represent their meaning. |

These are origins of knowledge, not separate semantic silos. New enterprise and service-driven definitions are subject to independent review before becoming active. Semantic uniqueness is enforced across all origins.

### One meaning, multiple implementations

A business capability is not the same thing as its implementation.

For example, `Retrieve Outstanding Loan Principal` can be a single canonical capability realized by several providers:

```text
Canonical capability: Retrieve Outstanding Loan Principal
  |
  +-- Capability offering: Loan servicing system
  |     +-- REST / OpenAPI binding
  |
  +-- Capability offering: Financial data platform
  |     +-- MCP tool binding
  |
  +-- Capability offering: Financial analysis agent
        +-- A2A skill binding
```

Each offering retains its own contract, provenance, temporal semantics, constraints and access mechanism. Offerings can implement the same capability without being interchangeable for every request.

The catalog preserves the distinction between **what something means**, **what a provider offers**, **how it can be accessed**, and **whether it is currently available**.

This allows the enterprise to introduce, replace or scale implementations without redefining its business vocabulary every time.

## Semantic discovery in practice

Imagine an agent needs the outstanding principal as of the previous month-end. Three registered services provide apparently related information:

| Offering | Meaning of returned information |
| --- | --- |
| Loan servicing API | Current outstanding principal |
| Historical loan data service | Outstanding principal at a specified reporting date |
| Accounting service | Accounting carrying amount |

A name-based lookup could return all three. Semantic discovery evaluates their declared business meaning, observation date, input requirements and applicable constraints.

The historical service may satisfy the request; the current balance and carrying amount do not establish an equivalent answer merely because their names or data types are similar.

The discovery response can also expose the identifiers required by the selected contract. An agent may then issue another discovery request to find a capability that supplies those identifiers, before invoking the selected service.

This is not automatic workflow execution. It is the semantic foundation that allows an agent or an orchestration system to construct a workflow from governed enterprise capabilities.

## Domain-agnostic by design

Karabakom uses a universal semantic metamodel extended through independently selectable domain ontology modules. An organization can combine domains within a single installation without creating separate semantic registries.

| Domain | Illustrative use cases |
| --- | --- |
| **Finance and banking** | Discover loan balances, credit exposures, financial instruments, customer information and banking capabilities. |
| **Insurance** | Discover policy information, claims, coverage and insured-risk capabilities. |
| **Industrial and manufacturing** | Discover equipment observations, production status, maintenance capabilities and asset information. |
| **Enterprise-specific domains** | Model proprietary business terminology, data semantics and capabilities independently of external industry standards. |

Karabakom builds on established semantic resources, including [FIBO](https://spec.edmcouncil.org/fibo/), [BIAN](https://bian.org/), BFO, IOF, SAREF and SSN, alongside its own universal vocabulary. FIBO provides financial business semantics; BIAN contributes a banking reference model through a derived OWL representation. Domain coverage depends on the selected ontology composition and enterprise extensions.

**Karabakom hides ontology complexity without hiding business meaning.** Consumers do not need to understand RDF triples, OWL axioms or the internal structure of an industry ontology to perform semantic discovery. Architects and ontology specialists retain access to the underlying semantic model and its provenance when needed.

## Agent-first, not agent-only

Karabakom is designed for AI agents, but its semantic knowledge is not exclusive to AI.

- AI agents discover available enterprise capabilities and their contracts at runtime.
- Data architects govern business vocabulary, data semantics and semantic relationships.
- Enterprise architects map application landscapes to shared business capabilities.
- CTOs and CIOs gain a foundation for reusable, governed enterprise knowledge and reduced semantic duplication.
- Conventional applications and developers use the same discovery infrastructure through supported interfaces.

Karabakom is independent of any particular LLM, AI framework or cloud provider. The core semantic engine does not require an LLM, embeddings or a vector database. Semantic matching and discovery are deterministic and explainable; ambiguous meaning remains explicit instead of being resolved through unsupported guesses.

## How it fits with the agentic ecosystem

| Technology | Its role | Karabakom's complementary role |
| --- | --- | --- |
| REST / OpenAPI | Describe and expose HTTP operations. | Associate operations with governed business meaning. |
| MCP | Expose tools and resources to AI applications. | Discover applicable tool offerings across registered providers by their semantics. |
| A2A | Describe agents and support agent-to-agent interaction. | Discover relevant registered agent skills and their enterprise semantics. |
| Service discovery | Locate service instances and endpoints. | Determine which authorized capability is relevant to the business request. |
| Data catalogs and semantic layers | Document data assets and define analytical business semantics. | Extend discovery to callable business capabilities, provider contracts and their semantic relationships. |

Karabakom does not replace these technologies. It provides a common semantic discovery plane across them.

## Karabakom Studio

Karabakom Studio is the free, internationalized web interface for managing and exploring the enterprise semantic landscape.

It provides access to the published Registry, Semantic Catalog and concept proposals, Triage, semantic quality and coverage, discovery testing, semantic exploration, SPARQL inspection, system health, roles, policies and audit information.

Studio brings semantic governance into an operational workflow without requiring every reviewer to become an ontology engineer or write SPARQL queries.

## Architecture and technology

Karabakom is a modular Java platform built on open Semantic Web standards.

| Technology | Purpose |
| --- | --- |
| Java 27 and Apache Maven | Modular runtime, libraries and provider SDK. |
| [Apache Jena](https://jena.apache.org/) and TDB2 | RDF processing and transactional semantic persistence. |
| [RDF](https://www.w3.org/RDF/) / [OWL](https://www.w3.org/OWL/) | Knowledge representation and scoped semantic reasoning. |
| [SPARQL](https://www.w3.org/TR/sparql11-overview/) | Semantic graph querying and inspection. |
| [SHACL](https://www.w3.org/TR/shacl/) | Structural and semantic contract validation. |
| HTTPS, REST, MCP and A2A | Provider integration and consumer discovery, according to protocol role. |

The architecture separates semantic knowledge, provider contracts, publication governance, runtime leases and discovery. Published descriptions retain versioned provenance and contract identities, while provider availability evolves independently. Access to semantic metadata and discovery results is subject to explicit authorization policies.

## Getting started

### Run Karabakom with Docker Compose

Get the complete Karabakom environment up and running with a single command. The Docker Compose distribution brings together the Semantic Registry, semantic discovery services, persistent storage, Karabakom Studio and the supporting infrastructure required for a working installation.

**Prerequisites:** Docker with Docker Compose and Git.

Clone this repository, open a terminal in its root directory and run:

```bash
docker compose up -d
```

Once the environment is running, open Karabakom Studio using the address specified in the installation guide, configure your enterprise semantic catalog and start registering providers and discovering capabilities.

No local Java or Maven installation is required to run the Docker Compose distribution.

### Build from source

For developers who want to explore, extend or contribute to Karabakom, the source build requires JDK 27 (Eclipse Adoptium Temurin) and Apache Maven.

```bash
mvn clean install
```

See the [installation and domain selection guide](docs/domain-setup.md) for configuration and domain ontology composition.

## Documentation

- [Semantic engine quickstart](docs/semantic-engine.md)
- [Installation and domain selection](docs/domain-setup.md)
- [Universal semantic metamodel](docs/semantic-metamodel.md)
- [Semantic Registry](docs/semantic-registry.md)
- [Semantic Discovery](docs/semantic-discovery.md)
- [Java Provider SDK](docs/provider-sdk.md)
- [Runtime Registry and provider leases](docs/runtime-registry.md)
- [Domain ontology packs](docs/multi-domain-packs.md)
- [Project roadmap](ROADMAP.md)

## Contributing

Karabakom is an independent open-source project. Contributions and architectural feedback are welcome from enterprise and data architects, AI engineers, ontology specialists, developers, researchers and industry practitioners.

Areas of interest include enterprise semantic governance, domain ontology extensions, semantic interoperability, provider integrations, agent discovery use cases, security, testing and documentation.

See the [contributor guide](CONTRIBUTING.md) and [engineering standards](docs/engineering/README.md).

If you are working on agentic AI in a complex enterprise, I would particularly like to hear how you are addressing semantic discovery, shared business vocabulary and the growing problem of semantic debt.

## Contact

For information, architectural discussions, feedback or collaboration:

**Massimiliano Fazzini** — [max.fazzini81@gmail.com](mailto:max.fazzini81@gmail.com)

## License

Karabakom is released under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0). Third-party ontologies and resources remain subject to their own licenses and attribution requirements.

Karabakom is an independent project and is not affiliated with or endorsed by the organizations behind the standards and technologies it uses.

---

*The next challenge for enterprise AI is not simply giving agents more tools. It is giving them a governed understanding of what those tools mean.*
