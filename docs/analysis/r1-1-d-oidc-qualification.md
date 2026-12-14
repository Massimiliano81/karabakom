# R1.1.D — external OIDC and individual authorization qualification

Status: **PASS for R1.1.D backend foundation and browser protocol qualification**.
Baseline: accepted R1.1.C at `5cbdf9775f824fab8dc583d450c40513fd96d0f3`.
Checkout: R1.1.D working tree, 2026-12-14. Maintainer acceptance and release
qualification remain separate. Packaged deployment and Linux filesystem
permissions are outstanding release requirements.

## Implemented boundary

The authoritative installation YAML now accepts one external issuer and REST
audience, a local public JWKS filename, separate optional Web and desktop
public client IDs, required human access-token scopes and an optional display
name. It retains controlled restart activation and headless manual editing.
Human operator, consumer and mapping reviewer grants are keyed by exact signed
subject under the configured issuer. Live authorization intersects those grants
with the verified public client, all configured required scopes, operation
scope, resource or revision jurisdiction and existing governance checks.
Machine grants remain keyed by OAuth client. Public clients cannot overlap
machine grants, and an interactive principal never receives a provider grant.

Retained authority and mapping decisions recheck current individual grants,
jurisdiction, ownership and actor independence. Distinct subjects on one public
client may act independently when separately authorized; one subject on two
public clients remains the same actor. The initial addition or change of
public client IDs changes the registry policy fingerprint so older client-based
decisions require requalification. Subsequent individual grant changes are
enforced by eligibility rechecks; they do not alter machine-only fingerprint
facts. No general user database or second authorization engine was added.

Relevant security audit events now include verified issuer, subject, client,
operation, outcome code and supplied correlation. Audit payloads omit tokens
and credential bodies. Local Administrator login and rotation accept strict
JSON while retaining the existing text/plain contract. In-memory sessions
store keyed HMAC digests, with process-local key destruction on close.
The legacy mapping-review lookup API has no correlation argument, so its read
audit may carry a null correlation. HTTP review issue, inspect and publication
paths pass their existing request correlation.

## Supported demonstration token profile

Only the pinned Keycloak 26.4.7 configuration in `tests/keycloak/realm.json` is
qualified here. Karabakom's unchanged verifier requires RS256, header fields
`alg`, `kid`, `typ=at+jwt`, a locally provisioned public RSA signing key,
configured exact issuer, REST audience, signed `iat`, `exp`, `client_id`, `sub`
and `gty`, and lifetime at most 900 seconds. Missing `scope` is treated as an
empty scope set and cannot authorize an operation. The demonstration signs
`scope` and uses
300 seconds. Human tokens require `gty=authorization_code`, distinct `sub` and
`client_id`, matching `azp`, a configured public client and all configured
required scopes. Machine tokens use `gty=client_credentials`; the dedicated
demonstration machine uses `sub=client_id`. This qualification does not imply
compatibility with arbitrary OIDC issuers.

The realm uses stock protocol mappers for REST audience, grant classification,
subject and client identity. Public clients permit Authorization Code with S256
PKCE and no client secret or refresh token. The two confidential machine clients
permit Client Credentials with distinct provider and consumer scopes. Password, implicit, device, CIBA and exchange
paths are disabled or rejected. The Web demo redirect is exact HTTPS localhost;
the desktop redirect is exact HTTP loopback. Production redirects require
separate registered origins and browser trust.

## Key provisioning

Keycloak's raw JWKS includes an encryption key and certificate metadata that
the existing strict local reader intentionally rejects. `project-jwks.ps1`
selects only RSA RS256 signing keys, validates identifiers, public parameters,
key operations and size, rejects private signing material, and atomically
replaces the local public-only JWKS. It retains multiple signing keys for a
rotation overlap. Deployment must retrieve source JWKS through verified TLS,
protect the file and restart after provisioning. No automatic remote key trust,
Keycloak extension or production verifier change was introduced.

