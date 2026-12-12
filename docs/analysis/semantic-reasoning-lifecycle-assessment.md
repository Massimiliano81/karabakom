# Step 23.6.2.1 - Semantic reasoning lifecycle and performance

## 1. Executive summary

**Step 23.6.2.1 PASS at Architectural Assessment + Targeted Experimental Validation level.** The most promising bounded implementation trial is to prepare one detached, serialized OWL Micro session for packaged discovery's installed ontology union before accepting requests. Enterprise publication need not rebuild that session. The matcher still needs the authorized, current enterprise projection on every search. The experimental boundary matters: preparing once improves isolated matching, but neither a cold-start timing nor equality of ground triples qualifies a deployed service.

The failure remains observable with the shipped 2,000 ms policy. An installation-wide deadline increase has no demonstrated worst-case guarantee. Overall Step 23 remains FAIL, Step 23.6.2 CONDITIONAL and Step 24 on hold. Production implementation and Step 23.6.3 require separate maintainer authorization.

## 2. Current reasoning architecture

| Entry / owner | Work and lifetime |
|---|---|
| Installation startup; verified engine owned by the Knowledge Store | Resolve the accepted local lock, documents, transitive imports and graph roles. Build one immutable in-memory knowledge graph. TDB2 holds versioned enterprise packets. One registry provides ephemeral runtime leases. No runtime ontology hot reload. |
| REST discovery and MCP semantic_search to DiscoveryService.search | Resolve discovery grant, validate criteria, start absolute budget, detach PublishedDescription through membership.describe. Query candidates with parameterized SPARQL. Filter grants, current publication, protocol, technical details and availability. Sort before result limiting. Close description and query executions. |
| DiscoveryService.classEvidence / compareClass | Follow authorized mandatory output slot's class citation. Ordered pair cache shared by the search and ContractCompatibility input-class callback, at most two distinct pairs. Repetition across candidates reuses a completed match in this one search. |
| Tdb2KnowledgeStore.compareOutputClasses | Store lifecycle read lock, remaining budget, installed engine and QueryScope.ontologyUnion(). Class, directional objective, en, explorer query bounds 128/128/8192, depth 1 and at most two ground calls. Equal IRIs use ASSERTED_ONLY and still inspect kind. Unequal pair cache miss opens and closes one session even when the subsequent matcher needs zero entailments. No production bindSchema step. |
| SemanticEngine.openSession to ReasoningEngine.open | Allocate private asserted same-term model, index class terms, copy up to 200,000 distinct triples in KnowledgeGraph.readReasoningInput. End ontology dataset READ, then OWLMicroReasonerFactory.theInstance().create(null), ModelFactory.createInfModel, synchronous prepare and elapsed-time check. Record graph build UUID, selected descriptors, provider, Jena version and options. Failure closes partial models. No enterprise instances are bound separately here. |
| SemanticEngine.match to SemanticMatcher.match / Work.run | Kind query on scoped asserted graph, oriented asserted equivalence/subclass edges, bounded path, then ground checks where applicable. Property-kind API uses subPropertyOf/equivalentProperty. Mutual positive subsumption can establish equivalence. Store's discovery callback selects CLASS. Match output distinguishes completion, origin, unknown and limitations. |
| ReasoningSession.entails | Ground asserted membership has precedence; inferred graph supports positive consequences under incomplete OWL Micro. Runs synchronously, serializes with other operations and close. Detached model has no ongoing TDB2 read. Session poisoning/close releases resources. Generic callers may reuse their own ready session. |
| ContractCompatibility.assess / compare, MappingCompatibility, UsageEligibility.evaluate | Assess required slot meanings, constraints, pins, directional mapping review and provider-specific effective authority on the authorized projection. These decisions combine with binding evidence and runtime state. No HermiT instance or global authorization cache in this path. |

Thus preparation is **per distinct unequal ordered comparison per search**, zero to two times, independent of transaction or knowledge revision count. The factory singleton and cached rule definitions are distinct from a new configured reasoner, bound InfGraph, InfModel and owned prepared session. HermiT is an isolated OWLAPI assessment provider in tests/reasoning/run.py. It supplies neither runtime discovery nor a replacement for bounded OWL Micro.

```mermaid
sequenceDiagram
    participant A as REST or MCP
    participant D as DiscoveryService
    participant S as Knowledge Store
    participant G as Installed ontology graph
    participant R as OWL Micro session
    A->>D: Search as principal
    D->>S: Detach granted head and pinned references
    loop Visible candidate and ordered pair cache miss
        D->>S: Compare offered to required
        alt Equal IRIs
            S->>G: Asserted scoped class-kind check
        else Unequal IRIs
            S->>G: Copy ontology union within READ then end
            S->>R: Create, bind, prepare, check elapsed time
            S->>G: Inspect kinds and asserted edges
            opt More evidence required
                S->>R: Ground entailment
            end
            S->>R: Close private session
        end
    end
    D->>S: Check latest snapshot
    D-->>A: Authorized ordered candidates or typed failure
```

[Reasoning contract](../reasoning-engine.md) / [Reasoning ADR](../adr/0005-scoped-discovery-reasoning.md) / [Matcher ADR](../adr/0006-scoped-semantic-matching.md) / [Store ownership and revisions](../enterprise-persistence.md)

## 3. Root cause and remaining failures

The [exact body](../../tests/packaging/discovery/cross-domain-item-batch.json) and [sector fixture](../../tests/packaging/discovery/sector_contracts.py) define all four requests. Each uses composition d03774ba910c15abbbd45a953ee1e09c1c588dc4aeb2b82cf88d65f5048c1d74, capability batch, input lotNumber/identifierReference and output batchReference in urn:fixture:manufacturing:intake:manufacturing:. Only the last component of requiredOutputClass changes, under https://saref.etsi.org/saref4inma/. Output offered ItemBatch must satisfy the required class. Evaluate batchOffer1, batchContract1 and active batchBinding1 for service1 at restored head 58350b79-076d-47eb-9a34-6818ed1fc39e. The 204-document, 19-entry lock includes native, FIBO, insurance, IOF, SAREF and SSN plus dependencies. No explicit historical schema pin, selected alignment or mapping review in these four bodies.

