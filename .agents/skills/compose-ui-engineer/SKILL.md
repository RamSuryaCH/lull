---
name: compose-ui-engineer
description: Build or change Jetpack Compose screens and components in Lull using the existing design system, shared components and state patterns, including loading, empty, error and permission-denied states, motion that respects reduced motion, and on-device visual checks. Use for any change under app/src/main/kotlin/app/stillwater/ui/. Use design-system-engineer instead when changing tokens themselves.
metadata:
  owner: lull
---

# Compose UI engineer (Lull)

Read `docs/DESIGN_SYSTEM.md` before changing UI. The tokens in code are the source of truth.

## Use what exists

- Colours: `MaterialTheme.colorScheme.*` and `LocalExtras.current` (status colours, `palette.sky/peach/lilac/sun` tints). Never hard-code a hex value in a screen.
- Type: `MaterialTheme.typography.*` (Bricolage Grotesque for display and titles, Inter for text). Big figures use `fontFeatureSettings = "tnum"`.
- Components (`ui/components/`): `PrimaryButton`, `SecondaryButton`, `HoldToEndButton`, `SoftCard`, `GroupedCard`, `ListRow`, `RowDivider`, `IconTile`, `SectionHeader`, `SectionFooter`, `LargeTitle`, `EmptyState`, `Skeleton`, `BarMeter`, `RingMeter`, `Pill`, `PillSegments`, `StatChip`, `WeekStrip`, `AppStack`, `ShortcutTile`, `FocusArt`, `TopApps`, `FocusGarden`, `AppIcon`. Extend one before writing a near-duplicate.
- Motion: `Springs.smooth()/press()/momentum()` and `rememberReduceMotion()` in `ui/components/Motion.kt`. With reduced motion, use a plain fade or no motion.
- Haptics: `rememberHaptics()` for commit, success and refusal only.

## Every screen handles four states

| State | Pattern in the codebase |
|---|---|
| Loading | `Skeleton` blocks shaped like the content (ScreenTimeScreen) |
| Empty | `EmptyState` or a compact card with one action (Home intentions, Schedules templates) |
| Error or refused action | `NoticeDialog` or a snackbar; plain words, no codes |
| Permission denied | Warning card that links to the fix ("Blocking is off", "Usage access is off") |

## Rules

- State comes from the ViewModel via `collectAsStateWithLifecycle()`. Composables don't start coroutines for data loading.
- Keep composables stateless where possible; hoist state to the ViewModel or the caller.
- Lists use `LazyColumn` with stable `key`s and leave room for the tab bar (`LocalBarInset`).
- Copy is short, sentence case, and never blames the user. User-visible text says "Lull".
- Don't add gradients, glass, glows, 3D effects or decorative motion (see the design system's "Out of bounds").

## Verify

1. `./gradlew :app:assembleDebug :app:testDebugUnitTest` (`ContrastTest` guards colour pairs).
2. Install and look at it: light theme, dark theme (Settings > Dark mode with the system, with the emulator in night mode), and font scale 1.3 (`adb shell settings put system font_scale 1.3`, restore to 1.0).
3. Run `accessibility-review`, and `visual-regression-testing` to refresh reference screenshots.
