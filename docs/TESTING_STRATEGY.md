# Testing strategy

How Lull is tested, what is covered, and what isn't yet. Skill: `android-testing`.
Counts below are the number of `@Test` methods per file on 2026-12-15. The last full run passed 119 JVM and
18 instrumented tests.

## Layers

| Layer | What it proves | Where | Command |
|---|---|---|---|
| Domain unit tests (JVM) | Blocking rules, streaks, schedules, clock-change handling, commitment lock, usage history rules, the focus grid | `app/src/test/kotlin/app/stillwater/domain/` | `./gradlew :app:testDebugUnitTest` |
| Security guardrails (JVM) | Manifest, backup rules, permissions, exported components, no logging, network, WebView or dynamic SQL, immutable PendingIntents, pinned Gradle wrapper | `app/src/test/kotlin/app/stillwater/security/` | same |
| Theme (JVM) | Contrast of every text and background pair in both palettes | `app/src/test/kotlin/app/stillwater/ui/ContrastTest.kt` | same |
| Repository and persistence (emulator) | Sessions, schedules, focus groups, limits, timed opens, commitment lock, Room migrations 1 to 3, DataStore cleanup, against a real Room database and DataStore | `app/src/androidTest/kotlin/app/stillwater/RepositoryInstrumentedTest.kt` | `./gradlew :app:connectedDebugAndroidTest` |
| Compose interaction (emulator) | Hold-to-end timing and regret window, pressable semantics | `HoldToEndButtonTest.kt`, `PressableTest.kt` | same |
| Release APK checks | Not debuggable, permissions, backup, exported components, signature | `scripts/verify-release-apk.sh` | after `:app:assembleRelease` |
| Dependency scan | No known advisories in runtime packages and build plugins | `scripts/osv-check.py` | see `AGENTS.md` |
| On-screen contrast (emulator) | Measured WCAG ratio of every visible text node on the current screen (FAIL below 3:1, WARN below 4.5:1); catches inherited colours and alpha that the palette test cannot see | `scripts/contrast-audit.py` | `python3 scripts/contrast-audit.py <label> --out /tmp/ca` on each screen, light and dark, with animations off |
| Manual on emulator | Visual result, permission denial and revocation, lock screen, reboot | `docs/security/SECURITY_AUDIT.md` (D1 to D10), `visual-regression-testing` | by hand |

| File | Tests |
|---|---|
| `DomainTest.kt` | 32 |
| `CommitmentTest.kt` | 19 |
| `UsageHistoryRulesTest.kt` | 12 |
| `RepositoryInstrumentedTest.kt` | 15 |
| `TimedOpensTest.kt` (`TimedOpensTest`, `TimedOpensTextTest`) | 11 |
| `MigrationTest.kt` | 2 |
| `ClockGuardTest.kt` | 8 |
| `NewFeaturesTest.kt` | 8 |
| `IntentionProgressTest.kt` | 7 |
| `AppLockAndInputTest.kt` (`AppLockPolicyTest`, `InputLimitsTest`) | 11 |
| `SourceSecurityTest.kt` | 8 |
| `ManifestSecurityTest.kt` | 6 |
| `FocusGridTest.kt` | 5 |
| `HoldToEndButtonTest.kt` | 4 |
| `ContrastTest.kt` | 3 |
| `PressableTest.kt` | 2 |

Some test classes hold several suites (for example `DomainTest.kt`), so the runner's count can differ slightly
from the number of files.

## Rules

- Logic goes in `domain/` and gets a JVM test. That's the cheapest, fastest layer.
- Every bug fix gets a regression test that fails without the fix.
- Time is injected (`TimeProvider`, a fixed `Clock`); tests never sleep.
- Tests are never skipped, ignored or weakened to get a green run. Security tests change only with the
  change they guard, in the same commit, with a reason.
- Results are reported from an actual run in the same session.

## Gaps (planned, not done)

| Gap | Why it matters | Plan |
|---|---|---|
| ViewModel tests | ViewModels combine many flows; regressions show only on device | Add tests with fakes and Turbine for `HomeViewModel` and `ScreenTimeViewModel` first |
| Screen-level Compose tests | Only two components are tested | Cover onboarding and session setup flows |
| Screenshot tests | Visual regressions are caught by hand | Decide on Roborazzi or Paparazzi (`visual-regression-testing`) |
| Permission-state UI tests | Revocation is tested by hand | Test the mapping from `PermissionState` to UI state on the JVM |
| CI emulator runs | Instrumented tests only run on demand | `emulator-tests.yml` runs manually; make it nightly once stable |
| Physical devices and OEM battery killers | The emulator doesn't reproduce them | Manual checks on real Xiaomi, Samsung and Pixel devices |
