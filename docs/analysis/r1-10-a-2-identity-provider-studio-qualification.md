# R1.10.A.2 Identity Provider Studio qualification

**Baseline:** `af12f204a0d9c2cc6058e03aaf974dd0dda23908`

**Disposition:** Flutter workspace implemented and targeted qualification completed. Maintainer visual and functional acceptance and R1.10.A.3 integrated acceptance remain open.

## Scope and implementation

The Local Administrator Application Shell now opens a responsive Identity Provider workspace. It reads the protected GET projection, shows runtime, persisted and pending state, edits the seven approved candidate fields, submits string-array scopes and empty strings for optional fields, tests through the existing endpoint, stages public-only JWKS during writable bootstrap, and sends the authoritative YAML revision with Save. Save stages pending configuration and does not change the running authentication policy. The screen blocks issuer and audience replacement on existing installations, does not alter the discovery allowlist or retrieve remote keys, and gives the offline operator activation sequence. Registry and other product screens remain outside this increment.

The existing authentication service supplies the Web secure-cookie/CSRF path and Desktop in-memory bearer path. The administrative client uses the existing bounded response and timeout handling. On a 503 from an Identity Provider operation it checks the administrative session before expiring it, because 503 also denotes a recoverable configuration I/O failure. Logout, expiry and server switching discard stale request results.

## Evidence

| Check | State | Evidence and scope |
| --- | --- | --- |
| Backend configuration, key, discovery and activation contracts | REUSED | [R1.10.A.1 qualification](r1-10-a-1-identity-provider-backend-qualification.md) at the unchanged accepted backend commit. No Java source or backend contract changed. |
| Flutter formatting and static analysis | PASS | `dart format --output=none --set-exit-if-changed lib test`; `flutter analyze`. |
| Flutter focused and regression tests | PASS | `flutter test` covers request serialization, authoritative load, pending state, key import, read-only and conflict behavior, recoverable failure, logout during request, shell authorization and navigation. |
| Web release build | PASS | `flutter build web --release --base-href /studio/ --no-web-resources-cdn`. |
| Windows release build | PASS | `flutter build windows --release`; executable under `frontend/build/windows/x64/runner/Release/`. |
| Studio-enabled image and existing installation | PASS | `infrastructure/docker/build.ps1 -WithStudio` with Java 27, then `docker compose up -d --no-deps --force-recreate karabakom`. The container was healthy, retained the same named installation and TLS volumes, and HTTPS `/studio/` returned 200 with host certificate verification. |
| Wide and narrow widget captures | PASS | [Wide](evidence/r1-10-a-2/identity-provider-wide.png) and [narrow](evidence/r1-10-a-2/identity-provider-narrow.png) screenshots from a credential-free mocked administrator state. |
| Independent critical review | PASS | Independent reviewer inspected the changed Flutter paths and identified stale asynchronous results, operation races, layout overflow, session 503 handling and state-label issues. Corrections were applied. A final narrow pass found no remaining material security or asynchronous state defect. |
| Live Identity Provider configuration, trusted issuer discovery, packaged offline activation and recovery | NOT_RUN | Reserved for R1.10.A.3; demonstration configuration was not changed. |
| Visual comparison with approved graphical reference | NOT_RUN | The approved reference was not available in the checkout or accessible task attachments. The clean wide and narrow captures show the requested shell, two-column arrangement, blue K and teal actions; maintainer visual acceptance remains open. |

The first image build used the shell's Java 21 default and failed because the reactor requires Java 27. Repeating the build with the installed Java 27 JDK passed. An earlier screenshot comparison failed after UI text changed; the goldens were regenerated and the final full Flutter suite passed on those images. The Web application is served at `https://localhost:8443/studio/`; the Windows release executable was built and launched for inspection.

## Limits

The revision supplied by GET protects the authoritative YAML revision. It does not independently protect an existing pending candidate from concurrent replacement using the same YAML revision. The screen makes no stronger concurrency claim. A discovery success verifies only metadata and TLS reported by the backend, not sign-in, PKCE or access-token compatibility. The local development certificate for `localhost` is valid until 15 December 2026 15:40:01 UTC; inspection after expiry requires certificate renewal through the approved operator procedure. Windows and Web builds do not qualify macOS or Linux. No dependency was introduced.
