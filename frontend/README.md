# Karabakom Studio foundation (R1.0)

Studio is an Apache-2.0 Flutter application under `frontend/`. R1.0 contains a startup surface only. No product screen, authentication, API client or desktop installer is included.

## Toolchain and structure

Use Flutter **3.44.8** stable (framework revision `058e0af2c2`) with Dart **3.12.2**. The committed `.metadata` records the generator revision; `pubspec.lock` pins resolved packages. Run `flutter pub get --enforce-lockfile` for reproducible resolution. The app uses `lib/main.dart`, `lib/app/` for its app and theme, `lib/l10n/` for English resources and generated localization, and `test/` for foundation checks. `web/`, `windows/`, `linux/`, and `macos/` contain Flutter platform runners. No mobile runner is generated.

Flutter SDK, Dart SDK, Git and a browser are needed for web development. Run from this directory:

```text
flutter pub get --enforce-lockfile
flutter gen-l10n
flutter run -d chrome
flutter build web --release
dart format --output=none --set-exit-if-changed lib test
flutter analyze
flutter test
```

For desktop, install the platform's Flutter prerequisites and run `flutter doctor -v`, then `flutter build windows`, `flutter build linux`, or `flutter build macos` on the corresponding host. Windows requires Visual Studio with Desktop development with C++ and Windows SDK; Linux requires a C++ compiler, CMake, Ninja, GTK development headers and pkg-config; macOS requires Xcode and CocoaPods where plugins need it. Builds on Windows do not qualify Linux or macOS.

## Theme, strings, assets and dependencies

`ThemeData` uses Material 3, a light seeded color scheme and platform typography. Spacing currently uses a single 24 logical-pixel padding in the technical startup surface. Screen-specific layout and components await their own approval. User-facing app text comes from `lib/l10n/app_en.arb` through Flutter `gen_l10n`. English is the only supported locale; additional ARB files can add languages later without a translation framework. This UI localization has no relationship to backend English-3 semantic matching.

Direct runtime dependencies are Flutter and SDK-provided `flutter_localizations`; the latter brings `intl` 0.20.2 transitively for generated localization. Development dependencies are SDK-provided `flutter_test` and hosted `flutter_lints` 6.0.0, which brings `lints` 6.1.0. Their local LICENSE files and the Flutter SDK LICENSE were inspected: each uses BSD-style redistribution terms. `flutter pub deps --style=compact` accounts for 24 transitive packages; all 23 hosted packages have local LICENSE files, while `sky_engine` is supplied by the Flutter SDK. The lockfile records resolved versions and hashes. Packaged release attribution remains a later release task. No network client, routing framework, state framework, graph package or commercial component is introduced.

Reserve `assets/` for the existing Karabakom logo, approved login artwork, fonts and other shared graphics when their source and redistribution rights are verified. No external branding or Google Sans font is bundled in R1.0; the native platform font is used. Generated native runner icons remain placeholders and must be replaced with licensed Karabakom artwork before public distribution.

## Backend and distribution assessment

Future Studio data access should use existing REST/JSON APIs over HTTPS. For web, prefer same-origin requests to avoid CORS and cross-origin credential exposure. For desktop, the server origin must be configured outside compiled code and validated as HTTPS; credential storage, session lifecycle, errors and grant-scoped actions belong to separately approved R1.1 and later increments. The backend remains authoritative for identity, authorization, semantic validation and publication. Current R1.0 makes no API calls and stores no credentials.

The preferred long-term web deployment is to package `build/web/` as static resources under a reserved Studio base path (for example `/studio/`), building with matching `--base-href /studio/`. **Current limitation:** the primary REST/registration listener in `ServerApplication` uses the JDK `HttpServer` at `/`; the optional Jetty `McpListener` is a separate HTTPS listener with admission filtering. Serving Studio on that Jetty listener would not make primary REST requests same-origin. A future authorized integration must establish one supported HTTPS origin and preserve REST/MCP routing and admission before this recommendation is implementable. Jetty would need correct JavaScript/Wasm/JSON/font MIME types, immutable asset caching, `index.html` revalidation, an SPA fallback limited to Studio document routes, and a tested Content Security Policy compatible with Flutter's release output. Maven packaging could copy compiled assets after the Flutter build, and future Docker packaging could reuse the same artifact and runtime. R1.0 does not change Java or verify Jetty hosting.

Known limitations: no authenticated flow or product screen, no configured desktop server origin, no approved art/font assets, no installer decision, and no Jetty integration yet. The generated macOS sandbox has no outbound network client entitlement; later desktop API access needs an approved entitlement and a macOS build check. R1.1 requires separately approved login design and security/session decisions. Every later screen needs its own backend capability, interaction and governance assessment and maintainer approval.
