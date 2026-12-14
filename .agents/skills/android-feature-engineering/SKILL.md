---
name: android-feature-engineering
description: Implement a planned Lull feature end to end in the established order: domain logic, data layer and migration, ViewModel state, Compose UI and navigation, tests, then builds and checks. Use after android-architect has produced a plan, or for a self-contained feature small enough to plan inline.
metadata:
  owner: lull
---

# Android feature engineering (Lull)

Build in this order so each step compiles and is testable before the next.

1. **Domain** (`app/src/main/kotlin/app/stillwater/domain/`): pure functions and data classes. Add JVM tests in `app/src/test/kotlin/app/stillwater/domain/` as you go (see `ClockGuardTest.kt`, `UsageHistoryRulesTest.kt`).
2. **Data**: entity + DAO in `data/db/` (Room `@Query` with bound parameters only), repository in `data/repo/` exposing `Flow` and `suspend` functions, Hilt wiring in `di/AppModule.kt`. Do disk and `PackageManager` work on `Dispatchers.IO`. Schema changes need a migration and an instrumented test in `RepositoryInstrumentedTest.kt`.
3. **ViewModel** (`ui/screens/<Feature>ViewModel.kt`): `@HiltViewModel`, one immutable state data class, `StateFlow` built with `combine`/`stateIn`, one-off events as a `SharedFlow`. Never hold a `Context` or a composable.
4. **UI** with `compose-ui-engineer`: screen composable in `ui/screens/`, route in `ui/nav/AppNav.kt`, shared pieces from `ui/components/`.
5. **Background work** (only if needed): extend `system/BlockingCoordinator.kt`, `AlarmScheduler.kt` or `DailyResetWorker.kt` instead of adding a new service. New components go through `platform-interaction-review`.
6. **Tests** with `android-testing`: domain unit tests, repository or migration tests, and a Compose test for any new interaction.
7. **Checks**, run and read the output:

```bash
./gradlew :app:testDebugUnitTest        # includes the security tests
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest   # when an emulator is running and data or UI changed
```

8. Look at the feature on the emulator (install, use it, screenshot with `adb exec-out screencap -p`). A passing build is not proof the screen looks right.
9. Finish with `android-code-review`, plus `accessibility-review` when UI changed.

Report what you ran and what each command printed. If something could not be run (no emulator), say so.
