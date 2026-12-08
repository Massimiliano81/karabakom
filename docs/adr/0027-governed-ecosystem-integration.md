# ADR 0027. Admit external metadata through governed registration

> **Historical/superseded for AR.0.1.** This accepted decision records the previous roadmap and its maintainer history. Its workflow and release instructions are suspended and are not normative for future implementation. Retained security, semantic and persistence invariants remain governed by the active component specifications and engineering standards. See [the suspended roadmap](../../ROADMAP.md) and [cleanup record](../analysis/ar-0-architectural-cleanup-report.md).

## Maintainer-approved Step 24.7 MCP importer decisions

MCP01–MCP17 were approved for Step 24.7. This record preserves the decisions separately from qualification.

| Decision | Consequence |
|---|---|
| MCP01–MCP02 | Implement in `karabakom-integration`; preserve the 26-project reactor. |
| MCP03–MCP06 | Use the pinned modern MCP wire profile with a restricted metadata client over Secure Acquisition, destination grants, credential resolution and TLS. Admit only required metadata operations. |
| MCP07–MCP08 | Acquire tool names, descriptions, schemas and supported annotations with bounded pagination. |
| MCP09–MCP10 | Store private immutable revisions and use the qualified English-3 matching service. |
| MCP11 | Submit complete owner-asserted bindings through Step 24.6 independent review and transactional publication, including GP13.1 withdrawal. |
| MCP12–MCP13 | Validate explicit owner supplements and keep incomplete or unsupported contracts private. |
| MCP14–MCP15 | Metadata access conveys no runtime availability; preserve the inbound MCP Discovery Server. |
| MCP16–MCP17 | Add no framework or synchronization mechanism for this increment. |

The restricted first implementation uses `server/discover` and `tools/list` on 2026-07-28 Streamable HTTP. It accepts bounded JSON responses and rejects SSE and other response formats. This is a declared compatibility subset, not a claim of full protocol conformance. The [Step 24.7 acceptance record](../analysis/mcp-importer-acceptance.md) tracks qualification.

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

The assessment (superseded design removed in AR.0.1) proposes internal boundaries. This decision authorizes neither a dependency selection nor a metamodel extension. The [prepared reasoning session](0026-installed-discovery-reasoning-session.md) and [accepted server profile](../analysis/mcp-discovery-server-final-acceptance-closure.md) remain the implementation baseline.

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

D23 through D25 supersede D11 solely for governed AI-assisted semantic enrichment within Step 24. All other D11 exclusions retain their original scope. The original schedule placed these capabilities after OpenAPI integration and assigned the operator experience to Step 25. D53 and D54 below supersede that schedule.

## Maintainer-approved Step 24.4 decisions

| Decision | Consequence |
|---|---|
| D27 | Select the compiled parser through comparative offline, runtime, fidelity and dependency trials. The 24.4 implementation uses OpenAPI Processor Parser 2026.3. |
| D28 | Admit explicitly tested OpenAPI 3.0, 3.1 and 3.2 profiles. Swagger 2 remains deferred. |
| D29 | Keep contracts, composition branches, dialect and source-local references distinct. Report loss of fidelity. |
| D30 | Resolve only internal pointers and named members supplied through authorized acquisition. Logical names confer no transport or file authority. |
| D31 | Bound document admission, structural work, reference traversal, concurrent processing, diagnostics and draft size. Report the enforcement characteristics of processing deadlines. |
| D32 | Keep isolated valid operations and mark incomplete contracts in private drafts. Fatal document failures cannot advance the source head. |
| D33 | Preserve technical selectors, names, constraints, annotations and revision provenance for subsequent governed mapping. |
| D34 | Minimize retained literals and untrusted text. Exclude examples and arbitrary extension payloads. No AI transmission is authorized. |

The adapter profile (superseded design removed in AR.0.1) and
[qualification record](../analysis/openapi-integration-acceptance.md) define the implemented scope.

## Private declarative annotations

| Decision | Consequence |
|---|---|
| D35 | One versioned Semantic Mapping Manifest carries imported technical annotations from every producer. |
| D36 | JSON and restricted YAML decode to the same typed record and canonical UTF-8 digest. |
| D37 | Exact revision-local inventory keys and typed structural segments identify technical subjects. |
| D38 | Validation checks both draft and source digests, the installed composition and the selected ontology graph. |
| D39 | Controlled source annotations provide evidence for private candidate terms. |
| D40 | Service entry points attest the generation method and authenticated actor. Structural selectors cite the supporting source. |
| D41 | Keep competing entries and revisions identifiable. Report alternative primary meanings and duplicate proposals. |
| D42 | Registration, endpoint grants, governed review and publication remain with their current authorities. |
| D43 | Future deterministic and assisted producers must submit the same untrusted candidate representation through the same validation boundary. |
| D44 | Manifests serve machines and advanced integrators. Studio can use technical labels and authorized installed concept descriptions for ordinary operators. |

