---
name: dependency-security
description: Review adding, updating or removing a Gradle dependency or plugin in Lull - need, alternatives, maintenance, licence, transitive dependencies, permissions merged into the manifest, known vulnerabilities (OSV), and toolchain compatibility (Kotlin, KSP, AGP, Hilt) - and update DEPENDENCY_AUDIT.md. Use for any change to gradle/libs.versions.toml, build.gradle.kts or Dependabot pull requests. Also covers periodic dependency audits.
metadata:
  owner: lull
---

# Dependency security (Lull)

Record: `docs/security/DEPENDENCY_AUDIT.md`. Versions live in `gradle/libs.versions.toml`.

## Adding a dependency

1. **Need:** what does it do that the platform or an existing dependency can't? Fewer dependencies is the default.
2. **Source:** published on Google Maven or Maven Central (the only repositories allowed, enforced by `FAIL_ON_PROJECT_REPOS`).
3. **Maintenance:** a release in the last 12 months, an active issue tracker, no archived repository.
4. **Licence:** Apache-2.0, MIT, BSD or similar for anything that ships. EPL is acceptable for test-only. GPL, AGPL or "no licence" are not allowed in the app.
5. **No tracking:** no analytics, ads, crash reporting or telemetry; nothing that needs `INTERNET` (`network-security-check`).
6. **Merged manifest:** build a release APK and run `scripts/verify-release-apk.sh`. A permission or exported component the library adds shows as a diff. Remove it with `tools:node="remove"`, or reject the library.
7. **Vulnerabilities:**

```bash
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > /tmp/deps.txt
python3 scripts/osv-check.py /tmp/deps.txt     # exits 1 on any advisory
```

8. Update `DEPENDENCY_AUDIT.md` (table and result line).

## Updating (including Dependabot pull requests)

- Read the release notes for breaking changes and security fixes.
- Toolchain coupling seen in this project: KSP 2.3 needs AGP 8.12+; Hilt 2.59+ needs AGP 9 and Gradle 9.1; with Kotlin 2.4 and Hilt 2.57, Hilt's processor needs a matching `kotlin-metadata-jvm` (`ksp(libs.kotlin.metadata.jvm)`); Kotlin 2.4 rejects `kotlinOptions.jvmTarget` (use `compilerOptions`).
- Never pin back to a version with a known advisory to make a build pass. Fix the build instead (`fix-build`).
- Run the full test suite and the APK checker after the update.

The vendored `sca-audit` (OWASP) and `dependency-scanning` skills describe general method and tools. For Lull, the commands above are the gate.