| Required | Underlying decision | Expected compatible | Historical REST at 2 s / 5 s, elapsed ms |
|---|---|---:|---|
| ItemBatch | Known class identity, zero ground checks | 1 | 200 in 115 / 200 in 134 |
| Batch | ItemBatch subClassOf Batch, asserted edge establishes forward direction | 1 | timeout in 3,105 / 200 in 4,210 |
| Item | Neither subsumption nor equivalence established. Two genuine ground checks. PARTIAL/NOT_ESTABLISHED; asserted-only yields INCOMPLETE | 0 | timeout in 2,417 / 200 in 2,870 |
| belongsToItemBatch | Class required, property found. UNSUPPORTED/NOT_EVALUATED, OTHER_KIND. Zero ground checks | 0 | timeout in 2,719 / 200 in 2,408 |

Unequal IRIs share the preparation-before-match path. The historical controlled store reproduction and budget checks locate the bottleneck there; HTTPS elapsed time alone cannot identify the precise expiry checkpoint for each later call. Prepared matcher times in the retained cross-domain suite were 5, 41 and 5 ms respectively (whole matcher, including asserted queries). The original misleading persistence failure on equal IRIs has already been corrected. No causal inference about Flight Recorder follows from the earlier successful execution. [Remediation record](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md")

## 4. TBox/ABox dependencies and invalidation

| Operation / stored input | Depends on | Invalidation boundary |
|---|---|---|
| Installed ontology comparison | Native modules, selected domain documents, complete resolved import closure, ontology individuals in selected ONTOLOGY graphs, graph descriptors, build and OWL rules | New graph build, edition, scope, configuration or provider; same installation name is insufficient |
| General semanticUnion or explicitly selected data reasoning | All roles admitted by that scope, including applicable assertions. BIAN individual classification has different consequences when assertions are included | Changed selected inputs, including published knowledge revision if a snapshot view participates |
| Contract candidate, field/schema and binding | Active enterprise packets, exact contract and schema revision/element pins; explicitly included historical references | New head or composition; historic evidence remains pinned and requires current visibility |
| Governed mappings and authority | Approved directional endpoints and revisions, composition, policy, context, identity, evaluation time, review state and grants | Issue, approve, revoke, expire, withdraw, grant or head change; reevaluate per request |
| Availability and access | Current runtime leases and permitted resources of this principal | Runtime lifecycle, clock, access policy and head checks independent of ontology |
| Exploration tools | semantic_concepts searches the installed ontology-only scope; semantic_describe follows the limited current-resource contract | Preserve existing admission and projection. An internal reasoning index confers no read privilege |

For example, the generic engine qualification observed 17 BIAN Service Domain classifications as ArchitecturalElement in SEMANTIC_UNION and none in ONTOLOGY_UNION. A global TBox-only replacement would lose such consequences. Ontology membership is defined by graph role, not by stripping triples containing individuals. The installed ontology session has no enterprise packet dependency. An arbitrary inference context containing published facts needs both input composition and exact knowledge revision; an installation identity or revision number alone is unsafe. [Setup and edition selection](../domain-setup.md) / [Scoped reasoning measurements](../reasoning-engine.md)

## 5. Apache Jena 6.3.0 lifecycle

Inspected the installed jena-core-6.3.0-sources.jar, SHA-256 a2f061f83f25e0668fd5f7790516f3f27815b63bd4ab65a1b604433c8ae28d08. The tagged classes are under jena-core/src/main/java/org/apache/jena. [Versioned source](https://github.com/apache/jena/tree/jena-6.3.0/jena-core/src/main/java/org/apache/jena)

* **Documented.** Reasoner.bindSchema returns a specialized reasoner which can bind multiple data graphs. bind produces an inference graph over the supplied data. Schema and instance triples can occur on either side. prepare forces initial processing otherwise possible on first query. Raw data and inferred view serve different questions. Deductions expose a provider-specific subset; ground answers may be produced at query time. [Inference API](https://jena.apache.org/documentation/inference/)
* **Version-specific.** OWLMicroReasoner uses hybrid rules, OWL translation and transitive closure caching. GenericRuleReasoner.bindSchema prepares a schema FBRuleInfGraph and returns a GenericRuleReasoner. Its bind still creates and rebinds a data inference graph. The original OWLMicroReasoner.bind override explicitly enables datatype range validation; the generic return path differs. API support for reuse alone does not establish semantic or validation parity.
* **Invalidation.** InfModelImpl delegates prepare, rebind and reset. FBRuleInfGraph.prepare is synchronized and short-circuits if prepared. rebind invalidates prepared state when the underlying input needs reconsulting. reset clears backward-engine state and this implementation marks the graph unprepared. Neither method atomically switches published versions for active requests. getDeductionsModel can be absent or a live deductions wrapper; copying it cannot qualify all backward consequences or evidence origins.
* **Ownership.** FBRuleInfGraph.close halts the backward engine; BaseInfGraph.close closes its bound data graph. Bind private data with explicit ownership. Never hand a closeable live TDB2 graph to an owned inference model. Multiple child graphs may depend on the bound schema, so the schema must outlive them. Reclamation and isolation of a schema-bound pool remain unqualified.
* **Concurrency.** General model API operations lack a default thread-safety guarantee. Internal synchronized methods do not cover a full multi-query match or iterator lifetime. Transactions give a consistent dataset view on the calling thread. They do not make a detached mutable inference graph concurrently shareable. [Model concurrency](https://jena.apache.org/documentation/notes/concurrency-howto.html) / [Transaction API](https://jena.apache.org/documentation/txn/transactions_api.html)

## 6. Baseline performance

The retained cross-domain store experiment copied 168,320 distinct triples in 237 ms and prepared in 3,532 ms. Manufacturing copied 13,692 in 10 ms and prepared in 67 ms. Equal-class matching took 5.7 ms asserted-only versus 5.5 ms on a prepared session. Baseline uninstrumented repeatability consisted of three 100-request series on the corrected identity path, including five independent cross-domain starts in the first series. The first median/p95 were 56.21/349.2 ms. Neither statistic measures the unequal-pair path. The historical 5 s store control also had a cold overrun at 5,238 ms. [Measurement scopes and per-start ledger](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md")

## 7. Candidate strategies

A retains today's open/match/close. B specializes a reasoner on the ontology and binds fresh private data per operation. C prepares the existing exact-scope session at startup. D ties a prepared context to published revision as well as composition when it includes enterprise knowledge. For today's ontology-only comparator such a key duplicates identical work on unrelated writes. E precomputes class/property hierarchy and equivalence observations; it needs correct orientation, evidence origin, bounds, missing terms and incomplete states. F uses the already-supported explicit discovery.deadline-millis setting up to 5,000; it retains all preparation work. Deferring a fresh open until the first ground check could help Batch and wrong-kind but would still leave Item paying cold preparation.

## 8. Controlled experimental methodology

Before candidate execution the plan bounded the workload to one fresh installed JVM per representative composition with two ordered matcher passes, cross-domain repeated fresh opens versus same-session matches, separate schema binding and small materialized ground lookups, and one two-caller session experiment. The packaged control used two fresh isolated cross-domain JVMs, the four field probes followed by the four original class bodies, at 2 s and 5 s. A small independent synthetic union versus schema/data split tested positive class, individual, property and range entailments before and after removing and restoring facts. Insurance checks limit extrapolation across domains. No full reactor, upgrade sweep, cold restore qualification, JFR or production modification.

Windows amd64, Intel Core Ultra 9 275HX, 24 logical processors, 63.5 GiB physical RAM. Isolated fixture and current-service observations use the retained corrected package and Temurin 27.0.1.0.2. Shared host, competing JVMs, filesystem cache and JIT order are uncontrolled. Elapsed time within Java, sampled heap used, process CPU time and client wall time have different scopes. Small samples describe these runs only. A single measured session cannot determine long-term retained memory.

## 9. Experimental results

Fresh results on the verified installations below are in milliseconds unless marked otherwise. Startup runs through Installation.startup, including verification and graph load, in a newly launched JVM. It excludes process launch, prior Setup apply, enterprise-store verification and listener readiness. The copy and OWL preparation columns are additional startup work for C. CPU is cumulative process CPU consumed between the installed and prepared samples. Multiple cores can contribute during a millisecond of wall time.

| Composition | Startup | Triples | Copy | Prepare | Used heap before to after, MiB | CPU ms | GC count change |
|---|---:|---:|---:|---:|---|---:|---:|
| Native | 587 | 829 | 11 | 48 | 6 to 12 | 297 | 0 |
| Banking | 3,496 | 155,954 | 106 | 1,258 | 186 to 490 | 4,000 | 2 |
| Manufacturing | 1,102 | 13,692 | 15 | 218 | 28 to 82 | 2,078 | 0 |
| Insurance | 2,859 | 155,492 | 116 | 1,223 | 536 to 248 | 5,547 | 4 |
| Cross-domain | 2,149 | 168,320 | 207 | 1,681 | 197 to 531 | 6,250 | 0 |

The setup-only profile locks recorded composition IDs native 6379108a022cbb9e998ea76958b1f4172f4fbc7bd8a2c5c16ac19af53e5de4c4, banking c937a07b643a5e4f2f4f700135fed83313706049ec560dfc1b7057e83d750834, manufacturing 43a4dac595a4dbe39252c97c5b174f4cb1e773b319634f02e17ca436e7650c8a, insurance 264c55ad76b89d7d6504f2c5d0ddfc0b848a6d51c7191dc5a98ecaa5c9f9df31 and cross-domain as in section 3. Each profile created one session for two matcher passes; the cross control also created three independent fresh sessions, one per unequal comparison.

All micro JVMs used G1, -Xms256m -Xmx2500m. Reduced used heap across a GC, particularly in insurance, does not measure a negative session size. No forced-GC, retained-object or RSS attribution. Cross-domain installation plus eager copy/prepare totaled approximately 4.04 s before enterprise service startup overhead. Parsing alone was not separately timed.

| Cross-domain probe | Fresh observation |
|---|---|
| A, fresh open and whole match | Batch 1,549 ms; Item 1,645 ms; wrong-kind 2,199 ms, including preparation 1,434/1,501/2,112 ms. Subsequent fresh opens in an already running JVM. |
| C, one eager session, first / second matcher pass | Identity 97.91/1.59 ms on the asserted branch; Batch 15.67/6.21; Item 57.96/10.71; wrong-kind 34.20/5.03. Setup cost paid once. |
| B versus ordinary Jena binding, separate JVMs | Schema-bound factory create 20.52 ms, bindSchema 1,801.90 ms. Two private empty-data attach/prepare observations 960/1,208 and 1,040/1,371 ms. Ordinary provider create 24.25 ms, attach/prepare 31/1,607 and <1/1,401. Both bound request constructions alone exceeded 2 s here. |
| D | At a single unchanged revision, one detached ready session has C's acquisition benefit. No changing-revision implementation or timing measured. |
| E | Four subclass ground booleans agreed in this slice. Four ordinary first probes 29.55/26.20 ms on two graphs, warm 0.087/0.024 ms. 4,000 table reads 0.832/0.128 ms. This times four preselected keys, not creation of a complete materialization. |
| Two callers, one cross-domain C session | External fair lock around complete matcher. First Item wait/total 0.01/186.10 ms, Batch 186.42/196.75. Warm Item 0/12.99, Batch 13.13/18.49. Includes time waiting for the other caller. Both decisions agreed. |

A separate cross-domain diagnostic read the durations already recorded by EntailmentResult. With 153 ms copy and 1,723 ms preparation, Item's two actual ground calls (subclass, equivalence) took 22.450 and 0.942 ms on the first pass, 0.054 and 0.084 ms warm. Identity, Batch and wrong-kind issued zero ground calls in both passes. These observations exclude the rest of the matcher and HTTPS overhead.

Fresh **unaltered packaged service**, one ordered REST sequence for each policy. Four field warmups gave the expected category vectors (1/0/0, 1/0/0, 0/1/0, 0/0/1). At 2 s, identity/Batch/Item/wrong-kind took 66/2,074/1,662/1,565 ms; only Batch returned 503 DISCOVERY_TIMEOUT. At 5 s they took 89/1,998/1,714/1,702 ms, all expected. Reproduction of one timeout is enough to fail the original sequence. Success of two historically failing requests in this run does not erase their historical failures.

Fresh simultaneous two-slot REST/MCP pairs, elapsed ms, with a separate JVM per policy:

| Deadline | Identity REST/MCP | Batch | Item | Wrong kind |
|---|---|---|---|---|
| 2,000 | 249/303 | 2,058/2,042, both timeout | 1,804/1,805 | 1,654/1,643 |
| 5,000 | 162/225 | 1,994/2,019 | 1,693/1,685 | 1,993/1,916 |

All eight 5 s responses matched the sequential normalized category payloads including revision and candidate data. Both stores passed archive verification after shutdown. A separate supplemental run sampled JVM CPU and working set before and after each simultaneous pair. In query order, server CPU-seconds at 2 s were 1.73/10.23/4.84/4.94, and at 5 s were 1.41/10.05/4.72/4.63. Working set across the four pairs grew from 1,023 to 2,753 MiB and from 1,079 to 2,699 MiB respectively. The 2 s run exited 1 on incomplete pairs; the 5 s run exited 0. No forced collections or live-object measurements. A larger budget did not remove the repeated CPU work.

A second resource run observed readiness and the complete workload (runtime registration plus four simultaneous pairs) in separate restored JVMs. Measurement includes transport and JVM warmup. Different source-file/compiled launch modes and C's second ontology load preclude treating the difference in readiness as the incremental production cost.

| Strategy | Launch to ready, ms | Workload wall, ms | Workload CPU, s | Working set ready / end / process peak, MiB |
|---|---:|---:|---:|---|
| A, 2 s | 4,955 | 6,183 | 21.719 | 1,289 / 1,521 / 1,588 |
| F, 5 s | 4,160 | 5,396 | 17.922 | 951 / 1,934 / 1,945 |
| C, 2 s | 7,064 | 695 | 5.453 | 1,363 / 1,571 / 1,573 |

The C workload used less total CPU in this run. Sampled resident memory and process peaks cannot establish a capacity limit or indefinite leak freedom.

## 10. Semantic correctness comparisons

The cross-domain session trial compared completions, forward assessment, relationship set, kinds, witness paths, ground claims/status/origin, limits and query counts against fresh matching. Batch remained asserted, Item retained both negative observations under open-world semantics and wrong-kind remained unevaluated. Empty compatible lists alone would have missed the difference between INCOMPLETE and NOT_ESTABLISHED. Class identity retained scoped validation. On installations lacking the term, the raw matcher may report an identity relation while availability is ABSENT; discovery must check expected kind and availability before accepting the match. Lower-level B and E checks alone cannot produce this evidence.

A separate synthetic Jena 6.3.0 experiment bound the same ontology to three fresh instance graphs. It tested A subClassOf C through B, inferred x type C, x q y through p subPropertyOf q, and inferred y type B through range. Ordinary combined-model and schema-bound models returned T/T/T/T with the facts, T/F/F/F with an empty instance graph and T/T/T/T on restoration. On the actual cross-domain ontology, B and ordinary binding also inferred type Batch for an ItemBatch instance and excluded the other private graph's instance. The bound child raw model lacked the asserted ontology subclass edge visible in the ordinary raw model. Preserve a separate asserted evidence source to distinguish its origin. This demonstrates selective dependence on the ABox and corroborates a narrow schema-binding use case. It does not test the enterprise publication protocol, historical visibility or equivalence of the complete OWL provider.

Existing packaged A and F use the identical semantic implementation. The retained historical evidence separately covers governed banking schema pins, grouping, mapping issue/publication/revocation, duration, authority and protocol parity. It applies to the qualified implementation. See section 24 for candidate-specific coverage. No timing advantage licenses changing output order, scope, explanation, binding visibility or pinned revision. [Semantic Discovery acceptance](semantic-discovery-final-acceptance.md) / [Retained governed controls](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md")

## 11. Thread safety

A/F allocate separate models; repeated timeouts can occupy both admission slots until synchronous provider calls finish. B cannot assume shared preprocessing resources are safe just because child data graphs are separate. C can reuse Karabakom's session serialization, with timed external admission across both adapters before entry. Queue time must consume the absolute request deadline. Recheck after acquisition and after provider work. Keep the queue bounded by admitted discovery concurrency; never maintain a background task after returning a timeout. A fair one-session gate is the smallest credible trial. A second private session would multiply preparation and memory, and needs measured contention to justify it. D additionally needs atomic version selection and retirement. E's lookup table could be immutable after construction; its builder, provenance and version handoff still require ownership.

## 12. Transaction and resource ownership

Tdb2KnowledgeStore.describe detaches the authorized active model and allowed references in a store transaction. Discovery holds the resulting description through the search and rechecks the head. Input copying for reasoning uses the ontology engine's dataset, separate from TDB2. The store lifecycle read lock prevents close while comparing classes. The proposed owner holds a detached session and its parent graph handle, never a long-lived TDB2 READ. Asserted explorer operations still require the installed parent graph. Model iterators and query executions must remain within their existing ownership scopes. For shutdown, stop admission, drain active leases, dispose the session before the graph and close the single store/registry through existing service ownership. A failed provider poisons its session; prohibit acquisition of that generation.

## 13. Publication and invalidation

| Event | Ontology-only prepared C | If a future context contains enterprise data |
|---|---|---|
| Registration, pending change, review without publication | Keep session. Pending packets stay private. | Build only from an explicitly eligible immutable input; never expose staging or unapproved data. |
| Approval/publication, mapping issue/revocation, contract/schema revision, offering withdrawal, endorsement invalidation | Retain session. Evaluate new authorized membership, pinned references, effective review and authority at request time. | Key by composition, eligible graph membership and exact published head. Deny acquisition of a mismatched handle, including during rebuild. |
| Failed transaction or rollback | Preserve verified installed context. Existing head determines visible knowledge. | Discard unpublished builder. A restored previous revision must match all inputs and access rules anew. |
| Snapshot recovery, cold restore, restart | Verify original lock/resources and store lineage. Rebuild under the new engine UUID; recreate runtime leases as required. | Rebuild from the verified selected revision. Never deserialize a prior process's Jena graph or infer readiness from a directory name. |

Prebuilding D before publication could leave orphaned work on a failed compare-and-set. Building inside the transaction prolongs the single writer and complicates cleanup. Building after commit requires an explicit readiness gate for the new head; lazy construction moves first-read cost back inside the deadline. None can silently fall back to the old head. C requires no additional two-phase enterprise publication, pending-knowledge barrier or transaction. Existing transaction commit and head validation remain authoritative. [Publication and recovery specification](../enterprise-persistence.md) / [Deployment and recovery](../platform-deployment.md)

## 14. Historical compatibility

The historical sector requests run on a restored head with its original composition. The matcher consults the installed ontology edition, while contract/data comparison follows the exact published pins and permitted historical reference membership. Successor publication alone does not establish that a predecessor has disappeared. Mapping approval is scoped to review revision, directed endpoints, context and installation; authority additionally depends on issuer, ownership, grants and time. A restored semantic head does not recreate old leases or historical authorization. Changing context ownership cannot broaden replay or imply that an arbitrary old TBox is available. Cover opposite outcomes for predecessor and successor at the same time. [Original acceptance and historical visibility](archive/historical-analysis-2026-12-12.zip "member: mcp-discovery-server-final-acceptance.md") / [Accepted live baseline](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation-closure.md") / [Directional mappings](../adr/0015-qualified-directional-mappings.md)

## 15. Zero Trust

A shared private ontology session may supply semantic evidence only after caller admission and authorized candidate projection. Preserve current principal/resource grants, allowed mappings, visibility of binding and technical details, provider-specific endorsements, and active availability. Never expose the session, raw triples, arbitrary inferred queries or a global cache of matches with caller-specific evidence. Prevent cache poisoning by admitting only the verified locked ontology graph and fixed limits. Release request-local evidence on completion. Test disjoint consumers, stale grants, unpublished and withdrawn packets, hidden binding, historic schema reference without grant and revoked mapping during discovery. semantic_concepts retains TBox isolation and semantic_describe its current limited resource projection. Preserve the accepted OAuth scope contract. [Concept and OAuth remediation](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation.md") / [Semantic exploration ADR](../adr/0024-semantic-exploration.md)

## 16. Deadline assessment

DiscoveryPolicy already accepts 1-5,000 ms and concurrency 1-2. The shipped defaults are 2,000 ms and one slot. DiscoveryService starts the absolute budget after grant and criteria admission. Copy, prepare, asserted lookup, inference and final checks consume elapsed time. The SPARQL builder also supplies its own query timeout. Copy checks periodically, preparation checks again after return, and synchronous Jena calls can overrun. Failure paths close partial input/session and release the lifecycle lock. These controls are observational; they provide neither prompt preemption nor a bounded maximum response time. Successful post-shutdown verification and repeated requests support cleanup for the measured fixture; heap retention after many timeouts is unqualified.

A fails the shipped workload. B's two measured attach-plus-prepare intervals alone missed it. C moves cold preparation outside the request deadline and has ample measured matcher headroom; service-level guarantees depend on acquisition, authorization, other queries and CPU contention. D has similar warm behavior but an unmeasured cold invalidation path. E has no qualified full match. F passed the tested 5 s sequence and pairs at the price of retaining expensive work and potentially longer slot occupancy. Neither policy guarantees success under load. Retain the shipped 2 s policy and use 5 s as a diagnostic only unless the maintainer separately accepts a service policy change.

## 17. Architectural decision matrix

Measurements are in sections 9-10 and the service comparison below. Architectural effects in the matrix are design deductions unless a measured result is cited. No composite score is assigned.

| Strategy | Semantic correctness, historical compatibility, determinism and authorization | Concurrency, transactions and publication | Startup, first/warm latency, memory | Invalidation, failure recovery, maintainability and scale |
|---|---|---|---|---|
| A - per pair | Current authoritative results, including historic pins, subject to timeout | Isolated sessions, current head/visibility; up to two simultaneous expensive opens | Current startup, copy/prepare per distinct unequal pair; transient duplicate heaps | Low implementation cost and simple disposal. Already fails at supported cross-domain size |
| B - schema-bound | Selected ground queries agree; provider subtype and preparation path differ. Witness and full service parity unproved | Requires safe schema lifetime and tested isolation of child binds; existing authorized projection still required | Costs schema startup plus child prepare. Two measured children each >2 s. Memory includes schema and children | More ownership and failure paths than A with no demonstrated speedup; decline |
| C - eager existing session | Preserves current matcher and graph boundaries; service trial compared complete category evidence. Reevaluate caller and history each search | One serialized session; bounded timed admission required. No TDB2 read retained or new head switch | Additional startup and resident state; shift recurring preparation out of first and warm requests. Large compositions approach existing 200k input cap | One owner/generation; poison and drain necessary. Moderate implementation cost. Contention and larger closures need qualification |
| D - revision context | Exact snapshot identity essential. Combining unapproved or differently visible data can alter reasoning even if later filtered | Requires consistent capture, atomic availability, reader reference management across writes; authorized projection still mandatory | Potential warm benefit, cold rebuild per effective revision and overlap memory unknown | Highest coordination/recovery burden; no measured reason to add enterprise facts to current comparator |
| E - materialized subset | Fast ground subset; missing kind, asserted-path precedence, inverse/equivalence evidence and incomplete answers make wholesale replacement unjustified | Read-only table can isolate readers after atomic build; cannot store access decisions | Low lookup time; full build, index size and explanation reconstruction unknown; all-pairs growth can be quadratic | Additional generated state, validity and edition management; high equivalence and maintenance burden |
| F - explicit larger budget | Same semantics when completed. Timely results are workload-dependent | Same isolation as A; longer expensive admission can affect other callers | No new startup/steady cache, no avoided work. Measured pairs completed at 5 s | Existing setting, minimal implementation effort; increasing default or changing acceptance is a policy decision. Larger ontologies can still overrun |

## 18. Recommended architecture

Recommend **C for a bounded implementation trial**, with the existing identity fast path and one per-engine, ontology-only, serialized prepared session for unequal pairs. A second session, generic revision context, cache of final matches and materialized hierarchy each add state with no demonstrated need in this workload. Scope the change to installations that enable the affected discovery path. Retain the public on-demand engine API for other scopes and callers. The experimental service assembly took 2,213 ms to load its separate read-only ontology engine and 2,009 ms to open its session (1,806 ms bind/prepare); heap used rose by 352 MiB across that open. Production should reuse the store's verified installed engine. The extra experimental engine and its load time are not production resource requirements.

At 2 s the eager HTTPS service returned the same complete ordered category/truncation digests for all eight sequential requests as A at 5 s. End-to-end identity/Batch/Item/wrong-kind elapsed 64/43/82/41 ms. Unequal matcher times were 7/36/4 ms with 0/2/0 ground calls. Concurrent two-slot REST/MCP pairs took 214/322, 64/76, 111/123 and 65/45 ms respectively. Only evaluatedAt was excluded from normalized cross-protocol comparison. Snapshot, all candidate detail and order matched F; closed archive verification passed. This experiment used real production routes against one isolated store and one runtime registry, with an alternate comparator injected through a temporary forwarding store interface. The temporary duplicate ontology load is a measurement limitation. Its intrinsic session monitor did not implement deadline-bounded waiting.

## 19. Proposed implementation design - subject to ADR

Use the single owner of the verified ontology handle for the prepared session. Bind it to graph build UUID, lock/composition identity (covering document hashes, edition and import closure), effective descriptors/scope, OWL Micro factory/rule configuration, Jena version and input bounds. Keep startup and operation budget policies explicit. A published head belongs to the request's detached enterprise projection. Only a scope containing revision-dependent assertions needs that revision in its reasoning context identity. Never persist or rebind a context across startup.

Keep DiscoveryService.search, candidate ordering, ContractCompatibility, governance, listeners and store ownership. Extend the discovery/store integration to prepare and close the optional session during service lifecycle. Reuse SemanticEngine.match and ReasoningSession; retain request-local cache, query options, real entailment and typed timeout causes. Separate fixed preparation allowance from remaining request allowance. ReasoningSession currently captures per-operation budget at open; provide a bounded call or internal overload to clamp it to remaining absolute request time without changing other callers. Exclude waiters after deadline and reject late results. Preserve reasoner context provenance: do not report a startup budget as the caller's operation budget. Define and test the public/in-process observable change to session options/context before adoption.

```mermaid
flowchart LR
    Owner[Single store owner] --> G[Verified immutable ontology graph]
    G --> S[One prepared detached session]
    Rest[REST] --> D[DiscoveryService]
    Mcp[MCP] --> D
    D --> V[Fresh authorized head and runtime evidence]
    V --> M[Directional matcher]
    M --> Gate[Deadline-aware single permit]
    Gate --> S
    M --> G
```

```mermaid
sequenceDiagram
    participant H as Service owner
    participant O as Installed graph
    participant S as Session
    H->>O: Verify lock, open store and ontology
    alt Discovery enabled
        H->>S: Open bounded ontologyUnion session
        alt Ready and ownership transferred
            H->>H: Enable discovery listeners
        else Failure
            H->>H: Release partial state and fail readiness
        end
    else Discovery disabled
        H->>H: Continue existing startup
    end
```

```mermaid
flowchart TD
    Grant[Authorize and project one head] --> Visible[Filter candidate and binding]
    Visible --> Miss{New unequal class pair}
    Miss -->|yes| Acquire[Timed acquire and recheck deadline]
    Acquire --> Match[Run existing match and release in finally]
    Miss -->|no| Fast[Cached request evidence or scoped identity]
    Match --> Policy[Check pins, policy, authority and runtime]
    Fast --> Policy
    Policy --> Head[Validate head and deadline before response]
```

```mermaid
sequenceDiagram
    participant W as Publisher
    participant T as TDB2
    participant D as Discovery
    participant S as Ontology session
    W->>T: Stage and validate candidate in write transaction
    W->>T: Commit immutable membership and head or abort
    D->>T: Read authorized current projection
    D->>S: Match within unchanged ontology composition
    D->>T: Recheck head before response
    Note over T,S: Publication changes enterprise evidence only
```

```mermaid
flowchart TD
    Failure[Provider failure or shutdown] --> Stop[Stop admitting leases to this session]
    Stop --> Drain[Drain admitted operations]
    Drain --> Close[Close session before parent ontology and store]
    Close --> Verify[Restart or recover with verified lock and head]
    Verify --> Build[Build once and publish ready handle]
    Build -->|failure| Down[Stay unavailable and release partial resources]
```

Prefer single construction during startup; no work per concurrent first reader. For provider failure, fail the affected operation, discard the poisoned generation and gate affected discovery until a single verified replacement is ready or the service restarts. Do not retry a query on another revision or launch unbounded rebuilds. Define whether failure stops the whole service or only discovery readiness before implementation. Admission, drain and close ordering must avoid waiting on a lease while holding a lock that its release needs. No mandatory publication migration, persisted inference, second registry or new external config is required. An ADR is warranted because the accepted detached caller-owned session policy gains a service-owned lifetime and readiness contract. [Engineering authority](../adr/0021-agentic-engineering-governance.md)

## 20. Proposed qualification strategy

After separate maintainer authorization, implement only the session owner/readiness lifecycle, timed acquisition and remaining-budget propagation on the existing comparator. Update current reasoning, discovery and deployment guidance to distinguish generic on-demand matching from packaged preparation frequency. ADR 0005 and older 5.5 performance tables describe historical evidence; leave historical records intact and identify the qualified current 6.3.0 scope in new guidance.

* Run focused engine/store/discovery tests for equal, absent and wrong kind; asserted hierarchy, genuine ground inference, incompatible requirements, typed timeout/late result, queue expiry and poison/close with active borrowers. Check contract options, witnesses, both directions, limits, and positive property relationships on generic API.
* Exercise one and two slots across both adapters, mixed grants, warm and first requests, racing close, failed preparation, bounded retry, publication/revocation during search and rejection of stale heads. Include pending and withdrawn knowledge, disjoint binding visibility, historical predecessor/successor schema pins and authority invalidation.
* Verify startup/readiness and heap on all selected editions. Run fresh and reopened cross-domain processes with the full historical eight-request sequence at 2 s. Preserve candidate order, revision, witnesses and protocol parity; compare complete normalized results. Repeat under mixed traffic, check post-shutdown archive integrity, drain and long-run memory, including repeated timeouts.
* Preserve all 672 accepted identities and the 671-test predecessor set. Focused regression and targeted packaged qualification belong to the implementation trial. Reserve complete final Full Qualification including required composition transitions and recovery for Step 23.6.4.

## 21. Risks and limitations

Cold startup, service readiness on startup failure, heap pressure, serialized queue delay and max asserted triples are material operating constraints. The five profile samples are descriptive. No peak-live-heap, sustained publication race, prolonged mixed-load fairness, hostile workload, cancellation guarantee or production capacity claim. Two-slot positive results cannot establish Jena thread safety. The injected engine has a separate build UUID from the store's built-in ontology engine; normalized discovery parity does not qualify every in-process metadata field. B's synthetic split and E's four ground keys do not qualify either design as a production matcher. No enterprise-aware D implementation was selected.

## 22. Open maintainer decisions

Decide whether to authorize the C trial and its ADR, the startup preparation allowance and acceptable heap/readiness budget, and how to expose startup/poisoned-session failure. Decide whether a restart is preferable to one bounded in-process rebuild. Establish acceptance for queue expiry, failure isolation and context metadata before exposing shared-session behavior. Any change to the shipped deadline needs separate scope and evidence. The Step 23.6.2 resumption Git-inspection exception still requires a separate disposition.

## 23. Repository preservation and reproducibility

No Git process was invoked in this assessment. The Step 22.8.2 per-command wrapper consequently has zero invocations. Filesystem inspection resolved the live .git directory (no linked worktrees entry) and the three retained Step 23 indices. SHA-256 observations at entry and close:

| Raw index path | SHA-256 at both observations |
|---|---|
| Live .git/index | 124e21c8d2ce1bbcc8242d53de57b21dabb22b1011812aa789dbe65ef2b5d5f8 |
| %TEMP%/kb2361-work/copy/.git/index | 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb |
| %TEMP%/kb236-final/copy/.git/index | 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb |
| %TEMP%/karabakom-236-4f4c0d39-d4e1-4cd0-95e2-a27242c1ef8f/checkout/.git/index | 30c951d66473d33f6dfcdead080936d3fc3c7fa3a354397ac0d32a234f791dbb |

The filesystem baseline included 1,870 existing files outside .git, including ignored and IDE files. Comparison excludes only this new report. The SHA-256 manifest of the 349 ontology source files was 645d2df73055d1134f16cdb0c5d973209ece18626bab8c2e66873a2df9c689c1. The 65 pre-existing files under docs/analysis had aggregate a356437fed668917da5de89430f32dfbae4e20e8af5afe4117284472eefbf064 (paths sorted, hash, two spaces, relative path, LF). Both sets matched. The accepted live Step 23.6 FAIL report remained **07915142264d48661731d5c353ebe26b7ea904ce370f8d31209d4a4dc77314a0**. Endpoint checks and avoiding Git in this assessment give no retrospective per-command evidence for the Step 23.6.2 resumption. Its exception remains open. The earlier Step 23.6.1.2 disposition applies only to its named report versions. [Preventive procedure](semantic-discovery-final-acceptance-closure-2.md) / [Separate prior disposition](archive/historical-analysis-2026-12-12.zip "member: mcp-oauth-concept-contract-remediation-closure.md")

**Local reproduction.** Use the retained accepted build and synthetic archives identified in the [historical runbook](archive/historical-analysis-2026-12-12.zip "member: mcp-cross-domain-persistence-remediation.md"). Each replay needs fresh, initially empty sibling directories under TEMP. Copy only the listed launchers/source files, not private fixture configuration, prior outputs or diagnostic streams. These are local experimental evidence aids; a clean source checkout alone lacks the retained synthetic archives and probes. Commands below run from the repository root in PowerShell.

```powershell
$built = Join-Path $env:TEMP 'kb2362-root-9sfzyvn7/src'
$micro = Join-Path $env:TEMP 'kb23621-micro-4dbcec98-e6c7-464a-9b71-9519bdd19de6'
$history = Join-Path $env:TEMP 'kb23621-history-9c3a3da9-92ca-4b49-981a-a789b4074785'
$audit = Join-Path $env:TEMP 'kb23621-assessment-e4rybhwt'
$replay = Join-Path $env:TEMP ("kb23621-replay-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $replay | Out-Null
foreach ($f in 'LifecycleProbe.java','PairProbe.java','run.py','pair.py','GovernedLease.java','governed.py','filtered.py','scope.py','filtered-scope.py','BindingData.java','bindingdata.py') {
    Copy-Item -LiteralPath (Join-Path $micro $f) -Destination $replay
}
py -3.14 -I -B "$replay/run.py" $built
py -3.14 -I -B "$replay/pair.py" $built
py -3.14 -I -B "$replay/filtered.py" $built
py -3.14 -I -B "$replay/filtered-scope.py" $built
py -3.14 -I -B "$replay/bindingdata.py" $built
foreach ($f in 'sector.py','sector-child.py','limit.py','limit-child.py','PreparedSector.java','eager.py','pairs.py','dual.py','clean.py','authority.py','audit.py','resources.py') {
    Copy-Item -LiteralPath (Join-Path $history $f) -Destination $replay
}
py -3.14 -I -B "$replay/sector.py" $built
py -3.14 -I -B "$replay/limit.py" $built
py -3.14 -I -B "$replay/clean.py" eager.py 2000
py -3.14 -I -B "$replay/clean.py" pairs.py 2000 5000
py -3.14 -I -B "$replay/clean.py" dual.py 2000
py -3.14 -I -B "$replay/audit.py"
py -3.14 -I -B "$replay/clean.py" resources.py A F C
foreach ($f in 'BindingProbe.java','binding_probe.py','ground.py') {
    Copy-Item -LiteralPath (Join-Path $audit $f) -Destination $replay
}
py -3.14 -I -B "$replay/binding_probe.py"
py -3.14 -I -B "$replay/ground.py" $built $replay
```

For the independent per-pair process samples, copy audit/resources.py and audit/clean.py into a separate fresh sibling under TEMP and run py -3.14 -I -B clean.py resources.py 2000 5000 there.

Compare application observations in the ledgers, including non-success entries, not just wrapper exit codes. Fresh JVMs use synthetic credentials, temporary datasets and allowlisted environment inputs. No heap/thread dumps or diagnostic recordings are required. The baseline runtime inventory found all 77 recorded JAR names and digests in the retained build, including the four corrected package hashes in the prior report. Root POM, 247 library files, all 349 non-build ontology files, eight config files, two tools and all 45 original test/packaging files matched that build by content. The additional delivered repeatability driver is outside the reactor sources. The retained 672-test result is used solely as evidence for that unchanged baseline.

| Sanitized evidence, relative to local directories above | SHA-256 |
|---|---|
| micro/cross-domain-session.txt | 3f0b204c5dc1d9430a91dbd032227561b0ddc6cc4f6db034755fea67d1a7202d |
| history/sector.txt | a9c285543d65a21f8243390640678d93254e4e91c1c2423a81a8e6ce5ecfb5b8 |
| history/limit.txt | d00e7623e281b6b7024f622f992112afaa7e821f020773751d8f91527b092297 |
| history/eager.txt | f65af3ee2199ef5d67b45036f5e8cf0d90a414800993856681559ebe44b0fc0d |
| micro/governed-result.txt | 220eca7b25b8c3237bac6947dc2b8fae563b6657e584ffa77eb241caf4e73d09 |
| micro/scope-result.txt | 37a90a48f0bbacf4c503a7130e5a5f47e5c16c89810a555c961e6aa63d558599 |
| audit/binding-results.txt | 6da5519bc11ed59ee0157856fd7e2a05c3d0956c4f163cf799add5db9b92f45c |

## 24. Assessment acceptance status

| Check | Evidence and disposition |
|---|---|
| Architecture, baseline, lifecycle, scoping, ownership, invalidation | PASS for source assessment and documented Jena constraints |
| Original 2 s cross-domain historical workflow, current code | FAIL; fresh Batch timeout reproduced in sequential and concurrent workloads |
| Corrected baseline reactor | REUSED; 672 passing, including all 671 earlier identities; zero failures, errors or skips. No reactor rerun |
| Targeted C sequential and mixed-adapter historical comparisons | PASS for the measured requests at 2 s and complete category/revision parity |
| C governed historical/published behavior | PASS for the banking synthetic archive 88b4529a1121603cc413ed5c2722a03a06b07077eb3f995509a9877b268fdb4c. Experimental adapter borrowed the actual owner's installed engine for this case. REST/MCP parity in nine phases covered pinned historical grouping (four member conditions at schema1), incompatible grain, archived revocation, pending approval, approved publication, subsequent revocation, offering before publication, published and withdrawn offering. Evidence: micro/governed-result.txt. These phases exercise coexistence; they need not invoke ground inference. |
| C authority and schema revision | PASS for native hosted controls on both transports. Pending vs published attestation, authenticated issuer evidence, concurrent duplicate publication, historic grouped schema and PT30M vs PT60M successor results agreed. Both experimental owner configurations passed; one early harness run failed before fixture setup because a relative TTL path resolved incorrectly. Replayed successfully from a scratch fixture tree / retained build root. Evidence: micro/scope-result.txt and history/authority.txt (SHA-256 68fe3f0d0c2f6d3813d45019d06466cb308082a61a9a66454b684ea0ba9a6174). |
| B / E / D | B and E passed only their specified subset probes. NOT_RUN for their full matcher semantics. D assessed by dependency and single-revision analogy only; a materialized enterprise head has no measured production use here |
| Repository and protected files | PASS for this assessment. Previous resumption exception remains with maintainer |
| Step 23.6.4 Full Qualification, full cold restore and MCP conformance | NOT_APPLICABLE at this level |
| Long-running memory, deterministic poison/recovery, publication race and overload acceptance of a production design | NOT_RUN; implementation trial required |

An independent architectural reviewer inspected the reasoning and transaction paths, checked the Jena subtype behavior, reviewed the report and verified the sanitized governance and authority outcomes. Review corrections clarified the exact graph-role boundary, wrong-kind property test, historical start count and separate fixture engine ownership. The author independently checked report links, evidence, ownership limits and preservation.

**Assessment PASS.** Controlled evidence supports proposing C with the implementation gates above. The shipped workflow still has an observed failure. Step 23.6.2 remains CONDITIONAL, overall Step 23 remains FAIL, and Step 24 remains on hold.
