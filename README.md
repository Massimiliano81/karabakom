# Karabakom

**Semantic Core for Financial Ecosystems**

Connecting financial data, applications and AI agents through semantics.

Karabakom is an independent, open-source Java project designed to provide a common semantic foundation for financial systems. It brings together financial ontologies, banking industry models and knowledge graph technologies to enable applications and AI agents to discover and understand data, APIs and business capabilities across heterogeneous environments.

> Agent-first, not agent-only.

Karabakom is under active development. Its initial focus is **semantic discovery**, rather than service orchestration or execution.

## Table of contents

- [Motivation](#motivation)
- [Vision](#vision)
- [Core principles](#core-principles)
- [Architecture](#architecture)
- [Features and project status](#features-and-project-status)
- [Use cases](#use-cases)
- [Getting started](#getting-started)
- [Technology stack](#technology-stack)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [License](#license)
- [Acknowledgements](#acknowledgements)

## Motivation

Financial institutions operate complex ecosystems composed of core banking platforms, payment systems, risk engines, regulatory reporting solutions, customer management applications and many other specialized services.

Although these systems can communicate through APIs, events and data exchanges, they often describe the same business concepts using different terminology, structures and identifiers. Understanding what a service actually provides still requires prior knowledge, documentation and system-specific integration logic.

This becomes particularly important as AI agents enter financial ecosystems. An agent may understand a business request but lack the knowledge required to identify the appropriate application, dataset or API.

Karabakom explores a different approach: making financial capabilities discoverable by their **business meaning**, rather than only by their technical identifiers.

## Vision

Karabakom aims to establish a shared, machine-readable semantic layer connecting:

- **Financial concepts** — what data and business entities mean.
- **Banking capabilities** — what financial applications and services do.
- **Technical interfaces** — how those capabilities can be accessed.
- **AI agents** — how autonomous and assisted systems can discover relevant capabilities at runtime.

The long-term goal is to support more interoperable and discoverable financial ecosystems without requiring institutions to replace their existing applications, data models or integration infrastructure.

Karabakom is not intended to become another core banking platform, API gateway or enterprise service bus. It is designed to complement existing infrastructure with a semantic layer.

## Core principles

| Principle | Description |
| --- | --- |
| Agent-first, not agent-only | Designed for runtime discovery by AI agents, while remaining accessible to conventional applications and developers. |
| Standards-based | Builds on established financial and Semantic Web standards where applicable. |
| Meaning before implementation | Describes what a capability means independently of its technical interface. |
| Protocol independence | Aims to represent APIs and agent capabilities through a common semantic model, independently of their access protocol. |
| Explainable discovery | Matches should expose their semantic rationale, provenance and relevant constraints. |
| Non-invasive integration | Existing systems retain responsibility for business execution, authentication, authorization and data access. |
| Open and extensible | Supports evolving ontologies, domain-specific mappings and additional providers without requiring a single proprietary financial model. |

## Architecture

The following diagram illustrates the target architecture of the first semantic discovery milestone. It includes components that are still planned or under development.

```mermaid
flowchart TB
    A[AI Agents] --> D[Semantic Discovery API]
    B[Applications and Developers] --> D
    subgraph K[Karabakom Semantic Core]
        D --> M[Semantic Matching and Discovery]
        M --> R[Semantic Capability Registry]
        M --> G[Knowledge Graph]
        R --> G
        G --> F[FIBO - Financial Concepts]
        G --> I[BIAN - Banking Capabilities]
        G --> C[Karabakom Vocabulary and Mappings]
    end
    O[OpenAPI Contracts] -.-> R
    P[Agent Capability Descriptors] -.-> R
    A -. Direct invocation .-> S[Existing Financial Services]
    B -. Direct invocation .-> S
    S -. Capability metadata .-> R
```

Karabakom is designed to return capability metadata, technical contracts, required inputs, outputs, constraints and the rationale behind a match. The calling application or agent remains responsible for invoking the selected provider directly using the institution's existing security and integration mechanisms.

### Semantic foundations

| Foundation | Role in Karabakom |
| --- | --- |
| [FIBO](https://spec.edmcouncil.org/fibo/) — Financial Industry Business Ontology | Provides a vocabulary for financial entities, instruments, contracts, parties and related business concepts. |
| [BIAN](https://bian.org/) — Banking Industry Architecture Network | Provides an industry reference model for banking service domains and business capabilities. Karabakom uses an OWL representation derived from BIAN artifacts. |
| Karabakom vocabulary and semantic mappings | Intended to connect financial concepts, banking capabilities and provider-specific technical descriptions. |
| RDF, OWL and SPARQL | Provide the foundation for knowledge representation, graph exploration and querying. |
| SHACL | Provides a standards-based foundation for validating graph structures and semantic metadata. |

FIBO and BIAN serve complementary purposes: FIBO helps describe **what financial information means**, while BIAN helps describe **which banking capabilities are associated with that information**. Explicit mappings are needed to connect them; loading both models alone does not establish semantic interoperability.

## Features and project status

### Semantic foundation — implemented

- Ontology source configuration and catalog-based resolution.
- Recursive ontology loading and import resolution.
- Integration of FIBO and its supporting ontologies.
- Integration of a BIAN-derived OWL ontology.
- RDF knowledge graph based on Apache Jena datasets.
- Named graph isolation and ontology provenance.
- SPARQL query engine supporting SELECT, ASK, CONSTRUCT and DESCRIBE queries.
- Concept exploration, including class hierarchies, properties, individuals and provenance.
- Explicit scoped OWL Micro reasoning, directional semantic matching, local SHACL validation and detached explanations.
- A closeable Java entry point for the packaged foundational library. [Semantic Engine quickstart](docs/semantic-engine.md)

### Semantic discovery — planned or under development

- Protocol-independent representation of data, APIs and agent capabilities.
- Semantic mappings between financial concepts, banking capabilities and provider-specific interfaces.
- Capability registration and metadata validation.
- OpenAPI contract ingestion and semantic annotation.
- Explainable capability matching and discovery.
- REST-based discovery interface.
- Future Model Context Protocol (MCP) exposure and support for Agent2Agent (A2A) capability descriptors.

Service invocation, message brokering and workflow orchestration are outside the scope of the initial discovery milestone.

## Use cases

The following examples illustrate the intended capabilities of Karabakom once the semantic discovery layer is available. They are not a claim that the current implementation can already execute these scenarios.

### Discover financial data

An application or AI agent needs to identify the source of a customer's outstanding loan balance without knowing the underlying system, database schema or API endpoint in advance.

Karabakom would discover semantically annotated providers associated with the requested financial concept and return their technical access descriptions.

### Discover banking capabilities

An agent needs to identify which services can retrieve account information, assess credit exposure or obtain customer information across multiple banking platforms.

Karabakom would use banking capability descriptions and financial concept mappings to identify relevant registered services.

### Support cross-system interoperability

Different applications use names such as `outstandingPrincipal`, `remainingCapital` or `loanBalance` for related financial values.

Validated semantic mappings can establish whether these fields refer to equivalent concepts or differ in meaning, scope or calculation. Similar names alone are not sufficient to establish equivalence.

### Enable runtime agent discovery

An AI agent receives the business request:

> Retrieve the outstanding principal for customer 12345's active loans.

A target discovery flow would be:

1. The agent translates the request into a structured semantic discovery query.
2. Karabakom identifies relevant financial concepts and banking capabilities.
3. The registry returns matching providers, contracts, input requirements and match explanations.
4. The agent selects and directly invokes an authorized provider.
5. The provider returns the requested information, subject to existing access controls.

A newly registered provider should become discoverable without changing the agent's code or prompt, provided the agent already supports its invocation mechanism.

## Getting started

### Prerequisites

- A JDK compatible with the project's Maven configuration.
- Apache Maven.
- Git.

### Clone the repository

Clone this repository using the URL provided by GitHub and open a terminal in its root directory.

### Build and test the semantic engine

```bash
mvn clean install -pl libraries/karabakom-engine -am
```

This command builds the semantic engine and its required Maven reactor modules, including the configured tests.

### Project structure

The core module locations are:

```text
karabakom/
├── libraries/
│   └── karabakom-engine/       # Semantic engine
├── ontology/
│   └── karabakom-ontology/     # Ontologies, catalogs and semantic resources
└── pom.xml                    # Parent Maven configuration
```

The repository is evolving; additional modules and documentation may be introduced as the semantic discovery layer is developed.

## Technology stack

| Technology | Purpose |
| --- | --- |
| Java | Core implementation |
| Apache Maven | Multi-module build and dependency management |
| [Apache Jena](https://jena.apache.org/) | RDF datasets, knowledge graphs, SPARQL and SHACL tooling |
| [RDF](https://www.w3.org/RDF/) / [OWL](https://www.w3.org/OWL/) | Semantic knowledge representation |
| [SPARQL](https://www.w3.org/TR/sparql11-overview/) | Knowledge graph querying |
| [SHACL](https://www.w3.org/TR/shacl/) | RDF graph validation |
| FIBO | Financial domain semantics |
| BIAN | Banking capability semantics |

## Roadmap

- [x] Ontology loading, catalogs and recursive import resolution
- [x] FIBO integration
- [x] RDF knowledge graph and named graph management
- [x] SPARQL query engine
- [x] Concept explorer
- [x] BIAN ontology integration
- [ ] Karabakom semantic capability model
- [ ] Financial concept and banking capability mappings
- [ ] Capability registry and OpenAPI ingestion
- [ ] Semantic matching and explainable discovery
- [ ] Semantic discovery REST API
- [ ] Multi-provider banking proof of concept
- [ ] MCP interface and A2A descriptor integration

The first major milestone is a proof of concept in which an AI agent discovers and invokes capabilities exposed by multiple simulated banking applications without prior knowledge of their specific APIs. Registering an additional compatible provider should not require changes to the agent's code or prompt.

The roadmap is indicative and may evolve as the project matures.

## Contributing

Karabakom welcomes contributions from developers, financial domain specialists, ontology engineers, researchers and anyone interested in semantic interoperability.

Contributions may include:

- Ontology and semantic mapping improvements.
- Java engine development and automated tests.
- Banking capability models and integration examples.
- Documentation, architectural feedback and use cases.
- Bug reports and feature proposals.

For substantial changes, open a GitHub issue to discuss the proposed approach before submitting a pull request. Contributions should include appropriate tests and documentation and follow the project's coding conventions, including SPDX license identifiers and English Javadoc for public APIs.

## License

Karabakom is intended to be distributed under the **Apache License, Version 2.0**. See the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) for its terms.

Third-party ontologies, specifications and other external resources remain subject to their respective licenses and attribution requirements. The project's license does not override those terms.

## Acknowledgements

Karabakom builds upon the work of the Semantic Web and financial industry standards communities, including:

- The Financial Industry Business Ontology (FIBO) community.
- The Banking Industry Architecture Network (BIAN).
- The Apache Jena community.
- The World Wide Web Consortium (W3C).

Karabakom is an independent project. It is not an official implementation of, endorsed by, or affiliated with any of these organizations.

---

**Karabakom — Connecting financial data, applications and AI agents through semantics.**
