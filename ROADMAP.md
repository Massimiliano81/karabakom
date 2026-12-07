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
- [x] OpenAPI ingestion into the private Import Workspace (qualified profiles)
- [x] Semantic matching and explainable discovery
- [x] Semantic discovery REST API
- [x] Multi-provider banking proof of concept (deterministic HTTPS consumer)
- [ ] External MCP catalog and A2A descriptor integration (required for first release)

The first milestone qualified agent-facing discovery. The deterministic HTTPS proof discovers and invokes a fourth banking provider with the same structured request and consumer code. Actual LLM-agent interoperability remains unqualified. [Acceptance report](docs/analysis/semantic-discovery-final-acceptance-closure-2.md)

Step 23 is accepted for the [three-tool discovery profile](docs/analysis/mcp-discovery-server-final-acceptance-closure.md).

### First public release

[KISS.3.1 scope correction](docs/adr/0028-first-release-scope.md) requires one governed publication workflow shared by OpenAPI, MCP and A2A alongside native Java provider registration. OpenAPI and MCP governed publication are qualified; [Step 24.8.2 A2A governed publication](docs/analysis/a2a-governed-publication-acceptance.md) passed Standard qualification. [Step 24.8.3](docs/analysis/a2a-functional-completion-acceptance.md) is **PASS for maintainer review** after corrected three-sector semantics, five explicit historical ontology upgrades, final Full Qualification and focused independent closure review. [Step 24.10](docs/analysis/minimum-runtime-availability-acceptance.md) is **PASS for maintainer review** after delta-first runtime availability qualification across native and imported bindings. Earlier NOT PASS findings remain in their acceptance reports as historical evidence. Step 24.8.1.1 is conditionally accepted; genuine physical storage failure and supported recovery remain NOT_RUN and mandatory in Step 27 before public release. Advanced semantic ranking follows release.

- [x] Step 23 - MCP Discovery Server, accepted three-tool profile
- [ ] Step 24 - Complete 24.6 through 24.8 and 24.10 through 24.13. Step 24.9 follows release.
- [ ] Step 25 - AI Integration & Semantic Mapping Enhancement, after Step 29
- [ ] Step 26 - Karabakom Studio, free and internationalized (mandatory)
- [ ] Step 27 - Production Readiness for the supported profile (mandatory)
- [ ] Step 28 - Independent Demo against release artifacts in the independent repository (mandatory)
- [ ] Step 29 - First Public Release following qualification, readiness and demo acceptance

### Step 24 delivery gates

[ADR 0027](docs/adr/0027-governed-ecosystem-integration.md) records the original sequence. ADR 0028 revises the release prerequisites. Step 24.6 passed Full Qualification on the foundation of 24.1 through qualified 24.5.2.2. Deferred rows retain their historical identifiers. Standard qualification applies to the retained portions of 24.7 through 24.8 and 24.10 through 24.12, with escalation under engineering policy. The CLI remains excluded.

