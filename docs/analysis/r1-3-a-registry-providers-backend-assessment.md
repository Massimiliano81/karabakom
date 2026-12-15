# R1.3.A — Registry and Providers backend assessment

Assessment baseline: clean `main` at `8020a1ad897b96d110ee65b824116c2ec50aa315`. R1.10.B is formally accepted within its qualified scope. The maintainer formally accepted R1.3.A and all D01–D25 on 2026-12-15 and authorized R1.3.B from `f23f9c3bd818831b1f78d2e19fcb1bc9eb72ffdd`. This is the implementation contract for R1.3.B. [Roadmap](../../ROADMAP.md) · [R1.3.B qualification](r1-3-b-registry-providers-backend-qualification.md) · [Engineering standards](../engineering/README.md) · [ADR 0032](../adr/0032-consolidated-semantic-platform-architecture.md)

## 1. Approved functional and graphical decisions

D01–D14 and the revised graphical reference govern the workspace. Registry is the initial authenticated destination when authorized, including for the initialized Local Administrator. It is the first available sidebar entry and has no sidebar children. Its main tabs are **Providers** (initial), **Approvals** and **Triage**. Open Capabilities through Provider Details. Approvals and Exception Triage are separate increments. Show their counts only when their own authorized backend contracts supply them. Pending and disabled account presentation and restricted bootstrap remain backend driven. The Local Administrator in restricted bootstrap uses Identity Provider administration.

| Sidebar entry | Children |
| --- | --- |
| Registry | |
| Tools | Semantic Explorer, Semantic Editor, Validation, Semantic Quality |
| Discovery Lab | |
| SPARQL Console | |
| System Health | |
| Administration | Identity Provider, Users & Roles, Policies, Audit Trail |

Use the official blue K, existing Material Design 3 light theme, teal accent, typography, shell, account controls and English localization. Hide language selection until a second locale is supported. The notification and help marks in the illustration carry no functional scope. The Providers columns are Lease, Provider, Origin, Domain when meaningful, Last updated and a simple details indicator. Select the whole row. Provider administration has no contextual menu or manual create, edit or delete action.

Every Studio table must occupy the available width of its parent content container. Tables expand and contract with the parent and as detail panels open or close, maintain readable minimum column widths and aligned headers and cells, and scroll horizontally only when necessary. Preserve narrow layouts and use responsive filter wrapping with approximately 16 logical pixels between controls. Carry forward the R1.10.B Users & Roles layout conventions. Provider Details has Capabilities, Contracts, Semantic Mapping, Instances and History, with no Overview tab. The functional description supplied with the assessment was available. A separate mockup image was absent from the task inputs, so visual comparison remains for R1.3.C/D design review. [Studio qualification](r1-10-b-2-users-roles-studio-qualification.md) · [Integrated layout evidence](r1-10-b-3-users-roles-integrated-qualification.md)

## 2. Current backend inventory

| Owner and entry point | Supported evidence and boundary |
| --- | --- |
| Registry `RegistrationService.context`, `submit`, `acquireTechnical`, `submitTechnical`, `status` and Server `RegistrationHttp` | `/api/v1/registration-context` and `/api/v1/registrations` intake/receipt paths are for the authenticated provider. `status` checks issuer, owner and technical source access where applicable. `ProviderClient.submit` and `status` use this Native lifecycle. `POST /api/v1/registrations/{openapi,mcp,a2a}` and the corresponding `/acquire` routes retain technical intake, with MCP/A2A `/supplement` when applicable. The context is provider scoped. [Registration API](../registration-api.md) · [SDK](../provider-sdk.md) |
| Registry `SemanticRegistry.handle`, `registrationResources`, `inspectTechnical` | `GET /api/v1/registry/registrations` with `After-Registration` returns up to 16 ascending receipt UUIDs. The live path uses `RegistryJournal.candidates(after)` then `govern(READ, completeScope)` before taking 16. `GET /api/v1/registry/registrations/{id}` has a complete Native subject or technical assigned-source gate, with a further technical qualification-scope gate. It can expose permitted private intake. `POST /api/v1/registry/mapping-reviews/inspect` inspects an exact governed review, independently of registration intake. [Registry OpenAPI](../registry-v1.yaml) · [Registry contract](../semantic-registry.md) |
| Persistence `Tdb2KnowledgeStore`, `RegistrationInbox`, `RegistryJournal`, `PublishedMembership`, `PublishedDescription` | `candidates` scans up to 10,000 received records with a two-second guard and materializes candidate envelopes. The separate `list` predicate method is also receipt oriented and cannot reenter storage. `nativeOfferingRegistration`, `visitPublishedTechnicalRegistrations`, `readPublishedRegistration`, `publishedFacts` and `describe` provide existing targeted read patterns. `activePublicationMembers` is a qualified publication helper with withdrawal and provenance checks. It is insufficient as the sole view of surviving offerings, legacy publications or historic withdrawals. `inspect` returns the latest workflow pointers and eight recent events, not a paginated history. The store owns membership and transactions. [Persistence](../enterprise-persistence.md) |
| Registry `RuntimeRegistry`, `MemoryRuntimeStore`, Server `RuntimeHttp` | `POST /api/v1/runtime/instances`, `GET/DELETE /api/v1/runtime/instances/{id}` and `PUT /api/v1/runtime/instances/{id}/heartbeat` serve provider-owned runtime operations. `inspect` is provider scoped. Internal `lookup` and `currentlyPublishedBatch` check exact pins with different purposes. `ServerApplication` attaches a single process owner in runtime profiles; a Registry profile can run without it. [Runtime OpenAPI](../runtime-v1.yaml) · [Runtime contract](../runtime-registry.md) |
| Registry `DiscoveryService.search`, `describe`, `authorizedCandidateRow` and `SemanticRegistry.publicationEligibilityBatch` | `POST /api/v1/discovery/search` and the session-admin exploration `POST /api/v1/discovery/describe` dispatch through `RegistrationHttp` where enabled (`describe` has an additional administrator check there). Search evaluates requested capability/contract compatibility and availability against a consumer grant. Describe operates on exact current resource revisions. Reuse scoped membership, ownership and pin checks as appropriate. Registry browse uses its own existing Registry read permission and makes a publication observation. [Semantic Discovery](../semantic-discovery.md) |
| Security `ResourceServer.govern`, `operator`, `scopedResources`, `authenticatedContext` and Registry `HumanAuthorizationBinding.bind` | Live store lookup through `Tdb2KnowledgeStore.humanUser`, signed scopes and separate managed and migrated jurisdictions. Application role `ALL` is reserved for the initialized Local Administrator session. `AuthenticatedIdentityHttp` projects `registryRead`; `AdministrativeHttp.applicationSession` verifies the administrative transport/session boundary. `ServerApplication` wires the verifier and the HTTPS routes. [Provider security](../provider-security.md) |
| Setup `Installation.startup`, `ConfiguredStorage.ontology`, `Composition.open`, `RuntimePolicy` | Verified `Installation.Loaded` contains the engine, composition identity and accepted lock JSON. The resolved `entryPoints`, `documents`, `graphs` and `alignmentEditions` describe what is loaded. Runtime and discovery toggles are separate service configuration. [Installation composition](../domain-setup.md) |
| Integration `ContractSource`, `TechnicalMetadata`, `NormalizedTechnicalContract` and Persistence `ImportStorage` | Immutable acquired evidence, pinned source/revision, normalized operation shapes and qualification evidence. Adapters are source adapters. Registry owns the governed association and publication. A source acquisition or document's title does not establish a provider or a published offering. [Registration API](../registration-api.md) |

