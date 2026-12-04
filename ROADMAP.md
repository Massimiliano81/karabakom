# Roadmap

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
- [ ] External MCP catalog and A2A descriptor integration

The first milestone qualified agent-facing discovery. The deterministic HTTPS proof discovers and invokes a fourth banking provider with the same structured request and consumer code. Actual LLM-agent interoperability remains unqualified. [Acceptance report](docs/analysis/semantic-discovery-final-acceptance-closure-2.md)

Step 23 is accepted for the [three-tool discovery profile](docs/analysis/mcp-discovery-server-final-acceptance-closure.md).

Approved phases

- [x] Step 23 — MCP Discovery Server
- [ ] Step 24 — Ecosystem Integration
- [ ] Step 25 — Karabakom Studio

  Studio includes the Semantic Mapping Assistant, natural-language ambiguity resolution, mapping review and approval, AI provider configuration, authorized reuse of previously approved mappings, internationalization and progressive disclosure of ontology details.

- [ ] Step 26 — Production Readiness
- [ ] Step 27 — Karabakom Demo (independent repository)
- [ ] Step 28 — First Public Release

### Step 24 delivery gates

The maintainer approved the sequence and D01 through D26. Each row depends on acceptance of its predecessor. Additional dependencies and decisions appear in the final column. Standard qualification applies to 24.2 through 24.12 unless a different level receives explicit approval. The CLI is excluded throughout. [Decision record](docs/adr/0027-governed-ecosystem-integration.md)

| Step and level | Objective and deliverable | Acceptance evidence | Exclusions, blockers and maintainer decisions |
|---|---|---|---|
| 24.1 Architecture & Standards Assessment (Incremental documentation only) | Assess components, standards, threats, metamodel and operating model | Trace decisions to sources, review all gates, verify documentation and Git protection | Accepted in the [Step 24.1.1 closure](docs/analysis/ecosystem-integration-assessment-closure.md). |
| 24.2 Integration Framework (Standard, PASS under maintainer exception) | Establish source identity, compiled adapter contract, normalized metadata, workspace interface and composition-root wiring | Synthetic adapter produces deterministic bounded drafts, unauthorized and conflicting updates fail, install/close preserves single owners and readiness | D13-D15 approved. The [closure](docs/analysis/integration-framework-acceptance-closure.md) records the scoped exception and open credential incident. |
| 24.3 Secure Acquisition (Standard, PASS) | Owner-scoped metadata GET and bounded supplied documents, private receipts, exact environment and mounted-file references | Direct peer binding, enterprise TLS, denied redirects, workload isolation and streaming limits passed. [Acceptance report](docs/analysis/secure-acquisition-acceptance.md) | Parser selection and supported OpenAPI profiles require separate approval in 24.4. |
| 24.4 OpenAPI Integration (Standard) | Deliver first compiled adapter and declared version/construct matrix | Test supported dialects, refs, server/security alternatives, serialization and partial schemas. Preserve precise diagnostics and verify dependency graph on Java 27 | No Swagger 2 conversion or callbacks. Approve parser, supported profiles and reference policy after comparative trials. |
| 24.5.1 Declarative Semantic Mapping (Standard) | Bind manifests to installed editions and typed endpoints | Validate selectors and owner scope | OpenAPI draft contract |
| 24.5.2 Automated Deterministic Semantic Matching (Standard) | Suggest installed terms from technical metadata | Qualify deterministic matching with AI disabled | Edition-pinned candidates |
| 24.5.3 AI Provider Framework (Standard) | Configure optional private or external inference | Verify endpoint authorization, explicit disclosure and independent budgets | Secure outbound infrastructure |
| 24.5.4 AI-assisted Semantic Mapping (Standard) | Generate structured proposals with evidence | Reject invented identifiers and apply deterministic validation | Approved provider profile |
| 24.5.5 Ambiguity Resolution & Mapping Reuse (Standard) | Clarify ambiguous meaning and reuse approved mappings | Exercise review, explanation and context-specific reuse | Authorization and governance |
| 24.6 Governed Import Publication (Standard) | Connect selected OpenAPI drafts to existing owner submission, validation, approval and publication | End-to-end OpenAPI in each sector. Rejected, cross-owner, replayed and stale-head requests cannot bypass governance. Discovery parity on accepted bindings | No bulk direct graph writes. Confirm owner handoff and explicit import-review policy. Acceptance gates both subsequent adapters. |
| 24.7 MCP Ecosystem Integration (Standard) | Acquire scoped external tool catalogs through independent read-only client | Confirm negotiated profile, page termination, schemas, scoped credentials, partial visibility and unchanged three-tool inbound behavior | No tools/call, stdio or public registry. Approve any legacy or streaming profile separately. |
| 24.8 A2A Ecosystem Integration (Standard) | Normalize public and explicitly authorized Agent Cards | Verify identity provenance, interface versions, skill modes and incomplete contracts; reject invalid required signatures and visibility-based deletion | No tasks or messages. Confirm signer trust and restricted-card profile before enabling them. |
| 24.9 Source Synchronization (Standard) | Implement scoped baseline, deterministic diff, candidate generations and governed removal proposals | Identical replay, renames, incompatible drift, incomplete pagination, changed visibility, simultaneous refresh and restart preserve history | No automatic publication or withdrawal. Approve removal confirmation and drift eligibility policy. |
| 24.10 External Provider Lifecycle (Standard) | Add typed external observation support under the existing runtime owner | Unknown, expired, negative and valid evidence produce distinct results. Native-only requests never match external evidence. Withdrawn or stale bindings excluded from operational results | No synthetic leases or monitoring. Approve trusted evidence authorities, TTL and observation eligibility. |
| 24.11 Integration API & Studio Readiness (Standard) | Expose authorized application operations, paging, idempotency, diagnostics and governance links | Contract tests verify stale edits, cross-owner isolation, language-independent errors and complete owner workflow | No Studio or CLI. Confirm versioned management contract and permission names. |
| 24.12 Agentic Interoperability (Standard) | Run pinned independent client and framework tests | Publish per-client wire revision, HTTPS/auth negatives, tool discovery, schema and structured-result parity with exact pass/failure dispositions | No runtime connectors or paid model dependency. Maintainer dispositions required for unsupported client profiles. |
| 24.13 Final Ecosystem Qualification (Full Qualification) | Qualify packaged behavior on Native, Banking, Insurance, Manufacturing and Combined installations | Fresh reactor, profile matrix, transitions, recoveries, cold restore, mixed-load deadline, security, dependency/license/advisory inventory and REST/MCP parity, plus per-client evidence | No scope growth into Step 25. Resolve all material failures or record explicit dispositions before acceptance. |

### Agentic Engineering Governance

AEG remains on standby. This permanent engineering workstream runs independently of the functional milestones. Its scope and authority are defined in the [engineering standards](docs/engineering/README.md).

- [x] AEG.1 — Governance Design
- [x] AEG.2 — Engineering Standards Foundation
- [x] AEG.3 — Agent Skills
- [x] AEG.4 — AGENTS.md and Skill Routing
- [x] AEG.5 — Contributor Guidance and Agent Interoperability
- [x] AEG.6 — [Governance Validation](docs/analysis/agentic-governance-validation.md)
- [ ] AEG.7 — Operational Evaluation
- [ ] AEG.8 — Automated Quality Gates
