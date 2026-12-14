---
name: fix-build
description: Diagnose and fix Lull Gradle build, compile, KSP, Hilt, Room, R8, Lint and test-infrastructure failures from the first real error, without weakening security pins, disabling checks or downgrading to vulnerable versions. Use when a build or CI job fails.
metadata:
  owner: lull
---

# Fix build (Lull)

1. **Get the first real error.** Re-run the failing task alone with `--stacktrace` (and `--info` if needed) and read from the top. Later errors are usually consequences.

```bash
./gradlew :app:compileDebugKotlin --stacktrace
```

2. **Match known causes in this project:**

| Symptom | Cause and fix |
|---|---|
| `The minimum supported AGP version is 8.12.0` from KSP | KSP 2.3.x needs AGP 8.12+; keep AGP, KSP and Kotlin aligned in `gradle/libs.versions.toml` |
| `Using 'jvmTarget: String' is an error` | Kotlin 2.4: use `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` |
| Hilt `Provided Metadata instance has version 2.4.0, while maximum supported version is 2.2.0` | Hilt 2.57's processor needs `kotlin-metadata-jvm` matching Kotlin (`ksp(libs.kotlin.metadata.jvm)`); Hilt 2.59+ needs AGP 9 |
| `The Hilt Android Gradle plugin is only compatible with ... AGP 9` | Hilt 2.59+ chosen without the AGP 9 migration; that migration is a separate, planned change |
| Room `Schema export directory` or migration errors | Bump the DB version, add a `Migration`, commit the new `app/schemas/<n>.json` |
| R8 `Missing class` or runtime `ClassNotFoundException` on release only | Add a narrow keep rule in `app/proguard-rules.pro` with a comment; test the release APK on the emulator |
| Unit test can't find `src/main/AndroidManifest.xml` | Unit tests run with `app/` as the working directory; use paths relative to it |
| Gradle wrapper checksum failure | Download problem or a tampered distribution; never delete `distributionSha256Sum`. Re-check the published SHA-256 |

3. **Fix the cause, not the symptom.** Not allowed: deleting or `@Ignore`-ing tests, `lint { abortOnError = false }` style suppressions for new issues, removing the wrapper checksum, or pinning back to a version with a known advisory.
4. **Verify:** re-run the failing task, then `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Report the commands and outcomes.