## 3. Availability matrix

“Available” describes an existing supported contract at its stated boundary. A derivable item still needs the described scope and read logic. A missing item needs a contract or cannot be promised with current evidence.

| Field or operation | Status | Authority or gap |
| --- | --- | --- |
| Registry entry permission, exact read checks, Local Administrator ALL | AVAILABLE | `ResourceServer.govern`, live human lookup, HTTPS administrative dispatch. The existing permission projection is a navigation input. |
| Provider key | AVAILABLE | Configured provider ID returned by `ResourceServer.provider` and retained by `Envelope.provider`; confirm ownership through publication evidence before exposing it. |
| Provider name and description | MISSING | No governed provider-wide profile. Use configured ID as display name; description optional and absent in the first projection. Source and asset titles belong to their exact resources. |
| One row per provider, Default and Withdrawn views | DERIVABLE | Exact published offering membership plus committed withdrawal effects and current read jurisdiction. Pending/failed intake and replay receipts contribute no rows. `PENDING_CONFIRMATION` evidence for a first publication belongs to Approvals; `EXCEPTION_TRIAGE` diagnostics belong to Triage under their own scoped reads. |
| Origins | DERIVABLE | Trusted envelope and source/adapter provenance of the contributing published offering or qualifying withdrawal. Verify any legacy origin lacking equivalent evidence. |
| Available sectors and Domain visibility | DERIVABLE | Setup's verified composition, edition and selected closure. The number of recognized sector contexts controls presentation. |
| Domain assignments | DERIVABLE | Visible and edition-pinned semantic evidence with verified sector attribution. **UNCERTAIN** for shared vocabularies and legacy packets without a distinguishing witness; report unclassified. |
| Last updated | DERIVABLE | Committed effect and event timestamps, scoped to the visible publication/revision/withdrawal. **UNCERTAIN** for a legacy effect with no exact event or attributable snapshot delta; omit the time. |
| Live lease evidence and instance pins | AVAILABLE | Trusted internal exact `RuntimeRegistry.lookup`, limited to eligible live instances. It supplies no human inventory API or expiry history. |
| Provider lease summary and visible instances | DERIVABLE | New bounded batch projection over the same store and pin checks, with exact Registry authorization. Instances need an explicit safe DTO. |
| Confirmed expiry after reclamation, restart or disabled runtime | MISSING | Volatile in-process records only. Use unknown. Retained expiry observation before reclamation needs a small new read operation. |
| Provider collection, detail, search, filters, refresh and pagination | MISSING | Existing receipt-list traversal and Discovery searches do not implement grouping, scoped derived filters or provider pagination. |
| Capability count | DERIVABLE | A bounded count of distinct visible current offering identities is possible after complete scoped grouping. Omit it from the table and API. No independent count query. |
| Current capabilities and technical contracts by provider | DERIVABLE | Exact published association, active membership, pinned source/native operation and scoped linked definitions. See detail readiness. |
| Governed semantic mapping by provider | DERIVABLE | Exact visible association evidence where it exists. No authored semantic mapping exists simply because a technical source was acquired. |
| Published history by provider | DERIVABLE | Immutable journal and snapshots. Bounded event pagination and redaction are missing. |
| Approvals/Triage totals and global matching total | MISSING | No approved scoped count contract here. Omit all three totals. |

## 4. Authoritative provider identity and origin

The stable key within one installation is the provider ID in `ProviderPolicy.providers` (the configuration entry key). The policy maps one configured OAuth principal/client to `Grant(provider, enabled, permissions, namespaces)` under the trusted issuer. `ResourceServer.provider` resolves that grant only from a verifier-bound principal with the signed operation and current local authority. An ID is stable across receipts, revisions, sources, runtime instances and a reconfiguration that retains the same provider ID and ownership. Group by exact case-sensitive provider ID. Renaming or reassigning it supplies no automatic equivalence. There is no cross-installation identity promise.

Native uses `RegistrationService.submit` and checks assigned resources, namespace permissions and existing/new definitions. Technical paths resolve `ContractSource.id` and the pinned configuration, format and adapter against `Installation.technicalSourceOwners/Resources/Pins` and the authenticated provider before retaining a `TechnicalRegistration`. One configured provider can own Native subjects and several approved technical sources of different formats. None of those grants supplies a second identity. Receipt UUIDs identify immutable submissions, source UUIDs and revisions identify contracts, and stable asset and offering IRIs and exact revision IRIs identify semantic resources. `SemanticRegistry.ownerOf` resolves explicit assignment and the compiler-generated source convention. A generated prefix is used only with verified publication/compiler provenance. Runtime instance IDs are provider scoped and instances pin exact revisions, never a provider identity substitute.

Use published asset revision `asset/hasProviderRole` and offering `capability/providerDeclaration` (along with ownership, membership and publication provenance) as relationship evidence. `ProviderRole` is scoped to an asset/offering and is not a globally maintained provider directory. `OpenApiAdapter` leaves provider-wide descriptive fields empty, `McpCatalogAdapter` uses server metadata, and `A2aCardAdapter` takes the card's name and description. These describe individually authorized technical sources. Native resource labels describe their particular semantic subjects. No authoritative provider-wide display name or description is defined across the four origins. Use the existing configured provider ID as an accurate fallback and treat aliases, label similarity, endpoints, token claims and client IDs as unrelated to grouping. The provider ID is a logical identifier, never substituted with an OAuth client ID, subject, organization or namespace.

