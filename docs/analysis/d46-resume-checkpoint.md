# D46 controlled resume checkpoint — 17 December 2026

**State:** Planned maintainer pause. D46 is **OPEN / NOT PASS**. Resume from this checkout; all prior D46 approvals remain valid. No commit, push, reset, clean, stash, release, or D47 work occurred at this checkpoint.

## Repository and preservation baseline

- Branch: `main`; HEAD: `16c5f5e03d73b7f4de396afddb12557cd32cadce`.
- The logical Git index has no staged entries. All modified and untracked work, including older D40 logs and evidence, is preserved. Use `git -c core.optionalLocks=false` for read-only inspection.
- Exact modified and untracked inventory at checkpoint follows. It includes this file and the untracked qualification records; do not use `git clean`.

```text
 M ROADMAP.md
 M frontend/lib/app/provider_detail_models.dart
 M frontend/lib/app/provider_detail_screen.dart
 M frontend/lib/app/registry_models.dart
 M frontend/lib/app/registry_screen.dart
 M frontend/lib/auth/auth_service.dart
 M frontend/lib/l10n/app_en.arb
 M frontend/lib/l10n/app_localizations.dart
 M frontend/lib/l10n/app_localizations_en.dart
 M frontend/test/registry_screen_test.dart
 M libraries/karabakom-persistence/src/main/java/org/karabakom/persistence/Tdb2KnowledgeStore.java
 M libraries/karabakom-persistence/src/test/java/org/karabakom/persistence/StoreTest.java
 M libraries/karabakom-registry/src/main/java/org/karabakom/registry/ProviderRegistry.java
 M libraries/karabakom-registry/src/main/java/org/karabakom/runtime/MemoryRuntimeStore.java
 M libraries/karabakom-registry/src/main/java/org/karabakom/runtime/RuntimeRegistry.java
 M libraries/karabakom-server/src/main/java/org/karabakom/registration/ProviderHttp.java
 M libraries/karabakom-server/src/main/java/org/karabakom/registration/RegistrationHttp.java
 M libraries/karabakom-server/src/test/java/org/karabakom/registry/RegistryTest.java
 M libraries/karabakom-server/src/test/java/org/karabakom/runtime/MemoryRuntimeStoreTest.java
 M tests/packaging/D40IndustrialFixture.java
 M tests/packaging/PackagedFourOriginCheck.java
 M tests/packaging/verify-four-origin-canonical.py
?? .local-demo-d40-catalog-v2.log
?? .local-demo-d40-flutter-test.log
?? .local-demo-d40-focused.log
?? .local-demo-d40-reactor-final.log
?? .local-demo-d40-regression-v2.log
?? .local-demo-d40-regression-v3.log
?? .local-demo-d40-regression-v4.log
?? .local-demo-d40-regression.log
?? .local-demo-d40-windows-build.log
?? .local-demo-d46-association-pass-test.log
?? .local-demo-d46-compiled-witness-focused.log
?? .local-demo-d46-compiled-witness-registry.log
?? .local-demo-d46-core-sections-focused.log
?? .local-demo-d46-cp8-after-50.log
?? .local-demo-d46-current-cp8.log
?? .local-demo-d46-current-focused.log
?? .local-demo-d46-current-package.log
?? .local-demo-d46-final-packaged.log
?? .local-demo-d46-final-packaged2.log
?? .local-demo-d46-final-packaged3.log
?? .local-demo-d46-historical-core-test.log
?? .local-demo-d46-historical-core2-test.log
?? .local-demo-d46-history-section-focused.log
?? .local-demo-d46-index-backfill-focused.log
?? .local-demo-d46-index-build.log
?? .local-demo-d46-index-store-final.log
?? .local-demo-d46-index-store-test.log
?? .local-demo-d46-provider-key-focused.log
?? .local-demo-d46-provider-key-restore-test.log
?? .local-demo-d46-publication-pins-focused.log
?? .local-demo-d46-review-cp8-50.log
?? .local-demo-d46-search-core-focused.log
?? .local-demo-d46-subject-restore-test.log
?? .local-demo-d46-subject-store-full.log
?? .local-demo-d46-successor-rest.log
?? .local-demo-d46-successor-text.log
?? .local-demo-d46-successor-text2.log
?? .local-demo-d46-summary-focused.log
?? .local-demo-d46-witness-restore.log
?? .local-demo-d46-witness-restore2.log
?? .local-demo-d46-write-current.log
?? docs/adr/0033-studio-bounded-read-architecture.md
?? docs/analysis/d40-resume-checkpoint.md
?? docs/analysis/d46-architectural-scalability-review.md
?? docs/analysis/d46-bounded-selection-experiment.md
?? docs/analysis/d46-history-order-access-decision.md
?? docs/analysis/d46-index-decision-proposal.md
?? docs/analysis/d46-logical-order-access-decision.md
?? docs/analysis/d46-nested-section-access-decision.md
?? docs/analysis/d46-on-demand-read-architecture.md
?? docs/analysis/d46-production-qualification.md
?? docs/analysis/d46-registry-read-scalability-assessment.md
?? docs/analysis/d46-registry-read-scalability-qualification.md
?? docs/analysis/d46-resume-checkpoint.md
?? tests/packaging/__pycache__/reactor_artifacts.cpython-314.pyc
```

