# Security audit

| | |
|---|---|
| App | Lull 1.0.0 (`app.lull`), Kotlin package `app.stillwater` |
| Date | 2026-12-14 |
| Scope | Source, manifest, Gradle build and dependencies, the signed release APK, dynamic tests on an Android emulator |
| Method | Manual review against OWASP MASVS v2 control groups and the MASTG; Android Lint; OSV.dev lookups; APK inspection with `aapt2` and `apksigner`; dynamic tests over adb |
| Not done | MobSF and Gitleaks were not run locally (not installed); Gitleaks runs in CI. Semgrep was run locally later (0 findings). No physical-device or OEM testing. No penetration test. This audit is not a MASVS certification |

## Summary

No critical or high findings. Six findings were fixed and retested. Six are accepted risks or
open hardening items, each with a reason.

| ID | Severity | Title | Status |
|---|---|---|---|
| LULL-SEC-001 | Low | Kotlin Gradle plugin 2.2.0 affected by GHSA-r937-wjx7-w2jp (build-cache deserialization, CWE-502) | Fixed, retested |
| LULL-SEC-002 | Low | Block screen shown over the lock screen | Fixed, retested |
| LULL-SEC-003 | Low | Gradle wrapper download not checksum-pinned | Fixed, retested |
| LULL-SEC-004 | Low | Data export didn't say the file is unencrypted | Fixed, retested |
| LULL-SEC-005 | Low | Age bracket and screen-time guess still stored after the feature was removed | Fixed, retested |
| LULL-SEC-006 | Info | Backup rules didn't name the `external` domain | Fixed, retested |
| LULL-SEC-007 | Info | No automated security checks or CI | Fixed (tests run locally; the CI workflow runs on GitHub) |
| LULL-SEC-008 | Info | Local data isn't encrypted at app level; no app lock | Accepted |
| LULL-SEC-009 | Info | `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is restricted under Google Play policy | Accepted for GitHub distribution; revisit for Play |
| LULL-SEC-010 | Info | Release signing key is self-made, held on one machine, passwords in a plaintext file | Open |
| LULL-SEC-011 | Info | Dependencies behind their latest releases (no known advisories) | Open, Dependabot added |
| LULL-SEC-012 | Info | `MainActivity` uses the default task affinity | Accepted |

## Findings

### LULL-SEC-001 · Low · Vulnerable Kotlin Gradle plugin

- **Location:** `gradle/libs.versions.toml` (`kotlin = "2.2.0"`).
- **Explanation:** OSV.dev reports GHSA-r937-wjx7-w2jp (moderate upstream): in Kotlin before 2.4.20,
  build-cache metadata is deserialized unsafely, so whoever can write to the build cache can run
  code during a build.
- **Impact here:** affects the build machine, not the app on phones. It needs write access to the
  Gradle build cache. Lull uses no remote cache, but CI caches restored from untrusted branches
  would be the realistic path. Rated Low.
- **Fix:** Kotlin 2.4.21, KSP 2.3.15 and AGP 8.13.2 (KSP 2.3 needs AGP 8.12+). Migrated
  `kotlinOptions` to `compilerOptions`. Hilt 2.57 needed `kotlin-metadata-jvm` matching Kotlin on
  its processor path, because Hilt 2.59+ requires AGP 9. CI restores the Gradle cache read-only
  outside `main`.
- **Retest:** `scripts/osv-check.py` over 153 packages (runtime plus build plugins): 0 advisories.
  Debug and release build; 106 unit and 18 instrumented tests pass.

### LULL-SEC-002 · Low · Block screen over the lock screen

- **Location:** `AndroidManifest.xml`, `ShieldActivity` had `android:showWhenLocked="true"`.
- **Explanation:** if the block screen was in front when the phone locked, it was drawn above the
  keyguard. Anyone holding the locked phone could see which app was blocked and the user's
  "Instead of scrolling" idea, and could tap End session (normal sessions) without unlocking.
- **Fix:** removed the attribute. Android now holds the block screen behind the keyguard and shows
  it again after unlock, so blocking still works.
- **Retest (dynamic, D7):** with a lock screen enabled, block screen in front of Chrome, sleep and
  wake: `isKeyguardShowing=true` and focus on the NotificationShade (the lock screen); after unlock,
  focus returns to `ShieldActivity`. Guarded by `ManifestSecurityTest.blockScreenIsNotShownOverTheLockScreen`.

### LULL-SEC-003 · Low · Gradle wrapper without checksum

- **Location:** `gradle/wrapper/gradle-wrapper.properties`.
- **Explanation:** without `distributionSha256Sum`, a tampered Gradle distribution served from a
  compromised mirror or a TLS-intercepting proxy would run unnoticed (CWE-494).
- **Fix:** pinned the SHA-256 published by Gradle for 8.14.3. CI also runs Gradle wrapper validation.
- **Retest:** builds succeed with the checksum. `ManifestSecurityTest.gradleWrapperIsPinnedBySha256`.

### LULL-SEC-004 · Low · Unencrypted export without a warning

- **Location:** `SettingsScreen.kt`, Export data row; `DataExporter.kt`.
- **Explanation:** the export holds screen-time history and app names in plaintext JSON. Users may
  save it into a synced or shared folder without realising what it contains (MASVS-PRIVACY).
- **Fix:** the row now reads "A JSON file of your limits, sessions and screen time. It isn't
  encrypted, so keep it somewhere private." Export still needs an explicit tap and the system file picker.
- **Retest:** string present in the release build; manual check of the Settings screen.

### LULL-SEC-005 · Low · Retired personal fields still stored

- **Location:** `SettingsStore.kt` (`age_bracket`, `estimate_min`).
- **Explanation:** the "About you" section was removed from the UI, but values saved earlier stayed
  in DataStore with no purpose and no way to see them (data minimisation, MASVS-PRIVACY-1).
- **Fix:** removed the fields from the settings model; `dropRetiredFields()` erases both keys at start-up.
- **Retest:** instrumented test `retiredPersonalFieldsAreErased` writes both keys, runs the cleanup
  and asserts they are gone. Passes on the emulator.

### LULL-SEC-006 · Info · Backup rules incomplete on paper

- **Location:** `res/xml/data_extraction_rules.xml`.
- **Explanation:** the `external` domain wasn't listed. Lull writes nothing there, so there was no leak.
- **Fix:** every domain is excluded for both cloud backup and device transfer.
- **Retest:** `ManifestSecurityTest.backupIsOff`; dynamic D6: `bmgr backupnow app.lull` returns
  "Backup is not allowed".

### LULL-SEC-007 · Info · No automated security checks

- **Fix:** added `ManifestSecurityTest` (6 tests) and `SourceSecurityTest` (6 tests) to the unit
  suite, `scripts/verify-release-apk.sh` (9 checks on the built APK), `scripts/osv-check.py`,
  `.github/workflows/security.yml` (skill validation, debug build, tests, Lint, release build, APK checks,
  OSV, Gitleaks, Semgrep; actions pinned to commit SHAs, `contents: read`), a manual
  `emulator-tests.yml`, and `.github/dependabot.yml`. A local Semgrep 1.189.0 run (`p/kotlin`, `p/secrets`)
  over 83 files found 0 issues.
- **Retest:** all local checks pass. The APK checker was confirmed to catch a fake unprotected
  exported service. The CI workflow's first GitHub run is recorded in the Actions tab after the push.

### LULL-SEC-008 · Info · No app-level encryption, no app lock (accepted)

Room and DataStore files sit in private app storage, protected by the sandbox and file-based
encryption, with backup off. App-level encryption would keep its key on the same phone, adding
little against an attacker who has already broken the sandbox, while adding a dependency (SQLCipher)
and a data-loss risk if the key is lost. There are no passwords, tokens or secrets to protect.
**Revisit** if Lull stores secrets, or adds an opt-in BiometricPrompt app lock. A real lock would
need a Keystore key bound to authentication, not a UI-only check.

### LULL-SEC-009 · Info · Battery-optimisation request (accepted for now)

Lint `BatteryLife`. The direct `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` dialog is shown only
when the user taps Unrestricted battery in Settings. It is optional and needed for reliable blocking
on aggressive OEM builds. Google Play allows it only for listed use cases. For a Play release,
either justify it in the declaration or switch to opening the battery settings list.

### LULL-SEC-010 · Info · Signing key handling (open)

The release key (`CN=Stillwater Local Build`, certificate SHA-256
`0f6fa27022248c7278d0c11e7f4e9bdf467e632a8596f07899b6f0210f8c2c7f`) exists on one machine.
Its passwords are in plaintext `keystore.properties`. Both are git-ignored and were never committed
(checked across history). **Actions:** back up the keystore and passwords to a password manager or
other offline storage; for Play, enrol in Play App Signing; if CI ever signs, use encrypted CI
secrets and an environment with required reviewers.

### LULL-SEC-011 · Info · Dependency freshness (open)

Lint reports 15 `GradleDependency` and 7 `NewerVersionAvailable` warnings. OSV shows no advisories
for any resolved version (DEPENDENCY_AUDIT.md). Dependabot now proposes updates weekly. The largest
pending step is AGP 9, which Hilt 2.59+ requires.

### LULL-SEC-012 · Info · Default task affinity (accepted)

`MainActivity` keeps the package's default `taskAffinity`. A malicious app could try task
hijacking to show a fake Lull screen. Lull never asks for passwords, payment or other secrets, so
there's little to phish, and changing the affinity alters launcher and Recents behaviour.
`ShieldActivity` already uses `taskAffinity=""`.

## Reviewed with no finding

| Area | Evidence |
|---|---|
| Network | No `INTERNET` permission; no HTTP, socket or WebView code (`SourceSecurityTest`); APK check |
| Exported components | Only the launcher and system-bound components (PERMISSION_INVENTORY.md); dynamic D1 to D4 |
| PendingIntents | All four use `FLAG_IMMUTABLE` and explicit components (`SourceSecurityTest`) |
| Intent handling | `ShieldActivity` extras come only from Lull (not exported); `BootReceiver` checks the action; `MainActivity` reads no extras |
| SQL | Room-generated queries with bound parameters; the migration's `execSQL` uses constant strings |
| Logging | No logging in app code (`SourceSecurityTest`); dynamic D9 shows framework log lines only |
| WebView, reflection, dynamic code | None (`SourceSecurityTest`) |
| Files | No external storage, temp files or world-readable modes; the export uses the Storage Access Framework |
| Release build | Not debuggable (D5), R8 minified, v2-signed, 9/9 `verify-release-apk.sh` checks |
| Notifications | Private visibility on the lock screen, with a public redacted version |
| Secrets in git | Pattern scan of every tracked file (keys, tokens, private keys): none. Keystores and properties are ignored |
| Android Lint (release) | 0 issues in the Security category |

## Dynamic tests (emulator, release build, 2026-12-14)

| # | Test | Result |
|---|---|---|
| D1 | `am start` the non-exported `ShieldActivity` with forged extras | `SecurityException: Permission Denial … not exported` |
| D2 | Start the non-exported `MonitoringService` | `Requires permission not exported` |
| D3 | Send `BOOT_COMPLETED` to `BootReceiver` from the shell | `SecurityException: not allowed to send broadcast` |
| D4 | Send the boundary action to `BoundaryReceiver` | Broadcast history: `SKIPPED … is not exported` |
| D5 | `run-as app.lull` | `package not debuggable` |
| D6 | `bmgr backupnow app.lull` | `Backup is not allowed` |
| D7 | Lock and wake with the block screen in front | Lock screen on top; block screen returns after unlock |
| D8 | Revoke usage access, open Home and Screen time | Clear "Blocking is off" and "Usage access is off" states; no crash |
| D9 | Read the app process's logcat while using every tab | Only framework lines (HWUI, Choreographer); no app data |
| D10 | Query the startup provider | Access refused |