`Tdb2KnowledgeStore.envelopeInTransaction` identifies Native intake and preserves `TechnicalRegistration.origin` as `OPENAPI`, `MCP` or `A2A`; qualify against the source/adapter and committed offering effect. OpenAPI's compiled binding may use `REST`, which is a protocol rather than an origin. For current rows return the union of origins of authorized current offerings. For the withdrawn view return origins of authorized evidenced withdrawals of formerly current offerings. Deduplicate origins and receipts, resolve linked reuse to the original effect and check exact revisions. Emit origins in Native, OpenAPI, MCP, A2A order and sector IDs in ascending order. For compatibility data prove origin from pinned intake/import provenance before naming it: a legacy `Packet.intent` can carry an import, so the envelope's generic Native projection is insufficient alone. Unknown legacy origin contributes no guessed value. Exclude private and superseded-only origins from the current row. A replay, a qualification without publication, an endpoint URL and unverified descriptive text supply no origin evidence.

## 5. Domain context and derivation

Setup should expose a small typed sector context derived from the verified lock and loaded ontology references. Recognize actual selected Banking, Insurance and Manufacturing recipes from their relevant entry points, loaded document identities and editions, and Banking alignment context where selected. A catalog, installed JAR, advertised alias, dependency or vocabulary name in a string does not prove a selected sector. For example, Manufacturing uses IOF Supply Chain and SAREF4INMA, and limited Insurance uses IRO and FIBO; FIBO also occurs in Banking. Use the already supported composition recipes and graph roles. A composition can contain Native plus zero, one or several recognized sectors. Preserve the installation's Native semantic baseline in every case. [Installation examples and lock fields](../domain-setup.md) · [Manufacturing recipe](../../config/manufacturing.yaml) · [Banking recipe](../../config/banking.yaml) · [Insurance recipe](../../config/insurance.yaml)

For an authorized current offering follow `realizesCapability`, the exact governed capability/contract/slot semantic references, their canonical revisions and the edition-pinned targets already retained by the existing publication/qualification model. `SemanticRegistry.AssociationIdentity.targets` records category, selector, canonical identity and edition. Resolve verified citations and equivalences only in their documented direction and scope. Credit a sector only from an attributable, visible witness in the applicable loaded sector context. A generic Native meaning or a shared dependency alone is insufficient. Verify sector-specific attribution with fixtures before enabling a filter value. No search query, label, endpoint or second matcher classifies domains. If evidence yields two sectors, return both; if it yields none, return an empty array meaning unclassified in the visible view. The withdrawn view may use the authorized last published revisions, resolving their edition against retained authoritative metadata and returning only supported installed sector IDs. Missing or unverifiable historic context yields an empty array. Show the Domain column and filter only for more than one installed sector. Domain associations can still be returned in single-sector responses for uniform parsing.

## 6. Lease aggregation and limitations

`RuntimeRegistry.register/renew/inspect` verifies pins against exact current asset, offering, binding and semantic contract relationships and the applicable publication eligibility. A lease is for a provider and instance with one asset revision and bounded offering and binding revision sets. `lookup` is an internal trusted exact lookup; an empty result combines absent, expired, removed and ineligible evidence. `MemoryRuntimeStore.candidates` excludes elapsed deadlines, `get` may report `EXPIRED_LEASE` once and remove the record, and insertion can reclaim expired slots. Close/restart clears the store. A runtime-disabled installation can return semantic rows and unknown lease status. Server UTC expiry instants are diagnostic, and the monotonic deadline governs the comparison.

Reuse the existing runtime owner to add a bounded batch observation over the existing memory table. Take at most one pass over its policy-capped entries and validate a bounded set of relevant pins in batches, under the request deadline, with a final same-generation/deadline check. Do not send generations to Registry clients. Capture lease evidence only for wholly visible and verified instance pins. An instance with one hidden pin contributes neither row, count nor color. Ineligible or superseded pins never contribute. Initial red support can observe an elapsed entry still in this memory table before normal reclamation, with the same current pin and authorization checks. Reclamation, deregistration, restart and disabled or failed runtime reads yield no confirmed expiry. No tombstones or persistent lease storage are required.

For each provider, classify with this precedence over its visible eligible instances at one observation: any live lease with monotonic time remaining greater than `heartbeatSeconds` gives **ACTIVE**. Otherwise any live lease at or inside that threshold gives **EXPIRING**. If no visible live lease remains and an authorized retained expired entry is observed, give **EXPIRED**. If the read is incomplete or there is no such evidence, give **UNKNOWN**. One heartbeat interval uses existing policy; defaults are 30 seconds heartbeat and 90 seconds lease. Deduplicate by provider and instance ID. This is the best observed lease among the visible pins, not coverage of all offerings, endpoint reachability, application health or invocation success. Gray after red is expected if the evidence is reclaimed. Withdrawn rows are always unknown. [Runtime lease contract](../runtime-registry.md)

Use one page batch for status refresh. Background refresh is eligible only after qualifying a passive administrative session check that enforces the same TLS, Host, Origin, CSRF, generation and expiry rules without updating the idle timestamp. The current application dispatch calls `session(..., true)` and touches idle time. Allow at most one passive request per 30 seconds for a visible view, with one request in flight, backoff on 429/503 and cancellation after authorization loss. If passive dispatch is deferred, use explicit operator refresh. A status refresh revalidates the original authorized page anchors and observes their current leases. An explicit search refresh rebuilds the semantic rows and discovers new contributions. With a lease filter, a changed badge can prompt a search refresh, which reapplies membership and admits newly matching providers. No recurring search follows heartbeats.

## 7. Last updated

`RegistryJournal.Decision.time` is set by the server (`append`, `finishWithdrawal`). `EnterpriseKnowledgeStore.Snapshot.created` is a server commit time, with snapshot identity and parent/active/reference memberships. Receipt `received`, qualification time, confirmation time and provider-authored `declaredAt` have other meanings. Never use global snapshot creation or `latest()` alone. In particular `finishWithdrawal` adds a separate `WITHDRAWN` event via `link` and leaves the latest workflow pointer intact. A reuse receipt may report `PUBLISHED` without changing visible membership. Record UTC `Instant` as an ISO 8601 string ending in `Z`. Render it in Studio in the user's locale and timezone.

