# Registration deployment and recovery

## Optional AI Providers

Follow [installation, upgrade, key escrow and recovery](ai-custody.md)
before starting an AI-enabled Server. Keep core-only installations keyless
if desired. Configure [independent destination grants](ai-transport.md)
and use the [Local Administrator API](administrative-ai-providers-api.md).
Existing populated stores must skip StoreInitialization. Protect the external
checkpoint separately from installation backups and from key escrow.

### Upgrading an existing Studio demonstration

For D34.1.G Manufacturing only, the maintainer authorized a keyless
deployment with no provider configurations. Defer step 3 until the
[offline escrow procedure](ai-custody.md#manufacturing--deferred-first-enrollment-before-d341h)
can be completed. This exception does not enable credentials or relax
custody requirements.

1. Record the running image IDs, Compose project, overrides, mounts, TLS
   paths, port bindings and runtime network namespace. Retain the previous
   images. Keep the protected Compose inputs private.
2. Stop the renewable client, Studio Server and identity service gracefully.
   Verify all writers have stopped. Copy the installation, runtime data,
   identity data and both TLS volumes preserving permissions. Preserve the
   realm and deployment files. Compare each cold copy with its source.
   Restore into separate volumes and verify the installation and logical
   dataset with the previous and candidate libraries before enrollment.
3. For first enrollment, follow [custody preparation](ai-custody.md#preparation-and-upgrade)
   on the stopped, populated installation. Run the packaged Setup
   `prepare-ai` and then `AiCustody initialize` with verified escrow.
   Mount keys read-only and checkpoints writable for Server. Preserve all
   existing JVM options. Leave destination grants absent until approved.
4. Start the identity service and upgraded Studio. Recreate any client
   sharing the old Server network namespace with its existing image and
   data against the replacement Server. Verify TLS, issuer, sign-in,
   administrator access, denied SSO access, empty AI state, business
   records, approval queues, triage and lease renewal before admitting writes.
5. On failure fence the replacement and stop writers. For a pre-enrollment
   rollback restore the verified unenrolled set into fresh volumes with
   the previous images and saved deployment files. Keep failed enrollment
   material isolated for reconciliation. Repeat preservation checks.
   For an already enrolled snapshot follow
   [custody recovery](ai-custody.md#rotation-snapshots-and-failure).

## Single-node Compose foundation (R1.1.E / early R2)

The root `docker-compose.yml` runs one Java 27 Server with TDB2 and an optional Keycloak 26.4.7 `demo` profile. This is a deployment foundation under qualification, not an official production distribution. It has no mandatory database, proxy or frontend service. Its `KARABAKOM_IMAGE` reference may later name a published image. `infrastructure/docker/build.ps1` clean-packages the Maven reactor and copies the Server runtime dependencies and supported ontology distribution JARs into a Java 27 JRE image. Pass `-WithStudio` to build Flutter Web at `/studio/`; otherwise the image is backend only. Flutter is absent from the runtime image. The image starts the existing combined `McpApplication`; its MCP listener activates only when enabled in YAML. Normal startup never creates an absent TDB2 store.

### First local start

Use a local Docker engine with Compose v2 supporting `COMPOSE_DISABLE_ENV_FILE`, Python 3.10+ and a freshly [built image](#build-and-start-server-and-studio) with Studio. Reserve loopback ports 8443 and 8553. Use the same Docker context throughout.

Prepare a dedicated private folder `~/.karabakom/tls` outside the repository. Supply `server.p12` with one valid server key and a certificate whose DNS names include `localhost`, plus `password` containing the PKCS12 password in UTF-8. Use a certificate trusted by your browser. The folder is mounted read-only and must be readable by container user 10001. Keep the files private. If the host cannot preserve access restrictions, use the protected volume procedure below. The helper does not create certificates or change trust settings.

From the repository root, run these separately. On Windows use `py -3` in place of `python3`.

```sh
python3 infrastructure/docker/local.py init
python3 infrastructure/docker/local.py secret
```

1. The first command prepares an empty volume, validates the configuration and launches administration. Optional arguments include `--domain banking`, `--domain insurance` or `--domain manufacturing` (default `native`), `--tls /absolute/private/path`, `--image local-tag:version` and `--headless` for Server alone.
2. Run the second command in a private, unrecorded terminal once the container is running. Save the password in a password manager. It can be displayed only once. Do not pipe or redirect it.
3. Open [Studio](https://localhost:8443/studio/) and choose Local Administrator. For Server alone use the administrative API. During this step [readiness](#server-health) returns 503 and Docker may show **unhealthy**. Only administration is available. Discovery and AI are disabled.

Use `status`, `stop` or `start` instead of `init` for an existing container. The helper uses project `karabakom-local`, volume key `karabakom-installation`, local images and the repository Compose file. It ignores inherited Karabakom and Compose settings. No existing installation is reset. A failure after writing files can leave a partial installation. Preserve the volume and inspect it offline before recovery. Never remove the volume to clear a readiness error.

For manual Compose operations on this installation, use `docker compose -p karabakom-local -f docker-compose.yml` from the repository root in a clean environment with `COMPOSE_DISABLE_ENV_FILE=1`, `KARABAKOM_INSTALLATION_TYPE=volume`, `KARABAKOM_INSTALLATION_DIR=karabakom-installation`, `KARABAKOM_TLS_DIR` set to the original absolute directory and the same image and Studio settings as below. If initialization completed and only launch failed, correct the cause and use `up -d --no-deps --no-recreate --pull never karabakom`. To enable normal operation, stop the container and follow the external identity, grants and offline store steps below. Skip initial setup and administrator creation.

### Build and start Server and Studio

Set `JAVA_HOME` to a Java 27 JDK. Put Maven, Python 3.10+, Docker with Compose and, for Studio, Flutter 3.44.8 on `PATH`. Run one command from the repository root.

| Host | Server with Studio | Server only |
| --- | --- | --- |
| Linux or macOS | `sh infrastructure/docker/build.sh --with-studio` | `sh infrastructure/docker/build.sh` |
| Windows PowerShell | `./infrastructure/docker/build.ps1 -WithStudio` | `./infrastructure/docker/build.ps1` |

Both default to the local tag `karabakom:local`. Use a separate tag for each variant if keeping both. Pass the tag as the last argument to the shell build or use `-ImageTag` on Windows. Set `KARABAKOM_IMAGE` to the same tag for Compose. The shell script uses a temporary Docker context and calls Python as `python3`. PowerShell keeps its ignored `infrastructure/docker/payload/`. Both package license notices. Both builds skip Maven tests, so run qualification separately.

For an **already configured, stopped installation** with its protected directories and certificates prepared as described below, set the following in a POSIX shell. Use actual absolute paths. For a new installation, complete the offline setup below first.

```sh
export KARABAKOM_INSTALLATION_DIR=/srv/karabakom/installation
export KARABAKOM_TLS_DIR=/srv/karabakom/tls
export KARABAKOM_STUDIO_ASSETS=/opt/karabakom/studio
test -s "$KARABAKOM_INSTALLATION_DIR/karabakom.yaml" &&
  test -s "$KARABAKOM_TLS_DIR/server.p12" &&
  test -s "$KARABAKOM_TLS_DIR/password" &&
  docker compose config --quiet &&
  docker compose up -d --pull never karabakom
```

Open `https://localhost:8443/studio/` with a trusted certificate valid for localhost, or use the configured HTTPS host and port. The file checks cover presence only. Compose validates the service definition. Confirm login and Registry separately.

**Web activation.** Set `KARABAKOM_STUDIO_ASSETS=/opt/karabakom/studio` for the Studio-enabled image, or leave it unset for headless operation. Enabled Studio fails startup if assets are missing. Before D34.1.A the locally built backend-only image measured 375,162,214 bytes and the Studio-enabled image 432,217,802 bytes after the corrections; final release size remains unqualified.

Create an operator-owned installation directory and separate TLS directory. Set `KARABAKOM_INSTALLATION_DIR` and `KARABAKOM_TLS_DIR` to their absolute host paths before `docker compose` commands. The installation directory holds `karabakom.yaml`, composition lock, TDB2 data, administrative verifier and projected public JWKS; back up this entire boundary together while the server is stopped. The TLS directory holds `server.p12` and UTF-8 `password` with the server keystore password. Give container UID/GID 10001 read access to TLS material and read/write access to installation state. Windows host bind mounts can appear group/world writable to Linux and are rejected by Local Administrator setup. For an isolated Docker Desktop demonstration, set `KARABAKOM_INSTALLATION_TYPE=volume`, `KARABAKOM_INSTALLATION_DIR=karabakom-demo-installation`, `KARABAKOM_TLS_TYPE=volume` and `KARABAKOM_TLS_DIR=karabakom-demo-tls`. Give both named-volume roots UID/GID 10001 and mode 0700 with a one-shot operator container, then copy YAML and PKCS12 material into them and set file mode 0600. The Docker Desktop rehearsal found a Windows TLS bind mount appeared mode 0777 and did not retain it. Never use these disposable volumes for an enterprise installation. Keep private keys and password files out of source control and logs. REST binds inside the container on 8443; `KARABAKOM_REST_BIND` and `KARABAKOM_REST_PORT` control the host mapping. `KARABAKOM_MEMORY_LIMIT` and `KARABAKOM_CPU_LIMIT` limit the container. Configure the exact host name in the TLS certificate and client trust, and the Web origin and OIDC issuer in authoritative installation YAML.

On a new, empty installation, write the approved YAML composition and `administration.bootstrap: true` without a security policy. Execute the existing setup entry point in a one-shot container, for example `docker compose run --rm --no-deps --entrypoint java karabakom -cp '/opt/karabakom/lib/*' org.karabakom.setup.Setup plan --config-dir /var/lib/karabakom`; repeat with `apply` and `initialize-admin`. The last command does not print the secret. Retrieve it once in a private terminal with `take-admin-secret` in place of `plan`; do not redirect, record or share its output. `recover-admin` is an explicit offline operation only after stopping the server. Existing installations are never automatically initialized. Bootstrap serves restricted administrative routes only; it is not semantic readiness. To enter normal operation, configure the exact external issuer, audience, public client IDs, local human and machine grants, and a projected local public signing JWKS, set bootstrap false, validate/apply the updated configuration, then run `docker compose run --rm --no-deps --entrypoint sh karabakom -c 'umask 077; exec java -cp "/opt/karabakom/lib/*" org.karabakom.persistence.StoreInitialization /var/lib/karabakom'` once on a genuinely new installation. Repeating initialization refuses a nonempty store. Start the server after this offline step. The external provider must meet the supported [token profile](provider-security.md#token-profile-and-key-rotation); arbitrary OIDC compatibility is not claimed.

Run `docker compose up -d` for the configured enterprise installation and `docker compose down` to stop without deleting bind-mounted state. `docker compose restart karabakom` preserves that state but invalidates process-local administrative sessions. Rebuild and recreate only after a cold backup. A live filesystem copy of TDB2 is not a qualified backup. For a demo, set a disposable `DEMO_KEYCLOAK_ADMIN_PASSWORD` privately, prepare `DEMO_TLS_DIR` with `cert.pem` and `key.pem`, and set `DEMO_KEYCLOAK_DATA_DIR` to an isolated disposable directory before `docker compose --profile demo up -d`. The qualified realm is bind-mounted directly from `tests/keycloak/realm.json`. Keycloak's URL and exact issuer must be reachable consistently by Server, browser and Desktop; configure local name resolution and verified TLS before using OIDC. The demo profile alone does not provision users, trust or the local JWKS projection. Use `tests/keycloak/project-jwks.ps1` after TLS-verified retrieval. Never delete enterprise installation data as a demo reset.

The container drops Linux capabilities, runs as UID 10001, has a read-only root filesystem and bounded Docker `json-file` logs (five files of 10 MB per service). The startup script sets umask 077. The [application log](#application-logs) has its own volume and retention policy. Security audit events remain on stderr. Compose checks [Server readiness](#server-health). An external issuer outage does not imply TDB2 or Local Administrator failure. MCP has a separate loopback-published host port, 8553 by default, reserved even when disabled. To enable it, configure `mcp.enabled: true`, `mcp.bind: 0.0.0.0`, `mcp.port` equal to `KARABAKOM_MCP_CONTAINER_PORT`, and the exact externally reachable `mcp.resource-uri` in YAML; restrict the host binding appropriately. Studio Desktop uses the same REST HTTPS origin, independent of Web asset enablement. This foundation does not claim zero-downtime upgrades or physical-failure recovery.

### Server health

Rebuild the Server image before using the updated Compose health check. Both checks use the existing REST listener. Send an unauthenticated GET without query parameters. Responses are JSON with `Cache-Control: no-store`. No extra port or Studio page is needed.

| Request | Successful response | Meaning |
| --- | --- | --- |
| `GET /health/live` | HTTP 200 `{"status":"UP"}` | The listener can answer, including during initial administration. |
| `GET /health/ready` | HTTP 200 `{"status":"READY"}` | Normal startup completed and the registry head was readable within the probe deadline. |

Readiness returns HTTP 503 `{"status":"NOT_READY"}` during restricted bootstrap, when a registry read fails or exceeds 500 ms, and once shutdown begins if the listener can still answer. An unavailable listener may instead refuse the connection or time out. Results of the read are reused for one second. Shutdown overrides a cached success. A successful response does not test an external identity provider, run semantic discovery, contact a provider or prove that storage can be written. Use an authenticated functional check for those dependencies.

From a host that trusts the configured certificate, adjust the HTTPS origin to match its name and port.

```sh
curl --fail --show-error https://localhost:8443/health/live
curl --fail --show-error https://localhost:8443/health/ready
docker compose ps
```

Compose runs the Java readiness command over HTTPS on container loopback port 8443 every 30 seconds. It pins the listener certificate from the protected TLS mount, rejects redirects and uses no application credentials. Docker allows six seconds per check, three consecutive failures and a 30-second startup grace period. During bootstrap an unhealthy container is expected. Start it with `docker compose up -d` and complete administration without waiting for healthy status. Inspect `/api/v1/auth/configuration` for the public bootstrap flag. In normal mode check startup logs, TLS validity and registry access before routing traffic. Never reinitialize an existing store to clear a failing probe.

### Application logs

Rebuild the Server image before using the updated Compose file. Compose mounts the named volume `karabakom-logs` at `/var/log/karabakom` for UID 10001, separate from the registry and TLS material. No extra service is required. Read recent entries with `docker compose exec karabakom tail -n 50 /var/log/karabakom/application.log` using the default name. Restrict access to this volume and to Docker logs.

| Setting | Default | Effect |
| --- | --- | --- |
| `KARABAKOM_LOG_DIR` | `/var/log/karabakom` in Compose | Standalone Java writes application events only to stdout unless set. Use a private, absolute directory dedicated to one process. For a different container path, override both the mount and this variable. |
| `KARABAKOM_LOG_NAME` | `application` | File stem, up to 64 ASCII letters, digits, underscores or hyphens. No leading hyphen. |
| `KARABAKOM_LOG_LEVEL` | `INFO` | DEBUG, INFO, WARN or ERROR for application events only. |
| `KARABAKOM_LOG_SIZE_MB` | 10 | Roll the active file at the size threshold or on the first event of a new UTC day. |
| `KARABAKOM_LOG_DAYS` | 14 | Number of daily periods to retain. |
| `KARABAKOM_LOG_CAP_MB` | 200 | Combined compressed archive budget, at least the rollover size. |

Set overrides in the Compose environment and recreate the service after the usual backup. Numeric options are positive integers up to 99999. The container launcher checks values and file access before startup. For standalone launches validate the same settings before running Java. Leave the directory variable unset to disable files.

Logback compresses rolled files as `application.YYYY-MM-DD.index.log.gz`. Cleanup runs asynchronously at startup and rollover. Allow additional room for the active file, compression, rollover overshoot and Docker console logs. Configure a filesystem quota and alerts for a hard limit. Changing the directory or stem leaves earlier archives outside the new policy. Protect and retire them separately.

Application events are JSON lines with a millisecond timestamp, level, logger, event in `message` and optional fields in `kvpList`. Use the correlation UUID to match a REST response's `X-Request-Id`. Request bodies, query text and exception messages are excluded from these events. The console can also carry other diagnostics. Security decisions use the existing key=value format on stderr. Docker may collect both streams together. Protect that output separately and forward audit records according to site policy. Governance receipts remain authoritative. Do not enable development probes on a live installation.

### Keycloak login theme

For a fresh demo the root Compose profile mounts the
[Studio theme](../tests/keycloak/themes/karabakom/login/theme.properties)
and the imported `karabakom-demo` realm selects it automatically.

For a **persisted** demo, use the same project, TLS, data and environment
settings as in the Windows instructions below. Run
`docker compose --profile demo up -d --no-deps keycloak` to apply the
new theme mount. A restart alone cannot add a mount. Keep existing volumes.
In the Keycloak admin console select **karabakom-demo → Realm settings →
Themes → Login theme → karabakom** and save. Under **Localization** enable
English and Italian if needed. Leave the master realm untouched. Test SSO
in a private window. See the [verification and rollback steps](../tests/keycloak/README.md#studio-login-theme).

### Disposable Windows demonstration at this checkout

The current ignored `.local-demo/` material and Docker volumes `karabakom_karabakom-demo-installation`, `karabakom_karabakom-demo-tls`, `karabakom_karabakom-demo-keycloak-tls` and `karabakom_karabakom-demo-keycloak-data` belong only to the R1.1.E rehearsal. The Server URL is `https://localhost:8443`, Studio Web is `https://localhost:8443/studio/`, and Keycloak is `https://192.168.1.33:9443`. The latter address is specific to this Windows host and its current network; if it changes, issue a new SAN-correct certificate and update the exact Keycloak hostname and YAML issuer together. The Keycloak profile uses a disposable administrator password in its container environment, visible to Docker administrators; do not use a production credential. The installed public Web redirect is exactly `https://localhost:8443/studio/auth.html`; Desktop uses `http://127.0.0.1:8398/callback` only for the OAuth return.

From the repository root in PowerShell, set the current demonstration values before every Compose command:

```powershell
$env:KARABAKOM_INSTALLATION_TYPE = 'volume'
$env:KARABAKOM_INSTALLATION_DIR = 'karabakom-demo-installation'
$env:KARABAKOM_TLS_TYPE = 'volume'
$env:KARABAKOM_TLS_DIR = 'karabakom-demo-tls'
$env:KARABAKOM_STUDIO_ASSETS = '/opt/karabakom/studio'
$env:DEMO_TLS_TYPE = 'volume'
$env:DEMO_TLS_DIR = 'karabakom-demo-keycloak-tls'
$env:DEMO_KEYCLOAK_DATA_TYPE = 'volume'
$env:DEMO_KEYCLOAK_DATA_DIR = 'karabakom-demo-keycloak-data'
$env:DEMO_KEYCLOAK_BIND = '192.168.1.33'
$env:DEMO_KEYCLOAK_HOSTNAME = '192.168.1.33'
$protected = Get-Content .local-demo/keycloak-admin-password.dpapi -Raw | ConvertTo-SecureString
$env:DEMO_KEYCLOAK_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $protected).Password
docker compose --profile demo up -d
Remove-Item Env:DEMO_KEYCLOAK_ADMIN_PASSWORD
```

Use `docker compose restart karabakom` to restart without changing persistent state, or `docker compose --profile demo down` to stop without removing either named volume or the Keycloak data directory. Rerun the complete startup block, including temporary password provisioning, to recreate stopped services. The Windows executable is `frontend/build/windows/x64/runner/Release/karabakom_studio.exe`; launch it with `Start-Process -FilePath (Resolve-Path frontend/build/windows/x64/runner/Release/karabakom_studio.exe).Path` and connect it to `https://localhost:8443`. Web and Desktop use the same Server installation and distinct exact public client redirects. Headless mode is selected with an empty `KARABAKOM_STUDIO_ASSETS` followed by controlled recreation; Desktop still points at the same HTTPS REST URL.

In a private terminal, retrieve the Local Administrator secret exactly once with the `Setup take-admin-secret` one-shot command shown above in place of `plan`. A blocked or lost delivery requires stopping the Server, running `Setup recover-admin`, then taking its new one-time secret and restarting. The disposable `demo-human` password is held in `.local-demo/demo-human-password.dpapi` for this Windows user; to display it only in a private terminal, run `$protected = Get-Content .local-demo/demo-human-password.dpapi -Raw | ConvertTo-SecureString; [System.Net.NetworkCredential]::new('', $protected).Password`. Do not capture that output in logs or reports. The Keycloak administrator password is similarly protected in `.local-demo/keycloak-admin-password.dpapi` and is for demonstration administration only. None of these files belongs in the image or repository history.

The R1.10.B.3 demonstration uses a protected local development CA with exact-name, 30-day server leaves. The CA certificate SHA-256 is `06FBD8409D5BD4FB80CC023F11AC2C27ED3CBB54033002D18375E0DA9E4FEEA3` (expires 13 February 2027 15:45 UTC). The localhost leaf SHA-256 is `ADC18C21F6FA3766271565157ED260E17B2A9257C10BA56A3F93211EFD783A58`; the Keycloak IP leaf is `23A6BE61625FBCAEC9347685B82BB8D4E67F15614D24ADD0B5F4650DF19AE5A1` (both expire 14 January 2027 15:45 UTC). The maintainer authorized importing this verified CA into Windows **Current User** Root and the demonstration Java trust store. The protected CA key and leaves are under ignored `.local-demo/r1-10-b-3/`; never commit or distribute them. Before the live restart, all four demonstration volumes were backed up cold under that directory. Verify SAN, validity, chain and fingerprint before renewing or trusting a different certificate. Never use the Local Machine store or bypass a browser warning.

The earlier self-signed localhost certificate SHA-256 `418B4C05C563DA5B306F7A2D7B28290CE3C1809916575B08CD104AF93D1DD1C1` expired 15 December 2026 15:40 UTC; the earlier Keycloak IP certificate SHA-256 `C456EBBD6FA4E70594BD75BC90620D12F41FE1236A602C3FADFB8F348E7960DC` expired later that day. Their exact obsolete Current User Root entries are `54461A12006A896244D001B01CC3C916023C1D52` (`CN=localhost`) and `8A10F709E9A571A567F1B40C56E52DCD8D8B7EE3` (`CN=192.168.1.33`). If noninteractive removal is blocked, open `certmgr.msc`, select **Trusted Root Certification Authorities → Certificates**, verify each thumbprint in its Details tab and delete only these two entries. Keep the replacement development CA `0D6D6A766D12A8CF9328728F40190AAB4E8D291D` while the demonstration is running. It can be removed after the demonstration ends. The equivalent PowerShell cleanup is:

```powershell
Remove-Item -LiteralPath 'Cert:\CurrentUser\Root\54461A12006A896244D001B01CC3C916023C1D52'
Remove-Item -LiteralPath 'Cert:\CurrentUser\Root\8A10F709E9A571A567F1B40C56E52DCD8D8B7EE3'
Get-ChildItem Cert:\CurrentUser\Root | Where-Object Thumbprint -in @('54461A12006A896244D001B01CC3C916023C1D52', '8A10F709E9A571A567F1B40C56E52DCD8D8B7EE3')
```

The final command must produce no entries. Temporary certificate and key files under `.local-demo/tls`, `.local-demo/keycloak-tls` and `.local-demo/keycloak-ip-tls` remain until the local environment is retired.

For a deliberate demonstration reset, first stop the profile and identify the four exact named volumes and ignored `.local-demo/` directory. Ordinary stop, restart, image rebuild and upgrade must never remove them. Never use a broad `docker volume prune` or apply this reset to an enterprise installation. Cold backup of the installation and Keycloak data volumes must precede any destructive rehearsal; a live TDB2 filesystem copy is not a qualified backup. After confirming that these targets belong only to the disposable R1.1.E environment, use this explicit operator-intent gate:

```powershell
docker compose --profile demo down
$demo = (Resolve-Path .local-demo).Path
$expected = Join-Path (Get-Location).Path '.local-demo'
if ($demo -ne $expected) { throw 'Unexpected demonstration directory' }
if ((Read-Host 'Type RESET-R11E-DEMO to delete the four named volumes and .local-demo') -ne 'RESET-R11E-DEMO') { throw 'Reset cancelled' }
docker volume rm karabakom_karabakom-demo-installation karabakom_karabakom-demo-tls karabakom_karabakom-demo-keycloak-tls karabakom_karabakom-demo-keycloak-data
Remove-Item -LiteralPath $demo -Recurse -Force
```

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

## Optional Studio deployment

The R1.1.B assessment establishes REST-only HTTPS/JSON Studio connectivity: same-origin Flutter Web assets at `/studio/` on the existing JDK REST listener, `/api/v1/` for APIs, and the existing separate Jetty listener for MCP. R1.1.E implements optional static serving through `KARABAKOM_STUDIO_ASSETS`; there is no `karabakom.studio.enabled` YAML setting. When the environment variable is unset or blank, no Studio static route is registered and backend-only artifacts need no Flutter. An enabled instance fails startup if required assets are unavailable. Desktop Studio can connect when Studio Web is disabled. Future Raft roles and membership remain independent of Studio enablement; no clustering behavior is implemented or implied here.

R1.1.C implements the independent Local Administrator and restricted bootstrap described above. Headless operators continue to configure the external issuer, audience, public JWKS and grants directly in YAML and activate them by controlled restart. An unconfigured security policy enables no semantic services. Keycloak remains optional. R1.1.E implements interactive OIDC Login; IdP administration through Studio and dynamic configuration reload are not implemented.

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

## Cold backup and isolated restore

This preview covers one local Linux Docker engine, the R2.4 volume in **normal operation** with relative storage directory `db`, AI disabled and the same software version throughout. Finish initial password delivery first. Use a rebuilt local image containing ColdCopy. Reserve exclusive maintenance access. Stop all writers and scheduled restarts. A lock check alone cannot prove clean shutdown. For a damaged installation preserve the original disk and use a known good backup.

1. Prepare an empty private folder on separate protected storage. For example, on a Linux host with direct UID mapping, use `sudo install -d -m 700 -o 10001 -g 10001 /mnt/vault/kb-001` **only for a new path** under a trusted mounted parent. Ensure Docker can access it as container UID 10001. Allow for the full logical file sizes as sparse database files can expand. Use dedicated trees without links, submounts or concurrent changes.
2. Run the following from the repository root. Check for clean shutdown in the server logs before copying.

```sh
python3 infrastructure/docker/local.py stop
python3 infrastructure/docker/recovery.py backup /mnt/vault/kb-001
```

3. Save the printed SHA-256 digest in a separate trusted record with the date, exact image identity, version and installation name. Without a verified digest, treat the output as incomplete. Protect the whole copy as confidential, including verifier files, policy, evidence and user data. The helper does not encrypt the copy. Back up the runtime, external TLS files, external identity settings, keys and audit records separately. Preserve applicable notices and licenses. Use the [separate custody procedure](ai-custody.md) for AI installations.
4. To resume after a routine backup use `python3 infrastructure/docker/local.py start`. For recovery, keep the original fenced and stopped. Retrieve the digest from the independent record, set `DIGEST` to that value and choose a new volume name.

```sh
python3 infrastructure/docker/recovery.py restore /mnt/vault/kb-001 "$DIGEST" karabakom-recovered-001
```

The helper mounts the source read-only. It checks the digest before restoring, verifies the copied files and configuration, and leaves the recovered volume offline. It never switches the live service. On failure, isolate any partial output and retry with a fresh destination. Never run store initialization or password setup against restored state. A digest detects changes against a trusted record. It cannot certify the health or freshness of the original database.

Before cutover, use a separate isolated environment with the exact saved runtime, original protected TLS and matching identity configuration. Mount the recovered volume at `/var/lib/karabakom` in place of the installation volume. Reconcile later revocations, credential changes and grants with authoritative records before allowing access. Verify [readiness](#server-health), identities, decisions, receipts and authorized discovery with test providers. Keep external traffic blocked until approval. If any check fails, stop the recovery instance and preserve evidence. Resume the original only if verified safe. For a version change follow the upgrade procedure below.

For a direct offline Linux installation, use the same Java 27 runtime and classpath as Server. Both directories must already exist, be private (0700), disjoint and accessible to the operator. Supply a new empty destination for each command.

```sh
java -cp 'lib/*' org.karabakom.setup.ColdCopy backup /srv/installation /mnt/vault/kb-001
java -cp 'lib/*' org.karabakom.setup.ColdCopy restore /mnt/vault/kb-001 /srv/recovered "$DIGEST"
```

### Respond to a storage incident

1. Block traffic and pause automated restarts. Record the time, readiness result, volume status and request correlation IDs. Keep credentials and request bodies out of the incident log.
2. Stop the writer gracefully if possible. Preserve the affected volume and logs. Do not remove locks, edit database files or run a second writer. For suspected media failure use separate healthy storage.
3. Identify the last verified cold backup and its independently saved digest. Restore into an empty location as described above. If the digest fails, quarantine the copy and locate an earlier verified backup.
4. Compare the restored state with the records at backup time. Reconcile all later changes, including revocations and decisions. A successful response after backup can survive a process restart and still be absent from a restore.
5. For an interrupted submission check its receipt first. If a retry is authorized, reuse the original key, provider, composition and exact input. Stop on conflicts or uncertain approval history. Verify visibility as both permitted and restricted callers before reopening traffic.

The [disposable rehearsal](analysis/r2-operational-recovery.md) covers a process crash and a full filesystem. Qualification on failed physical media remains open.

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

## Identity Provider administration backend (R1.10.A.1)

The Local Administrator can inspect, test, stage and activate the seven approved OIDC fields. The running server retains its startup authentication policy. The authenticated HTTPS JSON routes under `/api/v1/admin/identity-provider` are:

| Method and path | Request | Result |
| --- | --- | --- |
| `GET /api/v1/admin/identity-provider` | none | `revision`, `runtime`, `persisted`, optional `pending`, `bootstrap`, `readOnly`, `conflict`, `pendingActivation`, `cleanupRequired`, `status` |
| `POST /api/v1/admin/identity-provider/test` | `{"candidate":{...}}` | Individual `configuration`, `verificationKeys`, `discovery`, `tokenProfile`, `clientRegistration` checks and a disposition; no write |
| `POST /api/v1/admin/identity-provider/save` | `{"revision":"<GET revision>","candidate":{...}}` | Updated status with a protected pending YAML candidate; no runtime change |
| `POST /api/v1/admin/identity-provider/keys` | `{"revision":"<GET revision>","publicJwks":"<public-only JWKS JSON>"}` | Validated staged public key IDs for writable bootstrap only |

The candidate object has exactly `providerName`, `issuer`, `audience`, `webClient`, `desktopClient`, `requiredScopes` (string array) and `jwksFile`. Provider name and either public client are optional under the existing parser. The API never returns grants, the administrator verifier, full YAML or key parameters. Web uses its existing secure cookie, exact Origin and CSRF token; Desktop uses its existing in-memory administrator bearer session. Ordinary OIDC and machine tokens cannot use these routes.

The installation owner must list discovery destinations manually in `administration.oidc-test-hosts`, for example `['identity.example.org', 'idp.internal.example:9443']`. A host without a port authorizes only HTTPS 443. Editing a candidate never expands the list. The probe connects to one DNS answer, verifies TLS for the original host, blocks loopback and link-local addresses, follows no redirects and caps time, headers, body and JSON depth. An allowlisted private enterprise address is supported. A successful discovery test establishes TLS, exact issuer and required authorization/token endpoint metadata only. It does not establish client registration, PKCE, issued token profile or actual token acceptance. The trusted local JWKS is never filled from discovery.

Save writes `karabakom.pending.yaml` in the protected installation directory with a SHA-256 binding to the authoritative `karabakom.yaml`. It edits only the authentication mapping and bootstrap flag, preserves unrelated YAML text, and rejects stale revisions, existing issuer or audience replacement, and read-only YAML. A key import is staged as `karabakom.pending-jwks.json`; the active key file is unchanged while the server runs. Imported material must pass the production public RSA RS256 key reader. For an existing installation, use the established controlled manual key rotation procedure.

The GET revision is opaque and includes the current pending configuration and staged key bytes. Save and bootstrap key import require that revision. Refresh after either operation; a stale request returns 409. A second key import cannot replace already staged keys. The offline activation command claims the administrative runtime lock before reading or moving pending keys and retains it through YAML and Setup lock publication.

For a private HTTPS issuer using a local development certificate, place only the verified issuer certificate in a protected PKCS12 trust store mounted read-only into the Java container. Set `javax.net.ssl.trustStore` and `javax.net.ssl.trustStorePassword` explicitly for that container, with the trust store readable only by its service account. This changes neither discovery's exact host allowlist nor TLS hostname and issuer checks. Review the certificate SAN, validity and fingerprint before adding it. The R1.10.A.3 demonstration uses a disposable, ignored Compose override and a mode-0600 trust store in the existing TLS volume; it does not change enterprise defaults. For repeatable development after the current one-day certificates expire, propose a dedicated local development CA kept in protected operator storage, a 30-day server and Keycloak leaf with exact DNS/IP SANs, and certificate-specific trust in the Windows Current User store and Java trust store. Issue a new leaf when the address changes. Importing any replacement trust anchor requires explicit maintainer authorization.

To activate, stop the Server, back up the entire installation, and run the offline Java entry point `org.karabakom.registration.IdentityProviderActivation DIR` with the Server runtime classpath. For the Compose installation, use `docker compose run --rm --no-deps --entrypoint java karabakom -cp '/opt/karabakom/lib/*' org.karabakom.registration.IdentityProviderActivation /var/lib/karabakom --mcp`. The packaged MCP profile requires enabled runtime and discovery services and a configured TDB2 directory. Studio lists missing settings during bootstrap. The `--mcp` check runs against the staged YAML before moving any staged keys. The command without the flag retains the profile-independent activation behavior. If prerequisites are missing, keep the server stopped, back up the candidate, reconcile installation YAML using the setup procedure, and stage a new candidate against the updated revision. An existing stale candidate must be resolved before restaging. The check does not create, open or verify a database. Activation validates the local keys, checks the pending YAML base revision, atomically replaces authoritative YAML and applies the Setup composition lock. A failed apply restores the previous YAML; if restoration itself fails, a protected previous YAML copy is retained and the command reports its path. No server restart is performed by the command. On a new installation, run the existing explicit `StoreInitialization` command after activation and before normal Server startup. Do not initialize a store during restricted bootstrap. Start the normal Server only after successful activation and, when needed, StoreInitialization. If the pending file could not be removed after successful activation, GET reports `cleanupRequired: true`; stop the server and remove only the stale pending file after verifying its body equals active YAML. The administrative credential verifier remains unchanged. Headless operators may still edit authoritative YAML and run Setup plan/apply manually with the server stopped.

## Offline licenses and redistribution

Karabakom software, Native and original mapping contributions use the
[Apache License 2.0](../LICENSE). The [notice guide](../THIRD-PARTY-NOTICES)
identifies separately licensed vocabularies and software. Preserve each
original JAR with its notices. The current build stages all 15 normal ontology JARs for both image
variants, including sectors absent from the composition lock. Selecting the
Native profile alone still includes the other modules in the image. Read
the [distribution guide](../licenses/DISTRIBUTION.md) and [open restrictions](analysis/r2-security-licenses.md)
before redistribution.

After Maven packaging, run `python tests/packaging/licenses.py --write notices`
from the repository root with a new output directory. Keep that directory
beside the JARs in the offline kit. Use `--studio` with a completed Web build
and retain its assets/NOTICES. The check uses local inputs and Python's
standard library. The curated assessment CSV and pinned licenses/runtime.json must
be present in the build checkout. Recheck any changed digest against the
publisher and review terms before updating the inventory or notice hashes.

Docker staging runs this automatically. Use `-ImageTag` for isolated builds.
Read `/opt/karabakom/notices/` locally or use `docker cp` from a stopped
container. Keep the JRE legal tree and Alpine materials with the image.
To verify a copy of the complete application directory against the same
build, run `python tests/packaging/licenses.py --payload PATH`, adding
`--studio` for Web. The generated semantic.json identifies physical entries
and runtime.json identifies third-party Java dependencies. Its noticeFiles
paths resolve from the notices directory. Preserve the entire directory,
including shared license texts. The BIAN checksum list applies to the
external/bian files inside its ontology JAR. A passing byte check alone
does not authorize redistribution. Standalone project
JARs contain META-INF/LICENSE, NOTICE, THIRD-PARTY-NOTICES and shared texts.
Keep external/ files in their original ontology JARs.

For permitted extracts, accompany copies with the offline notices, relevant
upstream files, original source, edition, digest, preserved attribution and
dated change record. Include the BIAN admission and graph provenance when
applicable. Do not distribute unidentified exports, detached qualification
evidence or reconstructed indexes pending rights review. A customer must
establish and document rights for its supplied ontologies, transformations,
visibility, backups and exports. Customer supply grants no vendor rights to
redistribute them.

### Prepare the source companion

Use Python 3.11+ from the repository root. Start with the same revision
and staged application directory used for the notice check. Keep the
download cache private and outside the Docker build context. It includes
upstream material beyond the approved distribution. Choose a new output
directory whose parent already exists.

```sh
python3 tests/packaging/licenses.py --payload "$PAYLOAD"
python3 tests/packaging/sources.py --cache "$CACHE" --fetch --stage "$OUTPUT"
python3 tests/packaging/sources.py --verify "$OUTPUT"
```

Set PAYLOAD, CACHE and OUTPUT to distinct absolute paths first. For a Web
build add --studio to the first command. Only --fetch uses the network.
It requires curl, follows HTTPS redirects and checks each digest before
acceptance. Remove --fetch for an already populated cache. Use a fresh cache
if a digest changes and investigate the difference before changing a pin.

Verify the evidence separately on the same payload. This step downloads the
BIAN upstream archive for comparison only. Never copy it to the output.

```sh
python3 tests/packaging/sources.py --cache "$CACHE" --fetch --evidence "$PAYLOAD"
```

Keep the verified OUTPUT beside the matching notices, image and source
revision for review. The Docker build does not publish this directory.
Compare the source-lock.json in OUTPUT with notices/licenses/source-lock.json.
The [review record](analysis/r2-distribution-sources.md) lists the checks
still required before redistribution, including the actual image, architecture
and access to matching source materials. Keep all 15 ontology modules together.
