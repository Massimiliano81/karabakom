# Karabakom — Enterprise Semantic Registry for Agentic AI

Karabakom is an independent, Apache-2.0, domain-agnostic semantic platform. Its retained foundations model enterprise meaning and support governed, authorization-aware discovery of provider capabilities. The project is undergoing architectural refactoring; the previous roadmap is [suspended](ROADMAP.md), the consolidated semantic platform architecture is approved under [ADR 0032](docs/adr/0032-consolidated-semantic-platform-architecture.md), and a replacement development roadmap has not been approved.

## Retained capabilities

- A universal RDF/OWL semantic metamodel, Apache Jena graph and reasoning services, SHACL validation, SPARQL/ARQ queries and Semantic References.
- Offline ontology loading, editions and composition, with independently selectable FIBO, BIAN, Insurance and Industrial domain resources.
- Deterministic English-3 semantic matching with grounding, ambiguity and explanatory evidence.
- TDB2 transactions, named graphs, immutable revisions, ownership, restart and recovery primitives.
- OAuth2/JWT authentication, local RBAC and namespace grants, audit, and authorization-aware semantic discovery through REST and MCP.
- Provider identities and leases, a Java provider SDK, and bounded OpenAPI, MCP and A2A contract acquisition and normalization. Native registration and governance/catalog primitives remain available through their supported interfaces.

Manual import, mapping and publication orchestration from the previous roadmap has been removed. The AR.7 Unified Registration Lifecycle functional and performance implementation checkpoint is accepted; [AR.7.1 test suite reengineering](docs/analysis/ar-7-1-test-suite-reengineering.md) is accepted with documented limitations. AR.7.2 Full Qualification and Independent Review is authorized and in progress. AR.7 remains in progress until that gate passes. Karabakom Studio is not part of the current implementation.

## Source and build

Java libraries are in [libraries/](libraries/), ontology distributions in [ontology/](ontology/), and qualification harnesses in [tests/](tests/). Use Eclipse Adoptium Temurin JDK 27 and Apache Maven from the repository root:

```bash
mvn -B -pl libraries/karabakom-engine -am test
```

The complete retained-suite and packaged qualification are governed by the [testing strategy](docs/engineering/testing-strategy.md). [Installation and domain selection](docs/domain-setup.md), [semantic metamodel](docs/semantic-metamodel.md), [security](docs/provider-security.md), [persistence](docs/enterprise-persistence.md), [discovery](docs/semantic-discovery.md), and [provider SDK](docs/provider-sdk.md) describe their respective retained boundaries. Historical acceptance records in [docs/analysis/](docs/analysis/) describe earlier checkouts and must not be used as current acceptance evidence.

## Contributing and license

See [CONTRIBUTING.md](CONTRIBUTING.md) and the [engineering standards](docs/engineering/README.md). Karabakom is licensed under [Apache-2.0](LICENSE). Third-party ontologies and resources retain their own licenses, notices and attribution requirements. Karabakom is independent of, and is not endorsed by, the organizations behind those resources.

For project discussion, contact [Massimiliano Fazzini](mailto:max.fazzini81@gmail.com).
