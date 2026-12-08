# ADR 0028. First public release scope

> **Historical/superseded for AR.0.1.** This accepted decision records the previous roadmap and its maintainer history. Its workflow and release instructions are suspended and are not normative for future implementation. Retained security, semantic and persistence invariants remain governed by the active component specifications and engineering standards. See [the suspended roadmap](../../ROADMAP.md) and [cleanup record](../analysis/ar-0-architectural-cleanup-report.md).

**Accepted by the maintainer for KISS.3.1, correcting the KISS.3 release scope.** Retain the 26-project Maven reactor, installed Semantic Core and discovery architecture, and native Java Provider SDK workflow. Use one governed import-to-discovery workflow across OpenAPI, MCP and A2A using the existing workspace, registration, authorization, Knowledge Store, review and publication components. Private OpenAPI intake, explicit manifests and English-3 deterministic matching are available. The governed handoff is pending. KISS.1 assessment (superseded design removed in AR.0.1) and KISS.2 proposal (superseded design removed in AR.0.1)

## Decision and consequences

For the first release this decision supersedes the predecessor sequence in ADR 0027 D12 and the scheduling implications of D53, D54, D68 and D69 through D80. Preserve those decisions as history and retain the existing implementations, evidence and recovery contracts. The original security, semantic validation and publication controls continue to apply. [ADR 0027](0027-governed-ecosystem-integration.md)

Step 24.5.3 retains **FAIL**. Only six of nine clarification requests passed independent grounding. Positive approved-mapping reuse R1 through R4 lacks a governed technical association. Successful clarification and positive reuse cease to gate the release. Defer generated questions, answer-derived candidates and all positive reuse until after release. Each imported binding requires a fresh explicit owner assertion and independent review, including when a selector or meaning recurs on a new revision. A deterministic suggestion may inform an explicit choice. Generated clarification, answers, scores and past approval cannot confer approval. Preserve existing independently governed directional mappings used by discovery. [Failed qualification](../analysis/ambiguity-resolution-reuse-acceptance.md) and [qualified matching profile](../analysis/comparative-disambiguation-acceptance.md)

## Mandatory release deliverables

Step 24.6 establishes governed publication for selected OpenAPI operations. Step 24.7 acquires an authorized external MCP tool catalog read-only. Step 24.8 acquires an A2A Agent Card and its advertised skills. Both importers must use the same Step 24.6 handoff when the selected tool or skill supplies a complete contract. Acquisition never invokes a tool or starts an agent task. Incomplete evidence stays private.

Step 24.10 distinguishes a discoverable published description from a provider with verified runtime availability. Metadata alone leaves availability unknown. Only an eligible authenticated native lease can satisfy a native-availability request.

Step 24.11 provides the essential Integration Management API for authorized initial acquisition, revision inspection, explicit mapping, owner submission and receipt/status lookup across the three importers. Existing governance operations own review and publication. Step 26 delivers free, internationalized Karabakom Studio for this workflow. Studio uses the same API, displays validation findings and review status, and respects the acting user's grants. The native Provider SDK remains a supported entry point.

Step 24.12 qualifies scoped agentic interoperability with a pinned independent discovery client, authorization checks and REST/MCP parity. Step 24.13 requires Full Qualification of the supported ecosystem. Steps 27 and 28 require production readiness and the independent demo before Step 29, the first public release. [Delivery gates](../../ROADMAP.md)

## Deferred scope

Step 24.9, including manual source reacquisition and automatic synchronization workflows, follows release. Preserve existing source revision handling, private records, persistence compatibility and historical evidence. Also defer advanced external provider lifecycle management, advanced semantic ranking, Step 25 AI assistance and broad agentic framework certification. The Step 24.5.3 exclusions above apply to all three importers.

## Minimum Step 24.6 handoff

1. An authenticated owner selects a complete operation, tool or skill on an immutable source revision. Bind the source and draft identity, content fingerprint and exact technical selector to a fresh explicit assertion naming the installed concept, edition and composition. Permit a new explicit assertion after abstention. Keep incomplete selections and unresolved required meanings private.
2. Verify source access and the installation's assignment to the target provider. Submit the selected contract and binding via owner-scoped registration. Carry the receipt and an unambiguous correspondence from each selector to its registered semantic member and exact revision, including owning contract or schema where applicable.
3. Validate the packet through existing admission and semantic checks. An authorized reviewer independent of the asserting owner must review each exact correspondence and its provenance. Record the decision against those revisions. A descriptive mapping in a published packet alone supplies no review evidence.
4. Use the existing publisher authority and registry writer. At commit verify the reviewed plan, current grants, dependencies and expected head. A retry resolves to the same receipt or a conflict. Rejection, withdrawal, changed grants and stale or competing heads must never expose an unapproved or partially published binding. Retain historical receipts and keep private sources outside discovery.
5. Qualify an accepted binding in each enterprise sector, authorized REST/MCP discovery parity and the denial cases above. Include attempts to promote clarification history, answer-derived candidates, prior approvals or a strong suggestion alone. Native lease evidence remains necessary when claiming native operational availability.

**Step 24.6 decisions.** The maintainer accepted the governed publication design (superseded design removed in AR.0.1) and GP01–GP12. GP13 and GP13.1 extend that authorization to the exact owned-member withdrawal. Full Qualification passed as recorded in the [acceptance record](../analysis/governed-import-publication-acceptance-continuation.md).

| ID | Maintainer decision |
| --- | --- |
| GP01 | Admit one complete operation per registration. A source may supply multiple operations through separate registrations. |
| GP02 | Reuse the existing source-to-provider assignments. |
| GP03 | Reuse existing identity and IRI assignment mechanisms. |
| GP04 | Accept explicit owner-supplied missing contract information subject to validation. |
| GP05 | Keep private, versioned correspondence evidence in the existing Knowledge Store. |
| GP06 | Require reviewer independence from both the asserting owner and submitting actor, including their authenticated subject identities. |
| GP07 | The reviewer may also publish when separately authorized and independent of the owner. |
| GP08 | Limit reviewer visibility to the evidence necessary for the decision. |
| GP09 | Publish atomically after checking current authorization, dependency integrity and concurrency. |
| GP10 | Preserve the universal metamodel. A concrete metamodel blocker needs separate approval. |
| GP11 | Reuse the existing Maven modules, databases, registries and approval mechanisms. |
| GP12 | Qualify proportionally and escalate for critical security and persistence changes. |
| GP13 | Support explicitly authorized atomic withdrawal of one imported binding and its associated offering at exact revisions and expected head when it is the only active binding. Require withdrawal jurisdiction over both resources, reject remaining dependencies and validate the resulting membership in the writer. Preserve the offering-only dependency guard and immutable history. Publication replay must recover the historical receipt without restoring membership. |
| GP13.1 | Permit the requester to confirm the exact offering revision, sole active binding revision and strictly necessary owned members. Determine ownership from authoritative relationships at the pinned head, including ParameterCorrespondence and ObservationContainer. Require current withdrawal authority for every confirmed subject. Reject missing, unrelated, ambiguously owned and externally referenced subjects. Validate the entire successor and atomically change membership while retaining history. |
