# Step 24.5.2 automated deterministic semantic matching

**FAIL.** The independent held-out benchmark failed its contradictory-evidence gate. An object named PostingDate stored screen theme preferences. Its name and its object shape gave FIBO PostingDate 80 points despite the incompatible business description and fields. This is a material defect for Human by Exception. The result remains a private proposal. Step 24.5.3 is not ready to start.

## 1-5. Scope, baseline, component reuse and index ownership

The checkout began at bb764a3fad187526331963534f85bc9409ae0ee8 with existing maintainer changes. The accepted Step 24.5.1 profile recorded 804 Java identities, including all 773 historical identities and 31 additions across 26 projects. The [Step 24.5.1 acceptance](declarative-semantic-mapping-acceptance.md) remains historical evidence.

All matching logic lives in org.karabakom.integration in karabakom-integration. InstalledConceptIndex borrows the existing immutable KnowledgeGraph graph inventory through SemanticEngine and the lifecycle-locked ImportStorage adapter. Graph selection admits only ONTOLOGY. The service builds postings from asserted triples using the existing Jena graph view. ConceptExplorer and OntologyLookup already offer display labels, annotations, exact search and asserted neighbors. Their paged label query neither indexes normalized identifier tokens and specific synonyms nor returns edition-scoped postings over all family graphs. The existing common validator still uses exact OntologyLookup for every proposed entry. The prepared OWL Micro session, class-comparison engine, governed mapping registry, OpenAPI normalization and technical selector resolver retain their established responsibilities.

## 6-14. Index lifecycle, annotations, lexical retrieval and semantic evidence

The index is lazy per workspace and store handle. First-use cost occurs after source authorization, outside a store write transaction. Reopen rebuilds the index. The installed composition digest and exact graph accompany proposals. Timings below are single synthetic first-build observations. Eligible annotation coverage counts terms with an eligible preferred/alternative label or declared synonym. It includes identifier-corroborated untagged labels. Definitions and comments count toward annotation totals. A standalone JDK instrumentation probe measured each Java instance reachable from the detached index once. This includes shared strings and collection sentinels. It excludes native memory, stacks and process overhead. The benchmark guide includes reproduction instructions.

| Profile | Concepts | With eligible label/synonym | Annotations | Reachable bytes | Build ms | Summed retrieval ms | Max end-to-end ms |
|---|---:|---:|---:|---:|---:|---:|---:|
| Native | 196 | 196 (100.0%) | 392 | 237936 | 30.61 | 0.32 | 89.89 |
| Banking | 3835 | 3553 (92.6%) | 4638 | 4014944 | 294.70 | 3.10 | 354.24 |
| Insurance | 3735 | 3584 (96.0%) | 4552 | 3927048 | 198.00 | 0.85 | 255.14 |
| Manufacturing | 938 | 926 (98.7%) | 1738 | 1172208 | 53.65 | 0.42 | 103.95 |
| Combined | 4477 | 4314 (96.4%) | 5898 | 4850240 | 217.78 | 0.51 | 280.99 |

