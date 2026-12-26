# Karabakom

Original Karabakom work is [Apache 2.0](LICENSE). Keep [NOTICE](NOTICE),
[third-party notices](THIRD-PARTY-NOTICES) and applicable upstream terms
with distributions and extracts. See [offline delivery](docs/platform-deployment.md#offline-licenses-and-redistribution)
before copying packages or evidence. Check the [distribution review](docs/analysis/r2-security-licenses.md)
for open release restrictions. To report a suspected vulnerability, follow
[private reporting instructions](SECURITY.md).

## Try a registration and search

[Run the integration demo](examples/integration/README.md) with a disposable HTTPS server.
Submit Native, OpenAPI, MCP and A2A examples, retry each delivery, then find a
published temperature sensor while it is online. No AI provider or personal
credentials are needed. The guide also covers connecting your own application.

## TypeScript consumer preview

Use the [TypeScript SDK](libraries/karabakom-consumer-typescript/README.md) to search from Node.js and inspect contracts over MCP. The [example](libraries/karabakom-consumer-typescript/example.ts) uses a caller-supplied token. Build the preview locally.

## Python provider preview

[Register a Python service](libraries/karabakom-provider-python/README.md) at startup with Native, OpenAPI, MCP or A2A evidence. The [example](libraries/karabakom-provider-python/example.py) saves a receipt for any of the four formats or maintains availability for an already published service.

## Java consumer preview

[Install the Java 27 consumer](libraries/karabakom-consumer-sdk/README.md) to search via REST or MCP and read concepts and contracts via MCP. The [example](examples/consumer-sdk/SearchServices.java) is independent of Spring and the Java Provider SDK.

## Python consumer preview

[Install the Python client](libraries/karabakom-consumer-python/README.md) to search authorized services via REST or MCP and inspect contracts via MCP. The [basic example](libraries/karabakom-consumer-python/example.py) uses an application token. The optional [Luna agent](libraries/karabakom-consumer-python/luna_agent.py) uses machine credentials and OpenAI Agents tools for discovery. No provider is invoked.

## Container deployment preview

For a new local installation, build the image below and supply a trusted localhost certificate. Then use `python3 infrastructure/docker/local.py init` followed by `python3 infrastructure/docker/local.py secret` in a private terminal. See [first local start](docs/platform-deployment.md#first-local-start) for the required files, domain options and restricted administration mode.

Build Server and Studio together from the repository root with `sh infrastructure/docker/build.sh --with-studio` on Linux or macOS, or `./infrastructure/docker/build.ps1 -WithStudio` on Windows. Omit the Studio option for Server alone. Follow the [Compose guide](docs/platform-deployment.md#build-and-start-server-and-studio) to prepare the installation, supply TLS files and enable Studio. The local image is under qualification. Keycloak is optional for the demo.

For a stopped local registry, see [backup and isolated restore](docs/platform-deployment.md#cold-backup-and-isolated-restore). Keep the original installation until recovery has been checked.

**Enterprise Semantic Registry for agentic AI**

*Discover what an enterprise knows. Discover what an enterprise can do.*

## Beyond Data Semantics

Data has meaning. So do enterprise capabilities.

Understanding what a loan is does not tell an AI agent how to originate it, calculate its outstanding principal, restructure its repayment schedule or assess its credit risk.

Each of these operations carries its own business meaning, independently of the application that implements it or the protocol through which it is exposed.

The same applies to the information exchanged between applications and AI agents. Sharing a common communication protocol does not necessarily mean sharing a common understanding of the information being exchanged.

Even when this understanding is explicitly encoded by developers within individual applications or agents, it remains fragmented, implementation-specific and potentially inconsistent across the organization. Such knowledge cannot constitute a unified, authoritative and reusable semantic foundation for the enterprise.

True semantic interoperability requires meaning to be defined, shared and governed independently of the systems and agents that rely on it.

Yet, in most enterprises, this knowledge remains fragmented across application documentation, API contracts, integration layers and individual development teams.

<u>The risk is to re-propose, through profoundly innovative technology, the same silo architectural paradigm that has characterized corporate information systems for decades.</u>

As organizations move towards agentic AI, this fragmentation becomes a new form of architectural debt: **enterprise semantic debt**.


## The New Semantic Debt

In 2018, [David Grover, in *Categories of Debt*](https://www.semanticdebt.com/2018/08/categories-of-debt.html), was already using the term *semantic debt* to describe the cost incurred by an organization when its data models fail to keep pace with the evolution of its business.

Building on this idea and extending it to business processes, application capabilities and the relationships that AI agents must interpret while operating, we can define a new form of semantic debt as **the cumulative cost arising from the failure to formalize, share and govern the meaning of the data, processes, functional capabilities and relationships that characterize an organization.**

This debt grows whenever the knowledge required to interpret the enterprise information system is embedded within a single technological solution, rather than being made explicit, shared and reusable.

While traditional technical debt stems from implementation and architectural decisions that make information systems increasingly difficult to evolve, semantic debt limits the ability to understand, interpret and use those systems correctly.

With the advent of agentic AI, the full implications of this debt are becoming increasingly apparent, potentially creating a structural barrier to the ability of AI agents to understand the enterprise context and operate within it reliably, consistently and at scale.


## From Semantic Knowledge to Semantic Discovery

Karabakom is an open-source Enterprise Semantic Registry designed to bridge the gap between enterprise knowledge and enterprise capabilities.

Its purpose is to enable AI agents to dynamically discover business capabilities through their meaning, rather than through technical names, predefined integrations or application-specific knowledge.

An AI agent should not need to know in advance which application implements a business operation, where it is deployed or which protocol it uses.

It should be able to discover it.

Karabakom brings enterprise concepts, ontologies, functional capabilities and application contracts into a unified, governed semantic registry.

<u>By connecting what an enterprise knows with what it can do, Karabakom provides the semantic foundations for autonomous, interoperable and context-aware AI agents.</u>

Karabakom addresses three fundamental dimensions of enterprise semantics:

- **Data Semantics** — understanding what enterprise information means.
- **Capability Semantics** — understanding what enterprise systems and agents can do.
- **Interaction Semantics** — understanding the meaning of the information exchanged between applications and agents.

**The enterprise defines the meaning. Karabakom enables the discovery. The agent decides how to act.**

## How Karabakom Works

Karabakom transforms the enterprise application landscape into a dynamic, governed and semantically discoverable ecosystem.

```mermaid
flowchart TD

    subgraph Providers["Enterprise Capability Providers"]
        REST["REST / OpenAPI"]
        MCP["MCP Servers"]
        A2A["A2A Agents"]
        NATIVE["Native Services"]
    end

    REST --> REG
    MCP --> REG
    A2A --> REG
    NATIVE --> REG

    subgraph KARABAKOM["Karabakom — Enterprise Semantic Registry"]

        REG["Automatic Provider Registration"]

        subgraph KNOWLEDGE["Enterprise Semantic Knowledge"]
            ONT["Industry Ontologies"]
            ENT["Enterprise Concepts"]
            CAP["Abstract Capabilities"]
        end

        REG --> MATCH["Automatic Semantic Association"]

        ONT --> MATCH
        ENT --> MATCH
        CAP --> MATCH

        MATCH --> VALID["Automatic Qualification"]

        VALID --> HUMAN["Human Semantic Confirmation"]

        HUMAN --> PUB["Governed Capability Publication"]

        PUB --> DISC["Semantic Discovery Engine"]

        SEC["Security and Governance<br/>Zero Trust · Authorization · Auditability"]

        SEC -.-> REG
        SEC -.-> VALID
        SEC -.-> PUB
        SEC -.-> DISC

    end

    STEWARD["Data Engineers<br/>Semantic Stewards"] <--> HUMAN

    DISC <-->|Semantic Discovery| AGENT1["AI Agent A"]
    DISC <-->|Semantic Discovery| AGENT2["AI Agent B"]
    DISC <-->|Semantic Discovery| AGENT3["AI Agent C"]

    AGENT1 <-->|Shared Meaning| AGENT2
    AGENT2 <-->|Shared Meaning| AGENT3

    classDef provider fill:#e8eef8,stroke:#647fa5,color:#20354f
    classDef semantic fill:#e5f3ed,stroke:#57957a,color:#214c38
    classDef governance fill:#fff1dc,stroke:#c59b4e,color:#654a20
    classDef agent fill:#ece8f8,stroke:#8c79b6,color:#40315f

    class REST,MCP,A2A,NATIVE provider
    class ONT,ENT,CAP,MATCH,DISC semantic
    class HUMAN,STEWARD,SEC governance
    class AGENT1,AGENT2,AGENT3 agent
```

### 1. Automatic Registration

Applications, services, MCP servers and AI agents exposing capabilities can automatically register with Karabakom at startup.

Existing applications and emerging AI technologies can participate in the same ecosystem through REST/OpenAPI, MCP, A2A or the Karabakom Native SDK.

There is no need to replace existing enterprise systems or force them to adopt a single communication protocol.

### 2. Automatic Semantic Association

Karabakom analyzes the capabilities exposed by each provider, including their input and output contracts, and associates them with the enterprise semantic catalog.

Industry-standard ontologies and enterprise-specific concepts contribute to a shared semantic foundation.

The semantic engine operates deterministically, without requiring a Large Language Model and without exposing developers to the underlying complexity of ontologies.

### 3. Human-Governed Semantic Qualification

<u>Automation does not mean uncontrolled semantic growth.</u>

Every new semantic association undergoes automatic technical, semantic and security validation.

Authorized data engineers and semantic stewards independently review and confirm the proposed associations before their first publication.

Unchanged provider registrations can reuse valid previous confirmations, while material changes undergo renewed qualification.

The organization remains in control of its semantic knowledge, preventing ambiguity, inconsistency and the uncontrolled proliferation of equivalent concepts.

### 4. Dynamic Semantic Discovery

Once qualified and published, capabilities become discoverable by authorized AI agents.

Through Karabakom, agents can:

- Discover enterprise capabilities through their business meaning.
- Identify the applications, services and agents that provide them.
- Retrieve the technical contracts required for their invocation.
- Understand the semantic meaning of inputs and outputs.
- Explore relationships between enterprise concepts.
- Identify potentially compatible capabilities across different applications and protocols.
- Discover new capabilities as the enterprise ecosystem evolves.

An AI agent does not need to be explicitly configured with every available enterprise capability.

As new capabilities are registered, qualified and published, agents can discover them dynamically at runtime, whenever they are needed.

Karabakom enables a transition from agents designed around a predefined set of tools to agents capable of autonomously navigating an evolving enterprise application ecosystem.

### 5. Semantic Interoperability Between Agents

The ability of two AI agents to communicate through a common protocol does not necessarily mean that they share the same understanding of the information they exchange.

Technical interoperability does not guarantee semantic interoperability.

**Protocols enable agents to communicate. Shared semantics enable agents to understand each other.**

Karabakom addresses this challenge by associating not only enterprise capabilities, but also their input and output contracts, with a shared and governed semantic catalog.

Consider two independently developed AI agents:

| Provider | Contract field | Shared semantic concept |
|---|---|---|
| Loan Management Agent | `outstandingBalance` | OutstandingLoanPrincipal |
| Credit Risk Agent | `residualPrincipal` | OutstandingLoanPrincipal |

Although the two agents use different technical terminology, Karabakom enables them to discover that their contracts refer to the same business concept.

Conversely, two applications may expose fields with identical names but fundamentally different meanings.

| Provider | Contract field | Semantic concept |
|---|---|---|
| Loan Management | `balance` | OutstandingLoanPrincipal |
| Account Management | `balance` | AccountingBalance |
| Payment Management | `balance` | AvailableBalance |

Karabakom makes these semantic differences explicit, reducing the risk of misinterpretation and incorrect capability composition.

Agents can leverage this shared semantic foundation to identify compatible capabilities, interpret exchanged information and build dynamic collaborations across independently developed systems.

Semantic compatibility does not replace technical contract validation, but provides an essential foundation for it.

Karabakom does not act as a communication intermediary. Applications and agents continue to communicate directly through their respective protocols.

The objective is not to impose a common technical language, but to establish a common business meaning.

### 6. Security and Trust by Design

Enterprise autonomy requires enterprise control.

Karabakom is designed around Zero Trust principles, authenticated provider identities, fine-grained authorization, governed publication and auditable semantic decisions.

Security and governance are cross-cutting architectural concerns throughout the entire capability lifecycle, from provider registration to semantic discovery.

Discovery and execution remain strictly separated.

Discovering a capability does not automatically grant permission to execute it.

The result is an ecosystem in which applications and AI agents can evolve independently while operating within a shared, secure and human-governed semantic foundation.

## Core Principles

| Principle | Description |
|---|---|
| **Beyond Data Semantics** | Enterprise capabilities and exchanged information have meaning, just as enterprise data does. |
| **Semantic Capability Discovery** | Discover business functionality through its meaning. |
| **Dynamic Discovery** | Discover newly published capabilities at runtime. |
| **Universal Discovery** | Discover capabilities independently of their communication protocols. |
| **Semantic Interoperability** | Establish a shared understanding across applications and AI agents. |
| **Deterministic Discovery** | Reproducible, explainable semantic discovery without LLM dependencies in the core. |
| **Human-Governed Semantics** | Keep enterprise semantic knowledge under authorized human supervision. |
| **Ontology Complexity Abstraction** | Leverage formal ontologies without requiring every developer to become an ontology specialist. |
| **Security by Design** | Protect semantic knowledge and capability discovery through authentication, authorization and governance. |
| **Agent-first, not agent-only** | Designed for agentic AI, accessible to traditional applications. |
| **Cloud Agnostic** | Independent of specific cloud providers and AI model vendors. |

---

**Automatic registration. Governed semantics. Autonomous discovery. Shared understanding.**

**Human-governed knowledge. Machine-discoverable capabilities.**