| Change | Effect on the visible provider timestamp |
| --- | --- |
| First publication or additional offering | Use the committed publication effect time for a newly visible offering. |
| Material semantic or contract revision | Advance when a new authorized active revision or exact associated published contract revision takes effect. Use the attributable commit time. A source upload, current release of an unrelated definition or an immutable historical reference alone has no effect. |
| Partial withdrawal | Advance from the authorized withdrawal event if a previously visible offering was removed and other visible offerings remain. Verify the removal using before/after membership and scoped provenance. A provider can remain current after withdrawal of one independent publication while another receipt still contributes an active offering. Keep the existing single Native offering and exact aggregate withdrawal rules; they do not authorize dismantling an aggregate packet. |
| Complete withdrawal | Show the last attributable withdrawal in the withdrawn view. Require explicit withdrawals of the previously visible offering lineages with no visible current offerings. Supersession, loss of eligibility, missing evidence and permission changes do not constitute withdrawals. |
| Pending/failed intake, no-op receipt or matching acquisition replay, renewal, view/detail open, refresh | No timestamp input. |

Take the maximum attributable timestamp over the current caller's relevant publication changes, including authorized removal effects. Exclude denied events and historical-only reference graphs from current membership. If current grants contract, a caller's computed value can go backward; this is a change of view. If no attributable timestamp can be proven, return `null` rather than use query time.

## 8. Authorization boundaries

Require live `registry:read` through `ResourceServer.govern` at entry and for each contributing scope. Ordinary users must meet the verifier's issuer, audience, signed and required scope conditions, active account and effective permission, and the exact operation-specific jurisdiction. `HumanAuthorizationBinding` keeps compatibility grants distinct from managed roles and their independent resource sets. Never widen a Registry grant using discovery permissions, a namespace string, another route's access, or a provider ID. Keep existing explicitly configured Registry operator compatibility as mediated by the verifier. Provider intake and heartbeat tokens alone confer no Registry read. Local Administrator ALL uses the existing live initialized admin session, with exact provenance and business invariants still checked. Bootstrap uses its existing limited listener and has no Registry data dispatch. [Current authorization evidence](r1-10-b-1-c-final-authorization-backend-qualification.md)

Start with the existing complete Native receipt and technical source gates. Independently validate the scope of any supporting field: exact published member, linked contract/binding/role/semantic reference and relevant revision or history. Use the existing proven generated-source rule where applicable. A Registry read grant alone does not authorize private Mapping Review records. `MappingReviews.lookup/inspect` requires `mapping:review:read` over the exact revision and context, with unambiguous jurisdiction for administrator ALL. The separate `MappingReviews.approval` consumer path uses its own Discovery grants. Expose published association facts under Registry's exact scope and optional review decision fields only through the applicable existing review gate. Normalize missing, denied and hidden review evidence to omission, including a denied review that internal lookup can distinguish from an unreviewed revision. A field with an additional unreadable dependency is omitted or projected only when its atom remains semantically accurate. Do not bypass the complete-receipt gate using a grant to one subject from a Native multi-subject packet. Partial provider visibility can span independent receipts and exact generated scopes. All row evidence, Origin/Domain filtering, timestamps, lease coloring, pagination and search use that same authorized subset. The list and details are labeled as visible to the caller. Never return a flag based on whether hidden contributions exist. “Withdrawn” means the caller's visible inventory is withdrawn; it does not assert global withdrawal.

Reevaluate permission on each request. After closing the pinned semantic read, recheck all contributing scopes and the service-entry permission in a fresh current authorization transaction, or verify an equivalent live authorization version, before release. `Tdb2KnowledgeStore.humanUser` uses `transaction(false)` and a nested read can run inside the current transaction rather than see a more recent commit. A second check within that same semantic snapshot is insufficient. Drop and rebuild a result or fail closed if a contributing scope changes in flight. Never advance a page with stale authority. Verify the exact relevant publication revision at the response boundary. Do not publish store head IDs, counts of examined candidates, raw journal evidence, partial failure diagnostics, security attributes or redaction counts. Unknown and out-of-scope detail IDs have the same generic 404, after the route-level access gate. In-flight observation cannot recall a response already sent. No response cache shared across callers. Explicit or background refresh and authorization failures must clear stale protected rows in Studio.

Wire the same direct HTTPS Registry management dispatch in `RegistrationHttp` and `AdministrativeHttp.applicationSession`. Preserve the same-origin Web cookie, Host checks and applicable Origin and CSRF checks (including read-only JSON POSTs), opaque desktop administrative bearer sessions, external OIDC and certificate validation. Keep scope-denial behavior, revocation and disabling live. Use `Cache-Control: no-store` on these routes. Backend-authoritative navigation is separate from row authorization; initialization and a navigation flag cannot authorize data.

## 9. Proposed bounded REST contract

Use the existing Registry HTTPS JSON boundary with two collection operations. Separate lazy detail routes are justified for the five paged sections. Implement and qualify the approved backend contracts in R1.3.B, including the minimum detail transport approved with this assessment. R1.3.D owns the separately approved details presentation and any subsequently agreed presentation-specific additions. JSON POSTs reuse the existing bounded inspect/search dispatch convention and avoid new raw query parsing.

| Route | Request | Successful response |
| --- | --- | --- |
| `POST /api/v1/registry/providers/search` (B) | JSON object. Optional `query`, `origin`, `domain`, `leaseStatus`, `visibility`, `pageSize`, `cursor`. Empty object yields Defaults. | `{composition:{installedSectors},items,nextCursor,leaseRefreshToken}`. Each row has `providerId`, `displayName`, `publicationState`, `origins`, `domains`, `leaseStatus`, `lastUpdated`. No total. |
| `POST /api/v1/registry/providers/lease-status` (B) | JSON object with `leaseRefreshToken` for exactly one returned page. No arbitrary provider enumeration. | `{observedAt,items:[{providerId,leaseStatus}]}`. Revalidate the original authorized current-page anchors and their contributing pins. Request fresh search if an anchor no longer qualifies or the token expired or was evicted. New contributions and pages enter through search. |
| `GET /api/v1/registry/providers/{providerId}` (B, consumed in D) | Safe existing provider identifier grammar, 1–128 ASCII letters, digits, underscore or hyphen. Optional `Provider-Visibility` header with the same enum as collection, default `CURRENT`. | `{provider:<row>,availableSections:[...]}`. Sections represent supported visible queries, never presence of hidden data. `WITHDRAWN` navigation preserves the view. |
| `POST /api/v1/registry/providers/{providerId}/{section}/search` (B, consumed in D) | `section` is `capabilities\|contracts\|semantic-mapping\|instances\|history`. JSON optional `pageSize`, `cursor`, `visibility` with the collection defaults. No extra filters initially. | `{providerId,items,nextCursor}`, with section DTOs in section 11. Instances add `observedAt` and `observation` (`OBSERVED` or `UNAVAILABLE`); an empty observation is possible. Withdrawn details keep History and only applicable historical evidence under History. An authorized known provider may return an empty section. |

