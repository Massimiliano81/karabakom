# Runtime Registry

The runtime library shares one HTTPS listener and TDB2 owner with registration and governed publication. Each replica advertises exact published revisions. Runtime operations never create semantic snapshots.

```mermaid
flowchart LR
  SDK[Provider SDK] -->|HTTPS| HTTP[RegistrationHttp]
  HTTP --> Auth[ResourceServer]
  HTTP --> R[RuntimeRegistry]
  HTTP --> G[SemanticRegistry]
  G -->|governed publication| DB[(Enterprise store)]
  R -->|current membership read| DB
  R -->|private generation| RAM[(Process memory)]
  Trusted[Trusted exact lookup] --> R
```

## Deployment

Launch `org.karabakom.runtime.RuntimeHttp INSTALLATION PORT https` with the Server JAR and its runtime classpath. Use the existing TLS identity, security configuration, exact assignments and persistence configuration. Existing installations may omit runtime entirely. Policy changes require restart, which clears all leases. This section shows the defaults for all optional limits.

```yaml
  runtime:
    version: 1
    enabled: true
    lease-seconds: 90
    heartbeat-seconds: 30
    max-instances: 10000
    per-provider: 100
    max-offerings: 16
    max-bindings: 32
    identifier-length: 64
    request-bytes: 8192
    registrations-per-minute: 10
    heartbeats-per-minute: 60
```

Place this section under `karabakom` beside `setup`. The parser rejects unknown and duplicate fields. Lease duration is 2 to 3600 seconds. The heartbeat interval must be positive and shorter than the lease. The positive runtime budgets sum to at most 90 under the shared 120/minute window. POST consumes the registration budget. Reads, renewal and removal share the heartbeat budget. Excess requests receive 429. Two runtime handler permits limit simultaneous body reads and operations. Connections, the worker queue and TLS negotiation remain shared. Host-level floods can degrade all traffic.

Size the table for expected replicas and the budgets for heartbeat frequency, reads, retries and startup bursts. At 30 seconds, 30 replicas would use the entire 60/minute heartbeat budget before inspections or shutdowns. Stagger renewals. Storage includes one table key, lease and bounded exact revision sets per replica. Monitor memory with representative identifier lengths and revision counts. Registration scans at most the configured capacity to reclaim expired records and enforce provider quotas. Idle expired records remain within the capacity bound until reclaimed on access, registration, trusted lookup or explicit store cleanup. No active record is evicted.

## Eligibility and consistency

The key is the administrator-mapped stable provider and a case-sensitive ASCII instance ID containing letters, digits, underscores or hyphens. The provider chooses the instance ID and supplies exact immutable revision IRIs. Each selected offering must share a published provider role with the asset revision. Each binding must expose a selected offering and implement its exact contract revision. The registry checks active types, stable revision owners, assignments and composition digest.

A TDB2 read captures active subject facts and the snapshot UUID. Runtime operations never write to TDB2 or change the ontology lock. Historical graphs, inbox receipts and approvals confer no runtime eligibility. Publication of a successor can leave its predecessor in active membership. Offering-only withdrawal checks the active dependencies of its separately stored revision. Imported withdrawal checks the confirmed binding, offering and owned members together. All pins for a replica are checked again on inspection, renewal and trusted lookup. An ineligible pin suppresses that replica. Returned membership describes the observed snapshot. Publication can commit immediately after inspection. There is no cross-store transaction.

The runtime settings themselves are outside ontology selection and the registry policy digest. Adding runtime permissions to a provider's local security grant does change the existing registry policy digest. After restarting with changed grants, inspect outstanding validation and approval plans for staleness before publishing.

The trusted Java lookup takes provider, asset revision, offering revision and binding revision. A null trailing pin selects a less specific lookup. Results expose the supported sets, snapshot and wall-clock expiration. Empty results indicate absence. A store failure means unknown. Discovery enforces its independent consumer access policy. ACTIVE means the server observed an unexpired lease with eligible pins. Endpoint reachability, latency, health, SLAs and invocation authorization require separate evidence.

The internal Providers observation reads the same process-local lease table. It accepts
exact, authorized pin sets and publication evidence from the trusted Registry caller.
Every pin on an included instance must be visible and eligible at the observation.
A live lease within one heartbeat interval of expiration is `EXPIRING`. An elapsed
lease supplies `EXPIRED` while the entry is retained. Reclamation, removal and restart
leave `UNKNOWN` when no other instance supplies evidence. The Providers HTTPS
refresh binds observation to the original page's exact authorized pins and
publication effects. Runtime observations do not touch administrator idle time.
[Providers qualification](analysis/r1-3-b-registry-providers-backend-qualification.md)

