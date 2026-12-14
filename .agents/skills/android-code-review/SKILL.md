---
name: android-code-review
description: Review a Lull diff or file set for correctness, Kotlin and coroutine practice, lifecycle and Compose state handling, Room and DataStore use, test coverage and maintainability, and route security-sensitive parts to the right security skill. Use when a feature is finished, before a commit or merge, or when asked to review code. Produces findings with file and line, severity and a verdict.
metadata:
  owner: lull
---

# Android code review (Lull)

Scope: the diff (`git diff`, `git diff --staged`, or a PR range) unless a path is given. Read every changed file in full around the change, not just the hunks.

## Checklist

**Correctness and Kotlin**
- Null handling without `!!` unless provably safe; exhaustive `when` on sealed types and enums.
- No blocking calls on the main thread: Room, `PackageManager`, `UsageStatsManager` and file I/O on `Dispatchers.IO`.
- Coroutines: `viewModelScope` or the injected `@ApplicationScope`; never `GlobalScope`. `CancellationException` is not swallowed by `runCatching` around suspend calls.
- Time uses the injected `TimeProvider`, so tests and the clock guard work.

**State and lifecycle**
- Composables collect with `collectAsStateWithLifecycle()`; ViewModels expose `StateFlow`, not `MutableStateFlow`.
- `remember` keys include every input that should reset the state.
- No `Context` or `View` stored in a ViewModel or repository field (application context through Hilt is fine).

**Data**
- Room queries use bound parameters; schema changes come with a migration, a bumped version and an exported schema.
- New stored data is cleared by "Delete all data" (`SettingsViewModel.resetAll`) and described in `docs/security/DATA_PRIVACY.md`.

**Tests and docs**
- New logic has unit tests; fixed bugs have a regression test.
- Docs that describe behaviour are updated in the same change.

## Route by what changed

| Changed | Also run |
|---|---|
| `AndroidManifest.xml`, receivers, services, PendingIntents, intents | `platform-interaction-review` |
| Permissions | `permission-management` |
| Room, DataStore, files, export | `secure-storage-audit`, `privacy-audit` |
| Any crypto API | `crypto-review` |
| Gradle dependencies or plugins | `dependency-security` |
| UI | `accessibility-review` |
| Hot paths (`MonitoringService`, lists) | `android-performance-review` |

## Output

For each finding: `file:line`, severity (Blocker, Major, Minor, Nit), what is wrong, why it matters, and the fix. End with a verdict: **approve**, **approve with nits**, or **changes needed**, and list what you ran (tests, lint) with results. Don't report style preferences that the codebase doesn't already follow.
