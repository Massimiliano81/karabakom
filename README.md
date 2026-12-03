# Karabakom

Karabakom is an independent, domain-agnostic, Apache-2.0 semantic platform for describing the capabilities of applications, services and AI agents. Its Java engine loads locally packaged ontologies, queries selected graphs and validates versioned resource descriptions. The universal metamodel has seven modules. The default engine opens the native metamodel. Administrators can select banking, manufacturing and limited insurance compositions from separate ontology distributions.

The [metamodel guide](docs/semantic-metamodel.md) explains how to describe and inspect a provider commitment. The [final acceptance record](docs/analysis/semantic-metamodel-final-acceptance.md) records the verified baseline for future Registry and Discovery development.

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

- **Financial concepts** â€” what data and business entities mean.
- **Banking capabilities** â€” what financial applications and services do.
- **Technical interfaces** â€” how those capabilities can be accessed.
- **AI agents** â€” how autonomous and assisted systems can discover relevant capabilities at runtime.

The long-term goal is to support more interoperable and discoverable financial ecosystems without requiring institutions to replace their existing applications, data models or integration infrastructure.

Karabakom is not intended to become another core banking platform, API gateway or enterprise service bus. It is designed to complement existing infrastructure with a semantic layer.

## Core principles

| Principle | Description |
| --- | --- |
| Agent-first, not agent-only | Designed for runtime discovery by AI agents, while remaining accessible to conventional applications and developers. |
| Standards-based | Builds on established financial and Semantic Web standards where applicable. |
| Meaning before implementation | Describes what a capability means independently of its technical interface. |
| Protocol independence | Represents REST, MCP and A2A bindings against the same offering and contract identities. |
| Explainable discovery | Matches should expose their semantic rationale, provenance and relevant constraints. |
| Non-invasive integration | Existing systems retain responsibility for business execution, authentication, authorization and data access. |
| Open and extensible | Supports evolving ontologies, domain-specific mappings and additional providers without requiring a single proprietary financial model. |

## Architecture

Applications can open the native engine directly or start a configured installation from an accepted composition lock. See the [installation guide](docs/domain-setup.md).

```mermaid
flowchart LR
    SDK[Java Provider SDK] -->|Client Credentials| IDP[External identity provider]
    SDK -->|HTTPS registration v1| I[Authorized registration inbox]
    SDK -->|HTTPS runtime v1| RT[Provider-scoped leases in memory]
    Client[Authorized consumer] -->|HTTPS semantic request| Discovery[Semantic Discovery]
    PDB -->|Granted current and pinned facts| Discovery
    RT -->|Exact lease observation| Discovery
    Discovery -->|Contract and binding| Client
    Client -->|Direct invocation with provider authorization| Provider[Provider endpoint]
    PDB -->|Current published revision pins| RT
    I -->|Validated and approved plan| PDB
    N[Seven native ontology modules] --> S[Selected native schema]
    A[Enterprise definitions] --> PDB[Transactional TDB2 store]
    PDB -->|Selected immutable snapshot| G[Asserted graph]
    S --> G
    G --> Q[SPARQL inspection]
    G --> V[SHACL validation]
    P[Selected shape recipe] --> V
    N --> R[Banking-inclusive aggregate root closure]
    F[FIBO and BIAN roots] --> R
    R --> E[Explicit historical banking snapshot]
    K[Banking, manufacturing and insurance recipes] --> Y
    Y[Administrator YAML] --> T[Setup library]
    D[Local distribution metadata] --> T
    T --> L[Accepted JSON lock]
    L --> B[Verified configured startup]
    B --> G
    B -->|Exact composition identity| PDB
```

The future Discovery service will use resource descriptions to evaluate a request. Callers remain responsible for provider invocation and access control.

### Semantic foundations