| Step and level | Objective and deliverable | Acceptance evidence | Exclusions, blockers and maintainer decisions |
|---|---|---|---|
| 24.1 Architecture & Standards Assessment (Incremental documentation only) | Assess components, standards, threats, metamodel and operating model | Trace decisions to sources, review all gates, verify documentation and Git protection | Accepted in the [Step 24.1.1 closure](docs/analysis/ecosystem-integration-assessment-closure.md). |
| 24.2 Integration Framework (Standard, PASS under maintainer exception) | Establish source identity, compiled adapter contract, normalized metadata, workspace interface and composition-root wiring | Synthetic adapter produces deterministic bounded drafts, unauthorized and conflicting updates fail, install/close preserves single owners and readiness | D13-D15 approved. The [closure](docs/analysis/integration-framework-acceptance-closure.md) records the scoped exception and open credential incident. |
| 24.3 Secure Acquisition (Standard, PASS) | Owner-scoped metadata GET and bounded supplied documents, private receipts, exact environment and mounted-file references | Direct peer binding, enterprise TLS, denied redirects, workload isolation and streaming limits passed. [Acceptance report](docs/analysis/secure-acquisition-acceptance.md) | Parser selection and supported OpenAPI profiles require separate approval in 24.4. |
| 24.4 OpenAPI Integration (Standard, PASS for declared profiles) | Compiled private-workspace adapter for 3.0.4, 3.1.1 and 3.2.0 JSON/YAML documents and controlled bundles | Qualified bounded parsing, technical contracts, partial diagnostics, reference controls and private persistence. [Acceptance](docs/analysis/openapi-integration-acceptance.md) | D27?D34 approved. Publication and semantic mapping require subsequent increments. |
| 24.5.1 Declarative Semantic Mapping (Standard, PASS for declared profiles) | Private revision-bound manifest, explicit annotations and authorized manual proposals | 804 passing tests, including 31 additions. [Acceptance](docs/analysis/declarative-semantic-mapping-acceptance.md) | D35-D44 approved. Step 24.5.2 authorized. |
| 24.5.2 Automated Deterministic Semantic Matching (Standard + matching quality benchmark) | Suggest installed terms from technical metadata | Qualify English-only deterministic retrieval, ranking and abstention on frozen independent fixtures | [Acceptance attempt](docs/analysis/deterministic-semantic-matching-acceptance.md) failed the contradictory-evidence sentinel. See 24.5.2.2 for subsequent closure. |
| 24.5.2.1 Deterministic Matching Hardening | Enforce independent corroboration and contradiction gates | STANDARD PASS; independent requalification FAIL on unresolved cross-domain Agreement | [Acceptance disposition](docs/analysis/deterministic-matching-hardening-acceptance.md) |
| 24.5.2.2 Comparative Semantic Disambiguation | Compare material meanings before bounded presentation | STANDARD and independent quality PASS. Step 24.5.2 closed through English-3 remediation | [Acceptance and three dataset comparisons](docs/analysis/comparative-disambiguation-acceptance.md) |
| 24.5.3 Ambiguity Resolution & Mapping Reuse (Standard + independent benchmark) | Clarify ambiguous meaning and reuse approved mappings | Exercise review, explanation and context-specific reuse | Historical FAIL, deferred beyond first release. Independent question grounding failed. R1-R4 positive reuse lacks governed technical bindings. [Acceptance](docs/analysis/ambiguity-resolution-reuse-acceptance.md) |
| 24.6 Governed Import Publication (Full Qualification) | Establish the shared handoff through existing owner submission, validation, review and publication, initially for OpenAPI | End-to-end OpenAPI in each sector. Rejected, cross-owner, replayed and stale-head requests cannot bypass governance. Discovery parity on accepted bindings | **PASS.** Each imported binding requires fresh independent review. The [continuation acceptance record](docs/analysis/governed-import-publication-acceptance-continuation.md) covers publication, discovery and atomic withdrawal. |
| 24.7 MCP Importer (Full Qualification required for outbound security) | Restricted modern JSON catalog acquisition and governed MCP publication are qualified across Banking, Insurance and Manufacturing | Peer-bound authenticated pages, scalar schemas and owner supplementation, discovery parity, recovery, GP13.1 and the unchanged three-tool inbound behavior passed | **PASS.** No tools/call, stdio, public supplementation API, legacy or streaming profile. [Final acceptance](docs/analysis/mcp-importer-final-acceptance.md). |
| 24.8 A2A Importer (Standard; final Full Qualification) | Acquire authorized Agent Cards and advertised skills, then submit eligible skill bindings through 24.6 | Verify identity provenance, interface versions, skill modes and incomplete contracts; reject invalid required signatures and visibility-based deletion | 24.8.1 private acquisition passed. Step 24.8.1.1 conditionally accepted, with physical failure and recovery deferred to Step 27. **Step 24.8.2 PASS for maintainer review:** bounded owner-declared `SendMessage` publication passed [Standard acceptance](docs/analysis/a2a-governed-publication-acceptance.md). **Step 24.8.3 Full Qualification PASS for maintainer review:** corrected three-sector semantics and all five approved explicit ontology upgrades passed the [qualification record](docs/analysis/a2a-functional-completion-acceptance.md), final reactor and independent closure review. Historical NOT PASS remains recorded. No agent execution; Step 24.10 is an accepted baseline. |
| 24.9 Source Synchronization (after release, Standard) | Defer manual source reacquisition and automatic synchronization, including change and removal proposals. Preserve existing revision handling. | Identical replay, renames, incompatible drift, incomplete pagination, changed visibility, simultaneous refresh and restart preserve history | No automatic publication or withdrawal. Approve removal confirmation and drift eligibility policy. |
| 24.10 Minimum Runtime Availability Distinction (Standard) | Distinguish published catalog entries from authenticated native runtime availability across native, OpenAPI, MCP and A2A bindings | Metadata alone yields no active lease. Operational discovery requires an eligible authenticated lease. | **PASS for maintainer review.** [Acceptance](docs/analysis/minimum-runtime-availability-acceptance.md). Advanced external lifecycle management follows release. No fabricated leases. |
| 24.11 Essential Integration Management API (Standard) | Support initial acquisition, inspection, explicit mapping, submission and status for all three importers through existing services | Authenticated packaged OpenAPI, MCP and A2A workflows, scoped grants, diagnostics, stale revisions and replay handling passed Standard qualification and consolidated independent review. [Acceptance](docs/analysis/essential-integration-management-api-acceptance.md). | **Accepted baseline.** Existing governance owns approval and publication. Static pinned source profile; 59 external runtime JARs explicitly authorized. |
| 24.12 Scoped Agentic Interoperability (Standard) | Exercise the inbound tools from a pinned independent client | Verify HTTPS authorization, tool discovery, schema and structured-result parity with REST | **PASS for maintainer review.** Official MCP Java SDK 2.2.0 consumed native, OpenAPI, MCP and A2A publications through one packaged HTTPS Banking installation and one Semantic Registry snapshot, with authenticated REST parity. The earlier **NOT PASS** common-installation gap and its closure are preserved in the [qualification record](docs/analysis/scoped-agentic-interoperability-acceptance.md). Broad framework certification deferred; prior suite dispositions preserved. |
| 24.13 Final Ecosystem Qualification (Full Qualification) | Qualify the shared OpenAPI, MCP and A2A publication path, management API, availability distinction and scoped interoperability on Native, Banking, Insurance, Manufacturing and Combined installations | Fresh reactor, profile matrix, transitions, recoveries, cold restore, mixed-load deadline, security, dependency/license/advisory inventory and REST/MCP parity, plus per-client evidence | **COMPLETED — ACCEPTED WITH MAINTAINER EXCEPTION.** Product Full Qualification PASS and logical Git index integrity PASS; raw index byte-for-byte preservation remains a historical FAIL with unverified cause. The original NOT PASS recommendation and evidence remain in the [consolidated acceptance](docs/analysis/final-ecosystem-qualification-acceptance.md): 967 exact passing identities, five current installations and historical upgrades, one four-origin Banking registry, final security/parity/deadline evidence and 70 packaged JARs. The exception applies only to Step 24.13. Physical storage failure and supported recovery remain NOT_RUN until Step 27 and mandatory before public release; no public release is authorized. |

