---
name: platform-interaction-review
description: Review Lull's Android platform interactions - AndroidManifest components and exported flags, intent filters, intents and extras, PendingIntents, the Quick Settings tile, the block screen over other apps and the lock screen, deep links, WebViews, file sharing and backup settings. Use for any manifest change and any change to code that sends or receives intents.
metadata:
  owner: lull
---

# Platform interaction review (Lull)

## Current surface (keep `docs/security/PERMISSION_INVENTORY.md` "Components" in step)

- Exported: `MainActivity` (launcher only, reads no extras) and `FocusTileService` (`BIND_QUICK_SETTINGS_TILE`). Library components exported only behind system permissions (`BIND_JOB_SERVICE`, `DUMP`).
- Not exported: `ShieldActivity` (`taskAffinity=""`, not shown over the lock screen), `MonitoringService`, `BootReceiver`, `BoundaryReceiver`, the startup provider.
- No deep links, no WebView, no content provider of our own, no `FileProvider`.

## Checklist for a change

1. Every component sets `android:exported` explicitly. An `<intent-filter>` doesn't mean it must be exported; system broadcasts reach non-exported receivers.
2. Anything exported needs a reason, and either a system permission or strict input handling. Update `ManifestSecurityTest.exportedComponentsAreTheLauncherOrSystemProtected`.
3. Intents to our own components are explicit (`Intent(context, X::class.java)`). Extras are read defensively with defaults (see `ShieldActivity.read`). Never use an incoming extra to choose which component or package to launch unless it came from Lull itself.
4. PendingIntents use `FLAG_IMMUTABLE` and an explicit component (`SourceSecurityTest.everyPendingIntentIsImmutable`).
5. Receivers check the action. Work triggered from a broadcast stays idempotent.
6. Activities shown over other apps or the keyguard: no `showWhenLocked` or `turnScreenOn` for screens that reveal data or allow actions (LULL-SEC-002).
7. Notifications: private lock-screen visibility with a redacted public version (`system/Notifier.kt`).
8. Deep links or app links, if ever added: validate every parameter, and use verified App Links rather than custom schemes for anything sensitive.
9. A WebView, if ever added, needs an ADR: JavaScript off by default, no `addJavascriptInterface`, no file access, and `network-security-check`.
10. Backup settings stay off (`ManifestSecurityTest.backupIsOff`).

## Verify on the emulator (release build)

```bash
adb shell am start -n app.lull/app.stillwater.system.ShieldActivity                     # expect SecurityException
adb shell am startservice -n app.lull/app.stillwater.system.MonitoringService             # expect "not exported"
adb shell am broadcast -n app.lull/app.stillwater.system.BoundaryReceiver -a app.stillwater.BOUNDARY
adb shell dumpsys activity broadcasts history | grep -A8 app.stillwater.BOUNDARY          # expect SKIPPED ... not exported
```

Also run `scripts/verify-release-apk.sh` for the exported-component check on the merged manifest.
