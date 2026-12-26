# Isolated Keycloak 26.4.7 token profile demonstration

`realm.json` is an importable demonstration realm. It contains no users, passwords,
client secrets, signing keys or tokens. Import it only into an isolated Keycloak
26.4.7 instance. Keycloak generates the confidential client secret and signing
key. Provision demonstration users and retrieve the secret through protected
local administration; do not copy them into this repository.

The realm has dedicated confidential provider and consumer machine clients and
separate public Web and desktop clients. Machine clients permit Client
Credentials only. Public
clients permit Authorization Code with required S256 PKCE, with password and
implicit grants disabled. The Web redirects use exact HTTPS localhost URIs
on ports 8397 and 8443; the desktop redirect uses an exact HTTP loopback URI on port
8398. Replace the Web redirect with an exact HTTPS Studio origin for
deployment. No client enables token exchange. The public
clients do not have service accounts. Refresh tokens are disabled for the public
clients so their fixed signed `gty=authorization_code` claim cannot be carried
onto an access token obtained through a refresh-token grant.

Each client enables Keycloak's `access.token.header.type.rfc9068` setting. Stock
protocol mappers provide the REST audience, signed grant classification and
OAuth client ID. The machine client also maps its service-account subject to its
dedicated client ID to satisfy Karabakom's MCP machine-subject rule. The default
`roles` scope is omitted to prevent Keycloak's `account` audience from entering
the token. Client-specific API scopes are included in the signed `scope` string;
Karabakom still requires an intersecting local jurisdiction grant.
The public clients use Keycloak's standard `oidc-sub-mapper` to put the actual
authenticated user subject in the access token. A fresh realm import without
that mapper produced a signed human token with no `sub`, which the Karabakom
verifier correctly rejected. No subject is hardcoded for humans.

The HTTPS rehearsal uses `start-dev` only on an isolated local test host with
a temporary certificate. Deployments need HTTPS with validated TLS, an exact issuer
URI, public JWKS provisioned to Karabakom's local verification-key file, and
registered production redirects. The realm file alone does not establish a
working production identity provider or authorize any user.

Keycloak's public `/certs` JWKS contains an RSA-OAEP encryption key and RSA
signing-key certificate metadata (`x5c`, `x5t`, `x5t#S256`). Karabakom's current
local JWKS reader accepts only RS256 signing keys and the public fields `n`,
`e`, `kid`, `kty`, `alg`, `use` and optional `key_ops`. An operator must provision
a local, public-only projection of the signing key with those fields. Preserve
overlapping signing keys during rotation. The raw Keycloak JWKS is not accepted
by the current reader; this demonstration does not enable remote key retrieval.
Download `/realms/karabakom-demo/protocol/openid-connect/certs` through a
TLS-verified connection, then run `project-jwks.ps1 -InputPath <download> -OutputPath <public-keys.json>`
to make the public-only local file. Verify the
issuer, file ownership and signing-key rotation before activating it.

## Studio login theme

The [karabakom login theme](themes/karabakom/login/theme.properties) inherits
the built-in Keycloak 26.4.7 login templates. Keycloak still renders and
submits the form, including challenges, validation, password visibility
and recovery when configured. The panel uses a static SVG derived from the
Studio graph and a byte-identical copy of the Studio K. No scripts,
third-party fonts or public asset hosts are added. Local Administrator
sign-in stays in Studio.

The root demo Compose profile and this directory's HTTPS launcher mount
`themes/karabakom` read-only under `/opt/keycloak/themes/karabakom`.
A fresh demo realm selects the theme and offers English and Italian.
For a separate deployment, install the same directory on each Keycloak
node before selecting the theme. Keep theme files writable only by trusted
deployment administrators.

