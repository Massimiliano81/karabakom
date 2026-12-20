# ADR 0034 · Complete registration decisions

Decision date 19 December 2026. Maintainer-authorized R1.4 design. The maintainer accepted R1.4 on 20 December 2026. The R1.5 decision below is future scope only.

## Context

[ADR 0032](0032-consolidated-semantic-platform-architecture.md) assigns qualification and publication to the existing modular monolith. [Studio bounded reads](0033-studio-bounded-read-architecture.md) and [persistent human authorization](0033-persistent-human-authorization-foundation.md) remain applicable. An immutable qualification can remain labelled pending after a human decision. An admitted receipt alone cannot establish reviewability.

## Decision

Keep Approvals in Registry. A reviewer decides the entire association for one exact qualification UUID and digest. Preserve deterministic matching, source ownership, canonical uniqueness and edition-specific evidence. Show business meaning first and exact pins on demand. A comparison is advisory. No capability votes, editing or mapping overrides exist here.

The provider declares REPLACE with the exact predecessor registration and publication decision, or COEXIST. A first submission without a related publication needs no replacement instruction. Never rank versions or infer replacement. Require a comparison reference for COEXIST even if the provider declares intent ahead of a competing publication. Pin an exact active publication for comparison or identify the rejected receipt being corrected. A named publication must still be active when the writer commits, including after interrupted confirmation. An authorized replay of an already committed replacement returns its original decision without requiring its now superseded predecessor to remain active. A declaration belongs to one admitted receipt and cannot be changed. Attaching it to a pending assessment issues a fresh UUID over the same evidence in the same writer transaction. The old review pins then fail. A correction can name a prior rejected receipt. Its source must still pass automatic qualification.

Use interactive, scoped read access for inspection. Require independent human READ and APPROVE or READ and REJECT, including the comparison evidence, source and generated resources. Local Administrator can inspect through existing administrative read permissions and cannot decide. Retain the original attribution on replay. The publisher separately checks surviving authority, policy, source, dependencies and applicable replacement before publication. Previously confirmed historical publications keep their original evidence.

Reject only an exact pending qualification. Retain the revision, digest, actor, time and policy on the append-only journal event. Store the mandatory provider-facing remediation text on that event outside generic decision projections. Return it to authorized owners and authorized correction reviewers. No withdrawal occurs. Refuse a conflicting decision in the writer, keep rejected evidence immutable and suppress unchanged rejected proposals across intake keys. A rejection is distinct from a qualification diagnostic.

Use the existing TDB2 inbox, workflow and journal, without a new access structure or dependency. Bound selection and response sizes. Recheck live grants outside the read snapshot before release. Scanning existing facts can cost more than the returned page. A timeout is a failed read and must never be shown as an empty queue. See the [API](../registration-api.md) and [qualification record](../analysis/r1-4-production-qualification.md).

## Future R1.5 decision

Incomplete, ambiguous or contradictory associations remain private in Triage before Approvals. Providers can correct authoritative names, descriptions, schemas or other metadata. Stewards can govern creation of missing enterprise concepts in Semantic Editor or enrich existing concepts with definitions and synonyms. Repeat automatic qualification against the applicable authorized catalog and dependencies after relevant corrections. Preserve canonical identity, uniqueness, deterministic matching and cross-provider reuse. Neither workspace may override mappings. Preserve separate causes, decisions and remediation histories for automatic failures and human rejections. This decision authorizes no R1.5 implementation.