**Filters and order.** Sort rows by ascending exact provider ID in ASCII order. Apply scope checks and aggregation before predicate evaluation and paging. The same row's visible fields must satisfy every supplied filter. `query` is trimmed, limited to 128 Unicode code points and matched as a literal substring of the visible ID or display name with locale-independent case folding. No pattern syntax or searches of underlying receipts or source contents. `origin` is one exact member of the returned origin array. `domain` is one installed sector ID or `UNCLASSIFIED` (empty domains) and is accepted only with over one installed sector. `leaseStatus` is one of `ACTIVE`, `EXPIRING`, `EXPIRED`, `UNKNOWN`, evaluated server-side at list time. `visibility` is `CURRENT` (default: at least one authorized current offering) or `WITHDRAWN` (only explicit visible full withdrawal as defined above). Filter omissions mean no restriction apart from visibility. Pressing Refresh reruns the current filters from the first page.

**Pagination and concurrency.** Default 16, maximum 64, minimum 1. Keyset after the last returned visible key; require one more authorized match to emit a next cursor. Return `null` at the end. Use an opaque integrity-protected, short-lived cursor bound to route, section/provider where relevant, normalized filters, page size and current caller/session. Use the same hard caps on all pages. No offset or count query. Use a consistent semantic read for each response and a single observation for the sampled runtime batch. Page traversal is live between requests: rows entering the result before the cursor require Refresh, rows can disappear and filter membership can change. Stable keys prevent duplicates in a forward traversal, and new grants or revocations are rechecked. Never disclose a global membership head or invalidate a cursor solely because unrelated private work occurred. Section cursors use a stable, documented unique key (see section 11) and provide the same live continuation semantics. Return no cursor on an incomplete or failed read.

**Status token.** Use an opaque, integrity-protected page token bound to the same caller and view and backed by bounded process-local exact authorization and publication anchors. Return `leaseRefreshToken: null` for empty or withdrawn pages, when runtime is disabled, or when an anchor exceeds the cache budget. Use a two-minute idle TTL on anchors and renew it only after successful full reauthorization of the original anchors. Return the same usable token through its renewed TTL; preserve the response shape of the refresh route. The TTL is independent of administrator session expiry. Token state supplies only a targeted reauthorization and pin check. No caller-supplied pins are accepted as evidence. Malformed, tampered or wrong-context tokens have the same generic 422. A valid expired, evicted or now-inapplicable token gives a generic 409. Stop the timer and offer explicit search on 409. A process restart invalidates its tokens. Bound this volatile state by entry and byte caps and clear it at shutdown. The token grants no access.

**Work and error budget.** Proposed initial ceilings, to verify in B: 8 KiB request body, 256 KiB serialized response, 10,000 inspected records or expanded facts per request, two seconds wall budget, the existing listener-wide 120 requests per minute and two shared Registry admission permits, and existing per-provider/process runtime capacities. Charge all provider routes to those budgets. Cap any page anchor cache at 256 entries and 16 MiB total, with at most 64 KiB per page; issue no refresh token when an anchor exceeds its size bound. Document and exercise route-level contention and passive polling under load before adopting tighter route-specific limits. Account for work below the output limit, including candidate discovery, RDF/decision decoding, edges/history, authorization, lease sampling and response allocation. Derive a monotonic deadline once and pass it through every layer. Keep a distinct test for sparse scoped access, high fan-out, bad tokens and competing requests. If a budget prevents computing a correct page, fail explicitly. Never silently truncate rows, status samples or evidence to present an apparently complete result. Tune concrete ceilings based on qualified workloads, with the existing secure cleanup and cancellation ownership.

| HTTP result | Meaning |
| --- | --- |
| 400 / 415 / 422 | Malformed shape/values or invalid page size (400), unsupported media/encoding (415), syntactically valid but inapplicable filter or invalid signed cursor (422). Unknown fields, duplicate JSON members, whitespace-only nonsensical field values and unsupported query strings are rejected consistently; an empty search term is equivalent to omission. |
| 401 / 403 / 404 | Failed authentication (401), denied route authority or browser security check following existing session behavior (403 or existing authentication denial), or same generic 404 for absent and out-of-scope detail under a live Registry read grant. An authorized collection with no matches is 200 with an empty list. |
| 405 / 413 | Wrong method (405), body or projection bound exceeded (413). Return stable safe diagnostic codes. |
| 409 | `REFRESH_REQUIRED` for an expired page anchor or material visible-page conflict; no reason exposing individual denied resources. |
| 429 / 503 | `RATE_LIMITED` for rate/concurrency admission, with `Retry-After` where known; `PROVIDER_READ_UNAVAILABLE` for semantic deadline, shutdown or infrastructure failure. Transient runtime-only failure may appear as unknown/unavailable; it must never look expired. |

Reuse Registry correlation and error representation (`{"code":"..."}` and `X-Request-Id`), map projection errors explicitly, and audit/rate-limit under current rules. Responses expose a safe code and correlation only, with no raw exception, credential, policy attributes or candidate cardinality.

## 10. Representative proposed responses

Illustrative HTTPS JSON, using fictional configured provider IDs. For brevity, these list pages end at the first page. Refresh tokens are opaque examples. All rows and arrays reflect the caller's visible view.

### Native-only installation with runtime disabled

```json
{
  "composition": {"installedSectors": []},
  "items": [
    {
      "providerId": "native-inventory",
      "displayName": "native-inventory",
      "publicationState": "CURRENT",
      "origins": ["NATIVE"],
      "domains": [],
      "leaseStatus": "UNKNOWN",
      "lastUpdated": "2026-12-10T09:00:00Z"
    }
  ],
  "nextCursor": null,
  "leaseRefreshToken": null
}
```

### Single sector, Domain controls hidden