## Approved decisions and completed implementation

The maintainer approved the Alternative D production direction, [ADR 0033](../adr/0033-studio-bounded-read-architecture.md), D46.1–D46.8 lightweight recursive on-demand reads, persistence-level pagination, independent sections, authorization-aware retrieval, frontend minimal requests, and architectural simplicity. They separately approved the provider-scoped logical capability chain, provider history chain, and the offering-scoped CONTRACT/MAPPING chain in the existing TDB2 journal graph, including transactional maintenance, verified backfill, restart, restore and qualification. Registry/Persistence, REST/Flutter production integration and integrated qualification are authorized. The 10,000 work unit, 2,000 ms and 256 KiB limits remain unchanged; no new database, module, runtime dependency, cache, or public release is authorized. The 1,000-capability target stays waived.

The working tree implements lightweight provider and capability listings; exact revision candidate reads; authorization-aware page refill; deterministic capability and history cursors; independent contract, mapping, runtime and history sections; late selected detail; and request-scoped reuse. Flutter uses visible-section requests, stale-response rejection, revision matching, distinct mapping selection keys, existing navigation/design/localization and English initial release. The v4 shared CONTRACT/MAPPING chain indexes candidates from immutable qualification and current published facts, validates selected mapping targets against immutable evidence, and rechecks authorization, exact revision and head before returning rows. Its imported association derivation now matches Registry's `OUTPUT` versus other-input direction rule. Bounded cold migration removes superseded v1–v3 derived rows and verifies the v4 chain before reads. Temporary `D46_MAPPING_*` production logging was removed; no known temporary diagnostic code remains in production paths.

## Evidence at the pause

- Latest focused production run: `RegistryTest#nativeHttpAdmissionReachesDurablePendingConfirmation,RegistryTest#fourthProviderAndOfferingWithdrawalPreserveExactHistory` **PASS**, 2 selected methods, zero failures, `C:\Users\fazzini\AppData\Local\Temp\d46-v4-registry-focused.log`. This includes the live section-head deletion/tamper check, with the link restored in the test.
- The v4 full 23-module reactor **FAILED** only in the newly added Registry imported oracle: its selected fixture is not visible under Studio's provider read, yielding `NoSuchElementException` in `lightSectionPage`. Persistence (88 tests), Registry (99 tests), and the other modules passed; server reported 82 tests, one error. The invalid oracle was removed after that run; the passing focused rerun above used the corrected source. **A fresh full reactor on the current source is still required.** Log: `C:\Users\fazzini\AppData\Local\Temp\d46-v4-full-reactor.log`.
- Prior focused `StoreTest,RegistryTest,ProviderHttpTest` and Flutter analysis/widget runs passed before the v4 direction correction. Flutter code has not changed since those runs. Logs: `d46-section-v3-focused.log`, `d46-section-flutter-analyze.log`, `d46-section-flutter-test.log`, and `d46-section-flutter-duplicate-test.log` under `C:\Users\fazzini\AppData\Local\Temp`.
- The official `infrastructure/docker/build.ps1 -WithStudio` **PASS** on the current v4 production source; Maven package, Flutter Web release build and Docker image completed. Log: `C:\Users\fazzini\AppData\Local\Temp\d46-v4-package.log`. Local image `karabakom:local` manifest-list ID: `sha256:9e328aac46634f40fd31d67ee10aa0e85b0b603a3f0db66deadf88b28d46f919`. This image has **not yet** been exercised against the 832 fixture.
- On the earlier v3 packaged image, authenticated Native, OpenAPI, MCP and A2A light REST flows returned 200. MCP selected mapping returned 16 rows in 11,968 B; 16 one-row cursor pages returned 16 unique keys. Stale revision returned 409 and tampered capability cursor 422. These are executed **v3** measurements, not proof of v4 acceptance. The prior 10/50/100/500/832 capability, 52-page 832 capability and 55-page history measurements remain valid for unchanged read paths, subject to the testing strategy's evidence reuse rule.
- Browser host access remained unavailable. Native Brave displayed packaged Studio login, but authenticated navigation and browser network capture were not completed; its SSO path displayed "The Identity Provider is unavailable." No credential was recorded here or in version control.

