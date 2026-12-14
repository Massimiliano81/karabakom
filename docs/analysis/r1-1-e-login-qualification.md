# R1.1.E Login implementation qualification

## Container foundation follow-up at `172f6b5e92d9f61613495071957faeef196cc5f0`

The maintainer authorized a reusable Compose foundation and completion of the live Login checks. This follow-up adds the root Compose services, optional Keycloak 26.4.7 profile, Java 27 runtime image, a Maven/Flutter payload build script and initial operating instructions. It is an early R2 implementation. R1.1.E remains under qualification; maintainer visual acceptance is pending.

| Check | State | Observation |
| --- | --- | --- |
| Docker Compose default and demo syntax | PASS | `docker compose config --quiet` and `docker compose --profile demo config --quiet` succeeded with placeholder installation and TLS paths. This validates interpolation and model syntax, not startup. |
| Backend-only reactor package and image | PASS | Full reactor `-DskipTests package` and Docker build succeeded with Temurin 27.0.1.1+4 JRE. Image ID `sha256:c0eea3f812c2cd42b9b58cd4970febc399e05d4a496f48a0239b393c3863c8d1`, 375,139,820 bytes. Maven tests were skipped for this packaging run. |
| Studio-enabled image assembly | PASS | The same script with `-WithStudio` completed Flutter Web release compilation at `/studio/` with local Web resources. The image contained `index.html` and `flutter_bootstrap.js`; ID `sha256:dfd229995b4db023b1e3c6360c9c7e05083e51a58ab3708106d5b632bbbdbb8f`, 432,198,998 bytes. Browser rendering and static HTTPS serving remain separate checks. |
| Packaged setup classpath | PASS | `Setup list` ran inside the container and enumerated the available ontology distributions. The first attempt failed because historical 0.2 edition JARs duplicated current classpath resources; the build excludes these historical editions and the rerun exited 0. This proves classpath discovery, not installation or persistence. |
| Targeted security and Server regression | PASS | Fresh Java 27 `mvn -o -B -q -pl libraries/karabakom-server -am '-Dtest=AdministrativeHttpTest,RegistrationTest,ResourceServerTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` exited 0 after the image build. No production Java source changed. |
| Disposable bootstrap and HTTPS static serving | PASS | A Windows bind-mount attempt was rejected by the existing Local Administrator permission check (`Installation directory is writable by other users`). A disposable Linux named volume with UID 10001 ownership and mode 0700 then passed `Setup plan`, `apply` and `initialize-admin`. The Compose container started, and `curl --cacert` verified HTTPS with HTTP 200 on `/studio/` and `/api/v1/auth/configuration`. This does not qualify browser rendering or normal semantic readiness. |
| Local Administrator login | FAIL | One-time retrieval succeeded but the first command selected an empty trailing output line and submitted it, receiving HTTP 401. Automatic command review rejected the subsequent secret-file login probe. The temporary secret file was removed and offline `recover-admin` generated a new protected delivery artifact. No successful live login is claimed. |
| Complete installation and lifecycle | NOT_RUN | Restricted bootstrap and TLS static serving passed separately above. Normal OIDC operation, restart/recreation persistence, TDB2 records and process-local session invalidation were not exercised. |
| Flutter Web, Windows native SSO, screenshots and accessibility | NOT_RUN | No live Compose-backed application interaction was completed in this follow-up. Prior R1.1.E isolated evidence below retains its original scope. |
| Semantic artifacts and behavior | NOT_APPLICABLE | No ontology source, composition semantics, reasoning, matching or graph contract changed. Runtime payload selection alone was exercised by `Setup list`; installation composition remains unqualified. |
| Independent critical deployment review | NOT_RUN | No independent reviewer was available in this follow-up. Self-review identified and corrected the duplicate historical ontology JARs. |