```json
{
  "composition": {"installedSectors": ["BANKING"]},
  "items": [
    {
      "providerId": "loan-services",
      "displayName": "loan-services",
      "publicationState": "CURRENT",
      "origins": ["OPENAPI"],
      "domains": ["BANKING"],
      "leaseStatus": "EXPIRING",
      "lastUpdated": "2026-12-11T12:15:00Z"
    }
  ],
  "nextCursor": null,
  "leaseRefreshToken": "opaque-page-token"
}
```

### Combined sectors, multiprotocol provider and unclassified provider

```json
{
  "composition": {"installedSectors": ["BANKING", "INSURANCE", "MANUFACTURING"]},
  "items": [
    {
      "providerId": "enterprise-services",
      "displayName": "enterprise-services",
      "publicationState": "CURRENT",
      "origins": ["NATIVE", "OPENAPI", "MCP", "A2A"],
      "domains": ["BANKING", "INSURANCE"],
      "leaseStatus": "ACTIVE",
      "lastUpdated": "2026-12-12T10:20:00Z"
    },
    {
      "providerId": "shared-directory",
      "displayName": "shared-directory",
      "publicationState": "CURRENT",
      "origins": ["NATIVE"],
      "domains": [],
      "leaseStatus": "UNKNOWN",
      "lastUpdated": "2026-12-09T08:30:00Z"
    }
  ],
  "nextCursor": null,
  "leaseRefreshToken": "opaque-page-token"
}
```

### Multiple runtime instances for that provider

This detail section is observed at 10:21:00Z with a 30-second heartbeat interval. Instance east has 65 seconds remaining and west has 15, so the provider's visible status is ACTIVE. Exact IRIs shown here are illustrative revision identifiers.

```json
{
  "providerId": "enterprise-services",
  "items": [
    {
      "instanceId": "east",
      "assetRevisionIri": "urn:example:asset:r4",
      "offeringRevisionIris": ["urn:example:offer:r8"],
      "bindingRevisionIris": ["urn:example:binding:r2"],
      "leaseStatus": "ACTIVE",
      "expiresAt": "2026-12-12T10:22:05Z"
    },
    {
      "instanceId": "west",
      "assetRevisionIri": "urn:example:asset:r4",
      "offeringRevisionIris": ["urn:example:offer:r8"],
      "bindingRevisionIris": ["urn:example:binding:r2"],
      "leaseStatus": "EXPIRING",
      "expiresAt": "2026-12-12T10:21:15Z"
    }
  ],
  "observation": "OBSERVED",
  "observedAt": "2026-12-12T10:21:00Z",
  "nextCursor": null
}
```

### Partially authorized view of the same provider

This caller can inspect only the OpenAPI contribution. Neither instance from the previous example has a wholly visible pin set for this caller. The timestamp is for the visible contribution. The response itself contains no flag indicating that any evidence was filtered out.

```json
{
  "composition": {"installedSectors": ["BANKING", "INSURANCE", "MANUFACTURING"]},
  "items": [
    {
      "providerId": "enterprise-services",
      "displayName": "enterprise-services",
      "publicationState": "CURRENT",
      "origins": ["OPENAPI"],
      "domains": ["BANKING"],
      "leaseStatus": "UNKNOWN",
      "lastUpdated": "2026-12-11T12:15:00Z"
    }
  ],
  "nextCursor": null,
  "leaseRefreshToken": "opaque-page-token"
}
```

### Explicitly withdrawn provider in the caller's authorized view

```json
{
  "composition": {"installedSectors": ["INSURANCE"]},
  "items": [
    {
      "providerId": "retired-policy-api",
      "displayName": "retired-policy-api",
      "publicationState": "WITHDRAWN",
      "origins": ["OPENAPI"],
      "domains": ["INSURANCE"],
      "leaseStatus": "UNKNOWN",
      "lastUpdated": "2026-12-13T16:30:00Z"
    }
  ],
  "nextCursor": null,
  "leaseRefreshToken": null
}
```

## 11. Provider Detail readiness and section contracts

A provider ID is only a selector. Resolve it in the same visibility mode and scope as the collection, independently of any previous list call. Canonical and exact revision identities are separate fields. Every section is independently paged. Commit effect identities for history and current pins for other sections prevent accidental rebinding to a new revision. Using a well-formed ID with no authorized projection returns the same 404 as an unknown ID. The detailed graphical design still needs approval.

| Section | DTO, stable order and evidence |
| --- | --- |
| Capabilities | Each item has `offeringIri`, `offeringRevisionIri`, `capabilityIri`, and `capabilityRevisionIri` when the declared canonical meaning pins one, plus `assetRevisionIri`. Order by offering IRI then exact revision IRI. Visible published active membership and `realizesCapability` establish the distinction between an abstract capability and an authorized concrete offering. Historical/referenced-only revisions belong in History. |
| Contracts | Each item has `contractIri`, `contractRevisionIri`, `origin` when proven, and optionally `sourceId`, `sourceRevision` and `bindingRevisionIri` when independently visible. Order and deduplicate by the full visible tuple (contract IRI, contract revision, binding revision, origin, source ID, source revision). Empty components sort first. Multiple receipts for the same tuple merge. Hidden fields cannot split a row or act as a tie-breaker. Follow `commitsToContractRevision`, supported published interface/specification/binding relationships and exact integration source/revision evidence. Native exposes its governed declaration and applicable bound technical specification. OpenAPI, MCP and A2A retain their existing source/normalized contract representation; offer safe references or purpose-built projections to the authorized parts. No raw bytes or private acquisition metadata by default. |
| Semantic Mapping | Each item has `offeringRevisionIri`, `evidenceId`, `targetIri`, `edition`, `category` and a visible exact `targetSelector` from the retained canonical association. A real governed mapping may add its `mappingRevisionIri` and direction when both endpoints and the review evidence are authorized. Order and deduplicate by the visible tuple of offering revision, evidence ID, category, selector, target IRI, edition and optional mapping revision. Hidden fields cannot split a row or act as a tie-breaker. Use visible published semantic references and relevant exact confirmation or effective Mapping Review evidence in `SemanticRegistry`. Do not use technical source similarity or treat REST/OpenAPI source contracts as independently authored semantic models. Omit the presentation or render not applicable for absent meaningful associations. |
| Instances | Each item has `instanceId`, `assetRevisionIri`, `offeringRevisionIris`, `bindingRevisionIris`, `leaseStatus`, `expiresAt`. Order by instance ID within provider. Use the same bounded batch as summary and return only wholly visible current pins and observations. Omit tokens, generations, endpoints, metadata fields and private credentials. An unavailable runtime observation is explicit. |
| History | Each item has `eventId`, `registrationId` when permitted, event `type`, `at`, and exact authorized affected revision references (stable IRI separately where meaningful). Types: `PUBLICATION`, `REVISION`, `WITHDRAWAL`. Order by decreasing event time then ascending immutable event ID. A published event may reference its authorized immutable registration identity. If an event's scope is inseparable from a hidden resource, withhold the event. Traverse journal links and applicable immutable membership deltas within caps. Redact raw reasons, actor identity and workflow/private intake evidence. Never reissue a formerly authorized raw packet under an old page token. |

