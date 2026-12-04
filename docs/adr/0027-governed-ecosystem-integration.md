# ADR 0027. Admit external metadata through governed registration

**Accepted by the maintainer for Step 24.** External descriptions answer technical questions about an interface. Enterprise meaning, provider ownership and authority to publish come from the installation. Separate acquisition from the installed discovery service so network failures cannot decide semantic results.

| Decision | Consequence |
|---|---|
| D01 | One domain-independent framework, with explicitly compiled adapters and no dynamic third-party loading. |
| D02 | Admit OpenAPI descriptions, external MCP tool catalogs and A2A Agent Cards. |
| D03 | Qualify the entire OpenAPI path through publication before adding either remaining adapter. |
| D04 | Accept explicit annotations and declarative mappings using installed terms and governed selectors. Deterministic processing needs no embedding, probabilistic classifier or LLM. |
| D05 | Apply existing registration, owner checks, validation, independent review where required, approval and publication to every imported candidate. |
| D06 | Keep the external read-only MCP client independent of the three-tool Discovery Server. It may inspect metadata over authorized HTTP. Exclude tools/call, stdio startup and capability execution. |
| D07 | Evaluate semantic publication, freshness and availability independently. External observations cannot establish, renew or replace an authenticated native lease. |
| D08 | Synchronization produces candidate revisions. Retain prior contracts, mappings and publication evidence through changes and withdrawal. |
| D09 | Use protocol clients for interoperability. Frameworks participate in qualification outside the runtime dependency graph. |
| D10 | Studio and authorized management transport share application services. Existing governance owns approval. |
| D11 | Defer AsyncAPI, DCAT/data catalogs, OpenLineage, Eureka, Consul, Kubernetes registries, proprietary connectors, LLM enrichment and dynamic plugins. Public MCP Registry requires separate justification and approval. Exclude gateway, orchestration, execution, infrastructure monitoring and agent-framework roles. |
| D12 | Follow the authorized sequence and qualification gates in the [roadmap](../../ROADMAP.md). |

The maintainer approved the following additional decisions for Step 24.2.

| Decision | Consequence |
|---|---|
| D13 | Place compiled adapter contracts and their application service in the outer Maven module libraries/karabakom-integration. The installation host supplies the existing verifier and storage handle. Protocol implementations require separate increments. |
| D14 | The integration service owns source assignments, normalization receipts and private drafts. Existing registration and governance services retain exclusive semantic admission and publication authority. |
| D15 | The existing TDB2 owner manages private operational state within one Knowledge Store and its transaction and backup lifecycle. Enterprise snapshot membership, public queries and prepared ontology reasoning exclude this state. |

The [assessment](../design/ecosystem-integration.md) proposes internal boundaries. This decision authorizes neither a dependency selection nor a metamodel extension. The [prepared reasoning session](0026-installed-discovery-reasoning-session.md) and [accepted server profile](../analysis/mcp-discovery-server-final-acceptance-closure.md) remain the implementation baseline.

## Maintainer-approved extension for Step 24.3 and subsequent increments

| Decision | Consequence |
|---|---|
| D16 | Resolve exact, authorized environment and mounted-file references at use time. Installation configuration stores references. |
| D17 | Deny outbound destinations by default. Both public and enterprise networks require explicit grants. |
| D18 | Bind each connection to an authorized peer, verify TLS identity and prevent redirects, metadata access and credential forwarding. |
| D19 | Isolate acquisition workers and impose deadlines, concurrency, header and body limits. |
| D20 | Reuse address binding, TLS and credential mechanisms for later purposes. Inference requires separate endpoint, identity, disclosure, payload, model-limit and audit policies. |
| D21 | Ordinary operators can onboard capabilities without specialist knowledge of installed ontologies. |
| D22 | Deliver a Semantic Mapping Assistant combining deterministic suggestions from technical metadata and installed terms with optional assisted proposals. |
| D23 | Support replaceable, installation-configured AI providers. Core discovery and deterministic matching operate independently of AI availability. |
| D24 | Support local and private models. Initial candidates include OpenAI-compatible endpoints, justified Ollama-compatible local deployments, enterprise endpoints and Azure OpenAI subject to an approved profile. Provider selection is open. |
| D25 | Return structured proposals with evidence and explanations. Select ontology identifiers from the installed editions. Reject invented identifiers, verify each candidate reference and require deterministic validation, operator review and existing governance before acceptance. |
| D26 | Reuse approved mappings within their semantic and authorization contexts. Present understandable clarification questions and support efficient review of multiple proposals. |

D23 through D25 supersede D11 solely for governed AI-assisted semantic enrichment within Step 24. All other D11 exclusions retain their original scope. The roadmap sequences these capabilities after OpenAPI integration. Step 25 supplies the operator experience.
