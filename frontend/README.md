# Karabakom Studio

## Semantic presentation principle (D36)

Studio presents functional meaning and authoritative human-readable labels and descriptions first. Exact identifiers, semantic evidence, revision pins and provenance remain available in expandable technical details. Provider-supplied descriptions are identified as provider claims and never presented as ontology definitions; an abbreviation derived from an identifier is only a fallback reference. Descriptive text is untrusted plain text. This permanent rule applies to every Studio workspace. D37, D38 and D39 were approved for D36.B. Provider Detail now reads optional [authorized descriptive fields](../docs/provider-detail-descriptive-contract.md) after page selection; the five sections retain their exact references on demand. R1.3.D visual acceptance is pending.

Studio is an Apache-2.0 Flutter application under `frontend/`. R1.1.E Login is accepted within its demonstrated scope. R1.2 adds a shared authenticated Application Shell. Product destination contents require separate approval.

## Toolchain and structure

Use Flutter **3.44.8** stable (framework revision `058e0af2c2`) with Dart **3.12.2**. The committed `.metadata` records the generator revision; `pubspec.lock` pins resolved packages. Run `flutter pub get --enforce-lockfile` for reproducible resolution. The app uses `lib/main.dart`, `lib/app/` for its app and theme, `lib/l10n/` for English resources and generated localization, and `test/` for foundation checks. `web/`, `windows/`, `linux/`, and `macos/` contain Flutter platform runners. No mobile runner is generated.

Flutter SDK, Dart SDK, Git and a browser are needed for web development. Run from this directory:

```text
flutter pub get --enforce-lockfile
flutter gen-l10n
flutter build web --release --no-pub --base-href /studio/ --no-web-resources-cdn
dart format --output=none --set-exit-if-changed lib test
flutter analyze
flutter test
```

For desktop, install the platform's Flutter prerequisites and run `flutter doctor -v`, then `flutter build windows`, `flutter build linux`, or `flutter build macos` on the corresponding host. Windows plugin builds require Developer Mode or other symlink support. Linux and macOS need their respective native build prerequisites. Builds on Windows do not qualify Linux or macOS.

## Theme, strings, assets and dependencies