| Foundation | Role in Karabakom |
| --- | --- |
| [FIBO](https://spec.edmcouncil.org/fibo/) â€” Financial Industry Business Ontology | Provides a vocabulary for financial entities, instruments, contracts, parties and related business concepts. |
| [BIAN](https://bian.org/) â€” Banking Industry Architecture Network | Provides an industry reference model for banking service domains and business capabilities. Karabakom uses an OWL representation derived from BIAN artifacts. |
| Karabakom vocabulary and semantic mappings | Describes provider commitments, data, technical bindings, qualified mapping revisions and governance declarations. |
| RDF, OWL and SPARQL | Provide the foundation for knowledge representation, graph exploration and querying. |
| SHACL | Provides a standards-based foundation for validating graph structures and semantic metadata. |

FIBO and BIAN serve complementary purposes: FIBO helps describe **what financial information means**, while BIAN helps describe **which banking capabilities are associated with that information**. Explicit mappings are needed to connect them; loading both models alone does not establish semantic interoperability.

## Features and project status

### Semantic foundation â€” implemented

- Seven native ontology modules, twelve SHACL recipes, optional banking alignments and executable banking and manufacturing scenarios.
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

Authenticated providers can submit semantic descriptions for scoped operator review and transactional publication. [Governed Semantic Registry](docs/semantic-registry.md)

External Java providers can author a description, submit it over HTTPS and recover its durable receipt after restart. [Java Provider SDK](docs/provider-sdk.md)

Published providers can register replicas and renew server-issued leases through the same HTTPS service. Availability identifies an exact published snapshot and expires independently of semantic history. [Runtime Registry](docs/runtime-registry.md)

### Semantic discovery

The HTTPS discovery operation evaluates published capabilities and exact contracts under explicit consumer grants. It returns established, conditional and incompatible outcomes with revision-scoped evidence. A separately authorized client can use the discovered binding to contact the provider. The registry supports authenticated mapping review. A consumer can use an independently approved directional EXACT mapping between typed selectors, including an exact contract parameter or schema element and a version-qualified ontology citation. Grouped observations retain their historical schema pins, and consumers can request a fixed aggregation duration and independently attested authority. [Discovery guide](docs/semantic-discovery.md)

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

Inspect the declared mapping direction, observation grain, temporal basis, review and supporting evidence before relying on a correspondence. Similar names alone are not sufficient to establish equivalence.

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

- Eclipse Adoptium Temurin JDK 27.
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
  config/
  libraries/karabakom-engine/
  libraries/karabakom-setup/
  libraries/karabakom-persistence/
  libraries/karabakom-security/
  libraries/karabakom-registration/
  libraries/karabakom-registry/
  libraries/karabakom-runtime/
  libraries/karabakom-discovery/
  libraries/karabakom-provider-sdk/
  examples/provider-sdk/
  ontology/
    pom.xml
    karabakom-ontology/
    karabakom-ontology-fibo/
    karabakom-ontology-bian/
    karabakom-ontology-omg/
    karabakom-ontology-banking-alignments/
    karabakom-ontology-bfo/
    karabakom-ontology-iof/
    karabakom-ontology-saref/
    karabakom-ontology-ssn/
    karabakom-ontology-insurance/
  pom.xml
```

See the [ontology selection and migration guide](ontology/karabakom-ontology/README.md) for catalog names, import dependencies and packaged consumer checks.

The [multi-domain pack inventory](docs/multi-domain-packs.md) records the industrial import closure and the limits of insurance coverage.

## Technology stack

| Technology | Purpose |
| --- | --- |
| Java | Core implementation |
| Apache Maven | Multi-module build and dependency management |
| [Apache Jena](https://jena.apache.org/) | 6.3.0 RDF datasets, SPARQL and SHACL, with TDB2 and upstream Thrift 0.25.0 |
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
- [x] Universal semantic metamodel and reference scenarios
- [x] Optional release-managed banking alignment collection
- [x] Physically separate and organize sector-specific ontology resources
- [x] File-based Domain Setup
- [x] [Banking Domain Pack](docs/banking-domain-pack.md)
- [x] [Enterprise ABox persistence](docs/enterprise-persistence.md)
- [x] [Step 18.1 â€” Multi-Domain Security Foundation](docs/provider-security.md)
- [x] [Step 18.2 â€” Secure Semantic Registration API](docs/registration-api.md) (accepted local intake)
- [x] [Step 18.3 â€” Security remediation and platform hardening](docs/analysis/platform-hardening-verification.md)
- [x] [Step 19 â€” Governed Semantic Registry](docs/semantic-registry.md)
- [x] [Step 20 â€” Java Provider SDK](docs/provider-sdk.md) ([verification report](docs/analysis/provider-sdk-verification.md))
- [x] [Step 21 â€” Runtime Registry](docs/runtime-registry.md) ([verification report](docs/analysis/runtime-registry-verification.md))
- [x] [Step 22 — Semantic Discovery](docs/semantic-discovery.md). First functional milestone accepted. [Corrective verification](docs/analysis/semantic-discovery-completion-verification.md) [Step 22.2 status](docs/analysis/semantic-discovery-governance-completion-verification.md)
  - [x] [Step 22.3 â€” Authenticated Semantic Review](docs/analysis/semantic-review-verification.md)
  - [x] Step 22.4 â€” Governed Mapping Compatibility. [Original verification](docs/analysis/governed-mapping-compatibility-verification.md) Â· [Step 22.4.1 â€” Authenticated Mapping Selector Coverage](docs/analysis/authenticated-mapping-selector-verification.md)
  - [x] Step 22.5 â€” Grouped Contract & Historical Schema Compatibility ([verification](docs/analysis/grouped-contract-compatibility-verification.md))
  - [x] Step 22.6 — Aggregation Interval Metamodel Extension ([verification](docs/analysis/aggregation-duration-verification.md))
  - [x] Step 22.7 — Governance & Authority Qualification ([verification](docs/analysis/governance-authority-qualification-verification.md))
  - [Step 22.8 final acceptance](docs/analysis/semantic-discovery-final-acceptance.md) failed raw index preservation.
  - [Step 22.8.1 closure](docs/analysis/semantic-discovery-final-acceptance-closure.md) failed raw index preservation in the isolated checkout.
  - [x] [Step 22.8.2 definitive acceptance closure](docs/analysis/semantic-discovery-final-acceptance-closure-2.md)
- [ ] OpenAPI ingestion
- [x] Semantic matching and explainable discovery
- [x] Semantic discovery REST API
- [x] Multi-provider banking proof of concept (deterministic HTTPS consumer)
- [ ] MCP interface and A2A descriptor integration

The first milestone qualified agent-facing discovery. The deterministic HTTPS proof discovers and invokes a fourth banking provider with the same structured request and consumer code. Actual LLM-agent interoperability remains unqualified. [Acceptance report](docs/analysis/semantic-discovery-final-acceptance-closure-2.md)

Approved next phases

- [ ] Step 23 — MCP Discovery Server
- [ ] Step 24 — Ecosystem Integration
- [ ] Step 25 — Karabakom Studio
- [ ] Step 26 — Production Readiness
- [ ] Step 27 — Karabakom Demo (independent repository)
- [ ] Step 28 — First Public Release

### Agentic Engineering Governance

This permanent engineering workstream runs independently of the functional milestones. Its scope and authority are defined in the [engineering standards](docs/engineering/README.md).

- [x] AEG.1 — Governance Design
- [x] AEG.2 — Engineering Standards Foundation
- [x] AEG.3 — Agent Skills
- [x] AEG.4 — AGENTS.md and Skill Routing
- [x] AEG.5 — Contributor Guidance and Agent Interoperability
- [x] AEG.6 — [Governance Validation](docs/analysis/agentic-governance-validation.md)
- [ ] AEG.7 — Operational Evaluation
- [ ] AEG.8 — Automated Quality Gates

## Contributing

Karabakom welcomes contributions from developers, financial domain specialists, ontology engineers, researchers and anyone interested in semantic interoperability.

Contributions may include:

- Ontology and semantic mapping improvements.
- Java engine development and automated tests.
- Banking capability models and integration examples.
- Documentation, architectural feedback and use cases.
- Bug reports and feature proposals.

See the [contributor guide](CONTRIBUTING.md) for issue reporting, change proposals and pull requests. The [Engineering Standards](docs/engineering/README.md) apply to all contributions.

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
