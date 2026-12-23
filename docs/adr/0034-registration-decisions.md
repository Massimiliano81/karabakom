# ADR 0034 · Complete registration decisions

Decision date 19 December 2026. Maintainer-authorized R1.4 design. The maintainer accepted R1.4 on 20 December 2026. The maintainer authorized R1.5 implementation on 20 December 2026. The maintainer accepted R1.5 on 21 December 2026 as **PASS WITH DOCUMENTED LIMITATIONS**.

## Context

[ADR 0032](0032-consolidated-semantic-platform-architecture.md) assigns qualification and publication to the existing modular monolith. [Studio bounded reads](0033-studio-bounded-read-architecture.md) and [persistent human authorization](0033-persistent-human-authorization-foundation.md) remain applicable. An immutable qualification can remain labelled pending after a human decision. An admitted receipt alone cannot establish reviewability.

## Decision

Keep Approvals in Registry. A reviewer decides the entire association for one exact qualification UUID and digest. Preserve deterministic matching, source ownership, canonical uniqueness and edition-specific evidence. Show business meaning first and exact pins on demand. A comparison is advisory. No capability votes, editing or mapping overrides exist here.

The provider declares REPLACE with the exact predecessor registration and publication decision, or COEXIST. A first submission without a related publication needs no replacement instruction. Never rank versions or infer replacement. Require a comparison reference for COEXIST even if the provider declares intent ahead of a competing publication. Pin an exact active publication for comparison or identify the rejected receipt being corrected. A named publication must still be active when the writer commits, including after interrupted confirmation. An authorized replay of an already committed replacement returns its original decision without requiring its now superseded predecessor to remain active. A declaration belongs to one admitted receipt and cannot be changed. Attaching it to a pending assessment issues a fresh UUID over the same evidence in the same writer transaction. The old review pins then fail. A correction can name a prior rejected receipt. Its source must still pass automatic qualification.

Use interactive, scoped read access for inspection. Require independent human READ and APPROVE or READ and REJECT, including the comparison evidence, source and generated resources. Local Administrator can inspect through existing administrative read permissions and cannot decide. Retain the original attribution on replay. The publisher separately checks surviving authority, policy, source, dependencies and applicable replacement before publication. Previously confirmed historical publications keep their original evidence.

Reject only an exact pending qualification. Retain the revision, digest, actor, time and policy on the append-only journal event. Store the mandatory provider-facing remediation text on that event outside generic decision projections. Return it to authorized owners and authorized correction reviewers. No withdrawal occurs. Refuse a conflicting decision in the writer, keep rejected evidence immutable and suppress unchanged rejected proposals across intake keys. A rejection is distinct from a qualification diagnostic.

Use the existing TDB2 inbox, workflow and journal, without a new access structure or dependency. Bound selection and response sizes. Recheck live grants outside the read snapshot before release. Scanning existing facts can cost more than the returned page. A timeout is a failed read and must never be shown as an empty queue. See the [API](../registration-api.md).

## R1.5 exception evidence

Incomplete, ambiguous or contradictory associations remain private in Triage before Approvals. Providers can correct authoritative names, descriptions, schemas or other metadata. Stewards can govern creation of missing enterprise concepts in Semantic Editor or enrich existing concepts with definitions and synonyms. Repeat automatic qualification against the applicable authorized catalog and dependencies after relevant corrections. Preserve canonical identity, uniqueness, deterministic matching and cross-provider reuse. Neither workspace may override mappings. Preserve separate causes, decisions and remediation histories for automatic failures and human rejections. Studio presents validation within the selected publication, pending proposal or private exception under [ADR 0033](0033-studio-bounded-read-architecture.md). Reading a result cannot initiate a retry, choose a candidate or change publication. An unknown check outcome is distinct from a known skipped check. Record only observed facts and stage outcomes.

The maintainer approved the Triage visual design and retired standalone Validation. Present evidence on demand where the resource or registration is inspected. Avoid duplicate destinations without distinct operational value. Preserve the three provider tabs and bind evidence to a visible current publication. For Approvals retain the qualification UUID, association digest and snapshot through inspection and the existing decision process. Triage retains Issues and Validation results. No read grants new permissions. Catalog quality remains a separate future R1.8 concern.

### First-release correction authority

On 21 December 2026 the maintainer assigned technical corrections upstream to provider developers. Studio cannot edit contracts or submit supplements. Registry permissions confer no provider rights. Human schema supplementation remains deferred beyond the first release. Delegated ownership remains deferred. Corrections enter normal automatic qualification, provider intent and independent review as applicable. Preserve earlier failures and publications.

## Protocol-native semantic qualification

Karabakom qualifies the semantic association of the evidence actually declared. Native and OpenAPI retain their existing profiles. MCP inputSchema is mandatory and outputSchema is optional. A2A structured skill contracts are optional. An undeclared direction is distinct from an explicitly empty one. Qualify every applicable operation, tool, skill and declared position. Prose and media modes cannot establish fields. An omitted optional schema alone cannot prevent publication or discovery. A requested guarantee still needs evidence.

Providers own logical consistency, satisfiability and functional correctness of their contracts. The absence of satisfiability certification is an explicitly accepted architectural limitation for the first release. Keep protocol compliance, structural validation, mandatory metadata, semantic checks, applicable SHACL, authorization and governance. Do not introduce a satisfiability engine or additional consistency rules. Neither successful qualification nor confirmation certifies that a provider can execute the contract.

## Structured schema discovery

The accepted [discovery contract](../semantic-discovery.md#request-and-evidence)
applies equally to REST and MCP. Preserve default membership when both optional
booleans are omitted or false. Enforce `requireInputSchema` and
`requireOutputSchema` independently on the same visible binding and operation
before ranking. Both true require both declarations on that target. An explicit
empty object schema counts. A no-payload marker or missing evidence cannot
establish a declaration. Keep missing historical evidence unknown and preserve
historical exceptions until a governed decision. Reading cannot requalify or
publish them.

## Retry and decision identity

An attempt UUID identifies a submission. Evidence binds the installed source, owner and original acquisition to an exact revision, target and bytes. Contract content includes the original document and effective structured assertions. The qualification UUID pins the assessed association and dependencies. A separate publication decision records the governed effect and its confirmation.

Retain each accepted attempt. Within one authorized source and original attempt, byte-identical assertions for a target contribute once. Reject conflicting writes atomically. Historical identical duplicates reconstruct once and conflicting history fails closed. Pin the assertion set, including absence, when confirming, rejecting or reusing a publication. Changed assertions after a decision require new intake. Recheck live authority, policy, scope, dependencies and publication eligibility before reuse. A fresh registration retains its own history and can inherit an eligible confirmation only for the same authorized content and effect. See the [registration API](../registration-api.md#semantic-admission).

## D34.1.J hybrid qualification

[ADR 0036](0036-assisted-registration.md) extends proposal generation only.
A mixed proposal binds provenance to the exact digest. Legacy confirmation
cannot approve it. Keep the same whole-registration rejection, correction,
independence and publication checks.

## D34.1.K.2.A acceptance and K.2.B boundary

On 22 December 2026 the maintainer accepted corrected Alternative B
within its documented qualification limits. English-3 retains its thresholds and
withholds competing semantic labels from assisted retrieval. This is the production
reference. B2 adds optional unresolved-only assistance for comparison.
Selective reconsideration remains experimental. It grants
no authority to replace established links, enable production AI, bypass private
Triage or publish a proposal. Implementation requires a separate decision.
