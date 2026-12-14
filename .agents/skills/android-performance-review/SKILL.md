---
name: android-performance-review
description: Measure and improve Lull's runtime performance and battery cost - the 1-second MonitoringService polling loop, UsageStatsManager queries, Room queries, Compose recomposition and list scrolling, app startup and memory. Use when something is slow, janky or draining battery, or before changing a hot path. Measures before and after; no guesses.
metadata:
  owner: lull
---

# Android performance review (Lull)

## Hot paths in this app

| Path | File | What to watch |
|---|---|---|
| Foreground polling, about once a second while the screen is on | `system/MonitoringService.kt`, `domain/ForegroundTracker.kt` | Work per tick, allocations, the query window passed to `queryEvents`, exemption-set caching |
| Usage aggregation | `data/usage/UsageRepository.kt`, `domain/UsageAggregator.kt` | Repeated full-day queries; Home polls every 15 s (`HomeViewModel.usageTick`) |
| Compose lists and charts | `ui/screens/*`, `ui/components/Garden.kt`, `Elements.kt` | Unstable lambdas, missing `key`s, work inside `Canvas` that could be remembered |
| App icons | `AppIcon` (`produceState` per icon) | Decoding the same icon many times in long lists |

## Method

1. State the symptom and how to reproduce it.
2. Measure on a release build (debug builds are slower and misleading):
   - Frames: `adb shell dumpsys gfxinfo app.lull reset`, use the screen, then `adb shell dumpsys gfxinfo app.lull` (janky frame %).
   - CPU and traces: Android Studio profiler or Perfetto (`adb shell perfetto ...`) around the action.
   - Battery: `adb shell dumpsys batterystats --reset`, run a session for a fixed time, `adb shell dumpsys batterystats app.lull`.
   - Startup: `adb shell am start -W -n app.lull/app.stillwater.MainActivity` (TotalTime), cold start after `am force-stop`.
3. Change one thing, measure again with the same steps, and report both numbers.
4. Keep correctness: blocking latency must not get worse. A slower poll saves battery but lets a blocked app show for longer; state the trade-off.

## Rules

- Lint performance hints (for example `AutoboxingStateCreation`) are cheap fixes; do them when touching the file.
- Don't add caching layers or libraries without a measured problem.
- The baseline profile (`profileinstaller`) is already on the classpath; generating a profile is a separate, reviewed change.