The image is backend only; no Flutter or Maven runtime is present. The Keycloak profile still needs exact issuer routing, certificate trust, a protected demo identity, projected JWKS, and live application qualification. Current Compose has no qualified semantic readiness endpoint or persistent application file rotation. Do not mark this increment PASS or claim production distribution readiness from these results.

Status: **implementation under qualification; maintainer acceptance pending**.
Baseline: accepted R1.1.D `fd9b9f11a8523964cb7a4de8a2cdad3e36e9ccde`.
The maintainer replaced the unavailable graphical reference with the existing
light Material Design 3 foundation, standard Flutter components and Karabakom name.
No custom artwork or font is required.

## Boundary and impact

Studio now offers one ordinary external SSO action, a separate Local Administrator
secret form, direct bootstrap guidance when no issuer is active, one desktop HTTPS
server origin, memory-only credentials and a non-product sign-in qualification
surface. Web uses same-origin REST and optional `/studio/` resources on the JDK
HTTPS listener. MCP keeps its separate Jetty listener. No Identity Provider
administration or semantic screen was added.

New REST routes are `GET /api/v1/auth/configuration` (bootstrap flag and active
issuer, public client IDs and scopes only) and protected `GET /api/v1/auth/session`
(signed interactive identity with configured client, required scopes and a
nonempty active local human grant). The existing administrative handler gained
`GET /api/v1/admin/check`, which verifies a session without extending its idle
time. It retains the process-local cookie/CSRF or desktop bearer boundary.

Security and admission are **AFFECTED**; Flutter Web, desktop browser return,
static serving and callback handling are **PREVIOUSLY UNQUALIFIED**. Ontology,
OWL, SHACL, semantic matching, graph composition and persistence formats are
**UNAFFECTED**. The Level 3 milestone plan requires integrated Web and desktop
authentication, denial and headless checks; the checks below distinguish
completed evidence from remaining gaps. Semantic validation of this increment
is limited to the authorization boundary: targeted ResourceServer and server
tests exercise token and bootstrap denials without granting a semantic
principal to the Local Administrator. No ontology or semantic artifact check is
applicable because none changed.

## Evidence