## 12. Minimal architecture changes and feasibility

1. **Registry** owns the read projection, its semantics, authorized joins, deduplication and trimming. Prefer an internal provider read component beside `SemanticRegistry`, reached through the existing Registry management boundary. Use `ResourceServer` for current read decisions and existing generated-source-aware authorization. Preserve publication and Discovery eligibility as their current respective contracts. Semantic list membership describes committed active offerings; runtime eligibility can become unavailable independently. Sources with invalid or unverifiable provenance never supply a row.
2. **Persistence** supplies bounded narrow batch readers through existing storage capabilities. Begin with active stable `CapabilityOffering` identities joined to active exact revisions through `core/isVersionOf`. Verify the revision's realization, role and contract relations, matching active asset and exact source provenance. The stable identity carries the offering type, as checked by `RuntimeRegistry.verifyPins`. Use existing Native offering and technical publication indices and the existing journal provenance, including withdrawals that live outside the latest pointer. Use scoped candidates to reduce work where existing exact jurisdiction or assignments allow it. For withdrawn visibility and history, use a bounded traversal of relevant committed effects with a supported explicit terminal limit; exclude pure intake, failed workflow and equivalent replay as contributors. Use private records only internally for verification of independent visible effects. Preserve legacy behavior through a bounded provenance fallback where supported. Storage returns typed facts and effects, never an opinion on what the caller may see.
3. **Runtime** supplies a bounded read of the existing lease table over exact pinned subjects with an optional dependency when runtime is enabled. Batch once per page or filter observation. Where evaluating a lease filter needs every authorized candidate status, use a single capped pass over the already scoped candidate pins and the existing table, not a series of provider/instance calls. Reuse shared publication/pin checks and keep lock ordering and deadline cancellation safe. Existing Runtime routes, provider lease authority and ownership remain intact.
4. **Setup and Server** expose a sanitized sector context from the verified loaded composition and route JSON DTOs via the existing `ServerApplication` and `RegistrationHttp`. Add only the read-only route shapes approved for implementation and update Registry OpenAPI and its current specification in the same change.

Use one semantic read boundary per result and batch projections by exact candidate; revalidate before releasing the response where the current interfaces cannot pin consistent evidence. Prefer bounded source queries and a targeted journal read over receipt pagination followed by global regrouping. Establish cap enforcement on actual storage rows, not just aggregates returned by the query. A pure read can fail closed when it cannot complete within budget. The current inventory does not establish a directly seekable provider or withdrawal view. `visitPublishedTechnicalRegistrations` filters to active technical publications, and its pre-index fallback may scan intake per source. `activePublicationMembers` can exit for an entire receipt after a withdrawal; it cannot enumerate withdrawal events or determine current successors. B must qualify a dedicated, bounded read of committed withdrawal effects and active lineage before claiming complete withdrawn or History results. In B, demonstrate with retained fixtures that the existing membership and journal traversal can meet the agreed corpus and limits, including a large private backlog and sparse authorized results. Do not silently drop restorable legacy publications, substitute last receipt state, or assume every affected definition is in an active offering index. If a necessary view cannot be built correctly within the limits, document the specific missing lookup and measure it before proposing an evolution of existing authoritative publication metadata. An independent persistent provider index is outside this assessment.

The existing receipt endpoint would page duplicate provider keys before filtering/grouping and can surface authorized private intake; it cannot be wrapped by Studio as a provider index. Discovery answers compatibility at capability and contract level for its own grants and runtime policy; making it a provider listing would conflate those boundaries. A long-lived provider cache would also need to track authorization, publication and edition changes and has no demonstrated necessity. A short-lived refresh token contains only page anchors and has no inventory authority. No separate catalog, database, matching engine, application framework, frontend backend, dependencies or protocol-specific provider lifecycle is needed.

## 13. Implementation plan for R1.3.B

1. Confirm this contract and fixture cases. Establish a Level 2 trace for exact current/withdrawn memberships, true origin including compatibility data, timestamp effects and sector evidence. Inspect in particular how older manual/legacy publications and reusable Native members are resolved, how exact successors remain current after a partial withdrawal, and the actual cost of relevant journal traversal. Establish the measured bounded workload before making the API promise.
2. Implement bounded store reads for existing authoritative publication and withdrawal effects. Compare at a pinned snapshot against fixture assertions and authorize complete receipts and exact dependencies with the existing engine. Wire typed composition metadata and deterministic grouping, filter/search, live keyset paging and UTC times.
3. Attach optional runtime batch observation with complete pin visibility and monotonic thresholds. Qualify retained-expiry observation and reclamation. Wire the status refresh token with reauthorization and prove that repeated refresh of one page avoids broad read work.
4. Add protected HTTPS/JSON collection and refresh operations and their API documentation. Add the approved detail backend contracts. Keep graphical details and presentation-specific changes under their separate design checkpoint. Complete independent review and targeted packaged qualification before R1.3.C implementation.

## 14. Impact-based qualification

R1.3.A uses **Level 1** documentation, source tracing and independent critical design review. **Level 2** applies to R1.3.B across Registry, Persistence, Runtime, Setup, Security and Server. **Level 3** applies at the integrated R1.3.E milestone with the scoped packaged backend and approved Web/Desktop workflow, exact resource grant and denial tests, responsive tables and navigation. **Level 4** remains the existing final release gate on the actual candidate, including previously documented release blockers. [Testing strategy and evidence rules](../engineering/testing-strategy.md)