## Evidence and impact classification

| Prior evidence | Classification | Treatment |
| --- | --- | --- |
| R1.1.C Local Administrator qualified backend at baseline | AFFECTED | Targeted admin JSON/session tests and server tests rerun; external issuer independence remains architectural. |
| Existing machine verifier, provider registration and registry publication | AFFECTED | Security and Registry suites rerun; real Client Credentials token exercised. |
| Human shared-client grants, retained authority and mapping review | PREVIOUSLY UNQUALIFIED | New focused tests for two subjects, distinct resources/revisions, self-conflict and historical recheck. |
| Keycloak real `at+jwt` header, mappers, PKCE and JWKS | PREVIOUSLY UNQUALIFIED | Fresh HTTPS realm import and production verifier test. |
| Unchanged ontology and unrelated semantic matching | UNAFFECTED | Reuse accepted AR.8/R1.1.C evidence within its original checkout and configuration scope. |
| Packaged deployment and Linux filesystem permissions | PREVIOUSLY UNQUALIFIED | Retained as release requirements; not asserted PASS here. |
| Browser trust and system-browser PKCE protocol | PREVIOUSLY UNQUALIFIED | Fresh private Brave Web HTTPS and desktop HTTP loopback flows completed with verified TLS and token exchange. Native Flutter launcher integration belongs to a later increment. |

Fresh local results: `mvn -o -B -pl libraries/karabakom-server -am test`
completed BUILD SUCCESS, including `ResourceServerTest` 36/36,
`RegistryTest` 21/21, `RegistrationTest` 10/10 and
`AdministrativeHttpTest` 3/3. The optional real-token test is skipped by the
ordinary reactor without ephemeral token inputs. A separate fresh run of
`prove-https.ps1` completed `KeycloakCompatibilityTest` 1/1 against real
Keycloak-issued provider machine, consumer machine, Web and desktop tokens.
The real-token test rejects ID tokens, modified signatures,
wrong issuer, wrong audience and expiry. It also checks local absent-grant and
missing signed operation scope after loading the authoritative YAML. Existing
synthetic verifier tests reject missing claims and classification errors.

The HTTPS harness uses TLS verification (`curl --cacert`) and separate cookie
jars for Web and desktop PKCE. It rejects public Client Credentials, public and
machine password grants, public refresh, machine interactive authorization,
unregistered Web redirects and valid-subject token exchange for both public
and machine clients. A successful discovery request alone is not used as token
proof. A second fresh browser rehearsal used an isolated Brave private window
as the external system browser. The Web public client signed in on trusted
`https://localhost:8443`, returned to its exact
`https://localhost:8397/callback`, and exchanged an S256-bound code without a
client secret. The desktop public client used the same external browser and
returned to the exact `http://127.0.0.1:8398/callback` loopback listener. Its
S256-bound code also exchanged without a client secret. Both access tokens,
the Web ID token, two fresh machine tokens and a TLS-verified public JWKS
projection passed `KeycloakCompatibilityTest` 1/1 against the unchanged
production verifier and local authorization paths. An initial delayed code
exchange returned HTTP 400; fresh browser codes exchanged with HTTP 200.
The system-browser and callback protocol is qualified; invoking the browser
from a native Flutter application remains a later integration test. An
attempted shell launch of Brave with a separate profile was rejected by the
environment's automatic command review; the already available system Brave
private window supplied the browser rehearsal. No TLS bypass or certificate
warning exception was used.