The [matching contract](../design/ecosystem-integration.md#deterministic-matching-of-private-technical-drafts) describes the exact annotation allowlist, language-tag and untagged policy, normalization, retrieval bounds, structural and contextual rules, relation direction and unsupported constructs. Identifiers remain language independent. Free text has no reliable language metadata and matching cannot determine its language. No translation or remote service participates. Exact label/identifier matching and category and shape checks are functional. Named domain, range and superclass evidence are bounded and asserted. A superclass mention contributes support only. No relation becomes equivalence. There is no recursive reasoning or reuse of prior proposals.

## 15-21. Policy, evidence, uncertainty, persistence and authorization

Policy english-1 uses integer scores. Exact digest 90, exact phrase 60, contained phrase 34, lexical name bonus 10, compatible shape 10, incompatible shape -80, immediate asserted-domain match 20, asserted-superclass mention 5. Strong requires 80 and a lead of 15, with generic, uncertainty, partial-inventory and unsupported-composition guards. Review alternatives within 14 points of the top are sorted by descending score then exact concept and edition. Up to five survive. These are ranking rules with limited benchmark evidence. They provide no probability of correctness.

The development split contained five positive and two unmatched targets. Initial development retrieval included four additional, weakly related concepts. Restricting alternatives to the competition margin excluded all four and retained the five acceptable results. Both unmatched targets remained unmatched. The policy and gates were frozen before held-out evaluation. A source reviewer subsequently identified a competing-reference safeguard and a read-grant correction, independently of held-out results. Both corrections were made before inspection of held-out scores. The earlier run was preserved separately. The second freeze manifest SHA-256 was 9f587a9ccd441bdda10d480356d9e1bd5d675b9aaa0ace264189837c3d7b6120. The digest of the normalized, sorted policy-source fingerprint map was 042c80d89a5ac2dffd03f8a45dacb8a25250133f66c69e9e4ed7ab30be08efa4. No ranking changes followed inspection of the held-out results.

An owner selects immutable draft and revision-local selectors. Source assignment, read, write and concept permissions bind the evidence to the caller. The same validator as manual and explicit submissions checks exact source, draft content, composition, graph, concept and target before private append. The manifest v1 representation remains unchanged. The private envelope adds trusted deterministic origin, authenticated actor, policy and decisions. Actor and selected evidence participate in deterministic replay identity. Private history retains competing proposals. Current conflicts, contradictions, strong, ambiguous, unsupported and unmatched counts support review. Unmatched-only calls have no persisted manifest or durable evaluation receipt. Generated mappings have no registration or publication path. The validator and private workspace retain their transaction and audit boundaries.

## 22-25. Independent benchmark, gates and overall results

The independent fixture author froze seven development and 24 held-out targets. A second reviewer verified all 21 distinct concept/edition pairs. Four synthetic descriptions containing a literal rejected by the unchanged privacy filter were corrected before held-out evaluation. Reversing only those changes recovered the original hashes. The expected identifiers, selectors, outcomes and rationale remained fixed. The benchmark driver sends only source metadata and selector to the application. It runs each selected profile twice on the same store across close/reopen, checking exact receipt replay. The [fixture and scoring specification](../../tests/semantic-matching/README.md) contains frozen hashes, gates, metric definitions and offline execution instructions. The independent rescore reproduced exit 1. A fresh confirmation after restoring the runtime dependency tree reproduced all 24 substantive results on first execution and after reopen. The tables report the first scored run of the final policy.

| Metric | Count | Percent |
|---|---:|---:|
| Eligible targets with candidates | 16/23 | 69.57% |
| Proposed-association precision | 12/24 | 50.00% |
| Acceptable association recall | 10/14 | 71.43% |
| Top-1 target accuracy | 8/13 | 61.54% |
| Top-5 target recall | 9/13 | 69.23% |
| Strong top proposal precision | 7/8 | 87.50% |
| Incorrect strong classification rate | 1/8 | 12.50% |
| Ambiguity detection | 1/2 | 50.00% |
| Correct distinct abstention | 8/11 | 72.73% |
| Incorrect abstention on positive targets | 0/13 | 0.00% |
| Unmatched precision | 6/7 | 85.71% |
| Unmatched recall | 6/8 | 75.00% |

## 26-32. Domain results, incorrect strong proposals and coverage gaps

| Domain or installation | Eligible coverage | Proposed precision | Top-1 on positives | Top-5 on positives | Strong precision | Correct abstention |
|---|---|---|---|---|---|---|
| Banking | 5/6 (83.3%) | 3/9 (33.3%) | 1/4 (25.0%) | 2/4 (50.0%) | 1/2 (50.0%) | 1/2 (50.0%) |
| Insurance | 4/6 (66.7%) | 3/4 (75.0%) | 3/3 (100.0%) | 3/3 (100.0%) | 2/2 (100.0%) | 1/3 (33.3%) |
| Manufacturing | 3/5 (60.0%) | 2/3 (66.7%) | 2/3 (66.7%) | 2/3 (66.7%) | 2/2 (100.0%) | 3/3 (100.0%) |
| Native | 1/3 (33.3%) | 1/1 (100.0%) | 1/1 (100.0%) | 1/1 (100.0%) | 1/1 (100.0%) | 2/2 (100.0%) |
| Cross-domain | 3/3 (100.0%) | 3/7 (42.9%) | 1/2 (50.0%) | 1/2 (50.0%) | 1/1 (100.0%) | 1/1 (100.0%) |

- Banking B05 accounts for the single unsafe strong result. The matcher did not compare accentColor or themeId with the proposed concept. B02 missed the ontology abbreviation IBAN and B03 ranked account and client instead of account statement. B06 retrieved both accepted current and legacy identifiers, but ranked investor first.
- Insurance I04 explicitly penalized an object/boolean contradiction but retained checksum valid as an ambiguous proposal. I06 could not propose alternative roles for home versus host jurisdiction. I05 correctly abstained on a vehicle repair estimate outside the installed insurance register's coverage.
- Manufacturing M01 missed Factory. The shipped synonym manufacturing plant is untagged. M05 abstained on opaque technical metadata and unsupported prose. M06 explicitly identified the unsupported allOf selector.
- Native N02 correctly abstained because IOF IndustrialInventory was absent. N03 lacked enough technical metadata to support a meaning. Native N01 identified a capability offering.
- Combined C01 retained competing identifier interpretations in different graphs. C02 distinguished the host country. C03 missed Airway. Its ontology synonym air route is untagged. Accepting every untagged synonym as English would violate the language profile. These are lexical policy/retrieval gaps. No target establishes a causal rate solely for missing English labels.

Seven of 23 eligible targets (30.43%) had a correct strongly supported proposal. Eight more received reviewable alternatives and seven had no proposal. The remaining strong proposal was wrong. No automatic acceptance or publication took place. Additional business context is needed for generic codes, identifiers and jurisdiction roles. Future optional AI could be evaluated on misleading descriptions, abbreviations, implicit business roles and paraphrases using a new independent split. This benchmark measured no AI improvement.

## 33-35. Reproducibility, performance and workload isolation

All 24 result sets matched after reopen, including order, evidence and edition. A separate exact replay in each store returned the same private candidate receipt. Total first-pass retrieval was 5.20 ms. Summed end-to-end matching time was 1635.09 ms including five lazy constructions. All samples used local synthetic documents and a single selected target. A zero-capacity queue, one matcher per workspace and bounded postings limit concurrency and work. Cooperative deadlines do not guarantee hard CPU preemption or cancellation of a committed append. Large catalogs, sustained saturation and production tail latency remain unqualified.


The Native mixed-load test committed the existing machine-temperature and fourth-provider synthetic graphs through the validating store API (293 triples), prepared discovery reasoning and used two matcher callers with one discovery caller. Of 12 attempted matches, six returned MATCH_BUSY. Eight discovery searches observed the same published snapshot. Maximum search duration was 4.07 ms in the final reactor, within the configured 2,000 ms deadline. This measures a small permission-scoped query without an active provider lease. A previous diagnostic failed SHACL validation when the fourth-provider fixture was loaded without its companion contract graph. The corrected setup validated the complete fixture before measurement. The previously accepted warm empty-snapshot load observation retains its original scope.

## 36-42. Standard checks, dependencies, hygiene, documentation and repository protection

| Check | Evidence state and observation |
|---|---|
| Offline Java 27 Maven clean verify | PASS. 26 successful projects. 822 distinct identities, 0 failures, 0 errors, 0 skips. Exact class/name comparison with all 804 accepted identities found 18 additions and no removals or renames. The additions comprise 17 matching profile cases and one signed-principal isolation and overlapping-load case. |
| Independent quality benchmark | FAIL, scorer exit 1. Five separate JUnit profile executions succeeded in importing, matching and replaying the 24 held-out targets across close/reopen. They are outside the 822 reactor identities. [Full metrics and per-domain denominators](../../tests/semantic-matching/acceptance-results.json) |
| Semantic, security and resource tests | PASS for the exercised profile. The reactor ran ontology, SHACL, semantic-engine, registry, lease, REST and MCP regression. Focused checks covered a real en-US IOF synonym and asserted parent, exclusion of an uninstalled term, lexical language admission, Unicode and locale, cooperative interruption, owner and scope denial, mixed explicit references, bounded selection, private provenance and unchanged published head. Saturated index limits, every schema facet and every annotation vocabulary lack dedicated boundary tests. |
| Dependency analysis | Four existing ontology distributions were added with test scope for the five-profile benchmark. Dependency analysis initially found that a shorter transitive test path displaced the native ontology from the runtime tree. An exclusion on the Banking alignment fixture restored the native compile path through persistence. The corrected runtime dependency tree is structurally identical to the accepted integration tree, including 44 dependency coordinates and their scopes. No AI, translator, search or vector dependency was added. Existing offline Maven artifacts were used. A new vulnerability advisory scan is NOT_APPLICABLE to unchanged runtime coordinates. |
| Code and documentation review | Independent review identified authority, datatype contradictions, path context, competing source references, receipt replay and evidence persistence issues. Corrections preceded final scoring. Native Java additions have SPDX headers and class documentation. ROADMAP and ADR 0027 record the superseding English-only D47, D45-D54, revised 24.5.3 and Step 25 AI deferral. The active design and persistence contracts specify the implemented private profile. |
| Historical qualification | REUSED as historical evidence only. Step 24.5.1 manifest and versioned adapter behavior were also exercised by fresh regression. Step 23 MCP product profile remains PASS; official general-purpose conformance remains FAIL (exit 1). Full packaged installation, cold restore, restart, conformance and load matrices were NOT_RUN in this increment. |
| Protection | Filesystem-only entry capture, checked private copy, per-path SHA-256 manifest of 4,611 files including Git metadata, one raw index, no linked worktrees or active Git directory/index overrides. Both entry indexes equaled 30c811bdbb7dced5b9d8149484c96065647fc1145b742b3feea5f0519dd87019. Three historical indexes verified against retained fingerprints. Work and builds ran outside the IDE checkout. The delivery set covers 23 paths. The predelivery comparison observed a concurrent IDE edit to .idea/workspace.xml outside that set. No Git commands or authenticated remote operations were used. The existing credential incident remains OPEN under the maintainer exception. Rotation or revocation is unverified. |

Run evidence is in the local temporary directory kb2452-ubmaqjgh. entry.json records the entry snapshot, final-freeze.json the second freeze, development and held-out contain raw rankings and scoring output, standard-final.log and test-identities.json record Standard verification, and closing.json records delivery verification. Historical reports and ontology resources are protected inputs.

## 43-44. Remaining blockers and next decisions

Quality prevents Step 24.5.2 acceptance. Correct handling of semantic contradictions needs independently developed evidence about the business meaning of a target and its fields. Exact text plus a generic object shape was insufficient. Tagged synonym support does not resolve untagged sector vocabulary, and available definitions are sparse under the conservative policy. Explicit abbreviations, property constraints and broader operation context need further qualification. No production automation percentage follows from these examples. An entirely unmatched call requires its selectors and policy to reproduce history. Exclusive retained heap after sharing, sustained saturation and hard worker termination remain unqualified.

Step 24.5.3 remains unstarted. It needs decisions on deterministic ambiguity resolution, English clarification questions without an LLM, reuse of approved mappings by exact target and business purpose, source/shape/edition applicability, cross-owner disclosure grants, historical revision compatibility, invalidation after drift or revocation, and when repeated questions can be safely avoided. Step 24.6 must assign approval authority, eligible policy classes, required supporting evidence, conflict and contradiction vetoes, human escalation, audit, revocation and publication controls before policy-based automatic acceptance can be considered.
