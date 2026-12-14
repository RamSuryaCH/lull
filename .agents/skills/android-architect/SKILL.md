---
name: android-architect
description: Plan a new feature or a structural change for Lull before any code is written: which layers it touches, data and migration impact, permissions, threat-model rows, and whether an architecture decision must be recorded. Use when starting a feature, adding a screen, table, service or receiver, or changing how layers depend on each other. Not for small bug fixes inside one file.
metadata:
  owner: lull
---

# Android architect (Lull)

Lull is one Gradle module (`:app`), MVVM with Hilt, Room, DataStore, WorkManager and Jetpack Compose.
Read `docs/ARCHITECTURE.md` first; it is the map. This skill decides the shape of a change; `android-feature-engineering` builds it.

## Layer rules (keep them)

| Package | May depend on | Must not |
|---|---|---|
| `domain/` | Kotlin stdlib, `java.time` | Import `android.*`, Room, Hilt or Compose. It stays JVM-testable |
| `data/db`, `data/repo`, `data/usage`, `data/prefs` | `domain/`, Room, DataStore, Android framework | Reference `ui/` |
| `system/` (services, receivers, alarms, shield) | `data/`, `domain/` | Hold UI state |
| `ui/` (theme, components, nav, screens + ViewModels) | `data/repo`, `domain/` | Call DAOs directly from composables |

State flows one way: repository `Flow` -> ViewModel `StateFlow` (`stateIn(WhileSubscribed(5_000))`) -> composable via `collectAsStateWithLifecycle()`.

## Steps

1. Read the code you will touch and the nearest existing feature that looks similar. Copy its shape; do not invent a new pattern.
2. Write a short plan (in the conversation or the PR description) with these headings: Goal, Layers touched, Data changes, Permissions, Background work, UI states (loading, empty, error, permission denied), Tests, Risks.
3. Data changes: a new or changed Room entity means bumping `version` in `data/db/StillwaterDatabase.kt`, a `Migration` (no destructive fallback), and the exported schema in `app/schemas/`. A new DataStore key goes in `data/prefs/SettingsStore.kt`, and "Delete all data" must still clear it.
4. Permissions: any new `<uses-permission>` goes through `permission-management` first.
5. Security and privacy: add or update rows with `mobile-threat-model`. New stored data needs `privacy-audit`. Manifest changes need `platform-interaction-review`.
6. Dependencies: a new library needs `dependency-security` before it is added. Prefer the platform or what is already on the classpath.
7. Record decisions that are costly to reverse (new module, new library, new background mechanism, schema redesign) in the Decisions table of `docs/ARCHITECTURE.md`: date, decision, alternatives, reason.

## Do not

- Add use-case classes, extra modules, MVI frameworks or base classes "for later". The app is small; add structure when a second caller needs it.
- Add networking, analytics, accounts, billing, ads or usage caps. These contradict `PRODUCT.md` and `docs/security/DATA_PRIVACY.md`.
- Rename the `app.stillwater` package or the `present_sessions` table as a side effect of a feature.
