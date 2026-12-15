# Lull

Take your time back from the apps that take it.

Lull is a free Android app that blocks distracting apps. Start a focus session in one tap, cap how
often an app opens, and see where your time really goes. There are no payments, subscriptions,
ads, accounts or analytics, and the app has no internet permission, so nothing can leave your
phone. Every feature is available from first launch.

[![Lull launch video: tap the image to play (21 s)](docs/media/lull-launch.jpg)](docs/media/lull-launch.mp4)

*Launch video (21 s). Tap the image to play it. Music: Sascha Ende, ende.app (CC BY 4.0).*

<p>
  <img src="docs/screens/1-welcome.png" width="160" alt="Welcome screen">
  <img src="docs/screens/2-home.png" width="160" alt="Home: focus card, week strip and screen time">
  <img src="docs/screens/3-progress.png" width="160" alt="Progress: the focus garden">
  <img src="docs/screens/4-schedules.png" width="160" alt="Schedules: starter templates">
  <img src="docs/screens/5-block-screen.png" width="160" alt="Block screen">
  <img src="docs/screens/6-screen-time.png" width="160" alt="Screen time chart">
</p>

## Install

Download the `Lull-<version>.apk` file from the [latest release](https://github.com/RamSuryaCH/lull/releases/latest)
and open it on your phone (Android 8.0 or newer). Android will ask you to allow installs from your
browser or file manager the first time. Lull is not on the Play Store yet.

## Features

| Area | What it does |
|---|---|
| Home | Greeting, a week strip of kept days, the focus card (pick 15, 25, 45 or 60 minutes and start), today's screen time with your top apps, shortcuts to Schedules and Focus groups |
| Focus sessions | Block-list or allow-list, a countdown ring, +5 / +15 / +30 minutes while running, hold to end, history |
| Beast Mode | A session that can't be ended early. One emergency exit per rolling week |
| App limits | Per-app daily cap on opens or minutes. Past the cap, the app is covered until midnight |
| Timed opens | "No more than 5 opens a day, 10 minutes each." Lull asks before every open, counts it only when you choose to open, and covers the app when the minutes are up. Coming back within the minutes is free |
| Mindful pause | Optional 5, 10 or 15 second breathing screen before a limited app opens. "Open anyway" lets it through for 5 minutes |
| Block screen | A calm full-screen card with the time left and your own "Instead of scrolling" ideas |
| Schedules | Named windows on chosen weekdays, including overnight. Starters: Wind down, Calm morning, Work focus, Family dinner, Movement break, Weekend reset |
| Focus groups | Saved sets of apps for one-tap sessions |
| Progress | The focus garden: one plant per day for the last five weeks, growing taller and blooming bigger with the time you focused. Tap a plant for its day. No ranks |
| Still days | A gentle streak, with a rest day earned every 7 kept days (at most 2) |
| Screen time | Real figures from `UsageStatsManager`: today, by hour, by app, and 7 / 30 / 90 day charts from saved daily totals. Days with no record show as "no data", never as zero |
| Weekly insights | Change against last week, lightest and busiest day, days under goal |
| Daily goal | An optional screen-time goal shown as a ring on Home. It never blocks anything |
| Commitment lock | 1, 3 or 7 days during which rules can be tightened but not loosened, switched off or deleted |
| Clock-change protection | Moving the phone's date does not end a session, the lock or the emergency cooldown early |
| Quick Settings tile | Start or check a focus session from the notification shade |
| Undo | Deleting a limit or a focus group can be undone |
| Always allow Camera | Optional: the default camera stays usable during sessions and schedules |
| Data | Export everything as JSON, or delete all data |
| Reliability | Foreground service, boundary alarms, boot, time-zone and update receivers, a midnight job, and a guide for phones that kill background apps |

## Build and run

Requirements: JDK 17, Android SDK (platform 36, build-tools 36). `local.properties` must contain `sdk.dir=...`.

```bash
./gradlew :app:assembleDebug               # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest           # JVM unit tests
./gradlew :app:connectedDebugAndroidTest   # instrumented tests (emulator or device required)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### First run on a device

Grant, in order: **Usage access**, **Display over other apps** (used only to bring the block
screen in front of a blocked app), then notifications. On an emulator you can skip the Settings
screens:

```bash
adb shell appops set app.lull GET_USAGE_STATS allow
adb shell appops set app.lull SYSTEM_ALERT_WINDOW allow
adb shell pm grant app.lull android.permission.POST_NOTIFICATIONS
```

### Release build

1. Create your own key: `keytool -genkeypair -v -keystore my.jks -alias lull -keyalg RSA -keysize 2048 -validity 10000`
2. Create `keystore.properties` in the project root (git-ignored):
   ```
   storeFile=my.jks
   storePassword=...
   keyAlias=lull
   keyPassword=...
   ```
3. `./gradlew :app:assembleRelease` gives `app/build/outputs/apk/release/app-release.apk`
   (R8 minified and resource-shrunk). For a Play bundle use `:app:bundleRelease`.

Never commit the keystore or `keystore.properties`. `.gitignore` excludes them.

## Design

Warm paper, near-black ink and one green that always means "press this". Titles and figures use
Bricolage Grotesque and running text uses Inter (both SIL OFL, licences in `docs/licenses`).
Flat shapes only: no glass, glow or 3D. Contrast is checked by a unit test, and a dark variant
follows the system when you turn it on in Settings. Details are in `docs/DESIGN_SYSTEM.md`.

## Contributing and AI agents

Read [AGENTS.md](AGENTS.md) first. It holds the project rules and says which skill in `.agents/skills/` to use
for each kind of change. Third-party skills and their licences are listed in `docs/THIRD_PARTY_SKILLS.md`.

## Security and privacy

See [SECURITY.md](SECURITY.md) to report a problem, and `docs/security/` for the threat model,
audit, permission inventory, data and privacy notes, dependency audit and release checklist.
`./gradlew :app:testDebugUnitTest` includes security tests, and `scripts/verify-release-apk.sh`
checks a built APK.

## Architecture

Single Gradle module, layered packages, MVVM, Hilt, Room, DataStore, WorkManager, Jetpack Compose.
The Kotlin package is `app.stillwater` (the project's working name); the application ID is `app.lull`.

```
domain/    pure Kotlin, no Android: BlockPolicy, ForegroundTracker, UsageAggregator,
           StreakEngine, ScheduleWindow, Insights   (unit-tested on the JVM)
data/db    Room entities, DAOs, schema (exported to app/schemas)
data/repo  Intention, Session, Schedule, Progress repositories, RuleBuilder
data/usage UsageStatsManager access, installed-app list
data/prefs DataStore settings
system/    MonitoringService, ShieldActivity, receivers, AlarmScheduler, Notifier,
           BlockingCoordinator, DailyResetWorker, Permissions
ui/        theme, components, navigation, screens and view models
```

How blocking works: `MonitoringService` polls `UsageStatsManager.queryEvents` about once a
second while the screen is on. `ForegroundTracker` turns the events into the current app and
genuine opens. `BlockPolicy.decide` combines the active session, active schedule windows and the
app's limit into allow or block. A block starts `ShieldActivity` (allowed from the background
because the user granted display over other apps). `BlockingCoordinator` re-arms one alarm at the
next session or schedule boundary, settles finished work and starts or stops the service
depending on whether anything can block.

## Known limits

- **Blocking is not tamper-proof.** Settings and the dialer are always reachable, and you can
  delete a limit or end a normal session. Beast Mode is the strict option, but Android lets the
  user revoke permissions or uninstall at any time.
- **Time limits** use Android's usage events, so they follow whatever the system reports.
- **Opens** are counted when an app comes forward after being away for more than 10 seconds. Timed opens are counted only when you tap "Open for N min" on the shield.
- **Screen-time history** starts when Lull is installed, plus the roughly one week Android keeps.
  Lull saves each day's total as it sees it, so older days fill in over time.
- **Clock changes** made while the phone is powered off cannot be detected.
- **Exact alarms** are optional. Without them, boundary alarms may fire a few minutes late, but
  the running service settles on time while the screen is on.
- Tested on an Android emulator (1080x2400). Not yet tested on physical devices, OEM background
  killers, tablets, TalkBack or the dark variant.

## Licence

Lull is licensed under the [Apache License 2.0](LICENSE). Fonts, the launch video's music and the
third-party agent skills keep their own licences; see [NOTICE](NOTICE).