The same explicit registration accepts eligible published OpenAPI, MCP and A2A binding revisions when the authenticated provider controls their assigned resources. Acquisition and publication do not create instances or leases. A published imported binding remains visible to authorized catalog discovery without a lease. An expired lease no longer satisfies operational discovery, but does not withdraw the binding or prove that its endpoint is unreachable. Discovery reports `NO_ACTIVE_INSTANCE` for both never-established and expired lease evidence; the runtime API can report `EXPIRED_LEASE` before an expired entry is reclaimed.

## Runtime HTTPS API

All calls require bearer authentication, an enabled provider mapping and the matching signed and local grant. The collection is `/api/v1/runtime/instances`. Every path is provider-scoped. [OpenAPI specification](runtime-v1.yaml)

| Method and path | Permission | Request and successful response |
| --- | --- | --- |
| POST collection | runtime:register | Strict application/json. HTTP 200 returns the private lease. |
| PUT collection/{id}/heartbeat | runtime:heartbeat | Empty body and Runtime-Lease header. Returns renewed lease. |
| GET collection/{id} | runtime:read | Returns provider, instance, verified snapshot, expiry and ACTIVE. |
| DELETE collection/{id} | runtime:deregister | Empty body and Runtime-Lease header. Returns instanceId and DEREGISTERED. Absence also succeeds. |

```json
{"instanceId":"replica-1","composition":"0000000000000000000000000000000000000000000000000000000000000000","asset":"urn:fixture:one:app1","offerings":["urn:fixture:one:offer1"],"bindings":[]}
```

Use the installed digest in place of the example value. Only the five listed fields are accepted. Both lists may be omitted. Leases include the accepted instance, provider, generation, snapshot, registered, heartbeat, expires, heartbeatSeconds and state. All timestamps come from the server. Monotonic elapsed time controls expiration. An identical active replay recovers its random UUID generation without renewal. Conflicting pins return 409. Replace by deregistering the current generation or waiting for expiration, then registering again. Old PUT and DELETE requests cannot affect the replacement. Shared provider credentials permit replicas to replay identical registration and recover the same generation. Stronger workload identity would require separate credentials.

Invalid authentication returns 401, authorization denial 403. Foreign reads and renewals use the same 404 as absent instances. Expiration before cleanup returns 409. After cleanup the record is absent. Stale generations return 409. Invalid metadata returns 400 or 413. Ineligible revisions return 422 and composition mismatches return 409. Capacity exhaustion returns 507. Operational events use the security audit sink. Creation, replay, deregistration, expiry, stale generation and capacity event samples are bounded by event type. Successful heartbeats omit per-resource and transport success logging.

## Provider lifecycle

A withdrawn or historical-only revision yields `UNPUBLISHED_REVISION` once it is absent from active membership. Operators with registry jurisdiction can inspect its historical withdrawal separately. An active but incorrectly paired binding yields `UNSUPPORTED_BINDING`. Replacing a recorded expired generation produces a replacement audit sample. Fresh creation after cleanup starts a new audit lifecycle. Samples exclude generation secrets.

Configure an SLF4J provider and retention policy for the existing security audit logger in deployed listeners. The default assembly delegates audit delivery to that logger. In-process integrations can supply the existing ResourceServer audit sink. Lifecycle sampling limits each event type to one delivery per second across the process. Aggregate cleanup samples can cover multiple providers.

Observe PUBLISHED through the existing governance workflow when a new description is required. For pre-published resources, start directly with runtime registration. No inbox slot is needed. Retain the lease in memory and invoke manual heartbeats. Each call uses the existing token provider, TLS checks and bounded operation deadline. An ambiguous initial registration can be retried explicitly with identical pins. Under prolonged failures allow the lease to lapse. Authorization denial or ineligibility requires administrative or semantic resolution. After expiration or restart reacquire a lease through explicit registration. No automatic scheduler, recovery loop or semantic resubmission runs. On graceful shutdown call deregister before closing the client. A failed shutdown exchange leaves the lease subject to expiry.

The approved address, protocol operations, authentication requirements and capability definitions remain in their exact published technical bindings. Instance identity carries no routing address. The runtime payload has no endpoint override or provider-selected network destination. No code probes published addresses.

## Domain scenarios

Native replicas can announce an asset alone or select governed offerings. Banking replicas pin a published offering and REST, MCP or A2A binding. Insurance replicas select from policy, coverage, claim and undertaking descriptions. Manufacturing replicas retain the observation and temporal semantics of their revisions. Combined installations use separate provider mappings and assignments with the same listener and store. [Executable provider](../tests/packaging/RuntimeCheck.java)
