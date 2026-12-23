# ADR 0029. Immutable acquisition evidence

## Step 24.8.1.1 maintainer disposition (2026-12-06)

The maintainer conditionally accepts the qualified immutable acquisition evidence retention implementation and protected persistence execution boundary. Gates A–H are accepted within their documented qualified scope, including the reconstructed 890-test identity comparison, representative mixed-store compatibility and independent read-only review. Genuine physical storage failure and supported recovery remain **DEFERRED — NOT_RUN** to Step 27 Production Readiness and are mandatory before the first public release. This is not unconditional persistence Full Qualification. Step 24.8.2 implementation is authorized. Historical PASS, FAIL and BLOCKED reports retain their original meaning.

## B.2.2-E discovery deadline qualification decision

The maintainer preserves the configured 2,000 ms discovery deadline and accepts the existing remaining-duration handoff for concepts. Observed response completion at or below 2,000 ms passes; greater than 2,000 ms through 4,000 ms is a non-blocking warning; greater than 4,000 ms fails and requires investigation. This tolerance does not reset or enlarge the request budget, permit a successful result after a required timeout, or weaken cancellation, authorization or store-retirement behavior. No new public or internal absolute-deadline API, replacement concepts interface, deadline framework or further deadline hardening is authorized. Parent B.2 Full Qualification and final Gate H remain mandatory.

## B.2.2-D revised qualification scope

The maintainer deferred CS01–CS05 and the source-supported, unreplicated potential synchronous dependency cycle between different TDB2 stores. Existing cross-store nesting behavior remains unchanged and unqualified. The issue belongs to the post-release Distributed Semantic Registry — Raft Consensus & High Availability assessment in the [roadmap](../../ROADMAP.md), with no scheduled implementation date. This scope decision does not approve Raft, Apache Ratis, clustering or a persistence-interface change. Parent B.2 Full Qualification remains mandatory.

## B.2.2-D internal Model ownership decisions

The maintainer approved MO10–MO16 for the internal registry lifetime correction. Keep the original Apache Jena `Model` representation. An internally constructed model may transfer exclusive ownership to protected processing; its authoritative owner closes it only after the final actual use. Caller timeout or interruption must not close a model still in use by protected execution. Do not copy RDF triples, add graph-size limits, proprietary model locks, or a general model-lifecycle framework. Public `EnterpriseKnowledgeStore.commit` continues to borrow externally supplied models under MO17–MO22 below. These decisions preserve TX01–TX09, TS01–TS06 and SD01–SD07 and do not accept complete B.2.2-D.

## Public borrowing decision (MO17–MO22)

MO17–MO18: External Java callers retain ownership of their supplied Models; Karabakom never closes them. MO19: A public borrowed-input method must not return or throw while protected execution can still access that input. MO20: Timeout and caller interruption request cooperative cancellation, but an entered borrowed task keeps the caller waiting until its input is released. This is the narrow exception to bounded caller waiting; ordinary admission and operation deadlines remain effective. MO21: Do not add defensive RDF copies, Model locks, or graph-size limits. MO22: Trusted internal ownership transfer and REST, MCP, registry submission, and publication deadlines retain their accepted behavior. Transaction-backed Models must independently permit access on the protected worker; a longer borrowing interval does not make cross-thread transaction access valid. An arbitrarily stalled native operation can therefore stall a public borrowed call beyond its deadline. This decision does not accept complete B.2.2-D or Gate B.2.

**Accepted by the maintainer for Step 24.8.1.1 (ER01–ER06).**

Successful bounded metadata acquisitions retain the exact payload bytes covered by the acquisition SHA-256, alongside the immutable acquisition receipt in the private TDB2 workspace graph. The existing issuer, provider, source and attempt key identifies both records. A single store transaction commits them. Base64 is a reversible RDF literal representation; it does not normalize the document. The normalized private draft and published graphs remain separate. Existing store archive and restore operations include the workspace graph.

The store checks the digest before committing and on retrieval. The application service obtains the digest from the stored receipt, rechecks the live grant, and returns detached bytes. Newly written receipts declare retention. A missing original on such a receipt is an integrity failure. Older digest-only receipts remain readable and yield explicit original-evidence unavailability. No historical original is reconstructed or reacquired. Conflicting attempt reuse fails and exact replay preserves the stored bytes.

This applies to OpenAPI documents, MCP discovery and individual catalog pages, and A2A Agent Cards through their shared acquisition path. An individually successful MCP response retains its bytes even if a later page fails; this does not establish a complete catalog. Failed or denied responses do not retain payloads. Retention uses the existing acquisition byte ceiling and a one MiB store ceiling. It may preserve sensitive source content; source admission and current grants govern access, and source owners must account for the additional private storage. No transport credentials are stored with evidence.

Independent reviewer access requires separate qualification. No public evidence endpoint, semantic term, lifecycle state, storage system or dependency is introduced.

## Gate B.1 persistence execution decisions

The maintainer approved TX01–TX09 for the separate persistence execution boundary design (superseded implementation plan removed in AR.0.1). Application cancellation and listener shutdown must not physically interrupt active TDB2 I/O. A minimal internal, bounded, store-owned Java execution boundary must cover shared TDB2 operations, while preserving concurrent discovery reads, one active writer, synchronous service contracts, transactional governance and existing formats. Accepted work drains before store close; a critical or uncertain storage failure retires that store and prevents further use until supported offline recovery establishes health. Existing operational health and recovery mechanisms are reused, without a new semantic lifecycle state, Maven module or dependency. This is an architectural decision only; Gate B.2 implementation requires separate authorization. Gate B and Step 24.8.1.1 remain BLOCKED.

## Gate B.2.2-C.1 shutdown decisions

The maintainer approved SD01-SD07 for the incremental REST/MCP shutdown correction. SD01 requires consistent external admission closure for both transports. SD02 requires complete accounting of accepted handlers through their authoritative completion. SD03 keeps the JVM shutdown hook responsible while protected persistence work remains active, including beyond the operational deadline. SD04 records terminal native-release failure explicitly in existing diagnostics. SD05 accepts that such a failure during an already-started JVM shutdown may not change the process exit code; no successful release may be claimed. SD06 excludes forced termination, `Runtime.halt`, a process supervisor and unsafe forced dataset closure. SD07 preserves propagation of terminal release failure through ordinary explicit close. These decisions do not accept B.2.2-C or the parent gate.
