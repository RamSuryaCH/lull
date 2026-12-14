# Threat model

Version 1.1.0 · reviewed 2026-12-15 · method: STRIDE over the components below.
Re-run this review when a permission, component, dependency or data type changes.

## What Lull is, for this model

An offline Android app. It reads Android's usage statistics to know which app is in front,
covers apps the user chose to limit with its own full-screen activity, and stores its rules and
history in app-private storage. It has no INTERNET permission, no account, no server and no
analytics. It is distributed as a signed APK on GitHub Releases.

## Assets

| Asset | Where | Sensitivity |
|---|---|---|
| Screen-time history (daily totals, top 30 apps per day, pickups) | Room `usage_days`, `usage_day_apps` | High: reveals habits, which apps a person uses and when |
| Rules: app limits, schedules, focus groups (app package names, times) | Room | Medium: reveals which apps a person struggles with |
| Free text: schedule, session and group names, "Instead of scrolling" ideas | Room, DataStore | Medium: user-written, could contain anything |
| Session and progress history | Room `present_sessions`, `xp_events`, `daily_streak_records` | Low to medium |
| Commitment lock and emergency-exit timestamps | DataStore | Integrity matters: they are the user's self-control promise |
| Exported JSON file | Wherever the user saves it | High: plaintext copy of the above |
| Release signing key (`stillwater-local.jks`) | Developer machine only | Critical: whoever holds it can ship updates users will accept |
| Source and build pipeline | GitHub, Gradle, Maven Central, Google Maven | Integrity of every build |

## Trust boundaries

1. **Lull and other apps on the phone.** Other apps are untrusted. They reach Lull only through
   exported components (the launcher activity and the Quick Settings tile, which only the system
   can bind) and through the PendingIntents Lull hands to the system.
2. **Lull and the Android system.** Trusted: the system provides usage events, alarms, boot
   broadcasts and the permission model.
3. **Lull and a person holding the phone.** A different person may pick up the phone, locked or
   unlocked.
4. **The developer and the build.** Dependencies, Gradle plugins and CI run code during the build.
5. **GitHub Releases and the user.** Users trust that the APK they download is the one that was built.

## STRIDE analysis

Likelihood and impact are rated Low / Medium / High. Risk = the higher of the two when either is
High, otherwise Medium for any Medium, else Low.