| B boundary | Required fresh checks and expected observations |
| --- | --- |
| Identity, origin and membership | Use the four acquired/Native confirmation fixtures to publish distinct offerings for one configured provider and a lookalike under a different key. Assert one row per exact ID, all four origins where visible, distinct stable/revision identifiers and no duplicate on replay/revision/instance. Include real partial and full withdrawal, supersession, reactivation, legacy provenance and private pending/failed isolation. |
| Meaning, timestamps and composition | Use pinned Native-only, single-sector and combined sectors, including Manufacturing/Insurance with shared FIBO contexts as applicable, positive edition-pinned witnesses, generic Native and shared/denied/old-edition negative cases. Check currently active versus referenced/historical roles, mapping review direction where surfaced, exact contract pins and UTC timestamp inputs for every transition in section 7. Assert preservation of the owning ontology and provenance. |
| Runtime | Clock-controlled component observations across active/expiring boundary and retained expiry, then reclaim/restart/deregister and disabled runtime. Multiple eligible instances, hidden multi-pin instances, superseded pins and heartbeat races. At least one packaged runtime status and registry-only profile case. Verify no generation/state leak, pin recheck and no broad semantic read on page refresh. |
| Authorization and transport | Packaged HTTPS, live admin ALL via Web cookie and desktop bearer, restricted bootstrap, signed ordinary human scopes with managed exact jurisdiction, separate migrated grant and independent out-of-scope sibling. Check immediate role/resource revocation and disabling including existing cursors and refresh tokens. Pause a semantic reader, commit a disable or grant removal, then verify the fresh authorization check withholds the result. Prove real administrator idle expiry with the passive poll running. Compare unknown and unauthorized details, verify an ordinary Registry reader receives no private Mapping Review evidence, and check search/time/color/count isolation, Origin/CSRF checks for POST, pending behavior, TLS and external OIDC. |
| Search, filters and workload | Independent expected results on sparse authorization, positive and negative literal searches, origin/domain/unclassified, withdrawn and lease filters, exact keyset boundary including 0/16/64 results and one extra visible match, live insertion/deletion and nonreuse of cursor across principals/filters. Test common high-fan-out, mixed current/history/private backlog, malformed input, rate-limit and deadline diagnostics, byte caps and cancellation cleanup. |

Use focused Registry/Server/Persistence/Setup module verification selected from the Maven reactor and extend only needed packaged fixtures, such as [four-origin canonical](../../tests/packaging/verify-four-origin-canonical.py), [Native](../../tests/packaging/verify-native-confirmation.py), [OpenAPI](../../tests/packaging/verify-openapi-confirmation.py), [MCP](../../tests/packaging/verify-mcp-confirmation.py) and [A2A](../../tests/packaging/verify-a2a-confirmation.py). Use isolated installations and the current packaged verification entry points. Favor focused addition to a relevant fixture over rerunning its obsolete historical sequence. Check exact ontology/graph provenance and edition behavior in the targeted runs. Separate RDF parsing, OWL, SHACL and broad matching campaigns are inapplicable if their inputs and production paths remain unchanged.

| Earlier accepted evidence | Reuse decision for B |
| --- | --- |
| [AR.7.2](ar-7-2-full-qualification.md) at `dc0b035333f91e6c1abb4669b8694b716a01ae45` | Qualified four-origin lifecycle/confirmations, exact revisions, governed withdrawal, discovery isolation and retained installation evidence inform fixtures. Projection effects are **AFFECTED** or **PREVIOUSLY UNQUALIFIED**. Unchanged ontology or lifecycle assertions are candidates for **UNAFFECTED** reuse only after input comparison. Use the final DiscoveryCatalogCheck, RuntimePinsCheck and current sector and four-origin outcomes as the qualified coverage of applicable legacy assertions. Preserve the accepted legacy-driver and performance comparison limits, historical coverage and physical recovery gaps. |
| [AR.8](ar-8-integrated-architecture-qualification.md) at `981dd1c45282fbdba6a0f6a9fbaf29480289bf4f` | Single store/server, lifecycle, graph isolation, shutdown and retained compatibility remain architectural evidence. New batch reads, shutdown/cancellation interactions and scale are **AFFECTED** or **UNCERTAIN** until tested. Earlier exceptional shutdown limitation and accepted replacement-fixture exception remain. |
| [R1.10.B backend](r1-10-b-1-c-final-authorization-backend-qualification.md) and [integrated result](r1-10-b-3-users-roles-integrated-qualification.md) | Accepted existing ALL, populated exact Native authorization, disabling/revocation, migrated-grant separation and session behavior inform fresh protected route checks. Unchanged account, audit and role primitives can be **UNAFFECTED** after comparison; the new endpoints, projection and Web/desktop workflow are **AFFECTED**. Preserve release-level and scalability limitations. |

For any reuse record the original result, artifact and configuration equivalence, dependencies, fixtures, semantic editions and execution environment. Treat uncertainty or changed assertions as fresh targeted verification. No B/E production or packaging result is claimed in A.

## 15. Maintainer decisions and checkpoint disposition

Approval of this assessment is the R1.3.B gate. Confirm the proposed conservative visible scope (including whole Native receipt and whole runtime pin set checks), reported lease semantics (retained red can become gray), and use of explicit refresh to reapply a dynamic lease filter. Confirm the read-only contract shape, the minimum detail transport in B and measured limits as B acceptance criteria. Any sector attribution that the fixtures cannot prove remains unclassified. If the bounded persistence route, including retained historical data, is insufficient, bring the measured gap back before changing the persistent contract. Approvals, Triage and their counts need their own authorized projection. R1.3.C/D/E follow their approved sequence and individual implementation gates.

**Independent critical design review — PASS.** A separate reviewer traced the draft and corrections against Registry, Runtime, TDB2, Mapping Reviews, Server session dispatch and accepted qualification. Corrected three material findings: passive polling must preserve administrator idle expiry, the final grant check needs a fresh transaction, and private Mapping Review evidence needs its existing exact permission. The review also prompted explicit withdrawal traversal limits, active stable/revision joins, bounded page anchors and deterministic detail keys. The reviewer rechecked the corrected assessment and roadmap and found no remaining material design defect. B must establish bounded legacy and withdrawal traversal on representative installations.

**R1.3.A verification — PASS.** Level 1 documentation checks confirmed 15 assessment sections, all five roadmap sequence entries, 81 local links, Markdown tables and inline code, six JSON examples covering the requested cases, and `git diff --check`. Builds, production code verification, ontology campaigns and packaged execution are **NOT_APPLICABLE** to this assessment-only change. The proposed API and its limits are **NOT_RUN** and await implementation and targeted qualification in B.
