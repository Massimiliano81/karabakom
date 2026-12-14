# Registration deployment and recovery

## Local administrator bootstrap (R1.1.C implementation)

For a new headless installation, configure `karabakom.setup: {version: 1}` and:

```yaml
  administration:
    version: 1
    bootstrap: true
    verifier-file: admin-verifier.json
    # web-origin: https://admin.example.org
```

Run `Setup plan --config-dir DIR`, `Setup apply --config-dir DIR`, then
`Setup initialize-admin --config-dir DIR` on an unused installation. Start the
normal server launcher with `DIR PORT https`. Bootstrap binds only protected
`/api/v1/admin/` routes on the existing TLS REST listener. It does not open a
semantic store, registration, discovery, governance or MCP route. A configured
external security policy or existing persistence state excludes bootstrap. The
accepted setup lock pins the administration state.

Setup writes a protected `initial-admin-secret.txt` delivery artifact and a
salted PBKDF2-HMAC-SHA256 verifier. Retrieve the secret once with `Setup
take-admin-secret --config-dir DIR` in a private terminal; this prints the
secret and deletes the delivery file. Do not record the output or commit either
file. Protect and back up YAML, lock and verifier together. A restore missing
its verifier fails closed. Protect the installation directory and ancestors.

`POST /api/v1/admin/login` accepts bounded JSON `{"secret":"..."}` over HTTPS;
`POST /api/v1/admin/rotate` accepts `{"currentSecret":"..."}`. The legacy
`text/plain` secret body remains accepted on both routes. JSON accepts an
optional UTF-8 content type parameter and rejects extra members. The session
table stores only keyed HMAC digests of issued bearer values.
Desktop callers without `Origin` receive a one-hour-maximum opaque session for
subsequent `Authorization: Bearer` use. Web callers require exact configured
`web-origin` and receive a Secure, HttpOnly, SameSite=Strict cookie and an
`X-CSRF-Token` response header. Web writes require the matching token and
Origin. Sessions expire after 15 minutes idle and are lost at restart. Ten
login attempts per minute and 64 active sessions are the process-local limits.
Protected routes are `GET status`, `POST logout`, `POST invalidate` and `POST
rotate` under `/api/v1/admin/`. Rotation requires the old secret, clears
sessions and creates a new one-time delivery artifact. Administrative audit
codes omit credentials and session values. No semantic authority is conferred.

For explicit offline recovery, stop the server, verify installation ownership,
run `Setup recover-admin --config-dir DIR`, retrieve the new secret once, then
restart. A running server detecting a replaced verifier clears its sessions and
requires restart. For invalid YAML, restore a protected valid YAML with its
matching lock and verifier offline, validate, then restart. No startup path
resets credentials or falls back to bootstrap. To leave bootstrap, configure
the external issuer and public JWKS, set `administration.bootstrap: false`,
validate with Setup, apply the accepted lock and restart. The local administrator
does not depend on Studio assets or issuer availability. Public Web and desktop
client identifiers can be configured under `security.authentication` as
`web-public-client-id` and `desktop-public-client-id`, with login
`required-scopes` and optional `provider-display-name`. They do not activate a
Flutter Login screen. There is no graphical editor or dynamic reload.

## Proposed optional Studio deployment

The [R1.1.B assessment](analysis/r1-1-b-authentication-assessment.md) proposes REST-only HTTPS/JSON Studio connectivity: same-origin Flutter Web assets at `/studio/` on the existing JDK REST listener, `/api/v1/` for APIs, and the existing separate Jetty listener for MCP. This serving path and the proposed `karabakom.studio.enabled: false` installation setting are **not implemented**. They require maintainer approval and qualification. Headless backend operation and backend-only artifacts must remain possible without Flutter or web resources. A future enabled instance should fail startup clearly if required assets are unavailable; disabled instances should register no Studio static route. Desktop Studio must connect to authorized REST APIs when Studio Web is disabled. Future Raft roles and membership must be independent of Studio enablement; no clustering behavior is implemented or implied here.

R1.1.C implements the independent Local Administrator and restricted bootstrap described above. Headless operators continue to configure the external issuer, audience, public JWKS and grants directly in YAML and activate them by controlled restart. An unconfigured security policy enables no semantic services. Keycloak remains an optional compatibility candidate. IdP administration through Studio, interactive OIDC access and dynamic configuration reload are not implemented.

External Java providers use a pinned installation composition, their own credential source and an HTTPS trust store. Keep durable prepared envelopes with each provider application so ambiguous intake can be retried after restart. [Provider SDK deployment settings](provider-sdk.md)

## Direct HTTPS

