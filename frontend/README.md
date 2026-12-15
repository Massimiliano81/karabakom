# Karabakom Studio

Studio is an Apache-2.0 Flutter application under `frontend/`. R1.1.E Login is accepted within its demonstrated scope. R1.2 adds a shared authenticated Application Shell. Product destination contents require separate approval.

## Toolchain and structure

Use Flutter **3.44.8** stable (framework revision `058e0af2c2`) with Dart **3.12.2**. The committed `.metadata` records the generator revision; `pubspec.lock` pins resolved packages. Run `flutter pub get --enforce-lockfile` for reproducible resolution. The app uses `lib/main.dart`, `lib/app/` for its app and theme, `lib/l10n/` for English resources and generated localization, and `test/` for foundation checks. `web/`, `windows/`, `linux/`, and `macos/` contain Flutter platform runners. No mobile runner is generated.

Flutter SDK, Dart SDK, Git and a browser are needed for web development. Run from this directory:

```text
flutter pub get --enforce-lockfile
flutter gen-l10n
flutter build web --release --base-href /studio/ --no-web-resources-cdn
dart format --output=none --set-exit-if-changed lib test
flutter analyze
flutter test
```

For desktop, install the platform's Flutter prerequisites and run `flutter doctor -v`, then `flutter build windows`, `flutter build linux`, or `flutter build macos` on the corresponding host. Windows plugin builds require Developer Mode or other symlink support. Linux and macOS need their respective native build prerequisites. Builds on Windows do not qualify Linux or macOS.

## Theme, strings, assets and dependencies

`ThemeData` uses Material 3, a light seeded color scheme and platform typography. Login uses standard Flutter widgets in a centered responsive card and the approved blue K asset at `assets/branding/karabakom-k.png` on Web and desktop. The shell uses the same theme and logo, a persistent header, a collapsible sidebar on wide windows and a standard drawer on narrow windows. User-facing app text comes from `lib/l10n/app_en.arb` through Flutter `gen_l10n`; English is the only supported locale. No background artwork, Google Sans or external font is bundled.

Runtime packages added for Login are `http` for REST and OIDC discovery/exchange, `crypto` for S256 PKCE, `url_launcher` for the desktop system browser and provider logout, `package_info_plus` for the packaged version, and `web` for transient browser callback state. `intl` is explicit for generated localization. The lockfile pins resolved versions. No routing framework, state framework or embedded browser is used.

Generated native runner icons remain placeholders and need a later approved distribution decision.

## Backend and distribution assessment

Web uses same-origin HTTPS REST. Desktop prompts for one HTTPS server origin and clears the previous session when it changes. `GET /api/v1/auth/configuration` publishes bootstrap status and active public OIDC client facts. Ordinary users use Authorization Code with S256 PKCE and an external browser. Studio holds access tokens only in memory and confirms the signed identity and current account state through `GET /api/v1/auth/session`; a verified first login can register a pending user without an application grant. The Local Administrator form reuses `/api/v1/admin/login`, `/check` and `/logout`, with the existing HttpOnly Web cookie/CSRF or desktop in-memory session. A successful sign-in reaches the Application Shell.

Web deployment is optional. Build as above and set `KARABAKOM_STUDIO_ASSETS` to the absolute `build/web` directory on that server instance before starting its existing HTTPS REST listener. When unset, `/studio/` is disabled and no Flutter assets are needed; an enabled but incomplete build fails startup. The static handler serves only known contained files under `/studio/`, with no generic SPA fallback. The Jetty MCP listener stays separate. Desktop can connect to a headless server. Configure `administration.web-origin` to the exact Studio HTTPS origin for Web Local Administrator cookie admission. Register the exact `/studio/auth.html` redirect with the issuer and permit that Web origin at the issuer. The demonstration uses the pinned Keycloak 26.4.7 profile.

See [R1.1.E qualification](../docs/analysis/r1-1-e-login-qualification.md) for tested Login scope and platform limits. The macOS sandbox includes client and loopback server entitlements but still needs a macOS build. No installer is included. Each later screen requires separate approval.

## R1.2 Application Shell