| ID | Category | Threat | Component | Impact | Likelihood | Risk | Mitigation | Verification |
|---|---|---|---|---|---|---|---|---|
| T1 | Spoofing | Another app sends `BOOT_COMPLETED` or the boundary alarm action to trigger Lull's receivers | `BootReceiver`, `BoundaryReceiver` | Low | Low | Low | Both receivers `exported=false`; `BootReceiver` also checks the action; the work they trigger is idempotent | Dynamic: shell broadcasts are denied or skipped "not exported" (SECURITY_AUDIT.md, D3/D4); `ManifestSecurityTest` |
| T2 | Spoofing | Another app launches the block screen with forged extras (fake "limit reached", or "Open anyway" for a chosen package) | `ShieldActivity` | Medium | Low | Medium | `exported=false`, `taskAffinity=""`; extras read defensively | Dynamic D1: `am start` is denied; `ManifestSecurityTest` |
| T3 | Tampering | Another app modifies a PendingIntent Lull gave the system | Alarms, notifications, tile | Medium | Low | Medium | Every PendingIntent uses `FLAG_IMMUTABLE` with an explicit component | `SourceSecurityTest.everyPendingIntentIsImmutable` |
| T4 | Tampering | User changes the clock to end a session or the commitment lock early | `ClockGuard`, `SettingsStore` | Low | Medium | Medium | Wall clock compared with elapsed-time clock; deadlines shift with the jump | `ClockGuardTest` (unit) |
| T5 | Tampering | Malicious or compromised dependency or Gradle plugin runs code at build time | Build | High | Low | High | Only Google Maven and Maven Central; pinned versions; Gradle wrapper SHA-256 pinned; OSV check in CI; Dependabot; CI actions pinned by commit SHA | `osv-check.py`, wrapper validation in CI, `ManifestSecurityTest.gradleWrapperIsPinnedBySha256` |
| T6 | Tampering | Attacker publishes a modified APK as an update | Distribution | High | Low | High | APK signed with a key kept off GitHub; Android refuses updates signed with another key; release notes publish the APK SHA-256 | `verify-release-apk.sh` prints the signer and hash |
| T7 | Repudiation | User disputes having ended a session | Session history | Low | Low | Low | Session history records end state; no security decision depends on it | n/a |
| T8 | Information disclosure | Usage history leaves the phone through the network | Whole app | High | Low | High | No INTERNET permission and no network code | `ManifestSecurityTest.noNetworkOrBroadPackagePermissions`, `SourceSecurityTest.noNetworkCode`, APK check |
| T9 | Information disclosure | Usage history leaves through cloud backup or device transfer | Backup | High | Medium | High | `allowBackup=false`, `fullBackupContent=false`, extraction rules exclude every domain | `ManifestSecurityTest.backupIsOff`; dynamic D6: `bmgr backupnow` reports "Backup is not allowed" |
| T10 | Information disclosure | Usage data appears in logcat, readable by debugging tools or bug reports | Whole app | Medium | Low | Medium | No logging in app code | `SourceSecurityTest.noLogging`; dynamic D9: process log has framework lines only |
| T11 | Information disclosure | Someone with the locked phone sees which app was blocked, or ends a session from the lock screen | `ShieldActivity` | Low | Medium | Medium | Fixed: block screen no longer shows over the lock screen (LULL-SEC-002) | Dynamic D7; `ManifestSecurityTest.blockScreenIsNotShownOverTheLockScreen` |
| T12 | Information disclosure | Notification content readable on the lock screen | `Notifier` | Low | Medium | Low | Private visibility with a public "Unlock to see details" version | Code review (Notifier.kt) |
| T13 | Information disclosure | The exported JSON is stored somewhere shared (a synced cloud folder, a shared drive) | `DataExporter` | High | Medium | Medium | Export only on explicit request through the system file picker; the row now says the file isn't encrypted | Manual: Settings > Export data subtitle |
| T14 | Information disclosure | Rooted phone, or a forensic tool on an unlocked phone, reads the database | Room, DataStore | High | Low | Medium | Android app sandbox and file-based encryption at rest; no app-level encryption (accepted, LULL-SEC-008) | n/a; documented decision |
| T15 | Information disclosure | Debugger or `run-as` reads app files on a release build | Release build | High | Low | Medium | Release is not debuggable | Dynamic D5: `run-as` refused; APK check |
| T16 | Denial of service | Android or OEM battery management kills the monitoring service, so blocking stops | `MonitoringService` | Medium | High | High | Foreground service, alarms, boot receiver, optional battery exemption, OEM guide; Home shows "Blocking is off" when it can't work | Manual on emulator; not tested on OEM devices |
| T17 | Denial of service | User revokes usage access or overlay permission | Blocking | Medium | Medium | Medium | Detected on every resume; Home banner and Screen time empty state explain the fix; no crash | Dynamic D8 |
| T18 | Elevation of privilege | Another app uses Lull's overlay permission (confused deputy) | `ShieldActivity` | High | Low | Medium | No exported entry point can make Lull draw or launch anything for another app | T1 and T2 tests |
| T20 | Spoofing | Someone holding the unlocked phone opens Lull, reads the history, exports or deletes it | `MainActivity`, Settings | Medium | Medium | Medium | Opt-in App lock: `BiometricPrompt` with the screen lock as fallback, again for export, delete and turning the lock off; re-locks after 60 s away (elapsed clock) (LULL-SEC-018) | `AppLockPolicyTest`; emulator check |
| T21 | Information disclosure | Recents thumbnail or a screenshot shows usage data | `MainActivity` | Low | Medium | Medium | `FLAG_SECURE` while App lock is on | Emulator: Recents shows a blank card |
| T22 | Tampering | Another app's overlay tricks the user into tapping End session or Delete (tapjacking) | `MainActivity`, `ShieldActivity` | Low | Low | Low | Android 12+ blocks untrusted overlays; `filterTouchesWhenObscured` below API 31 (LULL-SEC-017) | Code review |
| T23 | Denial of service | Android refuses to start the monitoring service from the background, and the app crashes | `BlockingCoordinator` | Medium | Medium | Medium | Guarded start; "Blocking is paused" notification; restart on next open (LULL-SEC-013) | `SourceSecurityTest.foregroundServiceStartsAreGuarded` |
| T19 | Elevation of privilege | Task hijacking (StrandHogg-style) puts a fake Lull screen in front | `MainActivity` | Low | Low | Low | Lull asks for no credentials or secrets, so a fake screen has little to capture. Accepted (LULL-SEC-012) | n/a |

## Lost or stolen phone

- **Locked:** Lull shows nothing over the lock screen (T11). Notifications are private (T12).
- **Locked:** the Quick Settings tile asks for the unlock before it starts a session or opens Lull (LULL-SEC-014).
- **Unlocked:** with App lock off, whoever holds the phone can open Lull and read or export the history,
  as with any app. With App lock on, they need the phone's biometrics or screen lock (T20), and Recents
  shows nothing (T21).

## Reverse engineering

The release is R8-minified, but the source is public on GitHub, so obfuscation protects nothing.
There are no secrets, keys or endpoints in the app to extract.
