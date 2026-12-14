# Security audit

| | |
|---|---|
| App | Lull 1.0.0 (`app.lull`), Kotlin package `app.stillwater`; second pass on 1.1.0 |
| Date | 2026-12-14 (first pass), 2026-12-15 (second pass, LULL-SEC-013 to 018) |
| Scope | Source, manifest, Gradle build and dependencies, the signed release APK, dynamic tests on an Android emulator |
| Method | Manual review against OWASP MASVS v2 control groups and the MASTG; Android Lint; OSV.dev lookups; APK inspection with `aapt2` and `apksigner`; dynamic tests over adb |
| Not done | MobSF and Gitleaks were not run locally (not installed); Gitleaks runs in CI. Semgrep was run locally later (0 findings). No physical-device or OEM testing. No penetration test. This audit is not a MASVS certification |

## Summary

No critical or high findings. The second pass found one medium and four low issues, all fixed, and
added an opt-in App lock. Six earlier items remain accepted risks or open hardening items, each with a reason.

| ID | Severity | Title | Status |
|---|---|---|---|
| LULL-SEC-001 | Low | Kotlin Gradle plugin 2.2.0 affected by GHSA-r937-wjx7-w2jp (build-cache deserialization, CWE-502) | Fixed, retested |
| LULL-SEC-002 | Low | Block screen shown over the lock screen | Fixed, retested |
| LULL-SEC-003 | Low | Gradle wrapper download not checksum-pinned | Fixed, retested |
| LULL-SEC-004 | Low | Data export didn't say the file is unencrypted | Fixed, retested |
| LULL-SEC-005 | Low | Age bracket and screen-time guess still stored after the feature was removed | Fixed, retested |
| LULL-SEC-006 | Info | Backup rules didn't name the `external` domain | Fixed, retested |
| LULL-SEC-007 | Info | No automated security checks or CI | Fixed (tests run locally; the CI workflow runs on GitHub) |
| LULL-SEC-008 | Info | Local data isn't encrypted at app level | Accepted (App lock added as LULL-SEC-018) |
| LULL-SEC-009 | Info | `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is restricted under Google Play policy | Accepted for GitHub distribution; revisit for Play |
| LULL-SEC-010 | Info | Release signing key is self-made, held on one machine, passwords in a plaintext file | Open |
| LULL-SEC-011 | Info | Dependencies behind their latest releases (no known advisories) | Open, Dependabot added |
| LULL-SEC-012 | Info | `MainActivity` uses the default task affinity | Accepted |
| LULL-SEC-013 | Medium | Starting the monitoring service from the background could crash the app and stop blocking | Fixed, retested |
| LULL-SEC-014 | Low | Quick Settings tile started sessions and opened the app from the lock screen | Fixed |
| LULL-SEC-015 | Low | Opening a missing system settings screen crashed the app | Fixed, retested |
| LULL-SEC-016 | Low | Names typed by the user had no length limit or character filtering | Fixed, retested |
| LULL-SEC-017 | Low | No tapjacking protection on Android 8 to 11 | Fixed |
| LULL-SEC-018 | Info | Anyone holding the unlocked phone could read the history; Recents showed it | Mitigated: opt-in App lock added |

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

### LULL-SEC-013 · Medium · Background foreground-service start crashes the app

- **Location:** `system/BlockingCoordinator.kt`, `refresh()`.
- **Explanation:** `ContextCompat.startForegroundService` was called with no guard. On Android 12+ the system
  throws `ForegroundServiceStartNotAllowedException` when an app starts a foreground service from the
  background without an exemption. Since Android 15 the overlay permission only exempts apps that show an
  overlay window, which Lull never does. `refresh()` runs from the midnight `DailyResetWorker` and, without
  exact alarms, from inexact alarms, so the exception could crash the process and leave blocking off until
  the user opened Lull (availability of the core protection; CWE-248).
- **Fix:** the start is wrapped. On refusal Lull posts "Blocking is paused. Open Lull to turn blocking back
  on"; opening the app calls `refresh()` from the foreground, which is allowed.
- **Retest:** `SourceSecurityTest.foregroundServiceStartsAreGuarded` fails on any unguarded start. On the
  emulator the service still starts normally from the foreground (session test in the release check).

### LULL-SEC-014 · Low · Tile actions from the lock screen

- **Location:** `system/FocusTileService.kt`, `onClick`.
- **Explanation:** Quick Settings tiles work on the lock screen. Anyone holding the locked phone could start a
  focus session with the owner's last focus group, blocking their apps until they unlocked and ended it.
- **Fix:** when `isLocked`, the tile calls `unlockAndRun { … }`, so the phone asks for the unlock first.
- **Retest:** code review against the platform API. Not exercised on the emulator (adding a tile there needs
  manual Quick Settings editing).

### LULL-SEC-015 · Low · Crash when a settings screen is missing

- **Location:** `SettingsScreen.kt`, `OnboardingScreen.kt`, `AppNav.kt` (direct `startActivity` of
  `Settings.ACTION_*` intents).
- **Explanation:** some OEM, Android Go and TV builds don't ship every settings activity (for example usage
  access or exact alarms). Tapping the fix button then threw `ActivityNotFoundException`.
- **Fix:** `Permissions.open()` tries the screen, falls back to Lull's app-info page, and otherwise does nothing.
- **Retest:** `SourceSecurityTest.settingsIntentsUseTheSafeOpener` forbids direct starts; Settings rows still
  open the right screens on the emulator.

### LULL-SEC-016 · Low · Unvalidated user-typed names

- **Location:** `SessionRepository`, `ScheduleRepository`, `FocusGroupRepository`, and their text fields.
- **Explanation:** names had no length limit and kept control characters and Unicode bidi overrides. They are
  shown on the block screen, in notifications and in exports, where an override can make text read
  differently from what it contains (CWE-20, CWE-451).
- **Fix:** `domain/InputLimits.name()` trims, collapses whitespace, strips control, zero-width and bidi
  characters, and caps at 40 characters (by code point, so emoji aren't cut in half). The text fields stop at 40.
- **Retest:** `InputLimitsTest` (5 tests).

### LULL-SEC-017 · Low · Tapjacking on Android 8 to 11

- **Location:** `MainActivity`, `ShieldActivity`.
- **Explanation:** before Android 12, touches pass through overlays from other apps. An app with overlay
  permission could cover "End session" or "Delete all data" with something harmless-looking (MASTG tapjacking).
- **Fix:** below API 31 both windows set `filterTouchesWhenObscured`. Android 12+ already blocks touches
  through untrusted overlays, so the flag isn't set there (it would also block legitimate screen-dimmer apps).
- **Retest:** code review; no Android 8 to 11 emulator was run in this pass.

### LULL-SEC-018 · Info · App lock (new feature)

- **What:** Settings > Privacy > App lock. When on, Lull opens behind a lock screen that asks for the phone's
  biometrics or screen lock (`BiometricPrompt`, `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` on API 30+,
  `BIOMETRIC_WEAK or DEVICE_CREDENTIAL` below). It locks again after a minute away (elapsed-time based, so
  changing the clock can't extend it). Turning the lock on or off, exporting and deleting all data each need a
  fresh check. While it's on, `FLAG_SECURE` keeps Lull out of Recents thumbnails and screenshots.
- **What it isn't:** an encryption feature. Data on disk is protected as before (LULL-SEC-008). The lock
  answers "someone holding my unlocked phone"; a CryptoObject-bound key would add nothing there, because no key
  protects data. If Lull ever encrypts data, the key must be bound to authentication (`crypto-review`).
- **Edge case:** if the phone's screen lock is removed later (which needs its PIN), the lock screen explains it
  can't check and lets the owner turn App lock off.
- **Verification:** `AppLockPolicyTest` (6 tests); emulator check of enabling, cold start, unlock with PIN and
  the Recents thumbnail (see the dynamic tests table).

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

## Dynamic tests (emulator; D1 to D10 release build 2026-12-14, D11 to D14 debug build of 1.1.0 2026-12-15)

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
| D11 | App lock on (test PIN on the emulator): turn on, then cold start | Turning it on shows the system prompt "Turn on App lock"; cold start shows "Unlock Lull" at once |
| D12 | Cancel the prompt | Only "Lull is locked" and Unlock are on screen; no app content in the UI tree |
| D13 | Screenshot and window flags with App lock on | `screencap` returns an all-black image; the window has `FLAG_SECURE`. After turning it off (prompt "Turn off App lock"), the flag is gone |
| D14 | Unlock with the PIN | Home opens |