Successful authentication opens the shared shell. The Local Administrator sees an Identity Provider administration entry and disabled future administration entries. An external human sees the Registry entry only when the authenticated session REST response includes `registryRead: true`, derived from signed scope and current persistent permission with a resource jurisdiction. Missing permission information fails closed. Machine identities are rejected by the server's session check. Menu visibility is only a navigation hint; each future operation must enforce authorization on the server. A dedicated pending-account display remains part of the future Users & Roles graphical checkpoint.

The initial Registry workspace remains unavailable. Registry is one selected sidebar item; Providers, Capabilities, Approvals and Triage have no sidebar entries and will be designed within Registry later. Tools keeps Semantic Explorer and Semantic Editor separate. Future Tools, System Health and administration entries are disabled. The sidebar collapses to icons on wide windows; narrow windows use a Material drawer. The header shows the verified subject or the Local Administrator label and offers sign out. No domain selectors, language picker, data tables or other product actions are implemented. The shell shares the Login theme, localization, assets and authentication service and adds no dependencies. Authentication expiry, logout and Desktop server switching discard the shell state.

## R1.10.A.2 Identity Provider administration

The Local Administrator Identity Provider destination reads the authoritative server projection, edits the seven approved OIDC candidate fields, tests individual server checks, stages public-only JWKS during writable bootstrap, and submits the server revision with a candidate for offline activation. Save does not change the running authentication policy. The UI shows pending activation, read-only and conflict states and gives the documented operator activation command. It does not retrieve remote keys or expand the issuer discovery allowlist. Existing installation key rotation follows the controlled operator procedure.

The workspace reuses the Login administrator session and bounded HTTP client. Web uses its secure same-origin cookie and CSRF header; Desktop uses the in-memory bearer session. Logout, expiry and server switching discard the workspace. The YAML revision binds the authoritative YAML, but it does not prevent concurrent edits of an existing pending candidate. See the [focused qualification](../docs/analysis/r1-10-a-2-identity-provider-studio-qualification.md) for tested scope and remaining live integration work.

Future screens must obtain installed ontology composition from an authorized backend projection. With one active sector, omit redundant domain controls; with several, show meaningful domain context; with none, support the native catalog. Provider classifications are distinct from installed ontology modules and must not be forced into one sector. R1.2 adds no composition endpoint because no implemented shell control needs one.

## R1.10.B.2 Users & Roles

The initialized Local Administrator sees Administration → Users & Roles when `/api/v1/admin/status` includes administrative navigation. Restricted bootstrap keeps the destination unavailable. The shell represents the reserved ALL role and server-reported application permissions; Registry remains a single unavailable destination until its screen is approved. Ordinary pending and disabled accounts receive dedicated access messages. Pending and active accounts can use Check access to refresh `/api/v1/auth/session` without another sign-in.

The workspace pages `/api/v1/admin/users` with server search and state filtering. Selecting an account loads its details; managed roles and exact resource jurisdictions remain drafts until Save sends a versioned PATCH. Migrated direct permissions are displayed separately and can only be revoked after confirmation. The reserved Local Administrator and fixed role catalog are read only. A 409 preserves the visible draft and requires loading the current account before another edit. No new packages or backend endpoints were added. See [R1.10.B.2 qualification](../docs/analysis/r1-10-b-2-users-roles-studio-qualification.md) for visual evidence, checks and live integration limits.

The R1.10.B.3 [integrated qualification record](../docs/analysis/r1-10-b-3-users-roles-integrated-qualification.md) identifies the updated Web image and Windows bundle, observed first-login and role-level access changes, maintainer visual acceptance and the remaining technical gates. The running demonstration is available at `https://localhost:8443/studio/`; the Windows executable is `build/windows/x64/runner/Release/karabakom_studio.exe` and requires its adjacent `data/` and DLL files.

## Table and filter layout convention

Studio tables fill the width of their parent content container and adapt when that container changes, including when a detail panel opens or closes. Avoid fixed table widths unless a documented function requires one. Preserve readable minimum column widths and scroll horizontally only when the parent is too narrow. Keep cells concise so long addresses, descriptions and timestamps do not enlarge rows unnecessarily. Filter toolbars use consistent 16 logical pixel spacing between controls, align control heights, and wrap on narrower containers. Apply this convention when designing Registry, Providers, Capabilities, Approvals, Exception Triage, Validation, Semantic Quality and Audit Trail screens; it does not authorize implementation of those screens.