Before temporary trust, the test certificate was checked against OpenSSL and
Windows for SHA-256 fingerprint
`27A901B0F55D38D0BA9D2069B2283DDDD76268F11F75ADE451D9601CB86E7774`,
`CN=localhost`, `DNS:localhost` SAN, RSA 3072 public key, and validity from
2026-12-14 13:37:07 UTC to 2026-12-15 13:37:07 UTC. The matching SHA-1
thumbprint `D6BCF95E6E7C7259EB16F7DAB6279132C0A8EC5A` was imported only
into Windows Current User Root after confirming the trust dialog. On completion,
the exact thumbprint was removed with `certutil -user -delstore Root` and the
matching removal dialog; a subsequent read-only Current User Root query returned
zero exact matches. The isolated Keycloak container was stopped and removed.
Programmatic store removal stalled on the Windows confirmation dialog, so the
disposable helper was removed and the documented procedure requires explicit
confirmation and a zero-count check. The environment's automatic command review
rejected deletion of temporary token files and certificate directories;
their exact remaining paths are listed under limitations below.

The fresh imported client representations showed `standardFlowEnabled=true`
only on the two public clients; `serviceAccountsEnabled=true` only on the two
confidential clients; direct and implicit grants false everywhere; device and
CIBA client attributes false everywhere; S256 and refresh disabled on both
public clients; and RFC 9068 header setting true everywhere. A separate
TLS-verified `/certs` projection retained only `alg,e,kid,kty,n,use`, and a
negative projections rejected an injected private `d` member and an explicitly
empty `key_ops` array. The Python, PowerShell and JSON demonstration artifacts
passed parser checks. After the final Java source correction, the targeted
security, admin and Registry run passed
36/36, 3/3 and 21/21 respectively; the focused security rerun also passed.

## Independent review and disposition

The preliminary independent review found no remaining demonstrated privilege
escalation after correction of grant overlap, scope enforcement, retained actor
rechecks, audit fields, atomic JWKS output, admin JSON handling and valid-token
exchange negatives. The final review found that a temporary trust helper could
block on a Windows removal confirmation, so it was removed. It also found that
an explicitly empty `key_ops` array could be silently dropped by the JWKS
projector; projection now rejects it, with a negative check. After examining
the complete source, configuration, documentation and demonstration changes,
the real-token test report and the browser/TLS evidence, the final independent
critical review found no remaining demonstrated in-scope security or
correctness defect and judged R1.1.D ready for commit and push. It retained
the null-correlation legacy lookup limitation and the blocked local cleanup
paths as explicit residuals.

Dependencies: no production dependency additions. The demonstration uses the
optional external Keycloak container, OpenSSL and curl; Karabakom remains
operable without Keycloak for local administration and headless setup.

Technical disposition: **PASS — R1.1.D qualified within the stated backend and
Windows browser-protocol scope**, including the final critical review.
This is not a packaged deployment or Linux permissions release qualification.

## Remaining limitations and cleanup

No Flutter Login screen, native desktop launcher integration, Studio Web asset
serving, graphical identity administration, detailed application role catalog,
group mapping or distributed session infrastructure was implemented. The
browser rehearsal used Windows Brave; other desktop and mobile platforms were
not available in this environment. Keycloak 26.4.7 with the documented token
profile is qualified; arbitrary OIDC providers are not.

Automatic command review rejected deletion of these ephemeral local files;
they were not committed. The `.xml` files contain plaintext expired token
responses and should be removed under the local security policy. The TLS
directories contain one-day demonstration private keys and public certificates:

```text
C:\Users\fazzini\AppData\Local\Temp\karabakom-browser-web-2_EDuT7IXT11O5QArYz__A.xml
C:\Users\fazzini\AppData\Local\Temp\karabakom-browser-desktop-av4fJ07a1mkbHSCl-bXlpA.xml
C:\Users\fazzini\AppData\Local\Temp\karabakom-browser-done-0fdcb4e4
C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls
C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls-03593a74afab41c3b89ba2660f756a7f
C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls-0cdb24377c1e417387b289402248de20
C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls-ed1525eb5e7c4575a6a45f216dba3b2e
C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls-f0d2b95a8ab84924abf12e47af5112c5
C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls-4d2ccabba3ef49abb7fa8b4d2a1f0b8f
```
