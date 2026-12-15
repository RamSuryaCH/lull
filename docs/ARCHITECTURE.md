# Architecture

Lull 1.0 · one Gradle module (`:app`) · Kotlin 2.4, Jetpack Compose (Material 3), Hilt, Room, DataStore,
WorkManager · minSdk 26, target and compile SDK 36 · application ID `app.lull`, Kotlin package
`app.stillwater` (the project's working name, kept to avoid a risky rename).

## Context

```mermaid
flowchart LR
  user([Person]) -->|taps, picks apps| ui[Lull UI\nCompose]
  ui --> data[(Room + DataStore\napp-private)]
  svc[MonitoringService\nforeground] -->|queryEvents| usage[[Android UsageStatsManager]]
  svc -->|start| shield[ShieldActivity\nblock screen]
  shield -.covers.-> other[[Other apps]]
  alarms[[AlarmManager / WorkManager / boot]] --> svc
  svc --> data
```

There is no server and no network path.

## Layers

| Package | Responsibility | Depends on |
|---|---|---|
| `domain/` | Pure Kotlin rules: `BlockPolicy`, `ForegroundTracker`, `UsageAggregator`, `StreakEngine`, `ScheduleWindow`, `Insights`, `ClockGuard`, `Commitment`, `FocusGrid`, `IntentionProgress`, `TimedOpens`, `PauseGate`, `UsageHistoryRules`, `Xp` | stdlib, `java.time` |
| `data/db` | Room entities, DAOs, migrations (`StillwaterDatabase`, version 2, schemas in `app/schemas/`) | Room |
| `data/repo` | `IntentionRepository`, `SessionRepository`, `ScheduleRepository`, `ProgressRepository`, `FocusGroupRepository`, `RuleBuilder` | `data/db`, `domain` |
| `data/usage` | `UsageRepository` (live usage), `UsageHistoryRepository` (saved daily totals), `InstalledApps` | Android framework |
| `data/prefs` | `SettingsStore` (DataStore Preferences) | DataStore |
| `data/` | `DataExporter` (JSON export), `TimeProvider` | |
| `system/` | `MonitoringService`, `ShieldActivity`, `BlockingCoordinator`, `AppLock`, `AlarmScheduler`, receivers (`BootReceiver`, `BoundaryReceiver`), `DailyResetWorker`, `ClockWatch`, `FocusTileService`, `Notifier`, `Permissions` | `data`, `domain` |
| `ui/` | `theme/`, `components/`, `nav/AppNav.kt`, `screens/` (screens and `@HiltViewModel`s), `MainViewModel` | `data/repo`, `domain` |
| `di/` | `AppModule` (database, DAOs, `@ApplicationScope` coroutine scope, `PauseGate`) | Hilt |

State flows one way: repository `Flow` -> ViewModel `StateFlow` (`stateIn(WhileSubscribed(5_000))`) ->
composable via `collectAsStateWithLifecycle()`. One-off events use `SharedFlow`.

## How blocking works

1. `BlockingCoordinator.refresh()` decides whether anything can block (a session, a schedule window, an
   app limit). It starts or stops `MonitoringService` and arms one alarm at the next boundary
   (`AlarmScheduler`, received by `BoundaryReceiver`).
2. While the screen is on, `MonitoringService` polls `UsageStatsManager.queryEvents` about once a second.
   `ForegroundTracker` turns events into the current app and genuine opens (away more than 10 s).
3. `BlockPolicy.decide` combines the rules from `RuleBuilder` into allow, pause or block.
4. A block starts `ShieldActivity` (allowed from the background because the user granted display over other
   apps). The pause screen can let an app through for 5 minutes (`PauseGate`).
5. `BootReceiver` and `DailyResetWorker` rebuild alarms and settle the day after reboot, update, clock
   change and midnight. `ClockGuard` shifts deadlines when the wall clock jumps.

## Navigation

`ui/nav/AppNav.kt`: onboarding until finished, then four tabs (Home, Progress, Schedules, Screen time) plus
pushed routes (settings, privacy, background help, focus groups, session setup, running session, schedule
editor). Tabs cross-fade; pushed screens slide on one axis.

## Data

See `docs/security/DATA_PRIVACY.md` for every table and key, its purpose and retention. Backup and device
transfer are disabled.

## Decisions

| Date | Decision | Alternatives considered | Reason |
|---|---|---|---|
| 2026-12 | No network access at all (no `INTERNET` permission) | Optional sync, crash reporting | The privacy promise is only credible if it's impossible to break |
| 2026-12 | Foreground detection with `UsageStatsManager` polling | Accessibility service | Accessibility can read screen content; usage stats are enough |
| 2026-12 | Block screen is an activity started via the overlay permission, not an overlay window | `TYPE_APPLICATION_OVERLAY` window | Simpler, accessible, Back and Home behave normally |
| 2026-12 | Single module, MVVM, Hilt | Multi-module, MVI, Koin | Small app; one module builds fast and stays easy to navigate |
| 2026-12 | Room + DataStore without app-level encryption | SQLCipher, Tink | Sandbox, file-based encryption and no backup already cover the threats (LULL-SEC-008) |
| 2026-12 | Daylight design (paper, ink, one green) replacing the dark aurora look | Keep dark | Owner preferred a minimal, calm look; see `docs/DESIGN_SYSTEM.md` "Open decisions" for a pending palette question |
| 2026-12 | Kotlin 2.4.21 with Hilt 2.57 and a pinned `kotlin-metadata-jvm` | Hilt 2.61 with AGP 9 | Security fix (LULL-SEC-001) without the larger AGP 9 migration, which remains open |
| 2026-12 | Keep Kotlin package `app.stillwater`; application ID `app.lull` | Rename the package | A package rename touches every file and the database name, for no user benefit |

| 2026-12 | Optional App lock with AndroidX `BiometricPrompt` (screen lock fallback), no encryption key | CryptoObject-bound key; SQLCipher with an auth-bound key | The threat is a person holding the unlocked phone; a UI gate answers it without key-loss risk. `MainActivity` became a `FragmentActivity` because the prompt needs one |
| 2026-12 | Guarded foreground-service start with a "Blocking is paused" notification | Exact alarms only; WorkManager expedited work | Android 12+ and 15 limits can't be worked around safely; asking the user to open Lull is honest and always allowed |

Add a row for any change that is costly to reverse. If a decision is replaced, add a new row that says so.