See the manifest contract (superseded design removed in AR.0.1).

## Automated deterministic semantic matching

The maintainer approved D45-D54 for Step 24.5.2. These decisions revise the schedule prospectively. Step 24 must be usable without an AI provider.

| Decision | Consequence |
|---|---|
| D45 | Bind an immutable concept index to the exact installed composition and graph editions. |
| D46 | Combine deterministic lexical, structural, contextual and ontological evidence. |
| D47 (superseding) | English alone is supported for automated matching. The previous multilingual matching decision is superseded. Preserve original ontology content and Studio internationalization. |
| D48 | Rank proposals reproducibly and expose supporting and contradictory evidence. |
| D49 | Preserve ambiguity and explicitly report insufficient evidence. |
| D50 | Human by Exception prioritizes review. Governance retains exclusive approval and publication authority. |
| D51 | Evaluate retrieval and safe abstention against independent English fixtures across the three sectors. |
| D52 | Reuse installed ontology infrastructure and JDK mechanisms without mandatory external inference or search. |
| D53 | Optional AI provider integration and assisted mapping move to Step 25 with explicit disclosure authority and deterministic validation. |
| D54 | Ambiguity resolution and approved mapping reuse move to 24.5.3. The general roadmap records the revised sequence through Step 29. |

## Deterministic matching hardening

The maintainer approved D55 through D60 for Step 24.5.2.1.

| Decision | Consequence |
|---|---|
| D55 | A decisive semantic contradiction vetoes strong classification at any score. |
| D56 | Retrieve candidates, evaluate evidence, test eligibility, rank and classify in separate stages. |
| D57 | Strong proposals require independent, meaningful corroboration. A name and a generic shape provide insufficient evidence. |
| D58 | Use authoritative abbreviations, synonyms, qualified untagged annotations and contextual distinctions within the English profile. |
| D59 | Preserve the failed dataset for regression and freeze a separate independently authored benchmark for requalification. |
| D60 | Require both safety and useful coverage. Report abstentions, competition and errors against their denominators. |

## Comparative semantic disambiguation

The maintainer approved D61 through D68 for Step 24.5.2.2.

| Decision | Consequence |
|---|---|
| D61 | A unique strong proposal requires evidence distinguishing its interpretation from material competitors. |
| D62 | Independent source observations can support the same competing meanings. Preserve the underlying observations and identify unresolved discrimination. |
| D63 | Unequal coverage of labels, aliases or prose can improve retrieval without establishing semantic preference. |
| D64 | Consider competitors across the installed composition. Preserve applicable formal equivalence, exact identities and editions. |
| D65 | Assess material competition before score margins and bounded presentation. Expose incomplete comparison. |
| D66 | Check positive and ambiguous oracle associations against actual selectors, editions and candidate validation before dataset freeze. |
| D67 | Retain both revealed attempts for regression. Freeze a separate independently authored and reviewed acceptance set. |
| D68 | Limit remediation to comparative disambiguation and its qualification. Governed mapping reuse remains in Step 24.5.3. |

## Ambiguity resolution and reuse of governed knowledge

The maintainer approved D69 through D80 for Step 24.5.3. Qualification of an implementation is recorded separately.

| Decision | Consequence |
|---|---|
| D69 | Generate bounded, deterministic English clarification requests. |
| D70 | Ground choices in documented observations about the technical target and installed concepts. Expose missing distinctions. |
| D71 | Bind each response to the authenticated actor, alternatives, immutable revision and selected interpretation. |
| D72 | Only a currently effective governed approval in the appropriate mapping category can supply trusted reuse evidence. |
| D73 | Establish technical, contract, business, composition and edition applicability for the intended target. |
| D74 | Recheck effective revision, contradiction and invalidation on use. Preserve earlier evidence. |
| D75 | Cross-owner use needs explicit assertion-level authority and applicable policy. Source inspection requires its own permission. |
| D76 | The existing Knowledge Store, review authority and authorization services own governed state. |
| D77 | Route resulting proposals through the Semantic Mapping Manifest and existing validator. |
| D78 | Reduce repeated interpretation when supported by evidence. Governance owns approval and publication. |
| D79 | Independently qualify clarification, applicability, invalidation, authorization and potential reduction in repetitive work. |
| D80 | Structured responses and candidate validation form the boundary for future optional assistance. AI integration remains in Step 25. |
