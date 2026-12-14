---
name: android-testing
description: Write and run tests for Lull - pure domain unit tests, ViewModel and Flow tests, Room repository and migration tests on an emulator, Compose UI tests, permission-state, background and persistence tests, and a regression test for every bug fix. Use when adding a feature, fixing a bug, or when asked to write tests. Covers write-tests and regression-testing.
metadata:
  owner: lull
---

# Android testing (Lull)

Strategy and coverage: `docs/TESTING_STRATEGY.md`. Run tests; never report results you did not see.

## Where tests go

| Kind | Location | Runs with | Example |
|---|---|---|---|
| Domain logic (pure Kotlin) | `app/src/test/kotlin/app/stillwater/domain/` | `./gradlew :app:testDebugUnitTest` | `ClockGuardTest`, `UsageHistoryRulesTest` |
| Security guardrails | `app/src/test/kotlin/app/stillwater/security/` | same | `ManifestSecurityTest`, `SourceSecurityTest` |
| Theme | `app/src/test/kotlin/app/stillwater/ui/` | same | `ContrastTest` |
| Room, repositories, DataStore | `app/src/androidTest/kotlin/app/stillwater/RepositoryInstrumentedTest.kt` | `./gradlew :app:connectedDebugAndroidTest` (emulator) | in-memory Room, real DataStore cleared per test |
| Compose interaction | `app/src/androidTest/kotlin/app/stillwater/` | same | `HoldToEndButtonTest`, `PressableTest` |

## How

- Put logic in `domain/` so it can be tested on the JVM. If a test needs Android, first ask whether the logic belongs in `domain/`.
- Time: inject `TimeProvider` or a fixed `Clock`. Never sleep in tests.
- Flows: Turbine (`app.cash.turbine`) and `kotlinx-coroutines-test` (`runTest`) are on the test classpath.
- Room: in-memory database built in `@Before`, closed in `@After`. Migrations: `room-testing` `MigrationTestHelper` against `app/schemas/`.
- Permission states: test the logic that maps `PermissionState` to UI state. Test real revocation on the emulator with `adb shell appops set app.lull GET_USAGE_STATS deny` (restore with `allow`).
- Background: test `RuleBuilder`, `BlockPolicy` and `ScheduleWindow` as pure functions; check the service and alarms on the emulator (reboot with `adb reboot` when boot handling changed).
- Persistence: write, recreate the repository, read back; for DataStore, use the real store and clear it in `@Before`.

## Regression rule

Every bug fix gets a test that fails before the fix and passes after. Name it after the behaviour (for example `lockBlocksLooseningButAllowsTightening`).

## Report

State the command, the number of tests run, and failures (from `app/build/test-results/` or the Gradle output). If instrumented tests couldn't run (no emulator), say so. Don't skip, `@Ignore` or weaken a failing test to get a green run.