`ThemeData` uses Material 3, a light seeded color scheme and platform typography. Login uses the [approved responsive split layout and compact brand strip](../docs/studio-design-conventions.md#login) with the original K asset at `assets/branding/karabakom-k.png` on Web and desktop. The authenticated shell applies [Enterprise Compact](../docs/studio-design-conventions.md#enterprise-compact) through `studio_theme.dart`, with the same logo, a petrol-blue header, a collapsible sidebar on wide windows and a standard drawer on narrow windows. Flutter generates localized text from the English and Italian resources under `lib/l10n/`. Login currently offers English only.

The [bundled Roboto fonts](assets/fonts/Roboto_LICENSE.txt) come from the pinned Flutter SDK material fonts. Keep Regular, Medium and Bold under the Roboto family in the manifest. The Web bootstrap confines fallback font lookups to the application origin. The local bundle covers the supported interface text. Arbitrary scripts in provider-authored data may require additional licensed fonts. English date formats use a nonbreaking space before AM or PM because the bundled typeface lacks the narrow variant.

For an offline check, serve the release build at `/studio/` over local HTTPS. Start a clean browser profile with external requests blocked. Verify the login labels before authentication, the three local Roboto responses, times in the approval queue in both languages and zero requests to external font hosts. Use a disposable Local Administrator. An external identity provider still requires connectivity to that provider.

Runtime packages added for Login are `http` for REST and OIDC discovery/exchange, `crypto` for S256 PKCE, `url_launcher` for the desktop system browser and provider logout, `package_info_plus` for the packaged version, and `web` for transient browser callback state. `intl` is explicit for generated localization. The lockfile pins resolved versions. No routing framework, state framework or embedded browser is used.

Generated native runner icons remain placeholders and need a later approved distribution decision.

## Backend and distribution assessment

Web uses same-origin HTTPS REST. Desktop prompts for one HTTPS server origin and clears the previous session when it changes. `GET /api/v1/auth/configuration` publishes bootstrap status and active public OIDC client facts. Ordinary users use Authorization Code with S256 PKCE and an external browser. Studio holds access tokens only in memory and confirms the signed identity and current account state through `GET /api/v1/auth/session`; a verified first login can register a pending user without an application grant. The Local Administrator form reuses `/api/v1/admin/login`, `/check` and `/logout`, with the existing HttpOnly Web cookie/CSRF or desktop in-memory session. A successful sign-in reaches the Application Shell.

Web deployment is optional. Build as above and set `KARABAKOM_STUDIO_ASSETS` to the absolute `build/web` directory on that server instance before starting its existing HTTPS REST listener. When unset, `/studio/` is disabled and no Flutter assets are needed; an enabled but incomplete build fails startup. The static handler serves only known contained files under `/studio/`, with no generic SPA fallback. The Jetty MCP listener stays separate. Desktop can connect to a headless server. Configure `administration.web-origin` to the exact Studio HTTPS origin for Web Local Administrator cookie admission. Register the exact `/studio/auth.html` redirect with the issuer and permit that Web origin at the issuer. The demonstration uses the pinned Keycloak 26.4.7 profile.

 The macOS sandbox includes client and loopback server entitlements but still needs a macOS build. No installer is included. Each later screen requires separate approval.

## R1.2 Application Shell

Successful authentication opens the shared shell. The Local Administrator can reach Identity Provider during bootstrap. The menu omits unavailable destinations and empty groups. An external human sees the Registry entry only when the authenticated session REST response includes `registryRead: true`, derived from signed scope and current persistent permission with a resource jurisdiction. Missing permission information fails closed. Machine identities are rejected by the server's session check. Menu visibility is only a navigation hint; each future operation must enforce authorization on the server. Pending and disabled accounts retain their dedicated status views.

R1.2 originally left Registry unavailable. R1.3.C adds the Providers projection described below. The shell retains its collapsible sidebar, narrow drawer, authenticated user menu and session teardown.

## R1.10.A.2 Identity Provider administration

The Local Administrator Identity Provider destination reads the authoritative server projection, edits the seven approved OIDC candidate fields, tests individual server checks, stages public-only JWKS during writable bootstrap, and submits the server revision with a candidate for offline activation. Save does not change the running authentication policy. The UI shows pending activation, read-only and conflict states and gives the documented operator activation command. It does not retrieve remote keys or expand the issuer discovery allowlist. Existing installation key rotation follows the controlled operator procedure.

The workspace reuses the Login administrator session and bounded HTTP client. Web uses its secure same-origin cookie and CSRF header; Desktop uses the in-memory bearer session. Logout, expiry and server switching discard the workspace. The YAML revision binds the authoritative YAML, but it does not prevent concurrent edits of an existing pending candidate.

Future screens must obtain installed ontology composition from an authorized backend projection. With one active sector, omit redundant domain controls; with several, show meaningful domain context; with none, support the native catalog. Provider classifications are distinct from installed ontology modules and must not be forced into one sector. The read-only header reuses the authorized Registry composition and displays available sector names without a switcher.

## R1.10.B.2 Users & Roles

The initialized Local Administrator sees Administration → Users & Roles when `/api/v1/admin/status` includes administrative navigation. Restricted bootstrap keeps the destination unavailable. The shell displays the reserved ALL role and expandable server-reported operations on Identity Provider and Users & Roles. Registry is available when backend navigation includes it. Ordinary pending and disabled accounts receive dedicated access messages. Pending and active accounts can use Check access to refresh `/api/v1/auth/session` without another sign-in.

The Roles tab keeps descriptions and assignment status visible. Expand Permissions to inspect each list locally. The count describes operations before scope checks. An empty list and an unavailable list are distinct. Leaving with unsaved edits to roles, resources or identity configuration requires confirmation. Session expiry still clears the workspace.

The workspace pages `/api/v1/admin/users` with server search and state filtering. Selecting an account loads its details; managed roles and exact resource jurisdictions remain drafts until Save sends a versioned PATCH. Migrated direct permissions are displayed separately and can only be revoked after confirmation. The reserved Local Administrator and fixed role catalog are read only. A 409 preserves the visible draft and requires loading the current account before another edit. No new packages or backend endpoints were added.

R1.10.B.3 received maintainer visual acceptance for the Web and Windows login changes. The running demonstration is available at `https://localhost:8443/studio/`; the Windows executable is `build/windows/x64/runner/Release/karabakom_studio.exe` and requires its adjacent `data/` and DLL files.

## R1.3.C Registry and Providers

Registry is the initial destination when backend authorization grants access. The sidebar lists Registry first, then Tools (Semantic Explorer, Semantic Editor and Semantic Quality), Discovery Lab, Statistics and Administration. Each item retains its own access checks. The SPARQL console remains deferred. Hiding the inactive Audit Trail entry leaves server audit recording unchanged. Registry has Providers, Approvals and Triage tabs. Select a published version in Providers and expand Validation results, select the same action on a pending proposal in Approvals, or switch from Issues to Validation results in Triage. Results are historical and revision-specific. See the [Studio conventions](../docs/studio-design-conventions.md#exception-triage-and-validation).

### Semantic Explorer

With both Explorer and Registry read access, opening Semantic Explorer loads the first page of current providers automatically. Typing filters the results after a short pause. Submit to search immediately or clear the field to restore the first page. Select a provider to filter capabilities across published versions, then open a capability to inspect mappings for that exact offering revision. Each mapped term retains its published evidence and edition. The graph does not infer a link to the installed vocabulary from a shared name, or run the provider. Changed revisions require a new search.

With Explorer access alone, Studio opens the installed ontology search without requesting Registry data. Filter labels by asserted type and open a term to see its definition, alternative labels and technical identifiers. The map shows one direct relationship at a time. A property without an asserted class type remains visible on its own. An empty page says nothing about other relationships.

Drag nodes, zoom or reset locally. Switch to the list for full labels. Narrow screens put details beneath the graph.

### Provider search

Providers sends literal search criteria and opaque cursors through the authenticated REST client. Backend composition controls whether the Domain filter and column appear. Search is debounced, cursor history is bounded to 32 page anchors, and the footer shows the current page. The visible page's opaque lease anchor drives a passive status refresh every 30 seconds. Navigation and page replacement invalidate pending results. Logout cancels Registry requests, and a denied response clears the protected page. An invalid or conflicting lease anchor clears the page and requires explicit Refresh.

The table measures its parent width and uses horizontal scrolling below its readable minimum width. Filter controls wrap with 16 logical pixel spacing. The Web artifact is `build/web/` and the Windows bundle is under `build/windows/x64/runner/Release/`.

## Table and filter layout convention

Studio tables fill the width of their parent content container and adapt when that container changes, including when a detail panel opens or closes. Avoid fixed table widths unless a documented function requires one. Preserve readable minimum column widths and scroll horizontally only when the parent is too narrow. Keep cells concise so long addresses, descriptions and timestamps do not enlarge rows unnecessarily. Filter toolbars use consistent 16 logical pixel spacing between controls, align control heights, and wrap on narrower containers. Apply this convention when designing Registry, Providers, Capabilities, Approvals, Exception Triage, Semantic Quality and Audit Trail screens; it does not authorize implementation of those screens.

## Visual regression

The [test goldens](test/goldens/) are synthetic Flutter 3.44.8 reference renders.
Run ordinary tests without `--update-goldens`. Review differences against the
intended layout before replacing a specific image. Login, Registry and Users &
Roles desktop captures select Windows. Pending access uses the default test
platform. Keep these cases isolated when theme initialization depends on the
first platform used in a test file. The [font helper](test/studio_fonts.dart)
uses the SDK's Material assets. These comparisons do not qualify native window
management, browser callbacks or operating-system fonts.

## Administration → Ontologies

After bootstrap, sign in as Local Administrator. Open Ontologies to filter editions, review dependencies and inspect the effective state. Select a packaged edition or choose a customer UTF-8 N-Triples file. Preview sends the selected bytes to the configured server. Review the version, license and language counts. Installation creates an inactive edition. Activation requires its own reviewed plan.

Use History to check the outcome before retrying an interrupted operation. Refresh after restart. See the [operator steps and qualification limits](../docs/administrative-ontologies-api.md#d347-studio-administration). The file chooser uses Flutter file_selector. Sandboxed macOS builds request read-only access to user-selected files.