## Independent review and open work

The independent production reviewer identified and saw fixes for reused active-graph mapping omissions, false empty contracts under selective binding grants, derived targets treated as semantic authority, duplicate Flutter mapping identity, ignored REST language, and expensive selected-detail scan. Their v3 review found the imported `PARAMETER`/input direction omission; v4 aligns the derived chain with Registry and versions its cold migration. The reviewer found no further concrete defect in the revised source and no demonstrably removable production class or duplicate live route. They retained **NOT PASS** because a governed large single-offering section, sparse/denied-row refill, selected tail detail, v4 restore/backfill/tamper and authenticated browser evidence remain unqualified. The narrow imported association logic duplicated across Persistence and Registry needs an authoritative oracle check. No advanced N+1 optimization has been accepted as a substitute for a concrete failure.

The new `D40IndustrialFixture.verify-section-mapping` and expanded `verify-field-owner-denial` harness code is **uncompiled and unexecuted** at this pause. It is intended to compare bounded mapping pages against the full authorized qualified projection on the existing governed four-origin fixture. Investigate any failure; do not assume an oracle mismatch is a performance-only issue. Measure first, middle and final pages for a genuinely large single-offering CONTRACT/MAPPING collection and fix any request-limit failure. Complete selective grants, sparse filters, section cursor invalidation, exact selected detail, concurrent publication, cold restart, restore, verified backfill, tamper, response-size/deadline/work limits, runtime lease and history checks according to actual implementation impact. Re-run the final full reactor and complete authenticated packaged Studio Web workflow, screenshots and browser request/response/work/cumulative-cost measurements. Reconcile this record, [the qualification report](d46-production-qualification.md), ADR 0033 and ROADMAP before final review and disposition. Commit and push only if every mandatory check passes and the independent final review succeeds.

## Docker and governed fixture state

- Original demo `karabakom-karabakom-1` is running **healthy** on `127.0.0.1:8443` and `:8553`, using image `ee6f2d49c9db`. Original installation volume `karabakom_karabakom-demo-installation` is intact. Keycloak `karabakom-keycloak-1` is running on `127.0.0.1:9443`.
- Original retained governed 832-capability fixture: Docker volume `karabakom-d46-studio-832`. Do not rebuild or overwrite it. The working disposable v3-derived copy is `karabakom-d46-section-832-before-rebuild`; container `karabakom-d46-section-v3-8443` is stopped. A separate restore copy is `karabakom-d46-section-832-restored`. Preserve all these volumes and the older disposable containers.
- An older host-side 832 copy is at `C:\Users\fazzini\AppData\Local\Temp\karabakom-d46-history-migration-832`. Existing disposable administrator secret material is DPAPI protected outside the repository. Never print, commit or document its value.
- All test/build processes had completed before writing this checkpoint. The stopped disposable containers have no open TDB2 process; the original demo remains running by design. Do not mount the same TDB2 volume into two running processes.

## Exact resume commands and next action

From `C:\Users\fazzini\git\karabakom` in PowerShell, first inspect the preserved baseline:

```powershell
git -c core.optionalLocks=false branch --show-current
git -c core.optionalLocks=false rev-parse HEAD
git -c core.optionalLocks=false status --short -uall
git -c core.optionalLocks=false diff --cached --name-status
docker ps -a --format '{{.Names}} {{.Status}} {{.Image}}'
docker volume ls --format '{{.Name}}'
```

The recommended first implementation/qualification action is to run the governed imported mapping oracle and selective field-owner comparison on the preserved **copy**, then correct any demonstrated mismatch. The current v4 image is already packaged. Compile the two affected harness sources into the existing disposable classes directory, then run one-off processes against the stopped clone, sequentially:

```powershell
$env:JAVA_HOME = 'C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
$classes = 'C:\Users\fazzini\AppData\Local\Temp\d46-successor-harness-classes'
$cp = "$classes;libraries/karabakom-server/target/karabakom-server-0.1.0-SNAPSHOT.jar;libraries/karabakom-server/target/lib/*"
& "$env:JAVA_HOME\bin\javac.exe" -cp $cp -d $classes tests/packaging/D40IndustrialFixture.java
docker run --rm --entrypoint java -v 'karabakom-d46-section-832-before-rebuild:/var/lib/karabakom' -v "${classes}:/run/d46-harness:ro" karabakom:local -cp '/opt/karabakom/lib/*:/run/d46-harness' D40IndustrialFixture verify-section-mapping /var/lib/karabakom
docker run --rm --entrypoint java -v 'karabakom-d46-section-832-before-rebuild:/var/lib/karabakom' -v "${classes}:/run/d46-harness:ro" karabakom:local -cp '/opt/karabakom/lib/*:/run/d46-harness' D40IndustrialFixture verify-field-owner-denial /var/lib/karabakom
```

Those commands trigger the v3→v4 verified cold rebuild on the disposable clone; capture its result before attempting server reads. Do not run them concurrently or against the original fixture. Then run the current-source full gate and review its result:

```powershell
$env:JAVA_HOME = 'C:\Users\fazzini\.jdks\temurin-27.0.1.0.2'
mvn -B test
git -c core.optionalLocks=false diff --check
```

For authenticated packaged REST and browser qualification on the clone, use the following commands after the one-off processes have exited. The `finally` block restores the original demo even if a scripted flow fails. Do not print secrets. Retry native/browser host access for the real authenticated Studio workflow while the v4 container serves the clone; do not treat REST scripts or widget tests as browser evidence.

```powershell
docker stop karabakom-karabakom-1
try {
    docker run -d --name karabakom-d46-section-v4-8443 -p 127.0.0.1:8443:8443 -e KARABAKOM_TLS_BIND=0.0.0.0 -e KARABAKOM_TLS_KEYSTORE=/run/karabakom-tls/server.p12 -e KARABAKOM_TLS_PASSWORD_FILE=/run/karabakom-tls/password -e KARABAKOM_STUDIO_ASSETS=/opt/karabakom/studio -v karabakom_karabakom-demo-tls:/run/karabakom-tls:ro -v karabakom-d46-section-832-before-rebuild:/var/lib/karabakom karabakom:local
    $ready = $false
    for ($attempt = 0; $attempt -lt 180; $attempt++) {
        try {
            $response = Invoke-WebRequest 'https://localhost:8443/studio/' -NoProxy -SkipCertificateCheck -TimeoutSec 2
            if ($response.StatusCode -eq 200) { $ready = $true; break }
        } catch { }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw 'Disposable v4 Studio did not become ready' }
    & 'C:\Users\fazzini\AppData\Local\Temp\d46-web-api-flow-mapping-pages.ps1'
    & 'C:\Users\fazzini\AppData\Local\Temp\d46-web-api-flow-section-native.ps1'
    & 'C:\Users\fazzini\AppData\Local\Temp\d46-web-api-flow-api.ps1'
    & 'C:\Users\fazzini\AppData\Local\Temp\d46-web-api-flow-a2a.ps1'
} finally {
    docker stop karabakom-d46-section-v4-8443
    docker start karabakom-karabakom-1
    docker ps --format '{{.Names}} {{.Status}} {{.Ports}}'
}
```

After all mandatory qualification and final independent review pass, record D46 PASS, commit only the reviewed production files, push `origin/main`, and verify branch, HEAD, index and working tree. If any requirement remains unresolved, keep D46 open and do not commit or push.