### Post-release — Distributed Semantic Registry — Raft Consensus & High Availability

Future architectural assessment, with no scheduled implementation date. Preserve the supported lightweight standalone deployment. Assess a logically unified replicated Semantic Registry with leader election, automatic failover, deterministic replication of semantic mutations, and independent local Apache Jena TDB2 storage per node. The assessment must cover consistent registration, governance, publication, withdrawal, historical revisions and immutable acquisition evidence; explicit read-consistency policies; stale discovery after revocation; authorization, audit and knowledge-integrity controls. Evaluate Apache Ratis as a candidate before any proprietary consensus implementation; it is not an approved dependency. Consider a deterministic state machine applying committed mutations locally without synchronous nested calls between replicas. Determine whether a replicated logical store removes the deferred independent-store dependency cycle; Raft alone does not establish that. If independent-store nesting remains relevant, assess the smallest prevention mechanism. Consensus does not replace local TDB2 transaction safety, backup and recovery, semantic governance, authorization, or anti-poisoning controls.

**Future hardening backlog — cross-store synchronous nesting.** Source inspection identified a potential circular synchronous dependency between different TDB2 stores. It was not experimentally reproduced. Existing cross-store nesting behavior remains unchanged and unqualified. The maintainer authorized deferral to the Distributed Semantic Registry assessment above; CS01–CS05 are deferred, with no scheduled implementation date.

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
