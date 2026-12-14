# Dependency audit

Reviewed 2026-12-14. Re-run with:

```bash
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > deps.txt
python3 scripts/osv-check.py deps.txt
```

CI runs the same check on every push and weekly, and Dependabot proposes updates weekly for Gradle and GitHub Actions.

## Result

**153 packages checked against OSV.dev** (149 resolved runtime packages plus 4 build plugins):
**0 known advisories** after the fix for LULL-SEC-001.

## Repositories

Only `google()` and `mavenCentral()` for libraries. `gradlePluginPortal()` is also used, for plugin
resolution only. `RepositoriesMode.FAIL_ON_PROJECT_REPOS` stops a module adding its own repository.
The Gradle distribution is pinned by SHA-256.

## Build tooling

| Tool | Version | Note |
|---|---|---|
| Gradle | 8.14.3 | SHA-256 pinned in the wrapper |
| Android Gradle Plugin | 8.13.2 | Upgraded from 8.11.1 (KSP 2.3 needs 8.12+) |
| Kotlin | 2.4.21 | Upgraded from 2.2.0 for GHSA-r937-wjx7-w2jp |
| KSP | 2.3.15 | |
| Hilt Gradle plugin | 2.57 | 2.59+ requires AGP 9. `kotlin-metadata-jvm` matches Kotlin on the processor path |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 | |

## Direct runtime dependencies

| Library | Version | Licence | Purpose |
|---|---|---|---|
| AndroidX Core KTX | 1.16.0 | Apache-2.0 | Platform helpers |
| AndroidX Biometric | 1.4.0 | Apache-2.0 | App lock prompt (added 2026-12-15; merges `USE_BIOMETRIC`, `USE_FINGERPRINT`) |
| Activity Compose | 1.10.1 | Apache-2.0 | Compose host activity |
| Lifecycle runtime / ViewModel Compose | 2.9.2 | Apache-2.0 | State and ViewModels |
| Navigation Compose | 2.9.2 | Apache-2.0 | Screens |
| Compose BOM (UI, Material 3, icons) | 2025.07.00 | Apache-2.0 | UI |
| Room runtime and KTX | 2.7.2 | Apache-2.0 | Local database |
| WorkManager | 2.10.2 | Apache-2.0 | Midnight job |
| Hilt (Dagger) | 2.57 | Apache-2.0 | Dependency injection |
| AndroidX Hilt (work, navigation) | 1.2.0 | Apache-2.0 | DI integration |
| DataStore Preferences | 1.1.7 | Apache-2.0 | Settings |
| kotlinx-coroutines-android | 1.10.2 | Apache-2.0 | Concurrency |

Transitive runtime packages come from the same publishers: AndroidX, JetBrains/Kotlin, Google
(Dagger, `listenablefuture`, `jsr305`), Square Okio (pulled in by DataStore), `javax.inject`,
`jakarta.inject-api` and JSpecify. All are Apache-2.0. Debug-only: Compose UI tooling and test
manifest. Test-only: JUnit 4.13.2 (EPL-1.0), kotlinx-coroutines-test, Turbine, AndroidX Test,
Espresso, Room testing. None ship in the release APK.

## No analytics, ads or tracking SDKs

None are present, directly or transitively. Adding one would need product approval, a privacy
review, an update to DATA_PRIVACY.md and the INTERNET permission, which `ManifestSecurityTest` blocks.

## Open items

- Freshness: Lint lists newer versions for several libraries (LULL-SEC-011). Update through
  Dependabot pull requests, with CI as the gate.
- AGP 9 migration, which would allow current Hilt releases.
- Gradle dependency verification (`gradle/verification-metadata.xml`) would pin artifact
  checksums. Not enabled yet: it needs regenerating on every update and is best added together with
  the Dependabot flow.
