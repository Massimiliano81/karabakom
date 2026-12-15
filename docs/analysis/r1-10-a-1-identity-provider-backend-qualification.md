# R1.10.A.1 Identity Provider administration backend qualification

**Disposition:** backend implementation and targeted qualification complete within the evidence below; graphical and packaged acceptance remain open. This record covers protected configuration APIs and offline activation only. The graphical R1.10.A.2 workspace, integrated live interaction and full R1.10.A acceptance remain separate.

## Scope and implementation

Entry checkout: clean `main` at `9f642f9c841764afce10c7cd6931b0406ba1222f`. The maintainer formally accepted R1.2 Application Shell at that commit within the [R1.2 qualification scope](r1-2-application-shell-qualification.md). Outstanding integrated session, native Linux/macOS and release qualification remain open.

The existing AdministrativeHttp Local Administrator session gate now owns narrow Identity Provider routes. `IdentityProviderConfiguration` edits only the authentication mapping in authoritative installation YAML, stages a digest-bound pending candidate, and activates offline with the existing Setup lock. `SafeOidcDiscovery` performs an HTTPS-only, address-pinned, non-redirecting metadata probe for an explicitly allowlisted host and port. `ResourceServer.inspectVerificationKeys` delegates to the production JWKS reader. Restricted bootstrap remains separate from semantic services; activation never initializes a semantic store or creates human grants.

The API separates startup runtime fields from freshly persisted YAML and from pending candidate fields. A configured policy is not reported as reachable without an actual discovery test. Test reports metadata and local keys separately from unverified token issuance, client registration, PKCE and token acceptance. Save can proceed when the issuer is unavailable if local candidate and trusted keys validate. Existing issuer or audience replacement is rejected.

## Evidence accounting

| Check | State | Evidence and limit |
| --- | --- | --- |
| Setup and administrative route focused tests | PASS | `mvn -o -B -q -pl libraries/karabakom-server -am '-Dtest=IdentityProviderConfigurationTest,AdministrativeHttpTest,SafeOidcDiscoveryTest,ResourceServerTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` passed after independent-review corrections. Setup 5/5, admin HTTP 6/6, discovery 4/4 and Resource Server 36/36 in that run; the additional recovery case passed in a final Setup-only run (6/6). |
| Bootstrap staging, unrelated YAML preservation, stale revision, invalid issuer | PASS | `IdentityProviderConfigurationTest` final focused run, 6/6, including a failed Setup lock publication that restored previous YAML and retained the pending candidate. |
| Local public key import and private key rejection | PASS | `AdministrativeHttpTest` final focused run, 6/6. |
| Exact-host and port restriction, malformed metadata and depth | PASS | `SafeOidcDiscoveryTest` final focused run, 4/4. |
| Untrusted TLS | PASS | Disposable self-signed HTTPS listener on a private host address was rejected by the default Java trust boundary; no trust store changed. |
| Successful remote metadata and actual issuer interoperability | NOT_RUN | Positive metadata parsing was checked locally; a live trusted OIDC issuer probe and token-profile proof remain open. |
| Offline key and YAML activation | PASS | `AdministrativeHttpTest` staged validated public keys, saved a bootstrap candidate, closed the server-side admin lock, activated offline and verified the resulting Setup lock. |
| Affected Java reactor regression | PASS | `mvn -o -B -q -pl libraries/karabakom-server -am test` completed exit 0. It started before the final review corrections; the final focused suite above covered the corrected implementation. |
| Live packaged bootstrap/recovery and read-only mounted installation | NOT_RUN | Requires a disposable installation and mount fixture; no demonstration volume was modified. |
| Existing demonstration and real OIDC token profile | REUSED | No verifier token acceptance rule or Keycloak fixture changed. R1.1.D evidence remains within its original scope; new configuration paths need their own checks. |
| Ontology, matching and reasoning campaigns | NOT_APPLICABLE | No semantic artifact or engine behavior changed. |
| Independent critical implementation review | PASS | Independent reviewer inspected the current diff and identified activation rollback, read-only validation, status labeling, malformed JSON, metadata bounds and port restrictions. Corrections were applied and the same reviewer re-inspected them. One remaining stale-pending cleanup status defect was then corrected and covered by the final Setup test. The reviewer completed a third narrow pass and reported no remaining material defect. |

## Operational limitations

The currently authorized allowlist must be configured manually in YAML and activated through Setup before remote tests can use it. Metadata success cannot prove public-client registration, PKCE or the existing strict access-token profile. The API does not replace controlled manual key rotation for an existing installation. The existing demonstration certificate expires on 15 December 2026; no replacement trust material was imported. Flutter Web/Windows interaction and screen screenshots belong to R1.10.A.2. No Users & Roles or Registry functionality is included.
