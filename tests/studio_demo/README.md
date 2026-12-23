# Studio Manufacturing demo

Use Python 3.10+, Docker Desktop and a trusted localhost certificate. Run from the checkout root.
The existing karabakom-ar1010 container and its installation volume are required for live commands.

- ./demo.ps1 status checks identity and state.
- ./demo.ps1 start and ./demo.ps1 stop control only this container.
- ./demo.ps1 verify checks Web and public auth configuration over HTTPS. Test login separately.
- After stop, ./demo.ps1 snapshot copies installation state including sensitive material to a new local Docker volume. Protect it like the original. Keycloak and TLS remain separate.
- ./demo.ps1 restore --snapshot NAME verifies a fresh clone. Never replaces or switches the active volume. Keep the original until the restored instance is separately qualified.
- ./demo.ps1 rehearse needs Maven and Temurin 27. It runs the 100-offering revision, independent publication and automatic policy tests separately from a temporary four-origin industrial fixture. No live writes. Run in a disposable checkout as Maven updates target directories.

Live population still requires provider identities, source assignments, catalog grants and independent user permissions. Do not mount synthetic signing keys into the SSO installation. The existing 8443 Registry was empty on 2026-12-23. Do not count rehearsal as authenticated qualification.

## Deferred UX observations | 2026-12-23

1. Show user names when available, retaining subject fallback.
2. Localize last login.
3. Reproduce potential form reset on JWKS import.
4. Suggest a local JWKS filename separately from Windows paths.
5. Explain discovery restrictions separately from token acceptance.
6. Validate runtime, discovery and TDB2 before leaving bootstrap.
7. Make exact resource assignments easier to select.
8. Explain mapping review versus registry approval without widening grants.
9. Explain missing usable permissions without exposing protected resources.
10. Support Windows PowerShell 5.1 JWKS file publication.

Next live target: 12 synthetic providers across Native, OpenAPI, MCP and A2A. Keep the single-provider 97/3 case separate. No live AI or automatic approvals by default.

## Retained industrial fixture

Run ./demo.ps1 populate with the same prerequisites as rehearse to retain a fresh private installation under ~/.karabakom-demo/industrial-*/fixture/shared. Each run uses a new directory. The directory can contain signing keys and test credentials. Never commit it, share it or attach it to the running 8443 instance. The generated installation uses the packaged test issuer. This command does not enroll providers in Keycloak. Failed runs can leave incomplete private directories.

## Verification record

Run ./demo.ps1 offerings for only the three isolated offering tests. The underlying Maven run on Temurin 27 passed three tests without skips in [CI](https://github.com/Massimiliano81/karabakom/actions/runs/51393018344). Full rehearse and populate remain blocked. D40NativeFixture.publish expected PENDING_CONFIRMATION but both Native offerings reached EXCEPTION_TRIAGE (admission PASSED, qualification FAILED). Do not use partial output for qualification or bypass review. Docker commands still require Windows host validation.