For an existing demo follow the [deployment instructions](../../docs/platform-deployment.md#keycloak-login-theme).
To roll back, first select the previous login theme and save, then remove
the mount if needed. No user or client reimport is necessary.

### Check the rendered login

1. Start a private browser session and select SSO in Studio Web. Repeat
   from Studio Desktop with no existing browser session.
2. On the expected Keycloak origin check the K, split panel, language
   selector and password visibility button. Try Italian and English.
   At 390 px check the compact header, tab order and scrolling.
3. In a disposable realm check an invalid login, a valid sign-in and the
   return to Studio. Check additional challenges where configured.
   Confirm that the master realm and local administrator path are unchanged.
4. The isolated proof below checks the theme stylesheet reference on both
   demo authorization pages before continuing the existing protocol tests.

## Reproduce the isolated HTTPS protocol proof

Run `start-https.ps1` in PowerShell with Docker and OpenSSL available. The script
creates a one-day localhost certificate, a temporary confidential-client
administration credential and a disposable Keycloak 26.4.7 container listening
only on `127.0.0.1:8443`. It prints the public certificate path, not credentials.
Wait for the realm discovery endpoint to return HTTP 200 through a TLS-verified
client using that certificate. Then run:

```powershell
./tests/keycloak/prove-https.ps1 -Certificate '<printed cert.pem path>' -JdkHome '<JDK 27 home>'
```

The proof uses separate cookie jars for Web and desktop Authorization Code +
S256 PKCE. `curl --cacert` validates HTTPS; the script never forwards cookies by
hand or embeds a client secret in a public flow. It creates a disposable human
with an ephemeral password, fetches the generated confidential secret within
the isolated container, projects a public local JWKS, and runs
`KeycloakCompatibilityTest` against the real tokens. All bearer values and
temporary files are removed from the proof process at exit. Stop and remove the
disposable container with `docker stop karabakom-r11d-https` and
`docker rm karabakom-r11d-https`, then remove its printed temporary TLS
directory after checking the path. Keeping the stopped container until removal
allows inspection of startup/import errors.

On 2026-12-14 the real provider machine, consumer machine, Web and desktop tokens all passed Karabakom's
unchanged production verifier and their distinct local grants. Headers had
`typ=at+jwt` and `alg=RS256`; the signed tokens carried expected issuer,
audience, `gty`, client, subject, scopes and a 300-second lifetime. The Web and
desktop tokens had the same real user subject under distinct public client IDs.
The Keycloak ID token was rejected as an API token. The production verifier
also rejected modified signatures, incorrect issuer and audience, and expiry.
Existing synthetic verifier tests cover absent mandatory claims and scopes;
they do not stand in for the real positive token proof.

The live HTTPS run rejected public Client Credentials (401), public and machine
password grants (400), public refresh (400), machine Authorization Code (400),
unregistered Web redirect (400), and public and machine token exchange using a
valid human access token (400, standard token exchange disabled). The public
response contained no refresh token. The exact HTTPS Web and HTTP desktop
loopback redirects exchanged codes successfully. A second run used a trusted
certificate and an isolated Brave private window as the external system browser.
Both exact callbacks received browser-issued codes; immediate S256 exchanges
returned HTTP 200 without public-client secrets, and both access tokens passed
`KeycloakCompatibilityTest` with fresh machine tokens and the local public JWKS.
This qualifies the browser and loopback protocol on Windows, not Flutter Login,
native launcher integration, other platforms or production deployment.

## Browser and desktop loopback rehearsal

Use the fresh certificate printed by `start-https.ps1`. Before temporary trust,
compare its SHA-256 and SHA-1 fingerprints using OpenSSL and Windows, inspect
`-dates`, `-subject`, `-ext subjectAltName`, `-checkhost localhost`, and confirm
that the Current User Root store has no existing copy of that exact thumbprint.
The certificate must identify localhost, contain `DNS:localhost`, be currently
valid for about one day, and contain only a public key. Import only with
`certutil -user -addstore Root <cert.pem>` and approve the Windows dialog only
after matching its thumbprint and validity. Do not use the Local Machine store,
ignore a browser warning, disable TLS verification or change other trust entries.

Generate independent cryptographic state and S256 verifier/challenge pairs for
the Web and desktop clients. Start `browser-callback.py` with the printed
certificate and key and both expected state values:

```powershell
python -B ./tests/keycloak/browser-callback.py --cert $cert --key $key --web-state $webState --desktop-state $desktopState
```

The helper binds only `127.0.0.1`, requires the exact Host and state on each
callback, and never logs authorization codes. Open a private window in the
installed system browser and navigate to Keycloak's authorization endpoint
with `response_type=code`, `scope=openid`, `code_challenge_method=S256`, the
matching challenge and state, and the exact client/redirect pair:

| Client | Redirect URI |
| --- | --- |
| `karabakom-studio-web` | `https://localhost:8397/studio/auth.html` |
| `karabakom-studio-desktop` | `http://127.0.0.1:8398/callback` |

Authenticate as a disposable demonstration human. The browser must load the
HTTPS login and Web callback without certificate warnings; the desktop callback
must arrive at the loopback listener. Retrieve each code promptly from
`/result?state=<matching state>` on its respective local listener and exchange
it at Keycloak's HTTPS token endpoint using `grant_type=authorization_code`,
the same client ID, exact redirect and original `code_verifier`. Use verified
TLS (`curl --cacert <cert.pem>` is sufficient). Avoid printing or persisting
tokens.
Feed both access tokens, the Web ID token, fresh machine tokens, the user's
actual Keycloak subject, issuer and a public-only JWKS projection to
`KeycloakCompatibilityTest` using the `R11D_*` environment variables shown
in `prove-https.ps1`. The test exercises Karabakom's production verifier and
local authorization with positive and negative cases.

Immediately after qualification, including on failure, remove only the exact
test certificate with `certutil -user -delstore Root <verified SHA-1 thumbprint>`.
Confirm the Windows removal dialog identifies that certificate, then query
Current User Root read-only and require zero matches for that thumbprint.
Close the private browser window, stop the callback and Keycloak processes,
and remove ephemeral tokens, certificates and private keys where local policy
permits. Record any path whose cleanup is blocked; do not bypass the policy.
The observed 2026-12-14 certificate had SHA-256
`27A901B0F55D38D0BA9D2069B2283DDDD76268F11F75ADE451D9601CB86E7774`
and SHA-1 `D6BCF95E6E7C7259EB16F7DAB6279132C0A8EC5A`; these values are
evidence for that run only and must not be reused as expectations for a new
generated certificate.

## Existing Studio realms

For DEMO.6, the sample realm assigns two default OpenID Connect client scopes
to `karabakom-studio-web` and `karabakom-studio-desktop` only. To update an
existing installation, keep the current realm and users.

1. Create or reuse `concepts:read` and `statistics:read` with **Include in token scope** enabled.
2. Assign both as default client scopes to the Studio clients in use. Leave realm defaults and machine clients unchanged.
3. Deploy matching Server and Studio builds. Sign out and sign in again.
4. Check the [role matrix](../../docs/provider-security.md#studio-read-permissions)
   against `effectivePermissions` returned by `GET /api/v1/auth/session`.
   Confirm that a Consumer alone cannot open Statistics and that an Auditor
   can read both pages without Registry or Administration.