Use a dedicated Temurin 27 process and the registration runtime classpath. Include the ontology distribution JARs selected by the installation lock. Issue a certificate for the DNS name or IP used by clients. Supply its full chain and exactly one private key in a PKCS12 keystore. Protect the keystore and its UTF-8 password file with service-account-only permissions. Provision trust anchors to clients independently. The server verifies that the leaf is within its validity interval and has a DNS or IP subject alternative name. The client verifies the chain and hostname. Certificate and policy rotation require a process restart.

```powershell
$env:KARABAKOM_TLS_KEYSTORE = 'C:\karabakom\tls\registration.p12'
$env:KARABAKOM_TLS_PASSWORD_FILE = 'C:\karabakom\tls\keystore-password'
$env:KARABAKOM_TLS_BIND = '127.0.0.1'
java -Xmx3g -XX:+ExitOnOutOfMemoryError -cp $env:KARABAKOM_CLASSPATH org.karabakom.registration.RegistrationHttp C:\karabakom\installation 8443 https
```

With a certificate for localhost and the issuing CA in the client trust store, the following request uses loopback TLS. Provision the short-lived token privately and disable command tracing. Supply the intended interface address for a network deployment and restrict that port to authorized networks. The process opens one listener. Plaintext HTTP modes bind to 127.0.0.1 regardless of the TLS bind variable.

```powershell
$headers = @{ Authorization = "Bearer $env:KARABAKOM_TOKEN" }
# Install the issuing CA in the client trust store before this request.
Invoke-RestMethod https://localhost:8443/api/v1/registration-context -Headers $headers
```

TLS 1.2 and 1.3 are enabled. Forwarded headers have no effect on security decisions. The JWT verifier retains the configured issuer, audience, local public JWKS and local grants. A stolen bearer can be replayed until expiry. Direct TLS needs no upstream proxy. The optional trusted-loopback-proxy mode requires a separate deployment assessment including the backend host isolation, certificate policy and network ACLs.

## Workload and storage controls

The JVM limits each HTTP request to 12,288 header bytes, 32 headers and 131,072 body bytes. The JWT verifier accepts at most 8,192 token characters. The listener limits connections to 32. Eight workers share a bounded queue and two permits cover all intake body reads, parsing, validation and durable writes. The process admits up to 120 requests per minute across callers before authentication. Admission allows the assertions and governance graph names, 512 quads, 8,192 characters per line, 2,048 characters per literal and 16 semantic reference subjects. Aggregate SHACL data and shape defaults are 200,000 and 10,000 triples. The server validates synchronously. A socket deadline can close the connection while work is still running. Permits remain held until the handler actually exits.

Set `karabakom.registration.max-pending` from 1 to 1,000,000 (default 10,000). A full inbox returns HTTP 507 for a new key. An authorized matching retry can still read its receipt. TDB2 counts older receipts on the first new write, then commits the receipt and count atomically. Capacity covers all providers sharing the installation. There is no public receipt deletion or eviction. The cap counts all retained receipts, including terminal workflows. Subsequent registry events consume additional disk space. Indexes, journals, snapshots, backups and filesystem allocation need a separate disk budget.

Place configuration, keys and data under separate ACLs. Put the database on a local volume with a hard quota and free-space alerts. Reserve space for transaction journals and recovery, and alert before quota exhaustion. Monitor disk usage, remaining inbox capacity, latency, HTTP 429/507/503 rates, heap, process RSS, CPU and restarts. Configure an SLF4J audit sink with bounded rotation and restricted access. Keep Authorization headers and payloads out of traces.

For a Linux service manager, these example settings cap process memory and CPU and bound restart frequency. Size heap and headroom using the target composition. Use equivalent OS job limits on Windows. The reference regression runs exercise the Java limits. Operators must verify their own cgroup or job limits, disk quotas, supervision and firewall.

```ini
[Unit]
StartLimitIntervalSec=300
StartLimitBurst=3

[Service]
MemoryMax=5G
CPUQuota=200%
TasksMax=128
Restart=on-failure
RestartSec=10
NoNewPrivileges=true
```

At an ingress gateway apply connection, body, header and read deadlines before forwarding and constrain unauthenticated traffic and per-source rates. Shared rate limiting permits one caller to consume the budget. The in-process validation deadlines are cooperative. For a stalled JVM, stop ingress, allow the writer to finish or abort, recover exclusively and check durable receipts before retrying. Load-test and rehearse restart under the operator's own limits before production approval.

## Store upgrade and recovery

Schedule downtime for a clean shutdown, cold backup, export, reload, verification and cutover. Stop all writers. Copy the full store directory, configuration, lock, selected artifact set and old runtime to protected backup storage. Retain the untouched backup. Work from a second cold copy. Allow space for both stores, the archive and TDB2 temporary files. Protect archives like the database because they contain original pending descriptions and authenticated submitter metadata.