| Check | State | Observation and limit |
| --- | --- | --- |
| Flutter localization, static analysis and widget regression | PASS | `flutter gen-l10n`, `flutter analyze --no-pub`, and unfiltered `flutter test --no-pub`: 12 passed. Covers SSO-only ordinary form, bootstrap form, HTTPS origin rejection, invalid admin secret, missing session rejection, stale poll and server-switch races, oversized response, stalled body timeout, and a mocked external-launcher loopback callback with bad path and Host rejection. The ordinary suite uses a temporary loopback port. After the maintainer authorized stopping the old callback helper, `flutter test --no-pub --dart-define=KARABAKOM_TEST_FIXED_CALLBACK=true test/auth_bridge_io_test.dart` passed on the exact production port 8398. |
| Responsive Material 3 render and keyboard focus | PASS | Flutter widget renderer with SDK Roboto and Material Icons: [SSO desktop](evidence/r1-1-e/login-sso-desktop.png), [Local Administrator desktop](evidence/r1-1-e/login-administrator-desktop.png), [narrow window](evidence/r1-1-e/login-administrator-narrow.png). The actual Windows release app shows the [server connection screen](evidence/r1-1-e/login-connection-windows.png); UI Automation exposed its labels, and Tab moved focus from the server input to Connect. Browser rendering and full accessibility traversal remain untested. |
| Web release compilation | PASS | `flutter build web --release --base-href /studio/ --no-web-resources-cdn --no-wasm-dry-run --no-pub`; CanvasKit is in the build output. This does not prove browser rendering or the live REST listener. |
| Server/admin/security targeted regression | PASS | Fresh `mvn -o -B -q -pl libraries/karabakom-server -am '-Dtest=AdministrativeHttpTest,RegistrationTest,ResourceServerTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` on Temurin 27 after the enabled-static test was added: AdministrativeHttpTest 5, RegistrationTest 10, ResourceServerTest 36; zero failures. Includes bootstrap no semantic routes, direct TLS, invalid admin secret, idle/absolute expiry, non-touching check, public bootstrap config and static path rejection. A first rerun accidentally used JDK 21 against class files compiled for JDK 27; it failed before tests ran and was superseded by this correct-runtime run. |
| Real Keycloak 26.4.7 token profile and S256 protocol | PASS | Fresh isolated HTTPS `start-https.ps1` plus `prove-https.ps1` with the exact `/studio/auth.html` Web redirect. `KeycloakCompatibilityTest` 1/1 against the production verifier; alternate public grants, token exchange and an unregistered redirect rejected. `curl --cacert` verified TLS. This is a protocol check; it did not drive the Flutter UI. |
| Optional static serving and headless REST | PASS | Fresh real HTTPS bootstrap child JVM served `/studio/` and callback assets when explicitly enabled and rejected encoded traversal while semantic routes stayed 404. Normal direct-TLS regression ran with Studio disabled. An installed package with assets was not exercised. |
| Live Flutter browser authentication and provider logout | NOT_RUN | No trusted live Studio HTTPS installation and browser interaction were completed. The static handler's live TLS bootstrap and Web compilation do not establish end-to-end Web OIDC operation. |
| Windows native Flutter build and server connection | PASS | After the maintainer enabled Developer Mode, `flutter build windows --release --no-pub` passed. The release executable launched, showed version 1.0.0 from package metadata, and exposed the server field and Connect action to UI Automation. A mocked launcher exercised the fixed-port loopback handler and rejected a bad path and Host; its success page used the localized ARB message. A real desktop SSO launch and callback remain NOT_RUN. |
| Linux and macOS native builds/callbacks | NOT_RUN | Those hosts are unavailable here. The macOS sandbox now declares network client and loopback server entitlements, pending a macOS build. |
| Packaged Studio Web and backend-only distribution | NOT_RUN | Live optional static serving and disabled normal headless operation passed; an installed package with enabled assets was not exercised. |
| Semantic artifacts and persistence format checks | NOT_APPLICABLE | No such artifact or format changed. Existing semantic authorization remains on the backend; Local Administrator receives no semantic grant. |

The independent critical reviewer identified and prompted corrections to the
Web redirect registration, local CanvasKit serving, REST verifier proof, admin
session response validation, non-touching invalidation check, a stale-poll race,
empty human grants, stale server-switch responses and an unbounded HTTP response
body. Final independent code review found no remaining demonstrated in-scope
source blocker after corrections for isolated loopback testing and callback
localization.
End-to-end Web OIDC and a real native browser callback remain unqualified.

Dependencies introduced: `http` for REST and OIDC exchange, `crypto` for S256,
`url_launcher` for the desktop system browser and provider logout,
`package_info_plus` for packaged version, `web` for transient Web callback
state, and explicit `intl` for generated localization. Their inspected local
license files permit BSD-style redistribution. No WebView, external font,
client secret, refresh-token storage or second administrator service was added.

## Remaining gates

Obtain live browser screenshots and complete keyboard/accessibility checks, a trusted
end-to-end Web Login with the optional `/studio/` listener, a native Windows
system-browser launch/callback, and Linux/macOS builds on
their hosts. Confirm provider logout behavior with Keycloak. Re-run checks
invalidated by any correction, then seek maintainer visual acceptance. Do not
start the application shell or another screen.

The isolated Keycloak container used for the protocol check was stopped and
removed. An automatic command review rejected deletion of its temporary TLS
certificate/key directory after its path was verified. The residual directory is
`C:\Users\fazzini\AppData\Local\Temp\karabakom-r11d-tls-23187fd176f14421ae60e9c6a08c344d`.
It is not part of the repository or deployment. The process occupying callback
ports 8397 and 8398 was stopped only after explicit maintainer authorization.
