# Permission inventory

Source of truth: `app/src/main/AndroidManifest.xml`. `ManifestSecurityTest.permissionsMatchTheInventory`
fails if the manifest and this list drift apart, and `scripts/verify-release-apk.sh` checks the
merged list in the built APK. Reviewed 2026-12-14; updated 2026-12-15 for App lock.

## Declared by Lull

| Permission | Protection level | Feature that needs it | When it is requested | If denied or revoked |
|---|---|---|---|---|
| `PACKAGE_USAGE_STATS` | Special access (user grants in Settings) | Knowing which app is in front, counting opens and minutes, Screen time | Onboarding step 2, with a plain explanation; "Not now" is allowed | Blocking and Screen time stop. Home shows "Blocking is off / Usage access is off. Tap to fix." Verified by revoking it (SECURITY_AUDIT.md, D8) |
| `SYSTEM_ALERT_WINDOW` | Special access | Starting the block screen from the background service over a blocked app. Nothing is drawn as an overlay window | Onboarding step 3, explained; "Not now" is allowed | The block screen can't appear. Home shows "Blocking is off" and a notification explains it |
| `FOREGROUND_SERVICE` | Normal | Keeping the monitoring service alive while something can block | Not user-facing | n/a |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Normal (declared subtype) | Android 14+ service type for the monitor. The manifest states the purpose in `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` | Not user-facing | n/a |
| `POST_NOTIFICATIONS` | Runtime (Android 13+) | The required foreground-service notification and session/schedule alerts | In context, right after the first session starts, not in onboarding | No alerts. Blocking still works. Settings shows Notifications "Off" with a fix button |
| `RECEIVE_BOOT_COMPLETED` | Normal | Rebuilding alarms and the service after a reboot, app update or clock change | Not user-facing | n/a |
| `SCHEDULE_EXACT_ALARM` | Special access (Android 12+) | Session and schedule edges on the minute | Optional. Settings > Permissions > Exact alarms | Alarms may fire a few minutes late; the running service still settles on time while the screen is on |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Normal (shows a system dialog) | Lets the user exempt Lull so the monitor isn't killed | Optional, only when the user taps Unrestricted battery in Settings | Blocking may stop on aggressive OEM builds. Settings links a per-manufacturer guide. See LULL-SEC-009 for Play policy |

## Merged in from AndroidX libraries

| Permission | From | Why it's acceptable |
|---|---|---|
| `WAKE_LOCK` | WorkManager | Keeps the CPU awake while the midnight job runs |
| `ACCESS_NETWORK_STATE` | WorkManager | Lets WorkManager evaluate network constraints. It reads connectivity status only and cannot send or receive data. Lull sets no network constraints |
| `USE_BIOMETRIC` | AndroidX Biometric | Normal permission (no prompt). Lets the optional App lock show `BiometricPrompt` (LULL-SEC-018). Unused while App lock is off |
| `USE_FINGERPRINT` | AndroidX Biometric | Deprecated normal permission the library declares for Android 8 and 9 fingerprint support |
| `app.lull.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX Core | A signature permission AndroidX creates to keep dynamically registered receivers private to the app |

## Not requested, on purpose

| Permission or capability | Why not |
|---|---|
| `INTERNET` | Nothing needs the network. Its absence is the app's main privacy guarantee |
| `QUERY_ALL_PACKAGES` | The app picker only needs apps with a launcher icon, declared with a narrow `<queries>` entry (launcher, home, camera) |
| Accessibility service | Usage statistics are enough to detect the foreground app. An accessibility service could read screen content, which Lull doesn't need |
| Device admin, VPN, location, contacts, camera, microphone, storage | No feature uses them. The data export goes through the system file picker, which grants access to one file the user picks |

## Components and what can reach them

| Component | Exported | Protection | Who can start it |
|---|---|---|---|
| `MainActivity` | Yes | Launcher only; reads no extras | Anyone, the same as tapping the icon |
| `FocusTileService` | Yes | `BIND_QUICK_SETTINGS_TILE` (signature/system) | Only the system UI |
| `ShieldActivity` | No | `taskAffinity=""`, not shown over the lock screen | Only Lull |
| `MonitoringService` | No | n/a | Only Lull |
| `BootReceiver`, `BoundaryReceiver` | No | n/a | System broadcasts and Lull's own immutable PendingIntents |
| WorkManager `SystemJobService` | Yes | `BIND_JOB_SERVICE` | Only the system |
| WorkManager diagnostics, ProfileInstaller receivers | Yes | `DUMP` (signature/system) | Only the system and shell tooling |
| `androidx.startup.InitializationProvider` | No | n/a | Only Lull |