Run the included trusted administrator tool with the old persistence runtime to export and verify the whole dataset. Run the new runtime to restore into an **absent** directory and verify it again. The source launcher is included in the repository. The archive path must also be new at export. Preserve its SHA-256 separately. The tool takes the format-1 ownership lock and a standard TDB2 transaction.

```powershell
$tool = 'tools/storage/org/karabakom/tools/StoreTransfer.java'
$digest = java -cp $env:OLD_PERSISTENCE_CLASSPATH $tool export C:\backup\working-copy\db C:\transfer\store.nq
if ($LASTEXITCODE -ne 0) { throw 'Export failed' }
java -cp $env:OLD_PERSISTENCE_CLASSPATH $tool verify C:\backup\working-copy\db C:\transfer\store.nq $digest
if ($LASTEXITCODE -ne 0) { throw 'Source comparison failed' }
java -cp $env:NEW_PERSISTENCE_CLASSPATH $tool restore C:\new-installation\db C:\transfer\store.nq $digest
if ($LASTEXITCODE -ne 0) { throw 'Restore failed' }
java -cp $env:NEW_PERSISTENCE_CLASSPATH $tool verify C:\new-installation\db C:\transfer\store.nq $digest
if ($LASTEXITCODE -ne 0) { throw 'Destination comparison failed' }
```

The archive includes snapshot and inbox metadata, registry plans, approvals, security denials, withdrawal events and publication outcomes, the idempotency index, original payload bytes encoded by the inbox, and all immutable enterprise graphs. Verification checks archive integrity and whole-dataset RDF isomorphism, including blank nodes shared across graphs. Verification requires sufficient memory for the trusted archive. Keep the same lock, ontology bytes, configuration, assignments and key policies. Open the restored copy with the new application and check the recorded store, head, parent chain, graph membership, pinned revisions and pending receipt identities before changing the service path. Exercise a controlled retry and write on a disposable rehearsal copy first. Failed destinations remain isolated for investigation.

Apache recommends reloading TDB2 data across the Jena 6 transition, particularly for decimal handling. Direct reads on synthetic copies do not qualify arbitrary existing stores for an in-place binary upgrade. Roll back by stopping the new owner and restoring the complete cold backup with the previous binaries. New writes after cutover require reconciliation before rollback. Binary downgrade and crash/power-loss recovery across versions have no qualification here. [Jena release notes](https://github.com/apache/jena/blob/jena-6.3.0/CHANGES.txt)

Before enabling new semantic qualification on an upgraded installation, configure the internal application assessor with exact READ and VALIDATE jurisdiction and the separately authorized reviewer and publisher. Do not copy those grants into an older policy automatically. An exact authorized replay can recover its retained receipt under the older policy; current qualification and publication remain subject to the live grants and a new assessment. Rehearse this on a cold copy and preserve the original installation unchanged.

### Reproducing the synthetic upgrade rehearsal

Use separate disposable reactors for the accepted old sources and the upgraded sources. Build each offline after populating its Maven cache. In the old scratch reactor use the current packaging verifier's `--retain-stores` option to keep the five freshly created, cleanly closed installations in a new directory. That option copies each installation after its persistence and registration checks and before the separate registry rehearsal. From the upgraded checkout run the two phases with their respective reactor roots.

```powershell
# In the disposable old reactor, using the verifier with --retain-stores support
python tests/packaging/verify.py --retain-stores C:\rehearsal\originals
# In the upgraded reactor, with JAVA_HOME set to Temurin 27
python tests/packaging/verify-upgrade.py export C:\rehearsal\old-reactor C:\rehearsal\originals C:\rehearsal\archives
python tests/packaging/verify-upgrade.py qualify (Get-Location).Path C:\rehearsal\originals C:\rehearsal\archives
```

The qualifier derives the external JARs from the verified reactor and includes only the ontology JARs in each installation lock. Direct-open diagnostics and logical reloads each operate on disposable data. The runner compares graphs and history, authenticates idempotent retries, checks a rolled-back intake, and verifies new writes and receipt isolation across process restarts. The manual production transfer uses the separately protected archive digest and its approved runtime classpaths.

The [governed registry](semantic-registry.md) describes the HTTPS management launcher, operator grants, durable decisions and snapshot publication on this installation.

## Runtime Registry

Start `org.karabakom.runtime.RuntimeHttp` with the installation directory, port and literal `https` to attach runtime routes to the direct TLS listener. The process owns the database directory and the in-memory leases. [Runtime configuration and API](runtime-registry.md)

## Semantic Discovery

The optional discovery launcher attaches published capability and contract search, runtime and governance routes to the same TLS listener and persistence owner. Search has a separate concurrency and minute budget. [Discovery configuration](semantic-discovery.md)
